package com.cinema.booking.dto;

import com.cinema.booking.entity.MovieShow;

import java.math.BigDecimal;
import java.time.Instant;

public record ShowResponse(Long id, Long movieId, String movieTitle, Long theatreId, String theatreName, String city,
                           Instant startTime, BigDecimal price, long seatsLeft) {
    public static ShowResponse from(MovieShow s, long seatsLeft) {
        return new ShowResponse(s.getId(), s.getMovie().getId(), s.getMovie().getTitle(), s.getTheatre().getId(),
                s.getTheatre().getName(), s.getTheatre().getCity(), s.getStartTime(), s.getPrice(), seatsLeft);
    }
}
