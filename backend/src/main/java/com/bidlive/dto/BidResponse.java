package com.bidlive.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record BidResponse(
        Long id,
        Long auctionId,
        String productName,
        Long bidderId,
        String bidderName,
        BigDecimal bidAmount,
        Instant bidTime,
        String auctionStatus,
        boolean leading
) {}
