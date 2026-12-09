output "database_host" { value = aws_db_instance.this.address }
output "database_port" { value = aws_db_instance.this.port }
output "database_secret_arn" { value = aws_db_instance.this.master_user_secret[0].secret_arn }
output "redis_host" { value = aws_elasticache_replication_group.this.primary_endpoint_address }
output "redis_port" { value = aws_elasticache_replication_group.this.port }
output "application_secret_arn" { value = aws_secretsmanager_secret.application.arn }
output "kafka_bootstrap_brokers" { value = aws_msk_serverless_cluster.this.bootstrap_brokers_sasl_iam }
output "kafka_cluster_name" { value = aws_msk_serverless_cluster.this.cluster_name }
