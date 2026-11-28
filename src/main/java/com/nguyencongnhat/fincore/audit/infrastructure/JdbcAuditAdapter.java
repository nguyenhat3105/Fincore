package com.nguyencongnhat.fincore.audit.infrastructure;

import com.nguyencongnhat.fincore.audit.application.port.in.RecordAuditUseCase;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class JdbcAuditAdapter implements RecordAuditUseCase {
    private final JdbcTemplate jdbcTemplate;

    JdbcAuditAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void record(
            String actorId,
            String actorType,
            String action,
            String resourceType,
            String resourceId) {
        jdbcTemplate.update(
                """
                insert into fincore.audit_logs
                    (id, actor_id, actor_type, action, resource_type, resource_id)
                values (?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                actorId,
                actorType,
                action,
                resourceType,
                resourceId);
    }
}
