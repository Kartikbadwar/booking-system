package com.cinema.booking.service;

import com.cinema.booking.dto.BookingRequest;
import com.cinema.booking.dto.BookingResponse;
import com.cinema.booking.entity.*;
import com.cinema.booking.exception.BadRequestException;
import com.cinema.booking.exception.ResourceNotFoundException;
import com.cinema.booking.exception.SeatUnavailableException;
import com.cinema.booking.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock BookingRepository bookingRepository;
    @Mock ShowSeatRepository seatRepository;
    @Mock MovieShowRepository showRepository;
    @Mock UserRepository userRepository;
    @Mock PaymentRepository paymentRepository;
    @InjectMocks BookingService bookingService;

    private User user;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(bookingService, "holdMinutes", 5L);
        user = new User();
        user.setId(1L);
    }

    private MovieShow show(Instant start) {
        Movie m = new Movie();
        m.setId(1L);
        m.setTitle("Midnight Heist");
        Theatre t = new Theatre();
        t.setId(2L);
        t.setName("CineMax");
        t.setCity("Pune");
        MovieShow s = new MovieShow();
        s.setId(3L);
        s.setMovie(m);
        s.setTheatre(t);
        s.setStartTime(start);
        s.setPrice(new BigDecimal("200.00"));
        return s;
    }

    private Instant tomorrow() { return Instant.now().plus(1, ChronoUnit.DAYS); }

    private ShowSeat seat(long id, String row, int number) {
        ShowSeat s = new ShowSeat();
        s.setId(id);
        s.setRowLabel(row);
        s.setSeatNumber(number);
        return s;
    }

    private Booking booking(BookingStatus status, Instant holdExpiresAt, Instant showStart) {
        Booking b = new Booking();
        b.setId(10L);
        b.setUser(user);
        b.setShow(show(showStart));
        b.setStatus(status);
        b.setSeatLabels("A1");
        b.setSeatCount(1);
        b.setTotalAmount(new BigDecimal("200.00"));
        b.setHoldExpiresAt(holdExpiresAt);
        return b;
    }

    @Test
    void createHoldsSeatsAndCalculatesTotal() {
        when(showRepository.findById(3L)).thenReturn(Optional.of(show(tomorrow())));
        when(userRepository.getReferenceById(1L)).thenReturn(user);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(i -> i.getArgument(0));
        when(seatRepository.claim(eq(11L), eq(3L), any(Booking.class))).thenReturn(1);
        when(seatRepository.claim(eq(12L), eq(3L), any(Booking.class))).thenReturn(1);
        when(seatRepository.findAllById(anyList())).thenReturn(List.of(seat(12L, "A", 2), seat(11L, "A", 1)));

        BookingResponse res = bookingService.create(1L, new BookingRequest(3L, List.of(12L, 11L)));

        assertEquals(BookingStatus.PENDING_PAYMENT, res.status());
        assertEquals(0, new BigDecimal("400.00").compareTo(res.totalAmount()));
        assertEquals("A1, A2", res.seatLabels());
        assertEquals(2, res.seatCount());
        assertTrue(res.holdExpiresAt().isAfter(Instant.now()));
    }

    @Test
    void createFailsWhenASeatIsAlreadyTaken() {
        when(showRepository.findById(3L)).thenReturn(Optional.of(show(tomorrow())));
        when(userRepository.getReferenceById(1L)).thenReturn(user);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(i -> i.getArgument(0));
        when(seatRepository.claim(eq(11L), eq(3L), any(Booking.class))).thenReturn(1);
        when(seatRepository.claim(eq(12L), eq(3L), any(Booking.class))).thenReturn(0);

        assertThrows(SeatUnavailableException.class,
                () -> bookingService.create(1L, new BookingRequest(3L, List.of(11L, 12L))));
    }

    @Test
    void createFailsForMoreThanSixSeats() {
        when(showRepository.findById(3L)).thenReturn(Optional.of(show(tomorrow())));
        assertThrows(BadRequestException.class,
                () -> bookingService.create(1L, new BookingRequest(3L, List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L))));
    }

    @Test
    void createFailsWhenShowAlreadyStarted() {
        when(showRepository.findById(3L)).thenReturn(Optional.of(show(Instant.now().minusSeconds(60))));
        assertThrows(BadRequestException.class,
                () -> bookingService.create(1L, new BookingRequest(3L, List.of(1L))));
    }

    @Test
    void createFailsForUnknownShow() {
        when(showRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> bookingService.create(1L, new BookingRequest(99L, List.of(1L))));
    }

    @Test
    void cancellingPendingBookingReleasesSeats() {
        Booking b = booking(BookingStatus.PENDING_PAYMENT, Instant.now().plusSeconds(200), tomorrow());
        when(bookingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(b));

        BookingResponse res = bookingService.cancel(10L, 1L, false);

        assertEquals(BookingStatus.CANCELLED, res.status());
        verify(seatRepository).release(10L);
    }

    @Test
    void cancellingConfirmedBookingRefundsPaymentAndReleasesSeats() {
        Booking b = booking(BookingStatus.CONFIRMED, Instant.now().plusSeconds(200), tomorrow());
        Payment p = new Payment();
        p.setStatus(PaymentStatus.SUCCESS);
        when(bookingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(b));
        when(paymentRepository.findByBookingIdAndStatus(10L, PaymentStatus.SUCCESS)).thenReturn(List.of(p));

        BookingResponse res = bookingService.cancel(10L, 1L, false);

        assertEquals(BookingStatus.CANCELLED, res.status());
        assertEquals(PaymentStatus.REFUNDED, p.getStatus());
        verify(seatRepository).release(10L);
    }

    @Test
    void cannotCancelConfirmedBookingAfterShowStarted() {
        Booking b = booking(BookingStatus.CONFIRMED, Instant.now().plusSeconds(200), Instant.now().minusSeconds(60));
        when(bookingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(b));

        assertThrows(BadRequestException.class, () -> bookingService.cancel(10L, 1L, false));
        verify(seatRepository, never()).release(anyLong());
    }

    @Test
    void cannotCancelAnotherUsersBooking() {
        Booking b = booking(BookingStatus.PENDING_PAYMENT, Instant.now().plusSeconds(200), tomorrow());
        when(bookingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(b));
        assertThrows(ResourceNotFoundException.class, () -> bookingService.cancel(10L, 99L, false));
    }

    @Test
    void cannotCancelTwice() {
        Booking b = booking(BookingStatus.CANCELLED, Instant.now().plusSeconds(200), tomorrow());
        when(bookingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(b));
        assertThrows(BadRequestException.class, () -> bookingService.cancel(10L, 1L, false));
    }

    @Test
    void expiredUnpaidBookingReleasesItsSeats() {
        Booking b = booking(BookingStatus.PENDING_PAYMENT, Instant.now().minusSeconds(10), tomorrow());
        when(bookingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(b));

        assertTrue(bookingService.expireIfUnpaid(10L));
        assertEquals(BookingStatus.EXPIRED, b.getStatus());
        verify(seatRepository).release(10L);
    }

    @Test
    void paidBookingIsNeverExpired() {
        Booking b = booking(BookingStatus.CONFIRMED, Instant.now().minusSeconds(10), tomorrow());
        when(bookingRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(b));

        assertFalse(bookingService.expireIfUnpaid(10L));
        verify(seatRepository, never()).release(anyLong());
    }
}
