# Changelog

This is a chronological change record. Older entries describe their own revisions,
not current build instructions or feature status. Current build instructions and
feature status are maintained in the project documentation.

#### Unreleased

- **Change: vertical padding is half of what it was, so screens waste less height; horizontal
  insets are untouched.** Every all-sided `padding(...)` in the shared Compose UI became
  `padding(horizontal = X, vertical = X/2)` with the vertical half named beside the old constant
  (`PreVaultMetrics.CARD_VERTICAL_PADDING_DP`, `SurfaceRowMetrics.DIALOG_INSET_VERTICAL_DP` /
  `DIALOG_CARD_VERTICAL_PADDING_DP`, `PAGE_INSET_VERTICAL_DP`, `ScannerOverlayMetrics.INSET_VERTICAL_DP`),
  and every vertical-only number was halved in place: the pre-vault card (24 → 12 vertical, spacing
  12 → 6), the page frame (inset 16 → 8 vertical, spacing 12 → 6, section/title/row spacing 12/4/2 →
  6/2/1, row/info/field vertical 4/2/2 → 2/1/1, dialog content spacing 8 → 4), dialogs (inset 24 → 12
  vertical, card 20 → 10 vertical, action button 6 → 3 vertical, About rows 6 → 3, tab row 8 → 4,
  paragraph 6 → 3, group and library 4 → 2), the vault list (top 4 → 2, bottom 24 → 12, spacing 8 →
  4), the filter header (vertical padding and item spacing 10 → 5), the top bar and entry card
  defaults (12 → 6), the scanner overlay (top 12 → 6, inset 8 → 4 vertical), the feedback banner
  (32 → 16 and 10 → 5 vertical), and the card's `cardVerticalPaddingDp` (8/12 → 4/6). Widths, sizes,
  radii, the 1 dp border, the 3 dp progress bar, the 240 dp picker window, the 400/480/380 dp dialog
  and card caps and the 72 dp scanner control height are unchanged, as is every horizontal inset.
  The four layout profiles' `verticalPaddingDp` (`ForestLayout.kt`: 24/20/16/12 → 12/10/8/6) halved
  with them. The guards that pinned the old numbers — `test_pre_vault_frame.py`, `test_page_frame.py`,
  `test_shared_surface_rows.py`, `test_shared_vault_page.py`, `test_shared_dialog_frame.py`, the
  sandbox drift check in `scripts/kotlin-sandbox/Checks.kt` and `VaultAppearanceTest.kt` — pin the
  new ones.

- **Change: the shared type scale is two sizes — 22 sp for the code and the title, 16 sp for
  everything else.** `shared/theme/forest.json`'s `typeSp` now reads `code` 22 (was 26), `title` 22
  (was 20), and `section`, `navAction`, `body`, `tab`, `previousCode`, `subtitle`, `mono` and
  `label` all 16 (were 16 for the first two and 14/14/14/13/13/13 for the rest).
  `scripts/generate-theme.py` regenerated `ForestTypeScale.kt`, so every named style in
  `ForestType` — code, previous code, title, section heading, body copy, tabs, subtitle, tabular
  digits and small-print labels — reads the new numbers on Android, desktop and iOS alike; no
  component was edited, because every style already names the generated scale. The sandbox drift
  guard in `scripts/kotlin-sandbox/Checks.kt` ("every Material element reads the one palette, type
  scale and corner scale") pinned the old 20/16/14/13 and now pins 22/16 (with 22 for `code`).
  `scripts/generate-theme.py --check` is clean and the theme guards
  (`test_shared_theme_consistency.py`, `test_android_dark_forest_theme.py`,
  `test_card_display_defaults.py`) pass. The vault card's separate user-chosen label size
  (`PortableCardDisplayDefaults.labelSizeSp`, default 18 sp, offered 14–24 sp) is a setting, not
  part of the theme scale, and is unchanged.

- **Change: the vault header is one line, the add menu stops repeating the tools menu, and the app
  switcher keeps its preview.** Three complaints with one cause — the header had grown a second row of
  text buttons, and one of those buttons offered the same actions as another. `SharedVaultScreenContent`
  now draws `title … [Lock] [+] [⋮]` on the title's own row: the `+` and the `⋮` are
  `SharedVaultHeaderIconAction`s with a `SharedVaultHeaderGlyph` (drawn on a `Canvas`, because Inter
  carries neither character and a fallback font would have made the same button look different on each
  build), each described for a screen reader by the words the catalogue already carried
  (`addEntryDescription`, `toolsDescription`) and each washing on hover like every other click target.
  `SharedVaultToolsBar` — the horizontally scrolling band under the search field — is deleted, with the
  `tools` slot of `SharedVaultScreenRoot`/`SharedVaultPage` and the `hasTools`/`showTools` policy that
  gated it; the open state lives in the screen, and the overflow opens the same
  `SharedVaultToolsDialog` the band used to open, closing it before dispatching so a native picker never
  opens behind an open menu. A host that supplies no catalogue still gets its fallback rows in the
  overflow's place, and the overflow is drawn only when a group has items.

  The duplicate itself: the global Add action was *QR-first* for OTP categories — `openAddEntry` routed
  them through `EntryEditorRouting.qrImportForAdd` to the camera/file importer, which is also a row of
  the tools menu's Imports group, so the same import appeared twice and the ordinary form was reachable
  only from the other tab. `qrImportForAdd` is gone: add always opens the category's creation form on
  all three hosts (Android `openAddEntry`, the desktop's `addEntry` closure, the iPhone's `case "add"`), and
  `otpauth://` links are imported from the tools menu only. The editor's own "Import otpauth:// link"
  switch is deleted with it — `onSwitchToUriImport` from `EntryEditorSurface` (manual, email and
  password), `SharedEntryEditorDialog`, the three shared dialogs, the JVM adapters, `VaultView`'s
  `onOpenUriImport`, the portable `switchToUriImport` route, the `R.string` face and the wording field —
  because it was a third path to the same row, this one reachable mid-form. The editors keep their
  manual/password/email switches, which lead to forms rather than to imports.

  The third: Android's single `FLAG_SECURE` covers screenshots and the recents thumbnail alike, and the
  "Hide in the app switcher" setting opted into blanking the second — which hid the app in the one place
  people switch back to it from. The setting is removed end to end (`BooleanSetting`,
  `BooleanSettingsKind.SCREEN_PRIVACY`, `BooleanSettingsText`, `StoredSetting`, the Android preference
  key and its seeded default, `Settings.getHideInAppSwitcher`, the shared and desktop storage faces,
  `PreferencesExport`'s two catalog entries and the `pref_`/`ui_` keys), `ScreenshotPolicy` keeps only
  the foreground rule, and `Tools.applyAppSwitcherPolicy(window)` releases the flag for every pause with
  no parameters to disagree about. "Allow screenshots" survives untouched as the opt-in that makes the
  window capturable, and the scanner still forces the flag in both phases. A preference a previous build
  wrote is simply inert. Guards: `scripts/tests/test_app_switcher_setting.py` was rewritten around the
  removal, `test_vault_header_actions.py` is new (header order, drawn glyphs, add-is-a-form on the three
  hosts, imports only in the catalogue, no tools band anywhere), and the entries that asserted the old
  band, the editor switch and the retired route were rewritten. Kotlin was type-checked here with the
  sandbox's pinned toolchain — `run.sh`, `compile-ui.sh` and a Compose-compiler front-end pass over
  `ui-foundation`'s commonMain, which is what caught a palette read inside the glyph's draw lambda that
  the stub type-check cannot see; Gradle's Android build, lint and the device tests remain CI's.

- **Fix: a failed biometric unlock keeps the app open, and the desktop offers the option at all.** Two
  reports, one missing decision. On the phone a refused, cancelled or locked-out fingerprint could
  still cost the app: the unlock page itself stayed, but the optional *enrollment* prompt beside it
  did not — `PasswordBiometricEnrollment.cancel()`, called from `onStop`, Back and lock, wiped a key
  whose password had already opened the vault, so the page finished without a result and the frame
  replaced the window with "Authentication failed. Closing OfflineOTP." On the desktop nothing closed,
  but the platform method was reported as a *hardware key* failure — a refused Windows Hello prompt
  told the person to check a FIDO PIN — and the lock page drew no quick-unlock button and no way to
  turn one on: the only enrollment lived in a settings page behind the vault, so someone standing at
  the door found no biometric option at all. Both are the same mistake in different places: each host
  decided a shared question for itself. `QuickUnlockPolicy` (`:ui-contract`) now answers it. Its six
  outcomes (`UNAVAILABLE`, `NOT_ENROLLED`, `CANCELLED`, `LOCKED_OUT`, `FAILED`, `MISSING`) are what
  each host maps its own type onto — Android's `BiometricError.quickUnlock`, the iPhone's
  `BiometricKeyError.quickUnlock`, the desktop's `platformQuickUnlockFailure` — and its two answers are
  values: `fate` asks `UnlockRetryPolicy` and is `STAY` for every one of them (a prompt that failed is
  an attempt, never a verdict), and `offer` keeps the button after a cancel, a lockout or a refusal
  while withdrawing it when the device cannot answer or the key is gone (the two cases where the phone
  also deletes the stale key). The five sentences moved into `VaultFailureStrings`, so the desktop says
  what the phones say instead of naming a FIDO PIN, and the phones read the value while their translated
  `R.string` faces stay faces of it. The frame has its half too: `UnlockPageExit`/`UnlockFrameFate` and
  `UnlockRetryPolicy.frameFate` decide what happens when the unlock page ends without a key, and
  `MainActivity` obeys — a page that merely went away (`UNFINISHED`), which is every system finish and
  every prompt that outlived its page, brings the password page back through `requireAuthentication`
  instead of the terminal screen, while only a deliberate leave (`EXTRA_AUTH_DELIBERATE_EXIT`) and an
  acknowledged dead end (`EXTRA_AUTH_DEAD_END`) end the app. `PasswordBiometricEnrollment` gained
  `keepVerifiedKey`, which the unlock page sets: a cancelled enrollment now hands the verified key back
  — and withholds it only when the session it belongs to is gone — so Back on the optional prompt
  cancels the enrollment rather than the unlock. The desktop also gained the phones' opt-in: when the OS
  offers a method and nothing is filed yet, the lock page shows the same `BiometricEnrollmentOption`
  beside the password field (through `StartupSurface.Unlock.withCredentialOptions`, so the JVM
  projection stays a value), and the ticked request runs the platform enrollment one composition after
  the password opens the vault — never on the tap, the rule both phones already follow. `QuickUnlockPolicyTest`
  and new cases in `UnlockRetryPolicyTest` (`:ui-contract` commonTest, run by the Kotlin sandbox) hold
  the table for every target; `scripts/tests/test_quick_unlock_policy.py` holds the three hosts' use of
  it, `test_unlock_retry.py` holds the frame's new branch and the enrollment that can no longer throw a
  password away, and `test_biometric_wording_parity.py` was rewritten around the sentences the catalogue
  now owns. Not run: Gradle, a device, an emulator or a sensor — the unlock changes are source- and guard-
  verified only, and a device run of a cancelled prompt on each build is the remaining check.

- **Fix: a dragged entry no longer takes the list with it at speed.** Dragging a row one place and
  letting go could leave the vault scrolling through the whole list by itself, faster and faster.
  The auto-scroll was a *hop*, not a *speed*: `sharedVaultViewportScroll` returned a fixed step of
  up to ten pixels that the drag loop applied every sixteen milliseconds — 625 px/s, seven or eight
  rows a second on a desktop — and it decided from the pointer's position alone, so the moment a
  drag ended inside one of the two 56 px edge zones the list bolted. Most one-row drags end exactly
  there: an edge zone is shorter than a card, so moving a row up or down one place parks the pointer
  in one. A long press on the first card lands there to begin with, so the list could already be
  moving before the drag had started at all. Nothing stopped it at the ends of the list either,
  where the held row could no longer swap and the viewport scrolled away under a card that stayed
  put. The scroll is now a speed, and the geometry is one function shorter: `sharedVaultViewportPull`
  says how hard the pointer asks (still a ramp, ±1 at the very edge), and
  `sharedVaultViewportScroll` turns that ask into pixels using the time that really passed since the
  previous step, so 60 Hz, 120 Hz and a desktop window drawing at its own rate travel the same
  distance per second and a stalled frame cannot spend more than `maxStepMs`. The ceiling is a
  walking pace — 1.2 card heights a second, measured against the lifted card's own height, so a
  tall card and a short one read the same — and that number is the second report: the first cut's
  2.5 was reached half a second into a gesture and was still a scroll rather than a carry, so a
  drag that had moved a row one place kept going with it. Four pauses finish the job: nothing moves
  before the pointer has both moved *and* then rested in the zone for 200 ms, the speed eases in
  over the next 300 ms, nothing moves for 140 ms after a swap lands, and a swap clears the rest as
  well (`VaultDragScrollClock.swapped`), so the next row has to earn the dwell and the ease again
  instead of being carried on at the speed the gesture had already reached. That last pause is what
  turns a stream of travel into one card at a time. `VaultDragScrollClock` keeps that dwell and
  that settle (a drag that has not swapped anything has nothing to settle), and the loop stops
  scrolling as soon as the held row has nowhere further to go. `SharedFrameRulesTest` pins the
  ramp, the time budget, the walking pace, the dwell, the ease, the settle window and the rest a
  swap clears, and the same expectations are mirrored in the Kotlin sandbox's `Checks.kt`.

- **Shared: one manual-move rule for every client.** The desktop-only "could not move the entry"
  was not in the engine, the list or the commit path: all three were shared and correct. It lived in
  `DesktopEntryMove`, the one adapter that decided a move for itself. The iPhone decided the same
  thing again in `VaultStore`/`SharedEntryListAdapter` and the Android controller a third time in
  `AndroidVaultController.onItemMove`, and the frame drew its arrows from a fourth expression
  (`EntryListPresentation.canDrag()`). Three implementations of one rule disagree at the edges, and
  a disagreement can only ever be seen on the device someone is holding — which is how a
  desktop-only refusal survived with everything under it behaving correctly. The decision now lives
  once, in `:shared-domain`'s `EntryMovePolicy` (`EntryManualMove.kt`): it states the preconditions
  in one place — the selection may reorder at all (no query), the rows on screen are exactly the
  slice the selection shows of the vault's own order, the press names a row that is still shown,
  there is a row that way, and the neighbour the press was drawn with is still that row — and
  answers `Swap(fromDisplayed, toDisplayed, fromSource, toSource)` or
  `Refused(FILTERED | EDGE | MISSING | STALE_VIEW | POSITION_CHANGED)`. A host keeps only what is
  genuinely its own: which row instances it drew (`DesktopEntryMove`'s identity frame), how it
  persists the swap (desktop's leased commit and readback, Android's `swapEntries` + save, the
  iPhone's `commit`), and what it says when the write fails. The arrows a host draws are the same
  predicate (`EntryMovePolicy.canMove`, now read by `VaultProjection`), so an arrow a client offers
  is a move every client accepts. The shared rule has no host type in it and no second copy of the
  gate: `scripts/tests/test_entry_move_is_shared.py` fails if the desktop adapter, the Android
  controller or the frame grows one back, and `EntryMovePolicyTest` (in the shared JVM lane, which
  now *executes* the shared module's own tests instead of only compiling them) pins every refusal
  reason and asserts that the iPhone's destination-permutation shape and the two-position swap are
  the same rule. The iPhone still reaches the policy through Swift; moving `VaultStore.moveDisplayed`
  onto `EntryMovePolicy` itself is the remaining slice and needs a macOS build to verify.

- **Fix: the note form labels its two fields Name and Subtitle.** A note is not an OTP account,
  but its form is the shared manual entry form, so it drew "Issuer" and "Account" over the two
  stored fields it writes. `SharedManualEntryStrings` gains `nameField` ("Name") and
  `subtitleField` ("Subtitle"), and `SharedManualEntryDialog` picks them when the draft's kind is
  `NOTE`; every other kind keeps the issuer/account labels. Nothing stored moves: a note's name is
  still the entry's issuer and its subtitle still the label, so search, copy, export, the card and
  the other clients read the same entry, and existing notes open with their values in the two rows.
  `scripts/tests/test_manual_entry_strings.py` pins the wording and that the dialog swaps only the
  labels, not the fields.

- **Fix: a press on a row that outlived its frame is re-planned instead of refused.** Moving an
  entry reported "Could not move the entry. Its position or filter changed, or the vault could not
  be saved." whenever the frame the press was rendered from no longer matched the vault — a press
  that arrives before the next frame (a second press on the arrow, a fast drag) was refused
  outright even though the row it names is still there. `DesktopEntryMove` now reports *why* a
  press did not move a row (`Outcome.MOVED`, `POSITION_CHANGED`, `NOT_ALLOWED`, `NOT_SAVED`), binds
  the row a gesture is carrying when the host rebuilds its frame (`bind(cards, pressed)`), and the
  host re-plans the same swap against the live rows once before calling the press stale — the row
  is named by its stable list id, so the re-plan can only swap the row the user pressed with the
  neighbour it has now. The one refusal that is not about the list moving — the write itself — is
  now worded as one (`MOVE_NOT_SAVED`: the order is unchanged, check that the vault file can be
  written), so a save failure no longer reads as a stale position. `DesktopEntryMoveHostTest`
  covers the re-plan against the host's own presenter and filter, and `DesktopEntryMoveKindsTest`
  moves TOTP, note, email, SSH-key, password, mOTP and HOTP rows through a real vault file and
  reopens it to check the order persisted.

- **The iPhone's move path is Kotlin, not Swift.** The iPhone was the last client deciding a move
  for itself: `VaultStore.moveDisplayed` asked `SharedEntryListAdapter.reorderedIndices` for a
  destination permutation computed in Swift, and `VaultStore.canReorder` asked a Swift gate in
  `OfflineOTPKit` (`EntryListQuery.canReorder`). Both are gone. `EntryMovePolicy` gains `answer(...)`
  — `plan` flattened to `moved` plus the two vault positions, because a Kotlin sealed interface
  reaches Swift only as a protocol — and `SharedEntryListAdapter` now just marshals the ids and
  kinds the vault already has into `EntryMovePolicy.shared.answer(...)`/`canMove(...)`. The store
  applies the swap it is given (`proposed.swapAt(fromSource, toSource)`) and saves; the arrows it
  offers come from `canMove`, the same predicate a press is decided by. No reorder rule is left in
  the shipped Swift library, and the Swift comparison the tests still need lives in the test
  target as `EntryListQuery.canReorderOracle`, where nothing shipped can call it.
  `EntryMovePolicyTest` asserts the flat answer and the sealed decision agree for every request,
  `SharedEntryListAdapterTests` reads the answers Kotlin gives on an interleaved vault, and
  `scripts/tests/test_entry_move_is_shared.py` fails if a reorder rule reappears in
  `ios/App/Sources` or `ios/Sources`.

- **Fix: the desktop screen-region selector draws its rectangle again.** "Capture QR screen
  region…" opened a selector that re-fitted *and* re-dimmed the whole snapshot inside every
  `paint`, so a single frame cost seconds on a large or remote desktop: the window arrived as a
  rolling grey band, the "Drag around the QR code…" instructions only landed once the snapshot had
  finished blitting, and the rectangle could never keep up with the pointer — reported as "no
  rectangle gets created, then the feature crashes" with the grey partially disappearing on each
  drag. Compositing now happens once, when the overlay opens:
  `ScreenRegionOverlay` (`:desktop`'s `qr` package, plain Java2D and covered headlessly by
  `ScreenRegionOverlayTest`) fits the snapshot into two accelerated layers — clear and dimmed — and
  every paint is a 1:1 blit inside the repaint clip, with a drag repainting only the union of the
  old and the new rectangle (`dirtyArea`) and the size readout kept inside the rectangle so it
  needs no area of its own. The host puts its instructions on screen in the first, cheap paint, the
  snapshot at 1:1 in the second (a whole-screen blit is the next thing the event thread has to do,
  so the words are readable before it), builds the fitted layers on a daemon thread, and — if they
  cannot be built (a
  surface too large to allocate) — keeps the rectangle, the instructions and the capture itself,
  which crops the snapshot the session owns rather than the display layers. The rectangle is a 2 px
  white outline over the cleared selection, a paint that throws is contained instead of leaving the
  window half drawn, and the same mouse and key handlers are now attached to the frame as to its
  canvas, so a platform that hands the press to the heavyweight window still draws the rectangle.
  Only the primary button starts a drag, and a right click cancels — an undecorated full-screen
  window has no close button, so the mouse needs a way out that does not depend on key focus.
  `scripts/tests/test_desktop_screen_region_selector.py` pins the ordering and the repaint rule;
  the desktop suite is 484 tests — 481 passed, 3 skipped, seven of them the new
  `ScreenRegionOverlayTest` — and the guard suite is 2276 checks.

- **Fix: a category-filtered add opens that category's own form.** The shared manual entry
  dialog drew its full add-by-type menu (TOTP/HOTP/mOTP/Steam/Note/SSH key) on every creation,
  so pressing add with, say, the Notes filter selected still landed on the legacy OTP-type
  menu. The menu is now gated on the dialog being opened for an OTP kind — the OTP filter's
  manual route and the manual-editor mode switch, whose defaults seed an OTP kind — while a
  Notes or SSH-key add opens that category's own form directly (`initial.kind in
  PORTABLE_OTP_KINDS` guards the creation menu, as the editing branch already did). The
  switch-to-password/email/URI-import rows stay on every creation form, and the editing
  behavior is unchanged. `test_compose_ui_module` pins the two-sided gate.

- **Fix: drag-to-reorder no longer races.** Two shared changes calm the long-press reorder that
  every build draws. The edge auto-scroll (`sharedVaultViewportScroll`) ramps linearly from zero
  at the edge boundary to a full step (now 10px, down from a constant 12px every tick) at the
  viewport's very edge, so a finger resting just inside the zone scrolls gently instead of
  bolting at 750px/s. Swap timing follows the lifted card's centre
  (`heldCenterY()` feeds `portableEntryDragDirection`) instead of the raw finger: a swap commits
  when the card arrives at the neighbour — the same travel for a top-grab and a bottom-grab —
  instead of swapping up to half a row early or late depending on where the card was grabbed.
  `SharedFrameRulesTest` and the sandbox `Checks` block pin the ramp; the drag-geometry contract
  tests are unchanged.

- **Build: the Apple-runner test jobs are deleted; the iOS and macOS builds stay.** Following
  the trigger removal below, `ios.yml` lost its `simulator-tests` and `swift-package-tests`
  jobs and the `run-tests` dispatch input — the workflow is the unsigned device build alone —
  and its helper scripts went with it (`scripts/ios/select-simulator.py`,
  `scripts/ios/report-test-failures.py` and the two guard files that pinned them). The XCTest
  and Swift package suites themselves remain in `ios/App/Tests` and `ios/Tests` for hand runs
  on a Mac, which `ios/README.md` now states plainly; CI runs no test that uses a macOS/iOS
  runner, and the device build job's steps, caches, diagnostics and artifact uploads are
  unchanged. `test_android_sdk_packages` now counts one `ios.yml` job and
  `test_ios_framework_cache` pins the workflow to the device slice only.

- **Build: pull requests no longer run the macOS lanes.** `macos.yml` and `ios.yml` lost their
  path-filtered `pull_request` triggers and are dispatch-only now. Every PR already validates the
  shared desktop code on the Debian and Windows runners and the Android code on the emulator
  matrix, while the Apple jobs each spent a macOS runner — the same allocation the earlier
  iOS validation workflow was deleted for spending without buying merge-time signal. The iOS
  `simulator-tests`/`swift-package-tests` jobs keep their opt-in path through the `run-tests`
  dispatch input, so their `if` shrank to `inputs['run-tests'] == true`, and the `build` job is
  unchanged. The policy guards were rewritten for the new shape (`test_no_github_automation`
  now asserts the Apple lanes carry no `pull_request`/`push` trigger while the other three keep
  theirs, `test_ios_simulator_selection` asserts the trigger and the opt-in `if`), and the
  README CI paragraph, the `docs/appendix/chunk1-inventory.md` workflow rows and the
  `docs/shared-codebase-restoration.md` iOS sentence say dispatch-only.

- **Build: the compatibility layers nothing needed are gone.** The app is unreleased and its floor
  is `minSdk = 28`, so the machinery that serves older platforms was dead weight. Removed:
  `androidx.lifecycle:lifecycle-common-java8` (empty since lifecycle 2.6.0, and the defaults it
  existed for live in `lifecycle-common`); core library desugaring (`desugar_jdk_libs` with
  `coreLibraryDesugaringEnabled`) — `java.time`, `java.util.function`/`Optional`/`stream` and
  `java.util.Base64` are platform classes at API 28 and the app imports nothing newer, so it was
  packaging a second copy; `buildFeatures { dataBinding = true }`; the sub-API-21
  `vectorDrawables.useSupportLibrary` loader; and `android.nonTransitiveRClass=false`. Two artifacts
  the app declared but never imported went with them (`com.yubico.yubikit:oath`, `:fido` —
  `:jvm-adapters` exports both as `api`), and `:ui-foundation`'s `jvmHostMain` stopped restating three
  Compose artifacts its `commonMain` declares along with `kotlinx-coroutines-core`, whose `delay` is
  called in `commonMain`.

  `java-library` now appears only where an `api` surface exists (`:jvm-adapters`); `:desktop`
  declares every dependency as `implementation`, and `:desktop-compose` is the `application` module,
  so neither publishes an `api` anything consumes. `org.json` is declared once, in `:jvm-adapters`,
  whose `api` edge is how `:app`'s tests reach it. The root `com.android.support` exclusion is gone
  (nothing asks for those artifacts), the manifest's `tools:ignore="GoogleAppIndexingWarning"` with
  it (nothing declares an App Indexing integration), release signing asks for v2/v3/v4 and no v1
  (the JAR scheme is what API <= 23 verifies, and AGP derives it from `minSdk` anyway), and
  `:desktop`'s `run`/`packageDesktop` aliases are gone — the launch tasks live on `:desktop-compose`.

  `gradle.properties` no longer sets `android.useAndroidX`: AGP 9.0 flipped that default to true, so
  the line restated an AGP 8 fact, and the property's only remaining function is the opt-out AGP 10
  deletes. The instrumented runner stays explicit — it is what CI's emulator lane executes.
  `test_agp9_migration` rejects the AGP 8 default-pinning flags by name behind an AGP-version
  assertion, `test_dependency_hygiene` pins the removals and checks every declared artifact is
  imported, `test_app_security_invariants` pins the signing schemes, and the desktop guards assert
  the split shape (the engine has no launcher; the host is the only application).

- **Scanning a QR code: the camera screen no longer crashes on launch (Android 15+).**
  `SecureCaptureActivity` asked the *window* for its system-bar insets controller before it had
  any content, and `Window.getInsetsController()` dereferences the decor view
  (`PhoneWindow.getInsetsController()` -> `DecorView.getWindowInsetsController()`); the decor does
  not exist until `setContentView` installs it, so the call threw `NullPointerException` inside
  `onCreate` and the scanner died before the preview ever appeared. The activity now sets its
  content first and asks the decor view's own controller, which the platform documents to return
  null rather than throw when the view is not attached, and re-applies the hiding from
  `onWindowFocusChanged` — the point at which the decor is attached, and where the bars come back
  after a permission dialog or the notification shade. The Kotlin sandbox models the pre-content
  window call the way the platform behaves (it throws) so a host cannot quietly go back to it; the
  scanner contract check drives a focus regain, and `test_scanner_surface_ownership` pins the call,
  the ordering and the single place that re-hides.

- **Desktop settings: three security rows stop pretending to protect (convergence chunk C20).**
  "Panic trigger actions", "Screen privacy" and "Input protection" drew enabled on the desktop,
  accepted a save and were applied by nothing: the values went to the preferences store and no
  desktop code read them, so a switch that said "block screenshots" or "wipe accounts on panic"
  changed no behaviour. The phone applies every one of them (the Guardian Project trigger
  receiver, `FLAG_SECURE` window flags, accessibility/autofill exclusion). The three rows are now
  stated unavailable on the desktop — drawn disabled and left out of the tools menu — with the
  platform reason recorded in `docs/ui-convergence-plan.md`. Nothing is deleted: the stored values,
  the export catalog and a desktop-to-desktop move still carry the keys, so an import written by
  the phone or an earlier build survives. The facets the desktop does enforce keep their own
  controls: lock-on-background stays in the auto-lock row, as do minimize-on-copy and
  focus-search-on-start. A guard pins the row list to the plan so neither can change alone.

- **Desktop backups page: the QR rows work.** "Scan an otpauth:// QR code…" and the QR-image row
  drew enabled on the desktop backups page but invoked callbacks no JVM host had wired, so
  tapping either did nothing. Both now open the one import dialog with the source already
  chosen — the camera form up, or the image picker open — as the phone's rows already did.
  The JVM tools menu is unchanged: there the entries still fold into the import dialog.

- **Unlock screen: one password label, one hint, one meaning per button (convergence chunk C15).**
  The shared field said "Vault password" — a sentence in no locale's translation — while the
  phone's field said the translated "Password"; every host now resolves the phone's word. The
  lock screen shows the vault folder path on Android and the desktop too, as the iPhone already
  did. The ambiguous hardware slot is deleted: it meant the security-key dialog on the phone
  and desktop but the biometric prompt on the iPhone. Every host now uses the biometric slot
  for the platform biometric and the security-key slot for the key dialog, labelled with the
  phone's sentence. The iPhone's lock and first-run screens gained the phone's "Enable
  Biometric Unlock" checkbox, enroling only after the password that opened the vault (the
  store re-verifies it before saving the key, as on Android).

- **Dialogs: Escape closes the top one on the desktop too (convergence chunk C13).**
  `SharedDialogFrame` now takes focus like the secondary pages do and answers Escape with its
  own dismiss, consuming the key. In-window desktop dialogs previously let Escape fall through
  to whatever page sat behind them.

- **Auto-lock: the re-lock label is the phone's sentence everywhere (convergence chunk C16).**
  The portable preference face said "Lock immediately when backgrounded"; it now defaults to
  "Lock immediately when app is backgrounded or minimized" — the sentence the phone and the
  JVM dialog already used — and resolves it from the shared catalogue.

- **Removed: support for older formats and unused modes, on every build.** The app has one vault
  format, the password-protected container with Argon2id. Gone are the Android KeyStore, PIN,
  device-credential and unencrypted modes, the KeyStore reset, the PBKDF2 vault format with its
  migration screens, the backup broadcasts, the Android system-backup agent, the special-features page
  and its version-tap, and the SSHBoss INI, bundle and separate-key import paths. **A vault still in an older
  format can no longer be opened.** andOTP 0.6.3+ and FairEmail backups can still be imported.

- **Removed: duplicate and unreachable code.** The Android vault screen, the desktop editor and the
  iPhone store each kept a second path for saving, copying or adding an entry that nothing called.
  Android and the desktop also had their own copy of the rules for email and password entries: building
  and editing them, FairEmail backups and browser CSV files. They now use the same shared code as the
  iPhone. The same goes for the vault document: one reader and one writer now serve every build, and the
  manual entry form is assembled by the code the iPhone already used.

- **Manual entries follow the iPhone's rules on every build.** An mOTP secret must be hexadecimal. An
  SSH password with a line break is refused; the iPhone stored one, and Android and the desktop then
  could not open that vault.

- **Cards are revealed and hidden the same way on every build.** Whether a card is open is saved with
  the entry, and one shared clock applies the reveal timeout. On Android that setting did nothing. A
  hidden card shows its name, account, icon and a masked code; its countdown, PIN hint and values wait
  until it is revealed, and **nothing can be copied from it**. A new, scanned or imported entry starts
  revealed. An open editor keeps its card revealed. The timeout is off until the user picks one
  (Android's default was 30 seconds) and is set in the card layout form on every build. Revealing,
  hiding or copying no longer starts an automatic backup.

- **Removed: unused code for promoting the vault copy from before a password change.** No build ever
  offered it. The copy itself is still written as `secrets.dat.bck` and opens with the old password.

- **Thunderbird export offers email entries only, on every build.** Android and the desktop also
  offered website passwords that had an address, and the iPhone those with a mail address.

- **Desktop: a backup folder chosen before automatic backup was set up is remembered.** It was saved
  but never read, so it was lost on restart.

- **UI: the chosen appearance paints the whole screen on every build.** Light and Black changed only
  some controls; cards, dialogs and pages stayed dark green, and so did the Android system bars and the
  iPhone status bar. All of them now follow the choice. An install that never chose is dark on every
  build instead of following the system on some; "Follow system" is still there to pick.

- **UI: dialogs use the same words on every build.** About two dozen dialogs were translated on Android
  and English on the desktop and the iPhone. All builds now take their words from the Android
  translations. The first-run wizard, the Thunderbird import and the appearance dialog also had
  different English on different builds, and now have one. The Arabic About page and the Brazilian
  Portuguese welcome page no longer show `<b>` as text.

- **iPhone: the screen starts below the clock.** The top bar was drawn under the status bar and the
  notch.

- **CI: the iOS jobs link only the framework slice they need.** The device build linked a
  simulator slice it never packages, and the simulator-tests job relinked both slices from
  scratch on every run with no toolchain cache — together most of the iOS workflow's
  minutes. Each job now links and caches only its own slice (device-only for the unsigned
  IPA, simulator-only for the tests, the latter also gaining the Kotlin/Native cache),
  and the framework cache key no longer changes when unrelated modules' build files do.

- **UI: a closed first-run wizard draws nothing.** Closing it left its page and buttons on screen,
  ignoring every press. Only a screen being torn down closes it.

- **Tests: stale or unrunnable emulator tests.** A cancelled unlock has shown the shared failure
  page since 2026-12-12, where the test still expected the screen to close. Since 2026-12-14 a
  Google Authenticator import skips a second account from the same issuer unless additional
  accounts are allowed; the test's two accounts share an issuer and now allow it. The portable
  vault protocol test read a JSON null with `optString`, which Android answers with the word
  "null". The backup probe provider runs in the test package's own process, which has no Kotlin
  library, so it is now Java.

- **CI: failing emulator and simulator tests are named in the run's annotations.** The Android
  `compose-validation` jobs and the iOS `simulator-tests` job ended with only an exit code. They
  now publish the failing tests and the first errors, which can be read without the job log or
  the artifacts.

- **UI: the iPhone's settings page is the shared one.** It drew its own list under its own
  headings; it is now built by `SettingsOverviewProjection`, so it has the same rows in the same
  order under the same headings as Android and the desktop. Reveal timeout and the single and
  double tap gestures open the card display form, where the iPhone already edits them. Rows the
  iPhone cannot act on yet (authentication, encryption, panic actions, screen and input
  protection, vault behaviour, the backup options, language, special features and KeyStore reset)
  are drawn disabled, and the tools menu offers the same entries as before. The iPhone now uses the
  desktop's translated row words, and translated locales gain "Card layout", "Search behavior",
  "Hide issuer" and "About" on both. Verified here: the guard suite, `run.sh`,
  `compile-jvm-adapters.sh` (847/847), `compile-ui.sh` and `compile-desktop.sh`. Not run: Gradle,
  Xcode; the Swift host change is compiled only by CI.

- **UI: a busy settings or backups page shows Back as unavailable.** The rows were disabled while
  the page worked but Back still looked and reported as enabled, although the phone ignored the
  tap. The emulator suite caught it; its other failure was a test that showed a dialog on an
  Activity without content.

- **Build: the iOS app compiles against the current kit and framework.** `PersistenceWriteFailure`
  and `EntryRecordAlgorithm` are declared by both the Swift kit and the Kotlin framework, so the app
  now names the kit's types once in `KitTypeNames.swift`; the hardware-envelope adapter imports the
  kit it throws from, and the backup-failure switch covers Kotlin's exported enum, which Swift cannot
  prove exhaustive.

- **UI: the desktop and iPhone show the settings words the phone already translates, without
  Android's escapes.** `ComposeLocales` now carries 17 more keys the shared pages and the desktop's
  settings dialogs look up (authentication, encryption, tap and reveal settings, theme dialog
  titles, backup location and broadcasts, special features, KeyStore reset, OK and two About
  notices); they rendered English off the phone although thirty locales translate them. The
  generator now applies Android's own string rules, so French no longer shows `l\'émetteur`, and
  no-break spaces survive. A new ratchet fails when a key the phone translates is looked up by
  shared code but left out.

- **UI: the entry-count line under the vault name is gone.** The app bar's second line — `12
  entries` when a filter hid nothing, `3 of 12` when it did — was unnecessary, so it was removed
  on every host at once rather than left computed and undrawn: `SharedVaultTopBar` no longer takes
  a `countLabel`, and the whole rule went with it — `VaultCountLabel.of` and its test in
  `ui-contract`, `PortableVaultState.countLabel`, `VaultStrings.countLabel` with the
  `entriesSuffix` noun and the `compose_entries_suffix` resource it read, the Swift host's
  `VaultCountLabel.shared.of(…)`, and the generator's key for it. The guard suite holds the
  removal the way it held the feature: `scripts/tests/test_vault_count_label.py` now fails if any
  host brings the line back, the label's assertions in `test_shared_vault_page.py`,
  `test_compose_ui_module.py` and the prose census were dropped with it, and the census's
  justification table lost the row it could no longer name. Verified here: the Python suite
  (**2276 tests, OK, skipped=4**), sandbox `compile-jvm-adapters.sh` (843/843 presentation
  tests), `compile-ui.sh` (411/411 presentation tests; phases 5–7 green) and `run.sh` (463
  contract tests, all artwork checks). Not run: Gradle, Xcode — Android packaging and the iOS
  build ride CI.

- **Build: `:ui` is gone; every Compose widget the hosts need lives in `:ui-foundation`.** The
  plan's `:ui` split (C3) and its retirement (C4) landed together, as one pass. Instead of peeling
  pure projections out of the Compose widgets, `ui-foundation` grew a `jvmHost` intermediate source
  set (`applyDefaultHierarchyTemplate`, compilations matching JVM and `androidJvm`) that carries
  the sixteen JVM/Android host adapters (`VaultView`/`VaultViewHost`, `Countdown`, `UnlockScreen`,
  the engine→presentation dialog adapters, `VaultComponents`, `VaultToolsBar`, `NoticePage`) and
  the four Android mount faces (`ComposeDialogViews`, `ScannerComposeView`, `VaultComposeHost`,
  `TimedNotice`), all moved verbatim. `src/jvmHostMain` carries `api project(':jvm-adapters')`;
  `commonMain` and the iOS targets stay engine-free (`check_shared_boundaries.py` verifies —
  `ui-foundation → {ui-contract, shared-domain, jvm-adapters}` with the engine edge visible only to
  the host layers), so Kotlin/Native never sees a JCA or AWT type. `:app` and `:desktop-compose` now
  depend on `:ui-foundation` alone; `settings.gradle`, `dependency-inventory`, `app`,
  `desktop-compose`, `check_shared_boundaries.py`, the kotlin-sandbox gates (`compile-ui.sh` phase 3
  is a single jvmHost compile with friend-path access to the foundation output — the old
  isolated+combined double compile is gone; phase 6 keeps friend-path access) and the guard suite
  were rewired; `:ui` was deleted from every build file. Deviations from the plan text: the Android
  ComposeView faces stay in `ui-foundation`'s `androidMain` rather than moving to `:app` (`:app` has
  no Compose plugin by design — the mount lives where the Compose compilation lives), and the
  engine→presentation adapters stay out of `commonMain` (they are toolkit-free but engine-coupled;
  `commonMain` stays portable). Verified here: the Python suite (**2267 tests, OK, skipped=1**),
  sandbox `compile-ui.sh` (exit 0; 411/411 presentation tests, phase 7 host 7/7, android seam
  type-checked), `run.sh` (exit 0; 458/458 contract tests, all artwork checks), boundary check OK.
  Not run: Gradle, Xcode — Kotlin/Native, Android packaging and the device suite ride CI.

- **Build: `:ui-model` is gone; the presentation adapters live in `:jvm-adapters` and the portable
  frame values live in `:ui-contract`.** The last UI module is deleted end to end. Four toolkit-free
  files that every platform can read — `TokenDisplay`, `VaultClock`, `VaultCardState`, `VaultDialogs`
  (the frame values the Apple path and the Compose hosts both need) — moved to `:ui-contract`'s
  `commonMain` next to `HardwarePageAction`; they import nothing but the contract and `domain`
  (`OtpTiming`). The fifteen JVM engine→presentation adapters (`VaultPresenter`, `VaultCards`,
  `VaultProjection`, `VaultSessionState`, `VaultUiState`, `VaultStrings`/`SharedVaultStrings`,
  `VaultActions`, `VaultTools`, `VaultCardPresentation`, `VaultFrameHost`, the entry-input values)
  moved to `:jvm-adapters` under `ui.vault`, beside the engine adapters they consume — `:jvm-adapters`
  is now `api project(':ui-contract')`. The 49 `desktopTest` suites moved to `:jvm-adapters`' plain
  JVM test source set and run under `:jvm-adapters:test` (411 tests). `:ui` keeps its single
  `api project(':jvm-adapters')` edge for the Compose widgets. `settings.gradle`, `:app`, `:desktop`,
  `:desktop-compose`, `dependency-inventory`, `check_shared_boundaries.py`, the kotlin-sandbox gates
  (`compile-ui.sh` phases 1/3–7, `compile-desktop.sh`, `run.sh`) and the guard suite were rewired;
  the frame layer's Compose-free and toolkit-free assertions now cover both modules. Ran here: the
  Python suite (**2267 tests, OK, skipped=1**), sandbox `compile-ui.sh` (exit 0; 411/411 presentation
  tests, host 7/7), `compile-desktop.sh` (503 total; the 2 pre-existing environment failures,
  identical set on the parent), `run.sh` (exit 0; 458/458 contract tests). Not run: Gradle, Xcode —
  Kotlin/Native, Android and the iPhone ride CI/next `ios.yml` dispatch.

- **Build: `:core` is now `:jvm-adapters`.** The pure-JVM adapter module was renamed end to end —
  `settings.gradle`, the module directory, every `project(':core')` consumer (`:app`, `:desktop`,
  `:desktop-compose`, `:ui`, `:ui-model`), the `kotlin-sandbox` compile gates
  (`compile-jvm-adapters.sh`, `$OUT/jvm-adapters` output directories), `check_shared_boundaries.py`
  PROJECT_EDGES, the guard suite (`test_jvm_adapters_boundary.py`) and the docs. The module's role
  and its exported surface are unchanged; the name now says what it is. Sandbox/Gradle compiles of
  the renamed module are delegated to CI; the guard suite is green.

- **The encrypted-backup reader moves to shared Kotlin; the kit keeps only its header vocabulary.**
  Restoring a backup meant routing and opening in two places at once: `OfflineOTPKit`'s
  `EncryptedBackup.open/openSelected/openEntries` reimplemented the dispatch Android and desktop
  already ran through `:shared-domain`'s `BackupDocumentOpen` — the class whose own doc comment
  claims it is "the one reader for every host" — while agreeing only because the golden corpus
  said they must. The routing is now `IosBackupDocumentOpen` (iosMain) plus a marshalling-only
  `SharedBackupDocumentOpen` bridge in `App/Sources`: bytes and format in, the document text or
  the failure the store already catches out. The bridge runs the host's SSH reader callback (the
  shared reader refuses SSHBoss documents — their reader is the JVM host's, exactly as on the
  Android first run) and maps the shared failure names onto the established `EncryptedBackupError`
  sentences, so `VaultStore`'s wrong-password and unreadable-backup messages do not move.
  `EncryptedBackup.swift` loses its three open functions (~90 lines) and keeps the constants,
  `Header`, `parse`, the writer seam and the error enum; all 27 Swift call sites — the store's
  two restore/preview sites and the four XCTest suites — go through the bridge. Two reader
  behaviors converge with Android/desktop by construction: a UTF-8 BOM is stripped on the
  automatic path too, and a forced-route mismatch or empty password maps to the password
  sentence (Android's `Reason.PASSWORD` bucket). Guards: `test_shared_active_crypto` pins the
  new call shape, `test_credential_settings_publication`/`test_ios_package` record that no
  Swift open path (and no key derivation) remains in the kit, and the sshboss/interchange/
  container/retired-route guards retarget to the bridge and the shared reader. Ran here: the
  Python suite (**2261 tests, OK**) and `run.sh` green end to end (all checks, 458/458 contract
  tests). Not run: Gradle, Xcode — Kotlin/Native and Swift ride the next `ios.yml` dispatch.

- **One hardware-unlock envelope, one Base32: the iOS kit loses two more implementations.**
  The FIDO PRF unlock record's wire format — magic, the 83…1122 bounds, the header layout, the
  HMAC-SHA256 wrapping-key derivation, the authenticated open — was written twice, in `:core`'s
  `HardwareUnlockEnvelope` and again in `OfflineOTPKit/HardwareUnlockEnvelope.swift`, agreeing
  only because `desktop/src/test/resources/golden/hardware-unlock-envelope.json` said they must.
  It is `HardwareUnlockEnvelopeCodec` in `:shared-domain` now, the single owner on every build:
  `:core` keeps its historical API (`SALT_BYTES`, `PRF_BYTES`, `Request`, the injectable
  `SecureRandom`) as a façade over the shared codec, so no Android or desktop call site moved;
  the iPhone reaches it through `IosHardwareUnlockEnvelope` and a byte-only
  `SharedHardwareUnlockEnvelope` bridge in `App/Sources` that carries no magic, no bounds and no
  derivation and no longer takes a `crypto: SharedVaultCrypto.make()` argument — the shared codec
  owns its primitives. The kit's Swift format file is deleted, the app's golden-vector XCTest now
  drives the bridge, and `HardwareUnlockEnvelopeCodecTest` reads the same vectors at the shared
  layer. Also deleted: `OfflineOTPKit/Base32.swift`, a third RFC 4648 implementation with no
  production caller at all — its two test fixtures spell the bytes out (`NZXXIZI=` for `note`).
  Guards: `test_ios_app` pins the format markers to the Kotlin source and the bridge's lack of
  them, `test_ios_constant_mirrors` drops the envelope mirror (there is no Swift copy left to
  drift against), `test_shared_active_crypto` pins the new call shape and the kit's missing file,
  `test_ios_string_surface` records the bridge at zero prose. Ran here: the Python suite
  (**2261 tests, OK**), and the Kotlin sandbox — `run.sh` green end to end (all checks, 458/458
  contract tests), `compile-core.sh` (the four `HardwareUnlockEnvelopeTest` cases pass over the
  shared codec), `compile-desktop.sh`, plus the new shared desktop test compiled and run against
  the golden vectors — with the same pre-existing entry-list/preferences failures as the branch
  base, verified by stash in both lanes. Not run: Gradle, Xcode, aapt, device — Kotlin/Native and
  Swift ride the next `ios.yml` dispatch.

- **Mouse support joins touch in the shared sources, and Android's auto-lock hears the wheel.**
  Touch already ran through one shared stack; what a mouse lacked was the affordance touch gets
  for free. `SharedPointerAffordances.kt` now owns it in `ui-foundation` commonMain —
  `rememberForestHover()` plus `Modifier.forestHover(...)`: a `ForestPalette.selection` wash while
  the pointer rests inside, `hoverable` tracking for the state, and `pointerHoverIcon(PointerIcon.Hand)`
  so a desktop user can see what a touch user feels — and every shared click target applies it in
  the same slot: `ForestTextAction` (the only button style, so every dialog action), the vault
  tabs, the reorder arrows, the entry card (only when it actually clicks), the TOGGLE and ACTION
  surface rows and the thumbnail-picker rows. A touch-only device never emits hover, so the same
  code costs one remembered interaction source and changes nothing there. The other half was the
  inactivity timer: a hovering pointer or scroll wheel reaches Android as a generic motion event
  and never crosses `dispatchTouchEvent`, so `BaseActivity.onGenericMotionEvent` now rearms the
  session timer the way the desktop AWT listener (`MOUSE_MOTION`/`MOUSE_WHEEL`) and the iOS event
  window (`.touches`/`.presses`/`.scroll`) already did — previously a desktop-style user could
  scroll the vault straight into the lock screen. Guard:
  `test_shared_pointer_affordances.py` pins the single shared implementation (no platform may grow
  its own `pointerHoverIcon`), the helper's registration in `run.sh`, the sandbox stubs that
  compile it, and the three-host rearm parity. Not verified: a real Gradle or Xcode build — the
  sandbox gates (`compile-ui.sh`, `compile-android-tests.sh`, `run.sh`, the 2257-test Python
  suite) are what ran here.

- **Fix: the iOS build on `master`.** `ios.yml` has been red since the 2026-12-14 merge of #272 and
  the reason is exactly three lines of Swift in `ios/App/Sources/ComposeVaultHost.swift`, all of them
  first compiled by that run because pull requests only get CodeQL: `.route(…) == .copyFirst` twice
  and `case .pin, .counter, .thumbnail, .delete:`. Neither entry can be named from Swift.
  `PasswordCopyRoute.COPY_FIRST` exports as a member of Objective-C's `copy` family — the same rename
  that once cost `copySelectSurface` its selector — so the call came back with its type erased and
  xcodebuild said *"type 'NSObject' has no member 'copyFirst'"*; `EntryModalEffect.DELETE` exports as
  `delete`, a C++ keyword the Objective-C++ framework header cannot offer, so the pattern was
  rejected as *"reference to member 'delete' cannot be resolved without a contextual type"*. Both
  questions are now answered by `:ui-contract`: `PasswordCopyPresentation.copiesFirstValue` and
  `EntryModalPlan.effectWord`, so the host never names an exported entry. Guard:
  `test_swift_bridge_compile_contracts.py` pins both call shapes and both Kotlin answers. Not
  verified: Xcode. There is no macOS here, so the lane itself is the only compiler that can say so.

- **Fix: the iOS lane reported the wrong ten lines.** `ios.yml`'s "Report diagnostics" step grepped
  the whole build log and wrote up to forty notices, but GitHub keeps only the first ten annotations a
  step writes, and the log *opens* with the source sets this repo does not have —
  `ui-contract/src/iosArm64Main`, `shared-domain/src/nativeMain`, `.../appleMain`, `.../iosArm64Main` —
  each reported as `file or directory …, not found` by the tool that walks the tree. On the 2026-12-18
  dispatch of `32bbfbe` all ten slots went to those notices, so the run published ten lines that say
  nothing plus `Process completed with exit code 65`, and no annotation named a file, a symbol or a
  message. The step now drops the source-set noise, spends the budget on error-shaped lines first
  (`error:`, `e:`, `BUILD FAILED`, `The following build commands failed`, `failed with a nonzero exit
  code`, `Undefined symbols`, `has no member`, `does not conform`) and only then on the newest
  warnings, escaping `%` so a runner command cannot be broken by a log line. Guard:
  `test_workflow_build_diagnostics.py` still requires both diagnostics steps, their `!success()`
  condition and the dispatch-only trigger.

- **Fix: the Android build on `master`.** Row 2's dialog host asked `androidx.activity` for the
  Activity's back dispatcher, and `:ui` does not depend on `androidx.activity` — so
  `ui/src/androidMain/.../host/ComposeDialogViews.kt` failed to resolve `ComponentActivity`,
  `OnBackPressedCallback` and `OnBackPressedDispatcher` in the real Gradle build, for both flavors.
  The sandbox said this compiled because *I had added stubs for those three classes in the same
  commit*: the gate was satisfied by a stub I wrote, which is the one thing a sandbox must never be
  allowed to do. Back routing now lives in the host layer, where the Activities already own it:
  `ComposeDialogHost` publishes the composition it attached through `ComposeDialogHostStack`
  (register on `show`, unregister on `dismiss`, `dismissTop` calls the host's own `dismiss` so
  listeners still run), and `app/.../Activities/DialogBackRouting.kt`'s `dismissComposeDialogOnBack`
  asks it. `BaseActivity` gained the override, and the Activities that override back themselves
  (`MainActivity`, `SettingsActivity`, `BackupActivity`, `IntroScreenActivity`,
  `AuthenticateActivity`, `SecureCaptureActivity`) ask first and return — without that, back closed
  the page, finished settings or left the vault *underneath* a dialog that was still covering the
  screen. `HardwareKeyActivity` and `HardwareUnlockActivity` inherit the base rule and deliberately do
  not override back. No new Gradle dependency, and the `androidx.activity` stubs are deleted, so the
  seam now compiles in the sandbox only because the dependency is genuinely gone. Guard:
  `test_shared_dialog_frame.py` pins the stack, the routing helper and every Activity's obligation.
  Not verified: a device. The build itself still cannot be run here (no Gradle, no Maven access).

- Row 1 is closed by decision, and the decision is recorded at the code rather than left as an open
  "Android adopts `VaultPresenter`" task that a future session would try to execute. Reading the two
  against each other, the presenter cannot carry three things this path must do: (1) Android's reveal
  is **per entry and persisted** — an override map, then the stored per-entry key, then the entry type
  and the tap-to-reveal setting, with a hide task per entry — where the presenter keeps one reveal set
  against a global clock and one normalised timeout, which is the desktop's model; adopting it would
  drop stored per-entry visibility and the path that lets a user recover an entry the retired privacy
  button concealed. (2) The remaining gate is not a phase check: non-reveal commands need the entry's
  details visible *now*, and row rules decide the rest (MOTP needs a PIN, email entries open a
  different editor, Copy refuses a live token that is not copyable). (3) A frame is untrusted, so
  every command re-resolves the target and re-checks the session generation inside `MutationLock`; a
  presenter hands back `VaultCardState` snapshots and would have to carry that generation into every
  callback to be equivalent. What is shared already and stays: `EntryActionTarget.resolve`,
  `EntryListPresentation`, `VaultFilter`, `VaultProjection`, `VaultAppearance`, the digits-only copy
  rule and `PortableTapMode.normalizeRevealTimeoutSeconds`. The delta left is the reveal model itself:
  the presenter would have to grow per-entry persisted reveal plus the Android privacy-recovery path
  before it could take this over.

  **Bucket 2 as a whole:** rows 2 and 3 are closed in code (row 2 pending a device pass on the dialog
  chrome, which no sandbox can perform); row 1 is closed by the decision above; row 4 is subsumed by
  row 2's modal ownership. The one item left open from the original list is the second-priority
  `VaultActions` capability set: a host still nulls callbacks by hand and `VaultTool.available(actions)`
  cannot tell an intended absence from a forgotten one.

- Rows 2 and 3 closed out, with one caveat and one decision stated rather than assumed.
  **Row 3's inventory is now a fact, not a list.** `test_portable_symbol_ownership.py` computes which
  host can reach each of the 352 symbols in `ui-contract`'s `portable` package and asserts three
  things: no symbol is reached by no host at all (it is **zero** — there is no dead shared flow left
  to adopt), the desktop-only set is exactly the 17 recorded symbols (the filesystem pickers, the
  desktop transfer and hardware-launch routes, preferences write recovery, and the overview snapshot
  it renders), and the iOS-only set is exactly the 16 recorded ones (automatic-backup resume, a file
  arriving from the document picker, the editor drafts an iPhone seeds, and preferences transfer,
  all driven from Swift). The earlier "ten shared flows Android never adopted" reading was wrong: it
  counted direct mentions in `app/src/main` and missed one hop — `HardwareOathOperationPolicy` is
  reached through `HardwareOathCommandFlow`, `PortableAppearance` through the settings projection,
  and so on. A host-only symbol is not drift; it is a capability the other host answers differently
  (SAF and intents instead of a file picker). What row 3 changed in the app stands on its own:
  `PendingPlaintextExport` for the four plaintext families, `EncryptedBackupExportFlow` for
  `BackupActivity`, plus the flows Android already drove (`AppearanceFlow`, `HardwareOathCommandFlow`,
  `RestorePreviewFlow`, `PlaintextExportFlow`, `PreferencesImportFlow`).
  **Row 2's remaining host classes are retained deliberately.** 57 `*ComposeView` classes are the
  Android seam between an Activity and a shared dialog: 10-20 lines each, holding the Activity, the
  host's strings and a small named constructor. The duplication row 2 was about was the *chrome*,
  and that is gone (one frame draws one scrim and one card). Deleting the classes would move the same
  argument lists to call sites, break the reflection `Checks.kt` uses to assert what those dialogs
  do, and require rewriting 55 guard references — line-count churn with no behaviour gained. The
  desktop side needs nothing: its remaining `show*` flags are slot state, opened and closed by the
  shared `VaultModalNavigation` (`VaultModalKind.STORAGE -> showStorageLocation = false`), not
  parallel modal owners. The one thing still outstanding for row 2 is the **device pass** on the
  frame's chrome: the sandbox type-checks it and pins its structure, but cannot render it.

- Desktop tests: retired `exportedFileContainsOnlyPortableCataloguedPreferences`, which asserted that
  a vault created, then given an inactivity delay and a card layout, exports exactly three settings.
  The third was never written by anything: `PreferencesExport.export` writes the catalogued keys the
  store actually holds (`DesktopPreferencesPort.read` answers null for an absent or empty value, and
  creating a vault seeds no preference), so two is the whole of it — the count was wrong, not the
  export, and the round-trip half of the same test carried the same wrong number. The one assertion
  in it that nothing else makes — that a file the desktop exporter really wrote carries no `auth_*`
  line, no vault password and no key the catalogue does not name — is now
  `anExportedFileCarriesNoSecretsOrUncataloguedKeys`, which reads the file without borrowing a count
  from the catalogue. `core`'s `PreferencesExportTest` keeps the rule itself (secrets omitted unless
  asked for, device-bound keys refused, an absent setting never written as its default). Desktop
  suite: **503 tests, 499 passed, 2 failed** — down from 3 failures, both remaining ones unrelated to
  this change and still unexamined: `EntryEditorAndBackupTest.theManualOrderIsPersistedAndRefusedOutsideTheUnsortedView`
  and `PreferencesExportDesktopTest.aDesktopFileIsRefusedByAndroidAndViceVersa`.

- Shared UI: `SharedDialogFrame` now draws the dimming scrim and the card itself instead of
  deferring to Material's `AlertDialog`. That call was the last place the two builds' dialogs stopped
  looking alike — `AlertDialog` is a window of its own on Android and an in-window composition on the
  desktop, so one shared form arrived with two dimmings, two elevations, two widths and two back
  behaviours. The card's reading width (480 dp), inset (24 dp), padding (20 dp) and action spacing are
  now stated once in `SurfaceRowMetrics` instead of being inherited from a window that has none of
  its own, and the action row is the app's `ForestTextAction` pair pinned to one edge; a tap on the
  scrim still closes the dialog and a tap on the card no longer does. Because nothing opens a dialog
  window any more, Android's back button needed an owner: `ComposeDialogHost` registers an
  `OnBackPressedCallback` when its composition attaches and removes it when it detaches, so back
  dismisses exactly as the window's cancel did and a stale host cannot swallow a back press meant for
  the screen behind it. The desktop's dialogs were already in-window and had no window of their own
  to answer back; their dismissal paths are unchanged. The sandbox now carries `androidx.activity`
  stand-ins for that seam (`stubs/androidx/activity`, `stubs-compose/android/androidx/activity`), and
  the retired `stubs-android-test` copy is gone so each phase sees one definition. **The visible
  result — dimming, elevation, card width, back and outside-tap behaviour on 58 dialogs — needs a
  device pass; the sandbox only type-checks it.** Guards: `test_shared_dialog_frame.py` pins the
  scrim/card/tap-swallow order and the host's back registration and removal.

- Android: `BackupActivity` drives its encrypted exports through the shared
  `EncryptedBackupExportFlow`, which the desktop adopted in the same role. The Activity had no phase
  owner at all — `waitingForPassword`, `activeActionRequestCode`/`activeActionUri` and `currentTask`
  each held a piece of the same request, and nothing tied them to the generation that authorized it.
  The flow now owns admission (`begin`, before the password form can reenter), the write hand-off
  (`prepared`, before a task starts) and the terminal phase (`complete`, at the task outcome); the
  Activity supplies only the authority, which is the question it already asked before every native
  call. Two behaviours are deliberate and follow the desktop's rule that a write cannot be cancelled
  mid-flight: a request that reached WRITING keeps its document when the presentation is abandoned,
  and only a request still preparing deletes the file it created. Message routing is unchanged —
  `BackupTaskPresentation` still chooses what the user sees. Guard:
  `test_backup_export_lifecycle_ownership.py` pins the ordering and the abandon rule. Not verified:
  any of this on a device; the sandbox only type-checks it.

- Sandbox: the last two failing checks were stale expectations, not product bugs, and are now
  green — `run.sh` exits 0 with `All sandbox checks passed`, `contract tests: 451 ran, 0 failed` and
  every bundled mark rasterised. (1) `expected 33 desktop preferences keys` was an off-by-one from
  the exclusion of `ui_backup_folder` and `ui_backup_retention`: the catalog states 32 keys, and no
  desktop source references a `ui_*` key that is neither catalogued nor excluded, so 32 is complete.
  The count is the list's own size; `scripts/tests/test_preferences_catalogs.py` is what ties its
  keys to the iPhone's catalog. The assertion also sat inside the unrelated "shared URI import
  camera action" check, which is why a catalog drift surfaced as an import failure. (2) `a manual
  appearance disabled its own theme row` asserted the opposite of the rule: a manual appearance
  keeps the theme-*mode* row enabled, because that row is the way back to following the OS, while
  black-auto belongs to the automatic mode and the chosen theme to the manual one. The expectation
  and its message now say that. No product behaviour changed for either.

- Sandbox: `run.sh` no longer lets a failing check hide the lanes below it. The script runs under
  `set -e`, and the `ChecksKt` invocation was a bare command, so the two pre-existing Checks failures
  (`expected 33 desktop preferences keys, got 32` and `a manual appearance disabled its own theme
  row`) ended the script before phase 3 — which meant `ui-contract`'s whole `commonTest` source set
  and the artwork lane silently did not run on any sandbox run. The run reported "2 sandbox check(s)
  failed" and looked complete while 451 contract tests and 466 bundled marks went unchecked. The
  check status is now carried in `CHECKS_STATUS`, the contract and artwork phases run regardless, and
  the exit status is still non-zero when Checks failed. This is not a fix for those two failures —
  they remain, and remain the reason the script exits 1 — but the run now says what it actually
  checked: `contract tests: 451 ran, 0 failed` and `all 466 bundled marks parse and rasterise`. The
  newly-reachable lane is what proves `PendingPlaintextExportTest` (and every other `:ui-contract`
  rule) on this host. Guard suite: **2243 tests** — OK. Not run: Gradle, Xcode, aapt, a device or
  emulator.

- Android: The four plaintext export families share one staged-payload owner instead of four
  hand-copied `ByteArray?`/`Long` pairs. Browser CSV, Thunderbird, SSH-BOSS and email exports each
  carried `...ExportPending` beside `...ExportGeneration`, staged one into it, reset both when a
  picker was cancelled and wiped again on lock — and the copies did not agree: only the SSH-BOSS one
  wiped the payload it replaced, so exporting twice in one session left the first payload in memory
  until a lock. `PendingPlaintextExport` (`:ui-contract`) is one class with the rules that drifted:
  `stage(bytes, generation)` wipes what it replaces, `take()` hands ownership out exactly once
  together with the generation that produced it (so a host cannot pair one family's bytes with
  another's generation), and `clear()` wipes and is idempotent, which is what both the lock and the
  destroy path want. The phone's four families now hold one `PendingPlaintextExport` each; the
  staging, picker-cancelled and lock/destroy sites call `stage`/`clear`, and the four
  `completePendingExport` call sites take `staged.bytes`/`staged.generation` instead of restating the
  two-field dance. A staged payload is still never authorization — the host re-checks the session the
  generation names and wipes the bytes once written, unchanged. `PendingPlaintextExportTest`
  (`:ui-contract` commonTest, 5 cases: take-once, replace-wipes, clear-is-idempotent, taken bytes stay
  the caller's, redacted diagnostics) holds the rules; the sandbox's SSH-BOSS export check reads the
  new owner through `staged`/`take()` rather than the retired field, and
  `test_retention_and_password_export.py`, `test_sshboss_support.py` and `test_shared_ui_feedback.py`
  pin the new call sites. Guard suite: **2243 tests** — OK; `compile-ui` 411 + 7; `compile-desktop`
  498/503 (the same three pre-existing failures); `compile-android-tests` COMPILE OK; sandbox `run.sh`
  at its two pre-existing failures. Not run: Gradle, aapt, a device or emulator — the export paths
  above are source-, sandbox- and unit-tested only.

- Android: The settings screen's prompt scaffold joins the same shared modal owner, so no Activity
  keeps a bespoke one any more. `SettingsActivity` already replaced rather than stacked — it has one
  `settingsConfirmationPrompt` slot and `showSettingsPrompt` dismissed the previous host — but that
  rule was its own: no generation check, no authorization question, and nothing in common with the
  vault's. Its 27 call sites now go through `settingsModalNavigation`
  (`VaultModalNavigation` over a `VaultModalPort` whose `dismiss(kind)` clears the one visible slot),
  with `showTrackedSettingsPrompt` taking a `kind` that defaults to the new
  `VaultModalKind.SETTINGS_FLOW`; the desktop maps that kind to its own `settingsDialog`
  (`SettingsFlowDialog.close()` plus a revision bump), so the settings-flow family is described once
  for both hosts. Two details the sandbox gate caught and fixed before this landed: the port must not
  add a session-key gate the scaffold never had (every flow on that screen already authorizes itself
  with `isOwned() && canGoBack && overviewSessionReady()`, so a blunter rule refused prompts the
  screen still admits), and `dismissSettingsPrompts()` is not terminal — the screen dismisses and
  reopens prompts as the session changes, so the owner is closed in `onDestroy()` instead. Behaviour
  is otherwise unchanged: same slot, same identity-checked `closeHost`/`isOwned`, same single-use
  callbacks. `scripts/tests/test_shared_modal_navigation.py` gains a case pinning the screen's use of
  the shared owner and the two lifecycle facts above. Guard suite: **2243 tests** — OK; `compile-ui`
  411 + 7; `compile-desktop` 498/503 (the same three pre-existing failures); `compile-android-tests`
  COMPILE OK; sandbox `run.sh` at its two pre-existing failures. Not run: Gradle, aapt, a device or
  emulator.

- Android: The Activity's dialog prompts share the desktop's replacement rule, so the phone stops
  stacking modals the desktop replaces. Android had grown two independent modal owners: the vault
  controller's `editorNavigation` (entry editors, QR, entry details) and a set of per-slot tracked
  prompts on `MainActivity` (storage location, card display, search fields, auto-lock, appearance,
  language, automatic backup), and nothing retired one owner's form when the other opened — so a
  card-display dialog could sit on top of an auto-lock one, and open-in-order left three prompts
  live at once. The desktop has had one owner for all of them (`VaultModalNavigation` over
  `VaultModalPort`, from `:ui-contract`) since it moved onto the shared sequence. `MainActivity` now
  carries the same `vaultModalNavigation`: its port answers `generation()`/`authorized()` from
  `VaultSession`, `dismiss(kind)` forwards to a new `dismissModal(kind)` extension that names the
  slot a catalogue kind lives in, and the seven settings prompt openers ask
  `vaultModalNavigation.open(VaultModalKind.X) { ... }` before they build their host, so opening one
  retires the others exactly as the desktop does. Kinds the vault owns are forwarded to
  `AndroidVaultController.dismissModal(kind)` rather than dismissed twice, and the controller now
  retires the Activity's settings prompts through `retireActivityPrompts` at each site where it
  installs an editor, QR or details overlay — the same rule in the other direction, so neither owner
  can leave a form behind the other. `VaultModalKind` grew `STORAGE`, `LANGUAGE` and `BACKUP`: those
  forms existed only on the phone, which is why the shared catalogue could not describe them; the
  desktop's port answers for all three (its storage and automatic-backup flags clear, and its
  language choice is a settings-page row rather than a vault modal, which the branch says).
  `TRANSFER` and `HARDWARE` stay out of ephemeral form cleanup on both hosts — the desktop already
  said so, and Android now does too, so opening a settings prompt cannot drop a pending export or a
  running password change. `dismissTransientPrompts()` keeps its single teardown list (now
  `dismissPromptSlots()` plus the terminal `vaultModalNavigation.close()`), so the lock and destroy
  paths still clear every slot exactly once. The sandbox check that asserted three Android prompts
  could be open together now asserts the replacement instead, and
  `scripts/tests/test_shared_modal_navigation.py` gains a case pinning each host's use of the shared
  owner. Guard suite: **2242 tests** — OK; `compile-ui` 411 + 7, `compile-desktop` 498/503 (the same
  three pre-existing preference/order failures as before this change), `compile-android-tests`
  COMPILE OK, sandbox `run.sh` at its two pre-existing failures. Not run: Gradle, aapt, a device or
  emulator — the Android behaviour above is source- and sandbox-verified only.

- Unlock: A failed attempt keeps the unlock page, and the rule that says so is one shared value. Typing
  the wrong password — or failing, cancelling or being locked out of the fingerprint/face prompt — closed
  the phone app: `AuthenticateActivity` finished itself on `AuthenticationOutcome.Rejected(DENIED)`, and
  `MainActivity` read the resulting cancellation as a terminal failure, locked the session and showed
  "Authentication failed. Closing OfflineOTP." before `finishAndRemoveTask()`, so one typo removed the
  task; a failed biometric key handoff, and an authentication task that threw, took the same route. The
  desktop and the iPhone already kept their page, so the three builds disagreed about the same event. It
  is now a value: `UnlockRetryPolicy` (`:ui-contract`) maps an `UnlockFailureKind` to an
  `UnlockPageFate` — `WRONG_PASSWORD`, `BIOMETRIC_FAILED`, `HARDWARE_FAILED` and `INTERNAL` stay (the
  vault is untouched: nothing derived, no session started), and only `CREDENTIALS_MISSING` (no verifier
  to type a password against) and `VAULT_UNREADABLE` end the page — with the sentence taken from the
  shared catalogue rather than retyped per host. Android asks it and now stays: the rejected-password and
  `onTaskFailure` branches go through `stayForFailure`, which clears the field, shows
  `settings_toast_biometric_wrong_password` (the phone's translated face of
  `controller.authenticationFailed`) and refocuses it, while the two terminal cases keep the terminal
  page; only a deliberate back-out reaches the frame's terminal screen now. The desktop's `failureText`
  reads `UnlockRetryPolicy.shared.message(failure.toUnlockFailure())`, its locked window holds the form
  open unless the rule calls the failure terminal (`hostCanSubmit`), and its hardware failure takes the
  policy's sentence. The iPhone's `BiometricWording.wrongPassword` is now
  `UnlockRetryPolicy.companion.shared.wrongPasswordMessage()`, so the one sentence has one owner on all
  three builds. `UnlockRetryPolicyTest` (`:ui-contract` commonTest) holds the table for every target, and
  `scripts/tests/test_unlock_retry.py` holds the rule in one class plus each host's use of it — including
  that no host closes a window, exits or tears down the page for a retryable failure.
- UI: Delete the sort menu, and let the list's order be the user's — one control, drawn once, on every
  client. The order was never a preference of the vault: it was a five-way menu (Unsorted, Issuer,
  Account, Last used, Most used) that re-sorted the rows on every render, with a stored key
  (`ui_sort_mode`) on all three clients, a `SortMode` enum in `:core`, an `EntryTextPolicy`
  `comparePrimary` collator on the JVM, a second collation in Swift, and a one-time "OfflineOTP records
  token usage" notice raised when someone picked Last used or Most used. All of it is gone: `SortMode`,
  `SortPresentation`, `SharedVaultSortBar`, the `"sort"` surface, the `sortIndex:` host commands, the
  token-usage notice and its remembered answer, the `menu_sort_*`/`menu_main_sort`/
  `dialog_*_used_tokens` resources in all 31 locales and the `ui_sort_mode` entry in both preference
  catalogues. The list now shows the vault's own stored order — `EntryListPolicy.visibleIndices`
  filters and counts, and nothing compares — so the order a user gives it is the order they keep.
  **Reordering is one shared implementation, not three.** `SharedVaultList` (`:ui-foundation`) was
  already the only list and the only drag: a long-press now moves a row, as before, and the same list
  draws `SharedVaultReorderColumn` — a column of ▲/▼ at the left of every row — when the screen passes
  `reorder = SharedReorderStrings(strings.moveUp, strings.moveDown)`. Both hosts that own a screen pass
  it (`VaultView` for Android and the desktop, `PortableVaultScreen` for the iPhone), so the phone, the
  desktop and the iPhone move a row the same way and neither arrows nor drag can disagree: both ask the
  same `movable(item, direction)`, which is the host's `canMove` **and** the existence of a neighbour, so
  the first row's up arrow and the last row's down arrow are disabled rather than useless. The move
  itself is the same call on all three: `PortableCardCommands.MOVE_UP`/`MOVE_DOWN` from the row,
  `EntryListPolicy.reorderedIndices` computing a source-index permutation (visible slots move, hidden
  categories keep their exact positions), and each host committing that permutation through its own
  save path — Android's `EntryListPresentation`, the desktop's `DesktopEntryMove`, the iPhone's
  `VaultStore.moveDisplayed`. A move is refused while a search narrows the list (the row's neighbours on
  screen would not be its neighbours in the vault) and is allowed against a whitespace-only query.
  `EntryListPresentation.canDrag()` stays a stored-order comparison, so a reordered list still saves as
  the order the user sees. Preferences export/import no longer carries a list order at all: the
  desktop's catalogue is now `ui_card_layout` + `ui_inactivity_lock_seconds`, and the tests that
  exercised the portable string round-trip use `ui_label_display` (`multiline`/`truncate`) instead of a
  sort name. The guards that pinned the sort wording, the collation, the notice and the surface key were
  rewritten to pin their absence, and `scripts/tests/test_entry_collation.py` now holds the one rule
  left — a case-blind, locale-independent substring search — with no comparator anywhere in `:core`.
  Nothing was built with Gradle and no Kotlin/Native link or Xcode run happened here: the Kotlin edits
  are source- and guard-verified only (`python3 -m unittest discover -s scripts/tests` — **2127 tests**,
  0 failures, 3 skips and the 9 pre-existing `yaml`-import loader errors), and the Swift edits are
  reviewed by hand, not compiled.
- Two more host-shaped values on the same screens, found while fixing the cards below.
  **The unlock screen's words.** All three hosts mount `SharedUnlockScreen`, but its heading and the
  line under it were host arguments with no shared default: the phone passed its activity title
  (`auth_activity_title`, "Authenticate") and a message of its own (an intent extra over
  `auth_msg_authenticate`); the desktop
  passed the vault screen's *app name* (`app_name`, so the heading read "OfflineOTP") and no message
  at all; the iPhone passed neither. `UnlockStrings` now carries both — `title` (the heading; the
  first member was named `appTitle`, which is what it always held on the phone) and `message`
  (declared last, so existing positional constructions keep their meaning) — with the phone's
  shipped English as the default, and `SharedUnlockScreen`/`StartupSurface.Unlock` default their
  parameters from the value rather than from the vault screen's app title. The app name stays the
  window/launcher title (`VaultStrings.appTitle` ← `app_name`). Android passes its own translated
  heading and message as words, so its behavior is unchanged and the desktop and the iPhone now show
  "Authenticate" and the line under it instead of the product name and nothing. Android's own
  translations of those two keys live in `res/values*/strings_auth.xml`, which the shared catalogue
  generator does not read, so the desktop and the iPhone show the shared English until they are
  added to it.
  **The settings page's snapshot.** Both hosts draw the same page from the same
  `SettingsCapability.settingsPage()` and `SettingsOverviewProjection.groups`, but each assembled its
  own `SettingsOverviewSnapshot`. The phone's is the reference, answering every fact from its
  environment; the desktop wrote four literal `true`s (authentication, password encryption, password
  authentication, automatic-theme support) and its own
  `themeMode = if (savedTheme() == "system") "auto" else "manual"`. The four are properties of a
  portable vault, not of the desktop, and the mode is a property of the stored value, so both moved
  to `:ui-contract`: `PortableAppearance` is the stored-appearance vocabulary (`system`/`light`/
  `dark`/`black`, with the phone's `auto`/`manual` mode derived from it) and
  `PortableVaultOverview.snapshot(...)` is a portable vault's page snapshot. The desktop now passes
  only what it actually knows — its theme, special features, lock and reveal timeouts, card layout
  and search fields — and `forestAppearanceFrom`, `ChoiceSettingsKind.THEME_MODE`/`THEME` and the
  desktop's theme-mode/theme/black-auto rows all read the same vocabulary instead of comparing
  `"system"`/`"auto"` by hand.
  Guards: `scripts/tests/test_unlock_screen_strings.py` (the value's field order, the heading and
  message defaults, no app title in the JVM adapter) and `test_one_unlock_screen.py` (the phone's
  words, and the screen still owning its frame and actions) cover the first;
  `scripts/tests/test_settings_overview_snapshot.py` (one snapshot derivation, the desktop host's
  arguments, no second construction outside the phone) and `test_shared_appearance_settings_flow.py`
  (the row lists reuse the vocabulary and still match the phone's `settings.xml` arrays) cover the
  second, with `PortableAppearanceTest` and `ForestAppearanceMappingTest` asserting at runtime that
  the renderer, the page and the row enablement agree about every stored value.
- The desktop and the phone drew different cards while mounting the same renderer. Both hosts render
  `SharedVaultEntryCard` from a `VaultAppearance`, and the divergence was in the inputs: the phone's
  defaults lived in `res/values/settings.xml` (18 sp label, 46 dp artwork, per-card countdowns off, a
  single tap that does nothing) while the desktop kept its own fallbacks (no label size, so the
  theme's 20/13 sp; `PortableCardLayout.DEFAULT`'s 40 dp; countdowns on; `ui_tap_single` starting at
  `REVEAL`). Five live copies of those numbers existed: `VaultAppearance`, `PortableCardLayout`,
  `SharedVaultEntryCard` (38 dp), `settings.xml` and `VaultController.saved*()`. A second fault was
  wiring: `ComposeMain` seeded only `cardLayout` at construction and then pushed fourteen fields
  through a second list, and neither host ever passed `hideCountdownWhenMasked`, so a tap-to-reveal
  vault masked the countdown on the phone and printed the seconds on the desktop.
  `PortableCardDisplayDefaults` (`:ui-contract`) now states the product defaults once, in the phone's
  shipped values; `VaultAppearance.from(PortableCardDisplaySelection)` (`:ui-model`) is the only
  mapping from a stored selection to render inputs; `AndroidVaultController.composeAppearance()` and
  `ComposeMain` both call it (the desktop through a new `DesktopLayoutSettings.storedSelection()`
  that also serves `refreshDisplaySettings()`), and the presenter applies a selection through one
  writer, `setDisplaySelection`, with `setDisplaySettings` reduced to a native-typed adapter.
  `VaultController.saved*()` returns the table, `PortableCardLayout.DEFAULT` and
  `SharedVaultEntryCard`'s fallback read it, and `dimens`-era literals are gone.
  Guards: `ui-model`'s `VaultAppearanceDefaultsTest` asserts a fresh `VaultAppearance` equals the
  table and that mapping the canonical selection reproduces it; `DesktopFreshVaultAppearanceTest`
  asserts a fresh desktop vault's first frame is that same appearance;
  `scripts/tests/test_card_display_defaults.py` pins the phone's `settings.xml`/`Settings.kt`
  fallbacks to the table and both hosts to the one mapper. Not verified: no JVM/Gradle build in this
  sandbox (no `java`/`kotlinc`), so the Kotlin gates are asserted by source-level checks only.
- The unlock crash is found and fixed, and it was neither biometric nor the vault's rendering. The
  report was "the app closes on unlock, both password and biometric, no vault ever drawn"; the trace
  the previous entry's crash guard captured named it in one line:
  `NoSuchMethodError: No virtual method setContent(Lkotlin/jvm/functions/Function0;)V in class
  androidx.compose/ui/platform/ComposeView` at `MainActivityVaultViewKt.publishComposeVault`. `:app`
  applies **no Compose compiler plugin** — it builds host views and hands them to `setContentView`,
  and every composition belongs to `:ui`, `:ui-foundation` or `:ui-model`. `@Composable` is only a
  Kotlin *metadata* annotation, so the app module still compiles against
  `ComposeView.setContent { }`: without the plugin the lambda stays a `Function0` and the composable
  it calls is invoked with no `Composer`, while the runtime class declares
  `setContent(Function2<Composer, Integer, Unit>)`. The mismatch is invisible to every compile gate
  this repository has — the project compiles against Compose *stubs*, whose `setContent` is itself
  compiled without the plugin, so the stand-in agrees with the app instead of with AndroidX. It
  surfaces as `NoSuchMethodError` at the first frame after unlock, which is why nothing drew, both
  authentication paths died identically, and no vault code was at fault. Verified locally by
  compiling a composable lambda with no plugin and reading the class's constant pool:
  `setContent` + `Function0`, the descriptor from the trace.
  The mount moved to `ui/src/androidMain/.../host/VaultComposeHost.kt` — `vaultComposeView(context,
  host)` and `vaultArtworkLoader(load)` — and `MainActivityVaultView` now calls them like any other
  view factory, so no composable lambda crosses the module boundary. `ComposeVaultDeviceTest` used
  the same broken pattern in three places (`setContent { view.Content() }` from the instrumentation
  source set, which compiles in the same plugin-less module) and now mounts through the shared
  helper too.
  Guards: `scripts/tests/test_compose_module_boundary.py` states the rule generally — a module that
  declares a composable or writes `setContent { }` must apply `org.jetbrains.kotlin.plugin.compose` —
  and specifically that the app module imports nothing from `androidx.compose`, that the vault mount
  lives in `:ui`, that the app publishes through exactly one mount, and that the device suite uses
  it. `scripts/kotlin-sandbox/run.sh` compiles the new host file. Not verified: no Gradle build, no
  emulator and no device here — the fix is proven at the bytecode level and by the guard suite, not
  by launching the app.
- A signed Play build was reported to close the app **right after the biometric unlock** of the
  vault, with no logcat and no adb available, so the failure had to be read out of the source. The
  reading: the successful biometric path finished the unlock activity *from inside the biometric
  provider's own success callback*. `BiometricKeyStore.load`'s callback ran `finishWithResult` →
  `finish()` while `androidx.biometric` was still dismissing its prompt, so the provider's dismissal
  ran into an activity that was already going away — the one shape the password and hardware paths
  never have, because their results arrive from a background task rather than from inside a library
  callback. The result now travels one main-loop turn later through `deliverBiometricKey`, after the
  prompt is gone; it re-checks `isFinishing()`/`isDestroyed()`, falls back to inline delivery if the
  looper refuses the post (a quitting looper must not silently drop a successful unlock), records a
  throwable instead of raising it, finishes as cancelled rather than dying, and wipes the handed-over
  key in `finally` on the delivered and undelivered branches alike. Password, hardware and
  cancellation keep finishing inline.
- That crash also left nothing to report, which is what made an ordinary bug look unreproducible: a
  release build ships no readable log, and the person holding the phone has neither a cable nor adb.
  `CrashGuard` now installs the process uncaught-exception handler as the first statement of
  `ThemedActivity.onCreate`, before `Settings` or `super.onCreate` can fail. It keeps the trace
  bounded (10 000 characters, origin line first) at `filesDir/crash/last-crash.txt` and — only on
  the fatal path, never for a handled error that leaves the app running — puts it on the clipboard so
  it can be pasted into a report from any chat app. It chains to the previous handler so the system's
  own crash handling still runs, captures no entry, key or password, writes nothing to the system log
  (production code logs nothing here), and swallows every storage, clipboard and formatting failure,
  because a report that cannot be stored must not become the second crash.
- Guards: `scripts/tests/test_biometric_unlock_completion.py` (10 tests) pins the deferred delivery,
  the wipe on both branches, the single hand-off, the untouched password/hardware paths, the
  first-statement install, the handler chain, the bounded private report and the clipboard's fatal-only
  rule; `scripts/kotlin-sandbox/Checks.kt` runs the guard for real against a temporary directory and a
  recording clipboard, including a context that refuses `getFilesDir()`; `CrashGuard.kt` joins
  `run.sh`'s app source list so the sandbox keeps compiling it. Guard suite: 2199 tests, OK.
  Not verified: no device, no Android SDK/Gradle in this environment — the sandbox compiles the app
  sources against stubs and runs its harness, which is not native behaviour. If the crash turns out
  to live elsewhere (for example in the vault render that follows the unlock), the next build keeps
  the trace and the diagnosis stops being blind.
- The two Apple build lanes were audited, and the audit's first finding is that they have not run:
  every iOS and macOS failure since 2026-12-14 is a queue cancellation, not a build. The annotations
  say so — `The job was not acquired by Runner of type hosted even after multiple attempts`, beside
  `Due to capacity constraints, jobs targeting macOS arm64 runners may experience longer queue
  times` — and those runs have zero steps recorded, so no code was visited. The last green iOS run is
  49107019264 (`5ec3bf4`, 2026-12-13) and the last green macOS run is 49266475492 (`10202ce`,
  2026-12-14); the tree has since taken two merges that touch 44 Swift files, so neither lane is
  proven for it. Both stay `workflow_dispatch`-only by the recorded decision, which is why they went
  quiet rather than red.
- The macOS lane could not say why it failed. It ran `:desktop-compose:packageDesktop` without
  keeping the Gradle log, so its last real failure (run 48473633825) published `Process completed with
  exit code 1` and nothing else — the same blindness that made the Android outage of run 49967382259
  unreadable. It now writes `reports/macos/build.log` with `--console=plain --stacktrace`, calls
  `scripts/report-build-annotations.sh` in its three modes, and uploads the log on every outcome,
  exactly as the Debian and Windows lanes do.
- The iOS lane reported Xcode's diagnostics as notices but never the Gradle cause behind a failed
  framework link; it now runs the shared reporter over `ios/build-log.txt` as `::error::`
  annotations beside the existing Xcode-oriented step, so a Kotlin/Native link failure reads the same
  in the Checks tab as an Android or desktop one.
- A test target was carrying two test files less than the directory it is supposed to build:
  `ios/Tests/OfflineOTPKitTests` holds `InputPolicyTests.swift` and `ThumbnailCatalogTests.swift`, and
  `OfflineOTPAppTests` in `ios/project.yml` listed neither, so `xcodebuild test -scheme OfflineOTP`
  never compiled them (`InputPolicyTests` was even edited in the last merge). Both are listed, and
  `test_ios_app` now fails when a file in that directory is in no target, when the target names a file
  that is not there, or when a listed path is missing — XcodeGen resolves a directory target but this
  one is a hand-kept list, which is how the drift happened.
  `scripts/tests/test_workflow_build_diagnostics.py` is the new guard for the rest: every lane that
  can fail inside Gradle must keep a log, report it in the reviewed modes, and report a path it
  actually tees. Guard suite: 2189 tests, OK. Not run: any Apple lane, Xcode, Gradle.
- The Android build compiles again. `SecureCaptureActivity` declared `private val lifecycle =
  QrCaptureLifecycle()`, which hides `ComponentActivity.getLifecycle()` — a hard Kotlin error
  (`VIRTUAL_MEMBER_HIDDEN`, "'lifecycle' hides member of supertype 'ComponentActivity' and needs an
  'override' modifier") that failed `:app:compilePlayDebugKotlin` and every other variant on master
  (run 49967382259, `cfe4c5b`). The field is now `captureLifecycle`; all capture behaviour, the
  scanner guards that name its calls, and the iOS `QrCaptureScanner.lifecycle` (a Swift class, not a
  `ComponentActivity`) are untouched. The sandbox stayed green through the failure because
  `FragmentActivity` — the base of the stub `AppCompatActivity` — did not inherit a lifecycle, so the
  stub chain now implements `LifecycleOwner` and exposes `lifecycle` as the platform does (the
  androidTest `ComponentActivity` stub too); a shadowing member is now a sandbox compile error, proven
  by reintroducing the old declaration (`error: 'lifecycle' hides member of supertype
  'FragmentActivity'`). `test_scanner_surface_ownership` pins the stub ownership and scans all app
  sources for a `lifecycle` declaration. Guard suite: 2180 tests, OK; `run.sh` 436 contract tests;
  `compile-ui.sh` frame tests and phase 7 green; `compile-android-tests.sh` COMPILE OK. Not run
  locally: Gradle, Xcode, device.
- One vault view for the JVM hosts. `ui/src/jvmHostMain`'s `VaultScreen.kt` and the Android-only
  `VaultComposeView` were two files for one screen: the view subclassed `AbstractComposeView` only
  to create a composition, publish frames and own the entry editors, while every pixel came from the
  shared renderer. Both are now `VaultView.kt` in the shared source set — `VaultView` is the screen
  and `VaultViewHost` is the same state holder without being a View. Android mounts it in a plain
  `ComposeView` with the same composition strategy, the desktop composes `VaultView` directly, and
  the `NoticePage` contract moved to the shared host package so the notice timer no longer names an
  Android-only type. Frame generation, action guarding and every `owns*`/`clear*` editor check are
  unchanged.
- One adaptive rule for the vault and secondary pages. `SharedAdaptiveContent`
  (`ui-foundation/…/SharedAdaptiveLayout.kt`) is the only place width is decided: below 600 dp the
  column fills the viewport as before, wider viewports centre it at a 720 dp measure (600/840 dp
  breakpoints). Both the vault scaffold and the shared page frame use it. Mobile system-bar and IME
  padding stays host-side — Android's `ActivityContentInsets` still applies it before the frame
  measures — so the phone keeps its safe-area inset and no build gained a second layout. The Compose
  sandbox stub gained the `BoxWithConstraints` surface this uses.
- Desktop wording resolves through the shared catalogue again. The secondary-page projection was
  called without `locale`, so page chrome and section titles fell back to English inside translated
  vaults; the backup-timestamp row called `VaultSettingsStrings()` with no locale and stayed English
  everywhere; and the PIN/counter dialogs were constructed in the desktop host with their own English
  literals. The page now receives `locale`/`PortablePageChrome.of(locale)`, the timestamp row uses the
  same resolver, and the two duplicated sentences were deleted in favour of the shared
  `VaultDialogStrings` defaults (which adopted the more explicit desktop wording). New guards:
  `test_shared_vault_view.py`, `test_shared_adaptive_layout.py`, `test_shared_wording_locale.py`.
  Verified by `scripts/kotlin-sandbox/compile-ui.sh` (411 presentation tests, 7 platform tests, all
  phases type-check) and the Python guard suite (2089 tests, only the pre-existing PyYAML import
  errors). No device, Gradle build or desktop window was run, so the adaptive column is not measured
  at runtime.

- One row set for the settings and backups pages, on every build. `VaultPageBody` states two bodies —
  `SETTINGS` (eight sections, from the settings inventory) and `BACKUPS` (four sections, from the tools
  inventory) — and both JVM hosts project those same bodies; the per-host names (`SETTINGS_ANDROID`,
  `SETTINGS_DESKTOP`, `BACKUPS_ANDROID`, `BACKUPS_DESKTOP`) and the `absent` list are gone rather than
  aliased. A row a host cannot answer now disappears because a capability is missing
  (`SettingsCapability` for the settings page, `BackupOverviewSnapshot.handedOffActions` for backups),
  never because a host listed a different row set; the phone's four bar-only rows (change password, hide
  issuer, about, appearance) are stated as capabilities it does not claim, and the automatic-backup row
  is stated on every build with the phone's backups projection simply not answering it. Guards:
  `test_vault_page_bodies.py`, `test_vault_surface_catalogue.py`, plus the contract's own
  `VaultPageBodyTest`/`OverviewProjectionTest` capability matrices.
- One navigation for settings and backups. `VaultRoute` names the two pages once, `VaultSecondaryPage`
  wraps a route (identity, body and back policy in common), and Android reaches both through
  `MainActivity.openVaultRoute` and its `VaultPageNavigation` instead of two hand-written
  `startActivityForResult` call sites — the host still supplies the window, which is the only platform
  difference left. `BackupActivity` and `SettingsActivity` open their page through the same
  `VaultPageNavigation` the desktop workspace runs, and the unused `ui`-side page projection
  (`VaultSecondaryScreen.kt`) was deleted with its import.
- Desktop wording for the remaining dialogs resolves through the catalogue. `PreferencesExportWording`,
  `SharedProgressWording` and `CopyFieldWording` (`ui-foundation/…/WordingResolvers.kt`) resolve each
  field's declared Android key for the host locale and fall back to the class's English default, so the
  desktop no longer constructs `PreferencesExportStrings()`, `SharedProgressStrings()` or
  `CopyFieldStrings()` bare; fields with no translated face on any build (five copy labels and every
  `VaultFailureStrings` sentence) stay at the shared English default and say so in the resolver. What
  this does not prove: the catalogue carries faces for only part of this wording, so a language switch
  is still unmeasured for it, and no desktop window or Android device was run.
- The instrumentation suite compiles against the shared view again. `ComposeVaultDeviceTest` still
  built `VaultViewHost(activity, …)` and drove `ConfirmedSecretPreferenceComposeView` with the
  pre-migration literal-string constructor, so `compile-android-tests.sh` reported 30 errors in a file
  no sandbox gate compiled. It now constructs `VaultViewHost(strings, actions, appearance, …)` with no
  activity argument, returns `asImageBitmap()` from its artwork loader (the loader's type is the shared
  `ImageBitmap`, not Android `Bitmap`), and drives the shared authentication entry the way the app does:
  a portable `AuthenticationPasswordEntry` with a fixture port supplies every word, the view is built as
  `ConfirmedSecretPreferenceComposeView(activity, entry, blockAccessibility, blockAutofill, onSave,
  onDismiss)`, and dismissal is asserted through the form's own `CredentialPairState` rather than a
  removed `releaseInput()`. Replay is still refused: `confirm()` after dismissal saves nothing.
- Verified after these changes: `scripts/kotlin-sandbox/run.sh` exit 0 (436 contract tests, 271 sandbox
  marks, all artwork checks passed), `scripts/kotlin-sandbox/compile-ui.sh` exit 0 (411 presentation
  tests, 7 platform tests), and `scripts/kotlin-sandbox/compile-android-tests.sh` exit 0 (`COMPILE OK`,
  24 instrumentation files). The Python guard suite is **2178 tests, OK** — the eight modules that only
  reported import errors before load and pass once PyYAML is installed, which `README.md` already names
  as the requirement; they are not excluded. Still unproven: no Gradle build, no emulator or device, and
  no desktop window, so the instrumentation assertions and the adaptive column are compiled, not run.

- Support current encrypted SSHBoss category-backup import for sessions and SSH keys
  only; exclude host trust/settings and reject legacy import formats. Existing
  credential export remains separate. Add synthetic fixtures and unrun specifications.
- Expose Debian/Windows/Android release compiler and Gradle failure annotations.
  This improves diagnosis; no successful rerun is recorded for these changes.
- Refresh project/store/build documentation, remove stale tag/LinSCP feature claims,
  and label historical audits and test counts rather than treating them as current evidence.

- Share recoverable one-shot UI completion ownership for desktop workers and Android
  hardware discovery. Retain results across rejected wakeups without repeating writes
  or device commands; retire queued results on disposal. Share write-lease recovery,
  iOS editor-child retention, picker presentation and vault-rekey/backup-export input
  admission. Guard export callbacks and QR capture reentry/replacement. Added specs
  remain unrun; no builds/tests/workflows ran.

- Share editor draft initialization, defaults and credential masking; route Android
  editor subnavigation through common replacement/retention policy. Use one password
  alias policy in form seeding and record updates, preserving blank masked aliases.
  Share preferences-import preview/apply admission across byte and detached-plan
  readers, blocking recursive apply and stale completion. Specs remain unrun.

- Share hardware seed-copy selection/consent/snapshot/completion across all three
  hosts. Reuse common copy/enrollment stages in presentation, disable terminal write
  controls, preserve cancellation uncertainty, and remove iOS native hardware-busy
  state. Added/migrated specs are unrun.

- Share hardware OATH command admission/completion and enrollment lifecycle across
  desktop, iOS and Android. Retire mutation listings before transport, reject stale
  results, reserve enrollment completion before saving native envelopes, and reuse
  the common enrollment stage directly in desktop presentation. Handle Android
  discovery executor rejection without retaining command material. Specs are unrun;
  no builds/tests/workflows ran.

- Move generic desktop file-import read/selection/install state to a common flow,
  bind requests to generation/key identity, and reserve selection before callbacks
  can reenter installation. Reuse shared SSHBoss candidate labels. Specs are unrun.

- Share ordinary restore preview/read/confirmation lifecycle across desktop, iOS and
  Android post-decrypt preview, with generation-bound admission and single-use install.
  Route iOS FairEmail/Thunderbird selections through shared plaintext disclosure before
  serialization. New regression specs are unrun; no builds/tests/workflows ran.

- Move backup-password source selection and explicit legacy-password removal consent
  into one common flow. Preserve atomic source/removal writes and wrapped credentials;
  retain failures for retry and revoke consent on dismissal or session replacement.
  Source selection does not execute backups. Added/migrated regression coverage is
  unrun; no builds/tests ran.

- Move automatic-backup mode into the common choice flow. Keep Off available without
  prerequisites, recheck readiness before enabling, and share the readiness policy
  with native persistence. Retain failed edits for retry and block reentrant saves
  during capability checks. Added/migrated regressions are unrun; no builds/tests ran.

- Move panic-response and backup-broadcast checklists into the common boolean settings
  flow. Share wire allowlists with native storage, retain failed edits for retry, and
  request native screenshot/notification effects only after accepted common completion.
  Saving configures policies only; it does not execute panic actions or schedule work.
  Regression coverage is unrun; no builds/tests ran.

- Move desktop/iOS appearance-pair save execution into common code. Desktop retains
  failed edits for retry and atomically writes both preferences; iOS separates disk
  persistence from accepted live theme publication without resetting inactivity.
  Added storage/workflow regressions remain unrun; no builds/tests ran.

- Move Android locale/theme option schemas, route eligibility and changed-value recreation
  decisions into the common choice flow. Defer native listener recreation until common
  save completion is accepted; preserve external preference-change handling and no-op
  saves without recreation. Added/migrated regression coverage is unrun. Whole-app
  consolidation remains incomplete; no builds/tests ran.

- Move standalone reveal-timeout validation and save/retry into a common numeric flow.
  Preserve its 5–60 second editor range and retain entered text after failed writes;
  Android storage uses the same common schema. Existing HOTP editor clearing behavior
  is unchanged. Added/migrated regression coverage is unrun; no builds/tests ran.

- Move single/double-tap and backup-retention option schemas, validation and save/retry
  lifecycle from Android Activities into common code. Share the offered retention
  counts with the native writer, refuse malformed resource catalogs, and retain the
  edited selection after failed persistence. Added regression coverage remains unrun;
  whole-app GUI consolidation is still incomplete.

- Move auto-lock and production card-display save sequencing into common flows across
  Android, desktop and iOS. Retain edited card-display selections on save failure,
  reject stale completions, and separate persistence from live publication. Add unrun
  regressions and source ownership guards. Retire desktop's partial card-display save
  APIs in favor of a mandatory atomic selection writer; bind settings requests to the
  generation at dialog opening. Whole-app consolidation remains incomplete. No builds/tests run.

- Consolidate search-field editing: Android's two routes and desktop use the common
  operation flow; portable/iOS and native hosts share one checklist renderer. Move
  screen privacy, input protection, vault behavior and backup-file checklist schemas
  and submission lifecycles out of Android Activities into common code. Preserve
  typed storage/session/resource adapters. This is not yet a complete removal of
  host-owned presentation/workflow logic; other settings and vault projection paths
  remain to be consolidated. No builds or tests were run.

- Remove entry tags from the unreleased app: entry metadata, forms, cards, filters,
  search fields, settings and provisioning no longer carry them. Existing entry tag
  payloads are discarded rather than retained as extensions; andOTP import does not
  adopt its tags. Biometric enrollment changes are retained. Builds and tests have
  not been run for this work.

- Android: offer an **Enable Biometric Unlock** checkbox beneath the vault password and in
  the setup wizard. Enrollment follows successful password verification/vault creation;
  Settings retains a disable-only action for enrolled vaults.

 * Replace unreleased LinSCP interchange with SSHBoss across Android, desktop and iOS: shared forms, adapters, resource identifiers and codecs now use SSHBoss names. Adopt `SSHBVLT2`, `sshboss1$` and current `sshboss_*` metadata without old-format aliases. Keep complete session JSON, CA/TLS material, cached host keys, transfer presets and unknown columns. Route JVM credential documents through the common interpreter and remove its lossy duplicate row reconstructor, preserving arbitrary entry extensions too. Refresh synthetic crypto/framing fixtures and source guards; no tests/builds were run and native interoperability remains unverified. See SSHBoss interoperability.

 * Display versions now use fixed-AKST `YY-MM-DD-HH`, without the `V` prefix or minutes. CI freezes the build epoch before compilation so Android/iOS/desktop embedded labels match their lowercase versioned APK, IPA and ZIP filenames. Debian portable artifacts are now ZIPs preserving executable modes and symlinks, with an extracted-launcher check; desktop checksum files name the versioned archives. Numeric upgrade/package versions are unchanged. Builds within the same hour share a display label. No tests or builds were run for this change; native packaging and added/updated guards remain unverified.

 * The Kotlin Native iOS validation workflow is deleted. It ran on every pull request touching its path filters onto macOS-26 runners this repository does not reliably get — zero-step cancellations after ~15 minutes of queue — and on the runs that did execute it reported green while the iOS build kept failing, so it bought merge-time signal for nothing and spent the same runner allocation `ios.yml` waits on. At that point `:shared-domain:desktopTest`, the one task no other workflow ran, was added to the dispatch-only desktop validation workflow beside the other three `desktopTest` tasks (ubuntu-24.04, windows-2022 and macos-15 — the macOS leg still spent a macos-15 runner, but no pull request waited on it). At that point, the iOS workflow still duplicated the Release framework link and simulator test; a later change retired simulator validation and kept the Release device framework for IPA packaging. The three `compileIosMainKotlinMetadata` tasks ("for CodeQL's sake") were not carried over: CodeQL's Swift leg has been cancelled with zero steps on every master run, including after the #263 merge. Also deleted: the failure-only coordination-log summarizer and its guard; it existed only for this lane and printed a fixed-schema numeric count. Kept: `scripts/report-build-annotations.sh` and its guard, rewired to pin the Android debug job's wiring (its only other caller). The uncommitted `scripts/jvm-tests/org/junit/JUnit4.kt` widening (`message: String?` on the eight assert methods) is part of this revision: it lets kotlin-test's assertion messages (nullable) reach the stand-in, so the shared-domain diagnostic harness reports **395 tests, 395 pass** instead of dying on NPEs. Verification: guard suite **1974 tests** — OK standalone (1982 less the two deleted guard files and one removed budget-pin test method; **1975** on a tree that also carries the MainActivity host split); `scripts/run-jvm-tests.sh` **476/476**. Not run: Gradle, Xcode — the compose-desktop edit is source-verified only; at the time, confirmation was deferred to the next desktop-validation dispatch on a non-Apple runner.
 * The Android resource link is green again — it has not been since the rooted-device notice landed. CI runs 48594966648 (master @ 316f411, #260), 48718803460 (#261) and 48753737031 (#262) all failed in `:app:mergeFdroidDebugResources` with `Can not extract resource from com.android.aaptcompiler.ParsedResource@…` — the generic wrapper the in-process aapt compiler throws; the actionable line ("unescaped apostrophe in string", pointing at the resource) lives in the diagnostic annotations, not the exception. Root cause: `intro_rooted_warning` in `strings_intro.xml` was written `don&apos;t`, but the XML reader hands aapt2 a raw apostrophe after entity decoding, and aapt2 requires `\'` (or a double-quoted string) — the one res file the green→red delta contained, and the one res change in #260. The string now reads `don\'t`, matching the 117-locale convention. `scripts/tests/test_resource_values.py` — the host-side guard written for exactly this failure (it names the `mergeFdroidDebugResources` / `ParsedResource` symptom in its docstring) — only scanned raw apostrophes and stayed green; it now decodes XML entities (`html.unescape`) before the scan, and its docstring records why `&apos;` is not a valid escape. Verification: the merged `values/` directory (main + debug overlay, 1076 entries) compiled clean with a local aapt2 (2.19-7832930 — the buildTools 37 binary cannot run here, and the rule is version-stable); guard suite **1982 tests** — OK. Not run: Gradle, Xcode.
 * The iOS build's compile failure behind `ios.yml` is fixed at its root. Run 48718884840 (master @ 9a8baa12, workflow_dispatch, Xcode 26.6, iphonesimulator 26.5) failed in the App target with `ComposeVaultHost.swift:938:49: error: incorrect argument label in call (have 'current:blackInAuto:', expected 'current:blackAuto:')` and `** BUILD FAILED **` (exit 65): the call site still passed the Kotlin parameter's pre-rename label `blackInAuto:`, while the declaration in `ui-contract/.../VaultPreferenceSurfaces.kt` (`appearance(current: String, blackAuto: Boolean)`) exports as `appearance(current:blackAuto:)` — the same class of defect the earlier App-target audit swept for, missed by it. The call site now passes `blackAuto:`; the `draft["blackInAuto"]` dictionary key and `store.themeBlackAuto` are unchanged. No Swift compiler runs on this host — the fix is source-verified and the guard suite passes (**1982 tests** — OK); the confirmation is the next `ios.yml` dispatch on a ref that contains it. Not run: Xcode.
 * The LinSCP interchange file is split by responsibility. `LinScpCredentials.kt` stays the public surface — the column constants (`SESSION_JSON_COLUMN`, `SSH_KEY_LABEL_COLUMN`, `TUNNEL_KEY_LABEL_COLUMN`, `LSCP1_PREFIX`, `MASTER_KEY_BYTES`, `FILE_MAGIC_TEXT`, the Argon2id/SALT/NONCE/GCM constants) and the `@JvmStatic` entry points, now one-line delegates — and five `internal object` shards own the implementation: `LinScpVault.kt` (the `LSCPVLT2` container, Argon2id/AES-256-GCM frame, `importBytes`/`openVault`/`exportVault`/`exportPlain`), `LinScpIni.kt` (`BackupBundle`/`sessions.ini` ingest, the session export JSON and URL rule, the protocol/port/toggle vocabulary), `LinScpRows.kt` (SSH/login row encode/decode, canonical Base32, row validation), `LinScp1Codec.kt` (the `lscp1$` blob master-key parse and authenticated decrypt), `LinScpText.kt` (strict UTF-8/JSON helpers). Call sites are unchanged — the phone, the desktop, the JVM tests and `Checks.kt` all keep `LinScpCredentials.*`. Guard pins moved with the split (`test_linscp_support`, `test_no_openpgp_engines`, `test_shared_interchange_workflow`, `test_cross_build_second_pass`, `test_cross_app_feature_parity` extended to pin the shards' existence); no assertion was weakened. Verification: `compile-core.sh` 455/455, `scripts/run-jvm-tests.sh` 476/476, sandbox `run.sh` (47/47 contract, 466/466 artwork) pass, guard suite **1982 tests** — OK. Not run: Gradle, Xcode, aapt, device.
 * The four Android host notices lost their hand-copied timer. `TimedNotice.kt` (`ui/…/ui/host`) is the one place a transient notice is scheduled now — one `NoticePage` interface (`showNotice(message): Long` / `dismissNotice(revision)`), one `TimedNotice` helper (cancel-remove-before-post, `SharedFeedback.DURATION_MS`) — and the four pages that show notices implement it: `VaultComposeView`, `VaultPageComposeView` and `AboutScreenComposeView`. `MainActivity.showVaultFeedback`, `SettingsActivity.showSettingsFeedback`, `BackupActivity.showBackupFeedback` and `AboutPageHost`'s About page each collapsed onto `feedbackTimer.show(page, message)` (their own `clear…Feedback`/teardown paths call `clear()`); the `Handler`/`Looper` field and the `Runnable { page.dismissNotice(revision) }` copy are gone from all four hosts. Guard pins moved with the fold: the lifetime guard now reads the helper and asserts the hosts use it; the cross-build audit's evidence fact became the host call sites plus the helper's schedule line; the About-page parity citations re-anchored. No behavior changed. Guard suite: **1982 tests** — OK; `compile-ui.sh` (411 + 3) and the sandbox `run.sh` (47/47 contract, 466/466 artwork) pass.
 * Two more single homes land after the scaffold fold. The artwork-picker tail shared by the four secret forms (`SharedEmailAccountDialog`, `SharedEmailEditDialog`, `SharedManualEntryDialog`, `SharedPasswordEntryDialog`) — the `SharedThumbnailPickerDialog` render, the blank-means-keep rule, and the dismiss path — now lives in `SharedArtworkThumbnailPicker.kt`; the caller keeps its own `pickingThumbnail` state and the `input.copy(thumbnail = …)` update, the edit-only form keeps its always-keep-initial rule (`keepOnBlank = true`) and its `!busy` selection gate by passing `keepOnBlank` and gating inside its own `onSelect`, so no behavior changed. The submit rule of the five secret-bearing shared forms (snapshot → live draft replaced by its `withoutSecrets()` copy → `onSubmit`) now lives in `FormSubmit.kt` (`secretFormSubmit`), pinned by the guard suite at the call sites and on the wipe-before-submit order inside the helper. Both files join `run.sh`'s compiled list (`test_shared_sources_are_compiled` requires it); guard pins moved with them (`test_compose_ui_module`, `test_secret_state_guards`, `test_build_unification`); the adapter `ui/src/androidMain/.../EmailPasswordDialog.kt` keeps its pinned literal. No assertion was weakened and no behavior changed. Guard suite: **1981 tests** — OK; `compile-ui.sh` (411 frame-layer + 3 desktop-compose) and the sandbox `run.sh` (47/47 contract, 466/466 artwork) pass.

 * The audit passes left the tree with dozens of hand-copied scaffold pairs, one strict-parse prelude typed twice and five private write spines — this round collapses those into single homes. The tracked-prompt scaffold is now one generic helper per host: `showTrackedPrompt` in `MainActivity` (11 call sites: storage location, password-export archives/chooser/confirm, card display, search fields, auto-lock, used-tokens, email- and Thunderbird-export selections) and `showTrackedSettingsPrompt` in `SettingsActivity` (27 call sites, plus its `onDismiss` hook now carrying the preferences-import byte wipe and the separate-backup-password field release on every dismissal path — close, save, back, tap-outside) — each replaces a per-dialog `var host` + identity-check + `setOnDismissListener` copy, and `MainActivity` also folds its four pending-plaintext-export save tails onto one `completePendingExport`, its four picker-resume guards onto one `vaultResumeReady`, its email-import teardown onto one `clearEmailImportState`, and its two lifecycle teardown clusters (lock and destroy) onto one `dismissTransientPrompts()`. The desktop's five plaintext exporters share one worker handoff now: `ExportWriteSession` (the worker takes the payload exactly once, cancellation only drops what has not been taken, the terminal outcome reaches the UI thread only while the authorizing request is still current) and the `PlaintextExportControl`/`SingleSelectExportControl`/`MultiSelectExportControl` base in `PlaintextExport.kt` (one `PlaintextExportStatus` enum replaces five private `Status` enums, one pending-request lifecycle, the currency re-check before bytes reach the worker, the outcome→status mapping) — `ComposeMain.kt` and every guard that pinned the old private copies follow the new shape. The Android pair got the same treatment: `AndroidVaultController` dispatches single and double tap through one `dispatchCardTap` and hosts all four "choose a field to copy" dialogs through one identity-tracked `showFieldChooserDialog`. The duplicated micro-rules moved once each: `CsvPrelude` (the strict UTF-8/BOM/record/header prelude behind both CSV codecs), `EmailFieldSync` (the legacy POP/STARTTLS ↔ protocol/encryption flag sync, shared by the core and ui-contract email validators), `ImportBatch` (the bounded, wipe-on-failure import accumulation, replacing two copies in the password and Thunderbird importers), `DesktopLayoutSettings.from(vault, controller)` (the controller binding list, moved out of the Compose host into one owned place) plus its `cascade()` (the ordered, all-or-nothing appearance-save rule, with the stale-request abort distinguished from a failed step), and `AtomicFiles.writePreservingStaging` (the vault-document promote that keeps recoverable `.new-<uuid>` bytes on failure, now shared by `NioAtomicFileStore` instead of a private copy). `:core`'s test fixtures (`RfcTestVectors`, `MigrationProtobuf`, `EncryptedFairEmailBackup`) are wired through `java-test-fixtures` into the JVM, desktop and Android instrumentation suites, deleting the on-device test's inline RFC constants and the desktop's private protobuf/FairEmail writers. The one generated table that existed twice is single-sourced: `:core`'s `ThumbnailAssets.kt` is deleted; every JVM/Native client reads `PortableThumbnailAssets` (`:ui-contract`), and `generate_thumbnail_assets.py` emits only that. The LinSCP export dialog now refuses an unpaired UTF-16 surrogate in the export password — `UnicodeWellFormed` gained the Swift-facing `String` overload and the iPhone's vault-creation, encrypted-backup and plaintext-export guards call the shared check; `LinScpExportStrings.passwordBrokenCharacter` is the new wording (Android maps it to `intro_password_invalid_characters`), closing one more Argon2id-collapse path of the class the setup gate closes. The shared-ui-feedback and parity guards moved with the folds (ownership read as `isOwned()`, confirm-secret wipe pinned to the tracked hook, export results pinned to `completePendingExport`) and the parity-doc citations re-anchored for the line shifts. Guard suite: **1981 tests** — OK. The sandbox toolchain (jdk4py JDK, kotlinc) now fetches on this host, so the Kotlin side is compiled and run, not only scanned: `scripts/kotlin-sandbox/run.sh` (every check passes, ui-contract commonTest 47/47, artwork 466/466), `scripts/run-jvm-tests.sh` (476/476), `compile-core.sh` (455/455), `compile-ui.sh` (411 frame-layer + 3 desktop-compose, all pass) and `compile-desktop.sh` (487 pass, 2 skipped) — Phase 3 of the sandbox now compiles the full `:shared-domain` source set instead of `OtpTiming.kt` alone (the contract references more of the domain edge than the clock), and the JVM/androidTest stand-ins compile `:core`'s `java-test-fixtures` the way Gradle does. The no-logs re-pin also landed: the QR decode contract asserts stderr stays empty (the Java used to print each reported failure's stack trace; the convention deleted the printing and the check was stale). Two real defects the desktop gate caught are fixed: `MultiSelectExportControl.choose` and `SingleSelectExportControl.choose` had lost the trailing currency re-check after `active()` (a reentrant guard could confirm a dismissed request — restored, matching `beginWrite`), and `VaultSessionState.setCounter` refused `MAX_COUNTER`, which `CounterAdvance.isValidValue` stores (the dialog accepted it and the write dropped it — now `isValidValue` gates, negatives included). GoldenInteropTest's restore round trip now expects the adopted-visible document (`details_visible:true` on restore, per the restore-adoption rule), and the desktop hardware-copy warning assertion follows the shipped `seedUncertain` sentence. Not run: Gradle, Xcode, aapt, device. The Android instrumentation sources now compile against the no-SDK stand-in too (`compile-android-tests.sh`): the stand-in compiles the debug source set alongside them (`TestHostActivity` lives there), the R-stub generator also scans the instrumentation and debug sources and was regenerated (`R.string.format_custom_period` ships in both locale files), the plain `Activity` stub declares `dispatchTouchEvent` — the androidx `AppCompatActivity` stand-in overrides it, as the platform does — the View stub carries the platform `get/setImportantForAccessibility` pair, the JUnit shim grew `assertSame`, and the suite's own drift was fixed at the call sites: `requireNotNull` around the stand-in's nullable `findViewById` and `layoutParams` results, named `artworkLoader` arguments, `VaultPageComposeView.clear()` where that page has no `close()`, and the busy label plus a named `onAction` for `AuthenticationComposeView` — 24 files, zero errors, and no assertion was weakened or dropped to get there. The stand-in only type-checks that suite; running it still needs a device or emulator. Recorded, not fixed: the fold cannot express the password-change, URI-import and unavailable-vault prompts (custom dismiss semantics), which stay hand-rolled on purpose; the remaining `settingsConfirmationPrompt` literal sites are pinned as-is. The Swift sources are unverified here (no Xcode on this host) and ride the Kotlin/Native workflow; the Kotlin side above is compiled and run on this machine.
 * A self-audit exists, labeled as exactly that (2026-12-10). The self-audit reviews this checkout's security surface — manifest/components/permissions, code-execution and deserialization sinks, secrets at rest, deep links, link trust, network behavior, logging/telemetry, supply chain, distribution/license — with an explicit verification boundary (no Gradle/Xcode/aapt/device, no network fetch, iOS Swift compile unproven) and a findings register F1–F10 (F2 fixed on this branch; F1 open until `gradle/verification-metadata.xml` is generated on a networked host; F3–F10 recorded, none silently tolerated or fixed). It is written by the AI coding agent that works on this repository and is **not** an independent or external audit and must not be cited as one. New: the no-logs convention and the supply-chain sha256 path are recorded adjacent to it; the documentation index lists both.
 * “No logs” is now also a written convention, not only a guard (2026-12-10). It states that production code never writes to a log, a console or a stack-trace sink — not “secret-free” logs, no logs. The entry explains why (a log is the cheapest way to move a secret across a trust boundary the app does not control), what the guard bans in production sources (`android.util.Log`, Kotlin `print`/`println`, `System.out`/`System.err`, `printStackTrace`, `NSLog`, `os_log*`, `Console.*` — scoped to `app`, `core`, `desktop`, `desktop-compose`, `shared-domain`, `ui`, `ui-foundation`, `ui-model` and the iOS app and kit, excluding test/tooling source sets), what to do instead (return the outcome; a user-visible sentence typed once and shared; a plain AWT dialog for fatal desktop startup; best-effort paths that leave UI-readable state, never a written line; debug locally, never committed), what reviewers additionally reject (any logging framework/dependency, stack traces as diagnostics or clipboard content, “just one line” in hot paths), and the rule's history and limits (the 2026-12-10 sweep removed 11 `Log` calls and 7 stack-trace/print sites; `test_no_production_logs.py` enforces the absence; observability needs a new, reviewed decision — never an inline `Log.d`). “Contracts and focused guides” in the documentation index lists it and the supply-chain entry reflects the sha256 path.
 * The supply-chain trust model gains a concrete one-command path to artifact hashes (2026-12-10). Decision: **simple sha256 checking**, no PGP ceremony and no new CI machinery — Gradle applies a committed `gradle/verification-metadata.xml` to every build by itself, so the fix is one networked run, not a pipeline. The documented command is `./gradlew --write-verification-metadata sha256 writeDependencyInventory` (rather than `help`, which would leave the project classpaths unrecorded); `gradle/dependency-inventory.gradle` now also records the `fdroid/play × debug/release` AndroidTest compile/runtime classpaths, so the inventory that names every resolved artifact a build can fetch — and the verification metadata it generates — covers the compose-validation lane too. The supply-chain record restates the gap honestly (the file does not exist yet; this workspace cannot reach `dl.google.com`, `repo.maven.apache.org` or `services.gradle.org` — the wrapper itself cannot download the distribution here), states what sha256 proves and does not (bytes, not publisher safety; the CI Google mirror becomes integrity-neutral once the file lands), and keeps the PGP path as a documented but unchosen addition. `test_supply_chain.py` gains two checks: the inventory must keep the AndroidTest classpaths, and a committed `gradle/verification-metadata.xml` may never be a placeholder (it must carry `<sha256>` entries and non-trivial size). Guard suite: **1981 tests**, 3 skipped — OK.
 * The Google Play listing is current again for the first time since the rebrand (2026-12-10). The five legacy seven-inch screenshots (the pre-rebrand app — retired branding, old layout) are deleted, and the listing gains `title.txt`, `short_description.txt` and `full_description.txt`, written from the README and docs: the offline guarantee (no `INTERNET` permission on Android), the supported entry types (TOTP/HOTP/Steam/mOTP, secure notes, SSH keys, passwords, email accounts), the modern algorithms (Argon2id v1.3, AES-256-GCM), the backups (full backup, `.json.aes` export, automatic backups) and the platforms (Android, Debian, Windows, macOS — iOS in progress, and the copy says so). The full description is explicitly non-overclaiming: no audit claim, no certification, no “open source”. The two current artworks stay, byte-pinned. Screenshots are deliberately absent (Play needs them; they must come from a current build — none were fabricated), and only `en-US` exists. The README's contributing footer no longer points at inherited screenshots, `fastlane/README.md` records the refresh and what is still missing, and `test_fastlane_listing.py` now pins the refreshed state (exact file set, artwork SHAs, Play's length limits, the required copy phrases, and the absence of the retired branding anywhere in the listing). Guard suite: **1979 tests**, 3 skipped — OK.
 * The first-run password now says what it is and cannot be half-typed (2026-12-10). Initial setup states on every build that any characters are allowed — any language, any emoji, any symbol — and that text is counted in UTF-16 code units: most characters count as one, emoji count as two, and half of such a character (an unpaired part) is not allowed. That state was actionable, not just informational, and it closes a real collision: Kotlin/Swift strings can carry an unpaired surrogate, the KDF UTF-8-encodes the password before Argon2id, and the encoder collapses each unpaired unit to U+FFFD — so two different typed passwords could derive the same key. `UnicodeSurrogates.hasUnpairedSurrogates` (`:shared-domain`) is the one check; the wizard gate, the Android credential form, the Android and desktop change-password flows, the separate backup-password and restore-into-new-vault flows, the encrypted-export password prompt, and the `prepareAuthCredentials` creation backstop all reject a lone surrogate at the moment a credential is created or changed (the KDF deliberately still accepts one, so an existing vault created with a broken password still opens). No trimming, normalisation or reordering is applied — a password is bytes, not text to clean up. The wizard's gate is now real on every build: `SetupWizardState`'s default validator became the full baseline (8–1024 characters, confirmation must match, well-formed) instead of a silent no-op, which is what the iPhone was mounting and passing every credential with; the desktop's match-only validator went away in favour of the same shared baseline; Android keeps its own localized validator with the identical rules. The rekey floor moved from 6 to 8 (`PortableRekeyInput.MIN_PASSWORD_CHARS`) to match `AUTH_MIN_PASSWORD_LENGTH`. The password section also carries the UTF-16 hint on Android (`strings_intro.xml` `intro_password_utf16_hint`), the shared value and its English default (`SharedSetupWizardStrings.passwordHint`). Initial setup now warns when the device appears rooted (`intro_rooted_warning`, shown only by the Android wizard when the heuristic fires — build-tag `test-keys` or a well-known `su` path; it never runs another program and never blocks setup), advising that secrets should not be stored if the user did not root the device themselves. A stale compose device test for the wizard (legacy constructor call and three-step `1 / 3` expectations against the two-step flow, with the nav labels in the wrong value) was rewritten to the two-step flow it now mounts. Guard suite: **1976 tests**, 3 skipped — OK; two citations in the settings-parity table re-anchored for the line shifts. Not run: Gradle/Xcode/aapt/device — the Kotlin changes ride CI; the sandbox cannot compile them here.
 * A supply-chain and security pass over the app and the release inputs (2026-12-10). Logs are now zero, not just secret-free: every `android.util.Log`, `println`/`print`, `System.out`/`System.err`, `printStackTrace` (11 Log calls + 7 stack-trace/print sites across the Android sources and the desktop-compose entry point) is removed, `test_no_production_logs.py` fails the build on any occurrence in production sources, and the desktop's fatal-startup failure (vault directory cannot be opened) now reports through a plain AWT dialog instead of stderr — no Swing (the desktop-compose module is Swing-free by guard), consistent with the no-logs rule. The vault password floor moved from 6 to 8 (`Constants.AUTH_MIN_PASSWORD_LENGTH`, iPhone `InputPolicy.minVaultPasswordChars`, `Checks.kt` expectations, and the three guards that pinned 6); existing vaults are unaffected, and the iPhone's `VaultStore` already reads the shared constant. Non-canonical repositories are gone from the tree for good: `exclusiveContent` for `com.github.aakira` (JitPack) was removed — that was the only JitPack subscriber, and the ninth pass had already dropped `ExpandableLayout` from the graph. New guards pin what is offline-verifiable: every `uses:` in the workflows is a 40-hex commit SHA, no Gradle file requests a dynamic/changing/snapshot version, the wrapper keeps its HTTPS URL + pinned `distributionSha256Sum`, repositories are `google()`/`mavenCentral()`/`gradlePluginPortal()` plus the documented opt-in Google Central mirror (`gradle/ci-maven-mirror.init.gradle`) with no others, no workflow pip-installs without `--require-hashes` or pipes a download into a shell, and the app keeps its runtime invariants (`test_app_security_invariants.py`: platform backup off, no `<service>`/`<provider>`, exported components are the launcher or signature-permissioned, no cleartext-traffic opt-in, no `debuggable`, release signing stays v1 + v4). [supply-chain-integrity.md] records the trust model, the CI mirror trade-off, the sha256 inventory wired into `verify_reproducible_build.sh`, and the one gap that needs a networked host: `gradle/verification-metadata.xml` (not fabricated here; generation commands recorded). `.github/dependabot.yml` opens weekly grouped PRs for action SHAs (Gradle deps stay manual on purpose). The import surface was re-audited for code-execution sinks (reflection/eval/deserialization/WebView/XML entities/process spawning): none in production paths (`DesktopQrCamera` is regex-allowlisted ffmpeg invocation with no shell). Password limits recorded: min 8, max 1024 UTF-16 code units (`EntryMetadata.MAX_TEXT_CHARS`), no symbol restrictions (any Unicode, including control chars — none are meaningful to the KDF; no normalization or trimming is applied, so visually identical strings hash differently and unpaired surrogates are a known footgun recorded in the PR discussion). Two re-anchored citations in the 2026-11-20 audit docs moved with the line shifts. Guard suite: **1976 tests**, 3 skipped — OK. Not run: Gradle, Xcode, aapt, device — the changes are scan- and guard-verified only; the Kotlin sandbox could not run here (kotlinc cannot be fetched from this sandbox), so the app-module edits ride the next CI build.
 * The translation-coverage page was updated from the locale-coverage tool's 2026-12-10 report (the tool is now retired): the per-locale base roster is 242 everywhere except `values-hu` 239 and `values-bg`/`values-fa`/`values-hi`/`values-sr` 250 — up one since the thirteenth pass added `button_ok` to base and every locale, so the then-current locale-coverage guard's floors were raised by exactly one to match — the absent-everywhere count is 726 (376 `compose_*` roster + 350 outside it: `strings_main.xml` 98, `settings.xml` 99, `strings_settings.xml` 74, `strings_hardware.xml` 37 — up one for the English-only `hardware_enroll_uncertain` added in the thirteenth pass — `strings_about.xml` 14, `strings_intro.xml` 13, `security.xml` 6, `strings_auth.xml` 4, `strings_backup.xml` 4, plus the one documented matcher artefact in `strings_compose.xml`), the biometric quick-unlock 17 and the six `security_*` names were re-verified as still absent everywhere, and the rest-of-roster arithmetic (327) and the measured-date stamps were updated to match. The documentation index notes that no eleventh-pass document was published (the eleventh pass is recorded here), so the tenth-to-twelfth-pass jump in the index has an explanation. Also inspected and left unchanged, with the check recorded rather than assumed: the dependency-refresh note's "Rust build prerequisites removed" line is accurate (no `rust/` tree, no workflow names cargo/rustup, `.gitignore` lists `/rust/target/` as a retired-output ignore), and every doc reference to `AboutInfo.swift`/`QrImageReader.swift`/`Clipboard.swift` is a retirement record or a guard asserting those files must not exist — the live faces are Kotlin (`AboutInfo.kt`, `IosQrImageReader.kt`, `IosClipboard.kt`). Guard suite: **1961 tests**, 3 skipped — OK. Not run: Gradle, Xcode, aapt, device — the changes are scan- and guard-verified only; the Swift source rides the next `ios.yml` dispatch.
 * A pass over the text files and READMEs for accuracy and conciseness (101 files: every `*.md` outside generated resource trees). The internal Markdown links were checked repo-wide (0 broken); the build pins were verified against the tree (Gradle 9.7.0, AGP 9.3.1, Kotlin 2.4.21 via the wrapper and root build script, compileSdk 37 / minSdk 28 / targetSdk 35, build-tools 37.0.0, the README's "59 selected test cases" equals the `@Test` methods in the ten device classes the Android matrix runs on F-Droid API 28 and Play API 36); the guard-pinned documentation strings are untouched. Fixed: `ios/README.md` said the iOS job limit was 120 minutes — the workflow's `timeout-minutes` is 210; the release-signing guide pointed its verify commands at build-tools `36.0.0` — CI installs and uses `37.0.0`; the iOS hardware guide named `golden/hardware-oath-rename.json` without its directory — now `desktop/src/test/resources/golden/hardware-oath-rename.json`; `scripts/packaging/README.md` named `compile-desktop.sh` without its path — now `scripts/kotlin-sandbox/compile-desktop.sh`; the documentation index called both incomplete-feature inventories "current" — both are now labelled by their measurement points (#203, first pass; #205, second pass). Deliberately left alone: the historical audits (their findings and paths describe their reviewed revisions — that is the documented convention), the pinned known-stale fastlane listing (`fastlane/README.md`, by its own record), the verbatim license files (`LICENSE.txt`, `assets/thumbnails/DEJAVU-LICENSE.md`, both `ofl_inter.txt`), and the translation-coverage report (a hand-maintained report; no offline re-derivation is claimed). No code changed; not run: Gradle — docs only, and the push lanes skip markdown-only merges by design.
 * The merge of the warning cleanup (#254) went red on the two desktop packaging lanes — `Debian build` (48564921700) and `Windows build` (48564921528), both at the app-image step (`:desktop-compose:packageDesktop`) after ~2 minutes — and the cause was the PR itself. Alongside the three intended `String.toString()` removals in `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt`, the edit left one stray `}` at end of file, so the desktop module failed to parse and the packaging step died before signing; the Android lane went green on the same merge (974a6455) because it never compiles `:desktop` — only the desktop packaging lanes do, and both failed identically, which is also why the macOS dispatch would have failed on the same text. `scripts/kotlin-sandbox/compile-desktop.sh` reproduces the branch's error at line 676 and passes once the brace is removed: phase 2 (`desktop`, 153 files) compiles clean, phase 1 (`core` + `ui-model`, 305 files) is unchanged, and the headless tests run at the recorded base (489 tests, 482 passed, 5 failed — the five pre-existing environmental failures on the branch base, 2 skipped). The earlier entry for this merge recorded "no compiler diagnostics retrievable … not a plausible cause … cause unresolved" — that was wrong; the diagnostics were one local compile away, and the disproof of the safest-looking edit arrived by CI, as it should have. `gh run rerun` was refused by GitHub for both runs and the run-log download returns EOF from this environment; recovery came from the sandbox gate, not from CI. The three `.toString()` removals are unchanged; the stray brace is gone; guard suite stays green (1961 tests, 3 skipped).
 * The pasted macOS failure is answered, not re-fixed: run 48473633825 (dispatched 2026-12-10T04:39Z) built master at `ac3966676e` (the thirteenth pass, #249) and its sibling 48299294092 built `9d02ce9270` (#245, Dec 9) — both predating #251. In that revision `ForestTheme.kt` made `internal val Inter` call the `@Composable` `Font(...)` factory from a top-level property, and the `COMPOSABLE_INVOCATION` the lane reports names line 31, which is exactly that call; #251 moved the family into `rememberInterTypeface()` and the style vals to `by lazy`, so the failure cannot reproduce on current master (the Debian and Windows `:desktop-compose:packageDesktop` lanes compiled the same module green on the #252/#253 pushes). The only things the log showed that current master still had were two warning classes, both closed here: three `REDUNDANT_CALL_OF_CONVERSION_METHOD` calls in `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt` (`(selection.layout.name).toString()`, `(selection.tokenGroupSize?.toString() ?: "").toString()`, `(selection.labelDisplay.name).toString()` — `String.toString()` noise in the settings `putAll`), and one `SENSELESS_NULL_IN_WHEN` in `shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BackupDocumentOpen.kt` (`null -> BackupDocumentFailure.FRAMING` on a subject the compiler smart-casts to non-null inside `if (opened.failure != null)`; the VaultContainerCrypto sibling `when` carries no such branch, so the password arm matches it). Guard suite: **1961 tests, OK** (3 skipped). Not run here: Gradle — the current tip's macOS verdict comes from the lane's next dispatch (the only red macOS runs on record built the two pre-#251 masters above).
 * A guard sweep for bugs found four stale assertions rather than four broken features — the fourteenth pass reworked the secondary page to `VaultPageComposeView`/`VaultSecondaryPageContent` (the shared layer owns the page frame and its Back row; the host mounts it once for both activities, in one `class VaultPageComposeView(`), but the guards still pinned the pre-refactor wiring, so they had failed identically on the post-merge base — which makes the fourteenth pass's "the full Python suite is 1957 tests, OK" claim inaccurate as recorded (with PyYAML the suite is 1961 tests, and 1848 without it; the four guards fail on that base as well). The guards now assert the current structure with the same placement and cardinality as before: `test_ui_feature_reachability.py` expects `VaultSecondaryScreen(body = page.body, …)` in the desktop host, the shared `sharedPageGroups(body, items)` rule in the page file, `BACKUPS(VaultPageBody.BACKUPS_DESKTOP)` in the page enum, one `onBack = { navigateBack() },` and one `VaultSecondaryPageContent(` in the Android host, and `onConfigureLanguage` in the pinned Android-tools gaps (the phone draws language from its settings inventory — `language` → `showSharedAppearance(AppearancePreference.LANGUAGE)` — and the shared catalogue scopes the tools-row LANGUAGE to DESKTOP by recorded decision, same shape as `onConfigureAppearance`; `VaultSurfaceCatalogue.kt` and the parity doc agree); `test_shared_ui_feedback.py` expects the Android `VaultPageComposeView` to mount `VaultSecondaryPageContent(` with `onBack = { navigateBack() },` instead of the deleted direct `SharedVaultToolsScreen(` call. A sweep for the same failure class as the documentfile bug (imports vs declared dependencies) found the app's remaining third-party imports all covered by declared or host-scoped test dependencies (`androidx.test.*`, `com.journeyapps`, `com.google.android.material`, `androidx.biometric`, `androidx.activity`/`fragment` via appcompat, all declared or SDK/transitive of green lanes), and a scan for real credentials found only synthetic test fixtures. The guard suite is **1961 tests, OK (3 skipped)** for the first time since the refactor.
 * The follow-up to #251 — the build got past `:ui-foundation` and died one module later, at `:app:compileFdroidDebugKotlin` / `:app:compilePlayDebugKotlin`, with `UNRESOLVED_IMPORT — Unresolved reference 'documentfile'`. `app/build.gradle` never declared `androidx.documentfile:documentfile`; the backup and storage-access sources have used `DocumentFile` (`GenericBackupTask`, `AutomaticBackupPruner`, `BackupHelper`, `StorageAccessHelper`) the whole time, importing a transitive that the AGP 9 dependency graph no longer resolves — it was masked because every android run died at `:ui-foundation` first. The dependency is now declared directly (`androidx.documentfile:documentfile:1.1.0`), with a comment naming the call sites. The Debian and Windows desktop lanes went green on the #251 master push (141 s and 163 s); after #252 the android debug-build and sign-release jobs went green too (183 s; the release APKs were built, signed and signature-verified in the workflow). Not run here: Gradle, aapt, device — the guard suite was green for everything except the four stale secondary-page guards at the time (they failed identically on the branch base; they are fixed two entries up), and the sandbox was green; the android lane was the confirmation, and it went green. The macOS lanes (iOS build, macOS build, Kotlin Native validation, CodeQL swift) cancelled at exactly 15 minutes of queue time on every trigger that day, before a runner started; no code change is involved and they will prove the same fix when a macOS-26 runner picks the job up.
 * The build workflows were red on `:ui-foundation` (Android debug and sign-release, Windows, Debian, macOS, iOS builds, and the Kotlin Native iOS validation): `ForestTheme.kt` failed with `Unresolved reference 'inter_regular'` (and the three siblings), every time, on master since the AGP 9 cutover. The root cause was in the theme, not in Gradle: the Compose resources plugin generates the font accessors as lazy *extension properties* on `Res.font` in the generated package, and an import of `Res` itself does not bring extension properties into scope — each accessor must be imported by name (the commonResources fixture's call site imports `…generated.resources.emptyFont` the same way). `ForestTheme.kt` now imports the four accessor properties; the sandbox stub `stubs-compose/…/generated/Res.kt` was reshaped to mirror the plugin's real output (an empty `Res` object plus top-level lazy extension properties in `FontAccessors.kt`) instead of members on `Res.font`, which is why the sandbox was green while CI was red; `scripts/kotlin-sandbox/run.sh` compiles both files. The `:ui-foundation` Android KMP library target also switched on `androidResources.enable = true`, the same setting the compose-multiplatform 1.12.2 commonResources fixture carries for the `com.android.kotlin.multiplatform.library` plugin — without it the android variant gets no Android-library resource pipeline and the compose resources cannot be packaged for the phone build. Two guards pin the structure (`test_compose_theme_imports_generated_font_accessors`, and `test_agp9_migration` asserting the `androidResources.enable = true` line); the parity document's `ForestTheme.kt` citation moved 253 -> 259 with the added imports. The Android `R.font` path (the XML appearances and `LetterBitmap`) was never affected and is untouched. The first pushed PR run then exposed one more red lane in the same class of bug: the Kotlin Native iOS validation died at `:shared-domain:desktopTest` — `IosPreferencesCodecTest` still pinned the portable catalog at 24 keys, and the fourteenth pass had added `ui_theme_black_auto` (BOOLEAN) making it 25; both hard-coded counts are 25 now and the test also pins the new key and its kind. Guards, re-run for this revision: the full Python suite with PyYAML is **1961 tests**, failing only the four `UiFeatureReachability`/`SharedUiFeedback` tests that reproduce identically on the branch base; `scripts/kotlin-sandbox/run.sh` is green end to end; the shared-domain common and desktop test sources (160 files) were also compiled and run locally against a diagnostic runner — **391 tests, all pass**. Not run here: Gradle, Xcode, aapt, device — Kotlin was verified through the sandbox and the local diagnostic compile only; the pushed runs are the confirmation. The Kotlin Native validation and CodeQL "failure" conclusions were 15-minute cancellations, not compiler errors, and were left alone.
 * The fourteenth pass wires the shared wording into every Compose face and closes the loops the thirteenth left open. The `ComposeLocales` catalogue (a byte-for-byte copy of the Android faces, built by `scripts/generate-shared-compose-locales.py`) now carries the vault roster the `AndroidVaultStrings` mapping already used, the page chrome and section headings the shared secondary pages draw, the navigation frame's back action and the language picker's system row; `SharedVaultStrings` builds a host's `VaultStrings` from it (a key a locale does not carry falls back to the English default on the value, exactly what an untranslated Android resource does on the phone), `PortablePageChrome` carries the pages' titles, section headings and back action, and `PortableLocale` states the `pref_lang` storage and the BCP-47 normalization once (`system` follows the OS; legacy resource tags `in`/`iw`/`pt_BR`/`zh_*` normalize). Android resolves the effective tag through `AndroidLocale` (its contexts are `pref_lang`-wrapped); the desktop and the iPhone pass the OS tag. The shared secondary pages group their rows with the one rule now (`sharedPageGroups` in `:ui-contract` — the contract's sections, this page's rows in inventory order, empty sections dropped); `VaultPageComposeView.render` takes just groups/busy/locale, so title and description are gone from the call sites and the iPhone's settings/backups pages draw the same frame with the same words. The phone retired `AndroidSectionTitles` and `AndroidSharedNavigationStrings`; its settings and backups pages read `PortablePageChrome`. Two honesty items ride along. `ForestTheme` no longer calls the `@Composable` `Font(...)` factory as a top-level property or in a lazy val: the bundled Inter family is built inside a composition on the first `ForestTheme` (`rememberInterTypeface()`) and published to the styles, which stay `by lazy`; before that root composes, `Inter` is a private empty placeholder no screen can render, and the name is not one of the families `test_inter_font.py` bans. And `SettingsActivity`'s search-includes form now rejects an out-of-range selection wholesale (`indices.all { it in options.indices }`), the rule its screen-privacy sibling already used, instead of silently dropping entries and persisting a selection other than the one that was confirmed. `VaultSurfaceCatalogue` declares the phone's Android-only theme rows (`themeMode`, `blackAuto`, `theme`) in the preferences section and scopes the shared `appearance` row to iOS; the phone keeps its own rows and storage by the recorded decision in the settings-parity table, and `test_vault_surface_catalogue.py` records the phone's four shared-settings gaps (`ABOUT`, `APPEARANCE`, `CHANGE_PASSWORD`, `HIDE_ISSUER`) by name. Guards, re-run for this revision: the full Python suite is **1957 tests, OK** (3 skipped; the ten yaml-dependent modules load when PyYAML is present); `scripts/kotlin-sandbox/run.sh` is green end to end (226 checks pass, contract tests 46/46); `compile-ui.sh` is green through phase 4 (frame tests 411/411) and its phase 5 is red for the same reason the desktop gate is: it re-runs `compile-desktop.sh`, which carries the five pre-existing failures that reproduce identically on the branch base `ac396667` (489 tests, 482 passed, 5 failed, 2 skipped — verified on the base and on this branch; the failures are environmental, not this pass). Not run: Gradle, Xcode, aapt, device — Kotlin was verified through the sandbox only; the Swift change rides the next `ios.yml` dispatch.
 * The appearance switch now reaches every build, and the shared Compose dialogs no longer hand any host hard English it did not choose. A shared `AppearanceDialog` (`AppearanceStrings` beside it, `:ui-foundation`) carries the portable `ui_theme` vocabulary — `system`, `light`, `dark`, `black` — plus the sibling "black when the system is dark" flag, drawn only while `system` is selected (exactly the phone's black-in-auto rule); every Compose host may render it. `ForestThemeState` gained `blackInAuto` (default false — no host changes behavior until it opts in) and the shared `ForestTheme` resolves `System + blackInAuto + OS-dark` onto the black scheme (scheme, `LocalForestAppearance` and the selection colors all follow). The desktop draws the switch as a tools row (`VaultTools.APPEARANCE`, shared dispatch and label — `VaultToolsTest` is 29 -> 30 tools; the shared catalogue declares `APPEARANCE` for `SurfaceHost.DESKTOP` alone), offers it only with the callback, rejects any value outside the portable vocabulary (`VaultController.trySaveAppearance`; the sixth-pass dead-`trySaveTheme` guard stays green), applies the pair live (`ForestThemeState.select`/`selectBlackInAuto`) and re-applies both on a preferences import. The iPhone draws the same switch as the shared settings page's `appearance` row (PREFERENCES; declared for `SurfaceHost.IOS`): tapping it confirms a `PortablePreferenceRequest("appearance")`, the shared controller validates the pair in Kotlin (`appearanceChanges` in `VaultPreferenceSurfaces.kt`, wired into `beginPreferences` — an out-of-vocabulary value refuses with `VaultControllerStrings.appearanceInvalid` and nothing closes), and the Swift side persists the validated map atomically through the portable preferences port (`VaultStore.saveAppearance(values:)`, the same `ui_theme`/`ui_theme_black_auto` keys the desktop writes, never a Swift-extracted draft) and re-emits the settings page so the row reads the new value; `applySharedAppearance` applies the stored pair on boot and on save. The shared `AppearanceDialog` gained an optional host-worded `error` rendered beside its buttons (`SharedDialogFrame`'s message): the iPhone passes the frame's refusal text through, the desktop renders the dialog unchanged (it saves silently), the phone never opens it. Android keeps its own appearance rows (`pref_theme_mode`/`pref_theme`/`pref_theme_black_auto`) because their storage is its own; the Compose appearance resolves `System` + black-in-auto through `Settings.selectComposeAppearance()` (called by `ThemedActivity`), while the phone's rows and the open product decision recorded in the settings-parity table (theme row: `needs-decision`; revisions 2026-11-20 and 2026-12-09) stay as they are — the portable pair is written, exported and imported by desktop and iPhone. Escape-to-back on keyboard builds is the shared `SharedPageNavigation` behaviour, not new code. `VaultSurfaceKeys` gained `APPEARANCE` (the iPhone dispatch handle is checked against the contract), and `PREFERENCE_OPERATIONS`/`EDITABLE`/`withSubmissionState` know the key. The words the Compose screens show on Android live in the `values*/strings_compose.xml` faces (seven reusable keys, thirty locale directories); a generator (`scripts/generate-shared-compose-locales.py`) copies them — plus the three base keys the shared dialogs reuse (`button_cancel`, `button_save`, `toast_copied_to_clipboard`) — into the shared module byte-for-byte, and `scripts/tests/test_compose_locales_generation.py` pins the committed file to that regeneration, the key set, the per-locale coverage and the fallback chain (`de-AT` still finds `de`). The desktop reads the same catalogue through `DesktopStrings` (OS language; keys with no translated face render the shared English default, exactly what a locale without an Android resource does on the phone): the vault counter label, the auto-lock, browser-password-export and encrypted export/restore dialog words, and the copy-success notice — the desktop now says it, on the shared transient lifetime, instead of showing nothing. The hardware-code notice reads `VaultSentences.hardware.codeCopied`. Nothing is translated in this pass; the generator is a copy, not a port, and re-running it after any `values*` edit reproduces the file. Guards, re-run for this revision (2026-12-09): the full Python suite is **1957 tests, OK** (3 skipped; the ten yaml-dependent modules load when PyYAML is present — every one passes with the package installed); `scripts/kotlin-sandbox/run.sh` is green end to end (226 checks pass, contract tests 46/46); `compile-core.sh` green (455/455); `compile-ui.sh` phases 0–7 green (411/411 frame tests; the desktop-compose host type-checks and its 3 headless platform tests pass); `compile-desktop.sh` carries the five pre-existing failures that reproduce identically on the branch base `561c7f7` (489 tests, 482 passed, 5 failed, 2 skipped — verified on the base and on this branch; the failures are environmental, not this pass). The R stub was regenerated with the new `settings_title_appearance` key (`--check` passes). Not run: Gradle, Xcode, aapt, device — Kotlin was verified through the sandbox only; the Swift change rides the next `ios.yml` dispatch.
 * The thirteenth pass closes the two recorded leftovers from the twelfth, plus the android.R debt the census carried. The FIDO enroll/unlock family is one catalogue now: `VaultHardwareStrings` gained seventeen members (`enrollDone`/`enrollUncertain`/`enrollRecordUnsaved`/`enrollFailed`, `removeDone`/`removeConfirm`/`removeRecordFailed`, `unlockRecordInvalid`/`unlockUncertain`, `noKeyFound`, `oathConsentRequired`, `invalidPin`, plus `oathPasswordTooLong`/`deleteRequiresAccount`/`selectOneOperation`/`renameRefused`/`codeCopied` for the OATH reader's pre-command refusals). Android keeps its translated faces; the new base-only `hardware_enroll_uncertain` was added to `strings_hardware.xml` (English-only file, `tools:ignore="MissingTranslation"`) and `hardware_remove_confirm`/`hardware_remove_done` now say the catalogue sentences verbatim. Desktop `ComposeMain.kt` lost six literals and `DesktopHardwareOath` lost its `No PC/SC security key found.` line — they read `VaultSentences.hardware.*`, including the cancel-class enrollment-uncertain sentence replacing the old short "use password unlock" fallback, and the iPhone (`ComposeVaultHost.swift`, `HardwareFidoReader.swift`, `HardwareOathReader.swift`) lost its fifteen typed copies the same way (`VaultSentences.shared.hardwareStrings()`). The removal-consent paragraph is now identical on every build (Android's longer "The app password, the vault and the accounts on the hardware key are unchanged. This does not reset the key, change the vault password, or revoke copies of this record elsewhere." was already the fullest statement of the same rule). The two `android.R.string.ok`/`cancel` remnants (43 and 46 call sites across 9 files) moved to `R.string.button_ok`/`button_cancel` in the same edit, and `button_ok` ("OK") was added to every locale (`strings_main.xml`); the `android.R.id.content` four sites are genuine framework references and stay, and the native list's one `R.layout.simple_list_item_multiple_choice` site went with the list. The retired Android-only native entry-actions path — the unreachable per-entry `PopupMenu` (`res/menu/menu_popup.xml`), the dialog that anchored it (`Dialogs/TagsDialog.kt`), `AndroidVaultFrame.perform(anchor)`, `AndroidCardCommand.MENU`, `activePopupMenu` and the anonymous `EntryCardEvents.onMenuButtonClicked` — was deleted; nothing in the tree had called `onMenuButtonClicked` since the Compose cards took over, and the mOTP "Establish PIN" action reaches `establishPIN` through the generation-checked `AndroidCardCommand.ENTER_PIN` arm now (still pinned by `test_popup_menu_item_lookup.py`, rewritten for this). `TagsAdapter` is a plain ordered holder — no view inflation, no context, no `Context` argument at its 34 call sites — since the shared `ui-foundation` tags dialog (which then draws the counts decoration) owns the rendering; the Android-only adapter keeps state only. `UIHelper.showGenericDialog` is gone with the platform dialog path. Five dead resource strings were classified: `email_show_details` and `password_edit` were base-only and are deleted; `menu_popup_remove` and `menu_send_keystrokes` are in the `DORMANT` table like the other unused translation sets; `button_ok` joined base + 30 locales as a live face. The Kotlin sandbox `R` stub was regenerated (`--check` passes), and the audit guard was re-measured: Android literals 85, desktop 188, iPhone 113 — all inside the ±10% delta of the recorded snapshot, so the doc stays honest; `test_host_sentence_duplicates.py`'s `REMAINING` stays empty. The FIDO wording change is a class decision recorded in the catalogue, not a new assertion: an enrollment or unlock command that does not report success may have left a credential on the key, so cancel cannot be reported as certainty on any build. Guard suite: **1953 tests**, 3 skipped — OK. Not run: Gradle, Xcode, aapt, device — the changes are scan- and guard-verified only; the Swift source rides the next `ios.yml` dispatch. Recorded, still open: the ~129/iPhone and ~194/desktop near-miss GUI literals are English by the recorded decision; the 23-pair duplicate-text census among Android strings_main keys is untouched.

 * The vault header's two host deltas are gone: `progressFollowsControls` and `topBarFollowsControls` are deleted from `SharedVaultHeaderPolicy.of(…)`, and controls hiding now hides the whole header — top bar, countdown, tools, search, categories, tags and sort strip — on every build. The iPhone carried the two flags as `false`, but its screen never passed `showControls = false`, so they changed nothing; keeping them meant one rule with a dormant exception nobody could reach. No shipping build can set `showControls = false` today (Android pins `true`, no other call site sets `false` outside the Android instrumentation harness), so this is a uniform-code change, not a behavior change; if a build ever grows a controls-hidden mode it gets one rule, not two. The guard test `test_vault_screen_root.py` now forbids the flags, and the sandbox check "one header policy answers for every host's vault screen" states the closed-controls outcome once. Dated audit records (the layout-consistency audit, the shared-Compose audit) keep their historical wording; this entry supersedes it. Not run: Gradle, Xcode, device — scan- and guard-verified only.

 * The twelfth pass asked it of the hardware-OATH and copy wordings — the cross-build audit, eight findings, all applied. The copy-failure notice had no catalogue home and no single wording: six identical Android toasts (`AndroidVaultController.kt`) now read the new base-locale `toast_copy_not_saved` ("Nothing was copied: the vault could not be saved."), the two iPhone fallbacks and the desktop compose line read `VaultControllerStrings.copyNotSaved`, and the copy-completion/empty-picker/refusal and idle sentences are catalogue values now (`VaultHardwareStrings.seedDone` pinned to Android's `hardware_copy_done`, `seedNoCandidates` to `hardware_no_candidates`, `seedUnsupported`, `oathReady`) read by the desktop (`ComposeMain.kt`) and the iPhone (`ComposeVaultHost.swift`, `HardwareOathWriter.swift`). The uncertain wordings moved the same way: `seedUncertain`/`hotpUncertain`/`oathOperationFailed` are the one home — the desktop's `INTERRUPTED` is deleted and its Canceled-mutation branch now distinguishes rename (`renameUncertain`) from delete (`deleteUncertain`), the iPhone's writer/reader read the catalogue, and Android's `hardware_copy_uncertain` base string says the catalogue sentence (no `values-*` copy of that file exists, so no locale drift). The rekey completion's follow-up clause is `VaultControllerStrings.rekeyFollowUpQuickUnlock` (leading space byte-pinned; `VaultStore.swift` composes the two halves). The used-tokens notice reads `VaultSentences.preferences.tokenUsageTitle`/`tokenUsageMessage`. The five never-wired `ui-foundation` iosMain Compose bridges are deleted (`AutoLockViewController`, `BiometricEnableViewController`, `EntryConfirmationViewController`, `PasswordChangeViewController`, `PreferencesImportViewController`) and `ScannerOverlayMetrics` is private; `test_ios_foundation_iosmain.py` fails if a public iosMain class ships without a Swift call site, and `test_copy_not_saved_wording.py` + the extended `test_hardware_oath_wording.py` pin all of the above. `dialog_hint_dont_show_again` was byte-identical English in eight locales (ar, ast, bg, cs, iw, ja, sl, uk) against 22 translated ones — all eight translated now, and the translation-coverage report was refreshed (976 base names, 727 absent everywhere, the rest-of-roster 351, `strings_main` 100; per-locale floors unchanged). The Kotlin sandbox `R` stub was regenerated for the new resource and `--check` passes. Recorded, not converted: the FIDO enroll/unlock wording family (iPhone `ComposeVaultHost.swift`/`HardwareFidoReader.swift`, desktop `ComposeMain.kt`, Android `hardware_enroll_*`/`hardware_remove_*`/`hardware_unlock_notice`) — two of those are uncertain-class like the ones fixed, and they need their own Android-face decision; the 89 framework-string dialogs (`android.R.string.ok`/`cancel` in 9 files; `button_ok` does not exist, `button_cancel` is base + 30 locales); the 23-pair duplicate-text census; the ~129 iPhone and ~194 desktop GUI literals, English by the recorded decision. Guard suite: **1951 tests**, 3 skipped — OK. Not run: Gradle, Xcode, aapt, device — the changes are scan- and guard-verified only; the Swift source rides the next `ios.yml` dispatch.

 * The eleventh pass asked the same question once more and this branch answers it. An iPhone settings write that fails no longer announces success: the Apple persistence bridge reported nothing behind its `try?` calls, so every caller announced a save that never happened — `PropertyListSettings` now records write failures (`do/catch` + `consumePersistFailure()`), `KeyValueSettings` offers the report to adapters that cannot see one, every public `VaultStore` settings setter returns `Bool`, and `ComposeVaultHost` shows the shared `VaultPreferenceStrings.settingSaveFailed` ("Could not save settings. Please try again.", pinned equal to Android's `settings_save_failed` face) for hide-issuer, backup-timestamp and sort order. The hardware OATH rename/delete sentences (done and uncertain) and the empty-key sentence are one catalogue now — `VaultHardwareStrings.renameDone`/`deleteDone`/`renameUncertain`/`deleteUncertain`/`oathEmpty`. The desktop's "on the key"/"from the key" outlier and its short-form empty wording are gone onto the catalogue, Android keeps its `hardware_*` faces pinned to it, and the Apple host reads it. The Kotlin sandbox's app `R` stub no longer swallows framework ids: `generate-r-stub.py` excludes dot-prefixed matches, the checked-in stub lost `R.string.ok`/`cancel`, `R.id.content` and `R.layout.simple_list_item_multiple_choice` (tails of `android.R.*`, never generated by aapt), and `test_r_stub.py` checks every stub member against the live `res/` — the first stub-vs-resources check there has ever been. The biometric quick-unlock wording is pinned equal across Android and iOS (`test_biometric_wording_parity.py`: the eight hand-copied sentences, twelve constant↔`R.string` face pairs, and the two deliberate divergences pinned exactly — `notEnrolled` and `reason`, the latter surfaced as a silent Android const↔face divergence), and the stale "no Android counterpart" comment in `test_ios_app.py` is corrected. The translation-coverage report now records the decision for the names no language carries: 726 base names are absent from every locale, of which 350 are outside the documented roster (17 are the biometric quick-unlock faces, listed by name; the six security six stay recorded as before) — English, not machine-translated, `--missing` is the fill list. The fastlane store listing is recorded as known-stale and pinned in that state (`fastlane/README.md` + `test_fastlane_listing.py`): legacy andOTP-branded seven-inch screenshots SHA-pinned, no text metadata anywhere, `en-US` only; a refresh needs a running build and was not fabricated offline. The Android manifest gains one comment line declaring no activity fixes its orientation. Two citation line numbers in the settings-parity table moved with the ComposeVaultHost edits. Guard suite: **1938 tests**, 3 skipped — OK. Not run: Gradle, Xcode, aapt, device — the changes are scan- and guard-verified only; the Swift source rides the next `ios.yml` dispatch.

 * The `ui-foundation` module configures its Compose resources through the extension the plugin registers — `compose.resources { packageOfResClass = "com.fairuniversal.offlineotp.ui.theme.generated" }` instead of a project-level `composeResources { }` block, which is only the plugin's internal output-directory constant, not a registered project extension. `test_agp9_migration.py::test_compose_resources_configured_through_the_compose_extension` pins the extension form and the fixed output package. Not built here; the guard is the check.

  * The tenth pass asked the same question once more, from the merged ninth pass — the cross-build audit, eight findings, all applied on this branch. The iPhone's biometric unlock-failure path no longer names Face ID on Touch ID devices (`BiometricKeyError.message(.notEnrolled)` is now the kind-neutral "Set up biometric unlock on this device first."; the kind-aware `BiometryAvailability.refusal` path is untouched), and five dead `BiometricWording` declarations are deleted (`cancel`, `use`, `switchTitle`, `switchDetail`, `enableQuestion`). The vault-unlock wrong-password sentence is one shared sentence now: `VaultControllerStrings.authenticationFailed` ("That password does not open this vault.") — read by Android (`BiometricKeyStore.wrongPassword`, with the translated face `settings_toast_biometric_wrong_password` pinned to it by `test_vault_sentences.py`), by the iPhone host (`BiometricWording.wrongPassword` reads `VaultSentences.shared.controllerStrings().authenticationFailed`; the inline copy in `VaultStore.unlock()` is gone) and by desktop Compose (`failureText(AUTHENTICATION_FAILED)` reads the catalogue); `test_the_unlock_failure_sentence_is_one_sentence_everywhere` pins all of it, including that the Swift and Kotlin hosts never retype the sentence. Two wrong-password catch sites in `VaultStore.swift` (`restoreNewVault`, `previewEncryptedBackupCount`) showed "The backup password is empty or too long." for an authentication failure and now show `BackupWording.wrongPassword` ("That password does not open this backup."). The translation-coverage report is refreshed to the live report (975 base names, 238–249 per-locale roster, no qualifier directories, `values-v27` deletion recorded, `values-night` removal recorded). The manifest no longer queries `org.sufficientlysecure.keychain` — the OpenPGP engines are removed, the query had zero consumers, and the `text/x-keystrokes` intent stays for the live keystrokes feature. The dispatch-only desktop validation workflow had gained the same cancel-in-progress concurrency group and `gradle/actions/setup-gradle` step (the same v6.4.1 pin as the rest). The two unread generator outputs (`assets/feature_graphic_small.png`, `assets/logo_legacy.png`) are deleted and the generator writes neither. The feature-graphic banner's two halves are enforceable now: `scripts/branding/generate_icons.py --check` pixel-compares the SVG's embedded bitmap against the approved master and checks canvas, image placement, labels and the fastlane listing copy, and `scripts/tests/test_feature_graphic.py` is the no-dependency CI floor that fails on drift. Guard suite: **1915 tests**, 3 skipped — OK. Not run here: Gradle, Xcode, aapt, device — the changes are scan- and guard-verified only; the iPhone source rides the next `ios.yml` dispatch.

 * The ninth pass asked the same question again and this branch answers it — the cross-build audit, eleven findings, all applied. The F-Droid build's two donate links were unreachable behind the generated link-trust gate and are now admitted through it (`isKnownLink || (isWebUrl && extras().any { … })`), so the donate buttons work on F-Droid and stay F-Droid-only; eight dead Android dependencies are gone (`androidx.media`, `legacy-support-v4`, `constraintlayout`, `recyclerview`, `ExpandableLayout`, `MaterialProgressBar`, `SpeedDialView` — classpath, catalog, code, stubs and guards together); the stale `sd_label_*`/`about_libraries_*` colour aliases and `values-night/colors.xml` are gone (`forest.json` dropped from 31 to 24 `androidResources`, generated artefacts re-emitted); the `AppTheme.AppBarOverlay`/`DialogTheme.Dark`/`CardViewStyle.Black` aliases and `values-v27/styles.xml` are deleted, with `windowLightNavigationBar=false` folded into `AppTheme`/`AppTheme.Dark`/`AppTheme.Black` (minSdk 28); the hand-written letter-tile palette is replaced by the palette generated from `forest.json` (`values/forest_letter_tile_colors.xml`, byte-compatible with the previous hash→index behaviour, `--check` enforced); the thumbnail fallback dimen now matches its default (46dp); the 15 byte-identical debug artwork files are gone so debug inherits from `main` like every other build; `ic_launcher-web.png` is pinned byte-equal to the fastlane listing icon; the iOS SwiftPM pins carry their resolved tags as comments and `TARGETED_DEVICE_FAMILY` is iPhone-only per the stored QA scope; `gradle/dependency-inventory.gradle` now *discovers* the compile/runtime classpaths of the eight JVM-shaped modules instead of naming them; and the `security_*` strings stay reviewed-translations-only, recorded in `translation-coverage.md`. Guard suite: **1898 tests**, 3 skipped — OK at the time of the pass.

 * The last workflow asymmetry is closed. `debian.yml` now caches Gradle packages and the build cache like the other desktop lanes (`gradle/actions/setup-gradle` pinned to the same v6.4.1 as the rest), and it publishes the app-image `OfflineOTP-debian12-x64.tar.gz` and `SHA256SUMS.txt` as two raw single-file uploads (`archive: false`), matching the macOS and Windows lanes — a multi-path `archive: false` upload is rejected by the action, and the shared guard (`test_no_github_automation.py`) now compares published *stems*, so a `.tar.gz` publishes under the name a consumer expects. Not run here: any Gradle build, Xcode — no toolchain exists in this environment; the signature and rendering of the removals are scan- and guard-verified only.

 * Inter is now the only typeface in every build, replacing the platform defaults on Android XML paths and Material 3's baseline on Compose paths. `assets/fonts/inter/InterVariable.ttf` (Inter 4.1, SIL OFL 1.1, no Reserved Font Name declared) is the one master; `scripts/branding/instantiate-inter.py` (fontTools, `--check` mode) derives the four static instances the builds ship (opsz 14; wght 400/500/600/700, pinned timestamps so output is byte-deterministic), writing them identically to `ui-foundation/src/commonMain/composeResources/font/` and `app/src/main/res/font/`. The shared theme names one `Inter` family in every `TextStyle` (the digits that must not jog — OTP codes, previous code, counters — keep Inter too, with `tnum` tabular figures replacing the platform monospace; `FontFamily.Monospace` is gone from production code), the Android theme and all eight text appearances reference `@font/inter_family`, `LetterBitmap` paints tiles with the bundled Inter Bold instead of `sans-serif-light`, and the dormant `ic_sort_inverted_label.svg` has its `<text>` baked to the Inter Bold outline. OFL compliance is wired into the builds: the license text ships beside the font in `assets/fonts/inter/OFL.txt`, as `res/raw/ofl_inter.txt`, as a compose resource, and the About pages list the typeface — Android appends the shared `AboutLibraries.interFont` notice to its generated Maven notices (the AboutLibraries plugin cannot see a font), desktop and iPhone carry it in their catalogs (`shared/about/libraries.json` `common` section, appended to both generated lists). The launcher-icon/store feature graphic `font-family` references now name Inter. Verification is source-level only: no JDK or Android SDK is reachable in this environment, so Gradle, aapt, and Compose rendering of the resource-driven family are unproven; the byte-identical instances, XML parses, OFL notice plumbing, and guard suite (**1907 tests**, 3 skipped) are what is green. The static instances were chosen over the variable font so the same bytes serve Android XML, Desktop JVM and Kotlin/Native without per-platform instancing pitfalls. The iOS app links a static XCFramework built by `scripts/ios/build-compose-framework.sh`, and Compose's own iOS resource sync only runs for the embedAndSign flow, so the bundle instead carries `ios/App/ComposeResources/compose-resources/composeResources/com.fairuniversal.offlineotp.ui.theme.generated/` as a `type: folder` reference in `ios/project.yml` — exactly the tree the iOS resource reader resolves at `compose-resources/` in the main bundle (verified against the compose-multiplatform v1.12.2 sources); a guard pins those bytes to ui-foundation's `composeResources`. What is still not proven here is the composed UI itself: no JDK, Android SDK or Xcode is reachable in this environment, so the Gradle builds, resource codegen and all three builds' rendering remain unverified; the next CI runs are the confirmation. The DejaVu-derived monogram thumbnail outlines are artwork, not a font dependency, and are unchanged (their attribution file stands).

 * The seventh pass asks the same question once more, from a fresh tree at `7234cbe` (the sixth pass merged): the cross-build audit, two findings, both fixed on this branch after the pass was approved. The iPhone kit ships public vocabulary no production path reads — forty-one public constants and one public function (`EmailSettingsInput.withoutSecrets`), of which eight are named by no guard (`fieldPassword`, `maxCredentialChars`, `maxImportBytes`, `secretMask`, `maxIdentities`, `withoutSecrets`, `replaceSwitchDetail`, `restoreQuestion`) and the rest exist only as fixtures for `test_ios_constant_mirrors.py`/`test_cross_build_second_pass.py` — and five public types with no callers (`TokenCalculator` and `TokenError`, `BoundedFileReader`, `JSONField`, `EmailMaterial.Detail`). The JVM layers carry three dead privates (`LinScpCredentials.unescapeIniValue`, `PasswordCsvExport.REQUIRED`, `PasswordMaterial.MAGIC`), zero callers each. Every CI action pin was re-verified online against its tag (annotated tags resolved with `^{}`; all ten match their comments, including `setup-gradle` 8da46b5 = v6.4.1). Measured consistent and recorded so the next pass does not re-measure: jvmTarget 11 everywhere, Kotlin 2.4.21 everywhere, zxing 3.5.4 on phone and desktop, iOS 17 everywhere, host GUI literals (two `.dp` — the desktop window — zero `Color(0x…)`), the shared notice lifetime, Android manifest wiring, the Compose/legacy XML string split (recorded decision, `translation-coverage.md`). Fixed: the forty-one dead constants, `EmailSettingsInput.withoutSecrets()`, the five dead types and `BoundedFileReaderTests.swift` are deleted (the mirror guards shrink to the mapped-and-read set; `PreferencesExport.maxBytes` had zero references once `BoundedFileReader` was gone, so it went with them), and the three dead JVM privates are deleted. Guard suite: **1895 tests**, 3 skipped (the Swift-kit drift test went with the kit vocabulary it pinned). The fourth pass's findings remain open, in their own order.

 * The two CI failures on this branch are fixed. `IosPreferencesCodecTest` hard-coded the portable catalog at 23 keys, but the shared iOS catalog legitimately carries 24 since the fifth pass added `ui_theme` — the same shared source the desktop `desktopTest` lane checks, which is why the failure showed up there too; both hard-coded counts are 24 now and the 24 catalog entries were verified by reading the source before the bump. The Windows `upload-artifact` step passed two paths to one upload with `archive: false`, which the action rejects ("only a single file can be uploaded") — the artifact is split into two single-file uploads (`OfflineOTP-windows-x64.zip` and `SHA256SUMS`), each with `archive: false`, `if-no-files-found: error` and the reviewed v7.0.2 pin, matching what the workflow guards require; `.github/workflows/macos.yml` had the identical two-path `archive: false` pattern and publishes the checksum the same way now; both stale "23-key iOS catalog" statements in the dated docs (the iOS cutover record, the cross-build audit) are corrected. The other `archive: false` uploads in the workflows are already single-file; the multi-path uploads in `android.yml`, `debian.yml` and the iOS evidence upload use the action's default (archive a zip) and are unaffected.

 * The sixth pass audits what the builds state more than once that should not be per-build — the cross-build audit, five findings, all resolved on this branch. The desktop resolved the stored appearance with a hand-written `when` that mapped `system` — and anything unrecognized — to **Dark** at both sites (window boot and preferences import), while the iPhone mapped the same stored `ui_theme = system` to follow the OS, and the fifth-pass status table recorded the desktop as following the OS too; both sites now call the shared `forestAppearanceFrom`, and the desktop's dead theme write path (`trySaveTheme`, zero callers) is deleted. The three builds encoded the same `otpauth://` into different QR matrices: the iPhone at error-correction **M** with CoreImage's bare matrix and **no quiet zone**, the phone and the desktop at zxing's default **L** with the 4-module quiet zone — nothing in the tree stated the choice, and the desktop carried a second QR renderer (`QrCodeImage.render`, zero callers) beside the one the Compose dialog uses; the iPhone now encodes at **L** and pads the bare matrix by four modules like zxing does, the dead renderer is gone, and the readers were audited and pinned as-is: all five decode paths (Android file import, Android camera, desktop image import, iPhone camera, iPhone image import) accept ECC L, M, Q and H by construction — no reader narrows the levels it accepts, and `scripts/tests/test_sixth_pass.py` fails if one does. The release APK packaged 32 unreferenced drawables — 31 vectors plus `ic_author_flocke` at five densities, ~32 KB — and the dormant `preferences_special.xml` screen, which no code can inflate (the release build has `minifyEnabled = false`); both are deleted, and the app-switcher guard no longer pins the contents of the dormant file — it asserts the live surfaces (the hidden-features flow and the special-features dialog) cannot offer the switch, and that the dormant screen stays gone. The parity document's citation guard was checking that a file and line existed, not that the line matched the claim — its `theme` row cited an import line that no longer supports the words around it — so every citation now carries an anchor (`path:line#identifier`) that must appear on the cited line, and all rows were re-verified against the code (two corrections: `theme` re-classified to `needs-decision`, `revealTimeout`'s iPhone citation moved to the card-display snapshot it actually describes). Guard suite: **1896 tests** (1885 + 11), 3 skipped; under the bare system interpreter without `pyyaml` the ten YAML-importing modules cannot load (environmental — all pass with it); `run.sh`, `compile-ui.sh` (411 tests) and `compile-core.sh` (455 tests) pass, and the desktop gate's four failures reproduce on the base commit and are environmental. The appearance contract is still unproven under real Compose — resolving `System` on the JVM now runs the same shared code the iPhone uses, which is the decision, not a proof.

 * The iOS build's compile failure is fixed at its root, on this branch. Build #213 (`workflow_dispatch` on master @ bd99223, simulator Debug, run 48217608825) failed in the App target with "missing argument label 'from:' in call" at the card's countdown: with the default Kotlin/Native Objective-C interop, Kotlin `Int` exports to Swift as `Int32`, so the ternary at `periodSeconds:` mixed Swift Int32 (`OtpTiming.shared.motpStepSeconds()`) with Swift `Int` (`max(entry.period, 1)`), no `Int32(_:)` was applicable, and the only other single-argument initializer `Int32` has is `Int32(from:)`, which is the missing label the diagnostic named. The comparison just above it (`entry.period != OtpTiming.shared.periodSeconds()`) was the same shape, `Int` against `Int32`. The card now narrows each ternary branch itself (`Int32(OtpTiming.shared.motpStepSeconds())` / `Int32(max(entry.period, 1))`) and the comparison widens both sides to `Int64`, so the file is consistent under either export. Both call sites had been written against an Int/Int Kotlin reading and never seen by a compiler — the App target had not completed a Swift compile on this tree — so every `.shared.` call site in the App target was checked against its Kotlin declaration (argument labels, property reads vs function calls, Int/Long widths); the rest were already consistent, and `scripts/tests/test_swift_bridge_compile_contracts.py` now pins the two fixed shapes. That guard is a text check of the shapes the build rejected, not a compiler: no Xcode run has happened here, and the confirmation is the next `ios.yml` dispatch on a ref that contains this fix. Whether the run behind the failure hid further errors behind the App target's frontend crash cannot be ruled out from here.

 * The fifth pass's nine findings are all resolved on this branch — implemented, or recorded as a decision where implementation was not the right answer. The desktop's and the iPhone's **Libraries** tabs now describe their own builds: `shared/about/libraries.json` is the one hand-kept statement, `scripts/generate-about.py` emits `AboutLibraries.kt` with per-build lists (the desktop: YubiKit 3.3.0 core/oath/fido + desktop PC/SC, ZXing 3.5.4, org.json 20260814, Compose Multiplatform 1.12.2, Kotlin 2.4.21 + coroutines 1.11.0; the iPhone: the two pinned SwiftPM packages and the Kotlin/Native XCFramework), `PortableLibraryCatalog.bundled` is deleted, and `AboutDialog.libraries` is now a required parameter every host passes — Android still reads the AboutLibraries plugin's per-variant output, so all three builds show their own licenses. The outbound About links get **one** trust decision: the same generator emits `AboutLinkTrust` in `:ui-foundation` commonMain and `AboutLinkTrust.swift` in the kit from `shared/about/content.json`, and every launcher gates on it — Android's `ACTION_VIEW` in `AboutPageHost.kt`, the desktop's `Desktop.browse`, and both iPhone paths (the pre-unlock `AboutCoordinator` and the in-vault `link`/`aboutLink` commands) — so the 12-id allowlist typed three times in Swift and the fourth no-op `aboutLink` case are gone, and a thirteenth catalog link works the day it is added. The one `http` URL in the catalog, `http://fairuniversal.com`, is kept as a recorded product decision, not an inherited default. The build-version rule's two implementations are now compared on the same instant by `scripts/tests/test_version_rules.py`. Appearance is one shared contract: generated light and black schemes join the forest dark scheme (every Material role filled, palette generated from `shared/theme/forest.json`), `ForestAppearance`/`ForestThemeState` carry the selection, the Android host resolves its stored `pref_theme_mode`/`pref_theme`/`pref_theme_black_auto` through `forestAppearanceFor`, and the desktop and the iPhone — which have no setting — follow the OS. CI is applied evenly: all seven workflows run `scripts/check_build_inputs.py` (`debian.yml` also gained the `python3` package its check needs), and Windows and macOS publish `SHA256SUMS.txt` beside their desktop archives like Debian. Android's six systematic duplicate keys (`menu_sort_issuer`, `menu_sort_label`, `hint_label`, `hint_secret`, `dialog_title_manual_entry`, `button_enter_details`) are merged into the surviving keys across all 31 locales, and the unreferenced 117 KB `droid_sans_mono_slashed.ttf` is deleted. The macOS app image stays `workflow_dispatch`-only by decision, recorded as accepted. the cross-build audit carries the fixed-vs-accepted table. Nothing was built with Gradle and no Kotlin/Native link or Xcode run happened — the edits are source-verified, guard-verified and, for the Kotlin, sandbox-compiled (substitute classpath, not Compose proper) (`python3 -m unittest discover -s scripts/tests` — **1885 tests**, with no skips once the Kotlin sandbox toolchain is bootstrapped (it is, on this machine: `scripts/kotlin-sandbox/run.sh`, `compile-ui.sh` (411 tests) and `compile-core.sh` (455 tests) pass; the desktop gate's four failures reproduce on the base commit and are environmental)), and the appearance row is the one furthest from proof. The fourth pass's findings remain open on this branch, in their own order; the near-miss sentence queue was not started.

 * A fifth pass over what the three builds keep more than once, measured rather than assumed — no fix is claimed here. Nine findings; the largest are that the desktop's and the iPhone's About **Libraries** tabs serve a shared six-entry placeholder catalog (`PortableLibraryCatalog.bundled`) for the whole app — the desktop credits two SwiftPM packages it does not link and omits the JVM YubiKit it does, the iPhone credits a Java library it does not link, while Android reads the AboutLibraries-generated list from its own build — that the shared About dialog's outbound links get three different trust decisions (Android fires `ACTION_VIEW` unchecked, the desktop browses with only a platform check, the iPhone enforces an id allowlist typed **three times in two files** plus a fourth no-op `aboutLink` case, none of it derived from `shared/about/content.json`), that the AKST build-version rule is stated twice (`gradle/build-version.gradle` and `scripts/versioning/stamp-ios-version.py`) and never compared on the same instant, and that Android ships an appearance setting (`theme_mode` → light/dark/black styles via `Settings.getTheme()`) which no Compose surface honors on any build, while the desktop and the iPhone have no appearance setting at all and no `lightColorScheme` exists anywhere in the tree. The CI that packages all of it is applied unevenly too: the macOS desktop app image builds only on dispatch while Linux and Windows build on push, `check_build_inputs.py` runs in two of seven workflows, and one of six distribution pipelines publishes a checksum (Debian). the cross-build audit records each with its file and line, plus fresh evidence on the fourth pass's open findings, still open on this branch: the 8 MiB iPhone guard in front of the 4 MiB Thunderbird codec, 43 near-miss host↔shared sentences over 30 shared sentences under this pass's rule, the desktop's stored-thumbnail bound reading as 0 where the shared normalizer clamps to 96, and the iPhone's preference vocabulary stated three times in Swift plus two Kotlin catalogues. It also records what this pass measured as already consistent so the next pass does not repeat the work. No fix is claimed here: nothing was built or run for this page beyond the guard suite (`python3 -m unittest discover -s scripts/tests` — 1865 tests, 3 skipped) and `scripts/generate-about.py --check`.

 * The rest of the third-pass audit's finding 2: the 26 sentences a host still typed that a shared catalogue already stated are gone, so the count is zero and `scripts/tests/test_host_sentence_duplicates.py`'s shrinking table is now an empty one that may only stay empty. A host with no resource mapping had no way to *read* a catalogue value — the desktop and the iPhone have no translations at all, there is no `Localizable.strings` in `ios/App` — so `:ui-contract` gained `VaultSentences`: one object naming the five catalogues (`controller`, `operations`, `preferences`, `export`, `hardware`) and one function per catalogue for the Apple host, which reads a method on the shared instance rather than a property (the `OtpTiming.periodSeconds` shape). `ComposeMain.kt` lost nine literals (`A vault already exists here.`, the build version fallback, the search-fields prompt, `Don't show this message again`, `Export Thunderbird CSV`, `Export browser passwords (plaintext)`, `Remove local record`, and `The new vault passwords do not match.` twice), `DesktopEntryActions.kt` its `Set HOTP counter`, `BiometricKeyStore.kt` the sentence that is also an Android resource (the constant is now that catalogue value, and a guard asserts the resource still says the same words), and `VaultStore.swift`, `ComposeUnlockHost.swift`, `ComposeVaultHost.swift`, `BiometricUnlock.swift` fifteen between them. `scripts/tests/test_vault_sentences.py` is the companion guard: the pointer may not grow a sentence of its own, and every reference a host writes must resolve — object, function, member — against the Kotlin source, which is the compile the desktop and the iPhone cannot get locally. What remains of finding 2 is the 66 near-misses (23 groups that differ by a word), which need one wording decision each rather than a substitution.

 * Six sentences the shared layer already named were typed again by the phone, and one of them had a translation nothing read. `AndroidVaultController` spelled the four email messages and the two copy-picker titles (`Invalid email entry. Check field values and JSON structure.`, `Could not save email entry. Original retained.`, `Could not save email settings. Original retained.`, `Could not save email credentials. Original retained.`, `Choose field to copy`, `Choose password to copy`) though `VaultControllerStrings` and `VaultOperationStrings` state every one of them; the controller reads those values now. `BackupActivity`'s restore confirmation typed its own `Restore full backup` while `AndroidBackupDialogStrings.of(this).restoreTitle` — the translated one, resolved by the same activity two hundred lines below — already existed. The remaining half of this finding is measured and ratcheted rather than guessed: `scripts/tests/test_host_sentence_duplicates.py` applies the audit's own rule (a quoted literal of three words or more, starting with a capital, with no format specifier) across the host trees, fails on any sentence a `ui-contract`/`ui-foundation` value also states, and carries the 26 (file, sentence) pairs this pass left as a budget that may only shrink — five of the six files are Swift, where no gate here can compile the edit. the cross-build audit gains a status table: findings 3, 4 and 5 implemented, 2's first step implemented, 1 untouched.

 * The list had three alphabetical orders and only two of them were the same. `:core`'s issuer and label comparators each built their own `Collator.getInstance()` at PRIMARY strength, while `SharedEntryListAdapter.swift` folded case, accents and width away with `locale: nil` and compared the bytes — so `Åsa` sorted before `Zebra` on the iPhone and after it on the phone and the desktop for a Swedish device, and nothing could notice because the JVM test double pinned `Locale.ROOT`, an order neither build ran. The intent is written down once, in `EntryTextPolicy`'s documentation: case, accents and width do not reorder anything, and the *device's* language decides where a letter sorts. `TextCollation.primary()` in `:core` is the one collator both comparators use (no locale argument — pinning one is what a build must not do for the others), the iPhone compares with `String.compare(_:options:range:locale:)` and `Locale.current`, and `SharedEntryListTest` now asserts the shipping collator instead of a pinned one, with `theShippingOrderIsAccentBlindAndLocaleAware` stating both halves. `scripts/tests/test_entry_collation.py` fails if a shipping source pins a locale, if the iPhone returns to `locale: nil`, or if the suite stops asserting what ships.

 * The iPhone's vault page worded four of its own controls, and one of them had already drifted. The tag-rule button read "Rule: Any tag" on the phone and the desktop (`compose_tag_rule_any`) and "Any tag" on the iPhone, which built the sentence from a three-branch `switch`; the chip for rows with no tags was `compose_tag_chip_untagged` on two builds and a Swift literal on the third — *and that literal was what the tap was matched on* (`if tag == "Untagged"`), so translating the label would have silently broken the filter; the count beside a tab or chip was hidden at zero on two builds and built inline as `${label} (${count})` for the third, which also passed `-1` for "no count" and printed it; and the two card words disagreed just as visibly — an entry with neither issuer nor label read "Untitled entry" on the iPhone and drew an empty title elsewhere, and a row whose issuer is hidden read "Concealed" there and nothing elsewhere. `PortableVaultWording` in `:ui-contract` states all five words and the three rules that use them (`tagRule`, `counted`, `cardTitle`), `PortableVaultState` carries the stored tag functionality and the untagged count instead of a sentence, and the page words them — so the iPhone passes `tagFunctionality: store.tagFunctionality.rawValue` and `untaggedCount`, the untagged chip answers with `UNTAGGED_KEY` (`""`) rather than the word it draws, and `VaultStrings`, `VaultCardState` and the page's own `PortableVaultScreenStrings` all read the same constants. `scripts/tests/test_portable_vault_words.py` fails if a host spells one of the five again or matches the untagged tap on a label, `ui-contract`'s new `PortableVaultWordingTest` asserts the rules for both iOS targets where nothing else can run, and `scripts/tests/test_swift_kotlin_initializers.py` now compares Swift *argument labels* against the Kotlin constructor's parameter names — proven by putting `tagRule:` back, which it names before the build could.

 * The countdown ran on three clocks. The 30-second step was typed in `TokenCalculator`, in the progress ring the desktop's and the phone's frame layer computed (`30_000L - now % 30_000L`, twice on one line) and three times in the iPhone's host; the 10-second mOTP step was typed in the engine, in the contract's `PortableCodeFormat` and again in the iPhone's card; and the 8-second warning window existed six times — `Entry.EXPIRY_TIME`, `VaultUiState.expiringSeconds`, the phone's and the desktop's `if (highlight) 8 else -1`, the iPhone's `8_000` — while the contract's own `PortableCard.isExpiring` used a *fifth* number, 5, so an iPhone card turned red three seconds after the other two and its comment claimed to match `:ui-model`. `OtpTiming` in `:shared-domain` states all three once, with `expiringSeconds(highlight)` owning the zero-versus-negative convention the two controllers each wrote; `:ui-contract` gains a `:shared-domain` edge to read it (the reviewed module graph and the `run.sh`/`compile-ui.sh` gates record it), every Kotlin site delegates, and the iPhone reads `OtpTiming.shared.periodMillis()`/`warningMillis()`/`periodSeconds()`/`motpStepSeconds()` instead of its own literals. `OfflineOTPKit`'s Swift `TokenCalculator` keeps its copy because that package cannot link the framework, and `scripts/tests/test_otp_timing.py` pins the copy to the Kotlin value, forbids any Kotlin main source from typing `30_000`/`8_000`/`30000`/`8000` again (with the four same-digits-different-quantity places listed and named: the PBKDF2 floor, the clipboard retention, the NFC discovery timeout and the KDF default), and fails if the contract's card window is 5 again. `shared-domain` has its own `OtpTimingTest`, so the values are a product decision a test states rather than a literal any file may edit.

 * A third pass over what the three builds state more than once, measured after the first two passes moved the rules they found. Five things remain, and the largest is a rule that moved into Kotlin twice rather than once: the vault list is `core`'s `EntryList`/`EntryListPresentation` for Android and the desktop and `shared-domain`'s `EntryListPolicy` for the iPhone, both stating search-replaces-tags, the kind-to-tab map, the five orders and the drag rule, each with its own test set and nothing comparing them — even though `core` already depends on `:shared-domain`. The wording gap is the first audit's finding 1, now counted: 89 distinct sentences in Android's host code, 210 in the desktop's, 173 on the iPhone, of which 36 appear verbatim in host code *and* in `ui-contract`/`ui-foundation` and 66 more differ from a shared sentence only in wording — "The Thunderbird CSV could not be written." against "The Thunderbird CSV export could not be written.", "A vault already exists here." against "…in this folder." The iPhone's vault page also words three of its states itself, and one has drifted: it labels the tag-rule action "Any tag" where the other two read "Rule: Any tag", names an unnamed entry "Untitled entry" and a hidden issuer "Concealed" where they show nothing, and builds its own `Tag (3)` text. The two collation ports do not implement the same intent either — `core` sorts with `Collator.getInstance()` (the device's language), the iPhone folds with `locale: nil` — and the JVM test double pins `Locale.ROOT`, so the suite asserts the order the desktop does not run. And the countdown's two numbers (30 s, 8 s) are typed in four files while `TokenCalculator.TOTP_DEFAULT_PERIOD` already states the first. the cross-build audit records each with its file and line, why the platform cannot explain it, the one statement it should become, and the order to do them in; it also records what this pass measured as already consistent (the generated theme, tab and sort titles, the count sentence, the empty-state words, the counter line, unlock, the clipboard lifetime, letter tiles, the notice lifetime) so the next pass does not repeat it. No fix is claimed here: nothing was built or run for this page beyond the Kotlin sandbox.

 * The iOS build failed on an initializer Kotlin/Native never exported. `ScannerControlsPresentation` declared its strings parameter with a Kotlin default — `private val strings: CameraCaptureStrings = CameraCaptureStrings()` — and the app writes `ScannerControlsPresentation()`. Default arguments do not cross the Kotlin/Native boundary: the framework carried only `init(strings:)`, and the Swift file failed with `'init()' is unavailable` twenty-seven minutes into a dispatched run, after nineteen green steps. Nothing that runs without a Swift compiler could see it — the Kotlin compiled, the framework linked, the Swift kit tests never open that file — so the run that exists to prove the app was the first thing to read the call site. The class has a real `constructor() : this(CameraCaptureStrings())` now, and `scripts/tests/test_swift_kotlin_initializers.py` reads both halves of the boundary instead of waiting for a runner: it collects the public Kotlin classes in the modules the framework exposes with their constructor arity (258 classes today), collects every `Name(…)` the Swift sources make, and fails on a zero-argument call the framework cannot satisfy or an argument count the class does not export, ignoring Swift types that merely share a Kotlin name. It was proven to bite by putting the default back: the test named `QrCameraScanner.swift:14` before anything was merged. Beside it, `compile-ui.sh`'s iOS seam phase had been failing since the image-bound fix — `CGImageGetWidth` and `CGImageGetHeight` were missing from the compile-only CoreGraphics stub — so the one place `ui-foundation/src/iosMain` is type-checked without a macOS runner was red, and nobody could have run it before pushing; the two stubs restore it and the 411 sandbox tests pass with the constructor in place. What is still unproven is the Swift compile itself: no Swift compiler is reachable here, so the next dispatch is the confirmation.

 * The iOS workflow stops paying twice for the same answer, because the runner it waits for is the scarce one. Four things changed. The four JVM `desktopTest` tasks are gone from it — `Kotlin Native iOS validation` runs them for every pull request that touches those modules, on a runner that is not scarce — and the dispatched build spends its runner on the app. `~/.konan` is cached, so a cold run no longer downloads the Kotlin/Native distribution and its dependencies before it can compile anything. The Release XCFramework link, which took 30m06s on a cold runner and ran on every dispatch whatever changed, is cached by a digest of every Kotlin input in the tree (`**/*.kt`, `**/*.kts`, `**/*.gradle`, `gradle/**`, the module source trees) and only runs on a miss; a restored framework is linked against only after a check that it holds the Info.plist and both Release slices with their binaries, and it is saved only when the link that produced it succeeded, so a killed or failed link cannot leave a truncated artifact for the next run to trust. And the app is compiled for the simulator — Debug, `build/SimulatorDerivedData`, the same tree the test step reuses — before the device Release link, so a Swift mistake costs a Debug compile rather than the twenty minutes the failing run had already spent; both builds also resolve the pinned packages into one `build/SourcePackages` instead of two. `the retired iOS workflow guard` names each of these: the cache key covers the Kotlin inputs, the build is gated on the checker and the save on `success()`, the link keeps its own 60-minute budget, the JVM tasks are absent here and present in the native workflow, the simulator compile precedes the device link it front-runs, and both builds share one package checkout.

 * The iPhone shipped a second list engine. `OfflineOTPKit/EntryListProjection.swift` held a full Swift projection — category, live search, tag filter, five sort orders — with no production caller, because the live path bridges every query into Kotlin's `EntryListPolicy`; its one audience was the test that compares the two. A differential oracle is worth owning, but not inside the shipped library: a second implementation is a second answer waiting for a caller, and its comments claimed parity with Kotlin in words rather than in a check. The projection is `ios/Tests/OfflineOTPKitTests/EntryListProjectionOracle.swift` now, listed in the app test bundle so `SharedEntryListAdapterTests` and `EntryListProjectionTests` still compare against it, and the library keeps only what production reads — `EntryCategory`, `SortMode`, `SearchInclude`, `TagFunctionality`, `EntryTagFilter` and `EntryListQuery` — in `EntryListVocabulary.swift`, named for what it is. `scripts/tests/test_cross_build_second_pass.py` fails if the library states the projection again, if a production file starts using it, or if either test stops comparing against it.

 * The desktop read the bundled issuer marks with a second XML parser that had no bounds at all, while the iPhone read the same 466 files through `PortableVectorDocument` (256 KiB, depth 16, 16 384 path operations). Two readers for one set of files is two answers to "what does this mark look like", so the desktop's parser is gone: the shared reader parses the document and the path data, and `desktop/…/ui/VectorArtwork.kt` keeps only the part that legitimately differs per build — Java2D instead of Android's `VectorDrawable` or a Compose canvas — turning the shared operations into a `Path2D` and the shared brushes into paints. 610 lines became 200; the DOM parser, the colour and gradient parsing and the second `pathData` engine were deleted rather than given limits of their own. Measured with a throwaway harness over all 466 marks at 96 px and 48 px: 892 of 932 renders are byte-identical, and the 40 that differ differ on 1–21 pixels with a maximum channel delta of 42/255, which is antialiasing where the two readers approximate arcs differently. `:desktop` gains a `:ui-contract` dependency for the model (the reviewed module graph records it), `compile-desktop.sh` gains a test that a document over the 256 KiB bound is refused, and `run.sh` gains a fourth phase that renders every bundled mark through the Java2D path — the desktop file is now compiled and exercised by a gate that runs here.

 * The same export arrived under different names, and the iPhone dated two files the other builds overwrote. There were five answers for four exports: browser passwords as `passwords.csv` on the phone and the iPhone's vault host but `browser-passwords.csv` on the desktop (and `chrome-passwords.csv` from the iPhone's per-browser path), Thunderbird as `thunderbird-credentials.csv`, `thunderbird-passwords.csv` and `thunderbird_logins_<stamp>.csv`, FairEmail as `fairemail-accounts.json` and `fairemail_backup_<stamp>.json`. `ExportFileNames` in `:shared-domain` is the one table now — `browser-passwords.csv`, `thunderbird-credentials.csv`, `fairemail-accounts.json`, `offlineotp-preferences.json` — read by the phone's three document pickers and its settings page, the desktop's four pickers, and the iPhone through `ExportFileNames.swift`, so a file one build wrote is findable under the name the next one proposes. None is dated: a plaintext export is named by the user in a save sheet, and the stamp exists for the file written repeatedly without asking, which is the encrypted backup and still is. The dialect stays in the CSV's content and leaves the name. Three `passwords.csv` strings that remain are import labels, not save-sheet names, and the guard lists them. `scripts/tests/test_cross_build_second_pass.py` fails if a mirror disagrees with the table, if a save sheet stops reading it, or if a sixth name is typed anywhere else.

 * The iPhone never applied the picture bounds, and the reason was module shape rather than an oversight. `MAX_IMAGE_DIMENSION` (8192) and `MAX_IMAGE_PIXELS` (4 000 000) were stated in `:core`, which the phone and the desktop see and `:ui-foundation` — where `IosQrImageReader` lives — does not, so a 12 000-pixel photograph was refused before decoding on two builds and handed straight to Vision on the third. The bounds are `ImageLimits` in `:shared-domain` now (the module both sides can see), `InputPolicy.MAX_IMAGE_DIMENSION`/`MAX_IMAGE_PIXELS`/`validImage` delegate to it so the phone (`ScanQRCodeFromFile.kt:87,94`) and the desktop (`ZxingQrDecoder.kt:84,85`) keep their two call sites unchanged, the iPhone's reader reads the CGImage's size and returns `null` before Vision runs, and `InputPolicy.swift` states the pair it had been omitting. `scripts/tests/test_cross_build_second_pass.py` measures the one statement and all three readers instead of measuring the absence.

 * The LinSCP session name and the calendar arithmetic behind it were written twice, character for character — `LinScpCredentials.exportFilename` in `:core` through `java.text`, `LinScpInterchangeCodec.filename` in `:shared-domain` — which agree only until one of them is edited, and the disagreement would be a file the phone writes and the iPhone cannot open. The name is `LinScpInterchangeCodec.Companion.sessionFilename` now, with the one `civilFromDays` beside it; `exportFilename` keeps its name, its `@JvmStatic` and its defaults, because the desktop picker and the phone's save intent call it, and becomes a single delegating line, so the `java.text` format string and the second copy of the algorithm are deleted rather than kept in step. `scripts/tests/test_cross_build_second_pass.py` now fails if a copy returns to `:core` while still checking that all three builds reach the one statement.

 * The iOS build failed on a run that succeeded. Its framework step ran the four desktop test tasks and then Kotlin/Native's Release link for both device and simulator, under a 30-minute limit; the run reported `BUILD SUCCESSFUL in 30m 6s` and `xcframework successfully written out`, and the step was killed at 30m 10s — so the job was marked failed after passing, and the test results it had already earned went with it. In that revision, the link became its own 60-minute step, preceded by the 20-minute tests step; the then-active Kotlin Native validation lane used the same 60-minute allowance for its link (up from 50), so both workflows had one budget for that expensive build. At the time, both jobs were budgeted below the sum of their own step limits — 120 against 175, and 90 against 97 — so a slow run could have died at the job level after every step passed; that revision raised the limits to clear those totals. The then-current iOS workflow guard rejected a link bundled with tests, insufficient cold-link/job budgets, or disagreement between the two workflows; the guard has since been retired with that validation lane. The next dispatch was expected to confirm the framework step and allow the first Swift compile.

 * A second pass over what the three builds each keep in their own source, measured rather than read. Five rules exist more than once for no platform reason: the iPhone's `InputPolicy.swift` is a hand-kept copy of ten limits Kotlin owns (they agree exactly today — 2000 entries, 32 JSON depth, 1024 text characters, 32 tags, 128 per tag, 2048 secret bytes, 200 note characters, 86400 s, 16 MiB, 16384 URI characters — and it is missing the two image bounds, so a 12 000-pixel photograph is refused by the phone and the desktop and decoded by the iPhone's Vision reader); the default export file names are three tables, with the same CSV arriving as `passwords.csv` on the phone and `browser-passwords.csv` on the desktop, and the iPhone dating two exports the others overwrite; issuer artwork renders through three pipelines, and of the two XML parsers only the shared one has bounds (256 KiB, depth 16, 16 384 path operations) while the desktop's has none; the LinSCP rule — calendar conversion, session file name, 16 MiB cap — is implemented in `core` for the phone and the desktop and again in `shared-domain` for the iPhone, agreeing today and free to stop; and the iPhone's list rule is stated twice, once as the live bridge into Kotlin's `EntryListPolicy` and once as `OfflineOTPKit/EntryListProjection.swift`, which has no production caller and exists as its own test's oracle while its comments claim parity in words. the cross-build audit records each with the file and line behind it, what the one rule would be, and why the platform cannot explain the split — plus what the sweep measured and found already consistent (text caps, the 30 s clipboard, automatic-backup defaults, the retention clamp, the password range, backup names, preference keys) so the next pass does not repeat it. `scripts/tests/test_cross_build_second_pass.py` re-measures every claim, and fails the day `InputPolicy.swift` and Kotlin disagree.

 * The one workflow that compiles the shared UI for iOS had been failing on a stale test fixture, and the failure hid the compile it exists to do. `Kotlin Native iOS validation` has been red on every push since at least 2026-12-07; the log names it: `VaultToolsTest > everyToolRoutesOnceInStableGroupedOrderWithoutInvokingAdd`, `411 tests completed, 1 failed`. When `HIDE_ISSUER` became a desktop tools row, `VaultTool` grew a twenty-ninth constant and the test's hand-written fixture of callbacks did not, so `available(actions)` could never equal `values()` again — the newest row was the one row the test never covered. The fixture, the expected call order and the call count now follow the enum, and `scripts/tests/test_vault_tool_routing.py` recomputes all three from `VaultTools.kt`, `VaultActions.kt` and the test's own expectations, so a row added without a fixture fails here in seconds rather than on a macOS runner in another workflow. It also pins the distinction the test's name is about: the add callback is supplied and must never be invoked, because adding an entry is not a tools-bar row.

 * A message's lifetime was three numbers. Android scheduled four separate notice timers at `5000L` (the vault, backups, settings and About), the iPhone stamped `toastExpiry` at 2.5 s, and the desktop had no timer at all — a notice there lasted until the next user action — so the same sentence, and the same failure, since the channel carries errors too, disappeared at three different speeds. `SharedFeedback.DURATION_MS` (5 s) in `ui-foundation` is the one number now, and all three builds read it: the four Android hosts schedule from it, the iPhone through `SharedFeedback.shared.durationSeconds`, and the desktop through a `LaunchedEffect` on `copyNotice`. Expiry itself stays with the host, which is where this fix differs from what the audit first proposed: a notice belongs to a screen's lifetime, and each host has to drop it when that screen goes — Android dismisses only the revision it published, the desktop holds a string beside its vault, the iPhone checks a date. One channel is deliberately outside the timer: while an automatic backup has failed the iPhone and the desktop show that failure instead, and it waits for a dismissal, because a sentence that asks for an action should not vanish while it is read. `scripts/tests/test_feedback_lifetime.py` fails if a host types a duration again, if the seconds stop deriving from the milliseconds, if the desktop's timer stops clearing the notice, or if the failure channel reaches it.

 * The audit's eighth finding counted constants and called them catalog entries, so it published a number that was wrong and a guard that did not exist. There are three preference catalogs, one per build: the phone's `PreferencesExport.catalog` (47 `pref_*` keys and `secret_backup_password` — no `ui_*` at all), and then the two that state one vocabulary twice, the desktop's `desktopCatalog` and the iPhone's `IosPreferencesCodec.catalog`. Measured from the lists rather than the constants beside them, those are 24 and 23 `ui_*` keys, not 25 and 23, and they differ by exactly one — `ui_minimize_on_copy`, which the iPhone does not have — with the same kind on every key they share. `test_preferences_export.py` names both lists without ever comparing them, so the finding is corrected in the cross-build audit (including what was miscounted, so the next reader does not re-derive it) and `scripts/tests/test_preferences_catalogs.py` holds the two to each other: the recorded key is the only difference, no kind drifts where the keys meet, and the phone's catalog declares each key once.

 * Two shared surfaces were declared and drawn by nobody, and the guards that covered them read their *text* — which is why nobody noticed. `RestoreModeDialog` asked the merge/replace question in a frame of its own and was called from nowhere: the live surface is `RestoreModeSelection`, embedded by `EncryptedRestoreDialog` (merge by default, state in that file), and the file carries that name now. `EntryPinDialog` was a `:ui` adapter with the same problem — and the one thing it carried was wrong, `InputPolicy.MAX_TAG_CHARS` passed as a PIN length. Both are gone, the three guards point at the surfaces that are drawn, and `scripts/tests/test_shared_surface_usage.py` asks the question they did not: every `@Composable` declared in a shared module has a call site outside its own declaration (a composable drawn only by its own file counts; one nobody calls does not). Left on purpose and recorded: `BackupDialogStrings.modeTitle`, `modeBody`, `chooseToReplace` and `chooseToMerge` are unreferenced now, and removing them means 31 locale files and the translation-coverage counts — the R1 sweep, not this pass.

 * The HOTP counter field had three rules, and the pair on the desktop disagreed with each other. The phone asked `text.isNotEmpty() && text.toLong() in 0 until Long.MAX_VALUE`; the desktop's dialog asked `text.trim().toLongOrNull() in 0L until EntryUsage.MAX_COUNTER`; and the desktop's own `submitCounter` asked a third time, in the opposite direction — so `" 42"` was refused on the phone and accepted on the desktop, and `MAX_COUNTER` was accepted by the desktop's dialog and then dropped by the desktop's submit, after the sheet had closed. `CounterAdvance.isValidText` and `CounterAdvance.isValidValue` are the rule now: trim, digits only, `0..MAX_COUNTER`, where the ceiling is storable because it is the value a chip stops at. The characters are checked before the number because `String.toLongOrNull` follows the platform's number grammar — a rule that leaned on it alone would read Arabic-Indic digits on the JVM and refuse them on Kotlin/Native, so the phone and the iPhone would have disagreed next. `scripts/tests/test_counter_input.py` fails if either host re-states the range, and `CounterAdvanceTextTest` plus a sandbox check pin the accepted forms.

 * A cross-build inconsistency pass, measured rather than assumed. Nine things still differ between the builds for no reason a platform can explain: the same failure is worded three ways in host code (95 distinct English literals on Android, 217 on the desktop, 170 on the iPhone, and only three sentences identical on all three); the transient message lives 5 s on Android (four copies of the literal), 2.5 s on the iPhone and until the next action on the desktop; a Thunderbird CSV is capped at 4 MB on Android and the desktop and 8 MB on the iPhone, and the Swift bridge hardcodes nine size bounds that Kotlin already states (`VaultProtocol.MAX_DOCUMENT_BYTES`, `FairEmailImport.MAX_BYTES`, `BrowserCsvCodec.MAX_FILE_BYTES`); the HOTP counter field has two validators that disagree about surrounding whitespace; the shared UI spells its spacing as 66 `dp` literals across 15 values while referencing `SurfaceRowMetrics` nine times; atomic write verification exists on Android only; `RestoreModeDialog` and `EntryPinDialog` are shared surfaces with no production caller, pinned by guards that read their text; and the `ui_*` preference vocabulary has two hand-kept catalogs (25 keys in `PreferencesExport`, 23 in `IosPreferencesCodec`). the cross-build audit records each with the file and line behind it, what would make it one rule, and the guard that fix should bring — plus the platform capabilities that *should* stay three implementations, so a later pass does not "unify" the KeyStore, the SAF pickers or the camera. `the cross-build evidence guard` re-measures the counts and every cited line, so the audit cannot describe a tree that no longer exists.

 * The phone's two dozen settings rows that no other build states were measured instead of assumed. Reading them as "the desktop and the iPhone lack these features" would have lifted all twenty-four into shared rows, and fourteen of them would have been duplicate entry points for settings the other builds already offer: the card display holds the tap actions, the reveal timeout, minimize-on-copy, focus-search-on-start and hide-global-timeout; the tag filter cycles the tag rule; the shared automatic-backup dialog holds the folder, the password source and the retained count. Seven are platform surfaces no other build can have (app locale, theme, "black in auto mode", screen-capture and app-switcher policy, input protection, the panic responder, the encrypted-backup broadcast, KeyStore reset, special features). One row is genuinely two keys for one feature — the phone's `biometricUnlock` and the iPhone's `biometric`, with two different flows, so settling it is a product decision — and one is left undecided on purpose (`backupFiles`). The settings-parity table records each verdict and its file/line evidence; the then-current parity guard kept it honest, failing on an Android-only row with no stated reason, a verdict outside the four recorded categories, or a citation whose file or line no longer exists. The Android page-overlay plan also gained the measured inventory of what the settings window is made of (29 dialog flows, 8 picker call sites, 14 encryption-task references, 41 preferences-transfer references) so the frame move starts from numbers rather than another reading.

 * The phone's settings page is the shared page's sections first. Card layout, the search fields, the storage location and the two preferences transfers were rows of the phone's own — `display`, `search`, `storage`, `exportPreferences`, `importPreferences` — in sections of its own: card layout under *appearance*, storage under *backup*. Every other build drew `cardLayout`, `searchIncludes`, `storageLocation`, `prefsExport` and `prefsImport` under *vault* and *preferences*, so the same five settings sat at different heights under different headings on two pages that both claimed to be "settings", and each page was internally consistent — the inventory had a row per build rather than a row per feature, which is exactly how that survives a guard. Those five rows are `MOBILE` now and the duplicates are gone, `SettingsActivity` answers the shared keys, `SETTINGS_ANDROID` draws security → vault → hardware → appearance → backup policy → preferences → special, and `AndroidSectionTitles` gained the two headings the phone did not have. Three shared rows stay off the phone with reasons, not by accident: `CHANGE_PASSWORD` (it changes from the Authentication dialog), `HIDE_ISSUER` (the switch is inside the card-layout dialog) and `ABOUT` (About is a page over the vault, and settings is a separate activity) — `test_vault_surface_catalogue.py` fails on a fourth, and `noPageDrawsOneFeatureUnderTwoKeys` fails if a feature ever reaches a page twice. Every row the phone had, it still has.

 * The contract's tests run locally now, and two of them were failing. `ui-contract/src/commonTest` is a real test source set — Gradle builds it for the JVM, Android and both iOS targets — but nothing that runs here reached it: `:ui-contract:desktopTest` is only invoked by the Kotlin Native workflow, whose last runs died on macOS runner capacity. So `VaultPageBodyTest` failed on master while every available gate stayed green. `scripts/kotlin-sandbox/run.sh` now compiles and runs that source set against `contract-tests/` — a deliberate subset of `kotlin.test` and a reflection runner, because the sandbox has neither Gradle nor JUnit — and the classes are listed from the directory, so a new test file needs no wiring. The two failures were real: `everyRowAPageOffersItsBuildIsDrawnByABody` and `withinASectionTheInventoryDecidesTheOrder` compared each page against the *whole* inventory, so the phone's thirteen tools-bar rows (`AUTO_LOCK`, `CARD_LAYOUT`, the hardware dialogs, About…) read as rows nobody draws. `VaultPageBody.TOOLS_BAR` states them — rows a build reaches from its bar rather than a page, which is neither drawn nor absent — and three new tests hold the distinction: a bar row is a real row, is not drawn by a page and is not declared absent; an absence names a real row and is not drawn; and `AUTOMATIC_BACKUP`, the one row the phone lacks, is neither.

 * Every Gradle build had been failing since the pre-vault frame landed, and the reason was two mistakes in one commit's worth of code — one hidden behind the other. `SharedPreVaultFrame` took `content: ColumnScope.() -> Unit` without `@Composable`; the Compose compiler plugin turns a composable lambda into `ComposableFunction1`, so `:ui-foundation:compileAndroidMain` failed with "Argument type mismatch: actual type is 'ColumnScope.() -> Unit', but 'ComposableFunction1<ColumnScope, Unit>' was expected", and the desktop builds failed on the same file. `scripts/kotlin-sandbox/run.sh` compiled it happily because the Compose stubs carry `@Composable` as a plain annotation with no plugin behind it, so `scripts/tests/test_composable_lambdas.py` now checks the shape the plugin transforms. Behind it, `Don't split` in `strings_settings.xml` had an unescaped apostrophe, which stopped `mergeFdroidDebugResources` before Kotlin compiled at all — the error aapt2 reports is "Can not extract resource from com.android.aaptcompiler.ParsedResource", and `scripts/tests/test_resource_values.py` now checks every values directory for that, for duplicates, and for references that are not references. The Android job also publishes its Gradle cause, compiler errors and log tail as check-run annotations, one mode per step: the log is an artifact, and an artifact is not readable from a sandbox or from the Checks tab.

 * The card-layout dialog was English on a translated phone. `CardDisplayComposeView` built the shared dialog with no `strings`, so the tools row and the settings page each opened a panel whose headings, option words, eight toggles and buttons were the value's English defaults — beside a translated page listing the same settings — and nothing could see it: the shared value's own KDoc said Android was not one of its renderers. `AndroidSharedCardLayoutStrings` resolves all 38 members, reusing seven words the settings catalogue already translates (`Card layout`, `Label display`, `Token grouping`, `Thumbnail size`, `Hide global timeout bar`, `Save`, `Cancel`) and naming the other 31 as `compose_card_layout_*`; `CardLayoutDialog` and `CardDisplayComposeView` take the value, and both screens pass it. The other shared values now state their Android face — mapped, converted, concrete labels or a recorded reason — in `scripts/tests/test_shared_strings_android_face.py`, which fails on an unclassified value or a "not rendered" claim Android contradicts. The retired locale-coverage report described coverage across 30 languages and could list missing keys by locale. The translation decision for the 383 `compose_*` names is English by design and translatable, never `translatable="false"`; the seven already-translated names stay pinned.

 * The vault's count label is the contract's now, so the iPhone asks it instead of rebuilding it. `12 entries` / `3 of 12` was `VaultStrings.countLabel` on the desktop and Android and a hand-written closure in `ComposeVaultHost.swift`, with the English noun hardcoded — the same screen reading differently in two languages, and neither build looking wrong on its own, because `ui-model` is a JVM module the iPhone's framework does not export. `VaultCountLabel.of(shown, total, entries)` lives in `ui-contract`: the empty vault decides first, an unfiltered vault shows one number, a filtered one shows both, and the noun is a parameter because it is a word to translate rather than part of the rule. `VaultStrings.countLabel` delegates with `entriesSuffix`; the Swift host calls `VaultCountLabel.shared.of(…)` with its own noun and keeps no branches. Guarded by `VaultCountLabelTest` in the contract and `scripts/tests/test_vault_count_label.py`, which now fails if either side grows a copy back.

 * The vault frame knows what a page is. About and the hardware page were drawn over the vault's content already, but each one was a field, an `if` in `onBackPressed` and a line in `onDestroy`, kept in the order someone last edited — so a third page meant editing three methods and hoping the order was right. `VaultPageHost` (`isOpen`, `close()`) is the one contract, both hosts implement it, and `MainActivity.openPages()` is the frame's stack: Back closes the top page before the frame's own behaviour, destruction closes whatever is still up, and the host — not the frame — keeps the page's session, pickers and secrets. Settings and backups still start activities; the Android page-overlay plan records what each of the two must take over, the session guards to preserve, and the device checklist that has to pass first, because the move is a state machine rather than a layout and none of it can be proven without a picker. Guarded by `scripts/tests/test_page_overlay_hosts.py`.

 * A dialog body has a rhythm now. `SharedDialogFrame` laid its children flush — no arrangement at all — so a dialog's paragraph sat directly against the toggle or field beneath it, while the same two elements were 12 dp apart on a page. The frame spaces them by `SurfaceRowMetrics.DIALOG_CONTENT_SPACING_DP` (8), which is the value the two dialogs that had bothered to space themselves had already picked. A dialog that passes one Column of its own is unaffected: the spacing is between the frame's direct children.

 * A two-state row is one row again. The page renderer had exactly one toggle row — label left, checkbox right, `SurfaceRowMetrics` around it — and nine dialogs built their own `Row { Checkbox; Text }`: checkbox on the left in most of them, an 8 dp gap in some and none in others, 4 dp of vertical padding in one file and 8 in the next. The same setting therefore looked different depending on which surface opened it, which no guard could see because every file was internally consistent. `SharedToggleRow` is the one implementation now (it delegates to `SharedSurfaceRow`, so there is no second renderer) and every toggle surface draws it: auto-lock, the hide-this dialog, entry confirmation, hardware copy, the settings export, multi-choice selection, card layout's eight switches, the LinSCP export and the tag picker. Guarded by `scripts/tests/test_toggle_row.py`: no other Compose file in `ui-foundation` may draw a `Checkbox` at all.

 * The camera overlay's "Cancel" was an English literal in `ScannerControlsViewController` — the only chrome the app paints over the iPhone's VisionKit camera surface, in a file the Kotlin sandbox does not compile, so nothing could notice it. `ScannerControlsPresentation` now takes a `CameraCaptureStrings` (which already names that word), and its 8 dp inset is `ScannerOverlayMetrics.INSET_DP`. Guarded by `scripts/tests/test_scanner_overlay_wording.py`.

 * The About page was the only page in the vault that was not on the vault's page frame. It called the navigation widget directly and laid its content out flush against the screen edge, inside the *dialog's* 380 dp scrolling window — so the page beside settings and backups had no heading, no 16 dp inset and a floating scroll box in its top third, while the dialog-shaped presentation is the only one where that window is right. `SharedAboutScreen` now draws `SharedSurfacePage`, the same frame as the settings, backups and hardware pages: one heading, one inset, one rhythm, one scroll, one Back row. `AboutContent` takes the window only when a dialog asks for it (`windowed`), so the dialog is unchanged. The page's numbers moved into `AboutMetrics`, and `scripts/tests/test_page_frame.py` fails if a page draws the navigation under the frame or a page carries a dialog's window.

 * The first-run wizard did not draw the frame the unlock screen draws. Unlock spelled out the deep background, the centred 380 dp card, the scroll, the 24 dp inset and the 12 dp rhythm; the wizard drew none of it — no background at all, a full-width column at a 16 dp inset, and its step counter and Back/Next row pinned to the two ends of the window rather than sitting in the card with the form. On a phone the window happened to be deep already, which is why the missing background was invisible; on the desktop and the iPhone it is the difference between a screen and a panel floating on whatever the host painted. Both screens now draw `SharedPreVaultFrame`, which owns the card once, and the wizard's pages stopped insetting and scrolling themselves inside it. Guarded by `scripts/tests/test_pre_vault_frame.py`, which also pins that the wizard's Back/Next gate still reads `enabled = step > 0 && !busy && !completed`.

 * The artwork picker the phone opens from an entry form spoke English. `ThumbnailPickerComposeView` never received a `SharedThumbnailPickerStrings` — it took its title and one label as parameters and let the shared dialog default the rest — so the search hint, the "default uses a letter tile" note, the "(selected)" marker, the back action and the close button were English on a build that ships thirty-two translations, while the standalone picker on the same phone drew the same chrome translated. The password-creation form had the same shape one level up: it dropped the `pickerStrings` the view already held, so its artwork row fell back too. Both now pass them, and `scripts/tests/test_android_strings_handoff.py` states the rule the two were missing: an adapter in `:ui` that defaults a `…Strings` parameter must be called with it by every Android host — the phone is where a default becomes a bug, because `:ui`'s `androidMain` has no `R.string` by design and the words come from `app`'s mappers.

 * One vault screen: `VaultScreen` (Android and desktop) and `PortableVaultScreen` (iOS) were two compositions over one component set, and the difference between them was not layout — `SharedVaultPage` already owned the frame — but *policy*: which header regions exist for a given state. The desktop hid its app bar, countdown, tools, search, tabs, tags and sort strip behind "show controls"; the iPhone, in the same state, kept its app bar and countdown and hid only the bands. Both behaviours are kept, and both are now `SharedVaultHeaderPolicy.of(showControls, hasTools, hasTags, hasSort, hideGlobalTimeout, hasEntries, globalProgress, progressFollowsControls, topBarFollowsControls)` in `SharedVaultScreenRoot.kt`, so the data rules (an empty band is not drawn, progress needs entries and a running total and no hidden timeout) are stated once and the two host deltas are two flags instead of two files. Neither screen gates a slot any more, so no build can lose a region to its own condition; guarded by `scripts/tests/test_vault_screen_root.py` and the sandbox check "one header policy answers for every host's vault screen".

 * A desktop first-run restore no longer asks for the new vault password twice. The wizard's step 2 owns it, and `NewVaultRestoreDialog` then asked for it again with a confirmation; the dialog now takes the password the host already holds (`knownNewPassword`) and hides its own fields, submitting what the user typed. The iPhone passes nothing and keeps its fields, since it has no wizard password to hand — one dialog, two honest configurations.

 * The last native entry form is gone: `Dialogs/ManualEntryDialog.kt` (657 lines) and `dialog_manual_entry.xml` are deleted with their `run.sh`/R-stub entries, the `dismissActive()` call that was their only caller, and the sandbox check that drove their view tree. Every rule they carried is asserted on a live surface now — `ManualEntryInput` (seeding, validation, `withoutSecrets`), the shared editor's SSH rows, `EntryDraft` stamping, the adapter's `replaceEntry`, the dialog frame's scroll, and the shared `UriImportDialog`, which turned out to have carried the pasted-URI field all along (an earlier audit note claiming the dialog owned that capability was wrong and is corrected in §F32). The 31 string names that lost their only reader are pinned in the unreferenced-string census rather than deleted, because several are also the words the shared form reuses.

 * The vault's count label is one rule again: `VaultStrings.countLabel(shown, total)` decides between no count (empty vault), `12 entries` and `3 of 12`, and `VaultScreen` calls it instead of building the strings itself. The noun comes from `entriesSuffix`, so a localised build no longer shows the English word in the middle of a translated page. iOS still composes the same sentence in `ComposeVaultHost.swift` — its module cannot reach `ui-model` yet — so `scripts/tests/test_vault_count_label.py` pins the Swift copy to the Kotlin rule branch for branch: this drift was silent before, because each build looked right on its own.

 * The rules the dead native entry form was the only witness to now live in the model: `ManualEntryInput.forEntryEdit` seeds a note body, an SSH public key and its connection (never the private key), `fromEntry` seeds no secret at all, a blank edit keeps the stored body and key, `build()` refuses a cross-category conversion, an OTP type change with a blank secret and a removal with no existing entry, and `withoutSecrets()` clears every secret field and the removal flags on dismissal. Each is now a sandbox check, which is the first step of retiring `Dialogs/ManualEntryDialog.kt` — see the layout-consistency audit §F30 for the eleven guards that read it and what each becomes.

 * One manual backup format means no format picker, and the phone's backups page is the shared page: the Android page drew a "Backup type" heading over a one-item list whose only row was the password-encrypted format it already had selected, then just two rows — export and restore — because every other transfer was reachable only from the vault's tools bar. `VaultPageBody.BACKUPS_ANDROID` states the shared page's four sections now (encrypted backup, other formats, email clients, links) and draws its fourteen rows from the tools inventory, the same rows the desktop's page shows, in the same order; the `format:ENCRYPTED` row is gone with the picker and `backup_label_type` is deleted from every locale. The twelve rows whose flow is the vault screen's — CSV, archive, FairEmail, Thunderbird, LinSCP, URI import and the timestamp toggle — finish the page with `Constants.EXTRA_BACKUP_PAGE_TOOL` and the session generation they were drawn for, and `MainActivity.runBackupsPageTool` answers each with the call its tools bar already made; the two encrypted-backup rows stay in the page and keep the words this screen has always used. `AndroidSectionTitles` is the one `when` that gives a section its Android words, read by both pages, and the three headings the phone did not have are new translatable resource names. `AUTOMATIC_BACKUP` is the one row the phone states it lacks (`VaultPageBody.absent`), because it schedules its automatic backups from its settings page. Guarded by `scripts/tests/test_vault_page_bodies.py` (the two builds draw the same four sections; every absence has a recorded reason; every handed-back row is answered by the vault screen) and `scripts/tests/test_page_section_titles.py` (every drawn section has a localized heading read from a declared string).

 * No activity inflates a layout to hold a Compose view: the three stub layouts that were left — `activity_main.xml`, `activity_hardware_keys.xml`, `activity_hardware_unlock.xml` — are gone and their activities mount the shared Compose surface as their content, the rule the settings, backups and About pages already followed. The vault frame is one `FrameLayout` built in `MainActivity` whose id (`R.id.cardList`) is declared in `values/ids.xml`, so the activity and its device tests still find it and no layout file can grow a second view tree over the shared screen. Also: the desktop's settings page now ends with the About row, as the iPhone's always has — `ABOUT` is no longer treated as a navigation row, because About is an overlay page with no page body of its own and a settings page offering it is not offering a way into itself.

 * One row order for the shared pages: the desktop draws the settings and backups pages from its own tools vocabulary (`AUTO_LOCK`, `CHANGE_PASSWORD`, `ENROLL_HARDWARE_UNLOCK`, …) while every other build uses the shared page's keys, and the two lists had drifted apart. On the desktop's settings page the security section read password-change before auto-lock, the vault section put the storage row first where every other build puts it last, and the hardware section ran enroll→remove→copy→oath against oath→copy→enroll→remove everywhere else; its backups page drew three sections where every other build draws four, with the email exports and the LinSCP import sharing one "import and export" heading no other build has, and it carried the backup-timestamp toggle on the settings page while every other build carries it on the backups page. `VaultSurfaceCatalogue.FEATURES` now names each tool key's shared counterpart, the tool rows are ordered and grouped with them, and the same rows therefore read in the same order under the same headings on all three builds — the desktop's settings page is security, vault, hardware, preferences and its backups page is encrypted backup, other formats, email clients, links, exactly as the iPhone's. The inventory was wrong about two iPhone sections as well (its email-client and LinSCP rows were filed under "import and export" while the page drew "Email clients" and "OfflineOTP links"), so the inventory now describes the page it claims to. No feature moved off any build: the timestamp toggle changed page, not availability. Guarded by a new `SameOrderOnEveryBuildTest` in `scripts/tests/test_vault_surface_catalogue.py`, which fails when a paired row moves on one build only.

 * One settings page: Settings and backups were three renderings of one screen. Android mounted two near-identical views (`SettingsOverviewComposeView`, `BackupOverviewComposeView` — same fields, same notice revision, same row guard) on two activities; the desktop drew `SharedVaultToolsScreen`; the iPhone opened the same sections as a *sheet* (`SharedVaultToolsDialog`) after converting `PortableSection`/`PortableRow` into the page's groups by hand and spelling the page's description with its own Kotlin literal. The iPhone now draws `SharedVaultToolsScreen` — the same page, with the same Back row — so all three builds show one screen. `PortableVaultPresentation` keeps the page and the dialog in separate slots, which is what a sheet could not do: a dialog opened *from* settings (About, auto-lock, a hardware page) closes back onto settings instead of onto the vault, exactly as it does on Android and the desktop, and Back on the page itself returns to the vault. Each slot has its own epoch guard, and a refusal lands on the surface that asked. The row-to-group conversion and the description sentence moved into the shared layer (`PortableSurfaceState.asToolGroups()`, `sharedToolsDescription()`); the host supplies actions only. On Android the two views became one `VaultPageComposeView` for both activities — the activities still exist (a container decision) but "how a page is built" exists once. `SharedBackupScreen`, the alias that had no callers left, is gone, and the file that holds the page is `SharedVaultToolsScreen.kt`. Guarded by `scripts/tests/test_shared_page_navigation.py`.

 * Theme text selection: `ForestTheme` imported `LocalTextSelectionColors` and `TextSelectionColors` from Material 3, where they do not exist — they live in `androidx.compose.foundation.text.selection`. The Kotlin sandbox stubbed them under the wrong package, so it stayed green while `:ui-foundation:compileKotlinDesktop` and the metadata compile failed with four unresolved references, which is what the iOS validation job reported. Both import and stub moved to the real package, so the gate now proves the build the platforms actually run.

 * One dialog frame: Every shared dialog now opens `SharedDialogFrame` instead of spelling out its own Material `AlertDialog`: one title style, one bounded scrolling body (`DIALOG_MAX_HEIGHT_DP`), one status line in the live region, and one action row built from `ForestTextAction`. The fifty-one call sites in forty-seven files disagreed on all three: 22 scrolled their body and the rest silently cut long warnings off, 4 used Material's `TextButton` while every other action used the app's, `SharedEmailDetailsDialog` put three actions where the frame has room for one, and busy gating was written three ways — some dialogs disabled Cancel while a long operation ran, others did not. The frame's `confirmEnabled` and `dismissEnabled` are separate for that reason: a busy dialog keeps its way out and only the commit stops accepting taps. Content the frame cannot own (camera preview, QR matrix, artwork picker, format pickers, fields) stays in `content`, and the standalone `ScrollableDialogBody` wrapper went with it: the frame is the only scroll. Guarded by `scripts/tests/test_shared_dialog_frame.py`: only the components file may call `AlertDialog` or `TextButton`, every dialog file must draw the frame or hand off to one, and nothing may reintroduce the removed single `enabled` flag.

 * One row list, one page frame: The settings, backups, tools and hardware surfaces now share one row renderer and one page frame instead of two. Android and desktop drew `PortableToolGroup`s with `SharedVaultToolGroups`; the iPhone drew `PortableRow`s with its own `PortableRowView` inside `PortableSurfaceDialog` — same concept, different spacing (8 dp between rows vs none, 4 vs 10 dp around a section), a different shape for a row without a detail line, and two row kinds (toggle, inline field) the pages could not draw at all. Both contracts now project onto `SurfaceRow`/`SurfaceRowKind` and are drawn by one `SharedSurfaceBody`, so pages gained toggles and inline fields and the iPhone's sheets gained the shared action row, section headers and live-region status; `SharedSurfacePage` owns the page frame (navigation, background, 16 dp inset, 12 dp spacing, title, prose, one page-owned control) for the tools/settings/backups page and the hardware page, whose PIN field is now a slot in it. `PortableVaultScreen.kt` (the iPhone's vault page) and `AutomaticBackupDialog.kt` also joined the Kotlin sandbox gate: both were excluded as reading `:ui-model`, which neither imports.

 * iOS CI: The XCTest gate named a simulator from `xcodebuild -showdestinations` instead of trusting `simctl`'s list — when the two disagreed the step failed with exit 70 ("Unable to find a device matching the provided destination specifier") after the Kotlin tests had already run on that device. The then-used selector preferred the device the domain tests used and otherwise fell back to the newest simulator xcodebuild offered; its output was uploaded as evidence, and a destination that still could not be resolved rebooted the device and retried once before reporting. This simulator-validation path has since been retired.

 * First-run wizard: The welcome page is the password page. It carried one paragraph and a Next button and nothing else, so its text now opens the page that asks for the vault password — `strings.welcomeTitle` and `welcomeDescription` above a `ForestType.section` heading for the password section, on Android, desktop and iPhone alike. `SharedSetupSteps` is `CREDENTIALS = 0, COMPLETION = 1, COUNT = 2`, the shell counts `N / 2`, the first page no longer enables Back, and the unused `SharedSetupChoiceScreen` is gone (its file is now `SharedSetupCompletionScreen.kt`). A new `section` size joins the theme catalogue.

 * Restore and import visibility: A restored or imported account keeps its actions. The document format writes `details_visible` only when it is true, so an entry from a backup that never carried the field arrives concealed — and a concealed row loses its code, tags, counter, timings and every copy, edit and account affordance, keeping the Reveal button alone; users had to press Reveal and then Hide again on each restored account. One shared rule now adopts what a restore installs (`RestoredEntries`, called from `VaultRestoreMerge.plan`, the first-run `FinishIntroTask`, Android's import path and the shared `VaultSessionState.importEntries`), and the Apple store adopts the same rule in its restore, first-run restore and migration import (`VaultStore.adoptVisible`). An entry the vault already holds is left exactly as it is, hidden ones included, and the document format is unchanged: absent still means concealed to every reader.

 * Theme consistency across every UI element: `ForestTheme` now hands Material 3 a complete theme instead of a colour scheme with twelve of thirty-six roles filled and no typography or shapes. Every Material colour role is a palette entry, so dialogs, dropdowns, menus, text-field outlines, checkboxes and progress bars stop painting themselves in Material's baseline purple-grey; Material's fifteen type roles map onto the app's named styles (`headlineSmall`/`titleLarge` are `ForestType.title`, `labelLarge` is `ForestType.navAction`, `bodyLarge` is `ForestType.body`) instead of 24sp/dialog-title and 16sp body defaults, and `LocalTextStyle` makes a bare `Text` the app's body copy; Material's five shape roles map onto one corner scale, and `LocalTextSelectionColors` uses the accent. The type sizes and corner radii joined `shared/theme/forest.json` (`typeSp`, `radiiDp`), so `scripts/generate-theme.py` now also writes `ForestTypeScale.kt`, `ForestShape.kt`, `forest_type.xml` and `forest_dimens.xml`, and the Android `TextAppearance.OfflineOTP.DarkForest.*` styles name the generated scale — a native button is 16sp like the shared dialog action it mirrors, not 14sp. Call sites no longer spell `RoundedCornerShape(n.dp)`; the card, field, chip and dialog radii come from `ForestShape`, and the native card/dialog dimens follow the same catalogue (12dp/16dp instead of 4dp). Guards: `scripts/tests/test_shared_theme_consistency.py` and the sandbox check "every Material element reads the one palette, type scale and corner scale" fail when a component chooses its own colour, size or radius, when a Material role is left at its baseline, or when a Compose host mounts without `ForestTheme`.

 * Backup restore: Remove the older OfflineOTP backup. The restore-source picker now offers **OfflineOTP backup (current)** — the saved vault container or this app's own password-encrypted `OOTP` export, told apart by magic bytes before any password is used — and **andOTP portable backup**, with the numbers and the "Previous OfflineOTP portable backup" source gone. The legacy PBKDF2-HMAC-SHA1 `OOTP` export that older OfflineOTP versions wrote is no longer an OfflineOTP source: the current source refuses it at the framing step, and there is no `offlineotp` selection left to choose. Those files still restore exactly as before through the andOTP password-encrypted encoding, whose wire format they share, and automatic backups keep restoring through the unselected reader, which now derives the route from the KDF. Vault copies are untouched; nothing that restored before stops restoring. The shared protocol corpus, its generator and the JVM/Swift contract tests pin the routing, and the backup/restore guide and the portable-vault protocol guide describe the two remaining sources.

 * Shared multi-identity email editing, press-and-hold drag reordering & countdown timer parity: Move comprehensive multi-identity email editing (`SharedEmailEditDialog`), masked credential-only rotation (`SharedEmailPasswordDialog`), and connection/sender settings with staged secondary SMTP identity (`#2..#N`) removal (`SharedEmailSettingsDialog`) into `:ui-foundation` over pure KMP DTOs in `:ui-contract`, sharing one Compose Multiplatform implementation across Android, Windows/macOS/Linux desktop, and iOS. Wire dedicated `Edit settings` and `Change passwords` actions from `EmailDetailsDialog` on Compose desktop, Android (`EmailDetailsComposeView` starting masked by default plus inline revealed-card `Connection details`), and iOS (`ComposeVaultHost` + `OfflineOTPKit` `EmailEditInput`/`EmailPasswordInput`/`EmailSettingsInput` preserving custom issuer, label, hidden label, brand artwork, newline-separated tags, and FairEmail extensions). Share `portableEntryDragDirection` in `:ui-contract` so iOS `PortableVaultScreen` supports press-and-hold drag-and-drop card reordering with lifted previews and viewport edge auto-scrolling alongside masked OTP countdown rings, and expose persisted `Show individual countdown timers` (`ui_show_individual_timeouts`) in `SharedCardLayoutDialog` and portable preferences exports on both desktop and iOS.

 * Cross-build selective export, per-entry export & display/search settings parity: Add selective FairEmail account export (`MultiChoiceSelectionDialog`) and per-entry browser password CSV / raw password archive export actions on Compose desktop, matching Android and iOS, and share `ThunderbirdImport.isExportable` across Android and desktop so selective Thunderbird export covers both `EMAIL` accounts and legacy URL-bearing `PASSWORD` logins while excluding non-URI entries. Extend `SharedCardLayoutDialog` in `:ui-foundation` across Compose desktop and iOS with configurable token digit grouping (`ui_split_group_size`), `Show previous code` (`ui_show_prev_token`), and `Hide issuer` (`ui_hide_issuer`), add configurable search-field selection (`ui_search_includes`: `Label`, `Issuer`, `Tags`) on desktop and iOS via the shared `MultiChoiceSelectionDialog`, and persist `ui_tag_functionality`, `ui_show_prev_token`, `ui_split_group_size`, and `ui_search_includes` across sessions and portable preferences exports on both desktop and iOS.

 * Shared UI & credential workflow parity follow-up: Align credential copying across Android, Compose desktop, and iOS so revealed `EMAIL` entries offer incoming/outgoing password copy via `EntryCopyDialog`, `PASSWORD` entries with usernames offer password vs. username selection, and concealed `NOTE` cards copy directly on iOS alongside inline revealed-card deletion. Add `SharedThumbnailPickerDialog` in `:ui-foundation`, preserve custom brand-logo artwork when editing entries on iOS instead of resetting to issuer defaults, and expose artwork selection in both the iOS manual editor and per-entry actions. Fix iOS browser password CSV export to respect session reveal (`VaultStore.isRevealed`) and group browser dialects through the shared `PasswordExportDialog`, add preview confirmation and legacy mail-scheme `PASSWORD` coverage to iOS Thunderbird CSV import/export, and expose persisted `Hide issuer` (`ui_hide_issuer`) in Compose desktop's `SharedCardLayoutDialog` and portable preferences catalog.

 * Cross-build shared UI & feature parity: Restore Thunderbird CSV import and selective export on Compose desktop, add per-entry account actions on desktop (QR code display, details, tag editor, brand-logo picker, direct HOTP counter editing, and keyboard/menu reordering) using shared `:ui-foundation`/`:ui` dialogs, and expose persisted tag-matching rule cycling (`Any tag` / `All tags` / `One tag`) in the desktop tag bar and preferences export. Extend the portable manual-entry contract and iOS Compose host with TOTP/HOTP hash-algorithm selection (`SHA1`/`SHA256`/`SHA512`), explicit removal of stored hidden labels/mOTP PINs/SSH passphrases, `Hide issuer` and `Card layout` portable preference sync, and dry-run setting-count previews in both iOS and Android `PreferencesImportDialog`.

 * LinSCP Key/Sessions: Support the updated plain JSON interchange alongside LSCPVLT2 and legacy session backups, preserving complete session metadata and opaque LinSCP fields. Add explicit key/session selection on import and export across Android, desktop and iOS. Encryption remains the default; plain-text export requires opt-in and warns that software on the device can access the secrets. Rename the SSH Keys category to Keys without changing stored type identifiers.

 * About parity: Replace desktop’s single-item Help menu with a direct About action available while locked or unlocked. Restore project links, license information, credits, contributing and trademark disclaimers. Generate Kotlin, Swift and Android default text from one checked-in catalog; retain Android translations, Libraries tab, special-feature tap behavior and flavor extras. iOS gains the same project information and explicit external-browser links.

 * Email editing: Share Android/desktop creation and comprehensive editing forms, expose stored account and every SMTP identity field without dropping imported extensions, add compact protocol/encryption/boolean selectors and password reveal controls, and reuse the existing validated save paths. Add a matching guarded SwiftUI editor and the requested local-edit warning. Native platform validation remains required; see the email-parity audit.

 * OTP/note parity follow-up: Reuse the shared Compose form for Android creation and existing guarded import persistence for adoption. Align Android/iOS copy ordering with desktop (save usage before clipboard). iOS gains session-only visibility, hidden token/note copying, previous TOTP/Steam display, inline reveal-gated editing/deletion and stale-entry/session checks; HOTP copy no longer advances the counter.

 * OTP/note editor consolidation: Android now uses the desktop Compose edit form and shared draft validation, including editable credentials, parameters, PIN removal, Hidden Note/Hidden Label, type and artwork. Add editor/session identity guards and dismissal cleanup. iOS gains OTP type/artwork editing, lossless newline-separated tags, consistent labels and stale-target rejection. Record remaining list/clipboard differences in the OTP/note parity audit.

 * Note/OTP parity: Allow copying concealed notes on desktop; add Android Delete and show it only on revealed cards on both clients. Name the body Hidden Note in both editors and preload it for desktop editing. Desktop OTP editing now labels Hidden Label consistently and permits validated OTP-only type changes, with explicit secret re-entry when switching types.

 * App icons: Explicitly set the Compose desktop window icon to the Android forest-and-padlock artwork. Generate macOS icons from the full-resolution shared Android/iOS source for both CI and local packaging; fail rather than silently use a default icon.

 * OTP desktop/Android parity: Standardize Copy Token; allow masked OTP copying without revealing the card, while retaining session/identity guards. Android shows previous tokens by default (explicit preferences remain respected) and exposes the guarded Edit action. Desktop OTP editing preloads and displays the secret, mOTP PIN and protected label, and supports editing stored Steam parameters without silently resetting them.

 * Android entries: Remove the duplicate Hide entry details action from Compose cards. Hide/Reveal now toggles session visibility independently of tap-to-reveal preferences, without advancing HOTP or persisting normal visibility toggles. Previously concealed entries retain a Reveal path through the legacy privacy save guard.

 * Entry ordering: Replace visible Move up/Move down actions with press-and-hold dragging in the shared Android/desktop list, with a lifted-row preview and edge scrolling. Moves retain manual-order/session guards and wait for host adoption before the next saved step. iOS retains native list dragging and removes the redundant move menu buttons.

 * All-platform versioning: Embed AKST build timestamps in desktop and iOS builds and show them in desktop Help/About and iOS Settings/About. Use numeric native package versions; share one Gradle timestamp and pin timestamps for reproducibility comparisons.

 * Android: Replace the displayed app version with an AKST (fixed UTC−09:00) build timestamp shown in About (`VYYYY-MM-DD-HH-MM`) for every variant; derive the internal upgrade code from build-time minutes. Support SOURCE_DATE_EPOCH for repeatable builds.

 * Unlock screen: Submit passwords with Enter or the keyboard Done action, remove the redundant subtitle, and show matching filled buttons with password unlock first. Desktop security-key unlock is hidden unless the vault folder has a valid enrollment record.

 * Background editing groundwork: Add owned replacement candidates with save-before-adopt semantics, duplicate rejection, preserved list position/identity and stale-state protection. Editing forms remain synchronous pending integration.

 * Compose desktop: Manual and email creation now hand validated drafts to background persistence. Invalid/duplicate input stays in the form; accepted submissions pause other edits and require a fresh unlock after completion.

 * Background creation groundwork: Add owned-draft, save-before-adopt entry addition with duplicate rejection and save/reopen coverage. Creation forms remain synchronous pending host wiring.

 * Desktop cleanup: Retire the obsolete synchronous delete/counter/PIN dialog handler and move idle-deadline regression coverage onto background transactions, including committed, failed and throwing writes.

 * Compose desktop: Save mOTP PIN changes in the background before live adoption, with owned PIN-buffer cleanup and the same fresh-unlock session barrier as deletion/counter changes.

 * Compose desktop: HOTP counter confirmation now uses the background save-before-adopt transaction, with duplicate/overflow guards and fresh-unlock progress/results. Failed saves do not advance the live counter.

 * Background save recovery: Retain task ownership until UI completion returns so a throwing callback cannot strand the controller write gate after session lock/disposal. Add recovery and vault-reopen regression coverage.

 * Compose desktop: Entry deletion now saves on the background worker after closing other session forms. A progress/result screen requires a fresh unlock afterwards; lock/disposal cancels queued work and suppresses late results. Other save paths remain synchronous.

 * Background deletion groundwork: Detect in-place entry edits with ephemeral content fingerprints before adopting a saved candidate; clean up fingerprint buffers and retained references. Ordinary OTP refresh remains compatible.

 * Background persistence groundwork: Add a save-before-adopt deletion transaction with detached candidate preparation, failure retry, stale-list rejection and lock-on-abandonment. Compose dialog integration remains pending.

 * Desktop write coordination: Check pending persistence before window close, unlock submission/adoption, rekey and hardware enrollment; show a wait notice and discard blocked unlock results. Background UI save transactions are not yet enabled.

 * Background persistence groundwork: Production VaultController now gates save/create/open/hardware-key unlock/rekey through one controller-owned write lease and creates detached-save workers using that same gate. UI save migration remains pending.

 * Background persistence groundwork: Add a shared write lease to detached saves. Hold it through worker completion and UI adoption; prevent abandoned in-flight saves from releasing it early. Production save/rekey/unlock wiring is still pending.

 * Background persistence groundwork: Add an owned, detached worker-save component with secret cleanup and stale-result suppression. Not yet connected to production saves; window-level write serialization and transaction adoption remain required.

 * Documentation: Record the user-reported successful build/device check without inferring its platform or scope; consolidate current post-Swing status and distinguish historical migration notes from remaining work.

 * Desktop: Remove Swing UI, launcher, fallback packaging, table model and Swing-only tests. Retain shared engine, native integration and AWT artwork for Compose. Runtime/device/release validation remains pending; no in-tree Swing fallback remains.

 * Desktop cutover: Select Compose for default run/release packaging; retain explicit runSwing/packageSwingDesktop fallback. Stage native crypto libraries and shared icons for Compose distributions. Runtime/device/release validation and remaining feature gaps are still pending.

 * Migration validation: Add a manual-only Linux/Windows/macOS Compose Gradle build/test/distribution workflow and an evidence-based desktop cutover checklist. No launcher switch or device-validation claim.

 * Shared email details: Honor legacy POP/STARTTLS flags when modern transport fields are absent, retain modern-field precedence, and label unknown protocol values instead of implying IMAP.

 * Shared email details: Show sender name, address and primary status for every SMTP identity, including secondary senders, while continuing to mask credentials by default.

 * Compose desktop: Ignore unsaved field errors in SMTP identities marked for removal; Undo restores validation. Add disk round-trip coverage for identity removal, canceled drafts and expired authorization.

 * Compose desktop: Stage removal of additional non-primary SMTP identities, with Undo before Save and explicit credential-removal warnings. First/primary identities are protected by core validation.

 * Compose desktop: Edit incoming and SMTP authentication-type metadata with numeric validation and explicit warnings that credentials are preserved and no sign-in/token conversion occurs.

 * Compose desktop: Edit the email account display name independently of the vault label and SMTP sender names, retaining credentials and imported metadata.

 * Compose desktop: Edit sender display names and email addresses for existing SMTP identities alongside connection settings, preserving credentials, authentication modes, identity ordering and unknown imported fields.

 * Compose desktop security: Revalidate file-import decode ownership after lifetime callbacks; destroy expired results and dismiss abandoned busy dialogs without overwriting newer work.

 * Compose desktop security: Recheck lifetime after shared file-import confirmation saves, suppress expired success/retry notices, and reject request replacement during authority checks.

 * Compose desktop security: Recheck session lifetime after URI/migration import processing and persistence. Suppress expired completion messages, discard abandoned multipart batches, and preserve newer requests across reentrant guards.

 * Compose desktop security: Route delete, HOTP advance and mOTP PIN dialogs through a shared pre/post-save lifetime guard. Suppress expired/stale completion and preserve normal failure retries.

 * Compose desktop security: Check the live idle deadline before and after copy-related usage persistence. Suppress clipboard publication and stale UI notices after expiry or request replacement, while retaining completed disk writes.

 * Compose desktop: Export OpenPGP backups to up to eight recipient key files with a 16 MiB combined input bound, explicit any-recipient-can-decrypt warning, selection snapshotting and all-or-nothing read/encryption failure handling.

 * Compose desktop: Enroll/replace local FIDO2 PRF hardware unlock with explicit consent, lock-first detached-key ownership and a window-level unlock/exit interlock. Enrollment runs after prior hardware work and requires fresh unlock afterwards.

 * Compose desktop: Confirm and remove the local hardware-unlock record on a worker, including corrupt records. Report deletion failures rather than claiming success; explain password fallback and that physical-key credentials and external copies are unaffected.

 * Compose desktop: Unlock existing vaults with a previously enrolled FIDO2 PRF key over PC/SC. Share the password-unlock worker, clear per-attempt PINs, and dispose unadopted recovered keys/decrypted entries. Enrollment setup remains pending.

 * Desktop hardware security: Wipe both encoded and roundtrip-recovered vault-key buffers during FIDO enrollment, and recheck cancellation immediately before persisting an enrollment envelope.

 * Compose desktop: Copy compatible TOTP/HOTP seeds to a PC/SC OATH key with explicit export consent and touch required. Use detached worker-owned entries, exact-selection guards, PIN cleanup and cancellation; never remove the vault copy.

 * Compose desktop: Browse OATH accounts on a PC/SC security key and explicitly calculate a code, with HOTP counter-advance warning, masked per-operation OATH password, worker cancellation, expiry masking and stale-result guards. Hardware enrollment/unlock and copy-to-key remain pending.

 * Compose desktop security: Guard manual-order saves with the live idle deadline, including failed/throwing writes, and suppress filter/error updates after expiry locks the session.

 * Compose desktop: Show the startup data-directory path and managed filenames in Tools → Portable storage location, with relocation/override guidance. Read-only: no file moves, path execution or live vault switching.

 * Compose desktop security: Enforce the old idle deadline after failed or throwing layout/auto-lock preference writes. Recheck request identity after persistence and guard callbacks so stale completions cannot disable timers, apply layouts or clear newer dialogs.

 * Compose desktop: Edit incoming protocol and per-identity email connection hosts, ports, encryption and usernames from revealed details. Preserve credentials, authentication types, identities and provider metadata with guarded save/reopen coverage.

 * Compose desktop: Add vault password change with a window-level rekey interlock. Lock before worker execution, block unlock/dismissal/normal exit while running, discard returned session material, and require fresh unlock after the result.

 * Desktop migration groundwork: Add a lock-first asynchronous password-change owner. Validate confirmation, prevent duplicate submissions, and discard returned keys/entries before UI delivery. Compose password-change UI is not enabled yet.

 * Compose desktop: Export one stored password archive byte-for-byte after explicit plaintext confirmation. Bind selection to the exact live entry, use a safe fixed picker filename, refuse existing destinations, and wipe worker output buffers.

 * Compose desktop: Export one lossless browser-password CSV group at a time with exclusion counts and explicit plaintext confirmation. Use exclusive worker writes, dispose unselected snapshots, and suppress canceled/expired completion.

 * Desktop migration groundwork: Prepare detached browser-password CSV groups without canonical-header conversion or alias substitution. Preserve source-specific columns and blank cells; count excluded foreign credentials and archives. No Compose export action is enabled yet.

 * Compose desktop security: Recheck idle deadlines before and after synchronous entry add/edit saves, including failure paths. Suppress late dialog completion after lock or request replacement while retaining already-persisted changes.

 * Compose desktop: Change stored email passwords/tokens from revealed connection details. Preserve blank credentials, all SMTP identities, provider metadata and vault presentation settings; reject stale or concealed edit requests.

 * Compose desktop: Export all email accounts to FairEmail-compatible plaintext JSON after an explicit secrets warning. Preserve extra identities/provider metadata, ignore display filters, refuse existing files, and wipe worker-owned output buffers.

 * Compose desktop: Add email accounts from the manual entry dialog, with independent incoming/SMTP credentials, protocol/encryption settings, bounded fields and tags. Validate via shared FairEmail material and persist through the identity-bound creation transaction.

 * Compose desktop security: Immediately destroy unadopted unlock entries and keys when the locked screen closes, even if UI delivery is still queued. Guard reentrant close during busy-state completion.

 * Compose desktop: Preview and confirm portable preferences imports with bounded worker reads and single-write persistence. Refresh only imported sort/layout/timeout settings, preserving the old auto-lock deadline until the write completes.

 * Desktop preferences: Prepare an allowlisted import plan and apply the batch with one settings-file write instead of per-key writes. Publish cached settings only after persistence; the existing Swing import now uses this path ahead of the Compose import UI.

 * Compose desktop: Export allowlisted portable preferences on a worker without vault credentials or authentication material. Refuse existing destinations and reuse the restricted exclusive-file writer.

 * Compose desktop: Add explicit replace-all confirmation for OpenPGP restore while retaining merge as the default. Save before replacing live entries and preserve the original vault on failed writes.

 * Compose desktop: Export full OpenPGP backups to a selected recipient public-key file with explicit scope confirmation, worker encryption and exclusive destination creation. Wipe provider plaintext inputs after encryption. Native crypto/UI validation remains pending.

 * Compose desktop: Merge OpenPGP backups using a selected secret-key file, masked optional passphrase, bounded worker decoding and explicit confirmation. Bound and wipe decoded provider byte buffers in the shared codec. Native crypto/UI validation remains pending.

 * Compose desktop: Export SSH keys and password credentials to an encrypted LinSCP vault using a detached snapshot, worker encryption and exclusive file creation. Confirm scope and password; existing files are never overwritten.

 * Compose vault: Group import, encrypted-backup and settings actions in a scrollable Tools dialog instead of stacking them above the entry list. Keep Add entry directly accessible and omit unsupported tools.

 * Compose desktop: Import LinSCP encrypted vaults, backup bundles and session files with optional sessions.key selection, bounded worker decoding and explicit merge confirmation. Source/key files remain unchanged.

 * Compose desktop: Persist Default, Compact or Full card layout, apply only after successful save without resetting filters/reveal state, and include the setting in desktop portable preferences.

 * Compose desktop: View email connection and SMTP identity details with passwords masked by default and guarded explicit reveal. Also fix the missing Edit button for supported imported password layouts.

 * Compose desktop: Import FairEmail JSON, gzip and encrypted backups with masked password input, bounded worker decoding and explicit merge confirmation. Share cancellable file-import ownership with browser-password import.

 * Compose desktop: Import browser password files as individual credentials or preserved archives using bounded worker parsing, explicit confirmation and session-owned cleanup. The source plaintext file remains unchanged; final persistence is synchronous.

 * Compose desktop: Edit imported password URL, username and password with blank-preserves semantics, retained extra columns and live-session/reveal checks. Unsupported or conflicting column layouts remain excluded.

 * Compose desktop: Read QR image files through a native picker with bounded worker decoding and explicit import confirmation. Discard canceled/locked results and keep decoded payloads hidden; camera capture remains pending.

 * Compose desktop: Import pasted OTP URIs and multi-part Google Authenticator migration payloads through the shared coordinator, with masked drafts, explicit duplicate-issuer policy and session-bound batch cleanup. Image/camera QR import remains pending.

 * Compose entry editing: Explicit, undoable removal choices for stored mOTP PINs, SSH connection passwords and protected labels. Blank fields still preserve values; removal only applies on Save and resets after a failed submission.

 * Compose desktop: Restore password-encrypted backups with worker decoding and a separate merge/replace confirmation. Default to merge, discard canceled results, and save before changing live entries. Final persistence remains synchronous; native UI validation is pending.

 * Compose desktop: Export full password-encrypted backups through a native save picker and shared confirmation form. Encrypt a detached snapshot on a worker, refuse existing destinations, and cancel pending work on lock without adopting stale results. Restore and runtime validation remain pending.

 * Compose desktop: Add session-bound auto-lock settings with immediate live updates after successful persistence. Reject stale/expired requests and roll back the desktop settings cache after failed writes.

 * Compose desktop: Add persisted up/down ordering for unsorted, unfiltered rows. Bind moves to the original entry and neighbor so stale controls cannot reorder replacements; reject failures without changing live order.

 * Compose desktop: Run password unlock/create on a worker, disable duplicate attempts, clear the password field before handoff, and discard unadopted keys/entries after screen disposal. Other persistence workflows still need asynchronous integration.

 * Compose desktop: Copy live, revealed entries only after persisting usage, with explicit SSH-field selection and 30-second clipboard expiry. Reject stale targets, roll back usage after failed writes, and best-effort clear matching clipboard content on lock.

 * Compose desktop: Add searchable bundled-artwork selection to the shared add/edit form. Preview choices lazily and persist the draft selection only on successful Save; failed saves retain the original artwork.

 * Compose desktop: Edit revealed OTP, note and SSH entries with fixed types and identity-bound save requests. Blank secret fields retain existing values; edits preserve artwork, privacy, usage metadata and row identity. Real Compose validation and remaining desktop workflows are still pending.

 * Compose desktop: Add manual OTP, note and SSH-key creation through the shared form and EntryDraft validation. Persist before publication, reject stale/locked dialog submissions, and discard unadopted drafts. Existing-entry editing and shipping launcher cutover remain pending.

 * Compose desktop: Honor the saved inactivity timeout, reject activity after expiry, and clear the vault on close/disposal. Add a Swing-free event-thread scheduler with headless lifecycle/timer tests. Shipping desktop launcher remains Swing pending parity and runtime validation.

 * Android CI: Add manual-only Compose/artwork emulator validation to the existing workflow, covering F-Droid/API 28 and Play/API 36. Require passing results for all selected tests and retain diagnostic logs without publishing debug APKs.

 * Android tests: Add real Compose-host device tests for frame/action replacement, terminal clearing, concealed text, localized period labels and artwork loading. These are type-checked in the sandbox; device execution remains required.

 * Compose: Restore non-default OTP period labels, including mOTP’s actual ten-second step. Android uses its existing localized period string and strips the label from concealed frames.

 * Android: Remove the unused RecyclerView card renderer and drag helpers from production sources; retain them only as androidTest regression fixtures. Scope the explicit RecyclerView dependency to tests and compile sandbox production independently of those fixtures.

 * Compose: Render bundled issuer artwork on Android and desktop, reusing their existing loaders. Keep letter-tile fallback and privacy gating, fit images without cropping, and cache Android assets with a bounded LRU rather than reloading every tick.

 * Android Compose: Apply label/thumbnail sizes, ten-line multiline labels and marquee scrolling. Full stacks the code below identity; Compact reduces padding. Use one appearance mapping for frames and views, and show complete secure notes. Real layout/device validation remains pending.

 * Android Compose: Honor token group size, Hide issuer, previous-code and individual-countdown preferences. Reuse the existing right-aligned grouping rule from shared core; keep custom-step countdowns and masked-token behavior.

 * Android: Switch MainActivity’s list display to the shared Compose cards over AndroidVaultController. Retain the existing toolbar, tabs, tag drawer and action dialogs; manual ordering uses up/down controls rather than dragging. Legacy renderer retirement, display-preference parity and real Android build/device validation remain pending.

 * Android: Bridge the extracted controller to shared vault frames with generation- and identity-checked card commands. Preserve asynchronous search publication and existing Android action handlers; Activity display cutover remains pending.

 * Android: Extract vault/session/search/action ownership into AndroidVaultController. The Activity uses the controller for vault operations; RecyclerView remains a temporary renderer until the Compose cutover.

 * Compose desktop: Resample wall time on every token tick rather than extrapolating from unlock time, so clock corrections reach OTPs and countdowns on the next refresh.

 * Desktop: Share Swing and Compose HOTP/deletion persistence handlers. Roll back Swing counters on failed saves, and bind deletion confirmation to the selected entry rather than a row that may change while the dialog is open.

 * Compose Android seam: Make clearing the view terminal for its session. Reject late frames and retained actions after clear, and share callback liveness guarding with the desktop presenter. A new unlock requires a new view.

 * Compose Android seam: Extend AbstractComposeView rather than the final ComposeView class. Correct the sandbox stub so it rejects the unsupported inheritance; Android cutover remains pending.

 * Compose: Make shared presenter locking terminal. Retained callbacks cannot copy tokens, change selections or request dialogs after lock; closed dialog sessions reject late requests.

 * Compose: Consolidate PIN, counter and deletion dialogs into a shared lifecycle model and renderer. Ignore callbacks from dismissed or replaced requests, and keep dialog wording localizable outside the desktop host.

 * Compose desktop: Add confirmed deletion using the shared entry dialog. Save the remaining vault before discarding an entry, retain it on write failure, and preserve the current filters after deletion.

 * Compose desktop: Add masked mOTP PIN entry through a shared Compose dialog. Save by stable entry id, restore the previous PIN on write failure, and discard pending dialog state on lock. Android dialog migration remains pending.

 * Desktop: Give the vault one selection value instead of four fields and a second copy of the filter rules. `DesktopVaultState` kept `query`, `selectedTags`, `includeUntagged` and `tagMode` separately and re-ran the search-then-tag composition itself — a duplicate of what `:ui-model`'s `VaultProjection` now owns, and the copy whose semantics differ from Android's (here a search and a tag choice narrow together). It now holds a single `VaultFilter(combination = SEARCH_AND_TAGS)` and applies it through the projection, so the `apply*` methods only replace a field and every refresh runs the one shared implementation; `lock()` clears the selection by replacing it with a fresh filter. The public API is unchanged, but the presentation is no longer a place to mutate behind the state's back: the main window's restore path used to call `presentation.setCategory`/`setSortMode` directly (the next refresh would have reset the user's tab), and the three tests that did the same now call `applyCategory`/`applySortMode`. A new test pins the combination, that a refresh keeps the selection, and that locking forgets tab and filters; `scripts/tests/test_shared_client_logic.py` now asserts the tag rule lives in the projection and that the state holds no `EntryTagFilter` of its own. Gates: `compile-desktop.sh` 192 tests (180 passed, 12 skipped), python guards 496 OK.

 * Desktop: Make the Swing cards paint the shared row model instead of re-deriving it. What a vault row shows — the code, its grouping, whether the step is running out, the tags, the thumbnail, the accessibility line — is now built by `VaultCards.of(entry, nowMillis, revealed)` in `:ui-model` (`VaultProjection` delegates to it), and `EntryCards` only draws the result, so the Compose screen and the Swing window cannot answer the same question differently. The extraction removed the desktop's private `EXPIRING_SECONDS` and its own `step - now % step` arithmetic (the clock is now passed in, `CardClock.nowMillis`, so a test pins the second), and it surfaced two real drifts: the desktop printed `123456` where the phone prints `123 456`, and it printed the mOTP placeholder constant `PINREQ` as if it were a code (now `PIN required`, the shared wording). `EntryTableModel` still owns row selection, sorting and the redacted placeholder text for stored passwords, keys and mail accounts, and `EntryCards` still owns the drawing, the kind label, the hidden label and the wrapped note geometry — those are host chrome, not derivation, and the plan records them as stage-3b residue rather than stage-4 blockers. Behaviour tests changed with it: two assertions that compared a rendered code against `getCurrentOTP()` now compare against `TokenDisplay.group(...)`, so grouping is asserted rather than incidental, and a new `VaultCardsTest` (9 tests, 49 in the frame layer) covers the one-row path the table takes, which no frame-level test did before.

 * UI: Make the shared frame layer a module of its own, and stop the desktop client keeping a second copy of its labels. The pure part of the Compose UI — card/state model, token formatting, filter transitions, strings — moved from `:ui` into `:ui-model`, a Kotlin Multiplatform module with **no Compose dependency**: `scripts/kotlin-sandbox/compile-ui.sh` compiles it with no Compose artifact on the classpath at all, so the boundary that used to be a Python source check is now enforced by the compiler, and a non-Compose host can share the model. The Swing client takes its tab and sort wording from that table (`VaultStrings.English.categoryTitle`/`sortTitle`) instead of `MainScreen`'s own `categoryTitle()`/`SortChoice.toString()`, which are gone; `desktop/build.gradle` depends on `:ui-model` and still on nothing that reaches Compose, and `compile-desktop.sh` compiles the module in its phase 1 to keep proving it. The shared English defaults are now the Android resources' own words — `OTP`, `SSH Keys` (`tab_*`) and `Unsorted`/`Issuer`/`Label`/`Last used`/`Most used` (`menu_sort_*`) — with `scripts/tests/test_compose_ui_module.py` parsing `strings_main.xml` and failing on any drift, so the Compose screen, the Swing window and the phone cannot spell one tab three ways; `test_desktop_email_support.py` now follows the label mapping to its new home while still requiring all five categories. The split also surfaced a real cross-module compile error (Compose could not smart-cast `VaultCardState.token` from another module) that a single-module build would have hidden until Gradle. Still not device-verified and still not deleted: the RecyclerView list and the Swing screen remain the shipping UIs, and the remaining Swing adoption (rows rendering from `VaultCardState`) is stage 3b in the Compose UI plan.

 * UI: Give the shared Compose UI its Android seam and one implementation of the filter rules. The new `ui/src/androidMain` `VaultComposeView` is the `ComposeView` the Android Activity will render through: composition is created once, `render(frame)` publishes each `VaultUiState` from the session the host already owns, `clear()` empties it on lock, and the view holds no session, key, storage or settings reference of its own. The tag-tap rules moved out of both hosts into pure `VaultFilter` transitions — `withQuery`, `withCategory`, `withSortMode`, `withTagToggled`, `withUntaggedToggled`, `clearedFilters` — so `OR`/`AND` accumulate, `SINGLE` replaces the selection, a second tap on the only `SINGLE` chip clears it, the untagged pseudo chip stays a separate switch, and *Clear* drops the narrowing without resetting the user's tab or order; the desktop preview host now calls those helpers instead of its own copy. `scripts/kotlin-sandbox/compile-ui.sh` gained a fifth phase that type-checks `androidMain` against the app's human-written Android stubs and a Compose platform stub, and `scripts/tests/test_compose_ui_module.py` pins the seam's shape (render/clear, composition strategy, no session types, no widget of its own) and the filter tests. Still not deleted and still not device-verified: the RecyclerView list, `EntryViewHolder` and the Swing window remain the shipping UIs, and the `AndroidVaultStrings` resource mapping is stage 2 work — see the Compose UI plan.

 * UI: Start the unified Compose Multiplatform UI, so the vault screen stops existing twice. The new `:ui` module holds one implementation of the Dark Forest design tokens, the vault list (kind tabs, search, tag chips, issuer tiles, codes with grouping and a countdown ring, per-row reveal/copy/counter actions, empty and filtered-empty states), the password unlock screen and the frame projection that feed them; `:desktop-compose` runs it over the existing headless desktop engine as a preview client (`./gradlew :desktop-compose:run`) with unlock, copy, reveal, HOTP advance, search/tag/sort and lock. Nothing is deleted yet and nothing is claimed as device-verified: the Android View list and the Swing window remain the shipping UIs, and no Compose artifact could be resolved in the environment that produced this change, so the Gradle build and every on-device layout/accessibility check are still outstanding — the staged cutover, its deletion targets and its exit criteria are in the Compose UI plan. The behaviour that used to be re-derived per client now lives in a Compose-free projection (`TokenDisplay`, `VaultCardState`, `VaultProjection`) and is covered by 31 host-JVM tests: code grouping for 6/7/8-digit and Steam/mOTP alphabets, second-boundary countdown arithmetic including a backwards clock, the 8-second expiry window, HOTP counters without a countdown, mOTP's PIN prompt, codes masked until revealed, revealed content gated per stable list id, tab/tag counts, the three different empty messages, and the deliberate filter difference — Android's search overriding the tag filter versus the desktop's search-and-tags — carried as `VaultFilterCombination`. Secrets stay out of diagnostics (`VaultCardState`/`VaultUiState` redact `toString`), and the unlock field deliberately avoids `rememberSaveable`. Boundaries are enforced rather than documented: `scripts/tests/test_compose_ui_module.py` rejects any android/androidx/Swing/storage/crypto import in `commonMain`, any host-package import, any Compose import in the projection layer, any wall-clock read or `expect` declaration, any Compose import in the Swing `:desktop` module, any dynamic Compose version, and a Compose compiler that does not match Kotlin 2.4.21; `scripts/kotlin-sandbox/compile-ui.sh` compiles `:core`, then `commonMain` against hand-written Compose stubs (which the module's README describes as compile-only, not a runtime), then runs the projection tests.

 * iOS: Ship an app icon, and prove what is inside the `.ipa` instead of asking anyone to trust its size. The 2.5 MB artifact read as an incomplete build; it was the right size for one arm64 Release slice with no embedded frameworks (iOS carries the Swift runtime, where the desktop zip embeds a JVM) and no bundled images or fonts — but it genuinely **had no app icon**: the target compiled no asset catalog at all, so iOS drew the blank placeholder while Android and the desktop shipped the shared mark. `App/Resources/Assets.xcassets` now declares a single 1024×1024 icon that `scripts/ios/generate-app-icon.py` resamples from the 1254×1254 PNG embedded in `assets/logo_legacy.svg` — generated at build time like the macOS `.icns`, never committed — and the target sets `ASSETCATALOG_COMPILER_APPICON_NAME`. The packaging step also runs `scripts/ios/report-ipa-contents.py` on the archive it is about to upload and publishes one **iOS bundle** annotation (compressed/installed size, file count, executable architecture and size, the Rust OpenPGP share of the linked image read from the new `LD_GENERATE_MAP_FILE=YES` link map, the compiled icon, bundle id and minimum OS), so the contents are answerable from the run page without a Mac or a download. It **fails the build** on the two ways this app can be silently incomplete: no compiled icon, and an OpenPGP port compiled out — `ios/Package.swift` drops `OFFLINEOTP_OPENPGP_NATIVE` when the XCFramework is missing, and that app still builds green with the cryptography disabled. `scripts/tests/test_ios_bundle_report.py` drives the checker against synthetic bundles (complete, icon-less, Rust-less, Intel/fat, simulator, stray files) so the gate is known to catch what it claims to.

 * CI: Publish only the iOS `.ipa`, and stop reporting Rust errors that were not errors. The iOS job uploaded four artifacts — the unsigned device `.ipa`, a simulator `.app` bundle, a source archive of the kit, and a build log — beside a `SHA256SUMS.txt`, none of which anyone needed: the `.ipa` is the deliverable. `ios.yml` now uploads exactly one artifact containing only `OfflineOTP-ios-unsigned.ipa`; the simulator build step, the kit-source packaging and the checksum manifest are gone, and the `.ipa` is unpacked and checked in the job (arm64 `IOS` Mach-O, `DTPlatformName = iphoneos`) instead of shipping a sidecar file. The green run also carried **ten `error` annotations on the Rust job that had passed**: `cargo --verbose` echoes `Running ... rustc ... --error-format=json ...` for every crate, and the diagnostics step grepped for the bare word `error`, so command lines were reported as failures (truncated at 221 characters, which hid the very flag that caused the match), while `grep ... | head -20` made grep itself die with *write error: Broken pipe*. Cargo now runs without `--verbose` and with `CARGO_TERM_COLOR=never`; both diagnostics steps run only `if: ${{ !success() }}`, match real diagnostics (`^error:`, `^error[E0308]:`, `^test result: FAILED`), and collect matches before limiting them rather than piping into `head`. A behavioral guard at the time extracted the workflow's own pattern and rejected verbose `rustc` lines while requiring real diagnostics.

 * CI: Un-break the iOS app target's SwiftUI type-check timeout. `EntryListView.body` was one expression carrying the tab/search/tag column, the toolbar, nine sheets, the archive exporter and the delete alert, and Xcode 16.4 stopped with *the compiler is unable to type-check this expression in reasonable time* at `var body: some View` (simulator build, exit 65). The screen is now composed from separately type-checked members — `baseScreen`, `tooledScreen`, `editorSheets`, `credentialSheets`, `presentedSheets`, `vaultScreen`, a `@ToolbarContentBuilder` toolbar, and small sheet/export/alert helpers — with the same modifier order and behaviour. `scripts/tests/test_ios_app.py` pins the thin `body` and the split so the monolithic expression cannot return.

 * Security: Triage the FairEmail backup `java/weak-cryptographic-algorithm` finding without breaking upstream compatibility. FairEmail's current password-protected writer still emits headerless v0 AES-CBC/PKCS5Padding, so the legacy reader is kept read-only and isolated behind a local CodeQL compatibility exception; v1 imports remain AES-GCM. Added an independent v0 known-answer fixture, v1 wrong-password/tamper/framing rejection tests, and documented the residual unauthenticated-v0 risk and retirement condition.

 * CI: Un-break the Android OpenPGP jniLibs build. `build-android-jnilibs.sh` invoked `cargo ndk … build --manifest-path rust/Cargo.toml` from the repository root, but cargo-ndk (4.1.2) loads the manifest with `cargo metadata` **in the current directory** before it parses anything else: it only honours its own `--manifest-path`, which has to precede the cargo subcommand, so the trailing one was passed straight through to `cargo build` after metadata had already failed. The step died with *Failed to load Cargo.toml in current directory* / *could not find `Cargo.toml` in … or any parent directory* before a single line of Rust was compiled. The script now runs `cargo ndk` inside `rust/`, where the workspace manifest is the default and the target directory is `rust/target` — the same paths the other workflows build — and writes through an absolute `-o "$ROOT/app/src/main/jniLibs"`, with the staged-cdylib check pointed at the same variable. The Rust/OpenPGP build guard then failed if a `--manifest-path` reappeared in executable lines or the Rust working directory and absolute output path were removed.

 * CI: Un-break the iOS build's overlapping access. `EmailCredentials.aesCbcDecrypt` passed `out.count` as `CCCrypt`'s output capacity from *inside* `out.withUnsafeMutableBytes { outBuf in … }`, so the closure read `out` while `out` was mutably borrowed: Swift refuses that with *overlapping accesses to 'out', but modification requires exclusive access* and the whole `OfflineOTPKit` module stops compiling — the one error repeated for every file still in the batch, which is why the log looked like eleven failures. The capacity now comes from `outBuf.count`, the same number, and `scripts/tests/test_ios_package.py` walks every `withUnsafeMutableBytes`/`withUnsafeMutableBufferPointer` closure in the kit and the app sources and fails if it reaches back for the borrowed array's own `count`, `capacity`, `indices`, `startIndex`, `endIndex`, `isEmpty` or `underestimatedCount`; restoring the old line reproduces the compiler's message.

 * Settings: Export and import your preferences as a portable JSON file, on all three clients. A new device meant re-ticking twenty settings by hand (#648), and the gap was a format decision rather than missing plumbing. **Export preferences…** writes `offlineotp.preferences` version 1 — `{"format","version","platform","includesSecrets","settings","skipped"}` — bounded at 512 KiB, 512 keys, 64 KiB per string and 256 values per set, typed as boolean / integer / string / string set / secret / device-bound. It is re-importable, not inspection-only, and it may carry the **backup password** — the only portable secret — but only when the user asks for it: the Android export asks *with / without* and the file records `includesSecrets`. Everything device-bound stays on the device and is **not even named** in the file (the wrapped backup password, the vault salt and KDF parameters, OpenPGP key-file grants, the hardware-unlock envelope), because a salt in a shared file is an offline guessing target. A document belongs to one client: the three apps' key sets do not correspond (Android `pref_*`, desktop `ui_sort_mode`/`ui_inactivity_lock_seconds`), so a mismatch throws `WrongPlatformException` **before any write** and Android and desktop say which client the file came from — silently applying the one or two colliding names would be worse than refusing. Android imports through a no-write probe port first, so a document that would fail halfway is rejected with the vault untouched, and re-wraps a restored backup password through the Keystore (`Settings.setBackupPassword`) instead of ever storing it as plaintext; the serialised bytes are zeroed on cancel, after the write, and on lock. Desktop puts both behind **Tools**; iOS gains a **Preferences** section and re-reads the auto-lock delay after an import. `:core` `PreferencesExport` (13 tests) is the single format; `AndroidPreferencesPort`, `DesktopPreferencesPort` and OfflineOTPKit's `PreferencesExport.swift` are the three adapters.

 * iOS: Move the CSV table writer to the type its callers name. `PasswordCsvExport.exportCsv` called `EmailMaterial.exportCsv(columns:rows:)`, but the RFC 4180 writer is referenced as `ThunderbirdCsv.exportCsv(columns:rows:)` from the Thunderbird export and **no such member existed on either type** — the iOS build failed with *type 'EmailMaterial' has no member 'exportCsv'*, which is the error that surfaces first while the rest of the module is unresolved. The writer now lives on `ThunderbirdCsv`, next to the parser it shares escape rules with, and both the Thunderbird export and the browser-CSV exporter call it. A new guard in `scripts/tests/test_ios_package.py` parses the Swift and asserts that every `Type.member(...)` call resolves to a member (or nested type, or enum case) that type declares — string and comment literals are blanked first, `extension` bodies count, and reintroducing the bug reproduces the compiler's message.

 * CI: Un-break both red platform builds. **iOS** failed in `Argon2id.loadLe64`: an eight-term `|` chain of `UInt64(x) << literal` makes the type checker enumerate a literal type for every operand, and the compiler gives up with *unable to type-check this expression in reasonable time* rather than building the module. The reads are now a loop over the eight bytes — bit-identical, verified against the old expression — and the deprecated `assign(repeating:count:)` calls are `update(repeating:count:)`. **Android** failed in "Build Android OpenPGP jniLibs": `cargo ndk` cross-compiles with the toolchain rustup already has and does **not** install `std` for the Android ABIs, and unlike the iOS script the Android script never ran `rustup target add` — so a clean runner fails with `can't find crate for \`std\``. The script now installs its three targets, resolves the NDK from `ANDROID_NDK_HOME`, `ANDROID_NDK_ROOT` or the newest `$ANDROID_HOME/ndk/*` instead of trusting one hard-coded path, prints the paths it tried, and checks each staged cdylib. The workflow no longer relies on a bare `test -d` as its only diagnostic, and resolves the NDK from the runtime environment — a step-level `env:` cannot read `env.ANDROID_HOME` set by the setup step, so a pinned `${{ env.ANDROID_HOME }}/ndk/...` silently became `/ndk/...`. The script reports a missing NDK and a missing cdylib as `::error` annotations, so a failure is readable without downloading the log. Both regressions are pinned by `scripts/tests` (`test_ios_package`, `test_openpgp_rust_crate`).

 * iOS: Fix the settings store so the kit compiles. `KeyValueSettings` declared `setString`/`setInteger` but both `PasswordVault.changePassword`'s rollback and `VaultStore.setInactivityLockSeconds(0)` call `remove(_:)`, which existed nowhere — a missing protocol requirement that fails the whole module. `remove` is now declared (defaulted to a no-op so an adapter that cannot delete keeps compiling) and `PropertyListSettings` implements it, deleting the key and persisting. `VaultStore` also gains `reloadInactivityLock()`, so a preferences import that replaces the stored delay is reflected by the picker above it instead of leaving the old value on screen.

 * Docs: Record the remaining decisions instead of leaving them as silent gaps. Paper backups (#178) are **declined** — the encrypted vault file is already the offline copy, per-entry QR sheets are a factor anyone who finds them can use, and a printable recovery format needs print/scan validation that cannot happen here — and automatic OpenPGP backups (#531) have their prompt question **answered**: when built they run silently from the saved recipients and key file, mirroring password auto-backups, with the existing retention rule pruning `.json.gpg` snapshots. the issue-triage record, the feature audit (new preferences-export section) and `README.md` (a *Moving your preferences* section) say so.

 * Backups: Prune old automatic backups — **Keep automatic backups** (Settings, default *Keep all*). Every automatic export wrote a new `otp_accounts_<uuid>.json.aes` and left the previous ones behind, so the folder grew by one file per password save forever (#925/#531). The choice keeps the newest 5, 10, 20 or 50 snapshots and deletes older ones **after** a successful automatic export, so the fresh document is always part of the kept set and a failed export can never be the reason an older copy disappears. The policy is Android-free and unit-tested (`:core` `BackupRetention`: only names this app generates for an automatic export are candidates, a dated manual export and `otp_accounts.json.aes` never are, an unknown `lastModified` counts as newest, ties order by name); the app applies it through `AutomaticBackupPruner`, which deletes nothing when the tree or its listing cannot be read, counts each provider refusal instead of retrying or reporting success, and is best-effort throughout so housekeeping cannot fail a backup. Only `Mode.USER` exports are exempt from pruning on Android: `EncryptedBackupTask.isAutomatic()` covers the settings-driven and broadcast retries that created the files. Default `0` keeps every existing vault's current behaviour.

 * Passwords: Edit and re-export browser-imported passwords. Individual imports kept every source column but nothing could write them back out, so changing a password meant deleting the entry and re-importing the whole file. **Edit password…** changes the URL, username and password — the three columns every browser shares — and leaves notes, GUIDs, timestamps and Safari OTPAuth untouched; **Export as `<browser>` CSV…** writes an entry (or, on Android, all of them through **+ → Export passwords…**, on desktop **Tools → Export passwords as browser CSV…**) in the dialect it came from, keeping its own header and column order. `:core` `PasswordCsvExport` decides this from the stored columns alone: a Chrome import stays a Chrome CSV after an edit, mixed selections fall back to the dialect's canonical header and write absent columns empty, and a column set no browser writes — a LinSCP session, a legacy Thunderbird row — is **refused** rather than exported with its columns dropped. Blank passwords are refused, and the edit forms start with the password box empty so opening one never reveals a stored secret. Mirrored on all three clients: `OfflineOTPKit/PasswordCsvExport.swift` with the same rules, an Android `PasswordEntryEditDialog` plus menu items, desktop `PasswordImportDialogs.edit`/`exportCsv` behind the row menu, and an iOS `PasswordEditSheet` plus a per-entry export action that writes in place through `VaultStore.update(at:with:)`.

 * Android: The removal prompt no longer erases the entry's name when its label is blank. `EntriesCardAdapter.removeItem` passed `entry.getLabel()` to `dialog_msg_confirm_delete`, so a scanned account — whose identity is its issuer — asked *Are you sure you want to remove the account ""?*. The dialog now uses the shared `Entry.privacyTitle()` rule (the label, else the issuer) that the desktop's `removalConfirmationMessage` and iOS's `VaultStore.displayName` already applied, so all three clients name the same entry the same way.

 * iOS: Show the per-tag entry counts the store already computed. `VaultStore.tagCounts(for:)` existed but only fed the ordering of `tags(for:)`, so the tag chips read `work` where Android's drawer rows and the desktop filter panel read `work (3)`. The chip title is now built from those counts through one helper, which keeps a tag with no count yet at its bare name — exactly `TagsAdapter`'s rule on Android. `scripts/tests/test_incomplete_feature_completion.py` pins the chip text and the count-once-per-entry rule.

 * Android: Make the biometric wording translatable, and remove the dead resources. Every sentence the biometric screens show was a hard-coded `BiometricWording` constant, while `biometric_prompt_title`, `biometric_prompt_subtitle` and `settings_toast_biometric_stale` sat unused in `res/values`. The wording now resolves through `BiometricWording.localized(context, text)` with the constants as the no-`Context` fallback, the unlock prompt uses its own title again (it had been showing the settings switch's title), and the sentences that had no resource at all — wrong password, cancelled, locked out, and the *Enter the vault password to turn this on* prompt — are added to `strings_settings.xml`. `AuthenticateActivity` also lost a `when` whose `else` branch reported a stale shortcut for every unnamed failure: a failed biometric error now reads as the stale sentence once and the button stays for a retry on cancel or lockout. The settings description keeps the second-account sentence the code claimed, and the `settings_key_cat_security`/`settings_toast_storage_not_accessible` leftovers are removed.

 * Android: Complete the in-app OpenPGP engine — the rpgp adapter, JNA bindings and CI-built per-ABI `jniLibs` shipped with **no production caller**, so the backup screen could only ever reach an external OpenKeychain provider. **Settings → OpenPGP engine** now chooses `Separate OpenPGP app` (still the default, so existing installs keep their provider and their old files) or `In this app (key files)`, with **Recipient key files** and **Secret key file** picked through the Storage Access Framework (read-only persisted grants, bounded `content:` URIs only — a raw path is never read). Export seals the vault document through the shared `OpenPgpBackupCodec` in `OpenPgpKeyFileBackupTask`, which owns and destroys a validated entry snapshot like `EncryptedBackupTask`; restore asks whether the secret key is passphrase-protected (an unprotected key is an explicit answer, not a forced empty password) and `OpenPgpKeyFileRestoreTask` clears the passphrase `CharArray` and zeroes the key bytes on every exit path, storing neither. Both buttons are gated by `OpenPgpKeyFilePolicy.availability` with a specific reason — engine missing, no recipients, no secret key — matching the provider mode's disabled-buttons-plus-warning behaviour, and the native library is probed once rather than per redraw. Both modes emit standard OpenPGP messages, so a backup written in one restores in the other.

 * Desktop: Make the vault's at-rest storage owner-only, matching what Android gets from the platform. `DesktopStorage.open` used plain `mkdirs()` and both atomic writers used `FileOutputStream`, so under the usual `022` umask a portable install left a `0755` data directory holding `0644` `secrets.dat`, `secrets.dat.bck`, `vault.properties` and `hardware-unlock.b64` — readable by every local account, which hands an attacker an offline password-guessing target and leaks the KDF parameters. The new `PrivateFiles` creates the directory `0700` and staging files `0600` **before the first byte is written**, restricts the promoted target (a non-atomic move can keep the destination's older mode), and tightens the directory and known files on open so an older install is repaired. Tightening only ever *removes* access: a directory the user made read-only stays read-only and the vault reports it cannot write, rather than chmod-ing past that decision or a read-only mount. On non-POSIX file systems the JDK owner-only flags are the closest equivalent and do not rewrite an inherited ACL, so the inherited permissions remain the real boundary there.

 * Desktop: Retire the dead `RsaKeyWrapPort` and the core `KeyWrapPort` interface. They were complete, tested and guard-pinned but never constructed. The port wraps the **vault** key (Android's `otp.key`), so wiring it would have meant quick unlock via a software RSA key stored beside the vault — any process running as the user could read both and unlock without the password, strictly weaker than Android's hardware KeyStore. The useful part (owner-only writes) is promoted into shared storage instead, and a guard now asserts the port does not return.

 * iOS: Gate the OpenPGP buttons on real availability. `RustOpenPgpPort.isBackendAvailable` and `OpenPgpAvailability` had no callers while `BackupView` always enabled both buttons, so a build without the XCFramework let the user pick files and only then fail. `OpenPgpPort` gains `isAvailable` (defaulted so injected in-process ports keep working), `VaultStore` exposes `openPgpAvailability`, and both buttons are disabled with an explanatory footer when the engine is absent — parity with Android.

 * Docs: Add the feature audit — backup retention, browser-password editing/re-export and preferences export (#648) were closed; paper backups (#178) are declined, automatic OpenPGP backups (#531) have their prompt decision recorded, and Nitrokey native OTP (#921) needs hardware this environment does not have — each with the concrete reason rather than a stub.

 * Docs: Correct a stale parity claim — the desktop does have multi-tag filtering (`TagDialog.promptFilter`, an `OR`/`AND`/`SINGLE` multi-select panel wired through `MainWindow` to `DesktopVaultState.applyTagFilter`); what remains Android-only is the search-includes-tag preference. Add the scaffold audit recording the three scaffolds, the at-rest fix, and the CI-only verification limits.

 * Refactor: Migrate all Kotlin/Java packages, directory trees (`com/fairuniversal/offlineotp`), Android `namespace`, desktop `mainClass`, manifest intent/broadcast actions, iOS Keychain service name, and sandbox/test scripts to `com.fairuniversal.offlineotp`.

 * CI: Remove Android debug build — the `build` job in `.github/workflows/android.yml` that produced `OfflineOTP-android-debug` is deleted; the workflow now only runs `signing-preflight`/`sign-release` on `master` with secrets. No debug artifact is uploaded — use `./gradlew :app:assembleFdroidDebug` locally. `scripts/tests/test_no_github_automation.py`, `README.md`, the release-signing guide and `scripts/packaging/README.md` are updated accordingly.

 * CI: Remove GitHub Deployments — the Android workflow no longer creates `android-release` deployments; release APKs are downloaded from **Actions → Android build → Artifacts** (`OfflineOTP-android-release`). Secrets are repository secrets, not environment secrets (see the release-signing guide). Existing deployments remain in the UI until deleted manually.

 * iOS: Fix mOTP tokens — `TokenCalculator.motp` was changed to SHA-256 by the CodeQL autofix for `swift/weak-sensitive-data-hashing`; mOTP is defined as `MD5(step + seed + PIN)` and SHA-256 broke every mOTP code (`693ae2` → `dc1b3a`, `0ebf99` → `44242f`, `20bba6` → `9a7dbb` in `token-vectors.json`). Restored `Insecure.MD5` with CodeQL suppressions (`codeql`/`lgtm`) and a spec comment; the Kotlin `TokenCalculator.MOTP` (MD5) is the reference. `TokenVectorTests` and `EntryDraftTests` now pass.

 * Android: Move to new application ID `com.fairuniversal.offlineotp` (`com.fairuniversal.offlineotp.dev` for debug) so the app installs **alongside** the upstream andOTP app instead of being detected as its update. Release verification checks `aapt2 dump badging` for the new ID and `testOnly`, and the release-signing guide/`README.md` are updated. Existing installs under the previous application ID must be backed up → uninstalled → restored to move to `com.fairuniversal.offlineotp`.

 * OTP cards: Hide the **Type** (TOTP/HOTP/Steam/mOTP) on the desktop card when revealed — it is shown only while editing — and add an editable **Hidden label** that behaves like **Label** but is only shown when the entry is revealed (hidden otherwise). Stored as `hidden_label` in the vault JSON, in the field order after `tags`, preserved through save/restore/QR, searchable via **Label**, and covered on desktop (`EntryCards` title + `EntryDialog` row), Android (`dialog_manual_entry` row + `component_card_*` italic line + `EntryViewHolder`, `EntryList` search) and iOS (`Entry.hiddenLabel`, `canonicalFieldOrder`, `EntryDraft`, `EntryListProjection`).

 * About: Show the required attribution on a user-visible screen on both clients — `Copyright (c) 2026 unsubstantiation — http://fairuniversal.com and https://github.com/unsubstantiation/OfflineOTP/releases` in the header card (`strings_about.xml:about_copyright`), with tappable **Website** (`http://fairuniversal.com`) and **Releases** (`https://github.com/unsubstantiation/OfflineOTP/releases`) rows on Android (`fragment_about.xml` + `BaseAboutFragment.WEBSITE_URI/RELEASES_URI`, tinted icons) and desktop (`Help → About OfflineOTP` via `AboutDialog` with `Desktop.browse` + clipboard fallback). Documented in README **Credits and license**.

 * Thunderbird: Import and export Thunderbird email login credentials as a Thunderbird-compatible CSV (Firefox/Thunderbird **Export Logins** format: `url`/`hostname`, `username`, `password` plus `httpRealm`, `formActionOrigin`, `guid` and timestamps, or the legacy `hostname` alias). On Android **+ → Import/Export Thunderbird credentials**, on desktop **Tools/Add entry → Import/Export Thunderbird credentials…**; Thunderbird and FairEmail now share the same **Emails** vault type (`EmailMaterial.Account` → `ENTRY_EMAIL`): Thunderbird CSV rows are grouped by username into one account per address (incoming `imap`/`pop` + per-identity `smtp` rows, `mailbox://` handled, default ports/encryption, 8 MiB/MAX_ENTRIES bounds), stored as `EMAIL` entries indistinguishable from FairEmail imports, and either source can be exported via `EmailMaterial.exportBackup` (FairEmail JSON) or `EmailMaterial.exportThunderbirdCsv` / `ThunderbirdImport.exportCsv` (Thunderbird CSV) — legacy PASSWORD-stored Thunderbird vaults remain exportable via the compatibility path. Core adds `ThunderbirdCsv`/`ThunderbirdImport` (now `EmailMaterial` interchange) with headless unit tests, the Fab menu gains the two thunderbird actions, and the desktop shell adds `ThunderbirdDialogs` with selection and warning dialogs.

 * Backups: Remove plain-text backup import/export — the **Restore plain-text backup…** button, `PlainTextBackupDecoder`, `PlainTextRestoreTask`, the desktop `restorePlainText` path, and the iOS `PlainTextBackupDecoder`/`restore(plainText:)` are deleted, the layout `buttonRestorePlainText` and strings `backup_button_restore_plaintext`/`backup_plaintext_warning_*`/`backup_toast_plaintext_invalid` are removed, `Constants.INTENT_BACKUP_OPEN_DOCUMENT_PLAIN` is deleted, and `BackupRestoreDeviceTest`/`EntryEditorAndBackupTest` no longer exercise plain-text. Rename the password-encrypted backup type from **Encrypted** to **Full Encrypted Backup** in `strings_backup.xml` (`backup_list_type_names`, `backup_label_crypt`), the desktop `BackupDialogs`/`MainWindow` menus/dialogs, and the translated `strings_backup.xml` files.

 * Desktop: Remove the persistent **New vault** / **Open vault** header buttons and **Vault** menu to match Android — the desktop shell now auto-prompts like the phone: first launch shows the **Create a new vault** password dialog, later launches auto-show **Open vault** while the vault is locked, reusing the same `VaultController.createVault` / `openVault` paths. `MainWindow` exposes the two prompts as `offlineotp.promptCreateVault` / `offlineotp.promptOpenVault` runnables for headless tests, `MainScreen` keeps only the app bar brand (no `vaultActions` row), the empty-state copy no longer assumes buttons, and `MainWindowDisplayTest` asserts the buttons/menus are gone and drives the auto-prompt instead of clicking them.

 * Android: Add an optional **biometric** quick unlock (fingerprint or face) as an alternative to password login, matching the iOS Face ID shortcut. It is off until the person turns it on in **Settings → Unlock with fingerprint or face**, and turning it on asks for the vault password again — an unlocked phone must not be enough to add a biometric that keeps access after the vault is locked. What the app keeps is the *derived vault key* (the 16-byte AES key the password derives), encrypted with an Android KeyStore key that has `setUserAuthenticationRequired(true)` and `setInvalidatedByBiometricEnrollment(true)` and `BIOMETRIC_STRONG` only (fingerprint or strong face; weak face is not used): the KeyStore key never leaves the TEE/StrongBox, the preference holds only `IV‖ciphertext` (Base64, ≤4 KiB), syncing and backup are off, and enrolling a new finger or face invalidates it, so someone who can add a biometric to an unlocked phone still cannot use the key they added. The vault file is untouched — it stays PBKDF2 + AES-GCM over the password, the released key is the one the password derives, and the GCM tag is what decides whether it opens the file — so a lost, cancelled or invalidated key costs only the shortcut and the password still opens everything. A key that no longer fits (the item was dropped, the biometric set changed, the vault was re-created, the password was changed) is removed rather than left to fail again, with a sentence saying so; too many failed attempts fall back to the password; turning it off deletes the item. The switch and its encrypted key live in the app's `SharedPreferences` beside `ui_sort_mode`, never inside `secrets.dat`, and `AndroidManifest.xml` gains the only permission the app declares for this, `USE_BIOMETRIC`. The unlock screen shows an **Unlock with biometrics** button when the shortcut is available and auto-prompts the system biometric dialog (fingerprint or face, whichever is enrolled) on open (a cancel stays on the password field); `BiometricKeyStore` drives every path through an injectable `BiometricManager`/`KeyStore` seam, and `scripts/tests/test_manifest_source_policy.py` pins the new permission. `AuthenticateActivity` and `SettingsActivity` together cover the enable (password-confirmed, then biometric prompt), use (prompt, then `VaultSession.offerDerivedKey`), stale/invalidated, cancelled, locked-out and disabled paths.

 * Vault: Entry edits now reliably autosave. `EntriesCardAdapter.replaceEntry` validates a draft,
checks for duplicates, writes the vault atomically under `MutationLock` and only then publishes the
replacement, matching `EntryEditor.replace` and `VaultStore.update`. `ManualEntryDialog` no
longer mutates the live entry outside the lock (which could leave a dirty in-memory entry when the
session changed before the save). A failing write keeps the previous entry and the file unchanged.
`EntryEditorAndBackupTest.editsPersistViaReplace` and `VaultStoreTests.testDeletingAndEditingPersist`
pin the round-trip.

 * OpenPGP: Complete the unified Rust backend (`rust/offlineotp-openpgp`, rpgp 0.21 + UniFFI) for all
five distributions (Android, Debian, Windows, macOS, iOS). The crate now performs real rpgp
cryptography: binary SEIPDv1 + AES-256 exports, binary/ASCII-armored imports, protected secret keys,
recipient binding/revocation/expiration checks, bounded streaming decompression, and explicit
rejection of plaintext, tampered, wrong-key, blank and oversized messages. The UDL contract
(`src/offlineotp_openpgp.udl`) generates committed Kotlin/JNA and Swift bindings; `NativeApi.kt`
adapts UniFFI's `List<UByte>` surface to the JVM `ByteArray` ports. Desktop defaults to
`RpgpOpenPgpPort` (PGPainless only when the native library is absent) and packages the host cdylib
with `-Djna.library.path=$APPDIR/native`. Android CI builds per-ABI `jniLibs` via `cargo ndk` while
retaining the complete OpenKeychain provider flow. iOS CI builds
`ios/Frameworks/offlineotp_openpgp.xcframework`; when present, Package.swift defines
`OFFLINEOTP_OPENPGP_NATIVE` and `RustOpenPgpPort` calls the generated Swift bindings, otherwise it
fails explicitly with `backendUnavailable`. Every per-platform workflow runs `cargo test` and
`cargo build --release`; the former Rust/OpenPGP helper directory documented regeneration and packaging. The crate's unit
tests cover single/multi-recipient, armored, compressed, protected-key, wrong-key, tamper, plaintext,
blank-output and document-bound cases. Native compilation and cross-implementation interop remain
CI/device gates; the no-Gradle sandbox still exercises the explicit fallback/unavailable paths.

 * Android: Remove the PIN login. Authentication is now none, password or device credentials: the
fourth entry is gone from Settings → Authentication and from the first-run wizard, the unlock screen
always asks for a password, and the credential dialog, the setup slide, the deprecated `pref_auth_pin`
/ `pref_auth_pin_hash` keys and the PIN minimum length went with it. A PIN is a four-digit secret
protecting an encrypted vault and, on a device that is already unlocked, the weakest way into one;
anything left under the old keys is deleted on first start rather than migrated into credentials. The
backup-password dialog loses its unused PIN mode too, so no credential of any kind can be a
four-digit number any more — password-derived automatic backups are unchanged and still refuse a
PIN. A vault that an older release set up with the PIN login still opens: the stored method is read
as *password*, the file is untouched, and the same PIN typed into the password field derives the
same key, so nobody is locked out and **Settings → Authentication** can give that vault a real
password. Treating the stored value as unknown would have thrown on launch. mOTP PINs and
hardware-key PINs are entry and key data, not logins, and are untouched. PIN-only strings are
deleted from all 31 translations, and the eight translated sentences whose meaning changed fall
back to English rather than keep describing a login that no longer exists. `AuthMethodTest`
pins the stored-token rules, including the removed token and an unreadable one

 * CI: Move the two Apple workflow jobs to `macos-15`, because GitHub retired the `macos-14` arm64 image. Every run on that label started being cancelled before its first step with *The configuration 'macos-14-arm64-us-default' is not supported* — a probe across the labels confirmed `macos-14`, `macos-14-large` and `macos-14-xlarge` all cancel while `macos-15` and `macos-15-intel` start, and reported what the new image is: `macos-15` is arm64, macOS 15.8.2, Xcode 16.4. The macOS artifact is unchanged (`OfflineOTP-macos-arm64.zip`, still Apple silicon only), the Xcode project keeps its `xcode15_3` format pin so it still opens on Xcode 15, and `xcodeVersion` moves to the runner's 16.4. With the iOS job running for the first time, its compiler found two name errors in `BiometricUnlockTests` — the fake key store's account property was called for by the wrong name, and one assertion read that account after the failed unlock had cleared it — so the quick-unlock tests now compile and drive the paths they were written for. `scripts/tests/test_ios_app.py`, `test_ios_package.py` and `test_no_github_automation.py` fail if a workflow moves back to `macos-14`

 * iOS: Move data in and out of the vault the way the other two clients do. **Backups** writes an encrypted backup under a dated name (`otp_accounts_<yyyy-MM-dd_HH-mm-ss>.json.aes`), from a password entered twice and never stored, using the same header and the same name template as the phone and the desktop, so a file from any client opens on any other. **Restore** opens an encrypted backup, or a legacy plain-text one after Android's warning sentence, and merges it by default — imported entries first, entries the vault already holds left exactly as they are — with a **Replace existing entries** switch, off by default, that takes the backup verbatim. An empty backup, an unreadable one and one whose entries would duplicate the vault are all refused with a sentence instead of a half-applied vault, and a failed write leaves the current entries untouched

 * iOS: Make the list readable by VoiceOver. A code is now announced **one character at a time** — six digits read as a number are useless to anyone typing them into another client, and Steam and mOTP codes mix letters and digits — followed by how long the step has left, so the countdown ring can stay a decoration it does not have to describe. The reveal eye is a full 44-point target with a hint saying what it does, the name, label and kind of a row are one stop instead of three fragments, the code button says *Copy code* or *Next code* (with the step described in its hint) rather than folding the value into the label, every icon-only toolbar button keeps its label, and the tab strip still reports which tab is selected. `CodeFormatTests` pins the spoken form and the singular/plural of the seconds, and `scripts/tests/test_ios_app.py` fails if a label, the 44-point target or the spoken value is dropped

 * iOS: Add an optional **Face ID** unlock (Touch ID on a phone with a fingerprint sensor). It is off until the person turns it on, and turning it on asks for the vault password again — an unlocked phone must not be enough to add a face that keeps access after the vault is locked. What the app keeps is the *derived vault key*, in a Keychain item whose access control is `kSecAccessControlBiometryCurrentSet` on `WhenUnlockedThisDeviceOnly`: it never leaves the device, syncing and migration are off, and enrolling a new face or finger invalidates it, so someone who can add a face to an unlocked phone still cannot use the key they added. The vault file is untouched — it stays PBKDF2 + AES-GCM over the password, the released key is the one the password derives, and the GCM tag is what decides whether it opens the file — so a lost, cancelled or invalidated key costs only the shortcut and the password still opens everything. A key that no longer fits (the item was dropped, the face set changed, the vault was re-created) is removed rather than left to fail again, with a sentence saying so; too many failed attempts fall back to the password; turning it off deletes the item. The switch and its state live in the settings file beside `ui_sort_mode`, never inside `secrets.dat`, and `Info.plist` gains the only permission the app declares, `NSFaceIDUsageDescription`. A new **Settings** sheet holds the switch and the vault folder; `BiometricUnlockTests` drives every path through an injected key store, and `scripts/tests/test_ios_app.py` pins the Keychain properties, the password-confirmed enrolment and the sentences

 * iOS: Import a Google Authenticator export (`otpauth-migration://`) with all of its accounts. The protobuf reader is a port of `GoogleAuthenticatorMigration` down to its refusals: the 16 KiB ceiling, the fixed `offline` authority, duplicate and unknown fields (`INVALID_DATA`/`UNSUPPORTED`), the version 0–2 window, the signed batch id, the seven-value digit enum, the four hash algorithms, the `Issuer:label` split that only happens when the issuer field is empty, and a Base32 seed of the same bounds. A multi-code export is held until every code has arrived — a repeat or a foreign code is refused without ending the export, an export that would not fit in the vault ends instead of importing part of it, and a code that arrives after the vault locked belongs to no running import — so a half-scanned export is never partly imported. Confirming writes the batch as one change: an account the vault already holds is skipped and counted, the rest are stamped as just used, and the result is Android's sentence (*Imported N accounts; skipped M identical accounts.*). The confirmation lists the account names and never a seed. Every sentence is Android's `google_import_*` string, and `scripts/tests/test_ios_app.py` compares them, the error names, the batch statuses and the import rule with `:core`

 * iOS: Decide whether two entries are the same account the way the phone does. `Entry` compared its whole field bag, so the same account carrying a different last-used stamp, usage count, tag list or reveal state counted as a second entry — a re-imported account would have been duplicated, and a restore would have kept a near-duplicate instead of collapsing it. It now compares what `Entry.equals` compares (kind, period, counter, digits, algorithm, seed, label, issuer and the SSH target), hashes the same fields so a `Set` collapses the same entries Android's `HashSet` would, and still stores, reveals and writes every piece of metadata. For users: adding, importing or restoring an account the vault already holds is refused with *This vault already holds that entry* instead of leaving two rows that differ only in a stamp

 * iOS: Import a single account from an `otpauth://` link or from a QR image, and show any entry as a QR code. The parser is a port of `OtpUriParser` down to its bounds and its refusals (16 KiB ceiling, the four kinds, a canonical Base32 seed, mOTP's hexadecimal seed, HOTP's required counter, the 1–86400 period, 1–9 digits, Steam's fixed five, repeatable `tags` and refused duplicate parameters, `+` meaning space only in the query), and the serializer is `Entry.toUriString`'s — same field order, same `%20`, same omission of defaults — so a code shown on the phone scans on the desktop and the other way round. The error names are `OtpParseError`'s, and the messages never repeat the link back, because a link carries a secret. A second account from an issuer already in the vault asks Android's **Issuer already exists** question before it is added

 * iOS: Store the same thumbnail name the other clients would for an entry added or imported here. The iOS client draws no logos, but the name is vault data: the phone and the desktop resolve it to artwork, so writing a generic name would replace a brand mark with the default tile the moment an account crossed over. `ThumbnailCatalog` is ported from `:core` — the exact match ignoring case and punctuation, the alias table, the first whole-word match in declaration order, then `Default` — and its 468 names are *generated* from the Kotlin catalog by `scripts/ios/generate-thumbnail-catalog.py`, which CI runs in verify mode, so the two lists cannot drift

 * iOS: Add `OtpUri`, `QrPayload`, `BackupFileNames`, `PlainTextBackupDecoder` and `VaultRestoreMerge` to `OfflineOTPKit`, with `OtpUriTests` and `BackupRestoreTests` pinning every refusal and every round trip, plus app tests for a backup written by one vault and restored into another, the wrong password, the replace switch, the plain-text import, the duplicate-issuer question and the dated file name. `scripts/tests/test_ios_app.py` now compares the parser's error names and bounds, the URI field order, the backup name template, the plain-text warning, the duplicate-issuer wording and the restore summary with `:core` and with the other clients' sources

 * iOS: Give the app the daily list the other two clients have — the five tabs (OTP, Notes, SSH Keys, Passwords, Email) with a count on each, a live search over labels, issuers and tags that survives tab, tag and sort changes, tag chips with any/all/one and a tagless switch, and the same five orders (Unsorted, Issuer, Label, Last used, Most used) remembered in the client settings file under `ui_sort_mode` rather than inside `secrets.dat`. The rules are ports of the shared ones (`EntryListPresentation`, `EntryList` sorting, `EntryTagFilter`), so the same vault shows the same rows in the same order on all three clients, and `scripts/tests/test_ios_app.py` compares the tab set, the titles, the five order names and the tag rule with `:core`

 * iOS: Add and edit entries on iOS through a form backed by a port of the shared `EntryDraft` — the same kinds offered (no password archives or email accounts, which only an import can produce), the same whitespace rule for a pasted secret, the same "Digits must be a number" wording, the same usage stamp for a new entry and the same metadata preserved on an edit. SSH keys are the one deliberate exception: their seed is `SshKeyMaterial`-framed, which this build does not implement, so writing one would produce an entry the other clients cannot decode. Such entries are still listed, revealed and written back unchanged

 * iOS: Match the other clients' reveal and usage behaviour — `details_visible` gates the code and the copy action (a concealed entry shows no code and offers no copy, and a failed write leaves it concealed), copying records a use (last-used stamp plus the Most used counter), an HOTP entry gains a one-step counter action with the shared `MAX_COUNTER` ceiling, and deleting asks for confirmation by name. `EntryUsageTests` and the app tests pin the stamps, the counter and the ceiling against `EntryUsage` in `:core`

 * iOS: Add `EntryListProjection`, `EntryUsage` and `EntryDraft` to `OfflineOTPKit` with tests for the tab mapping (every kind lands in a tab, unsupported kinds included), the search fields and their locale-independent match, the AND/OR/single tag rule, collator-primary ordering with stable ties, the counter ceiling, and a hand-typed entry's exact stored bytes

 * CI: Add a macOS build workflow, one per-platform action like the Android, Windows and Debian ones — it builds the desktop app image with `jpackage` on Apple silicon, generates the `.icns` from the shared artwork instead of committing a binary, ad-hoc signs and verifies the bundle, and ships `OfflineOTP-macos-arm64.zip` with a `SHA256SUMS.txt` (built with `ditto`, since a plain zip flattens the bundle's symlinks and executable bits)

 * iOS: Start the native iOS client as a Swift package (`ios/`) that reproduces the shared formats — PBKDF2-HMAC-SHA1 through CommonCrypto with the vault's lower/upper half split, AES-GCM through CryptoKit as `nonce ‖ ciphertext ‖ tag`, the encrypted-backup header, the entry document in the stored field order, and TOTP/HOTP/Steam/mOTP — with the vault engine behind the same `AtomicByteStore`/`KeyValueSettings` ports the JVM clients use, so a save, a backup and a restore behave identically. Its tests read `desktop/src/test/resources/golden/` in place: the golden vault unlocks, `expected-vault.json` is reproduced byte for byte, the golden backup re-seals to the same bytes, and the three real desktop exports (Unicode note, >5 KiB SSH key, hidden and revealed entries) load; token vectors come from `scripts/ios/generate-token-vectors.py`, which checks itself against the published RFC 4226/6238 vectors first. Entries of a kind this build cannot display are preserved verbatim rather than dropped

 * CI: Add the fifth per-platform workflow, `ios.yml` — `swift build`/`swift test` on the Apple silicon macOS image, the vector generator, an iOS-simulator compile of the package, and a checksummed source archive; no signing identity, no secrets and no publishing, because the app target and its certificate story belong to whoever ships it. `scripts/tests/test_ios_package.py` fails the build if any restated constant, the stored field order or the token alphabet drifts from `:core`

 * Docs: Record the native iOS client plan — the vault and backup crypto a SwiftUI client must reproduce byte for byte (PBKDF2-HMAC-SHA1 split in halves, nonce-prefixed AES-GCM, the backup header, the entry JSON and its input bounds), the fixed-vector corpus in `desktop/src/test/resources/golden` it is verified against instead of by review, the milestones up to TestFlight, and why `:core` cannot simply be compiled for iOS. The then-current iOS format-contract guard rejected drift between the plan's numbers and `:core`, missing named fixtures, and any claim of an `ios.yml` workflow before an Xcode project existed

 * Core: The two manual-entry dialogs now assemble their entry through one shared builder (`EntryDraft`), including the list of kinds a form offers, so a value one form accepts is accepted by the other — including the period/counter/digits wording, whitespace in a pasted secret, and the usage stamp a new entry gets (the desktop form now stamps a hand-typed entry as used, so it leads a "last used" list as it does on Android)

 * Core: Give both clients one implementation of the rules they share — usage counting and the last-used stamp (`EntryUsage`), the one-step HOTP advance and its ceiling, the tag selection rule and tag ordering (`EntryTagFilter`), the entry-to-tab mapping (`EntryListPresentation.categoryOf`), whether an entry has an `otpauth://` QR form (`Entry.hasOtpUri`), and the merge-or-replace plan a restore applies (`VaultRestoreMerge`) — so a phone and a desktop copy of the same vault cannot follow different rules and a fix lands once

 * Desktop: Restore asks the same question as Android's backup screen — a **Replace existing entries** switch, off by default, so a restore merges the backup into the vault (new entries first, existing ones keeping their counters and metadata) instead of silently discarding the current entries; and **Tools → Restore plain-text backup…** imports a legacy unencrypted JSON backup through the same shared decoder and warning Android uses

 * Desktop: Close two more Android differences — entries can be reordered in the unsorted view with **Move up**/**Move down** or Alt+↑/↓ (Android's drag handle, gated by the same rule and saved in the vault), and **Show QR code…** renders an entry's `otpauth://` URI like Android's popup item, for the same entry kinds

 * Desktop: Match the Android client on four points where the two had drifted — the entry list can now be sorted (**Unsorted**, **Issuer**, **Label**, **Last used**, **Most used**) and the choice is remembered in the client settings file, importing entries stamps them as just used so they lead a **Last used** list, adding or importing entries stops at the same 2000-entry ceiling instead of writing a vault Android refuses, and **Delete** asks for confirmation by name before removing the entry

 * Email accounts: Keep FairEmail-compatible IMAP/POP and SMTP credentials in one encrypted vault entry on both clients, with a fifth **Email** tab; add an account by hand, view its connection details, and import or export FairEmail backups (plain JSON, the gzip agent export, or a password-protected file), with passwords masked in the desktop details dialog until you ask for them

 * Desktop: Complete the email support the Android client and `:core` already had — previously an `EMAIL` entry in a shared vault was filtered into a category that the desktop tab strip, a fixed list of four labels, could not select, so it was invisible; the strip is now derived from the shared category list and the same form validation guards both clients

 * Email accounts: Describe encryption and protocol by name (SSL, STARTTLS, none; IMAP, POP) in the connection-details rows, and build those rows once in `:core` so Android and desktop cannot show different text for the same stored account

 * Desktop: Keep the vault, its `.bck` copy, the settings and the hardware-unlock record in a `data` folder inside the program folder instead of `~/.offlineotp`, so the Debian and Windows builds are fully portable: copy the folder and everything travels with it. `-Dofflineotp.home=<folder>` or `OFFLINEOTP_HOME` still selects another folder, and an unwritable program folder is reported instead of falling back into the user's profile

 * SSH keys: Store an optional host name, port, user name and password beside the keys, inside the encrypted vault and its encrypted backups; a revealed card shows `user@host:port` and the copy menu offers the password. Blank fields are omitted, so existing entries, vaults and backups keep their exact bytes and older builds still read them

 * CI: Skip the signed release build when the release keystore secret is not configured, instead of failing the Android workflow at 0s; release signing stays opt-in and is documented in the release-signing guide

 * CI: Read the signing credentials from the `android-release` environment (`ANDROID_KEYSTORE_BASE64` and `ANDROID_KEYSTORE_PASSWORD`, with the older `ANDROID_RELEASE_*` names still accepted), take the key alias from the keystore itself instead of asking for a third secret, and report a clear skip on any branch the environment does not allow

 * CI: Make the signed release build usable once the keystore *is* configured — the store password, key alias and key password now reach Gradle as environment properties instead of `-P` arguments, so a password containing a quote, backslash, `$`, backtick or space cannot break the command or be read from `ps` output; a keystore configured without its password now names the missing secret instead of failing inside Gradle with `keystore password was incorrect`; and the decoded keystore is deleted in an `always()` step so it does not outlive the job

 * Android: Make the app switcher blackout a setting (**Hide in the app switcher**), off by default, so the last screen stays visible in the switcher unless you opt in; screenshots remain blocked while the app is open and the QR scanner still always hides its preview

 * UI: Show a revealed secure note in full, wrapped over as many lines as it needs, on both Android and desktop instead of a "note hidden" placeholder

 * UI: Show the bundled issuer logos on desktop entry cards (Debian and Windows rasterize the same Android vector marks) instead of generated letter tiles

 * UI: Use a warm amber for OTP digits on both clients, with a warning color only while a code is about to expire

 * Desktop UI: Give entry cards a top-lit gradient, a hover lift and a soft shadow; the token still turns amber-to-red as its step runs out, but the extra ring drawn around the issuer logo is gone

 * Desktop: Suggest dated backup file names (`otp_accounts_<timestamp>.json.aes` / `.json.gpg`) like Android instead of the fixed `otp_accounts.json.aes`, so exporting twice cannot overwrite an earlier backup

 * Desktop: Ask for a new backup password twice, with a **Show password** toggle and the Android minimum-length rule, so a mistyped password cannot make the backup unreadable

 * Desktop UI: Drop the bottom footer row (unlocked-entry count and the OFFLINE badge); the entry count next to **Your entries** stays

 * Desktop: Add tag assignment for all entry types and a tag filter that works with search and tabs; preserve tags in the encrypted vault and backups.

 * Passwords: Import Chrome, Firefox and Safari CSV credentials individually or preserve the original file for later plaintext export; separate OTP, notes, SSH keys and passwords into tabs. New password entry types require an updated app to read vaults and backups.

 * Desktop: Use the OfflineOTP forest-lock logo for the Windows and Linux app images and Swing window

 * UI: Show both issuer and label on hidden Android and desktop entries while keeping their protected details concealed; Android's Hide issuer preference still applies

 * Desktop UI: Match Android's Dark Forest palette with entry cards, themed controls and dialogs, direct note/SSH/QR add actions, and keyboard-accessible visibility and row menus

 * Desktop: Keep the selected card across token refreshes and preserve an active search after entry changes or imports

 * UI: Apply the Dark Forest palette to Android dialogs, dropdowns and add-menu labels, and improve setup and text contrast

 * UI: Add direct Android **+** menu actions for secure notes and SSH keys, with a scrollable menu on smaller screens

 * Removal: Drop restoring legacy headerless andOTP backups on Android and desktop; files created before andOTP 0.6.3 must be opened and re-exported with an older release

 * Build: Update artifact uploads to v7.0.2 and Android setup to v4.0.4 (Node 24), retaining full commit-SHA pins and the existing Android command-line tools version

 * Build: Add separate Android debug, Windows and Debian app-image GitHub workflows with downloadable artifacts and checksums

 * Build: Make those workflows build end to end: hold the YubiKit Android transport at 3.1.0 (`compileSdk 36`), build the desktop client for JVM 11 (PGPainless 2.x), use YubiKit's javax-free `PcscManager()` constructor (`java.smartcardio` is not a `java.se` module), and install `binutils` so jpackage can link the Debian app image

 * Feature: Add 46 brand logos (Oracle, Veeqo, cloud, banking, telecom, SaaS, gaming, password-manager and VPN services), and reach three logos that shipped without an enum entry

 * Bugfix: Match a brand logo for issuer spellings that differ only in punctuation or spacing, so "Login.gov", "login.gov", "GOV.UK", "Battle.net", "digital ocean" and similar resolve to their icon instead of the letter tile; add a small alias table for unambiguous abbreviations (AWS, Azure, GCP, 1Password, Tuta)

 * Bugfix: Give Netcup, Netlify and phpMyAdmin capitals in their thumbnail names; the lowercase declarations never matched the persisted catalog names, so no entry could select those logos

 * Feature: Remember per-entry hide/reveal choices for OTPs, notes and SSH keys on Android and desktop; entries default to hidden, and encrypted backups retain the choice

 * Feature: Store SSH public and/or private key text in one encrypted Android or desktop vault entry, with separate copy choices and encrypted-backup support; older releases cannot read these entries

 * Feature: Add standalone encrypted notes (up to 200 Unicode characters) on Android and desktop, with copy/edit and portable encrypted backups; older releases cannot read vaults or backups containing notes

 * Feature: Add a pure-JVM Swing desktop client (`:desktop`) over the shared Android-free `:core` engine, using the same vault and backup file formats with byte-identical golden fixtures; vault data lives in `~/.offlineotp`
 * Desktop: Create/open password vaults, add/edit/delete entries, search, and show refreshing TOTP/HOTP/Steam/mOTP tokens; copy a token via toolbar button, row double-click or context menu (copy records last-used and usage frequency), with explicit HOTP counter advancement and a guard at the counter ceiling
 * Desktop: Import QR image files, including multi-part Google Authenticator exports with duplicate-issuer confirmation, bounded file reads and rollback on failed writes; no camera or screen capture
 * Desktop: Save and restore password-encrypted and OpenPGP (PGPainless 2.x) backups
 * Desktop: Experimental PC/SC-only USB security-key support (no raw HID or NFC): OATH account list/calculate/copy-to-key and FIDO2 PRF enroll/unlock through cancellable background jobs, with typed no-key/cancel/failure results, PIN zeroization on every path and no provider error text surfaced
 * Internal: Extract vault, parser, backup and hardware-key protocol layers into the shared `:core` module behind ports, with headless desktop tests, reproducible `:desktop:distZip` packaging and an optional jpackage app-image smoke test
 * Experimental: Add USB/NFC OATH account access and FIDO2 PRF key-or-password vault unlock; Android and physical-key verification is still required
 * Bugfix: Preserve TOTP periods when copying hardware accounts with numeric name prefixes, and reject ambiguous OATH IDs
 * Bugfix: Discard stale hardware HOTP displays after an interrupted request, and recheck hardware TOTP validity after clock changes
 * Bugfix: Preserve pending automatic-backup retries when overlapping snapshots and reverted edits race
 * Feature: Import Google Authenticator export QR codes or images, including multi-code batches, with confirmation and duplicate skipping
 * Security: Add password-login-derived encrypted backups without storing the app password or requiring Android KeyStore; preserve legacy separate-password and KeyStore-vault compatibility
 * Improvement: Snapshot eligible entry changes, including imports, without exporting no-op edits; retain completed backups and retry interrupted changes after unlock when possible
 * Improvement: Prompt for the actual password when restoring encrypted files, including snapshots made before a password change
 * UI: Fall back to the updated English backup-setting explanations until their translations are revised
 * Bugfix: Keep an active search applied after account, tag, or sort changes; clearing it restores the selected tags
 * Bugfix: Show mOTP's 10-second countdown and actual import parameters, and highlight only genuinely expiring time-based codes
 * Security: Dismiss and wipe pending URI/QR confirmations on lock or activity destruction; reject confirmations from an earlier vault session
 * Internal: Remove unreferenced external-storage probes
 * Internal: Use the OfflineOTP name for the Gradle project and test fixtures while preserving legacy Android identifiers for compatibility
 * Internal: Remove GitHub Actions workflows; run build and release checks separately
 * Feature: Import supported `otpauth://` URIs from the manual-entry dialog, including type, algorithm, timing, counter and tags (andOTP #990)
 * Improvement: Show per-tag entry counts in the manual-entry tag picker as well as the main tag drawer (andOTP #994)
 * Improvement: Warn before importing a scanned or file-based QR account from an issuer already in the vault, while allowing additional accounts (andOTP #918)
 * Bugfix: Keep the first-run finish button enabled after rotating on the last slide, and attach the pager's restored slides instead of a second set of fragments
 * Bugfix: Keep the backup-password dialog open when the KeyStore cannot store the password, instead of closing it as if the password had been saved
 * Bugfix: Apply the screenshot block to Settings, Backup, About and the first-run wizard, not only the entry list and the unlock screen
 * Bugfix: Mark copied tokens as sensitive for supported system clipboard previews
 * Bugfix: Refresh entry cards when individual timeout bars are turned on or off, and stop overlapping progress animations from fighting each other
 * Bugfix: Open the mOTP PIN dialog for the entry that was actually long-pressed after the list has resorted, and report when no app can receive keystrokes
 * Bugfix: Do not show an authentication-failed message when the encryption-change prompt is cancelled
 * Bugfix: Let the first-run wizard follow the device orientation and keep a completed setup (and the derived vault key) across recreation (andOTP #591)
 * Bugfix: Make the inactivity re-lock count screen-off and background time instead of only foreground Handler time, and default the delay to the preference's 30 seconds (andOTP #712)
 * Bugfix: Keep the localized "Hidden" token placeholder on one auto-sized line on the compact, default and full cards (andOTP #880)
 * Bugfix: Resize the manual-entry and password dialogs with the keyboard so Save/Cancel stay reachable (andOTP #805)
 * Internal: Add device reachability tests for the first-run, About and Settings screens, and Python guards for the carry-over fixes (OfflineOTP #39)
 * Bugfix: Regenerate the sandbox `R` stand-in after the thumbnail batch (the local compile gate was broken) and add a freshness check
 * Bugfix: Restore the missing `%1$s` format argument in the Arabic confirm-delete dialog
 * Internal: Add the JVM unit-test suite (RFC vectors, parser/document matrices, timer policy, entry-list semantics) with a no-Gradle harness (`scripts/run-jvm-tests.sh`)
 * Internal: Add the instrumentation suite (on-device crypto/database/URI vectors, environment and first-run smoke checks) and a compile check for no-SDK environments
 * Internal: Add Python guards in `scripts/tests` for resources, conversion surfaces, secret state and build-input mutations
 * UI: Rewrite the in-app English text for accuracy and concision, point the About links at this repository, display the required license attribution, and drop unused or stale strings
 * Docs: Refresh the READMEs and issue templates, and correct stale test-suite and environment references in the design records

#### v0.9.0.1

 * Bugfix: Fix crash when using the tags drawer (Issue #856)

#### v0.9.0

 * New feature: Option to focus search on start (Issue #654,PR #658 by @mchllngr)
 * New feature: Option to disable Android sync (Google Drive backup) during initial setup (Issue #620, PR #622 by @RichyHBM)
 * New feature: Option to automatically unlock the app after the credentials have been auto-filled (PR #657 by @mchllngr)
 * New feature: Option to globally hide the issuer (Issue #678, PR #758 by @Ullas-Aithal)
 * New feature: Option for multi-line labels (Issue #699)
 * New feature: Automatic theme selection for Android 10+ (Issue #394, PR #418 by @Ullas-Aithal)
 * New feature: Allow editing digits, period and counter for existing entries (Issue #694)
 * New feature: **mOTP support** (Issue #142, PR #617 by @mantinan)
 * New feature: Show a warning if the automatic time setting is disabled on the phone (Issue #285 and #777)
 * New feature: Share OTP token as keystrokes (PR #693 by @DanielWeigl)
 * New feature: Option to show previous token (Issue #506)
 * Improvement: Perform authentication in the background to improve responsiveness (Issue #635, PR #738 by @jsoberg)
 * Improvement: Backups are now performed in background tasks to improve responsiveness and work around problems with some storage providers (e.g. Nextcloud)
 * Improvement: Show simple instructions and hide the timeout bar if there are no accounts (Issue #745 and #746, PR #747 by @Ullas-Aithal)
 * Improvement: Pressing ENTER on a physical keyboard now finishes certain tasks (Issue #590, PR #661 by @mchllngr)
 * Improvement: Use a font with slashed zero for the account secrets (Issue #665, PR #772 by @Ullas-Aithal)
 * Improvement: Auto-select the thumbnail if the name appears as part of the issuer (Issue #685, PR #687 by @mavit)
 * Improvement: Force a minimum password length for backups (Issue #770, PR #771 by @Ullas-Aithal)
 * Improvement: Automatically update the thumbnail when changing the issuer of an entry (Issue #553)
 * Improvement: Try harder to decode QR codes from images (Issue #790, PR #792 by @ziegenberg)
 * Improvement: Perform a short benchmark to determine the iterations to use for unlocking the database (Issue #778)
 * Bugfix: Switch keyboard when changing auth type during setup (Issue #740, PR #741 by @jsoberg)
 * Bugfix: Show correct message on password mismatch during setup (PR #774 by @brainynai)
 * Bugfix: Validate password before saving settings during setup to avoid empty passwords (Issue #593)
 * Bugfix: Fix scanning QR codes on Android 11+ (Issue #806, PR #807 by @ziegenberg)
 * Bugfix: Fix OpenKeychain detection on Android 11+ (Issue #825)
 * Bugfix: Don't require authentication after attaching a physical keyboard (Issue #592)
 * Bugfix: Fix crash during thumbnail selection with empty issuer
 * Internal: Performance and stability improvements for the main token list (fixes #346 as well)
 * Internal: Upgrade Gradle, build tools and dependencies
 * Internal: Perform key-generation during setup in a background task
 * Internal: Perform credentials change in the settings in a background task
 * Internal: Perform encryption change in the settings in a background task
 * Internal: Use our own NumberPickerPreference class
 * Thumbnails: LOTS of new thumbnails (thanks to all contributors)
 * Translations: Indonesian, Serbian and Slovak (thanks to all contributors)

#### v0.8.0

 * New feature: **Storage Access Framework** (remove all manual storage permissions and use the SAF everywhere)
 * New feature: New setting to block autofill access to important fields (Issue #493)
 * Improvement: Improve some English strings (Issue #149, PR #571 and #576 by @jsoberg)
 * Improvement: Don't automatically backup when updating last used or when moving cards
 * Improvement: Enable the "append date to backups" option by default
 * Improvement: Strip issuer from the label when adding via URL/QR code (Issue #551, PR #560 by @shivasheeshyadav)
 * Improvement: Remove the "new backup format warning" (has been there long enough)
 * Improvement: Show requirements for auto backups in the settings (Issue #492)
 * Improvement: Fix some accessibility issues (Issue #498)
 * Improvement: Toggle show/hide of a password confirmation field together with the password field (Issue #638, PR #641 by @jsoberg)
 * Improvement: Decoding of secrets with an invalid Base32 encoding (Issue #600)
 * Bug fix: Make the automatic thumbnail selection case insensitive (Issue #564)
 * Bug fix: Validate Integer input for counter, digits and period (Issue #569, PR #570 by @jsoberg)
 * Bug fix: Visibility of the password confirmation field (Issue #580, PR #582 by @jsoberg)
 * Bug fix: Crash when clicking on an entry multiple times (Issue #631, PR #634 by @jsoberg)
 * Bug fix: Crash during settings changes (Issue #639, PR #640 by @jsoberg)
 * Bug fix: Don't use regionalized language codes (Issue #567)
 * Bug fix: Report backup failure correctly (Issue #671)
 * Internal: Update Gradle, build tools and dependencies
 * Internal: Min API Level set to 22 (Lollipop	5.1)
 * Internal: Refactoring and reducing build warnings
 * Thumbnails: Lots of new ones (thanks to all contributors)

#### v0.7.1.1

 * Bug fix: Fix migration of old tap-to-reveal setting
 * Bug fix: Cache encryption key when recreating main activity

#### v0.7.1

 * Deprecation notice: This will be the last version to support Android versions below 5.1
 * New feature: Show QR codes of stored accounts (PR #501 by @tilosp)
 * New feature: Support Steam URIs (Issue #510)
 * New feature: Move Steam out of the Special features
 * New feature: Unify the edit dialog for entries (Issue #241)
 * New feature: Add an option to hide the global timeout bar (Issue #166)
 * New feature: Add an option to show individual timeout bars for all cards (Issue #166)
 * New feature: Add options to configure single and double taps on entries (Issue #489)
 * Improvement: Increase the iterations for the password generation to 150000
 * Improvement: Show cards as transparent while dragging (Issue #487, PR #488 by @Ullas-Aithal)
 * Improvement: Rewording of the last used dialog (Issue #485)
 * Improvement: Handle the back key to close open drawers or the FAB overlay (Issue #499)
 * Improvement: Validate secrets during manual entry (Issue #500)
 * Bug fix: Fix some remaining issues with the intro dialog (Issue #486)
 * Bug fix: Fix images containing gradients on API versions below 24 (Issue #539)
 * Thumbnails: Lots of new ones (thanks to all contributors)
 * Translations: Bulgarian (thanks to all contributors)

#### v0.7.0

 * New feature: Generate a new HOTP token when revealing (Issue #334, PR #366 by @moritzgloeckl)
 * New feature: Split issuer and label (Issue #258, PR #372 by @lucavallerini)
 * New feature: Automatic thumbnail selection based on the issuer (Issue #388, PR #389 by @schwedenmut)
 * New feature: Allow searching the tags and issuers in addition to the label (Issue #327)
 * New feature: Turn tokens red if they are about to expire (Issue #311, PR #410 by @Ullas-Aithal)
 * New feature: Handle otpauth:// intents from other apps (Issue #324, PR #393 by @schwedenmut)
 * New feature: Create an encrypted backup every time the entries are changed (PR #397 and PR #421 by @RichyHBM)
 * New feature: Different layouts for the entry cards (compact, default and full)
 * New feature: New thumbnail size "Tiny"
 * New feature: Block accessibility services from seeing sensitive input fields via a new settings item
 * New feature: Import QR codes from image files (Issue #377, PR #425 by @Ullas-Aithal)
 * New feature: Move the app to the background after copying a token (Issue #373, PR #392 by @Ullas-Aithal)
 * New feature: Re-lock the app after a certain time of inactivity (Issue #28, PR #390 by @LizardWithHat)
 * New feature: Re-lock when being send to the background (Issue #216)
 * New feature: Sort tokens by "most used" (Issue #443, PR #467 by @Ullas-Aithal)
 * Improvement: Hide the token list on screen off (Issue #264, PR #390 by @LizardWithHat)
 * Improvement: Scale the font of the default thumbnail with its size
 * Improvement: Do not use auto-completion for the account secret (PR #430 by @duchampdev)
 * Improvement: Enable Android backup by default (Issue #341, PR #342 by @RichyHBM)
 * Improvement: Remove whitespaces from manually entered secrets (Issue #253, PR #426 by @Ullas-Aithal)
 * Improvement: Fallback method for opening backup files (based on PR #358 by @theobch)
 * Improvement: Allow the backup directory to be set independent of the "ask for filename" setting
 * Bug fix: Fix black navigation bar on OxygenOS devices (PR #417 by @Ullas-Aithal)
 * Internal: Migrate to AndroidX
 * Internal: Update Gradle and a lot of dependencies
 * Thumbnails: Lots of new ones (thanks to all contributors)
 * Translations: Greek, Hindi (thanks to all contributors)

#### v0.6.3.1

 * Introduce build flavors:
   - fdroid: Shows donation links in the About section
   - play: Doesn't show donation links in the About section

#### v0.6.3

 * Security: Improved password derivation for the password protected backups
 * New feature: Prevent screencapture in the Authentication and QR scanner screen (Issue #378, PR #386 by @schwedenmut)
 * New feature: Color navbar according to the theme (Issue #284, PR #371 by @HarryJohnso)
 * Bug fix: Fix "all tags" only selecting visible tags (Issue #333, PR #350 by @RichyHBM)
 * Bug fix: Focus the password/PIN input field on start (Issue #356, PR #357 by @schwedenmut)
 * Bug fix: Fix spelling of "QR code" (PR #368 by @yegortimoshenko)
 * Bug fix: Always use arabic numerals for the tokens (Issue #359)
 * Bug fix: Refactor storage access code to allow importing and exporting from cloud storage directly
 * Bug fix: Hardcode the black background color to avoid strange behaviour on some custom ROMs
 * Bug fix: Force English locales for saving AuthMethod
 * Misc: Update donation links (PR #351)
 * Thumbnails: Lots of new thumbnails
 * Translations: Hungarian

#### v0.6.2

 * Bug fix: Proper handling of RTL layouts by forcing LTR for the tokens (PR #280 by @ahangarha)
 * Internal: Image compression (thanks to @Peppernrino)
 * Thumbnail: Add a LOT of new thumbnails (thanks to everybody that contributed)
 * Translation: New Arabic, Traditional Chinese, Japanese, Persian and Swedish translations (thanks to all contributors)

#### v0.6.1

 * New feature: Enable Android Backup by default if available and using the password encryption (PR #252)
 * Bug fix: Fix crash in the manual entry dialog on KitKat
 * Bug fix: Fix thumbnail generation on KitKat
 * Thumbnail: Add MediaWiki (PR #246 by @MeLlamoPablo)

#### v0.6.0

 * New feature: **HOTP support**
 * New feature: Settings item to activate Broadcast backups
 * New feature: Re-locking of the app on screen off is now optional (Issue #28)
 * New feature: Allow PGP backups with only a public key (Issue #31)
 * New feature: Show individual timeout bars on the cards for non-default periods
 * New feature: App shortcuts to add new entries (Issue #185)
 * New feature: Ask for the backup password if it's not available (Issue #182)
 * New feature: Allow installation on external storage (PR #206 by @leggewie)
 * Bug fix: Avoid crash on empty PIN/Password an API 23 (Issue #159, PR #160 by magnus anderssen)
 * Bug fix: Honor the system accessibility settings for the font size (Issue #71, PR #192 by @mbertram)
 * Bug fix: Make the new entry dialog scrollable (Issue #196)
 * Bug fix: Fix autofill of the password fields (Issue #215, PR #218 by @z3ntu)
 * Bug fix: Extend thumbnail generation to non-latin letters and digits (PR #234 by @jeandeaual)
 * Bug fix: Show new entries at the top of the list when using last used sorting (Issue #211)
 * Bug fix: Fix a crash on the settings page (Issue #197)
 * Internal: Replace custon FAB menu with Floating Action Button Speed Dial library (Issue #155 and #186)
 * Style/UI: Use AboutLibraries instead of LicenseDialog and rework the About section (Issue #155)
 * Style/UI: Show a disclaimer about the included thumbnails in the About screen
 * Update: ZXing Android Embedded (3.6.0), Constraint Layout (1.1.2) and all support libraries (27.1.1)
 * F-Droid: Add the feature graphic and some screenshots (PR #117 by @jaller94)
 * Thumbnails: lots of new thumbnails (see the wiki)

#### v0.5.1 (Google Play only)

 * Like v0.5.0 but with Password-based encryption offered by default during setup

#### v0.5.0

 * New feature: **Intro screen when staring the app for the first time to setup encryption and authentication**
 * New feature: **Broadcast receivers to trigger backups from Tasker** (PR #115)
 * New feature: **Add support for using Android Backup** (Issue #109, PR #111)
 * New feature: Optionally append date to backups (PR #124)
 * New feature: Check if entries are valid when entering manually (Issue #135, PR #136 by Björn Richter)
 * New feature: Offer different options when using the tag selection (Issue #133, PR #134)
 * New feature: Show a warning before changing the encryption
 * Bug fix: Fix crash when saving an empty label (Issue #138, PR #139 by Björn Richter)
 * Bug fix: Fix visibility of thumbnails in dark themes (Issue #88, PR #90)
 * Bug fix: Don't require credentials again after screen rotation (Issue #152)
 * Thumbnails: new thumbnails (see the wiki)

#### v0.4.0

 * New feature: **Password-based encryption** (a big thanks to all the testers)
 * New feature: Enforce a minimum password / PIN length (Issue #107)
 * New feature: Add an additional unlock button to the authentication (Issue #87)
 * New feature: The thumbnail toggle is now in the size selector (Issue #98, PR #102)
 * New feature: Split the tokens into blocks (Issue #83, PR #83 by DanielWeigl)
 * New feature: Account name is now shown in the removal confirmation (Issue #84)
 * New feature: Advanced options are now hidden in the manual entry dialog (Issue #85)
 * New special feature: Clear the KeyStore (use with caution)
 * Bug fix: Change the format used to store and set the language (Issue #112)
 * Bug fix: Add some extra padding to the RecyclerView (Issue #95)
 * Bug fix: Remove gradients from vector thumbnails (Issue #103, PR #97)
 * Thumbnails: a lot of new thumbnails (check the wiki for details)
 * Translation: Catalan (ca-rES) thanks to isard

#### v0.3.1

 * Move: the Github repository was moved from flocke/andOTP to andOTP/andOTP for better organization of collaborators
 * New feature: assign (predefined) images to entries (Issue #14, PR #75, again thanks to @RichyHBM for the implementation)
 * New feature: sort labels locale-sensitive (PR #74 by carmebar)
 * New feature: re-hide the revealed entries after a configurable timeout (Issue #77)
 * New feature: add sorting by last usage (Issue #67)
 * New feature: improved error messages during the import of backups
 * New feature: make the replace switch default to false (Issue #80)
 * New special feature: disable Special features again
 * New special feature: enable screenshots in the main Activity
 * Bug fix: use sp for font sizes (to make them scalable)
 * Bug fix: disable the save button in a manual entry until label and secret are not empty (Issue #82)
 * Style/UI: better description of the replace switch
 * Update: Android SDK 27 (Issue #76)
 * Update: Android Gradle plugin 3.0.1
 * Translation: Chinese Simplified (zh-rCN) thanks to Cp0204

#### v0.3.0

 * New feature: tagging support (Issue #37, PR #64, big thanks to @RichyHBM for actually implementing this)
 * New feature: settings option to scroll overlong labels instead of just truncating them
 * New feature: option to append entries during import instead of just replacing everything
 * New feature: in-app language switcher (Issue #53)
 * Bug fix: convert secrets to upper case when importing from JSON (Issue #55)
 * Bug fix: some layout fixes for certain translations (Issue #58)
 * Style/UI: new adaptive icon for Android 8+ (Issue #65)
 * Style/UI: remove card elevation
 * Update: Android Studio 3
 * Update: Gradle 4.1 / Android Gradle Plugin 3.0

#### v0.2.8

 * New feature: store authentication credentials hashed (Issue #49)
 * New feature: store backup password encrypted (Issue #49)
 * New feature: set a static backup dir to disable the file selector (Issue #52)
 * New feature: special features (see wiki)
 * New special feature: SteamGuard tokens (Issue #38)
 * Style/UI: black theme (Issue #47)
 * Bug fix: keep authentication settings when receiving a Panic Trigger (Issue #50)
 * Bug fix: progress bar animation with default duration scale
 * Translation: Czech (cs-rCZ) thanks to Picard0147

#### v0.2.7

 * New feature: require authentication again after screen lock (Issue #28)
 * New feature: make response to Panic Trigger configurable (Issue #35)
 * Bug fix: prevent adding duplicate entries (Issue #41)
 * Update: Android SDK 26 (Oreo)
 * Update: Apache Commons Codec 1.10
 * Code: lot of internal changes (mostly due to the Android 26 update)
 * Translation: French (fr-rFR) thanks to Johan Fleury
 * Translation: Durch (nl-rNL) thanks to T-v-Gerwen and rain2reign
 * Translation: Galician (gl-rES) thanks to Triskel
 * Translation: Russian (ru-rRU) thanks to Victor Nidens, Ilia Drogaitsev and Dmitry

#### v0.2.6

 * New feature: custom password preference with confirmation (Issue #26)
 * New feature: use an individual password or PIN to lock the app (Issue #23)
 * New feature: support for Panic Trigger (PR #27 by carmebar)
 * New feature: support for variable digits lenths (PR #30 by SuperVirus)
 * Bug fix: OpenPGP with security token (Issue #20, PR #25 by carmebar)
 * Style/UI: add Contributors, Translators and Translate to About
 * Code: internal refactoring
 * Translation: German (de-rDE) thanks to SuperVirus

#### v0.2.5

 * New feature: sort the entries by label (Issue #12)
 * New feature: add support for SHA256 and SHA512 (Issue #24)
 * Bug fix: show current theme in the settings
 * Bug fix: don't show FloatingActionMenu when scrolling while searching
 * Code: lots of internal refactoring
 * Translation: Polish (pl-rPL) thanks to Daniel Pustuła
 * Translation: Spanish (es-rES) thanks to Carlos Melero

#### v0.2.4

 * New feature: make the font size of the labels configurable (Issue #18)
 * Style/UI: Dark theme (Issue #3)
 * Bug fix: make the backup activity scrollable (Issue #15)
 * Bug fix: remove swipe-to-dismiss to avoide accidental deletions (Issue #13)
 * Bug fix: use the whole card for tap-to-reveal, not just the token (Issue #10)
 * Code: internal changes (as always)

#### v0.2.3

 * New feature: encrypted backups with password
 * New feature: show a warning about backups on the first launch
 * Style/UI: rename Export and Import to Backup and Restore
 * Bug fix: don't require device authentication again after screen rotation (Issue #7)
 * Bug fix: hide the FloatingActionMenu on scroll (Issue #8)
 * Bug fix: rename the apps launcher icon to "andOTP" (Issue #6)
 * Bug fix: restrict the label size so they don't overlap with the buttons (Issue #9)
 * Code: lots of internal refactoring

#### v0.2.2

 * Bug fix: resume import and export after permission request
 * Bug fix: implement a working hashCode function for the Entry class
 * Code: add missing copyright headers
 * Code: fix some tests
 * Code: remove outdated tests

#### v0.2.1

 * New feature: encrypted backups using OpenPGP
 * Style: new about screen
 * Style: new backup screen
 * Code: a lot of refactoring

#### v0.2.0

 * New feature: copy token to clipboard
 * New feature: device credentials to unlock app
 * New feature: manually enter account details
 * New feature: search
 * New feature: settings activity
 * New feature: tap to reveal
 * Style: replace FAB with a custom FloatingActionMenu
 * Style: replace all Snackbars with Toasts
 * Update: ZXing Android Embedded v3.5.0
 * Code: a lot of internal fixes and refactoring
 * Code: initial groundwork to support different types of OTP tokens (e.g. HOTP)

#### v0.1.0

 * Initial release (beta)

- Continue shared presentation ownership for separate-backup password editing: common
  validation, session-bound save, retry-with-input retention, and completion/dismissal
  cleanup; Android retains credential wrapping/storage and OS field protections only.
  Added/migrated regression specifications; no builds or tests run.

- Route special-features configuration through the common choice schema and save
  lifecycle, retaining selection on storage failure instead of closing the native-owned
  form first. This does not perform a KeyStore reset or change screenshot policy.
  Added unrun shared retry/cleanup specifications and migrated ownership guards.

- Move Settings biometric-disable confirmation, session-bound admission, retry and
  completion into common presentation. Android retains OS revocation/translation only;
  verified unlock/setup enrollment is unchanged. Added unrun regression specifications.

- Consolidate authentication-method selection and compatibility/device-readiness
  decisions in common presentation, with correction/retry in the same form and
  session-bound single-use native handoff. Native credential execution is unchanged.
  Added unrun regression specifications and migrated sandbox wiring.

- Share encryption choice and explicit-warning consent, including portable-vault
  restrictions and rechecked password prerequisites. Android keeps native capability
  conversion and authentication/encryption execution. Added unrun regression coverage.

- Move KeyStore-reset warning selection, opt-in/session rechecks and single-use consent
  to common presentation; destructive native execution remains unchanged. Added unrun
  regression specifications and migrated sandbox/source ownership guards.

- Unify password-pair matching/bounds/Unicode admission across native credentials and
  common authentication/backup presentation; preserve backup empty-pair clearing and
  authentication's minimum. Added unrun boundary and Unicode regression specifications.

- Move authentication-password form assembly, transient input ownership and
  session-bound single-use handoff into common presentation; remove the Activity's
  configurable secret-form builder. Android retains resource/session/input-protection
  adapters and native credential execution. Added unrun lifecycle/cleanup specifications.

- Share security-operation outcome presentation decisions for key publication,
  settings refresh and feedback; native task execution/session handling is unchanged.
  Added unrun outcome-matrix specifications and ownership guards.

- Share security-task progress/navigation policy, idempotent modal requests and
  teardown admission; stale window dismissal cannot detach a replacement. Native
  task execution is unchanged. Added unrun lifecycle regression specifications.

- Share credential-change admission and asynchronous request lifetime with session-bound,
  identity-only tickets and duplicate/stale-result rejection. Preserve native task
  scheduling/key handling; dispose outcomes in finally and release failed starts for retry.
  Added unrun lifecycle regression specifications.

- Share encryption-authentication picker lifetime and result admission, reject duplicate
  or mismatched handoffs, and wipe derived key bytes in finally around native task start.
  Added unrun restoration/cancellation/session/target regression specifications.

- Correct shared security progress to track credential and retained-encryption task
  sources independently, preventing an unrelated idle signal from hiding progress or
  enabling navigation. Added unrun interleaving/lifecycle regression specifications.

- Share pending preferences-export payload lifetime, session-bound one-shot save,
  cleanup and completion feedback. Android retains serialization/picker/file I/O.
  Added unrun cleanup, stale-result and reentrancy specifications.

- Share preference-export disclosure composition, saved-password opt-in capability
  checks and session-bound single-use consent. Android retains translations/capability
  reads and host attachment. Added unrun consent/lifetime regression specifications.

- Harden shared export/credential lifetimes against capability exceptions and revocation
  during generation callbacks: clear rejected export buffers, suppress stale completion,
  and release failed credential-completion admission. Added unrun failure-path specs.

- Share preference-import confirmation/payload lifetime, read-only preview metadata,
  session-bound apply, retry guidance and buffer cleanup; preserve wrong-platform
  diagnostics. Android retains file reads and native codec/storage. Added unrun specs.

- Wire desktop preferences export to the same common disclosure/consent owner as
  Android, with opening-session capture and stale picker/write rejection. Preserve
  desktop exclusive-write worker behavior. Added unrun ownership guards.

- Move iOS preferences-transfer operation routing and submission/completion execution
  to common code; Swift retains codec/Data/session adapters and accepted native effects.
  Added unrun routing/lifetime regression specifications and migrated source guards.

- Consolidate overlapping JVM/iOS vault-card visibility, countdown, previous-code,
  copy and metadata decisions in a common policy. Do not project previous codes while
  concealed or advertise copying empty notes. Added unrun policy/ownership specifications.

- Replace duplicated JVM/portable card action builders with one common command
  projection for ordering, privacy, enablement and supported actions; expose native
  password-editor support on portable cards. Added unrun cross-host policy specifications.

- Share setup credential-error ordering between the common wizard and Android resource
  face, plus iOS OATH consent/result-presentation policy. Preserve native provisioning
  and hardware transport. Added unrun setup/hardware policy specifications.

- Move hardware HOTP/enrollment/removal consent forms and session-bound admission into a common workflow; retain native key/PIN effects and cleanup (uncompiled).
- Share hardware account-mutation admission/sequencing and first-run restore admission; release staged hardware input on native startup failure (uncompiled).
- Centralize hardware account routing and OATH completion/cancellation presentation; stop carrying concealed iOS entry secrets solely for copy-command availability (uncompiled).
- Share hardware-unlock removal phases across native hosts, centralize desktop entry/settings modal replacement, and gate all 14 desktop transfer launches through common navigation owners (uncompiled).
- Move editor overlay/replacement rules and desktop hardware-launch coordination into common owners; reject stale editor callbacks and overlapping hardware/transfer launches (uncompiled).
- Share first-run restore execution sequencing across Android, desktop and iOS; unify native iOS create/restore credential validation with the common setup gate (uncompiled).
- Share plaintext export selection/preparation/completion policy and add snapshot-bound plaintext disclosure before iOS archive/password share handoff; never report share-sheet launch as a saved file (uncompiled).
