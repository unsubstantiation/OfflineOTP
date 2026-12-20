#!/usr/bin/env bash
#
# Shared Compose Multiplatform :ui boundary gate.
#
# Mirrors the Gradle layering (:jvm-adapters <- :ui) with plain kotlinc phases and no Gradle, no Android SDK
# and no Compose artifacts:
#
#   phase 1  compiles :jvm-adapters with its portable third-party stubs, exactly like compile-desktop.sh;
#   phase 2  compiles ui-model/src/jvmHostMain with NO Compose artifact on the classpath at all. This
#            is the strong boundary: the frame layer cannot import Compose, Android, Swing, storage
#            or session types even if it wanted to, because nothing provides them;
#   phase 3  compiles ui/src/jvmHostMain (the Compose widgets) against phase 1+2 plus hand-written
#            Compose Multiplatform stubs (scripts/kotlin-sandbox/stubs-compose);
#   phase 4  compiles the frame-layer tests in ui-model/src/desktopTest (JUnit 4 shim) and runs them;
#   phase 5  compiles the :desktop-compose host against the compiled :desktop gate output and the
#            Compose Desktop window stubs, so the host cannot drift out of the shared screen's API;
#   phase 6  compiles ui/src/androidMain (the ComposeView seam) against the Android stubs and the
#            Compose Android platform stubs, so the Android host cannot rot before the cutover.
#
# What a green run means: the shared UI type-checks under `-jvm-target 11`, and the frame builder
# behaves as asserted on a host JVM. What it does NOT mean: no composable is executed, no layout is
# measured, no Compose runtime exists, no resource is resolved, and the Compose stub signatures are
# approximations of the published artifacts. Gradle builds and on-device checks remain the release
# gates; see the project and sandbox READMEs.
set -euo pipefail

SANDBOX="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$SANDBOX/../.." && pwd)"
JVM_ADAPTERS_MAIN="$ROOT/jvm-adapters/src/main/kotlin"
MODEL_MAIN="$ROOT/ui-model/src/jvmHostMain/kotlin"
MODEL_TEST="$ROOT/ui-model/src/desktopTest/kotlin"
UI_MAIN="$ROOT/ui/src/jvmHostMain/kotlin"
COMPOSE_STUBS="$SANDBOX/stubs-compose"
OUT="${KOTLIN_UI_OUT:-$ROOT/reports/kotlin-sandbox/ui}"

KOTLINC="${KOTLINC:-$(command -v kotlinc-jvm || command -v kotlinc || true)}"
JAVA_BIN="${JAVA_BIN:-$(command -v java || true)}"
if [[ -z "$KOTLINC" || -z "$JAVA_BIN" ]]; then
    TOOLCHAIN="${KOTLIN_SANDBOX_TOOLCHAIN:-${TMPDIR:-/tmp}/kotlin-sandbox-toolchain}"
    if [[ -x "$TOOLCHAIN/kotlin/bin/kotlinc-jvm" && -x "$TOOLCHAIN/jdk/jdk4py/java-runtime/bin/java" ]]; then
        KOTLINC="$TOOLCHAIN/kotlin/bin/kotlinc-jvm"
        JAVA_BIN="$TOOLCHAIN/jdk/jdk4py/java-runtime/bin/java"
    else
        echo "kotlinc and java are required; run scripts/kotlin-sandbox/bootstrap-toolchain.sh" >&2
        echo "or set KOTLINC=/path/to/kotlinc-jvm JAVA_BIN=/path/to/java" >&2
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
[[ -f "$STDLIB" ]] || { echo "kotlin-stdlib.jar not found; set KOTLIN_STDLIB=/path/to/kotlin-stdlib.jar" >&2; exit 2; }

