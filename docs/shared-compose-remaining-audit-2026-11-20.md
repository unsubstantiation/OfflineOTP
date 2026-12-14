# What remains before the shared Compose codebase is complete — 2026-11-20

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Audited revision: **`59a5520`** (merge of PR #199 into `master`), branch `arena/b0e002a9-offlineotp`,
clean tree. Supersedes [the earlier audit](shared-compose-completion-audit-2026-11-20.md), which was
taken at `9b12eef`; that one's P1 verdict no longer describes the tree.

This is a **source audit**: every claim below is a path or a count read out of the tree at that
revision, and every gate number was produced by running the gate in this sandbox at that revision. It
is **not** a native build, an Xcode build, a device run, a screenshot comparison or a security
certification. Nothing here re-certifies what the [active plan](shared-ui-completion-plan.md) calls
platform evidence.

The question it answers, in the plan's own words: what stands between *shared Compose renders common
state and dispatches common actions on every production platform* and *hosts execute capabilities, not
alternative business workflows*.

## How the numbers were taken

```bash
git rev-parse --short HEAD                                   # 59a5520
wc -l ios/App/Sources/*.swift ios/Sources/OfflineOTPKit/*.swift
find ui-foundation/src/commonMain -name '*.kt' | wc -l       # files; cat … | wc -l for lines
grep -rc 'Text("' ui-foundation/src/commonMain --include=*.kt | grep -v ':0'
grep -rhoE '<string name="[a-z0-9_]+"' app/src/main/res/values/*.xml | sort -u | wc -l
# unreferenced names: set difference against all .kt/.java/.xml/.swift outside res/values*
bash scripts/kotlin-sandbox/compile-ui.sh; bash scripts/kotlin-sandbox/compile-desktop.sh
bash scripts/kotlin-sandbox/run.sh
PYTHONPATH=/tmp/audit-python-deps python3 -m unittest discover -s scripts/tests -t .
```

## Verdict

| # | Was | What remains | Status | Evidence |
|---|---|---|---|---|
| R1 | P1 | Localisation is half done: the catalogue is mapped, 50 literals are not; the new names have no translations | **gap** | 50 `Text("…")` in 9 shared files; 129 `compose_*` names, 0 `values-*` entries; 69 unreferenced names |
| R2 | P2 | iOS is still a Swift application hosting one Compose view | **gap** | 27 Swift files / 7,897 lines + kit 25 / 2,614; dispatch 922 lines across 3 functions; 41 shared dialogs rendered with English defaults |
| R3 | P3 | The vault screen has two composition roots in shared code | **difference** | `PortableVaultScreen` 265 lines (1 caller: `iosMain`); `VaultScreen` 122 lines (`:ui`, Android + desktop) |
| R4 | P4 | No Kotlin tests exist for the shared UI modules | **gap** | 0 test source sets in `ui-foundation`, `ui-contract`; 411 JVM tests live in `ui-model/src/desktopTest`; 150 Python modules carry text guards |
| R5 | P5 | Host orchestration is still large and platform-specific | **gap** | `app/src/main` 75 files / 20,021 lines; `MainActivity` 3,495; `AndroidVaultController` 2,200 with a 72-line, 16-branch `when (command)` |
| R6 | P6 | Android device tests run against a renderer production no longer uses | **difference** | `app/src/androidTest/…/View/EntriesCardAdapter.kt`; 26 androidTest files |
| R7 | P7 | Dead surface area is accumulating faster than it is pruned | **gap** | 69 unreferenced string names; 22 layouts (2 unreferenced); `RestoreModeComposeView` 0 call sites |
| R8 | P8 | Settings are read on three different models | **difference** | Android 49 `getBoolean(` + 40 `is…Enabled()` sites; desktop uses typed `*Settings` objects; iOS keeps them in its own store |
| R9 | P9 | No guard pins which capability each host may execute | **unverified** | action keys are matched per host in Swift (137 `controller.` calls), Kotlin (`when (command)`) and desktop `when` — no single table, no test that compares them |

Rendering sharing itself is **wired**: nothing in production renders the vault through Swing or
SwiftUI, `ui-contract` has no `Text("…")` at all, and every user-visible string that reaches a shared
Composable arrives as a parameter. The remaining work is localisation coverage, the iOS cutover, test
ownership of the shared layer, and pruning.

---

## R1 — localisation is half done, and the translations do not know the new names

**Evidence.** Since the previous audit, the Android face of three word catalogues exists and is
guarded: `AndroidVaultStrings` (87 catalogue fields → resources), `AndroidEmailDialogStrings` (50),
`AndroidBackupDialogStrings` (34), all in `app/src/main/kotlin/com/fairuniversal/offlineotp/ui/`. The
vault's tab strip and sort menu stopped being hard-coded inside `VaultStrings`.

What has not moved: **50 `Text("…")` literals in 9 files** under
`ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/` —

```
vault/AutomaticBackupDialog.kt      12
vault/HardwareOathDialog.kt         10
vault/LinScpExportDialog.kt          7
unlock/NewVaultRestoreDialog.kt      7
vault/EncryptedExportDialog.kt       4
vault/CameraCaptureDialog.kt         4
unlock/HardwareTransportDialog.kt    4
vault/EmailChoiceField.kt            1
unlock/SharedSetupShell.kt           1
```

plus 505 quoted literals of twelve characters or more in the module (labels, error text, `draft["…"]`
keys — the last are data, not prose, and need sorting before a rule is enforced).

The host layer still assembles its own sentences: `AndroidVaultController.kt` contains 31 literals of
25 characters or more (`"The entry or session changed."`, `"Invalid email credentials."`, …), and
`IntroScreenActivity.kt:1108` builds `"Use at most ${InputPolicy.MAX_TEXT_CHARS} characters."` by
interpolation.

And the new names are only half a feature: `values/strings_compose.xml` holds **129 names**, and
`grep -rl 'compose_' app/src/main/res/values-*/` returns **nothing** — all 32 locale directories are
silent about them, so every shared screen is now *able* to be translated and still is not. In the
same tree, **69 of 744** unique string names are referenced by nothing (`about_*` dominates; the About
screen moved to the shared catalogue).

**Status:** gap — narrowing, and larger than the evidence above says. Read the next paragraph before
the count: the 50-literal table and every later number were `grep -c 'Text("'`, which is only one of
the two call forms. The older shared dialogs write `Text(text = "…")`, and none of those were counted,
so the real remaining surface was never 50 — measured properly it was 160 call sites in 31 files after
chunk 10c, 156 of them in files with no wording value at all.

Narrowed since this page was written, three times. Chunk 10a moved the export prompt into
`BackupDialogStrings` (12 messages, `title`/`description` now nullable, 46 fields, no hole in the backup
surface); chunk 10b moved the other two prompt surfaces into values of their own —
`AutomaticBackupDialogStrings` (12 messages, 20 members: three formatters, so a translation may move the
`Encryption:`/`Destination:`/`Periodic interval:` word order) and `HardwareOathDialogStrings` (10
messages across the account list, the delete and the rename confirmations, 25 members, two of them
account-label formatters). The list is desktop-only, so its value has no Android face; the two
confirmations *are* Android-reachable (`HardwareOathDeleteComposeView`,
`HardwareOathRenameComposeView`), so `AndroidHardwareOathDialogStrings` maps all 25 fields to
`compose_oath_*` resources resolved in `HardwareKeyActivity`.

Chunk 10c did the first-run restore (8 messages, into `BackupDialogStrings`, now 54 fields) and the
LinSCP export prompt (12 messages, new `LinScpExportStrings`, with `AndroidLinScpExportStrings` behind
it). Chunk 10d did the largest shared form, `SharedPasswordEntryDialog`, which had no value at all: 27
messages into a new `SharedPasswordEntryStrings` (36 members, three formatters). That form is not
rendered on Android, so — like the automatic-backup prompt — the value has no Android face yet and the
desktop and the Kotlin/Native host render the defaults.

Chunk 10e did the card-layout settings, `SharedCardLayoutDialog` — 20 messages into a new
`SharedCardLayoutStrings` (38 members), including the option words the dialog builds itself. That slice
found two user-visible strings written in `:ui-contract` instead of the dialog
(`PortableTapMode.revealTimeoutLabel` → `Stay visible until hidden` / `12s`,
`PortableCardLayout.thumbnailSizeLabel` → `Default` / `18 dp`); the dialog now composes those words and
leaves the normalisation to the contract, and the helpers still answer English for their other callers.
Migrating them is a separate decision about a module other surfaces read.

The wide count has been corrected twice. It counts call sites whose text argument may sit on the next
line (`ForestTextAction(` + newline + `text = "…"`), which the first version missed: before 10d it was
**183 in 32 files**, after 10d **156 in 31**, after 10e **136 in 30**, after 10f **121 in 29** (the
manual-entry form, 27 messages, of which twelve were written as `EntryInputField("Issuer", …)` — a shape
the pattern now covers), after 10g **108 in 28** (About), after 10h **98 in 27** (the URI import prompt), after 10i **91 in 26** (the hardware transport handoff,
the first value with no Android face — Android's transport prompt is native, so no resource was added),
after 10j **84 in 25** (the LinSCP import prompt), after 10k **78 in 24** (the camera capture prompt,
the second value with no Android face — Android's scanner is native), after 10l **72 in 23** (the FairEmail
backup import), after 10m **66 in 22** (the preferences import confirmation), after 10n **60 in 21** (the
browser/password-file import, whose two modes are four names rather than a glued-on "Selected: " prefix),
after 10o **54 in 20** (the email-account form).

**Chunks 10q migrated the two files that table revealed.** `HardwareEnrollmentDialog` and
`SharedVaultEntryDialog` were both fully parameterised — English only as `String = "…"` defaults — so the
narrow list had no entry for them and neither was ever scheduled. Both now take a value
(`HardwareEnrollmentStrings`, `SharedVaultEntryStrings`) with nullable overrides, Android unchanged, and the
Kotlin/Native host given the seam it lacked. After 10r took `PasswordChangeDialog` (3 visible, 9 hidden — the largest single file in the corrected
census) and 10s took `PortableVaultScreen` (6 visible, 8 hidden, including seven accessibility descriptions),
10t took `SharedThumbnailPickerDialog` (5 visible, 2 hidden, plus the four dialogs that embed it),
10u took `ArchiveExportDialog` (5 visible),
10v took `PasswordExportDialog` (5 visible, including two interpolated sentences),
10w took `SharedEmailDetailsDialog` (5 visible, 7 messages, plus the iOS host's copy of the toggle title),
10x took `AutoLockDialog` (4 visible + 2 hidden, including a prefixed "Selected:" marker and the relock label),
10y took `HardwareCopyDialog` (4 visible + 1 hidden; its long notice is a public constant the value reuses),
10z took `SharedUnlockScreen` (4 visible + 1 hidden; it extended its existing `UnlockStrings` and needed no
Android face because no Android host renders it),
10aa took `StorageLocationDialog` (3 visible + 2 hidden; the three portable-folder paragraphs stay as a shared
constant the value reuses, recorded deliberately),
10ab took `HardwareUnlockDialog` (1 visible + 6 hidden — the table that exists because of this file),
10ac took the five in-flight verbs shared by four generic dialogs (`SharedProgressStrings`),
10ad took the code area's countdown suffix and both accessibility prefixes (`SharedCodeAreaStrings`),
10ae took what the page frame says about itself — the "Back" label on the shared page chrome and the
`Step 1 of 3` counter in the setup shell (`SharedNavigationStrings`, `SharedSetupStrings`) —
and 10ah took the last literal the wide table could see, the choice button's `"$label: $value"` line and its
`"Unknown ($value)"` fallback, while 10af and 10ag took the two English constants that lived in `:ui-contract` and
were therefore invisible to both tables. The surface is **2 prose literals in 2 files (0 visible, 2 hidden)**, both KDoc phrases —
the wide table is empty for the first time, and what remains is the helper-shaped table only.

10ai then took the two LinSCP files: the import field's hard-coded vault-password label became
`LinScpImportStrings.secretLabel` with a nullable host override, and `LINSCP_PLAIN_WARNING` moved from the export
dialog into the value file where its default belongs.

10aj took the settings-export disclosure, which carried five English defaults in its signature — the shape the
census cannot see — and one of them, the long message paragraph, was still reaching Android users while the three
strings the activity passed were translated.

10ak moved the two "shared constants kept on purpose" into the value files they were already defaulting —
`DEFAULT_HARDWARE_COPY_NOTICE` and `DEFAULT_STORAGE_LOCATION_GUIDANCE` are value defaults, and a `*Strings.kt` file
is where a default belongs, so the census stops counting them in a dialog.

10al took the last real one: `EntryCopyDialog`'s `title`/`cancelLabel` signature defaults became
`EntryCopyStrings`, with the parameters nullable so a host's own payload wording still wins.

What is left is **2 hidden literals in 2 files**, and neither is a sentence a user reads: two KDoc phrases
(`HideableDialog` quoting "don't show again", `SharedVaultComponents` quoting "time left in this step"). They are
recorded rather than reworded, because rewording documentation to shrink a count would hide the census's blind spot
instead of documenting it. **There is no prose literal left in the shared module that a user can read in English
when the host supplied translations.**

The setup shell is the one slice whose shared text had no Android face at the start: `SetupShellComposeView`
passed Back and Next in, but built the counter itself, and `getString(R.string.step_counter, …)` was only ever
formatted by the host. After 10ae the counter arrives as a formatter (`%1$d / %2$d`) and Android maps it, so the
"no Android host renders this" caveat no longer applies to either page-frame value.

Two English constants outside both tables have now been given seams, which is what made them *not* show up in the
census in the first place — they are functions and constants in `:ui-contract`, and the tables scan
`ui-foundation` for literals.

* `AutoLockOptions.label` — chunk 10af. `AutoLockStrings.durationLabel` is what the dialog rows and the Android
  settings row read, mapped on Android to the app's first two `<plurals>`; the function stays as the default for
  hosts without resources.
* `PortableInputBounds.EMAIL_EDIT_WARNING` — chunk 10ag. The three values the five email editors already take
  carry `warning`, all defaulting to the constant and all mapped to the single `compose_email_edit_warning`
  resource, so the paragraph is translated once rather than copied five times.

With that, **no shared user-visible English is left outside a value** that the census or a named guard does not
account for. The census itself still reads 12 prose literals in 9 files, and the remaining work is the same shape:
six dialogs' worth of hidden strings plus one label/value line.

(The "in N files" figure is the union of the two tables; the 10t–10v entries above said 19, 18 and 17 where the
measured union was 21, 20 and 19. The literal totals in those entries are correct.)

**Chunk 10p completed that measurement.** The second table in `test_shared_prose_literals.py`
(`ARGUMENT_PROSE`) counts the literals the wide pattern cannot see — helper arguments, `?:` fallbacks,
default arguments, list items — and the corrected surface is **107 prose literals in 26 files**: 54 visible
and 53 hidden. Two files (`HardwareEnrollmentDialog`, `SharedVaultEntryDialog`) had no entry in the narrow
table at all and carry twelve messages between them. Every "remaining" figure above is therefore a lower
bound; the direction of travel is true, the magnitude was not. The work list is now the pair of tables, and
both may only shrink.

A caution about this number, found in 10o: the wide count matches `Text(`, `ForestTextAction(` and
`EntryInputField(` only, so a dialog whose labels are arguments to a private `SharedEmailField("…")`
helper counts as six while carrying thirty-two strings. Chunk 10o moved the number by six and removed
about thirty-two literals. Treat the total as a measure of one shape of literal — the shape that kept
reappearing — not as a share of the remaining work.

A separate gap was found and closed alongside 10j: six shared files were compiled by no Kotlin gate at
all, four of them dialogs (`CameraCaptureDialog`, `NewVaultRestoreDialog`, `AutomaticBackupDialog`,
`PortableVaultScreen`). Four now compile in `run.sh`; the two that read `:ui-model` types are named with
their reason in `test_shared_sources_are_compiled.py`, which fails if any shared file is neither compiled
nor excluded. The count below is only trustworthy because the sources behind it are read by something.

One result deserves its own line in this section: the About slice is the first to land a value on
translations that already exist. `AndroidAboutStrings` maps five fields to the generated, already
translated `about_*` names and the four disclaimer paragraphs to `about_thumbnails_disclaimer_no1..4`, so
the shared About screen is translated on Android today rather than merely translatable. The same trick
applies to any other family — `about_*` is not the only one. Chunk 10h turned that lead into a census:
scanning every base string name against every source that could read it leaves 68 names nothing reads, of
which **16 are dormant** (translated into ~30 locales, read by nothing — roughly 480 finished translations
no screen shows) and **52 are dead** (base catalogue only). `scripts/tests/test_unreferenced_strings.py`
pins both lists, so R1's third part ("the dead names deleted") now has a ledger and a size, and the dormant
ones are revival candidates rather than deletions. The table in `scripts/tests/test_shared_prose_literals.py` is the
work list and may only shrink. The `compose_*` roster is **182** names, still with **no** `values-*` translation for any of
them.

The rest of R1 is therefore two jobs, not one: finishing ~31 shared dialogs that have no wording value
yet (the snapshot table is the work list), and only then populating the 32 locales — which needs a
translation source — plus a decision on which names are prose and which are data (`translatable="false"`).

**What completion means:** no prose literal inside a shared Composable that a host could have supplied;
every `compose_*` name either translated or explicitly marked `translatable="false"` with a reason; the
69 dead names deleted. **Exit gate:** a check that fails on `Text("…")` in `ui-foundation` outside an
allowlist, plus a locale-coverage report that names missing keys per language.

## R2 — iOS is still a Swift application hosting one Compose view

**Evidence.** `ios/App/Sources` is 27 Swift files / 7,897 lines; `ios/Sources/OfflineOTPKit` is 25
files / 2,614 lines and is still a package dependency. `ComposeVaultHost.swift` is 3,111 lines and
matches 41 `openSurface(` keys with 137 `controller.` delegations into Kotlin. The dispatch has been
split since the last audit — `surfaceState` is now 4 lines that delegate — but the work moved rather
than shrank: `buildSurfaceState` 234 lines, `surfaceAction` 527, `confirmSurface` 161 = **922 lines**
of key matching. `VaultStore.swift` is 2,242 lines and owns unlock, creation, lock, persistence
adoption and automatic-backup session state.

The Kotlin side of the iPhone is real (`PortableVaultViewController.kt`, 1,193 lines, renders
`PortableVaultScreen` at line 119 and opens 41 shared dialogs), but it renders them with the English
defaults: `EmailDialogStrings`, `BackupDialogStrings` and `UnlockStrings` are all defaulted, because
Kotlin/Native has no resource bundle and no `.strings` bridge exists yet. A test pins that so the
change is deliberate — it is still a gap.

**Status:** gap. **What completion means:** the Swift app becomes a host — window, KYC/YubiKit bridge,
file pickers — while surfaces, actions and session lifetime come from Kotlin, and the phone's wording
comes from an Apple string table the same way Android's comes from resources. **Exit gate:** the
surface/action key sets in Swift and Kotlin compared by a test, and a `.strings` file whose keys match
the catalogues.

## R3 — the vault screen has two composition roots

**Evidence.** `ui-foundation/…/vault/PortableVaultScreen.kt` is 265 lines with **one** caller
(`PortableVaultViewController.kt:119`, the iPhone). The Android and desktop hosts compose a different
root: `ui/src/jvmHostMain/…/VaultScreen.kt` is 122 lines and builds the layout itself out of the same
shared primitives — `SharedVaultScaffold`, `SharedVaultFilterHeader`, `SharedVaultList`,
`SharedVaultGlobalProgressBar`. Both are shared code, and they arrange the same screen twice.

**Status:** difference (a deliberate one until now, because the Android root carries
`VaultUiState`/`VaultActions` types the portable root does not). **What completion means:** one
arrangement, parameterised by the differences, or a documented reason the two must diverge. **Exit
gate:** a test that fails when the two roots disagree on the order of header, tools, filter, list and
empty state — or their deletion into one.

## R4 — the shared UI modules have no tests of their own

**Evidence.** Neither `ui-foundation` nor `ui-contract` declares a test source set (0 directories
matching `*Test*`). The 411 `compile-ui` tests live in `ui-model/src/desktopTest` and exercise the
presenters; the shared *UI* is verified by **150 Python modules** in `scripts/tests/` that match source
text — including the ones added for localisation (`test_android_vault_strings.py` 14,
`test_email_dialog_strings.py` 18, `test_backup_dialog_strings.py` 13). Those guards catch drift in
what is written; they cannot catch a composable that throws, lays out wrong, or loses state.

**Status:** gap. **What completion means:** at least the renderer contract and the portable screen
under a headless test (Robolectric-free JVM is already available to `ui-model`, so the same shim can
cover `ui-contract`'s pure types and `ui-foundation`'s non-Compose functions). **Exit gate:** a test
source set that the sandbox compiles, with a counted minimum number of shared-UI cases.

## R5 — host orchestration is still large, and only one platform is Kotlin-first

**Evidence.** `app/src/main/kotlin` is **75 files / 20,021 lines**. `MainActivity.kt` is 3,495 lines
and owns 725 `getString(` calls plus the lifecycle around every Compose dialog host.
`AndroidVaultController.kt` is 2,200 lines with a `when (command)` at lines 877–948 — 72 lines, 16
branches — plus 31 English literals. `ComposeDialogViews.kt` is 1,857 lines of host views.
Desktop is 4 files / 2,367 lines, the iPhone's Kotlin host 1,193, but its Swift half is R2.

**Status:** gap. **What completion means:** the host answers *capability* requests — it does not
decide order, wording or session policy. `when (command)` shrinks to capability dispatch, and the
sentences it produces come from resources. **Exit gate:** a per-host count of business decisions
(not lines) that is asserted not to grow, or the dispatch moved into `ui-contract` behind a port.

## R6 — device tests exercise a renderer production no longer uses

**Evidence.** `app/src/androidTest/kotlin/com/fairuniversal/offlineotp/View/EntriesCardAdapter.kt`
exists as test-only scaffolding (26 androidTest files). Production `app/src/main` contains no
reference to it — `test_compose_ui_module.py` pins that, and pins `androidx.recyclerview` to
`androidTestImplementation` only.

**Status:** difference (deliberate: it keeps old device assertions meaningful). **What completion
means:** device tests assert on the Compose tree, so the legacy adapter can be deleted and the
androidTest dependency dropped. **Exit gate:** zero androidTest references to the legacy renderer.

## R7 — dead surface area accumulates faster than it is pruned

**Evidence.** **69** unreferenced string names (up from 65 at the last audit). **22** layouts, of which
`dialog_encryption_progress.xml` has no reference at all and `component_authentication.xml` is
referenced only by four Python checks that pin its view ids (the known trap: it looks dead, and a guard
holds it). `component_frame.xml` and `component_tags.xml` are referenced from other layouts, so they
are alive. `RestoreModeComposeView` — added last release as a host view — has **0 construction sites**
in the repository, while `RestoreModeSelection`, the composable both real flows use, is live.

**Status:** gap. **What completion means:** every unreferenced name and file is deleted or has a guard
explaining why it stays. **Exit gate:** the dead-name count asserted to be zero or a shrinking
allowlist, and a check that fails when a new host view has no caller.

## R8 — settings are read on three models

**Evidence.** Android reads preferences directly: 49 `getBoolean(` sites and 40 `is…Enabled()` calls in
`app/src/main/kotlin`, across `Settings.kt`, the activities and `AndroidPreferencesPort`. Desktop keeps
typed per-domain objects (`DesktopAutoLockSettings.kt`, `DesktopLayoutSettings.kt`,
`DesktopAutomaticBackup.kt`). The iPhone keeps its own store in `VaultStore.swift` (2,242 lines).

**Status:** difference, trending into a gap: the same preference can be defaulted twice, and one host
can change a default the others do not see. **What completion means:** one typed settings model in
shared code, each host supplying storage only. **Exit gate:** a test that every preference key exists
in the shared model and is read through it — the existing `test_cross_app_feature_parity.py` is the
closest thing and covers only a handful.

## R9 — capability policy is unguarded

**Evidence.** The action vocabulary is matched in three places with three mechanisms: Swift's
`surfaceAction` (527 lines of key matching), Kotlin's `when (command)` (16 branches), and desktop's
`when` over commands. No test compares the sets, and no shared table declares "this host can do X".
`ui-contract` names no capability type outside the backup-resume controller's KDoc.

**Status:** unverified — nobody has measured the divergence, so this audit cannot say whether the
three lists agree. **What completion means:** a capability table in `ui-contract`, a host declaring
support, and an action refused in one place rather than three. **Exit gate:** the three action sets
extracted mechanically and compared, then replaced by the table.

---

## Already complete — do not redo

- Compose renders every production surface on Android and desktop; no Swing vault, no SwiftUI vault.
- `ui-contract` holds the portable models and projection types, has no `Text("…")` and no host types.
- The vault wording catalogue (`VaultStrings`, 87 fields) is mapped to Android resources field for
  field (`AndroidVaultStrings`), tab and sort labels included, and guarded by
  `test_android_vault_strings.py`.
- The shared email dialogs (edit, password/token, multi-identity settings) and the restore flow carry
  no visible literal; `EmailDialogStrings` (50) and `BackupDialogStrings` (34) are host-resolved and
  guarded (`test_email_dialog_strings.py`, `test_backup_dialog_strings.py`).
- Numbers and section titles travel as parameters, so `Outgoing #2 server` is not assembled in Kotlin.
- The sandbox R stub is generated from the source lists (`generate-r-stub.py --check` fails when stale).
- The 8-series behavioural chunks (account name, code grouping, concealment, action-row order, card
  wording, seeded names, delete prompt, label size, detail line, code-row gate, one removal question,
  tap read/write) are landed and pinned.

## Stale claims corrected

- The earlier audit reported a **614-line `surfaceState`**; at `59a5520` `surfaceState` is 4 lines and
  the work is spread over `buildSurfaceState` (234), `surfaceAction` (527) and `confirmSurface` (161).
  Report the three, or the next reader will think the dispatch shrank.
- "**No shared localisation**" was true at `9b12eef` and is false now: three catalogues are mapped to
  Android resources and five Python modules guard them. What remains is coverage, not architecture.
- "**65 dead string names**" is now **69** — the number moves in both directions as screens migrate.
- `RestoreModeComposeView` was described last release as a live "native picker seam"; it has no
  construction site and never had one in this tree.

## Gates measured at this revision

| Gate | Result |
|---|---|
| `scripts/kotlin-sandbox/compile-ui.sh` | 411 pass (plus 3 harness tests) |
| `scripts/kotlin-sandbox/compile-desktop.sh` | 487 (485 pass, 2 skipped) |
| `scripts/kotlin-sandbox/run.sh` | all sandbox checks passed |
| `python3 -m unittest discover -s scripts/tests -t .` | **1168**, 3 skipped (150 modules) |

## Not evidenced

No Android build, no Xcode build, no device, no desktop window. The Swift-side counts are text, and
the Kotlin changes that only Android compiles are pinned by text guards plus the sandbox type-check —
not by a linker. Translation quality, right-to-left layout, and whether the long restore warnings fit
a small screen in an expanding language are all unverified here. R9 is explicitly *unverified*: this
audit did not extract and compare the three action sets, so it cannot say how far they have diverged.
Nothing here is a security review: the audit reads structure, not key handling.
