# Settlement foundation

FINCORE turns every `TransferCompleted` integration event into one settlement item. The settlement consumer uses its own inbox identity (`fincore-settlement-v1`) and the database also enforces a unique `transfer_id`, so both event redelivery and semantically duplicated transfer events are safe.

## Guarantees

- Settlement ingestion is at-least-once and idempotent.
- A transfer can create at most one settlement item.
- A settlement item can belong to at most one batch.
- A batch contains one ISO 4217 currency.
- Batch item count and amount are derived from claimed rows in the same transaction.
- Closing a batch verifies its persisted totals and records `SettlementBatchReady` in the transactional outbox.

Pending items are selected through a partial index and claimed with `FOR UPDATE SKIP LOCKED`. This lets multiple batch workers make progress without waiting for, or selecting, the same rows. Claims and state changes remain inside short database transactions; Kafka publication happens later through the outbox publisher.

## State model

Items move from `PENDING` to `BATCHED`. Batches move from `OPEN` to `READY_FOR_PAYOUT`. Payout processing and terminal settlement states are intentionally deferred to the next delivery milestone.

## Admin API

All endpoints require a JWT containing the `ADMIN` role.

Create a batch:

```http
POST /api/v1/admin/settlement-batches
Content-Type: application/json

{"currency":"VND","maxItems":100}
```

Close a batch:

```http
POST /api/v1/admin/settlement-batches/{batchId}/close
```

Read models are exposed through `GET /api/v1/admin/settlement-batches`, `GET /api/v1/admin/settlement-batches/{batchId}` and `GET /api/v1/admin/settlement-batches/{batchId}/items`.

## Published event

Closing a batch writes a version 1 `SettlementBatchReady` envelope to `fincore.settlement-events.v1`. Its payload includes the batch ID, reference, currency, item count, total minor-unit amount and close time.

## Metrics

- `fincore.settlement.items.pending`
- `fincore.settlement.batches.created`
- `fincore.settlement.batches.ready`
- `fincore.settlement.consumer.processed`
- `fincore.settlement.consumer.duplicates`
