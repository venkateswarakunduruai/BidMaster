package com.bidlive.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record BidUpdateEvent(
        String eventType,
        Long auctionId,
        String status,
        BigDecimal currentHighestBid,
        BigDecimal minimumNextBid,
        Long highestBidderId,
        String highestBidderName,
        Long winnerId,
        String winnerName,
        long bidCount,
        BidResponse latestBid,
        Instant serverTime
) {}
