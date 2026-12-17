# yugo-wallet

Rider wallets, Khalti top-ups, travel holds and the fare ledger for Yugo.

![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 3.5](https://img.shields.io/badge/Spring_Boot-3.5-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?logo=postgresql&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-DC382D?logo=redis&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-green)

`yugo-wallet` holds rider balances in NPR. Riders top up through Khalti and can lock part of their balance as an offline travel ticket. [yugo-trip](https://github.com/yugo-org/yugo-trip) deducts fares or settles tickets here, and each recorded fare is split between operator and platform.

[Yugo overview](https://github.com/yugo-org) · [Architecture](https://github.com/yugo-org#architecture) · [Run the platform](https://github.com/yugo-org/yugo-infra)

## Architecture

```mermaid
flowchart LR
    U[Client app] --> W[yugo-wallet]
    T[yugo-trip] -->|deduct, settle, record fare| W
    W -->|sign ticket| K[yugo-token]
    W -->|user lookup| A[yugo-auth]
    W <-->|initiate, lookup, return| H[Khalti]
    W --> DB[(PostgreSQL)]
```

## Features

- Wallet created on first use; balance, transaction history and ledger views
- Khalti top-up (minimum NPR 100) with an `Idempotency-Key` header, server-side status lookup on return and a reconciliation job for pending payments
- Travel holds of NPR 100 to 5000, valid for up to 24 hours, one active at a time; unused value is released on cancel or expiry
- Double-entry platform ledger with a configurable commission (default 5%)

## Tech stack

Java 21, Spring Boot 3.5, Spring Security, Spring Data JPA, Flyway, PostgreSQL, Redis, OpenFeign, Eureka, JJWT, springdoc-openapi.

## Getting started

### Prerequisites

- JDK 21 and Maven (for `yugo-commons`)
- PostgreSQL and Redis
- A Khalti sandbox secret key (the configured base URL is Khalti's dev API)
- `yugo-token`, `yugo-auth` and `yugo-eureka` for tickets and user lookups

### Configuration

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://.../yugodb?currentSchema=yugo_wallet,public` (see config) | JDBC URL |
| `DB_USERNAME` | required | Database user |
| `DB_PASSWORD` | required | Database password |
| `JWT_SECRET` | required | Base64 secret used to verify user JWTs |
| `INTERNAL_SECRET` | required | Shared secret for service-to-service calls |
| `KHALTI_SECRET_KEY` | required | Khalti API key |
| `KHALTI_CALLBACK_URL` | see config | URL Khalti returns to (`/api/v1/webhook/khalti`) |
| `FRONTEND_URL` | see config | Where riders are redirected after payment |
| `REDIS_HOST / REDIS_PORT` | `yugo-redis` / `6379` | Redis |
| `TOKEN_SERVICE_HOST / TOKEN_SERVICE_PORT` | `yugo-token` / `8084` | Token service |
| `EUREKA_HOST` | `yugo-eureka` | Eureka host |
| `EUREKA_USER / EUREKA_PASSWORD` | set your own | Eureka credentials |

### Run

```bash
git clone https://github.com/yugo-org/yugo-commons
git clone https://github.com/yugo-org/yugo-wallet
(cd yugo-commons && mvn install -DskipTests)
cd yugo-wallet
./mvnw spring-boot:run
```

The service listens on port `8082`; Swagger UI is at `/docs`.

The Dockerfile expects the parent directory as build context, with `yugo-commons` and `yugo-wallet` side by side:

```bash
docker build -f yugo-wallet/Dockerfile -t yugo-wallet .
```

## API

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/wallets/balance`, `/api/v1/wallets/transactions/user` | Caller's balance and history |
| POST | `/api/v1/wallets/topup` | Start a Khalti payment |
| POST | `/api/v1/wallets/deduct`, `/api/v1/wallets/refund` | Debit or refund |
| GET | `/api/v1/wallets`, `/api/v1/wallets/transactions`, `/api/v1/wallets/ledgers` | Listings |
| POST/GET | `/api/v1/wallet/holds` | Create and list travel tickets |
| POST | `/api/v1/wallet/holds/{holdId}/cancel` | Release a ticket |
| POST | `/api/v1/wallet/holds/settle` | Internal settlement (`X-Internal-Secret`) |
| POST/GET | `/api/v1/ledger/record-fare`, `/entries`, `/summary` | Platform ledger (under `/api/v1/ledger`) |
| GET/POST | `/api/v1/webhook/khalti` | Khalti return and signed webhook |

## Project layout

```
src/main/java/com/yugo/wallet/
  controller/  service/  client/  security/
  model/  repository/  dto/
  config/  exception/
src/main/resources/
  application.properties
  db/migration/
```

## Part of Yugo

Yugo is a smart public transit platform for Kathmandu: NFC/QR fare payment and live bus tracking. See all repositories at [github.com/yugo-org](https://github.com/yugo-org).

## License

[MIT](LICENSE)
