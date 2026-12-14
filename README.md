# LnT RideDesk

A booking and trip management system for a Bangalore cab business.
Customers book on the website. The owner accepts requests, assigns a driver and car, and tracks each trip through to completion.

---

## The problem

The business was taking bookings by phone and WhatsApp and tracking them in a notebook. There was no way to see all open bookings in one place, reliably record the driver and vehicle details for each trip, or keep a record of completed trips.

LnT RideDesk replaces the notebook with a web application the owner can open on any device.

---

## Features

| Phase | What was built |
|---|---|
| 1 | Project setup, MySQL schema, database connection |
| 2 | Customer booking form, validation, booking reference, WhatsApp button |
| 3 | Owner login (BCrypt, session), booking list with date and status filters |
| 4 | Accept / reject / cancel bookings; retain legacy driver and vehicle records |
| 5 | Assign driver and car, mark trips complete, WhatsApp messages for driver and customer |
| 8 | Post bookings to a WhatsApp community with an editable, customer-private draft; manage POSTED status |
| 9 | Assign typed driver/vehicle details per trip, manage a unified saved-driver directory, prevent duplicate assignment |
| 10 | Complete assigned trips with validated actual end time, extra charges, pass-through costs, and shared bill/commission calculations |
| 11 | Append-only customer payments, reasoned reversals, calculated payment status, and driver settlements |
| 12 | Owner-only printable invoices, monthly reports, and formula-safe CSV exports |
| 13 | Configurable unfilled-job alerts, upcoming-trip reminders, and transactional status history |
| 14 | Saved-driver trip history and notes, repeat-customer lookup/rebooking, and customer anonymization |
| 15 | Public status checks, one-use feedback links, and booking-form spam protections |

---

## Tech stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.2, Spring Web, Spring Security, Spring JDBC |
| Database | MySQL 8 via JDBC (JdbcTemplate — no JPA) |
| Frontend | Plain HTML, CSS, JavaScript (no framework) |
| Build | Maven |
| Security | BCrypt password hashing, session-based auth, CSRF tokens on all owner actions |

---

## Project structure

```
src/main/
├── java/com/lnt/ridedesk/
│   ├── admin/          ← owner dashboard: booking, driver, vehicle, assignment controllers
│   ├── auth/           ← JdbcUserDetailsService (loads owner from DB)
│   ├── booking/        ← public booking API, status transition rules
│   ├── config/         ← SecurityConfig, DatabaseConfig, AppConfigController
│   └── setup/          ← owner setup and additive schema migration
└── resources/
    ├── db/schema.sql   ← creates core tables and assignment/completion fields
    ├── static/         ← customer booking form (HTML/CSS/JS)
    │   └── admin/      ← owner dashboard (HTML/CSS/JS)
    └── application.properties
```

---

## Setup

### Prerequisites

- Java 17 or later
- MySQL 8
- Maven 3.6 or later

### 1. Create the database

```sql
CREATE DATABASE ridedesk;
```

On startup, schema initialization creates the optional `saved_drivers` table, and the
Phase 9 migration adds nullable per-trip driver/vehicle detail columns to existing
bookings. Neither step deletes or rewrites rows in `drivers` or `vehicles`, and legacy
booking IDs remain intact.

The saved-driver migration adds nullable vehicle fields, an active status, and unique
indexes for saved-driver phone and vehicle number. Legacy drivers are imported into
the current Drivers directory by phone; an existing saved-driver entry keeps its name
and vehicle pair while its active status is synchronized. Legacy vehicle rows and
historical booking links are not changed, and no permanent driver/vehicle link is
guessed from trip history. Imported drivers without a saved vehicle appear with the
vehicle unset and must be edited before they can be assigned. The old `drivers` and
`vehicles` tables remain intact.

### 2. Set environment variables

Copy `.env.example` to `.env` and fill in your values:

```
DB_URL=jdbc:mysql://localhost:3306/ridedesk
DB_USERNAME=root
DB_PASSWORD=your_mysql_password

OWNER_USERNAME=owner
OWNER_PASSWORD=your_strong_password

WHATSAPP_NUMBER=919000000000
PUBLIC_BASE_URL=https://your-public-domain.example
```

> `WHATSAPP_NUMBER` is the business WhatsApp number customers and drivers will be messaged on.
> Format: country code followed by the number, no `+`, no spaces. For India: `91` then 10 digits.
> `PUBLIC_BASE_URL` is the externally accessible app URL used when generating feedback links. Set it in production; the local default is `http://localhost:8080`.

