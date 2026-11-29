package com.nguyencongnhat.fincore.payout.application;

import com.nguyencongnhat.fincore.audit.application.port.in.RecordAuditUseCase;
import com.nguyencongnhat.fincore.payout.application.port.in.GetPayoutUseCase;
import com.nguyencongnhat.fincore.payout.application.port.in.IngestSettlementBatchReadyUseCase;
import com.nguyencongnhat.fincore.payout.application.port.in.RetryPayoutUseCase;
import com.nguyencongnhat.fincore.payout.application.port.out.PayoutRepository;
import com.nguyencongnhat.fincore.payout.domain.PayoutInstruction;
import java.time.Clock;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PayoutService
        implements IngestSettlementBatchReadyUseCase, GetPayoutUseCase, RetryPayoutUseCase {
    private final PayoutRepository repository;
    private final PayoutProperties properties;
    private final RecordAuditUseCase audit;
    private final Clock clock;

    public PayoutService(
            PayoutRepository repository,
            PayoutProperties properties,
            RecordAuditUseCase audit,
            Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional
    public boolean ingest(SettlementBatchReadyEvent event) {
        Currency currency = Currency.getInstance(event.currency().strip().toUpperCase());
        return repository.insertIfAbsent(
                event.batchId(),
                event.totalAmount(),
                currency.getCurrencyCode(),
                properties.provider(),
                Instant.now(clock));
    }

    @Override
    @Transactional(readOnly = true)
    public PayoutView get(UUID id) {
        return repository
                .find(id)
                .map(PayoutService::view)
                .orElseThrow(PayoutNotFoundException::new);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PayoutView> list(int limit) {
        if (limit < 1 || limit > 100)
            throw new IllegalArgumentException("invalid payout list limit");
        return repository.findRecent(limit).stream().map(PayoutService::view).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PayoutAttemptView> attempts(UUID id) {
        if (repository.find(id).isEmpty()) throw new PayoutNotFoundException();
        return repository.findAttempts(id);
    }

    @Override
    @Transactional
    public PayoutView retry(UUID id, String reason) {
        if (reason == null || reason.isBlank())
            throw new IllegalArgumentException("retry reason is required");
        repository.retryFailed(id, Instant.now(clock));
        audit.record("ADMIN", "USER", "PAYOUT_RETRY_REQUESTED", "PAYOUT", id.toString());
        return get(id);
    }

    static PayoutView view(PayoutInstruction payout) {
        return new PayoutView(
                payout.id(),
                payout.settlementBatchId(),
                payout.amountMinor(),
                payout.currency().getCurrencyCode(),
                payout.status().name(),
                payout.provider(),
                payout.providerReference(),
                payout.attemptCount(),
                payout.nextAttemptAt(),
                payout.failureCode(),
                payout.failureMessage(),
                payout.createdAt(),
                payout.processedAt());
    }
}
