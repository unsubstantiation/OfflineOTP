# Shared UI completion checklist — historical starting audit

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

For the current remaining-work sequence see the [active plan](shared-ui-completion-plan.md).
The matrix below describes its reviewed base; implementation follow-ups supersede parts of it.

Reviewed revision: `150d72fb950b8ad139908bf7600df92de198eef1` (`master` base).
Working branch: `arena/8c769fd4-offlineotp`. Review date: 2026-11-20.
This is a documentation-only production-caller review, not a platform execution pass.

This checklist supersedes the **current-work interpretation** of the older
[baseline](shared-ui-completion-baseline.md). That audit and the chronological entries in
[migration status](shared-ui-migration-status.md) remain historical evidence.

## Definition of complete

Common Kotlin must own end-to-end business decisions, authoritative state and workflows;
shared Compose must render that state and dispatch its actions on all production platforms.
A shared leaf policy called by native orchestration is partial adoption, not completion.
JVM `:core` sharing alone does not make an owner available to Apple `commonMain`.

For every row below: **common owner → actual production caller → delete superseded
implementation → behavior/failure tests → platform evidence**. Do not add transitional
engines, compatibility coordinators or runtime fallback implementations. Preserve supported
legacy file reading and explicit container conversion; those features are not scaffolding.
Only the minimal official YubiKit Swift SDK bridge is an approved final Swift exception.
Native capabilities must not take back workflow authority. Keep platform serialization:
admission tickets are not locks and cannot undo completed IO.

## Completed since the old baseline (implementation, not Apple certification)

| Area | Current production chain | Removed / no longer an open implementation task |
| --- | --- | --- |
| Credential provisioning | `SharedVaultCrypto` → `IosVaultCrypto` → `VaultPasswordProvisioning` / `VaultPasswordCredentials` | Swift fresh-salt/KDF/credential-settings assembly policy |
| Stored credential metadata | Shared facade → `VaultStoredPasswordCredentials` / `VaultPasswordSettings` | Swift legacy credential decoding, normalization, defaults and verifier comparison |
| Settings-to-header | Shared persistence `openPassword(password:vault:settings:)`; the settings descriptor is built inside the shared engine (`IosVaultCrypto`) | Native settings-to-header construction policy (`VaultContainer.fromSettings` and the native Base64/KDF normalization), deleted |
| Password byte-open | `PasswordVault.open` → `SharedVaultCrypto.openPassword` → `VaultPasswordOpen` | Native container/legacy authentication branch and `deriveSessionKey`; file/model ownership remains native |
| Container crypto | Shared facade → `VaultContainerCrypto`; plaintext-only copy opening through `VaultPasswordOpen.openContainer` | Native key-layout/AAD/nonce/framing logic; Swift derive-then-open and direct container key-export surface |
| Credential settings publication | `writeEncrypted` → shared persistence `commit(..., publication)` → private post-promotion publication | Separate native post-save sequencing and nonthrowing credential publication; quarantine is common-owned |
| Backup crypto/write | Shared facade → `BackupPasswordOpen` / `EncryptedBackupWriter` | Native ordinary-backup KDF branch, pre063 hash/key/decrypt sequence, fresh-write orchestration and test-only deterministic writers |
| Protocol policy | Required `SharedVaultProtocolAdapter` → `VaultProtocol` | `NativeVaultProtocolAdapter`, native vault/backup parsers and default native-policy constructor paths |

Do not repeat these moves by creating another owner. Extend/reconcile the existing common
owners. `SharedPropertyListSettings` still has `try?` in ordinary setters/removal; the
transaction-critical credential batch is now throwing. Thus old B1 is implemented for
credentials, not an assertion that every settings write propagates failure or that Apple
runtime publication behavior has been verified.

## Remaining ownership and deletion matrix

Paths are repository-relative. `domain/` below means
`shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/`.
Each acceptance gate is work to prove, not a claim that existing tests already cover it.

