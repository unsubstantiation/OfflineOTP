# iOS Kotlin cutover — in progress

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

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
silently skip tests or download a runtime. The device is then checked against what
`xcodebuild -showdestinations` offers for the scheme, because `simctl` and `xcodebuild`
do not always agree on which simulators exist — naming one from the wrong list fails the
XCTest step with exit 70 ("Unable to find a device matching the provided destination
specifier") after the domain tests have already run on it. `scripts/ios/select-xcode-destination.py`
prefers the device the domain tests used when xcodebuild lists it and otherwise takes the
newest simulator xcodebuild offers; its output is kept in `ios/build/xcode-destinations.txt`
and uploaded with the evidence. If the XCTest step still cannot resolve the destination it
reboots that device and retries once (replacing a device that vanished outright with another
one xcodebuild offered), and reports any other failure exactly as it happened. Apple Silicon is required, matching the
published framework variants. Separate bounded steps and a 120-minute job ceiling
keep test execution visible instead of consuming the old device-build timeout.
An always-attempted artifact preserves logs, simulator inventory, native test reports
and the XCTest result bundle when available, even after a failure.

Status: workflow wiring and local source tests are not an Apple pass. Chunk 1 remains
pending until the framework, device app, domain simulator tests and app XCTest gates
all pass on one commit. The new workflow supersedes earlier descriptions above of
CI as compilation-only; legacy standalone SwiftPM tests remain retired.

## Chunk 2a: password form and browser export ownership

`PasswordEntryCodec` now owns complete-record password creation, the live common
browser-password editor, foreign credential-column editing and password-archive
metadata edits. The Swift host retains session/identity checks and commit handling,
but no longer assembles PWD1 material or reconstructs records in these editor
branches. Blank password edits keep the stored secret, extra columns retain their
original positions/names, archive bytes are never interpreted, and opaque record
fields/exact timestamps survive. Editor column snapshots are cleared after a save
attempt. The temporary adapter converts legacy entries and resolves artwork only.

Both live browser CSV export paths now delegate header retention, cross-dialect
cell mapping, foreign-schema refusal and RFC4180 serialization to Kotlin. Native
selection/reveal checks and default-dialect selection remain temporary callers.
Same-dialect agreeing headers retain the original columns, including optional data;
conversion to an explicitly selected different dialect keeps the existing mapping
behavior. Material byte buffers and the native exported Kotlin byte buffer are
cleared after use. Immutable credential strings still require ownership care and
are not claimed to be securely zeroizable.

Common tests cover form bounds/NUL rejection, blank-password retention, foreign
secret aliases, archive preservation, exact unknown numbers, CSV quoting and
cross-dialect mapping. Apple parity tests compare legacy and shared output but
require the Chunk 1 native test run; local JVM results are not native evidence.

Chunk 2 is **not complete**: email field editing and import decoding, password
import-to-record assembly, remaining SSH/material callers, LinSCP orchestration,
preferences/link workflows and remaining native validation/artwork decisions still
need caller-by-caller replacement. Existing shared CSV/provisioning/material codecs
should be reused, not duplicated. No OpenPGP paths are restored by this slice.

## Chunk 2b: browser import and password archives

Both live browser-password preview and import now use `PasswordEntryCodec.importFile`.
The shared CSV parser and material encoder assemble complete records, retaining raw
column names/order/values, optional browser metadata and intentionally empty imported
password cells. Display names preserve the legacy name/title/URL precedence and
username fallback. Both individual records and the aggregate document are validated
before publishing a candidate. The archive mode stores arbitrary bounded bytes
verbatim with the original filename (or the legacy blank-name fallback); it never
tries to parse an archived password file.

The Swift adapter only converts input/output buffers and resolves imported artwork.
Its owned Kotlin input buffer is cleared on success or failure. The live import
passes a single timestamp directly into shared assembly rather than rebuilding each
record to stamp it afterward. Preview still installs nothing; restore/commit/session
orchestration is unchanged. Legacy `PasswordImport` remains for package callers and
comparison tests, not as a live fallback.

Common tests cover raw columns, multiline cells, metadata numbers, empty passwords,
Safari OTPAuth columns, malformed files, byte-exact archives, name defaults and size
bounds. An Apple parity test is added but not claimed executed. Chunk 2 still needs
email editing/import decoding, remaining SSH/LinSCP material paths, preferences/link
workflows and remaining native policy decisions.

## Chunk 2c: email full-record and credential edits

The live full email editor and masked incoming/outgoing password editor now use
`EmailEntryCodec` for complete-record candidates. Shared Kotlin validates EMAIL
kind, single-record shape, connection material and output bounds. Blank password
inputs retain stored credentials; outgoing slots must match the stored identity
count. Unknown account/identity JSON fields, opaque entry extensions, exact numeric
values, usage and concealment survive. Legacy singular-identity material is read
and emitted in the existing plural-identity form. Temporary decoded/encoded byte
buffers and parsed record ownership are released on success and rejection.

`SharedEmailEntryAdapter` still converts native typed form rows to account/identity
JSON, while the host retains session/reveal checks and persist-before-publish
updates. Typed field parsing/linking and the separate connection editor still need
migration; this is not retirement of `EmailEditInput` or the native email model.
FairEmail encrypted/compressed import decoding also remains pending. Common tests
exercise multiple identities, retained blank secrets, exact unknown values, edited
metadata and invalid-count/length/document rejection. Apple fixture parity tests
are added but not claimed executed locally.

## Chunk 2d: typed email field validation

The full editor no longer calls Swift `EmailFieldInput.json` before shared assembly.
Its adapter now converts rows into redacted `EmailFieldDraft`/`EmailIdentityDraft`
DTOs. Kotlin validates their declared JSON kinds, parses compound fragments with
the existing bounded strict parser, retains numeric decimal lexemes without Double
conversion, and validates the completed email material/record. Text remains text,
not JSON to reinterpret. Malformed numbers, mismatched kinds, duplicate object keys
and oversized material fail without returning a partial candidate.

This supersedes Chunk 2c's remaining native typed-value parsing at the save boundary.
Native form-row enumeration and protocol/encryption field-linking still remain;
the connection/sender editor and account creation/import decoding are also pending.
Common tests cover all six field kinds, nested unknown fields, numbers above 2^53,
fraction lexemes, malformed fragments and bounds. Apple tests cover the real DTO
export/adapter path but require native execution; local checks are not native proof.

## Chunk 2e: email connection and sender settings

The connection/sender editor now calls `EmailEntryCodec.settings` rather than
`EmailSettingsInput.build`. Kotlin validates protocol/connection settings, sender
addresses, identity counts and removal/primary-slot rules; updates legacy `pop` and
`starttls` aliases when present; and preserves existing credential and unknown
fields. New SMTP identities receive the existing defaults and account association.
Their IDs increment exactly from the greatest stored ID, rejecting exhaustion
instead of overflowing. Primary selection rewrites primary flags and moves the
selected identity first while retaining the other identities' order.

The native adapter converts existing form DTOs and supplies fresh UUIDs for new
identities. Integer conversions are checked before crossing the Int32 boundary so
invalid UI values cannot trap Swift. Existing host session/identity/reveal guards,
added-password clearing and persist-before-publish commits remain unchanged.
Native form construction and UUID generation are temporary ports, not approved
final Swift exceptions. Account creation and FairEmail import decoding, and other
Chunk 2 credential/interchange paths, remain unfinished.

Common tests cover additions/removals/primary ordering, unknown metadata, retained
secrets, invalid connections and counts, protected identity removal and Int64 ID
exhaustion. Added native parity tests are not proof of an Apple run.

## Xcode version-stamp sandbox repair

The merged-base Apple build reached the version-stamp phase and failed because it
attempted to overwrite the processed app Info.plist, declared only as a script input.
The project now generates a separate stamped plist in `DERIVED_FILE_DIR` before
processing. That file is the declared script output and `INFOPLIST_FILE`; the
committed `App/Info.base.plist` and version script are declared inputs. Xcode owns
processing the generated input into the final bundle and signing remains afterward.
`ENABLE_USER_SCRIPT_SANDBOXING` stays enabled. The version timestamp and pinned
`SOURCE_DATE_EPOCH` behavior are unchanged. Capabilities and privacy strings move
unchanged from the XcodeGen info properties into the base plist. Tests exercise the
actual generation command, immutable source template and deterministic output.
A fresh Apple build remains required to confirm the Xcode dependency/sandbox path.

## Chunk 2f: manual email account defaults and legacy edits

The live manual account creator and legacy primary-account edit form now call
`EmailEntryCodec.manualAccount` through the temporary native adapter. Kotlin owns
the FairEmail account/identity defaults, input cleanup and validation, blank-password
retention, and primary-identity merge with the existing material. Unknown account
and primary-identity properties and all secondary identities survive legacy edits;
existing record metadata preservation and transaction checks remain in their already
migrated/shared caller paths. New UUID values are still supplied by the native port.

The adapter decodes the validated material into the legacy account model while
clearing its temporary byte buffer. That remaining decode/model dependency is not
full ownership migration, and encrypted/compressed FairEmail import decoding remains
unfinished. Common tests exercise defaults, blank secret retention, secondary and
unknown-field preservation, numeric metadata and invalid connection/credential
inputs. Native parity tests compare legacy defaults ignoring fresh UUID values but
have not been executed here. No Apple/native pass is inferred from local JVM tests.

## Chunk 2g: FairEmail plaintext backup interpretation

Live FairEmail preview/import now use `FairEmailBackupCodec.importPlain` after the
temporary native `backupPlaintext` decrypt/gzip boundary. Shared Kotlin validates
backup/root/account shapes, each account's material and the aggregate vault bounds;
promotes the first primary identity while retaining other identities' order; and
assembles complete EMAIL records. Unknown account/identity fields and exact numbers
remain in encoded material instead of round-tripping through Swift account values.
Both single-account and accounts-array backup forms remain supported. Any invalid
row rejects the whole candidate, never a partial import. Imported artwork remains
a native presentation lookup. Plaintext/native Kotlin bridge buffers are cleared.

The existing Swift crypto/compression code is factored into an explicit port used
by both legacy comparison helpers and the migrated caller. It still sniffs file
format, decrypts and inflates data; those operations and FairEmail export are not
claimed migrated by this slice. Shared tests cover exact metadata, identity order,
unchanged input bytes, malformed UTF-8/rows and limits; Apple parity tests remain
unexecuted locally. Chunk 2 remains incomplete.

### Kotlin/Native file-import reader replacement

Deleted `NativeFileReader.swift` and its Swift-only tests. `IosFileReader` now owns
worker dispatch, bounded streaming reads, security-scoped URL access, cancellation,
byte wiping and identity-bound main-queue delivery. The existing root host calls
Kotlin directly and copies the callback's borrowed bytes before returning; it
cancels outstanding work on teardown. Shared `FileReadDelivery` owns revocable
buffer delivery with Kotlin tests for cancellation, duplicate results and limits.
The remaining Swift `BoundedFileReader` still has other callers and is not retired.

Validation: 829 Python guards passed; boundary checks passed; the new Kotlin
reader type-checks against sandbox platform stubs. Stub checks are not Apple SDK
compilation, concurrency tests, or runtime proof. Native framework/app validation
still requires the macOS CI gates.

### Kotlin OATH rename naming policy replacement

Deleted `HardwareOathRenamePolicy.swift`. Shared-domain `OathRenamePolicy` now
owns rename validation, UTF-8 identifier limits, literal-period disambiguation,
and reconstruction of the old ID for comparison with the raw hardware ID.
`HardwareOathReader` calls Kotlin directly; its SDK invocation still rejects
noncanonical old IDs and collisions before sending one rename command. No new
Swift adapter or Swift parity tests were added. The obsolete rename cases were
removed from the mixed Swift copy-policy test file; copy-policy coverage remains.

Kotlin tests cover all 20 existing rename naming vectors, SDK argument escaping,
old-ID reconstruction, UTF-8 boundaries, invalid UTF-16, and supplementary Unicode
format characters. Validation: 36 common Kotlin tests passed on the JVM, 830
Python guards passed, and source boundaries/diff checks passed. Apple framework
compilation and hardware execution remain unverified; this is not completion of
the full YubiKit bridge reduction or of chunk 2.

### Kotlin OATH seed-copy policy replacement

Deleted `HardwareOathCopyPolicy.swift` and its Swift-only test file.
`OathCopyPolicy` in shared-domain now admits only TOTP/HOTP, enforces digit,
period and HOTP counter bounds, and delegates SDK name/identifier construction
to the shared rename naming rules. The seed-copy selection UI and live
`HardwareOathWriter` call Kotlin directly. The remaining SDK bridge still checks
raw-ID collisions, seed bounds, template identifier equality and cancellation
before a single provisioning call; seed buffers are still cleared afterward.
No additional Swift adapter was introduced.

All 20 existing copy-policy vectors now have Kotlin tests, alongside non-OTP
rejection, exact numeric bounds and escaped SDK argument assertions. Validation:
39 common Kotlin tests passed on the JVM; 830 Python tests, shared boundaries and
diff checks passed. Native Apple SDK compilation and on-key NFC/USB-C validation
remain outstanding. This replaces one component, not the entire hardware bridge
or the remaining credential/interchange scope.

### Kotlin OATH operation safety policy replacement

Deleted `HardwareOathPolicy.swift` and its Swift-only tests. Shared-domain
`OathOperationPolicy` now owns exact raw credential identity matching after
reconnect, ambiguity rejection, HOTP calculation consent and ASCII OTP/expiry
validation. `HardwareOathReader` passes raw identity fields and native Date epoch
seconds to Kotlin directly and converts only the validated expiry back to Date.
The SDK bridge still performs cancellation checks and sends each command once.

The replacement retains the 30-second HOTP display window and bounded TOTP
validity. It additionally rejects invalid periods and nonfinite clock inputs.
Kotlin tests cover all identity fields, duplicates, consent, expiry boundaries,
malformed codes and nonfinite times. Validation: 44 common Kotlin tests and 831
Python tests passed; source boundaries and diff checks passed. Apple SDK builds
and NFC/USB-C execution remain unverified. Hardware orchestration is not yet
reduced to the final minimal SDK bridge, and chunk 2 remains incomplete.

### Retired Swift automatic-backup configuration policy

Deleted `AutomaticBackupPolicy.swift` and its Swift-only tests. The existing
shared `BackupAutomationPolicy` now exposes interval/retention defaults and the
change-coalescing delay; the iOS form reads these defaults directly from Kotlin.
`AutomaticBackupSchedule` uses the same Kotlin delay for first-change and catchup
scheduling. Existing native credential encryption and file I/O are not replaced
by this slice.

Common Kotlin tests replace the 11 configuration contract vectors and UTF-16
password-boundary tests, and exercise coalescing, catchup, stale completions and
locked-session rejection. Validation: 48 common Kotlin tests and 832 Python tests
passed; source boundary and diff checks passed. Apple SDK compilation remains
unverified, and the broader migration is still in progress.

### Step 1 continuation: FairEmail plaintext export

The live FairEmail exporter now passes complete entry documents to shared-domain
`FairEmailBackupCodec.exportPlain`. Deleted the Swift `EmailMaterial.exportBackup`
serializer and its obsolete Swift round-trip assertions. Kotlin owns selection
filtering, account/material validation, legacy single-identity handling, address
fallback for blank account names, empty folders/contacts, restore-root fields and
the 8 MiB output limit. Unknown account/identity fields and exact JSON numbers do
not round-trip through native account values. Callback bridge buffers are wiped.

Validation: 51 common Kotlin tests passed on a JVM 11 bytecode target using the
sandbox JDK/compiler, including export round trips, unknown metadata, primary
ordering, blank-name fallback, legacy material and mixed selections. 833 Python
tests, architecture source checks and whitespace checks passed. Native Apple
compilation is not verified. A pre-existing redundant Elvis compiler warning in
`ProvisioningCodec` remains outside this change.

Step 1 is not complete: FairEmail decryption/inflation, Thunderbird account
assembly/export, remaining SSH/LinSCP/provisioning/preferences native paths and
retirement of their Swift implementations remain. The containing Swift email
component still has live callers and is therefore not deleted wholesale.

### Step 1 continuation: Thunderbird complete-entry interchange

Shared-domain `ThunderbirdEntryCodec` now owns Thunderbird CSV account grouping,
incoming/outgoing selection, mail-server parsing/defaults, account/identity
assembly, export eligibility and CSV row generation. UUID entropy remains a
caller-supplied platform function. Live preview/import/export and selection
callers delegate through the existing transitional email model bridge.

Deleted the Swift `ThunderbirdImport` component, `EmailMaterial` Thunderbird
import/export methods, hostname parsing helpers and the unused native Thunderbird
CSV parser. The small Swift CSV serializer remains because legacy
`PasswordCsvExport` still calls it; it is not claimed retired. Removed obsolete
Swift Thunderbird assertions and replaced them with common Kotlin tests.

Coverage includes case-insensitive username grouping, multiple outgoing
identities, primary/secondary identity rules, POP/mailbox/default host handling,
legacy mail-scheme PASSWORD exports, browser-login exclusion, all record
separators, quoted secrets, malformed rows and invalid ports. Validation:
56 common Kotlin tests passed (JVM target 11); 834 Python tests, boundary checks
and whitespace checks passed. No native Apple build or runtime parity is claimed.
Step 1 remains incomplete: FairEmail decryption/inflation and remaining native
SSH/LinSCP/provisioning/preferences paths still require migration and deletion.

### Step 1 continuation: retire superseded password serializers

Deleted the obsolete Swift password create/edit/CSV serialization implementations,
header conversion helpers and their private error vocabulary. Deleted the final
Swift `ThunderbirdCsv` serializer component, which no longer has production
callers. `PasswordCsvExport.swift` remains only as transitional dialect/support
vocabulary, native-model conversion and selection aggregation. Admission/common
edit helpers now require the injected shared interchange port; their duplicate
native fallback rules are removed. Do not describe the whole file as retired.

Deleted obsolete Swift password implementation/parity tests. Existing common
complete-record tests cover the active paths; added common browser-edit contract
vectors and create rejection tests for empty passwords, missing identity, NUL,
oversize form fields and issuer bounds. The remaining native entry-document test
fixture now calls the active shared editor rather than the deleted implementation.

Validation: 58 common Kotlin tests and 835 Python tests passed; source boundaries
and whitespace checks passed. Apple compilation remains unverified. This retires
superseded implementations, not the still-pending SSH/LinSCP/provisioning,
preferences, or FairEmail decryption/inflation paths.

### Step 1 continuation: provisioning record ownership and raw QR routing

Shared `ProvisioningEntryCodec` now owns complete OTP record assembly for pasted
URIs, scanned accounts and Google Authenticator migration account confirmations.
Deleted `OtpUri.entry` and `MigrationAccount.entry` Swift builders. Existing
native parsed values temporarily cross the bridge as typed fields and borrowed
seed bytes; Kotlin owns record validation, kind-specific fields, tags, exact usage
stamps and default concealment. Native artwork resolution remains supplied by the
bridge. Temporary bridge seed buffers and Kotlin owned seed copies are cleared.

Raw QR classification now uses `InterchangeCodec.qr` and shared parsing, preserving
untrimmed camera input and migration-prefix routing. Deleted the Swift QR
classifier; its enum remains a transitional DTO. Swift parser/URI serializer and
migration payload/collector components still exist and are not claimed retired.
Removed obsolete Swift assembly/classifier assertions, retained native parser
coverage, and moved dependent app fixtures to the shared record builder.

Common tests cover all four OTP kinds, parameter/tag/seed preservation, exact
Int64 timestamps, migration-style RFC seed parameters, unstamped mode, invalid
inputs, caller buffer ownership and QR routing. Removed the redundant rawPath
Elvis expression in shared provisioning parsing rather than suppressing its warning.
Validation: all common production/test sources compiled for JVM 11 with `-Werror`;
62 common tests and 836 Python tests passed. Source boundaries/diff checks passed.
Apple framework compilation remains outstanding. Step 1 is still partial.

### Step 1 continuation: retire Swift OTP URI parser/serializer

Deleted `OtpUri.swift` and its Swift-only tests. The live URI import and QR export
call the shared interchange port directly; no Swift URI parser, percent codec or
serializer remains. Only the temporary parsed-value DTO, error wording and QR
result enum were retained in the existing `InterchangeAdapter.swift` boundary.
They do not parse or serialize links. Existing app test callers use the shared
port rather than the removed static Swift APIs.

Common parser/serializer tests replace native coverage for URI shapes, malformed
percent encodings, duplicate parameters, bounds, mOTP, Steam, tags, escaping and
round trips. These exposed a shared compatibility bug: uppercase OTP hosts were
rejected despite the previous Swift parser accepting them. Kotlin now normalizes
the host for kind lookup while retaining case-sensitive scheme validation.

Validation: 65 common tests passed, with all common production/test sources
compiled using `-Werror` and JVM target 11. 836 Python tests passed, as did source
boundary and whitespace checks. Apple SDK compilation/runtime validation remains
outstanding. Migration protobuf/parser/collector, SSH/LinSCP/preferences and
FairEmail decryption/inflation retirement are still pending; step 1 is incomplete.

### Step 1 continuation: retire Swift migration protobuf parsing

Deleted the Swift migration URI/base64/protobuf parser and its helpers, and the
obsolete Swift parser/batch implementation tests. The live caller invokes
`interchange.migration` directly, implemented by the shared Kotlin codec.
Removed the native batch-policy fallback: collector initialization now requires
the shared authority, which decides identity matching, duplicate handling,
limits, session-generation admission and one-shot completion.

`MigrationImport.swift` is not wholly retired: it still contains temporary
account/payload DTOs, native ordered DTO retention and presentation wording. It
cannot parse protobuf or make fallback batch-admission decisions. Moving account
buffer ownership and the remaining presentation/collector wrapper is outstanding.

Common Kotlin tests replace parser/batch coverage using the independent MIT
export sample, malformed URI/base64/protobuf fixtures, enum/field/version
rejections, counter/seed/name bounds, account mapping, duplicate/foreign batches,
replay, lock, generation changes and aggregate limits. Validation: 70 common tests
passed with `-Werror` and JVM target 11; source boundaries and diff checks passed.
Apple compilation/runtime validation is still required. Step 1 remains partial.

### Workable chunk 1: migration account ownership

Completed the migration account-ownership source cutover. Shared-domain
`MigrationAccountCollector` parses QR text directly, owns retained `PortableOtp`
seed buffers in batch-index order, destroys rejected duplicate/foreign payloads,
and clears retained seeds on cancellation, lock/generation rejection, overflow,
incomplete/denied transfer, successful transfer and assembly failure. Transfer is
one-shot and returns a validated complete entry document, not native seed DTOs.
Malformed QR input preserves an otherwise valid open export. The native owner
cancels collection on session retirement and teardown.

Deleted `ios/Sources/OfflineOTPKit/MigrationImport.swift`, including its native
account/payload DTOs, ordered collector and presentation implementation. Removed
the migration methods/protocol from the Swift interchange boundary and removed
`SharedMigrationBatchAuthority`. The live store uses the Kotlin collector directly;
remaining native entry conversion/artwork lookup happens only after transfer.
Existing confirmation-ticket and persistence-before-publication protections remain
in the store and belong to the later store/model migration chunks.

Shared `MigrationPresentation` owns progress, errors, confirmation and bounded
preview wording. Preview names strip control/format/separator characters and avoid
cutting surrogate pairs. Swift no longer constructs migration payload values or
retains parsed seed arrays. Raw scanned text and converted complete entry values
remain sensitive immutable/native data; this is not a claim of physical erasure.

Validation: all common sources/tests compiled with `-Werror` and JVM target 11;
77 common tests and 837 Python tests passed. Ownership tests retain alias probes
to verify seed disposal on every collector exit, including duplicate/foreign
rejection, cancellation, overflow and denied transfer. Source boundaries and diff
checks passed. Apple SDK compilation, simulator and device execution remain
outstanding; this source cutover is not native release acceptance.

### Workable chunk 2: SSH material and connection handling

Deleted `SshMaterial.swift`, the native SSH factory in `Entry`, the native manual
SSH assembly branch, and LinSCP's second SSH binary decoder. The existing live
manual form already called shared `EntryDraftCodec`; it now uses shared
`SshEntryCodec` for port/target rules. The same target rules run during shared
record loading, not only when creating a form entry. The shared binary codec now
also rejects NUL-containing keys and enforces the 32 KiB per-key UTF-8 byte ceiling
on decode (not merely the UTF-16 character count).

Shared Kotlin owns unset/default port handling, trimmed host/user validation,
password-preserving connection projection, destination summaries and seed-free
identity projection. Decoded key text preserves stored whitespace; encoding trims
outer whitespace. Canonical and legacy SSH1 framing are retained. Temporary
`SharedSshEntry.swift` only forwards the existing native model's display/copy
calls to Kotlin and converts key-field results; it contains no SSH policy or
binary codec. Complete entry/model ownership remains chunk 7.

The native document projection refuses SSH unless its identity was supplied by
the shared validated-document boundary. LinSCP SSH parsing and its post-enrichment
result now use the injected document port, propagated through direct imports and
auto-routed encrypted-backup restore. The selection sheet now supplies both shared
ports instead of accidentally taking native defaults. Native LinSCP crypto,
session-link enrichment and other transformations remain chunk 5; this is not a
claim that LinSCP or the native Entry model has been retired. Standalone native
SSH drafting/decoding is intentionally no longer a compatibility implementation.

Common tests cover canonical/legacy framing, malformed lengths/UTF-8/NUL/trailing
bytes, multibyte boundary inputs, borrowed-byte preservation, ASCII port syntax,
connection summaries/identity/password semantics, load-time target rejection,
complete manual entry assembly and lossless edit metadata. Validation: all common
sources/tests compiled with `-Werror` and JVM target 11; 83 common tests and 838
Python tests passed. Shared boundary and diff checks passed. Apple SDK compilation,
simulator and device execution remain outstanding.

### Workable chunk 3: preferences interchange

Deleted the Swift `PreferencesExport.swift` interchange engine and obsolete native
codec tests. `IosPreferencesCodec` owns the iOS portable catalog (23 keys at the time of this
chunk; 24 since the fifth pass added `ui_theme`), device-bound
exclusions, export construction, typed-value validation, import summaries and the
complete application plan. It reuses the shared bounded preferences parser. A
failed or foreign document yields no values to apply; known values are all checked
before publication, while unknown/refused keys are reported in sorted order.
Absent settings remain absent on export, integer values remain signed Int32,
string/set limits are enforced, and iOS never carries a secret via this format.

`SharedPreferences` only converts existing settings-port values and invokes the
shared codec. Import requires an atomic settings port and makes one throwing batch
write after complete conversion; there is no non-atomic per-key fallback. The
existing PropertyListSettings atomic disk/cache publication remains native until
the persistence/platform-service chunks. This chunk does not claim Kotlin/Native
ownership of OS preferences IO. Temporary key names, port/value/result vocabulary
and error wording remain in `PreferencesSettings.swift`, without a catalog,
parser, serializer, export builder or application planner. The preferences method
has also been removed from the generic Swift interchange adapter.

Common replacement tests cover every portable key/type, exclusion of device-bound
names, sorted import/export summaries, unknown/refused keys, foreign/malformed
files, all-or-nothing typed plans, empty plans/absent defaults, duplicate snapshots,
Int32 endpoints/overflow, Boolean-versus-integer distinctions, UTF-16 string limits,
set limits and document/key bounds. Validation: 88 common tests passed with all
common production/test sources compiled using `-Werror` and JVM target 11; 839
Python tests, shared source boundaries and diff checks passed. Apple compilation,
simulator and device execution remain outstanding.

### Workable chunk 4: FairEmail encrypted/gzip input source cutover

Deleted the Swift backup transport detector, v0/v1 decryptors, PBKDF2 helper,
gzip inflater and obsolete native backup-account parser from EmailCredentials.
The live import/preview and password-prompt callers now invoke Kotlin; the Swift
caller only copies the bounded input, maps seed-free failure codes and converts a
complete shared entry document. No native decrypt/inflate fallback remains.

Common `FairEmailImport` owns size/format selection, version/framing validation,
provider calls and buffer cleanup. Plain JSON, gzip, headerless v0 CBC and versioned
v1 GCM remain supported, including decrypted gzip content. Native
`IosFairEmailImporter` uses zlib and the maintained cryptography-kotlin OpenSSL3
prebuilt provider 0.6.0 (iOS-only dependency). The fixed upstream KDFs remain SHA1 /
65,536 rounds for v0 and SHA512 / 120,000 rounds for v1, with 256-bit keys. No
private CommonCrypto GCM symbols, deprecated APIs, custom cipher implementation or
new Swift crypto adapter was added. CBC remains an unauthenticated read-only
compatibility exception, not a new vault/export format.

Compressed input and expanded plaintext are capped at 8 MiB. Native inflation
checks stream completion/CRC and rejects trailing bytes or concatenated gzip
members instead of silently importing only the first member, an intentional
hardening versus the previous Swift reader. Owned transient buffers are cleared;
immutable strings and provider-internal key copies cannot be promised physical
erasure. Native email editor/material models remain for later cleanup.

Validation: 93 common tests plus 2 desktop/JCA provider tests passed (95 total),
with common and desktop test sources compiled using `-Werror` and JVM target 11.
Independent Python cryptography/OpenSSL/gzip fixtures cover plain, gzip, encrypted
plain and encrypted gzip for both upstream versions with a UTF-8 password. Tests
also exercise wrong passwords, GCM tampering, framing/version refusals, cleanup on
success/failure and size limits. 840 Python tests, shared source boundaries and
diff checks passed. Three Apple simulator tests were added for real native crypto
and zlib, including exact inflation limits, CRC/truncation and trailing/member
rejection; these have NOT run here. Apple framework linking, dependency resolution,
app compilation and runtime validation remain required native gates.

### Workable chunk 5: LinSCP interchange source cutover

Deleted `LinScpVault.swift`, its obsolete native implementation tests, the unused
native LinSCP filename helper and the LinSCP methods/INI DTO from the generic Swift
interchange boundary. The live selection sheet, direct import/export, first-run
restore and unlocked backup preview call the Kotlin engine. Generic native backup
routing accepts an injected shared opener for LinSCP (including explicit `auto`
selection); absence of that opener fails closed rather than running a Swift codec.
`SharedLinScp.swift` only converts bounded input/output documents/bytes and maps
seed-free failure codes to existing presentation errors. Selection/session and
persistence-before-publication checks remain with the later store/host chunks.

Common `LinScpInterchangeCodec` owns JSON/bundle/INI interpretation, protocol and
port defaults, labels, session assembly, main/tunnel key-link enrichment, export
selection and UTC filenames. Common `LinScpTransport` owns LSCPVLT2 framing,
authenticated transport sequencing, raw/Base64 master-key interpretation, lscp1
HMAC verification and stream decoding, and operation-local buffer disposal.
Kotlin/Native provides portable Argon2id v1.3 at 64 MiB / 3 passes / 1 lane, existing
Apple HMAC-SHA256, OpenSSL3 AES-256-GCM with `LSCPVLT2` AAD, and Security-framework
random salt/nonces. Authentication failures never select a fallback parser/KDF.
No OpenPGP dependency or engine was introduced.

Opaque entry fields, exact integer lexemes, session JSON and all accepted PWD1
columns survive export. Export keeps original PWD1 bytes, field spelling and order,
instead of the old Swift filtering to url/username/password/linscp_* columns.
INI assembly now also retains private-key paths, local directories and independent
key/S3 credentials that the prior implementation discarded; paths are metadata
only and are never read. Proxy/tunnel settings, unknown INI fields, embedded
certificate/private-key blobs, hostkeys and presets remain bounded credential
data, not silently filtered values. Oversized/malformed inputs fail as a whole.
Immutable strings and provider-internal copies are not claimed physically erased.

Validation: all common sources/tests plus desktop provider tests compiled with
`-Werror`, JVM target 11. 101 common + 5 desktop tests passed (106 total), including
Rust's lscp1 known answer, independent Python argon2-cffi/OpenSSL encrypted bytes,
the full 64 MiB KDF known answer, deterministic framing, authentication/tampering,
proxy/tunnel/main credential links, raw/Base64 bundle keys, exact extensions,
384 KiB blob preservation, and ownership/cleanup on success/failure. 841 Python
tests, shared source boundaries and diff checks passed. Two native tests were
added for real Apple/provider interoperability and fresh-random export/restore;
they have not run locally. Apple framework linking/app builds and simulator/device
runtime acceptance remain required. Full native model/host/engine retirement is
not implied by completing this interchange source cutover.

### Chunk 6 — credential helper retirement

Shared `CredentialPresentationCodec` now owns password/email read projections, canonical password
lookup, browser admission and selection consensus, credential copy choices, email detail masking,
typed editor fields, legacy connection-mode derivation, identity removal permissions and linked
protocol/pop and encryption/starttls edits. Live document decoding supplies immutable projections
to the temporary native Entry DTO; missing projections fail closed rather than invoking a Swift parser.
Live email editor initialization and detail rendering call Kotlin. Manual-account results no longer
round-trip through a Swift email validator.

Deleted native PWD1 framing, browser CSV parsing/import builders, password/archive/email factories,
email material creation/validation/serialization, and email field/build/apply/linking engines.
Retained Swift credential files contain transitional vocabulary/form-state DTOs, not parallel engines.
Retired Swift engine/parity tests are replaced by shared Kotlin ownership/behavior coverage.
Immutable projection strings are sensitive snapshots released with the legacy model; they are not
physically wipeable. Authoritative model/session retirement remains subsequent work.

Validation: JVM11 compilation with `-Werror` and common/desktop tests; Python ownership/source
checks. These are not Apple compilation, framework signature/linking or app-runtime evidence;
that native acceptance remains outstanding on a Mac.

### Chunk 7 — authoritative entry models

The live Apple document boundary now returns immutable Kotlin `EntryModelSnapshot` handles.
Kotlin owns the complete stored record, typed defaults, bounds and credential validation,
canonical record serialization, opaque extension lexemes, account equality and account hashing.
The host never rebuilds saved records from Foundation values. Swift Entry is now a read-only
forwarding handle; its field dictionary is a non-authoritative compatibility view only.
Equality/hash delegate to Kotlin rather than Swift String comparison (whose canonical Unicode
equivalence differs from Kotlin). Sensitive structural identity keys stay private to Kotlin.
Caller-owned payload buffers are independent copies; conversion clears the intermediate Kotlin
buffer. Snapshot strings remain immutable, sensitive values, not physically wipeable storage.

Deleted native Entry parsing, per-field defaults, field-bag mutators, seed interpretation,
serializer, account comparison rules, EntryDraft engine, EntryUsage mutation engine and native
VaultDocument codec/default fallback. Persistence and backup entry points require an explicit
shared document adapter. Replaced two final live native mutations with shared candidates.
The remaining native OTP/crypto routines are chunk 8, not retired by this change. Session/store
orchestration and persistence execution remain later chunks, not model ownership.

Model-oracle tests were retired in favor of common Kotlin model tests and direct JVM execution
of the all-kind/invalid-document, metadata and opaque-extension fixture corpora. Existing native
crypto/persistence integration suites that need entry models are registered under the app's real
Kotlin-framework XCTest target instead of the standalone SwiftPM oracle target; they are not
silently dropped. A source guard verifies that every relocated suite is registered there.
The fixture helpers only call the shared validator/immutable patch operation, not a Swift parser.

Validation: 124 common/desktop Kotlin tests with JVM11 `-Werror`, plus Python ownership/source
checks and boundary/diff checks. Apple framework compilation/linking and simulator execution,
including the retargeted integration suites, remain unexecuted here; no native acceptance claim.

### Chunk 8 — active cryptography

Live vault and backup KDF/encryption operations now use common `VaultCryptoEngine` through the
explicit `IosVaultCrypto` instance. Common Kotlin owns KDF validation, legacy PBKDF2-SHA1
credential splitting (16-byte key/verifier), Argon2id credential splitting (32-byte key/verifier),
AES-GCM nonce/ciphertext/tag framing, constant-time comparison and operation bounds. Argon2id uses
the existing shared RFC 9106 implementation. Apple AES-GCM, PBKDF2 and SHA-256 use the maintained
OpenSSL3 cryptography-kotlin 0.6.0 provider; HMAC uses the existing Kotlin/Native Apple primitive
adapter. Kotlin/Native Security supplies entropy; entropy failure throws, with no weaker fallback.

The Swift VaultCrypto file is now vocabulary plus an explicitly injected forwarding handle,
not a crypto implementation or global provider registry. PasswordVault, self-contained vault
containers, encrypted exports/restores, automatic-backup credential records and hardware-unlock
wrapping all receive that shared provider. The WebAuthn RP hash/challenge entropy use it too.
Removed Swift Argon2id/BLAKE2b, CommonCrypto PBKDF2, CryptoKit AES/SHA/HMAC, byte-comparison and
random-generation implementations. Removed the unused native Entry token-generation method and
Swift token algorithms; the live shared OTP engine remains authoritative. Retained KdfParameters
contains only standalone header bounds, not a cryptographic algorithm.

Shared ownership tests cover password/intermediate cleanup, independent output copies, explicit
credential destruction, provider-result bounds and entropy failures. Borrowed inputs remain
caller-owned. Swift conversion clears Kotlin transfer buffers and destroys shared credential
holders. Immutable password strings, Swift COW copies and provider-internal key objects are not
claimed physically wipeable. Format/session/Keychain/hardware orchestration is still native until
its later chunks; replacing the primitives does not retire those components.

Validation: **136/136** common/desktop Kotlin tests, JVM11 with `-Werror`; **847** Python tests;
boundary and diff checks clean. Independent coverage includes NIST AES-GCM (including empty
plaintext), SHA/HMAC, legacy and production-parameter Argon2 vault fixtures, authenticated vault
headers, backup-credential and hardware-wrapper vectors, Unicode PBKDF2, tampering, wrong keys/AAD,
and the independent HOTP/TOTP/Steam/mOTP corpus plus RFC vectors. Native algorithm tests were
retired in favor of these Kotlin tests. Existing wrapper integration suites are registered in the
real-framework app XCTest target rather than silently excluded from all targets.

`AppleVaultCryptoTest` adds Apple-provider vector/authentication checks, but was **not executed**
in this Linux workspace. Kotlin/Native compilation/linkage, framework signatures, Xcode and actual
Apple app/runtime acceptance remain outstanding. JVM/JCA results do not prove the Apple provider.

### Chunk 9 — persistence execution and atomic storage

Added common `VaultPersistenceExecutor`: candidate/document authentication, existing-file/key
verification, optimistic exact-byte conflict checks, verified rollback preservation, checked promotion,
authenticated backup/restore, and sticky recovery-required quarantine. Rekey/migration retain the
exact old ciphertext before replacing the live file. Exceptions during promotion (including failed
acknowledgment/readback) never authorize a rollback or another write. Orphan staging files block
initialization and mutations; nothing automatically deletes unexplained recovery artifacts.

Production `SharedPersistenceAdapter` now delegates whole operations instead of mirroring workflow
phases. Removed Swift's native persistence state machine and Foundation `FileByteStore` writer.
The remaining app `FileByteStore` is only an API/buffer bridge to `IosAtomicFileStore`: bounded
non-symlink descriptor reads, private same-directory staging, complete writes, file sync, rename,
directory sync and readback comparison. Owned buffers are cleared where mutable; document strings
remain immutable sensitive values. Existing `PasswordVault` recursive locking serializes operations;
this is not a cross-process compare-and-swap or filesystem-wide lock.

Swift still prepares encrypted documents and credentials through shared model/crypto adapters and
publishes compatibility KDF settings only after successful persistence. Password/session orchestration,
property-list preferences/settings, bookmark/keychain/service I/O, export destinations and UI lifecycle
remain later service/host work. There is no new journal claiming atomicity across the settings file:
new vaults/rekeys are self-contained, allowing password recovery even if compatibility settings were
not published. Restore now requires the matching key, rather than blindly copying unauthenticated
bytes. No automated orphan recovery UI is claimed; preserve files for explicit recovery.

Validation: **144/144** host Kotlin tests (JVM 11, `-Werror`), **848** Python tests, shared boundary
and diff checks. Host persistence tests cover create/rekey/backup/restore, both keys, header AAD,
conflicts, failures before/after write acknowledgment, corrupted readback, exact rollback preservation,
borrowed-buffer ownership and sticky orphan quarantine. Apple runtime store/executor and real-app
bridge tests were added/updated. Apple compile/link/generated Swift bridge, file protection/durability
behavior and simulator/device execution remain **unverified** here and require Apple CI; source/host
tests are not native execution evidence.

### Chunk 10 — automatic-backup service execution

Moved the automatic-backup service's managed-directory preparation and filesystem execution out of
Swift into `IosAutomaticBackupServices`/`IosManagedBackupDirectory`. The common
`AutomaticBackupExecutor` now owns managed output naming, input bounds, exclusive-create/readback/
retention ordering, failure classification, and revocation checks before effects. The native port
creates private ciphertext-only files with `O_EXCL | O_NOFOLLOW`, applies complete file protection
before writing, checks full writes, syncs file/directory, bounds reads, and rechecks regular-file kind
before removal. The old Swift write, filename formatter, permission setup, directory listing and
pruning loop are deleted; `SharedAutomaticBackup` transfers encrypted buffers and clears its owned
Kotlin copy. Existing session backups call this executor inside their existing file coordination.

No retention occurs on uncertain write acknowledgment or mismatched/failed readback. Cancellation
can leave a completed or partial ciphertext output, but does not authorize subsequent pruning; no
automatic cleanup guesses whether an output is recoverable. Retention stays scoped by recognized
name and format, preserving manual files, directories and symlinks. A clock rollback cannot delete
the output just verified, even if that temporarily retains one extra file. Cancellation does not undo
an already executing OS write/removal, and provider coordination is not a cross-process filesystem
transaction. Directory-sync/protection failures are surfaced as failure without deleting evidence.

This is a **bounded service extraction**, not retirement of every Apple service or of the Swift host.
Security-scoped URL lifetimes, NSFileCoordinator, timers/dispatch, snapshot capture, configuration
bookmarks, Keychain/biometrics and the session/UI orchestration still remain native Swift. Backup
credential framing/encryption orchestration and property-list settings are also not claimed removed.
The end-state requirement at the top of this document remains outstanding; only the official SDK
bridge is the approved permanent Swift exception.

Validation: **152/152** common/desktop Kotlin tests, JVM 11 with `-Werror`; **849** Python tests;
source boundaries and whitespace checks clean. Added common service-port tests for exclusive-create
collisions, uncertain writes, invalid readback, cancellation before/after effects, retention failures,
malformed/oversized listings, borrowed buffers and clock rollback. Added Apple runtime tests for real
service creation/pruning, symlink preservation/rejection and exclusive creation. Existing app backup
integration tests now exercise the Kotlin service via the production bridge. Apple compilation/link,
generated bridge signatures, file-protection/provider behavior and simulator/device execution remain
**unverified** locally. Logs: `/tmp/service-kotlin.log` and `/tmp/service-python.log`.

### Chunk 11 — biometric/Keychain native service source cutover

Deleted the Swift `LAContext`, Security query construction, access-control creation, item replacement,
read/delete execution and raw-system-error mapping. `IosBiometricKeyStore` now calls LocalAuthentication
and Security directly. The live `KeychainBiometricKeyStore` is only a temporary Swift protocol/DTO and
buffer/callback adapter, with no native fallback. Common `BiometricKeyPolicy` owns account/key bounds,
separate LA-error/OSStatus mappings, and destroyable owned deliveries. Supported keys are AES session
keys (16/24/32 bytes); invalid accounts cannot authorize an unscoped item deletion.

Preserved service/account isolation and the existing service identifier. Items remain generic-password,
`WhenUnlockedThisDeviceOnly`, biometric-current-set protected, and explicitly nonsynchronizable. Only
biometric authentication is requested—never device-passcode fallback. The same authenticated context
is supplied to the item read and invalidated when finished; callback delivery is always enqueued to the
main queue. Type and key length are checked before transferring Keychain results. CF objects are
released; mutable Kotlin key copies and Swift bridge buffers are cleared/destroyed. Apple-owned
immutable CFData/OS copies and Swift returned arrays are not claimed physically wipeable. Replacement
still uses delete/add, not an atomic Keychain transaction; a failed add may remove the old shortcut,
never the password-encrypted vault. Access-control/data construction precede deletion.

The host still checks the session/attempt ticket before adopting a delivered key. Kotlin service
completion does not confer session authority. Existing late/duplicate callback tests continue to cover
that host gate. UI wording/DTOs, Keychain-enabling password verification, settings, bookmark/security-
scoped access, scheduling, file coordination, and broader session orchestration are not retired by this
chunk. The end-state migration is still incomplete.

Validation: **156/156** host Kotlin tests, JVM 11 `-Werror`; **851** Python tests; architecture boundary
and diff checks clean. Common tests cover error namespaces, account/key bounds, owned-copy isolation,
invalid provider output and idempotent destruction. Noninteractive Apple tests cover invalid requests
and availability vocabulary; app tests exercise the production service's invalid save/load and main-
queue callback bridge. Logs: `/tmp/biometric-kotlin.log`, `/tmp/biometric-python.log`.

**Apple gates outstanding:** native compilation/linking and CoreFoundation/LocalAuthentication Swift
bridge signatures have not been verified here. On a configured Apple host, run the shared-domain native
tests, build the actual framework/app, and run app XCTest. On an enrolled device also verify: enable
only after vault-password verification; successful one-prompt unlock; cancel/fallback/lockout offers the
password; enrolled-set change invalidates the shortcut; lock/rekey rejects late callbacks; removing a
shortcut only affects its account; and a copied/restored app container cannot recover the device-only
item on another device. No host/source test establishes those OS access-control guarantees.

### Chunk 12 — saved automatic-backup credential service source cutover

Removed `OfflineOTPKit/AutomaticBackupCredentialCodec.swift` and Swift record I/O from
`AutomaticBackupCredentialStore`. Common `AutomaticBackupCredentials` now owns the unchanged ABP1
wire format: `ABP\x01 || nonce12 || ciphertext || tag16`, with the magic/nonce header as AAD and
HMAC-SHA256 domain `OfflineOTP automatic backup credentials v1` deriving a separate wrapping key
from the unlocked vault key. The production service calls Kotlin entropy/crypto directly, rather than
composing shared primitives in Swift. No vault/backup format, KDF parameter or domain change is made.

Common `AutomaticBackupCredentialService` owns canonical configuration validation, pre-write
authentication, atomic storage invocation, exact readback verification, authenticated/strict-UTF8 load
and explicit forget. It never deletes a wrong-key, malformed or ambiguously written record. Temporary
plaintext, derived-key and ciphertext buffers are cleared in finally blocks. Configuration strings
remain immutable sensitive values, not physically wipeable. Failed acknowledgment does not authorize
automatic rollback, deletion or configuration adoption. Pending staging artifacts block replacement.

`IosAutomaticBackupCredentials` and its fixed-filename native record capability own filesystem access
through the Kotlin/Native atomic writer. Nonregular/symlink records cannot be read, replaced or removed;
oversized records are rejected on read/save but can be explicitly forgotten if regular. Reads and
writes have ciphertext bounds. This is not cross-process locking or an atomic transaction with the
vault, preferences or bookmark provider. The generic native reader retains its outer 16 MiB ceiling
in addition to the credential-specific preflight/post-read limits; there is no unbounded read.

The Swift store is now only configuration DTO serialization, bookmark destination validation and
key-buffer transfer. Bookmark creation/resolution and security-scoped lifetimes remain Swift and
are **not** claimed migrated. A codec-only bridge exists inside app tests, not as a production fallback.
Independent vector integration tests use the Kotlin codec; the existing app store tests use the
production Kotlin service. Native host/session migration is still incomplete.

Validation: **160/160** host Kotlin tests, JVM 11 `-Werror`; **852** Python tests; source boundary and
whitespace checks clean. Tests include independent existing ABP1 vectors, every-byte tampering, wrong
keys, malformed configuration/UTF8, caller buffer preservation, explicit forget, write failures before/
after acknowledgment, readback corruption and pending-artifact rejection. Apple tests add real native
round-trip/forget and symlink preservation/rejection. **Apple compilation/linking, generated Swift APIs,
filesystem protection/durability and simulator/device tests remain unverified here**; source/host results
are not native evidence. Logs: `/tmp/credentials-kotlin.log`, `/tmp/credentials-python.log`.

### Chunk 13 — automatic-backup bookmark and scope service source cutover

Moved bookmark creation/resolution and automatic-backup security-scope start/stop into
`IosBackupLocation`/`IosSecurityScopedLease`. Removed the corresponding Foundation service calls
from Swift `AutomaticBackupConfiguration` and `SessionAutomaticBackup`. Swift retains only a binary
bookmark bridge, configuration DTOs, and a temporary lifetime owner whose `deinit` calls native close.
That owner remains strongly retained by detached work through the coordinated write; disable drops
queued work but cannot prematurely release a grant held by a worker already executing.

Common `BackupLocationPolicy` bounds absolute UTF8 paths and opaque bookmark data; a present empty
or oversized bookmark is invalid, not equivalent to absence. Native resolution uses without-UI and
rejects stale, invalid or non-file URLs without falling back to the stored folder. It returns the
resolved NSURL itself rather than reconstructing a URL from its path, preserving provider capability
metadata. Bookmark bytes remain opaque. A denied security-scope start remains acceptable for app-local
URLs, as before; only successful starts authorize stops. `SecurityScopeRelease` plus a native NSLock
makes close idempotent and thread-safe. Grant release relies on explicit host-owner teardown, not a
Kotlin garbage-collection finalizer. Temporary mutable bookmark bridge buffers are cleared; Foundation
NSData and configuration DTO copies are not claimed physically wipeable.

This does not move the remaining NSFileCoordinator, timers/dispatch, property-list settings,
configuration JSON DTO serialization or Swift session/UI hosts. Existing import-file security-scoped
access already lives in Kotlin/Native and is unchanged. The overall end-state migration remains
unfinished, and this source cutover is not evidence of native provider behavior.

Validation: **163/163** host Kotlin tests, JVM 11 `-Werror`; **853** Python tests; shared architecture
and diff checks clean. Common tests cover UTF8/path/bookmark bounds, absent-versus-invalid bookmark
routing, and one-shot/denied grant-release decisions. Added native Foundation bookmark round-trip,
invalid-bookmark/no-fallback, local URL and lease-close tests, plus production Swift bridge tests.
Existing backup cancellation/lifetime checks remain. **Apple compile/link/generated bridge signatures
and all native runtime tests are unverified locally.** Real Files/provider folder selection, process
restart/resume, stale grants, revoked provider access and grant lifetime during disable/in-flight work
must be validated on Apple CI/devices; common/source tests cannot establish those OS guarantees.
Logs: `/tmp/location-kotlin.log`, `/tmp/location-python.log`.

### Chunk 14 — automatic-backup file coordination source cutover

Removed the Swift NSFileCoordinator/accessor/error-handling block from `SessionAutomaticBackup`.
`IosCoordinatedAutomaticBackup` now owns provider coordination and native timestamp/UUID acquisition
for output naming. Both write and explicit retention calls pass through the Kotlin coordinator.
`SharedAutomaticBackup` is only an encrypted-buffer/admission bridge; it does not manufacture a
provider path or name. `IosBackupDirectoryCoordinator` uses the original NSURL, coordinates for merging,
and constructs the managed-directory capability from the accessor's supplied URL—not the pre-coordinate
path. Accessor failures and coordinator NSError are independently checked.

Common `CoordinatedAutomaticBackup` admits at most one synchronous accessor operation, requires that
one operation actually complete, and refuses success if coordination reports failure (including after
a write), work is revoked, or an accessor is absent/duplicated. It rejects late accessor execution
after return. The port contract is synchronous and serialized; it is not an arbitrary concurrent callback
API. It never retries, rolls back or cleans up uncertain output. An OS operation already executing cannot
be recalled; a provider error after a successful accessor may leave a valid ciphertext and completed
retention, but must not report success or authorize publishing session state. Existing host completion
checks and scope lifetimes remain in force.

Validation: **167/167** host Kotlin tests, JVM 11 `-Werror`; **854** Python tests; shared boundary and
diff checks clean. Added common coordinator-port tests for missing/duplicate/late accessors, provider
failure before/after execution, exceptions, and revocation before/after write. Added real Foundation
local-directory coordination/readback/prune/cancellation tests. Existing app backup integration tests
now route through the native coordinator. **Apple compilation/link, generated bridge signatures,
NSFileCoordinator/provider semantics and all native runtime tests remain unverified locally.** Real
provider URL redirection, coordination failures, cancellation and in-flight grant retention still need
Apple CI/device coverage. Logs: `/tmp/coordination-kotlin.log`, `/tmp/coordination-python.log`.

Settings persistence, timers/dispatch and Swift session/UI orchestration remain unfinished. This is
not a complete Swift host retirement or evidence of an end-to-end native app build.

### Chunk 15 — plist settings persistence source cutover

Removed the Swift `PropertyListSettings` implementation from OfflineOTPKit. The temporary app class
in `SharedPropertyListSettings.swift` only forwards the existing settings protocol and converts optional
integers. `IosPropertyListSettings` owns locked snapshots, native plist decode/XML serialization and
Kotlin atomic file storage. Unknown supported plist values remain in snapshots and survive merges;
Swift no longer owns a dictionary, serializes a plist or writes this file.

Common `VerifiedSettingsStore` owns publication ordering: encode and decode the complete candidate,
write, compare exact readback, then adopt the freshly decoded immutable native snapshot. A failed
encode cannot publish anything. Unreadable existing settings, orphan pending artifacts and ambiguous
write/readback failures quarantine the owner rather than silently replace the file with defaults.
A new owner must reopen/recover before further mutation. Empty/default reads do not authorize writes
over unreadable files. This intentionally tightens the old behavior that could publish cache changes
before persistence and silently overwrite corrupt files. Batch imports still merge only changed keys,
preserve unmentioned settings/vault metadata and propagate failures before UI adoption.

The legacy nonthrowing setters/removal remain nonthrowing forwarding methods for compatibility: they
cannot surface every storage error to host UI, but failed operations no longer alter the shared cache.
Their broader host error presentation is not claimed solved. Compatibility credential publication is
still not atomic with the vault file; self-contained headers remain recovery authority. This store is
serialized within an owner, not a cross-process lock or concurrent-owner conflict-resolution service.
Native plist object copies/immutable snapshots are not claimed physically wipeable.

Moved `PropertyListSettingsAtomicTests` from the standalone package to the real app XCTest target and
updated the interruption expectation to require reopen after uncertain storage failure. Added common
fault-injection tests for merge/remove/reopen, unmentioned-key preservation, encode failure, corrupt/
pending input, failed acknowledgment and readback mismatch. Added Apple actual plist/NSNumber and
corrupt-file preservation tests. **171/171** host Kotlin tests passed (JVM 11, `-Werror`); **855** Python
tests passed with no skips; boundary and diff checks clean. The temporary toolchain/dependencies were
restored outside the repository after the sandbox reset. Logs: `/tmp/settings-kotlin.log` and
`/tmp/settings-python.log`.

**Apple compilation/linking, generated Swift dictionary/boxed-integer bridge, plist type fidelity,
filesystem behavior and all native runtime tests remain unverified here.** They require native CI/app
execution. Timers/dispatch, configuration DTO serialization and the large Swift session/UI host still
remain; this is not the complete end-state migration.
