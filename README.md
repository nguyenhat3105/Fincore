# FINCORE

FINCORE is a portfolio-grade digital wallet and payment settlement platform. The project is being built as a Java 21 modular monolith with explicit domain boundaries and production-oriented engineering practices.

## Current status

Day 13 adds secured Prometheus metrics, validated correlation IDs, structured production logs, cached workflow backlog gauges and a repeatable k6 performance baseline.

## Technology stack

- Java 21
- Spring Boot 3
- Gradle
- Spring Web, Validation, Security and Actuator
- JUnit 5, MockMvc and JaCoCo
- ArchUnit
- PostgreSQL, Flyway, Redis and Kafka
- Testcontainers
- Spotless

## Prerequisites

- JDK 21
- Git
- Docker Desktop

## Run locally

```powershell
.\scripts\start-infrastructure.ps1
.\gradlew.bat clean build
.\gradlew.bat bootRun
```

The application starts on `http://localhost:8080` by default. Override the port with `FINCORE_SERVER_PORT`.

Local runtime dependencies are PostgreSQL, Redis and Kafka. Kafka UI is available at `http://localhost:8081`. See the [local infrastructure guide](docs/development/local-infrastructure.md) for ports, environment overrides, Testcontainers and reset instructions.

Financial integration events use at-least-once delivery through the transactional outbox. See the [outbox delivery guide](docs/development/outbox-delivery.md) for guarantees, configuration and operational recovery.

Completed transfers are consumed into settlement items and grouped safely by concurrent workers. See the [settlement guide](docs/development/settlement.md) for invariants, APIs and event contracts.

Ready settlement batches are executed through an idempotent payout provider boundary. See the [payout guide](docs/development/payout.md) for state transitions, retry behavior and operational controls.

Provider reports are reconciled against internal payouts without fuzzy matching or automatic financial mutation. See the [reconciliation guide](docs/development/reconciliation.md).

Supported integration events can be delivered to merchant endpoints with a replay-resistant HMAC signature. See the [webhook guide](docs/development/webhooks.md).

Public and authenticated APIs share multi-instance Redis quotas without storing raw client identities. See the [rate-limiting guide](docs/development/rate-limiting.md).

Prometheus metrics, correlation rules, safe logging and initial engineering objectives are documented in the [observability guide](docs/development/observability.md). The repeatable load baseline is described in the [performance testing guide](docs/development/performance-testing.md).

## Run verification

```powershell
.\gradlew.bat clean check
.\gradlew.bat test jacocoTestReport
```

Coverage reports are written to `build/reports/jacoco/test/html/index.html`.

## CI/CD

Every push and pull request runs formatting checks, compilation, unit tests, ArchUnit rules, coverage generation and JAR packaging. Successful `main` and `v*` builds publish a non-root container image to GitHub Container Registry after independently verifying the release candidate.

AWS staging is defined as Terraform modules with GitHub OIDC plan and guarded ECS deployment workflows. No cloud resources are created automatically. See the [AWS staging runbook](docs/deployment/aws-staging.md) and [security model](docs/deployment/aws-security.md).

Without an AWS account, the same migration and release contract can be exercised with the isolated [local staging environment](docs/deployment/local-staging.md), including PostgreSQL, Redis, Kafka, Prometheus, Grafana and authenticated smoke tests.

The [backup and restore runbook](docs/deployment/backup-restore.md) exercises checksum-protected PostgreSQL recovery and financial integrity verification without overwriting the source database.

The [software supply chain runbook](docs/deployment/software-supply-chain.md) covers pinned container bases, CycloneDX SBOMs, vulnerability gates, BuildKit attestations and keyless image signing.

The [production readiness contract](docs/deployment/production-readiness.md) and [resilience drill](docs/deployment/resilience-drill.md) define probe behavior, graceful recovery and executable financial integrity checks.

See the [Git workflow](docs/development/git-workflow.md) for branch, commit and pull-request conventions.

## Available endpoints

