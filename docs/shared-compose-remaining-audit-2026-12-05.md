# What remains before the shared Compose codebase is complete — 2026-12-05

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Audited revision: **`3e76998`** (merge of PR #200 into `master`), branch `arena/613898c2-offlineotp`,
clean tree. Supersedes [the 2026-11-20 audit](shared-compose-remaining-audit-2026-11-20.md), taken at
`59a5520`, which in turn superseded [the completion audit](shared-compose-completion-audit-2026-11-20.md)
taken at `9b12eef`. R-numbers are kept from the 2026-11-20 page so the two can be read side by side;
**R10 is new.**

This is a **source audit**. Every claim is a path or a count read out of the tree at that revision, and
every gate number was produced by running the gate in this sandbox at that revision. It is **not** a
native build, an Xcode build, a device run, a screenshot comparison or a security review.

The question it answers is unchanged: what stands between *shared Compose renders common state and
dispatches common actions on every production platform* and *hosts execute capabilities, not
alternative business workflows*.

**In one paragraph.** The renderer is shared and stays shared; PR #200 closed the last English prose
inside `ui-foundation`'s Composables. What did not move is everything *around* the Composables: the
words still have no translations (345 `compose_*` names, zero locales), the contract layer now writes
its own English (137 sentences in `ui-contract`, and 135 more the controller carries), the iPhone is
still a Swift app that renders those
sentences, neither shared UI module has a test of its own, and the Android host grew by 915 lines while
its device tests still drive a list adapter that only exists in `androidTest`.

## How the numbers were taken

```bash
git rev-parse --short HEAD                                    # 3e76998
find <module> -name '*.kt' | wc -l ; cat … | wc -l             # files / lines, per module
grep -rhoE '<string name="[a-z0-9_]+"' app/src/main/res/values/*.xml | sort -u | wc -l
grep -rl 'name="compose_' app/src/main/res/values-*/            # translations: none
python3 - <<'PY'  # ui-contract rendered prose: literals in Portable* constructor argument lists
PY
bash scripts/kotlin-sandbox/compile-ui.sh
bash scripts/kotlin-sandbox/compile-desktop.sh
bash scripts/kotlin-sandbox/run.sh
python3 scripts/kotlin-sandbox/generate-r-stub.py --check
PYTHONPATH=/tmp/audit-python-deps python3 -m unittest discover -s scripts/tests -t .
```

## Verdict

| # | What remains | Status | Evidence at `3e76998` |
|---|---|---|---|
| R1 | Localisation: the roster is complete for the Composables, unbuilt for the languages, and three hosts still supply no wording | **Android face complete, languages still unbuilt** (slice landed below) | 383 `compose_*` names + 2 plurals; **7** translated in all 30 language dirs (the earlier "0 across 32" counted `strings_compose.xml` only and is corrected); **every** shared value states its Android face (`test_shared_strings_android_face.py`: mapped, converted, concrete labels or a recorded reason); **0** Android call sites leave a defaulted `…Strings` unset; coverage reported by `scripts/string-coverage-report.py` and decided in `docs/translation-coverage.md`; **1 of 8** iOS controllers takes a wording value |
| R2 | iOS is still a Swift application hosting one Compose view | **gap** (flat) | 27 Swift files / 7,897 lines + kit 25 / 2,614; dispatch 922 lines (`surfaceAction` 527, `buildSurfaceState` 234, `confirmSurface` 161); 41 `openSurface` keys; 0 `NSLocalizedString`, 0 `.lproj` |
| R3 | ~~The vault screen has two composition roots~~ | **closed** | `SharedVaultScreenRoot.kt` is the composition; `PortableVaultScreen` and `VaultScreen` fill slots and state a `SharedVaultHeaderPolicy` |
| R4 | The shared UI modules have no tests of their own | **gap, half closed** | `ui-contract` has a `commonTest` source set now — 5 classes, **39** tests, run for the JVM, Android and both iOS targets, and by `scripts/kotlin-sandbox/run.sh`'s third phase (it was reachable only from the Kotlin Native workflow, where `VaultPageBodyTest` failed for a week unnoticed); **`ui-foundation` still has none**, where every Compose surface lives; 411 tests still live in `ui-model/src/desktopTest` |
| R5 | Host orchestration is large, platform-shaped and still growing | **gap, worse** | `app/src/main` 98 files / 20,936 lines (was 75 / 20,021); `MainActivity` 3,525; `AndroidVaultController` 2,202 with a 72-line, 16-branch `when`; `ComposeDialogViews` 1,916 |
| R6 | Device tests exercise a renderer production no longer uses | **difference, wider** | `EntriesCardAdapter` and `EntryViewHolder` exist **only** in `androidTest`; 32 androidTest files (was 26) |
| R7 | Dead surface accumulates | **gap, shrinking — slice landed below** | 68 unreferenced string names (16 dormant, 52 dead); 22 layouts, 5 unreferenced from any source, 1 (`dialog_encryption_progress`) with no guard at all; `RestoreModeComposeView` 0 call sites |
| R8 | Settings are read on three models | **difference** | 49 `getBoolean(` + 36 `is…Enabled()` in `app/src/main`; desktop typed `*Settings` objects; iOS keeps its own store in `VaultStore.swift` |
| R9 | No guard pins which capability each host may execute | **unverified** | `ui-contract` names no capability type; parity is asserted by 9 Python tests that check that files and words exist per client |
| R10 | **New:** the contract layer words itself | **gap, surfaces done, controller left** | 0 sentences handed to rows/sections (was 137; the slice cleared all five files); **135 still in `PortableVaultController`**, user-facing, that the first count missed; rendered by Swift at 12 call sites, by no Kotlin host |

## R1 — localisation: the wording is complete, the languages are not

**Evidence.** PR #200 finished the inside of the module: `test_shared_prose_literals.py` now pins an
**empty** `REMAINING` table and an `ARGUMENT_PROSE` table of **2** entries, both quoted KDoc phrases
(`HideableDialog` "don't show again", `SharedVaultComponents` "time left in this step"). No shared
Composable in `ui-foundation/src/commonMain` can render English the host did not supply.

The other half has not moved. `app/src/main/res/values/strings_compose.xml` declares **345**
`compose_*` names and **2** plurals; `grep -rl 'name="compose_' app/src/main/res/values-*/` returns
**nothing** across **32** locale directories (182 files). The app declares 961 base string names; the shared roster
contributes 345 of them, and no `values-*` directory names any of those 345. The roster
grew 129 → 182 → 345 while this stayed true, so the coverage gap widens with every chunk that lands.

Three seams are still unwired:

* **11 of the 36 shared `*Strings` values have no Android face**: `HardwareEnrollmentStrings`,
  `HardwareTransportStrings`, `UnlockStrings`, `AutomaticBackupDialogStrings`, `CameraCaptureStrings`,
  `EntryCopyStrings`, `PortableVaultScreenStrings`, `SharedCardLayoutStrings`, `SharedManualEntryStrings`,
  `SharedPasswordEntryStrings`, `SharedVaultEntryStrings`. Several are rendered on Android through the
  `ui/src/jvmHostMain` wrappers that pass `strings.*` wholesale, so the surface is translated while the
  value is not — a fresh dialog reusing the value directly would be English.
* **0 live omissions, one rule, and two it found.** An adapter in `ui/src/jvmHostMain` that defaults a
  `…Strings` parameter falls back to English wherever the phone does not pass one, and in English that
  looks exactly like a translated dialog. Measured properly — every such adapter, every call site under
  `app/src/main` and `ui/src/androidMain` — two were live: `ThumbnailPickerComposeView` never received a
  `SharedThumbnailPickerStrings` at all (so the picker opened from the entry dialogs drew its search
  hint, default note, "(selected)" marker, back and close in English while the *standalone* picker on the
  same phone drew them translated), and the password-creation form dropped the `pickerStrings` the view
  already held for its artwork row. Both are fixed, and `scripts/tests/test_android_strings_handoff.py`
  fails on the next one: no Android host may call such an adapter without its words. That rule replaces
  the count this page used to keep by hand (31 invocations, 4 no value) — a count could only say how many
  were wrong, not which.
* The four that this page listed as **latent** — `EntryConfirmationDialog` (L198), `EntryCopyDialog`
  (L411), `HardwareEnrollmentDialog` (L1090), `EntryCounterDialog` (L1545's second caller) — stay latent
  for a reason the new rule makes visible: their `:ui` adapters take concrete labels (`title`,
  `confirmLabel`, `dismissLabel`) and expose no `…Strings` parameter, so Android cannot pass the shared
  dialog's defaulted busy words even if it wanted to. Each host call passes `busy = false` and
  `result = null`, so no defaulted word reaches a screen. Giving those adapters a progress parameter is
  the fix if one of them ever gains a busy state; until then the omission is structural, not a bug.
* **1 of the 8 iOS controllers takes a wording value** — `PortableVaultViewController` (3 references);
  `AboutViewController`, `PasswordChangeViewController`, `AutoLockViewController`,
  `BiometricEnableViewController`, `EntryConfirmationViewController`, `PreferencesImportViewController`
  and `ScannerControlsViewController` take none, and `ui-foundation/src/iosMain` still holds 19 prose
  literals in 5 files (fallback messages such as "The action could not be completed. Nothing was
  changed."). With **0** `NSLocalizedString`, **0** `.strings`/`.xcstrings` and **0** `.lproj` anywhere
  under `ios/`, no amount of parameterisation produces a translated iPhone today.

Outside the census's scope, prose still shipped: `ui/src/jvmHostMain` had 5 multi-word literals, 4 of
them user-visible on Android (`ManualEntryDialog.kt:86` "Keep current artwork" / "Automatic from issuer";
`VaultComponents.kt:97` "How selected tags combine"; `:107` "Clear the search and tag filters"). All four
were moved into values in the R1 slice below, so the adapter layer reads zero.
`ui-model/src/jvmHostMain` holds 68 multi-word literals, but only one is prose that no value supplies:
the desktop's delete confirmation is the shared `VaultDeletePrompt.question(name)` concatenated with a
hardcoded English paragraph in `VaultDialogs.kt:61` ("Make sure you have another way to sign in.
Confirming dismisses other forms and saves in the background…"). 33 of the rest are `VaultStrings`'
defaults (correct — that is what a default is for), the others in `VaultDialogs.kt` are
`VaultDialogStrings`' own defaults, and 27 are `require(…)`/diagnostic messages that never reach a
screen. `desktop-compose` holds
171 (155 in `ComposeMain.kt`) and desktop is not localised at all — a scope decision, not an accident,
but nothing records it as one.

**What remains.** (a) Give the 11 face-less values an Android mapper or an explicit "not rendered on
Android, because …" note. (b) Pass `SharedProgressStrings` at L193/L1640 and enrol `HardwareEnrollment`
fully. (c) A translation source for 345 names plus a decision per name on `translatable="false"`.
(d) An Apple string table, which is the precondition for any iOS translation.

**Exit gate.** A locale-coverage report naming missing keys per language, and a check that fails when a
`*Strings` value is rendered by a host that passes no value.

**Landed in the R1 slice** (same branch, after the measurement above):

* The two screen-reader descriptions moved out of the adapter: `VaultStrings` gained
  `tagRuleDescription` and `clearFiltersDescription`, `AndroidVaultStrings` maps them to two new
  `compose_*` names (`compose_tag_rule_description`, `compose_clear_filters_description`), and
  `test_android_vault_strings.py`'s field↔resource parity now covers them.
* The manual-entry artwork verbs stopped being built in the adapter: they come from
  `SharedThumbnailPickerStrings.keepCurrentArtwork` / `.automatic`, which Android already maps. That is
  the difference between a value and a literal — the words existed, in a value the adapter was already
  holding.
* `scripts/tests/test_host_prose_literals.py` added: `ui/src/jvmHostMain` must hold no three-word
  literal, with a may-only-grow-with-a-reason table (empty). It is the same rule as the shared census,
  applied to the layer that census could not see.
* The four dialog omissions were **not** wired, and the reason is worth recording rather than the
  symptom: `ui/src/androidMain` may not import an app-level mapper. The sandbox's phase-6 seam
  type-checks that module without `app/src/main` on the classpath, and
  `AndroidSharedProgressStrings.of(context)` does not resolve there — the first attempt failed exactly
  that way. The fix is a `strings: SharedProgressStrings` constructor parameter on
  `DeleteConfirmationComposeView` and `NumericPreferenceComposeView` (the shape `PinEntryComposeView`
  already has) plus twelve call sites in the activities. That is a mechanical change, not a design one,
  and it should land with the first host that actually renders those dialogs busy.

## Landed in the R1 slice: every value has an Android face, and coverage is measured

**The live gap the census could not see.** `CardDisplayComposeView` built the shared card-layout dialog
with no `strings`, so a translated build drew its headings, option words, toggles and buttons in
English from the tools row *and* from the settings page, while the page listing the same settings beside
it was translated — and the value's own KDoc claimed Android was not one of its renderers. It is now
`AndroidSharedCardLayoutStrings`: 31 new `compose_card_layout_*` names plus seven words reused from the
translated settings catalogue (`Card layout`, `Label display`, `Token grouping`, `Thumbnail size`,
`Hide global timeout bar`, `Save`, `Cancel`), passed by both screens through a new `strings` parameter.

**The eleven values** the audit listed, plus the two it missed behind differently named mappers
(`SharedEmailDetailsStrings` → `AndroidEmailDetailsStrings`, `SharedSetupWizardStrings` →
`AndroidSetupWizardStrings`), are now a table in `scripts/tests/test_shared_strings_android_face.py`,
in four kinds: `mapped` (a mapper resolves every member), `converted` (`UnlockStrings` is built from the
hardware-unlock value the phone maps), `concrete labels` (the dialog is drawn, but through an adapter
that passes its own labels and never reaches the value's defaults — the four the audit called *latent*),
and `not rendered` (four values: the automatic-backup dialog, the VisionKit camera overlay, the hardware
transport dialog, the iPhone's vault page). The table is checked both ways: a value that gains an
Android screen must say so, and a `not rendered` claim fails the moment `app/src/main` or
`ui/src/androidMain` mentions the value.

**The 383 `compose_*` names** get the recorded decision the audit asked for, in
`docs/translation-coverage.md`: English in the base catalogue by design, not machine-translated, not
marked `translatable="false"` (that would hide the gap and block a translator), seven already translated
and pinned by name, and the roster may only grow. `scripts/string-coverage-report.py` is the
locale-coverage report the exit gate asked for — per-locale totals, the shared roster called out, and
`--missing <locale>` for the key list — with `scripts/tests/test_locale_coverage.py` pinning each
language's floor and the seven translated names.

**Corrected measurement:** the earlier "0 across 32 `values-*` dirs" counted
`values-*/strings_compose.xml` before those seven names existed there; every language directory names
them now, and `values-night`/`values-v27` are overrides rather than languages.

**What remains for R1:** the translations themselves (30 languages × the roster), the three Android
dialogs' progress words (structural: their adapters take concrete labels), and an Apple string table,
without which no iPhone translation is possible at all.

## R2 — iOS is still a Swift application hosting one Compose view

**Evidence.** `ios/App/Sources` is 27 Swift files / 7,897 lines, `ios/Sources/OfflineOTPKit` 25 files /
2,614, and the kit is still a package dependency. `ComposeVaultHost.swift` matches 41 `openSurface(`
keys with 161 `controller.` delegations into Kotlin; the matching itself is 922 lines across
`surfaceAction` (527, from L2261), `buildSurfaceState` (234, from L880) and `confirmSurface` (161, from
L1541). At 12 places the same file calls `ui-contract`'s `settingsSurfaces.*`, `operationSurfaces.*`,
`preferenceSurfaces.*` and `linScpSurfaces.*` directly — which is R10: the phone renders sentences the
shared contract wrote in English.

The Kotlin half of the iPhone is real: `PortableVaultViewController.kt` (1,205 lines) renders
`PortableVaultScreen` and opens 41 shared dialogs — with the values' English defaults, 38 of those 41
calls omitting a wording value.

**What remains.** Surfaces, actions and session lifetime from Kotlin; the Swift side reduced to window,
YubiKit and file pickers; wording from an Apple string table.

**Exit gate.** The surface/action key sets in Swift and Kotlin compared by a test, and a `.strings` file
whose keys match the catalogues.

## R3 — the vault screen has two composition roots

**Evidence.** `ui-foundation/…/vault/PortableVaultScreen.kt` — 266 lines, one caller
(`PortableVaultViewController.kt`). `ui/src/jvmHostMain/…/VaultScreen.kt` — 122 lines, two callers
(`ui/src/androidMain/…/VaultComposeView.kt:512`, `desktop-compose/…/ComposeMain.kt:852`). Both build
header, tools, filter, list and empty state from the same primitives, and a change to one is invisible to
the other two hosts.

**Status: closed** — the exit gate's second form ("their deletion into one") landed.
`SharedVaultScreenRoot.kt` (`commonMain`) is now the only composition: it fills every
`SharedVaultPage` slot from a `SharedVaultHeaderPolicy`, whose
`of(showControls, hasTools, hasTags, hasSort, hideGlobalTimeout, hasEntries, globalProgress,
progressFollowsControls, topBarFollowsControls)` states the data rules once (an empty band is not
drawn; progress needs entries, a running total and no hidden timeout) and keeps the two real deltas
as two flags rather than two files. `VaultScreen` and `PortableVaultScreen` now only map their state
(`VaultUiState`/`VaultActions`, `PortableVaultState`) onto `of(…)` and fill slots — the difference the
status used to record, parameterised instead of duplicated — and neither contains a `vaultPageSlot`
call, so a region cannot be hidden in one host. Behaviour is unchanged on every build.

**Exit gate (met):** `scripts/tests/test_vault_screen_root.py` fails if either host stops calling the
root, gates a slot itself, or restates the progress rule; the sandbox check "one header policy answers
for every host's vault screen" walks the policy's truth table, including both closed-controls states.

## R4 — the shared UI modules have no tests of their own

**Evidence.** No directory matching `*Test*` exists under `ui-foundation` or `ui-contract`; the only
Kotlin test source sets are `shared-domain/{commonTest,desktopTest,iosTest}` (61/8/11 files),
`ui-model/src/desktopTest` (47 files, the 411 `compile-ui` tests) and `desktop/src/test` (85 files, the
487 `compile-desktop` tests). The shared *UI* is verified by **187 Python modules / 1,509 tests** that
read source text — including the whole localisation story, which is text guards end to end. They catch
drift in what is written; they cannot catch a composable that throws, lays out wrong, or loses state.

**What remains:** a test source set the sandbox compiles, covering `ui-contract`'s pure types and
`ui-foundation`'s non-Compose functions first. **Exit gate:** a counted minimum number of shared-UI
cases in a source set that `run.sh` executes.

## R5 — host orchestration is large, and it grew

**Evidence.** `app/src/main/kotlin` is **98 files / 20,936 lines** (2026-11-20: 75 / 20,021).
`MainActivity.kt` 3,525 lines (was 3,495) with 103 `getString(` calls; `AndroidVaultController.kt`
2,202 lines with `when (command)` at L879–950 — 72 lines, **16** branches, one per
`AndroidCardCommand` constant — and 28 `R.string.` references; `ComposeDialogViews.kt` 1,916 lines of
host views; the legacy `View/` package 9 files / 2,694. Desktop keeps its own 2,161-line
`ComposeMain.kt` and its own 155-sentence catalogue. The shared layer decides what a card *is*; each
host still decides what a command *means*.

**What remains:** the host answering capability requests rather than deciding order, wording and
session policy; the 16-branch dispatch moved behind a port or replaced by a shared table.

**Exit gate:** a per-host count of business decisions (not lines) asserted not to grow.

## R6 — device tests exercise a renderer production no longer uses

**Evidence.** `app/src/androidTest/…/View/EntriesCardAdapter.kt` and `EntryViewHolder.kt` exist **only**
in `androidTest` — no production source references either, and production list rows come from
`VaultComposeView`. Test files grew 26 → **32** since the last audit, so more assertions depend on the
stand-in renderer every release. One layout, `component_card_default`, is kept alive mainly because
four Python modules name it.

**Status:** difference, deliberate while it keeps old device assertions meaningful. **What remains:**
device tests that assert on the Compose tree, so the adapter and the `androidTestImplementation`
RecyclerView dependency can go. **Exit gate:** zero androidTest references to the legacy renderer.

## R7 — dead surface accumulates faster than it is pruned

**Evidence.** **68** unreferenced string names (16 dormant — translated into ~30 locales and read by
nothing — and 52 dead), pinned by `scripts/tests/test_unreferenced_strings.py`, down from 69. **22**
layouts, of which 5 are referenced by no production source at all: `component_authentication`,
`component_card_compact`, `component_card_default`, `component_card_full` (all four held in place by
text guards) and `dialog_encryption_progress`, which nothing references — not code, not a layout, not a
test — and is now mentioned only by the two audit pages themselves. `RestoreModeComposeView` still has
**0** construction sites.

The 2026-11-20 page said "2 unreferenced layouts"; that was a grep that only looked for `R.layout.*` in
Kotlin and missed that two of the seven are pulled in by `<include>` from other layouts. Measured
properly: 22 on disk, 15 referenced from Kotlin or an attribute, 2 pulled in only by `<include>`, 5 unreferenced.

**What remains:** the 16 dormant names (revive or delete), the generated About family, and the
per-module consequence of R6. **Exit gate:** the dead-name count asserted to shrink monotonically, and a
check that fails when a new host view has no caller.

**Landed in this slice** (same branch, after the measurement above — every number that follows was
re-measured):

* `app/src/main/res/layout/dialog_encryption_progress.xml` deleted. Nothing referenced it, and its only
  string (`settings_toast_encryption_changing`) is still read by `SettingsActivity` for the in-flight
  encryption notice, so the layout was the whole of the residue.
* `app/src/main/res/layout/component_authentication.xml` deleted, with its entries dropped from
  `test_followup_bugfixes.py` (IME actions) and `test_secret_state_guards.py` (secret widgets). Both
  invariants keep covering the four layouts that remain. The correction that matters: the two guards
  naming a file are not a reason for the file to exist — the file had no inflater.
* `component_card_compact/default/full` are **not** dead and are now correctly attributed to R6: the
  device suite inflates all three through `EntriesCardAdapter`/`TokenCardDeviceTest`. They disappear when
  the device tests move to the Compose tree, not before.
* `RestoreModeComposeView` deleted from `ui/src/androidMain/…/ComposeDialogViews.kt`; it was the only one
  of the fifty-one `*ComposeView` classes with no construction site. `test_backup_dialog_strings.py`'s
  host count drops 3 → 2 with the reason recorded there.
* **41 of the 52 dead catalogue names deleted** — the legacy email-form labels, the password-editor
  labels, the LinSCP export prompt, three orphaned preference keys and the string-inventory names. The
  base catalogue went 961 → 924 names; no translation moved, because these names had none. The `DEAD`
  table is now 11 names, all `about_*`, and it says why they are different: `strings_about.xml` is
  generated from `shared/about/content.json`, which emits every key whether or not a screen reads it, so
  deleting them means moving the generator and ten dormant `about_*` locale families in one change.
* **The census's own blind spot, found by deleting from it.** Four of the 52 were not deletable:
  `password_hidden`, `ssh_key_hidden`, `email_hidden` and `password_file_hidden` are read by
  `EntryViewHolder.kt` in `app/src/androidTest`, which `test_unreferenced_strings.py` does not scan —
  deleting them would have broken the instrumented build, and nothing in this sandbox compiles it. They
  are now a third table, `DEVICE_SUITE_ONLY`, with a test in each direction: a `DEAD` name the device
  suite reads fails, and a device-suite name it has stopped reading also fails. They disappear with R6's
  stand-in renderer.
* So the unreferenced count is **31, not 68**: 16 dormant + 11 generated `about_*` + the 4 the device
  suite holds. The 68 this audit reported was measured with the same scan and inherits the same blind
  spot.
* `scripts/tests/test_dead_surface.py` added: every `*ComposeView` must have a construction site, and
  every layout must be inflated by something or carry a written reason. Run against the tree as it stood
  before this slice, the layout rule reports exactly `component_authentication` and
  `dialog_encryption_progress` — the two files deleted here — which is the evidence that the gate would
  have caught them on the day they died.
* The 16 dormant names are **kept, deliberately**: each is a translation for a concept a `compose_*` name
  now owns in English, so reviving one is a per-name text match (as the About slice did for
  `about_tab_*`), and deleting one throws away thirty locales of finished work. That decision is recorded
  in `test_unreferenced_strings.py` rather than left implicit.

## R8 — settings are read on three models

**Evidence.** Android reads preferences directly: 49 `getBoolean(` sites and 36 `is…Enabled()` calls in
`app/src/main/kotlin`. Desktop keeps typed per-domain objects. iOS keeps its own store inside
`VaultStore.swift`. The same preference can therefore be defaulted twice, and one host can change a
default the others never see.

**What remains:** one typed settings model in shared code with each host supplying storage only.
**Exit gate:** a test that every preference key exists in the shared model and is read through it.

## R9 — capability policy is unguarded

**Evidence.** The action vocabulary is matched in three mechanisms — Swift's `surfaceAction` (527 lines
of key matching), Kotlin's `when (command)` (16 branches) and desktop's `when` (23 `when` blocks in
`ComposeMain.kt`) — and `ui-contract/src/commonMain` names no capability type (18 hits for
"capabilit", all in prose). Cross-client parity is asserted by 9 Python tests, and they assert that
*files and words exist* per client (`test_cross_app_feature_parity.py` checks `SshKeyMaterial.kt`
exists, `SshMaterial.swift` does not, …), not that a capability executes the same way.

**Status:** unverified — this audit still has not mechanically extracted and compared the three action
sets, so it cannot say how far they have diverged. **What remains:** a capability table in
`ui-contract`, a host declaring support, and an action refused in one place. **Exit gate:** the three
sets extracted mechanically and compared, then replaced by the table.

## R10 — the contract layer words itself (new)

**Evidence.** `ui-contract/src/commonMain` is 27 files / 5,141 lines with no `Text("…")` — which is
exactly why the prose census, scoped to `ui-foundation/…/ui/`, cannot see what is in it. It builds
sentences as arguments to its own projections instead: **137** multi-word or interpolated literals
inside `PortableRow(…)` / `PortableSection(…)` / `PortableSurfaceState(…)` argument lists, in 5 files:

```
VaultSettingsSurfaces.kt                     50      ("Disable quick unlock", "Currently 1 minute")
VaultOperationSurfaces.kt                    38
VaultPreferenceSurfaces.kt                   21
VaultLinScpSurfaces.kt                       17
PortableAutomaticBackupSettings.kt           11
```

That measure — which this page published, and which the R10 slice then re-ran with a key-aware rule —
counts one shape: text handed straight to a row. See the correction in "Landed in the R10 slice": the
module holds 362 three-word literals in 17 files, and the controller messages are the larger half.

`VaultSettingsSurfaces` is the clearest case: it composes "Unlock with ${biometricTitle} on this
device.", inflects "Currently $seconds seconds" against "Currently ${seconds / 60} minutes", and
capitalises the card layout name in Kotlin — three sentence shapes no translator can reach, because
the only thing the eventual translation could be handed is the finished string.

Who renders it today: **Swift, at 12 call sites, all in `ComposeVaultHost.swift`** — and no Kotlin host
calls `*Surfaces` at all. So this is simultaneously the last unparameterised prose in shared code and
evidence for R3/R5: Android's settings screen and desktop's settings screen are separate
implementations, and the contract's settings projection is a third one that only the iPhone uses.

**Why it is not R1.** R1's census is honest for what it measures; this is a blind spot in that census's
scope, and the fix is the same seam — a `*Strings` value per surface, passed in — but the work list has
to name the files, or a future chunk will "finish localisation" again without touching them.

**Exit gate:** `test_shared_prose_literals.py` scans `ui-contract` too, with the same
may-only-shrink tables.

**Landed in the R10 slice** (same branch, after the measurement above):

* All five surfaces — `PortableAutomaticBackupSurfaces`, `VaultLinScpSurfaces`,
  `VaultPreferenceSurfaces`, `VaultSettingsSurfaces`, `VaultOperationSurfaces` — no longer build their
  own English. Each took a value (`PortableAutomaticBackupStrings`, `VaultLinScpStrings`,
  `VaultPreferenceStrings`, `VaultSettingsStrings`, `VaultOperationStrings`) and a `var strings` property
  on the surface, so a host translates by assigning a value rather than by asking for a Kotlin change.
  Both census tables now read zero for these files; `SURFACE_PROSE` is empty, which is the result rather
  than an omission, and every one of the five files is asserted at zero so it cannot drift back.
  Field ids, sort ids, row kinds and the protocol codes sent to the store stayed in the surfaces: those
  are schema, and a translated one would stop matching.
* Eleven existing guards pinned moved text across seven modules (`test_build_unification`,
  `test_cross_app_feature_parity` twice, `test_ios_app` twice, `test_native_compose_foundation` four
  times, `test_preferences_export` twice, `test_retention_and_password_export`, and the operation
  surface's `cameraSupported` row) and were retargeted at the value files — same intent, new address —
  rather than deleted. Each still asserts the row id in the surface and the word in the value file.
* **The move was checked for parity, not just for compilation.** The previous file was compiled beside
  the new one and all 45 surfaces rendered from both with fixed inputs — every key, title, section
  title, row title, value, kind, checked flag, enabled flag, detail, confirm and dismiss label,
  `showConfirm` and message compared — and the output is identical. That covers the plural pair
  ("1 credential" / "2 credentials"), the em-dash join in an export choice, the blank-label fallback in
  the delete prompt, the ` (blank keeps stored)` suffix and the clamped identity counters. Same file for
  both, so a later edit that changes rendered English can be caught the same way.
* The property rather than a constructor or method parameter is deliberate and not stylistic: Kotlin
  default arguments do not exist in Objective-C, so adding a parameter changes the framework signature and
  would break `ComposeVaultHost.swift`'s twelve call sites — which nothing in this sandbox compiles. A
  settable property leaves every existing Swift and Kotlin caller compiling, and the default keeps the
  English the surfaces shipped with.
* **The measurement was wrong and is corrected here.** "137 sentences" counted literals inside
  `PortableRow`/`PortableSection`/`PortableSurfaceState` argument lists. Under that rule the module now
  reads 107 (50 settings, 36 operation, 21 preference). Counting *every* three-word literal in the module
  outside a `*Strings.kt` file finds **362 in 17 files**, and the largest is not a surface at all:
  `PortableVaultController.kt` holds **135** user-facing status messages ("Auto-lock settings updated.",
  "Quick unlock could not be enabled.", "The vault is locked or backgrounded. Close and try again.").
  They reach `state.message` on every host, which is what the iPhone shows after a failed action — in
  English. So R10's real size is closer to 240 sentences, not 137, and the controller half is untouched
  by this slice: the five surfaces are cleared, those 135 are not.
* `scripts/tests/test_contract_prose_literals.py` added, with both tables: `SURFACE_PROSE` (the row-shaped
  measure, may only shrink) and `FILE_PROSE` (every literal in the module, which is how the controller
  messages were found). A file that gains a sentence fails; the five cleared files are asserted at zero so
  they cannot drift back.
* Three existing guards pinned the moved text (`test_linscp_support.py` twice, `test_ios_app.py` once)
  and were retargeted at the value files rather than deleted — the intent (these words are on this screen)
  is unchanged, only where the words live moved.

---

## Already complete — do not redo

- Compose renders every production surface on Android and desktop; no Swing vault, no SwiftUI vault.
- `ui-foundation`'s Composables take their wording from values: 0 prose literals in the `REMAINING`
  table, 2 KDoc phrases left in `ARGUMENT_PROSE`.
- `ui-contract` holds the portable models and projection types, renders no text of its own, and holds
  no host types.
- The vault catalogue (`VaultStrings`) is mapped field for field to Android resources and guarded by
  `test_android_vault_strings.py`, including the tab strip and sort menu that used to be hard-coded
  inside the value. 36 `*Strings` values exist in `ui-foundation`; 25 have an Android face.
- All 26 Android mappers are named by a Python test; the roster cannot gain a name that no resource
  backs without failing.
- Numbers and section titles travel as parameters, so "Outgoing #2 server" is not assembled in Kotlin.
- The sandbox R stub is generated from source (`generate-r-stub.py --check` passes).
- The 8-series and 10a–10al behavioural chunks are landed and pinned by their guards.

## Stale claims corrected

- **"69 unreferenced string names"** → **68** (16 dormant, 52 dead).
- **"150 Python modules / 1,168 tests"** → **187 / 1,509**.
- **"`app/src/main` 75 files / 20,021 lines"** → **98 / 20,936**; `MainActivity` 3,495 → **3,525**;
  `is…Enabled()` 40 → **36**; `PortableVaultViewController` 1,193 → **1,205**.
- **"26 androidTest files"** → **32**.
- **"22 layouts (2 unreferenced)"** → 22 layouts, **5** unreferenced from any source, of which **4**
  are held by text guards and **1** (`dialog_encryption_progress`) has no guard at all.
- **"`compose_*` roster is 129 names"** (same page, later paragraph: 182) → **345 names + 2 plurals**.
- **"`ui-contract` has no `Text("…")` at all"** — true, and misleading: it renders over 240 English
  sentences through constructor arguments (R10). The claim was read as "no English in the contract
  layer", which was never measured.
- The 2026-11-20 page's own R1 numbering ("50 literals") was already corrected inside that page; the
  corrected figure for `ui-foundation` is now **0 visible / 2 hidden**, so R1's remaining work is
  languages and host wiring, not literals.

## Gates measured at this revision

| Gate | Result |
|---|---|
| `scripts/kotlin-sandbox/compile-ui.sh` | **411** pass, 0 failed (plus 3 harness tests) |
| `scripts/kotlin-sandbox/compile-desktop.sh` | **487** (485 pass, 2 skipped) |
| `scripts/kotlin-sandbox/run.sh` | **214** checks, all passed |
| `scripts/kotlin-sandbox/generate-r-stub.py --check` | R stub up to date |
| `python3 -m unittest discover -s scripts/tests -t .` | **1,509**, OK (187 modules; the same suite reports 3 skipped when `JAVA_HOME`/`KOTLINC` are not exported) |

All five were run on this branch at `3e76998` with the sandbox toolchain restored via
`scripts/kotlin-sandbox/bootstrap-toolchain.sh`.

Re-run after the R7 slice (same branch, working tree on top of `3e76998` + this change):

| Gate | Result |
|---|---|
| `scripts/kotlin-sandbox/compile-ui.sh` | **411** pass, 0 failed (plus 3 harness tests) |
| `scripts/kotlin-sandbox/compile-desktop.sh` | **487** (485 pass, 2 skipped) |
| `scripts/kotlin-sandbox/run.sh` | **214** checks, all passed |
| `scripts/kotlin-sandbox/generate-r-stub.py --check` | R stub up to date |
| `python3 -m unittest discover -s scripts/tests -t .` | **1,525**, OK (190 modules; 7 in `test_contract_prose_literals.py`, 4 in `test_dead_surface.py`, 3 in `test_host_prose_literals.py`) |

## Where to start, in order of return

1. ~~`dialog_encryption_progress.xml`~~ — **done**, with `component_authentication.xml`, the dead
   `RestoreModeComposeView` and 37 dead names; the census is 31 names, down from 68. The next R7 step is
   the About family (generator + `content.json` + ten dormant locale families in one change), then the
   16 dormant names one at a time.
2. **The English a host already knows about**: the 4 missing `strings =` in `ComposeDialogViews.kt`
   (L193, L404, L1083, L1640) — two of them show "Working…"/"Saving…" on a device today while the mapper
   that would fix it is imported next door, and the hardware one needs two more fields passed — plus the
   4 literals in `ui/src/jvmHostMain` (`ManualEntryDialog.kt:86`, `VaultComponents.kt:97/107`) and the
   desktop's hardcoded delete paragraph in `ui-model/…/VaultDialogs.kt:61`.
3. **R10, continued** — all five surfaces are cleared and the census scans `ui-contract`; nothing
   row-shaped is left. What remains is the 135 status messages in `PortableVaultController`, which need a
   different shape: a message is produced deep in the controller and carried in `state.message`, so the
   seam there is a value the controller holds rather than a property on a surface. It also has to settle
   who owns the wording of a status that a host already has its own words for — Android resolves 28 of the
   same situations through `R.string`, and the phone hardcodes 14 in Swift — before a value can be handed
   in. This is the only way an iOS translation can ever exist.
4. **A translation source for the 345 names**, before the roster grows again — every chunk that lands
   makes this debt bigger, and it is the one item no amount of Kotlin refactoring advances.
5. **R9's measurement** — extract the three action sets and diff them. It is cheap (a script over 41
   `openSurface` keys, 16 branches and 23 `when` blocks) and it converts the only "unverified" verdict
   on this page into either a task or a closed question.

## Not evidenced

No Android build, no simulator, no device, no desktop window, no RTL or non-English locale.

**Correction, 2026-12-05: an Xcode build does exist, and it has been red.** This page, and the chunks
after it, said "no Xcode build" — true of this sandbox, but there is an `iOS build` workflow, and every
one of its runs on `master` since 2026-11-30 failed, so nothing downstream of it was ever checked. The
reported failure was one line: `ComposeVaultHost.swift:214: 'nil' is not compatible with closure result
type 'PortableCard'`, from `vaultState(at:)`'s `compactMap`. Swift infers a multi-statement closure from
its `return` statements rather than from the call site, so a body that ends in a `PortableCard` and also
returns `nil` is rejected unless the closure says `-> PortableCard?`. Two closures in that file had the
shape; both now declare their result type, and `test_swift_bridge_compile_contracts.py` fails on the
shape so the next one is caught here rather than in a twenty-minute device build. Until a green run
exists on this branch, that fix is a source-level remedy for a reported error, not a verified build: the
same workflow must be watched to completion for the difference. The Swift counts are text. The Kotlin that only Android compiles is pinned by text guards plus
the sandbox type-check, not by a linker. Translation quality, plural agreement, and whether a 300-word
enrolment warning fits a small screen in an expanding language are unverified — the sandbox
`getQuantityString` is a stub. R9 remains explicitly unverified: the three action sets were not
compared. Nothing here is a security review; the audit reads structure, not key handling.
