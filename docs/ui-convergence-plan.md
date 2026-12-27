# UI convergence plan: one screen on every build

**Status:** active plan, started 2026-12-22 against commit `9ca4ce2`. This refines the
U3–U8 slices in [`shared-codebase-restoration.md`](shared-codebase-restoration.md); where the
two documents disagree, this one is newer. Evidence rules are the restoration plan's: a chunk
is done only when its acceptance checks have actually run, and sandbox/source checks are never
reported as device or macOS passes.

## Why this exists

The renderer is already shared, but the code that *feeds* it is not. Three host stacks build
the same screens from different models, and each stack keeps its own defaults, wording
bridges and interaction rules. The result is that the same vault looks and behaves
differently depending on the build:

| Stack | Hosts | Frame builder | Card model | Command dispatch |
| --- | --- | --- | --- | --- |
| JVM presenter | Desktop (`:desktop-compose`) | `VaultPresenter` (`jvm-adapters`) | `VaultCardState` via `VaultProjection`/`VaultCards` | `dispatchVaultCardCommand` → `VaultActions` |
| Android controller | Android (`:app`) | `AndroidVaultController.composeFrame` — not the presenter: its search is asynchronous and every command is generation-checked | `VaultCardState` via the same `VaultProjection` | `AndroidCardCommand` → `dispatchFrameCommand`, re-resolving the entry under `MutationLock` |
| Portable controller | iOS (`ios/App`) | `PortableVaultController` (`ui-contract`), driven from Swift `ComposeVaultHost` | `PortableCard` → `portableCardContent` | String keys back into Swift `switch`es |

Both card adapters already converge on `VaultCardRenderProjection` /
`VaultCardCommandProjection` / `VaultCardCodeProjection` (`ui-contract`), and
`VaultRenderParityTest` pins the visible fields they agree on. The remaining fracture is
everything around that convergence: the facts each adapter feeds in, the words each
catalogue carries, and the interaction rules each host implements itself.

Settings have the same shape: one row set (`SettingsOverviewProjection` +
`VaultSurfaceCatalogue`, landed as U1/U2) but three snapshot builders (Android
`SettingsActivity`, desktop `ComposeMain`, iOS `settingsSnapshot()` in
`ComposeVaultHost.swift`), three dispatch tables, and 16 rows the iPhone draws disabled.

## Work list

Updated 2026-12-27. One row is one reviewable change. C1–C8 are described under their own headings
below; this table is the order for what came after them.

| Chunk | What the user sees converge | Size | State |
| --- | --- | --- | --- |
| C10 Appearance | Light, Dark and Black paint the whole screen on every build, and an install that never chose looks the same everywhere (DV-17, DV-18) | M | Code done; needs captures |
| C11 Words | Every dialog says the same sentence, in the same language (DV-19, DV-20) | M | Code done; needs captures |
| C12 iPhone safe area | The page starts below the clock and the notch (DV-21) | S | Code done; needs an iOS build |
| C9 Captures | The same six screens rendered per platform in CI and compared by `compare_ui.py` | L | Not started; everything below that moves dialogs waits for it |
| C13 Desktop dialogs | One dialog stack instead of a state variable per dialog; Escape closes the top one (DV-11) | M | Escape done in the shared frame; full stack adoption not started (see C13 note) |
| C14 Android dialogs | The same stack instead of a `ComposeView` wrapper per dialog: confirmations, then choice and boolean settings, then the rest (DV-11) | L | Not started |
| C15 Unlock details | One password label, one rule for the hint line, the biometric checkbox either on both phones or on neither; delete or wire `onSecurityKeyUnlock` (DV-13) | S | Code done; needs device captures (see C15 note) |
| C16 Missing options | Shared arguments only one host passes: scan and image actions in link import, the restore preview, the re-lock label, the busy and warning lines (DV-22) | M | Desktop QR rows and re-lock label done; camera-preview parity recorded (see C16 note) |
| C17 iPhone settings | The disabled rows: wire each or keep it disabled for a recorded reason; decide the language row (DV-10) | M | Decided: every remaining row is recorded unavailable (see C17 note) |
| C18 One vault frame | The desktop presenter, the Android controller and the iPhone controller build the vault from one function; hosts supply facts only | L | Not started |
| C19 Translations | The `compose_*` words that no locale translates. The builds already agree; they agree on English | M | Needs translators (measured 2026-12-25 — see the C19 note) |
| C20 Desktop security rows | Three desktop settings rows stored a protection no desktop code applied: panic trigger, screen privacy, input protection (DV-23) | S | Done 2026-12-25: recorded unavailable, one constant, guarded (see the C20 note) |
| C21 First-run language | First run offers no language, so a user who cannot read the system language meets the wizard and the settings page that carries the choice in a language they may not read (DV-24) | S | Done 2026-12-27 on Android and the desktop; the iPhone's wizard is still Swift (see the C21 note) |
| C22 Language roster | The picker offers languages nobody on the project can maintain, and none of Thai, Korean or Afrikaans (DV-25) | M | Done 2026-12-27: five locales retired, three added with the same 133-key set, and every locale's missing keys closed (see the C22 note) |

C9 comes first among the open ones because C13, C14 and C18 change what is on screen and nothing in
the repository can yet show that they did not break it.

## Principles

1. **One catalogue decides presence, order and grouping.** `VaultSurfaceCatalogue` /
   `SettingsOverviewProjection` / `VaultToolMenu` already do this for rows; every host must
   consume them instead of re-deriving a list. A host states *facts* (values, capabilities,
   unavailable rows); it never states a different page.
2. **One wording pipeline.** Android `values-*/strings*.xml` → generated `ComposeLocales`
   → host resolvers (`SharedVaultStrings.of` on JVM, `VaultWordingResolver` on portable).
   No screen gets a second English catalogue, and no production Swift/Kotlin literal names
   UI text that has a catalogue entry. New keys go through
   `scripts/generate-shared-compose-locales.py`, never hand-edits to the generated file.
3. **Hosts supply facts and perform effects; they do not re-decide presentation rules.**
   Tap-mode mapping, reveal gating, menu availability semantics and command wording are
   shared rules with parity tests (chunk 2 of the restoration plan, applied per screen).
4. **OS-forced differences are listed, not hidden.** Camera, file pickers, biometric
   prompts, NFC/USB transports, Android KeyStore/panic concepts and window/pointer
   affordances legitimately differ. Each is recorded in the register below with the reason;
   anything not listed there is supposed to be identical.
5. **Behaviour changes are explicit.** Where convergence changes what a host does today
   (e.g. card tap in `NOTHING` mode), the chunk says so and names the new behaviour. Silent
   drift fixes that happen to change behaviour are how the fracture formed.

## Divergence register

IDs are stable; chunks reference them. “Fixed” means fixed in code with a test, not merely
renamed here.

