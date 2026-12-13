# The phone's settings rows, measured on the other builds (2026-11-20)

The settings-page slice made the phone draw the shared settings rows under the shared keys. The
question left open in the other direction was the reverse: the phone states about two dozen settings
rows that no other build states, and the first reading of that was "the desktop and the iPhone lack
these features". This document measures that sentence instead of assuming it, because the answer
changes what the next slice should do: a feature that is missing is work, a feature that is drawn in
another place is a decision, and a setting that belongs to the platform is neither.

Method: for each row `VaultSurfaceCatalogue` declares for `SurfaceHost.ANDROID` only, the setting's
own name was searched across `desktop/src`, `desktop-compose/src`, `ui/src/jvmHostMain`,
`ui-model/src`, `ui-foundation/src`, `ui-contract/src`, `shared-domain/src` and `ios/App/Sources`. A
row is only called *presented elsewhere* when another build reads or writes the same setting, and the
verdict names the file and line that reads it. `scripts/tests/test_settings_feature_parity.py` keeps
this table and the inventory in step, and checks every citation — since 2026-12-09, each citation also
names the identifier the cited line must contain, so a line number that still points at *a* line but
no longer at the claim fails the guard instead of passing silently.

The verdicts are four:

| Verdict | Meaning |
| --- | --- |
| `presented-elsewhere` | The other builds have the setting; they draw it in a shared dialog instead of as a row of its own. |
| `same-feature-two-keys` | Two builds state one feature under two keys; the inventory cannot see the pair. |
| `platform-surface` | The setting is a platform capability (app locale, screen capture policy, OS backup service, KeyStore). No other build can have it. |
| `needs-decision` | The setting exists on both sides but the flows are not the same thing, so lifting the row is a product decision rather than a move. |

## The table

