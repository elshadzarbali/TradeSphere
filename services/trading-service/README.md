# 📈 TradeSphere - Trading Service

This module is the core order execution and portfolio management microservice of the **TradeSphere** ecosystem. It orchestrates synchronous `BUY` and `SELL` spot orders, maintains user asset positions with high-precision weighted average cost basis (`DECIMAL(38, 18)`), coordinates atomic fund settlements with `wallet-service`, and publishes post-commit domain events.

---

## 🏗️ Architecture & Request Flow

The service enforces strict transactional boundaries and database isolation:
* **Thin Controller Layer:** `TradingController` validates incoming payloads (`@Valid`) and delegates order orchestration to `TradingService`.
* **Programmatic Transaction Management (`TransactionTemplate`):** Database transactions are opened **only** for local state transitions (`PENDING` creation and post-settlement `FILLED` + `Position` updates), never held open across blocking HTTP calls to `wallet-service` (preventing HikariCP connection pool exhaustion).
* **Database-per-Service:** Connects to an isolated **PostgreSQL 18** instance (`tradesphere_trading` on port `5433`) managed exclusively via **Liquibase** YAML migrations (`ddl-auto: validate`, `open-in-view: false`).

```mermaid
sequenceDiagram
    autonumber
    participant Client as 📱 Client / API Gateway (8080)
    participant Ctrl as 🎯 TradingController (8082)
    participant Svc as 🧠 TradingService
    participant DB as 🐘 PostgreSQL 18 (trading_db)
    participant Wallet as 💼 Wallet Service (8081)
    participant Event as ⚡ OrderEventListener (Async)

    Client->>Ctrl: POST /api/v1/trades/orders (BUY)
    activate Ctrl
    Ctrl->>Svc: placeOrder(request)
    activate Svc

    Svc->>DB: INSERT trade_orders (status = PENDING)
    Svc->>Wallet: POST /api/v1/wallets/{userId}/withdraw (ref: TRADE-{orderId})

    alt Definite Rejection (4xx - WalletPaymentFailedException)
        Wallet-->>Svc: 400 / 404 / 422 (RFC 9457 ProblemDetail)
        Svc->>DB: UPDATE trade_orders SET status = REJECTED
        Svc-->>Client: 402 Payment Required (TRADING_003)
    else Ambiguous Failure (5xx / 408 / Timeout)
        Wallet-->>Svc: 503 / SocketTimeout (DownstreamServiceUnavailableException)
        Note over Svc,DB: Order stays PENDING (No auto-refund to prevent double-spend)
        Svc-->>Client: 503 Service Unavailable (TRADING_503)
    else Wallet Confirmed (200 OK)
        Wallet-->>Svc: 200 OK (Funds Debited)
        Svc->>DB: BEGIN TX -> UPSERT positions + UPDATE status = FILLED
        Svc->>Event: publishEvent(OrderExecutedEvent)
        Svc->>DB: COMMIT TX
        Event-->>Event: @TransactionalEventListener(AFTER_COMMIT) on tradingEventExecutor
        Svc-->>Client: 201 Created (TradeOrderResponse)
    end
    deactivate Svc
    deactivate Ctrl
```

---

## 🧠 Key Engineering Decisions

### 1. Failure-Mode-Aware Saga Compensation
Distributed fund movements between `trading-service` and `wallet-service` distinguish between two failure classes:
* **Definite Business Rejections (`4xx`):** `WalletErrorDecoder` maps `4xx` responses (e.g., `WALLET_003` Insufficient Funds, `WALLET_001` Wallet Not Found) to `WalletPaymentFailedException`. Since `wallet-service` guaranteed no balance mutation occurred, `TradingService` immediately transitions the order to `REJECTED`.
* **Ambiguous Network / Server Failures (`5xx`, `408`, Socket/Read Timeouts):** Mapped to `DownstreamServiceUnavailableException`. Because the downstream commit state is unknown, the order intentionally remains **`PENDING`** rather than triggering an automatic refund—preventing false reversals or double-crediting until verified by a reconciliation sweeper using `TRADE-{orderId}`.
* **Post-Debit Local Settlement Failure:** If `wallet-service` confirms (`200 OK`) but local PostgreSQL persistence fails, `TradingService` executes a compensating transaction (`deposit` for failed `BUY`, `withdraw` for failed `SELL`) with reference ID `REFUND-{orderId}` before marking the order `REJECTED`.

### 2. Timeout Hierarchy Protection
Timeouts are strictly layered from outer edge to inner database queries so downstream failures fail deterministically before upstream proxies drop connections:
* **API Gateway (`api-gateway.yml`):** `connect-timeout: 2000ms`, `response-timeout: 15s`
* **Downstream HTTP Clients (`OpenFeign` & `RestClient`):** `connect-timeout: 2000ms`, `read-timeout: 5000ms`
* **PostgreSQL / HikariCP (`trading-service.yml`):** `connection-timeout: 1500ms`, `statement_timeout=2500ms`, `lock_timeout=1500ms`

### 3. Multi-Client Synchronous Communication Reference
Production traffic executes through **Spring Cloud OpenFeign** (`WalletClient` + `WalletErrorDecoder`). Alongside it, `client.wallet.alternative` provides production-grade reference implementations for **Spring Framework 6.1+ fluent `RestClient`** (`WalletRestClient`) and **Spring 6 declarative `@HttpExchange`** (`WalletHttpExchangeClient`), both backed by a shared RFC 9457 `WalletClientErrorHandler` and `JdkClientHttpRequestFactory`.

