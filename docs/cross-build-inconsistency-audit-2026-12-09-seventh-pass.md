# Seventh pass: what ships that nothing reads (2026-12-09)

> **Documentation status: historical review/plan.** Findings, paths, completion claims
> and test counts below apply to the revisions discussed, not necessarily this checkout.
> See [current status](shared-ui-migration-status.md) for validation limits and
> [SSHBoss import](sshboss-key-session-interchange.md) for the current backup contract.

Asked for: *"audit what inconsistencies exist in our codebase, ui, gui, and anything else that doesn't
need to be different per build."* This is the same question the sixth pass asked; the sixth pass's
findings were merged before this one was written (master @ `7234cbe`, PR #242).

Method: reading the tree — no Gradle build, no Kotlin/Native link, no Xcode. Every count below states
the rule it was measured with; counts move with any host edit. The fifth pass's findings were resolved
on the merged branch and are not re-reported; the fourth pass's findings (1 preference catalogues,
2 the 8 MiB/4 MiB iPhone guard, 3 the near-miss sentence queue, 4 the desktop thumbnail bound,
5 the `EntryListPolicy` bridge) are still the fourth pass's, in their own order.

## Findings, most valuable first

### 1. The iPhone kit ships public vocabulary nothing reads — and the guards cannot tell it from live code

Measured with one rule — a `public static let|var` in `ios/Sources/OfflineOTPKit/*.swift` whose name
has zero occurrences in any `ios/**/*.swift` outside its own declaration (comments are not in play:
`grep -w`):

**Forty-one public constants and static properties**, by file:

| File | Dead identifiers |
| --- | --- |
| `TokenCalculator.swift` | `totpDefaultPeriod`, `totpDefaultDigits`, `hotpInitialCounter`, `steamDefaultDigits`, `steamAlphabet` |
| `VaultCrypto.swift` | `halfBytes`, `argon2AuthDerivedBytes`, `minAuthIterations`, `minBackupIterations`, `maxBackupIterations`, `maxIterations` |
| `PreferencesSettings.swift` | `platformAndroid`, `platformDesktop`, `platformIos`, `maxKeys`, `maxStringChars`, `maxSetValues`, `sortModeKey`, `tagFunctionalityKey`, `backupAppendDateTimeKey`, `searchIncludesKey`, `selectedTagsKey`, `untaggedSelectedKey`, `quickUnlockKey`, `usedTokensShownKey`, `themeKey` |
| `EncryptedBackup.swift` | `formatVersionArgon2id`, `minArgon2Bytes`, `maxReadIterations` |
| `InputPolicy.swift` | `maxURIChars`, `maxImageDimension`, `maxImagePixels` |
| `VaultContainer.swift` | `maxPlaintextBytes` |
| `EntryUsage.swift` | `maxCounter` |
| `EmailCredentials.swift` | `maxCredentialChars`, `maxImportBytes`, `secretMask`, `maxIdentities` |
| `PasswordCsvExport.swift` | `fieldPassword` |
| `BackupRestore.swift` | `replaceSwitchDetail`, `restoreQuestion` |

Beside them, **one public function** — `EmailSettingsInput.withoutSecrets()`
(`EmailCredentials.swift:220`) — has zero method references anywhere including tests, and **five public
types** no path in the iOS trees references (declaration is the only hit):

