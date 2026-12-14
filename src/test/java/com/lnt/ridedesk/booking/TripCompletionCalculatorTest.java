package com.lnt.ridedesk.booking;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TripCompletionCalculatorTest {

    @Test
    void calculatesTheSixThousandFourHundredFareExample() {
        TripCompletionCalculator.Totals totals = TripCompletionCalculator.calculate(
                new BigDecimal("6400.00"),
                BigDecimal.ZERO,
                new BigDecimal("1200.00"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                0,
                BigDecimal.ZERO,
                BigDecimal.ZERO);

        assertEquals(new BigDecimal("6400.00"), totals.finalBill());
        assertEquals(new BigDecimal("5200.00"), totals.commission());
        assertEquals(new BigDecimal("1200.00"), totals.driverAmountOwed());
    }

    @Test
    void calculatesFinalBillAndCommissionWithPassThroughsExcludedFromCommission() {
        TripCompletionCalculator.Totals totals = TripCompletionCalculator.calculate(
                new BigDecimal("1000.00"),
                new BigDecimal("200.00"),
                new BigDecimal("1400.00"),
                new BigDecimal("100.00"),
                new BigDecimal("80.00"),
                2,
                new BigDecimal("60.00"),
                new BigDecimal("40.00"));

        assertEquals(new BigDecimal("160.00"), totals.totalBata());
        assertEquals(new BigDecimal("1460.00"), totals.finalBill());
        assertEquals(new BigDecimal("-300.00"), totals.commission());
        assertEquals(new BigDecimal("1760.00"), totals.driverAmountOwed());
    }
}
