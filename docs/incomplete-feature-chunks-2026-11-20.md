# Incomplete features, and the chunks that finish them

Audited at `506b1db` (branch `arena/3b6666ed-offlineotp`, the merge of PR #203). This page answers a
different question from `shared-compose-completion-chunks.md`: not "what is left of the migration" but
"what does the app not do yet". Every number was produced by a command at this commit; where a gap can
only be closed by a build, a device or a translator, the chunk says so before it starts.

## What "incomplete" turned out to mean here

The code is not littered with stubs — there is **one** `TODO`-class marker in the whole Kotlin/Swift
tree, and it is a comment explaining an exclusion. What is incomplete is larger and quieter:

* **The translation seam is built and unused.** Eight catalogues now exist in `:ui-contract`
  (`VaultControllerStrings` 133 members, `VaultOperationStrings` 121, `VaultSettingsStrings` 57,
  `VaultPreferenceStrings` 53, `PortableAutomaticBackupStrings` 21, `VaultLinScpStrings` 14,
  `PortableCardStrings` 9, `PortableEmptyStateStrings` 9) and **no host assigns one**. On a German
  phone every Compose dialog those catalogues feed renders the English default, while the app's other
  1,308 `R.string` references render German. The app is half-translated in a way no test noticed,
  because nothing fails when a default is used.
* **98 of those 399 members already have an identical English string resource.** The text a translation
  would replace is sitting in `values/strings_*.xml`, translated in 30 locales, unreachable from the
  Compose surface. That is not a translation task; it is wiring.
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

**P1 — Make the translations reach the screen** (the half-translated Compose UI).
*P1a:* one holder on the controller so a host can hand over every dialog catalogue at once, instead of
five surfaces each defaulting to English. *P1b:* the Android mapper, generated mechanically from the 98
exact matches so no resource is guessed, plus the assignment where Android builds the controller.
*Exit gate:* contract compiles + sandbox; the mapper is generated, not typed; a guard proves every mapped
resource exists, that its English text still equals the catalogue default, and that the assignment site
exists. Android compiling the mapper is CI's job.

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

**P6 — Retire the device-test renderer.**
Delete `EntriesCardAdapter`, `EntryViewHolder`, the three `component_card_*` layouts, two `Checks.kt`
blocks and the instrumentation tests that only exercise them. *Blocked on a device run*, so it stays last
and stays named.

## What this audit will not claim

No Gradle, Android, Xcode or simulator build runs in this workspace. Every chunk above states which of
those its exit gate needs; the ones that need them are marked and are finished to the edge of what text
and `kotlinc` can prove.
