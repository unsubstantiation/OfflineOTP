# Full GUI ownership audit

## Verdict

**The application does not yet meet the requirement that all application GUI have one shared implementation.** Most leaf widgets and screen chrome are common Compose. The vault-screen assembly now has one common owner, but surface dispatch is not yet fully converged. Android and iOS camera controls are common, with raw capture effects remaining native. The migrated credential fields and startup failure surface close specific exceptions, not the whole migration.

This completes a **repository-wide source/configuration ownership audit of the scoped production tree**, not implementation of all findings, a formally resolved call graph, dependency-source audit, or platform certification. It includes the current uncommitted migration changes on `arena/caff88c0-offlineotp`, whose base is `f73fce2`. No claim is made that the downloadable packages contain these changes.

## Scope, evidence and reproducibility

- **654 production Kotlin/Java/Swift files in 10 modules**: app 100, core 79, desktop 66, desktop-compose 5, ios 53, shared-domain 105, ui 21, ui-contract 56, ui-foundation 147, ui-model 22.
- **757 resource/build inputs** fingerprinted, including source-set resources, native package definitions, font master/copies and workflow configuration.
- **202 syntactically recognized composable declarations**; this includes platform adapters and is not a count of distinct screens.
- **9 Android manifest activities**, all accounted for below.
- **0 application-owned XML layout files** under the scanned app source sets after this branch's migrations.
- **12 Android window/theme compatibility declarations**, with **one native Inter font-family reference** for system/AndroidX prompts. Application widget/text/shape style catalogues have been removed; resource linking still needs a real Android build.
- Four generated Inter weights have identical bytes in the shared Compose, Android and iOS staging directories. The master is `InterVariable.ttf`; direct variable-font loading is not implemented.

The machine-readable [source/resource inventory](gui-source-inventory.json) records every scoped source file's hash, discovered composable declarations and line-numbered signals, plus resource/build hashes, styles, fonts and manifest activities. Reproduce with:

```sh
python3 scripts/audit_gui_sources.py
python3 scripts/audit_gui_sources.py --check
```

The scanner covers module `main`, `*Main`, `fdroid` and `play` source sets and `ios/App/Sources`, `ios/Sources`. It excludes tests/debug tooling/generated build outputs and implementations inside external dependencies. It scans whole source roots, not just files named Screen/Dialog. Source scanners are deliberately not treated as reachability proofs: string/comment stripping is approximate, imports/overloads are not resolved, function declarations can appear as call signals, and brace-only calls are not all detected. Manual inspections covered entry points, camera/native APIs, dispatchers, wrappers, font/resource staging and theme consumers. Examples of rejected primitive-name false positives: CSV `Row`, preferences `Value.Text`, Android graphics `Canvas`, artwork `Box`, and native `java.awt.Dialog` parents used exclusively for file pickers.

## Corrective implementation status

| Finding | Current working-tree disposition |
| --- | --- |
| G1 | **Resolved at source/stub level:** both adapters call common `SharedVaultScreenContent`, which now assembles every vault header/empty/list/card region. JVM composable wrappers removed. Portable countdown uses unfiltered tab counts, not visible cards. Native visual/gesture gates remain. |
| G2 | Partial: portable dispatcher is common; About page/dialog, appearance/auto-lock/storage use common typed `SettingsSurfaceContent` across portable and JVM callers; manual/password/simple-email create/edit forms now use common `EntryEditorSurfaceContent`; imported-email account/connections/credentials use common `EmailEditorSurfaceContent`; email/LinSCP/URI/password/preferences imports use common `ImportSurfaceContent`; transfer/restore and dedicated hardware forms now use common typed owners. Desktop plaintext write-result/consent presentation, import-result acknowledgements and Android/desktop/portable Thunderbird readiness are common. Remaining feature families still have separate host-side dispatch/assembly. |
| G3 | **Resolved at source/stub level:** all 22 native Toast sites removed. Controller/copy outcomes use shared notices and hardware shared status; backup outcomes use generation-bound foreground delivery or generic OS notifications after pause/close. Unused QR Toast wrapper removed. Terminal auth errors use common acknowledgement UI after revocation; native behavior gates remain. |
| G4 | **Source/stub migration implemented:** both mobile capture ports use common `SharedScannerControls`; Android mounts `SharedScannerSurface` around raw `BarcodeView`, no `CaptureActivity`/decorated scanner. Permission, epoch, foreground and one-result guards are exercised; native camera/hit-testing/layout verification remains. |
| G5 | **Source cleanup implemented:** 24 widget/dialog/text/shape definitions and their retired drawable/dimension outputs removed; remaining 12 names are native window/manifest/preference compatibility hooks. Android resource linking and system-prompt verification remain. |
| G6 | **Resource staging implemented:** required framework-build script runs deterministic `stage-compose-resources.py`, which repairs changed/missing/extra iOS payloads. Read-only `--check` and fixture tests guard it. Static-font policy unchanged; packaged font loading unverified. |
| G7 | **Retired native rendering removed:** `ThumbnailSelectionAdapter`, `LetterBitmap`, its XML palette and scale removed. The native backend now loads named marks only (`loadBundledMark`); Default/missing marks return null for common fallback. Picker/search, stable color hashes and supplementary Unicode coverage now exercise live common code, not obsolete APIs. |
| G8 | Open: native/package/device verification. |

