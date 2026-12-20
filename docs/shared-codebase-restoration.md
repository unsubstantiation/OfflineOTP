# Shared codebase restoration plan

**Status:** plan of record · **Date:** 2026-12-20 · **Branch convention:** one chunk = one reviewable change on a `arena/*-offlineotp` branch
**Supersedes:** the ad-hoc chunk labels found in guard docstrings ("Chunk-1", "chunk 3", "chunk 4a", "chunk 10ak", …), which remain in historical changelogs and guard comments but no longer identify new work.

OfflineOTP ships one product to three clients — Android (`:app`), desktop (`:desktop` + `:desktop-compose`) and iOS (`ios/`). The domain logic, the presentation values and the Compose renderer are being consolidated into shared Kotlin modules; that consolidation is roughly two-thirds done. What remains is not unfinished work of one kind but several different fractures, all compounding: duplicated module layers, guard tests that police duplication instead of deleting it, a Swift host that still spells product wording and mirrors constants by hand, and corpora that lived inside the desktop module. This plan names the target architecture, measures where we are, and breaks the remaining work into chunks that can each land behind a green build.

---

## 1. What "fractured" means here, and the evidence

All numbers below were measured on 2026-12-20 at the branch point. Re-measure them per chunk; the plan's baseline table is a floor, not an ambition.

### 1.1 Two module layers where there should be one concern

| Module | Role today | Size |
| --- | --- | --- |
| `:shared-domain` | Portable KMP domain (commonMain 111 files; JVM 11 + iOS targets) | 226 files · 19,639 LOC |
| `:core` | Pure-JVM "face" of the domain: aliases, org.json codecs, JCA crypto wiring, YubiKit clients | 142 files · 15,701 LOC |
| `:ui-contract` | Portable presentation values and rules (commonMain 155 files) | 252 files · 19,360 LOC |
| `:ui-foundation` | Portable Compose renderer (commonMain 188 files) | 204 files · 15,903 LOC |
| `:ui-model` | JVM/Android engine→presentation adapters | 70 files · 10,507 LOC |
| `:ui` | JVM/Android Compose host adapters | 20 files · 3,319 LOC |

Concrete debt found:

* **Alias shims.** `:core` carries 5 files whose whole job is `typealias X = domain.X` (Blake2b, EntryRecordKind/EntryRecordAlgorithm, SessionLockReason/SessionFailure/SessionRejection, PersistenceReadFailure/PersistenceWriteFailure/PersistenceCommitState, SshCopyField). They exist for source compatibility and keep a second spelling alive forever.
* **Mirrored tests, already drifting.** `core/src/test/.../SshCopyPolicyTest.kt` (JUnit) and `shared-domain/src/commonTest/.../SshCopyPolicyTest.kt` (kotlin.test) assert the same policy; the commonTest copy has already grown a test the JUnit copy lacks. One protocol, two harnesses, two truths.
* **`:ui-model` typealiases into `:core`.** `ui-model/.../EmailEditInput.kt`, `EmailSettingsInput.kt` re-export `:core`'s org.json-typed `EmailFieldInput`/`EmailSettingsInput`. The portable policy lives in `:ui-contract` (`PortableEmailSettingsInput.kt`); the org.json face has no portable home and no portable test.
* **`:ui`'s mission has not ended.** Its own build comment says the adapters stay "until their host-specific conversion responsibility disappears." It has disappeared for most screens; what remains are host seams living in a module both hosts depend on.
* **`:desktop` reaches corpus fixtures through `:desktop`'s test tree** — the Android and iOS builds were depending on a sibling module's test resources for the shared golden vectors. (Fixed in Chunk 1, §6 A2.)

### 1.2 Hosts still own logic and wording

| Host | Files | Lines | Residual evidence |
| --- | --- | --- | --- |
| Android `:app` (main) | 122 Kotlin | 19,135 (Activities alone 8,137) | `MainActivity.kt` 1,238 · `MainActivityImportExport.kt` 1,338 · `SettingsActivity.kt` 1,106 · `BackupActivity.kt` 944; 30 `ui/Android*Strings.kt` bridge objects · 2,060 LOC in `ui/`; 704 XML resources |
| Desktop `:desktop` (main) | 66 | ~12,000 (control/ 4,893) | `control/VaultController.kt` 752; `BackupCoordinator.kt` 286; `control/` reimplements flows the shared layer already states as policy |
| Desktop Compose `:desktop-compose` | 11 | 3,295 | `ComposeMain.kt` 2,338 in one file |
| iOS `ios/` (Swift) | 92 | 13,035 (App 7,677 + OfflineOTPKit 1,367 + tests) | **349 multi-word English literals in Swift sources** (`ComposeVaultHost.swift` 220 · `VaultStore.swift` 81 · `BiometricUnlock.swift` 21 · `HardwareOathReader.swift` 9 · `ComposeUnlockHost.swift` 9 · `HardwareFidoReader.swift` 4 · `HardwareOathWriter.swift` 2 · others 4), **18 of which are byte-identical to sentences already in the shared catalogues**; zero `.lproj`/localization on iOS; constants restated by hand (Argon2id parameters, KDF names, nonce/tag sizes) and guarded only by a regex test |

### 1.3 Parity is policed, not constructed

* `scripts/tests/` holds **335 Python guard files → 2,262 assertions**. They pin behavior by scanning source text: module edges (`check_shared_boundaries.py` with a hand-written `PROJECT_EDGES`), host wording ceilings, cross-app feature parity, corpus fixtures, bridge shapes, import-forbidden lists.
* The guards have caught real drift (e.g. host sentence duplication; the compose-locales copy; the Swift constructor-label rules). They are also a fossil record of the half-migrated state: they encode *what hosts may not do yet*, and they will all need to change as soon as the underlying code becomes single-sourced.
* `scripts/kotlin-sandbox/` compiles selected sources against handwritten stubs. Useful offline; it cannot detect stub/SDK drift and is explicitly non-authoritative.

### 1.4 Source-of-truth direction is inconsistent

* **Android `values-*/strings_compose.xml` (31 locales, 342 `compose_*` keys)** is generated *into* `ui-contract/ComposeLocales.kt` by `scripts/generate-shared-compose-locales.py` — a one-way copy with a guard. Android is both the translation vault and a translation consumer.
* The Android `app` has its own `values-*/strings_*.xml` (7 themed files × 31 locales; `strings_hardware.xml` English-only).
* Desktop reads `ComposeLocales` with `Locale.getDefault().toLanguageTag()`. iOS renders hard-coded Swift English.

