package com.nguyencongnhat.fincore.payment.application.port.out;

import com.nguyencongnhat.fincore.payment.domain.Transfer;

public interface OutboxEventRecorder {
    void recordTransferCompleted(Transfer transfer);
}