| ID | Area | Divergence | Chunk |
| --- | --- | --- | --- |
| DV-01 | Card tile seed | Blank artwork mark: JVM seeded the letter tile from the entry title; portable seeded from `""`, so every unbranded entry shared one tile colour on iOS and a per-entry colour elsewhere. | C1 — fixed |
| DV-02 | Card PIN hint | mOTP `pinRequired` reached the renderer visible-or-not by host. | Fixed: the hint waits for the reveal on every host, like the countdown and the expiry warning |
| DV-03 | Card command words | JVM labels localized through `VaultStrings`; portable `commandWord` localized only COPY_TOKEN/EDIT/PIN, the rest always English fallbacks. | C2 — fixed |
| DV-04 | Card command descriptions | REVEAL accessibility text differed (“Reveal for X” JVM vs “Show or hide the code for X” iOS); all command descriptions were English-only on every host (no catalogue keys existed yet). | C2 aligned; C6 — keys added (`compose_card_*_description`), assigned in both resolvers; English fallback on every host until a locale translates them (the phone’s fallback is the same English) |
| DV-05 | Card taps | Tap mode was implemented three times with different gating: Android `NOTHING` still prompted for an mOTP PIN, desktop `NOTHING` was a no-op reachable through a clickable card, iOS `NOTHING` emitted no tap key at all. | C3 — fixed: one `VaultCardTapProjection`; NOTHING emits no tap anywhere |
| DV-06 | Card commands | The PRIVACY command was removed on 2026-12-23; MOVE_UP/MOVE_DOWN exist only on iOS (JVM reorders via drag handles). Documented capability difference, scoped explicitly in the parity test. | C3 — recorded capability difference |
| DV-07 | Reveal model | Android kept its own persisted reveal set and its timeout never ran; the desktop and iOS each had a session set and a timer. | Fixed: the entry's `details_visible` is the only reveal state, `RevealClock` decides when the timeout conceals, and a concealed card can only be moved and revealed |
| DV-08 | Tools-menu labels | Two English catalogues for the same menu items: JVM `VaultTool.label(VaultStrings)` (“Export browser passwords (plaintext)”) vs iOS `VaultSettingsStrings` (“Export passwords as browser CSV…”). They also read different resource keys per locale. | C4 — fixed: one catalogue (`VaultSettingsStrings` defaults + `PortablePageChrome` `compose_*` keys) on every host; `VaultTool.label` and the `VaultStrings` menu fields deleted |
| DV-09 | Tools-menu availability | JVM: callback presence in `VaultActions`. iOS: settings/backups rows filtered to shortcuts minus the `unavailable` set. Same ordering function (`VaultToolMenu.groups`), different entry decisions. | C4 — fixed: availability is the snapshot's `unavailable` set on every host; JVM hosts state it via `VaultTool.unavailablePageKeys(actions)` plus the three JVM-absent keys (`qrCamera`, `qrImageFromTools`, `biometricUnlock`) |
| DV-10 | Settings actions (iOS) | 16 settings rows drawn disabled on iOS (list in the appendix). Some are Android-only concepts; others may be wireable preferences. Each needs a capability decision before wiring — a toggle that stores a protection the app does not apply is worse than a disabled row. | C5 in progress: backup-policy group audited; `separateBackupPassword`, `autoBackupMode`, `backupRetention`, `backupFolder` wired; remaining rows recorded unavailable with reasons in the appendix (language decided there in C17) |
| DV-11 | Dialog chrome | Content is shared (`*Content` composables / portable surfaces), but mounting differs: Android Activities host `ComposeView` dialogs (`ui-foundation/androidMain/ComposeDialogViews.kt`, ~1,900 lines of wrappers), desktop composes dialogs inline, iOS uses the portable surface stack. Back-dismiss behaviour already needed a special rule on Android (`BaseActivity.dismissComposeDialogOnBack`). | C7 in progress: the frame is already one (`SharedDialogFrame` — scrim, sizing, scroll, action order); the remaining divergence is host state discipline (iOS `PortableSurfaceStack`, Android `ComposeDialogHostStack`, desktop ad-hoc state) and Android stack adoption — audited with a migration map in C7, dead wrappers deleted, captures pending (C9); desktop Escape addressed in the frame by C13 (see C13 note) |
| DV-12 | Swift literals | User-visible English still spelled in Swift: quick-unlock label (`ComposeUnlockHost.swift`, `"Unlock with \(biometryTitle)"`), unnamed hardware account (`HardwareOathReader.swift`), first-run restore backup name (`ComposeUnlockHost.swift`), duplicate-issuer title/message and “Add anyway” (`VaultStore.swift`; Android keys `dialog_title_duplicate_issuer` / `button_add_anyway` exist). | C6 — fixed: quick-unlock template (`UnlockWordingResolver.biometricUnlockLabel`), unnamed account (`VaultHardwareStrings`), selected-backup name (`BackupDialogStrings`), duplicate-issuer trio (`VaultControllerStrings`, reusing the phone’s `dialog_*` keys) — no user-visible literal remains at the four sites; the wider Swift census is recorded in C6 |
| DV-13 | Unlock screen | Shared screen, host-supplied heading/quick-unlock label; defaults diverged before (`UnlockStrings` documents one past case). Desktop gained quick-unlock buttons (security key, plus Windows Hello / fingerprint where enrolled); Android/iOS label it differently. | C6 — template single-sourced (sentence in `UnlockStrings`, catalogue face via `UnlockWordingResolver`); C8 — screen-by-screen audit (Android’s modality label recorded there); C8 audit: heading/message now resolve from the catalogue on every host; remaining deltas recorded in C8; desktop platform quick unlock landed after C8 (see the DV-13 note in C6); C15 — password label, hint rule, enrolment checkbox and slot meanings converged (see C15 note) |
| DV-14 | About screen | Same content, different presentation (Android page host, desktop page, iOS surface; dialog only before unlock on iOS) — in-vault presentation has since converged to pages. F-Droid builds add donate links, Play builds do not (`AboutFlavorLinks`) — the one intentional build-dependent difference; needs an explicit decision, not an accident. | C8 — decided: keep the flavor difference (Play set on Play/iOS/desktop, donation extras on Android-FDroid only; mechanism single-sourced in the flavor sets); iOS-only pre-unlock dialog recorded in C8 |
| DV-15 | Settings snapshot | Assembled three times from three fact sources (DV-08/DV-09/DV-10 all read it). Any new row or fact must be added in three places today. | C4 — fixed: assembled once per host (`AndroidVaultSettingsSnapshot.of` on Android, one `settingsSnapshot` in `ComposeMain`, the existing iOS builder) and feeding both the settings page and the tools menu; a new fact is added once per host, in the builder, not per surface |
| DV-16 | Tap-mode vocabulary | Android stored modes include `COPY_BACKGROUND` and `SEND_KEYSTROKES`; the portable model has only REVEAL/COPY/NOTHING, so `PortableTapMode.fromName` folds both specialized copies to COPY (and `storeToken` preserves their spelling when COPY is re-picked). The intent survives vault moves, but the gesture each host performs differs: Android copies in the background / sends keystrokes, desktop and iOS plain-copy. | C3 — accepted capability difference: folding + spelling preservation kept by design; Android performs the specialized gestures inside its guarded dispatch, others plain-copy |
| DV-17 | Appearance | The shared components read a fixed dark palette, so Light and Black changed only the Material parts. Android's window themes and the iPhone's status bar were always dark too. | C10 — fixed |
| DV-18 | Appearance default | A vault that never chose followed the OS on one build and was dark on another; Compose reports no OS setting on Linux, so `system` meant light there. | C10 — fixed: `PortableAppearance.DEFAULT` is dark everywhere; `system` is a stored choice and means dark where the OS reports nothing |
| DV-19 | Dialog language | About 24 `*Strings` values were translated on Android only; the other hosts built them with their English defaults. | C11 — fixed: resolvers generated from the Android faces, in one published language |
| DV-20 | English wording | The shared English and the phone's English were different sentences in the first-run wizard, the Thunderbird import and the appearance dialog. | C11 — fixed and pinned for every mapped field |
| DV-21 | iPhone insets | No host inset the shared page on iOS; Android's Activities do. | C12 — fixed in code |
| DV-22 | Host-only arguments | Shared composables have parameters only one host passes, found by comparing call sites. | C16 — desktop QR rows wired, re-lock label converged, restore preview already converged, camera-preview difference recorded native (see C16 note) |
| DV-23 | Desktop security rows | `panicActions`, `screenPrivacy` and `inputProtection` were drawn enabled on the desktop, their forms saved to the preferences store, and no desktop code read the values: the rows stored a protection nothing enforced. The phone applies all three. | C20 — recorded unavailable in the snapshot (`desktopUnavailableSettingsRows`), so the page and the tools menu agree and the guard pins the list to this plan's appendix |
| DV-24 | First-run language | The language choice existed only inside the vault (the settings page and the tools menu, both behind it), so the first-run wizard — and the restore it offers — was reachable only in the OS language. A user whose OS language is not one of the 31 could not read the screen that asks them to create a recovery password. | C21 — fixed: the shared wizard's welcome step carries the row (`SharedLanguageRow`), wired on Android (`pref_lang`, then the activity recreates) and the desktop (`ui_language`, rewords the open window); the iPhone's Swift wizard is recorded as still absent |
| DV-25 | Language roster | The picker's own list had grown by accretion: Asturian, Catalan, Basque, Galician and Slovak each carried a 132-key translation nobody had volunteered to maintain (upstream andOTP translations), while Thai, Korean and Afrikaans — with more speakers than several of the languages kept — had no locale directory at all, so the row would have offered a language the build could not speak. | C22 — fixed: `ast`, `ca`, `eu`, `gl`, `sk` retired with their resource directories; `th`, `ko`, `af` added with the same key set the other 25 locales carry, and the gaps that pass exposed — `intro_slide2_desc_password` in 24 locales, three `settings_title_tap_*` titles in `hu` — closed; `PortableLocale.CHOICES`, `ChoiceSettingsKind.LANGUAGE`, `SettingsFlowWording.LANGUAGES`, the two `settings_*_lang` arrays, the sandbox stub and the regenerated catalogue move together |

