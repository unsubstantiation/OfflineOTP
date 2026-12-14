# Vault security hardening

The [Kotlin OTP parser](kotlin-otp-parser-pilot.md) introduced URI validation with explicit success/failure results and encoding checks. The app main sources have since been migrated to Kotlin; this document describes behavior, not source-language boundaries.

This documents the current implementation and its compatibility changes, **not a completed security audit**; current verification is summarized in
[the migration status](shared-ui-migration-status.md). Minimum Android remains API 28, target API 35; both existing flavors remain supported by the build configuration.

## IPC authorization

The panic activity and encrypted-backup receiver require the app-owned
`${applicationId}.permission.CONTROL_VAULT` permission, declared with **signature** protection. Android checks it before delivering an activity launch or broadcast. Exported-component allowlisting alone is not authorization.

A companion application must use the same signing identity and request this permission. An explicit package/component or a correct action string does not grant access. Independently signed Tasker/PanicKit installations and ordinary `adb shell am` commands are intentionally no longer authorized. There is no caller-name, Intent-extra, or user-toggle bypass. Introducing independently signed automation again requires a separately designed, revocable authorization mechanism.

The launcher/import activity remains public for account import. An external `ACTION_VIEW` import requires confirmation after vault authentication. Standard scanned or file-imported QR accounts are added directly, except that an existing issuer triggers a confirmation; Google Authenticator exports always require batch confirmation. Invalid input does not silently add entries. Pending confirmations are dismissed and their parsed entries wiped on lock or activity destruction. Confirmation and insertion recheck the originating session generation and live key under the mutation lock. Internal credential/settings/backup activities remain unexported. Obscured touch events are rejected by the base vault activities (partially obscured events additionally on API 29+).

## Bounded input and fail-closed results

| Input | Policy |
| --- | --- |
| Documents/provider output | Generally 16 MiB; current SSHBoss envelopes allow 63 additional framing bytes where the host read limit permits. Counts do not trust provider metadata |
| JSON nesting | At most 32 levels, checked before recursive platform parsing; single-quoted/comment JSON extensions rejected |
| Accounts | At most 2,000 per vault/import |
| OTP URI | At most 16,384 characters; duplicate singleton parameters rejected |
| Label/issuer/password | At most 1,024 characters |
| Tags | Unsupported; andOTP import may recognize and discard them |
| Seed | At most 2,048 decoded bytes, validated encoding |
| Period/digits/counter | Period 1–86,400 seconds; digits 1–9 (Steam fixed to its format); nonnegative counter below `Long.MAX_VALUE` |
| Decoded QR image | Positive dimensions, each at most 8,192, at most 4,000,000 pixels; validated before allocating pixel buffers |
| Untrusted encrypted-backup KDF | Argon2id v1 (`"OOTP"\x01`): parallelism 1–16, memory `8 * p`–262,144 KiB (256 MiB), iterations 1–64, `memoryKiB * iterations ≤ 1,048,576`, 16-byte salt; legacy PBKDF2: 1–1,000,000 iterations — all validated before allocation/derivation |
| Stored login KDF | Argon2id v1.3 (`auth_kdf = argon2id`, default 65,536 KiB / 3 iterations / 4 lanes) validated against the same Argon2id bounds; legacy PBKDF2 (`auth_kdf` unset or `pbkdf2`) accepts 1–20,000,000 iterations |

These limits deliberately reject formerly accepted oversized or malformed data. New vaults use AES-256-GCM (derived via 512-bit Argon2id v1.3 with `65,536 KiB` / 64 MiB memory, `3` iterations, `4` lanes, 16-byte salt — 32-byte AES-256 key + 32-byte verifier — or a 32-byte Android KeyStore-wrapped key), and `.json.aes` backups use Argon2id v1.3 + AES-256-GCM; existing legacy PBKDF2 / 128-bit vaults and `.json.aes` backups continue to open and restore within the bounds above. Database payloads leave 64 bytes of headroom for the staged transaction framing.

JSON imports are all-or-nothing: malformed entries cannot produce a successful prefix. Missing files, missing keys, authentication failures, corrupt data and I/O failures have distinct load outcomes; none is treated as a legitimate empty database. Ordinary saves must authenticate the existing vault first. Only explicit setup/reset can initialize a missing vault. Crypto failures no longer manufacture a zero OTP.

