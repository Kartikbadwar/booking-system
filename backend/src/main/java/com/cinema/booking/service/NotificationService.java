package com.cinema.booking.service;

import com.cinema.booking.entity.Booking;
import com.cinema.booking.repository.BookingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Sends the booking confirmation e-mail. Completely optional: it does nothing unless app.mail.enabled=true
 * and an SMTP server is configured, and a mail failure can never break a payment (errors are only logged).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final BookingRepository bookingRepository;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    @Value("${app.mail.enabled:false}")
    private boolean enabled;

    @Value("${app.mail.from:no-reply@cinebook.local}")
    private String from;

    @Value("${app.mail.timezone:Asia/Kolkata}")
    private String timezone;

    @Transactional(readOnly = true)
    public void sendBookingConfirmation(Long bookingId) {
        if (!enabled) {
            return;
        }
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            return;
        }
        try {
            Booking b = bookingRepository.findById(bookingId).orElse(null);
            if (b == null) {
                return;
            }
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy, h:mm a", Locale.ENGLISH)
                    .withZone(ZoneId.of(timezone));
            String ref = "CB-" + String.format("%06d", b.getId());
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(from);
            msg.setTo(b.getUser().getEmail());
            msg.setSubject("Your tickets are confirmed - " + b.getShow().getMovie().getTitle() + " (" + ref + ")");
            msg.setText("Hi " + b.getUser().getName() + ",\n\n"
                    + "Your booking is confirmed.\n\n"
                    + "Booking reference: " + ref + "\n"
                    + "Movie:   " + b.getShow().getMovie().getTitle() + "\n"
                    + "Theatre: " + b.getShow().getTheatre().getName() + ", " + b.getShow().getTheatre().getCity() + "\n"
                    + "Time:    " + fmt.format(b.getShow().getStartTime()) + "\n"
                    + "Seats:   " + b.getSeatLabels() + "\n"
                    + "Total:   Rs. " + b.getTotalAmount().toBigInteger() + "\n\n"
                    + "Show this reference at the cinema entrance. Enjoy the movie!\n\n"
                    + "CineBook (demo project - payments are simulated)\n");
            // send in the background so a slow SMTP server never slows down the payment response
            CompletableFuture.runAsync(() -> {
                try {
                    sender.send(msg);
                } catch (Exception e) {
                    log.warn("Could not send confirmation e-mail for booking {}: {}", bookingId, e.getMessage());
                }
            });
        } catch (Exception e) {
            log.warn("Could not prepare confirmation e-mail for booking {}: {}", bookingId, e.getMessage());
        }
    }
}