| ID / chunk | Common owner to complete or reconcile | Production caller / native decision still present | Delete after wiring | Acceptance gate |
| --- | --- | --- | --- | --- |
| V1 / 2 | `PasswordVaultTransaction`, provisioning and `VaultPersistenceExecutor` as one coherent create/rekey operation | `ios/Sources/OfflineOTPKit/PasswordVault.swift:create/changePassword` stages credentials, authenticates, constructs candidates and sequences publication capability | Native transaction bodies and `CredentialSettings` staging, not a second native coordinator | Create conflict; failed prepare/backup; wrong old password; promotion/readback/publication failure; no false success; both recoverable files preserved; retry blocked after quarantine |
| V2 / 2 | `VaultOpenExecutor` with `VaultPasswordOpen` and a shared key-open route | Same file `open/openWithKey/decrypt`: file checks/read, key-based format choice, UTF-8/native model construction | Native read/authenticate/decode sequencing and duplicate format routing | Missing/unreadable/corrupt file; wrong password/key; malformed document after valid authentication; no partial models/session on failure; no fallback |
| V3 / 2 | Reconcile `VaultSaveExecutor`, `VaultPersistenceExecutor`, snapshot/conversion/copy/restore owners | Same file `writeEncrypted/snapshot/migrateToContainer`; `SharedPersistenceAdapter` delegates actual commit/backup/restore but does not own all preparation | Candidate selection/assembly, native snapshot/conversion workflow and duplicate orchestration | Expected-current conflict, pending files, exact document verification, authenticated rollback, ambiguous acknowledgment quarantine, exact-file snapshot, interrupted explicit conversion |
| V4 / 2 | Same transaction contract on real Android and JVM routes | `app/.../Utilities/EntryPersistence.kt` → `DatabaseHelper.readVault/saveVault/changeVaultEncryptionWithContainer`; desktop `DesktopStorage` → core `PasswordVault` → common executors | Android journal/promotion decisions and core credential/settings policy after common adoption | Android Keystore and portable password routes both exercised; settings/journal interruption; preserve backups and all existing Android security modes |
| M1 / 3 | Shared model collection + `EntryCommitExecutor`/admission and mutation policy | `ios/App/Sources/VaultStore.swift:save/commit/add/remove/update`; desktop `DesktopVaultState:advanceCounter/submitPin/setCounter` | Native mutable-list transactions, rollback/publication and duplicate revision decisions | Persist-before-publish for every mutation; failed save leaves authoritative state unchanged; concurrent edits, counters/HOTP, metadata/extensions and imports retain behavior |
| S1 / 3 | `SessionAuthority` plus shared operation/session state | `VaultStore.unlock/lock/unlockWithBiometrics/unlockWithHardwareKey`; Android controller/EntryPersistence; desktop vault state/controller | Duplicate generation/revision, key lifetime, unlock adoption and stale-result decisions | Lock/rekey/background/close during delayed crypto, persistence, hardware and import; no stale publication or use of obsolete keys; cleanup on all exits |
| B1 / 4 | Common import/export workflow using `VaultProtocol`, `BackupPasswordOpen`, `VaultPasswordOpen`, codecs and writer | `EncryptedBackup.open/openSelected` still dispatch strings, LinSCP closure, UTF-8/BOM/duplicate/native-model checks; `VaultStore` drives preview/restore | Outer Swift route switch, duplicate validation and restore/model orchestration | Explicit wrong format never falls back; plain/pre063/current/legacy/container/LinSCP parity; invalid UTF-8, duplicates, cancellation and empty/malformed imports; no half restore |
| B2 / 4 | Existing automatic-backup session/runtime/pending/worker owners | Apple `ComposeVaultHost` binds `IosSessionAutomaticBackup`; Android `EntryPersistence`/worker and desktop automatic-backup host retain capability integration | Residual native eligibility/completion/persistence policy, not provider execution | Locked vault forbidden; stale job invalidation; provider cancellation, pending markers, duplicate completion, settings/grant loss; exact vault copy versus separate-password export distinction |
| H1 / 5 | Common hardware enrollment/unlock/OATH operation state machine | Apple `ComposeVaultHost` → `HardwareNativeOperation`, `HardwareFidoReader`, `HardwareOathReader/Writer`; desktop `HardwareKeyManager` → core clients; Android SDK/activity wiring | Native timeout/retry/cancel/enrollment/adoption coordinators | NFC/USB disconnect, wrong PIN, cancellation/timeout, duplicate callback, lock/rekey mid-operation; minimal official SDK transport capability only |
| P1 / 6 | Shared presentation action/state/effect ownership | `ComposeVaultHost`, `VaultStore`, `app/.../View/AndroidVaultController.kt`, desktop host/controller/state | Native navigation/validation/error/recovery decisions and duplicate view models | Same action/state/effect behavior across platforms, including lifecycle interruption; no host shortcut bypasses session/mutation admission |
| D1 / 7 | Boundary enforcement + release evidence | Remaining native model/bridge/package paths and overlapping executors | Unused APIs, projections, retired package paths and stale architecture text | Source deletion audit; no runtime fallback; commit-specific native/device/provider/hardware evidence; all unresolved failures classified and addressed |

