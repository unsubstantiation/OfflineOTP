# Cross-build inconsistencies, fifth pass — 2026-12-08

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Read at `bd99223` (`arena/e67a59c1-offlineotp`, branched from `master` at the finding-2 merge). This
pass asks a broader question than the fourth did: not "which statements may not differ" but
**everything that exists in more than one build while having no per-build reason to** — the codebase,
the GUI, the About screen, the outbound links, the theme, the CI that packages all of it. It also
re-reads the fourth pass's open items and says exactly where they stand on this branch, because none
of the fourth pass's fix work was carried here.

Method: source inspection, grep and text measurement only. No Gradle build, no Kotlin/Native link, no
Xcode; the Swift evidence is read, not compiled — as in every pass since the second. The guard suite
(`python3 -m unittest discover -s scripts/tests`) passes on this branch: **1865 tests, 3 skipped**,
all three skipping for want of `scripts/kotlin-sandbox/bootstrap-toolchain.sh`, none for a failing
assertion. Counts below state the rule they were measured with; they move with any edit. Each finding
names how it was verified; nothing here rests on a build.

## Findings, most valuable first

### 1. The Libraries tab of About describes no build accurately, and the two builds that show it share one placeholder

Android's About page reads the build-generated `R.raw.aboutlibraries`
(`AboutPageHost.kt:77-82`; the plugin is applied in `app/build.gradle:2` and generates per build
variant from that build's graph — `fdroid`/`play`, `app/build.gradle:77-85`). That is the one accurate
notice screen in the app. The other two builds never reach it:

* the desktop calls `AboutDialog` with no `libraries` (`ComposeMain.kt:233-241`), so it draws the
  shared default: `PortableLibraryCatalog.bundled` (`PortablePresentation.kt:1063`), six hand-written
  entries for the whole app;
* the iPhone has two About surfaces and neither passes `libraries` either — the pre-unlock dialog
  (`ui-foundation/src/iosMain/.../AboutViewController.kt:20-27`, `AboutDialog(` at line 24) and the
  in-vault dialog (`ui-foundation/src/iosMain/.../PortableVaultViewController.kt:264-268`).

The shared list is not wrong everywhere by accident; it is wrong by construction for both of them:

| The catalog says | Desktop reality | iOS reality |
| --- | --- | --- |
| `Yubico YubiKit … Android, Desktop` | linked (`com.yubico.yubikit:desktop:3.3.0`, `desktop/build.gradle:55`) | not this build's mechanism — the iPhone links `yubikit-swift` via SwiftPM (`ios/project.yml:16-19`, revision `03fe66d1…`) |
| `Yubico YubiKit Swift 1.5.0 … iOS (native NFC / USB-C OATH and WebAuthn PRF)` | **not on the desktop classpath** | linked via SwiftPM |
| `Apple SwiftLog 1.17.2 … iOS` | **not on the desktop classpath** | linked via SwiftPM, pinned by revision `c7413d96…` (`ios/project.yml:21-24,63`) |
| `ZXing (Zebra Crossing) … Android, Desktop, iOS` | linked (`desktop/build.gradle:61`, `zxing core 3.5.4`) | **not linked anywhere in the iOS build** — no camera, and neither `:shared-domain` nor `:core` compiles ZXing for Kotlin/Native |
| `JetBrains Compose Multiplatform … Android, Desktop, iOS` | Compose Desktop 1.12.2 (`desktop-compose/build.gradle:38`, `build.gradle:22`) | Compose Kotlin/Native, via the XCFramework |
| `Kotlin Standard Library & kotlinx-coroutines … Android, Desktop, iOS` | linked | linked |

So the desktop's Libraries tab credits two SwiftPM packages it does not link and omits the JVM YubiKit
it does; the iPhone's credits a Java library it does not link and omits nothing of SwiftLog's; neither
says anything about the Kotlin/Native or Compose version actually in the binary. `PortablePresentation.kt`
calls the catalog "Toolkit-free… across OfflineOTP's shared and native layers" — true of where it
renders, false of what it says about each build. A license-notice screen's job is accuracy; Android got
it free from the plugin, the other two got a shared translation of a sentence that is not theirs.

Why this cannot differ: the screen exists for the same legal purpose on all three builds. The one rule:
generate or scope per build — the desktop by the same AboutLibraries plugin (it publishes a JVM
variant), the iPhone by a named list attached to the iOS host only (its SwiftPM graph is two remote
packages, pinned by revision, and stable), or the shared dialog labels the bundled list for what it is
instead of claiming it is each build's licenses. (Verified by reading: `AboutPageHost.kt`,
`AboutDialog.kt:66` default parameter, `PortablePresentation.kt:1063-1088`, `ios/project.yml`,
`desktop/build.gradle:55-61`. No build.)

### 2. The shared About dialog's outbound links get three different trust decisions, and the iPhone's allowlist is typed three times

