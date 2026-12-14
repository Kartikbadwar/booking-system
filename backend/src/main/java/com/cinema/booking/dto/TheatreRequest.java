package com.cinema.booking.dto;

import jakarta.validation.constraints.*;

public record TheatreRequest(
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(max = 100) String city,
        @NotNull @Min(1) @Max(26) Integer seatRows,
        @NotNull @Min(1) @Max(30) Integer seatsPerRow) {
}
