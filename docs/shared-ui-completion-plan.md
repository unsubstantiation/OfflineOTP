# Shared UI completion — active plan

Reviewed base: `c80a4caaf1996db2392f961148bd508790dff7be`.
Branch: `arena/5e99a915-offlineotp`. Review date: 2026-11-20.

This plan supersedes the starting-state interpretation of the older
[ownership checklist](shared-ui-completion-checklist.md). Its follow-ups and
[migration status](shared-ui-migration-status.md) retain historical evidence.
This refresh is source review, not a new runtime or release certification.

## Complete means

Common Kotlin owns authoritative models, session lifetime, durable mutations and workflows.
Shared Compose renders common state and dispatches common actions on every production
platform. Hosts execute capabilities, not alternative business workflows. Delete superseded
implementations directly: no temporary replacement engines or compatibility orchestration.
The sole intended final Swift exception is the minimal official YubiKit SDK bridge.
Preserve supported legacy formats and explicit conversion as product features.

Each chunk must deliver **common ownership → production wiring → native/duplicate deletion
→ failure/interleaving tests → platform evidence**. Passing source guards alone is not parity.

## Chunks

| Chunk | Deliverable and production anchors | Exit gate |
| --- | --- | --- |
| 1 — Rebaseline ownership (this change) | Identify merged work, residual owners, deletion targets and evidence gaps against the reviewed base | Current plan, source anchors and ordered gates; no repeated crypto migration or false completion claims |
| 2 — Finish Android vault transactions and recovery | Normal save/read already use opaque-key common owners. Cut over Android `changeVaultEncryptionWithContainer`, pending-journal/metadata recovery and remaining conversion/snapshot/backup paths. Retire overlapping unused APIs | Real password and non-exportable Keystore modes; exact-document verification, conflicts, pending files, cancellation, ambiguous metadata acknowledgment, callback reentrancy, authenticated recovery and shared quarantine. Delete native workflow decisions only after common contracts cover them; keep locks and primitive/provider IO capabilities |
| 3 — Authoritative model, mutation and session | Move `VaultStore` mutation/adoption, `DesktopVaultState` and Android controller state into common owners using existing `SessionAuthority` and `EntryCommitExecutor` | Persist-before-publish; failures leave state unchanged; lock/rekey/background/close reject delayed results; counters, tags, metadata and imports preserved. Delete native mutable transactions, revision/adoption decisions and key lifetime ownership |
| 4 — Backup/import/restore workflows | Complete shared route/preview/merge/replace/export ownership over existing codecs and crypto; reconcile automatic-backup session/runtime/worker integrations | Explicit format never falls back; plain/current/legacy/pre063/container/LinSCP parity; malformed UTF-8, duplicates, cancellation, stale jobs, grant loss and pending markers tested. Exact vault copy stays distinct from password export. Delete native route/eligibility/restore orchestration |
| 5 — Hardware workflows | Common enrollment/unlock/OATH state machine; platform adapters execute official SDK/transport calls only | Wrong PIN, disconnect, timeout, cancel, duplicate callback, lock/rekey interleavings and real hardware evidence. Delete native retry/adoption/coordinator logic, retaining minimal SDK bridge |
| 6 — Presentation and lifecycle | Enumerate literal dispatched command identifiers in `ComposeVaultHost`, Android controller and desktop hosts; map each to common state/action/effect transitions | No unclassified host handler; navigation, validation, recovery and lifecycle behavior shared and tested. Picker/camera/clipboard/window hosts execute effects only; delete duplicate view models and host decisions |
| 7 — Final deletion and release gates | Remove unused bridges/models/packages and overlapping owners; enforce boundaries | Commit-specific Android, JVM/desktop, Apple, provider and hardware results; interruption/recovery matrix; no fallback implementation; every unresolved failure fixed or explicitly blocks completion |

Verification accompanies every chunk, not just chunk 7. Caller serialization must cover
whole file operations: admission tickets are not locks and cannot undo completed IO.

## Chunk 1 source audit — completed

Repository-relative anchors, reviewed at the base above:

- `shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPasswordOperations.kt`
  owns create/rekey/save/file password-open/key-open/exact authenticated snapshots using
  existing common engines and the verified persistence executor. Do not build another engine.
