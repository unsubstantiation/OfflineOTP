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
| `biometricUnlock` | `same-feature-two-keys` | The iPhone states the same feature as `biometric` (`ios/App/Sources/ComposeVaultHost.swift:1002#biometricSurface`) with its own flow; the phone's row is `app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt:584#showSharedBiometricSelection`. |
| `panicActions` | `platform-surface` | `panic` appears in no desktop or iOS file; the phone answers it with `PanicResponderActivity`. |
| `screenPrivacy` | `platform-surface` | Screen-capture and app-switcher policy: `SettingsActivity.applyScreenshotPolicyForForeground`. |
| `inputProtection` | `platform-surface` | `Settings.getBlockAccessibility` never reaches a desktop or iOS file. |
| `revealTimeout` | `presented-elsewhere` | Desktop card display: `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt:34#readTapToRevealTimeout`. iPhone: `ios/App/Sources/ComposeVaultHost.swift:945#tapToRevealTimeoutSeconds`. |
| `language` | `platform-surface` | The phone overrides its own locale; the desktop and the iPhone follow the OS language. |
| `themeMode` | `platform-surface` | The phone's light/dark/auto setting; the other builds follow the system appearance. |
| `blackAuto` | `platform-surface` | "Black in auto mode" is a phone theme policy. |
| `theme` | `needs-decision` | All three builds store and honor `ui_theme` (`system`, `light`, `dark`, `black`); only the phone draws a switch. The desktop resolves it through the shared `forestAppearanceFrom` at startup and after a preferences import (`desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt:176#forestAppearanceFrom`, `:1535#forestAppearanceFrom`); the iPhone through its own switch onto `ForestAppearance` (`ios/App/Sources/VaultStore.swift:685#applySharedAppearance`). Whether the other builds grow a row or record the phone-only choice is a product decision. |
| `vaultBehavior` | `presented-elsewhere` | Its three flags are the desktop card display's: `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt:32#readHideGlobalTimeout`, `:38#readFocusSearchOnStart`, `:40#readMinimizeOnCopy`; the iPhone's: `ios/App/Sources/ComposeVaultHost.swift:363#hideGlobalTimeout`, `:365#focusSearchOnStart`. |
| `tagBehavior` | `presented-elsewhere` | Desktop stores it (`desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt:185#savedTagFunctionality`) and cycles it from the filter row (`ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultComponents.kt:86#cycleTagRule`); the iPhone cycles it in `ios/App/Sources/ComposeVaultHost.swift:406#toggleTagRule`. |
| `singleTap` | `presented-elsewhere` | Desktop: `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt:28#readTapSingle`; iPhone: `ios/App/Sources/VaultStore.swift:175#tapSingleSettingKey`. |
| `doubleTap` | `presented-elsewhere` | Desktop: `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt:30#readTapDouble`; iPhone: `ios/App/Sources/ComposeVaultHost.swift:944#tapDouble`. |
| `backupBroadcasts` | `platform-surface` | The encrypted-backup broadcast receiver and its unique WorkManager job are Android's backup service. |
| `separateBackupPassword` | `presented-elsewhere` | The desktop passes a backup password of its own into `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/storage/DesktopAutomaticBackupStore.kt:12#Configuration` from its automatic-backup dialog (`desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt:1207#AutomaticBackupDialog`). |
| `backupPasswordSource` | `presented-elsewhere` | Same two files: the dialog offers a vault copy or a password, the configuration carries which (`desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt:1209#vaultCopyEnabled`). |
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
