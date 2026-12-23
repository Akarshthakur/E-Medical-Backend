package com.emedical.doctor;

import java.math.BigDecimal;

public record DoctorView(Long id, String fullName, String qualification, BigDecimal fee, boolean verified,
        Long departmentId, String department) {

    public static DoctorView of(DoctorEntity doctor, boolean showFee) {
        return new DoctorView(doctor.getId(), doctor.getUser().getFullName(), doctor.getQualification(),
                showFee ? doctor.getFee() : null, doctor.isVerified(),
                doctor.getDepartment().getId(), doctor.getDepartment().getName());
    }
}
