package com.lnt.ridedesk.admin;

import java.time.LocalDateTime;

public record FeedbackTokenRecord(long bookingId,
                                  LocalDateTime expiresAt,
                                  LocalDateTime usedAt) {}
