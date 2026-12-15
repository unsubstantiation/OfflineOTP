# Shared GUI gaps audit — 2026-12-14

This is a read-only source audit of the shared Compose GUI convergence as of
branch base `4c32c8b`, with the working-tree Wording escape fix. It records what the
Python source guards pin, where the current source and the pins have drifted, and
which gaps remain before the shared presentation can be called complete. It is a
syntactic inventory, not a resolved call graph, a compile result or device evidence.

Earlier non-iOS verification is user-reported and does not extend to this dependency
refresh. iOS still runs Swift host orchestration around the shared Compose
presentation; the Kotlin cutover is in progress. No Gradle, Android SDK, Xcode or
native build was available for this pass. The `scripts/kotlin-sandbox` checks are
JVM-only sibling compiles with stubs and are not native validation.

## Method

The audit read:

- the shared UI modules (`ui-contract`, `ui-foundation`, `ui-model`, `ui` host
  adapters, `desktop-compose`, `iosMain`) and the native hosts (`app` activities,
  `desktop` control layer, iOS Swift hosts);
- the Python guard suite under `scripts/tests`, run it against the current tree and
  sorted failures into "guard pins drift from source" and "pre-existing baseline";
- the Android string resources (`values` and the 30 `values-*` locales) and the
  generated `ComposeLocales` table;
- the generated `gui-source-inventory.json` snapshot (refresh only with
  `scripts/audit_gui_sources.py --check` unless regeneration is intended).

## Guard drift (guard pins vs. source)

Targeted reruns of the guards relevant to shared UI convergence show the following
failures. Each is a difference between a guard's pinned literal and the current
source, not a runtime failure.

| Guard | Failing checks | Drift |
| --- | --- | --- |
| `test_confirmation_ownership` | 2 | four `ui-foundation` flows call `SingleChoiceSelectionDialog(` directly instead of going through `ConfirmationSurface.kt`; `ComposeDialogViews.kt` lacks the `MultiChoice` `ConfirmationSurfaceContent(ConfirmationSurface.MultiChoice(` request |
| `test_import_surface_ownership` | 1 | `SharedPreferencesImportFlow.kt` calls `PreferencesImportDialog(` directly instead of entering `ImportSurface.Preferences` |
| `test_shared_progress_strings` | 2 | `PreferencesExportComposeView` forwards `SharedProgressStrings` positionally rather than as a named `progress = strings` argument; only 5 `AndroidSharedProgressStrings.of(` call sites exist in `app/src/main` against the pinned 12 |
| `test_shared_ui_feedback` | 10 F + 1 E | Android hosts (`BackupActivity`, `MainActivityImportExport`, `HardwareKeyActivity`, `SettingsActivity`) predate the pinned shared-feedback call shapes; iOS host lacks the pinned scene identifiers |
| `test_settings_surface_ownership` | 3 | `SettingsSurface` dispatch is not present in `ComposeDialogViews.kt` or `SharedPortableSurface.kt`; `ComposeMain.kt` auto-lock callback differs |
| `test_backup_dialog_strings` | 1 | `ComposeDialogViews.kt` lacks the `onMigrateAndSnapshot = onMigrateAndSnapshot?.let` forwarding |
| `test_hardware_enrollment_strings` | 1 | `ComposeDialogViews.kt` lacks `hideSecondaryWarning = true` |
| `test_shared_dialog_frame` | 1 | `SharedSearchFieldsDialog.kt` draws dialog chrome outside `DialogComponents.kt` |
| `test_documentation_accuracy` | 4 | documentation index and cross-guide status phrases (fixed in this pass) |

Broader baseline failures in the full Python suite (`test_compose_ui_module`,
`test_shared_ui_feedback`, `CrossBuildAuditTest`, `AndroidSdkPackagesTest`,
`UnreferencedStringCensusTest`, `VaultSentencesTest`, and others) also predate this
branch. `test_compose_translations` passes. A full-suite comparison should be made
against a matching baseline rather than treated as green.

### Non-guard drift observed in source

- `SharedSearchFieldsDialog.kt` opens its own dialog chrome instead of using
  `SharedDialogFrame`.
- `SharedVaultScreenContent.kt` does not call `SharedVaultTagBar(`.
- `BiometricEnrollmentOption.kt` draws a raw `Checkbox(`.
- `SharedNumericSettingsFlow` calls `EntryCounterDialog(` directly.
- `desktop-compose/.../ComposeMain.kt` constructs `UriImportStrings()`,
  `PreferencesExportStrings()`/`SharedProgressStrings()`, `CopyFieldStrings()` and
  `VaultDialogStrings(` inline instead of resolving from `DesktopStrings`, and passes
  `relockOnBackgroundLabel = autoLockStrings.relockOnBackground` where the pinned
  desktop literal is `"Lock immediately when window is minimized"`.

## Wording and translation coverage

- The base `res/values` catalogue has 971 `<string>` names; 230 are translated in all
  30 locale directories. The 30 locale directories each carry roughly 231–250 names.
- The generated `ComposeLocales` table has 30 tags. `compose_*` keys live in
  `strings_compose.xml` (343 names); 205 are referenced in source and 5 are fully
  translated.
- Eleven `fun of(locale)` resolvers in `ui-foundation` (plus `SharedVaultStrings` in
  `ui-model` and `VaultLocalizedWording`/`PortablePageChrome` in `ui-contract`) chain
  `ComposeLocales.of(locale, key) ?: fallback`. `EXTRA_KEYS` in
  `scripts/generate-shared-compose-locales.py` lists 113 keys, 28 fully translated.
- There are 57 `*Strings` data classes in the shared modules and 49 Android
  `Android*Strings` mappers; 392 mapper keys with 43 translated.
- Locale gaps: 738 base names are absent from `values-de`; seven names exist in only
  four or five locales (backup-receiver and settings error copy); four settings
  timeout/keystore names exist in 29 locales.
- `docs/translation-coverage.md` is the policy: no machine translation, never mark a
  shared name `translatable="false"`, and the shared roster only grows.

The remaining wording gap is not a missing mechanism: several shared `*Strings`
classes have no locale resolver at all (manual entry, password entry, navigation,
`VaultDialogStrings`, `PortableSurfaceRendererStrings`, card layout, automatic
backup, camera capture, copy field, hardware enrollment/transport, portable card and
empty-state strings). Candidate base keys already fully translated in every locale
were identified for promotion into `EXTRA_KEYS`, but no translation data was added in
this pass.

## Host orchestration

`docs/shared-ui-ownership-review.md` defines U1–U6. At the audited revision U2 and U3
have common source owners; U1 and U4 have partial shared migrations; U5 and U6 remain
host-owned application state around shared rendering. The remaining host authority
(precise session/key checks, atomic writes, workers, pickers, camera, USB/NFC and
biometric services) is intentionally native.

## What this audit does not establish

No Gradle build, Xcode build, simulator, device or workflow ran. The Kotlin sandbox
compiles are JVM-only with stubs. Passing source guards prove only source shape. The
`gui-source-inventory.json` snapshot is syntactic and not a call graph. Native
compilation, lifecycle, visual parity and translation completeness remain open.
