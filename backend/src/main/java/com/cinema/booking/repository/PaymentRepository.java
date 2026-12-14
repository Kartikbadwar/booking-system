package com.cinema.booking.repository;

import com.cinema.booking.entity.Payment;
import com.cinema.booking.entity.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    List<Payment> findByBookingIdAndStatus(Long bookingId, PaymentStatus status);
}
