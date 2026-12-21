# Local resilience drill

The drill proves that dependency failures are observable, the application avoids restart loops, required dependencies control readiness, and financial data remains consistent after recovery.

## Prerequisites

- Docker Desktop or Docker Engine with Compose v2.
- A built `fincore:local-staging` image.
- A populated `.env.staging` copied from `.env.staging.example`.
- The local staging stack is healthy and an authenticated smoke test has passed.

## Run

```powershell
./scripts/run-resilience-drill.ps1 -EnvFile .env.staging
```

The script stops and restores PostgreSQL, Redis and Kafka one at a time, verifies the probe contract, confirms Redis fail-closed login behavior, restarts FINCORE gracefully and runs the recovery integrity SQL. It never removes volumes.

The report is written to `build/reports/resilience/report.txt` and contains no credentials.

## Expected behavior

| Drill | During outage | After recovery |
| --- | --- | --- |
| PostgreSQL | Readiness `DOWN`; liveness `UP` | Readiness returns `UP`; integrity SQL passes |
| Redis | Readiness `DOWN`; login returns `503` | Readiness returns `UP`; rate limiter resumes |
| Kafka | Readiness `DOWN`; system API remains available | Readiness returns `UP`; outbox can drain |
| Application restart | Container stops within its grace period | Both probes return `UP`; integrity SQL passes |

## Failure handling

Do not delete volumes after an unexpected failure. Capture `docker compose logs --no-color`, the generated report, container state and the current commit. Follow the [incident-response runbook](incident-response.md), then use the [backup/restore runbook](backup-restore.md) only when data recovery is actually required.

GitHub Actions also runs the drill on relevant changes, on demand and weekly. Its workflow is `.github/workflows/resilience.yml`.
