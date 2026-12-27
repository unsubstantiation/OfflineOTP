# Chunk 1 inventory: module graph, host flows, migration candidates and CI baseline

**Recorded 2026-12-25 against commit `d3836db` (branch `arena/2cd0576b-offlineotp`).** This closes
chunk 1 of [the restoration plan](../shared-codebase-restoration.md): it names the module graph, one
representative end-to-end flow per host, the inventory of corpus consumers, locale sources, Swift
production callers and guard coverage, the workflow/trigger baseline, and — the part the earlier
[baseline appendix](shared-restoration-baseline.md) did not carry — a prioritized list of migration
candidates with their owner, proposed destination and executable tests.

Everything here was read from the tree; nothing here is a platform build or device result. The
sandbox gates that were actually executed while recording it are listed in §8, with their counts.
Where the answer needs a runner this environment does not have (macOS, an Android emulator, a
device), the entry says so instead of implying a pass.

## 1. Module graph

Verified against `settings.gradle`, the `build.gradle` files and `scripts/check_shared_boundaries.py`:

| Module | Depends on | Holds |
| --- | --- | --- |
| `:shared-domain` | — (portable Kotlin; crypto provider on native only) | policies, formats, codecs, models that carry no platform API |
| `:ui-contract` | `api :shared-domain` | portable presentation: frame/card projections, Flow/Port state machines, catalogue (`ComposeLocales`), wording resolvers |
| `:jvm-adapters` | `api :shared-domain`, `api :ui-contract` | JVM-facing domain adapters (org.json, JCA, YubiKit) and the JVM presenter (`VaultPresenter`, `VaultActions`, `VaultTool`) |
| `:ui-foundation` | `api :ui-contract`, `api :shared-domain`; `jvmHostMain` adds `:jvm-adapters` | shared Compose rendering (`commonMain`), the JVM host adapters, the Android stubs-free host seam, and the `OfflineOTPPresentation` iOS framework (`iosArm64`, `iosSimulatorArm64`, static, exporting both portable modules) |
| `:app` (Android) | `:jvm-adapters`, `:ui-foundation` | Activities, services, resources (the only translation source), Android ports |
| `:desktop` | `:jvm-adapters`, `:ui-contract` | the desktop engine: controllers, storage, hardware, QR, file pickers — no UI |
| `:desktop-compose` | `:jvm-adapters`, `:desktop`, `:ui-foundation` | `ComposeMain` (the desktop window) and its platform ports |
| iOS `OfflineOTPKit` (SwiftPM) | — | the remaining pure-Swift service/persistence layer |
| iOS app (`ios/App`) | `OfflineOTPPresentation.xcframework`, `OfflineOTPKit` | 41 Swift sources: host lifecycle plus the Kotlin bridge |

The graph is the reviewed one: the foundation's adapter edge stays in `jvmHostMain`, so
`commonMain` and the iOS framework cannot see `:jvm-adapters`. The guard is source-based and cannot
prove Gradle variant resolution.

Two facts about the Android build's dependency surface are worth recording next to it. `org.json`
is declared once, as `api` in `:jvm-adapters`, because `Entry` and the email material expose
`JSONObject`; that single declaration is what supplies the real (non-stubbed) implementation to the
app's unit tests. And release signing enables v2/v3/v4 only: v1 is the JAR scheme API ≤ 23 verifies,
the floor is 28, and AGP derives it from `minSdk` anyway.

Dependency-shape notes: `org.json` is declared once, in `:jvm-adapters`, and reaches `:app`'s test
classpath through that module's `api` edge; the app's release signing asks for v2/v3/v4 and no v1
(`minSdk = 28`, and the JAR scheme is what API <= 23 verifies); nothing excludes the Support Library,
because nothing asks for it.

`gradle.properties` carries no AGP 8 default-pinning flags. `android.useAndroidX` is the instructive
one: AGP 9.0 made AndroidX the default, so writing it down restated an AGP 8 fact, and the property's
remaining function is the opt-out that AGP 10 deletes. The instrumented-test runner stays spelled out
— it is what the emulator lane executes — even though AGP 9 can default it.

