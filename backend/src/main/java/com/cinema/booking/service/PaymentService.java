package com.cinema.booking.service;

import com.cinema.booking.dto.PaymentRequest;
import com.cinema.booking.dto.PaymentResponse;
import com.cinema.booking.entity.Booking;
import com.cinema.booking.entity.BookingStatus;
import com.cinema.booking.entity.Payment;
import com.cinema.booking.entity.PaymentStatus;
import com.cinema.booking.exception.BadRequestException;
import com.cinema.booking.exception.ConflictException;
import com.cinema.booking.exception.ResourceNotFoundException;
import com.cinema.booking.repository.BookingRepository;
import com.cinema.booking.repository.PaymentRepository;
import com.cinema.booking.repository.ShowSeatRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final ShowSeatRepository seatRepository;

    /**
     * Simulated payment. The booking row is locked (SELECT ... FOR UPDATE) so a payment cannot race with the
     * expiry job or a second payment, and the idempotency key makes client retries safe.
     */
    @Transactional
    public PaymentResponse pay(Long bookingId, Long userId, PaymentRequest req) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));
        if (!booking.getUser().getId().equals(userId)) {
            throw new ResourceNotFoundException("Booking not found: " + bookingId);
        }

        Optional<Payment> existing = paymentRepository.findByIdempotencyKey(req.idempotencyKey());
        if (existing.isPresent()) {
            Payment p = existing.get();
            if (!p.getBooking().getId().equals(bookingId)) {
                throw new ConflictException("Idempotency key already used for another booking");
            }
            return PaymentResponse.from(p); // retry: return the original result, never charge twice
        }

        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
            throw new BadRequestException("Booking is not awaiting payment (status: " + booking.getStatus() + ")");
        }
        if (booking.getHoldExpiresAt().isBefore(Instant.now())) {
            throw new BadRequestException("Your seat hold has expired, please select seats again");
        }

        boolean fail = Boolean.TRUE.equals(req.simulateFailure());
        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setAmount(booking.getTotalAmount());
        payment.setMethod(req.method());
        payment.setIdempotencyKey(req.idempotencyKey());
        payment.setStatus(fail ? PaymentStatus.FAILED : PaymentStatus.SUCCESS);
        payment.setTransactionId(fail ? null : "TXN-" + UUID.randomUUID());
        if (!fail) {
            seatRepository.confirm(booking.getId());
            booking.setStatus(BookingStatus.CONFIRMED);
        }
        return PaymentResponse.from(paymentRepository.save(payment));
    }
}
