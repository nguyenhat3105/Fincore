package com.nguyencongnhat.fincore.settlement.application.port.in;

import com.nguyencongnhat.fincore.settlement.application.SettlementBatchView;
import com.nguyencongnhat.fincore.settlement.application.SettlementItemView;
import java.util.List;
import java.util.UUID;

public interface GetSettlementBatchUseCase {
    SettlementBatchView get(UUID batchId);

    List<SettlementBatchView> list(int limit);

    List<SettlementItemView> items(UUID batchId);
}
