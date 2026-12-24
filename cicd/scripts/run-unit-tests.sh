#!/usr/bin/env bash
# Runs the library's tests (no database needed).
set -euo pipefail
cd "$(dirname "$0")/../.."
./gradlew --no-daemon test
