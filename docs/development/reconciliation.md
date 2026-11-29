# Payout reconciliation

FINCORE imports normalized UTF-8 CSV reports from a payout provider and compares them with the authoritative internal payout records. Import is idempotent by provider and SHA-256 checksum. An invalid line rolls back the entire report.

## CSV contract

```csv
provider_reference,idempotency_key,amount,currency,status,processed_at
SBX-123,settlement-payout:batch-id,50000,VND,SUCCEEDED,2026-11-30T02:00:00Z
```

Files are limited to 5 MB and 50,000 entries. Amounts use minor units. A report contains one currency and duplicate provider references are rejected.

## Matching rules

Matching first uses the exact provider reference. It falls back to the exact idempotency key only when the report entry has no provider reference. FINCORE never guesses a match from amount or time.

Results are classified as `MATCHED`, `AMOUNT_MISMATCH`, `CURRENCY_MISMATCH`, `STATUS_MISMATCH`, `MISSING_PROVIDER_ENTRY` or `UNEXPECTED_PROVIDER_ENTRY`. Non-matches create immutable evidence plus an `OPEN` discrepancy. Reconciliation does not modify payout, settlement, wallet or ledger records.

## Discrepancy workflow

An administrator can resolve or ignore an open discrepancy only with a non-empty note. The actor, resolution time and audit record are retained. `ReconciliationCompleted` and `ReconciliationDiscrepancyResolved` are published through the transactional outbox to `fincore.reconciliation-events.v1`.

## Operations

The reconciliation health component reports the current number of open discrepancies without marking the service down for a business variance. Metrics track imported reports, completed runs and the open discrepancy gauge.
