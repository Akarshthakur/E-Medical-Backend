package com.emedical.record;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VitalRepository extends JpaRepository<VitalEntity, Long> {
    List<VitalEntity> findByPatientIdOrderByRecordedAtAscIdAsc(Long patientId);
}
