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
- `.github/workflows/ios.yml` is dispatch-only — no pull request spends a macOS runner; the JVM desktop lanes validate the shared modules on every PR instead. Its device job builds an unsigned app; CI runs no simulator XCTest or Swift package jobs (the deleted `run-tests` lane never reached a validated run), and those suites run by hand on a Mac per `ios/README.md`. Android's emulator tests are dispatch-only, and its push trigger is limited to `master` and ignores Markdown-only changes. A branch push exercises neither.

The previous plan's progress log records A1–A5, B1–B5 and C1–C4 as completed, with the qualifications and historical sandbox results recorded there. Its detailed log is available in Git at the baseline commit. In particular, B3 was recorded as a no-op after inventory, and C3/C4 consolidated host adapters into `:ui-foundation` rather than moving all Android mounts to `:app`. Those historical reports are not fresh CI evidence.

## Target and constraints

Keep portable behavior in `:shared-domain` and presentation rules/catalogue in `:ui-contract`; keep shared Compose rendering in `:ui-foundation`. Keep JVM-specific library integrations in `:jvm-adapters` and unavoidable OS integration in the hosts. Evaluate any further module split against real dependency and testing needs rather than requiring one in advance.

Preserve on-disk and interchange formats, recovery paths, localization fallback, accessibility, and hardware behavior. Never replace production randomness with deterministic fixture inputs. Existing golden vectors are test data, not a license to change cryptographic formats or parameters. Changes with security or compatibility implications require explicit review and appropriate interoperability and failure-path tests.

## Work chunks

The log records slices as they landed, with the counts recorded at the time; the current
numbers live in [the chunk 1 inventory](appendix/chunk1-inventory.md) §8, and fuller history
is in Git and `CHANGELOG.md`. None of these entries is a Gradle, aapt, device or macOS
result.

