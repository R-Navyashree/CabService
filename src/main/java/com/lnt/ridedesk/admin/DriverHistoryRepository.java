package com.lnt.ridedesk.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class DriverHistoryRepository {

    private final JdbcTemplate jdbc;

    public DriverHistoryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public DriverHistory find(String phone) {
        return jdbc.queryForObject("""
                SELECT
                    (SELECT COUNT(*) FROM bookings b
                      WHERE b.assigned_driver_phone = ?
                        AND b.status = 'COMPLETED') AS completed_trips,
                    (SELECT COUNT(DISTINCT b.id)
                       FROM bookings b
                       JOIN booking_status_history h ON h.booking_id = b.id
                      WHERE b.assigned_driver_phone = ?
                        AND b.status = 'CANCELLED'
                        AND h.from_status = 'ASSIGNED'
                        AND h.to_status = 'CANCELLED') AS cancelled_after_assignment,
                    (SELECT MAX(DATE(b.pickup_time)) FROM bookings b
                      WHERE b.assigned_driver_phone = ?
                        AND b.status IN ('COMPLETED', 'CANCELLED')) AS last_trip_date,
                    (SELECT n.owner_note FROM saved_driver_notes n
                      WHERE n.phone = ?) AS owner_note
                """,
                (rs, rowNum) -> {
                    var date = rs.getDate("last_trip_date");
                    return new DriverHistory(
                            rs.getLong("completed_trips"),
                            rs.getLong("cancelled_after_assignment"),
                            date == null ? null : date.toLocalDate(),
                            rs.getString("owner_note"));
                },
                phone, phone, phone, phone);
    }

    public void saveNote(String phone, String note) {
        if (note == null) {
            jdbc.update("DELETE FROM saved_driver_notes WHERE phone = ?", phone);
            return;
        }
        jdbc.update("""
                INSERT INTO saved_driver_notes (phone, owner_note)
                VALUES (?, ?)
                ON DUPLICATE KEY UPDATE owner_note = VALUES(owner_note)
                """, phone, note);
    }
}
