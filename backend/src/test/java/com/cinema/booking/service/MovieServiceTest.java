package com.cinema.booking.service;

import com.cinema.booking.dto.MovieRequest;
import com.cinema.booking.dto.MovieResponse;
import com.cinema.booking.dto.PageResult;
import com.cinema.booking.entity.Movie;
import com.cinema.booking.exception.ResourceNotFoundException;
import com.cinema.booking.repository.MovieRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MovieServiceTest {

    @Mock MovieRepository movieRepository;
    @InjectMocks MovieService movieService;

    private static Movie movie(long id, boolean active) {
        Movie m = new Movie();
        m.setId(id);
        m.setTitle("Midnight Heist");
        m.setDescription("A thriller");
        m.setDurationMinutes(120);
        m.setLanguage("English");
        m.setGenre("Thriller");
        m.setActive(active);
        return m;
    }

    private static MovieRequest request(String posterUrl) {
        return new MovieRequest("Galactic Run", "Sci-fi", 140, "English", "Sci-Fi", posterUrl);
    }

    @Test
    void searchWithBlankQueryUsesEmptyFilterAndClampsPaging() {
        when(movieRepository.search(eq(""), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(movie(1, true))));

        PageResult<MovieResponse> result = movieService.search("   ", -5, 1000);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(movieRepository).search(eq(""), pageable.capture());
        assertEquals(0, pageable.getValue().getPageNumber(), "negative page becomes 0");
        assertEquals(50, pageable.getValue().getPageSize(), "page size is capped at 50");
        assertEquals(1, result.content().size());
    }

    @Test
    void searchTrimsTheQuery() {
        when(movieRepository.search(eq("heist"), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        movieService.search("  heist ", 0, 10);

        verify(movieRepository).search(eq("heist"), any(Pageable.class));
    }

    @Test
    void getReturnsAnActiveMovie() {
        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie(1, true)));

        assertEquals("Midnight Heist", movieService.get(1L).title());
    }

    @Test
    void getRejectsAnInactiveMovie() {
        when(movieRepository.findById(2L)).thenReturn(Optional.of(movie(2, false)));

        assertThrows(ResourceNotFoundException.class, () -> movieService.get(2L));
    }

    @Test
    void getRejectsAMissingMovie() {
        when(movieRepository.findById(3L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> movieService.get(3L));
    }

    @Test
    void createStoresAllFieldsAndTurnsABlankPosterIntoNull() {
        when(movieRepository.save(any(Movie.class))).thenAnswer(inv -> inv.getArgument(0));

        MovieResponse res = movieService.create(request("   "));

        assertEquals("Galactic Run", res.title());
        assertEquals(140, res.durationMinutes());
        assertNull(res.posterUrl());
    }

    @Test
    void createKeepsATrimmedPosterPath() {
        when(movieRepository.save(any(Movie.class))).thenAnswer(inv -> inv.getArgument(0));

        MovieResponse res = movieService.create(request(" /posters/galactic-run.jpg "));

        assertEquals("/posters/galactic-run.jpg", res.posterUrl());
    }

    @Test
    void updateChangesTheMovie() {
        Movie existing = movie(4, true);
        when(movieRepository.findById(4L)).thenReturn(Optional.of(existing));

        MovieResponse res = movieService.update(4L, request(null));

        assertEquals("Galactic Run", res.title());
        assertEquals("Sci-Fi", existing.getGenre());
    }

    @Test
    void deleteIsASoftDelete() {
        Movie existing = movie(5, true);
        when(movieRepository.findById(5L)).thenReturn(Optional.of(existing));

        movieService.delete(5L);

        assertFalse(existing.isActive());
        verify(movieRepository, never()).delete(any(Movie.class));
    }
}
