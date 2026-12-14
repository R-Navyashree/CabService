package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import com.lnt.ridedesk.booking.CommissionCalculator;
import com.lnt.ridedesk.booking.TripCompletionCalculator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.time.YearMonth;

@Repository
public class AdminBookingRepository {

    private final JdbcTemplate jdbc;

    public AdminBookingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Returns bookings filtered by optional status and/or date.
    // Builds the WHERE clause only for the filters that were actually provided.
    public List<Booking> findAll(String status, String date) {
        StringBuilder sql = new StringBuilder(selectBookingsSql());

        List<Object> params = new ArrayList<>();

        // Add WHERE clauses only for the filters that are present
        boolean hasWhere = false;

        if (status != null && !status.isBlank()) {
            sql.append(hasWhere ? " AND " : " WHERE ");
            sql.append("b.status = ?");
            params.add(status.toUpperCase());
            hasWhere = true;
        }

        if (date != null && !date.isBlank()) {
            sql.append(hasWhere ? " AND " : " WHERE ");
            sql.append("DATE(b.pickup_time) = ?");
            params.add(date); // expects "YYYY-MM-DD"
            hasWhere = true;
        }

        sql.append(" ORDER BY b.pickup_time DESC");

        return jdbc.query(sql.toString(), new BookingRowMapper(), params.toArray());
    }

    public List<Booking> findForPickupMonth(YearMonth month) {
        return jdbc.query(selectBookingsSql()
                        + """
                          WHERE b.pickup_time >= ? AND b.pickup_time < ?
                          ORDER BY b.pickup_time
                          """,
                new BookingRowMapper(),
                Timestamp.valueOf(month.atDay(1).atStartOfDay()),
                Timestamp.valueOf(month.plusMonths(1).atDay(1).atStartOfDay()));
    }

    public List<Booking> findAssignedTripsBetween(java.time.LocalDateTime from,
                                                 java.time.LocalDateTime to) {
        return jdbc.query(selectBookingsSql()
                        + """
                          WHERE b.status = 'ASSIGNED'
                            AND b.pickup_time >= ? AND b.pickup_time < ?
                          ORDER BY b.pickup_time
                          """,
                new BookingRowMapper(), Timestamp.valueOf(from), Timestamp.valueOf(to));
    }

    public List<Booking> findByCustomerPhone(String phone) {
        return jdbc.query(selectBookingsSql()
                        + """
                          WHERE b.phone = ?
                          ORDER BY b.pickup_time DESC
                          """,
                new BookingRowMapper(), phone);
    }

    public int anonymizeCustomer(String phone) {
        return jdbc.update("""
                UPDATE bookings
                   SET customer_name = 'Anonymized', phone = ''
                 WHERE phone = ?
                """, phone);
    }

    private String selectBookingsSql() {
        return """
                SELECT b.id, b.reference, b.customer_name, b.phone,
                       b.trip_type, b.pickup, b.drop_location,
                       b.pickup_time, b.expected_end_time, b.car_type,
                       b.source, b.status, b.driver_id, b.vehicle_id, b.created_at,
                       b.assigned_driver_name, b.assigned_driver_phone,
                       b.assigned_vehicle_number, b.assigned_vehicle_model,
                       b.distance_km, b.suggested_fare, b.agreed_fare,
                       b.driver_payout, b.outstation_bata, b.toll_parking_note,
                       b.actual_end_time, b.extra_customer_charge, b.extra_driver_pay,
                       b.toll_amount, b.parking_amount, b.outstation_bata_days,
                       ds.amount_owed AS settled_driver_amount_owed,
                       ds.status AS driver_payment_status,
                       ds.paid_date AS driver_paid_date,
                       ds.method AS driver_payment_method,
                       d.name AS legacy_driver_name, d.phone AS legacy_driver_phone,
                       v.number AS legacy_vehicle_number, v.model AS legacy_vehicle_model
                FROM bookings b
                LEFT JOIN drivers d ON b.driver_id = d.id
                LEFT JOIN vehicles v ON b.vehicle_id = v.id
                LEFT JOIN driver_settlements ds ON ds.booking_id = b.id
                """;
    }

