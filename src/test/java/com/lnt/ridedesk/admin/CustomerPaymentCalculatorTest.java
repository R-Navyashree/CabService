package com.lnt.ridedesk.admin;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CustomerPaymentCalculatorTest {

    @Test
    void calculatesPartPaymentAndBalance() {
        CustomerPaymentCalculator.Summary summary = CustomerPaymentCalculator.calculate(
                new BigDecimal("6400.00"),
                List.of(payment(1L, "ADVANCE", "2000.00", null)));

        assertEquals(new BigDecimal("2000.00"), summary.amountReceived());
        assertEquals(new BigDecimal("4400.00"), summary.balanceDue());
        assertEquals("PART_PAID", summary.status());
    }

    @Test
    void calculatesFullPayment() {
        CustomerPaymentCalculator.Summary summary = CustomerPaymentCalculator.calculate(
                new BigDecimal("6400.00"),
                List.of(payment(1L, "ADVANCE", "2000.00", null),
                        payment(2L, "BALANCE", "4400.00", null)));

        assertEquals(new BigDecimal("6400.00"), summary.amountReceived());
        assertEquals(new BigDecimal("0.00"), summary.balanceDue());
        assertEquals("PAID", summary.status());
    }

    @Test
    void refundsReduceNetReceivedAndRestoreBalanceDue() {
        CustomerPaymentCalculator.Summary summary = CustomerPaymentCalculator.calculate(
                new BigDecimal("6400.00"),
                List.of(payment(1L, "ADVANCE", "2000.00", null),
                        payment(2L, "REFUND", "500.00", null)));

        assertEquals(new BigDecimal("1500.00"), summary.amountReceived());
        assertEquals(new BigDecimal("4900.00"), summary.balanceDue());
        assertEquals("PART_PAID", summary.status());
    }

    @Test
    void reversalOffsetsTheOriginalEntryWithoutEditingIt() {
        CustomerPaymentCalculator.Summary summary = CustomerPaymentCalculator.calculate(
                new BigDecimal("6400.00"),
                List.of(payment(1L, "ADVANCE", "2000.00", null),
                        payment(2L, "ADVANCE", "2000.00", 1L)));

        assertEquals(new BigDecimal("0.00"), summary.amountReceived());
        assertEquals(new BigDecimal("6400.00"), summary.balanceDue());
        assertEquals("UNPAID", summary.status());
    }

    @Test
    void leavesStatusAndBalanceUnavailableWhenThereIsNoKnownDue() {
        CustomerPaymentCalculator.Summary summary =
                CustomerPaymentCalculator.calculate(null, List.of());

        assertEquals(new BigDecimal("0"), summary.amountReceived());
        assertNull(summary.balanceDue());
        assertNull(summary.status());
    }

    private BookingPayment payment(Long id, String type, String amount, Long reversalOf) {
        return new BookingPayment(id, 1L, type, new BigDecimal(amount), "CASH",
                LocalDate.of(2026, 12, 14), null, reversalOf, null);
    }
}
