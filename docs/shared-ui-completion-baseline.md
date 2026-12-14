# Shared UI completion baseline — chunk 1

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

> Historical audit of `a7ed3455`, not the current ownership checklist. Use the
> [refreshed completion checklist](shared-ui-completion-checklist.md) for the reviewed
> `150d72fb` production chains, completed deletions and next acceptance gates.

Audited base: `a7ed3455dc6339ce12410529dd8f320560b1f327`, branch
`arena/49da2527-offlineotp`. Audit date: 2026-11-20 (session date).
This is a source/caller audit and CI metadata snapshot, **not platform execution evidence**.
No app behavior was changed and no Swift/Xcode builds were initiated.

## Verdict

Chunk 1 establishes the remaining cutover checklist below. The codebase is **not yet
complete**. Common Compose rendering, codecs and several workflow owners exist, but
production vault/session decisions still differ across Apple, Android and desktop.
A `:core` JVM implementation shared by Android/desktop is not automatically a
`commonMain` owner callable on Apple. A common policy called by native orchestration
is not the same as a common end-to-end owner.

Do not use historical test totals as a current release pass. In particular:
- The supplied 307-test Apple log had 2 coordination failures even with fixtures inside
  simulator home. Fixture placement did not fix Cocoa 512.
- The two newest inspected Kotlin/Native jobs never acquired a runner.
- No current Android device/provider or Apple bridge-execution pass was established here.

## 1. Production owner → caller → deletion checklist

Paths below are repository-relative. Method names identify the reviewed boundaries;
line numbers are intentionally omitted because these files are actively changing.

| Workflow | Existing common ownership | Actual production callers / remaining native decisions | Required cutover / deletion |
|---|---|---|---|
| Apple create/open/rekey | `shared-domain/.../VaultOpenExecutor.kt`, `VaultPasswordCredentials.kt`, `PasswordVaultTransaction.kt` | `ios/App/Sources/VaultStore.swift` constructs **Swift** `ios/Sources/OfflineOTPKit/PasswordVault.swift` with shared adapters. Swift `create`, `open`, `openWithKey`, `changePassword`, `provisionCredentials`, `deriveSessionKey` still sequence credentials/storage | Adopt one common vault operation owner, then delete the corresponding Swift methods/credential staging. Keep only required capability/model conversion until native projections are removed; no fallback engine |
| Apple save/recovery/snapshot/conversion | `VaultPersistenceExecutor.kt` is used through `IosVaultPersistence`; common save/snapshot/conversion owners also exist | `SharedPersistenceAdapter.swift` delegates promotion to Kotlin, but Swift `PasswordVault.writeEncrypted`, `snapshot`, `migrateToContainer`, `decrypt` still build/choose/validate candidates | Reconcile common executors rather than adding another parallel engine; preserve expected-current conflict checks, pending-file checks, rollback authentication and quarantine already provided by `VaultPersistenceExecutor` |
| JVM password vault | Common open/credential/create/rekey/save/quarantine/conversion/copy/restore/snapshot owners | `core/.../Utilities/PasswordVault.kt` wires these owners; desktop `control/VaultController.kt` calls this engine | Retain primitive IO/crypto capability execution, remove remaining credential/settings policy and align recovery signaling; do not regress existing vectors |
| Android live database | `PersistenceWorkflow`, recovery/journal policies and common codecs | `app/.../Utilities/EntryPersistence.kt` calls `DatabaseHelper.readVault/saveVault`. `DatabaseHelper.changeVaultEncryptionWithContainer` owns native journal/promotion sequencing. This is a distinct production route from JVM PasswordVault | Move orchestration under the common vault owner while retaining Android Keystore/AtomicFile/preferences capabilities. Delete duplicate journal/workflow decisions only after production callers move |
| Entry publication | `EntryPublicationPolicy`, `EntryCommitAdmission`, `EntryCommitExecutor` | Apple `VaultStore.save/commit` use shared admission/execution; dictionaries, projection and revision publication remain native | Move full entry transaction/state ownership common. Preserve pre-write and post-write authority checks and do not claim tickets provide locks or undo completed IO |
| Entry mutations | `EntryMutationCodec`, typed portable models | Apple `VaultStore.add/remove/update/...`; desktop `DesktopVaultState.advanceCounter/submitPin/setCounter` retain list mutation/rollback orchestration | One common persist-before-publish owner for each operation; delete platform mutation/rollback logic, not platform capabilities |
| Session/key lifetime | `SessionAuthority`, unlock-attempt and inactivity policies | Apple `VaultStore` manages key/session orchestration; JVM `SessionContracts.SessionController` and desktop `DesktopVaultState` each adapt authority. Android EntryPersistence additionally uses key identity under MutationLock | Consolidate operation admission, generation/revision and secret lifetime; retain platform synchronization and Keystore/Keychain capabilities. Test lock/rekey/background during every delayed result |
| Settings/credential publication | `VerifiedSettingsStore`, Apple `IosPropertyListSettings` | `SharedPropertyListSettings.swift` uses `try?` in nonthrowing setters; Swift credential publication cannot observe those failures. JVM credential staging/publication remains in PasswordVault | Error-bearing verified settings capability and common whole-transaction publication decisions; eliminate swallowed failures and superseded staging implementations |
| Automatic backups | Common session/runtime/worker/writer/pending/trigger/completion owners | Apple `ComposeVaultHost` binds `IosSessionAutomaticBackup`; desktop `DesktopAutomaticBackup` binds `AutomaticBackupSession`; Android EntryPersistence/EncryptedBackupWorker bind `PendingBackupLauncher` | Audit residual native eligibility and persistence decisions; delete only superseded logic. Native timer/queue/grant/coordinator remain capabilities. Obtain provider evidence before completion |
| Hardware | Some common data/envelope/policy code; JVM `core` OATH/FIDO clients | Apple `HardwareNativeOperation`, `HardwareFidoReader`, `HardwareOathReader/Writer`; desktop `HardwareKeyManager` calls core HardwareOathClient/HardwareFidoClient; Android has its own SDK/activity/store wiring | Common enrollment/unlock/cancel/retry/admission owner. Keep minimal official SDK transport bridge only; no Swift timeout/workflow coordinator as the final architecture |
| Screen/navigation/lifecycle | Shared `ui-foundation` renderer/screens and `ui-contract` actions, common session policies | Apple `ComposeVaultHost`/`VaultStore`, Android activities/AndroidVaultController, desktop host/state still dispatch effects and lifecycle events | Inventory per action before deletion. Common owns navigation/error/recovery decisions; hosts retain permission/picker/window/lifecycle capabilities |

