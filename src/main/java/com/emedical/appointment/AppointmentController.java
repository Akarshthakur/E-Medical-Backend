package com.emedical.appointment;

import com.emedical.auth.UserIdentity;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/appointments")
public class AppointmentController {

    public record BookRequest(Long slotId, String reason) {
    }

    public record StatusRequest(AppointmentStatus status) {
    }

    private final AppointmentService service;

    public AppointmentController(AppointmentService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasRole('PATIENT')")
    @ResponseStatus(HttpStatus.CREATED)
    public VisitView book(@AuthenticationPrincipal UserIdentity user, @RequestBody BookRequest request) {
        return service.book(user, request.slotId(), request.reason());
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    public List<VisitView> mine(@AuthenticationPrincipal UserIdentity user,
            @RequestParam(required = false) LocalDate date) {
        return service.mine(user, date);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    public VisitView get(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        return service.get(user, id);
    }

    @PatchMapping("/{id}/cancel")
    @PreAuthorize("hasRole('PATIENT')")
    public VisitView cancel(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        return service.cancel(user, id);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('DOCTOR')")
    public VisitView changeStatus(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id,
            @RequestBody StatusRequest request) {
        return service.changeStatus(user, id, request.status());
    }
}
