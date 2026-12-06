# Atlas Assist – Payment Investigation & Support Microservice

A Spring Boot REST API for investigating customer payment issues and managing support cases in a multi-tenant environment.

Built as part of the Back-End Engineer technical assessment for **d.light Ltd**.

---

## 1. Overview

Atlas Assist provides a backend service that enables support agents to:

- Retrieve customer account information.
- Investigate payment transactions through a deterministic mock payment provider.
- Determine whether a payment issue requires a support case.
- Create support cases.
- Retrieve individual support cases and browse paginated case records.
- Receive notifications when support cases are successfully created.

The application implements tenant isolation to ensure that agents can only access data belonging to their assigned tenant.

It also supports idempotent support-case creation to prevent duplicate cases when clients retry requests.

## 2. Technology Stack

| Technology | Purpose |
|---|---|
| Java 21 | Programming language |
| Spring Boot 3.5 | Application framework |
| Spring Web | REST API development |
| Spring Security | Bearer-token authentication |
| Spring Data JPA | Database persistence |
| Hibernate | ORM |
| PostgreSQL 17 | Relational database |
| Flyway | Database schema migrations |
| Jakarta Validation | Request validation |
| Maven | Dependency management and builds |
| JUnit 5 | Automated testing |
| Mockito | Mocking and unit testing |
| Testcontainers | PostgreSQL integration testing |
| Docker | Application containerization |
| Docker Compose | Local application orchestration |
| Springdoc OpenAPI | API documentation |

## 3. Architecture

The application follows a layered architecture with a modular package structure.

```text
com.dlight.atlasassist
│
├── config/
│   ├── security/
│   ├── OpenApiConfig.java
│   └── RequestIdFilter.java
│
├── account/
│   ├── controller/
│   ├── service/
│   ├── repository/
│   ├── entity/
│   └── dto/
│
├── investigation/
│   ├── controller/
│   ├── service/
│   ├── repository/
│   ├── entity/
│   ├── dto/
│   └── enums/
│
├── supportcase/
│   ├── controller/
│   ├── service/
│   ├── policy/
│   ├── repository/
│   ├── entity/
│   ├── dto/
│   └── enums/
│
├── paymentprovider/
│
├── notification/
│
├── common/
│   └── events/
│
├── exception/
│   ├── GlobalExceptionHandler.java
│   └── ApiErrorResponse.java
│
└── AtlasAssistApplication.java
```

### Architectural responsibilities

- **Controllers:** Handle HTTP requests, validate input, and return HTTP responses.
- **Services:** Implement business rules and coordinate application operations.
- **Repositories:** Handle database access through Spring Data JPA.
- **Entities:** Represent persisted domain data.
- **DTOs:** Define API request and response contracts.
- **Security:** Authenticate agents and establish their tenant identity.
- **Payment provider:** Simulate external payment-provider responses.
- **Notification:** Handle support-case creation notifications.
- **Exception handling:** Provide consistent API error responses.

The application is deployed as a single Spring Boot service with logically separated modules.

## 4. Prerequisites

To run the application locally, install:

- Java 21 or later.
- Docker and Docker Compose.
- Git.

Maven is included through the Maven wrapper, so a separate Maven installation is not required.

## 5. Running the Application

### Option A: Docker Compose (Recommended)

Clone the repository:

```bash
git clone https://github.com/johntarus/atlas-assist.git
cd atlas-assist
```

Start the application and PostgreSQL:

```bash
docker compose up --build
```

Docker Compose starts:

- PostgreSQL 17.
- The Atlas Assist Spring Boot API.

The application waits for PostgreSQL to become healthy before starting.

Flyway automatically executes pending database migrations when the application starts.

The API will be available at:

```text
http://localhost:8080
```

Swagger UI:

```text
http://localhost:8080/swagger-ui/index.html
```

To stop the application:

```bash
docker compose down
```

To stop the application and remove the PostgreSQL volume:

```bash
docker compose down -v
```

**Warning:** The second command permanently deletes the local PostgreSQL data stored in the Compose volume.

### Option B: Run the application locally

Start PostgreSQL:

```bash
docker compose up -d postgres
```

Run the Spring Boot application:

```bash
./mvnw spring-boot:run
```

Flyway automatically applies pending migrations.

The API will be available at:

```text
http://localhost:8080
```

