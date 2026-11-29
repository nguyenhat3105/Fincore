package com.nguyencongnhat.fincore.reconciliation.application;

import com.nguyencongnhat.fincore.audit.application.port.in.RecordAuditUseCase;
import com.nguyencongnhat.fincore.reconciliation.application.port.in.ReconciliationUseCase;
import com.nguyencongnhat.fincore.reconciliation.application.port.out.ReconciliationOutboxRecorder;
import com.nguyencongnhat.fincore.reconciliation.application.port.out.ReconciliationRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReconciliationService implements ReconciliationUseCase {
    private final ReconciliationRepository repository;
    private final ReconciliationOutboxRecorder outbox;
    private final RecordAuditUseCase audit;
    private final Clock clock;
    private final Counter imported;
    private final Counter completed;

    public ReconciliationService(
            ReconciliationRepository repository,
            ReconciliationOutboxRecorder outbox,
            RecordAuditUseCase audit,
            Clock clock,
            MeterRegistry registry) {
        this.repository = repository;
        this.outbox = outbox;
        this.audit = audit;
        this.clock = clock;
        this.imported = registry.counter("fincore.reconciliation.reports.imported");
        this.completed = registry.counter("fincore.reconciliation.runs.completed");
        registry.gauge(
                "fincore.reconciliation.discrepancies.open",
                repository,
                ReconciliationRepository::openDiscrepancies);
    }

    @Override
    @Transactional
    public ProviderReportView importCsv(
            String provider, LocalDate businessDate, String fileName, byte[] content) {
        if (provider == null || provider.isBlank() || fileName == null || fileName.isBlank())
            throw new IllegalArgumentException("report metadata is required");
        String normalizedProvider = provider.strip().toLowerCase();
        String checksum = checksum(content);
        ProviderReportView existing =
                repository.findReportByChecksum(normalizedProvider, checksum).orElse(null);
        if (existing != null) return existing;
        List<ProviderReportEntryData> entries = ProviderCsvParser.parse(content);
        long total = entries.stream().mapToLong(ProviderReportEntryData::amount).sum();
        ProviderReportView report =
                repository.saveReport(
                        normalizedProvider,
                        businessDate,
                        fileName,
                        checksum,
                        entries.getFirst().currency(),
                        total,
                        entries,
                        Instant.now(clock));
        audit.record(
                "ADMIN",
                "USER",
                "PROVIDER_REPORT_IMPORTED",
                "PROVIDER_REPORT",
                report.id().toString());
        imported.increment();
        return report;
    }

    @Override
    public List<ProviderReportView> reports(int limit) {
        validateLimit(limit);
        return repository.reports(limit);
    }

    @Override
    @Transactional
    public ReconciliationRunView reconcile(UUID reportId, Instant cutoffAt) {
        ReconciliationRunView run = repository.reconcile(reportId, cutoffAt, Instant.now(clock));
        outbox.recordCompleted(run);
        completed.increment();
        return run;
    }

    @Override
    public ReconciliationRunView run(UUID id) {
        return repository.run(id).orElseThrow(ReconciliationNotFoundException::new);
    }

    @Override
    public List<ReconciliationRunView> runs(int limit) {
        validateLimit(limit);
        return repository.runs(limit);
    }

    @Override
    public List<ReconciliationResultView> results(UUID runId) {
        run(runId);
        return repository.results(runId);
    }

    @Override
    public List<DiscrepancyView> discrepancies(String status, int limit) {
        validateLimit(limit);
        return repository.discrepancies(status, limit);
    }

    @Override
    @Transactional
    public DiscrepancyView resolve(UUID id, String actor, String note, boolean ignored) {
        if (note == null || note.isBlank())
            throw new IllegalArgumentException("resolution note is required");
        DiscrepancyView result =
                repository.resolve(
                        id, ignored ? "IGNORED" : "RESOLVED", actor, note, Instant.now(clock));
        audit.record(
                actor,
                "USER",
                ignored
                        ? "RECONCILIATION_DISCREPANCY_IGNORED"
                        : "RECONCILIATION_DISCREPANCY_RESOLVED",
                "RECONCILIATION_DISCREPANCY",
                id.toString());
        outbox.recordResolved(result);
        return result;
    }

    private static void validateLimit(int limit) {
        if (limit < 1 || limit > 100) throw new IllegalArgumentException("invalid list limit");
    }

    private static String checksum(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
