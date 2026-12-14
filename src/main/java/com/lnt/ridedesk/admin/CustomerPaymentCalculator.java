package com.lnt.ridedesk.admin;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class CustomerPaymentCalculator {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private CustomerPaymentCalculator() {}

    public static Summary calculate(BigDecimal amountDue, List<BookingPayment> payments) {
        Objects.requireNonNull(payments, "Payments are required.");
        if (amountDue != null && amountDue.compareTo(ZERO) < 0) {
            throw new IllegalArgumentException("Amount due cannot be negative.");
        }

        BigDecimal amountReceived = ZERO;
        Map<Long, BigDecimal> effectsById = new HashMap<>();
        for (BookingPayment payment : payments) {
            if (payment.amount() == null || payment.amount().compareTo(ZERO) < 0) {
                throw new IllegalArgumentException("Payment amounts cannot be negative.");
            }

            BigDecimal effect;
            if (payment.reversalOfPaymentId() != null) {
                effect = effectsById.get(payment.reversalOfPaymentId());
                if (effect == null) {
                    throw new IllegalArgumentException("Reversal refers to a missing payment.");
                }
                effect = effect.negate();
            } else if ("REFUND".equals(payment.paymentType())) {
                effect = payment.amount().negate();
            } else {
                effect = payment.amount();
            }

            amountReceived = amountReceived.add(effect);
            if (payment.id() != null) effectsById.put(payment.id(), effect);
        }

        if (amountDue == null) return new Summary(amountReceived, null, null);
        BigDecimal balanceDue = amountDue.subtract(amountReceived);
        String status;
        if (amountDue.compareTo(ZERO) == 0 || amountReceived.compareTo(amountDue) >= 0) {
            status = "PAID";
        } else if (amountReceived.compareTo(ZERO) <= 0) {
            status = "UNPAID";
        } else {
            status = "PART_PAID";
        }
        return new Summary(amountReceived, balanceDue, status);
    }

    public record Summary(BigDecimal amountReceived, BigDecimal balanceDue, String status) {}
}
