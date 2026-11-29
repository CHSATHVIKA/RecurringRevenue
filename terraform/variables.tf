variable "project_name" {
  description = "Prefix for all AWS resource names"
  type        = string
  default     = "sdp-recurring-revenue"
}

variable "aws_region" {
  description = "AWS region"
  type        = string
  default     = "ap-south-1"
}

variable "instance_type" {
  description = "EC2 size. 5 JVMs + PostgreSQL need about 3 GB RAM -> t3.medium (4 GB)"
  type        = string
  default     = "t3.medium"
}

variable "key_name" {
  description = "Name of an existing EC2 key pair for SSH (null = no SSH key)"
  type        = string
  default     = null
}

variable "ssh_cidr" {
  description = "Your public IP in CIDR form, e.g. 49.37.10.20/32"
  type        = string
  default     = "127.0.0.1/32"
}

variable "repo_url" {
  description = "Git repository to deploy"
  type        = string
  default     = "https://github.com/CHSATHVIKA/RecurringRevenue.git"
}

variable "repo_branch" {
  description = "Branch to deploy"
  type        = string
  default     = "main"
}
