# OfflineOTP for iOS

The app uses shared Kotlin/Compose presentation from `:ui-foundation`. Production
Swift engine/host dependencies still exist in `OfflineOTPKit` and `App/Sources`;
their Kotlin replacement is **in progress**, not complete. Only a narrow bridge to
the official YubiKit SDK is intended to remain in Swift.

## Requirements

- macOS with full Xcode and an iPhoneOS SDK; Swift 6.2+ is required by pinned packages.
  CI defaults to `macos-26`/Xcode 26.6.
- JDK 17; Android SDK platform 37/build-tools 37.0.0 for root Gradle configuration.
- XcodeGen and Python 3; network access to resolve dependencies.
- No signing identity for the unsigned CI device build. Device installation and
  distribution require an appropriate signing/provisioning process.

The deployment minimum is **iOS 17**. `project.yml` is the source of truth; the generated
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

## CI build

The manually dispatched `iOS build` workflow builds a Release ARM64 device app,
packages an unsigned IPA, checks its bundle and uploads it. It does not build a
simulator app, run XCTest, sign, notarize or publish a release. Local
`scripts/ios/build-compose-framework.sh` builds the device and simulator Release
slices for development use.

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
python3 scripts/generate-theme.py --check
python3 scripts/generate-about.py --check
```

The token vector script checks freshness by default; use `--write` only after an
intentional source change. Artwork names and issuer matching come directly from the
shared Kotlin domain catalog. Theme/About content comes from `shared/` and no longer
emits duplicate Swift palette or link dictionaries.

`ios/Tests` retains legacy Swift package tests during engine replacement. `App/Tests`
contains XCTest integration and bridge tests. The iOS build workflow compiles the
application but does not execute either test suite. Camera, VoiceOver, biometric,
hardware-key and physical-device behavior are not established by that build.

## Architecture and safety

- Shared Compose owns app-rendered screens/forms. Apple services own OS pickers,
  camera recognition, protected storage, authentication and lifecycle integration.
- Formatting/countdown policy and About links are shared Kotlin. Clipboard,
  QR-image decoding, the hardware-unlock envelope format, the encrypted-backup reader
  and native palette bindings are shared Kotlin now; `SharedHardwareUnlockEnvelope` and
  `SharedBackupDocumentOpen` convert bytes and nothing else.
- `VaultStore`, crypto/storage adapters and larger coordinators are still Swift
  production dependencies. Do not delete them without migrating callers.
- Biometric/security-key unlock is local convenience. Keep the vault recovery
  password and a tested portable backup; no shortcut substitutes for recovery.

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
