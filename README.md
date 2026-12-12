# EncoreDrop

A high-concurrency **concert ticket flash-drop platform** — the "Ticketmaster problem," built as a Java microservices portfolio project. Simulates thousands of concurrent users competing for limited seat inventory the instant tickets go on sale, using a virtual waiting room, distributed locking, and a Kafka-driven saga for order fulfillment.

See `docs/ARCHITECTURE.md` and `docs/DATABASE_DESIGN.md` for the full design.

## Stack (verified against live release notes/registries, not memory)

Every version below is the actual current release as of writing — checked against Spring's own release blog, Maven Central/Cloudsmith listings, and Docker Hub tag listings, not recalled from training data. This is the "no EOL surprises" stack: nothing here is on a dead branch.

| Layer | Choice | Version | Why this exact version |
|---|---|---|---|
| Language | Java | **25 (LTS)** | Current LTS (Sept 2025 release); Java 21's free updates end this month (Sept 2026) |
| Framework | Spring Boot | **4.1.1** | Current stable line; 3.x reached OSS end-of-life June 30, 2026 |
| Microservices | Spring Cloud | **2025.1.2 ("Oakwood")** | The release train that added Spring Boot 4.1.0 compatibility |
| Security | Spring Security | via Spring Boot 4.1.1 BOM | Now on the Spring Security 7 line (ships with Boot 4.x) |
| Database | PostgreSQL | **18.6** | Current stable major (19 is still in beta) |
| Cache/Coordination | Redis | **8.6** | Current stable line |
| Distributed locks | Redisson | **4.6.1** | Redisson's 4.x line specifically targets Spring Boot 4.x — the 3.x line is for Boot 3.x and would silently mismatch here |
| Messaging | Apache Kafka | **4.1.2** (KRaft-only) | Kafka 4.x dropped Zookeeper mode entirely — this project was already KRaft-only, so no change needed there |
| Containerization | Docker / Docker Compose | latest | Compose V2 (`docker compose`, no hyphen) |
| Frontend | React | **19** | |
| | Node.js | **24 LTS** | Active LTS; 22 is now Maintenance LTS only |
| Testing | Testcontainers | **1.21.3** | |
| CI/CD | GitHub Actions | Java 25 / Node 24 runners | |

### What changed from a "job-posting stack" and why

Your original ask matched what's *most common in job postings* (Java 21, Spring Boot 3.x) — that's a completely reasonable thing to target for interviews, since it's what most companies actually run. But you specifically said you want to avoid an EOL trap down the road, so this version prioritizes **currently-supported, longest-runway** releases instead. The tradeoff to know about:

- **Spring Boot 4.x is a major version jump from 3.x** — it moved to Spring Framework 7, and while most of the day-to-day APIs you'll touch (controllers, JPA, security config) are unchanged, some artifact names changed. The one that affects this repo: Spring Cloud Gateway's starter is now `spring-cloud-starter-gateway-server-webflux` (was `spring-cloud-starter-gateway`), and its config properties moved from `spring.cloud.gateway.*` to `spring.cloud.gateway.server.webflux.*`. Both are already updated in this repo's `gateway/pom.xml` and `gateway/src/main/resources/application.yml`.
- **If an interviewer specifically expects Spring Boot 3.x code** (some companies' codebases are still on it, and they may ask questions assuming 3.x package/property names), it's worth knowing the differences exist — but functionally this is the same project, same patterns, same talking points about the saga/waiting-room/locking design.
- **Redisson has two active major lines right now** — 3.x for Spring Boot 3.x, 4.x for Spring Boot 4.x. This is a common trap: pulling the wrong major version compiles fine but can misbehave at runtime. This repo is on 4.6.1, correctly paired with Boot 4.1.1.

## Prerequisites

1. **Docker Desktop** (includes Compose V2) — https://www.docker.com/products/docker-desktop/
2. **JDK 25** — use [Eclipse Temurin 25](https://adoptium.net/temurin/releases/?version=25)
3. **Maven 3.9+** — https://maven.apache.org/download.cgi
4. **Node.js 24 LTS** — https://nodejs.org/en/download (only needed for local `npm run dev`; Docker handles it otherwise)
5. **Git**

Verify:
```bash
docker --version
docker compose version
java -version        # should print 25.x
mvn -version
node -v               # should print v24.x
```

## Step 1 — Generate the Maven wrapper (recommended)

```bash
mvn -N wrapper:wrapper -Dmaven=3.9.9
```
Run this once at the repo root. Commit the generated `mvnw`, `mvnw.cmd`, and `.mvn/` folder.

## Step 2 — Environment variables

```bash
cp .env.example .env
```
Edit `.env` and set a real `JWT_SECRET` (at least 256 bits / 32+ random characters). Never commit `.env`.

## Step 3 — Bring up infrastructure only (first run, recommended)

```bash
docker compose up -d postgres redis kafka
docker compose ps        # wait until postgres/redis/kafka show "healthy"
```

- **Postgres** on `localhost:5432` (creates `encoredrop_auth`, `encoredrop_inventory`, `encoredrop_order` automatically via `infra/postgres/init/01-create-databases.sql`)
- **Redis** on `localhost:6379`, browsable via RedisInsight at `http://localhost:5540`
- **Kafka** on `localhost:9092` (internal) / `localhost:29092` (host access), browsable via Kafka UI at `http://localhost:8090`

## Step 4 — Build and run everything

```bash
docker compose up --build
```

First build downloads Java 25 base images and Maven dependencies, so it'll take a few minutes. Subsequent builds are cached.

| Service | Port |
|---|---|
| Eureka (service registry) | http://localhost:8761 |
| Config Server | http://localhost:8888 |
| API Gateway (single entry point) | http://localhost:8080 |
| Auth Service | http://localhost:8081 |
| Event Inventory Service | http://localhost:8082 |
| Waiting Room Service | http://localhost:8083 |
| Order Service | http://localhost:8084 |
| Payment Service | http://localhost:8085 |
| Notification Service | http://localhost:8086 |
| Frontend (React) | http://localhost:5173 |

## Running a single service locally (faster dev loop)

```bash
cd event-inventory-service
mvn spring-boot:run
```
It registers with the Eureka container and pulls config from the Config Server container automatically.

## Running tests (Testcontainers)

```bash
mvn -pl event-inventory-service -am clean verify
```
Needs Docker running, nothing else — Testcontainers spins up real Postgres/Kafka containers per test run.

## Frontend local dev

```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```
Runs on `http://localhost:5173` with hot reload, pointing at the Gateway on `:8080`.

## Tearing down

```bash
docker compose down          # stop containers, keep volumes (data persists)
docker compose down -v       # stop containers AND wipe Postgres/Kafka volumes
```

## Staying current going forward

Even "fully current as of today" drifts — that's just software. To keep this project off an EOL cliff long-term:
- Spring Boot 4.1.x and Spring Cloud 2025.1.x both post patch releases roughly monthly; check `spring.io/blog` before a big demo.
- Java 25 LTS is supported through ~2033 — no urgency there for years.
- Kafka 4.x, Redis 8.x, and Postgres 18.x are all early in their support windows as of this writing.
- The one dependency worth rechecking periodically is Redisson (moves fast) — confirm you're still on its 4.x line, matched to whatever Spring Boot major you're running.

## Cost

Everything above runs entirely on your machine at **zero cost**. No cloud account, API key, or paid service is required to build, run, or demo this project. See the deployment notes in `docs/ARCHITECTURE.md` if you later want a live public link.