## Chunks

Each chunk is one reviewable change (or a short sequence). Sizes are for the code change
only; macOS/device verification may be gated on runners (restoration plan U0).

### C0 — This register (S) · done with this change

- [x] Inventory the three stacks and file the register above.
- [x] Guard test `scripts/tests/test_ui_convergence_register.py` pins the iOS unavailable-row
  list (appendix) to `ComposeVaultHost.swift`, so the plan and the code cannot drift apart.

### C1 — Card render parity: tile seed + PIN hint (S) · done with this change

- `portableCardContent` passes `fallbackMark = title, fallbackBlankMark = true`, matching
  `vaultCardContent`. No visible change on Android/desktop; iOS blank-mark tiles become per-entry
  seeded.
- `VaultRenderParityTest` gains blank-mark and mOTP fixtures (revealed and concealed).

### C2 — Card command wording parity (S) · done with this change

- `VaultWordingResolver` maps every `VaultCardCommandWord` through the same
  `ComposeLocales` keys `SharedVaultStrings` uses (`compose_copy_content`,
  `compose_copy_account`, `compose_copy_password`, `compose_next_code`,
  `compose_hide_token`, `compose_reveal_token`, `compose_move_up/down`,
  `compose_email_details`, `privacy_hide/reveal`), with JVM-default fallbacks.
- `VaultCardCommandWord` PRIVACY fallbacks aligned to the JVM/resource English
  (“Hide entry details” / “Reveal entry details”).
- JVM REVEAL description aligned to the portable sentence via a new
  `VaultStrings.revealDescription` (assigned in `SharedVaultStrings.of`; no catalogue key
  exists yet, so the English default is used on all hosts — see DV-04/C6).
- `VaultRenderParityTest` compares command keys/labels/descriptions/enabled state for
  equivalent capabilities, explicitly excluding the documented DV-06 keys
  (PRIVACY, MOVE_UP, MOVE_DOWN), in English and German.
- Behaviour change, intentional: iOS card action labels become translated; the JVM REVEAL
  button's accessibility description becomes “Show or hide the code for …” everywhere.

### C3 — One card interaction model (M) · done with this change

DV-05, DV-06, DV-07, DV-16. Decisions taken and implemented:

1. **Single tap rule** (`VaultCardTapProjection`, `ui-contract`): REVEAL always emits a tap;
   COPY emits one only when the card has something copyable; NOTHING emits no tap key and the
   card is not clickable — including on a concealed mOTP card, where the PIN prompt Android
   used to show on a NOTHING single tap is gone (the PIN command remains). Behaviour change,
   Android Compose path only.
2. Both adapters call the projection. Portable emits the semantic key (`reveal`/`copy`);
   JVM keeps `tap`/`doubleTap` transport keys gated by the same projection, because JVM
   dispatch re-reads the mode inside the host guard. `VaultAppearance` now carries
   `tapSingle`/`tapDouble` from the stored selection (`VaultAppearance.from`), so Android and
   desktop get them without new plumbing. `VaultCardTapProjectionTest` (common) and a
   mode×copyable parity test in `VaultRenderParityTest` pin presence and mapping.
3. Android's generation-checked dispatch is unchanged and still re-reads the raw stored mode
   inside the guard — deliberately: that is where `COPY_BACKGROUND`/`SEND_KEYSTROKES`
   (DV-16) are performed. The shared rule governs *whether* a tap is delivered; Android
   remains the only host performing the specialised gestures, other hosts plain-copy. The
   fold-to-COPY + spelling-preservation design in `PortableTapMode` is kept as-is.
4. DV-06 remains a documented capability difference (MOVE portable-only), scoped explicitly in the
   parity test.
- **Done when:** met — one tap projection with common tests; parity test compares
  tap/double-tap presence and semantic mapping for every mode; DV-16 behaviour is the
  documented fold-and-preserve design on every host.

### C4 — One tools menu + one settings snapshot (M) · done with this change

DV-08, DV-09, DV-15. Decisions taken and implemented:

1. **The menu is the shared projection on every host.** JVM hosts build a
   `VaultSettingsSnapshot` and derive the menu through
   `VaultSettingsSurfaces.toolGroups(snapshot, appendDateTime, locale)`, exactly as iOS
   does. `vaultToolGroups` (ui-foundation) does that derivation;
   `VaultView`/`VaultViewHost` take the snapshot, the assigned `VaultSettingsSurfaces`
   and the backup-timestamp flag, and the host publishes them atomically with the frame
   (`render(state, actions, snapshot, surfaces, backupAppendDateTime)`), so a frame and
   the menu it draws cannot disagree. The null-snapshot path (previews/tests) derives
   facts from what is already on screen. Page keys dispatch back through
   `VaultSurfaceCatalogue.toolKey` (plus `settings`/`backups`/`about`).
