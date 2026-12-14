# Shared GUI convergence: confirmed exceptions and corrective direction

## Required end state

All application screens, dialogs, fields, typography, layout and presentation decisions have one common Compose owner. Android, iOS and desktop hosts supply lifecycle and platform services, not alternative application widgets. An OS permission prompt, document picker or biometric prompt is distinct from application-owned UI. Native credential widgets are migration debt, not a permanent exemption.

Earlier G1–G7 source-closure claims were superseded by the
[consolidation review](shared-presentation-consolidation-2026-11-20.md), which records
remaining presentation/workflow ownership work. Shared leaf rendering is not whole-app
convergence. Native compilation, lifecycle and packaged/device verification remain open.
The route inventory below is historical source evidence, not a completion certificate.

## Full audit

The [full GUI ownership audit](gui-audit.md) now covers the production source/resource tree and entry routes. Its G1–G8 register supersedes this initial exception list: vault assembly has since converged through `SharedVaultScreenContent`; iOS scanner controls are common, iOS resource staging is automated and the retired grid is removed. All native Toast call sites and the retired bitmap fallback have since been removed as well. Settings-family dispatch now shares a typed owner, Android scanner chrome uses common controls around a raw preview, and the native widget-style catalogue has been removed. All audited feature-family and root presentation policies now have common owners; see the final G2 source-closure review. Native verification remains. Source completion is not runtime certification.

## Confirmed live paths

| Route | Evidence | Classification / disposition |
| --- | --- | --- |
| Android authentication | Manifest registers `AuthenticateActivity`; it now mounts `AuthenticationComposeView` directly, whose policy-only child hosts `SharedCredentialInput` / `SharedCredentialField`. No XML input layout or native text widget remains on this route. | **Migrated locally:** common credential state, visibility, focus/keyboard and rendering; Android supplies accessibility/autofill flags and authentication effects. Explicit autofill semantics preserve the optional auto-unlock trigger without treating ordinary typing as autofill. Device verification remains required. |
| Android settings credential changes | `SettingsActivity` routes authentication-password and separate-backup-password actions to `showSharedAuthenticationPassword` / `showSharedSeparateBackupPassword`, both calling `showConfirmedSecretPrompt`. The former `component_password` inflation is removed. `ConfirmedSecretPreferenceComposeView` now embeds a policy-protected Compose container drawing the common credential pair. | **Migrated locally:** fields and visibility toggle now use `SharedCredentialPair` / `SharedCredentialField` in commonMain. Android supplies validation and session checks; an `AbstractComposeView` container inside the dialog carries accessibility/autofill protection flags, not native input widgets. Native layout/helper removed. Device policy parity remains unverified. |
| Desktop fatal startup | `ComposeMain.main` catches storage-open failure and calls `showStartupFailure`; the current function opens a Compose window containing `SharedStartupFailureScreen` (the earlier AWT form was removed). | **Corrected locally:** the host now mounts `SharedStartupFailureScreen` from commonMain in a Compose window. Headless handling and nonzero exit remain. Packaged execution is not yet verified. |
| Desktop unlock / card layout | The JVM `unlockPresentation` projects a typed `StartupSurface.Unlock` into the common startup selector; Android, desktop and portable card-display requests now enter common `SettingsSurface.CardDisplay`. The JVM `CardLayoutDialog.kt` fallback adapter has been removed. | One shared card-display leaf/assembly owner and canonical complete save callback; native persistence/lifetime checks remain effects. Family/root source convergence is implemented; native verification is still open. |
| iOS root | `AppDelegate` / `AppRootViewController` install `UnlockComposeViewController` or `VaultComposeViewController`; Kotlin Apple bridges invoke shared Compose components. | No separate SwiftUI screen found on this root path. UIKit lifecycle, document/camera/biometric services remain platform integrations. This is not an exhaustive proof covering every iOS surface. |
| iOS dialog routing | `PortableVaultViewController` projects guarded requests into common `PortableSurfaceLayersContent` / `RenderSharedSurface`; the common portable stack owns page/dialog transitions. Desktop family/root selection uses common typed owners. | Source convergence implemented: native adapters retain metadata/wording, request identity, lifecycle/session checks and platform effects. Runtime integration remains unverified. |
| Fonts | Common Compose uses four static Inter weights derived from `assets/fonts/inter/InterVariable.ttf`; Android XML styles use matching native resources; Xcode packages copies from `ios/App/ComposeResources`. | Assets match, but no direct variable-font loading. iOS copies are packaging inputs, not another GUI. Deterministic iOS staging from the common resource tree is implemented; remaining Android resources are compatibility/window hooks, not an app widget catalogue. |

## Execution order and acceptance gates

1. **Startup unblock:** remove the shared theme's empty `FontFamily()` initializer. This crashes before Inter resource loading on the reported Windows package. Local fix and source regression exist; packaged launch evidence is still required.
2. **Credential convergence:** implement one common credential field/pair and migrate the two Android slots above. Review security semantics explicitly; do not remove protection flags or move secrets into saved/serialized state for convenience. Remove obsolete XML and widget styles only after checking all remaining consumers.
3. **Startup and surface convergence:** common startup-failure UI, then common dialog/page render dispatch. Move presentation, retain native effect adapters. Do not mistake multiple wrappers for multiple renderers or assume every wrapper is harmless.
4. **Resource convergence:** generate/stage iOS resources from the canonical Compose tree. Decide explicitly whether the requirement is the variable font itself or its generated static weights before changing font loading.
5. **Exhaustive census:** completed at source-review level in [gui-audit.md](gui-audit.md), with a reproducible inventory. Implement the registered findings and perform native runtime gates before claiming convergence.

Completion requires: no parallel application-owned rendering on reachable routes; existing security/lifecycle behavior retained; source guards green; Android, Windows, Linux, macOS and iOS packaged launch and feature-route checks, including credential entry and Inter rendering. Green compilation alone is insufficient.

## Regression guard scope

`test_shared_gui_native_debt.py` prevents growth of the two AndroidView policy-container embeds and forbids the removed AWT startup dialog constructors in the scanned production Kotlin roots. It is a narrow source ratchet, not an exhaustive native-UI detector and not runtime proof. The desktop startup-dialog budget is now zero. The embed count is not a count of native fields: both containers render common fields. It does not authorize alternate native renderers.

## Credential renderer implementation progress

`SharedCredentialField` now owns the common masked, bounded password field and
Enter/IME submission handling. `SharedUnlockScreen` uses it for its normal field
path (desktop/iOS); clear-before-submit stays in the screen. The renderer holds no
credential state and requests a password keyboard. It does not claim secure-memory
wiping, input-method isolation, or Android accessibility/autofill parity.

The Android settings native fields have now been replaced by `SharedCredentialPair`.
`CredentialPairState` derives matching/validity, bounds edits, consumes once and clears
before handoff; dismissal and disposal also clear it. Next moves focus to confirmation;
Done submits only when valid. Both fields share visibility state. Autofill semantics
identify password input; Android policy wraps the common fields in their actual dialog
window. The remaining `AndroidView` here hosts a Compose policy container, not an EditText.
The authentication field now uses `SharedCredentialInput`, with explicit autofill
provenance and foreground/busy/policy gates. Other common credential forms are not
yet consolidated onto this primitive. Device accessibility/autofill and
IME behavior still require verification. This is not migration completion.

### Verification of the settings-field slice

- Full Python guard suite: 1,981 tests OK with the bootstrapped Kotlin/JDK toolchain available.
- Kotlin sandbox: all checks and artwork checks passed (platform/Compose/resource stubs, not a real Compose runtime).
- All 24 Android instrumentation source files compile against sandbox stubs after their migration to common-field assertions.
- Six commonTest state tests were added; their Gradle target has not been run.
- No emulator/device test, real Gradle/Compose build, packaged launch or OS accessibility/autofill certification was performed.

The protected Compose container remains an Android service/policy boundary. Removing
its AndroidView solely to lower an embed count would discard the actual dialog-window
protection boundary. It must not be replaced with a native application field.

## Authentication action convergence

The authentication activity no longer constructs or dispatches through hidden native
unlock/hardware/biometric buttons, a progress bar or a label. Shared screen actions call
authentication and quick-unlock handlers directly. Availability is explicit state rather
than widget visibility; foreground, busy, attempt-ticket and session gates remain.
The residual native field has subsequently been removed too, along with its XML and
custom autofill widget. The common renderer exposes explicit autofill semantics; the
host applies the auto-unlock preference only to that event, never ordinary edits.
This does not establish runtime certification.

## Authentication field verification boundary

The source-level implementation is migrated; there is no native input renderer on
the inspected authentication/settings routes. Upstream AndroidX semantics and
autofill dispatcher sources were inspected to check callback shapes (both legacy
OnAutofillText and OnFillData). This is not verification of the exact resolved
Compose binaries. Source guards and sandbox checks cover provenance, repeated
autofill dispatch, blocking, manual-submit preference, background/close rejection,
length bounds, and clearing. A device test now types into the common input and
checks that ordinary typing cannot auto-submit; it also exercises the host autofill
event handler. The actual OS-service-to-semantics dispatch and accessibility/autofill
behavior still require device execution, as do password visibility and IME behavior.
No Android emulator, real Compose build or packaged launch is claimed.


## Android live scanner and native-theme cleanup

Android now uses ZXing only as a raw camera/QR decoder, with common scanner controls
and failure presentation. Scripted checks cover permission denial, pause/resume epoch
rejection, one-result delivery, disposal and secure-window flags. They do not open a
camera or certify OS permission behavior. Native widget/text/shape style definitions
were removed after reference review; the 12 remaining XML theme names supply native
window/system-prompt integration and preserve manifest/settings resource identities.
Common typography/shapes are no longer duplicated as native dimensions/styles.

`SettingsSurfaceContent` now owns About page/dialog and appearance/auto-lock/storage dialog selection
and optional-control assembly across portable and JVM callers. Existing translated
values, request identity, lifetime checks and trusted URL effects remain in adapters.
Android About/feedback-frame assembly also belongs to this common owner, not the native View.
Other feature families still require G2 migration; the full issue is not closed.


## Entry editor family: common selection and switch lifetime

