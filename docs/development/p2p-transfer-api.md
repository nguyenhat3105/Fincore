# P2P transfer API

FINCORE transfers funds between two active wallets of the same currency. The authenticated user must own the source wallet. The ledger locks both wallet accounts in UUID order, rechecks the source balance, then records one balanced journal containing a debit to the sender liability and a credit to the receiver liability.

## Create a transfer

```http
POST /api/v1/transfers
Authorization: Bearer <access-token>
Idempotency-Key: transfer-001
Content-Type: application/json

{
  "sourceWalletId":"uuid",
  "destinationWalletId":"uuid",
  "amount":40000,
  "currency":"VND"
}
```

A successful request returns `201 Created` and a `COMPLETED` transfer with its journal entry ID. The transfer, journal, two postings, `TransferCompleted` outbox record and audit record commit in one PostgreSQL transaction.

Repeating the same key and request returns the original transfer without posting again. Reusing a key with a different wallet, amount or currency returns `409 IDEMPOTENCY_CONFLICT`.

Insufficient funds and currency mismatch return `422`. Self-transfers and invalid amounts return `400`. Wallet and transfer ownership failures return a non-disclosing `404`.

## Query transfers

```http
GET /api/v1/transfers/{transferId}
GET /api/v1/transfers?limit=20
Authorization: Bearer <access-token>
```

Only the requester can read a transfer. `limit` must be from 1 through 100. Results are ordered by creation time and ID descending.

## Concurrency guarantee

Source and destination ledger accounts are selected with `FOR UPDATE` in account-ID order. This consistent lock order prevents opposite-direction deadlocks and serializes competing debits. Balance is recalculated after locks are acquired, preventing concurrent requests from overspending a wallet.

Kafka is not called inside the financial transaction. The outbox publisher will deliver pending events in a later implementation stage.
