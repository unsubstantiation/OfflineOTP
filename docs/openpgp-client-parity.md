# OpenPGP retirement

Unused OpenPGP engines are removed across Android, desktop and iOS: ports/adapters,
Rust rpgp crate, UniFFI bindings, PGPainless fallback, engine-only dependencies,
packaging scripts and CI build steps. There were no active credential/key/message
app consumers after removal of full-vault backups; no replacement UI is planned.

## SSHBoss is independent

SSHBoss key/session interchange uses Argon2id plus AES-256-GCM for `SSHBVLT2`,
separate symmetric decryption for `sshboss1$` session secrets, and opaque SSH key and
session metadata codecs. It does not require OpenPGP. All session fields, TLS
material, unknown metadata and key payloads remain preserved; see
[SSHBoss interchange](sshboss-key-session-interchange.md).

General vault cryptography, password-encrypted exports, vault copies, QR decoding
and YubiKit hardware support remain. Engine removal is not permission to remove
cryptography or native libraries used by those features.

## Retired backups and local leftovers

Full-vault OpenPGP export/import, automatic backups, signing configuration and
migration remain unsupported. Existing version-2 configurations fail visibly and
remain stored until explicit forgetting/reconfiguration; they never convert or
resume in another mode. Existing `.pgp`/`.gpg` files remain untouched by retention.
Old local engine build outputs remain ignored by Git but are not explicitly staged
or loaded by the application. Build/package from clean outputs after updating.

Regression guards cover engine/build removal, SSHBoss independence, retained backup
modes and retired configuration rejection. Native Gradle/Xcode and packaged app
checks remain necessary; source/sandbox tests do not prove native compatibility.
