# auth-service

Logins for RideApp: register and log in with an email or mobile number and a password, get an access token (JWT)
and a refresh token, refresh, log out. Profiles (names and so on) live in account-service under the same user id.

## Run it
```bash
# PostgreSQL with a database "rideapp" on localhost:5432 (login in application.yml or SPRING_DATASOURCE_*)
./gradlew bootRun --args='--spring.profiles.active=local'
```
API on http://localhost:8083, Swagger at http://localhost:8083/swagger-ui.html.
The `local` profile makes a throwaway signing key, so logins stop working when the service restarts.

## Endpoints
| Method | Path | Token? | What it does |
|---|---|---|---|
| POST | `/v1/auth/register` | no | `{email?, phone?, password}` → 201 tokens. Email or phone (or both) required. |
| POST | `/v1/auth/login` | no | `{identifier, password}` (email or mobile number) → tokens. 5 wrong tries lock the login for 15 minutes. |
| POST | `/v1/auth/token/refresh` | no | `{refreshToken}` → new tokens. Each refresh token works once. |
| POST | `/v1/auth/logout` | no | `{refreshToken}` → 204. Ends that login. |
| GET | `/v1/auth/me` | yes | Who the token belongs to. |
| GET | `/.well-known/jwks.json` | no | Public keys to check tokens. |

The token response:
```json
{ "userId": "…", "roles": ["RIDER"], "tokenType": "Bearer",
  "accessToken": "eyJ…", "expiresIn": 900, "refreshToken": "…", "refreshExpiresIn": 2592000 }
```

## Tokens
- **Access token**: JWT signed with RS256. Claims: `iss` (`app.auth.issuer`), `aud` (`rideapp`), `sub` = user id,
  `roles` (`RIDER`, `DRIVER`, `ADMIN`), `iat`, `exp` (15 minutes), `jti`. Send it as `Authorization: Bearer …`.
- **Refresh token**: a random value (stored only as a SHA-256 hash), 30 days. Refreshing gives a new one and
  revokes the old one. If a revoked one is used again, that whole login is ended (it was probably copied).

## How other services check tokens
No shared library: Spring Security does it. Add `spring-boot-starter-security-oauth2-resource-server` and:
```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          jwk-set-uri: http://localhost:8083/.well-known/jwks.json
          issuer-uri: # leave empty; check the issuer with a validator (see auth-service SecurityConfig)
```
Read the user id with `@AuthenticationPrincipal Jwt jwt` → `UUID.fromString(jwt.getSubject())`, and map the `roles`
claim to `ROLE_*` authorities as in this service's `SecurityConfig`.

## The signing key
Never in the repo. Make one per environment and store it in the secret store (GCP Secret Manager):
```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out auth-signing.pem   # PKCS#8 PEM
```
Give it to the service as `APP_AUTH_SIGNING_PRIVATEKEYPEM`, and set `APP_AUTH_SIGNING_KEYID` to a new id
whenever the key changes. Delete the local file afterwards.

## Credits
Started from ideas in [spring-boot-jwt](https://github.com/murraco/spring-boot-jwt) (MIT); see `LICENSE-THIRD-PARTY`.
