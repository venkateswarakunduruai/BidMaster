package com.bidlive.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

import com.bidlive.dto.PaymentOrderResponse;
import com.bidlive.dto.PaymentResponse;
import com.bidlive.dto.VerifyPaymentRequest;
import com.bidlive.entity.Auction;
import com.bidlive.entity.AuctionStatus;
import com.bidlive.entity.Payment;
import com.bidlive.entity.PaymentStatus;
import com.bidlive.entity.User;
import com.bidlive.exception.BadRequestException;
import com.bidlive.exception.ConflictException;
import com.bidlive.exception.ForbiddenException;
import com.bidlive.exception.ResourceNotFoundException;
import com.bidlive.exception.UnauthorizedException;
import com.bidlive.repository.AuctionRepository;
import com.bidlive.repository.PaymentRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class PaymentServiceImpl implements PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentServiceImpl.class);

    private final AuctionRepository auctionRepository;
    private final PaymentRepository paymentRepository;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${bidlive.razorpay.key-id:}")
    private String razorpayKeyId;

    @Value("${bidlive.razorpay.key-secret:}")
    private String razorpayKeySecret;

    @Value("${bidlive.razorpay.webhook-secret:}")
    private String razorpayWebhookSecret;

    public PaymentServiceImpl(
            AuctionRepository auctionRepository,
            PaymentRepository paymentRepository,
            NotificationService notificationService,
            ObjectMapper objectMapper) {
        this.auctionRepository = auctionRepository;
        this.paymentRepository = paymentRepository;
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public PaymentOrderResponse createOrder(User user, Long auctionId) {
        Auction auction = auctionRepository.findById(auctionId)
                .orElseThrow(() -> new ResourceNotFoundException("Auction not found with id: " + auctionId));

        if (auction.getStatus() != AuctionStatus.COMPLETED) {
            throw new BadRequestException("Payment is only available after the auction is completed.");
        }
        if (auction.getWinner() == null || !auction.getWinner().getId().equals(user.getId())) {
            throw new ForbiddenException("Only the verified auction winner can pay for this auction.");
        }
        if (paymentRepository.existsByAuctionIdAndStatus(auctionId, PaymentStatus.SUCCESS)) {
            throw new ConflictException("Payment has already been completed for this auction.");
        }

        if (razorpayKeyId == null || razorpayKeyId.isBlank()
                || razorpayKeySecret == null || razorpayKeySecret.isBlank()) {
            throw new BadRequestException(
                    "Razorpay credentials (RAZORPAY_KEY_ID / RAZORPAY_KEY_SECRET) are not configured on the server.");
        }

        BigDecimal amount = auction.getCurrentHighestBid();
        long amountInPaise = amount.multiply(BigDecimal.valueOf(100)).longValueExact();

        String razorpayOrderId = createRazorpayRemoteOrder(auctionId, amountInPaise);

        Payment payment = new Payment();
        payment.setAuction(auction);
        payment.setWinner(user);
        payment.setAmount(amount);
        payment.setRazorpayOrderId(razorpayOrderId);
        payment.setStatus(PaymentStatus.PENDING);
        Payment saved = paymentRepository.save(payment);

        return new PaymentOrderResponse(
                saved.getId(),
                auction.getId(),
                auction.getProductName(),
                saved.getRazorpayOrderId(),
                razorpayKeyId,
                amount,
                amountInPaise,
                "INR",
                saved.getStatus().name(),
                razorpayKeyId.startsWith("rzp_test_")
        );
    }

    @Override
    @Transactional
    public PaymentResponse verifyPayment(User user, VerifyPaymentRequest request) {
        Payment payment = paymentRepository.findByRazorpayOrderId(request.razorpayOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment order not found."));

        if (!payment.getWinner().getId().equals(user.getId())) {
            throw new ForbiddenException("You are not authorized to verify this payment.");
        }
        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            return toDto(payment);
        }
        if (paymentRepository.existsByAuctionIdAndStatus(payment.getAuction().getId(), PaymentStatus.SUCCESS)) {
            throw new ConflictException("This auction has already been paid.");
        }

        String payload = request.razorpayOrderId() + "|" + request.razorpayPaymentId();
        boolean valid = verifyHmacSha256(payload, request.razorpaySignature(), razorpayKeySecret);
        if (!valid) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setRazorpayPaymentId(request.razorpayPaymentId());
            payment.setRazorpaySignature(request.razorpaySignature());
            paymentRepository.save(payment);
            throw new BadRequestException("Razorpay payment signature verification failed.");
        }

        payment.setRazorpayPaymentId(request.razorpayPaymentId());
        payment.setRazorpaySignature(request.razorpaySignature());
        payment.setStatus(PaymentStatus.SUCCESS);
        Payment saved = paymentRepository.save(payment);

        notificationService.notifyUser(
                payment.getWinner(),
                String.format("Payment of ₹%s succeeded for \"%s\" (Order %s).",
                        payment.getAmount().toPlainString(),
                        payment.getAuction().getProductName(),
                        payment.getRazorpayOrderId())
        );
        notificationService.notifyUser(
                payment.getAuction().getSeller(),
                String.format("Winner %s completed payment of ₹%s for \"%s\".",
                        payment.getWinner().getName(),
                        payment.getAmount().toPlainString(),
                        payment.getAuction().getProductName())
        );

        return toDto(saved);
    }

    @Override
    @Transactional
    public void handleWebhook(String rawPayload, String signatureHeader) {
        if (razorpayWebhookSecret == null || razorpayWebhookSecret.isBlank()) {
            throw new UnauthorizedException("RAZORPAY_WEBHOOK_SECRET is not configured.");
        }
        if (!verifyHmacSha256(rawPayload, signatureHeader, razorpayWebhookSecret)) {
            throw new UnauthorizedException("Invalid Razorpay webhook signature.");
        }

        try {
            JsonNode root = objectMapper.readTree(rawPayload);
            String event = root.path("event").asText("");
            JsonNode entity = root.path("payload").path("payment").path("entity");
            String orderId = entity.path("order_id").asText("");
            String paymentId = entity.path("id").asText("");

            if (orderId.isBlank()) {
                return;
            }

            paymentRepository.findByRazorpayOrderId(orderId).ifPresent(payment -> {
                if ("payment.captured".equals(event) || "order.paid".equals(event)) {
                    if (payment.getStatus() != PaymentStatus.SUCCESS) {
                        payment.setStatus(PaymentStatus.SUCCESS);
                        if (!paymentId.isBlank()) {
                            payment.setRazorpayPaymentId(paymentId);
                        }
                        paymentRepository.save(payment);
                    }
                } else if ("payment.failed".equals(event)) {
                    if (payment.getStatus() == PaymentStatus.PENDING) {
                        payment.setStatus(PaymentStatus.FAILED);
                        if (!paymentId.isBlank()) {
                            payment.setRazorpayPaymentId(paymentId);
                        }
                        paymentRepository.save(payment);
                    }
                }
            });
        } catch (Exception ex) {
            log.error("Failed to process Razorpay webhook: {}", ex.getMessage(), ex);
            throw new BadRequestException("Invalid Razorpay webhook payload.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentResponse> getMyPayments(User user) {
        return paymentRepository.findByWinnerIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toDto)
                .toList();
    }

    private String createRazorpayRemoteOrder(Long auctionId, long amountInPaise) {
        String auth = Base64.getEncoder().encodeToString(
                (razorpayKeyId + ":" + razorpayKeySecret).getBytes(StandardCharsets.UTF_8));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Basic " + auth);

        Map<String, Object> body = Map.of(
                "amount", amountInPaise,
                "currency", "INR",
                "receipt", "bidlive_auc_" + auctionId + "_" + System.currentTimeMillis(),
                "payment_capture", 1
        );

        try {
            ResponseEntity<String> resp = restTemplate.exchange(
                    "https://api.razorpay.com/v1/orders",
                    HttpMethod.POST,
                    new HttpEntity<>(body, headers),
                    String.class);
            JsonNode json = objectMapper.readTree(resp.getBody());
            String id = json.path("id").asText("");
            if (id.isBlank()) {
                throw new BadRequestException("Razorpay did not return a valid order ID.");
            }
            return id;
        } catch (HttpStatusCodeException ex) {
            log.error("Razorpay order creation failed ({}): {}", ex.getStatusCode(), ex.getResponseBodyAsString());
            throw new BadRequestException("Unable to create Razorpay payment order: " + ex.getStatusCode());
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("Failed to contact Razorpay: " + ex.getMessage());
        }
    }

    public boolean verifyHmacSha256(String data, String signature, String secret) {
        if (data == null || signature == null || secret == null || secret.isBlank()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return MessageDigest.isEqual(
                    hex.toString().getBytes(StandardCharsets.UTF_8),
                    signature.trim().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            return false;
        }
    }

    private PaymentResponse toDto(Payment p) {
        return new PaymentResponse(
                p.getId(),
                p.getAuction().getId(),
                p.getAuction().getProductName(),
                p.getWinner().getId(),
                p.getAmount(),
                p.getRazorpayOrderId(),
                p.getRazorpayPaymentId(),
                p.getStatus().name(),
                p.getCreatedAt(),
                p.getUpdatedAt()
        );
    }
}