`SharedEntryEditorDialog` now owns the manual/password/email mode decision, capability
normalization, switch epochs and artwork-picker assembly previously in the JVM
`ManualEntryDialog`. Android/desktop continue using their existing guarded effect
callbacks through a conversion-only adapter. The existing common leaf forms still
own credential drafts and clear them before submit/dismiss/switch callbacks. No
credential or saveable state was added to navigation. Direct and routed email/password
forms share lossless portable-to-engine conversion helpers.

Executable sandbox checks cover the initial-mode/capability/editing matrix, mode
switches, stale callbacks, field conversion and automatic-artwork normalization.
This was a partial G2 step. Portable/Apple form dispatch has since adopted the same
typed entry-family renderer, as described below; the other feature-family coordinators
still need convergence.


## Portable/Apple adoption of the typed entry renderer

`EntryEditorSurfaceContent` is now the sole common caller of manual, password/archive
and simple-email leaf forms. `SharedEntryEditorDialog`, direct JVM email/password
adapters and portable/Apple creation/edit routes build the same ephemeral typed
requests. Their guarded callbacks and portable submit field protocol are unchanged.
The model deliberately uses ordinary classes rather than generated credential-bearing
`toString` implementations. Leaf forms continue to own and clear secret drafts.

Creation switches are unavailable while editing or busy. All callers use one common
embedded artwork-picker assembly; a missing catalogue disables the picker capability.
This intentionally replaces the portable fallback's separate picker modal with the
same in-form picker the JVM path uses. Existing localized picker values and the email
form's automatic-artwork caption remain explicit inputs.

The portable email editor no longer compares its title with English text to decide
which creation actions to show. It uses the contract's nonsecret edit-state row, so
translated or identical create/edit titles cannot change the offered actions.

This closes another renderer-family split, not the entire G2 finding. Imported-email
composite/settings/password rendering has since converged as described below; other
feature-family coordinators remain.
Native Compose/runtime/package verification is still required.


### Imported-email renderer adoption

`EmailEditorSurfaceContent` now owns the imported account, connection/settings and
credential forms. Both portable/Apple routes and JVM engine adapters construct its
ordinary typed requests. The common owner assembles the account artwork picker and
suppresses it for an empty catalogue. Connection and credential requests discard
initial staged/stored passwords; the credential leaf alone owns masked local editing.
Account editing remains lossless, including imported typed extension fields and all
identities. Existing guarded callbacks and portable submit keys are retained.

The no-longer-called JVM picker-content wrapper was removed (the standalone picker
dialog adapter remains live). Ownership guards reject direct host leaf calls and
host draft state; executable checks cover all imported field kinds, identity order,
primary/removal/addition state, newly entered credential submission and safe initial
presentation/diagnostics. Full G2 is still open for other feature coordinators.

Verification: 2023 Python checks passed with no skips; pinned Kotlin sandbox,
47 contracts and 466 artwork checks passed. The UI boundary gate passed 411 frame
tests and 3 headless AWT tests; common/Apple/JVM/desktop/Android stubs compile, as do
24 instrumentation sources. Inventory: 645 production sources, 196 syntactically
recognized composables, 757 resource/build inputs. None of these is native Compose,
Android resource-linking, Xcode, device or packaged-execution certification.


### Common import renderer family (partial G2)

Added ordinary `ImportSurface` requests for Email, LinScp, Uri, Password and
Preferences. `ImportSurfaceContent` is the sole caller of these five leaf forms.
Android view seams, desktop effect adapters, the JVM password-mode converter and
portable/Apple routes now construct the same typed presentation values. Existing
file picking, byte handling, import previews/install operations and request/session
checks remain in native adapters; no storage or engine handles moved into common UI.

Preserved inputs include request keys, preview/busy/failure/count state, translated
strings, selected identity indices, optional key-file/image/camera effects, URI batch
policy and platform-specific preferences disclosures. Secret drafts remain only in
existing common leaves and are cleared before read/submit callbacks. Requests do not
save drafts or generate value-bearing diagnostic strings. Ownership tests reject
native leaf calls and alternate common selectors. Executable fixtures exercise effect
handoff, archive mode, preview-state combinations, selection indices, missing native
capabilities, host wording and safe diagnostics. This is renderer convergence, not
completion of all import-result/export/restore/hardware orchestration or native proof.

Verification of this import-renderer slice: 2026 Python tests passed with no skips;
the pinned Kotlin sandbox passed, including the new callback/capability fixtures,
47 contract checks and all 466 artwork checks. The common/Apple/JVM/desktop/Android
UI boundary stub gate passed 411 frame tests and 3 real headless AWT scheduler tests.
The census is current: 646 production sources, 197 syntactically recognized
composables, 757 resource/build inputs. Theme generation and iOS resource staging
checks are current. Native Compose, Android SDK/AAPT, Xcode, device and packaged
execution are not certified by these sandbox checks. No commit or push was made.

All 24 Android instrumentation sources also stub-compile after the import-family
extraction; no instrumentation ran on a device or emulator.


### Transfer/restore and dedicated hardware owners; plaintext notice policy

`TransferSurfaceContent` now owns six export/restore leaves (encrypted backup,
encrypted restore, archive/password selection, preferences export and LinSCP export)
and first-run `NewVaultRestoreDialog`. Android, desktop and portable/Apple adapters
construct the typed requests; desktop/iOS first-run restoration also uses the same
`NewVault` request. Original callback keys, translated wording, snapshot/migration
capabilities, source-format effects and known-wizard-password handoff are preserved.
Requests are ordinary classes, not saveable/value-bearing diagnostic drafts.

`HardwareSurfaceContent` owns dedicated enrollment, unlock, copy and OATH forms plus
the iOS transport prompt. PIN buffer effects, explicit cancellation, optional code
copy/delete/rename capabilities, default require-touch policy and nullable translated
labels are passed unchanged. Native session checks, guarded writes and wiping remain
with the engine/effect adapters. Portable hardware row workflows still retain extra
transport/consent semantics; this extraction does not declare them equivalent to the
dedicated JVM forms or certify actual security-key operations.

The desktop's four plaintext archive/password/email/Thunderbird consent/result
branches now use common `PlaintextExportNoticeContent`. `PlaintextExportNoticeStrings`
holds their unchanged confidentiality, overwrite and partial-file warnings. Common
phase policy chooses Export only for CONFIRM; progress and terminal acknowledgements
can only close, never invoke another write. Native phase conversion is exhaustive
and refuses SELECT (which belongs to the chooser). Guarded engine write/dismiss
callbacks remain native. Selection counts/positions and ALL-vs-selected account scope
are explicit values; no credential bytes or destination path enter the notice.

Ownership tests prohibit native leaf calls and check forwarding, safe defaults and
all four guarded plaintext effect paths. Executable fixtures cover format/snapshot
handoff, first-run restore, PIN-buffer identity/wiping, cancellation, unavailable
capabilities, diagnostics, every plaintext kind/phase, confidentiality/overwrite/
partial-file warnings, translated messages and ALL-account scope.

Native verification preflight: Linux host, no installed Gradle distribution, Android
SDK/ADB/sdkmanager or Xcode/xcrun. Native builds, device/OS-service tests and packaged
Windows/macOS/Linux/iOS launches remain unavailable, not passed. The full GUI issue
is not closed: general confirmation/import-result/tool coordinators and portable
hardware workflow convergence still need work alongside those native release gates.

Verification of the transfer/hardware/plaintext-notice slice: 2032 Python tests
passed without skips. Pinned Kotlin sandbox (including all new policy/effect
fixtures), 47 contract checks and 466 artwork checks passed. Shared UI boundary
validation passed 411 frame tests, 3 real headless AWT tests and common/Apple/JVM/
desktop/Android stub compilation. All 24 instrumentation sources stub-compile.
Inventory: 650 production sources, 200 syntactically recognized composables and
757 resource/build inputs. Census/theme/iOS staging checks and `git diff --check`
passed. These are not native Compose/AAPT/Xcode/device/package certification.
No commit or push was made.


### Import acknowledgements and Thunderbird readiness

Six desktop import/restore/preferences result routes now enter common
`ImportResultNoticeContent`. The common value owns titles, counts, duplicate/merge
explanations and source-file/authentication-isolation disclosures. Both buttons only
acknowledge; neither owns an install or write effect. Callback effects remain native.

Corrected stale result acknowledgement at the same time: the common file-import
engine (covering LinSCP/email/Thunderbird/password), encrypted restore and preferences
import engines now expose an ephemeral result identity independent of the count.
Each completion creates a fresh identity. Desktop callbacks capture that identity,
check the live session lifetime, and reject acknowledgements after replacement,
consumption, lock or close. Equal result counts are explicitly not an identity.
Three executable engine tests cover equal-count replacements, repeated acknowledgement,
lock and close. No secret or result identity is serialized or logged.

Desktop and portable/Apple Thunderbird preview routes now construct
`ImportSurface.Thunderbird` requests. Shared policy owns readiness, read/failure/preview
messages and confirm-versus-close behavior; busy previews cannot confirm. The count
is explicit portable metadata rather than inferred from translated prose. Portable
install errors retain the existing decoded-preview retry behavior via an explicit
`retryAllowed` capability; desktop read failures remain close-only. Supplied portable
catalogue labels/messages and safe errors are preserved. Cancel remains available
while the desktop preview worker is busy (the confirm button is now disabled then).

The host-prose census was remeasured without widening its guard tolerance: Android 78,
desktop 164 and iOS 113 English-looking distinct host literals. These are scanner
results, not separate-screen counts or proof of complete presentation convergence.
General confirmation/tool coordinators and portable hardware workflow convergence
remain open; native Android/desktop/Xcode/device/package gates remain unavailable.

Android Thunderbird preview adoption is implemented as well: `ThunderbirdImportComposeView`
constructs the same common request after document decoding. Its `AndroidThunderbirdImportStrings`
mapper resolves every member through resources. The title and OK/Cancel labels retain their
existing resources; the formerly hard-coded count sentence is now a formatted base string.
This makes it localizable; it does not claim new translations for every locale. Existing
pending-host/preview identity, session-generation and destruction-on-cancel checks remain.

The portable operation's explicit preview count required updating its contract test: it
still asserts singular/plural and malformed-count fallback, and now additionally asserts
the exact `info`/`previewCount` row keys, metadata value/kind and absence of interactive
rows. The original one-row `single()` assertion was not simply dropped.

