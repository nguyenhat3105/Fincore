package com.nguyencongnhat.fincore.settlement.application.port.in;

import com.nguyencongnhat.fincore.settlement.application.SettlementBatchView;

public interface CreateSettlementBatchUseCase {
    SettlementBatchView create(String currency, int maxItems);
}
