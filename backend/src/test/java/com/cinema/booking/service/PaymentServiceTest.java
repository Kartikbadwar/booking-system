package com.cinema.booking.service;

import com.cinema.booking.dto.PaymentRequest;
import com.cinema.booking.dto.PaymentResponse;
import com.cinema.booking.entity.*;
import com.cinema.booking.exception.BadRequestException;
import com.cinema.booking.exception.ConflictException;
import com.cinema.booking.exception.ResourceNotFoundException;
import com.cinema.booking.repository.BookingRepository;
import com.cinema.booking.repository.PaymentRepository;
import com.cinema.booking.repository.ShowSeatRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock BookingRepository bookingRepository;
    @Mock PaymentRepository paymentRepository;
    @Mock ShowSeatRepository seatRepository;
    @InjectMocks PaymentService paymentService;

    private Booking booking;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(1L);
        booking = new Booking();
        booking.setId(10L);
        booking.setUser(user);
        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        booking.setTotalAmount(new BigDecimal("400.00"));
        booking.setHoldExpiresAt(Instant.now().plusSeconds(300));
    }

    @Test
    void successfulPaymentConfirmsBookingAndSeats() {
        when(bookingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(booking));
        when(paymentRepository.findByIdempotencyKey("k1")).thenReturn(Optional.empty());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> i.getArgument(0));

        PaymentResponse res = paymentService.pay(10L, 1L, new PaymentRequest("CARD", "k1", false));

        assertEquals(PaymentStatus.SUCCESS, res.status());
        assertNotNull(res.transactionId());
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        verify(seatRepository).confirm(10L);
    }

    @Test
    void failedPaymentKeepsSeatsHeld() {
        when(bookingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(booking));
        when(paymentRepository.findByIdempotencyKey("k2")).thenReturn(Optional.empty());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> i.getArgument(0));

        PaymentResponse res = paymentService.pay(10L, 1L, new PaymentRequest("CARD", "k2", true));

        assertEquals(PaymentStatus.FAILED, res.status());
        assertEquals(BookingStatus.PENDING_PAYMENT, booking.getStatus());
        verify(seatRepository, never()).confirm(anyLong());
    }

    @Test
    void retryWithSameIdempotencyKeyDoesNotChargeAgain() {
        Payment previous = new Payment();
        previous.setId(77L);
        previous.setBooking(booking);
        previous.setAmount(booking.getTotalAmount());
        previous.setStatus(PaymentStatus.SUCCESS);
        previous.setTransactionId("TXN-1");
        when(bookingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(booking));
        when(paymentRepository.findByIdempotencyKey("k1")).thenReturn(Optional.of(previous));

        PaymentResponse res = paymentService.pay(10L, 1L, new PaymentRequest("CARD", "k1", false));

        assertEquals(77L, res.paymentId());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void idempotencyKeyCannotBeReusedForAnotherBooking() {
        Booking other = new Booking();
        other.setId(999L);
        Payment previous = new Payment();
        previous.setBooking(other);
        when(bookingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(booking));
        when(paymentRepository.findByIdempotencyKey("k1")).thenReturn(Optional.of(previous));

        assertThrows(ConflictException.class, () -> paymentService.pay(10L, 1L, new PaymentRequest("CARD", "k1", false)));
    }

    @Test
    void cannotPayAfterHoldExpired() {
        booking.setHoldExpiresAt(Instant.now().minusSeconds(1));
        when(bookingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(booking));
        when(paymentRepository.findByIdempotencyKey("k3")).thenReturn(Optional.empty());

        assertThrows(BadRequestException.class, () -> paymentService.pay(10L, 1L, new PaymentRequest("CARD", "k3", false)));
    }

    @Test
    void cannotPayAnAlreadyConfirmedBooking() {
        booking.setStatus(BookingStatus.CONFIRMED);
        when(bookingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(booking));
        when(paymentRepository.findByIdempotencyKey("k4")).thenReturn(Optional.empty());

        assertThrows(BadRequestException.class, () -> paymentService.pay(10L, 1L, new PaymentRequest("CARD", "k4", false)));
    }

    @Test
    void cannotPayForSomeoneElsesBooking() {
        when(bookingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(booking));
        assertThrows(ResourceNotFoundException.class, () -> paymentService.pay(10L, 99L, new PaymentRequest("CARD", "k5", false)));
    }
}