Verification of the import-result/Thunderbird slice: **2036 Python tests passed,
no skips**. The pinned Kotlin sandbox passed the new readiness/retry/result-disclosure
fixtures, 47 contract checks and all 466 artwork checks. Shared UI boundary validation
passed 411 frame tests and 3 real headless AWT tests; common/Apple/JVM/desktop/Android
stubs and all 24 instrumentation sources compile. The refreshed desktop engine gate
passed 490 of 492 tests, with two existing resource-classpath assumption skips. An
additional run with repository artwork staged on the test classpath passed **all 492,
zero skips**, including the three new stale-result identity tests. That fixture run
is not a Gradle packaging claim. Census: 654 sources, 202 syntactically recognized
composables, 757 resource/build inputs. Census/theme/iOS staging/R-stub consistency
and whitespace checks passed. No native build/launch, commit or push is claimed.


### Shared confirmation ownership and hardware phase policy (2026-11-20)

`ConfirmationSurface` now owns the five generic message, checkbox-option, hideable,
multiple-choice and single-choice requests and is their only leaf assembly point.
Android adapters, desktop, portable and Apple Compose routing now enter this owner;
shared import/result/export and entry-action presentations also use it. Common
request admission rejects busy message confirmation, busy/invalid/forbidden-empty
multiple selections, and disabled/out-of-bounds single selections. Accepted index
sets are copied before effects. Hosts retain session/lifetime checks and writes.
This closes direct generic-form assembly, not all host-owned tool orchestration.

Desktop hardware removal, copy and enrollment now map engine enums exhaustively
into common phase requests. `HardwareSurface` owns progress/result wording and
confirmation-versus-acknowledgement decisions via `HardwareOperationStrings`;
terminal removal acknowledgement cannot repeat deletion, and copy/enrollment
submissions outside their input phase erase the supplied PIN buffer without
calling effects. Existing guarded engine callbacks and uncertain canceled-copy
warnings remain. Portable hardware remains a separate row workflow: this change
is not evidence that its complete interaction policy has converged.

Verification: 2040 Python tests pass without skips; pinned Kotlin sandbox passes,
including new exhaustive phase and selection-admission checks. Stub-based UI gate
passes 411 frame tests plus 3 real AWT tests; all 24 Android instrumentation source
files compile against stubs. These are not native Android/iOS builds or launches.
Current census: 656 production sources, 203 syntactically recognized composables,
757 resource/build inputs. Native G8 remains blocked by the absent Android SDK,
Gradle and Xcode toolchains. Other remaining source work includes host tool-flow
coordination and portable/native hardware workflow convergence. No commit or push.


### Hardware interaction admission convergence (2026-11-20)

`HardwareInteractionPolicy` now owns typed rename/delete readiness for both the
native shared OATH dialogs and portable hardware rows. Portable rename requires a
nonempty name, the exact RENAME word, a rename-capable account and idle state;
delete requires the exact DELETE word and idle state. Portable seed-copy NFC/USB
actions require explicit seed-export consent as well as selection, capability and
idle state. HOTP calculation requires one-operation counter consent; TOTP does not.
Local unlock-record removal is no longer offered while hardware work is busy.

These are presentation gates, not replacements for native authorization. Swift
retains vault/session/generation/entry-identity checks, seed and counter consent
consumption, hardware-ID rename validation and callback freshness checks. Native
shared dialogs retain single-use accepting guards and PIN clearing. Hardware busy
is intentionally per-row, retaining close/cancel; no global busy behavior changed.
Corrected a contradictory renderer comment about whole-surface busy dismissal.

Validation: 2043 Python tests pass with no skips. Pinned sandbox passes exhaustive
busy/consent/transport/selection/counter/name/capability/typed-word matrices against
the actual portable rows, plus existing hardware phase tests, 47 UI contracts and
466 artwork checks. UI gate: 411 frame + 3 AWT tests pass; all 24 instrumentation
sources stub-compile. Native builds/launches remain unverified; G8 remains open.
This closes the inspected portable readiness discrepancies, not the remaining
portable/native hardware layout/workflow split or host-owned tool coordination.
Census remains 656 sources, 203 composables and 757 resource/build inputs.


### Operation progress/result presentation ownership (2026-11-20)

`VaultOperationNotice` and its shared string catalogue now own transaction
progress/outcomes, portable-settings export progress/results, pending-write
warnings, LinSCP/encrypted-backup completion and move-failure acknowledgements.
Desktop maps engine enums exhaustively to common metadata, supplying only its
lock/dismiss/cancel effects and counts. Six remaining generic message routes no
longer assemble their titles, phase-dependent disclosures or button policy in
`ComposeMain`. Progress and result requests have no export/write callbacks:
confirmation can only acknowledge through the supplied close effect. Transaction
progress/results retain lock-only actions and the re-unlock/recovery instructions;
settings export retains no-secret scope, no-overwrite and partial-file warnings.
No engine behavior, file writes or native lifecycle checks were moved into UI.

Verification: 2046 Python tests pass without skips; pinned sandbox passes all
checks, including all transaction outcomes (and in-flight null), settings export
phases, acknowledgement kinds, translated words and count formatting. UI gate
passes 411 frame and 3 AWT tests; 24 instrumentation sources stub-compile. Census,
theme, iOS resource staging, R-stub and whitespace checks pass. This is not native
Gradle/Android/iOS launch evidence. Native G8 remains open due to absent toolchains.

Current census: 658 production sources, 204 recognized composables, 757 resource/
build inputs. Re-measured host-literal guard: Android 78, desktop 139, iOS 113;
the existing tolerance is unchanged. The earlier 164 desktop figure is historical.
Remaining convergence still includes portable/native hardware layout/workflow,
host tool coordination and other host-provided operation errors/authentication
outcomes; moving these six notice routes is not full G2 completion. No commit/push.


### Password-change request and phase ownership (2026-11-20)

`PasswordChangeSurface` is now the sole assembly owner of the ephemeral shared
password-change form. Android and portable settings supply a `Form`; desktop
exhaustively maps engine phases into a `Workflow`. Common code chooses busy,
invalid-input and terminal presentation, and `PasswordChangeOutcomeStrings` owns
the lock-first success/recovery disclosures formerly assembled in desktop.
In-session and lock-first modes remain distinct; no engine minimum password
length, Unicode policy, re-encryption semantics or lifecycle checks were changed.

Common submission admission checks busy/terminal status, nonempty/different/matching
fields and the configured length bound. Both form callbacks and rendered confirm
callbacks enforce admission (not just button enabled state); busy terminal state
cannot accidentally acknowledge or resubmit. Common dismiss refuses busy rekey.
Fields remain masked, input-key-scoped and cleared on handoff/dismiss; requests
never retain credentials or generate value-bearing diagnostic strings.

The Android direct headless seam deliberately retains busy/result-only admission,
so tests can still submit malformed fields to exercise the native adapter's
rejection and invalid-state feedback. An initial stronger seam check prevented
that existing backend safety test; it was reverted rather than removing the test.
Rendered UI still submits through shared request admission. Native host/session,
Unicode and capability validation remain authoritative.

Validation: 2050 Python tests pass, no skips. Pinned sandbox passes all behavioral,
47 contract and 466 artwork checks, including the original Android malformed-input
checks and new phase/admission/recovery tests. UI gate passes 411 frame + 3 AWT
tests; all 24 instrumentation sources stub-compile. Census/theme/iOS staging/R-stub
and whitespace checks pass. Current census: 660 sources, 205 recognized composables,
757 resource/build inputs. None of these checks establishes a native launch.

The host-sentence scanner's arbitrary >300 host-prose lower bound reached exactly
300 after this legitimate extraction. Instead of lowering it, scanner liveness is
now tested with deterministic Kotlin/Java/Swift fixtures that verify extension,
comment and test-file handling, plus nonempty coverage of every real host tree.
Duplicate-sentence prohibitions and the existing host-literal tolerance are intact.
Remaining source work still includes portable/native hardware workflow/layout
convergence and host tool coordination. Native G8 remains blocked. No commit/push.


### Typed operation-failure presentation (2026-11-20)

`VaultFailureStrings` in the common UI contract owns entry-creation/edit recovery,
encrypted-backup export failures and vault-open/password/hardware-unlock failure
presentation. Desktop maps engine enums exhaustively to shared failure kinds;
common code chooses the creation-versus-editing recovery copy, no-error null
behavior and operation-specific disclosures. The entry-creation submit notice also
moves out of host assembly. No writes, exception payloads, credentials or native
capability/session checks enter this presentation contract.

Preserved semantics include original-entry retention after failed editing, secret
re-entry requirements, backup no-overwrite/partial-file recovery, hardware password
fallback and distinct missing/corrupt/I/O/authentication outcomes. Authentication
and already-existing-vault wording delegate to the existing controller catalogue,
not duplicated literals. Catalogue injection is executable-tested with translated
values. This catalogue is currently adopted by desktop; Android's resource-backed
operation adapters and Apple-specific lifecycle results are not claimed migrated.

Validation: 2052 Python tests pass without skips. Pinned sandbox passes, including
all typed failure cases, null/no-error behavior, editing/creation distinctions,
recovery disclosures and translated catalogue delegation, plus existing 47
contracts and 466 artwork checks. UI gate passes 411 frame + 3 AWT tests; all 24
instrumentation sources stub-compile. Census/theme/iOS staging/R-stub and whitespace
checks pass. These are not native Gradle/Android/iOS launch results.

Census: 661 production sources, 205 recognized composables, 757 resource/build
inputs. Re-measured host-literal guard: Android 78, desktop 124, iOS 113; unchanged
tolerance. Earlier desktop 139 is historical. Remaining source convergence includes
portable/native hardware workflow/layout, host tool coordination and remaining
platform operation outcomes. Native G8 remains blocked by absent toolchains. No
commit or push made.


### OATH account callback admission ownership (2026-11-20)

`HardwareSurface.Oath` now owns admission for the shared native account form's
read/calculate, rename, delete and copy callbacks rather than forwarding raw effects
to the leaf. Busy requests, invalid indices, unsupported optional effects and empty
rename names are refused before invoking host effects. A request hands off at most
one hardware command; repeated callbacks erase the rejected PIN. Dismissal makes
that request inert. Rejected inputs do not consume valid retry admission. Accepted
PIN buffers retain original ownership (no conversion into immutable strings), and
optional effects remain absent when unsupported. Copy requires an idle, unconsumed
request with a present code at a valid account index.

