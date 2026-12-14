# Cross-build inconsistencies that have no reason to be (twelfth pass)

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Twelfth pass, 2026-12-09, on `arena/1ae9ce5a-offlineotp` at `7ff6808` (branched from `master`).
Method is the same as every earlier pass: the tree is read, never inferred from a document; every
finding names file and line; every fix moves a guard with it; nothing here is a Gradle, Xcode,
aapt or device claim. The guard suite after this pass reads **1951 tests, 3 skipped — OK**
(`python3 -m unittest discover -s scripts/tests`, this machine). The eleventh pass reported 1938;
it was not re-measured at this pass's start, so the delta mixes new guards with re-measurements.
The iPhone changes still ride the next `ios.yml` dispatch; the Swift compiler is the first real
check of the iOS wiring here, and this pass does not claim it.

## What this pass is

The eleventh pass closed the "settings did save" announcement. This pass asked the same question of
the hardware-OATH and copy flows — *the event is the platform's, the sentence is the product's —
and of the six ways the three builds word them. It is again a measurement plus the fixes the
measurements proved; it is not a port, a redesign, or a translation programme.

Literal census re-measured after the fixes (`test_cross_build_audit.py`, pinned): Android host
code 85 distinct English literals (was 95 at the 2026-11-20 audit, 87 after the eleventh pass),
desktop 194 (217, then 208), iPhone 129 (170, then 150). The remaining literals are GUI chrome and
guard chrome under the recorded English-only decision for the desktop and the iPhone; the
enforceable rule — no host may retype a sentence the catalogue already names — is held by
`test_host_sentence_duplicates.py` and the wording guards.

## Findings

### 1. The copy-failure notice was typed in six places and existed in three wordings — applied

"The vault could not be saved, so nothing was copied" had no catalogue entry and no single wording:
six Android call sites typed `Not copied: the vault could not be saved or the session changed.`
(the toast in `AndroidVaultController.kt`, six identical literals), the iPhone had two fallbacks
(`ComposeVaultHost.swift` — `Token not copied:…` and `Not copied:…`), the desktop typed
`Nothing was copied: the vault could not be saved.` at `ComposeMain.kt`, and the desktop's
hardware-copy control said `Copy canceled. The account may already be written to the key…`
(`DesktopHardwareCopy.kt` `INTERRUPTED`). Android had translated none of it; the sentence was
ine of the ~350 untranslated names by accident, not by decision.

Fix: `VaultControllerStrings.copyNotSaved` ("Nothing was copied: the vault could not be saved.") is
the one home. Android reads the new base-locale `toast_copy_not_saved` (the other locales fall
back to English, consistent with the recorded `MissingTranslation` ignore on that file) and all six
call sites route through it; the two iPhone fallbacks and the desktop Compose line read the
catalogue; the desktop hardware-copy control reads `VaultSentences.hardware.seedUncertain` (see
finding 3). `scripts/tests/test_copy_not_saved_wording.py` pins the sentence byte-for-byte and the
five call sites. Android's six sites all typed the same English sentence themselves (the controller's own comment
records that it reads the catalogue for other messages), so the defect was duplication and absence
from the catalogue and from resources, not six diverging translations.

### 2. The seed-copy completion sentence existed in three wordings — applied

The same event — the seed reached the key — was worded "Account copied to key. Check that the
codes work before removing the app copy." (Android `hardware_copy_done`), "Account copied. The
vault entry was not removed. Verify codes on the key; HOTP counters are independent." (iPhone
`ComposeVaultHost`), and "Copied to key with touch required. Vault entry unchanged." (desktop
`ComposeMain.kt`). The two empty-picker and single-account refusals were split the same way:
`hardware_no_candidates` vs a desktop-typed literal; the iPhone's per-account refusal had nowhere
at all. Fix: `VaultHardwareStrings.seedDone`, `oathReady`, `seedNoCandidates`, `seedUnsupported`
(catalogue, byte-pinned); the iPhone and desktop read them; `seedDone` is pinned equal to
`hardware_copy_done` and `seedNoCandidates` to `hardware_no_candidates`
(`test_hardware_oath_wording.py`), so the three builds show one sentence. The desktop's
touch-required nuance is deliberately dropped: the shared sentence says what matters (verify the
codes before removing the app copy), the touch requirement is stated by the flow's own consent
text, and one wording everywhere is the point of the catalogue.

