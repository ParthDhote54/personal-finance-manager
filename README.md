# Personal Finance Manager — Secure REST API

**Java · Spring Boot · Spring Security · PostgreSQL · Docker**

A modular backend for tracking income and expenses, custom categories, savings goals and monthly/yearly financial reports. The API emphasizes user-scoped data access, monetary precision and maintainable feature boundaries.

[Frontend repository](https://github.com/ParthDhote54/personal-finance-manager-frontend) · [Postman collection](Personal_Finance_Manager.postman_collection.json) · [API test script](financial_manager_tests.sh)

## Engineering highlights

| Area | Result |
| --- | --- |
| API surface | Authentication, categories, transactions, savings goals and reports |
| Automated validation | **67 tests passed** — zero failures, errors or skips in hosted CI |
| Shared default categories | **99.9% fewer duplicated default rows** in a recorded 1,000-user design comparison |
| Monetary correctness | BigDecimal calculations |
| Access control | Session authentication and user-scoped repository queries |

The 67-test result comes from the [successful validation run](https://github.com/ParthDhote54/personal-finance-manager/actions/runs/48491856766) on the pre-merge commit `9acef3e`. The category comparison is a historical design experiment.

## Architecture

```mermaid
flowchart LR
    UI[Client / React frontend] --> SEC[Spring Security / Session]
    SEC --> CTRL[Feature controllers / DTOs]
    CTRL --> SVC[Feature services]
    SVC --> REPO[Spring Data JPA repositories]
    REPO --> DB[(PostgreSQL / H2 dev)]
```

The application is a modular monolith organized by feature: authentication, users, categories, transactions, goals and reports.

## Key engineering decisions

- **Session-based authentication:** Spring Security and BCrypt password hashing; HTTP-only session cookies.
- **IDOR prevention:** user-scoped repository methods such as `findByIdAndUser` and ownership checks restrict access to financial records.
- **Financial precision:** BigDecimal amounts and aggregations avoid binary floating-point monetary rounding.
- **Shared categories:** global defaults coexist with user-specific categories without copying all defaults per account.
- **API boundaries:** validated DTOs and centralized exception handling separate request handling from persistence.

## SQL performance study

A prior project benchmark reported **48.6 ms → 4.0 ms (12.2×)** on 100,000 transactions when replacing non-sargable date extraction predicates with indexed date ranges.

**Implementation in this revision:** monthly and yearly reports use half-open date ranges (`date >= startInclusive AND date < endExclusive`) with the existing composite index `(user_id, date)`. This preserves user scoping and avoids wrapping the indexed date column in extraction functions. Actual PostgreSQL planner decisions depend on the workload and statistics.

[Reproducible PostgreSQL comparison](benchmarks/report-query.sql) generates 100,000 synthetic rows in an isolated temporary table, checks equality of monthly/yearly aggregates and displays both execution plans. Run it against a disposable PostgreSQL database using `psql -v ON_ERROR_STOP=1 -f benchmarks/report-query.sql`. It does not modify application tables.

### Verified PostgreSQL 16 result

[Hosted validation run](https://github.com/ParthDhote54/personal-finance-manager/actions/runs/48491856766) on 10 December 2026, pre-merge commit `9acef3e`. Both monthly and yearly aggregate equivalence checks passed.

| Query | Extraction predicates | Indexed date range | Observed speedup |
| --- | ---: | ---: | ---: |
| Monthly | 2.664 ms | 0.112 ms | 23.8× |
| Yearly | 3.054 ms | 0.777 ms | 3.9× |

The monthly bitmap index scan returned 10,000 candidate rows before optimization and 80 after; the yearly scan returned 10,000 and 1,000 respectively. Both optimized plans included the date bounds in the composite index condition. These are single-run SQL execution times on a synthetic temporary table, not end-to-end API latency or a production guarantee. They are separate from the historical 12.2× measurement. Maven CI passed 67 tests with zero failures/errors/skips; its repository tests use H2, while the independent SQL comparison runs on PostgreSQL 16.

## REST API

| Method | Endpoint | Purpose |
| --- | --- | --- |
| POST | /api/auth/register | Create account |
| POST | /api/auth/login | Authenticate and establish session |
| POST | /api/auth/logout | End session |
| GET | /api/auth/me | Current user |
| POST | /api/auth/profile-image | Profile image |
| GET / POST | /api/categories | List or create categories |
| PUT | /api/categories/{id} | Update category |
| DELETE | /api/categories/{name} | Delete category |
| GET / POST | /api/transactions | List/filter or record transactions |
| PUT / DELETE | /api/transactions/{id} | Update or delete transaction |
| GET / POST | /api/goals | List or create goals |
| GET / PUT / DELETE | /api/goals/{id} | Read, update or delete goal |
| GET | /api/reports/monthly/{year}/{month} | Monthly summary |
| GET | /api/reports/yearly/{year} | Yearly summary |

Authenticate first, retain the session cookie, then use the protected API routes. Use the included Postman collection for request examples.

## Run locally

Requirements: JDK 17 or newer (the Maven build targets Java 17), Maven, and optionally Docker. The Docker image builds and runs on Java 21.

```bash
git clone https://github.com/ParthDhote54/personal-finance-manager.git
cd personal-finance-manager
mvn spring-boot:run
```

The default development profile uses H2. The application defaults to port 8080.

```bash
mvn test
mvn verify
```

The Maven configuration includes a JaCoCo instruction coverage threshold of 80%; this is a configured target, not a claim that the current build passes it.

### Docker

```bash
docker build -t personal-finance-manager .
docker run --rm -p 8080:8080 personal-finance-manager
```

For PostgreSQL, set `SPRING_PROFILES_ACTIVE=prod` along with `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD` for your environment. Keep credentials outside source control.

## Deployment

The existing project documentation records deployment on Render at [personal-finance-api-z3nk.onrender.com](https://personal-finance-api-z3nk.onrender.com). Availability has not been rechecked; free-tier cold starts may occur. See [Render configuration](render.yaml) and [Dockerfile](Dockerfile).

## Verification and limitations

The [test suite](src/test/java/com/personal/finance/manager) includes controller, service, repository and security/error integration checks. The source is a portfolio application, not an independently audited production financial service. The production profile currently uses Hibernate schema update; controlled migrations and additional operational review would be required for a hardened deployment.
