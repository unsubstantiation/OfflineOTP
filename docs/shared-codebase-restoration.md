# Shared codebase restoration plan

**Status:** working plan, rebaselined 2026-12-20 against commit `a53fe73dd696f86ea341687f7522b08939e854c1`. Check current code and CI before starting each chunk. Status below describes repository structure, not proof that every platform build or test has passed.

OfflineOTP shares Kotlin domain and Compose presentation across Android, desktop and iOS, but platform hosts and adapters still contain behavior, coordination and wording. The aim is to reduce unnecessary duplication without changing existing vaults, backups, security properties or platform behavior. This is an incremental migration, not a rewrite.

## Baseline: what exists now

- `settings.gradle` includes `:app`, `:desktop`, `:desktop-compose`, `:shared-domain`, `:ui-contract`, `:ui-foundation` and `:jvm-adapters`. The old `:core`, `:ui-model` and `:ui` modules have already been removed; do not plan to create or delete them again.
- `:shared-domain` and `:ui-contract` contain portable Kotlin. `:ui-foundation` contains common Compose rendering and also `jvmHostMain` and `androidMain` host adapters. Its JVM host source set depends on `:jvm-adapters`; its common/iOS sources must remain portable. `:jvm-adapters` contains JVM-facing domain and presentation adapters, including platform/library integrations.
- Android activities and bridges, desktop controllers and `ComposeMain.kt`, and iOS Swift hosts and `OfflineOTPKit` remain production code. Their size alone does not prove duplication: inventory a flow and its callers before moving or deleting it. Native storage, authentication, hardware, lifecycle and UI integration remain legitimate platform responsibilities.
- `corpus/golden` already holds shared test fixtures and `MANIFEST.sha256`. The manifest and fixture-witness source checks exist in `scripts/tests/test_shared_domain_fixture_paths.py`; regeneration checks are wired into `scripts/ci/desktop-ci.sh`. A named witness is not proof that a test ran, or that every target consumes every fixture. See `corpus/golden/README.md` for consumers and regeneration limitations.
- The old mirrored `SshCopyPolicyTest` was removed; the remaining test is in `shared-domain/src/commonTest`. Do not assume all other duplicated tests have been identified.
- `scripts/generate-shared-compose-locales.py` generates `ui-contract`'s `ComposeLocales.kt` from translated Android resources. English defaults live on shared string values; Android base resources also exist. Desktop uses the shared catalogue. Swift still has production wording and has no complete iOS localization solution; establish actual coverage per screen rather than treating all Swift literals as UI text.
- `scripts/check_shared_boundaries.py` and the Python tests are useful source-level ratchets, not substitutes for compiling or running the affected targets. The Kotlin sandbox compiles selected sources against stubs and is explicitly non-authoritative.
- `.github/workflows/ios.yml` is manually dispatched. Its device job builds an unsigned app; the optional `run-tests` input configures separate simulator XCTest and Swift package jobs, which have not yet been validated on a macOS runner. Android's workflow includes manually dispatched emulator tests, while its push trigger is limited to `master` and ignores Markdown-only changes. Do not assume a branch push automatically exercises these lanes.

The previous plan's progress log records A1–A5, B1–B5 and C1–C4 as completed, with the qualifications and historical sandbox results recorded there. Its detailed log is available in Git at the baseline commit. In particular, B3 was recorded as a no-op after inventory, and C3/C4 consolidated host adapters into `:ui-foundation` rather than moving all Android mounts to `:app`. Those historical reports are not fresh CI evidence.

## Target and constraints

Keep portable behavior in `:shared-domain` and presentation rules/catalogue in `:ui-contract`; keep shared Compose rendering in `:ui-foundation`. Keep JVM-specific library integrations in `:jvm-adapters` and unavoidable OS integration in the hosts. Evaluate any further module split against real dependency and testing needs rather than requiring one in advance.

Preserve on-disk and interchange formats, recovery paths, localization fallback, accessibility, and hardware behavior. Never replace production randomness with deterministic fixture inputs. Existing golden vectors are test data, not a license to change cryptographic formats or parameters. Changes with security or compatibility implications require explicit review and appropriate interoperability and failure-path tests.

## Work chunks

