# Shared automatic-backup decisions

Current contract after removal of OpenPGP full-vault backups. For user-facing setup,
recovery and retention rules, see [automatic backups](automatic-backups.md).
Earlier chunk-8 test counts describe a historical implementation, not current native proof.

## Common responsibility and native adapters

`shared-domain/commonMain` owns:

- `BackupAutomationPolicy`: interval/retention/password bounds and pending-reversion decisions.
- `AutomaticBackupConfigurationCodec`: bounded, strict JSON validation/encoding. Version 1 is
  password export; version 3 is exact vault-copy mode. Version-2 OpenPGP configurations are
  rejected. Recipient arrays and signing-enabled configurations are not accepted. Optional
  Apple bookmarks are opaque bounded bytes. Duplicate/unknown fields, numeric coercion/overflow,
  inconsistent modes and invalid credentials are rejected before native adoption.
- `AutomaticBackupSchedule`: generation-bound, one-at-a-time tickets, first-change coalescing,
  catch-up after successful work, periodic delay after completion and stale-completion rejection.
  It owns no document, key, password, timer, executor or file handle.
- `AutomaticBackupRetention`: deletion plans for Android managed UUID `.json.aes` names and
  desktop/Apple managed `.aes`/`.offlineotp` timestamp names. Old PGP files are not candidates.

JVM configuration APIs delegate to common rules. Desktop and Apple production controllers use
the common scheduler and managed retention policy. Apple raw configuration is common-validated
before Codable adoption, preventing duplicate/unknown fields from disappearing during parsing.
Native adapters retain path/grant validation, timers/executors, symlink checks, Files coordination,
exclusive/atomic writes, permissions and ABP01 authenticated encryption. Saved-vault copies
remain byte-for-byte copies without entry serialization or an extra encryption layer.

Android remains successful-save/pending-retry driven. Durable markers/claims and keyed fingerprints
remain native; reversion/prior-digest decisions use common policy. Broadcast retry borrows the
active session key, checks readiness/generation and leaves pending changes for an unlocked retry.
It does not reload a Keystore key to bootstrap a locked session or add a periodic timer.

## Credentials, cancellation and key changes

Desktop/Apple configuration is encrypted under a domain-separated vault-key-derived key. Only
valid password-export/vault-copy records may resume after unlock, with iOS foreground admission.
Retired version-2 OpenPGP records fail visibly and remain stored until explicit forgetting or
reconfiguration. They never resume or silently convert to another mode. There is no OpenPGP
vault-backup migration, restore, recipient selection or backup-signing workflow.

Native owners revoke detached inputs on lock/background/close/disable as appropriate to the host.
Common scheduler tickets cannot revive retired work; desktop workers also bind consumption and
pre-write checks to the originating generation. Configuration across a rekey is rejected.

Android separate-password settings use `vault-abp1:` with unlocked generation/identity checks.
Device-wrapped legacy password records are replaced only by explicit reconfiguration. Folder
grants, source and retention retain their Android settings representation. After key replacement/
recovery, unreadable records are preserved and require visible reconfiguration. Local records and
destination grants do not travel with vault copies. Disable does not delete existing backups.

Mutable native arrays retain explicit cleanup. Immutable strings, Swift copy-on-write and crypto
internals cannot guarantee physical zeroization. Cancellation prevents queued work and checks
before writes; an OS/provider write already underway may still finish.

## Retention safety

Pruning runs only after a successful authorized backup. Unknown provider timestamps are protected
even above the requested limit; duplicate identities are excluded rather than guessed. UUIDs
require ASCII hexadecimal and standard dash positions. Directories, symlinks, malformed names,
manual exports and unrelated files are not deletion candidates. Android Keep all remains supported.
Desktop/Apple retention is source-extension scoped. Existing `.pgp`/`.gpg` files remain untouched.

## Verification and remaining gates

Shared/JVM regression coverage includes strict configuration adoption, retired-config rejection,
wrong-key record preservation, queued input ownership, coalescing/catch-up, stale/locked/failed/
duplicate completions, retention identities, pending reversion and rekey fencing. Source and stub
checks establish neither Apple SDK compatibility nor native file/provider behavior.

Required equipped-runner checks remain real Gradle builds/instrumentation, Kotlin iOS frameworks,
Xcode app/test builds and packaged desktop smoke tests. Exercise Files/SAF grant revocation,
unlock/relock/background/rekey during queued/active work, unreadable records and explicit forgetting,
retention failures and exact saved-container bytes. The iOS Kotlin cutover is incomplete; current
CI compiles the production app but does not execute its XCTest target. See
[current status](shared-ui-migration-status.md) and [device acceptance](shared-ui-device-checklist.md).
