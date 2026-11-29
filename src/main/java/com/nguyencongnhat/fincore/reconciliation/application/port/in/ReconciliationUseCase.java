package com.nguyencongnhat.fincore.reconciliation.application.port.in;

import com.nguyencongnhat.fincore.reconciliation.application.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ReconciliationUseCase {
    ProviderReportView importCsv(
            String provider, LocalDate businessDate, String fileName, byte[] content);

    List<ProviderReportView> reports(int limit);

    ReconciliationRunView reconcile(UUID reportId, Instant cutoffAt);

    ReconciliationRunView run(UUID id);

    List<ReconciliationRunView> runs(int limit);

    List<ReconciliationResultView> results(UUID runId);

    List<DiscrepancyView> discrepancies(String status, int limit);

    DiscrepancyView resolve(UUID id, String actor, String note, boolean ignored);
}
