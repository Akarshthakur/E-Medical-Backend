package com.emedical.ward;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface BedRepository extends JpaRepository<BedEntity, Long> {

    List<BedEntity> findAllByOrderByWardAscIdAsc();

    Optional<BedEntity> findFirstByWardIgnoreCase(String ward);

    boolean existsByWardIgnoreCaseAndBedNoIgnoreCase(String ward, String bedNo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from BedEntity b where b.id = :id")
    Optional<BedEntity> lockById(Long id);
}