Plugin shape follows the same rule — a project applies only what its own declarations use. Only
`:jvm-adapters` applies `java-library`, because it is the one module that publishes an `api` surface
(`:shared-domain`, `:ui-contract`, `org.json`, the YubiKit modules); `:desktop` is a library by shape
(no launcher, linked by `:desktop-compose`) and needs no more than the Kotlin JVM plugin for that, and
`:desktop-compose` is the `application` module. `test_agp9_migration` checks every module's plugin
list against the dependencies it declares.

### External artifacts, and what reaches each one

The third-party artifacts were audited the same way the module edges are: an artifact belongs in a
module only when an import there needs it (`scripts/tests/test_dependency_hygiene.py` pins the app's
table). Everything declared in `:app`:

| Artifact | Reached by |
| --- | --- |
| `androidx.appcompat:appcompat` | `AppCompatActivity`, `AppCompatDialog`, the settings widgets |
| `androidx.documentfile:documentfile` | the backup and storage-access code (`DocumentFile`) |
| `androidx.lifecycle:lifecycle-process` | `ProcessLifecycleOwner` in `MainActivity`/`BackgroundTaskActivity` |
| `androidx.biometric:biometric` | `BiometricPrompt` in the unlock path |
| `com.journeyapps:zxing-android-embedded` | `BarcodeView`, `CameraPreview` in `SecureCaptureActivity` |
| `com.google.zxing:core` | `BarcodeFormat`, the decoders |
| `com.yubico.yubikit:android` | `YubiKitManager`, the USB and NFC transports |

The app is unreleased and its floor is `minSdk = 28`, which made these removable and removed:

- `androidx.lifecycle:lifecycle-common-java8` — an empty artifact since lifecycle 2.6.0; the
  `DefaultLifecycleObserver` default methods it existed for are in `lifecycle-common`, which
  `lifecycle-process` brings in.
- `com.android.tools:desugar_jdk_libs` with `coreLibraryDesugaringEnabled` — desugaring back-ports
  `java.time` (API 26), `java.util.function`/`Optional`/`stream` (24) and `java.util.Base64` (26) to
  older platforms; at API 28 every one of those is the platform's own class, and the app imports
  nothing newer. It was adding a second copy of them to the APK.
- `buildFeatures { dataBinding = true }` — the app has no `res/layout` and no generated binding class.
- `vectorDrawables.useSupportLibrary` — the support-library vector loader serves platforms below API
  21; no view here uses `app:srcCompat`.
- `android.nonTransitiveRClass=false` — the pre-AGP-8 default where every module's `R` carries every
  dependency's resources; nothing reads another module's `R`.
- `com.yubico.yubikit:oath` and `:fido` in `:app` — no oath/fido type is imported there: the OATH and
  FIDO2 clients live in `:jvm-adapters`, which exports both as `api`, and the android transport
  arrives with `:android`. The pins stay in the module that consumes them.
- `:ui-foundation`'s `jvmHostMain` restated three Compose artifacts its `commonMain` already declares
  and a source set inherits; and it held the `kotlinx-coroutines-core` declaration for a call made in
  `commonMain` (`delay` in `SharedVaultRenderer`), which now sits where the call is.

## 2. Representative end-to-end flows

One core flow per host, traced through the code. Both flows choose the same feature — unlock the
vault, then copy one entry's code — because it is the flow every build performs on every launch.

| Host | Flow | Platform boundary | Existing executable evidence |
| --- | --- | --- | --- |
| Android | `AuthenticateActivity` → `VaultSession`/`PasswordVault` (JCA + Argon2id) → `MainActivity` + `View/AndroidVaultController` builds the frame (`VaultProjection`/`VaultCards`) → `dispatchFrameCommand`/`dispatchVaultCardCommand` under `VaultSession.MutationLock` → copy through `ClipboardLease` (the shared `ExpiringClipboard` lease) | Keystore/biometric/notification/screen APIs, camera, SAF pickers, NFC/USB transports | `:app` unit tests, `app/src/androidTest` (device lane, dispatch-only), sandbox `run.sh` compiles the app sources against stubs |
| Desktop | `VaultController.unlockWithKey` → `VaultPresenter` frame → `VaultActions` callbacks in `ComposeMain` → `DesktopEntryCopy.Request` → `performCopy` → `AwtClipboard` + `ExpiringClipboard` | AWT/Swing file dialogs, `java.awt.Desktop`, PC/SC, Windows Hello / fprintd, window lifetime | `:desktop` tests (the sandbox desktop gate runs them), `:jvm-adapters` presentation tests, `desktop-compose` headless platform tests |
| iOS | `VaultStore.unlock` (`OfflineOTPKit` `PasswordVault` over `SharedVaultCrypto`) → `PortableVaultController` (ui-contract) driven by `ComposeVaultHost` → `copyCode(at:)` → `IosClipboard` | Keychain, LocalAuthentication, `UIDocumentPicker`, AVFoundation camera, YubiKit | `ios/App/Tests` XCTest, `OfflineOTPKitTests` (SwiftPM; several suites excluded), the opt-in workflow jobs — **none has run on a macOS runner for this tree** |