| Row | Verdict | Where the other builds read it |
| --- | --- | --- |
| `authentication` | `platform-surface` | The vault's authentication method is Android's own flow (`AuthMethod` appears in no desktop, iOS or shared file): `SettingsActivity.showSharedAuthentication`. |
| `encryption` | `platform-surface` | `EncryptionType` and `ChangeEncryptionTask` live in `app`; no desktop, iOS or shared file names either. |
| `biometricUnlock` | `same-feature-two-keys` | The iPhone states the same feature as `biometric` (`ios/App/Sources/ComposeVaultHost.swift:997#biometricSurface`) with its own flow; the phone's row is `app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt:539#showSharedBiometricSelection`. |
| `panicActions` | `platform-surface` | `panic` appears in no desktop or iOS file; the phone answers it with `PanicResponderActivity`. |
| `screenPrivacy` | `platform-surface` | Screen-capture and app-switcher policy: `SettingsActivity.applyScreenshotPolicyForForeground`. |
| `inputProtection` | `platform-surface` | `Settings.getBlockAccessibility` never reaches a desktop or iOS file. |
| `revealTimeout` | `presented-elsewhere` | Desktop card display: `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt:36#readTapToRevealTimeout`. iPhone: `ios/App/Sources/ComposeVaultHost.swift:940#tapToRevealTimeoutSeconds`. |
| `language` | `platform-surface` | The phone overrides its own locale; the desktop and the iPhone follow the OS language. |
| `themeMode` | `platform-surface` | The phone's light/dark/auto setting; the other builds follow the system appearance. |
| `blackAuto` | `presented-elsewhere` | The desktop draws the policy in the appearance switch it gained: `desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt:1662#SettingsSurface.Appearance`, backed by the portable sibling key `ui_theme_black_auto` (`core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PreferencesExport.kt:201#UI_THEME_BLACK_AUTO`, `shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/IosPreferencesCodec.kt:16#ui_theme_black_auto`) and honoured by the shared theme (`ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestTheme.kt:256#blackInAuto`). The iPhone now draws the same switch from its settings page — the shared `appearance` row in the preferences section (`ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsSurfaces.kt:57#appearance`, the shared dialog from `ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt:179#SettingsSurface.Appearance`) — persists the pair through its portable preferences port (`ios/App/Sources/VaultStore.swift:897#saveAppearance`) and applies it with the theme pair (`ios/App/Sources/VaultStore.swift:704#applySharedAppearance` — `ForestThemeState.selectBlackInAuto`). The phone keeps its own black-in-auto row; its shared Compose surfaces honor the flag through the same mechanism (`app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Settings.kt:564#selectComposeAppearance`). |
| `theme` | `needs-decision` | All three builds store and honor `ui_theme` (`system`, `light`, `dark`, `black`), and all three now draw a control: the phone its own rows (its storage stays its own — `pref_theme_mode`/`pref_theme`/`pref_theme_black_auto` — though the shared Compose surfaces beside them now publish the same System+black-in-auto pair the other builds publish, `app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Settings.kt:564#selectComposeAppearance`); the desktop draws the appearance switch (`desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt:1662#SettingsSurface.Appearance`); the iPhone draws the same switch from its preferences section (`ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsSurfaces.kt:57#appearance`, `ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt:179#SettingsSurface.Appearance`) and writes the pair through its preferences port (`ios/App/Sources/VaultStore.swift:897#saveAppearance`, `:704#applySharedAppearance`). Whether the phone migrates to the portable pair — or every build records why it never will — stays the open product decision. |
| `vaultBehavior` | `presented-elsewhere` | Its three flags are the desktop card display's: `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt:34#readHideGlobalTimeout`, `:38#readFocusSearchOnStart`, `:40#readMinimizeOnCopy`; the iPhone's: `ios/App/Sources/ComposeVaultHost.swift:364#hideGlobalTimeout`, `:365#focusSearchOnStart`. |
| `tagBehavior` | `presented-elsewhere` | Desktop stores it (`desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt:207#savedTagFunctionality`) and cycles it from the filter row (`ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultScreen.kt:53#onCycleTagRule`); the iPhone cycles it in `ios/App/Sources/ComposeVaultHost.swift:407#toggleTagRule`. |
| `singleTap` | `presented-elsewhere` | Desktop: `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt:30#readTapSingle`; iPhone: `ios/App/Sources/VaultStore.swift:175#tapSingleSettingKey`. |
| `doubleTap` | `presented-elsewhere` | Desktop: `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt:32#readTapDouble`; iPhone: `ios/App/Sources/ComposeVaultHost.swift:939#tapDouble`. |
| `backupBroadcasts` | `platform-surface` | The encrypted-backup broadcast receiver and its unique WorkManager job are Android's backup service. |
| `separateBackupPassword` | `presented-elsewhere` | The desktop passes a backup password of its own into `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/storage/DesktopAutomaticBackupStore.kt:12#Configuration` from its automatic-backup dialog (`desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt:1212#AutomaticBackupSurfaceContent`). |
| `backupPasswordSource` | `presented-elsewhere` | Same two files: the dialog offers a vault copy or a password, the configuration carries which (`desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt:1215#vaultCopyEnabled`). |
| `autoBackupMode` | `presented-elsewhere` | The shared automatic-backup dialog the desktop and the iPhone open: `ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutomaticBackupDialog.kt:16#AutomaticBackupDialog`. |
| `backupFiles` | `needs-decision` | The append-date half is the desktop's `BACKUP_TIMESTAMP` row; the "ask every time" half has no desktop counterpart, because the desktop always answers through a save dialog. |
| `backupRetention` | `presented-elsewhere` | The desktop's configuration keeps the count: `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/storage/DesktopAutomaticBackupStore.kt:12#Configuration`. |
| `backupFolder` | `presented-elsewhere` | The same configuration's folder, chosen in the shared dialog: `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/storage/DesktopAutomaticBackupStore.kt:12#Configuration`. |
| `specialFeatures` | `platform-surface` | The phone's hidden-features switch gates Android-only extras. |
| `resetKeyStore` | `platform-surface` | KeyStore wipe and key regeneration are Android's keystore. |

## What the measurement changes

* **There is no wholesale lift to do.** Fifteen of the twenty-four rows are capabilities another build
  already has, drawn inside a shared dialog (card display, filter row, automatic backup) instead of as
  rows of their own; seven are platform surfaces. An earlier plan that lifted all twenty-four into
  shared rows would have added fourteen duplicate entry points for settings the other builds already
  offer, which is exactly what `noPageDrawsOneFeatureUnderTwoKeys` exists to prevent.
* **One genuine gap in the inventory: `biometricUnlock` / `biometric`.** The pair is one feature with
  two keys and two flows — the phone offers disabled/enabled and then a KeyStore enrolment, the iPhone
  asks for the vault password and calls `BiometricEnableDialog`. The duplicate-key guard does not see
  it, because the two keys never share a host set: each is declared for one build. Settling it means
  choosing one flow, which is a product decision, not a rename.
* **One row left undecided on purpose:** `backupFiles`, whose two checkboxes are two unrelated
  behaviours that another build splits differently.

## Revision 2026-12-09 (sixth pass)

Every citation in the table carries an anchor now (`path:line#identifier`), and
`test_settings_feature_parity.py` requires the cited line to name it — the fifth pass found that a
citation could rot in content while the line number stayed valid, and the guard could not see that.
The rows were re-verified against the code as of this revision.

