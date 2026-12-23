package com.emedical.record;

import com.emedical.auth.UserIdentity;
import com.emedical.record.RecordService.Reading;
import com.emedical.record.RecordService.RecordView;
import com.emedical.record.RecordService.VitalResult;
import com.emedical.record.RecordService.VitalView;
import java.util.List;
import org.springframework.core.io.Resource;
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
public class RecordController {

    public record VitalsRequest(List<Reading> readings) {
    }

    private final RecordService service;

    public RecordController(RecordService service) {
        this.service = service;
    }

    @PostMapping("/records")
    @PreAuthorize("hasRole('PATIENT')")
    @ResponseStatus(HttpStatus.CREATED)
    public RecordView upload(@AuthenticationPrincipal UserIdentity user,
            @RequestParam(required = false) MultipartFile file, @RequestParam(required = false) String type) {
        return service.upload(user, file, type);
    }

    @GetMapping("/records/{id}/file")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    public ResponseEntity<Resource> file(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        return service.file(user, id);
    }

    @GetMapping("/patients/{id}/records")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    public List<RecordView> forPatient(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        return service.forPatient(user, id);
    }

    @PostMapping("/vitals")
    @PreAuthorize("hasRole('PATIENT')")
    @ResponseStatus(HttpStatus.CREATED)
    public VitalResult addVitals(@AuthenticationPrincipal UserIdentity user, @RequestBody VitalsRequest request) {
        return service.addVitals(user, request.readings());
    }

    @GetMapping("/patients/{id}/vitals")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR')")
    public List<VitalView> vitals(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        return service.vitals(user, id);
    }
}
