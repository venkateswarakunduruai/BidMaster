package com.bidlive.dto;

import java.math.BigDecimal;
import java.util.List;

public record SellerDashboardResponse(
        long totalAuctions,
        long liveAuctions,
        long upcomingAuctions,
        long completedAuctions,
        long totalBidsReceived,
        BigDecimal totalWinningValue,
        List<AuctionResponse> auctions
) {}
