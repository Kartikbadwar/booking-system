# Backend

Java 21, Spring Boot 4.1, Spring Security (JWT), Spring Data JPA, Flyway, PostgreSQL.

```
controller/  endpoints (/api/v1)      service/   business rules, transactions
repository/  Spring Data JPA          entity/    JPA entities
dto/         request/response         security/  JWT service + filter
config/      security, request id     scheduler/ releases expired holds, cleans tokens
exception/   errors + global handler  seed/      admin and demo data
```

## Data model
`users` 1-n `bookings` n-1 `movie_shows` n-1 `movies`, `movie_shows` n-1 `theatres`, `movie_shows` 1-n `show_seats` (each seat points to the booking that holds it), `bookings` 1-n `payments`.

## Profiles
| Profile | Use | Secrets |
|---|---|---|
| `dev` (default) | local run, demo data, Swagger | defaults in `application-dev.yml` |
| `prod` | Docker/servers, JSON logs, no Swagger | environment variables only |
| `test` | tests on H2 | in `application-test.yml` |

Required in prod: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` (Base64, 32+ bytes), `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `CORS_ORIGINS`.

## Commands
```bash
mvn spring-boot:run   # needs PostgreSQL (docker compose -f ../docker-compose.dev.yml up -d)
mvn verify            # all tests + coverage report: target/site/jacoco/index.html
```

## API (/api/v1)
| Method | Path | Access |
|---|---|---|
| POST | `/auth/register`, `/login`, `/refresh`, `/logout` | public |
| GET | `/movies?q=`, `/movies/{id}`, `/theatres?city=`, `/shows?movieId=&city=`, `/shows/{id}`, `/shows/{id}/seats` | public |
| POST/PUT/DELETE | `/movies`, `/movies/{id}` | ADMIN |
| POST | `/theatres`, `/shows` | ADMIN |
| POST | `/bookings` (hold seats), `/bookings/{id}/pay`, `/bookings/{id}/cancel` | logged in (owner) |
| GET | `/bookings`, `/bookings/{id}` | owner / ADMIN |
| GET | `/admin/bookings` | ADMIN |

Book: `POST /api/v1/bookings` with `{"showId":1,"seatIds":[11,12]}`. Pay: `POST /api/v1/bookings/5/pay` with `{"method":"UPI","idempotencyKey":"abc-123"}` (add `"simulateFailure": true` to test a decline).

## Measure your own numbers
1. **Double booking:** `BookingIntegrationTest.concurrentBookingsOfTheSameSeatNeverDoubleBook` (16 threads, 1 seat pair, exactly 1 winner). For a bigger run, use JMeter with 1000 users posting the same booking at once against the running app, then count `201` and `409` responses and check the seats in the database.
2. **Seat map speed:** `GET /api/v1/shows/{id}/seats` with JMeter (100 requests): note the average ms.
3. **Coverage and test count:** `mvn verify`, open the JaCoCo report.

| Metric | My result | Screenshot |
|---|---|---|
| Concurrent requests, double bookings | | |
| Seat map response time | | |
| Tests / coverage | | |
| Tables / endpoints | | |
