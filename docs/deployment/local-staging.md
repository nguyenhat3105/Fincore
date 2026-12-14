# Local staging

Local staging exercises the same container and one-shot Flyway contract used by AWS without requiring a cloud account. It runs PostgreSQL, password-protected Redis, Kafka, FINCORE, Prometheus and Grafana on isolated Docker networks.

## Deploy

Docker Desktop with Compose v2 is required. From PowerShell:

```powershell
.\scripts\deploy-local-staging.ps1
```

On the first run, the script creates the ignored `.env.staging` file with random local secrets. It then:

1. Preserves an existing candidate image as `fincore:local-staging-previous`.
2. Builds `fincore:local-staging` without mounting source code.
3. Starts PostgreSQL, Redis and Kafka without publishing their ports.
4. Runs the one-shot Flyway migration container.
5. Starts FINCORE only after migration succeeds.
6. Runs authenticated register, login and wallet smoke tests.
7. Verifies Prometheus scraping and Grafana health.

Endpoints are bound to loopback only:

- FINCORE: `http://127.0.0.1:18080`
- Prometheus: `http://127.0.0.1:19090`
- Grafana: `http://127.0.0.1:13000`

Read the Grafana password from the ignored `.env.staging` file. Never commit that file.

## Verify and stop

```powershell
.\scripts\verify-local-staging.ps1
.\scripts\stop-local-staging.ps1
```

Preserve data volumes by default. To delete all local staging data:

```powershell
.\scripts\stop-local-staging.ps1 -RemoveVolumes
```

## Roll back the application

Rollback changes only the application image; it never reverses database migrations:

```powershell
.\scripts\rollback-local-staging.ps1 `
  -ImageTag fincore:local-staging-previous `
  -Confirm rollback-local-staging
```

Every schema change must therefore remain compatible with the previous application image.

## Backup and recovery drill

Create a PostgreSQL snapshot and prove that it can be restored without modifying the running source database:

```powershell
.\scripts\backup-local-staging.ps1
.\scripts\restore-local-staging.ps1 `
  -BackupFile .\backups\local-staging\fincore_YYYYMMDD_HHMMSS.dump `
  -TargetDatabase fincore_restore `
  -RemoveAfterVerification
```

See the [backup and restore runbook](backup-restore.md) for checksum, integrity and incident requirements.

## Failure exercises

- Add an invalid migration and confirm `migration` exits non-zero while FINCORE remains stopped.
- Stop PostgreSQL, Redis or Kafka and confirm application health becomes `DOWN`.
- Stop the FINCORE container and confirm the restart policy recreates a healthy process.
- Use the previous image to rehearse application rollback, then run the smoke test again.

The `Local staging` GitHub workflow repeats the build, migration gate, smoke test and observability checks on `main` and pull requests.
