package com.nguyencongnhat.fincore.payment.application.port.in;

import com.nguyencongnhat.fincore.payment.application.TransferView;
import java.util.List;
import java.util.UUID;

public interface GetTransferUseCase {
    TransferView getOwned(UUID transferId, UUID requestedBy);

    List<TransferView> list(UUID requestedBy, int limit);
}