The language roster changed on 2026-12-27: Asturian, Catalan, Basque, Galician and Slovak were
retired with their `values-*` directories, and Thai, Korean and Afrikaans were added with the same
133-key set the remaining locales carry (first-run wizard, settings, backups, authentication, the
about tab and the seven catalogue words; everything else falls back to English). The picker, the
stored vocabulary, the settings label map, the two Android arrays, the sandbox stub and the
regenerated `ComposeLocales` moved together, and `scripts/tests/test_language_roster.py` now fails if
they stop meaning the same set. The Thai, Korean and Afrikaans text is machine-authored against the
English source and needs native review; convergence plan C22 records that, and C19's measurements
were re-taken (7 of 370 `compose_*` words translated in all 28 locales).

Measuring the roster also showed that "translated" did not mean "complete": every one of the 25
surviving locales was a key short. `intro_slide2_desc_password` — the first-run line that says the
recovery password cannot be recovered — existed in `bg`, `fa`, `hi` and `sr` only, and `hu` also
lacked the three `settings_title_tap_*` titles. Those keys are now in all 28 locales (133 each, one
identical key set), the generated `ComposeLocales` was rebuilt from them, and
`scripts/tests/test_locale_key_parity.py` pins the property: equal key sets, no key the base
catalogue does not define, English's format handles preserved, apostrophes escaped as `\'`, and
every file parses. The Python suite passed (2,266 tests, one skipped) and the Kotlin sandbox gates
were re-run; no Gradle, aapt, device or iOS build was run here.

First run now offers the language the settings page already offers. `SharedLanguageChoice.kt` in
`ui-foundation` owns the row (label, current language, one menu of `PortableLocale.CHOICES`, native
names never translated) and the mapping from a stored `pref_lang` value to its row, so the Android
wizard and the desktop wizard mount one implementation: Android saves through `Settings.setLocale`
and recreates its activity as it does for the settings row, the desktop saves `ui_language` through
`VaultController` and rewords the open window. The row is optional (`language = null` keeps the old
wizard), which is what the iPhone's still-Swift first run gets. `SharedLanguageChoiceTest` covers the
list and order, legacy/BCP-47 tag folding, the unknown value and the catalogue wording; the Kotlin
sandbox gate and the Python suite passed (2,256 tests, one skipped). Gradle, native targets and
actual rendering remain unverified here, and the iPhone has no first-run row yet.

Initial work is recorded in [the baseline inventory](appendix/shared-restoration-baseline.md). **Chunk 1's inventory now lives in [the chunk 1 inventory](appendix/chunk1-inventory.md)** (recorded 2026-12-25 against `d3836db`, counts re-measured 2026-12-27 at `57583f7`): module graph, one end-to-end flow per host, the Swift production surface measured for remaining native reach, locale sources with measured catalogue coverage, corpus consumers, guard coverage, the workflow/trigger baseline, and — the part this section was waiting on — a prioritized candidate list naming each slice's code, owner, destination and executable tests. What it does not close is remote CI results for a branch (no Actions access from the recording environment) and the macOS/device lanes; those remain recorded as not run. The first chunk 2/4 coverage slice adds `ComposeLocalesTest` to `ui-contract` common tests; the four tests passed on a stubbed sandbox JVM. The boundary check and Python suite also passed (2,267 tests, one skipped, with PyYAML installed separately). Gradle, native targets and actual host rendering have not been verified for this slice.

A second chunk 4 slice fixes desktop copy feedback and button wording remaining in the initial language after a settings change. A follow-up removes the desktop's duplicate locale normalization and controller wording mapping in favor of `PortableLocale` and `VaultWordingResolver`. `DesktopStringsTest` covers every supported language choice, legacy/region forms, language switches, English fallback and system locale. The latest UI sandbox run passed 23 foundation common tests, 411 presentation-adapter tests and 10 desktop host tests; real Compose rendering remains unverified.

An iOS list-flow inventory found that the production adapter already delegates to `EntryListPolicy`, while its test-only Swift oracle incorrectly filtered whitespace-only searches. The oracle and its XCTest cases now match the intended blank-query behavior without changing production code. The sandbox now includes the shared list-policy tests and passed 468 contract tests; the Python suite passed 2,275 with one skipped. The Swift comparison has not run on macOS or a simulator, and Foundation/Kotlin Unicode edge behavior remains unverified.

