# Current migration and verification status

## Current evidence

The [source ownership review](shared-ui-ownership-review.md) identifies six remaining
consolidation areas: editors, details, email copy choices, URI import, hardware
progress/cancellation and unlock form state. Most leaf rendering is common, not
all application presentation/workflow ownership.

The shared-presentation consolidation and current SSHBoss backup importer are merged.
Neither merge establishes complete GUI convergence or native interoperability.
The [consolidation record](shared-presentation-consolidation-2026-11-20.md) identifies
remaining ownership/lifecycle review; [SSHBoss import](sshboss-key-session-interchange.md)
documents supported categories and the separate, older export format.

Latest inspected failures at `e796bb5`:

- Android: unresolved `JSONObject` in an obsolete `SshBossVault` branch. The merged
  importer rewrite removes that branch; no successful rebuild is recorded here.
- Debian/Windows: app-image build steps failed. Exact causes were unavailable through
  accessible annotations. Added compiler/Gradle annotations improve diagnosis, not proof of repair.
- Swift CodeQL: hosted runner was not acquired; cancellation supplies no compilation result.

No builds, tests or workflow dispatches were run for the importer/diagnostic changes,
this documentation refresh or the later dependency refresh. Earlier non-iOS counts
and platform passes below belong to their stated revisions and must not be used as
current certification.

## Earlier migration inventory

The sections below retain implementation-time ownership claims for review. They
are not a freshly measured call graph or proof that all native orchestration is shared.

## Shared GUI requirement and confirmed remaining exceptions

The required end state is all application GUI in common Compose, not merely shared
shells with platform-owned fields. See [confirmed routes and corrective sequence](shared-gui-convergence.md).
The inspected Android authentication and settings credential routes now render common
Compose fields inside policy-only Android containers; their native input layouts and
custom widget helpers are removed. OS accessibility/autofill and IME verification are
still pending. The desktop AWT startup-error dialog has been replaced locally with a
common Compose screen (packaged verification pending). Feature-family and root
presentation routing now have common owners, and deterministic iOS resource staging
is implemented. This source review does not certify packaged font rendering,
resource linking or runtime completion on any platform.

## Current ownership checklist

Use the [active completion plan](shared-ui-completion-plan.md), reviewed against
`92de92ad849b5a392f0ce2375b034ba832d42b3d`, for the remaining chunks and current
starting point. The [older checklist](shared-ui-completion-checklist.md) and its
follow-ups retain detailed historical caller/deletion evidence. Apple operations including
explicit conversion, and JVM create/rekey/save/open/snapshot/recovery, now delegate to
common owners. Cancellable JVM conversion and Android live reads now also delegate to
common owners. Android normal save now also uses the common verified opaque-key owner.
Android create/rekey preparation, journal metadata publication/recovery execution, snapshot,
explicit conversion and verified reset now also delegate to common owners. Unused raw-copy
backup/restore APIs are deleted; shared quarantine and pending-sidecar checks protect the
transaction paths. Platform/restart/listener/provider certification remains open and must not
be confused with implementation ownership. The next bounded implementation is authoritative
model/session mutation (desktop deletion/adoption first), not another journal/save migration.
The retired PasswordVaultTransaction API stays deleted. Historical entries below describe
implementation-time states; the active plan supersedes their "next slice" recommendations.
No new platform certification is implied by this source-review refresh.

## Verification

| Area | Recorded evidence |
| --- | --- |
| Windows, Debian and macOS | Native workflows completed successfully at `011d190`; see the linked native evidence. Packaged launch/physical-device scenarios remain separate. |
| Android | `:ui:compileAndroidMain` fails on a Drawable/Boolean name collision; local fix and strengthened stub/regressions await native rerun. Manual-only device-validation jobs did not run. |
| iOS | **Workflow failed; no IPA artifact was produced.** Intermediate framework/app compilation and shared-domain simulator-test steps passed, but app unit-test compilation uses removed APIs. Test-source calls are corrected locally; no new build is being run. Packaging/upload were skipped. |
| CodeQL | Workflow completed successfully at `011d190`; no setup change made. |
| Local repair checks | Before subsequent iOS fixture-source edits: 2132 Python guards passed; sandbox/65 contracts/466 artwork, desktop 491 passed (2 existing skips), UI 411+3 passed, 24 instrumentation sources stub-compiled. No further tests/builds were run at the user's direction; those counts do not validate the later source edits. |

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
- iOS still uses substantial Swift production orchestration. Common Kotlin now owns
  password provisioning/verification, credential metadata/defaults, header construction,
  password byte-opening, container crypto, backup password/pre063 decryption and fresh
  backup writing. Swift protocol parsers/default adapters and deterministic backup writer
  APIs were deleted. `VaultStore` still constructs Swift `PasswordVault`: file/model/
  lifecycle and candidate/transaction orchestration have not fully moved.
- Credential settings publication is now a required throwing batch invoked inside the
  common verified-promotion commit; publication failure quarantines that owner. Ordinary
  settings setters/removal still use error-swallowing adapters and require separate review.
- Entry draft/metadata/mutation/list policies and shared rendering exist; authoritative
  native entry collections, session adoption and outer backup/hardware/UI effect dispatch
  still prevent complete shared ownership. Kotlin/Native/Apple bridge evidence for the
  cumulative implementation remains pending.

## Outstanding iOS work

See the [cutover inventory](ios-kotlin-cutover.md): models/crypto/storage, `VaultStore`,
residual automatic-backup decisions, large vault/unlock coordinators, native lifecycle,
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

### Workable chunk 1 completed: migration account ownership

Deleted `MigrationImport.swift` and the native migration DTO/collector/authority
conversion path. The live Kotlin collector now owns parsed account seeds and
returns one complete entry document, disposing buffers on rejection, cancellation
and transfer. Kotlin also owns migration presentation/preview rules. Native entry
conversion, confirmation/commit orchestration and artwork resolution remain for
later model/store chunks. Current validation: 77 common Kotlin tests (`-Werror`,
JVM target 11), 837 Python tests, source boundaries and diff checks passed. Apple
native compilation and runtime validation remain unverified.

### Workable chunk 2: SSH source cutover

Swift SSH framing/connection policy and the native SSH factory/manual builder are
removed, including LinSCP's duplicate key decoder. Common Kotlin owns framing,
load-time target validation, form port parsing, display summaries and identity
projection. Native Entry/UI callers retain only shared-result projections; full
model ownership remains outstanding. LinSCP enrichment still belongs to chunk 5
and now revalidates its SSH result through the shared document port. Direct import,
selection and auto-routed backup paths pass that port. Validation: 83 common tests
with `-Werror`/JVM 11 and 838 Python tests passed; source boundary/diff checks passed.
Apple native build/runtime acceptance is still unverified.

### Workable chunk 3: preferences interchange source cutover

The Swift preferences parser/export/application planner is deleted. Shared Kotlin
now owns the iOS catalog, device-bound exclusions, typed snapshots, bounded wire
format and complete import plan. The native caller converts values and requires
one atomic batch write, with no per-key fallback. `PreferencesSettings.swift`
retains only temporary port/value/key/error vocabulary; OS settings IO remains in
the existing native store pending persistence/platform migration. Validation: 88
common tests (`-Werror`, JVM 11), 839 Python tests, source boundaries and diff checks
passed. Apple native build/runtime acceptance remains unverified.

### Workable chunk 4: FairEmail transport source cutover

FairEmail detection, version/framing policy, decryption/inflation orchestration and
cleanup now live in Kotlin. Kotlin/Native uses zlib and the iOS-only OpenSSL3
prebuilt provider 0.6.0; the Swift import path no longer decrypts or inflates.
The Swift backup parser and helpers are deleted. Bounded single-member gzip,
headerless v0 CBC and authenticated v1 GCM inputs remain supported; trailing gzip
data/members are now refused. Legacy CBC authenticity limitations still apply.
Validation: 93 common plus 2 JCA tests passed with `-Werror`/JVM 11; 840 Python tests,
boundaries and diff checks passed. New Apple crypto/inflater tests are present but
unexecuted locally. Native dependency resolution/linking and simulator/app/device
acceptance remain outstanding. This is not complete email-model retirement.

### Workable chunk 5: LinSCP interchange source cutover

The native LinSCP codec is deleted. Kotlin owns complete session/document assembly,
key-link enrichment, metadata-preserving export, bundle/INI/key interpretation,
lscp1 authentication and LSCPVLT2 framing. Kotlin/Native supplies Argon2id, Apple
HMAC, OpenSSL3 GCM and secure random salt/nonces. All live iOS import, selection,
export and auto-routed restore paths call the shared engine without a native
fallback. Opaque entry/PWD1 fields and embedded material are retained; INI key paths
and local directories are metadata only, never dereferenced. Existing native
store/host orchestration remains for its scheduled chunks. Validation: 106 Kotlin
tests (101 common + 5 desktop, `-Werror`, JVM 11) and 841 Python tests passed, along
with boundaries/diff checks. New native LinSCP tests are unexecuted locally; Apple
link/build/runtime acceptance remains outstanding.

Chunk 6 source cutover: credential reads, email editor projections/link rules, copy/detail policies
and browser admission/consensus now use shared Kotlin. Removed replaced Swift credential engines
and factories; temporary Entry/form DTO conversion remains until model/store retirement. Shared
Kotlin behavior tests cover legacy modes, opaque typed values, masking, multi-identity permissions,
copy fallbacks, foreign browser-column refusal and malformed input. Apple build/runtime acceptance
is still outstanding; source checks and JVM tests are not native proof.

Chunk 7 source cutover: the live Apple Entry handle delegates to immutable shared Kotlin models.
Kotlin is authoritative for complete field storage, typed defaults, validation, serialization,
lossless extension metadata, account equality and hashing. Removed replaced native Entry,
EntryDraft, EntryUsage and VaultDocument engines; the remaining Entry/form vocabulary is a
read-only host bridge, not a second model implementation. Existing model-dependent integration
suites now target the app's actual Kotlin framework. Common/desktop model and fixture tests run
locally; Apple build/link/runtime acceptance remains outstanding. Active native crypto is chunk 8.

Chunk 8 source cutover: active vault/backup KDF, AES-GCM, hashes/MACs, secure entropy and comparison
now use explicit shared Kotlin crypto instances. Deleted the replaced Swift Argon2id/BLAKE2b,
CryptoKit/CommonCrypto implementations and dead token algorithms. Native vault persistence,
Keychain/biometric operations, credential-record framing and hardware orchestration remain for
later chunks. Validation: 136 common/desktop Kotlin tests (JVM11, `-Werror`) and 847 Python tests;
Apple-provider tests added but Apple compilation/link/runtime verification is still outstanding.

### Chunk 9 persistence execution cutover

Common Kotlin now executes verified persistence, exact rollback preservation, conflict detection,
authenticated recovery and ambiguous-outcome quarantine; Kotlin/Native owns the atomic file writer.
Swift retains only storage/model buffer bridges, host serialization and later service/session/settings
orchestration. Removed the native phase oracle and Foundation vault-file writer. Validation: 144 host
Kotlin tests and 848 Python tests; boundaries/diff clean. Apple runtime tests added but native build,
Swift bridge and runtime durability/file protection remain unverified. See `ios-kotlin-cutover.md` for
ownership limits, recovery behavior and the remaining Apple gates.

### Chunk 10 automatic-backup services (bounded extraction)

Kotlin now executes managed-directory preparation, private exclusive backup creation, exact readback
verification and scoped retention with cancellation checks. Removed the replaced Swift file-writing,
permission/listing/pruning and naming implementations. New common fault-injection tests cover uncertain
I/O, collisions, readback failures, cancellation and clock rollback; Apple service runtime tests added.
Validation: 152 Kotlin tests, 849 Python tests, boundary/diff checks. Apple build/bridge/protection/provider
runtime evidence remains outstanding. Swift security-scoped lifetimes, file coordination, timers,
Keychain/biometrics, bookmarks, settings and session hosts remain; this does not claim all Apple-service
migration is complete. See the cutover document for exact ownership and failure semantics.

### Chunk 11 biometric/Keychain service source cutover

Kotlin/Native now owns LocalAuthentication and Keychain create/read/delete, preserving the device-only,
biometric-current-set, nonsynchronizable item and same-context authentication. The Swift service is a
DTO/buffer bridge only; common Kotlin handles bounds, status mapping and destroyable deliveries. Host
session-ticket admission remains unchanged. Validation: 156 Kotlin tests, 851 Python tests, clean
boundaries/diff. Apple noninteractive/bridge tests added but native build, generated APIs and enrolled-
device security flows remain unverified. Other native services and Swift session/UI hosts still remain;
see the cutover document for the required Apple/device gates.

### Chunk 12 saved automatic-backup credentials

Common Kotlin now owns ABP1 framing/wrapping, configuration validation and verified credential-record
save/load/forget; Kotlin/Native owns the fixed-file storage capability. Removed the Swift credential
codec and record filesystem implementation. The Swift store only converts DTOs/key buffers and handles
remaining bookmark validation. Validation: 160 Kotlin tests and 852 Python tests, boundaries/diff clean.
Apple runtime tests added but compile/bridge/filesystem/runtime evidence remains outstanding. Bookmarks,
security-scoped lifetimes and the broader Swift host migration remain unfinished.

### Chunk 13 backup bookmarks and security-scoped access

Kotlin/Native now executes backup bookmark creation/resolution and scope acquisition/release. Common
Kotlin owns location bounds and one-shot release decisions. Removed the replaced Swift service calls;
a temporary Swift owner explicitly closes the lease when detached work releases its last reference.
Resolved provider URLs are preserved rather than rebuilt from paths, and invalid/stale bookmarks do
not silently fall back. Validation: 163 Kotlin tests, 853 Python tests, clean boundary/diff checks.
Apple bookmark/bridge tests added but native compilation and provider runtime verification remain
outstanding. File coordination, settings, timers and Swift session/UI orchestration still remain.

### Chunk 14 automatic-backup provider coordination

Kotlin/Native now owns NSFileCoordinator, coordinated-directory selection and timestamp/UUID output
naming. Removed the Swift coordinator/accessor/error block. Common Kotlin requires one completed,
admitted accessor and a successful provider acknowledgment; absent/duplicate/late accessors and
uncertain outcomes cannot report success or trigger retries/cleanup. Validation: 167 Kotlin tests,
854 Python tests, clean boundary/diff checks. Apple coordination tests added but native build/bridge
and real-provider behavior remain unverified. Settings, timers and Swift session/UI hosts still remain.

### Chunk 15 settings persistence

Kotlin/Native now owns plist decoding/XML serialization, locked snapshots and atomic storage. Common
Kotlin gates cache publication on exact readback and quarantines unreadable/pending/uncertain files.
Removed the Swift plist writer/cache; the app class is only a settings protocol bridge. Batch imports
remain throwing; legacy individual setters still cannot report every storage error to host UI.
Validation: 171 Kotlin tests, 855 Python tests (no skips), clean boundaries/diff. App plist integration
tests are now registered against the actual framework; native tests added but Apple build/bridge/plist
runtime verification remains outstanding. Timers and Swift session/UI orchestration still remain.

### Portable presentation follow-up: surface navigation (first slice of step 3)

`ui-contract/commonMain/PortableSurfaceNavigation` now owns the live iOS dialog key,
opening generation and transition/dismissal cleanup decisions. `ComposeVaultHost`
reads that state instead of maintaining a second mutable key/epoch pair. It executes
shared effect instructions for restore cancellation, automatic-backup draft-secret
release, hardware cancellation and import-buffer dismissal before publishing the
next navigation state. Same-surface reopening and import-flow transition behavior
are intentionally preserved. Request UUID invalidation, session admission, native
cancellation handles and actual buffer disposal remain host responsibilities.

This is portable Kotlin with a live Apple caller, not complete shared navigation
adoption across Android/desktop/iOS. JVM hosts do not yet use this controller.
`ui-model` and `ui` remain JVM-host adapters. The large Swift surface renderer,
form drafts/validation, submit routing, screen messages and navigation destinations
remain to migrate in bounded vertical slices. No Swift package is retired here.

Validation: all portable contract sources plus five navigation behavior tests compile
with JVM 11 / `-Werror`; all five tests pass. Python suite: 865 tests pass with no
skips. Architecture and whitespace checks pass. Native framework export, generated
Swift signatures and Xcode execution remain pending Apple CI; host/source tests are
not Apple execution evidence.

### Shared screen definitions: preference and import-choice dialogs

`VaultPreferenceSurfaces` now defines the complete password-import choice, token-usage
notice, search-fields selector and sort selector in portable Kotlin. Their Swift row,
section, wording and selection-marking implementations are deleted, with no fallback.
Search selection normalization, deduplication, valid-option filtering and empty-selection
validation also belong to Kotlin. The current Apple caller supplies settings snapshots
and executes the persistence effect; it no longer assembles those four screens.

These classes are intended shared implementations, not compatibility facades. The app
is unreleased: no internal migration path or backward-compatible host API is required.
Remaining Swift screen assembly and orchestration must be replaced and deleted, not
preserved as an architectural exception. Current Swift call sites do not establish
completion of that work, and JVM preference hosts have not yet adopted these definitions.

Validation: ten shared navigation/screen behavior tests pass with JVM 11 `-Werror`.
The Python suite passed 865 tests before adding the final source-retirement guard;
the focused navigation/retirement guard also passes. Native export/Swift compilation
and rendered UI interaction require Apple CI verification.

### Shared settings, backups and tool catalog

Deleted Swift `settingsSurface`, `backupSurface` and `unifiedToolGroups`. The portable
`VaultSettingsSurfaces` now owns those complete menu definitions, timeout/search/layout
summaries, biometric visibility, hardware-removal availability and informational/action
classification. One Kotlin catalog supplies both dialog sections and vault tool groups.
The Swift caller supplies a nonsecret `VaultSettingsSnapshot` and executes selected
host actions; it does not construct the replaced menus. Removed the obsolete `.gpg`
filename promise from the backup menu; retired OpenPGP full-vault export is not offered.

Four additional Kotlin tests exercise capability states, inactivity summaries, timestamp
wording and exact dialog/tool catalog parity. All 14 navigation/screen tests pass with
JVM 11 `-Werror`; all 866 Python tests passed before the final deletion guard, which
also passes separately. Existing reachability tests now inspect the actual Kotlin catalog
and still verify dispatch on the live Apple caller. Architecture/diff checks pass.
Apple compile/export/runtime verification remains pending. This does not claim full
Swift coordinator retirement or adoption of these menus by Android/desktop hosts.

### Shared card-display, auto-lock and About definitions

Deleted the Swift row/section definitions for card display, auto-lock and About.
`VaultPreferenceSurfaces` now owns the fixed card schema, draft-over-current-value
selection, auto-lock projection (including custom/empty draft values), About link
rows and build-version fallback. The Apple caller provides settings and bundle values;
existing shared Compose forms still render these screens and host save effects are
unchanged. No compatibility/fallback screen was retained.

Three additional behavior tests cover all 15 card field slots, explicit empty drafts,
unknown-field exclusion, custom auto-lock values and About build/link behavior.
All 17 navigation/screen behavior tests pass with JVM 11 `-Werror`; 867 Python tests
pass with no skips. Architecture/diff checks pass. The temporary local toolchain
was restored outside Git after the sandbox reset. Apple export/compilation and app
interaction remain unverified locally; the overall coordinator replacement is unfinished.

### Shared operation forms and tag projection

`VaultOperationSurfaces` replaces the Swift screen definitions for password change,
quick-unlock enrollment, backup export/restore, FairEmail import, PIN/counter prompts
and tag editing. Their Swift rows/sections and tag counting/selection implementation
are deleted. Kotlin owns the fixed form schemas, secure-field kinds, preview rows,
button wording, tag ordering and entry-membership counts. Duplicate tags in a single
entry count once. The shared form factory is stateless; it never caches prior drafts.
Rendered text and String copies are not claimed physically wipeable.

Existing session checks, operation admission, actual save/import/export and credential
cleanup remain in the native caller. Those must still be replaced; screen extraction
is not complete shared application orchestration or retirement of the Swift host.
No fallback form or internal compatibility path was introduced.

Five new Kotlin behavior tests verify secure field projection, blank defaults/no prior
state retention, optional read-only previews, raw PIN/counter preservation, full-copy
versus password-export separation and tag membership/selection. All 22 shared
navigation/screen tests pass (JVM 11, `-Werror`), all 868 Python tests pass with no skips,
and boundary/diff checks pass. Generated Apple APIs, native compilation and actual
form interaction remain pending Apple CI verification.

### Shared link import, artwork, storage and confirmation screens

Removed Swift link-import/QR-state rows, artwork catalog/reset row construction,
Thunderbird count/plural wording, storage information rows and `deleteSurface`.
`VaultOperationSurfaces` now owns those complete definitions. Apple supplies capability,
migration-status, entry and filesystem-name snapshots, not row/section schemas.
Delete rendering receives no fabricated entry when selection is absent; actual mutation
still requires the existing native selection/session admission checks. No replacement
Swift builder or fallback was introduced.

Five new Kotlin tests cover all link-import flags, optional migration notices, artwork
reset/catalog separation, Thunderbird singular/plural/fallback, informational-only storage
and missing-entry/issuer-label delete projection. All 27 shared navigation/screen tests
pass (JVM 11, `-Werror`); 868 Python tests pass with no skips. Architecture/diff checks
pass. Apple generated signatures, app compilation and rendered interactions remain
unverified locally. The remaining Swift editors, hardware/backup forms and operation
orchestration are still unfinished; this is not full shared-host completion.

### Shared LinSCP import/export presentation

Deleted Swift `linScpImportSurface` and `linScpExportSurface`. `VaultLinScpSurfaces`
now owns candidate filtering on export, Key/Session labels, original-index action IDs,
checked selections, selected-key indication, plaintext-warning presentation, password
field visibility and import-confirm visibility. Apple supplies nonsecret candidate
projections plus the current ephemeral draft. Import/export execution and existing
session/generation/candidate-identity admission are unchanged. No Swift fallback remains.

Three new behavior tests exercise pre-read import state, sparse candidate identities,
export-kind exclusion, explicit plaintext opt-in, warning persistence and password-field
projection. All 30 shared navigation/screen tests pass (JVM 11, `-Werror`); all 868
Python tests pass with no skips. Boundary/diff checks pass. Apple generated APIs,
compilation and rendered form interaction still require CI; this is not retirement of
the remaining Swift editors, hardware/session coordinator or native operation handlers.

### Throwing persistence query ABI correction

Apple CI rejected the nonthrowing Swift witnesses for the Kotlin `@Throws` Boolean
queries. The port now returns `PersistenceFlag`, an object-valued Boolean result,
so Swift implements throwing object-returning requirements rather than the
unsupported primitive-Boolean/NSError witness combination. All common consumers,
native implementations, and test stores use the same contract; no fallback port
was introduced. Query errors still throw and initialization remains fail-closed.

Validation: all 174 shared-domain JVM tests passed with JVM 11 and `-Werror`,
including query-error/no-write coverage; all 868 Python checks passed. Boundary
and whitespace checks passed. Apple tests now cover object query results and
filesystem query failures, but Xcode compilation/tests cannot run in this Linux
workspace and remain required CI evidence.

### Apple native verification follow-up (run 46332528588)

For base commit `b47a003a740e963a838118fb3468e5c47f1fe3d5`, the iOS workflow
successfully built the presentation XCFramework and unsigned Release device app.
This supplies native compilation evidence for the object-valued persistence query
bridge. The run then failed compiling shared-domain simulator tests: the bookmark
test's expression body inferred `Throwable` from its final `assertFails` through
`memScoped` and `try/finally`, whereas native test functions must return `Unit`.

The test now explicitly declares `Unit`; assertions and secret-buffer cleanup are
unchanged. All 11 automatic-backup source checks and the architecture/diff checks
pass locally. This source regression guard does not replace native compilation.
Simulator execution, Swift app tests and IPA packaging remain unverified because
those steps failed or were skipped in that run; rerun Apple CI with this correction.

### Kotlin-only Apple validation gate

`.github/workflows/kotlin-native-ios-validation.yml` provides a separate gate for
shared Kotlin changes. It runs shared-domain and presentation JVM tests, compiles
the Kotlin presentation XCFramework for device and simulator, then executes
shared-domain Kotlin/Native tests on an ARM64 iOS simulator. It does not invoke
Swift compilation, generate an Xcode app project, build the native app, or package
an IPA. Apple SDK and simulator utilities are still required for Kotlin/Native.

The gate runs on relevant pull requests and supports manual dispatch. It records
the tested commit, compiler/test logs and Gradle test reports, including on failure.
The existing app packaging workflow is separate and is not a dependency of this
gate. Four workflow wiring/shell-syntax tests and shared boundary checks passed
locally; this is not evidence that the new remote Kotlin/Native run has passed.

Update (2026-11-20): this gate was deleted. Its green runs proved the shared Kotlin
compiled and its JVM tests passed; they said nothing about the iOS build, which kept
failing, and the lane consumed macOS runners from a constrained allocation. The four
`desktopTest` tasks (the one task no other workflow ran was `:shared-domain:desktopTest`)
now run in `compose-desktop-validation.yml`, which is dispatch-only (ubuntu-24.04,
windows-2022 and macos-15 — the macOS leg still spends a macos-15 runner, but no pull request
waits on it); the XCFramework Release link and `:shared-domain:iosSimulatorArm64Test` are also
run by `ios.yml` and remain there. The `compileIosMainKotlinMetadata` tasks were not
carried over. See the dated entry at the end of this document.

### Common controller: live form-change routing

`PortableVaultController` now owns dialog navigation and the live form-edit routing
policy in common Kotlin. The Apple host delegates edit admission, busy hardware
seed-copy rejection, automatic-backup mode credential invalidation and LinSCP
selection parsing to it. The duplicated Swift screen allowlist, mode-change
condition and comma-separated selection parsing are deleted. Selection indices
retain signed 64-bit range; invalid values are ignored and duplicates collapse.
No form credentials are retained by the controller or returned in effect plans.

This is a bounded controller extraction, not a completed common application
controller: draft ownership, submit handlers, loading/error orchestration,
session admission and native request identity handling still need moving. JVM
hosts do not yet use this controller. Native security checks remain in place.
Three new Kotlin behavior tests exercise rejected edits, credential invalidation,
empty selection and wide indices. All 33 portable presentation tests pass with
JVM 11 and `-Werror`. No Swift build was run.

### Common controller: draft ownership and lifecycle

`PortableVaultController` now owns the form draft map. Incoming maps and outgoing
snapshots are copied, accepted text edits are applied in Kotlin, and selection
changes remain separate from text drafts. Open-with-reset, explicit keep-draft
transitions and dismissal clear/preserve the common state directly. Backup-mode
changes release password/confirmation references centrally without dropping public
configuration. The Apple host no longer stores its own draft dictionary; its
computed property forwards native operation inputs and snapshots to the controller.
Remaining native submit code still initializes/consumes values through that property
and must move with submit orchestration. No parallel draft store was retained.

Credentials can occur in draft snapshots: they must not be logged or retained by
renderers. Reference clearing is not physical wiping of immutable Kotlin/Swift
strings. Native buffer cancellation/cleanup remains unchanged. All 36 portable
Kotlin behavior tests passed (JVM 11, `-Werror`); all 874 Python tests passed, as did
boundary and whitespace checks. No Swift compilation was run; Kotlin/Native
execution for this change remains pending the dedicated validation gate.

### Common controller: auto-lock submit flow

The live auto-lock submit flow now uses `PortableVaultController` for complete
form validation, operation request creation, busy/error presentation, duplicate
submit blocking, port-outcome interpretation and success draft/navigation cleanup.
The Apple handler only executes the settings write and maps its result; its delay
parsing, background-policy validation, error wording and success decisions are
removed. Existing platform write admission and atomic settings publication remain.

Requests are identity-bound to a single submission and session generation. Closing,
opening another form or replacing the draft invalidates pending presentation
results. Wrong-session/locked completions cannot close or overwrite a newer form.
This does not revoke an already executing write: capability implementations must
still enforce session admission. The current write remains synchronous, while the
common request/result API and busy projection also support delayed execution.

Four new Kotlin tests cover malformed/missing/negative/overflow delays, Int32
bounds, explicit/default lock policy, duplicate submission, blocked busy edits,
failure/retry, invalid/unknown port outcomes, success cleanup and stale results.
All 40 portable presentation tests pass (JVM 11, `-Werror`), all 876 Python checks
pass, and boundary/whitespace checks pass. No Swift build was run. Native Kotlin
execution of these changes remains pending. Other submit flows and Android/desktop
adoption are still outstanding; this is not full shared-controller completion.

### Common controller: quick-unlock enrollment submit

Quick-unlock enrollment now delegates admission, busy/error projection, duplicate
submission prevention, credential handoff, result interpretation and success
cleanup to common Kotlin. The native caller executes enrollment and reports the
existing user-safe service error, without reading credentials from the draft or
choosing success/failure wording. Kotlin and host lifecycle checks both remain;
credential verification and Keychain mutation are still executed by the service.

A single-use request takes ownership of the password reference and removes it from
the form draft before publishing busy state. Taking the password clears that
request reference; close/open/draft replacement and accepted completions discard
unconsumed credentials. Failed enrollment requires password re-entry rather than
retaining the prior credential for retries. No physical immutable-string wiping
is claimed. Late/duplicate completions cannot modify newer forms or sessions.

Four new Kotlin tests cover handoff/redaction, busy and cross-flow rejection,
retry/success, missing versus empty credentials, stale/cancelled requests and
reference release. All 44 portable presentation behavior tests pass (JVM 11,
`-Werror`), all 877 Python checks pass, as do boundary and whitespace checks.
No Swift compilation was run; Kotlin/Native execution remains pending. Other
submits, service ownership and Android/desktop adoption are not claimed complete.

### Common controller: tag-edit submission

Tag-edit submission now uses the common controller for missing/stale selection
admission, comma/Unicode-newline parsing, busy/error projection, duplicate-submit
blocking, port-result interpretation and success cleanup. The native host supplies
the current selection-match snapshot, executes the synchronous tag write, and
reports its user-safe service error. Domain normalization/count/length validation
still runs in the write service; the presentation layer does not duplicate it.
The previous native parsing, form validation and success/failure decisions are
deleted. Empty drafts explicitly clear tags; missing drafts cannot submit.

Requests carry the selected index and parsed values. The current native adapter
checks the opened entry snapshot immediately before request creation and executes
on the same thread; any future asynchronous executor must recheck stable identity
and session before mutation, not rely on the earlier Boolean admission snapshot.
As with other flows, stale completion rejection protects presentation state rather
than revoking a write that has already executed.

Four new Kotlin tests cover Unicode delimiters, whitespace/duplicate preservation,
empty versus absent tags, invalid selections, busy/cross-flow rejection, safe errors,
retry/success cleanup and stale lifecycle/session results. All 48 portable Kotlin
behavior tests pass (JVM 11, `-Werror`); all 878 Python checks, shared boundary checks
and whitespace checks pass. No Swift compilation ran; Kotlin/Native execution and
Android/desktop adoption of this controller remain outstanding.

### Common controller: delete confirmation submission

Deletion now uses common Kotlin admission, request creation, duplicate-submit
blocking, busy/error projection, safe-error fallback and success cleanup. The
native host supplies a current entry-snapshot match and executes removal; the
previous native outcome messages and confirmation policy are removed. Missing
selection creates no request; changed selection requests dismissal after native
cleanup, without publishing a fabricated entry. A missing opened snapshot now
fails closed rather than bypassing identity checking.

The selected-index request is not mutation authority. This adapter checks identity
and executes synchronously on the presentation thread. A delayed executor must
recheck stable identity and session at execution time. Stale completion rejection
protects newer presentation state, not a previously executed write.

Three new Kotlin tests cover missing/stale/unauthorized admission, cleanup ordering,
busy and cross-flow rejection, safe/fallback failures, retry, success cleanup and
late results after navigation/draft/session changes. All 51 portable Kotlin tests
pass (JVM 11, `-Werror`); all 879 Python checks pass, as do shared boundaries and
whitespace checks. No Swift build ran. Kotlin/Native verification, remaining flows
and JVM-host adoption are still outstanding.

### Common controller: artwork selection submission

Artwork submission now uses Kotlin for admission, catalog membership validation,
busy/error projection, duplicate-submit prevention, safe-error fallback and success
cleanup. Empty selection remains a reset; missing selection retains the prior
empty/reset behavior. Stale/missing entry identity requests picker dismissal before
any mutation. The host forwards catalog and entry-match snapshots and executes the
synchronous write; its duplicated draft parsing and outcome decisions are deleted.
Domain catalog validation remains in the capability as a defense-in-depth check.

The shared picker now consumes busy/error state from the portable frame: selection
and search are disabled during writes, with a saving indicator and failure text.
Dismissal remains available, invalidating late presentation results. Native identity
and session checks must still guard writes, especially if execution becomes delayed.
No platform fallback or parallel artwork controller was added.

Four new Kotlin behavior tests cover catalog/reset admission, changed selection,
loading/blocked edits, failures/retry, success cleanup and late lifecycle/session
results. All 55 portable Kotlin tests pass (JVM 11, `-Werror`); all 880 Python checks,
shared boundary checks and whitespace checks pass. The portable controller was
compiled locally; Compose and Kotlin/Native compilation of the rendering changes
remain remote verification gates. No Swift compilation ran. Remaining flows and
Android/desktop controller adoption are still outstanding.

### Common controller: encrypted export and unified pending request lifecycle

Encrypted backup export now uses common Kotlin for password/confirmation validation,
one-use password handoff, busy/error projection, duplicate-submit rejection and
result admission. Password and confirmation references leave the draft before
execution. A failure requires re-entry. The native caller generates ciphertext
and only offers the result to the export capability after common completion is
accepted. Dismissed, locked, wrong-session and replaced-form results cannot open
a save/share flow. Generation success is not described as user save success.
Full saved-vault copies remain a separate operation and are unchanged.

All migrated submit flows now share one typed pending-request slot and one
identity/session/surface completion gate. Cancellation centrally discards any
unconsumed credential. Superseded per-flow pending slots and repeated completion
admission blocks are deleted, not retained as a compatibility path. Native
capability admission remains required; presentation cancellation does not revoke
an operation already executing.

Four new Kotlin tests cover validation, secret handoff/redaction, failure/retry,
success cleanup, cancellation/stale file handoff and foreign-controller result
rejection without disturbing the active request. All 59 portable Kotlin behavior
tests pass (JVM 11, `-Werror`); all 881 Python checks pass. Shared boundary and
whitespace checks pass. No Swift build ran. Kotlin/Native compilation/execution,
remaining submit flows and Android/desktop adoption remain outstanding.

### Kotlin/Native backup failure diagnostics follow-up

Run 46343404176 (Kotlin-only validation) and run 46343466152 still report the same
three runtime failures among 167 native tests: two bookmark/location tests and
one coordinated backup test. They are not fixed or skipped by this branch.
Downloading the completed logs and JUnit artifacts was blocked by the workspace's
network restrictions, so no assertion-specific production change is justified yet.

Shared-domain now configures FULL failed-test exception output on AbstractTestTask,
which includes Kotlin/Native simulator tasks rather than just JVM Test tasks.
Captured stdout/stderr stays disabled. The failing native assertions now have
stage labels so the next console log identifies URL round-trip versus bookmark
resolution, and coordinated write/readback/admission/prune checks. Assertions and
cleanup behavior are unchanged. Eight diagnostic regression checks and shared
boundaries/whitespace checks pass locally. Native runtime evidence remains needed:
attach the failing TEST-*.xml reports or rerun Kotlin-only validation with these
logging changes; no Swift compilation is needed for that investigation.

### Remaining-submit follow-up: preferences and confirmed file imports

Common Kotlin now owns submission for card-display settings, search fields,
preferences import/export and the token-usage notice. Card changes are validated
as a complete partial update and filtered to the fixed setting schema before
request creation. Search normalization, nonempty selection, notice opt-in,
import-data admission, outcome wording, display-refresh/import-clear/export-offer
instructions and completion cleanup are shared decisions. The host executes the
settings/interchange capabilities, then applies accepted completion effects.
Preferences export is offered only after current request/session admission; it
is not reported as user-save success. Domain/persistence validators remain active.
The notice now accepts its don't-show-again edit in the common change router.

Confirmed FairEmail, Thunderbird and browser-password imports also use common
requests/results. The separate direct browser-import action now delegates to the
same path rather than bypassing shared submission. Common Kotlin owns mode
selection, missing-data rejection, merge summary/plural wording, safe-error
fallbacks and cleanup. FairEmail passwords use a redacted one-use handoff; failure
releases the password and clears the preview count so the form permits re-entry.
Source bytes and actual import/mutation stay in the synchronous native capability;
a delayed executor must bind its own input snapshot and revalidate session before
mutation. Rejecting a late completion cannot undo an executed import.

Shared dialogs consume busy/error state for these flows. Old native submit
validation, summary wording and navigation decisions are deleted, not retained as
fallbacks. Nine preference and six file-import behavior tests cover complete
admission/failure/retry/success/cancellation paths, foreign/late results, filtered
settings, Unicode-independent choice identifiers, and secret disposal. All 74
portable presentation Kotlin tests pass (JVM 11, `-Werror`); all 884 Python checks
pass, plus boundary and whitespace checks. No Swift compilation was run. Compose
and Kotlin/Native compilation of these changes remain remote verification gates.

Step 1 is still incomplete: general/password/email editors, PIN/counter changes,
rekey, restore/migration, URI/QR orchestration, remaining exports/LinSCP, automatic
backups and hardware submits still require common ownership. File previews and
automatic unencrypted-import paths also remain outside the migrated confirmed
submit paths. Android/desktop adoption is a separate unfinished requirement.

### Remaining-submit follow-up: PIN and HOTP counter edits

Both OTP-parameter submits now use common Kotlin for entry-kind/selection/session
admission, numeric/length validation, request creation, busy/error state, duplicate
blocking, safe-error fallback and success cleanup. PIN values use a redacted
one-use handoff and leave the draft at admission; a failed submit requires an
explicit new field value. Empty PIN remains an explicit clear operation at the
controller/codec boundary. Shared counter form admission rejects the reserved
Long.MAX_VALUE sentinel and preserves exact integers above the floating-point
safe range. Entry identifiers now travel as Long rather than narrowing to Int32
or fabricating zero when no entry is selected.

The native handler no longer rebuilds a whole OTP entry from its visible fields.
`EntryMutationCodec.setPin/setCounter` patch the complete validated record, keeping
original secret material, metadata, custom artwork, visibility, opaque fields and
exact integer values unchanged. The host only converts the selected record,
executes the patch and persists the candidate. Missing opened identity snapshots
fail closed. As with other migrated flows, capabilities still need session and
identity checks at mutation time if execution becomes asynchronous.

Five new controller tests cover wrong-kind/session/selection rejection, Int64
bounds, missing/empty PIN distinctions, one-use secret release, retry and stale
results. Two common-domain tests verify exact field preservation and invalid-input
refusal. All 79 portable presentation tests and all 176 shared-domain tests pass
locally (JVM 11, `-Werror`); all 885 Python checks pass. Boundary/whitespace checks
pass. No Swift compilation ran; Compose/Kotlin Native verification and the rest
of step 1 remain outstanding.

### Remaining-submit follow-up: password creation and editing

Password create/edit submission now uses the common controller for session and
selection admission, create validation, whitelisted field requests, tag parsing,
busy/error state, duplicate blocking, completion and cleanup. The create form
projection is common Kotlin. The superseded Swift create projection and separate
create/edit submit handlers have been deleted; the unified native capability
converts records through the existing common password codec and persists them.

Password and foreign-column draft values leave the controller at admission and
are handed off once through a redacted request. Rejected submissions, cancellation
and stale completion release controller-held credentials. Blank edit passwords
retain the existing secret through the common codec; archive and foreign-column
editing remain supported. The native capability checks the opened record and
session before synchronous execution; asynchronous execution would require these
checks at mutation time as well.

Six new controller tests cover validation, foreign fields, exact Long indices,
blank-password edits, admission, retry, lifecycle invalidation and stale results.
All 85 portable Kotlin tests pass (JVM 11, `-Werror`), and all 886 Python checks
pass. Boundary and whitespace checks pass. The 176 shared-domain tests passed in
the preceding OTP follow-up; no domain code changed in this password follow-up.
No Swift build ran. Compose and Kotlin/Native compilation remain unverified.
Step 1 is still incomplete: general/email editors, rekey, restore/migration,
URI/QR orchestration, remaining exports/LinSCP, automatic backups and hardware
submits still need common ownership, as do the previously noted import paths.

### Remaining-submit follow-up: email password/token editing

Email password/token editing now uses common Kotlin for the form projection,
current-entry/session/reveal admission, credential length and identity-position
validation, one-use typed requests, duplicate blocking, busy/error state, results
and cleanup. The old Swift projection and submit implementation were deleted.
The native capability checks the opened record, obtains its actual identity count,
converts the request to the existing codec input and persists the common codec's
complete-record result. No credentials are preloaded; blank fields still retain
stored credentials. Existing accounts with up to 128 identities remain editable,
matching the domain password codec rather than the settings editor's lower limit.

Incoming and outgoing credentials leave the common draft even on admission
failure. Request handoff, cancellation and completion release retained snapshots;
immutable string contents cannot be physically wiped. Shared credential fields
and Save are disabled while submitting. As elsewhere, asynchronous capabilities
would need identity/session revalidation at mutation time.

Five new portable tests cover admission and secret release, exact Long indices,
identity/credential bounds, blank retention requests, one-use handoff, duplicate
blocking, retries, cancellation and stale results. All 90 portable Kotlin tests
pass (JVM 11, `-Werror`); all 886 Python checks, architecture boundaries and
whitespace checks pass. No Swift build ran; Compose/Kotlin Native compilation is
still unverified. Step 1 remains incomplete, including general/email full and
settings editors, rekey, restore/migration, remaining import/export orchestration,
automatic backups and hardware submits.

### Native backup failure evidence follow-up

The supplied simulator stack traces identify two bookmark-test failures as path
alias comparisons: Foundation resolves `/var/...` bookmarks to `/private/var/...`.
The tests now compare non-null symlink-resolved paths, still rejecting unrelated
fallback destinations. Production bookmark resolution continues returning the
original resolved NSURL so provider grants are not discarded.

The coordinated-write failure is not yet diagnosed or fixed. Its native test now
retains the common executor failure enum and fixed operation-stage labels, plus
coordination/accessor status, before the Boolean facade hides those distinctions.
The native coordinator is internal (not public) for test access. The test also
keeps facade write coverage, revoked-admission checks and a retention-count check.
No raw provider errors, paths or ciphertext are added to its diagnostic message.
All 886 Python checks, boundary checks and whitespace checks pass locally. These
changes require another Kotlin-only Apple simulator run; Linux/JVM checks cannot
establish that the bookmark assertions pass or diagnose the coordinated failure.
No Swift build was run.

### Remaining-submit follow-up: comprehensive email field editor

The full email field editor now delegates form projection, field-position
validation, metadata/field merging, linked protocol/encryption flags, typed
one-use requests, busy/error state, completion and cleanup to common Kotlin.
The old Swift submit implementation and field-update adapter have been deleted.
The remaining host code obtains the current complete record, verifies opened
identity/session/reveal state, converts DTOs, calls the existing common domain
codec and persists its candidate. Tag splitting is common as well. Domain JSON,
field-kind and total material validation remains in EmailEntryCodec, not Swift.

All account/identity draft values are released on admission (including rejection),
because arbitrary imported fields can contain private data. Request handoff,
cancellation and completion release request snapshots. These are reference
releases, not physical wiping of immutable strings. Untouched typed fields,
opaque extensions and existing multi-identity accounts are retained. Shared
controls and Save are disabled while busy. The capability remains synchronous;
future asynchronous writes must recheck identity/session at mutation time.

Six new controller tests cover merging/linkage, opaque fields and exact numeric
text, noncanonical/out-of-range field indices, request consumption, shared form
projection, admission, retries and stale/cancelled completions. All 96 portable
Kotlin tests pass (JVM 11, -Werror), all 886 Python checks pass, and architecture
boundary/whitespace checks pass. No Swift build ran. Compose/Kotlin Native
compilation of these changes is not verified by those local checks.

Step 1 remains incomplete: general/manual email creation/editing, email settings,
rekey, restore/migration, remaining import/export orchestration, automatic backup
configuration and hardware workflows still require common submit ownership.

### Remaining-submit follow-up: email connection and identity settings

Email settings now use common Kotlin for form projection, opened-entry/session/
reveal admission, typed field merging, numeric/connection/sender validation,
primary reassignment and removal admission, bounded SMTP additions, one-use
requests, duplicate blocking, error/results and cleanup. The old Swift form
projection and settings submit implementation were deleted. Native code converts
DTOs, supplies UUID entropy and persists the common domain codec's candidate;
the domain independently verifies complete-record and identity integrity.

Existing accounts up to the codec's 128-identity bound remain editable without
additions; additions retain the 16-surviving-identity bound. Malformed numeric
values and indexed fields are refused rather than silently defaulted or clamped.
Added passwords leave the draft on admission, including refusal. Requests release
retained values on consumption, cancellation and completion. Reducing the staged
addition count removes discarded identity fields/passwords so a retry cannot
carry stale additions. Immutable strings cannot be physically wiped. Shared
fields and actions are disabled while busy; dismiss remains available. Future
asynchronous persistence needs session/identity revalidation at mutation time.

Six new controller tests cover typed merging, single-use credentials, primary/
removal rules, invalid connections/numbers/positions, admission, existing large
accounts, retry/discard cleanup and stale completion. All 102 portable Kotlin
tests pass (JVM 11, -Werror), all 886 Python checks pass, and boundary/whitespace
checks pass. No Swift build ran. Compose/Kotlin Native compilation is still
unverified. General/manual email creation/editing, rekey, restore/migration,
remaining import/export orchestration, automatic backup configuration and
hardware workflows remain outside completed step-1 submit ownership.

### Remaining-submit follow-up: manual email account creation/editing

The manual email account form and submit lifecycle now use common Kotlin for
projection, ports/authentication/protocol/encryption/input-bound admission,
whitelisted one-use requests, tag parsing, busy/error state, results and cleanup.
The old Swift projection, encryption-label helper and submit implementation have
been deleted. Edit admission requires a revealed entry matching both the opened
complete-record snapshot and session generation; a missing snapshot no longer
allows mutation. The synchronous native capability converts and persists records
through the existing common email/draft/metadata codecs and resolves artwork.

Incoming/outgoing draft passwords are released on admission, including failure.
Requests release credential references on handoff/cancellation/completion; this
cannot physically wipe immutable strings. Blank edit passwords continue to retain
stored credentials via the common manual-account codec. Metadata preservation,
secondary identities and opaque account data continue through the existing common
assembly path. Shared fields/actions and Save are disabled while busy, while
Cancel remains available. As elsewhere, asynchronous persistence would require
identity/session revalidation at mutation time.

Six new portable tests cover shared projection/defaults, create/edit admission,
exact Long indices, input validation, single-use fields, retry and stale/cancelled
results. All 108 portable Kotlin tests and 176 shared-domain JVM tests pass with
JVM 11/-Werror; all 887 Python checks, architecture boundaries and whitespace
checks pass. No Swift build ran. Compose/Kotlin Native compilation remains
unverified. Step 1 remains incomplete: the general OTP/note/SSH editor, rekey,
restore/migration, remaining import/export orchestration, automatic backups and
hardware workflows still need common submit ownership.

### Remaining-submit follow-up: general OTP/note/SSH editor

The general editor now uses common Kotlin for opened-entry/session/reveal
admission, supported-kind and OTP-only transition rules, re-enter-secret
requirements, whitelisted one-use requests, tag parsing, duplicate blocking,
error/completion results and cleanup. The superseded Swift save implementation
was deleted. Invalid edit indices or missing opened snapshots fail closed rather
than being treated as creation. Save is disabled while the request is pending.

EntryDraftCodec.submit independently validates transitions and owns blank secret,
PIN, hidden-label, SSH private-key/password preservation and explicit clears.
It uses the existing common builder and metadata-preservation codec to retain
opaque extensions, exact usage counters, concealment and custom artwork. Native
code performs artwork lookup/model conversion and persistence, not secret merge
or type-change decisions. The existing native editor form/QR projection remains
outside this submit change; common screen/projection ownership is still unfinished.

Five new portable tests cover admission, exact Long indices, transition refusal,
one-use secret release, duplicate submission, retry/cancellation and stale
results. Three domain tests cover note/MOTP/SSH blank preservation, explicit
clears, rejected transitions, exact HOTP counters and opaque/usage metadata.
All 113 portable Kotlin tests and 179 shared-domain JVM tests pass (JVM 11,
-Werror); all 888 Python checks and architecture boundary/whitespace checks pass.
No Swift build ran. Compose/Kotlin Native compilation remains unverified. Step 1
still requires rekey, restore/migration, remaining import/export orchestration,
automatic backups and hardware submit ownership. Synchronous capabilities must
add mutation-time session/identity checks if made asynchronous in future.

### Remaining-submit follow-up: vault password change/rekey submission

Rekey submission now uses common Kotlin for session admission, password validation,
one-use credential requests, busy/error state, duplicate blocking, authority-aware
results and cleanup. The direct native capability uses the same common validation
instead of a second Swift length/confirmation policy. Recovery wording is common.
The old direct draft-to-store submit branch was deleted. Native storage execution,
key publication and biometric keychain execution remain capabilities; the existing
fail-closed storage path still locks on ambiguous I/O/recovery-required results.

Unlike ordinary completion, a successful rekey must have consumed its credential
handoff, advanced exactly one session generation and remain authorized. Ambiguous
persistence requires the expected generation transition and revoked authorization;
it closes with recovery instructions, never a claim that the old password remains
valid or an ordinary retry prompt. Ordinary failures may retry only in the original
session. Common completion requests remembered-backup invalidation on success and
preserves capability-provided safe quick-unlock warnings in the success message.

The native generation subscriber now asks the common controller whether this is
the expected transition during synchronous rekey execution. It still clears the
frame and revokes hardware/backup capabilities, but does not discard that one
completion token. Other generation changes/background/dismissal keep normal
teardown. This is explicitly not an asynchronous rekey lease: moving execution off
the presentation thread would require a separately reviewed mutation/authority
handoff and cancellation contract. Clearing releases immutable-string references,
not their physical contents. Recovery guidance remains in the native store's
message after the lock transition.

Six new portable tests cover validation boundaries, redaction/single-use release,
execution gating, exact-generation success, ambiguous failure, ordinary retries
and cancelled/stale results. All 119 portable Kotlin tests pass (JVM 11, -Werror);
all 888 Python checks, architecture boundaries and whitespace checks pass. No
Swift build ran; native rekey/Combine callback integration and Compose/Kotlin
Native compilation remain unverified. The preceding domain run passed 179 JVM
tests; this follow-up did not change domain storage code. Step 1 still includes
restore/migration, remaining import/export orchestration, automatic backups and
hardware submits, with broader screen/projection and platform adoption unfinished.

### Remaining-submit follow-up: unlocked-vault backup preview and restore

The unlocked-vault encrypted/full-backup restore flow now uses common Kotlin for
format/encoding and password admission, preview/confirm requests, busy/error state,
duplicate blocking, merge/replace validation, result summaries and cleanup effects.
Preview credentials leave the draft on admission and use a one-use redacted
handoff. Confirmation has no credential handoff: the unused native compatibility
password argument was removed, together with its callers. The native capability
still requires its exact source/format/variant-bound decoded preview ticket and
uses the existing common RestoreWorkflow/merge/persistence decisions.

Changing decode inputs invalidates the shared preview count and requests native
preview cancellation. Confirmation requires both the common count and a native
source-matched preview; the final native ticket confirmation still checks format,
variant, authority and single-use ownership. Failed installs clear the count and
consume the preview while retaining the selected file for explicit re-preview.
Only successful, current completion requests file clearing and closes the form.
Late results cannot close or overwrite a newer form/session. Shared restore errors
now show the common safe message rather than only a generic failure label.

Six new portable tests cover format/encoding/password bounds, one-use handoff,
preview invalidation, native-ticket admission, merge/replace summaries, failed
install/re-preview and cancelled/stale preview/install results. All 125 portable
Kotlin tests pass (JVM 11, -Werror), all 888 Python checks pass, and architecture
boundaries/whitespace checks pass. No Swift build ran. Compose/Kotlin Native and
native integration verification remain outstanding. First-run restore, migration,
remaining import/export orchestration, automatic backups and hardware submits
are not completed by this unlocked-vault restore follow-up. Capabilities remain
synchronous; asynchronous execution needs mutation-time session/source admission.

### Native coordination evidence: accessor not reached

The next supplied Kotlin simulator run completed 169 tests with one failure. Both
bookmark tests passed. The remaining coordinated-write assertion reports
`coordinated=false, accessorCalled=false, stage=accessor-not-called, failure=null`.
This excludes reaching the test's managed-directory executor, but does not yet
distinguish Foundation refusal from rejection of the accessor URL inside the
native adapter. It is not evidence of a write/readback/fsync failure.

The native coordinator now retains only fixed diagnostic stage labels, callback
count, classified NSError domain (Cocoa/POSIX/other) and numeric code. The test
includes these fields without dumping URL paths, NSError descriptions or userInfo.
The adapter also refuses missing/duplicate accessors directly, in addition to the
common coordinator's existing guards. No uncoordinated fallback, retry or reduced
protection was introduced. The production failure remains undiagnosed; the next
Apple simulator run must supply nativeStage/errorDomain/errorCode. All 888 Python
checks, architecture boundaries and whitespace checks pass locally. No Swift
build or native simulator execution ran in this Linux workspace.

### Remaining-submit follow-up: first-run restore

First-run restore now uses a toolkit-free common controller for selected-format
and password validation, one-use typed credentials, duplicate blocking, synchronous
capability orchestration, completion and cleanup. The iOS composition binds to
that controller instead of implementing its own submit/error decisions. The two
native restore callback methods were deleted; one typed port rechecks the active
owner, foreground state, selected file and generation before mutation. Dismissal
and backgrounding close the presentation and release the selected file.

The direct store capability uses the same common input validation. Existing common
RestoreWorkflow, decode/merge policy, exclusive creation and authentication still
own the storage operation. Success requires both creation and unlocked adoption
with the expected two authority transitions (begin-unlock, then key adoption).
Ordinary failures permit explicit retries only against current capability state.
If creation leaves an existing/pending vault or adoption fails after writing, the
store marks that location initialized and common completion closes with recovery
instructions rather than offering another first-run creation. Common completion
text is preserved on the native store when dismissing, including recovery guidance.

Nine portable tests cover format/password bounds, no-execution admission refusal,
one-use redaction, duplicates, success authority, uncertain creation, explicit
retry, stale/cancelled results, exception sanitization and unavailable post-execution
state. All 134 portable Kotlin tests pass (JVM 11, -Werror), all 889 Python checks
pass, and architecture boundary/whitespace checks pass. No Swift build ran. Compose/
Kotlin Native compilation and native first-run integration remain unverified.
The handoff is explicitly synchronous; moving it off-thread requires a separate
review of mutation authority, source identity and cancellation. Immutable-string
cleanup releases references, not physical contents.

Step 1 remains incomplete: migration and multi-code collection, remaining URI/QR/
file-import and interchange/export orchestration, automatic-backup configuration
and hardware workflows remain. Android/desktop adoption and broader screen/
navigation ownership are also unfinished. The native coordinated-backup failure
still needs the previously added Foundation stage/error-code evidence; it is not
fixed or reclassified by this first-run restore work.

### Email selection exports follow-up

FairEmail and Thunderbird export selection forms, initial selection, validation, pending
requests, errors, cancellation and result-delivery admission now live in the portable
controller. The selection snapshot binds to the opening persisted revision and session;
changed lists cannot silently export different accounts at reused indices. Native code
supplies eligible records and generates the existing formats, then hands bytes to the
export presenter only after common completion accepts the result. Superseded Swift
selection rendering and draft parsing were removed, without a fallback path.

Validation: 139 portable Kotlin tests passed (five new export lifecycle tests); 890 Python
checks completed successfully (three skipped), shared boundary checks and diff whitespace checks passed.
These are JVM/source checks, not Apple integration evidence; no Swift/Xcode build was run.
Migration/multi-code import, remaining import/interchange including LinSCP, automatic
backup and hardware workflow ownership remain unfinished parts of step 1.

### LinSCP export submission follow-up

LinSCP export now uses a common operation-scoped candidate/revision snapshot, raw selection
admission, password validation, one-use redacted password request, pending state, failure/retry
and cancellation/result admission. Switching plain/encrypted mode releases hidden password
drafts. The Compose selection callback now updates common state rather than a Swift selection
set; malformed selections are rejected instead of silently compacted. Native code retains
record lookup and the existing codec capability, rechecks revision/session/eligibility before
execution, and delivers bytes only after accepted common completion. The prior Swift export
validation and direct ungated file handoff were deleted, without a compatibility path.

Validation: 145 portable Kotlin tests passed, including six LinSCP export lifecycle tests;
890 Python checks completed successfully (two skipped); shared boundary and diff checks passed.
No Swift/Xcode builds were run. These are not Apple integration results. LinSCP import/read/key
orchestration remains native and unfinished, as do migration/multi-code imports, remaining
URI/QR/file orchestration, automatic backups and hardware workflow adoption.

### LinSCP read/import submission follow-up

Common Kotlin now owns LinSCP read/import admission, password/key-size validation, one-use
redacted read credentials, decoded-candidate projection and selection, busy/error/retry state,
and cancellation/completion admission. Password or selected-key changes invalidate the decoded
selection; a reread starts with no selection. Empty, malformed, duplicate, out-of-range and
candidate-count-mismatched selections fail closed. The native host retains file/key buffers,
codec calls (including format detection and binary master-key adaptation), record lookup and
persistence capabilities, and publishes candidates/results only after common acceptance.
Successful import clears native source/key/candidate buffers explicitly before dismissal;
background/dismissal cleanup remains in force. Superseded Swift epoch/selection storage,
read/import form validation and native summary construction were removed. The obsolete
selection-to-native effect fields were deleted rather than retained as compatibility APIs.

Validation: 152 portable Kotlin tests passed, including seven new read/import lifecycle tests;
891 Python checks completed successfully (three skipped); shared boundary and whitespace checks
passed. No Swift/Xcode builds were run; JVM/source checks are not native integration evidence.
This does not complete step 1: migration/multi-code collection, URI/QR/file orchestration,
automatic backups, hardware workflows, and broader all-platform adoption remain unfinished.

### Link/camera/QR-image payload submission follow-up

A toolkit-free common payload controller now sequences pasted links, camera scans and QR-image
imports through one synchronous capability port. It owns private image/retry payload references,
one-use redacted request handoff, duplicate-issuer consent/retry, busy/error presentation,
migration progress versus ready-to-confirm decisions, fresh-authority confirmation and terminal
publication/dismissal. Native capability calls recheck foreground/unlocked/generation admission
immediately before parsing/mutation. Incomplete migration parts never reach confirmation;
failed confirmation cancels its stored ticket. Cancellation and stale results cannot publish
success or initiate a late migration confirmation. Camera progress now opens the common import
surface, keeping the existing dismissal/background collection cleanup reachable.

Deleted the duplicated Swift pasted/camera/image outcome trees and native private image/retry
state. Swift now maps capability outcomes and publishes only accepted common completion effects.
The existing shared domain migration collector is still reached through VaultStore; native
entry adaptation, pending migration storage, commit capability, and format parsing remain there.
This is not completion of migration collection's remaining native orchestration or file-picker
orchestration, nor of automatic backups/hardware/all-platform adoption.

Validation: 160 portable Kotlin tests passed (eight new payload lifecycle tests), 892 Python
checks completed successfully (two skipped), shared boundary and whitespace checks passed.
No Swift/Xcode builds were run. These are JVM/source checks, not native integration evidence.

### Migration collection and preview ownership follow-up

`MigrationImportWorkflow` now owns collection creation/status handling, ordered completion,
common preview preparation (including the existing blank-artwork behavior), the pending
entry document and its generation-bound one-use confirmation. Duplicate/foreign/malformed
codes preserve an incomplete batch; stale/locked/cancelled operations release it. Any rejected
confirmation, including a premature confirmation with no pending document, destroys retained
collection/preview material. Explicit preview identity checks use the shared ordered account
identity semantics; caller-supplied metadata is never persisted in place of the owned preview.

Deleted Swift's collector/status switch, pending migration entry list, confirmation ticket and
preview mutation loop. VaultStore is now an adapter for status/preview projection and the
existing atomic merge/commit capability. It still performs native record adaptation and the
persistence-side merge/stamping loop; this does not claim that remaining native mutation work
or all-platform adoption is complete. Automatic backups, hardware and remaining file-import
orchestration also remain unfinished parts of step 1.

Validation: all 157 shared-domain common JVM tests passed (seven new workflow tests); 893 Python
checks completed successfully (two skipped); shared-boundary and whitespace checks passed.
The common Kotlin sources/tests compiled with warnings treated as errors. The JVM run uses
kotlin-test's default asserter (the local JUnit shim's non-null message overload is incompatible
with kotlin-test-junit's nullable assertion messages). No Swift/Xcode builds were run and no
Apple integration result is implied. The earlier 160 portable presentation tests preceded
this domain-only follow-up.

### Apple coordination failure follow-up (reported native run: 172 tests, one failure)

The supplied Kotlin/Native simulator run reached `FOUNDATION_ERROR` with Cocoa code 512 and
zero accessor invocations. This rules out the backup executor/readback/prune code as the stage
of this failure; it does not identify the underlying Foundation cause. Changed the directory
access intent from `NSFileCoordinatorWritingForMerging` to ordinary writing options (`0uL`):
backup creation/pruning changes directory children and does not merge document versions.
Coordination remains mandatory with the provider-supplied URL and exactly-one-accessor checks;
no direct filesystem fallback or test skip was introduced.

Added path-free diagnostics for the standard underlying NSError's domain/category and numeric
code (never its description, paths, arbitrary userInfo, or bytes). Expanded the Apple regression
test to assert completed-stage/single-accessor success and added exception containment/reuse
and non-file URL rejection coverage. These native tests have NOT been run here: this workspace
is Linux and cannot execute Foundation/simulator tests. The intent change is a candidate fix,
not a verified resolution of error 512. Rerun `:shared-domain:iosSimulatorArm64Test` on the Apple
runner; if it still fails, the assertion now includes the underlying domain/code.

Local validation: 893 Python checks completed successfully (three skipped), shared boundary
checks and `git diff --check` passed. No Swift/Xcode builds were run. The AGP commonTest host-test
warning and compiler thread-count warning in the supplied log are not the failing assertion.

### Cocoa 512 resolved to the process context, 2026-12-05

The Kotlin/Native simulator run reported 364 tests, 2 failed — the same two
`AppleBackupCoordinatorTest` cases, with the same Cocoa 512 and zero accessor invocations. The
diagnostics added earlier are what identify it: the directory, its canonical form, and a file the test
had just created all return `calls=0/domain=COCOA/code=512`, while POSIX writes in that directory
succeed and the embedded test bundle identity passes. Permission, path and coordination-intent
hypotheses are therefore all rejected by the log.

`NSFileCoordinator` is served by the platform's coordination service, which answers a process it can
attribute to a container. Gradle runs that test binary as a bare `simctl spawn`ed executable, which is
not one — so the assertion could never be satisfied there, and this gate has been red since 2026-11-30
(the iOS build was red for the same span, hiding a Swift error behind it).

Split, not skipped: the coordinator's state machine is now scripted through `FileCoordination` and
tested anywhere; the single real-service test asserts whichever outcome occurs (coordinated → the whole
managed path; refused → fail closed, nothing written); and the required success proof moved to the
app-hosted XCTest `ios/App/Tests/SharedCoordinatedBackupTests.swift`, which runs in an app container.
Whether that XCTest passes is **not yet observed** — it needs an iOS build run.

### Reported Swift compile diagnostic: optional entry kind

Read the existing iOS build run 46363707748 check annotations (no build launched). The actual
compiler error omitted from the pasted command tail was `ComposeVaultHost.swift:2154:38:
value of optional type 'EntryKind?' must be unwrapped`. Fixed the general editor's capability
argument from `entry?.kind.rawValue` to `entry?.kind?.rawValue`. This preserves nil for the common
controller's existing missing-kind rejection, rather than coercing unknown kinds or force
unwrapping them. Added a source regression assertion. Local validation: 893 Python checks
completed successfully (three skipped), boundaries and whitespace checks passed. No Swift
compiler/Xcode build was run; native compilation still requires the Apple CI rerun.

### Step 1 follow-up: file arrival, previews and migration installation

Common `PortableFileArrivalController` now owns supported-format routing, file-source/session
admission, Thunderbird preview-count admission, existing plaintext FairEmail immediate-import
sequencing, safe failure routing and cleanup effects. Native adapters only inspect/decode the
selected bytes and execute the requested capability. Unknown formats are rejected rather than
treated as generic vault backups. A fresh source token identifies each selected file; removed
the old native byte-equality duplicate suppression (the root's picker/request admission still
rejects duplicate/stale callbacks). New selections dismiss/revoke previous operation state.

Common file-preview requests now own FairEmail/browser-password read admission, busy/error
state, one-use read handoff, count validation and confirmation readiness. FairEmail credentials
are retained privately by the common controller between accepted preview and one confirmation,
not in rendered drafts. Failed installation requires rereading these formats. Thunderbird can
retry a failed commit against its unchanged, already-previewed source. Password/mode edits,
source replacement, cancellation, missing data and stale authority invalidate readiness. Native
preview/import adapters recheck request source/generation/foreground state before execution.

`MigrationInstallPlanner` owns ordered account-identity deduplication against both the current
vault and earlier imported entries, stamping only newly accepted entries, all-or-nothing capacity
admission, candidate serialization, counts and first-added position. Swift's merge/stamping loop
was deleted. The native store decodes the common candidate and atomically persists it before
publication; it also rechecks generation and persisted revision immediately before committing.
Identical-account-only imports remain no-write successes, even when the vault is full.

Navigation cleanup now preserves buffers within the same import operation but cancels/releases
them when another operation replaces it, as well as on dismissal/background. No compatibility
or parser/storage fallback was introduced. This completes this follow-up's iOS file-arrival,
FairEmail/browser-preview and migration-candidate extraction, NOT the full application migration:
OS picker/bounded-read adapters, other platform workflow adoption, native persistence capabilities,
automatic backup and hardware/session cutovers remain. Restore/LinSCP/preferences already use
the earlier common submission paths; this change does not claim those native capabilities are
removed or that every platform has adopted the new arrival controller.

Validation on this revision:
- 172 portable presentation Kotlin JVM tests passed (12 new arrival/preview tests).
- 161 shared-domain common JVM tests passed (four new migration-installation tests).
- 895 Python checks completed successfully (three skipped), including two new live-routing guards.
- Common Kotlin compiled with `-Werror`; shared-boundary and whitespace checks passed.
- No Swift/Xcode builds or Apple simulator execution were run. Prior Apple coordination and
  integration fixes still need native verification; JVM/source checks are not that evidence.

### Automatic-backup settings and submission follow-up

The automatic-backup form is now projected entirely by common Kotlin from a service-state DTO.
It preserves foreground-only/full-vault-copy versus separate encrypted export explanations,
restored folder/timing/mode display, retention controls and forget-configuration controls.
Deleted the Swift automatic-backup row builder and enable-form parsing/credential-validation
branch. Common requests own timing/password validation, private one-use redacted credentials,
busy/error state, run/folder action admission and generation-bound completion. Copy mode drops
hidden separate passwords. Enable success requires actual credential handoff and an enabled
service; forget failure retains explicit guidance that configuration may resume on later unlock.
Disable remains allowed during worker activity so it can revoke detached work.

Native code still supplies the selected directory capability, checks foreground/session authority
before execution, configures the existing backup service and performs encrypted configuration
storage/removal. Folder callbacks cannot mutate selection during a pending settings request.
The Swift worker, timer/lifecycle wiring and automatic remembered-configuration restoration
remain unfinished; this follow-up does NOT claim automatic-backup orchestration or broader
step 1 is complete. No native fallback or parallel settings implementation was retained.

Validation: 179 portable presentation Kotlin JVM tests passed (seven new backup settings tests),
896 Python checks completed successfully (three skipped), shared boundary and whitespace checks
passed. Common Kotlin compiled with warnings treated as errors. No Swift/Xcode build or Apple
simulator execution was run; source/JVM validation is not native integration evidence.

### Automatic-backup runtime/effect ownership follow-up

Common `AutomaticBackupRuntime` now owns the live Apple backup runtime's enabled/busy/failed
state, status messages, coalesced-change decisions, begin/completion admission, catch-up versus
periodic scheduling, explicit disable, storage failure, restore failure and notice dismissal.
It wraps the existing common schedule and emits typed START/SCHEDULE/STOP/NONE effects. A
foreign/cancelled ticket cannot stop new work or overwrite its message; stale generation or
revoked admission stops without falsely reporting a destination/storage failure. Re-enabling
while work is busy is rejected. Snapshot failure revokes its ticket before any late success.

Deleted Swift's duplicate runtime flags, status construction, interval/message calculation and
completion scheduling decision tree. `SessionAutomaticBackup` executes the resulting timer and
cleanup effects, retains its serial worker/locking token and scoped native inputs, and keeps
mutation-time work cancellation/readback/retention enforcement. STOP cancels the timer/work,
releases credentials/directory grants and notifies the host without resetting the common
failure notice. Existing coordinator/provider failure behavior remains fail-closed; no fallback.

Still unfinished: detached worker/input handoff and crypto execution orchestration, native timer
bindings themselves, remembered-configuration load/resume sequencing, remaining iOS service
replacement, and other-platform adoption of this runtime owner. This is not a claim of complete
automatic backups or complete step 1.

Validation: 167 shared-domain common Kotlin JVM tests passed (six new runtime tests), 896 Python
checks completed successfully (two skipped), shared-boundary and whitespace checks passed.
Common Kotlin compiled with `-Werror`. No Swift/Xcode build or Apple simulator execution was run.

### Remembered automatic-backup resume sequencing

Common `PortableAutomaticBackupResumeController` now owns load/admit/resume/discard ordering,
missing-record versus failure handling, generation checks, cancellation, reentrancy exclusion
and post-resume state verification. The host calls that owner instead of maintaining a second
restore decision tree. Decrypted native configuration is held by an opaque one-use capability;
its action is removed before execution and discarded on every completion path. Native session
and generation admission remains checked before configuration. Revocation, closing and settings
submission cancel pending resume sequencing. No raw password/bookmark enters the UI contract.

Native credential decoding, directory resolution, worker/input handoff, timer bindings and the
remaining native service replacement are still outstanding; this slice does not complete step 2.
No compatibility path or fallback was added.

Validation: 185 presentation Kotlin JVM tests passed (six resume tests); 897 Python checks
completed successfully (two skipped). Shared-boundary and whitespace checks passed. Kotlin
compiled with `-Werror`; no Swift/Xcode build or simulator execution was performed. Source routing
checks are not native ABI or integration verification.

### Detached automatic-backup handoff authority

`AutomaticBackupHandoff` now owns the queued/running/delivered/cancelled worker authority.
It permits one input transfer, denies mutation before transfer or after cancellation, and consumes
completion authority exactly once. The Apple worker uses this owner under its existing lock for
all four operations. Removed the duplicate Swift cancellation flag and artificial interchange
preview/count/generation-zero lifecycle. Completion now closes worker mutation authority before
publishing to the runtime; cancelled or duplicate completion cannot publish.

The native adapter still holds/drops its pending payload under the same lock and retains the
security-scoped lease through execution. This is handoff authority, not full worker migration:
crypto execution sequencing, native queue/timer bindings and credential service replacement remain.
Provider mutation-time admission and readback/retention checks are unchanged. Cancellation does
not promise to undo a provider write already executing.

Validation: 172 shared-domain Kotlin JVM tests passed, including five handoff tests; 898 Python
checks completed successfully (two skipped). Common Kotlin compiled with `-Werror`; shared-boundary
and whitespace checks passed. No Swift/Xcode build or simulator execution was performed.

### Remembered configuration model and serialization

Common Kotlin now creates and decodes validated `AutomaticBackupConfigurationRecord` values,
including export/vault-copy mode, timing, retention, password and bounded opaque bookmarks.
The record provides the canonical persistence document and detached bookmark bytes; its diagnostic
representation is redacted. Unsupported/malformed/duplicate-field documents never project a
partial configuration. Existing credential encryption and canonical validation remain in place.

Deleted the Swift Codable configuration schema, JSON encoding/decoding and duplicated mode/version
interpretation. The remaining configuration wrapper projects common values, converts native URLs
and bridges bookmark creation/resolution. Bookmark bytes are decoded in Kotlin and cleared after
native resolution. Immutable sensitive strings cannot promise physical zeroization. There is no
compatibility or migration path for unsupported configurations.

Validation: 177 shared-domain Kotlin JVM tests passed (five new typed configuration tests covering
round trips/escaping, modes, bounds, malformed schemas and bookmark ownership). 898 Python checks
completed successfully (two skipped); shared-boundary and whitespace checks passed. Kotlin
compiled with `-Werror`. No Swift/Xcode build or simulator execution was run.

Step 2 remains incomplete: native worker crypto sequencing, queue/timer bindings, remaining
credential-service/native-wrapper replacement and other-platform owner adoption remain outstanding.

### Foundation coordinator CI failure: test executable identity candidate

Apple CI still reports Cocoa 512 with zero accessor invocations for both real-directory write
and accessor-exception containment. Ordinary writing intent did not resolve it. These failures
occur before the managed-directory executor and do not establish a crypto/write/retention bug.
No underlying NSError was reported, so the root cause remains unconfirmed.

Added a stable main-bundle identity to the simulator Kotlin/Native TEST EXECUTABLE only, using
an embedded Mach-O __info_plist section. The link task tracks that plist as an input. Both real
coordination tests assert Foundation sees that identity before exercising coordination. This is
a test-host hypothesis, not a verified fix; the next Apple CI run must still execute and pass
both tests. No production coordinator behavior, fallback, test skips or success criteria changed.

Local validation: 899 Python checks completed successfully (two skipped); shared-boundary and
whitespace checks passed. Linux cannot execute the Apple tests; no Swift/Xcode build was run.

### Automatic-backup completion follow-up: worker, writer and desktop adoption

Common `AutomaticBackupWorker` now owns materialize/admit/write/result/cleanup ordering. It
rejects revoked/empty/oversized work, checks admission again after materialization and provider
completion, never retries, clears acquired ciphertext and releases the payload on every path.
A cleanup exception cannot report success. `AutomaticBackupSnapshotPayload` owns one-use detached
full-copy bytes or an export document/password; full copies bypass serialization and encryption.

Common `EncryptedBackupWriter` now owns the current OOTP export framing, bounded strict UTF-8
inputs, fixed Argon2id profile (65536 KiB, t=3, p=4), entropy lengths and secret/output buffer
cleanup. JVM `EncryptedBackupCodec` delegates to it, so Android and desktop adopt the same writer
as the Apple worker. Primitive providers remain explicit. Readers and legacy-reader support are
unchanged; no fallback or new compatibility path was introduced. Independent libargon2/AESGCM
vector bytes run against the real JCA provider and have a matching Apple-provider test (not locally
executed). Ownership probes are explicitly not cryptographic vector proofs.

Deleted the Swift worker's encryption-versus-copy/write/error decision tree. Its adapter calls
`IosAutomaticBackupWorker`, which binds the common worker/writer to coordinated Apple storage.
The existing injected exporter seam remains for tests; production uses the Kotlin writer, not the
standalone Swift crypto implementation. Queue/main-executor/timer API calls now bind in Kotlin/Native
(`IosAutomaticBackupDispatch`), preserving a serial utility queue and foreground one-shot timers.
Native payload conversion is bounded, temporary bridge buffers are cleared, and the security-scoped
lease is retained until synchronous provider execution returns.

Desktop now uses the same `AutomaticBackupRuntime`, `AutomaticBackupHandoff`, worker and managed
executor. Deleted its duplicate flags/messages/completion scheduling, synthetic interchange-preview
handoff and write-then-prune branch. The filesystem adapter creates exclusively, rejects symlinks
and traversal, bounds readback and rechecks regular-file kind before removal. Common execution now
requires exact readback before desktop retention, checks revocation between removals and protects
the just-verified backup from clock-rollback pruning. Configuration failure guidance and both
retention families remain. Runtime snapshot admission also rechecks the original ticket and
session generation after synchronous callbacks; reentrant lock/rekey/disable cannot restamp old
snapshot data into new authority. Both hosts recheck admission after disable notifications.

Validation:
- 196 shared-domain/common plus real JCA crypto tests passed, compiled with `-Werror`.
- 17 focused desktop runtime/filesystem tests passed against the real desktop owner and filesystem
  adapters, with the repository's sandbox core/JUnit stand-ins; not full Gradle/native evidence.
- 445 core/app JVM sandbox tests passed.
- 901 Python checks completed successfully (two skipped); boundary and whitespace checks passed.
- Updated the Compose sandbox signatures to accept the real Material3 enabled parameters; this
  fixes a pre-existing sandbox compilation mismatch, not a production UI API change.
- No Swift/Xcode build or Apple simulator execution was performed.

**The automatic-backup milestone is not complete.** Remaining: replace the residual Swift session
configuration/snapshot/resource host and remembered-credential wrappers; finish applicable Android
worker/provider orchestration adoption without dropping its pending-marker and explicit broadcast
semantics; and verify actual Apple directory/provider coordination, cancellation and retention.
Cocoa 512 remains unresolved. GitHub base-commit iOS CI currently fails while building the Compose
framework, before the coordinator tests; remote log download was unavailable from this sandbox.
That failure does not validate or disprove the earlier test-executable-identity candidate. No
uncoordinated fallback, skips or weakened native test assertions were added.

### Typed remembered-configuration service and Swift wrapper deletion

Common `RememberedAutomaticBackup` now owns authenticated typed loading, location validation and
save admission. Authentication/schema validation happens before a location capability is invoked.
Failed resolution, wrong keys, malformed authenticated documents and uncertain readback never
implicitly delete a remembered record. Save admission is checked before/after location resolution,
at the actual atomic-write capability, and after verified persistence. Cancellation cannot undo
an already executing write; the owner nevertheless refuses to report it as an admitted success.

`IosAutomaticBackupCredentials` binds typed creation/load/save and destination resolution directly
to the common owner and Apple bookmark APIs. Common configuration creation serializes bounded
borrowed bookmark bytes without modifying them. Native acquired/decoded bookmark buffers are
cleared in finally blocks. Resolved provider NSURLs are returned directly, never reconstructed
from their path or silently replaced by a fallback path.

Deleted `AutomaticBackupCredentialStore.swift`, its Swift configuration value, and the now-unused
`SharedBackupLocation.swift`. The host consumes common records directly. The remaining native
VaultStore only converts its still-native vault key to a bounded temporary Kotlin byte buffer and
clears it; it contains no replacement configuration/store service. Persistence admission combines
vault generation/unlocked state with the host's foreground/request authority. That request token
is intentionally NOT made a lifetime condition for enabled backups: unrelated native UI commands
must not disable an otherwise current backup session.

Deleted the old Swift wrapper test suites in favor of common typed-service tests and three Apple
Kotlin integration tests. The existing byte-only helper used by remaining golden codec tests is
retained under its own test-only filename. Existing Apple location tests cover the removed bridge
suite's local/invalid-bookmark behavior. No compatibility, migration or fallback path was added.

Validation: 209 common/domain plus real JCA crypto/credential tests passed with `-Werror`, including
seven typed sequencing probes, borrowed-bookmark ownership/bounds, and real authenticated wrong-key/
corrupt-record rejection before location invocation. The 445 core/app JVM sandbox tests also
passed during this slice. 902 Python checks completed successfully (two skipped); shared-boundary
and whitespace checks passed. The three new Apple integration tests were not executed here.
No Swift/Xcode build or Apple simulator execution was performed.

Remaining automatic-backup work: residual native session configuration/snapshot/resource host,
applicable Android worker/provider orchestration adoption, and Apple execution verification.
Cocoa 512 and the prior framework-build CI blocker remain unverified; this slice does not claim
complete automatic backups or complete shared UI.

### Automatic-backup common session ownership (in progress)

Deleted `SessionAutomaticBackup.swift`, `SharedAutomaticBackup.swift`, their obsolete
Swift session tests, and the separate Apple worker wrapper. `AutomaticBackupSession`
now owns snapshot capture, runtime effects, detached handoff, timer identity,
configuration-versus-session admission, worker execution, and explicit resource
lifetime. `IosSessionAutomaticBackup` supplies native locks, dispatch/timers,
security-scoped directory references, coordinated provider writes and Apple crypto.
The host binds snapshots/configuration persistence and disables the owner on teardown.
Queued cancellation disposes snapshots immediately; in-flight work retains its grant
until the provider returns. Session/export payload password arrays are cleared on
release (temporary immutable strings required by crypto APIs cannot be wiped).

Added common session behavior/reentry tests, a real-thread JVM cancellation probe at
both encryption and provider entry, and an Apple directory-reference test. Updated
source ratchets to enforce Kotlin ownership and absence of the retired Swift files.
Apple tests are added, **not executed**; no Swift/Xcode build was attempted.

Current Linux evidence: **225/225 common/JCA/JVM tests**, **445/445 core/app tests**,
**902 Python checks OK (2 skipped)**; architecture boundaries and `git diff --check`
pass. Logs: `/tmp/backup-session-final-{kotlin,core,python}.log`.

This is not completion of automatic backups end-to-end. Android and desktop still
need adoption of the same common session owner (desktop already uses shared runtime,
handoff, worker and executor). Apple Kotlin/Native ABI/build and real provider
coordination, cancellation, readback and retention remain unverified; Cocoa error 512
is still a release blocker, not fixed by the Linux results above.

### Desktop adoption of the common automatic-backup session

Desktop now binds `AutomaticBackupSession` rather than maintaining its own runtime,
work token, password owner, timer identity or snapshot/encryption workflow. Its
remaining code supplies executor/dispatch/scheduler/lock capabilities, snapshots,
configuration persistence callback and managed filesystem writes. Removed the old
`Input`/`Work` orchestration outright. Full-vault copies are now detached on the
presentation executor before worker entry, rather than retaining a vault key for
later snapshot access. Preflight and transferred snapshot buffers are cleared.

Added an optional thread-safe `workerPermitted(generation)` capability to common
session ports. Desktop binds only its published volatile lock/generation metadata;
Apple keeps its synchronous lifecycle-disable contract and does not query
main-confined vault state from workers. Common session now rechecks authority after
host notification before enqueueing, preventing a notification-time lock from
leaving stale queued work. Updated desktop tests to exercise common ownership rather
than reflect into deleted implementation details; common tests retain cleanup
coverage. Added a desktop saved-container detachment/clearing test.

Evidence: **226/226 common/JCA/JVM**, **18/18 desktop session/filesystem**,
**445/445 core/app**, **902 Python checks OK (2 skipped)**. Boundary and whitespace
checks pass. Logs: `/tmp/backup-desktop-common.log`,
`/tmp/backup-desktop-session{,-core,-python}.log`.

Remaining: Android adoption, Apple Kotlin/Native integration/provider verification,
and resolution of the Cocoa 512 blocker. No Swift/Xcode build performed. These
headless desktop tests are not a full Compose application build or native evidence.

### CI configuration regression: explicit Kotlin/Native test-binary receiver

Audited the latest failed runs: Android 46380583146, Debian 46380583343,
Windows 46380583153, CodeQL 46380583292, iOS 46380691173, Compose desktop
46380703352 (all three OS builds), and Kotlin Native 46380435357. All failed
jobs stopped in their Gradle build/autobuild steps; the scripted hardware job
and CodeQL Python/actions jobs passed. Full Actions logs cannot be downloaded
in this sandbox (the results-receiver.actions.githubusercontent.com host fails
with EOF), so job summaries/annotations do not prove identical exception text
for every job.

The supplied build trace identifies a configuration-time regression in
`shared-domain/build.gradle`: the `configureEach` Action closure resolves the
unqualified `linkerOpts` call on the simulator target, not its test binary.
Fixed both binary linker options and link-task inputs with explicit closure
parameters/receivers. This retains the test executable bundle identity and
does not disable tests, coordination, or any platform target. Updated the
source regression guard to require explicit receivers.

Validation: full headless desktop compile/test script **462 passed, 2 skipped,
0 failed (464 total)**; Python **902 checks OK, 2 skipped**; shared boundaries
and whitespace pass. `gradlew help` could not download Gradle from
services.gradle.org (SSL EOF under the sandbox network restrictions), so this
is **not** a verified Gradle/CI-green result. Hosted reruns are still required
to establish whether further failures exist after configuration succeeds.
No Swift/Xcode build was run.

### Android automatic-backup worker and provider verification slice

Separate-password (including broadcast/WorkManager retries), login-key and saved-vault
copy tasks now use the same common `AutomaticBackupWorker` for admission,
materialization, failure handling and ciphertext clearing. Deleted the now-unused
`BackupHelper.backupToFile` implementation instead of retaining a parallel path.
Full copies still bypass entry serialization/KDF; login backups retain their existing
key-lease format and cancellation rules. The Android task lifecycle still owns source
entry/key-lease cleanup, including queued cancellation.

Added common `VerifiedAutomaticBackupDestination` with a bounded Android document
readback capability. Automatic backups require exact readback before success can
trigger retention or complete a durable pending marker. Failed newly-created documents
still use the existing cleanup path. Manual exports preserve write-only document grant
support. Fixed login-key tasks to expose their actual automatic/manual mode, so their
automatic exports also take the readback and retention path. Retention now checks task
admission before starting and before each provider deletion.

Common tests cover exact/mismatched readback, provider read/write failure, revoked
admission and clearing both owned ciphertext/readback buffers. Source routing guards
cover all Android task modes. Evidence: **228/228 common/JCA/JVM**, **445/445 core/app**,
**903 Python checks OK (2 skipped)**; shared boundaries and whitespace pass. Logs:
`/tmp/android-backup-{domain,worker-core,python}.log`. No Android emulator, Apple test,
or Swift/Xcode build was run for these edits.

Step 1 remains incomplete: Android scheduling, pending-change claims and retry/session
orchestration still reside in Android owners and require a common ownership pass;
provider integration/device tests are still required. Apple coordination/Cocoa 512
remains unverified. Hosted base-commit Android, Debian and Windows workflows succeeded
when inspected; CodeQL Java/Kotlin autobuild failed, while Apple jobs were queued.
Those hosted results do not validate this branch's new edits.

### Shared durable pending-backup owner

Moved Android's durable retry state machine into common `PendingBackupOwner`:
staging/coalescing, version-checked rollback, duplicate/stale claim rejection,
claim release, reverted-change admission, stale-success digest invalidation and
reset. Common value types replace the Android-nested marker/stage types throughout
production callers and test harnesses. Android now supplies atomic preference I/O,
UUIDs and a separate claims mutex; persistence calls remain serialized with vault
mutations. Cancellation releases only the common claims mutex, never the vault
mutation lock. The preference adapter scopes and clears its application-context
reference around synchronous calls; it retains no activity or detached callback.
Keyed fingerprint generation remains the existing JCA capability.

Added seven common behavior tests for rollback/versioning, failed durability,
duplicate claims, lock-independent cancellation release, older in-flight copies,
stale completion, missing original digest and storage read failure. Updated routing
guards and sandbox reflection to the common marker type. Also repaired the sandbox
checks left targeting the deleted encryption helper: they now exercise the common
worker through the production task base. Explicit fake-provider readback support
was added to the login-backup scenarios rather than bypassing verification.

Evidence: **235/235 common/JCA/JVM**, **445/445 core/app**, **903 Python checks OK
(2 skipped)**, boundary and whitespace pass. Full sandbox production compilation
succeeded; its checks initially exposed three obsolete helper/provider expectations.
After updating those fixtures, the checks harness was recompiled against the same
production outputs and **all sandbox checks passed**. Logs:
`/tmp/pending-owner-{domain,core,python,sandbox-final}.log`.

Remaining step-1 work: common ownership of Android trigger/task scheduling and
session retry orchestration, real Android provider integration tests, and Apple
Kotlin/Native/provider verification including Cocoa 512. No Swift/Xcode builds run.

### CodeQL iOS metadata compilation failure: QoS import

The supplied CodeQL autobuild log now establishes that Gradle configuration and
`clean` succeeded, then root `assemble` failed at
`:shared-domain:compileIosMainKotlinMetadata` because `QOS_CLASS_UTILITY` was
incorrectly imported from `platform.darwin`. Corrected the import to
`platform.posix` (pthread QoS declarations); dispatch functions remain in darwin.
Kept the utility-QoS serial queue and CodeQL coverage unchanged; no target/task
exclusions or numeric QoS substitutions. Added a source regression guard.

Python **904 checks OK (2 skipped)**, shared boundaries and whitespace pass.
No Kotlin/Native/Gradle compile is claimed from these source checks; the hosted
metadata/native builds must verify the fix. No Swift/Xcode build was run.

### Common pending-backup launch orchestration

Added common `PendingBackupLauncher` and capability interfaces for claiming a pending
change, observing credential availability, constructing/starting/cancelling a task,
completion/release and failure feedback. The common owner selects full-copy,
login-key or separate-password modes without falling back between credential sources;
retains a retry when password credentials are unavailable; suppresses duplicate
completion; releases on construction/queue failure; and does not start a task cancelled
during capability construction. Completion calls external persistence outside its mutex.

Both `EntryPersistence` change/unlock launches and WorkManager broadcast retry execution
now use this owner. Deleted their parallel claim/finish/error launch workflows. Android
adapters retain settings/lease access, task construction, live generation/stopped gates,
notification translation and actual scheduling. WorkManager never holds the vault
mutation lock across encryption/provider I/O; claim/persistence calls lock independently.
Its pre-existing detached/login restrictions and snapshot cleanup remain intact.

Added nine common behavior tests for mode selection, no credential fallback, waiting
for password, duplicate claims/completion, failure/cancellation cleanup and failed
completion persistence. Source ratchets require both Android paths to use the common
launcher. Evidence: **244/244 common/JCA/JVM**, **445/445 core/app**, **905 Python checks
OK (2 skipped)**, and **all sandbox checks passed**. Logs:
`/tmp/launcher-{domain,core,python,sandbox}.log`. No device/provider execution or
Swift/Xcode build was performed.

Step 1 is still not release-complete: broadcast trigger eligibility and task lifecycle
bindings require further ownership review; real Android provider/device integration
and Apple Kotlin/Native/provider evidence remain required. The Apple build and Kotlin
Native validation were still queued when inspected, so Cocoa 512 is not verified fixed.

### Common broadcast eligibility and task delivery lifetime

Moved broadcast retry gate ordering into common `PendingBackupTrigger` with lazy
capability probes. The Android receiver maps intent/settings/notification resources
and enqueues unique WorkManager work, but no longer decides the eligibility workflow.
Disabled/location errors remain distinct; locked sessions, session-only modes,
disabled automatic backups, missing pending work and denied throttle slots stop
before password reads/enqueue. Password/encryption failures preserve their existing
messages. Deleted the redundant `BackupBroadcastReceiver` base and its source-list
entry; receiver constants and WorkManager KEEP behavior remain unchanged.

Added common `BackupTaskCompletion` for all three Android automatic-task bindings.
It replaces duplicated atomic start/finish bookkeeping: queued cancellation notifies
once immediately; in-flight cancellation waits for worker cleanup; completion and
finally/cancel reentry cannot release twice. The platform supplies only its lock.
Callbacks run outside the common lock. Added trigger short-circuit/order tests and
lifetime cancellation/reentry/error tests, plus updated source/sandbox routing guards.

Current evidence: **251/251 common/JCA/JVM**, **445/445 core/app**, **906 Python checks
OK (2 skipped)**, **all sandbox checks passed**, shared boundaries and whitespace pass.
Logs: `/tmp/trigger-{domain,core,python,sandbox}.log`.

Hosted base-commit CodeQL, Android, Windows, macOS and Compose desktop runs now passed.
iOS run 46396565969 failed to obtain a hosted runner (annotation: "The job was not
acquired by Runner of type hosted even after multiple attempts"); no build steps ran,
so it supplies no Apple compilation/provider evidence. Debian failed in packaging and
requires separate log diagnosis. None of these base-commit runs validate this branch's
new changes. Step 1 remains blocked on real Android provider/device integration,
Apple Kotlin/Native/provider execution and Cocoa 512 verification. No Swift/Xcode
builds were run here.

### Android provider instrumentation probe added (execution pending)

Added an instrumentation-only `BackupProbeProvider`, registered only in the test APK,
that serves restricted disposable probe files from its own cache. The selected
`AutomaticBackupDeviceTest` now exercises the production `GenericBackupTask` and
common worker using real ContentResolver/descriptor calls. Cases cover exact
readback success, denied readback, corrupt readback, revocation after provider open,
and manual export with no read permission. Assertions require the correct success
result, expected provider read/write counts and ciphertext clearing. App resources
are used with test-APK preferences/cache so automatic retention cannot see a user's
configured folder. Provider reset/cleanup does not touch a vault.

Registered the new method in `check_compose_device_results.py`: missing/skipped
execution cannot be mistaken for device success. Existing workflow class selection
already includes this test. Added test-only provider/cursor/context compile surfaces
and the resolver call signature to the sandbox; these model API shape only and do
not simulate provider behavior.

All **30 instrumentation Kotlin files compile** in the no-SDK compile check
(`/tmp/provider-probe-compile.log`). Python **907 checks OK (2 skipped)**, source
boundaries and whitespace pass. This is **not an Android SDK/manifest build or device
execution result**. No emulator/device is available here, so real framework/provider
execution remains pending; external/cloud SAF providers and provider retention still
require integration evidence. Apple coordination/Cocoa 512 remains unverified.

### CI dependency-download 429 failures

The supplied log failed before compilation while root buildscript dependencies were
being fetched directly from Maven Central (HTTP 429). Added one checked-in CI init
script, explicitly passed to all 11 Gradle invocations across the seven build/validation
workflows. This covers paths previously missing mirror setup (Compose desktop,
Windows/macOS packaging and Android release signing) and avoids reliance on a shell's
HOME versus GRADLE_USER_HOME. Removed the duplicated generated init-script snippets.

The init script installs repository listeners before settings plugin resolution and
before project buildscript classpaths, routing only HTTPS Maven Central endpoints to
the Google-hosted Central mirror. Ordinary dependencies, buildscript dependencies and
settings-managed/plugin repositories use the same rule. Google Maven, Plugin Portal
and JitPack declarations are not globally replaced; dependency versions, TLS and
verification settings are unchanged.

Validation: **909 Python checks OK (2 skipped)**, boundaries and whitespace pass.
Routing guards require the explicit init argument at every workflow Gradle invocation
and early, narrowly scoped HTTPS repository interception. The sandbox cannot fetch
Gradle/Maven from these hosts, so hosted dependency resolution is not locally proven.
A fresh hosted build must verify mirror availability; no CI-green result is claimed.

### Backup integration validation mode and dispatch permission blocker

Added `backup-only` to the existing Android workflow. True runs an unsigned focused
matrix (F-Droid/API 28 and Play/API 36), compiling the real APK/test APK and running
all five `AutomaticBackupDeviceTest` methods, including provider readback/cancellation.
Both the full validation job and signing preflight are excluded in this mode, even on
master. Default full validation/release behavior is unchanged. A dedicated results
checker suite requires every backup method, rejects missing/skipped/failed reports,
and leaves the full-suite default intact. No application behavior changed in this slice.

Local evidence: **911 Python checks OK (3 skipped)**; boundaries and whitespace pass.
The extra skip reflects the absent Kotlin toolchain in this sandbox, not a native pass.
Commit `87cef29` was pushed on `arena/dc5c2b81-offlineotp`. Attempts to dispatch both
Android backup-only and Kotlin Native validation returned HTTP 403, "Resource not
accessible by integration". No new hosted validation run was started by these attempts.

To obtain the missing evidence using a GitHub account permitted to run Actions:
1. Actions -> Android build -> Run workflow -> branch `arena/dc5c2b81-offlineotp`
   -> enable `backup-only`. Require both matrix jobs and all five tests per job to pass;
   inspect uploaded backup-validation reports, not merely successful APK compilation.
2. The Kotlin/Native iOS validation workflow was deleted on 2026-11-20, so this step no
   longer has a lane. The closest current evidence is the dispatched `ios.yml` build
   (Kotlin frameworks and the Swift app); it does not recreate the deleted lane's
   simulator coordination tests. Cocoa 512 is not waived or fixed by a passing
   Android or Linux result, and ios.yml is not a waiver either.
3. Diagnose and fix any SDK/manifest/native/provider failures these runs expose before
   declaring automatic backups complete. External/cloud-provider retention still needs
   provider-specific evidence beyond the disposable local Android test provider.

No Swift/Xcode build was initiated. Step 1 remains blocked on executed integration
results and the unresolved Apple coordination verification, not on a source-test pass.

### Android provider-retention safety review

Found and fixed an Android retention gap: the just-verified automatic output was not
protected against a provider reporting an old timestamp (e.g. clock rollback). The
production task now passes its output URI into pruning; that provider object is never
deleted by the same run. Retention also bounds provider listings to 100,000 objects
and revalidates each candidate's name/directory status plus admission immediately
before deletion, preserving renamed objects and objects that became directories.
These are best-effort checks, not an atomic guarantee against concurrent provider
namespace replacement. Ambiguous metadata errs toward keeping data.

Added executable sandbox scenarios for old timestamps on the protected output,
cancellation during the first removal, renamed candidates and candidates that became
directories. Full production/sandbox compilation and execution passed; after adding
metadata-change scenarios the harness was recompiled against those same production
outputs and all checks passed again. **912 Python checks OK (2 skipped)**, shared
boundaries and whitespace pass. Logs: `/tmp/retention-{sandbox,final-sandbox,python}.log`.

No branch validation runs appeared in GitHub when checked. The Actions dispatch scope
blocker remains; these local retention probes are not real Android/cloud-provider or
Apple execution evidence. Automatic-backup step 1 remains open pending hosted device
and Kotlin/Native/provider tests, including resolution/verification of Cocoa 512.

### Step 2 — common vault-open transaction (first production slice)

Added `VaultOpenExecutor` in common Kotlin and wired both password and already-derived
key opening in the Android/desktop `PasswordVault` engine to it. Deleted the duplicated
native read/decrypt/document-opening sequences. Common owns existence/read ordering,
ciphertext/plaintext bounds, authentication-before-document handling, strict UTF-8,
all-or-nothing portable document validation and temporary byte-buffer cleanup. Storage
and platform cryptography remain operation-scoped capabilities; typed capability errors
are translated without common code inspecting Java exceptions. JVM model projection is
performed only after common success. No fallback or parallel implementation was added.

Storage existence/read exceptions now produce IO_FAILURE instead of escaping; missing
vault precedence remains MISSING, including with an empty password. Invalid UTF-8 is
rejected rather than repaired by a platform decoder. The caller still serializes the
transaction and admits the returned key/entries; this owner does not activate sessions
or claim to replace remaining native credential provisioning/derivation or mutation logic.
Returned immutable document strings cannot be physically wiped. No Swift was modified
and no Swift/Xcode builds were run; Apple adoption remains part of the unfinished step.

Validation: **257/257 common/JCA/JVM**, **446/446 core/app**, all sandbox checks,
**912 Python checks OK (2 skipped)**, boundaries and whitespace pass. New behavior
coverage includes missing/read/authentication failures, malformed documents, strict
UTF-8 rejection, undersized ciphertext, provider exceptions, temporary-buffer clearing,
redacted results and native storage-failure mapping for both opening modes. Logs:
`/tmp/vault-open-{domain,core,sandbox,python}.log`. No hosted/native execution is claimed.

Next: consolidate password credential/open policy and mutation/session transactions
under common owners, adopt those owners in Apple callers and delete superseded
`VaultStore` workflows without replacing them with new Swift orchestration. Step 2 is
not complete from this first read transaction slice.

### Step 2 — password credential policy adoption

Added common `VaultPasswordCredentials` with an execution-only KDF port. Android/desktop
`PasswordVault` provisioning and legacy-settings unlock now delegate KDF selection,
parameter validation, raw-output size checking, lower-key/upper-verifier splitting and
constant-time verifier comparison to this owner. Removed the duplicated native KDF
switch and verifier comparison. Unknown algorithms never fall back. Malformed Unicode
passwords fail before derivation; raw outputs and temporary key/verifier copies are
cleared. The JVM capability runs existing parallel common Argon2id execution and JCA
PBKDF2; native key/settings conversion stays at the edge. Existing persisted formats,
Argon parameters, PBKDF2 support and staged settings publication are unchanged.

Added common tests for both credential layouts, wrong/short/long verifiers, invalid
parameters/Unicode/unknown KDFs, malformed provider output, borrowed-buffer preservation,
raw-output clearing and destroyed credential access. Added production wiring guards
for the shared open and credential paths. **262/262 common/JCA/JVM tests**, all sandbox
checks and **914 Python checks OK (2 skipped)** passed; boundaries and whitespace pass.
The core/app suite passed **446/446** after credential adoption (before the final added
salt cleanup on derivation failure, which the subsequent full sandbox compilation
covers). Logs: `/tmp/vault-credentials-{domain,core,sandbox,python}.log`.

Still pending: self-contained-header derivation (`VaultContainer`), credential settings
transaction ownership, common create/rekey/mutation/session transactions and Apple
caller adoption/deletion of VaultStore workflows. These slices are not a complete vault
engine migration and no Apple build/integration result is claimed.

### Step 2 — self-contained header credential adoption

`VaultContainer.deriveKey` now delegates to the same common credential owner as
provisioning and legacy settings authentication. Added a validated-header entry point
that derives solely from `ProtocolHeader`, clears its temporary salt copy and never
consults sidecar settings. Removed the container's native KDF branch and native
credential-splitting factory calls. Container and PasswordVault share one JVM KDF
execution capability; temporary key copies are cleared after native key construction.

Tests exercise both validated header layouts, descriptor immutability, output cleanup
and production wiring. Full results: **263/263 common/JCA/JVM**, **446/446 core/app**,
all sandbox checks, **915 Python checks OK (2 skipped)**; boundaries and whitespace
pass. Existing core container/protocol vectors execute through the adopted owner.
Logs: `/tmp/vault-header-{domain,core,sandbox,python}.log`.

This closes the JVM header-derivation item from the previous slice, not step 2 overall.
Create/rekey persistence and settings transactions, mutation/session ownership and Apple
production adoption/deletion remain. No Swift/Xcode builds or Apple integration results.

### Apple Cocoa 512 — supplied simulator execution result

The supplied hosted log reports 266 simulator tests executed, 2 failed. Both coordination
failures occur before any accessor invocation (Cocoa 512, no underlying NSError). The
bundle identity assertion passed; adding an embedded identifier did not resolve this
failure. Native compile/link succeeded for that run, but the log alone does not identify
its commit and does not validate the current uncommitted step-2 code. Ordinary write,
readback, retention and exception-containment behavior remain unexercised by these two
failed cases. The commonTest/Android host-test warning is separate from this failure.

Added failure-only Kotlin/Native isolation probes to the existing assertions: direct
Foundation coordination of the original directory, its symlink-resolved URL, and an
existing disposable regular file. Diagnostics report only invocation counts, fixed error
domains/codes, canonical-path-change and simulator-home/temp containment booleans.
No paths, environment values or NSError descriptions are emitted. Probe files are
removed; probe failures cannot replace the original assertion. These probes neither
bypass production coordination nor downgrade either failing test.

Local validation: **916 Python checks OK (3 skipped)**, boundaries and whitespace pass.
Apple probe compilation/execution is not available on Linux and is NOT claimed. A new
Kotlin Native validation run is required to distinguish URL/directory-specific failure
from broader Foundation/test-process coordination failure. Cocoa 512 remains open;
no speculative production coordination change or Swift/Xcode build was made.

### Apple coordination fixture placement after isolation results

The next supplied simulator log executed 278 tests, with the same two failures. Direct
Foundation coordination failed for directory, canonical directory and regular file,
all with zero invocations/Cocoa 512; canonicalPathChanged=false. Crucially it reported
simulatorHomePresent=true and tempUnderSimulatorHome=false. That is consistent with
an inherited host temporary directory accessible to the test executable but not to the
simulator coordination service; it is evidence for a fixture-location hypothesis, not
proof of the full root cause.

Both coordination fixtures now use a fresh UUID directory under canonicalized
CFFIXED_USER_HOME/Library/Caches, requiring the simulator home to exist and refusing a
host-TMPDIR fallback. Cleanup remains scoped to the fresh test directory. Production
coordination, original provider URLs and both success/exception-containment assertions
are unchanged. Failure probes now also report fixtureUnderSimulatorHome as a boolean,
never the directory or environment value. Added the requested BetaInteropApi opt-in
and made the interop source guard accept multiple explicit opt-ins.

Validation: **917 Python checks OK (3 skipped)**, shared boundaries and whitespace pass.
This Linux sandbox cannot compile/run the Apple test; Cocoa 512 is NOT declared fixed.
A new Kotlin Native simulator run must demonstrate both accessors and all downstream
write/readback/retention assertions passing. No Swift/Xcode build was initiated.

### Chunk 2 — common create/rekey transaction owner

Added `PasswordVaultTransaction`, with operation-scoped capability methods beneath common
sequencing. Wired Android/desktop PasswordVault create and changePassword to it and
removed their duplicated orchestration. Common owns password validation, create-exists
precedence, current-password authentication before backup, backup before credential
preparation, promotion before settings publication, failure classification and exactly-once
finish/ownership transfer. The JVM adapter retains model/key conversion and operation
capabilities; its preparation validates entries without writing. Existing synchronized
vault locking, staged settings and authenticated self-contained promotion remain in use.
No fallback implementation, automatic rollback or file deletion was introduced.

The result intentionally preserves current API semantics: a promotion/publication error
can mean the file changed, and is not evidence of a safe rollback. Existing vault and
backup bytes must be retained. This slice does not add cross-platform recovery quarantine
or replace native writeEncrypted, settings storage, mutation or session ownership.

Tests exercise create/rekey order, failure at each boundary, authentication mapping,
backup refusal, invalid password/Unicode, existing-create precedence, no publication
after failed promotion and cleanup/transfer. **270/270 common/JCA/JVM**, **446/446
core/app**, **918 Python checks OK (2 skipped)**, boundaries and whitespace pass.
The full sandbox run outlived the combined shell-call time limit after core tests
completed; its original process subsequently completed with **all sandbox checks passed**
(no duplicate run was started).
Logs: `/tmp/transaction-{domain,core,python,sandbox}.log`.

Chunk 2 remains incomplete: common create/rekey/settings and mutation transaction
capabilities must replace the remaining Apple VaultStore workflows, with key/session
admission and persistence recovery behavior covered end-to-end. No Swift/Xcode build
was run, and no Apple integration success is claimed.

### Chunk 2 — common verified-save pipeline

Added `VaultSaveExecutor` and adopted it in PasswordVault's production writeEncrypted
path, used by create/rekey and ordinary saves. Deleted the native save sequencing in
favor of common input validation, candidate preparation, exact authenticated-document
comparison, atomic promotion and exact ciphertext readback. Native capabilities retain
model encoding, header-aware crypto execution and byte-store IO. Existing container
headers are still authenticated before reuse and are never silently migrated.

Previously the candidate was merely decrypted before writing and the engine relied on
the storage adapter's acknowledgement. Common now rejects a validly authenticated but
different document and independently requires readback before publication. It clears all
owned plaintext/candidate/authenticated/readback buffers on success or failure, and
native header-preservation reads are cleared too. Errors carry fixed stage labels only;
uncertain promotion/readback outcomes never authorize rollback or deletion. This is not
a substitute for pending session-admission and recovery-quarantine ownership work.

Added common boundary-failure, mismatched-document, malformed-input, readback corruption
and buffer-cleanup tests. Production create/rekey tests inject successful write returns
with corrupt readback, asserting failure, no settings publication, preserved uncertain
output and recoverable old rollback bytes. Results: **275/275 common/JCA/JVM**,
**448/448 core/app**, all sandbox checks, **918 Python checks OK (2 skipped)**, boundaries
and whitespace pass. Logs: `/tmp/save-{domain,core,sandbox,python}.log`.

Still no Apple execution of these new owners and no Swift/Xcode build. Remaining chunk-2
work includes Apple caller replacement/deletion, model mutation/session ownership,
settings capabilities and explicit recovery quarantine. Cocoa 512 fixture correction
remains pending simulator execution.

### Step 2 — common mutation quarantine across save/create/rekey

Added `VaultMutationAdmission` and injected one persistent admission instance into the
Android/desktop PasswordVault's common save and transaction owners. Common save now
quarantines after failed promotion/readback; create/rekey quarantines after uncertain
promotion or settings publication. Subsequent create/rekey/save cannot run crypto,
backup, promotion or publication effects through those owners. Pre-promotion failures
remain retryable. The gate is terminal for that owner, not a flag cleared by a successful
read or reauthentication; opening a fresh owner and authenticating disk state is required.
No automatic rollback/deletion or temporary compatibility implementation was added.

PasswordVault exposes recoveryRequired and its legacy backup/restore and explicit
migration entry points respect an existing quarantine. Their independent native IO
failure paths have not yet been migrated to this new common ownership and are not
claimed to originate quarantine. Shared transaction errors retain current IO_FAILURE
API mapping; migration uses the existing RecoveryRequired result. Apple admission
adoption and platform error presentation remain unfinished.

New common tests cover save/readback uncertainty, retry rejection with no capabilities
called, cross-owner quarantine after publication failure, and retryable pre-promotion
failure. A production rekey/publication-failure test now attempts rekey, save, backup,
restore and migration on the same owner, proving unchanged promoted/rollback bytes and
successful authentication through a freshly reopened owner.

Validation: **278/278 common/JCA/JVM**, **448/448 core/app**, all sandbox checks,
**918 Python checks OK (2 skipped)**; boundaries and whitespace pass. Logs:
`/tmp/quarantine-{domain,core,sandbox,python}.log`. No Apple compilation/device execution
or Swift/Xcode builds. Step 2 is not complete: Apple VaultStore replacement, common
mutation/session ownership, settings and remaining backup/restore/migration ownership
are still pending, as is provider integration evidence for step 1.

### Step 2 — common explicit container-conversion transaction

Moved the existing user-requested legacy-to-self-contained-container conversion sequencing
from JVM PasswordVault into common `VaultContainerConversion`. This is preservation of
an existing explicit feature, not a transitional fallback or automatic migration. The
production JVM adapter provides authenticated crypto and file capabilities; common owns
cancellation before reads/preparation, backup verification before promotion, exact promoted
readback, buffer cleanup and shared mutation quarantine. An already authenticated container
is a no-op. Ordinary open/save still never silently converts formats or publishes settings.

Uncertain backup/promotion/readback errors now quarantine the shared owner, preserving both
files. Retrying after such a failure requires reopening/authenticating persisted state;
tests no longer bless blind same-owner retries after uncertain writes. Cancellation after
a verified backup leaves it intact without quarantining the owner. The original encrypted
source, candidate and verification-read buffers are cleared after use. External filesystem
serialization assumptions are unchanged; this is not protection against arbitrary concurrent
out-of-process file replacement.

Tests cover ordering, no-op/cancellation, corrupt backup/promotion readback, quarantine,
no rollback, persistent-buffer preservation and temporary-buffer cleanup. Updated production
conversion failure/reopen tests and source wiring guards. **283/283 common/JCA/JVM**,
**448/448 core/app**, all sandbox checks, **919 Python checks OK (2 skipped)**; shared
boundaries and whitespace pass. Logs: `/tmp/conversion-{domain,core,sandbox,python}.log`.

Still pending: Apple production adoption/deletion, shared mutation/session and settings
ownership, and the separate backup/restore byte-copy paths. No Swift/Xcode builds or Apple
integration validation were performed. Step 2 remains open.

### Step 2 — common verified ciphertext preservation copies

Moved PasswordVault.backup/restoreBackup raw-copy sequencing into common VaultByteCopy.
The JVM provides read/write capabilities; common enforces bounded input, exact destination
readback, temporary buffer cleanup and shared quarantine after uncertain destination IO.
Removed the two duplicate native try/write/catch paths. Existing synchronized entry points
and directionality remain unchanged. A source-read/input failure cannot mutate or quarantine;
a destination failure cannot authorize retries, automatic rollback or cleanup deletion.

These existing no-key byte-copy APIs do NOT authenticate GCM or document content and do NOT
grant unlock/session authority. Their common owner deliberately makes no such claim. The
rekey path authenticates current state before invoking its rollback-preservation capability;
raw explicit restore still requires authentication before any subsequent unlock. Replacing
that no-key restore surface with authenticated recovery remains unfinished security work.

Tests cover exact copies, bounded-invalid/read failures, destination write/readback errors,
corrupt readback, owned-buffer cleanup, persistent-buffer preservation and quarantined retry
rejection. Added a production backup corruption test proving unchanged vault bytes and that
successful authentication does not clear quarantine. Results: **286/286 common/JCA/JVM**,
**449/449 core/app**, all sandbox checks, **920 Python checks OK (2 skipped)**; boundaries
and whitespace pass. Logs: `/tmp/copy-{domain,core,sandbox,python}.log`.

Step 2 remains open: Apple production adoption/deletion, common model mutation/session and
settings ownership, authenticated recovery surface replacement and end-to-end platform
validation. No Swift/Xcode builds or Apple execution evidence were produced.

### Step 2 — remove unauthenticated rollback restore

Repository caller audit found no production callers of the no-key PasswordVault.restoreBackup
surface (only tests). Deleted that signature without a fallback or compatibility wrapper and
replaced it with restoreBackup(key). Common VaultAuthenticatedRestore authenticates the exact
rollback ciphertext and validates strict UTF-8 plus the complete portable entry document before
any vault write. It then uses the common verified-copy pipeline for exact promoted readback,
buffer cleanup and uncertain-write quarantine. JVM capability supplies key-based decryption only.
Backup remains a no-key ciphertext preservation operation, not an unlock authority.

Wrong keys and authenticated malformed documents leave the current vault untouched without
quarantining (no persistent effect began). Quarantined owners cannot use restore to bypass the
reopen requirement. Native callers still own session/key admission; restoration does not activate
a session or publish credentials, and it does not automatically undo settings changes after rekey.

Added common tests for authenticate-before-write, complete validation, source/plaintext cleanup,
failed authentication and no reads through blocked admission; production tests prove wrong-key
and malformed-document rejection with unchanged vault bytes. Results: **288/288 common/JCA/JVM**,
**450/450 core/app**, all sandbox checks, **920 Python checks OK (2 skipped)**, boundaries and
whitespace pass. Logs: `/tmp/recovery-{domain,core,sandbox,python}.log`.

This closes the no-key JVM restore surface noted above, not step 2 overall. Apple production
adoption/deletion, model mutation/session ownership, settings transaction ownership and platform
integration evidence remain pending. No Swift/Xcode builds were run.

### Step 2 — common authenticated full-vault snapshot admission

Replaced JVM PasswordVault.snapshot's native read/check/open/return sequence with common
VaultSnapshotExecutor. Common validates self-contained framing before authentication,
then requires strict UTF-8 and complete entry-document validity before transferring the
original ciphertext buffer. The JVM capability reads and decrypts only. No fallback to
sidecar settings, conversion, re-encryption or unlock/session activation is performed.
Plaintext is always cleared, and failed ciphertext is now cleared rather than merely
released. Successful callers own the byte-identical snapshot and must clear it after use.
Reads remain possible during quarantine for explicit export/recovery; this does not
clear the mutation gate or authorize a new session.

New tests cover byte-identity/ownership transfer, rejected legacy/malformed framing before
crypto, malformed authenticated documents, invalid UTF-8, authentication failure, cleanup
and redacted errors. Production/core existing snapshot and protocol vectors pass through
this owner. **292/292 common/JCA/JVM**, **450/450 core/app**, all sandbox checks,
**921 Python checks OK (2 skipped)**, boundaries and whitespace pass. Logs:
`/tmp/snapshot-{domain,core,sandbox,python}.log`.

Step 2 is still incomplete: Apple adoption/deletion of its vault workflows, common model
mutation/session and settings ownership, and cross-platform integration evidence remain.
No Swift/Xcode builds or Apple execution were performed in this slice.

### Step 1 of completion checklist — Apple entry-publication ownership slice

Added common EntryPublicationPolicy and wired production VaultStore.commit to its plan.
Deleted Swift's account-match/positional-replacement reveal-state decision loop. Common
uses validated portable model identity to decide whether a persisted candidate inherits
an existing account's presentation state, a displaced same-position account's state, or
new/default state. It preserves first-match duplicate semantics and uses indexed account
lookups rather than repeated full-list scans. Plan output contains only previous indices.

The Apple caller validates the complete plan before any write, retains existing persistence
error handling, then projects visibility/reveal timestamps only after vault.save succeeds.
No new native business-policy adapter/fallback was introduced. Native Entry dictionaries
and Date values remain projection capabilities; common owns inheritance decisions. Existing
Swift VaultStore.save/commit persistence/session sequencing remains unfinished and is not
claimed replaced by this policy slice. JSON strings used for validation are immutable and
cannot be physically wiped; they are operation-local, not stored by the policy.

Tests cover reorder, replacement, insertion/removal, retained accounts elsewhere, metadata/
unknown-field edits, duplicates, malformed documents and redaction. Wiring guards enforce
plan-before-save and publication-after-success with old Swift policy removed. Validation:
**298/298 common/JCA/JVM**, all sandbox checks, **922 Python checks OK (2 skipped)**,
boundaries and whitespace pass. Logs: `/tmp/publication-{domain,sandbox,python}.log`.
Apple ABI compilation/execution remains pending; no Swift/Xcode builds were initiated.

The full shared vault/session-engine item is NOT complete: remaining Apple vault workflows,
common persist-before-publish orchestration and generation admission, settings transaction
ownership, quarantine error presentation and actual cross-platform integration evidence
still need implementation/verification. Step-2 here refers to the historical vault-engine
chunk; this slice follows the latest checklist's item 1.

### Apple common one-shot save/publication admission

Added common EntryCommitAdmission and wired VaultStore.save and commit to capture session
generation and persisted revision before persistence. Native inline unlock/key gates are
now inputs to a common operation ticket. Completion is consuming: stale generation,
changed revision, revoked permission, cancellation and replay cannot publish entries or
increment revision. Exhausted revisions fail closed before write rather than overflowing.
A defer cancels every unfinished ticket, including preparation/persistence failures.

This is publication admission, NOT rollback: an already completed native write cannot be
undone by rejection. The host must still serialize the entire operation with session
changes. The Kotlin owner retains no key, document, native projection or callbacks; Swift
remains responsible for capability invocation and projection, and that remaining save
orchestration has not been replaced in full. No transitional fallback was added.

Tests cover exactly-once completion, stale session/revision, revocation, cancel and boundary
values; source guards enforce pre-write admission and completion-before-publication in both
production Apple paths. Validation: **302/302 common/JCA/JVM**, all sandbox checks,
**923 Python checks OK (2 skipped)**, boundaries and whitespace pass. Logs:
`/tmp/commit-{domain,sandbox,python}.log`. No Apple ABI/compiler/runtime verification is
claimed, and no Swift/Xcode builds were run. Full shared vault/session ownership remains
unfinished; these tickets do not themselves provide threading or session serialization.

### Common Apple commit execution, not only admission checks

Added EntryCommitExecutor and operation-scoped EntryCommitPort beside the common ticket.
The executor owns pre-write authority recheck, persistence invocation, explicit failure/
recovery classification, post-write consuming admission and final cancellation on every
exit. Revoked/stale preflight cannot call persistence; stale post-write cannot publish.
Exceptions cannot become success. Neither preflight nor completion supplies threading;
the host must still serialize operation and final projection with session changes.

Wired production VaultStore save/commit through this executor and removed their duplicated
native save/error/admission blocks. A single native capability converts current state and
native VaultWriteError into common values. UI messages/projection remain native; the port
has no independent workflow policy or fallback. Capability closures are operation-scoped
and not retained by Kotlin after execute returns. This does not yet remove the deeper
Swift PasswordVault engine; its replacement and native ABI verification remain pending.

Added executable tests for preflight rejection, no replay write, post-write stale rejection,
recovery-versus-generic failure, throwing state/persistence capabilities and consumption on
every exit. Updated production wiring guards. **305/305 common/JCA/JVM**, all sandbox
checks, **923 Python checks OK (2 skipped)**, boundaries and whitespace pass. Logs:
`/tmp/commit-executor-{domain,sandbox,python}.log`. No Swift/Xcode builds or Apple ABI/runtime
validation were run. Full vault/session item 1 remains unfinished.

### Cocoa 512 persists inside simulator home — fixture hypothesis rejected

The supplied latest log executed 307 tests, 2 failed. The failed coordination tests now
report fixtureUnderSimulatorHome=true, canonicalPathChanged=false; original directory,
canonical directory and existing regular file all fail before accessors with Cocoa 512.
Moving fixtures under simulator home did NOT resolve the blocker. Bundle identity and
fixture location are not established root causes. Compilation/link succeeded for that
run, but its commit is not identified in the pasted log, so it does not validate current
uncommitted Apple caller changes.

Added failure-only simulator unified-log collection to Kotlin Native validation, filtered
to filecoordinationd/filecoordination events. A sanitizer emits fixed numeric category
counts (connection, permission, registration, missing-item), never raw messages, paths,
identifiers or arbitrary log fields. Raw logs go to a temporary file outside artifacts
and are removed via trap; unavailable collection yields a fixed availability flag.
The original test exit status/assertions remain unchanged. Empty diagnostic counts are
not success evidence. This may help distinguish service/registration/permission failures
but does not prove the bare test-process context is the cause or fix production behavior.

Validation: **926 Python checks OK (3 skipped)**, boundaries and whitespace pass.
New tests verify category extraction, malformed/empty inputs, redaction and workflow
cleanup. Native log collection still requires a hosted Apple run. No Swift/Xcode builds,
coordination fallback, test skip or production workaround was introduced. Cocoa 512
remains an unresolved integration blocker.

### PR 190 validation blocked by hosted runner acquisition

Checked PR 190's Kotlin Native run 46621881759 at head 24d21bf. Its check is reported
as failed, but the job API reports cancelled with an empty steps array. Annotations say
"The job was not acquired by Runner of type hosted even after multiple attempts" and
identify macOS arm64 capacity constraints. Thus no compilation, simulator tests or new
coordination-service diagnostics ran; this result is NOT a new Cocoa 512 reproduction.
All three CodeQL analyses and the aggregate CodeQL check passed.

Both failed-only and full gh run rerun attempts were rejected with "cannot be rerun; its
workflow file may be broken". This generic CLI message is not proof of a YAML defect;
the run annotation establishes that runner acquisition failed. Retaining the same Apple
Silicon runner, Kotlin-only validation and strict provider assertions; no architecture
switch, test skip or coordination workaround is justified by a capacity failure.

A follow-up PR synchronization requests the unchanged validation again. It must obtain
a runner and execute tests before service-level diagnostics or Apple compilation evidence
can be evaluated. No native success, Cocoa 512 resolution or Swift/Xcode build is claimed.


### Completion-plan chunk 1 — audited baseline

See [Shared UI completion baseline](shared-ui-completion-baseline.md) for the audit at
base a7ed3455: concrete platform caller/owner/deletion matrix, critical settings-error
and transaction-contract mismatches, test acceptance gates and CI metadata. In particular,
Android's live DatabaseHelper route must not be conflated with common owners adopted by
JVM PasswordVault, and Apple's nonthrowing settings bridge hides setter errors. No
application behavior or Swift/Xcode build was changed/executed for this audit. Chunk 1
is a baseline deliverable, not completion of the shared vault/session cutover.

### Chunk 2 — observable Apple credential-settings publication

Replaced credential publication through individual nonthrowing setters with a required
throwing batch capability on KeyValueSettings (no default/fallback implementation).
PropertyListSettings submits the complete batch in one IosPropertyListSettings.merge,
which uses common VerifiedSettingsStore validation, atomic write and exact readback.
The in-memory credential staging and test settings implementations satisfy the same
required surface. Ordinary UI preference setters are unchanged and still need separate
error-policy work; the credential path no longer uses their swallowed-error behavior.

Added VaultSettingsPublication and common VaultPersistenceExecutor.publishSettings.
The production SharedPersistenceAdapter invokes that owner with an operation-scoped
native batch capability. Create/rekey call it only after writeEncrypted succeeds. A
publication exception returns RECOVERY_REQUIRED, quarantines the existing common
persistence owner, preserves promoted/rollback bytes and rejects subsequent commits,
backups and publication attempts. Explicit authenticated restore retains its existing
recovery semantics. The required Swift PersistenceAdapter method has no fallback;
NSError/native error conversion is limited to capability wiring, not a new coordinator.

This does not yet merge promotion and settings into a single common transaction owner:
the deeper Swift PasswordVault create/rekey sequencing and staging remain deletion targets.
The common publication method relies on the transaction caller's post-promotion order;
it is not a cryptographic authorization token. Full contract convergence (audit B3)
and removal of Swift vault business logic remain open.

Validation: **316/316 common/JCA/JVM tests** (includes VaultPersistenceExecutorTest in
addition to the earlier standalone selection), all sandbox checks, **928 Python checks
OK (2 skipped)**, boundaries and whitespace pass. New executor tests verify publication
failure, preserved bytes, quarantine and rejected retries; wiring guards verify required
throwing batch interfaces, no individual setter loop and post-promotion call order.
Added an Apple Kotlin/Native corrupted-settings publication test, **not executed or
compiled here**. Apple protocol/bridge ABI execution remains pending; no Swift/Xcode
build was initiated. Logs: `/tmp/settings-pub-{domain,sandbox,python}.log`.

### Chunk 2 — combine promotion and credential publication under common ownership

Moved settings publication inside VaultPersistenceExecutor.commit as an optional explicit
capability for transactions that change credentials. Common invokes it only after its
verified promotion returns saved; conflict, invalid candidate, backup failure and failed
promotion/readback never call publication. Publication failure returns RECOVERY_REQUIRED
and quarantines the same persistence owner while preserving both files. Removed the public
standalone publication entry point from IosVaultPersistence and Swift PersistenceAdapter;
there is no longer an externally callable publish-before-promotion path at that surface.

Apple create/rekey now pass the required throwing batch as a capability into writeEncrypted
and the combined commit, rather than sequencing a separate publication call afterward.
Ordinary save and explicit conversion pass no publication because they do not change
credentials. Removed the intermediate standalone native publication bridge method; the
remaining adapter converts a synchronous optional closure to VaultSettingsPublication.
Common retains current/previous key authentication, expected-current conflicts, pending
checks and authenticated rollback verification. No weaker JVM executor was substituted.
The callback is operation-scoped and is not stored by the common executor.

Revised executable tests exercise publication only after exact promotion readback, no
publication on failed initialization or corrupt promotion, callback failure preserving
promoted/rollback bytes, quarantine and no retry effects. Updated the Apple Kotlin test
to enter through real combined commit; Apple compile/runtime remains pending. Results:
**316/316 common/JCA/JVM** (explicit persistence suite included), all sandbox checks,
**928 Python checks OK (2 skipped)**, boundaries and whitespace pass. Logs:
`/tmp/settings-transaction-{domain,sandbox,python}.log`.

This supersedes the preceding slice's caller-order limitation for promotion/publication.
It does not complete create/rekey ownership: password authentication, credential staging,
candidate construction and native model orchestration still live in Swift PasswordVault
and remain deletion targets. No Swift/Xcode builds were initiated.

### Chunk 2 — Apple stored-password verification uses common credential policy

Deleted Swift PasswordVault.deriveSessionKey's KDF switch, derivation branches and native
verifier comparison. It now converts stored settings and calls the required
VaultCryptoProvider.authenticateCredentials capability; SharedVaultCrypto forwards to
IosVaultCrypto, which executes common VaultPasswordCredentials with Apple derivation
capabilities. No default provider/fallback was added. Wrong verifiers return nil and map
to authenticationFailed; invalid parameters/unknown algorithms/derivation errors map to
corrupt. Existing settings defaults and file format selection remain unchanged.

The Apple capability uses existing VaultCryptoEngine primitives and common Argon2id;
shared credential policy owns algorithm selection, parameter bounds, output split,
constant-time verifier comparison and credential destruction on rejection. Swift
conversion destroys returned Kotlin credential handles and clears bridge byte arrays.
Native projected credentials are still Swift values, not a claim of physically wipeable
immutable copies. Settings decoding/default projection and provisioning remain native
and are further cutover targets; no transitional second verifier was retained.

Validation: **316/316 common/JCA/JVM tests** including existing password-policy vectors
and the explicit persistence suite; **929 Python checks OK (2 skipped)**, boundaries and
whitespace pass. New source guards enforce native switch/comparison deletion and actual
common delegation. Added an Apple Kotlin test for the independent PBKDF2 verifier vector,
wrong password, unknown KDF and invalid iterations: **not compiled/executed on Apple here**.
This slice changes Apple capabilities, not JVM runtime behavior; no new sandbox pass or
Apple ABI verification is claimed. No Swift/Xcode builds were run. Logs:
`/tmp/apple-credentials-{domain,python}.log`.

### Chunk 2 — fresh credential provisioning policy moves to common

Added VaultPasswordProvisioning as the common fresh-password policy owner, with explicit
entropy and VaultPasswordCredentials execution capabilities. It fixes the existing writer
policy (16-byte salt, Argon2id 65536 KiB / 3 / 4), stages the exact padded URL-safe settings
snapshot, and returns a destroyable key owner. It cannot publish settings or write a file.
Owned entropy and verifier temporaries are cleared on success/failure; failed derivation
returns no staged result. VaultPasswordCredentials continues to clear raw KDF output.

Deleted Apple PasswordVault's native salt generation, KDF parameter selection, derivation,
Base64 encoding and per-field credential-settings assembly. Its remaining provisioning
helper delegates through the required VaultCryptoProvider capability and copies the common
snapshot into the operation's in-memory settings target. SharedVaultCrypto converts map
values and destroys the common key handle after copying; IosVaultCrypto wires the common
owner to existing entropy/derivation capabilities. No default implementation or fallback
was introduced. Existing create/rekey promotion-gated batch publication remains unchanged.
The Swift key copy remains a native value, not a zeroization guarantee.

Common tests verify the exact settings/encoding and parameters, entropy call count,
independent key copies, repeated destruction, invalid entropy/password rejection and
salt cleanup after derivation failure. Registered the new production source in the sandbox
core list. Added an Apple Kotlin provision/authentication round-trip test (unexecuted).
Validation: **319/319 common/JCA/JVM**, **930 Python checks OK (2 skipped)**, all sandbox
checks, boundaries and whitespace pass. Logs: `/tmp/password-provision-{domain,python,sandbox}.log`.
No Swift/Xcode builds were initiated; Apple Kotlin compilation/ABI/runtime remain pending.

This is not full Apple vault cutover: settings decoding/default projection, native entry
models and create/rekey/open/save orchestration remain deletion targets. The new owner is
currently wired into Apple provisioning, not a claim that all platform provisioning
callers have converged on it.

### Chunk 2 — stored credential decoding and defaults move to common

Added VaultStoredPasswordCredentials, wired through IosVaultCrypto.authenticateSettings.
The common owner decodes salt/verifier, normalizes KDF names, applies missing-field defaults,
and delegates once to VaultPasswordCredentials. Missing/empty/invalid metadata, unknown KDFs
and invalid explicit parameters throw; only a valid record with a mismatched verifier returns
null. URL-safe and standard Base64, omitted padding and partial padding retain the previous
reader normalization. Decoded temporary arrays are cleared in finally blocks, including a
failure while decoding the second field. Encoded immutable metadata strings are not claimed
to be physically wiped. A bounded encoded input prevents unbounded decoder allocations.

Deleted Swift deriveSessionKey's decoding, KDF normalization and parameter defaults. Native
code now snapshots the six relevant optional settings without interpreting them, and maps
shared null/error outcomes to authenticationFailed/corrupt. Replaced (rather than retained)
the Swift authenticateCredentials provider surface with authenticateSettings; the adapter
only checks integer representation, converts dictionaries, and copies/destroys the returned
common credential handle. No fallback verification route was added.

Added five common behavioral tests covering absent/blank KDF, defaults, explicit parameters,
unpadded/URL-safe metadata, immutable input snapshots, malformed/missing metadata, invalid
explicit iterations and wrong-verifier no-retry behavior. Updated source guards for common
production wiring and native policy deletion; added an Apple Kotlin known-vector stored
settings test, **not compiled/executed here**. Validation: **324/324 common/JCA/JVM**,
**930 Python checks OK (2 skipped)**, all sandbox checks, boundaries and whitespace pass.
Logs: `/tmp/stored-password-{domain,python,sandbox}.log`. No Swift/Xcode builds were run.

This supersedes the preceding slice's remaining-default-projection gap for legacy password
unlock. It is still not full vault-engine adoption: native settings snapshot acquisition,
container/header operations, model conversion and vault lifecycle orchestration remain;
other platforms have not all adopted the new stored-settings/provisioning owners. Apple
compilation, exported bridge ABI and runtime verification remain pending.

### Chunk 2 — self-contained container password derivation uses common policy

Deleted VaultContainer.deriveKey's native KDF branch and credential-layout selection. The
required VaultCryptoProvider.deriveContainerKey capability now forwards the exact header
bytes to IosVaultCrypto, which uses VaultPasswordCredentials.deriveDescriptor and destroys
the intermediate credential handle after copying the key. Swift's public password-input
error mapping remains unchanged. Existing callers, including container open and password
unlock, use this route without an alternative native derivation path.

VaultProtocol.vaultDescriptor validates an exact isolated 40-byte descriptor using the
same checkedVault policy as full-file parsing. This avoids inventing a container length
or trusting a caller's unpacked KDF fields. Full-container size validation still belongs
to the full-file parser before decryption; a descriptor alone is not proof of a valid
file or successful authentication. Common derivation never consults sidecar settings.
No format or resource-policy relaxation was introduced.

Added two common tests covering both KDF layouts, borrowed input preservation, raw-output
cleanup and malformed descriptor rejection before any provider call (magic/version/KDF/
reserved byte/parameters/truncation/trailing bytes). Added an independent PBKDF2 vector
Apple Kotlin bridge test, not compiled/executed here. New source guards enforce the common
production call and deletion of native KDF selection. Validation: **326/326 common/JCA/JVM**,
**931 Python checks OK (2 skipped)**, all sandbox checks, boundaries and whitespace pass.
Logs: `/tmp/container-credentials-{domain,python,sandbox}.log`. No Swift/Xcode builds ran;
Apple Kotlin/Native compilation, ABI and runtime verification remain pending.

Remaining chunk-2 work includes native container framing/sealing/open orchestration,
settings-to-header construction and vault lifecycle/model orchestration. This change
removes one concrete native owner; it does not certify full vault-engine cutover.

### Chunk 2 — settings-to-header construction moves to common

Added VaultPasswordSettings as the common metadata decoder/default projector shared by
stored credential authentication and settings-to-descriptor construction. The latter
uses VaultProtocol.makeVaultHeader, requiring a 16-byte salt and valid descriptor policy;
legacy verifier authentication retains its historical salt range. PBKDF2 descriptors
continue to normalize unused Argon fields to zero. Missing fields retain existing reader
defaults; explicit invalid values never silently select defaults. Header construction
requires no verifier and is not password authentication. Decoded temporary salt is cleared.

Deleted VaultContainer.fromSettings's native Base64 decoding, KDF normalization, defaults,
validation and header construction. It now snapshots relevant optional settings and calls
a required shared headerFromSettings capability through VaultCrypto/SharedVaultCrypto to
IosVaultCrypto. Updated all three production call sites (create, rekey, explicit conversion)
and their source guards. The superseded fromSettings overload/default native policy route
was removed, not retained as a fallback. Stored authentication now reuses this metadata
policy rather than carrying a second decoder/default implementation.

Added five common tests: exact independent PBKDF2/Argon descriptor bytes, defaults and
normalization, explicit parameters, invalid metadata/parameters, independent returned
buffers, input preservation and verifier irrelevance. Added an Apple Kotlin bridge test
for defaults/rejection (not compiled/executed here). Validation: **331/331 common/JCA/JVM**,
**932 Python checks OK (2 skipped)**, all sandbox checks, boundaries and whitespace pass.
Logs: `/tmp/settings-header-{domain,python,sandbox}.log`. No Swift/Xcode builds were run;
Apple Kotlin/Native compilation, exported bridge ABI and runtime evidence remain pending.

This closes the native settings-to-header policy gap identified in the preceding slice,
not all chunk-2 work. Container framing/sealing/open orchestration and native vault
lifecycle/model orchestration remain deletion targets; existing native protocol oracle
implementations elsewhere were not changed or certified by this slice.

### Chunk 2 — container framing and key-based crypto move to common

Added VaultContainerCrypto, wired into IosVaultCrypto and the required VaultCryptoProvider
openContainer/sealContainer capabilities. Common owns full-file/descriptor validation,
key-layout checks, plaintext size bounds, nonce acquisition, header AAD, framing and exact
ciphertext assembly. Open uses the full-file parser (not isolated-descriptor acceptance).
Operation results expose stable format/key/input/crypto failure categories for native error
projection and explicitly destroyable byte output; no failure returns plaintext. Borrowed
inputs remain unchanged. Nonce, AAD and encrypted temporary buffers are cleared on the
normal and exceptional paths; output copies remain the caller's destruction responsibility.

Deleted Swift VaultContainer.openWithKey/seal's framing, KDF-dependent key checks, nonce
generation and AAD/byte assembly. These now forward to the required shared capability.
Removed their protocolPolicy arguments/defaults and updated production and test callers;
there is no retained native crypto fallback. SharedVaultCrypto converts buffers, maps shared
failures to the existing public errors, and destroys result handles after copying output.
Password-based open still orchestrates descriptor parsing/key derivation/open calls in
Swift, but those policy/crypto steps individually execute in common. Native header oracle
and header property projections elsewhere were not deleted by this slice.

Added three common tests for exact framing, output ownership/destruction, input preservation,
bounds, wrong layouts, pre-provider rejection and exceptional cleanup. Added JCA-backed
round-trip/authentication tests for both KDF key layouts: header-salt, nonce, ciphertext,
tag and wrong-key tampering all reject without plaintext. Added an Apple Kotlin bridge
round-trip/tamper test (unexecuted). Source guards enforce production wiring and native
framing deletion. Validation: **335/335 common/JCA/JVM**, **933 Python checks OK (2 skipped)**,
all sandbox checks, boundaries and whitespace pass. Logs:
`/tmp/container-crypto-{domain,python,sandbox}.log`. No Swift/Xcode builds were run; Apple
Kotlin/Native compilation, exported bridge ABI and runtime validation remain pending.

Remaining chunk-2 work includes password-open/lifecycle orchestration, native entry/model
handling and deletion of remaining native protocol oracle implementations. This is not
full vault-engine cutover or evidence of all-platform adoption of the new container owner.

### Chunk 2 — password unlock routing/authentication/decryption moves to common

Added VaultPasswordOpen, wired through IosVaultCrypto.openPassword and the required
VaultCryptoProvider.openPassword capability. Common now chooses authoritative container
metadata versus legacy sidecar credentials, derives/authenticates credentials, decrypts,
and returns a destroyable result with both key and plaintext only on success. Container
parse/authentication failures never fall back to legacy settings. Intermediate credential
handles and untransferred key/plaintext arrays are cleared. Returned plaintext is authenticated
bytes, not yet a validated entry document or an activated session.

Deleted PasswordVault.open's native container/legacy branch, derive/decrypt sequencing and
entire deriveSessionKey helper. Swift retains the storage lock, file existence/read and
public empty-password handling, snapshots optional settings, then converts authenticated
plaintext to native models. Removed the now-unused Swift authenticateSettings provider
surface/adapter instead of retaining a separate credential-check route. Hardware/key-based
open and backup-container password helpers remain separate native orchestration targets.

The bridge preserves wide native integer settings as Long until Kotlin selects the format:
container opening ignores sidecars, even out-of-Int-range values; only the legacy route
requires representable parameters. This prevents irrelevant damaged sidecars from blocking
a valid self-contained container. Settings snapshot acquisition and native immutable key/
plaintext copies remain host responsibilities, not physical-zeroization guarantees.

Added JCA-backed production-owner tests for legacy golden-file opening, result destruction,
independent output copies, unchanged borrowed ciphertext, wrong password, missing settings,
container-sidecar independence, header tampering and no fallback after failure. Added an
Apple Kotlin bridge test including Long.MAX_VALUE sidecar independence (unexecuted).
Updated source guards enforce actual combined-owner wiring and native helper/branch removal.
Validation: **337/337 common/JCA/JVM**, **933 Python checks OK (2 skipped)**, all sandbox
checks, boundaries and whitespace pass. Logs: `/tmp/password-open-{domain,python,sandbox}.log`.
No Swift/Xcode builds were run; Apple Kotlin/Native compilation, ABI and runtime validation
remain pending. File/model/lifecycle orchestration and native protocol oracle deletion
still prevent a full chunk-2 completion claim.

### Chunk 2 — delete native protocol implementation and default paths

Deleted NativeVaultProtocolAdapter outright, plus VaultContainer.nativeHeader /
nativeCheckedHeader and EncryptedBackup.nativeParse. VaultProtocolAdapter is now only a
required capability, with no default constructor path in PasswordVault, VaultContainer or
EncryptedBackup. Explicit policy now also flows through openEntries to its delegated open.
Updated all affected app/test callers to supply SharedVaultProtocolAdapter, including the
existing kit test files that already run inside the app test target. No replacement Swift
parser, compatibility oracle or default/fallback was added. Header property projections,
format constants and legacy PBKDF2 backup writing are separate remaining native concerns.

Reworked shared-adapter tests to compare headers and routes directly with the independent
portable-vault-protocol corpus, not a second Swift implementation or a self-comparison.
Removed the duplicate backup-writer oracle comparison; retained shared framing assertions,
existing independent golden-byte tests and wrong-route/password/version/tag rejections.
Strengthened backup corpus assertions for lanes and salt. Updated source guards forbid the
deleted implementation/helper names and all VaultProtocolAdapter default parameters.

Because existing tests now enter through the required shared bridge, preserved the public
backup parser error taxonomy there: shared SIZE -> truncated (oversize is rejected by count),
VERSION -> unsupportedVersion, legacy PARAMETERS -> unsupportedIterations, Argon PARAMETERS
-> invalidParameters. This is error projection using common parse outcomes/isBackup, not a
new native parser. Existing golden error-category tests now use the shared adapter explicitly.

Validation: **337/337 common/JCA/JVM**, **934 Python checks OK (2 skipped)**, all sandbox
checks, boundaries and whitespace pass. Source-reviewed argument labels/order and rescanned
all affected qualified call sites for explicit policy. Logs:
`/tmp/protocol-deletion-{domain,python,sandbox}.log`. These are not Swift compilation or
Apple ABI/runtime evidence. No Swift/Xcode builds were run, per the user constraint.

This closes the prior slice's native protocol-oracle deletion gap. Chunk 2 still is not
complete: native file/model/lifecycle and password-backup orchestration remain, and the
cumulative Apple capability changes still need Apple Kotlin/Native/export/runtime evidence.

### Chunk 2 — plaintext-only password opening for vault-copy restore

Added VaultPasswordOpen.openContainer, a container-only operation that validates the full
file before deriving credentials, invokes the existing shared password-open owner with no
sidecar settings, and destroys its key-bearing result before returning plaintext-only
output. Non-container/truncated data is rejected rather than routed to legacy credentials.
Wrong passwords/tampered authenticated components return no plaintext; callers explicitly
destroy the returned byte owner. File validation retains precedence over empty-password
validation for this explicit container API, matching the preceding header-first helper.

IosVaultCrypto.openContainerPassword now exposes this plaintext-only result. Deleted
VaultContainer.deriveKey and its native derive-then-open password sequencing; VaultContainer
open now forwards one required capability. Removed the superseded deriveContainerKey
capability from Swift and Kotlin's Apple facade, not retained as an alternative key-export
route. Updated both backup restore routes and app/kit test callers; container password-open
no longer accepts a separate protocol-policy argument. Error projection remains native;
format/derivation failure maps to corrupt and wrong password to authenticationFailed.
Other password-open callers that actually need a session key retain their separate shared
key-bearing result. Backup container opening no longer copies the derived key into Swift.

Added JCA-backed plaintext-only opening against both independent Argon2id and PBKDF2
container vectors, wrong passwords, header-salt tampering, truncation, legacy-file rejection,
input preservation and output-copy/destruction checks. Replaced the obsolete Apple direct
key-export test with a plaintext-only independent-vector test (unexecuted). Updated source
guards require the combined common route and forbid the removed native key derivation API.
Validation: **338/338 common/JCA/JVM**, **934 Python checks OK (2 skipped)**, all sandbox
checks, boundaries and whitespace pass. Logs: `/tmp/vault-copy-open-{domain,python,sandbox}.log`.
No Swift/Xcode builds were run; Apple Kotlin/Native compilation, ABI and runtime evidence
remain pending. Native file/model/lifecycle orchestration and non-vault-copy backup crypto
orchestration remain; this is not a full chunk-2 completion claim.

### Chunk 2 — ordinary encrypted-backup password decryption moves to common

Added BackupPasswordOpen, wired through IosVaultCrypto and the required openBackupPassword
capability. Common validates password/size/header policy, selects Argon2id versus historical
PBKDF2 once, derives the key and authenticates/decrypts the body. Container and LinSCP inputs
are explicitly rejected by this owner, not interpreted as legacy backup headers. Historical
PBKDF2 read ceilings and backup-specific header/error categories remain distinct from vault
credential policy. Failure returns no plaintext; key, salt and encrypted temporaries are
cleared. Successful output uses an explicit destroyable/copying byte owner.

Deleted EncryptedBackup.open's Swift KDF switch, parameter projection into derivation,
key-lifetime loop and decrypt sequence. The remaining ordinary-backup branch makes one
required shared call, converts authenticated bytes to UTF-8 and clears its native plaintext
buffer. SharedVaultCrypto only converts inputs/results and projects errors to existing
invalidPassword/tooLarge/truncated/unsupportedVersion/unsupportedIterations/invalidParameters
or authenticationFailed categories. There is no native decrypt fallback. The outer
container/LinSCP route dispatch, UTF-8/native-model conversion and backup writers remain
separate orchestration/deletion targets; this slice does not claim their cutover.

Added JCA-backed tests for the independent current Argon2id vector, legacy golden backup,
wrong password, nonce/ciphertext/tag tampering, output copies/destruction, borrowed input
preservation and malformed size/version/parameter/password rejection categories. Added an
Apple Kotlin independent-vector/wrong-password bridge test (unexecuted). Source guards
require production delegation and forbid native backup KDF/key orchestration in open.
Validation: **340/340 common/JCA/JVM**, **935 Python checks OK (2 skipped)**, all sandbox
checks, boundaries and whitespace pass. Logs: `/tmp/backup-password-{domain,python,sandbox}.log`.
No Swift/Xcode builds were run. Apple Kotlin/Native compilation, exported bridge ABI and
runtime evidence remain pending; native file/model/lifecycle orchestration still prevents
full chunk-2 completion.

### Chunk 2 — fresh backup writing adopts the existing common writer

Wired Apple manual export's sealWithFreshParameters to the existing common
EncryptedBackupWriter(VaultBackupEncryption(engine)), already used by shared automatic
backup. Deleted Swift's fresh salt/nonce acquisition, default parameter selection and
native deterministic-writer sequencing from that path. Removed its protocolPolicy argument
and updated manual-export/test callers; there is no parallel fresh writer or fallback.
The common owner controls current OOTP header construction, entropy, derivation, encryption,
framing and temporary-buffer cleanup for both paths.

Added typed common password/size validation failures and a nonthrowing sealResult output
owner for the Apple boundary. Existing throwing seal remains the automatic-backup API, not
a native compatibility implementation. Both enter the same writer algorithm. Invalid
password/size project to existing public errors; capability failures project to crypto
failure. Result outputs copy at the boundary and support explicit destruction. Mutable
intermediates are cleared; immutable password/document strings retain existing limitations.

Added checked-result tests for independent output copies, repeated destruction, pre-entropy
password/size rejection and entropy/derivation/sealing failure categories with no output.
Existing writer tests still cover exact framing/parameters, exceptional cleanup and the
independent Argon2/AES-GCM vector. Added an Apple Kotlin fresh-write/read round-trip test
(unexecuted). Validation: **341/341 common/JCA/JVM**, **936 Python checks OK (2 skipped)**,
all sandbox checks, boundaries and whitespace pass. Logs:
`/tmp/fresh-backup-{domain,python,sandbox}.log`. No Swift/Xcode builds were run; Apple
Kotlin/Native compilation, exported bridge ABI and runtime evidence remain pending.

Remaining native backup concerns include explicit deterministic/legacy writer helpers,
outer route dispatch and UTF-8/model projection. Native vault file/model/lifecycle
orchestration still prevents full chunk-2 completion; this slice does not certify cutover.

### Chunk 2 — delete test-only deterministic Swift backup writers

Source inspection confirmed EncryptedBackup.sealArgon2id and legacy seal were called only
by tests after fresh export adoption. Deleted both production Swift APIs and their
big-endian framing helper rather than creating shared compatibility APIs to support obsolete
native tests. No production export feature was removed: current manual/automatic writing
already uses EncryptedBackupWriter, and legacy backup reading remains supported.

Moved deterministic golden-byte evidence into Kotlin/JCA: current Argon2id uses the real
common writer with injected fixture entropy and compares the entire original golden file;
legacy PBKDF2 verifies historical full-key derivation/framing in test code only. No legacy
writer was added to common production. Swift golden-reader checks remain. The app policy
writer/tamper test now exercises the actual shared fresh writer, not a deterministic native
API. Updated stale source guards to require shared delegation and reject native KDF calls.

Validation: **342/342 common/JCA/JVM**, including both full golden-file byte comparisons;
**937 Python checks OK (2 skipped)**, all sandbox checks, boundaries and whitespace pass.
Logs: `/tmp/writer-deletion-{domain,python,sandbox}.log`. No Swift/Xcode builds were run;
Apple Kotlin/Native compilation, bridge ABI and runtime verification remain pending.

Remaining native backup work includes outer route dispatch, pre063 SHA-256/decrypt sequencing
and UTF-8/model projection; vault file/model/lifecycle orchestration also remains. This
closes deterministic/legacy native-writer deletion, not full chunk-2 completion.

### Chunk 2 — explicit pre-0.6.3 backup decryption moves to common

Added BackupPasswordOpen.openPre063 and wired the required Apple openPre063Backup capability.
Common validates password and explicit historical-route eligibility using VaultProtocol,
encodes the password, hashes it with SHA-256 and authenticates/decrypts once. It clears the
encoded password and key on success/failure; failure returns no plaintext. The existing
ordinary-backup open method never invokes this historical route. Container/current-OOTP
headers and too-short input cannot enter its crypto execution. Historical selection
semantics remain explicit; there is no authentication-failure fallback.

Deleted EncryptedBackup.openSelected's native pre063 password guard, hash, key-lifetime loop
and primitive decrypt sequence. Its pre063 case now forwards one shared operation. Swift
still dispatches the outer route and projects UTF-8/models; SharedVaultCrypto only converts
buffers, maps stable failures and destroys result handles. No native fallback was retained.

Added JCA-backed opening against the independent historical andOTP fixture, wrong password,
nonce/ciphertext/tag tampering, input preservation, output copies/destruction and rejection
by ordinary backup opening. Added provider probes proving modern/truncated inputs reject
before hashing and password/key temporaries clear after primitive failure. Added an Apple
Kotlin bridge round-trip/rejection test (unexecuted). Validation: **344/344 common/JCA/JVM**,
**938 Python checks OK (2 skipped)**, all sandbox checks, boundaries and whitespace pass.
Logs: `/tmp/pre063-{domain,python,sandbox}.log`. No Swift/Xcode builds were run; Apple
Kotlin/Native compilation, bridge ABI and runtime validation remain pending.

Remaining work includes native outer backup dispatch/UTF-8/model projection and vault
file/model/lifecycle orchestration. This closes the historical native key/decrypt sequence,
not full chunk-2 completion.


### Refreshed chunk 1 — source ownership checklist at 150d72fb

Added `shared-ui-completion-checklist.md` as the current work ledger. Source-reviewed
Apple vault/backup/shared adapter call chains, Android EntryPersistence/DatabaseHelper,
core PasswordVault/desktop state, hardware command hosts and settings publication.
Separated completed crypto/credential/protocol deletions from remaining transaction,
state, lifecycle, dispatch and model ownership. Each work row names common targets,
production callers, deletion targets and behavior/failure gates; UI action families
include an explicit identifier-level inventory gate for the presentation cutover.
Marked the old baseline historical and corrected this page's stale source summary.
Documentation only: no new platform execution, CI status query or native build claimed.
Refresh validation: **938 Python checks OK (3 skipped)**, boundaries, four-document local
link-target checks and whitespace passed; no application code changed.

### Chunk 2 — common Apple create/rekey transactions and normal-save preparation

Added VaultPasswordOperations, composed from existing common provisioning/password-open/
container/protocol owners and the same VaultPersistenceExecutor instance used for all
IosVaultPersistence commit/backup/restore calls. Common owns initialize admission, password
validation, old-password authentication, credential staging, candidate preparation,
expected-current capture, authenticated backup/promotion and post-readback settings
publication. Only successful rekey returns a destroyable new-key result; create exports no
key. Failure releases temporary credential/key/plaintext/candidate buffers. Publication or
ambiguous durable-write failures preserve files and block subsequent ordinary operations
through the shared executor's quarantine. A changed expected-current file rejects without
publication or an automatic rollback overwrite. Normal save preserves legacy/container
format and delegates verification/promotion to that same executor.

Apple PasswordVault now encodes input entries and delegates create/save, or delegates rekey
and converts the returned common document/key into native models. Deleted CredentialSettings,
its native provisioning helper, create/rekey phase sequencing and writeEncrypted. Removed
the now-unused Swift provisioning DTO/provider method/adapter. The new settings bridge only
executes one required throwing batch; native callbacks cannot sequence transaction phases.
File/model conversion and platform synchronization remain native and are not completion
claims. This is not full convergence with Android DatabaseHelper or JVM phase-port owners.

Tests: operation-owned create/rekey/save, wrong password, exact rollback preservation,
publication-after-readback, invalid input, changed expected-current conflict, backup failure,
ambiguous promotion, shared quarantine across operations, no key transfer on failure,
independent key copies/destruction, legacy-save format preservation and real Argon2/JCA
create/rekey plus published-settings authentication. Added an unexecuted Apple Kotlin
whole-create/corrupt-plist/quarantine bridge test. Updated source guards require common
production calls and deletion of native staging/candidate construction, not old call order.

Validation: **352/352 common/JCA/JVM**, **939 Python checks OK (2 skipped)**, all sandbox
checks, boundaries and whitespace pass. Logs: `/tmp/vault-operations-{domain,python,sandbox}.log`.
No Swift/Xcode builds were run; Apple Kotlin/Native compilation, exported bridge ABI and
runtime verification remain pending. Chunk 2 remains incomplete: native key-open/file/model,
snapshot/conversion orchestration and Android/core contract convergence remain tracked in
the refreshed completion checklist. No whole-vault/UI completion is claimed.

### Chunk 2 — common password/key file opening and exact snapshots

Extended VaultPasswordOperations with file-backed password open, key open and snapshots.
Password/key reads and authenticated document validation now run through VaultOpenExecutor;
password key transfer happens only after a complete valid UTF-8 entry document succeeds.
Missing, read failure, corruption and authentication failure remain distinguishable.
Container opening ignores irrelevant sidecars, including out-of-Int-range parameter values;
legacy parameters are checked only on their actual route. Reads never write or repair files.

Snapshot uses VaultSnapshotExecutor rather than duplicating its framing/document policy:
only a self-contained authenticated valid-document container can escape, as its original
bytes, with copying/destruction semantics. Legacy files, wrong keys, malformed documents
and read errors yield no ciphertext output. Snapshot error projection maps unavailable/
corrupt snapshots to the native invalid-input category and retains authentication/IO
categories. This tightens the former native snapshot's auth-only check by adopting the
existing common complete-document gate.

Wired all three operations through IosVaultPersistence/SharedPersistenceAdapter. Deleted
Swift PasswordVault's file-read/password-open orchestration, decrypt helper and snapshot
read/authenticate sequence. Removed the unused Swift byte-password-open provider method
and bridge. Swift still converts common document strings to platform entry projections,
and hosts still serialize the full operation; immutable native/key/document copies are
not claimed physically wipeable. The byte-password-open common owner remains a composition
component for vault-copy restore/rekey, not a native fallback path.

Tests cover container/legacy key opening, no writes, missing/read failures, wrong keys,
malformed authenticated documents, exact snapshot identity, independent output copies,
repeated destruction, legacy snapshot rejection and no output on failure. Password-file
tests verify ignored damaged sidecars and no key/document publication after malformed
authenticated plaintext. Added an unexecuted Apple key-open/snapshot bridge test.
Validation: **356/356 common/JCA/JVM**, **940 Python checks OK (2 skipped)**, all sandbox,
boundaries and whitespace pass. Logs: `/tmp/key-open-snapshot-{domain,python,sandbox}.log`.
No Swift/Xcode builds ran; Apple Kotlin/Native/ABI/runtime evidence remains pending.
Explicit conversion, Android/core contract convergence and native model/lifecycle removal
remain; chunk 2 is still not complete.

### Apple compile follow-up — VERSION enum/importer collision

User-supplied Release arm64 compiler output establishes a Swift compile failure in
SharedVaultProtocolAdapter at `case .version`: the imported member resolves to the inherited
Objective-C `version()` function, not the intended Kotlin enum entry. Source review found
the same spelling in SharedVaultCrypto's backup-error mapping. This is executed compiler
evidence of a source/import boundary failure, not a runner-capacity or coordination issue;
the supplied excerpt does not establish the run's commit or a subsequent successful build.

Added `unsupportedVersion` Boolean projections to ProtocolHeaderResult and
BackupPasswordOpenResult. Both Swift adapters now test that unambiguous common projection
before their remaining error cases. No guessed importer-mangled enum name, `version()` call,
string-based enum mapping, Kotlin enum rename or parser/wire-policy change was introduced.
Common tests verify the projection against every failure and success, plus an actual
unsupported backup header; source guards forbid the ambiguous Swift case at both sites.

Validation: **358/358 common/JCA/JVM**, **941 Python checks OK (2 skipped)**, boundaries
and whitespace pass. Logs: `/tmp/version-projection-{domain,python}.log`. No Swift/Xcode
build or new native run was initiated. CI must rebuild the Kotlin framework with the new
result projections and recompile the app before this fix can be called Apple-verified.

### Coordination follow-up — supplied 350-test simulator execution

The user supplied a completed Kotlin/Native simulator run: 350 tests executed, two failed
(348 passed). Test compilation and linking completed. Both failures are in
AppleBackupCoordinatorTest: realLocalDirectoryCoordinationWritesVerifiesAndPrunes and
accessorExceptionFailsClosedAndCoordinatorCanBeReused. Foundation returns Cocoa 512 before
any accessor invocation; direct/canonical directory and direct-file probes all have zero
callbacks. The fixture is under simulator home and canonicalization changes no path.
Relocation/canonicalization therefore are not demonstrated remedies. The second test did
not reach its injected accessor exception, so this is not evidence that exception
containment itself failed. Other passing tests are evidence only for the revision tested,
not for the current uncommitted operation/export changes or Swift application compilation.

GitHub metadata inspected during follow-up: Kotlin Native run 46792460299, head 14732e6,
failed at simulator tests; its nonexpired artifact is kotlin-native-ios-validation
(artifact 15564991684). Artifact download failed with EOF at GitHub's redirected blob
storage endpoint in this environment. Consequently coordination-service-counts.json could
not be inspected and no service root cause or source fix is claimed. Obtain that sanitized
artifact to distinguish service connection/permission/registration/missing-item evidence;
zero counters would still not establish service health. No test bypass, uncoordinated IO
fallback, simulator relocation or speculative coordinator change was made. No new native
or Swift/Xcode build was initiated by this investigation.

### Active chunk 2 — explicit Apple conversion

The active plan's conversion slice is implemented: common `VaultPasswordOperations` now
prepares/authenticates conversion and uses verified persistence with expected-current and
exact rollback bytes. Apple forwards the whole operation and its manual Swift conversion
sequence is deleted. JVM's phase-port conversion and Android live database convergence are
still outstanding, not replaced by a weaker shared promoter. See the
[current ownership and evidence plan](shared-ui-completion-plan.md#current-production-ownership-source-review).
359 common/JCA/JVM and 942 Python checks (2 skipped) pass, as do sandbox, boundaries and
whitespace. No new Apple execution evidence or Swift/Xcode build; chunk 2 is still partial.

### Active chunk 2 — JVM read workflow convergence

Core PasswordVault password/key file opening and exact snapshots now delegate to common
VaultPasswordOperations, deleting native file/authentication routing and deriveSessionKey.
Common defers legacy settings IO until after selecting a legacy file; portable containers
remain readable with inaccessible sidecars. Primitive JCA execution and native model/key
projection remain capabilities. JVM mutation-owner convergence and Android's live database
route are still outstanding. See the active plan for precise scope and remaining gates.
Validation: 451 core/app sandbox-JVM tests, 359 common/JCA/JVM tests and 942 Python checks
(2 skipped) pass, as do boundaries and whitespace. No Apple/Swift build or device claim.

### Active chunk 2 — JVM mutation convergence and pending files

JVM create/rekey/save now delegate whole operations to common VaultPasswordOperations;
authenticated recovery uses the same verified executor. Native credential staging/provisioning
and writeEncrypted are deleted, as is the retired PasswordVaultTransaction phase owner.
Raw copy and conversion share the executor's admission/quarantine, and all mutation routes
now expose/check pending state. NIO no longer deletes interrupted staging on construction.
Verified recovery can clear quarantine; ordinary authentication cannot.

Validation: 453 core/app sandbox-JVM, 351 common/JCA/JVM (eight retired phase tests removed),
6 real NIO storage tests, 942 Python checks (2 skipped), boundaries and whitespace pass.
The active plan records commands/artifact paths and limits. Cancellable conversion and
Android live database convergence remain incomplete; no new Apple build/runtime evidence.

### Coordination follow-up — supplied 354-test execution

The latest user-supplied Kotlin/Native simulator log reports 354 executed tests, two failed
(352 passed). Test compilation/linking completed; the same two AppleBackupCoordinatorTest
cases fail with Cocoa 512 before any accessor invocation. Direct directory/canonical/file
probes all fail and fixtures are under simulator home. This is additional runtime failure
evidence, not evidence of an application Swift compile result or a fix to coordination.
The log excerpt supplies no commit identifier. GitHub metadata separately lists failed
run 46801051092 at 36bcceb; it does not verify the current uncommitted changes.

CI diagnostics previously saved only the sanitized service counters as an artifact. The
workflow now also prints that fixed-schema numeric summary in the job log, including a
collectionUnavailable marker if collection fails. Collection includes info/debug events
and a ten-minute window; raw events remain in a disposable temporary file, never echoed
or uploaded. Seven focused summary/workflow tests pass, as does whitespace validation.
This is an observability change, not a claimed runtime fix. The summary is diagnostic only;
zero counts do not prove service health. No test skip, fallback IO, production coordinator
change or new Swift/Xcode/native build was introduced by this follow-up. The service cause
remains unresolved pending collected evidence.

### Current chunk 2 — cancellable JVM conversion convergence

Core JVM conversion now delegates to VaultPasswordOperations and its verified admitted
commit. Deleted native conversion preparation and the separate VaultContainerConversion
phase owner/port. Cancellation before read, before backup and after verified backup is
preserved, now combined with expected-current conflict detection, candidate/current
authentication, pending checks and shared quarantine. Apple's existing conversion bridge
signature is unchanged. The active plan's follow-up supersedes its reviewed-base next step.

453 core/app sandbox-JVM tests, 347 common/JCA/JVM tests (five retired port tests replaced
by one parameterized real-crypto operation test) and 942 Python checks (2 skipped) pass;
boundaries and whitespace pass. Android live database/Keystore convergence is next and
remains unfinished. No new Apple/Swift build or runtime evidence; Cocoa 512 remains open.

### Current chunk 2 — Android live read cutover

DatabaseHelper.readVault now uses common VaultOpenExecutor file/key opening under the existing
journal recovery and lock. Common owns format selection/framing, authentication, strict UTF-8
and document validation; Android supplies opaque SecretKey-backed primitive execution and
native Entry projection. Device-only raw reads do not export the key or query portable size.
VaultPasswordOperations reuses the same framing helper for its key-open/snapshot routes.

453 core/app sandbox-JVM, 349 common/JCA/JVM and 943 Python checks (2 skipped) pass, plus
boundaries/whitespace. A real AndroidKeyStore/AtomicFile regression test was added but not
compiled/executed; no real Android provider IO claim is made. Android save/create/rekey,
journal/metadata recovery convergence and native execution gates remain outstanding.

### Current chunk 2 — Android normal-save ownership

Android normal save now delegates preparation/verification/promotion to the existing common
VaultPersistenceExecutor with an opaque SecretKey encryption capability. Byte-key Apple/JVM
save reuses the same owner. Deleted native normal-save candidate/header/promotion workflow;
format, exact-document verification, expected-current conflicts and pending checks are common.
Android's long-lived save quarantine is checked by the other writers' recovery gate; backup
now enters that gate too. Native create/rekey/journal/metadata recovery still remain to move.

453 core/app sandbox-JVM, 350 common/JCA/JVM, 944 Python checks (2 skipped), boundaries
and whitespace pass. Real opaque raw/container JCA operation tests were added. The Android
non-exportable-key device test now covers save, but was not compiled/executed. No Android
device or Apple/Swift build evidence is claimed; unresolved native gates remain unchanged.

### Android compilation follow-up — core capability visibility

User-supplied CodeQL autobuild output establishes a Kotlin INVISIBLE_REFERENCE failure in
DatabaseHelper: :app cannot construct the internal :core JvmVaultKeyDecryption adapter.
This is a source/module-boundary bug, not a reason to change CodeQL autobuild mode. The
combined sandbox source compilation did not reproduce Gradle module boundaries and missed it.

JvmVaultKeyDecryption is now explicitly public, as are JvmVaultKeyEncryption and
JvmVaultCryptoPrimitives, which the current Android save path also consumes across :core
and :app. No workflow/crypto policy moved back to Android and no visibility suppression or
friend-path workaround was added. These are intentional public JVM execution capabilities.

Added a separately compiled consumer fixture importing and constructing all three APIs.
Before the fix it failed with internal-access diagnostics for all three; after the fix it
compiles without friend paths. scripts/run-jvm-tests.sh now runs that module-consumer check
in addition to the combined compilation and behavior suite. This targeted visibility check
is not a full separate-module Gradle Android build or provider runtime test.

Validation: separate-module consumer passes, 453/453 core/app sandbox-JVM tests, 945 Python
checks OK (2 skipped), boundaries and whitespace pass. Logs: /tmp/vault-api-before.log,
/tmp/vault-api-jvm.log, /tmp/vault-api-python.log (ephemeral). Full Android variant/CodeQL
rerun remains required. No Swift/Xcode build was initiated.

### Android journal recovery execution — current branch follow-up

`JournalRecoveryExecutor` now owns UUID/framing/size validation, expected-live-ID and
committed-marker policy, promote/discard ordering, exact promotion readback and verified
journal removal. `DatabaseHelper.recoverPendingDatabaseLocked` delegates through primitive
file/preferences capabilities under the existing whole-operation lock; its native recovery
sequencing is deleted. Native metadata/reentrancy/quarantine flags still supply the blocked
gate until the full transaction owner is moved. Android includes pending `.new` files in
journal presence so interrupted staging cannot silently authorize a new operation.

This is pre-key-selection metadata reconciliation, NOT ciphertext authentication or session
activation. Marker equality alone never authenticates a vault. Returned journal, payload and
readback buffers are wiped. IO/allocation bounding remains a required port contract; common
also enforces the Android 16 MiB + framing allowance. UUIDs are validated in the canonical
lowercase representation emitted by the current transaction writer.

Evidence: five new common tests executed on JVM, covering ordering, marker/live-ID mismatch,
absent/blocked recovery, malformed/truncated/oversized journals, port failures, mismatched
promotion readback, retry and cleanup failure. Core/app sandbox suite: 453/453 plus separate
module API consumer. Python: 945 OK (2 skipped). Source boundaries/whitespace pass. These
are not AndroidKeyStore/AtomicFile execution or full Gradle variant evidence. No Swift/Xcode
build was initiated. Full common create/rekey metadata transaction ownership remains next;
native transaction flags and create/rekey preparation are intentionally not claimed complete.

### Common metadata publication phase — current branch follow-up

Android now delegates verified-candidate publication to `JournalTransactionExecutor`:
UUID framing, journal write/readback before metadata, commit callback classification,
marker acknowledgment, promotion through the recovery executor, and ambiguity quarantine.
The owner shares `saveAdmission` with normal saves. Native `transactionPoisoned` and
`metadataCommitInProgress` flags and the native publication sequence are deleted. A common
active flag blocks reentrant recovery/writers while metadata listeners run. Reset creates a
new transaction owner with the new admission gate after the existing destructive reset path.
A canceled callback with no matching marker retains the journal for startup discard; unknown
or contradictory acknowledgment never authorizes promotion. Publication/storage uncertainty
quarantines the common admission, including ambiguous stage writes and committed promotion
failures. COMMITTED recovery failures retain their distinct result for callers.

This is the metadata-publication portion, not full create/rekey ownership: Android still
loads/projects entries, preserves backup, checks downgrade and prepares/authenticates the
candidate. Those decisions must move to existing common crypto/operation owners next. The
common publication contract takes an already verified candidate; it is not a standalone
public ciphertext-validation or session-authority API.

Validation: all commonMain sources compile with JVM -Werror; nine focused recovery/transaction
tests pass (including callback reentrancy, stage verification, cancellation/unknown markers,
port failures and shared-admission quarantine). 453 sandbox JVM tests and separate consumer
check pass. Full Android provider/Gradle and Apple runtime evidence remains outstanding.

### Android create/rekey preparation — current branch follow-up

`DatabaseHelper.changeVaultEncryptionWithContainer` now supplies the initial serialized
document (initialize only), opaque old/new JVM key capabilities, copied descriptor bytes,
stores, UUID and metadata callback to `VaultPersistenceExecutor.changeKeyWithJournal`.
Native entry loading/detaching, backup sequencing, candidate encryption/authentication and
portable-to-raw downgrade decisions are deleted from this path, along with encryptedEntries.
Existing rekey documents are authenticated and preserved exactly instead of passing through
a native Entry round trip. Common validates initial documents, initialize conflicts, headers
and key sizes; verifies exact candidate plaintext; preserves/readbacks the prior ciphertext
backup; checks the live snapshot before and after backup; then invokes the common journal
publication owner. Missing-key and authenticated-read failure classifications remain available
to Android's result adapter. Failed candidate verification never publishes settings.

`VaultContainer.Header.bytes` is now a public owned copy so :app can pass framing to common
without exposing an internal :core descriptor. The separate-module API fixture exercises this
access as well as the opaque-key adapters; no friend-path workaround is used.

Evidence: 53 focused JVM common/JCA tests pass (crypto, persistence and journal suites), with
a new create/rekey regression covering initialization, old-key failure, authentic-but-wrong
candidate, backup corruption, changed live bytes during backup, successful raw-to-container
rekey, exact document preservation, downgrade rejection and buffer wiping. All commonMain
sources compile with JVM -Werror. 453 sandbox core/app tests plus separate consumer pass;
945 Python checks OK (2 skipped), boundaries and whitespace pass. Logs under /tmp/keychange-*
are ephemeral. No Gradle Android variant, device/provider or Swift/Xcode builds ran.

Chunk 2 is still incomplete: remaining Android conversion/snapshot/raw-backup/restore routes
and destructive reset need ownership and quarantine audit; interrupted AtomicFile behavior,
metadata listeners, AndroidKeyStore create/rekey, and restart recovery need device evidence.
The previous Apple Cocoa 512 runtime coordination failure is not resolved by this work.

### Android opaque snapshot and unused raw-copy deletion

Android `vaultSnapshot` now delegates to `VaultSnapshotExecutor.snapshotWithKey` under the
existing recovery gate/lock. The common owner requires a supported self-contained container,
opaque-key authentication, strict UTF-8 and a complete valid entry document before transferring
exact ciphertext to the caller. Failed snapshots clear owned buffers and never re-encrypt or
activate a session. This strengthens the former Android path, which authenticated ciphertext
but did not validate the plaintext document before exporting it.

Repository caller audit found no production callers for `DatabaseHelper.backupDatabase` or
`restoreDatabaseBackup`; both unused raw-copy APIs are deleted, not migrated or replaced.
Common create/rekey already owns authenticated backup preservation. Destructive reset and
explicit Android conversion remain separate audit/cutover tasks; deletion of an unused raw
restore function does not establish an end-to-end shared restore workflow.

Validation: 54 focused common/JCA JVM tests, including opaque snapshot success/legacy rejection,
authentication failure, malformed documents, exact transfer and failed-buffer clearing; 453
core/app JVM tests plus separate API consumer; 945 Python checks OK (2 skipped). The broader
scripts/kotlin-sandbox/run.sh also passes all checks. Its first run exposed stale reflection
fixtures for deleted native transaction flags; fixtures now target shared admission and active
transaction state, with nested fixture-state restoration. No production compatibility flags
were restored. Boundary and whitespace checks pass. No Android provider/device or Swift/Xcode
builds ran. Logs /tmp/snapshot-* are ephemeral; runtime/release gates remain open.

### Android explicit conversion — current branch follow-up

`DatabaseHelper.migrateToContainer` now delegates to `VaultPasswordOperations.convertWithSessionKey`
using its existing long-lived persistence executor/shared admission. Native conversion derivation,
sealing, backup and promotion sequencing are deleted. Android supplies settings values, declared
password-mode eligibility, the opaque current key, IO and cancellation capabilities; common
owns validation, deferred legacy settings selection, password authentication, descriptor creation,
exact document verification, rollback preservation, conflicts and promotion/quarantine.

The existing common conversion owner was extended rather than replaced: it corroborates the
supplied opaque session key against the exact password-authenticated plaintext, including the
already-portable no-op case. Device-only mode is rejected; no key export is needed for session
corroboration. Existing JVM callers retain the same common conversion behavior without a session
key. Common still performs initial/pre-backup/post-backup admission checks via its verified
commit path. Android's host-level preflight remains before recovery/key access.

`JvmVaultPasswordDerivation` is now intentionally public for the :app -> :core capability
boundary, exercised by the separately compiled consumer fixture. No visibility suppression,
friend-path workaround or native conversion fallback was added.

Evidence: 54 focused common/JCA tests pass, including wrong-session-key rejection for both
legacy conversion and portable no-op, password-mode rejection, and existing cancellation,
conflict/pending/backup/promotion failure coverage. 453 core/app JVM tests and separate-module
consumer pass; 946 Python checks OK (2 skipped); all broader sandbox checks, boundaries and
whitespace pass. Logs /tmp/conversion-* are ephemeral. No Android provider/device or
Swift/Xcode builds ran. Destructive reset and gate-bypass audit, device/restart/metadata-listener
interleavings, and Apple Cocoa 512 runtime diagnosis remain open; chunk 2 is not complete.

### Verified destructive reset and recovery-gate audit

Android destructive reset now uses common `VaultResetExecutor` under the existing session
lock/reset and whole-operation file lock. The old admission is quarantined before any IO
or callback and is never revived; fresh save/journal/reset owners are created only after
verified success. Common owns shortcut invalidation order, vault/backup/journal deletion,
per-file absence checks, pending-backup cleanup and final absence recheck. Android existence
ports include live, `.bak` and `.new` paths. Failure throws an incomplete-reset IOException
without recreating owners. Nested reset callbacks are rejected. Reset is also rejected during
active metadata publication so an outer transaction cannot resume into freshly reset owners.

Reset-specific hardware/biometric revocation now requires successful preference commit and
absence readback, instead of swallowing failures. Biometric ciphertext revocation is mandatory;
Keystore-key deletion remains defense in depth. PendingBackupOwner.clear now reports its
store's Boolean acknowledgment; Android reset checks it and marker absence. Other existing
callers may ignore this result, but destructive reset may not. No new Swift implementation
or Swift/Xcode build is involved; Kotlin/Native export/runtime evidence remains outstanding.

Gate audit: password-based portableRecoveryKey now reconciles pending recovery before key
derivation; initialization uses the common executor's pending-aware canInitialize rather
than native existence-only policy. Format probes remain advisory, not authentication/session
or write authority. Explicit conversion/snapshot/save/rekey already enter via recovery gates.
This audit is not proof of all host/session/adoption or provider interleavings.

Evidence: 56 focused common/JCA tests pass, including reset callback exclusion, pre-callback
quarantine, delete/existence failures, surviving sidecars, pending failure, retry and resurrection
checks. 453 core/app JVM tests and separate API consumer pass. Broad sandbox checks passed
after updating expected reset failure from platform-stub UnsupportedOperationException to
common incomplete-reset IOException; that run preceded the final nested-reset guard addition.
947 Python checks OK (2 skipped) before that final guard; boundary and whitespace checks pass.
No Android provider/Gradle or Swift/Xcode builds ran. Device restart/reset/metadata-listener
and Apple Cocoa 512 evidence remain blockers to chunk-2 completion.

### Android transaction instrumentation and required CI selection

Added `AndroidVaultTransactionDeviceTest` using unique cache files, private test preferences
and unique AndroidKeyStore aliases. Tests cover common create with a non-exportable provider
key; committed promotion failure retaining journal and shared quarantine; callback reentry
exclusion; fresh-owner restart-style reconciliation followed by authenticated open/save;
uncommitted journal discard preserving live bytes; and reset sidecar failure/retry. These
exercise common owners with real Android capabilities when run, not every DatabaseHelper
adapter. Fresh-owner reconstruction is NOT process-kill/service-restart evidence, and callback
reentry is NOT a real preference-listener scheduling test. Those remain separate gates.

The existing AndroidVaultReadDeviceTest was absent from the manual Compose/device CI filter.
Both it and the new transaction class are now selected by the existing API 28/Fdroid and API
36/Play device job, and all four methods are required by check_compose_device_results.py.
Missing/skipped/failing reports cannot pass that gate. Automatic-backup-only selection is
unchanged. No workflow was dispatched and no emulator/device run is claimed here.

Local evidence: all 32 instrumentation source files type-check against sandbox stubs after
using explicit JUnit imports and Context getter calls (also fixed in the older read test).
This is not a Gradle APK build or provider pass. The broader Kotlin sandbox now passes with
the final reset reentrancy guards included; 947 Python checks OK (2 skipped), boundaries and
whitespace pass. Logs: /tmp/transaction-instrumentation-final.log,
/tmp/transaction-sandbox.log, /tmp/transaction-python-final.log (ephemeral).
Chunk 2 remains blocked on actual Android CI/provider/restart/listener evidence and the
remaining cross-platform recovery gates; Apple Cocoa 512 is unresolved. No Swift/Xcode build.

### Production preference-listener instrumentation and expanded common regression

Added AuthenticationFlowDeviceTest.synchronousPreferenceListenerCannotRecoverOrInitializeDuringMetadataCommit.
It uses the existing production password-vault fixture and DatabaseHelper path, registers a real
SharedPreferences listener, and commits the transaction marker on Android's main thread so
notification is synchronous. Assertions require exactly one listener invocation, blocked nested
recovery/read/initialization and deferred Settings startup during publication, followed by Saved,
clean journal and successful authenticated read. The listener is unregistered before cleanup.
This is now a required case in the device XML results manifest, not an optional/skippable test.

Local validation: all 32 instrumentation sources compile against sandbox stubs. This does not
execute Android listener semantics; no emulator was started or workflow dispatched. Expanded
-Werror JVM compilation includes all commonMain/commonTest sources and the desktop JCA crypto,
persistence, automatic-backup credential and backup-session concurrency suites: **363/363 pass**.
947 Python checks OK (2 skipped), boundaries and whitespace pass. Logs:
/tmp/listener-instrumentation.log, /tmp/listener-domain.log, /tmp/listener-python.log (ephemeral).
Actual API 28/Fdroid and API 36/Play device execution, killed-process restart and Apple Cocoa 512
coordination remain open. No Swift/Xcode build was initiated; chunk 2 is not certified complete.

### Post-publication audit: journal-rekey backup uncertainty

Published implementation c80d2a4 on arena/5e99a915-offlineotp. Attempt to dispatch android.yml
for that branch failed with GitHub HTTP 403 Resource not accessible by integration; no Android
workflow run is recorded. Do not interpret local suites as provider evidence or retry dispatch
without resolving the Actions permission. No Swift/Xcode workflow was requested.

Further audit found journal-backed create/rekey used a separate backup-write/readback block
that returned BACKUP_FAILED without quarantining shared admission on uncertainty, unlike
commitWithKeys. It now reuses existing writeChecked and quarantines on any backup exception or
readback mismatch. The live vault remains authoritative and unchanged; no journal/settings
publication runs, but subsequent ordinary save/rekey/init admission is revoked for this owner.
No automatic retry clears the gate. The previous success-path test now explicitly authenticates
live bytes before simulating owner reconstruction after a deliberately failed backup.

New regression exercises backup failures before/after replacement, corrupt readback and read
exceptions. It verifies unchanged live bytes, zero journal/settings calls, no IO on blocked
retries, blocked save/rekey/initialize, and shared transaction admission. Expanded common/JCA
suite: 364/364; core/app JVM: 453/453 plus separate consumer; Python: 947 OK (2 skipped);
boundaries/whitespace pass. Logs /tmp/backup-quarantine-* are ephemeral. Device evidence and
Apple Cocoa 512 remain unresolved; chunk 2 is still open.

### Journal rekey post-backup pending-state boundary

Journal-backed create/rekey now rechecks pending state after verified backup, before the final
live-file read, and again before journal publication. This matches existing verified commits'
late admission checks. Checking before live reread matters for Android: AtomicFile.openRead
may discard `.new` evidence. Pending state must quarantine rather than be silently normalized
by a read. Added live/backup pending-after-readback modes to the shared uncertainty regression;
both return RECOVERY_REQUIRED, preserve live bytes, avoid metadata/journal calls and revoke
subsequent writes on the shared gate.

Added required Android device case
rekeyRejectsAtomicStagingDiscoveredAfterBackupBeforeReadingLiveAgain. It creates a real `.new`
sidecar after verified backup readback and requires the sidecar to survive rejection without
publication or live-byte replacement. It uses an AndroidKeyStore key and real AtomicFile when
executed. This is injected interruption evidence, not a killed-process test.

Validation: 364/364 expanded common/JCA, 453/453 core/app JVM plus separate consumer, 947 Python
OK (2 skipped), all 32 instrumentation sources stub-type-check, boundary/whitespace pass. Logs
/tmp/journal-pending-* are ephemeral. No emulator/device execution or workflow dispatch was
performed; prior Actions 403 remains unresolved. Chunk 2 and Apple Cocoa 512 gates remain open.

### Interrupted journal sidecars must precede AtomicFile reads

JournalRecoveryPort now exposes pending-write detection (false for sidecar-free capabilities).
Android reports journal `.new` and `.bak` sidecars. Common startup recovery refuses before
reading such a journal; publication refuses/quarantines before staging, after staging and
after readback if interrupted journal IO is reported. AtomicFile.openRead is therefore not
allowed to discard or restore sidecar evidence as an incidental part of journal parsing.
This is a fail-closed gate, not a sidecar repair algorithm or authenticated recovery. A valid
marker does not override unfinished journal staging; explicit diagnosis/reset remains required.

Common regression covers absent/present live journals with sidecars and pending state exposed
after staging, asserting no reads or metadata callbacks beyond the safe boundary and shared
quarantine. Required Android case interruptedJournalSidecarsAreRetainedWithoutAtomicReadNormalization
preserves exact live journal and `.new`/`.bak` bytes under a matching marker, without allowing
an AtomicFile read or promotion. Instrumentation ports implement the same pending capability.

Validation: 365/365 expanded common/JCA, 453/453 JVM plus separate-module API consumer, 947
Python OK (2 skipped), all 32 instrumentation sources stub-type-check, boundaries/whitespace
pass. Logs /tmp/journal-sidecar-* are ephemeral. Android instrumentation is NOT executed;
workflow dispatch permission, killed-process recovery and Apple Cocoa 512 remain open gates.
No Swift/Xcode builds or additional workflow dispatches were initiated.

### Chunk 3 start — desktop deletion proposal/commit/adoption boundary

On arena/6da044f0-offlineotp, extended the existing EntryCommitExecutor with deletion of a
validated common EntryModelSnapshot document. It stages the complete remaining document,
uses existing generation/revision admission, refuses nested commits and returns SAVED only
for a current post-write state. No second generic transaction engine was introduced.
DesktopVaultState.deleteEntry delegates proposal/commit sequencing to that owner, persists a
detached native projection, clears it afterward, and removes/destroys the live target only
following accepted completion. Its old native list-removal-before-persist proposal sequence
is deleted. Production EntryEditor continues through this wired delete path.

Desktop reports session generation, a saturating local revision, exact source document and
object/order consistency to commit admission. Projection/model changes invalidate admission;
lock/rekey or a replacement during callbacks cannot delete a new/current entry by an old
index. Revision exhaustion is fail-closed for this deletion route. Direct native mutable Entry
references and native EntryList remain broader ownership gaps: this is not an authoritative
common vault/model/session cutover, and it does not solve external mutate-and-revert histories
that bypass the host revision. Those references must disappear as common state takes over.
A stale successful disk write is rejected for adoption, not rolled back or reported as a
successful session mutation. Caller serialization remains required.

Validation: 366 common/JCA tests pass, including exact unknown-field lexeme preservation,
invalid/stale targets, failed/throwing writes and callback replay exclusion. Desktop/core/ui-model
separate compilation and headless suite: 467 total, 465 passed, 2 skipped; new production-path
tests cover detached projections and lock/rekey/replacement/metadata changes during deletion.
947 Python checks OK (2 skipped), documentation links, architecture boundaries and whitespace
pass. Logs /tmp/deletion-* are ephemeral. No Swift/Xcode or Android runtime builds ran.
Chunk 2 device and Apple runtime gates remain open. Next chunk-3 slice must move the remaining
counter/PIN/tag/thumbnail proposals and authoritative revisions/models, not declare native
rollback mutations shared because deletion now delegates.

### Chunk 3 next slice — explicit counter, tags and thumbnail proposals

The same EntryCommitExecutor now stages explicit HOTP counter, tag and thumbnail edits from
one complete validated common document. Tag cleanup and length limits, HOTP-only counters and
the native counter ceiling are checked before persistence; unchanged records keep their exact
lexemes. DesktopVaultState routes all three edits through one detached-projection path, and
EntryEditor.setTags plus DesktopEntryActions/Compose now hand the proposed entries to the
controller instead of a snapshot of temporarily mutated live state. The old rollback-by-
remutation sequences for these edits are deleted. Desktop reads the persisted detached
document back through the common codec and adopts only when it is byte-equivalent to the
proposal, preventing callback-altered proposals from being reported as saved.
A successful write that cannot be adopted is still rejected rather than rolled back.
Native EntryList, advance/counter auto-increment and mOTP PIN submission still use their
native mutation/rollback paths; they remain the next model-ownership work, together with
externally held mutable Entry references and UI serialization guarantees.

Validation: 367 common/JCA tests, desktop gate 469 total (467 passed, 2 skipped), Compose
host/seam typecheck plus 3 headless tests, 947 Python checks (2 skipped), boundaries and
whitespace clean. No Swift/Xcode or Android runtime builds. Chunk 2 gates stay open.

### Chunk 3 next slice — HOTP advance and mOTP PIN proposals

The shared CounterAdvance rule now owns the HOTP ceiling and next-counter step. Core
EntryUsage.advanceHotp, the Android caller and the common EntryCommitExecutor all use it
instead of re-deriving the bound. DesktopVaultState.advanceCounter and submitPin stage the
proposed counter/PIN through EntryCommitExecutor.advanceCounter/setPin, persist detached
entries and adopt only a current, readback-equivalent result. The previous native sequence
(mutate live, persist a snapshot, restore on failure) is deleted for these two operations.
A commit already in progress rejects nested advance/PIN commits without writing, and
lock/rekey/list replacement during persistence prevents adoption.

Still native, and not claimed as shared: the Compose PIN dialog's DesktopEntryTransaction
coordinator, the mutable EntryList and held Entry references, session generation details,
and Android/iOS session workflows. Extending the common owner to the dialog transaction and
then replacing native list/session ownership is the next slice; deleting that coordinator is
required rather than layering another abstraction over it.

Validation: 369 common/JCA tests, desktop gate 471 total (469 passed, 2 skipped), Compose
host/seam typecheck and 3 headless tests, 947 Python checks (2 skipped), 15 documentation
tests, architecture boundaries and whitespace clean. No Swift/Xcode or Android runtime runs;
chunk 2 device/Apple gates and all release evidence remain open.

### Chunk 3 next slice — add, replace, reorder and reveal as document commits

The common executor now also stages one validated record append, a full-record replacement,
a manual-order swap and the details_visible field patch. Duplicate accounts, the shared entry
ceiling, invalid documents and index drift are decided in common, not by desktop list
inspection. DesktopVaultState routes EntryEditor.add, replace, move and setDetailsVisible
through one admission/persist/readback/adopt sequence; the superseded save-borrowed-list
code is deleted. Reveal keeps its deliberate fail-closed rule: a rejected or stale write
leaves the row concealed in memory even when disk still says revealed, and that rule is now
applied after the commit result instead of by mutating first. Failed or stale writes never
publish add/replace/reorder, and nested commits are refused without writing.

Still native: batch importEntries (stamping/deduplication over incoming native entries),
copyToken usage stamping, the Compose background DesktopEntryTransaction coordinator, the
mutable EntryList and session ownership. These remain the authoritative-ownership gaps; no
claim is made that desktop's model, list or session is shared yet.

Validation: 370 common/JCA tests, desktop gate 472 total (470 passed, 2 skipped), Compose
host/seam typecheck and 3 headless tests, 947 Python checks (2 skipped), boundaries and
whitespace clean. No Swift/Xcode or Android runtime builds; chunk 2 gates stay open.

### Chunk 3 next slice — clipboard use stamping as a document commit

The common executor now stages a use stamp: last_used and the incremented used_frequency are
validated together on one complete document, refusing negative timestamps, frequency
overflow and index drift before any write. DesktopVaultState.recordUse adopts the stamped
values and re-sorts usage order only after an accepted, readback-equivalent commit.
EntryEditor.recordCopy now returns Copied/Unavailable/PersistenceFailed from that result; the
superseded mutate-live, save borrowed list and restore-on-failure sequence is deleted, along
with the now-unused private persist helper. A failed copy no longer publishes a usage change.

Still native: batch importEntries (native validation, dedup and import stamping over incoming
entries), the Compose background DesktopEntryTransaction coordinator, the mutable EntryList
and session ownership. Batch import is the next proposal slice; the coordinator and
list/session replacement remain the authoritative-ownership work.

Validation: 371 common/JCA tests, desktop gate 473 total (471 passed, 2 skipped), Compose
host/seam typecheck and 3 headless tests, 947 Python checks (2 skipped), boundaries and
whitespace clean. No Swift/Xcode or Android runtime builds; chunk 2 gates stay open.

### Chunk 3 next slice — batch import as one common document commit

The common executor now validates an entire incoming batch, deduplicates it against the
existing document and within itself, enforces the shared entry ceiling, stamps last_used and
publishes one complete document. It reports the accepted incoming indices so the desktop
adopts exactly the entries common wrote, in document order, instead of re-deriving the
dedup or trusting its own list. DesktopVaultState.importEntries adopts only after an
accepted, readback-equivalent commit; rejected or unaccepted incoming entries are still
destroyed by EntryEditor. The superseded native dedup/validate/stamp/save sequence over
borrowed lists is deleted. An all-duplicate batch returns 0 without a write, matching the old
behaviour without diffing the live list.

Remaining native desktop ownership: the Compose background DesktopEntryTransaction
coordinator for add/delete/replace/advance/PIN, the mutable EntryList and held Entry
references, and session generation/workflow. Those are the authoritative-ownership cutover,
not follow-up polish; no claim is made that desktop's list or session is shared.

Validation: 372 common/JCA tests, desktop gate 473 total (471 passed, 2 skipped), Compose
host/seam typecheck and 3 headless tests, 947 Python checks (2 skipped), boundaries and
whitespace clean. No Swift/Xcode or Android runtime builds; chunk 2 gates stay open.

### Chunk 3 next slice — common session authority owns desktop lock and rekey

DesktopVaultState no longer keeps a separate `revoked` flag as lock truth. isLocked now reads
the shared SessionAuthority phase, and lock/updateKey publish that authority's generation;
lock remains idempotent because a locked phase returns before touching the authority. The
volatile generation mirror stays because detached export workers must read generation without
sharing mutable policy, and it is explicitly a mirror, not a second authority. Key destruction
and entry zeroization remain native platform cleanup, as intended.

This is session *state* ownership, not a claim that desktop unlock workflows, entry lists or
held Entry references are shared. The Compose background DesktopEntryTransaction coordinator,
the mutable EntryList and native session/unlock orchestration are still the remaining
authoritative-ownership work.

Validation: 474 desktop-gate tests total (472 passed, 2 skipped), including a new test that
lock is idempotent and rekey advances the shared generation while leaving the session unlocked;
947 Python checks (2 skipped), Compose host/seam typecheck and 3 headless tests, boundaries
and whitespace clean. No Swift/Xcode or Android runtime builds; chunk 2 gates stay open.

### Chunk 3 next slice — the live list can no longer leak through snapshot()

DesktopVaultState.snapshot now returns a defensive copy of the live order. Entry instances are
still shared native objects, but clearing, appending or reversing the returned list cannot
resize or reorder the unlocked vault. Every production path still passed unchanged, which
confirms nothing relied on mutating the borrowed list; order and content changes now have to
go through the proposal APIs that persist before publishing. Persistence callbacks already
received detached entries rather than this list.

This narrows the borrowed-list ownership hole; it does not make Entry or EntryList shared.
The Compose background DesktopEntryTransaction coordinator, native unlock workflows, and the
mutable EntryList/Entry references remain the authoritative-ownership work.

Validation: desktop gate 475 total (473 passed, 2 skipped) including a new test that a cleared
or reversed snapshot cannot affect the live vault; 947 Python checks (2 skipped), Compose
host/seam typecheck and 3 headless tests, boundaries and whitespace clean. No Swift/Xcode or
Android runtime builds; chunk 2 gates stay open.

### Chunk 3 slice — Compose background transaction now publishes common proposals

The Compose add/delete/replace/advance/PIN path no longer rebuilds mutations over native
detached copies. EntryCommitExecutor exposes prepared proposals: complete validated
documents bound to one-shot generation/revision admission. DesktopEntryTransaction now
prepares a proposal in common, persists its exact document on the leased worker through a new
DesktopDetachedSave.submitDocument, then completes that same admission on the UI thread before
adopting. Its hand-rolled SHA-256 baseline, candidate-mutation `prepare` block and duplicate
counter/PIN rules are deleted; staleness now compares the complete serialized document, so
opaque fields still participate. Native code keeps only scheduling: worker dispatch, write
lease, UI-thread delivery, and fail-closed locking when the session or document changed.
Counter adoption uses the shared CounterAdvance value from the prepared proposal.

Validation: 373 common/JCA tests, desktop gate 475 total (473 passed, 2 skipped) covering PIN,
counter, delete, add/replace, cancellation, deadline expiry, in-place edit invalidation and
token-refresh tolerance; Compose host/seam typecheck plus 3 headless tests; 947 Python checks
(2 skipped) with source guards updated to the new ownership; boundaries and whitespace clean.
No Swift/Xcode or Android runtime builds; chunk 2 gates stay open.

Remaining authoritative work: the mutable native EntryList/Entry model itself (including
restore/load installation and backup paths) and native unlock/session workflows. The
coordinator still exists as a scheduler, not as a proposal or admission engine.

### Chunk 3 slice — QR/migration import publishes before going live

BackupCoordinator's single-URI and multipart QR imports previously appended entries to the
live vault, wrote it, and rolled back trailing entries if the write failed. They now hand the
accepted batch to the common import proposal: validation, dedup, ceiling and one document
write happen before any publication, and only entries the accepted commit publishes are
retained. Destroyed-unpublished cleanup replaces rollbackTrailing, and an all-duplicate batch
reports DuplicateEntry/0 without a write. Duplicate-issuer policy is still applied by the
desktop policy hook before the proposal, using both live issuers and earlier entries in the
same batch. Failed persistence therefore leaves the vault untouched instead of relying on an
index-based rollback.

Validation: desktop gate 475 total (473 passed, 2 skipped) including existing failed-save and
expiry tests now exercising the persist-before-publish order; 947 Python checks (2 skipped),
boundaries and whitespace clean. No Swift/Xcode or Android runtime builds; chunk 2 gates stay
open.

Remaining authoritative work: restore/install of a whole restored document, native
unlock/session workflows, and the mutable EntryList/Entry model itself.

### Chunk 3 slice — restore installation is a common whole-document commit

BackupCoordinator no longer writes a merged list and then swaps the native vault by hand.
The whole restored document is validated in common (every record decoded, encoded, capped at
the shared entry ceiling), bound to a generation/revision admission, persisted as that exact
detached document, read back for equivalence, and only then installed. A rejected or stale
commit leaves the current vault untouched; replace restores still destroy the entries they
drop, and merge restores keep the live instances. installRestored remains for session load
paths but now shares the same adoption helper; the restore workflow's beginInstall still
precedes the write, now asserted against the common commit call.

Validation: 374 common/JCA tests, desktop gate 476 total (474 passed, 2 skipped) including a
new test that a rekey or failed write during restore cannot install and that replaced entries
are destroyed; 947 Python checks (2 skipped) with the restore-workflow guard updated;
Compose host/seam typecheck plus 3 headless tests; boundaries and whitespace clean. No
Swift/Xcode or Android runtime builds; chunk 2 gates stay open.

Remaining authoritative work: native unlock/session workflows and the mutable EntryList/Entry
model itself, including load/merge adoption helpers that still operate on native lists.

### Chunk 3 slice — no caller receives the mutable vault list

DesktopVaultState no longer exposes `entryList`. The Compose host renders through the state's
own shared projection, and backup duplicate-issuer checks use a narrow `hasIssuer` query.
Production code therefore cannot call list mutators (`addEntry`, `removeEntry`,
`updateEntries`, `swapEntries`) on the live vault; every order/content change still goes
through the proposal APIs that persist and admit before publishing. The private projection is
read-only to callers, and filters are applied by the state as before.

Validation: desktop gate 476 total (474 passed, 2 skipped), Compose host/seam typecheck and 3
headless tests, 947 Python checks (2 skipped) with the projection/ownership guards updated,
boundaries and whitespace clean. No Swift/Xcode or Android runtime builds; chunk 2 gates stay
open.

Remaining authoritative work: native unlock/session workflows and the Entry/EntryList model
itself, which desktop state still stores privately and session-load paths still fill.

### Chunk 3 slice — the presenter is the single filter owner per frame

DesktopVaultState still applies its legacy selection when a mutation refreshes the shared
projection, and the Compose presenter previously applied its search/tags only on explicit
filter changes. A mutation could therefore leave the rendered list on the state's stale
selection until the user touched a filter. VaultPresenter.frame now re-applies its current
selection before building the frame, so the rendered rows always follow the presenter's
filter even after a mutation switched the shared projection underneath it.

The state-side filter APIs remain (they are what the desktop tests and legacy headless callers
use, and the mutation refresh still needs to repopulate rows); deleting them together with a
migration of those tests to the presenter is the remaining cleanup for this boundary, and is
called out rather than pretended to be done.

Validation: 369 ui-model frame tests passed (including a new frame test that a stale shared
projection plus a new matching entry is still filtered correctly), 474 desktop tests passed
(2 skipped), 947 Python checks (2 skipped), Compose typecheck + 3 headless tests, boundaries
and whitespace clean. No Swift/Xcode or Android runtime builds; chunk 2 gates stay open.

### Chunk 3 slice — the vault keeps no selection at all

The desktop vault still stored its own `VaultFilter` and exposed `applySearch`, `applyCategory`,
`applyTagFilter`, `applySortMode`, `currentFilter` and `activeTagFilter`, which production had
stopped calling: only tests did. That dead API was the last way to make the vault disagree with
the shared presenter about what the list shows, and its `refreshProjection()` re-applied the
stale copy after every mutation.

Those APIs, the stored filter and the mutation-time filter application are gone. The vault now
publishes its projection and invalidates it after a mutation (`changed()` only); the presenter
owns the selection and applies it when it builds each frame. `installRestored` — the last
whole-list installation API, superseded by the validated `commitRestored` — was deleted with it.

The desktop tests moved to the presenter instead of keeping a second owner: a test-only
`VaultUiTestSupport` builds a `VaultPresenter` over the vault's projection, drives it through
its `VaultFilter`, and `rows()` renders a frame before asserting. Two tests were rewritten
because their old expectation was the removed ownership: the selection test now asserts the
presenter's filter and that a locked presenter builds no frame, and the saved-order test
asserts a presenter created with the saved order (which is how the Compose host starts) orders
the loaded entries.

Validation: 474 desktop tests passed (2 skipped), 369 ui-model frame tests, 947 Python checks
(2 skipped with the toolchain on PATH), Compose typecheck + 3 headless tests, boundaries and
whitespace clean. No Swift/Xcode or Android runtime builds; chunk 2 gates stay open.

### Chunk 6 slice — card decisions are frame values, not host code

The Compose host still rebuilt every card before drawing it: it looked each id up in a fresh
`vault.snapshot()`, re-derived whether a revealed password row may open the structured editor, and
re-decided whether a row may move from `vault.presentation.canDrag()` and its own index bounds. Those
are presentation decisions the shared layer already knows how to make.

They are now values on the shared frame: `VaultCards.of` sets `canEditPassword` and the note/SSH/
token copy rule, and `VaultProjection` sets `canMoveUp`/`canMoveDown` from the shared reorder rule
and the row position. The host's frame block is now just `presenter.frame(now)`; it keeps artwork
and platform wiring and no longer maps cards by hand or touches the live entry list per frame.

Validation: 371 ui-model frame tests (including two new tests pinning the shared copy/edit rules
and the frame's move affordances), 474 desktop tests passed (2 skipped), 947 Python checks
(2 skipped — compose guards now assert the shared values instead of the deleted host copy),
Compose typecheck and 3 headless tests, boundaries and whitespace clean. No Swift/Xcode or Android
runtime builds; chunk 2 gates stay open.

### Chunk 6 slice — invalidate instead of re-filtering every frame

The previous slice had the presenter re-apply its selection on every frame, which fixed the stale
list but also re-ran the search and tag filter once a second on an idle vault. The projection now
remembers the selection it last applied: `DesktopVaultState.refreshProjection()` only bumps the
revision and calls `VaultProjection.invalidate()`, and the next `snapshot` re-applies that remembered
selection exactly once. A vault mutation therefore still refreshes the rows for every host, while a
quiet frame costs no filter work.

`VaultPresenter.frame` no longer re-applies anything; it remains the only selection owner and the
preset entry point (`applyFilter`) still drives an immediate refresh. The frame test was rewritten to
pin the new rule: a matching entry added after the filter appears once the frame follows an
invalidation, and a later frame with nothing invalidated keeps the same rows.

Validation: 371 ui-model frame tests, 474 desktop tests passed (2 skipped), 947 Python checks with
the toolchain on PATH (2 skipped), Compose typecheck + 3 headless tests, boundaries and whitespace
clean. No Swift/Xcode or Android runtime builds; chunk 2 gates stay open.

### Chunk 6 slice — the host asks for a re-render, it no longer re-applies a filter

Seventeen host callbacks in the Compose vault still ended a successful mutation with
`presenter.applyFilter(presenter.filter)`. That expression looks like the host re-selecting the same
filter, but its real effect was the presenter's `onChange` bumping the host revision. Since the vault
now invalidates its own projection on every mutation, the re-filter itself was wasted work and the
line described the wrong owner.

Each of those sites now bumps the host revision, which is the behaviour the call actually had, and
the five remaining `applyFilter` calls in the host are genuine selection changes (preferences
import and the search-field preference). No shared rule moved: this only stops the host re-asserting
a selection it never changed.

Validation: 371 ui-model frame tests, 474 desktop tests passed (2 skipped), 947 Python checks
(2 skipped), Compose typecheck + 3 headless tests, boundaries and whitespace clean. No Swift/Xcode or
Android runtime builds; chunk 2 gates stay open.

### Rebased branch, chunk 5a — hardware OATH naming has one implementation

Audit on base `f8f2dbac` found the JVM clients still keeping their own YKOATH naming rule:
`Utilities/HardwareOathRenamePolicy` plus a second, slightly different copy inside
`HardwareOathClient.names(entry)` used by the explicit vault-to-key copy. Apple already used the
shared `domain.OathRenamePolicy`/`OathCopyPolicy`, so the same 64-byte identifier, period-prefix and
colon rules existed twice with different validation.

Both JVM copies are deleted. `canCopy`/`copyToKey` ask `OathCopyPolicy`, and every rename path
(`HardwareOathClient`, the desktop OATH browser, the Android activity) asks `OathRenamePolicy`. The
golden hardware-OATH rename vectors that used to pin the JVM copy now pin the shared rule, and a new
source guard fails if a JVM naming copy or the `^[0-9]+/` period-prefix regex comes back.

The shared rule is stricter at one edge: it rejects lone surrogates and supplementary format
characters that the JVM copy passed through as text. The golden vectors still match, so no identifier
the clients produced before changes.

Validation: 474 desktop tests passed (2 skipped), 948 Python checks (2 skipped), boundaries and
whitespace clean. Android, Apple and hardware were not built or run here: source-level unification
only, so chunk 5's runtime gates stay open.

### Rebased branch, chunk 3a — the unlocked-vault owner is shared engine state

`DesktopVaultState` was the authoritative JVM vault: it held the `EntryList`, published a
`VaultProjection`, kept the `SessionAuthority` generation and the model revision, staged every
persisting mutation, replaced the key after a password change, refreshed cached tokens and zeroized
on lock. Android had no such owner — `AndroidVaultController` rebuilt `VaultProjection(entries,
presentation)` per call — so the state machine existed once and the list ownership twice.

The owner is now `VaultSessionState` in `:ui-model` (the frame layer both JVM hosts already share).
The desktop `DesktopVaultState` is a three-line construction of it that supplies the two capabilities
the owner does not know about: the JVM `SecretKey` type and the call that wipes it. The owner is
generic in its key (`VaultSessionState<K : Any>` plus a `wipeKey` callback), so the frame layer still
imports no `javax.crypto`, no clock and no toolkit API; the host supplies the clock for
`recordUse`/`importEntries` instead of the owner reading one.

`snapshot()` is deleted. It returned a private copy of the live order that hosts could resize, which
made list ownership ambiguous; hosts now read borrowed entries through `entries()`, `entryAt`,
`entryById`, `size` and `containsEntry`, and the live list is private to the owner. `tickTokens()`
became `refreshTokens()` on the same owner. A guard fails if a copy-style `fun snapshot(` returns to
the owner.

Validation: 378 ui-model frame tests (7 new, covering a non-desktop key type, borrow-only reads, a
failed write leaving the vault untouched, one wipe per key and lock-time rejection of delayed
adoption), 474 desktop tests passed (2 skipped), 948 Python checks, sandbox checks, Compose typecheck
+ 3 headless tests, boundaries and whitespace clean. Android, Apple and hardware were not built or run
here: the Android host still constructs its own projection until chunk 6a, and chunk 2 gates stay
open.

### Rebased branch, chunk 6a — the Android frame is projected once, and concealment is a shared rule

`AndroidVaultController.composeFrame` built a new `VaultProjection(entries, presentation)` on every
frame and then re-derived, in the host, what a concealed row may keep: it copied each card to blank
the code, tags, artwork, counter, timings and copy affordances. The shared frame already built the
row; the concealment rules had no owner, so the Android copy was their only statement.

The projection is now a session field (`private val projection = VaultProjection(entries,
presentation)`) and `snapshot` takes a `concealed` policy, which Android supplies as
`{ !it.areDetailsVisible() }`. A concealed row keeps its identity, kind and placement and loses
every protected or identifying value inside `VaultProjection`, once, for both hosts. The single
per-host value left — the auxiliary line under a revealed row's title — is a shared rule as well
(`VaultCards.detailLabel`).

Still open in chunk 6: Android keeps deriving its `VaultFilter` per frame from the presentation
selection plus preference toggles, still dispatches card commands itself, and keeps its async,
revision-checked search publication instead of a session-scoped `VaultPresenter`. The desktop
installer of a reveal change and the iOS host are unchanged by this slice.

Validation: 382 ui-model frame tests (4 new: concealment drops every value, a revealed-but-concealed
row stays hidden, a visible row beside a concealed one is untouched, the detail-label rule), 474
desktop tests passed (2 skipped), 948 Python checks, sandbox app checks, Compose typecheck + 3
headless tests, boundaries and whitespace clean. Android was not built or run on a device here:
source-level and type-checked only.

### Rebased branch, chunk 4a — the backup audit: the premise was stale, and the name rule had two owners

Chunk 4a was written on the assumption that "Android import/restore and the Apple coordination path
have not been reconciled". Auditing this base showed that this is no longer true, and that one real
split remained — a small one, in the one place where a drift is silent.

**Restore already has one owner.** `RestoreWorkflow` (`shared-domain/.../RestoreWorkflow.kt`) is
instantiated and driven by all three hosts: `app/.../Utilities/VaultRestoreOperation.kt`,
`desktop/.../control/BackupCoordinator.kt` and `ios/App/Sources/VaultStore.swift`. Each runs the same
`start` → `decoded` → `confirm` → `beginInstall` → `installed` sequence, merges with
`VaultRestoreMerge.plan` (the Apple adapter reads the same rule through `portableRestorePlan`) and
lets the workflow own phases, consent and failure text. The Android decrypt-only task
(`EncryptedRestoreTask` → `EncryptedBackupCodec.openSelected`) intentionally returns a document and
leaves admission to the caller that holds the session; that is the workflow's first step, not a
second policy.

**Automatic backup already has one writer and one retry owner.** Android writes through
`AutomaticBackupWorker().execute(payload, VerifiedAutomaticBackupDestination(...),
admission = canWrite())` from `GenericBackupTask`, so provider readback, admission and buffer wiping
are the shared contract. The desktop and Apple halves are adapters over
`AutomaticBackupSession`/`EncryptedBackupWriter` (`DesktopAutomaticBackup.kt`,
`shared-domain/src/iosMain/.../IosSessionAutomaticBackup.kt`), and Android's WorkManager retry state
is `PendingBackupOwner` behind `app/.../Utilities/PendingAutomaticBackup.kt`. `AutomaticBackupSchedule`
and the catch-up terms of `BackupAutomationPolicy` have no host caller; they are exercised only by
their own tests.

**The split that was worth closing: the name of an automatic backup.** The app assembled
`"otp_accounts_" + UUID.randomUUID() + ".json.aes"` in `BackupHelper.backupFile` while retention
validated that same shape separately in `core/.../BackupRetention.isPrunableName` (via the shared
`AutomaticBackupRetention`). Two spellings of one format is exactly the drift that fails silently:
write a file the sweep does not recognise and the folder grows by one backup per password save
forever, with no error anywhere. The writer now asks the rule for its name —
`BackupRetention.automaticName(uuid)`, built from `Constants.BACKUP_FILENAME_CRYPT_FORMAT` and
returning null unless the result is prunable — so a backup that is written is always a backup that
can be pruned. A non-UUID yields null and the task reports file-creation failure instead of writing
an unprunable file.

**What 4a did not close, stated plainly.** The `OfflineOTPKit` Swift package is still linked into the
Apple app and still names backups with its own `BackupFileNames` port (`BackupRestore.swift`, called
from `VaultStore.swift` for encrypted, FairEmail and Thunderbird exports) and still carries a
`VaultRestoreMerge` copy whose `plan` no longer has a caller. That is a Swift deletion, and Swift
cannot be built or run in this sandbox, so it stays an explicit chunk-7a target rather than a claim
made here. `AutomaticBackupExecutor`/`BackupAutomationPolicy`'s unused scheduling leaves are also
left in place: they are shared-module tests of rules the hosts deliberately do not use, and removing
them is cleanup for chunk 7's dead-code pass, not a decision that changes behaviour.

Validation: 433 core tests (1 new: the writer's name is the prunable name and a non-UUID is refused),
476 desktop tests passed (2 skipped), sandbox app checks, 954 Python checks (6 new: every host runs
the shared restore sequence and the shared merge, the Android worker is the shared worker with
provider readback, the desktop/Apple sessions are adapters, Android retry state is the shared marker
owner, and the automatic-backup name is spelled only by the shared rule), boundaries and whitespace
clean. No device, emulator, desktop session or simulator ran any of this: the platform halves are
source- and type-checked only.

### Rebased branch, chunk 5b — the hardware handoff is one rule instead of five copies

Chunk 5b starts from the observation that the hardware controllers "drive their own busy/result/
reconnect transitions". Reading them, the transitions themselves are host UI (a busy flag, a
progress dialog, a lock-first order), and moving those into common Kotlin would only rename them.
What *was* duplicated, in five places and with a secret in each, is the handoff across the worker
boundary:

`DesktopUnlockOperation` had an `Attempt`, `DesktopHardwareEnrollment`, `DesktopHardwareCopy` and
`DesktopHardwareOath` each had a `Work`, and `DesktopHardwareUnlock` had an `Input`. Every one of them
re-implemented the same four rules — the worker takes the input once, the result is offered once, a
cancellation wipes what the host still holds, and the result is taken once — plus the cleanup that
each rule implies on every abandonment path (`fill(' ')`, `key.destroy()`, `entry.destroy()`). The
copies had already drifted: the unlock `Attempt` released a refused result through `discard`, while
the OATH `Work` simply returned false and let the caller walk away from it.

`domain/OperationHandoff` now owns those four rules, with the host supplying only what to wipe and
what to release, and `domain/OperationLock` (implemented by `:core`'s `JvmOperationLock`) keeping the
common code free of any platform lock type — the same shape `AutomaticBackupMutex` already uses. A
refused offer is released *here* rather than by the caller, because the caller is exactly the code
that got it wrong before, and cleanup never runs under the handoff's lock, since a discard may close
a vault. `DesktopHardwareRemoval` is untouched: it stores no secret and its object is already only an
admission prompt.

**Still open, and not claimed.** The Android activities (`HardwareKeyActivity`, 510 lines, and
`HardwareUnlockActivity`) still drive their own `deviceBusy` flag, progress dialog, session-generation
checks and `CommandState` cancellation; the Apple readers still use their own callbacks. Those need
the busy/dialog envelope as well as the handoff, and Android cannot be compiled here, so they are the
next 5b slice rather than part of this one. The non-hardware desktop operations (`DesktopFileImport`,
`DesktopEncryptedRestore`, `DesktopEmailExport`, `DesktopArchiveExport`, `DesktopDetachedSave`,
`DesktopPasswordChange`) still carry their own `take`/`offer` shapes with generation predicates and
are a follow-up with the same treatment.

Validation: 443 core tests (10 new handoff tests: take once, offer/deliver once, a duplicate offer is
released, cancellation wipes the untaken input and releases the offered result, a delivered result is
never released by a later cancel, cancellation is idempotent, a taken input is not wiped twice, a
host-supplied lock is released on every path, redacted printing), 476 desktop tests passed (2
skipped) with the five controllers rewired and their behaviour unchanged, 955 Python checks (a new
guard: every desktop hardware operation uses the shared handoff and declares no private
`take`/`offer`/`takeResult`), sandbox app checks, boundaries and whitespace clean. No key was touched:
the handoff is exercised with fake inputs, and hardware evidence remains open in chunk 2.

### Rebased branch, chunk 5b (second slice) — Android hands its hardware input to the same owner

The first 5b slice moved the desktop's five `Attempt`/`Work`/`Input` copies onto
`domain/OperationHandoff`. Android kept the same rules written by hand in its two hardware screens,
and in the most dangerous form: a `CharArray` PIN wiped at each exit separately.

`HardwareKeyActivity.runOperation` wiped `explicitPin` and destroyed the detached `Entry` in two
places — the early `sessionReady()` return and the discovery `release` callback — and passed the PIN
to the worker as a captured local. `HardwareUnlockActivity.unlock` did the same with `chars` and its
own `release` callback, with the PIN live for the whole USB/NFC discovery window. Missing either
wipe leaves a PIN in memory after the screen is gone, and neither host could be sure the worker had
finished with the buffer it was wiping.

Both now build an `OperationHandoff` over what the command owns — `CommandInput(pin, entry)` on the
key screen, the PIN alone on the unlock screen — so a single owner decides: the worker takes the
input once, an abandoned command's PIN is wiped and its entry destroyed, and a taken buffer is never
wiped from under the worker that is using it. The Android `INPUT` classes are gone, so the desktop
and the phone now relay the same four rules from the same place.

**Still open.** The busy/progress envelope itself (`deviceBusy`, `BusyProgressComposeView`, the
600-second discovery timeout and the discard of a late result) stays Android UI code, as does
`HardwareKeyDiscovery.Operation`; those are host lifecycles, not portable decisions, but they are
not shared either. The Swift readers keep their own callbacks, and the non-hardware desktop
operations (`DesktopFileImport`, `DesktopEncryptedRestore`, `DesktopEmailExport`,
`DesktopArchiveExport`, `DesktopDetachedSave`, `DesktopPasswordChange`) still carry private
`take`/`offer` shapes.

Validation: 443 core tests, 476 desktop tests passed (2 skipped), 955 Python checks (the hardware
guard now requires both Android screens to use the shared handoff and forbids the old
wipe-and-destroy callback pair), sandbox app checks green with the Android sources type-checked
against the stub set, boundaries and whitespace clean. No phone, emulator or key was involved: this
is compile-and-source evidence, and the interruption behaviour it changes is still unevidenced on
hardware (chunk 2).

### Rebased branch, chunk 6a (second slice) — the selection becomes a filter in shared code, and the frame owns the auxiliary line

The first 6a slice made the Android frame read one long-lived projection and moved concealment into
it. Two smaller host-side decisions were still in the controller.

**The selection-to-filter mapping.** `composeFrame` spelled the mapping inline, once per frame, as a
six-argument `VaultFilter(...)` whose ingredients live in two different places: query, includes, tab,
order and tags come from `EntryListPresentation.selection()`, while `untaggedSelected` and
`tagFunctionality` come from settings. Filling the wrong field there shows the wrong rows and no test
would notice, because the only statement of the mapping was the one in the host. `VaultFilter.of`
now states it once; Android passes its classification (`SEARCH_OVERRIDES_TAGS`) and the two
preference values, and the desktop client keeps building its filter from saved preferences because it
has no presentation selection to map — the asymmetry is in the *source*, not in the rule.

**The auxiliary line.** Android attached the label under a revealed title by copying every card in
the frame and indexing back into its own list: `projected.cards.mapIndexed { index, card -> ...
VaultCards.detailLabel(shown[index]) }`. That index is only correct while the frame's card order
matches the presentation's; a reorder between the two would have put one entry's SSH summary under
another entry's title. `snapshot` now takes the rule as a policy (`detailLabel`), applies it to
revealed, unconcealed rows, and maps "no label" to null, so the copy and the index are gone. The
default draws nothing: the desktop renderer has never shown that line, and switching it on there is a
visible change this environment cannot evidence, so it stays a documented gap rather than a silent
one.

**Audited, not changed.** The remaining long list in `dispatchFrameCommand` is capability routing —
open this editor, copy this value, show this menu — and the decisions behind the affordances (`copyable`,
`canCopyAccount`, `canEditPassword`, `canEditPassword`, move-up/down, concealment) already come from
the shared frame. Moving the routing itself into common Kotlin would mean inventing a shared command
enum and a host-capability interface for no correctness gain, so the open 6a items stay: Android's
command routing, and its asynchronous, revision-checked search publication instead of a
session-scoped `VaultPresenter`.

Validation: 384 ui-model frame tests (2 new: the mapping carries every ingredient and both preference
values, the frame attaches the label only to revealed unconcealed rows and keeps null when the rule
yields nothing), 3 headless Compose host tests, 476 desktop tests passed (2 skipped), 955 Python
checks (the Android frame guard now requires `VaultFilter.of(` and `detailLabel = VaultCards::detailLabel`
and forbids copying cards), sandbox app checks green with the Android sources compiled, boundaries and
whitespace clean. No device ran the vault screen: the Android frame is compile-and-source evidence
only, as before.

### Rebased branch, chunk 4a/5b follow-up — the rest of the desktop's worker handoffs

The hardware slice left a named remainder: the non-hardware desktop operations still carried their
own `Work`/`Credentials` classes with the same four rules. Seven of them are now on the shared owner —
`DesktopFileImport` (a decode), `DesktopEncryptedRestore` (a decryption), `DesktopArchiveExport`,
`DesktopEmailExport` and `DesktopEncryptedExport` (writes), `DesktopDetachedSave` (a detached save)
and `DesktopPasswordChange` (a rekey).

The interesting part is what did *not* move. Three of those operations answer two different
questions, and they were tangled in the same private class:

* **may this session still write at all?** — `InterchangeWorkflow`, keyed on the session generation,
  with `consume`/`current` and its own cancel. That is authority, and it stays its own object;
* **does the worker own the bytes yet?** — a one-shot buffer handoff with a wipe. That is the shared
  `OperationHandoff`.

Folding either into the other would have made a session-generation question look like a buffer
question, so the new `Work` classes hold both and the guard pins the separation. `DesktopDetachedSave`
keeps its `DesktopWriteGate.Lease` the same way: the lease decides whether a write may start, and the
handoff owns the snapshot while it waits — a refused lease deliberately leaves the snapshot owned
here so `cancel()` still destroys it.

Validation: 476 desktop tests passed (2 skipped) with all seven operations rewired and their
behaviour unchanged — the only test edit was one reflection walk, because the revocable key copy it
checks is now inside the handoff (`work -> handoff -> held`) rather than a private field; 959 Python
checks (4 new guards: every worker operation uses the shared handoff and keeps no `@Synchronized`
take/offer copy, the four shared rules are intact, a refused offer is released outside the lock,
generation authority stays separate, and restore still runs `RestoreWorkflow`), sandbox app checks,
boundaries and whitespace clean.

### Rebased branch, chunk 7a — the Swift kit inventoried, and the premise corrected

Chunk 7a was written as "26 files in `ios/Sources/OfflineOTPKit` still duplicate models, crypto, backup
and password vault logic that shared Kotlin owns", with a source-level inventory named as the
prerequisite for deleting anything. The inventory is now in
[the Swift kit inventory](ios-swift-kit-inventory.md), and it changes the finding.

**The package is mostly not a second engine.** Reading each file's own contract and scanning its
references across `ios/` shows 25 of the 26 are ports (`VaultCryptoProvider`, `PersistenceAdapter`,
`VaultDocument`, `VaultProtocolAdapter`), vocabulary and constants that mirror `:core`, or byte-format
code kept as the compatibility oracle the standalone SwiftPM tests check the Kotlin implementation
against. `VaultCrypto` is explicit about it — "No Swift cryptographic implementation", a forwarding
handle over Kotlin's `IosVaultCrypto` — and the app's `SharedVaultCrypto` is the adapter that supplies
it. The entry models are projections from the shared validated-document boundary, not a native model.

**One file was dead and is deleted.** `KdfParameters.swift` restated the container header bounds and
an Argon2 parameter check; nothing in `ios/` referenced the type (one test *name* still mentions it,
while the test body calls `VaultContainer.header`), and both the bounds and the check live in
`PortableArgon2id` and the header code. Deleting it is the only Swift deletion this environment can
justify without a build.

**What is genuinely still Swift-owned**, and therefore still 7a's work: `VaultStore` names every
encrypted, FairEmail and Thunderbird export through the Swift `BackupFileNames` (with `BackupWording`
and `RestorePlan` read by `ComposeVaultHost`), `ThumbnailCatalog` holds the persisted thumbnail names
and issuer matching, `InputPolicy` restates entry input bounds, and `VaultRestoreMerge.plan` in that
same file has no production caller at all. `Base32` and `BoundedFileReader` are used only by tests, but
those tests are compiled by both `ios/Package.swift` and `ios/project.yml`, so removing them means
editing test sets and proving an Apple build.

Validation: 963 Python checks — 4 new ones in `scripts/tests/test_ios_kit_inventory.py`: the document's
table and the directory must name the same files with a role, consumers and shared owner each; the
deleted type is gone and unreferenced (word-boundary match, so the stale test name is not a false
positive); the kit holds no Swift cryptography or token generation and the provider is `IosVaultCrypto`;
and the inventory keeps its explicit "cannot be deleted here" limits. No Swift was built or run: this is
a source inventory, and it says so.

### Rebased branch, chunk 5b — the handoff under contention

`OperationHandoff` now carries live PINs, vault keys and detached entries on both JVM clients, so its
rules needed evidence beyond one-call-at-a-time tests. `OperationHandoffConcurrencyTest` pins three
invariants under real threads, 200 rounds each with eight racers released together:

* **one taker** — only one thread ever receives the input, and an input a worker holds is never wiped
  from under it;
* **one outcome** — an offered result is either delivered once or released once, never both and never
  neither, when `offer` and `cancel` race;
* **idempotent cancellation** — four threads cancelling at once wipe the input at most once.

A fourth test drives all four entry points against each other for 20 rounds with a ten-second future
timeout, so a leaked lock shows up as a failure instead of a hung suite. Every assertion is an
invariant that holds for all interleavings, which is why repetition here cannot make the test flaky:
a failure is a real race, not a bad coin flip.

Validation: 448 core tests (5 new), 963 Python checks, sandbox app checks, boundaries and whitespace
clean. These are thread-level tests on the JVM: no real hardware, no Android runtime.

### Rebased branch, 2026-11-20 — the privacy rule belongs to the frame, and the desktop could not enforce it

`details_visible` is a persisted per-entry flag (`Entry.areDetailsVisible()`, written by the Android
privacy toggle and by `EntryEditor.setDetailsVisible` on desktop). Chunk 6a moved concealment into
`VaultProjection`, but it left the *rule* in the caller: `snapshot(concealed = { ... })` defaulted to
"nothing is concealed" and Android passed `{ !it.areDetailsVisible() }`. Every other frame consumer —
`VaultPresenter.frame`, and therefore both desktop hosts and `VaultSessionState` — passed nothing, so
a row the user hid on the phone rendered in full on desktop: code, tags, artwork, counter, timings,
copy affordances, the auxiliary line. The one statement of the rule lived in a host lambda, which is
exactly the split this migration exists to remove.

The frame now owns it. `VaultProjection.card` conceals when
`concealed(entry) || !entry.areDetailsVisible()`, so a host policy can add rows to the concealed set
but can never turn the entry's own hidden state off; Android's lambda is gone and the desktop hosts
needed no change. `VaultPresenterTest` pins the desktop half end to end: a hidden entry is masked,
the row keeps exactly one command (`reveal`), dispatching it writes `details_visible` through the
host's `revealChanged`, and the next frame shows the code — hiding again writes the flag back. That
path already existed in `ComposeMain`; without the frame rule it was never reached because nothing
was ever concealed.

Consequence, stated plainly: a desktop vault entry whose `details_visible` is absent or false now
starts masked, exactly as it already did on Android, and the first reveal persists the flag. The
test fixtures that assert on a code now say `setDetailsVisible(true)` — they describe the
post-reveal state — while the privacy tests set the flag to false explicitly.

Not shared, and not evidenced: Android's own `toggleComposeReveal` recovery path, its preference
keys and the Compose card renderers are host code and were only type-checked here; the Apple hosts
do not render through `VaultProjection` at all (the Swift kit and the Kotlin `iosMain` host build
their own rows), so this change neither fixes nor breaks their masking, and no Apple or Android
build or device run backs any of this.

Validation: 386 ui-model frame tests (2 new: a hidden row is masked with no host policy and one
cannot unmask it; the presenter's reveal-then-persist recovery), 448 core tests, 474 desktop tests
passed (2 skipped), 963 Python checks (the two Compose guards that pinned Android's lambda now pin
the frame's rule and Android's silence), sandbox app checks, boundaries and whitespace clean.

### Rebased branch, 2026-11-20 — a restore shows what it installs

Reported: after restoring a backup, every restored account's card offers only **Reveal**; pressing
Reveal and then Hide brings the usual action row back. The gate is the persisted per-entry flag, and
the report is correct about what it means: `VaultProjection.card` conceals when
`concealed(entry) || !entry.areDetailsVisible()`, a concealed row loses its code, tags, artwork,
counter, timings and every copy, edit and account affordance, and the frame's own command gate drops
every command but `PRIVACY`/`TOGGLE_REVEAL` for such an entry. So a vault full of unflagged entries
is a vault of cards with one button each.

Why restores were full of them: `EntryJson` writes `details_visible` only when it is true and reads a
missing field as concealed (that stays true; see the section above), and no creation path ever wrote
the field. Restored entries, first-run restored entries, imported entries and fresh drafts all
arrive with the field absent, which the format defines as concealed.

The flag is the retired privacy button's state, not a choice about a restore, so the fix is in the
paths that install entries rather than in the format:

* `RestoredEntries.show(entries)` in `:core` is the one statement of the rule — an entry that arrives
  in a restore or an import is shown.
* `VaultRestoreMerge.plan` calls it for the imports it keeps, before the current entries join the
  result, so a phone restore and a desktop restore of the same file still produce the same vault and
  an entry the vault already held keeps its own state, hidden ones included. The first-run
  `FinishIntroTask`, Android's `importEntries` and the shared `VaultSessionState.importEntries` (the
  desktop `EntryEditor` delegates there) call it for the entries they install.
* `VaultStore.adoptVisible` applies the same rule on the Apple side: the restore, the first-run
  restore and the migration import adopt visible through the shared `setDetailsVisible` codec.

Rejected: flipping the reader's default (absent means visible). It would fix the symptom everywhere
at once, but it also decides that a document cannot say "concealed" — and the flag is written only
when true, so an explicit Hide would stop surviving a reload. That is a format change across three
clients, which needs a written rule and a real build to verify; this fix needs neither.

Consequence, stated plainly: an entry restored from a pre-flag backup is shown, even if the retired
privacy button had concealed it. The library is unchanged, the reader is unchanged, and the new
`test_restored_entries_visibility.py` plus the sandbox check "a restore adopts its entries visible
and leaves the vault's own entries alone" pin both halves — adoption happens, and a merge never
reveals an entry the vault already held.

Validation: 1,678 Python checks (4 new, one new test module), sandbox app checks pass. No Android,
desktop or Apple build or device run backs any of this; the Swift change is a compile-untested
three-line adoption through an adapter the store already calls.

### Rebased branch, 2026-11-20 — async search: the rules are shared, the executor is not

The open item was phrased as a choice between "Android keeps its async, revision-checked search
publication" and "a session-scoped `VaultPresenter`". Reading the code shows the premise was too
broad: there is no second search implementation to retire.

`EntryListPresentation` already owns both halves of the rule. `search()` snapshots the revision, sort
mode and category under the presentation monitor, releases it, and collects a *borrowed* projection
(`EntryList.getFilteredEntries` is `@Synchronized`, so a background collector cannot read a list that
is being mutated). `publishSearch()` admits on the monitor under four conditions — same owner, same
revision, same query, same search fields — swaps the displayed list in one assignment and closes a
refused result. Both consumers already go through it: the shared frame
(`VaultProjection.applyFilter`) synchronously, and Android's `EntryFilter` from an
`android.widget.Filter` worker. Android adds only session admission on publication (`filter !== this`,
`VaultSession.isCurrent(epoch)`, key identity) under `VaultSession.MutationLock`, because the vault
generation and key identity are its session model, not a presentation property.

**Decision: keep it that way.** Moving the executor into `ui-model` would mean shipping a thread
abstraction into a module that has no wall clock, no `expect` and no threading, to serve exactly one
asynchronous host — the desktop hosts and the Apple rows search synchronously on the caller's thread.
What was missing was a statement of the boundary, plus evidence that the shared rules survive
concurrent use, so both are now pinned.

`EntryListSearchPublicationConcurrencyTest` (core, 2 tests) runs the Android shape with one writer:
three background collectors call `search()` and close what they collect while the publisher flips
query, refreshes tags, invalidates and publishes 200 times. Published rows must always answer the
query that was current at publication, a result invalidated between collection and publication must
be refused *and closed*, and the presentation must stay usable afterwards. The second test holds a
collected result across `invalidateSearch()` + `clear()` and asserts the late result is refused and
closed rather than adopted behind a locked vault.

`test_vault_search_publication.py` (7 guards) pins the four admission conditions, that refusal closes
before returning false, that collection happens off the monitor, that only the frame and Android
publish, that Android's worker never mutates the presentation, that no shared module grows a
`Filter`/`performFiltering`, and that `getFilteredEntries` stays synchronized. It was probed with an
injected `SearchResult` construction in `ui-model` and failed, so it is not vacuous.

Not evidenced: Android's `Filter` thread behaviour is unchanged and untested here — no emulator or
device run; the concurrency tests are JVM threads over the same shared class, not the Android
framework's worker.

Validation: 450 core tests (2 new), 963 Python checks (7 new), sandbox app checks, boundaries and
whitespace clean.

### Rebased branch, 2026-11-20 — the Android discovery latch is not a handoff, and its two end-states are now driven

The 5b row listed `HardwareKeyDiscovery` as a private envelope still standing next to
`domain/OperationHandoff`. Reading it against the handoff shows it is a different object, and the
useful work was to prove what it actually guarantees.

`OperationHandoff` carries a **secret**: an input taken once, offered once, wiped on cancel, with a
refused result released rather than adopted. The discovery's private `Operation` carries no secret at
all. Its input is the `YubiKeyDevice` the SDK hands over, its `release` closes that device's session,
and the secret in the Android hardware flow — the command's PIN and optional detached entry — is
already owned by the host's `OperationHandoff<CommandInput, Unit>` inside
`HardwareKeyActivity.runOperation`. The discovery needs three things the handoff cannot express: a
cancellation that exists *before* any device arrives, a completion that reports failure when no
result is ever produced (the 60-second timeout), and a device that must be released exactly once
across the claim/no-claim split. Forcing it onto the handoff would mean inventing a synthetic input
and a second cancellation token, so it stays a host latch — and it is now stated as one.

What was missing was evidence. The existing sandbox checks covered a late result after `cancel()` and
a session that goes invalid mid-operation, but not the two ways an operation *ends* without a worker
result:

- a 60-second timeout aborts a running operation, reports exactly one failed completion while the
  worker still owns the device, releases nothing early, and then discards the late result and
  releases the claimed device exactly once;
- a second command started while the first key is mid-operation leaves exactly one completion (the
  live one), discards the superseded result, releases both claimed devices once each — and an
  abandoned timeout cannot resurrect the finished operation.

Both are new `Checks.kt` checks. They needed one sandbox-only seam: the stub `Handler` recorded
delayed callbacks on the instance, so a check could not reach the timeout of a handler the
production class keeps private. The stub now also records delayed work in
`Handler.delayedAnywhere`; nothing runs it automatically, and the real `Handler` is still never
involved.

Not evidenced: this is the sandbox stub model, not a device. The single worker thread, the SDK's
USB/NFC callbacks and the 60-second real delay are simulated; no Android device or emulator ran, and
the hardware paths still have no interruption evidence.

Validation: 450 core tests, 474 desktop tests (2 skipped), 963 Python checks, sandbox app checks
(2 new, plus the handler stub seam), boundaries and whitespace clean.

### Rebased branch, 2026-11-20 — the OATH policy leaf finally has JVM consumers

`domain/OathOperationPolicy` answers three hardware questions: may this credential be calculated
(`period in 1..86400`, or a counter-based credential after explicit consent), which credential among
the reconnected ones is the user's (`uniqueMatch`, -1 for absent or ambiguous), and how long a
returned code stays valid (`codeValidity`). Only the Swift hardware reader called it. The JVM hosts
had their own answers: `HardwareOathClient.calculate` opened the key and calculated whatever
credential it was handed, so "a counter code needs consent" was enforced by an Android dialog and by
a desktop dialog — never by the layer that actually advances the counter on the key — and a period
the app cannot represent was never refused at all.

`HardwareOathClient.calculate` now takes `counterConsent` and admits through
`OathOperationPolicy().permitsCalculation` **before** it opens a session, so a refused calculation
never touches the key. The parameter is required rather than defaulted, so each host states the
decision: Android passes the `hotp` flag its consent prompt collected (the prompt is still the only
path to a counter calculation there), and the desktop manager derives it from the account's own
`OathType`, which is what its dialog already collected. `uniqueMatch` and `codeValidity` stay
Swift-only for now and are not claimed as shared here: the JVM hosts read validity from the SDK's
own `Credential.validFrom`/`validUntil` and re-match by device id plus revision, so swapping them
for the policy would compare different data, not delete a copy.

Evidence: a new sandbox check drives the fake OATH backend through all four cases — an unconsented
counter code throws and leaves `OathSandbox.calculations` at zero (the counter is on the key, so a
refused code must never advance it), a consented one calculates, a time code needs no consent, and a
zero or 90 000-second period is refused without reaching the key. The fake `Credential` defaults to
period 30 regardless of type, which is why the counter case states period 0 the way the SDK reports
it. `test_hardware_oath_admission.py` (6 guards) pins the policy leaf, the admit-before-open order,
the required parameter, every JVM call site passing six arguments with no named consent, both hosts'
provenance for the flag, and the Apple reader still using the same leaf. The caller guard was probed
with a five-argument call and failed, so it is not vacuous.

Correction to the 6b guards: `test_vault_search_publication.py` globbed `*/src/*Main/kotlin`, which
misses `src/main` — the source set both hosts actually keep their code in. It now scans every source
set (excluding tests and the sandbox checks) and still reports no second publication site.

Not evidenced: no Android device, emulator or Apple runtime ran. The desktop manager change compiles
and its sandbox suite passes, but the desktop hardware path was not exercised against a real key, and
the Android consent flow is only type-checked and driven through stubs.

Validation: 450 core tests, 474 desktop tests (2 skipped), 976 Python checks (6 new), sandbox app
checks (1 new), boundaries and whitespace clean.

### Rebased branch, 2026-11-20 — a canceled hardware mutation is never silent on desktop

The 5b row's remaining item is the busy/progress envelope. Auditing it host by host found one
concrete asymmetry inside an otherwise well-covered area: the *warning a canceled hardware command
must leave behind* was Android-only.

Android's `runOperation` takes an `interruptedMessage` and the busy dialog's dismiss listener shows it
(`hardware_delete_uncertain`, `hardware_rename_uncertain`, `hardware_hotp_uncertain`) because closing
the dialog cancels the command, which may already have reached the key. The desktop
`DesktopHardwareOath.dismiss` cancelled the same way and returned nothing: it closed the form, dropped
the late result, and left the user with no way to know whether the deletion, rename or counter
advance had happened. The result path *did* warn (`Result.Canceled` with a mutation), so only the
dismissal path was silent.

`dismiss` now returns the warning for the command it cancelled — rename, deletion and counter
calculation each name their own uncertainty and tell the user to read the key before retrying; a list
read or a time-based code returns null because nothing on the key can have changed. The desktop
Compose host shows it through the same transient notice line it already uses for clipboard and
save failures, so the form still closes in one action, which is what the Android busy dialog does
too (it closes and repaints the page with a status line).

Evidence: `dismissingACanceledCommandReportsThatTheKeyMayHaveChanged` (desktop suite, +1 test) drives
all five cases — reversible read null, deletion and rename warnings that say the command may already
have completed and to read the key, HOTP counter warning naming the counter, TOTP calculation null —
and asserts the pending password is wiped in each. `test_hardware_cancel_warning.py` (4 guards) pins
the return contract, the three kind-specific texts, the Compose host showing the notice, and Android's
`interruptedMessage` wiring plus its three string resources.

Not shared, deliberately: the wording is host copy on both sides (Android resources, desktop inline
strings) exactly as the rest of the hardware flow's copy is; only the *rule* — a canceled command is
reported — is now the same. The busy/progress state machines themselves stay host-owned: Android's
dialog/`deviceBusy` lifecycle and the desktop's per-screen `busy` flags are UI orchestration over the
shared handoff, and nothing here claims otherwise.

Not evidenced: no Android device, emulator or real key. The desktop behaviour is proven by the
desktop suite's fake worker and queue, not by a running Compose window; `ComposeMain` itself is only
type-checked.

Validation: 450 core tests, 477 desktop tests (475 passed, 2 skipped; 1 new), 980 Python checks
(4 new), sandbox app checks, boundaries and whitespace clean.

### Rebased branch, 2026-11-20 — the same silence in the seed-export form, and why the other two forms stay as they are

The OATH fix exposed a second instance of the same shape, so the audit continued across every
desktop hardware form that mutates the key:

| Form | Cancels a key mutation? | Before | Now |
| --- | --- | --- | --- |
| OATH rename / delete / counter | yes | desktop closed silently; Android warned | desktop returns the warning (previous slice) |
| Seed export to key | yes — writes a credential | desktop closed silently; Android has `hardware_copy_uncertain` | desktop returns the warning |
| Passkey enrollment | yes — creates a resident credential | both hosts stay silent by design | unchanged |
| Hardware-unlock removal | no — deletes local metadata only | both hosts stay silent | unchanged |
| Unlock recovery | no — read-only | both hosts stay silent | unchanged |

`DesktopHardwareCopy.dismiss` now returns the warning when a write was in flight ("Copy canceled. The
account may already be written to the key; read the key before retrying. Vault unchanged."), and the
desktop Compose host shows it through the notice line as the OATH form does. Selecting or confirming
writes nothing, so closing at those stages returns null.

Enrollment deliberately stays silent on both hosts: a resident credential the key received without
the local envelope cannot unlock anything, and re-enrolling overwrites it, so there is no user action
to recommend — that asymmetry with rename/delete/copy is the difference between "the key may hold
something that matters" and "the key may hold something inert". Recording it here so the next audit
does not re-open it as a defect.

Evidence: `dismissingACanceledCopyReportsThatTheKeyMayAlreadyHaveTheAccount` (desktop suite, +1)
covers selection, confirmation, the write, the pending password wipe and the drained canceled task;
`test_hardware_cancel_warning.py` grew to 5 guards covering the copy form, the Compose wiring and
Android's `hardware_copy_uncertain`.

Not evidenced: no device, emulator or real key; the desktop side is the fake worker and queue of the
desktop suite, and the Compose host is type-checked only.

Validation: 450 core tests, 478 desktop tests (476 passed, 2 skipped; 1 new), 981 Python checks
(5 guards over both forms), sandbox app checks, boundaries and whitespace clean.

### Rebased branch, 2026-11-20 — a text contract for the Apple boundary that nothing here compiles

Every other module in this repository is compiled by a gate in this sandbox: core, ui-model,
desktop, the Compose hosts and the Android sources against stubs. The Apple boundary is not. The
Swift kit and the Kotlin `iosMain` bridge (`IosVaultCrypto`, `VaultProtocol`, the OATH policies) are
only ever built on an Apple machine, so a rename on either side of
`ios/App/Sources/SharedVaultCrypto.swift` → `IosVaultCrypto` would surface weeks later, and a Kotlin
signature change like this branch's `HardwareOathClient.calculate` has nothing checking whether Swift
calls it. (That specific one is safe — no Apple file references `HardwareOathClient` — but nothing
verified that until now.)

`test_ios_kotlin_bridge_contract.py` (5 guards) is a contract table over the boundary:

- the 18 `VaultCryptoProvider` requirements in `VaultCrypto.swift` must match the table exactly, so a
  new requirement cannot be added without stating its Kotlin primitive;
- every table entry must exist as `fun <name>(` in `IosVaultCrypto.kt` **and** be the name the Swift
  adapter calls (`engine.<name>(`), which catches a rename on either side. Two aliases are recorded
  deliberately: `sealWithRandomNonce` → `sealRandom` and `randomBytes` → `random`;
- `VaultProtocol.vaultHeader`/`backupHeader`/`route` and the OATH policy calls
  (`permitsCalculation`, `uniqueMatch`, `codeValidity`, `names`) must exist in `shared-domain` and
  still be called from Swift;
- the result members Swift reads (`bytes`, `failure`, `unsupportedVersion`, `keyBytes`,
  `verifierBytes`) must still be declared on their Kotlin classes;
- no Swift file may import `CryptoKit`/`CommonCrypto`, and the kit's "No Swift cryptographic
  implementation" statement must stay.

Probed by renaming `sealRandom` to `sealRandomNonce` in `IosVaultCrypto.kt`; the guard failed, and the
rename was reverted from a copy rather than with `git checkout`.

Stated plainly, because the distinction matters: **this is a text contract, not a build.** It cannot
prove the framework links, that Kotlin/Native kept the export shape, that the Swift argument labels
still type-check, or that anything runs on a device. The Apple build remains unevidenced here, and
2/7b stays blocked rather than waived.

Validation: 450 core tests, 478 desktop tests (476 passed, 2 skipped), 986 Python checks (5 new),
sandbox app checks, boundaries and whitespace clean.

### Rebased branch, 2026-11-20 — one listed OATH code rule, and why the desktop was the odd host out

Found while reading the Apple kit: three hosts answered "which listed OATH code may I show?" and two
of them disagreed. `HardwareOathClient.list` makes the key calculate every stored code in one
command (`OathSession.calculateCodes()`), so the shared client already carries a code per account.
The phone's page displayed each one while `Account.usableAt(clock())` said the key's window was open.
The desktop form displayed only `request.shown == index` — the single row it had recalculated last —
so immediately after a successful list, every live code rendered "Hidden or expired", and seeing one
required a second device command **and** re-entering the OATH password ("re-enter per operation").
The Apple reader is not a third opinion: `HardwareOathReader` lists credentials without calculating
and calculates one credential on explicit request, because Swift's YubiKit calculates per credential;
`ios-hardware.md` already documents that shape.

The rule stated once, and now applied by both JVM hosts: **a listed code is displayable exactly
while the key's validity window is open** (`Account.usableAt(now)`); no host state may add a
per-row "was calculated here" latch. In `DesktopHardwareOath` the `Request.shown` field and its four
assignments are gone, and `rows()` gates on `account.usableAt(now)` alone. The phone's page already
did this; its `expiredAccounts` set is a repaint latch for a scheduled expiry alarm and only ever
gains an index when the same `usableAt` check fails, so it agrees with the rule rather than widening
it — that is stated here so it is not re-opened as a split.

What this changes for a desktop user: after "Read / refresh accounts", every code the key returned is
visible until it expires, the same as on the phone; "Calculate and show code" still refreshes one
row, and a HOTP row still shows nothing until the user accepts the counter advance (listing does not
advance a HOTP counter, and the shared `OathOperationPolicy.permitsCalculation` still admits that
consent).

Evidence: a desktop test (`listedAccountsShowTheirUsableCodeWithoutACalculateFirst`) pins usable /
expired / HOTP rows and proves nothing is latched as the frame clock advances; the older harness
test that asserted "every listing code is null" was retargeted, not reverted, and now asserts the new
rule from the same fixture. `test_listed_oath_code_rule.py` pins the shared client as the source of
the code, both hosts' gates, the Apple reader's documented per-request shape and the dialog's
nullable code cell per row.

Not evidenced, as before: the desktop window was type-checked and its controller tested headlessly,
never displayed; the Android page compiled against stubs, never run on a device; no real key was
touched. 2/7b stays blocked.

Validation: 450 core tests, 479 desktop tests (477 passed, 2 skipped), 3 UI tests, 991 Python checks
(5 new), sandbox app checks, boundaries and whitespace clean.

### Rebased branch, 2026-11-20 — the phone's clipboard now borrows the desktop's lease

While auditing what the two JVM hosts still answer differently, the clipboard turned out to be a split
that `docs/language-security-assessment.md` had already flagged: `Tools.copyToClipboard` marked a clip
sensitive (API 33 preview) and then forgot it, so a copied password, code or key stayed readable by
other apps until the user copied something else or rebooted. The desktop has had an
`ExpiringClipboard` since the Swing→Compose cutover — thirty seconds, clear only when the clipboard
still holds this app's own value, drop the reference even when the OS clipboard is unavailable — so
the two hosts disagreed about the lifetime of every copied secret.

That class is now `:core` `Utilities/ExpiringClipboard` (its four tests moved with it and run in the
core gate), with two deliberate shape changes:

- the lifetime is stated once as `DEFAULT_TIMEOUT_MILLIS = 30_000L`, and the desktop notice that
  promises "clears in 30s" is pinned against it;
- `Port` gained a `clear()` with a `write("")` default, because a platform can have a real clear.
  Android overrides it with `ClipboardManager.clearPrimaryClip()` (API 28), so the scrub leaves no
  empty clip behind.

The phone's binding is `app/.../Utilities/ClipboardLease`: one lease per process (the scrub must
outlive whichever activity made the copy), driven by the existing `HandlerTimerScheduler`, with a
port that keeps the sensitive marker and retargets itself per copy. `Tools.copyToClipboard` now
delegates and no longer touches `setPrimaryClip`; the stub `ClipboardManager` gained
`primaryClip`/`clearPrimaryClip` and `ClipData` gained plain-text items so the real API shape is what
compiles.

Evidence: the core tests (`expiresAfterThirtySecondsAndOldCallbacksCannotClearANewerCopy`,
`expiryAndClosePreserveOtherClipboardContent`, `closeClearsMatchingValueAndFailedCopyKeepsTheOldExpiry`,
`unavailableClipboardDoesNotPreventTerminalCleanup`) run in the sandbox, and a new `Checks.kt` check
fires the phone's armed expiry through the stub clipboard: the clip is cleared, and a clip another app
wrote in the meantime survives. `test_clipboard_lease.py` (6 guards) pins the single declaration, the
single lifetime, both bindings and the documented limit.

Not evidenced, stated plainly: no device was used, so the Android background-write restriction, the
API 28 behaviour and the toast are untested; the lease drops its reference whether or not the platform
lets it clear, and no phone string claims a scrub.

### Rebased branch, 2026-11-20 — a re-key no longer leaves a key shortcut that cannot work

Android has always deleted its hardware-unlock and biometric wrappers inside the preferences
transaction that publishes new credentials, with the comment "Existing hardware/biometric wrappers
contain the previous vault key; require re-enrollment". The desktop did not: `VaultController` +
`DesktopPasswordChange` re-key the vault, `PasswordVault` publishes the new salt and verifier, and
`hardware-unlock.b64` stayed on disk pointing at the previous key. After a password change the window
still read the record (`ComposeMain` offers key unlock when `readEnvelope() != null`), so it kept
offering a shortcut that could only fail, and the dead wrapped key kept sitting beside the vault.

The rule now lives where the key actually changes, which is the credential publication path every
password operation already goes through (create, rekey, container conversion): `PasswordVault` calls
`settings.vaultKeyReplaced()` right after the new strings and integers are written. `KeyValueSettings`
gained that member with an empty default — the same convention the port already uses for `keys()` —
so adapters without wrapper records keep compiling:

- the desktop adapter (`DesktopSettings`) deletes the sibling `DesktopStorage.HARDWARE_UNLOCK_FILE`
  record, best effort, and only that file;
- Android keeps its transactional invalidation, which must stay inside the same preference commit to
  stay atomic with the key change; the port default is a no-op there and the guard pins the existing
  `HardwareUnlockStore.clearOnVaultChange`/`BiometricKeyStore.clearOnVaultChange` pair.

Deletion is best effort on purpose, because a stale record cannot open the vault: `readEnvelope()`
still re-validates the envelope, and unlocking with the old key fails authentication. A file that
cannot be deleted is refused rather than trusted.

Evidence: a `:core` test drives create / open / failed rekey / completed rekey against a settings fake
and asserts the hook fires only when credentials are actually published; a desktop test writes a real
envelope record beside a real vault directory, changes the password, and asserts the file is gone —
then that a refused rekey leaves it in place. Both run in the sandbox gates.
`test_rekey_invalidates_wrappers.py` (6 guards) pins the port default, the call site, the single file
name, the desktop adapter's delete, the absence of a second copy in `VaultController`/the rekey
owners, and Android's transactional pair. Probed by deleting the call: the guard failed, and it was
restored from a copy.

Not evidenced: no Android device, so the prefs-transaction path is unchanged but unexecuted here; the
desktop path is executed headlessly, never in a window.

### Rebased branch, 2026-11-20 — a platform name with no catalog, and the drift it was hiding

Auditing the Apple kit's preference vocabulary (`PreferencesSettings.swift`) against
`core/.../PreferencesExport.kt` turned up two things, neither visible from either side alone:

1. **`ios` is a platform name with no catalog.** Kotlin declares `PLATFORM_IOS = "ios"` and the Swift
   kit declares the same name plus the iOS key set, but `catalogFor("ios")` returns `emptyList()`.
   `export(…, platform = "ios")` therefore wrote a document with zero settings and reported every
   stored key as skipped, and `import(…, platform = "ios")` applied **zero** settings and returned a
   normal `Import` — which reads exactly like "your settings were restored". Both entry points now
   refuse a named platform that has no catalog (`UnsupportedPlatformException(platform)`) instead of
   exchanging nothing quietly; Android and the desktop still round-trip, and the Swift vocabulary is
   unchanged, so adding an iOS catalog later is a matter of filling in one list.
2. **The device-bound list was missing the iOS quick-unlock key.** The Swift kit names it
   (`PreferencesExport.quickUnlockKey = "biometric_unlock"`, documented as device-bound) and the
   shared `neverExported` list — whose whole purpose is to state *why* a key cannot travel — did not
   mention it. It does now (`IOS_QUICK_UNLOCK`), which also lets a guard check every key the kit
   writes against the shared catalog.

The same audit started a wider check of the values the kit restates, because none of them is compiled
here: `test_ios_constant_mirrors.py` (5 guards) now compares the Swift mirrors against their Kotlin
originals for the Argon2id parameters, the KDF names, the legacy PBKDF2 bounds, the backup/container
magic bytes, the envelope domain string, the preferences format/version/platforms and the token
defaults. **No drift was found** — every mirrored value matches today — and the guard fails on an
unmapped addition, so drift cannot arrive unnoticed. Probed both ways: changing
`argon2Iterations` in Swift and adding an unmapped constant each failed, and both were reverted from
copies.

Not evidenced: Swift still does not compile here, so the guard is a text contract over unbuilt code —
it proves the two sides agree today, not that either builds or that an iOS client exists to use them.

### Rebased branch, 2026-11-20 — the hardware page's key format stops being written twice

The Android OATH page builds one `PortableToolItem` key per command and parses that same key back when
the user taps it. The format was written twice in one file: `"account:$listRevision:$index"`,
`"delete:…"`, `"rename:…"`, `"next:…"` on the way out, and `key.split(':')` plus `parts.size != 3`,
`parts[1].toIntOrNull() != listRevision` on the way in. A mismatch between the two is invisible — the
row renders, the tap falls into the `else` and returns, and nothing logs or warns. Nothing in this
repository drives that page: it needs a device, a real key and a live vault session.

The vocabulary now lives in `ui-model` `HardwarePageAction`, next to the other frame-layer rules:
the four page commands (`list`, `copy`, `enroll`, `remove`) and the four account commands
(`account`, `delete`, `rename`, `next`), one `accountKey(revision, index, action)` constructor and one
`parseAccountKey(key, revision)` reader that also owns the staleness rule — a key minted for an earlier
list revision addresses a row that may no longer exist, so it is refused instead of being resolved
against the new list. The page renders and dispatches through those two functions; the inline literals
and the local `split(':')` are gone.

Evidence: `HardwarePageActionTest` (4 tests) runs in the `compile-ui` gate and covers the round-trip
for every account command, the stale-revision refusal, malformed and foreign keys (`""`, `account`,
`account:1`, `account:1:2:3`, non-numeric parts, unknown prefixes, negative indices, and each primary
command), and that the primary commands stay distinct from the account prefixes. The activity itself
compiled in `run.sh` against the shared vocabulary. `test_hardware_page_action_keys.py` (4 guards)
pins the vocabulary, the render/dispatch call sites, the absence of the old inline format, and that
the pinned `ui-model` test set still includes the round-trip test.

Two guards were retargeted rather than reverted: the pinned `ui-model` test-file set in
`test_compose_ui_module.py` gained `HardwarePageActionTest.kt`, and
`test_shared_ui_feedback.py` stopped asserting the inline key literal and now asserts the shared
call sites — the old assertion pinned exactly the duplication this change removes.

Not evidenced: the page still cannot be run here, so this proves the format round-trips and the
staleness rule holds, not that a tap on a device reaches the key.

### Rebased branch, 2026-11-20 — a hardware unlock in flight can be abandoned on every host

The last 5b item is the busy envelope. It is host UI — a dialog, a `busy` flag, a progress window —
and nothing here moves it into common Kotlin. Auditing it host by host for a difference that *matters*
found one: **every host but the desktop lets the user give up on a hardware unlock that is waiting for
a key.**

Android's busy dialog has a Cancel action (`cancelUnlockAttempt`) that dismisses the progress window,
cancels the discovery, wipes the PIN and returns to the form; the iOS transport dialog's
"Cancel / back to password" action is not gated on `busy` at all. The desktop's `HardwareUnlockDialog`
swallowed every dismissal while `busy` — both the dialog-level dismiss and the button, which was
`enabled = !busy` — and `DesktopHardwareUnlock` had no cancel entry point. A key that is never touched,
or a touch prompt left over from a removed key, therefore held the desktop for as long as the PC/SC
read blocked, and the only exit was killing the application. Nothing in the sandbox could notice:
the desktop suite drives the adapter, not the dialog.

`DesktopHardwareUnlock.cancel()` now abandons the attempt in flight, with the consequences the other
two hosts already have: the attempt's cancel token stops the protocol and withdraws a waiting touch
prompt, the shared handoff wipes an untaken PIN, and **a canceled attempt delivers nothing**. The last
part is new rather than implied: `recover` may already have returned a key by the time the cancel
lands, and `open` may even have produced a loaded session, so the adapter now remembers the abandoned
attempt and hands any result it still produces to `DesktopUnlockOperation.discard` instead of the
host — a discarded `Loaded` destroys its entries and key, so a cancel can never install a vault and
never shows a failure text either, which is what the phone does when its progress dialog is dismissed.
`cancel()` returns false when no attempt is running, so a stale press cannot abandon a later one, and
`close()` clears the marker so it cannot leak into a future attempt.

The shared `HardwareUnlockDialog` gained the affordance instead of the desktop growing a second copy:
`onCancel` defaults to `onDismiss` (the Android bridge passes `busy = false` and keeps its own
dismissal), dismissal while busy now calls it, the dismiss button stays enabled and reads "Cancel
attempt", and the busy line says what canceling does — the PIN is discarded, nothing is unlocked,
password unlock stays available — so the escape is not silent. The desktop host wires it to
`hardwareUnlock.cancel()` and closes the dialog.

Evidence: three desktop tests (`DesktopHardwareUnlockTest`, +3) drive the adapter with a queued worker
and UI dispatch — a cancel landing inside `open` leaves the recovered key destroyed, the `Loaded`
session undelivered and the busy envelope closed (`true, false`) with nothing reported; a cancel before
the worker runs leaves the recover function uncalled and the PIN wiped; a cancel after delivery is
refused. Probing the drop rule (delivering the result anyway) fails the first two, and restoring the
old dialog/wiring fails two of the new Python guards, so both halves have teeth.
`test_hardware_busy_cancel.py` (5 guards) pins the adapter's cancel and drop rule, the dialog's
busy-time cancel and its copy, the desktop wiring, and the Android/iOS escape hatches, so the parity
cannot silently regress on any host.

Deliberately not changed, and stated as host-owned asymmetry: the desktop's **enrollment** form still
refuses dismissal while busy and still blocks normal window close (`HardwareEnrollmentDialog`'s
`secondaryWarning` tells the user so and says not to force-quit). Enrollment is lock-first — the vault
is locked before the worker starts and the local record is replaced at the end — so abandoning it
mid-write has different consequences from abandoning a read, and Android's cancel there ends in a
failure message rather than a return to the form. Making that match would mean re-deciding the
lock-first order and the window-close policy together; it is not claimed here.

Not evidenced: no desktop session, phone, emulator or key ran. The dialog change is composed but
unexecuted (there is no Compose test runtime here), the desktop behaviour is proven against fakes, and
whether a real touch prompt is actually withdrawn by the yubikit `CommandState` cancel hook is
hardware behaviour that stays open in chunk 2.

### Rebased branch, 2026-11-20 — the hardware account label is one rule instead of three spellings

The label of an account a key lists is built from strings the key supplies, so it is attacker
controlled: a bidi override in an issuer can reorder the row that a delete or rename confirmation
names. Each host wrote that rule itself, and they had already drifted. The phone joined with `" / "`,
trimmed, cut at 256 and fell back to the `hardware_unnamed` resource; the desktop joined with `" — "`,
did not trim, cut at 512 and had no fallback at all (a key with a blank account name produced a
dangling separator); the Swift hosts join `" — "` inline in the hardware seed picker twice, without
dropping a blank part and with no character replacement or bound. The desktop's own test pinned the
sanitising *behaviour* while the phone's pinned neither, so nothing compared the two.

`ui-model` `HardwareAccountLabel` now owns the rule: drop blank parts, join with `" — "` (the separator
the desktop and the Apple hosts already used), replace every control, U+2028, U+2029 and Unicode format
character with a space, trim, bound to 256 characters and trim the cut so no trailing space survives.
The empty case takes the host's text — that is copy, and it stays host-owned: the phone passes
`R.string.hardware_unnamed`, the desktop passes its own `"Unnamed account"`. The Android page's
`displayName` and the desktop `DesktopHardwareOath.rows` are now one call each; the phone's vault
candidates in `openCopyChooser` go through the same function, so a picker row and a confirmation
cannot disagree. The phone's label therefore changes from `GitHub / alice` to `GitHub — alice` and its
desktop-side bound from 512 to 256 — the drift this removes, not a new decision.

Evidence: `HardwareAccountLabelTest` (4 tests, in the `compile-ui` gate) covers the join with every
blank shape, the control/line-separator/format character set, the bound including the trailing space a
naive `take` leaves, and the host-supplied fallback. The existing desktop test
`keyLabelsCannotSpoofDestructiveConfirmationWithDirectionalControls` now exercises the shared rule and
still passes; removing the character replacement from it makes that test fail, and re-spelling the
label in the Android page makes two of the new Python guards fail, so both halves have teeth.
`test_hardware_account_label.py` (5 guards) pins the rule's constants and character set, both call
sites, the pinned test file, and the Apple mirror record.

Three guards were retargeted rather than reverted, because each pinned the duplication this change
removes: the account-picker sandbox check now expects `Example  — alice  bob` and additionally asserts
the surviving-string property (so a later separator change does not silently weaken it), the
copy-chooser sandbox check expects `Example — alice`, and
`test_hardware_key_wiring.py::test_uncertain_hotp_and_key_writes_are_not_misrepresented` no longer
requires the activity to spell `Character.getType(...) == Character.FORMAT` itself — it pins the shared
call and checks the character set where it now lives.

The Apple copies are **recorded, not fixed**: `ComposeVaultHost.swift` still builds both hardware
labels inline, which keeps a blank issuer's dangling separator and applies no replacement or bound.
That file compiles only under Xcode, which this environment does not run, so
`docs/ios-swift-kit-inventory.md` now lists it as a host-side copy of a shared rule, and the new guard
asserts that the record still matches the Swift source.

Not evidenced: no desktop session, phone, emulator or Apple runtime ran. The label is proven by unit
tests and by the type-checked hosts, not by a rendered row.

### Rebased branch, 2026-11-20 — a copy candidate is named by the same rule as a listed account

Extracting the account label exposed the same rule's second context: the entry a user picks to export
to the key. The phone ran the picker's labels through the account rule and showed no type; the desktop
spelled `"$issuer — $label ($type)"` inline, so a blank issuer produced a dangling separator and a
control or bidi character in an imported entry's issuer reached the row unsanitised — the one place
left where nothing bounded an attacker-controlled label. Both listed the same vault, in two shapes.

`HardwareAccountLabel.forCopy` now composes the candidate's label from the same account rule plus the
entry's own protocol token (`TOTP`/`HOTP`, never a translated string), and both hosts call it. The
phone therefore gains the type it never showed, and the desktop gains the sanitising, the blank-part
handling and the bound it never had — one rule with one behaviour instead of two shapes that each
looked right on its own host. The suffix is dropped for an empty type, so a host that offers a
non-OTP candidate still gets a plain label.

Evidence: `HardwareAccountLabelTest` gained a fifth test (5 now, in the `compile-ui` gate) covering the
suffixed label, a blank issuer, the sanitising and bound carried through the suffix, an empty type, and
the case where only the type survives (which must still name the account, not produce a bare
`(HOTP)`). Re-spelling the desktop's inline template fails the new Python guard, which also pins both
call sites and the host fallback copy. One sandbox check was retargeted, not reverted: the copy-chooser
check now expects `Example — alice (TOTP)`.

Not fixed, still recorded: the Apple seed picker builds its own labels inline
(`ComposeVaultHost.swift`, two places) without a type, blank handling, replacement or bound; that is in
the Swift kit inventory as a host-side copy of this rule and cannot be compiled here.

Not evidenced: no desktop session, phone, emulator or Apple runtime ran, and no key was present.

### Rebased branch, 2026-11-20 — an empty copy picker is never shown

The copy-to-key picker offers the vault entries that can be written to a key, and the two JVM hosts
disagreed about the empty set. The phone refuses to open the dialog and says no compatible TOTP or HOTP
account exists (`hardware_no_candidates`); the desktop built the request from
`state.entries().filter { canCopy(it) }` and opened the dialog regardless, so a vault with nothing
copyable produced a picker with no rows — a dead end that explains nothing, and the one refusal in this
flow the desktop did not have.

`DesktopHardwareCopy.open()` now returns `OpenResult`: `OPENED`, `NOTHING_TO_COPY` when the candidate
set is empty, and `REFUSED` when the owner is closed, the vault is locked or a request is already
pending. The two failure cases stay distinct on purpose — a host that showed "nothing to copy" for a
locked vault would be lying — and the request is created only after the empty check, so an empty
`Request` can no longer be published at all. The Compose host shows the phone's sentence through the
same transient notice line it already uses for copy warnings and clipboard failures.

Evidence: a new desktop test drives all three outcomes on one owner — a NOTE-only vault yields
`NOTHING_TO_COPY` with no pending request, adding a TOTP entry yields `OPENED` with one label, a second
open while one is pending and an open after `lock()` both yield `REFUSED` (+1 test, 481 total).
`test_hardware_copy_candidates.py` (3 guards) pins the enum and the order of the empty check before the
request, the host's sentence, and that the phone still refuses with its own resource; removing the
empty check fails the guard.

Not evidenced: no desktop window, phone or key ran. The refusal is proven against a real
`DesktopVaultState` and type-checked host code, not by clicking the button.

### Rebased branch, 2026-11-20 — one "require touch" default when a seed is copied to a key

A copied account either requires a touch on the key for every future code or it does not, and if it
does not, anyone holding the key can read a code from it. The three hosts answered differently, and
none of them said why: the desktop always required a touch and hid the choice (`requireTouch = true`
written into its copy lambda), the Apple seed picker defaulted its toggle to on
(`draft["hardwareSeedTouch"] ?? "true"`), and the phone's checkbox started **unchecked** — the shared
dialog's `initialRequireTouch` defaulted to `false` — so the ordinary path on the phone produced a
key-held account with no touch requirement at all. Two hosts treated the safe value as the default; the
third treated it as an opt-in, in the one flow where the difference is not visible afterwards.

`DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH = true` now sits in `HardwareCopyDialog.kt` next to the shared copy
notice, `initialRequireTouch` defaults to it (so the phone's checkbox starts checked and the user opts
*out*), the desktop copies with the constant instead of its own literal, and the Android ComposeView's
non-checkbox fallback — which hardcoded `false` for a path a future host could call — uses it too. The
Apple toggle already defaulted to on, so nothing changes there; the guard keeps it that way.

One guard was retargeted, not reverted: `test_compose_ui_module.py` pinned the desktop's
`requireTouch = true` literal, and now pins the constant plus the desktop's use of it.

Evidence: `test_hardware_copy_touch_default.py` (4 guards) pins the constant and the dialog's default,
the phone's use of the label without an override, the desktop's constant-not-literal copy, and the
Apple toggle's default. Reverting the dialog default to `false` and the desktop literal to `true` fails
two of them. `compile-ui` type-checks all three JVM hosts against the change (395 frame-layer tests,
the desktop-compose host and the Android ComposeView seam), and the desktop suite is unchanged at 481.

Not evidenced: no phone, desktop window, Apple runtime or key ran. The phone's checkbox starting checked
is source- and type-level only; whether the key actually demands a touch for such an account is hardware
behaviour that stays open in chunk 2.

### Rebased branch, 2026-11-20 — the account-name rule is one rule for every list that shows one

The rule extracted for the hardware rows has three more callers, and two of them were the worst copies
yet. The phone's Google-export import preview built its own `safeText` — it *removed* control and
format characters instead of replacing them with a space, cut at 100 characters, and never treated
U+2028/U+2029, which are line and paragraph separators rather than ISO control characters: a single
imported name carrying one of them forged an extra line in the list of accounts about to be imported.
The desktop's email and Thunderbird export pickers joined `" — "` with no character work at all, in the
one place where a mis-read row exports the wrong account's plaintext.

`HardwareAccountLabel` is now `AccountLabel`, because it no longer describes one flow: it is the display
rule for any account name that came from outside the vault — a security key, a QR, an imported CSV. It
gained two properties the copies needed and the rule did not have: `maxChars` (default `MAX_CHARS`, so
the twelve-row preview can ask for 100 without spelling the rule again) and dropping a part that
repeats the previous one (`issuer == label`, which the export pickers did with `.distinct()` and the
hardware rows did not). The phone's preview, both desktop export pickers, the hardware page, the OATH
rows and the copy candidates now all call it; the only host-owned thing left is the text shown when
nothing printable survives.

Behaviour that changes, deliberately: the phone's preview replaces characters instead of deleting them
(so a name cannot be silently rewritten), treats the Unicode line separators, and shares the join with
everything else; the export pickers gain the character replacement, the bound and the fallback they
never had. The dedupe is new for the hardware rows too — an account the key lists as `GitHub`/`GitHub`
now reads once.

Evidence: `AccountLabelTest` (7 tests in the `compile-ui` gate, +2) adds the repeated-part case (exact
repeat dropped, different casing kept) and the shorter-bound case, including a degenerate bound that
must still produce a character rather than a blank row. `test_account_label.py` (8 guards, replacing
the 5 hardware-only ones) pins the rule, all five JVM call sites, the preview's own bound, the export
pickers' refusal to build titles themselves, the pinned test file, and the Apple mirror. Reverting the
email picker and the preview to their old spellings fails two of the guards.

Recorded, not fixed: the Swift hosts still join `" — "` inline in the hardware seed picker; the
inventory says so and the guard keeps that statement true. The Apple app has no equivalent of the
phone's import preview, so nothing there mirrors the separator gap.

Not evidenced: no phone, desktop window or Apple runtime ran. The preview and the pickers are
type-checked and guarded at source level; that an imported name with U+2028 really produced a forged
line was read from the code, not reproduced on a device.

### Rebased branch, 2026-11-20 — the account-name rule lives in common code

The rule the previous entry put in `AccountLabel` lived in `ui-model/jvmHostMain`, which is the JVM
host adapter source set. The Apple app has the same class of name — the Google-export import preview —
and it had written the rule itself, in `MigrationPresentation.clean`, in common code. So there were
still two implementations, and the one the Apple build compiles was the copy just declared obsolete.
The preview's copy also deleted line and paragraph separators, so `alice\u2028bob` became `alicebob`
instead of `alice bob`, and it cut at 100 characters by hand.

`domain.AccountName` in `shared-domain` now owns the rule in common code (`of`, `forCopy`, `sanitize`,
`truncate`); `AccountLabel` and its test are gone, `MigrationPresentation.preview` calls
`AccountName.of(..., maxChars = PREVIEW_CHARS)` and its private `clean` is gone, and the six JVM call
sites import `domain.AccountName`. Deliberate change, preview only: it now shares the repeat dedupe and
never splits a surrogate pair at its 100-character cut. The hardware rows, OATH rows, copy candidates
and export pickers behave as the previous entry left them.

Evidence: `AccountNameTest` (8 tests) sits in `ui-model/desktopTest` because that is the test source set
a gate here runs — `shared-domain/src/commonTest` is compiled by Gradle only, so a test there would not
have executed. `test_account_name.py` (9 guards) pins the rule, the preview's call and the absence of a
private cleaner, all six call sites, the pinned test file and the Apple mirror; `Checks.kt` pins
`Example — alice bob` through the real `HardwareKeyActivity.displayName`.

Not evidenced: no phone, desktop window or Apple runtime ran, and no Swift/Xcode build did. The Apple
path is read from `VaultStore.swift`, not executed. `ComposeVaultHost.swift` still joins
`issuer + " — " + label` inline for the hardware seed picker — recorded in
`docs/ios-swift-kit-inventory.md`, not fixed.

### Rebased branch, 2026-11-20 — a fresh vault searches every field on every host

A vault that had never narrowed its search covered `label` and `issuer` on Android and
`label`/`issuer`/`tags` on the desktop and the Apple host. Same vault, same query, different rows: the
desktop found an entry because one of its tags matched and the phone did not, until the user opened
the search-fields screen and noticed `tags` was not selected. Android also disagreed with itself — a
stored value that resolved to no known field fell back to every field, while a fresh install used two.
The Android answer came from the `settings_defaults_search_includes` resource array; the other two came
from their field catalog. The sandbox pinned the divergence: it asserted the first-run value was
exactly `setOf("label", "issuer")` and that the settings dialog opened with two of three boxes checked.

The answer is now "every field the host offers", spelled as the catalog: `Settings.getSearchValues`
derives its default from `Constants.SearchIncludes.values()`, `VaultFilter.DEFAULT_SEARCH_INCLUDES` is
`Constants.SearchIncludes.values().toList()` instead of three hand-written names, the desktop fallback
and the Apple `storedSearchIncludes` already answered with their whole catalog and stay that way. The
Android resource array stays because `preferences.xml` renders a multi-select from it, and
`AppPreferences` seeds first run from that array so the screen and the stored value cannot disagree —
so the array is now pinned to the catalog rather than trusted.

Behaviour that changes, deliberately: a fresh Android install searches tags by default, which is what
the other two hosts already did, and the search-fields screen opens with every box checked. A stored
selection is untouched; only the "never chosen" case moves.

Evidence: `test_search_field_defaults.py` (8 guards) pins the catalog's three lower-case tokens to both
the offered-values and the default array, asserts `Settings` derives instead of reading the resource
copy, pins the shared filter and the desktop/Apple fallbacks to "every field", and pins the sandbox
resource stub to the shipped array. The sandbox checks that failed while the divergence existed now
assert the catalog: a fresh preference file seeds every field, and the search dialog's initial
selection is every index. Reverting a single array item, or the derivation in `Settings`, fails a guard.

Not evidenced: no phone, desktop window or Apple runtime ran, so "a tag search finds the entry on a
fresh install" is a source-level statement about the stored defaults, not an observed search. Whether
the Android multi-select *renders* the new default box as checked comes from `preferences.xml` plus the
seeded value, not from a launched activity.

### Rebased branch, 2026-11-20 — an imported setting means the same thing on the host that reads it

The portable preferences exchange moves a document between the phone and the desktop. The phone
stores display settings the way Android's list preferences do: lower case, and trimmed on read. The
desktop read four of them — card layout, label display, tag rule and sort order — with
`Enum.valueOf`, which accepts only the exact spelling. So a document exported from the phone applied
cleanly and then read as the fallback on the desktop: `full` became `DEFAULT`, `multiline` became
`TRUNCATE`, `and` became `OR`, `issuer` became `UNSORTED`. The import reported those keys as applied,
because they were written; nothing told the user their card layout and tag rule had not moved, and an
export from the desktop written in that lower case would have been dropped the same way on the next
read. Android, for its part, had trimmed and ignored case for longer — with a comment recording the
Turkish-locale crash that came from uppercasing `single` into `SİNGLE` before `valueOf`.

`core` `PreferenceTokens` is now the one answer: `parse(values, raw, fallback)` trims, compares
letters without a locale, and answers the fallback for an absent or unknown token;
`parseOrNull(values, raw)` is the same rule for the stored search-field list, where an unknown entry
has to be dropped rather than replaced by a field the user never chose. `Settings` calls it for the six
display tokens (sort mode, card layout, tag rule, label display, both tap modes) and for that list;
`VaultController` calls it for its four. The three Android reads that must not fall back silently — the
encryption type, the auto-backup mode and the default backup type — deliberately keep their own
validated read, because answering `PASSWORD` or `OFF` for a corrupt token would be a downgrade, not a
default.

Behaviour that changes, deliberately: the desktop accepts a lower-case or padded token, so an imported
setting now takes effect; Android's six reads are unchanged in behaviour and only moved onto the shared
rule. No stored value is rewritten on read.

Evidence: `DesktopPreferenceTokenTest` (4 tests, part of the desktop suite, which moves 481 → 485)
writes what a phone export writes — `full`, `multiline`, `and`, `issuer` — through the real
`VaultController` and a real settings file on disk, asserts the four readers, asserts padded and
unknown tokens still fall back, and asserts the shared parse is Turkish-safe. `test_preference_token_parsing.py`
(7 guards) pins the shared rule, all six Android call sites, the four desktop ones, the absence of any
other `valueOf` in `VaultController`, the three reads that must stay strict, and the pinned test;
reverting one desktop reader to `valueOf` fails the desktop test and the guard.

Not evidenced: no phone, desktop window or real preferences document ran through the UI. That a
phone-exported file is written with lower-case tokens is read from the resource values and the seeding
code, not from an exported file; the exchange is exercised at the controller and store level here.

### Rebased branch, 2026-11-20 — a code is grouped the same way on every host

One eight-digit code read three ways. The phone grouped from the right at the configured size —
`18948850` was `18 948 850`, a Steam code `7BCDF` was `7B CDF`. The Apple host chunked the same string
from the left — `189 488 50`, `7BC DF`. The desktop, when the user had never chosen a size, split 6-
and 8-digit numeric codes into halves and left every other code alone — `1894 8850`, `7BCDF`. All three
read the same portable preference (`ui_split_group_size`, `0`/`2`/`3`), so they disagreed about what
the user had already chosen, and the desktop's "never chosen" case was a fourth rule rather than the
default size the other two hosts use.

`ui-contract` `PortableCodeFormat.grouped` is now the one rule: right-aligned chunks at the configured
size, `DEFAULT_GROUP_SIZE` (3) when nothing was chosen, `groupSize <= 0` shown ungrouped. It also gained
`normalizeGroupSize`, the `0`/`2`/`3`-else-default reading the three hosts each spelled themselves. The
desktop reaches it through `TokenDisplay.group` (the halves branch and `MAX_GROUPED_DIGITS` are gone),
the Apple host already called it and now gets the right-aligned answer, and `core` `TokenFormat` lost
its duplicate `groupFromRight` — the Android facade `Tools.formatToken` delegates to the shared rule
instead, so the legacy phone card and the Compose card cannot disagree either.

Behaviour that changes, deliberately: an eight-digit code reads `12 345 678` on the desktop and the
iPhone (it was `1234 5678` and `123 456 78`), a Steam or mOTP code reads `7B CDF` / `693 ae2` (it was
`7BCDF` / `693 ae2` on the desktop and `7BC DF` on the iPhone), and a 7-digit code is now grouped
(`1 234 567`) rather than shown whole on the desktop. The phone's rendering is unchanged, the stored
value is untouched, and grouping still happens only on the way to the screen: the copy and speak paths
are separate and still take the stored digits.

Evidence: `PortableCodeFormatTest` (the Apple-facing table, now asserting `18 948 850` and `2K M2P`) and
`TokenDisplayTest` (three tests replacing six) both run in the `compile-ui` gate, and the latter now
compares the desktop's answer to the shared rule for every shape it covers, including the unchosen
case. `Checks.kt` already pinned the Android answer — `Tools.formatToken("12345678", 3) == "12 345 678"`
— and passes against the delegated implementation. `test_code_grouping.py` (6 guards) pins the
right-aligned rule and the absence of `code.chunked(`, the three stored-size readers agreeing on
`0`/`2`/`3`-else-3, the default size being 3 in the resource, the Apple fallback and the constant, the
two Apple call sites passing `store.tokenGroupSize`, the absence of `groupFromRight`, and the pinned
tests. `compile-ui` moves 398 → 395 frame-layer tests because three assertions became one shared
comparison.

Not evidenced: no phone, desktop window or Apple runtime ran. The Apple change is the same Kotlin
function it already called, re-implemented in shared code, so it carries the same "not compiled here"
caveat as the rest of the Swift-side record; nothing shows a rendered card.

### Rebased branch, 2026-11-20 — a concealed code is concealed by one rule

Three spellings of "hide the digits" were shipping. The JVM frame adapter pre-masked each card with
`TokenDisplay.mask`, the render contract masked the value again with its own copy of the character, and
the Apple adapter substituted the fixed string `"••• •••"` — six dots for *every* code, whatever its
length or grouping. So a concealed eight-digit code read `•• ••• •••` on the phone and the desktop and
six dots on the iPhone, and two mask characters had to be kept in step by hand.

`VaultCardContent` is the only masker now: it replaces each character of the grouped code with
`MASK_CHARACTER` (U+2022), keeps the grouping spaces so the mask has the code's own shape, and drops
the previous code while the card is concealed. Both frame adapters pass the code and the visibility
flag — `token = card.token, tokenVisible = card.tokenVisible` on the JVM side, `token =
card.code.takeIf { card.hasCode }` with `tokenVisible = card.revealed && card.hasCode` on the Apple
side — and `TokenDisplay.mask` is gone. The Apple host now hands over the grouped code whether or not
the card is revealed, which is what the contract needs to mask it in that code's shape. Both frames
already redact their `toString()`, and that stays pinned, because a frame now carries a concealed code
rather than an empty string.

Behaviour that changes, deliberately: a concealed card on the iPhone shows the mask of its own code
(`•• ••• •••` for an 8-digit code, `•• •••` for a Steam code) instead of six dots; the phone and the
desktop look the same as before. Nothing reveals earlier than it did: `tokenVisible` still comes from
the reveal state, the renderer still greys the masked text, and accessibility descriptions are only
attached when the token is visible.

Evidence: `VaultRenderContractTest` gains three tests — the Apple adapter's mask tracks the code's shape
for 6-, 8- and Steam-shaped codes, the frames carry the code while only the contract masks it, and a
`PortableCard` never prints its code. The two existing concealment tests (JVM frame and portable frame)
pass unchanged against the single rule, so `compile-ui` moves 395 → 398. `test_concealed_code.py`
(7 guards) pins the mask character and the property that uses it, both adapters passing the code,
the absence of `TokenDisplay.mask` and of the fixed placeholder, the Apple host's call site, and the
pinned test. `test_compose_ui_module.py` and `test_ios_app.py` were retargeted from the two removed
spellings to the contract's rule.

Not evidenced: no phone, desktop window or Apple runtime ran, and no Swift/Xcode build did — the Apple
card is rendered by shared Kotlin either way, and nothing here shows a rendered card on any host.

### Rebased branch, 2026-11-20 — the card's action row is in one order

`portableCardContent` (the Apple path) built a card's action row as Reveal, Copy, Copy account, Copy
password, Enter PIN, Move up, Move down, Next code, Connection details, Edit. `vaultCardContent` (the
phone and the desktop) built Copy, Copy account, Copy password, Enter PIN, Next code, Reveal, Connection
details, Edit. The rows were exact mirrors of each other, and the test that compared them said so in
its own code: it reversed the Apple list before asserting equality. So an iPhone card offered Reveal
where the other two hosts offered Copy, and the same row read in the opposite order depending on the
device — for the actions that hand over a secret, that is the difference between the primary action and
the last one.

The shared adapter now emits the row in the order the phone and the desktop already drew it, with the
Apple-only reorder pair leading the row in place of the drag handle those two hosts use instead.
Nothing else about the row changes: the same commands are emitted under the same conditions, and
`dispatchVaultCardCommand` is untouched.

Behaviour that changes, deliberately: on the iPhone, Copy (and the other secret-copying actions) lead
the row and Reveal follows them, as on the other two hosts; the move pair moves from the middle of the
row to its leading edge, where the phone's drag handle sits. No command appears or disappears.

Evidence: `VaultRenderContractTest` gains one test that pins the complete order of both adapters — the
Apple row including the move pair, the JVM row without it — and the existing comparison test drops the
`.reversed()` it needed, so it now asserts the same sequence rather than a mirrored one. `compile-ui`
moves 398 → 399. `test_card_action_row.py` (5 guards) pins the relative order in both adapters, the
move pair leading the Apple row, the JVM's freedom from a move command, Reveal following Copy, and the
comparison test no longer reversing the Apple list.

Not evidenced: no phone, desktop window or Apple runtime ran. Button order is asserted on the frame
both hosts render (the shared `VaultCardContent.actions` list), not observed on a screen.

### Rebased branch, 2026-11-20 — a card's words are in one catalogue

A HOTP card on the iPhone read `Counter: 42`; on the phone and the desktop it read `Counter 42`. The
phone built that line from `VaultStrings.counterLabel`, which Android fills from a translated resource;
the Apple host built the whole sentence in Swift, colon included, so no locale could change it. The
label for an OTP entry with nothing to show disagreed the same way: `No code yet` on the phone, an em
dash on the iPhone, because the Apple path never passed the contract's `noCodeLabel` and took this
module's fallback instead. Only `PIN required` happened to agree, and it was spelled twice to get
there.

`ui-contract` now holds a `PortableCardText` catalogue with those three labels and `counter(label,
value)`, the one format of the counter line. `VaultRenderContract`'s defaults are those constants,
`VaultStrings`' defaults are the same constants (so Android's translated resources still override them,
but nothing else can invent a different shape), `VaultStrings.counterText` and both adapters format
through `PortableCardText.counter`, and the Apple host now hands over the counter's own text
(`"\(entry.counter)"`) instead of a sentence. `ui-contract` still declares no dependencies.

Behaviour that changes, deliberately: on the iPhone a HOTP card reads `Counter 42`, and an OTP entry
with no code available says `No code yet` instead of `—`. The phone and the desktop look the same as
before. `PortableCard.counterLabel` now carries only the counter, never a label — the field is the
value, the catalogue is the wording.

Evidence: `VaultRenderContractTest` gains `theCardsOwnWordsAreTheSameOnEveryHost`, which renders one
HOTP card through both adapters and asserts the counter line and the no-code label match; the existing
HOTP fixture now feeds `counterLabel = "42"`. `compile-ui` moves 399 → 400. `test_card_wording.py` (5
guards) pins the catalogue's three constants and the single format function, both defaults delegating
to it, both adapters formatting through it, the Apple host passing the bare counter, and the pinned
comparison test. `test_native_compose_foundation.py` was retargeted from the old inline counter
expression to the shared call; `scripts/kotlin-sandbox/run.sh` lists the new file, since that check
enumerates sources instead of globbing them.

Not evidenced: no phone, desktop window or Apple runtime ran, and no Swift/Xcode build did — the
wording is asserted on the frames both adapters produce, not read off a screen.

### Rebased branch, 2026-11-20 — the account offered to a security key is named by the shared rule

The Apple seed-export picker built every row itself: `entry.issuer + " — " + entry.label`, twice — once
for each candidate row and once for the "Selected account" row of the confirmation. That join was the
last host-side copy of the account-name rule the iOS inventory still recorded, and it differed from
`AccountName` in four ways: a blank issuer kept a dangling separator, an issuer that repeated the label
was shown twice, a name carrying a bidi override or a line separator (a name from a key, a QR or an
import is attacker-controlled) reached a row that names what is about to be written to a key, and
nothing bounded the length. It also dropped the type: Android's `openCopyChooser` and the desktop's
`DesktopHardwareCopy.Request` name candidates with `AccountName.forCopy(issuer, account, type, UNNAMED)`,
so those pickers read `GitHub — alice (TOTP)` while the iPhone read `GitHub — alice` — on the screen
where an HOTP copy starts advancing a counter of its own.

Both rows now come from one helper, `hardwareCopyName`, which calls `AccountName.forCopy` with the
entry's own protocol token (`EntryKind.rawValue`, the same `TOTP`/`HOTP` token `OathCopyPolicy` already
gates the picker on) and the host's copy for a nameless entry: `Unnamed account`, the words the phone's
`hardware_unnamed` resource and the desktop's `DesktopHardwareCopy.UNNAMED` carry.

Behaviour that changes, deliberately: on the iPhone a seed-export row reads `GitHub — alice (TOTP)`; an
issuer equal to the label is shown once; invisible characters are removed; a name longer than 256
characters is cut at the shared bound; an entry with neither part reads `Unnamed account (TOTP)`. The
"Selected account" row repeats the picked name, type included, so the confirmation names exactly the row
that was tapped.

Evidence: `test_account_name.py` replaces the guard that pinned the Swift join as a known mirror with
two. The picker calls `AccountName.forCopy` with the protocol token, from one helper both rows use, and
the raw join is gone; the iOS inventory records that delegation and the one copy that remains —
`HardwareOathReader.Account.label`, which names the accounts read back from a key for the Calculate,
Delete and Rename rows and still carries its own separator, character set and 512-character bound, where
the desktop renders those rows through `AccountName.of`. No Kotlin changed, so the pinned numbers are
unchanged: sandbox checks pass, `compile-ui` 400 + 3, `compile-desktop` 485 (483 passed, 2 skipped),
Python 1073 (skipped 3). `AccountNameTest.aCopyCandidateNamesTheTypeTheKeyWillHold` already exercises
the function the Apple host now calls, including the spoofed-name case.

Not evidenced: no Swift/Xcode build and no iPhone ran — `ComposeVaultHost.swift` compiles only under
Xcode, which this environment does not have, so the call's spelling is asserted by a text guard, not by
a compiler.

### Rebased branch, 2026-11-20 — the delete prompt names the entry the way every client does

`VaultOperationSurfaces.deleteEntry` — the confirmation the shared Compose vault shows on all three
hosts — named an entry by its issuer and fell back to the label, `issuer.ifEmpty { label }`. The phone's
own prompt (`Entry.privacyTitle`), the Apple prompt (`VaultStore.displayName`) and the desktop's
`removalConfirmationMessage` all do the opposite: the label names the entry and a blank label falls back
to the issuer. So for an entry whose issuer and account name differ — the ordinary case — the same
deletion asked to remove "GitHub" in the shared vault and "alice" in the prompts the rule was written
for. When the two were reconciled in November, the shared surface was not updated, and its test pinned
the older precedence (`…UsesIssuerThenLabel`).

The surface now reads `label.ifBlank { issuer }`. The expression is spelled rather than called:
`:ui-contract` declares no dependencies, so it cannot import the entry module that owns
`privacyTitle()`, and adding one would invert the layering. The guard ties the three spellings together
instead — the surface, `Entry.privacyTitle` and the Swift `displayName` — so the next host to spell it
is caught rather than silently disagreeing.

Behaviour that changes, deliberately: on an entry with both parts, the shared vault's delete prompt now
names the account ("alice") instead of the issuer ("GitHub"), matching the phone and the iPhone. An
entry with a blank label still names the issuer; an entry with neither still asks to remove "" exactly
as before (that text is pinned and untouched).

Evidence: `VaultOperationSurfacesTest.deleteConfirmationDoesNotInventAMissingEntryAndNamesItByTheLabel`
pins all four combinations — both parts, blank label, blank issuer, neither — against the exact
sentence; `test_incomplete_feature_completion.py` gains three guards (the surface's precedence and the
absence of the old one, the same order in `privacyTitle` and in the Swift `displayName`, and the pinned
test). Sandbox checks pass, `compile-ui` 400 + 3, `compile-desktop` 485 (483 passed, 2 skipped), Python
1076 (skipped 3); the test counts do not move because the change extends an existing test rather than
adding one.

Not evidenced: no phone, desktop window or Apple runtime ran. The prompt is asserted on the surface both
hosts render, not read off a screen, and the Swift `displayName` stays unbuilt (Xcode is not available
here).

### Rebased branch, 2026-11-20 — the last two host-side name copies

`AccountName` has been the one rule for a name an outside source supplies since the JVM hosts and both
import previews moved onto it, but the Apple app still spelled it twice by hand.

`HardwareOathReader.Account.label` names the accounts read back **from** a key — the Calculate, Delete
and Rename rows and the warnings that ask about them. It joined with `" — "` itself, filtered with its
own `isUnsafeHardwareLabelCharacter` set, and cut at 512 characters, so it disagreed with the rule in
three ways: an account whose issuer and name were the same word was shown twice, a name that was
nothing but invisible characters rendered as an empty row title (`Calculate: `), and the bound was
twice the shared one. The archive-export picker in `ComposeVaultHost.swift` joined the two parts itself
too, with its own `"Password archive"` fallback.

Both now call the rule. The Apple app cannot hand a Kotlin default argument across the language
boundary, and `of`'s bound is a default argument, so `AccountName` gains `named(issuer, account,
unnamed)`: `of` with the standard bound, added for exactly that caller and asserted to give the same
answers rather than a second one. The key-side filter extension is deleted with its last caller.

Behaviour that changes, deliberately: on the iPhone a key-side row for an account with neither part
reads `Unnamed account` instead of an empty title; an issuer repeating the name is shown once; a name
longer than 256 characters is cut at the shared bound; the same character policy the other hosts use
applies instead of the Swift one. The archive-export picker keeps its `Password archive` fallback,
passed as the host's copy.

Evidence: `AccountNameTest.aHostThatCannotPassTheDefaultBoundGetsTheSameRule` pins `named` against the
rule's own answers — join, blank part, nothing printable, the bound, and a spoofed name — so `compile-ui`
moves 400 → 401. `test_account_name.py` gains three guards: the reader delegates and carries no join,
character set or 512-bound of its own, the archive picker delegates and no longer tests an empty label,
and `named` delegates to `of`. Its inventory guard now records **no** host-side copy of the rule, which
is true for the first time. Sandbox checks pass, `compile-desktop` 485 (483 passed, 2 skipped, which
does not compile `ui-model`'s test set), Python 1079 (skipped 3).

Not evidenced: no Swift/Xcode build and no iPhone ran. The two call sites are asserted by text guards
and the function they call by a running test; nothing here shows a key-side row or an export picker on
a screen.

### Rebased branch, 2026-11-20 — a stored label size means one thing on every host

The card-label size setting (`ui_label_size_sp`, the phone's `pref_label_size_sp`) has one meaning: `0`
is "no explicit size, use the host's default", and any other number is a size in the supported band.
`PortableTapMode.normalizeLabelSizeSp` says exactly that, and the presenter, the shared card-display
dialog and the Compose row parsing already read the setting through it. The three hosts' own readers
did not.

The phone clamped a stored value up to 12 *before* the shared rule saw it, so a stored `0` became an
explicit 12 sp: the card display dialog then offered a size that is not one of its options while the
cards rendered at the phone's default of 18. The desktop controller and the iPhone store kept their own
band test — `raw == 0 || raw in 12..24` — which *throws away* an out-of-band value instead of clamping
it, so a stored 7 rendered at 12 sp through the shared rule and at the host default on those two, and a
stored 99 at 24 sp against the default. Those values arrive from an imported preferences file or an
older build; nothing in the current UI can save them.

All three readers now call the rule: the phone drops its clamp, the desktop controller and the iPhone
store call `normalizeLabelSizeSp`. The phone keeps resolving a *saved* "default" to its own resource
value, which is what it stores; the desktop and the iPhone keep their input validation, which rejects an
out-of-band value from a form rather than rewriting it.

Behaviour that changes, deliberately: on the phone an imported "default" (a stored `0`) now means the
phone's default instead of an explicit 12 sp, and the dialog shows the default rather than a size its
cards never used; on the desktop and the iPhone a stored 7 renders at 12 sp and a stored 99 at 24 sp,
clamped, instead of silently falling back to the host default.

Evidence: `DesktopCardDisplayAtomicTest.aStoredLabelSizeIsReadThroughTheSharedRule` reads six stored
values — `0`, `18`, `14`, `7`, `99`, `-3` — through the desktop controller, so `compile-desktop` moves
485 → 486. `VaultStoreTests.testAStoredLabelSizeIsReadThroughTheSharedRule` pins the same six on the
iPhone; like every Swift change on this branch it is not compiled here. `test_label_size_rule.py` (6
guards) pins the rule and its meaning, all three delegations and the absence of the two older readings,
the two card builders still treating `0` as "use the host default", and the pinned tests themselves.
Sandbox checks pass, `compile-ui` 401 + 3, Python 1085 (skipped 3).

Not evidenced: no phone, desktop window or Apple runtime ran, and no Swift/Xcode build did — the
desktop reading is asserted by a running test over a real settings file, the iPhone's only by a text
guard and an unbuilt test.

### Rebased branch, 2026-11-20 — the card's extra line comes from one rule

A revealed card prints two things beside its title: an auxiliary line — the entry's hidden label, or an
SSH key's connection summary — and a line for what the entry *is*: a note body, a mail address, the
public half of a key, a password entry's site, an archive's size. The phone and the desktop decided both
in `VaultCards`; the Apple host decided both again in Swift, and four answers came out differently.

The iPhone dropped the hidden label entirely (`detailLabel` only ever held an SSH summary). It printed a
whole public key where the other hosts print its first line, so a multi-line key body was laid into a
single-line slot. It printed a password entry's `url` column and nothing else, so an export whose site
lives in a `host` or `site` column — the shape the browser-CSV import produces — showed an empty line
where the phone showed the site, and an export with no site column at all showed nothing where the
phone names the columns it holds without printing any value. And a mail account whose address is blank
showed nothing where the phone falls back to the account name.

`PortableCardDetail` (common code, plain-string arguments) now owns all five answers: `detailLabel`,
`sshContent`, `emailContent`, `passwordContent`, `archiveContent`. A host extracts the values from its
own entry type and the rule decides what the line says; no entry type, list or map reaches it, so the
Apple host — whose `Entry` is a different type entirely — can call it. `VaultCards` delegates, the Apple
host delegates, and the Apple adapter no longer gates the auxiliary line on the reveal state twice.

Behaviour that changes, deliberately: on the iPhone a revealed card with a hidden label now shows it; a
public key is shown as its first line; a password entry's site is found in any of the usual columns and
its column names are shown when there is none; a mail account with a blank address falls back to its
name. The phone and the desktop are unchanged.

Evidence: `PortableCardDetailTest` (5 tests, in the test set `compile-ui` runs and listed in
`test_compose_ui_module.py`'s inventory) pins every answer including the four that differed, so
`compile-ui` moves 401 → 406. `test_card_detail_line.py` (4 guards) pins the rule and its argument
types, both delegations, the four Swift answers that are gone, and the pinned test. `run.sh` lists the
new contract file, since that check enumerates sources instead of globbing them. Sandbox checks pass,
`compile-desktop` 486 (484 passed, 2 skipped), Python 1089 (skipped 3).

Not evidenced: no phone, desktop window or Apple runtime ran and no Swift/Xcode build did — the rule and
the JVM delegation are exercised by a running test; the Apple call sites rest on a text guard.

### Rebased branch, 2026-11-20 — one gate decides the card's code row

Whether a card reserves its code row had a rule per adapter. The JVM one asked *is this an OTP row* —
`detailsVisible && (kind == OTP || token != null || pinRequired || counter != null)` — and the Apple one
asked *did a code get computed*: `hasCode || revealed && (pinRequired || counterLabel.isNotEmpty())`.

Both already kept the row while a card was collapsed when there was a code to mask, which is what makes
the concealed card read `••• •••` on every host; that does not change here. What differed were the rows
with nothing to mask. On the phone and the desktop a collapsed HOTP or mOTP card printed its code row
anyway — `No code yet`, or the `PIN required` hint — because the entry's kind alone was enough, so a
hint that belongs to a revealed card appeared on a locked one. On the iPhone a revealed OTP entry whose
code was momentarily unavailable showed nothing at all, where the other two say `No code yet` — the very
line 8d had just given all three hosts the same words for.

`VaultCardContent.showsCodeArea(hasCode, isOtp, revealed, pinRequired, hasCounter)` is that gate now:
a card with a code keeps the row while collapsed and shows the mask, so it does not change height when
revealed; a card with nothing to mask gets the row only once revealed, and then for a reason — an OTP
entry with no code yet, an mOTP entry waiting for its PIN, or an HOTP counter line. The Apple card
needed one more fact to say this (it only knew whether a code had been computed), so `PortableCard`
gains `isOtp`, declared last so every existing positional construction still lines up, and the Apple
host passes `entry.kind?.isOtp == true`.

Behaviour that changes, deliberately: a collapsed OTP card with no code shows no code row on the phone
and the desktop, and a collapsed mOTP card shows no `PIN required` hint — both appear when the card is
revealed; a revealed OTP entry with no code shows `No code yet` on the iPhone instead of nothing.

Evidence: `VaultRenderContractTest.bothAdaptersReserveTheCodeRowForTheSameCards` runs eight cases
through both adapters and through the rule itself and requires all three to agree — the collapsed mask,
the revealed code, the no-code-yet case, the PIN hint, the counter, the two collapsed cases that no
longer show a row, and a note — so `compile-ui` moves 406 → 407. `test_code_area_gate.py` (4 guards)
pins the rule and its expression, both adapters asking it and neither re-deriving the gate, the flag the
Apple card needed, and the pinned test; `test_compose_ui_module.py` was retargeted from the JVM
expression it used to pin. The concealment fixture in the adapter test now carries no token, which is
what the projection actually produces for a concealed row. Sandbox checks pass, `compile-desktop` 486
(484 passed, 2 skipped), Python 1093 (skipped 3).

Not evidenced: no phone, desktop window or Apple runtime ran and no Swift/Xcode build did — the gate and
both adapters are exercised by a running test; the Apple host's new argument rests on a text guard.

### Rebased branch, 2026-11-20 — the prompt that named nothing, and the copy that named nothing

Two ends of the same question. The desktop's confirmation asked *Remove this account from the vault?*
and never named the entry, although the handler that accepts it resolves the same id it was opened
with — so a request left open while the selection moved read exactly like the one the user meant. At
the other end, `VaultStore.displayName(_:)` described itself as *the name a confirmation asks about*,
and no confirmation called it: the iPhone deletes through the shared surface, which spells the name
rule itself. It was kept alive by its own store test alone, so the rule existed in four places while
only three were read, and the guards that compared them treated the dead copy as the iPhone's live
behaviour.

`VaultDeletePrompt.question(name)` in `:ui-contract` is now the one place the sentence is written —
`Are you sure you want to remove the account "<name>"? This cannot be undone.` The shared surface asks
it, so the iPhone's text is unchanged; the desktop's `deleteConfirmationMessage(name)` composes it with
what confirming costs on that host (it dismisses the other forms and saves in the background, so the
vault has to be unlocked again) and the host passes
`vault.entryById(request.entryId)?.privacyTitle().orEmpty()` — the entry's own name rule, taken from
the same id the deletion uses. An entry with neither label nor issuer still names nothing, which is
what the phone's prompt was left doing; that wart is now the same wart everywhere rather than three
different ones.

The Apple copy is gone, with the store assertion that was its only caller, and the guards that had
pinned it now pin the live path: the shared surface for iOS, `Entry.privacyTitle()` for the phone.

Evidence: `VaultDialogsTest.theRemovalQuestionNamesTheEntryOnTheDesktopToo` and
`VaultOperationSurfacesTest.theRemovalQuestionIsWrittenOnceAndNamesWhatItAsks` (so `compile-ui` moves
407 → 409), and `test_delete_prompt_names_the_entry.py` (13 guards) which also requires that no
production Kotlin file other than `VaultDeletePrompt.kt` spells the sentence, that the host asks with
the id it deletes, and that `run.sh` lists the new file — the sandbox found that last one the hard way:
`:ui-contract` sources are enumerated one by one there, and the first run failed with an unresolved
reference until the file was added. `test_incomplete_feature_completion.py` and
`test_native_compose_foundation.py` were retargeted from the strings that moved. Sandbox checks pass,
`compile-desktop` 486 (484 passed, 2 skipped), Python 1110 (skipped 3).

Not evidenced: no desktop window was opened, so the dialog's text is pinned by tests and text guards
rather than read off a screen, and no Swift/Xcode build ran.

### Rebased branch, 2026-11-20 — a gesture only the phone can perform still means copy

The phone's tap list stores five gestures: `nothing`, `reveal`, `copy`, `copy_background` (copy the code
and step the app aside so the code is on the clipboard and something else is in front) and
`send_keystrokes` (type the code into the previously used app). The portable vocabulary has three,
because no other host can drive another app — and the hosts disagreed about what to do with the two
extra names. The phone's own Compose port mapped all three copies to `COPY`;
`PortableTapMode.fromName`, and the iPhone store's own `storedTapMode`, treated them as *no match* and
returned the caller's fallback.

So a preferences document exported from the phone and imported on the desktop or the iPhone became a
different gesture: a single tap that copies turned into a single tap that **reveals**, showing the
secret where the phone deliberately puts the vault out of sight, and a double tap of `send_keystrokes`
turned into `NOTHING` — the tap stopped doing anything at all. The import reported the key as applied,
so nothing hinted that the gesture had changed.

`PortableTapMode` now names the two spellings (`SPECIALIZED_COPY_BACKGROUND`,
`SPECIALIZED_SEND_KEYSTROKES`) and answers `COPY` for them before it consults the three names, which is
what the phone already did. The phone's port delegates to that rule instead of keeping its own `when`,
the iPhone's Kotlin host already read through it, and the Swift store needed one branch of its own
because it keeps the token as a string. A token nothing recognises — junk, a typo, a future name —
still takes the caller's fallback, so an unreadable value cannot silently become a copy either.

Evidence: `PortablePresentationTest.aStoredCopyWithAGestureThisHostCannotPerformStillCopies` reads six
spellings (exact, lower case, padded, mixed case) through the rule with both fallbacks, checks that
`COPY`/`REVEAL`/`NOTHING` and unknown/blank/null still behave, that the vocabulary is still three
values, and that a `PortableVaultState` built from `copy_background`/`send_keystrokes` reads both
gestures as a copy — so `compile-ui` moves 409 → 410. `test_tap_mode_tokens.py` (8 guards) pins the two
constants, the order of the branch (before the name lookup, so it cannot be shadowed), the fallback, the
unchanged vocabulary, and that each host — phone port, iPhone host, Swift store, desktop controller —
asks the rule. Sandbox checks pass, `compile-desktop` 486 (484 passed, 2 skipped), Python 1118
(skipped 3).

Not evidenced: no Android build and no Swift/Xcode build ran; those two edits are pinned by their text
alone.

Still open, and the next chunk: the *write* side. Saving the card display dialog on the desktop or the
iPhone stores the three-value name, so choosing `COPY` there overwrites a stored `copy_background` the
phone would have performed. Only `AndroidPreferencesPort.resolveStoredTapToken` preserves it today.

### Rebased branch, 2026-11-20 — saving a gesture does not erase the one only the phone can perform

Reading the phone's two specialised copies as `COPY` was half the rule. The other half is the write:
every host that stored a gesture wrote the three-value name it had just shown in the dialog. The
desktop wrote `selection.tapSingle.name` inside the card display dialog's atomic `putAll` (and
`mode.name` in the two single-key writers), and the iPhone store wrote the name its own reader had
resolved. So opening the card display dialog on a vault imported from the phone and pressing **Save**
replaced a stored `copy_background` with `COPY`: on the phone, the next unlock performed a plain copy
instead of copying and stepping aside. Only the phone's `resolveStoredTapToken` kept the token.

`PortableTapMode.storeToken(chosen, existing)` is that rule now, next to the reading one: a stored
`copy_background` or `send_keystrokes` is kept — in the spelling it was found, trimmed, compared
case-insensitively without upper-casing so no locale can rewrite a token — when the choice is a copy,
and every other choice is stored as its own name. A missing, blank or unrecognised token is written as
the chosen name rather than kept, so a typo cannot pin a gesture nobody performs. The phone's port
delegates and lower-cases the result to keep its list-preference wire value; the desktop's dialog save
and both single-key writers read the stored token first and write through the rule; the iPhone store
does the same in Swift, where the token is a string.

The gate found the second writer. The first attempt fixed only the two single-key setters, and the
desktop test failed with `expected copy_background but was COPY`, because the dialog does not call
them: it writes every display setting at once through `putAll`. Both paths ask the rule now, and the
guard counts four calls rather than the two it first expected.

Evidence: `PortablePresentationTest.savingAGestureKeepsTheStoredSpellingThisHostCannotPerform` covers
the preserved spellings, the replacements, the trimmed padded token, the junk/blank/missing cases and
the round trip back through `fromName` (so `compile-ui` moves 410 → 411);
`DesktopCardDisplayAtomicTest.savingTheDialogKeepsAnImportedGestureThisHostCannotPerform` imports
`copy_background`/`SEND_KEYSTROKES` into a real controller, saves the dialog, and reads the stored file
back — then chooses `REVEAL` and watches the token change (so `compile-desktop` moves 486 → 487).
`test_tap_mode_tokens.py` gained 5 guards (13 in all): the rule's branch and its refusal to upper-case,
the phone's lower-cased delegation, the desktop's read-then-write on both paths, the Swift helper, and
the pinned desktop test. Sandbox checks pass, Python 1123 (skipped 3).

Not evidenced: no Android build, no Swift/Xcode build and no desktop window; the Swift edit rests on a
text guard and the desktop's behaviour on the running test.

### Chunk 9a, 2026-11-20 — the shared screen speaks the user's language (Android face of the catalogue)

The audit's first item was right and its premise was wrong. `VaultStrings` *had* documented the
contract — "hosts therefore pass this value in (Android from its string resources…)" — but nothing on
Android did. `MainActivity.publishComposeVault()` built `VaultStrings.English.copy(...)` with sixteen
fields copied by hand, so the other seventy, and every string the shared components read directly,
fell back to the English defaults. `VaultComposeView`'s usage example even named an
`AndroidVaultStrings.of(context)`; no such class existed. In a build with thirty-two `values-*`
directories, every shared screen was English-only.

Two things made this a one-file fix rather than a second abstraction. The catalogue is already a
`VaultStrings` data class whose fields are the message set — the missing piece was the mapping — and
the tab labels and the sort menu were the only user-facing words still hard-coded *inside* it
(`categoryTitle` returned `"OTP"`, `sortTitle` returned `"Unsorted"`), invisible to any host that
localised the rest.

- `VaultStrings` gained ten fields (`categoryOtp`…`sortMostUsed`) and both `when` bodies now answer
  fields, so the tab strip and the sort menu translate with everything else. The defaults are the same
  text, so the screens whose hosts have no resources (desktop, the iPhone's portable state) render
  byte-identical output.
- `AndroidVaultStrings.of(context)` maps all 86 string fields and `customPeriod` (→
  `format_custom_period`, `%d s`) onto resources. 84 names were already used by the app
  (`app_name`, `button_add`, `privacy_reveal`, `tab_*`, `menu_sort_*`, …); the 46 the shared layer
  introduced that had no name were added to a new `values/strings_compose.xml`, every one prefixed
  `compose_`, with the catalogue's English as the value — so a locale without them falls back to
  exactly what the app showed before.
- `MainActivity` asks the mapper in both places (the vault screen and the tools menu) and the tools
  entry's state-bearing label comes from `AndroidVaultStrings.backupTimestamp(context, enabled)`
  instead of a literal `"Timestamp backup filenames: On"`.

Guards: `scripts/tests/test_android_vault_strings.py` (14). The catalogue's field set and the
mapper's must be equal (a new field without a resource fails, rather than silently reverting to
English); every mapped `R.string` name must exist; the English text of each resource must equal the
catalogue default (a drifted translation is a different sentence); `customPeriod` must go through
`format_custom_period`; the ten tab/sort fields must map to `tab_*`/`menu_sort_*`; no source under
`app/src/main` may construct the catalogue by hand (`VaultStrings()`, `.English`, `VaultStrings(`); the
Activity must ask the mapper and must no longer contain the sixteen-field list or the backup literal.
Three existing guards were retargeted rather than deleted: the two tab/sort parity checks now resolve
the field through the catalogue (same assertion, new shape) and the custom-period check reads the
mapper. The sandbox R stub was regenerated, which is what `test_checked_in_r_stub_is_fresh` asks for.

Evidence: `compile-ui` 411 (unchanged — the `:ui-model` change compiles under the existing tests),
`compile-desktop` 487 (485 pass, 2 skipped), `scripts/kotlin-sandbox/run.sh` all checks passed,
Python 1137 (3 skipped, +14).

The sandbox caught two things a text guard could not, which is the argument for it existing: the new
mapper had to be added to `run.sh`'s explicit `APP_SOURCES` list (it compiles `app/…` sources one by
one), and it needed `import com.fairuniversal.offlineotp.R` — the real build gets `R` in the app's own
package, but the file lives in `…offlineotp.ui`, so the import is required there too. The stub
`Resources` also gained the platform's `getString(id, vararg formatArgs)` overload, without which the
period format could not compile at all.

Not evidenced: no Android build ran and no device rendered a translated screen. The mapping's
correctness rests on the resource names, their English text and the call sites being checked —
nothing here proves that, say, `compose_tag_rule_any` reads well in Thai.

Still open from the audit's P1: the ~400 literals inside `ui-foundation` composables (a separate,
larger chunk — the catalogue cannot translate a string the component hard-codes), the 65 unreferenced
`values-*/` names, and the iPhone's own face of the catalogue, which travels in the portable state the
Swift host builds and belongs to the iOS cutover.

### Chunk 9b, 2026-11-20 — the shared email editor takes its words from the host, not from literals

`ui-foundation` cannot see `VaultStrings`: the module's own build file says so in its first line
("No dependency on :core, :ui-model or :ui"), and that boundary is what keeps it buildable as a native
framework for iOS. The consequence was that its dialogs hard-coded every word. The two email editors
were the worst offenders a user actually meets — the vault's email entry editor and its password/token
editor — at 25 English literals between them, in an app that ships thirty-two translations.

The module already had the pattern for this (`UnlockStrings`: a small data class declared beside the
screens, English defaults, resolved by the host), so the email dialogs got the same one rather than a
new dependency: `EmailDialogStrings`, 30 messages including three formatters. The formatters matter
more than they look — `Outgoing #2 password / token` and `SMTP identity #1` put the number in an
English position, so the number travels as a parameter and the resource owns the surrounding text.

- Both dialogs now read every visible word from `strings.*`; no `Text("` and no
  `ForestTextAction("` literal is left in either file. The picker's "keep current artwork" label, the
  yes/no choice field, the show/hide password toggle and the artwork line moved with them.
- The wrappers in `:ui` forward a value (`EmailEditDialog`, `EmailPasswordDialog`, the
  `EmailPasswordComposeView` host, and `VaultComposeView`'s new `emailStrings` parameter, appended
  after `artworkLoader` so no positional call site changed).
- `AndroidEmailDialogStrings.of(context)` is the Android face, beside `AndroidVaultStrings`. Six of its
  thirty fields reuse resources the app already had (`button_save`, `button_cancel`, `label_issuer`,
  `label_label`, `yes`, `no`) instead of copying the English; the other twenty-four are
  `compose_email_*` names in `values/strings_compose.xml`, with the format ones carrying `%1$d`/`%1$s`.
- Desktop and the previews keep `EmailDialogStrings()` — same text as before, byte for byte.

Guards: `scripts/tests/test_email_dialog_strings.py` (15). Fields ≡ mapped fields; every mapped
resource exists and its English still equals the default; each formatter's fixed text survives both
in the Kotlin default and in the resource, which must carry a placeholder; the two dialogs contain no
visible literal; the wrappers and both app call sites forward a resolved value and no other app source
constructs `EmailDialogStrings(`; the six reused names stay reused. Three older guards that had pinned
the literals were retargeted, not deleted — one of them now distinguishes the email editor (converted)
from the manual-entry and password editors (still literal, and the next slices).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` all checks passed,
Python 1152 (3 skipped, +15). The sandbox again earned its keep: `EmailDialogStrings.kt` had to be
added to `APP_SOURCES` before the jvmHostMain wrappers would compile, and the R stub was regenerated.

Not evidenced: no Android build, no device, no desktop window. The wording is checked as text and as
resource names; nothing here proves the dialog *looks* right in a right-to-left language, and the
`field.name` labels that come straight from the stored data (`host`, `port`, `username`) still render
their raw keys — that mapping needs a decision, not a rename.

Next slices of the same rule: `SharedEmailSettingsDialog` (15 literals, the multi-identity editor),
the manual-entry and password editors (which still carry "Manage tags", "View details",
"Export archive"), and then the vault's remaining dialogs.

### Chunk 9c, 2026-11-20 — the multi-identity email editor, where the number is part of the sentence

The settings editor was the last of the three email dialogs and the one with the hardest wording: 15
literals, and unlike the other two, the section titles are not fixed text. `Outgoing #2`,
`Make SMTP #3 primary`, `Remove SMTP #2 on Save`, `Discard new SMTP #4`, `Outgoing #2 sender display
name`, `Outgoing #2 server` — the number sits in the middle of the English sentence in every one of
them, so a language that puts the number last could not be served by concatenation.

`EmailDialogStrings` grew 21 fields, seven of them formatters: the section title and the identity
number travel as parameters (`outgoingTitle(number)`, `markedForRemoval(title)`,
`primaryTitle(title)`, `makePrimary(number)`, `removeOnSave(number)`, `senderDisplayName(title)`,
`senderAddress(title)`, `newOutgoing(number)`, `makeNewPrimary(number)`, `discardNew(number)`,
`passwordFor(title)`, `serverField(title)`, `portField(title)`, `usernameField(title)`,
`authTypeField(title)`), and each resource carries the placeholder (`%1$d`, `%1$s`) where the variable
goes. The value is now 51 messages; the settings dialog contains no visible literal at all.

Protocol names stay untranslated on purpose: `IMAP`, `POP`, `SSL`, `STARTTLS` are protocol identifiers, and
the row that shows them brackets the selected one. "None" is the one word in that row that is really a
word, and it is still a literal — recorded here rather than quietly fixed, because translating it means
deciding whether the value is a label or a protocol constant.

Wiring needed one more host: `EmailSettingsDialog` (wrapper) → `EmailSettingsComposeView` (Android
host, new `strings` parameter) → `AndroidVaultController.openEmailSettingsEditor`, which now passes
`AndroidEmailDialogStrings.of(activity)` in both of its email editors rather than one.

The iPhone renders all three dialogs from `PortableVaultViewController` with the defaults, because
Kotlin/Native has no resource bundle. That is now *pinned* by a test that reads the three call blocks
and asserts no `strings =` — so giving the iPhone its face is a deliberate change in the iOS cutover,
not a silent wording regression.

Guards: `test_email_dialog_strings.py` now 18 — the new formatters are checked for their fixed text on
both sides (Kotlin default and resource) and for the placeholder in the resource; the settings dialog
joined the "no visible literal" test; the two host classes must both forward a value, and the
controller must pass it in both editors. `test_build_unification.py`'s add-identity assertion was
retargeted from the literal to `strings.addIdentity`.

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` all checks passed,
Python 1155 (3 skipped, +3 over 9b's 1152, plus the two retargeted/extended ones counted there).

Not evidenced: no Android build, no device, no desktop window; the number's position in a translated
sentence is designed for, not observed. `values/strings_compose.xml` is now 95 entries with no
`values-*` translations yet — the pruning pass and the translation pass are separate work.

### Chunk 9d, 2026-11-20 — the restore flow, the longest copy in the app

The restore surface is the opposite of the email dialogs in kind: few fields, very long sentences, and
most of them normative. The legacy-format warning, the plaintext warning and the replace-everything
warning are the text a user is most likely to misread, and all of it was English in every language.
The slice covered three files that belong together because they call each other:

- `EncryptedRestoreDialog.kt` — the restore editor, the source-format picker and its encoding choices;
- `RestoreModeSelection.kt` — the merge/replace selection the restore dialogs embed (the standalone
  dialog that asked the same question before the picker took over was dead and is gone);
- the shared entry point those two use, `FullBackupFormatSelection`, now also used by the first-run
  restore dialog, which forwards a value it accepts.

`BackupDialogStrings` (34 messages) follows the same boundary rule as `EmailDialogStrings`:
`:ui-foundation` may not import `:ui-model`, so the messages live beside the dialogs with the English
text as the default and the host resolves them. Two messages carry a variable — `Backup contains
%1$d entries.` and `%1$s — selected` — and one of them is the only place the app has ever had to say
"selected" in a list, so the marker itself became translatable rather than a suffix glued in Kotlin.
`decodeDescription` became nullable: a host that passes nothing gets the sentence that matches the
flow it opened (single file, or format picker), instead of every host inheriting the picker's wording.

Wiring: `EncryptedRestorePasswordComposeView` and `RestoreModeComposeView` take a value; `BackupActivity`
and `IntroScreenActivity` pass `AndroidBackupDialogStrings.of(this)`. The intro screen's password hint
was an English literal in the Activity — it is now `compose_backup_intro_password_hint`, so the last
hand-written sentence in that call site is gone.

Two findings recorded while measuring, not fixed here:

- `RestoreModeComposeView` has **no construction site anywhere in the repository** — not in `app/`, not
  in `androidTest/`, not in the sandbox source lists. It is a host view for a dialog the Android app
  never opens, and `RestoreModeSelection` (the shared composable) is what both real flows use. It is
  wired like its live sibling so that it cannot drift, but whether it should exist is a P7 question.
- `IntroScreenActivity` still builds a warning by interpolation at line 1108:
  `"Use at most ${InputPolicy.MAX_TEXT_CHARS} characters."` — an English sentence assembled in Kotlin
  next to messages that now come from resources. It belongs to the same rule and is the next slice's
  first item.

Guards: `test_backup_dialog_strings.py` (13) — fields ≡ mapped fields; every resource exists and its
English equals the default; the two variable messages carry their placeholder on the resource side and
their fixed text on the Kotlin side; no visible literal in either dialog; both host views forward a
value; both Activities pass one; the intro hint is a resource and its sentence is unchanged; no app
source constructs the value by hand. Four older guards that pinned the literals were retargeted
(`test_build_unification`, `test_compose_ui_module`, `test_first_run_backup_restore`,
`test_shared_ui_feedback`).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` all checks passed,
Python 1168 (3 skipped, +13). `ui-foundation`'s `Text("` literals are down from 79 at the audit to 50.

Not evidenced: no Android build, no device; the desktop keeps the defaults deliberately and the iPhone
until the cutover. Nothing here proves the long warnings fit in a dialog on a small screen in a
language that expands the text — that needs a device.

### Chunk 10a, 2026-11-20 — the export flow finishes the backup surface (R1, first slice)

The audit's R1 said localisation is half done. The first slice is the one Android actually shows: the
export prompt, which shares `BackupDialogStrings` with the restore editor already translated. Twelve
more messages — the full-vault-copy note, the migration note, "Migrate and save full vault copy", the
separate-export lead-in, "Working… Cancel or lock stops pending work" — so the backup surface now has
one wording value with no hole in it, and the export editor contains no visible literal.

Two details worth their own line. `title` and `description` became nullable: a host that passes nothing
gets the catalogue's sentence instead of inheriting an English constructor default, which is how every
other dialog on this surface already behaves. And the two messages that only *look* like they belong to
restore — `Backup password` and `Cancel` — are reused from the same value rather than duplicated, so a
translator is not asked for two copies of the same word.

Wiring: `EncryptedExportComposeView` takes a value; `BackupActivity` resolves
`AndroidBackupDialogStrings.of(this)` at both prompts (the guard counts two call sites, so a third
prompt added without wording fails). The desktop, which has no resources, keeps the defaults and
renders the same text byte for byte.

Guards: `test_backup_dialog_strings.py` 13 → 15 — the export editor joins the no-literal test, every
host view on the surface (three now) must forward a value, and the Activity must resolve the wording
twice. `test_portable_vault_container_wiring.py`'s migration assertion was retargeted from the literal
to `strings.currentRecoveryPassword`.

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` all checks passed,
Python 1170 (3 skipped, +2).

`ui-foundation`'s `Text("…")` literals: 79 at the old audit, 50 at the new one, **46 now** — the
remaining eight files are `AutomaticBackupDialog` (12), `HardwareOathDialog` (10), `LinScpExportDialog`
(7), `NewVaultRestoreDialog` (7), `CameraCaptureDialog` (4), `HardwareTransportDialog` (4),
`EmailChoiceField` (1) and `SharedSetupShell` (1).

Not evidenced: no Android build, no device. Also recorded, not fixed: of the 140 `compose_*` names, 0
have `values-*` translations yet, and 69 string names remain unreferenced — R1's second and third parts.

### Chunk 10b, 2026-11-20 — the automatic-backup and OATH prompts take their words from the host (R1, second slice)

Twenty-two more messages left `ui-foundation`, in two values that follow the same rule as
`BackupDialogStrings`: the English text is the default beside the dialog, and a host with translations
resolves a value.

`AutomaticBackupDialogStrings` (12 messages, 20 members) is desktop-only — Android draws its automatic
backup settings natively, so the shared Compose prompt has no second host — and the desktop has no
resource bundle, so on that surface this buys readiness, not a visible change. Three of its members are
formatters: `Encryption: …`, `Destination: …` and `Periodic interval: N minutes. Retain up to M
automatic backups.` The third is why the formatters exist — two numbers in fixed English positions is
exactly the shape a translation may need to change. The first takes an already-translated *kind*
(`vault recovery password (exact file copy)` / `backup password`) so only the `Encryption:` prefix is
fixed.

`HardwareOathDialogStrings` (10 messages, 25 members) spans three composables, and the split is not the
one the audit assumed: the account list is desktop-only, but the delete and rename confirmations **are**
Android-reachable (`HardwareOathDeleteComposeView`, `HardwareOathRenameComposeView` from
`HardwareKeyActivity`). So this value gets a face: `AndroidHardwareOathDialogStrings` maps all 25 fields
to 23 new `compose_oath_*` resources (plus the existing `compose_close_tools` and `button_cancel`, which
are reused rather than duplicated), and the two messages that name the account are formatters taking the
label, so a translation may put the name where its grammar wants it.

Wiring: the three OATH composables and the automatic-backup dialog each take
`strings = …DialogStrings()` as a defaulted last parameter; the list dialog threads its value into the
two confirmations; the two Android host views take the value last and forward it; `HardwareKeyActivity`
resolves `AndroidHardwareOathDialogStrings.of(this)` at both prompts. `AndroidHardwareOathDialogStrings.kt`
also joins the sandbox's `APP_SOURCES` in `run.sh`, which is what makes `run.sh` type-check it and what
lets the R stub pick up the 23 new ids.

Guards: a new module, `test_oath_and_automatic_backup_strings.py`, 14 tests — no visible literal in the
four composables, every field of both values referenced (so a message cannot be added and quietly stay
English), every OATH field mapped with an existing resource reading the same in English, the two
label messages carrying `%1$s`, both host views and both Activity call sites resolving a value, and the
automatic-backup prompt staying desktop-only (no Android face exists, and one that resolved nothing must
not appear). Three older tests were retargeted where they pinned the literal rather than the rule:
`test_listed_oath_code_rule.py` and `test_compose_ui_module.py` now read the message from the value, and
`test_ios_app.py` asserts the `Destination:` sentence in `AutomaticBackupDialogStrings` while the dialog
asserts the call.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All
sandbox checks passed.", Python **1184** (3 skipped, +14).

`ui-foundation`'s `Text("…")` literals: 79 at the old audit, 50 at the new one, 46 after 10a, **24 now**
in six files — `NewVaultRestoreDialog` (7), `LinScpExportDialog` (7), `CameraCaptureDialog` (4),
`HardwareTransportDialog` (4), `EmailChoiceField` (1), `SharedSetupShell` (1). The `compose_*` roster is
**163** names.

Not evidenced: no Android build, no device, no desktop window. The new resources are checked as names
and as English text, not as rendered strings; nothing here shows a translation actually fits. Still
recorded, not fixed: 0 of the 163 `compose_*` names have a `values-*` translation, and the 69
unreferenced string names stand.

### Chunk 10c, 2026-11-20 — the first-run restore and the LinSCP export prompt, and a measurement that was too kind (R1, third slice)

Fourteen more messages left `ui-foundation`, and one assumption did not survive contact with the code.

The work first. `NewVaultRestoreDialog` — the "restore a vault from backup" screen that decrypts a backup
and gives the new machine its own password — already received `BackupDialogStrings` so the shared format
picker could be translated; it used that value for the picker and kept its own nine messages in English.
It now uses the same value for everything, so one screen has one wording: eight new fields (title, the
"no merge choice is needed" note, `Choose full backup…`, `No backup selected`, two password labels,
`Restore`, `Restoring…`), with `backupPasswordField` and `cancel` reused rather than duplicated. That
value is now 54 fields.

`LinScpExportDialog` had no value at all, so it got one: `LinScpExportStrings`, twelve members for the
plaintext opt-in, the write-format pair (`.json, never .aes` / `Argon2id and AES-256-GCM`), the password
fields, the "Writing… Cancel stops pending work" caveat, `Export` and `Cancel`. `plainWarning` defaults
to the existing `LINSCP_PLAIN_WARNING` constant instead of restating the sentence, so the module still
holds one copy of the warning. `LinScpChoices` — shared by the import and export prompts — takes the
value too, so the "select referenced keys too" note travels with it.

Wiring: `AndroidBackupDialogStrings` gained the eight mappings; `AndroidLinScpExportStrings` is new and
maps all twelve fields to `compose_linscp_*` (cancel reuses `button_cancel`, so 19 new resource names in
total); `VaultComposeView` gained `linScpStrings` beside `emailStrings` and `MainActivity` resolves it.
Both new Kotlin files joined `run.sh`'s source lists, so the seam type-checks them and the R stub picked
up the ids.

Guards: `test_backup_dialog_strings.py` 15 → 17 (the first-run dialog joins the no-literal test and must
take the shared value); `test_linscp_export_strings.py` is new, 9 tests (parity, the
`LINSCP_PLAIN_WARNING` single-copy rule, no literal, every field referenced, both composables take the
value, the host view and Activity resolve one, no hand-built value in Android sources). Four older
tests pinned the English rather than the rule and were retargeted at the value:
`test_first_run_backup_restore.py` and `test_native_compose_foundation.py` now assert the default in
`BackupDialogStrings` and the `Text(strings.…)` call in the dialog. The resource comparison in
`test_backup_dialog_strings.py` also learned that Android escapes the apostrophe (`machine\'s`), because
this slice is the first to move a message containing one.

**The measurement.** Every count in this log and in the audit was `grep -c 'Text("'`. That is one of two
call forms: the older shared dialogs write `Text(text = "…")` and `ForestTextAction(text = "…")`, and
none of those were counted. Measured properly, **160 visible literals in 31 files** remain in
`ui-foundation` — 156 of them in files that have no wording value at all
(`SharedPasswordEntryDialog` 19, `SharedCardLayoutDialog` 13, `SharedManualEntryDialog` 12,
`UriImportDialog` 10, `AboutDialog` 10, …). The narrow count after this slice is 10 in four files
(`NewVaultRestoreDialog` and `LinScpExportDialog` are clear); the wide count is 160 in 31.

So R1's first half is not nearly done, and the three slices so far finished the tail of the newest call
style rather than the bulk of the module. To stop the blind spot recurring, the wide count is now a
snapshot guard: `test_shared_prose_literals.py` lists all 31 files with their literal counts and fails on
a new literal in an unlisted file, on growth in a listed one, and on a stale entry. It may only shrink.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All
sandbox checks passed.", Python **1198** (3 skipped, +14).

`compose_*` roster: 182 names, still 0 `values-*` translations. The remaining wide-work order is the one
the snapshot table suggests — largest dialogs first, since each brings its own value and its own face.

Not evidenced: no Android build, no device, no desktop window. The snapshot counts call sites, not
sentences: a paragraph and a label count the same, and text assembled by interpolation counts once. It
also cannot separate prose from punctuation — the allowlist is a progress ledger, not a proof of
translation coverage.

### Chunk 10d, 2026-11-20 — the largest shared form, and a sharper count (R1, fourth slice)

`SharedPasswordEntryDialog` is one composable serving three screens — add, password edit, archive edit —
and it held 27 visible literals and no value at all: the titles, the three "switch to another form"
links, every field label, the two reveal buttons, the two "blank keeps the stored value" notes that exist
because a stored password is never preloaded, the archive-size line, the artwork row, the edit-mode
actions, the saving state and both failure messages. It now takes `SharedPasswordEntryStrings` (36
members, three of them formatters): `archiveSize(bytes)`, `secretFieldLabel(name)` for the parenthetical
added to a stored column name, and `artworkLine(summary)` because the summary it prefixes is itself
translated.

Android does not render this form — it has its own entry screens — so, like the automatic-backup prompt,
this value has no Android face. `PasswordEntryDialog` (the JVM seam the desktop uses) and the Kotlin/
Native host pass nothing and render the defaults; the guard asserts the seam keeps passing nothing, so
the day a face is added it is added deliberately.

**The count got sharper again, and the number went up before it went down.** The snapshot guard's pattern
required `text = "…"` on the same line as the call, so `ForestTextAction(\n text = "x",` — the shape most
of the older dialogs use — was invisible to it. Widening the pattern to allow the argument on the next
line showed 183 call sites in 32 files, not 160 in 31; `AboutDialog` (13 not 10), `SharedCardLayoutDialog`
(20 not 13) and `SharedManualEntryDialog` (15 not 12) were each undercounted, and `SharedVaultComponents`
had not appeared at all. That is the second correction in two slices, and the lesson is the same one: a
grep-shaped metric measures the grep, not the surface. The guard now carries the wider pattern.

After this slice: **156 visible literals in 31 files**, `SharedPasswordEntryDialog` off the table
entirely. `SharedCardLayoutDialog` (20), `SharedManualEntryDialog` (15), `AboutDialog` (13) and
`UriImportDialog` (10) are the next four.

Guards: `test_shared_password_entry_strings.py` is new, 8 tests (no literal, every field referenced, the
three formatters take their data, the value is a `data class` defaulting to English, no Android source
builds it by hand, the JVM seam still passes nothing). `test_shared_prose_literals.py` keeps the widened
pattern and the new table. Six older tests asserted the English text rather than the rule —
`test_build_unification.py`, three in `test_compose_ui_module.py`, `test_portable_surface_navigation.py`
and `test_retention_and_password_export.py` — and now read the value or the call.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All
sandbox checks passed.", Python **1206** (3 skipped, +8).

Not evidenced: no Android build, no device, no desktop window, no iPhone. The form has three layout modes
and this slice changed no layout, but nothing here proves the longer strings fit in a dialog on a phone
or that the archive-size sentence reads correctly when a translation moves the number. And the count is
still call sites, not sentences.

### Chunk 10e, 2026-11-20 — the card-layout settings, and two words that live in another module (R1, fifth slice)

`SharedCardLayoutDialog` is the densest shared settings surface — layout, label display, label size, token
grouping, both tap gestures, the auto-hide delay, the thumbnail size and eight toggles — and every word of
it was English. It now takes `SharedCardLayoutStrings` (38 members, four formatters: `sp(value)`,
`dp(value)`, `seconds(value)` and `selected(label)`).

The option words are shared rather than repeated: `Default` labels the layout, the label size and the
grouping; `Nothing`, `Reveal or hide` and `Copy token` label both the single- and the double-tap lists.
One field each, so a translator is asked once per word and cannot make the four copies disagree.

**The finding.** Two of the labels this dialog shows are not written in the dialog at all:
`PortableTapMode.revealTimeoutLabel` returns `Stay visible until hidden` / `12s`, and
`PortableCardLayout.thumbnailSizeLabel` returns `Default` / `18 dp`. Both live in `:ui-contract`, which
other screens also read, so no `ui-foundation` value could reach them. This slice splits the two jobs:
the contract keeps the **normalisation** (`normalizeThumbnailSizeDp`), the dialog supplies the **words**
(`strings.dp`, `strings.stayVisible`, `strings.seconds`). The defaults are byte-identical to what the
helpers returned, and the guard records that the helpers still answer English for their other callers —
recorded, not fixed, because migrating them changes a module other surfaces depend on and is its own
decision. If someone does migrate them, the guard fails and the record has to be updated.

After this slice: **136 visible literals in 30 files**. The next four are `SharedManualEntryDialog` (15),
`AboutDialog` (13), `UriImportDialog` (10) and `HardwareTransportDialog` (7).

Guards: `test_card_layout_strings.py` is new, 8 tests (no literal and no quoted prose in the dialog, every
field referenced, the formatters take their numbers, the contract helpers still answer English and are no
longer called for labels, no Android source builds the value). `test_shared_prose_literals.py` loses
`SharedCardLayoutDialog` from the table. One older test asserted `ForestTextAction(text = "Save"` and now
reads `strings.save`.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All
sandbox checks passed.", Python **1214** (3 skipped, +8).

Not evidenced: no Android build, no device, no desktop window. Settings screens are where translations
overflow worst — eight toggles and five option lists in one scrollable dialog — and nothing here shows the
German or Japanese strings fit. The count is still call sites.

### Chunk 10f, 2026-11-20 — the OTP / note / SSH-key entry form (R1, sixth slice)

`SharedManualEntryDialog` is the third entry form and the most conditional: a type line, the edit-mode
note, twelve field labels, three "remove stored secret" actions with their undo labels, the mOTP and
algorithm lines, the artwork row and the edit-mode action row. It held 15 literals by the module's count
and 27 by the truth — twelve of them were written as `EntryInputField("Issuer", …)`, which is a third way
of spelling visible text and which the module-wide pattern did not look at either.

It now takes `SharedManualEntryStrings` (38 members, two formatters: `typeLine(kind)` and
`algorithmLine(hash)`). Protocol vocabulary stays data — `TOTP`, `HOTP`, `STEAM`, `MOTP`, `NOTE`,
`SSH_KEY`, `SHA1`/`SHA256`/`SHA512` remain literals — and only `SSH_KEY` is renamed, to `Keys`, because
that one is a word rather than a protocol name. The three removal actions are six separate fields
(`removePassword`/`undoRemovePassword`, `removePin`/`undoRemovePin`,
`removeSshPassword`/`undoRemoveSshPassword`) rather than one template: they name different secrets, and a
translation may need a different object for each.

The module-wide pattern now includes `EntryInputField(` and its `label =` form, so this shape cannot hide
again. That is the third widening of the same measurement in six slices, and the counts in this log are
only comparable within a slice that used the same pattern — which is why the snapshot table, not the
number, is the work list.

After this slice: **121 visible literals in 29 files**. Next: `AboutDialog` (13), `UriImportDialog` (10),
`HardwareTransportDialog` (7), `LinScpImportDialog` (7).

Guards: `test_manual_entry_strings.py` is new, 7 tests (no visible literal and no non-protocol quoted
prose, every field referenced, the three removal pairs stay separate, the value is defaulted, no Android
source builds it). Seven older assertions across `test_compose_ui_module.py` and
`test_native_compose_foundation.py` read the English and now read the value or the call.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All
sandbox checks passed.", Python **1221** (3 skipped, +7).

Not evidenced: no Android build, no device, no desktop window. This is the most conditional screen in the
shared set — six kinds, three modes — and nothing here shows a translated set of labels fits beside its
input, or that the edit-mode note stays readable when it grows by a third.

### Chunk 10g, 2026-11-20 — the About screen, and the first value that revives real translations (R1, seventh slice)

`AboutContent` is drawn on the desktop, on the Kotlin/Native host, and — through `AboutScreenComposeView`
— on Android. It held 13 visible literals: the two tabs, the four label:value lines, the credits and
disclaimer headings, the link-failure line, two notes and the title. It now takes `AboutStrings`
(18 members, four line formatters).

**This is the first slice where a value lands on translations that already exist.** The About content is
generated (`shared/about/content.json` → `AboutInfo` and `strings_about.xml`), and Android has shipped
that content translated for thirty-two locales since long before the Compose screen — but the shared
screen read `AboutInfo`'s English constants, so a translated About was only reachable from the native
screen. `AndroidAboutStrings` therefore maps five fields to names that are already translated
(`about_tab_about`, `about_tab_libraries`, `about_description`, `about_title_authors`,
`about_title_thumbnail_disclaimer`) and the four disclaimer paragraphs to
`about_thumbnails_disclaimer_no1..4`. Eleven new `compose_about_*` names cover only the chrome the shared
screen owns, and `close` reuses `compose_close_tools`.

That is worth stating plainly because it changes what the migration buys on this screen: the About screen
becomes genuinely translated on Android today, not merely translatable. The guard asserts the mapping
still points at those names, that they exist, and that they are defined in a locale file — a name that is
only in the base catalogue would be a fresh English key wearing a revival's clothes.

Two things stayed as data on purpose. `AboutInfo.description` and the disclaimer paragraphs remain the
value's defaults (so the desktop and iOS render exactly what they rendered before), and the copyright,
attribution and the twelve links stay in `AboutInfo` — they are a generated catalogue, not dialog chrome.

Wiring: `AboutScreenComposeView` takes the value and `AboutActivity` resolves
`AndroidAboutStrings.of(this)`; `AboutNavigation` takes it *before* the content lambda, because three
callers use trailing-lambda syntax and putting the parameter last broke them at compile time — the
sandbox caught it. The harness call in `Checks.kt` passes the English defaults explicitly, since the
sandbox has no resources.

After this slice: **108 visible literals in 28 files**. Next: `UriImportDialog` (10),
`HardwareTransportDialog` (7), `LinScpImportDialog` (7), `CameraCaptureDialog` (6).

Guards: `test_about_strings.py` is new, 7 tests (the reused names, their existence, a locale actually
defines them, no literal in the screen, all three entries take the value, the host view and Activity
forward it). The snapshot table loses `AboutDialog`. Four older assertions now read the value or the call:
`test_about_section.py`, `test_build_version.py`, `test_native_compose_foundation.py` (twice).

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All
sandbox checks passed.", Python **1228** (3 skipped, +7).

Not evidenced: no Android build, no device, no desktop window. Nothing here proves that a locale defines
*all five* reused names (the fallback to `values/` is Android's), nor that the longer translated About
text still fits the 380 dp scroll box. The count is still call sites.

### Chunk 10h, 2026-11-20 — the URI import prompt, and a census of the strings nothing reads (R1, eighth slice)

`UriImportDialog` is opened from the vault's add menu on Android, so its sixteen messages were English on
a phone screen: the paste note, both QR entry points, the two "busy" lines, the ready payload note, the
discard action, the two failure messages, the masked URI field, the issuer-policy toggle in both states,
the batch note, `Import` and `Close / cancel batch`. It now takes `UriImportStrings` with a full Android
face in `AndroidUriImportStrings`.

Three pairs look like one message and are deliberately not: the allowed/excluded states of the issuer
toggle, the camera and image failures, and the two busy lines. Each has its own grammar and its own
remedy, and the guard fails if someone collapses them into a template later.

**The census.** R1's third part is "the dead names deleted", which first requires knowing what is dead.
Scanning every base string name against every source that could reference it (Kotlin, Java, layouts,
menus, Swift, the shared modules) leaves **68 names nothing reads**, and they split two ways:

- **16 are dormant**, not dead: they are translated into about thirty locales each — `about_label_version`,
  `about_label_changelist`… the `about_*` label family, mostly — and no screen reads them. Deleting those
  would throw away ~480 finished translations. The About slice showed the fix: point a screen back at them.
- **52 are dead**: base catalogue only, nothing reads them, mostly preference keys
  (`settings_key_*`) and `about_*` labels that the generator no longer emits a consumer for.

`test_unreferenced_strings.py` pins both lists, 5 tests: an unreferenced name that is not in a table
fails, a pinned name that becomes referenced again fails, a dormant name that loses its translations fails,
and a dead name that gains them fails. The census is now a ledger rather than a footnote, and R1's third
part has a work list with a size.

After this slice: **98 visible literals in 27 files**; the `compose_*` roster is **209** names.

Guards: `test_uri_import_strings.py` is new, 9 tests (parity, resources exist and agree in English, the
three pairs stay separate, no literal, every field referenced, the host view and Activity forward a value,
no hand-built value in Android sources); `test_unreferenced_strings.py` is new, 5 tests. Three older
assertions read the English and now read the value or the call: `test_compose_ui_module.py` (twice) and
`test_native_compose_foundation.py`.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All
sandbox checks passed.", Python **1242** (3 skipped, +14).

Not evidenced: no Android build, no device. The reference scan is heuristic — it cannot see a resource
alias or a `@string/` name assembled by concatenation, and it globs a fixed list of source roots — so
**DEAD is a candidate list, not a licence to delete in bulk**. Nothing here proves a translation fits: the
camera failure message is the longest string in this dialog and the widest on a phone.

### Chunk 10i, 2026-11-20 — the hardware transport handoff, and the first value with no Android face (R1, ninth slice)

`HardwareTransportDialog` is the FIDO2 transport handoff: pick NFC or USB-C, optionally type the key's
PIN, watch the "waiting" line, cancel back to the password form. Seven literals plus the two availability
pairs, the PIN field, the note, `Use NFC` and `Use USB-C`. It takes `HardwareTransportStrings` (11 members).

**This slice has no Android face, and that is the point.** Only the Kotlin/Native unlock host opens this
dialog (`UnlockViewController`); Android keeps its own native transport prompt, so there is no
`AndroidHardwareTransportStrings` and no `compose_*` name was added — asking for sixteen translated strings
for a dialog Android never shows would be work with no screen behind it. The parameters exist anyway, so a
host that does translate can pass its own wording and the strings need not be hunted down again the day
Android's native prompt is retired.

The guard pins that arrangement rather than leaving it a silent difference: it fails if an
`AndroidHardwareTransportStrings` appears, if any Android source builds the value, if the iOS host starts
passing one, and if the four availability fields collapse into two.

`HardwareTransportDialog.kt` was also not compiled by the sandbox at all — it lived only in `iosMain`-adjacent
territory and no Kotlin gate ever saw it. Both new files are in `run.sh` now, so the JVM sandbox compiles
the dialog for the first time and the "no literals" claim is measured rather than assumed.

Three older assertions read the English and now read the value: `test_hardware_busy_cancel.py` (the cancel
is still not gated on busy — the check now pairs the call with the field's default), `test_ios_app.py`
(twice).

After this slice: **91 visible literals in 26 files**; `compose_*` stays at **209**, the first slice since
10a that adds no resource name.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All
sandbox checks passed." (including the newly compiled transport dialog), Python **1249** (3 skipped, +7).

Not evidenced: no Android build, no Xcode, no device. The iOS sheet is not rendered by any gate here, so
nothing shows the long note fits it; and no test can compare Android's native prompt to this value, because
Android never renders this value at all.

### Chunk 10j, 2026-11-20 — the LinSCP import prompt, and closing the gate's blind spots (R1, tenth slice)

`LinScpImportDialog` is opened twice by `VaultComposeView` — read a file, then pick entries — so its
thirteen messages were English on a phone: the title, the format note, both master-key lines, both key
actions, the reading line, the count line, both failures, `Read file`, `Import` and `Cancel`. It now takes
`LinScpImportStrings` with `AndroidLinScpImportStrings` behind it.

Three decisions worth keeping:

* the **field label stays the host's** (`secretLabel`). The host knows whether it is asking for a vault
  password, a backup password or a base64 key — `MainActivity` already passes a translated label — and
  moving it into the value would have made four hosts wrong to fix one;
* the **count line is a formatter** (`readyLine(count)`), resolved through
  `getString(R.string.…, count)` with a `%1$d` placeholder, so the number can move in translation instead
  of being glued on in English;
* `compose_cancel` is the first **generic** `Cancel` in the roster rather than a per-dialog
  `compose_lin_scp_import_cancel`. There is no screen where the shared `Cancel` needs local wording.

**The gate gap, closed.** The hardware slice showed one dialog no Kotlin gate compiled; the audit found
six such files. Four now compile in `run.sh` for the first time (`SharedIntroScreen`,
`NewVaultRestoreDialog`, `CameraCaptureDialog`, `AutomaticBackupDialogStrings`). Two cannot: they read
`PortableAutomaticBackupPolicy` and `portableCardContent` from `:ui-model`, which `ui-foundation` may not
depend on, and the JVM sandbox cannot resolve those types at all. Those two are named, with their reason,
in `test_shared_sources_are_compiled.py` — which asserts that every shared file is either compiled or
excluded, that an excluded file that starts compiling fails, and that the exclusion list stays at two.
Adding a shared file without listing it is now a test failure instead of a quietly unchecked file.

After this slice: **84 visible literals in 25 files**; `compose_*` roster **209 → 222**.

Guards: `test_lin_scp_import_strings.py` is new, 12 tests (parity including the formatter, placeholder in
the resource, the two failures stay two, the label stays the host's, both steps share one value, no
hand-built value); `test_shared_sources_are_compiled.py` is new, 5 tests.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All
sandbox checks passed." on a freshly bootstrapped toolchain, Python **1266** (3 skipped, +17), R stub up to
date.

Not evidenced: no Android build, no device, no desktop window. Nothing renders the dialog in a locale, so a
translated count line — a number inside a sentence with three clauses — is a plural-and-length risk this
chunk measures not at all. And the two excluded files are still compiled by nothing in any gate here.

### Chunk 10k, 2026-11-20 — the camera capture prompt, the second value with no Android face (R1, eleventh slice)

`CameraCaptureDialog` asks for one camera frame, then hands the hidden QR payload back to the reader: a
title, a "no image is saved" note, the three-platform FFmpeg/camera requirements, the device field, the
capture button and `Cancel`. Six literals, now `CameraCaptureStrings`.

Only the desktop host opens it; Android's scanner is a native camera surface. So this is the second value
with **no Android face** — no `AndroidCameraCaptureStrings`, no resource name, `compose_*` unchanged. The
guard treats that as a decision and pins it: an Android face appearing fails the test, any Android source
building the value fails it, and the desktop host is asserted to take the defaults.

`requirements` stays **one** field even though it names Linux, macOS and Windows. It is one sentence with
one remedy ("image/URI import remains available"), and splitting it per platform would leave a host holding
a fragment it cannot render — the opposite of what a wording value is for.

This dialog became gate-compiled only last chunk, so this is the first slice whose "no literals" claim rests
on the compiler having seen the file rather than on a regex over text.

After this slice: **78 visible literals in 24 files**; `compose_*` stays at **222**.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox
checks passed.", Python **1272** (3 skipped, +6), R stub up to date. The toolchain and the Python deps had
to be re-bootstrapped twice during this session — the sandbox's `/tmp` does not survive between turns.

Not evidenced: no desktop window, no camera, no device. Nothing shows the requirements paragraph fits the
frame this dialog gets, and the device string is whatever the platform returns.

### Chunk 10l, 2026-11-20 — the FairEmail backup import (R1, twelfth slice)

`EmailImportDialog` is opened by `EmailImportPasswordComposeView` when the vault reads an encrypted
FairEmail backup: a title, the format note, the password field, the reading line, the account count, the
failure text, `Read backup`, `Import` and `Cancel`. Nine messages, now `EmailImportStrings` with
`AndroidEmailImportStrings` behind it.

Two shapes are deliberate. The account count is a formatter resolved through a `%1$d` placeholder, so the
number can move in translation. The failure text stays **one** message even though it lists five things to
check — password, format, file size, vault capacity, storage — because a host cannot show three quarters of
a remedy; splitting it per cause would need the host to tell the causes apart, and it cannot: the reader
returns one failure for all of them.

`Checks.kt` constructs `EmailImportPasswordComposeView` twice, so both call sites had to pass the value's
English defaults — the second time this slice of work has broken the harness by adding a required host-view
parameter, and the guard cannot catch it because the harness is Kotlin, not a test file. The sandbox did.

After this slice: **72 visible literals in 23 files**; `compose_*` roster **222 → 230**, with the button
reusing `compose_cancel`.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox
checks passed.", Python **1282** (3 skipped, +10), R stub up to date.

Not evidenced: no Android build, no device. Nothing renders the dialog in a locale. The retry path that
keeps the staged bytes alive until a successful read is a host concern with its own checks — this value
changes none of it.

### Chunk 10m, 2026-11-20 — the preferences import confirmation (R1, thirteenth slice)

`PreferencesImportDialog` confirms a portable-preferences file before applying it: a title, the "only these
settings" note, the reading line, the counted plan, the apply detail, the failure line, `Apply settings` and
`Cancel`. Eight messages, now `PreferencesImportStrings` with `AndroidPreferencesImportStrings` behind it.

Three things stayed *outside* the value and each has a reason:

* the **platform name is an argument** to two formatters (`onlyLine(platformName)`,
  `failureLine(platformName)`), because a preferences file is addressed to one client and only the host
  knows which;
* the **apply detail stays the host's** when it has one. Android resolves its own translated
  `preferences_import_question_detail`, and iOS carries different settings (no card layout) so its own
  wording is correct there. The dialog's parameter became `String?`, and the value's copy is the fallback;
* **`failureText` still wins**, for a host that can name the problem safely.

That third point is what made this slice cheap: the dialog already had the host-override shape, so moving
the fallbacks into a value needed no new plumbing — only `?: strings.*` at the two places the override is
consulted.

Two sandbox hits, both from this slice's own edits rather than the migration rule: an import block
rewritten by script ate the `/**` that opened the host file's KDoc, and `Checks.kt` built
`PreferencesImportComposeView` positionally, so the new parameter had to go in by hand. Both were caught by
the Kotlin gate, which is now the only place either could have been.

After this slice: **66 visible literals in 22 files**; `compose_*` roster **230 → 237**.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox
checks passed.", Python **1294** (3 skipped, +12), R stub up to date.

Not evidenced: no Android build, no device. The count line has two placeholders (`%1$d`, `%2$d`); nothing
here shows a translation keeps both numbers in a sensible order, and nothing renders the dialog.

### Chunk 10n, 2026-11-20 — the browser/password-file import (R1, fourteenth slice)

`SharedPasswordImportDialog` is opened by `PasswordImportComposeView` from the vault, through the thin
`:ui` adapter `PasswordImportDialog` that maps `PasswordImport.Mode` onto the portable enum. Thirteen
messages, now `SharedPasswordImportStrings` with `AndroidSharedPasswordImportStrings` behind it, and the
value is threaded through all three layers.

**The two modes are four names, not two plus a prefix.** "Selected: Individual credentials" and "Selected:
Keep original file" are their own fields rather than an English `"Selected: "` glued onto the translated
noun. A language that marks selection with a suffix, a case change or a different word order cannot express
that with a prefix — and gluing one on in code is precisely the failure this migration exists to prevent.
The guard fails if the quadruple collapses or if a prefix is built in code.

Everything else is the shape the earlier slices established: a `%1$d` count formatter, one failure message
(the remedies are a list and a host cannot show three quarters of one), `Read file`/`Import`/`Cancel` with
the last reusing `compose_cancel`.

One correction to a habit: the working anchor `onDismiss = cleanup` in `MainActivity` is **not unique** —
the FairEmail import has the same tail — so the anchor has to include the following
`pending.host = view` lines. The assertion-guarded scripts caught it as a count mismatch rather than a
wrong edit, which is the reason they assert before they write.

After this slice: **60 visible literals in 21 files**; `compose_*` roster **237 → 249**.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox
checks passed.", Python **1304** (3 skipped, +10), R stub up to date.

Not evidenced: no Android build, no device. Nothing renders the dialog; and nothing checks that the archive
mode's explanation matches what `PasswordImport.prepare` actually stores — that is the parser's contract,
not this value's.

### Chunk 10o, 2026-11-20 — the email-account form, the largest value in the migration (R1, fifteenth slice)

`SharedEmailAccountDialog` holds more words than any other dialog here: four mode switches, sixteen field
labels, the artwork trio and the buttons — plus, in the adapter, the label the thumbnail picker shows. It
now takes `SharedEmailAccountStrings` (32 members), threaded through the `:ui` adapter `EmailEntryDialog`
into `VaultComposeView`, with `AndroidSharedEmailAccountStrings` behind it.

Note that the census said "6": the wide count only matches `Text(`, `ForestTextAction(` and
`EntryInputField(`, and this form's labels are arguments to a private `SharedEmailField("…")` helper. So the
number that moved (60 → 54) understates what was done here by about twenty-six strings. That gap is worth
knowing before anyone treats the census as a measure of remaining work rather than a measure of one shape
of literal.

Three shapes, each pinned:

* the **password labels are pairs** (`incomingPassword` / `incomingPasswordStored`). In edit mode the field
  means "blank keeps stored"; the old code appended an English `" (blank keeps stored)"` to the label, which
  a language that cannot put a parenthetical there could not express;
* **`encryptionLine`** takes the section name, so "Incoming encryption" and "Outgoing encryption" share one
  pattern and a translator sets the word order once instead of twice;
* **`keepCurrent` and `automatic`** stay separate — "keep the stored thumbnail" and "pick one from the
  issuer" are different choices, and the form shows each in a different mode.

**Seven names were reused rather than added**: `compose_email_tags_field`, `compose_email_artwork`,
`compose_email_keep_current`, `compose_email_keep_current_artwork`, `compose_email_choose_artwork`,
`compose_email_saving`, plus the long-standing `button_save` and `compose_cancel`. Only 24 names are new;
the guard asserts those exact reuses so a later pass cannot "tidy" them into duplicates.

`EMAIL_EDIT_WARNING` deliberately stays in `PortableInputBounds`: the desktop and iOS hosts already read it
from there, and copying it into this value would let the two drift.

After this slice: **54 visible literals in 20 files**; `compose_*` roster **249 → 273**.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox
checks passed.", Python **1314** (3 skipped, +10), R stub up to date.

Not evidenced: no Android build, no device. Nothing renders the form, so "Incoming authentication type
(FairEmail numeric ID)" — the longest label — is unmeasured against the dialog width in any locale.

### Chunk 10p, 2026-11-20 — measuring the literals the census could not see (R1, sixteenth slice)

No dialog was migrated in this chunk. It fixes the measurement first, because 10o proved the measurement was
wrong in a way that flattered the work.

The wide count matches three call forms: `Text("…")`, `Text(text = "…")` / `ForestTextAction(text = …)`, and
`EntryInputField(label = …)`. English also reaches the screen through a **fourth** shape that matches none
of them: a label handed to a private helper (`SharedEmailField("Account name (optional)", …)`), a
`?: "fallback"`, a default argument, or an item in a list of sentences. Chunk 10o's email form was recorded
as six literals and carried thirty-two; almost all of the difference was this shape.

`test_shared_prose_literals.py` now carries a second table, `ARGUMENT_PROSE`, counting prose-looking
literals — three words or more, with a space, not a URL — after subtracting everything the narrow pattern
already counts. It obeys the same rule as the first: a file that appears unlisted fails, and a listed file
may only shrink. AboutInfo.kt is excluded because it is a generated catalogue, not dialog chrome.

**The corrected number is 107 prose literals in 26 files:**

| file | visible | hidden |
| --- | --- | --- |
| `PasswordChangeDialog` | 3 | 9 |
| `PortableVaultScreen` | 6 | 8 |
| `HardwareEnrollmentDialog` | 0 | 7 |
| `HardwareUnlockDialog` | 1 | 6 |
| `SharedEmailDetailsDialog` | 5 | 0 |
| `PasswordExportDialog` | 5 | 0 |
| `ArchiveExportDialog` | 5 | 0 |
| `SharedThumbnailPickerDialog` | 5 | 2 |
| `SharedVaultEntryDialog` | 0 | 5 |
| `StorageLocationDialog` | 3 | 4 |
| others (16 files) | 21 | 8 |

Two consequences worth stating plainly. First, **`HardwareEnrollmentDialog` and `SharedVaultEntryDialog` were
invisible to the work list**: seven and five messages with no entry in the narrow table at all. Second, the
"remaining" figures in every earlier chunk log were lower bounds, not counts — the trend they show is real,
the magnitude was not.

After this chunk: **54 visible + 53 hidden = 107**; `compose_*` unchanged at **273**.

Evidence: `run.sh` "All sandbox checks passed." (no Kotlin changed), Python **1317** (3 skipped, +3), R stub
up to date.

Not evidenced: the heuristic. A two-word message ("Keep current") is not counted, so the true total is
slightly higher; an English-looking data token of three words would be counted, so it may be slightly lower.
No Android build, no device.

### Chunk 10q, 2026-11-20 — the two dialogs the old work list never had (R1, seventeenth slice)

The second table paid for itself immediately: `HardwareEnrollmentDialog` (seven messages) and
`SharedVaultEntryDialog` (five) had **no entry in the narrow work list at all**, because both were already
parameterised — every message was a `String = "English"` default. Neither was ever scheduled by working
down that list, and both shipped English on hosts that pass nothing.

**`HardwareEnrollmentDialog`** → `HardwareEnrollmentStrings` (8 members). Android passes its own translated
labels, so those stay parameters; each is nullable now, where `null` means "use the value". One needed more
than that: the Android host *deliberately hides* the secondary warning, and `null` cannot mean both "hide"
and "use the default", so `hideSecondaryWarning` is its own flag. Losing that distinction would silently
show Android a warning it decided not to show — the guard pins it.

**`SharedVaultEntryDialog`** → `SharedVaultEntryStrings` (13 members) covering three routed dialogs: PIN
entry, HOTP counter confirmation, delete confirmation. Android already translated all fifteen parameters
from `VaultDialogStrings` through the `:ui` adapter, so its rendering is unchanged — and the guard asserts
the adapter still passes every field. `Cancel` is resolved **once** (`val cancel = cancelLabel ?: strings.cancel`)
rather than three times, because all three branches show the same button and three copies are three chances
to translate it differently.

What this slice did **not** do is translate anything new. The Kotlin/Native unlock host still passes nothing
and still renders English: it gained the seam (one value instead of fifteen parameters), not the words. That
is the honest description of the change, and the docstrings say so.

After this slice: **54 visible + 41 hidden = 95** prose literals in 24 files; `compose_*` unchanged at **273**.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox
checks passed.", Python **1329** (3 skipped, +12), R stub up to date.

Not evidenced: no iOS build, no Android build, no device, no desktop window. The two post-enrollment status
lines the desktop host computes ("Enrollment saved…", "Enrollment did not report success…") live in
`ComposeMain.kt` and remain English — host-owned text this chunk did not move.

### Chunk 10r, 2026-11-20 — the vault-password change, the biggest single file (R1, eighteenth slice)

`PasswordChangeDialog` carried twelve messages — three visible literals and nine hidden ones, which made it
the largest single file in the corrected census. It now takes `PasswordChangeStrings` with
`AndroidPasswordChangeStrings` behind it.

**Two pairs are pairs, not one message with a suffix.** The dialog means different things depending on
whether the change locks the vault (desktop, Kotlin/Native) or re-encrypts under the open session
(Android's settings path, `requiresUnlock = false`): the note changes, and so do the submit label and the
post-result button. All three are separate fields, and the guard fails if any collapses.

`invalid` stays one message although it lists four conditions (current password present, new password
present, new differs, confirmation matches). The form is refused wholesale and the remedy is "re-enter all
fields"; splitting it would hand a host fragments of a sentence to assemble.

One deliberate asymmetry in the face: Android only ever renders the `rekey` branch, but
`AndroidPasswordChangeStrings` maps the locked branch too. A face that mapped only the branch a host happens
to use would break the day another host is wired to it — and the desktop and iOS hosts *do* lock.

After this slice: **51 visible + 32 hidden = 83** prose literals in 22 files; `compose_*` roster **273 → 285**.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox
checks passed.", Python **1339** (3 skipped, +10), R stub up to date.

Not evidenced: no Android build, no device. Nothing renders either mode, so the long locked-vault note — the
longest paragraph in the vault dialogs — is unmeasured against the dialog height.

### Chunk 10s, 2026-11-20 — the portable vault screen, accessibility text included (R1, nineteenth slice)

`PortableVaultScreen` is the Kotlin/Native host's main screen; Android and the desktop draw their own. Fourteen
messages were hard-coded in it — the toolbar labels, the tools bar, the search hint, and **seven
accessibility descriptions**. It now takes `PortableVaultScreenStrings` (18 members), with no Android face
because Android never opens it.

The descriptions are the interesting half. "Add an entry", "Sort entries", "Backups and links", "Lock the
vault", "Tools and settings", "How selected tags combine", "Clear the search and tag filters" are user-facing
text for anyone using a screen reader, and they were English for exactly the reason the labels were: nobody
had moved them. A translated label with an English `contentDescription` is a screen reader still speaking
English, so the guard fails if any `contentDescription` is a literal again.

`appName` (`OfflineOTP`) is a brand and stays as-is; it is a field so a host could rebrand, and the guard
asserts the default rather than demanding the literal disappear. Everything else visible on that screen —
tab labels, counts, card text, tool groups, row titles — already came from `PortableVaultState`, which is why
the screen's remaining surface was chrome only.

Two test corrections: `test_ios_app.py` asserted the six English descriptions as literals in the renderer and
now pairs each with its field; and `test_shared_sources_are_compiled.py` caught the new value file as
neither compiled nor excluded — the file can compile, so it is in `run.sh`, and the screen itself remains one
of the two documented exclusions because it reads `:ui-model`.

After this slice: **45 visible + 24 hidden = 69** prose literals in 20 files; `compose_*` unchanged at **285**.

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox
checks passed.", Python **1345** (3 skipped, +6), R stub up to date.

Not evidenced: no iOS build, no device, no VoiceOver session. Nothing renders the screen, so a translated
description that reads badly aloud is a risk this file cannot measure — only one that reads in English.

### Chunk 10t, 2026-11-20 — the artwork picker, and five callers that had to forward it (R1, twentieth slice)

`SharedThumbnailPickerDialog` / `SharedThumbnailPickerContent` is the searchable artwork picker. Its chrome —
the search field, the "default uses a letter tile" note, the empty-result line, the "(selected)" marker and
the back action — was English, and so were the standalone dialog's title, busy line and dismiss button.
`SharedThumbnailPickerStrings` (10 members) covers all of it, with `AndroidSharedThumbnailPickerStrings`
behind it.

Two shapes worth keeping:

* **the `(selected)` marker is a formatter.** `selectedName(name)` passes the name to a `%1$s` placeholder, so
  a language can put the marker before the noun, after it, or express it with a different word. The old code
  concatenated `" (selected)"`;
* **the dismiss button gets its own name, not `compose_cancel`.** The shared default is "Close" while the
  `:ui` adapter had hard-coded "Cancel"; borrowing the generic Cancel key would have silently changed the
  shared default's meaning on Android only. The adapter now reads the value.

**The forwarding was the real work.** The picker is embedded rather than opened: the manual-entry, password
and both email forms each pass an `artworkPicker` lambda, so a translated picker inside an untranslated form
would have been worse than no change at all. `pickerStrings` is now a parameter of all four embedding
dialogs and of the `:ui` `ThumbnailPicker` adapter, and `VaultComposeView` passes one value to all four call
sites. The adapter's own `unchangedLabel` split ("Keep current artwork" / "Automatic from issuer") moved into
the value as well.

Two older guards needed retargeting, both for good reasons: `test_portable_surface_navigation.py` asserted the
"Saving…" literal, and `test_shared_password_entry_strings.py` asserted that the password adapter passes *no*
`strings =` at all — written before the picker existed. It now asserts the narrower truth: the adapter forwards
the picker value and still does not build wording for the password form.

After this slice: **40 visible + 22 hidden = 62** prose literals in 19 files; `compose_*` roster **285 → 295**
(eight new, one reused: `compose_email_keep_current_artwork`).

Evidence: `compile-ui` 411 (+3 harness), `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox
checks passed.", Python **1354** (3 skipped, +9), R stub up to date.

Not evidenced: no Android build, no device, no desktop window. Nothing renders the picker, so the 240 dp list
and the search field are unmeasured in any locale, and the Kotlin/Native host still takes English defaults.

## Chunk 10u — the password-archive chooser

`ArchiveExportDialog` is the last dialog opened from two places — the vault overflow menu and the empty export
state — so it was also the last place where the same English was written once and rendered from two hosts.
`ArchiveExportStrings` carries its five messages (`title`, `note`, `empty`, `archiveLine`, `cancel`), and
`ArchiveExportComposeView` gained the value so both `MainActivity` openers resolve it from
`AndroidArchiveExportStrings`.

**The archive line is a formatter, and that mattered here.** The old code built the row label in Kotlin:

```kotlin
ForestTextAction(text = "Archive ${index + 1}: $label", onClick = { onSelect(index) })
```

That fixes three things a translation may want to move: the word "Archive", the colon, and the order of the
number and the stored label. `archiveLine(index + 1, label)` now fills `%1$d` and `%2$s`, and the shared
default keeps the old wording exactly so nothing shifts for hosts that pass no value. The `+ 1` stays at the
call site: the dialog selects by zero-based index and the message is one-based, and moving that adjustment into
the string would put arithmetic in a translator's hands.

The note is the longest text in the shared UI — a three-clause warning about hidden archives, no encryption,
and untrusted spreadsheet formulas. It is now one message in one place instead of a string literal inside an
`AlertDialog`'s `text` slot, which also means the security caveat is translated alongside the buttons rather
than being the one paragraph that stays English on a localized device.

One older guard needed retargeting: `test_compose_ui_module.py` asserted that `"exact imported bytes"` appeared
in `ArchiveExportDialog.kt`, i.e. that the security promise was written in the view. It now asserts the
promise lives in `ArchiveExportStrings.kt` and that the view renders `strings.note` — the narrower true
invariant.

After this slice: **35 visible + 22 hidden = 57** prose literals in 18 files; `compose_*` roster **295 → 298**
(three new, the cancel button reuses `compose_cancel`).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1364** (3 skipped, +10), R stub up to date.

Not evidenced: no Android build, no device, no desktop window. The desktop and Kotlin/Native hosts still take
the English default, and nothing renders the note against a real dialog height in any language — the
three-clause warning is the text most likely to overflow once it is translated into a longer language.

## Chunk 10v — the browser-password CSV chooser

`PasswordExportDialog` had five visible literals and two of them were sentences assembled in Kotlin. The
`Excluded:` line interpolated two counts mid-sentence and the row label interpolated three values:

```kotlin
Text(text = "Excluded: $foreign non-browser password records and $archives password archives. Other entry types are not included.")
... ForestTextAction(text = "Group ${index + 1}: ${browser} — ${recordCount} records", ...)
```

`PasswordExportStrings` carries six messages. `excludedLine(records, archives)` fills `%1$d` and `%2$d`;
`groupLabel(number, browser, count)` fills `%1$d`, `%2$s` and `%3$d`. Both defaults reproduce the old wording
exactly, so a host that passes nothing sees no change.

**The label lives in the value, not in the request.** The rows are strings by the time the dialog sees them, so
each host has to format them. `MainActivity` now calls `chooserStrings.groupLabel(...)` and the desktop host does
the same, which gives the wording one home instead of two copies of the same sentence in two modules. While
doing that, the desktop call started using `PasswordCsvExport.browserName(...)` where it had interpolated the
enum directly — the desktop rows used to read "Group 1: CHROME — 3 records" and now read "Chrome", matching
Android. That is a visible change, and a welcome one, but it is a change: it is not just a move.

One wart was deliberately carried over: `%3$d records` is the same word for every count, so a group of one
still says "1 records". Fixing it needs plural resources (`plurals` with a quantity), which is a different
change from moving the wording, and doing it silently inside a translation slice would have hidden a
behaviour change in a text move.

One older guard needed retargeting: `test_compose_ui_module.py` asserted `"spreadsheet formulas"` and
`"password archives"` inside `PasswordExportDialog.kt`, i.e. that the plaintext warning is written in the view.
Both now point at `PasswordExportStrings.kt`, and the view is checked for `Text(text = strings.note)`.

After this slice: **30 visible + 22 hidden = 52** prose literals in 17 files; `compose_*` roster **298 → 303**
(five new, the cancel button reuses `compose_cancel`).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1375** (3 skipped, +11), R stub up to date.

Not evidenced: no Android build, no device, no desktop window. Nothing renders the note at a real dialog
height in any language; and the iOS host builds its `pwGroup:` row titles in Swift, so iOS rows stay English
even though the dialog chrome around them is now translated.

## Chunk 10w — the FairEmail connection details dialog

Five visible literals became seven messages: the title, the "could not read" fallback, two edit actions, the
show/hide secrets pair and the dismiss verb. The pair is the interesting part — it was one line choosing between
two English sentences:

```kotlin
text = if (secretsVisible) "Hide passwords" else "Show passwords",
```

That is two messages, so `SharedEmailDetailsStrings` carries `showSecrets` and `hideSecrets` separately. No
slice so far has had to resist the temptation to model this as a `"Show "`/`"Hide "` prefix plus a shared noun,
and this one is where that would have been easiest; the guard now asserts that neither resource name contains a
space, i.e. that both are whole messages and not fragments.

**This slice also removed an invisible English coupling outside the dialog.** The iOS host decided whether the
secrets were visible by comparing a Swift-supplied row title against its own copy of the literal:

```kotlin
secretsVisible = toggleRow?.title == "Hide passwords",
```

Two copies of one sentence, one in the shared dialog and one in the host, would drift the moment either is
translated. Both sides now read `emailDetailsStrings.hideSecrets`, so the comparison and the button share a
source. The row title itself still comes from Swift, so this remains the one place where the iOS host has to
agree with the value in English — but it now agrees with the value rather than with a copy of it.

**One key was generalised rather than copied.** The dismiss verb here is "Close", not "Cancel", so it cannot
borrow `compose_cancel`. Slice 10t had added `compose_thumbnail_picker_close` for the picker; a second dialog
needing the same word made that name wrong, so the roster now holds one generic `compose_close` and both
mappers read it. This is a rename with no text change and no translations existed to lose, but it did require
retargeting `test_shared_thumbnail_picker_strings.py`, which asserted the dialog-specific name. The invariant the
guard was protecting — "Close" must not be `compose_cancel` — is unchanged.

One older guard needed retargeting: `test_compose_ui_module.py` asserted `"Show passwords"` inside
`SharedEmailDetailsDialog.kt`, i.e. that the toggle text is written in the view.

**Not moved:** the warning above the rows is `PortableInputBounds.EMAIL_EDIT_WARNING`, an English constant in
`:ui-contract` shared by all five email dialogs. It is not a literal in this file, so no census table sees it;
it needs its own slice, and until then a translated details dialog still opens with an English paragraph.

After this slice: **25 visible + 22 hidden = 47** prose literals in 18 files; `compose_*` roster **303 → 309**
(six new, and the picker's "Close" key generalised).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1386** (3 skipped, +11), R stub up to date.

Not evidenced: no Android build, no device, no Xcode, no desktop window. Two hosts (`ComposeMain.kt` and the
iOS controller) now hold a file-level `private val ... = SharedEmailDetailsStrings()` so their English comes
from one place, but neither is translated, and nothing renders this dialog in a second language.

A note on the file count in these entries: the earlier chunks reported it as narrow + hidden tables rather than
as their union, which undercounted by one or two. Measured at each tip, the union went 21 → 20 → 19 → **18**
files across 10t → 10u → 10v → 10w. The literal totals were always exact.

## Chunk 10x — the auto-lock timeout dialog

Four visible literals and two hidden ones became seven messages. Two shapes need explaining.

**The "Selected:" marker is a formatter.** The current row was built by prefixing in code:

```kotlin
text = if (seconds == selected) "Selected: $label" else label,
```

The marker is first and the colon is English, so `selectedOption(label)` now fills one `%1$s` placeholder and a
translation can move the marker behind the label, drop the colon or use a different word. This is the same
decision slice 10t made for the artwork picker's `(selected)`, reached from the opposite side: the picker
appended, this prefixed, and both are now arguments.

**The background-relock label became an override with a shared fallback.** All three hosts already said
something different, because the affordance differs:

| host | phrase |
| --- | --- |
| Android | "backgrounded or minimized" (the shared default) |
| desktop | "window is minimized" |
| iOS | "enters background" |

The parameter was `String` with an English default baked into the signature, so the shared default was invisible
to every census table and the three hosts were four copies of one idea. It is now `String? = null` and the
dialog falls back to `strings.relockOnBackground`. Null means "use the shared wording" and nothing else: whether
the checkbox exists is still decided by `relockOnBackground: Boolean?`, so the nullable parameter does not grow
a second meaning.

Adding a required `strings` to `AutoLockComposeView` also caught a second Android opener in `SettingsActivity`
that the vault's own menu path had hidden — `run.sh` failed on it with "no value passed for parameter 'strings'",
which is exactly what a required parameter is for.

**The biggest remaining hole in this dialog is next door.** The option rows — "Disabled", "1 minute",
"30 minutes", "30 seconds" — come from `AutoLockOptions.label` in `:ui-contract`, which writes them with a
hand-rolled plural (`"${seconds / 60} minutes"`). They are the strings a user actually scans before choosing a
timeout, they are not in any census table because they live in another module, and a translated dialog would
still show them in English. A guard now records that on purpose rather than leaving it as an oversight.

After this slice: **21 visible + 20 hidden = 41** prose literals in 17 files; `compose_*` roster **309 → 315**
(six new, cancel reuses `compose_cancel`).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1398** (3 skipped, +12), R stub up to date.

Not evidenced: no Android build, no device, no Xcode, no desktop window; and this slice's `/tmp` — the Kotlin
toolchain and the Python deps — was wiped between turns and re-bootstrapped, so the first suite run reported
import errors for six modules until `pyyaml`/`cryptography` were reinstalled. Nothing in the repository changed
because of that; the numbers above come from a clean run after the rebuild.

## Chunk 10y — the hardware-key copy dialog

Four literals became five new messages, and three existing parameters changed shape without changing what any
host passes.

**Three overrides became nullable fallbacks.** The dialog already took `transportNotice`, `confirmLabel` and
`dismissLabel` from the host, but with English defaults written into the signature — invisible to both census
tables, the same shape slice 10x found in the auto-lock dialog. They are now `String? = null` with the dialog
falling back to `strings.transportNotice`, `strings.confirm` and `strings.dismiss`. Android still passes
"OK"/"Cancel" and its own wording, so nothing on a phone changed.

**One resource was reused instead of created, and the reason is worth recording.** The two notices are not the
same paragraph:

| host | what it says |
| --- | --- |
| shared default | "first connected **PC/SC** OATH key", touch required, duplicates refused |
| Android `hardware_copy_warning` | "sends the secret over **USB or NFC**", app copy stays, HOTP counters diverge |

The Android one is more accurate on a phone: it names the transports the device actually has. So the Android
face maps `transportNotice` onto the existing **translated** `hardware_copy_warning` rather than shipping a
second paragraph that talks about PC/SC readers. The parity guard exempts that one field from "agrees with the
default" and asserts the reuse instead — an exemption with a reason, not a loosened check.

The long English paragraph also stays in exactly one place: `DEFAULT_HARDWARE_COPY_NOTICE` is a public constant
in this module, so the value's `transportNotice` default *is* that constant rather than a copy of its text. A
guard counts the occurrences to keep it that way.

**A visible inconsistency, not fixed here:** the Android confirm button says "OK" for an action that writes a
secret seed into a hardware key, while desktop and iOS say "Export seed to connected key". That predates this
slice and is a wording decision for the platform owners, not something a text-move should quietly change.

After this slice: **17 visible + 19 hidden = 36** prose literals in 17 files; `compose_*` roster **315 → 320**
(five new; the dismiss verb reuses `compose_close`, the notice reuses `hardware_copy_warning`).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1409** (3 skipped, +11), R stub up to date.

Not evidenced: no Android build, no device, no Xcode, no desktop window. The notice is the longest text in this
dialog and nothing measures it against a real dialog height in any language.

## Chunk 10z — the unlock screen

This screen already had a value: `UnlockStrings` carried the app title, the password label, "Unlock" and
"Unlocking…" since before the migration began. The rest of the chrome was hardcoded, so a host that filled in
those four got a translated title above an English "Create vault" button. The six remaining messages were added
to that same value rather than to a second one beside it — one screen, one value, and the "first run" half of
the screen is not a separate screen.

**Appending had to respect a positional call.** The `:ui` adapter builds the value by position:

```kotlin
UnlockStrings(strings.appTitle, strings.passwordLabel, strings.unlockAction, strings.unlocking)
```

So the new members go at the end, and a guard pins the first four names in order. Inserting `createNote` after
`passwordLabel` would have compiled and silently mislabelled three fields.

**This is the first slice with no Android face, and that is the finding.** No Android host renders
`SharedUnlockScreen`: the phone's unlock is the legacy XML activity with its own translated resources, and the
only Compose hosts are the desktop window and the iOS app, both English. Writing `compose_unlock_*` names here
would have created resources for a screen Android never draws, so a guard asserts that no Android source calls
this composable — if that ever changes, the guard fails and the resources become a real task rather than a
guess.

**One behaviour left exactly as it was.** The iOS host passes `quickUnlockLabel ?: ""`, i.e. when Swift supplies
no label the button caption is empty; the shared default "Unlock with security key" never appears there. Making
the parameter nullable did not change that, because `""` is still a host-supplied non-null value. It is a
question for the iOS host, not one a text-move should answer, so it is recorded rather than fixed.

After this slice: **13 visible + 18 hidden = 31** prose literals in 16 files; `compose_*` roster stays at
**320** (no new resources, by design).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1418** (3 skipped, +9), R stub up to date.

Not evidenced: no desktop window, no iOS build, no device. Nothing renders the create-vault form at a real window
height in a longer language, and the empty-caption case above is untested on a device.

## Chunk 10aa — the storage location dialog

Three visible literals and the two label-shaped defaults became five messages. The interesting part is not the
move, it is **how differently the three hosts answer the same question**:

| host | where the files are | guidance |
| --- | --- | --- |
| desktop | a portable folder | `DEFAULT_STORAGE_LOCATION_GUIDANCE`: relocating a folder, `-Dofflineotp.home`, "this dialog does not move files" |
| Android | private app storage | "app data directory… wrapped key file"; "use password-encrypted backups to move accounts" |
| iOS | a sandbox container | "the app container…"; "use password-encrypted backups to move to another device" |

Each paragraph is correct for its platform, and a single translated default would be wrong for two of the three.
So `title` and `guidance` stay **nullable overrides** with the portable-folder text as the fallback, and the
Android face maps `guidance` onto the phone's own two already-translated resources rather than a new paragraph
about relocation.

**The two headings are the real fix.** "Current data directory (opened at startup)" and "Managed filenames (not
all files necessarily exist)" were hardcoded with no Android resource at all, so a localized phone showed
translated guidance paragraphs under English headings.

**Simplification, not just a move:** the Android face now supplies that guidance pair from the same two
resources, so both Android openers stopped repeating the `listOf(getString(…), getString(…))` argument. Two
copies of a two-paragraph list in two activities is exactly the kind of thing that drifts, and a guard now
asserts the openers no longer carry it.

One census entry had to be *added* rather than removed: the dialog still holds the three paragraphs of
`DEFAULT_STORAGE_LOCATION_GUIDANCE`, which the value reuses instead of copying (the same arrangement as chunk
10y's transport notice). The table records 3 for this file, with a comment saying why, so it stays exact instead
of merely smaller.

After this slice: **10 visible + 17 hidden = 27** prose literals in 16 files; `compose_*` roster **320 → 322**
(two new headings; the title and close verb reuse `compose_storage_location` and `compose_close`).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1430** (3 skipped, +12), R stub up to date.

Not evidenced: no Android build, no device, no Xcode, no desktop window. The Android dialog title is still the
shorter "Storage location" (`settings_title_storage_location`) while the shared default is "Portable storage
location"; that difference predates this slice and is left alone.

## Chunk 10ab — the FIDO2 PRF unlock form

Seven strings, and six of them were in the parameter list. This dialog is the reason the second census table
exists: the narrow pattern counts prose inside `Text(...)` calls, and ten of this dialog's eleven lines were
defaults in the signature —

```kotlin
transportNotice: String = "Connect the FIDO2 PRF key…",
pinLabel: String = "FIDO PIN (optional)",
confirmLabel: String = "Unlock with enrolled key",
dismissLabel: String = "Back to password",
cancelBusyLabel: String = "Cancel attempt",
busyNotice: String = "Waiting for security key… Cancel abandons this attempt: the PIN is " +
    "discarded, nothing is unlocked, and password unlock stays available."
```

All six were invisible to the narrow table; only the title literal was not. `HardwareUnlockStrings` now holds
all seven, and the parameters stay as nullable overrides because the phone genuinely says different things: it
passes `hardware_unlock_notice` + `hardware_connect` as one two-paragraph notice and
`hardware_unlock_button` ("Unlock with security key") as the confirm label, where the shared default says
"Unlock with enrolled key".

**A concatenation had to be joined.** `busyNotice` was built from two string literals joined across a line break
in the middle of a sentence. A translator cannot be asked to make two halves meet at a fixed point, so it is one
message now — and the guard asserts no `" +` split survives.

**The PIN label was reused, not created:** `hardware_fido_pin_hint` already reads exactly "FIDO PIN (optional)"
and is translated, so creating `compose_hardware_unlock_pin` would have been a second name for one string on the
same platform.

Two older guards moved with the words: `test_hardware_busy_cancel.py` asserted `cancelBusyLabel: String =
"Cancel attempt"` and the busy sentence inside the dialog, and `test_shared_ui_feedback.py` asserted
`Text(text = transportNotice)`. Both now point at the value and at the null-tolerant render.

Adding a required `strings` to `HardwareUnlockComposeView` also broke the sandbox harness, which constructs that
view positionally with an unattached activity. `Checks.kt` now passes the shared English value explicitly with a
comment saying why it cannot resolve resources there.

After this slice: **9 visible + 11 hidden = 20** prose literals in 15 files; `compose_*` roster **322 → 328**
(six new, the PIN label reused).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1441** (3 skipped, +11), R stub up to date.

Not evidenced: no Android build, no device, no desktop window. The busy state is unreachable in the desktop unit
tests, so "Cancel attempt" replacing "Back to password" is verified as source and as a rendered string, never as
a press on a real key wait.

## Chunk 10ac — the in-flight verbs

Four dialogs take every word from their caller — title, message, button labels — and each held exactly one
hardcoded verb. They had no `strings` parameter at all, so the verb was the only English in an otherwise fully
caller-driven dialog:

| dialog | verb |
| --- | --- |
| `EntryConfirmationDialog` | "Working…" |
| `EntryCounterDialog` | "Saving…" |
| `MultiChoiceSelectionDialog` | "Saving…" |
| `SharedEntryPinDialog` | "Saving…" |
| `PreferencesExportDialog` | "Exporting…" |

`SharedProgressStrings` serves all five call sites: these are verbs, not dialog chrome, and the same action should
read the same way wherever it is reported. Screens that own a full dictionary keep their own `saving`
(`EmailDialogStrings`, `SharedPasswordEntryStrings`, `SharedCardLayoutStrings`, `SharedManualEntryStrings`,
`SharedEmailAccountStrings`, `SharedThumbnailPickerStrings`), so the roster now writes "Saving…" three times:
`compose_progress_saving`, `compose_email_saving`, `compose_thumbnail_picker_saving`. Folding those together is a
separate question — a screen may want a more specific verb — but the duplication is recorded, not hidden.

**A design that failed, kept as a lesson.** The first attempt avoided touching eleven Android call sites: widening
`ComposeDialogHost.activity` to `protected` and resolving the value inside each view's `Content()`. It does not
compile — `:ui` is built *without* the `app` module on its classpath, so an `:ui` source cannot name
`AndroidSharedProgressStrings`. The parameter is required instead and the Android callers pass it, exactly as every
earlier slice did; `Checks.kt` and `compile-desktop` both caught the mistake before it reached the suite.

After this slice: **4 visible + 11 hidden = 15** prose literals in 11 files; `compose_*` roster **328 → 331**.

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1449** (3 skipped, +8), R stub up to date.

Not evidenced: no Android build, no device, no desktop window. Nothing waits on a real save, so the verbs are
verified as rendered source and as resolved resources, never as a spinner someone watched.

## Chunk 10ad — the OTP code area

The last of the old hardcoded chrome in the code area, and the most interesting of the small slices because two of
its three literals were *concatenations* rather than sentences:

```kotlin
text = "${remainingSeconds}s"                                   // countdown unit
"Code " + displayedToken.toCharArray().joinToString(" ")        // accessibility, in two places
"Previous token " + previousToken.toCharArray().joinToString(" ")  // accessibility
```

Each fixed a word order and an absence of space in English. `SharedCodeAreaStrings` carries three formatters
(`%1$s`, `%1$s`, `%1$ds`) plus the `pinRequired` label, and the digits still arrive already spaced (`1 2 3 4 5 6`)
because reading them one at a time is a property of the code, not of the language.

**The description was written twice.** `SharedVaultRenderer` built its own `"Code " + digits` for the card and
`SharedVaultCodeArea` built another as a fallback. Both now call `strings.codeDescription(...)`, so the two
cannot drift apart.

**This value is threaded through the dictionary that already existed.** `VaultStrings` (jvm host) gained
`codeDescription`, `previousCodeDescription` and `secondsRemaining`, `AndroidVaultStrings` maps them to the three
new `compose_code_*` resources, and `VaultComponents` builds the shared value from them for each card. The iOS
host still takes the defaults: its card text comes from `PortableCardText`, which this slice does not touch.

**A census honesty note.** The remaining entry for `SharedVaultComponents.kt` in the hidden table is a *KDoc
phrase* — `"time left in this step"` in a doc comment for the countdown ring — not user-visible text. It is
recorded at 1 with a comment rather than reworded to make the number smaller: the census counts string literals,
and pretending otherwise would hide its blind spot.

Two guards moved: `test_compose_ui_module.py` and `test_ios_app.py` both asserted the `"Code " + …` concatenation
in the renderer, which is exactly what changed.

After this slice: **3 visible + 11 hidden = 14** prose literals in 11 files; `compose_*` roster **331 → 334**.

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1458** (3 skipped, +9), R stub up to date.

Not evidenced: no Android build, no device, no screen reader. Nothing here listens to a TalkBack utterance or
watches a countdown, so the spacing that makes the digits readable is assumed rather than heard, and the iOS card
still speaks its description from the defaults.

## Chunk 10ae — the page frame and the first-run counter

Two literals, one per shared frame, and both of them the sort of text a reader stops seeing: the "Back" that
`SharedPageNavigation` drew above every secondary page, and the `"${step + 1} / $count"` that `SharedSetupShell`
drew above the first-run wizard.

**Why the back verb mattered.** `SharedPageNavigation` hosts Settings, Tools and every other page that returns to
the vault. The page *content* inside it had already been migrated, so a translated device showed a translated page
under an English back button — the one word that tells a user how to leave. `SharedNavigationStrings.back` is a
single member with an English default, and a page that wants a different word ("Done", "Close") passes its own.

**The counter is a formatter, not a sentence.** `SharedSetupStrings.stepCounter: (Int, Int) -> String` fills
`%1$d / %2$d` and receives the step *already one-based* — counting from zero is a property of the wizard, not of
the language — so the call site reads `strings.stepCounter(step + 1, count)`. Back and Next stayed host-supplied:
the wizard's last step says "Finish" on some platforms and "Next" on others, which no shared default can know.

Both values are threaded from the app: `SettingsOverviewComposeView` and `BackupOverviewComposeView` take
`navigation` (`AndroidSharedNavigationStrings`, `compose_navigation_back`) and `SetupShellComposeView` takes
`setup` (`AndroidSharedSetupStrings`, `compose_setup_step_counter`). Two resources, so the roster is
**334 → 336**.

**A new guard caught a live defect, which is the reason to write it.** The scripted edit that threads
`strings = navigation` into the three call sites in `ComposeDialogViews.kt` aborted on an earlier assertion and
therefore wrote nothing; the tree still compiled, because an unused `private val` is only a warning, and `run.sh`
still passed. `test_page_frame_strings.py` failed two assertions later — the hosts had the value and never passed
it, so Android was still rendering the English defaults it had just stopped hard-coding. Both call sites now read
`strings = navigation` / `strings = setup`, and the guard pins the count.

Three older assertions had to move, because each pinned the call shape this slice changed:
`test_compose_settings_boundary.py` and `test_shared_ui_feedback.py` (twice) asserted
`SettingsOverviewComposeView(this, ::dispatchSettingsOverviewAction)` and `BackupOverviewComposeView(this)`, which
now carry the dictionary argument.

After this slice: **1 visible + 11 hidden = 12** prose literals in 9 files; `compose_*` roster **334 → 336**.

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1465** (3 skipped, +7), R stub up to date.

Not evidenced: no Android build, no device, no RTL device. A right-to-left locale is the case a `/` separator
formatter exists for, and nothing here renders one — the resource is translatable, the rendering is untested.

## Chunk 10af — the auto-lock timeout rows, and the app's first plurals

The one constant both census tables were blind to. `AutoLockOptions.label` in `:ui-contract` built
`"Disabled"`, `"1 minute"`, `"30 seconds"` with a hand-written `${seconds / 60} minutes`, and those are the strings
a user scans before choosing a timeout. It was invisible for a module reason, not a measurement one: the tables scan
`ui-foundation` for `Text("…")`, and the wording was a function in `:ui-contract`.

**The value now owns the seam and the contract keeps the English.** `AutoLockStrings.durationLabel: (Int) -> String`
is what the dialog rows and the Android settings row read; its default is `AutoLockOptions::label`, so the five
branches exist once instead of twice and the desktop and Kotlin/Native hosts still get English without resource
plumbing. `AutoLockOptions` did not lose its function — it lost its callers on every user-visible surface, which is
the part the guard pins.

**Android maps it to real plurals.** One string (`compose_auto_lock_disabled`) and the app's **first two `<plurals>`**
(`compose_auto_lock_minutes`, `compose_auto_lock_seconds`, each with `one`/`other`). The grouping — zero is disabled,
whole minutes are said in minutes — stays shared, because that is structure; the unit word and its agreement are the
language's. The quantity passed to the plural is the number the row *shows* (`seconds / 60` for minutes), which is
the bug a `%1$d minutes` string would have kept.

Two consequences worth recording:

* **The sandbox resources stub grew `getQuantityString`.** It answers with a placeholder id like `getString`, so a
  check can prove the right plural id was asked for with the right quantity and nothing more. Plural *rules* are not
  evaluated anywhere in this tree: Russian, Arabic or Welsh agreement is unrendered and unproven. That limit is in
  the guard's docstring rather than implied away.
* **The settings screen had a second copy of the problem.** `SettingsActivity` wrote its Auto-lock row subtitle with
  `AutoLockOptions.label(...)` directly, so even after the dialog was translated the row that opens it stayed
  English. It now reads `AndroidAutoLockStrings.of(this).durationLabel(...)` — the same value the dialog uses.

One guard was *replaced* rather than deleted: `test_auto_lock_strings.py` had `test_the_option_labels_are_still_shared_english`,
which asserted the hole on purpose so it could not be forgotten. Its replacement asserts that neither the dialog nor
the settings row references the contract function, that no shared UI file outside a `*Strings.kt` does, and that the
default delegates instead of repeating the branches. `test_build_unification.py` pinned
`AutoLockOptions.label(seconds)` inside the dialog and now pins `strings.durationLabel(seconds)`. The desktop golden
contract test (`golden/auto-lock-options.json`, shared with the Swift contract) still compares the English wording,
because that is exactly what the golden is: the default a host without resources gets.

After this slice: **1 visible + 11 hidden = 12** prose literals in 9 files (unchanged — the constant was outside both
tables); `compose_*` roster **336 → 339** (337 `<string>`, 2 `<plurals>`).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1473** (3 skipped, +8), R stub up to date.

Not evidenced: no Android build, no device, no non-English locale. Nothing here shows a plural form being selected —
the guards show the request, and the agreement itself is assumed.

## Chunk 10ag — the email editors' warning paragraph

The last shared constant the census could not see. `PortableInputBounds.EMAIL_EDIT_WARNING` — a 41-word paragraph
about edits not being recoverable — was rendered by five shared dialogs (`SharedEmailEditDialog`,
`SharedEmailPasswordDialog`, `SharedEmailSettingsDialog`, `SharedEmailAccountDialog`, `SharedEmailDetailsDialog`)
as `Text(PortableInputBounds.EMAIL_EDIT_WARNING)`. Neither table saw it: it is a constant in `:ui-contract`, and
the dialogs contain no literal at all.

**The paragraph did not get five copies.** The obvious move — one `warning` member in each of the five dialogs'
values with the English text inlined — would have put one sentence in five dictionaries, which is how two of them
start to differ. Instead the three values the five dialogs already take (`EmailDialogStrings` covers three of them,
`SharedEmailAccountStrings` and `SharedEmailDetailsStrings` one each) carry `warning`, and **all three default to
the contract constant**. One English source, one Android resource (`compose_email_edit_warning`), read by three
mappers and rendered by five dialogs. A host without resources — the desktop window, Kotlin/Native — renders
exactly the paragraph it rendered before.

**No host call site changed.** This is the payoff of putting the member on values the dialogs already receive: the
Android hosts that pass `AndroidEmailDialogStrings.of(context)` / `AndroidSharedEmailAccountStrings` /
`AndroidEmailDetailsStrings` get the translation without a new parameter anywhere, and `compile-ui` and `run.sh`
confirm the signatures did not move.

Three guards had to learn a new default shape. Their parity checks read `val x: String = "…"` to compare the
Kotlin default with the resource text, and `val warning: String = PortableInputBounds.EMAIL_EDIT_WARNING` matches
none of that; each now resolves constant-referenced defaults by reading the contract and joining its concatenated
literals. Without that, the new field would have been silently unmapped rather than reported — the same class of
blind spot the census has, caught this time because the parity tests compare field *sets*.

`test_email_edit_warning.py` is new (9 tests): no dialog references the constant, all five render `strings.warning`,
all three values declare it with the constant as the default, all three mappers read the one resource, the
resource still says the same English — including the two quirks that are preserved rather than tidied: the capital
`If` mid-sentence and the missing full stop at the end. Copy-editing the paragraph is a translation change, not a
move, and doing it silently inside this slice would have hidden it.

After this slice: **1 visible + 11 hidden = 12** prose literals in 9 files (unchanged — the constant was outside both
tables); `compose_*` roster **339 → 340** (338 `<string>`, 2 `<plurals>`).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1482** (3 skipped, +9), R stub up to date.

Not evidenced: no Android build, no device, no rendered dialog. A 41-word paragraph wraps differently in every
language, and nothing here measures it against a narrow dialog or a large font.

## Chunk 10ah — the choice button's line, and the empty wide table

The last literal the wide census could see. `EmailChoiceField` — the compact selector used for protocol,
encryption and the yes/no fields — built its button text itself:

```kotlin
Text("$label: ${options.firstOrNull { it.first == value }?.second ?: "Unknown ($value)"}")
```

Two decisions were in that one line: the **colon** (a language may use a full-width one, space it differently, or
prefer a dash) and the **fallback sentence** "Unknown (…)" for a stored value with no matching option. Both are now
parameters of the field with English defaults, and the four call sites (three in `SharedEmailEditDialog`, two in
`SharedEmailAccountDialog`) pass `strings.choiceLine` and `strings.unknownChoice` from the value they already hold.
`onChange` stays the final parameter, so every call site keeps its trailing lambda.

**The third encryption choice was the other word in the file.** `EMAIL_ENCRYPTION_OPTIONS` held
`"2" to "None (unencrypted)"` — a sentence in a list no census table counts (it is not a call argument, and at two
words it is under the prose table's threshold). IMAP, POP3, SSL and STARTTLS are protocol names and are *not*
translatable, so the constant became `emailEncryptionOptions(noneLabel)` and the sentence is
`noneUnencrypted` in both values. `EMAIL_ENCRYPTION_OPTIONS` is gone; a name that mixes one sentence with four
protocol names is a name that invites the wrong edit.

Three resources: `compose_email_choice_line` (`%1$s: %2$s` — two placeholders, because the value travels too),
`compose_email_unknown_choice` (`Unknown (%1$s)`) and `compose_email_none_unencrypted`. Both mappers map all three.
`compose_email_choice_line` is the second two-placeholder resource in the roster (the first was the setup step
counter in 10ae), which is the shape a translator needs when the *order* of label and value is the thing that
differs.

**The wide census table is now empty.** `test_shared_prose_literals.py`'s `REMAINING` map held
`vault/EmailChoiceField.kt: 1` and now holds nothing, with a comment saying that an entry re-appearing there is a
regression. That does not mean the module is done: the second table (`ARGUMENT_PROSE`) still counts 11 helper-shaped
literals in 8 files, and the KDoc-phrase entry in `SharedVaultComponents` documents the census's own blind spot
rather than a sentence a user reads.

One guard had to loosen a regex instead of tightening it: `test_shared_email_account_strings.py` matched Android
mappings with `\{ [a-z]+ ->` (a one-argument formatter), and `choiceLine` takes two. It now matches the lambda head
loosely. The new `test_email_choice_field.py` (10 tests) checks the field itself: no visible literal, the two
seams present with English defaults, `onChange` still last, the protocol names untouched, both values declaring
three members, both dialogs passing them, and both mappers reading the three names.

After this slice: **0 visible + 11 hidden = 11** prose literals in 8 files; `compose_*` roster **340 → 343**
(341 `<string>`, 2 `<plurals>`).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1492** (3 skipped, +10), R stub up to date.

Not evidenced: no Android build, no device, no rendered dropdown. A full-width colon's spacing against a long
protocol label, and the fallback line for a corrupted stored value, are both unrendered.

## Chunk 10ai — the LinSCP import label, and a constant that was a default all along

Two hidden literals, and they were hidden for two different reasons.

**A Kotlin default that a host could ignore.** `LinScpImportDialog` declared
`secretLabel: String = "Vault password (blank for unencrypted backups)"`. The design was deliberate — the host
knows whether it is asking for a vault password, a backup password or a base64 sessions key, and passes its own
label — but the *fallback* was English in the dialog. It is now `secretLabel: String? = null` with
`LinScpImportStrings.secretLabel` behind it, the same override-with-a-value shape the auto-lock dialog's background
label uses: null means "use the value", nothing else. The iOS host keeps passing
`"Backup password or base64 sessions.key"`, the Android host keeps passing its resolved label, and a host that
passes nothing now gets a translated default instead of an English one.

**A constant that was a value's default.** `LINSCP_PLAIN_WARNING` sat in `LinScpExportDialog.kt` while
`LinScpExportStrings.plainWarning` used it as its default. The census counts literals in the shared module outside
`*Strings.kt`, so the sentence was counted in the wrong file: it is not dialog chrome, it is the value's English.
It moved to `LinScpExportStrings.kt`, next to the member that defaults to it, with a KDoc note saying why it does
not go to `:ui-contract` (nothing outside the shared UI reads it). This is the same judgement as 10y and 10aa, run
the other way: those slices kept a constant in the dialog and recorded the census cost; here the constant had no
reason to be in the dialog at all.

Two guards moved with it: `test_linscp_export_strings.py` read the constant out of the dialog (and asserted it was
there exactly once) and now reads it from the value file; `test_lin_scp_import_strings.py` asserted that
`secretLabel` was *not* in the value, which was the old design recorded as an invariant. It now asserts the
override-with-default shape instead. `test_linscp_support.py` pinned the warning sentence inside the dialog and now
pins `Text(strings.plainWarning)` there and the sentence in its value.

After this slice: **0 visible + 9 hidden = 9** prose literals in 6 files; `compose_*` roster **343 → 344**
(342 `<string>`, 2 `<plurals>`).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1492** (3 skipped, unchanged — three assertions moved, none added), R stub up to date.

Not evidenced: no Android build, no device. The two host-supplied labels and the new default are checked as text;
which one a given platform actually renders is not.

## Chunk 10aj — the settings-export disclosure, and the paragraph Android never translated

`PreferencesExportDialog` took five **defaulted** `String` parameters — `title`, `message`,
`backupPasswordLabel`, `confirmLabel`, `dismissLabel` — with the English in the signature. That is the shape the
prose census cannot see (a default is not a call site), and the census was right about the count but the defect was
worse than "untranslated": the Android host passed a translated title and checkbox label and left the long
`message` paragraph at its default, so **the one platform with translations was the one showing English**. The
paragraph says the file is not encrypted and names what is never included; it is the disclosure, not decoration.

`PreferencesExportStrings` holds the five; the dialog takes `strings: PreferencesExportStrings` and the Android
face is `AndroidPreferencesExportStrings` (four `compose_preferences_export_*` plus `compose_cancel`). The desktop
window and the iOS host pass nothing and render the defaults, exactly as before.

Two judgement calls worth recording:

* **The checkbox label reuses `preferences_export_with_secrets`**, which is already translated in every locale,
  rather than minting a new name. That meant changing the default English from "Include saved backup password
  (plaintext)" to "Include the backup password" — the paragraph above it already says the file is not encrypted, so
  the parenthetical was carrying water for a sentence that is now translated. The census guard in
  `test_unreferenced_strings.py` had already listed that name as dead once the activity stopped using it; reusing
  it is cheaper than deleting a translated sentence and adding an untranslated one.
* **The host view keeps its `strings` parameter for progress.** `PreferencesExportComposeView` now needs two
  values, and naming the new one `exportStrings` rather than renaming the progress one kept
  `test_shared_progress_strings.py`'s count of `private val strings: SharedProgressStrings` at four. Renaming it
  would have been tidier in isolation and would have made an unrelated guard's number meaningless.

The view's own `title`/`message`/`backupPasswordLabel` parameters are gone: it takes the value and the `detail`
line the activity composes (`preferences_export_question` + a blank line + `preferences_export_question_detail`).
That concatenation stays for now — it glues two translated strings with a literal blank line, which is a layout
decision this slice did not want to change silently.

Four guards moved: `test_preferences_export.py` pinned `preferences_export_with_secrets` inside the activity (now
in the mapper), `test_email_dialog_strings.py` counts `strings = strings,` in the host file (the new view would have
made it three), `test_shared_progress_strings.py` counts the progress parameter, and
`test_unreferenced_strings.py` had to stop calling the reused name dead. The new `test_preferences_export_strings.py`
(10 tests) covers parity, the four resources, the reused name, the surviving `allowBackupPassword` decision, and
that neither host without resources names the value.

After this slice: **0 visible + 7 hidden = 7** prose literals in 5 files; `compose_*` roster **344 → 345**
(343 `<string>`, 2 `<plurals>`).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1502** (3 skipped, +10), R stub up to date.

Not evidenced: no Android build, no device, no desktop window. The disclosure paragraph now travels through a
resource; how it wraps beside the two-line question the activity supplies above it is unmeasured.

## Chunk 10ak — the last two "deliberate" census entries turn out not to be deliberate

Two constants had been recorded, twice, as prose kept in a dialog on purpose: `DEFAULT_HARDWARE_COPY_NOTICE` in
`HardwareCopyDialog.kt` and `DEFAULT_STORAGE_LOCATION_GUIDANCE` in `StorageLocationDialog.kt`. Both were described as
"a shared constant the value reuses", and both were counted at 1 and 3 in the hidden table for several slices.

The description was accurate and the conclusion was not. A constant whose only reader is a `*Strings.kt` default **is
a value's English** — that is the definition of the file the census excludes. 10ai had already made the same
observation for `LINSCP_PLAIN_WARNING` and moved it; these two stayed behind only because their entries had been
written down early and read as settled. They moved the same way:

* `DEFAULT_HARDWARE_COPY_NOTICE` → `HardwareCopyStrings.kt`, next to `transportNotice` that defaults to it;
* `DEFAULT_STORAGE_LOCATION_GUIDANCE` → `StorageLocationStrings.kt`, next to `guidance`.

Nothing else changed: same names, same package, same defaults, same rendering (`transportNotice ?: strings.transportNotice`
and `guidance ?: strings.guidance`). No resource was added — these two already map to translated names on Android.

Three guards needed retargeting, all of them for the same reason (they pinned the sentence where it used to live):
`test_hardware_copy_strings.py` (asserted the paragraph in the dialog, now asserts it once in the value and not at
all in the dialog), `test_storage_location_strings.py` (asserted three prose hits in the dialog, now zero, plus a
`field_names()` helper that crashed on a `val` with no annotated type) and `test_compose_ui_module.py` (pinned
"Cancellation cannot undo" and "data subfolder is appended automatically" in the dialogs).

After this slice: **0 visible + 3 hidden = 3** prose literals in 3 files — one title default and two KDoc phrases;
`compose_*` roster **345** (343 `<string>`, 2 `<plurals>`, unchanged).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1502** (3 skipped, unchanged), R stub up to date.

Not evidenced: no Android build, no device, no desktop window. The paragraphs render exactly as before; only their
home moved.

## Chunk 10al — the last real hidden literal, and the end of the census

`EntryCopyDialog` declared `title: String = "Choose what to copy"` and `cancelLabel: String = "Cancel"`. Both were
overrides in practice: Android and iOS pass the title and the dismiss verb from the same payload that supplies the
rows, so the defaults were unreachable from a translated host — and invisible to the census, which counts call sites
and body literals, not default arguments.

`EntryCopyStrings` holds both and the parameters are now nullable (`title ?: strings.title`), the same
override-with-a-value shape as `LinScpImportStrings.secretLabel` and `AutoLockStrings.durationLabel`. No Android
mapper: the Android host resolves both from its payload, so a resource for the dialog's fallback wording would have
had no reader. The desktop window, which passes neither, renders exactly what it rendered before.

**With that the census is empty of user-visible prose.** Two entries remain in `ARGUMENT_PROSE` —
`HideableDialog.kt` and `SharedVaultComponents.kt` — and both are KDoc phrases the expression quotes while explaining
something ("a *don't show again* toggle", "time left in this step"). They stay recorded rather than reworded: making
the number smaller by editing documentation would hide the census's blind spot instead of documenting it. Every
remaining English sentence a user can read in the shared module now arrives through a value.

New guard `test_entry_copy_strings.py` (6 tests): the value carries both words, the dialog keeps no signature
wording, both fallbacks point at the value, no visible literal survives, Android and iOS still supply their payload
wording, and the desktop deliberately takes the default.

After this slice: **0 visible + 2 hidden = 2** prose literals in 2 files (both KDoc phrases); `compose_*` roster
**345** (343 `<string>`, 2 `<plurals>`, unchanged — this slice needed no resource).

Evidence: `compile-ui` 411, `compile-desktop` 487 (485 pass, 2 skipped), `run.sh` "All sandbox checks passed.",
Python **1509** (3 skipped, +7), R stub up to date.

Not evidenced: no Android build, no device, no desktop window. And the census's own limits are unchanged: it counts
literals, not sentences, and it cannot see a default argument, which is why four of this run's slices came from
constants and defaults rather than from the tables.

## The native Android main screen is deleted, not hidden

`MainActivity` mounted `VaultComposeView` into `R.id.cardList` and then hid everything around it: the app bar
(progress bar plus the `entry_categories` TabLayout), the tag `DrawerLayout`, `emptyListView`, the speed dial and
the FAB, with the comment "retained only as compatibility engines". That shell was still driven — `getTabAt(...)
.select()` in six places, 15 `speedDial` references, a drawer click listener and an options menu — and two device
tests asserted on views the user never saw.

This slice deletes it. `activity_main.xml` is one `FrameLayout` (`@+id/cardList`) holding the Compose host;
`component_tags.xml`, `menu_main.xml` and `menu_fab.xml` are gone; `MainActivity` drops from 3525 to 2947 lines
and loses its toolbar, menu, tabs, drawer, speed dial, progress bar, empty-list view and the accessibility
juggling that went with them. Category selection is model state now (`AndroidVaultController.currentCategory()`
feeds saved state, `setCategory` receives the shared bar's choice), search and tag filtering already ran through
the shared frame, and every add/import/export action the menu and speed dial carried is a `VaultActions`
callback on that frame — the QR paths survive both as intent actions and through the URI-import dialog.

`AddEntryMenuDeviceTest` is deleted: it opened the retired native editor from the hidden speed dial, so it was
asserting on a dialog production never shows. Its size and validation limits are pinned by
`PortableInputBounds`, `PortablePresentationTest` and `core`'s `SecureNoteTest`.
`MainActivityAccessibilityDeviceTest` is rewritten: the frame holds exactly one accessible `VaultComposeView`,
the content view holds exactly the frame, and the screen fills it. `VaultToolsComposeView` — the Android tools
dialog the options menu opened — is deleted with it; `SharedVaultToolsBar`/`SharedVaultToolsDialog` are the one
tool surface.

Guards were rewritten rather than dropped, and each now describes the shared surface: `test_add_entry_menu.py`
(the frame, the `VaultTool` catalogue, the callback set and its session guard, the shared entry form, and "no
device test drives a retired add menu"), `test_kotlin_tag_drawer_click.py` (the chip path parity for #994),
`test_issue39_regression_coverage.py` (the shared bars' accessibility labels), the dark-forest contrast checks
(the shared top bar paints `ForestPalette.appBar`), Thunderbird and desktop tab-order coverage (the mapper is
the one place the tab order is stated), and the reachability check, which now pins the *one* frame and records
the three hardware-unlock callbacks as known Android gaps.

Two gaps the slice exposed, both pre-existing and now pinned: Android has no hardware-unlock enrollment,
removal or copy path at all, so the shared tools bar cannot offer those rows there; and the Android frame no
longer formats the "timestamp backup filenames: on/off" label the deleted tools dialog supplied, because the
shared bar shows `compose_backup_timestamp`. Both belong to the catalogue work in
[the layout audit](layout-consistency-audit-2026-11-20.md).

Newly dormant names are classified: nine translated ones in `DORMANT` (the toolbar menu, drawer, empty-list and
speed-dial labels) and six that never had a translation in `DEAD`.

Evidence: Python **1566** (3 skipped, 360 subtests; unchanged count, guards rewritten in place), R stub
regenerated, `Checks.kt` mirror updated (no `SpeedDialView`, no `speedDialScroll` lookup, the layout-callback
check that reflected `prepareExpandedSpeedDial` removed).

Not evidenced: no Kotlin compiler or Android SDK was available in the environment that made this change, so
`MainActivity` and the rewritten device test were verified by source review and the Python guards only; no
device, no desktop window, and `scripts/kotlin-sandbox/run.sh` was not run.

## One inventory for the settings and backups rows

The three builds each grew their own settings and backups rows: Android in `SettingsActivity` (30 rows in
four inline groups) and `BackupActivity`, iOS through `VaultSettingsSurfaces.settings()`/`backups()`, Android
and desktop through the `VaultTool` enum. They drifted — the same concept under two names, a row on one build
only, a row a host renders but cannot answer.

`VaultSurfaceCatalogue` (`ui-contract/.../ui/portable/VaultSurfaceCatalogue.kt`) is now the single list: every
row once, in display order, on one of three pages (`SETTINGS`, `BACKUPS`, `TOOLS`) and in one section, with the
builds that show it. It is an inventory, not a renderer — no platform text, no platform handle — so each host
still supplies its own words, state and dispatch. Keys are deliberately *not* renamed into one vocabulary:
where a host already answers `backup` and another answers `EXPORT_ENCRYPTED`, both keys are recorded, because
the difference is what the inventory exists to make visible. `MOBILE`/`JVM` are shorthand for the common host
sets; a row that only one build shows states that build.

The Android settings page and the Android backups page now take their section order, their row order and their
grouping from the inventory and only attach content to a key; a key the host has nothing for is dropped, so a
conditional row (`autoLock` without a password) disappears without leaving a gap.

`scripts/tests/test_vault_surface_catalogue.py` (9 checks) compares each host's own list to the inventory:
the iOS settings and backups pages, the Android settings page and its dispatch, the Android backups page and
its dispatch, and the `VaultTool` enum. Each must match exactly; the tools comparison also records the three
hardware rows as desktop-only, which is the Android gap the reachability check already pins. These checks read
text — they do not run Android, iOS or desktop.

Not evidenced: the same limitation as the previous slice — no Kotlin compiler or Android SDK in this
environment, so the two edited activities and the new `ui-contract` file were verified by source review and the
Python guards only. `VaultSurfaceCatalogue.kt` is added to the `scripts/kotlin-sandbox/run.sh` source list (it
depends on nothing but the standard library); the sandbox itself was not run.

## The desktop window gets a real settings page

Desktop had no settings page: `SETTINGS` sat in the tools bar with a null callback, so the row was hidden and
the window's settings were a 27-row bar of operations. It now asks its presenter for `openSettings`, and while
that page is open it draws the shared body — `SharedVaultToolsScreen` — instead of the vault screen, with the
shared `SharedPageNavigation` Back above it. Android and iOS are unchanged: a host that reaches the body some
other way leaves `onBack` null and gets no Back control.

The page's rows are not written anywhere: `VaultSecondaryPage.SETTINGS` names five `VaultSurfaceCatalogue`
sections (security, vault, hardware, backup policy, preferences) and the page asks the inventory for their rows
in order, drops any key `VaultTool.available` does not offer this host, and takes its labels from the
`VaultTool` labels the bar already used. That is why the page shows the ten desktop rows the bar drew before —
storage location, change password, card layout, search fields, auto-lock, backup timestamp, preferences
export/import, and the hardware-key rows — and nothing it cannot dispatch.

Its words are defaults on `VaultSettingsStrings` (`title`, the new `description`, the section headings, the new
`backupPolicySection`), which is the existing home for settings wording, so the JVM adapter still holds no
user-visible English — the prose census in `test_host_prose_literals.py` caught the first draft that did, and it
is unchanged at an empty allowlist.

Evidence: Python **1576** (3 skipped, 360 subtests), including a new check that the host opens the page from the
tools bar, renders `VaultSecondaryScreen` with Back, and that the page file reads its rows from
`VaultSurfaceCatalogue.rows(SurfacePage.TOOLS, SurfaceHost.DESKTOP)` rather than listing `PortableToolItem`s.

## The backups page, and the row that opens it

The second page needed an entry point, and the honest one was a row in the shared tool catalogue rather than a
private corner of the desktop page: `VaultTool.BACKUPS`, first in the backups group, labelled from
`VaultStrings.backupsPage` (`Backups`, which Android maps to the `backup_activity_title` resource it already
ships).

Then each host answers that one row with the page it actually has:

* desktop opens `VaultSecondaryPage.BACKUPS` — the same shared body and the same Back, drawing the inventory's
  backup, transfer and import/export sections, i.e. automatic backup, encrypted export and restore, the password
  and archive exports, and the five importers;
* Android opens `BackupActivity`, which was already a real page with a real Back but was reachable only from a
  tool shortcut that pre-selected a picker — the row now lands on its overview.

Because a page would otherwise offer a way into itself, the inventory now says which rows *navigate* rather than
act (`VaultSurfaceCatalogue.NAVIGATION` = `SETTINGS`, `ABOUT`, `BACKUPS`), and no page body draws them.

Evidence: Python **1576** (3 skipped, 360 subtests) plus the JVM `VaultToolsTest`, which enumerates every tool
in order and now expects 28 and the new first call. Guards added: the navigation rows must be in the inventory,
the desktop page must filter them, both pages must open from their own row, and Android's row must launch
`BackupActivity` from its overview.

Not evidenced: no Kotlin compiler or JVM here, so `VaultToolsTest` was updated by reading it rather than by
running it. `ComposeMain`, `VaultSecondaryScreen` and the two activities were checked by source review and the
Python guards; `scripts/kotlin-sandbox/run.sh` was not run.

Not evidenced: as before, no Kotlin compiler or Android SDK, so `ComposeMain`, the presenter signature change
and the two new/edited shared files were verified by source review and the Python guards. The edited files are
listed in `scripts/kotlin-sandbox/run.sh`; the sandbox was not run.

## The last two AppCompat dialogs are deleted

The audit's second slice was the dead dialogs, held back until the catalogue landed. Two of the three were
dead; the third was not, which is worth recording because the audit note that named all three was wrong:

* `Dialogs/PasswordEntryDialog.kt` — read by nothing in `app/src/main`. An encrypted backup password now
  arrives through `EncryptedExportComposeView` / `EncryptedRestorePasswordComposeView`, so the AppCompat prompt
  and its `dialog_password_entry.xml` layout are gone with it. Its behaviour contract survives: the sandbox
  check that pinned "restoring stays open to a short legacy password, exporting needs the minimum and a
  matching confirmation" is dropped with the class, but the rule itself is alive in the shared dialogs — the
  export dialog still requires a non-empty, exactly repeated password, and the restore prompt still accepts
  any password a historical backup might have been created with.
* `Dialogs/HideableDialog.kt` — read by nothing either; the Compose `ui-foundation` `HideableDialog` is the one
  desktop and iOS draw. Its `dialog_dont_show_again.xml` layout went with it.
* `Dialogs/TagsDialog.kt` — **not** dead: `Dialogs/ManualEntryDialog.kt` still calls it on Android. It stays.

Deleted with them: the AppCompat dialog's four sandbox checks (178 lines of `Checks.kt`), its two run.sh source
entries, its layout, the "don't show again" layout, and three string names that no longer had a reader
(`dialog_title_enter_password`, `dialog_label_enter_password`, `dialog_label_confirm_password`, 31 files).

Guards were rewritten to the shared surface rather than dropped: `test_android_window_modernization` and
`test_carryover_issue_fixes` now assert the AppCompat prompt is gone and that the shared Compose prompts are
what the insets/IME contracts belong to; `test_secret_state_guards` asserts the shared export dialog clears both
fields on dismissal; `test_device_test_surface` and `test_secret_state_guards` lost the two layout entries that
no longer exist; the R stub was regenerated.

Evidence: Python **1577** (3 skipped, 358 subtests — two lower because two layout subtests went with the
layouts). Not evidenced: no Kotlin compiler, so the rewritten device-test method was checked by source review;
`scripts/kotlin-sandbox/run.sh` was not run.

## The page frame has one owner, and About was already one composable

Two audit items turned out to be mostly done, which is worth saying plainly rather than re-doing them:

* **About (F5).** All three builds already render the same `AboutContent`; only the shell around it differs —
  desktop and iOS open it through `AboutDialog`, Android mounts it in `AboutScreenComposeView`. Nothing to
  rewrite, so what landed is the guard that says so.
* **One vault page (F8).** Android reaches the vault through `VaultComposeView` → `VaultScreenHost` → the same
  `VaultScreen` desktop calls, with the same `VaultAppearance`. There is no second page composition left to
  collapse.

What did need doing was the frame. Android's two page hosts drew `SharedPageNavigation` themselves around the
body while the body now knows how to draw its own Back, so the frame had two owners and only one of them was
shared with desktop. The hosts now pass `onBack` and their navigation words into `SharedVaultToolsScreen` /
`SharedBackupScreen`, and the body owns the frame everywhere — the same Back control, in the host's language,
on the same body, whether the page is drawn in a desktop window or an Android activity.

`test_page_frame_strings.py` was rewritten for that: it used to require `strings = navigation` twice in the
Android hosts, and now requires the hosts to hand their words to the body and never to draw the frame
themselves. A new reachability check pins the About and page-frame claims above.

Evidence: Python **1577** (3 skipped, 358 subtests), plus the sandbox source list unchanged for this slice.

What is still *not* shared is the shell, not the page: Android opens Settings, Backups, About and the hardware
key screen as separate activities that each mount a shared Compose view, where desktop swaps the body into its
window. Making those pages part of `MainActivity`'s one frame is a different, much larger change — it means
moving thirty settings handlers and the backup flows into the activity and deleting four activities — and it is
the one item from the audit that this branch leaves open on purpose rather than half-done.

Not evidenced: no Kotlin compiler or Android SDK here; the edited Compose hosts and the rewritten Python guards
were verified by source review. `scripts/kotlin-sandbox/run.sh` was not run.

## Settings and backups are now the same page on all three builds

The last slice left the page shared and the *navigation* not. This one closes the navigation half.

The iPhone was the odd build: it opened the settings and backups sections as a **sheet**
(`SharedVaultToolsDialog`), converting the surface's `PortableSection`/`PortableRow` into the page's
`PortableToolGroup`/`PortableToolItem` by hand and spelling the page's description with a Kotlin literal of
its own. It now draws `SharedVaultToolsScreen` — the composable Android and the desktop already drew —
in its composition, with the shared Back row.

One detail came out of composing the page over the vault instead of mounting it as an activity's whole
content: `SharedPageNavigation` now paints `ForestPalette.backgroundDeep` itself. Its body already did, but the
Back row above it did not, which was invisible while the page filled a window and not invisible once it covers
the vault.

That needed one thing a sheet could not express. On Android the settings activity is still there when About
opens over it, so dismissing About returns to settings; a single-surface sheet could only close to the
vault. `PortableVaultPresentation` now keeps two slots:

* `page` — a surface whose key is in `PAGE_SURFACE_KEYS` (`settings`, `backups`), which also clears any
  dialog above it;
* `dialog` — everything else, which leaves the page in place.

A null surface with a dialog open closes the dialog and leaves the page; a null surface with no dialog open
closes the page, which is the page's Back row. Each slot carries its own epoch, so an action that arrives
after the surface it belonged to was replaced is refused instead of applied to its replacement, and a refusal
is written into the slot that asked for it (`SurfaceSlot`).

The rest of the host's copy went with it:

* `PortableSurfaceState.asToolGroups()` in `ui-foundation` — the conversion the iPhone was writing itself;
* `sharedToolsDescription(key)` — the page's opening sentence from `VaultSettingsStrings`, so no build holds
  its own copy (Android still passes its Android-specific wording through the same `description` parameter,
  because its page carries extra rows).

On Android the two page views were one class twice: same fields, same notice revision, same row guard,
differing only in which shared composable they called and whether they had a `warning` slot. They are now one
`VaultPageComposeView` that both activities mount. The activities themselves stay — folding them into
`MainActivity` is the container change this branch still leaves open, and it is a much larger job than the
page. `SharedBackupScreen` was an alias of `SharedVaultToolsScreen` with no callers left once the backup view
called the page directly, so it is gone; the file that holds the page is `SharedVaultToolsScreen.kt`.

New guard: `scripts/tests/test_shared_page_navigation.py` (five tests) — the iPhone draws the page and not the
sheet for those keys, both activities mount the one view, the two slots and their epoch guards exist, the
"dialog closes back onto the page" rule is still in `updateSurface`, and the host neither converts the rows
nor spells the description. Existing guards were repointed rather than deleted: `test_compose_settings_boundary`,
`test_shared_ui_feedback`, `test_page_frame_strings`, `test_ui_feature_reachability`,
`test_native_compose_foundation`, `test_shared_ui_renderer`, and the device test and sandbox checks that
constructed the two old views.

Evidence: Python **1699** (3 skipped, 413 subtests — three up with the new guard file, and the skipped three are
the kotlinc-dependent checks in this container). `scripts/kotlin-sandbox/run.sh` — *All sandbox checks passed* —
which also compiles the Android host views and `Checks.kt` against the stubs, so the constructor order, the
`render` default and the `clear()` rename were caught there rather than in review.

Not evidenced: no iOS build, no Apple toolchain, no Android SDK. The iPhone composition compiles only under
`kotlin-native` on CI, and that job is the oracle for it, exactly as it was for the theme import in the entry
above.

## The shared pages were in three orders

F3 kept both vocabularies on purpose — each host answers its own keys — but nobody had compared the
order and the grouping the two vocabularies produced. The desktop's settings page disagreed with the
shared one in *every* section: password-change before auto-lock, storage first instead of last — and
hardware running enroll→remove→copy→oath against everyone's oath→copy→enroll→remove — while its
backups page drew three sections against the other builds' four, with the email clients and the
LinSCP links under one "import and export" heading no other build has.

Two of those were the inventory's fault, not the host's: `VaultSurfaceCatalogue` filed the iPhone's
`fairEmail*`, `thunderbird*` and `linScp*` rows under `IMPORT_EXPORT` while the page it describes drew
"Email clients" and "OfflineOTP links". The inventory is the statement the hosts are held to, so it was
describing a page nobody drew.

Landed: `EMAIL_CLIENTS`/`LINKS` are inventory sections; the tools rows are ordered and grouped like the
shared pages; `VaultSurfaceCatalogue.FEATURES` names each tool key's shared counterpart; and the two
desktop page bodies draw the shared sections in the shared order. No host code changed — the desktop's
page is data-driven, so ordering the inventory ordered the page — and no feature moved off a build: the
backup-timestamp toggle changed page (settings → backups), which is the page every other build shows it
on.

`SameOrderOnEveryBuildTest` pins it: each pair names two rows, each desktop row keeps its shared
counterpart's heading, the desktop sequence is a subsequence of the shared one, and each desktop body
draws exactly the shared sections it has rows for. Reverting one ordering line fails it, which was
checked rather than assumed.

Evidence: Python **1703** (3 skipped, 413 subtests — four up with the new guard class) and the Kotlin
sandbox green, which compiles the contract, `:ui` and the Android activities together. Not evidenced:
no desktop window and no device, so the pages were read, not seen; the contract's own
`VaultPageBodyTest` (which runs in CI) is the check on the same invariants.

Still different on the desktop page, and deliberately: no biometric row (no biometrics), and no
`hideIssuer`, `info` or `about` row — those are not separately dispatchable there (`hideIssuer` lives in
its card-layout dialog, About is reached from the tools list). Turning them into rows is feature work.

## The `Kotlin Native iOS validation` lane is deleted (2026-11-20)

`.github/workflows/kotlin-native-ios-validation.yml` ran on every pull request whose diff touched
`shared-domain`, `ui-contract`, `ui-foundation`, `ui-model`, the Gradle files or its own path —
usually onto a macOS-26 runner that never started (zero-step cancellations after ~15 minutes of
queue), and on the runs that did run it reported green while every iOS build kept failing. Its JVM
half was already paid for elsewhere and its native half said nothing about the app. It consumed the
same constrained runner allocation `ios.yml` waits on. Deleted along with it: the workflow and its
guard file, the failure-only simulator unified-log summarizer `scripts/ios/summarize-coordination-log.py`
and its guard file. Kept: `scripts/report-build-annotations.sh` and its guard file, rewired to assert
the Android debug job's wiring (the only remaining caller of the script — annotations survive the
artifact-EOF problem the Checks tab otherwise hides).

Coverage that moved rather than disappeared: `:shared-domain:desktopTest`, the one task no other
workflow ran, now runs in `compose-desktop-validation.yml` next to the other three `desktopTest`
tasks (dispatch-only; ubuntu-24.04, windows-2022 and macos-15 — the macOS leg still spends a
macos-15 runner, but no pull request waits on it). The
XCFramework Release link and `:shared-domain:iosSimulatorArm64Test` were duplicated by `ios.yml` and
remain there. The three `compileIosMainKotlinMetadata` tasks the deleted lane carried "for CodeQL's
sake" were not carried over: CodeQL's Swift leg has been cancelled with zero steps on every master
run, and the lane's own log annotation channel did not change that. `ios.yml` remains the only
pull-request-gating Apple-runner consumer besides CodeQL — and it still waits on the same scarce
allocation, so the iOS
build's confirmation remains an open, user-controlled question, not a green checkmark this document
can claim.

Not evidenced: any Gradle or Apple execution — the sandbox cannot run them. Verification is the
Python guard suite (**1974 tests** — OK standalone; the drop from 1982 is the two deleted guard
files and one removed budget-pin test method; **1975** on a tree that also carries the MainActivity
host split) and source review of the workflow edits. The first confirmation of `:shared-domain:desktopTest`
on the dispatched lane is the next run of `compose-desktop-validation.yml`.


### GUI corrective implementation following the full ownership audit

- One common `SharedVaultScreenContent` now chooses vault widgets, header/empty/list/card
  assembly for both JVM and portable adapters. The retired JVM composable wrappers are gone.
  Portable progress uses unfiltered tab counts, with an executable filtered-empty regression.
- iOS app scanner chrome and metrics moved to common `SharedScannerControls`. Swift embeds
  the host in the safe area using its common extent; native layout/hit testing is unverified.
  Android decorated ZXing capture UI remains migration debt.
- Required framework preparation now stages iOS Compose resource payloads deterministically
  from the canonical common tree; read-only freshness and repair/removal fixture tests added.
- Deleted the unused native `ThumbnailSelectionAdapter`; replaced obsolete API-preservation
  checks with the live common picker's locale-independent search/order checks.
- Verification: **1996 Python tests passed, no skips**; sandbox, 47 contract checks and
  466 artwork renders passed; 24 Android instrumentation files stub-compile. No real
  Gradle/Compose, Xcode, packaged launch or device execution is implied.
- The [audit disposition table](gui-audit.md#corrective-implementation-status) remains
  authoritative: surface routing, Toast delivery, Android camera and theme/helper cleanup
  are not completed by this slice.


### GUI feedback and retired-artwork closure

All 22 native Toast call sites are removed from scoped production sources. Controller/copy
results now use common notices; hardware copies use the shared status slot. Backup callbacks
capture their original generation/key identity, use an accepted foreground frame or generic
OS notification fallback, and stay silent on cancellation. Paused backup-result handoffs remain
pending rather than being consumed invisibly. The unused Toast-owning QR image API is deleted.

Fatal authentication failures now mount common acknowledgement UI after authority revocation.
The password host closes/clears its common input and revokes pending quick-unlock attempts;
terminal state rejects late submissions and saves only its allowlisted message identifier.
MainActivity removes the task on OK/Back rather than immediately after a transient Toast.
Native lifecycle/notification-permission behavior still needs device verification.

The retired `LetterBitmap`, its private palette XML and scale are removed. The sole native
artwork consumer loads named marks without entry identity and returns null for common fallback.
Live common letter tiles now preserve supplementary UTF-16 scalars (including CJK/Deseret),
handle malformed input safely and retain stable color hashing. Legacy helper/API tests were
replaced with checks on those live paths, not silently dropped.

Python verification: **2001 tests passed, no skips**. Sandbox/47 contracts/466 artwork renders
passed. See the audit disposition table for remaining routing, Android scanner and theme work.


### Portable surface dispatcher extraction (partial G2)

Moved the former iOS-only `RenderSharedSurface` and action contract to commonMain
`SharedPortableSurface.kt`. Platform name, library notices and capability-specific
wording are explicit inputs (`PortableSurfaceRendererStrings`); iOS retains
page/dialog slots, epochs, frame invalidation and guarded action callbacks. Renderer
wording tests follow the common owner; host-boundary tests remain on the bridge.
New ownership guards prevent moving selection back into the Apple bridge.

Verification: full Python suite 2004 tests, no failures/errors/skips; pinned Kotlin
sandbox all checks, 47 contracts and 466 artwork renders passed. This is not real
Compose/Gradle/Xcode execution. The earlier 24-source instrumentation stub compile
preceded this extraction and was not rerun for it. Inventory now contains 639
production sources and 761 resource/build inputs. Android/JVM dispatch adoption,
Android scanner chrome, native widget-theme cleanup and platform runtime gates
remain open; moving this switch alone does not complete G2 or the full issue.


### Android scanner, native style cleanup and settings-family dispatch

Replaced decorated `CaptureActivity` with raw QR-only `BarcodeView`. Android owns
camera/permission/lifecycle effects and the result Intent; common `SharedScannerSurface`
owns failure/preview selection and calls the same `SharedScannerControls` as Apple.
The cancel button has a common opaque surface for contrast. Activity epochs reject
pre-pause callbacks after resume, terminal capture returns once, and permission/camera
failures never return decoded data or exception details. Secure-window policy remains
unconditional. No payload/preview is saved in instance state.

Removed the native application widget/text/shape/dialog catalogue (36 -> 12 theme
names), unused custom attrs, popup/dialog drawables and generated native typography/
radius dimensions, plus unused direct native Material/CardView dependencies. Remaining names are window/system-prompt/manifest compatibility
hooks, with one native Inter family binding. AppCompat remains the explicit Activity/
AndroidX biometric host dependency; a real Android linker/runtime gate is still required.

About pages/dialogs, appearance, auto-lock and storage dialogs now use typed common `SettingsSurface`
requests and `SettingsSurfaceContent` dispatch from portable, desktop and applicable
Android adapters. Timeout options and optional-background-checkbox callback assembly
have one common owner. Android About page/notice-frame assembly is also common (`AboutPage`); the native host only publishes feedback state and callbacks. Translations, request/lifetime guards and URL trust are retained.
Other feature families still have separate dispatch: G2 and the full issue remain open.

Validation: 2014 Python tests passed, no skips; Kotlin sandbox/47 contracts/466 artwork
renders passed; shared UI boundary gate passed 411 frame-layer tests and 3 real headless
AWT scheduler tests, and stub-type-checked common/Apple/desktop/Android presentation.
All 24 instrumentation sources compile against stubs. Device tests were migrated from
fabricated native dialogs and stale native Google-import casts to the live shared hosts,
including delayed confirmation after lock. Native device/emulator/Gradle/Xcode/package
execution is not claimed. Inventory: 642 sources, 757 resource/build inputs, 193
syntactically recognized composable declarations (not a distinct-screen count).


### Common entry editor routing (partial G2)

Moved JVM `ManualEntryDialog`'s manual/password/email mode selection and picker
assembly into common `SharedEntryEditorDialog`. The engine adapter now supplies only
portable initial state, artwork catalog data and guarded callbacks. The common
`EntryCreationNavigation` holds only mode/epoch/capability state: editing forces the
manual form, unsupported creation modes fall back to manual, and a callback from a
removed form cannot switch a newer editor. Switching still clears secret state in
the existing leaf form before invoking the callback. No drafts or secrets are saved
or moved into navigation. Email/password direct and routed forms reuse extracted
lossless conversion helpers instead of maintaining two conversion implementations.

Python guard suite: 2018 tests passed without skips. The source inventory now has
643 production files, 194 syntactically recognized composables and 757 resource/build
inputs. Executable Kotlin fixtures cover all initial-mode/editing/capability
combinations, stale switch rejection and every converted email/password field.
Native Compose lifecycle/disposal is not proven by sandbox stubs. Full G2 remains
open: Apple portable entry-family adoption and the other native feature-family
state/dispatch paths are not silently treated as complete.

Verification of this entry-editor slice: pinned Kotlin sandbox and the refreshed
conversion/bounds fixtures passed; all 47 contracts and 466 artwork renders passed.
Shared UI boundary checks passed all 411 frame-layer tests and 3 headless AWT
scheduler tests and stub-type-checked common, Apple, desktop and Android sources.
All 24 instrumentation sources stub-compile after the extraction. Native/package
verification remains unavailable; no commit or push was made.


### Typed entry-renderer adoption by portable/Apple routes

Added common `EntryEditorSurface` requests and `EntryEditorSurfaceContent`. It is the
sole caller of the manual, password/archive and simple-email leaf forms. Both JVM
creation/direct-edit adapters and portable/Apple create/edit routes now construct the
same typed values, preserving request keys, busy/error state, guarded callbacks and
the existing portable submit field protocol. The common dispatcher owns editing/busy
switch policy and embedded artwork-picker assembly. No callbacks are offered for
creation switching while editing or busy; no picker is invented for an empty catalogue.

Intentional presentation convergence: the portable path now uses the same embedded
artwork picker as the JVM forms instead of opening a separate fallback picker modal.
Picker words still come from the supplied picker value; simple-email creation retains
its email value's automatic-artwork caption. Drafts remain in existing common leaf
forms and are cleared there before callbacks. Typed presentation classes do not
generate credential-bearing diagnostic strings or persist state.

Fixed a remaining portable email title heuristic: creation switches are now based on
`VaultOperationSurfaces.editingKey`, not a comparison with English “Edit email account”.
Checks include identical translated create/edit titles, all editing/busy/catalogue
combinations, caption handoff and redacted diagnostics. Imported-email composite,
connection/password and other feature-family orchestration are still open G2 work.

Verification: 2020 Python tests passed, no skips. Pinned Kotlin sandbox, 47 contract
checks and all 466 artwork renders passed. All 24 instrumentation sources stub-compile.
Inventory: 644 production sources, 196 syntactically recognized composables and 757
resource/build inputs. Stub checks are not native Compose/AAPT/Xcode/package evidence.

The shared UI boundary gate also passed: 411 frame-layer tests, desktop and Android
adapter stub compilation, the Apple host seam, and all 3 real headless AWT scheduler
tests. The desktop engine prerequisite completed successfully. These results do not
certify a native Compose window, Android resource linking or packaged execution.


### Imported-email account/settings/credential renderer convergence

Portable/Apple and JVM imported-email adapters now construct common `EmailEditorSurface`
requests. `EmailEditorSurfaceContent` is the sole caller of the three imported-email
leaf forms and owns embedded account artwork assembly. Connections and Credentials
scrub initial passwords while preserving identity slots. The JVM credential adapter
no longer owns duplicate draft state or visual-transformation policy; those stay in
the common credential leaf. Account fields retain every imported JSON field kind and
identity, rather than rebuilding a reduced account. The obsolete JVM picker-content
wrapper was deleted after the reachability guard correctly reported it uncalled.

Executable checks prove typed account round trips, ordered multiple identities,
primary/removal/addition state, secret-free connection initialization, credential slot
counts, newly entered secret submission and redacted request diagnostics. Three new
ownership checks enforce shared dispatch across portable and JVM routes, prohibit
host leaf calls/state, and pin common secret/artwork policy.

Verification: 2023 Python tests passed without skips; pinned Kotlin sandbox plus
47 contracts and 466 artwork checks passed. UI boundary: 411 frame tests, 3 real
headless AWT tests and common/Apple/JVM/desktop/Android stub compilation passed.
All 24 instrumentation sources stub-compile. Inventory: 645 sources, 196 syntactically
recognized composables, 757 resource/build inputs. Full G2 feature orchestration and
G8 native/package/device evidence remain open. No commit or push was made.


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
