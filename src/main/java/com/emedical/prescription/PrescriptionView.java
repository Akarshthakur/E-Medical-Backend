package com.emedical.prescription;

import com.emedical.appointment.VisitView;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PrescriptionView(Long id, Long appointmentId, String diagnosis, String advice,
        String allergyOverrideReason, PrescriptionStatus status, Instant createdAt, VisitView visit,
        List<ItemView> items) {

    public record ItemView(Long id, Long medicineId, String medicineName, String dosage, int days, int quantity,
            BigDecimal unitPrice, int stock) {
    }

    /** The pharmacist does not need to know why the patient came or what the doctor found. */
    public PrescriptionView forPharmacist() {
        return new PrescriptionView(id, appointmentId, null, advice, allergyOverrideReason, status, createdAt,
                visit.withoutReason(), items);
    }
}
