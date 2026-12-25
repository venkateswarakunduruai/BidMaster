package com.bidlive.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record BidRequest(
        @NotNull(message = "Bid amount is required")
        @DecimalMin(value = "1.00", message = "Bid amount must be positive")
        BigDecimal bidAmount,

        String idempotencyKey
) {}
