# Unshared-code audit: what is not shared and should be — 2026-12-15

## Outcome

Most portable behaviour already has one owner (`shared-domain`, `ui-contract`, `ui-foundation`
commonMain, with JVM adapters in `:core`). The parts that are **not** shared but **should** be fall
into three groups:

1. **The iOS host layer is a second implementation of layers that exist in Kotlin.** About 10,000
   lines of production Swift (`ios/App/Sources` 7,671 + `ios/Sources/OfflineOTPKit` 2,297) hold
   engine-to-presentation adapters, vault/lifecycle orchestration and domain vocabulary that the
   JVM hosts obtain from `:shared-domain`, `:ui-model/jvmHostMain` and `:ui/jvmHostMain`. The
   required end state (`ios-kotlin-cutover.md`) allows only a thin YubiKit bridge in Swift.
2. **A few portable decision rules have two or three live implementations** across `:core` (JVM),
   `:shared-domain` (common) and the Swift kit: entry-list policy, the hardware-unlock envelope
   wire format, SSH copy-choice selection, the clipboard-expiry rule and usage-stamp mutations.
3. **Workflow-state shells (U5, U6) remain per-host**, and the U1/U4 shared-owner migrations still
   have unreviewed host-side result handling (`shared-ui-ownership-review.md`).

This is a source audit. No Gradle, Kotlin/Native, Xcode, Android or device run was performed.

## Method and scope

Inspected the module tree at this branch head: `:core`, `:shared-domain`, `:ui-contract`,
`:ui-foundation`, `:ui-model`, `:ui`, `app`, `desktop`, `desktop-compose`, and the iOS Swift
package/app (`ios/Sources/OfflineOTPKit`, `ios/App/Sources`). Traced each candidate duplication to
its call sites (grep-verified callers per symbol), compared rules side by side, and checked the
existing ownership/parity guards. Ran the repository guard entry points (see Verification).

## Findings

### S1 — iOS engine-to-presentation and orchestration are Swift, not shared Kotlin (highest impact)

- `:ui-model` and `:ui` declare themselves JVM/Android host adapters (`ui-model/build.gradle:1–3`:
  "This module is not an Apple engine API") and have no iOS source sets. Their iOS counterparts are
  Swift: `ios/App/Sources/Shared*Adapter.swift` (value conversion) plus `VaultStore.swift`
  (2,107 lines) and `ComposeVaultHost.swift` (2,839 lines) for presentation state and workflow.
- `VaultStore` re-implements host-model behaviour the JVM side gets from
  `ui-model/.../VaultPresenter.kt`: reveal state and tap-to-reveal expiry
  (`VaultStore.swift:46–54`, `:201`, `:311`), display settings vocabulary (`:165–172`), inactivity
  relock (`:229`), and entry-list maintenance through `SharedEntryListAdapter`.
- The Swift `PasswordVault` façade (`ios/Sources/OfflineOTPKit/PasswordVault.swift:73`) and
  `VaultStore` still orchestrate create/open/save/rekey/snapshot/backup flows around Kotlin crypto
  and persistence primitives (`SharedVaultCrypto` → `IosVaultCrypto`, `SharedPersistenceAdapter` →
  `IosVaultPersistence`), while `:shared-domain` already owns the equivalent executors
  (`VaultOpenExecutor`, `VaultSaveExecutor`, `VaultPasswordOperations`, `PersistenceWorkflow`,
  `RestoreWorkflow`). The primitives are shared; the sequencing above them is not.
- `ComposeUnlockHost.swift:33–124`, `BiometricUnlock.swift`, `AppRootViewController.swift` own
  unlock/hardware-visible/busy/error transitions and auto-biometric prompting (see U6).
- `HardwareOathReader/Writer.swift`, `HardwareFidoReader.swift` combine the allowed YubiKit
  transport with application policy and operation orchestration; `ios-kotlin-cutover.md` states
  these files "contain policy and orchestration; they are not already a compliant thin bridge".

**Should be:** Kotlin/Native (`shared-domain` executors + a Kotlin `iosMain` counterpart of
`ui-model`/`ui` adapters) with Swift reduced to the YubiKit bridge and OS services (NFC/USB-C,
Keychain, document picker, camera). This is the project's own required end state.

