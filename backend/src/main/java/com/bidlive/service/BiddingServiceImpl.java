package com.bidlive.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bidlive.dto.BidRequest;
import com.bidlive.dto.BidResponse;
import com.bidlive.dto.BidUpdateEvent;
import com.bidlive.dto.PagedResponse;
import com.bidlive.entity.AccountStatus;
import com.bidlive.entity.Auction;
import com.bidlive.entity.AuctionStatus;
import com.bidlive.entity.Bid;
import com.bidlive.entity.User;
import com.bidlive.exception.BadRequestException;
import com.bidlive.exception.ConflictException;
import com.bidlive.exception.ForbiddenException;
import com.bidlive.exception.ResourceNotFoundException;
import com.bidlive.repository.AuctionRepository;
import com.bidlive.repository.BidRepository;
import com.bidlive.security.RateLimiterService;
import com.bidlive.websocket.AuctionEventPublisher;

@Service
public class BiddingServiceImpl implements BiddingService {

    private final AuctionRepository auctionRepository;
    private final BidRepository bidRepository;
    private final NotificationService notificationService;
    private final AuctionEventPublisher eventPublisher;
    private final RateLimiterService rateLimiterService;

    public BiddingServiceImpl(
            AuctionRepository auctionRepository,
            BidRepository bidRepository,
            NotificationService notificationService,
            AuctionEventPublisher eventPublisher,
            RateLimiterService rateLimiterService) {
        this.auctionRepository = auctionRepository;
        this.bidRepository = bidRepository;
        this.notificationService = notificationService;
        this.eventPublisher = eventPublisher;
        this.rateLimiterService = rateLimiterService;
    }

    @Override
    @Transactional
    public BidResponse placeBid(User bidder, Long auctionId, BidRequest request, String idempotencyHeader) {
        if (bidder.getAccountStatus() == AccountStatus.SUSPENDED) {
            throw new ForbiddenException("Suspended accounts cannot place bids.");
        }

        rateLimiterService.checkBidLimit(String.valueOf(bidder.getId()));

        String rawKey = (idempotencyHeader != null && !idempotencyHeader.isBlank())
                ? idempotencyHeader.trim()
                : (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()
                        ? request.idempotencyKey().trim()
                        : null);

        if (rawKey != null) {
            Optional<Bid> existing = bidRepository.findByIdempotencyKey(rawKey);
            if (existing.isPresent()) {
                Bid prev = existing.get();
                if (!prev.getBidder().getId().equals(bidder.getId()) || !prev.getAuction().getId().equals(auctionId)) {
                    throw new ConflictException("Duplicate idempotency key used for a different request.");
                }
                return toDto(prev);
            }
        }

        // Acquire row-level pessimistic write lock so concurrent bids serialize strictly
        Auction auction = auctionRepository.findByIdForUpdate(auctionId)
                .orElseThrow(() -> new ResourceNotFoundException("Auction not found with id: " + auctionId));

        Instant now = Instant.now();

        if (auction.getStatus() == AuctionStatus.CANCELLED) {
            throw new BadRequestException("This auction has been cancelled.");
        }
        if (auction.getStatus() == AuctionStatus.COMPLETED || !now.isBefore(auction.getEndTime())) {
            throw new BadRequestException("Auction has ended. Bidding is closed.");
        }
        if (now.isBefore(auction.getStartTime())) {
            throw new BadRequestException("Auction has not started yet.");
        }
        if (auction.getStatus() == AuctionStatus.UPCOMING) {
            auction.setStatus(AuctionStatus.LIVE);
        }

        if (auction.getSeller().getId().equals(bidder.getId())) {
            throw new ForbiddenException("Sellers are not allowed to bid on their own auction.");
        }

        BigDecimal bidAmount = request.bidAmount();
        BigDecimal minRequired = auction.getHighestBidder() == null
                ? auction.getStartingPrice()
                : auction.getCurrentHighestBid().add(auction.getMinimumIncrement());

        if (bidAmount.compareTo(minRequired) < 0) {
            throw new ConflictException("Your bid is too low. Please place a higher bid.");
        }

        User previousHighestBidder = auction.getHighestBidder();

        Bid bid = new Bid();
        bid.setAuction(auction);
        bid.setBidder(bidder);
        bid.setBidAmount(bidAmount);
        bid.setBidTime(now);
        bid.setIdempotencyKey(rawKey != null ? rawKey : UUID.randomUUID().toString());
        Bid savedBid = bidRepository.save(bid);

        auction.setCurrentHighestBid(bidAmount);
        auction.setHighestBidder(bidder);
        Auction savedAuction = auctionRepository.save(auction);

        if (previousHighestBidder != null && !previousHighestBidder.getId().equals(bidder.getId())) {
            notificationService.notifyUser(
                    previousHighestBidder,
                    String.format("You have been outbid on \"%s\". New highest bid is ₹%s.",
                            savedAuction.getProductName(), bidAmount.toPlainString())
            );
        }

        notificationService.notifyUser(
                savedAuction.getSeller(),
                String.format("New bid of ₹%s placed by %s on \"%s\".",
                        bidAmount.toPlainString(), bidder.getName(), savedAuction.getProductName())
        );

        long bidCount = bidRepository.countByAuctionId(auctionId);
        BidResponse bidDto = toDto(savedBid);
        BigDecimal nextMin = bidAmount.add(savedAuction.getMinimumIncrement());

        eventPublisher.publishAuctionUpdateAfterCommit(new BidUpdateEvent(
                "NEW_BID",
                savedAuction.getId(),
                savedAuction.getStatus().name(),
                savedAuction.getCurrentHighestBid(),
                nextMin,
                bidder.getId(),
                bidder.getName(),
                null,
                null,
                bidCount,
                bidDto,
                Instant.now()
        ));

        return bidDto;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BidResponse> getAuctionBids(Long auctionId) {
        if (!auctionRepository.existsById(auctionId)) {
            throw new ResourceNotFoundException("Auction not found with id: " + auctionId);
        }
        return bidRepository.findByAuctionIdOrderByBidAmountDescBidTimeDesc(auctionId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<BidResponse> getAuctionBidsPaged(Long auctionId, Pageable pageable) {
        if (!auctionRepository.existsById(auctionId)) {
            throw new ResourceNotFoundException("Auction not found with id: " + auctionId);
        }
        Page<Bid> page = bidRepository.findByAuctionIdOrderByBidAmountDescBidTimeDesc(auctionId, pageable);
        return new PagedResponse<>(
                page.getContent().stream().map(this::toDto).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<BidResponse> getMyBids(User user) {
        return bidRepository.findByBidderIdOrderByBidTimeDesc(user.getId())
                .stream()
                .map(this::toDto)
                .toList();
    }

    private BidResponse toDto(Bid bid) {
        Auction a = bid.getAuction();
        boolean leading = a.getHighestBidder() != null
                && a.getHighestBidder().getId().equals(bid.getBidder().getId())
                && a.getCurrentHighestBid().compareTo(bid.getBidAmount()) == 0;
        return new BidResponse(
                bid.getId(),
                a.getId(),
                a.getProductName(),
                bid.getBidder().getId(),
                bid.getBidder().getName(),
                bid.getBidAmount(),
                bid.getBidTime(),
                a.getStatus().name(),
                leading
        );
    }
}
