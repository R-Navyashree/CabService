package com.lnt.ridedesk.admin;

import java.time.LocalDateTime;

public record CompletionCorrectionEvent(
        long id,
        String ownerUsername,
        String reason,
        LocalDateTime correctedAt,
        CompletionCorrectionSnapshot before,
        CompletionCorrectionSnapshot after) {}
