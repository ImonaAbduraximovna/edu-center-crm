# Edu Center CRM

[![CI](https://github.com/ImonaAbduraximovna/edu-center-crm/actions/workflows/ci.yml/badge.svg)](https://github.com/ImonaAbduraximovna/edu-center-crm/actions/workflows/ci.yml)

Backend for a training center with many groups: timetable without room or teacher clashes, enrollment with seat limits, attendance registers, tuition with discounts and fair proration, debtor lists and teacher payroll.

Java 21 · Spring Boot 3 · PostgreSQL · Flyway · Spring Security (JWT) · Testcontainers

> Portfolio project, modelled on how language and IT centers in Tashkent actually run: groups meet on fixed weekdays, students pay monthly, and teachers get a share of what their groups bring in.

## What it does

| Area | Features |
|---|---|
| Catalog | Rooms with capacity, teachers with their payroll share, courses with a monthly fee |
| Timetable | Groups meet on chosen weekdays at a fixed time; a room or teacher can never be booked into two groups at once |
| Enrollment | Seats limited by room capacity, one active seat per student per group, rejoining later is allowed, leaving keeps history |
| Attendance | Teacher marks a lesson's register, can correct it, cannot mark future lessons or days without a lesson; monthly sheet with attendance rate |
| Tuition | Monthly fee with a per-student discount, prorated by lessons when a student joins or leaves mid-month; part payments; no overpaying |
| Debts | Per-student balance month by month, and a debtors list with parent phone numbers for the front desk |
| Payroll | Monthly report: tuition collected, each teacher's share, and the center's income |
| Roles | `ADMIN` runs everything · `MANAGER` handles students, enrollment and payments · `TEACHER` sees only their own groups and marks attendance |

## Design decisions

**Proration counts lessons, not calendar days.** A student who joins a Mon/Wed/Fri group on the 17th of a month with 14 lessons, 7 of them still ahead, pays half. The rule lives in `FeeCalculator`, which is plain Java and covered by unit tests with worked examples. The discount is applied first and the result is rounded to whole som.

**Concurrency is handled where money and seats are at stake.**
- Creating a group locks the room and teacher rows, so two managers cannot schedule clashing groups at the same moment.
- Enrolling locks the group row, so the last free seat cannot be sold twice; a partial unique index (`WHERE status = 'ACTIVE'`) backs this up in the database.
- Taking a payment locks the enrollment, so two cashiers cannot both accept the last payment for a month.

**Scheduling rules are plain Java.** `WeeklySlot` knows whether two timetables clash, which dates are lesson days and how many lessons fall in a month. The services only load data and apply it.

**Payments are append-only.** A payment is never edited; balances are always computed from the payments, so there is one source of truth.

**Same foundations as a production service:** Flyway-owned schema with database `CHECK` constraints, Hibernate in `validate` mode, optimistic locking, JWT with role claims, method-level security, RFC 7807 errors, injected `Clock` in the center's time zone.

## API overview

| Method | Path | Who |
|---|---|---|
| POST | `/api/auth/login` | anyone |
| POST | `/api/users` | admin |
| GET, POST | `/api/rooms`, `/api/teachers`, `/api/courses` | write: admin |
| POST | `/api/groups` | admin |
| GET | `/api/groups`, `/api/groups/{id}` | staff (teachers: own groups) |
| POST | `/api/groups/{id}/enrollments` | admin, manager |
| POST | `/api/enrollments/{id}/leave` | admin, manager |
| PUT | `/api/groups/{id}/attendance?date=` | teacher of the group, admin |
| GET | `/api/groups/{id}/attendance?month=2026-12` | teacher of the group, staff |
| GET, POST | `/api/students`, `/api/students/{id}/balance` | admin, manager |
| POST | `/api/payments` | admin, manager |
| GET | `/api/reports/debtors`, `/api/reports/monthly?month=` | admin |

Interactive docs: `http://localhost:8080/swagger-ui.html`. Ready-made requests are in [`http/edu-center.http`](http/edu-center.http).

## Run it

```bash
docker compose up --build
```

or, with only the database in Docker:

```bash
docker compose up -d db
mvn spring-boot:run
```

Log in with `admin` / `admin12345` (set `ADMIN_USERNAME`, `ADMIN_PASSWORD` and `JWT_SECRET` for any real environment).

## Tests

```bash
mvn verify
```

- Unit tests: timetable clashes, lesson counting, fee proration and discounts.
- An integration test runs a month at the center against a real PostgreSQL 16 (Testcontainers): room and teacher clashes, a full group, duplicate enrollment, the teacher's register and its limits, payments and overpayment, the debtors list and the payroll report.

CI runs the full suite on every push.

## Project layout

```
src/main/java/uz/imona/educenter
├── attendance   lesson registers and monthly sheets
├── auth         users, roles, JWT login
├── catalog      rooms, teachers, courses
├── common       errors and paging
├── config       security, clock, OpenAPI
├── group        groups, timetable, enrollment
├── payment      tuition, proration, balances
├── report       debtors and monthly payroll
└── student      student records
```
