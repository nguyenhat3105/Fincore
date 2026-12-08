# Performance smoke test

The k6 scenario provisions two isolated customers and wallets, funds the source wallet through the local-only test deposit API, then measures balance reads and idempotent transfer creation.

Start FINCORE with the `local` profile and raise the authenticated/transfer rate-limit quotas for the intended load. Redis rate limiting should remain enabled so the test still exercises the real request path.

```powershell
$env:FINCORE_RATE_LIMIT_TRANSFER_REQUESTS = "10000"
$env:FINCORE_RATE_LIMIT_AUTHENTICATED_READ_REQUESTS = "10000"
k6 run .\performance\smoke-test.js
```

Optional variables are `FINCORE_BASE_URL`, `FINCORE_CURRENCY`, `FINCORE_PERF_VUS` and `FINCORE_PERF_DURATION`. Defaults are 20 virtual users for two minutes against `http://localhost:8080`.

This is a repeatable engineering baseline, not a production capacity claim. Record the application version, machine resources, database state and k6 summary when comparing results.