`shared-domain/...` above means
`shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/`.
`core/...` and `app/...` mean the respective `src/main/kotlin/com/fairuniversal/offlineotp/` roots.

## 2. Consequential gaps to close first

### B1 — Observable settings failures (high priority)

Evidence: `ios/App/Sources/SharedPropertyListSettings.swift` implements
`setString`, `setInteger`, `remove` using `try?`. Swift PasswordVault publishes
credential settings after promotion through a nonthrowing KeyValueSettings interface.
The Kotlin settings engine can reject/quarantine writes, but those errors are swallowed
at this bridge. This audit does not prove loss on a particular device; it proves that
the caller cannot distinguish publication failure through that interface.

Acceptance: inject a settings failure after candidate promotion; no false success/session
publication, preserved old rollback and new self-contained file, explicit recovery outcome,
no continued mutation on the same quarantined owner. Delete the error-swallowing surface
for transaction-critical publication; do not add a compatibility fallback.

### B2 — Android production path coverage (high priority)

Evidence: EntryPersistence's `save` invokes DatabaseHelper.saveVault, stages/rolls back
backup markers, and schedules backup after commit. DatabaseHelper still contains
PersistenceWorkflow-driven database writes and metadata-journal orchestration.

Acceptance: test **that route**, not just PasswordVault tests. Preserve MutationLock,
Keystore support, pending journal recovery, ambiguous commit handling and durable backup
markers. Kotlin JVM/desktop parity is not proof of Android production integration.

### B3 — Semantic convergence, not common-owner count

Apple already calls VaultPersistenceExecutor for expected-current conflict checking,
pending detection and authenticated rollback. JVM save uses VaultSaveExecutor and a
shared mutation admission; these are not identical contracts. Do not simply replace
the Apple adapter with the JVM path and lose stronger checks.

Acceptance: one documented transaction contract combining required conflict, pending,
verification, quarantine and recovery semantics, adopted by every caller. Preserve exact
formats and full-copy export behavior; fail closed on unknown algorithms/headers.

### B4 — Publication checks are not atomic mutation ownership

EntryCommitExecutor checks state before/after persistence and consumes a ticket. It does
not lock the host, own all entry models or revoke an already executing write. Desktop
still mutates some live models and restores fields on failed persistence.

Acceptance: serialize admission/persist/publication, reject stale results after lock/rekey,
retain a recoverable disk outcome on uncertain writes and avoid overwriting a newer revision.
Test cancellation both before side effects and after an effect has started.

## 3. Required behavior/failure acceptance matrix

Existing test files are starting coverage, not certification that every row is satisfied.
Common tests live under shared-domain `commonTest` unless otherwise stated.

