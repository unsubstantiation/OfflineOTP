# Shared presentation consolidation — 2026-11-20

## Acceptance rule

Common code owns screen/dialog schemas, widget assembly, field order, input policy,
selection rules, navigation decisions and operation completion. Platform code may
adapt native capabilities, lifecycle/window attachment, resource lookup, typed
storage and model snapshots. Calling a common widget from a native form builder
is **not** enough to meet this rule.

## Changed in this pass

| Flow | Common owner | Remaining native responsibilities |
| --- | --- | --- |
| Search-field editor | `SearchFieldsFlow` delegates to the existing `PortableVaultController` operation. `VaultPreferenceSurfaces` owns the catalog. `PreferenceChecklistSurfaceContent` owns rendering. | Android resource and typed preference adapters, session/slot admission and window attachment. Desktop storage/session adapter and filter refresh. Portable/iOS retains its existing operation controller and uses the same renderer. |
| Panic response / backup broadcasts | `BooleanSettingsKind.PANIC` / `BACKUP_BROADCASTS`, common checklist flow and explicit native-effect result | Android resource-array conversion, allowlisted string-set storage and notification-permission capability. Saving never executes panic actions or schedules backup work. |
| Screen privacy | `BooleanSettingsKind.SCREEN_PRIVACY`, `BooleanSettingsFlow`, common checklist renderer | Android policy snapshot, atomic typed preference write, screenshot-window policy application |
| Accessibility/autofill protection | `BooleanSettingsKind.INPUT_PROTECTION`, same common workflow and renderer | Android policy snapshot and atomic typed preference write |
| Vault behavior | `BooleanSettingsKind.VAULT_BEHAVIOR`, same common workflow and renderer | Android preference snapshot/write; native effects remain capability-owned |
| Portable desktop/iOS appearance | `AppearanceFlow` / `AppearanceSubmission`, existing common pair validation and `AppearanceFlowContent` | Native atomic storage, lifetime/session/window checks, then platform theme publication after accepted completion |
| Android locale/theme choices | `ChoiceSettingsKind` / `ChoiceSettingsFlow`; same eligibility in overview and dispatch; common recreation effect for changed values | Native resource/typed preference conversion, suppression of synchronous listener recreation during persistence, and window recreation after accepted completion |
| Single/double tap actions | `ChoiceSettingsKind`, `ChoiceSettingsFlow`, `ChoiceSettingsFlowContent` | Android enum/resource catalog conversion, atomic typed preference write and window/session admission |
| Standalone reveal timeout | `NumericSettingsSchema.REVEAL_TIMEOUT`, `NumericSettingsFlow`, `NumericSettingsFlowContent` | Android resource lookup and typed preference/session/window adapters |
| Backup-password source / legacy removal consent | `BackupSourceFlow`, semantic choices, stage-bound consent and `BackupSourceFlowContent` | Android typed preference reads/atomic writes, full-vault-copy capability validation and localized resource lookup |
| Automatic-backup mode | `ChoiceSettingsKind.AUTO_BACKUP_MODE` and common option-readiness policy | Android resource/enum conversion, encrypted-backup-readiness capability and typed preference storage |
| Backup retention | Same common choice flow; offered retain counts live in `AutomaticBackupRetention.KEEP_CHOICES` | Android resource catalog and typed preference conversion; no backup deletion is performed by this form |
| Card-display | `CardDisplayFlow` / `CardDisplaySubmission`, common field mapping and `CardDisplayFlowContent` | Android storage/resource/window adapters; desktop atomic selection/slot/presenter adapters; iOS map-to-preference storage. Atomic selection I/O only; partial-write overloads retired. |
| Auto-lock | `AutoLockFlow` / `AutoLockSubmission`, portable controller admission/completion and `AutoLockSurfaceContent` | Android atomic preference conversion/window attachment; desktop slot/storage/timer capabilities; iOS atomic preference storage and separate timer publication. All recheck the old deadline before activation. |
| Backup file options | `BooleanSettingsKind.BACKUP_FILES`, same common workflow and renderer | Android preference snapshot and atomic typed preference write |

Common submission owners refuse stale authority, invalid selections and repeated
completion. Persistence failure keeps the edited form open for retry. Programmatic
Android host dismissal revokes the common operation, including lock/replacement.
Desktop composition disposal revokes its search operation. No new compatibility
or alternative native form implementation was added.

## Still open — not a completed whole-app migration

The follow-ups below supersede the original settings-only inventory. Settings search,
Boolean/choice/numeric forms, appearance, backup credentials/source, authentication and
encryption choices, reset consent, progress and preference-transfer owners have been
moved, but remain uncompiled. This is **not** evidence of a complete application migration.

Concrete remaining ownership work:

- `HardwareKeyActivity`: HOTP/enrollment/removal consent now has a common operation owner;
  transport progress/result paths still need migration; account-tap routing now uses the
  common `HardwarePageAction.command` policy; rename/delete
  admission, retirement-before-transport sequencing and completion wording now have a common owner.
  Native transport and byte/key ownership remain adapters, not removal targets for apparent parity.
- `ComposeVaultHost.swift`: native hardware async orchestration and some entry/action
  summaries still mix native facts with presentation decisions. Common card policy/action
  projections now cover the overlapping row rules, not every action-sheet or editor route.
- `ComposeMain.kt`: common `VaultModalNavigation` now sequences top-level entry/settings
  replacement, and `VaultTransferNavigation` gates all 14 explicit transfer launches. Nested
  editor overlays and hardware launches now also delegate admission/replacement to common owners.
  Picker wording and operation-specific transfer controllers still require cross-platform review. Leaf rendering alone does not close this.
- Desktop plaintext export selection/confirmation/preparation/completion now delegates to common
  `PlaintextExportFlow`; iOS archive/password exports now require common snapshot-bound disclosure.
  Ordinary import/restore lifetimes, other export families and native task delivery still require
  cross-platform consolidation; native worker/share handoff is not proof of a saved export.
- Setup validation and wizard rendering are shared; first-run restore installation now delegates
  to `FirstRunRestoreExecution` on all three hosts. Retained Android decode/setup task routing,
  ordinary restore lifetimes, and hardware-backed credential routing still need a complete trace.
- Card-display/auto-lock and newly added Swift/Kotlin APIs need compilation and lifecycle
  verification when permitted. Tests/specifications added here remain unrun.

Do not describe the application as fully shared until these routes have been traced and
moved. Preserve native security/atomicity boundaries, Android biometric enrollment and
Windows typography requirements. No new builds/tests/workflows are authorized here.

## Evidence and limitations

Added common flow tests and source-ownership guards, and updated the sandbox callers
for the new common-backed Android window adapters. These tests have **not** been run.
No builds, test commands, CI workflows, commits or pushes were performed for this pass.
Source syntax/delimiter and resource-reference inspection is not compiler or runtime
validation, nor proof of complete GUI parity.

### Auto-lock follow-up

Added unrun common regressions for custom durations, retry, rejected selections,
throwing writes and revocation during persistence. iOS persistence and timer publication
are separate capabilities; Swift no longer decides submission outcomes. Existing source
ownership guards were updated to require that delegation. Source-only `git diff --check`
passed; no builds, tests or workflows were run for this follow-up.

### Card-display follow-up

Android's two entry points no longer close/reopen on failure or own save-outcome
branching. The common flow retains the edited selection and controls retry, validation,
single-use completion and authority checks before/after writes. Desktop's production
Compose attachment uses the same flow with disposal revocation. iOS card-display save
execution delegates to `CardDisplaySubmission`; native storage no longer reloads live
preferences before common completion accepts the result. The portable renderer writes
its draft through `CardDisplayFields`, rather than maintaining another field list.

Added unrun regression coverage for failure/retry, invalid values, capability-preserved
fields, revocation and throwing/reentrant writes. Updated affected source guards.
`git diff --check` and Python AST parsing are source-only inspections, not test results.

### Desktop partial-save retirement

Removed the desktop card-display cascade and all layout-only/partial-selection save
overloads. The adapter now accepts a complete typed snapshot and one mandatory atomic
writer; it no longer owns exception-to-error or retry policy. Migrated existing desktop
coverage to full selections while retaining persistence-before-publication, field/enum
round-trips, failure, dismissal, replacement, expiry and locked-session assertions.
Reentrancy coverage now targets before-write and during-write revocation explicitly,
rather than depending on the number of admission checks.

Both desktop settings slots now capture session generation at **open**, not lazy flow
creation. Added unrun key-replacement regressions for both eager and lazy flow creation,
plus successful card-display writes that expire or close their owner before publication.
No builds, tests or workflows were run.

The shared card-display leaf also has a single required complete-selection callback.
Removed its unused layout-only and partial-display callback fallbacks; the one remaining
caller is the common `SettingsSurface` owner. Source guards now forbid their return.

### Tap-action and backup-retention follow-up

Replaced Android's three route-owned single-choice forms with `ChoiceSettingsFlow`.
Common code owns semantic options/order, whole-catalog validation, selected draft,
invalid-index refusal, generation admission, exceptions, retry and single-use completion.
Malformed/missing/extra resource catalog values cannot become saveable choices, and an
unknown imported value remains unselected instead of silently defaulting to index zero.
The retention choices now have one domain owner consumed by both the UI schema and
native writer. Native resources retain their translations and the backup-retention warning.

