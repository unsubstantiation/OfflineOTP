# SSHBoss backup import

Reference: [SSHBoss `3b514d827f63baee4e869509f7e5eb5603cc8653`](https://github.com/unsubstantiation/SSHBoss/tree/3b514d827f63baee4e869509f7e5eb5603cc8653),
`portable_backup_envelope.rs`, `portable_backup_document.rs`, `backup_comparison.rs`, and `session_store.rs`.

## Accepted input

Import accepts the current encrypted portable category backup only. No legacy
SSHBVLT2 container, entry-array interchange, INI, BackupBundle, sessions.key,
sshboss1 token decryption, LinSCP or plaintext fallback is attempted.

The 47-byte header consists of the 19 ASCII bytes `sshboss-YY-MM-DD-HH`, a
16-byte salt and a 12-byte nonce. The build name is informational. Argon2id
v0x13 uses 65536 KiB, three iterations, one lane and a 32-byte output.
AES-256-GCM authenticates the **entire header** as AAD; the 16-byte tag follows
the ciphertext. Plaintext is bounded at 16 MiB, envelope at 16 MiB + 63 bytes.
Individual host file-picker limits may impose a stricter bound.

JVM and iOS share `SshBossBackupReader` and `SshBossCategoryDocument`; platform
adapters supply cryptographic primitives, not separate framing/schema logic.
Authentication completes before parsing or releasing any entries. Mutable
keys, plaintext and private envelope copies are cleared on every exit. Immutable
Kotlin/Swift/JSON strings cannot be guaranteed physically erased.

## Imported scope

Only `sessions`, `ssh_keys` and public-only SSH material from `public_keys` are
projected. Sessions become password entries containing connection credentials;
SSH material becomes SSH key entries. Stable material IDs are included in key
labels, and private-key references must resolve to private material. Missing
references reject the entire document. Key passphrases and proxy/tunnel passwords
remain with their session. Shared enrichment adds available connection details
to linked key entries.

The projection explicitly allows connection and credential fields. It does not
copy arbitrary session JSON or arbitrary `extra_fields`. Known S3 credential and
endpoint fields are retained. It omits host-key trust (including tunnel trust),
transfer presets, preferences/theme, workspaces, bookmarks, commands, monitor,
accounts, TLS material, local directories and last-used state. Ignored categories
are not imported as opaque extensions. Unknown future connection fields are not
silently preserved as application settings.

The root must be schema 1 with `schema` and `categories` only. The common JSON
reader rejects duplicate names recursively. Selected categories and key references
are bounded and validated, and the resulting credential document must pass the
normal shared entry decoder. Source key material larger than OfflineOTP's native
SSH storage limit is rejected, never truncated. No source files are modified and
no paths embedded in sessions are opened.

## Export is separate

This change updates **import**, not the existing credential-interchange exporter.
The existing plain/encrypted Key/Session export output is not a current SSHBoss
portable category backup and cannot be re-imported through this new backup
reader. It must not be described as a validated round trip with current SSHBoss.
A current-backup exporter would be separate work.

## Verification status

No builds, tests or workflow dispatches were run for this change, as requested.
New synthetic fixtures were authored using Python argon2-cffi and cryptography
(AESGCM), independently of the Kotlin encoders. They contain no real credentials.
Common tests cover ownership, exclusions, invalid references, duplicates and
legacy rejection. JVM/JCA and Apple specifications cover native authentication
and full-header tampering. These specifications are **unrun** and do not establish
that the patch compiles, links or interoperates with a running SSHBoss application.