The evidence below records the audit's original findings; dispositions above identify corrections made since that baseline. They do not erase the original counterexamples.

## Complete entry-point and route accounting

| Entry/route | Current rendering owner | Assessment |
| --- | --- | --- |
| Android `MainActivity` | FrameLayout host -> `VaultComposeView` -> JVM `VaultScreen` -> `SharedVaultScreenRoot` and common cards/controls | One common `SharedVaultScreenContent` assembly now serves JVM and portable adapters (G1 corrected locally). Foreground feedback is common; post-close backup notifications remain OS capabilities (G3 corrected locally). |
| Android `AuthenticateActivity` | `AuthenticationComposeView` -> `SharedUnlockScreen`; policy-only container -> `SharedCredentialInput` / `SharedCredentialField` | Native credential widget/layout removed locally. Authentication, autofill preference and OS policy are adapters. Runtime policy verification pending (G8). |
| Android `IntroScreenActivity` | `SetupWizardComposeView` -> `SharedSetupWizardScreen` and common credentials/completion | Shared rendering. Native setup/session effects remain outside the renderer. |
| Android `SettingsActivity` | `VaultPageComposeView`, shared tools page and shared dialogs; common credential pair | No separate XML preference screen is inflated. Android still owns action-to-dialog dispatch (G2). |
| Android `BackupActivity` | Shared tools/page/dialog hosts | Shared leaf UI, separate dispatch (G2), post-close restore/backup notification delivery (G3 corrected locally). |
| Android `HardwareKeyActivity` | `HardwareKeysComposeView` -> `SharedHardwareKeysScreen` | Shared page, Android effects; separate Activity/lifecycle hosting is not another widget implementation. |
| Android `HardwareUnlockActivity` | Empty window host + `HardwareUnlockComposeView` / shared hardware unlock/progress dialogs | Shared rendering; native FIDO discovery/session boundary. Protection policies must be tested in the actual dialog window (G8). |
| Android `SecureCaptureActivity` | Raw ZXing `BarcodeView` -> `ScannerComposeView` -> common `SharedScannerSurface` / `SharedScannerControls` | Camera/decoder/permission/lifecycle are native effects; application cancel, failure presentation and geometry are common. Device verification pending (G4). |
| Android `PanicResponderActivity` | `Theme.NoDisplay`, locks/wipes and finishes | No application screen. Do not add UI merely to force a common screen on this non-UI action. |
| Android default preferences | `AppPreferences.setDefaultValues(... R.xml.preferences ...)` | Defaults schema, not a reachable `PreferenceFragment`/native settings screen. XML appearance alone is not evidence of parallel settings GUI. |
| Desktop Windows/Linux/macOS | `desktop-compose` application main -> Compose window -> common theme, JVM unlock/vault adapters, common dialogs | Same desktop renderer on three OS builds. `:desktop` has no application plugin/alternate Swing entry point; it supplies engine/artwork/services. Dispatch/assembly exceptions remain (G1/G2). |
| Desktop startup failure | Compose window -> `SharedStartupFailureScreen` | Prior AWT custom dialog removed locally. Native `Dialog` instances in `DesktopSavePicker` are owner windows for `FileDialog`, not the retired error form. |
| iOS root | `@main AppDelegate` -> `AppRootViewController` -> Kotlin Compose unlock/vault controllers | No parallel SwiftUI application screen on this route; no `UILabel`/`UIButton` application form found in production Swift. |
| iOS unlock/setup | `ComposeUnlockHost` -> Kotlin `UnlockViewController` -> common unlock/wizard | Shared components, native lifecycle/authentication effects. |
| iOS unlocked vault | `ComposeVaultHost` -> `PortableVaultPresentation` -> common `PortableVaultScreen` -> `SharedVaultScreenRoot` | Portable adapter now supplies values/actions to the same `SharedVaultScreenContent` assembly as JVM (G1 corrected locally). |
| iOS dialogs/pages | `PortableVaultViewController` delegates dialog selection to common `SharedPortableSurface.RenderSharedSurface`; shared tools pages | Common portable dialog selection/argument assembly; Settings-family JVM adoption implemented; other families outstanding (G2). |
| Desktop QR camera | Common `CameraCaptureDialog` selected by `ComposeMain`, native `DesktopQrCamera` FFmpeg capture effect | Common capture controls; device/capture service remains native. Selection is part of G2. |
| iOS QR camera | VisionKit `DataScannerViewController`, Kotlin `ScannerControlsPresentation` overlay, Swift constraints | Raw capture/recognition is a capability, but app-owned cancel layout/positioning now belongs to common `SharedScannerControls`; native preview remains a capability (G4 partial). |
| Native integrations | Android intents/permissions/BiometricPrompt/notifications, iOS document picker/LAContext/privacy cover, desktop FileDialog/clipboard/window integration | Necessary platform services. App-owned wording, control placement and decision logic are not automatically exempt. Preserve immediate privacy/screenshot covers; do not move security-critical cover timing into asynchronous rendering just to remove UIView/FrameLayout usage. |

