# Cross-build inconsistencies, tenth pass — 2026-12-09

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Asked for: *"audit what inconsistencies exist in our codebase, ui, gui, and anything else that doesn't
need to be different per build."* Same question as passes one through nine. Started from `9d02ce9`
(PR #245, the merged ninth pass / Inter consolidation). The ninth pass swept the Android dependency
set, the themed-widget layer, the artwork duplicates, the debug source set and the About surface's
link trust; this pass swept what remained: the workflow layer's last parity gap, the iPhone
quick-unlock wording layer (the Android-localized face's counterpart, never audited), the
translator-facing coverage page against the live coverage report, the Android manifest's `<queries>`
block against the removed OpenPGP engine, the security-adjacent literals typed independently per
build, and consumerless generated artwork.

Method: reading the tree — no Gradle build, no Kotlin/Native link, no Xcode, no device. Swift and
Kotlin statements are scan-verified, not type-checked. Consumer counts are repo-wide `git grep -Inw`/`-F`
minus their own declaration files; guards, tests and docs count as usage unless the finding says
otherwise. Byte scans (sha256) were re-run this pass across every file ≥ 4 KiB. Baseline guard suite
at `9d02ce9` on this branch: **1908 tests, 3 skipped — OK** (run with `pyyaml` present; under the
bare system interpreter the ten YAML-importing guard modules fail to load, which is the same
environmental caveat the fifth pass recorded, unchanged).

## Applied 2026-12-09 — all eight findings, one change set

Approved by the user ("fix all of these."). Applied in the working tree on the same branch; nothing
committed or pushed yet. Guards moved in the same change as each removal. The findings below still
describe the tree as found; the applied state per finding is in the Status table.

* **1 — iPhone unlock-failure wording.** `BiometricWording.notEnrolled` is now "Set up biometric
  unlock on this device first." (kind-neutral; the kind-aware `BiometryAvailability.refusal` path
  that renders "Set up Face ID/Touch ID…" for the enable flow is untouched). The five dead
  declarations (`cancel`, `use`, `switchTitle`, `switchDetail`, `enableQuestion`) are deleted.
  The "There is no Android or desktop wording to copy here" comment above `BiometricWording` is
  corrected to describe the Android R.string faces with these constants as fallbacks.
  `test_ios_app.py` pins the new sentence and the catalogue read.
* **2 — one wrong-password sentence.** `VaultControllerStrings.authenticationFailed` ("That password
  does not open this vault.") is the single home. Android `BiometricKeyStore.wrongPassword` reads
  the catalogue (its translated face `settings_toast_biometric_wrong_password` is pinned equal);
  the iPhone `BiometricWording.wrongPassword` reads
  `VaultSentences.shared.controllerStrings().authenticationFailed` and the inline copy in
  `VaultStore.unlock()` is gone; desktop Compose `failureText(AUTHENTICATION_FAILED)` reads the
  catalogue. New guard `test_vault_sentences.py::test_the_unlock_failure_sentence_is_one_sentence_everywhere`
  pins the catalogue ↔ R.string ↔ all three hosts, including that the hosts read it rather than
  retype it. `test_ios_app.py`'s "wrong password must not be explained" pin now checks the catalogue
  and the iOS read.
* **3 — translation-coverage page refreshed.** 981 → **975** base names; the per-locale roster is
  now recorded as `values-hu` 238, `values-bg`/`values-fa`/`values-hi`/`values-sr` 249, every other
  locale 241 (238–249 total); the `values-night` paragraph is replaced with the no-qualifier-
  directories reality the report prints today; `values-v27`'s absence is kept recorded.
* **4 — manifest `<queries>` dead OpenPGP entry.** `<package android:name="org.sufficientlysecure.keychain" />`
  deleted; the comment now describes only the keystrokes intent that remains.
* **5 — desktop-validation workflow brought level.** `compose-desktop-validation.yml` gains the same
  `concurrency:` group (`${{ github.workflow }}-${{ github.ref }}`, `cancel-in-progress: true`) and a
  `gradle/actions/setup-gradle` step (`8da46b53… # v6.4.1`, same pin as everywhere). The
  `scripted-hardware` job deliberately gets no Gradle cache (it bootstraps its own kotlinc toolchain,
  never Gradle).
* **6 — iPhone wrong-backup-password wording.** Both authentication-failure catch sites
  (`restoreNewVault`, `previewEncryptedBackupCount`) show `BackupWording.wrongPassword` ("That
  password does not open this backup.") instead of the validation sentence
  `backupPasswordInvalid` ("The backup password is empty or too long.").
* **7 — unread generator outputs deleted.** `assets/feature_graphic_small.png` and
  `assets/logo_legacy.png` are removed, and `generate_icons.py` writes neither anymore.
* **8 — banner halves made enforceable.** `generate_icons.py --check` (Pillow) verifies the SVG's
  embedded bitmap is pixel-identical to the approved master, plus the SVG canvas/placement/labels
  and the fastlane listing copy. `scripts/tests/test_feature_graphic.py` is the stdlib-only CI floor
  (canvas, white rect, placement, labels, embed SHA-pin `ef0754d0…`, PNG↔fastlane byte equality).

Verification: guard suite **1915 tests, 3 skipped — OK** (new: `test_feature_graphic.py` six tests,
`test_vault_sentences.py::test_the_unlock_failure_sentence_is_one_sentence_everywhere`).
`scripts/branding/generate_icons.py --check` passes on this tree. **Not run:** any Gradle build,
the Kotlin sandbox, Xcode — no toolchain exists in this environment, so findings 1, 2, 4 and 5
are scan- and guard-verified only. Nothing has been committed or pushed yet.

## Findings, most valuable first

### 1. The iPhone's unlock-failure path names Face ID on Touch ID devices, and five `BiometricWording` declarations are dead

`ios/App/Sources/BiometricUnlock.swift` declares a kind-aware biometric layer and then bypasses it
on the error path:

* The live refusal path is kind-aware and is used: `BiometryAvailability.refusal` renders
  "Set up Touch ID on this device first." / "Set up Face ID on this device first." from
  `kind.title` (`BiometricUnlock.swift`, the `refusal` computed property), and `VaultStore.swift`
  consumes it twice (lines 488 and 538, the enable/availability branches).
* The failure path is not kind-aware: `BiometricKeyError.message` returns the static
  `BiometricWording.notEnrolled` = **"Set up Face ID on this device first."** for `.notEnrolled`
  (BiometricUnlock.swift:119), and that `message` is exactly what the unlock flow surfaces
  (`VaultStore.swift:526`, `self.message = error.message`). On any Touch ID device — every iPhone
  with a home button, including the SE line this build targets — the sentence names the wrong sensor.
* Android's analogue is kind-neutral by construction: `BiometricKeyStore.notEnrolled` =
  "Set up fingerprint or face unlock on this device first." and `biometric_prompt_subtitle` =
  "Use fingerprint or face to unlock your vault" (`strings_auth.xml:16`).
* `Info.base.plist`'s `NSFaceIDUsageDescription` is Face-ID-specific (the system prompt uses it);
  iOS only shows that prompt on Face ID hardware, so it is recorded here as a non-defect.
* Five `BiometricWording` declarations have **zero consumers** anywhere in `ios/` (tests included):
  `cancel` and `use` (the "Use password" / "Use" button labels, lines 108–109), `switchTitle`
  ("Unlock with Face ID"), `switchDetail` (lines 110–114, the paragraph duplicating what the
  system prompt already says) and `enableQuestion` (line 115 — wired on Android via the
  `R.string.settings_dialog_biometric_enable` fallback face and in the shared Compose dialog;
  dead on iOS).
  Scan-verified dead, not compiler-verified; deleting them is safe only with the build.

Fix: make `notEnrolled` kind-neutral ("Set up biometric unlock on this device first.") or thread
`kind.title` the way `refusal` does; delete the five dead declarations; extend
`BiometricUnlockTests` (or a source-pin guard) so no static Face ID sentence survives outside the
kind-aware path. Needs an iOS build to confirm; the audit sandbox has none.

### 2. The vault-unlock wrong-password sentence exists in four typewritten homes with no shared catalogue entry and no cross-language guard

One sentence, four homes, none of them aware of the others:

| Home | Text | Guard today |
| --- | --- | --- |
| Android `BiometricKeyStore.wrongPassword` const ↔ `settings_toast_biometric_wrong_password` (`values/strings_settings.xml:210`) | "That password does not open this vault." | const↔resource pair pinned (`test_vault_sentences.py`) |
| iOS `BiometricWording.wrongPassword` (`BiometricUnlock.swift:116`) | same sentence | referenced by `BiometricUnlockTests` (test-only pin) |
| iOS `VaultStore.swift:342` — inline literal in `unlock()` | same sentence, typed a second time in the same module | none |
| Desktop-compose `ComposeMain.kt:2216` — hardcoded in `failureText(AUTHENTICATION_FAILED)` | same sentence | none |

The pattern that already works for `enableQuickUnlockDetail` exists and is guard-pinned: the
migrated hosts read `VaultSentences` (pinned by `test_the_hosts_that_were_migrated_read_the_pointer`),
and the Android resource is pinned to the catalogue value
(`test_the_biometric_resource_says_what_the_catalogue_says`). The unlock-failure sentence never went
through that pattern: the shared catalogue (`VaultControllerStrings`) has **no** unlock-failure
member, so every host typed its own.
The desktop-engine path ("Vault key is not exportable") is an exception message duplicated between
`HardwareKeyActivity.kt:528` and `HardwareKeyManager.kt:113` — different concern, recorded, not a
finding.

Fix: add one `authenticationFailed`-style sentence to the shared catalogue, wire all three builds,
and extend `test_vault_sentences.py` to pin it; at minimum, pin the four literals equal in one
guard until the catalogue entry exists.

### 3. `docs/translation-coverage.md` no longer matches the tree it documents

Linked from `docs/README.md` ("Translation coverage … the decision that keeps 383 shared names
English"), so it is the translator-facing source of truth. Measured against
`python3 scripts/string-coverage-report.py` on this branch:

* "Base string names | **981**" → the report now prints **975**.
* "Base names a language names | **245 – 256**" → the report prints **238 – 249**
  (`values-hu` 238; `values-bg`/`values-fa`/`values-hi`/`values-sr` 249; the other 25 locales 241).
* "`values-night` is **not** a language: it is an override (a night palette) and the report lists
  it apart." → stale. The ninth pass deleted `values-night/`; the report now prints
  "qualifier directories (overrides, not translations): none present". The sentence describes a
  directory that does not exist.
* "`values-v27` no longer exists — minSdk = 28…" → still accurate (absent from the tree); kept.
* The "thirty language directories", the "383 `compose_*` names" and the seven translated names are
  all still accurate, as is the security-adjacent six.

Fix: refresh the three rows and the `values-night` sentence, ideally by pasting the report's
output block verbatim so the next drift is visible instead of silently hand-maintained.

### 4. The manifest declares an OpenPGP provider that cannot exist, under a stale comment

`app/src/main/AndroidManifest.xml:109-117`:

```xml
<!-- Required on Android 11+ for OfflineOTP to select a PGP provider and a keystroke receiver -->
<queries>
    <package android:name="org.sufficientlysecure.keychain" />
    <intent> … text/x-keystrokes … </intent>
</queries>
```

* The OpenPGP engines are removed (README; `test_no_openpgp_engines.py` and
  `test_no_openpgp_vault_backup.py` fail on their return). Zero references to
  `org.sufficientlysecure.keychain` (or any OpenKeychain package) exist anywhere else in the tree —
  code, scripts, docs, CI, `manifest-policy.json` — so the `<package>` query can never match
  anything this app queries for. It is not required for the `SEND_KEYSTROKES` feature either.
* The `text/x-keystrokes` half of the block is load-bearing and must stay: `sendKeystrokes` is a
  live feature (`AndroidVaultController.kt`, `Constants.TapMode.SEND_KEYSTROKES`), and without the
  intent query the SEND chooser cannot see keystroke receivers on Android 11+.
* `scripts/manifest-policy.json` does not name the keychain entry; no guard fails if it is removed.

Fix: delete the `<package>` element; reword the comment to the keystroke receiver only.

### 5. The Compose-desktop validation workflow is the only one without the concurrency group and without `setup-gradle`

`.github/workflows/compose-desktop-validation.yml` versus the other six workflows:

| Property | compose-desktop-validation.yml | other six |
| --- | --- | --- |
| top-level `concurrency:` (`${{ github.workflow }}-${{ github.ref }}`, `cancel-in-progress: true`) | **absent** | present |
| `gradle/actions/setup-gradle` (pinned `8da46b539… # v6.4.1`) | **never invoked** — Gradle cache misses on every run | ≥1 use each (nine uses tree-wide, one pin) |
| `actions/setup-python` | installs 3.12 (twice) | others rely on runner python3 (debian installs via apt) — not a defect |
| `check_build_inputs.py` | present | present (all seven) |
| `contents: read` permission; `upload-artifact` pin `cf430e03… # v7.0.2`; `setup-java` floating 17 | present | present |
| `ci-maven-mirror.init.gradle` for every Gradle invocation | present | present |

The workflow compiles the whole desktop matrix and uploads 14-day evidence, so the missing cache
is a real cost, not an aesthetic one. Dispatch-only triggering makes pile-ups unlikely, but the
deduplication property is exactly what the other six keep. The five-pass item "the separate
desktop validation workflow is dispatch-only" is a different, documented decision (README lists it
as manual) and is not re-litigated here.

Fix: add the same two-line `concurrency:` block and a `setup-gradle` step with the same pin; or —
if the absence is intentional — record the deviation in `scripts/packaging/README.md` next to the
manual-trigger rationale. Also worth one line there: it is the only Gradle workflow that installs
its own Python.

### 6. A wrong backup password on the iPhone shows "The backup password is empty or too long."

`EncryptedBackupError.invalidPassword` is the engine's authentication-failure signal
(`SharedVaultCrypto.swift:36` and `:48` — `case .password`; `SharedLinScp.swift:50` —
`INVALID_PASSWORD`). At both non-validation call sites it is mapped to
`VaultSentences.shared.controllerStrings().backupPasswordInvalid`, whose catalogue text is
**"The backup password is empty or too long."** (`VaultControllerStrings.kt:146`):

* `restoreNewVault` — `VaultStore.swift:388-390`: a wrong password for the first-run restore backup
  reads "The backup password is empty or too long." while the `VaultCryptoError.authenticationFailed`
  branch three lines above reads "That password does not open this backup."
* `previewEncryptedBackupCount` — `VaultStore.swift:1416-1418`: same pairing, same wording collision.

The same catalogue sentence is used **correctly** elsewhere — `exportBackup` and
`exportLinScpVault` guard empty/over-long backup passwords with it (`VaultStore.swift:1357`,
`:1460`) — so the collision is real but narrow: one sentence serves both "the password failed
policy" and "the password failed authentication", and only on the iOS host. Android's restore
surface shows its own authentication-failure wording; desktop Compose surfaces
`failureText(AUTHENTICATION_FAILED)` (English literal, see finding 2). The misleading half is
user-facing on every wrong-password restore attempt on the iPhone.

Fix: at the two authentication-failure catch sites, use `BackupWording.wrongPassword` (the sentence
the sibling branch already shows) — or give `VaultControllerStrings` a distinct
`authenticationFailed` sentence once finding 2's catalogue entry exists.

### 7. Two generator outputs have no consumer in the tree

`scripts/branding/generate_icons.py` writes these and nothing reads them (repo-wide
`git grep -F` over code, Gradle, fastlane, docs, CI):

| File | Size | Written by |
| --- | --- | --- |
| `assets/feature_graphic_small.png` (512×250) | small | `generate_icons.py` (`banner.resize((512, 250)…)`) |
| `assets/logo_legacy.png` (96×96) | small | `generate_icons.py` (`save(art, … 'assets/logo_legacy.png', 96)`) |

They are not referenced by the Android build (`res/`), fastlane (`featureGraphic.png`/`icon.png` and
screenshots are the store listing), the desktop packaging (`offlineotp.png` is pinned byte-equal to
`assets/logo.png`), the iOS generator (`generate-app-icon.py` embeds `logo_legacy.svg`, not this
file), or any document. Both are byte-identical re-encodes of the same approved master, so they are
not unverified copies to pin — they are just unread. If they exist for an external listing or press
kit, that reason is recorded nowhere.

Fix: either record them as intentional store-listing outputs in the generator's docstring (one
line), or delete them with the next branding pass — never silently, and never inside an unrelated PR.

### 8. The feature-graphic banner's two halves are maintained by two code paths with no agreement check
(carried from the ninth pass, unchanged)

`assets/feature_graphic.png` is edited in-place by raster ops (white rectangle over the old logo,
`paste`, `save`), while `assets/feature_graphic.svg` is edited by regex on its text and image
elements. `test_documentation_accuracy.py` asserts only that the SVG's `<text>` elements lack
"open source" and that the PNG equals the fastlane `featureGraphic.png`; nothing compares the SVG
to the PNG (text layout, position, embedded art). Both derive from the same master
(`design/forest-lock-no-circle.png` via the generator), so drift would be self-correcting on the
next full regeneration — but CI cannot see it today. The ninth pass recorded this as "unchecked";
this pass re-measured it (SVG embed `ef0754d0…`, byte-identical to the `logo_legacy.svg` embed) and
records it identically. Marketing-artwork risk only; no app surface reads either file.

Fix (optional): extend the generator with a `--check` that renders or byte-pins the SVG against the
PNG, or accept the status quo knowingly.

## What this pass measured as consistent

* **No new unpinned duplicates.** The full ≥ 4 KiB sha256 scan reproduces the known set only:
  `ofl_inter.txt` ×4 identical (`262481e8…`), the four `inter_*.ttf` static instances ×3 identical
  (e.g. `inter_regular.ttf` `a2781df4…` in `app/src/main/res/font/`, `ui-foundation/…/font/`,
  iOS `compose-resources/…/font/`), pinned pairs `feature_graphic.png` ≡ fastlane `featureGraphic.png`
  (`d6e9485a…`), `assets/logo.png` ≡ desktop `offlineotp.png` (`f9fc422b…`), fastlane `icon.png` ≡
  `app/src/main/ic_launcher-web.png` (`ead22551…`, pinned by `test_shared_app_icons.py`), and the
  adaptive foreground SVG embed ≡ `res/drawable-nodpi/ic_launcher_foreground.png`.
* **The font chain.** One typeface (Inter Variable 4.1 master + four static instances per build)
  everywhere including the About-surface OFL attribution (`AboutLibraries.kt`, "the app's only
  typeface"); `OFL.txt` travels with Android (`res/raw/ofl_inter.txt`), iOS and desktop
  (composeResources `files/ofl_inter.txt`) in all four copies byte-identically.
* **Bytecode targets.** `VERSION_11`/`JVM_11` in every module (`core`, `desktop`, `desktop-compose`,
  `app`, `ui-contract`, `ui-foundation`, `ui`, `ui-model`, `shared-domain`), matching the README's
  "All JVM/Android modules target Java 11 bytecode" and `scripts/packaging/README.md`; Kotlin
  `2.4.21` and Compose `1.12.2`/`material3 1.12.0-alpha03` remain uniform (re-measured this pass).
* **Versioning.** One AKST (UTC−09:00) timestamp drives everything: `gradle/build-version.gradle`
  (`V…` label, `buildDateVersionCode`, `appleBuildVersion`, `windowsBuildVersion`),
  `scripts/versioning/stamp-ios-version.py` (`CFBundleShortVersionString` `y.M.d`,
  `OfflineOTPBuildVersion` `V…`, `CFBundleVersion` day.hour.minute — same AKST offset, days since
  2020-01-01, same guard bounds), desktop `generateBuildVersion` →
  `offlineotp-build-version.txt` (`desktop-compose/build.gradle`). Pinned by `test_version_rules.py`
  and `test_build_version.py`. The platform-specific numeric ranges differ by necessity (Android
  int limit, Apple CFBundleVersion shape, Windows triple ≤ 65535) and are documented as such.
* **CI plumbing.** All seven workflows: `permissions: contents: read`; SHA-pinned actions with tag
  comments (`checkout` `3d3c42e5… # v7.0.1`, `setup-java` `d1374f8a… # v6.3.0` floating 17
  everywhere, `setup-android` `be39fa83… # v4.0.4` with the same `cmdline-tools-version: 15859902`
  and the same `platform-tools platforms;android-37.0 build-tools;37.0.0`, `upload-artifact`
  `cf430e03… # v7.0.2` — eleven/nine/ten/sixteen uses for checkout/setup-gradle/
  setup-java/upload-artifact, one pin each); `check_build_inputs.py`
  runs in all seven; `gradle/ci-maven-mirror.init.gradle` on every Gradle invocation.
* **Artifact retention parity.** `retention-days: 14` on every upload except the Android debug
  APK uploads (`android.yml`, 7 days — the deliberate short retention of the debug lane). Desktop archives all carry
  `SHA256SUMS.txt` with the same layout (`(cd artifacts && … > SHA256SUMS.txt)`, `archive: false`,
  raw single file + manifest pair) on Debian, Windows and macOS; macOS keeps ad-hoc signing with the
  README's caveat, Windows/Debian stay x86-64, macOS stays ARM64.
* **The device gate matches its README.** `README.md` claims 59 selected test cases across
  F-Droid (API 28) and Play (API 36); `check_compose_device_results.py` `EXPECTED` holds exactly
  59 `(class, method)` pairs across the same 10 classes passed to
  `connected*DebugAndroidTest` in `android.yml` (F-Droid API 28 / Play API 36), and the workflow
  step fails closed on any absent/skipped case.
* **Docs index and links resolve.** `docs/README.md` lists every document in `docs/` except
  `README.md` itself (fine); no missing relative targets in `README.md` or `docs/README.md`
  (link-resolution scan run this pass). `docs/README.md`'s "383 shared names" and the
  `translation-coverage.md` link are accurate; only the page itself is stale (finding 3).
* **Translation decisions hold.** 30 locales (`values-*`), base catalogue 975, of which 383 are the
  `compose_*` roster; every locale names exactly 7 roster names; zero qualifier directories; the
  six `security_*` English-only sentences are recorded as a reviewed decision in
  `translation-coverage.md`. iOS ships no string table (English-only by construction) — recorded
  there as its own gap; desktop renders the shared roster in English by the same decision.
* **README claims vs tree.** "compile SDK 37, target SDK 35" matches `app/build.gradle`
  (`compileSdk = 37`, `minSdk = 28`, `targetSdk = 35`); "Java 11 bytecode" matches the Gradle
  config; the workflow trigger description ("Android/Windows/Debian have push and manual triggers;
  macOS, iOS and the separate desktop validation workflow are manual, and the Kotlin/Native iOS
  validation workflow also runs on pull requests") matches the seven workflow files exactly;
  the 59-case device gate, the OFL/Inter About attribution, the manifest permission set (no
  `INTERNET`, biometric/NFC as declared) and `strings_auth.xml`'s kind-neutral biometric subtitle
  all check out.
* **Android theme layer.** `values-night/` and `values-v27/` remain absent; all 711 resource XMLs
  under `app/src/main/res` parse (full `ElementTree` run this pass);
  `test_resource_references.py` remains the resolution guard;
  `ic_launcher_background` `#101A14` stays the single background for all three flavors.
* **The pinned pairs and generation contracts from earlier passes remain intact**: inter font
  instantiations byte-pinned (`test_inter_font.py`), icon byte pairs pinned
  (`test_shared_app_icons.py`), fastlane/`assets` equivalence
  (`test_documentation_accuracy.py`), About/libraries freshness (`generate-about.py --check`),
  theme freshness (`generate-theme.py --check`).
* **Baseline suite: 1908 tests, 3 skipped — OK** on this branch at `9d02ce9` (re-run this pass).

## What this pass does not claim

* No Gradle build, no Xcode, no Kotlin/Native link, no aapt, no device. Everything flagged as dead
  is scan-verified only; deletions listed here need a build and your approval, one finding per
  PR at most, guards moving in the same change.
* The iPhone being "in progress" is the current truth: the Swift files parse as source, they are
  not compiled here, and nothing in findings 1 and 6 is compiler-verified. The iOS host conversion
  (YubiKit bridge etc.) is out of scope for this wording audit.
* Findings 3's numbers are a snapshot: `string-coverage-report.py` prints them, but the page will
  drift again unless it quotes the report instead of hand-copying it.
* The `concurrency:` gap (finding 5) is a parity gap, not a correctness bug; the dispatch-only
  trigger is a documented decision and stays.
* The fourth-pass queue (near-miss sentences ×3, the iPhone 8 MiB guard ×2, the
  preference-vocabulary catalogues ×1, the desktop thumbnail bound ×4, the `EntryListPolicy` bridge
  ×5), the `theme`-row decision, the fifth pass's appearance-resolution row, the company's
  LinSCP lane-1 question, and the earlier passes' applied-but-uncompiled removals are all carried
  unchanged — this pass does not re-verify or re-open them.

## Status

| Finding | State |
| --- | --- |
| 1 (iPhone unlock-failure path names Face ID on Touch ID devices; five dead `BiometricWording` declarations) | applied — kind-neutral `notEnrolled`; dead declarations deleted; guard updated |
| 2 (wrong-password sentence, four typewritten homes, no shared catalogue entry, no cross-language guard) | applied — `VaultControllerStrings.authenticationFailed`; hosts read it; guard pinned |
| 3 (`docs/translation-coverage.md`: 981→975, 245–256→238–249, `values-night` sentence stale) | applied — refreshed to the live report output |
| 4 (manifest `<package>` query for the removed OpenPGP provider; stale comment) | applied — element deleted, comment reworded; keystrokes intent kept |
| 5 (compose-desktop-validation workflow: no `concurrency:`, no `setup-gradle`) | applied — both added, same pins as the other six |
| 6 (iPhone wrong backup password shows "empty or too long" validation sentence) | applied — both catch sites show `BackupWording.wrongPassword` |
| 7 (`assets/feature_graphic_small.png`, `assets/logo_legacy.png` unread generator outputs) | applied — files and generator outputs deleted |
| 8 (feature-graphic SVG ↔ PNG agreement unchecked) | applied — `generate_icons.py --check` + stdlib guard `test_feature_graphic.py` |

## What remains

1. On an equipped host: `./gradlew writeDependencyInventory` against the new discovery rule, and an
   `:app` compile of the post-removals tree (ninth pass, findings 2–5, 8), before the next release —
   this sandbox has no JDK/kotlinc/Xcode.
2. The `ios.yml` dispatch covering the sixth- through tenth-pass deletions (still the first stop on
   a red Swift build), including the wording changes applied here.
3. The fourth-pass queue and the two open decisions (`theme` row; fifth-pass appearance-resolution
   row), unchanged.
4. `macos.yml` / `compose-desktop-validation.yml` manual-trigger rationale: the README documents it;
   unchanged by this pass.
5. Committing and pushing this branch's change set, and opening the PR — only on your say-so. A
   changelog entry for this pass ("Unreleased") is written and ready to ship with it.
