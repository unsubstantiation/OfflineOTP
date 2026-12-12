# OfflineOTP for iOS

The app uses shared Kotlin/Compose presentation from `:ui-foundation`. Production
Swift engine/host dependencies still exist in `OfflineOTPKit` and `App/Sources`;
their Kotlin replacement is **in progress**, not complete. Only a narrow bridge to
the official YubiKit SDK is intended to remain in Swift.

**Status:** the last reported iOS build failed. Subsequent source/workflow fixes
have local checks but no recorded successful native run. Earlier non-iOS builds/platforms
were user-reported verified; the latest dependency refresh still needs platform builds.
CodeQL also exposed iOS metadata compilation errors;
the [source fixes](../docs/ios-kotlin-cutover.md#metadata-compilation-follow-up) await a successful rerun.

## Requirements

- macOS with full Xcode and an iPhoneOS SDK; Swift 6.2+ is required by pinned packages.
  CI defaults to `macos-26`/Xcode 26.6.
- JDK 17; Android SDK platform 37/build-tools 37.0.0 for root Gradle configuration.
- XcodeGen and Python 3; network access to resolve dependencies.
- No signing identity for the unsigned CI device build. Device installation and
  distribution require an appropriate signing/provisioning process.

The deployment minimum is **iOS 17**, not the CI runner version or the requested
iOS 27 verification target. `project.yml` is the source of truth; the generated
Xcode project, frameworks, icon output and build products are not committed.

## Build locally

From the repository root:

```sh
python3 scripts/ios/generate-app-icon.py
bash scripts/ios/build-compose-framework.sh
cd ios
xcodegen generate
xcodebuild -project OfflineOTP.xcodeproj -scheme OfflineOTP \
  -configuration Release -destination 'generic/platform=iOS' \
  -derivedDataPath build/DerivedData ARCHS=arm64 \
  LD_GENERATE_MAP_FILE=YES CODE_SIGN_IDENTITY="" \
  CODE_SIGNING_REQUIRED=NO CODE_SIGNING_ALLOWED=NO build
```

Build the Compose framework before generating the Xcode project. The app supports
ARM64 iPhones and Apple Silicon simulators only; the pinned Compose libraries do
not publish Intel iOS simulator variants. No Rust framework or SwiftUI fallback is required.

## GitHub workflow

Run **iOS build** (`.github/workflows/ios.yml`) manually on the branch being tested.
The runner input selects a supported macOS image; the workflow:

1. Installs JDK 17 and Android SDK 37, and checks Xcode/Swift/iPhoneOS SDK availability.
2. Checks generated vectors/catalog and generates the icon.
3. Runs `:ui-model:desktopTest` and `:shared-domain:desktopTest`, then builds/stages the Compose XCFramework.
4. Generates the Xcode project and builds an unsigned ARM64 Release device app.
5. Selects an installed, available iPhone simulator and runs
   `:shared-domain:iosSimulatorArm64Test --device <UDID>` (common and Apple-specific tests).
6. Runs the `OfflineOTP` scheme's complete app XCTest target in Debug against the real framework.
7. Packages and inspects `OfflineOTP-ios-unsigned.ipa` before uploading it.

The job limit is 210 minutes; individual long steps are also bounded. This is a
ceiling, not expected runtime. Gradle and Xcode output shares `ios/build-log.txt`.
The always-attempted `OfflineOTP-apple-validation` artifact retains that log,
simulator inventory, Kotlin/Native test results and the XCTest `.xcresult` bundle
when produced, including on failure. Missing simulators fail the gate rather than
skipping tests. The workflow does **not** run standalone `swift test`, signing,
notarization or release publishing. Remaining Swift production dependencies still
compile as part of the Xcode app build.

## What the IPA check establishes

`scripts/ios/report-ipa-contents.py` inspects the actual archive for the app bundle,
ARM64 executable and icon. The workflow also checks
the device platform. Static frameworks are linked into the executable; bundle size
alone does not establish completeness. Compose resources and bundled issuer
artwork may be present; no fixed IPA size is promised.

An unsigned IPA is not directly installable or App Store-ready. Native build
success also does not establish camera, VoiceOver, biometric, hardware-key,
background/foreground or vault-recovery behavior.

## Tests and generated data

Shared presentation/policy tests:

```sh
./gradlew --no-daemon :ui-model:desktopTest
python3 scripts/ios/generate-token-vectors.py
python3 scripts/ios/generate-thumbnail-catalog.py
python3 scripts/generate-theme.py --check
python3 scripts/generate-about.py --check
```

The vector/catalog scripts check freshness by default; use `--write` only after an
intentional source change. Theme/About content comes from `shared/` and no longer
emits duplicate Swift palette or link dictionaries.

`ios/Tests` retains legacy Swift package tests during engine replacement; they are
not the Kotlin/Compose CI gate. `App/Tests` still contains integration/bridge tests,
including readers of shared golden fixtures. The workflow now explicitly executes
them; a device app build alone does not. The new gates require a successful Apple
run on the same commit before claiming a verified native baseline. Physical-device
services still need separate verification.

## Architecture and safety

- Shared Compose owns app-rendered screens/forms. Apple services own OS pickers,
  camera recognition, protected storage, authentication and lifecycle integration.
- Formatting/countdown policy and About links are shared Kotlin. Clipboard,
  QR-image decoding and native palette bindings now have Kotlin/Native replacements.
- `VaultStore`, crypto/storage adapters and larger coordinators are still Swift
  production dependencies. Do not delete them without migrating callers.
- Biometric/security-key unlock is local convenience. Keep the vault recovery
  password and a tested portable backup; no shortcut substitutes for recovery.

See the [iOS contract](../docs/ios-client-plan.md),
[hardware boundaries](../docs/ios-hardware.md),
[portable vault format](../docs/portable-vault-container.md) and
[current validation checklist](../docs/shared-ui-device-checklist.md).

### Canonical Compose resource staging

The required `scripts/ios/build-compose-framework.sh` step now runs
`python3 scripts/ios/stage-compose-resources.py` before Gradle. It stages
`ui-foundation/src/commonMain/composeResources` into the checked-in static-framework
bundle folder, replacing stale payloads and removing obsolete files. Run
`python3 scripts/ios/stage-compose-resources.py --check` for a read-only freshness
check. Commit canonical resource changes and their staged output together. XcodeGen
still consumes the same folder reference; direct Xcode builds must perform the required
framework/resource preparation first. This does not change generated-static Inter
weights to runtime variable-font loading.
