# Production readiness contract

FINCORE treats PostgreSQL as the source of truth and uses transactional outbox delivery for external events. A release is ready only when the build, security, recovery and resilience gates pass for the same commit.

## Runtime contract

| Concern | Contract |
| --- | --- |
| Liveness | `/actuator/health/liveness` reports only the application process state. A dependency outage must not cause a restart loop. |
| Readiness | `/actuator/health/readiness` includes PostgreSQL, Redis, Kafka and outbox state. It returns `503` while a required dependency is unavailable. |
| Shutdown | New traffic stops before a graceful shutdown phase of up to 30 seconds. The container receives a 35-second stop grace period. |
| Database | PostgreSQL is authoritative. A database outage removes the instance from service. |
| Redis | Login and registration rate limits fail closed. Less sensitive authenticated policies fail open and emit outcome metrics. |
| Kafka | Business transactions commit with an outbox row. Publication retries after Kafka recovers. |
| Webhooks | Delivery uses bounded connect/request timeouts and persisted exponential retry state. |

Local staging bounds database connection acquisition to five seconds so readiness can report an outage before the orchestrator probe deadline. Production must keep the application connection timeout below the platform health-check timeout.

## Data invariants

- Every journal has equal debit and credit totals.
- Every completed transfer references a journal with at least two postings.
- Outbox identifiers are non-empty.
- No outbox claim may remain in `PROCESSING` beyond the recovery threshold.
- A retry with the same idempotency key must not create another business transaction.

The executable form is [`scripts/sql/verify-resilience.sql`](../../scripts/sql/verify-resilience.sql).

## Release evidence

Record the commit SHA, immutable image digest, CI result, SBOM, vulnerability gate, local staging result, recovery drill and resilience drill. Do not promote a release if any result belongs to a different commit.

## Operational checklist

1. Confirm CI and supply-chain security are green.
2. Confirm liveness and readiness probes return `UP`.
3. Confirm the backup/restore drill is green.
4. Confirm the resilience drill is green.
5. Confirm the outbox backlog and oldest pending age are within the operating threshold.
6. Confirm rollback points and the current database migration version.
7. Run the authenticated smoke test against the candidate environment.