> `OWNER_USERNAME` and `OWNER_PASSWORD` are only needed on the **first run**.
> The app creates the owner account, hashes the password with BCrypt, and stores it in MySQL.
> After that you can remove `OWNER_PASSWORD` from your environment.

### 3. Load the variables and run

**Windows (PowerShell):**

```powershell
$env:DB_URL         = "jdbc:mysql://localhost:3306/ridedesk"
$env:DB_USERNAME    = "root"
$env:DB_PASSWORD    = "your_mysql_password"
$env:OWNER_USERNAME = "owner"
$env:OWNER_PASSWORD = "your_strong_password"
$env:WHATSAPP_NUMBER = "919000000000"
$env:PUBLIC_BASE_URL = "https://your-public-domain.example"

mvn spring-boot:run
```

**Linux / macOS:**

```bash
export DB_URL="jdbc:mysql://localhost:3306/ridedesk"
export DB_USERNAME="root"
export DB_PASSWORD="your_mysql_password"
export OWNER_USERNAME="owner"
export OWNER_PASSWORD="your_strong_password"
export WHATSAPP_NUMBER="919000000000"
export PUBLIC_BASE_URL="https://your-public-domain.example"

mvn spring-boot:run
```

### 4. First login

Open `http://localhost:8080/admin/login` and sign in with the username and password you set in step 2.

The customer booking form is at `http://localhost:8080`.

---

## Flow diagrams

### Customer booking flow

```
Customer opens http://localhost:8080
         │
         ▼
Fills booking form:
  name · phone · trip type · pickup · drop · date/time · car type
         │
         ▼
Validation (client + server):
  required fields · 10-digit phone · future date
         │
    ┌────┴─────┐
  FAIL        PASS
    │            │
  Show         POST /api/bookings
  errors         │
               Save as REQUESTED
               Generate reference RD-YYYYMMDD-NNNN
                 │
               Show reference + WhatsApp button
                 │
               Customer taps WhatsApp →
               opens wa.me with pre-filled message
               (sending is not confirmed by the app)
```

### Owner assignment flow

```
Owner logs in → /admin/dashboard
         │
         ▼
Sees booking list (filterable by date and status)
         │
         ├── REQUESTED → Accept or Reject
         │
         ├── ACCEPTED  → Cancel, Mark Posted, or Assign
         │                   │
         │                 POSTED → Withdraw or Assign
         │                              │
         │                    Opens assign form:
         │                    select a saved driver (vehicle is locked)
         │                    or type a new driver and vehicle
         │                              │
         │                    PATCH /api/admin/bookings/{id}/assign
         │                              │
         │              ┌───────────────┴───────────────┐
         │          Transaction begins (@Transactional)
         │              │
         │          Lock booking row (SELECT FOR UPDATE)
         │              │
         │          Validate:
         │            booking still ACCEPTED or POSTED
         │            required contact/vehicle details
         │              │
         │          Conditional update → ASSIGNED
         │          Transaction commits
         │                    │
         └── ASSIGNED → Complete  (→ COMPLETED)
                      → Cancel    (→ CANCELLED)
                      → WhatsApp driver / customer
```

---

## Preventing duplicate assignment

Assignment locks the booking row inside one database transaction:

```sql
SELECT ... FROM bookings WHERE id = ? FOR UPDATE
```

The conditional update accepts only `ACCEPTED` or `POSTED` rows. If two requests race for the same booking, one commits the assignment; the other waits for the row lock, sees the updated status, and is rejected. Trip end times are not required and driver/car time-overlap checks are not performed.

The concurrent integration test uses a separate MySQL database whose name contains `_test`. Set `TEST_DB_URL`, `TEST_DB_USERNAME`, and (if needed) `TEST_DB_PASSWORD`, then run:

```powershell
$env:TEST_DB_URL = "jdbc:mysql://localhost:3306/ridedesk_test"
$env:TEST_DB_USERNAME = "your-test-database-user"
$env:TEST_DB_PASSWORD = "your-test-database-password"
mvn clean test
```

The test inserts a uniquely named booking and removes only that row afterward. It never uses the application’s configured business database.

The full test run includes opt-in MySQL concurrency tests; setting the test variables
prevents them from being skipped. Never point `TEST_DB_URL` at the business database.

Existing `drivers` and `vehicles` tables and rows remain untouched. New assignments store only the driver name/phone and vehicle number/model on the booking; legacy booking IDs and old assignment data remain available for existing records.

