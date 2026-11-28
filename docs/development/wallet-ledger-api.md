# Wallet and ledger API

Wallets model ownership and lifecycle only. FINCORE does not mutate a balance column; PostgreSQL journal entries and double-entry postings are the source of truth for balances. Monetary amounts use signed 64-bit minor units with an ISO 4217 currency.

## Create a wallet

```http
POST /api/v1/wallets
Authorization: Bearer <access-token>
Content-Type: application/json

{"currency":"VND"}
```

The owner is always taken from the JWT subject. A user can own at most one wallet per currency. Wallet creation and provisioning its credit-normal liability account happen in one transaction.

## List and inspect wallets

```http
GET /api/v1/wallets
GET /api/v1/wallets/{walletId}
GET /api/v1/wallets/{walletId}/balance
Authorization: Bearer <access-token>
```

Ownership failures return `404` so the API does not disclose another user's wallet. Balance is calculated from immutable postings using the ledger account's normal balance.

## Local test deposit

The test deposit endpoint exists only under the `local` and `test` profiles and is absent from production.

```http
POST /api/v1/wallets/{walletId}/test-deposits
Authorization: Bearer <access-token>
Idempotency-Key: deposit-001
Content-Type: application/json

{"amount":100000,"currency":"VND"}
```

The journal debits the platform cash-clearing asset account and credits the customer wallet liability account. Debit and credit totals must match. Repeating an idempotency key returns the existing journal without creating new postings.

The local seed contains clearing accounts for VND, USD and EUR. Adding another deposit currency requires provisioning its platform clearing account first.
