# FINCORE AWS staging

Terraform provisions a two-AZ staging environment with a public ALB, private ECS Fargate tasks, RDS PostgreSQL, encrypted Redis, MSK Serverless with IAM authentication, ECR, Secrets Manager, logs and alarms.

## Safety first

`terraform plan` is safe to review. Do not run `terraform apply` until the AWS account, region, cost and deletion settings have been approved. NAT Gateway, ALB, Fargate, RDS, ElastiCache and MSK Serverless create ongoing charges. Terraform state contains sensitive generated values and must stay in the encrypted, access-controlled S3 backend.

## Bootstrap once

```powershell
cd deploy/aws/bootstrap
terraform init
terraform apply -var="github_repository=nguyenhat3105/Fincore"
```

Record the state bucket and the two GitHub role ARNs from the outputs. Bootstrap has `prevent_destroy` on the state bucket.

## Configure GitHub

Create a protected GitHub Environment named `staging`, then set:

- Variables: `AWS_REGION`, `TF_STATE_BUCKET`, `AWS_TERRAFORM_ROLE_ARN`, `AWS_DEPLOY_ROLE_ARN`, `AWS_ECR_REPOSITORY`, `AWS_ECS_CLUSTER`, `AWS_ECS_SERVICE`, `AWS_ECS_TASK_FAMILY`, `AWS_ECS_MIGRATION_TASK_FAMILY`, `AWS_APPLICATION_SUBNET_IDS`, `AWS_ECS_SECURITY_GROUP_ID`, `FINCORE_STAGING_URL`.
- Environment protection: required reviewer for deployment.

Copy `backend.hcl.example` and `environments/staging.tfvars.example` outside version control, fill them in, then review locally:

```powershell
terraform init -backend-config=backend.hcl
terraform plan -var-file=environments/staging.tfvars
```

The `Terraform plan` workflow performs the same review through GitHub OIDC. It never applies changes. `Deploy staging` requires the exact confirmation `deploy-staging`, runs the one-shot migration task, updates an already-provisioned ECS service and performs authenticated smoke tests.

See the [staging runbook](../../docs/deployment/aws-staging.md) and [security model](../../docs/deployment/aws-security.md).
