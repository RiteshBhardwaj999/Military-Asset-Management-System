# Military Asset Management System (MAMS)

A web application for commanders and logistics staff to track the movement, assignment and expenditure of
critical assets (weapons, vehicles, ammunition, equipment) across multiple bases. It has role-based access
control and a full audit trail.

| Layer    | Tech                                                                                     |
|----------|------------------------------------------------------------------------------------------|
| Frontend | React 19 + Vite 8, React Router 7, plain CSS (responsive, no UI kit)                     |
| Backend  | Java 27, Spring Boot 4.2 (Web MVC, Security, Data JPA, Validation, Actuator)             |
| Auth     | Stateless JWT (HS256) via Spring Security OAuth2 Resource Server, BCrypt password hashing |
| Database | PostgreSQL 17, schema versioned with Flyway                                              |
| Runtime  | Docker multi-stage images, Docker Compose (db + backend + nginx/frontend)                |

See [CHECKLIST.md](CHECKLIST.md) for delivery status and planned next iterations.

---

## 1. Quick start (Docker)

```bash
cp .env.example .env          # set JWT_SECRET, DB password, admin password
docker compose up --build -d
```

| URL                                   | What                                         |
|---------------------------------------|----------------------------------------------|
| http://localhost:3000                 | Web app (Nginx serves React and proxies `/api`) |
| http://localhost:8080/api/...         | Backend API, direct access                   |
| http://localhost:8080/actuator/health | Health probe                                 |

On first start with an empty database the backend creates an `admin` user. When `APP_SEED_DEMO_DATA=true`
it also creates 3 bases, 11 equipment types, 6 base users and about 4 months of movement history.

| Username            | Password        | Role              | Base            |
|---------------------|-----------------|-------------------|-----------------|
| `admin`             | `Admin@123`*    | Admin             | All             |
| `commander.alpha`   | `Commander@123` | Base Commander    | Fort Alpha      |
| `logistics.alpha`   | `Logistics@123` | Logistics Officer | Fort Alpha      |
| `commander.bravo` / `logistics.bravo`     | same as above | | Camp Bravo      |
| `commander.charlie` / `logistics.charlie` | same as above | | Station Charlie |

\* `APP_ADMIN_PASSWORD`. **For a real deployment set `APP_SEED_DEMO_DATA=false`, a strong `APP_ADMIN_PASSWORD`
and a random `JWT_SECRET`, and remove the demo-account buttons from `frontend/src/pages/Login.jsx`.**

Reset everything, including the database: `docker compose down -v`.

## 2. Local development (without Docker for the apps)

```bash
# a throwaway local PostgreSQL (the compose db deliberately exposes no host port)
docker run -d --name mams-dev-db -p 5432:5432 -e POSTGRES_DB=mams -e POSTGRES_USER=mams -e POSTGRES_PASSWORD=mams postgres:17-alpine

# backend (JDK 27); defaults expect postgres at localhost:5432 db/user/password = mams
./mvnw spring-boot:run           # Windows: mvnw.cmd spring-boot:run

# frontend; Vite proxies /api to http://localhost:8080
cd frontend && npm install && npm run dev     # http://localhost:5173
```

Tests: `./mvnw test`. These are integration tests against an in-memory H2 database seeded with the demo data.
They cover login, the RBAC matrix, base scoping, the balance equation, the stock check and audit logging.

---

## 3. Architecture

```
Browser ──► Nginx (frontend container)
              ├── /            → React SPA (static files)
              └── /api/*       → Spring Boot backend :8080
                                   ├── Security filter chain   ← RBAC middleware (JWT → role → URL rules)
                                   ├── AuditRequestFilter      ← API logging middleware
                                   ├── Controllers (@PreAuthorize)  REST endpoints
                                   ├── Services (AccessGuard)       business rules, base scoping, stock checks
                                   └── JPA repositories        → PostgreSQL (Flyway-managed schema)
```

```
src/main/java/.../militaryassetmanagementsystem
├── audit/        AuditService (business events), AuditRequestFilter (API logging middleware)
├── config/       AppProperties, DataSeeder
├── domain/       JPA entities: Base, EquipmentType, AppUser, Purchase, Transfer, Assignment, Expenditure, AuditLog
├── dto/          Request/response records + bean-validation rules
├── exception/    ApiException, GlobalExceptionHandler (RFC 7807 problem+json)
├── repository/   Spring Data repositories
├── security/     SecurityConfig (RBAC rules, JWT), AccessGuard (base scope), JwtService, CurrentUser
├── service/      InventoryService (balance engine), Purchase/Transfer/Assignment/Dashboard/User services
└── web/          REST controllers
src/main/resources/db/migration/V1__init.sql   ← the schema
frontend/src/{pages,components}                ← React app
```

