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

**Still incomplete in stage 1:** Swift entry/material ownership and remaining callers,
Swift vault/backup/LinSCP crypto orchestration and its active KDF calls, and removal
of the old Swift algorithm implementations/tests once all callers have moved.
The common KDF extraction does not mean iOS vault encryption already uses it.
No format or KDF parameter changes are intended. Native test sources are not proof
of execution; run `:shared-domain:iosSimulatorArm64Test` on a configured Apple host,
then build the XCFramework and Xcode app. Apple SDK compilation remains required.

## Shared entry editing and usage (partial cutover)

The redundant Swift `SharedEntryMetadataAdapter` field-patching implementation is
removed; its native test now exercises the complete shared document boundary.

The live iOS manual editor, PIN/counter editor and email-edit metadata preservation
now call `EntryDraftCodec` through a temporary `SharedEntryDraftAdapter`. Kotlin owns
kind-specific form interpretation, payload encoding/framing, validation, tag cleanup,
field assembly and preservation of opaque extensions, usage, concealment and custom
thumbnails. The Swift adapter resolves artwork names and converts remaining Swift
entry values; it never falls back to the old Swift builder on failure.

`EntryMutationCodec` now owns the live iOS usage increment, HOTP step and import
stamp decisions. It returns complete candidate documents, preserves exact 64-bit
values/opaque fields, and rejects exhausted usage/counters without partial output.
`VaultStore` still checks session authority and persists a candidate before publishing
it or releasing clipboard text. Usage exhaustion now returns a visible failure rather
than overflowing Swift's signed integer. Shared errors contain no submitted values.

Shared/JVM regressions cover field shapes, Unicode/code-point note limits, numeric
errors, SSH framing/connection checks, omitted-default concealment, custom artwork,
unknown fields and counter/usage ceilings. Common test sources cover the portable
operations on Native too; their presence does not establish a native run.

**Not complete:** Swift `Entry`/material values and remaining factory/import callers,
legacy package helpers, vault crypto/storage, host orchestration and Apple service
adapters still remain. Existing Swift builder/usage implementations are retained for
those package callers and legacy comparison tests, not used by the migrated app paths.
Do not delete the package until all remaining production callers have moved.

## Shared list projection (partial cutover)

The live iOS store now delegates search precedence, tag OR/AND/SINGLE filtering,
category membership, stable ordering, drag eligibility, tag counts and category
counts to `EntryListPolicy`. Displayed-entry moves also use a Kotlin-produced
source-index permutation: filtered/sorted/invalid/no-op requests are rejected,
other categories keep their original slots, and Swift applies the candidate only
through the existing persist-before-publish commit. The policy recomputes the
visible slice rather than trusting caller-provided indices. Results are original
source indices, not detached entry copies. Only metadata snapshots cross this boundary; seeds and key material
are never read or owned by the projection.

`SharedEntryListAdapter` still converts legacy Swift values and supplies Foundation
text primitives with the same case/diacritic/width options as the old implementation.
Canonical tag-comparison keys are never written into stored metadata. Hash-based
identity deduplication avoids pairwise comparisons over the maximum tag catalog.
The Swift text adapter remains conversion work, not a new approved final exception.

Shared tests cover search replacing tag filtering, category-after-search behavior,
all tag modes, untagged rules, stable source indices, full signed-64-bit usage sort,
drag restrictions and canonical tag identity/counts. Reorder tests additionally
cover both move directions, signed index bounds, interleaved categories, and
reversible bijections over multiple list sizes. An app integration test compares
the real Kotlin/Native/Foundation path against the retained legacy Swift projection;
that test requires Apple execution and is not established by local JVM/stub checks.
The old package projection remains for its legacy callers and comparison tests, not
as a production fallback.

## Remaining production replacement inventory

1. **Shared engine:** replace remaining Swift `Entry`/JSON/material models and
   callers with shared Kotlin domain values; live draft and usage policy is now shared. Token generation now uses shared Kotlin;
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

## Complete-record metadata patches

Live iOS tag updates, thumbnail updates (including the email-account create path),
and persisted reveal/conceal updates now use `EntryMutationCodec` complete-record
candidates. Shared validation rejects malformed records and tag bounds without
publishing partial output, preserving exact numeric and opaque extension values.
Artwork lookup/allowlisting remains a temporary native presentation boundary.

