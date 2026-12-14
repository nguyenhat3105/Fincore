# Staging deployment incidents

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
