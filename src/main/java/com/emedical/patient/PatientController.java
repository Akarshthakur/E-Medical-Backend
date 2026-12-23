package com.emedical.patient;

import com.emedical.auth.UserIdentity;
import com.emedical.patient.PatientService.PatientView;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/patients")
public class PatientController {

    public record AllergyRequest(String genericName) {
    }

    private final PatientService service;

    public PatientController(PatientService service) {
        this.service = service;
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('PATIENT')")
    public PatientView me(@AuthenticationPrincipal UserIdentity user) {
        return service.me(user);
    }

    @PostMapping("/me/allergies")
    @PreAuthorize("hasRole('PATIENT')")
    @ResponseStatus(HttpStatus.CREATED)
    public PatientView addAllergy(@AuthenticationPrincipal UserIdentity user, @RequestBody AllergyRequest request) {
        return service.addAllergy(user, request.genericName());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    public PatientView get(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        return service.get(user, id);
    }
}
