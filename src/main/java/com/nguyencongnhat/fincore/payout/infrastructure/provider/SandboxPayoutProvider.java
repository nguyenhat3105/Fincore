package com.nguyencongnhat.fincore.payout.infrastructure.provider;

import com.nguyencongnhat.fincore.payout.application.port.out.PayoutProvider;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
class SandboxPayoutProvider implements PayoutProvider {
    private final Map<String, String> confirmations = new ConcurrentHashMap<>();

    @Override
    public PayoutResult execute(PayoutRequest request) {
        String reference =
                confirmations.computeIfAbsent(
                        request.idempotencyKey(), key -> "SBX-" + UUID.randomUUID());
        return new PayoutResult.Succeeded(reference);
    }
}
