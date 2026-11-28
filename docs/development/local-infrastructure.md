# Local infrastructure

FINCORE uses Docker Compose for local runtime dependencies and Testcontainers for automated integration tests. Docker Desktop must be running for either workflow.

## Services

| Service | Host port | Compose-network address |
|---|---:|---|
| PostgreSQL | 5432 | `postgres:5432` |
| Redis | 6380 | `redis:6379` |
| Kafka | 9092 | `kafka:29092` |
| Kafka UI | 8081 | N/A |
| FINCORE API | 8080 | `fincore:8080` when containerized |

Copy `.env.example` to `.env` only when the defaults need to be overridden. `.env` is ignored by Git and must never contain production credentials.

## Start and inspect

```powershell
.\scripts\start-infrastructure.ps1
.\scripts\show-infrastructure.ps1
```

Run the application after PostgreSQL, Redis and Kafka are healthy:

```powershell
.\gradlew.bat bootRun
```

Kafka UI is available at `http://localhost:8081`. The public health endpoint is available at `http://localhost:8080/actuator/health` and intentionally hides connection details.

## Stop and reset

Stop containers without deleting data:

```powershell
.\scripts\stop-infrastructure.ps1
```

Reset all local PostgreSQL and Redis data only when deletion is intended:

```powershell
.\scripts\reset-local-infrastructure.ps1 -ConfirmReset
```

The reset command runs `docker compose down --volumes`; deleted local data cannot be recovered from these Docker volumes.

## Integration tests

```powershell
.\gradlew.bat test --tests "*InfrastructureIntegrationTest"
```

Tests start isolated PostgreSQL, Redis and Kafka containers. They do not use the Compose services or their persisted data. When Docker is unavailable, infrastructure tests are reported as skipped while unit and architecture tests continue to run.

## Troubleshooting

- If Docker reports a missing named pipe, start Docker Desktop and wait for the Linux engine to become ready.
- If a host port is occupied, override it in `.env`.
- If the application cannot connect from the host, use `localhost`; service names such as `postgres` resolve only inside the Compose network.
- Use `docker compose config` to inspect the fully resolved configuration before starting services.

