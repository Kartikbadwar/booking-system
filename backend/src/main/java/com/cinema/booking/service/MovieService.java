package com.cinema.booking.service;

import com.cinema.booking.dto.MovieRequest;
import com.cinema.booking.dto.MovieResponse;
import com.cinema.booking.dto.PageResult;
import com.cinema.booking.entity.Movie;
import com.cinema.booking.exception.ResourceNotFoundException;
import com.cinema.booking.repository.MovieRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MovieService {

    private final MovieRepository movieRepository;

    @Transactional(readOnly = true)
    public PageResult<MovieResponse> search(String q, int page, int size) {
        String query = (q == null || q.isBlank()) ? "" : q.trim(); // "" = no filter (a null parameter breaks PostgreSQL)
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), Sort.by("title"));
        return PageResult.from(movieRepository.search(query, pageable), MovieResponse::from);
    }

    @Transactional(readOnly = true)
    public MovieResponse get(Long id) {
        return MovieResponse.from(find(id));
    }

    @Transactional
    public MovieResponse create(MovieRequest req) {
        Movie m = new Movie();
        apply(m, req);
        return MovieResponse.from(movieRepository.save(m));
    }

    @Transactional
    public MovieResponse update(Long id, MovieRequest req) {
        Movie m = find(id);
        apply(m, req);
        return MovieResponse.from(m);
    }

    /** Soft delete: existing bookings still point at the movie. */
    @Transactional
    public void delete(Long id) {
        find(id).setActive(false);
    }

    private Movie find(Long id) {
        return movieRepository.findById(id).filter(Movie::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Movie not found: " + id));
    }

    private void apply(Movie m, MovieRequest req) {
        m.setTitle(req.title());
        m.setDescription(req.description());
        m.setDurationMinutes(req.durationMinutes());
        m.setLanguage(req.language());
        m.setGenre(req.genre());
        m.setPosterUrl(req.posterUrl() == null || req.posterUrl().isBlank() ? null : req.posterUrl().trim());
    }
}
