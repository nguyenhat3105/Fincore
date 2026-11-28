package com.nguyencongnhat.fincore.ledger.application.port.in;

import com.nguyencongnhat.fincore.ledger.application.TransferPostingView;
import java.util.Currency;
import java.util.UUID;

public interface PostTransferUseCase {
    TransferPostingView postTransfer(
            UUID transferId,
            UUID sourceWalletId,
            UUID destinationWalletId,
            long amountMinor,
            Currency currency);
}
