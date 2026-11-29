# Review / Viva – What to Say

Speak in this order for each rubric point: **what we did → where it is in code → show it live.**

---

## 1. Microservices Design & Service Discovery

**Say:**
"Our project is a Recurring Revenue Engine split into 5 services: Eureka Server, API Gateway,
User, Subscription and Payment. Each business service has its own PostgreSQL database
(database-per-service). All services register with Eureka using the application name.
The Gateway uses `lb://Service-Name`, so it asks Eureka for the instances and does round-robin load balancing.
Services talk to each other with OpenFeign using the service name, not a hard-coded URL.
If a service is down, Resilience4j circuit breaker fallbacks return a safe response instead of crashing."

**Show:** Eureka dashboard (all 4 UP) → run a 2nd UserService on 8011 → call `/user/port` twice → port changes.
Stop PaymentService → create subscription → `PAYMENT_FAILED` (fallback).

**Files:** `EurekaServerApplication` (`@EnableEurekaServer`), `APIGateway/application.properties` (routes),
`client/*Client.java` + `*Fallback.java`.

---

## 2. REST APIs & HTTP Methods

**Say:**
"We used POST to create, GET to read, PUT to update/renew/cancel, DELETE to delete.
We return correct status codes: 201 Created, 200 OK, 400 Bad Request for validation,
401 no/invalid token, 403 wrong role, 404 not found, 409 conflict (cancel twice).
Requests are validated with Bean Validation (`@Valid`, `@NotBlank`, `@Email`, `@Pattern`, `@Positive`),
and every service has a `@RestControllerAdvice` that returns errors in a standard JSON format."

**Show:** register with bad email → 400 with field messages; `GET /subscription/get/999` → 404.

**Files:** `controller/*Controller.java`, `dto/UserRequest.java`, `dto/SubscriptionRequest.java`,
`dto/PaymentRequest.java`, `exception(s)/GlobalExceptionHandler.java`.

---

## 3. Security

**Say:**
"UserService issues a JWT on login. The token has the email as subject, a `role` claim and 24-hour expiry,
signed with HS256. Every service has a JWT filter (`OncePerRequestFilter`) that validates the token
and puts `ROLE_ADMIN / ROLE_MANAGER / ROLE_USER` in the SecurityContext.
We enabled `@EnableMethodSecurity` and use `@PreAuthorize` – for example only ADMIN can delete,
only ADMIN/MANAGER can list all users, subscriptions and payments.
Sessions are stateless, passwords are BCrypt-hashed, CORS allows a localhost frontend,
and Feign forwards the token so service-to-service calls are also secured."

**Show:** no token → 401, USER token on `/user/all` → 403, ADMIN token → 200. Paste token on jwt.io to show `role`.

**Files:** `security/JwtUtil.java`, `security/JwtFilter.java`, `configuration/SecurityConfig.java`,
`configuration/FeignConfig.java` (token forwarding).

---

## 4. Database & CRUD

**Say:**
"We use Spring Data JPA with PostgreSQL. Each service has entities and `JpaRepository` repositories with full CRUD.
We used derived query methods like `findByEmail`, `findByUserId`, `findByStatus`, and custom JPQL with `@Query` –
`findDueForExpiry` for the scheduler and `sumAmountByStatus` for the revenue report.
`Subscription` has a `@OneToMany` relationship to `SubscriptionHistory`, which has `@ManyToOne` back with a
foreign key, cascade and orphan removal. Service classes are `@Transactional`, reads are `readOnly`.
In PaymentService we use `noRollbackFor` so a forced failure still saves the FAILED payment record."

**Show:** create → renew → cancel a subscription → `GET /subscription/history/{id}` shows every event.
`GET /api/payments/revenue` (admin) shows total collected.

**Files:** `entity/Subscription.java`, `entity/SubscriptionHistory.java`, `repository/*Repository.java`,
`service/*ServiceImpl.java`.

---

## 5. Team Coordination & Git

**Say:**
"We are 3 members. Each owned one service on a feature branch – UserBranch, SubscriptionBranch, PaymentBranch.
We merged into main with a pull request and merge commits, and merged main and UserBranch into
PaymentBranch to keep it up to date (fixing conflicts when they came). The README lists each member's responsibility."
(Then each member explains their own service.)

