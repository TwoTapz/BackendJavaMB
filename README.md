# Cards Backend

[![Build and test](https://github.com/TwoTapz/BackendJavaMB/actions/workflows/build.yml/badge.svg)](https://github.com/TwoTapz/BackendJavaMB/actions/workflows/build.yml)

Java Spring Boot REST API for the Maybank Cards IT backend assignment. It manages credit card records in SQL Server, logs every request and response to a file, pages large lists, and calls a third-party exchange-rate API.

**Stack:** Java 25, Spring Boot 4.2, Spring Data JPA, Flyway, SQL Server, Maven, springdoc (Swagger UI).

## Quick start

The fastest way to run it needs only Docker. It starts the API and a SQL Server container, and creates `TESTDB` for you. No JDK or local SQL Server is needed.

1. Install Docker Desktop.
2. Copy `.env.example` to `.env` and set these values:
   ```
   DB_HOST=db
   DB_USERNAME=sa
   DB_PASSWORD=<a strong password: 8+ characters with upper case, lower case, a digit and a symbol>
   ```
3. Start it:
   ```
   docker compose --profile with-db up --build
   ```
   The SQL Server container is also reachable from your machine on port 1434 (not 1433, so it does not clash with a local SQL Server).
4. Open http://localhost:8080/ (small demo page) or http://localhost:8080/swagger-ui.html (API docs). To use Postman, import [`postman_collection.json`](postman_collection.json).

To use your own local SQL Server instead, see [Run on your machine](#run-on-your-machine).

## Assignment checklist

| Requirement | Where |
|---|---|
| Spring Boot application with a clear structure | Layered packages, see [Project structure](#project-structure) |
| APIs testable in Postman, with a collection | [`postman_collection.json`](postman_collection.json), 9 requests with assertions |
| Log request and response of every API to a file | `RequestResponseLoggingFilter` writes `logs/app.log` |
| MSSQL, database `TESTDB` | `application.yml`, schema in `db/migration/V1__create_cards.sql` |
| `@Transactional` on INSERT, UPDATE and GET | `CardService` (`readOnly = true` on GET) |
| GET with pagination, 10 per page | `GET /api/cards?page=0` |
| API that calls a third-party API | `GET /api/cards/{id}/limit-in?currency=USD` |

## Try it

- **Swagger UI:** http://localhost:8080/swagger-ui.html, use "Try it out" on any endpoint.
- **Postman:** import the collection and run it top to bottom. Request 1 saves `cardId` and `cardVersion` for the later requests. Every request has a before-request and an after-response script that log to the Postman Console and send an `X-Request-Id` header, which is also written to `logs/app.log`.
- **Browser:** http://localhost:8080/ lists, pages, creates, edits and converts cards. It is an optional extra, not part of the assignment.
- **curl:**
  ```
  curl "http://localhost:8080/api/cards?page=0"
  curl "http://localhost:8080/api/cards/1/limit-in?currency=USD"
  ```

![Postman runner: 9 requests, 33 tests, 0 errors](docs/postman-run.png)

## API

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/cards` | Create a card (INSERT). Returns 201 and a `Location` header. |
| PUT | `/api/cards/{id}` | Update a card (UPDATE). Send `version` to get a 409 on a stale update. |
| GET | `/api/cards/{id}` | Get one card. |
| GET | `/api/cards?page=0&sortBy=id&direction=asc` | Paged list, always 10 per page. `sortBy`: `id`, `holderName`, `creditLimit`, `createdAt`. |
| GET | `/api/cards/{id}/limit-in?currency=USD` | Calls [open.er-api.com](https://open.er-api.com) and returns the credit limit in another currency. |
| GET | `/actuator/health` | Health check. |

Example create request:

```json
{ "cardNumber": "4111111111111111", "holderName": "Test Holder", "creditLimit": 5000.00, "currency": "MYR" }
```

Errors use one format (RFC 9457 problem body): `{"title":"Not Found","status":404,"detail":"Card 9 was not found."}`. Validation errors add an `errors` object with one message per field.

## Design notes

- The full card number is never stored or returned, only a masked form like `************1111`.
- Credit limits are `BigDecimal`, stored as `DECIMAL(15,2)`.
- Every service method is `@Transactional`, and GET methods use `readOnly = true`.
- The conversion service is not transactional on purpose. The card read has its own short transaction, so no database connection stays open while waiting for the third party.
- The third-party call has a 2 s connect and 3 s read timeout. If it fails, the last known rate is used and the response says `"rateSource": "CACHED"`. With no earlier rate, the API returns 502 (bad answer) or 504 (timeout).
- Logs carry a request ID, also returned in the `X-Request-Id` header. Card numbers are masked, `Authorization` and cookie headers are redacted, and bodies are cut at 2000 characters.
- The `cards` table is created by a Flyway migration. Hibernate only validates it (`ddl-auto: validate`).
- Updates are checked with a version field, so two edits cannot silently overwrite each other.

## Project structure

```
src/main/java/com/maybank/cards
├── controller/   CardController
├── service/      CardService, CardLimitConversionService
├── repository/   CardRepository
├── entity/       Card, CardStatus
├── dto/          request and response objects
├── client/       ExchangeRateClient (third-party call)
├── config/       RequestResponseLoggingFilter, LogMasker, ExternalApiConfig
└── exception/    one error format for every API
src/main/resources/   application.yml, db/migration, static/index.html
src/test/java/        unit tests and MockMvc tests
```

## Run on your machine

Use this to run against your own SQL Server, as the assignment describes.

**Needs:** JDK 25 (or use Docker, below), and a local SQL Server with:
- SQL Server and Windows Authentication mode turned on (a SQL login is required, Windows login is not supported)
- TCP/IP enabled on port 1433

**1. Create the database and a login** (change the password):

```sql
CREATE DATABASE TESTDB;
CREATE LOGIN cardsapp WITH PASSWORD = 'choose-a-password', CHECK_POLICY = OFF;
USE TESTDB;
CREATE USER cardsapp FOR LOGIN cardsapp;
ALTER ROLE db_owner ADD MEMBER cardsapp;
```

**2. Configure.** Copy `.env.example` to `.env` and set `DB_USERNAME=cardsapp` and your `DB_PASSWORD`. Keep `DB_HOST=localhost`. `.env` is git-ignored.

**3. Run:**

```
mvnw.cmd spring-boot:run      (Windows)
./mvnw spring-boot:run        (macOS, Linux)
```

Flyway creates the table on start-up. The API is at http://localhost:8080 and logs are in `logs/app.log`.

**Or run the API in Docker against your local SQL Server.** Set `DB_HOST=host.docker.internal` in `.env`, then:

```
docker compose up --build
```

## Tests

```
mvnw.cmd test      (Windows)
./mvnw test        (macOS, Linux)
```

26 tests, no database needed: service logic (Mockito), controller behaviour and error format (MockMvc), the third-party client with a fake server (success, 502, 504, cached fallback), and log masking. GitHub Actions runs them on every push.

## Verified on

Windows 11, JDK 25, SQL Server 2022 Express, Docker Desktop. Checked in three ways: Maven against local SQL Server, Docker against local SQL Server, and Docker with the SQL Server container.
