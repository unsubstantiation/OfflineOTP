# Shared UI completion — active plan

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Reviewed base: `92de92ad849b5a392f0ce2375b034ba832d42b3d`.
Branch: `arena/6da044f0-offlineotp`. Review date: 2026-12-02.

This plan supersedes earlier starting-state plans. The
[migration status](shared-ui-migration-status.md) and
[older ownership checklist](shared-ui-completion-checklist.md) retain historical evidence.
This is a source-backed ownership review, not fresh runtime or release certification.

## Rebase review — 2026-12-02, base `f8f2dbac` (PR #197 merged)

The merged base already carries the desktop selection ownership work: the vault keeps no filter,
the presenter owns the selection, the projection refreshes by invalidation, and card decisions
(copy, password edit, move affordances) are frame values. The chunks below are therefore about the
owners that survive on this base, audited by source:

| Chunk | Owner still standing on this base | First slice state |
| --- | --- | --- |
| 5a — Hardware OATH naming/admission | JVM `Utilities/HardwareOathRenamePolicy` plus a second copy inside `HardwareOathClient.names(entry)`, while Apple already used shared `OathRenamePolicy`/`OathCopyPolicy` | **Done in this branch**: JVM copies deleted, golden vectors now pin the shared rule |
| 3a — Authoritative state and session | `DesktopVaultState` still holds the `EntryList`, hands out entry references through `snapshot()`, and keeps `load`/`tickTokens`/`updateKey` as native hooks | **Done in this branch** (plus a re-key slice: publishing new credentials now invalidates wrapper records through `KeyValueSettings.vaultKeyReplaced()`, so the desktop stops offering a hardware shortcut that holds the previous key); owner moved to `:ui-model` `VaultSessionState`; `snapshot()` deleted behind borrow-only reads |
| 6a — Android presentation ownership | `AndroidVaultController` builds `VaultProjection(entries, presentation)` per call and keeps its own selection in settings instead of a session-scoped presenter | **Three slices done** (plus a clipboard slice: the phone's copies now go through the desktop's `:core` `ExpiringClipboard` lease instead of surviving on the clipboard indefinitely), one projection per session, concealment *and* the auxiliary line moved into the shared frame, the selection-to-filter mapping is `VaultFilter.of`, and the `details_visible` rule itself is the frame's (`concealed(entry) \|\| !entry.areDetailsVisible()`), so the desktop hosts conceal what the phone hides without passing a policy; the async-search question is settled (shared `search`/`publishSearch` rules, host-owned executor, pinned by a JVM concurrency test and 7 guards); Android command routing remains open |
| 5b — Hardware workflow state machines | Desktop `DesktopHardwareUnlock`/`Enrollment`/`Removal`/`Copy`/`Oath` and the Android activity each drive their own busy/result/reconnect transitions | **Two slices done**: the duplicated `Attempt`/`Work`/`Input` handoff is shared in `domain/OperationHandoff` and now used by desktop *and* both Android hardware screens; the Android discovery's claim/emit latch is audited as a host latch rather than a handoff duplicate (it owns no secret) and its timeout and supersede end-states are now driven by sandbox checks; a canceled hardware mutation now leaves the same warning on desktop as on Android (OATH rename/delete/counter and seed export; enrollment and removal stay silent by design, as tabulated in the status doc), while the display rule for a listed OATH code is now the key's own validity window on both JVM hosts (the desktop form used to hide every code but the row it had just recalculated), and the busy envelope is now audited host by host: a hardware unlock waiting for a key can be abandoned on every host (the desktop ignored the dismissal and had no cancel at all), and the desktop adapter now drops a canceled attempt's result instead of adopting a recovered key, while the desktop enrollment form stays non-cancellable by design and the Apple readers remain open, while the OATH calculation leaf (`OathOperationPolicy.permitsCalculation`) now admits on both JVM hosts instead of only in Swift; the non-hardware desktop operations also use the shared handoff, and its one-input/one-result/one-wipe rules are pinned under real thread contention |
| 4a — Backup/restore/auto-backup | Audited: all three hosts already run `RestoreWorkflow`/`VaultRestoreMerge` and adapters over `AutomaticBackupSession`/`AutomaticBackupWorker`/`PendingBackupOwner`. The one split — the app spelling the automatic-backup name by hand while retention validated it — is closed (`BackupRetention.automaticName`) | Audited and wired; the Apple `OfflineOTPKit` Swift `BackupFileNames`/`VaultRestoreMerge` copies are a chunk-7a deletion |
| 7a — Remaining Swift | Inventoried in [the Swift kit inventory](ios-swift-kit-inventory.md): 25 files are ports, vocabulary and byte-format oracles, not a second engine — `VaultCrypto` forwards to Kotlin's `IosVaultCrypto` and the models are projections from the shared document boundary | One dead file deleted (`KdfParameters.swift`); the live Swift-owned rules (backup naming/wording, thumbnail matching) and the oracles need an Apple build to retire |
| 2 / 7b — Evidence gates | Android transaction/provider/reset suites, Apple runtime, hardware and interruption evidence | Blocked: no device or Apple runtime here; never waived. One addition that is drift protection, not evidence: `test_ios_kotlin_bridge_contract.py` pins every Swift crypto-provider and policy call against its Kotlin declaration, because no gate here compiles the Apple boundary |