### S2 — `OfflineOTPKit` mirrors domain logic instead of consuming it

The kit is a standalone Swift package that does not link the Kotlin framework, so it restates
shared owners. Several mirrors are full second implementations of production logic, not just
constants:

| Kit file | Kotlin owner it duplicates | What is duplicated |
| --- | --- | --- |
| `HardwareUnlockEnvelope.swift:7–40` | `core/.../Utilities/HardwareUnlockEnvelope.kt:22–91` (no shared owner exists) | The whole envelope wire format: magic `4f 54 50 01`, domain string, credential/salt/nonce/tag framing, seal/parse bounds. Two production implementations of one security format. |
| `Base32.swift:1–66` | `core/.../Database/EntryJson.kt:234` (`decodeBase32Secret`), `shared-domain/.../InterchangeEncoding.kt` | Canonical RFC 4648 encode/decode incl. the round-trip check |
| `JSONValue.swift:1–162` | `shared-domain/.../EntryDocumentCodec.kt` / `EntryModelCodec.kt`, `core/.../EntryJson.kt` | Vault-document JSON decoding and `org.json`-compatible compact quoting |
| `BackupRestore.swift:5–36` | `core/.../Utilities/BackupFileNames.kt` and `VaultRestoreMerge` vocabulary | Encrypted-backup name template (`otp_accounts_<stamp>.json.aes`), timestamp format, restore-plan vocabulary. `shared-domain/ExportFileNames.kt` owns manual export names but not these. |
| `ThumbnailCatalog.swift` (539 lines, generated by `scripts/ios/generate-thumbnail-catalog.py`) | `core/.../Utilities/ThumbnailCatalog.kt` | Name list **and** exact/alias/fuzzy issuer matching rules |
| `Entry.swift:27–33` (`SecretLimit`) | `CredentialMaterialCodec` per-kind limits | Per-kind payload bounds |
| `EmailCredentials.swift` ("temporary native EMAIL material/editor models") | `core/.../EmailMaterial.kt`, `EmailFieldInput` | Typed email field mirror |
| `PreferencesSettings.swift` (134 lines) | `PreferencesExport` / `VaultStore` key names | Settings key vocabulary |
| `EntryListVocabulary.swift:13–23` | see S3 — third copy of the kind→category map |
| `ExportFileNames.swift`, `AboutLinkTrust.swift`, `InputPolicy.swift`, `PasswordCsvExport.swift`, `PasswordCredentials.swift`, `OtpParseError` in `InterchangeAdapter.swift` | `shared-domain/ExportFileNames`, `AboutLinkTrust`, `PortableInputLimits`, CSV/credential codecs, `OtpUriParser` | Parity-guarded constant/vocabulary mirrors |

Most mirrors are documented as transitional and pinned by Python parity guards — but they are
production code with their own drift risk (each guard is a place the two can still diverge silently
between runs). **Should be:** retire the package against the Kotlin framework; until then, prefer
moving any real logic found here into `:shared-domain` (as was done for token generation and the
shared note/input policy) rather than growing the mirrors.

### S3 — Entry-list policy has three owners

- Kind→category mapping exists three times: `core/.../View/EntryListPresentation.kt:28`
  (`categoryOf`), `shared-domain/.../EntryListPolicy.kt:41` (`category`), and Swift
  `ios/Sources/OfflineOTPKit/EntryListVocabulary.swift:13` (`EntryCategory.of`).
- Search and ordering semantics are implemented twice: `core/.../Database/EntryList.kt:107,124`
  (`sortEntries`, `getFilteredEntries` + four comparators over `TextCollation`) and
  `shared-domain/.../EntryListPolicy.kt:51–92` (`visibleIndices`, `matchesSearch` with the same
  LABEL/hidden-label/ISSUER includes and ISSUER/LABEL/LAST_USED/MOST_USED orders).
- Reorder/drag rules are duplicated: `EntryListPresentation.canDrag` vs
  `EntryListPolicy.canReorder` (`EntryListPolicy.kt:48`).
