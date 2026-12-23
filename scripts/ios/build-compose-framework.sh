#!/usr/bin/env bash
# Required before XcodeGen / xcodebuild. Never falls back to a different UI.
# No argument builds the full XCFramework (device + simulator slices) for
# local development. `device`/`simulator` link only that slice — all the
# matching CI destination needs, at roughly half the link time — and wrap
# it in a single-slice XCFramework at the same path.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
if [[ "$(uname -s)" != Darwin ]]; then
    echo "Compose iOS frameworks require macOS and Xcode." >&2
    exit 1
fi
cd "$ROOT"
python3 scripts/ios/stage-compose-resources.py

slice="${1:-all}"
case "$slice" in
  all)
    ./gradlew :ui-foundation:assembleOfflineOTPPresentationReleaseXCFramework
    SOURCE="$ROOT/ui-foundation/build/XCFrameworks/release/OfflineOTPPresentation.xcframework"
    ;;
  device)
    ./gradlew :ui-foundation:linkReleaseFrameworkIosArm64
    SOURCE="$ROOT/ui-foundation/build/bin/iosArm64/releaseFramework/OfflineOTPPresentation.framework"
    ;;
  simulator)
    ./gradlew :ui-foundation:linkReleaseFrameworkIosSimulatorArm64
    SOURCE="$ROOT/ui-foundation/build/bin/iosSimulatorArm64/releaseFramework/OfflineOTPPresentation.framework"
    ;;
  *)
    echo "Usage: $0 [all|device|simulator]" >&2
    exit 2
    ;;
esac
[[ -d "$SOURCE" ]] || { echo "Missing Compose framework: $SOURCE" >&2; exit 1; }
mkdir -p "$ROOT/ios/Frameworks"
# Replace, rather than merge stale framework slices from a previous build.
rm -rf "$ROOT/ios/Frameworks/OfflineOTPPresentation.xcframework"
if [[ "$slice" == all ]]; then
    ditto "$SOURCE" "$ROOT/ios/Frameworks/OfflineOTPPresentation.xcframework"
else
    xcodebuild -create-xcframework -framework "$SOURCE" \
      -output "$ROOT/ios/Frameworks/OfflineOTPPresentation.xcframework"
fi
