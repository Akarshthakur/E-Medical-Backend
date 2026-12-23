package com.emedical.patient;

import com.emedical.auth.UserIdentity;
import com.emedical.common.ApiException;
import com.emedical.common.AuditService;
import com.emedical.common.Checks;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PatientService {

    public record AllergyView(Long id, String genericName) {
    }

    public record PatientView(Long id, String uhid, String fullName, String phone, LocalDate dateOfBirth,
            String gender, String bloodGroup, String emergencyContact, List<AllergyView> allergies) {
    }

    private final PatientRepository patients;
    private final PatientAllergyRepository allergies;
    private final PatientAccess access;
    private final AuditService audit;

    public PatientService(PatientRepository patients, PatientAllergyRepository allergies,
            PatientAccess access, AuditService audit) {
        this.patients = patients;
        this.allergies = allergies;
        this.access = access;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PatientView me(UserIdentity user) {
        return view(access.me(user));
    }

    @Transactional
    public PatientView get(UserIdentity user, Long patientId) {
        access.check(user, patientId);
        audit.log(user, "VIEW", "patients", patientId);
        return view(patients.findById(patientId).orElseThrow(() -> ApiException.notFound("Patient")));
    }

    @Transactional
    public PatientView addAllergy(UserIdentity user, String genericName) {
        String name = Checks.text(genericName, 160, "Write the medicine name.");
        PatientEntity patient = access.me(user);
        if (allergies.existsByPatientIdAndGenericNameIgnoreCase(patient.getId(), name)) {
            throw ApiException.conflict("ALREADY_ADDED", "This allergy is already in your list.");
        }
        PatientAllergyEntity saved = allergies.saveAndFlush(new PatientAllergyEntity(patient.getId(), name));
        audit.log(user, "CREATE", "patient_allergies", saved.getId());
        return view(patient);
    }

    private PatientView view(PatientEntity patient) {
        return new PatientView(patient.getId(), patient.getUhid(), patient.getUser().getFullName(),
                patient.getUser().getPhone(), patient.getDateOfBirth(), patient.getGender(),
                patient.getBloodGroup(), patient.getEmergencyContact(),
                allergies.findByPatientIdOrderById(patient.getId()).stream()
                        .map(allergy -> new AllergyView(allergy.getId(), allergy.getGenericName()))
                        .toList());
    }
}
