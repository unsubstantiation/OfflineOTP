# Layout and UI consistency audit — 2026-11-20

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Read at `29343ac` (merge of PR #204) on branch `arena/04671a6d-offlineotp`; F1's deletions landed
on that branch afterwards. This page records
where the three builds still render *different* layout and UI for the same feature, and what it
costs to converge each one on the shared Compose surface. It is an inventory plus an ordered plan,
not a status report; see [shared-ui-migration-status.md](shared-ui-migration-status.md) for what
already moved.

Method: source inspection only (`app/src/main`, `ui/src/androidMain`, `ui/src/jvmHostMain`,
`desktop-compose/src/main`, `ui-foundation/src/commonMain`, `ui-foundation/src/iosMain`,
`ios/App/Sources`, `ui-contract`). "Hidden at runtime" claims come from visibility calls in code,
not from screenshots or a device run. No Gradle/Xcode build was available, so host wiring is
verified textually, and the Kotlin sandbox (`scripts/kotlin-sandbox/run.sh`) is the only compiler
check.

## 1. What renders what

| Surface | Android | Desktop | iOS | Body actually shared? |
| --- | --- | --- | --- | --- |
| Unlocked vault | `VaultComposeView` (`ui/src/androidMain/.../vault/VaultComposeView.kt`, 520) mounted into `R.id.cardList` of `activity_main.xml`, inside a native shell that is hidden at runtime (see F1) | `VaultContent` (`ComposeMain.kt`) → `VaultScreen.kt` (`ui/src/jvmHostMain`, 122) | `PortableVaultScreen` (`ui-foundation/src/commonMain`, 266) via `PortableVaultViewController` (1205) | Yes in parts: both pages compose the same `SharedVault*` components (`SharedVaultComponents.kt`, 608). Two hand-written page compositions (F8). |
| Add / edit entry | `VaultComposeView.showEntryEditor` | `ManualEntryDialog.kt` adapter | `SharedManualEntryDialog` | Yes — one form (`SharedManualEntryDialog`), Android reaches it through the vault host. |
| Settings | `SettingsActivity` mounting `VaultPageComposeView` as its whole content — no layout, no app bar | `VaultSecondaryScreen` → `VaultSecondaryPage.SETTINGS` | `SharedVaultToolsScreen` in the iOS composition, page and Back included (F27) | **Yes** — one page composable, one Android adapter, one iOS composition (F27). |
| Backups / import-export | `BackupActivity` mounting `VaultPageComposeView` as its whole content | `VaultSecondaryScreen` → `VaultSecondaryPage.BACKUPS` | `SharedVaultToolsScreen`, the same page | **Yes** — the same view and the same composable as settings (F27). |
| Unlock | `AuthenticateActivity` (436) inflating `content_authenticate.xml` (79) for the native field it moves into the shared screen's slot | `DesktopUnlockContent` → `SharedUnlockScreen` (164) | `SharedUnlockScreen` | **No** (F4). |
| About | `AboutActivity` → `AboutScreenComposeView` → `SharedAboutScreen` (shared frame + `AboutContent`) | `AboutDialog` | `AboutDialog` (two call sites) | Frame differs (F5). |
| Hardware keys | `HardwareKeyActivity` (536) / `HardwareUnlockActivity`, dialogs from `ComposeDialogViews.kt` (1969) | `HardwareEnrollmentDialog`, `HardwareUnlockDialog`, `HardwareCopyDialog` | `HardwareTransportDialog` | Partly (F9). |

## 2. Findings

### F1 — The Android main screen is a native shell that is hidden and still driven

`MainActivity` (3525 lines) keeps the whole pre-Compose screen in `activity_main.xml` (125 lines)
and hides it at startup:

```
// app/.../Activities/MainActivity.kt:722-731
// These views are retained only as compatibility engines; shared Compose owns the screen.
speedDial?.close()
setSpeedDialAccessibility(false)
findViewById<DrawerLayout>(R.id.drawer_layout)?.setDrawerLockMode(LOCK_MODE_LOCKED_CLOSED)
findViewById<View>(R.id.main_app_bar)?.visibility = View.GONE      // toolbar + progress + TabLayout
findViewById<View>(R.id.speedDialScroll)?.visibility = View.GONE
findViewById<View>(R.id.speedDialOverlay)?.visibility = View.GONE
findViewById<View>(R.id.speedDial)?.visibility = View.GONE
findViewById<View>(R.id.fab_main_layout)?.visibility = View.GONE
```

The activity still reads and writes them: `entry_categories` 8 references (including
`getTabAt(category.ordinal)?.select()` at 2012, 2074, 2216, 2378, 2456, 2640), `speedDial` 15,
`drawer_layout` 2, `emptyListView` 3 (forced `GONE` at 3501), `progressBar` 4, `cardList` 6,
`setFilterString` 8. Supporting XML that exists only for these views:

| File | Lines | Status |
| --- | --- | --- |
| `app/src/main/res/layout/activity_main.xml` | 125 | inflated, contents hidden |
| `app/src/main/res/layout/component_tags.xml` | 52 | `<include>`d at `activity_main.xml:85`, hidden with the app bar |
| `app/src/main/res/menu/menu_main.xml` | 93 | menu of the hidden toolbar |
| `app/src/main/res/menu/menu_fab.xml` | 58 | hidden speed dial |
| `app/src/main/res/menu/menu_popup.xml` | 47 | controller popup path |

Two device tests and their sandbox mirrors assert on those invisible views:
`MainActivityAccessibilityDeviceTest` (app bar / speed dial / overlay) and
`AddEntryMenuDeviceTest` (`R.id.speedDial`, `R.id.speedDialOverlay`), mirrored in
`scripts/kotlin-sandbox/Checks.kt`. So the repository currently pins the visibility of UI the user
never sees, and a future flip of one of those `GONE` lines would put two toolbars on screen.

Impact: ~200 lines of dead layout/menu XML plus a few hundred lines of code and test that exist to
keep it breathing; the single largest consistency liability on Android.

**Landed on this branch.** `activity_main.xml` is now one `FrameLayout` (`@+id/cardList`) holding
the Compose host; `component_tags.xml`, `menu_main.xml` and `menu_fab.xml` are deleted; the toolbar,
tab strip, drawer, speed dial, progress bar and empty-list views and the code that drove them are
gone from `MainActivity` (3525 → 2947 lines), with category selection, search and tag filtering
driven by the model instead. `MainActivityAccessibilityDeviceTest` now asserts the frame holds one
accessible Compose host and nothing else, and `AddEntryMenuDeviceTest` — which drove the hidden
speed dial into the retired native editor — is deleted; the size and validation limits it covered
are pinned by `PortableInputBounds` and its tests. `VaultToolsComposeView` went with the menu that
opened it. Newly dormant names are classified in `scripts/tests/test_unreferenced_strings.py`.

### F2 — Secondary screens use three different frames

* Android: full-screen **page** — a stub layout (`content_settings.xml`, `content_backup.xml`,
  `content_authenticate.xml`) inside `activity_container.xml`, with `SharedPageNavigation` +
  `SharedFeedbackPage` chrome added inside `ComposeDialogViews.kt`.
* iOS: **sheet-style dialog** — every secondary surface is emitted from
  `PortableVaultViewController`'s `PortableSurfaceDialog` routing (`"about"`, tool keys, payload
  import).
* Desktop: **no page at all** — `VaultToolsBar` opens a stack of independent dialogs from
  `ComposeMain.kt`; there is no settings or backups screen to navigate back from.

Same feature, three different navigation models, three different back/dismiss conventions.

*Partly landed.* The Android frame is gone: `SettingsActivity` and `BackupActivity` no longer inflate
`activity_container.xml` (a `CoordinatorLayout` holding an `AppBarLayout`, a toolbar the activity then
set to `GONE`, and a `ViewStub`) over an empty stub layout. Each builds its shared page first and
calls `setContentView(page)`, so the activity's content *is* the page the other builds draw, and the
unlock activity inflates `content_authenticate.xml` directly as its root. Deleted with it:
`activity_container.xml`, `content_settings.xml`, `content_backup.xml` and `component_frame.xml`, the
last layout in the app with a native app bar. Insets do not move: `ThemedActivity` already owns them
through `ActivityContentInsets`, which the old `fitsSystemWindows` root was fighting.

What that leaves in F2 is the *container*, not the frame: Android still starts a second activity for
each page. Folding the two activities into `MainActivity`'s frame is step 4's remainder; the hardware
page (F22) and About (F23) are the precedents.

The *frame* half of F2 is closed by F27: the iPhone no longer presents these rows as a sheet — it draws
`SharedVaultToolsScreen`, the composable Android and the desktop draw, with the same Back row — and the
two Android views are one `VaultPageComposeView`. What is left is Android's second activity, which is a
container decision, not a difference in what a page looks like.

### F3 — Four settings/backup catalogues, three vocabularies

| Host | Catalogue source | Item keys |
| --- | --- | --- |
| Android + desktop (tool bar / tools dialog) | `VaultTool` enum, `ui-model/src/jvmHostMain/.../vault/VaultTools.kt` (27 tools, three groups), rendered by `VaultToolsBar` (`ui/src/jvmHostMain`) on desktop and `SharedVaultToolsDialog` on Android | enum names: `EXPORT_ENCRYPTED`, `RESTORE_ENCRYPTED`, `HARDWARE_COPY`, `SEARCH_FIELDS`, `CARD_LAYOUT`, `EXPORT_PREFERENCES`, … |
| iOS | `ui-contract` `VaultSettingsCatalog` (`VaultSettingsSurfaces.kt`) — `settings()` 16 rows, `backups()` 16 rows, plus `toolGroups()` | `biometric`, `autoLock`, `cardLayout`, `searchIncludes`, `hideIssuer`, `hardwareSeedCopy`, `qrCamera`, `csvExport`, `fairEmailExport`, … |
| Android settings page | `SettingsActivity.publishSettingsOverview` builds four `PortableToolGroup`s inline (30 `PortableToolItem(` sites) | `authentication`, `encryption`, `biometricUnlock`, `panicActions`, `screenPrivacy`, `inputProtection`, `revealTimeout`, `language`, `themeMode`, `blackAuto`, … |
| Android backups page | `BackupActivity` builds three items inline | `backup`, `format:ENCRYPTED`, `format:PLAIN`, `restore` |

`PortableSurfaceCatalog` / `PortableSurfaceState` are referenced only from `ui-contract`, the iOS
host and `ui-model` tests; `VaultTool` is referenced only from `ui-model`, `VaultToolsBar` and the
Android tools dialog. The Android *pages* read neither. Consequences:

* a tool exists on one build only if each list remembers to carry it. Against `VaultTool`, iOS has
  no row for `hardwareCopy`, `exportEncrypted` or `restoreEncrypted`; against the iOS catalogue,
  the A/D `VaultTool` has no `info` (entry count), `info2` (folder path), `hideIssuer`,
  `hardwareSeedCopy`, `qrCamera` or `qrImageFromTools` row;
* the Android settings page is an **app-preferences page** (security of the app, appearance,
  backup policy, special features) while the iOS `settings()` page is a **vault-operations page**
  (auto-lock, card layout, search fields, hardware enrollment, storage location, about). Overlap
  happens under different keys — Android's `display` is iOS's `cardLayout`, `search` is
  `searchIncludes`, `storage` is `storageLocation`, `exportPreferences` is `prefsExport` — and each
  page carries a dozen rows the other has never had: Android-only `language`, `themeMode`,
  `blackAuto`, `theme`, `vaultBehavior`, `tagBehavior`, `singleTap`, `doubleTap`, `panicActions`,
  `screenPrivacy`, `inputProtection`, `revealTimeout`, `backupBroadcasts`,
  `separateBackupPassword`, `backupPasswordSource`, `autoBackupMode`, `backupFiles`,
  `backupRetention`, `backupFolder`, `specialFeatures`, `resetKeyStore`; iOS-only `biometric`,
  `hardwareSeedCopy`, `info`/`info2`, `hideIssuer`. On iOS the vault operations sit in the same
  page; on Android they sit in the tools dialog and the backups page; on desktop they sit in the
  tools bar;
