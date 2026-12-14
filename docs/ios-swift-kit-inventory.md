# The Swift kit inventory (`ios/Sources/OfflineOTPKit`)

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Chunk 7a said this package "still duplicates models, crypto, backup and password vault logic that
shared Kotlin owns" and that deleting it needs "a source-level inventory before deleting anything the
YubiKit bridge needs". This is that inventory, taken on base `aa031aa`.

The conclusion changed the plan: **most of the package is not a duplicate implementation any more.**
A previous migration turned these files into ports, vocabulary and byte-format checks, and the app
routes them through `ios/App/Sources/Shared*Adapter.swift` into the shared Kotlin engine. What remains
is a few live duplicates that need an Apple build to retire honestly, and
format code that is deliberately kept as a compatibility oracle for the standalone SwiftPM tests.

"Used by" is a reference scan over `ios/`: `app` = `ios/App/Sources`, `app tests` = `ios/App/Tests`,
`kit tests` = `ios/Tests/OfflineOTPKitTests`, `kit` = another file in this package.

| File | What it is now | Used by | Shared owner it mirrors |
| --- | --- | --- | --- |
| `BackupRestore.swift` | Swift `BackupFileNames`, `BackupWording`, `VaultRestoreMerge`/`RestorePlan` | app, app tests, kit tests | `BackupFileNames` (`:core`), `VaultRestoreMerge` (`:core`), `BackupWording` (`:ui-model`) |
| `AboutLinkTrust.swift` | Generated About-link allowlist; the iPhone's launcher gate | app | `AboutLinkTrust.kt` (generated into `:ui-foundation` by `scripts/generate-about.py`) |
| `Base32.swift` | RFC 4648 implementation | app tests, kit tests | Base32 in `:core` (Commons Codec); oracle only |
| `EmailCredentials.swift` | Transitional EMAIL field models | app, app tests, kit | `EmailEntryInput`/`EmailEditInput`/`EmailSettingsInput` (`:core`) |
| `EncryptedBackup.swift` | Password-backup byte format | app, app tests, kit tests, kit | `EncryptedBackupCodec`/`EncryptedBackupHeader` (`:core`) |
| `Entry.swift` | Entry vocabulary and per-kind seed limits | app, app tests, kit tests, kit | `Entry`/`EntryJson` (`:core`) |
| `EntryCredentialProjection.swift` | Immutable projection from the shared document boundary | app, kit | `EntryCredentialProjection` (`:core`) |
| `EntryDraft.swift` | Refusal reasons with the builder's wording | app | `EntryDraft`/`ManualEntryInput` (`:core`) |
| `EntryListVocabulary.swift` | Tab, sort, search and tag vocabulary — the list engine is not here | app, app tests, kit | `EntryListPresentation`/`EntryTagFilter` (`:core`) |
| `EntryUsage.swift` | Clock port and counter vocabulary | app | `EntryUsage` (`:core`) |
| `ExportFileNames.swift` | Default save-sheet names, restated | app | `ExportFileNames` (`:shared-domain`) |
| `HardwareUnlockEnvelope.swift` | FIDO PRF unlock record format | app, kit tests | `HardwareUnlockEnvelope` (`:core`) |
| `InputPolicy.swift` | Input bounds restated | app, kit tests, kit | `InputPolicy` (`:core`) |
| `InterchangeAdapter.swift` | Codec injection port and refusal reasons | app, app tests, kit | `InterchangeCodec`/`OtpParseError` (`:core`) |
| `JSONValue.swift` | JSON decode/encode for the document | app, app tests, kit tests, kit | `EntryDocumentCodec` (`:core`) |
| `PasswordCredentials.swift` | Credential DTO vocabulary | app, kit | `PasswordImport`/`PasswordMaterial` (`:core`) |
| `PasswordCsvExport.swift` | Export vocabulary and selection consensus | app | `PasswordCsvExport` (`:core`) |
| `PasswordVault.swift` | Byte-store and settings ports plus key names | app, kit tests, kit | `AtomicByteStore`/`KeyValueSettings`/`VaultSettingsKeys` (`:core`) |
| `PersistenceAdapter.swift` | Execution port only | app, kit | `PersistenceWorkflow` (`:shared-domain`) |
| `PreferencesSettings.swift` | Settings vocabulary and key names | app, app tests | `PreferencesExport`/`InterchangeCodec` (`:core`) |
| `ThumbnailCatalog.swift` | Thumbnail names and issuer matching | app, kit tests | `ThumbnailCatalog` (`:core`) |
| `TokenCalculator.swift` | `OtpHashAlgorithm` only; token generation is Kotlin | app, kit | `OtpHashAlgorithm` (`:shared-domain`) |
| `VaultContainer.swift` | 40-byte header format | app tests, kit tests, kit | `VaultContainer`/`EncryptedBackupHeader` (`:core`) |
| `VaultCrypto.swift` | Provider protocol, vocabulary and a forwarding handle | app, app tests, kit tests, kit | `VaultCryptoEngine`/`IosVaultCrypto` (Kotlin, `iosMain`) |
| `VaultDocument.swift` | Document adapter port | app, kit | `EntryDocumentCodec` (`:core`) |
| `VaultProtocolAdapter.swift` | Framing/policy port | app, app tests, kit | `VaultProtocol` (`:core`) |

