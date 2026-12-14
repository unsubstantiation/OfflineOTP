# Incomplete-feature audit — 2026-11-20

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Reviewed revision: `6ba06d7ee41c307f429bbe07324200cd7761db63` (master base of
`arena/ea29c4bb-offlineotp`). This is a source audit, not a native build, security
certification, or proof that every feature works. The original audit changed no production
behavior; subsequent fixes and scope decisions are noted under A2/A4.

## Executive conclusion

Shared Compose forms do not establish completed cross-platform workflows. The main
confirmed implementation gap remains the iOS Kotlin engine/host cutover. Retained
OpenPGP engines are not currently wired to app credential/message actions. Hardware
administration has explicit limits, and the active backup documentation contradicts
the removal of OpenPGP vault backups.

Priorities below are completion/release priorities, not vulnerability scores.

| ID | Priority | Classification | Finding |
| --- | --- | --- | --- |
| A1 | High | Confirmed migration gap | iOS still depends on application-owned Swift, beyond the approved SDK bridge. |
| A2 | High | Confirmed reachability gap | OpenPGP engine APIs remain, but no active app credential/message operation calls them. Android also lacks the signing-port capability. |
| A3 | High | Verification gap | Current iOS CI builds the app but does not compile/run its XCTest target; native adapter behavior is not established by shared JVM tests. |
| A4 | Medium | Confirmed documentation defect | Current backup guide still advertises removed OpenPGP automation, signing and restore semantics. |
| A5 | Medium | Explicit capability limit | OATH password/reset administration is absent; iOS rename rejects noncanonical old IDs. |
| A6 | Medium | Deliberate portability limit | Preferences files cannot be applied across platforms; there is no semantic settings migration. |
| A7 | Low | Conditional implementation | Desktop camera capture needs external FFmpeg and manual device selection; no live preview. |

## A1 — iOS Kotlin cutover remains incomplete

**Evidence:** `ios/project.yml:24-25,45-60` still includes the local OfflineOTPKit
package, App/Sources and its package dependency. There are 55 Swift files under
`ios/App/Sources` and `ios/Sources/OfflineOTPKit` at the reviewed revision.
`ios/App/Sources/VaultStore.swift:3-15,333-429` imports that package and owns unlock,
creation and lock workflows. `ComposeVaultHost.swift:9-26` installs a Swift
coordinator. `SessionAutomaticBackup.swift:7-39` owns inputs, queueing and worker
cancellation. `HardwareNativeOperation.swift:11-43` owns native operation lifecycle.
These are live dependencies, not just obsolete filenames.

**Impact:** shared rendering has not replaced Swift models, crypto/storage/service
adapters and orchestration. The required end state—Kotlin application code with only
a minimal official YubiKit Swift bridge—is not met.

**Completion:** migrate one live workflow at a time, preserving cancellation,
generation fences, file recovery/rekey semantics and wire fixtures; migrate its
callers and behavioral tests before deleting Swift. Then retire OfflineOTPKit and
narrow the SDK bridge. Follow `ios-kotlin-cutover.md`, but do not carry its stale
backup-signing requirement into new vault-backup work.

## A2 — retained OpenPGP is engine capability, not a wired app workflow

**Follow-up decision:** remove these unused engines rather than add app consumers.
The ports, implementations, bindings and engine-only build/packaging are removed
on this branch. LinSCP does not depend on OpenPGP and remains supported. Evidence
and the former completion option below describe the audited baseline, not current scope.

**Evidence:** production-source reference searches for `OpenPgpPort`,
`OpenPgpSigningPort`, `RpgpOpenPgpPort`, `PgpainlessOpenPgpPort` and
`RustOpenPgpPort` found definitions, adapter implementations and internal fallback
construction, but no consumer in Android activities, desktop Compose or iOS App/Sources.
The former backup consumers were removed. `core/.../Utilities/OpenPgpPort.kt:15-36`
exposes encrypt/decrypt and optional encrypt-and-sign; it does not define a complete
key-management or trusted-signer verification workflow.

`app/.../openpgp/RpgpOpenPgpPort.kt:21,27-49` implements only `OpenPgpPort`, unlike
the desktop and Swift signing adapters. Its native bridge loads encrypt/decrypt,
not encryptSigned. The Rust crate retains `encrypt_signed`.