| Slice | What changed | Evidence recorded then |
| --- | --- | --- |
| Language roster (C22) | Asturian, Catalan, Basque, Galician and Slovak retired; Thai, Korean and Afrikaans added at the same 133 keys. Picker, stored vocabulary, settings label map, the two Android arrays, the sandbox stub and the regenerated `ComposeLocales` moved together; `test_language_roster.py` fails if they stop meaning one set. Thai, Korean and Afrikaans are machine-authored and need native review. | C19 re-taken: 7 of 370 `compose_*` words translated in all 28 locales |
| Locale completeness | Every surviving locale was a key short: `intro_slide2_desc_password` (the line saying the recovery password cannot be recovered) existed in `bg`, `fa`, `hi`, `sr` only, and `hu` also lacked the three `settings_title_tap_*` titles. All 28 now carry one identical 133-key set; `test_locale_key_parity.py` pins equal sets, no invented key, English's format handles, escaped apostrophes and parseable files. | Python 2,266 (1 skipped), sandbox gates re-run |
| First-run language (C21) | `SharedLanguageChoice.kt` (`ui-foundation`) owns the row and the stored `pref_lang` → row mapping, so the Android and desktop wizards mount one implementation: Android saves through `Settings.setLocale` and recreates its activity, desktop saves `ui_language` through `VaultController` and rewords the open window. Optional row (`language = null`), which is why the iPhone's Swift wizard is unchanged; `SharedLanguageChoiceTest` covers list order, legacy/BCP-47 folding, the unknown value and the wording. | Sandbox + Python 2,256 (1 skipped); no first-run row on iOS yet |
| Chunk 1 inventory | Module graph, one end-to-end flow per host, Swift production surface, locale sources, corpus consumers, guard coverage, workflow baseline and a prioritized candidate list — [appendix/chunk1-inventory.md](appendix/chunk1-inventory.md). Remote CI results for a branch and the macOS/device lanes stay recorded as not run. | Sandbox numbers only |
| Chunk 2/4 coverage | `ComposeLocalesTest` added to `ui-contract` common tests. | 4 tests passed on a stubbed sandbox JVM; boundary check and Python 2,267 (1 skipped, PyYAML installed separately) |
| Chunk 4 desktop wording | Desktop copy feedback and button wording no longer stay in the old language after a settings change; the desktop's duplicate locale normalization and controller wording map were replaced by `PortableLocale` and `VaultWordingResolver`. `DesktopStringsTest` covers every language choice, legacy/region forms, switches, English fallback and system locale. | 23 foundation + 411 presentation + 10 desktop host tests |
| iOS list flow | The production adapter already delegated to `EntryListPolicy`; its test-only Swift oracle wrongly filtered whitespace-only searches and now matches the blank-query rule. Production code unchanged. | 468 contract tests; Python 2,275 (1 skipped); no macOS/simulator run |
| `PortableLocale.normalize` | Lowercase two-letter region codes beginning with `r` are no longer read as Android `rXX` qualifiers (`en-ru` no longer became `en-U`); a portable test covers region case, Android qualifiers, Chinese scripts and legacy aliases. | 463 contract tests; 23 + 411 + 10 sandbox tests; Python 2,274 (1 skipped) |
| Desktop gate repairs | The move test starts a search before asserting moves are refused (filtered-view behavior, not sorted-view), and the preferences test writes 14 distinct settings instead of overwriting one (desktop→Android rejection, not the reverse). `compile-desktop.sh` then passed; the renamed preferences test was recompiled separately (3 tests). | 501 desktop tests (2 artwork assumptions skipped); `compile-ui.sh` 411 + 9 |
| JVM-adapter gate | The sandbox gate now compiles its real `:ui-contract` dependency; three list/search assertions match the existing stored-order, live-search and case-insensitive behavior, and the locale test also runs under a Turkish locale. | `compile-jvm-adapters.sh` 843 |
| Duplicate export phase | The presentation `PlaintextExportPhase` enum was removed in favor of the portable one; a notice rejects `SELECT`, and only confirmation invokes the export callback. The foundation common tests were also switched from unchecked to executed. | 23 + 411 + 9 sandbox tests; `run-jvm-tests.sh` 864; `run.sh` 462 contract tests |
| Chunk 6 test readiness | The Xcode app-test target bundles the canonical corpus and Swift fixtures instead of reading the host checkout, with an XCTest checking the bundled bytes against the manifest (its README hash updated, fixture bytes unchanged). Opt-in Swift-package and simulator XCTest jobs were added to the iOS workflow, with deterministic simulator selection and result upload; the target now declares the Kotlin framework and Swift package modules its sources import, guarded at source level. | Python 2,274 then 2,275 (1 skipped); generated project, linkage, jobs and the documented local simulator command have not run on macOS |
| Base-commit CI metadata | Remote runs for the branch base were linked in the inventory: the Android push skipped emulator validation, desktop packaging succeeded, and the iOS device build failed before packaging with annotated Swift diagnostics. One stale `browserName` member was replaced by the shared `CredentialPresentationCodec.browserName` and covered by a source guard plus Swift/Kotlin tests. | Kotlin test passed in the sandbox JVM; remaining diagnostics need macOS; no CI run for the session branch |
| Shared manual-move rule | `EntryMovePolicy` (`shared-domain/EntryManualMove.kt`) owns the move decision for every client: the gate, the stored-order precondition, the identity lookup, the neighbour check and the source positions, answering `Swap` or `Refused(reason)`. `DesktopEntryMove` (identity frame + leased commit), `AndroidVaultController.onItemMove` (swap + save) and the iPhone's `SharedEntryListAdapter`/`VaultStore` keep only persistence and wording; `VaultProjection` draws the arrows from the same `canMove` predicate, so an offered arrow is a move that is accepted. The iPhone runs the same Kotlin rule (`EntryMovePolicy.shared.answer`/`canMove` through `SharedEntryListAdapter`); the Swift destination permutation and the shipped Swift gate (`EntryListQuery.canReorder`) were removed, leaving the oracle in the test target only. `test_entry_move_is_shared.py` forbids a host-side second copy of the gate and `EntryMovePolicyTest` pins every reason plus permutation-vs-swap equivalence; the desktop gate now runs the shared module's tests instead of only compiling them. | Desktop 492 (489 passed, 3 skipped) and shared module 804 executed; `compile-ui.sh` 422 + 10; Python 2,286 (1 skipped). The Android and iOS builds are the workflows' lanes (`android.yml`, `ios.yml`), not the sandbox's |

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

