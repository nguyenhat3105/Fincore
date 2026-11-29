package com.nguyencongnhat.fincore.settlement.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SettlementBatchTest {
    @Test
    void openBatchAcceptsOnlyMatchingCurrencyAndReadyBatchMustBeClosedAndNonEmpty() {
        Instant now = Instant.parse("2026-11-30T00:00:00Z");
        SettlementBatch open =
                new SettlementBatch(
                        UUID.randomUUID(),
                        "STL-20261130-TEST",
                        Currency.getInstance("VND"),
                        SettlementBatchStatus.OPEN,
                        0,
                        0,
                        0,
                        now,
                        null);
        SettlementItem vnd =
                SettlementItem.pending(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        10_000,
                        Currency.getInstance("VND"),
                        now,
                        now);
        SettlementItem usd =
                SettlementItem.pending(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        100,
                        Currency.getInstance("USD"),
                        now,
                        now);

        assertThatCode(() -> open.requireAccepts(vnd)).doesNotThrowAnyException();
        assertThatThrownBy(() -> open.requireAccepts(usd))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () ->
                                new SettlementBatch(
                                        UUID.randomUUID(),
                                        "STL-EMPTY",
                                        Currency.getInstance("VND"),
                                        SettlementBatchStatus.READY_FOR_PAYOUT,
                                        0,
                                        0,
                                        1,
                                        now,
                                        now))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