    // Returns one booking by ID, or null if not found.
    public Booking findById(long id) {
        String sql = """
                SELECT b.id, b.reference, b.customer_name, b.phone,
                       b.trip_type, b.pickup, b.drop_location,
                       b.pickup_time, b.expected_end_time, b.car_type,
                       b.source, b.status, b.driver_id, b.vehicle_id, b.created_at,
                       b.assigned_driver_name, b.assigned_driver_phone,
                       b.assigned_vehicle_number, b.assigned_vehicle_model,
                       b.distance_km, b.suggested_fare, b.agreed_fare,
                       b.driver_payout, b.outstation_bata, b.toll_parking_note,
                       b.actual_end_time, b.extra_customer_charge, b.extra_driver_pay,
                       b.toll_amount, b.parking_amount, b.outstation_bata_days,
                       ds.amount_owed AS settled_driver_amount_owed,
                       ds.status AS driver_payment_status,
                       ds.paid_date AS driver_paid_date,
                       ds.method AS driver_payment_method,
                       d.name AS legacy_driver_name, d.phone AS legacy_driver_phone,
                       v.number AS legacy_vehicle_number, v.model AS legacy_vehicle_model
                FROM bookings b
                LEFT JOIN drivers d ON b.driver_id = d.id
                LEFT JOIN vehicles v ON b.vehicle_id = v.id
                LEFT JOIN driver_settlements ds ON ds.booking_id = b.id
                WHERE b.id = ?
                """;
        List<Booking> results = jdbc.query(sql, new BookingRowMapper(), id);
        return results.isEmpty() ? null : results.get(0);
    }

    // Updates only the status column for a single booking row.
    public void updateStatus(long id, String newStatus) {
        jdbc.update("UPDATE bookings SET status = ? WHERE id = ?", newStatus, id);
    }

    // Locks only the booking row, serializing simultaneous attempts to assign that booking.
    public Booking findByIdForUpdate(long id) {
        String sql = """
                SELECT b.id, b.reference, b.customer_name, b.phone,
                       b.trip_type, b.pickup, b.drop_location,
                       b.pickup_time, b.expected_end_time, b.car_type,
                       b.source, b.status, b.driver_id, b.vehicle_id, b.created_at,
                       b.assigned_driver_name, b.assigned_driver_phone,
                       b.assigned_vehicle_number, b.assigned_vehicle_model,
                       b.distance_km, b.suggested_fare, b.agreed_fare,
                       b.driver_payout, b.outstation_bata, b.toll_parking_note,
                       b.actual_end_time, b.extra_customer_charge, b.extra_driver_pay,
                       b.toll_amount, b.parking_amount, b.outstation_bata_days,
                       NULL AS settled_driver_amount_owed,
                       NULL AS driver_payment_status,
                       NULL AS driver_paid_date,
                       NULL AS driver_payment_method,
                       NULL AS legacy_driver_name, NULL AS legacy_driver_phone,
                       NULL AS legacy_vehicle_number, NULL AS legacy_vehicle_model
                FROM bookings b
                WHERE b.id = ?
                FOR UPDATE
                """;
        List<Booking> results = jdbc.query(sql, new BookingRowMapper(), id);
        return results.isEmpty() ? null : results.get(0);
    }

    // Stores per-trip details and assigns only if the booking is still assignable.
    public int updateAssignment(long id,
                                String driverName,
                                String driverPhone,
                                String vehicleNumber,
                                String vehicleModel,
                                BigDecimal distanceKm,
                                BigDecimal suggestedFare,
                                BigDecimal agreedFare) {
        return jdbc.update(
            """
            UPDATE bookings
               SET assigned_driver_name = ?, assigned_driver_phone = ?,
                   assigned_vehicle_number = ?, assigned_vehicle_model = ?,
                   status = 'ASSIGNED',
                   distance_km = ?, suggested_fare = ?, agreed_fare = ?
             WHERE id = ? AND status IN ('ACCEPTED', 'POSTED')
            """,
            driverName, driverPhone, vehicleNumber, vehicleModel,
            distanceKm, suggestedFare, agreedFare,
            id
        );
    }