- `ios/Sources/OfflineOTPKit/PasswordVault.swift` delegates create/rekey/save/open/snapshot
  and explicit conversion to common persistence operations. Native Entry projection,
  serialization and caller locking remain. Do not redo the deleted Swift conversion workflow.
- `core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordVault.kt` delegates
  create/rekey/save/open/snapshot/recovery to common operations/executor. The retired
  `PasswordVaultTransaction` phase API is deleted, not an owner to extend.
  Cancellable `migrateToContainer` now also delegates to `convertToContainerAdmitted`;
  its separate conversion phase API is deleted. Do not recreate that owner.
- `desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/storage/NioAtomicFileStore.kt`
  preserves/reports interrupted staging. Pending-state recovery UX and provider execution
  evidence are not established by this IO capability change.
- `app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/DatabaseHelper.kt:readVault`
  now calls `VaultOpenExecutor.openWithKey` under DatabaseFileLock and journal recovery.
  Common framing/decryption/document validation is wired; native Entry projection remains.
  `JvmVaultKeyDecryption` retains the key handle, without exporting device-only keys.
- Android `writeEntries` now delegates to `VaultPersistenceExecutor.saveWithKey` using
  `JvmVaultKeyEncryption`. Byte-key Apple/JVM save shares that owner; native normal-save
  preparation/promotion is deleted. `saveAdmission` gates other writers alongside the
  native transaction-poison flag. Do not repeat this move or introduce another write engine.
- Android `changeVaultEncryptionWithContainer` still sequences backup, staging, metadata
  UUID publication and journal promotion. `recoverPendingDatabaseLocked` still reads the
  journal/marker, chooses promotion/discard and executes cleanup. Existing common
  `PersistenceWorkflow` and `PersistenceRecoveryPolicy` supply leaf decisions, not whole
  ownership. Native poisoned/reentrant-commit flags also remain. These are the next
  chunk-2 targets; retain DatabaseFileLock for the entire transaction.
- Android conversion, full-copy snapshot and raw backup still require common-workflow audit
  and wiring. Ordinary byte-key persistence cannot simply replace these paths: Android
  device keys may be non-exportable and metadata/journal recovery has distinct guarantees.
- `ios/App/Sources/VaultStore.swift` still owns unlock adoption, session setup, lock,
  biometric flow and model operations. Shared leaf policies do not make it a capability-only host.
- The older checklist's M1/S1, B1/B2, H1, P1 and D1 rows supply further caller/deletion
  anchors for chunks 3–7. Its V1–V3 starting rows must be read with their implementation
  follow-ups: create/rekey/save/open/snapshot orchestration already moved on Apple.

## Evidence and outstanding blockers

Historical handoff: **453 core/app sandbox-JVM**, **350 common/JCA/JVM**, **945 Python
checks OK (2 skipped)**; an earlier slice also ran six real NIO filesystem tests. These are
implementation-time results, not fresh execution against this audit. Retired phase-owner
tests were deleted, not skipped; common operation tests cover replacement behavior.
AndroidVaultReadDeviceTest was added but not compiled/executed in the recorded local work.
Sandbox AtomicFile intentionally throws: stub compilation is not live Android provider IO.

The reported Android/CodeQL INVISIBLE_REFERENCE failure was fixed by making the three
cross-module JVM capabilities public. The JVM runner now compiles a separate consumer
without friend paths; it reproduced the error before the fix and passed afterward.
That is targeted module-visibility evidence, not a successful Gradle release/CodeQL rerun.

The latest supplied simulator log ran **346 tests, with two failures** in Foundation
coordination before any accessor (Cocoa 512). Direct/canonical directory and file probes
failed under simulator home. The excerpt has no commit ID; it does not verify this base.
Do not repeat relocation/canonicalization as a proven fix, skip tests or substitute
uncoordinated IO. CI now prints sanitized service counters and collects info/debug events;
that is observability, not a root-cause fix. Zero counters do not prove service health.

No new CI statuses were fetched in this refresh. Apple framework exports, app compilation,
runtime/provider and hardware evidence must be commit-specific. Do not initiate Swift/Xcode
builds under the standing instruction; Kotlin/Native SDK/simulator checks are allowed where
available. Constraints do not waive release evidence. Record commit, command, platform,
outcome and artifacts. The sole intended final Swift exception remains the minimal official
YubiKit SDK bridge, not native model/session/hardware orchestration.

## Chunk 1 acceptance

