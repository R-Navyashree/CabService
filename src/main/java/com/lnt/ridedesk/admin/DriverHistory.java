package com.lnt.ridedesk.admin;

import java.time.LocalDate;

public record DriverHistory(long completedTrips,
                            long cancelledAfterAssignment,
                            LocalDate lastTripDate,
                            String ownerNote) {}
