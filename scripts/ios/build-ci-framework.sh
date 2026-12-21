#!/usr/bin/env bash
# Build the Release XCFramework used by the unsigned IPA workflow.
set -euo pipefail
cd "$(dirname "$0")/../.."
./gradlew --no-daemon --build-cache --info --profile \
  --init-script gradle/ci-maven-mirror.init.gradle \
  :ui-foundation:assembleOfflineOTPPresentationReleaseXCFramework

source="ui-foundation/build/XCFrameworks/release/OfflineOTPPresentation.xcframework"
test -d "$source"
mkdir -p ios/Frameworks
# Replace, rather than merge stale framework slices from a previous build.
rm -rf ios/Frameworks/OfflineOTPPresentation.xcframework
ditto "$source" ios/Frameworks/OfflineOTPPresentation.xcframework

result=$(python3 scripts/ios/check-ci-framework.py)
test "$result" = 'usable=true'
