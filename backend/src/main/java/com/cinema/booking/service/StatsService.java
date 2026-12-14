package com.cinema.booking.service;

import com.cinema.booking.dto.AdminStatsResponse;
import com.cinema.booking.entity.BookingStatus;
import com.cinema.booking.repository.BookingRepository;
import com.cinema.booking.repository.MovieRepository;
import com.cinema.booking.repository.MovieShowRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

/** Numbers for the admin dashboard. Only CONFIRMED (paid) bookings count as sales. */
@Service
@RequiredArgsConstructor
public class StatsService {

    private final BookingRepository bookingRepository;
    private final MovieRepository movieRepository;
    private final MovieShowRepository showRepository;

    @Transactional(readOnly = true)
    public AdminStatsResponse stats() {
        BigDecimal revenue = bookingRepository.sumAmountByStatus(BookingStatus.CONFIRMED);
        Long tickets = bookingRepository.sumSeatsByStatus(BookingStatus.CONFIRMED);
        return new AdminStatsResponse(
                bookingRepository.countByStatus(BookingStatus.CONFIRMED),
                tickets == null ? 0L : tickets,
                revenue == null ? BigDecimal.ZERO : revenue,
                movieRepository.countByActiveTrue(),
                showRepository.countByStartTimeAfter(Instant.now()));
    }
}
