package com.emedical.lab;

import com.emedical.auth.UserIdentity;
import com.emedical.lab.LabService.LabOrderView;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
public class LabController {

    public record LabTestView(Long id, String name, BigDecimal price) {
    }

    public record OrderRequest(Long appointmentId, Long labTestId) {
    }

    private final LabService service;
    private final LabTestRepository tests;

    public LabController(LabService service, LabTestRepository tests) {
        this.service = service;
        this.tests = tests;
    }

    @GetMapping("/lab-tests")
    @PreAuthorize("hasRole('DOCTOR')")
    public List<LabTestView> tests() {
        return tests.findAll(Sort.by("id")).stream()
                .map(test -> new LabTestView(test.getId(), test.getName(), test.getPrice()))
                .toList();
    }

    @PostMapping("/lab-orders")
    @PreAuthorize("hasRole('DOCTOR')")
    @ResponseStatus(HttpStatus.CREATED)
    public LabOrderView order(@AuthenticationPrincipal UserIdentity user, @RequestBody OrderRequest request) {
        return service.order(user, request.appointmentId(), request.labTestId());
    }

    @GetMapping("/lab-orders")
    @PreAuthorize("hasRole('LAB')")
    public List<LabOrderView> list(@RequestParam(required = false) LabOrderStatus status) {
        return service.list(status);
    }

    @PostMapping("/lab-orders/{id}/report")
    @PreAuthorize("hasRole('LAB')")
    public LabOrderView upload(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id,
            @RequestParam(required = false) MultipartFile file) {
        return service.upload(user, id, file);
    }

    @GetMapping("/lab-orders/{id}/report")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    public ResponseEntity<Resource> report(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        return service.report(user, id);
    }

    @GetMapping("/patients/{id}/lab-orders")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    public List<LabOrderView> forPatient(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        return service.forPatient(user, id);
    }
}
