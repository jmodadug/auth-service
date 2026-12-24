#!/usr/bin/env bash
# Publishes com.rideapp:lib-auth:<version> to GitHub Packages.
#   GITHUB_ACTOR, GITHUB_TOKEN  a user and a token with write:packages (CI provides both)
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${GITHUB_ACTOR:?Set GITHUB_ACTOR}" "${GITHUB_TOKEN:?Set GITHUB_TOKEN}"
./gradlew --no-daemon publish
echo "Published com.rideapp:lib-auth:$(grep '^version=' gradle.properties | cut -d= -f2)"
