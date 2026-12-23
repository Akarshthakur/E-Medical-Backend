package com.emedical.appointment;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DoctorSlotRepository extends JpaRepository<DoctorSlotEntity, Long> {

    @Query("""
            select s from DoctorSlotEntity s join fetch s.doctor d join fetch d.user join fetch d.department
            where s.id = :id""")
    Optional<DoctorSlotEntity> findDetailed(Long id);

    List<DoctorSlotEntity> findByDoctorIdAndSlotDateOrderByStartTime(Long doctorId, LocalDate slotDate);

    @Query("""
            select s from DoctorSlotEntity s
            where s.doctor.id = :doctorId and s.doctor.verified = true and s.doctor.user.enabled = true
              and s.slotDate = :date and s.startTime > :now
              and not exists (select a.id from AppointmentEntity a where a.slot = s and a.status <> CANCELLED)
            order by s.startTime""")
    List<DoctorSlotEntity> findFree(Long doctorId, LocalDate date, Instant now);

    @Query("""
            select a.slot.id from AppointmentEntity a
            where a.slot.doctor.id = :doctorId and a.slot.slotDate = :date and a.status <> CANCELLED""")
    Set<Long> findTakenIds(Long doctorId, LocalDate date);
}