**Show:** `git log --oneline --graph --all`, GitHub branches and PR #1.

---

## Likely examiner questions (short answers)

| Question | Answer |
|---|---|
| Why microservices? | Each service can be developed, deployed and scaled independently; one failing does not stop others. |
| What is Eureka? | A service registry. Services register their name + host + port; others look them up by name. |
| What does the Gateway do? | Single entry point, routes by path, load balances with `lb://` using Eureka. |
| What is Feign? | Declarative REST client – an interface with `@FeignClient(name="User-Service")`; Spring creates the HTTP call. |
| What is a circuit breaker? | If a service keeps failing, calls stop going to it and a fallback method returns a default response. |
| What is JWT? | JSON Web Token: header.payload.signature. Server does not store sessions; it checks the signature. |
| Why stateless? | No session on the server, so any instance can handle any request – needed for load balancing. |
| 401 vs 403? | 401 = not authenticated (no/invalid token). 403 = authenticated but role not allowed. |
| Why disable CSRF? | CSRF attacks use browser cookies; we use a Bearer token in the header, not cookies. |
| What is CORS? | Browser rule that blocks calls to another origin; we allow `http://localhost:*` frontends. |
| hasRole vs hasAuthority? | `hasRole('ADMIN')` checks authority `ROLE_ADMIN`; `hasAuthority` checks the exact string. |
| How is the password stored? | BCrypt hash, never returned in responses. |
| What does `@Transactional` do? | All DB changes in the method commit together or roll back together on an exception. |
| Why `readOnly = true`? | Tells Hibernate no changes are expected – skips dirty checking, faster. |
| OneToMany owning side? | `SubscriptionHistory` (ManyToOne) owns the foreign key; `mappedBy` is on Subscription. |
| What is cascade / orphanRemoval? | Saving/deleting the subscription saves/deletes its history; removing from the list deletes the row. |
| Why not a foreign key from Subscription to User? | Different databases (database-per-service); we store `userId` and verify it via Feign. |
| `ddl-auto=update`? | Hibernate creates/updates tables from entities automatically. |
| How does the scheduler work? | `@EnableScheduling` + `@Scheduled(fixedRate = 60000)` runs every minute and marks past-due ACTIVE subscriptions EXPIRED. |
| How is the token sent to other services? | `FeignConfig` RequestInterceptor copies the `Authorization` header to every Feign call. |
| What did you test? | JUnit + Mockito unit tests for UserService, MockMvc integration test (register, login, 401, 403, 200, validation) on H2 – 13 tests pass. |

## Honest limitations (if asked "what would you improve?")
* Move DB password and JWT secret to environment variables / Spring Cloud Config.
* Add a circuit breaker on PaymentService Feign clients (now it uses try/catch fallbacks).
* Real payment gateway (Razorpay/Stripe) instead of SUCCESS / FORCE_FAILURE simulation.
* Docker Compose to start everything with one command.


---
---

# Hackathon Review 3 – What to Say

## 1. Complete Project Implementation
**Say:** "It is a complete subscription billing system. A user registers and logs in (JWT), buys a plan,
the first payment is taken through PaymentService, the subscription becomes ACTIVE, it is renewed every month
automatically, it can be cancelled, and it expires if not renewed. Every step is stored in PostgreSQL
and recorded in the subscription history. 5 microservices, all behind one API Gateway, discovered through Eureka."

**Show (end-to-end, through the Gateway):** register → login → create subscription → `GET /api/payments/subscription/{id}`
→ renew → `GET /subscription/history/{id}` → cancel → `GET /subscription/analytics` as admin.

## 2. New Feature – Auto-Renewal Billing + Revenue Analytics
**Say:** "Our use case is Recurring Revenue, so the new feature makes the revenue actually recur.
The scheduler finds subscriptions whose renewal date has come with a custom JPQL query, charges them through
PaymentService using Feign, and extends them by one month. Because no user is logged in during a scheduled job,
SubscriptionService signs a short-lived system JWT with role ADMIN – the same security rules still apply.
If payment fails the subscription goes to PAYMENT_FAILED. Users can switch auto-renew off.
Then the analytics API gives the business KPIs: MRR, ARR, ARPU, churn rate, plan-wise revenue, renewals due
in the next 7 days, and the real collected money, fetched live from PaymentService. If PaymentService is down,
a circuit-breaker fallback keeps the dashboard working."

