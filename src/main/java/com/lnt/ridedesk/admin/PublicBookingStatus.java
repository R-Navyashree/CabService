package com.lnt.ridedesk.admin;

import java.time.LocalDate;

public record PublicBookingStatus(String status, LocalDate tripDate) {}
