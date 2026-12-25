package com.bidlive.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bidlive.entity.Bid;

public interface BidRepository extends JpaRepository<Bid, Long> {

    Optional<Bid> findByIdempotencyKey(String idempotencyKey);

    List<Bid> findByAuctionIdOrderByBidAmountDescBidTimeDesc(Long auctionId);

    Page<Bid> findByAuctionIdOrderByBidAmountDescBidTimeDesc(Long auctionId, Pageable pageable);

    List<Bid> findByBidderIdOrderByBidTimeDesc(Long bidderId);

    long countByAuctionId(Long auctionId);

    @Query("SELECT COUNT(DISTINCT b.bidder.id) FROM Bid b WHERE b.auction.id = :auctionId")
    long countDistinctBiddersByAuctionId(@Param("auctionId") Long auctionId);

    @Query("SELECT DISTINCT b.auction.id FROM Bid b WHERE b.bidder.id = :bidderId")
    List<Long> findDistinctAuctionIdsByBidderId(@Param("bidderId") Long bidderId);

    Page<Bid> findAllByOrderByBidTimeDesc(Pageable pageable);
}