---

## 2. Target architecture

```
                 ┌──────────────────────────────────────────┐
                 │            :shared-domain (KMP)          │  domain logic, formats, crypto orchestration,
                 │  commonMain · android · desktop · iOS    │  policies. No org.json, no JCA/YubiKit imports.
                 └──────────────────────────────────────────┘
                 ┌──────────────────────────────────────────┐
                 │           :ui-contract (KMP)             │  portable presentation values, rules, catalogues
                 └──────────────────────────────────────────┘
                 ┌──────────────────────────────────────────┐
                 │          :ui-foundation (KMP)            │  the one Compose renderer + composeResources
                 └──────────────────────────────────────────┘
                 ┌──────────────────────────────────────────┐
                 │             :jvm-adapters (JVM)          │  org.json EntryJson, JCA crypto wiring, YubiKit
                 │  replaces :core + the org.json half of   │  client facades, commons-codec Base32, the
                 │  :ui-model; consumed by hosts only       │  FairEmail writer test-fixtures
                 └──────────────────────────────────────────┘
        ┌───────────────────┬───────────────────────┬─────────────────────┐
        │  :app (Android)   │  :desktop (+compose)  │  :ios (Swift shell) │
        │  platform faces:  │  platform faces:      │  platform faces:    │
        │  storage access,  │  PC/SC, atomic files, │  UIKit, YubiKit     │
        │  KeyStore, camera,│  file pickers,        │  transport, camera, │
        │  lifecycle        │  Swing-free windowing │  iCloud-off vault   │
        └───────────────────┴───────────────────────┴─────────────────────┘
```

Module deletions as they collapse: `:core`, `:ui-model`, `:ui` cease to exist (§ Phase B/C). `IOS/OfflineOTPKit` ceases to exist except possibly a YubiKit-only sliver (§ Phase F).

**Principles, in priority order:**

1. **One implementation, many targets.** Behavior lives once in `:shared-domain`/`:ui-contract`/`:ui-foundation`. Hosts keep only what is irreducibly platform: intents/lifecycle, storage access, KeyStore/Secure Enclave, PC/SC/camera, windowing.
2. **Parity by construction, not by grep.** If two targets can run the same commonTest against the same corpus, they do; the Python guard that approximated the same check is then deleted, not maintained.
3. **Ratchets may shrink, never grow** — and a guard is deleted only in the same change that removes the duplication it policed (§7).
4. **No behavior changes without a corpus vector.** Every move in B/C/F first demonstrates the vector suite covers the code being moved, or adds the missing vector first.
5. **Hosts type no prose** (they may only read catalogue values); the catalogue is the only English file of its kind.
6. **iOS is not "verified" by reading text.** Swift-affecting chunks land only with a dispatched `ios.yml` build green (or explicitly marked pending-dispatch in the PR).

---

## 3. Ground rules for every chunk

* **PR shape:** one chunk per review; branch off master; title/summary names the chunk ID; `git mv` for moves (history matters); CHANGELOG entry only when user-visible or build-relevant.
* **Verification minimum (all chunks):** `python3 -m unittest discover -s scripts/tests -p "test_*.py"` (2,262 assertions today; PyYAML must be importable — runner images provide it, elsewhere `pip install pyyaml`), `python3 scripts/check_shared_boundaries.py` (until H3 replaces it), and the sandbox gates (`scripts/kotlin-sandbox/compile-*.sh`) where the touched surface is covered by them.
* **Gradle truth:** Gradle cannot resolve dependencies in this sandbox (no Maven Central/plugin portal access). Chunk acceptance on a full host/CI means: `./gradlew :shared-domain:allTests :desktop:test :app:assembleFdroidDebug :app:assemblePlayDebug` for Kotlin-affecting chunks; `./gradlew :desktop-compose:distZip` for packaging-affecting chunks.
* **iOS truth:** macOS-only. Chunks touching `ios/` or Kotlin/Native exports require the dispatched `ios.yml` (or local Xcode) before merge; text-scan guards never substitute for it.
* **Ratchets ride along:** any chunk that shrinks a guarded number updates the guard constant in the same commit — never in a "cleanup later" PR.
* **No new shims:** a typealias re-export, a `@Deprecated` forwarder, or a copied policy file is a review-blocking defect unless its deletion is scheduled inside the same phase.
* **Measurement:** each chunk's PR description includes before/after LOC for the modules it touched and the guard-count delta.

---

## 4. Baseline measurements (2026-12-20)

| Metric | Value |
| --- | --- |
| Kotlin+Swift total | ≈ 160k LOC; 1,135 source files |
| `:app` main LOC (Activities 8,137) | 19,135 · 122 Kotlin · 704 XML |
| `:desktop` main LOC (`control/` 4,893) | ≈ 12,000 · 66 files |
| `:desktop-compose` | 3,295 · `ComposeMain.kt` 2,338 |
| `:core` (alias files 5, typealiases 10) | 15,701 · 142 files |
| `:ui` / `:ui-model` | 3,319 · 20 files / 10,507 · 70 files (47 desktopTest suites) |
| `:shared-domain` / `:ui-contract` / `:ui-foundation` | 19,639 / 19,360 / 15,903 |
| iOS Swift (App 7,677 + kit 1,367 + tests) | 13,035 · 92 files |
| iOS prose literals (guarded ceilings) | 349 · 18 duplicated with contract |
| Android locales / `compose_*` keys | 31 / 342 |
| Python guards | 335 files · 2,262 tests |
| Golden corpus home | `desktop/src/test/resources/golden` → **`corpus/golden`** (A2 done; byte-identical via `git mv`) |
| Mirrored tests | 1 pair (`SshCopyPolicyTest`), already drifted |

---

## 5. Chunk map at a glance

