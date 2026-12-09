variable "name" { type = string }
variable "data_subnet_ids" { type = list(string) }
variable "database_security_group" { type = string }
variable "redis_security_group" { type = string }
variable "kafka_security_group" { type = string }
variable "deletion_protection" { type = bool }
