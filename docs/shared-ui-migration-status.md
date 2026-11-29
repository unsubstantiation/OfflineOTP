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
