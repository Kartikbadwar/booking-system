package com.cinema.booking.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record BookingRequest(@NotNull Long showId,
                             @NotEmpty @Size(max = 6, message = "you can book at most 6 seats at a time") List<Long> seatIds) {
}