* ordering, grouping and section titles drift independently: four sections on iOS, four groups on
  the Android page with different names and members, three groups for `VaultTool`;
* a string-presence census of the 31 catalog keys inside each host tree is **not** evidence of a
  missing feature — Android dispatches many of the same operations through `VaultActions` lambdas
  (`onExportEncrypted`, `onExportPreferences`, `onExportArchives`, `onExportPasswords`,
  `onExportEmail`) under different names. The divergence is real in the *catalogue*, not proven in
  the *behaviour*.

Convergence: define two shared pages in `ui-contract` — Settings (preferences, with per-platform
availability predicates for Android-only rows) and Backups (vault operations) — render both through
one page body on all three hosts, and keep `VaultTool` only as the A/D `VaultActions` dispatch
table whose keys match the catalogue keys so there is one vocabulary from model to UI.

### F4 — Unlock is two different screens

`SharedAuthenticationScreen` (34 lines) is a plain scrolling column — title, message, the host's
credential input, status line, action buttons — used only by Android in `content_authenticate.xml`.
Desktop and iOS render `SharedUnlockScreen` (164 lines): card, product mark, error banner,
create-vault and restore links, hardware/biometric actions. The Android unlock therefore has
different hierarchy and no create-vault/restore affordances in the shared layout (they live in the
native activity/host).

### F5 — About is a page on Android and a tabbed dialog elsewhere

`AboutActivity` mounts `AboutScreenComposeView`, which adds its own back row around the shared
`AboutContent`; desktop (`ComposeMain.kt:226`) and iOS (`AboutViewController.kt:24`,
`PortableVaultViewController.kt:179`) call `AboutDialog`. Same content, different container and
different dismissal gesture.

### F6 — Native dialogs and layouts with no production caller

| File | Lines | Only remaining references |
| --- | --- | --- |
| `app/.../Dialogs/ManualEntryDialog.kt` | 656 | static `ManualEntryDialog.dismissActive()` at `AndroidVaultController.kt:1188`; `AddEntryMenuDeviceTest`; `scripts/kotlin-sandbox/Checks.kt` |
| `app/src/main/res/layout/dialog_manual_entry.xml` | 420 | that dialog |
| `app/.../Dialogs/PasswordEntryDialog.kt` | 177 | `AndroidThemeDeviceTest`; `Checks.kt` (4 test blocks) |
| `app/src/main/res/layout/dialog_password_entry.xml` | 71 | that dialog |
| `app/.../Dialogs/HideableDialog.kt` | 50 | `Checks.kt` import only |
| `app/src/main/res/layout/dialog_dont_show_again.xml` | 39 | that dialog |
| `app/.../Dialogs/TagsDialog.kt` | 125 | `Checks.kt` (5 call sites); production uses the shared `ui.vault.TagsDialog` through `activeTagsDialog: ComposeDialogHost` |

The add/edit entry form in production is the shared one (`VaultComposeView.showEntryEditor` —
"Uses the same form and draft validation as desktop"), so these files are pure legacy. Note that
`scripts/kotlin-sandbox/Checks.kt` (9745 lines) mirrors the device suite and still contains ~47
references to them; those blocks must be rewritten against the shared surface, not deleted, if
they cover security behaviour (credential clearing, concealment).

### F7 — A dead shared screen

`ui-foundation/src/commonMain/.../ui/intro/SharedIntroScreen.kt` (301 lines) has **zero**
references in Kotlin or Swift; the shared Compose setup wizard replaced it. Dead shared code is worse
than dead host code because it looks canonical.

### F8 — Two vault-page compositions over one component set

`VaultScreen.kt` (Android + desktop, `jvmHostMain`, 122) and `PortableVaultScreen.kt` (iOS,
`commonMain`, 266) both build the page from `SharedVaultScaffold`, `SharedVaultTopBar`,
`SharedVaultGlobalProgressBar`, `SharedVaultToolsBar`, `SharedVaultFilterHeader`,
`SharedVaultCategoryBar`, `SharedVaultTagBar`, `SharedVaultSearchField`, `SharedVaultSortBar`,
`SharedVaultList`, `SharedVaultEmptyState`, `SharedVaultRenderedCard`. Their deltas, all
observable:

| Aspect | `VaultScreen` (A+D) | `PortableVaultScreen` (iOS) |
| --- | --- | --- |
| Scaffold background | `ForestPalette.backgroundDeep` | `ForestPalette.background` |
| Empty-state centering | centered | `centerEmpty = false` |
| Top bar padding | 16 / 10 dp | 12 / 8 dp |
| Filter header padding | 16 dp | 12 dp |
| Top-bar actions | lock only (plus tools bar) | lock, plus add/sort/backups/settings fallbacks when `toolGroups` is empty |
| Count label | host `countLabel` string | `${label} (${count})` built in the page |
| Card content | `vaultCardContent(...)` adapter in `VaultComponents.kt` | inline `SharedVaultRenderedCard` call |

