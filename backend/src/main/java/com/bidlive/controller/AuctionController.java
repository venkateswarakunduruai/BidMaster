package com.bidlive.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.bidlive.dto.AuctionRequest;
import com.bidlive.dto.AuctionResponse;
import com.bidlive.dto.PagedResponse;
import com.bidlive.exception.ResourceNotFoundException;
import com.bidlive.security.UserDetailsImpl;
import com.bidlive.service.AuctionService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class AuctionController {

    private final AuctionService auctionService;

    @Value("${bidlive.upload.dir:uploads}")
    private String uploadDir;

    public AuctionController(AuctionService auctionService) {
        this.auctionService = auctionService;
    }

    @GetMapping("/auctions")
    public ResponseEntity<PagedResponse<AuctionResponse>> searchAuctions(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Boolean featured,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {

        Sort sort = "asc".equalsIgnoreCase(sortDir)
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size)), sort);
        return ResponseEntity.ok(
                auctionService.searchAuctions(search, category, status, minPrice, maxPrice, featured, pageable));
    }

    @GetMapping("/auctions/live")
    public ResponseEntity<PagedResponse<AuctionResponse>> getLiveAuctions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return ResponseEntity.ok(auctionService.getLiveAuctions(PageRequest.of(page, Math.min(50, size))));
    }

    @GetMapping("/auctions/upcoming")
    public ResponseEntity<PagedResponse<AuctionResponse>> getUpcomingAuctions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return ResponseEntity.ok(auctionService.getUpcomingAuctions(PageRequest.of(page, Math.min(50, size))));
    }

    @GetMapping("/auctions/completed")
    public ResponseEntity<PagedResponse<AuctionResponse>> getCompletedAuctions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return ResponseEntity.ok(auctionService.getCompletedAuctions(PageRequest.of(page, Math.min(50, size))));
    }

    @GetMapping("/auctions/{id}")
    public ResponseEntity<AuctionResponse> getAuctionById(@PathVariable Long id) {
        return ResponseEntity.ok(auctionService.getAuctionById(id));
    }

    @PostMapping("/auctions")
    public ResponseEntity<AuctionResponse> createAuction(
            @AuthenticationPrincipal UserDetailsImpl principal,
            @Valid @RequestBody AuctionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(auctionService.createAuction(principal.getUser(), request));
    }

    @PutMapping("/auctions/{id}")
    public ResponseEntity<AuctionResponse> updateAuction(
            @AuthenticationPrincipal UserDetailsImpl principal,
            @PathVariable Long id,
            @Valid @RequestBody AuctionRequest request) {
        return ResponseEntity.ok(auctionService.updateAuction(principal.getUser(), id, request));
    }

    @DeleteMapping("/auctions/{id}")
    public ResponseEntity<Map<String, String>> deleteAuction(
            @AuthenticationPrincipal UserDetailsImpl principal,
            @PathVariable Long id) {
        auctionService.deleteAuction(principal.getUser(), id);
        return ResponseEntity.ok(Map.of("message", "Auction removed successfully."));
    }

    @PostMapping(value = "/auctions/upload-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadImage(@RequestParam("file") MultipartFile file) {
        String imageUrl = auctionService.uploadProductImage(file);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("imageUrl", imageUrl));
    }

    @GetMapping("/uploads/{filename:.+}")
    public ResponseEntity<Resource> serveUploadedImage(@PathVariable String filename) throws IOException {
        Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path file = dir.resolve(filename).normalize();
        if (!file.startsWith(dir) || !Files.exists(file)) {
            throw new ResourceNotFoundException("Image not found.");
        }
        Resource resource = new UrlResource(file.toUri());
        String contentType = Files.probeContentType(file);
        if (contentType == null) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
                .contentType(MediaType.parseMediaType(contentType))
                .body(resource);
    }
}
