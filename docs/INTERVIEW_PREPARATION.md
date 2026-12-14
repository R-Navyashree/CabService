# LnT RideDesk — Project and Interview Guide

This guide describes the project as it exists in the repository. It is intended
to help explain the problem, architecture, implementation, and trade-offs in an
interview. It does not claim production traffic, uptime, or business results that
are not measured by the project.

## 1. Interview-ready summaries

### 30-second introduction

> LnT RideDesk is a Java 17 and Spring Boot web application for managing a
> Bengaluru cab business. Customers can request trips, while the owner uses a
> secured dashboard to manage bookings from request through assignment,
> completion, payment tracking, reporting, and customer feedback. The backend
> uses Spring JDBC and MySQL, and the frontend is plain HTML, CSS, and
> JavaScript. Important design choices include server-side status validation,
> transactional assignment and completion, `BigDecimal` for money, append-only
> payment history, CSRF protection, and additive database migrations.

### Two-minute explanation

> The original workflow relied on calls, WhatsApp messages, and a notebook. That
> made it difficult to find unfilled trips, keep assignment details with the
> right booking, and reconcile completed trips and payments.
>
> The application has two user experiences. The public website submits a
> booking and later lets a customer check only the booking status and trip date.
> The owner signs in with a session-based Spring Security account and manages
> the booking lifecycle from a dashboard. The owner can assign a saved or
> manually entered driver and vehicle, record trip completion costs, track
> customer payments and driver settlements, and produce invoices, monthly
> reports, and CSV exports.
>
> The backend is a layered Spring Boot application. Controllers handle HTTP and
> authorization boundaries, services enforce business rules and transactions,
> calculators keep financial formulas in Java, and repositories use
> `JdbcTemplate` with parameterized SQL against MySQL. The frontend is served as
> static HTML, CSS, and JavaScript and communicates with JSON APIs.
>
> I focused on correctness around money, state changes, privacy, and existing
> data: money uses `BigDecimal`/`DECIMAL`; status transitions are checked on the
> server; assignment and payment operations lock the booking row where needed;
> payment corrections are reversals instead of edits; public lookup errors are
> generic; and schema changes are additive. The main follow-ups for a
> higher-scale production deployment would be distributed rate limiting,
> stronger proxy-aware IP handling, a collision-proof booking reference
> allocator, and driver/vehicle schedule conflict checks.

## 2. Problem, users, and scope

### Problem being addressed

The business needed one place to manage website requests and bookings received
by phone or WhatsApp. A booking has operational details (route, time, trip
type), assignment details (driver and vehicle), and financial details (fare,
payout, costs, collections, and settlement). Keeping those details in separate
messages or a notebook makes mistakes and follow-up difficult.

### Users

| User | What they can do |
|---|---|
| Customer | Submit a booking request, check its limited public status, cancel an eligible booking with a reason, and submit feedback through a one-time link |
| Owner | Sign in, manage bookings and drivers, configure fares and settings, assign and complete trips, record payments, view reports, issue invoices, and manage customer privacy |
| Driver | No application account is provided; the owner shares assignment and reminder details using pre-filled WhatsApp links |

This is a single-business application with an `OWNER` role, not a multi-tenant SaaS
platform. WhatsApp actions open a pre-filled message; the application does not
send messages or receive delivery confirmations.

### Development journey: zero to a usable system

1. **Understand the workflow:** identify the customer request, owner review,
   driver/vehicle assignment, trip completion, and money reconciliation.
2. **Build the foundation:** create the Maven/Spring Boot application, connect
   MySQL, define the booking schema, and bootstrap the first owner account.
3. **Make booking usable:** build the public form, shared server validation,
   reference generation, and owner login/dashboard.
4. **Support operations:** add status transitions, driver/vehicle management,
   assignment, saved drivers, fare estimation, and trip completion.
5. **Protect operational and financial records:** add row locking, status
   history, `BigDecimal` calculations, append-only payments, reversals, driver
   settlements, and audited corrections.
6. **Support the business after the trip:** add invoices, monthly reports, CSV
   export, alerts, upcoming reminders, customer rebooking/anonymization, and
   driver history.
