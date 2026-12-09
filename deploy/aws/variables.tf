variable "aws_region" {
  type        = string
  description = "AWS region for the staging environment."
  default     = "ap-southeast-1"
}

variable "project" {
  type    = string
  default = "fincore"
  validation {
    condition     = can(regex("^[a-z][a-z0-9-]{2,20}$", var.project))
    error_message = "project must be a short lowercase resource prefix."
  }
}

variable "environment" {
  type    = string
  default = "staging"
  validation {
    condition     = contains(["staging", "production"], var.environment)
    error_message = "environment must be staging or production."
  }
}

variable "vpc_cidr" {
  type    = string
  default = "10.40.0.0/16"
}

variable "image_uri" {
  type        = string
  description = "Immutable ECR image URI including a sha-* tag or digest."
  default     = "public.ecr.aws/docker/library/eclipse-temurin:21-jre-alpine"
}

variable "certificate_arn" {
  type        = string
  description = "ACM certificate ARN used by the mandatory HTTPS listener."
}

variable "desired_count" {
  type    = number
  default = 1
}

variable "deletion_protection" {
  type    = bool
  default = true
}

variable "alert_topic_arn" {
  type        = string
  description = "Optional existing SNS topic for alarms. No notification target is created by this stack."
  default     = null
  nullable    = true
}
