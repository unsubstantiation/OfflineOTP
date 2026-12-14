# Android's secondary pages in the one vault frame

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Every other build swaps pages in place: the desktop draws its settings, backups and hardware pages
inside its single window, and the iPhone composes its pages over the vault. Android starts an activity
per page, so the same page arrives with a window of its own, its own entry in the app switcher, and a
round trip through `startActivityForResult` to report back.

This is the state of that move, what is left, and what a device has to prove. It is written to be
worked after the fact: the two pages that remain are the two whose flows are the most entangled with
the platform, and none of the checks in this repository can open a document picker.

## The seam

`VaultPageHost` (`app/…/Activities/VaultPageHost.kt`) is the whole contract: a page is `isOpen` and it
`close()`s. `MainActivity.openPages()` is the frame's page stack, top-most first — Back closes the top
page before the frame's own behaviour, and destruction closes whatever is still up. A page that joins
the frame implements the interface, is opened by its own host, and is added to that list; nothing else
in `MainActivity` has to learn about it.

The host — not the frame — keeps the page's authority: session generation, pickers, secrets, feedback.
The frame only says where the pixels are.

## Moved (verified by text and by the Kotlin sandbox)

| Page | Host | Why it could move |
| --- | --- | --- |
| About | `AboutPageHost` | its only platform work is reading build metadata, opening links and a tap celebration |
| Hardware / OATH | `HardwarePageHost` | `HardwarePageController` already owned the readers and the confirmations; the host forwards four lifecycle events |
| Settings (overview rows) | n/a — still an activity | see below |
| Backups | n/a — still an activity | see below |

Both moved pages put their view on the activity's `android.R.id.content`, not on `R.id.cardList`:
`publishComposeVault` clears the vault container whenever the session generation or the appearance
changes, which would take an open page down with it. `scripts/tests/test_about_section.py` and
`test_hardware_key_wiring.py` pin that, and `test_page_overlay_hosts.py` pins the stack itself.

## What is left, per page

Both remaining pages are one job each, and neither is a move of pixels: the page body is already the
contract's (`VaultPageBody.SETTINGS_ANDROID`, `VaultPageBody.BACKUPS_ANDROID`), so what a host has to
take over is the state machine behind it.

### Settings

* **Moves:** `SettingsActivity`'s overview page (`settingsOverview`, `publishSettingsOverview`,
  `dispatchSettingsOverviewAction`, `settingsSectionTitle` — now `AndroidSectionTitles`) and the shared
  appearance pages it opens.
* **Stays an activity-owned concern, or must be hosted:** the native preference rows below the shared
  overview (authentication, encryption, panic, screen privacy, storage, backup policy, language,
  theme), the biometric prompt, the Keystore/password encryption flow and `apply*Settings` writes.
  Each is a `Settings` mutation with a confirmation or a system prompt; a host has to wrap them, not
  copy them.
* **Result path that disappears:** `INTENT_MAIN_SETTINGS` + `EXTRA_SETTINGS_ENCRYPTION_CHANGED` +
  `recreateActivity`. When the page lives in the frame, the vault republishes itself where it stands
  and `MainActivity.recreateActivity` becomes a page-level repaint.
* **Session guards to preserve:** `overviewSessionReady()`, `canGoBack`, `overviewPickerPending`,
  `settingsConfirmationPrompt != null` / `biometricPrompt != null` (dispatch refuses while either is
  up), and the `VaultSession.isCurrent` check around every publish.

### Backups

* **Moves:** the whole page — `backupOverview`, `publishBackupOverview`, `pageRow`,
  `dispatchBackupOverviewAction`, the four-section body it draws, the handoff rows it returns.
* **Stays:** the two SAF flows (`showSaveFileSelector`, `chooseRestoreSource`) and the password
  dialogs (`EncryptedExportComposeView`, `EncryptedRestorePasswordComposeView`) — but the *pickers*
  move their request codes to the frame, which is the point: today a picker launched by
  `BackupActivity` returns to `BackupActivity`, which then finishes and reports a pending action to
  `MainActivity`. In the frame, the picker returns to the frame and there is no round trip at all.
