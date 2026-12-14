package com.lnt.ridedesk.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class PublicStatusRepository {

    private final JdbcTemplate jdbc;

    public PublicStatusRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public PublicBookingStatus findByReferenceAndPhone(String reference, String phone) {
        List<PublicBookingStatus> results = jdbc.query("""
                SELECT status, DATE(pickup_time) AS trip_date
                  FROM bookings
                 WHERE reference = ? AND phone = ?
                """,
                (rs, rowNum) -> {
                    var date = rs.getDate("trip_date");
                    return new PublicBookingStatus(
                            rs.getString("status"), date == null ? null : date.toLocalDate());
                },
                reference, phone);
        return results.isEmpty() ? null : results.get(0);
    }

    public CancellableBooking findForCancellation(String reference, String phone) {
        List<CancellableBooking> results = jdbc.query("""
                SELECT id, status
                  FROM bookings
                 WHERE reference = ? AND phone = ?
                 FOR UPDATE
                """,
                (rs, rowNum) -> new CancellableBooking(
                        rs.getLong("id"), rs.getString("status")),
                reference, phone);
        return results.isEmpty() ? null : results.get(0);
    }

    public boolean markCancelled(long bookingId, String expectedStatus) {
        return jdbc.update("""
                UPDATE bookings
                   SET status = 'CANCELLED'
                 WHERE id = ? AND status = ?
                """, bookingId, expectedStatus) == 1;
    }

    public record CancellableBooking(long id, String status) {}
}
