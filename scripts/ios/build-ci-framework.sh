#!/usr/bin/env bash
# One platform per workflow: never pay for the other slice on the IPA critical path.
set -euo pipefail
cd "$(dirname "$0")/../.."
case "${1:?device-release or simulator-debug required}" in
  device-release) task=linkReleaseFrameworkIosArm64; variant=iosArm64/releaseFramework ;;
  simulator-debug) task=linkDebugFrameworkIosSimulatorArm64; variant=iosSimulatorArm64/debugFramework ;;
  *) echo 'Unknown framework mode' >&2; exit 2 ;;
esac
./gradlew --no-daemon --build-cache --info --profile \
  --init-script gradle/ci-maven-mirror.init.gradle ":ui-foundation:$task"
# Keep Xcode's existing XCFramework dependency; a single-platform XCFramework is valid.
# Publish only a completed package. The workflow caches this output, not partial links.
source="ui-foundation/build/bin/$variant/OfflineOTPPresentation.framework"
test -s "$source/OfflineOTPPresentation"
mkdir -p ios/Frameworks
rm -rf ios/Frameworks/OfflineOTPPresentation.xcframework
xcodebuild -create-xcframework -framework "$PWD/$source" \
  -output "$PWD/ios/Frameworks/OfflineOTPPresentation.xcframework"
# Verify freshly built output as well as restored caches, before the save step.
result=$(python3 scripts/ios/check-ci-framework.py "$1")
test "$result" = 'usable=true'
