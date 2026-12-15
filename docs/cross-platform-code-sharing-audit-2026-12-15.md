# Cross-platform code-sharing audit — 2026-12-15

## Outcome

The source audit and the safe, bounded implementation chunks are complete. The main verified
opportunity was policy duplication at the `shared-domain` / JVM / Compose boundaries: portable input
bounds, secure-note validation, and a small part of manual-entry policy. Those rules now have a
shared owner, with platform adapters retaining their API shapes and user-facing errors.

This is a source and sandbox-test result, **not** a native build or device certification. No Swift
compiler was available in this environment; Gradle/Kotlin-Native, Android runtime, iOS simulator,
packaging, and device checks were not run.

## Audit method and scope

Inspected the current shared domain, portable UI contract, core/JVM entry and import paths, desktop
manual-entry adapters, and the iOS Swift package/app bridges. Traced the uses of repeated input
limits and note rules, compared manual-entry policy against the portable draft codec, and checked
existing shared owners before proposing new copies. Also ran the repository's shared-boundary and
build-input guards.

The audit deliberately separates **portable decisions and data rules** from host operations. The
shared domain already owns substantial behavior—entry validation and typed projections, OTP timing
and generation, URI/import codecs, SSH material framing, session authority, image bounds, and many
portable workflows. Re-implementing those in platform code would increase drift rather than simplify
the project.

## Implementation chunks

### 1. One owner for portable input bounds — complete

Added `shared-domain/.../PortableInputLimits.kt` as the canonical source for URI length, entry count,
JSON depth, document bytes, metadata text, short text, vault-password floor, PIN/secret/note bounds,
and maximum OTP period. Existing public constants remain as aliases where callers need them:

- `core`'s `InputPolicy`, `BoundedInputReader`, and `Constants.AUTH_MIN_PASSWORD_LENGTH`;
- shared document, OTP, restore, vault, and OATH policies;
- `ui-contract`'s `PortableInputBounds` for limits its forms consume.

`EntryRecord`'s previous extra `86400` period check and default `2048`-byte secret bound now use the
same policy too. The iOS hardware OATH reader delegates its whole-second period validation to
`OathOperationPolicy`, including the same upper bound, instead of retaining a Swift `86400` literal.
The Swift package remains a language boundary, but its mirrored input values are checked against this
canonical Kotlin file rather than being an undocumented second authority. Its vault-password cap
aliases its text cap, and Swift text/password length checks now use UTF-16 units to match Kotlin's
`String.length` contract.

### 2. One strict note-text policy — complete

Added `shared-domain/.../NoteTextPolicy.kt`. It validates non-empty notes as well-formed Unicode,
counts Unicode scalar values (1–200, not UTF-16 units or graphemes), and rejects malformed UTF-8 rather
than accepting replacement characters. The shared draft writer and `EntryRecord` reader use it; the
JVM `InputPolicy.note` / `noteFromBytes` methods are compatibility adapters to the same implementation.

The note boundary tests cover scalar counting, unpaired surrogates, malformed UTF-8, and the full
portable document reader. Existing fixtures that used OTP seed bytes for a NOTE discriminant were
replaced with valid note payloads now that the shared reader enforces note semantics.

### 3. Share credential-free manual-entry decisions — complete

The JVM `EntryDraft` adapter now obtains its offerable kinds from the portable draft codec and uses the
shared parser for integer fields and HOTP counters. The portable codec uses those same numeric helpers.
The adapters still translate parse failures to their existing local error messages and keep their own
model types. Note drafts use the strict shared note policy and preserve the established `INVALID_SECRET`
result for invalid note material.

This chunk does **not** move credential material through serialized JSON. The JVM adapter retains its
native `Entry` construction path.

### 4. Keep language-boundary parity checks honest — complete

Updated source guards to read the canonical shared policy and assert that Kotlin adapters delegate to
it. Swift `InputPolicy.validateText` and the vault-store password check now count UTF-16 units; an
XCTest boundary case was added for a supplementary Unicode scalar. Updated the input-bound and manual
entry source guards to assert delegation rather than pinning the old duplicated literals.

