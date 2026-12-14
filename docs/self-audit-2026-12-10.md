# OfflineOTP self-audit — 2026-12-10

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

**What this is.** A security-focused review of this checkout, performed as part of the 2026-12-10
maintenance batch. **What this is not.** An independent or external audit, a certification, a
penetration test, a formal assessment, or a claim of fitness for any purpose. It was performed by
the AI coding agent that works on this repository, reading the tree and CI records and running the
offline guard suite. No third party reviewed any part of it; nothing here should be cited to a
third party as an independent finding. For a release that needs one, commission a real one —
and tell them this document exists, so they do not repeat what the guards already prove.

Measured against commit `44554ba` on branch `arena/bf20dedc-offlineotp` (branched from master
`8aa621eb`, which includes the merged #259 security pass). Offline guard suite at the time of this
writing: **1981 tests, 3 skipped — OK**. Verification boundary: no Gradle, Xcode, aapt or device was
run from the workspace that produced this document — the Kotlin/XML changes ride CI; the Swift kit
compile is unproven from here; no network fetch of any dependency was performed, so dependency
*bytes* were not verified anywhere.

## How to read the findings

Every row states what was examined, the evidence, and a verdict:
**clean** (checked, no issue found), **fixed** (issue found this batch, fixed on this branch — named
where), **open** (known, with the plan), or **note** (accepted/by design/observation).
No row claims coverage this audit did not perform; absent rows mean "not examined", not "safe".

## 1. Android components, manifest and permissions — clean

Evidence: `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/backup_rules.xml`,
`data_extraction_rules.xml`, `test_app_security_invariants.py`.

- No `INTERNET` permission anywhere. This is the single strongest fact about the app's exposure and
  it is pinned by `test_app_security_invariants.py`.
- The only exported components are the launcher (`MainActivity`), `PanicResponderActivity` and
  `EncryptedBackupBroadcastReceiver` — the latter two gated by the signature-level
  `${applicationId}.permission.CONTROL_VAULT`. Every other activity and the receiver path double-check
  their intent action at run time.
- `allowBackup="false"`; both backup-rule files exclude every domain; no `<service>` or
  `<provider>`; no cleartext-traffic opt-in; no `debuggable`; release signing v1+v4, keys only via
  CI secrets; `tools:ignore GoogleAppIndexingWarning` is cosmetic.
- `PanicResponderActivity` (guardianproject panic trigger) and the backup broadcast are the only
  outward IPC, both signature-gated — a different-signer app cannot reach them.

## 2. Code-execution and deserialization surfaces — clean

Evidence: repo-wide greps over `app`, `core`, `desktop`, `desktop-compose`, `shared-domain`, `ui`,
`ui/*`, `ios`.

- The one process spawn in production code is `desktop/.../DesktopQrCamera.kt`: explicit consent
  gate, regex-validated camera argument (`/dev/video[0-9]+`, `^[0-9]+$`, Windows refuses `:`/quotes),
  fixed argv, `-loglevel quiet`, 10-second hard deadline, bounded output read, no shell. This is a
  host-invoked helper, not a listener.
- No `ObjectInputStream`, `XMLDecoder`, `ScriptEngine`, `DexClassLoader`, `WebView`,
  `Preferences` deserialization or remote class loading anywhere in production source.
- XML: the only XML parser is the in-house bounded `PortableVectorDocument` (depth cap, operation
  caps; no external entities by construction — it never had them). The Android manifest and layouts
  are not parsed at runtime. Backup restore does not deserialize object graphs (portable JSON
  container with versioned KDF negotiation).
- Reflection use is confined to none in production paths; the lint gate (`TrustAllX509TrustManager`,
  `BadHostnameVerifier` as warnings-as-errors) forbids the classic TLS-accept-anything sinks.

## 3. Secrets at rest and key handling — clean, with recorded caveats

Evidence: `docs/vault-security-hardening.md`, `DatabaseHelper.kt`, `KeystoreHelper.kt`,
`SecretKeyWrapper.kt`, `ClipboardLease.kt`, `Credentials.kt`.

- The vault is AES-256-GCM over a staged, journaled write (pending file + `.new`/`.bak`), never
  plaintext at rest. Android preferences hold no vault secrets. Preferences export is a documented
  non-vault export (settings only); the automatic-backup configuration is itself
  vault-encrypted.
- New vaults derive with Argon2id v1.3 (64 MiB / 3 iterations / 4 lanes, 512-bit output split to
  key + verifier); backup password paths use the same construction; each snapshot salt/nonce is
  fresh. Legacy PBKDF2/128-bit vaults still open (recorded compatibility decision; KDF parameter
  bounds are validated before allocation, so a hostile file cannot request unbounded memory).
- Android KeyStore-backed keys remain supported for the legacy device-only vault and as an
  alternative wrapping; password-recovery paths do not depend on the keystore.
- Clipboard: sensitive flag (`EXTRA_IS_SENSITIVE`) + timed lease scrub; screenshot flag policy with
  a per-user toggle and an app-switcher rule.
- **New this branch (PR #260):** lone UTF-16 surrogates are rejected at credential creation and
  change — before this, a typed password with an unpaired unit encoded to U+FFFD in the KDF, and two
  different passwords could derive the same key. Unlock paths deliberately unchanged so vaults
  created with a broken password still open.

## 4. Deep links and external input — clean

Evidence: `MainActivity.checkIntent()`, `AndroidThemeDeviceTest` / compose device gates.

- `VIEW` intents for `otpauth://` and `otpauth-migration://` are **never applied silently**. An
  otpauth link is parsed and staged behind `showImportConfirmation` (issuer/label/parameters are
  spelled out before commit). A Google Authenticator migration link is staged into a batch
  collector, `MigrationBatchCollector`, and only installed after an explicit
  `showMigrationConfirmation` with a per-entry preview. Cancellation and completion both close and
  zero the staged payloads; the intent action is cleared after first evaluation so a stale intent
  cannot replay.
- `otpauth-migration://offline` is the app's own scheme for its printed QR flow; it goes through the
  same confirmation surfaces.
- The Android shell clears `intent.data` and `action` after handling; `onNewIntent` re-checks
  lock state and authentication before doing anything.

## 5. Outbound links and the About surface — clean

Evidence: `AboutLinkTrust.kt`, `AboutPageHost.kt`, `ComposeMain.kt` (desktop), `test_about_link_trust.py`.

- Every About link is gated by `AboutLinkTrust.isKnownLink` — an explicit allowlist of URLs.
  Anything else returns false and the host refuses to open it. The one `http://` entry
  (`http://fairuniversal.com`) is a recorded decision, not an oversight; the rest are `https`.
- F-Droid donation extras are admitted through the same gate by their shipping, which is the
  vetting (recorded in #254/#259 records).
- The in-app catalog is generated from `shared/about/content.json`; the guard suite checks the
  catalog resolves, so a wrong-button-broken-trust merge fails the build rather than shipping.

## 6. Network behavior — clean by construction

Evidence: `uses-permission` inventory, `test_app_security_invariants.py`, `gradle/ci-maven-mirror.init.gradle`.

- The Android app has no `INTERNET`. There is nothing to point at an attacker-controlled server.
  OS/provider behavior and explicitly opened links are out of scope of this claim.
- Gradle's CI mirror rewrites Maven Central fetches to Google's storage mirror, **by explicit opt-in
  flag only**, and the document states the trust decision plainly. Once `gradle/verification-metadata.xml`
  exists (see finding F1), the mirror becomes integrity-neutral: bytes are checked regardless of host.

## 7. Logging and telemetry — clean

Evidence: `test_no_production_logs.py`, `docs/no-logs-convention.md` (this branch).

- Zero production log sinks anywhere (11 `Log` calls + 7 stack-trace/print sites removed in #259).
  The convention now states the alternatives and the reviewer rule; the guard enforces the absence
  continuously. No analytics, no crash SDK, no attribution framework, no fingerprinting surface,
  noINTERNET, no ad IDs in the manifest or dependencies known to this review.

## 8. Supply chain and release inputs — partial (one honest gap)

Evidence: `scripts/check_build_inputs.py`, `scripts/tests/test_supply_chain.py`,
`gradle/dependency-inventory.gradle`, `gradle/wrapper/gradle-wrapper.properties`, workflows,
`docs/supply-chain-integrity.md`.

- The Gradle wrapper jar, scripts and distribution URL/hash are pinned; CI verifies them on every
  build before invoking Gradle. Repository set is allowlisted; the mirror is the one documented
  Google Central mirror; every CI action is a commit SHA with its version in a comment; no unhashed
  installs; no dynamic versions.
- **F1 (open):** dependency *bytes* are not verified yet — `gradle/verification-metadata.xml` does
  not exist. Versions are frozen, the fetch path is allowlisted, the mirror is deliberate, and the
  inventory now covers the AndroidTest classpaths (this branch) — but "right bytes" is not proven
  anywhere until the one documented networked command runs and the result is committed. This audit
  treats that as the single supply-chain gap and instructs no release to claim byte-integrity until
  it closes.
- `compose-validation` (device tier) is `workflow_dispatch`-only; the stale wizard device-test
  fixture on master (legacy constructor call + three-step expectations vs. the two-step wizard)
  compiled nowhere until this branch fixed it. **F3 (open):** wire the device tier to run at least
  on master merges or weekly; not changed here because which lanes run on every merge is a maintainer
  trade-off (runner minutes vs. regression visibility), not an audit decision.

## 9. Distribution, license and store posture — note

Evidence: `LICENSE.txt`, `README.md`, `fastlane/`, `docs/release-signing.md`.

- The license is the **OfflineOTP Custom Noncommercial License with Attribution and AI
  Restrictions** — noncommercial only; attribution mandatory; no AI copying/modification/training
  permitted. This is not OSI-approved open source, and the README says so. Store and distribution
  decisions (F-Droid inclusion, Play noncommercial policy) are product decisions this audit does not
  make.
- This branch refreshed the Play listing (`fastlane/`): legacy screenshots deleted, review-ready
  `title.txt` / `short_description.txt` / `full_description.txt` added, copy reviewed to claim only
  what this tree claims. **Play still requires screenshots**; none exist in this tree and none may be
  invented. The listing is a starting point for the maintainer's review, not a shipped release.

## 10. Findings register

| ID | Severity | Status | Summary |
| --- | --- | --- | --- |
| F1 | Moderate | open | Dependency bytes unverified until `gradle/verification-metadata.xml` is generated on a networked host and committed; one-command path documented (`./gradlew --write-verification-metadata sha256 writeDependencyInventory`), guard prevents a placeholder commit |
| F2 | Moderate | **fixed (PR #260)** | Lone surrogates collapsed at the KDF (key collision); iPhone first-run validation was a no-op; rekey floor 6 vs approved 8; backup export prompts missed the rejection; stale device fixture masked the two-step wizard; UTF-16 capability not stated |
| F3 | Low | open, maintainer decision | Device tier (`compose-validation`) never runs on push; wire it to master or weekly to close the blind spot that let F2's fixture go stale |
| F4 | Low | note | `http://fairuniversal.com` link — recorded decision; move to https when the site serves a valid cert; do not flip silently |
| F5 | Note | accepted | `isDeviceRooted()` heuristic is advisory and coarse (build-tag `test-keys`, known `su` paths; never executes a program; never blocks) — false positives/negatives expected; that is inherent to an advisory notice |
| F6 | Note | accepted | Preferences export is settings-only, not a vault backup; README/docs state it deliberately; keep the wording exact |
| F7 | Note | accepted | `minifyEnabled=false` in release builds — the source is already public; obfuscation would add cost without a security gain; record the decision rather than toggle it in a sweep |
| F8 | Note | accepted | The lint gate is a focused set (`NewApi`, `InlinedApi`, `TrustAllX509TrustManager`, `BadHostnameVerifier`), not a full project lint — expanding it is a deliberate maintainer step, not an audit's default gift |
| F9 | Note | accepted | Vault files written by older PBKDF2/128-bit builds still open (documented compatibility); the KDF bounds reject pathological parameters before allocation |
| F10 | Note | accepted | The `android:allowBackup=false` + dual-rule files mean no OS-level vault copy ever leaves the device; automatic backups are app-chosen destinations only; moving backup destinations is a user action, not a background side effect |

No Critical or High findings were recorded by this review. That is a statement about what this
review covered, not proof of absence — see the verification boundary above and the scope table at
the end.

## What this audit deliberately did not do

- No dynamic testing, fuzzing, fault injection, or recovery testing on a device or emulator.
- No network fetch of dependencies; dependency provenance above the version/allowlist level is F1.
- No physical hardware-key testing (NFC/USB OATH/FIDO2), no side-channel analysis, no timing
  analysis, no fault-injection against the KDF, no cold-boot or forensic property claims.
- No review of the AI-restricted license's enforceability, no Play Console policy compliance
  review, no trademark review.
- No measurement or screenshot was produced or invented; the store screenshots remain missing on
  purpose.
- Findings are single-reader (the agent) unless otherwise stated; none of them is corroborated by
  an independent party.

## If you are the maintainer

1. Run `./gradlew --write-verification-metadata sha256 writeDependencyInventory` on any networked
   host, inspect the result, commit it (F1). The daily CI then verifies bytes for free.
2. Decide F3 (device tier on master or weekly).
3. Review the three store text files and supply screenshots from a real build before any Play
   release; keep the copy honest — if a feature above loses a line in review, fix the copy, not the
   claim.
4. Commission an independent audit before any release that needs to claim one; hand them this
   document and the guard list (`python3 -m unittest discover -s scripts/tests`), which lets them
   spend their time on what the guards cannot see.
