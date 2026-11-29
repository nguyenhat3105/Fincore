package com.nguyencongnhat.fincore.reconciliation.application;

import java.util.UUID;

public record ReconciliationResultView(
        UUID id,
        UUID payoutId,
        UUID providerEntryId,
        String resultType,
        Long internalAmount,
        Long providerAmount,
        String internalCurrency,
        String providerCurrency,
        String internalStatus,
        String providerStatus) {}