Both flows show the same shape: portable policy and the *frame* are shared, while authentication,
clipboard custody, file/transport access and lifecycle are the host's. That shape is why the
migration candidates in §7 are policy extractions and not host rewrites.

## 3. Swift production surface

`ios/App/Sources` has 41 files: **26 are the Kotlin bridge** (`Shared*` adapters and ports — entry
list, persistence, crypto, restore, preferences transfer, interchange, SSH, hardware command
authority, appearance/auto-lock/card-display ports), and 15 are host lifecycle, platform integration
and support (composers, biometrics, camera, file picker, hardware readers/writers, appearance,
`AppDelegate`, `AppRootViewController`, `KitTypeNames`, `BackupTimestamp`). 37 of the 41 import
`OfflineOTPPresentation`; 30 still import `OfflineOTPKit`.

`ios/Sources/OfflineOTPKit` has 21 files. Measured production reachability from `ios/App/Sources`:
19 of its 21 files still expose types the app calls (`PasswordVault`, `VaultCrypto`, `EncryptedBackup`,
`BackupRestore`, `VaultProtocolAdapter`, `InterchangeAdapter`, `PasswordCsvExport`,
`EmailCredentials`, `PasswordCredentials`, `Entry`/`EntryDraft`, `EntryListVocabulary`,
`EntryUsage`, `EntryCredentialProjection`, `JSONValue`, `PersistenceAdapter`,
`PreferencesSettings`, `TokenCalculator`, `VaultDocument`). `InputPolicy` and `VaultContainer` are
referenced only inside the kit and its tests. So the iOS engine conversion is *partially* done: the
Kotlin bridge exists for every capability that has been migrated, but the Swift service layer is
still the production path for storage, crypto framing, restore and interchange.

## 4. Locale sources

- **One source of translated words:** `app/src/main/res/values-*/` — 28 locale directories beside the
  base `values/`. Nothing else in the tree carries a translation. Each directory defines the same
  **133** keys (`scripts/tests/test_locale_key_parity.py`), so no locale falls back to English in the
  middle of a screen its siblings translate; the seven translated faces hold 690 English keys (the
  additional `strings_hardware.xml` is English-only), and the rest of that gap is the translator
  work C19 measures below.
- **One copy path:** `scripts/generate-shared-compose-locales.py` copies the `compose_*` face plus
  `EXTRA_KEYS` and the indexed items of the `settings_entries_*`/`settings_*` string arrays into
  `ui-contract/.../portable/ComposeLocales.kt`. `scripts/tests/test_compose_locales_generation.py`
  fails if the committed file drifts from the resources.
- **One resolution path:** hosts resolve through `ComposeLocales.of/format`; `scripts/generate-shared-wording.py`
  produces the `*Wording.of(locale)` faces; the phone resolves the same keys from `R.string`.
- **Measured coverage today:** 370 `compose_*` base words; **7** are translated in all 28 locales
  (`test_compose_translations.TRANSLATED`), 0 are translated in some but not all, and **0** could
  inherit a translation that already exists elsewhere: no `compose_*` English sentence (17 have a
  twin elsewhere in the base resources) has a translated twin in any locale. The remaining 363 words
  are shared English by construction, not by oversight — closing them needs translators, which is
  convergence chunk C19.
- **iOS has no localizations of its own:** the bundle declares no `.lproj` resources;
  `Info.base.plist` names only the development region. This is why the iPhone's language row is
  recorded unavailable (chunk C17).

## 5. Corpus consumers