A further chunk 2/4 slice fixes `PortableLocale.normalize` treating lowercase two-letter region codes beginning with `r` as Android `rXX` qualifiers (for example, `en-ru` became `en-U`). A portable regression test covers region case, Android qualifiers, Chinese scripts and legacy aliases. The sandbox passed 463 contract tests; the UI sandbox passed 23 foundation, 411 presentation-adapter and 10 desktop host tests. The Python suite passed 2,274 tests with one skipped. Real Gradle and native locale behavior have not been run here.

A follow-up chunk 2 slice corrected two desktop test setups that blocked the sandbox gate: the move test now explicitly starts a search before checking that moves are refused, and the preferences test writes 14 distinct settings rather than overwriting one. The former verifies filtered-view behavior, not sorted-view behavior; the latter verifies desktop-to-Android rejection, not the reverse direction. `compile-desktop.sh` passed 501 tests with two artwork assumptions skipped; the subsequently renamed preferences test was separately recompiled and its three tests passed. `compile-ui.sh` passed 411 presentation-adapter tests and nine desktop host tests.

The next chunk 2/7 slice repaired the JVM-adapter sandbox gate to compile its real `:ui-contract` dependency. Three list/search test assertions were updated to match the existing stored-order, live-search and case-insensitive substring behavior; the locale test now also runs under Turkish locale. Afterward `compile-jvm-adapters.sh` passed 843 tests.

The combined app/JVM sandbox exposed a test ambiguity between presentation and portable `PlaintextExportPhase` enums. A chunk 3/4 slice removed the duplicate presentation enum and uses the portable phase directly; a notice rejects `SELECT`, and only confirmation invokes the export callback. The shared presentation test covers all kinds and phases. While adding it, the foundation common tests exposed a stale reference to the removed sort label; it was replaced with a current translated-label assertion. The UI sandbox now compiles and executes the foundation common tests instead of leaving them unchecked.

For that slice, `compile-ui.sh` passed 23 foundation common tests, 411 presentation-adapter tests and nine desktop host tests; `scripts/run-jvm-tests.sh` passed 864 tests and its separate-module API check; `scripts/kotlin-sandbox/run.sh` passed its checks, including 462 contract tests. These are sandbox checks only.

An initial chunk 6 test-readiness slice configures the Xcode app-test target to bundle the canonical golden corpus and Swift fixtures, rather than relying on a simulator app reading the host checkout. A new XCTest checks bundled corpus bytes against the manifest; the manifest's README hash was updated for the documentation change, with fixture bytes unchanged. A subsequent slice adds opt-in, independent Swift package and iOS simulator XCTest jobs to the manual iOS workflow, with deterministic simulator selection and XCTest result upload. The Python suite passed 2,274 tests with one skipped, including selector and workflow-wiring tests. The app-test target now explicitly declares the Kotlin framework and Swift package modules imported by its sources, rather than relying on the host app's dependency settings; a source-level test guards this wiring. The Python suite passed 2,275 tests with one skipped. The generated project, linkage, jobs and documented local simulator command have not run on macOS; they are not passing native evidence. The presentation-framework and Swift changes require real Gradle builds, Kotlin/Native and iOS compilation, XCTest, Compose rendering and relevant device checks before merge.

Remote run metadata for the exact base commit was subsequently inspected and linked in the inventory. Its Android push skipped emulator validation; desktop packaging builds succeeded; its iOS device build failed with several annotated Swift diagnostics before packaging. One reported stale browser-name member was replaced by the shared browser-name resolver and covered by a source guard and Swift/Kotlin tests; the Kotlin test passed on the sandbox JVM, while Swift and the remaining iOS diagnostics require macOS verification. No CI run was found for this session branch.

Each chunk is one reviewable change or a sequence of independently reviewable slices. Sizes and ordering are guidance, not claims of completed work. Record relevant evidence and any unverified platforms with each change.

### 1. Inventory and CI baseline — S

