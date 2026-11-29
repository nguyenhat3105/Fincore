package com.nguyencongnhat.fincore.reconciliation.application.port.out;

import com.nguyencongnhat.fincore.reconciliation.application.DiscrepancyView;
import com.nguyencongnhat.fincore.reconciliation.application.ReconciliationRunView;

public interface ReconciliationOutboxRecorder {
    void recordCompleted(ReconciliationRunView run);

    void recordResolved(DiscrepancyView discrepancy);
}
