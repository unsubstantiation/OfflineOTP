# iOS Kotlin cutover — in progress

## Required end state

Application logic, entry models, vault operations, lifecycle/orchestration and native
Apple service adapters are Kotlin/Kotlin Native. All application UI is shared
Compose. The user approved **only a minimal Swift bridge to the official YubiKit
SDK** as an exception. Existing OATH/FIDO files contain policy and orchestration;
they are not already a compliant thin bridge.

The earlier characterization of the iOS migration as complete was incorrect.
`OfflineOTPKit` and the Swift hosts remain production dependencies. Removing their
names from CI or wrapping their APIs does not replace them.

Non-iOS verification is user-reported. The earlier iOS run
[46113060304](https://github.com/unsubstantiation/OfflineOTP/actions/runs/46113060304)
failed in the retired standalone Swift tests. The later
[CodeQL run 46123053850](https://github.com/unsubstantiation/OfflineOTP/actions/runs/46123053850)
exposed Kotlin source errors in `:ui-foundation:compileIosMainKotlinMetadata`.
Neither establishes a successful framework/Xcode app build.

## Implemented in this follow-up

| Removed implementation | Replacement / live caller migration |
| --- | --- |
| `App/Sources/CodeFormat.swift` | `ui-contract/commonMain/.../PortableCodeFormat.kt`; the host now calls the Kotlin formatter/countdown API. The former Swift formatting suite is replaced by seven Kotlin tests, including clipboard-policy tests. |
| `App/Sources/Clipboard.swift` | `ui-foundation/iosMain/.../platform/IosClipboard.kt`; Kotlin/Native calls UIKit directly. The shared policy bounds retention by both 30 seconds and token expiry, refusing expired/non-finite timestamps. Pasteboard is local-only and OS-expiring. |
| `App/Sources/ForestPalette.swift` | Generated `IosHostPalette.kt` supplies UIKit colors from the same shared theme tokens; the generator no longer emits Swift. |
| `App/Sources/AboutInfo.swift` | Native hosts call the existing shared Kotlin `AboutInfo` export; the generator no longer emits a duplicate Swift link dictionary. Unknown IDs return an empty URL. |
| `App/Sources/QrImageReader.swift` | `ui-foundation/iosMain/.../platform/IosQrImageReader.kt`; the root calls the Kotlin QR-only Vision image adapter. No image-provider/camera permission changes and no alternate parser fallback. |

The iOS workflow no longer builds/runs the standalone SwiftPM test suite. It runs
`:ui-model:desktopTest` for shared presentation policy and builds the real Compose
XCFramework, followed by its existing Xcode app build. Xcode still compiles the
remaining production Swift package dependency: its retirement is **unfinished**.
The unexecuted legacy tests are not accepted as Kotlin/Compose validation.

## Stage 1 engine extraction (partial)

- `shared-domain/commonMain` now owns RFC 4226/6238 token generation, Steam mapping,
  mOTP, and Argon2id/BLAKE2b. The existing JVM calculator/KDF APIs delegate to these
  implementations; the JVM adapter retains parallel Argon2 lane execution. The default
  portable KDF executes lanes sequentially with the same slice barriers and parameters.
- `shared-domain/iosMain/IosOtpEngine` supplies Apple CommonCrypto HMAC primitives.
  The live iOS vault display, previous-token and copy callers use `SharedTokenAdapter`
  and shared record interpretation, not `Entry.code` or Swift token crypto. Temporary
  Swift value conversion remains; it is not the end-state Kotlin model migration.
- mOTP uses a bounded common RFC 1321 compatibility implementation, avoiding deprecated
  Apple MD5 APIs. It is not used for password storage, vault authentication or new formats.
- Shared/JVM tests cover published RFC vectors, existing vault token expectations,
  mOTP padding/Unicode, invalid inputs, digest disposal and sequential/parallel KDF
  parity. Native Apple HMAC/document tests and a common RFC 9106 test are added.
  The iOS build workflow also runs the common-domain desktop tests.

**Still incomplete in stage 1:** Swift entry/draft/material ownership and callers,
Swift vault/backup/LinSCP crypto orchestration and its active KDF calls, and removal
of the old Swift algorithm implementations/tests once all callers have moved.
The common KDF extraction does not mean iOS vault encryption already uses it.
No format or KDF parameter changes are intended. Native test sources are not proof
of execution; run `:shared-domain:iosSimulatorArm64Test` on a configured Apple host,
then build the XCFramework and Xcode app. Apple SDK compilation remains required.

## Remaining production replacement inventory

1. **Shared engine:** replace Swift `Entry`/drafts/JSON/material models and their
   callers with shared Kotlin domain values. Token generation now uses shared Kotlin;
   replace the remaining crypto orchestration with shared algorithms and Native ports;
   preserve RFC/golden vectors and existing password/KDF/wire policy.
2. **Vault IO:** port Keychain/biometry, protected files/settings, bounded/security-
   scoped document reads, atomic persistence, migration/rekey/recovery and full
   vault-copy operations. Do not lose last-recoverable-file handling or cancellation.
3. **Application workflows:** replace `VaultStore`, `SessionAutomaticBackup`,
   `AutomaticBackupCredentialStore`, native shared-adapter wrappers and
   `ComposeVaultHost`/`ComposeUnlockHost` coordinators. Preserve generation/identity
   checks, no locked backup and recoverable encrypted configuration. OpenPGP
   full-vault backups and their signing configuration remain removed.
4. **UIKit host/services:** replace root/window/app lifecycle, native picker,
   live camera scanner and privacy cover. Palette/About bindings are already Kotlin.
   A process entry point may use a minimal Objective-C launcher for Kotlin UIKit
   hosting; that is not an excuse to retain Swift application orchestration.
5. **YubiKit boundary:** expose only SDK operations/data through the approved
   Swift bridge. Move timeout/cancellation authority, capability policy, OATH naming
   validation and PRF/unlock decisions into Kotlin. Preserve NFC and USB-C separately.
6. **Build retirement:** remove OfflineOTPKit from Xcode/SwiftPM, its old tests and
   obsolete generators/ratchets once their production callers have been replaced.
   Keep only SDK-bridge tests in Swift, if needed; Kotlin owns shared behavior tests.

This inventory is unfinished work. Deleting still-used Swift files would remove
features, not implement the cutover.

## Evidence limits

Shared formatting/clipboard policy is exercised on the JVM. Source guards check
caller migration, deletion and workflow selection. Kotlin/Native service signatures
are also included in the existing JVM stub seam, but those stubs cannot validate
Apple SDK signatures, Swift export names or service behavior. A real framework
build plus Xcode app build is required for those; device tests remain required for
pasteboard expiry, image decoding, security, hardware and lifecycle behavior.

## Metadata compilation follow-up

CodeQL's unchanged Java/Kotlin autobuild reached the iOS metadata task and reported:

- Missing `platform.Foundation.timeIntervalSince1970` import in `IosClipboard`.
- Vision's `CIImage` constructor expects a forward-declared Objective-C type, not
  `platform.CoreImage.CIImage`, in shared iOS metadata.

The source now imports the date extension and renders CI-backed images through
`CIContext.createCGImage` before calling Vision's CGImage constructor. The rendered
image is released after decoding; UIImage-owned CGImages remain borrowed. QR-only
filtering and bounded, local-only clipboard expiry are unchanged.

The subsequent [iOS run 46130606010](https://github.com/unsubstantiation/OfflineOTP/actions/runs/46130606010)
failed in `compileKotlinIosArm64`: `createCGImage` was unresolved. It is a Kotlin
extension binding requiring `import platform.CoreImage.createCGImage`, not a
`CIContext` member. The source now imports it, and the stub models an extension
so a missing import no longer passes the seam check. AndroidX uses the same
[explicit import](https://github.com/androidx/androidx/blob/eea249910d72f513977beffbe4b103aa942b20c5/ink/ink-storage/src/iosMain/kotlin/androidx/ink/storage/IosBrushFamilyExtensions.ios.kt).

Source regression checks pass. Rerun the metadata task, CodeQL and the native iOS
build to verify the fixes. Duplicate-KLIB messages in that log are warnings, not resolved by these edits.
No replacement CodeQL workflow, task exclusion or analysis suppression remains.