### Sample data

On startup, Flyway loads fictional demo accounts from `src/main/resources/db/seed/R__seed_demo_accounts.sql`. No real customer data is used.

| Account | Tenant | Customer | Token to use | Mock payment references |
|---|---|---|---|---|
| `ACC-001` | TENANT_A | Demo Customer One | `tenant-a-demo-token` | `PAY-APPLIED-TOKEN-001`, `PAY-APPLIED-NO-TOKEN-001`, `PAY-PENDING-001`, `PAY-REVERSED-001` |
| `ACC-002` | TENANT_B | Demo Customer Two | `tenant-b-demo-token` | `PAY-APPLIED-TOKEN-002`, `PAY-PENDING-002`, `PAY-REVERSED-002` |

The seed is a repeatable Flyway migration with `ON CONFLICT DO NOTHING`, so restarts are safe. Integration tests load only `db/migration` and create their own fixtures.

### Quick demo

```bash
TOKEN_A="Authorization: Bearer tenant-a-demo-token"

# 1. Find the account
curl -s http://localhost:8080/api/accounts/ACC-001 -H "$TOKEN_A"

# 2. Investigate a reversed payment (eligible for a support case); note the returned "id"
curl -s -X POST http://localhost:8080/api/payment-investigations \
  -H "$TOKEN_A" -H "Content-Type: application/json" \
  -d '{"accountNumber": "ACC-001", "paymentReference": "PAY-REVERSED-001"}'

# 3. Create a case from that investigation (run twice: 201, then 200 with the same case)
curl -s -X POST http://localhost:8080/api/support-cases \
  -H "$TOKEN_A" -H "Content-Type: application/json" \
  -d '{"investigationId": "<id from step 2>", "idempotencyKey": "demo-001", "description": "Reversed payment review"}'

# 4. Tenant isolation: tenant B cannot see tenant A's account (404)
curl -s http://localhost:8080/api/accounts/ACC-001 -H "Authorization: Bearer tenant-b-demo-token"
```

## 6. Authentication and Tenant Isolation

The API uses predefined bearer tokens to authenticate support agents.

Each token is associated with a specific tenant and agent identity.

### Demo credentials

| Tenant | Agent ID | Bearer Token |
|---|---|---|
| TENANT_A | agent-a | tenant-a-demo-token |
| TENANT_B | agent-b | tenant-b-demo-token |

These credentials are intended for local development and demonstration only.

### Authenticating requests

Include the bearer token in the HTTP Authorization header:

```http
Authorization: Bearer tenant-a-demo-token
```

For example:

```bash
curl -X GET http://localhost:8080/api/accounts/ACC-001 \
  -H "Authorization: Bearer tenant-a-demo-token"
```

### Tenant isolation

Tenant identity is derived exclusively from the authenticated principal.

Clients cannot select or override their tenant through request bodies or query parameters.

All account, investigation, and support-case operations are scoped by the authenticated tenant.

Database constraints and tenant-scoped repository queries provide additional protection against cross-tenant data access.

Requests for resources belonging to another tenant return `404 Not Found` to avoid exposing their existence.

### Environment configuration

The demo tokens can be overridden through environment variables:

```text
TENANT_A_TOKEN
TENANT_B_TOKEN
```

For production deployments, credentials should be managed through a secure secrets-management solution.

## 7. API Endpoints

All `/api/**` endpoints require bearer-token authentication.

### 7.1 Accounts

#### Retrieve an account

```http
GET /api/accounts/{accountNumber}
```

Example:

```bash
curl -X GET http://localhost:8080/api/accounts/ACC-001 \
  -H "Authorization: Bearer tenant-a-demo-token"
```

Returns account information belonging to the authenticated tenant.

### 7.2 Payment Investigations

#### Investigate a payment

```http
POST /api/payment-investigations
```

Request:

```json
{
  "accountNumber": "ACC-001",
  "paymentReference": "PAY-APPLIED-TOKEN-001"
}
```

Example:

```bash
curl -X POST http://localhost:8080/api/payment-investigations \
  -H "Authorization: Bearer tenant-a-demo-token" \
  -H "Content-Type: application/json" \
  -d '{
    "accountNumber": "ACC-001",
    "paymentReference": "PAY-APPLIED-TOKEN-001"
  }'
```

