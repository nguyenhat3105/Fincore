output "vpc_id" { value = aws_vpc.this.id }
output "public_subnet_ids" { value = aws_subnet.public[*].id }
output "application_subnet_ids" { value = aws_subnet.application[*].id }
output "data_subnet_ids" { value = aws_subnet.data[*].id }
