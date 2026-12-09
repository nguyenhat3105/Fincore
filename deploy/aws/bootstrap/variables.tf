variable "aws_region" {
  type    = string
  default = "ap-southeast-1"
}
variable "state_bucket_name" {
  type        = string
  description = "Globally unique S3 bucket name for encrypted Terraform state."
}

variable "github_repository" {
  type    = string
  default = "nguyenhat3105/Fincore"
}