| Gate | Existing evidence anchors | Required completion assertions |
|---|---|---|
| Create/open credentials | `VaultOpenExecutorTest`, `VaultPasswordCredentialsTest`, `PasswordVaultTransactionTest`; core `PasswordVaultTest` | Empty/invalid input, wrong key/password, unsupported KDF/header, strict UTF-8, no partial entries, no overwrite on create, all temporary buffers released |
| Save/rekey durability | `VaultSaveExecutorTest`, desktopTest `VaultPersistenceExecutorTest`, core `PasswordVaultTest` | Authenticate exact candidate, conflict/pending checks, verified rollback before rekey, destination readback, no premature settings/live publication, no automatic rollback on ambiguous acknowledgement |
| Quarantine/recovery | Save/transaction/byte-copy/conversion common tests; core PasswordVaultTest | Shared owner blocks subsequent effects, read does not clear quarantine, wrong-key/malformed rollback rejected before writes, reopened authenticated state recovers without destroying either copy |
| Snapshot/conversion | `VaultSnapshotExecutorTest`, `VaultContainerConversionTest`; core/desktop protocol contract tests | Exact full-copy bytes, no re-encryption or implicit conversion, cancellation boundaries, verified rollback/readback, no unsafe retry |
| Mutations/publication | `EntryPublicationPolicyTest`, `EntryCommitAdmissionTest`; desktop `DesktopVaultStateTest`, `DesktopEntrySaveLifetimeTest`, `VaultSaveRevisionTest` | Add/edit/delete/reorder, usage/HOTP/PIN, maximum bounds and unknown fields; failed persistence cannot publish; stale generation/revision cannot write or deliver into a new session |
| Session/hardware admission | core `PortableSessionAuthorityTest`; desktop `DesktopDetachedSaveTest`, `DesktopWriteGateTest`; Android `AuthenticationFlowDeviceTest` | Lock/background/rekey during prompt/IO, duplicate callback, connection loss, timeout, cancelled queued vs active work, key cleanup and no stale unlock |
| Settings | `VerifiedSettingsStoreTest`; iosTest `ApplePropertyListSettingsTest`; desktop `DesktopSettingsSaveLifetimeTest` | Actual native encoding/readback, preserved unknown fields, observable failures, no nonthrowing bridge hiding transaction failure |
| Android backups | Android `AutomaticBackupDeviceTest`, `BackupRestoreDeviceTest`; `scripts/check_compose_device_results.py` | APK/manifest + actual provider execution; success, denied/corrupt read, cancellation, payload cleanup, retention and durable retries; external/cloud providers separately |
| Apple backups | iosTest `AppleBackupCoordinatorTest` (scripted state machine + fail-closed), app-hosted `SharedCoordinatedBackupTests`, `AppleBackupLocationTest` | Real Foundation execution inside an app container: write/readback/prune, revoked admission, exception containment; the spawned-binary test asserts the coordinator's rules and that a refused service writes nothing — no uncoordinated fallback |
| Hardware parity | core SDK clients, desktop scripted hardware suite, Apple native bridge tests | Same challenge/envelope/retry/admission semantics across platforms plus real SDK/device evidence; scripts/substitutes alone are not hardware certification |

### Cocoa 512 at 2026-12-05: the process, not the path

The two remaining failures in the Kotlin/Native simulator run (364 tests, 2 failed) are
`AppleBackupCoordinatorTest`'s Foundation execution tests. The failure output settles what earlier
attempts could not: `nativeStage=FOUNDATION_ERROR`, `nativeInvocations=0`, Cocoa **512**, and all three
isolation probes — the directory, its canonical/symlink-resolved form, and a plain file the test had
just created — returning `calls=0/domain=COCOA/code=512`. POSIX writes in the same directory succeed,
and `requireTestBundleIdentity()` passes, so this is not a permission, path or coordination-option
problem; those were the three hypotheses already tried (simulator-home fixtures, canonical paths, and
`0uL` instead of `NSFileCoordinatorWritingForMerging`) and the supplied log rejects all of them.

What is left is the process context. `NSFileCoordinator` reaches the platform's coordination service
over XPC, and that service serves a process it can attribute to a container. Gradle's
`iosSimulatorArm64Test --device` runs the test binary as a bare `simctl spawn`ed executable: no app
container, and `tempUnderSimulatorHome=false` shows it even inherits the host `TMPDIR`. No assertion
inside that binary can make the service answer, so demanding success there is not a failing test — it is
a test that cannot pass, and it held this gate red long enough to hide whatever came after it.

The tests were split rather than skipped:

* `AppleBackupCoordinatorTest` now scripts the Foundation call through `FileCoordination` and asserts
  the coordinator's own rules — single accessor, duplicate, missing, invalid URL, error classification,
  exception containment and reuse — wherever the suite runs. One test still touches the real service and
  asserts whichever outcome this is: coordinated → write/readback/prune must work; refused → writes must
  fail closed and leave nothing behind. Neither branch can pass by doing nothing.
