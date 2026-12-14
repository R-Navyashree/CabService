package com.lnt.ridedesk.admin;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DriverSettlement(long bookingId,
                               BigDecimal amountOwed,
                               String status,
                               LocalDate paidDate,
                               String method) {}