The dialog emits only catalog URLs (`ForestTextAction` at `AboutDialog.kt:105`, which passes
`link.url` straight to `onOpenLink`). The three hosts decide what to do with them, and they disagree:

* **iPhone** — the allowlist is typed **three times in two files**, plus a fourth no-op:
  1. `ComposeUnlockHost.swift:222-231` (pre-unlock About): the URL string must equal the `url` of one
     of twelve ids — `website, releases, changelog, license, source, issues, author1, author2,
     originalAuthor, originalApp, contributors, support` — and its scheme must be `http`/`https`.
  2. `ComposeVaultHost.swift:2125-2132` (in-vault About, `link` command): the same twelve ids, the same
     scheme rule.
  3. `ComposeVaultHost.swift:2136-2143` (`aboutLink` command): only `["website", "issues"]` — a
     narrower list typed a third time.
  4. `ComposeVaultHost.swift:2334`: `case "aboutLink"` does nothing.
  The twelve ids match the twelve `AboutLink(...)` entries the generator emits from
  `shared/about/content.json` (`AboutInfo.kt:10-23`, lines 11-22; one of twelve URLs is `http:`).
  Adding a thirteenth link to the catalog renders on the iPhone and silently cannot be opened, and no
  guard anywhere notices — `test_about_strings.py` holds the wording names, not the link ids.
* **Android** — `AboutPageHost.kt:125`: `Intent(Intent.ACTION_VIEW).apply { data = Uri.parse(url) }`.
  No scheme check, no catalog check; on `ActivityNotFoundException` the link is copied to the
  clipboard and a toast shown. Whatever string lands in the intent reaches whatever handler the device
  has registered.
* **Desktop** — `ComposeMain.kt:233-241`: checks `java.awt.Desktop.isDesktopSupported()` and
  `isSupported(BROWSE)`, then `desktop.browse(URI(url))`. No scheme check, no catalog check beyond the
  platform's own support.

The catalog is twelve fixed `http`/`https` URLs today, so behavior is accidentally identical — until the
catalog gains a non-web link, at which point the iPhone refuses it and the other two launch it. The
strictest implementation exists in the tree and is duplicated rather than shared: the allowlist is a
fourth statement of `content.json`'s link ids, which the one generator already knows. The one rule: one
scheme predicate and one id predicate read from the catalog/generator output (or at minimum a guard
comparing the Swift arrays against `content.json`), called from all three hosts' `onOpenLink`. If
`http:` is allowed for `fairuniversal.com`, that is a decision to record, not a default to inherit.
(Verified by reading all five call sites and `shared/about/content.json`; no build.)

### 3. The build-version arithmetic is implemented twice, and the two copies are never compared on the same instant

`gradle/build-version.gradle` (`Instant.now()` or `SOURCE_DATE_EPOCH`; `minuteCode` = minutes since
`2020-01-01T00:00:00Z` for Android's `versionCode`; `V…` AKST label for `versionName`;
`buildDay = days since 2020-01-01 + 1` at AKST; `appleBuildVersion = day.hour.minute`;
`windowsBuildVersion = (year-2020).month.(day*1440 + hour*60 + minute)`) and
`scripts/versioning/stamp-ios-version.py` (`versions()`: the same AKST offset `UTC-09:00`, the same
`(local.date() - dt.date(2020, 1, 1)).days + 1`, the same `V%Y-%m-%d-%H-%M` label, the same
`{day}.{hour}.{minute}` bundle version) state one rule in two languages for three consumers: Android's
`versionName`/`versionCode`, the desktop jpackage `--app-version` (apple form for Linux/macOS, windows
form for Windows; asserted in `test_build_version.py`), and the iOS `OfflineOTPBuildVersion`/
`CFBundleVersion` written by the Xcode pre-build phase (`ios/project.yml` preBuildScripts, output
`$(DERIVED_FILE_DIR)/OfflineOTP-Info.plist`).

`scripts/tests/test_build_version.py` pins the Gradle file **textually** (`assertIn` on the pattern,
zone offset, epoch, floor `minuteCode <= 39`) and the Python function **behaviorally** with three
timestamps. Nothing feeds the same instant to both implementations and compares the outputs — so a
change to one (a different zone, a different epoch, a formatter that drops leading zeros) ships an iOS
build and an Android build of the same commit with different version labels, each build's About page
reports its own, and no test fails. The Python side is the right shape (the Xcode phase cannot assume
a JDK), so the fix is a differential guard, not a rewrite: one test, `SOURCE_DATE_EPOCH` in, both
implementations out, equality asserted. Until then this is one rule stated twice — the iOS half of it
uncompiled here, the Android half only read. (Verified by reading both implementations and the test; no
build, no Kotlin, no Swift compiler.)

### 4. The appearance contract: Android has a theme setting, the other two builds have none, and no Compose surface honors it on any build

