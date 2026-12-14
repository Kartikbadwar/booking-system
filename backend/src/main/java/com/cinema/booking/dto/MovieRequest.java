package com.cinema.booking.dto;

import jakarta.validation.constraints.*;

public record MovieRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 2000) String description,
        @NotNull @Min(1) @Max(600) Integer durationMinutes,
        @NotBlank @Size(max = 50) String language,
        @NotBlank @Size(max = 50) String genre,
        @Size(max = 500) @Pattern(regexp = "^$|^(https?://|/).+", message = "must be an http(s) link or a /path") String posterUrl) {
}
