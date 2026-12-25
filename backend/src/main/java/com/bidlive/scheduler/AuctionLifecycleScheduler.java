package com.bidlive.scheduler;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.bidlive.dto.BidUpdateEvent;
import com.bidlive.entity.Auction;
import com.bidlive.entity.AuctionStatus;
import com.bidlive.entity.User;
import com.bidlive.repository.AuctionRepository;
import com.bidlive.repository.BidRepository;
import com.bidlive.service.NotificationService;
import com.bidlive.websocket.AuctionEventPublisher;

@Component
public class AuctionLifecycleScheduler {

    private static final Logger log = LoggerFactory.getLogger(AuctionLifecycleScheduler.class);

    private final AuctionRepository auctionRepository;
    private final BidRepository bidRepository;
    private final NotificationService notificationService;
    private final AuctionEventPublisher eventPublisher;
    private final TransactionTemplate transactionTemplate;

    public AuctionLifecycleScheduler(
            AuctionRepository auctionRepository,
            BidRepository bidRepository,
            NotificationService notificationService,
            AuctionEventPublisher eventPublisher,
            TransactionTemplate transactionTemplate) {
        this.auctionRepository = auctionRepository;
        this.bidRepository = bidRepository;
        this.notificationService = notificationService;
        this.eventPublisher = eventPublisher;
        this.transactionTemplate = transactionTemplate;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void reconcileOnStartup() {
        log.info("Reconciling auction states after startup...");
        processLifecycleTransitions();
    }

    @Scheduled(fixedDelay = 5000)
    public void processLifecycleTransitions() {
        Instant now = Instant.now();

        // 1. Activate UPCOMING auctions whose startTime has arrived (and not yet expired)
        List<Auction> toStart = auctionRepository.findByStatusAndStartTimeLessThanEqual(AuctionStatus.UPCOMING, now);
        for (Auction candidate : toStart) {
            if (candidate.getEndTime().isAfter(now)) {
                activateAuction(candidate.getId());
            }
        }

        // 2. Complete LIVE (and missed UPCOMING) auctions whose endTime has passed
        List<Auction> expiredLive = auctionRepository.findByStatusAndEndTimeLessThanEqual(AuctionStatus.LIVE, now);
        for (Auction candidate : expiredLive) {
            completeAuction(candidate.getId());
        }

        List<Auction> expiredUpcoming = auctionRepository.findByStatusAndEndTimeLessThanEqual(AuctionStatus.UPCOMING, now);
        for (Auction candidate : expiredUpcoming) {
            completeAuction(candidate.getId());
        }
    }

    public void activateAuction(Long auctionId) {
        transactionTemplate.executeWithoutResult(status -> {
            auctionRepository.findByIdForUpdate(auctionId).ifPresent(auction -> {
                Instant now = Instant.now();
                if (auction.getStatus() == AuctionStatus.UPCOMING
                        && !now.isBefore(auction.getStartTime())
                        && now.isBefore(auction.getEndTime())) {
                    auction.setStatus(AuctionStatus.LIVE);
                    Auction saved = auctionRepository.save(auction);
                    broadcast(saved, "AUCTION_LIVE");
                }
            });
        });
    }

    public void completeAuction(Long auctionId) {
        transactionTemplate.executeWithoutResult(status -> {
            auctionRepository.findByIdForUpdate(auctionId).ifPresent(auction -> {
                Instant now = Instant.now();
                if ((auction.getStatus() == AuctionStatus.LIVE || auction.getStatus() == AuctionStatus.UPCOMING)
                        && !now.isBefore(auction.getEndTime())) {

                    auction.setStatus(AuctionStatus.COMPLETED);
                    User winner = auction.getHighestBidder();
                    auction.setWinner(winner);
                    Auction saved = auctionRepository.save(auction);

                    if (winner != null) {
                        notificationService.notifyUser(
                                winner,
                                String.format("Congratulations! You won \"%s\" with a winning bid of ₹%s. Proceed to Won Auctions to complete payment.",
                                        saved.getProductName(), saved.getCurrentHighestBid().toPlainString())
                        );
                        notificationService.notifyUser(
                                saved.getSeller(),
                                String.format("Auction \"%s\" has completed! Winner: %s with ₹%s.",
                                        saved.getProductName(), winner.getName(), saved.getCurrentHighestBid().toPlainString())
                        );
                    } else {
                        notificationService.notifyUser(
                                saved.getSeller(),
                                String.format("Auction \"%s\" has ended with no bids placed.", saved.getProductName())
                        );
                    }

                    broadcast(saved, "AUCTION_COMPLETED");
                    log.info("Completed auction #{} ({}). Winner: {}",
                            saved.getId(), saved.getProductName(), winner != null ? winner.getEmail() : "NONE");
                }
            });
        });
    }

    private void broadcast(Auction auction, String eventType) {
        long bidCount = bidRepository.countByAuctionId(auction.getId());
        BigDecimal nextMin = auction.getHighestBidder() == null
                ? auction.getStartingPrice()
                : auction.getCurrentHighestBid().add(auction.getMinimumIncrement());
        eventPublisher.publishAuctionUpdateAfterCommit(new BidUpdateEvent(
                eventType,
                auction.getId(),
                auction.getStatus().name(),
                auction.getCurrentHighestBid(),
                nextMin,
                auction.getHighestBidder() != null ? auction.getHighestBidder().getId() : null,
                auction.getHighestBidder() != null ? auction.getHighestBidder().getName() : null,
                auction.getWinner() != null ? auction.getWinner().getId() : null,
                auction.getWinner() != null ? auction.getWinner().getName() : null,
                bidCount,
                null,
                Instant.now()
        ));
    }
}