Response (`200 OK`):

```json
{
  "id": "7105160c-a6f9-45ec-97f0-0e594b86b088",
  "accountNumber": "ACC-001",
  "paymentReference": "PAY-APPLIED-TOKEN-001",
  "outcome": "APPLIED",
  "paymentToken": "MOCK-TOKEN-001",
  "supportCaseEligible": false,
  "recommendation": "Payment was successfully applied. Share the payment token with the customer.",
  "createdAt": "2026-12-06T21:18:36.912Z"
}
```

Every investigation request is persisted as a new investigation record.

The response includes the investigation outcome, recommendation, support-case eligibility, and payment token where applicable.

Payment tokens are not persisted in the investigation database record.

### 7.3 Support Cases

#### Create a support case

```http
POST /api/support-cases
```

Request:

```json
{
  "investigationId": "INVESTIGATION_UUID",
  "idempotencyKey": "customer-payment-issue-001",
  "description": "Customer reports that the payment has not been reflected in their account."
}
```

Example:

```bash
curl -X POST http://localhost:8080/api/support-cases \
  -H "Authorization: Bearer tenant-a-demo-token" \
  -H "Content-Type: application/json" \
  -d '{
    "investigationId": "INVESTIGATION_UUID",
    "idempotencyKey": "customer-payment-issue-001",
    "description": "Customer reports that the payment has not been reflected in their account."
  }'
```

Response (`201 Created`), here for an investigation of `PAY-REVERSED-001`:

```json
{
  "id": "cfb5256a-a2a7-46d0-8a5a-f7bf01e96c4f",
  "investigationId": "0416e943-02f4-4180-8b5f-74589270f720",
  "caseType": "REVIEW",
  "accountNumber": "ACC-001",
  "paymentReference": "PAY-REVERSED-001",
  "paymentOutcome": "REVERSED",
  "idempotencyKey": "customer-payment-issue-001",
  "status": "OPEN",
  "description": "Customer reports that the payment has not been reflected in their account.",
  "createdAt": "2026-12-06T21:18:37.138Z",
  "updatedAt": "2026-12-06T21:18:37.138Z"
}
```

`caseType` is `REVIEW` for an applied payment without a token or a reversed payment, and `MISSING_PAYMENT` for a payment the provider has no record of.

A successful first-time creation returns:

```text
201 Created
```

A retry with the same idempotency key and identical payload returns the existing case:

```text
200 OK
```

Reusing an idempotency key with a different payload returns:

```text
409 Conflict
```

#### Retrieve a support case

```http
GET /api/support-cases/{id}
```

Example:

```bash
curl -X GET http://localhost:8080/api/support-cases/CASE_UUID \
  -H "Authorization: Bearer tenant-a-demo-token"
```

#### Retrieve support cases with pagination

```http
GET /api/support-cases?page=0&size=10
```

Example:

```bash
curl -X GET "http://localhost:8080/api/support-cases?page=0&size=10" \
  -H "Authorization: Bearer tenant-a-demo-token"
```

The endpoint returns paginated support cases belonging to the authenticated tenant, ordered by creation time in descending order.

The default page size is 10. The maximum permitted page size is 100.

## 8. Mock Payment Provider

The payment provider is deterministic and does not communicate with a real payment provider.

The mock holds a fixed set of payments, each belonging to exactly one account (`MockPaymentProviderClient`).

| Payment reference | Account | Outcome | Payment token | Support case |
|---|---|---|---|---|
| `PAY-APPLIED-TOKEN-001` | ACC-001 | APPLIED | `MOCK-TOKEN-001` | Not eligible |
| `PAY-APPLIED-NO-TOKEN-001` | ACC-001 | APPLIED | Missing | Eligible (review) |
| `PAY-PENDING-001` | ACC-001 | PENDING | — | Not eligible: advise waiting |
| `PAY-REVERSED-001` | ACC-001 | REVERSED | — | Eligible (review) |
| `PAY-APPLIED-TOKEN-002` | ACC-002 | APPLIED | `MOCK-TOKEN-002` | Not eligible |
| `PAY-PENDING-002` | ACC-002 | PENDING | — | Not eligible: advise waiting |
| `PAY-REVERSED-002` | ACC-002 | REVERSED | — | Eligible (review) |
| Any reference starting with `PAY-UNAVAILABLE` | any | PROVIDER_UNAVAILABLE (HTTP 503) | — | Not eligible: advise retrying |
| Any other reference | any | NOT_FOUND | — | Eligible (missing payment) |

