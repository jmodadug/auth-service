# CLAUDE.md

Guidance for Claude Code (and new developers) working in this repo.

## What this is
`auth-service`: logins for the ride-hailing platform. Register and log in with an email or mobile number and a
password, issue access tokens (JWT, RS256) and rotating refresh tokens, log out. REST under `/v1/auth`, public keys
at `/.well-known/jwks.json`. Built from the trip-service template (same standards).

It owns **credentials only** (password hashes, roles, lockout, refresh tokens). Names and the rest of the profile
live in **account-service**, under the same user id (the token's `sub`). Other services don't call this one to
check a token: they validate it themselves with Spring Security's resource server and the JWKS URL.

Java 21 · Spring Boot 4.1 · Spring Security (resource server, BCrypt) · Nimbus JOSE · Gradle (wrapper) · PostgreSQL 17 · Liquibase · Lombok · springdoc

## Modules
| Module | What goes in it |
|---|---|
| `auth-service-contract` | Request/response records (`com.rideapp.auth.model`) and enums (`Role`). No Spring, no entities. |
| `auth-service-db-scripts` | Liquibase changelogs in `src/main/resources/db/changelog` (master XML + formatted-SQL files in `changes/`). |
| `auth-service` | The Spring Boot app: config, constants, controller, service, repository, entity, mapper, exception, security, util. |

## Commands
```bash
# needs PostgreSQL: database rideapp on localhost:5432 (login in application.yml or SPRING_DATASOURCE_* env vars)
./gradlew bootRun --args='--spring.profiles.active=local'   # API on :8083, Swagger at /swagger-ui.html
cicd/scripts/run-unit-tests.sh                              # all tests (needs the Postgres above)
./gradlew build                                             # compile + test + jars
```

## Rules
- Work on branch `feature-initial-code-setup` unless told otherwise; open a PR to `main` (CI runs on PRs).
- Passwords are stored only as BCrypt hashes (`PasswordEncoder`), refresh tokens only as SHA-256 hashes
  (`TokenHashing`). Never store, return or log a password, an access token or a refresh token value.
- The signing key is never in the repo. Real environments set `APP_AUTH_SIGNING_PRIVATEKEYPEM` (RSA, PKCS#8 PEM)
  from the secret store; `generate-if-missing` is only for the `local` profile and tests. When the key changes,
  change `app.auth.signing.key-id` too.
- Login errors don't reveal whether an account exists: an unknown login and a wrong password get the same message.
- Refresh tokens rotate: each refresh revokes the old one. A revoked token coming back revokes its whole family.
- Token claims (`iss`, `aud`, `sub` = user id, `roles`) are read by every service: changing a claim name or its
  format is a breaking change, so note it in the PR and update the other services in the same piece of work.
- Controllers are thin: validate, call a service, return a model. They never touch repositories or entities.
- Services hold the logic and never return entities; map with `ResponseMapper`.
- Request/response classes are Java records in `model`; override `toString` to mask passwords, tokens, emails and
  phone numbers. Null fields are left out of JSON (`spring.jackson.default-property-inclusion: non_null`).
- Entities are classes with Lombok `@Getter`, `@Builder` (+ `@Builder.Default` for fields with a default), `@NoArgsConstructor(access = PROTECTED)`, `@AllArgsConstructor(access = PRIVATE)`, and `@Setter` only on fields that may change. No `@Data`/`@ToString` on entities.
- Writes that touch more than one table (a credential + its refresh token) run in `TransactionTemplate.execute(...)`. Single-table methods call `repository.save(...)` explicitly.
- Logging: `@Slf4j`, never `LoggerFactory`. Log business events at INFO with **ids only** (user, refresh token, family ids). Never log phone numbers, names, emails, passwords, tokens, login codes, request bodies or query strings. Every line carries the request id (`X-Request-Id`, set by `RequestLoggingFilter`).
- Paths live in `constants/ApiPaths`. Every setting or limit lives in `application.yml` under `app.*`, read through a `@ConfigurationProperties` record in `config/` (`AuthProperties`, `CorsProperties`). No hard-coded limits in code; the only exception is `@Size` limits that mirror database column sizes. Never put a real password or key in `application.yml`: the repo is public.
- Open endpoints are listed in `SecurityConfig`; everything else needs a valid access token. Add a new open endpoint there on purpose, never with a wildcard.
- Lombok everywhere: `@RequiredArgsConstructor` for Spring beans, `@NoArgsConstructor(access = PRIVATE)` for static helper classes.
- **One schema per service** in the shared `rideapp` database (this one: `auth`, `app.database.schema`). Never read or write another service's schema: call that service instead.
- Every entity that can change has `@Version private Long version;` (optimistic locking). A stale save fails with 409.
- Schema changes: add `changes/NNN-description.sql` (formatted SQL, `--changeset rideapp:NNN-...` with `--rollback`) and include it in `db.changelog-master.xml`. Never edit a changeset that has already run.
- Browsers may call the API only from the websites in `app.cors.allowed-origins` (`CorsConfig`). Never allow `*`.
- Errors: throw `ApiException`; `GlobalExceptionHandler` turns it into problem JSON.
- Every endpoint gets `@Operation(summary = ...)`.
- After adding or changing a dependency, run `./gradlew resolveAndLockAll --write-locks` and commit the changed `gradle.lockfile`s.
- Never commit secrets (`.env*` and `*.pem` are ignored).
- Add or update tests in `AuthFlowTest` (MockMvc + Spring Security against real Postgres) for every endpoint change.
- Keep `LICENSE-THIRD-PARTY` (MIT notice of spring-boot-jwt, which this service started from).