### Why this backend stack

* **Spring Boot 4 on Java 27.** Java 27 was required. Spring Boot is the standard way to build secure REST APIs on
  the JVM. Spring Security provides a tested filter-chain middleware for authentication and RBAC, so none of it is
  hand-rolled. Bean Validation, transaction management and Actuator health probes come built in. Java records keep
  the DTOs short.
* **Stateless JWT.** No server-side sessions, so the API scales horizontally behind any load balancer. The token
  carries `role` and `baseId`, so authorization needs no database lookup per request. Spring's own OAuth2
  resource-server support validates the token, with no third-party JWT library.
* **Layered design.** Controllers handle HTTP, services hold the business rules and the transactions, and
  repositories handle persistence. RBAC is enforced in three layers: URL rules in the filter chain, `@PreAuthorize`
  on controllers, and base-scope checks in services.

### Why PostgreSQL (relational) rather than NoSQL

This domain is ledger-like and every requirement depends on relationships and exact sums:

* **Integrity.** Foreign keys stop a transfer from pointing at a base that doesn't exist. CHECK constraints reject
  zero or negative quantities, a transfer whose source and destination are the same base, a non-admin user with
  no base, and a return dated before its assignment. The database enforces these even if the application has a bug.
* **ACID transactions.** A transfer must not oversell stock. The service locks the source base row
  (`SELECT … FOR UPDATE`), checks available stock and inserts the movement in one transaction. Two concurrent
  requests therefore cannot both spend the same rifles.
* **Aggregation.** Opening and closing balances and net movement are `SUM … GROUP BY` queries over indexed
  `(base_id, equipment_type_id, date)` columns, which is what SQL is built for.
* **Auditability.** Movements are immutable rows. Balances are **derived** from them rather than stored as mutable
  counters, so any figure on the dashboard can be traced back to dated source records.
* **Flyway** versions the schema in SQL. Hibernate runs with `ddl-auto=validate` and checks that the entities match
  the migration at startup, but never changes the schema itself.

---

## 4. Data model

```
bases ─┬─< users (role, base_id; null for ADMIN)
       ├─< purchases      (base, equipment_type, quantity, unit_cost, supplier, purchase_date)
       ├─< transfers      (from_base, to_base, equipment_type, quantity, transfer_date, created_at)
       ├─< assignments    (base, equipment_type, quantity, personnel, assigned_date, status, returned_date)
       └─< expenditures   (base, equipment_type, quantity, expended_date, reason)
equipment_types (name, category WEAPON|VEHICLE|AMMUNITION|EQUIPMENT, unit) ─< all movement tables
audit_logs (append-only: who, role, action, entity, http method/path/status, ip, duration, JSON details)
```

Every movement row also records `created_by` (the user) and `created_at` (the server timestamp).

### How balances are calculated

For a base (or all bases), an equipment type (or all types) and a period `[start, end]`:

```
stock effect of each record:  +purchase  +transfer in  −transfer out  −assigned  +returned  −expended

Opening balance = sum of all effects dated before `start`
Net movement    = Purchases + Transfer In − Transfer Out            (within the period)
Closing balance = Opening + Net movement − Assigned + Returned − Expended
```

* **Assigned:** items issued to personnel leave the base's available pool. Marking them returned brings them back.
* **Expended:** items consumed or written off leave the pool permanently.
* With "All bases" selected, inter-base transfers cancel out (Transfer In = Transfer Out), as they should.
* `GET /api/stock` returns the current available quantity. The UI shows it next to the transfer, assignment and
  expenditure forms, and the backend refuses any operation that would take it below zero (HTTP 409).

---

## 5. Role-based access control

| Module                         | Admin | Base Commander | Logistics Officer |
|--------------------------------|:-----:|:--------------:|:-----------------:|
| Dashboard (+ net-movement pop-up) | ✅ all bases | ✅ own base | ❌ |
| Purchases (view / record)      | ✅    | ✅ own base     | ✅ own base        |
| Transfers (view / create)      | ✅    | ✅ own base¹    | ✅ own base¹       |
| Assignments & Expenditures     | ✅    | ✅ own base     | ❌                 |
| Users, Audit log               | ✅    | ❌              | ❌                 |
| Bases / equipment types        | read + create | read    | read              |

¹ Non-admins can create transfers **out of** their own base to any other base, and can see transfers into or out
of their base.

The rules are enforced in `SecurityConfig` (URL → role), by `@PreAuthorize` on each controller, and by
`AccessGuard` in the services (base scope). A Base Commander who asks for another base's data gets `403`, not an
empty list. The frontend hides navigation a role can't use, but the backend is the real gate.