**Impact:** retaining libraries/bindings is not equivalent to a reachable
credential/key/message feature. If those operations are expected in the product,
they remain unfinished at the application layer. This does not mean stored Keys
entries or SSH/LinSCP interchange are missing; those are separate workflows.

**Completion:** define the intended non-vault operations and their UI routes;
connect ports with bounded input, session-only private signing credentials,
explicit recipient/signer trust policy and cancellation. Expose/test Android signing
if required. Verify packaged native libraries and cross-engine fixtures. Do **not**
restore OpenPGP full-vault export/import, automatic backups or migration support.

## A3 — native iOS behavioral verification is not an active CI gate

**Evidence:** `ios/project.yml` declares OfflineOTPAppTests and testTargets.
`.github/workflows/ios.yml:213-216` runs shared desktop presentation tests and builds
the Compose framework; `:264-273` invokes `xcodebuild ... build` for the device app,
not `test` or `build-for-testing`. Listing the test target does not compile it.
Remaining app tests include automatic-backup credentials/session behavior, vault
lifecycle and native hardware/file operations. The standalone SwiftPM gate was
intentionally retired during the Kotlin cutover.

**Impact:** even a successful app build would not demonstrate that the remaining
XCTest sources compile or that native queue, lifecycle, bookmark, biometry and
hardware policy tests pass. Shared/sandbox tests cannot verify Apple API behavior.
This audit did not query latest GitHub run status and makes no claim that current
CI is failing or passing.

**Completion:** migrate behavior tests alongside A1 and execute the resulting
native/shared suites. While production Swift remains, explicitly decide how its
still-relevant tests are compiled/executed rather than treating them as evidence
because files exist. Validate NFC and USB-C independently on compatible hardware;
XCTest or simulator success alone cannot establish physical transport support.

