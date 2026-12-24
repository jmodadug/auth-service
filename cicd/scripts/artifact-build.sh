#!/usr/bin/env bash
# Builds the library jar and sources jar (build/libs).
set -euo pipefail
cd "$(dirname "$0")/../.."
./gradlew --no-daemon assemble