### 3. The hardware copy/HOTP/operation uncertain sentences existed in three trees — applied

A cancelled or answered-late command may already have changed the key; the user must be told to
read the key before retrying. That warning existed as `hardware_copy_uncertain`
(Android), `INTERRUPTED` (desktop `DesktopHardwareCopy.kt`) and the iPhone's `HardwareOathWriter`
literal; the HOTP counter-uncertain and the generic operation-failure wordings were split the same
way; the Canceled-mutation branch of the desktop OATH control collapsed rename- and
delete-uncertain into one generic "may already have changed" sentence. Fix: `VaultHardwareStrings.
seedUncertain`/`hotpUncertain`/`oathOperationFailed` (catalogue); the Android `hardware_copy_uncertain`
base string re-texted to the catalogue wording (no `values-*/strings_hardware.xml` exists — the
file ships base-only with `MissingTranslation` ignored, so there was no translation drift to
reconcile); the desktop control classes and both Apple hosts read the catalogue; the
Canceled-mutation branch now distinguishes rename (renameUncertain) from delete (deleteUncertain)
by target, and its non-mutation failure branch reads `oathOperationFailed`. Pinned in
`test_hardware_oath_wording.py` and `test_hardware_cancel_warning.py`; the dead `INTERRUPTED`
constant is gone.

### 4. The rekey completion sentence's second half was typed per build — applied

`VaultStore.swift` showed "Vault password updated. Turn quick unlock back on if desired." while
`vaultPasswordUpdated` ("Vault password updated." in the catalogue) existed without the
follow-up clause. The iPhone had the only copy of the full sentence. Fix: the follow-up is
`VaultControllerStrings.rekeyFollowUpQuickUnlock` (" Turn quick unlock back on if desired.", with
the leading space load-bearing and byte-pinned); the iPhone composes the two halves; Android and
the desktop are untouched (neither shows this second sentence on its rekey surface today).
`scripts/tests/test_copy_not_saved_wording.py` pins both halves and the concatenation.

### 5. The `:ui-foundation` iOS bridge layer shipped five classes with no caller — deleted

