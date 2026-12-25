package com.bidlive.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record AuctionResponse(
        Long id,
        Long sellerId,
        String sellerName,
        String productName,
        String description,
        String category,
        String imageUrl,
        BigDecimal startingPrice,
        BigDecimal currentHighestBid,
        BigDecimal minimumIncrement,
        BigDecimal minimumNextBid,
        Instant startTime,
        Instant endTime,
        Instant serverTime,
        String status,
        Long highestBidderId,
        String highestBidderName,
        Long winnerId,
        String winnerName,
        long bidCount,
        boolean featured,
        boolean paid,
        Instant createdAt
) {}