Rename readiness reuses `HardwareInteractionPolicy`, already used by portable
hardware rows and native typed confirmation dialogs. The native HOTP action is
itself explicitly labelled counter-advance consent; portable HOTP retains its
separate one-operation consent toggle. This change does not replace native
session/device/account freshness or expiry checks: host/engine effect validation
remains authoritative, and arbitrary old requests are not globally invalidated by
this local request latch. Hardware close/cancel remains callable during work.

Validation: 2055 Python tests pass without skips. Pinned sandbox passes exhaustive
busy/index/capability/operation combinations, PIN handoff/erasure, consumed/closed
request rejection, null-code copy refusal and rejected-input retry checks, plus all
existing checks, 47 contracts and 466 artwork cases. UI gate passes 411 frame + 3
AWT tests; 24 instrumentation sources stub-compile. Census/theme/iOS staging/R-stub
and whitespace checks pass. Inventory remains 661 sources, 205 composables and 757
resource/build inputs. Native builds/launches remain unverified, and G8 is open.
Portable/native hardware workflow/layout and host tool coordination still require
convergence; this callback-policy change is not full G2 completion. No commit/push.


### Biometric credential-confirmation ownership (2026-11-20)

`SettingsSurface.Biometric` is now the sole assembly owner of the shared biometric
enrollment password form. Android supplies its resource-resolved wording and
native verification callbacks; portable settings supplies the same typed request.
The portable route now passes its busy state (previously omitted) and an input
identity. The shared leaf keys password/error state to that identity instead of
unkeyed remember, preventing draft/error carryover between replacement requests.

Request and leaf callbacks enforce idle/nonempty/bounded password admission, not
just enabled button state. A dismissed request refuses subsequent confirmation;
synchronous verification-error feedback still permits password retry. Fields stay
masked and cleared before handoff or dismissal; requests hold no credential fields
or value-bearing diagnostic strings. Cancel remains available during native work.
Android's direct capability seam retains its native busy/closed guards and backend
validation, just as with the password-change seam. No biometric key-store,
authentication, session or generation logic was moved into UI.

Verification: 2058 Python tests pass without skips. Pinned sandbox passes busy,
empty, oversized, boundary-length, dismissed-request, synchronous-error-retry and
error-source preservation checks plus all existing checks, 47 contracts and 466
artwork tests. UI gate passes 411 frame + 3 AWT tests; all 24 instrumentation sources
stub-compile. Census/theme/iOS staging/R-stub/whitespace checks pass. Inventory:
661 production sources, 205 composables, 757 resource/build inputs. This does not
verify real biometric prompts or native launches. Remaining hardware workflow/
layout and host tool coordination convergence, and native G8, remain open. No
commit or push made.


### Copy/action chooser ownership (2026-11-20)

`ActionChooserSurface` is now the sole assembly owner for the shared copy-field,
sort and entry-action chooser. Android, desktop and portable routes enter this
request. Common admission rejects busy, disabled, out-of-bounds and dismissed
selections, independently of button enabled state. Labels and enabled-index sets
are defensively copied, so later caller mutations cannot retarget displayed choices.
The leaf renders disabled actions as disabled and checks readiness in its callbacks.
Portable sort and more/copy-selection routing now preserves each row's enabled
state and whole-dialog busy state instead of dropping those capability flags.

Desktop maps native clipboard-field enums exhaustively to shared `CopyFieldKind`;
`CopyFieldStrings` owns the labels, including SSH and email password fields.
Android retains its resource-resolved labels and title/cancel payload. No secret
values enter chooser requests, and ordinary classes avoid generated value-bearing
diagnostics. Native clipboard/lifetime checks, password-choice routing, cancellation
and entry identity remain in the existing effect adapters. Selection is not made
single-use: a refused host action can still be retried; dismissal deactivates the
particular presentation request, not arbitrary replacement requests.

Validation: 2061 Python tests pass without skips. Pinned sandbox passes all checks,
including mutable-input snapshots, busy/enabled/index/dismissal matrices and shared
field-label translation, plus 47 contracts and 466 artwork checks. UI gate passes
411 frame + 3 AWT tests; 24 instrumentation sources stub-compile. Census/theme/iOS
staging/R-stub/whitespace checks pass. Census: 663 production sources, 206 recognized
composables, 757 resource/build inputs. Native launches and clipboard integration
are not established by these checks. Hardware workflow/layout convergence, host
tool coordination and native G8 remain open. No commit or push made.


### Hardware enrollment form convergence (2026-11-20, after PR #265)

Portable/Apple hardware enrollment now explicitly routes to the same
`HardwareEnrollmentDialog` used by native Android/desktop enrollment. The portable
row payload remains a compatibility projection for the Apple bridge, not another
rendered PIN/layout owner. `HardwareSurface.EnrollmentTransports` adapts capability
metadata and guarded effects into the existing enrollment request. The leaf owns
PIN masking, input bounds, field lifetime, warnings, status, transport actions and
button layout. Native single-transport hosts retain their existing submit action;
portable NFC/USB capabilities render through optional transport actions in that
same form. No second enrollment composable was introduced.

Enrollment now projects its real busy state; its dedicated renderer explicitly
permits close/cancel during work. Native enrollment's default remains
noninterruptible (`cancelWhileBusy = false`), and generic row-based seed/OATH busy
semantics are unchanged. Started hardware operations still cannot be undone by
cancellation. Common transport requests reject busy/unknown/disabled/duplicate-ID,
oversized-PIN, repeated-command and dismissed-request submissions, erasing rejected
buffers. Empty PIN remains valid for built-in user verification. Accepted buffers
retain original ownership; the portable bridge clears its buffer in a finally
block after its existing string-based draft/action handoff. Swift still consumes
the draft PIN and validates session/generation, transport and callback lifetime.
Failures/status remain visible without falsely converting them into terminal
success or disabling explicit retry after a fresh projection.

Validation: 2064 Python tests passed with zero skips after bootstrapping the pinned
sandbox toolchain. Pinned sandbox passed including new transport admission,
mutable-capability-snapshot, PIN ownership/erasure, empty-PIN and busy projection
checks, 47 contracts and 466 artwork checks. UI gate passed 411 frame tests and 3
AWT tests; desktop host and Apple/Android seams type-checked against stubs, and all
24 Android instrumentation sources stub-compiled. Census/theme/iOS staging/R-stub
and whitespace checks pass. Inventory remains 663 production sources, 206 recognized
composables, 757 resource/build inputs.

No native Gradle/Android SDK/ADB/Xcode tools are available in this workspace; actual
native launch, enrollment transport integration and biometric verification remain
unverified (G8 open). Seed-copy and OATH account workflows/layouts still need
convergence, as does remaining host tool coordination. This closes the enrollment
form split, not the entire hardware or shared-GUI issue. No commit or push made on
this branch.


### Hardware seed-copy form convergence (2026-11-20)

Portable/Apple seed-copy candidate selection and transport confirmation now render
through the existing `HardwareCopyDialog`, the same leaf used by Android/desktop.
`HardwareSurface.SeedCopyTransports` supplies candidate labels, selection, touch,
transport capability and explicit-consent policy. Portable rows remain bridge
metadata, not a second rendered password/touch/consent/layout owner. The selected
account name and seed-export/HOTP/cancellation disclosures remain visible; localized
payload words are adapted through `HardwareCopyStrings`, without introducing new
English strings or changing native single-transport wording.

The shared form owns masked PIN/password state, touch selection and a false-by-
default seed-export consent toggle. It clears the password and consumes local
consent before transport handoff and on dismissal. Capability and busy gates apply
to both rendered buttons and common request callbacks; rejected/unknown/disabled/
invalid-selection/repeated/dismissed requests erase PIN buffers. Accepted buffers
retain original ownership. The portable adapter passes password/touch/consent via
its existing bridge then erases the buffer in finally. Native Swift still checks
session/generation, the exact selected entry's compact identity and one-operation
consent, consumes password/consent, and rejects late callbacks. No hardware/storage
operations moved into UI.

Important contract change: seed-copy transport rows now project only transport
capability and busy state, not the old draft consent bit. Consent is deliberately
local to the shared rendered form and enforced again by the typed request and native
effect. Tests now check that complete chain rather than equating capability rows
with authorization. `summary.busy` is projected to the dedicated copy form; its
close/cancel remains available. Row-based OATH retains per-row busy handling.
Android/desktop confirmation defaults and touch defaults remain unchanged; this
change does not silently impose a new consent-checkbox workflow on native hosts.

Validation: 2067 Python tests passed with no skips. Pinned sandbox passed including
exhaustive busy/capability/consent/touch/selection combinations, unknown-transport,
repeated/dismissed callback rejection, PIN ownership/erasure and candidate routing,
plus 47 contracts and 466 artwork checks. UI gate passed 411 frame + 3 AWT tests;
24 instrumentation sources stub-compiled. Census/theme/iOS staging/R-stub/whitespace
checks pass. Inventory remains 663 production sources, 206 recognized composables,
757 resource/build inputs. Native launch/device integration remains unverified.

Enrollment and seed-copy form splits are now converged. OATH account workflow/
layout, remaining host tool coordination and native G8 remain open. No commit or
push made on this branch.


### OATH account rename/delete confirmation convergence (2026-11-20)

Portable OATH rename/delete confirmation now uses the same shared typed forms as
native Android and desktop account actions. `HardwareAccountConfirmationSurface`
is their sole assembly owner; Android adapters, the native OATH account list and
portable routing all construct its requests. The portable account list still uses
row rendering when neither confirmation is selected; it is not claimed converged.

The common leaf owns masked password input, exact RENAME/DELETE typing, name fields,
readiness, single-use confirmation and secret clearing. Requests add busy,
capability, field/PIN bounds, repeated-command and dismissed-request admission;
rejected PIN buffers are erased without consuming valid retry admission. Existing
native session/device/account identity checks and hardware-ID rename validation
remain authoritative. Portable confirmation passes the actual user-entered fields
through the existing native draft/action bridge only after the common form accepts
the typed word, then clears the PIN buffer and password draft even on refusal.

