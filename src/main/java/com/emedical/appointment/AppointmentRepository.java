package com.emedical.appointment;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AppointmentRepository extends JpaRepository<AppointmentEntity, Long> {

    /** Loads everything a VisitView needs in one query. */
    String DETAILED = """
            select a from AppointmentEntity a
            join fetch a.slot s join fetch s.doctor d join fetch d.user du join fetch d.department
            join fetch a.patient p join fetch p.user pu
            """;

    @Query(DETAILED + "where a.id = :id")
    Optional<AppointmentEntity> findDetailed(Long id);

    @Query(DETAILED + "where pu.id = :userId and s.slotDate = coalesce(:date, s.slotDate) order by s.startTime, a.id")
    List<AppointmentEntity> findForPatient(Long userId, LocalDate date);

    @Query(DETAILED + "where du.id = :userId and s.slotDate = coalesce(:date, s.slotDate) order by s.startTime, a.id")
    List<AppointmentEntity> findForDoctor(Long userId, LocalDate date);

    /** Call this before any other read of the same appointment, so the status is the latest one. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AppointmentEntity a where a.id = :id")
    Optional<AppointmentEntity> lockById(Long id);

    @Query("""
            select count(a) > 0 from AppointmentEntity a
            where a.slot.doctor.user.id = :doctorUserId and a.patient.id = :patientId and a.status <> CANCELLED""")
    boolean doctorHasPatient(Long doctorUserId, Long patientId);

    @Query("""
            select count(a) > 0 from AppointmentEntity a
            where a.slot.doctor.id = :doctorId and a.status = IN_CONSULTATION""")
    boolean isDoctorBusy(Long doctorId);

    interface QueueRow {
        int getTokenNo();

        AppointmentStatus getStatus();
    }

    @Query("""
            select s.tokenNo as tokenNo, a.status as status from AppointmentEntity a join a.slot s
            where s.doctor.id = :doctorId and s.slotDate = :date order by s.tokenNo""")
    List<QueueRow> findQueue(Long doctorId, LocalDate date);

    @Query("select count(a) from AppointmentEntity a where a.slot.slotDate = :date and a.status <> CANCELLED")
    long countVisits(LocalDate date);

    @Query("select count(a) from AppointmentEntity a where a.slot.slotDate = :date and a.status = BOOKED")
    long countWaiting(LocalDate date);

    interface DepartmentCount {
        String getName();

        long getCount();
    }

    @Query("""
            select dep.name as name, count(a.id) as count from DepartmentEntity dep
            left join DoctorEntity d on d.department = dep
            left join DoctorSlotEntity s on s.doctor = d
            left join AppointmentEntity a on a.slot = s and a.status <> CANCELLED
            group by dep.id, dep.name order by count(a.id) desc, dep.id""")
    List<DepartmentCount> countByDepartment();
}
