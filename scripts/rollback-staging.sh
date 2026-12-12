#!/usr/bin/env bash
set -euo pipefail

cluster="${AWS_ECS_CLUSTER:-}"
service="${AWS_ECS_SERVICE:-}"
task_definition="${1:-}"

if [[ "${CONFIRM_ROLLBACK:-}" != "rollback-staging" ]]; then
  echo "Set CONFIRM_ROLLBACK=rollback-staging to confirm." >&2
  exit 2
fi
if [[ -z "$cluster" || -z "$service" || -z "$task_definition" ]]; then
  echo "Usage: AWS_ECS_CLUSTER=... AWS_ECS_SERVICE=... CONFIRM_ROLLBACK=rollback-staging $0 <previous-task-definition-arn>" >&2
  exit 2
fi

aws ecs describe-task-definition --task-definition "$task_definition" >/dev/null
aws ecs update-service \
  --cluster "$cluster" \
  --service "$service" \
  --task-definition "$task_definition" \
  --force-new-deployment >/dev/null
aws ecs wait services-stable --cluster "$cluster" --services "$service"

echo "Staging rollback completed: $task_definition"
