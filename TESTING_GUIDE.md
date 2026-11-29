# SDP Recurring Revenue – Step-by-Step Testing Guide

Covers every feature: Eureka, API Gateway, load balancing, JWT, all CRUD APIs,
service-to-service calls (Feign), circuit breaker fallbacks, the expiry scheduler,
validation/error handling, Swagger and JUnit tests.

> Shortcut: import `SDP.postman_collection.json` into Postman. It contains every
> request below in order, and the Login request saves the token automatically.

---

## 0. All links

| What | URL |
|---|---|
| Eureka dashboard | http://localhost:8761 |
| API Gateway (use this for everything) | http://localhost:8000 |
| User Service (direct) | http://localhost:8001 |
| Subscription Service (direct) | http://localhost:8002 |
| Payment Service (direct) | http://localhost:8003 |
| User Swagger | http://localhost:8001/swagger-ui.html |
| Subscription Swagger | http://localhost:8002/swagger-ui.html |
| Payment Swagger | http://localhost:8003/swagger-ui.html |
| Payment health | http://localhost:8003/actuator/health |

Gateway routes: `/user/**` → User-Service, `/subscription/**` → Subscription-Service,
`/api/payments/**` → Payment-Service (all `lb://`, found through Eureka).

---

## 1. Start everything (in this order)

1. PostgreSQL running, with databases `usersdp`, `subscriptionsdp`, `paymentsdp`:
   ```sql
   CREATE DATABASE usersdp;
   CREATE DATABASE subscriptionsdp;
   CREATE DATABASE paymentsdp;
   ```
2. `EurekaServer` → wait until http://localhost:8761 opens
3. `UserService`, `SubscriptionService`, `PaymentService`
4. `APIGateway`

Run each with `.\mvnw.cmd spring-boot:run` inside its folder (or ▶ Run in the IDE).

**✅ Check:** Eureka dashboard lists `API-GATEWAY`, `USER-SERVICE`,
`SUBSCRIPTION-SERVICE`, `PAYMENT-SERVICE` as **UP**.

---

## 2. User Service + JWT

All requests go through the gateway: `http://localhost:8000`.

### 2.1 Register (public) – `POST /user/register`
```json
{ "name": "Sathvika", "email": "sathvika@gmail.com", "password": "pass123", "contact": "9876543210" }
```
**✅ 201 Created** → `{ "id": 1, "name": "Sathvika", "email": "...", "contact": "..." }` (no password returned)

More mock users (email and contact must be unique):
```json
{ "name": "Ravi Kumar",  "email": "ravi@gmail.com",  "password": "ravi123",  "contact": "9123456780" }
{ "name": "Ananya Rao",  "email": "ananya@gmail.com", "password": "ananya123", "contact": "9988776655" }
```

### 2.2 Duplicate email – same body as 2.1 again
**✅ 400 Bad Request**

### 2.3 Login (public) – `POST /user/login`
```json
{ "email": "sathvika@gmail.com", "password": "pass123" }
```
**✅ 200** → `{ "token": "eyJhbGciOiJIUzI1NiJ9...." }`

Copy the token. For every request below add the header:
```
Authorization: Bearer <token>
```
(Postman: Authorization tab → Bearer Token. Swagger: click **Authorize**.)
You can paste the token into https://jwt.io to show the `sub` (email), `iat` and `exp` (24 h).

### 2.4 Wrong password – `POST /user/login`
```json
{ "email": "sathvika@gmail.com", "password": "wrong" }
```
**✅ 401 Unauthorized**

### 2.5 JWT protection demo – `GET /user/all`
| Header | Expected |
|---|---|
| none | **401** `Authentication token is missing or invalid` |
| `Bearer invalid.token.value` | **401** |
| `Bearer <real token>` | **200** list of users |

