package com.bidlive.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bidlive.entity.Payment;
import com.bidlive.entity.PaymentStatus;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByRazorpayOrderId(String razorpayOrderId);
    Optional<Payment> findFirstByAuctionIdAndStatusOrderByCreatedAtDesc(Long auctionId, PaymentStatus status);
    boolean existsByAuctionIdAndStatus(Long auctionId, PaymentStatus status);
    List<Payment> findByWinnerIdOrderByCreatedAtDesc(Long winnerId);
}
