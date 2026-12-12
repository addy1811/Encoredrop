# EncoreDrop — Database Design

EncoreDrop follows **database-per-service**: each service owns its schema exclusively, and no service ever runs a SQL query against another service's tables. Cross-service reads/writes happen only via Kafka events or REST/Feign calls. Redis is shared infrastructure (like Kafka), but each service uses its own key namespace within it.

## 1. PostgreSQL — per-service schemas

### 1.1 `encoredrop_auth` (owned by auth-service)

```mermaid
erDiagram
    USERS {
        uuid id PK
        varchar email UK
        varchar password_hash
        varchar full_name
        varchar role "USER | ORGANIZER | ADMIN"
        timestamptz created_at
        timestamptz updated_at
    }
```

- `role` gates whether a user can create events (`ORGANIZER`) — enforced in Spring Security, not by a foreign key, since events live in a different database.
- `email` is unique and indexed; it's the login identifier and the JWT `sub` claim.

### 1.2 `encoredrop_inventory` (owned by event-inventory-service)

```mermaid
erDiagram
    EVENTS ||--o{ SEATS : has
    EVENTS {
        uuid id PK
        uuid organizer_id "logical FK to auth-service users.id, no DB constraint across services"
        varchar name
        varchar venue
        timestamptz event_time
        timestamptz drop_time "when tickets go on sale"
        varchar status "SCHEDULED | LIVE | SOLD_OUT | CLOSED"
        timestamptz created_at
    }
    SEATS {
        uuid id PK
        uuid event_id FK
        varchar seat_label "e.g. A-12"
        bigint price_cents
        varchar status "AVAILABLE | HELD | SOLD"
        bigint version "optimistic lock"
        uuid held_by_order_id "logical FK to order-service orders.id"
        timestamptz hold_expires_at
    }
```

- `EVENTS.organizer_id` and `SEATS.held_by_order_id` are **logical references only** — they point to IDs owned by other services' databases. This is intentional: a real foreign key can't span databases, and coupling schemas across service boundaries defeats the point of the split. Referential integrity for these is enforced in application code (and, loosely, by the fact that IDs are UUIDs that only ever originate from their owning service).
- `seats.version` is the optimistic-locking column (JPA `@Version`) — a second safety net behind the Redis distributed lock described in the architecture doc. If two threads somehow both pass the Redis lock check (e.g., a lock expired mid-operation under extreme clock skew), the `UPDATE ... WHERE version = ?` will still only let one of them win; the other gets an `OptimisticLockException` and retries against fresh data.
- `(event_id, seat_label)` is unique — no duplicate seat labels within one event.
- `idx_seats_event_status` supports the hot-path query: "give me all AVAILABLE seats for event X."

### 1.3 `encoredrop_order` (owned by order-service)

```mermaid
erDiagram
    ORDERS {
        uuid id PK
        varchar idempotency_key UK
        uuid user_id "logical FK to auth-service"
        uuid event_id "logical FK to inventory-service"
        uuid seat_id "logical FK to inventory-service"
        bigint amount_cents
        varchar status "PENDING|SEAT_HELD|AWAITING_PAYMENT|CONFIRMED|PAYMENT_FAILED|COMPENSATED"
        timestamptz created_at
        timestamptz updated_at
    }
```

- `idempotency_key` is client-generated (e.g., a UUID the frontend creates once per checkout attempt and resends on retry) and is `UNIQUE` — this is what makes "user double-clicks checkout" or "network retry" safe: the second insert attempt fails on the constraint instead of creating a duplicate order.
- `status` is the saga state machine described in the architecture doc; it only ever moves forward or into a terminal compensated state, never backward — this invariant is enforced in the service layer, not the DB, but is worth stating explicitly in an interview.
- No table for line items / multiple seats per order in this MVP — one seat per order keeps the saga simple. Documented as a clear "next step" if asked to extend it.

### 1.4 Payment and notification services

