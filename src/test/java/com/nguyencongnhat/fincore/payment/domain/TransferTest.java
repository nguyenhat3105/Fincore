package com.nguyencongnhat.fincore.payment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransferTest {
    @Test
    void pendingTransferCanCompleteWithJournal() {
        Transfer pending = pending(UUID.randomUUID(), UUID.randomUUID(), 100_000);
        UUID journalId = UUID.randomUUID();

        Transfer completed = pending.complete(journalId, Instant.EPOCH.plusSeconds(1));

        assertThat(completed.status()).isEqualTo(TransferStatus.COMPLETED);
        assertThat(completed.journalEntryId()).isEqualTo(journalId);
    }

    @Test
    void selfTransferIsRejected() {
        UUID walletId = UUID.randomUUID();
        assertThatThrownBy(() -> pending(walletId, walletId, 100))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nonPositiveAmountIsRejected() {
        assertThatThrownBy(() -> pending(UUID.randomUUID(), UUID.randomUUID(), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Transfer pending(UUID source, UUID destination, long amount) {
        return Transfer.pending(
                UUID.randomUUID(),
                source,
                destination,
                amount,
                Currency.getInstance("VND"),
                "key",
                "a".repeat(64),
                Instant.EPOCH);
    }
}
