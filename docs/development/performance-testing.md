# Performance testing

The repeatable k6 smoke scenario is documented in [`performance/README.md`](../../performance/README.md). It covers authentication, wallet provisioning, balance reads and transfer creation with unique idempotency keys.

Run the scenario manually before a release or after a persistence, concurrency or infrastructure change. Keep full load testing outside the normal CI path: shared GitHub runners are not stable capacity-test environments. CI performs JavaScript syntax validation so the scenario cannot silently rot.

Capture throughput, p50/p95/p99, unexpected error rate, commit SHA, Docker image digest and host resources with every baseline. Compare like-for-like runs and investigate changes rather than treating one result as a production capacity guarantee.
