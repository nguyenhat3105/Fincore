output "alb_security_group_id" { value = aws_security_group.alb.id }
output "ecs_security_group_id" { value = aws_security_group.ecs.id }
output "database_security_group_id" { value = aws_security_group.database.id }
output "redis_security_group_id" { value = aws_security_group.redis.id }
output "kafka_security_group_id" { value = aws_security_group.kafka.id }
