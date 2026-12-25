package com.bidlive.service;

import java.util.Locale;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bidlive.dto.AuthResponse;
import com.bidlive.dto.LoginRequest;
import com.bidlive.dto.RegisterRequest;
import com.bidlive.dto.UserDto;
import com.bidlive.entity.AccountStatus;
import com.bidlive.entity.Role;
import com.bidlive.entity.User;
import com.bidlive.exception.BadRequestException;
import com.bidlive.exception.ConflictException;
import com.bidlive.repository.UserRepository;
import com.bidlive.security.JwtService;
import com.bidlive.security.RateLimiterService;
import com.bidlive.security.UserDetailsImpl;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RateLimiterService rateLimiterService;

    public AuthServiceImpl(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            RateLimiterService rateLimiterService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.rateLimiterService = rateLimiterService;
    }

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists.");
        }

        Role role = resolveRegistrationRole(request.role());

        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(role);
        user.setAccountStatus(AccountStatus.ACTIVE);

        User saved = userRepository.save(user);
        String token = jwtService.generateToken(saved);
        return new AuthResponse(token, toUserDto(saved));
    }

    @Override
    public AuthResponse login(LoginRequest request, String clientKey) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        rateLimiterService.checkLoginLimit(clientKey + ":" + email);

        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password()));

        UserDetailsImpl principal = (UserDetailsImpl) auth.getPrincipal();
        User user = principal.getUser();
        String token = jwtService.generateToken(user);
        return new AuthResponse(token, toUserDto(user));
    }

    @Override
    public UserDto toUserDto(User user) {
        return new UserDto(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole().name(),
                user.getAccountStatus().name(),
                user.getCreatedAt()
        );
    }

    private Role resolveRegistrationRole(String requestedRole) {
        if (requestedRole == null || requestedRole.isBlank()) {
            return Role.BUYER;
        }
        String normalized = requestedRole.trim().toUpperCase(Locale.ROOT);
        if ("SELLER".equals(normalized)) {
            return Role.SELLER;
        }
        if ("BUYER".equals(normalized)) {
            return Role.BUYER;
        }
        throw new BadRequestException("Role must be either BUYER or SELLER.");
    }
}
