package com.bidlive.dto;

import jakarta.validation.constraints.NotBlank;

public record UserStatusRequest(
        @NotBlank(message = "Account status is required")
        String accountStatus
) {}
