package com.emedical.patient;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PatientRepository extends JpaRepository<PatientEntity, Long> {

    @Query(value = "SELECT nextval('patient_uhid_seq')", nativeQuery = true)
    long nextUhidSequence();

    @EntityGraph(attributePaths = "user")
    Optional<PatientEntity> findByUserId(Long userId);
}
