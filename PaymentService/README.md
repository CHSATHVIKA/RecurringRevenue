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
| GET | `/api/payments` | Bearer JWT |
| GET | `/api/payments/status/{status}` | Bearer JWT |
| GET | `/api/payments/{paymentId}` | Bearer JWT |
| GET | `/api/payments/user/{userId}` | Bearer JWT |
| GET | `/api/payments/subscription/{subscriptionId}` | Bearer JWT |

`paymentMode`: `SUCCESS` → 201; `FORCE_FAILURE` → 400 (row still saved as `FAILED`).

`GET /api/payments/status/{status}` accepts `SUCCESS` or `FAILED` (case-insensitive). Other values return 400.

JWT comes from User Service. `app.jwt.secret` must match User Service `jwt.secret`. Payment Service only validates.

Feign paths used by Payment Service (existing peer APIs only):

- User: `GET /user/{userId}` (must exist before payment is saved)
- Subscription: `GET /subscription/{subscriptionId}` (must exist before payment is saved)
- Subscription: `PUT /subscription/{subscriptionId}/cancel` (on FORCE_FAILURE only)

If user or subscription is missing (or peer is down), Payment returns 404 and does **not** save a payment.

## Eureka / Gateway

- App name: `Payment-Service`
- Port: `8003`
- Gateway path: `/api/payments/**` → `lb://Payment-Service`

## Tests

```bash
mvn test
```

Uses H2 and disables Eureka.