Storage Access Framework output uses `content:` URIs; arbitrary external `file:` reads are rejected (private cache fixture files remain supported). Display-name metadata is optional, length-limited and sanitized. Null streams, provider exceptions and oversized output fail rather than becoming successful partial exports. Byte limits do **not** impose a wall-clock timeout on a blocking provider.

### Google Authenticator migration QR codes

The separate `otpauth-migration://offline` handler accepts bounded base64/protobuf exports without a new dependency. It validates wire types, lengths, UTF-8, account parameters, version and batch indices. An optional account identifier is ignored; unrecognized fields and unsupported algorithms or types reject the QR instead of guessing. A future Google format change may require further review. Known TOTP accounts use a 30-second period; HOTP counters are preserved. Export batch IDs, sizes and versions help detect accidental mixing, but are not cryptographic authentication.

Each QR is held only in the active session until every matching part is scanned; cancellation, lock or activity destruction closes owned secret arrays. A confirmation lists account names, and the complete set is saved in one vault mutation, skipping exact duplicates. A successful import follows the existing change-triggered backup policy. These best-effort memory measures cannot erase immutable QR strings, framework copies or user-supplied images. Google exports and screenshots contain plaintext secrets; users must protect and remove temporary images themselves. Verify codes before removing the original accounts.

## Session and credentials

Vault keys are process-memory state, not Activity Intent/Bundle extras. Authentication/setup key handoffs are one-use and generation-bound. Process death requires reopening/authentication; it does not restore a serialized key.

Locking advances the generation, clears the handoff, invalidates asynchronous results and clears adapter entry/token state. Background/screen-off locking follows the existing relock settings. The device-credential challenge is exempted from background relocking while pending because no vault key has been installed yet. UI task delivery and vault mutations are serialized against revocation. Password and seed widgets explicitly disable saved view state in XML and at runtime where views are bound; password-entry dialogs and the manual-entry dialog clear their secret fields on dismissal. The encrypted-password preference keeps the encrypted value in its field and decrypts only while binding the dialog rather than retaining a plaintext password field. Byte-array cleanup is best-effort: Java Strings, framework copies, and provider buffers cannot be reliably erased.

`MainActivity` now uses normal Android configuration recreation instead of claiming orientation/screen/keyboard changes itself. Its saved bundle contains only the search filter; an existing process-owned `VaultSession` is reused after configuration recreation, while process death leaves the session locked and still requires the regular authentication/unlock path. The first-run wizard follows the same rule and is no longer portrait-locked: its saved state carries only the setup outcome, and a key derived before a recreation is handed over through the one-use, generation-bound session handoff rather than a bundle. The inactivity re-lock deadline is kept in elapsed-realtime terms across background/screen-off periods, so time in which the foreground timer could not run still counts. The real rotation, process-death and accessibility behavior remains a device-acceptance gate.

KeyStore lookup never silently invents a replacement key for an existing vault. Key creation is confined to explicit setup/reset or an authenticated encryption migration. An invalidated or missing key needs a portable recovery backup; generating another key cannot decrypt the old database.

Credential changes derive new credentials without changing the active verifier first. The transaction is:

1. Authenticate/load the existing ciphertext and retain an encrypted recovery copy.
2. Write staged ciphertext with a unique transaction UUID.
3. Synchronously commit the matching encryption/auth settings and UUID.
4. Promote the ciphertext through `AtomicFile` and verify a bounded read-back.

Startup performs journal recovery **before selecting keys**. Uncommitted staged data is discarded in favor of the original vault; committed staged data is promoted. A failed preferences commit blocks further process-local vault writes, because Android's in-memory preferences may already have changed. Restart or an explicit destructive wipe is needed. Cancellation before metadata commit leaves the old credentials authoritative. Cancellation after a completed commit cannot undo that commit; the next authentication must use the newly committed credentials.

The recovery copy contains old ciphertext, not a plaintext export or a raw key. It can require the previous password/key; it is not a portable backup or an automatic credential rollback. AtomicFile/read-back is not a guarantee against every filesystem, power-loss or hardware failure. Legacy SHA-256 verifier upgrades are auth-only, restricted to a successfully authenticated KeyStore-mode vault; they cannot rewrite a password vault's credentials without re-encryption.