- [x] Review current base and distinguish merged implementation from remaining work.
- [x] Name production owners, deletion targets and security/failure gates.
- [x] Include Android live routes, JVM convergence and all UI action families.
- [x] Select Android journal/metadata transaction ownership as the next bounded implementation task.
- [x] Preserve unresolved native evidence and no-Swift-build constraint.
- [ ] Full shared UI completion — not claimed.

### Next bounded implementation slice

Finish Android journal/metadata transaction ownership as these bounded sub-slices:

1. **Common journal recovery execution:** reconcile `PersistenceRecoveryPolicy.journal`
   with bounded journal framing, committed/expected UUID checks, promote/discard/cleanup
   ordering and exact readback. Wire `recoverPendingDatabaseLocked`; delete its native
   sequencing. Preserve startup-before-key-selection semantics: a settings marker is not
   proof of ciphertext authentication or permission to activate a session.
2. **Common create/rekey transaction:** use existing opaque-key crypto and verified byte
   operations. Own initial/read/authenticate/backup/candidate/stage/metadata/promotion order;
   preserve initialize conflicts and no portable-to-device silent downgrade. Platform code
   supplies key handles, UUID/IO/preferences capabilities and native model projection only.
3. **Common transaction state:** own callback-reentrancy exclusion, ambiguous acknowledgment
   and shared quarantine across normal save, rekey, conversion, backup and recovery. A
   native lock remains mandatory; admission flags are not serialization. Remove native
   transaction flags only once no writer can bypass the common owner.
4. **Remaining Android paths:** reconcile explicit conversion, exact snapshots and raw
   backup; remove unused recovery APIs after caller audit. Keep raw preservation distinct
   from authenticated recovery and unlock authority.

Required failure evidence: malformed/truncated journals; marker mismatch; missing live
journal; canceled/unknown/throwing metadata callbacks; preference-listener reentrancy;
stage/backup/promotion/cleanup/readback interruption; conflict and pending state; wrong key;
non-exportable AndroidKeyStore key; retry blocked after uncertainty; no false session/model
publication. Provider/device tests and commit-specific CI results are required alongside
common tests. Do not simply wrap native orchestration in another callback interface.

### Current chunk-1 validation

Source audit and documentation refresh only: **15 documentation tests**, shared boundary
checks and `git diff --check` passed. No new runtime tests, CI queries or Swift/Xcode builds
ran. Historical implementation follow-ups below retain their original scope/counts; this
audit supersedes their next-work statements where code has since landed. No current platform
certification is implied.

## Historical implementation follow-ups

## Chunk 2 progress — explicit Apple conversion

`VaultPasswordOperations.convertToContainer` now owns file read, password authentication,
strict document validation, settings/header preparation and container sealing. It commits
through the same `VaultPersistenceExecutor` instance as save/rekey, with expected-current
bytes and exact-source backup retention. Temporary plaintext/key/candidate buffers are wiped.
Already-container input is authenticated and document-validated before a no-write success;
its legacy settings are ignored. No automatic conversion was added to open or save.

`IosVaultPersistence` and the required persistence adapter forward the whole operation;
`PasswordVault.migrateToContainer` now only serializes and delegates. The Swift read/decrypt/
header/seal/commit workflow was deleted. No fallback implementation was added.

The existing JVM `VaultContainerConversion` phase port was reviewed but not substituted for
the stronger verified byte executor: JVM/Android contract convergence remains unfinished.
This is partial chunk 2, not completion of its platform-wide exit gate.

Validation for this slice: **359/359 common/JCA/JVM tests**, **942 Python checks OK
(2 skipped)**, all sandbox checks, shared boundaries and whitespace pass. Tests cover
legacy conversion and exact backup, wrong password, authenticated no-op with unusable
sidecars, pending-file shared quarantine, backup/promotion ambiguous acknowledgment,
expected-current conflict and malformed authenticated document rejection. Source guards
check native delegation/deletion; they do not certify the exported ABI. Initial Python
collection lacked PyYAML; rerun with the temporary audit dependency directory passed.
Logs: `/tmp/conversion-{domain,python,sandbox}.log` (ephemeral).
No Apple runtime/framework or Swift/Xcode build was run. The existing coordination failure
remains unresolved. Next: converge JVM and Android production transaction contracts and
obtain commit-specific native evidence; native model/session ownership remains chunk 3.

### Chunk 2 progress — JVM file open and snapshots

