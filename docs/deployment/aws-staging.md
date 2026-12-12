# AWS staging runbook

## Release flow

1. Merge a green commit to `main`.
2. Run `Terraform plan` and inspect the saved plan; infrastructure changes require a separate, approved local apply.
3. Run `Deploy staging`, enter `deploy-staging`, and approve the protected `staging` environment.
4. The workflow verifies that CI passed for the selected `main` commit, builds `sha-<commit>` when absent, runs a one-shot migration task and deploys only if migration succeeds.
5. It waits for service stability, then runs health and authenticated wallet smoke tests.
6. ECS deployment circuit breaker automatically rolls back a failed rollout.

The application runs with `SPRING_PROFILES_ACTIVE=prod`. Database traffic requires TLS, Redis uses TLS and an auth token, and Kafka uses MSK IAM over SASL/TLS. Flyway is disabled in the long-running service and runs only through the one-shot ECS migration task before rollout.

## HTTPS and DNS

The staging template requires an ACM certificate. Route DNS to the ALB and confirm HTTPS health before deployment; port 80 only redirects to HTTPS.

## Rollback

- Application: select the previous ECS task definition revision and force a new deployment.
- Infrastructure: revert the Terraform commit, review a new plan, then apply with approval.
- Database: schema changes must remain backward compatible; restore from RDS backup only as an incident operation.

See [smoke testing](smoke-testing.md) and [incident response](incident-response.md) for executable verification and rollback procedures.

## Destruction

Normal staging uses RDS deletion protection. To retire it, first create and verify a final snapshot, explicitly disable deletion protection, review the destroy plan, then destroy only the staging workspace. The remote state bucket is managed separately and is protected from Terraform destruction.
