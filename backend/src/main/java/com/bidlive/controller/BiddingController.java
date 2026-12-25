package com.bidlive.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bidlive.dto.AuctionResponse;
import com.bidlive.dto.BidRequest;
import com.bidlive.dto.BidResponse;
import com.bidlive.security.UserDetailsImpl;
import com.bidlive.service.AuctionService;
import com.bidlive.service.BiddingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class BiddingController {

    private final BiddingService biddingService;
    private final AuctionService auctionService;

    public BiddingController(BiddingService biddingService, AuctionService auctionService) {
        this.biddingService = biddingService;
        this.auctionService = auctionService;
    }

    @PostMapping("/auctions/{id}/bids")
    public ResponseEntity<BidResponse> placeBid(
            @AuthenticationPrincipal UserDetailsImpl principal,
            @PathVariable Long id,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody BidRequest request) {
        BidResponse response = biddingService.placeBid(principal.getUser(), id, request, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/auctions/{id}/bids")
    public ResponseEntity<List<BidResponse>> getAuctionBids(@PathVariable Long id) {
        return ResponseEntity.ok(biddingService.getAuctionBids(id));
    }

    @GetMapping("/users/me/bids")
    public ResponseEntity<List<BidResponse>> getMyBids(@AuthenticationPrincipal UserDetailsImpl principal) {
        return ResponseEntity.ok(biddingService.getMyBids(principal.getUser()));
    }

    @GetMapping("/users/me/won-auctions")
    public ResponseEntity<List<AuctionResponse>> getWonAuctions(@AuthenticationPrincipal UserDetailsImpl principal) {
        return ResponseEntity.ok(auctionService.getWonAuctions(principal.getUser()));
    }
}
