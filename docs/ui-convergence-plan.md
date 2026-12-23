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
| Android controller | Android (`:app`) | `AndroidVaultController.composeFrame` — deliberately *not* the presenter (see its class comment: per-entry persisted reveal, details-visible gate, generation-checked frame) | `VaultCardState` via the same `VaultProjection` | `AndroidCardCommand` → `dispatchFrameCommand`, re-resolving the entry under `MutationLock` |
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
   prompts, NFC/USB transports, Android KeyStore/panic/broadcast concepts and window/pointer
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
| DV-02 | Card PIN hint | mOTP `pinRequired` reached the renderer visible-or-not by host: JVM passed `pinVisibleWhenConcealed = true`, portable the default `false`. | C1 — fixed |
| DV-03 | Card command words | JVM labels localized through `VaultStrings`; portable `commandWord` localized only COPY_TOKEN/EDIT/PIN, the rest always English fallbacks. | C2 — fixed |
| DV-04 | Card command descriptions | REVEAL accessibility text differed (“Reveal for X” JVM vs “Show or hide the code for X” iOS); all command descriptions are still English-only on every host (no catalogue keys exist yet). | C2 aligned; localization in C6 |
| DV-05 | Card taps | Tap mode is implemented three times (Android `dispatchCardTap`, desktop `VaultPresenter.dispatchTap`, iOS `tap()` in `portableCardContent`) with different gating: Android `NOTHING` still prompts for an mOTP PIN, desktop `NOTHING` is a no-op reachable through a clickable card, iOS `NOTHING` emits no tap key at all. | C3 |
| DV-06 | Card commands | PRIVACY exists only on JVM (Android per-entry concealment); MOVE_UP/MOVE_DOWN exist only on iOS (JVM reorders via drag handles). Documented capability difference, but the parity test must scope it explicitly instead of ignoring `actions` entirely. | C3 |
| DV-07 | Reveal model | Android: per-entry override map + persisted per-entry key + own hide tasks. Presenter/iOS: one reveal set against a global timeout. This is the blocker recorded in `AndroidVaultController` for adopting `VaultPresenter`. | C3 |
| DV-08 | Tools-menu labels | Two English catalogues for the same menu items: JVM `VaultTool.label(VaultStrings)` (“Export browser passwords (plaintext)”) vs iOS `VaultSettingsStrings` (“Export passwords as browser CSV…”). They also read different resource keys per locale. | C4 |
| DV-09 | Tools-menu availability | JVM: callback presence in `VaultActions`. iOS: settings/backups rows filtered to shortcuts minus the `unavailable` set. Same ordering function (`VaultToolMenu.groups`), different entry decisions. | C4 |
| DV-10 | Settings actions (iOS) | 16 settings rows drawn disabled on iOS (list in the appendix). Some are Android-only concepts; others may be wireable preferences. Each needs a capability decision before wiring — a toggle that stores a protection the app does not apply is worse than a disabled row. | C5 |
| DV-11 | Dialog chrome | Content is shared (`*Content` composables / portable surfaces), but mounting differs: Android Activities host `ComposeView` dialogs (`ui-foundation/androidMain/ComposeDialogViews.kt`, ~1,900 lines of wrappers), desktop composes dialogs inline, iOS uses the portable surface stack. Back-dismiss behaviour already needed a special rule on Android (`BaseActivity.dismissComposeDialogOnBack`). | C7 |
| DV-12 | Swift literals | User-visible English still spelled in Swift: quick-unlock label (`ComposeUnlockHost.swift`, `"Unlock with \(biometryTitle)"`), unnamed hardware account (`HardwareOathReader.swift`), first-run restore backup name (`ComposeUnlockHost.swift`), duplicate-issuer title/message and “Add anyway” (`VaultStore.swift`; Android keys `dialog_title_duplicate_issuer` / `button_add_anyway` exist). | C6 |
| DV-13 | Unlock screen | Shared screen, host-supplied heading/quick-unlock label; defaults diverged before (`UnlockStrings` documents one past case). Desktop has no quick-unlock button; Android/iOS label it differently. | C6/C8 |
| DV-14 | About screen | Same content, different presentation (Android page host, desktop dialog/page, iOS surface). F-Droid builds add donate links, Play builds do not (`AboutFlavorLinks`) — the one intentional build-dependent difference; needs an explicit decision, not an accident. | C8 |
| DV-15 | Settings snapshot | Assembled three times from three fact sources (DV-08/DV-09/DV-10 all read it). Any new row or fact must be added in three places today. | C4 |
| DV-16 | Tap-mode vocabulary | Android stored modes include `COPY_BACKGROUND` and `SEND_KEYSTROKES`; the portable model has only REVEAL/COPY/NOTHING, so `PortableTapMode.fromName` folds both specialized copies to COPY (and `storeToken` preserves their spelling when COPY is re-picked). The intent survives vault moves, but the gesture each host performs differs: Android copies in the background / sends keystrokes, desktop and iOS plain-copy. | C3 |

## Chunks

Each chunk is one reviewable change (or a short sequence). Sizes are for the code change
only; macOS/device verification may be gated on runners (restoration plan U0).

### C0 — This register (S) · done with this change

- [x] Inventory the three stacks and file the register above.
- [x] Guard test `scripts/tests/test_ui_convergence_register.py` pins the iOS unavailable-row
  list (appendix) to `ComposeVaultHost.swift`, so the plan and the code cannot drift apart.

### C1 — Card render parity: tile seed + PIN hint (S) · done with this change

