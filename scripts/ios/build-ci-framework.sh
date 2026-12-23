#!/usr/bin/env bash
# Build the Release device XCFramework used by the unsigned IPA workflow.
# Links only the iosArm64 slice: the IPA is device-only, and the simulator
# slice the XCFramework task would also build is most of this step's time.
set -euo pipefail
cd "$(dirname "$0")/../.."
./gradlew --no-daemon --build-cache --info --profile \
  --init-script gradle/ci-maven-mirror.init.gradle \
  :ui-foundation:linkReleaseFrameworkIosArm64

source="ui-foundation/build/bin/iosArm64/releaseFramework/OfflineOTPPresentation.framework"
test -d "$source"
mkdir -p ios/Frameworks
# Replace, rather than merge stale framework slices from a previous build.
rm -rf ios/Frameworks/OfflineOTPPresentation.xcframework
xcodebuild -create-xcframework -framework "$source" \
  -output ios/Frameworks/OfflineOTPPresentation.xcframework

result=$(python3 scripts/ios/check-ci-framework.py)
test "$result" = 'usable=true'
