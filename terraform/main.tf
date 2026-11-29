# Infrastructure as Code: one EC2 host on AWS that runs the whole stack with Docker Compose.
#   terraform init
#   terraform apply -var="key_name=<your-keypair>" -var="ssh_cidr=<your-ip>/32"
#   terraform output gateway_url

terraform {
  required_version = ">= 1.5.0"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.6"
    }
  }
}

provider "aws" {
  region = var.aws_region
}

# Latest Ubuntu 24.04 LTS image published by Canonical
data "aws_ami" "ubuntu" {
  most_recent = true
  owners      = ["099720109477"]

  filter {
    name   = "name"
    values = ["ubuntu/images/hvm-ssd-gp3/ubuntu-noble-24.04-amd64-server-*"]
  }

  filter {
    name   = "virtualization-type"
    values = ["hvm"]
  }
}

data "aws_vpc" "default" {
  default = true
}

# Firewall: public API Gateway + Eureka dashboard, SSH only from your IP.
# The services (8001-8003) and PostgreSQL stay private inside Docker.
resource "aws_security_group" "sdp" {
  name        = "${var.project_name}-sg"
  description = "Recurring Revenue Engine"
  vpc_id      = data.aws_vpc.default.id

  ingress {
    description = "API Gateway"
    from_port   = 8000
    to_port     = 8000
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  ingress {
    description = "Eureka dashboard"
    from_port   = 8761
    to_port     = 8761
    protocol    = "tcp"
    cidr_blocks = ["0.0.0.0/0"]
  }

  ingress {
    description = "SSH"
    from_port   = 22
    to_port     = 22
    protocol    = "tcp"
    cidr_blocks = [var.ssh_cidr]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }

  tags = {
    Project = var.project_name
  }
}

resource "random_password" "jwt" {
  length  = 48
  special = false
}

resource "random_password" "db" {
  length  = 24
  special = false
}

resource "aws_instance" "sdp" {
  ami                    = data.aws_ami.ubuntu.id
  instance_type          = var.instance_type
  key_name               = var.key_name
  vpc_security_group_ids = [aws_security_group.sdp.id]

  root_block_device {
    volume_size = 30
    volume_type = "gp3"
  }

  # First boot: install Docker, clone the repo, start all containers
  user_data = templatefile("${path.module}/user_data.sh.tpl", {
    repo_url    = var.repo_url
    repo_branch = var.repo_branch
    db_password = random_password.db.result
    jwt_secret  = random_password.jwt.result
  })

  user_data_replace_on_change = true

  tags = {
    Name    = "${var.project_name}-server"
    Project = var.project_name
  }
}

# Fixed public IP so the deployment URL does not change after a reboot
resource "aws_eip" "sdp" {
  instance = aws_instance.sdp.id
  domain   = "vpc"

  tags = {
    Project = var.project_name
  }
}