The shared single-choice leaf now accepts busy/error state. Failed writes retain the
selected draft instead of closing the form; disposal revokes its common operation.
Added unrun common regressions for every offered semantic value, catalog ordering and
malformation, unknown stored values, exception/failure retry, authority revocation and
reentrant writes. Updated the sandbox callers and affected ownership guards.
No builds, tests or workflows were run.

### Standalone reveal-timeout follow-up

Moved numeric editor bounds, strict parsing, validation, draft, retry and single-use
completion out of the Android window/Activity into `NumericSettingsFlow`. The existing
standalone editor policy remains 5–60 seconds; this is not a change to card-display's
broader imported/custom timeout vocabulary. The typed Android writer consumes the
same common editor schema rather than independently reading range resources.

The shared numeric leaf supports retaining input on submission for preference editors;
the HOTP counter path keeps its previous clear-on-submit default. Failed preference
writes now keep the exact submitted text and show an error on the same form. Added
unrun common tests for bounds, invalid/overflow text, exact draft retry, exceptions,
revocation, duplicate completion and reentrant writes. Migrated the existing sandbox
numeric adapter checks rather than deleting them. No builds/tests/workflows ran.

### Android appearance follow-up

The locale, theme-mode, manual-theme and automatic-black routes now use the same common
choice operation as tap/retention. Their semantic value catalogs/order, route identities,
eligibility and changed-value recreation effect live in common code. The overview and
native dispatch admission consume the same eligibility policy rather than maintaining
separate SDK/theme-mode branches. Native labels still come from the existing resources;
added unrun source guards pin the common wire vocabularies to the resource catalogs.

