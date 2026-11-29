package com.nguyencongnhat.fincore.payout.application.port.in;

import com.nguyencongnhat.fincore.payout.application.SettlementBatchReadyEvent;

public interface IngestSettlementBatchReadyUseCase {
    boolean ingest(SettlementBatchReadyEvent event);
}
