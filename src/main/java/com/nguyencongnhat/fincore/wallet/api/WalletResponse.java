package com.nguyencongnhat.fincore.wallet.api;

import java.util.UUID;

public record WalletResponse(UUID id, UUID ownerId, String currency, String status) {}
