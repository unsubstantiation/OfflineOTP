#!/usr/bin/env bash
# Build the Release device framework used by the unsigned IPA workflow.
set -euo pipefail
cd "$(dirname "$0")/../.."
./gradlew --no-daemon --build-cache --info --profile \
  --init-script gradle/ci-maven-mirror.init.gradle \
  :ui-foundation:linkReleaseFrameworkIosArm64

source="ui-foundation/build/bin/iosArm64/releaseFramework/OfflineOTPPresentation.framework"
test -s "$source/OfflineOTPPresentation"
mkdir -p ios/Frameworks
rm -rf ios/Frameworks/OfflineOTPPresentation.xcframework
xcodebuild -create-xcframework -framework "$PWD/$source" \
  -output "$PWD/ios/Frameworks/OfflineOTPPresentation.xcframework"

result=$(python3 scripts/ios/check-ci-framework.py)
test "$result" = 'usable=true'