### Feature-family accounting

Entry action sheets, OTP/manual/URI editors, browser-password editors, email edit/settings/password dialogs, details/copy/reveal/counter/PIN/tag/thumbnail dialogs, QR output, preferences import/export, backup restore/export, LinSCP/password/archive exports, appearance/card-layout/autolock, storage location, hardware enrollment/unlock, About/libraries/legal, busy/progress/confirmation/error surfaces all resolve to common `ui-foundation` components on inspected dispatcher paths. Their platform-specific assembly is still G2, **not** evidence of duplicated leaf widget bodies. Android/JVM wrappers under `ui/src` mostly map engine types and labels; none of the inspected wrappers establishes a separate Material TextField/Button/AlertDialog body. That does not make their branching/slot assembly common ownership.

## Findings and required corrections

### G1 — Two vault-screen assemblies (corrected locally; native verification pending)

**Original evidence:** `ui/src/jvmHostMain/.../vault/VaultScreen.kt` and `ui-foundation/src/commonMain/.../vault/PortableVaultScreen.kt` independently fill the slots of `SharedVaultScreenRoot`. The former is used by Android/desktop; the latter by iOS. Common source location for the latter does not make it the renderer all platforms actually use.

Concrete drift risk is visible now: JVM supplies `hasEntries = state.totalEntries > 0` to `SharedVaultHeaderPolicy.of`; portable supplies `hasEntries = state.cards.isNotEmpty()`. The policy documents vault contents, not filtered visible cards. Given a nonempty vault, empty filtered result and positive global progress, those inputs differ. This is source-level counterexample evidence, not an observed device screenshot. Top-bar actions, empty-state callbacks, filter keys and move permissions are also assembled separately.

**Implemented:** one generic, common value/action assembly in `SharedVaultScreenContent`. Both existing state adapters now supply its values and callbacks; only commonMain chooses screen widgets/slots. Retired JVM composable wrappers were removed. The portable unfiltered-count property is covered by the executable filtered-empty countdown check.