## 6. Audit logging

* **Business events.** `PURCHASE_CREATED`, `TRANSFER_CREATED`, `ASSET_ASSIGNED`, `ASSET_RETURNED`,
  `ASSET_EXPENDED`, `USER_CREATED`, `USER_(DE)ACTIVATED`, `BASE_CREATED`, `EQUIPMENT_TYPE_CREATED`,
  `LOGIN_SUCCESS` and `LOGIN_FAILED` are written **in the same transaction** as the change, with JSON details. An
  event exists if and only if the change was committed.
* **API requests.** `AuditRequestFilter` sits in the security chain. It persists every POST/PUT/PATCH/DELETE and
  every 401/403 (`API_REQUEST`, `API_FORBIDDEN`, `API_UNAUTHORIZED`) with user, role, path, status, IP and duration,
  in its own transaction, so failed and denied attempts are kept too. All API calls also go to the application log
  (`API` / `AUDIT` loggers → stdout → container logs).
* Admins can browse and filter the trail on the **Audit Log** page (`GET /api/audit-logs`).

## 7. REST API

All endpoints except login and health need `Authorization: Bearer <token>`. Errors use
`application/problem+json` (`{status, title, detail, errors?}`). List endpoints accept ISO dates
(`startDate`, `endDate`, inclusive) and optional `baseId` and `equipmentTypeId`.

| Method | Path | Roles | Description |
|---|---|---|---|
| POST | `/api/auth/login` | public | `{username, password}` → `{token, expiresAt, user}` |
| GET  | `/api/auth/me` | any | Current user |
| GET  | `/api/dashboard/summary` | A, BC | Totals + per-equipment breakdown |
| GET  | `/api/dashboard/net-movement` | A, BC | Purchases / transfers in / transfers out behind Net Movement |
| GET/POST | `/api/purchases` | A, BC, LO | History / record purchase |
| GET/POST | `/api/transfers` | A, BC, LO | History (`direction=ALL\|IN\|OUT`) / create transfer |
| GET/POST | `/api/assignments` | A, BC | Register (`status=ACTIVE\|RETURNED`) / assign to personnel |
| POST | `/api/assignments/{id}/return` | A, BC | `{returnedDate}` |
| GET/POST | `/api/expenditures` | A, BC | Log / record expenditure |
| GET  | `/api/stock?baseId&equipmentTypeId` | any (own base) | Currently available quantity |
| GET  | `/api/bases`, `/api/equipment-types` | any | Reference data (POST: admin) |
| GET/POST | `/api/users`, PATCH `/api/users/{id}/status` | A | User management |
| GET  | `/api/audit-logs?username&action&limit` | A | Audit trail |

Example:

```bash
TOKEN=$(curl -s localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"Admin@123"}' | jq -r .token)
curl -s "localhost:8080/api/dashboard/summary?startDate=2026-12-01&endDate=2026-12-21" -H "Authorization: Bearer $TOKEN"
```

## 8. Configuration

All settings come from environment variables. See `.env.example`.

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | `jdbc:postgresql://localhost:5432/mams`, `mams`, `mams` | Database |
| `JWT_SECRET` | insecure dev value | HS256 key, **≥ 32 chars, set in production** |
| `JWT_EXPIRATION_MINUTES` | `480` | Token lifetime |
| `APP_ADMIN_PASSWORD` | `Admin@123` | Bootstrap admin password (empty DB only) |
| `APP_SEED_DEMO_DATA` | `true` | Seed demo data on an empty DB |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://localhost:3000` | Only needed if the SPA calls the API cross-origin |
| `PORT` | `8080` | Backend port |
| `BACKEND_URL` (frontend container) | `http://backend:8080` | Where Nginx proxies `/api` |
| `VITE_API_BASE_URL` (frontend build arg) | empty | Set only if the SPA is hosted on a different origin than the API |

## 9. Deploying

The two images are independent and configured only through environment variables:

* **Single VM:** copy the repo, create `.env`, run `docker compose up -d --build`, and put a TLS-terminating
  proxy (Caddy, Traefik, or a cloud load balancer) in front of port 3000.
* **Managed platforms** (Render, Railway, Fly.io, AWS ECS, Azure Container Apps, …): use a managed PostgreSQL. Deploy
  the root `Dockerfile` as the API service, with `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` and `JWT_SECRET` set.
  Deploy `frontend/Dockerfile` as the web service, with `BACKEND_URL=https://<api-host>`. The backend honours
  `PORT` and the frontend image honours `PORT` as well.
* Health check path for the backend: `/actuator/health`.