- The split is per-platform, not per-layer: JVM production code never calls `EntryListPolicy` (its
  only production caller is iOS `SharedEntryListAdapter.swift:27`; `core/src/test/.../
  SharedEntryListTest.kt` is a cross-check oracle), and iOS never uses the `EntryList` search path.

**Should be:** one list-policy owner in `:shared-domain` (it already exists: `EntryListPolicy`),
with `EntryList.getFilteredEntries`/`sortEntries`/comparators and `EntryListPresentation`'s category
map delegating to it. The JVM state wrapper (revision tracking, borrowed display list) can stay.

### S4 — SSH copy-choice policy is not common (the email analogue is)

Email copy selectors were unified (`EmailCopyPolicy` in `:shared-domain`; U3 follow-up). SSH was
not:

- Android: `core/.../View/SshCopyPolicy.kt:7` — "Pure chooser policy used by Android's native field
  picker" (which fields are offered; label-independent field→secret mapping).
- Desktop: its own `EntryEditor.CopyField` enum and inline mapping
  (`desktop/.../control/EntryEditor.kt:127,148`, `DesktopEntryCopy.kt:60`).
- iOS: `ComposeVaultHost.swift:942` projects SSH fields into the common summary surface.

Three hosts, three chooser implementations of one decision ("which secrets may this entry copy, in
what order, and what does each row carry"). **Should be:** a shared-domain SSH copy-choice owner
beside `EmailCopyPolicy`/`OathCopyPolicy`, with hosts resolving the selected secret only at the
native clipboard boundary.

### S5 — The clipboard-expiry rule is stated twice

`core/.../Utilities/ExpiringClipboard.kt:34` (`DEFAULT_TIMEOUT_MILLIS = 30_000`, commented "The
rule is one rule … stated once for every host that copies a secret") versus
`ui-contract/.../PortableCodeFormat.kt:68` (`PortableClipboardPolicy.expirySeconds = 30.0`, used by
the iOS `IosClipboard`). Two owners for one policy; the JVM lease should alias the portable
constant (or vice versa).

### S6 — Usage-stamp mutation policy has two owners

`core/.../Utilities/EntryUsage.kt:30,42` (`recordUse`/`markImported`: last-used stamp + frequency
increment + imported-entry stamping) duplicates the rules `:shared-domain` already implements in
`EntryCommitAdmission.kt:101–190` (`recordUse` over portable documents). HOTP advance already
delegates (`EntryUsage.advanceHotp` → `CounterAdvance`), so the remaining stamp rules should follow
the same pattern.

### S7 — Orphaned portable helper

`core/.../View/TapSequenceController.kt` ("Android-free delayed single/double tap state machine")
has **no production caller in any host** — only its own test. Tap semantics are now dispatched by
shared Compose (`SharedVaultRenderer.kt:38`) and `VaultPresenter` (`:408–411`). Either delete it or
adopt it where a delayed single/double decision is still needed — and if kept, it belongs in
`:shared-domain`/`:ui-contract`, not `:core`.

### U1–U6 — workflow/presentation shells still host-owned

Status re-verified against `shared-ui-ownership-review.md`'s follow-up (U1–U4 migrated at source
level with open review items; U5/U6 untouched):

- **U5 (hardware progress/cancellation shell):** still per-host —
  `app/.../Activities/HardwareKeyActivity.kt:170,284–319` (deviceBusy, `BusyProgressComposeView`,
  interrupted publication), `desktop/.../control/DesktopHardwareOath.kt`, and
  `ComposeVaultHost.swift` hardware state (`hardwareCopyIndex`, `cancelHardwareSeedCopy` at
  `:194–230`, `:2194–2230`).
- **U6 (unlock form admission/quick-unlock):** still per-host —
  `ui/src/androidMain/.../ComposeDialogViews.kt` (`AuthenticationComposeView` local state),
  `desktop-compose/.../ComposeMain.kt` (1,973 lines of busy/hardware/restore routing), and
  `ComposeUnlockHost.swift:33–124`.
- **U1/U4:** `EditorSubmissionFlow` (ui-contract) and `PortablePayloadImportController` adopted by
  Android/desktop; iOS editor completion uses `EditorSubmissionPresentation`. Host result handling
  and failure/retry review remain open per the ownership review.

**Should be:** the semantic state machines move to `:ui-contract` (as U1/U4 began); hosts keep only
capability facts (foreground, device attached, prompt results).

## Guard drift observed while verifying (pre-existing, one-line causes)

These source guards fail at this revision because recent sharing refactors moved literals to their
shared owners and the pins were not updated. They are not caused by this audit; they should be
re-pinned to the delegation targets:

- `test_cross_build_second_pass.py::test_the_per_kind_secret_limits_match_kotlin` — expects
  `4 * 1024 * 1024` in `EntryRecord.kt`; the limit is now `CredentialMaterialCodec.MAX_PASSWORD_BYTES`.
- `test_tag_editor_retirement.py` — expects `const val MAX_PIN_CHARS = 128` in `OtpInputLimits.kt`;
  it now aliases `PortableInputLimits.MAX_PIN_CHARS`.
- `test_desktop_email_support.py` — expects an inline `Entry.OTPType.PASSWORD` filter in
  `EntryDraft.kt`; the rule moved to `EntryDraftEditPolicy`/`EntryDraftCodec`.
- `test_gui_source_audit.py` — `gui-source-inventory.json` is a stale snapshot (831 vs 833 files).
- `test_documentation_accuracy.py` — `docs/README.md` omitted `code-sharing-follow-up-2026-12-15.md`;
  fixed alongside this document.

## Deliberately not shared (correct as-is)

- Native capability bridges: YubiKit transport (the approved Swift exception, once reduced to a
  bridge), NFC/USB-C/CoreNFC/CryptoTokenKit, camera capture (`QrCameraScanner`, `IosQrImageReader`,
  `ZxingQrDecoder`), file pickers, SAF/DocumentFile/NIO atomic stores (`desktop/storage`,
  `AutomaticBackupPruner`), KeyStore/Keychain/biometric prompts, notifications, platform schedulers
  (`HandlerTimerScheduler`, `AwtScheduler`), OS clipboard calls, and platform text/collation
  provision (`EntryTextPolicy` implementations).
- Generated, generator+guard-pinned mirrors (`ThumbnailCatalog.swift`, `IosHostPalette.kt`) as
  transitional artifacts until the Swift package retires (tracked under S2).
- Wire allowances with genuinely different contracts: journal-recovery `16 MiB + 1024`, SSHBoss
  framing overhead, email/editor field caps with distinct payload meanings.
- Android/desktop controller concurrency shapes for import/restore handoffs: the earlier audit's
  rationale (different authority, cancellation and secret-cleanup semantics) still applies; U1/U4
  common owners shrink this surface over time rather than justify a premature extraction.

## Suggested order

1. Small shared-owner moves with existing test harnesses: S3 (converge JVM list path on
   `EntryListPolicy`), S4 (shared SSH copy-choice), S5/S6 (alias one rule each), S2's
   `HardwareUnlockEnvelope` into `:shared-domain` with golden vectors for both hosts.
2. S1 in slices along the existing cutover inventory: replace Swift orchestration with
   `:shared-domain` executors and Kotlin `iosMain` adapters (`ui-model`-equivalent), then retire
   `OfflineOTPKit` (S2 mirrors disappear with it).
3. U5/U6 state-machine extraction; close the U1/U4 cross-host review items.

## Verification and limits

- `python3 scripts/check_shared_boundaries.py`, `python3 scripts/check_build_inputs.py`,
  `git diff --check` — passed at the audited tree.
- The Python guard suite was run file by file (venv with PyYAML): all files pass except the five
  pre-existing drifts listed above (`test_cross_build_second_pass`, `test_tag_editor_retirement`,
  `test_desktop_email_support`, `test_gui_source_audit`, `test_documentation_accuracy`).
- No Gradle, Java, Kotlin/Native, Swift, Android or iOS build/test run: this environment executed
  source inspection and Python guards only. Counts and "should be" claims are ownership findings,
  not build or device evidence.

## Implementation follow-up (same day)

The bounded fixes below were implemented and validated in the sandbox after the audit. They close
S3–S7 and the guard drift; the large migrations (S1, S2 package retirement, U5/U6) remain open
program work.

- **S3 — one entry-list policy.** `EntryListPolicy` gained `compareFor(sortMode, a, b)` and now owns
  the pairwise ordering rule its `visibleIndices` uses. `core`'s `EntryList.getFilteredEntries` and
  `sortEntries` delegate search, ordering and stability to that policy (the four private comparator
  classes are deleted), and `EntryListPresentation.categoryOf` delegates to `EntryListPolicy.category`.
  The JVM supplies only `TextCollation.entryTextPolicy()`. Production Swift already routed category
  through the shared policy (`SharedEntryListAdapter.category`); the kit's `EntryCategory.of` is a
  legacy-test oracle only. Behavior is unchanged: the JVM suites pass against the delegation.
- **S4 — one SSH copy-choice owner.** New `shared-domain/.../SshCopyPolicy.kt` (`SshCopyField`,
  offer order, non-empty presence rule, value mapping), beside `EmailCopyPolicy`. The JVM
  `View/SshCopyPolicy` is now a typealias + forwarding facade; the Android picker passes stored
  material (its private `isNotBlank` presence rule becomes the shared `isNotEmpty` one, matching the
  common surfaces and desktop), the desktop copy menu maps the shared choices to its own vocabulary,
  and `VaultOperationSurfaces`' two SSH row sets derive from the policy.
- **S5 — one clipboard-expiry bound.** New `shared-domain/.../ClipboardPolicy.kt`
  (`EXPIRY_MILLIS`/`EXPIRY_SECONDS`); `ExpiringClipboard.DEFAULT_TIMEOUT_MILLIS` and
  `PortableClipboardPolicy.expirySeconds` are aliases of it.
- **S6 — one usage-stamp rule.** New `shared-domain/.../UsageStamp.kt` (`isValidStamp`,
  `nextFrequency`); `core`'s `EntryUsage` and shared `EntryCommitAdmission` both take their
  decisions from it. An impossible frequency now refuses the whole stamp on the JVM path too, as it
  already did on the document path.
- **S7 — orphaned tap state machine removed.** `core`'s `View/TapSequenceController` and its test
  had no production caller since the Compose cutover (`combinedClickable` disambiguates taps;
  `VaultPresenter.dispatchTap` owns the tap-mode policy). Deleted, and the issue-#39 regression
  guard now pins the live coverage (`SharedVaultRenderer` click wiring + `VaultPresenterTest`).
- **Guard drift fixed.** The four stale pins now check the current owners
  (`CredentialMaterialCodec` per-kind limits, `PortableInputLimits.MAX_PIN_CHARS` alias,
  `EntryDraftCodec.offerableKinds` allowlist, regenerated `gui-source-inventory.json`), and the
  guards pinned to the refactored shapes (`test_android_ssh_copy`, `test_clipboard_lease`,
  `test_entry_collation`, `test_issue39_regression_coverage`, `test_cross_app_feature_parity`,
  `test_otp_timing`, `test_ssh_connection_fields`, `test_ios_app`) were re-pinned to delegation at
  the boundaries and literals at their shared owners.

Sandbox validation at this revision: `scripts/kotlin-sandbox/compile-core.sh` **438 passed**
(438/438, down from 443 by exactly the five deleted tap-state-machine tests);
`scripts/run-jvm-tests.sh` **459 passed** (464 minus the same five);
`scripts/kotlin-sandbox/run.sh` — all phases green, **contract tests 434 ran, 0 failed** (up from
427 by the seven new shared-policy tests), all **466** artwork marks still parse and rasterize. The
Python guard sweep passes file by file with zero failures, and
`check_shared_boundaries`/`check_build_inputs`/`git diff --check` pass. As above: no Gradle,
Kotlin/Native, Xcode, Android or device run happened here; these are sandbox JVM and source-guard
results only.

Still open after this follow-up: **S1** (iOS orchestration/adapters to Kotlin — the cutover
program), **S2** (OfflineOTPKit mirrors, including `HardwareUnlockEnvelope`, die with the package
retirement; each remains parity-guarded until then), and **U5/U6** (hardware progress shell and
unlock form state extraction).
