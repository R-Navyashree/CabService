package com.lnt.ridedesk.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class CompletionCorrectionRepository {

    private final JdbcTemplate jdbc;

    public CompletionCorrectionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void record(long bookingId,
                       String ownerUsername,
                       String reason,
                       LocalDateTime correctedAt,
                       CompletionCorrectionSnapshot before,
                       CompletionCorrectionSnapshot after) {
        jdbc.update("""
                INSERT INTO booking_completion_corrections (
                    booking_id, owner_username, reason, corrected_at,
                    previous_agreed_fare, corrected_agreed_fare,
                    previous_driver_payout, corrected_driver_payout,
                    previous_actual_end_time, corrected_actual_end_time,
                    previous_extra_customer_charge, corrected_extra_customer_charge,
                    previous_extra_driver_pay, corrected_extra_driver_pay,
                    previous_toll_amount, corrected_toll_amount,
                    previous_parking_amount, corrected_parking_amount,
                    previous_outstation_bata_days, corrected_outstation_bata_days
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                bookingId, ownerUsername, reason, Timestamp.valueOf(correctedAt),
                before.agreedFare(), after.agreedFare(),
                before.driverPayout(), after.driverPayout(),
                timestamp(before.actualEndTime()), Timestamp.valueOf(after.actualEndTime()),
                before.extraCustomerCharge(), after.extraCustomerCharge(),
                before.extraDriverPay(), after.extraDriverPay(),
                before.toll(), after.toll(),
                before.parking(), after.parking(),
                before.outstationBataDays(), after.outstationBataDays());
    }

    public List<CompletionCorrectionEvent> findByBookingId(long bookingId) {
        return jdbc.query("""
                SELECT id, owner_username, reason, corrected_at,
                       previous_agreed_fare, corrected_agreed_fare,
                       previous_driver_payout, corrected_driver_payout,
                       previous_actual_end_time, corrected_actual_end_time,
                       previous_extra_customer_charge, corrected_extra_customer_charge,
                       previous_extra_driver_pay, corrected_extra_driver_pay,
                       previous_toll_amount, corrected_toll_amount,
                       previous_parking_amount, corrected_parking_amount,
                       previous_outstation_bata_days, corrected_outstation_bata_days
                  FROM booking_completion_corrections
                 WHERE booking_id = ?
                 ORDER BY id
                """,
                (rs, rowNum) -> {
                    Timestamp correctedAt = rs.getTimestamp("corrected_at");
                    Timestamp previousEnd = rs.getTimestamp("previous_actual_end_time");
                    Timestamp correctedEnd = rs.getTimestamp("corrected_actual_end_time");
                    int previousBataDays = rs.getInt("previous_outstation_bata_days");
                    Integer previousBata = rs.wasNull() ? null : previousBataDays;
                    return new CompletionCorrectionEvent(
                            rs.getLong("id"),
                            rs.getString("owner_username"),
                            rs.getString("reason"),
                            correctedAt == null ? null : correctedAt.toLocalDateTime(),
                            new CompletionCorrectionSnapshot(
                                    rs.getBigDecimal("previous_agreed_fare"),
                                    rs.getBigDecimal("previous_driver_payout"),
                                    previousEnd == null ? null : previousEnd.toLocalDateTime(),
                                    rs.getBigDecimal("previous_extra_customer_charge"),
                                    rs.getBigDecimal("previous_extra_driver_pay"),
                                    rs.getBigDecimal("previous_toll_amount"),
                                    rs.getBigDecimal("previous_parking_amount"),
                                    previousBata),
                            new CompletionCorrectionSnapshot(
                                    rs.getBigDecimal("corrected_agreed_fare"),
                                    rs.getBigDecimal("corrected_driver_payout"),
                                    correctedEnd == null ? null : correctedEnd.toLocalDateTime(),
                                    rs.getBigDecimal("corrected_extra_customer_charge"),
                                    rs.getBigDecimal("corrected_extra_driver_pay"),
                                    rs.getBigDecimal("corrected_toll_amount"),
                                    rs.getBigDecimal("corrected_parking_amount"),
                                    rs.getInt("corrected_outstation_bata_days")));
                },
                bookingId);
    }

    private Timestamp timestamp(LocalDateTime value) {
        return value == null ? null : Timestamp.valueOf(value);
    }
}