7. **Close the customer loop and prepare delivery:** add public status checks,
   cancellation, one-time feedback, spam limits, regression tests, environment
   configuration, and deployment guidance.

## 3. Technology and architecture

### Stack

| Area | Implementation |
|---|---|
| Language/runtime | Java 17 |
| Application framework | Spring Boot 3.2.5 |
| HTTP/API | Spring Web, REST-style JSON endpoints |
| Persistence | Spring JDBC `JdbcTemplate`, explicit SQL, MySQL 8 |
| Authentication/authorization | Spring Security, session-based form login, `ROLE_OWNER` |
| Password storage | BCrypt |
| Frontend | Static HTML, CSS, and browser JavaScript; no frontend framework or Node build |
| Build/package | Maven; Spring Boot executable JAR |
| Tests | JUnit/Spring Boot Test with focused unit, controller, migration, and MySQL integration tests |

### Request flow

```text
Customer browser                         Owner browser
HTML/CSS/JavaScript                      Login + session cookie + CSRF token
        │                                              │
        └──────────── HTTP/JSON requests ──────────────┘
                               │
                      Spring Security filter chain
                               │
                   Public or owner REST controller
                               │
                         Business service
                 validation / calculators / transactions
                               │
                     Repository using JdbcTemplate
                               │
                             MySQL
```

Static pages and assets are served by Spring Boot from
`src/main/resources/static`. There is no separate frontend server, API gateway,
message broker, or ORM layer in the current implementation.

### Layer responsibilities

1. **Static UI** gathers input, displays errors/results, and calls the JSON APIs.
   It may hide actions that are not valid for the current state, but it is not
   the authority for business rules.
2. **Controllers** map routes, read the authenticated principal, return HTTP
   responses, and apply route-specific rate limits for public endpoints.
3. **Services** validate business workflows, coordinate repository calls, and
   use transactions where multiple writes must succeed together.
4. **Domain calculators/rules** implement status policy and financial formulas
   without duplicating them in browser code.
5. **Repositories** use parameterized SQL through `JdbcTemplate`; there is no
   JPA/Hibernate entity lifecycle.
6. **MySQL** enforces uniqueness, foreign keys, checks, and durable records.

### Source map

```text
src/main/java/com/lnt/ridedesk/
├── RideDeskApplication.java       application entry point
├── booking/                       booking domain, validation, status, calculators
├── admin/                         owner APIs, repositories, services, reports
├── auth/                          JDBC-backed Spring Security user lookup
├── config/                        security, pages, database and public config
└── setup/                         owner bootstrap and schema migrations

src/main/resources/
├── application.properties         environment-based runtime configuration
├── db/schema.sql                  idempotent core schema and supporting tables
└── static/                        public and owner HTML/CSS/JavaScript

src/test/java/                     unit, API, migration, and integration tests
```

## 4. Main business workflows

### 4.1 Customer booking

1. The customer enters a name, 10-digit phone number, trip type, pickup, drop,
   future pickup time, and vehicle type.
2. The browser validates for usability; `BookingValidator` repeats validation
   on the server, including required values, maximum lengths, allowed trip and
   vehicle types, phone format, date/time parsing, and future pickup time.
3. The public endpoint `POST /api/bookings` also checks a hidden honeypot field
   and applies booking limits.
4. `BookingService` creates a `REQUESTED` booking with source `WEBSITE`.
5. The customer receives a booking reference and may open a pre-filled WhatsApp
   message. The app does not claim that WhatsApp sent the message.

The owner may also add a booking received by phone or WhatsApp. That request is
stored as `ACCEPTED` because the owner has already confirmed it. Its source is
`CALL` or `WHATSAPP`.

Booking references use the format `RD-yyyyMMdd-NNNN`. The current implementation
forms the daily sequence from the count of today's bookings and the database
also enforces a unique reference. For high concurrency, an atomic sequence or
retry-safe reference generator would be a stronger design.

### 4.2 Booking status lifecycle

