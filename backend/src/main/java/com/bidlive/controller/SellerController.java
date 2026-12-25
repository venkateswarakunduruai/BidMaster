package com.bidlive.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bidlive.dto.AuctionResponse;
import com.bidlive.dto.SellerDashboardResponse;
import com.bidlive.security.UserDetailsImpl;
import com.bidlive.service.AuctionService;

@RestController
@RequestMapping("/api/seller")
public class SellerController {

    private final AuctionService auctionService;

    public SellerController(AuctionService auctionService) {
        this.auctionService = auctionService;
    }

    @GetMapping("/auctions")
    public ResponseEntity<List<AuctionResponse>> getSellerAuctions(
            @AuthenticationPrincipal UserDetailsImpl principal) {
        return ResponseEntity.ok(auctionService.getSellerAuctions(principal.getUser()));
    }

    @GetMapping("/dashboard")
    public ResponseEntity<SellerDashboardResponse> getSellerDashboard(
            @AuthenticationPrincipal UserDetailsImpl principal) {
        return ResponseEntity.ok(auctionService.getSellerDashboard(principal.getUser()));
    }
}
