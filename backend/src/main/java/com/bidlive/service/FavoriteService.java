package com.bidlive.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bidlive.dto.AuctionResponse;
import com.bidlive.entity.Auction;
import com.bidlive.entity.Favorite;
import com.bidlive.entity.User;
import com.bidlive.exception.ResourceNotFoundException;
import com.bidlive.repository.AuctionRepository;
import com.bidlive.repository.FavoriteRepository;

@Service
public class FavoriteService {

    private final FavoriteRepository favoriteRepository;
    private final AuctionRepository auctionRepository;
    private final AuctionService auctionService;

    public FavoriteService(
            FavoriteRepository favoriteRepository,
            AuctionRepository auctionRepository,
            AuctionService auctionService) {
        this.favoriteRepository = favoriteRepository;
        this.auctionRepository = auctionRepository;
        this.auctionService = auctionService;
    }

    @Transactional
    public void addFavorite(User user, Long auctionId) {
        if (favoriteRepository.existsByUserIdAndAuctionId(user.getId(), auctionId)) {
            return;
        }
        Auction auction = auctionRepository.findById(auctionId)
                .orElseThrow(() -> new ResourceNotFoundException("Auction not found with id: " + auctionId));
        Favorite fav = new Favorite();
        fav.setUser(user);
        fav.setAuction(auction);
        favoriteRepository.save(fav);
    }

    @Transactional
    public void removeFavorite(User user, Long auctionId) {
        favoriteRepository.deleteByUserIdAndAuctionId(user.getId(), auctionId);
    }

    @Transactional(readOnly = true)
    public List<AuctionResponse> getUserFavorites(User user) {
        return favoriteRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(fav -> auctionService.toDto(fav.getAuction()))
                .toList();
    }
}
