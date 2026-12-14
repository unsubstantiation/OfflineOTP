# Incomplete features, and the chunks that finish them

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Audited at `506b1db` (branch `arena/3b6666ed-offlineotp`, the merge of PR #203). This page answers a
different question from `shared-compose-completion-chunks.md`: not "what is left of the migration" but
"what does the app not do yet". Every number was produced by a command at this commit; where a gap can
only be closed by a build, a device or a translator, the chunk says so before it starts.

## What "incomplete" turned out to mean here

The code is not littered with stubs — there is **one** `TODO`-class marker in the whole Kotlin/Swift
tree, and it is a comment explaining an exclusion. What is incomplete is larger and quieter:

* **The contract's eight catalogues are assigned by nobody.** `VaultControllerStrings` 133 members,
  `VaultOperationStrings` 121, `VaultSettingsStrings` 57, `VaultPreferenceStrings` 53,
  `PortableAutomaticBackupStrings` 21, `VaultLinScpStrings` 14, `PortableCardStrings` 9,
  `PortableEmptyStateStrings` 9 — and zero assignments across `app/src/main` and `ios/App`. The one host
  that builds `PortableVaultController` is the iPhone (the phone and the desktop have their own
  controllers), so this gap is iOS-shaped: the phone renders the English defaults of every dialog the
  contract builds for it.
* **Android is wired, and this audit first said it was not.** 37 `strings = AndroidXxxStrings.of(this)`
  sites in `app/src/main` map the ui-foundation surfaces onto resources that are translated in 30
  locales. The correction is recorded here rather than edited away, because the first claim ("a German
  phone shows English dialogs") would have sent the next reader to build a mapper that already exists.
* **98 of the contract's 399 catalogue members have an identical English string resource.** For Android
  those texts are reachable through its own mappers; for the iPhone they are the cheapest 98 sentences to
  hand over first, because nothing has to be translated to prove the seam works.
* **The iPhone has no localisation at all**: 0 `NSLocalizedString`, 0 `.lproj`, 349 multi-word literals
  across nine Swift files, and eight catalogues waiting.
* **Android's Compose catalogue is translated in 0 of 32 locale directories** while
  `strings_settings`/`strings_backup` are translated in 30.
* **Shared UI modules have no tests**: `ui-contract` (5,965 lines) and `ui-foundation` (10,198 lines)
  have zero test source sets; 411 tests live in `ui-model`.
* **A retired renderer still has device tests**: `EntriesCardAdapter`, `EntryViewHolder` and three
  `component_card_*` layouts exist only under `androidTest`, compiled by the sandbox, covering a renderer
  no shipping path instantiates.
* **No capability vocabulary**: 32 `openSurface` keys and a 525-line `surfaceAction` decide what each
  host offers; nothing in the contract names a capability, so drift between the three hosts is found by
  reading Swift.

## The chunks, in priority order

Priority is *user-visible incompleteness first, then the proof that keeps it from regressing*.

**P1 — Make the translations reach the screen** — **P1a landed, P1b re-scoped.**
*P1a (landed):* `VaultSurfaceStrings` holds all seven catalogues and `PortableVaultController`'s three
helpers are the only places it builds a surface, so one assignment now translates every dialog the
controller hands a host. `test_contract_surface_wiring.py` fails if a surface is constructed inline
again. This is what the iPhone needs: it is the only host that builds this controller.
*P1b (re-scoped by the correction below):* there is no Android mapper to write — it exists, 37 sites of
it. The remaining work is the iOS side: construct the eight values in Swift (seven from
`VaultSurfaceStrings`, one from `VaultControllerStrings`), assign them where `ComposeVaultHost` builds
the controller, and fill the fields a Swift-side catalogue can already answer (the 98 exact-English
matches are the first candidates). *Exit gate:* text guards here; the iOS build is CI's, and the iOS gate
was red before this chunk started.

*Why it is still open:* the Swift value cannot be written honestly in this workspace. `VaultOperationStrings`
carries 121 members, and Kotlin/Native exports only the prefix constructors its default arguments imply, so a
Swift mapper that fills member 40 must spell out the 39 before it — a mechanical, several-thousand-line
generated file whose only verifier is a Swift compiler this workspace does not have. Writing it blind and
leaving the iOS build red would be worse than the English it currently shows. The chunk needs a machine with
Xcode: generate the mapper from the catalogues, assign it in `ComposeVaultHost`, and let `test_ios_string_surface.py`
hold the ceilings it already computes.

**P2 — Translate the Compose catalogue** (347 keys, 0 locales).
The infrastructure guard landed in S5. This chunk is the translation itself plus per-locale files; it is
the one chunk that cannot be finished by an agent without inventing translations, so it lands as: the
first locale done properly (a language this work can verify word by word), the rest listed.

**P3 — Give the iPhone the same seam the other hosts have.**
The ceilings and the duplicate burndown are in place (`test_ios_string_surface.py`); this chunk builds the
Swift value, assigns the eight catalogues, and migrates `BiometricUnlock` (21 literals) first.
*Unverifiable here:* no Swift toolchain. Do the work, prove it by text, hand the build to CI.

**P4 — Tests for the shared UI modules.**
Create the `commonTest` source set in `ui-contract` with tests that would have caught P1 (a surface that
returns its default when a host assigned something else), wire the Gradle source set, and leave the run to
CI. *Unverifiable here:* needs Gradle.

**P5 — Capability vocabulary** — **the surface keys landed; the action sets are next.**
The audited count was right about the size and wrong about the shape: 41 keys, not 32, and only **one**
host answers them. `PortableVaultController.open(key:)` is the protocol the iPhone builds its dialogs on
(`VaultCoordinator.buildSurfaceState(_:)`, 234 lines); the Android and desktop hosts construct their own
dialogs from the shared declarations and never send a key.

A key the host does not handle is not an error — `open(key:)` takes a plain string, so the surface simply
never appears. `VaultSurfaceKeys` now names all 41 (plus the `HARDWARE` and `IMPORTS` subsets
`PortableSurfaceNavigation` releases buffers by), and `test_surface_vocabulary.py` holds both ends:
a key the Swift dispatch handles *or* opens must be declared, a declared key must be answered, no key may
be opened that the dispatch has no case for, and the navigation may not spell a key again. Writing it
found `qrFromEdit` and `thunderbirdExportSelect` — two real surfaces the audit's count had missed.

*Not done here:* the third item — naming the hosts' **action** sets (the `"copy"`, `"reveal"`, `"confirm"`
strings a surface sends back) — is a different vocabulary with the same failure mode, and it needs the
three hosts' action dispatches read the way this one was. That is the next slice, not a rewrite.


**P6 — Retire the device-test renderer** — **landed in two commits.**
`TokenCardDeviceTest` went first: 190 lines that inflated the three `component_card_*` layouts through
`EntryViewHolder` to assert a renderer no shipping path instantiates. It was the only test that ran those
layouts on a device.

The rest was a move, not a delete, because `EntriesCardAdapter` was not just a renderer: it was a thin
façade over the **production** `AndroidVaultController` with a no-op `Changes` callback, and
`scripts/kotlin-sandbox/Checks.kt` used it as its handle on that controller in **26 blocks** — session,
save, reorder, archive and export checks that have nothing to do with views. Deleting the façade outright
would have taken those checks with it, and the Python guards would not have noticed, because they only
asserted the file existed.

What landed:

1. `scripts/kotlin-sandbox/Harness.kt` holds `SandboxHarness`, the same delegation with no `RecyclerView`
   inheritance: it implements `EntryEditorHost` (the interface checks already pass it as) and keeps the
   controller-only pass-throughs `open`, so a check can still wrap a call the way a host subclass would.
2. `Checks.kt` renamed its call sites and lost the view-only blocks: `RecordingListener`,
   `RecordingDragAdapter`, `SelectableViewHolder` and seven `check(…)` blocks. Retiring those also retired
   the `UIHelper`/`BackupTaskResult` Java-shape assertions that rode in the last one — noted here because
   they are now unguarded.
3. `EntriesCardAdapter`, `EntryViewHolder`, `SimpleDoubleClickListener`, the three `ItemTouchHelper` files,
   the three `component_card_*` layouts and the eleven device tests that drove them are gone, along with
   `run.sh`'s androidTest source lines.
4. The guards were retargeted, not deleted: `test_device_test_surface` now pins an *empty* test-only table
   and fails if any layout is read by test code alone; `test_compose_ui_module` reads the sandbox harness
   instead of the adapter and asserts the rules stay in the controller; `test_unreferenced_strings` lost
   its four-name device-suite residue (deleted with their only reader) and gained the two dormant names
   the renderer used to own.

Two dangling references surfaced only once the files were gone, which is the useful part of the
exercise: `AndroidVaultController.showPopupMenu` looked up `R.id.menuButton`, an id that existed only in
the deleted card layouts, and five string resources lost their only reader. Both were fixed in the same
commit — the id lookup now anchors on the view the caller hands in (the `?: view` fallback it always fell
through to), the four device-suite strings were deleted, and the two translated ones were pinned dormant.

*What CI still owes:* the instrumentation suite no longer has these eleven tests to run, and nothing here
ran Gradle, so the Android build is unproven by this workspace. Sandbox checks pass and the Python suite
is green at 1539 tests (1550 minus the eleven retired methods).

## What this audit will not claim

No Gradle, Android, Xcode or simulator build runs in this workspace. Every chunk above states which of
those its exit gate needs; the ones that need them are marked and are finished to the edge of what text
and `kotlinc` can prove.

## Priority order after the layout convergence (F1–F31)

Written after the layout-convergence work (F1–F31 in
`docs/layout-consistency-audit-2026-11-20.md`). Each chunk is independently shippable, verified by
`python3 -m pytest scripts/tests` plus `scripts/kotlin-sandbox/run.sh`, and sized so one commit finishes
it. Priority is user-visible parity first, then dead code, then polish.

| # | Chunk | Why it matters | Size | Verifiable here? |
| --- | --- | --- | --- | --- |
| 1 | Desktop + Android get the `hide issuer` row the iPhone has | The one settings row the desktop could only reach inside another dialog; the row now exists on all three builds | S | Yes |
| 2 | ~~One count label (`12 entries` / `3 of 12`), not two rules~~ | **Done** — the rule is `VaultCountLabel.of` in `ui-contract`; `VaultStrings.countLabel` hands it `entriesSuffix` and the Swift host asks the same object with its own noun | S | Kotlin yes; the Swift call needs `kotlin-native` to compile |
| 3 | ~~Retire `Dialogs/ManualEntryDialog.kt` + `dialog_manual_entry.xml`~~ | **Done** — 657 lines gone with their layout, stub entries, call site and view-tree check; 11 guards rewritten, 31 orphaned string names pinned (§F30, §F32) | M | Yes |
| 4 | ~~Android backups page on the shared backups rows~~ | **Done** — the page draws `BACKUPS_ANDROID`'s four sections and fourteen rows; the twelve rows whose flow is the vault screen's hand their key back through `EXTRA_BACKUP_PAGE_TOOL` | L | Kotlin yes; the SAF flows still need a device |
| 5 | Android's secondary pages in the one vault frame | **Partly** — About and the hardware page are overlays and the frame keeps one page stack (`VaultPageHost`); settings and backups still start activities, and `docs/android-page-overlay-plan.md` states what each must take over and the device checklist | L | No — device only |
| 6 | ~~Desktop restore asks for the new password twice (F24)~~ | **Done** — the dialog takes the wizard's password and hides its own fields; the iPhone keeps them | S | Yes |
| 7 | Unlock screen's filled button contrast (F25 note) | Light theme reads as dark there | S | Kotlin half yes |
| 9 | ~~The About page and the first-run wizard were not on the frame their siblings draw~~ | **Done** — About is `SharedSurfacePage` with a heading, an inset and a page-shaped scroll instead of a dialog's 380 dp window; the wizard is `SharedPreVaultFrame`, the unlock screen's card, with a background it never painted (§F33) | S | Yes |
| 8 | ~~Android hardware rows on the settings page~~ | **Already true** — `SettingsActivity` states all four rows and dispatches each to `HardwarePageAction`; nothing to do | — | — |

## Landed in this pass

1. **`hide issuer` row.** `VaultSurfaceCatalogue` gained `HIDE_ISSUER` in the tools block (its paired
   shared row `hideIssuer` already existed), `VaultTool.HIDE_ISSUER` dispatches `VaultActions.onToggleHideIssuer`,
   the desktop frame calls `presenter.setHideIssuer` — the same preference its card-layout dialog writes —
   and Android flips `settings_key_hide_issuer` and republishes. The catalogue's `FEATURES` pair keeps the
   two vocabularies in one order, and the reachability guards forced both hosts to supply the callback
   rather than let the row advertise something nothing answers.

### Chunk 5: the frame keeps one page stack (Kotlin, green) — two pages left

About and the hardware page were already drawn over the vault frame, but the frame did not know what
a page was: each one had a field, an `if` in `onBackPressed` and its own line in `onDestroy`, in the
order someone last edited. `VaultPageHost` (`isOpen`, `close()`) is that contract now, both hosts
implement it, and `MainActivity.openPages()` is the stack — Back closes the top page, destruction
closes whatever is up, and a page that joins the frame changes none of those methods.

Settings and Backups still start activities. Neither is a move of pixels — their bodies are already
`VaultPageBody.SETTINGS_ANDROID` and `BACKUPS_ANDROID` — so what a host has to take over is the state
machine behind the page: for settings the native preference rows, the biometric prompt and the
encryption flow plus the `INTENT_MAIN_SETTINGS` / `recreateActivity` result path; for backups the two
SAF pickers, `lockedWhilePicker`, `discardActiveBackupDocument`, `BackupScreenOffPolicy` and the
whole pending-action round trip that the page→action handoff added in chunk 4 makes unnecessary once
the picker returns to the frame. `docs/android-page-overlay-plan.md` states that per page, with the
session guards each must preserve and the device checklist that has to pass first; this workspace
cannot open a picker, so a blind move would trade a working activity for an unprovable one.

Guarded by `scripts/tests/test_page_overlay_hosts.py`: the contract stays the two members, both moved
hosts implement it, Back and destruction walk the list rather than naming pages, and the plan names
what has not moved.

### Chunk 2/3: the count label is the contract's, and the iPhone asks it too (Kotlin, green)

The rule was in `ui-model`, which is a JVM module and not in the iPhone's framework, so
`ComposeVaultHost.swift` rebuilt it — three branches and the English noun `entries`, next to an
Android that passes a translated one. The same page therefore read differently in two languages, and
neither build looked wrong on its own.

`VaultCountLabel.of(shown, total, entries)` is in `ui-contract` now: the empty vault decides first
(there is no count to show), an unfiltered vault shows one number, a filtered one shows both, and the
noun is a parameter because it is a translated word rather than part of the rule. `VaultStrings.countLabel`
is one delegation to it, so the desktop and Android keep passing `entriesSuffix`, and the Swift host
calls `VaultCountLabel.shared.of(shown: total: entries:)` with its own noun instead of building the
sentence. Four tests in `VaultCountLabelTest` (ui-contract) pin the branches and the noun; the Python
guard `test_vault_count_label.py` now fails if either side brings a copy back.

The rest of the chunk was already landed: `PortableVaultController`'s status messages read
`VaultControllerStrings` (140 members, in `ui-contract`) and the Swift host assigns it through
`VaultHostWording.assignController`. What no build here can do is compile the Swift call — the
`kotlin-native` job is the only place `VaultCountLabel.shared` is visible to it.

**Still open on the same screen:** the tag-rule words. `ComposeVaultHost.swift` still writes
`"Any tag"`, `"All tags"`, `"One tag"` and `"Untagged"` as literals, while the same three words live in
`VaultStrings.tagRuleAny/All/Single` — another `ui-model` value the iPhone cannot reach. The fix is the
shape this chunk just used (a `*Strings` value in `ui-contract`, `VaultStrings` delegating to it), and
it is the next slice of the same work.

### Chunk 4: the phone's backups page is the shared page (Kotlin, green)

`BACKUPS_ANDROID` stated one section and two rows — export and restore — because everything else was
reachable only from the vault's tools bar. It states the shared page's four sections now (encrypted
backup, other formats, email clients, links) and draws its rows from the tools inventory, which is
where Android's dispatch and its translated words already were: fourteen rows instead of two, in the
inventory's order, with `VaultPageBody.rows()` doing the ordering so a guard can compare the page to
the contract rather than to a list inside the activity.

The twelve rows whose flow is not this activity's — CSV, archive, email, LinSCP, URI import and the
timestamp toggle — finish the page with `Constants.EXTRA_BACKUP_PAGE_TOOL` and the session generation
they were drawn for; `MainActivity.runBackupsPageTool` answers each of them with the same call its
tools bar makes. The two encrypted-backup rows stay in the page because they own the SAF pickers, and
they keep the words this screen has always used (`backup_button_backup`, `backup_button_restore`,
translated into thirty locales) rather than the tools bar's longer English `compose_*` labels.

`AndroidSectionTitles` is the one `when` that turns a section constant into Android words; both pages
read it, so a heading cannot exist on one page and be blank on the other. The three headings the phone
did not have (`Other formats`, `Email clients`, `OfflineOTP links`) are new resource names, English in
the base catalogue and translatable like every other.

The one row the phone states it lacks is `AUTOMATIC_BACKUP`: Android schedules its automatic backups
from its settings page (mode, folder, retention) and has no counterpart to the desktop's dialog. That
is a new field on the body (`absent`), and the reason is recorded beside the guard rather than in the
contract, because `ui-contract` may not hold English prose (§R10).

*What CI still owes:* nothing that this workspace can run — but the two SAF flows and the twelve
handoffs are device-only, so the checks here prove the page's shape, its words and its dispatch, not
that a picker opens on a real device.

### Chunk 3, step one: seven guards moved (green)

`test_ssh_connection_fields`, `test_secret_state_guards`, `test_shared_client_logic`, `test_ui_surface_regressions`, `test_android_window_modernization`, `test_carryover_issue_fixes` and `test_followup_bugfixes` now assert the live surfaces — the shared editor's SSH rows, `ManualEntryInput.withoutSecrets`/`build`, `EntryDraft` stamping, the adapter's `replaceEntry`, the dialog frame's scroll, the mOTP/Steam bounds — instead of the native dialog's views. Every step was run on its own, so the branch never went red.

### Then blocked, for a real reason

The remaining five guards are not the problem: **the dialog is the only place a URI can be pasted** (§F32). `OtpUriParser.parse(` has no other production caller, and `UriImportDialog` offers only an image picker. Porting the URI field into the shared import dialog comes first; deleting the dialog before that would delete the capability.

### Measured, not estimated: what the deletion touches

Attempted in this pass as one commit, and withdrawn. Deleting the two files and the
`dismissActive()` call turned **30 guards in 12 files** red in one step — `test_manual_entry_otp_uri`
(4), `test_ssh_connection_fields` (4), `test_ui_surface_regressions` (4), `test_manual_entry_*`,
`test_compose_ui_module`, `test_followup_bugfixes`, `test_secret_state_guards`, `test_shared_client_logic`,
`test_android_window_modernization`, `test_carryover_issue_fixes`, `test_desktop_email_support`,
`test_cross_app_feature_parity` — plus two harness guards and the unreferenced-string census. The branch
was restored green rather than left half-migrated: a red guard set is a worse outcome than a dialog
nobody can reach.

What each of those guards becomes is already written down in §F30 of the audit, and the model coverage
the deletion needs (seeding, validation, wiping) is in place from the previous commit, so the next
attempt is a mechanical rewrite of those 30 assertions against `ManualEntryInput`, `OtpUriParser` and
`SharedManualEntryDialog` — in one commit, since they all fail together.