Saved-driver records keep the driver's name, phone, vehicle number, and model together.
Phone and vehicle number are unique within this list. Selecting a saved driver fills
and locks the associated vehicle; use **Edit saved driver's vehicle** to change it.
Manual details that reuse another saved driver's phone or vehicle number are rejected.

---

## Payout and commission

The owner can set or edit a driver payout when a booking is `ACCEPTED`, `ASSIGNED`,
`COMPLETED`, or `POSTED`. Before Phase 10 completion, commission is calculated in Java
as **agreed fare − driver payout**. On a trip completed through Phase 10, commission
also includes extra customer charge and extra driver pay; see [Completing trips](#completing-trips).
Outstation bata, toll, and parking do not reduce commission. The owner-only
`PATCH /api/admin/bookings/{id}/payout` response includes the calculated commission
when an agreed fare is available. The dashboard displays this server value instead of
calculating commission in JavaScript.

## Completing trips

Only an `ASSIGNED` booking can be completed, through the dedicated completion action;
the generic status endpoint cannot bypass its validation. Completion requires a driver
payout. If an agreed fare is already saved, it cannot be changed in the completion form.
For older assigned bookings with no agreed fare, the owner can enter it once during
completion, and it is saved atomically with the completion.

The owner records actual end time, extra customer charge, extra driver pay, toll,
parking, and outstation bata days. End time must be after pickup and not in the future;
amounts and bata days cannot be negative. Amounts use `DECIMAL(10,2)` and Java
`BigDecimal`.

The shared Java calculator computes:

- Final bill = agreed fare + extra customer charge + toll + parking + total bata
- Total bata = saved per-day outstation bata × bata days
- Commission = (agreed fare + extra customer charge) − (driver payout + extra driver pay)

Toll, parking, and bata are pass-throughs excluded from commission. The dashboard
shows final bill and commission, highlighting negative commission. Legacy completed
bookings without the new completion fields retain their existing data; their missing
actual end time distinguishes them from trips completed with the Phase 10 flow.

For completed bookings that have no Phase 10 completion fields, the dashboard offers
**Add Trip Details**. It preserves any existing agreed fare and driver payout, requires a reason,
and records the before/after values in an audit table in the same transaction. The
shared calculators are reused, and the backfill is rejected if it would make customer
payments exceed the final bill or change an already-paid driver settlement. It does
not reopen the booking or permit overwriting existing completion details.

## Customer payments and driver settlement

Customer payments are stored as append-only ledger entries: `ADVANCE`, `BALANCE`, or
`REFUND`, with amount, method, date, and optional short note. Entries cannot be edited
or deleted. To correct a mistake, add a reversing entry linked to the original and
provide a reason; the original remains visible and the reversal has the opposite
effect in the ledger.

Payment status is calculated in Java, not stored. It compares net customer receipts
(advances and balance payments less refunds/reversals) with the agreed fare before
completion, or the final bill after completion. A missing agreed fare/final bill makes
the due unavailable and blocks payment entry rather than guessing. New collections
that exceed the amount due are rejected. Rejected bookings cannot receive payments;
cancelled bookings accept refunds only.

Completed trips also show driver amount owed, calculated as driver payout + extra
driver pay + toll + parking + bata. New completions start with a pending settlement;
the owner records the paid date and method when the full amount is paid. A paid
settlement prevents later payout changes that would alter the settled amount.

Payment and driver settlement tables are added with `CREATE TABLE IF NOT EXISTS`;
existing booking data is not rewritten. Existing completed bookings without Phase 10
completion details retain an unavailable due/driver amount rather than receiving
guessed financial values. Commission continues to come from the existing Java
calculators and is independent of customer payment entries.

## Invoices, monthly reports, and CSV export

The owner-only Reports page lets the owner choose a month (based on pickup date) and
view booking counts by status, completed-trip revenue, commission, pass-through
amounts, outstanding balances, cancellations, package/source totals, and trips per
driver. It reuses the Java completion, commission, and payment calculators.

Completed trips have a printable invoice at `/admin/invoices/{bookingId}`. It reads
the business name/contact from owner settings, itemizes agreed fare, extra charge,
toll, parking, and bata, and shows the final bill, payments received, and balance.
It omits driver phone and owner commission. Tax is not calculated; the invoice
prompts the owner to determine whether tax applies.

The monthly CSV is UTF-8 with a byte-order mark and quoted cells. Cells beginning
with `=`, `+`, `-`, or `@` are prefixed to reduce spreadsheet formula injection risk.
Use the Reports page export button; the owner-only API is
`GET /api/admin/reports/monthly.csv?month=YYYY-MM`.

## Alerts, upcoming trips, and status history

The dashboard prioritizes POSTED jobs that have remained unassigned past the
owner-configured threshold, or have a pickup within two hours. The threshold is
stored in owner settings and can be set from 0 to 10,080 minutes. The overdue clock
starts at the latest transition to POSTED, not at initial booking creation.

The Upcoming page shows assigned trips in the next 24 hours and offers pre-filled
WhatsApp reminders for the driver and customer. Status changes, assignment, and
completion write an append-only event (from/to status, timestamp, owner username,
and optional note) in the same database transaction as the change. The dashboard
shows each booking's status history.

## Driver history and customer privacy

Saved-driver history shows completed trips, cancellations after assignment, the
latest applicable trip date, and an owner-only note limited to 500 characters.
The customer directory finds past bookings by phone and can prefill a rebooking.
Anonymizing a phone removes the matching customer phone and replaces the name with
`Anonymized` across matching bookings while retaining trip dates and financial
records. The operation is owner-only and cannot be undone through the app.

## Public status, feedback, and spam protections

Customers can check a booking using its reference and phone number; the response
contains only status and trip date. A wrong reference and a wrong phone produce the
same not-found response. After completion, the owner can issue a feedback link with
a cryptographically random, one-use token that expires after seven days. Only its
hash is stored. Feedback accepts a rating from 1 to 5 and a comment of up to 500
characters; only the owner can view submitted feedback.

The public booking form includes a hidden honeypot and server-side field-length
limits. In-memory limits are 5 bookings per hour per IP and valid phone, 10 public
status checks per minute per IP, 30 feedback-link reads per minute per IP, and 5
feedback submissions per hour per IP. These counters are process-local: they reset
when the app restarts and are not shared across multiple app instances. Public
booking and feedback submissions require CSRF tokens.

---

## API summary

| Method | Path | Access | Purpose |
|---|---|---|---|
| `POST` | `/api/bookings` | Public | Submit a booking from the website |
| `GET` | `/api/config` | Public | WhatsApp number for the booking form |
| `GET` | `/api/csrf` | Public | CSRF token for the login form |
| `GET` | `/api/admin/bookings` | Owner | List bookings (filter by date, status) |
| `PATCH` | `/api/admin/bookings/{id}/status` | Owner | Change booking status |
| `PATCH` | `/api/admin/bookings/{id}/assign` | Owner | Assign per-trip driver and vehicle details |
| `PATCH` | `/api/admin/bookings/{id}/payout` | Owner | Set payout and return calculated commission |
| `PATCH` | `/api/admin/bookings/{id}/complete` | Owner | Complete an assigned trip and return final bill/commission |
| `GET` | `/api/admin/bookings/{id}/payments` | Owner | List append-only customer payments and calculated status |
| `POST` | `/api/admin/bookings/{id}/payments` | Owner | Record a customer payment |
| `POST` | `/api/admin/bookings/{id}/payments/{paymentId}/reverse` | Owner | Add a reasoned reversing entry |
| `POST` | `/api/admin/bookings/{id}/driver-payment` | Owner | Record full driver settlement as paid |
| `GET` | `/api/admin/reports/monthly?month=YYYY-MM` | Owner | Generate monthly report |
| `GET` | `/api/admin/reports/monthly.csv?month=YYYY-MM` | Owner | Export monthly trips as CSV |
| `GET` | `/api/admin/bookings/{id}/invoice` | Owner | Get completed-trip invoice data |
| `GET` | `/api/admin/bookings/{id}/history` | Owner | Read append-only status history |
| `POST` | `/api/admin/bookings/{id}/completion-corrections` | Owner | Add missing details to an older completed booking with a reason and audit record |
| `GET` | `/api/admin/bookings/{id}/completion-corrections` | Owner | Read completion correction audit history |
| `GET` | `/api/admin/upcoming-trips` | Owner | List assigned trips in the next 24 hours |
| `GET` | `/api/admin/saved-drivers/{phone}/history` | Owner | Read saved-driver trip history |
| `PUT` | `/api/admin/saved-drivers/{phone}/note` | Owner | Save an owner-only driver note |
| `GET` | `/api/admin/customers?phone=...` | Owner | Find past bookings by customer phone |
| `POST` | `/api/admin/customers/{phone}/anonymize` | Owner | Anonymize customer details while retaining financial data |
| `POST` | `/api/admin/bookings/{id}/feedback-link` | Owner | Issue a one-use feedback link for a completed trip |
| `GET` | `/api/admin/bookings/{id}/feedback` | Owner | Read submitted feedback |
| `GET` | `/api/admin/settings` | Owner | Read business settings and alert threshold |
| `PUT` | `/api/admin/settings` | Owner | Update business settings and alert threshold |
| `POST` | `/api/public/booking-status` | Public | Check status using booking reference and phone |
| `GET` | `/api/feedback/{token}` | Public | Validate a feedback token and load the prompt |
| `POST` | `/api/feedback/{token}` | Public | Submit one-time trip feedback |
| `GET` | `/api/admin/bookings/{id}/community-post` | Owner | Build a community-post draft without customer contact details |
| `GET` | `/api/admin/bookings/{id}/whatsapp` | Owner | Pre-filled WhatsApp messages |
| `GET` | `/api/admin/drivers` | Owner | List drivers |
| `POST` | `/api/admin/drivers` | Owner | Add a driver |
| `PUT` | `/api/admin/drivers/{id}` | Owner | Edit a driver |
| `GET` | `/api/admin/vehicles` | Owner | List vehicles |
| `POST` | `/api/admin/vehicles` | Owner | Add a vehicle |
| `PUT` | `/api/admin/vehicles/{id}` | Owner | Edit a vehicle |
| `GET` | `/api/admin/saved-drivers` | Owner | List the unified driver directory |
| `POST` | `/api/admin/saved-drivers` | Owner | Add a driver and required vehicle |
| `PUT` | `/api/admin/saved-drivers/{phone}` | Owner | Edit driver, vehicle, and active status |
| `PUT` | `/api/admin/saved-drivers/{phone}/vehicle` | Owner | Edit a saved driver's vehicle during assignment |

The legacy driver and vehicle endpoints remain available, but the owner dashboard
uses the unified saved-driver directory and no longer shows a separate Vehicles tab.

---

## Status flow

```
REQUESTED → ACCEPTED or REJECTED
ACCEPTED  → POSTED, ASSIGNED, or CANCELLED
POSTED    → ACCEPTED (withdraw) or ASSIGNED
ASSIGNED  → COMPLETED or CANCELLED
```

All transitions are enforced in `StatusTransition.java`. The UI only shows valid buttons, but the server rejects invalid transitions independently — a direct API call with a wrong transition returns 400.

From `ACCEPTED` or `POSTED`, the owner can build an editable WhatsApp community-post draft and copy it. The draft includes trip/package, pickup and drop areas, pickup date/time, car type, driver payout, outstation bata, and toll/parking note. It deliberately excludes customer name and phone. Copying does not mark the booking as posted; the owner explicitly marks it `POSTED` only after publishing. A posted booking can be withdrawn back to `ACCEPTED` or assigned.

---

## Deployment — Railway

[Railway](https://railway.app) is the simplest way to deploy this app without managing a server.

### Steps

1. Push the project to a GitHub repository (`.env` is in `.gitignore` — it will not be pushed)
2. Create a new project on Railway and connect the GitHub repository
3. Add a **MySQL** plugin from the Railway dashboard — it sets `DATABASE_URL` automatically
4. Set the environment variables in the Railway dashboard:

   ```
   DB_URL          (use the value Railway gives you for the MySQL plugin)
   DB_USERNAME
   DB_PASSWORD
   OWNER_USERNAME
   OWNER_PASSWORD
   WHATSAPP_NUMBER
   ```

5. Railway builds the app with `mvn package` and runs the JAR — no Docker needed
6. Your app gets a public HTTPS URL

### Limits of the free tier

| Limit | Detail |
|---|---|
| Hours | 500 hours/month — enough for a demo, not for 24/7 use |
| Sleep | The app sleeps after inactivity; the first request after a sleep takes a few seconds |
| Storage | 1 GB MySQL storage |
| Not suitable for | Real customer traffic, payment data, or anything that needs guaranteed uptime |

For a small real business moving beyond the free tier, a $5/month Railway Starter plan or a DigitalOcean $6/month droplet running the JAR directly are both reasonable next steps.

---

## Screenshots

> Add screenshots here after running the app.

| Screen | Description |
|---|---|
| `docs/booking-form.png` | Customer booking form on mobile |
| `docs/booking-success.png` | Booking reference and WhatsApp button |
| `docs/dashboard-bookings.png` | Owner dashboard — bookings tab |
| `docs/dashboard-assign.png` | Assignment form open on an ACCEPTED booking |
| `docs/dashboard-drivers.png` | Drivers tab |

---

## Licence

MIT — use freely, no warranty.