### 2.6 Other user APIs (token required)
| Method | URL | Body | Expected |
|---|---|---|---|
| GET | `/user/get/1` | – | 200 user 1 |
| GET | `/user/get/999` | – | 404 not found |
| PUT | `/user/update/1` | `{ "name": "Sathvika C", "email": "sathvika@gmail.com", "password": "pass123", "contact": "9876543210" }` | 200 updated |
| GET | `/user/subscriptions/1` | – | 200 (user's subscriptions, fetched from SubscriptionService) |
| DELETE | `/user/delete/3` | – | 200 `User deleted successfully` |

---

## 3. Subscription Service (token required)

Plan prices (when no `amount` is sent): BASIC 9.99, STANDARD 19.99, PREMIUM/PRO 49.99, ENTERPRISE 99.99.

### 3.1 Create subscription, payment succeeds – `POST /subscription/add`
```json
{ "userId": 1, "planName": "PREMIUM", "currency": "INR", "amount": 499.00, "paymentMode": "SUCCESS" }
```
**✅ 201** → `status: "ACTIVE"`, endDate = startDate + 1 month.

Behind the scenes: Subscription → **UserService** (checks user exists) → saves as
`PENDING_PAYMENT` → **PaymentService** `/api/payments/pay` → `ACTIVE`.
The JWT is forwarded automatically by the Feign interceptor.

Minimal body also works (defaults: today, +1 month, USD, SUCCESS):
```json
{ "userId": 2, "planName": "BASIC" }
```

### 3.2 Create subscription, payment fails
```json
{ "userId": 1, "planName": "STANDARD", "paymentMode": "FORCE_FAILURE" }
```
**✅ 201** → `status: "PAYMENT_FAILED"`

### 3.3 Create for non-existent user
```json
{ "userId": 999, "planName": "BASIC" }
```
**✅ 404** `User not found ...`

### 3.4 Other subscription APIs
| Method | URL | Body | Expected |
|---|---|---|---|
| GET | `/subscription/get/1` | – | 200 |
| GET | `/subscription/all` | – | 200 list |
| GET | `/subscription/user/1` | – | 200 user 1's subscriptions |
| PUT | `/subscription/update/1` | `{ "userId": 1, "planName": "ENTERPRISE", "startDate": "2026-11-01", "endDate": "2027-11-01" }` | 200 updated |
| PUT | `/subscription/renew/1` | – | 200, new dates (+1 month), `ACTIVE`, and a new payment is created |
| PUT | `/subscription/cancel/1` | – | 200 `Subscription cancelled successfully` |
| GET | `/subscription/get/999` | – | 404 |

### 3.5 Scheduler demo (auto-expire, runs every 60 s)
Create a subscription that has already ended:
```json
{ "userId": 2, "planName": "BASIC", "startDate": "2026-09-01", "endDate": "2026-10-01", "autoRenew": false }
```
Response shows `ACTIVE`. Wait ~1 minute → `GET /subscription/get/<that id>`
**✅ status is now `EXPIRED`.**

---

## 4. Payment Service (token required)

### 4.1 Pay – `POST /api/payments/pay`
```json
{ "userId": 1, "subscriptionId": 1, "amount": 499.00, "currency": "INR", "paymentMode": "SUCCESS" }
```
**✅ 201** → `status: "SUCCESS"`, `transactionReference: "TXN-..."`, plus
`subscriptionNote` and `userNote` (PaymentService called the other two services).

### 4.2 Forced failure
```json
{ "userId": 1, "subscriptionId": 1, "amount": 499.00, "currency": "INR", "paymentMode": "FORCE_FAILURE" }
```
**✅ 400** → message `Payment was forced to fail...` + the saved `FAILED` payment.

### 4.3 Validation errors
```json
{ "userId": -1, "amount": 0, "currency": "RUPEES" }
```
**✅ 400** `Validation failed` with `fieldErrors` for userId, subscriptionId, amount, currency, paymentMode.

### 4.4 Read payments
| Method | URL | Expected |
|---|---|---|
| GET | `/api/payments/get/1` | 200 |
| GET | `/api/payments/get/999` | 404 |
| GET | `/api/payments/user/1` | 200 list |
| GET | `/api/payments/subscription/1` | 200 list |
| GET | `/api/payments/user/1` with **no token** | 401 `{"message":"Unauthorized"}` |

---

## 5. Circuit breaker (Resilience4j fallbacks)

| Stop this service | Then call | Expected (instead of a crash) |
|---|---|---|
| PaymentService | `POST /subscription/add` `{ "userId": 1, "planName": "BASIC" }` | 201, `status: "PAYMENT_FAILED"` (PaymentClientFallback) |
| SubscriptionService | `GET /user/subscriptions/1` | 200, `[]` (SubscriptionClientFallback) |
| UserService | `POST http://localhost:8002/subscription/add` (direct, with token) | 404 `User not found or User-Service unavailable` (UserClientFallback) |
| SubscriptionService + UserService | `POST http://localhost:8003/api/payments/pay` | 201, notes say `check skipped because ... not available` |

The service console prints `Fallback: ...` each time. Restart the service afterwards.

---

## 6. Load balancing through the gateway

1. Start a second UserService on another port:
   ```
   cd UserService
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8011"
   ```
2. Eureka now shows **USER-SERVICE (2 instances)**.
3. Call `GET http://localhost:8000/user/port` several times (public, no token).
   **✅ Answers alternate:** `running on port 8001` / `running on port 8011` (round robin).

---

## 7. JUnit tests

| Service | Test | What it covers |
|---|---|---|
| UserService | `service/UserServiceTest` | 7 simple tests: register ok / duplicate email, login ok (valid JWT) / wrong password / wrong email, get user found / not found |
| UserService | `UserServiceApplicationTests` | full flow: register → duplicate → login → 401 without token → 200 with token → subscriptions (mocked Feign) |

Run (inside the UserService folder):
```
.\mvnw.cmd test "-Dtest=UserServiceTest"
```
Reports: `target/surefire-reports/`.

---

## 8. Demo checklist

- [ ] Eureka shows all 4 services UP
- [ ] Register → duplicate fails → login returns JWT (show it on jwt.io)
- [ ] No token = 401, fake token = 401, real token = 200
- [ ] Create subscription → ACTIVE (User + Payment called via Feign)
- [ ] FORCE_FAILURE → PAYMENT_FAILED
- [ ] Renew / update / cancel subscription
- [ ] Payments list for user and subscription
- [ ] Validation error and 404 examples
- [ ] Scheduler turns a past-dated subscription EXPIRED
- [ ] Stop PaymentService → fallback, stop SubscriptionService → `[]`
- [ ] Two UserService instances → `/user/port` alternates
- [ ] `mvnw test` green


---

## 9. New features added for the rubric (v3)

### 9.1 Roles (ADMIN / MANAGER / USER)
Register an admin (role is optional, default `USER`):
```json
POST /user/register
{ "name": "Admin", "email": "admin@gmail.com", "password": "admin123", "contact": "9000000001", "role": "ADMIN" }
```
Login as admin and as a normal user. The JWT now has a `role` claim (check on jwt.io).

| Request | USER token | ADMIN token |
|---|---|---|
| `GET /user/all` | **403** Forbidden | 200 |
| `DELETE /user/delete/{id}` | **403** | 200 |
| `GET /subscription/all` | **403** | 200 (MANAGER also 200) |
| `PUT /subscription/update/{id}` | **403** | 200 (MANAGER also 200) |
| `DELETE /subscription/delete/{id}` | **403** | 200 |
| `GET /api/payments/all` | **403** | 200 (MANAGER also 200) |
| `GET /api/payments/revenue` | **403** | 200 (MANAGER also 200) |
| `DELETE /api/payments/delete/{id}` | **403** | 200 |

Old users in the database (no role yet) are treated as `USER`.

### 9.2 Validation (400 + field messages)
```json
POST /user/register
{ "name": "X", "email": "not-an-email", "password": "1", "contact": "123" }
```
**400** with messages for email, password, contact.

```json
POST /subscription/add
{ "userId": -1, "planName": "GOLD", "currency": "RUPEES", "amount": 0 }
```
**400** `Validation failed` with `fieldErrors` for userId, planName, currency, amount.

`startDate` after `endDate` -> 400 `endDate must be after startDate`.
Cancel an already cancelled subscription -> **409** Conflict.

### 9.3 Subscription history (OneToMany / ManyToOne relationship)
`GET /subscription/history/{id}` -> list of events: `CREATED`, `ACTIVATED` / `PAYMENT_FAILED`,
`UPDATED`, `RENEWED`, `CANCELLED`, `EXPIRED` (the scheduler adds `EXPIRED`).
Table `subscription_history` has a foreign key `subscription_id` to `subscriptions`.
Deleting a subscription deletes its history too (cascade).

### 9.4 Revenue summary (custom @Query)
`GET /api/payments/revenue` (ADMIN/MANAGER) ->
```json
{ "totalCollected": 548.99, "successfulPayments": 3, "failedAmount": 19.99, "failedPayments": 1 }
```

### 9.5 CORS
Every service allows a frontend on `http://localhost:<any port>` (React 3000, Vite 5173, Angular 4200)
to call GET/POST/PUT/DELETE with the `Authorization` header.
Quick check in the browser console of a page on localhost:
```js
fetch("http://localhost:8001/user/port").then(r => r.text()).then(console.log)
```

### 9.6 JUnit
`UserServiceApplicationTests` now also tests: USER -> 403 / ADMIN -> 200 on `/user/all`,
and validation errors on register. Total 13 tests, all green:
```
.\mvnw.cmd test
```

---

## 10. Version 3.0 – New feature: Auto-Renewal Billing + Revenue Analytics

Recurring revenue only "recurs" if customers are charged again automatically. v3 adds that, plus the
KPIs a subscription business is run on (MRR, ARR, ARPU, churn).

### 10.1 Auto-renewal (SubscriptionService -> PaymentService, no user logged in)
New subscriptions have `autoRenew: true` by default. Every 60 s the scheduler:
1. finds ACTIVE + autoRenew subscriptions whose `endDate` is today or earlier (`@Query findDueForAutoRenewal`)
2. charges them through PaymentService (Feign, using a short-lived **system JWT** with role ADMIN,
   because there is no user request to forward a token from)
3. success -> dates move 1 month forward, `renewalCount + 1`, history `AUTO_RENEWED`;
   failure -> `PAYMENT_FAILED`, history `PAYMENT_FAILED`
4. then expires ACTIVE subscriptions **without** auto-renew whose end date passed.

Demo:
```json
POST /subscription/add      (any token)
{ "userId": 1, "planName": "STANDARD", "startDate": "2026-09-01", "endDate": "2026-10-01" }
```
Then either wait ~1 minute or, with an ADMIN token, run the job now:
```
POST /subscription/billing/run        -> { "autoRenewed": 1, "message": "Billing cycle completed" }
GET  /subscription/get/<id>           -> status ACTIVE, new endDate, renewalCount 1
GET  /subscription/history/<id>       -> ... AUTO_RENEWED
GET  /api/payments/subscription/<id>  -> 2 payments (first + auto-renewal)
```
Turn it off / on:
```
PUT /subscription/auto-renew/<id>?enabled=false
```

### 10.2 Revenue analytics (ADMIN / MANAGER)
```
GET /subscription/analytics
```
```json
{
  "mrr": 59.98, "arr": 719.76, "arpu": 29.99,
  "totalSubscriptions": 4, "activeSubscriptions": 2, "cancelledSubscriptions": 1,
  "expiredSubscriptions": 1, "paymentFailedSubscriptions": 0, "autoRenewEnabled": 1,
  "churnRatePercent": 50.0,
  "planBreakdown": { "BASIC": { "activeCount": 1, "mrr": 9.99 }, "PREMIUM": { "activeCount": 1, "mrr": 49.99 } },
  "upcomingRenewals": [ ... next 7 days ... ],
  "collectedRevenue": { "totalCollected": 548.99, "successfulPayments": 3, "failedAmount": 0, "failedPayments": 0 }
}
```
`collectedRevenue` comes live from PaymentService (Feign). If PaymentService is stopped, the fallback returns
`{ "available": false, "message": "Payment-Service unavailable" }` and the rest still works.

```
GET /subscription/upcoming-renewals?days=30
```
USER token on these -> **403**.

### 10.3 Run everything with Docker
```
copy .env.example .env        (edit the passwords)
docker compose up -d --build
docker compose ps
```
Gateway http://localhost:8000, Eureka http://localhost:8761. PostgreSQL runs in a container with the 3 databases
created by `docker/postgres/init.sql`. Stop: `docker compose down` (add `-v` to delete the data).

### 10.4 Tests
| Service | Tests |
|---|---|
| UserService | 13 (7 unit + 6 integration: register, login, JWT 401, roles 403/200, validation) |
| SubscriptionService | 14 (9 unit: create, payment fail, unknown user, cancel twice, auto-renew success/fail, analytics maths, plan catalog; 5 integration: full lifecycle + history + analytics, billing job, validation, security) |
| PaymentService | 7 integration (pay, forced failure saved, 401, 404, roles + revenue + delete, validation) |

Run `mvnw test` in each service folder (PaymentService: `..\UserService\mvnw.cmd test`). GitHub Actions runs all of
them on every push (`.github/workflows/ci.yml`).