package com.bidlive.service;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.bidlive.dto.AuctionRequest;
import com.bidlive.dto.AuctionResponse;
import com.bidlive.dto.BidUpdateEvent;
import com.bidlive.dto.PagedResponse;
import com.bidlive.dto.SellerDashboardResponse;
import com.bidlive.entity.Auction;
import com.bidlive.entity.AuctionStatus;
import com.bidlive.entity.PaymentStatus;
import com.bidlive.entity.Role;
import com.bidlive.entity.User;
import com.bidlive.exception.BadRequestException;
import com.bidlive.exception.ForbiddenException;
import com.bidlive.exception.ResourceNotFoundException;
import com.bidlive.repository.AuctionRepository;
import com.bidlive.repository.BidRepository;
import com.bidlive.repository.PaymentRepository;
import com.bidlive.validation.ImageUploadValidator;
import com.bidlive.websocket.AuctionEventPublisher;

import jakarta.persistence.criteria.Predicate;

@Service
public class AuctionServiceImpl implements AuctionService {

    private final AuctionRepository auctionRepository;
    private final BidRepository bidRepository;
    private final PaymentRepository paymentRepository;
    private final ImageUploadValidator imageUploadValidator;
    private final AuctionEventPublisher eventPublisher;

    @Value("${bidlive.upload.dir:uploads}")
    private String uploadDir;

