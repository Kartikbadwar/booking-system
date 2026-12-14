package com.cinema.booking.dto;

import com.cinema.booking.entity.SeatStatus;
import com.cinema.booking.entity.ShowSeat;

public record SeatResponse(Long id, String rowLabel, int seatNumber, String label, SeatStatus status) {
    public static SeatResponse from(ShowSeat s) {
        return new SeatResponse(s.getId(), s.getRowLabel(), s.getSeatNumber(), s.label(), s.getStatus());
    }
}