Core `PasswordVault` now delegates password-file opening, key-file opening and exact-file
snapshots to the same `VaultPasswordOperations` implementation used on Apple. Deleted its
native `openDocument` format/decrypt workflow and `deriveSessionKey` credential policy.
JVM retains native Entry projection and SecretKey construction; returned common key/output
handles and temporary raw key copies are destroyed after projection. Added a primitive-only
JCA capability adapter and registered it in the sandbox/JVM source list.

A common `VaultCredentialSettingsSource` permits legacy sidecar reads only after common
code selects a legacy file. The existing map-based Apple API delegates to this owner without
changing its call signature. This preserves missing-file precedence and permits portable
container opening even when sidecar IO throws, not just when settings contain invalid values.
The JVM settings port's absent-value defaults remain projected by its adapter; complete
credential/settings convergence is still part of the unfinished transaction cutover.

This slice does **not** move JVM mutations to the new persistence instance: create/rekey,
save, conversion, raw backup and authenticated recovery retain their existing common
phase/admission owners until the whole mutation contract is reconciled. No mutation path
uses the read facade's executor, and no independent write/quarantine fallback is introduced.
Android's DatabaseHelper live route remains outstanding.

Validation: **451/451 core/app sandbox-JVM tests**, **359/359 common/JCA/JVM tests**,
**942 Python checks OK (2 skipped)**, boundaries and whitespace pass. The core/app runner
compiles the production source/stub list; it is not real Android Keystore/device evidence.
New production-route coverage verifies container open/snapshot with throwing sidecars,
missing-file precedence, wrong-password failure, legacy sidecar IO failure, key open and
malformed authenticated document rejection. Existing PBKDF2 and Argon2 round trips and
recovery tests pass. Logs: `/tmp/jvm-common-open.log`, `/tmp/jvm-open-{domain,python}.log`.
No new Apple runtime/framework or Swift/Xcode build ran. Next is the coordinated JVM
mutation-owner cutover, including cancellation and pending-file visibility, then Android
live database adoption; this does not complete chunk 2.

### Chunk 2 progress — JVM credential mutations, save and recovery

Core `PasswordVault.create/changePassword/save` now call the same common operation owner
as Apple; `restoreBackup(key)` uses its verified persistence executor. Deleted native
CredentialTransaction, CredentialSettings, provisioning and writeEncrypted orchestration.
Deleted the now-unused common PasswordVaultTransaction phase API and its eight retired
unit tests; active operation/production tests exercise the replacement byte-level contract.
Conversion's typed exception now belongs to its own owner rather than the deleted API.

`VaultPersistenceExecutor` can share a `VaultMutationAdmission` with the remaining raw-copy
and cancellable-conversion owners. Any of those owners' quarantines block the others;
only authenticated, readback-verified recovery clears admission. JVM rekey defers legacy
sidecar reads using common `rekeyFromSettings`, while keeping Apple's map bridge signature.
The existing JVM result contract still projects common recovery/conflict errors to rejected
IO results, and exposes the authoritative `recoveryRequired` flag; conversion retains its
existing RecoveryRequired result. No false-success fallback or automatic rollback was added.

Added pending-state capability to the JVM byte-store port and its common bridge. Raw copy
and conversion also check pending state in their common owners, preventing a bypass through
those remaining paths. Desktop NioAtomicFileStore now reports interrupted `.new-*` files,
preserves them on construction/write failure instead of silently sweeping them, and removes
them only on explicit delete. Pending artifacts block ordinary writes; this change does not
add a UI for resolving those artifacts or authorize unauthenticated staged-file promotion.

Validation: **453/453 core/app sandbox-JVM tests**, **351/351 common/JCA/JVM tests**,
**6/6 actual NIO storage tests**, **942 Python checks OK (2 skipped)**, boundaries and
whitespace pass. The common count decreased from 359 because eight tests for the deleted
phase owner were removed, not skipped. Production regression tests cover pending-file
create/save/rekey/copy/recovery gates, shared quarantine, wrong-key recovery rejection,
verified recovery reopening admission, wrong-key save rejection and expected-current conflict.
NIO tests execute real filesystem IO and confirm restart preserves staged bytes; they do
not certify all desktop packaging/UI behavior. Core/app tests still use the sandbox stub
source set, not real Android Keystore/device providers. Logs: `/tmp/jvm-mutation-tests.log`,
`/tmp/mutation-domain-final.log`, `/tmp/mutation-nio.log`, `/tmp/mutation-python-final.log`.

