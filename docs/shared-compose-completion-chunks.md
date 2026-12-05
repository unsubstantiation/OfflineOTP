# Shared Compose: what is left, and the chunks that close it

Measured at `8aa029a` (branch `arena/3c3e5cb5-offlineotp`, based on `f094a38`). This page supersedes
the "remaining" list in `shared-compose-remaining-audit-2026-12-05.md` and keeps its verdicts where
nothing has moved. Every number below was produced by a command against this commit; the commands are
named so the next reader can re-run them instead of trusting the table.

Two rules for this page, because the last one taught them:

* **A gap that cannot be checked is written as unverifiable, not as done.** This workspace has no Android
  SDK build, no Xcode build and no simulator. Where a chunk can only be proven by one of those, it says
  so, and the exit gate names the workflow that would prove it.
* **A red gate is a finding, not a state to live in.** The iOS build and the Kotlin/Native simulator gate
  were both red for a week and hid work behind them (`1bfe8b1`, `8aa029a`). A chunk that leaves a gate
  red has not landed.

## What closed since the last audit (`3e76998` → `8aa029a`)

| Was | Now | Evidence |
|---|---|---|
| R10: five contract surfaces built their own English (137 row-shaped sentences) | **0.** Each takes a `*Strings` value through a `var strings` property | `test_contract_prose_literals.py` `SURFACE_PROSE` is empty; all five files asserted at zero |
| Moved text broke 11 guards across 6 modules | Retargeted at row id + value word, none deleted | green suite |
| The iOS build had never compiled since 2026-11-30 | Swift closure result-type error fixed; shape now guarded | `1bfe8b1`, `test_swift_bridge_compile_contracts.py` |
| The Kotlin/Native simulator gate failed on Cocoa 512 | Diagnosed as process context, not path; tests split, success proof moved to an app-hosted XCTest | `8aa029a` — **unverified until a run** |
| R7 dead surface: 68 unreferenced names, 22 layouts | Pruned with a guard (`23eac12`); 2 layouts still orphaned, see A3 | `test_dead_surface.py` |

## The remaining gaps, measured

| # | Gap | Measure at `8aa029a` | How it can be checked here |
|---|---|---|---|
| A1 | Contract controller messages were English inside the controller | **closed by S1**: `PortableVaultController.kt` went from **135** three-word literals to **0**; the module now holds **73** across 10 files, all outside the controller | Kotlin sandbox compile + `test_contract_prose_literals.py` |
| A2 | Other contract files still own sentences | **34**, down from 73: `PortablePresentation` 27, `PortableVectorDocument` 4, `PortableInputBounds` 3. Every message-bearing controller, the card family and the delete prompt are done (S2a, S2b) | same |
| A3 | Two layouts are referenced by nothing | `component_frame`, `component_tags` (20 layouts, 18 referenced) | text scan |
| B1 | The iPhone has no localisation plumbing at all | **0** `NSLocalizedString`, **0** `.lproj`; **269** Swift multi-word literals (`ComposeVaultHost` 151, `VaultStore` 79, `BiometricUnlock` 17, `HardwareOathReader` 8, `ComposeUnlockHost` 6, `HardwareFidoReader` 5) | text guards only; real proof needs the iOS build |
| B2 | No host assigns any `*Strings` value the contract now accepts | 0 assignments across `ios/App/Sources` and `app/src/main` | text scan |
| C1 | Android's Compose string file is not translated while the rest is | 32 locale dirs; `strings_settings`/`strings_backup` have 30 translations each, `strings_compose` **0** | catalogue parity scan |
| D1 | Shared UI modules have no tests of their own | `ui-foundation`, `ui-contract`: **0** test source sets. 411 tests live in `ui-model/src/desktopTest`; the sandbox runs 214 checks | needs Gradle; the sandbox cannot host a real source set |
| E1 | Two vault composition roots | `PortableVaultScreen` (1 caller, `iosMain`), `VaultScreen` (2 callers: Android view, desktop main) | unverifiable (no compose build) |
| F1 | Host orchestration still large | `MainActivity` 3,525 lines; `AndroidVaultController` 2,202; `ComposeDialogViews` 1,916; `ComposeMain` 2,161; desktop host 4 files / 2,395 | unverifiable |
| G1 | Device tests exercise a renderer production no longer uses | `EntriesCardAdapter`/`EntryViewHolder` exist only in `androidTest`; 32 androidTest files | unverifiable without a device |
| H1 | Settings are read on three models | 1,308 `R.string` references in `app/src/main`; `getBoolean(` in 5+ files; desktop typed `*Settings`; iOS keeps its own store | partly (text), really unverifiable |
| I1 | No capability vocabulary in the contract | 32 `openSurface` keys, 525-line `surfaceAction`; no contract type names a capability | design + text |

## The chunks

Ordered by *value per unit of proof available here*. Each one is sized to land as its own commit with
its gates green. They are numbered `S1`–`S7` so they cannot be confused with the gap letters above.