- [x] Map the current module graph and one representative end-to-end flow per host, identifying duplicate policies versus necessary platform code. Inventory corpus consumers, locale sources, Swift production callers and existing guard coverage. — [appendix/chunk1-inventory.md](appendix/chunk1-inventory.md) §1–§6.
- [x] Record the actual workflows, triggers, test commands and recent results for the commit being changed; identify unavailable runners and existing failures separately from new regressions. — same appendix §8: five workflows and their triggers, the sandbox results actually executed for this tree, and the macOS/device/config lanes recorded as not run rather than passed. Remote Actions results for a branch are still unavailable from the recording environment.
- **Done when:** a prioritized list names the code, owner, proposed destination and executable tests for each migration slice; no obsolete module deletion is listed as outstanding. — §7 lists eight slices (captures, the two dialog stacks, the one vault frame, the iOS service layer, the iOS settings exchange, the catalogue translations, the guard/CI audit) with owner, destination, tests and gate; no module deletion is outstanding.

### 2. Behavioral and compatibility coverage — M

- [ ] Extend the existing corpus/manifest and tests only where the inventory reveals gaps. For each proposed move, document which targets actually execute the relevant vectors, including old vault/backup reads, writes, error handling and rollback as applicable.
- [ ] Add missing tests before moving behavior. Distinguish static witness checks, sandbox tests, Gradle tests, Android instrumentation, Swift tests and device checks. Do not regenerate or change fixtures merely to make a migration pass.
- **Done when:** the first migration slice has passing baseline tests and a recorded cross-target coverage matrix, with gaps explicitly assigned follow-up work.

### 3. Domain and adapter seams — M, sliced by behavior

- [ ] For each inventoried duplicate rule, compare behavior and callers; move only portable logic to `:shared-domain` or `:ui-contract`, with JVM and native capabilities supplied through appropriate seams.
- [ ] Preserve existing public behavior and format compatibility. Remove a duplicate or compatibility alias only after all production callers and tests have migrated; keep justified platform-specific implementations.
- **Done when:** each migrated rule has a single authoritative implementation, relevant behavioral tests and a passing boundary check; any remaining divergence is documented.

### 4. Presentation and localization — M, sliced by screen

- [ ] Audit Android `Android*Strings` bridges, shared string defaults and `ComposeLocales`, desktop lookup, and user-visible Swift text. Classify OS-owned text, accessibility labels, logs and technical strings separately.
- [ ] Decide and document the canonical catalogue and generation direction before changing it. Preserve translated resources, formatting/plurals and English fallback; test representative locales and missing-key behavior on each affected host.
- [ ] Migrate screens incrementally. Retire a bridge or wording guard only after all its callers have moved and behavior is covered.
- **Done when:** each migrated screen has a documented source of wording and verified rendering/fallback; untranslated or native-only surfaces remain explicitly tracked.

### 5. Android and desktop host flows — L, one flow per slice

- [ ] Start with one flow from the inventory, for example entry editing or backup coordination. Extract shared decisions only where semantics really match; keep platform storage, pickers, hardware and lifecycle handling local.
- [ ] Cover the shared policy and host integration, including failures and user-visible behavior. Split large files where it improves review, not as a prerequisite or a proxy for removing duplication.
- **Done when:** that flow has one shared policy where appropriate, unchanged platform behavior and passing relevant host tests. Repeat for other inventoried flows; package changes receive platform packaging checks.

### 6. iOS production cutover and test execution — L, independently reviewable slices

- [ ] First map production `OfflineOTPKit` and Swift host callers to shared replacements and native APIs; distinguish already-shared implementations from still-active Swift code.
- [ ] Establish an executable macOS test lane for relevant Swift package/XCTest and Kotlin/Native tests, documenting exact commands and prerequisites. A green unsigned iOS build alone is not a test pass.
- [ ] Migrate one capability at a time with interop, error-path and lifecycle coverage. Retain native platform and YubiKit integration as needed; delete Swift implementations only after their callers are replaced and tested.
- **Done when:** each migrated capability has a green iOS build and relevant executed tests, with physical-device checks for affected camera, biometric or hardware behavior recorded separately. Remaining Swift responsibilities are listed, not presumed absent.

### 7. Guard and CI cleanup — M, continuous

