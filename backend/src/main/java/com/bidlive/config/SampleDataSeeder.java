package com.bidlive.config;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.bidlive.entity.AccountStatus;
import com.bidlive.entity.Auction;
import com.bidlive.entity.AuctionStatus;
import com.bidlive.entity.Role;
import com.bidlive.entity.User;
import com.bidlive.repository.AuctionRepository;
import com.bidlive.repository.UserRepository;

/**
 * Sample data seeder strictly gated behind bidlive.seed-sample-data=true (disabled in production).
 */
@Configuration
@ConditionalOnProperty(name = "bidlive.seed-sample-data", havingValue = "true")
public class SampleDataSeeder {

    @Bean
    CommandLineRunner seedSampleData(
            UserRepository userRepository,
            AuctionRepository auctionRepository,
            PasswordEncoder passwordEncoder) {
        return args -> {
            if (userRepository.count() > 0) {
                return;
            }

            User admin = createUser(userRepository, passwordEncoder, "Admin User", "admin@bidlive.local", "Admin@1234", Role.ADMIN);
            User seller = createUser(userRepository, passwordEncoder, "Aarav Seller", "seller@bidlive.local", "Seller@1234", Role.SELLER);
            createUser(userRepository, passwordEncoder, "Diya Buyer", "buyer@bidlive.local", "Buyer@1234", Role.BUYER);

            Instant now = Instant.now();

            Auction live1 = new Auction();
            live1.setSeller(seller);
            live1.setProductName("Sony Alpha A7 IV Mirrorless Camera");
            live1.setDescription("Full-frame 33MP camera body with 28-70mm lens kit, low shutter count.");
            live1.setCategory("Electronics");
            live1.setImageUrl("https://images.unsplash.com/photo-1516035069371-29a1b244cc32?auto=format&fit=crop&w=900&q=80");
            live1.setStartingPrice(new BigDecimal("45000.00"));
            live1.setCurrentHighestBid(BigDecimal.ZERO);
            live1.setMinimumIncrement(new BigDecimal("1000.00"));
            live1.setStartTime(now.minus(1, ChronoUnit.HOURS));
            live1.setEndTime(now.plus(6, ChronoUnit.HOURS));
            live1.setStatus(AuctionStatus.LIVE);
            live1.setFeatured(true);
            auctionRepository.save(live1);

            Auction upcoming = new Auction();
            upcoming.setSeller(seller);
            upcoming.setProductName("Omega Seamaster Vintage Automatic Watch");
            upcoming.setDescription("Collector grade 1978 automatic timepiece with original box and papers.");
            upcoming.setCategory("Watches");
            upcoming.setImageUrl("https://images.unsplash.com/photo-1524592094714-0f0654e20314?auto=format&fit=crop&w=900&q=80");
            upcoming.setStartingPrice(new BigDecimal("75000.00"));
            upcoming.setCurrentHighestBid(BigDecimal.ZERO);
            upcoming.setMinimumIncrement(new BigDecimal("2500.00"));
            upcoming.setStartTime(now.plus(2, ChronoUnit.HOURS));
            upcoming.setEndTime(now.plus(26, ChronoUnit.HOURS));
            upcoming.setStatus(AuctionStatus.UPCOMING);
            upcoming.setFeatured(true);
            auctionRepository.save(upcoming);

            Auction completed = new Auction();
            completed.setSeller(admin);
            completed.setProductName("Signed Limited Edition Canvas Artwork");
            completed.setDescription("Certificate-backed contemporary oil painting on stretched gallery canvas.");
            completed.setCategory("Art");
            completed.setImageUrl("https://images.unsplash.com/photo-1579783902614-a3fb3927b6a5?auto=format&fit=crop&w=900&q=80");
            completed.setStartingPrice(new BigDecimal("15000.00"));
            completed.setCurrentHighestBid(BigDecimal.ZERO);
            completed.setMinimumIncrement(new BigDecimal("500.00"));
            completed.setStartTime(now.minus(5, ChronoUnit.HOURS));
            completed.setEndTime(now.minus(1, ChronoUnit.HOURS));
            completed.setStatus(AuctionStatus.COMPLETED);
            completed.setFeatured(false);
            auctionRepository.save(completed);
        };
    }

    private User createUser(
            UserRepository repo,
            PasswordEncoder encoder,
            String name,
            String email,
            String rawPassword,
            Role role) {
        User u = new User();
        u.setName(name);
        u.setEmail(email);
        u.setPassword(encoder.encode(rawPassword));
        u.setRole(role);
        u.setAccountStatus(AccountStatus.ACTIVE);
        return repo.save(u);
    }
}
