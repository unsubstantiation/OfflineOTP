# Shared Compose: what is left, and the chunks that close it

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Measured at `3baf91d` (branch `arena/2452672a-offlineotp`, the merge of PR #202 into `master`). This
page supersedes the "remaining" list in `shared-compose-remaining-audit-2026-12-05.md` and keeps its
verdicts where nothing has moved. Every number below was produced by a command against this commit, and
the commands are named so the next reader can re-run them instead of trusting the table.

Two rules for this page, because the last one taught them:

* **A gap that cannot be checked is written as unverifiable, not as done.** This workspace has no Android
  SDK build, no Xcode build and no simulator. Where a chunk can only be proven by one of those, it says
  so, and the exit gate names the workflow that would prove it.
* **A red gate is a finding, not a state to live in.** The iOS build and the Kotlin/Native simulator gate
  were both red for a week and hid work behind them (`1bfe8b1`, `8aa029a`). A chunk that leaves a gate
  red has not landed.
* **A measurement is only worth the command behind it.** The layout row below used to say two layouts
  were orphaned; re-measuring at this commit with a scan that does not skip the `layout/` directory found
  three different ones and cleared the first two. The earlier number is recorded as wrong, not edited
  away.

## What closed since the 2026-12-05 audit (`3e76998` → `3baf91d`)

| Was | Now | Evidence |
|---|---|---|
| R10: five contract surfaces built their own English (137 row-shaped sentences) | **0** | `test_contract_prose_literals.py` `SURFACE_PROSE` empty |
| The controller and four more controllers held finished English (`PortableVaultController` alone 135) | **0.** `VaultControllerStrings` (139 members) behind `var strings` | PR #202, `ControllerStringsTest` |
| The card family and the delete prompt held nine sentences | **0.** `PortableCardStrings`, `VaultOperationStrings.deleteQuestion` | PR #202 |
| Contract prose census | **208 → 22**, every remaining literal named with a reason | this page |
| R7 dead surface: 68 unreferenced names, 22 layouts | pruned (`23eac12`); **3** layouts remain, all in the retired renderer's `androidTest` | `@layout/` scan |
| The iOS build had never compiled since 2026-11-30 | Swift closure result-type error fixed; shape guarded | `1bfe8b1` |
| The Kotlin/Native simulator gate failed on Cocoa 512 | Diagnosed as process context, not path; success proof moved to an app-hosted XCTest | `8aa029a` — **unverified until a run** |

## The remaining gaps, measured

| # | Gap | Measure at `3baf91d` | How it can be checked here |
|---|---|---|---|
| A1 | Contract prose outside a `*Strings.kt` file | **22**, every one named in `JUSTIFIED` with a reason; zero unnamed | `test_contract_prose_literals.file_counts()` |
| A2 | Nothing stops the next sentence from landing outside a catalogue | **closed**: the ledger is per literal with a reason, and the file-level ceilings are 0 | same |
| B1 | The iPhone has no localisation plumbing at all | **0** `NSLocalizedString`, **0** `.lproj`; **349** Swift multi-word literals across 27 files (`ComposeVaultHost` 220, `VaultStore` 81, `BiometricUnlock` 21, `ComposeUnlockHost` 10, `HardwareOathReader` 9, `HardwareFidoReader` 4) | text guards only; real proof needs the iOS build |
| B2 | No host assigns any `*Strings` value the contract now accepts | **0** assignments in `app/src/main` and `ios/App` | text scan |
| C1 | Android's Compose string file is not translated while the rest is | 32 locale dirs; `strings_settings` and `strings_backup` have 30 translations each; `strings_compose` **0** of its 347 keys (plus 9 `compose_*` keys in `strings_main`) | catalogue parity scan |
| D1 | Shared UI modules have no tests of their own | `ui-contract` (34 files / 5,965 lines) and `ui-foundation` (116 files / 10,198 lines): **0** test source sets. `ui-model/src/desktopTest` holds 411 `@Test`s | needs Gradle |
| E1 | Two vault composition roots | `PortableVaultScreen` (1 caller, `iosMain`) vs `VaultScreen` (2 callers) | unverifiable (no Compose build) |
| F1 | Host orchestration still large | `MainActivity` 3,525 lines; `AndroidVaultController` 2,202; `SettingsActivity` 1,908; `ComposeDialogViews` 1,895; `ComposeMain` 2,161 | unverifiable |
| G1 | Device tests exercise a renderer production no longer uses | `EntriesCardAdapter`/`EntryViewHolder` exist only in `app/src/androidTest`; 32 androidTest files; the three `component_card_*` layouts have no production consumer | text scan; deleting them is safe to *claim* only because the renderer is gone from production |
| H1 | Settings are read on three models | 1,308 `R.string` references in `app/src/main`; desktop typed `*Settings`; iOS keeps its own store | partly (text) |
| I1 | No capability vocabulary in the contract | 32 `openSurface` keys, 41 `openSurface` mentions in Swift; no contract type names a capability | design + text |

## The chunks

Ordered by *value per unit of proof available here*. Each lands as its own commit with its gates green.
Numbered `S1`–`S7` so they cannot be confused with the gap letters.

**S1 — Contract controller messages became values** (A1) — **landed, PR #202.**
`PortableVaultController` reads `var strings: VaultControllerStrings`; 116 members, defaults byte for
byte.

**S2a/S2b — the four remaining controllers, the card family and the delete prompt** — **landed, PR #202.**
Catalogue at 139 members plus `PortableCardStrings`; module prose 208 → 43 → 34.

**S2c — Name every literal that is left, and move the ones that are screen text** (A1, A2) — **landed.**
The eight empty-state and countdown sentences became `PortableEmptyStateStrings` (nine members, held by
`PortableVaultState.strings`) and `PortableCardStrings.stayVisible`. The census now says *why* a literal is
allowed instead of only counting it: `JUSTIFIED` names all 22 that remain, one at a time, with a reason —
two `toString` diagnostics, the About screen's library table, and the SSH editor warning that is already
the default of three `*Strings` values — and `FILE_PROSE` is empty, so a new sentence anywhere in the
module fails on its own. The four `PortableVectorDocument` hits the previous audit recorded were the
census's own bug: `quote != '"'` desynchronised the quote scanner, which now skips char literals.
*Evidence:* `literals_by_file()` reports 22 literals, `JUSTIFIED` 22, none unexplained or stale; sandbox
green; the empty state and the countdown print the same text as before.

**S3 — Bound the device-test surface the Compose cutover left behind** (G1) — **landed as a measurement.**
`EntriesCardAdapter`, `EntryViewHolder` and the three `component_card_*` layouts survive only in
`app/src/androidTest` — and in `Checks.kt`, which instantiates both and reflects on the view holder, so
they are compiled by the sandbox too. `test_device_test_surface.py` now names the three test-only layouts
with a reason each and fails if the set grows, if a layout stops being referenced anywhere, or if the
retired renderer reappears in production.
*Why not delete them:* the only verifier of a device test is a device run, and this workspace has none.
Removing two instrumentation tests, their adapter, three layouts and two `Checks.kt` blocks, then calling
it green because Python still passes, is exactly the claim this page exists to prevent. It stays named
here so the next reader knows the set is bounded, not invisible.

**S4 — Give the iPhone the same string seam the other hosts have** (B1, B2 — 349 literals) — **bounded,
not migrated.**
`test_ios_string_surface.py` records every Swift file's count as a ceiling that can only shrink, records
the eighteen sentences spelled both in Swift and in a contract catalogue (the migration's first targets,
and a number that may only go down), and records the absence of localisation — that last test is written
to go red when the seam lands, so it cannot quietly become a rule.
*What is left:* the seam itself — a Swift value mirroring `VaultStrings`, eight catalogue assignments, and
the migrations in order (`BiometricUnlock` 21, then `ComposeVaultHost`'s 220, then `VaultStore`'s 81).
*Exit gate:* the ceilings fall file by file, the duplicate count reaches zero, and the iOS build runs.
Neither of the last two can be proven here.

**S5 — Android Compose catalogue parity** (C1) — **landed as a guard.**
`test_compose_string_catalogue.py` checks the three things a scan can decide: every key in
`strings_compose.xml` (347, plus nine `compose_*` keys that live in `strings_main.xml` — Compose's words
are split across two files and both are now read) is read by Kotlin; every `R.string.compose_*` the code
reads is defined exactly once; and a locale that translates the catalogue at all must translate at least
90% of it, so a partial file cannot pass as a localised screen. It also pins the header's instruction to
a translator, which is the only place the fallback behaviour is written down.
*Not done, and not this chunk's:* the translation. 32 locale directories exist, `strings_settings` and
`strings_backup` are translated in 30 of them, and the Compose catalogue in none. Android falls back to
English silently, which is why the gap survived the migration.

**S6 — Capability vocabulary in the contract** (I1).
Name the capabilities (`Backup`, `Hardware`, `Camera`, `FilePicker`, …) in `:ui-contract`, map the 32
surface keys and the hosts' action sets to them, and guard that no host offers an action the contract does
not name. *Exit gate:* a Python diff of the three hosts' dispatch tables against the contract list.

**S7 — Tests for the shared UI modules** (D1).
The only chunk that needs a real Gradle/KMP test run, and therefore the only one this workspace cannot
finish. Prepare the source set, the runner wiring and a first test; leave the run to CI.

**Not chunked, and why.** E1, F1, H1 are architectural cutovers that need a Compose build, an Android
device or the iOS app to verify. They are named above so they stop being rediscovered as "unknown", but
writing them blind would be exactly the kind of change this page exists to avoid.

## What CI owes this branch

`kotlinc-jvm 2.5.0` compiling `ui-contract/src/commonMain` is not the Gradle/KMP build: no Android
variant, no `iosArm64` target, no Compose plugins, no `:ui-model` consumer. Nothing here ran `./gradlew`,
an Android build, an Xcode build or a simulator. The iOS build was already red on `master`; no chunk above
claims to have fixed it.
