package com.bidlive;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.bidlive.dto.BidRequest;
import com.bidlive.entity.AccountStatus;
import com.bidlive.entity.Auction;
import com.bidlive.entity.AuctionStatus;
import com.bidlive.entity.Role;
import com.bidlive.entity.User;
import com.bidlive.exception.ConflictException;
import com.bidlive.exception.ForbiddenException;
import com.bidlive.repository.AuctionRepository;
import com.bidlive.repository.BidRepository;
import com.bidlive.security.RateLimiterService;
import com.bidlive.service.BiddingServiceImpl;
import com.bidlive.service.NotificationService;
import com.bidlive.websocket.AuctionEventPublisher;

class PaymentAndConcurrencyUnitTest {

    @Test
    void unitRejectsLowBidAndSellerOwnBidWithMockito() {
        AuctionRepository auctionRepo = mock(AuctionRepository.class);
        BidRepository bidRepo = mock(BidRepository.class);
        NotificationService notifService = mock(NotificationService.class);
        AuctionEventPublisher publisher = mock(AuctionEventPublisher.class);
        RateLimiterService limiter = new RateLimiterService();

        BiddingServiceImpl service = new BiddingServiceImpl(auctionRepo, bidRepo, notifService, publisher, limiter);

        User seller = new User();
        seller.setId(1L);
        seller.setName("Seller");
        seller.setEmail("seller@example.com");
        seller.setPassword(new BCryptPasswordEncoder().encode("pass"));
        seller.setRole(Role.SELLER);
        seller.setAccountStatus(AccountStatus.ACTIVE);

        User buyer = new User();
        buyer.setId(2L);
        buyer.setName("Buyer");
        buyer.setEmail("buyer@example.com");
        buyer.setRole(Role.BUYER);
        buyer.setAccountStatus(AccountStatus.ACTIVE);

        Auction auction = new Auction();
        auction.setId(10L);
        auction.setSeller(seller);
        auction.setProductName("Phone");
        auction.setStartingPrice(new BigDecimal("1000.00"));
        auction.setCurrentHighestBid(new BigDecimal("1200.00"));
        auction.setMinimumIncrement(new BigDecimal("100.00"));
        auction.setHighestBidder(buyer);
        auction.setStartTime(Instant.now().minus(10, ChronoUnit.MINUTES));
        auction.setEndTime(Instant.now().plus(10, ChronoUnit.MINUTES));
        auction.setStatus(AuctionStatus.LIVE);

        when(auctionRepo.findByIdForUpdate(10L)).thenReturn(Optional.of(auction));
        when(bidRepo.findByIdempotencyKey(any())).thenReturn(Optional.empty());

        assertThrows(ForbiddenException.class,
                () -> service.placeBid(seller, 10L, new BidRequest(new BigDecimal("1500.00"), "k1"), null));

        ConflictException lowEx = assertThrows(ConflictException.class,
                () -> service.placeBid(buyer, 10L, new BidRequest(new BigDecimal("1250.00"), "k2"), null));
        assertEquals("Your bid is too low. Please place a higher bid.", lowEx.getMessage());
    }
}
