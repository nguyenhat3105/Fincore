package com.nguyencongnhat.fincore.settlement.application.port.in;

import com.nguyencongnhat.fincore.settlement.application.SettlementBatchView;
import java.util.UUID;

public interface CloseSettlementBatchUseCase {
    SettlementBatchView close(UUID batchId);
}