`corpus/golden/` (manifest + fixtures) is consumed by: `GoldenInteropTest` (desktop, hashes its own
blobs), the Android instrumentation `BackupRestoreDeviceTest` (consumes the desktop-produced
`desktop-export.json.aes`), `scripts/packaging/GoldenFixturesGenerator.kt` (regeneration),
`ios/Tests/OfflineOTPKitTests/GoldenCorpus.swift` and the app-test corpus XCTest, and the Python
fixture witnesses (`test_shared_domain_fixture_paths.py`, `test_shared_vault_protocol.py`,
`test_shared_entry_metadata.py`, `test_cross_app_feature_parity.py`, `test_retired_offlineotp_backup.py`).
The witness guard requires at least one *named* consumer per file; it is not proof that a test ran on
any host, and several Swift corpus suites are excluded from the SwiftPM target.

## 6. Guard coverage

- **Python source guards:** 334 `scripts/tests/test_*.py` modules (2,248 test cases today), run with
  `python3 -m unittest discover -s scripts/tests -p 'test_*.py'`. They police module boundaries,
  resource/wording pipelines, row inventories, ownership rules, workflow wiring and prose censuses.
  They read text; they cannot prove rendering, packaging or device behaviour.
- **Kotlin sandbox gates** (`scripts/kotlin-sandbox/`): compile selected production sources against
  narrow stubs and run the available headless tests. Evidence today is in §8.
- **Gradle lanes** (`:jvm-adapters:test`, `:desktop:test`, `:app:testFdroidDebugUnitTest`,
  `:app:testPlayDebugUnitTest`, `:ui-contract` common tests) — real compilation; not runnable in
  this environment (no Android SDK, no Maven resolution).
- **Platform lanes:** Android emulator (manual dispatch / `master` push), Debian, Windows, macOS
  (manual), iOS device build (manual + PR paths) with opt-in SwiftPM/simulator jobs.

## 7. Prioritized migration candidates

Each row is one reviewable slice. "Owner" is the module that must start the change; "destination"
is where the shared half belongs; "tests" are the executable checks that already exist (or the one
that must be written first). Order follows dependency, not size.

| # | Candidate | Code (owner) | Destination | Executable tests | Gate |
| --- | --- | --- | --- | --- | --- |
| 1 | Visual verification harness (C9) | none exists | desktop render test + Android Paparazzi/instrumented capture + iOS snapshot target | `scripts/compare_ui.py` with `test_compare_ui.py` (semantics pinned) | needs Android SDK / macOS runner; blocks #2 and #3 |
| 2 | Desktop dialog stack adoption (C13 half) | `ComposeMain` per-dialog state (`:desktop-compose`) | `PortableSurfaceStack` (`:ui-contract`, already tested) | `PortableSurfaceStackTest`; host lifecycle needs captures | #1 |
| 3 | Android dialog stack adoption (C14) | 43 `*ComposeView` classes in `ComposeDialogViews.kt` (44 across `:ui-foundation/androidMain`) + their Activity call sites (`:app`) | same stack | stack tests + instrumentation | #1 |
| 4 | One vault frame builder (C18) | `VaultPresenter` (`:jvm-adapters`), `AndroidVaultController` (`:app`), `PortableVaultController` (`:ui-contract`) | one frame builder in `:ui-contract`; hosts supply facts | `VaultRenderParityTest`, `VaultRenderContractTest`, contract flow tests | #2/#3 for the render half |
| 5 | iOS service layer: remaining native crypto/storage/restore/interchange (§3) | `ios/Sources/OfflineOTPKit` | `:shared-domain` behind the existing `Shared*` adapters | `OfflineOTPKitTests`, `ios/App/Tests`, Kotlin common tests | macOS runner for every step |
| 6 | iOS settings exchange: one document, two owners | `shared-domain` `IosPreferencesCodec` (interchange) + `ios/Sources/OfflineOTPKit/PreferencesSettings.swift` (a second `PreferencesExport` type) + `ios/App/Sources/SharedPreferences.swift` (document plumbing) | the Swift types become a port over the Kotlin codec, as `Shared*` already do elsewhere; the JVM object keeps its own two catalogs | `test_preferences_catalogs`, `IosPreferencesCodecTest`, `PreferencesExportTest`, XCTest | macOS runner; must not change the on-disk document (`offlineotp.preferences` v1, platform `ios`) |
| 7 | Catalogue translations (C19) | `values-*/strings_compose.xml` | the same files (the catalogue copies them) | `test_compose_translations`, generator drift check | human translators; 363 words × 28 locales |
| 8 | Guard and CI audit (chunk 7) | `scripts/tests`, `.github/workflows` | stay, with a keep/replace/retire classification | the suite itself | — |