**Remaining verification:** native parity scenarios. The intended direction was one common screen model and one assembly path. Adapt engine values and capabilities into that model before rendering. Keep callbacks/session authority outside it. Add parity scenarios for filtered-empty vault, hidden controls, timer, tags/sort, no tools, reorder permissions, privacy and all card layouts.

### G2 — Surface selection/presentation orchestration is split (high priority, confirmed)

**Evidence:** desktop `ComposeMain.VaultContent` holds many independent pending flags/requests and chooses dialogs; Android Activities/`ComposeDialogViews` do the equivalent; the formerly iOS-only `RenderSharedSurface` key switch is now commonMain in `SharedPortableSurface.kt`, with the iOS bridge as its first caller. The baseline JVM `ManualEntryDialog` also chose email/password/manual presentation branches; those branches now live in common `SharedEntryEditorDialog`.

**Implemented partial step:** the common dispatcher takes platform name, library notices and capability wording explicitly. The iOS bridge retains page/dialog epochs and guarded action callbacks. Moved wording uses a dedicated Strings value instead of adding renderer literals. Source guards inspect the common owner and bridge separately; mixed reachability checks follow the explicit bridge/common call path. About pages/dialogs, appearance/auto-lock/storage now enter a common typed `SettingsSurfaceContent`. Desktop and Android construct ephemeral presentation requests with their existing translated values and guarded effects; the common owner chooses leaf widgets, canonical timeout options and optional-background-checkbox callback assembly. Android About page/feedback-frame assembly is also common through the typed `AboutPage` case. The JVM entry editor now delegates manual/password/email selection, switch state and artwork assembly to common `SharedEntryEditorDialog`. Its adapter only converts portable values; direct and routed email/password forms reuse the same conversion helpers. Common navigation rejects callbacks from a prior switch epoch and keeps editing/capability restrictions. Portable/Apple creation and password edits now also enter the typed `EntryEditorSurfaceContent`, which is the sole caller of the manual/password/simple-email leaf forms. Native direct email/password adapters enter it too. The common owner controls edit/busy switch availability and a single embedded artwork-picker path; empty catalogues do not invent that capability. The old portable email title comparison was removed: edit state comes only from `VaultOperationSurfaces.editingKey`, including when translated create/edit titles are identical. Imported-email composite/settings/password routes now also enter common `EmailEditorSurfaceContent` from both portable/Apple and JVM adapters. That owner selects the three imported-email leaves, owns account artwork assembly and scrubs initial connection/credential secrets without changing identity count. The redundant JVM picker-content wrapper and credential state have been removed. Email/LinSCP/URI/password/preferences import forms now enter `ImportSurfaceContent` from portable/Apple, desktop and Android adapters. The common owner is the sole selector/caller of those five leaves; adapters retain file/engine/session effects and translated/platform capability values. Export/restore form selection now enters `TransferSurfaceContent` from Android/desktop/portable routes; first-run desktop/iOS restore uses its `NewVault` request. Dedicated enrollment/unlock/copy/OATH forms enter `HardwareSurfaceContent`; the iOS unlock bridge enters its explicit `Transport` case. `PlaintextExportNoticeContent` now owns the four desktop plaintext consent/result status messages and the write-vs-close button policy; native callbacks still own write authority. Desktop import-completion notices now use common `ImportResultNoticeContent` across LinSCP/email/Thunderbird/password/restore/preferences results; their native acknowledgement effects capture result identity and validate lifetime so an older equal-count result cannot clear a replacement. Thunderbird previews enter `ImportSurface.Thunderbird` from Android, desktop and portable/Apple paths; count/readiness/retry policy is common, with explicit retained-preview retry after a portable install failure. Android's `ThunderbirdImportComposeView` is an effect/window seam to the same request, with every label resolved by `AndroidThunderbirdImportStrings`; its formerly hard-coded count sentence is now a base resource, not an Activity literal. Existing preview identity, generation and entry-destruction guards are retained. Other general confirmations/tool coordinators and portable hardware transport/consent workflows still require review/convergence. The portable hardware row contracts have not been silently declared identical to the dedicated JVM forms.

