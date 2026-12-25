package com.bidlive.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bidlive.dto.AuctionResponse;
import com.bidlive.security.UserDetailsImpl;
import com.bidlive.service.FavoriteService;

@RestController
@RequestMapping("/api/favorites")
public class FavoriteController {

    private final FavoriteService favoriteService;

    public FavoriteController(FavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    @GetMapping
    public ResponseEntity<List<AuctionResponse>> getFavorites(@AuthenticationPrincipal UserDetailsImpl principal) {
        return ResponseEntity.ok(favoriteService.getUserFavorites(principal.getUser()));
    }

    @PostMapping("/{auctionId}")
    public ResponseEntity<Map<String, String>> addFavorite(
            @AuthenticationPrincipal UserDetailsImpl principal,
            @PathVariable Long auctionId) {
        favoriteService.addFavorite(principal.getUser(), auctionId);
        return ResponseEntity.ok(Map.of("message", "Added to favorites."));
    }

    @DeleteMapping("/{auctionId}")
    public ResponseEntity<Map<String, String>> removeFavorite(
            @AuthenticationPrincipal UserDetailsImpl principal,
            @PathVariable Long auctionId) {
        favoriteService.removeFavorite(principal.getUser(), auctionId);
        return ResponseEntity.ok(Map.of("message", "Removed from favorites."));
    }
}
