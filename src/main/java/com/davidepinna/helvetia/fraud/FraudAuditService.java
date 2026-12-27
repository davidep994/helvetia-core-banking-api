package com.davidepinna.helvetia.fraud;

import com.davidepinna.helvetia.admin.AuditLog;
import com.davidepinna.helvetia.admin.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FraudAuditService {

    private final AuditLogRepository auditLogRepository;

    public FraudAuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    /** Separate transaction: the flag must survive the rollback of the blocked movement. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFlag(Long actorCustomerId, String iban, String rule, String details) {
        auditLogRepository.save(new AuditLog(
                actorCustomerId, "FRAUD_FLAGGED", iban, rule + " - " + details));
    }
}