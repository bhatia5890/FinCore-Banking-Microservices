# FinCore — Banking Microservices Platform

FinCore is a Java 17 / Spring Boot microservices portfolio project demonstrating authentication, account management, payments, asynchronous notifications, service discovery, centralized configuration, API gateway routing, Redis rate limiting, Kafka messaging, circuit breakers, and Docker packaging.

## Architecture

```mermaid
flowchart TD
    Client[Client / Postman] --> Gateway[API Gateway :8080]
    Gateway --> Auth[Auth Service :8081]
    Gateway --> Account[Account Service :8082]
    Gateway --> Payment[Payment Service :8083]
    Gateway --> Notification[Notification Service :8084]
    Payment -->|Load-balanced REST| Account
    Payment -->|Payment event| Kafka[(Kafka)]
    Kafka --> Notification
    Auth --> MySQL[(MySQL: four schemas)]
    Account --> MySQL
    Payment --> MySQL
    Notification --> MySQL
    Gateway --> Redis[(Redis rate limiter)]
    Auth -. config .-> Config[Config Server :8888]
    Account -. config .-> Config
    Payment -. config .-> Config
    Notification -. config .-> Config
    Gateway -. config .-> Config
    Auth -. discovery .-> Eureka[Eureka :8761]
    Account -. discovery .-> Eureka
    Payment -. discovery .-> Eureka
    Notification -. discovery .-> Eureka
    Gateway -. discovery .-> Eureka
```

## Services and ports

| Component | Port | Responsibility |
|---|---:|---|
| API Gateway | 8080 | Routing, Redis token-bucket rate limiting, trace IDs, downstream circuit breakers |
| Auth Service | 8081 | Registration/login and JWT authentication |
| Account Service | 8082 | Account operations and internal transfers |
| Payment Service | 8083 | Idempotent payment records, account calls, reconciliation state |
| Notification Service | 8084 | Kafka event consumption and notification persistence |
| Eureka Server | 8761 | Service registry and discovery |
| Config Server | 8888 | Centralized properties from native repository |
| Kafka UI | 8090 | Kafka topic and consumer inspection |
| Kafka | 9092 host / 19092 internal | Payment event transport |
| Redis | 6379 | Distributed gateway rate-limit state |
| MySQL | 3306 | Four isolated service schemas |

## Requirements

- Docker Desktop with Docker Compose v2
- At least 6–8 GB RAM available to Docker for the full stack
- Git (for portfolio publication)

## Docker quick start

1. Copy `.env.example` to `.env` in the project root.
2. Set strong local values for `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`, and `JWT_SECRET`. Do not commit `.env`.
3. Build and start the full platform:

   ```powershell
   docker compose up --build -d
   ```

4. Check container status and logs:

   ```powershell
   docker compose ps
   docker compose logs -f --tail=100
   ```

5. Check service health:

   ```powershell
   $urls = @(
     'http://localhost:8888/actuator/health',
     'http://localhost:8761/actuator/health',
     'http://localhost:8080/actuator/health',
     'http://localhost:8081/actuator/health',
     'http://localhost:8082/actuator/health',
     'http://localhost:8083/actuator/health',
     'http://localhost:8084/actuator/health'
   )
   foreach ($url in $urls) {
     try { $r = Invoke-WebRequest $url -UseBasicParsing; "$($r.StatusCode) $url" }
     catch { "FAILED $url : $($_.Exception.Message)" }
   }
   ```

6. Open Kafka UI at http://localhost:8090 and Eureka at http://localhost:8761.

To stop containers without deleting persistent data:

```powershell
docker compose down
```

Do not use `docker compose down -v` unless you intentionally want to delete the MySQL and Redis volumes.

## Configuration

- `.env.example` is a template only. Copy it to `.env` and enter local values.
- Docker Config Server repository: `docker/config-repo/` (mounted read-only at `/config-repo`).
- Docker services use Compose DNS names (`mysql`, `kafka`, `redis`, `config-server`, `eureka-server`).
- Existing Windows-host properties remain separate and continue to use `localhost` and `C:/fincore-config`.
- MySQL initialization creates `fincore_auth`, `fincore_account`, `fincore_payment`, and `fincore_notification`; Flyway applies each service's migrations.

## Resilience behavior

