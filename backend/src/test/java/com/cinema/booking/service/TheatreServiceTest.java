package com.cinema.booking.service;

import com.cinema.booking.dto.TheatreRequest;
import com.cinema.booking.dto.TheatreResponse;
import com.cinema.booking.entity.Theatre;
import com.cinema.booking.repository.TheatreRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TheatreServiceTest {

    @Mock TheatreRepository theatreRepository;
    @InjectMocks TheatreService theatreService;

    @Test
    void listTrimsTheCityAndUsesAnEmptyFilterWhenBlank() {
        Theatre t = new Theatre();
        t.setName("PVR Central");
        t.setCity("Pune");
        t.setSeatRows(5);
        t.setSeatsPerRow(10);
        when(theatreRepository.findByCity("Pune")).thenReturn(List.of(t));
        when(theatreRepository.findByCity("")).thenReturn(List.of());

        List<TheatreResponse> pune = theatreService.list("  Pune ");

        assertEquals(1, pune.size());
        assertEquals(10, pune.get(0).seatsPerRow());
        assertEquals(0, theatreService.list("   ").size());
        verify(theatreRepository).findByCity("");
    }

    @Test
    void createStoresAllTheatreFields() {
        when(theatreRepository.save(any(Theatre.class))).thenAnswer(inv -> inv.getArgument(0));

        TheatreResponse res = theatreService.create(new TheatreRequest("INOX", "Mumbai", 8, 12));

        assertEquals("INOX", res.name());
        assertEquals("Mumbai", res.city());
        assertEquals(8, res.seatRows());
    }
}
