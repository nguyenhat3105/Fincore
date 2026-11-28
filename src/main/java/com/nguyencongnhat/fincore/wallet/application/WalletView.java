package com.nguyencongnhat.fincore.wallet.application;

import java.util.UUID;

public record WalletView(UUID id, UUID ownerId, String currency, String status) {}