Session reveal timestamps, overrides, commit rollback and persistence are still
Swift-owned. Concealment installs its session override before attempting the shared
patch, so a rejected patch cannot leave a requested concealment revealed; failed
writes retain the prior fail-closed in-memory concealment behavior. The display-only
snapshot setter remains a legacy model conversion, not persisted mutation policy.
Common regression tests cover record patches and native fixture parity tests are
added but not executed locally. This is not a completed Swift or native cutover.

## Edit replacement ownership

`VaultStore.update` now asks shared `EntryMutationCodec.replacing` for the complete
replacement candidate before committing it. Kotlin validates both single-entry
documents and overlays only the original opaque extensions onto the replacement.
Original extensions win name collisions; newly introduced extension names remain.
Known fields, secrets, type-specific parameters and usage values come from the
replacement, matching the former store-level merge instead of silently undoing
edits. Original and replacement records are released on every rejection path.
The password editor's duplicate native merge is removed; the store is the sole
live replacement merge boundary. Shared/common tests cover type/secret changes,
large numeric extension values, nulls, collisions and invalid documents. An Apple
integration test is added but requires native execution; local JVM tests do not
establish Swift or Kotlin/Native build parity.

## Email entry assembly

Live email entry assembly for manual account creation, account edits and FairEmail
imports now uses `EntryDraftCodec.email`, not the Swift `Entry.email` factory.
Kotlin builds and validates the complete FairEmail material and vault record,
including multi-identity material, name/address label selection, metadata defaults,
tag cleaning and exact timestamps. Unknown account/identity JSON fields remain in
the material; temporary material bytes are cleared after encoding. Swift converts
existing account dictionaries to JSON and resolves artwork only at this boundary.
The native account editor and encrypted/compressed import decoding are not migrated
by this change, nor are their remaining orchestration and model types.

Common tests cover multiple identities, unknown numeric fields above 2^53, label
fallback, legacy protocol/encryption aliases and invalid inputs. An Apple fixture
comparison test was added, but has not been executed on this Linux workspace.

## Swift export build repair

The base-commit Xcode build reported invalid clipboard `copy`/`copyUntil` calls,
an unavailable `PortableOtp.copySecret` Swift member, an unavailable `.explicit`
enum member, a nonexistent `RestorePlan.message`, and an ambiguous guard closure.
The live Swift callers now use non-copy-family clipboard names (`writeCode` and
`writeCodeUntil`), an owned `secretBytesSnapshot`, and `SessionAuthority.lockByUser`.
The existing Kotlin `copySecret` API remains for JVM compatibility and delegates to
the same snapshot operation. Swift continues to clear its owned seed after adoption.
Restore success uses the existing `BackupWording.restoreSummary` with merge/replace
counts; the guard closure is parenthesized, not warning-suppressed.

A native-framework test references the exported entry points and rejects an already
expired clipboard value without writing the pasteboard. Common tests check seed
snapshot independence and user-lock generation revocation. Linux source/sandbox
checks cannot establish Swift export signatures: an Apple CI rebuild remains
required for confirmation. No source-build requirement or scanning step is removed.

## Chunk 1: required Apple baseline gates

The iOS workflow now retains its real Release XCFramework/device-app builds and
adds two required simulator execution gates on the same checkout:

- `:shared-domain:iosSimulatorArm64Test --device <selected UDID>` runs common-domain
  and Apple-specific tests with actual Kotlin/Native bindings.
- `xcodebuild test` executes the full `OfflineOTPAppTests` target in Debug against
  the staged framework, with its bundled fixture and Swift-export integration tests.

Selection uses the latest available installed iOS iPhone runtime, prefers an already
booted device within that runtime, and fails if no usable device exists. It does not
silently skip tests or download a runtime. Apple Silicon is required, matching the
published framework variants. Separate bounded steps and a 120-minute job ceiling
keep test execution visible instead of consuming the old device-build timeout.
An always-attempted artifact preserves logs, simulator inventory, native test reports
and the XCTest result bundle when available, even after a failure.

Status: workflow wiring and local source tests are not an Apple pass. Chunk 1 remains
pending until the framework, device app, domain simulator tests and app XCTest gates
all pass on one commit. The new workflow supersedes earlier descriptions above of
CI as compilation-only; legacy standalone SwiftPM tests remain retired.
