package com.emedical.lab;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface LabOrderRepository extends JpaRepository<LabOrderEntity, Long> {

    String DETAILED = """
            select o from LabOrderEntity o join fetch o.labTest
            join fetch o.appointment a join fetch a.slot s join fetch s.doctor d join fetch d.user
            join fetch a.patient p join fetch p.user
            """;

    @Query(DETAILED + "where o.id = :id")
    Optional<LabOrderEntity> findDetailed(Long id);

    @Query(DETAILED + "where p.id = :patientId order by o.id desc")
    List<LabOrderEntity> findForPatient(Long patientId);

    @Query(DETAILED + "where o.status = coalesce(:status, o.status) order by o.id")
    List<LabOrderEntity> findByStatus(LabOrderStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from LabOrderEntity o where o.id = :id")
    Optional<LabOrderEntity> lockById(Long id);

    boolean existsByAppointmentIdAndLabTestId(Long appointmentId, Long labTestId);

    @Query("select coalesce(sum(o.labTest.price), 0) from LabOrderEntity o where o.appointment.id = :appointmentId")
    BigDecimal totalPrice(Long appointmentId);
}
