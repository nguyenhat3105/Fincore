package com.nguyencongnhat.fincore.settlement.application.port.in;

import com.nguyencongnhat.fincore.settlement.application.TransferCompletedEvent;

public interface IngestTransferCompletedUseCase {
    boolean ingest(TransferCompletedEvent event);
}
