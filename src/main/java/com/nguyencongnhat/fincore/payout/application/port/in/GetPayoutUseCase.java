package com.nguyencongnhat.fincore.payout.application.port.in;

import com.nguyencongnhat.fincore.payout.application.PayoutAttemptView;
import com.nguyencongnhat.fincore.payout.application.PayoutView;
import java.util.List;
import java.util.UUID;

public interface GetPayoutUseCase {
    PayoutView get(UUID id);

    List<PayoutView> list(int limit);

    List<PayoutAttemptView> attempts(UUID id);
}