```text
REQUESTED ──► ACCEPTED ──► POSTED ──► ASSIGNED ──► COMPLETED
     │            │          │          │
     ▼            ├──────────┘          └────────► CANCELLED
  REJECTED        ├──► ASSIGNED
                  └──► CANCELLED

POSTED ──withdraw──► ACCEPTED
```

Allowed owner transitions are encoded in `StatusTransition`:

| Current | Allowed next status |
|---|---|
| `REQUESTED` | `ACCEPTED`, `REJECTED` |
| `ACCEPTED` | `CANCELLED`, `POSTED`, `ASSIGNED` |
| `POSTED` | `ACCEPTED` (withdraw), `ASSIGNED` |
| `ASSIGNED` | `CANCELLED`, `COMPLETED` |
| `REJECTED`, `COMPLETED`, `CANCELLED` | No further owner transition |

Customer cancellation is a separate policy: it is allowed from `REQUESTED`,
`ACCEPTED`, `POSTED`, or `ASSIGNED`, requires a reason, and cannot cancel
`REJECTED`, `COMPLETED`, or already `CANCELLED` bookings. The customer provides
the booking reference and phone number as the lookup credential.

Both the API and service enforce state rules. A hidden or disabled UI button
does not make an invalid API transition valid.

### 4.3 Community post and assignment

For `ACCEPTED` or `POSTED` work, the owner can build an editable post for a
WhatsApp community. It includes trip/package, pickup and drop areas, date/time,
car type, driver payout, and the toll/parking/bata note. It intentionally omits
the customer's name and phone number. The owner marks the trip `POSTED` only
after publishing; withdrawing a post returns it to `ACCEPTED`.

The owner assigns either:

- a saved driver, whose vehicle details are associated with that saved record;
  or
- manually entered per-trip driver and vehicle details.

The booking stores a snapshot of the assigned name, phone, vehicle number, and
model. That preserves what was assigned even if the reusable driver directory
is edited later. Assignment may also record distance and agreed fare. Saved
driver phone and vehicle identifiers are unique in the current directory.

Assignment is transactional. The service locks the booking row with
`SELECT ... FOR UPDATE`, confirms the booking is still `ACCEPTED` or `POSTED`,
then performs a conditional update to `ASSIGNED`. A competing assignment for
the same booking waits and is rejected if the first one succeeds. The app does
not currently detect overlapping schedules for a driver or vehicle.

### 4.4 Trip completion

Only an `ASSIGNED` trip can be completed through the dedicated completion
endpoint. It requires a driver payout and an actual end time after pickup and
not in the future. If the agreed fare is already set, completion cannot silently
change it. Older assigned bookings without an agreed fare can receive one at
completion.

The owner records extra customer charge, extra driver pay, toll, parking, and
outstation bata days. Negative money or days are rejected. Bata days are only
accepted for outstation trips; when bata days are nonzero, a per-day bata must
be present.

All monetary values use Java `BigDecimal` and MySQL `DECIMAL(10,2)`. The shared
completion calculator returns:

```text
total bata          = per-day bata × bata days
final customer bill = agreed fare + extra customer charge
                      + toll + parking + total bata
commission          = (agreed fare + extra customer charge)
                      − (driver payout + extra driver pay)
driver amount owed  = driver payout + extra driver pay
                      + toll + parking + total bata
```

Toll, parking, and bata are pass-through amounts: they increase the bill and
driver amount owed but do not reduce commission. Before completion details
exist, the simpler commission calculation is
`agreed fare − driver payout`.

Example:

```text
Agreed fare 6,400; extra customer charge 300
Driver payout 4,800; extra driver pay 100
Toll 80; parking 40; bata 600

Final bill         = 6,400 + 300 + 80 + 40 + 600 = 7,420
Commission         = 6,400 + 300 − 4,800 − 100 = 1,800
Driver amount owed = 4,800 + 100 + 80 + 40 + 600 = 5,620
```

`1,800 + 5,620 = 7,420`, which is a useful reconciliation check when
pass-through amounts are fully included in the customer bill.

