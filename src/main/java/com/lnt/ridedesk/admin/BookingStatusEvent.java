package com.lnt.ridedesk.admin;

import java.time.LocalDateTime;

public record BookingStatusEvent(String fromStatus,
                                String toStatus,
                                LocalDateTime changedAt,
                                String ownerUsername,
                                String note) {}