* **Result path that disappears:** `EXTRA_BACKUP_PENDING_ACTION`, `EXTRA_BACKUP_PENDING_REPLACE`,
  `EXTRA_BACKUP_PAGE_TOOL`, `launchPendingBackupActionIfReady`, and the `"reload"` extra. The
  page→action handoff added for the shared backups page (`MainActivity.runBackupsPageTool`) becomes a
  direct call.
* **Session guards to preserve:** `pendingPickerRequestCode` (a picker in flight blocks every other
  action), `allowExit` (a running task blocks them), `lockedWhilePicker` (the vault can lock while the
  system picker is up and the page must survive to receive the result), `discardActiveBackupDocument`,
  `clearPendingResumeAction(discardCreatedDocument = …)`, and `BackupScreenOffPolicy` — the activity
  finishes itself on screen-off only when no picker, action or resume is pending, and the frame has
  `shouldDestroyOnScreenOff() = false`, so that policy must move with the page or the two will
  disagree.

## Device checklist

None of this can be signed off in this workspace: no Gradle, no device, no SAF provider. Each line is
a thing to watch on the live owner, in this order.

**Backups page (already shared, still an activity)**

1. Open the page from the tools bar → four sections, fourteen rows, in the desktop's order.
2. Export encrypted backup → picker → password → file written → the vault shows the feedback and the
   page is gone.
3. Restore from an encrypted backup → picker → password → entries appear, one reload only.
4. Each handed-off row (`Export browser passwords`, `Export password archive`, `FairEmail`,
   `Thunderbird`, `LinSCP`, `Import an otpauth:// link`, the timestamp toggle) opens the same dialog
   the tools bar opens, and returning to the vault leaves the vault, not the page, on screen.
5. Lock the vault while the page is open, then reopen the app → the page either refuses every row or
   is gone; no row acts on the new session.
6. Turn the screen off with a picker open → the page comes back and the picker's result is still
   honoured (this is `lockedWhilePicker`; it is the one path that has no test).

**Settings page (not moved yet)**

7. Every overview row opens the surface it named before the move, in the frame, with Back returning to
   the settings page rather than to the vault.
8. Changing the theme from the frame repaints the vault underneath, and the page on top, without an
   activity recreate flash.
9. The biometric and Keystore prompts still come from the activity: a device-credential challenge
   opened from a hosted page must not leave the page half-drawn when it returns.
10. Back from a hosted page with a confirmation dialog open closes the dialog first, the page second,
    the vault third.

## What this document does not claim

That the move is finished. Two of the four pages are on the frame; the other two are described above
with the state machine each one has to take over, and neither can be proven by any check in this
repository. The page stack, the two moved pages and the guards around them are real; the rest is a
plan with a checklist, not a feature.

## What the settings window is made of, measured (2026-11-20)

"So what a host has to take over is the state machine behind it" is true but not executable. The
numbers below were measured on the file that has to move so the next session starts from the inventory
rather than from another reading of it. `SettingsActivity` is 1,924 lines; `BackupActivity` is 932.

| Concern in `SettingsActivity` | Size | What a host must supply |
| --- | --- | --- |
| Shared-dialog flows (`show*`, `prompt*`, `confirm*`) | 29 methods | the confirmation or prompt, wrapped not copied: the session guards, `canGoBack` and the "one prompt at a time" rule (`settingsConfirmationPrompt`, `biometricPrompt`) stay with the page |
| Document pickers (`launchSettingsDocumentPicker`, `requestBackupAccess`, `startActivityForResult`) | 8 call sites | request codes move to the frame; the page keeps the pending flag (`overviewPickerPending`) |
| Encryption change (`ChangeEncryptionTask`, `tryEncryptionChangeWithAuth`, `startEncryptionChangeTask`, `onSuccessfulEncryptionChange`, `onTaskResult`, `generateNewEncryptionKey`) | 14 references | the task and its callback stay in the activity, because they outlive a page |
| Preferences transfer (`PreferencesExport`, `confirmPreferencesExport`, `requestPreferencesImport`, `previewPreferencesImport`) | 41 references | the same handoff the backups page already uses: pick in the frame, publish in the page |
| Preference listener (`onSharedPreferenceChanged` → theme, language, screen policy, special features) | 1 override, ~45 lines | the vault underneath now repaints itself; nothing for the page to take over |

Nothing above can be checked by this repository: a document picker, a device-credential challenge and
a theme recreate are device behaviour. The plan stays what it says it is — a checklist — until a
device walks it.
