package com.bidlive.controller;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bidlive.dto.AdminStatisticsResponse;
import com.bidlive.dto.AuctionResponse;
import com.bidlive.dto.BidResponse;
import com.bidlive.dto.PagedResponse;
import com.bidlive.dto.UserDto;
import com.bidlive.dto.UserStatusRequest;
import com.bidlive.security.UserDetailsImpl;
import com.bidlive.service.AdminService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserDto>> getAllUsers() {
        return ResponseEntity.ok(adminService.getAllUsers());
    }

    @PatchMapping("/users/{id}/status")
    public ResponseEntity<UserDto> updateUserStatus(
            @AuthenticationPrincipal UserDetailsImpl principal,
            @PathVariable Long id,
            @Valid @RequestBody UserStatusRequest request) {
        return ResponseEntity.ok(adminService.updateUserStatus(principal.getUser(), id, request.accountStatus()));
    }

    @GetMapping("/auctions")
    public ResponseEntity<PagedResponse<AuctionResponse>> getAllAuctions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(adminService.getAllAuctions(
                PageRequest.of(page, Math.min(100, size), Sort.by("createdAt").descending())));
    }

    @GetMapping("/bids")
    public ResponseEntity<PagedResponse<BidResponse>> getAllBids(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        return ResponseEntity.ok(adminService.getAllBids(PageRequest.of(page, Math.min(100, size))));
    }

    @GetMapping("/statistics")
    public ResponseEntity<AdminStatisticsResponse> getStatistics() {
        return ResponseEntity.ok(adminService.getStatistics());
    }
}