A reference that exists but belongs to a different account is reported as `NOT_FOUND`. The provider reveals nothing about another account's payments.

### Example payment investigations

Applied payment with token:

```json
{
  "accountNumber": "ACC-001",
  "paymentReference": "PAY-APPLIED-TOKEN-001"
}
```

Applied payment without token:

```json
{
  "accountNumber": "ACC-001",
  "paymentReference": "PAY-APPLIED-NO-TOKEN-001"
}
```

Pending payment:

```json
{
  "accountNumber": "ACC-001",
  "paymentReference": "PAY-PENDING-001"
}
```

Reversed payment:

```json
{
  "accountNumber": "ACC-001",
  "paymentReference": "PAY-REVERSED-001"
}
```

Missing payment:

```json
{
  "accountNumber": "ACC-001",
  "paymentReference": "PAY-NOT-FOUND-001"
}
```

Unavailable provider:

```json
{
  "accountNumber": "ACC-001",
  "paymentReference": "PAY-UNAVAILABLE-001"
}
```

A provider-unavailable response returns HTTP `503 Service Unavailable`. It is never treated as a missing payment.

## 9. Support Case Management

Support cases can only be created for eligible payment investigations.

Each investigation can have at most one support case.

### Supported statuses

```text
OPEN
IN_PROGRESS
RESOLVED
CLOSED
```

New cases are created as `OPEN`. Status updates are outside the scope of this assessment, so the API has no endpoint for changing a case's status.

### Idempotency

Support-case creation requires an idempotency key.

The key is scoped to the authenticated tenant.

The application calculates a SHA-256 hash of the canonical request payload to detect changes between retries.

- Same tenant, same key, same payload: return the existing support case.
- Same tenant, same key, different payload: return `409 Conflict`.
- Same tenant, different key, investigation that already has a case: return `409 Conflict` (one case per investigation).
- Different tenants: idempotency keys are isolated from one another.

Database uniqueness constraints and investigation locking help prevent duplicate support cases during concurrent requests.

## 10. Notification Handling

The application includes a mock notification service to simulate notification delivery when a support case is created.

Notification processing uses Spring's transactional event mechanism:

```java
@TransactionalEventListener(
    phase = TransactionPhase.AFTER_COMMIT
)
```

This ensures that notification processing occurs only after the support-case database transaction commits successfully.

Notification failures are caught and logged without rolling back support-case creation.

The mock notification implementation can simulate a notification failure when the payment reference contains `FAIL`. For example, investigate `PAY-FAIL-001` on `ACC-001` (NOT_FOUND, so eligible) and create a case from it. The case is still created with `201`, and the failure is logged.

This implementation demonstrates failure isolation without requiring an external SMTP server or paid notification provider.

**Design consideration:** Notifications are sent synchronously, right after the case transaction commits. A notification failure is caught and logged, so it can never roll back or prevent case creation. Two limits remain: a slow notification provider would delay the `201` response, and a crash between commit and sending would lose the notification. The production fix is a transactional outbox: the notification is saved in an outbox table in the same transaction as the case, and a scheduled worker sends it and retries on failure. That needs no message broker, only the existing PostgreSQL database. I chose not to send notifications asynchronously on a background thread pool, because that removes the delay from the response but does not make delivery durable: notifications waiting in memory would still be lost on a restart.

## 11. Database Design

PostgreSQL is used for persistent storage.

The primary entities are:

- **Accounts:** Store account details and tenant ownership.
- **Payment Investigations:** Store payment investigation history and eligibility decisions.
- **Support Cases:** Store customer support cases and their associated investigations.

### Relationships

```text
Account
   |
   | 1 : Many
   |
Payment Investigation
   |
   | 1 : 0..1
   |
Support Case
```

Tenant ownership is stored on the core records.

Composite foreign keys ensure that related records belong to the same tenant.

Unique constraints enforce:

- Unique account numbers within a tenant.
- One support case per investigation within a tenant.
- Unique idempotency keys within a tenant.

### Database migrations

Flyway manages schema migrations.

Migration scripts are located at:

