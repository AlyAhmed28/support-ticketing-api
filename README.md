# Customer Support Ticketing API

A REST API for a customer support ticketing system, built with Spring Boot 3 and MySQL.

Customers raise tickets, support agents work the tickets assigned to them, and the system
enforces a status workflow so a ticket can never end up in a state the process does not allow.

---

## Contents

- [What is implemented](#what-is-implemented)
- [Running it](#running-it)
- [Demo accounts](#demo-accounts)
- [API reference](#api-reference)
- [The status workflow](#the-status-workflow)
- [Permissions](#permissions)
- [Architecture](#architecture)
- [Testing](#testing)
- [Design decisions](#design-decisions)
- [What I would do next](#what-i-would-do-next)

---

## What is implemented

Every user story and task from the brief.

### US-001 — As a customer, I want to create a support ticket

| Task | Where |
|------|-------|
| TASK-001 Ticket model | `domain/entity/Ticket.java` |
| TASK-002 Create API | `POST /api/v1/tickets` — `TicketController#createTicket` |
| TASK-003 Category | `domain/enums/TicketCategory.java` |
| TASK-004 Priority | `domain/enums/TicketPriority.java` |
| TASK-005 Validation | Bean Validation on `CreateTicketRequest`, errors shaped by `GlobalExceptionHandler` |

### US-002 — As a support agent, I want to manage tickets assigned to me

| Task | Where |
|------|-------|
| TASK-005 Assign ticket | `PATCH /api/v1/tickets/{id}/assignee` |
| TASK-006 Update status | `PATCH /api/v1/tickets/{id}/status` |
| TASK-007 Update priority | `PATCH /api/v1/tickets/{id}/priority` |
| TASK-008 Add comments | `POST /api/v1/tickets/{id}/comments` |
| TASK-009 Validate permissions | `service/TicketAccessPolicy.java` |

### US-003 — As the system, I want to enforce valid ticket status transitions

| Task | Where |
|------|-------|
| TASK-010 Define allowed transitions | `TicketStatus.ALLOWED_TRANSITIONS` |
| TASK-011 Prevent invalid transitions | `TicketService#updateStatus` → `409 Conflict` |
| TASK-012 Add status history | `domain/entity/TicketStatusHistory.java` |

### Bonus

- **Docker** — `Dockerfile` (multi-stage) and `docker-compose.yml` (API + MySQL).
- **Tests** — unit tests for the workflow and the permission rules, plus integration tests
  covering every endpoint through the real HTTP and security stack.
- **OpenAPI/Swagger** — interactive documentation at `/swagger-ui.html`.

---

## Running it

### Option 0 — Fastest, no database to install

Requires only JDK 17+ and Maven. Starts the full API against an in-memory H2 database in
MySQL compatibility mode:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

Then open **http://localhost:8080/swagger-ui.html** and log in with any of the
[demo accounts](#demo-accounts).

Provided so the project can be reviewed in one command on any machine. MySQL is the database
this application is built and configured for — the two options below use it. Data in the `h2`
profile lives in memory only and is discarded when the process stops; the tables can be browsed
at `/h2-console` while it runs.

### Option 1 — Docker (nothing else to install)

```bash
git clone https://github.com/AlyAhmed28/support-ticketing-api.git
cd support-ticketing-api
docker compose up --build
```

The API is then at **http://localhost:8080**, with Swagger UI at
**http://localhost:8080/swagger-ui.html**.

Compose waits for MySQL's healthcheck to pass before starting the API, so the first run works
without a retry.

To stop, and to remove the database volume as well:

```bash
docker compose down        # stop, keep the data
docker compose down -v     # stop and delete the data
```

### Option 2 — Locally with Maven

**Prerequisites:** JDK 17+, Maven 3.9+, and a MySQL 8 server running on `localhost:3306`.

```bash
git clone https://github.com/AlyAhmed28/support-ticketing-api.git
cd support-ticketing-api

# Adjust if your MySQL credentials differ from root/root
export DB_USERNAME=root
export DB_PASSWORD=root

mvn spring-boot:run
```

The schema is created automatically on first start (`spring.jpa.hibernate.ddl-auto=update`),
and the database itself is created if missing (`createDatabaseIfNotExist=true`).

For verbose SQL logging while developing:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

### Configuration

Every setting has a working default and can be overridden by an environment variable.

| Variable | Default | Purpose |
|----------|---------|---------|
| `DB_HOST` | `localhost` | MySQL host |
| `DB_PORT` | `3306` | MySQL port |
| `DB_NAME` | `support_ticketing` | Database name |
| `DB_USERNAME` | `root` | MySQL user |
| `DB_PASSWORD` | `root` | MySQL password |
| `SERVER_PORT` | `8080` | HTTP port |
| `APP_JWT_SECRET` | dev value | Base64 HMAC secret, ≥ 32 bytes decoded |
| `APP_JWT_EXPIRATION_MILLIS` | `86400000` | Token lifetime (24 h) |
| `APP_SEED_DEMO_DATA` | `true` | Create the demo accounts at startup |

> The JWT secret committed in `application.yml` is a development default and is documented as
> such. In a real deployment it is supplied through `APP_JWT_SECRET` and never stored in the
> repository.

---

## Demo accounts

Created at startup when `APP_SEED_DEMO_DATA=true`. Password for all four: `Password123!`

| Email | Role |
|-------|------|
| `admin@demo.com` | ADMIN |
| `agent@demo.com` | AGENT |
| `agent2@demo.com` | AGENT |
| `customer@demo.com` | CUSTOMER |

---

## API reference

Base path: `/api/v1`. Every endpoint except `/auth/**` requires
`Authorization: Bearer <token>`.

### Authentication

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/auth/register` | Create an account, returns a token |
| `POST` | `/auth/login` | Exchange credentials for a token |

### Tickets

| Method | Path | Description | Who |
|--------|------|-------------|-----|
| `POST` | `/tickets` | Create a ticket | CUSTOMER, ADMIN |
| `GET` | `/tickets` | List tickets visible to you | all |
| `GET` | `/tickets/{id}` | One ticket with comments and history | those with access |
| `PATCH` | `/tickets/{id}/assignee` | Assign to an agent | AGENT (self), ADMIN |
| `PATCH` | `/tickets/{id}/status` | Change status | AGENT (own), ADMIN |
| `PATCH` | `/tickets/{id}/priority` | Change priority | AGENT (own), ADMIN |
| `GET` | `/tickets/{id}/allowed-transitions` | Transitions currently legal | those with access |

`GET /tickets` accepts `?status=`, `?category=`, `?priority=`, `?search=`, `?mineOnly=true`,
plus standard pagination: `?page=0&size=20&sort=createdAt,desc`.

### Comments

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/tickets/{id}/comments` | Add a comment |
| `GET` | `/tickets/{id}/comments` | List the thread, oldest first |

### Walkthrough

```bash
# 1. Log in as the customer
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"customer@demo.com","password":"Password123!"}' | jq -r .token)

# 2. Raise a ticket
curl -X POST http://localhost:8080/api/v1/tickets \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"title":"Cannot reset my password",
       "description":"The reset email never arrives, I have tried three times.",
       "category":"ACCOUNT","priority":"HIGH"}'

# 3. Log in as the agent and claim it
AGENT=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"agent@demo.com","password":"Password123!"}' | jq -r .token)

curl -X PATCH http://localhost:8080/api/v1/tickets/1/assignee \
  -H "Authorization: Bearer $AGENT" -H "Content-Type: application/json" \
  -d '{"agentId":2}'

# 4. Start work
curl -X PATCH http://localhost:8080/api/v1/tickets/1/status \
  -H "Authorization: Bearer $AGENT" -H "Content-Type: application/json" \
  -d '{"status":"IN_PROGRESS","note":"Reproduced the issue"}'

# 5. Try an illegal jump — returns 409 and tells you what is allowed instead
curl -X PATCH http://localhost:8080/api/v1/tickets/1/status \
  -H "Authorization: Bearer $AGENT" -H "Content-Type: application/json" \
  -d '{"status":"OPEN"}'
```

### Error format

Every failure uses one shape, so a client needs one error handler:

```json
{
  "timestamp": "2026-08-26T10:15:30Z",
  "status": 409,
  "error": "Invalid Status Transition",
  "message": "Cannot transition ticket from OPEN to RESOLVED",
  "path": "/api/v1/tickets/1/status",
  "details": {
    "currentStatus": "OPEN",
    "requestedStatus": "RESOLVED",
    "allowedTransitions": ["IN_PROGRESS", "CLOSED"]
  }
}
```

| Status | Meaning |
|--------|---------|
| `400` | Validation failed, malformed JSON, or an unknown enum value |
| `401` | Missing, expired or invalid token; wrong credentials |
| `403` | Authenticated, but not permitted |
| `404` | No such ticket or user |
| `409` | Illegal status transition, or duplicate email |
| `422` | Well-formed but breaks a domain rule (e.g. assigning to a non-agent) |

---

## The status workflow

```
     OPEN ──────────────► IN_PROGRESS ──────────────► RESOLVED
       │                     │    ▲                      │
       │                     │    └──────────────────────┘
       │                     ▼           (not actually fixed)
       └───────────────►  CLOSED  ◄──────────────────────┘
```

| From | May move to |
|------|-------------|
| `OPEN` | `IN_PROGRESS`, `CLOSED` |
| `IN_PROGRESS` | `OPEN`, `RESOLVED`, `CLOSED` |
| `RESOLVED` | `IN_PROGRESS`, `CLOSED` |
| `CLOSED` | *nothing — terminal* |

Anything else is rejected with `409 Conflict`, and the ticket is left untouched.

`CLOSED` is deliberately terminal. A closed ticket is a finished record; if the problem
recurs, a new ticket is raised. That keeps resolution-time reporting honest, which is the
number a support organisation is actually measured on.

Every accepted change appends a row to `ticket_status_history` recording the old status, the
new status, who made the change, when, and an optional note. That table is append-only.

---

## Permissions

| Action | CUSTOMER | AGENT | ADMIN |
|--------|----------|-------|-------|
| Create a ticket | ✅ | ❌ | ✅ |
| View a ticket | own only | assigned, or unassigned | any |
| Comment | own only | assigned only | any |
| Change status | ❌ | assigned, or unassigned (claims it) | any |
| Change priority | ❌ | assigned only | any |
| Assign a ticket | ❌ | to self, if unassigned | to any agent |

Two decisions worth explaining:

- **A customer cannot close their own ticket.** Closure is the event support metrics are built
  on, so it stays with the agent who can confirm the resolution.
- **An agent can see and claim unassigned tickets** but cannot touch a ticket already owned by
  a colleague, and cannot push work onto one.

All of these rules live in one class, `TicketAccessPolicy`, rather than being spread through
the service. That way the answer to "who is allowed to close a ticket?" is in one file, and
adding a new service method is not an opportunity to forget the check.

---

## Architecture

```
com.aly.ticketing
├── controller/     HTTP only: bind, validate, delegate, choose a status code
├── service/        All business rules, transaction boundaries
│   ├── TicketService        the workflow
│   ├── TicketAccessPolicy   every authorization rule (TASK-009)
│   └── TicketMapper         entity → DTO
├── repository/     Spring Data JPA interfaces + Specifications for dynamic filters
├── domain/
│   ├── entity/     JPA entities
│   └── enums/      Role, TicketStatus (with the transition table), Priority, Category
├── dto/            Java records: request and response shapes
├── security/       JWT filter, token service, UserDetails adapter, SecurityConfig
├── exception/      Domain exceptions + @RestControllerAdvice
└── config/         OpenAPI, typed configuration properties, demo seeding
```

The dependency direction is strictly one way: `controller → service → repository → domain`.
Nothing in the service layer imports anything from `controller`, which is what makes the
business rules usable from a future scheduled job or message consumer without dragging HTTP
along with them.

### Database

```
users                    tickets                       ticket_status_history
─────                    ───────                       ─────────────────────
id            ◄────┐     id                       ┌──► id
full_name          ├─────created_by_id  (FK)      │    ticket_id      (FK)
email  (unique)    ├─────assigned_to_id (FK, null)│    old_status  (null on creation)
password (bcrypt)  │     title                    │    new_status
role               │     description              ├────changed_by_id  (FK)
created_at         │     category                 │    note
                   │     priority                 │    changed_at
                   │     status                   │
                   │     created_at               │    comments
                   │     updated_at               │    ────────
                   │                              │    id
                   └──────────────────────────────┴────author_id  (FK)
                                                       ticket_id  (FK)
                                                       body
                                                       created_at
```

Indexes on `tickets.created_by_id`, `tickets.assigned_to_id` and `tickets.status`, because
those are the columns every list query filters on.

---

## Testing

```bash
mvn test          # unit + integration
mvn verify        # the above, plus packaging
```

Integration tests run against in-memory H2 in MySQL compatibility mode, so `mvn test` works on
any machine and in CI with no database server installed.

| Test class | What it covers |
|------------|----------------|
| `TicketStatusTest` | Every legal and illegal transition, terminal-state behaviour, and a structural check that no future status can be added without a transition rule |
| `TicketAccessPolicyTest` | Every cell of the permission table, from both directions |
| `TicketServiceTest` | Workflow logic with mocked repositories, including that a rejected transition writes nothing |
| `TicketApiIntegrationTest` | Every endpoint through the real HTTP layer, security filter chain and database |

The tests assert on behaviour rather than on implementation: that a rejected transition leaves
the stored status unchanged, that a customer cannot read another customer's ticket, that a
password hash never appears in a response.

---

## Design decisions

**The transition table lives on the enum, not in the service.** It cannot be bypassed by a
caller who forgets the check, there is one place to change when the workflow changes, and it is
testable with no Spring context at all.

**DTOs rather than exposing entities.** Binding a request straight to `User` would let a caller
send `{"role":"ADMIN"}` and escalate their own privileges — the mass-assignment bug. Serialising
`User` back would put the BCrypt hash in every response. The DTOs define exactly what crosses
the boundary in each direction.

**Stateless JWT, no sessions.** Every request carries its own proof of identity, so the service
can be scaled horizontally with no shared session store. The user is reloaded from the database
on each request, which costs one indexed lookup and means a revoked role takes effect
immediately rather than when the token expires.

**409 for an illegal transition, not 400.** The request is well-formed — `RESOLVED` is a real
status — but it conflicts with the resource's current state. That is precisely what 409 means,
and the response body includes the transitions that *would* have worked.

**Permission is checked before validity.** An unauthorised caller gets a 403 rather than a 409,
so they learn nothing about the ticket's current state from the error they receive.

**Specifications for dynamic filtering.** A method per filter combination grows
combinatorially; composable `Specification` fragments mean a new optional filter is one method
and one line.

**Hibernate `ddl-auto: update`.** Right for an assessment — clone and run, no manual SQL step.
Wrong for production, where Flyway or Liquibase should own the schema so changes are versioned,
reviewed and reversible. Flagged here rather than left as a silent assumption.

---

## What I would do next

Things I would add before calling this production-ready, in the order I would do them:

1. **Flyway migrations** to replace `ddl-auto: update`.
2. **Refresh tokens and logout**, with a short-lived access token and a revocation list —
   currently a token is valid until it expires.
3. **Optimistic locking** (`@Version` on `Ticket`) so two agents changing the same ticket
   simultaneously cannot silently overwrite each other.
4. **Rate limiting** on `/auth/login` to slow credential-stuffing attempts.
5. **Notifications** when a ticket is assigned or resolved, published as domain events so the
   delivery mechanism stays out of `TicketService`.
6. **SLA tracking** — due dates derived from priority, and a scheduled job that escalates
   tickets that breach them.

---

## Built with

Java 17 · Spring Boot 3.3 · Spring Security 6 · Spring Data JPA / Hibernate 6 · MySQL 8 ·
JJWT 0.12 · springdoc-openapi 2.6 · JUnit 5 · Mockito · AssertJ · H2 · Docker
