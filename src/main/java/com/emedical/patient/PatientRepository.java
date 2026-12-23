package com.emedical.patient;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PatientRepository extends JpaRepository<PatientEntity, Long> {

    @Query(value = "SELECT nextval('patient_uhid_seq')", nativeQuery = true)
    long nextUhidSequence();

    @EntityGraph(attributePaths = "user")
    Optional<PatientEntity> findByUserId(Long userId);

    /** locate() and not LIKE, so % and _ are ordinary letters. */
    @Query("""
            select p from PatientEntity p join fetch p.user u
            where locate(lower(:text), lower(u.fullName)) > 0 or locate(lower(:text), lower(p.uhid)) > 0
            order by u.fullName, p.id
            """)
    List<PatientEntity> search(String text, Limit limit);
}
