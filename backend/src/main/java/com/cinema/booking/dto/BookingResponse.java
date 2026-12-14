package com.cinema.booking.dto;

import com.cinema.booking.entity.Booking;
import com.cinema.booking.entity.BookingStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record BookingResponse(Long id, BookingStatus status, Long showId, String movieTitle, String theatreName,
                              String city, Instant startTime, String seatLabels, int seatCount,
                              BigDecimal totalAmount, Instant createdAt, Instant holdExpiresAt) {
    public static BookingResponse from(Booking b) {
        return new BookingResponse(b.getId(), b.getStatus(), b.getShow().getId(), b.getShow().getMovie().getTitle(),
                b.getShow().getTheatre().getName(), b.getShow().getTheatre().getCity(), b.getShow().getStartTime(),
                b.getSeatLabels(), b.getSeatCount(), b.getTotalAmount(), b.getCreatedAt(), b.getHoldExpiresAt());
    }
}
