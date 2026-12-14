package com.lnt.ridedesk.admin;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BookingPayment(Long id,
                             long bookingId,
                             String paymentType,
                             BigDecimal amount,
                             String method,
                             LocalDate paymentDate,
                             String note,
                             Long reversalOfPaymentId,
                             String reason) {}