    // Updates driver payout, outstation bata and toll/parking note.
    // The controller enforces which booking statuses may be updated.
    // Null values for bata and note are stored as NULL (clearing is allowed).
    public void updatePayout(long id, BigDecimal driverPayout,
                             BigDecimal outstationBata, String tollParkingNote) {
        jdbc.update(
            """
            UPDATE bookings
               SET driver_payout = ?, outstation_bata = ?, toll_parking_note = ?
             WHERE id = ?
            """,
            driverPayout, outstationBata, tollParkingNote, id
        );
    }

    public int complete(long id,
                        BigDecimal agreedFare,
                        java.time.LocalDateTime actualEndTime,
                        BigDecimal extraCustomerCharge,
                        BigDecimal extraDriverPay,
                        BigDecimal toll,
                        BigDecimal parking,
                        int outstationBataDays) {
        return jdbc.update(
                """
                UPDATE bookings
                   SET agreed_fare = COALESCE(agreed_fare, ?),
                       actual_end_time = ?, extra_customer_charge = ?, extra_driver_pay = ?,
                       toll_amount = ?, parking_amount = ?, outstation_bata_days = ?,
                       status = 'COMPLETED'
                 WHERE id = ? AND status = 'ASSIGNED'
                """,
                agreedFare, actualEndTime, extraCustomerCharge, extraDriverPay,
                toll, parking, outstationBataDays, id
        );
    }

    public int completeLegacyRecord(long id,
                                   BigDecimal agreedFare,
                                   BigDecimal driverPayout,
                                   java.time.LocalDateTime actualEndTime,
                                   BigDecimal extraCustomerCharge,
                                   BigDecimal extraDriverPay,
                                   BigDecimal toll,
                                   BigDecimal parking,
                                   int outstationBataDays) {
        return jdbc.update("""
               UPDATE bookings
                  SET agreed_fare = COALESCE(agreed_fare, ?),
                      driver_payout = COALESCE(driver_payout, ?),
                      actual_end_time = ?, extra_customer_charge = ?,
                      extra_driver_pay = ?, toll_amount = ?, parking_amount = ?,
                      outstation_bata_days = ?
                WHERE id = ? AND status = 'COMPLETED'
                  AND actual_end_time IS NULL
                  AND extra_customer_charge IS NULL
                  AND extra_driver_pay IS NULL
                  AND toll_amount IS NULL
                  AND parking_amount IS NULL
                  AND outstation_bata_days IS NULL
               """,
               agreedFare, driverPayout, actualEndTime, extraCustomerCharge,
               extraDriverPay, toll, parking, outstationBataDays, id);
    }

