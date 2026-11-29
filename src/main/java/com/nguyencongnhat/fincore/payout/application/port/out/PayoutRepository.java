package com.nguyencongnhat.fincore.payout.application.port.out;

import com.nguyencongnhat.fincore.payout.application.PayoutAttemptView;
import com.nguyencongnhat.fincore.payout.domain.PayoutInstruction;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayoutRepository {
    boolean insertIfAbsent(
            UUID batchId, long amount, String currency, String provider, Instant now);

    List<PayoutInstruction> claimBatch(String workerId, int batchSize, int maxAttempts);

    void markSucceeded(PayoutInstruction payout, String providerReference, Instant now);

    void markRetry(
            PayoutInstruction payout,
            Instant nextAttempt,
            String code,
            String message,
            Instant now);

    void markFailed(PayoutInstruction payout, String code, String message, Instant now);

    int recoverStale(Instant staleBefore, Instant nextAttempt);

    Optional<PayoutInstruction> find(UUID id);

    List<PayoutInstruction> findRecent(int limit);

    List<PayoutAttemptView> findAttempts(UUID payoutId);

    void retryFailed(UUID payoutId, Instant now);

    long backlogSize();
}
