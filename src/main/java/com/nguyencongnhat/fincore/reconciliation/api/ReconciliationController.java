package com.nguyencongnhat.fincore.reconciliation.api;

import com.nguyencongnhat.fincore.reconciliation.application.*;
import com.nguyencongnhat.fincore.reconciliation.application.port.in.ReconciliationUseCase;
import jakarta.validation.Valid;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin/reconciliation")
public class ReconciliationController {
    private final ReconciliationUseCase reconciliation;

    public ReconciliationController(ReconciliationUseCase reconciliation) {
        this.reconciliation = reconciliation;
    }

    @PostMapping(value = "/reports", consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    ProviderReportView importReport(
            @RequestParam String provider,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate businessDate,
            @RequestPart("file") MultipartFile file)
            throws IOException {
        return reconciliation.importCsv(
                provider, businessDate, file.getOriginalFilename(), file.getBytes());
    }

    @GetMapping("/reports")
    List<ProviderReportView> reports(@RequestParam(defaultValue = "20") int limit) {
        return reconciliation.reports(limit);
    }

    @PostMapping("/runs")
    @ResponseStatus(HttpStatus.CREATED)
    ReconciliationRunView run(@Valid @RequestBody CreateReconciliationRunRequest request) {
        return reconciliation.reconcile(request.reportId(), request.cutoffAt());
    }

    @GetMapping("/runs")
    List<ReconciliationRunView> runs(@RequestParam(defaultValue = "20") int limit) {
        return reconciliation.runs(limit);
    }

    @GetMapping("/runs/{id}")
    ReconciliationRunView run(@PathVariable UUID id) {
        return reconciliation.run(id);
    }

    @GetMapping("/runs/{id}/results")
    List<ReconciliationResultView> results(@PathVariable UUID id) {
        return reconciliation.results(id);
    }

    @GetMapping("/discrepancies")
    List<DiscrepancyView> discrepancies(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "20") int limit) {
        return reconciliation.discrepancies(status, limit);
    }

    @PostMapping("/discrepancies/{id}/resolve")
    DiscrepancyView resolve(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody ResolveDiscrepancyRequest request) {
        return reconciliation.resolve(id, jwt.getSubject(), request.note(), false);
    }

    @PostMapping("/discrepancies/{id}/ignore")
    DiscrepancyView ignore(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody ResolveDiscrepancyRequest request) {
        return reconciliation.resolve(id, jwt.getSubject(), request.note(), true);
    }
}