`app/...` and core utility names mean their `src/main/kotlin/com/fairuniversal/offlineotp/`
roots. Desktop types are under `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/`.

## UI action-family inventory and cutover gates

This is the source-backed action-family inventory, not an assertion that every literal
command identifier has been individually audited. Chunk 6 must enumerate each dispatched
identifier in these hosts and map it to one tested common transition before deleting hosts.
No unclassified native command handler may be accepted as complete.

| Action family | Current anchor | Required owner / deletion | Gate |
| --- | --- | --- | --- |
| Setup, create, password/key/biometric unlock, lock, password change | `VaultStore` / Android controller / desktop vault controller | Chunks 2–3 common operation + session owners; delete native adoption decisions | No activation before full success; stale/duplicate unlock rejected |
| Add/edit/delete, categories, filtering/reorder, HOTP/PIN/counters | `VaultStore`, shared list policies, `DesktopVaultState` / Android controller | Chunk 3 authoritative mutation owner + chunk 6 presentation; delete host rollback/validation | Save failures, stale revisions, filtered reorder and all entry kinds/extensions |
| Import/preview/merge/replace, preferences, full copy and encrypted exports | `VaultStore`, `EncryptedBackup`, provider hosts | Chunk 4 common workflow + chunk 6 navigation; delete host planning/route decisions | Correct format/mode, cancellation, duplicates, password validation and provider failure |
| Settings/security, automatic backup, auto-lock/background | `ComposeVaultHost`/`VaultStore`, Android/desktop hosts | Common settings/session/backup state + effects; delete native eligibility/navigation decisions | Failed settings durable write cannot display committed state; no locked backup |
| Hardware list/copy/rename/delete/enroll/unlock | `ComposeVaultHost` hardware command handlers and platform hardware managers | Chunk 5 common operation state + chunk 6 rendering | Session-bound results, confirmation, PIN/cancel/retry parity |
| Permissions, picker/camera, clipboard, windows, lifecycle delivery | Platform hosts | Capability execution stays platform-specific; common owns what/when/how results affect workflow | Denial, cancellation, late callbacks and backgrounding cannot bypass admission |

## Execution sequence and test anchors

1. **This refresh:** documentation/source review only. Completed below.
2. **Vault engine:** start V1–V3 by writing the common operation contract and reconciling
   executor safety differences; wire Apple callers and delete native bodies. Cover V4's
   Android production route explicitly, not via a desktop-only test. Existing anchors:
   `VaultPersistenceExecutorTest`, `VaultPasswordCredentialsTest`, `VaultCryptoEngineTest`
   and common open/save/snapshot/transaction tests. Their existence is not complete coverage.
3. **Mutation/session:** M1/S1; reuse admission/authority tests and add cross-operation
   interleavings with real persisted outcomes. Never replace a host lock with a ticket.
4. **Backup:** B1/B2; preserve independent fixtures and the existing automatic-backup
   session/pending/coordination suites. Provider evidence can run in parallel.
5. **Hardware:** H1; preserve official SDK/transport functionality, move orchestration,
   add delayed-result/state-machine tests and platform hardware evidence.
6. **Presentation:** P1; finish the identifier-level action ledger, shared transition tests,
   then delete native state/navigation decisions per screen.
7. **Deletion/release:** D1; finish cleanup and commit-specific release matrix.

No new crypto leaf migration is the starting task for chunk 2: operation ownership is.
Verification runs alongside each chunk; chunk 7 is the final gate, not the first time
native/platform tests should execute.

## Verification ledger — no refreshed CI claim

- The prior implementation handoff records **344 common/JCA/JVM tests**, **938 Python
  checks (2 skipped)**, sandbox/boundary/whitespace passes. These are historical results,
  not tests executed by this documentation refresh or a release pass for this base.
- Added Apple Kotlin bridge tests exist but the handoff does not establish successful
  Apple compilation/exported ABI/runtime execution for these cumulative changes.
