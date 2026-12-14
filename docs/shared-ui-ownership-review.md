# Shared GUI/UI ownership review

## Verdict and scope

**Not fully shared.** Common Compose owns most leaf rendering, but some application
presentation schemas, outcome mapping and workflow state still live in Android,
JVM-only controllers or Swift. Calling a shared dialog does not make the entire
feature shared. The implementation follow-up below is uncompiled and untested.

Reviewed source baseline: `10202ce10e7aad7b2d2d51ff9cde2450960372e0`, with the pending
documentation refresh. Regenerated `gui-source-inventory.json`: **797 production
source files**, 758 resource/build inputs and 249 composable declarations across
10 modules. The census includes platform entrypoints and source sets, not tests,
dependencies or generated build outputs. It is syntactic, not a resolved call graph.

Manual traces sampled roots, authentication/setup, vault cards/actions, editors,
details/copy, imports, settings, backup/restore, hardware, camera and packaging/style
boundaries. Findings below name inspected active routes. This is a broad source
review, not proof that every callback or runtime route has been exhausted. No
builds, tests, workflow dispatches or device checks ran.

## Confirmed consolidation work

Priorities indicate consolidation order, not demonstrated exploit severity.

### U1 — Editor submission and result policy (high)

- Android `app/.../View/AndroidVaultController.kt:277–423` (`openSharedCreation`) and
  `:500–725` own stale-session decisions, field-build failure selection, save-result
  interpretation, draft clearing and retry messages inside native callbacks.
- Desktop `desktop/.../control/DesktopEntryEditing.kt:12–123` independently owns
  request identity, input/save failures and completion; `ComposeMain.kt` maps those
  failures to the visible forms.
- iOS `ios/App/Sources/ComposeVaultHost.swift` uses `PortableVaultController` for
  editor surfaces/submission, plus native entry-matching and persistence adapters.

Shared editor widgets and draft defaults already exist. The missing piece is one
common create/edit submission owner: exact draft/entry identity, one-at-a-time
admission, outcome enum, keep/clear/close decision and retry text selection.
Native adapters should retain model conversion, session/key checks and storage.
Do not weaken native authority checks while extracting the common state machine.

Acceptance: matching traces for invalid input, duplicate, save failure, session
replacement during save, double submit and retry; no host-authored result sentences.

### U2 — Entry details schema and SSHBoss session presentation (high)

- Android `AndroidVaultController.kt:441–480` opens shared detail widgets with a
  **preformatted native body** from `EntryMetadataDetails.format` or
  `SshBossCredentials.formatPasswordDetails`.
- Desktop `desktop/.../control/DesktopEntryActions.kt:81–98` calls the same JVM
  utilities. They are shared between JVM hosts, not common to iOS.
- `core/.../Utilities/EntryMetadataDetails.kt:25–76` chooses labels, row inclusion,
  order, key-type detection and OTP period formatting.
- `core/.../Utilities/SshBossCredentials.kt:130–184` expands stored session JSON
  into titled lines on JVM.
- iOS `ComposeVaultHost.swift:921–977,1040–1042` supplies `PortableEntrySummary` to
  `ui-contract/.../VaultOperationSurfaces.kt:271–317`, a different details schema.
  That schema iterates password columns rather than using the JVM session formatter.

This is a confirmed schema split, not just different native data types. For example,
JVM explicitly offers key type/public-key/stored-private-key rows, while the common
entry-details route uses a destination summary and other independently chosen rows.
SSHBoss session metadata is expanded on JVM but passed as a password column by the
common details route.

Move row construction, labels, secret gating and session-field expansion into common
presentation with typed facts. Keep native entry/JSON conversion behind adapters;
do not move secret-bearing strings into a persistent global presentation cache.

Acceptance: identical ordered semantic rows for every entry kind, with concealed,
revealed, absent/empty fields and current SSHBoss main/proxy/tunnel credentials.

### U3 — Email password-copy choices (high)

- Android `AndroidVaultController.kt:1547–1577` owns `EmailCopyField`, builds English
  `Incoming password` / `Outgoing password` labels, and reads only `account` and the
  primary `identity` before showing a shared chooser.
- iOS `ComposeVaultHost.swift:949–973` projects email password presence across
  `account.identities.enumerated()` and builds common operation surfaces from it.
- The existing `EntryCopyPresentation` and `PortableEntrySummary` provide a starting
  point, but the inspected Android path still constructs its own eligible choices.

Share typed credential selectors and their ordering/labels, including all outgoing
identities. Resolve the selected secret only at the native copy boundary after a
fresh exact-entry/reveal/session check. Never use a translated label as identity.

Acceptance: zero/one/multiple identities, blank passwords, duplicate display names,
identity replacement between chooser and copy, and revocation before clipboard write.
The source difference is confirmed; its full runtime impact has not been executed.

