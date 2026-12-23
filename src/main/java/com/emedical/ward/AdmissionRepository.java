package com.emedical.ward;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AdmissionRepository extends JpaRepository<AdmissionEntity, Long> {

    @EntityGraph(attributePaths = {"bed", "patient.user", "doctor.user"})
    List<AdmissionEntity> findByDischargedAtIsNull();

    @EntityGraph(attributePaths = {"bed", "patient.user", "doctor.user"})
    List<AdmissionEntity> findTop50ByDischargedAtIsNotNullOrderByDischargedAtDescIdDesc();

    boolean existsByBedIdAndDischargedAtIsNull(Long bedId);

    boolean existsByPatientIdAndDischargedAtIsNull(Long patientId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AdmissionEntity a where a.id = :id")
    Optional<AdmissionEntity> lockById(Long id);
}
