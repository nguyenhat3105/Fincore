package com.nguyencongnhat.fincore.ledger.application;

import java.util.UUID;

public record JournalView(
        UUID journalEntryId, UUID walletId, long amount, String currency, String status) {}