Two corrections fell out of that re-verification:

* **`theme`** is re-classified from `platform-surface` to `needs-decision`. Its evidence
  (`ComposeMain.kt:117`, an import line) no longer supported the claim "the desktop imports one fixed
  theme": the desktop resolves a stored `ui_theme` through the shared `forestAppearanceFrom` at
  startup and after a preferences import (2026-12-09), the iPhone maps its own stored `ui_theme`
  onto `ForestAppearance` in `VaultStore.swift`, and neither build draws a control of its own.
  Whether the other builds grow a row — or record that the phone keeps the only switch — is a
  product decision, not a move.
* **`revealTimeout`**'s iPhone citation now points at the `tapToRevealTimeoutSeconds` entry in the
  card-display snapshot (`ComposeVaultHost.swift:945`), which is where the iPhone states the setting;
  the desktop card-display citation is unchanged.

## Revision 2026-11-20 (the appearance switch)

The desktop stopped being a read-only consumer of `ui_theme` and gained the switch. The Android
inventory's appearance rows were never lift candidates — the phone's storage is its own — but the
shared policy was portable all along, and the desktop just could not see it.

* **One appearance dialog.** `:ui-foundation` gained `AppearanceDialog` (`AppearanceStrings` beside it):
  the portable `ui_theme` vocabulary (`system`, `light`, `dark`, `black`) plus the sibling
  "black when the system is dark" flag, drawn only while the system-following option is selected. Every
  Compose host can render it; the desktop is the first to. The phone still draws its own rows; migrating
  its `pref_theme_mode`/`pref_theme`/`pref_theme_black_auto` onto the portable pair is the open product
  decision the `theme` row above names — this change does not pre-empt it, and the appearance row is
  declared for `SurfaceHost.DESKTOP` alone in the shared catalogue for that reason.
