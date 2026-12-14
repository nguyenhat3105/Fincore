# Backup and restore

PostgreSQL is FINCORE's source of truth. Redis contains disposable cache and rate-limit state; Kafka transports events and is not a ledger recovery source. Application rollback and database recovery are separate operations: never reverse an applied migration as part of an application rollback.

## Local recovery baseline

The local staging drill targets an RPO of the selected backup timestamp and an RTO of 15 minutes for restore plus verification. These are development baselines, not production guarantees.

Create a consistent custom-format backup while local staging remains online:

```powershell
.\scripts\backup-local-staging.ps1
```

The command writes an ignored `.dump`, a SHA-256 sidecar and a JSON manifest under `backups/local-staging`. The manifest contains no row data or credentials; it records the commit, migration version and counts for financially significant tables.

Restore into an isolated verification database:

```powershell
.\scripts\restore-local-staging.ps1 `
  -BackupFile .\backups\local-staging\fincore_YYYYMMDD_HHMMSS.dump `
  -TargetDatabase fincore_restore `
  -RemoveAfterVerification
```

The restore command refuses the source database name and an existing target. Before restore it checks both SHA-256 sources. After restore it verifies:

- Flyway migration version and snapshot row counts;
- balanced debit and credit totals for every journal entry;
- completed transfer journal and posting references;
- settlement references to transfers, wallets and batches;
- non-empty outbox aggregate and event identifiers.

Any failed check returns a non-zero exit code and removes the newly created verification database. Without `-RemoveAfterVerification`, a successful target remains available for further inspection.

## Recovery procedure

1. Preserve the original database and incident evidence.
2. Select the required recovery point and verify the backup checksum.
3. Restore to a new database, never over the source.
4. Run the integrity and manifest comparisons.
5. Record the recovery point, image digest, commit, duration and verification output.
6. Obtain explicit approval before changing application connectivity.
7. Run health and authenticated smoke tests after the switch.
8. Retain the original database until the incident is closed.

If restore or verification fails, keep the source unchanged, remove only the failed verification database, retain logs and try a known-good earlier recovery point. Do not edit financial rows manually to force a check to pass.

## Automation

The `Backup and restore drill` GitHub Actions workflow builds the application, creates representative data, backs it up, restores it to a separate database and runs the same integrity checks. Dump files are deliberately not uploaded as workflow artifacts because they may contain sensitive data.

For cloud recovery, restore RDS to a new instance or point in time, run equivalent validation, and switch traffic only after explicit operational approval. See the [incident response runbook](incident-response.md).
