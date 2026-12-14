package com.cinema.booking.service;

import com.cinema.booking.dto.TheatreRequest;
import com.cinema.booking.dto.TheatreResponse;
import com.cinema.booking.entity.Theatre;
import com.cinema.booking.repository.TheatreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TheatreService {

    private final TheatreRepository theatreRepository;

    @Transactional(readOnly = true)
    public List<TheatreResponse> list(String city) {
        String c = (city == null || city.isBlank()) ? "" : city.trim();
        return theatreRepository.findByCity(c).stream().map(TheatreResponse::from).toList();
    }

    @Transactional
    public TheatreResponse create(TheatreRequest req) {
        Theatre t = new Theatre();
        t.setName(req.name());
        t.setCity(req.city());
        t.setSeatRows(req.seatRows());
        t.setSeatsPerRow(req.seatsPerRow());
        return TheatreResponse.from(theatreRepository.save(t));
    }
}