2. **Labels have one catalogue.** `PortablePageChrome` resolves every settings/tools/
   backups row through the `compose_*` keys (`compose_hardware_oath`,
   `compose_export_encrypted`, `compose_import_uri`, …, with `email_import` and the
   `sshboss_*` pair) over the `VaultSettingsStrings` English defaults. Deleted:
   `VaultTool.label`/`Group`/`available`, the 34 menu fields on `VaultStrings` and their
   `SharedVaultStrings` mappings. `VaultTool` is dispatch-only now (`pageKey()`,
   `invoke`, and `unavailablePageKeys(actions)`). The backups page on Android and desktop
   labels its rows from the same catalogue via `backupRowLabels(appendDateTime)`,
   timestamp state included. Intentional wording change: JVM menu/backups labels now
   use the portable English defaults where they differed (e.g. “Import an
   otpauth:// link…”, “Create backup” → “Export encrypted backup”); locales follow the
   catalogue keys, not the old per-platform ones.
3. **Availability is the snapshot's `unavailable` set.** `toolGroups` filters the
   settings/backups shortcut rows by it and includes the `settings`/`backups` page
   entries only when not unavailable. JVM hosts state unwired callbacks through
   `VaultTool.unavailablePageKeys(actions)` (page keys via
   `VaultSurfaceCatalogue.pageKey`); the JVM-absent `qrCamera`, `qrImageFromTools` and
   `biometricUnlock` rows are always in the JVM set, matching iOS stating them
   unavailable. Callback presence is no longer a menu rule anywhere — on the JVM it is
   only how a host *states* (in snapshot terms) what it cannot do.
4. **One snapshot assembly per host, feeding page and menu.** Android:
   `AndroidVaultSettingsSnapshot.of(context, settings, entryCount, folderPath,
   unavailable)` builds it once; `MainActivityVaultView` publishes it with the frame and
   `SettingsActivity` reuses the same builder for the shared overview facts (its
   Android-only auth/encryption/auto-lock-label reads stay Android's). Desktop: one
   `settingsSnapshot` in `ComposeMain` from the `saved*()` facts plus the lazily-read
   quick-unlock enrollment (fact sources unchanged, card layout included), read by both
   the tools menu and the settings page. iOS already had the reference builder.
   Desktop's `effectiveStrings.backupTimestamp` override is gone — the timestamp word
   comes from the catalogue on every surface that draws it.
5. **Desktop backups-page dispatch fixed along the way.** The page's rows carry page
   keys (`backupExport`, …) but the handler compared them to enum names
   (`EXPORT_ENCRYPTED`), so no backups-page row on desktop ever ran its tool. It now
   translates through `VaultSurfaceCatalogue.toolKey(key)` like `VaultView` does.
6. **Resource consequences.** Three base-only names the old JVM catalogue was the last
   reader of are deleted (`compose_about_app` — the about row now reads the translated
   `about_tab_about`; `compose_backup_timestamp` — superseded by the on/off pair;
   `menu_main_search_fields` — superseded by `settings_title_search_includes`), from the
   base values, the locale generator's `EXTRA_KEYS`, and the sandbox R stub (regenerated;
   `ComposeLocales.kt` is byte-identical). The translated `backup_button_backup` /
   `backup_button_restore` are pinned DORMANT in the string census instead: their locale
   families stay until a separate pruning slice, per that file's policy.
- **Done when:** met — no production `VaultTool.label` caller;
  `VaultToolsTest.menuProjectionMatchesThePortableSurfacesForEquivalentSnapshots` pins
  JVM↔portable menu parity for equivalent snapshots, and `VaultToolMenuTest` pins
  unavailable-row filtering on both pages. Verified in the sandbox (non-authoritative,
  per the Verification section): desktop gate 503 tests (501 passed, 2 skipped),
  ui-foundation gate 419 + 10 host tests, contract sandbox 477 ran / 0 failed, Android
  test sources compile, Python guards 2292 OK (1 skipped), boundaries OK. Gradle and
  on-device runs remain the release gates.

### C5 — iPhone settings actions (L, one group at a time) · in progress

DV-10. For each row in the appendix, first record the iOS capability evidence (does
`VaultStore`/`SharedPreferences` store it? does any iOS code apply it? does a shared flow
exist in `ui-contract`?), then wire or record unavailable-with-reason. Suggested order:
backup-policy rows (the automatic-backup surface already exists on iOS) → vault behaviour →
privacy toggles (record what iOS can actually enforce) → language
(system-settings deep link vs in-app picker decision) → the Android-only
panic row (record unavailable with reason).
- **Done when:** every appendix row is either wired through a shared flow with the store
  applying it, or carries a recorded reason; the appendix list and
  `unavailableSettingsRows` shrink/grow together (guard test).

Progress 2026-12-22 — backup-policy group audited and wired where iOS genuinely applies it;
the other groups' decisions are recorded in the appendix reasons (the rows stay unavailable):

- `backupRetention` — **wired.** New portable surface (`VaultPreferenceSurfaces.backupRetention`,
  validated by `backupRetentionChanges` against the positive shared keep counts) submitted
  through the existing preference-operations path. The host rewrites the remembered
  configuration's keep count and restarts the live session with it, or — with no
  configuration — persists `ui_backup_retention_default`, which the automatic-backup form
  starts from (desktop `applyKeep` semantics). The shared choice 0 ("keep everything") is
  not offered: the configuration record's timing validation (1–100) cannot store it, so
  offering it would store a choice nothing applies.
- `backupFolder` — **wired.** The row opens the folder picker; the host rewrites the
  remembered configuration's destination (new security-scoped bookmark, session restart)
  or remembers the folder for the next configuration.
- `autoBackupMode` and `separateBackupPassword` — **wired to the automatic-backup form.**
  On iOS both facets live only inside that one configuration, so the rows open its shared
  form (turn the mode on/off, resume, or enter a separate password when configuring —
  the routing the desktop already uses for the password row when no configuration exists).
  `new_entries`/`all_edits` collapse into the session's single any-change trigger, as on
  desktop. Recorded limitation: while a configuration is enabled the form is status-only
  for password/folder/retention facets, so changing the password means
  disable-and-forget and reconfigure; retention and folder remain directly changeable
  through their own rows above.
- `backupPasswordSource`, `backupFiles` — **recorded unavailable**
  (appendix reasons): the password source beyond vault-copy
  is not tracked by the iOS configuration; destination-asking is inherent in iOS export
  and the timestamp half is already applied and toggled on the backups page.

Not yet verified on a macOS runner: the Swift changes above are type-consistent with the
existing host patterns but have no local compiler here (same sandbox caveat as C1–C4);
the iOS device build and XCTest jobs remain the evidence.

### C6 — Finish the wording pipeline (M) · done with this change

DV-12, DV-13, DV-04 (localization half). Steps:

1. Add catalogue keys where missing (card command descriptions, quick-unlock template with
   the biometry title, duplicate-issuer strings already exist as Android keys — reuse them),
   regenerate `ComposeLocales`, assign in both resolvers.
2. Replace the four Swift literals in DV-12 with wording from the assigned surfaces
   (`VaultHostWording`/`VaultWordingResolver` values; `HardwareOathReader` already reads
   `VaultSentences.shared.hardwareStrings()` for sibling strings).
3. Unlock screen: hosts pass the same quick-unlock template; desktop either gains the
   button or the absence is recorded as a capability difference in C8's audit.
- **Done when:** no user-visible literal remains at the DV-12 sites (prose-census tests
  stay green) and a translated locale shows no English card/menu/unlock text on iOS;
  verified on a macOS runner, not only in the sandbox.

Outcome (2026-12-22): steps 1–3 done in the sandbox; macOS-runner evidence pending (the
same caveat as C1–C5).

- Catalogue keys added to the base `strings_compose.xml` face: `compose_card_reveal_description`,
  `compose_card_move_up_description`, `compose_card_move_down_description` and
  `compose_card_command_description` (DV-04), `compose_biometric_unlock_label` (DV-13) and
  `compose_backup_new_vault_selected` (DV-12). The duplicate-issuer keys already existed on
  the phone (`dialog_title_duplicate_issuer`, `dialog_msg_duplicate_issuer`,
  `button_add_anyway`); they joined the generator’s `EXTRA_KEYS` so their translations, when
  they land, flow into `ComposeLocales`. Regeneration is byte-identical today: every new or
  reused key is untranslated in all 28 locales, so every host falls back to the same English
  default — the phone’s fallback behaviour, now on the shared faces too. The sandbox R stub
  was regenerated (one new id; the sorted layout renumbers the rest).
- Assigned in both resolvers: the portable `VaultWordingResolver` resolves all four card
  descriptions and the duplicate-issuer trio; JVM `SharedVaultStrings` resolves the reveal
  description (the one description field `VaultStrings` carries; its default now delegates
  to `PortableCardStrings`, so the sentence has one English copy). `BackupDialogWording`
  resolves the selected-backup name and `AndroidBackupDialogStrings` maps it from the new
  resource, keeping the restore-dialog parity guard whole.
- The four DV-12 Swift literals now read shared wording: the quick-unlock label via
  `UnlockWordingResolver.biometricUnlockLabel(title:locale:)` (the sentence lives in
  `UnlockStrings`; `biometryTitle` stays the host’s own proper noun); the unnamed hardware
  account via `VaultSentences.hardwareStrings().unnamedAccount`; the first-run restore name
  via `BackupDialogWording.selectedBackupName` (the iOS picker reports no file name, so the
  shared sentence stands in for one, as the desktop shows the real name); the duplicate-issuer
  trio via `VaultControllerStrings` passthroughs in `VaultStore.ImportOutcome` (the values
  are unchanged, and the app-visible duplicate-issuer UX on iOS remains the shared
  payload-import flow’s sentence).
- DV-13: desktop now has quick unlock on both of its screens. The settings row toggles the
  security-key envelope (PR #307) or, where the OS offers one, the platform method — Windows
  Hello presence + a DPAPI-NG-wrapped secret on Windows, fprintd fingerprint presence + a
  Secret Service-held secret on Linux (TPM sealing was rejected: no biometrics, and a
  machine-bound secret would break the portable vault folder). The lock screen shows the
  platform button (template label, via the shared screen's biometric slot) next to the
  security-key button when a matching platform record is enrolled. Custody honesty: presence
  is OS-enforced, but the secret itself is user-account custody, weaker than a FIDO2 PRF
  secret — recorded in `PlatformUnlockProvider`'s KDoc. Android keeps its fixed
  `biometric_unlock_button` resource on its own authentication view; the shared screen’s
  hosts use the template.
- Wider Swift census (not DV-12 sites), recorded rather than wired: `VaultStore`’s remaining
  store messages are iOS-native (most have no Android twin — Android surfaces its controller’s
  own sentences) and stay host-local English; `BiometricUnlock`’s sentences mirror Android
  biometric resources that carry no translations and no catalogue keys
  (`test_biometric_wording_parity` keeps the twins equal); OfflineOTPKit’s `BackupRestore`,
  `EntryDraft` and `InterchangeAdapter` messages mirror Kotlin/JVM wording from a pure-Swift
  target with no catalogue path (`EntryDraft`’s doc comment records the mirror); the two
  `ComposeUnlockHost` hardware errors and `AppRootViewController`’s picker failure have no
  shared twin. JVM card move/command descriptions stay English: the JVM card offers no move
  commands and takes the generic description from `CardCommandStrings` (the DV-06-class
  capability shape).
- Guard notes: `test_vault_sentences` now counts function-declared formatters as catalogue
  members (the counted-messages guard pins `VaultControllerStrings`’ lambda formatters by
  name, so `duplicateIssuerMessage` arrives as a function); the quick-unlock template’s
  English lives in `UnlockStrings`, keeping `UnlockWordingResolver` prose-free for the
  shared-prose census.

### C7 — Dialog chrome parity (M) · in progress

DV-11. Content is shared; converge the frame: dialog sizing/scroll, scrim/back behaviour
(Android's `dismissComposeDialogOnBack` rule ported as a documented expectation for the
other hosts), and progressive replacement of `ComposeDialogViews` wrappers with the same
`PortableSurfaceStack` discipline iOS uses. Verify with `scripts/compare_ui.py` captures
per host (synthetic vaults, matched state) before/after each migrated dialog family
(confirmations first, then choice/boolean settings — restoration plan U5).

Audit outcome (2026-12-22): the frame half of DV-11 is already converged; the host half is
mapped below and migrated only where the sandbox can prove it. C7 stays in progress.

- **Frame (converged already).** Every shared dialog draws through `SharedDialogFrame`
  (commonMain): its own scrim (tap-outside dismisses), width/height caps and bounded scroll
  from `SurfaceRowMetrics`, one status line, confirm/dismiss as `ForestTextAction` in that
  order, busy gating confirm only. `test_shared_dialog_frame.py` pins the shape (no Material
  `AlertDialog`/`TextButton` anywhere in ui-foundation; every dialog file draws the frame or
  routes to one that does). What differs per host is therefore not the dialog’s look but who
  owns its lifecycle.
- **Host state discipline (the remaining divergence).** iOS: one composition owned by
  `PortableVaultPresentation`; `PortableSurfaceStack` holds the page and dialog slots with
  epochs and tickets (stale-callback and refusal routing), pinned by the new
  `PortableSurfaceStackTest`. Android: per-dialog `ComposeDialogHost` wrappers attached to
  the Activity decor over `ComposeDialogHostStack`; each call site owns show/dismiss and its
  listeners. Desktop: ad-hoc request/boolean state in `ComposeMain`, composed inline.
  Sizing, scroll and scrim come from the shared frame on all three; window size is the
  platform’s own (C9 captures).
- **Back rule (documented expectation, ported).** Back/Escape closes the dialog on top and
  nothing else runs; with no dialog open the host keeps its own back behaviour. Android
  implements it (`dismissComposeDialogOnBack` first in every overriding Activity, inherited
  from `BaseActivity` otherwise — pinned in `test_shared_dialog_frame.py`); the portable
  stack states it as slot semantics (a null surface update dismisses only the dialog slot —
  pinned by the C7 stack tests). `SharedDialogFrame`’s KDoc claimed an
  `OnBackPressedCallback` that Android deliberately does not register (no
  `androidx.activity` dependency by design); corrected to name the real rule. Desktop has no
  Escape handling today — closing “the top” dialog needs the stack’s precedence to be
  well-defined first, so it is gated on the desktop adoption below rather than hacked onto
  boolean state.
- **Android wrappers: census + dead-code removal.** All 58 host classes in
  `ComposeDialogViews.kt` were counted against every call site. Two had no mount point and
  were deleted: `CheckboxConfirmationComposeView` (its `ConfirmationSurface.Option` variant
  has no producer on any host; the variant stays in the shared API) and
  `PreferencesImportComposeView` (superseded by `PreferencesImportFlowComposeView`, which
  mounts the same surface). `MultiChoiceSelectionComposeView` looked dead by the same count
  but is the live base class of `CredentialExportSelectionComposeView`. Roster guards updated
  to pin the absences.
- **Migration map (recorded, not yet executed).** Confirmations first: the five
  `DeleteConfirmationComposeView` sites (`MainActivityImportExport` ×3, `AboutPageHost`,
  `EntryActionDialogs`) plus `HideableNoticeComposeView` already forward to
  `ConfirmationSurfaceContent`; adopting the stack on Android means Activities publish
  `PortableSurfaceState` into a host-owned stack and one decor-attached host renders the
  slot, replacing per-site fields and listeners — then choice/boolean settings
  (`BooleanSettingsComposeView`, `ChoiceSettingsComposeView`,
  `SingleChoiceSelectionComposeView`, same forwarding
  shape). Desktop adoption: replace `ComposeMain`’s per-dialog request state with the same
  stack (which also defines Escape precedence). Both migrations change lifecycle behaviour
  (lock/background dismissal, listener ordering) that only device captures can evidence:
  `scripts/compare_ui.py` needs matched synthetic-vault captures per platform, none exist in
  the repo yet, and the sandbox has no renderer — so the migrations are recorded here rather
  than landed blind. C9 owns the captures.
- Sandbox evidence: stack-discipline tests and the Android host seam type-check pass; no
  rendering evidence (the same caveat as C1–C6).

### C8 — Unlock & About audit (S) · done with this change

DV-13, DV-14. Screen-by-screen table (heading, message, actions, links, presentation as
page vs dialog) for Android/desktop/iOS from current builds; each difference gets a chunk
or a recorded reason. Decide the F-Droid/Play About-links difference explicitly.

Audit outcome (2026-12-22): both screens audited code-side on all three hosts; every
difference below is fixed, given a chunk, or recorded keep-with-reason. No rendering
evidence (the same sandbox caveat as C1–C7).

**Unlock screen.** Presentation is converged: a full-window page on every host (Android
Activity content, desktop window content, iOS full-screen composition), never a dialog.
Heading and message were the remaining wording divergence: both strings are translated in
all 30 locales on the phone (`auth_activity_title`, `auth_msg_authenticate`) but were
missing from the generated catalogue, so iOS and desktop showed English in every locale.
Fixed: both keys joined the catalogue (`EXTRA_KEYS`; regeneration adds them in 30 locales),
`UnlockWordingResolver` assigns them, and the desktop projection now starts from the
resolver’s face (ComposeMain passes `DesktopStrings.locale`), keeping its three
VaultStrings-owned overrides. German assertions pin the wiring. Remaining recorded
differences, each with its reason:

- Password label: Android’s own credential field says “Password”
  (`auth_hint_password`, translated ×30); the shared field says “Vault password”
  (`compose_password_label`, translated in no locale — every host falls back to English).
  Converging means either changing the shared wording or waiting on translations of the
  shared key; recorded, not silently changed (future chunk: localization of the compose
  face). *(C15 note: converged on the phone's translated word.)*
- Biometric quick unlock: desktop draws the button too now — the security-key dialog off
  the quick-unlock slot, and the platform button (Windows Hello / fingerprint) off the
  biometric slot with the template label when enrolled (see the DV-13 note in C6); Android
  uses its dedicated slot and fixed modality label, iOS the template slot (C6). Recorded
  under DV-13.
- Lock-screen biometric enrollment checkbox: Android only (its credential field hosts the
  option); iOS/desktop enroll from settings. Recorded host convenience; converging means
  growing the slot on the other hosts (deferred). *(C15 note: the iPhone now carries the
  checkbox on both phones' lock and first-run screens; the desktop still enrols from
  settings.)*
- Hint line: iOS shows the vault folder path; Android/desktop pass no hint. Host-local
  information, recorded. *(C15 note: every host now shows the vault folder path.)*
- The `onSecurityKeyUnlock` slot is passed by no host today (dormant in the shared
  screen); recorded so a future host either wires it or deletes it deliberately.
  *(C15 note: wired on every host, and the duplicate hardware slot deleted.)*

**About screen.** In-vault presentation is converged: a page over the vault on every host
(Android `AboutPageHost`, desktop page over the vault, iOS stack page) — the register’s
former “desktop dialog/page” is stale. Content is the generated catalog (`AboutInfo` from
`shared/about/content.json`) plus host extras; link labels are English on every host
(content.json carries one label per link), so localizing them would be a schema change to
the catalog generator, recorded as such. Differences:

- **Flavor links — decided: keep.** F-Droid builds add two author-donation links
  (`AboutFlavorLinks.extras()`, fdroid source set); Play builds add none, and iOS/desktop
  (no flavor, no donation channel) show the catalog only — the Play set. This is the one
  intentional build-dependent difference: Play’s distribution terms restrict directing
  users to external donation mechanisms, F-Droid’s do not. The gate is already honest —
  flavor extras are trusted exactly as catalog links are (shipping them is the vetting) —
  and the mechanism is single-sourced in the flavor source sets. Donation labels are
  English literals in the fdroid set, uniform with the catalog’s English labels.
- Pre-unlock About: iOS only (a dialog over the lock screen); Android and desktop reach
  About after unlock. Recorded; converging means a shared-screen About slot plus wiring on
  two hosts (future chunk, needs a device pass).

### C10 — One appearance (M) · code done 2026-12-23

DV-17, DV-18. `shared/theme/forest.json` generates one `ForestColors` value per scheme, and
`ForestPalette` reads the active one in composition. The same file generates the Android window
colours and the UIKit host palette, so a window cannot be painted in a scheme its content is not.

- Two light colours were below 4.5:1 on their background and were darkened; a guard now computes the
  contrast of every scheme.
- QR code black and white is the only colour allowed outside the theme.
- **Behaviour change:** a phone or a vault that never chose an appearance now opens dark instead of
  following the OS. Reading the default stores nothing.
- Not verified: rendering on any platform.

### C11 — One set of words (M) · code done 2026-12-23

DV-19, DV-20. The Android face (`app/.../ui/Android*Strings.kt`) is the only place a field is tied to
a resource. `scripts/generate-shared-wording.py` turns it into `XWording.of(locale)`; shared
composables default to that, and `SharedWordingLocale` carries the language each host publishes at
start-up. A dialog opened without explicit words is therefore in the user's language, not English.

- Four fields keep their shared default on purpose; `KEEP_DEFAULT` in the generator gives the reasons.
- Every mapped field's English default must equal the phone's English. Fourteen did not. The phone's
  sentence won, except where the shared one said more: the password step still warns that a forgotten
  password cannot be recovered, now on Android as well.
- The catalogue copied `<b>` tags the phone never shows. They are dropped now, and two translations
  that had escaped them, and so showed them on the phone, are repaired.
- Not covered: values with no Android face (mainly manual entry, reorder, camera and
  hardware enrolment) are the shared English on every build.

### C12 — iPhone safe area (S) · code done 2026-12-23

DV-21. `SafeAreaPage` insets the vault, the secondary pages and the lock screen by the system bars and
the cutout. Dialogs stay outside it, so their scrim still covers the window. Not verified: no iOS build
has compiled it.

### C13 note — Desktop dialogs: Escape landed in the frame (2026-12-25)

DV-11's remaining desktop gap was Escape: in-window dialogs had no window to answer back, so
Escape fell through to the page behind. `SharedDialogFrame` now takes focus like
`SharedPageNavigation` does for pages and answers Escape with its own `onDismiss`, consuming
the key — on every host that has one, so "back closes the top dialog and nothing else runs"
finally holds on the desktop too. What did not land: replacing `ComposeMain`'s per-dialog
state with the one stack (C13's other half) and the Android stack adoption (C14). Both still
wait for C9 captures, because they change lifecycles only a device can evidence. Dialogue
state that already goes through `VaultModalNavigation` keeps its mutual-exclusion rules.

### C15 note — Unlock details converged (2026-12-25)

DV-13's recorded deltas, closed in code:

- **One password label.** The shared field's English-only "Vault password"
  (`compose_password_label`, translated in no locale) is gone from the catalogue, the base
  resources and both resolvers; every host now resolves the phone's `auth_hint_password`
  ("Password", translated in all 30 locales), with that sentence as the shared default.
- **One meaning per slot.** The `onHardwareUnlock`/`quickUnlockLabel` pair is deleted: it
  meant the security-key dialog on Android and the desktop but the biometric prompt on the
  iPhone. The iPhone's quick unlock now travels `onBiometric` with its template label, and
  the security-key dialog is `onSecurityKeyUnlock` on every host, labelled by the value's
  `securityKeyUnlockAction` (the phone's `hardware_unlock_button` sentence, replacing the
  iPhone's longer English). `StartupSurface.Unlock` drops both deleted parameters.
- **One hint rule.** The lock screen shows the vault folder path on every host: the iPhone
  already did; Android and the desktop now pass theirs too.
- **The enrolment checkbox is on both phones.** The iPhone's lock and first-run screens carry
  the same "Enable Biometric Unlock" checkbox Android has, wired through `UnlockActions`
  (`unlock`/`create` gained the enrolment choice); Swift enrols only after the password that
  opened the vault, with the store re-verifying it, as on Android. The desktop still enrols
  from its settings page — recorded host convenience, unchanged.
- Not verified: no device or macOS run; the Swift half is type-consistent by inspection and
  rides the iOS CI lane, as in C5/C6.

### C16 note — Host-only arguments: what landed and what stayed native (2026-12-25)

DV-22's comparisons, settled one by one:

- **Link-import scan/image actions — desktop rows wired.** The desktop backups page's
  "Scan an otpauth:// QR code…" and QR-image rows drew enabled but invoked null callbacks, so
  tapping them did nothing. Both tools now open the one import dialog with the source chosen
  (camera form up via `UriImportFlowContent`'s `initialCamera`, or the image picker open).
  The JVM tools-menu exclusion is unchanged (the rows fold into `IMPORT_URI` there), as on
  Android, whose page rows already scan/pick directly.
- **Camera preview vs immediate import — recorded native difference.** A camera scan imports
  immediately on Android and the iPhone (the dialog has already handed off to the scanner);
  the desktop previews the capture in the dialog (`imageReady` → confirm) because its camera
  form is in-window. The image-pick preview-confirm is the same on all three. Converging the
  camera path means holding a scanned payload for a confirm tap on the phones; left as the
  recorded DV-22 remainder, not silently changed.
- **Restore preview — already converged.** Every host previews the entry count before
  confirming (portable `previewCount` row, desktop/Android `TransferSurface.Restore` count,
  iOS `previewRestore()`); no argument was missing. Recorded here so the item closes.
- **Re-lock label — converged.** The portable preference face said "Lock immediately when
  backgrounded"; it now defaults to the phone's sentence ("…when app is backgrounded or
  minimized", already the JVM dialog's default) and resolves `compose_auto_lock_relock` from
  the catalogue like the other hosts.
- **Busy/warning lines — converged where a fact exists.** The portable page passes surface
  busy/message; Android's page passes its task busy and notice. The desktop page has neither
  fact today (its work runs in dialogs over the page, and its settings snapshot carries no
  message), so it passes none — recorded, not invented.

### C17 note — The iPhone's disabled settings rows are decided (2026-12-25)

DV-10's done-when is "wired, or recorded unavailable with a reason". The appendix now records
a reason for every row still drawn disabled, including the last undecided one:

- **`language` — decided: recorded unavailable.** The app bundle declares no localizations
  (no `.lproj` resources; `Info.base.plist` names only the development region), so iOS shows
  no per-app language picker to deep-link to, and the shared wording already follows the
  phone's preferred languages through the catalogue. An in-app picker would need the locale
  published into `SharedWordingLocale` and the portable surfaces rebuilt on change — a real
  feature, not a row wiring. Revisit if the bundle ever declares localizations.

The other six rows' reasons stand as recorded in C5 (panic trigger, screenshot/switcher
protection and accessibility blocking have no iOS enforcement; the vault-behaviour form's
minimize-on-copy cannot be performed; the password-source and backup-files facets live inside
configurations the iOS host already routes to). No toggle on the iPhone stores a protection
the app does not apply.

### C19 note — the translation gap, measured (2026-12-25)

The row said "needs translators" without saying how much. Re-measured against the tree:

- **370** `compose_*` base words exist in the base catalogue — 335 in `strings_compose.xml`, 27 in
  `strings_settings.xml`, 8 in `strings_main.xml`.
- **7** of them are translated in **all 28** locale directories (`compose_auto_lock_save`,
  `compose_backup_confirm_password_field`, `compose_backup_mode_title`, `compose_cancel`,
  `compose_counter_label`, `compose_email_password_field`, `compose_sshboss_confirm_field`).
  **0** are translated in some locales but not all — the translations arrive as one set.
- **363** are English in every locale. They cannot be closed by reuse: 17 of them have an
  English twin elsewhere in the base resources, and **no** locale translates any of those twins,
  so there is no existing human translation for a locale to inherit. Every remaining word needs a
  translator; nothing in the code can derive it.

What *is* closed is the envelope around the gap, so a translator's work and a typo cannot be
confused:

- `test_compose_translations.TRANSLATED` pins the seven-word set, so the gap cannot quietly grow or
  shrink without the census saying so.
- New: `scripts/tests/test_compose_catalogue_keys.py` starts from the 175 literal lookups in the
  shared and host sources and requires each key to exist in the base resources (a `<string>`, or an
  indexed item of a `string-array`). Without it, a key spelled wrong resolved to null in every locale,
  so every Compose screen silently showed the English default while the phone — which asks its own
  `R.string` ids — showed nothing wrong at all. The array half is pinned too: the appearance words are
  looked up as `settings_entries_theme_0..2` while the phone stores one `string-array`.
- The generator drift check (`test_compose_locales_generation.py`) still fails any hand edit, so a
  translation lands in `values-*` and is copied — never typed into `ComposeLocales.kt`.

### C20 note — the desktop's three inert security rows (2026-12-25)

The iPhone's rows were decided in C17. The desktop had the same failure in a different shape: three
rows drew enabled and accepted a save, and nothing on the desktop acted on what they stored.

Evidence, from the tree rather than from the row list:

- `DesktopSettingsFlows.kt` built the three forms (`panicActions`, `screenPrivacy`,
  `inputProtection`) from `VaultController`'s `saved*` getters and wrote them back through the
  `trySave*` setters; those getters had **no reader anywhere else** in `desktop/src/main` or
  `desktop-compose/src/main`. On Android the same six preferences are read by
  `ScreenshotPolicy`, `PanicResponderActivity`, `AuthenticateActivity` and `Tools` — so the rows are
  real on the phone, which is exactly why the desktop copy looked real too.
- The save path asks for the native effect (`BooleanSettingsEffects.refreshScreenPrivacy`) and the
  desktop's completion arm discards it: there is no `FLAG_SECURE` to re-apply on a JVM window.
- The facets that *are* applied on the desktop are wired elsewhere, and stay: lock on background
  (the auto-lock row → `trySaveRelockOnBackground`, read by the window-deactivation handler),
  minimize on copy, focus search on start, hide global timeout, tap-to-reveal double.

Decision: the three rows are marked unavailable rather than removed or silently left inert. The
stored values stay readable and exportable — an import or an earlier build may have written them,
and the preferences catalog still carries their keys — and the snapshot's `unavailable` set is the
mechanism that already exists for "this host cannot act on it yet": the shared projection leaves the
row out of the tools menu and the shared renderer draws it disabled, so a tap cannot reach the form.
A facet that a later build implements leaves the set in the same change that applies it.

Where the list lives: `desktopUnavailableSettingsRows` in
`desktop-compose/.../DesktopSettingsAvailability.kt`, passed once into the settings snapshot in
`ComposeMain`. `scripts/tests/test_desktop_settings_availability.py` pins it to the appendix below,
requires each key to be a settings-page row in `VaultSurfaceCatalogue`, requires the snapshot to be
built from the constant, and requires the reason block in the source to name every key — the same
two-way shape the C17 guard gives the iPhone, so a row cannot become unavailable quietly, and a row
that gets wired cannot stay in the list.

What this does *not* prove: that the desktop "cannot" in perpetuity. It records today's platform
facts (no Guardian Project trigger receiver, no window-flag screenshot blocking, no accessibility or
autofill integration) and makes the page say so.

### C22 note — the language roster (2026-12-27)

The picker's list was not a decision anyone had made; it was the set of translations the project had
inherited and then kept. Five of them — Asturian (`ast`), Catalan (`ca`), Basque (`eu`), Galician
(`gl`) and Slovak (`sk`) — are retired by this chunk, and Thai (`th`), Korean (`ko`) and Afrikaans
(`af`) replace them. German was already there (`values-de`, 133 keys) and is unchanged.

What one roster row costs, so the next edit is not a guess:

- **A locale directory is a translation, not a registration.** `app/src/main/res/values-*/` beside
  the base `values/` is the only place a translation lives (chunk 1 inventory §4). A tag in the
  picker with no directory behind it would resolve to English and say so to nobody.
- **The seven files per locale.** The 28 locales each carry the same 133 keys in the same
  `strings_{about,auth,backup,compose,intro,main,settings}.xml` faces. `th`, `ko` and `af` were
  authored to that set rather than to a smaller one, so the first-run wizard, settings, backups,
  authentication, the about tab and the seven catalogue words are all present, and everything else
  falls back to English exactly as it does for the other 25 translated locales (C19 measures that
  gap: 7 of 370 `compose_*` words are translated in every locale).
- **Six places state the list, and they must agree.** The two paired Android arrays
  (`settings_values_lang` / `settings_entries_lang`), `PortableLocale.CHOICES` (the shared rows and
  their native names), `ChoiceSettingsKind.LANGUAGE` (the stored vocabulary — pinned to the values
  array by `test_shared_appearance_settings_flow.py`), `SettingsFlowWording.LANGUAGES` (the words the
  settings dialog shows), the sandbox's `Checks.kt` stub of the same arrays, and the generated
  `ComposeLocales` (rebuilt by `scripts/generate-shared-compose-locales.py`, never hand-edited).
  Order is the display order and matches on all of them: codepoint order of each language's own name,
  the system row first.
- **Retiring one is the reverse, and it is not just a deletion.** The five directories went, and the
  same six statements lost their rows; `ComposeLocales` was regenerated, which is what actually stops
  a retired language from rendering (the catalogue, not the picker, is what the desktop and the
  iPhone read). A stored `pref_lang`/`ui_language` value naming a retired language is not reset:
  `PortableLocale` still normalizes it and the catalogue returns null, so the build shows English —
  the same fallback a language that never had a directory gets.

- **"Complete" means the same keys, and it is now checked, not remembered.** Adding `th`/`ko`/`af`
  measured the existing 25: every one of them was a key short. `intro_slide2_desc_password` — the
  first-run line that says the recovery password cannot be recovered — was present in `bg`, `fa`,
  `hi` and `sr` and absent from the other 24, and `hu` was also missing the three
  `settings_title_tap_*` titles. All 28 now carry one 133-key set, and
  `scripts/tests/test_locale_key_parity.py` pins it: the locales must agree on their key set, may
  only name keys `values/` names, must keep every format handle their English values have, must
  escape apostrophes as `\'`, and must parse as XML. The guard is what makes the next locale edit
  cheap — a missing key is a failing test rather than a screen that silently speaks English.

**The translations are machine-authored, and that is recorded here rather than implied.** The Thai,
Korean and Afrikaans text in this change was written by the agent that made it against the English
source, not by a native-speaking translator; so were the `intro_slide2_desc_password` lines added to
the 24 locales that lacked them and the three Hungarian tap titles. The 7 catalogue words and the
126 other keys agree with each other by construction (`test_compose_translations` enforces the
shared-English rule and the format handles), but idiom, tone and terminology need a native review
before this is called finished.
Nothing here verifies that a translation reads well — only that it exists, parses, keeps its
placeholders and does not contradict itself.

What this does *not* prove: that `th`/`ko`/`af` render correctly on a device (no aapt, Gradle or
emulator was run), nor that any removed language is gone from an installed build's picker until it is
rebuilt — a stored choice keeps working, degrading to English.

### C21 note — the first-run language row (2026-12-27)

The choice already existed twice — the settings page's `language` row (Android `SettingsActivity`,
desktop `ComposeMain`) and the tools menu's `LANGUAGE` entry — and both are behind the vault. First
run is therefore the one screen where the app cannot be reworded by the person reading it, and it is
the screen that asks for the recovery password. On a device whose OS language is not one of the 31
the picker offers, that page is unreadable and the way out of it is a settings page that is equally
unreadable, one vault too late.

What landed:

- **One row, one list.** `ui-foundation/.../unlock/SharedLanguageChoice.kt` owns the row
  (`SharedLanguageRow`), its words (`settings_title_lang`, `settings_lang_sys_default` through the
  catalogue, so it speaks the current language) and the rows themselves: `PortableLocale.CHOICES`,
  the same list and order the settings dialog offers. Language names stay native and untranslated —
  the one label a person must recognise in a language they do not read. `SharedLanguageChoice`
  compares by normalized tag, so a stored `pt_BR`, a BCP-47 `pt-BR` and a legacy `iw`/`he` pair all
  land on the same row; anything unknown shows the system row, which is where the wording falls
  back anyway.
- **A host supplies storage, not a list.** `SharedLanguageSelection` is the stored value plus the
  sink. Android writes `pref_lang` (`Settings.setLocale`) and recreates the activity, exactly as
  saving the same choice in settings does; the desktop writes `ui_language` through
  `VaultController.trySaveLanguage` and rewords the open window through
  `DesktopStrings.applyLanguageChoice`, so the wizard switches in place and the vault it creates
  keeps the choice. The row disables itself while the step is provisioning, so a language switch
  cannot race the task that owns the store it writes to.
- **Optional everywhere else.** `SharedSetupWizardScreen(..., language = null)` and
  `StartupSurface.Setup(..., language = null)` keep the wizard unchanged for a host that cannot save
  a language. The iPhone's first-run wizard is still a Swift screen (it does not mount
  `SetupWizardState`), so iOS is unchanged by this chunk and its language row stays recorded
  unavailable in C17.

What this does *not* prove: that a translated row reads well in all 28 locales — the two keys it
uses are already translated, but 327 other `compose_*` words are still English (C19) — nor anything
about actual rendering, which the sandbox gate cannot execute. The foundation tests
(`SharedLanguageChoiceTest`) and the whole Kotlin sandbox gate passed; no device, Gradle or iOS
build was run here.

### C9 — Visual verification pass (S, after C1–C8)

Capture the named screens (locked, empty vault, populated vault, settings, backups, editor)
per platform with `scripts/compare_ui.py`'s comparator at its current threshold, and file
the remaining pixel differences as register entries. This is the acceptance evidence that
“looks the same” is true, beyond contract parity.

## Order and dependencies

C0–C2 land together as the first slice. C3 and C4 are independent of each other; C4 is a
prerequisite for finishing C5 cleanly (wired rows must appear in the one menu). C6 is
independent but its iOS half needs a macOS runner. C7/C8 audits can run any time; C9 last.
C3 step 1 (tap decision) and C5 capability audit are the two places a human decision is
required before code — both are called out above rather than buried in a diff.

## Verification

| Check | Command | What it proves here |
| --- | --- | --- |
| Boundaries | `python3 scripts/check_shared_boundaries.py` | Module edges unchanged |
| Python guards | `python3 -m unittest discover -s scripts/tests -p 'test_*.py'` | Source ratchets incl. this register |
| UI sandbox | `bash scripts/kotlin-sandbox/compile-ui.sh` | `ui-contract`/adapter/host Kotlin type-checks against stubs and the JVM presentation tests (incl. `VaultRenderParityTest`) run — **not** Compose rendering, Gradle, Android or iOS builds |
| JVM adapters | `bash scripts/kotlin-sandbox/compile-jvm-adapters.sh` | Adapter sources + tests against stubs |
| Gradle (CI) | `:jvm-adapters:test`, `:desktop:test`, `:app:testFdroidDebugUnitTest` / `testPlayDebugUnitTest` | Real compilation and unit tests |
| iOS (macOS CI) | iOS workflow device build + XCTest jobs | Swift/Kotlin-Native compilation; sandbox runs do not cover this |
| Visual | `python3 scripts/compare_ui.py captures/android captures/desktop captures/ios` (procedure: `docs/visual-captures.md`) | Pixel parity of captures (C7/C9) |

Last sandbox run recorded for this tree (2026-12-27, `57583f7`; no Gradle, no Android SDK, no macOS):
Python guards 2,280 tests OK (PyYAML required; Pillow and a Kotlin toolchain, both installed here,
turn skips into passes); `compile-ui.sh` 40 foundation common + 422 presentation-adapter + 10 desktop
host tests passed with every host seam type-checked; `compile-jvm-adapters.sh` 797 passed;
`compile-desktop.sh` 476 (473 passed, 3 skipped artwork assumptions); `run.sh` passed 437 contract
tests, the core/app source list, and rasterised all 466 bundled marks; `compile-android-tests.sh`
type-checked 23 instrumentation files without executing any. C20's own guard is 6 of those Python
tests (`test_desktop_settings_availability.py`); the desktop snapshot it pins is type-checked by
`compile-ui.sh` and drawn only in a real Compose run, which none of these lanes perform.
These are the sandbox numbers only — the Gradle, iOS and visual lanes above are still
unrun for this tree, and no captures exist, so C7's host-discipline migrations stay gated.

## Appendix: desktop unavailable settings rows (C20)

These keys are exactly `desktopUnavailableSettingsRows` today; the guard test
(`scripts/tests/test_desktop_settings_availability.py`) keeps the two lists equal. As a later chunk
implements a facet, remove its row from both places in the same change. The C20 note records the
platform evidence behind these decisions; the phone applies every one of them.

- `panicActions` — the trigger is Android's Guardian Project intent, answered by `PanicResponderActivity`; no desktop window sends it, so the wipe/reset choices would never run.
- `screenPrivacy` — screenshot blocking and app-switcher hiding are `FLAG_SECURE` window flags on Android with no Compose Desktop equivalent; lock-on-background is applied here and keeps its own auto-lock control.
- `inputProtection` — blocking accessibility services, blocking autofill and unlocking after autofill are Android platform integrations; a JVM window neither inspects accessibility services nor receives system autofill.

## Appendix: iOS unavailable settings rows (C5)

These keys are exactly `ComposeVaultHost.unavailableSettingsRows` today; the guard test
keeps the two lists equal. As C5 wires a row, remove it from both places. Each remaining
row carries the reason it is unavailable rather than wired; the C5 section records the
capability evidence behind these decisions.

- `panicActions` — the Android panic trigger and its wipe/reset actions have no iOS trigger path, and no iOS code applies them.
- `screenPrivacy` — iOS cannot block screenshots, and app-switcher hiding has no iOS application here; relock on screen-off already exists as the auto-lock surface's relock option.
- `inputProtection` — blocking accessibility services and autofill are Android platform concepts with no iOS equivalent or enforcement.
- `vaultBehavior` — focus-search-on-start and hide-global-timeout are already stored, applied, and editable in the iOS card-layout form; minimize-on-copy cannot be performed on iOS, so the shared three-field form cannot be honored whole.
- `backupPasswordSource` — the iOS configuration distinguishes vault-copy from password only; whether a password is the vault password or a separate one is not tracked, and both are entered in the automatic-backup form, so the three-way source choice cannot be represented faithfully.
- `backupFiles` — asking for a destination is inherent in iOS export, which always presents the document picker; the append-timestamp half is already stored, applied, and toggled on the backups page.
- `language` — decided (C17): the bundle declares no localizations, so iOS has no per-app language picker to deep-link to; the shared wording already follows the preferred languages through the catalogue. An in-app picker needs locale republication into the shared surfaces, not a row wiring.
