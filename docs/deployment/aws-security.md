# AWS staging security model

- GitHub authenticates with short-lived OIDC credentials; no AWS access key is stored in GitHub.
- The plan role is read-only apart from its scoped state access. The deploy role is limited to the staging ECR/ECS release path and may pass only application roles.
- ECS tasks have no public IP and accept port 8080 only from the ALB. PostgreSQL, Redis and MSK accept traffic only from the ECS security group.
- RDS and Redis are encrypted at rest and in transit. MSK uses IAM authentication with SASL/TLS.
- Generated application credentials live in Secrets Manager and are injected by ECS. They are never committed or printed by the workflow.
- Containers run as a non-root user with a read-only root filesystem. Logs go to CloudWatch and ALB health/5xx alarms can publish to an SNS topic.

Terraform state is sensitive because generated secret material is recorded in it. Limit bucket and KMS access, enable CloudTrail, retain versioning and never upload plan/state files as public artifacts. Rotate database, Redis, JWT and webhook credentials after suspected exposure.

For production, use separate accounts, one NAT gateway per AZ, WAF, customer-managed KMS keys, GuardDuty/Security Hub, longer retention, multi-node Redis, RDS Multi-AZ, stricter IAM resource scopes and tested backup restoration.
