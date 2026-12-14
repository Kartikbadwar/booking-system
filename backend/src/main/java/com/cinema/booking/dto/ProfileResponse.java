package com.cinema.booking.dto;

import com.cinema.booking.entity.User;

import java.time.Instant;

public record ProfileResponse(String name, String email, String role, Instant createdAt) {
    public static ProfileResponse from(User u) {
        return new ProfileResponse(u.getName(), u.getEmail(), u.getRole().name(), u.getCreatedAt());
    }
}
