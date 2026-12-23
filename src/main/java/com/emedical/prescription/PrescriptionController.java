package com.emedical.prescription;

import com.emedical.auth.UserIdentity;
import com.emedical.prescription.PrescriptionService.PrescriptionRequest;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/v1")
public class PrescriptionController {

    private final PrescriptionService service;
    private final PrescriptionPdf pdf;

    public PrescriptionController(PrescriptionService service, PrescriptionPdf pdf) {
        this.service = service;
        this.pdf = pdf;
    }

    @PostMapping("/prescriptions")
    @PreAuthorize("hasRole('DOCTOR')")
    @ResponseStatus(HttpStatus.CREATED)
    public PrescriptionView create(@AuthenticationPrincipal UserIdentity user,
            @RequestBody PrescriptionRequest request) {
        return service.create(user, request);
    }

    @GetMapping("/prescriptions/{id}")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    public PrescriptionView get(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        return service.get(user, id);
    }

    @GetMapping("/prescriptions/{id}/pdf")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    public ResponseEntity<byte[]> pdf(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        byte[] content = pdf.render(service.get(user, id));
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"prescription-" + id + ".pdf\"")
                .body(content);
    }

    @GetMapping("/patients/{id}/prescriptions")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    public List<PrescriptionView> forPatient(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        return service.forPatient(user, id);
    }
}