### U4 — URI/Google migration import presentation workflow (high)

- Desktop `desktop/.../control/DesktopUriImport.kt:27–66` independently maps import
  results to finished English messages and owns migration collecting/duplicate policy.
- Android `app/.../Activities/MainActivityImportExport.kt:888–991` sequences URI,
  migration, camera/image handoff, prompt dismissal and outcome messages locally.
- iOS `ComposeVaultHost.swift:2440–2466` adapts native results into
  `PortablePayloadImportReply` for common sequencing.

Shared parsers and `UriImportDialog` are not enough: normalize results and move
collecting/confirmation/retry/next-source transitions into one common owner. Keep
URI decoding, camera/provider access and atomic installation native where required.
Do not replace platform-specific cancellation facts with a blanket failure.

Acceptance: normal URI during a batch, duplicate part, wrong batch, duplicate issuer,
confirmed final batch, picker/scan cancellation, locked completion and failed save.

### U5 — Hardware operation progress/cancellation shell (medium)

Android `app/.../Activities/HardwareKeyActivity.kt:280–371` constructs busy progress,
handles dismiss/start/completion, chooses interrupted publication, clears busy state
and republishes the page. Common `HardwareOathCommandFlow`, consent/enrollment/removal
and seed-copy owners already cover important substeps. Desktop `DesktopHardwareOath`
and iOS `ComposeVaultHost.swift` retain their own surrounding orchestration.

Extract the remaining application-level progress/close/interruption transition policy
around the common command owners. Keep discovery, USB/NFC sessions, thread dispatch,
command cancellation and secret-buffer release native. This is an ownership finding,
not a claim that existing cancellation is broken or that command effects can roll back.

Acceptance: cancellation before/after device mutation, synchronous startup failure,
late completion after dismissal, lock/replacement and uncertain-write feedback.

### U6 — Unlock form admission and quick-unlock presentation (medium)

- `ui/src/androidMain/.../host/ComposeDialogViews.kt:1644–1712` keeps local busy,
  foreground, error and action-admission state in `AuthenticationComposeView`.
- Desktop `ComposeMain.kt:386–554` combines busy/hardware/restore state and decides
  which unlock surface/action is active.
- iOS `ComposeUnlockHost.swift:33–124` owns hardware visible/busy/error transitions
  and auto-biometric prompting around shared `UnlockPresentation` and
  `UnlockAttemptPolicy`.

Common rendering and attempt guards exist; the overall form/action state is still
host-owned. Share the semantic busy/error/action-availability model and result
mapping. Native code must still deliver foreground/availability facts and invoke OS
biometry or hardware authentication. Android's explicit **Enable Biometric Unlock**
checkbox and verified-unlock/setup enrollment are intentional requirements, not a
feature that must be enabled on every platform for visual parity.

Acceptance: password/hardware/biometric reentry, cancelled prompt, unsupported
capability, stale result, missing/unreadable local record and background/resume.

## Coverage and boundaries not classified as duplicate app GUI

| Area reviewed | Source result / required boundary |
| --- | --- |
| Root application windows | Android activities, desktop `ComposeVaultApp`, iOS `AppRootViewController` mount common Compose roots. Native window/lifecycle and session attachment remain necessary. Root wiring alone does not resolve U1–U6. |
| Vault cards, list, search, sort | Common card/list and operation projections exist. No separate native card widget tree found in the inspected routes; host summaries still need schema review as in U2/U3. |
| Settings forms | Boolean/choice/numeric, appearance, card-display and auto-lock common flows exist. Android resource/preferences conversion is not itself duplicated GUI. Do not reintroduce native preference widgets. |
| Backup/restore and file import | Common restore, preview, selection and completion owners exist, including `FileImportPreviewFlow`. Provider I/O and atomic persistence stay native. This review does not establish all async lifetimes correct. |
| SSHBoss | Current shared reader/category projection is domain code, not UI. Common preview/selection exists; presentation expansion remains U2. Do not reintroduce old import formats for parity. |
| Camera/scanner | `ScannerComposeView` and iOS `QrCameraScanner` adapt raw capture; native camera permission/capture APIs are justified. Application controls must remain common. |
| File pickers | Desktop AWT `FileDialog` and iOS `UIDocumentPickerViewController` are OS adapters, not alternate application forms. Shared picker purpose/title/extension policy should continue to own app semantics. |
| Android protected inputs | `ComposeDialogViews.kt:1521–1544,1720–1744` embeds another `AbstractComposeView` through `AndroidView` for autofill/accessibility policy. Its children render common credential fields, not `EditText`; do not count this as a duplicate form solely from an `AndroidView` match. |
| Hardware-only activity background | `HardwareUnlockActivity.kt:44` uses an empty `FrameLayout` behind a shared dialog. It is not a second form or justification to copy hardware UI. |
| Thumbnails | Android `EntryThumbnail` rasterizes resources; platform decoding is an adapter. Census `Canvas` here is Android graphics, not evidence of an independent Compose screen. |
| Fonts/styles | Four static Inter weights match Android and staged iOS copies by hash in the census. No Android layout XML files are present. Native window theme hooks do not establish independent app styling. Preserve the Windows empty-FontFamily fix and static weights. No rendering was measured. |