**Correction:** one typed common surface state and common dispatcher with native effect ports. Preserve request identity, generation/lifetime checks, cancellation, progress and secret disposal. Moving a giant switch to commonMain without migrating its callers does not close this finding. Multiple calls to a shared dialog are not inherently duplicate widgets; the duplicated selection/presentation decisions are the issue.

### G3 — Android foreground feedback bypassed common UI (corrected locally; native verification pending)

**Original baseline: 22 `Toast.makeText` sites in six production files:** `AndroidVaultController` 16, `AuthenticateActivity` 2, `BackupActivity` 1, `MainActivity` 1, `ScanQRCodeFromFile` 1, `Tools` 1. The inventory provides exact lines. For example, controller copy-persistence/export/QR failures and authentication failure notices still request native Toast presentation. These are not Compose `SharedStatusMessage` / timed notice surfaces.

Not every site is guaranteed reachable in every build/capability state; the audit does not mislabel the syntactic count as 22 distinct live screens. Source paths include live controller/action handlers and authentication outcomes, so the class of violation is confirmed.

**Implemented:** zero `Toast.makeText` sites remain in the scoped production tree. MainActivity's foreground delivery rejects paused/stale/finishing frames. Backup results capture generation/key identity when work starts and use the common foreground notice when accepted, otherwise generic OS backup notifications; cancelled tasks emit neither success nor failure. Restore's post-close backup failures use the same native notification service, not a native in-app widget. The unused `scanQRImage` Toast-owning wrapper was deleted; all production image imports use the reporting API.

Copy now separates the clipboard lease effect from shared confirmation feedback. Hardware copies publish the existing shared page status. Terminal credential failures render `SharedStartupFailureScreen` through a policy-only window host and reject late auth/biometric/hardware requests. MainActivity revokes vault authority before replacing the vault with terminal acknowledgement UI. **Intentional UX change:** fatal authentication errors remain visible until OK/Back; task removal no longer races a transient Toast. The acknowledgement state survives recreation without saving credentials.

Background notifications remain subject to OS notification permissions/settings, as other backup notifications are. Device tests must verify actual notification visibility and terminal lifecycle transitions; sandbox checks only prove the code paths and guards.

**Original corrective direction:** classify foreground vs post-close/background results; deliver foreground events to the common notice model with revision/session guards. Background results may need native notifications, which remain a platform service. Do not replace notifications with an invisible Compose screen or discard failure reporting when the activity closes.

### G4 — Camera preview is a capability; app camera chrome is not fully shared (high priority, confirmed)

**Original baseline evidence:** Android MainActivity configured `SecureCaptureActivity`, which called ZXing's native `super.initializeContent()` and exposed third-party camera UI, not just a raw preview port. iOS uses VisionKit capture but constructs a cancel row in `ScannerControlsViewController` (`iosMain`), with its own 8dp metric; Swift `QrCameraScanner` chooses top/trailing offsets and a fixed 120x60 control container. This is real application-owned layout outside commonMain, even though its button uses `ForestTextAction` and the native framework draws some guidance.

**Implemented:** Android now mounts raw `BarcodeView` (QR-only decoder) inside a `ScannerComposeView` that delegates application geometry, cancel and failure presentation to common `SharedScannerSurface` / `SharedScannerControls`. The preview is removed from composition on error. Both mobile ports use the same cancel control, now on an opaque common surface for contrast over camera imagery. Permission prompts remain OS-owned. The Activity maintains secure-window policy, pauses/stops decoding on background/disposal, invalidates decode epochs, returns at most one result using the IntentIntegrator payload contract and rejects stale callbacks. No preview/payload is written to saved instance state. Permission-denied and raw camera-error outcomes remain cancelled and use an allowlisted common failure message, never exception details. Native capture/permission behavior is unverified.

**Correction:** define one common camera surface/control overlay, native preview/recognition ports and common unavailable/error/cancel states. Explicitly separate OS permission/camera guidance from controls the app owns. Audit external scanner UI defaults before claiming no native app UI remains. Native preview APIs are necessary; the specific ZXing decorated layout and Swift app-control geometry are not established necessities.

### G5 — Android widget-theme catalogue remains broader than proven host needs (medium priority, confirmed definitions; per-style liveness unresolved)

