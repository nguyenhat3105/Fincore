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

output "database_secret_arn" {
  value     = module.data.database_secret_arn
  sensitive = true
}

output "estimated_cost_warning" {
  value = "This stack creates NAT Gateway, RDS, ElastiCache, MSK Serverless, ALB and Fargate resources that incur charges until destroyed."
}
