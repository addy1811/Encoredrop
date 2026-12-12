# EncoreDrop — Architecture

## 1. Problem statement

When a popular concert's tickets go on sale, tens of thousands of users hit the same endpoint in the same second, competing for a few hundred or thousand seats. A naive system either falls over (unbounded concurrent load hitting the database) or oversells seats (two requests both "succeed" in booking the same seat due to a race condition). EncoreDrop is designed specifically to solve both problems, using patterns real ticketing platforms use.

## 2. High-level system diagram

```mermaid
flowchart TB
    subgraph Client
        U[User Browser / React SPA]
    end

    U --> GW[API Gateway<br/>Spring Cloud Gateway]

    GW --> AUTH[Auth Service]
    GW --> WR[Waiting Room Service]
    GW --> INV[Event Inventory Service]
    GW --> ORD[Order Service]
    GW --> PAY[Payment Service]

    subgraph Discovery & Config
        EUR[Eureka Server]
        CFG[Config Server]
    end

    AUTH -.registers.-> EUR
    INV -.registers.-> EUR
    WR -.registers.-> EUR
    ORD -.registers.-> EUR
    PAY -.registers.-> EUR
    GW -.discovers via.-> EUR

    AUTH -.pulls config.-> CFG
    INV -.pulls config.-> CFG
    ORD -.pulls config.-> CFG

    subgraph Data Layer
        PG[(PostgreSQL<br/>one DB per service)]
        RD[(Redis<br/>queue, locks, cache, rate limiter)]
    end

    AUTH --> PG
    INV --> PG
    ORD --> PG
    INV --> RD
    WR --> RD
    GW --> RD

    subgraph Event Backbone
        KFK[[Apache Kafka]]
    end

    INV --> KFK
    ORD --> KFK
    PAY --> KFK
    KFK --> NOTIF[Notification Service]
    KFK --> INV
    KFK --> ORD
```

## 3. The core flow: buying a ticket during a flash drop

This is the sequence that matters most — it's what the waiting room, locks, and saga all exist to protect.

```mermaid
sequenceDiagram
    participant User
    participant Gateway
    participant WaitingRoom as Waiting Room (Redis)
    participant Inventory as Inventory Service
    participant Order as Order Service
    participant Payment as Payment Service
    participant Kafka

    User->>Gateway: GET /api/waiting-room/join?eventId=X
    Gateway->>WaitingRoom: Add user to ZSET queue:X (score = join timestamp)
    WaitingRoom-->>User: { position: 4821, estimatedWaitSec: 96 }

    Note over WaitingRoom: Scheduled job admits a fixed batch<br/>every N seconds (admit-interval-ms)

    WaitingRoom-->>User: WebSocket/poll: "You're admitted" + short-lived admission token (JWT, TTL 120s)

    User->>Gateway: POST /api/seats/{seatId}/hold (with admission token)
    Gateway->>Inventory: forward request
    Inventory->>Inventory: Acquire Redisson distributed lock on seat:{seatId}
    alt Seat available
        Inventory->>Inventory: UPDATE seats SET status=HELD, hold_expires_at=now()+5min
        Inventory-->>User: 200 { holdId, expiresAt }
    else Seat already HELD/SOLD
        Inventory-->>User: 409 Conflict — pick another seat
    end

    User->>Gateway: POST /api/orders (seatId, holdId, idempotencyKey)
    Gateway->>Order: forward request
    Order->>Order: INSERT order (status=PENDING), keyed on idempotencyKey
    Order->>Kafka: publish OrderCreated
    Order-->>User: 202 { orderId, status: AWAITING_PAYMENT }

    Kafka->>Payment: consume OrderCreated
    Payment->>Payment: process mock payment
    alt Payment succeeds
        Payment->>Kafka: publish PaymentCompleted
        Kafka->>Order: consume PaymentCompleted
        Order->>Order: UPDATE order SET status=CONFIRMED
        Order->>Kafka: publish OrderConfirmed
        Kafka->>Inventory: consume OrderConfirmed
        Inventory->>Inventory: UPDATE seat SET status=SOLD
        Kafka->>Notification: consume OrderConfirmed
        Notification-->>User: email/SMS confirmation (simulated)
    else Payment fails
        Payment->>Kafka: publish PaymentFailed
        Kafka->>Order: consume PaymentFailed
        Order->>Order: UPDATE order SET status=COMPENSATED
        Order->>Kafka: publish SeatReleaseRequested
        Kafka->>Inventory: consume SeatReleaseRequested
        Inventory->>Inventory: UPDATE seat SET status=AVAILABLE, held_by_order_id=NULL
    end
```

