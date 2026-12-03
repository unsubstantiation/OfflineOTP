# The Swift kit inventory (`ios/Sources/OfflineOTPKit`)

Chunk 7a said this package "still duplicates models, crypto, backup and password vault logic that
shared Kotlin owns" and that deleting it needs "a source-level inventory before deleting anything the
YubiKit bridge needs". This is that inventory, taken on base `aa031aa`.

The conclusion changed the plan: **most of the package is not a duplicate implementation any more.**
A previous migration turned these files into ports, vocabulary and byte-format checks, and the app
routes them through `ios/App/Sources/Shared*Adapter.swift` into the shared Kotlin engine. What remains
is one dead file (deleted here), a few live duplicates that need an Apple build to retire honestly, and
format code that is deliberately kept as a compatibility oracle for the standalone SwiftPM tests.

"Used by" is a reference scan over `ios/`: `app` = `ios/App/Sources`, `app tests` = `ios/App/Tests`,
`kit tests` = `ios/Tests/OfflineOTPKitTests`, `kit` = another file in this package.

| File | What it is now | Used by | Shared owner it mirrors |
| --- | --- | --- | --- |
| `BackupRestore.swift` | Swift `BackupFileNames`, `BackupWording`, `VaultRestoreMerge`/`RestorePlan` | app, app tests, kit tests | `BackupFileNames` (`:core`), `VaultRestoreMerge` (`:core`), `BackupWording` (`:ui-model`) |
| `Base32.swift` | RFC 4648 implementation | app tests, kit tests | Base32 in `:core` (Commons Codec); oracle only |
| `BoundedFileReader.swift` | Byte-limit reader | kit tests | `BoundedInputReader` (`:core`) |
| `EmailCredentials.swift` | Transitional EMAIL field models | app, app tests, kit | `EmailEntryInput`/`EmailEditInput`/`EmailSettingsInput` (`:core`) |
| `EncryptedBackup.swift` | Password-backup byte format | app, app tests, kit tests, kit | `EncryptedBackupCodec`/`EncryptedBackupHeader` (`:core`) |
| `Entry.swift` | Entry vocabulary and per-kind seed limits | app, app tests, kit tests, kit | `Entry`/`EntryJson` (`:core`) |
| `EntryCredentialProjection.swift` | Immutable projection from the shared document boundary | app, kit | `EntryCredentialProjection` (`:core`) |
| `EntryDraft.swift` | Refusal reasons with the builder's wording | app | `EntryDraft`/`ManualEntryInput` (`:core`) |
| `EntryListProjection.swift` | Tab, search and tag vocabulary | app, app tests, kit tests, kit | `EntryListPresentation`/`EntryTagFilter` (`:core`) |
| `EntryUsage.swift` | Clock port and counter vocabulary | app | `EntryUsage` (`:core`) |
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
| `TokenCalculator.swift` | Token vocabulary only; no generation | app, kit | `PortableOtp`/token defaults (`:core`) |
| `VaultContainer.swift` | 40-byte header format | app tests, kit tests, kit | `VaultContainer`/`EncryptedBackupHeader` (`:core`) |
| `VaultCrypto.swift` | Provider protocol, vocabulary and a forwarding handle | app, app tests, kit tests, kit | `VaultCryptoEngine`/`IosVaultCrypto` (Kotlin, `iosMain`) |
| `VaultDocument.swift` | Document adapter port | app, kit | `EntryDocumentCodec` (`:core`) |
| `VaultProtocolAdapter.swift` | Framing/policy port | app, app tests, kit | `VaultProtocol` (`:core`) |

## Deleted here

`KdfParameters.swift` — the header bounds and an Argon2 parameter check. Nothing in `ios/` referenced
the type (one test *name* mentioned it; the test body calls `VaultContainer.header`), and the bounds
it restated live in `PortableArgon2id.validateParameters` and the container header code.

## Cannot be deleted from this environment

* `Base32.swift` and `BoundedFileReader.swift` are used only by tests, but those tests are compiled by
  both `ios/Package.swift` and `ios/project.yml`. Removing them means editing the test sets and
  proving an Apple build — not possible here.
* `BackupRestore.swift` holds the only remaining *live* duplicate rule in the package:
  `VaultStore` names every encrypted, FairEmail and Thunderbird export through the Swift
  `BackupFileNames`, and `BackupWording`/`RestorePlan` are read by `ComposeVaultHost`. Its
  `VaultRestoreMerge.plan` has no production caller (only `ios/Tests`), so half of that file is
  already dead.
* `EncryptedBackup.swift`, `VaultContainer.swift`, `JSONValue.swift`, `HardwareUnlockEnvelope.swift`
  and `ThumbnailCatalog.swift` contain real format logic. They are the compatibility oracles the
  standalone SwiftPM tests check the Kotlin implementations against, so deleting them would remove
  evidence rather than duplication.

## Host-side label copies outside this table

`AccountName` (`:shared-domain`, common code) owns the one rule for a name an outside source supplies —
join the non-blank parts with `" — "`, drop an exact repeat, remove format and non-whitespace control
characters, turn line and paragraph separators into a space, bound the result without splitting a
surrogate pair, and fall back to the host's copy. The Apple app already reaches it through
`MigrationPresentation.preview`, which used to carry its own cleaner; both JVM hosts and both import
previews call it too.

`ComposeVaultHost.swift` does **not**: it builds the hardware seed picker's labels inline, twice, as
`entry.issuer + " — " + entry.label`, so a blank issuer keeps a dangling separator and no character
policy or bound applies. That is a host-side copy of a shared rule rather than an engine duplicate, and
it is listed here because it cannot be retired without an Apple build: the file compiles only under
Xcode, which this environment does not run.

The honest statement of 7a is therefore: the Apple app is *not* maintaining a second engine — its
crypto is a forwarding handle over shared Kotlin and its models are projections from the shared
document boundary — but its backup naming, its thumbnail matching and a set of byte-format oracles are
still Swift, and retiring them needs a build and a device this environment does not have.

> **Preferences exchange:** `PreferencesSettings.swift` is vocabulary only (keys, kinds, port and result shapes). The exchange itself is shared Kotlin, and it has no `ios` catalog yet, so `PreferencesExport` now refuses the `ios` platform name instead of writing or applying an empty document.
