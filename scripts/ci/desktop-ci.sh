#!/usr/bin/env bash
#
# Continuous-integration entry point for the desktop Compose client and the shared :jvm-adapters module.
# Run this script on a full JDK 25+ host with network access. The separate GitHub workflows
# build platform-specific artifacts and do not replace this verification suite.
#
# It runs the same no-Android-SDK gates as local development plus a real Gradle distribution
# build that resolves the zxing and yubikit PC/SC dependencies from Maven Central.
set -euo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd)
cd "$root"

# No-op when a toolchain is already on PATH (real CI JDKs include the compiler via Gradle).
if ! command -v kotlinc-jvm >/dev/null 2>&1 && [[ ! -x /tmp/kotlin-sandbox-toolchain/kotlin/bin/kotlinc-jvm ]]; then
    scripts/kotlin-sandbox/bootstrap-toolchain.sh
fi
export JAVA_HOME="${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v java)")")")}"

scripts/kotlin-sandbox/compile-jvm-adapters.sh
scripts/kotlin-sandbox/compile-desktop.sh
scripts/kotlin-sandbox/compile-ui.sh
scripts/run-jvm-tests.sh

# Cross-platform corpus: the regenerated interchange vectors must match the checked-in set.
# Byte compare only; --write is a deliberate human action, never a gate.
python3 scripts/fixtures/generate-corpus-manifest.py --check
python3 scripts/fixtures/generate-vault-protocol.py --check
python3 scripts/fixtures/generate-entry-documents.py --check
scripts/packaging/generate-golden-fixtures.sh
python3 scripts/check_shared_boundaries.py
python3 -m unittest discover -s scripts/tests -p "test_*.py"
python3 scripts/check_build_inputs.py

# Real dependency resolution and the application-plugin distribution.
./gradlew --no-daemon :desktop-compose:distZip
