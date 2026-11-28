package com.nguyencongnhat.fincore.payment.application.port.out;

import com.nguyencongnhat.fincore.payment.domain.Transfer;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransferRepository {
    Optional<Transfer> findByRequesterAndIdempotencyKey(UUID requestedBy, String key);

    Optional<Transfer> findById(UUID id);

    Transfer insert(Transfer transfer);

    Transfer complete(Transfer transfer);

    List<Transfer> findRecentByRequester(UUID requestedBy, int limit);
}
