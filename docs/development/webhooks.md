# Reliable webhook delivery

FINCORE routes supported integration events to active subscriptions using a durable PostgreSQL delivery queue. The unique `(subscription_id, event_id)` constraint makes Kafka redelivery safe. Workers claim due rows with `FOR UPDATE SKIP LOCKED`, commit the claim, and only then perform the HTTP request.

## Signature

Every request includes `X-Fincore-Event-Id`, `X-Fincore-Event-Type`, `X-Fincore-Delivery-Id`, `X-Fincore-Timestamp` and `X-Fincore-Signature`. The signature is `v1=` followed by the hexadecimal HMAC-SHA256 of:

```text
timestamp + "." + rawRequestBody
```

Consumers must verify the raw bytes, compare signatures in constant time, reject stale timestamps and deduplicate event IDs.

## Secrets and endpoint safety

Subscription secrets are generated from 32 random bytes, returned once, hashed for identification and encrypted with AES-GCM for delivery. Production endpoint validation requires HTTPS and rejects credentials, fragments, loopback, private, link-local and multicast addresses. DNS is checked again immediately before every delivery, redirects are disabled and local HTTP endpoints are enabled only by explicit local/test configuration.

## Retry behavior

HTTP `2xx` is delivered. Network failures, timeouts, `408`, `425`, `429` and `5xx` responses are retried with capped exponential backoff. Other `4xx` responses fail permanently. Stale worker claims return to `RETRY_SCHEDULED` without changing the event or delivery identity.

## Supported events

- `TransferCompleted`
- `SettlementBatchReady`
- `PayoutSucceeded`
- `PayoutFailed`
- `ReconciliationCompleted`
- `ReconciliationDiscrepancyResolved`

Delivery metrics expose pending, delivered, failed and retried counts. The webhook health component reports queue backlog without marking the whole platform down when a merchant endpoint is unavailable.