**Formulas:**
* MRR = sum of monthly price of all ACTIVE subscriptions
* ARR = MRR × 12
* ARPU = MRR ÷ number of distinct active users
* Churn % = (cancelled + expired) ÷ total × 100

**Show:** create a subscription with a past end date → `POST /subscription/billing/run` (admin) →
status ACTIVE, renewalCount 1, history `AUTO_RENEWED`, 2 payments in PaymentService → `GET /subscription/analytics`.

**Files:** `SubscriptionServiceImpl` (`processAutoRenewals`, `renewCycle`, `getRevenueAnalytics`),
`SubscriptionScheduler`, `SubscriptionRepository` (`findDueForAutoRenewal`), `FeignConfig` (system token),
`JwtUtil.generateSystemToken`, `PlanCatalog`, `RevenueAnalyticsResponse`, PaymentService `/revenue`.

## 3. Code Quality, Testing and Validation
**Say:** "Layered code: controller → service interface → implementation → repository, with DTOs so entities are never
returned directly. Shared logic is reused – `PlanCatalog` for prices, one `renewCycle` method used by manual renew and
auto-renew, one `charge` method for all payments. Validation with Bean Validation, a global exception handler
in each service with a standard error format. 34 automated tests: Mockito unit tests for the business logic
(including the analytics maths and auto-renewal), MockMvc integration tests on H2 for security, validation,
full lifecycle and history. GitHub Actions runs them all on every push."

**Show:** `mvnw test` in SubscriptionService (14 green), GitHub → Actions tab.

## 4. Cloud Deployment and Infrastructure
**Say:** "Each service has a multi-stage Dockerfile – Maven builds the jar, then only the jar goes into a small JRE image.
docker-compose starts PostgreSQL (3 databases), Eureka, 3 services and the Gateway. Configuration comes from
environment variables, secrets from a .env file. Terraform creates the AWS infrastructure: a security group that only
opens the Gateway and Eureka, an EC2 instance that installs Docker, clones our GitHub repo and runs compose on first
boot, and an Elastic IP so the URL is fixed. Terraform also generates the DB password and JWT secret."

**Show:** `docker compose ps`, Eureka on the deployed IP, Postman against the `gateway_url`, `terraform output`.

## 5. Demo, GitHub, Viva
* GitHub: README (architecture, team), DEPLOYMENT.md, TESTING_GUIDE.md, CI badge/Actions, version commits.
* Each member explains their own service (see README team table) + one part of v3.

## More likely questions (Review 3)
| Question | Answer |
|---|---|
| Why multi-stage Docker build? | Final image has no Maven/JDK/source – smaller and safer. |
| How do containers find each other? | Docker Compose network: service name is the hostname (`postgres`, `eureka-server`). Services then find each other through Eureka. |
| How is config different in Docker? | Same jar; env vars override properties (relaxed binding: `SPRING_DATASOURCE_URL` → `spring.datasource.url`). |
| What is Terraform / IaC? | Infrastructure written as code, versioned in git, created with `terraform apply`, removed with `destroy`. |
| What does `terraform plan` do? | Shows what will be created/changed before applying. State is kept in `terraform.tfstate`. |
| Why Elastic IP? | EC2 public IP changes on stop/start; Elastic IP keeps the deployment URL fixed. |
| Why only ports 8000/8761 open? | Clients must go through the Gateway; services and DB are not reachable from the internet. |
| How does the scheduler call PaymentService without a user? | It creates a 5-minute system JWT (role ADMIN) signed with the shared secret; Feign interceptor adds it. |
| What if auto-renew payment fails? | Status PAYMENT_FAILED, history entry; it is not charged again until renewed manually. |
| What is MRR / churn? | Monthly Recurring Revenue; churn = share of customers lost (cancelled + expired). |
| Unit vs integration test? | Unit: one class, dependencies mocked (Mockito). Integration: Spring context + MockMvc + H2 database. |
| What does CI do? | On every push: build + test all 5 services, build all Docker images, validate Terraform. |