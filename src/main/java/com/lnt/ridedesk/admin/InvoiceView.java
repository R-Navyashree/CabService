package com.lnt.ridedesk.admin;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record InvoiceView(String invoiceNumber,
                          String businessName,
                          String businessContact,
                          String customerName,
                          String reference,
                          String tripType,
                          String pickup,
                          String dropLocation,
                          LocalDateTime pickupTime,
                          String carType,
                          BigDecimal agreedFare,
                          BigDecimal extraCustomerCharge,
                          BigDecimal toll,
                          BigDecimal parking,
                          BigDecimal bata,
                          BigDecimal finalBill,
                          BigDecimal amountReceived,
                          BigDecimal balanceDue) {}
