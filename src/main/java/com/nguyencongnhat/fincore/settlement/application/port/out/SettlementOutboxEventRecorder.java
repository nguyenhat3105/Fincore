package com.nguyencongnhat.fincore.settlement.application.port.out;

import com.nguyencongnhat.fincore.settlement.domain.SettlementBatch;

public interface SettlementOutboxEventRecorder {
    void recordBatchReady(SettlementBatch batch);
}
