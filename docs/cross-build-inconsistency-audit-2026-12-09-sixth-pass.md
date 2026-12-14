# Sixth pass: one shared contract, or none (2026-12-09)

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Asked for: *"audit what inconsistencies exist in our codebase, ui, gui, and anything else that doesn't
need to be different per build."*

Method: reading the tree — no Gradle build, no Kotlin/Native link, no Xcode. Source-verification limits
are restated per finding and in the closing section. Guards run under the fifth-pass toolchain:
**1896 tests** (1885 before this pass + 11 new), 3 skipped, under `python3 -m unittest discover -s
scripts/tests`; the Kotlin sandbox gates (`run.sh`, `compile-ui.sh` = 411, `compile-core.sh` = 455)
pass, and the desktop gate's four failures reproduce on `d57a331` and are environmental. Deleting
`scripts/tests/__pycache__` after the runs keeps the tree clean.

The fifth-pass doc's "measured consistent" list and "what is not an inconsistency" list were not
re-litigated; the fourth-pass findings are still the fourth pass's, and the near-miss sentence queue
was not started.

## Findings, most valuable first

### 1. The desktop resolved the stored appearance with its own mapping, not the shared one — and the iPhone did the shared thing for the same stored value

`ui_theme` (`system`, `light`, `dark`, `black`) is one stored key on desktop and iPhone (Android has its
own `pref_theme_mode`/`pref_theme`/`pref_theme_black_auto`, already resolved through the shared
`forestAppearanceFor`). The desktop mapped it **twice**, by hand, the same way both times:
`system` — and anything unrecognized — to **Dark**, with a comment that "Compose Multiplatform on the
JVM has no documented dark-mode detection to fall back on". The iPhone maps the same stored value with
a `switch` whose `default` is **follow the system** (`VaultStore.swift`, `applySharedAppearance`), and
`forestAppearanceFrom` in `:ui-foundation` does the same. So the same imported or stored
`ui_theme = system` yielded Dark on the desktop and OS-following on the iPhone — and the fifth-pass
status table recorded finding 4 as resolved with "the desktop and the iPhone … follow the OS (`System`)",
which was not what the code did.

Consequences:

* A desktop user who imports preferences from the phone (or who edits `vault.properties`) selecting
  `system` silently loses whatever the OS says; a phone-to-desktop migration loses appearance.
* The desktop's only write path for `ui_theme` — `VaultController.trySaveTheme` — had **zero callers**,
  so the stored value could never change except through a preferences import, and the dead API invited
  a control that never arrived.
* The recorded resolution (fifth-pass status table, and `docs/settings-feature-parity-2026-11-20.md`'s
  `themeMode` row: "the other builds follow the system appearance") contradicted the file, and nothing
  that would have caught it was looking.

Fix: both call sites (`ComposeMain.kt:176` — before the window mounts — and `:1535` — after a
preferences import) now call the shared `forestAppearanceFrom(controller.savedTheme())`; the
hand-written `when`, its comments, and `trySaveTheme` are deleted; the iPhone's mapping is unchanged.
The desktop has no control of its own — that remains a settings-UI question (see `theme` row,
`needs-decision`). The resolution on the JVM is whatever the shared `ForestTheme` and its
`isSystemInDarkTheme` do, identical to the iPhone by construction; it is source-verified, not
device-verified. `scripts/tests/test_sixth_pass.py` pins the two call sites to the shared mapper,
pins the absence of a hand mapping, and pins the iPhone's four-case switch.

### 2. The three builds encoded the same `otpauth://` into different QR matrices — and nothing said which was intended

| Build | Path | Error correction | Quiet zone |
| --- | --- | --- | --- |
| Android | `BarcodeEncoder().encodeBitmap(uri, QR_CODE, 0, 0)` (zxing-android-embedded 4.3.0 → zxing core 3.5.4) | **L** (zxing default; no hints) | **4 modules** (zxing default) |
| Desktop | `QRCodeWriter().encode(payload, QR_CODE, 0, 0)` (zxing core 3.5.4, no hints) | **L** (zxing default) | **4 modules** |
| iPhone | `CIQRCodeGenerator`, `inputCorrectionLevel = "M"` | **M** | **none** (CoreImage emits the bare matrix) |

