package com.emedical.prescription;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PrescriptionRepository extends JpaRepository<PrescriptionEntity, Long> {

    /** Loads everything a PrescriptionView needs in one query. */
    String DETAILED = """
            select r from PrescriptionEntity r
            left join fetch r.items i left join fetch i.medicine
            join fetch r.appointment a
            join fetch a.slot s join fetch s.doctor d join fetch d.user join fetch d.department
            join fetch a.patient p join fetch p.user
            """;

    @Query(DETAILED + "where r.id = :id")
    Optional<PrescriptionEntity> findDetailed(Long id);

    @Query(DETAILED + "where p.id = :patientId order by r.id desc")
    List<PrescriptionEntity> findForPatient(Long patientId);

    @Query(DETAILED + "where r.status = :status order by r.id")
    List<PrescriptionEntity> findByStatus(PrescriptionStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from PrescriptionEntity r where r.id = :id")
    Optional<PrescriptionEntity> lockById(Long id);

    boolean existsByAppointmentId(Long appointmentId);

    interface PrescriptionLink {
        Long getAppointmentId();

        Long getPrescriptionId();
    }

    @Query("""
            select r.appointment.id as appointmentId, r.id as prescriptionId from PrescriptionEntity r
            where r.appointment.id in :appointmentIds""")
    List<PrescriptionLink> findLinks(Collection<Long> appointmentIds);
}