| Phase | Chunk | Title | Est. |
| --- | --- | --- | --- |
| A | A1 | Plan of record (this document) | S |
| A | A2 | Neutral corpus home at `corpus/golden` | S — **done** |
| A | A3 | Mirrored-test elimination (`SshCopyPolicyTest` class of defect) | S |
| A | A4 | Corpus manifest + multi-target witness check | S |
| A | A5 | Golden-fixture regeneration drift gate in CI | S |
| B | B1 | `:core` inventory & classification table | S |
| B | B2 | Delete the alias shim files (repoint call sites) | S |
| B | B3 | Portable stragglers → `:shared-domain` | M |
| B | B4 | Create `:jvm-adapters`; move org.json/JCA/YubiKit/codec surface | M |
| B | B5 | Delete `:core`; rewire Gradle, sandbox, boundary ratchet | M |
| C | C1 | `:ui-model` typealiases → `:jvm-adapters` / portable values | S |
| C | C2 | `:ui-model` residual → `:ui-contract` / `:jvm-adapters`; delete module | M |
| C | C3 | `:ui` jvmHostMain split: Android views → `:app`; rest → `:ui-foundation` | M |
| C | C4 | Delete `:ui`; rewire hosts and gates | S |
| D | D1 | `:app` `Utilities/` triage sweep | M |
| D | D2 | MainActivity family extraction (MainActivity, ImportExport, Dialogs, VaultView) | L |
| D | D3 | Settings/Backup/Authenticate family extraction | L |
| D | D4 | `Android*Strings.kt` retirement (30 bridges) | M |
| D | D5 | Legacy XML layout/style/resource audit & deletion | M |
| D | D6 | Device-suite corpus wiring & coverage review | M |
| E | E1 | `desktop/control/` triage → shared / `:jvm-adapters` | L |
| E | E2 | `desktop/storage/` delegation audit (keep) | S |
| E | E3 | `ComposeMain.kt` split by section (≤ 400 LOC files, no logic moves) | M |
| E | E4 | Packaging regression (distZip/deb/msi/dmg, reproducible build) | M |
| F | F1 | Wording migration, Swift prose → catalogue, per file (F1a–F1e) | L (split) |
| F | F2 | iOS locale resolution into the catalogue (+ smoke XCTest) | S |
| F | F3 | Constant mirrors → framework-exported values | M |
| F | F4 | OfflineOTPKit retirement (SwiftPM → YubiKit bridge only) | L |
| F | F5 | iOS XCTest integration suites green on dispatched `ios.yml` | M |
| F | F6 | YubiKit bridge seam review; "no Foundation crypto" guard | S |
| G | G1 | Catalogue generation direction locked; reverse completeness check | S |
| G | G2 | `strings_hardware.xml` → catalogue; translate or formally fence | M |
| G | G3 | Desktop `DesktopStrings` / Android `AndroidLocale` thin-face review | S |
| G | G4 | Retire wording-ratchet guards now empty | S |
| H | H1 | Guard lattice classification (keep / replace / retire) — appendix started §9 | M |
| H | H2 | Delete guards per landing chunk ("guard dies with the duplication") | — |
| H | H3 | Boundary enforcement via module graph, not regex (`check_shared_boundaries.py` rewrite); sandbox stub-drift check | M |
| H | H4 | CI matrix required for shared-affecting PRs; document chunk→workflow mapping | S |
| I | I1 | Module deletion from `settings.gradle`; tree pruning | S |
| I | I2 | README/CHANGELOG/ios README/packaging docs refresh; fastlane check | S |
| I | I3 | Final whole-repo audit; release candidate tag | M |

Phases B and C must land in order. D, E, F run in parallel after C4. G follows F1/C (wording needs the catalogue reachable from Swift). H is continuous; H3 lands after B5/C4. I lands last.

---

## 6. Chunk specifications

Sizes: **S** ≈ ≤ 2 days, **M** ≈ ≤ 1 week, **L** ≈ 1–2 weeks. "Guard delta" names the tests this chunk must update/delete, not add.

### Phase A — plan and corpora

#### A1 — Plan of record (this document) — S — **done**
Delivered `docs/shared-codebase-restoration.md`; baseline §4 measured.

#### A2 — Neutral corpus home — S — **done**
`desktop/src/test/resources/golden` → `corpus/golden` (`git mv`, bytes unchanged). Rewired: `:app` `androidTest.resources.srcDir '../corpus'`; `:desktop` test `resources.srcDir rootProject.file('corpus')` (classpath stays `/golden/...`); `shared-domain` tests use `corpus/golden/...` with root working directory; `ios/project.yml` resource references; `ios/Tests/OfflineOTPKitTests/GoldenCorpus.swift`; `scripts/kotlin-sandbox/compile-desktop.sh` (`DESKTOP_RESOURCES=$ROOT/desktop/src/main/resources:$ROOT/corpus`); all fixture generators; `.gitattributes` (`corpus/golden/** -text`); 16 guard files. Guard added: `test_shared_domain_fixture_paths.py::test_no_reference_to_the_old_corpus_location_remains` (skips CHANGELOG history and `assertNotIn` lines). Verification: 2,262-assertion suite green (with PyYAML). Gradle/Xcode to run in CI.

#### A3 — Mirrored-test elimination — S
**Goal:** one assertion site per policy, in `commonTest`, run by every target.
**Steps:** (1) audit every same-name test pair across modules (`find -name '*Test.kt' | sort | uniq -d`); today: `SshCopyPolicyTest` only. (2) Delete `core/src/test/.../SshCopyPolicyTest.kt`; port any assertion present only there (none — the commonTest copy is a superset). (3) Extend the audit into a one-off script kept under `scripts/fixtures/` that fails if a same-name pair reappears, and encode its finding as a guard test.
**Guard delta:** delete `test_core_module_boundary.py` expectations that list the JUnit pair; add the anti-mirror guard.
**Exit:** commonTest is the only `SshCopyPolicy` harness; `:core:test` still compiles until B5.

#### A4 — Corpus manifest + multi-target witness — S
**Goal:** make A2's "one corpus, every target" property executable.
**Steps:** (1) generate `corpus/golden/MANIFEST.sha256` from the checked-in files (script under `scripts/fixtures/`); (2) guard asserts every manifest entry exists and hashes (strong, cheap); (3) guard asserts every corpus file is referenced by ≥ 2 of {desktop JVM tests, `shared-domain` desktopTest, `:app` androidTest, iOS XCTest/project.yml}. No new Gradle dependency — pure Python + the existing `.gitattributes` binary pin.
**Guard delta:** extends `test_shared_domain_fixture_paths.py`.

#### A5 — Regeneration drift gate — S
**Goal:** regenerated fixtures may never silently diverge from checked-in bytes.
**Steps:** wire `scripts/packaging/generate-golden-fixtures.sh` and `scripts/fixtures/generate-*.py` into CI as a check-only mode (`git diff --exit-code corpus/golden`), mirroring the existing compose-locales idiom; document in `corpus/golden/README.md`.

### Phase B — `:core` collapse

#### B1 — `:core` inventory — S
**Goal:** classify all 142 files before moving anything.
**Steps:** emit `docs/appendix/core-inventory.md`: for each file — class (alias / portable-duplicate / JVM adapter), consumers (`grep -rl` across `app`, `desktop`, `desktop-compose`, `ui`, `ui-model`), disposition (delete / move-to-shared-domain / move-to-jvm-adapters). No code changes. Builds the worklist for B2–B4 and doubles as review surface.

