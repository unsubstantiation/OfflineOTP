# Cross-build inconsistencies that have no reason to be (2026-11-20)

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Every build draws from the same contract, but a contract only covers what someone remembered to put
in it. This is a pass over the things that still differ between Android, the desktop and the iPhone —
in the words on screen, in numbers that decide behaviour, and in code that exists three times because
nobody wrote down that it is one rule. It is a measurement, not a plan of record: each finding names
what differs, where, why the difference does not need to exist, and what would make it one thing.

Method: the tree was read at `a35a6e5`; the counts below come from scripts over the sources (string
literals with comments stripped, `grep`-level identifier sweeps, and file/line citations that a
reader can re-run). Nothing here was inferred from a design document. Where a number could not be
measured reliably it is marked **candidate** rather than stated as a verdict.

## Findings, most valuable first

### 1. The same failure is worded three ways, and none of it is in the string layer

User-visible English sentences composed *in host code* — not in the shared `*Strings` values and not
in Android's resource files:

| Build | Distinct English literals in host code |
| --- | --- |
| Android (`app/src/main/kotlin`) | 95 |
| Desktop (`desktop` + `desktop-compose`) | 217 |
| iPhone (`ios/App/Sources`) | 170 |

Of those, only three sentences are byte-identical on all three builds ("That password does not open
this vault.", "Incoming password", "Outgoing password"). The rest are three vocabularies for the same
events. Examples, all of them the same class of failure:

* Android, `app/…/View/AndroidVaultController.kt:242` — "The session changed."
* desktop, `desktop-compose/…/compose/ComposeMain.kt:298` — "Password change did not report success. The vault remains locked. Try your current password, then the new password if necessary. Preserve the vault files if neither works; do not create a replacement vault."
* iPhone, historical `ios/App/Sources/VaultStore.swift` wording — "Vault password updated. Turn quick unlock back on if desired." (subsequently moved to `ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultControllerStrings.kt:159` and `ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultControllerStrings.kt:164`).

Why it does not need to differ: the *event* is the platform's, the *sentence* is the product's.
`docs/translation-coverage.md` already records that the iPhone has no string table and that
security-adjacent words stay English by decision — that decision is about translating, not about
writing the sentence three times in three places, where it drifts.

The shared move: one message catalogue in `ui-contract` (key + argument kinds, no platform types),
with the hosts supplying words exactly as they supply `*Strings` today. Android resolves translated
resources; the desktop and the iPhone answer English from one table, which is the recorded decision.
Guard: no host file may contain a sentence literal that the catalogue does not already name.

### 2. The transient message lived 5 s, 2.5 s, and until the next action — **closed**

`SharedFeedbackBanner` (`ui-foundation/…/ui/vault/SharedVaultScreen.kt:116`) is one component with no
timer, and its KDoc said so: hosts own expiry. They answered with three numbers — `5000L` behind one shared helper, `TimedNotice` (`ui/…/ui/host/TimedNotice.kt`), called from the four Android
hosts (`MainActivity.kt:309`, `BackupActivity.kt:484`, `SettingsActivity.kt:197`, `AboutPageHost.kt:115`),
`Date().addingTimeInterval(2.5)` on the iPhone (`ios/App/Sources/ComposeVaultHost.swift`), and on the
desktop no timer at all, where `copyNotice` survived until the next user action.

What the fix does *not* do is move expiry into the banner, which is what this finding first proposed. The
notice belongs to a screen's lifetime, and each host has to be able to drop it when that screen goes
away — Android publishes a revision from its Compose view and dismisses only that revision, the desktop
holds a string beside the vault it belongs to, the iPhone stamps a date it checks on refresh. Ownership
stays where it is; the *lifetime* is `SharedFeedback.DURATION_MS` (5 s, `ui-foundation/…/ui/vault/
SharedFeedback.kt`), which all three builds read, including the iPhone through
`SharedFeedback.shared.durationSeconds` and the desktop through a `LaunchedEffect` on `copyNotice`.

One channel is deliberately outside the timer: while an automatic backup has failed, the iPhone and the
desktop show that failure instead of the transient notice, and it waits for the user's dismissal. A
sentence that asks for an action should not disappear while it is being read.

Guarded by `scripts/tests/test_feedback_lifetime.py`: the constant is declared once with its derived
seconds, every Android host schedules from it and none types a duration, the iPhone does not stamp a
literal expiry, the desktop's timer clears the notice it was started for, and the failure channel is not
on it.

### 3. The Thunderbird CSV cap is 4 MB on Android and the desktop, 8 MB on the iPhone

* Shared rule: `shared-domain/…/domain/ThunderbirdCsvCodec.kt:23` — `MAX_FILE_BYTES = BrowserCsvCodec.MAX_FILE_BYTES` (4 MB at `BrowserCsvCodec.kt:7`).
* Android: `app/…/Activities/MainActivity.kt:1960` reads with `ThunderbirdCsv.MAX_FILE_BYTES`.
* Desktop: `desktop/…/control/DesktopThunderbirdImport.kt:36` — same constant.
* iPhone: `ios/App/Sources/SharedEmailEntryAdapter.swift:12` — `data.count <= 8 * 1024 * 1024`.

A 5 MB Thunderbird export imports on the iPhone and is refused on the phone, and the two refusals do
not even name the same thing (the bridge throws `invalidThunderbirdCsv`, the shared codec answers
`TOO_LARGE`).

Why it does not need to differ: the bound is already a shared value; the Swift bridge did not read it.

The shared move: no bounds in Swift at all. The same pattern repeats **nine times** — `16 * 1024 *
1024` at `SharedPersistenceAdapter.swift:13`, `:123`, `:179` and `SharedVaultCrypto.swift:14`
(`+ 128`), `8 * 1024 * 1024` at `SharedEmailEntryAdapter.swift:12`, `:29`, `:36`, and `4 * 1024 *
1024` at `SharedInterchangeAdapter.swift:70` and `SharedPasswordEntryAdapter.swift:26`, where the
Kotlin constants are `VaultProtocol.MAX_DOCUMENT_BYTES`, `FairEmailImport.MAX_BYTES` and
`BrowserPasswordCsv.MAX_FILE_BYTES` (`VaultProtocol.kt:149`, `FairEmailImport.kt:19`). A guard over
`ios/App/Sources` for a `1024 * 1024` literal would hold all nine.

### 4. One field, three validators: the HOTP counter — **closed**

The same question — "may this text become a counter?" — was answered in three places, differently:

* Android, `app/…/View/EntryActionDialogs.kt` — `text.isNotEmpty() && text.toLong() in 0 until Long.MAX_VALUE`;
* desktop, `desktop/…/control/DesktopEntryActions.kt:188` — `text.trim().toLongOrNull()?.let { it in 0L until EntryUsage.MAX_COUNTER }`;
* desktop again, in the same file, `submitCounter` — `counterText.trim().toLongOrNull()` then
  `parsed < 0L || parsed >= EntryUsage.MAX_COUNTER`.

This audit found the first two; writing the fix found the third, which is the one that could *drop a
value the dialog had just accepted*: `isValidCounter` refused `MAX_COUNTER` and so did `submitCounter`,
while the phone's dialog accepted it and then let the entry model refuse it after the sheet closed.

Closed by `CounterAdvance.isValidText` / `CounterAdvance.isValidValue`
(`shared-domain/…/domain/CounterAdvance.kt`): trim, digits only, `0..MAX_COUNTER` — where
`MAX_COUNTER` is accepted because it is the value a chip stops at, and `next` refusing to advance
from it is what stopping means. Both hosts now ask that one function; the characters are checked
before the number because `String.toLongOrNull` follows the platform's number grammar, so a rule
that leaned on it alone would read Arabic-Indic digits on the JVM and refuse them on Kotlin/Native.
Guarded by `scripts/tests/test_counter_input.py` (no host re-states the range) and by
`CounterAdvanceTextTest` plus a sandbox check.

### 5. The shared UI still spells its spacing as numbers

`ui-foundation` uses 66 `dp` literals across 15 distinct values, and references
`SurfaceRowMetrics` — the object that exists to name them — 9 times. The most repeated are 8 dp
(18×), 6 dp (11×), 2 dp (6×), 10 dp (5×), 12 dp (4×). The audit's own row-rhythm section records
that "8 dp between every row, 2 dp after a group" was made a rule; the numbers behind the rule are
still typed by hand in most places.

Why it does not need to differ: it is one design system, drawn once. This is the only build-side area
where the divergence is *inside* the shared module rather than across it — and the Swift side has its
own numeric layout, so the two never meet.

The shared move: extend `SurfaceRowMetrics` to the 15 values and pass a guard (the shape
`scripts/tests/test_toggle_row.py` already uses) that no Compose file in `ui-foundation` may contain
a bare `dp` literal.

### 6. Atomic publication promises three different things

The *interface* is shared (`FileByteStore.writeAtomic` in `shared-domain`); the guarantee is not:

* Android, `app/…/Utilities/FileHelper.kt:24` — `AtomicFile`, `fd.sync()`, `finishWrite`, then a
  **full read-back comparison** of the written bytes, throwing if they differ;
* desktop, `desktop/…/storage/AtomicFiles.kt:20` — a staging file created owner-only, `fd.sync()`,
  `ATOMIC_MOVE`, and a non-atomic fallback when the platform refuses the move;
* iPhone, `ios/App/Sources/SharedPersistenceAdapter.swift:178` — a size check, then the shared
  `IosAtomicFileStore`.

The read-back verification exists on one build only. Either it is worth its cost on the phone — in
which case the desktop and the iPhone do not have the guarantee the codebase believes it has — or it
is not, and the phone pays for a full re-read of every vault write for nothing. **Candidate**: this is
a question about intent, and this audit cannot answer it.

The shared move: whatever the answer, state the guarantee once (`VaultSaveExecutor` or a documented
`FileByteStore` contract) and let each platform implement exactly that.

### 7. Shared surfaces nobody calls, pinned by guards that read their text — **closed**

* `RestoreModeDialog` (`ui-foundation/…/ui/vault/RestoreModeDialog.kt`) was declared and called from
  nowhere in production — Android, desktop, iOS or shared. Three guards
  (`test_backup_dialog_strings.py`, `test_build_unification.py`, `test_shared_ui_feedback.py`) read its
  text, so what was pinned was the wording, not that anyone sees it. The live surface is
  `RestoreModeSelection`, embedded by `EncryptedRestoreDialog` (merge by default, state in that file),
  and the file is `RestoreModeSelection.kt` now.
* `EntryPinDialog` (`ui/src/jvmHostMain/…/ui/vault/EntryPinDialog.kt`) was likewise uncalled; the live
  path is `SharedEntryPinDialog`. What the adapter did carry was wrong as well: it passed
  `InputPolicy.MAX_TAG_CHARS` as a PIN length.

Closed by deleting both, re-pointing the guards at the surfaces that are drawn, and adding
`scripts/tests/test_shared_surface_usage.py`: every `@Composable` declared in a shared module must have
a call site outside its own declaration — a composable drawn only by its own file counts, one that
nobody calls does not.

One loose end was left on purpose: `BackupDialogStrings.modeTitle`, `modeBody`, `chooseToReplace` and
`chooseToMerge` were used only by the deleted dialog and are now unreferenced. Removing them means
`compose_backup_mode_title` out of 31 locale files and the coverage counts in
`docs/translation-coverage.md`, which is the R1 translation sweep, not this pass. They are recorded
here so the sweep finds them.

### 8. Two catalogs of the same preference vocabulary — **corrected, and guarded**

There are three preference catalogs, one per build, and two of them state the same `ui_*` vocabulary:

| Catalog | Entries | Vocabulary |
| --- | --- | --- |
| `PreferencesExport.catalog` (`core/…/Utilities/PreferencesExport.kt:125`) — the phone's | 47 `pref_*` + `secret_backup_password` | Android's own names |
| `PreferencesExport.desktopCatalog` (`PreferencesExport.kt:199`) | 24 `ui_*` | the shared names |
| `IosPreferencesCodec.catalog` (`shared-domain/…/domain/IosPreferencesCodec.kt:14`) | 23 `ui_*` at the time of writing; 24 since the fifth pass added `ui_theme` | the shared names |

An earlier version of this finding said `PreferencesExport.catalog` lists 25 `ui_*` keys, and that "one
guard compares them". Both were wrong. 25 is the number of `ui_*` *constants* the file declares, not
catalog entries — the phone's catalog contains none of them, because the phone's settings are not named
`ui_*`. And no guard compared the two `ui_*` lists: `test_preferences_export.py` names the iOS file and
the desktop catalog separately, and never puts them side by side.

Measured from the lists themselves, the desktop's and the iPhone's differ by exactly one key,
`ui_minimize_on_copy` (the iPhone has no such setting), and every key they share carries the same kind.
`ui_used_tokens_shown` is not a catalog entry on either side; it is device-bound on the iPhone.

Why it does not need to differ: two hand-kept lists of one vocabulary drift by default; that the current
difference is correct is luck, and until now nothing checked it.

Guarded by `scripts/tests/test_preferences_catalogs.py`: the recorded key is the only difference, no
kind drifts where the keys meet, and the phone's catalog declares each key once. The shared move — one
`ui_*` catalog in `shared-domain` with a per-platform refusal list, which is what
`IosPreferencesCodec.deviceBound` already is — remains open.

### 9. Shape: two modules with a source set of the same name

`ui-model/src/jvmHostMain` and `ui/src/jvmHostMain` both exist and both mean "the JVM/Android host
side". `CardLayoutDialog` (`ui/src/jvmHostMain`) and `SharedCardLayoutDialog`
(`ui-foundation`) are two names for two different things, and `ui-foundation` has no test source set
at all (recorded as R4 in `docs/shared-compose-remaining-audit-2026-12-05.md`). Nothing here breaks;
all of it makes the next reader open three directories to answer "where does this live".

## Where the verification does not reach

Not a UI difference, but the same class of problem: something true of the tree that nobody sees.

* **`Compose desktop validation` is `workflow_dispatch` only.** It is the one workflow that runs
  `:core:test`, `:ui-model:desktopTest`, `:ui-contract:desktopTest`, `:ui-foundation:desktopTest`,
  `:desktop:test` and `:desktop-compose:test` — so every Kotlin test outside `ui-contract`'s common
  set runs only when a person dispatches it. Its most recent run failed (2026-12-07). What runs on
  every push instead: the Kotlin sandbox (app sources, `core`, `ui`, a subset of `shared-domain`, plus
  `ui-contract`'s common tests), `:desktop-compose:packageDesktop` (which compiles), and the three
  platform builds.
* **`Kotlin Native iOS validation` runs `:ui-model:desktopTest` on every push, and it was red for one
  test in a stale fixture.** The name, from a run's log: `VaultToolsTest[desktop] >
  everyToolRoutesOnceInStableGroupedOrderWithoutInvokingAdd[desktop]`, `java.lang.AssertionError` at
  `VaultToolsTest.kt:40`, `411 tests completed, 1 failed`. The cause was not a product fault: when
  `HIDE_ISSUER` became a desktop tools row (`VaultSurfaceCatalogue.kt:177`), `VaultTool` gained a
  twenty-ninth constant and the test's hand-written fixture of callbacks did not, so
  `assertEquals(VaultTool.values().toList(), available(actions))` could no longer hold. The fixture, the
  expected call order and the call count are the enum's now, and
  `scripts/tests/test_vault_tool_routing.py` recomputes all three from `VaultTools.kt`, `VaultActions.kt`
  and the test itself, so the next row added fails in seconds here instead of on a macOS runner — which
  is where this hid, and why nothing reachable from here had run that test since the row was added.

* **`iOS build` reaches the Swift compile only after a thirty-minute link, and that step's budget was
  exactly thirty.** A dispatch on `8d65d2e` reported the framework step's own output: `BUILD SUCCESSFUL
  in 30m 6s`, `xcframework successfully written out`, and then `The action 'Build required Compose
  presentation XCFramework' has timed out after 30 minutes` — the build succeeded and the step was
  killed eleven seconds later. The step also ran the four desktop test tasks before the link, so the
  run failed after passing and took those results with it. The link is its own 60-minute step now, the
  tests are a 20-minute step before it, and both workflows state the same budget for the same link
  (`kotlin-native-ios-validation.yml` had 50). Two job budgets were smaller than the sum of their own
  step limits — 120 against 175, and 90 against 97 — and now clear them, so a slow run finishes instead
  of being killed after every step passed.

The first task on the next dispatch is therefore a confirmation, not a fix: the framework step should
pass, and the Swift compile after it should run for the first time. Until a dispatch says so, the Swift
app is compiled by nothing reachable from here — which is why the Swift edits in findings 1 and 2 of
this audit's second pass are read, not compiled, and why the fix for finding 4 carries a sandbox check
as well as a JVM test.

## Recorded elsewhere, not recounted here

* Android starts an activity per page while the other builds swap pages in place — `docs/android-page-overlay-plan.md`.
* The iPhone has no string table at all — `docs/translation-coverage.md`, R1.
* The desktop's whole vault screen is hand-composed (`ComposeMain.kt`, 2,198 lines) while the other
  two builds draw the shared screen — R5 in `docs/shared-compose-remaining-audit-2026-12-05.md`.
* Host controllers still carry prose the shared model could own — R10 in the same audit.
* The phone's two dozen settings rows the other builds do not state — `docs/settings-feature-parity-2026-11-20.md`.

## What is *not* an inconsistency

Worth stating, because a sweep like this invites over-reach: the per-platform storage engines
(`AtomicFiles`, `NioAtomicFileStore`, `IosAtomicFileStore`), the preference stores, the clipboard
adapters, the QR camera capture, the KeyStore/Keychain enrolment and the SAF/`UIDocumentPicker`
flows are platform capabilities. They *should* be three implementations. What should not be three
is everything above: the sentence, the duration, the bound, the validator, the catalogue — and the
guarantee each of them makes must at least be stated once.

## What this audit does not claim

That these are all of them. The sweep sees literals, identifiers and constants; it does not see a
difference that was never written down twice — a behaviour that one build implements and another
simply forgets, with no matching name to compare. Those need the device checklists the platform
documents already keep, not a text pass.


### Shared-GUI convergence remeasurement

After moving transfer/plaintext-export and import-result/Thunderbird-preview prose
into common presentation values, the same comment-stripped distinct English-looking
host-literal measurement reports **164 desktop literals** (down from the guard's
previous 188 snapshot). This is a host-source census, not a screen count or a claim
that every remaining literal is application UI. The guard's original 10% comparison
was retained; its measured desktop reference was updated, not its tolerance widened.
The same remeasurement is **78 Android literals** and **113 iOS literals**; the
guard references now record those actual values as well. Native verification and
the outstanding GUI findings remain separate from this syntactic measurement.

After the shared-GUI consolidation (commits 0935655, d66e151 and 8456584) and the
prose-literal passes that followed, the same comment-stripped census measures
**50 Android literals**, **42 desktop literals** and **68 iOS literals**. The
guard's reference is updated to those measured values; its 10% comparison is
unchanged. This is again a host-source census, not a screen count: remaining
literals are the ones the catalogue does not yet name, and the ratchet
(`scripts/tests/test_contract_prose_literals.py`) keeps them from growing.