**Current state (verified at `9b12eef`, PR #198 merged):** the CI gap described here is closed.
`.github/workflows/ios.yml` runs `:shared-domain:iosSimulatorArm64Test` on a booted simulator and
then `xcodebuild … test` for the app target (*Run the app unit tests against the real Kotlin
framework*), so the XCTest sources are compiled and executed. The remaining Apple risk is A1 itself,
not whether the test target runs. See
[the shared Compose completion audit](shared-compose-completion-audit-2026-11-20.md).

## A4 — active backup documentation advertises removed features

**Follow-up:** corrected on this branch. The active automatic-backup/shared-contract,
restore, feature-access and iOS cutover guides now describe only retained backup
modes, visible rejection of retired configurations and preservation of old PGP files.
Obsolete engine provider/restore advice was removed; regression guards were added.
Evidence below records the originally audited revision. Other audit findings remain open.

**Evidence:** `docs/automatic-backups.md:10-14,47-48,138 onward` still describes
OpenPGP choices, persisted recipient snapshots, optional backup signing and version-2
resume behavior. It is linked as a focused guide from `docs/README.md`, not marked
historical. Android's retained engine error at
`app/.../openpgp/RpgpOpenPgpPort.kt:28-30` still suggests the removed OpenKeychain
provider path. Swift OpenPGP comments also still refer to backup/restore consumers.

Actual `shared-domain/.../AutomaticBackupConfigurationCodec.kt:18-22` rejects
recipient keys and accepts only version 1 password exports and version 3 vault
copies. `docs/openpgp-client-parity.md` correctly documents the removal.

**Impact:** users and future implementers receive contradictory instructions;
old signing/restore limitations can be mistaken for unfinished features to restore.

**Completion:** rewrite the active automatic-backup guide for password exports and
saved-vault copies only; document visible rejection/explicit forgetting of retired
configs and preservation of old PGP files. Remove obsolete provider advice and
backup-only signing requirements from current guides. Historical reports may remain
clearly labeled historical. No old PGP migration should be added.

## A5 — OATH administration is intentionally partial

**Evidence:** `ios/App/Sources/HardwareOathReader.swift:5,41-47` has no password-change
or reset operation and rejects unsupported/noncanonical rename IDs.
`ui-foundation/.../vault/HardwareOathDialog.kt:19-30,64-69` exposes read/calculate,
copy, delete and rename, but no password/reset administration. The reviewed JVM
HardwareOathClient and Android HardwareKeyActivity likewise provide no OATH
password-change/reset route. Copying a vault seed to a key is a separate implemented
writer, not extraction of a seed from a key.

**Impact:** “hardware management” is not full device administration. iOS cannot
rename every ID that JVM adapters may handle. These refusals are preferable to
unsafe targeting; seed extraction is not an implementable parity promise.

**Completion if in scope:** add explicit capability-gated password/reset workflows,
with destructive consent and no automatic retry. Resolve the old-ID SDK limitation
before expanding iOS rename. Preserve separate NFC/USB-C admission and device identity.
Do not remove existing JVM capabilities to claim parity.

## A6 — preferences portability stops at platform boundaries

**Evidence:** `shared-domain/.../PreferencesInterchangeCodec.kt:20-21` rejects
`source != platform`; `core/.../Utilities/PreferencesExport.kt:455-458` reports
WrongPlatformException. `ios/Sources/OfflineOTPKit/PreferencesExport.swift:293-295`
has the same platform gate. Catalogs and local capability settings differ.

**Impact:** importing an Android preferences file on desktop/iOS cannot reproduce
its settings. Portable vault content and same-platform preferences transfer are
separate, implemented features. Cross-platform rejection is deliberate, not a parser
bug or permission to blindly map similarly named keys.

**Completion if required:** define a common per-setting meaning/default/value mapping,
exclude local grants/credentials, preview changes and test every supported source/
destination pair. Until then, describe files as platform-specific.

## A7 — desktop camera is optional one-frame capture

**Evidence:** `desktop/.../qr/DesktopQrCamera.kt:7-35,39-43` launches trusted local
FFmpeg with platform-specific input arguments. Windows has no default device name;
`ui-foundation/.../vault/CameraCaptureDialog.kt:18-21` requests a device string and
explicitly states that there is no live preview.

**Impact:** the installed app alone does not provide automatic camera discovery or
live scanning. This is a real adapter with an external dependency, not a fake button.
URI/image import remains an alternative.

**Completion if stronger parity is required:** provide supported camera discovery/
preview or document and package a supported dependency strategy; verify permissions,
cancellation and capture on Windows, macOS and Linux. Do not call the existing
single-frame implementation entirely missing.

## Exclusions and evidence limits

- OpenPGP full-vault backups, signing configuration and migration are intentionally
  removed, not incomplete features. Locked-vault automatic backup is explicitly
  outside the selected policy; its absence is not a defect.
- Android save-triggered backup and desktop/iOS foreground timers are different
  scheduling models. No periodic Android backup parity is claimed by this audit.
- OTP/note/key/password/email editing, QR/image import, browser archives and
  FairEmail/Thunderbird/LinSCP transfers have active source routes. This review did
  not prove field-by-field native round trips or universal feature parity. LinSCP
  expanded opaque TLS/session metadata must remain preserved.
- Test-only NotImplementedError/SDK stubs are not production feature findings.
  `SharedIntroScreen` has empty IME actions but no production call site was found;
  Android uses the separate setup Compose host views. It is not evidence of a
  currently broken first-run keyboard path.
- Earlier non-iOS platform verification remains user-reported; no new native builds
  or device checks were run here. No conclusion about exploitability is implied.

## Checks run for this audit

- Source/reference inspection of active host routes, ports, build graph and workflow.
- Python regression suite: **811 tests run, 3 skipped, no failures/errors** (808
  non-skipped). PyYAML 6.0.3 was installed outside the repository after the first
  discovery attempt failed because that test dependency was absent.
- No Gradle, Rust, Xcode or physical hardware suite was executed for this audit.

## Recommended order

1. Reconcile active documentation (A4) to prevent implementing retired requirements.
2. Finish iOS Kotlin ownership with executable native acceptance (A1/A3).
3. Define and wire the intended non-vault OpenPGP workflows (A2).
4. Decide product scope for hardware administration and cross-platform preferences
   before implementing them (A5/A6).
5. Improve optional desktop camera UX only if live scanning is a requirement (A7).