### 4. Post-Commit Asynchronous Domain Events
Upon filling an order, `TradingService` publishes `OrderExecutedEvent` via `ApplicationEventPublisher`. `OrderEventListener` processes audit logging and downstream side-effect hooks asynchronously on a dedicated bounded thread pool (`tradingEventExecutor`) **only after** the database transaction commits (`TransactionPhase.AFTER_COMMIT`), preventing phantom events on transaction rollbacks.

### 5. Financial Precision & Optimistic Concurrency
* **Monetary & Asset Quantities:** Stored as `DECIMAL(38, 18)` in PostgreSQL and calculated with `BigDecimal` (`RoundingMode.HALF_UP`, scale `18`) to support both fractional equities and high-precision crypto assets.
* **Optimistic Locking:** Both `TradeOrder` and `Position` inherit `@Version` (`bigint`) from `BaseEntity` to prevent lost updates during concurrent order executions.

---

## 🔌 REST API Endpoints

Base Path: `/api/v1/trades` (Routed via API Gateway at `http://localhost:8080/api/v1/trades`)

| HTTP Method | Endpoint | Description | Success Status | Error Codes |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/trades/orders` | Places and executes a `BUY` or `SELL` order | `201 Created` | `400`, `402` (`TRADING_003`), `404` (`TRADING_001`), `422` (`TRADING_002`), `503` (`TRADING_503`) |
| `GET` | `/api/v1/trades/orders/{orderId}` | Retrieves trade order details by UUID | `200 OK` | `404` (`TRADING_005`) |
| `GET` | `/api/v1/trades/users/{userId}/orders` | Lists trade order history for a user (newest first) | `200 OK` | `400` |
| `GET` | `/api/v1/trades/users/{userId}/positions` | Lists portfolio positions (`?activeOnly=true` by default) | `200 OK` | `400` |
| `GET` | `/api/v1/trades/users/{userId}/positions/{symbol}` | Retrieves a specific asset position for a user | `200 OK` | `404` (`TRADING_001`) |

### Sample `POST /api/v1/trades/orders` Payload
```json
{
  "userId": "user-123",
  "symbol": "NVDA",
  "side": "BUY",
  "quantity": 2.500000000000000000,
  "price": 140.000000000000000000
}
```

---

## 🚀 How to Run & Verify

### 1. Prerequisites (Strict Startup Order)
1. **PostgreSQL 18 Containers (Wallet & Trading DBs):**
   ```bash
   docker compose up -d postgres-wallet postgres-trading
   ```
2. **Discovery Server (`infrastructure/discovery-server`)** — Port `8761`
3. **Config Server (`infrastructure/config-server`)** — Port `8888`
4. **API Gateway (`infrastructure/api-gateway`)** — Port `8080`
5. **Wallet Service (`services/wallet-service`)** — Port `8081`
6. **Trading Service (`services/trading-service`)** — Port `8082`

### 2. Verification & Interactive Documentation URLs
* **Swagger UI (Interactive API Docs):** `http://localhost:8082/swagger-ui.html`
* **OpenAPI 3.0 JSON Schema:** `http://localhost:8082/v3/api-docs`
* **Actuator Health Check (DB & Eureka Status):** `http://localhost:8082/actuator/health`
* **Via API Gateway:** `http://localhost:8080/api/v1/trades/orders`

---

## ⚙️ Tech Stack
* **Java 21 & Spring Boot 3.5.16**
* **Spring Cloud (`2025.0.3` - Config Client, Netflix Eureka Client, OpenFeign, LoadBalancer)**
* **Spring Data JPA (Hibernate) & Liquibase (YAML Migrations)**
* **PostgreSQL 18 (`postgres:18-alpine` on port `5433`)**
* **MapStruct `1.6.3` & Lombok**
* **SpringDoc OpenAPI `2.10.0` (Swagger UI)**

---

## 📌 Future Enhancements & Backlog (Trading Service)

- [ ] **Self-Healing Order Reconciliation Sweeper:** Implement a scheduled `@SchedulerLock` (ShedLock) background job querying `wallet-service` by `TRADE-{orderId}` to resolve stuck `PENDING` orders caused by ambiguous network timeouts.
- [ ] **Idempotency-Key Support:** Enforce client-supplied `Idempotency-Key` headers on `POST /api/v1/trades/orders` to guarantee safe retries across network boundaries.
- [ ] **Security & Ownership Enforcement (BOLA/IDOR):** Propagate authenticated `X-User-Id` from API Gateway (Spring Security + JWT), migrate user routes to `/me`, and scope order lookups by `(orderId, userId)`.
- [ ] **Paginated Order History:** Add Spring Data `Pageable` support to `GET /api/v1/trades/users/{userId}/orders`.
- [ ] **Resilience & Distributed Observability:** Integrate Resilience4j (Circuit Breaker, Bulkhead), OpenTelemetry distributed tracing, and Prometheus/Grafana metrics.
- [ ] **Automated Testing Suite:** Add unit tests (JUnit 5, Mockito, AssertJ) for `TradingService` weighted average cost & Saga compensation flows, plus integration tests using **Testcontainers** (`postgres:18-alpine`) and **WireMock**.