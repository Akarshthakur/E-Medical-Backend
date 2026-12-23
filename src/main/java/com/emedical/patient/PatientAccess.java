package com.emedical.patient;

import com.emedical.appointment.AppointmentRepository;
import com.emedical.auth.UserIdentity;
import com.emedical.common.ApiException;
import org.springframework.stereotype.Component;

/** Decides who may open a patient's medical data. The role alone is never enough. */
@Component
public class PatientAccess {

    private final PatientRepository patients;
    private final AppointmentRepository appointments;

    public PatientAccess(PatientRepository patients, AppointmentRepository appointments) {
        this.patients = patients;
        this.appointments = appointments;
    }

    /** The patient behind the login token. */
    public PatientEntity me(UserIdentity user) {
        return patients.findByUserId(user.userId()).orElseThrow(() -> ApiException.notFound("Patient"));
    }

    /** Patients open their own data. Doctors need an appointment with the patient that is not cancelled. */
    public void check(UserIdentity user, Long patientId) {
        boolean allowed = switch (user.role()) {
            case PATIENT -> me(user).getId().equals(patientId);
            case DOCTOR -> appointments.doctorHasPatient(user.userId(), patientId);
            default -> false;
        };
        if (!allowed) {
            throw ApiException.forbidden();
        }
    }
}
