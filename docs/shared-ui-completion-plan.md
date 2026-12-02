# Shared UI completion — active plan

Reviewed base: `e096d120fc8461d34871005f00b1a0e1342f5034`.
Branch: `arena/f7c1d1e2-offlineotp`. Review date: 2026-11-20.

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
| 2 — Finish vault engine | Extend/reconcile `VaultPasswordOperations`, `VaultContainerConversion`, `PasswordVaultTransaction` and verified persistence. Replace `PasswordVault.swift:migrateToContainer`; converge `core/.../Utilities/PasswordVault.kt` and Android `DatabaseHelper`/`EntryPersistence` live routes | Real Android Keystore and password modes, JVM and Apple use the required safety contract; conversion interruption, conflicts, pending files, authenticated rollback, readback/publication failure and quarantine tested. Delete residual preparation/promotion policy, not capability IO |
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
- `ios/Sources/OfflineOTPKit/PasswordVault.swift` now delegates those operations to
  `persistence`; it still projects native entries and serializes documents. Its
  `migrateToContainer` still opens, reads, constructs settings/header, decrypts, seals and
  commits in Swift. This is the first bounded implementation target for chunk 2.
- `core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordVault.kt` still uses
  `PasswordVaultTransaction` and its phase port. Sharing a phase policy is not convergence
  with the full byte-operation contract.
- `app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/DatabaseHelper.kt` still exposes
  `readVault`, `saveVault` and `changeVaultEncryptionWithContainer`; the real Android route
  needs explicit adoption/evidence, not inference from Apple or desktop tests.
- `ios/App/Sources/VaultStore.swift` still owns unlock adoption, session setup, lock,
  biometric flow and model operations. Shared leaf policies do not make it a capability-only host.
- The older checklist's M1/S1, B1/B2, H1, P1 and D1 rows supply further caller/deletion
  anchors for chunks 3–7. Its V1–V3 starting rows must be read with their implementation
  follow-ups: create/rekey/save/open/snapshot orchestration already moved on Apple.

## Evidence and outstanding blockers

Historical handoff: 358 common/JCA/JVM tests passed; 941 Python checks OK (2 skipped).
Those counts are not runs against this documentation refresh. The unambiguous common
`unsupportedVersion` projections replaced both problematic Swift `.version` lookups;
framework export and application compilation still require revision-specific evidence.

The user-supplied prior simulator execution ran 350 tests, with two Foundation coordination
failures before any accessor (Cocoa 512). Direct directory, canonical directory and file
probes failed even under simulator home. Neither relocation nor canonicalization is a
proven remedy. Exception containment was not reached. This remains an open runtime gate,
not permission to skip tests or use uncoordinated IO. The sanitized coordination-service
artifact was not obtained in the preceding investigation; cause remains unestablished.

Do not initiate Swift/Xcode builds under the standing instruction. Kotlin/Native SDK and
simulator verification is allowed where available. Constraints do not waive Apple release
evidence. Record exact commit, command, platform, outcome and artifact for future checks.

## Chunk 1 acceptance

- [x] Review current base and distinguish merged implementation from remaining work.
- [x] Name production owners, deletion targets and security/failure gates.
- [x] Include Android live routes, JVM convergence and all UI action families.
- [x] Select explicit conversion as the next bounded implementation task.
- [x] Preserve unresolved native evidence and no-Swift-build constraint.
- [ ] Full shared UI completion — not claimed.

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
