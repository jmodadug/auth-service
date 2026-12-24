# lib-auth

Shared auth for RideApp services. Every service adds it as a dependency to check access tokens the same way.
Tokens are **issued** only by `svc-account-service` (phone OTP login); this library **checks** them.

## What you get

| Class | Use |
|---|---|
| `@EnableRideAppSecurity` | Turns on security: stateless, JWT (HS256) on every request, `@PreAuthorize` enabled |
| `@CurrentUserId UUID userId` | The signed-in user's id in a controller method, taken from the token |
| `CurrentUser.from(jwt)` | User id + role from a `Jwt` |
| `Roles` | `RIDER`, `DRIVER`, `ADMIN` and `@PreAuthorize` expressions (`Roles.ANY_USER`, `Roles.ADMIN_ONLY`, ...) |
| `AuthClaims` | Claim names inside the token (`role`) |

Always open: `/actuator/health/**`, `/actuator/info`, Swagger (`/swagger-ui/**`, `/v3/api-docs/**`).
`/v1/admin/**` is ADMIN only. Everything else needs a token. Declare your own `SecurityFilterChain`
(or `JwtDecoder`, ...) bean to replace the default.

## Use it in a service

`build.gradle`:

```groovy
repositories {
    // com.rideapp only from GitHub Packages, everything else only from Maven Central
    exclusiveContent {
        forRepository {
            maven {
                url = uri('https://maven.pkg.github.com/jmodadug/lib-auth')
                credentials {
                    username = findProperty('gpr.user') ?: System.getenv('GITHUB_ACTOR')
                    password = findProperty('gpr.key') ?: System.getenv('GITHUB_TOKEN')
                }
            }
        }
        filter { includeGroup 'com.rideapp' }
    }
    mavenCentral()
}

dependencies {
    implementation 'com.rideapp:lib-auth:1.0.1'
}
```

`application.yml`:

```yaml
rideapp:
  auth:
    jwt-secret: ${JWT_SECRET}         # same value in every service, 32+ characters
    issuer: svc-account-service       # default
    public-paths: []                  # e.g. [/v1/auth/**]
```

Application class:

```java
@SpringBootApplication
@EnableRideAppSecurity
public class TripServiceApplication { ... }
```

Controller:

```java
@GetMapping("/v1/trips")
@PreAuthorize(Roles.ANY_USER)
public List<TripResponse> myTrips(@CurrentUserId UUID userId) { ... }
```

### Credentials for GitHub Packages

GitHub needs a token even to download packages.

- **Your Mac:** create a classic token with `read:packages`, then add to `~/.gradle/gradle.properties`
  (not the project's file, so it is never committed):
  ```
  gpr.user=jmodadug
  gpr.key=<token>
  ```
- **GitHub Actions:** pass `GITHUB_ACTOR` / `GITHUB_TOKEN` to the Gradle steps, and give the service's repo
  access under the package's **Package settings → Manage Actions access**.

## Releasing

Every push to `main` publishes `1.0.<run number>`. Change `version` in `gradle.properties` for a new major/minor.
Scripts in `cicd/scripts` do the same steps locally.
