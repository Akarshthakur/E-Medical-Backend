package com.emedical.auth;

import com.emedical.auth.AuthDtos.SessionResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountController {

    public record PasswordRequest(String currentPassword, String newPassword) {
    }

    private final AccountService service;

    public AccountController(AccountService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/account/password")
    @PreAuthorize("isAuthenticated()")
    public SessionResponse changePassword(@AuthenticationPrincipal UserIdentity user,
            @RequestBody PasswordRequest request) {
        return service.changePassword(user, request.currentPassword(), request.newPassword());
    }
}