For older completed bookings that lack the newer completion fields, the owner
can add missing trip details with a reason. The correction is audited with
before/after values in the same transaction. It does not reopen the booking,
overwrite existing completion detail, make customer payments exceed the new
bill, or change an already-paid driver settlement.

### 4.5 Customer collections and driver settlement

Customer payments are append-only ledger rows with type `ADVANCE`, `BALANCE`,
or `REFUND`; method `CASH`, `UPI`, `BANK`, or `OTHER`; date; and optional note.
There is no edit/delete path. A correction is a reversing entry linked to the
original and accompanied by a reason. A unique database constraint permits at
most one reversal for an original payment.

Payment status is calculated in Java, not stored:

- `UNPAID`: net receipts are zero or less while a positive balance is due.
- `PART_PAID`: net receipts are greater than zero and below the amount due.
- `PAID`: the due is zero or net receipts meet/exceed it.

Before completion, the amount due is the agreed fare. After completion, it is
the final bill. Payment entry is blocked when that value is unavailable.
Negative amounts, a refund exceeding recorded receipts, and collections above
the amount due are rejected. Rejected bookings cannot receive payments;
cancelled bookings accept refunds only.

For example, against a final bill of ₹6,400, a ₹2,000 receipt gives a ₹4,400
balance and `PART_PAID`; another ₹4,400 gives `PAID`; a further ₹1 is rejected.

The driver settlement records the full amount owed, status, paid date, and
method. New completed trips start as `PENDING`; the owner records the full
settlement as `PAID`. Partial driver settlements are not represented.

### 4.6 Rates, invoices, reports, and export

Rates are configurable per vehicle type and trip type. Suggested fare is:

```text
max(base fare + distance × per-kilometre rate, minimum fare)
```

The calculation uses `BigDecimal`, rounds the calculated amount to two decimal
places with `HALF_UP`, and returns both the suggested fare and rate inputs. It
is a suggestion; the owner records the agreed fare.

Completed bookings can have owner-only printable invoices. Invoice number is
`INV-` plus the booking reference. Business name/contact come from owner
settings. The invoice lists customer and trip details, agreed fare, extra
charge, toll, parking, bata, final bill, receipts, and balance. It omits driver
phone and owner commission. The application does not calculate tax.

The monthly report is selected by pickup month and includes status counts,
completed trip revenue, commission, pass-through costs, outstanding balance,
cancellations, trips by package/source, trips per driver, and the trip rows.
Calculators are reused so report numbers align with the dashboard.

The CSV export is UTF-8 with a byte-order mark and quoted cells. Values starting
with `=`, `+`, `-`, or `@` (after leading whitespace) are prefixed to mitigate
spreadsheet formula injection.

### 4.7 Alerts, history, drivers, and customer privacy

- **Unfilled jobs:** `POSTED` jobs are highlighted when their most recent
  transition to `POSTED` exceeds the owner-configured threshold, or pickup is
  within two hours. The threshold is configurable from 0 to 10,080 minutes.
- **Upcoming trips:** assigned trips in the next 24 hours are shown with
  pre-filled WhatsApp reminders for driver and customer.
- **Status history:** status changes, assignments, and completion record an
  append-only event with from/to status, time, owner username, and optional
  note. The event is written transactionally with the state change.
- **Driver history:** saved drivers show completed trips, cancellations after
  assignment, last trip date, and an owner-only note up to 500 characters.
- **Repeat customers:** the owner can search prior bookings by phone and
  pre-fill a rebooking.
- **Anonymization:** owner action replaces the customer name and phone across
  matching bookings while retaining dates and financial totals. The in-app
  operation is not reversible.

### 4.8 Public status and feedback

Public booking status requires both the reference and phone. The response
reveals only status and trip date. A missing reference and a mismatched phone
produce the same generic not-found response to reduce information leakage.

After a completed trip, the owner can create a feedback link. It uses a random
32-byte token, stores only its SHA-256 hash, expires after seven days, and is
single-use. Feedback accepts a rating from 1 to 5 and a comment up to 500
characters. Submitted feedback is owner-only.

## 5. Data model

The main schema is in `src/main/resources/db/schema.sql`.