* The required success proof moved to the app-hosted XCTest
  `ios/App/Tests/SharedCoordinatedBackupTests.swift`, which runs in the installed app's container — the
  environment production uses — under the existing "Run the app unit tests against the real Kotlin
  framework" step. That outcome is not yet observed on this branch.

## 4. CI evidence snapshot

Queried with `gh run list` and run/job/check-annotation APIs. This audit did **not**
launch Swift/iOS app builds. Run IDs below are historical/current observation only.

| Commit / run | Observed state | Meaning / limit |
|---|---|---|
| Base `a7ed3455`, Debian 46635244988 and Windows 46635244865 | Success at final query | Packaging evidence, not device/provider or Apple parity |
| Base `a7ed3455`, Android 46635244922 and CodeQL 46635244545 | In progress at final query | No final result claimed; Android packaging is not its manually gated device suite |
| `a9f9229`, Kotlin Native 46627866466, job 142574262751 | Run failure; job cancelled, **zero steps** | Annotation: hosted runner not acquired; macOS ARM64 capacity. No compilation or test evidence |
| `24d21bf`, Kotlin Native 46621881759 | Previously inspected runner-acquisition failure | No new Cocoa 512 reproduction or service diagnostics from this run |
| `a9f9229`, CodeQL 46627858611; `24d21bf`, CodeQL 46621874361 | Success | Static-analysis results only |
| `40889c0`, Compose desktop 46566369566 | Scripted hardware test and all three OS compile/test/distribution jobs failed | Failed step names verified via API; **root cause not established** without detailed logs. Do not dismiss as infrastructure or claim a source fix |
| `40889c0`, iOS 46566364609 | Failed at shared-domain simulator tests | Failed step verified; supplied logs separately show persistent Cocoa 512, but this audit did not recover detailed run logs to prove identity |
| `40889c0`, Debian 46566151940 and Android 46566151850 | Success | Prior-commit packaging evidence only; not current-branch/native bridge/device parity |

Blocked detailed-log retrieval cannot be replaced by speculation. Keep coordination
service diagnostics in the next executed Kotlin/Native run; a capacity failure supplies
no service output. The fixture-home hypothesis is rejected by the supplied log, not fixed.

## 5. Execution-ready chunks after this audit

1. **Apple vault cutover:** unify transaction contracts first (B3), replace Swift
   PasswordVault operation callers, fix observable settings publication (B1), delete old
   orchestration. Gate on create/open/save/rekey/restore/conversion/snapshot failure tests.
2. **Shared mutation/session ownership:** consolidate model transactions and serialized
   admission, adopt on Android's real database route (B2) and desktop as well as Apple.
   Delete live-model rollback and duplicate generation/revision policy only after adoption.
3. **Backup integration (parallel):** obtain an Apple runner, execute diagnostics and fix
   Cocoa 512 from evidence; execute both Android backup-only device matrix jobs and test
   external providers. No bypass or test weakening.
4. **Hardware:** common operation owner and minimal SDK capabilities, then delete native
   workflow coordinators; keep official SDK use and all features/security checks.
5. **Presentation/lifecycle:** per-action audit and cutover in all hosts, not a wholesale
   deletion of permissions/pickers/window capabilities.
6. **Release/parity:** resolve desktop validation failure causes, run all platform gates,
   perform final deletion/boundary audit and document release evidence by commit.

Every chunk follows **owner → production wiring → deletion → failure/behavior tests**.
No transitional replacement, migration scaffolding or second business-logic owner.
The existing explicit user-requested legacy container conversion is a supported feature,
not permission to introduce new temporary compatibility paths.

## Chunk 1 exit checklist

- [x] Named production caller/owner/deletion targets across all three platforms.
- [x] Distinguished JVM core sharing from Apple-compatible common ownership.
- [x] Identified critical settings/error and transaction-contract mismatches.
- [x] Mapped preserved behavior/security requirements to tests and missing evidence.
- [x] Classified runner acquisition separately from executed test/build failure.
- [x] Recorded concrete next cutovers with completion gates.
- [ ] Overall shared-code completion — intentionally **not** claimed by this audit.

## Audit validation

Documentation-only changes. **926 Python checks OK (3 skipped)**, shared source boundaries
and whitespace checks pass. Skipped/toolchain-limited checks are not native evidence.
No new JVM, Android, Apple or desktop execution was performed by this audit. CI states
above are observations of already-existing runs, not runs started here.

### Follow-up implementation (after baseline)

B1 credential publication now has a required throwing batch surface wired through the
common persistence owner's quarantine handling; see the corresponding migration-status
entry. Individual UI setters still hide errors, and Apple ABI/runtime validation is
pending. The audit table above records the starting state; it is not a claim that B1
is fully verified or that the Swift vault-engine cutover is complete.
