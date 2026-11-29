# Current migration and verification status

This is the current status summary. Dated audits and earlier per-chunk test counts
are historical snapshots, not competing descriptions of the shipping architecture.

## Verification

| Area | Recorded evidence |
| --- | --- |
| Android, Debian, Windows and macOS | Prior user report: all non-iOS builds/workflows and platform checks verified. A later Compose desktop matrix failed; see [follow-up](compose-desktop-cutover.md#validation-workflow-follow-up) |
| iOS | Confirmed failed build; Kotlin cutover and workflow fixes await a successful native run |
| CodeQL | Java/Kotlin autobuild failed compiling iOS metadata; source fixes await a successful rerun. Python, Rust and Actions analysis passed in that run |
| Local follow-up checks | Shared presentation/host JVM tests, Python regressions and architecture/shell checks pass; these do not replace native execution |

The non-iOS report does not supply a per-scenario artifact/device log. Preserve it
as user-reported verification, not an independent security audit or a guarantee for
later changes. Do not describe those platforms as wholly untested.

See the [failure and source-fix details](ios-kotlin-cutover.md#metadata-compilation-follow-up).
CodeQL default setup remains unchanged; no replacement workflow or skipped metadata task is used.

## Source architecture

- `shared-domain` owns portable document/protocol/interchange rules and workflow decisions.
- `ui-contract` owns engine-free render/frame/drag/presentation contracts.
- `ui-foundation` owns shared Compose rendering and Apple Compose bridges.
- `ui-model/jvmHostMain` and `ui/jvmHostMain` adapt JVM engine values and host services.
- Android and desktop retain native session, storage, lifecycle and capability adapters.
- iOS still uses substantial Swift production logic. Five leaf implementations and
  the live token-generation path have moved to Kotlin. Argon2id/BLAKE2b are now
  common Kotlin and used by JVM callers, but iOS vault KDF callers remain Swift.
  Live draft assembly, edit-metadata preservation and entry usage/HOTP/import-stamp
  decisions also use shared Kotlin. Live list filtering, stable ordering, categories
  and tag counts now use shared Kotlin, with temporary Foundation text primitives. Swift entry/material values and the engine/host
  cutover are not complete.

## Outstanding iOS work

See the [cutover inventory](ios-kotlin-cutover.md): models/crypto/storage, `VaultStore`,
automatic-backup orchestration, large vault/unlock coordinators, native lifecycle,
pickers/camera and package retirement. The sole approved Swift exception is a
minimal bridge to the official YubiKit SDK, not the current hardware orchestration.

The workflow no longer runs retired standalone SwiftPM tests. It runs shared Kotlin
presentation tests, builds both native frameworks, then compiles the actual Xcode
app dependency graph and checks the unsigned device IPA. Compilation still includes
remaining production Swift until callers migrate.

## Safety and release handoff

- Full backups copy the saved portable encrypted vault. Separate password-encrypted
  exports and preferences exports are different operations.
- Lock/background/close must invalidate stale requests and cancel secret-bearing work.
- No locked-vault automatic backup. OpenPGP full-vault backups/imports are removed.
- Do not run concurrent clients against one writable vault or discard recoverable
  candidates after an interrupted rekey/migration.

Related: [ownership](shared-ui-ownership.md), [target matrix](shared-code-migration.md),
[release checklist](shared-migration-release.md),
[native validation](shared-ui-native-validation.md),
[device checklist](shared-ui-device-checklist.md).

### iOS displayed reorder policy

Displayed-entry move validation and source-index permutations now belong to shared
`EntryListPolicy`, including drag eligibility and category-slot preservation.
`VaultStore` only converts the permutation into a candidate array and commits it;
Swift persistence and lifecycle orchestration are still pending replacement.
Common tests exercise forward/backward moves, rejected bounds/filters/no-ops and
reversible permutations. Added app tests require Apple execution; local sandbox
validation is not Kotlin/Native or Swift link evidence.

### Chunk 2a: password forms and browser exports

The live iOS password creator/editor and browser CSV serializer now use shared
`PasswordEntryCodec` complete-record operations. This includes foreign-column and
opaque archive edit branches. Swift still supplies model conversion, artwork and
session/commit orchestration. Broader Chunk 2 credential/import migration and Apple
execution remain pending; this slice is not a completed credential cutover.

Browser-password preview/import and raw archive creation now also use shared Kotlin
record assembly. CSV columns and raw archive bytes are retained; native conversion,
artwork and installation orchestration remain. This extends Chunk 2a but does not
complete Chunk 2 or establish an Apple build/test pass.

Full-email and masked password/token editors now delegate material validation and
complete-record assembly to `EmailEntryCodec`. Native typed form conversion,
connection editing, account creation/import decoding and session/commit handling
remain; Chunk 2 is still partial. Tests added for the native framework path require
Apple execution before claiming parity.

Typed email full-editor saves now pass redacted field DTOs to Kotlin for JSON-kind
validation and exact-number parsing, removing Swift `EmailFieldInput.json` from
that live boundary. Row enumeration/linking and connection/sender editing remain
native and are not considered completed by this change.

Email connection/sender settings now use Kotlin candidate assembly and identity
addition/removal/primary rules, including checked ID exhaustion. Swift supplies
form conversion and new UUIDs, plus unchanged session/commit orchestration. Native
execution and remaining Chunk 2 paths are still pending.

Manual email creation and legacy primary-account edits now delegate default field
assembly, validation and merging to Kotlin. Swift still supplies UUIDs and converts
the validated material into legacy account models. Import decoding and the rest of
Chunk 2 remain incomplete; native parity tests require Apple execution.

Kotlin retirement update: `NativeFileReader.swift` and
`HardwareOathRenamePolicy.swift` are deleted. Their live callers now use
Kotlin/Native `IosFileReader` and shared-domain `OathRenamePolicy` directly.
Revocable buffer delivery and rename naming rules have Kotlin tests; the current
common suite passes 36 tests on the JVM and source guards pass 830 tests. Native
Apple builds and hardware validation are still outstanding. Remaining Swift
components are transitional, not an approved final ownership boundary.

`HardwareOathCopyPolicy.swift` and its Swift tests are also deleted. Shared-domain
`OathCopyPolicy` owns copy eligibility and SDK names; the UI and YubiKit writer
call it directly. Current validation: 39 common Kotlin tests and 830 Python tests
pass; Apple compilation and hardware execution remain unverified.

`HardwareOathPolicy.swift` and its Swift-only tests are deleted. Kotlin now owns
OATH reconnect matching, counter consent and code expiry/admission; the reader
calls it directly. Latest validation: 44 common Kotlin tests and 831 Python tests
passed. Native Apple compilation and hardware validation remain outstanding.

`AutomaticBackupPolicy.swift` and its Swift-only tests are deleted. Automatic
backup defaults and coalescing delay are Kotlin-owned. The form reads shared
defaults and the shared scheduler uses the policy delay. Latest validation:
48 common Kotlin tests and 832 Python tests passed; Apple builds remain unverified.

FairEmail plaintext export now uses shared Kotlin complete-document serialization;
the Swift export implementation was deleted. Exact unknown metadata, identity
order, legacy single-identity records and output limits remain covered. Latest
local validation: 51 common Kotlin tests and 833 Python tests passed. This does
not complete step 1 or establish an Apple native build pass.

Thunderbird preview/import/export and export eligibility now use shared Kotlin
complete-entry operations. Swift account assembly, hostname parsing,
`ThunderbirdImport` and the unused CSV parser were deleted. Native UUID entropy
and transitional entry conversion remain. The legacy Swift CSV serializer still
has a password-export caller. Latest validation: 56 common Kotlin tests and
834 Python tests passed; Apple compilation remains unverified. Step 1 is partial.

The unused Swift password create/edit/CSV implementations and last Thunderbird
CSV serializer are deleted. Remaining password dialect/support wrappers require
shared policy injection instead of native fallback rules. Common contract and
rejection tests replace obsolete Swift implementation/parity tests. Latest local
validation: 58 common Kotlin tests and 835 Python tests passed; Apple build
validation remains outstanding. Step 1 remains incomplete.

OTP URI and migration account record assembly now belongs to shared Kotlin;
the Swift entry builders and raw QR classifier were deleted. Live camera routing
uses the shared parser/classifier; clipboard and migration metadata still cross
transitional native values. Native parser/serializer and collector components
remain. Latest validation: 62 common tests (compiled with `-Werror`, JVM 11 target)
and 836 Python tests passed. Apple build validation and the rest of step 1 remain.

`OtpUri.swift` is deleted. URI import/export now call the shared Kotlin port
directly; temporary DTOs and error wording live in the existing interchange
boundary. Common parser/serializer tests exposed and fixed uppercase OTP host
compatibility while preserving case-sensitive schemes. Latest validation:
65 common tests (`-Werror`, JVM 11 target), 836 Python tests, source boundaries and
diff checks passed. Apple validation and the rest of step 1 remain outstanding.

Swift migration protobuf parsing and the collector's native policy fallback are
removed. Live parsing calls Kotlin directly and batch policy injection is now
mandatory. DTO storage and presentation wording remain native; this is not full
collector/model retirement. Common coverage includes the independent exporter
sample plus malformed input and batch safety cases; 70 common tests passed with
`-Werror`. Apple compilation remains unverified.
