package com.cinema.booking.dto;

import com.cinema.booking.entity.Theatre;

public record TheatreResponse(Long id, String name, String city, int seatRows, int seatsPerRow) {
    public static TheatreResponse from(Theatre t) {
        return new TheatreResponse(t.getId(), t.getName(), t.getCity(), t.getSeatRows(), t.getSeatsPerRow());
    }
}
