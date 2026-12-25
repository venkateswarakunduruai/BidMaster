package com.bidlive.dto;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AuctionRequest(
        @NotBlank(message = "Product name is required")
        @Size(min = 2, max = 180, message = "Product name must be 2-180 characters")
        String productName,

        @NotBlank(message = "Description is required")
        @Size(min = 5, max = 5000, message = "Description must be at least 5 characters")
        String description,

        @NotBlank(message = "Category is required")
        String category,

        @Size(max = 600, message = "Image URL too long")
        String imageUrl,

        @NotNull(message = "Starting price is required")
        @DecimalMin(value = "1.00", message = "Starting price must be at least 1.00")
        BigDecimal startingPrice,

        @NotNull(message = "Minimum increment is required")
        @DecimalMin(value = "1.00", message = "Minimum increment must be at least 1.00")
        BigDecimal minimumIncrement,

        @NotNull(message = "Start time is required")
        Instant startTime,

        @NotNull(message = "End time is required")
        Instant endTime,

        Boolean featured
) {}
