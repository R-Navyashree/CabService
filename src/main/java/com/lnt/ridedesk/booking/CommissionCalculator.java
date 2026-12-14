package com.lnt.ridedesk.booking;

import java.math.BigDecimal;

// Single place for the commission formula.
// Reports, CSV export, and any future feature call this — the formula never duplicates.
//
// Formula: commission = agreed_fare - driver_payout
// Bata is a separate cost the owner tracks but does NOT reduce commission.
// A negative result means the owner paid out more than the fare — a loss.
// Callers decide how to display a negative value (e.g. show in red).
public final class CommissionCalculator {

    private CommissionCalculator() {} // utility class

    // Returns null when either value is absent (commission cannot be known yet).
    // Returns a negative BigDecimal when payout exceeds fare — this is allowed.
    public static BigDecimal calculate(BigDecimal agreedFare, BigDecimal driverPayout) {
        if (agreedFare == null || driverPayout == null) return null;
        return agreedFare.subtract(driverPayout);
    }

    // Convenience: apply to a Booking and set its commission field.
    public static void applyTo(Booking booking) {
        booking.setCommission(calculate(booking.getAgreedFare(), booking.getDriverPayout()));
    }
}
