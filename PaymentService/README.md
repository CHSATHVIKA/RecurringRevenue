# Payment Service

Payment microservice for the RecurringRevenue platform. It stores mock payments in PostgreSQL, validates JWTs from User Service, registers with Eureka as `Payment-Service`, and talks to peer services with OpenFeign.

## Stack

- Java 21, Spring Boot 3.5, Spring Cloud
- PostgreSQL, Spring Data JPA
- Spring Security + JWT validation (does not create tokens)
- Eureka Client, OpenFeign, LoadBalancer
- Lombok, Actuator, Swagger (springdoc)

## Run

1. Create DB: `CREATE DATABASE paymentsdp;`
2. Defaults in `application.properties`: port `8003`, user `postgres`, password `Intel2007@`
3. Eureka at `http://localhost:8761/eureka/` (optional; app still starts if Eureka is down)
4. `mvn spring-boot:run`
5. Swagger: http://localhost:8003/swagger-ui.html

## APIs

| Method | Path | Auth |
| --- | --- | --- |
| POST | `/api/payments` | Bearer JWT |
| GET | `/api/payments/{paymentId}` | Bearer JWT |
| GET | `/api/payments/user/{userId}` | Bearer JWT |
| GET | `/api/payments/subscription/{subscriptionId}` | Bearer JWT |

`paymentMode`: `SUCCESS` → 201; `FORCE_FAILURE` → 400 (row still saved as `FAILED`).

JWT comes from User Service. `app.jwt.secret` must match User Service `jwt.secret`. Payment Service only validates.

Feign paths used by Payment Service:

- User: `GET /user/{userId}`
- Subscription: `GET /subscription/{subscriptionId}`


### Backup if User Service JWT is unavailable

In `SecurityConfig`, temporarily change `/api/payments/**` from `.authenticated()` to `.permitAll()`, demo, then change back.

## OpenFeign contracts (for teammates)

After a `SUCCESS` payment, Payment Service calls:

### Subscription-Service

```text
@FeignClient(name = "Subscription-Service")
GET /api/subscriptions/{subscriptionId}
```

Expected JSON fields:

```json
{ "subscriptionId": 10, "userId": 5, "status": "ACTIVE" }
```

Register in Eureka as `Subscription-Service` (same as `eureka.instance.appname` / `spring.application.name` style used by the team).

### User-Service

```text
@FeignClient(name = "User-Service")
GET /api/users/{userId}
```

Expected JSON fields:

```json
{ "userId": 5, "email": "demo@example.com", "status": "ACTIVE" }
```

If either service is down or empty, the payment is still saved. Response fields `subscriptionNote` / `userNote` say the check was skipped.

## Eureka / Gateway

- App name: `Payment-Service`
- Port: `8003`
- Gateway path: `/api/payments/**` → `lb://Payment-Service`

## Tests

```bash
mvn test
```

Uses H2 and disables Eureka.
