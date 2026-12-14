package com.lnt.ridedesk.admin;

import java.time.LocalDateTime;

public record BookingFeedback(long bookingId,
                              int rating,
                              String comment,
                              LocalDateTime submittedAt) {}
