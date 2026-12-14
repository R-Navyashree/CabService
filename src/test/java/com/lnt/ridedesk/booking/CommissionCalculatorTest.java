package com.lnt.ridedesk.booking;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CommissionCalculatorTest {

    @Test
    void calculatesCommissionAsAgreedFareMinusDriverPayout() {
        assertEquals(
                new BigDecimal("900.00"),
                CommissionCalculator.calculate(
                        new BigDecimal("1500.00"),
                        new BigDecimal("600.00")));
    }

    @Test
    void permitsNegativeCommissionForLosses() {
        assertEquals(
                new BigDecimal("-100.00"),
                CommissionCalculator.calculate(
                        new BigDecimal("500.00"),
                        new BigDecimal("600.00")));
    }

    @Test
    void returnsNullWhenCommissionCannotBeCalculated() {
        assertNull(CommissionCalculator.calculate(null, new BigDecimal("600.00")));
        assertNull(CommissionCalculator.calculate(new BigDecimal("1500.00"), null));
    }

    @Test
    void appliesCalculatedCommissionToBooking() {
        Booking booking = new Booking();
        booking.setAgreedFare(new BigDecimal("1500.00"));
        booking.setDriverPayout(new BigDecimal("600.00"));

        CommissionCalculator.applyTo(booking);

        assertEquals(new BigDecimal("900.00"), booking.getCommission());
    }
}
