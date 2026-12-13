<<<<<<< HEAD
# LnT RideDesk

A booking and trip management system for a Bangalore cab business.
Customers book on the website. The owner accepts requests, assigns a driver and car, and tracks each trip through to completion.

---

## The problem

The business was taking bookings by phone and WhatsApp and tracking them in a notebook. There was no way to see all open bookings in one place, no check to prevent the same driver being assigned twice at the same time, and no record of completed trips.

LnT RideDesk replaces the notebook with a web application the owner can open on any device.

---

## Features

| Phase | What was built |
|---|---|
| 1 | Project setup, MySQL schema, database connection |
| 2 | Customer booking form, validation, booking reference, WhatsApp button |
| 3 | Owner login (BCrypt, session), booking list with date and status filters |
| 4 | Accept / reject / cancel bookings, add and edit drivers and cars — status rules enforced in Java |
| 5 | Assign driver and car with overlap check, mark trips complete, WhatsApp buttons for driver and customer |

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
│   └── setup/          ← OwnerSetupRunner (creates owner account on first run)
└── resources/
    ├── db/schema.sql   ← creates the four tables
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

### 2. Set environment variables

Copy `.env.example` to `.env` and fill in your values:

```
DB_URL=jdbc:mysql://localhost:3306/ridedesk
DB_USERNAME=root
DB_PASSWORD=your_mysql_password

OWNER_USERNAME=owner
OWNER_PASSWORD=your_strong_password

WHATSAPP_NUMBER=919000000000
```

> `WHATSAPP_NUMBER` is the business WhatsApp number customers and drivers will be messaged on.
> Format: country code followed by the number, no `+`, no spaces. For India: `91` then 10 digits.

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
         ├── ACCEPTED  → Cancel  or  Assign
         │                              │
         │                    Opens assign form:
         │                    driver · car · end time
         │                              │
         │                    PATCH /api/admin/bookings/{id}/assign
         │                              │
         │              ┌───────────────┴───────────────┐
         │          Transaction begins (@Transactional)
         │              │
         │          Lock driver row  (SELECT FOR UPDATE)
         │          Lock vehicle row (SELECT FOR UPDATE)
         │              │
         │          Validate:
         │            car type matches booking
         │            end time after pickup
         │            driver and car active
         │              │
         │          Overlap check for driver
         │          Overlap check for car
         │              │
         │         ┌────┴────┐
         │       CLASH      PASS
         │         │          │
         │       400        UPDATE bookings → ASSIGNED
         │       error      Transaction commits
         │                    │
         └── ASSIGNED → Complete  (→ COMPLETED)
                      → Cancel    (→ CANCELLED)
                      → WhatsApp driver / customer
```

---

## Clash-check explained

### The business rule

A driver or car cannot have two trips with overlapping times.

### How two windows can overlap

Two time windows **overlap** when neither ends before the other starts:

```
Window A:  |===========|
Window B:       |===========|
           ↑             ↑
       A starts       B ends
No overlap only if:  A ends ≤ B starts  OR  B ends ≤ A starts
Overlap   if:   NOT (A_end ≤ B_start  OR  B_end ≤ A_start)
```

### The SQL

```sql
SELECT COUNT(*) FROM bookings
WHERE driver_id = ?          -- or vehicle_id = ?
  AND id != ?                -- exclude the booking being assigned
  AND status IN ('ACCEPTED', 'ASSIGNED')   -- ignore CANCELLED and COMPLETED
  AND NOT (expected_end_time <= ? OR pickup_time >= ?)
                 ↑ new trip's pickup      ↑ new trip's end
```

### Why concurrent requests are safe

The assignment runs inside `@Transactional`. Before the overlap check, the service runs:

```sql
SELECT * FROM drivers  WHERE id = ? FOR UPDATE
SELECT * FROM vehicles WHERE id = ? FOR UPDATE
```

`FOR UPDATE` acquires an exclusive row lock. If two requests try to assign the same driver or car at the same time, the second one **waits** at this line until the first transaction commits. When it unblocks, the first assignment is already committed and visible, so the overlap query returns count ≥ 1 and the second request is rejected with a 400 error.

This was verified by firing 10 pairs of simultaneous requests in each of two scenarios:

| Scenario | Description | Result |
|---|---|---|
| A | Same driver, two bookings, overlapping windows, different cars | 10/10 — exactly 1 succeeded each time |
| B | Same car, two bookings, overlapping windows, different drivers | 10/10 — exactly 1 succeeded each time |

---

## API summary

| Method | Path | Access | Purpose |
|---|---|---|---|
| `POST` | `/api/bookings` | Public | Submit a booking from the website |
| `GET` | `/api/config` | Public | WhatsApp number for the booking form |
| `GET` | `/api/csrf` | Public | CSRF token for the login form |
| `GET` | `/api/admin/bookings` | Owner | List bookings (filter by date, status) |
| `PATCH` | `/api/admin/bookings/{id}/status` | Owner | Change booking status |
| `PATCH` | `/api/admin/bookings/{id}/assign` | Owner | Assign driver, car, end time |
| `GET` | `/api/admin/bookings/{id}/whatsapp` | Owner | Pre-filled WhatsApp messages |
| `GET` | `/api/admin/drivers` | Owner | List drivers |
| `POST` | `/api/admin/drivers` | Owner | Add a driver |
| `PUT` | `/api/admin/drivers/{id}` | Owner | Edit a driver |
| `GET` | `/api/admin/vehicles` | Owner | List vehicles |
| `POST` | `/api/admin/vehicles` | Owner | Add a vehicle |
| `PUT` | `/api/admin/vehicles/{id}` | Owner | Edit a vehicle |

---

## Status flow

```
REQUESTED ──→ ACCEPTED ──→ ASSIGNED ──→ COMPLETED
     │              │            │
     └──→ REJECTED  └──→ CANCELLED ←──┘
```

All transitions are enforced in `StatusTransition.java`. The UI only shows valid buttons, but the server rejects invalid transitions independently — a direct API call with a wrong transition returns 400.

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
=======
# CabService
>>>>>>> f544554246bf59297999ce23b9cfeead9acc28a2
