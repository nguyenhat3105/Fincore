package com.nguyencongnhat.fincore.payout.application.port.out;

import java.util.UUID;

public interface PayoutProvider {
    PayoutResult execute(PayoutRequest request);

    record PayoutRequest(
            UUID payoutId,
            UUID settlementBatchId,
            long amount,
            String currency,
            String idempotencyKey) {}

    sealed interface PayoutResult {
        record Succeeded(String providerReference) implements PayoutResult {}

        record RetryableFailure(String code, String message) implements PayoutResult {}

        record PermanentFailure(String code, String message) implements PayoutResult {}
    }
}