| Table | Responsibility |
|---|---|
| `bookings` | Customer/trip information, current status, legacy links, per-trip assignment snapshot, fare/payout, and completion values |
| `users` | Owner username, BCrypt password hash, and role |
| `drivers`, `vehicles` | Legacy driver and vehicle records retained for compatibility |
| `saved_drivers`, `saved_driver_notes` | Current reusable driver/vehicle directory and private owner note |
| `rates` | Unique vehicle/trip rate configuration |
| `booking_payments` | Append-only customer ledger and linked reversals |
| `driver_settlements` | One full driver settlement per booking |
| `booking_status_history` | Append-only lifecycle/audit events |
| `booking_completion_corrections` | Before/after audit for legacy completion detail corrections |
| `app_settings` | Singleton business identity and unfilled-job alert threshold |
| `feedback_tokens`, `booking_feedback` | Hashed one-time public tokens and one feedback record per booking |

The `bookings` row is the operational record. Financial tables are separate so
the history of collections and reversals is not overwritten when a booking is
updated. Foreign keys protect associations; unique keys protect references,
saved-driver phone/vehicle values, and feedback/reversal cardinality. Monetary
columns use `DECIMAL(10,2)`, not floating-point SQL types.

## 6. API route map

All `/api/admin/**` routes require the owner role. The exact route definitions
are in the corresponding controller classes; this table groups the primary
surface area.

| Area | Routes | Access |
|---|---|---|
| Public booking | `POST /api/bookings`, `GET /api/config` | Public, CSRF protected for POST |
| Public status/cancel | `POST /api/public/booking-status`, `POST /api/public/booking-status/cancel` | Public, CSRF protected, rate-limited |
| Public feedback | `GET /api/feedback/{token}`, `POST /api/feedback/{token}` | Public token link; submission is CSRF protected and rate-limited |
| CSRF | `GET /api/csrf` | Public token bootstrap, including login |
| CSRF | `GET /api/admin/csrf` | Authenticated owner token bootstrap |
| Booking operations | `GET/POST /api/admin/bookings`, `PATCH /api/admin/bookings/{id}/status`, `/assign`, `/payout`, `/complete` | Owner |
| Booking support | `GET /api/admin/bookings/fare-estimate`, `/{id}/community-post`, `/{id}/whatsapp`, `/{id}/history`, `/{id}/invoice` | Owner |
| Payments | `GET/POST /api/admin/bookings/{id}/payments`, `POST .../payments/{paymentId}/reverse`, `POST .../driver-payment` | Owner |
| Completion corrections | `GET/POST /api/admin/bookings/{id}/completion-corrections` | Owner |
| Reports | `GET /api/admin/reports/monthly?month=YYYY-MM`, `GET .../monthly.csv?month=YYYY-MM` | Owner |
| Drivers/vehicles | `/api/admin/drivers`, `/api/admin/vehicles` and their item routes | Owner; legacy support |
| Saved drivers | `/api/admin/saved-drivers` and phone-specific routes | Owner |
| Driver history | `GET /api/admin/saved-drivers/{phone}/history`, `PUT .../{phone}/note` | Owner |
| Customer directory | `GET /api/admin/customers?phone=...`, `POST /api/admin/customers/{phone}/anonymize` | Owner |
| Settings/upcoming | `/api/admin/settings`, `GET /api/admin/upcoming-trips` | Owner |
| Feedback administration | `POST /api/admin/bookings/{id}/feedback-link`, `GET .../{id}/feedback` | Owner |

Unauthenticated API requests receive `401` rather than an HTML login redirect;
browser page requests to protected admin pages redirect to `/admin/login`.

## 7. Security, privacy, and data integrity

### Authentication and authorization

- Spring Security form login creates a server-side session.
- The JDBC user-details service loads the owner from `users`; Spring compares
  the submitted password with the BCrypt hash.
- Admin pages and `/api/admin/**` require `ROLE_OWNER`.
- The owner account is bootstrapped only if `users` is empty. The plain password
  is read from the environment, hashed, and never logged or stored as plain
  text.
- Logout is a POST action that invalidates the session and deletes the session
  cookie.

