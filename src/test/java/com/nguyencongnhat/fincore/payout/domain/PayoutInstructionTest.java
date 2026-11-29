package com.nguyencongnhat.fincore.payout.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PayoutInstructionTest {
    @Test
    void validatesProcessingOwnershipAndProviderConfirmation() {
        Instant now = Instant.parse("2026-11-30T00:00:00Z");
        assertThatCode(() -> payout(PayoutStatus.CREATED, null, null, null, now))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> payout(PayoutStatus.PROCESSING, null, null, null, now))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> payout(PayoutStatus.SUCCEEDED, null, null, now, now))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatCode(() -> payout(PayoutStatus.SUCCEEDED, null, "SBX-1", now, now))
                .doesNotThrowAnyException();
    }

    private PayoutInstruction payout(
            PayoutStatus status, String worker, String reference, Instant processed, Instant now) {
        return new PayoutInstruction(
                UUID.randomUUID(),
                UUID.randomUUID(),
                10_000,
                Currency.getInstance("VND"),
                status,
                "sandbox",
                "settlement-payout:test",
                reference,
                0,
                null,
                worker == null ? null : now,
                worker,
                null,
                null,
                0,
                now,
                processed);
    }
}
