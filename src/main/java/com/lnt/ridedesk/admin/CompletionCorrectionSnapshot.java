package com.lnt.ridedesk.admin;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CompletionCorrectionSnapshot(
        BigDecimal agreedFare,
        BigDecimal driverPayout,
        LocalDateTime actualEndTime,
        BigDecimal extraCustomerCharge,
        BigDecimal extraDriverPay,
        BigDecimal toll,
        BigDecimal parking,
        Integer outstationBataDays) {}
