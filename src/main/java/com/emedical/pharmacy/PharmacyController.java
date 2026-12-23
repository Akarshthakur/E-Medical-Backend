package com.emedical.pharmacy;

import com.emedical.auth.Role;
import com.emedical.auth.UserIdentity;
import com.emedical.pharmacy.PharmacyService.MedicineView;
import com.emedical.prescription.PrescriptionStatus;
import com.emedical.prescription.PrescriptionView;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PharmacyController {

    public record StockRequest(Integer add) {
    }

    /** All that a patient needs to choose an allergy. */
    public record MedicineName(Long id, String genericName) {
    }

    private final PharmacyService service;
    private final MedicineRepository medicines;

    public PharmacyController(PharmacyService service, MedicineRepository medicines) {
        this.service = service;
        this.medicines = medicines;
    }

    @GetMapping("/medicines")
    @PreAuthorize("hasAnyRole('DOCTOR', 'PHARMACIST', 'PATIENT')")
    public List<?> medicines(@AuthenticationPrincipal UserIdentity user) {
        List<MedicineEntity> all = medicines.findAllByOrderById();
        return user.role() == Role.PATIENT
                ? all.stream().map(medicine -> new MedicineName(medicine.getId(), medicine.getGenericName())).toList()
                : all.stream().map(MedicineView::of).toList();
    }

    @GetMapping("/pharmacy/prescriptions")
    @PreAuthorize("hasRole('PHARMACIST')")
    public List<PrescriptionView> prescriptions(@AuthenticationPrincipal UserIdentity user,
            @RequestParam(defaultValue = "ISSUED") PrescriptionStatus status) {
        return service.list(user, status);
    }

    @PostMapping("/pharmacy/prescriptions/{id}/dispense")
    @PreAuthorize("hasRole('PHARMACIST')")
    public Map<String, Boolean> dispense(@AuthenticationPrincipal UserIdentity user, @PathVariable Long id) {
        service.dispense(user, id);
        return Map.of("ok", true);
    }

    @PatchMapping("/pharmacy/medicines/{id}/stock")
    @PreAuthorize("hasRole('PHARMACIST')")
    public MedicineView addStock(@PathVariable Long id, @RequestBody StockRequest request) {
        return service.addStock(id, request.add());
    }
}