- Payment Service wraps its synchronous Account Service REST call with the `accountService` Resilience4j circuit breaker.
- Explicit business rejections (insufficient balance, invalid transfer, account not found) are ignored by the breaker and remain normal business outcomes.
- A timeout, server error, or open circuit is an uncertain transfer outcome. The existing payment workflow records `PENDING_RECONCILIATION`; the fallback never returns a false success.
- API Gateway applies a separate circuit breaker to each downstream route and returns HTTP 503 with `Retry-After: 5` when a downstream transport call fails or the breaker is open. HTTP error status codes returned normally by a downstream application are passed through as responses; they are not treated as transport failures by this custom filter.
- Inspect Payment Service circuit breakers at `/actuator/circuitbreakers` and `/actuator/circuitbreakerevents`.

## Important implementation limits

- The reconciliation job currently increments attempts and logs when manual intervention is needed. A complete ledger lookup/reconciliation algorithm is not implemented because Account Service does not yet expose a reference-ID ledger query.
- Notification email delivery is disabled by default (`FINCORE_EMAIL_ENABLED=false`); events can still be consumed and persisted.
- Kafka is configured as a single-broker development setup, not a production cluster.
- Eureka is a single registry instance; production high availability would require a peer cluster.
- Docker uses local development credentials from `.env`; use a secrets manager and TLS for production.

## Local Windows workflow

The existing service-specific `application.properties`, `infra/docker-compose.yml`, and `C:\fincore-config` workflow are intentionally retained. Start local infrastructure with:

```powershell
cd "C:\Users\Bharat\OneDrive\Documents\Banking Project\infra"
docker compose up -d
```

Then run the applications from their existing Maven module directories in IntelliJ or with Maven, ensuring `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET` are set in the process environment.

## Suggested GitHub publication checklist

- Review `git status` and confirm `.env`, credentials, tokens, and local-only files are not staged.
- Run a secret scanner before pushing.
- Commit source, Docker files, `README.md`, `.env.example`, and Postman collection (after completing its endpoint variables).
- Add screenshots of Eureka, Kafka UI, Gateway health, and successful API requests only after capturing them from a running local environment.

## Technology stack

Java 17 · Spring Boot 4 · Spring Cloud · Spring Security · JWT · Spring Data JPA · Hibernate · Flyway · MySQL · Apache Kafka · Redis · Spring Cloud Gateway · Eureka · Spring Cloud Config · Resilience4j · Maven · Docker Compose


## Five-minute interview walkthrough

1. **Business problem:** FinCore separates identity, account, payment, and notification responsibilities so each service owns its API and database schema.
2. **Request entry:** A client calls the API Gateway. The gateway routes by service discovery, applies Redis-backed token-bucket rate limiting, and adds a trace identifier.
3. **Authentication:** Auth Service issues a JWT. The other secured services validate the bearer token and use the authenticated principal for ownership checks.
4. **Payment flow:** Payment Service persists an idempotent payment intent before calling Account Service. The unique reference ID protects against duplicate submissions. A confirmed transfer marks the payment completed; an explicit business rejection marks it failed.
5. **Failure handling:** A timeout or downstream server error can leave the transfer outcome unknown. The circuit breaker stops repeatedly calling an unhealthy Account Service, and the payment is retained as `PENDING_RECONCILIATION` rather than being falsely marked successful. The current reconciliation worker tracks attempts and flags cases for manual review; a ledger lookup is a documented future enhancement.
6. **Asynchronous notification:** Payment events travel through Kafka and are consumed by Notification Service, which persists notification state. Email sending is disabled in this development configuration.
7. **Operations:** Config Server centralizes runtime properties, Eureka provides service discovery, Docker Compose starts the dependencies and applications, and Actuator exposes health and circuit-breaker state.

### Common interview questions

**Why use a circuit breaker?** To stop repeated calls to a dependency that is failing, reduce cascading failures, and allow a controlled recovery probe after the open-state wait duration.

**What are CLOSED, OPEN, and HALF_OPEN?** CLOSED allows calls and records outcomes; OPEN rejects calls immediately; HALF_OPEN permits a small number of trial calls and closes again if they succeed.

**Why is an uncertain payment not marked FAILED?** A timeout can occur after the account transfer commits but before the response reaches Payment Service. Marking it FAILED could mislead the customer and allow a duplicate transfer. The safe state is pending reconciliation.

**How is idempotency implemented?** Payment Service checks the reference ID, then relies on a database unique constraint to protect concurrent requests. A duplicate returns the original payment record.

**Why Kafka for notifications?** It decouples the payment request from notification processing and lets the notification consumer process events independently.

**Why Redis for rate limiting?** Gateway instances share the token-bucket state in Redis, so the configured quota is not isolated to one Gateway process.

**What would you improve for production?** Add ledger-based reconciliation keyed by reference ID, durable outbox/event publication, Kafka replication and monitoring, Eureka/config high availability, TLS, secrets management, distributed tracing, and automated integration/failure tests.
