# OfflineOTP for iOS

The app uses shared Kotlin/Compose presentation from `:ui-foundation`. Production
Swift engine/host dependencies still exist in `OfflineOTPKit` and `App/Sources`;
their Kotlin replacement is **in progress**, not complete. Only a narrow bridge to
the official YubiKit SDK is intended to remain in Swift.

**Validation:** no successful native run of the latest changes is established here.
Historical build/test results do not validate later Swift/Kotlin changes.
Earlier non-iOS verification is user-reported and does not extend to this dependency refresh.
A cancelled Swift CodeQL job reported hosted-runner allocation failure, not a compiler
verdict. The iOS Kotlin cutover is still in progress; see
[current status](../docs/shared-ui-migration-status.md).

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

## GitHub workflows

Both workflows are manual (`workflow_dispatch`), use the selected branch and accept
an independent macOS runner input. Neither dispatches or waits on the other.

### IPA delivery: `iOS build` (`.github/workflows/ios.yml`)

1. Provisions JDK/Android SDK (required by root Gradle configuration), checks the
   selected Apple toolchain and generated vectors/catalog, and generates the icon.
2. Restores a matching **Release device-only** Compose framework, or runs
   `:ui-foundation:linkReleaseFrameworkIosArm64` on a cache miss. Packages that one
   slice as an XCFramework so the Xcode dependency remains unchanged.
3. Generates the Xcode project and builds the unsigned ARM64 Release device app.
4. Packages, inspects and uploads `offlineotp-ios-unsigned-YY-MM-DD-HH.ipa`.

No simulator is built or booted on this delivery path. A successful delivery run
establishes device compilation/packaging, **not** successful integration tests.
The `OfflineOTP-apple-validation` evidence artifact retains the device build log
and Gradle profile when produced, including on failure.

### Integration coverage: `iOS simulator validation` (`.github/workflows/ios-simulator.yml`)

Dispatch this separately on the same SHA when native integration evidence is needed.
It builds only `:ui-foundation:linkDebugFrameworkIosSimulatorArm64`, packages the
simulator-only framework, compiles the app in Debug, selects/boots an available
simulator, runs `:shared-domain:iosSimulatorArm64Test --device <UDID>`, then runs
the complete app XCTest target against the real Kotlin framework. It does not
produce an IPA and does not build the Release device framework. Test failure still
fails this validation workflow; there is no test filtering or failure suppression.
Its `OfflineOTP-simulator-validation` artifact retains logs, simulator inventory,
Kotlin test results and `.xcresult` when produced. The workflows can run concurrently
if explicitly dispatched, without slice-assembly dependencies on the delivery path.

### Cache and timing policy

Each mode has a separate, exact cache key covering production Apple/common source
sets and resources in `ui-foundation`, `ui-contract` and `shared-domain`, Gradle
configuration/wrapper, framework helper scripts, architecture, Java, Xcode and SDK
versions. Android-only Kotlin, sandbox checks and tests do not invalidate a compiled
production framework. No fallback to a differently fingerprinted binary is allowed.
A restored package is checked for the expected platform, ARM64 binary, plist,
headers and module map before use. New packages are checked before caching.

Gradle build caching remains enabled. Manual branch runs may save Gradle caches;
the Kotlin/Native cache is saved explicitly after a successful framework build,
before later Swift compilation/tests can fail. `--info --profile`
logs cache outcomes and produces task timing reports for subsequent evidence-based
tuning. A cache action succeeding alone does not prove compiler output reuse.
The first run with these new keys is cold; no specific runtime improvement is yet
measured. Device Release optimization is unchanged.

The job limit remains a ceiling, not expected runtime. Neither workflow runs
standalone `swift test` — the iOS build does **not** run standalone `swift test`,
signing, notarization or release publishing. Local
`scripts/ios/build-compose-framework.sh` still builds both Release slices for
people who need a combined development XCFramework.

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
including readers of shared golden fixtures. The separate simulator-validation workflow explicitly executes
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
