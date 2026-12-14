package com.cinema.booking.controller;

import com.cinema.booking.dto.SeatResponse;
import com.cinema.booking.dto.ShowRequest;
import com.cinema.booking.dto.ShowResponse;
import com.cinema.booking.service.ShowService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Shows")
@RestController
@RequestMapping("/api/v1/shows")
@RequiredArgsConstructor
public class ShowController {

    private final ShowService showService;

    /** Upcoming shows, optionally for one movie and/or city. */
    @GetMapping
    public List<ShowResponse> upcoming(@RequestParam(required = false) Long movieId,
                                       @RequestParam(required = false) String city) {
        return showService.upcoming(movieId, city);
    }

    @GetMapping("/{id}")
    public ShowResponse get(@PathVariable Long id) {
        return showService.get(id);
    }

    /** The seat map: every seat with its current status (AVAILABLE, HELD, BOOKED). */
    @GetMapping("/{id}/seats")
    public List<SeatResponse> seats(@PathVariable Long id) {
        return showService.seats(id);
    }

    @PostMapping
    public ResponseEntity<ShowResponse> create(@Valid @RequestBody ShowRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(showService.create(req));
    }
}
