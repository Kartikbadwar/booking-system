package com.cinema.booking.service;

import com.cinema.booking.dto.BookingRequest;
import com.cinema.booking.dto.BookingResponse;
import com.cinema.booking.dto.PageResult;
import com.cinema.booking.entity.*;
import com.cinema.booking.exception.BadRequestException;
import com.cinema.booking.exception.ResourceNotFoundException;
import com.cinema.booking.exception.SeatUnavailableException;
import com.cinema.booking.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BookingService {

    static final int MAX_SEATS = 6;

    private final BookingRepository bookingRepository;
    private final ShowSeatRepository seatRepository;
    private final MovieShowRepository showRepository;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;

    @Value("${app.booking.hold-minutes:5}")
    private long holdMinutes;

    /**
     * Holds the chosen seats for a few minutes while the customer pays.
     * Everything runs in ONE transaction: if any seat is already taken, the whole booking (and the seats
     * already claimed in this call) is rolled back, so there are never partial bookings.
     */
    @Transactional
    public BookingResponse create(Long userId, BookingRequest req) {
        MovieShow show = showRepository.findById(req.showId())
                .orElseThrow(() -> new ResourceNotFoundException("Show not found: " + req.showId()));
        if (!show.getStartTime().isAfter(Instant.now())) {
            throw new BadRequestException("This show has already started");
        }
        // Sorted so that two overlapping bookings always claim seats in the same order (prevents deadlocks).
        List<Long> seatIds = req.seatIds().stream().distinct().sorted().toList();
        if (seatIds.size() > MAX_SEATS) {
            throw new BadRequestException("You can book at most " + MAX_SEATS + " seats at a time");
        }

        Booking booking = new Booking();
        booking.setUser(userRepository.getReferenceById(userId));
        booking.setShow(show);
        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        booking.setSeatCount(seatIds.size());
        booking.setTotalAmount(show.getPrice().multiply(BigDecimal.valueOf(seatIds.size())));
        booking.setHoldExpiresAt(Instant.now().plus(holdMinutes, ChronoUnit.MINUTES));
        bookingRepository.save(booking);

        for (Long seatId : seatIds) {
            if (seatRepository.claim(seatId, show.getId(), booking) == 0) {
                throw new SeatUnavailableException("One or more selected seats are no longer available");
            }
        }
        booking.setSeatLabels(seatRepository.findAllById(seatIds).stream()
                .sorted(Comparator.comparing(ShowSeat::getRowLabel).thenComparingInt(ShowSeat::getSeatNumber))
                .map(ShowSeat::label)
                .collect(Collectors.joining(", ")));
        return BookingResponse.from(booking);
    }

    @Transactional(readOnly = true)
    public PageResult<BookingResponse> mine(Long userId, int page, int size) {
        return PageResult.from(bookingRepository.findByUserId(userId, pageable(page, size)), BookingResponse::from);
    }

    @Transactional(readOnly = true)
    public PageResult<BookingResponse> all(int page, int size) {
        return PageResult.from(bookingRepository.findAll(pageable(page, size)), BookingResponse::from);
    }

    @Transactional(readOnly = true)
    public BookingResponse get(Long id, Long userId, boolean admin) {
        Booking b = bookingRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + id));
        assertVisible(b, userId, admin);
        return BookingResponse.from(b);
    }

    /** Cancels an unpaid booking, or refunds and cancels a paid one while the show has not started. */
    @Transactional
    public BookingResponse cancel(Long id, Long userId, boolean admin) {
        Booking b = bookingRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + id));
        assertVisible(b, userId, admin);
        if (b.getStatus() == BookingStatus.CONFIRMED) {
            if (!b.getShow().getStartTime().isAfter(Instant.now())) {
                throw new BadRequestException("Cannot cancel after the show has started");
            }
            paymentRepository.findByBookingIdAndStatus(b.getId(), PaymentStatus.SUCCESS)
                    .forEach(p -> p.setStatus(PaymentStatus.REFUNDED)); // simulated refund
        } else if (b.getStatus() != BookingStatus.PENDING_PAYMENT) {
            throw new BadRequestException("This booking cannot be cancelled (status: " + b.getStatus() + ")");
        }
        seatRepository.release(b.getId());
        b.setStatus(BookingStatus.CANCELLED);
        return BookingResponse.from(b);
    }

    /** Called by the scheduler: frees the seats of an unpaid booking whose hold has run out. */
    @Transactional
    public boolean expireIfUnpaid(Long id) {
        Booking b = bookingRepository.findByIdForUpdate(id).orElse(null);
        if (b == null || b.getStatus() != BookingStatus.PENDING_PAYMENT || b.getHoldExpiresAt().isAfter(Instant.now())) {
            return false; // paid or handled in the meantime
        }
        seatRepository.release(b.getId());
        b.setStatus(BookingStatus.EXPIRED);
        return true;
    }

    private void assertVisible(Booking b, Long userId, boolean admin) {
        if (!admin && !b.getUser().getId().equals(userId)) {
            throw new ResourceNotFoundException("Booking not found: " + b.getId()); // don't reveal it exists
        }
    }

    private PageRequest pageable(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}
