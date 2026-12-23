package com.emedical.notification;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface NotificationRepository extends JpaRepository<NotificationEntity, Long> {

    @Query("select n.id from NotificationEntity n where n.status = PENDING and n.sendAt <= :now order by n.sendAt")
    List<Long> findDueIds(Instant now);

    @Query("""
            select n from NotificationEntity n join fetch n.user
            left join fetch n.appointment a left join fetch a.slot where n.id = :id""")
    Optional<NotificationEntity> findDetailed(Long id);

    /** Returns 1 only for the first caller, so the same reminder is never sent twice. */
    @Modifying
    @Transactional
    @Query("update NotificationEntity n set n.status = SENT where n.id = :id and n.status = PENDING")
    int claim(Long id);

    @Modifying
    @Transactional
    @Query("update NotificationEntity n set n.status = FAILED where n.id = :id")
    void markFailed(Long id);

    @Modifying(flushAutomatically = true)
    @Transactional
    @Query("delete from NotificationEntity n where n.appointment.id = :appointmentId and n.status = PENDING")
    void deletePending(Long appointmentId);
}
