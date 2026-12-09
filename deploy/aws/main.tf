module "network" {
  source = "./modules/network"

  name     = local.name
  vpc_cidr = var.vpc_cidr
  azs      = local.azs
}

module "security" {
  source = "./modules/security"

  name   = local.name
  vpc_id = module.network.vpc_id
}

module "data" {
  source = "./modules/data"

  name                    = local.name
  data_subnet_ids         = module.network.data_subnet_ids
  database_security_group = module.security.database_security_group_id
  redis_security_group    = module.security.redis_security_group_id
  kafka_security_group    = module.security.kafka_security_group_id
  deletion_protection     = var.deletion_protection
}

module "service" {
  source = "./modules/service"

  name                    = local.name
  aws_region              = var.aws_region
  aws_account_id          = data.aws_caller_identity.current.account_id
  vpc_id                  = module.network.vpc_id
  public_subnet_ids       = module.network.public_subnet_ids
  application_subnet_ids  = module.network.application_subnet_ids
  alb_security_group_id   = module.security.alb_security_group_id
  ecs_security_group_id   = module.security.ecs_security_group_id
  image_uri               = var.image_uri
  desired_count           = var.desired_count
  certificate_arn         = var.certificate_arn
  database_host           = module.data.database_host
  database_port           = module.data.database_port
  database_secret_arn     = module.data.database_secret_arn
  redis_host              = module.data.redis_host
  redis_port              = module.data.redis_port
  application_secret_arn  = module.data.application_secret_arn
  kafka_bootstrap_brokers = module.data.kafka_bootstrap_brokers
  kafka_cluster_name      = module.data.kafka_cluster_name
  alert_topic_arn         = var.alert_topic_arn
}
