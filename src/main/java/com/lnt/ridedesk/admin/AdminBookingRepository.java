package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Repository
public class AdminBookingRepository {

    private final JdbcTemplate jdbc;

    public AdminBookingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Returns bookings filtered by optional status and/or date.
    // Builds the WHERE clause only for the filters that were actually provided.
    public List<Booking> findAll(String status, String date) {
        StringBuilder sql = new StringBuilder("""
                SELECT b.id, b.reference, b.customer_name, b.phone,
                       b.trip_type, b.pickup, b.drop_location,
                       b.pickup_time, b.expected_end_time, b.car_type,
                       b.source, b.status, b.driver_id, b.vehicle_id, b.created_at,
                       b.distance_km, b.suggested_fare, b.agreed_fare,
                       b.driver_payout, b.outstation_bata, b.toll_parking_note,
                       d.name AS driver_name, v.number AS vehicle_number
                FROM bookings b
                LEFT JOIN drivers d ON b.driver_id = d.id
                LEFT JOIN vehicles v ON b.vehicle_id = v.id
                """);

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

    // Returns one booking by ID, or null if not found.
    public Booking findById(long id) {
        String sql = """
                SELECT b.id, b.reference, b.customer_name, b.phone,
                       b.trip_type, b.pickup, b.drop_location,
                       b.pickup_time, b.expected_end_time, b.car_type,
                       b.source, b.status, b.driver_id, b.vehicle_id, b.created_at,
                       b.distance_km, b.suggested_fare, b.agreed_fare,
                       b.driver_payout, b.outstation_bata, b.toll_parking_note,
                       d.name AS driver_name, v.number AS vehicle_number
                FROM bookings b
                LEFT JOIN drivers d ON b.driver_id = d.id
                LEFT JOIN vehicles v ON b.vehicle_id = v.id
                WHERE b.id = ?
                """;
        List<Booking> results = jdbc.query(sql, new BookingRowMapper(), id);
        return results.isEmpty() ? null : results.get(0);
    }

    // Updates only the status column for a single booking row.
    public void updateStatus(long id, String newStatus) {
        jdbc.update("UPDATE bookings SET status = ? WHERE id = ?", newStatus, id);
    }

    // Locks and returns a booking row for update (used inside the assignment transaction).
    public Booking findByIdForUpdate(long id) {
        String sql = """
                SELECT b.id, b.reference, b.customer_name, b.phone,
                       b.trip_type, b.pickup, b.drop_location,
                       b.pickup_time, b.expected_end_time, b.car_type,
                       b.source, b.status, b.driver_id, b.vehicle_id, b.created_at,
                       b.distance_km, b.suggested_fare, b.agreed_fare,
                       b.driver_payout, b.outstation_bata, b.toll_parking_note,
                       d.name AS driver_name, v.number AS vehicle_number
                FROM bookings b
                LEFT JOIN drivers d ON b.driver_id = d.id
                LEFT JOIN vehicles v ON b.vehicle_id = v.id
                WHERE b.id = ?
                FOR UPDATE
                """;
        List<Booking> results = jdbc.query(sql, new BookingRowMapper(), id);
        return results.isEmpty() ? null : results.get(0);
    }

    // Counts active (ACCEPTED or ASSIGNED) trips for a driver that overlap the given window.
    // A window [pickup, end) overlaps another [p2, e2) when: NOT (end <= p2 OR pickup >= e2)
    // Excludes the booking being assigned (excludeId) so re-assigning doesn't block itself.
    // CANCELLED and COMPLETED trips are excluded so they never count as a clash.
    public int countDriverOverlaps(long driverId, LocalDateTime pickup, LocalDateTime end, long excludeId) {
        String sql = """
                SELECT COUNT(*) FROM bookings
                WHERE driver_id = ?
                  AND id != ?
                  AND status IN ('ACCEPTED','ASSIGNED')
                  AND NOT (expected_end_time <= ? OR pickup_time >= ?)
                """;
        Integer count = jdbc.queryForObject(sql, Integer.class, driverId, excludeId, pickup, end);
        return count == null ? 0 : count;
    }

    // Same overlap check for a vehicle.
    public int countVehicleOverlaps(long vehicleId, LocalDateTime pickup, LocalDateTime end, long excludeId) {
        String sql = """
                SELECT COUNT(*) FROM bookings
                WHERE vehicle_id = ?
                  AND id != ?
                  AND status IN ('ACCEPTED','ASSIGNED')
                  AND NOT (expected_end_time <= ? OR pickup_time >= ?)
                """;
        Integer count = jdbc.queryForObject(sql, Integer.class, vehicleId, excludeId, pickup, end);
        return count == null ? 0 : count;
    }

    // Sets driver, vehicle, end time, distance and fares; flips status to ASSIGNED.
    public void updateAssignment(long id, long driverId, long vehicleId,
                                 LocalDateTime endTime,
                                 BigDecimal distanceKm,
                                 BigDecimal suggestedFare,
                                 BigDecimal agreedFare) {
        jdbc.update(
            """
            UPDATE bookings
               SET driver_id = ?, vehicle_id = ?, expected_end_time = ?, status = 'ASSIGNED',
                   distance_km = ?, suggested_fare = ?, agreed_fare = ?
             WHERE id = ?
            """,
            driverId, vehicleId, endTime,
            distanceKm, suggestedFare, agreedFare,
            id
        );
    }

    // Updates driver payout, outstation bata and toll/parking note.
    // Can be called on ASSIGNED or COMPLETED bookings.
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

    // Maps one SQL result row to a Booking object
    private static class BookingRowMapper implements RowMapper<Booking> {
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

            // Extra display fields joined from drivers and vehicles
            b.setDriverName(rs.getString("driver_name"));
            b.setVehicleNumber(rs.getString("vehicle_number"));

            // Phase 7a fare fields (BigDecimal — null-safe via getBigDecimal)
            b.setDistanceKm(rs.getBigDecimal("distance_km"));
            b.setSuggestedFare(rs.getBigDecimal("suggested_fare"));
            b.setAgreedFare(rs.getBigDecimal("agreed_fare"));

            // Phase 7b payout fields
            b.setDriverPayout(rs.getBigDecimal("driver_payout"));
            b.setOutstationBata(rs.getBigDecimal("outstation_bata"));
            b.setTollParkingNote(rs.getString("toll_parking_note"));

            return b;
        }
    }
}