* Android ships three preference keys — `settings_key_theme_mode`, `settings_key_theme`,
  `settings_key_theme_black_auto` (`app/src/main/res/values/settings.xml:29-31`) — an
  auto/light/dark/black choice, and `Settings.getTheme()` (`Utilities/Settings.kt:508-531`) maps them
  to `AppTheme_NoActionBar` / `AppTheme_Dark_NoActionBar` / `AppTheme_Black_NoActionBar`, with a Q+
  "auto" probe of `UI_MODE_NIGHT_MASK` and the black-auto flag.
* Every Compose surface draws `ForestTheme` (`ForestTheme.kt:177`), whose scheme is a single
  `darkColorScheme(...)` (`ForestTheme.kt:86`). There is no `lightColorScheme` anywhere in the tree
  (measured: the grep matches nothing outside build output). The comment at `ForestTheme.kt:81` already
  warns that an omitted role falls back to Material's purple-grey baseline.
* Desktop and iOS have no appearance code path at all — no setting, no flag, no read of a stored value;
  both draw the same dark forest Compose content. Desktop-compose has no theme preference and no UI
  for one.

So the setting exists only where the native chrome honors it, and the UI that replaced the native
chrome ignores it on every build — including Android's own. A person who selects Light on Android gets
a light window chrome around dark Compose screens; a person on the desktop or the iPhone cannot make
that selection at all. Why nothing explains this as per-build: the forest palette is the brand on all
three builds. The question is whether appearance is one cross-build contract (one shared scheme, light
included, read by all) or an Android-native affordance that should say so in the settings UI. Neither
is current. Any fix starts with a decision, not an edit; this pass does not make it. (Verified by
grep and reading: `Settings.kt`, `ForestTheme.kt`, `settings.xml`, all Compose `ForestTheme{}` call
sites; no build.)

### 5. The macOS desktop app image never builds on push, while the Linux and Windows ones do

`debian.yml` (`on: push`, `ubuntu-24.04` + `debian:bookworm-slim`, `:desktop-compose:packageDesktop`
at line 53) and `windows.yml` (`on: push`, `windows-2022`, `:desktop-compose:packageDesktop` at line
41) build the desktop app image on every push to `master`. `macos.yml` (`macos-15`) is
`workflow_dispatch` only (lines 3-4) — the desktop package for macOS, the one platform whose packaging
step has an `onlyIf { desktopOsName.contains('mac') }` branch in the build itself (the `.icns`
generation, `desktop-compose/build.gradle:62-68`), is the only desktop artifact never exercised
unattended. When it does run it works (icon generation with `assets/logo_legacy.svg` as input,
`codesign --verify --strict`, `ditto`, `PlistBuddy` assertions) — but "a person remembered to dispatch
it" is not a build gate. The iOS workflows are dispatch-only for their own reasons (signing, runner
cost); the desktop app image has no such reason — it builds unsigned on every push in two other
workflows. `compose-desktop-validation.yml` is likewise `workflow_dispatch` only, and the first audit
recorded that gap (lines 207-223). (Verified by reading the seven workflows and
`desktop-compose/build.gradle`.)

### 6. The wrapper-provenance check runs in two of seven workflows

`scripts/check_build_inputs.py` verifies `gradle-wrapper.jar`, `gradlew`, `gradlew.bat` and the
`distributionUrl`/`distributionSha256Sum`. It runs in `android.yml` (lines 52, 119, 187) and in
`compose-desktop-validation.yml` (line 33). It does not run in `windows.yml`, `debian.yml`,
`macos.yml`, `ios.yml` or `kotlin-native-ios-validation.yml` — five workflows that invoke the same
`./gradlew`, three of which publish the desktop artifact built by it. Nothing distinguishes a wrapper
these five trust from one the other two refuse; the check exists and is applied unevenly. One line per
workflow. (Verified by grep across `.github/workflows/`.)

### 7. One of six distribution pipelines publishes a checksum

`debian.yml` writes `SHA256SUMS.txt` for `OfflineOTP-debian12-x64.tar.gz` in its "Archive app image and
checksum" step (`sha256sum` at line 63, upload at line 69). The same is absent everywhere else:

| Build | Artifact | Digest published |
| --- | --- | --- |
| Debian | `OfflineOTP-debian12-x64.tar.gz` + `SHA256SUMS.txt` | yes (`debian.yml:57-66`) |
| Windows | `OfflineOTP-windows-x64.zip` (`windows.yml:54-56`) | no |
| macOS | `OfflineOTP-macos-arm64.zip` (`macos.yml:75-78`) | no |
| Android | fdroid/play APKs, apksigner-verified | no published digest |
| iOS | no downloadable artifact | n/a |

