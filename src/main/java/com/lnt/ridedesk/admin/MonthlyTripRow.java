package com.lnt.ridedesk.admin;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MonthlyTripRow(Long id,
                             String reference,
                             LocalDateTime pickupTime,
                             String status,
                             String tripType,
                             String source,
                             String driverName,
                             BigDecimal finalBill,
                             BigDecimal commission,
                             BigDecimal balanceDue) {}
