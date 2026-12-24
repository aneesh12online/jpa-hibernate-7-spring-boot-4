# JPA and Hibernate 7 on Spring Boot 4: companion code

Code for the book *JPA and Hibernate 7 on Spring Boot 4* by Aneesh.
Every performance claim in the book is backed by a test in this repository that counts SQL statements.

**Versions:** Spring Boot 4.2.1, Spring Data 2026.1.1, Hibernate ORM 7.4.18, Jakarta Persistence 3.2, PostgreSQL 16, Flyway 12, Testcontainers 2.0.5, JDK 21 (Java 17+ works).

## Prerequisites

1. A JDK (21 recommended). The Maven wrapper is included, so you do not need to install Maven.
2. A PostgreSQL 16 server with an empty database named `bookshop` and a user that can create tables.
   - With Docker: `docker compose -f infra/compose.yaml up -d`
   - Without Docker: `createdb -U postgres bookshop`
3. If your credentials differ from `postgres` / `postgres`, set `DB_URL`, `DB_USER` and `DB_PASSWORD` (see `.env.example`).

## Run

```bash
./mvnw test        # Windows: mvnw.cmd test
```

The tests clean all tables before each test, so use a database you do not mind emptying.
`Ch20TestcontainersTest` starts its own PostgreSQL in Docker and is skipped automatically when Docker is not available.

## Chapter to test map

| Chapter | Topic | Test class |
|---|---|---|
| 3 | Persistence context, flush, dirty checking | `Ch03PersistenceContextTest` |
| 4 to 6 | Mapping, relationships, inheritance, soft delete, auditing | `Ch04to06MappingTest` |
| 7 to 10 | Repositories, HQL, projections, Specifications | `Ch07to10QueryingTest` |
| 11 to 13 | Measuring, N+1, lazy loading | `Ch11to13FetchingTest` |
| 14 to 16 | Batching, bulk updates, caching, pagination | `Ch14to16ScaleTest` |
| 17 | Transactions | `Ch17TransactionsTest` |
| 18 and 19 | Locking and concurrency problems | `Ch18to19ConcurrencyTest` |
| 20 | Slice tests and Testcontainers | `Ch20DataJpaSliceTest`, `Ch20TestcontainersTest` |
| 21 | Migrations and indexes | `Ch21MigrationsTest` |
| 22 | Pool and production settings | `Ch22ProductionTest` |

Main code: `bookshop/src/main/java/dev/bookshop` (`domain`, `repo`, `service`). The schema is in `bookshop/src/main/resources/db/migration`.

## License

MIT, see `LICENSE`.
