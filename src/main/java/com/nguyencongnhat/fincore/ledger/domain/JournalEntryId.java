package com.nguyencongnhat.fincore.ledger.domain;

import com.nguyencongnhat.fincore.shared.domain.Identifier;
import java.util.Objects;
import java.util.UUID;

public record JournalEntryId(UUID value) implements Identifier<UUID> {
    public JournalEntryId {
        Objects.requireNonNull(value, "journal entry id must not be null");
    }

    public static JournalEntryId generate() {
        return new JournalEntryId(UUID.randomUUID());
    }
}