* the whole `TokenCalculator` enum and its `TokenError` (its own file says "Transitional token
  vocabulary only. Shared Kotlin owns token generation." — nothing ever came to use it);
* `BoundedFileReader` (`BoundedFileReader.swift`, 21 lines) — a byte-bounding reader whose only
  callers are its own tests; the Android JVM builds use `core`'s `BoundedInputReader`, and the iPhone's
  file reads go through the Kotlin bridge;
* `JSONField` (`JSONValue.swift:105`), `EmailMaterial.Detail` (`EmailCredentials.swift:31`).

Five further constants exist **only for tests**: `PasswordVault.authMethod` (used in `GoldenCorpus`),
`VaultContainer.headerBytes`, `EncryptedBackup.minBytes`, `VaultCrypto.vaultKeyBytes`,
`BackupRestore.replaceSwitch`.

How they divide as fixtures vs. vocabulary: **thirty-three of the 42** are named by a Python guard —
`test_ios_constant_mirrors.py` (values it compares against Kotlin, or keeps name-only as "shape-only"
declarations) or `test_cross_build_second_pass.py` (`maxURIChars`, `maxImageDimension`,
`maxImagePixels`) or `test_ios_app.py` (`maxCounter`). **Eight are named by nothing**: `fieldPassword`
(`PasswordCsvExport.swift:31`), `maxCredentialChars` (`EmailCredentials.swift:7`), `maxImportBytes`
(`EmailCredentials.swift:8`), `secretMask` (`EmailCredentials.swift:9`), `maxIdentities`
(`EmailCredentials.swift:186`), `withoutSecrets` (`:220`), `replaceSwitchDetail`
(`BackupRestore.swift:81`), `restoreQuestion` (`BackupRestore.swift:82`). The guard's docstring claims
it "fails on a new mirrored constant that nobody mapped" — true, but this is its limit: a mapped
fixture and a live constant are indistinguishable to it, and the product is that a shipped library
carries forty-odd values no code reads, on the build that cannot be type-checked here.

`maxImportBytes = 8 * 1024 * 1024` is additionally the dead twin of the fourth pass's finding 2 (the
iPhone's 8 MiB guard in front of the 4 MiB Thunderbird codec) — recorded there, and its deletion here
removes one of the two occurrences; the App-side guard the fourth pass measures is untouched. Its
presence twice was one class of problem, not two.

Why this does not need to be per-build: nothing about an iPhone build wants vocabulary no path reads.
And the mirror *mechanism* is not the target — GitHub-pinned mirrors of Kotlin constants (`InputPolicy`,
the KDF set, the vault magic) are justified because Swift cannot see the Kotlin declarations; the
target is that **nobody ever decided these 42 should be read**, and the guards inherited them.

**Fixed on this branch (2026-12-09, after this pass was approved).** The dead types and the 41 dead
constants are deleted, the mirror guards shrink to the mapped-and-read set
(`test_ios_constant_mirrors.py` drops the unmapped fixtures and the `TokenCalculator` mirror wholesale;
`test_cross_build_second_pass.py` drops `maxURIChars` and the two image-bound numbers; `test_ios_app.py`
and `test_otp_timing.py` drop the `maxCounter` pin and the kit-copy drift test), and
`BoundedFileReaderTests.swift` is deleted with `BoundedFileReader.swift`. One extra identifier went
with them, named here so the approval's scope is auditable: `PreferencesExport.maxBytes` — it was not
on this pass's dead list because `BoundedFileReader.swift` carried bare-token `maxBytes` hits at
measurement time; once that file was deleted per the approved approach, nothing in `ios/` referenced
`maxBytes` at all, and keeping it would have left exactly the vocabulary-nothing-reads this finding
names. `PreferencesExport.format`/`version` stay: the bare token `format`/`version` still appears in
live `ios/` code, so they were never dead by the measured rule.

### 2. Three dead privates in the JVM layers

`core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/LinScpCredentials.kt:1084` —
`private fun unescapeIniValue`, zero callers (the live path uses `unescapeComposeSecret`/the Kotlin
delegees). `core/.../PasswordCsvExport.kt:48` — `private val REQUIRED`, zero references.
`core/.../PasswordMaterial.kt:7` — `private const val MAGIC = 0x50574431 // PWD1`, zero references;
the password path delegates to `CredentialMaterialCodec`, which states its own magic. All three are
private in one file or module, so the detector is exact: decl is the only hit.

**Fixed on this branch (2026-12-09, after this pass was approved).** All three are deleted; the one
Kotlin comment that pointed readers at the deleted Swift mirror was reworded to describe the iOS key
without naming it.

Same class of problem as finding 1 on the JVM side, smaller, and the tree regretted the same shape
twice before (`trySaveTheme`, `QrCodeImage.render`, both deleted in the sixth pass).

## What this pass measured as consistent (so the next pass does not re-measure)

* **CI pins are honest.** All ten unique action pins were verified online against their tags
  (`git ls-remote --tags`, annotated tags resolved with `^{}`): `actions/checkout` 3d3c42e = v7.0.1,
  `setup-java` d1374f8 = v6.3.0, `setup-python` 6d4fd22 = v7.1.0, `upload-artifact` cf430e0 = v7.0.2,
  `cache` 55cc834 = v6.1.0, `android-emulator-runner` a421e43 = v2.38.0,
  `android-actions/setup-android` be39fa8 = v4.0.4, `gradle/actions/setup-gradle` 8da46b5 = v6.4.1.
  Every SHA resolves to its annotated tag; every comment matches. Debian/Windows/macOS write the same
  `hash  name` checksum line; all three name artifacts `OfflineOTP-<os>-<arch>`; all three publish
  `SHA256SUMS.txt` with the reviewed pin; Windows/macOS keep `archive: false` with single-file uploads.
* **Toolchain is one toolchain.** `jvmTarget 11` in all nine modules; Kotlin 2.4.21 (plugin + stdlib)
  everywhere; CI on JDK 17; zxing 3.5.4 on both the phone (embedded) and the desktop;
  `Package.swift` (`.iOS(.v17)`) matches `project.yml` (`IPHONEOS_DEPLOYMENT_TARGET: 17.0`); no
  duplicated package pins — `Package.swift` carries none, `project.yml` carries both revisions once.
* **Host GUI literals are gone.** Exactly two `.dp` literals exist in any host — the desktop's
  `rememberWindowState(width = 520.dp, height = 820.dp)` window size — zero in `app`, zero
  `Color(0x…)` literals anywhere in the three hosts, and the QR display contract stayed uniform
  (shared `QrCodeDialog`, 220.dp, host-supplied matrix) since the sixth pass.
* **The transient notice lifetime** is one number everywhere: `SharedFeedback.DURATION_MS`, read by
  the four Android hosts, the desktop (`ComposeMain.kt`) and the iPhone (via `durationSeconds`).
* **Every Android component in the manifest is wired.** `HardwareUnlockActivity` ← `AuthenticateActivity:203`,
  `HardwareKeyActivity` ← `SettingsActivity:268`, `SecureCaptureActivity` ← `MainActivity:201`,
  `IntroScreenActivity` ← `MainActivity:212`, plus `BackupActivity`, `SettingsActivity`,
  `PanicResponderActivity` from the second pass's audit. Nothing dormant survived the sixth pass's
  `preferences_special` deletion on the Android side.
* **The 24 identical literals across Android's XML catalogues** (`strings_compose.xml` ↔
  `strings_main.xml`/`strings_settings.xml`/`strings_backup.xml`/… — e.g. `Cancel`, `Save`, `Settings`,
  `Password`, `Saving…` ×4) are the deliberate Compose-face / legacy-face split: the Compose catalogue
  is the Android face of the shared wording catalogue (`translation-coverage.md` records that seven
  `compose_*` names are translated in all 30 locale directories and the rest ride the English fallback
  by decision). Unifying keys would force the Compose face to inherit legacy fallbacks and silently
  change what the Compose surface translates; the duplication is a decision with a number, not drift.