Added 2026-12-22 from a source audit of the three hosts: Android, desktop and iPhone should look and behave the same except where the OS requires otherwise. These slices refine chunks 3–6; each is one reviewable change under the same evidence rules.

| Slice | Chunk | Work | Done when |
| --- | --- | --- | --- |
| U0 CI baseline | 1 | Get the Android emulator, iOS and macOS jobs green. | A passing run each, or a named external blocker. **2026-12-22:** emulator, Debian and Windows pass on `cecb0ce8`; the iOS device build passed on `0742c053`; macOS and the Swift package tests have had no runner, and the simulator tests last ran on `73d14282` and failed. |
| U1 Settings words | 4 | Desktop and iPhone use the words Android already translates. **Landed with this section.** | The generator ratchet passes. |
| U2 Settings page | 4, 6 | The iPhone page comes from `SettingsOverviewProjection`. **Landed with this section; the iOS device build passed on `0742c053`, XCTest pending.** | An iOS build and XCTest run pass. |
| U3 iPhone settings actions | 6 | Make the disabled rows work through the shared settings flows, one group at a time: tap and vault behaviour; backup options; panic actions and privacy toggles; language. | Each row works or is recorded unavailable on iOS; no toggle stores a protection the app does not apply. **2026-12-22:** backup options audited in C5 (DV-10) — retention and folder wired through the remembered configuration, mode and separate password routed to the shared form, password source and backup files recorded unavailable with reasons in the plan appendix. **2026-12-25:** `language` decided in C17 (unavailable — no declared localizations to deep-link to), which completes the wired-or-recorded criterion. |
| U4 Card state | 3, 4 | Build vault cards from one projection; today the adapters differ in the privacy command, concealed PIN visibility, tap handling, mark fallback, countdown and edit state. | One tested projection; hosts supply only facts. **2026-12-22:** C1–C3 landed ([plan](ui-convergence-plan.md)) — mark fallback and concealed PIN visibility aligned, command wording pinned by `VaultRenderParityTest`, and `VaultCardTapProjection` governs tap presence/semantics everywhere, with Android's specialised gestures a documented exception. C4 (tools menu, see U7) and C6 (card-command catalogue keys, English until translated) followed. |
| U5 Dialogs | 4–6 | Draw Android dialog views, desktop inline dialogs and iOS surfaces from the same shared content, starting with confirmations and choice and boolean settings. | A migrated dialog has one body and one set of words. **2026-12-22:** C7 (DV-11) found the frame already shared (`SharedDialogFrame`, `test_shared_dialog_frame.py`); what remains is host state discipline, mapped in the plan, with two unmounted Android wrappers deleted. **2026-12-25:** Escape-to-dismiss landed in the shared frame (C13), so desktop in-window dialogs answer it like every other host; stack adoption still awaits captures (C9). |
| U6 iPhone wording | 4 | Move tab titles, the quick-unlock label and hardware errors out of Swift into the shared catalogue. | A translated locale shows no English on those screens. **2026-12-22:** card command words resolve through the catalogue on iOS (C2); the remaining literals are DV-12, scheduled as C6. **C6:** the four DV-12 sites (quick-unlock template, unnamed hardware account, selected-backup name, duplicate-issuer trio) read shared wording, and card command descriptions resolve on both faces; the rest of the Swift census is recorded as host-local English in the plan. Swift evidence awaits a macOS runner. |
| U7 Tools menu | 3 | One availability rule. | One catalogue decides entries and order on all hosts. **2026-12-22:** landed as C4 (DV-08/09/15) — `VaultTool` is dispatch-only, availability is the settings snapshot's `unavailable` set on every host (JVM hosts state it via `VaultTool.unavailablePageKeys`), and menu/backup labels are single-sourced in `VaultSettingsStrings`/`PortablePageChrome`. |
| U8 Unaudited screens | 1 | Compare the unlock and About screens. | Differences are listed with a slice or a reason to keep them. **2026-12-22:** C8 (DV-13/14) — unlock heading and message resolve from the catalogue on every host; About converged to pages in-vault, with the F-Droid/Play link difference kept deliberately. |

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
