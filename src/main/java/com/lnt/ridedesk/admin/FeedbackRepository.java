package com.lnt.ridedesk.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public class FeedbackRepository {

    private final JdbcTemplate jdbc;

    public FeedbackRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insertToken(long bookingId, String tokenHash, LocalDateTime expiresAt) {
        jdbc.update("""
                INSERT INTO feedback_tokens (booking_id, token_hash, expires_at)
                VALUES (?, ?, ?)
                """, bookingId, tokenHash, expiresAt);
    }

    public FeedbackTokenRecord findTokenForUpdate(String tokenHash) {
        List<FeedbackTokenRecord> tokens = jdbc.query("""
                SELECT booking_id, expires_at, used_at
                  FROM feedback_tokens
                 WHERE token_hash = ?
                 FOR UPDATE
                """,
                (rs, rowNum) -> {
                    var expires = rs.getTimestamp("expires_at");
                    var used = rs.getTimestamp("used_at");
                    return new FeedbackTokenRecord(
                            rs.getLong("booking_id"),
                            expires == null ? null : expires.toLocalDateTime(),
                            used == null ? null : used.toLocalDateTime());
                },
                tokenHash);
        return tokens.isEmpty() ? null : tokens.get(0);
    }

    public FeedbackTokenRecord findToken(String tokenHash) {
        List<FeedbackTokenRecord> tokens = jdbc.query("""
                SELECT booking_id, expires_at, used_at
                  FROM feedback_tokens
                 WHERE token_hash = ?
                """,
                (rs, rowNum) -> {
                    var expires = rs.getTimestamp("expires_at");
                    var used = rs.getTimestamp("used_at");
                    return new FeedbackTokenRecord(
                            rs.getLong("booking_id"),
                            expires == null ? null : expires.toLocalDateTime(),
                            used == null ? null : used.toLocalDateTime());
                },
                tokenHash);
        return tokens.isEmpty() ? null : tokens.get(0);
    }

    public boolean hasFeedback(long bookingId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM booking_feedback WHERE booking_id = ?",
                Integer.class, bookingId);
        return count != null && count > 0;
    }

    public void insertFeedback(long bookingId, int rating, String comment, LocalDateTime submittedAt) {
        jdbc.update("""
                INSERT INTO booking_feedback (booking_id, rating, comment, submitted_at)
                VALUES (?, ?, ?, ?)
                """, bookingId, rating, comment, submittedAt);
    }

    public int markTokenUsed(String tokenHash, LocalDateTime usedAt) {
        return jdbc.update("""
                UPDATE feedback_tokens
                   SET used_at = ?
                 WHERE token_hash = ? AND used_at IS NULL
                """, usedAt, tokenHash);
    }

    public BookingFeedback findFeedback(long bookingId) {
        List<BookingFeedback> feedback = jdbc.query("""
                SELECT booking_id, rating, comment, submitted_at
                  FROM booking_feedback
                 WHERE booking_id = ?
                """,
                (rs, rowNum) -> {
                    var submitted = rs.getTimestamp("submitted_at");
                    return new BookingFeedback(
                            rs.getLong("booking_id"),
                            rs.getInt("rating"),
                            rs.getString("comment"),
                            submitted == null ? null : submitted.toLocalDateTime());
                },
                bookingId);
        return feedback.isEmpty() ? null : feedback.get(0);
    }
}
