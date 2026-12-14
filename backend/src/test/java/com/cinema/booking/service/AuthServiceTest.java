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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository userRepository;
    @Mock RefreshTokenRepository refreshTokenRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock AuthenticationManager authenticationManager;
    @Mock JwtService jwtService;
    @InjectMocks AuthService authService;

    private User user;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(authService, "refreshExpirationMs", 60_000L);
        user = new User();
        user.setId(7L);
        user.setEmail("asha@example.com");
        user.setRole(Role.CUSTOMER);
    }

    private void stubTokenIssue() {
        when(jwtService.generateToken(any())).thenReturn("access-token");
        when(jwtService.getAccessExpirationMs()).thenReturn(900_000L);
    }

    @Test
    void registerCreatesCustomerWithHashedPasswordAndIssuesTokens() {
        when(userRepository.existsByEmail("asha@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Password@123")).thenReturn("hashed");
        stubTokenIssue();

        AuthResponse res = authService.register(new RegisterRequest("Asha", "ASHA@Example.com", "Password@123"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals("asha@example.com", saved.getValue().getEmail(), "email is stored in lower case");
        assertEquals("hashed", saved.getValue().getPassword());
        assertEquals(Role.CUSTOMER, saved.getValue().getRole(), "self-registered users are never admins");
        assertEquals("access-token", res.accessToken());
        assertNotNull(res.refreshToken());
        assertEquals("CUSTOMER", res.role());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmail("asha@example.com")).thenReturn(true);

        assertThrows(ConflictException.class,
                () -> authService.register(new RegisterRequest("Asha", "asha@example.com", "Password@123")));

        verify(userRepository, never()).save(any());
    }

    @Test
    void loginAuthenticatesAndIssuesTokens() {
        Authentication auth = mock(Authentication.class);
        when(auth.getPrincipal()).thenReturn(user);
        when(authenticationManager.authenticate(any())).thenReturn(auth);
        stubTokenIssue();

        AuthResponse res = authService.login(new LoginRequest("Asha@Example.com", "Password@123"));

        assertEquals("access-token", res.accessToken());
        assertEquals("asha@example.com", res.email());
        verify(refreshTokenRepository).deleteByUserId(7L);
    }

    @Test
    void refreshRotatesTheRefreshToken() {
        RefreshToken stored = new RefreshToken();
        stored.setToken("old-token");
        stored.setUser(user);
        stored.setExpiresAt(Instant.now().plusSeconds(60));
        when(refreshTokenRepository.findByToken("old-token")).thenReturn(Optional.of(stored));
        stubTokenIssue();

        AuthResponse res = authService.refresh(new RefreshRequest("old-token"));

        assertNotEquals("old-token", res.refreshToken());
        verify(refreshTokenRepository).deleteByUserId(7L);
    }

    @Test
    void refreshRejectsUnknownToken() {
        when(refreshTokenRepository.findByToken("nope")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class, () -> authService.refresh(new RefreshRequest("nope")));
    }

    @Test
    void refreshRejectsExpiredTokenAndDeletesIt() {
        RefreshToken stored = new RefreshToken();
        stored.setToken("expired");
        stored.setUser(user);
        stored.setExpiresAt(Instant.now().minusSeconds(5));
        when(refreshTokenRepository.findByToken("expired")).thenReturn(Optional.of(stored));

        assertThrows(BadCredentialsException.class, () -> authService.refresh(new RefreshRequest("expired")));

        verify(refreshTokenRepository).delete(stored);
    }

    @Test
    void refreshRejectsDisabledAccount() {
        user.setEnabled(false);
        RefreshToken stored = new RefreshToken();
        stored.setToken("t");
        stored.setUser(user);
        stored.setExpiresAt(Instant.now().plusSeconds(60));
        when(refreshTokenRepository.findByToken("t")).thenReturn(Optional.of(stored));

        assertThrows(BadCredentialsException.class, () -> authService.refresh(new RefreshRequest("t")));

        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void logoutDeletesTheRefreshToken() {
        authService.logout(new RefreshRequest("bye"));

        verify(refreshTokenRepository).deleteByToken("bye");
    }
}