For anyone who fetches a desktop archive from a run rather than from a store, only the Debian one is
verifiable. This is the one distribution-integrity practice in the repo, applied to a sixth of the
outputs; the checksum step is three lines and should be the template, not the exception. (Verified by
grep for `sha256`/`SHA256SUMS` and by reading the upload steps of the four workflows.)

### 8. Android carries the same word under two keys, systematically, in at least nine pairs nobody guards

Measured by extracting every `<string>` name/value per locale file and pairing same-file keys whose
values match, counted per locale (31 locale directories read):

| Pair | Locales with identical value | Where | Guarded? |
| --- | --- | --- | --- |
| `compose_backup_confirm_password_field` == `compose_linscp_confirm_field` | 31/31 | `strings_compose.xml` | yes — both are copied from `settings_hint_password_confirm` in `test_compose_translations.py`'s REUSED table |
| `label_issuer` == `menu_sort_issuer` | 28/28 | `strings_main.xml` | no |
| `label_label` == `menu_sort_label` | 27/27 | `strings_main.xml` | no |
| `dialog_title_manual_entry` == `shortcut_name_enter_details` | 27/31 | `strings_main.xml` | no |
| `button_enter_details` == `dialog_title_manual_entry` | 27/31 | `strings_main.xml` | no |
| `hint_label` == `label_label` | 25/28 | `strings_main.xml` | no |
| `hint_label` == `menu_sort_label` | 25/28 | `strings_main.xml` | no |
| `button_enter_details` == `shortcut_name_enter_details` | 25/31 | `strings_main.xml` | no |
| `hint_secret` == `label_secret` | 25/25 | `strings_main.xml` | no |

Two of these are worth more than the file space they take: `hint_label` is `"Label"` and
`label_label` is `"Account"` in the default English file yet agree in 25 translations — so the
"same word" relationship is an accident of the translations, not a rule the tree states — and an editor
aligning one pair in one locale creates a divergence a user reads. None of the eight unguarded pairs
can fail anything today; nothing compares them and nothing records that they are the same word. The
compose catalogue shows the shape of the fix: a REUSED-style table or one key reused by name, and a
guard. (Verified by per-locale extraction and pairwise comparison; default English files read.)

### 9. One 117 KB font sits in the APK and nothing references it

`app/src/main/res/font/droid_sans_mono_slashed.ttf` (117,468 bytes) is named by no Kotlin, XML, Gradle
or Swift source in the tree (measured: the filename and `@font/` produce no references outside the
directory itself). The shared Compose type scale renders monospaced text with `FontFamily.Monospace`
(`ForestTheme.kt:55,63,75`). The asset is legacy from the XML-views era; it ships in every APK for no
reader. Deleting it is a one-line resource review for the next Android pass; this audit does not delete
it. (Verified by grep and `wc -c`.)

## Re-verified still open from the fourth pass, on this branch

None of the fourth pass's findings is implemented here. What was re-measured:

1. **The preferences file's contract is stated in four places, and only the two Kotlin catalogues are
   compared.** `scripts/tests/test_preferences_catalogs.py` passes (3 tests): the desktop
   `desktopCatalog` in `core` and the iPhone's `IosPreferencesCodec.catalog` differ by exactly
   `ui_minimize_on_copy`, a recorded, guarded difference. Still unguarded: the Swift side states the
   vocabulary three times —
   * `VaultStore.swift:167-189` (23 `ui_*` setting keys) plus `ui_sort_mode` in
     `ios/Sources/OfflineOTPKit/EntryListVocabulary.swift:58` — the client vocabulary, 24 keys;
   * the kit's `PreferencesSettings.swift` (`ios/Sources/OfflineOTPKit/`) — 24 `ui_*` keys
     (`sortModeKey` at line 38 … `usedTokensShownKey` at line 86), checked only to *exist in*
     `PreferencesExport.kt` by `test_ios_constant_mirrors.py`
     (`test_the_preference_keys_the_kit_writes_are_keys_kotlin_knows`), not to equal the
     `VaultStore` copy, which nothing compares;
   * vault settings keys — `VaultStoragePorts.kt:88-95` (8 `auth_*`/`encryption` keys plus
     `UI_INACTIVITY_LOCK_SECONDS` at line 95) against `PasswordVault.swift:47-56` (the same 8 vault
     keys; the values match today; `test_credential_settings_publication.py` checks the *shape* of that
     file, not the names). The ninth Kotlin key, `ui_inactivity_lock_seconds`, has no counterpart in
     `PasswordVault.swift` — it is stated separately as `VaultStore.inactivitySettingKey` (line 167),
     `PreferencesSettings.inactivityLockKey` (line 40), `PreferencesExport.UI_INACTIVITY_LOCK_SECONDS`
     (`core/…/PreferencesExport.kt:275`) and as an `IosPreferencesCodec.kt:16` rule.
   Measured: the kit's 24 keys equal the codec's 24 rules equal the client vocabulary equal the Kotlin
   catalogue minus `ui_minimize_on_copy` (25 keys) — byte-for-byte as sets; the agreement is care, not a
   rule, and the five statements of the inactivity key are pinned nowhere as a set.
