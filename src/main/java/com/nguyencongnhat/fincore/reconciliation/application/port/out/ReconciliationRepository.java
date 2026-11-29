package com.nguyencongnhat.fincore.reconciliation.application.port.out;

import com.nguyencongnhat.fincore.reconciliation.application.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReconciliationRepository {
    ProviderReportView saveReport(
            String provider,
            LocalDate businessDate,
            String fileName,
            String checksum,
            String currency,
            long totalAmount,
            List<ProviderReportEntryData> entries,
            Instant now);

    Optional<ProviderReportView> findReportByChecksum(String provider, String checksum);

    List<ProviderReportView> reports(int limit);

    ReconciliationRunView reconcile(UUID reportId, Instant cutoffAt, Instant now);

    List<ReconciliationRunView> runs(int limit);

    Optional<ReconciliationRunView> run(UUID id);

    List<ReconciliationResultView> results(UUID runId);

    List<DiscrepancyView> discrepancies(String status, int limit);

    DiscrepancyView resolve(UUID id, String status, String actor, String note, Instant now);

    long openDiscrepancies();
}
