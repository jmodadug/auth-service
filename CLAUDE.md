# CLAUDE.md

`lib-auth`: shared auth library for RideApp services (com.rideapp:lib-auth), published to GitHub Packages.
It checks tokens; only svc-account-service issues them.

## Commands
```bash
./gradlew build                              # compile + tests (no database needed)
./gradlew resolveAndLockAll --write-locks    # after changing dependencies; commit gradle.lockfile
```

## Rules
- Keep it small: only what every service needs (token checking, roles, current user). No business logic, no entities.
- Changing claim names, the key format or the default rules affects every service: bump the minor version and note it in the PR.
- Every public class gets a short Javadoc saying how to use it, and README's table stays up to date.
- Add a test for every new class.
- Never commit secrets.