**Original baseline evidence:** 36 style declarations, 18 explicit `@font/inter_family` references, zero app XML layouts. `styles.xml` wired Material text appearances, spinner/popup/card/tab/input/dialog styles. The theme is active: manifest themes and `Settings.getTheme()` select AppTheme light/dark/black variants. BaseActivity and SecureCapture apply it. Therefore these definitions are not all simply unreferenced XML; conversely, a theme reference does not prove an app-owned Spinner/TextView still exists.

**Implemented source cleanup:** all production style references outside the catalogue are manifest themes or `Settings.getTheme()` identities; no custom card/dialog/OTP theme-attribute consumer remains. With decorated ZXing removed, the active base uses `Theme.AppCompat.NoActionBar` (explicit app dependency and AndroidX activity/biometric contract). Removed 24 application widget/dialog/text/shape styles and unused custom attrs, retired popup/dialog drawables, native type/radius outputs and their generator paths. Removed now-unused direct native Material/CardView dependencies (production source/resource references are absent). Kept 12 native window/compatibility names, window colors and one Inter family binding for system/AndroidX-owned prompts. No native application text-size/style implementation remains. Guards now assert removal plus common type/shape generation, rather than instantiating obsolete widgets to preserve their API. The Android device theme test now inspects the actual shared settings root/window, not a fabricated native alert. This is source/stub evidence; AAPT linking and biometric/system-prompt rendering require native verification.

**Correction:** reduce to necessary window/system/third-party-preview contracts after G4, resolve style parents/attributes and dependency consumers with an Android resource/build inspection, then delete unused widget/text styles and matching guards. No blanket deletion is justified by this source audit alone. Common typography must remain the sole application typography implementation.

### G6 — Resource packaging is consistent in bytes, not fully single-source in process (medium priority, confirmed)

**Evidence:** shared four-weight Compose fonts, Android native font resources and iOS `App/ComposeResources` copies match. XcodeGen explicitly includes the copied folder. Android named marks are rasterized using Android artwork APIs; desktop uses shared vector parsing through AWT utilities; iOS uses bundled common vector resources. These are largely backend/resource adapters rather than duplicate screens. `InterVariable.ttf` itself is the master, not the directly loaded runtime font.

**Correction:** stage iOS Compose resources automatically from canonical resources, keep exact-content guards, and centralize resource naming/contracts. Resolve the requested variable-font vs generated-static-weight policy explicitly. Do not remove backend adapters needed to produce platform image objects, or claim matching files prove packaged font loading. The current work has not silently changed that font policy.

### G7 — Retired native thumbnail GUI and bitmap fallback (removed locally; native verification pending)

**Original evidence:** `ThumbnailSelectionAdapter` extends BaseAdapter and constructs ImageView grid cells; no production construction/reference outside its own definition was found. Tests still exercise its historical API. Its fallback `EntryThumbnail` -> `LetterBitmap` code should be reviewed with it. `AndroidIssuerArtwork` is live, but returns null for Default before calling the bitmap reader; it uses named marks, not that letter-tile path. Common Compose draws fallback tiles on the inspected route.

**Implemented:** removed the unused grid adapter, its obsolete Java API assertions, `LetterBitmap` and its private XML palette/scale. `AndroidIssuerArtwork` is the sole production native bitmap-backend consumer; `EntryThumbnail.loadBundledMark` accepts no issuer/label, returns null for Default/missing marks, and leaves fallback presentation to common Compose. Named-mark decoding remains an adapter, not a second screen.

The review also found that the live common tile used `take(1)`, which split supplementary glyphs. Common `vaultLetterInitial` now selects a complete UTF-16 scalar and applies invariant String uppercase, with a safe placeholder for empty/malformed input. Tests preserve CJK/Deseret supplementary coverage and Integer.MIN_VALUE palette hashing on the live common implementation. This is scalar handling, not a claim of full multi-scalar grapheme segmentation.

**Original corrective direction:** remove the retired grid adapter and tests that preserve it, then prove remaining artwork/fallback consumers before removing helper code/resources. Class-name/reference searches cannot rule out arbitrary reflection, dependency entry or future use; this is a strong removal candidate, not a formal whole-program dead-code proof. Android graphics Canvas used for artwork is not a second application screen.