The native/primitive scan also matches non-UI `Row` and `Text` constructors in CSV,
preferences and hardware models. These were excluded from duplicate-widget findings.
No `UIAlertController`/`UILabel`/`UIButton` app-form tree or Swing `JOptionPane`/
`JDialog` application form was found by the inspected searches. This is a bounded
negative source observation, not proof against dynamically selected/dependency UI.

## Recommended implementation sequence

1. U2/U3: one typed details/copy schema with parity fixtures; remove JVM-only formatters
   from production presentation after all hosts adopt it.
2. U1: shared editor operation/result ownership without changing atomic native writes.
3. U4: adopt one payload-import workflow on all hosts, preserving migration coverage.
4. U5/U6: consolidate hardware/unlock application state around existing shared owners;
   keep transport/biometric/lifecycle capabilities native.
5. Remeasure active roots and nested routes, then compile all hosts and execute native
   lifecycle/device acceptance separately when authorized. A reduced file/line count
   or source guard passing is not acceptance evidence.

Existing documentation edits are preserved. The audit initially added only this report and the source inventory; the subsequent
implementation is recorded below.

## Implementation follow-up (in progress)

- U2: added common `EntryDetailsPresentation` metadata/password/session rows. JVM
  `EntryMetadataDetails` and `SshBossCredentials` now adapt to it; common operation
  surfaces use the same rows. Current SSHBoss key/tunnel passphrases and S3 fields
  are expanded without adding host-trust/preset rows. Existing translation hooks
  for standard metadata labels are retained.
- U2 email: JVM `EmailMaterial.details` now delegates to the same common email row
  policy as Apple. Sender/primary-identity rows and unknown protocol/security values
  are preserved. Read-only incomplete model projection is separate from import validation.
- U3: common stable email selectors drive Android, common surfaces and credential
  projections. Android offers every outgoing identity rather than only the primary;
  it rechecks identity topology and session/entry authority before clipboard output.
  Desktop's general email copy route now uses the multi-password chooser too.
- Added unrun common specifications for metadata order, mOTP period, SSHBoss credential
  expansion, malformed-session fallback and sparse email identity selectors.
- U1 source migration: `EditorSubmissionFlow` now owns synchronous Android/desktop
  editor admission, reentry rejection, validation/storage retry and terminal completion.
  Native adapters retain exact entry/view/session checks, mutation locks, persistence
  and draft cleanup. Desktop creation handoff uses the same owner but remains a
  copied-draft handoff, not proof of a saved vault. Portable/iOS editor completions
  share `EditorSubmissionPresentation` close/retry handling. Native validation and
  sensitive-field clearing still require cross-host review before closing U1.
- U3 follow-up: Android resolves every outgoing selector against fresh identity data;
  Android and desktop reject changed ordered identity documents before resolving a
  delayed choice. No clipboard publication is authorized by the opening frame alone.
- U4 source migration: Android URI and migration camera/image callbacks and desktop
  URI imports now use `PortablePayloadImportController`, including frozen batch
  duplicate policy and shared semantic feedback. Android URI persistence no longer
  infers success from a Unit-returning helper. Native parsers, collectors and atomic
  writes remain adapters. Deferred Android confirmation is recognized without falsely
  reporting an import. Desktop now also defers its live URI/image/camera migration
  batch until an account-name confirmation: cancellation wipes prepared entries,
  generation checks reject stale confirmation, and confirmation is consumed before
  the atomic native write. The non-UI coordinator API retains its immediate-import
  default for existing callers. Added unrun desktop confirmation/cancellation specs.
  Failure/retry and next-source behavior still need full cross-host review before
  closing U4; this source change alone is not parity or lifecycle validation.
- Added unrun common specifications for editor reentry, cleanup, retry/stale outcomes,
  payload consumption, frozen batch policy, deferred confirmation and semantic
  feedback, plus source ownership ratchets. No existing coverage was removed.

**All four high findings are not yet closed.** U2/U3 have source implementations;
U1/U4 have substantial shared-owner migrations with the remaining boundaries above.
Do not interpret this follow-up as completed native/device acceptance.

No builds, tests or workflows ran. Native compilation, existing-suite compatibility,
visual parity and lifecycle behavior remain unverified. The source inventory is a
snapshot of the audit baseline; regenerate after implementation settles.
