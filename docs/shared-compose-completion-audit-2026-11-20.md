# Shared Compose completion audit — 2026-11-20

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

> **Superseded.** Read at `9b12eef`; the tree has moved. For the current state use
> [What remains for the shared Compose codebase](shared-compose-remaining-audit-2026-11-20.md)
> (`59a5520`), which also corrects this page's P1 verdict and its 614-line `surfaceState` figure.
> This page is kept because the P1–P9 evidence at that revision is still what the later work was
> planned against.

Reviewed revision: `9b12eef` (merge of PR #198 into `master`), branch `arena/8aa6eb32`.
This is a source audit: counts, anchors and ownership read out of the tree at that revision.
It is not a native build, a device run or a screenshot comparison, and it does not re-certify
anything the [active plan](shared-ui-completion-plan.md) calls platform evidence.

The question it answers is narrow: **what still stands between "shared Compose renders the app"
and "the shared Compose codebase is complete"** — the state the plan describes as *common Kotlin
owns authoritative models, session lifetime, durable mutations and workflows; shared Compose renders
common state and dispatches common actions on every production platform; hosts execute
capabilities, not alternative business workflows.*

## Verdict

Rendering sharing is done and wired. Nothing in production renders the vault through Swing,
SwiftUI or the old Android fragments any more (0 `javax.swing` references; 0 `import SwiftUI`;
the About fragments and their layouts are gone). What remains is not "more screens to move": it is
six ownership gaps and three cleanup items, and the largest of them is not UI at all — the iOS app
is still a Swift application that happens to host a Compose view.

| # | Remaining work | Size at `9b12eef` | Blocking? |
| --- | --- | --- | --- |
| P1 | The shared layer has no localisation | 0 `stringResource` in shared code; ~400 literal strings in `ui-foundation` alone; 32 locale dirs, 65 of 525 string names now unreferenced | User-visible regression on every migrated screen |
| P2 | iOS is still a Swift implementation, not a bridge | `ios/App/Sources` 27 files / 7,897 lines; `OfflineOTPKit` 25 files / 2,614 lines; `VaultStore.swift` 2,242 + `ComposeVaultHost.swift` 3,110 | Yes — plan chunk 7, audit A1 |
| P3 | Two screen assemblies inside the shared layer | `PortableVaultScreen` (265 lines) has exactly one caller: the iOS host. JVM/Android assemble the same parts through `:ui` (`VaultScreen.kt` 122 + `VaultComponents.kt` 141) | Silent drift between platforms |
| P4 | `ui-contract` and `ui-foundation` have no tests of their own | 27 files / 5,126 lines and 67 files / 6,937 lines with 142 `@Composable`s; neither module has a `*Test` source set | Shared layer verified by compile + text only |
| P5 | Host orchestration is still large | Android: 13 activities / 9,340 lines (`MainActivity` 3,500, `AndroidVaultController` 2,197); desktop `ComposeMain` 2,133; Android command routing still a local `when (command)` | Plan chunk 6 |
| P6 | Android device tests render through a test-only card renderer | `app/src/androidTest/.../View/EntriesCardAdapter.kt` + `component_card_{compact,default,full}.xml` exist only in `androidTest` | Evidence quality |
| P7 | Dead resources | 2 layouts (`component_authentication.xml`, `dialog_encryption_progress.xml`), 65 string names × up to 32 locales | Cleanup |
| P8 | Boolean preference tokens still have four readings | Swift 15 × `== "true"`, desktop 12 × `toBooleanStrictOrNull`, Android 27 × `getBoolean`, shared hosts 15 mixed | Import semantics |
| P9 | Capability policy is host-local and unguarded | Only the camera surface takes a capability flag (`cameraSupported`); no transport flag for NFC/USB anywhere in `:ui-contract` | Plan chunk 5/6 boundary |

## Method

Every number below is a count on `9b12eef`, reproducible with the command shown. Nothing here was
measured by rendering.

```sh
find ios/App/Sources -name '*.swift' | wc -l; find ios/App/Sources -name '*.swift' -exec cat {} + | wc -l
find ui-foundation/src -maxdepth 1 -type d            # commonMain, iosMain — no test set
grep -rc "@Composable" ui-foundation/src/commonMain   # 142
grep -rl "stringResource" ui-foundation/src ui-contract/src ui-model/src desktop-compose/src
grep -rn "PortableVaultScreen(" --include=*.kt .      # declaration + one iOS call site
for f in app/src/main/res/layout/*.xml; do ...        # reference count per layout
grep -oE '== "true"' ios/App/Sources/VaultStore.swift | wc -l
```

## P1 — the shared layer has no localisation, and the translations it replaced are still shipped

**Evidence.** No file under `ui-foundation`, `ui-contract`, `ui-model` or `desktop-compose` contains
`stringResource` or any other resource lookup. `ui-foundation/src/commonMain` holds 79 `Text("…")`
calls and roughly 400 string literals of twelve characters or more. Meanwhile `app/src/main/res` has
32 `values-*` locale directories and 525 string names, of which **65 are referenced by nothing**
(`about_label_*`, `about_description`, … — the About screen moved to the shared catalogue).

**Impact.** Every screen that moved to Compose is English-only in all 32 languages, while the
string files keep translations for screens that no longer exist. This is the migration's largest
user-visible regression and it is invisible to every current gate: the JVM tests assert the English
wording (correctly — they pin the catalogue), so nothing fails when a translation is missing.

**Completion.** One shared catalogue with platform-resolved lookups: a `PortableStrings` interface
resolved by `Constants`/`VaultStrings` keys today, backed by Android resources, a JVM bundle and an
Apple `.strings` table. Exit gate: a guard that fails when a `@Composable` in `ui-foundation`
contains a user-facing literal, plus a `values-*/` pruning pass for the 65 dead names. Do this
*before* more screens move, or the catalogue double in size twice.

**Status, 2026-11-20 (chunks 9a–9d).** The Android face exists: `AndroidVaultStrings.of(context)` maps
all 86 catalogue fields (ten tab/sort labels included, which were hard-coded in the data class until
now) onto resources, 46 of them named in the new `values/strings_compose.xml`, and `MainActivity` asks
it in both places instead of hand-copying sixteen fields. Guards: `test_android_vault_strings.py`
(14). The three shared email editors followed the `UnlockStrings` precedent, since `:ui-foundation`
may not depend on `:ui-model`: `EmailDialogStrings` (51 messages, eighteen of them formatters so a
number or a section title can move) is resolved by `AndroidEmailDialogStrings.of(context)`, and all
three dialogs are free of visible literals — 18 more guards in `test_email_dialog_strings.py`. The
iPhone still renders them with the defaults, which a test now pins so the change is deliberate. The
restore flow followed in `BackupDialogStrings` (34 messages, the long normative warnings included),
13 more guards in `test_backup_dialog_strings.py`; `ui-foundation`'s `Text("…")` literals are down from
79 to 50. What remains of this item is the part neither value reaches — the
rest of the `ui-foundation` literals (the multi-identity settings editor, the manual-entry and
password editors, the vault dialogs), the 65 dead `values-*/` names, and the iPhone's catalogue face,
which belongs to the iOS cutover (P2). Evidence and gate numbers:
`shared-ui-migration-status.md`, "Chunk 9a", "9b", "9c" and "9d".

## P2 — iOS is still a Swift application hosting a Compose view

**Evidence.** `ios/App/Sources` is 27 Swift files / 7,897 lines; `ios/Sources/OfflineOTPKit` is
25 files / 2,614 lines and is still a package dependency in `ios/project.yml`. The host's
`surfaceState(for:)` alone is 614 lines of `case` dispatch (33 surface keys, 19 delegations into the
Kotlin `PortableVaultController`, 1 surface built inline), and `ComposeVaultHost.swift` matches ~110
action and surface keys in total. `VaultStore.swift` (2,242 lines) owns unlock, creation, lock,
persistence adoption and automatic-backup session state.

**Impact.** The plan's acceptance rule — *one portable implementation per supported app screen* —
holds for rendering and not for the model: on iOS the portable presentation is assembled in Swift,
where the desktop and Android assemble theirs in Kotlin (`VaultSessionState` 449 lines,
`VaultPresenter` 487, `VaultCards`/`VaultCardPresentation` 196). Two hosts therefore share a screen
and the third shares only a screen *widget set*.

**Completion.** Move the surface registry and the presentation projection into `ui-model` (the
Kotlin host the desktop already uses), leaving Swift with `PortableVaultPresentation` construction,
`PortableVaultActions` implementation and the YubiKit bridge. Exit gate: `PortableCard`/
`PortableVaultState`/`PortableSurfaceState` construction disappears from Swift (grep guard), the
XCTest target stays green, and one workflow is migrated per commit so cancellation, generation
fences and recovery semantics move with it.

## P3 — two screen assemblies inside the shared layer

**Evidence.** `ui-foundation/.../vault/PortableVaultScreen.kt` (265 lines) is called from exactly
one place: `PortableVaultViewController.kt` (iOS). The JVM and Android hosts do not call it; they
compose the same `SharedVault*` components themselves through `:ui` adapters —
`ui/src/jvmHostMain/.../VaultScreen.kt` (122 lines) and `VaultComponents.kt` (141), plus
`ui/src/androidMain/.../VaultComposeView.kt`.

**Impact.** The shared parts are shared, but their arrangement (order, spacing, insets, which bar is
sticky) is written twice and compared by nothing. This is the same class of defect the 8a–8m chunks
kept finding — two spellings of one decision — except it sits inside the shared layer and no test
can see it.

**Completion.** One assembly function per screen in `ui-foundation`, parameterised by what genuinely
differs (insets, scroll behaviour, platform chrome); JVM and iOS both call it. Exit gate: a guard
asserting `PortableVaultScreen` (or its successor) is the only composition of the vault body, and a
screenshot/inset check on the device checklist.

## P4 — the shared modules have no tests of their own

**Evidence.** `ui-foundation/src` contains `commonMain` and `iosMain` only; `ui-contract/src`
contains `commonMain` only. Neither declares a test source set. Their logic is exercised indirectly
by `ui-model/src/desktopTest` (47 files), `shared-domain` (61), `core` (65) and `desktop` (88) —
262 Kotlin test files in total — and by 147 Python guard files with ~5,800 assertions.

**Impact.** Anything that is only reachable through a composable — focus order, disabled states,
which row a command carries, whether a dialog can be dismissed — has no test below the platform
layer at all. The Python guards compensate for *rule* drift (they caught the code-row, prompt and
tap-token divergences) but cannot see rendering.

**Completion.** Give `ui-contract` a `commonTest` set for the pure rules it owns today only by
convention, and `ui-foundation` a `desktopTest` set (Compose test rule) for the component contracts:
command payloads, enabled/disabled policy, dialog dismiss semantics. Exit gate: the sandbox runs
them, so a rule moves from "pinned by a text guard" to "pinned by a running test".

## P5 — host orchestration is still large, and Android command routing is the open piece

**Evidence.** Android: 13 activities / 9,340 lines, `MainActivity` 3,500,
`AndroidVaultController` 2,197 with its own `when (command)` at `View/AndroidVaultController.kt:874`.
Desktop: `ComposeMain.kt` 2,133. The desktop's model/session owner has already moved
(`DesktopVaultState.kt` is now a 16-line delegate over `VaultSessionState`), which is the pattern to
repeat.

**Impact.** Command routing is where a host decides *what a tap means* — the last place a "one
rule" divergence can hide behind a passing render test. Android is the only host still doing it in
its own vocabulary (desktop does not; iOS does it in Swift, see P2).

**Completion.** A shared command ledger: every dispatched host command maps to a common action with
a declared effect class, and the ledger is tested for reachability. Exit gate: the existing
`ui-model` command vocabulary extends to cover the vault screen, Android's `when (command)` reduces
to a mapping table, and a test enumerates the rendered rows against it.

## P6 — Android device tests render cards through a renderer the app no longer ships

**Evidence.** `app/src/androidTest/kotlin/.../View/EntriesCardAdapter.kt` inflates
`component_card_compact/default/full.xml` and `TokenCardDeviceTest` asserts against it. There is no
production `EntriesCardAdapter` under `app/src/main`; production cards are Compose.

**Impact.** The device test exercises a legacy view hierarchy that exists only to be tested, so it
proves the layout files and the harness, not the shipped card. It also keeps three layouts alive and
counts as UI evidence it is not. (This is a measurement of intent, not a claim that the test is
useless: the same assertions are the kind of evidence the shared renderer needs.)

**Completion.** Re-point those assertions at the Compose card (or delete the adapter with the
layouts and keep the model assertions in `ui-model`). Exit gate: `component_card_*.xml` referenced
from `app/src/main` only, or deleted.

## P7 — dead resources

`component_authentication.xml` and `dialog_encryption_progress.xml` have no Kotlin or XML consumer
(the first is named only in a guard's id list, `scripts/tests/test_secret_state_guards.py:20`), and
65 string names are unreferenced across all locales. Delete them together with their `values-*`
copies, or add the consumer the layout was written for.

## P8 — boolean preference tokens have four readings

**Evidence.** Swift reads a stored boolean 15 times as `settings.string(key) == "true"`; the desktop
controller 12 times through `toBooleanStrictOrNull()`; Android 27 times through
`SharedPreferences.getBoolean`; the shared JVM/iOS hosts 15 times through a mix. `8h`/`8l`/`8m`
already unified the label-size, tap-gesture and enumeration tokens; booleans were left out.

**Impact.** A stored `TRUE` (or `1`, or a translated `ja`) reads as *false* on the desktop and in
Swift and as *true* on Android — exactly the class of silent import divergence `7b` set out to
remove, in the one token type still spelled per host.

**Completion.** One `PreferenceTokens.parseBoolean(raw, fallback)` with the same case-insensitive,
trimmed rule as `parse`, and every host routed through it. Exit gate: a JVM test over the spellings
(`true`/`TRUE`/` true `/`1`/`false`/garbage) plus a guard that no host compares a stored value to
`"true"` directly.

## P9 — capability policy is host-local and unguarded

**Evidence.** The only capability flag in the contract is `cameraSupported`
(`VaultOperationSurfaces.linkImport`, `PortablePayloadImportController.surface`). There is no
transport flag for NFC/USB/PCSC anywhere in `:ui-contract`; instead iOS routes
`hardwareNFC`/`hardwareEnrollNFC`/`hardwareSeedNFC` keys in Swift, and the desktop simply never
offers them. The desktop host documents the rule it follows (*unsupported actions remain
capability-gated rather than exposed as no-op controls*, `ComposeMain.kt:143`) but nothing enforces
it.

**Impact.** A capability difference is legitimate; an inconsistent *expression* of one is not.
Today "unsupported" means hidden on desktop, absent on Android, and a Swift-only route on iOS, so
the same vault can offer a row on one host that does nothing on another — the reason the plan keeps
insisting capability differences stay explicit.

**Completion.** A `PortableCapabilities` value passed to the hardware and media surfaces with
`nfc`, `usb`, `pcsc`, `biometric`, `camera` fields, and one rule for how each renders when absent.
Exit gate: a test enumerating every capability × state and the row/enablement it produces, plus a
guard that no host invents a transport key of its own.

## Already complete — do not redo

- Swing and SwiftUI production views: 0 references.
- Android About fragments and their layouts: removed (see the parity audit's deletion list).
- Card rendering: one contract (`VaultCardContent`), one code-row gate (8j), one concealment rule
  (8b), one detail line (8i), one action order (8c), one wording catalogue (8d).
- Prompts and names: one delete question (`VaultDeletePrompt`, 8k), one account-name rule (`6b`,
  `8e`, `8g`), one OATH label rule.
- Stored tokens: label size (8h), tap gesture read (8l) and write (8m).
- Desktop model/session ownership: moved to `VaultSessionState`; `DesktopVaultState` is a delegate.
- Git and preference interchange already refuses a platform it has no catalog for (`4a`).

## Stale claims in earlier documents (verified against this revision)

- `incomplete-feature-audit-2026-11-20.md` A3 says CI *builds* the iOS app but does not compile or
  run its XCTest target. At `9b12eef`, `.github/workflows/ios.yml` runs
  `xcodebuild … test` against a booted simulator (the step *Run the app unit tests against the real
  Kotlin framework*) and `:shared-domain:iosSimulatorArm64Test`. A3's finding is closed; its warning
  that a shared JVM test cannot prove Apple adapter behaviour still stands.
- A2's OpenPGP engines are gone: no `OpenPgpPort`/`Pgpainless`/`Rpgp` production source remains
  (one test file keeps the name). The follow-up decision recorded there is now the state.
- The same file and `cross-platform-parity-audit-2026-11-20.md` describe the reference revision, not
  this one; both are already marked historical in the documentation index and should stay that way.

## Evidence

Gates run on this revision, in a JVM sandbox with a locally bootstrapped Kotlin toolchain:

| Gate | Result |
| --- | --- |
| `scripts/kotlin-sandbox/compile-ui.sh` | **411/411**, plus the 3 desktop-compose headless tests |
| `scripts/kotlin-sandbox/compile-desktop.sh` | **487 tests, 485 passed, 0 failed, 2 skipped** |
| `scripts/kotlin-sandbox/run.sh` | **All sandbox checks passed** (214 checks, 1,805 expectations) |
| `python3 -m unittest discover -s scripts/tests -t .` | **1123 tests, OK (3 skipped)** |

What that does not establish: no Android build (the sandbox has no SDK), no Swift/Xcode build, no
device or simulator, no desktop window, and none of the platform evidence the plan's chunk 2 asks
for. The Android and Swift findings above are source readings; the desktop findings are backed by
running tests.