## Experimental hardware keys

The OATH path reads codes from a connected compatible key and can explicitly copy a vault TOTP or
HOTP secret to it. It checks for an existing matching hardware credential ID before the write and
never deletes the app entry. A canceled or interrupted write may already have reached the key;
HOTP calculation also advances its counter on the key. The user must inspect uncertain outcomes
and not treat the app and key HOTP counters as synchronized. Key accounts are not included in
app backups. OATH provisioning transmits the secret to the selected USB/NFC device; trust the key
and the physical connection. An optional touch requirement depends on the key's support.

For password-authenticated, password-encrypted vaults, enrollment requests a FIDO2 credential
with user verification and PRF/hmac-secret. A locally generated salt selects the PRF input, and
HMAC-SHA256 domain-separates its 32-byte output into an AES-GCM wrapping key. The authenticated
header contains the version, bounded credential ID, salt and nonce; the preferences store contains
only that header and the wrapped existing vault key, not the PRF output or app password. Unlock
requires the registered credential and successful authenticated unwrap, then checks that the
result actually opens the vault before a generation-bound, one-use key handoff. No key goes in an
Intent. Metadata rekey clears the wrapper in the same preference commit; reset clears it before
file deletion. One local key shortcut is supported at a time; uninstall/private-data loss removes
it, and a non-exportable legacy Android Keystore key cannot be wrapped.

The app password remains an alternative: this is **not mandatory two-factor protection**. A key
unlock does not reveal the app password or derive its separate backup key. Change-triggered
login-password backups remain pending until a subsequent password unlock. Workers discard late
results on cancellation or session revocation; FIDO commands are also sent a cancellation signal.
Cancellation cannot necessarily retract a hardware command already sent, and memory wiping is
best-effort. USB/NFC permissions, key PIN attempt limits, firmware, Android lifecycle and real
device behavior remain important. The native Nitrokey Pro OTP protocol is not implemented, and
FIDO-only devices do not necessarily support OATH. See the README for setup and limitations.

## Backup lifecycle

The source manifest opts out of platform cloud backup and device transfer with `allowBackup=false`, no backup agent registration, and explicit cloud/device-transfer/full-backup exclusions. The retained unregistered legacy agent registers no helpers and refuses restore callbacks; it cannot receive platform callbacks without being registered. Old platform restores are intentionally unsupported. Verify the merged, packaged manifest and behavior on target devices as release checks. Maintain and test portable password-encrypted backups before upgrading or changing devices/signing identities.

Automatic backup is opt-in, requires a folder, and offers **New entries** or **Any edits**. It snapshots only after an eligible successful change, comparing canonical entry data to suppress no-op edits. Changed imports are included in either mode; HOTP counter changes are included in **Any edits**. Usage statistics and manual reordering do not trigger snapshots. A nonsecret pending marker is staged before the vault write and cleared after a completed export; its optional HMAC of the prior vault contents is keyed with a domain-separated vault key. It detects an interrupted uncommitted write without storing entries or passwords. A later unlock retries a pending committed change; multiple pending changes coalesce into the current vault. A reversion to the prior content can avoid a retry only when no older snapshot is in flight or completed in the meantime; a successful overlapping older export clears that optimization so the newer state is retried. If a legacy vault key is non-exportable, the vault key changes, or overlapping exports finish out of order, an ambiguous retry can create an extra snapshot. Preference-commit failures are reported where a UI callback exists; a failed durable marker or a crash between provider completion and marker clearing can prevent or duplicate a retry. Provider delivery and private preference updates are not one atomic transaction.

