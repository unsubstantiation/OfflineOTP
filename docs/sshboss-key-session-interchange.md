# SSHBoss Key/Sessions interoperability

Reference reviewed: [SSHBoss commit `87c3091c053d8a98520d33086be09c90483bdeca`](https://github.com/unsubstantiation/SSHBoss/tree/87c3091c053d8a98520d33086be09c90483bdeca),
`crates/sshboss-engine/src/offlineotp_vault.rs`,
`crates/sshboss-service/src/interchange.rs`, and
`crates/sshboss-crypto/src/lib.rs`.

This is an unreleased-format switch, not a compatibility alias. The former LinSCP
magic, metadata names and password-token derivation labels are not retained as
alternate formats. No migration of previously imported LinSCP records is provided.

SSHBoss interchange does not use OpenPGP. Removing unused OpenPGP engines does not
change its Argon2id/AES encryption, SSH key payloads or session/TLS metadata.

## Formats and metadata

- Encrypted `SSHBVLT2` is the default: Argon2id (64 MiB, three iterations, one lane)
  and AES-256-GCM with the version marker authenticated as AAD.
- Explicit plain-text export writes the identical credential document as a UTF-8 JSON array,
  without an envelope or password. Base32 fields are **encoding, not encryption**.
- New filenames follow `key_session_YYYY-MM-DD_HH-mm-ss.json.aes` (encrypted) and `.json`
  (plain), with UTC timestamps matching SSHBoss. Import detects content, not extensions.
  The configuration readers use SSHBoss `sshboss1$` tokens and derivation labels;
  no old application identifiers are accepted as aliases.
- The complete `sshboss_session_json` string and all `sshboss_*` columns survive re-export.
  Session passwords, key passphrases, proxy credentials, jump hosts, protocol and directory
  settings are not reconstructed from a limited subset. Unknown session fields survive too.
- Tests exercise synthetic WebDAV/session records, including opaque future fields. This is
  not a claim that a native SSHBoss application round trip was performed in the sandbox.

## Expanded session metadata

The current export also carries these opaque `PWD1` columns unchanged:

- `sshboss_ca_cert_b64`, `sshboss_tls_cert_b64`, `sshboss_tls_key_b64`: Base64 TLS
  CA/certificate/private-key bytes, up to 384 KiB raw (512 KiB encoded) each.
- `sshboss_cached_hostkeys_b64`: cached host keys scoped by SSHBoss to the session.
- `sshboss_transfer_preset_b64`: the session's custom transfer-preset section.

The complete session JSON retains folders, local/remote directories, alternate
hosts, proxy/jump-host credentials, key passphrases, protocol options and unknown
fields. Public-only SSH keys retain their existing public/private payload framing
and session label references. Standalone `SSHBoss vault key v1:<id>:<label>`
identities (including public-only keys) retain their full labels instead of being
sanitized as INI section names. Selecting a session alone does not include its
separate SSH key rows.

Password material accepts at most **512 KiB UTF-8 bytes per name/value**, 64 columns
and 4 MiB per encoded entry. The 16 MiB file limit remains unchanged. Oversized or
invalid material rejects the import instead of truncating it. Browser CSV parsing
and editing retain their separate 64 KiB character limit.

All clients now use `SshBossInterchangeCodec` for credential-document interpretation
and export, in addition to the shared material codec. The duplicate JVM row
reconstructor has been removed: it discarded arbitrary entry-level extension
fields even when their PWD1 metadata was preserved. Common parsing keeps both.
The JVM adapter retains only native crypto/model ownership and configuration
adapters; the Apple adapter retains native crypto/OS buffer ownership. The metadata is
stored inside the encrypted vault and passed back to SSHBoss without decoding,
trusting host keys, loading certificates, or following paths from the document.
Plain exports expose all of these secrets, including TLS private keys.

The key/session export is not a full SSHBoss application backup: `SSHBBAK1`,
`SSHBBKC1`, and encrypted local session-store containers are different formats and
are not accepted here. Use SSHBoss's Key/Session Export. Raw configuration import
cannot recover embedded material that was never included in that document.

## Selection and explicit consent

All clients list individual key and session entries before committing an import or export.
Selections start empty; a nonempty selection is required to proceed. Import parses and validates
before selection, then merges only selected entries into the current vault. Unselected entries
are not installed. Existing entries and source files are not replaced.

Export offers saved Keys and Password records as session candidates; OTPs, notes, email entries
and password archives are excluded. SSHBoss ultimately decides which generic session URLs it
can use. Selecting a session does **not** silently export referenced keys: select those key rows
as well when needed. The UI explains this. Filters on the vault list do not limit the candidates.

Plain text is off by default and warns:

> Warning: Exported secrets will be accessible by software on your device.

An empty password never implicitly enables plain-text export. Desktop's generic encrypted backup
controller refuses plain text unless a dedicated plain encoder was supplied; only the SSHBoss path
supplies one. Desktop forces the plain filename to `.json` (stripping `.aes` from the selected
suggested name) and keeps existing-file refusal. Android/iOS suggest `.json` to native document
pickers. Native providers manage overwrite prompts. Cancel cannot undo a write already started.

## Shared code and security boundaries

Android and desktop share the core encoder/decoder, limits and metadata preservation. Desktop
uses detached worker snapshots and the existing cancellation/write ownership protocol. Import
selection destroys discarded JVM entries; dismissed/locked requests cannot adopt staged entries.
Android retains session guards and wipes staged export bytes on cancellation or completion.
iOS calls the same Kotlin interpreter through `SharedSshBoss`/`IosSshBossEngine`,
checks session generation and selected entries' full fields, and persists imports
before adoption. The complete import/export forms remain shared Compose definitions.

“Keys” is a display rename. The persisted `SSH_KEY` identifier and public/private key framing stay
unchanged because SSHBoss uses the same credential entry kinds. SSH connection fields still describe SSH connections.

## Validation boundary

Kotlin core/desktop behavioral tests cover plaintext and encrypted metadata round trips, wrong/empty password
refusal, malformed arrays, INI/JSON discrimination, selection isolation, stale selection rejection,
plain-mode opt-in, filename separation, no-overwrite and canceled pending writes. Python checks
cover labels and all-client wiring. Swift XCTest cases were added but require Apple tooling to run.

The expanded-metadata test constructs PWD1 directly from the upstream specification,
uses three maximum-sized TLS columns plus host-key/preset/future columns, and checks
import, vault-document reload and both export modes. Boundary tests cover UTF-8
bytes, oversized wire input and the unchanged aggregate payload limit. These are
synthetic compatibility tests, not an executed round trip through SSHBoss.

Native Android/Compose and Xcode builds of these changes still need validation. In particular, test long selection
lists, importing both a session and its referenced main/jump key, cancel/lock while a picker is
open, exporting both modes, failed saves, and a real round trip through the updated SSHBoss build.
Android and iOS decoding/export preparation remain synchronous as in their prior implementation.


## Source-only update verification

No tests, native builds or CI dispatches were run for this change, as instructed.
Renamed behavioral tests retain their assertions; new cases cover current metadata,
opaque record-extension preservation, and refusal to alias the former encrypted
marker. The session-token known answer comes directly from the reviewed SSHBoss
Rust test (`S3cr3t!Pass#2026`, key bytes 0..31, nonce bytes 16..31). The new prefix is
nine bytes including `$`, and its authenticated tag label is eight bytes; code now
uses the actual lengths instead of the old fixed six/five-byte offsets.

The synthetic AES-GCM envelope was regenerated with Node/OpenSSL using the existing
independently pinned Argon2id key, the new `SSHBVLT2` AAD, and fixed synthetic salt,
nonce and plaintext. `scripts/fixtures/generate-sshboss-vector.mjs` records how to
regenerate it. The framing/dispatch corpus, Android sandbox R stub and GUI source census were regenerated
as data-authoring steps, not test execution. These are not an executed SSHBoss GUI
round trip or evidence of a passing Android/Xcode build. Older pass counts do not
validate this patch.
