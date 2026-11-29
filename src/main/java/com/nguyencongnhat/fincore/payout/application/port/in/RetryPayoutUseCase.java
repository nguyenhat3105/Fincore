package com.nguyencongnhat.fincore.payout.application.port.in;

import com.nguyencongnhat.fincore.payout.application.PayoutView;
import java.util.UUID;

public interface RetryPayoutUseCase {
    PayoutView retry(UUID id, String reason);
}