* **The storage is the portable pair.** The desktop reads and writes `ui_theme` (unchanged) and the new
  sibling `ui_theme_black_auto` (BOOLEAN, stored as the desktop store's `"true"`/`"false"`). The key was
  added to the desktop's interchange catalog (`PreferencesExport.desktopCatalog`) and the iPhone's
  (`IosPreferencesCodec.catalog`) in the same edit, so a preferences bundle round-trips it everywhere; the
  iPhone parses the key at boot and after a preferences import and applies it with the theme pair
  (`VaultStore.storedThemeBlackAuto` → `ForestThemeState.selectBlackInAuto`), and draws no control of its
  own — recorded under `blackAuto` above rather than papered over.
* **The theme honors it.** `ForestThemeState` gained `blackInAuto` (default false, so no existing host
  changes) and `selectBlackInAuto`; the shared `ForestTheme` resolves
  `System + blackInAuto + systemDark` to the black scheme before picking the scheme and the
  `LocalForestAppearance` it publishes. The phone applies its own equivalent inside
  `forestAppearanceFor`; both computations agree, and each build has exactly one of them.
* **The desktop draws and dispatches the row.** `VaultTools.APPEARANCE` (label from
  `VaultStrings.appearance`) rides the shared tools dispatch; the desktop settings page draws it in the
  Preferences section, hidden until the host supplies the callback, and the shared page navigation gained
  Escape-to-back on the desktop and Android's Compose surfaces (a no-op where no such key exists). The
  dialog writes through `VaultController.trySaveAppearance` (rejecting any value outside the portable
  vocabulary so a corrupt caller cannot mint a third one) and applies `ForestThemeState` on save.
* **The desktop's shared-dialog words follow the OS language.** The translated faces of the Compose
  catalogue — copied from the Android `values*/strings_compose.xml` faces into the shared module by
  `scripts/generate-shared-compose-locales.py`, guarded by `scripts/tests/test_compose_locales_generation.py`
  and counted by `scripts/tests/test_compose_translations.py` — are now read by the desktop through
  `DesktopStrings`: the vault screen's counter label, auto-lock and browser-password export cancel/save
  words, the encrypted export/restore dialog words, and the copy-success notice, which the desktop now
  shows ("Copied to clipboard", the shared toast sentence in the OS language, transient on the shared
  lifetime). A key the faces do not carry falls back to the English default on the `*Strings` value —
  exactly what a locale without an Android resource does. The hardware-code notice reads
  `VaultSentences.hardware.codeCopied` instead of a desktop-only literal. Android's translated faces stay
  the source of truth; nothing is translated in this pass.
* **Not proven here:** Gradle, Xcode and rendering — no toolchain in this environment beyond the Kotlin
  sandbox, which type-checks every module touched (phase 0–7 green). The desktop sandbox gate already
  reported its five pre-existing failures at the recorded baseline commit; they are unchanged.

## Revision 2026-12-09 (the appearance switch reaches every build)

The acceptance question this revision answers is the standing one: after the appearance pass, does the
switch reach every build, or only the two that drew first? Measured, three gaps remained, and all three
are closed here — no platform capability was involved; the controls are Compose and the storage is the
portable pair everywhere it is used.

* **The iPhone draws the switch.** Its settings page gained the shared `appearance` row in the
  Preferences section (`ui-contract/.../VaultSettingsSurfaces.kt:57#appearance`, backed by
  `VaultSettingsStrings.appearance`/`appearanceDetail`), which opens the same `AppearanceDialog` the
  desktop renders, hosted as a shared Compose dialog over the page
  (`ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt:179#SettingsSurface.Appearance`).
  The dialog's words are the shared English defaults, which is what this host renders for every shared
  dialog (`VaultHostWording`); nothing is hand-translated here. Saving is one submission like every other
  settings row: the confirm confirms `PortablePreferenceRequest("appearance")`, the shared controller
  validates the pair in Kotlin (`appearanceChanges` in `VaultPreferenceSurfaces.kt`, wired into
  `beginPreferences` — an out-of-vocabulary `theme` or non-boolean `blackInAuto` refuses with
  `VaultControllerStrings.appearanceInvalid` and nothing closes), and the Swift side persists the
  validated map atomically through the portable preferences port in one `PropertyListSettings` merge
  (`ios/App/Sources/VaultStore.swift:897#saveAppearance(values:)` — the same `ui_theme`/`ui_theme_black_auto`
  keys the desktop writes, never a Swift-extracted draft), applies it through `ForestThemeState` /
  `applySharedAppearance`, and re-emits the settings page so its row reads the new value; a failed write
  keeps the stored pair and the dialog stays open with the host-worded reason, which the shared
  `AppearanceDialog` renders beside its buttons through its new optional `error` parameter (the desktop
  renders the same dialog without one — it saves silently — and the phone never opens it). The surface
  state carries the two values on info rows
  (`ui-contract/.../VaultPreferenceSurfaces.kt:70#appearance`), `PortableVaultController` admits the
  dialog's `theme`/`blackInAuto` edits (`EDITABLE`) and decorates the dialog with busy/refusal state
  (`PREFERENCE_OPERATIONS`, `withSubmissionState`), and the row is declared `SurfaceHost.IOS` in the
  inventory (`VaultSurfaceCatalogue`, `SETTINGS`/`PREFERENCES`) with `FEATURES` mapping
  `APPEARANCE` → `appearance`, and the key itself is declared in `VaultSurfaceKeys` (`APPEARANCE`, `ALL`)
  so the iPhone's dispatch table stays checked against the contract.
* **The phone's shared Compose surfaces honor the same mechanism.** The Android window keeps its own
  `setTheme` resolution, but the shared Compose surfaces were still selecting a *pre-resolved*
  `ForestAppearance` (a fixed `Black` for auto+black-in-dark), so the shared `ForestTheme`'s black-in-auto
  branch — the path every other build publishes into — was dead on the phone. `ThemedActivity` now calls
  `Settings.selectComposeAppearance()`
  (`app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Settings.kt:564#selectComposeAppearance`),
  which publishes `System` + the stored `pref_theme_black_auto` in the follow-the-OS case (the same pair
  the desktop and the iPhone publish) and the fixed selection otherwise. The phone's storage is unchanged
  and its own rows stay its own — the open product decision the `theme` row names is untouched, and the
  shared dialog still does not write the phone's keys.
* **Escape-to-back is already everywhere it can exist.** The 2026-11-20 pass put the Escape handler in
  the shared `SharedPageNavigation`, which is the frame every secondary page on all three builds renders.
  No build-specific change was needed for it in this revision.
* **The rows above moved.** `blackAuto` and `theme` state the current distribution of the control; the
  iPhone citations moved with the new code. The phone's gap in `test_vault_surface_catalogue.py`
  (`SETTINGS_GAPS["APPEARANCE"]`) stays exactly as it is — it describes the *phone*, whose storage the
  shared switch cannot write; the iPhone's new row is a shared row, not a gap.
* **Not proven here:** the Swift compile — no Swift toolchain in this environment; the Swift change rides
  the next `ios.yml` dispatch. Gradle, Xcode and rendering are likewise unrun; the Kotlin modules are
  verified through the sandbox only.
