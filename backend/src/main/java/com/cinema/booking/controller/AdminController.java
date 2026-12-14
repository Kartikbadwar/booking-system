package com.cinema.booking.controller;

import com.cinema.booking.dto.AdminStatsResponse;
import com.cinema.booking.dto.BookingResponse;
import com.cinema.booking.dto.PageResult;
import com.cinema.booking.service.BookingService;
import com.cinema.booking.service.StatsService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Admin")
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {

    private final BookingService bookingService;
    private final StatsService statsService;

    @GetMapping("/stats")
    public AdminStatsResponse stats() {
        return statsService.stats();
    }

    @GetMapping("/bookings")
    public PageResult<BookingResponse> bookings(@RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return bookingService.all(page, size);
    }
}