```text
src/main/resources/db/migration/   schema
src/main/resources/db/seed/        demo accounts (not loaded by integration tests)
```

Hibernate schema generation is configured for validation rather than automatic schema creation or modification.

## 12. Running Tests

Run the complete test suite:

```bash
./mvnw clean test
```

Run only the unit tests (no Docker needed):

```bash
./mvnw test -Dtest='*Test,SupportCaseEligibilityPolicyTests'
```

### Unit tests (JUnit 5 + Mockito, no Spring context)

| Test class | What it covers |
|---|---|
| `PaymentInvestigationServiceImplTest` | Every outcome rule (token returned only for APPLIED; eligibility per outcome), a provider outage reported as `PROVIDER_UNAVAILABLE` and never as `NOT_FOUND`, unexpected provider errors not turned into results, input normalisation, tenant-scoped account lookup |
| `SupportCaseServiceImplTest` | Eligible vs. ineligible investigations, one case per investigation, idempotent retry, conflict on a changed payload, the race where a concurrent request creates the case while this one waits for the lock, `CaseCreatedEvent` contents, tenant-scoped retrieval |
| `SupportCaseEligibilityPolicyTests` | The eligibility table for every outcome |
| `TenantAuthenticationFilterTest` | Token-to-tenant mapping, rejection of unknown, partial, Basic and malformed credentials, duplicate-token configuration |
| `MockPaymentProviderClientTest` | Every fixture, payments of another account reported as `NOT_FOUND`, simulated outage, determinism |
| `AccountServiceImplTest`, `CaseNotificationListenerTest`, `MockNotificationServiceTest` | Account lookup, notification failures swallowed and logged, simulated notification failure |
| `GlobalExceptionHandlerTest` | Internal exception and database messages never reach the client; 500 and 409 bodies are generic |
| `RequestIdFilterTest` | A request ID is generated or reused, returned in `X-Request-Id`, and unsafe caller-supplied IDs are replaced |

### Integration tests (Spring Boot + Testcontainers PostgreSQL)

| Test class | What it covers |
|---|---|
| `PaymentInvestigationIntegrationTests` | All payment outcomes over HTTP for both tenants, 503 for provider outage, persistence of every investigation, cross-tenant and cross-account access, validation. Not `@Transactional`, so every request commits as in production |
| `SupportCaseIntegrationTests` | Case creation, idempotency, payload conflicts, idempotency keys isolated per tenant, pagination, tenant isolation, case persisted when notification fails. Concurrency: 8 identical requests released together create one case, and 8 requests with different keys for one investigation give one 201 and seven 409s |
| `AccountIntegrationTests`, `SecurityIntegrationTests` | Tenant-scoped account access, 401 handling, request validation, public Swagger docs |
| `ErrorHandlingIntegrationTests` | 405, 415, malformed and missing bodies, per-field and per-parameter validation errors, paging limits, 401 and 403 bodies |

PostgreSQL integration tests use Testcontainers, so Docker must be running for them.

## 13. HTTP Status Codes

| Status | Description |
|---|---|
| `200 OK` | Successful retrieval, investigation, or idempotent retry |
| `201 Created` | Support case successfully created |
| `400 Bad Request` | Malformed JSON, failed validation, invalid parameter value, or paging outside the limits |
| `401 Unauthorized` | Missing or invalid bearer token |
| `403 Forbidden` | Authenticated request to a path outside `/api/**` |
| `404 Not Found` | Resource does not exist or is outside the authenticated tenant |
| `405 Method Not Allowed` | HTTP method not supported by the endpoint (the `Allow` header lists the supported ones) |
| `409 Conflict` | Ineligible investigation, a case already exists for the investigation, or idempotency key reused with a different payload |
| `415 Unsupported Media Type` | Request body is not `application/json` |
| `500 Internal Server Error` | Unexpected failure; the response never includes internal details |
| `503 Service Unavailable` | Mock payment provider unavailable |

Every error, including 401 and 403, returns the same JSON body:

```json
{
  "title": "Bad Request",
  "status": 400,
  "detail": "Request validation failed",
  "timestamp": "2026-12-06T20:15:30.123Z",
  "validationErrors": {
    "paymentReference": "Payment reference is required"
  }
}
```

`validationErrors` is present only on validation failures. Errors are handled centrally in `GlobalExceptionHandler`, which extends Spring's `ResponseEntityExceptionHandler` so every Spring MVC exception gets its proper status rather than a 500.

