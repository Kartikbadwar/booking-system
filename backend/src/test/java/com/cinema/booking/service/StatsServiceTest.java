package com.cinema.booking.service;

import com.cinema.booking.dto.AdminStatsResponse;
import com.cinema.booking.entity.BookingStatus;
import com.cinema.booking.repository.BookingRepository;
import com.cinema.booking.repository.MovieRepository;
import com.cinema.booking.repository.MovieShowRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StatsServiceTest {

    @Mock BookingRepository bookingRepository;
    @Mock MovieRepository movieRepository;
    @Mock MovieShowRepository showRepository;
    @InjectMocks StatsService statsService;

    @Test
    void statsReportTheConfirmedTotals() {
        when(bookingRepository.sumAmountByStatus(BookingStatus.CONFIRMED)).thenReturn(new BigDecimal("1500.00"));
        when(bookingRepository.sumSeatsByStatus(BookingStatus.CONFIRMED)).thenReturn(6L);
        when(bookingRepository.countByStatus(BookingStatus.CONFIRMED)).thenReturn(3L);
        when(movieRepository.countByActiveTrue()).thenReturn(5L);
        when(showRepository.countByStartTimeAfter(any(Instant.class))).thenReturn(12L);

        AdminStatsResponse s = statsService.stats();

        assertEquals(3, s.confirmedBookings());
        assertEquals(6, s.ticketsSold());
        assertEquals(new BigDecimal("1500.00"), s.revenue());
        assertEquals(5, s.activeMovies());
        assertEquals(12, s.upcomingShows());
    }

    @Test
    void emptySumsBecomeZero() {
        when(bookingRepository.sumAmountByStatus(BookingStatus.CONFIRMED)).thenReturn(null);
        when(bookingRepository.sumSeatsByStatus(BookingStatus.CONFIRMED)).thenReturn(null);

        AdminStatsResponse s = statsService.stats();

        assertEquals(0, s.ticketsSold());
        assertEquals(BigDecimal.ZERO, s.revenue());
    }
}
