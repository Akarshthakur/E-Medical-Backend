package com.emedical.patient;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PatientRepository extends JpaRepository<PatientEntity, Long> {

    @Query(value = "SELECT nextval('patient_uhid_seq')", nativeQuery = true)
    long nextUhidSequence();
}