#### B2 — Alias shim deletion — S
**Goal:** one spelling for every symbolic name.
**Steps:** for the 5 alias files, repoint in-repo references (`com.fairuniversal.offlineotp.domain.Blake2b` → `...domain.Blake2b`, etc.) — `grep -rl` shows consumers live in `:core` itself, `:app` (e.g. `EncryptionHelper`), `:desktop`, scripts' Kotlin fixtures. Delete the shim files. Update `test_core_module_boundary.py` and any guard naming the shims.
**Exit:** `grep -rn "typealias" --include=*.kt core` → empty; builds + guards green.

#### B3 — Portable stragglers — M
**Goal:** nothing commonMain-compatible stays behind in a JVM module.
**Steps:** compile `:core` sources against the portable import allowlist (the boundary ratchet's `COMMON_IMPORTS` discipline); anything matching moves to `:shared-domain/commonMain` untouched; its tests move to `commonTest` (kotlin.test). Expected stragglers: pure data/policy helpers that currently import org.json only by habit. If none qualify, the step closes as "no-op, evidence recorded" — that is a fine outcome.
**Exit:** moved tests run on desktop JVM **and** iOS simulator from `commonTest`.

#### B4 — `:jvm-adapters` — M
**Goal:** one JVM adapter module; hosts stop depending on `:core`'s name.
**Steps:** (1) new module (ORG `org.jetbrains.kotlin.jvm`, JVM 11, `java-library`, `java-test-fixtures`) depending on `:shared-domain` (and `:ui-contract` only if a file needs it — it should not); (2) move from `:core`: Entry/EntryJson/EntryDraft/EntryList (org.json), `EmailEditInput`/`EmailSettingsInput`/`EmailFieldInput` (org.json), `JvmVaultCryptoPrimitives`, `Argon2id`, `CryptoPrimitives` facades, `JvmOperationLock`, anything yubikit/commons-codec/JCA; (3) api/impl split mirrors today's `:core` contract (org.json, yubikit api; commons-codec impl); (4) `testFixtures` (FairEmail writer) move verbatim; (5) consumers switch `:core` → `:jvm-adapters` (`app`, `desktop`), same for test fixtures; (6) Kotlin visibility tightening allowed but not required here.
**Guard delta:** `test_core_module_boundary.py` retargeted as `test_jvm_adapters_boundary.py` semantics (same assertions, new module path); `check_shared_boundaries.py` PROJECT_EDGES updated (`jvm-adapters: {shared-domain}`, hosts `{…, jvm-adapters}`).
**Exit:** `:app:assembleFdroidDebug`/`:desktop:test` green on CI; sandbox `compile-core.sh` rewired to `compile-jvm-adapters.sh`.

#### B5 — `:core` deletion — M
**Goal:** the module is gone, not deprecated.
**Steps:** remove `:core` from `settings.gradle`; delete directory; drop `ci-maven-mirror`/inventory entries; rewire `scripts/kotlin-sandbox/*` (`compile-core.sh`, `run.sh`, `run-jvm-tests.sh` CP roots); delete or rewrite every guard naming `:core` paths (`test_core_module_boundary.py` consumed in B4 — finish it here); CHANGELOG("Build: drop the :core module; consumers use :jvm-adapters/:shared-domain").
**Exit:** `grep -rn '\:core\b' settings.gradle build.gradle scripts ios fastlane .github` → only historical/CHANGELOG hits.

### Phase C — presentation strata collapse

#### C1 — `:ui-model` typealiases — S
Delete the 2 alias files; point `:ui-model`'s remaining references at `:jvm-adapters` (after B4) for the org.json types, or at `:ui-contract`'s portable values where the call site is actually portable (`PortableEmailSettingsInput`). Compile `:ui-model` with no `Utilities.Email*` imports.

#### C2 — `:ui-model` residual — M
Classify the 70 files: ~47 are `desktopTest` suites against portable contracts + engine values (they move wholesale to the corpus-witness runner, §A4; their subject code moves with them); the jvmHostMain residue partitions into (a) **portable** frame/filter/presentation policy with no `core` types → `:ui-contract` (it depends on `core` today only for the engine facade; if the value is pure, it belongs with the rules), (b) **JVM engine-coupled** (maps `:jvm-adapters` engine values onto portable values) → `:jvm-adapters` under `.ui`, (c) **Android-only** → thin, delete by inlining into the one `:app` call site. Then delete `:ui-model` from `settings.gradle`; rewire `:ui` (until C4), `:desktop`, `:desktop-compose`, `:app`, `:ui-foundation` exports.

#### C3 — `:ui` split — M
`:ui/src/jvmHostMain` (20 files): `AbstractComposeView`/`ComposeDialogViews` subclasses and anything importing `android.*` → `:app` (they are app views, full stop); `ui/vault|unlock` engine→presentation converters with no Android types → `:ui-foundation` commonMain (expect/actual if a JVM-only value is needed) or `:jvm-adapters.ui`; the `androidMain` manifest-facing faces (e.g. `ComposeDialogViews`) follow their imports. Delete `:ui`; hosts import `:ui-foundation` directly; Android ComposeView hosts move under `app/src/main/kotlin/.../ui/` without changing behavior (D3/D4 then thins them).

#### C4 — `:ui` retirement — S
Remove module; update `check_shared_boundaries.py` (drop `ui`/`ui-model` edges), sandbox `compile-ui.sh` (boundaries now: contract ← foundation ← hosts), `test_compose_ui_module.py`, `test_portable_surface_layers.py`, `test_native_compose_foundation.py` paths.

### Phase D — Android host thinning

Principle for every D chunk: **delete, don't wrap.** Each PR description cites the shared policy/codec that now owns the behavior, and proves it with the corpus or commonTest.

#### D1 — `Utilities/` triage — M
Sweep the ~40 residual app `Utilities/` files. Most already delegate (CryptoPrimitives, Argon2id, PendingBackupOwner). Targets: duplicated policy left by the migration (compare each against `:shared-domain` by behavior, not name); `Settings.kt` (866 LOC — preference *policy* must already be portable via `IosPreferencesCodec`-sibling coders; whatever remains is Android `SharedPreferences` plumbing); `DatabaseHelper.kt` (439 — SQLCipher/content plumbing stays; entry-model logic goes portable).

#### D2 — MainActivity family — L
`MainActivity.kt` (1,238) + `MainActivityImportExport.kt` (1,338) + `MainActivityDialogs.kt` (501) + `MainActivityVaultView.kt`: extract import/export orchestration and result routing into portable workflows (many exist: `MigrationImportWorkflow`, `CredentialDocumentCodec`, `BackupDocumentOpen`, `RestoreWorkflow`) with hosts calling them; keep intent handling, activity-result plumbing and lifecycle in `:app`. Split per flow (OTP import, QR image, Google migration, SSHBoss, FairEmail, Thunderbird, password CSV, preferences) — 4–6 small PRs, each deleting more than it adds.

#### D3 — Settings/Backup/Authenticate family — L
`SettingsActivity.kt` (1,106), `BackupActivity.kt` (944), `AuthenticateActivity.kt` (442), `ChangeCredentials`/`ChangeEncryptionTask` wiring: same treatment; deletion of duplicated auto-lock/backup-retention/inactivity policy in favor of `PortableAutomaticBackup*`/`AutoLockFlow` (several already exist and are guarded — this chunk *uses* them where the app re-implements today).

#### D4 — `Android*Strings.kt` retirement — M
30 bridges under `app/src/main/kotlin/.../ui/` (2,060 LOC): they forward `Context` + locale into shared `Shared*Strings.of(locale)`. Compose hosts already receive catalogue values as constructor parameters; delete each bridge whose only callers pass straight through, and resolve `Context` at the one remaining seam (`AndroidLocale.of`). Keep: `AndroidLocale.kt`, any file with Android-only semantics (e.g. `AndroidHardwareConsent.kt` permission rationale), and hardware wording not yet in the catalogue (see G2). Update `test_android_*_strings.py` guards from "bridge exists" to "host reads catalogue; Android face resolves locale" assertions.

#### D5 — Legacy resource audit — M
704 XML files: inventory, then delete what Compose/catalogue made dead (fully replaced strings faces stay only if still referenced by non-Compose screens — after D4 most `strings_*.xml` should shrink to Android-only UI: notifications, widgets, accessibility). Reuse `test_dead_surface.py`'s construction rules; every deletion PR runs the device suite on one API 28 and one API 34+ flavor.

#### D6 — Device suite corpus wiring — M
`app/src/androidTest` reads `corpus/` (done in A2). Extend `BackupRestoreDeviceTest` expectations to the full portable-protocol corpus; add a device test opening `secrets.dat`/`argon2id-secrets.dat` through the app's real crypto path (Guard: same vectors as desktop/iOS — three witnesses, one corpus).

### Phase E — desktop host thinning

#### E1 — `desktop/control/` triage — L
46 files / 4,893 LOC. Expect: storage location, atomic write, permission bits, PC/SC discovery, file pickers → keep (host seam); command validation/enrollment/copy/export policy → portable (many ports exist — this phase wires desktop onto them, as Android was wired in D2/D3); `VaultController.kt` (752) splits along the shared authority seams it already mirrors (session, backup, export, hardware). Target ≤ 2,500 LOC in `control/`. Sub-chunks of ≤ 5 files each; every PR names the shared type that owns the extracted behavior.

#### E2 — storage audit — S
`desktop/storage/` (13 files): assert (tests) that `EncryptedBackupFile`/`DesktopAutomaticBackupStore` delegate crypto to `:jvm-adapters`/`:shared-domain` and never re-derive Argon2id/GCM parameters; no code motion beyond delegation repairs if found.

#### E3 — `ComposeMain.kt` split — M
2,338 LOC → sections (startup, vault frame, tools pages, export sheets, hardware dialogs, settings pages) as sibling files; pure mechanical extraction, identical bytecode; guards for section ownership updated. No behavior, no strings, no dependency changes.

#### E4 — Packaging regression — M
`:desktop-compose:packageDesktop` for deb/msi/dmg; smoke-launch on Linux where possible; `scripts/verify_reproducible_build.sh` green; update release notes if module graph changed (it did after B).

### Phase F — iOS Swift cutover

#### F1 — Swift wording → catalogue — L, in slices
Per `test_ios_string_surface.py` ceilings, replace in order of duplication density:
* **F1a — the 18 duplicated sentences first** (byte-identical with contract values): mechanical substitution with `VaultSentences.shared.<catalogue>().<member>`; delete those 18 entries from the Swift/contract duplicate audit; guard flips to zero-tolerance for that list.
* **F1b — `ComposeVaultHost.swift` (220)**, **F1c — `VaultStore.swift` (81)**, **F1d — `BiometricUnlock.swift` (21) + `ComposeUnlockHost.swift` (9) + hardware readers (14)**, **F1e — residue (5)**: each slice replaces literals with catalogue reads (`VaultHostWording`/`Portable*Strings` resolved once per view, like Compose hosts do). A sentence that exists in no catalogue gets added to the catalogue first (English default + Android `compose_*` face in all 31 locales, generated) — never a new Swift-local constant.
**Guard delta:** decrement `CEILINGS` per slice; at F1e, `test_ios_string_surface.py` has empty tables and is retired to a tripwire asserting no multi-word literals outside an allowlist.

#### F2 — iOS locale resolution — S
Resolve `Locale.current.languageCode`/`region` → BCP-47 → `ComposeLocales.of(locale, key)` via a small `VaultWording` Swift object mirroring `DesktopStrings.kt`; fallback English; XCTest smoke (known key, fr/de). iOS README gains "Localized strings" section; removes "no `.lproj` anywhere" from the gap list.

#### F3 — Constant mirrors — M
Kotlin/Native exports top-level `const val`s in `shared-domain` (e.g. `Constants.kt`, `OtpTiming.kt`). Replace Swift `static let` mirrors with framework references; where export rules hide a member (`copy`-family), route through a small `SharedConstants` façade object in `:shared-domain` iosMain. Delete `test_ios_constant_mirrors.py` when `ios/` contains no restated constants; the framework link is now the check.

#### F4 — OfflineOTPKit retirement — L
After F1–F3, OfflineOTPKit (21 files, ~1,367 LOC) is forwarding boilerplate. Inline call sites onto the framework directly (`try engine.…`), namespaced `OfflineOTP.`, in `App/Sources`; delete `Sources/OfflineOTPKit`, `Package.swift`, most of `Tests/OfflineOTPKitTests` (keep the suites that still pin external contracts — rewrite them as XCTest in `App/Tests` against the framework + `corpus/golden`); update `project.yml` (tests reference framework; `GoldenCorpus` path already `corpus/golden` after A2); SwiftPM CI step removed from workflows. *YubiKit exception:* if any Swift class owns YubiKit transport state not expressible in Kotlin/Native cinterop (documented at F6), it moves to `App/Sources/YubiKitBridge/` — still not a SwiftPM package.

#### F5 — iOS CI truth — M
Dispatch `ios.yml` per F1/F4 merge; ensure all 13 Swift test suites registered in `project.yml` pass (they encode androidTest-equivalent crypto/database vectors); artifact checks green; record run IDs in the PR.

#### F6 — YubiKit bridge seam — S
One page in `ios/README.md`: exactly what Swift may own (YubiKit transport, Secure Enclave keys, UIKit), what it may not (formats, crypto parameters, wording, policy); guard: `SharedYubiKitBridge*` contains no `CC_*`/`CommonCrypto`/`CryptoKit` calls; `test_swift_bridge_compile_contracts.py` trimmed to that seam.

### Phase G — wording pipeline convergence

#### G1 — One-way generation, enforced both ways — S
Keep Android `values-*/strings_compose.xml` → `ComposeLocales.kt` generation (it carries the real 30-locale translations). Add the reverse completeness check: every `compose_*` key referenced by any host face exists in every locale (Android lint covers XML; the generator fails on missing keys per-locale with the existing "falls back to English" rule). RFC: do **not** hand-edit `ComposeLocales.kt` — it stays generated.

#### G2 — Hardware wording — M
`app/src/main/res/values/strings_hardware.xml` (English-only): route sentences into the compose catalogue with all 31 locale faces (translation work delegated per existing Android translation practice), or formally fence as English-only in the catalogue with a tracked exception — implementer chooses per string after inventory; no sentence survives outside the catalogue.

#### G3 — Thin faces review — S
`DesktopStrings.kt` (101) remains the only desktop locale face (it reads `ComposeLocales` + Java locale); `AndroidLocale.kt` remains the only Android face (reads Context/configuration). No other file may resolve a locale. Guard: `grep -rn "Locale.getDefault\|toLanguageTag" --include=*.kt app desktop* ui*` → these two files + tests.

#### G4 — Wording guard cleanup — S
After F1/G3: `test_ios_string_surface.py` retired (or tripwire form), `test_host_sentence_duplicates.py` table stays empty-forever (keep as cheap regression), `test_compose_translations.py`/`test_compose_locales_generation.py` keep; `test_android_*_strings.py` (30 files) migrate assertions from Android-face resolution to catalogue membership.

### Phase H — guard lattice retirement & boundary enforcement

#### H1 — Lattice classification — M
Appendix §9 seeds the keep/replace/retire disposition for every guard family; complete the table so no guard is orphaned from an owner phase. Output is a reviewable appendix, not code.

#### H2 — Deletion discipline — continuous
Every chunk above names its guard delta; deletion PRs are forbidden from touching behavior and vice versa.

#### H3 — Boundaries by construction — M
Replace regex-over-source `check_shared_boundaries.py` with a derived check: **allowed module edges are exactly the `project(':…')` edges declared in each module's `build.gradle`** (already parseable), plus a compile-enforced rule: no module other than hosts may declare `api 'org.json:json'` / yubikit / JCA. Implement as a repo script rewritten to read Gradle files (or a Gradle task); delete `PROJECT_EDGES` by hand. Kotlin sandbox: keep; add a **stub/SDK drift check** (CI downloads the real artifacts and diffs stub signatures; failure blocks shared-code PRs) or, failing that, mark every sandbox PASS with "non-authoritative" in CI summary — never silent. `test_kotlin_sandbox_harness.py` updated.

#### H4 — CI matrix truth — S
Shared modules' owners require: guard suite + `:shared-domain:desktopTest` + `:desktop:test` + Android debug build on every shared-code PR; `ios.yml` dispatch required for `ios/**` and Kotlin/Native export-surface changes. Document in `docs/` and in CONTRIBUTING if present; else in README.

### Phase I — cleanup and release

#### I1 — Module pruning — S
`settings.gradle`, root `build.gradle` inventory, `gradle/dependency-inventory.gradle`, wrappers/properties: drop traces of `:core`, `:ui`, `:ui-model`.

#### I2 — Documentation — S
export this plan to status table (done/deferred/cancelled), README ("Platforms" and "Status" sections updated to reflect one shared stack), `ios/README.md` (Swift retirement complete), `corpus/golden/README.md` (already neutral), fastlane metadata if store copy references the architecture (check `fastlane/metadata`).

#### I3 — Final audit — M
Fresh-clone build on Linux (Android debug both flavors + desktop distZip + guard suite + sandbox); dispatched `ios.yml` green; reproducible-build verification; dead-surface gate; tag `vNext-rc1` per release process.

---

## 7. Guard-suite retirement lattice (summary)

| Family (examples) | Disposition | Gate |
| --- | --- | --- |
| `test_shared_*` workflow/parity (e.g. `test_backup_restore_parity`, `test_shared_vault_protocol`) | **Replace** by commonTest-on-all-targets + corpus witnesses | after B4/C2 per family; fully by H3 |
| `test_*_strings` / locale parity (Android/desktop/iOS) | **Replace** by catalogue generation + completeness checks | after G1–G4 |
| `test_android_*_strings.py` (30 bridge files) | **Retire** with the bridges | D4/G4 |
| `test_ios_*` / `test_swift_*` (app, package, call sites, constant mirrors, string surface) | **Retire** per F chunk; replaced by `ios.yml` + XCTest | F1–F5 |
| `test_compose_*` / `test_portable_*` / `test_ui_*` layer ownership | **Retire** as modules collapse | C4/H3 |
| `check_shared_boundaries.py` | **Rewrite** to derive edges from module build files | H3 |
| `test_core_module_boundary` → `test_jvm_adapters_boundary` | **Retarget** | B4 |
| `test_dead_surface`, `test_unreferenced_strings`, resource checks | **Keep** (drift tripwires) | permanent |
| `test_manifest_*`, `test_release_signing*`, `test_supply_chain`, `test_verify_reproducible_build*`, `test_no_github_automation` | **Keep** (release security) | permanent |
| `test_build_*`, `test_ci_*`, `test_gradle_*`, `test_workflow_*` | **Keep**, update paths | permanent |
| Sandbox gates (`scripts/kotlin-sandbox/`) | **Keep**, add drift check or mark non-authoritative in CI | H3 |
| `test_host_prose_literals` / `test_shared_prose_literals` / `test_host_sentence_duplicates` | **Keep** as empty-table tripwires | permanent |
| `test_cross_app_feature_parity` | **Replace** by at least two in-tree target witnesses per capability (JVM + Android device or iOS XCTest) | after D6/F5 |

Rule restated: **no guard is retired before its replacement evidence runs in CI.**

---

## 8. Verification matrix

| Surface touched | Local (this workspace) | Full host / CI | macOS / dispatch |
| --- | --- | --- | --- |
| `corpus/`, fixture generators | guard suite; manifest hash check; `git diff --exit-code` after regen | Gradle tests consuming corpus | iOS XCTest (`GoldenCorpus`) |
| Kotlin commonMain/commonTest moves | sandbox `compile-*.sh`; guard suite | `:shared-domain:allTests` on 3 targets | `ios.yml` |
| JVM adapter moves (org.json/JCA) | guard suite; sandbox with stubs (marked non-authoritative) | `:jvm-adapters:test` (renamed), `:desktop:test` | — |
| Android host work | guard suite (text) | `:app:assembleFdroidDebug/PlayDebug`; androidTest on emulator/device in CI | — |
| Desktop host work | guard suite; `compile-desktop.sh` | `:desktop:test`, `:desktop-compose:distZip` | — |
| Wording/catalogue | guard suite; generator idempotence | compile of all modules | iOS build + F2 XCTest |
| iOS Swift | **not compilable here** — `test_*` text guards only | n/a | `ios.yml` green mandatory |
| Module deletion | guard suite; `check_shared_boundaries.py` | full matrix + reproducible build | `ios.yml` |

Known environment gaps in this workspace (honest record): no Gradle dependency resolution, no Android SDK, no Xcode. Every "Verified" claim for those surfaces is delegated to CI; chunk PRs must link the green run.

---

## 9. Risks and mitigations

1. **iOS cannot be compiled locally.** → Slices (F1*) are individually dispatchable; no iOS chunk merges without a green `ios.yml`; text guards gate shape, never correctness of values; F3/F4 land behind the largest XCTest coverage first.
2. **Guard deletion before evidence exists (ratchet inversion).** → §7 gate column; a guard moves to retire only with its replacing evidence linked in the same PR.
3. **Corpus moves silently break binary fixtures.** → `.gitattributes -text` pin kept (`corpus/golden/**`); manifest hash check (A4) runs in guards; `git mv` used throughout.
4. **"Move" chunks accrete behavior changes.** → Behavior-changing edits inside moves are review-blocking; anything discovered during a move is filed as a follow-up chunk, not smuggled in.
5. **Android translations lag the catalogue.** → Generator idempotence + per-locale fallback-to-English rule already in place; G1 adds the reverse completeness check; translations are data, never code.
6. **Compose compiler/KMP/IOS export breakage (label/constructor rules).** → `test_ios_swift_kotlin_call_sites.py` + `test_ios_kotlin_bridge_contract.py` stay until F4, then are superseded by the real Swift compiler in CI.
7. **Scope creep into a rewrite.** → Non-goals (§10) are binding; any proposed addition goes through the plan-of-record process, not the chunk PR.
8. **Release reproducibility regression from module graph changes.** → I3 runs `scripts/verify_reproducible_build.sh`; E4 covers packaging per release artifact.
9. **Reviewer fatigue on big D/E/F chunks.** → D/F are pre-sliced (D2 per import flow; F1 per file; E1 per 4–5 files); every slice ≤ ~400 LOC moved.
10. **Half-done phase tails fossilize again.** → Every phase ends with an explicit "module deleted / target allTests green / guard retired" checklist; a phase isn't done while a module it was meant to delete still exists.

---

## 10. Non-goals

* No new features, no UI redesign (Dark Forest stays), no new platforms (no Intel iOS simulator, no watchOS, no web).
* No replacement of YubiKit, Compose, SQLCipher/Android Keystore, CommonCrypto/Secure Enclave (iOS keeps Secure Enclave; Swift bridge only).
* Not collapsing `:shared-domain` and `:ui-contract` into one module (different stability contracts; domain moves faster than presentation values).
* No rewrite of the vault on-disk format, backup format, or corpus vectors — they are pinned, intentionally.
* Not moving `app/src/main/res` Android-only faces (notifications, widget icons) until D5 proves them dead; not translating new languages.
* Not adopting Gradle version catalogs / build-logic modules as part of this plan (H3 may do so narrowly).

---

## 11. Progress log

- [x] **A1** — plan recorded (this document)
- [x] **A2** — corpus at `corpus/golden`; all writers/readers rewired; guard pins the new home (byte-identical moves)
- [x] **A3** — mirrored `SshCopyPolicyTest` deleted from `:core`; new `test_no_mirrored_tests.py` fails on any same-basename test class in two modules (verified failing on a synthetic pair)
- [x] **A4** — `corpus/golden/MANIFEST.sha256` (sha256sum format, generated by `scripts/fixtures/generate-corpus-manifest.py`); guards pin format, completeness, hashes and a per-fixture test-witness rule; all fixtures pass today
- [x] **A5** — drift gates wired into `scripts/ci/desktop-ci.sh` (corpus manifest + vault-protocol + entry-documents `--check`, golden regeneration byte-compare after the sandbox build); `test_desktop_packaging.py` now requires their presence
- [x] **B1** — `:core` inventory + bikeshed dispositions: `docs/appendix/core-inventory.md` (76 main files classified; JVM roots pinned: org.json in `Database/Entry*`, JCA `SecretKey` in `Utilities/SessionContracts`, `JvmOperationLock` in `Tasks/TaskContracts`; no file qualifies for commonMain)
- [x] **B2** — alias shims deleted: `Utilities/Blake2b.kt` and the `EntryRecordKind/EntryRecordAlgorithm`, `SessionLockReason/SessionFailure/SessionRejection`, `PersistenceReadFailure/PersistenceWriteFailure/PersistenceCommitState`, `SshCopyField` typealiases repointed to `domain.*` owners across 36 files; guards updated to assert absence; suite green (2,267, skipped=4)
- [x] **B3** — closed as no-op with evidence: transitive-closure scan (see `docs/appendix/core-inventory.md`) shows every remaining `:core` file either has JVM markers or depends on the JVM-bound roots; not one is a commonMain citizen. Gradle/iOS verification delegated to CI
- [x] **B4** — `:core` → `:jvm-adapters`: module renamed (`git mv core jvm-adapters`) with the same plugins (`org.jetbrains.kotlin.jvm`, `java-library`, `java-test-fixtures`) and dependency kinds (`org.json`/yubikit `api`, commons-codec `implementation`); settings.gradle, root inventory, all consumers (`:app`, `:desktop`, `:desktop-compose`, `:ui`, `:ui-model`) repointed; kotlin-sandbox compiles renamed (`compile-jvm-adapters.sh`) and outputs `reports/kotlin-sandbox/*/jvm-adapters`; `test_core_module_boundary.py` retargeted to `test_jvm_adapters_boundary.py`; `check_shared_boundaries.py` PROJECT_EDGES updated; guard suite green (2,267, skipped=4); desktop corpus README + `generate-golden-fixtures.sh` updated; MANIFEST regenerated. Gradle/Android/iOS compiles delegated to CI
- [x] **B5** — `:core` deleted by the rename: no `:core` module remains in `settings.gradle` or any `build.gradle`; remaining `:core` text is historical (CHANGELOG/plan/appendix). Sandbox results identical before/after the rename (432 adapter tests: 3 pre-existing environment failures, same set on the parent commit; desktop sandbox: 503 tests, 2 pre-existing failures, same set on parent); guard suite green
- [x] **C1** — `:ui-model` aliases deleted: `ui.vault.Email*` typealiases removed; consumers (`AndroidVaultController`, `DesktopEntryEditing`, `ComposeDialogViews`, `EmailEditDialog`, `EmailSettingsDialog`, `VaultView`) import `com.fairuniversal.offlineotp.Utilities.*` directly; desktopTest harnesses import the common owners; sandbox source list pruned (`run.sh`); sandbox `compile-ui.sh` green (all phases, host 7/7), guard suite green (2,267, skipped=1)
- [x] **C2** — `:ui-model` deleted end to end: 4 portable frame values (`TokenDisplay`, `VaultClock`, `VaultCardState`, `VaultDialogs`) moved to `:ui-contract` `commonMain` (pure Kotlin; no toolkit/platform imports); 15 JVM engine→presentation adapters moved to `:jvm-adapters` under `ui.vault` (`api project(':ui-contract')` added); 49 `desktopTest` suites moved to `:jvm-adapters`' plain JVM test source set — deviation from the plan text: they run in the existing `:jvm-adapters:test` / sandbox phase 4 lane instead of the corpus-witness runner (no assertion changed). `:ui-model` removed from `settings.gradle`, `:app`, `:desktop`, `:desktop-compose`, `dependency-inventory`; `:ui` now exposes `api project(':jvm-adapters')` alone; `check_shared_boundaries.py` edges rewritten (`jvm-adapters → {shared-domain, ui-contract}`); kotlin-sandbox rewired (`compile-ui.sh` phase 1 compiles jvm-adapters against contract+domain with no Compose stubs — the Compose-free boundary now rides phase 1; phase 4 compiles only the presentation-adapter suites with `contract:domain` on the classpath; `run.sh` compiles the contract inline in the phase-1 invocation and lists the 15 adapters as part of the physical tree; `compile-desktop.sh`, `verify-desktop-build.sh` jar list updated). Frame-layer guards (`test_compose_ui_module.py`) now assert both owning modules (contract for the 4 values, adapters for the rest) and that neither declares Compose. Evidence: guard suite green (2,267 tests, skipped=1); sandbox `compile-ui.sh` exit 0 (411/411 presentation tests, host 7/7), `run.sh` exit 0 (458/458 contract tests), `compile-desktop.sh` 503 total with the 2 pre-existing environment failures (same set on parent); Gradle/Xcode delegated to CI. Remaining `:ui-model` text is historical (CHANGELOG/this plan/appendix)
- [x] **C3** — `:ui` split executed as consolidation, not as a projection/shell split (deviation from the plan text): the 16 `jvmHostMain` + 4 `androidMain` files moved **unchanged** into `ui-foundation`'s new `jvmHost` intermediate source set (`applyDefaultHierarchyTemplate`, `withCompilations` matching JVM and `androidJvm`), which carries `api project(':jvm-adapters')`; `commonMain`/iOS stay engine-free (`check_shared_boundaries.py` verifies; `COMMON_IMPORTS['ui-foundation']` unchanged). The Android ComposeView faces stay in `androidMain` rather than moving to `:app` (`:app` has no Compose plugin by design; the mount lives where the Compose compilation lives); the engine→presentation adapters stay out of `commonMain` (toolkit-free but engine-coupled). Evidence: guard suite **2267 tests OK, skipped=1**; sandbox `compile-ui.sh` exit 0 (411/411 presentation tests, phase 7 host 7/7, android seam type-checked); `run.sh` exit 0 (458/458 contract tests); Gradle/Xcode delegated to CI
- [x] **C4** — `:ui` deleted end to end, folded into the same change as C3: module removed from `settings.gradle`, `:app`, `:desktop-compose`, `dependency-inventory` (`jvmModules`); `check_shared_boundaries.py` drops the `ui` edge (`desktop-compose → {jvm-adapters, desktop, ui-foundation}`, `app → {jvm-adapters, ui-foundation}`, `ui-foundation` comment explains the host-layer engine edge); `compile-ui.sh` phase 3 is a single `ui-foundation-jvmhost` compile with `-Xfriend-paths="$OUT/foundation"` (the old `$OUT/ui-isolated` + combined double compile is gone); phase 6 keeps friend-path access; `run.sh` source list, `test_*.py` owners (`test_compose_ui_module.py`, `test_native_compose_foundation.py`, `test_compose_module_boundary.py`, `test_about_libraries.py`, `test_android_shared_dialogs.py`, `test_shared_vault_view.py`, ownership/scan guards) and `test_no_production_logs.py` retargeted; empty `ui/` tree removed. Remaining `:ui` text is historical (CHANGELOG/this plan/appendix)
- [ ] **D1** … **I3** — see §6

Pre-existing sandbox failures, identical on the parent commit and unrelated to these chunks (they are not introduced or fixed here): `SharedEntryListTest.theSearchIsCaseBlindAndLocaleIndependent`, `SharedEntryListTest.theStoredOrderIsTheOnlyOrder`, `EntryListPresentationTest.activeSearchSurvivesEntryChangesUntilCleared` (adapter sandbox, 3/432); `EntryEditorAndBackupTest.theManualOrderIsPersistedAndRefusedOutsideTheUnsortedView`, `PreferencesExportDesktopTest.aDesktopFileIsRefusedByAndroidAndViceVersa` (desktop sandbox, 2/503).

Each merged chunk: tick its box here and state the verification evidence (suite result, CI run IDs, dispatched `ios.yml` ID).
