# Incomplete features, and the chunks that finish them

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

**P5 — Capability vocabulary.**
Name the capabilities in `:ui-contract`, map the 32 surface keys and the three hosts' action sets, guard
that no host offers an action the contract does not name.

**P6 — Retire the device-test renderer** — **started; the first step landed and the shape of the rest is
recorded here.**
`TokenCardDeviceTest` is gone: 190 lines that inflated the three `component_card_*` layouts through
`EntryViewHolder` to assert a renderer no shipping path instantiates. It was the only test that ran those
layouts on a device.

The rest turned out to be load-bearing in a way the audit did not expect. `EntriesCardAdapter` is not
just a renderer: it is a thin façade over the **production** `AndroidVaultController`, wiring a no-op
`Changes` callback, and `scripts/kotlin-sandbox/Checks.kt` uses it as its handle on that controller in
**26 blocks** — session, save, reorder, archive and export checks that have nothing to do with views. Deleting
the façade outright would take those checks with it.

So the remaining work is a move, not a delete:

1. `scripts/kotlin-sandbox/Harness.kt` gains `SandboxHarness`, holding exactly the delegation the adapter
   has today (the `controller` property plus the pass-through methods) and no `RecyclerView` inheritance.
2. `Checks.kt` renames its 26 call sites to it — a rename, not a rewrite — and loses the view-only blocks:
   `RecordingListener`, `RecordingDragAdapter`, `SelectableViewHolder`, the `SimpleItemTouchHelperCallback`
   checks and the two `EntryViewHolder`/`EntriesCardAdapter` reflection blocks.
3. Then `EntriesCardAdapter`, `EntryViewHolder`, `SimpleDoubleClickListener`, the three `ItemTouchHelper`
   files and the three `component_card_*` layouts go, with `run.sh`'s source list and the `R` stub.
4. Fifteen Python guards mention these names; most assert they are *absent* from production and keep
   passing. The ones that read the files (`test_ui_surface_regressions`, `test_completed_feature_wiring`,
   `test_android_test_suite`'s file list) have to change with them.

*Exit gate:* sandbox green with the view checks removed, `test_device_test_surface.py` reporting zero
test-only layouts, and the Python suite green with the guards retargeted rather than deleted.

## What this audit will not claim

No Gradle, Android, Xcode or simulator build runs in this workspace. Every chunk above states which of
those its exit gate needs; the ones that need them are marked and are finished to the edge of what text
and `kotlinc` can prove.
