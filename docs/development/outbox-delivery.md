# Transactional outbox delivery

FINCORE commits financial state and its outbox record in one PostgreSQL transaction. A scheduled worker claims eligible rows atomically with `FOR UPDATE SKIP LOCKED`, commits the claim, publishes to Kafka, and only marks the row `PUBLISHED` after broker acknowledgement. Kafka is never called while the claim transaction holds row locks.

## Delivery guarantee

Delivery is at least once. A process can crash after Kafka accepts a record but before PostgreSQL records `PUBLISHED`, so the same event may be sent again. Consumers use `(consumer_name, event_id)` in `event_inbox` to deduplicate side effects.

The transfer topic is `fincore.transfer-events.v1`; the Kafka key is the transfer aggregate ID. Messages use envelope version 1 with event, aggregate, correlation and payload fields. No credential, token or customer email is included.

## State transitions

```text
PENDING -> PROCESSING -> PUBLISHED
                  `----> FAILED -> PROCESSING
```

Failed delivery increments `retry_count` and schedules exponential backoff capped by `FINCORE_OUTBOX_MAX_BACKOFF`. Rows at `max-attempts` remain available for investigation but are no longer claimed automatically. A `PROCESSING` row older than the configured timeout is recovered to `FAILED` so a dead worker cannot strand it indefinitely.

## Configuration

| Variable | Default |
|---|---:|
| `FINCORE_OUTBOX_ENABLED` | `true` |
| `FINCORE_OUTBOX_BATCH_SIZE` | `50` |
| `FINCORE_OUTBOX_POLL_INTERVAL` | `PT1S` |
| `FINCORE_OUTBOX_MAX_ATTEMPTS` | `8` |
| `FINCORE_OUTBOX_PROCESSING_TIMEOUT` | `PT2M` |
| `FINCORE_OUTBOX_INITIAL_BACKOFF` | `PT2S` |
| `FINCORE_OUTBOX_MAX_BACKOFF` | `PT5M` |

Integration tests disable the scheduler and invoke the publisher explicitly for deterministic assertions.

## Observability

Micrometer exposes counters for published, failed and recovered events, processed inbox messages and duplicates. The backlog gauge is `fincore.outbox.backlog`. Metric tags never contain event, transfer or wallet IDs. The outbox health component reports backlog without exposing payloads.

When investigating delivery problems, inspect status, retry count, next attempt, last error and processing timestamps. Do not manually set an event to `PUBLISHED` unless Kafka delivery is independently confirmed. Manual replay APIs are intentionally not exposed yet.
