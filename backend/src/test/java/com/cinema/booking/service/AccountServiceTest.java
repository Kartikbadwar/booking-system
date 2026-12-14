package com.cinema.booking.service;

import com.cinema.booking.dto.ChangePasswordRequest;
import com.cinema.booking.dto.ProfileResponse;
import com.cinema.booking.entity.Role;
import com.cinema.booking.entity.User;
import com.cinema.booking.exception.BadRequestException;
import com.cinema.booking.exception.ResourceNotFoundException;
import com.cinema.booking.repository.RefreshTokenRepository;
import com.cinema.booking.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock UserRepository userRepository;
    @Mock RefreshTokenRepository refreshTokenRepository;
    @Mock PasswordEncoder passwordEncoder;
    @InjectMocks AccountService accountService;

    private static User user() {
        User u = new User();
        u.setId(7L);
        u.setName("Asha");
        u.setEmail("asha@example.com");
        u.setPassword("old-hash");
        u.setRole(Role.CUSTOMER);
        return u;
    }

    @Test
    void profileShowsNameEmailAndRole() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(user()));

        ProfileResponse p = accountService.profile(7L);

        assertEquals("Asha", p.name());
        assertEquals("asha@example.com", p.email());
        assertEquals("CUSTOMER", p.role());
    }

    @Test
    void profileOfAnUnknownUserIsNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> accountService.profile(1L));
    }

    @Test
    void changingThePasswordStoresTheNewHashAndSignsOutEverywhere() {
        User u = user();
        when(userRepository.findById(7L)).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("OldPass@123", "old-hash")).thenReturn(true);
        when(passwordEncoder.matches("NewPass@456", "old-hash")).thenReturn(false);
        when(passwordEncoder.encode("NewPass@456")).thenReturn("new-hash");

        accountService.changePassword(7L, new ChangePasswordRequest("OldPass@123", "NewPass@456"));

        assertEquals("new-hash", u.getPassword());
        verify(userRepository).save(u);
        verify(refreshTokenRepository).deleteByUserId(7L);
    }

    @Test
    void aWrongCurrentPasswordIsRejected() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(user()));
        when(passwordEncoder.matches("wrong", "old-hash")).thenReturn(false);

        assertThrows(BadRequestException.class,
                () -> accountService.changePassword(7L, new ChangePasswordRequest("wrong", "NewPass@456")));

        verify(userRepository, never()).save(any());
    }

    @Test
    void theNewPasswordMustDifferFromTheCurrentOne() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(user()));
        when(passwordEncoder.matches("SamePass@123", "old-hash")).thenReturn(true);

        assertThrows(BadRequestException.class,
                () -> accountService.changePassword(7L, new ChangePasswordRequest("SamePass@123", "SamePass@123")));

        verify(refreshTokenRepository, never()).deleteByUserId(any());
    }
}