- `portableCardContent` passes `fallbackMark = title, fallbackBlankMark = true` and
  `pinVisibleWhenConcealed = true`, matching `vaultCardContent`. No visible change on
  Android/desktop; iOS blank-mark tiles become per-entry seeded and the content contract
  carries the same `pinRequired` flag (the code area stays hidden while concealed, so this
  is contract parity, pinned by test, not a new label on screen).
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

### C3 — One card interaction model (M, decision first)

DV-05, DV-06, DV-07, DV-16. Steps:

1. Decide and write down, in `VaultCardCommandProjection`'s module, the single tap rule:
   mode → emitted key (or none), including what `NOTHING` does on a concealed mOTP card
   (today: Android prompts for PIN, others nothing). Recommended: `NOTHING` emits no key
   and no PIN prompt; the PIN action remains available as a command. Flag as a behaviour
   change for Android.
2. Add a shared `VaultCardTapProjection` in `ui-contract` (mode + copyable → tap/double-tap
   keys); `portableCardContent` and `vaultCardContent` both call it. JVM needs the modes:
   carry `tapSingle`/`tapDouble` on `VaultAppearance` (populated by the existing
   `VaultAppearance.from(selection)` mapper, so Android and desktop get them from their
   stored selections without new plumbing).
3. Preserve Android's generation-checked dispatch: `onCardTap` stays the transport, but the
   *key* the card emits comes from the shared projection; Android's `SINGLE_TAP` handler
   then implements exactly the shared rule instead of re-reading settings.
4. Resolve DV-16: either promote `COPY_BACKGROUND`/`SEND_KEYSTROKES` into the portable
   model with per-host capability gating in the settings choices, or stop offering them in
   the shared settings flow and migrate stored values explicitly. Until decided, the
   settings row must not display NOTHING for a stored Android-only mode (fix
   `toPortableTapMode` fallback labelling at minimum).
5. DV-07: grow the presenter/portable reveal model to carry per-entry persisted reveal
   (Android semantics) or record Android as the permanent exception with the parity test
   scoping reveal-state production (not rendering) out. Do not silently drop stored
   per-entry visibility.
- **Done when:** one tap projection with common tests; `VaultRenderParityTest` compares
  `onTap`/`onDoubleTap` too; DV-16 labelling is honest on every host.

### C4 — One tools menu + one settings snapshot (M)

DV-08, DV-09, DV-15. Steps:

1. JVM hosts build a `VaultSettingsSnapshot` (facts they already read for the settings
   page) and derive the menu through `VaultSettingsSurfaces.toolGroups`, exactly as iOS
   does. `VaultView`/`vaultToolGroups` keep `VaultTool` for dispatch keys only; labels and
   availability come from the snapshot path. Unwired JVM callbacks become `unavailable`
   entries (page keys via `VaultSurfaceCatalogue.FEATURES`), replacing callback-presence
   availability.
2. Delete the duplicate label catalogue for menu items (`VaultTool.label` + the
   `VaultStrings` menu fields it reads, or delegate them to `VaultSettingsStrings`), so
   “Export passwords…” has one English default and one resource key on every build.
3. Parity test: for equivalent snapshots, JVM and iOS menu keys/order/labels are identical
   (extend `VaultSettingsSurfacesTest`/`VaultToolsTest`).
- **Done when:** `grep VaultTool.label` has no production caller for menu rendering;
  snapshot assembly exists once per host and feeds both the settings page and the menu.

### C5 — iPhone settings actions (L, one group at a time)

DV-10. For each row in the appendix, first record the iOS capability evidence (does
`VaultStore`/`SharedPreferences` store it? does any iOS code apply it? does a shared flow
exist in `ui-contract`?), then wire or record unavailable-with-reason. Suggested order:
backup-policy rows (the automatic-backup surface already exists on iOS) → vault behaviour →
authentication/encryption (likely record-only: the iOS vault is always
password-encrypted) → privacy toggles (record what iOS can actually enforce) → language
(system-settings deep link vs in-app picker decision) → Android-only rows (panic,
broadcasts, special features, KeyStore reset: record unavailable with reason).
- **Done when:** every appendix row is either wired through a shared flow with the store
  applying it, or carries a recorded reason; the appendix list and
  `unavailableSettingsRows` shrink/grow together (guard test).

### C6 — Finish the wording pipeline (M)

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

### C7 — Dialog chrome parity (M)

DV-11. Content is shared; converge the frame: dialog sizing/scroll, scrim/back behaviour
(Android's `dismissComposeDialogOnBack` rule ported as a documented expectation for the
other hosts), and progressive replacement of `ComposeDialogViews` wrappers with the same
`PortableSurfaceStack` discipline iOS uses. Verify with `scripts/compare_ui.py` captures
per host (synthetic vaults, matched state) before/after each migrated dialog family
(confirmations first, then choice/boolean settings — restoration plan U5).

### C8 — Unlock & About audit (S)

DV-13, DV-14. Screen-by-screen table (heading, message, actions, links, presentation as
page vs dialog) for Android/desktop/iOS from current builds; each difference gets a chunk
or a recorded reason. Decide the F-Droid/Play About-links difference explicitly.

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
| Visual | `python3 scripts/compare_ui.py <android> <desktop> <ios>` | Pixel parity of captures (C7/C9) |

## Appendix: iOS unavailable settings rows (C5)

These keys are exactly `ComposeVaultHost.unavailableSettingsRows` today; the guard test
keeps the two lists equal. As C5 wires a row, remove it from both places.

- `authentication`
- `encryption`
- `panicActions`
- `screenPrivacy`
- `inputProtection`
- `vaultBehavior`
- `backupBroadcasts`
- `separateBackupPassword`
- `backupPasswordSource`
- `autoBackupMode`
- `backupFiles`
- `backupRetention`
- `backupFolder`
- `language`
- `specialFeatures`
- `resetKeyStore`
