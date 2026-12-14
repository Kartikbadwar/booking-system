package com.cinema.booking.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

public record ShowRequest(
        @NotNull Long movieId,
        @NotNull Long theatreId,
        @NotNull Instant startTime,
        @NotNull @DecimalMin("0.01") BigDecimal price) {
}
