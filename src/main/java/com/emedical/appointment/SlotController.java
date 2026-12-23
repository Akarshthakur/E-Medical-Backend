package com.emedical.appointment;

import com.emedical.appointment.SlotService.SlotView;
import com.emedical.auth.UserIdentity;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/doctors")
public class SlotController {

    public record SlotRequest(LocalDate date, LocalTime from, LocalTime to, Integer minutes) {
    }

    private final SlotService service;

    public SlotController(SlotService service) {
        this.service = service;
    }

    @GetMapping("/{id}/slots")
    @PreAuthorize("hasRole('PATIENT')")
    public List<SlotView> free(@PathVariable Long id, @RequestParam LocalDate date) {
        return service.free(id, date);
    }

    @GetMapping("/me/slots")
    @PreAuthorize("hasRole('DOCTOR')")
    public List<SlotView> mine(@AuthenticationPrincipal UserIdentity user, @RequestParam LocalDate date) {
        return service.mine(user, date);
    }

    @PostMapping("/me/slots")
    @PreAuthorize("hasRole('DOCTOR')")
    @ResponseStatus(HttpStatus.CREATED)
    public List<SlotView> create(@AuthenticationPrincipal UserIdentity user, @RequestBody SlotRequest request) {
        return service.create(user, request.date(), request.from(), request.to(), request.minutes());
    }
}
