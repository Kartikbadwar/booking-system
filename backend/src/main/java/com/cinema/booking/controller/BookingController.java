package com.cinema.booking.controller;

import com.cinema.booking.dto.*;
import com.cinema.booking.entity.BookingStatus;
import com.cinema.booking.entity.PaymentStatus;
import com.cinema.booking.entity.Role;
import com.cinema.booking.entity.User;
import com.cinema.booking.service.BookingService;
import com.cinema.booking.service.NotificationService;
import com.cinema.booking.service.PaymentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Bookings")
@RestController
@RequestMapping("/api/v1/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;
    private final PaymentService paymentService;
    private final NotificationService notificationService;

    /** Holds the selected seats for a few minutes; pay before the hold expires. */
    @PostMapping
    public ResponseEntity<BookingResponse> book(@AuthenticationPrincipal User user, @Valid @RequestBody BookingRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.create(user.getId(), req));
    }

    @GetMapping
    public PageResult<BookingResponse> mine(@AuthenticationPrincipal User user,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "10") int size) {
        return bookingService.mine(user.getId(), page, size);
    }

    @GetMapping("/{id}")
    public BookingResponse get(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return bookingService.get(id, user.getId(), user.getRole() == Role.ADMIN);
    }

    @PostMapping("/{id}/pay")
    public PaymentResponse pay(@PathVariable Long id, @AuthenticationPrincipal User user,
                               @Valid @RequestBody PaymentRequest req) {
        // a retried payment (same idempotency key) must not send a second e-mail
        boolean alreadyConfirmed = bookingService.get(id, user.getId(), false).status() == BookingStatus.CONFIRMED;
        PaymentResponse res = paymentService.pay(id, user.getId(), req);
        if (res.status() == PaymentStatus.SUCCESS && !alreadyConfirmed) {
            notificationService.sendBookingConfirmation(id); // optional e-mail, never fails the payment
        }
        return res;
    }

    @PostMapping("/{id}/cancel")
    public BookingResponse cancel(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return bookingService.cancel(id, user.getId(), user.getRole() == Role.ADMIN);
    }
}
