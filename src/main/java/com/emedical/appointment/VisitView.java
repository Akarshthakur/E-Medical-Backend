package com.emedical.appointment;

import com.emedical.doctor.DoctorView;
import java.time.Instant;
import java.time.LocalDate;

public record VisitView(Long id, Long slotId, Long patientId, String reason, AppointmentStatus status,
        Instant createdAt, int tokenNo, LocalDate slotDate, Instant startTime, DoctorView doctor,
        String patientName, String uhid, Long prescriptionId) {

    public VisitView withoutReason() {
        return new VisitView(id, slotId, patientId, null, status, createdAt, tokenNo, slotDate, startTime, doctor,
                patientName, uhid, prescriptionId);
    }
}
