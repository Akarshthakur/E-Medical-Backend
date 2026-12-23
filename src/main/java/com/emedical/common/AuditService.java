package com.emedical.common;

import com.emedical.auth.UserIdentity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Writes who saw or changed a medical record. It joins the caller's transaction. */
@Service
public class AuditService {

    private final AuditLogRepository repository;
    private final HospitalTime time;

    public AuditService(AuditLogRepository repository, HospitalTime time) {
        this.repository = repository;
        this.time = time;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void log(UserIdentity user, String action, String entity, Long entityId) {
        repository.save(new AuditLogEntity(user.userId(), action, entity, entityId, time.now()));
    }
}