- [ ] Classify source guards as keep, replace or retire. Keep source boundaries where useful; replace a guard only with evidence that protects the same invariant, and remove it in the same change as the duplication it polices.
- [ ] Review CI triggers and required checks for shared-code changes. Where a check is manual or unavailable, record its result or explicitly mark it pending; do not imply it ran.
- [ ] Refresh architecture and platform documentation after migrations. Before release, run applicable compatibility, packaging and device checks and record their results.
- **Done when:** documentation, dependency graph and test matrix match the code, with outstanding platform and device gaps visible.

## UI convergence slices

Added 2026-12-22 from a source audit of the three hosts. The goal is that Android, desktop and iPhone look and behave the same except where the OS requires otherwise. These slices refine chunks 3–6; each is a reviewable change and follows the same evidence rules. Android's and iOS's test jobs now run on pull requests, so the manual-dispatch notes in the baseline above are out of date.

| Slice | Chunk | Work | Done when |
| --- | --- | --- | --- |
| U0 CI baseline | 1 | Get the Android emulator, iOS and macOS jobs green. | Each has a passing run, or a named external blocker such as no free runner. **2026-12-22: the emulator, Debian and Windows jobs pass on `cecb0ce8`. The iOS device build passed on `0742c053`. The macOS build and the Swift package tests have not had a runner; the simulator tests last had one on `73d14282`, and failed.** |
| U1 Settings words | 4 | Desktop and iPhone use the words Android already translates. **Landed with this section.** | The generator ratchet passes. |
| U2 Settings page | 4, 6 | The iPhone page comes from `SettingsOverviewProjection`. **Landed with this section; the iOS device build passed on `0742c053`, XCTest pending.** | An iOS build and XCTest run pass. |
| U3 iPhone settings actions | 6 | Make the disabled rows work through the shared settings flows, one group at a time: tap and vault behaviour; backup options; panic actions and privacy toggles; language. | Each row works, or is recorded as unavailable on iOS. No toggle stores a protection the app does not apply. **2026-12-22: backup-options group audited in convergence chunk C5 (DV-10) — retention and folder wired through the remembered automatic-backup configuration, mode and separate password routed to its shared form; password source and backup files recorded unavailable with reasons in the plan appendix. Other groups' decisions are likewise recorded there; Swift evidence awaits a macOS runner. **2026-12-25: the last undecided row (`language`) is decided in convergence chunk C17 — recorded unavailable (no declared localizations to deep-link to; wording follows preferred languages), completing this slice's wired-or-recorded criterion.** |
| U4 Card state | 3, 4 | Build vault cards from one projection. Today the adapters differ in the privacy command, concealed PIN visibility, tap handling, mark fallback, countdown and edit state. | One tested projection; hosts supply only facts. **2026-12-22: chunks C1–C3 of [`ui-convergence-plan.md`](ui-convergence-plan.md) landed — mark fallback and concealed PIN visibility aligned, command wording parity pinned by `VaultRenderParityTest`, and one shared tap projection (`VaultCardTapProjection`) now governs tap presence/semantics on all hosts; Android's specialised tap gestures remain a documented exception there. Chunk C4 (tools menu + one settings snapshot per host) has since landed as well; see U7. Chunk C6 (wording pipeline) has since added catalogue keys for the card command descriptions on both faces — English fallback until a locale translates them.** |
| U5 Dialogs | 4–6 | Draw Android dialog views, desktop inline dialogs and iOS surfaces from the same shared content, starting with confirmations and choice and boolean settings. | A migrated dialog has one body and one set of words. **2026-12-22: convergence chunk C7 (DV-11) audited the frame — already one (`SharedDialogFrame`, pinned by `test_shared_dialog_frame.py`); the remaining divergence is host state discipline (iOS stack, Android host stack, desktop ad-hoc state), with the migration map and the desktop Escape gap recorded in the convergence plan and two unmounted Android wrappers deleted. Host-discipline migration awaits capture evidence (C9). **2026-12-25: Escape-to-dismiss landed in the shared frame itself (convergence chunk C13), so the desktop's in-window dialogs answer Escape like every other host's; the stack adoption proper still awaits C9.** |
| U6 iPhone wording | 4 | Move tab titles, the quick-unlock label and hardware errors out of Swift into the shared catalogue. | A translated locale shows no English on those screens. **2026-12-22: card command words now resolve through the shared catalogue on iOS (convergence plan C2); the remaining Swift literals are registered there as DV-12 and scheduled as C6. **2026-12-22 (chunk C6): the four DV-12 sites now read shared wording — the quick-unlock template, the unnamed hardware account, the selected-backup name and the duplicate-issuer trio — and card command descriptions resolve through the catalogue on both faces; the remaining Swift census (store messages, biometric sentences, kit mirrors) is recorded in the convergence plan as host-local English. Swift evidence awaits a macOS runner.** |
| U7 Tools menu | 3 | One availability rule. JVM hosts use `VaultTool.available`; the iPhone uses `VaultSettingsSurfaces.toolGroups`. | One catalogue decides entries and order on all hosts. **2026-12-22: landed as convergence chunk C4 (DV-08/DV-09/DV-15) — `VaultTool` is dispatch-only, availability is the settings snapshot's `unavailable` set on every host (JVM hosts state it via `VaultTool.unavailablePageKeys`), and menu/backups labels are single-sourced in `VaultSettingsStrings`/`PortablePageChrome`.** |
| U8 Unaudited screens | 1 | Compare the unlock and About screens. | Differences are listed with a slice or a reason to keep them. **2026-12-22: audited as convergence chunk C8 (DV-13/DV-14) — the unlock heading/message now resolve from the catalogue on every host; About converged to pages in-vault and the F-Droid/Play link difference explicitly kept (decision and both screens’ tables in the convergence plan).** |

