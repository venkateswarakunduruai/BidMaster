package com.bidlive.dto;

import java.time.Instant;

public record NotificationResponse(
        Long id,
        String message,
        boolean read,
        Instant createdAt
) {}
