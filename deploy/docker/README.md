# Docker development notes

The root `compose.yaml` owns the local PostgreSQL, Redis, Kafka and Kafka UI services. The FINCORE application normally runs from the host during development.

Inside the Compose network, use `postgres:5432`, `redis:6379` and `kafka:29092`. From the host, use `localhost` with the ports defined in `.env` or their documented defaults.

Do not run `docker compose down --volumes` unless local financial test data may be deleted. The reset script requires the explicit `-ConfirmReset` switch.