Order: U0, then U3 to U7 as independent slices; U8 can happen at any time.

## Dependencies and review rules

1. Complete the relevant inventory and baseline in chunk 1 before choosing a migration. Chunk 2 coverage precedes each behavioral move; it can be delivered incrementally.
2. Chunks 3–6 may proceed in parallel when their interfaces and tests are independent. Catalogue decisions precede individual wording migrations; executed iOS tests precede claiming iOS migration parity. Chunk 7 runs alongside the rest and closes after the audit.
3. Prefer behavior-preserving moves and small diffs. If behavior must change, call it out explicitly and add focused tests. No silent fixture rewrites, format changes or guard weakening.
4. A chunk is complete only when its acceptance evidence is recorded. If a required runner is unavailable, mark the check pending rather than equating source inspection with a pass.

## Verification matrix

Run checks appropriate to each slice; commands and availability must be confirmed on the relevant runner. Capture failures, skips and links to CI runs instead of reporting a blanket pass.

| Surface | Evidence |
| --- | --- |
| All architecture changes | `python3 scripts/check_shared_boundaries.py` and relevant `python3 -m unittest` guard tests; broader suite: `python3 -m unittest discover -s scripts/tests -p 'test_*.py'` (requires its Python dependencies). |
| Corpus | `python3 scripts/fixtures/generate-corpus-manifest.py --check`, relevant generator checks and actual tests consuming the changed fixtures. The manifest is an integrity check, not execution evidence. |
| Shared Kotlin and JVM adapters | Relevant real Gradle common/JVM tests including `:jvm-adapters:test` and affected desktop tests; platform-specific builds/tests as applicable. `scripts/kotlin-sandbox/` gates are supplemental only. |
| Android | Build affected F-Droid/Play variants with the Android SDK; execute relevant instrumentation on an emulator or device. The existing Android workflow's device lane is manually dispatched; inspect its selected test list. |
| Desktop | Relevant `:desktop:test` and affected UI tests; build and inspect the applicable distribution when packaging changes. Use the platform workflows and `scripts/ci/desktop-ci.sh` where appropriate. |
| iOS/Native | Build the framework and iOS app on macOS; separately execute applicable Swift/XCTest and Kotlin/Native tests. The manually dispatched workflow has opt-in Swift and simulator jobs, pending their first validated run; physical-device behavior is additional evidence. |
| Localization | Generator drift check and affected host builds; representative translated and fallback cases, including formatted and accessibility text. |

No platform build, device test or full suite is claimed by this document merely because a command or workflow exists. Update this plan and the per-change evidence as work lands.
