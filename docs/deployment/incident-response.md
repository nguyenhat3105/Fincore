# Staging deployment incidents

## Severity and first response

| Severity | Example | Initial action |
| --- | --- | --- |
| SEV-1 | Incorrect balances, data loss, unauthorized money movement | Stop affected write paths, preserve evidence and page the incident lead immediately. |
| SEV-2 | Transfers unavailable, database outage, growing outbox with user impact | Remove unhealthy instances from service and begin dependency recovery. |
| SEV-3 | Delayed events or webhooks without financial inconsistency | Investigate backlog, retry state and provider health during working hours. |
| SEV-4 | Non-user-facing degradation or noisy alert | Record and schedule corrective work. |

For every incident, record the start time, commit SHA, image digest, migration version, probe transitions and actions taken. Do not run destructive cleanup while diagnosing. Application rollback and database restoration are separate decisions.

## Migration task fails

The workflow stops before updating the ECS service. Inspect the stopped migration task and its `migration` CloudWatch log stream. Correct the forward migration and deploy a new immutable image. Do not automatically reverse an applied database migration.

## Service does not stabilize

ECS deployment circuit breaker rolls back to the last healthy task revision. Inspect task stop reasons, application logs, target health and Secrets Manager permissions before retrying.

## Smoke test fails after a stable rollout

Treat this as a failed release. Find the previous task definition ARN and run:

```bash
export AWS_ECS_CLUSTER=fincore-staging
export AWS_ECS_SERVICE=fincore-staging
export CONFIRM_ROLLBACK=rollback-staging
bash scripts/rollback-staging.sh <previous-task-definition-arn>
```

Run the smoke test again after rollback. Application rollback does not roll back the database, so every migration must remain compatible with the previous application revision.

## Data recovery

Database restoration is an incident operation, not an application rollback. Preserve evidence, identify an RDS recovery point, restore to a new instance, validate it, and switch traffic only after explicit approval. Never destroy the original database during diagnosis.

Use the [backup and restore runbook](backup-restore.md) for the local recovery drill, integrity contract and production recovery checklist.

## Dependency outage triage

Check liveness before readiness. If liveness is `UP` and readiness is `DOWN`, repair the reported dependency instead of restarting the application repeatedly. PostgreSQL, Redis and Kafka recovery expectations are exercised by the [resilience drill](resilience-drill.md).

After recovery, run the integrity contract, authenticated smoke test and verify that outbox backlog returns to its normal threshold. A recovered probe alone is not sufficient evidence that financial state is correct.

## Post-incident review

Within two working days, document impact, detection, timeline, root cause, contributing factors, recovery evidence and preventive actions. Assign an owner and deadline to each action; avoid attributing the cause to an individual.