**S1 — Contract controller messages became values** (A1, 135 literals) — **landed.**
`PortableVaultController` now reads every message it hands a host from `var strings:
VaultControllerStrings`, a `data class` of 116 members in the same package: 113 sentences and 3
functions, because "1 entry" against "2 entries" is a plural pair a language owns rather than a suffix.
The defaults are the strings the controller already produced, byte for byte, so a host that assigns
nothing renders exactly what it rendered before. Surface keys, operation codes and diagnostics stayed
out on purpose: a translated key stops matching.
*Evidence:* `git show <this commit>:…/PortableVaultController.kt | grep` finds no three-word literal;
`test_contract_prose_literals.py` holds the file at 0 and `ControllerStringsTest` (5 tests) checks the
catalogue is a `data class`, that every member renders something, and that the three counted messages
are still functions. The module compiles under `kotlinc-jvm 2.5.0` (which is not the Gradle build — see
below), and a generated `main` printing all 116 members plus both plural forms of each counted message
was diffed against the literals in the parent commit: same text, no additions, no omissions.

**S2 — Triage and clear the contract's remaining prose** (A2, 73 literals across 10 files) — **in
progress.**
*S2a, landed:* `PortableFileArrivalController`, `PortableNewVaultRestoreController`,
`PortablePayloadImportController` and `PortableRekeyInput` (30 literals) now read
`VaultControllerStrings`, which grew by 23 members to 139. The two `object`s keep their old call shapes,
because Swift calls them through the Kotlin/Native bridge and a default parameter would have changed the
exported selector: `validationError(…)` and `recoveryMessage()` stay, with `strings`-taking overloads
beside them, so iOS still compiles against English defaults until S4 hands it a value. The one constant
that could not survive, `PortableRekeyInput.RECOVERY_MESSAGE`, went with the sentence; the test that
compared against it now compares against `VaultControllerStrings().rekeyRecovery`.
*S2b, landed:* the card family and the delete prompt (9 literals). `PortableCardStrings` is the fifth
catalogue: the three card labels, the archive line, the countdown sentence and the three accessibility
descriptions. Its members hang off `PortableCardStrings.current`, because `PortableCardText`,
`PortableCardDetail` and `PortableCodeFormat` are stateless objects with no instance for a host to
assign; `PortableCardText.PIN_REQUIRED` and its two siblings became getters onto it, so no caller — Kotlin
or Swift — changed shape. The delete question moved into `VaultOperationStrings.deleteQuestion`, which
the surface now asks and `VaultDeletePrompt` delegates to. Ten guards were retargeted at the new homes;
none were deleted, and the sandbox source list grew by the three catalogues it now needs.
*S2c (remaining, 34):* `PortablePresentation`'s 27 — two `toString` diagnostics, seven empty-state and
action sentences, one dialog title, and the About screen's seventeen library/licence lines — plus
`PortableVectorDocument`'s 4 parser tokens and `PortableInputBounds`'s editor warning, which is already
the default of three `*Strings` values and only needs recording as such. *Exit gate:* the census table
names every remaining literal by file with a justification, and `FILE_PROSE` shrinks to exactly that
set.

**S3 — Delete the two orphan layouts** (A3).
Small, mechanical, and it closes R7's last loose end instead of leaving it in a table.
*Exit gate:* layouts referenced == layouts present; guard added.

**S4 — Give the iPhone the same string seam the other hosts have** (B1, B2 — 269 literals).
Introduce a Swift-side `VaultHostStrings` value (mirroring `ui-model`'s `VaultStrings`) and a way to
assign the contract's `*Strings` values — including the new `VaultControllerStrings` — then migrate in
this order: `BiometricUnlock` (17), then `ComposeVaultHost`'s surface titles, then `VaultStore`'s status
text. *Exit gate:* text guards proving no literal regressed, plus the iOS build once a run exists.

**S5 — Android Compose string catalogue parity** (gap C1).
A guard that every `strings_compose.xml` key exists in the base catalogue and is referenced; translations
themselves are a separate translation task, but the *infrastructure* being unlocalised while
`strings_settings` has 30 locales is a gap that a scan can close today. *Exit gate:* parity scan green.

**S6 — Capability vocabulary in the contract** (I1).
Define the capability enum (`Backup`, `Hardware`, `Camera`, `FilePicker`, …) in `:ui-contract`, map the 32
surface keys and the three hosts' action sets to it, and guard that no host offers an action the contract
does not name. *Exit gate:* text guard over the three hosts' dispatch tables + a Python diff of the action
sets (this turns R9 from "unverified" into a measurement).

**S7 — Tests for the shared UI modules** (D1).
The only chunk that needs a real Gradle/KMP test run, and therefore the only one this workspace cannot
finish. Prepare it (source set, runner wiring, a first test) and leave the run to CI.

**Not chunked, and why.** E1, F1, G1, H1 are architectural cutovers that need a Compose build, an Android
device or the iOS app to verify. They are named above so they stop being rediscovered as "unknown", but
writing them blind would be exactly the kind of change this page exists to avoid.

## What S1 does not prove

`kotlinc-jvm 2.5.0` compiling `ui-contract/src/commonMain` is not the Gradle/KMP build: it has no
Android variant, no `iosArm64` target, no Compose plugins and no `:ui-model` consumer. Nothing here ran
`./gradlew`, an Android build, an Xcode build or a simulator. CI owes the project one Kotlin/Native and
one Android compile of this module before S1 counts as proven beyond text and JVM bytecode.
