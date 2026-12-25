package com.bidlive.dto;

import java.time.Instant;

public record UserDto(
        Long id,
        String name,
        String email,
        String role,
        String accountStatus,
        Instant createdAt
) {}
