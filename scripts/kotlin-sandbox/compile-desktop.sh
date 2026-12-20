#!/usr/bin/env bash
#
# Shared desktop-engine boundary gate. Compiles core/model then desktop without Android
# or Compose stubs; retained AWT image rendering uses java.desktop. Swing UI is retired.
set -euo pipefail

SANDBOX="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$SANDBOX/../.." && pwd)"
CORE_MAIN="$ROOT/core/src/main/kotlin"
CORE_TEST="$ROOT/core/src/test/kotlin"
# Gradle wires :core's java-test-fixtures into both the core-test classpath and consumers
# of testFixtures(project(':core')); mirror that here.
CORE_TEST_FIXTURES="$ROOT/core/src/testFixtures/kotlin"
DESKTOP_MAIN="$ROOT/desktop/src/main/kotlin"
# Shared toolkit-free frame layer used by desktop controllers.
UI_MODEL_MAIN="$ROOT/ui-model/src/jvmHostMain/kotlin"
DESKTOP_TEST="$ROOT/desktop/src/test/kotlin"
# Gradle puts both main and test resources on the test classpath; mirror that here.
# The cross-platform corpus lives at the repository root; classpath path stays /golden/... .
DESKTOP_RESOURCES="$ROOT/desktop/src/main/resources:$ROOT/corpus"
OUT="${KOTLIN_DESKTOP_OUT:-$ROOT/reports/kotlin-sandbox/desktop}"

KOTLINC="${KOTLINC:-$(command -v kotlinc-jvm || command -v kotlinc || true)}"
JAVA_BIN="${JAVA_BIN:-$(command -v java || true)}"
if [[ -z "$KOTLINC" || -z "$JAVA_BIN" ]]; then
    TOOLCHAIN="${KOTLIN_SANDBOX_TOOLCHAIN:-${TMPDIR:-/tmp}/kotlin-sandbox-toolchain}"
    if [[ -x "$TOOLCHAIN/kotlin/bin/kotlinc-jvm" && -x "$TOOLCHAIN/jdk/jdk4py/java-runtime/bin/java" ]]; then
        KOTLINC="$TOOLCHAIN/kotlin/bin/kotlinc-jvm"
        JAVA_BIN="$TOOLCHAIN/jdk/jdk4py/java-runtime/bin/java"
    else
        echo "kotlinc and java are required; run scripts/kotlin-sandbox/bootstrap-toolchain.sh" >&2
        exit 2
    fi
fi
if [[ -z "${JAVA_HOME:-}" ]]; then
    JAVA_HOME="$(cd "$(dirname "$(readlink -f "$JAVA_BIN")")/.." && pwd)"
    export JAVA_HOME
fi
export PATH="$(dirname "$(readlink -f "$JAVA_BIN")"):$PATH"

STDLIB="${KOTLIN_STDLIB:-}"
if [[ -z "$STDLIB" ]]; then
    KOTLINC_REAL="$(readlink -f "$KOTLINC")"
    for candidate in "$(dirname "$KOTLINC_REAL")/../lib/kotlin-stdlib.jar" "$(dirname "$KOTLINC")/../lib/kotlin-stdlib.jar"; do
        if [[ -f "$candidate" ]]; then STDLIB="$(cd "$(dirname "$candidate")" && pwd)/$(basename "$candidate")"; break; fi
    done
fi
[[ -f "$STDLIB" ]] || { echo "kotlin-stdlib.jar not found; set KOTLIN_STDLIB" >&2; exit 2; }

# Same portable third-party surface as compile-core.sh: never the yubikit android/nfc/usb stubs.
YUBIKIT_CORE_STUBS=(
    "$SANDBOX"/stubs/com/yubico/yubikit/core.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/commandstate.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/smartcard.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/oath.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/fidoclient.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/clientdata.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/webauthn.kt
)
CORE_STUBS=("$SANDBOX"/stubs/org/apache/commons/codec/binary/*.kt
    "$SANDBOX"/stubs/org/json/*.kt
    "${YUBIKIT_CORE_STUBS[@]}")
mapfile -d '' JUNIT_SHIM < <(find "$ROOT/scripts/jvm-tests" -name '*.kt' -print0 | sort -z)
mapfile -d '' CORE_SOURCES < <(find "$ROOT/shared-domain/src/commonMain/kotlin" "$CORE_MAIN" "$CORE_TEST" "$CORE_TEST_FIXTURES" "$UI_MODEL_MAIN" "$ROOT/ui-contract/src/commonMain/kotlin" -name '*.kt' -print0 | sort -z)
mapfile -d '' DESKTOP_SOURCES < <(find "$DESKTOP_MAIN" "$DESKTOP_TEST" "$SANDBOX/desktop-tests" -name '*.kt' -print0 | sort -z)
# Desktop-only third-party compile stubs for the yubikit PC/SC module.
# Phase 1 (core) never sees these: core speaks library-neutral ports and the portable yubikit
# core/oath/fido stubs it already owns; only desktop references the PC/SC adapters.
DESKTOP_STUBS=()
# zxing's integration/android stub pulls in android types, so only the pure-JVM core surface is
# included here; the desktop QR adapter uses ImageIO rather than any Android bitmap type.
ZXING_STUBS=()
mapfile -d '' ZXING_STUBS < <(find "$SANDBOX/stubs/com/google/zxing" \
    -name '*.kt' -not -path "*/integration/*" -print0 2>/dev/null | sort -z)
mapfile -d '' DESKTOP_STUBS < <(find "$SANDBOX/stubs/com/yubico/yubikit/desktop" "$SANDBOX/stubs/javax/smartcardio" \
    -name '*.kt' -print0 2>/dev/null | sort -z)
DESKTOP_STUBS+=("${ZXING_STUBS[@]}")
[[ ${#CORE_SOURCES[@]} -gt 0 ]] || { echo "no core sources under $CORE_MAIN" >&2; exit 2; }
[[ ${#DESKTOP_SOURCES[@]} -gt 0 ]] || { echo "no desktop sources under $DESKTOP_MAIN" >&2; exit 2; }

rm -rf "$OUT"
mkdir -p "$OUT/core" "$OUT/desktop"

echo "kotlinc: $KOTLINC"
echo "phase 1: core + ui-model (${#CORE_SOURCES[@]} files, no android/androidx/compose stubs)"
"$KOTLINC" -jvm-target 11 -nowarn \
    "${CORE_SOURCES[@]}" "${CORE_STUBS[@]}" "${JUNIT_SHIM[@]}" \
    -d "$OUT/core"
if [[ -d "$ROOT/core/src/test/resources" ]]; then
    cp -R "$ROOT/core/src/test/resources/." "$OUT/core/"
fi

echo "phase 2: desktop (${#DESKTOP_SOURCES[@]} files, Swing/AWT from the JDK)"
"$KOTLINC" -jvm-target 11 -nowarn -cp "$OUT/core:$STDLIB" \
    "${DESKTOP_SOURCES[@]}" "${DESKTOP_STUBS[@]}" "${JUNIT_SHIM[@]}" \
    -d "$OUT/desktop"

echo "headless desktop tests:"
"$JAVA_BIN" -Djava.awt.headless=true -cp "$OUT/desktop:$OUT/core:$DESKTOP_RESOURCES:$STDLIB" JvmTestRunnerKt "$OUT/desktop"