### CSRF

CSRF remains enabled. The browser obtains a CSRF token and sends it with
state-changing requests, including public POST operations. Making an endpoint
public does not disable CSRF. This matters because the owner dashboard uses
cookie-based sessions.

### Public abuse/privacy protections

- Booking form honeypot and maximum input lengths.
- Booking limits: 5 requests/hour per IP and 5/hour per valid phone.
- Status check: 10/minute per IP.
- Customer cancellation: 5/hour per IP.
- Feedback prompt: 30/minute per IP; feedback submission: 5/hour per IP.
- Status check reveals no driver or money details and uses one generic error
  for an unknown reference/phone pair.
- Community job posts never include customer name or phone.
- Feedback tokens are random, hashed at rest, expiring, and single-use.
- Owner notes are displayed as text, not trusted HTML.
- CSV cells are quoted and guarded against formula execution.

The rate limiter is process-local and in-memory. Its counters reset on restart
and are not shared across multiple app instances; it is a basic abuse control,
not a distributed rate-limiting system.

### Transactional integrity and money

- Status history is inserted in the transaction that changes the booking state.
- Assignment locks the booking row and conditionally updates only assignable
  states.
- Completion updates booking data, creates a pending driver settlement, and
  records history in one service transaction.
- Payment operations lock the booking before calculating and inserting a
  ledger entry, preventing concurrent requests from independently overspending
  the same due amount.
- Amount parsing and calculations use `BigDecimal`; SQL uses `DECIMAL`.
- Corrections to financial data are audited; customer payment entries are not
  edited or deleted.

## 8. Database setup and safe schema evolution

`application.properties` points to `classpath:db/schema.sql` with
`spring.sql.init.mode=always`. The schema uses `CREATE TABLE IF NOT EXISTS` and
seeds the singleton settings row idempotently.

Two startup migrations inspect `information_schema` before adding missing
columns:

- `Phase9SchemaMigration`: per-trip assignment fields, saved-driver fields and
  uniqueness, plus import of legacy drivers by phone.
- `Phase10SchemaMigration`: completion end time and financial detail fields.

They are additive and preserve legacy booking/driver/vehicle records. Other
supporting tables are created by `schema.sql`. This project does not use Flyway
or Liquibase, so a larger team or production deployment would benefit from
formal, versioned migration tooling and rollback procedures.

## 9. Run and test locally

### Prerequisites

- Java 17+
- Maven 3.6+
- MySQL 8

### Create local databases

```sql
CREATE DATABASE ridedesk;
CREATE DATABASE ridedesk_test;
```

Use the second database only for integration tests. Never point test variables
at the business database.

### Configure and run (PowerShell)

Set environment variables in the same PowerShell terminal in which Maven is
started. Use your own local credentials; do not commit them.

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/ridedesk"
$env:DB_USERNAME = "your_db_user"
$env:DB_PASSWORD = "your_db_password"
$env:OWNER_USERNAME = "owner"
$env:OWNER_PASSWORD = "choose_a_strong_password"
$env:WHATSAPP_NUMBER = "91XXXXXXXXXX"
$env:PUBLIC_BASE_URL = "http://localhost:8080"

mvn spring-boot:run
```

Open the public page at `http://localhost:8080/` and owner login at
`http://localhost:8080/admin/login`. `OWNER_PASSWORD` is needed only if no owner
row exists yet. The public base URL must be the externally reachable HTTPS URL
when generating feedback links in a deployed environment.

### Test and package

```powershell
mvn test
mvn clean package
```

Set the test database variables before the test command to enable the
database-backed integration tests:

```powershell
$env:TEST_DB_URL = "jdbc:mysql://localhost:3306/ridedesk_test"
$env:TEST_DB_USERNAME = "your_test_db_user"
$env:TEST_DB_PASSWORD = "your_test_db_password"
mvn clean test
```

The suite includes focused tests for booking validation, status transitions,
commission/completion math, payments and reversals, assignment concurrency,
schema migration idempotency, privacy/rate-limit behavior, report totals,
CSV escaping, invoices, feedback token use, and controller/security behavior.
The exact database integration tests require the dedicated test database.

