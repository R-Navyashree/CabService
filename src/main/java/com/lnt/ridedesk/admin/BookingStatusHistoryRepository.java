package com.lnt.ridedesk.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class BookingStatusHistoryRepository {

    private final JdbcTemplate jdbc;

    public BookingStatusHistoryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void record(long bookingId,
                       String fromStatus,
                       String toStatus,
                       String ownerUsername,
                       String note) {
        jdbc.update("""
                INSERT INTO booking_status_history
                    (booking_id, from_status, to_status, changed_at, owner_username, note)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                bookingId, fromStatus, toStatus, LocalDateTime.now(), ownerUsername, note);
    }

    public List<BookingStatusEvent> findByBookingId(long bookingId) {
        return jdbc.query("""
                SELECT from_status, to_status, changed_at, owner_username, note
                  FROM booking_status_history
                 WHERE booking_id = ?
                 ORDER BY id
                """,
                (rs, rowNum) -> {
                    var changed = rs.getTimestamp("changed_at");
                    return new BookingStatusEvent(
                            rs.getString("from_status"),
                            rs.getString("to_status"),
                            changed == null ? null : changed.toLocalDateTime(),
                            rs.getString("owner_username"),
                            rs.getString("note"));
                },
                bookingId);
    }

    public Map<Long, LocalDateTime> latestTransitionsTo(List<Long> bookingIds, String toStatus) {
        if (bookingIds.isEmpty()) return Map.of();
        String placeholders = String.join(",", java.util.Collections.nCopies(bookingIds.size(), "?"));
        List<Object> parameters = new ArrayList<>();
        parameters.add(toStatus);
        parameters.addAll(bookingIds);
        Map<Long, LocalDateTime> latest = new HashMap<>();
        jdbc.query("""
                SELECT booking_id, MAX(changed_at) AS changed_at
                  FROM booking_status_history
                 WHERE to_status = ? AND booking_id IN (""" + placeholders + """
                 )
                 GROUP BY booking_id
                """,
                rs -> {
                    var changed = rs.getTimestamp("changed_at");
                    if (changed != null) {
                        latest.put(rs.getLong("booking_id"), changed.toLocalDateTime());
                    }
                },
                parameters.toArray());
        return latest;
    }
}
