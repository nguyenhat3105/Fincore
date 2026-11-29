package com.nguyencongnhat.fincore.outbox.application.port.out;

import com.nguyencongnhat.fincore.outbox.domain.OutboxEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxRepository {
    List<OutboxEvent> claimBatch(String workerId, int batchSize, int maxAttempts);

    void markPublished(UUID eventId, String workerId, Instant publishedAt);

    void markFailed(
            UUID eventId, String workerId, int retryCount, Instant nextAttempt, String error);

    int recoverStale(Instant staleBefore);

    long backlogSize();
}
