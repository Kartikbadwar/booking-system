package com.cinema.booking.scheduler;

import com.cinema.booking.entity.BookingStatus;
import com.cinema.booking.repository.BookingRepository;
import com.cinema.booking.service.BookingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/** Releases seats of unpaid bookings once the hold time is over. */
@Slf4j
@Component
@RequiredArgsConstructor
public class BookingExpiryScheduler {

    private final BookingRepository bookingRepository;
    private final BookingService bookingService;

    @Scheduled(fixedDelayString = "${app.booking.expiry-check-ms:30000}")
    public void releaseExpiredHolds() {
        List<Long> ids = bookingRepository.findExpiredIds(BookingStatus.PENDING_PAYMENT, Instant.now());
        int released = 0;
        for (Long id : ids) {
            try {
                if (bookingService.expireIfUnpaid(id)) released++;
            } catch (Exception e) {
                log.error("Failed to expire booking {}", id, e);
            }
        }
        if (released > 0) log.info("Released seats of {} expired booking(s)", released);
    }
}
