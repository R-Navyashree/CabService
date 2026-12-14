package com.lnt.ridedesk.booking;

import java.math.BigDecimal;
import java.util.Objects;

public final class TripCompletionCalculator {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private TripCompletionCalculator() {}

    public static Totals calculate(BigDecimal agreedFare,
                                   BigDecimal extraCustomerCharge,
                                   BigDecimal driverPayout,
                                   BigDecimal extraDriverPay,
                                   BigDecimal perDayBata,
                                   int bataDays,
                                   BigDecimal toll,
                                   BigDecimal parking) {
        Objects.requireNonNull(agreedFare, "Agreed fare is required.");
        Objects.requireNonNull(extraCustomerCharge, "Extra customer charge is required.");
        Objects.requireNonNull(driverPayout, "Driver payout is required.");
        Objects.requireNonNull(extraDriverPay, "Extra driver pay is required.");
        Objects.requireNonNull(toll, "Toll is required.");
        Objects.requireNonNull(parking, "Parking is required.");
        if (bataDays < 0) throw new IllegalArgumentException("Bata days cannot be negative.");

        BigDecimal totalBata = perDayBata == null
                ? ZERO : perDayBata.multiply(BigDecimal.valueOf(bataDays));
        BigDecimal finalBill = agreedFare.add(extraCustomerCharge)
                .add(toll).add(parking).add(totalBata);
        BigDecimal commission = agreedFare.add(extraCustomerCharge)
                .subtract(driverPayout.add(extraDriverPay));
        BigDecimal driverAmountOwed = driverPayout.add(extraDriverPay)
                .add(toll).add(parking).add(totalBata);
        return new Totals(totalBata, finalBill, commission, driverAmountOwed);
    }

    public record Totals(BigDecimal totalBata,
                         BigDecimal finalBill,
                         BigDecimal commission,
                         BigDecimal driverAmountOwed) {}
}
