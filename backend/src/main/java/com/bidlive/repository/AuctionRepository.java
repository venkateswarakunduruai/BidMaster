package com.bidlive.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bidlive.entity.Auction;
import com.bidlive.entity.AuctionStatus;

import jakarta.persistence.LockModeType;

public interface AuctionRepository extends JpaRepository<Auction, Long>, JpaSpecificationExecutor<Auction> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Auction a WHERE a.id = :id")
    Optional<Auction> findByIdForUpdate(@Param("id") Long id);

    Page<Auction> findByStatusOrderByEndTimeAsc(AuctionStatus status, Pageable pageable);

    Page<Auction> findByStatusOrderByStartTimeAsc(AuctionStatus status, Pageable pageable);

    Page<Auction> findByStatusOrderByEndTimeDesc(AuctionStatus status, Pageable pageable);

    List<Auction> findBySellerIdOrderByCreatedAtDesc(Long sellerId);

    List<Auction> findByWinnerIdOrderByEndTimeDesc(Long winnerId);

    List<Auction> findByStatusAndStartTimeLessThanEqual(AuctionStatus status, Instant now);

    List<Auction> findByStatusAndEndTimeLessThanEqual(AuctionStatus status, Instant now);

    long countByStatus(AuctionStatus status);

    @Query("SELECT COALESCE(SUM(a.currentHighestBid), 0) FROM Auction a WHERE a.status = 'COMPLETED' AND a.winner IS NOT NULL")
    BigDecimal sumWinningBidValue();
}