## 10. Testing strategy

### Unit tests

Pure or mostly pure business logic is tested without requiring a running web
server: fare/commission/completion calculators, allowed status transitions,
payment summaries, reports, CSV escaping, rate limiting, and feedback token
rules.

### Service/controller tests

Mock-based tests cover validation and orchestration: assignment, completion,
payment recording, status and cancellation endpoints, feedback, customer
privacy, driver history, and settings.

### Database integration tests

Tests that rely on MySQL exercise row locking, concurrent assignments and
payments, persistence of trip completion, status history, and migration
behavior. They must use the dedicated `_test` database so test setup and
cleanup cannot alter business data.

### Manual UI checks

The HTML pages can be checked in a browser for responsive layout, form
preselection, CSRF behavior, and owner workflow. WhatsApp links open external
URLs; they do not prove that a message was actually sent.

## 11. Design decisions and trade-offs

| Decision | Why | Trade-off / follow-up |
|---|---|---|
| Spring JDBC instead of JPA | Explicit SQL and straightforward control of locking and legacy schema | More manual mapping/query maintenance |
| Static HTML/JS instead of a frontend framework | Small deployment footprint and no frontend build chain | UI state and API handling are handwritten |
| Server-side status policy | Direct API calls cannot bypass workflow rules | New states require updating policy, UI, tests, and reports consistently |
| BigDecimal + DECIMAL | Avoid binary floating-point errors for money | Explicit parsing, scale, and rounding rules are required |
| Append-only payments | Keeps an auditable financial history | Mistakes require a reasoned reversal instead of editing |
| Per-booking assignment snapshot | Preserves historical assignment information if a saved driver changes | Some details are duplicated from the driver directory by design |
| Generic public status error | Avoids revealing whether a reference or phone was valid | Harder for a customer to diagnose input mistakes |
| In-memory limiter | Simple and dependency-free | Resets on restart and does not coordinate across instances |
| Additive startup migrations | Preserves older data and supports fresh databases | Not a substitute for versioned migrations/rollback in a larger production system |
| WhatsApp deep links | No external messaging credentials or integration required | No delivery status, automated sending, or retry visibility |

## 12. Honest limitations and next improvements

These are useful interview discussion points and should be presented as known
trade-offs:

1. **Distributed rate limiting:** replace the in-memory limiter with shared
   storage (for example Redis) and use trusted proxy configuration for client
   IPs in a multi-instance deployment.
2. **Reference generation:** use an atomic database sequence or retry-safe ID
   scheme instead of deriving the next number from a daily count.
3. **Scheduling conflicts:** add overlap detection for driver and vehicle
   assignments using pickup/end intervals and transactional conflict checks.
4. **Schema migrations:** move additive startup migration code into a formal
   migration history with deployment/rollback discipline.
5. **Time zones:** document and consistently enforce a business time zone;
   current date/time values use local `LocalDateTime` and MySQL `DATETIME`.
6. **Authorization scale:** add explicit user lifecycle/roles if the business
   grows beyond one owner account.
7. **Observability:** add structured request IDs, operational metrics, and
   privacy-safe audit logs; avoid logging customer details or secrets.
8. **Automated messaging/payments:** only if needed, integrate providers with
   signed webhooks, idempotency, retries, and secure secret management. The
   current WhatsApp links and manual payment ledger are not provider
   integrations.
9. **Deployment resilience:** configure managed backups, restore drills,
   monitoring, HTTPS, and database connection-pool limits for real business
   traffic.

## 13. Interview questions and suggested answers

### Why did you choose Spring Boot?

> It provides the application lifecycle, HTTP routing, dependency injection,
> static resource serving, and Spring Security integration in one deployable
> Java application. That kept the deployment simple while still separating
> controllers, services, repositories, and domain rules.

### Why not use JPA?

> The project uses explicit SQL through `JdbcTemplate` because the schema
> includes legacy data and workflows that need precise conditional updates and
> `SELECT ... FOR UPDATE`. That makes the locking/query behavior visible. The
> trade-off is that row mapping and SQL maintenance are manual.

