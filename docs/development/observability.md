# Observability

FINCORE exports Micrometer metrics in Prometheus format at `/actuator/prometheus`. The endpoint requires a valid JWT; health and info remain public. Production deployments should additionally restrict the management route at the load balancer or private network boundary.

Every HTTP response includes `X-Correlation-ID`. A caller-supplied value is accepted only when it contains 1–64 letters, digits, dots, underscores or hyphens. Invalid values are replaced with a generated UUID. The value is placed in MDC for the request and always removed in `finally`; it is never used as a metric tag.

The production profile emits Spring Boot structured Logstash JSON. Logs must never include passwords, access tokens, webhook secrets, provider report contents or financial request bodies.

## Metrics

HTTP request histograms publish p50, p95 and p99. Transfer completion, failure and duration metrics describe the synchronous payment path. Existing outbox, settlement, payout, webhook, reconciliation and rate-limit counters remain available.

Backlog gauges are cached snapshots refreshed every ten seconds, rather than database queries performed by each Prometheus scrape:

- `fincore.outbox.backlog`
- `fincore.payout.backlog`
- `fincore.webhook.backlog`

Refresh failures retain the previous snapshot and emit a warning containing only the bounded component name.

Metric tags must remain bounded. User IDs, wallet IDs, transfer IDs, event IDs, IP addresses, emails, correlation IDs and raw URLs are prohibited as tags.

## Initial engineering objectives

| Flow | Objective |
|---|---:|
| Login p95 | below 400 ms |
| Wallet read p95 | below 200 ms |
| Transfer creation p95 | below 500 ms |
| Unexpected server error rate | below 1% |
| Outbox oldest pending age | below 30 seconds |

These values are local/release-test objectives and are not external service-level commitments.
