package com.cinema.booking.service;

import com.cinema.booking.dto.SeatResponse;
import com.cinema.booking.dto.ShowRequest;
import com.cinema.booking.dto.ShowResponse;
import com.cinema.booking.entity.Movie;
import com.cinema.booking.entity.MovieShow;
import com.cinema.booking.entity.SeatStatus;
import com.cinema.booking.entity.ShowSeat;
import com.cinema.booking.entity.Theatre;
import com.cinema.booking.exception.BadRequestException;
import com.cinema.booking.exception.ResourceNotFoundException;
import com.cinema.booking.repository.MovieRepository;
import com.cinema.booking.repository.MovieShowRepository;
import com.cinema.booking.repository.ShowSeatRepository;
import com.cinema.booking.repository.TheatreRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShowServiceTest {

    @Mock MovieShowRepository showRepository;
    @Mock MovieRepository movieRepository;
    @Mock TheatreRepository theatreRepository;
    @Mock ShowSeatRepository seatRepository;
    @InjectMocks ShowService showService;

    private static Movie movie(boolean active) {
        Movie m = new Movie();
        m.setId(1L);
        m.setTitle("Midnight Heist");
        m.setActive(active);
        return m;
    }

    private static Theatre theatre() {
        Theatre t = new Theatre();
        t.setId(2L);
        t.setName("PVR Central");
        t.setCity("Pune");
        t.setSeatRows(2);
        t.setSeatsPerRow(3);
        return t;
    }

    private static MovieShow show() {
        MovieShow s = new MovieShow();
        s.setId(9L);
        s.setMovie(movie(true));
        s.setTheatre(theatre());
        s.setStartTime(Instant.now().plus(1, ChronoUnit.DAYS));
        s.setPrice(new BigDecimal("250.00"));
        return s;
    }

    private static ShowRequest request(Instant start) {
        return new ShowRequest(1L, 2L, start, new BigDecimal("250.00"));
    }

    @Test
    void createBuildsOneSeatForEveryRowAndColumn() {
        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie(true)));
        when(theatreRepository.findById(2L)).thenReturn(Optional.of(theatre()));

        ShowResponse res = showService.create(request(Instant.now().plus(1, ChronoUnit.DAYS)));

        ArgumentCaptor<List<ShowSeat>> seats = ArgumentCaptor.forClass(List.class);
        verify(seatRepository).saveAll(seats.capture());
        assertEquals(6, seats.getValue().size(), "2 rows x 3 seats");
        assertEquals("A", seats.getValue().get(0).getRowLabel());
        assertEquals("B", seats.getValue().get(5).getRowLabel());
        assertEquals(3, seats.getValue().get(5).getSeatNumber());
        assertEquals(6, res.seatsLeft());
    }

    @Test
    void createRejectsAnInactiveMovie() {
        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie(false)));

        assertThrows(ResourceNotFoundException.class, () -> showService.create(request(Instant.now().plus(1, ChronoUnit.DAYS))));

        verify(showRepository, never()).save(any());
    }

    @Test
    void createRejectsAStartTimeInThePast() {
        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie(true)));
        when(theatreRepository.findById(2L)).thenReturn(Optional.of(theatre()));

        assertThrows(BadRequestException.class, () -> showService.create(request(Instant.now().minus(1, ChronoUnit.HOURS))));

        verify(seatRepository, never()).saveAll(any());
    }

    @Test
    void upcomingTrimsTheCityAndAddsSeatsLeft() {
        MovieShow s = show();
        when(showRepository.findUpcoming(any(Instant.class), eq(1L), eq("Pune"))).thenReturn(List.of(s));
        when(seatRepository.countByShowIdAndStatus(9L, SeatStatus.AVAILABLE)).thenReturn(4L);

        List<ShowResponse> result = showService.upcoming(1L, "  Pune ");

        assertEquals(1, result.size());
        assertEquals(4, result.get(0).seatsLeft());
        assertEquals("PVR Central", result.get(0).theatreName());
    }

    @Test
    void getRejectsAMissingShow() {
        when(showRepository.findById(5L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> showService.get(5L));
    }

    @Test
    void seatsAreListedForAnExistingShowOnly() {
        ShowSeat seat = new ShowSeat();
        seat.setRowLabel("A");
        seat.setSeatNumber(1);
        when(showRepository.existsById(9L)).thenReturn(true);
        when(showRepository.existsById(8L)).thenReturn(false);
        when(seatRepository.findByShowIdOrderByRowLabelAscSeatNumberAsc(9L)).thenReturn(List.of(seat));

        List<SeatResponse> seats = showService.seats(9L);

        assertEquals(1, seats.size());
        assertEquals("A", seats.get(0).rowLabel());
        assertThrows(ResourceNotFoundException.class, () -> showService.seats(8L));
    }
}
