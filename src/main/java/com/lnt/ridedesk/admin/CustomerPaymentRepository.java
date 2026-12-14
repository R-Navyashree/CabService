package com.lnt.ridedesk.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

@Repository
public class CustomerPaymentRepository {

    private final JdbcTemplate jdbc;

    public CustomerPaymentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public BookingPayment insert(BookingPayment payment) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        PreparedStatementCreator statementCreator = connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    """
                    INSERT INTO booking_payments
                        (booking_id, payment_type, amount, method, payment_date,
                         note, reversal_of_payment_id, reason)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, payment.bookingId());
            statement.setString(2, payment.paymentType());
            statement.setBigDecimal(3, payment.amount());
            statement.setString(4, payment.method());
            statement.setDate(5, Date.valueOf(payment.paymentDate()));
            statement.setString(6, payment.note());
            if (payment.reversalOfPaymentId() == null) {
                statement.setNull(7, java.sql.Types.BIGINT);
            } else {
                statement.setLong(7, payment.reversalOfPaymentId());
            }
            statement.setString(8, payment.reason());
            return statement;
        };
        jdbc.update(statementCreator, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) throw new IllegalStateException("The saved payment did not return an ID.");
        return new BookingPayment(key.longValue(), payment.bookingId(), payment.paymentType(),
                payment.amount(), payment.method(), payment.paymentDate(), payment.note(),
                payment.reversalOfPaymentId(), payment.reason());
    }

    public List<BookingPayment> findByBookingId(long bookingId) {
        return jdbc.query(paymentSelect() + " WHERE booking_id = ? ORDER BY id",
                (rs, rowNum) -> mapPayment(rs), bookingId);
    }

    public List<BookingPayment> findByBookingIds(List<Long> bookingIds) {
        if (bookingIds.isEmpty()) return List.of();
        String placeholders = String.join(",", java.util.Collections.nCopies(bookingIds.size(), "?"));
        return jdbc.query(paymentSelect() + " WHERE booking_id IN (" + placeholders + ") ORDER BY id",
                (rs, rowNum) -> mapPayment(rs), bookingIds.toArray());
    }

    public BookingPayment findByIdForBooking(long paymentId, long bookingId) {
        List<BookingPayment> results = jdbc.query(
                paymentSelect() + " WHERE id = ? AND booking_id = ? FOR UPDATE",
                (rs, rowNum) -> mapPayment(rs), paymentId, bookingId);
        return results.isEmpty() ? null : results.get(0);
    }

    public boolean hasReversal(long paymentId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM booking_payments WHERE reversal_of_payment_id = ?",
                Integer.class, paymentId);
        return count != null && count > 0;
    }

    private String paymentSelect() {
        return """
                SELECT id, booking_id, payment_type, amount, method, payment_date,
                       note, reversal_of_payment_id, reason
                FROM booking_payments
                """;
    }

    private BookingPayment mapPayment(java.sql.ResultSet rs) throws java.sql.SQLException {
        long reversalId = rs.getLong("reversal_of_payment_id");
        Long reversalOf = rs.wasNull() ? null : reversalId;
        return new BookingPayment(
                rs.getLong("id"),
                rs.getLong("booking_id"),
                rs.getString("payment_type"),
                rs.getBigDecimal("amount"),
                rs.getString("method"),
                rs.getDate("payment_date").toLocalDate(),
                rs.getString("note"),
                reversalOf,
                rs.getString("reason"));
    }
}
