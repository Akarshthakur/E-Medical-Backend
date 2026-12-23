package com.emedical.blood;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BloodStockRepository extends JpaRepository<BloodStockEntity, Long> {
    List<BloodStockEntity> findAllByOrderById();

    Optional<BloodStockEntity> findByBloodGroup(String bloodGroup);
}
