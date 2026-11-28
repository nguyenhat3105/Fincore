package com.nguyencongnhat.fincore.audit.application.port.in;

public interface RecordAuditUseCase {
    void record(
            String actorId,
            String actorType,
            String action,
            String resourceType,
            String resourceId);
}