Portable warnings now carry selected-index metadata and rename capability; equal
account labels cannot reuse the same confirmation input key. Native validation
refusals display a safe error and advance a common form-attempt identity, allowing
fresh re-entry rather than leaving a consumed confirmation stuck. Existing payload
warnings and field/action words are preserved through the shared strings value;
native title/cancel semantics remain unchanged. Portable Close still dismisses the
hardware surface, while native nested Cancel returns to its account list.

Validation: 2070 Python tests pass without skips. Pinned sandbox passes request
busy/capability/name/PIN-bounds/one-shot/dismissal matrices, optional empty-password
handoff, PIN ownership/erasure and equal-label index/capability projection checks,
plus existing checks, 47 contracts and 466 artwork tests. Retry routing and exact
word-to-native handoff have source guards and stub compilation, not native UI
execution proof. UI gate passes 411 frame + 3 AWT tests; all 24 instrumentation
sources stub-compile. Census/theme/iOS staging/R-stub/whitespace checks pass.

Inventory: 664 production sources, 207 recognized composables, 757 resource/build
inputs. Native launch/device integration (G8), OATH account-list/transport/code
workflow convergence and remaining host tool coordination stay open. No commit or
push made on this branch.


### Local hardware-unlock removal workflow convergence (2026-11-20)

Portable removal now routes through `HardwareSurface.Removal`, the same common
confirmation/progress/result owner used by desktop, instead of generic rows.
`PortableHardwareRemovalPhase` in the UI contract is the canonical CONFIRM,
REMOVING, REMOVED and FAILED lifecycle; the existing foundation phase name is a
source-compatible typealias, not another state machine. The portable compatibility
payload carries phase metadata on its info row; the renderer never infers an
outcome from translated status text and fails closed for missing/unknown phases.

Apple projects native outcome state explicitly. The effect adapter resets only
when opening a fresh operation, checks session/generation and idle/CONFIRM state,
sets REMOVING before the deletion and records REMOVED or FAILED afterwards. Direct
repeated commands cannot remove again after either terminal outcome. Common request
callbacks are also one-shot and inert after dismissal. Progress/results acknowledge
or close; only CONFIRM invokes deletion. Terminal acknowledgements no longer leave
a live remove action in the portable UI. A failed attempt must be explicitly reopened
before retry, matching the existing shared native workflow; there is no automatic
retry. Original local-only/no-revocation warnings and outcome messages are preserved.

Verification: 2073 Python tests passed with zero skips. Pinned sandbox passed phase/
busy projection, translated/equal-status independence, repeated/dismissed-callback
and acknowledgement tests plus all existing checks, 47 contracts and 466 artwork
checks. UI gate passed 411 frame + 3 AWT tests, and all 24 Android instrumentation
sources stub-compiled. Source guards cover Swift outcome transitions and pre-effect
admission; they do not compile Swift or establish the Kotlin/Native enum bridge at
runtime. Census/theme/iOS staging/R-stub/whitespace checks pass.

Inventory remains 664 production sources, 207 composables and 757 resource/build
inputs. Native launch/device/Kotlin-Native integration verification (G8), OATH
account-list/transport/code workflow convergence and remaining host tool coordination
remain open. No commit or push made on this branch.


### Portable/desktop OATH reader form convergence (2026-11-20)

The portable OATH account list no longer falls back to generic row rendering.
Read transports, the masked password field, one-operation HOTP consent, per-account
calculation/rename/delete actions, unsupported-rename explanations, standalone code
and copy action now render in `HardwareOathDialog`, the same form desktop uses.
Single-transport native defaults remain unchanged, including explicit HOTP action
wording and per-account code display. Portable capability labels, details and code
headings remain payload-resolved. Actions now group by account in the common native
layout instead of separate portable calculate/delete/rename runs.

`HardwareOathTransportControls` carries immutable snapshots of read/account
capabilities with guarded callbacks. It enforces busy/index/counter-consent,
transport support, unique native index/transport identity, one-shot command,
dismissal and PIN-length admission. Rejected PIN buffers are erased; accepted
buffers retain ownership. Mutation selection goes through existing native actions
and then the already-converged typed confirmation forms. Copy requires an idle,
active request with a present code; native expiry validation remains authoritative.
Common-form counter consent starts false and is consumed with each read/calculation;
password and consent bridge drafts are cleared after handoff/refusal. Safe native
refusals reset the form-attempt key for re-entry, not automatic device retries.

Compatibility rows now carry explicit account-label/counter metadata. Calculation
rows project capability/busy state rather than the old draft consent bit; the common
rendered button, request and native effect enforce consent. Unknown counter metadata
is treated as counter-based (fail closed). Existing Swift generation, foreground,
hardware-busy, account and code-expiry checks are retained; no native effects were
moved into presentation and no stronger native account-freshness proof is claimed.

Validation: 2076 Python tests pass with zero skips. Pinned sandbox passes read/
calculation busy-capability-counter-consent matrices, native-index handoff,
unsupported/ambiguous mutation rejection, unknown transport, empty-password,
repeated/dismissed command and PIN ownership/erasure checks, plus all existing
checks, 47 contracts and 466 artwork cases. UI gate passes 411 frame + 3 AWT tests;
all 24 instrumentation sources stub-compile. Census/theme/iOS staging/R-stub and
whitespace checks pass. None of this is native UI or hardware-integration proof.

Inventory: 665 production sources, 207 recognized composables, 757 resource/build
inputs. Portable/desktop reader form split is closed; Android's hardware overview
still uses `HardwareKeysComposeView` and host-projected account/action ordering in
`HardwarePageController.publishHardwarePage`, which needs further convergence.
Remaining host tool coordination and native build/launch/integration G8 stay open.
No commit or push made on this branch.


### Android hardware overview projection convergence (2026-11-20)

`HardwarePageProjection` in common `ui-contract` now owns overview group/action
ordering, revision-bound account keys, busy enablement, account/code labels and
the live-HOTP-only Next row. `HardwarePageAction` moved unchanged in API from the
JVM model source set into that contract; all native/JVM consumers retain its
package. Android supplies localized words and expiry-filtered typed account data,
not `PortableToolItem`/group assembly. The existing shared overview renderer and
PIN clearing remain. The overview and OATH reader are distinct navigation
surfaces; this does not assert that their different operations are interchangeable.

Native dispatch retains session/busy/dialog, revision, account identity/expiry and
HOTP consent/effect checks. The projection has no clock, engine, platform or
Compose dependency; typed account diagnostics redact labels and codes.

Validation: 2079 Python tests, zero skips; complete sandbox including 52 common
contract tests and 466 artwork cases; 411 frame tests plus 3 real headless AWT
tests; all 24 instrumentation sources stub-compile. Census/theme/iOS resource
staging and whitespace checks pass. Five new common tests cover ordering/translated words, empty accounts,
HOTP/TOTP/live/expired rows, busy identity preservation, revision rejection,
malformed keys, input snapshotting and redacted diagnostics. Three Python guards
pin host/common ownership and retained native authority. The previous action
vocabulary tests remain; their source assertions now follow the common owner
instead of requiring row assembly in Android. Native device/package/build G8 and
remaining host tool coordination are still open. No native execution is claimed.

Inventory: 666 production sources, 207 recognized composables, 757 resource/build
inputs. No commit or push made on this branch.


### Expanded settings/backup projections and canonical card display (2026-11-20)

The settings and backup Activity overviews no longer construct rows, sections or
presentation enablement. `SettingsOverviewProjection` and `BackupOverviewProjection`
in common `ui-contract` own these rules and use canonical `sharedPageGroups` with
`VaultPageBody`/`PortablePageChrome`. The settings adapter supplies a nonsecret
snapshot and an exhaustive localized-word mapping. The backup adapter supplies
native capabilities and words (including its existing short encrypted-backup
labels and timestamp wording). Session/picker/encryption/capability guards remain
independently enforced by the native action handlers; presentation is not authority.
Platform-specific settings capabilities remain explicit, not silently offered on
hosts without those services.

The prior Android-backup inventory test compared two empty sets because that page
reads TOOLS/ANDROID rather than the iOS-only BACKUPS rows. It now follows the live
projection/body, checks the real tools catalogue and verifies enum label resolution.
The settings catalogue, section-heading and reachability guards now follow the
common owner instead of demanding row construction in the Activity. Five executable
common tests cover translated words, catalogue section/order, the complete settings
capability matrix, backup readiness/export/restore/handoff combinations, immutable
capability snapshots and rejection of invented rows. Three source guards pin the
host/common boundary and retained native dispatch guards.

`SettingsSurface.CardDisplay` now owns the single complete display-settings form
assembly across Android, desktop and portable/Apple routes. Every route submits
one `PortableCardDisplaySelection`; the formerly parallel partial-save callback
cascades are removed from desktop and portable assembly. The obsolete JVM
`CardLayoutDialog.kt` adapter is deleted. Desktop's request converts engine enums
and all display fields into a portable selection, while persistence, save-before-
apply, stale request and lifetime checks remain native. Existing leaf compatibility
callback parameters remain common implementation details, not host-selected routes.

The request guards busy/dismissed saves and invalid token grouping, allows explicit
retry after persistence failure, and preserves the stored minimize-on-copy value
when that platform does not expose the field. Android/portable keep concrete token
grouping; desktop keeps its default-grouping option. Android words and the portable
busy/error message are retained. New behavioral checks cover the shared request's
admission/capability/retry matrix, every desktop engine enum and every display field;
three source guards pin the sole leaf caller and complete portable draft handoff.
Existing source assertions now follow the canonical complete-save route rather than
requiring unused partial-save assembly. Named parity citations were refreshed without
changing their verdicts.

Validation: 2085 Python tests pass with zero skips. Full sandbox passes, including
the card-display matrix, 57 common contracts and 466 artwork cases; all 24
instrumentation sources stub-compile. UI gate passes 411 frame + 3 AWT tests.
The separately refreshed desktop gate passes 491 of 493 tests, with its two
existing classpath-artwork assumption skips (the no-Gradle harness does not stage
those packaged resources); this is not a zero-skip desktop or packaging claim.
Census/theme/resource staging/R-stub and whitespace checks pass.
Inventory: 667 production sources, 206 recognized composables, 757 resource/build
inputs. G2 still includes other host-owned tool coordination; G8 still needs actual
Gradle/package/Android/Xcode/device evidence. No native execution, commit or push
is claimed.