### G8 — Verification gaps are material (release gate, not a proven security vulnerability)

The credential migrations now use policy-protected Compose containers rather than native inputs. Exact published Compose compilation and real Android accessibility/autofill/keyboard behavior have not been verified. In particular, an actual autofill provider must drive the correct semantics callback(s), respect blocking, and never treat typing as autofill. Hardware-unlock and other dialog policies need actual-window checks too.

Local verification preflight: this Linux sandbox has no installed Gradle distribution, Android SDK (`ANDROID_HOME`/`ANDROID_SDK_ROOT` unset), `sdkmanager`, `adb`, `xcodebuild` or `xcrun`. The repository wrapper exists but its distribution and Google/Apple build dependencies are not available under this session's network/tool restrictions. No wrapper build or native launch is claimed. Source/stub verification can continue locally; native closure needs capable platform runners with this working tree.

The theme crash fix is source/sandbox verified, not a successful packaged Windows launch. iOS runtime font resources are byte-consistent, not proven loadable by a successful app run. No new macOS/Linux launch or visual test is claimed.

**Required gate:** real Gradle Android/desktop builds, Xcode build, OS-service tests, packaged launches and route screenshots/semantics assertions on all five platforms. Add filtered-empty header parity, camera overlay parity, credential masking/toggle/IME/disposal and stale event checks. Bootstrap/sandbox stubs are not substitute UI implementations or certification.

## What was not found / what must not be inferred

- No active Swing application renderer/entry point in `:desktop`; all three desktop packages target `desktop-compose`.
- No SwiftUI application form, UIKit UILabel/UIButton alternative vault/settings/credential screen on the inspected Swift production routes.
- No app-owned XML layout remains in the scanned app source sets. Dependency-provided views and Android OS UI still exist.
- The retired app widget style catalogue is no longer wired into the active native theme. Remaining native font/colors serve window/system-prompt integration, not application widget bodies.
- No reason to label all platform wrappers duplicate screens: value mapping, lifecycle, native previews, window hosting, file/biometric services and bitmap objects require adapters.
- Capability differences and previously documented host filtering/preference choices are not silently approved or reversed by this audit. They must be represented as explicit common policy inputs, not buried in different renderers. One GUI does not require offering a capability a device lacks.

## Remediation sequence and closure criteria

1. **G1:** converge screen model/assembly and add the concrete header-parity counterexample.
2. **G2:** converge typed dialog/page routing by feature family, retaining security/lifetime guards.
3. **G3:** route native foreground notices through common presentation, retaining background notification delivery.
4. **G4:** common app camera chrome around native capture ports.
5. **G5/G7:** remove proven retired native widgets/styles after consumer analysis; stop preserving their APIs solely for tests.
6. **G6:** automate resource staging; decide font artifact policy separately.
7. **G8:** run native/package/device gates before declaring the architecture implemented and verified.

Prior local fixes (font initializer, shared startup-error screen, shared settings/authentication credential fields) remain part of this working tree. **The remaining G2 feature families and native/package verification remain open.** Audit completion means the scoped production tree and route families have an evidence-backed register and reproducible census, not that every remaining source behavior has been formally proven or every platform has been exercised.

## Audit deliverable verification

- Full Python suite after corrective changes: **2020 tests run, all passed, no skips** (zero failures/errors). Includes census/report coverage, common screen ownership and iOS resource staging fixtures. The earlier audit-only run had three skips before the toolchain was bootstrapped; it is superseded by this run.
- Inventory `--check`: current; collection determinism and source/resource coverage tested.
- `git diff --check`: clean.
- Corrective implementation checks: Kotlin sandbox passed, including filtered-empty countdown, live common picker/letter-tile behavior, terminal authentication and foreground/background feedback checks; all 47 contract checks and all 466 artwork renders passed. All 24 Android instrumentation source files compile against stubs. Shared UI boundary checks also passed 411 frame-layer tests and 3 headless AWT scheduler tests, and type-checked desktop/Android adapters. These are still stub-level results, not native GUI execution.
- No real Gradle/Compose compiler, Android device, packaged desktop launch or Swift/Xcode runtime verification was performed for this audit.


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