- Previously reported Cocoa 512 coordination failures remain unresolved in the recorded
  evidence. Runner-acquisition failures supplied no execution evidence. Neither proves
  the current revision passes or fails the same scenario.
- Prior non-iOS success reports are retained as historical/user-reported evidence; later
  desktop failures require commit-specific diagnosis. No current CI statuses were fetched
  in this refresh. Do not describe historical in-progress jobs as still running today.
- Required next evidence: Kotlin/Native framework/bridge compilation and Apple runtime
  scenarios, Android live database/Keystore and provider scenarios, desktop builds and
  workflow scenarios, hardware and interruption/recovery matrix. Record commit, command,
  platform, outcome and artifacts for each; do not infer parity from source guards.
- Do not initiate Swift/Xcode builds under the standing instruction. Kotlin/Native checks
  may use Apple SDK/simulator facilities. Verification still blocked by that constraint
  must be stated rather than replaced with a false completion claim.

## Chunk 1 exit checklist

- [x] Reviewed current production caller chains against revision above.
- [x] Separated completed credential/crypto/protocol moves from remaining orchestration.
- [x] Named common ownership targets, native callers, deletion targets and acceptance gates.
- [x] Included Android's distinct live database route and JVM/core residual policy.
- [x] Inventoried UI action families and identified the remaining literal-command ledger gate.
- [x] Separated historical test evidence, unresolved failures and pending native verification.
- [x] Ordered chunks 2–7 without fallback engines or extra native coordinators.
- [ ] Full shared UI completion — not claimed.

## Refresh validation

Documentation-only validation: **938 Python checks OK (3 skipped)**, shared source
boundaries, local link targets in the four edited/new documents, and `git diff --check`
passed. Tool-dependent skips are not execution evidence. No new JVM/Android/Apple/desktop
runtime tests, CI queries or Swift/Xcode builds were run. Python log:
`/tmp/checklist-python.log` (ephemeral, not a committed release artifact).

## Chunk 2 implementation follow-up — Apple credential transactions and save

The matrix above is the reviewed starting state. This branch now wires Apple create,
rekey and normal save through `VaultPasswordOperations` on the same `IosVaultPersistence`
instance/executor used by backup/restore/commit. Native credential staging, create/rekey
phase sequencing and `writeEncrypted` candidate assembly are deleted. The common owner
uses existing provisioning, password-open, protocol, container and verified-persistence
owners; it does not weaken promotion verification or use the JVM phase-port transaction
as a replacement for Apple's conflict/pending/rollback contract.

V1's Apple sequencing/staging implementation is moved; V3's normal-save preparation is
moved. These are not completion marks for all V1–V4: native file/model opening,
snapshot/explicit conversion, Android live database and core credential-policy convergence
remain. `PasswordVaultTransaction` still serves JVM callers; convergence with the complete
byte-operation contract is outstanding, not certified by adding another facade. Caller
serialization is still required around the whole operation.

Validation: **352/352 common/JCA/JVM**, **939 Python checks OK (2 skipped)**, sandbox,
boundaries and whitespace pass. The operation suite includes a real Argon2/JCA create/
rekey/settings round trip as well as injected conflict, backup, promotion and publication
failures. The Apple settings/filesystem operation test was added but not compiled/executed.
No Swift/Xcode builds were run. Chunk 2 as a whole remains in progress.

### Chunk 2 follow-up — common file opening and snapshots

V2's Apple password/key file-read/authentication/document-validation sequence now delegates
to `VaultPasswordOperations` through the same `IosVaultPersistence`. Both use
`VaultOpenExecutor`; password open retains its key only until document validation succeeds.
V3's snapshot sequence now uses `VaultSnapshotExecutor` and returns a destroyable exact-file
result. Swift `decrypt` and manual snapshot read/authenticate/return code were deleted;
Swift entry projection and host serialization remain. This supersedes those parts of the
starting matrix and prior follow-up, not the outstanding explicit-conversion and V4 work.

Validation: **356/356 common/JCA/JVM**, **940 Python checks OK (2 skipped)**, all sandbox
checks, boundaries and whitespace pass. Apple key-open/snapshot capability tests were added
but remain uncompiled/unexecuted. No Swift/Xcode builds ran. Native model/lifecycle ownership,
explicit conversion, Android live database and JVM transaction-contract convergence remain.
