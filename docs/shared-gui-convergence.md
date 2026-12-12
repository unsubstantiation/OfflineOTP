# Shared GUI convergence: confirmed exceptions and corrective direction

## Required end state

All application screens, dialogs, fields, typography, layout and presentation decisions have one common Compose owner. Android, iOS and desktop hosts supply lifecycle and platform services, not alternative application widgets. An OS permission prompt, document picker or biometric prompt is distinct from application-owned UI. Native credential widgets are migration debt, not a permanent exemption.

This is a source reachability review of the current tree, not device certification or a completed migration. It supersedes any interpretation of earlier migration notes that permits permanent parallel application rendering.

## Full audit

The [full GUI ownership audit](gui-audit.md) now covers the production source/resource tree and entry routes. Its G1–G8 register supersedes this initial exception list: vault assembly has since converged through `SharedVaultScreenContent`; iOS scanner controls are common, iOS resource staging is automated and the retired grid is removed. All native Toast call sites and the retired bitmap fallback have since been removed as well. Settings-family dispatch now shares a typed owner, Android scanner chrome uses common controls around a raw preview, and the native widget-style catalogue has been removed. Other surface dispatch families and native verification remain. Audit completion is not migration completion or runtime certification.

## Confirmed live paths

| Route | Evidence | Classification / disposition |
| --- | --- | --- |
| Android authentication | Manifest registers `AuthenticateActivity`; it now mounts `AuthenticationComposeView` directly, whose policy-only child hosts `SharedCredentialInput` / `SharedCredentialField`. No XML input layout or native text widget remains on this route. | **Migrated locally:** common credential state, visibility, focus/keyboard and rendering; Android supplies accessibility/autofill flags and authentication effects. Explicit autofill semantics preserve the optional auto-unlock trigger without treating ordinary typing as autofill. Device verification remains required. |
| Android settings credential changes | `SettingsActivity` routes authentication-password and separate-backup-password actions to `showSharedAuthenticationPassword` / `showSharedSeparateBackupPassword`, both calling `showConfirmedSecretPrompt`. The former `component_password` inflation is removed. `ConfirmedSecretPreferenceComposeView` now embeds a policy-protected Compose container drawing the common credential pair. | **Migrated locally:** fields and visibility toggle now use `SharedCredentialPair` / `SharedCredentialField` in commonMain. Android supplies validation and session checks; an `AbstractComposeView` container inside the dialog carries accessibility/autofill protection flags, not native input widgets. Native layout/helper removed. Device policy parity remains unverified. |
| Desktop fatal startup | `ComposeMain.main` catches storage-open failure and calls `showStartupFailure`; the current function opens a Compose window containing `SharedStartupFailureScreen` (the earlier AWT form was removed). | **Corrected locally:** the host now mounts `SharedStartupFailureScreen` from commonMain in a Compose window. Headless handling and nonzero exit remain. Packaged execution is not yet verified. |
| Desktop unlock / card layout | `ui/src/jvmHostMain/.../unlock/UnlockScreen.kt` delegates to `SharedUnlockScreen`; `.../vault/CardLayoutDialog.kt` maps JVM values to `SharedCardLayoutDialog`. | Confirmed adapters, not duplicate widgets in these examples. Their existence is not evidence that every JVM adapter is free of presentation decisions. |
| iOS root | `AppDelegate` / `AppRootViewController` install `UnlockComposeViewController` or `VaultComposeViewController`; Kotlin Apple bridges invoke shared Compose components. | No separate SwiftUI screen found on this root path. UIKit lifecycle, document/camera/biometric services remain platform integrations. This is not an exhaustive proof covering every iOS surface. |
| iOS dialog routing | `PortableVaultViewController` now delegates selection to common `SharedPortableSurface.kt:RenderSharedSurface`, e.g. `AppearanceDialog`; desktop still has its own selection/wiring in `ComposeMain.kt`. | Partial convergence: common portable dispatcher with explicit metadata/wording and guarded native callbacks; Settings-family JVM adoption is implemented; remaining feature families are still open. |
| Fonts | Common Compose uses four static Inter weights derived from `assets/fonts/inter/InterVariable.ttf`; Android XML styles use matching native resources; Xcode packages copies from `ios/App/ComposeResources`. | Assets match, but no direct variable-font loading. iOS copies are packaging inputs, not another GUI. Automate staging from the common resource tree; remove Android widget-font resources only once live consumers have migrated. |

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
