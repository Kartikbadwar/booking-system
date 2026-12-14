package com.cinema.booking.service;

import com.cinema.booking.dto.SeatResponse;
import com.cinema.booking.dto.ShowRequest;
import com.cinema.booking.dto.ShowResponse;
import com.cinema.booking.entity.*;
import com.cinema.booking.exception.BadRequestException;
import com.cinema.booking.exception.ResourceNotFoundException;
import com.cinema.booking.repository.MovieRepository;
import com.cinema.booking.repository.MovieShowRepository;
import com.cinema.booking.repository.ShowSeatRepository;
import com.cinema.booking.repository.TheatreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ShowService {

    private final MovieShowRepository showRepository;
    private final MovieRepository movieRepository;
    private final TheatreRepository theatreRepository;
    private final ShowSeatRepository seatRepository;

    /** Creates the show and generates its seat grid (rows A, B, C... x seats per row) from the theatre layout. */
    @Transactional
    public ShowResponse create(ShowRequest req) {
        Movie movie = movieRepository.findById(req.movieId()).filter(Movie::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Movie not found: " + req.movieId()));
        Theatre theatre = theatreRepository.findById(req.theatreId())
                .orElseThrow(() -> new ResourceNotFoundException("Theatre not found: " + req.theatreId()));
        if (!req.startTime().isAfter(Instant.now())) {
            throw new BadRequestException("Show start time must be in the future");
        }

        MovieShow show = new MovieShow();
        show.setMovie(movie);
        show.setTheatre(theatre);
        show.setStartTime(req.startTime());
        show.setPrice(req.price());
        showRepository.save(show);

        List<ShowSeat> seats = new ArrayList<>();
        for (int r = 0; r < theatre.getSeatRows(); r++) {
            String rowLabel = String.valueOf((char) ('A' + r));
            for (int n = 1; n <= theatre.getSeatsPerRow(); n++) {
                ShowSeat seat = new ShowSeat();
                seat.setShow(show);
                seat.setRowLabel(rowLabel);
                seat.setSeatNumber(n);
                seats.add(seat);
            }
        }
        seatRepository.saveAll(seats);
        return ShowResponse.from(show, seats.size());
    }

    @Transactional(readOnly = true)
    public List<ShowResponse> upcoming(Long movieId, String city) {
        String c = (city == null || city.isBlank()) ? "" : city.trim();
        return showRepository.findUpcoming(Instant.now(), movieId, c).stream()
                .map(s -> ShowResponse.from(s, seatRepository.countByShowIdAndStatus(s.getId(), SeatStatus.AVAILABLE)))
                .toList();
    }

    @Transactional(readOnly = true)
    public ShowResponse get(Long id) {
        MovieShow s = showRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Show not found: " + id));
        return ShowResponse.from(s, seatRepository.countByShowIdAndStatus(id, SeatStatus.AVAILABLE));
    }

    @Transactional(readOnly = true)
    public List<SeatResponse> seats(Long showId) {
        if (!showRepository.existsById(showId)) {
            throw new ResourceNotFoundException("Show not found: " + showId);
        }
        return seatRepository.findByShowIdOrderByRowLabelAscSeatNumberAsc(showId).stream().map(SeatResponse::from).toList();
    }
}
