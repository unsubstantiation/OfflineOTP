# Automatic vault backups and encrypted exports

Automatic backups support **saved-vault copies** and **password-encrypted exports**.
There is no plaintext or OpenPGP automatic mode. See
[shared scheduling and configuration](portable-automatic-backup.md) for the implementation
boundaries and [restore formats](full-backup-restore.md) for recovery choices.

## Choose a source

- **Full saved vault file copies** copy the saved authenticated portable container byte for
  byte, without serializing live entries or adding encryption. Recover each copy with the
  vault recovery password in use when it was made; local quick unlock is not a substitute.
  Legacy device-only vaults require explicit migration/password setup before portable copies.
- **Password-encrypted exports** serialize entries into the portable encrypted backup format
  using the configured export password. Android also supports a login-password source where
  its authentication policy permits it. These exports are distinct from vault containers.

Desktop/iOS vault copies use configuration version 3 (`mode: vault-copy`), with destination,
interval and retention but no export password. Password exports use version 1. Changing modes
requires explicit configuration; existing version-1/version-3 records retain their meanings.
Copies use `.offlineotp` on desktop/iOS; password exports use `.aes`.

Android exposes the source in Settings → backup controls. Saved-vault copies use the configured
destination/retention and successful-save retry path, including after local quick unlock. Its
managed names remain `otp_accounts_<UUID>.json.aes` for both sources; the container-aware restore
path checks content, not just extension. Local settings and folder grants do not travel with a copy.

## Desktop and iOS configuration

Open Tools → Backups → Automatic encrypted backups (iOS also lists the action under Backups
and links). Select a destination and source; password exports require matching passwords.
The interval is 1–1440 minutes (default 15), and retention is 1–100 files (default 10).
Enable starts a detached snapshot immediately. Back up now and Disable are explicit actions.
Passwords are never preloaded into form fields.

The selected folder, source, export password if applicable, interval and retention are stored in
`automatic-backup.credentials`. Its ABP01 AES-GCM envelope uses a domain-separated key derived
from the unlocked vault key, an authenticated header and a random nonce. iOS includes its Files
bookmark inside the ciphertext. This local record is not a portable-preferences export or part
of the copied vault. Stale bookmarks require folder reselection.

An unreadable record after vault-key replacement/recovery is preserved and visibly requires
reconfiguration, rather than silently discarding it or pretending backup works. Explicit Disable/
forgetting removes the local configuration, not backup files.

## Scheduling and cancellation

Desktop/iOS schedule only while the session is unlocked (and foregrounded on iOS). The next
periodic run is scheduled after a successful write. Successful vault saves request a coalesced
backup after one second; changes during a run request one catch-up. Repeated changes cannot
indefinitely postpone the first pending run. Search/reveal refreshes and failed saves do not
trigger backups. Desktop transaction workflows pause automation until required re-unlock.
Minimizing the desktop window cancels work only when the relock policy requires it.

Android remains successful-save/pending-retry driven, without the desktop/iOS periodic timer.
Its broadcast worker borrows only the active unlocked session key; it cannot bootstrap a locked
session from Keystore. New separate-password settings use vault-key-encrypted `vault-abp1:`
records. Older device-wrapped records are read only while unlocked and replaced only by explicit
reconfiguration. An unreadable saved password is preserved and must be re-entered.

No locked-vault automatic backup is supported. Lock, iOS backgrounding, close, disable or session
replacement revoke pending authority and release session inputs. Queued JVM password arrays are
wiped; workers recheck admission before writing. A write already underway may finish: cancellation
is not rollback. Stale completions cannot restart retired work. Immutable strings, Swift Data
copy-on-write and crypto internals cannot guarantee physical memory zeroization.

Backup failure does not roll back or report failure of the primary vault save. Desktop/iOS surface
failure as persistent, dismissible vault status even if the configuration form is closed.

## Destination and retention

Desktop/iOS write exclusively under `OfflineOTP-automatic` in the selected folder, using unique
`auto-<16-digit-millisecond-time>-<UUID>.aes` or `.offlineotp` names. They do not overwrite existing
files. Managed folders/files request owner-only permissions where supported; iOS requests complete
file protection and coordinates writes with the Files provider. Native grants and ACL behavior
require platform verification.

Only after a successful write may retention remove matching regular, non-symlink automatic files.
Desktop/iOS pruning is scoped to the current source's extension. Manual exports, unrelated names,
symlinks and outside paths are excluded. Android uses its managed UUID-name policy, preserving
unknown timestamps and ambiguous identities; Keep all remains available.
**Selecting a folder and retention authorizes deletion of matching files from earlier sessions.**
A failed write never prunes. Partial writes or pruning failures may leave extra files. Disabling
keeps existing files. Maintain a separate verified recovery copy outside managed retention.

## Retired OpenPGP vault backups

Full-vault OpenPGP manual export/import, automatic backups, backup-signing configuration and
legacy/migration restore are removed. Existing version-2 OpenPGP automatic-backup configurations
are rejected visibly and preserved until explicit forgetting or reconfiguration; they never resume
as unsigned, password-encrypted or vault-copy backups. There is no conversion or migration support.
Existing `.pgp`/`.gpg` files are left untouched and are not pruned or imported by these workflows.

Unused OpenPGP credential/key/message engines and native packaging are also removed.
SSHBoss backup import uses independent Argon2id/AES-GCM cryptography; it is not an
OpenPGP or automatic-backup format. See [SSHBoss import](sshboss-key-session-interchange.md)
and [OpenPGP retirement](openpgp-client-parity.md).

## Verification limits

JVM tests cover configuration persistence/rejection, wrong-key preservation, exclusive writes,
coalescing/catch-up, cancellation, stale delivery and retention exclusions. Synthetic ABP01 vectors
and automatic-backup option fixtures cover shared format/default rules. Swift test sources exist,
but current iOS CI builds the app rather than executing its XCTest target. These facts do not prove
native file-provider, biometry, hardware or OS behavior. See
[current verification status](shared-ui-migration-status.md) and the
[device checklist](shared-ui-device-checklist.md).
