package com.bidlive.service;

import java.util.List;

import com.bidlive.dto.PaymentOrderResponse;
import com.bidlive.dto.PaymentResponse;
import com.bidlive.dto.VerifyPaymentRequest;
import com.bidlive.entity.User;

public interface PaymentService {
    PaymentOrderResponse createOrder(User user, Long auctionId);
    PaymentResponse verifyPayment(User user, VerifyPaymentRequest request);
    void handleWebhook(String rawPayload, String signatureHeader);
    List<PaymentResponse> getMyPayments(User user);
}
