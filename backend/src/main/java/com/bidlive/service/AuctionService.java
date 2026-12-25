package com.bidlive.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import com.bidlive.dto.AuctionRequest;
import com.bidlive.dto.AuctionResponse;
import com.bidlive.dto.PagedResponse;
import com.bidlive.dto.SellerDashboardResponse;
import com.bidlive.entity.Auction;
import com.bidlive.entity.User;

public interface AuctionService {
    AuctionResponse createAuction(User seller, AuctionRequest request);
    AuctionResponse updateAuction(User actor, Long id, AuctionRequest request);
    void deleteAuction(User actor, Long id);
    AuctionResponse getAuctionById(Long id);
    PagedResponse<AuctionResponse> searchAuctions(
            String search,
            String category,
            String status,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean featured,
            Pageable pageable);
    PagedResponse<AuctionResponse> getLiveAuctions(Pageable pageable);
    PagedResponse<AuctionResponse> getUpcomingAuctions(Pageable pageable);
    PagedResponse<AuctionResponse> getCompletedAuctions(Pageable pageable);
    List<AuctionResponse> getSellerAuctions(User seller);
    SellerDashboardResponse getSellerDashboard(User seller);
    List<AuctionResponse> getWonAuctions(User buyer);
    String uploadProductImage(MultipartFile file);
    AuctionResponse toDto(Auction auction);
}