Remaining chunk-2 work: reconcile cancellable JVM conversion with the verified operation
contract, complete Android live DatabaseHelper/Keystore adoption and settings publication
capabilities, retire any now-unused recovery surfaces, and obtain platform-specific evidence.
Native model/session ownership remains chunk 3. No Apple framework/runtime or Swift/Xcode
build was initiated; the Cocoa 512 runtime gate remains unresolved.

## Active chunk 2 follow-up — cancellable JVM conversion converged

This supersedes the audit's next-slice instruction: JVM `migrateToContainer` now delegates
whole conversion to `VaultPasswordOperations.convertToContainerAdmitted`. Native Entry
projection, duplicate read/decrypt/header/seal and direct promotion preparation were deleted.
The separate `VaultContainerConversion` phase port/owner/exception and five retired port-only
tests were removed, along with sandbox registration. Apple's existing map-based conversion
entry point retains its signature and delegates to the same common implementation.

The verified executor now has an internal admitted-commit path. Common conversion checks
permission before reading; the executor checks again before backup and after verified
backup, before promotion. Cancellation retains exact rollback bytes, performs no promotion
and does not quarantine. Persistent side effects are never declared undone by cancellation.
The executor authenticates the exact candidate and current bytes, compares expected-current
before backup and rechecks after backup, then verifies promotion. Pending state is checked
before conversion and again before promotion. Uncertain backup/promotion still shares
quarantine with all other operations. Legacy settings are loaded only for legacy files;
already-container input is authenticated/document-validated before no-write success.

Validation: **453/453 core/app sandbox-JVM tests**, **347/347 common/JCA/JVM tests**,
**942 Python checks OK (2 skipped)**, shared boundaries and whitespace pass. Common count
changed from 351 by deleting five retired port tests and adding one parameterized real-crypto
operation test. Tests cover all three cancellation boundaries, exact backup retention,
no-read initial cancellation, zeroed owned read buffers, successful retry after cancellation,
conflict after backup, pending state appearing before promotion, plus existing wrong-password,
no-op, malformed document and backup/promotion failure coverage. Source guards enforce
production delegation and deletion; they are not native ABI evidence. Logs:
`/tmp/conversion-cutover-jvm.log`, `/tmp/conversion-cutover-domain-final.log`,
`/tmp/conversion-cutover-python.log` (ephemeral).

**Next implementation slice:** Android's real DatabaseHelper/EntryPersistence route, including
non-exportable Keystore capability support and metadata/journal publication/recovery. Do not
route device keys through `SecretKey.encoded` or infer Android adoption from JVM tests.
Retire unused overlapping recovery APIs after caller audit. Chunk 2 remains incomplete.
No new Apple framework/runtime or Swift/Xcode build ran; Cocoa 512 remains unresolved.

### Active chunk 2 follow-up — Android live read with opaque keys

`DatabaseHelper.readVault` now delegates its file-open transaction to
`VaultOpenExecutor.openWithKey`. DatabaseFileLock and existing journal recovery still surround
the call. Deleted native read/decrypt format routing, replacement-character UTF-8 decoding
and plaintext lifetime handling; common now selects legacy/container, validates the header,
splits nonce/ciphertext/AAD, authenticates, strictly decodes UTF-8 and validates the document.
Native Entry projection occurs only after common success.

The new `VaultKeyDecryption` capability retains an opaque platform key handle. Common code
never requests raw key bytes; legacy/device-only opening never even queries portable key size.
The JVM adapter executes AES-GCM on the existing SecretKey. For a portable container only,
it reports exportable key size (or -1 for non-exportable), preserving descriptor/key-layout
validation. `VaultPasswordOperations` uses this same common framing/authentication helper for
its byte-key read/snapshot routes; this is not a second parser or fallback engine.

Validation: **453/453 core/app sandbox-JVM**, **349/349 common/JCA/JVM**,
**943 Python checks OK (2 skipped)**, boundaries and whitespace pass. Two added common tests
exercise opaque-key routing, missing/missing-key precedence, no raw-key size query, ownership
and buffer wiping, invalid UTF-8, IO failure, portable key-layout mismatch and unsupported
header rejection without fallback. Added AndroidVaultReadDeviceTest uses a disposable files
directory and real non-exportable AndroidKeyStore key to exercise DatabaseHelper and AtomicFile;
its source exists but **was not compiled or executed** here. Sandbox AtomicFile intentionally
throws: these local results are type/wiring and common/JCA evidence, not Android provider IO.
Logs: `/tmp/android-read-{jvm,domain,python}.log` (ephemeral).