The JVM SSH draft assertion now matches the credential codec's documented verbatim-key contract; no
production normalization was added. The JVM test runner also omitted `core/src/test/resources` from
its runtime classpath. It now copies those Gradle test resources before running, so the two
fixture-backed SSHBoss tests execute instead of failing with a missing resource. That missing-resource
issue was a test-harness correction discovered during validation, not a production format change.

## Deliberate non-migrations

- **JVM final manual-entry assembly:** the portable `EntryDraftCodec` returns a complete serialized
  document, while JVM `EntryDraft` constructs the native model directly. Routing credential-bearing
  drafts through JSON would create extra immutable secret copies and a second decode. A future
  convergence needs a bounded typed material interface with explicit ownership/erasure semantics and
  cross-path lifetime tests; this audit did not introduce an unsafe shortcut.
- **Swift package constants:** `ios/Sources/OfflineOTPKit` is a standalone package that does not link
  the Kotlin framework. Keeping its small Swift-facing constants is therefore an integration boundary,
  now pinned by parity guards—not a reason to introduce an undeclared framework dependency.
- **Host adapters and orchestration:** filesystem/provider access, native crypto and key stores,
  hardware APIs, lifecycle/authorization, UI widgets, schedulers, and platform presentation remain
  host-owned. Shared code continues to provide the policy/codecs where platform-neutral behavior is
  possible.
- **Similar-looking size allowances with different wire contracts:** journal recovery keeps its
  separate `16 MiB + 1024` recovery allowance, and framed SSHBoss backups keep their header/overhead
  allowance. They were not collapsed into the portable document cap. Email/editor field caps with
  different payload meanings were likewise left separate.

## Verification

Passing checks on this revision:

- `bash scripts/kotlin-sandbox/compile-core.sh` — **443 tests passed**.
- `bash scripts/run-jvm-tests.sh` — **464 tests passed** (including the previously unrun resource-backed
  SSHBoss fixtures).
- `bash scripts/kotlin-sandbox/run.sh` — **427 common/contract tests passed**; all **466** bundled
  artwork marks parsed and rasterized with none blank.
- Targeted Python source guards covering the edited boundaries — **133 tests passed**.
- `python3 scripts/check_shared_boundaries.py`, `python3 scripts/check_build_inputs.py`, and
  `git diff --check` — passed.

The added Swift XCTest is present but was not executed here because Swift/Xcode tooling is not
installed. These checks do not replace Gradle, Kotlin/Native, Android/iOS builds, packaged launches,
or device/simulator verification.

## Follow-up: JVM adapter simplification

Compared repeated blocks across production Kotlin modules and checked the adapter call sites.
The following chunks had identical semantics on both sides of the boundary:

- [x] **Argon2id:** expose the portable engine's format constants and parameter bounds through
  the existing JVM names. Keep parallel lane scheduling in the JVM adapter.
- [x] **CSV contracts:** source browser and Thunderbird bounds from their respective codecs.
  Derive the Thunderbird export header from the shared schema, copying once so a JVM caller
  cannot mutate the codec's header through the adapter.
- [x] **CSV rows:** wrap each already parsed row rather than rebuilding its cell list. Keep
  the JVM result types and redacted string representations. No repository callers construct
  these internal rows outside the adapters.
- [x] **Parity checks:** check wire literals at their shared owners and delegation at the JVM
  boundary rather than checking duplicate documentation or constants.

Similar Compose dialog signatures and editor field lists connect different UI and domain types;
sharing those signatures alone would couple the domain to UI callbacks. They remain separate.

Follow-up validation only: 32 Python checks (iOS package, Thunderbird, SSHBoss and cross-app
parity), shared boundaries, build inputs and whitespace checks passed. No Java runtime was
available for a Kotlin build or JVM tests in this pass.
