package com.bidlive.service;

import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bidlive.dto.AdminStatisticsResponse;
import com.bidlive.dto.AuctionResponse;
import com.bidlive.dto.BidResponse;
import com.bidlive.dto.PagedResponse;
import com.bidlive.dto.UserDto;
import com.bidlive.entity.AccountStatus;
import com.bidlive.entity.Auction;
import com.bidlive.entity.AuctionStatus;
import com.bidlive.entity.Bid;
import com.bidlive.entity.Role;
import com.bidlive.entity.User;
import com.bidlive.exception.BadRequestException;
import com.bidlive.exception.ResourceNotFoundException;
import com.bidlive.repository.AuctionRepository;
import com.bidlive.repository.BidRepository;
import com.bidlive.repository.UserRepository;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final AuctionRepository auctionRepository;
    private final BidRepository bidRepository;
    private final AuthService authService;
    private final AuctionService auctionService;

    public AdminService(
            UserRepository userRepository,
            AuctionRepository auctionRepository,
            BidRepository bidRepository,
            AuthService authService,
            AuctionService auctionService) {
        this.userRepository = userRepository;
        this.auctionRepository = auctionRepository;
        this.bidRepository = bidRepository;
        this.authService = authService;
        this.auctionService = auctionService;
    }

    @Transactional(readOnly = true)
    public List<UserDto> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(authService::toUserDto)
                .toList();
    }

    @Transactional
    public UserDto updateUserStatus(User admin, Long targetUserId, String statusStr) {
        if (admin.getId().equals(targetUserId)) {
            throw new BadRequestException("Administrators cannot suspend their own account.");
        }
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + targetUserId));
        AccountStatus nextStatus;
        try {
            nextStatus = AccountStatus.valueOf(statusStr.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Account status must be ACTIVE or SUSPENDED.");
        }
        target.setAccountStatus(nextStatus);
        return authService.toUserDto(userRepository.save(target));
    }

    @Transactional(readOnly = true)
    public PagedResponse<AuctionResponse> getAllAuctions(Pageable pageable) {
        Page<Auction> page = auctionRepository.findAll(pageable);
        return new PagedResponse<>(
                page.getContent().stream().map(auctionService::toDto).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast()
        );
    }

    @Transactional(readOnly = true)
    public PagedResponse<BidResponse> getAllBids(Pageable pageable) {
        Page<Bid> page = bidRepository.findAllByOrderByBidTimeDesc(pageable);
        List<BidResponse> list = page.getContent().stream().map(b -> {
            Auction a = b.getAuction();
            boolean leading = a.getHighestBidder() != null
                    && a.getHighestBidder().getId().equals(b.getBidder().getId())
                    && a.getCurrentHighestBid().compareTo(b.getBidAmount()) == 0;
            return new BidResponse(
                    b.getId(),
                    a.getId(),
                    a.getProductName(),
                    b.getBidder().getId(),
                    b.getBidder().getName(),
                    b.getBidAmount(),
                    b.getBidTime(),
                    a.getStatus().name(),
                    leading
            );
        }).toList();

        return new PagedResponse<>(
                list,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast()
        );
    }

    @Transactional(readOnly = true)
    public AdminStatisticsResponse getStatistics() {
        return new AdminStatisticsResponse(
                userRepository.count(),
                userRepository.countByRole(Role.SELLER),
                userRepository.countByRole(Role.BUYER),
                auctionRepository.countByStatus(AuctionStatus.LIVE),
                auctionRepository.countByStatus(AuctionStatus.UPCOMING),
                auctionRepository.countByStatus(AuctionStatus.COMPLETED),
                bidRepository.count(),
                auctionRepository.sumWinningBidValue()
        );
    }
}
