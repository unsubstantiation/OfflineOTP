#!/usr/bin/env bash
#
# Reproducibility check for the desktop distribution. Builds :desktop-compose:distZip twice from
# independent source copies and Gradle homes (no shared caches) and requires byte-identical
# archives, mirroring scripts/verify_reproducible_build.sh for the Android APKs.
#
# Requires a full JDK 25+ and network access to the dependency repositories on a real CI host;
# the no-network sandbox cannot run Gradle and uses scripts/kotlin-sandbox/compile-desktop.sh
# instead.
set -euo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd)
report="$root/reports/desktop-reproducibility"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
export TZ=UTC LANG=C.UTF-8 LC_ALL=C.UTF-8
# Both independent builds must embed the same build timestamp.
export SOURCE_DATE_EPOCH="${SOURCE_DATE_EPOCH:-$(date +%s)}"

command -v java >/dev/null
java -version 2> "$work/java-version.txt"
mkdir -p "$report"
rm -f "$report/result.txt"

for run in 1 2; do
    source_dir="$work/source-$run"
    mkdir -p "$source_dir" "$report/run-$run"
    tar -C "$root" --exclude=.git --exclude=.gradle --exclude=.cache --exclude=build \
        --exclude=.venv --exclude=reports --exclude=__pycache__ -cf - . \
        | tar -C "$source_dir" -xf -
    (
        cd "$source_dir"
        export GRADLE_USER_HOME="$work/gradle-home-$run"
        ./gradlew --no-daemon --no-build-cache --no-configuration-cache --rerun-tasks \
            clean :desktop-compose:distZip writeDependencyInventory
    ) 2>&1 | tee "$report/run-$run/build.log"

    archive=$(find "$source_dir/desktop-compose/build/distributions" -maxdepth 1 -name '*.zip' -print -quit)
    test -f "$archive"
    cp "$archive" "$report/run-$run/desktop-dist.zip"
    cp "$source_dir/build/reports/dependency-inventory.txt" "$report/run-$run/"
    (cd "$report/run-$run" && sha256sum desktop-dist.zip) > "$report/run-$run/SHA256SUMS"
done

cmp "$report/run-1/desktop-dist.zip" "$report/run-2/desktop-dist.zip"
diff -u "$report/run-1/SHA256SUMS" "$report/run-2/SHA256SUMS"
printf 'Independent desktop distributions are byte-identical.\n' | tee "$report/result.txt"

# Optional native packaging smoke test. jpackage ships only with full JDKs (never a JRE), so this
# stays skipped on stripped toolchains instead of failing the gate. On a release host it builds the
# app image from the first distribution and verifies the launcher and full dependency set exist.
jpackage_bin="$(dirname "$(readlink -f "$(command -v java)")")/jpackage"
if [[ ! -x "$jpackage_bin" ]]; then
    if [[ "${REQUIRE_NATIVE_PACKAGE:-0}" == 1 ]]; then
        echo 'Release validation requires jpackage; install a full JDK.' >&2
        exit 1
    fi
    printf 'jpackage unavailable: skipping native app-image smoke test.\n' | tee -a "$report/result.txt"
    exit 0
fi

app_image="$report/app-image"
rm -rf "$app_image"
(
    cd "$work/source-1"
    ./gradlew --no-daemon :desktop-compose:packageDesktop
) 2>&1 | tee "$report/packageDesktop.log"
test -d "$work/source-1/desktop-compose/build/release/OfflineOTP"
test -x "$work/source-1/desktop-compose/build/release/OfflineOTP/bin/OfflineOTP" \
    -o -f "$work/source-1/desktop-compose/build/release/OfflineOTP/OfflineOTP.exe"
# The app image must bundle the application jar plus every declared runtime dependency.
app_lib="$work/source-1/desktop-compose/build/release/OfflineOTP/lib/app"
for jar in desktop-compose.jar desktop.jar jvm-adapters.jar \
    shared-domain ui-contract ui-foundation ui-desktop; do
    ls "$app_lib" | grep -q "$jar" || { echo "missing runtime jar: $jar" >&2; exit 1; }
done
if [[ "$(uname -s)" == "Linux" ]]; then
    image="$work/source-1/desktop-compose/build/release/OfflineOTP"
    cmp "$work/source-1/desktop/src/main/resources/offlineotp.png" "$image/offlineotp.png"
    test -x "$image/install-desktop-entry.sh"
    desktop_smoke="$work/linux-desktop-smoke"
    XDG_DATA_HOME="$desktop_smoke" "$image/install-desktop-entry.sh"
    test -f "$image/OfflineOTP.desktop"
    test -f "$desktop_smoke/applications/OfflineOTP.desktop"
    cmp "$image/offlineotp.png" "$desktop_smoke/icons/hicolor/256x256/apps/offlineotp.png"
fi
printf 'jpackage app-image smoke test passed.\n' | tee -a "$report/result.txt"
