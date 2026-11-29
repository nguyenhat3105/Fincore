package com.nguyencongnhat.fincore.settlement.application.port.out;

import com.nguyencongnhat.fincore.settlement.domain.SettlementBatch;
import com.nguyencongnhat.fincore.settlement.domain.SettlementItem;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SettlementRepository {
    boolean insertItemIfAbsent(SettlementItem item);

    SettlementBatch createOpenBatch(UUID id, String reference, Currency currency, Instant now);

    SettlementBatch claimPendingItems(UUID batchId, Currency currency, int maxItems);

    SettlementBatch close(UUID batchId, Instant now);

    Optional<SettlementBatch> findBatch(UUID batchId);

    List<SettlementBatch> findRecentBatches(int limit);

    List<SettlementItem> findItems(UUID batchId);

    long countPendingItems();
}
