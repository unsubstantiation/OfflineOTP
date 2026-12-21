# Shared restoration: initial inventory

Snapshot of repository sources at `a53fe73dd696f86ea341687f7522b08939e854c1`; update before using it to authorize a migration. Source references establish wiring, not runtime success. See [the restoration plan](../shared-codebase-restoration.md) for acceptance rules.

## Module edges

`scripts/check_shared_boundaries.py` records the reviewed project graph: `jvm-adapters → shared-domain, ui-contract`; `ui-contract → shared-domain`; `ui-foundation → ui-contract, shared-domain, jvm-adapters`; `desktop → jvm-adapters, ui-contract`; `desktop-compose → jvm-adapters, desktop, ui-foundation`; `app → jvm-adapters, ui-foundation`. The foundation's adapter edge is in `jvmHostMain`, not portable `commonMain` or iOS. The guard is source-based and cannot prove Gradle variant resolution.

## Representative flow: password-encrypted backup

| Host | Current route and platform boundary | Existing evidence / gap |
| --- | --- | --- |
| Android | `BackupActivity` starts `Tasks/EncryptedBackupTask`; the task snapshots entries, checks session/mode, serializes with `DatabaseHelper`, calls `EncryptedBackupCodec` and writes through the Android task/file layer. `VaultSnapshotBackupTask` is a distinct saved-vault copy path. | `BackupRestoreDeviceTest` consumes desktop exports; the Android workflow's dispatch-only device lane includes that class. It must actually run to establish Android behavior. |
| Desktop | `desktop/control/BackupCoordinator.encryptedBackup` serializes `state.entries()` using `VaultJson` and calls the same JVM `EncryptedBackupCodec`. Restore uses `RestoreWorkflow`, `VaultRestoreMerge` and `state.commitRestored`; file selection and persistence remain host concerns. | `GoldenInteropTest`, `FullBackupRestoreContractTest` and other desktop tests cover relevant paths. A fixture name in a test source is not an executed result. |
| iOS | `App/Sources/VaultStore.swift` is production orchestration and uses `SharedBackupDocumentOpen` to open selected or detected formats. Its constructor also instantiates `SharedVaultProtocolAdapter`; its file stores are native. `ComposeVaultHost.swift` owns host coordination. | `App/Tests` includes `SharedRestoreWorkflowTests` and `SharedVaultProtocolAdapterTests`. Legacy `ios/Tests/OfflineOTPKitTests/GoldenBackupTests.swift` exists but is excluded from the Swift package test target. It is included in the app-test target; optional workflow test jobs were added after this inventory and still need their first macOS run. |

The Android and desktop export calls already share the JVM codec, so replacing those calls with another shared implementation is not a justified first migration. Restore/install behavior has distinct state, lifecycle and file ownership; compare it with executable tests before extracting anything. iOS export and full restore wiring need deeper inspection before proposing equivalence.

## Representative iOS list flow

`ComposeVaultHost` reads `VaultStore.visibleIndices` to render and maps displayed positions back to source indices. `VaultStore` builds an `EntryListQuery`, delegates filtering/counts and move permutations to `SharedEntryListAdapter`, then commits the permuted entries through the host's persistence path. The adapter converts entry metadata and delegates to `shared-domain`'s `EntryListPolicy`; Foundation supplies the case-insensitive substring operation. `EntryCategory` and `EntryListQuery` remain Swift vocabulary; `EntryListProjectionOracle.swift` is test-only, not a production replacement. This is already a shared policy, so moving or deleting the host conversion without interop and persistence evidence is not a justified next slice.

`SharedEntryListAdapterTests` compares the Kotlin/Native projection with the Swift oracle, including blank searches and reordered interleaved categories; `VaultStoreTests` covers selected host list operations. The oracle had treated a whitespace-only query as an active search even though the shared policy treats it as blank; it was corrected and extended with an explicit parity case and a nonblank, space-containing query. The corresponding Kotlin policy tests are now included in the sandbox contract lane. These Swift tests and actual Foundation/Kotlin Unicode comparison parity have not been executed here. Host storage, UI lifecycle, and real-device behavior are outside this source inventory.

