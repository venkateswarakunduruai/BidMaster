package com.bidlive.dto;

public record AuthResponse(
        String token,
        UserDto user
) {}
