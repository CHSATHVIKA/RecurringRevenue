# Recurring Revenue & Subscription Lifecycle Management Engine

PS009 – SOA Programming and Microservices (24SDCS03A), Team PS09-S-51-04

A subscription billing system built with Spring Boot microservices. Users sign up, pick a plan,
pay, and the subscription is renewed every month automatically until it is cancelled or expires.
Admins can see revenue numbers like MRR, ARR and churn.

## Services

| Service | Port | What it does |
|---|---|---|
| EurekaServer | 8761 | Service registry |
| APIGateway | 8000 | Single entry point, routes and load balances requests |
| UserService | 8001 | Register, login (JWT), roles, user CRUD |
| SubscriptionService | 8002 | Plans, renew, cancel, auto-renewal, history, revenue analytics |
| PaymentService | 8003 | Payments and collected revenue |

Each service has its own PostgreSQL database (`usersdp`, `subscriptionsdp`, `paymentsdp`).
Services call each other with OpenFeign and have Resilience4j fallbacks.

## Tech

Java 25, Spring Boot 4, Spring Cloud (Eureka, Gateway, OpenFeign, Resilience4j), Spring Security + JWT,
Spring Data JPA, PostgreSQL, JUnit + Mockito, Docker, Terraform (AWS), GitHub Actions.

## Run with Docker

```
copy .env.example .env
docker compose up -d --build
```

Gateway: http://localhost:8000 · Eureka: http://localhost:8761

Give it about a minute after startup so all services register with Eureka.
If ports 8000-8003 are already in use, set `GATEWAY_PORT`, `EUREKA_PORT`, etc. in `.env`.

Quick end-to-end check:

```
.\scripts\smoke-test.ps1 -BaseUrl http://localhost:8000
```

## Run without Docker

1. Create the databases `usersdp`, `subscriptionsdp`, `paymentsdp` in PostgreSQL.
2. Start EurekaServer first, then UserService, SubscriptionService, PaymentService, and APIGateway last
   (`mvnw spring-boot:run` in each folder, or run from the IDE).

## Main APIs (through the gateway)

| | |
|---|---|
| `POST /user/register`, `POST /user/login` | Sign up / get JWT (public) |
| `GET /user/get/{id}`, `GET /user/all`, `PUT /user/update/{id}`, `DELETE /user/delete/{id}` | Users |
| `POST /subscription/add` | Create subscription, takes the first payment |
| `PUT /subscription/renew/{id}`, `PUT /subscription/cancel/{id}` | Renew / cancel |
| `PUT /subscription/auto-renew/{id}?enabled=false` | Turn auto-renewal on/off |
| `GET /subscription/history/{id}` | Lifecycle events of a subscription |
| `GET /subscription/analytics` | MRR, ARR, ARPU, churn, plan breakdown (admin/manager) |
| `POST /subscription/billing/run` | Run the renewal job now (admin) |
| `POST /api/payments/pay`, `GET /api/payments/user/{id}` | Payments |
| `GET /api/payments/revenue` | Collected revenue (admin/manager) |

Send `Authorization: Bearer <token>` for everything except register and login.
All requests are in `SDP.postman_collection.json`.

Roles: `ADMIN`, `MANAGER`, `USER` (default). Pass `"role": "ADMIN"` on register to create an admin.

## Deploy to AWS

`infra/terraform` creates an EC2 instance, a security group and an Elastic IP, then installs Docker
and starts the stack from this repo.

```
cd infra/terraform
terraform init
terraform apply -var="key_name=<keypair>" -var="ssh_cidr=<your-ip>/32"
```

The gateway URL is printed as `gateway_url`. Run `terraform destroy` when done.

## Tests

```
cd SubscriptionService
mvnw test
```

UserService, SubscriptionService and PaymentService have unit and integration tests (H2 database).
GitHub Actions runs all tests, builds the Docker images and validates Terraform on every push.

## Team

| Member | Work |
|---|---|
| C. Sathvika | Project setup, Eureka, SubscriptionService, auto-renewal and analytics, Docker, deployment |
| Gelli Keerthi | UserService, JWT security, API Gateway |
| Kiranmai Appikatla | PaymentService |
