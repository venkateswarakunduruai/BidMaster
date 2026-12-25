package com.bidlive.dto;

import jakarta.validation.constraints.NotNull;

public record CreatePaymentOrderRequest(
        @NotNull(message = "Auction ID is required")
        Long auctionId
) {}
