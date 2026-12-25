package com.bidlive.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
        Long id,
        Long auctionId,
        String productName,
        Long winnerId,
        BigDecimal amount,
        String razorpayOrderId,
        String razorpayPaymentId,
        String status,
        Instant createdAt,
        Instant updatedAt
) {}
