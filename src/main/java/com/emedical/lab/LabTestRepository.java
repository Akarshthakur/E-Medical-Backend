package com.emedical.lab;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LabTestRepository extends JpaRepository<LabTestEntity, Long> {
}
