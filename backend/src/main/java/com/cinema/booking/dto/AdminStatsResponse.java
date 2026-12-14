package com.cinema.booking.dto;

import java.math.BigDecimal;

public record AdminStatsResponse(long confirmedBookings, long ticketsSold, BigDecimal revenue,
                                 long activeMovies, long upcomingShows) {
}
