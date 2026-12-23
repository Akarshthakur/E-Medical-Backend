package com.emedical.ward;

import com.emedical.auth.UserIdentity;
import com.emedical.ward.WardService.AdmissionView;
import com.emedical.ward.WardService.AdmitRequest;
import com.emedical.ward.WardService.BedRequest;
import com.emedical.ward.WardService.BedView;
import com.emedical.ward.WardService.PatientMatch;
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
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class WardController {

    public record InServiceRequest(Boolean inService) {
    }

    private final WardService service;

    public WardController(WardService service) {
        this.service = service;
    }

    @GetMapping("/beds")
    public List<BedView> beds() {
        return service.beds();
    }

    @PostMapping("/beds")
    @ResponseStatus(HttpStatus.CREATED)
    public BedView addBed(@AuthenticationPrincipal UserIdentity user, @RequestBody BedRequest request) {
        return service.addBed(user, request);
    }

    @PatchMapping("/beds/{id}/in-service")
    public BedView setInService(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id,
            @RequestBody InServiceRequest request) {
        return service.setInService(user, id, request.inService());
    }

    @GetMapping("/patients")
    public List<PatientMatch> patients(@RequestParam(required = false) String search) {
        return service.findPatients(search);
    }

    @GetMapping("/admissions/discharged")
    public List<AdmissionView> discharged() {
        return service.discharged();
    }

    @PostMapping("/admissions")
    @ResponseStatus(HttpStatus.CREATED)
    public AdmissionView admit(@AuthenticationPrincipal UserIdentity user, @RequestBody AdmitRequest request) {
        return service.admit(user, request);
    }

    @PostMapping("/admissions/{id}/discharge")
    public AdmissionView discharge(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        return service.discharge(user, id);
    }
}
