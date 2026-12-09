variable "name" { type = string }
variable "aws_region" { type = string }
variable "aws_account_id" { type = string }
variable "vpc_id" { type = string }
variable "public_subnet_ids" { type = list(string) }
variable "application_subnet_ids" { type = list(string) }
variable "alb_security_group_id" { type = string }
variable "ecs_security_group_id" { type = string }
variable "image_uri" { type = string }
variable "desired_count" { type = number }
variable "certificate_arn" { type = string }
variable "database_host" { type = string }
variable "database_port" { type = number }
variable "database_secret_arn" { type = string }
variable "redis_host" { type = string }
variable "redis_port" { type = number }
variable "application_secret_arn" { type = string }
variable "kafka_bootstrap_brokers" { type = string }
variable "kafka_cluster_name" { type = string }
variable "alert_topic_arn" {
  type     = string
  default  = null
  nullable = true
}
