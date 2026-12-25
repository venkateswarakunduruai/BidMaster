package com.bidlive.service;

import java.util.List;

import org.springframework.data.domain.Pageable;

import com.bidlive.dto.BidRequest;
import com.bidlive.dto.BidResponse;
import com.bidlive.dto.PagedResponse;
import com.bidlive.entity.User;

public interface BiddingService {
    BidResponse placeBid(User bidder, Long auctionId, BidRequest request, String idempotencyHeader);
    List<BidResponse> getAuctionBids(Long auctionId);
    PagedResponse<BidResponse> getAuctionBidsPaged(Long auctionId, Pageable pageable);
    List<BidResponse> getMyBids(User user);
}
