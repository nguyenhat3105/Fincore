package com.nguyencongnhat.fincore.settlement.application;

import com.nguyencongnhat.fincore.settlement.application.port.in.CloseSettlementBatchUseCase;
import com.nguyencongnhat.fincore.settlement.application.port.in.CreateSettlementBatchUseCase;
import com.nguyencongnhat.fincore.settlement.application.port.in.GetSettlementBatchUseCase;
import com.nguyencongnhat.fincore.settlement.application.port.in.IngestTransferCompletedUseCase;
import com.nguyencongnhat.fincore.settlement.application.port.out.SettlementOutboxEventRecorder;
import com.nguyencongnhat.fincore.settlement.application.port.out.SettlementRepository;
import com.nguyencongnhat.fincore.settlement.domain.SettlementBatch;
import com.nguyencongnhat.fincore.settlement.domain.SettlementItem;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettlementService
        implements IngestTransferCompletedUseCase,
                CreateSettlementBatchUseCase,
                CloseSettlementBatchUseCase,
                GetSettlementBatchUseCase {
    private static final DateTimeFormatter REFERENCE_DATE =
            DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    private final SettlementRepository repository;
    private final SettlementOutboxEventRecorder outbox;
    private final Clock clock;
    private final Counter batchesCreated;
    private final Counter batchesReady;

    public SettlementService(
            SettlementRepository repository,
            SettlementOutboxEventRecorder outbox,
            Clock clock,
            MeterRegistry registry) {
        this.repository = repository;
        this.outbox = outbox;
        this.clock = clock;
        this.batchesCreated = registry.counter("fincore.settlement.batches.created");
        this.batchesReady = registry.counter("fincore.settlement.batches.ready");
        registry.gauge("fincore.settlement.items.pending", repository, r -> r.countPendingItems());
    }

    @Override
    @Transactional
    public boolean ingest(TransferCompletedEvent event) {
        Currency currency = Currency.getInstance(event.currency().strip().toUpperCase());
        Instant now = Instant.now(clock);
        return repository.insertItemIfAbsent(
                SettlementItem.pending(
                        event.transferId(),
                        event.sourceWalletId(),
                        event.destinationWalletId(),
                        event.amount(),
                        currency,
                        event.completedAt(),
                        now));
    }

    @Override
    @Transactional
    public SettlementBatchView create(String currencyCode, int maxItems) {
        if (maxItems < 1 || maxItems > 1000) {
            throw new IllegalArgumentException("maxItems must be between 1 and 1000");
        }
        Currency currency = Currency.getInstance(currencyCode.strip().toUpperCase());
        Instant now = Instant.now(clock);
        UUID id = UUID.randomUUID();
        String reference =
                "STL-"
                        + REFERENCE_DATE.format(now)
                        + "-"
                        + id.toString().substring(0, 8).toUpperCase();
        repository.createOpenBatch(id, reference, currency, now);
        SettlementBatch batch = repository.claimPendingItems(id, currency, maxItems);
        if (batch.itemCount() == 0) throw new NoPendingSettlementItemsException();
        batchesCreated.increment();
        return view(batch);
    }

    @Override
    @Transactional
    public SettlementBatchView close(UUID batchId) {
        SettlementBatch batch = repository.close(batchId, Instant.now(clock));
        outbox.recordBatchReady(batch);
        batchesReady.increment();
        return view(batch);
    }

    @Override
    @Transactional(readOnly = true)
    public SettlementBatchView get(UUID batchId) {
        return repository
                .findBatch(batchId)
                .map(SettlementService::view)
                .orElseThrow(SettlementBatchNotFoundException::new);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SettlementBatchView> list(int limit) {
        if (limit < 1 || limit > 100)
            throw new IllegalArgumentException("invalid batch list limit");
        return repository.findRecentBatches(limit).stream().map(SettlementService::view).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SettlementItemView> items(UUID batchId) {
        if (repository.findBatch(batchId).isEmpty()) throw new SettlementBatchNotFoundException();
        return repository.findItems(batchId).stream().map(SettlementService::view).toList();
    }

    private static SettlementBatchView view(SettlementBatch batch) {
        return new SettlementBatchView(
                batch.id(),
                batch.batchReference(),
                batch.currency().getCurrencyCode(),
                batch.status().name(),
                batch.itemCount(),
                batch.totalAmountMinor(),
                batch.createdAt(),
                batch.closedAt());
    }

    private static SettlementItemView view(SettlementItem item) {
        return new SettlementItemView(
                item.id(),
                item.transferId(),
                item.batchId(),
                item.sourceWalletId(),
                item.destinationWalletId(),
                item.amountMinor(),
                item.currency().getCurrencyCode(),
                item.status().name(),
                item.occurredAt());
    }
}