For new installations, password login defaults to **Use app password for encrypted backups**. A successful password login or setup derives a separate 256-bit backup key with Argon2id v1.3 (65,536 KiB memory, 3 iterations, 4 lanes, and a fresh random 16-byte salt). The login password is not persisted. Only the derived key and salt are held in the unlocked session; key handoffs and task leases are generation- and credential-revision-bound, and owned byte arrays are cleared best-effort. A fresh 12-byte AES-GCM nonce is generated for each snapshot, with at most 65,536 encryptions under that session key; its random-nonce collision bound is approximately 2^-65. Exhausting the cap requires another password unlock. Snapshots use the versioned Argon2id `["OOTP"][0x01][memoryKiB][iterations][parallelism][salt][nonce + ciphertext/tag]` framing and restore with the app password (legacy PBKDF2 `[iterations][salt][nonce + ciphertext/tag]` backups also continue to restore); manual password-encrypted exports use the same key when available, otherwise prompt for a password. PIN and device authentication never derive this backup key. Password-based vault and backup paths do not require Android KeyStore; older KeyStore-backed vaults continue to require it for access or migration.

An existing separate backup password remains selected unless the user opts into login-password backups. That legacy automatic path stores its separate password encrypted with an Android KeyStore key; manual password-encrypted backups remain available. A much older plaintext backup-password preference is normally migrated into KeyStore; if migration fails, it remains on the device and the legacy mode remains selected. Switching to app-password mode then asks for confirmation before removing that old stored copy; the user must retain the original password for old files. Restoring an encrypted file prompts for its actual password. Password changes affect future login-password backups only: old snapshots still require their original passwords and can retain removed accounts. A strong unique passphrase is important because anyone with an encrypted file can make offline guesses. Session memory, managed strings and provider buffers cannot be reliably erased, and a compromised device can expose secrets.

Automatic exports request new UUID-named documents, even if the old date/time naming option is off. Completed backups are not pruned or overwritten; failed newly created documents are deleted best-effort. Overlapping exports can finish out of order, so a provider's last-modified ordering does not necessarily identify the newest vault state; inspect or test backups before choosing one to restore. Optional same-signature broadcasts only retry pending changes in the legacy separate-password/KeyStore-vault mode. Unique WorkManager work and a one-minute enqueue throttle coalesce requests; the worker rechecks configuration and pending state. Storage providers are not atomic or inherently trustworthy: a failed user-selected export may leave partial data, and a hostile provider can ignore delete requests or retain bytes already received. Panic disables automatic backups, cancels pending unique work, revokes the session and performs the requested wipe under mutation locks; it cannot recall bytes already exported.

## FairEmail backup compatibility exception

`EmailMaterial.decryptFairEmailBackup` (JVM) and shared `FairEmailImport` with the Kotlin/Native
`AppleFairEmailTransport` (iOS) read two password-protected FairEmail wire formats:

| Format | Framing | KDF | Cipher | Integrity |
| --- | --- | --- | --- | --- |
| FairEmail v0 | headerless: 16-byte salt, 16-byte IV, ciphertext | PBKDF2-HMAC-SHA1, 65,536 iterations, 256-bit key | AES-256-CBC/PKCS5Padding | **None** |
| FairEmail v1 | `___FairEmail___` + version byte `1`, 16-byte salt, 12-byte IV, ciphertext/tag | PBKDF2-HMAC-SHA512, 120,000 iterations, 256-bit key | AES-256-GCM, 128-bit tag | Authenticated |

