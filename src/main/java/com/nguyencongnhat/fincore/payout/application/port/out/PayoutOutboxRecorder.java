package com.nguyencongnhat.fincore.payout.application.port.out;

import com.nguyencongnhat.fincore.payout.domain.PayoutInstruction;
import java.time.Instant;

public interface PayoutOutboxRecorder {
    void recordSucceeded(PayoutInstruction payout, String providerReference, Instant now);

    void recordFailed(PayoutInstruction payout, String code, Instant now);
}
