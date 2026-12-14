package com.lnt.ridedesk.admin;

import java.math.BigDecimal;
import java.util.List;

public record CustomerPaymentHistory(List<BookingPayment> payments,
                                     BigDecimal amountDue,
                                     CustomerPaymentCalculator.Summary summary) {}