Both are intentionally **stateless / DB-less** in this design:
- `payment-service` doesn't persist transactions — it's a mock gateway that emits `PaymentCompleted`/`PaymentFailed` events. In a real system this would own its own `payments` table (ledger, retries, refunds); left out here to keep the MVP scope focused on the concurrency/saga problem rather than payment-provider integration.
- `notification-service` is a pure Kafka consumer with no persistence — it fires simulated emails/SMS on `OrderConfirmed`. Worth mentioning as a deliberate scope cut, not an oversight, if asked.

## 2. Redis — how it wires the system together

Redis plays three distinct roles here, each in its own key namespace, so it's worth being explicit about which Redis *data structure* backs which feature — this is a common interview follow-up.

```mermaid
flowchart LR
    subgraph Redis
        direction TB
        Z[("ZSET<br/>queue:{eventId}")]
        S[("STRING (JWT)<br/>admission:{userId}:{eventId}")]
        L[("Redisson RLock<br/>lock:seat:{seatId}")]
        C[("STRING/JSON<br/>cache:event:{eventId}")]
        RL[("Sorted-set/bucket<br/>rate-limit:{route}:{clientIp}")]
    end

    WR[Waiting Room Service] -->|ZADD / ZRANGE / ZREM| Z
    WR -->|SETEX| S
    INV[Inventory Service] -->|tryLock / unlock| L
    INV -->|GET/SETEX on read, DEL on write| C
    GW[Gateway] -->|Spring Cloud Gateway RequestRateLimiter| RL
```

| Key pattern | Data structure | Owner | Purpose | TTL |
|---|---|---|---|---|
| `queue:{eventId}` | Sorted Set (ZSET) | waiting-room-service | Holds waiting users, scored by join timestamp for FIFO admission order | None (drained by admission job; cleared when event goes `SOLD_OUT`/`CLOSED`) |
| `admission:{userId}:{eventId}` | String (JWT token) | waiting-room-service | The admitted user's proof-of-admission, checked by Inventory/Order before allowing a hold/purchase | 120s (`admission-token-ttl-seconds`) |
| `lock:seat:{seatId}` | Redisson `RLock` | event-inventory-service | Mutual exclusion around the read-check-write on a single seat's status | Auto-release on unlock; Redisson's watchdog extends it while the holder is alive, capped at a max lease |
| `cache:event:{eventId}` | String (JSON) | event-inventory-service | Read-through cache for event/seat-map details on the (very hot) event landing page, to keep read traffic off Postgres during a drop | 30–60s, invalidated on any seat status change |
| `rate-limit:{route}:{clientIp}` | Token bucket (managed by Spring Cloud Gateway's Redis rate limiter) | gateway | Caps requests per IP to the waiting-room join endpoint specifically | Rolling window, no manual TTL management needed |

### Why Redis instead of just Postgres for these

- **The waiting-room ZSET** needs O(log N) inserts and O(log N) range pops under extreme write concurrency (potentially tens of thousands of joins in seconds) — this is exactly what Postgres row-locking on a single "queue" table would choke on, and exactly what Redis's in-memory sorted set is built for.
- **The seat lock** needs to be fast (sub-millisecond) and short-lived, and needs to work *across service instances* if Inventory Service is scaled horizontally — a JVM-local `synchronized` block wouldn't coordinate across pods; Redis does.
- **The event cache** exists because during a drop, the seat-map read endpoint gets hit far more often than seats actually change state — classic cache-aside pattern, invalidated on write.

### What's deliberately *not* in Redis
Nothing that must survive a restart with zero data loss lives only in Redis. Order and payment state live in Postgres; Redis is used for coordination and ephemeral/derived data only. This is a good default to state explicitly if an interviewer asks "what if Redis goes down mid-drop?" — answer: the waiting room and rate limiter degrade (new joins queue up or the drop pauses), but no order or seat-of-record data is lost, because that's all in Postgres.
