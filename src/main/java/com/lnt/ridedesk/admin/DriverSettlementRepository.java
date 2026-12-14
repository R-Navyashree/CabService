package com.lnt.ridedesk.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Repository
public class DriverSettlementRepository {

    private final JdbcTemplate jdbc;

    public DriverSettlementRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public DriverSettlement findByBookingId(long bookingId) {
        List<DriverSettlement> rows = jdbc.query(
                select() + " WHERE booking_id = ?",
                (rs, rowNum) -> mapSettlement(rs), bookingId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Map<Long, DriverSettlement> findByBookingIds(List<Long> bookingIds) {
        if (bookingIds.isEmpty()) return Map.of();
        String placeholders = String.join(",", Collections.nCopies(bookingIds.size(), "?"));
        List<DriverSettlement> settlements = jdbc.query(
                select() + " WHERE booking_id IN (" + placeholders + ")",
                (rs, rowNum) -> mapSettlement(rs), bookingIds.toArray());
        return settlements.stream().collect(Collectors.toMap(
                DriverSettlement::bookingId, settlement -> settlement));
    }

    public void createPending(long bookingId, java.math.BigDecimal amountOwed) {
        jdbc.update(
                """
                INSERT INTO driver_settlements (booking_id, amount_owed, status)
                VALUES (?, ?, 'PENDING')
                """,
                bookingId, amountOwed);
    }

    public void createPendingIfAbsent(long bookingId, java.math.BigDecimal amountOwed) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM driver_settlements WHERE booking_id = ?",
                Integer.class, bookingId);
        if (count == null || count == 0) createPending(bookingId, amountOwed);
    }

    public int updatePendingAmount(long bookingId, java.math.BigDecimal amountOwed) {
        return jdbc.update(
                """
                UPDATE driver_settlements
                   SET amount_owed = ?
                 WHERE booking_id = ? AND status = 'PENDING'
                """,
                amountOwed, bookingId);
    }

    public int markPaid(long bookingId, java.math.BigDecimal amountOwed,
                        java.time.LocalDate paidDate, String method) {
        return jdbc.update(
                """
                UPDATE driver_settlements
                   SET amount_owed = ?, status = 'PAID', paid_date = ?, method = ?
                 WHERE booking_id = ? AND status = 'PENDING'
                """,
                amountOwed, Date.valueOf(paidDate), method, bookingId);
    }

    private String select() {
        return """
                SELECT booking_id, amount_owed, status, paid_date, method
                FROM driver_settlements
                """;
    }

    private DriverSettlement mapSettlement(java.sql.ResultSet rs) throws java.sql.SQLException {
        Date paidDate = rs.getDate("paid_date");
        return new DriverSettlement(
                rs.getLong("booking_id"),
                rs.getBigDecimal("amount_owed"),
                rs.getString("status"),
                paidDate == null ? null : paidDate.toLocalDate(),
                rs.getString("method"));
    }
}
