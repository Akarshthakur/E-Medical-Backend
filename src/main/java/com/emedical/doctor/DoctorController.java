package com.emedical.doctor;

import com.emedical.auth.UserIdentity;
import com.emedical.billing.PaymentSettings;
import com.emedical.common.ApiException;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/doctors")
public class DoctorController {

    private final DoctorRepository doctors;
    private final PaymentSettings payment;

    public DoctorController(DoctorRepository doctors, PaymentSettings payment) {
        this.doctors = doctors;
        this.payment = payment;
    }

    @GetMapping
    @PreAuthorize("hasRole('PATIENT')")
    @Transactional(readOnly = true)
    public List<DoctorView> search(
            @AuthenticationPrincipal UserIdentity user,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(defaultValue = "") String name,
            @RequestParam(required = false) BigDecimal maxFee) {
        boolean showFee = payment.showsPricesTo(user);
        // A hidden fee must not be guessable through the filter
        return doctors.search(departmentId, name.trim(), showFee ? maxFee : null).stream()
                .map(doctor -> DoctorView.of(doctor, showFee))
                .toList();
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('DOCTOR')")
    @Transactional(readOnly = true)
    public DoctorView me(@AuthenticationPrincipal UserIdentity user) {
        return doctors.findByUserId(user.userId())
                .map(doctor -> DoctorView.of(doctor, true))
                .orElseThrow(() -> ApiException.notFound("Doctor"));
    }
}