Candidates 1–4 are the convergence plan's own open chunks and are not restated in detail here; this
table only fixes their owner, destination and gate. Candidate 6 is the one place where a *shared*
capability is stated twice: the iOS exchange is implemented in Kotlin (`IosPreferencesCodec` over
`PreferencesInterchangeCodec`, with its own catalog and `deviceBound` list) and mirrored by a Swift
`PreferencesExport` type in the kit, so a format or key change has two owners. The JVM object
`PreferencesExport` is not a third one — it carries the Android and desktop catalogs and refuses any
other platform name, and its comment and `neverExported` list no longer claim the iOS exchange is
missing (corrected 2026-12-25: the stale claim, and a device-bound key that only the iOS codec owns,
are gone).

### 7a. Found by the second pass, and closed (2026-12-25)

The audit above walked the tree for unfinished work; a second pass asked the harder question of
whether a finished-looking surface *does* what it says. One answer was no: three desktop settings
rows (`panicActions`, `screenPrivacy`, `inputProtection`) drew enabled and stored their values, and
no desktop code ever read them, while the phone applies all six preferences those forms edit. They
are now recorded unavailable in the settings snapshot (`desktopUnavailableSettingsRows`,
`scripts/tests/test_desktop_settings_availability.py`), with the platform reason in the plan's
appendix — convergence chunk C20 / DV-23, which is where the change is described. Nothing else in
this inventory changed as a result.

## 8. CI baseline and today's sandbox evidence

**Workflows and triggers** (read from `.github/workflows/`):

| Workflow | Triggers | Establishes |
| --- | --- | --- |
| `android.yml` | `workflow_dispatch` (with a backup-only input), push/PR to `master` on `app/`, `shared-domain/`, `ui-contract/`, `jvm-adapters/`, `ui-foundation/`, Gradle files; PRs are path-filtered | debug variants build; the emulator lane (`compose-validation`, `backup-validation`) is manual/dispatch-only |
| `debian.yml` | dispatch, push to `master`, path-filtered PRs | Debian package build |
| `windows.yml` | dispatch, push to `master`, path-filtered PRs | Windows package build |
| `macos.yml` | dispatch, path-filtered PRs | ARM64 desktop package |
| `ios.yml` | dispatch (`runner`, `run-tests` inputs), path-filtered PRs on `ios/` and the shared modules | unsigned device build; the SwiftPM and simulator XCTest jobs are opt-in and still await a first validated run |

**Sandbox evidence executed while recording this document** (non-authoritative; no Gradle, no
Android SDK, no display, no macOS):

| Check | Result |
| --- | --- |
| `python3 -m unittest discover -s scripts/tests -p 'test_*.py'` | 2,248 tests, OK (4 skipped: 3 need Pillow, 1 needs a Kotlin toolchain on `PATH`) |
| `scripts/kotlin-sandbox/compile-ui.sh` | 422 presentation-adapter tests + 10 desktop host tests passed; all host seams type-check |
| `scripts/kotlin-sandbox/compile-jvm-adapters.sh` | 797 tests passed |
| `scripts/kotlin-sandbox/compile-desktop.sh` | 466 tests: 464 passed, 2 skipped (artwork assumptions), 0 failed |
| `scripts/kotlin-sandbox/run.sh` | passed: the core/app source list and `Checks.kt` behaviour checks ran, and the artwork phase rasterised all 466 bundled marks (0 unparsed, 0 blank) |
| `scripts/kotlin-sandbox/compile-android-tests.sh` | passed as a type-check: 23 instrumentation files compile; nothing is executed |

**What chunk 1 still cannot close here:** remote CI results *for this branch* (the environment has no
Actions access), and every macOS/device/emulator lane above. Those stay pending in the sense the plan
requires — recorded as not run, never as passed.
