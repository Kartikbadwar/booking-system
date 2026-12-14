package com.cinema.booking.dto;

import com.cinema.booking.entity.Movie;

public record MovieResponse(Long id, String title, String description, int durationMinutes, String language, String genre, String posterUrl) {
    public static MovieResponse from(Movie m) {
        return new MovieResponse(m.getId(), m.getTitle(), m.getDescription(), m.getDurationMinutes(), m.getLanguage(), m.getGenre(), m.getPosterUrl());
    }
}
