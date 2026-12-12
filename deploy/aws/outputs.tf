output "load_balancer_url" {
  value = "https://${module.service.load_balancer_dns_name}"
}

output "ecr_repository_url" {
  value = module.service.ecr_repository_url
}

output "ecs_cluster_name" {
  value = module.service.ecs_cluster_name
}

output "ecs_service_name" {
  value = module.service.ecs_service_name
}

output "migration_task_family" {
  value = module.service.migration_task_family
}

output "application_subnet_ids" {
  value = module.network.application_subnet_ids
}

output "ecs_security_group_id" {
  value = module.security.ecs_security_group_id
}

output "database_secret_arn" {
  value     = module.data.database_secret_arn
  sensitive = true
}

output "estimated_cost_warning" {
  value = "This stack creates NAT Gateway, RDS, ElastiCache, MSK Serverless, ALB and Fargate resources that incur charges until destroyed."
}
