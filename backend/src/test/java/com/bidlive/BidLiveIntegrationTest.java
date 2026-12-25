package com.bidlive;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.bidlive.dto.AuctionRequest;
import com.bidlive.dto.BidRequest;
import com.bidlive.dto.LoginRequest;
import com.bidlive.dto.RegisterRequest;
import com.bidlive.dto.VerifyPaymentRequest;
import com.bidlive.entity.Auction;
import com.bidlive.entity.AuctionStatus;
import com.bidlive.entity.Payment;
import com.bidlive.entity.PaymentStatus;
import com.bidlive.entity.Role;
import com.bidlive.entity.User;
import com.bidlive.repository.AuctionRepository;
import com.bidlive.repository.BidRepository;
import com.bidlive.repository.FavoriteRepository;
import com.bidlive.repository.NotificationRepository;
import com.bidlive.repository.PaymentRepository;
import com.bidlive.repository.UserRepository;
import com.bidlive.scheduler.AuctionLifecycleScheduler;
import com.bidlive.service.BiddingService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class BidLiveIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private AuctionRepository auctionRepository;
    @Autowired private BidRepository bidRepository;
    @Autowired private FavoriteRepository favoriteRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private BiddingService biddingService;
    @Autowired private AuctionLifecycleScheduler scheduler;

    @BeforeEach
    void cleanDatabase() {
        paymentRepository.deleteAll();
        favoriteRepository.deleteAll();
        notificationRepository.deleteAll();
        bidRepository.deleteAll();
        auctionRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void registrationLoginAndInvalidCredentialsFlow() throws Exception {
        RegisterRequest reg = new RegisterRequest("Buyer One", "buyer1@test.com", "Secret@123", "BUYER");
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("BUYER"));

        LoginRequest validLogin = new LoginRequest("buyer1@test.com", "Secret@123");
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validLogin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        String token = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("buyer1@test.com"));

        LoginRequest badLogin = new LoginRequest("buyer1@test.com", "WrongPass!");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badLogin)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void auctionCreationAuthorizationAndValidInvalidBidding() throws Exception {
        String sellerToken = registerAndGetToken("Seller One", "seller@test.com", "Seller@123", "SELLER");
        String buyerToken = registerAndGetToken("Buyer Two", "buyer2@test.com", "Buyer@123", "BUYER");

        Instant now = Instant.now();
        AuctionRequest aucReq = new AuctionRequest(
                "MacBook Pro M4",
                "Mint condition 16-inch laptop with warranty",
                "Electronics",
                "https://images.unsplash.com/photo-1517336714731-489689fd1ca8",
                new BigDecimal("1000.00"),
                new BigDecimal("100.00"),
                now.minus(5, ChronoUnit.MINUTES),
                now.plus(1, ChronoUnit.HOURS),
                true
        );

        // Buyer cannot create an auction
        mockMvc.perform(post("/api/auctions")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(aucReq)))
                .andExpect(status().isForbidden());

        // Seller creates auction
        MvcResult created = mockMvc.perform(post("/api/auctions")
                        .header("Authorization", "Bearer " + sellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(aucReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("LIVE"))
                .andReturn();

        long auctionId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // Seller cannot bid on own auction
        mockMvc.perform(post("/api/auctions/" + auctionId + "/bids")
                        .header("Authorization", "Bearer " + sellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BidRequest(new BigDecimal("1100.00"), "k1"))))
                .andExpect(status().isForbidden());

        // Buyer places valid initial bid >= startingPrice (1000)
        mockMvc.perform(post("/api/auctions/" + auctionId + "/bids")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BidRequest(new BigDecimal("1000.00"), "idem-1"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bidAmount").value(1000.00));

        // Duplicate bid request with same idempotency key returns existing bid without error or duplicate row
        mockMvc.perform(post("/api/auctions/" + auctionId + "/bids")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BidRequest(new BigDecimal("1000.00"), "idem-1"))))
                .andExpect(status().isCreated());
        assertEquals(1L, bidRepository.countByAuctionId(auctionId));

        // Invalid low bid (needs >= 1100)
        mockMvc.perform(post("/api/auctions/" + auctionId + "/bids")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BidRequest(new BigDecimal("1050.00"), "idem-2"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Your bid is too low. Please place a higher bid."));

        // Unauthorized buyer cannot edit seller's auction
        mockMvc.perform(put("/api/auctions/" + auctionId)
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(aucReq)))
                .andExpect(status().isForbidden());
    }

    @Test
    void simultaneousBidsOnlyOneSucceedsForSameAmount() throws Exception {
        String sellerToken = registerAndGetToken("Seller Concurrent", "sconc@test.com", "Pass@123", "SELLER");
        registerAndGetToken("Buyer A", "buyera@test.com", "Pass@123", "BUYER");
        registerAndGetToken("Buyer B", "buyerb@test.com", "Pass@123", "BUYER");

        User buyerA = userRepository.findByEmailIgnoreCase("buyera@test.com").orElseThrow();
        User buyerB = userRepository.findByEmailIgnoreCase("buyerb@test.com").orElseThrow();

        Instant now = Instant.now();
        AuctionRequest req = new AuctionRequest(
                "Vintage Camera",
                "High demand concurrent test item",
                "Cameras",
                null,
                new BigDecimal("1000.00"),
                new BigDecimal("100.00"),
                now.minus(1, ChronoUnit.MINUTES),
                now.plus(30, ChronoUnit.MINUTES),
                false
        );

        MvcResult res = mockMvc.perform(post("/api/auctions")
                        .header("Authorization", "Bearer " + sellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        long auctionId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);

        Callable<Boolean> taskA = () -> {
            ready.countDown();
            go.await();
            try {
                biddingService.placeBid(buyerA, auctionId, new BidRequest(new BigDecimal("1100.00"), "race-a"), null);
                return true;
            } catch (Exception ex) {
                return false;
            }
        };
        Callable<Boolean> taskB = () -> {
            ready.countDown();
            go.await();
            try {
                biddingService.placeBid(buyerB, auctionId, new BidRequest(new BigDecimal("1100.00"), "race-b"), null);
                return true;
            } catch (Exception ex) {
                return false;
            }
        };

        List<Future<Boolean>> futures = new ArrayList<>();
        futures.add(pool.submit(taskA));
        futures.add(pool.submit(taskB));
        ready.await();
        go.countDown();

        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (Boolean.TRUE.equals(f.get())) successes++;
        }
        pool.shutdown();

        assertEquals(1, successes, "Exactly one simultaneous bid at ₹1100 must succeed");
        assertEquals(1L, bidRepository.countByAuctionId(auctionId));
    }

    @Test
    void auctionExpirationSelectsWinnerAndVerifiesPayment() throws Exception {
        registerAndGetToken("Seller Exp", "sexp@test.com", "Pass@123", "SELLER");
        String winnerToken = registerAndGetToken("Winner Buyer", "winner@test.com", "Pass@123", "BUYER");
        String otherToken = registerAndGetToken("Other Buyer", "other@test.com", "Pass@123", "BUYER");

        User seller = userRepository.findByEmailIgnoreCase("sexp@test.com").orElseThrow();
        User winner = userRepository.findByEmailIgnoreCase("winner@test.com").orElseThrow();

        // Auction with highest bid already placed, now expired
        Auction auction = new Auction();
        auction.setSeller(seller);
        auction.setProductName("Collector Watch");
        auction.setDescription("Limited series mechanical watch");
        auction.setCategory("Watches");
        auction.setStartingPrice(new BigDecimal("2000.00"));
        auction.setCurrentHighestBid(new BigDecimal("2500.00"));
        auction.setMinimumIncrement(new BigDecimal("100.00"));
        auction.setStartTime(Instant.now().minus(2, ChronoUnit.HOURS));
        auction.setEndTime(Instant.now().minus(5, ChronoUnit.SECONDS));
        auction.setStatus(AuctionStatus.LIVE);
        auction.setHighestBidder(winner);
        auction = auctionRepository.save(auction);

        // No-bid expired auction
        Auction noBidAuction = new Auction();
        noBidAuction.setSeller(seller);
        noBidAuction.setProductName("Unsold Item");
        noBidAuction.setDescription("Item without bids");
        noBidAuction.setCategory("Other");
        noBidAuction.setStartingPrice(new BigDecimal("500.00"));
        noBidAuction.setCurrentHighestBid(BigDecimal.ZERO);
        noBidAuction.setMinimumIncrement(new BigDecimal("50.00"));
        noBidAuction.setStartTime(Instant.now().minus(2, ChronoUnit.HOURS));
        noBidAuction.setEndTime(Instant.now().minus(5, ChronoUnit.SECONDS));
        noBidAuction.setStatus(AuctionStatus.LIVE);
        noBidAuction = auctionRepository.save(noBidAuction);

        scheduler.processLifecycleTransitions();

        Auction completed = auctionRepository.findById(auction.getId()).orElseThrow();
        assertEquals(AuctionStatus.COMPLETED, completed.getStatus());
        assertNotNull(completed.getWinner());
        assertEquals(winner.getId(), completed.getWinner().getId());

        Auction completedNoBid = auctionRepository.findById(noBidAuction.getId()).orElseThrow();
        assertEquals(AuctionStatus.COMPLETED, completedNoBid.getStatus());
        assertNull(completedNoBid.getWinner());

        // Cannot bid after auction ended
        mockMvc.perform(post("/api/auctions/" + auction.getId() + "/bids")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BidRequest(new BigDecimal("2700.00"), "late-1"))))
                .andExpect(status().isBadRequest());

        // Payment verification test: seed a pending order, verify non-winner rejected and valid HMAC accepted
        Payment order = new Payment();
        order.setAuction(completed);
        order.setWinner(winner);
        order.setAmount(completed.getCurrentHighestBid());
        order.setRazorpayOrderId("order_test_999");
        order.setStatus(PaymentStatus.PENDING);
        paymentRepository.save(order);

        String payId = "pay_test_111";
        String validSig = hmacSha256("order_test_999|" + payId, "rzp_test_secret_123456");

        // Non-winner cannot verify payment
        mockMvc.perform(post("/api/payments/verify")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyPaymentRequest("order_test_999", payId, validSig))))
                .andExpect(status().isForbidden());

        // Tampered signature rejected
        mockMvc.perform(post("/api/payments/verify")
                        .header("Authorization", "Bearer " + winnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyPaymentRequest("order_test_999", payId, "bad_sig"))))
                .andExpect(status().isBadRequest());

        // Reset to PENDING after failed attempt for valid signature check
        Payment refreshed = paymentRepository.findByRazorpayOrderId("order_test_999").orElseThrow();
        refreshed.setStatus(PaymentStatus.PENDING);
        paymentRepository.save(refreshed);

        // Winner verifies valid signature
        mockMvc.perform(post("/api/payments/verify")
                        .header("Authorization", "Bearer " + winnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyPaymentRequest("order_test_999", payId, validSig))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        Payment paid = paymentRepository.findByRazorpayOrderId("order_test_999").orElseThrow();
        assertEquals(PaymentStatus.SUCCESS, paid.getStatus());
        assertTrue(userRepository.countByRole(Role.BUYER) >= 2);
    }

    private String registerAndGetToken(String name, String email, String password, String role) throws Exception {
        RegisterRequest req = new RegisterRequest(name, email, password, role);
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    private String hmacSha256(String data, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : hash) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
