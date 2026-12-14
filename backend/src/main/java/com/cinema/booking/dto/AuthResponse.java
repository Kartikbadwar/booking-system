package com.cinema.booking.dto;

public record AuthResponse(String accessToken, String refreshToken, String tokenType,
                           long expiresInMs, String email, String role) {
}
