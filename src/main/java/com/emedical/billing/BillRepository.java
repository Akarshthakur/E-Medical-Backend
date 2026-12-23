package com.emedical.billing;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface BillRepository extends JpaRepository<BillEntity, Long> {

    @Query("""
            select b from BillEntity b join fetch b.appointment a
            join fetch a.slot s join fetch s.doctor d join fetch d.user join fetch d.department
            join fetch a.patient p join fetch p.user pu
            where pu.id = :userId order by b.id desc""")
    List<BillEntity> findForPatient(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from BillEntity b where b.id = :id")
    Optional<BillEntity> lockById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from BillEntity b where b.appointment.id = :appointmentId")
    Optional<BillEntity> lockByAppointmentId(Long appointmentId);

    @Query("select coalesce(sum(b.paidAmount), 0) from BillEntity b")
    BigDecimal totalPaid();
}