## Deleted here

`KdfParameters.swift` — the header bounds and an Argon2 parameter check. Nothing in `ios/` referenced
the type (one test *name* mentioned it; the test body calls `VaultContainer.header`), and the bounds
it restated live in `PortableArgon2id.validateParameters` and the container header code.

`BoundedFileReader.swift` — a byte-bounding reader whose only callers were its own SwiftPM tests
(`BoundedFileReaderTests.swift`, deleted with it); the iPhone's file reads go through the Kotlin
bridge, and the Android/desktop JVM builds use `:core`'s `BoundedInputReader`. Deleted in the
seventh-pass fix (2026-12-09), which also removed the kit's unread public vocabulary (see
`docs/cross-build-inconsistency-audit-2026-12-09-seventh-pass.md`).

## Cannot be deleted from this environment

* `Base32.swift` is used only by tests, but those tests are compiled by both `ios/Package.swift`
  and `ios/project.yml`. Removing them means editing the test sets and proving an Apple build — not
  possible here. (`BoundedFileReader.swift` left this list when the seventh-pass fix deleted it
  together with its SwiftPM tests.)
* `BackupRestore.swift` holds the only remaining *live* duplicate rule in the package:
  `VaultStore` names its encrypted backups through the Swift `BackupFileNames`, and
  `BackupWording`/`RestorePlan` are read by `ComposeVaultHost`. Its
  `VaultRestoreMerge.plan` has no production caller (only `ios/Tests`), so half of that file is
  already dead. The FairEmail and Thunderbird names left this file when they stopped being dated:
  they are `ExportFileNames.swift` now, one table shared with the phone and the desktop.
* `EncryptedBackup.swift`, `VaultContainer.swift`, `JSONValue.swift`, `HardwareUnlockEnvelope.swift`
  and `ThumbnailCatalog.swift` contain real format logic. They are the compatibility oracles the
  standalone SwiftPM tests check the Kotlin implementations against, so deleting them would remove
  evidence rather than duplication.

## Host-side label copies outside this table

`AccountName` (`:shared-domain`, common code) owns the one rule for a name an outside source supplies —
join the non-blank parts with `" — "`, drop an exact repeat, remove format and non-whitespace control
characters, turn line and paragraph separators into a space, bound the result without splitting a
surrogate pair, and fall back to the host's copy. Both JVM hosts, both import previews, the Apple
migration preview and now the Apple seed picker call it.

`ComposeVaultHost.swift` used to build the seed picker's rows inline, twice, as
`entry.issuer + " — " + entry.label`: a blank issuer kept a dangling separator, an issuer that repeated
the label was shown twice, no character policy or bound applied, and the type the key would hold was
missing. Those rows and the picker's "Selected account" row now come from one helper,
`hardwareCopyName`, which calls `AccountName.forCopy` with the entry's protocol token — the same call
the phone's `HardwareKeyActivity` and the desktop's `DesktopHardwareCopy` make.

None remain. `HardwareOathReader.Account.label` used to be the last one: it named the accounts read
back **from** a key for the Calculate, Delete and Rename rows with its own `" — "` join, its own
`isUnsafeHardwareLabelCharacter` set and a 512-character bound, where the desktop renders those rows
through `AccountName.of(…, UNNAMED)`. It now calls the rule, and so does the archive-export picker in
`ComposeVaultHost.swift`, which joined the two parts itself and appended its own `"Password archive"`
fallback. Both go through `AccountName.named`, the entry point added for hosts that cannot hand a
Kotlin default argument across the language boundary; it is `of` with the standard bound and no second
answer of its own.

As with every Apple change on this branch, none of the above is evidenced by a build: these files
compile only under Xcode, which this environment does not run.

The honest statement of 7a is therefore: the Apple app is *not* maintaining a second engine — its
crypto is a forwarding handle over shared Kotlin and its models are projections from the shared
document boundary — but its backup naming, its thumbnail matching and a set of byte-format oracles are
still Swift, and retiring them needs a build and a device this environment does not have.

> **Preferences exchange:** `PreferencesSettings.swift` is vocabulary only (keys, kinds, port and result shapes). The exchange itself is shared Kotlin, and it has no `ios` catalog yet, so `PreferencesExport` now refuses the `ios` platform name instead of writing or applying an empty document.
