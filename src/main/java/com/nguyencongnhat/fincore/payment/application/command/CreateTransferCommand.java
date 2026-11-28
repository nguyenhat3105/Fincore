package com.nguyencongnhat.fincore.payment.application.command;

import java.util.UUID;

public record CreateTransferCommand(
        UUID requestedBy,
        UUID sourceWalletId,
        UUID destinationWalletId,
        long amount,
        String currency,
        String idempotencyKey) {}