### How do you prevent two owners assigning the same booking?

> The assignment service starts a transaction, locks the booking row with
> `SELECT ... FOR UPDATE`, checks that the current state is assignable, then
> conditionally updates it. A second request waits for the lock and then sees
> the new state, so it cannot make the same booking transition again. There is
> also an integration test for concurrent assignment.

### Why is status validation in Java if the UI already hides invalid buttons?

> The browser is not a trusted boundary. `StatusTransition` is the canonical
> rule used by server-side operations, so a direct or stale API request is
> rejected even if it bypasses the UI.

### How do you avoid money precision bugs?

> I parse decimal strings as `BigDecimal`, store monetary columns as
> `DECIMAL(10,2)`, and centralize fare, commission, completion, and payment
> status calculations in Java. I do not use `double` for financial arithmetic.

### Why are payment records append-only?

> Editing a payment would erase the original record of what was received. A
> reversal preserves the original and records the correction, link, and reason.
> The service locks the booking and checks the projected balance before
> inserting.

### How do you keep public status checks private?

> The customer supplies both a reference and phone. The API returns only
> status/date, and uses the same not-found error for an unknown reference or a
> phone mismatch. Attempts are rate-limited. The page never exposes driver or
> financial information.

### How are schema changes safe for existing bookings?

> The base schema uses `CREATE TABLE IF NOT EXISTS`, and the startup migrations
> query `information_schema` before adding missing columns. The migrations
> preserve existing rows and legacy tables. For a larger production system, I
> would move this into Flyway or Liquibase with explicit migration versions.

### What would you improve before scaling?

> I would first replace process-local rate limits with a distributed limiter,
> make booking references collision-proof, check driver/vehicle schedule
> overlaps, and formalize schema migration and backup/restore procedures. I
> would also add production monitoring and define a consistent business time
> zone.

### Does the app send WhatsApp messages or process card payments?

> No. It builds pre-filled WhatsApp URLs/messages for the owner or customer to
> open. Payments are manually recorded in an append-only ledger; there is no
> payment gateway or webhook integration.

## 14. Suggested demo sequence

For a short interview demonstration:

1. Submit a future-dated customer booking and show the generated reference.
2. Sign in as owner and find the request using the date/status filters.
3. Accept it, optionally create a privacy-safe community post, and mark it
   posted.
4. Assign a saved driver or enter per-trip details and an agreed fare.
5. Record payout and complete the trip with actual end time and trip costs.
6. Show the computed bill, commission, and driver amount owed.
7. Add a partial customer payment, then the balance payment; show the calculated
   payment status and balance.
8. Open the printable invoice and monthly report/CSV.
9. Show public status lookup and explain the deliberately limited response.
10. If time allows, show status history, upcoming reminders, or one-time
    feedback flow.

Do not use production customer data in a demo. Use a dedicated test database
and synthetic names, numbers, and trip details.

## 15. Key code entry points

- Application entry: `src/main/java/com/lnt/ridedesk/RideDeskApplication.java`
- Security policy: `src/main/java/com/lnt/ridedesk/config/SecurityConfig.java`
- Booking validation/service: `src/main/java/com/lnt/ridedesk/booking/BookingValidator.java`,
  `BookingService.java`, and `BookingController.java`
- Status policy and commission: `src/main/java/com/lnt/ridedesk/booking/StatusTransition.java`
  and `CommissionCalculator.java`
- Assignment/completion: `src/main/java/com/lnt/ridedesk/admin/AssignmentService.java`
  and `TripCompletionService.java`
- Financial calculations: `src/main/java/com/lnt/ridedesk/booking/TripCompletionCalculator.java`
  and `src/main/java/com/lnt/ridedesk/admin/CustomerPaymentCalculator.java`
- Database schema: `src/main/resources/db/schema.sql`
- Owner UI: `src/main/resources/static/admin/dashboard.html` and
  `dashboard.js`
- Public UI: `src/main/resources/static/index.html`, `booking.js`, and
  `style.css`
- Existing implementation/setup details: [`README.md`](../README.md)