### Request IDs

Every response carries an `X-Request-Id` header, including 401 and 403 responses, and every log line written while handling the request includes the same ID:

```text
WARN [f864e6b1-6dce-49b4-9527-52d52ccb33b1] ... PaymentInvestigationServiceImpl : Payment provider is unavailable
```

Send your own `X-Request-Id` (letters, digits and hyphens, up to 64 characters) to trace a request end to end. Any other value is replaced with a generated UUID, so callers cannot inject text into the logs.

## 14. Assumptions and Design Trade-offs

1. **Predefined tenants:** The application uses two predefined tenants and configured bearer tokens because dynamic tenant registration and agent management are outside the scope of the assessment.

2. **Mock payment integration:** Payment outcomes are deterministic and come from a fixed set of payment references, each tied to one account. No real payment provider or customer data is used.

3. **Investigation history:** Every investigation request creates a new persisted investigation record. Investigation history is not reused when clients repeat a request.

4. **Support-case eligibility:** Eligibility is determined during payment investigation and persisted with the investigation record.

5. **Idempotency:** Idempotency applies to support-case creation, independently of payment investigation history.

6. **Tenant isolation:** Tenant identity is derived from authentication rather than supplied by the client. Repository queries and database constraints enforce tenant ownership.

7. **Notification reliability:** Notifications are sent synchronously after the transaction commits, so a failure never rolls back a case, but a slow provider delays the response and a crash after commit loses the notification. A transactional outbox (an outbox table in PostgreSQL plus a retrying worker, no message broker) is the next step for guaranteed delivery; an async thread pool was rejected because it removes the delay from the response without making delivery durable.

8. **Deployment architecture:** Implemented as a single Spring Boot microservice with feature-based packages, as the brief requests. The domain is small enough that splitting it into several services would add network calls without benefit.

## 15. API Documentation

Swagger UI is available at:

```text
http://localhost:8080/swagger-ui/index.html
```

OpenAPI documentation is available at:

```text
http://localhost:8080/v3/api-docs
```

Use the Swagger **Authorize** button to provide one of the demo bearer tokens and execute authenticated API requests.

Every endpoint documents its success and error responses (400, 401, 404, 409, 503), with a shared `ApiError` schema for error bodies (the `ApiErrorResponse` class).

## 16. Use of AI Tools

As the brief permits, I used AI tools to speed up development. I set the design, directed the implementation, and reviewed every generated change before committing it: if I couldn't explain a change, it didn't go in.

- **Claude Code (implementation):** boilerplate and scaffolding (JPA entities, DTO records, repositories, Swagger annotations, test scaffolding), implementing features to my specifications, and checking the finished service against the brief, which surfaced gaps I then fixed (case types, consistent error responses, concurrency tests).
- **ChatGPT (review):** code review and architectural challenge to find edge cases.

**How I verified AI output**
- **Tests as the gate:** every change ran against the full suite (unit tests, plus integration tests on real PostgreSQL via Testcontainers) before commit.
- **Reproduce before fixing:** when review flagged that the mock provider could return another account's payment token, I first wrote a failing test (`shouldNotRevealPaymentBelongingToAnotherAccount`), then fixed the code.
- **Manual checks:** endpoints exercised through Swagger UI.
- **Rejected suggestions:** for example, I reverted an AI-suggested change that made investigations idempotent, because it would have cached "pending" and "provider unavailable" results and broken the brief's wait-and-retry rules. I also reverted a suggested move to asynchronous notifications: an in-memory thread pool removes the delay from the response without making delivery durable, so I kept notifications synchronous and documented a transactional outbox as the real fix (see section 10).

**Design decisions that are mine**
- Tenant isolation: tenant only from the bearer token, composite `(tenant, id)` foreign keys, 404 rather than 403 for other tenants' data.
- Idempotency: payload hash, row lock on the investigation, a second lookup after the lock, and unique constraints.
- The eligibility rules, and that a provider outage is never reported as a missing payment.

## 17. Bonus: AI Voice Payment Investigation

The optional Asterisk and AI voice bonus was not implemented. The focus was on correctness of the core service, as the assignment recommends. This section describes how I would build it.

### Architecture