## Complete means

Common Kotlin owns authoritative models, session lifetime, durable mutations and workflows.
Shared Compose renders common state and dispatches common actions on every production platform.
Hosts execute capabilities, not alternative business workflows. Delete superseded implementations
directly: no temporary replacement engines, fallback coordinators or migration scaffolding.
The sole intended final Swift exception is the minimal official YubiKit SDK bridge.
Supported legacy formats and explicit conversion remain product functionality.

Each implementation chunk requires **common ownership → production wiring → superseded-code
 deletion → failure/interleaving tests → platform evidence**. A policy leaf or source guard alone
is not end-to-end ownership. Locks must serialize entire operations; admission tickets are not locks.

## Chunks and exit gates

| Chunk | Remaining deliverable | Exit gate |
| --- | --- | --- |
| 1 — Current ownership audit (this change) | Reconcile merged work, residual owners, deletion targets and evidence gaps on this base | Current source anchors and bounded next implementation; no repeated transaction migration |
| 2 — Close transaction/recovery verification | Execute Android transaction, provider, listener, sidecar and reset suites; fix findings and establish restart behavior. Resolve Apple coordination failure | Commit-specific API 28/Fdroid and API 36/Play results; password/non-exportable keys, interrupted IO, ambiguous metadata, callback reentry and authenticated adoption. Fresh-owner reconstruction is not killed-process evidence |
| 3 — Authoritative model, mutation and session | Move desktop, Android and Apple mutation/adoption/session workflows to common owners using existing SessionAuthority and EntryCommitExecutor | Persist-before-publish; failed writes do not mutate live state; lock/rekey/background/close reject delayed results; counters, PINs, tags, metadata/order and imports preserved. Delete native mutation/revision/adoption and key-lifetime workflow decisions |
| 4 — Backup/import/restore workflows (the preferences interchange now refuses a platform it has no catalog for, so an "ios" document cannot silently import nothing) | Finish common route/preview/consent/merge/replace/export and automatic-backup runtime/session decisions | Explicit formats never fall back; plain/current/legacy/pre063/container/LinSCP parity; malformed input, duplicate handling, grant loss, stale workers, cancellation and pending markers covered. Exact vault copy remains distinct from password export |
| 5 — Hardware workflows | Common enrollment/unlock/OATH state machines; SDK/transport-only platform capabilities (the account label a key's own strings feed into is now one `ui-model` rule — join, character set, bound, host-supplied fallback — used by both JVM hosts, with the copy-candidate shape built from it so a listed account and a copy candidate cannot be named two different ways, an empty copy picker refused on both hosts instead of opening a dead dialog, one shared "require touch" default for a copied seed so the phone no longer opts in to the weaker case, and the account-name rule now covering every JVM list that shows an outside-supplied name (the import preview no longer deletes characters and the export pickers no longer skip them), and the Apple inline copies recorded in the inventory rather than fixed without a build) | Wrong PIN, disconnect, timeout, cancel, duplicate callbacks and lock/rekey interleavings; real hardware evidence. Delete native retry/adoption/coordinator logic except minimal official SDK bridge |
| 6 — Presentation and lifecycle (the Android hardware page's command keys are now a shared `ui-model` vocabulary with a tested round-trip and staleness rule, so a rendered row and the tap it dispatches cannot disagree) | Map every dispatched host command to common actions/state/effects; share navigation, validation and lifecycle transitions | No unclassified handler or duplicate view-model decision. Picker/camera/clipboard/window capabilities only; literal action ledger and reachability tests |
| 7 — Final deletion and release gates | Remove retired bridges/models/packages and enforce final architecture boundaries | Commit-specific Android/JVM/desktop/Apple/provider/hardware evidence and interruption matrix; no fallback workflow; unresolved failures block completion |

Verification accompanies every implementation chunk, not only chunk 7. Chunk 2 remains open;
independent chunk-3 implementation can proceed while its platform runs are blocked, but cannot
be used to silently waive those gates or claim release readiness.

## Current production ownership (source review)

- `shared-domain/.../VaultPersistenceExecutor.kt` owns verified persistence, opaque-key normal
  save and Android journal-backed create/rekey preparation. `changeKeyWithJournal` owns
  authenticated document loading, initialize conflicts, descriptor/key sizes, no-downgrade,
  exact candidate verification, checked backup and late conflict/pending checks.
- `shared-domain/.../JournalRecoveryExecutor.kt` owns journal framing, marker/expected-ID policy,
  promotion/discard/readback/cleanup and metadata publication. Pending journal sidecars block
  before AtomicFile reads can normalize evidence. Publication shares normal-save quarantine.
- `shared-domain/.../VaultResetExecutor.kt` owns destructive reset ordering and verification,
  retaining old-owner quarantine. Shortcut revocation and pending-backup cleanup require
  acknowledgment. Android still supplies locks, provider/preferences/file operations and result
  mapping; reset during metadata publication and nested reset are excluded.
- `app/.../Utilities/DatabaseHelper.kt` delegates these paths, plus full-copy snapshot to
  VaultSnapshotExecutor and explicit conversion to VaultPasswordOperations.convertWithSessionKey.
  Native conversion/preparation/publication sequencing and unused raw backup/restore APIs were
  deleted. Do not build another persistence, conversion or journal engine.
- `core/.../Utilities/PasswordVault.kt` and Apple password-vault adapters already delegate
  create/rekey/save/open/snapshot/explicit conversion to common operations. Public JVM capabilities
  have a separately compiled consumer check without friend paths.
- `desktop/.../control/DesktopVaultState.kt` remains a native model/session owner: key replacement,
  live EntryList adoption, mutable counter/PIN/tag/thumbnail updates with rollback, deletion and
  projection. Common SessionAuthority does not make this capability-only. This is a chunk-3 target.
- `ios/App/Sources/VaultStore.swift` still owns unlock/session/model adoption and invokes
  EntryCommitExecutor for commits. That shared admission/execution leaf does not transfer the
  surrounding model/session ownership. Delete native owners as common production paths replace them;
  do not create new Swift implementations.
- Android controllers and core native Entry projection/session adapters still need the same
  model/session/action audit. Shared Compose presentation does not establish authoritative state.

## Next bounded implementation: chunk 3, persist-before-publish mutations

1. Trace desktop delete/counter/PIN/tag/thumbnail callers and current persist callbacks. Record
   borrowed/owned entry semantics, revision changes and session serialization before editing.
2. Extend the existing common mutation/commit owner around authoritative common documents/models,
   not a second generic callback coordinator. Stage detached proposals; persist the exact proposed
   document; recheck generation/revision; only then publish models and destroy displaced secrets.
3. Wire a bounded production action family first, starting with deletion and its adoption boundary.
   Remove its native sequencing in that slice. Keep native Entry conversion only as a projection
   capability until common models are authoritative; never call partial native ownership complete.
4. Test failed/throwing writes, callback reentry, lock/rekey/replace during commit, stale IDs,
   duplicate replay, revision exhaustion and disposal. Failed persistence leaves live entries and
   secrets untouched; stale successful disk writes do not authorize adoption into another session.
5. Expand to counter/PIN/tags/thumbnail, then add/replace/import/model load and session/key lifetime,
   with production wiring and deletion in each slice. Do not keep rollback-based native workflows
   as a permanent alternative.

## Evidence and blockers

Historical evidence for the preceding implementation: 365 common/JCA JVM tests, 453 core/app JVM
tests plus a separate-module API consumer, 947 Python checks OK (2 skipped), 32 instrumentation
files stub-type-check. Those are not fresh results on this base. Instrumentation sources and the
required results manifest cover provider keys, listener reentry, journal recovery and sidecars.

The previous Android manual workflow dispatch failed with HTTP 403 (integration Actions access).
No successful new device run is established by this source review. Run Android build on the
current branch with backup-only=false after publishing and resolving permission. Do not infer
provider success from stubs, or process restart from fresh objects in the same process.

Apple Foundation coordination Cocoa 512 remains an unresolved historical blocker, not a verified
fix. Kotlin/Native SDK/simulator checks are allowed; do not initiate Swift/Xcode builds. This
constraint does not waive ABI/runtime/release evidence. No Swift code is needed for this audit.
Record actual commit, command, platform, result and artifact for every gate.

## Chunk 1 acceptance

- [x] Identify the reviewed base and distinguish implemented transactions from unverified behavior.
- [x] Name remaining model/session/workflow owners and final deletion requirements.
- [x] Order chunks with failure/interleaving/platform exit gates.
- [x] Select a bounded next model-mutation slice without repeating merged crypto/IO work.
- [ ] Chunk 2 platform/recovery certification — still open.
- [ ] Full shared UI completion — not claimed.

### Chunk 3 first implementation slice

Desktop deletion now stages validated common model documents through EntryCommitExecutor,
persists detached projections and adopts only a current successful result. Native deletion
proposal sequencing is removed; nested/stale commits are rejected. Production tests cover
lock/rekey/replacement/content changes during persistence. 366 common/JCA and 465 desktop
checks pass (2 desktop skips), plus 947 Python (2 skips). Native EntryList, other rollback
mutations and externally mutable Entry references remain explicit authoritative-state gaps.
Next: common counter/PIN/tag/thumbnail proposals and model/revision ownership. Chunk 2's
unexecuted provider/device/Apple gates are unchanged; no release completion is claimed.

Chunk 3 also moved explicit counter/tags/thumbnail edits onto validated detached proposals
with persisted readback; superseded rollback sequences were deleted. 367 common/JCA, 467
desktop (2 skips), 3 Compose headless and 947 Python checks pass. Next: advance-counter and
mOTP PIN proposals, then common model/list/session ownership so native EntryList and held
mutable Entry references disappear. Still no runtime or release certification; chunk 2 open.

Chunk 3 now also covers the shared HOTP advance ceiling and detached mOTP PIN submission;
core EntryUsage delegates to the shared CounterAdvance rule. 369 common/JCA, 469 desktop
(2 skips) and 947 Python checks pass. Remaining: replace the Compose PIN dialog's
DesktopEntryTransaction coordinator, native EntryList/held Entry references and session
ownership. Chunk 2 runtime gates stay open; no release certification is implied.

Chunk 3 also moved add/replace/reorder/reveal to common document commits (370 common/JCA,
470 desktop with 2 skips). Remaining native desktop paths: batch import stamping, copyToken
usage stamping, the Compose DesktopEntryTransaction coordinator, and EntryList/session
ownership. Chunk 2 runtime gates remain open; no release evidence is claimed.

Chunk 3 now also stages clipboard usage stamping in common (371 common/JCA, 471 desktop with
2 skips). Remaining native desktop paths are batch import stamping, the Compose background
DesktopEntryTransaction coordinator, and EntryList/session ownership. Chunk 2 gates remain
open; no release evidence is claimed.

Chunk 3 now also stages batch import (validation, dedup, ceiling, stamping) as one common
document commit with accepted-index adoption (372 common/JCA, 471 desktop with 2 skips).
Every former desktop rollback mutation is now proposal-based. Remaining chunk-3 work is the
Compose DesktopEntryTransaction coordinator and EntryList/session ownership. Chunk 2 gates
remain open; no release evidence is claimed.

Chunk 3 session slice: desktop lock/rekey truth now lives in the shared SessionAuthority
(472 desktop tests passed, 2 skipped). Remaining: the Compose DesktopEntryTransaction
coordinator, mutable EntryList/held Entry references and native unlock workflows. Chunk 2
gates remain open; no release evidence is claimed.

Chunk 3 hardened the desktop list boundary: snapshot() is now a defensive copy, so callers
cannot reorder or resize the live vault through it (473 desktop tests passed, 2 skipped).
Remaining: the Compose DesktopEntryTransaction coordinator, native unlock workflows and
shared list/session model. Chunk 2 gates remain open; no release evidence is claimed.

Chunk 3 landed the Compose coordinator migration: proposal validation and publication
admission are common, with DesktopEntryTransaction reduced to native scheduling and
fail-closed locking (373 common/JCA, 473 desktop with 2 skips). Remaining: authoritative
EntryList/Entry model ownership (restore/load/backup paths) and native unlock workflows.
Chunk 2 gates remain open; no release evidence is claimed.

Chunk 3 also removed the QR/migration import rollback path: accepted batches publish through
the common import proposal, so a failed write leaves the vault untouched (473 desktop tests
passed, 2 skipped). Remaining: whole-vault restore installation, native unlock workflows and
EntryList/Entry model ownership. Chunk 2 gates remain open.

Chunk 3 now installs restored vaults through a validated common whole-document commit with
admission (374 common/JCA, 474 desktop with 2 skips). Remaining: native unlock workflows and
EntryList/Entry model ownership. Chunk 2 gates remain open.

Chunk 3 removed the last public handle on the mutable vault list: callers use the state's
shared projection and a hasIssuer query (474 desktop tests passed, 2 skipped). Remaining:
native unlock workflows and the private Entry/EntryList model ownership. Chunk 2 gates remain
open.

Chunk 3 fixed the two-filter-owner drift: the Compose presenter re-applies its selection every
frame, so mutations cannot leave stale rows (369 ui-model tests, 474 desktop with 2 skips).
Remaining: migrate desktop selection tests off the state's legacy filter APIs, then native
unlock workflows and EntryList/Entry model ownership. Chunk 2 gates remain open.

Chunk 3 finished the selection boundary: the desktop vault stores no filter and exposes no
filter API, the presenter is the only owner, and the desktop tests drive a real presenter
(474 desktop, 369 ui-model). The dead `installRestored` whole-list API is gone too. Remaining
in chunk 3: native unlock workflows and EntryList/Entry model ownership. Chunk 2 gates remain
open.

Chunk 6 moved the host's per-card decisions onto the shared frame: copy and password-edit rules
live in VaultCards, move affordances in VaultProjection, and the Compose host renders
presenter.frame(now) without rebuilding cards (371 ui-model, 474 desktop). Remaining: the host's
remaining presentation state and the action ledger audit. Chunk 2 gates remain open.

Chunk 6 corrected the refresh path: the vault invalidates and the projection re-applies its last
selection once, so mutations refresh rows and idle frames do no filter work (371 ui-model, 474
desktop, 947 Python). Remaining chunk 6 work: the host's remaining presentation state and the action
ledger. Chunk 2 gates remain open.

Chunk 6 removed the host's redundant re-application of an unchanged filter: mutation callbacks ask
for a re-render, and only real selection changes call applyFilter (371 ui-model, 474 desktop, 947
Python). Remaining chunk 6 work: the host's remaining presentation state and the action ledger.
Chunk 2 gates remain open.
