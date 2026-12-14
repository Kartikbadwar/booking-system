package com.cinema.booking.controller;

import com.cinema.booking.dto.TheatreRequest;
import com.cinema.booking.dto.TheatreResponse;
import com.cinema.booking.service.TheatreService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Theatres")
@RestController
@RequestMapping("/api/v1/theatres")
@RequiredArgsConstructor
public class TheatreController {

    private final TheatreService theatreService;

    @GetMapping
    public List<TheatreResponse> list(@RequestParam(required = false) String city) {
        return theatreService.list(city);
    }

    @PostMapping
    public ResponseEntity<TheatreResponse> create(@Valid @RequestBody TheatreRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(theatreService.create(req));
    }
}
