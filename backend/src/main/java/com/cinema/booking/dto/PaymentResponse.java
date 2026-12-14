package com.cinema.booking.dto;

import com.cinema.booking.entity.BookingStatus;
import com.cinema.booking.entity.Payment;
import com.cinema.booking.entity.PaymentStatus;

import java.math.BigDecimal;

public record PaymentResponse(Long paymentId, Long bookingId, PaymentStatus status, String transactionId,
                              BigDecimal amount, BookingStatus bookingStatus) {
    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getId(), p.getBooking().getId(), p.getStatus(), p.getTransactionId(),
                p.getAmount(), p.getBooking().getStatus());
    }
}
