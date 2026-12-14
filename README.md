# CineBook: Movie Ticket Booking (Spring Boot + React)

Pick a movie, choose seats on a live seat map, hold them for 5 minutes, pay, done. Two people can never book the same seat.

```
backend/       Spring Boot 4.1, Java 21, Security + JWT, JPA, Flyway, PostgreSQL
frontend/      React 19 + Vite, served by nginx
docker-compose.yml        whole app (needs .env)
docker-compose.dev.yml    only PostgreSQL for local development
.github/workflows/ci.yml  tests + builds on every push
```

## Run everything
```bash
cp .env.example .env        # edit the passwords and JWT_SECRET
docker compose up --build
```
App: http://localhost:3000 (8 demo movies, 3 theatres, 16 shows). Admin login = `ADMIN_EMAIL` / `ADMIN_PASSWORD` from `.env`. Reset everything: `docker compose down -v`.

## Develop locally
```bash
docker compose -f docker-compose.dev.yml up -d     # PostgreSQL
cd backend  && mvn spring-boot:run                 # Swagger: http://localhost:8080/swagger-ui.html
cd frontend && npm install && npm run dev          # http://localhost:5173
```
Local admin: `admin@cinema.com` / `Admin@12345`.

## How booking works
1. The admin creates a theatre (rows x seats per row), a movie and a show. Creating a show generates its seat grid.
2. A customer opens the seat map (`AVAILABLE`, `HELD`, `BOOKED`) and selects up to 6 seats.
3. `POST /api/v1/bookings` **holds** the seats for 5 minutes. Each seat is claimed with one atomic `UPDATE ... WHERE status = 'AVAILABLE'`, so when many people click the same seat only one UPDATE succeeds. All seats of a booking are claimed in one transaction (all or nothing), in sorted order (no deadlocks).
4. The customer pays (simulated, idempotent). Seats become `BOOKED`.
5. Unpaid holds are released automatically by a scheduled job. A paid booking can be cancelled before the show starts: refund (simulated) and the seats go back on sale.

## Production practices included
- Flyway migrations own the schema (`backend/src/main/resources/db/migration`)
- `dev` / `prod` / `test` profiles; prod has no secret defaults and fails fast if one is missing
- Versioned API (`/api/v1`), JWT access + refresh tokens, roles, BCrypt, CORS from config
- Atomic seat claiming, transactional booking, idempotent payments, auto-release of expired holds
- Global error handling, validation, request ID in every log, JSON logs in prod, health probes, Prometheus metrics, graceful shutdown
- Unit + integration tests (real app and migrations on H2, including a concurrent double-booking test)
- Non-root Docker image, healthchecked database, GitHub Actions CI

## Frontend extras
- Seat map refreshes itself every 10 seconds and drops seats someone else just took
- Confirmed bookings show a booking reference (CB-000123) and a Print ticket button
- 404 page and footer
- Account page with change password (signs the user out of all devices afterwards)
- Admin dashboard (revenue, tickets sold, paid bookings, upcoming shows) and an upcoming-shows table
- QR code on confirmed tickets; a retried payment no longer sends a second e-mail
- Optional e-mail confirmation after payment (set MAIL_ENABLED=true and the MAIL_* values in `.env`; off by default)
- Admin can edit movies and add an optional poster image link (shown instead of the genre placeholder)

## Measure your numbers
Run `python scripts/measure.py` (Python 3 only, no installs) with the app running. It prints the double-booking count under 1,000 concurrent requests and the seat lookup time (add `--expiry` to time how fast expired holds are released). Write down what you really get.

## Guides
- [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md): get a live link, HTTPS and backup checklist

## Not included, to keep it simple
Real payment gateway, per-seat pricing, a waitlist, Testcontainers, tracing. Possible next steps.

## Testing
```
cd backend
mvn clean verify
```
- Unit tests (Mockito) and integration tests that start the real app on in-memory H2, including a concurrent double-booking test. No Docker needed.
- JaCoCo fails the build below 80% line coverage. The report is in `backend/target/site/jacoco/index.html`.