    public AuctionServiceImpl(
            AuctionRepository auctionRepository,
            BidRepository bidRepository,
            PaymentRepository paymentRepository,
            ImageUploadValidator imageUploadValidator,
            AuctionEventPublisher eventPublisher) {
        this.auctionRepository = auctionRepository;
        this.bidRepository = bidRepository;
        this.paymentRepository = paymentRepository;
        this.imageUploadValidator = imageUploadValidator;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public AuctionResponse createAuction(User seller, AuctionRequest request) {
        validateSchedule(request.startTime(), request.endTime());

        Instant now = Instant.now();
        if (!request.endTime().isAfter(now)) {
            throw new BadRequestException("Auction end time must be in the future.");
        }

        Auction auction = new Auction();
        auction.setSeller(seller);
        auction.setProductName(request.productName().trim());
        auction.setDescription(request.description().trim());
        auction.setCategory(request.category().trim());
        auction.setImageUrl(sanitizeImageUrl(request.imageUrl()));
        auction.setStartingPrice(request.startingPrice());
        auction.setCurrentHighestBid(BigDecimal.ZERO);
        auction.setMinimumIncrement(request.minimumIncrement());
        auction.setStartTime(request.startTime());
        auction.setEndTime(request.endTime());
        auction.setFeatured(Boolean.TRUE.equals(request.featured()));
        auction.setStatus(request.startTime().isAfter(now) ? AuctionStatus.UPCOMING : AuctionStatus.LIVE);

        Auction saved = auctionRepository.save(auction);
        return toDto(saved);
    }

    @Override
    @Transactional
    public AuctionResponse updateAuction(User actor, Long id, AuctionRequest request) {
        Auction auction = auctionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Auction not found with id: " + id));

        ensureOwnerOrAdmin(actor, auction);

        if (auction.getStatus() == AuctionStatus.COMPLETED || auction.getStatus() == AuctionStatus.CANCELLED) {
            throw new BadRequestException("Completed or cancelled auctions cannot be edited.");
        }
        validateSchedule(request.startTime(), request.endTime());

        long bidCount = bidRepository.countByAuctionId(id);
        if (bidCount > 0 && request.startingPrice().compareTo(auction.getStartingPrice()) != 0) {
            throw new BadRequestException("Starting price cannot be changed after bids have been placed.");
        }

        auction.setProductName(request.productName().trim());
        auction.setDescription(request.description().trim());
        auction.setCategory(request.category().trim());
        auction.setImageUrl(sanitizeImageUrl(request.imageUrl()));
        auction.setStartingPrice(request.startingPrice());
        auction.setMinimumIncrement(request.minimumIncrement());
        auction.setStartTime(request.startTime());
        auction.setEndTime(request.endTime());
        if (request.featured() != null) {
            auction.setFeatured(request.featured());
        }

        Instant now = Instant.now();
        if (bidCount == 0) {
            auction.setStatus(request.startTime().isAfter(now) ? AuctionStatus.UPCOMING : AuctionStatus.LIVE);
        }

        return toDto(auctionRepository.save(auction));
    }

    @Override
    @Transactional
    public void deleteAuction(User actor, Long id) {
        Auction auction = auctionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Auction not found with id: " + id));

        ensureOwnerOrAdmin(actor, auction);

        if (paymentRepository.existsByAuctionIdAndStatus(id, PaymentStatus.SUCCESS)) {
            throw new BadRequestException("Cannot delete an auction that already has a completed payment.");
        }

        long bidCount = bidRepository.countByAuctionId(id);
        if (bidCount > 0 && actor.getRole() != Role.ADMIN) {
            auction.setStatus(AuctionStatus.CANCELLED);
            auctionRepository.save(auction);
            broadcastStatusUpdate(auction, "AUCTION_CANCELLED");
            return;
        }

        if (bidCount > 0) {
            // Admin removing an inappropriate listing
            auction.setStatus(AuctionStatus.CANCELLED);
            auctionRepository.save(auction);
            broadcastStatusUpdate(auction, "AUCTION_CANCELLED");
        } else {
            auctionRepository.delete(auction);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public AuctionResponse getAuctionById(Long id) {
        Auction auction = auctionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Auction not found with id: " + id));
        return toDto(auction);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<AuctionResponse> searchAuctions(
            String search,
            String category,
            String status,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean featured,
            Pageable pageable) {

        Specification<Auction> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("productName")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern),
                        cb.like(cb.lower(root.get("category")), pattern)
                ));
            }
            if (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)) {
                predicates.add(cb.equal(cb.lower(root.get("category")), category.trim().toLowerCase()));
            }
            if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
                predicates.add(cb.equal(root.get("status"), AuctionStatus.valueOf(status.trim().toUpperCase())));
            }
            if (minPrice != null) {
                predicates.add(cb.greaterThanOrEqualTo(
                        cb.selectCase(root.get("currentHighestBid"))
                                .when(BigDecimal.ZERO, root.get("startingPrice"))
                                .otherwise(root.get("currentHighestBid"))
                                .as(BigDecimal.class),
                        minPrice));
            }
            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(
                        cb.selectCase(root.get("currentHighestBid"))
                                .when(BigDecimal.ZERO, root.get("startingPrice"))
                                .otherwise(root.get("currentHighestBid"))
                                .as(BigDecimal.class),
                        maxPrice));
            }
            if (Boolean.TRUE.equals(featured)) {
                predicates.add(cb.isTrue(root.get("featured")));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Auction> page = auctionRepository.findAll(spec, pageable);
        return toPagedResponse(page);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<AuctionResponse> getLiveAuctions(Pageable pageable) {
        return toPagedResponse(auctionRepository.findByStatusOrderByEndTimeAsc(AuctionStatus.LIVE, pageable));
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<AuctionResponse> getUpcomingAuctions(Pageable pageable) {
        return toPagedResponse(auctionRepository.findByStatusOrderByStartTimeAsc(AuctionStatus.UPCOMING, pageable));
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<AuctionResponse> getCompletedAuctions(Pageable pageable) {
        return toPagedResponse(auctionRepository.findByStatusOrderByEndTimeDesc(AuctionStatus.COMPLETED, pageable));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuctionResponse> getSellerAuctions(User seller) {
        return auctionRepository.findBySellerIdOrderByCreatedAtDesc(seller.getId())
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SellerDashboardResponse getSellerDashboard(User seller) {
        List<Auction> auctions = auctionRepository.findBySellerIdOrderByCreatedAtDesc(seller.getId());
        long live = auctions.stream().filter(a -> a.getStatus() == AuctionStatus.LIVE).count();
        long upcoming = auctions.stream().filter(a -> a.getStatus() == AuctionStatus.UPCOMING).count();
        long completed = auctions.stream().filter(a -> a.getStatus() == AuctionStatus.COMPLETED).count();

        long totalBids = 0;
        BigDecimal totalWinning = BigDecimal.ZERO;
        List<AuctionResponse> responses = new ArrayList<>(auctions.size());
        for (Auction a : auctions) {
            AuctionResponse dto = toDto(a);
            responses.add(dto);
            totalBids += dto.bidCount();
            if (a.getStatus() == AuctionStatus.COMPLETED && a.getWinner() != null) {
                totalWinning = totalWinning.add(a.getCurrentHighestBid());
            }
        }

        return new SellerDashboardResponse(
                auctions.size(),
                live,
                upcoming,
                completed,
                totalBids,
                totalWinning,
                responses
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuctionResponse> getWonAuctions(User buyer) {
        return auctionRepository.findByWinnerIdOrderByEndTimeDesc(buyer.getId())
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    public String uploadProductImage(MultipartFile file) {
        String ext = imageUploadValidator.validateAndGetExtension(file);
        String filename = UUID.randomUUID() + ext;
        try {
            Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            Path target = dir.resolve(filename).normalize();
            if (!target.startsWith(dir)) {
                throw new BadRequestException("Invalid upload path.");
            }
            Files.write(target, file.getBytes());
            return "/api/uploads/" + filename;
        } catch (IOException ex) {
            throw new BadRequestException("Failed to store uploaded image: " + ex.getMessage());
        }
    }

    @Override
    public AuctionResponse toDto(Auction auction) {
        long bidCount = bidRepository.countByAuctionId(auction.getId());
        BigDecimal minimumNextBid = auction.getHighestBidder() == null
                ? auction.getStartingPrice()
                : auction.getCurrentHighestBid().add(auction.getMinimumIncrement());
        boolean paid = paymentRepository.existsByAuctionIdAndStatus(auction.getId(), PaymentStatus.SUCCESS);

        return new AuctionResponse(
                auction.getId(),
                auction.getSeller().getId(),
                auction.getSeller().getName(),
                auction.getProductName(),
                auction.getDescription(),
                auction.getCategory(),
                auction.getImageUrl(),
                auction.getStartingPrice(),
                auction.getCurrentHighestBid(),
                auction.getMinimumIncrement(),
                minimumNextBid,
                auction.getStartTime(),
                auction.getEndTime(),
                Instant.now(),
                auction.getStatus().name(),
                auction.getHighestBidder() != null ? auction.getHighestBidder().getId() : null,
                auction.getHighestBidder() != null ? auction.getHighestBidder().getName() : null,
                auction.getWinner() != null ? auction.getWinner().getId() : null,
                auction.getWinner() != null ? auction.getWinner().getName() : null,
                bidCount,
                auction.isFeatured(),
                paid,
                auction.getCreatedAt()
        );
    }

    private PagedResponse<AuctionResponse> toPagedResponse(Page<Auction> page) {
        return new PagedResponse<>(
                page.getContent().stream().map(this::toDto).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast()
        );
    }

    private void validateSchedule(Instant startTime, Instant endTime) {
        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            throw new BadRequestException("Auction end time must be strictly after start time.");
        }
    }

    private void ensureOwnerOrAdmin(User actor, Auction auction) {
        boolean isOwner = auction.getSeller().getId().equals(actor.getId());
        boolean isAdmin = actor.getRole() == Role.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new ForbiddenException("Only the seller who created this auction or an admin can modify it.");
        }
    }

    private String sanitizeImageUrl(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String trimmed = url.trim();
        if (trimmed.startsWith("/api/uploads/") || trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
            return trimmed;
        }
        throw new BadRequestException("Image URL must begin with https://, http://, or /api/uploads/.");
    }

    private void broadcastStatusUpdate(Auction auction, String eventType) {
        BigDecimal nextMin = auction.getHighestBidder() == null
                ? auction.getStartingPrice()
                : auction.getCurrentHighestBid().add(auction.getMinimumIncrement());
        long count = bidRepository.countByAuctionId(auction.getId());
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
                count,
                null,
                Instant.now()
        ));
    }
}