### Session automatic-backup form convergence (2026-11-20)

Desktop and portable/Apple automatic backup now use `AutomaticBackupSurfaceContent`
and the single `AutomaticBackupDialog` leaf. The portable route no longer falls
through to generic rows. Explicit `PortableAutomaticBackupPresentation` metadata
carries service state and localized words through submission-state decoration;
no encryption mode, enabled phase, numeric policy or busy state is inferred from
translated text. The controller now forwards its automatic-backup word catalogue.
A metadata-less route is close-only, never an actionable generic fallback.

The common form supports either desktop path entry or native folder selection.
The portable adapter ignores display-folder strings for effects: Swift retains
its selected directory capability and default vault-folder URL. Password/confirmation
drafts are cleared in the bridge's finally block; the leaf clears attempted
submissions in finally, mode switches, folder-picker requests and dismissal.
Immutable String copies cannot be physically zeroized; no such guarantee is made.

The request checks configuration/service busy state, enabled phase, password/policy/
folder bounds and snapshot/picker support. Successful configuration is accepted
once per request; failed configuration can retry, and synchronous reentrant
configuration is refused. Dismissal retires the request. Run-now needs an enabled
idle service; disable remains available to cancel a running worker, but not during
an already pending configuration submission. Native foreground/session/generation,
folder, encrypted persistence, scheduler and one-use password checks remain
independent authority. Android's OS-backed automatic-backup policy is a different
platform service and was not silently replaced by foreground-session scheduling.

Validation: 2088 Python tests pass with zero skips; full sandbox passes the new
request capability/readiness/mode/bounds/retry/reentrancy/dismissal matrix, 59 common
contracts and 466 artwork cases. UI gate passes 411 frame + 3 AWT tests; all 24
instrumentation sources stub-compile. Refreshed desktop gate: 491 passed, zero
failures, two existing classpath-artwork assumption skips out of 493 tests. Resource,
census, R-stub and whitespace checks pass. Inventory: 668 sources, 207 recognized
composables, 757 resource/build inputs. G2's remaining entry/tool coordination and
native/package/device G8 are still open; no native execution, commit or push.


### Read-only email details and explicit visibility (2026-11-20)

Read-only email details now enter `EmailEditorSurface.Details` from the native
JVM adapter and portable/Apple route. This common request is the sole caller of
`SharedEmailDetailsDialog`, snapshots the supplied row list, exposes only available
idle toggle/settings/password actions, retires callbacks on dismissal and redacts
its diagnostics. The leaf still remembers no values and provides no saveable or
selectable credential copies. Missing rows remain unavailable; missing toggle
capability no longer invents an action key. Empty email-detail lists with a toggle
still reach the shared email form rather than generic detail rows.

`VaultOperationSurfaces` now carries visibility in the toggle row's explicit
`checked` state. The renderer no longer compares a translated title to an English
wording object. The new common test exercises both identical and reversed show/
hide translations. Rendered words still come from the existing host wording values.
The request does not reveal credentials: native services still supply the displayed
rows and authorize effects. Desktop re-resolves request/reveal/lifetime on edit or
toggle; the existing Swift session and email-detail toggle authority is retained.
No stronger iOS card-reveal requirement or device proof is asserted by this change.

Validation: 2091 Python tests pass with zero skips. Full sandbox passes, including
60 common contract tests and 466 artwork cases; all 24 instrumentation sources
stub-compile. UI gate passes 411 frame + 3 AWT tests. Refreshed desktop gate:
491 passed, zero failures, two existing classpath-artwork assumption skips out of
493 tests. Census/theme/resource staging/R-stub and whitespace checks pass.
New request tests cover row snapshotting, nullable data,
busy/capability combinations, equal translated words, diagnostic redaction and
post-dismissal refusal. Three source guards pin leaf ownership, metadata and native
effect handoff. Existing wording/adapter assertions were updated to follow the
common owner without removing their leaf/default-word checks.

Inventory remains 668 production sources, 207 recognized composables and 757
resource/build inputs. Remaining G2 entry/tool coordination and native/package/
device G8 are still open. No native launch, commit or push is claimed.


### Standalone entry-action presentation convergence (2026-11-20, after PR #265)

`EntryActionSurfaceContent` is now the sole standalone selector/caller for shared
PIN, numeric counter/preference, tags, artwork, details and QR leaves. Android
adapters, JVM artwork, nested vault-entry forms and portable dispatch project
values/effects into its typed requests instead of calling these leaves directly.
Desktop's QR/tags/artwork/counter/details switch and local surface enum have been
removed: `PortableEntryActionKind` and common `EntryActionPresentation` select the
request. Desktop filters details/QR values with its current reveal authority before
projection; native submit callbacks still recheck session, identity, reveal and
persistence. Invalid/unavailable desktop QR/details dismiss through a common
composition effect, not a render-time native mutation.

Requests snapshot maps, action labels and artwork catalogs, redact diagnostics,
and reject busy/dismissed callbacks, unknown artwork, out-of-range detail actions,
invalid new tags and overlong numeric input. Legacy stored tags are retained rather
than silently normalized. Tag controls now expose busy state in their enabled
semantics as well as callback admission. Native validators remain authoritative;
requests are retryable until dismissed. QR bounds are checked before multiplication
using Long arithmetic; malformed portable QR uses the same shared details leaf
with the existing localized information payload, not a second generic dialog.
The existing static Inter weights and Windows empty-FontFamily fix are unchanged.

Validation: 2094 Python guards pass without skips; all pinned Kotlin sandbox checks
pass, including two new behavior matrices for request admission, snapshots,
dismissal, QR overflow, translated payloads and all six common tool-selection kinds.
60 contract tests and 466 artwork checks pass. Desktop: 491 passed of 493, no failures,
with the same two packaged-thumbnail assumption skips. UI: 411 frame tests plus
3 AWT tests pass; all 24 Android instrumentation source files stub-compile.
Census/theme/iOS-staging/R-stub/whitespace checks pass. Census: 670 production
sources, 209 recognized composables, 757 resource/build inputs. These are source/
stub checks, not native Compose interaction or packaging proof. Remaining editor/
tool assembly G2 and native/package/device G8 stay open. No native launch, commit
or push is claimed.


### Editor-routing policy convergence (2026-11-20, after PR #265)

Common `EntryEditorRouting.creation` now owns category-to-mode/kind defaults for
Android, desktop and Apple creation. Hosts pass stable model category identifiers,
not localized labels, and translate the returned manual kind into their native
entry enum. The duplicate Swift `categoryKind` function and Android/desktop
category tables are removed. `EntryCreationMode` now lives in `ui-contract` (same
package/API), rather than being declared by a Compose renderer. Null/unknown
categories retain manual TOTP; notes and SSH retain NOTE/SSH_KEY defaults.

Desktop's email-account/connections/credentials/password/manual edit precedence
now comes from one common decision. Email sub-operation metadata wins over generic
password capability; connections has deterministic priority if a malformed caller
supplies both email sub-operation flags. This selects one kind, not multiple
simultaneously mounted editors. Native initial-value conversion, request identity,
reveal/lifetime checks, retry and persistence effects remain unchanged. Mode-switch
epoch revocation and draft ownership stay in the existing shared editor.

This is policy convergence, not a claim that editor assembly is complete. Desktop
still projects the five typed editor requests through separate native adapters;
portable edit dispatch needs to be reconciled with that request boundary before
closing G2. Native G8 remains open, including Swift/Kotlin-Native compilation of
the new common creation call. No native execution, commit or push is claimed.

Validation in this slice: 2098 Python guards pass without skips; the pinned sandbox
passes all checks, including 62 common contract tests (two new routing tests with
all 16 edit-flag combinations and stable/unknown creation categories), plus 466
artwork checks. Desktop: 491/493 pass with the same two packaged-artwork assumption
skips; all 24 instrumentation sources stub-compile. The initial UI pass caught a
nullable desktop creation category; the adapter now passes the safe empty fallback,
matching the old `when` default, and its source guard asserts that conversion.
Final UI gate passes: 411 frame tests and 3 AWT tests; desktop/Android/iOS host
seams type-check against stubs. Census/theme/iOS-resource/R-stub/whitespace checks pass.
Census: 672 production sources, 209 recognized composables, 757 resource/build inputs.
The Windows empty-FontFamily fix and generated static Inter weights are unchanged.


### Common edit-request assembly (2026-11-20, after PR #265)

`EntryEditPresentationContent` now selects and renders the desktop edit family.
`ComposeMain` supplies five lazily evaluated, narrowly typed portable request
projections instead of five conditional composable render branches. The common
owner invokes only the selected manual/password/account/connections/credentials
projection. Unavailable native initial values produce no editor, not a fallback
with a different draft. Request/presentation diagnostics are redacted and the
router does not remember, save or serialize drafts or expose composable render
slots. Native model types remain outside common code.

Standalone JVM email-settings/password/account and password-entry adapters now
reuse the exact same pure projection functions as desktop routing. Existing
lossless model conversions, connection/credential secret sanitization, translated
wording, error/retry state and callback identities are retained. Manual edit has a
pure portable projection with editing fixed true; creation remains in its existing
common navigation owner. The desktop initial-value queries now run only when their
projection is selected, rechecking current native request identity each composition
instead of retaining an initial-value lookup after that request expires. Leaf draft
state and input keys remain the editor's responsibility; native submission still
checks current session, reveal, lifecycle and persistence authority.

Validation: 2101 Python guards pass without skips. A new sandbox behavior matrix
checks every kind, lazy selection, exact request identity, no unsolicited effects,
redacted diagnostics and no unavailable-projection fallback. The pinned sandbox
passes all checks, 62 common contracts and 466 artwork checks. Desktop: 491/493
pass, same two packaged-artwork assumption skips. All 24 instrumentation sources
stub-compile. UI gate passes 411 frame + 3 AWT tests and stub host compilation.
Census/theme/iOS-resource/R-stub/whitespace
checks pass. Census: 673 production sources, 210 recognized composables, 757
resource/build inputs. Remaining G2 includes duplicated archive/note action
visibility policy in the native and portable projections; G8 still needs actual
native/package/device builds and launches. No native execution, commit or push is
claimed; Inter/static-weight policy and Windows startup fix remain unchanged.


### Common editor action visibility (2026-11-20, after PR #265)

