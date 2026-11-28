# OpenPGP scope across builds

OpenPGP remains available to credential, key and message operations through the existing
library-neutral ports and native bindings. Full-vault OpenPGP backup/export/import is removed,
including automatic backups and legacy migration. No backup action selects an OpenPGP engine,
recipient certificate, signing key or external provider.

## Retained engines

- Android: `RpgpOpenPgpPort`, Rust/JNA native bindings.
- Windows, macOS and Debian/Linux: `RpgpOpenPgpPort`, with an embedded PGPainless fallback
  only when the native backend cannot load, not after a cryptographic operation fails.
- iOS: `RustOpenPgpPort`, linked Rust XCFramework; unavailable builds report a backend error.

Encryption, decryption and signing APIs, native packaging and engine tests remain. This does
not assert that every host exposes every operation, or establish packaged-device validation.
The Android external-provider dependency and backup-only provider/key-file settings are removed.

## Backups

Use exact encrypted vault copies (recovered with their original vault recovery password), or
separate password-encrypted exports. Existing OpenPGP backup files are neither imported nor
converted. Retention leaves old OpenPGP files untouched. Old version-2 OpenPGP automatic-backup
configurations fail validation and require reconfiguration or explicit forgetting; they never
resume as unsigned, password-encrypted or vault-copy backups. Version-1 password-export and
version-3 vault-copy configurations keep their meanings.

Regression guards: `test_no_openpgp_vault_backup.py`, `AutomaticOpenPgpConfigurationContractTest`,
and `DesktopAutomaticBackupStoreTest`. Native engine/package checks remain separate from
sandbox source/type-check evidence.