Android's synchronous appearance preference-listener callback is suppressed only during
the native write scope, with a finally reset. After common completion accepts a changed
value, the native host closes its window then performs the common-requested recreation.
Unchanged values do not request recreation; failed/stale writes do not report a success.
External preference changes retain the native listener's prior behavior. The existing
sandbox coverage was migrated to the real language catalog (the synthetic Thai choice
was never in the app's resource catalog), and still checks cancellation and obsolete
navigation without treating legitimate appearance recreations as navigation failures.

Added unrun common eligibility/route/effect cases and source ownership guards. Android
appearance is migrated; the broader security/transfer/setup/hardware routes are
**not** thereby declared consolidated. Portable appearance migration is recorded below.
No builds, tests or workflows were run.

### Portable appearance follow-up

Desktop and iOS now delegate appearance-pair persistence/completion to
`AppearanceSubmission`. Desktop uses a dialog-owned `AppearanceFlow`, preserves failures
for retry, binds its port to the generation and slot at opening, and revokes the operation
on disposal/replacement. It no longer closes unconditionally after a failed write.
The desktop writer now persists the theme/black-auto pair in one atomic batch, not two
independent writes; fixed themes clear the system-only black-auto flag via common policy.

Swift's preference switch no longer owns appearance save outcomes. Native appearance
persistence is separate from live publication. The host publishes only after common
completion accepts the result, then reopens the settings page. Publication reads only
the appearance pair and does not reset the old inactivity deadline. Shared appearance
rendering now propagates busy state alongside the retained error/draft.

Added unrun common regressions for normalization, pair policy, invalid values, retries,
exceptions, revocation/replacement and reentrant submission, plus desktop and iOS atomic
storage/publication regression cases and source ownership guards. No builds, tests or
workflows ran; Kotlin/Swift compilation and runtime behavior remain unverified.

### Panic and backup-broadcast checklist follow-up

Moved both remaining policy checklist schemas into `BooleanSettingsKind`. Native policy
keys now derive their allowed wire values from the common schema rather than repeating
the allowlists. Android resource-array conversion refuses missing/duplicate/foreign
catalog values; invalid catalogs expose no saveable snapshot. Shared field order and
selection validation no longer depend on resource order. Empty selections remain valid.

Native save callbacks receive common effect requests: screenshot policy refresh only
for screen-privacy saves, and notification permission only after an accepted encrypted-
broadcast selection. Failed/revoked saves and clearing a selection request no permission.
Saving panic responses still only configures future actions; it never wipes data or
schedules anything. Failed writes now retain the checklist for retry.

Also rechecked authority after potentially reentrant authorization callbacks, keeping
submission busy until the post-write check completes. Added unrun schema/effect,
failure/retry, revocation and reentrant-admission regressions; migrated existing sandbox
policy checks and updated source guards. No builds, tests or workflows were run.

### Automatic-backup mode follow-up

The automatic-backup mode route now attaches the common choice flow, without an
Activity-owned form, readiness gate, index-to-enum mapping or completion branch.
Common schema owns the `off` / `new_entries` / `all_edits` vocabulary and enabled options.
Off remains selectable with missing prerequisites. Enabling rechecks native encrypted-
backup readiness and live authority at submission; the typed native writer consumes the
same common policy at its storage boundary. Configuring a mode does not schedule work.

Common rendering chooses the prerequisite explanation versus the normal introduction,
retains failures for retry, and disables unavailable choices. The native adapter supplies
only resource strings/catalogs, capability snapshots and storage conversion. Submission
stays busy through authority/readiness callbacks, including post-write admission, to
refuse reentrant saves. Added unrun readiness loss/retry/off, callback revocation and
reentrancy cases, and migrated existing sandbox/ownership coverage. No builds, tests or
workflows ran.

### Backup-source and legacy-removal consent follow-up

Source selection and removal confirmation now belong to one `BackupSourceFlow`, not
successive Activity-owned dialogs. Common code owns the three choices/order, explanatory
wording, stage transition, deletion consent, authority admission, failure/retry and
completion. One native host stays attached across both stages; cancellation/dismissal
revokes the whole operation. A normal selection cannot smuggle removal consent, and an
old confirmation cannot change a newer form/session. Capability-read failures fail closed.

The Android adapter reads only the selected source and whether plaintext legacy storage
exists; it never reads the password into common code. Native persistence rechecks consent
at its single atomic preference-write boundary and does not remove the wrapped credential.
Vault-copy capability checking and temporary snapshot wiping remain native. Failure keeps
the selection/consent form open with the existing migration/removal guidance; selecting a
source still does not execute or schedule a backup.

Added unrun common cases for explicit consent, cancellation, every source, invalid indices,
retry/exception, capability failure, revocation, stale confirmation and reentrancy. Existing
sandbox tests were migrated rather than removed, including preservation of wrapped secrets
and stale-confirmation refusal. Updated source ownership/wiring guards. No builds, tests
or workflows were run.

### Separate backup credential follow-up

`BackupPasswordFlow` now owns blank-clearing/matching/bounds/Unicode admission,
opening-session authority, reentrancy exclusion, retry guidance and single-use completion.
`BackupPasswordForm` and `BackupPasswordFlowContent` own the common ephemeral pair,
labels and form assembly. A failed native write leaves the fields available for retry;
completion and every tracked host dismissal clear them. Android only translates resources,
wraps/persists credentials under the mutation lock, and protects the actual dialog child
against accessibility/autofill according to settings. No credential is preloaded, logged,
or serialized; immutable JVM/native strings cannot be guaranteed zeroized.
The editor does not select a backup source or execute a backup.

Added common policy/lifetime/retry/reentrancy regression specifications and migrated
Android source/sandbox ownership guards. These remain **unrun**, as do builds. Broader
security, vault projection, transfer/setup and hardware consolidation remains incomplete.

### Special-features choice follow-up

The `specialFeatures` route now resolves through `ChoiceSettingsKind.SPECIAL_FEATURES`.
The common schema owns the disabled/enabled semantic values, ordering and explanation;
`ChoiceSettingsFlow` owns admission, selection, retry and completion. The Activity no
longer assembles a separate form or closes before persistence. Android's choice adapter
only converts translations/Boolean preferences and performs the session-checked write.
This selection does not reset the KeyStore or change screenshot policy by itself, and
never requests appearance recreation. Added a targeted common retry/single-use regression
and migrated sandbox/source guards; also added common backup-password form cleanup and
retry specifications. No builds or tests were run.

### Biometric-disable confirmation follow-up

`BiometricDisableFlow` now owns confirmation availability, common words, opening-session
admission, busy/reentrancy exclusion, retry and single-use completion. Its port exposes
only disable capabilities, never enrollment. The common renderer owns confirmation and
failure presentation; Android attaches it with tracked-host authority and translates
resources. The native adapter performs existing KeyStore revocation under the mutation
lock and checks the enabled/stored-key state before reporting completion. A failed or
partial operation remains retryable, including if its first attempt already turned off
the preference. Native deletion implementation and unlock/setup enrollment are unchanged;
this is not device-level proof of OS key deletion or preference durability.

Added unrun common lifecycle/retry/reentrancy specifications and migrated sandbox/source
guards. No builds, tests or workflows were run. Other security workflows, vault projections,
transfer/setup and hardware routes still need consolidation.

### Authentication selection follow-up

`AuthenticationSelectionFlow` now owns semantic method ordering, catalog validation,
password-encryption compatibility, device-lock readiness, selected/error state, lifetime
admission and single-use next-step handoff. Invalid choices remain open for correction;
device readiness is rechecked on submission and capability failures do not enable it.
The common renderer owns the form and error presentation. Android only converts the
legacy translated catalog/native enums, reads OS/session capabilities, attaches the host,
and dispatches accepted actions to native credential execution or common password entry.
The existing credential-change task still enforces its storage/security boundary; its
asynchronous workflow and password-entry policy have not yet been consolidated here.
Encryption-change, reset and other remaining routes are not claimed complete.

Added unrun semantic, compatibility, lifetime, capability and reentrancy regressions;
migrated the sandbox host cast and added ownership guards. No builds/tests/workflows run.

### Encryption choice and warning follow-up

`EncryptionSelectionFlow` and its common renderer now own the method catalog/order,
portable-vault restrictions/explanation, password prerequisites, choice-to-warning
transition and session-bound single-use consent. Prerequisites and portable status are
rechecked before warning consent produces a handoff. Invalid prerequisites retain the
form for correction; dismissal revokes consent. No secrets or keys cross the common port.
Android only converts catalogs/capabilities, attaches the host and dispatches accepted
handoffs to native authentication/encryption execution. The separate Activity-owned
warning form is removed. Native async task execution/reset and broader vault, transfer,
setup and hardware consolidation remain outstanding.

Added unrun semantic/restriction/consent/lifetime/reentrancy regressions and source guards;
migrated sandbox attachment. No builds, tests or workflows were run.

### KeyStore-reset confirmation follow-up

`KeyStoreResetFlow` owns special-feature eligibility, encryption-specific warning
selection, opening-session checks and single-use destructive-action consent. It rechecks
special-feature opt-in and encryption identity before issuing a handoff. Changed settings
retain the warning with guidance to close/reopen; cancellation revokes consent. Android
only translates native state/resources and attaches the common confirmation before
executing the accepted reset. Actual key/database deletion and asynchronous security
execution are unchanged native work, not claimed consolidated by this pass.

Added unrun common warning/eligibility/session/reentrancy specifications and migrated
source/sandbox guards. No builds, tests or workflows were run. Whole-app consolidation
remains incomplete, including security task orchestration and vault/transfer/setup/hardware.

### Password-pair admission follow-up

Introduced domain `PasswordPairPolicy` as the single matching/bounds/well-formedness
predicate used by native credential admission and common authentication/backup password
presentation. Authentication entry now references the common `AuthenticationPasswordPolicy`
rather than assembling its validation rule in the Activity. Backup keeps its distinct
explicit empty-pair clearing capability; authentication still requires a nonempty pair
at the shared minimum. No trimming/normalization is performed. Native writer validation
remains in place and delegates to the same domain predicate with its configured bounds.

This pass consolidates admission, not the remaining authentication password shell,
async credential-task orchestration or setup validation/error mapping. Added unrun
boundary/Unicode/empty-clear regression specifications and migrated source guards.
No builds, tests or workflows were run.

### Authentication-password form follow-up

`AuthenticationPasswordEntry`, `AuthenticationPasswordForm` and their common renderer
now own admission, labels/field assembly, transient pair/visibility, single-use handoff
and cleanup before native credential work. The Activity-owned configurable secret-form
builder is removed. Android only supplies resource/session capabilities, attaches the
form and protects the real dialog child against accessibility/autofill according to
settings. Host dismissal and common composition disposal both revoke/clear the form.
Passwords are not preloaded, logged or saved; immutable strings cannot be zeroized.

Native credential-task execution/result orchestration remains outstanding, not claimed
shared by this handoff pass. Added unrun admission/cleanup/lifetime tests and migrated
source guards without removing the failed-backup-write checks. No builds/tests/workflows.

### Security operation outcome presentation follow-up

`SecurityOperationPresentation` owns the credentials/encryption outcome-to-GUI plan:
key-publication permission, settings refresh and semantic feedback (including internal
backup failure). Android callbacks convert native outcomes, apply that plan and translate
its vocabulary; the busy title/message now use that common vocabulary too. Existing
success-without-key behavior and credential-success feedback behavior are preserved.
This projection holds no native keys/passwords/tasks. Native task/session lifetime checks,
transaction execution, progress-host lifecycle and asynchronous orchestration remain in
their current adapters and are not claimed fully consolidated by this pass.

Added unrun exhaustive outcome specifications and source ownership guards. No builds,
tests or workflows ran. Broader vault/transfer/setup/hardware work remains incomplete.

### Security progress/navigation follow-up

`SecurityTaskProgress` now owns busy/navigation admission, idempotent modal attachment
requests and terminal teardown. Losing a window never means task completion. Attachment
identities prevent an old window's late dismissal from detaching its replacement. The
common renderer owns non-cancellable progress modality and common wording identities;
Android executes attach/detach effects and applies common navigation state. Lock/destroy
close the common owner so late busy/idle notifications cannot reopen it. Native task
execution, callback scheduling and credential/encryption orchestration remain outstanding.

Added unrun busy/idle/window-loss/stale-dismissal/teardown regression specifications and
source ownership guards. No builds, tests or workflows run; broader consolidation is
still incomplete.

### Credential task lifetime follow-up

`CredentialsChangeFlow` now owns semantic credential-change admission, one-active-request
policy, identity-only tickets, session-bound result publication and terminal revocation.
Duplicate/stale callbacks cannot consume newer requests. Capability callbacks cannot
reenter admission/completion; no passwords/keys are retained by the flow or its tickets.
Android retains native task handles/scheduling/disposal, progress attachment and native
key effects, applying only an accepted common completion plan. Creation/start failure
releases the common request with failure feedback. Outcome disposal now uses `finally`.
Native encryption-task/picker orchestration and other platform routes remain outstanding.

Added unrun request/retry/reentrancy/session/stale-result specifications and migrated
ownership guards. No builds/tests/workflows ran; whole-app consolidation is incomplete.

### Encryption authentication handoff follow-up

`EncryptionAuthenticationFlow` owns pending-generation state, same-session restoration,
launch-failure release, cancellation/failure decisions and single-use result admission.
Duplicate/stale/unauthorized picker results cannot request another derived-key read.
Only the requested password-encryption target is accepted rather than parsing an arbitrary
returned enum into a new operation. Android retains Intent conversion, the derived-key
capability and native task start. Key wiping now runs in `finally`, including if startup
throws. Lock/destroy revoke pending admission. No key/password is persisted by the flow.

Added unrun restoration/result/target/lifetime specifications and source guards. No
builds/tests/workflows ran. Native encryption task execution/orchestration and broader
vault/transfer/setup/hardware consolidation are still incomplete.

### Independent security progress sources correction

Source review found that credentials execute outside the retained encryption-task host.
That host emits idle on resume when it has no retained task, even while a credential task
is active. A single busy Boolean could therefore hide progress and enable navigation too
early. The common owner now tracks credential/encryption sources independently and
requests idle/navigation only after the last active source finishes. Android reports
source identity; it no longer combines those decisions. Repeated idle notifications from
one source cannot clear another source. Window-loss and teardown semantics are retained.

Added unrun interleaving/completion-order/window-loss regressions and ownership guards.
No builds/tests/workflows were run; this finding is from source review, not reproduced
runtime evidence. Broader consolidation remains incomplete.

### Pending preferences export workflow follow-up

`PreferencesExportFlow` now owns prepared-byte lifetime, session/revision admission,
one-shot destination save, reentrancy exclusion, cleanup and semantic completion
feedback. Cancellation/lock/disposal revoke pending writes; bytes are cleared on stale
handoff, failed/successful writes and exceptions. Android only serializes its native
settings, launches the picker and supplies guarded URI I/O/translated feedback. Export
payloads redact diagnostics and are never persisted as UI state. The disclosure form and
other clients' preference workflows still require consolidation; no whole-route parity
claim is made. Added unrun lifetime/cleanup/reentrancy specs and migrated sandbox/source
guards. No builds, tests or workflows ran.

### Preferences export disclosure follow-up

`PreferencesExportDisclosure` now owns warning composition, saved-password capability
admission and opening-session single-use consent. Capability loss cannot silently turn
an explicit secret-export request into a public-only export; public-only export remains
available. The common renderer binds that state to the existing common checkbox form;
Android only translates its disclosure paragraphs, reports codec support and attaches
the host. The Activity no longer assembles warning text or performs consent decisions.
Dismissal revokes admission, including stale host callbacks. Other clients' preference
workflow owners still require consolidation; shared-dialog use alone is not parity.

Added unrun capability/lifetime/consent specifications and migrated sandbox/source guards.
No builds/tests/workflows ran; whole-app consolidation remains incomplete.

### Shared lifetime exception-safety correction

Source review found two capability-exception gaps in newly consolidated lifetimes.
Post-serialization authorization exceptions could strand an export payload outside its
owner, and a credential-completion capability exception could leave admission occupied.
Export capability reads now fail closed, with a temporary-ownership `finally` ensuring
all rejected prepared buffers are wiped. Credential admission/completion catches native
capability failures, rejects publication and releases the completed ticket for retry.
Both flows check their mutable revocation state *after* generation callbacks return, so
a synchronous close/clear inside the last capability callback cannot admit a stale result.

Added unrun capability-exception/generation-callback/cleanup/retry regression specifications
and migrated the source guard to the new check. No builds/tests/workflows ran. These
are source-reviewed fixes, not runtime verification or whole-app consolidation evidence.

### Preferences import confirmation/payload follow-up

`PreferencesImportFlow` now owns validated-preview metadata, opening-session admission,
confirmation, single-use apply, retry and byte cleanup. Preview is read-only. Apply gets
a detached buffer wiped in `finally`; cancellation/session replacement clears the owned
buffer without starting a write. Failed apply retains the validated payload for retry
and the common renderer displays guidance without disabling correction. Android retains
bounded file reads, codec/platform validation and session-checked preference storage.
Wrong-platform preview feedback remains specific. Successful metadata includes both
unknown and refused skipped keys. Native apply remains subject to its existing codec and
storage transaction semantics; no new atomicity guarantee is claimed.

Added unrun payload/retry/lifetime/reentrancy specs and migrated ownership guards. Other
clients' preference workflows and broader consolidation remain incomplete. No builds,
tests or workflows were run.

### Desktop preferences consent owner follow-up

Desktop preferences export now creates the same `PreferencesExportDisclosure` used by
Android, at the opening action rather than at a later render. Native capability reports
no saved-password support; common code owns the opt-in/session/single-use consent rules.
The common renderer supplies the existing resource-free English defaults. Replacement
and composition disposal revoke the owner. Picker/write adapters additionally capture
the accepted vault generation and disclosure identity so a nested native picker cannot
hand a destination to a different session or newer disclosure.

Desktop's existing exclusive-write/worker exporter remains native; this is not a claim
that its whole export lifecycle or iOS workflows have been unified. Added an unrun source
ownership guard and migrated defaults/parity guards. No builds/tests/workflows ran.

### iOS preferences transfer execution follow-up

`PreferencesTransferSubmission` now owns portable preference-transfer routing and the
begin/execute/complete sequence, using the existing common controller's validation and
completion effects. Swift supplies `SharedPreferencesTransferPort` for native codec/Data
access, presence and session authority. The host applies accepted completion effects;
it no longer switches export/import serialization inside its general preferences executor.
Export filenames come from the common submission vocabulary. Native Data/picker handling
and the older search/notice capabilities remain adapters; desktop/Android/iOS transfer
lifetimes are not yet claimed fully unified.

Added unrun routing/retry/reentrancy/revocation specifications and migrated iOS source
guards. No builds/tests/workflows ran; new Swift/Kotlin bridge APIs remain uncompiled.

### Vault card policy cross-platform follow-up

`VaultCardPolicy` now owns OTP classification/PIN requirements, previous-token visibility,
actual-step countdown eligibility, copy-content policy, revealed subtitle/counter labels
and portable card metadata. Both JVM and iOS projections delegate overlapping decisions
to it. Native adapters still obtain model facts and compute/read codes. This removes the
iOS stored-period countdown branch and aligns non-time-based entries with the JVM rule.
Previous codes are no longer projected while concealed; empty notes no longer advertise
copy. The structured-password/edit/action projections still require a complete audit.

Added unrun classification/countdown/visibility/copy/wording specifications and source
ownership guards. No builds/tests/workflows ran; Swift/Kotlin integration is uncompiled.

### Single card-command projection follow-up

Removed independently assembled JVM/portable action rows. `VaultCardCommandProjection`
now owns ordering, privacy/reveal visibility, copy enablement, optional native capabilities,
counter long-press admission and edit/email-detail eligibility. Adapters supply only facts,
callback availability and translated word lookup. Portable cards now expose a native
editor-support capability so iOS cannot advertise editing unsupported password layouts.
Reorder remains a capability: portable buttons and JVM drag need not invent each other.
Added unrun common command/privacy/capability specifications, retained the cross-host
order assertions and migrated lexical guards to the sole owner. No builds/tests/workflows.

### Setup and hardware presentation follow-up

`SetupCredentialPolicy` now owns the error priority for the common wizard and Android's
translation face; native setup no longer repeats bounds/Unicode/matching decisions.
The default dictionary retains its existing mismatch guidance for missing confirmation,
while Android translates the distinct common confirmation-empty identity.
`HardwareOathOperationPolicy` now owns iOS OATH consent gating and mutation/read completion
presentation, including invalidating account lists after mutation and choosing completion
wording. Native transport, clock/result/error facts and distinct mutation confirmation
remain capabilities. These extractions do not close the remaining native hardware
prompt/workflow ownership visible in `HardwareKeyActivity` and the iOS coordinator.
Added unrun setup-equivalence/error-priority and hardware consent/result specs. No tests,
builds or workflows ran.

### Transfer executor admission review

Portable preferences transfer now excludes reentrancy before *any* capability callback,
not only after a controller request exists, and rechecks authority before invoking the
native transfer. Added unrun callback/revocation specifications. Refreshed the GUI source
census (a lexical source inventory, not tests or a build) and replaced stale open-work
notes with concrete remaining native ownership paths. Whole-app completion is not claimed.


### Hardware consent workflow ownership

`HardwareConsentFlow` now selects consent wording identities, gates enrollment on both
password capabilities, binds consent to session generation (and HOTP account revision),
rejects reentrancy and revocation, and consumes accepted confirmation once. The common
`HardwareConsentFlowContent` selects and renders enrollment versus destructive/counter
confirmation forms. Android provides resources, live session/preferences facts, native
window lifetime and effects; it no longer selects these forms or enrollment prerequisites.
The obsolete enrollment-only Android form adapter was removed. Pending HOTP PIN ownership
and dismissal cleanup remain native and wipeable. Added common lifecycle/prerequisite
specifications and migrated sandbox coverage without executing it. Native completion/error
presentation, mutation prompts and other remaining routes above are not yet fully migrated.
No builds, tests or workflows ran.


### Account mutation and first-run restore follow-up

`HardwareAccountMutationFlow` now owns rename/delete one-use admission, account revision
and session binding, semantic rename validation, consent dismissal, retirement of stale
account selection before transport, and done/uncertain completion selection. Android supplies
live facts, dismissal/list retirement effects and device transport. Callback reentrancy and
session changes during handoff are rejected; native startup failure now releases staged PIN
input even if discovery never installs its asynchronous cleanup callbacks. Sandbox HOTP
coverage was migrated from the removed confirmation callback to the new consent adapter.
Added unrun common mutation ordering, invalid-name, revocation and reentrancy specs.

Desktop first-run restore now delegates capability and credential admission to
`PortableNewVaultRestoreInput.admissionError`, also used by the portable controller, rather
than checking only password mismatch locally. This includes the shared password baseline,
Unicode validity and backup format/password bounds. Restore error wording comes from the
common controller dictionary. Native decode/install/worker ownership has not been represented
as completed migration. Added unrun admission equivalence and priority specifications.
No builds/tests/workflows ran; all Kotlin and Swift changes remain uncompiled.


### Hardware routing/completion and concealed summaries

`HardwareOperationPresentation` now selects OATH interruption, result and code-copy status
from semantic outcomes. Desktop supplies transport facts, not result/cancellation sentences.
Canceled/failed HOTP calculations retain counter-advance uncertainty, and successful live
reads retain the existing quiet status. `HardwarePageAction.command` owns cached-code versus
calculate versus counter-consent routing for Android account taps; native code supplies
clock validity and executes the resulting command. Added unrun routing/outcome/copy specs
and migrated source ownership guards without dropping cancellation-warning coverage.

iOS entry summaries no longer populate hidden-label, private-key, SSH-password or password
column values while concealed. Common copy-command projection accepts explicit availability
facts, keeping concealed copy commands usable without retaining secret values in presentation
summaries. Revealed adapters retain value-derived availability. Column names/counts remain
available for metadata. Email detail redaction remains governed by its separate disclosure
capability. Added unrun common availability specifications. Swift bridge properties remain
uncompiled; this is not lifecycle/runtime verification or whole-app completion.


The portable first-run restore executor also excludes reentrant submission before querying
native capabilities, and rechecks generation/file/destination/permission before the native
effect. Added unrun capability-callback reentry and handoff-revocation specs. This preserves
the existing requirement that native adapters recheck actual file/location identity under
the mutation boundary; boolean file presence is not a replacement for that identity check.


### Local hardware removal lifecycle

`HardwareRemovalFlow` owns confirmation/removing/removed/failed transitions, generation-bound
admission, terminal completion selection and result wording on desktop and iOS. Android's
existing shared consent now hands off to the same removal lifecycle. Desktop retains worker
submission/cancellation and filesystem effects; iOS and Android retain synchronous native
record deletion and storage-side authority checks. No native success/failure phase machine
is retained. Desktop's legacy status names are read-only enum conversion for existing consumers.
Native cancellation closes the common flow so a late completion cannot publish success.
Added unrun common one-use/revocation/reentry specifications and migrated removal/wording
ownership guards. New Swift API calls remain uncompiled.

### Modal replacement and transfer launch ownership

`VaultModalNavigation` now owns top-level ephemeral entry/settings replacement on desktop:
create/edit/counter/PIN/delete, copy pickers, email details, auto-lock, appearance, layout and
search. Native code registers dismissal capabilities once rather than choosing a different
cleanup list at every opening site. The owner retires incompatible forms before clearing
feedback and opening the target, rejects callback reentry, and rechecks live generation and
authorization after each callback. Nested editor overlays are not falsely treated as replaceable
standalone forms; worker-backed operations retain their separate cancellation protocols.

`VaultTransferNavigation` now owns mutually exclusive launch admission for all 14 explicit
desktop backup/restore/URI/password/email/Thunderbird/SSHBoss/archive/preferences routes,
including launch exclusion throughout native picker nested event loops and shared ephemeral
form retirement. The host reports pending-operation facts once. Existing URI drafts may reopen;
other active transfers block new launches rather than being implicitly canceled. Native
picker-result and storage identity checks remain mandatory. This also prevents overlaps that
the older per-route checks omitted (for example password/archive/preferences exports versus
backup imports). Actual worker payload lifetimes are still operation-specific and are not
claimed unified by launch admission alone.

Added unrun common replacement ordering/disposal/reentrancy/session tests and a full transfer
admission matrix, plus source ownership guards. No builds, tests or workflows ran. Source
inventory and syntax/whitespace inspection are not compilation or lifecycle validation.


### Editor subnavigation and hardware launch follow-up

`EntryEditorTransitions` now owns which sub-actions retain a parent editor (manual QR and
metadata details) and which replace it (password/email details and deletion). Desktop routes
through `VaultModalNavigation.fromEditor`, preserving native request-identity admission before
cleanup. Common editor dismissal retires overlays before the parent and rejects stale editor
callbacks. Archive export from a password editor now uses common transfer launch admission;
rejected transfers do not first destroy the editor as the old native callback did.

`HardwareLaunchNavigation` now owns desktop enrollment/removal/copy/OATH launch exclusion,
form retirement and generation-bound callback admission. Transfer and hardware launch owners
exchange occupancy facts, including nested native launch windows, so neither silently starts
over another operation. Native controllers still own transport, cancel tokens, storage and
key/PIN buffers. Added unrun editor transition/overlay/revocation tests, hardware route matrix
and transfer-versus-hardware exclusion specifications; extended source ownership coverage.
No builds/tests/workflows ran. Cross-platform task/transfer lifetime migration is not claimed
complete by moving desktop launch/subnavigation ownership.


### First-run restore execution and native setup gate

`FirstRunRestoreExecution` now owns the first-run decode/validate/consent/install sequence
for desktop, iOS and Android's setup installer. It binds admission to live authority and an
empty destination, refuses duplicate/reentrant execution, validates count/uniqueness through
`RestoreWorkflow`, gates installation once, and releases native decoded payloads on all paths.
Native ports retain actual codecs, bytes/Entry objects, crypto/key derivation, scheduling and
atomic storage rechecks. Android's already-decoded setup handoff supplies validation facts;
its separate retained decrypt task remains a native boundary rather than being moved into a
Compose lifetime. Desktop still delivers/discards native loaded sessions on its UI executor;
iOS still reopens/adopts the created vault with its expected session authority and reports
recovery when persistence may have occurred. No success is inferred from an intermediate step.

Swift uses `SharedFirstRunRestorePort` for primitive native capabilities instead of sequencing
the common domain transitions itself. iOS direct creation now uses the shared setup credential
gate rather than Swift grapheme-count bounds and its own error priority. First-run restore
credential validation also delegates to that same gate after backup-specific validation.
Android's native installer rechecks task authority after key derivation and at metadata commit.
Added unrun first-run execution/count/duplicate/revocation/cleanup/reentry specifications and
setup/restore validation-equivalence coverage; migrated source guards to follow the common
executor without removing storage-boundary and restored-entry-visibility checks.

No builds, tests, workflows, commits or pushes ran. Kotlin/Swift integration remains uncompiled.
This does not claim completion of ordinary transfer task lifetimes or all native setup routes.


### Plaintext export lifecycle and iOS disclosure parity

`PlaintextExportFlow` now owns selection bounds/snapshots, confirmation, serializer reservation,
write admission and terminal outcomes. Desktop archive/password/email/Thunderbird/preferences
controllers retain file handles, model facts, codecs and worker handoffs; native status assignment
and native outcome-to-status policy were removed. Requests expose a read-only common phase.
Confirmation is reserved before native authorization/serializer callbacks can reenter; rejected
prepared bytes are wiped in common code. Native change callbacks are rechecked before starting
the worker handoff, and common generation binding rejects completion after rekey/revocation.
Existing native exclusive-write/worker zeroization remains intact. Direct preferences export
retains its prior lost-currency dismissal behavior rather than leaving a false FAILED notice.

Common `PlaintextExportPresentation` now decides selection versus consent/progress/result from
the common phase, not a host `takeUnless` plus native phase switch. The old constructor that let
hosts select that branch themselves is private. Sandbox cases were migrated to phase-driven
requests while retaining lazy candidate projection, callback identity and no-eager-effect checks.

The iOS archive/browser-password paths previously materialized and shared plaintext immediately
when a row was selected. They now open the common plaintext disclosure, then execute through
`PlaintextExportConsent` with native `SharedPlaintextExportHandoffPort` capabilities. Consent is
bound to generation and persisted revision; no native payload is materialized before confirmation.
Replacing/closing the disclosure revokes its callback and releases the preparation closure.
A native share-sheet handoff is explicitly NOT mapped to SAVED; common execution closes the
consent without inventing a successful save. Native Data is released by the port; immutable/COW
Data zeroization is not claimed. Disclosure text uses the same common notice vocabulary as desktop.

Added unrun common selection/reservation/reentrancy/revocation/byte-wipe/terminal-outcome and
snapshot-bound share-consent specs. Updated ownership guards and surface/cleanup vocabulary.
No builds, tests or workflows ran; Kotlin/Swift bridge and runtime behavior remain unverified.
Other ordinary transfer/import lifetimes are not claimed complete by these extractions.

## Ordinary restore preview and remaining plaintext disclosure

`RestorePreviewFlow` now owns ordinary read admission, retry, decoded-preview validation,
single-use confirmation/install admission and completion currency. Desktop encrypted restore,
iOS ordinary encrypted restore and Android's post-decrypt preview consume it rather than owning
phase/ticket sequences. Android's retained decrypt task remains a native execution boundary; its
storage transaction still independently checks the current merged count under the mutation lock.
iOS retains the matching source/format and decoded entries, plans against current entries before
install admission, and never decrypts a second file at confirmation. Native adapters retain payload
release and installation responsibilities. Added common specs cover stale tickets/sessions, retry,
reentry, invalid preview counts, merged-size bounds and single-use confirmation; these are unrun.

The iOS FairEmail/Thunderbird selection now transfers through common
`confirmEmailExportSelection` into revision-bound `PlaintextExportConsent`. Native serialization
is deferred until explicit disclosure confirmation, as for archive/password exports. Selecting
accounts is not treated as disclosure consent or successful generation. All four plaintext families
use the native handoff port; none interprets share-sheet presentation as a completed file save.

No builds, tests or workflows were run. Whole-app consolidation remains incomplete: generic file
import lifetimes, hardware/OATH sequencing and remaining editor/navigation ownership still require
review. These source migrations are not a runtime or Kotlin/Native bridge validation claim.

Generic desktop file imports now delegate read/retry/selection/install/completion state to common
`FileImportPreviewFlow`. Requests bind both session generation and native key identity; workers
retain only decoding/handoff capabilities. Selection admission happens before native entries are
split/transferred, preventing reentrant callbacks from installing the same entries twice. Failed
installation requires a new decode, stale completions cannot publish success, and empty generic
imports retain their prior zero-change semantics. SSHBoss candidate markers now use the existing
common formatter instead of desktop import/export copies. New lifecycle specs are unrun. Generic
worker dispatch-failure recovery and remaining non-desktop import integrations still need review.

Android's decoded restore preview no longer builds a separate checkbox confirmation with native
English count/mode/button copy. Its existing Compose adapter now accepts a decoded count and
confirmation capability and renders the same `TransferSurface.Restore` as desktop, including shared
merge/replace disclosure and localized `BackupDialogStrings`. The adapter adds no restore decisions.
The generic import desktop reentry specification now explicitly checks reservation of the outer
attempt before authority callbacks (nested admission is rejected), and an installer-reentry case
checks only one commit; no coverage was removed or executed. Added email selection-transfer specs
check single-use consent creation and revision/session rejection before serialization.

## Hardware command execution lifetimes

`HardwareOathCommandFlow` now owns ticketed read/calculate/rename/delete admission, bounded
password-length admission, busy state, stale-completion rejection, account-retirement decisions
and interruption/completion policy. Desktop OATH requests expose common read-only state instead
of native mutable busy/message fields. iOS derives OATH busy from the common command and releases
the previous listing before mutation transport begins. Android discovery operations consume the
same admission/completion tickets; existing resource translation and native device/result adapters
remain. HOTP calculation still requires explicit one-operation consent. Mutation selection is
retired before transport; cancellation never implies the key command was undone. iOS cancellation
uncertainty survives surface cleanup as an expiring notice. Async Swift authority closures are weak
so a native callback cannot retain the host through its authority port.

`HardwareEnrollmentFlow` now owns reserve/start/completion admission on desktop, iOS and Android.
Reservation excludes reentry before native authority/key-snapshot callbacks. Desktop still snapshots
the key and locks before scheduling, and binds completion to that deliberate post-lock generation;
worker effects check that generation. iOS/Android reserve completion before envelope persistence.
Native cancellation revokes their flow; rejected/late results cannot install an envelope. Key/PIN
ownership and native storage authentication remain native capabilities. The common enrollment stage
is also the foundation presentation stage; the desktop enum and phase-conversion switch were removed.

Android native discovery now delivers executor rejection as a failed result rather than leaving an
operation permanently claimed. A rejected UI post releases command input and discards detached
results. This is transport/executor plumbing, not GUI outcome policy. Added common ticket, HOTP,
mutation-retirement, cancellation, enrollment/reentry/post-lock-generation and stale-envelope specs,
plus strengthened desktop reentry/pre-transport retirement cases and ownership guards; all unrun.

This pass is still uncompiled. No tests, builds or workflows ran. Whole-app completion is not
established: seed-copy lifecycle, editor/navigation ownership and other worker-delivery failure
paths still require audit. In particular, desktop dispatch rejection currently cancels native inputs
but recovery when the presentation executor itself rejects delivery is not claimed complete.

### Seed-copy follow-up

The seed-copy audit identified the same remaining native phase ownership. `HardwareSeedCopyFlow`
now owns selection, explicit seed-disclosure admission, snapshot-to-transport reauthorization,
single-use completion and cancellation uncertainty on all three hosts. Desktop copy status and
its native-to-presentation switch were removed; foundation consumes the common stage directly.
iOS derives all hardware busy state from common flows rather than a native mutable boolean, and
its seed capability still checks source fields/eligibility before effects. Android transfers the
selected detached entry out of chooser cleanup only after common admission; dismissing an
unsubmitted chooser revokes its flow, while transport cancellation releases the native input.
Seed copy no longer masquerades as an OATH read in Android's command owner.

Portable enrollment/copy summaries now carry common stages. Terminal stages disable transport
rows rather than silently offering the same consumed hardware consent again. Reopening an
operation creates fresh consent. Added unrun seed-copy consent/snapshot/cancellation/staleness
and terminal-row specs, and migrated existing copy-stage assertions without dropping coverage.
A static Swift structure comparison against the turn-start snapshot confirms no existing function
names or switch case identifiers were removed during these edits. No compiler/runtime assertion
is implied by that comparison.

Remaining scope is still the wider editor/navigation audit and worker-delivery recovery outside
Android hardware discovery; there is no whole-app completion claim or new build/test evidence.

## Editor initialization and preferences-import sequencing

`EditorDraftSeeds` now owns iOS manual/password/email creation and edit map initialization,
including portable defaults, identity/connection index projection, and sensitive-field masking.
Swift supplies model facts through existing native/portable DTO adapters; it no longer chooses
email connection defaults or rebuilds full-editor field/index loops. The unused native simple-email
editing branch was removed: all callers create accounts, while existing account edits continue
through the lossless multi-identity editor. Manual edit initialization now captures session generation
(the submission guard already required it). iOS edit routing consumes `EntryEditorRouting`.

`PasswordEditFieldPolicy` is shared by JVM edit inputs, common portable surfaces/seeds and the
record codec. Secret aliases cannot be prefilled as text merely because the record also has common
browser columns. Blank masked alias fields preserve stored values in both JVM and common record
updates; explicit replacements still update them. Added common initialization/masking/index/default
specs and record-level alias-retention/replacement cases; all are unrun.

Android editor callbacks now use the same `VaultModalNavigation` and editor-transition policy as
desktop for manual QR/details, email/password details, archive export, deletion and keystroke sharing.
Native ports dismiss windows and re-resolve entry identity/reveal/session under the existing mutation
lock after cleanup. Common navigation determines which actions retain the parent editor and excludes
callback reentry; native callbacks no longer choose parent retention independently.

`PreferencesImportAdmission` now owns both byte-backed common imports and detached desktop plan
imports: preview/apply admission, in-flight exclusion, failure retry and generation-bound delivery.
Desktop requests expose read-only common busy/failure state; no apply callback can recursively commit
the same preview. Imported timeout changes remain gated by the pre-import deadline before refreshing
live settings. Byte-backed ports still wipe original and detached apply buffers on the same outcomes.
Added unrun admission/reentry/stale-completion specs and a desktop recursive-apply case.

No builds, tests or workflows ran. Swift function/case comparison against the pre-pass source shows
only the intentional `openEmailEditor` to `openEmailCreator` replacement and no removed switch-case
identifiers. This is source consistency checking, not compilation or runtime evidence. Whole-app
completion remains unestablished: iOS editor subnavigation/retained overlays and detached worker
result-delivery recovery still need further consolidation. Started storage writes must remain
fail-closed after delivery loss; they must not be treated as canceled or automatically retried.

### Retained editor children and lost write-result recovery (continued)

PortableVaultController now retains/restores editor drafts for policy-approved child routes;
iOS details/QR/delete use that owner, with entry identity, generation and bounds admission.
These native bridge changes remain uncompiled.

WriteLeaseGate now owns window-wide write lifecycle in shared-domain; DesktopWriteGate is a
JVM locking adapter. Detached saves mark rejected delivery or failed adoption without releasing
authority. WriteRecoveryFlow owns the recovery decision: wait for worker completion, lock/discard
the old session, then release authority and require inspection after unlock. Compose polls only
the synchronized recovery flag on its UI dispatcher and uses shared recovery notice wording.
No automatic retry is performed. Common lifecycle specs were added but NOT run.

Remaining scope includes read-only/hardware worker rejected-dispatch recovery, retained decode/
import ownership, native bridge verification and the full-route audit. This is not a whole-app
completion claim. No builds, tests or workflows were run in this continuation.

## Completion delivery, picker presentation and password policy follow-up

- `CompletionDeliveryQueue` owns one-shot completion transfer and discard independently of native
  scheduling. Desktop unlock/setup, rekey/enrollment and vault transfer/read/hardware workers now
  enqueue through `DesktopCompletionDelivery`; a UI coroutine drains retained completions after
  rejected AWT wakeups. Disposal retires the queue. First-run restore supplies explicit discard
  for a loaded result whether the queue closes before delivery or rejects ownership after close.
  This retries **delivery only**, never encryption, storage or hardware commands.
- Android `HardwareKeyDiscovery` uses the same queue. Handler wakeup rejection no longer aborts a
  completed command and strands its presentation. A main-thread fallback drain runs while resumed;
  resume also drains, and close retires buffered results and releases owned inputs. A stopped UI
  looper cannot be made live by this adapter. Android OATH completion now supplies actual empty-list
  facts rather than an unconditional false value.
- Desktop QR image/camera result ownership now uses `OperationHandoff`, not private synchronized
  result fields. Native callback currency is rechecked after authority callbacks, with admission
  protected against recursive submit and stale delivery unable to clear a replacement capture.
- `FilePickerPresentation` owns all 15 desktop picker purposes, labels, open/save intent and fixed
  filename choices. `DesktopSavePicker` has one OS picker adapter, not 15 repeated native form
  builders. Generated backup/SSHBoss names still come from their format/clock capabilities.
- Android, desktop and shared password-change form admission now use `PortableRekeyInput`, matching
  the portable/iOS rule: existing nonempty short passwords remain usable as current credentials;
  **new** vault passwords require 8–1024 UTF-16 code units, matching confirmation, different from
  current, and well-formed Unicode. Bounds reference `PortableInputBounds`, not another literal.
  Valid lifecycle-test fixtures were lengthened so they still reach locking/worker branches.
- `EncryptedExportInput` separately admits nonempty bounded matching backup passwords (no vault
  rekey minimum). Portable controller, desktop executor, shared export controls and the iOS direct
  capability use it. Export/migration/snapshot callbacks now check readiness themselves, not only
  their enabled button state. This does not change an export result into proof of a saved file.

Added unrun specs for completion delivery, retained editor children, write recovery, native desktop
fallback delivery, picker requests, rekey/export input and QR reentry/replacement. Source ownership
guards now follow the shared owners instead of requiring the retired native implementations.

Validation in this continuation is limited to source inventory regeneration, Python AST syntax
inspection and `git diff --check`. No tests, builds, workflow dispatches or package checks ran.
The complete GUI acceptance rule remains unproven: the native encrypted-backup request lifecycle,
remaining Swift action/summary assembly and retained Android decode/task routing still require
consolidation/review, plus native bridge compilation and lifecycle verification when authorized.

## Follow-up: export and retained-task ownership (unverified)

- `EncryptedBackupExportFlow` now owns preparation reservation, retry/closed states and stale
  completion admission for desktop export, common Android export dispatch and portable backup
  password/snapshot/migration requests. Native adapters retain encryption, file IO and task effects.
- Shared-domain `TaskLifecycleController` owns retained-task metadata and once-only delivery;
  the core adapter supplies JVM locking. Android keeps scheduling and payload disposal. Rejected
  handler posts preserve pending outcomes for rebind; executor rejection enters cleanup/failure.
- `BackupTaskPresentation` chooses backup result routing and progress controls. Successful restore
  decoding opens the existing preview, never installs entries directly. A missing decoded payload
  now routes to restore failure rather than dereferencing it or displaying export-success wording.
- Android fragment/task admission handles rejected fragment scheduling and guards running-state
  publication against synchronous completion/replacement. Rejected removal cannot drop a claimed
  result. These paths still require device lifecycle verification.
- iOS guarded confirmation admission delegates session-epoch policy to the portable controller.
- Added unrun common export/task/snapshot/result-routing specs, desktop serializer reentry/stale
  preparation specs, and structural ownership guards. Sandbox source manifest includes the new
  shared Android export-dispatch composable.

No builds or tests were run. Python files were syntax-parsed only (98 changed/new files at this
point); `git diff --check` was clean. This is not completion evidence. Remaining work includes native
Swift action/summary ownership, Android localization injection for common export errors, retained
payload/scheduling review and source-guard reconciliation. New shared-domain task specs are not yet
included in the lightweight sandbox's common-test phase. Native Kotlin/Swift interop is uncompiled.

## Follow-up: copy routing and preferences preview (unverified)

- Android, desktop and iOS now consult `PasswordCopyPresentation` for the equal-password versus
  explicit-choice decision. Hosts only compute count/equality metadata from native entries; no secret
  payload is placed in the shared presentation request.
- `EntryCopyPresentation` owns iOS command-to-label mapping. Native extraction remains a switch over
  fields, while labels, missing-value wording and outgoing identity labels come from the common
  operation catalogue. Entry-changed and unavailable-choice sentences no longer live in Swift.
- Preferences preview passes `PreferencesImportFailure` plus source/target platform metadata. Shared
  surfaces choose the message and suppress Apply for an unreadable or wrong-platform file. This does
  not bypass the existing effect-time decoder/admission checks.
- Android export words now resolve through `AndroidBackupDialogStrings.exportWords`: missing input,
  mismatch, Unicode failure, length and write failure. Added default Android resources for the missing
  input/length messages; other messages reuse existing localized resources. No new translations were
  invented. Common validation still chooses the error.
- The lightweight sandbox manifest now includes the shared-domain retained-task lifecycle specs in
  its common-test phase. The lane was edited, not executed.
- Added unrun copy-policy, copy-label and preferences-preview specifications and extended ownership
  guards. No builds, tests or workflows ran. Kotlin/Swift compilation and device behavior are unverified.

The earlier localization and sandbox-source omissions above are addressed in source. This is still
not a whole-app completion claim: native Swift action orchestration/hardware status assembly and
remaining retained-task/payload scheduling boundaries need further audit and consolidation.

## Follow-up: hardware result publication, editor actions and sorting (unverified)

- Hardware transport availability is now capability metadata plus a common formatter. iOS no longer
  assembles the NFC/USB-C availability sentence. Native progress text remains a transport adapter
  input; common surfaces compose availability/progress/failure with explicit separators.
- Swift rename/delete callbacks use `HardwareInteractionPolicy` for typed-word/capability admission,
  as common controls already do. Native device/account identity checks and `permitsRename` remain
  before the native command. Recovery wording comes from the common hardware catalogue.
- Hardware completion now explicitly states whether a code can be published. Only a successful READ
  without a native error can publish code/expiry. Failed responses retire accounts; mutations never
  publish a code. A rejected old ticket cannot clear a newer listing, while authority loss on the
  current ticket still applies the common retirement directive. This fixes result publication paths,
  not merely layout ownership.
- Portable controller owns manual-kind and email protocol/security cycling, including option order,
  wrapping, editable-surface/session/authority checks and submission exclusion. Swift delegates the
  action rather than mutating the draft or maintaining native modulo rules.
- `PreferenceTogglePresentation` owns requested boolean values and saved/failed feedback for the
  direct hide-issuer/timestamp actions. Native stores only read/persist the requested values.
- `SortPresentation` owns sort order/title selection, usage-notice policy and iOS post-save navigation.
  Portable sort rows, JVM projection and iOS chips consume its order; JVM resource wording is adapted
  into the common title selector. iOS indexed actions use bounded conversion. Failed saves no longer
  open a usage notice or close the sort surface as though a new order had been saved.
- Added unrun editor-cycle, hardware-status, quick-preference, sort and hardware-code-publication
  specs. Updated structural guards to follow common owners while retaining typed-word/identity and
  before-command assertions. No builds, tests or workflows were run.

These are source changes, not completion evidence. Remaining full-app work includes plain-route and
export-action orchestration in the Swift host, remaining native wording/projection review, and the
retained-task payload/scheduling audit. All accumulated changes still require Kotlin/Swift/native
compilation and lifecycle execution when authorized.

## Follow-up: plain navigation and export selection (unverified)

- `PortableActionNavigation` owns plain page routes, preferences-export confirmation, backup-export
  draft reset, QR payload cancellation/picker rules and file-picker protocol mapping. Swift applies
  cancel/close/reset/open/pick instructions in that order instead of maintaining those command cases.
  Common admission rejects backgrounded/locked, submitting and stale-surface requests. Top-level
  sort/settings/backups actions now reach the same route owner.
- `ExportSelectionPresentation` selects browser/archive/SSHBoss picker availability and refusal copy
  from count metadata. Swift retains only model snapshot extraction and the special SSHBoss native
  snapshot handoff. Empty browser plans no longer fall through to a direct native plaintext export;
  available browser groups still enter the existing common selection/consent workflow.
- Editor mode-switch commands use `EntryEditorRouting.creationAction`, reusing the global add
  defaults. A single Swift effect adapter opens the selected creator. Mode switching uses common
  authority/session/submission admission.
- A second Swift equal-password shortcut in the card-copy route was found during review and moved
  to `PasswordCopyPresentation`, matching the previously consolidated action-sheet route.
- Added unrun plain-route/export-selection and editor mode-switch specs. Source guards follow the
  common routing owners while checking native effect order and the absence of direct CSV fallback.

No builds, tests or workflows ran. All behavior and Kotlin/Swift framework interop remain unverified.
The route/export-selection items from the preceding section are now consolidated in source, but
whole-app completion still requires review of remaining native per-entry copy/action selection and
wording, native lifetime/payload adapters and accumulated structural guards. Inventory and syntax/diff
inspection are not substitutes for compilation or lifecycle validation.

## Follow-up: per-entry credential copy (unverified)

- `CredentialCopyPresentation` now chooses immediate token/note/password/username copy versus the
  browser/SSH/email field chooser. Android, desktop and iOS supply metadata and consume this same
  policy. Username-only browser entries now copy the username consistently; empty notes and archive
  entries cannot fall through to token copy. SSH/email continue to require a chooser.
- Desktop's native request exposes the common immediate-copy decision; Compose no longer independently
  checks entry categories to decide whether to skip the chooser. Native copy still refreshes live
  values, validates identity and persists usage before publishing to the clipboard.
- Clipboard confirmation labels/expiry wording, counter-step feedback, move feedback, QR/link/group
  refusal copy, camera-unavailable text, hardware action refusals and nameless-account fallback moved
  from Swift literals to their shared catalogues. The catalogues remain the presentation owners;
  this does not change native effect admission or imply native error text is safe in general.
- Added unrun exhaustive metadata copy-routing specs, clipboard formatter specs and source ownership
  assertions. Existing account-name guards now check the shared fallback rather than demanding a
  second Swift constant. No builds, tests or workflows ran.

Full-app completion remains unproven. Remaining source work includes entry-action modal selection,
remaining native projections/feedback and lifetime/payload review; accumulated native bridge changes
also remain uncompiled and unexecuted under the standing no-build/no-test constraint.

## Follow-up: entry modals and copy completion (unverified)

- `EntryModalPresentation` owns PIN/counter/artwork/details/QR/edit/delete modal selection and
  metadata admission, including revealed-only counter/QR/edit/details routes and editor-child
  delegation. Swift card and action-sheet callbacks use one native identity/value extraction
  adapter instead of separate form-selection switches. The existing controller still owns actual
  retained-editor transitions and revalidates native entry/session identity before opening children.
- Android PIN/counter/artwork and desktop QR/counter/details/artwork adapters consult the same
  policy. Native callbacks still re-resolve entries and preserve effect-time mutation guards. Empty
  or invalid index metadata cannot produce a modal plan. QR disclosure now consistently requires
  reveal; missing-PIN entry remains allowed for mOTP's existing input workflow.
- Desktop modal title selection and name formatting moved to the common catalogue; Android manual
  details uses the same formatter. Desktop timestamp labels now use the existing shared formatter.
- `EntryCopyOutcome` is common metadata. `EntryCopyPresentation.complete` owns result wording and
  whether the saved minimize-on-copy preference applies. Desktop Compose only applies returned
  feedback and the necessary native window effect. Unavailable/persistence/clipboard failures cannot
  minimize the window. Native secret extraction, clipboard expiry, usage persistence and stale-frame
  checks are unchanged.
- Added unrun modal admission/title/child-routing and copy-completion specs; updated source guards
  to check native identity/effect boundaries and common ownership rather than retired switches.

No builds, tests or workflows ran. Source inventory, Python syntax and diff checks are not behavioral
validation. Whole-app acceptance remains unproven: native projection/feedback and lifetime/payload
adapters still need a final comprehensive ownership review, and all accumulated Kotlin/Swift changes
remain uncompiled and unexecuted under the standing constraint.

## Follow-up: desktop nested-picker lifetime (unverified)

- `FilePickerFlow` owns selection exclusion, generation/request admission before and after the
  native picker event loop, cancellation, stale-handle discard and safe failure classification.
  Picker failure and consumer failure are distinct; neither automatically retries an operation.
  Native consumers retain cleanup responsibility once their callback takes ownership.
- All desktop vault file-picker launches use this shared owner, including source/destination,
  QR image, SSHBoss key, leaf export selection and preferences disclosure callbacks. Request-scoped
  pickers supply current-request identity predicates as native facts. Disposal closes the flow;
  auto-lock/replacement suppresses late handles and notices instead of lending them to a new session.
- Desktop first-run restore selection uses the same owner with pre-vault readiness authority.
  Cancelling a replacement file selection now preserves the previous selected file rather than
  clearing it, consistent with common picker cancellation semantics.
- `FilePickerPresentation` owns purpose-specific failure wording. Compose no longer repeats picker
  failure sentences or catches consumer failures as if the OS picker failed.
- Desktop SSHBoss export selection now consumes the same common availability/refusal plan as iOS.
- Added unrun picker lifecycle specs for nested reentry, revocation, replacement, cancellation,
  failure classification and close-during-admission, plus source ownership guards. Updated older
  guards to assert shared epoch/authority admission rather than demand duplicate native conditions.

No builds, tests or workflows ran. Final full-app ownership/lifetime review and native compilation /
execution remain outstanding; this pass does not establish whole-app completion.

### Credential export checklist follow-up

FairEmail and Thunderbird checklist wording, destination-stage buttons and all-checked initial
selection now belong to `CredentialExportChecklist`. Android adapts existing translated resources;
desktop uses the same factory as the portable projection. This deliberately replaces Android's
previous empty initial selection; all hosts still require explicit confirmation, and empty or
out-of-range submitted selections are rejected. Candidate display names use the same common
sanitization/bounding policy (including bidi/control filtering), rather than Android's raw
parenthesized labels or desktop-only type prefixes. The portable warning is instructional section
text, not a submission error. Actual empty-candidate and submission errors remain error messages.
The shared selection owner also excludes recursive confirmation while a native callback is active,
without preventing a later retry after a cancelled destination picker.

Added common checklist specifications and sandbox reentrancy coverage; updated source guards to
assert the new owners rather than obsolete native defaults. These specifications and guards have
**not been run**. No build, test suite or workflow was started for this follow-up. The retained-task
cancellation/exception audit and the broader route/feedback audit remain outstanding; this is not a
claim that the whole-app consolidation is complete.

### Retained-task, quick-preference and SSHBoss follow-up

- Android task cleanup/disposal hooks can no longer interrupt cancellation delivery with a
  `RuntimeException`. Cleanup remains one-shot; exceptions are not retained or logged with task
  inputs. Pending outcomes are replaced/detached before disposal callbacks, and cancelling an
  already-consumed cancellation does not manufacture another pending outcome.
- `BackgroundTaskActivity` now catches only native fragment-admission `IllegalStateException`.
  Callback binding and task execution are outside that catch: a result-consumer exception is not
  scheduler rejection and must not produce a second failure result.
- Desktop quick hide-issuer previously changed only `VaultPresenter.appearance`. It now persists
  through the typed store before publishing the new appearance. Both quick preference actions
  use `PreferenceTogglePresentation` for requested value and saved/failed feedback and suppress
  publication after authority loss. Related artwork, counter, email and export failures now read
  common catalogues instead of native sentences (including removal of raw export failure codes
  from user-facing text).
- `SshBossExportInput` is the callback-level selection/password owner for the common form,
  portable controller, Android host and desktop host. It rejects empty, duplicate, null and
  ineligible indexes, enforces matching bounded well-formed encrypted passwords, and only skips
  password validation for explicit plaintext selection. Native revision/session/entry identity
  and write authority checks remain required. The shared form checks both enabled state and
  direct confirmation; desktop validates before indexing the snapshot.
- `SshBossCandidatePresentation` owns sanitized/bounded names and catalogue kind labels. Android
  and desktop export adapters and the iOS export snapshot use it; portable import/export rows
  sanitize their candidate labels too. Key-file presence is a boolean in the projection rather
  than a comparison to the English text `Key selected`, so translating that text cannot break
  the clear-key/presence controls.

Added unrun sandbox coverage for throwing task cleanup/disposal hooks and unrun common
specifications for SSHBoss callback validation, authority/revision rejection, password-draft
clearing, candidate-name sanitization and translated key-presence metadata. Strengthened source
ownership guards for these paths. No build, test or workflow execution was performed. This is a
source-only follow-up, not whole-app completion or native bridge validation; the broader remaining
projection/feedback and lifetime/payload audit is still open.

### Hardware post-persistence authority and backup-feedback follow-up

`HardwareEnrollmentFlow.complete` now requires live `HardwareCommandAuthority`, not a boolean
storage result alone. It excludes reentry and rechecks the post-lock completion generation after
native persistence; closure, replacement, generation change or an authority exception prevents
publishing enrollment success. All three production hosts use this boundary. Desktop retains its
work identity until that check completes; Android treats storage exceptions as failed persistence
and still releases enrollment material. Added unrun revocation/reentrant-close specifications.

Seed-copy stage-to-feedback decisions now live in `HardwareSeedCopyPresentation`. The common
progress surface, Android copy result and iOS copy completion all use that policy while retaining
translated strings or safe transport wording as inputs. Added unrun stage/success/uncertain-message
specifications. Android hardware startup exception handling now distinguishes an exception from
an already-entered completion callback from actual discovery startup failure; it must not invoke
the consumer twice or classify a consumed result as another failed operation.

Backup-result feedback selection moved from two Android callbacks into
`BackupFeedbackPresentation`, with `AndroidBackupFeedback` adapting native task facts and existing
resources only. Cancellation stays silent; successful follow-up backups after restore stay silent;
failures retain reported safe resource text or the common fallback policy. Foreground publication
still checks the captured generation/key, and a stale/paused/closed host still posts through the
native notification adapter. No task payload/path is read by the feedback adapter. Added unrun
common specifications and retained the existing unrun sandbox foreground/background/privacy
coverage. Source ownership guards now assert the new policy rather than retired native branches.

Source-only review of ordinary restore confirmed that desktop and Android preview install
completion already recheck authority through `RestorePreviewFlow`, and iOS uses the portable
controller's admitted completion; native storage still owns atomic installation/recovery. This
review is not execution evidence. No build/test/workflow ran. The wider source/route and
resource-lifetime audit and accumulated native-bridge compilation remain incomplete.

### SSHBoss import selection/lifetime follow-up

Android SSHBoss import now uses `FileImportPreviewFlow`, the desktop generic-import lifetime owner,
for decoded-preview admission, one-at-a-time install admission, post-install authority checks,
terminal success and dismissal revocation. It passes the original document-request generation
through decoding instead of capturing a new session generation after decoding. No successful
storage result can emit import success into a replaced view/session. Staged originals are released
on dismissal/replacement/lock, while only detached selected entries cross the native install boundary.

`FileImportPreviewFlow.complete` now accepts the native fact `previewRetained`: failed installation
can return to selection only if the adapter retained its original decoded snapshot (Android's
explicit-retry path). Adapters that transfer/consume the snapshot, including desktop, retain the
existing reread-required behavior. Retry, failure flags, decoded counts, one-shot completion and
revocation are common decisions; native code does not synthesize the next phase.

`ImportSelectionPolicy` owns null/all versus explicitly-empty selection, index bounds, uniqueness
and ordering. The generic import flow, portable SSHBoss submission and common SSHBoss form all use
it; direct busy/invalid form callbacks are rejected too. Android and desktop SSHBoss import labels
now use the sanitized shared candidate presentation, and Android import errors use the shared
catalogue instead of native finished sentences.

Added unrun common specifications for selection snapshots and retained-preview retry/revocation,
and source guards for ordering, original-generation propagation and all three selection-policy
consumers. No build, test or workflow was run. These changes close identified source paths, not the
whole-app audit or the outstanding native compilation/device-validation requirements.
