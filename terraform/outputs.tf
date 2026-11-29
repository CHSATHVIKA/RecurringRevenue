output "public_ip" {
  description = "Public IP of the server"
  value       = aws_eip.sdp.public_ip
}

output "gateway_url" {
  description = "Deployment URL (API Gateway) - use this in Postman instead of http://localhost:8000"
  value       = "http://${aws_eip.sdp.public_ip}:8000"
}

output "eureka_url" {
  description = "Eureka dashboard"
  value       = "http://${aws_eip.sdp.public_ip}:8761"
}

output "health_check" {
  description = "Quick check that the stack is up (public endpoint)"
  value       = "http://${aws_eip.sdp.public_ip}:8000/user/port"
}

output "ssh_command" {
  description = "SSH into the server (needs key_name)"
  value       = "ssh -i <your-key>.pem ubuntu@${aws_eip.sdp.public_ip}"
}