```text
Zoiper ──SIP/RTP──> Asterisk (Docker) ──AudioSocket──> Voice bridge service ──> AI voice API
                                                              │                 (speech in, speech out,
                                                              │                  tool calls)
                                                              └──REST──> Atlas Assist API
                                                                         (tenant token from env)
```

- **Asterisk** runs in Docker with one SIP account for Zoiper and one dialplan extension (for example `7000`). The extension passes the call's audio to the voice bridge over AudioSocket.
- **The voice bridge** is a small separate service. AudioSocket delivers the call as 8 kHz 16-bit linear PCM (Asterisk has already decoded Zoiper's codec); the bridge resamples it to the format the AI voice API expects, streams speech in both directions, and carries out the AI's tool calls.
- **The AI voice API** is any speech-to-speech model with tool calling. Its API key comes from an environment variable.
- **The AI never talks to the database.** It can only call two tools, which the bridge maps to the existing REST API:
  - `investigate_payment(accountNumber, paymentReference)` → `POST /api/payment-investigations`
  - `create_support_case()` → `POST /api/support-cases`
- **The bridge, not the model, holds the call's state.** It remembers the last investigation and its eligibility. `create_support_case` takes no arguments: the bridge supplies the investigation ID, so the model cannot pass a wrong or invented one. The bridge refuses the call unless that investigation was eligible and the caller has confirmed. The bridge also builds the description from a fixed template (`Voice call <callId>: <outcome> for <paymentReference>`), so a repeated request sends an identical payload and returns the same case. If the model wrote the description, a retry worded differently would change the payload hash and get `409 Conflict`.

### Call flow

1. The assistant asks for the account number, then the payment reference, and reads each one back for the caller to confirm.
2. The bridge calls the investigation endpoint and gives the model the API's `outcome` and `recommendation` to explain. The model is instructed to explain only that result, never its own interpretation.
3. If the investigation is eligible for a case, the assistant offers to create one and waits for an explicit "yes" before calling the case endpoint. It then reads out the case reference.

### Reusing the service's rules

| Requirement | How it is met |
|---|---|
| Tenant isolation | The call is bound to a tenant configured on the server: the bridge uses a bearer token from an environment variable (for example `VOICE_TENANT_TOKEN`). Spoken details are never treated as authentication, so a caller can only reach that tenant's accounts. |
| Validation | Unchanged: the API validates the account number and reference, and the assistant re-asks on a 400. |
| Idempotency | The idempotency key combines the Asterisk call ID and the investigation ID (`voice-<callId>-<investigationId>`). A repeated "yes" or a retried request for the same payment returns the same case, while a caller who investigates two payments in one call can still open a case for each. |
| Provider failures | A `503` / `PROVIDER_UNAVAILABLE` result is spoken as "the payment system is unavailable, please try again later", never as a missing payment. The model's instructions forbid stating any payment result that did not come from the API, but a prompt only reduces that risk, it cannot guarantee it. The guarantees come from the bridge: it acts only on API results, and only the API's outcome decides whether a case can be offered. For a stricter version, the bridge can drive the call as a fixed sequence of steps and give the model the exact sentence to speak for each outcome. |
| Unclear speech | Values are read back for confirmation. After two failed attempts, the assistant switches to a fallback: for the account number, the caller types its digits on the phone keypad (DTMF) and the bridge adds the fixed `ACC-` prefix; for a payment reference, which contains letters, the caller spells it character by character. If that also fails, the assistant ends the call politely rather than guessing. |
| Safe logging | The bridge logs only the call ID, the tool called and the API status. It does not log transcripts, audio, account numbers or payment tokens. |

### Deliverables and estimate

- `asterisk/` folder with the SIP account and dialplan configuration, plus a `compose.yaml` service for Asterisk and the voice bridge.
- Setup instructions for macOS: Zoiper account settings, and the audio port range to open in Docker.
- Tests for the bridge logic (tool calls, confirmation and failure handling) against a mocked API.
- A short demo recording.

Estimated effort: 3 to 5 days. The main risk is audio between Zoiper and Asterisk on Docker Desktop for macOS (NAT and the audio port range), so I would get a plain echo-test call working before adding any AI.

---

## Author

John Tarus · [github.com/johntarus](https://github.com/johntarus)

Developed as part of the d.light Ltd Back-End Engineer technical assessment.