2. **The import bound.** `SharedEmailEntryAdapter.swift:12,29,36` still guards at **8 MiB** in front of
   `ThunderbirdCsvCodec` (`shared-domain/…/ThunderbirdCsvCodec.kt:23`, aliasing
   `BrowserCsvCodec.MAX_FILE_BYTES = 4 MiB`, `BrowserCsvCodec.kt:7`) and FairEmail
   (`FairEmailImport.kt:19`, 8 MiB) — so a 5–8 MiB Thunderbird CSV still passes the iPhone's guard and
   fails the codec as `invalidThunderbirdCsv`, where the same file says "too large" elsewhere.
   `EmailAccounts.kt:26` (`MAX_IMPORT_BYTES = 8 * 1024 * 1024`) is still a second statement of
   FairEmail's 8 MiB bound.
3. **The near-miss sentences.** Re-measured with this pass's rule (quoted literal, ≥3 words, capital
   start, no format specifier, comments stripped, `difflib` ratio ≥ 0.72 against the shared
   catalogues): **43 host↔shared pairs over 30 shared sentences** — the fourth pass's rule found 68/47,
   so the numbers are not comparable across the two rule sets, but the class is unchanged and a sample
   of it still ships: `MainActivity.kt:2136,2166,2210` ("The session changed. Close and reopen
   import./export." against shared catalogues' "The selection changed. Close and reopen the export."),
   `DesktopSavePicker.kt:15,26,37,58` (the four "Export plaintext …" file-dialog titles),
   `DesktopLinScpExport.kt:13` (`"No compatible entries"` — a `require` message, never shipped, but the
   shared catalogue states the same sentence with a period), `ComposeMain.kt:1401` ("Export Thunderbird
   CSV (plaintext)" against `VaultOperationStrings.exportThunderbirdCsv` = "Export Thunderbird CSV",
   and the same words exist in `VaultStrings.kt:47`), `ComposeMain.kt:1553` ("Export password archive
   (plaintext)"), `ComposeVaultHost.swift:2102,2115` and `VaultStore.swift:1677` ("The browser password
   CSV could not be written." — the same event under a third name, three times), `ComposeVaultHost.swift:1292`
   ("The vault session changed. Close and reopen this dialog."), `ComposeMain.kt:1234` ("Remove local
   hardware unlock" — no ellipsis, where the shared rule uses `…` to mean "opens a dialog"). The fourth
   pass's finding 3 decision queue is not started.
4. **The desktop re-derives the shared presentation bounds, and still clamps one differently.**
   `VaultController.kt:292-295` (batch rejection in `trySaveCardDisplaySelection`), `:341-342`
   (label size), `:411-412` (reveal timeout) and `:430-431` (thumbnail) state the three ranges as
   rejections — none of them a call to the shared normalizers (`PortablePresentation.kt:700-702`
   `normalizeThumbnailSizeDp` = `coerceIn(20, 96)`, `:743-744` `normalizeLabelSizeSp` = `coerceIn(12,
   24)`, `:746-747` `normalizeRevealTimeoutSeconds` = `coerceIn(5, 600)`) — and one of them
   re-implements the normalization as a filter instead of calling it:
   ```kotlin
   // savedThumbnailSizeDp, VaultController.kt:421-428
   if (raw == 0 || raw in 20..96) raw else 0
   ```
   The shared normalizer clamps any positive value into the band (a stored 200 becomes 96); the desktop
   returns 0, "no explicit size". The phone reads through the shared normalizer
   (`AndroidPreferencesPort.kt:157`). A stored `ui_thumbnail_size_dp = 200` therefore reaches every
   Compose surface as 96 and the desktop's JVM read path as 0.
5. **The list rule.** `shared-domain/…/EntryListPolicy.kt` (130 lines) is implemented against only by
   the iPhone (`SharedEntryListAdapter.swift:36` constructs it) and by tests; `:core` still carries its
   own — `EntryList.kt:193,202,211,218` (`IssuerComparator`/`LabelComparator` with `TextCollation.primary()`
   at PRIMARY strength; `LastUsedComparator`/`MostUsedComparator`) and `EntryListPresentation.kt`
   (186 lines). No Android or desktop source references `EntryListPolicy`; the three sets of tests still
   nothing compare.

Finding 2 of the third pass (verbatim host/shared duplicates) remains closed by `bd99223`; the
fourth-pass fix work itself (preferences catalogue move/guard, the size bound, the wording decisions,
the normalizer call sites, the EntryListBridge) does not exist on this branch.

## Measured and found consistent — recorded so the next pass does not repeat the work

* **About content pipeline.** `shared/about/content.json` → `AboutInfo.kt` + `strings_about.xml` is
  generated, and `scripts/generate-about.py --check` is clean on this tree (run during this pass; exit
  0). Android's `AboutStrings` face maps to five already-translated names and four disclaimer
  paragraphs to theirs; `test_about_strings.py` holds that line. The wording of the disclaimer and the
  links is one text in all builds.
* **Theme.** `shared/theme/forest.json` → `ForestPalette`/`ForestShape`/`ForestTypeScale`, Android's
  `colors.xml` + `forest_dimens.xml` + `forest_type.xml`, and the generated iOS `IosHostPalette.kt` —
  one generator; `test_shared_theme_consistency.py` compares them. No `Color(0x…)` literal exists
  outside `ForestPalette.kt` except `QrCodeDialog`'s `0xFFFFFFFF`/`0xFF000000` (a QR code *is*
  black-on-white).
* **The countdown.** `OtpTiming` is the one statement of 30 s/10 s/8 s; no shipping host types those
  numbers for the countdown. The `30000`-shaped literals that remain elsewhere are different
  quantities sharing the digits: `Constants.kt:156` the PBKDF2 iteration floor,
  `ExpiringClipboard.kt:34` the 30 s clipboard clear, `HardwareKeyDiscovery.kt:132` the NFC
  discovery timeout and `VaultPasswordSettings.kt:20` the PBKDF2 iteration default — the four
  places `test_otp_timing.py` allows — plus `VaultCrypto.swift:49`, the kit's copy of the PBKDF2
  floor, pinned by `test_ios_constant_mirrors.py`.
* **Inactivity defaults.** 600 s everywhere it matters: `settings.xml:82`
  (`settings_default_auth_inactivity_delay`), `AutoLockOptions.DEFAULT_SECONDS = 600`
  (`ui-contract/…/AutoLockOptions.kt:12`), desktop `VaultController.kt:131-139`, iOS
  `VaultStore.swift:193`. The Android ceiling agrees with itself: `settings_auth_max_inactivity_delay =
  3600` (`settings.xml:280`) is the `3600` fallback in `AndroidPreferencesPort.kt:126` — two
  statements, one value, still two statements.
* **App icon pipelines.** All four icon outputs derive from `design/forest-lock-no-circle.png`: the
  desktop's `offlineotp.png` is byte-identical to `assets/logo.png` (md5 `5f89b614d1…` compared here);
  iOS and macOS use the 1254×1254 PNG embedded in `assets/logo_legacy.svg` (the base64 IHDR decodes to
  0x4E6×0x4E6), which the generator chain derives from the same approved mark; the 466 `thumb_*.xml`
  marks render on both Compose hosts through one pipeline (and the iOS asset catalog's icon is
  generated, not copied).
* **Preferences catalogue pair.** `test_preferences_catalogs.py` passes; exactly one difference
  recorded (`ui_minimize_on_copy`); the Swift envelope vocabulary (`format`/`version`/`platform*`) and
  the Argon2 parameters, backup magic and vault header framing are guarded by
  `test_ios_constant_mirrors.py` (magic bytes, `HEADER_BYTES = 40`, `OVERHEAD_BYTES = 68`, both sides
  state the same bytes).
* **Retention/automatic-backup defaults** still agree (second pass): 15 minutes, keep 10, 1..100.
* **Android backup posture** is internally consistent and deliberate: `allowBackup="false"` with
  `backup_rules.xml` and `data_extraction_rules.xml` excluding everything — defense in depth.
* **Cleartext.** No `NSAppTransportSecurity` exceptions in `Info.base.plist`, no
  `usesCleartextTraffic` in the manifest, no `TrustAllX509TrustManager` outside lint's gate list.
* **`http://fairuniversal.com`** is used consistently everywhere it appears (`content.json`,
  `AboutInfo.kt`, `strings_about.xml`, README, CHANGELOG); consistent, and deliberately not re-flagged
  here — changing the scheme is a product decision, not an inconsistency.
* **URL-scheme reachability.** Android registers `otpauth://` VIEW intents (totp/hotp/steam/motp and
  `otpauth-migration://offline`, `AndroidManifest.xml:40-51`). iOS and desktop register no scheme at
  all (measured: no `CFBundleURLTypes` for OTP anywhere under `ios/`, no desktop handler registration).
  No document in this tree records that as a decision — noted for the parity docs, not re-flagged as
  a defect.
* **The two collation ports, the countdown numbers, the list rule's iOS-only shared path** — as
  recorded in the third and fourth passes; no new divergence found there.

## What is not an inconsistency

The standing list holds and is not re-argued: storage engines, preference stores, clipboard adapters,
QR camera capture, KeyStore/Keychain, SAF/`UIDocumentPicker`. Added this pass:

* **Per-platform permission models** — iOS declares `NFCReaderUsageDescription` + the reader-session
  entitlement and `NSFaceIDUsageDescription`/`NSCameraUsageDescription`; Android declares
  `USE_BIOMETRIC`/`NFC`; desktop has neither. The descriptions' wording differs per platform by design
  (iOS shows the text at prompt time; Android does not).
* **Packaging formats** — APK/AAB vs jpackage app-image vs Xcode `.app`, and the desktop's per-OS
  icons (`offlineotp.png`/`.ico`/generated `.icns`): the artifacts differ because the formats do.
* **The compose-catalogue locale reuse** — `REUSED` in `test_compose_translations.py` copies
  translations the tree already has; it is a recorded, guarded decision, not drift.
* **`settings_title_theme_mode` vs `settings_title_theme`** — identical in only 3 of 31 locales,
  different in the rest (e.g. `values-de`: "Themen-Modus"/"Design"). Not a systematic duplicate;
  checked and dropped from finding 8.
* **The four-place inactivity-lock statement** — finding 1 of the fourth pass, restated above with
  fresh evidence, not a new discovery.

## What this pass does not claim

* The audit itself built nothing — no Gradle, no Kotlin/Native link, no Xcode. The desktop flow with
  `Desktop.browse` was read, not executed; the iPhone's link gates were read, not run; the Android
  `ACTION_VIEW` was read, not fired. The fixes that followed were checked by the guard suite and the
  Kotlin sandbox (see the status section below), not by a build.
* The near-miss measurement used this pass's rule, not the fourth pass's; the 43/30 counts are not
  comparable to the 68/47, and lower-similarity pairs (0.72–0.80) include pairs that name different
  failures (`The backup file could not be selected.` stems) — finding 3 remains a decision queue, not
  a verdict.
* The libraries finding is about the *accuracy and provenance of the notice screen*, not about the
  license compliance of any build; Android's generated list and the iPhone's SwiftPM are both fine
  artifacts.
* The font-asset claim is limited to what grep can see in this tree; a reference from outside the
  tree (a pulled-in module) would not be visible here.
* The CI findings (5-7) are coverage-uniformity observations, not security verdicts on any single
  workflow; the macOS runner-acquisition problem is infrastructure and is deliberately not "fixed".
* Findings 1-5 of the fourth pass remain open on this branch; nothing in this document implements or
  supersedes them.
* Counts are a snapshot at `bd99223` with the rules stated beside them.

## Status after the fixes — 2026-12-08

Every finding on this page is now either implemented on this branch or recorded as a decision. The
four findings re-measured from the fourth pass stay open, deliberately: they are recorded here and
improved in the fourth pass's own order, not smuggled into this pass.

| Finding | What changed | What holds it |
| --- | --- | --- |
| 1 (Libraries) | Per-build catalogs generated from `shared/about/libraries.json` into `AboutLibraries.kt` (`AboutLibraries.desktop`, `AboutLibraries.ios`); `PortableLibraryCatalog.bundled` deleted; `AboutDialog.libraries` is now a required parameter and every host passes its own list — the desktop its JVM graph (YubiKit 3.3.0 core/oath/fido + desktop PC/SC, ZXing 3.5.4, org.json 20260814, Compose 1.12.2, Kotlin 2.4.21 + coroutines 1.11.0), the iPhone its two SwiftPM packages (YubiKit Swift `03fe66d1`, SwiftLog 1.17.2 `c7413d96`) plus the Kotlin/Native XCFramework. Android still reads the AboutLibraries plugin's per-variant output | `scripts/tests/test_about_libraries.py` (also checks the JSON against the build files and `ios/project.yml`), `scripts/generate-about.py --check` |
| 2 (link trust) | One gate generated from `shared/about/content.json`: `AboutLinkTrust` in `:ui-foundation` commonMain (Kotlin) and `ios/Sources/OfflineOTPKit/AboutLinkTrust.swift`. All four launchers call it — Android's `ACTION_VIEW` in `AboutPageHost.kt`, the desktop's `Desktop.browse` in `ComposeMain.kt`, and the iPhone's pre-unlock `AboutCoordinator` and in-vault `link`/`aboutLink` commands (the 12-id allowlist typed three times and the fourth no-op case are deleted). The one non-https URL, `http://fairuniversal.com`, is kept as a recorded product decision — the catalog's only http entry — not inherited by default | `scripts/tests/test_about_link_trust.py`, `scripts/generate-about.py --check` |
| 3 (version arithmetic) | Differential guard: both implementations are fed the same instant and their outputs compared — the Gradle half by translating the formulas with every constant read out of `build-version.gradle`, the iOS half by running `stamp-ios-version.py` itself | `scripts/tests/test_version_rules.py` |
| 4 (appearance contract) | Implemented; compiles against the sandbox's Compose substitutes (never under real Compose). `ForestLightPalette`/`ForestBlackPalette` fill every role the dark scheme fills; `forestLightColorScheme`/`forestBlackColorScheme` are complete schemes; `ForestAppearance` (`System`/`Light`/`Dark`/`Black`) selects in `ForestTheme` with `ForestThemeState` for process-wide selection and `LocalForestAppearance` for chrome; the Android host resolves its stored `pref_theme_mode`/`pref_theme`/`pref_theme_black_auto` through `forestAppearanceFor`; the desktop and the iPhone carry no setting and follow the OS (`System`). No light was wired into any settings UI on desktop or iPhone, and no Compose compiler or device has run here | `scripts/tests/test_shared_theme_consistency.py` |
| 5 (macOS on push) | **Accepted, recorded.** `macos.yml` builds the desktop app image on `workflow_dispatch` only, by the maintainer's decision, not converted to push triggers. It now publishes its checksum like the other two, and its wrapper check runs like every other workflow | `scripts/tests/test_no_github_automation.py`, `scripts/tests/test_ios_workflow.py` |
| 6 (wrapper check in 2 of 7) | Implemented. All seven workflows run `scripts/check_build_inputs.py`; `debian.yml` gained the `python3` apt package its check needs (it ran on an image that does not ship one) | `scripts/tests/test_no_github_automation.py`, the workflows themselves |
| 7 (one of six checksums) | Implemented. Windows (`Get-FileHash`) and macOS (`shasum -a 256`) publish `SHA256SUMS.txt` beside their desktop archives; Debian already did. Android's APKs and the iOS `.ipa` still publish no digest (they ship through channels with their own verification) | `scripts/tests/test_no_github_automation.py`, the workflows themselves |
| 8 (Android duplicate keys) | Implemented. Six keys deleted from every locale (`button_enter_details`, `hint_label`, `hint_secret`, `menu_sort_issuer`, `menu_sort_label`, `dialog_title_manual_entry`); every reference re-pointed to the surviving keys (`shortcut_name_enter_details` for the two "Enter details" pairs, `label_label`, `label_issuer`, `label_secret` for the rest); no two `strings_main.xml` keys share a value in the default locale any more | `scripts/tests/test_locale_coverage.py` (floors lowered by six with the six named), `scripts/tests/test_unreferenced_strings.py` |
| 9 (dead font) | Implemented. `app/src/main/res/font/droid_sans_mono_slashed.ttf` deleted; the shared type scale renders `FontFamily.Monospace`, so the asset had no reader | the deletion itself; `scripts/tests/test_unreferenced_strings.py` |

Guard suite after the fixes: **1885 tests**. With the Kotlin sandbox toolchain bootstrapped on this
machine (`scripts/kotlin-sandbox/bootstrap-toolchain.sh`), all of them run — no skips — and
`run.sh` (full shared-source set), `compile-ui.sh` (411 presentation tests) and `compile-core.sh` (455
tests) pass; the desktop gate's four failures reproduce on `bd99223` and are environmental, not from
these changes. Nothing was built with Gradle — no Gradle build, no Kotlin/Native link, no Xcode — so the
Kotlin here is sandbox-substitute-verified and the Swift (`AboutLinkTrust.swift` and the two hosts'
gate calls) is source-verified only. The appearance row is the one furthest from
proof; a real host passing a non-`System` appearance is still unobserved, and no Compose renderer has
drawn a light pixel.

## What remains

1. **The fourth-pass findings, in their own order** — the wording decision queue (finding 3), the
   iPhone's 8 MiB-vs-4 MiB import guard (finding 2), the preference-vocabulary catalogues (finding 1),
   the desktop's thumbnail-bound re-implementation (finding 4) and the `EntryListPolicy` bridge
   (finding 5). Nothing in the status section touches them.
2. **The appearance contract wants one proof** — a real host passing a non-`System` appearance under
   real Compose; until then the row stays source-verified only.
3. **The iPhone half of findings 1 and 2 of this pass wants a compile** — `AboutLinkTrust.swift` and
   the two host gate calls compile only under Xcode/SwiftPM, not here.
4. **Build #213's App-target compile failure is fixed on this branch, not yet confirmed by a run** —
   `ComposeVaultHost.swift` mixed Swift `Int32` (Kotlin `Int` through the framework) with Swift `Int`
   at two call sites; both now convert explicitly. `test_swift_bridge_compile_contracts.py` pins the
   shapes, but no Swift compiler has seen the fix: the confirmation is the next `ios.yml`
   `workflow_dispatch` on a ref carrying it (master, or this branch), which pays a fresh framework
   link because the Kotlin digest changed.
5. **The desktop gate's four failing tests** (`DesktopThunderbirdAndActionsTest`,
   `EntryEditorAndBackupTest` ×2, `GoldenInteropTest`) reproduce on the base commit and are
   environmental; they are not part of this pass, but they should be understood before the next one.
