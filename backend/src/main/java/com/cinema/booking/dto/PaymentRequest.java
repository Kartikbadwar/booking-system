package com.cinema.booking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** simulateFailure lets you demo a declined payment without a real gateway. */
public record PaymentRequest(@NotBlank @Size(max = 30) String method,
                             @NotBlank @Size(max = 100) String idempotencyKey,
                             Boolean simulateFailure) {
}
