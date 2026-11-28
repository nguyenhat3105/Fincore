package com.nguyencongnhat.fincore.wallet.api;

import java.util.UUID;

public record JournalResponse(
        UUID journalEntryId, UUID walletId, long amount, String currency, String status) {}