Common `EntryEditorActionPolicy` now owns password-details versus archive-export
visibility and manual OTP/SSH-details availability. Android, desktop and portable
adapters no longer independently choose null callbacks based on archive or note
kind. They supply effects; the typed request renderer and direct common leaves
apply the same policy. Notes and unknown/manual-ineligible kinds have no metadata
action, and creation/busy states cannot admit these actions. Password details and
archive export are mutually exclusive. The leaves recheck policy at click time
before clearing password drafts or invoking the supplied native effect.

Native effect checks remain deliberately independent: live entry identity,
session/reveal/lifecycle, actual password/archive type, metadata formatting support,
file picker and persistence readiness are not replaced by a presentation predicate.
Password draft clearing/visibility reset still precedes the accepted effect, while
manual details retains its existing draft behavior. Static Inter resources and the
Windows empty-FontFamily startup fix are unchanged.

Validation: 2104 Python guards pass without skips (repeated after the final edits).
The pinned sandbox passes all checks, 64 contract tests and 466 artwork checks;
new contracts cover every edit/archive/busy combination and supported/note/unknown/
localized-kind matrices. Desktop passes 491/493 tests with the same two existing
packaged-artwork assumption skips. UI passes 411 frame + 3 AWT tests; all 24 Android
instrumentation sources stub-compile. Census, theme, iOS-resource, R-stub and
whitespace checks pass. Census: 674 production
sources, 210 recognized composables, 757 resource/build inputs. These results do
not certify native builds, device interactions or packages. Remaining G2 mode/
tool-flow projection review and native G8 remain open. No commit or push made.


### Editor mode and tool admission convergence (2026-11-20, after PR #265)

Creation-navigation and edit-only tool admission now use common
`EntryEditorActionPolicy` from typed requests, direct common leaves and creation
navigation. Portable manual/email projections no longer independently null out
mode-switch/tag/delete callbacks based on editing metadata; they project editing
once, supply effects and retain only native capability checks such as canShowQr.
Android's URI-import projection similarly retains the optional native effect and
request-identity guard without a second edit-mode presentation decision.

The common owner suppresses creation switches while editing/busy and edit tools
while creating/busy. All direct manual/password/email creation-switch controls
check the same policy before clearing drafts or invoking effects. Manual/password
edit controls also check common admission before accepted effects and retain their
existing clear-before-tag/delete behavior. The common creation router no longer
repeats per-callback edit/null policy; its navigation still rejects editing,
unavailable modes, same-mode requests and stale switch epochs. Editor fields and
mode-specific content are not hidden just because a form is busy.

Validation: 2107 Python guards pass without skips, repeated after the final edits.
Pinned sandbox passes all checks, 65 contracts and 466 artwork checks. Contract
coverage adds the complete editing/busy disjoint-mode matrix; the sandbox editor-
family matrix checks edit-tool admission across all three families/catalog states.
Desktop passes 491/493 tests, with the same two packaged-artwork assumption skips.
UI passes 411 frame + 3 AWT tests; all 24 Android instrumentation sources stub-
compile. Census/theme/iOS-resource/R-stub/whitespace checks pass. Census remains
674 production sources,
210 recognized composables, 757 resource/build inputs. G2 still needs the recorded
export-selection/tool-flow review; G8 still requires native/package/device checks.
No native execution, commit or push is claimed. Font/startup policy is unchanged.


### Credential-export checklist convergence (2026-11-20, after PR #265)

Email/FairEmail and Thunderbird account/credential selection now enter common
`CredentialExportSelectionContent` from Android, desktop and portable/Apple.
The owner assembles the existing checklist leaf through `ConfirmationSurface`,
snapshots labels/initial indices, redacts diagnostics and rejects empty, invalid,
busy and dismissed submissions before native effects. Accepted index sets are
copied; dismissal is idempotent. Selection remains retryable while active, rather
than consuming a request before the native picker/write can accept it.

Desktop email/Thunderbird SELECT-versus-consent/result presentation now also lives
in common `CredentialExportPresentationContent`; native status mapping projects a
notice or a lazy selection request, not separate composable render branches.
Progress/results do not evaluate the candidate projection. Existing plaintext
consent wording and write/acknowledgement semantics remain in their common owner.
Native file pickers, live request/generation/lifetime checks, candidate-ID mapping,
exclusive file writes, buffer wiping and result identity remain platform effects.

Android's export-only window seam subclasses the generic checklist host to retain
its headless/native compatibility API, but delegates rendering and direct selection
admission to the common credential request. Its initial selection remains empty,
matching the old Android default; desktop still preselects all candidates, and
portable still preserves its explicit checked-state projection. Labels and native
localized warnings are preserved. Generic search/settings checklists remain on
their existing owner, not conflated with a credential export request.

Validation: 2110 Python guards pass without skips, repeated after the final edits.
Pinned sandbox passes all checks, 65 contracts and 466 artwork checks. New behavior
checks cover mutable labels/initial/submitted selections, invalid/empty/busy/
dismissed admission, retry, localization/redaction and lazy selection across every
plaintext consent/progress/result phase. Desktop passes 491/493 tests with the same
two packaged-artwork assumption skips. UI passes 411 frame + 3 AWT tests; all 24
Android instrumentation sources stub-compile. Census/theme/iOS-resource/R-stub/
whitespace checks pass. Census: 675
production sources, 213 recognized composables, 757 resource/build inputs.
Remaining G2 includes archive/password export phase assembly and tool-flow review;
native/package/device G8 is still open. Font/startup policy is unchanged. No native
execution, commit or push is claimed.


### All plaintext-export phase assembly convergence (2026-11-20, after PR #265)

Common `PlaintextExportPresentationContent` now owns selection-versus-consent/
progress/result rendering for archive, browser-password, email/FairEmail and
Thunderbird desktop exports. The previous credential-only phase selector was
removed, not retained as an alternate path. Its credential checklist remains the
shared selection owner across Android/desktop/portable; archive/password selection
continues through the same common `TransferSurface` leaves as portable/native
adapters. No alternate archive/password dialog or composable slot was introduced.

Desktop now projects native status to a notice or a lazy, narrowly typed
Archive/Password/Credentials selection request. Native file pickers, candidate/group
mapping, live request/lifetime checks, explicit plaintext write confirmation,
exclusive writes, buffers and result delivery remain native effects. Metadata and
callback identities are forwarded unchanged. A consent/progress/result phase never
evaluates a candidate projection; an unavailable selection renders nothing rather
than falling back to another export type. The request wrappers redact diagnostics
and do not save, remember or serialize drafts/entries/files/secret bytes.

Validation: 2113 Python guards pass without skips, repeated after the final edits.
The pinned sandbox passes all checks, 65 contracts and 466 artwork checks. The
retained credential-selection matrix uses the generalized owner; a new behavior
matrix covers all three selection types and all four kinds/five notice phases,
checking exact request identity, lazy evaluation, no selection-side effects and no
unavailable-request fallback. Desktop passes 491/493 tests with the same two
packaged-artwork assumption skips. UI passes 411 frame + 3 AWT tests; all 24 Android
instrumentation sources stub-compile. Census/theme/iOS-resource/R-stub/whitespace
checks pass. Census: 676
production sources, 213 recognized composables, 757 resource/build inputs. G2 still
includes the URI-import/camera/tool-handoff review recorded above; G8 still requires
native/package/device verification. No native execution, commit or push is claimed.
Inter/static-weight and Windows startup policies remain unchanged.


### Common URI-import/camera handoff (2026-11-20, after PR #265)

Common `UriImportFlowContent` now owns the URI-form versus desktop camera-config
handoff. `UriImportNavigation` keeps credential-free phase/epoch state, rejects
unavailable/stale/repeated transitions, revokes the camera epoch before accepted
capture effects, and closes on disposal. Desktop's `showCameraCapture` state and
separate camera/URI rendering branches are removed. Its `CameraCaptureRequest`
projects only default device wording, native availability and guarded capture;
request diagnostics redact the device string. Native captures are bound to the
original import request instead of looking up a replacement pending request at
click time. Live session/lifetime/request checks remain in the native effect.

Android and portable/Apple URI paths also enter the common flow. With no desktop
configuration request, the original native live-scanner callback/request is passed
through unchanged; no desktop FFmpeg/device fields are shown on mobile. URI/image
review metadata, strings and non-camera callbacks are forwarded exactly. Returning
from desktop config remounts the URI leaf as before; this change does not promise
new cross-form draft retention. File picking, camera permission, frame capture,
process cancellation/time limits, decoding and image review remain native effects
or their existing shared leaves.

The camera leaf and request now share device validation: nonblank, at most 256
characters, and no ISO controls. Invalid defaults/callback payloads cannot bypass
validation merely because the text-change filter did not run. No device value is
normalized or silently rewritten.

Validation: 2116 Python guards pass without skips, repeated after the final edits.
Pinned sandbox passes all checks, 65 contracts and 466 artwork checks. New behavior
matrices cover every transition/epoch, stale/repeated/cancelled/disposed captures,
unavailable native authority, device boundaries/control characters, and exact URI
metadata/callback handoff without unrelated effects. Desktop passes 491/493 tests
with the same two packaged-artwork assumption skips. UI passes 411 frame + 3 AWT
tests; all 24 Android instrumentation sources stub-compile. Census/theme/iOS-
resource/R-stub/whitespace checks pass. Census: 677 production sources,
214 recognized composables, 757 resource/build
inputs. G2 still needs remaining startup/tool-handoff review; native/package/device
G8 remains open. No native capture, launch, commit or push is claimed. Inter/static-
weight and Windows startup policies remain unchanged.


### Common locked-startup presentation (2026-11-20, after PR #265)

Common `StartupPresentationContent` now selects setup versus unlock from a native
initialization value using lazy, narrowly typed requests. Desktop and the Apple
Compose bridge no longer independently choose those leaf renderers. Android's
setup/authentication lifecycle adapters project the same `StartupSurface.Setup`/
`Unlock` requests. `StartupSurfaceContent` is the sole caller of both common leaves;
no second setup form, credential field, typography, frame or platform fallback was
introduced. The now-uncalled JVM `UnlockScreen` composable adapter was removed;
its file retains only the pure `unlockPresentation` wording/effect conversion used
by desktop routing.

