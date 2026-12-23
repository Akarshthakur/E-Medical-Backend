package com.emedical.doctor;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface DoctorRepository extends JpaRepository<DoctorEntity, Long> {

    @EntityGraph(attributePaths = {"user", "department"})
    Optional<DoctorEntity> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"user", "department"})
    List<DoctorEntity> findAllByOrderById();

    @Query("""
            select d from DoctorEntity d join fetch d.user u join fetch d.department dep
            where d.verified = true and u.enabled = true
              and dep.id = coalesce(:departmentId, dep.id)
              and d.fee <= coalesce(:maxFee, d.fee)
              and locate(lower(:name), lower(u.fullName)) > 0
            order by d.id""")
    List<DoctorEntity> search(Long departmentId, String name, BigDecimal maxFee);

    /** Makes requests about the same doctor wait for each other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DoctorEntity d where d.id = :id")
    Optional<DoctorEntity> lockById(Long id);

    long countByVerifiedFalse();
}