| Method | Endpoint | Public | Purpose |
|---|---|---:|---|
| GET | `/api/v1/system/info` | Yes | Safe application information |
| POST | `/api/v1/auth/register` | Yes | Register a customer account |
| POST | `/api/v1/auth/login` | Yes | Issue a JWT access token |
| GET | `/api/v1/users/me` | No | Current authenticated user |
| POST | `/api/v1/wallets` | No | Create a wallet for the authenticated user |
| GET | `/api/v1/wallets` | No | List the authenticated user's wallets |
| GET | `/api/v1/wallets/{id}` | No | Read an owned wallet |
| GET | `/api/v1/wallets/{id}/balance` | No | Read a ledger-derived balance |
| POST | `/api/v1/transfers` | No | Atomically transfer funds between wallets |
| GET | `/api/v1/transfers/{id}` | No | Read an owned transfer |
| GET | `/api/v1/transfers` | No | List recent transfers for the authenticated user |
| POST | `/api/v1/admin/settlement-batches` | Admin | Create a batch from pending settlement items |
| POST | `/api/v1/admin/settlement-batches/{id}/close` | Admin | Close a batch for payout |
| GET | `/api/v1/admin/settlement-batches` | Admin | List recent settlement batches |
| GET | `/api/v1/admin/settlement-batches/{id}` | Admin | Read a settlement batch |
| GET | `/api/v1/admin/settlement-batches/{id}/items` | Admin | List the items in a batch |
| GET | `/api/v1/admin/payouts` | Admin | List payout instructions |
| GET | `/api/v1/admin/payouts/{id}` | Admin | Read a payout instruction |
| GET | `/api/v1/admin/payouts/{id}/attempts` | Admin | Read payout attempt history |
| POST | `/api/v1/admin/payouts/{id}/retry` | Admin | Retry a failed payout |
| POST | `/api/v1/admin/reconciliation/reports` | Admin | Import a provider CSV report |
| POST | `/api/v1/admin/reconciliation/runs` | Admin | Run deterministic payout reconciliation |
| GET | `/api/v1/admin/reconciliation/runs/{id}/results` | Admin | Read reconciliation results |
| GET | `/api/v1/admin/reconciliation/discrepancies` | Admin | List reconciliation discrepancies |
| POST | `/api/v1/admin/webhook-subscriptions` | Admin | Create a signed webhook subscription |
| GET | `/api/v1/admin/webhook-subscriptions` | Admin | List webhook subscriptions |
| POST | `/api/v1/admin/webhook-subscriptions/{id}/pause` | Admin | Pause a subscription |
| POST | `/api/v1/admin/webhook-subscriptions/{id}/resume` | Admin | Resume a subscription |
| GET | `/api/v1/admin/webhook-deliveries` | Admin | List webhook deliveries |
| GET | `/actuator/health` | Yes | Application health |
| GET | `/actuator/info` | Yes | Actuator application information |

All other endpoints require a valid Bearer token. Routes below `/api/v1/admin/**` require the `ADMIN` role. See the [identity API guide](docs/development/identity-api.md).

## Project structure

```text
src/main/java/com/nguyencongnhat/fincore/
|-- FincoreApplication.java
|-- system/
|   |-- api/
|   `-- application/
`-- shared/
    |-- api/
    |-- config/
    |-- domain/
    `-- observability/
```

Controllers delegate to application services. Domain packages must not depend on API or infrastructure packages. Business modules will be introduced incrementally with ArchUnit enforcement.

The bounded contexts are Identity, Wallet, Ledger, Payment, Merchant, Settlement, Reconciliation, Risk, Webhook and Audit. Their responsibilities and dependency rules are documented in [architecture overview](docs/architecture/overview.md) and [module boundaries](docs/architecture/module-boundaries.md).

Architectural decisions are recorded in the [ADR index](docs/adr/README.md).

## Development conventions

- Store configuration in environment variables; never commit secrets.
- Use immutable API response records.
- Keep business logic out of controllers.
- Run `spotlessApply` before committing when formatting changes are needed.
- Prefer small, behavior-focused tests.

## Roadmap

1. Foundation and project bootstrap
2. Identity, OAuth2/JWT and RBAC
3. Wallet and double-entry ledger
4. P2P transfers and payment lifecycle
5. Kafka outbox, settlement and reconciliation
6. Reliability, performance and AWS deployment

