# SDP – Recurring Revenue Engine (Spring Boot Microservices)

A subscription billing system: users register, buy a plan (BASIC / STANDARD / PREMIUM / ENTERPRISE),
get charged every month, can renew or cancel, and the system auto-expires subscriptions that are not renewed.

## Architecture

```
            Client / Postman / Frontend (CORS enabled)
                           |
                 API Gateway  :8000   (lb:// routes, round-robin)
                           |
          +----------------+-----------------+
          |                |                 |
   User-Service :8001  Subscription :8002  Payment :8003
     usersdp DB        subscriptionsdp DB  paymentsdp DB
          |                |                 |
          +---- all register with Eureka Server :8761 ----+

  Feign calls (JWT forwarded):  Subscription -> User, Subscription -> Payment,
                                Payment -> User + Subscription, User -> Subscription
  Resilience4j fallbacks on User and Subscription Feign clients
```

| Service | Responsibility | Main APIs |
|---|---|---|
| EurekaServer | Service registry | dashboard on :8761 |
| APIGateway | Single entry point, load balancing | `/user/**`, `/subscription/**`, `/api/payments/**` |
| UserService | Register, login (JWT), roles, user CRUD | `/user/register`, `/user/login`, `/user/get/{id}`, `/user/all`, `/user/update/{id}`, `/user/delete/{id}` |
| SubscriptionService | Plans, billing cycle, renew, cancel, **auto-renewal billing**, expiry scheduler, history, **revenue analytics** | `/subscription/add`, `/get/{id}`, `/all`, `/user/{id}`, `/update/{id}`, `/renew/{id}`, `/cancel/{id}`, `/delete/{id}`, `/history/{id}`, `/auto-renew/{id}`, `/billing/run`, `/upcoming-renewals`, `/analytics` |
| PaymentService | Charge payments, payment records, revenue summary | `/api/payments/pay`, `/get/{id}`, `/user/{id}`, `/subscription/{id}`, `/all`, `/revenue`, `/delete/{id}` |

## New in Version 3.0 – Auto-Renewal Billing + Revenue Analytics

* **Auto-renewal**: subscriptions are charged again automatically on their renewal date by a scheduler.
  It calls PaymentService through Feign with a short-lived system JWT (role ADMIN), extends the billing period,
  counts renewals and records `AUTO_RENEWED` / `PAYMENT_FAILED` in the history. Users can switch it off.
* **Revenue analytics** (`GET /subscription/analytics`, ADMIN/MANAGER): MRR, ARR, ARPU, churn rate,
  plan breakdown, renewals due in the next 7 days, and real collected revenue fetched live from PaymentService.
* **Docker Compose** for the whole stack, **Terraform** for AWS (EC2 + security group + Elastic IP),
  **GitHub Actions CI** (tests, Docker build, Terraform validate). See [DEPLOYMENT.md](DEPLOYMENT.md).
* **34 automated tests** (unit + integration) across User, Subscription and Payment services.

## Tech stack
Spring Boot, Spring Cloud (Eureka, Gateway, OpenFeign, LoadBalancer, Resilience4j),
Spring Security + JWT (jjwt), Spring Data JPA + PostgreSQL, Bean Validation, springdoc Swagger, JUnit 5 + Mockito + MockMvc (H2 for tests),
Docker / Docker Compose, Terraform (AWS), GitHub Actions.

## Security
* Login returns a JWT with `sub` = email and `role` claim (ADMIN / MANAGER / USER), valid 24 h.
* Every service validates the JWT with the shared secret and turns the role into `ROLE_<role>`.
* `@EnableMethodSecurity` + `@PreAuthorize` on every endpoint (e.g. delete = ADMIN only, list-all = ADMIN/MANAGER).
* 401 JSON when the token is missing/invalid, 403 JSON when the role is not allowed.
* Stateless sessions, CSRF off (token based API), BCrypt passwords, CORS for `http://localhost:*`.

## Database
* One database per service (database-per-service pattern).
* Relationship: `Subscription` 1 —— * `SubscriptionHistory` (`@OneToMany` / `@ManyToOne`, cascade, orphanRemoval).
* Derived queries (`findByEmail`, `findByUserId`, `findByStatus` …) and custom JPQL `@Query`
  (`findDueForExpiry`, `sumAmountByStatus`).
* `@Transactional` on all service classes, `readOnly = true` on reads.

## Team & responsibilities

| Member | Branch | Responsibility |
|---|---|---|
| C. Sathvika (CHSATHVIKA) | `SubscriptionBranch`, `main` | Base structure, Eureka, SubscriptionService (Feign, scheduler, renew/cancel), cross-service JWT integration, merges, v2/v3 |
| Gelli Keerthi | `UserBranch` | UserService CRUD, JWT authentication, security, API Gateway |
| Kiranmai Appikatla | `PaymentBranch` | PaymentService (payments, validation, Feign to User/Subscription), merges into PaymentBranch |

Work was done on feature branches and merged into `main` through a pull request / merge commits.

## How to run
* Quick start with Docker: `copy .env.example .env` then `docker compose up -d --build` → http://localhost:8000
* Cloud: [DEPLOYMENT.md](DEPLOYMENT.md) (Terraform → AWS, deployment URL)
* Every request, step by step: [TESTING_GUIDE.md](TESTING_GUIDE.md)
Import `SDP.postman_collection.json` into Postman for ready-made requests.
