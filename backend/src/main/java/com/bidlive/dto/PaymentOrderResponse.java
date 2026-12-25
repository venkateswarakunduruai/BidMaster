package com.bidlive.dto;

import java.math.BigDecimal;

public record PaymentOrderResponse(
        Long paymentId,
        Long auctionId,
        String productName,
        String razorpayOrderId,
        String razorpayKeyId,
        BigDecimal amount,
        long amountInPaise,
        String currency,
        String status,
        boolean simulationMode
) {}