The v0 reader is a deliberate compatibility exception, not an approved construction for new data.
Upstream FairEmail still selects `version = 0` in its password-protected export writer at commit
[`13403d91902ded9ee4c586ceb602e2332c469373`](https://github.com/M66B/FairEmail/blob/13403d91902ded9ee4c586ceb602e2332c469373/app/src/main/java/eu/faircode/email/FragmentOptionsBackup.java)
(`FragmentOptionsBackup.java`, export path). Removing the CBC reader, or silently replacing its
transformation with GCM, would break imports from that current upstream writer. The exception is
therefore kept read-only and isolated in `EmailMaterial.legacyFairEmailCipher`; the CodeQL
`java/weak-cryptographic-algorithm` suppression is local to that cipher factory. Version 1 continues
to use AES-GCM, and OfflineOTP's own vault and `.json.aes` backups do not use this exception.

Residual risk: v0 ciphertext is malleable and has no authentication tag. Padding checks, UTF-8
validation, JSON parsing, and account-field validation can reject many corrupt files, but they do
not prove that a v0 file was produced by someone who knows the password or that its plaintext was
not modified. Import v0 files only from a trusted source, keep the original backup until the imported
accounts have been verified, and prefer a v1/authenticated export when the producing FairEmail build
offers one. A wrong password or damaged v0 file is reported as a failed import; the UI does not expose
JCA padding details. This is a local, user-initiated import path, not a network decryption oracle.

Regression coverage pins the upstream-compatible v0 bytes with an independent known-answer fixture
(Python `hashlib.pbkdf2_hmac` plus OpenSSL, not the Kotlin reader), exercises v0/v1 round trips, and
checks that v1 rejects wrong passwords, ciphertext/tag tampering, unsupported versions, truncation,
and missing passwords. Retire the exception only after upstream stops writing v0 and the supported
FairEmail versions no longer require it, or after an explicit product decision accepts breaking those
imports.

The iOS reader now uses `cryptography-provider-openssl3-prebuilt:0.6.0` for PBKDF2
and AES, not Swift crypto or private CommonCrypto GCM symbols. It is a read-only
provider operation; no new CBC writer was introduced. The existing JVM exception
above remains localized to its legacy factory. Kotlin/Native uses zlib to validate
the gzip header, deflate stream and trailer under an 8 MiB plaintext ceiling. It
rejects truncation, CRC errors, trailing bytes and concatenated members rather than
silently consuming only the first member as the former Swift reader did.

Owned password-encoding, derived-key, ciphertext-copy, decrypted and inflated
buffers are cleared on exit. Immutable password/JSON strings and crypto-provider
internal key copies are not claimed to be physically erasable. Common ownership
and independent JCA fixture tests passed; the added Apple provider/link/inflater
simulator tests still require execution on an Apple runner.

## Historical regression evidence and follow-up

The counts and environment limits below are implementation-time snapshots, not the
current platform status. The user later reported non-iOS verification; iOS remains
build-blocked. See [current status](shared-ui-migration-status.md).

The Python suite checks the signature-bound manifest policy, backup-disable policy, source
exclusion rules, build-input provenance, and independent-build comparison logic. The host JVM
suite covers input/header limits, parser/document rules, crypto derivation and wrapping, portable
AES-GCM (NIST vector), and current-format encrypted-backup round trips and tamper rejection. The
sandbox checks process-session handoffs against stand-ins. Instrumentation sources cover platform
paths: app context and private storage, `IntroScreenActivity` launch, RFC TOTP/HOTP vectors, entry URI/document round
trips, Android AES-GCM tamper rejection, a real generated QR image for the reported CCP URI, an
AndroidKeyStore wrap/read/delete cycle, and the database round trip. The sandbox's fake SAF resolver
also exercises the actual encrypted backup writer and content-URI read path; it is not a substitute
for Drive, Work Profile, or OEM document-provider testing.

The independent-UID `security-test-client` module and the larger interop suites described in
earlier revisions are not part of this checkout. IPC authorization is pinned by the
signature-permission manifest policy checks; the remaining instrumentation suite still needs
device execution.

For the 2026-10-26 backup changes, local checks ran 170 Python tests (2 skipped) and passed 160 host
JVM tests and 132 sandbox checks; 15 instrumentation sources compiled against stand-ins. These cover
login-key framing, credential/session revocation, pending markers and fake-provider exports. The
new password-unlock, setup, credential-change and private-file retry tests were not run
in that sandbox. The user subsequently reported non-iOS platform verification; see
[current status](shared-ui-migration-status.md). That report is not an independent security audit.

After the Google migration-import changes, 174 Python tests ran (2 skipped), 173 host JVM tests and
135 sandbox checks passed, and 16 instrumentation sources compiled against stand-ins. The coverage
includes multi-code collection, session cleanup, duplicate handling, invalid input and rejected
writes. No Android instrumentation, Gradle build, lint or packaged-manifest inspection was run.

The 2026-10-27 review passed 181 Python tests, 177 host JVM tests and 149 sandbox checks;
16 instrumentation sources compiled against stand-ins but were not executed on Android. The hardware
Kotlin sources also passed a frontend signature check against YubiKit 3.2.1 Java sources and an
unofficial API 36 stub, using a temporary activity scaffold. These checks do not replace a Gradle
build, lint, packaged-manifest inspection, physical-key interoperability or lifecycle testing.

Local validation on 2026-10-22: the Python suite passed 113 tests (9 PyYAML-gated tests skipped),
`scripts/run-jvm-tests.sh` passed 138 JVM tests, `scripts/kotlin-sandbox/run.sh` passed 102 checks,
and `compile-android-tests.sh` type-checked all seven instrumentation sources against stand-ins.
This is not validation against AGP, real Android APIs or a device. The Gradle wrapper was attempted
but could not download Gradle from `services.gradle.org` under this sandbox's outbound-host policy;
no Android SDK/emulator was installed in that environment. At that point the last green API 28/36
CI run was on the base commit; see the [later issue #39 record](andotp-carryover-issue-pass-2026-10-19.md)
for subsequent verification. Both-flavor Gradle builds, lint, packaged manifest/resource inspection,
API 28/36 emulator runs, and reproducibility comparisons remain release checks. GitHub Actions
workflows are no longer configured. OEM restore
behavior, actual TalkBack traversal, cloud/work-profile provider grants, external OpenPGP behavior,
and UI/process-death/rotation flows need device or provider testing.

This work does not defend against a rooted device, compromised signing key, malicious user-selected OpenPGP/storage provider, privileged accessibility tooling, clipboard/token sharing chosen by the user, or arbitrary same-signer code. The production app must continue to have no `INTERNET` permission; external providers can have their own network access. Reviewed dependency locks/checksums and an archived/digest-pinned release toolchain remain separate supply-chain follow-up work.

### Active Apple crypto cutover (chunk 8)

Production vault, backup and key-wrapper primitive operations now delegate to the shared Kotlin
crypto engine with an explicit provider dependency, not a global registry or Swift fallback.
Argon2id uses the shared RFC implementation; Apple PBKDF2/AES-GCM/SHA-256 use the maintained
OpenSSL3 provider, and HMAC/entropy are Kotlin/Native platform calls. Shared tests exercise existing
wire-format fixtures, invalid/tampered inputs, credential splitting and transfer-buffer cleanup.
Swift cryptographic algorithm implementations have been removed. Apple provider tests exist but
have not run here; no native execution or physical-wipe guarantee follows from the JVM checks.

Chunk 9 moves candidate/current authentication, exact-byte rollback preservation, verified promotion
and authenticated restore into a common persistence executor. Uncertain writes quarantine the owner;
no blind rollback or repeated mutation is allowed. Kotlin/Native uses bounded non-symlink descriptor
reads and private same-directory staging with file/directory sync, rename and verified readback.
Unexplained staging artifacts are preserved and block writes. Settings are still compatibility metadata,
not a multi-file atomic transaction: portable headers remain password-recovery authority. Native
compilation, Swift bridge, Apple file protection and device durability still need Apple CI validation;
host fault-injection coverage does not establish power-loss durability or cross-process locking.

Automatic-backup service execution now requires exclusive private ciphertext creation and exact
readback before pruning. Common Kotlin checks work revocation before creation and each deletion;
uncertain writes/readback failures preserve existing files and any output rather than guessing at
cleanup. Kotlin/Native applies complete file protection before writing, avoids managed-file symlink
reads, syncs writes, and only removes recognized regular backup names. A newly verified output is
protected against clock-rollback retention. Cancellation cannot retract an OS operation already in
progress, and coordination is not a cross-process atomic transaction. Apple protection/durability and
provider behavior need real native testing; desktop fault-injection tests are not proof of either.

Biometric shortcut service execution moved from Swift to Kotlin/Native. The existing item remains
service/account-scoped, WhenUnlockedThisDeviceOnly, biometric-current-set protected and explicitly
nonsynchronizable; device-passcode fallback is not requested. The authenticated LAContext is reused
for the Keychain read and invalidated afterwards. Invalid accounts/keys fail closed, result type/length
are checked, and common-owned key deliveries are destroyed by the bridge. Mutable transfer copies are
cleared; immutable Apple/Swift copies are not claimed wipeable. Delete/add replacement is not atomic
and failure can cost the shortcut, not password recovery. Session-ticket checks remain mandatory in
the caller. Native compile, entitlement, enrollment-change and device-only guarantees require Apple
build/device validation; host policy tests and source checks do not prove those OS properties.

Saved automatic-backup credentials now use a common Kotlin ABP1 codec and verified-persistence service.
The existing domain-separated HMAC wrapping key, nonce/header AAD and ciphertext layout are unchanged.
Configuration validation and strict UTF8 decoding precede adoption; candidate authentication and exact
readback precede successful save acknowledgment. Wrong-key/corrupt/uncertain records are never deleted
as recovery. Pending staging files block replacement; explicit forget is restricted to the fixed regular
record, never a symlink. Mutable temporary secrets are cleared; immutable strings and OS copies are not
claimed wipeable. Bookmark access still belongs to the remaining Swift adapter. Native build, filesystem
and device evidence is still required; host tests do not establish power-loss or provider guarantees.

Automatic-backup bookmarks and scope grants now execute in Kotlin/Native. Absolute UTF8 path and
opaque bookmark bounds are checked; present invalid/stale bookmarks fail without stored-path fallback.
Native resolution returns the provider URL directly so grant metadata is retained. Scope release is
locked/idempotent and only balances successful starts; app-local URLs may legitimately deny a scoped
start. Detached workers retain the explicit scope owner until coordinated work ends, including after
disable. No Kotlin GC-finalizer timing is used. Native Foundation/Swift bridge, provider permission
revocation, restart and in-flight lifetime behavior still need Apple compilation/device validation.

Automatic-backup provider coordination now executes in Kotlin/Native, using the original capability
URL and the directory supplied by NSFileCoordinator's accessor. Common Kotlin checks admission around
the operation, enforces a single synchronous accessor, and requires both operation and coordinator
success. Errors after an accessor may leave ciphertext/retention effects but never authorize successful
publication, retries or rollback. A cancellation cannot retract OS effects already in progress. Native
provider redirection, grant lifetimes and coordination failures still need Apple build/device evidence;
common port tests establish control-flow behavior only.

Settings persistence now uses a common verified-snapshot publication gate with a Kotlin/Native plist
codec and atomic file writer. Unreadable existing files and uncertain writes block further mutation
on that owner; neither failure publishes candidate cache state or authorizes blind rollback/default
replacement. Exact readback precedes publication, and merges retain unmentioned native plist fields.
Batch imports propagate storage failure; nonthrowing legacy single-setting APIs remain a host error-
reporting limitation. This is not an atomic vault/settings transaction or cross-process conflict lock.
Apple type-fidelity, generated bridge, native filesystem/durability evidence remains outstanding.

## Release invariants (2026-12-10)

Three rules are pinned as absolute rather than conventional:

1. **No production source prints to a log, a console or a stack-trace sink.** `android.util.Log`,
   `System.out`/`System.err`, `println`, `print`, `printStackTrace`, `NSLog`, `os_log` and friends
   are all banned from production code — `scripts/tests/test_no_production_logs.py` fails the build
   on any occurrence in app, core, ui, ui-model, ui-foundation, desktop, desktop-compose,
   shared-domain and the iPhone sources. A fat-fingered future log line is a build failure, not a
   leak. The desktop's fatal-startup path reports through a plain AWT dialog instead of stderr, and
   the app carries no logging dependency to remove.
2. **The vault password floor is 8 characters** (`Constants.AUTH_MIN_PASSWORD_LENGTH`, mirrored in
   the iPhone's `InputPolicy.minVaultPasswordChars`). The bound is enforced at setup/change only;
   existing vaults keep their passwords. The error string is parameterized, so the message, the
   check and the iPhone all moved together.
3. **Runtime invariants cannot drift quietly.** `scripts/tests/test_app_security_invariants.py`
   pins: platform backup off with explicit transfer exclusions; no `<service>` or `<provider>`
   declared anywhere; the only receiver carries the signature `CONTROL_VAULT` permission; the only
   exported activity is the launcher/import surface; no cleartext-traffic or network-security-config
   opt-in; no `debuggable` anywhere; release signing stays v1 + v4. Rooting remains the user's
   choice and is not blocked — but nothing in the release grants root, or anything else, an extra
   foothold. The exported launcher and the signature-permission boundary are unchanged by all of
   this.

Supply-chain integrity for the release inputs is its own page: [supply-chain integrity](supply-chain-integrity.md).