# Same portable third-party surface as compile-jvm-adapters.sh / compile-desktop.sh: never the yubikit
# android/nfc/usb transport stubs.
YUBIKIT_CORE_STUBS=(
    "$SANDBOX"/stubs/com/yubico/yubikit/core.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/commandstate.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/smartcard.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/oath.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/fidoclient.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/clientdata.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/webauthn.kt
)
JVM_ADAPTERS_STUBS=("$SANDBOX"/stubs/org/apache/commons/codec/binary/*.kt
    "$SANDBOX"/stubs/org/json/*.kt
    "${YUBIKIT_CORE_STUBS[@]}")

mapfile -d '' JUNIT_SHIM < <(find "$ROOT/scripts/jvm-tests" -name '*.kt' -print0 | sort -z)
mapfile -d '' JVM_ADAPTERS_SOURCES < <(find "$ROOT/shared-domain/src/commonMain/kotlin" "$JVM_ADAPTERS_MAIN" -name '*.kt' -print0 | sort -z)
mapfile -d '' MODEL_SOURCES < <(find "$MODEL_MAIN" "$ROOT/ui-contract/src/commonMain/kotlin" -name '*.kt' -print0 | sort -z)
mapfile -d '' MODEL_ONLY_SOURCES < <(find "$MODEL_MAIN" -name '*.kt' -print0 | sort -z)
mapfile -d '' UI_SOURCES < <(find "$UI_MAIN" "$ROOT/ui-foundation/src/commonMain/kotlin" "$ROOT/ui-contract/src/commonMain/kotlin" -name '*.kt' -print0 | sort -z)
mapfile -d '' UI_ONLY_SOURCES < <(find "$UI_MAIN" -name '*.kt' -print0 | sort -z)
mapfile -d '' MODEL_TEST_SOURCES < <(find "$MODEL_TEST" -name '*.kt' -print0 | sort -z)
# Only the multiplatform stubs: the desktop window and Android platform stubs are compiled with the
# host phases that need them (and the Android ones need the app's Android stubs on the classpath).
mapfile -d '' COMPOSE_STUB_SOURCES < <(find "$COMPOSE_STUBS" -name '*.kt' \
    -not -path "$COMPOSE_STUBS/desktop/*" -not -path "$COMPOSE_STUBS/android/*" \
    -not -path "$COMPOSE_STUBS/ios/*" -print0 | sort -z)
# Compose Desktop (window) stubs are only needed by the host phase.
mapfile -d '' COMPOSE_DESKTOP_STUB_SOURCES < <(find "$COMPOSE_STUBS/desktop" -name '*.kt' -print0 2>/dev/null | sort -z)
mapfile -d '' HOST_SOURCES < <(find "$ROOT/desktop-compose/src/main/kotlin" -name '*.kt' -print0 | sort -z)
# Android host seam: compiled against the app's own human-written Android stubs, never the SDK.
mapfile -d '' ANDROID_UI_SOURCES < <(find "$ROOT/ui/src/androidMain/kotlin" -name '*.kt' -print0 | sort -z)
mapfile -d '' COMPOSE_ANDROID_STUB_SOURCES < <(find "$COMPOSE_STUBS/android" -name '*.kt' -print0 2>/dev/null | sort -z)
mapfile -d '' ANDROID_STUBS < <(find "$SANDBOX/stubs/android" -name '*.kt' -print0 2>/dev/null | sort -z)
# iOS host seam: type-checks ui-foundation/src/iosMain against UIKit + ComposeUIViewController stubs.
mapfile -d '' IOS_UI_SOURCES < <(find "$ROOT/ui-foundation/src/iosMain/kotlin" -name '*.kt' -print0 | sort -z)
mapfile -d '' COMPOSE_IOS_STUB_SOURCES < <(find "$COMPOSE_STUBS/ios" -name '*.kt' -print0 2>/dev/null | sort -z)

[[ ${#JVM_ADAPTERS_SOURCES[@]} -gt 0 ]] || { echo "no core sources under $JVM_ADAPTERS_MAIN" >&2; exit 2; }
[[ ${#MODEL_SOURCES[@]} -gt 0 ]] || { echo "no frame-layer sources under $MODEL_MAIN" >&2; exit 2; }
[[ ${#UI_SOURCES[@]} -gt 0 ]] || { echo "no ui sources under $UI_MAIN" >&2; exit 2; }
[[ ${#COMPOSE_STUB_SOURCES[@]} -gt 0 ]] || { echo "no Compose stubs under $COMPOSE_STUBS" >&2; exit 2; }

rm -rf "$OUT"
mkdir -p "$OUT/jvm-adapters" "$OUT/model" "$OUT/ui" "$OUT/tests" "$OUT/host" "$OUT/android" "$OUT/ios"

echo "kotlinc: $KOTLINC"
mapfile -d '' DOMAIN_SOURCES < <(find "$ROOT/shared-domain/src/commonMain/kotlin" -name '*.kt' -print0 | sort -z)
"$KOTLINC" -jvm-target 11 -nowarn -module-name shared-domain "${DOMAIN_SOURCES[@]}" -d "$OUT/domain"
# Contracts must remain toolkit-free; foundation must compile WITHOUT core/model classes.
mapfile -d '' CONTRACT_SOURCES < <(find "$ROOT/ui-contract/src/commonMain/kotlin" -name '*.kt' -print0 | sort -z)
# The contract reads the engine's clock (`OtpTiming`) — the Gradle edge is `ui-contract -> shared-domain` —
# so its compilation needs the domain output; nothing of core's is on this classpath.
"$KOTLINC" -jvm-target 11 -nowarn -module-name ui-contract -cp "$OUT/domain:$STDLIB" \
    "${CONTRACT_SOURCES[@]}" -d "$OUT/contract"
# Foundation must compile WITHOUT core/model on the classpath, and as a separate module from :ui-contract.
mapfile -d '' FOUNDATION_SOURCES < <(find "$ROOT/ui-foundation/src/commonMain/kotlin" -name '*.kt' -print0 | sort -z)
echo "phase 0: native-compatible presentation (no core/model classpath; JVM stubs only)"
"$KOTLINC" -jvm-target 11 -nowarn -module-name ui-foundation -cp "$OUT/contract:$OUT/domain:$STDLIB" "${FOUNDATION_SOURCES[@]}" "${COMPOSE_STUB_SOURCES[@]}" -d "$OUT/foundation"

echo "phase 0b: ios host seam (${#IOS_UI_SOURCES[@]} files, UIKit + Compose iOS stubs)"
[[ ${#IOS_UI_SOURCES[@]} -gt 0 ]] || { echo "no sources under ui-foundation/src/iosMain/kotlin" >&2; exit 2; }
[[ ${#COMPOSE_IOS_STUB_SOURCES[@]} -gt 0 ]] || { echo "no Compose iOS stubs under $COMPOSE_STUBS/ios" >&2; exit 2; }
"$KOTLINC" -jvm-target 11 -nowarn -module-name ui-foundation-ios -Xfriend-paths="$OUT/foundation" -cp "$OUT/foundation:$OUT/contract:$OUT/domain:$STDLIB" \
    "${IOS_UI_SOURCES[@]}" "${COMPOSE_IOS_STUB_SOURCES[@]}" -d "$OUT/ios"

echo "phase 1: core (${#JVM_ADAPTERS_SOURCES[@]} files, no android/androidx stubs)"
"$KOTLINC" -jvm-target 11 -nowarn -module-name jvm-adapters \
    "${JVM_ADAPTERS_SOURCES[@]}" "${JVM_ADAPTERS_STUBS[@]}" \
    -d "$OUT/jvm-adapters"

echo "phase 2: frame layer (${#MODEL_SOURCES[@]} files, deliberately NO Compose stubs)"
"$KOTLINC" -jvm-target 11 -nowarn -module-name ui-model -cp "$OUT/contract:$OUT/jvm-adapters:$STDLIB" \
    "${MODEL_ONLY_SOURCES[@]}" \
    -d "$OUT/model-isolated"
"$KOTLINC" -jvm-target 11 -nowarn -cp "$OUT/jvm-adapters:$STDLIB" \
    "${MODEL_SOURCES[@]}" \
    -d "$OUT/model"

echo "phase 3: shared ui widgets (${#UI_SOURCES[@]} files, Compose Multiplatform stubs)"
"$KOTLINC" -jvm-target 11 -nowarn -module-name ui -cp "$OUT/foundation:$OUT/contract:$OUT/domain:$OUT/jvm-adapters:$OUT/model-isolated:$STDLIB" \
    "${UI_ONLY_SOURCES[@]}" "${COMPOSE_STUB_SOURCES[@]}" \
    -d "$OUT/ui-isolated"
"$KOTLINC" -jvm-target 11 -nowarn -cp "$OUT/jvm-adapters:$OUT/model:$STDLIB" \
    "${UI_SOURCES[@]}" "${COMPOSE_STUB_SOURCES[@]}" \
    -d "$OUT/ui"

echo "phase 4: frame-layer tests (${#MODEL_TEST_SOURCES[@]} files, JUnit 4 shim)"
"$KOTLINC" -jvm-target 11 -nowarn -Xfriend-paths="$OUT/model" -cp "$OUT/jvm-adapters:$OUT/model:$OUT/contract:$STDLIB" \
    "${MODEL_TEST_SOURCES[@]}" "${JUNIT_SHIM[@]}" \
    -d "$OUT/tests"

echo "headless frame-layer tests:"
"$JAVA_BIN" -Djava.awt.headless=true -cp "$OUT/tests:$OUT/model:$OUT/contract:$OUT/jvm-adapters:$STDLIB" \
    JvmTestRunnerKt "$OUT/tests"

# Phase 5 needs the desktop gate's compiled output because the host drives the real
# VaultController/DesktopVaultState. Run that gate first when its output is missing, so this script
# stays self-contained instead of silently skipping the host.
DESKTOP_OUT="${KOTLIN_DESKTOP_OUT:-$ROOT/reports/kotlin-sandbox/desktop}"
if [[ ! -d "$DESKTOP_OUT/desktop" || ! -d "$DESKTOP_OUT/jvm-adapters" ]]; then
    echo "phase 5: desktop gate output missing, running compile-desktop.sh first"
    bash "$SANDBOX/compile-desktop.sh" > /dev/null
fi

echo "phase 5: desktop-compose host (${#HOST_SOURCES[@]} files, Compose Desktop window stubs)"
[[ ${#HOST_SOURCES[@]} -gt 0 ]] || { echo "no host sources under desktop-compose/src/main/kotlin" >&2; exit 2; }
[[ ${#COMPOSE_DESKTOP_STUB_SOURCES[@]} -gt 0 ]] || { echo "no Compose Desktop stubs under $COMPOSE_STUBS/desktop" >&2; exit 2; }
"$KOTLINC" -jvm-target 11 -nowarn -module-name desktop-compose \
    -cp "$OUT/jvm-adapters:$OUT/model:$OUT/ui:$DESKTOP_OUT/desktop:$DESKTOP_OUT/jvm-adapters:$OUT/foundation:$OUT/contract:$STDLIB" \
    "${HOST_SOURCES[@]}" "${COMPOSE_DESKTOP_STUB_SOURCES[@]}" \
    -d "$OUT/host"
echo "host type-checked (never run: the window stubs are inert)"

echo "phase 6: android host seam (${#ANDROID_UI_SOURCES[@]} files, Android + Compose platform stubs)"
[[ ${#ANDROID_UI_SOURCES[@]} -gt 0 ]] || { echo "no sources under ui/src/androidMain/kotlin" >&2; exit 2; }
[[ ${#ANDROID_STUBS[@]} -gt 0 ]] || { echo "no Android stubs under $SANDBOX/stubs/android" >&2; exit 2; }
[[ ${#COMPOSE_ANDROID_STUB_SOURCES[@]} -gt 0 ]] || { echo "no Compose Android stubs under $COMPOSE_STUBS/android" >&2; exit 2; }
"$KOTLINC" -jvm-target 11 -nowarn -module-name ui-android -Xfriend-paths="$OUT/ui" -cp "$OUT/ui:$OUT/foundation:$OUT/contract:$OUT/model:$OUT/jvm-adapters:$STDLIB" \
    "${ANDROID_UI_SOURCES[@]}" "${COMPOSE_ANDROID_STUB_SOURCES[@]}" "${ANDROID_STUBS[@]}" \
    -d "$OUT/android"
echo "android seam type-checked (no View is ever attached: the stubs have no framework)"



# Real headless AWT scheduler tests only. No composable or stubbed Window is executed here.
mapfile -d '' HOST_TEST_SOURCES < <(find "$ROOT/desktop-compose/src/test/kotlin" -name '*.kt' -print0 | sort -z)
[[ ${#HOST_TEST_SOURCES[@]} -gt 0 ]] || { echo "no host tests found" >&2; exit 2; }
echo "phase 7: desktop-compose headless platform tests (${#HOST_TEST_SOURCES[@]} files)"
"$KOTLINC" -jvm-target 11 -nowarn -Xfriend-paths="$OUT/host" \
    -cp "$OUT/host:$OUT/ui:$OUT/foundation:$OUT/contract:$OUT/model:$OUT/jvm-adapters:$STDLIB" \
    "${HOST_TEST_SOURCES[@]}" "${JUNIT_SHIM[@]}" -d "$OUT/host-tests"
"$JAVA_BIN" -Djava.awt.headless=true -cp "$OUT/host-tests:$OUT/host:$OUT/ui:$OUT/foundation:$OUT/contract:$OUT/model:$OUT/jvm-adapters:$STDLIB" \
    JvmTestRunnerKt "$OUT/host-tests"
