package com.lnt.ridedesk.admin;

public record CustomerPaymentResult(BookingPayment payment,
                                    CustomerPaymentCalculator.Summary summary) {}
