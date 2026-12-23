package com.emedical.common;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLogEntity, Long> {
    long countByUserIdAndActionAndEntityAndEntityId(Long userId, String action, String entity, Long entityId);
}