* `AppDelegate.swift` is `@main` — its lone textual occurrence is the point, not dead code.

## Not an inconsistency

* **Swift mirrors of Kotlin constants** — `InputPolicy.swift`, the KDF set, the vault magic, the export
  names: Swift cannot read the declarations; the copies are guarded (`test_cross_build_second_pass.py`,
  `test_ios_constant_mirrors.py`, `test_ios_plan.py`). The mechanism is justified; finding 1 is about
  the subset no code reads.
* **`settings-feature-parity` `theme` row** — re-anchored in the sixth pass; the desktop and iPhone
  honor a stored `ui_theme` and expose no control; the decision (`needs-decision`) is recorded there.
* **The Compose vs XML split on Android** — see the consistent list; it is recorded in
  `docs/translation-coverage.md`, not a dedupe target.
* **Per-platform storage formats, packaging, permissions** — unchanged standings from the second
  through sixth passes.

## What this pass does not claim

* **No compile.** Everything above is a text measurement of the tree at `7234cbe`. The
  `grep -w`-over-`ios/` rule counts textual references; there is no reflection into these in Swift, but
  the measurement is a scan, not a proof, and the Swift toolchain here does not exist.
* **The guards do not prove the Swift is right** — they compare Swift text to Kotlin text. Delete the
  fixture vocabulary and the guards' meaning narrows to "the copies agree", which is the property the
  mirror was invented to hold.
* **Pin verification** fetched tag/sha mappings, not artifacts — it proves the comment names the commit
  the tag names, nothing more.
* **No claim that the Android XML split is permanent** — it is a recorded decision with a recorded
  translation slice; revisit when that slice lands.
* **Fifth-pass and fourth-pass lists are not re-litigated** — the fifth is resolved; the fourth is
  queued, unchanged, including its finding 2 whose twin appears here.

## Status

| Finding | State | Held by |
| --- | --- | --- |
| 1 (dead iPhone kit vocabulary) | fixed on this branch | this document; audit trail in git log |
| 2 (three dead JVM privates) | fixed on this branch | this document; audit trail in git log |

Guard suite at `7234cbe` (the measurement): **1896 tests**, 3 skipped. Guard suite after the fix:
**1895 tests**, 3 skipped (`python3 -m unittest discover -s scripts/tests` under a pyyaml interpreter;
the Swift-kit drift test went with the kit vocabulary it pinned). No compile was claimed by this
pass; the deletions narrow the Swift mirror to what the guards still map, nothing more. iPhone
confirmation can only come from the user-dispatched `ios.yml` run.

## What remains

1. **The fourth-pass queue, unchanged**, in order: the near-miss sentence decisions (3), the iPhone
   8 MiB guard (2), the preference-vocabulary catalogues (1), the desktop thumbnail bound (4), the
   `EntryListPolicy` bridge (5).
2. **The earlier pending confirmations** — appearance row still unproven under real Compose; the
   `ios.yml` dispatch confirming build #213 and the sixth-pass iPhone edits, now also covering this
   pass's deletions; the `theme` row decision.