## 4. Why each piece exists (design rationale)

### 4.1 Waiting room (Redis-backed, the differentiator)
- On join, a user is pushed into a Redis **sorted set** (`ZADD queue:{eventId} <timestamp> <userId>`), which gives O(log N) insert and a stable FIFO-ish ordering for free.
- A `@Scheduled` job on the waiting-room service runs every `admit-interval-ms` and pops the front `admit-batch-size` members off the set (`ZRANGE` + `ZREM`), issuing each a short-lived **admission token** (a JWT with a `seatingWindow` claim).
- Downstream services (Inventory, Order) reject any hold/purchase request that doesn't carry a valid, unexpired admission token. This is what actually protects the database from the initial concurrency spike — by the time a request reaches Postgres, it's already been rate-shaped by the queue.
- This mirrors what Ticketmaster's real "Verified Fan" / queueing system and Shopify's flash-sale queueing do.

### 4.2 Distributed locking for seat holds
- Even after the waiting room, multiple admitted users could still target the *same* seat simultaneously. A **Redisson `RLock`** (backed by Redis, implementing the Redlock-style algorithm) is acquired per `seat:{seatId}` before checking/updating seat status.
- The Postgres `seats.version` column is a second line of defense (optimistic locking via JPA `@Version`) — belt-and-suspenders, and a good interview talking point on its own ("what if the lock itself fails or expires mid-operation?").
- A held seat auto-expires after `seat-hold.ttl-seconds` (default 5 min) via a scheduled sweep, releasing it back to `AVAILABLE` if the order was never completed.

### 4.3 Kafka-driven saga instead of a distributed transaction
- The Order Service acts as a **saga orchestrator**: it never assumes payment succeeded — it waits for an event.
- Each step publishes an event (`OrderCreated`, `PaymentCompleted`/`PaymentFailed`, `OrderConfirmed`, `SeatReleaseRequested`) rather than calling the next service synchronously. This decouples services (Payment can be down without blocking Order from accepting requests) and makes the compensating action (releasing the seat) explicit and auditable.
- Idempotency: the client-supplied `idempotencyKey` on order creation means a retried request (e.g., due to a flaky network) never creates a duplicate order — the DB's `UNIQUE(idempotency_key)` constraint enforces this.

### 4.4 Spring Cloud Gateway + rate limiting
- Single entry point for the frontend — no CORS complexity across nine services, no leaking internal service topology.
- `RequestRateLimiter` filter (Redis token-bucket) is applied specifically to the waiting-room join endpoint, so even the *front door* to the queue can't be hammered past a safe rate.
- Discovery-based routing (`lb://service-name` via Eureka) means services can scale horizontally without gateway config changes.

### 4.5 Database-per-service
- `auth-service`, `event-inventory-service`, and `order-service` each own an exclusive Postgres database. No service ever queries another's tables directly — all cross-service data needs go through Kafka events or REST/Feign calls. This is the standard microservices data-ownership boundary and is worth being able to defend in an interview ("why not one shared DB?").

## 5. Failure scenarios worth being able to explain in an interview

| Scenario | What happens |
|---|---|
| Two users hold the same seat at the same instant | Redisson lock serializes the two hold attempts; the second sees `status=HELD` and gets `409`. |
| User holds a seat, then abandons checkout | Scheduled sweep in Inventory Service expires the hold after TTL, seat returns to `AVAILABLE`. |
| Payment service is temporarily down | Order stays `AWAITING_PAYMENT`; Kafka retains the `OrderCreated` event until a Payment consumer is back online — no data lost. |
| Payment succeeds but the "confirm order" write fails | Kafka consumer offset isn't committed until the DB write succeeds, so the event is reprocessed (this is why order confirmation must be idempotent too — checked via order status transition guards). |
| Waiting room admits a user, they don't act in time | Admission token TTL (120s) expires; a new join is required. Prevents someone from "camping" an admission slot. |
| A seat is deleted/event canceled mid-drop | Out of scope for MVP, called out as a documented limitation — real systems handle this via a `CANCELLED` seat status and a refund saga. |

## 6. Deployment note (optional, not required for the portfolio)

For a live demo link beyond local Docker Compose, the cheapest path is a single AWS free-tier EC2 instance running the same `docker-compose.yml`, with Eureka/Config Server dropped or merged to fit within a t2.micro's 1GB RAM. This isn't necessary for interviews — a recorded demo GIF plus the ability to run it locally on request is standard for portfolio projects at this scale.
