package com.cinema.booking.controller;

import com.cinema.booking.dto.ChangePasswordRequest;
import com.cinema.booking.dto.ProfileResponse;
import com.cinema.booking.entity.User;
import com.cinema.booking.service.AccountService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Account")
@RestController
@RequestMapping("/api/v1/account")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @GetMapping("/me")
    public ProfileResponse me(@AuthenticationPrincipal User user) {
        return accountService.profile(user.getId());
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal User user,
                                               @Valid @RequestBody ChangePasswordRequest req) {
        accountService.changePassword(user.getId(), req);
        return ResponseEntity.noContent().build();
    }
}