Next: common ownership of Android live save/create/rekey/journal/metadata publication and
recovery decisions, preserving all security modes and non-exportable key handles. Android
conversion/snapshot and provider evidence remain to audit/cut over; chunk 2 is still partial.
No new Apple framework/runtime, Android device or Swift/Xcode build was initiated.

## Current chunk 2 follow-up — Android normal save

Android `saveVault` retains DatabaseFileLock and existing journal recovery, then delegates
normal save through `writeEntries` to `VaultPersistenceExecutor.saveWithKey`. Deleted the
native normal-save header selection, candidate assembly/authentication and promotion workflow.
The redundant pre-save native entry load is removed; the common save authenticates current
bytes itself before preparation, avoiding an AtomicFile read before pending-state admission.
The no-key path retains missing versus missing-key classification.

The existing verified executor, not a second write engine, now accepts opaque decryption
capabilities internally. `VaultKeyEncryption` supplies provider-selected nonce/ciphertext
through a destroyable result, supporting AndroidKeyStore randomized encryption. Common owns
framing, current-format preservation, exact proposed-document authentication, expected-current
comparison, final pending/conflict checks and verified promotion. Raw device-key saves do
not query key size or export keys. `VaultPasswordOperations.save` delegates to the same owner
through a byte-key capability, deleting its duplicate preparation body. Apple bridge method
signatures remain unchanged; exported ABI/native execution still needs verification.

A long-lived Android save admission/executor is checked alongside the existing transaction
poison flag in journal-recovery admission. All gated operations (save, rekey/create,
conversion, backup and restore) therefore refuse to bypass an uncertain save. Backup now
also enters that recovery gate. Android store capabilities expose journal/AtomicFile staging
state before common save reads. The existing destructive wipe recreates the save admission
only after its deletion sequence; process restart also reconstructs in-memory ownership.
This does **not** finish common authenticated Android recovery or its journal/metadata owner;
the old poisoned/reentrant-metadata flags remain native until their workflow cutover.

Validation: **453/453 core/app sandbox-JVM**, **350/350 common/JCA/JVM**,
**944 Python checks OK (2 skipped)**, boundaries and whitespace pass. New parameterized
real-JCA tests cover opaque raw/container saves, exact-document mismatch rejection even when
the candidate authenticates, header/format retention, destroyed provider output buffers,
no portable-size query for raw keys, pending rejection and ambiguous-write quarantine/retry
blocking. Existing conflict/quarantine/recovery tests pass on the shared commit path.
Source guards check Android delegation/deletion and cross-writer gating, not native IO.
AndroidVaultReadDeviceTest now includes save/read with a non-exportable AndroidKeyStore key,
but remains **uncompiled/unexecuted** here. Logs: `/tmp/android-save-jvm-final.log`,
`/tmp/android-save-domain-final.log`, `/tmp/android-save-python-final.log` (ephemeral).

Next: common Android create/rekey, journal framing and metadata-publication/recovery owner,
including callback reentrancy and ambiguous acknowledgment; then remaining Android conversion,
snapshot/backup adoption and provider evidence. Chunk 2 is still incomplete. No Android device,
Apple framework/runtime or Swift/Xcode build was initiated; Cocoa 512 remains unresolved.

### Current branch implementation follow-up: journal recovery

Sub-slice 2.1 is implemented in `JournalRecoveryExecutor.kt` and wired from Android under
DatabaseFileLock. Common owns journal validation, marker/expected-ID checks, promote/discard,
exact promotion readback and verified cleanup; native sequencing was deleted. Android ports
only execute bounded reads, writes, deletes and committed-marker reads, and report `.new`
leftovers. This is not authenticated vault recovery or unlock authority. Native blocked flags
remain until transaction-state convergence. See migration status for test evidence and limits.
Next: sub-slice 2.2, common create/rekey and metadata transaction ownership; chunk 2 remains
incomplete and provider/runtime gates remain open.