Every original unlock parameter is forwarded, including modifier, title/context,
busy/error/hint, quick/security-key/biometric capabilities, host submit readiness
and the protected credential slot. Android's AndroidView policy container still
hosts `SharedCredentialInput` with its existing accessibility/autofill protection,
foreground/closed/busy admission, clear/take and focus behavior. Setup retains the
same wizard state, translation/chrome, validated create/restore/finish callbacks
and native operation ownership. Apple close and guarded action effects remain;
no native authentication, root-controller installation, session authority or
credential-saving policy moved into the presentation request.

Validation: 2119 Python guards pass without skips, repeated after the final edits.
Pinned sandbox passes all checks, 65 contracts and 466 artwork checks. New behavior
coverage checks lazy selection/identity, no unrelated credential projections or
native side effects, unavailable-request behavior, redacted diagnostics, setup
state/wording, native policy-slot payload and lossless JVM string/effect projection.
Desktop passes 491/493 tests with the same two packaged-artwork assumption skips.
UI passes 411 frame + 3 AWT tests; all 24 Android instrumentation sources stub-
compile. Census/theme/iOS-resource/R-stub/whitespace checks pass. Census: 678 production sources,
215 recognized composables, 757 resource/build inputs. G2 still needs final source-
closure review of remaining lifecycle/tool projections; native/package/device G8
remains open. No native execution, commit or push is claimed. The static Inter and
Windows startup-font policies are unchanged.


### Portable page/dialog layer assembly (2026-11-20, after PR #265)

The final source-ownership review found an application layout still in the Apple
bridge: a native-source `Box` selected and stacked a tools page and dialog.
`PortableSurfaceLayersContent` in common `SharedPortableSurface.kt` now owns that
geometry, page-before-dialog order, empty projection, shared page argument assembly
and dialog-leaf invocation. The bridge projects `PortablePageRequest` and
`PortableDialogRequest`; the latter explicitly carries native platform/library/
wording/artwork values and the original epoch-qualified dialog key. Both request
diagnostics are redacted. No alternate page, dialog, field or text style was added.

Native action authority is unchanged: page/dialog callbacks capture their own
slot epoch/key, inactive or replaced callbacks are refused, failures return to the
originating slot, and dismissal uses the same guarded action path. Native root
installation, frame delivery/revocation and independent page/dialog lifetimes
remain intact. The source import fence now rejects Compose Material widgets,
foundation layout/text primitives and text-style ownership in every production
non-common Kotlin source set; only the raw Android camera-preview fill modifier
is exempt. Desktop window sizing is a native host parameter, not a page layout.
This lexical fence complements existing per-family/delegation guards; it is not a
resolved call graph or an assertion that all possible UI fragmentation is gone.

Validation: all 2123 Python tests pass without skips, repeated after the edits.
Pinned sandbox passes all checks, 65 contracts and 466 artwork checks. New behavior
coverage checks request payload/callback identity, separate page/dialog effects,
refusal propagation, native-guard preservation and redacted diagnostics. New source
guards check empty/page/dialog stacking, leaf forwarding and native guard ownership.
Desktop passes 491/493 tests with the same two packaged-artwork assumption skips;
UI passes 411 frame + 3 AWT tests; all 24 Android instrumentation sources stub-
compile. Census/theme/iOS-resource/R-stub/whitespace checks pass. Census: 678
production sources, 216 recognized composables, 757 resource/build inputs. G2
remains open for portable page-stack transition and JVM page projection review;
G8 still requires actual native builds, resource linking, packaged launches and
OS-service/device scenarios. No native execution, commit or push is claimed.
Inter static weights and the Windows empty-FontFamily fix are unchanged.


### Common page-stack transitions and secondary-page projection (2026-11-20)

`PortableSurfaceStack` now owns the formerly Apple-local presentation transitions:
settings/backups page classification, independent page/dialog slots, top-only null
dismissal, page replacement clearing the covering dialog, same-key refresh/refusal
retention, explicit-message precedence and both-slot invalidation. Epochs and
read-only state now live in that common owner; the native bridge retains active/
frame/session admission and simply delegates update/clear. No credential, native
root controller, engine operation or platform service entered the stack.

Origin-bound refusal tickets also correct a real boundary case: an effect can
synchronously replace its originating page/dialog before returning a refusal.
Previously the native code could attach that message to the replacement occupying
the same slot. The bridge now captures the common ticket before invoking the
native action, and common refusal delivery requires the same stack, slot, key and
epoch. A closed/reopened or cleared slot, or another stack, cannot receive it.
Native exceptions still map to the same safe message and native active/session
checks still decide whether effects may run. Tickets/stack diagnostics are redacted.

`VaultSecondaryPageContent` and its title/description/navigation projection now
live in common `SharedVaultToolsScreen.kt`, with the same public signatures and
forwarding. Android and JVM callers therefore reach the same common assembly;
`VaultSecondaryScreen` retains only engine-action/available-row value projection.
The existing shared page-body/grouping catalogue and translated wording are
unchanged. No second page, row, field, typography or layout was introduced.

Validation: 2126 Python tests pass without skips, repeated after the final edits.
Pinned sandbox passes all checks, 65 contracts and 466 artwork checks. New behavior
matrices cover both page kinds with multiple dialog families, standalone dialogs,
every close/reopen/replace/clear path, refresh/explicit messages, foreign/stale
refusal tickets, redaction and translated headings across all four page bodies.
New source guards separate common policy from native active/effect admission.
Desktop passes 491/493 tests with the same two packaged-artwork assumption skips;
UI passes 411 frame + 3 AWT tests; all 24 Android instrumentation sources stub-
compile. Census/theme/iOS-resource/R-stub/whitespace checks pass. Census: 679
production sources, 216 recognized composables, 757 resource/build inputs. G2 still needs the explicit
desktop page-versus-vault root handoff reviewed/converged; G8 still needs real
native/package/device evidence. No native execution, commit or push is claimed.
The Windows empty-FontFamily fix and static Inter weights are unchanged.


### Common workspace root and final G2 source-closure review (2026-11-20)

Desktop's last identified app-owned page-versus-vault render branch is removed.
Common `VaultPageNavigation` owns selected page, route generation, Back and terminal
close; common `VaultWorkspaceContent` lazily selects the vault slot or typed
`VaultSecondaryPresentation`. Repeated same-page openings revoke old Back callbacks,
a replaced route cannot close its successor, and disposal cannot reopen a page.
Unavailable page projections emit no alternative vault/form; projections that
replace their own route are discarded. Native open callbacks retain the same
lifetime/locked-session checks. The navigation is remembered per vault and closed
on composition disposal; no engine/session authority moved into the common owner.

`VaultSecondaryPage` now lives beside the common workspace owner, still referencing
the same common `VaultPageBody` catalogue. The no-longer-called JVM
`VaultSecondaryScreen` composable is removed, not retained as an unused alternate
screen: that file now contains only `vaultSecondaryGroups` and
`vaultSecondaryPresentation`, converting available engine actions/labels into the
common request. The existing tool vocabulary, unknown-tool rejection, translated
heading/navigation, row order and Back effect are preserved. A projection at the
vault root does not eagerly construct secondary-page values.

Final source-closure review (all production roots in the reproducible census):

| Remaining non-common boundary | Classification and common rendering owner |
| --- | --- |
| Desktop `ComposeVaultApp` window / session-null branch | Native window installation, persistence/session/rekey/enrollment authority. Startup selection is `StartupPresentationContent`; authenticated root page selection is `VaultWorkspaceContent`. About, password change and hardware requests enter their common typed owners. |
| Desktop `VaultContent` pending requests / status conversion | Native picker, worker, request identity and live-session effect admission; feature/phase/field selection lives in the common owners recorded in the implementation sections. No page-versus-vault render branch remains. |
| Android `ComposeDialogViews.Content` and `VaultComposeView` | Lifecycle-mounted request/effect/value adapters to common startup, editor, import, transfer, hardware, settings, entry-action and notice owners. Credential AndroidView wraps common input solely for OS accessibility/autofill policy. No native widget, text style or page layout is implemented there. |
| JVM vault/editor/import/detail/artwork adapters | Engine-to-portable values and guarded effects into common family owners. `VaultScreen` projects the shared frame into `SharedVaultScreenContent`; the clock adapter supplies time. Secondary-page projection is now non-composable. |
| Apple Compose view-controller bridges | Native controller installation, frame/session/action revocation and explicit platform metadata. Common portable stack, layers and typed family owners now own app presentation. No native-source `Box` or independent form selector remains. |
| Android Activities / Swift root controllers | Native Activity/controller routes, lifecycle/security containers, window flags and effect dispatch. Their app content mounts common Compose owners. OS prompts, file providers, camera preview/decoder and device authentication remain capabilities, not duplicate application screens. |
| Desktop native save/open picker | AWT native file-dialog effect/parent window; not a replacement app-owned picker form. |

The inventory now contains 680 production sources, 216 recognized composables and
757 resource/build inputs. The non-common Compose widget/layout/text-style import
fence passes (only the raw Android scanner viewport fill modifier is exempt).
A source scan also finds no native UILabel/UIButton/UIStackView/UIAlertController,
TextView/EditText/JLabel/JPanel/JOptionPane implementation of an application form.
Existing family-specific reachability/sole-owner guards remain in force. These
lexical/manual checks are not compiler-resolved liveness or third-party/runtime UI
proof; no source-closure statement substitutes for native integration verification.

Validation: all 2129 Python guards pass without skips, repeated after the edits.
Pinned sandbox passes all checks, 65 contracts and 466 artwork checks. New behavior
coverage checks lazy projection, all routes, callback identity, same/different-page
stale Back, unavailable projections, reentrant replacement, terminal close,
redaction and JVM available-row/tool forwarding. New source guards prevent native
root selection/state from returning. Desktop passes 491/493 tests with the same
two packaged-artwork assumption skips; UI passes 411 frame + 3 AWT tests; all 24
Android instrumentation sources stub-compile. Census/theme/iOS-resource/R-stub/
whitespace checks pass. G1–G7 now have source-level implementations; G8 remains open for
candidate-specific real Android/desktop Gradle, Xcode/Kotlin-Native, packaged launches
and the documented OS/device scenarios. No native run, commit or push is claimed;
Inter static weights and the Windows empty-FontFamily fix are unchanged.
