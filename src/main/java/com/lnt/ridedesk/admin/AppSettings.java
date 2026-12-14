package com.lnt.ridedesk.admin;

public record AppSettings(String businessName,
                          String businessContact,
                          int unfilledAlertMinutes) {}
