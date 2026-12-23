package com.emedical.prescription;

import com.emedical.patient.PatientAllergyRepository;
import com.emedical.pharmacy.MedicineEntity;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Finds exact name matches only, so it does not replace the doctor's judgement. */
@Component
public class AllergyChecker {

    private final PatientAllergyRepository allergies;

    public AllergyChecker(PatientAllergyRepository allergies) {
        this.allergies = allergies;
    }

    /** Names of the medicines that the patient is allergic to. A HashSet makes each lookup O(1). */
    public List<String> findConflicts(Long patientId, Collection<MedicineEntity> medicines) {
        Set<String> known = allergies.findByPatientIdOrderById(patientId).stream()
                .map(allergy -> normal(allergy.getGenericName()))
                .collect(Collectors.toSet());
        return medicines.stream()
                .filter(medicine -> known.contains(normal(medicine.getGenericName())))
                .map(MedicineEntity::getName)
                .distinct()
                .toList();
    }

    private static String normal(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }
}