## Fixture evidence and first priorities

- `portable-vault-protocol.json` is named by the desktop `PortableVaultProtocolContractTest`; `corpus/golden/README.md` also documents shared-domain, Android instrumentation and Xcode bridge consumers. The corpus witness guard requires at least one named test source per file, not a passing test on every host.
- `desktop-export.json.aes` is a pinned desktop-produced sample. `BackupRestoreDeviceTest` is an Android consumer; `GoldenInteropTest` is a desktop consumer. The README lists legacy Swift corpus tests, but their existence does not establish an executed iOS pass.
- First coverage slice: exercise `ComposeLocales` lookup and `PortableLocale` fallback in `ui-contract` common tests rather than relying only on `test_compose_locales_generation.py` source checks. This does not prove actual Android, desktop or iOS rendering. Follow with host-specific tests and a catalogue ownership decision before moving strings.
- Next cross-platform blocker: validate the new opt-in iOS test jobs, including the app integration target in `ios/project.yml` and the currently excluded legacy tests where applicable. The app-test target now bundles corpus and package fixtures and includes a manifest-checking XCTest, but these changes have not run on macOS. Do not simply remove SwiftPM exclusions: some tests require the actual Kotlin framework and may need different targets.
- Next flow inventory: compare restore confirmation, failure and rollback semantics across hosts against `RestoreWorkflow` and host persistence tests. No code should move until equivalent behavior and coverage are demonstrated.

## CI and local evidence

| Workflow | Trigger in repository | What it establishes |
| --- | --- | --- |
| Android | Manual; push to `master` except Markdown-only changes | Debug variants build; manually dispatched non-backup-only runs select instrumentation suites on emulator. A build does not prove device behavior. |
| Debian and Windows | Manual; push to `master` except Markdown-only changes | Platform distribution build/packaging; inspect job logs for exact commands. |
| macOS desktop | Manual | ARM64 desktop package build and archive checks. |
| iOS | Manual | The device job builds an unsigned app and checks its archive. Optional SwiftPM and simulator XCTest jobs have since been added but are not yet validated on macOS; none proves physical-device behavior. |

### Remote baseline at the branch base

GitHub Actions run metadata was inspected for base commit `a53fe73dd696f86ea341687f7522b08939e854c1`. These runs predate the uncommitted changes in this working tree and are **not** results for them:

- [Android build](https://github.com/unsubstantiation/OfflineOTP/actions/runs/50639262202) succeeded: debug and signed-release jobs passed; the `compose-validation` and `backup-validation` emulator jobs were skipped on this push.
- [Debian](https://github.com/unsubstantiation/OfflineOTP/actions/runs/50639262221), [Windows](https://github.com/unsubstantiation/OfflineOTP/actions/runs/50639262272), and manually dispatched [macOS](https://github.com/unsubstantiation/OfflineOTP/actions/runs/50639473167) builds succeeded. These are packaging/build results, not proof that the separate desktop CI script or device tests ran.
- The manually dispatched [iOS build](https://github.com/unsubstantiation/OfflineOTP/actions/runs/50639458180) failed in `Build the unsigned Release app for iOS devices`, before packaging. GitHub's annotations report, among other diagnostics, ambiguous `PersistenceWriteFailure` and `EntryRecordAlgorithm` type lookups, missing `VaultCryptoError`, a non-exhaustive switch, and the removed `PasswordCsvExport.Dialect.browserName` member. Full logs could not be downloaded in this environment; the annotation list is not necessarily exhaustive. These are pre-existing base-commit diagnostics, not proof of the causes or status of the current tree.
- No runs for this session branch were returned by the branch-filtered query. The new opt-in simulator and SwiftPM jobs therefore remain unvalidated.

A follow-up replaces the stale browser-name member reference with the shared `CredentialPresentationCodec.browserName` already used for export groups. It addresses one reported source diagnostic only; the other diagnostics and the native build must still be investigated and re-run on macOS.

`scripts/ci/desktop-ci.sh` checks corpus manifest, selected fixture generators and golden regeneration, but its existence does not imply it ran for a particular change. Python source guards and Kotlin sandbox stubs supplement actual platform builds.