Metadata publication now lives in the common `JournalTransactionExecutor`, wired from
Android and sharing normal-save admission; native poisoned/reentrant-callback flags and
publication sequencing are deleted. Sub-slice 2.2 is still partial: initial/read/authenticate,
backup and candidate creation/no-downgrade decisions remain in Android. Next move those
into existing common opaque-key operation owners; do not mistake candidate publication
for complete create/rekey ownership. See migration status for evidence and failure semantics.

Create/rekey preparation is now wired to `VaultPersistenceExecutor.changeKeyWithJournal`:
common owns authenticated document loading, initialization conflicts, descriptor/key-size and
no-downgrade checks, sealing/exact verification, verified backup and pre-publication conflicts.
The native encryptedEntries helper and entry round-trip preparation were deleted from this
path. Metadata publication continues through the shared journal owner/admission. Android
retains primitive IO/key/preferences adapters, initial Entry serialization, lock and result
mapping. See migration status for 53 focused tests and platform-evidence limitations. Next
bounded slice: audit/cut over remaining conversion, snapshot, raw backup/restore and reset
paths; chunk 2 cannot close before device/provider and recovery-interleaving evidence.

Android full-copy snapshot now delegates to the existing common snapshot owner through an
opaque key, including full plaintext-document validation. Unused native backupDatabase and
restoreDatabaseBackup APIs were deleted after repository production-caller audit. Broad
sandbox fixtures were updated for the deleted native flags and all sandbox checks pass.
Next bounded implementation target is Android explicit conversion; reset remains an audit
item and device/provider verification still blocks chunk-2 completion.

Android explicit conversion now uses the existing common cancellable conversion owner with
opaque session-key corroboration and shared persistence quarantine. Native conversion crypto,
backup and promotion sequencing is deleted. Password-mode eligibility is supplied by the host
and enforced by common. Next: destructive reset/gate-bypass audit and provider/restart evidence;
chunk 2 remains open. See migration status for current 54/453/946 test counts and limitations.

Reset now uses the common verified destructive executor: quarantine before callbacks, checked
shortcut revocation, deletion including sidecars, pending-backup acknowledgment and final
absence verification before new owners. Reentrant reset and reset during metadata publication
are blocked. portableRecoveryKey is recovery-gated and initialization uses pending-aware common
admission. Implementation coverage is not provider evidence: chunk 2 remains open for Android
AtomicFile/KeyStore, metadata-listener/restart/reset device tests and commit-specific CI results.
Next slice should add executable platform evidence and close remaining transaction interleaving
findings before proceeding to authoritative model/session ownership (chunk 3).

Platform-evidence follow-up: added isolated AndroidKeyStore/AtomicFile transaction recovery
and reset-sidecar instrumentation; wired it and the previously unselected read/save provider
test into the existing manual Android API 28/36 device job and required XML results manifest.
All 32 instrumentation files pass stub type-check, not a Gradle/device build. Final reset
guards also pass all broader sandbox checks. Actual device execution, killed-process restart,
real preference-listener interleavings and Apple coordination evidence remain open gates.

Added a production DatabaseHelper/SharedPreferences main-thread listener regression to the
required Android results manifest. It type-checks but has not run on-device. Expanded common
regression (all common tests plus JCA persistence/backup concurrency) now passes 363/363 on
JVM. Actual selected Android device-job execution and killed-process restart evidence remain
next release gates; source/type-check results do not close them or resolve Apple Cocoa 512.

Audit follow-up: journal-backed rekey backup uncertainty now reuses checked persistence IO
and quarantines shared admission, consistent with other commits. 364 expanded common/JCA
regressions pass. Implementation c80d2a4 was published, but Android workflow dispatch returned
403 (Actions integration permission), and no run is recorded. Device gates remain blocked;
do not begin claiming platform completion from these local results.

Post-backup journal rekey now checks pending state before live reread and before publication,
preventing AtomicFile reads from silently removing staging evidence. Common live/backup pending
regressions pass, and a required real-sidecar instrumentation case type-checks. Counts remain
364 common/JCA, 453 JVM, 947 Python (2 skipped); no new platform runtime certification.

Journal-specific sidecars now block before AtomicFile reads as well as before/after journal
staging verification, preventing incidental normalization of interrupted evidence. Common
regressions pass (365 expanded common/JCA); required Android `.new`/`.bak` preservation case
stub-compiles. This intentionally blocks uncertain journals rather than inventing automatic
repair. Actual device and restart evidence is still required before chunk 2 closes.
