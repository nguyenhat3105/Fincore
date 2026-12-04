# Distributed API rate limiting

FINCORE protects public authentication and authenticated business APIs with Redis-backed quotas. Redis contains only disposable counters; PostgreSQL remains the source of truth for every financial record.

## Policies

| Policy | Default quota | Subject | Failure mode |
|---|---:|---|---|
| Login | 5/minute | SHA-256 of client IP | Fail closed |
| Registration | 5/10 minutes | SHA-256 of client IP | Fail closed |
| Transfer creation | 20/minute | SHA-256 of JWT subject | Fail open |
| Local test deposit | 10/minute | SHA-256 of JWT subject | Fail open |
| Admin APIs | 30/minute | SHA-256 of JWT subject | Fail open |
| Other authenticated APIs | 120/minute | SHA-256 of JWT subject | Fail open |

Health and info endpoints are not rate limited. Kafka listeners, schedulers and workers do not pass through the HTTP filter.

## Atomic quota enforcement

One Lua script increments the counter, assigns its expiry and reads its remaining TTL atomically. All FINCORE instances therefore share the same quota. Keys use the configured prefix, a bounded policy name and a hashed subject; raw IP addresses, emails, tokens and user IDs are never stored.

Rejected requests return `429 Too Many Requests` with `Retry-After`, `X-RateLimit-Limit`, `X-RateLimit-Remaining` and `X-RateLimit-Reset`. The response body uses the common `ApiErrorResponse` with code `RATE_LIMIT_EXCEEDED`.

Authentication endpoints fail closed with `503 RATE_LIMIT_UNAVAILABLE` when Redis cannot enforce brute-force protection. Authenticated business endpoints fail open so a temporary cache outage cannot block financial processing. Both outcomes are exposed through `fincore.ratelimit.requests` with bounded `policy` and `outcome` tags.

## Proxy safety

`X-Forwarded-For` is ignored by default because an internet client can forge it. Set `FINCORE_RATE_LIMIT_TRUST_FORWARDED_FOR=true` only when FINCORE is reachable exclusively through a trusted reverse proxy that removes incoming forwarding headers and writes its own.

## Configuration

Set `FINCORE_RATE_LIMIT_ENABLED=false` only for isolated troubleshooting. Limits and ISO-8601 windows can be overridden independently through the variables documented in `.env.example`. Changing the key prefix starts fresh buckets; old keys expire automatically.

Operational investigation should use the rate-limit metric and Redis health indicator. Logs contain policy names only and intentionally omit client identities and Redis keys.