Because the two pages are maintained separately, any change to the shared list/filter behaviour has
to be made twice. Convergence: one composition in `commonMain` taking a state + strings + actions
(structurally `PortableVaultScreen`'s shape), with `VaultScreen` becoming a thin adapter that maps
`VaultUiState`/`VaultActions` onto it.

*Landed.* The one composition is `SharedVaultPage.kt` (`commonMain`, 93): it owns the background
(`backgroundDeep`), the centring, the order of the header regions, the filter band's metrics
(16/10/10, exported as `VAULT_PAGE_FILTER_*_DP`) and the list, which keeps `SharedVaultList`'s own
default insets. Both pages now only fill slots — `topBar`, `progress`, `tools`, `search`,
`categories`, `tags`, `sort`, plus the `empty`/`list` content — so every remaining difference is
content a host supplies (the iOS fallback top-bar actions, the tag-rule action, the sort strip, the
card renderer) rather than a layout decision. `vaultPageSlot(show) { … }` exists because a slot that
is present-but-empty still reserves its space in the header, which is how two pages that both "drew
no tags" ended up different heights.

Converging the numbers exposed one bug the table could not show: `VaultScreen` passed
`horizontalPaddingDp = 8` to `VaultCategoryTabs` and `16` to `VaultTagChips` *inside* a filter header
that already insets 16, so its chips sat at 24 and 32 dp while the iOS page's sat flush at 12. Both
now pass `0` and let the band inset them once. The rest converged on the Android numbers: top bar
16/12, filter band 16/10/10, list insets 16/16/4/24, row spacing 8, card shadow 8.

What is *not* converged: the count label (a host string on Android, built in the page on iOS) and
the card content (an adapter on Android, an inline `SharedVaultRenderedCard` call on iOS). Both move
with the state shape, not with the frame, and the F1 work that gives both hosts one `VaultUiState`
covers them.

*The roots converged too.* `SharedVaultPage` owned the frame but not the question *which header
regions exist*, so each screen answered that in its own file — and the answers disagreed in ways the
frame could not express: the desktop's "show controls" off hid its app bar, countdown, tools, search,
tabs, tags and sort strip; the iPhone's controls-hidden state kept the app bar and countdown and hid
only the bands. Neither was wrong, but every future state flag would have had to be threaded through
two files. `SharedVaultScreenRoot.kt` (`commonMain`) is now the only composition: it takes every slot
and a `SharedVaultHeaderPolicy(showTopBar, showProgress, showTools, showSearch, showCategories,
showTags, showSort)`, whose `of(showControls, hasTools, hasTags, hasSort, hideGlobalTimeout,
hasEntries, globalProgress, progressFollowsControls, topBarFollowsControls)` states both the data
rules (a band with nothing in it is not drawn; progress needs entries, no hidden timeout and a
running total) and, as two explicit flags, the two host deltas — `progressFollowsControls` and
`topBarFollowsControls`, both `false` on the iPhone because its countdown and app bar are not part of
"controls". `VaultScreen` and `PortableVaultScreen` now only hand their state to `of(…)` and fill
slots; neither file contains a `vaultPageSlot` call any more, so no host can gate a region behind its
own condition. Pinned by `scripts/tests/test_vault_screen_root.py` (both hosts call the one root,
neither gates a slot, the progress rule is written once, each host states only its inputs) and by the
sandbox check "one header policy answers for every host's vault screen", which walks the truth table
including both closed-controls states.

### F9 — Shared dialogs adopted by only one side of the split

* `ConfirmedSecretPreferenceDialog` (shared, `credentialInput` slot) is used only by Android,
  which passes a **native** `component_password.xml` field into the slot; desktop has its own
  enrollment/change-password dialogs.
* `HardwareEnrollmentDialog`/`HardwareUnlockDialog`/`HardwareCopyDialog` are Android+desktop only;
  iOS routes hardware through `HardwareTransportDialog`. `HardwareOath{Delete,Rename}Dialog` and
  the OATH dialogs are Android-only.
* `SharedVaultToolsScreen` (page of groups) vs `SharedVaultToolsDialog` (Android dialog) vs
  `SharedVaultToolsBar` (desktop dropdown) are three presentations of one catalogue.

None of these is a bug on its own; together they are why "the same feature" looks different per
build. The target state is one row model (F3) with one page presentation, and host-specific only
where the platform forces it (native credential entry, native file pickers).

## 3. Ordered convergence plan

Each slice is independently shippable and verifiable with the sandbox (`scripts/kotlin-sandbox/run.sh`)
plus `PYTHONPATH=/tmp/deps python3 -m pytest scripts/tests -q`.

1. ~~**Delete the hidden Android shell (F1).**~~ Done on this branch; see the note under F1. The
   acceptance it was written against holds: no `R.id.speedDial*`, `main_app_bar`, `drawer_layout`,
   `entry_categories` or `menu_*` references remain, the device test describes the shared frame,
   and `scripts/tests` is green.

   Two gaps this slice exposed, both pre-existing and pinned by guards rather than hidden:
   Android has no hardware-unlock enrollment/removal/copy path at all (so the shared tools bar
   cannot offer those rows there), and the Android frame no longer carries the
   "timestamp backup filenames: on/off" label that the deleted tools dialog formatted, because the
   shared bar shows `compose_backup_timestamp`. Both belong to the catalogue work in step 3.
2. **Retire the dead legacy dialogs and layouts (F6, F7).** *Landed, with one correction:* two of
   the three dialog classes were dead, not all three — `Dialogs/TagsDialog.kt` is still called by
   `Dialogs/ManualEntryDialog.kt` on Android and stays. Deleted: `Dialogs/PasswordEntryDialog.kt`,
   `Dialogs/HideableDialog.kt`, their `dialog_password_entry.xml` and `dialog_dont_show_again.xml`
   layouts, `component_frame.xml`, `SharedIntroScreen.kt`, the sandbox checks and run.sh entries
   that existed only for them, and three string names that lost their last reader. The
   credential-clearing assertion moved to the shared export dialog, and the insets/IME contracts
   moved to the Compose prompts (see the migration log).
3. **One settings/backup row model (F3).** *Landed: the inventory and the hosts' agreement with
   it.* `VaultSurfaceCatalogue` (`ui-contract`) lists every settings, backups and tools row once, in
   display order, as `VaultSurfaceRow(key, page, section, hosts)`; the key is the identifier each
   host's dispatch already answers, so no translation table sits between the inventory and a
   handler, and the two vocabularies (Android's `backup`, the JVM's `EXPORT_ENCRYPTED`, …) are
   recorded side by side instead of being renamed into one. The Android settings page and backups
   page now take their section order and row order *from* the inventory (they supply words, values,
   enabled state and dispatch), and `scripts/tests/test_vault_surface_catalogue.py` asserts that the
   iOS pages, the Android pages, the Android dispatch handlers and the `VaultTool` enum each match
   the inventory exactly — a row added to one build and forgotten on another, an invented key, or a
   row with no handler fails there. *Still open:* the desktop tool list is only compared, not built,
   from the inventory; rows are still constructed per host (`items["key"] = PortableToolItem(…)`),
   which is what the shared page body in step 4 removes.
4. **One secondary-surface frame (F2, F5).** Desktop and Android render the shared page body
   (`SharedVaultToolsScreen` + `SharedPageNavigation`); iOS keeps its sheet but uses the same body
   composable. About becomes `AboutContent` inside that frame everywhere. *Partly landed:* the body
   accepts an optional `onBack` and draws the shared navigation, and desktop now opens a real
   settings page over the vault through it (`VaultSecondaryPage.SETTINGS`, rows and order from the
   inventory), and desktop opens the same body for the backups sections while Android answers the
   one `VaultTool.BACKUPS` row with its existing `BackupActivity`; the inventory also records which
   rows navigate (`VaultSurfaceCatalogue.NAVIGATION`) so no page draws its own way in. *Also landed:*
   the body now owns the frame on every host — Android's two page hosts hand their `onBack` and
   navigation words to `SharedVaultToolsScreen`/`SharedBackupScreen` instead of drawing
   `SharedPageNavigation` themselves. Remaining: Android still *hosts* each page in its own activity
   (Settings, Backups, hardware keys); folding those into `MainActivity`'s one frame means moving
   thirty settings handlers and the backup flows, and is deliberately left open. The hardware page
   is the first of the four to move, and F22 records what that costs: three commits, the sandbox
   fixture rewritten rather than dropped, and nine guards repointed with the code. About followed
   as the second and is done — see F23 — because it is 172 lines and the page body was already the
   contract's.
5. **One vault page composition (F8).** ~~*Already true:* Android's `VaultComposeView` renders the
   same `VaultScreen` desktop calls, through `VaultScreenHost`, with the one `VaultAppearance`; there
   is no second composition left.~~ Done: the frame is one `SharedVaultPage` in `commonMain` and
   both hosts fill its slots. About (F5) is likewise one `AboutContent` on all three builds.
6. ~~**Unlock (F4).** Replace `SharedAuthenticationScreen` with `SharedUnlockScreen` plus a host
   `credentialInput` slot, so Android's native field is the only host-specific part.~~ Done; see F18.
   One follow-on: `AuthenticateActivity` still inflates `content_authenticate.xml` for the widgets it
   moves into the slot.

Steps 1–2 are pure deletion and can land without design decisions. Steps 3–6 change what the user
sees and should land one at a time with a screenshot check per platform.

## 4. Not verified

* No device or desktop run: all "hidden", "identical" and "divergent" claims come from reading the
  visibility calls and composable arguments. `activity_main.xml` being fully covered by the Compose
  view at every window size was inferred from the `GONE` calls, not observed.
* The settings-key census in F3 measures literal key strings; host-specific routing by lambda means
  a key absent from a host tree may still be reachable there. Only the catalogue lists are compared.
* iOS frames (`SharedUnlockScreen`, `PortableSurfaceDialog`) were read from Kotlin; the Swift
  wrapper's presentation style (sheet vs full screen) was not confirmed.

## 5. Second pass — iOS wording, the Android compile error, and the harness (2026-12-06)

Read at `b931dcb` (merge of PR #206). This pass looked for the *inconsistencies that survive a
textual reading*: the ones the earlier sections' call-site counting cannot see because both hosts
call the same composable but hand it different things. Six findings, all fixed here; three remain
open and are recorded as such.

### F10 — iOS decided the editor mode from a display string

`PortableVaultViewController` read `dialog.title == "Edit entry"` at seven sites to decide
whether the form is the edit form, and so whether QR, tags, details and delete are offered and
whether the create-mode switches are hidden. The title is built by the Swift host
(`ComposeVaultHost.swift:1261`), so the comparison silently turns every edit-only action off the
moment the surface title is translated — the same locale-fragile shape the audit called out for
Android's About page.

Landed, then closed properly (F10b): the surface moved into the contract
(`VaultOperationSurfaces.manualEntry`), so the host no longer *names* the form at all. The mode is a
row — `VaultOperationSurfaces.editingKey` — and both hosts read that instead of a title, so a
translated "Edit entry" cannot turn the edit form into a create form. `ComposeVaultHost.swift` lost
its whole row-building body for the editor (about fifty lines of titles and conditions) and now
calls `controller.manualEntrySurface(editing:catalog:canShowQr:qrSize:qrBits:)`.

The email account form had the same shape and got the same fix in passing: its edit flag was
`dialog.title == "Edit email account"`, compared against a word that is a *translatable* catalogue
member (`VaultOperationStrings.editEmailAccount`). It reads the mode row now too.

### F11 — iOS rendered a Tags row no host emits

The email-details branch read `rowValue("info:Tags")` and added a `Tags` detail row. Grepping
`"info:` across the tree returns only that read: no Android, desktop or Swift surface emits the
row, so on iOS it was dead code and on the other two builds it was absent. Removed. If tags belong
in the email details, the Swift surface has to emit a row and all three builds will show it; that
is a feature, not a layout fix.

### F12 — Android's About page drew its own Back row, in English

`AboutScreenComposeView` wrapped `AboutContent` in a hand-written `ForestTextAction(text = "Back")`.
Settings and Backups had already moved their navigation into the shared body, which is why the
earlier pass's guard could assert no Android host calls `SharedPageNavigation`. The page frame now
lives in `ui-foundation` as `SharedAboutScreen` (frame + `AboutContent`), the host passes
`AndroidSharedNavigationStrings`, and the guard follows: no `text = "Back"` outside a `*Strings`
value, and the page composable is the whole entry point.

*Still open (F12b):* About is a full page on Android and an `AboutDialog` (plus `AboutNavigation`)
on desktop and iOS. The content is shared, the shell is not; making Android's a dialog is a
one-line change but loses the About-as-a-page affordance the activity exists for, so it is a
product decision.

### F13 — The Android vault controller contradicted its own contract, and master does not compile

`AndroidVaultController.currentCategory()` declared `EntryListPresentation.Category` while
`EntryListPresentation.Selection.category` is `Category?` — a hard Kotlin type error in the app
module, not something a stub could explain, because both sides are repository sources.

Evidence that this is not hypothetical: `969d37c8` ("Delete the hidden Android main shell")
introduced the accessor; the last green `Android build` run (`47540835906`, `506b1db3`, PR #203)
predates that commit, and every run since — including the merge of #206 and the pre-#206 master run
`47603777192` at `c71a107d` — fails in the `sign-release` job's "Build signed release APKs" step,
which is where `:app` is compiled. The attribution was corroboration rather than proof until the
log of `47666489581` (Android build #292, `workflow_dispatch` on `b931dcb`) arrived, and that log
confirms the line exactly: `:app:compilePlayDebugKotlin` fails with
`Return type mismatch: expected 'EntryListPresentation.Category', actual 'EntryListPresentation.Category?'`
at `View/AndroidVaultController.kt:1250`, and nothing else in `:app` was reached.

Landed in two steps. The accessor returns `Category?`, and (F13b) the frame stops inventing a
selection: `setCategory` takes a nullable category, `onSaveInstanceState` writes `-1` for "no chip
selected", and a restored session reads that back as null instead of the OTP ordinal. A fresh start
is null too, which is the state desktop and iOS already open in — the whole vault on screen with no
chip selected — so rotating the phone no longer narrows the list to OTP.

The same log carried a second, independent failure that this section had not seen:
`:app:processPlayDebugResources` stops at
`ERROR: AAPT: error: resource style/Theme.Intro (aka com.fairuniversal.offlineotp.dev:style/Theme.Intro)
not found` — `Theme.Intro.Solid` (the first-run wizard's window, named by the manifest) inherited
from a `Theme.Intro` base that no longer existed. A resource failure runs before Kotlin, so the two
errors were always reported together and neither could be attributed from the step name alone.

Both are fixed on this branch. The Kotlin one by the accessor change above; the resource one by
declaring the missing base (`Theme.Intro` inherits the unified `Theme.OfflineOTP.DarkForest`, which
is what every other window now uses). The gap that let it through is closed too:
`test_resource_references.py` checked `R.*` references from Kotlin and `@style/` references from
XML, but a style's `parent` is a bare name, not a reference — `test_style_parents_resolve` now walks
every declared style's parent and fails on one that neither this project nor a recorded library
namespace declares.

### F14 — The Kotlin sandbox had stopped compiling the contract

`scripts/kotlin-sandbox/run.sh` lists `:ui-contract` sources one by one; the list had 17 of the
module's 40 files, and after #206 it failed on `unresolved reference 'VaultSettingsStrings'` before
reaching a single app source. So the harness the audit names as "the only compiler check" was
checking nothing — and nobody could tell from the suite, because no test ran it.

Landed: the list is one directory pattern, the two parsers that read `run.sh`
(`generate-r-stub.py`, `test_kotlin_sandbox_harness.py`) expand patterns, and a guard asserts the
pattern still covers exactly the contract's files. `run.sh` compiles the whole contract and every
app source again, and passes.

### F15 — The manual device suite no longer compiled

`ComposeVaultDeviceTest` constructed `AboutScreenComposeView` with seven arguments; `AboutStrings`
became its eighth on 2026-12-04 and the device test was not updated. The instrumentation jobs are
skipped on normal pushes (`compose-validation`, `backup-validation`), so nothing failed until
someone ran the gate by hand. Fixed, with the host's own wording values.

### F16 — iOS spelled the QR overlay's two words

`QrCodeDialog(title = "QR code", …, confirmLabel = "Close")` in the edit flow. Both are now fields
on `SharedManualEntryStrings` (`qrTitle`, `close`), read where the overlay is opened, with a guard
that keeps host-facing fields out of the form body's field census.

### Not verified in this pass

* No Gradle, no Xcode, no device: the compile-error claim is from the sandbox, which compiles both
  sides of the mismatch, and the CI attribution is from failing-step names, not logs (unreachable).
* `run.sh` passing means the app sources compile against hand-written Android stubs, not against the
  platform; it cannot see resources, the manifest or lint.
* F10b, F12b and F13b are decisions, not defects, and each needs the platform build named above.

### F17 — The per-entry surfaces are the contract's now; the hardware ones are not

Six surfaces that were built in `ComposeVaultHost.swift`, titles and conditions included, are in
`VaultOperationSurfaces` now and the host hands over a `PortableEntrySummary` — values, flags and
indexes, never a label or an order:

| Surface | Was | Now |
| --- | --- | --- |
| `actionSurface` (~70 lines) | every action label English, in Swift | `entryActions(summary)` |
| `detailsSurface` (~115 lines) | field list, reveal gating, per-kind formatting | `entryDetails(summary, secretsVisible)` |
| `passwordEditSurface` (~45 lines) | column tagging, secret masking, common-field skip | `passwordEdit(draft, summary, catalog)` |
| `qrSurface` (~35 lines) | payload, size and bits rows | `qr(payload, matrixSize, matrixBits, key)` |
| `copySelectSurface` / `copyPasswordSelectSurface` (~60 lines) | field pickers, identity numbering | `copySelect(summary)` / `copyPasswordSelect(summary)` |

`ComposeVaultHost.swift` went from 3084 to 2922 lines, and the five builders are five calls plus the
one method that fills the summary. The rows, their order, the reveal conditions and the words are
covered by five sandbox checks (`Checks.kt`) that run on every `run.sh`, because they are behaviour
and not text: the sheet's row keys in order, the concealed-versus-revealed details page, the
`pwCol:` secret tagging, the email identity numbering and the QR fallback when the host could not
draw a matrix.

What is left in Swift, by row-building site: `hardwareOath` (19) and `hardwareSeedCopy` (10) — the
YubiKey OATH read and copy flows, which need the account half of `PortableHardwareSummary` the way
the entry surfaces needed `PortableEntrySummary` — plus `prefsConfirm` (4), `passwordExport` (4),
`archiveExport` (2), `prefsExportConfirm` (1) and `storageLocation` (1). See F20 for the two that
have moved since.

Why this mattered enough to write down: `ios.yml` is `workflow_dispatch` only. No pull request
compiles the Swift, so a host-side surface change is unverified until someone dispatches that job,
while the Kotlin side of the same seam is compiled by the sandbox and by `kotlin-native`. Moving
surface construction into the contract is therefore also the only way the layout work gets checked
before merge.

### F18 — Unlock was two screens: a bare column on Android, a centred card elsewhere

`SharedUnlockScreen` (iOS, desktop) draws the vault title, the message line, the field, the status
line and a stack of full-width actions inside a 380 dp centred column on the deep background.
Android drew `SharedAuthenticationScreen`: the same five things in a bare `Column` with 24 dp padding
and text actions, no title card, no centring, no shared action styling. Same feature, two layouts,
two action orders, two vocabularies — and the Android one was invisible to the layout guards, which
is why it survived the earlier passes.

The column is deleted. `SharedUnlockScreen` now accepts what a host genuinely knows and cannot
compose:

| Seam | Why it is there |
| --- | --- |
| `credentialInput: (@Composable () -> Unit)?` | Android's field carries autofill hints, the accessibility flags and the platform password transformation. The slot keeps the widget and its value on the host: this screen never reads it and the unlock action calls `onSubmit("")`. |
| `title`, `message` | The one line of context a host decides ("Authenticate to generate your encryption key"). |
| `hostCanSubmit` | With a host field there is no shared state to derive enablement from. |
| `onBiometric`, `biometricLabel` | Android offers fingerprint/face where iOS and the desktop offer a security key; the *screen* now has a place for it instead of a second layout having a whole one. |

Android's `AuthenticationComposeView` keeps the native field, the autofill listener, the
accessibility and autofill flags, the `selectAction` bridge and the busy/feedback lifecycle, and its
`Content()` draws no `Text`, `Button`, `Column` or progress bar of its own — `test_one_unlock_screen.py`
asserts exactly that, asserts that no file calls `SharedAuthenticationScreen(`, and asserts that all
three hosts render `SharedUnlockScreen`.

What this does not yet do: `AuthenticateActivity` still inflates `content_authenticate.xml` for the
native widgets it moves into the slot and still clicks the legacy buttons, whose screens are behind
the shared surface. Removing that XML is the next slice of step 6, and it belongs with the settings
work below because both are the last activities that own a layout of their own.

### F19 — The hardware page was on the phone, but not on the phone's settings page

`HardwareKeyActivity` (536 lines) answers four commands — list the OATH accounts on the key, copy an
app account to it, enroll it as a second way into the vault, remove that enrollment. On Android they
were reachable only from the vault tools bar. The tablet's settings page had all four rows; the
phone's settings page had none, so the inventory recorded them as iOS-only "by fact".

Android's settings page is the shared page body like everywhere else now, so the fix is data, not
layout: the four rows gained the `ANDROID` host, `VaultPageBody.SETTINGS_ANDROID` gained the
`HARDWARE` section between the security and appearance rows (the position the other builds use), and
`SettingsActivity` supplies the Android words (`hardware_list`, `hardware_copy`, `hardware_enroll`,
`hardware_remove`) and dispatches each row to the page it already had, through
`HardwarePageAction`. The activity keeps the key protocol, the PIN handling and the account list; the
settings page caches no hardware state and re-checks the session before it starts the page.

`test_vault_surface_catalogue.py` pins the shape: the four rows are the settings hardware rows, they
belong to Android and iOS, both builds answer them with the hardware page's own commands, and the
launcher carries the action extra instead of a session snapshot.

What this deliberately does not do: the phone still *hosts* the hardware page in its own activity,
and the desktop still answers the same four commands from its tools rows
(`ENROLL_HARDWARE_UNLOCK`, `HARDWARE_OATH`, …) rather than from a settings page, which is why it is
not a host on those rows. Folding the remaining page activities into the vault's one frame is the
rest of plan step 4.

### F20 — Two hardware screens were three implementations; they are one now

Enrollment and removal were built three times: in Swift (`hardwareEnroll` 5 row sites,
`hardwareRemove` 3), in the Android dialogs and in the desktop dialogs. They are
`VaultHardwareSurfaces` now — `enroll(summary)` and `remove(summary)` — with a
`PortableHardwareSummary` carrying what only a host's reader knows: which transports this device
has, whether an operation is running, the typed FIDO PIN, the reader's progress line and its failure
line. The transports are still the host's (NFC, USB-C, the FIDO PRF call, the Keychain record); what
moved is which rows exist, in what order, which of them are enabled, and every word.

iOS's `buildSurfaceState` answers both keys with `controller.hardwareEnrollSurface(summary:)` and
`controller.hardwareRemoveSurface(summary:)`, and its `hardwareSummary()` reads values only — the
guard checks that block and that method for a `row(` and for a `title:`.

Two sandbox checks pin the behaviour rather than the text: an enrollment offers NFC when the host
has NFC and not when it does not, masks the typed PIN, shows the reader's progress line while idle,
and disables every *action* row while busy (the explanation row stays, which is why the check is
about action rows); removal describes what it does not touch and carries the reader's failure line.

The account half followed in the same slice: `oath(summary)` and `seedCopy(summary)` carry the
list of accounts the key holds (`label`, `counterBased`, `canRename`), the code and its expiry, the
rename and delete sub-flows with their typed confirmation words, and the copy picker's candidates.
Two more sandbox checks pin them: the OATH page lists the key's accounts with the rename command
refused for an ID the host cannot rename, keeps both confirmation commands disabled until the word
is typed exactly, names the account in the delete warning, and draws no code row when the code has
expired; the seed picker shows the empty row when the host filtered everything out, then the picked
account with consent defaulting to *off* and each transport following its own capability.

With that, **no hardware surface is built in Swift any more**: `hardwareOath`, `hardwareSeedCopy`,
`hardwareEnroll` and `hardwareRemove` are four calls through one summary, and the iOS host keeps the
readers, the transports, the FIDO call and the Keychain record.

### F21 — The last four export windows were Swift's

`prefsExportConfirm`, `prefsConfirm`, `passwordExport` and `archiveExport` were the last surfaces
built in Swift (11 row sites): the preferences export prompt, the import preview with its counts and
its "that file cannot be read" reasons, the plaintext browser-password export with one row per
dialect, and the password-archive picker.

They are `VaultExportSurfaces` now, drawn from a `PortableExportSummary` the host fills with what it
measured: how many entries the export would carry, the dialects and their record counts, the archive
entries it can offer, and the applied/skipped counts of a preferences preview — plus the reason when
the file cannot be read at all. Reading the file, counting and naming stay with the host; the rows,
the order, the confirm/dismiss words and the section line are the contract's
(`VaultExportStrings.preferencesSection` is a `var` because which settings a portable file carries is
a host fact — iOS carries display, sort order and auto-lock settings).

One sandbox check pins the behaviour: the password export keeps the host's counts and one row per
dialect in order, with no confirm button of its own so a write cannot start from a row; an empty
archive picker lists nothing while a picked entry keeps its index in the key; and an unreadable
preferences file replaces the counts with its reason instead of showing zeroes.

With F20 and F21 the last two empty fallbacks followed — the dispatch `default:` and the email
editor's vanished entry are `controller.unsupportedSurface(key:)` and
`controller.staleEmailEditSurface()` — which left the host's `row`/`surface` helpers with no caller,
so they are deleted too. **`ComposeVaultHost.swift` now constructs no `PortableRow`, no
`PortableSection` and no `PortableSurfaceState` at all** (2871 lines), and
`test_no_surface_is_constructed_in_the_swift_host` fails if one grows back. What remains in Swift is
what cannot be shared: UIKit hosting, the CoreImage QR matrix, the security-key readers and
transports, the FIDO call, Keychain records, the file pickers and the preferences-file parser.

### F22 — Folding the hardware page in: what step 4 actually costs

The hardware page is the first Android page to move inside the vault frame, and it is the only one
with no device test pointing at it. It is also the only one whose logic the sandbox already *runs*,
which is why the cost of the move is written down before it is made rather than discovered halfway
through.

`HardwareKeyActivity.kt` (549 lines) is two things. The Compose part is already shared: the page is a
`HardwareKeysComposeView` from `ui/androidMain` rendered from `PortableToolItem`s, so the activity
draws no layout of its own and `activity_hardware_keys.xml` is a single full-bleed container. The
other 520 lines are the reader plumbing the page needs and the frame does not: the OATH/FIDO readers,
the typed PINs and their wipe paths, the four confirmations, the account list with its clock and its
revision, the enrollment material, and the status line. None of that has to know which window it sits
in — it needs a context, a settings read and the session generation — so it is a pure move into a
`HardwarePageController` with `attach`/`resume`/`pause`/`stop`/`locked`/`close` in place of the
activity's lifecycle overrides.

The move is not free, because three things currently reach *into* the activity:

- `scripts/kotlin-sandbox/run.sh` compiles `app/Activities/*` against the Android stubs and
  `Checks.kt` drives the page through the real Compose host. `HardwarePageFixture` reflects on the
  activity's fields by name (`generation`, `discovery`, `hardwarePage`, `handler`) and calls
  `publishHardwarePage` and `clearSensitiveUi` reflectively; two further checks reflect on
  `displayName` and on the two OATH dialog fields. A pure move changes the object those checks
  reflect on, so the fixture moves with the code — which is also the good news: the fold is compiled
  and executed locally, unlike a settings or backups fold.
- Nine pytest guards read `Activities/HardwareKeyActivity.kt` by path and pin bodies that are about
  to move (the cancel warning, the copy candidates, the copy strings and touch default, the shared
  dialogs, the account name, the key wiring, the strings census). They are repointed rather than
  deleted, in the same commit as the code they describe.
- Four call sites start the activity: `MainActivity.kt:960` (tools bar), `MainActivity.kt:1469`
  (the OATH row), `SettingsActivity.kt:277` and `SettingsActivity.kt:334` (the four hardware rows,
  each with a `Constants.EXTRA_HARDWARE_PAGE_ACTION` shortcut), plus the manifest entry at
  `AndroidManifest.xml:70`. Until the overlay step lands, they keep working against the thin
  activity, so the fold never has a commit where the page is unreachable.

So the hardware fold is three commits, each green on its own: the controller extraction with the
guards and the sandbox fixture repointed; the overlay in `MainActivity` with the four call sites
dispatched into it and the activity reduced to a shortcut-reading shell; and the deletion of the
shell, its manifest entry, its run.sh entry and the shortcut extra's last reader.

*First commit landed.* `HardwarePageController` now holds the readers, the PIN buffers, the four
confirmations, the account list with its clock and revision, the status line and the enrollment
material, and is driven by `attach`/`openShortcut`/`resume`/`pause`/`stop`/`locked`/`close`.
`HardwareKeyActivity` is the host: it inflates the one container, builds the shared page view,
creates the controller with the generation it captured, forwards the page's dispatch and the five
lifecycle events, and still answers `EXTRA_HARDWARE_PAGE_ACTION` exactly once. The class sits in the
activity's file for this commit, so the nine guards that read that path by name kept describing the
same code; their literal pins moved from `getString(...)` to `activity.getString(...)` and from
`of(this)` to `of(activity)` because the receiver is now the injected context, and
`test_the_page_state_lives_on_the_controller_the_frame_will_own` pins the split — no
`setContentView`, no `startActivity` and no page construction on the controller side.

The sandbox fixture moved with it rather than being softened: `HardwarePageFixture` reflects on the
controller's fields and methods (adding `revision()` and `confirmHotp(...)` so the two checks that
reached for the activity's private members keep reaching for the same members), and the copy and
enrollment check builds its own controller over the activity as context. All sandbox checks pass at
this commit, which is the point of doing hardware keys first: the fold of the remaining three pages
has no local execution story yet.

*Second commit landed.* `HardwarePageHost` draws the same shared page over the frame: it takes the
activity, the container and the settings getter, builds a controller for the current generation,
hands it the page, and forwards `resume`/`pause`/`stop`/`locked`/`close`. `MainActivity` owns one
host: the tools bar's enroll, remove and copy rows and the OATH row all call `openHardwarePage`,
which opens the overlay instead of starting the activity, back closes the page before the frame
does, and `onDestroy` closes it. The container is the activity's content view rather than the
vault's `cardList`, because `publishComposeVault` clears that container whenever the generation or
the appearance changes and would take an open page with it.

One sandbox check and one guard pin it: the check opens the page over a stand-in frame, asserts the
overlay is exactly one shared `HardwareKeysComposeView`, that a second shortcut does not stack a
second copy, that closing removes it, and that a locked session opens nothing; the guard fails if
`MainActivity` builds the shortcut extra again, stops forwarding an event, or moves the overlay into
`cardList`. Repointing `test_ui_feature_reachability` was the only guard that noticed the change,
which is the intended shape: it used to assert the frame built `EXTRA_HARDWARE_PAGE_ACTION`, and it
now asserts the frame opens the page in place.

*Still open, deliberately:* `SettingsActivity` is a page of its own, so its four hardware rows still
start `HardwareKeyActivity` with the same extra. Deleting the activity — the third commit — waits
for the settings page to move into the frame, because that is where those four rows live. The two
hosts draw the same page from the same controller in the meantime, so nothing about the layout or
the hardware protocol is duplicated; what remains duplicated is the window.

### F23 — About is a page in the frame, and the tests that used it as a window have a host of their own

About was the second Android page to move inside the vault frame, and the first to finish the move:
`AboutActivity` is deleted. `AboutPageHost` draws the same shared `AboutScreenComposeView` over the
frame's content view and owns what is genuinely this platform's — the generated version and
AboutLibraries JSON, the external link intent with its clipboard fallback, the version-tap
celebration and the special-features confirmation — while the page body, its words and its
navigation stay the contract's. The tools bar's About row opens it with `openAboutPage()`; back
closes it before the frame; `onDestroy` releases it.

Two strings and one test fixture were only there for the window. `about_activity_title` is gone
from `shared/about/content.json`, which regenerates `strings_about.xml` and the sandbox R stub (the
ids below it shift, so the stub is regenerated rather than edited). And About was, by accident, the
only activity in the app that required neither an unlocked vault nor a flow of its own, which is why
`AuthenticationFlowDeviceTest` used it to cover the frame and `ObscuredTouchDeviceTest` used it to
dispatch taps. Both now use `TestHostActivity`, declared in the debug manifest only; the About
reachability case is gone with the activity it reached.

The sandbox check moved with the page instead of being dropped: the fixture is a frame subclass with
a container, the version-tap check reflects on the host's own tap state, and the same check pins that
closing removes the view and that a closed host accepts nothing. A guard
(`test_the_about_page_is_a_frame_overlay_not_a_window`) fails if the activity comes back, if the
frame stops closing the page on back or destroy, or if the host grows a `setContentView`.

### F24 — The first-run wizard is one shared flow, three readable steps, and a restore that runs

The wizard was an Android possession: the steps, the gate, the strings and the step bodies all lived
in `ui/src/androidMain`, while the desktop drew a one-screen "create a vault" form on the shared
unlock screen (`creating = true`) and the iPhone drew the same form. First run is not an Android
feature, and a step list in one host is a second wizard nobody meant to write.

It is `ui-foundation`'s now. `ui/unlock/SharedSetupWizard.kt` holds the step table
(`SharedSetupSteps`: welcome 0, credentials 1, completion 2, count 3), the state machine
(`SetupWizardState`: the gate, one-press-per-submission, the busy/completed/restoring flags and the
clearing of the typed password) and the screen (`SharedSetupWizardScreen`, which composes the shared
shell and step bodies). Its words are `SharedSetupWizardStrings`, one value with English defaults so
a host without a catalogue still renders the whole flow; Android resolves the same fields from
`strings_intro.xml`.

Each build keeps only its own half. Android's `SetupWizardComposeView` is a `View` around the shared
state and screen; `IntroScreenActivity` still owns the document picker, `FinishIntroTask` and the key
handoff. The desktop host mounts the same screen when the folder holds no vault, and keeps its
`DesktopSavePicker` and `VaultController`. The iPhone's `UnlockPresentation` mounts it while
`creating`, and keeps its store behind `UnlockActions`. A guard
(`test_shared_first_run_wizard.py`) fails if a build declares a step of its own or stops mounting the
shared screen.

**Five steps became two, on every build.** "Database encryption" offered one option (password)
beside a disabled "none", and "Android cloud backup" described a service this app does not support.
The encryption sentence is the password step's own description (`intro_slide2_desc_password`), and
the step passes `emptyList(), -1, emptySet()` to the shared credentials screen — no choice row, no
alternative. The welcome page then went the same way: it carried one paragraph and a Next button, so
its text now opens the password page (`strings.welcomeTitle` / `welcomeDescription`) with the
password section's own heading underneath it (`sectionTitle = strings.passwordTitle`, at
`ForestType.section`, 16 sp). `SharedSetupSteps` is `CREDENTIALS = 0, COMPLETION = 1, COUNT = 2`,
the shell counts `N / 2`, and Back is disabled on the first page because there is no page before it.
`SharedSetupChoiceScreen` — the reusable rows page no step renders any more — is gone; the file it
shared with the completion screen is `SharedSetupCompletionScreen.kt`.

**Black on dark green was the theme.** The wizard paints no surface, and Material resolves
`LocalContentColor` to black outside a `Surface`, so the shared setup screens' bare `Text` calls drew
black on the dark background. `ForestTheme` provides `LocalContentColor = ForestPalette.textPrimary`,
and the setup screens name `ForestType.title` (20 sp), `ForestType.body` (14 sp) and
`ForestType.navAction` (16 sp) — the app's own scale, not a wizard-only one — with a colour on every
line.

**"Open backup" did nothing (Android).** The password prompt gated its callbacks on
`VaultSession.isCurrent(setupGeneration)`. Opening the document picker stops the process,
`relock-on-background` locks the vault, and the lock advances the generation; the captured generation
was from before any vault existed, so the press was discarded in silence. The gate is the activity's
own lifetime (`firstRunPasswordDialog === view && !isFinishing() && !isDestroyed()`), and
`handleTaskResult` records `setupGeneration = result.generation` so the derived key is offered under
the generation the vault was committed under.

**andOTP's unsupported encodings left the shared picker.** `FullBackupFormatSelection` offers two
source formats and no encoding list: `andotp` means the 0.6.3+ encrypted backup, `variant` is a wire
constant (`ENCRYPTED_ANDOTP`), the password field is never optional, and the six catalogue strings
that described the unencrypted and pre-0.6.3 options are deleted from the base and the locales.

*Folded in (2026-11-20):* the desktop restore prompt no longer asks for the new vault password a second
time. `NewVaultRestoreDialog` takes `knownNewPassword`, and the desktop passes the wizard's
`passwordSnapshot()` — `pressRestore` does not clear it, so the value the user just typed is still there.
The dialog hides its own two fields and submits the host's password as typed; the iPhone passes nothing
and keeps the fields, because it has no wizard password to hand. `test_desktop_restore_password.py` pins
both sides. The
codec also still decodes `PLAIN` and `ANDOTP_PRE063` — unreachable from every screen, and their tests
are where password wiping and modern-format rejection are pinned.

## One theme behind every element

The Dark Forest palette reached every surface, but the *rules* did not. `ForestTheme` passed Material
3 a colour scheme with twelve of its thirty-six roles filled, no typography and no shapes, so every
Material component painted itself from Material's own baseline:

- a dialog, dropdown or menu used the baseline `surfaceContainerHigh` (a purple-grey), not the forest
  surface it sat in;
- a text field's unfocused outline, a checkbox's border and a progress bar took the baseline
  `outlineVariant`;
- an `AlertDialog` title resolved to `headlineSmall` (24 sp Roboto) over `bodyMedium` copy, beside an
  app that writes screen titles at 20 sp;
- the same dialog used `extraLarge` (28 dp) corners while the plan's cards used 12 dp and the Android
  dialog drawable used 4 dp;
- the 116 shared `Text` calls that name no style inherited Material's `bodyLarge` (16 sp) while every
  hand-styled line beside them was `ForestType.body` (14 sp).

All of it is decided once now:

- **Colour.** Every Material 3 role is named in `forestColorScheme` from `ForestPalette`, so no
  baseline value survives and `MaterialTheme.typography`/`shapes` are never read around the theme.
- **Type.** `forestTypography` maps Material's fifteen roles onto the app's named styles —
  `headlineSmall`/`titleLarge` are `ForestType.title`, `labelLarge` is `ForestType.navAction`,
  `bodyLarge`/`bodyMedium` are `ForestType.body`, `labelMedium` is `ForestType.label` — and
  `LocalTextStyle` is `ForestType.body`, so a bare `Text` is the app's body copy.
- **Corners.** `ForestShape` (8 dp chip, 12 dp card/field, 16 dp dialog) feeds Material's five shape
  roles, and the Android `forest_card_corner_radius`/`forest_dialog_corner_radius` dimens are
  generated from the same catalogue. `RoundedCornerShape(n.dp)` no longer appears at a call site;
  the only two exceptions are a card's user-chosen label size and one artwork's own radius.
- **Selection.** `LocalTextSelectionColors` uses the palette accent, so a dragged-over range is not
  Material purple.

The type *sizes* joined the generated catalogue (`typeSp` in `shared/theme/forest.json`), which is
what keeps the native `TextAppearance.OfflineOTP.DarkForest.*` styles honest: a native button and a
shared dialog action are the same action, so both read `forest_text_nav_action` (16 sp). Before, the
native button was 14 sp and the shared action 16 sp.

Guarded by `scripts/tests/test_shared_theme_consistency.py` (no colour, size or radius outside the
theme; every Material role filled; every text appearance names the generated scale; every Compose
host mounts `ForestTheme`) and by the sandbox check "every Material element reads the one palette,
type scale and corner scale".

*Still open, deliberately:* the unlock screen's filled button keeps `surfaceVariant`/`textPrimary`
rather than a `primary`/`onPrimary` fill — that is a hierarchy decision, not a theme gap, and changing
it would restyle the only primary control on the lock screen.

## F25 — One row list and one page frame (2026-11-20)

The settings, backups, tools and hardware surfaces had converged on one *catalogue* and still had
two *renderers*. Android and the desktop ran `SharedVaultToolGroups` over `PortableToolGroup`s;
the iPhone ran its own `PortableRowView` over `PortableRow`s inside `PortableSurfaceDialog`. The same
concept — a row with a label, a detail line and a value — was drawn twice with different numbers, and
each renderer knew only its own contract:

| | `SharedVaultToolGroups` (A/D) | `PortableRowView` (iOS) |
| --- | --- | --- |
| Row spacing | 8 dp between every row, 2 dp after a group | none between rows, 10 dp between sections, 4 dp under a header |
| A row with no detail | `ForestTextAction` | full-width row |
| Toggle / inline field | **not drawable** | checkbox / `OutlinedTextField` |
| Status message | `SharedStatusMessage` (live region) | plain `Text` in warning colour |

So a page and a sheet could not show the same list, and a row kind the iPhone had could not appear on
a page at all. Both are now projections onto one row list in
`ui-foundation/commonMain/.../vault/SharedSurfaceRows.kt`:

- `SurfaceRow` is the row; `SurfaceRowKind` is `ACTION`, `INFO`, `TOGGLE` or `FIELD`, so every kind
  the iPhone drew still exists — and the pages gained toggles and inline fields instead of losing the
  iPhone's. `PortableToolItem.asSurfaceRow()` and `PortableRow.asSurfaceRow()` are the only two
  translations, one per contract, and neither contract changed.
- `SharedSurfaceBody` draws a list of `SurfaceSection`s and nothing else draws a row:
  `SharedVaultToolGroups`, `SharedVaultToolsScreen`, `SharedHardwareKeysScreen` and
  `PortableSurfaceDialog` all route through it. A row is active only when the page is and the row is
  (`val active = enabled && row.enabled`), for every kind.
- `SharedSurfacePage` is the page frame: navigation, `backgroundDeep`, 16 dp inset, 12 dp spacing,
  title, prose, one page-owned control (`fields`), progress, then the body. The tools/settings/backups
  page and the hardware page each spelled that column out before; the hardware page keeps its PIN
  field in the `fields` slot.
- `SurfaceRowMetrics`, `PAGE_INSET_DP` and `PAGE_SPACING_DP` name the numbers, so a guard compares
  them instead of trusting two files.

The numbers are the deliberate part: rows are 2 dp apart with 4 dp of their own padding (was 8 dp
between everything), a section title sits 4 dp above its rows and sections are 12 dp apart (was 8 dp
flat) — the same on a page and in a sheet.

Two files also joined the Kotlin gate. `PortableVaultScreen.kt` (the iPhone's vault page) and
`AutomaticBackupDialog.kt` were excluded from `scripts/kotlin-sandbox/run.sh` with the reason "reads
types from `:ui-model`, which `ui-foundation` may not depend on". Neither imports `:ui-model` —
`portableCardContent` and `PortableAutomaticBackupPolicy` are both in `ui-contract` — so both compile
in the sandbox and the exclusion list is now empty. The iPhone's vault page and that dialog were the
only shared surfaces nothing type-checked.

Guarded by `scripts/tests/test_shared_surface_rows.py` (the row list draws every kind; no page or
dialog draws its own rows, frame or `n.dp` spacing; every page/dialog goes through the shared body;
both files are in the sandbox list) and the sandbox check "every settings row is one row, whichever
contract it came from".

*Still open, and unchanged by this slice:* the **frame**. Android still starts a second activity for
the settings and backups pages, and the iPhone still presents the settings page as a sheet
(`SharedVaultToolsDialog`) while Android and the desktop show it as a page. The rows and the body are
now identical in both frames, so that is a navigation change rather than a layout one: give
`SharedSurfacePage` an `onBack` on the iPhone and retire the two activities in favour of a page in
`MainActivity`'s frame. Neither needs a second renderer, which was the point of this one.

## F26 — One dialog frame (2026-11-20)

The row list and the page frame agreed in the previous slice; the layer under them did not. Forty-seven
shared files opened fifty-one `AlertDialog`s, and every one of them spelled out the same three parts
with its own answers:

| Part | What the fifty-one sites did |
|---|---|
| Body | 22 wrapped it in `ScrollableDialogBody`; 4 capped its height themselves; the rest had **no scroll at all**, so a long warning on a small window was simply cut off |
| Status | one `SharedStatusMessage` line in most, an inline `Text` in some, `Text(…, color = warning)` in others, and two dialogs drew the same failure twice |
| Actions | 58 `ForestTextAction`s in the confirm/dismiss slots, but 14 `TextButton`s in 4 files (`AboutDialog`, `HardwareUnlockDialog`, `HardwareEnrollmentDialog`, `NewVaultRestoreDialog`), a `Column` of actions in `SharedEmailDetailsDialog` where the frame has room for one, and the busy gate written three ways: `enabled = !busy`, `enabled = !busy && valid`, and nothing at all |

The visible result was that the same operation looked different on the same build depending on which
dialog ran it: a restore dialog disabled its Cancel while busy, the hardware unlock dialog kept it
(either is defensible, but a user cannot learn both from one app), the iPhone's transport dialog used
Material's small text button while the neighbouring prompt used the app's action row, and a dialog with
three paragraphs of warning had no way to reach the third.

`SharedDialogFrame` in `ui-foundation/commonMain/.../ui/vault/DialogComponents.kt` is the one frame:

- title in `ForestType.title`/`textPrimary`, body always inside `heightIn(max = DIALOG_MAX_HEIGHT_DP)`
  and `verticalScroll`, status always `SharedStatusMessage` inside the frame, then one action row;
- `confirmLabel`/`onConfirm` and `dismissLabel`/`onDismiss` are the only two slots, in that order, and
  both are `ForestTextAction`;
- **the gates are separate**: `confirmEnabled` stops the commit while a long operation runs, and
  `dismissEnabled` is what a busy dialog uses to keep its escape hatch. The old single `enabled` flag
  could not say that, which is why four dialogs ignored `busy` for dismissal and one disabled Cancel.

Everything that is not chrome stays in `content`: the QR matrix, the camera-preview placeholder, the
thumbnail grid, the artwork picker that swaps into a form's body, the format pickers, and every field.
`BusyProgressDialog` loses its confirm slot entirely, `PortableSurfaceDialog` and
`SharedVaultToolsDialog` lose their own bounded column, and `AboutContent`'s two `TextButton`s became
`ForestTextAction`s, so About reaches the same action row whether it is a page or a window.

`ScrollableDialogBody` had one caller left in the end — the frame — so it is gone rather than kept as a
second way to scroll a dialog badly.

Guarded by `scripts/tests/test_shared_dialog_frame.py`: no shared file outside `DialogComponents.kt`
may call `AlertDialog`, no shared dialog may use Material's `TextButton`, every `*Dialog.kt` with an
`onDismiss` callback must draw the frame (or be a router that hands off to another shared dialog),
nothing may pass the removed single `enabled` flag, and nothing outside the components file may
hand-roll `ScrollableDialogBody`. Dialogs that keep their own busy wording still say so through the
frame's `confirmLabel`/`dismissLabel` — `NewVaultRestoreDialog` renamed its Cancel to "Restoring…"
before and still does.

*Still open, and unchanged by this slice:* the F25 note. Android still starts a second activity for the
settings and backups pages; the dialog layer under those pages is now one frame, so what remains there
is the container, not the layout. The iPhone's sheet for those pages is gone (F27). The theme finding
below (light theme reads as dark) is also untouched.

## F27 — Settings and backups are one page on every build (2026-11-20)

F25 gave the page a shared frame and F26 gave the dialogs a shared frame, which left the one surface
that had never been shared: the *navigation*. Settings and backups were three renderings of one screen.

* Android: `SettingsActivity` and `BackupActivity`, each mounting its own `AbstractComposeView`
  (`SettingsOverviewComposeView`, `BackupOverviewComposeView`) as its entire content. The two views were
  the same class twice — same fields, same notice revision, same `selectTool` guard — differing only in
  which shared composable they called and whether they had a `warning` slot.
* iOS: the same sections presented as a **sheet**, `SharedVaultToolsDialog`, with the host converting
  `PortableSection`/`PortableRow` into the page's `PortableToolGroup`/`PortableToolItem` by hand and
  spelling the page's description with its own Kotlin literal.
* Desktop: `SharedVaultToolsScreen` inside its own frame — the one build that already drew the page.

Now there is one page. The iPhone's presentation keeps two slots, `page` and `dialog`:

* a surface whose key is in `PAGE_SURFACE_KEYS` (`settings`, `backups`) becomes the page and clears any
  dialog over it;
* anything else is a dialog and leaves the page in place;
* a null surface with a dialog open closes the dialog and leaves the page — which is what a sheet could
  not express, and what Android and the desktop already did: dismiss About from settings and you are
  back on settings;
* a null surface with no dialog open closes the page, which is the page's Back row.

The composition draws the page and the dialog in one `Box`, each with its own epoch guard, and a refused
action writes its message into the surface that asked. The host now supplies only the actions: the rows
come from `PortableSurfaceState.asToolGroups()` and the description sentence from
`sharedToolsDescription(key)`, both in `ui-foundation`.

Android keeps its second activity — that is a container decision (F2, step 4) — but the page itself is
`VaultPageComposeView` for both, so "how a page is built" exists once there too. `SharedBackupScreen`,
the alias the backup view called, had no callers left and is gone; the file holding the page is
`SharedVaultToolsScreen.kt`, its own name.

Guarded by `scripts/tests/test_shared_page_navigation.py`: the iOS host draws `SharedVaultToolsScreen`
and not the sheet for these keys, both Android activities mount the one view, the two slots and their
epoch guards exist, the "dialog closes back onto the page" rule is still in `updateSurface`, and the
host neither converts the rows nor spells the description itself.

## F28 — The shared pages were in three orders (2026-11-20)

F3 recorded that two hosts use different keys for the same operation and kept both, on purpose: each
host's dispatch answers its own vocabulary. What nobody had compared was the **order and the
grouping** those two vocabularies produced, because the section order was the page body's but the row
order inside a section was whichever list the host happened to build.

Reading the three pages as the inventory describes them, the desktop's settings page and the shared
settings page disagreed in every section:

| Section | Shared page (Android/iOS) | Desktop page | |
| --- | --- | --- | --- |
| Security | `autoLock`, `passwordChange` | `CHANGE_PASSWORD`, `AUTO_LOCK` | order |
| Vault | `cardLayout`, `searchIncludes`, … `storageLocation` | `STORAGE_LOCATION`, `CARD_LAYOUT`, `SEARCH_FIELDS` | order |
| Hardware | `hardwareOath`, `hardwareSeedCopy`, `hardwareEnroll`, `hardwareRemove` | `ENROLL_HARDWARE_UNLOCK`, `REMOVE_HARDWARE_UNLOCK`, `HARDWARE_COPY`, `HARDWARE_OATH` | order |
| Preferences | `prefsExport`, `prefsImport` | `EXPORT_PREFERENCES`, `IMPORT_PREFERENCES` | — |

and its backups page drew three sections against everyone else's four, with the email clients and the
LinSCP links sharing one "import and export" heading that no other build had, while the backup
timestamp toggle sat on the desktop's *settings* page and on every other build's *backups* page.

Two of those were not host drift at all: the inventory itself filed the iPhone's `fairEmail*`,
`thunderbird*` and `linScp*` rows under `IMPORT_EXPORT` while `VaultSettingsSurfaces.backups` drew them
under "Email clients" and "OfflineOTP links". The inventory is supposed to be the statement the hosts
are held to; there it was describing a page nobody drew.

What landed:

* `EMAIL_CLIENTS` and `LINKS` are inventory sections, and the iPhone's rows are filed under them, so the
  inventory and the page agree;
* the inventory's tools rows are ordered and grouped like the shared pages — hardware in
  oath→copy→enroll→remove, the vault rows ending with storage, the backups rows in the shared page's
  order with the timestamp toggle among them;
* `VaultSurfaceCatalogue.FEATURES` states which tool key is which shared key, so the pairing that F3
  kept implicit is a value a guard can read;
* `VaultPageBody.SETTINGS_DESKTOP` is security, vault, hardware, preferences and `BACKUPS_DESKTOP` is
  encrypted backup, other formats, email clients, links — the shared pages' sections, in their order,
  with the desktop's rows dropped where it has no counterpart rather than drawn disabled.

No host code changed: the page is data-driven, so ordering the inventory ordered the page. Nothing was
lost either — the timestamp toggle is a backup row now, on the page every other build shows it on.

Guarded by `SameOrderOnEveryBuildTest` in `scripts/tests/test_vault_surface_catalogue.py`: every pair
names two rows, each desktop row keeps its shared counterpart's heading, the desktop's sequence inside a
page is a subsequence of the shared sequence, and each desktop body draws exactly the shared sections it
has rows for, in the shared order. Reverting one ordering line makes it fail; that was checked.

*Still different, and deliberately so:* the desktop page has no biometric row (it has no biometrics), and
no `hideIssuer`, `info` or `about` row, because those operations are not separately dispatchable there —
`hideIssuer` lives inside its card-layout dialog and About is reached from its tools list. Making them
rows means giving the desktop real callbacks for them, which is feature work, not layout work.

## F29 — The last layouts that held a Compose view (2026-11-20)

F2 deleted the activity container and the settings/backups stub layouts; three were left. None of them
drew anything: `activity_hardware_keys.xml` was one empty `FrameLayout` holding the shared hardware page,
`activity_hardware_unlock.xml` was an empty `FrameLayout` under a Compose dialog, and `activity_main.xml`
was one `FrameLayout` with an id and two window flags.

| Activity | Was | Now |
| --- | --- | --- |
| `HardwareKeyActivity` | inflate `activity_hardware_keys`, `findViewById`, `addView(page)` | `setContentView(page)` |
| `HardwareUnlockActivity` | inflate `activity_hardware_unlock` | `setContentView(FrameLayout(this))` |
| `MainActivity` | inflate `activity_main`, use its `cardList` | build the `FrameLayout` in code, `id = R.id.cardList` |

`R.id.cardList` is declared in `app/src/main/res/values/ids.xml` now, because a code-attached id still
has to be a resource: the activity and three device tests find the vault by that id, and the palette of
`R.id` constants is what the resource guard walks. The window flags the vault frame carried
(`fitsSystemWindows`, `clipToPadding`, a `windowBackground`) are the activity's business already —
`ThemedActivity` owns insets through `ActivityContentInsets`, which the old `fitsSystemWindows` root was
fighting (F2 said the same when the settings page lost its container).

Also in this slice: `ABOUT` left `VaultSurfaceCatalogue.NAVIGATION`. The exclusion exists so a page
cannot offer a way into *itself*, and About has no page body — it is an overlay page. Removing it lets
the desktop's settings page end with the About row the iPhone's page always had, which is the one row the
desktop could only reach from its tools list.

Guards repointed rather than dropped: `test_add_entry_menu`, `test_android_dark_forest_theme`,
`test_compose_ui_module`, `test_hardware_key_wiring`, `test_secret_state_guards` (two cases) and
`test_shared_ui_feedback` (three cases) used to parse the deleted layouts to prove that no native control
was hiding in them; they now assert the layouts do not exist and that the id is attached in code, which
is the stronger statement.

*Still open:* `app/.../Dialogs/ManualEntryDialog.kt` and `dialog_manual_entry.xml` — a second, native
entry form with no production reader (`ManualEntryDialog.dismissActive()` is the only call, and nothing
shows the dialog). It stays until the ~47 sandbox `Checks.kt` references are rewritten against
`SharedManualEntryDialog`: those blocks are the credential-clearing and concealment coverage that F6
warns about, so deleting the dialog first would delete behaviour tests with it.

### F29 follow-up — the one-item format picker

Android's backups page carried a "Backup type" section above its two actions. It listed one format —
password-encrypted — marked "Selected", because the second export it was written for was dropped in the
0.9 release ("Backup restore: remove the older OfflineOTP backup"). A heading over a one-choice list is a
choice the user cannot make, and it was the last row on that page with no counterpart on any other build.

`format:ENCRYPTED` left the inventory, `BACKUPS_ANDROID` draws the `BACKUP` section alone, the dispatch
case went with the row, and `backup_label_type` left the base catalogue and its thirty-odd locale files
(`test_unreferenced_strings` fails the moment a name loses its last reader, so the deletion is checked).
The page now reads the way the shared backups page does: its actions, with no heading over them.

The rest of the page is still Android's own: `BackupActivity` is a flow (SAF create/open, the restore
password handshake, retention, resume after recreation) rather than a list of shared operations, so it
keeps its two rows and its own words. Porting it onto the shared backups rows is the remaining piece, and
it is a flow rewrite, not a layout change.

## F30 — What deleting the legacy manual-entry dialog will cost (2026-11-20)

`app/.../Dialogs/ManualEntryDialog.kt` (657 lines) and `res/layout/dialog_manual_entry.xml` are the last
native entry form. Nothing shows them: the single production call is `ManualEntryDialog.dismissActive()`
inside `AndroidVaultController.dismissTransientUi()`, and the editors Android actually opens are the
shared Compose ones (`VaultComposeView`, `openSharedCreation`, `ManualEntryInput`). The reason it is still
here is the same reason F22's hardware page took three commits: **eleven guard files read it**, and each
asserts a rule that has to survive the deletion.

| Guard | Asserts today | Where the rule goes |
| --- | --- | --- |
| `test_manual_entry_otp_uri.py` | pasted `otpauth://` URIs are bounded, decoded, and a type change does not silently re-seed | `OtpUriParser` (core) already owns parsing; the assertions move to it plus the shared URI-import overlay |
| `test_ssh_connection_fields.py` | the layout's SSH host/port/user/password fields and their bounds | `SshConnection` + `ManualEntryInput` (already bounded); the layout half goes |
| `test_secret_state_guards.py` | `manual_secret`/`manual_secret_view` are concealed and the dialog wipes on dismiss | my new sandbox check (`withoutSecrets`, `forEntryEdit`); the layout map entry goes |
| `test_shared_client_logic.py` | the dialog builds through `EntryDraft.create(` | `ManualEntryInput.build()` — already the live path, already asserted |
| `test_android_window_modernization.py`, `test_ui_surface_regressions.py` | the dialog's own window/filters behaviour | nothing to keep: there is no window |
| `test_cross_app_feature_parity.py`, `test_desktop_email_support.py` | Android and desktop offer the same fields | the shared dialog + `ManualEntryInput` are the same code on both hosts |
| `test_carryover_issue_fixes.py`, `test_followup_bugfixes.py`, `test_host_prose_literals.py` | the file exists / has no prose literals | the file is gone; the entries go with it |

*Step one, landed:* the rules that were only asserted through those Views now have a home in the model.
`Checks.kt` gained "the shared entry form seeds notes, keys and seeds without a view tree": it asserts
`forEntryEdit` seeds a note body, an SSH public key and the SSH connection without the private key,
`fromEntry` seeds no secret at all, a blank edit keeps the stored body and private key, `build()` refuses
a cross-category conversion, an OTP type change with a blank secret and a removal with no existing entry,
and `withoutSecrets()` clears every secret field and the removal flags on dismissal. Breaking
`forEntryEdit`'s note branch fails it, which is what makes the deletion of the dialog's note assertions
safe rather than lossy.

## F31 — A red X that means "GitHub had no macOS runner" (2026-11-20)

Every failure on this repository since 12:16Z is the same thing, and it is not a build error:

```
The job was not acquired by Runner of type hosted even after multiple attempts
Due to capacity constraints, jobs targeting macOS arm64 runners may experience longer queue times.
```

Across the last 25 runs, **no job that actually started failed**: `Android build`, `Debian build`,
`Windows build`, `Analyze (python)` and `Analyze (actions)` are green, and every red run is a `macos-26`
job cancelled with **0 steps** after ~15 minutes in the queue. The last Apple results that meant anything
are run `47757569605` (kotlin-native, success, 05:36Z, 39 minutes on `macos-26`) and the same tree's
`PR #213` run `47812415299` (success).

Consequences worth knowing:

* The macOS jobs cannot be re-run from here — `POST /actions/runs/{id}/rerun` returns `403 Resource not
  accessible by integration` for this token, and `gh workflow run` is refused too. A **push** is the only
  thing that queues a fresh one, which is why the branch kept pushing instead of retrying.
* `concurrency: cancel-in-progress: true` is the right policy for a scarce pool (a newer commit cancels
  the older Apple job), but it means a burst of pushes can starve the Apple signal entirely: each push
  discards the queued job before a runner comes free.
* The Apple toolchain cannot be exercised locally either, so a `macos-26` red X is *unverified*, not
  *broken*. Do not read it as a compile failure of the change it is attached to.

## F32 — The dead entry dialog is gone, and a wrong reading on the way (2026-11-20)

The first attempt at this section claimed the dialog had to stay because it was "the only place a URI
can be pasted". That was **wrong**, and the way it was wrong is worth keeping: the claim came from
grepping for `OtpUriParser.parse(` and `error_invalid_otp_uri`, which do appear only in the dialog —
but the live path parses through `Entry(trimmed)` and reports `toast_invalid_qr_code`, and
`UriImportDialog` (shared) already carries the bounded, masked, never-saved URI field. Pasting an
`otpauth://` URI worked all along, through a file nobody had looked at because it was never named in a
grep for the parser.

So the dialog is deleted, with its layout, its `run.sh`/R-stub entries, its `dismissActive()` call and
the sandbox check that drove its view tree. What that took, in order:

* **Eight guards rewritten onto the live surfaces** (each run on its own, so the branch never went red):
  `test_ssh_connection_fields` (the shared editor's SSH rows + `SshConnection` bounds),
  `test_secret_state_guards` (`withoutSecrets`, the shared form's dismissal), `test_shared_client_logic`
  (`EntryDraft.create`/`newEntry = existing == null` in `ManualEntryInput`), `test_ui_surface_regressions`
  (blank-secret-on-edit, adapter `replaceEntry`, the rollback wrapper), `test_android_window_modernization`,
  `test_carryover_issue_fixes` (the frame scrolls), `test_followup_bugfixes` (Steam digits, mOTP bounds),
  `test_manual_entry_otp_uri` (now the shared import dialog and `MainActivity`'s `Entry(trimmed)` path).
* **`test_compose_ui_module`, `test_cross_app_feature_parity`, `test_desktop_email_support`** follow the
  shared dialog and the input model instead of the two-forms-agree assertions.
* **31 string names** lost their only reader. They are pinned as `ENTRY_DIALOG_WORDS` rather than deleted,
  because several are *also* the word the shared form reuses (`label_counter`, the hints and the errors):
  deleting them from `values/` broke `test_compose_translations`' agreement check, which is the guard
  doing its job. Pruning them means changing that mapping and 33 locale files together — its own slice.

Result: `app/src/main` has no native entry form, and every rule it carried is asserted somewhere live.

## F33 — Two screens were not on the frame the others draw (2026-11-20)

Every page in the vault goes through one frame, and every screen shown before a vault is open went
through none. Both gaps were invisible in English and invisible on the build each was tested on, which
is why neither had been noticed as a *layout* problem rather than a content one.

**The About page was not a page.** `SharedAboutScreen` called `SharedPageNavigation` — the widget
*underneath* `SharedSurfacePage` — and laid `AboutContent` out with `fillMaxWidth()` and no inset. Its
body was the dialog's: `heightIn(max = 380.dp).verticalScroll(..)`, which is the right window for a
body inside `SharedDialogFrame` and the wrong one for a page, where it is a scrolling box floating in
the top third of the screen. Its sibling pages (settings, backups, hardware) had a heading, a 16 dp
inset, a 12 dp rhythm and a page-shaped scroll; About had none of the four. It now draws
`SharedSurfacePage` like they do, and `AboutContent` takes the bounded window only when a dialog asks
for it. Both old presentations keep their words: the frame's Back row is the same component and its
word is still the host's.

**The first-run wizard was not a screen.** `SharedUnlockScreen` spelled out its frame: `backgroundDeep`,
a centred column, `widthIn(max = 380.dp)`, a scroll, 24 dp of padding, 12 dp between elements.
`SharedSetupShell` drew a `Column(fillMaxSize())` with no background at all, a step counter at 12 dp,
the page at its own 16 dp inset and the Back/Next row at 12 dp pinned to the bottom of the window. Two
consequences, both real:

* **Nothing painted the background.** On Android the activity's window happened to be deep already, so
  the wizard looked right there and nowhere else was checked. In a desktop window or an iOS host it was
  a form floating on whatever the host painted behind it.
* **The same question had two shapes.** Both screens ask the user to type the vault password; one drew
  a centred card with its actions inside it, the other a full-width column with its actions at the
  window's edge.

`SharedPreVaultFrame` (`ui/unlock`) is the card now, with `PreVaultMetrics` naming the 380/24/12 that
used to be literals in the unlock screen: the deep background, the centring, the cap, the scroll, the
inset and the rhythm, once. Unlock passes `horizontalAlignment = CenterHorizontally` (its content is
centred); the wizard keeps its left-reading form and takes the rest. The wizard's pages stopped
insetting and scrolling themselves, because the frame they now sit in already does both.

What this changed on screen, deliberately: the wizard's step counter and Back/Next moved into the card
with the form, and the card is centred and capped at 380 dp — the arrangement the unlock screen has had
all along. What it did not change: a single word, a single gate (Back is still `step > 0 && !busy &&
!completed`, Next is still `!busy && (step < count - 1 || completed)`), or a single host.

**Guards.** `scripts/tests/test_page_frame.py`: every page draws `SharedSurfacePage`, none draws the
navigation under it, the inset and rhythm are stated once in the frame, and a page carries no body
window (`AboutContent`'s window has to sit inside `if (windowed)`, and the page asks `windowed = false`).
`scripts/tests/test_pre_vault_frame.py`: both pre-vault screens draw `SharedPreVaultFrame`, neither
paints its own background or caps its own width, the wizard's pages carry no inset or scroll of their
own, and the wizard's gate still reads as it did.

### F33 follow-up — a dialog body had no rhythm

The frame owned the title, the scroll window, the status line and the actions — but not the spacing
between the elements a dialog puts in it, because there was none to own: the body was a `Column` with
no `verticalArrangement`, so every child sat flush against the next. A page's sections are 12 dp apart
and its rows 2; a dialog's paragraph was 0 dp from the field under it. The two dialogs that noticed had
already chosen 8 dp for themselves.

`SurfaceRowMetrics.DIALOG_CONTENT_SPACING_DP = 8` is the frame's now. A dialog whose content is a
single `Column` of its own is unaffected — the spacing is between the frame's direct children — and a
dialog with several (a paragraph, then the toggle it describes) gets the gap it never had.

### F33 follow-up — the toggle row had nine implementations

The row renderer's `TOGGLE` kind was the only toggle row in the shared layer, and nine dialogs did not
use it. Each built the same thing by hand — a `Row` holding a `Checkbox` and a `Text` — and each made
its own decisions while doing it:

| | checkbox | gap | vertical padding |
| --- | --- | --- | --- |
| settings page (`SharedSurfaceRow`) | right | row-owned | `ROW_VERTICAL_PADDING_DP` |
| `AutoLockDialog` | left | 8 dp | top 8 / bottom 4 |
| `HideableDialog` | left | 8 dp | top 8 |
| `TagsDialog`, `SharedCardLayoutDialog` (8×) | left | 8 dp | 4 / 4 |
| `MultiChoiceSelectionDialog` | left | 8 dp `Spacer` | 4 |
| `EntryConfirmationDialog` | left | none | none |
| `HardwareCopyDialog`, `PreferencesExportDialog` | left | none | none |
| `LinScpExportDialog` (2×) | left | none | none |

Nothing here was a bug in any one file; that is exactly why it survived. A setting reachable from the
card-layout dialog and from a page looked like two different controls, and a guard reading any single
file had nothing to complain about — the *inconsistency is between files*.

`SharedToggleRow(label, checked, enabled, detail, onCheckedChange)` is that row, implemented by
delegating to `SharedSurfaceRow` with `kind = TOGGLE`, so there is one renderer rather than a second
one beside it: the label takes the space, the checkbox sits on the right, and a press flips it
(`onAction = { onCheckedChange(!checked) }`, so the click and the box cannot disagree). All nine surfaces
draw it; the eight hand-built rows in `SharedCardLayoutDialog` are one call each now, and the two
checkbox lists (`TagsDialog`, `LinScpChoices`) iterate rows instead of composing widgets.

**Guards.** `scripts/tests/test_toggle_row.py`: no Compose file in `ui-foundation` other than the row
renderer may contain `Checkbox(` — every toggle surface must draw `SharedToggleRow`.

## What is still inconsistent, and what each step costs (2026-11-20)

Written after F29–F32. Every row below is a place where two builds draw the same feature differently, the shared-code move that removes the difference, and what verifying it needs. Ordered by value per risk: the first three are host edits a device has to confirm; the last is Kotlin-only.

| Surface | Difference today | The shared move | Verification |
| --- | --- | --- | --- |
| ~~Settings page~~ | **closed — see "the phone's settings page is the shared page's sections first" below** | `SETTINGS_ANDROID` draws SECURITY, VAULT, HARDWARE, APPEARANCE, BACKUP_POLICY, PREFERENCES, SPECIAL; the five shared rows moved to the shared keys | contract tests + `test_vault_surface_catalogue.py`; a device confirms the sections render in that order |
| Backups page | Android draws BACKUP only (backup/restore); desktop and iOS draw BACKUP, TRANSFER, EMAIL_CLIENTS, LINKS | `BACKUPS_ANDROID` states the same four sections, `BackupActivity` adopts the rows whose handlers exist (`automaticBackup`, `backupTimestamp` are already wired in `MainActivity`), the rest stay Android-only until the flow moves | `BackupActivity` (866 lines, SAF + restore handshake) — device to verify |
| Page frame | Android starts an activity per page; desktop and iOS swap the page inside the one frame (`SharedPageNavigation`) | one vault frame on Android: the pages become overlays in `MainActivity`, the four activities retire | device only — back stack, insets, session guards |
| Count label on iOS | iOS composes the same sentence in Swift (`ComposeVaultHost.swift`) | call the Kotlin rule once `ui-model` is reachable from the framework, or move the rule into `ui-contract` with the words supplied by the host | `kotlin-native` to verify the Swift call |

### The phone's settings page is the shared page's sections first (2026-12-07)

The settings page was the last place where the *same* feature had two layouts, and the difference was
not in the frame — both builds had drawn `SharedSurfacePage` for a while. It was in the rows. Card
layout, the search fields, the storage location and the two preferences transfers were rows of the
phone's own, under keys of the phone's own (`display`, `search`, `storage`, `exportPreferences`,
`importPreferences`), in different sections: card layout under **appearance**, storage under **backup**.
Every other build drew the shared rows — `cardLayout`, `searchIncludes`, `storageLocation`, `prefsExport`,
`prefsImport` — under **vault** and **preferences**. So the two pages held the same five settings at
different heights under different headings, each internally consistent, and no guard could see it because
the inventory had a row for each build rather than one row for the feature.

What changed:

* `VaultSurfaceCatalogue` gives those five rows `MOBILE` (Android and iOS) instead of iOS alone, and the
  phone's five duplicates are deleted from the inventory.
* `SETTINGS_ANDROID` draws the shared sections in the shared order — security, vault, hardware — then the
  phone's own appearance and backup-policy sections, then preferences, then special. The shared five keep
  their relative order on both builds, which is what `thePhoneDrawsTheSharedSectionsInTheSharedOrder`
  asserts.
* `SettingsActivity`'s items and its dispatch answer the shared keys, and `AndroidSectionTitles` gained
  the two headings the phone did not have (`Vault`, `Preferences`; new base-catalogue names, translated
  like the rest of the roster).

Three shared rows are still not on the phone, and each is a fact about the build rather than an omission:
`CHANGE_PASSWORD` (the phone changes it from its Authentication dialog, which is one row), `HIDE_ISSUER`
(the switch lives inside the card-layout dialog, so a row would open the same window twice) and `ABOUT`
(the phone draws About as a page *over* the vault from the vault screen's top bar, and `SettingsActivity`
is a separate activity with no route into that frame). `test_vault_surface_catalogue.py` holds the gap
table to those three and fails on a fourth — it compares the desktop's thirteen settings rows, through
`VaultSurfaceCatalogue.FEATURES`, to the phone's page, and reads every gap's reason.

Nothing about the phone's own sections changed: appearance, backup policy and special keep every row
they had, which is the "as many features as possible" half of the same move.

**Closed since the table was written:** the second composition root. Both vault screens fill
`SharedVaultScreenRoot` and neither decides which header regions exist (F8 above) — the Kotlin part
needed no device, and what an iPhone build would add is only confirmation that the two flags it sets
render as the sheet it drew before.

Nothing here is blocked on a decision — the ordering is the decision. Of the two device rows, the backups page landed in a previous slice and the settings page landed in the one above; the page frame — one activity per page on Android versus one frame that swaps pages elsewhere — is the last place where the *same* feature still has two layouts, and it is the one that cannot be verified without a device.

### The phone's settings rows the other builds do not state (2026-11-20)

The slice above moved five features from the phone's own keys onto the shared ones. The reverse
direction was left as an assumption: the phone states about two dozen settings rows alone, which read
as "the desktop and the iPhone lack these features". `docs/settings-feature-parity-2026-11-20.md`
measures that instead, row by row, and the assumption does not survive:

* fifteen of the twenty-four rows are capabilities the other builds already have, drawn **inside a
  shared dialog** — the card display holds the tap actions, the reveal timeout, minimize-on-copy,
  focus-search-on-start and hide-global-timeout; the tag filter cycles the tag rule; the shared
  automatic-backup dialog holds the folder, the password source and the retained count;
* seven are platform surfaces no other build can have (app locale, theme and "black in auto mode",
  screen-capture and app-switcher policy, input protection, the panic responder, the encrypted-backup
  broadcast, KeyStore reset, special features);
* one row is genuinely two keys for one feature — the phone's `biometricUnlock` and the iPhone's
  `biometric` — with two different flows, so settling it is a product decision rather than a rename;
* one row is left undecided on purpose (`backupFiles`, whose two checkboxes another build splits
  differently).

So there is no wholesale lift to do, and building one would have added fourteen duplicate entry points
for settings the other builds already offer — the thing `noPageDrawsOneFeatureUnderTwoKeys` is there to
prevent. `scripts/tests/test_settings_feature_parity.py` keeps the table honest: every Android-only
SETTINGS row is in it, the table states no other row, each verdict is one of the four the document
defines, and every file and line it cites still exists.