`AutoLockViewController.kt`, `BiometricEnableViewController.kt`, `EntryConfirmationViewController.kt`,
`PasswordChangeViewController.kt` and `PreferencesImportViewController.kt` held public Compose-dialog
wrappers the Swift host never opens — it drives the shared surfaces directly. 249 lines of dead
Compose-on-iOS surface in total. Deleted (`git rm`'d); `ScannerOverlayMetrics` in
`ScannerControlsViewController.kt` is private now (it was public and unreferenced outside its file).
`scripts/tests/test_ios_foundation_iosmain.py` fails if a public iosMain class ships without a
Swift call site, or if a deleted bridge returns. Three wrappers remain public because the Swift app
opens them (`AboutViewController.kt`, `ScannerControlsViewController.kt`,
`PortableVaultViewController.kt`) — the guard checks the consumer side, not the declaration side.

### 6. The used-tokens notice was typed by the desktop twice — applied

`ComposeMain.kt` typed `Token usage` and the full reveal/copy explanation inline; the catalogue
already named both (`VaultSentences.preferences.tokenUsageTitle`/`tokenUsageMessage`). Both now
read the catalogue; pinned in `test_copy_not_saved_wording.py`.

### 7. The "Don't show this message again" hint was English in eight locales — applied

`dialog_hint_dont_show_again` was translated in 22 of 30 locales and byte-identical English in
`values-{ar,ast,bg,cs,iw,ja,sl,uk}`. All eight now carry translations (this pass; translator
review still recommended, like every `values-*` entry — they were not machine-localised from an
external service). `docs/translation-coverage.md` is refreshed: 976 base names (was 975, the
`toast_copy_not_saved` addition), 727 absent from every locale (was 726), the rest-of-roster
bucket 351 (was 350), `strings_main.xml` 100 names (was 99); per-locale floors are unchanged.
`string-coverage-report.py` re-run clean; `test_locale_coverage.py` passes.

### 8. The Kotlin sandbox stub drifted behind the resource set — regenerated

Adding `toast_copy_not_saved` shifted every subsequent app id; the checked-in
`scripts/kotlin-sandbox/stubs/.../R.kt` was stale. `generate-r-stub.py` re-run; `--check` passes;
`test_r_stub.py` (every stub member exists in `app/src/main/res`) passes.

## Recorded, not converted

* **The hardware FIDO (enroll/unlock) sentences exist three ways with no catalogue.** iPhone:
  `ComposeVaultHost.swift:2228` ("Hardware unlock enrolled. Keep your vault password. Lock and test
  the enrolled key."), `:2229` (record could not be saved), `:2230` ("Enrollment failed."), `:2237`
  ("Local unlock record removed…"), `:2845` ("Allow counter advancement before calculating HOTP.");
  `HardwareFidoReader.swift:47` ("Invalid PIN or vault key."), `:74` ("Enrollment failed, timed out
  or was cancelled. … A credential may already have been created on the key; cancellation cannot
  undo that."), `:81` (record invalid), `:92` (unlock failed/timed out/cancelled). Desktop:
  `ComposeMain.kt:288` ("Enrollment saved. …"), `:289` ("Enrollment did not report success. … An
  authenticator credential or local record may already have been created."), `:1244` (the hardware
  removal confirmation paragraph), `:1260` ("No PC/SC security key found."). Android:
  `strings_hardware.xml` (`hardware_enroll_done`, `hardware_enroll_password_only`,
  `hardware_enroll_warning`, `hardware_remove_confirm`, `hardware_remove_done`,
  `hardware_unlock_notice` — base-only, untranslated by policy). Two of these are
  uncertain-class — credential may already exist on the key — the same severity class as
  finding 3, and they are not fixed here because they need their own Android-face decision
  (which `hardware_*` resources, which faces) and a build, not a tail-of-pass edit. This finding
  exists so the next pass starts from the list, not from a re-scan.
* **The Android duplicate-text census: 23 pairs of distinct names carry identical English text**
  in the base catalogue (e.g. `compose_password_change_title` / `compose_password_change_submit` /
  `menu_main_change_password` = "Change vault password"; `compose_oath_password_field` /
  `hardware_oath_password_hint` = "OATH password (optional; re-enter per operation)"). Most are
  compose-face/base-face pairs by construction. Merging is the fifth-pass recipe (six merged then),
  but each pair needs a translator or a face-alias decision; recorded with the full list reproducible by
  `python3` over `values/` (any two `<string>` elements with identical normalised text, length ≥ 12).
* **The two clipboard/idle notices** — iPhone `ComposeVaultHost.swift:2289` ("Code copied. Clipboard
  clears automatically.") and `HardwareOathReader.swift` guard literals (45 chars+ refusal sentences
  for malformed renames/deletes) — unconverted; they have no Android/desktop counterpart and no
  catalogue home today.
* **The Android framework-string reliance is by platform, not bug.** 89 call sites in 9 files under
  `app/src/main` read `android.R.string.ok` (43) or `android.R.string.cancel` (46) — the dialogs are
  native, and the words follow the device language. The app owns `button_cancel` (base + 30 locales,
  translated) and no `button_ok` at all. The fix is minting `button_ok` and migrating (mechanical,
  ~89 sites, plus one new translatable name in every `values-*`) — a scope decision, not a drive-by;
  recorded with the counts so it can be scheduled.
* **The remaining ~129 iPhone and ~194 desktop literals** are GUI chrome under the recorded
  English-only decision (`docs/translation-coverage.md`); the retyped-catalogue subset is zero
  and guarded.

## Checked and not findings

* `ThumbnailCatalog.swift` (iOS OfflineOTPKit) is generated from `:core`'s
  `ThumbnailCatalog.kt` by `scripts/ios/generate-thumbnail-catalog.py` and pinned equal to it by
  `test_ios_app.py`; the iOS QR reader enforces the shared `ImageLimits`
  (`MAX_IMAGE_DIMENSION` 8192 / `MAX_IMAGE_PIXELS` 4 000 000, `:shared-domain`) before Vision runs —
  the `:core` bounds are wired through `InputPolicy` and `IosQrImageReader.kt`, not duplicated.
* The iPhone reads `SharedFeedback.shared.durationSeconds` for its toast expiry
  (`ComposeVaultHost.swift`); the lifetime is one constant on all three builds.
* `values-*/strings_hardware.xml` does not exist: the hardware strings are base-locale with
  `MissingTranslation` ignored, so the `hardware_copy_uncertain` re-text introduced no locale drift.
* `shared/` holds no notice catalogue; the one shared wording home is `:ui-contract`'s
  `VaultSentences` (plus the ui-foundation `*Strings` classes) — Kotlin, not resources.
* The five deleted iosMain bridges had zero references outside their own files (verified by
  identifier sweep before deletion, and by the new guard after).

## What this pass does not claim

* No Gradle, no Xcode, no aapt, no device, no Notarisation. The iPhone changes ride the next
  `ios.yml` dispatch; `DesktopHardwareCopy`/`DesktopHardwareOath`/`ComposeMain` compile is
  unverified here (no JDK in this environment); the Kotlin sandbox R stub and the wording guards
  are the only executable checks that moved.
* The eight new translations are not reviewer-approved; they should ride the normal translation
  review like every other `values-*` entry.
* The "recorded, not converted" list above is explicitly open; none of it is silently triaged as done.
* No dead-`val` re-scan beyond the files this pass touched; a full Kotlin re-scan needs a compiler
  this environment does not have.
* Nothing here is committed or pushed; that waits for an explicit say-so.

## Status

| Finding | State |
| --- | --- |
| 1 (copy-failure notice in six shapes, three wordings) | applied — `VaultControllerStrings.copyNotSaved` + `toast_copy_not_saved` (base) + `test_copy_not_saved_wording.py` |
| 2 (seed-copy completion, empty-picker and refusal sentences) | applied — `VaultHardwareStrings.seedDone`/`seedNoCandidates`/`seedUnsupported`/`oathReady`; Android faces pinned |
| 3 (hardware copy/HOTP/operation uncertain wordings) | applied — `seedUncertain`/`hotpUncertain`/`oathOperationFailed`; desktop+Apple read catalogue; `INTERRUPTED` deleted |
| 4 (rekey follow-up sentence) | applied — `rekeyFollowUpQuickUnlock` appended to `vaultPasswordUpdated` on iOS |
| 5 (five dead iosMain Compose bridges) | applied — deleted; `test_ios_foundation_iosmain.py` guards; `ScannerOverlayMetrics` private |
| 6 (used-tokens notice retyped) | applied — reads `VaultSentences.preferences.tokenUsage*` |
| 7 (`dialog_hint_dont_show_again` English in 8 locales) | applied — translated (ar, ast, bg, cs, iw, ja, sl, uk); decision doc refreshed to 976/727/351 |
| 8 (R stub drift after resource change) | applied — stub regenerated, `--check` green |

## What remains

1. On an equipped host: `./gradlew :app:assembleDebug` (or the normal gate) and the desktop compile;
   then the `ios.yml` dispatch for the Swift wiring.
2. The FIDO enrollment/unlock wording family (see "Recorded, not converted") — its own pass.
3. `button_ok` migration for the 89 framework-string call sites, with the translation decision.
4. The 23-pair duplicate-text census, translator-reviewed.
5. Committing and pushing this branch's change set, and the PR — only on your say-so. The
   `CHANGELOG.md` "Unreleased" entry for this pass is written and rides with it.
