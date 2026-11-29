# Payout orchestration

FINCORE consumes `SettlementBatchReady` events into one payout instruction per settlement batch. The stable provider idempotency key is `settlement-payout:{batchId}`. Both the event inbox and the unique settlement-batch constraint protect against duplicate delivery.

## Execution model

Workers atomically claim `CREATED` or due `RETRY_SCHEDULED` instructions with `FOR UPDATE SKIP LOCKED`. The claim transaction records an attempt and commits before the sandbox provider is called. A separate result transaction updates the payout, settlement batch, attempt history and transactional outbox.

The state model is `CREATED → PROCESSING → SUCCEEDED`, with `PROCESSING → RETRY_SCHEDULED` for transient failures and `PROCESSING → FAILED` for permanent failures or exhausted attempts. Settlement batches advance from `READY_FOR_PAYOUT` to `PROCESSING`, then `SETTLED` or `FAILED`.

## Retry and recovery

Transient failures use capped exponential backoff. A stale `PROCESSING` claim is converted to `RETRY_SCHEDULED` using the same provider idempotency key. Manual retry is permitted only for a failed payout and is audit logged.

The local sandbox provider stores confirmations by idempotency key, so repeated execution returns the same provider reference. A production adapter must provide the equivalent guarantee and query provider status before replaying an uncertain request.

## Admin API

All routes under `/api/v1/admin/payouts` require the `ADMIN` role. Operators can list payouts, inspect attempt history and retry a terminal failure with a non-empty reason.

## Events and metrics

`PayoutSucceeded` and `PayoutFailed` are published to `fincore.payout-events.v1` through the transactional outbox. Metrics include payout backlog, provider duration, successes, failures, retries and duplicate settlement events.