The shared `QrCodeDialog` renders whatever the host hands it at 220.dp, so one account produced three
materially different artifacts per build; iOS's also had no module-aligned quiet zone at all (its only
margin is the shared shell's 12.dp padding), which is exactly the margin a decoder expects. Android
and desktop were already identical to each other. Nothing in the tree — code, comments, guards, docs —
stated which error-correction level or quiet zone the app intended; each host inherited its platform
default, and the desktop additionally carried a second, dead renderer (`QrCodeImage.render`, a
`BufferedImage` path with zero callers) beside the `matrixFor` path the Compose dialog actually uses.

Reading side, checked rather than assumed: all five decode paths accept **L, M, Q and H** by construction —
Android file import (`ScanQRCodeFromFile.kt`) and camera (`SecureCaptureActivity`, zxing's default
decoder), desktop image import (`ZxingQrDecoder.kt`), iPhone camera (`QrCameraScanner.swift`, Vision),
iPhone image import (`IosQrImageReader.kt`, Vision) — none narrows the levels it accepts (the level is
carried in the code's own format bits), and each applies the shared `ImageLimits` bounds. That was
already the case and is now pinned by guard instead of by luck.

Fix: the iPhone encodes at **L** (`inputCorrectionLevel = "L"`) and pads CoreImage's bare matrix by
**four modules** on every side (`qrQuietZoneModules`), so its artifact carries the same quiet zone the
zxing builds emit. The desktop's dead `render`/`DEFAULT_SCALE`/`MAX_SCALE` and their `java.awt`
imports are deleted; `QrCodeImage.matrixFor` documents the contract. `test_sixth_pass.py` fails if
any generator grows an error-correction override, or any reader grows one. What this does **not**
claim: two different encoders will not emit bit-identical modules for the same payload — version
selection and masking are implementation-specific; the shared contract is ECC L + 4-module quiet zone,
and that is what is now identical.

### 3. The release APK packages thirty-two unreferenced drawables and a dormant preference screen

An exhaustive byte-level scan of the tree (every file, including `androidTest`, menus, layouts,
manifest, shortcuts, gradle files) found **zero readers** for thirty-one vector drawables
(`ic_account_circle_gray`, `ic_add_white`, `ic_alarm_gray`, `ic_arrow_down_accent`, `ic_arrow_up_accent`,
`ic_camera_white`, `ic_code_gray`, `ic_content_copy_gray`, `ic_copyright_gray`, `ic_edit_white`,
`ic_email_export_white`, `ic_email_import_white`, `ic_email_white`, `ic_heart_gray`, `ic_help_gray`,
`ic_history_gray`, `ic_image_white`, `ic_info_outline_gray`, `ic_key_white`,
`ic_linscp_export_white`, `ic_linscp_import_white`, `ic_more_vert_gray`, `ic_note_white`,
`ic_password_export_white`, `ic_password_import_white`, `ic_search_white`,
`ic_sort_inverted_label_white`, `ic_sort_inverted_time_white`, `ic_sort_inverted_white`,
`ic_visibility_invisible`, `ic_visibility_visible`) plus `ic_author_flocke` at five densities —
thirty-six files, ~32 KB. `minifyEnabled = false` in `app/build.gradle` and no `shrinkResources`, so
they ship in every release build, referenced by nothing (no alias, no reflection lookup; Android can
only name a resource statically or not at all).

Beside them, `app/src/main/res/xml/preferences_special.xml` — a dormant preference screen: no code can
inflate it (`AppPreferences` requires `R.xml.preferences`, and the live settings page is the shared
Compose tools surface), it survived only because a guard test parsed it to assert a negative. Its three
row titles/keys are live elsewhere (`settings_title_*`, `about_*_special_features`); its row summaries
were translated into all 31 locales and read by nothing.

Fix: all thirty-six drawables deleted; the dormant screen deleted; the four names no longer read by
anything classified (`settings_desc_clear_keystore`, `settings_desc_special_features` → `DORMANT` —
translations kept for the deleted screen; `settings_key_clear_keystore`,
`settings_desc_enable_screenshot` — base-catalogue-only → `DEAD`). The string census
(`test_unreferenced_strings.py`) now fails if a pinned name is referenced again.

### 4. The app-switcher guard was pinning a file no code can inflate

`test_app_switcher_setting.py` asserted that the app-switcher blackout "must not be hidden under
special features" by **parsing `preferences_special.xml`** — a screen the app cannot show, so the
property it guarded was about a dead artifact, not about the live hidden-features flow. Re-pointed:
the test now asserts the live surfaces instead — `AboutPageHost.kt` (the seven-tap entry point) must
not reference the app-switcher key, the special-features dialog in `SettingsActivity.kt` (extracted
between the `about_title_special_features` marker and `showSharedKeyStoreReset`) must not offer it,
`preferences.xml` still carries it as a top-level default-off row, and the dormant file must stay
absent. Deleting the screen and re-pointing the guard are one change; either alone would leave the
other broken.

### 5. The parity document's citation guard checked that a line existed, not that the line supported the claim

`test_settings_feature_parity.py` verified that every `file:line` the settings-parity doc cites existed,
was in range and was non-blank — and at the time this pass started, the table cited a dozen lines that
no longer support their claims: `ComposeVaultHost.swift:998` now points at `backupExportSurface()` (the
biometric row cites it for biometric), `:941` at `showIndividualTimeouts` (doubleTap), `ComposeMain.kt:117`
at an import unrelated to theme ("the desktop imports one fixed theme"), `:1194` at `onOpenAbout()`
(the backup-password-source row), `:1207` at `artwork = artwork,` — and `VaultController.kt:177` had
drifted the same way. The doc's own header promises the guard fails on "a citation whose file or line
no longer exists" — existence passed, meaning passed silently.

Fix: every citation now carries an **anchor** (`path:line#Identifier`) and the guard fails unless the
cited line contains it; all rows were re-verified against the current tree. Two corrections fell out:

* `theme` re-classified from `platform-surface` to `needs-decision` — the desktop honors a stored
  `ui_theme` (finding 1), so "a platform capability no other build can have" is not true of it; whether
  the other builds grow a switch or the phone keeps the only control is a product decision.
* `revealTimeout`'s iPhone citation moved to the `tapToRevealTimeoutSeconds` entry in the
  card-display snapshot (`ComposeVaultHost.swift:945#tapToRevealTimeoutSeconds`), which is where the
  iPhone states the setting.

`docs/settings-feature-parity-2026-11-20.md` carries a dated revision note; the strengthened guard is
`scripts/tests/test_settings_feature_parity.py`.

## What this pass does not claim

* **No compile has happened.** The iOS edits (`qrMatrix`, the four-case switch, the
  quiet-zone padding) and the desktop Kotlin edits are source-verified only — the App target's last
  known compile state is the fifth-pass `#213` fix, confirmation pending the next `ios.yml` dispatch.
* **Appearance is still unproven under real Compose.** `System` on the JVM now runs the same shared
  code path the iPhone uses; whether the JVM `isSystemInDarkTheme()` follows the OS in practice is
  Compose Multiplatform's behavior, not this repository's, and no device or renderer has drawn a pixel
  here. No light/dark/black was wired into any settings UI on desktop or iPhone — both honor the
  stored value, neither exposes a control, and that remains a `needs-decision`.
* **The QR contract is not byte-identical matrices across builds.** Different encoders pick versions
  and masks differently; identical ECC, quiet zone and payload, not identical modules.
* **The 32-drawable census is a pin of the current tree**, not a new permanent policy — a new unreferenced
  vector will fail `test_sixth_pass.py`, which is the intent; the string census likewise pins its lists.
* **CIQRCodeGenerator cannot emit a quiet zone** (CoreImage outputs the bare code); the iPhone's border
  is drawn by our code, not the platform's — the standard four modules, added deliberately.
* The zxing defaults (ECC **L**, quiet zone **4**) were confirmed against zxing's published source
  for the pinned version family (core 3.5.4, used by both the phone and the desktop), not by running
  zxing in this sandbox (its stubs do not encode pixels).

## Measured consistent this pass (so the next pass does not re-check)

* Backup stamp pattern `yyyy-MM-dd_HH-mm-ss` identical core ↔ Swift, pinned by
  `test_cross_build_second_pass.py`; vault file names (`secrets.dat`/`.bck`) identical across all four
  build paths; `vault.properties` (ISO-8859-1) vs `vault.properties.plist` is a per-platform storage
  format difference, not a drift.
* `app_name` / `CFBundleDisplayName` / jpackage `--name` all say **OfflineOTP**.
* All seven workflows build on JDK 17; the desktop packaged resources (`offlineotp.png`,
  `offlineotp.ico`) are all referenced; logging idioms differ per build and are platform facilities.
* The QR display context is uniform: shared `QrCodeDialog` at 220.dp, black-on-white literals, host
  supplies the matrix — iOS/desktop use the matrix overload, Android the bitmap overload; display size
  and chrome were never divergent.
* All five QR readers accept L+M+Q+H by construction (language rule, not a flag) and apply the shared
  `ImageLimits` bounds before decoding; the iPhone image reader releases its rendered `CGImage`.
* The four strings the dormant screen owned in the base catalogue are classified (`DEAD`:
  `settings_key_clear_keystore`, `settings_desc_enable_screenshot`; `DORMANT`:
  `settings_desc_clear_keystore`, `settings_desc_special_features`), so the census stays green for a
  deliberate reason.
* The fifth-pass "measured consistent" list (About pipeline, `forest.json` theme, `OtpTiming`, inactivity
  600 s/3600 s, icon pipelines, preferences catalogue pair, retention/backup defaults, backup posture,
  cleartext, `http://fairuniversal.com`) was not re-measured.

## Not an inconsistency

* Per-platform QR generation mechanisms (zxing vs CoreImage) — the mechanisms legitimately differ;
  the *contract* (ECC L, 4-module quiet zone) was the shared thing and is shared now (`test_sixth_pass.py`).
* Per-platform storage formats (plist vs properties), permission models, packaging formats.
* The phone-only `pref_theme_mode` machinery — Android-only by capability; the shared contract is
  the Compose theme; it is wired on Android already.
* The dormant 31-locale translation families for the deleted screen's summaries — kept deliberately
  (see finding 3), prunable in one dedicated slice.
* Desktop has no appearance switch and the iPhone keeps its `ui_theme` read path with no control — a
  product decision, recorded as `needs-decision` in the parity table, not an oversight to paper over.
* `vault.properties.plist` vs `vault.properties` (see consistent list).

## Status after the fixes

| Finding | What changed | What holds it |
| --- | --- | --- |
| 1 (desktop appearance) | Both sites call shared `forestAppearanceFrom`; hand `when` and `trySaveTheme` deleted | `test_sixth_pass.py`, `test_settings_feature_parity.py` |
| 2 (QR matrix) | iPhone ECC **L** + 4-module quiet zone; desktop dead renderer deleted; readers audited | `test_sixth_pass.py` |
| 3 (dead drawables/screen) | 36 drawable files deleted; `preferences_special.xml` deleted; census classified | `test_sixth_pass.py`, `test_unreferenced_strings.py` |
| 4 (app-switcher guard) | Guard re-pointed at the live surfaces; dormant-file absence asserted | `test_app_switcher_setting.py` |
| 5 (citation guard) | Anchored citations (`path:line#id`); all rows re-verified; `theme` → `needs-decision`; `revealTimeout` re-anchored; revision note added | `test_settings_feature_parity.py` |

Guard suite after the fixes: **1896 tests** (1885 + 11), 3 skipped, `python3 -m unittest discover -s
scripts/tests` under a pyyaml-equipped interpreter (the bare system python here lacks `yaml`, which
blocks ten modules from loading — all pass with it; environmental). `run.sh` (artwork + checks),
`compile-ui.sh` (411 tests) and `compile-core.sh` (455 tests) pass; the desktop gate's four failures
reproduce on `d57a331` and are environmental; nothing was built with Gradle, no Kotlin/Native link, no
Xcode.

## What remains

1. **The fourth-pass findings, in their own order** — the wording decision queue (finding 3), the iPhone's
   8 MiB-vs-4 MiB import guard (finding 2), the preference-vocabulary catalogues (finding 1), the
   desktop's thumbnail-bound re-implementation (finding 4) and the `EntryListPolicy` bridge (finding 5).
2. **The appearance contract wants one proof** — a real host passing a non-`System` appearance under real
   Compose; until then the row stays source-verified.
3. **The build #213 App-target compile confirmation** — the next `ios.yml` dispatch; the iOS edits in
   this pass ride the same confirmation.
4. **The parity `theme` row wants a decision** — a control on the desktop/iPhone, or a recorded note
   that the phone keeps the only switch.
5. **Pruning the 31-locale families** of `settings_desc_clear_keystore` and `settings_desc_special_features`
   (kept by decision here).