    // Maps one SQL result row to a Booking object
    static class BookingRowMapper implements RowMapper<Booking> {
        @Override
        public Booking mapRow(ResultSet rs, int rowNum) throws SQLException {
            Booking b = new Booking();
            b.setId(rs.getLong("id"));
            b.setReference(rs.getString("reference"));
            b.setCustomerName(rs.getString("customer_name"));
            b.setPhone(rs.getString("phone"));
            b.setTripType(rs.getString("trip_type"));
            b.setPickup(rs.getString("pickup"));
            b.setDropLocation(rs.getString("drop_location"));

            // getTimestamp returns null safely for nullable columns
            var pickupTs = rs.getTimestamp("pickup_time");
            if (pickupTs != null) b.setPickupTime(pickupTs.toLocalDateTime());

            var endTs = rs.getTimestamp("expected_end_time");
            if (endTs != null) b.setExpectedEndTime(endTs.toLocalDateTime());

            b.setCarType(rs.getString("car_type"));
            b.setSource(rs.getString("source"));
            b.setStatus(rs.getString("status"));

            long driverId = rs.getLong("driver_id");
            if (!rs.wasNull()) b.setDriverId(driverId);

            long vehicleId = rs.getLong("vehicle_id");
            if (!rs.wasNull()) b.setVehicleId(vehicleId);

            var createdTs = rs.getTimestamp("created_at");
            if (createdTs != null) b.setCreatedAt(createdTs.toLocalDateTime());

            // Prefer per-trip snapshots, falling back to existing driver/vehicle rows.
            b.setDriverName(firstPresent(
                    rs.getString("assigned_driver_name"), rs.getString("legacy_driver_name")));
            b.setDriverPhone(firstPresent(
                    rs.getString("assigned_driver_phone"), rs.getString("legacy_driver_phone")));
            b.setVehicleNumber(firstPresent(
                    rs.getString("assigned_vehicle_number"), rs.getString("legacy_vehicle_number")));
            b.setVehicleModel(firstPresent(
                    rs.getString("assigned_vehicle_model"), rs.getString("legacy_vehicle_model")));

            // Phase 7a fare fields (BigDecimal — null-safe via getBigDecimal)
            b.setDistanceKm(rs.getBigDecimal("distance_km"));
            b.setSuggestedFare(rs.getBigDecimal("suggested_fare"));
            b.setAgreedFare(rs.getBigDecimal("agreed_fare"));

            // Phase 7b payout fields
            b.setDriverPayout(rs.getBigDecimal("driver_payout"));
            b.setOutstationBata(rs.getBigDecimal("outstation_bata"));
            b.setTollParkingNote(rs.getString("toll_parking_note"));

            var actualEndTs = rs.getTimestamp("actual_end_time");
            if (actualEndTs != null) b.setActualEndTime(actualEndTs.toLocalDateTime());
            b.setExtraCustomerCharge(rs.getBigDecimal("extra_customer_charge"));
            b.setExtraDriverPay(rs.getBigDecimal("extra_driver_pay"));
            b.setTollAmount(rs.getBigDecimal("toll_amount"));
            b.setParkingAmount(rs.getBigDecimal("parking_amount"));
            int bataDays = rs.getInt("outstation_bata_days");
            if (!rs.wasNull()) b.setOutstationBataDays(bataDays);

            if (b.getActualEndTime() != null) {
                TripCompletionCalculator.Totals totals = TripCompletionCalculator.calculate(
                        b.getAgreedFare(), b.getExtraCustomerCharge(), b.getDriverPayout(),
                        b.getExtraDriverPay(), b.getOutstationBata(),
                        b.getOutstationBataDays(), b.getTollAmount(), b.getParkingAmount());
                b.setTotalBata(totals.totalBata());
                b.setFinalBill(totals.finalBill());
                b.setCommission(totals.commission());
                b.setDriverAmountOwed(totals.driverAmountOwed());
            } else {
                // Legacy completed rows have no completion inputs; retain their original commission.
                CommissionCalculator.applyTo(b);
            }
            BigDecimal settledDriverAmount = rs.getBigDecimal("settled_driver_amount_owed");
            if (settledDriverAmount != null) b.setDriverAmountOwed(settledDriverAmount);
            b.setDriverPaymentStatus(rs.getString("driver_payment_status"));
            if (b.getDriverPaymentStatus() == null
                    && b.getActualEndTime() != null && b.getDriverAmountOwed() != null) {
                b.setDriverPaymentStatus("PENDING");
            }
            var paidDate = rs.getDate("driver_paid_date");
            if (paidDate != null) b.setDriverPaidDate(paidDate.toLocalDate());
            b.setDriverPaymentMethod(rs.getString("driver_payment_method"));

            return b;
        }

        private String firstPresent(String preferred, String fallback) {
            return preferred != null ? preferred : fallback;
        }
    }
}
