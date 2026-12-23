package com.emedical.patient;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PatientAllergyRepository extends JpaRepository<PatientAllergyEntity, Long> {
    List<PatientAllergyEntity> findByPatientIdOrderById(Long patientId);

    boolean existsByPatientIdAndGenericNameIgnoreCase(Long patientId, String genericName);
}
