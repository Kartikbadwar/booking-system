package com.cinema.booking.service;

import com.cinema.booking.dto.AuthResponse;
import com.cinema.booking.dto.LoginRequest;
import com.cinema.booking.dto.RefreshRequest;
import com.cinema.booking.dto.RegisterRequest;
import com.cinema.booking.entity.RefreshToken;
import com.cinema.booking.entity.Role;
import com.cinema.booking.entity.User;
import com.cinema.booking.exception.ConflictException;
import com.cinema.booking.repository.RefreshTokenRepository;
import com.cinema.booking.repository.UserRepository;
import com.cinema.booking.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    @Value("${app.jwt.refresh-expiration-ms}")
    private long refreshExpirationMs;

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = req.email().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email already registered");
        }
        User user = new User();
        user.setName(req.name());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(req.password()));
        user.setRole(Role.CUSTOMER); // admins are created by the seeder only
        userRepository.save(user);
        return issueTokens(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.email().toLowerCase(), req.password()));
        return issueTokens((User) auth.getPrincipal());
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest req) {
        RefreshToken stored = refreshTokenRepository.findByToken(req.refreshToken())
                .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));
        if (stored.getExpiresAt().isBefore(Instant.now())) {
            refreshTokenRepository.delete(stored);
            throw new BadCredentialsException("Refresh token expired");
        }
        User user = stored.getUser();
        if (!user.isEnabled()) {
            throw new BadCredentialsException("Account disabled");
        }
        return issueTokens(user); // rotates the refresh token
    }

    @Transactional
    public void logout(RefreshRequest req) {
        refreshTokenRepository.deleteByToken(req.refreshToken());
    }

    private AuthResponse issueTokens(User user) {
        refreshTokenRepository.deleteByUserId(user.getId());
        refreshTokenRepository.flush();
        RefreshToken rt = new RefreshToken();
        rt.setToken(UUID.randomUUID().toString());
        rt.setUser(user);
        rt.setExpiresAt(Instant.now().plusMillis(refreshExpirationMs));
        refreshTokenRepository.save(rt);
        return new AuthResponse(jwtService.generateToken(user), rt.getToken(), "Bearer",
                jwtService.getAccessExpirationMs(), user.getEmail(), user.getRole().name());
    }
}
