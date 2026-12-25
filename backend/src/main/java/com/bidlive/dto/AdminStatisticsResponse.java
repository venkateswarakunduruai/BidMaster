package com.bidlive.dto;

import java.math.BigDecimal;

public record AdminStatisticsResponse(
        long totalUsers,
        long totalSellers,
        long totalBuyers,
        long activeAuctions,
        long upcomingAuctions,
        long completedAuctions,
        long totalBids,
        BigDecimal totalWinningBidValue
) {}
