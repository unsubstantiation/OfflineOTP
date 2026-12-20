# `:core` → `:jvm-adapters` inventory and dispositions (B1, B4)

Generated from the tree on 2026-12-20. Classes:

- **facade** — thin `@JvmStatic` wrapper over `:shared-domain` kept for the JVM/Android call sites; moves verbatim (package unchanged) to `:jvm-adapters` in B4; the wrapper itself is dismantled later by D1/E slices if/when call sites repoint.
- **jvm-adapter** — genuine JVM-only code (org.json, JCA, YubiKit, commons-codec); moves verbatim to `:jvm-adapters` in B4.
- **kotlin-candidate** — no JVM marker found; none qualify for porting to commonMain: all are already façades, or depend transitively on the JVM-bound roots (`Database/Entry*` for org.json, `Utilities/SessionContracts` for the JCA `SecretKey`, `Tasks/TaskContracts` for `JvmOperationLock`).
- measured JVM roots (org.json / JCA / YubiKit / java.io plumbing): `Database/Entry.kt`, `Database/EntryJson.kt`, `Database/EntryList.kt`, `Database/VaultJson.kt`, `Utilities/SessionContracts.kt`, `Tasks/TaskContracts.kt`.

**UPDATE (B2 landed):** the 5 alias files are **deleted**, not reclassified. Every `typealias` that pinned a `:shared-domain` symbol into `:core` is gone; all call sites import the `domain.*` owner directly. `Utilities/Blake2b.kt` no longer exists; the `OtpParseResult`/`SessionContracts`/`VaultContracts`/`View/SshCopyPolicy` rows below now describe only the real classes those files always held. `scripts/kotlin-sandbox/run.sh` no longer compiles a `:core` Blake2b source, and `test_shared_crypto_engine.py`, `test_shared_entry_metadata.py`, `test_android_ssh_copy.py` assert the aliases' absence.


Measured on 76 `:core` main files (7,815 LOC), not the 142/15,701 plan baseline (that count includes tests/androidTest fixtures and this inventory covers `src/main/kotlin` only).

| File | Lines | Class | Markers | Non-core file mentions |
| --- | --- | --- | --- | --- |
| `com/fairuniversal/offlineotp/Database/Entry.kt` | 901 | jvm-adapter | org.json, org.apache.commons, java.util, java.nio | 628 |
| `com/fairuniversal/offlineotp/Database/EntryDraft.kt` | 114 | facade | shared-domain | 73 |
| `com/fairuniversal/offlineotp/Database/EntryJson.kt` | 346 | jvm-adapter | org.json, org.apache.commons, java.util | 49 |
| `com/fairuniversal/offlineotp/Database/EntryJsonResult.kt` | 127 | kotlin-candidate |  | 2 |
| `com/fairuniversal/offlineotp/Database/EntryList.kt` | 124 | jvm-adapter | java.util | 67 |
| `com/fairuniversal/offlineotp/Database/VaultJson.kt` | 73 | jvm-adapter | org.json, java.util | 29 |
| `com/fairuniversal/offlineotp/Tasks/AuthenticationOutcome.kt` | 17 | kotlin-candidate |  | 11 |
| `com/fairuniversal/offlineotp/Tasks/TaskContracts.kt` | 15 | kotlin-candidate |  | 3 |
| `com/fairuniversal/offlineotp/Utilities/Argon2id.kt` | 52 | jvm-adapter | java.util | 64 |
| `com/fairuniversal/offlineotp/Utilities/AuthenticationResultPolicy.kt` | 9 | facade | shared-domain | 6 |
| `com/fairuniversal/offlineotp/Utilities/AutomaticBackupCredentialCodec.kt` | 62 | jvm-adapter | org.json, javax.crypto, java.security | 13 |
| `com/fairuniversal/offlineotp/Utilities/BackupFileNames.kt` | 33 | jvm-adapter | java.util, java.text | 11 |
| `com/fairuniversal/offlineotp/Utilities/BackupRetention.kt` | 77 | jvm-adapter | java.util | 27 |
| `com/fairuniversal/offlineotp/Utilities/BackupScreenOffPolicy.kt` | 20 | kotlin-candidate |  | 4 |
| `com/fairuniversal/offlineotp/Utilities/BoundedInputReader.kt` | 46 | jvm-adapter | java.io | 24 |
| `com/fairuniversal/offlineotp/Utilities/BoundedOutput.kt` | 31 | jvm-adapter | java.io | 2 |
| `com/fairuniversal/offlineotp/Utilities/BrowserPasswordCsv.kt` | 36 | facade | shared-domain | 21 |
| `com/fairuniversal/offlineotp/Utilities/Constants.kt` | 180 | facade | shared-domain | 149 |
| `com/fairuniversal/offlineotp/Utilities/CredentialPolicy.kt` | 15 | facade | shared-domain | 14 |
| `com/fairuniversal/offlineotp/Utilities/CryptoPrimitives.kt` | 270 | jvm-adapter | javax.crypto, java.util, java.security | 37 |
| `com/fairuniversal/offlineotp/Utilities/EmailEditInput.kt` | 76 | jvm-adapter | org.json | 15 |
| `com/fairuniversal/offlineotp/Utilities/EmailMaterial.kt` | 489 | jvm-adapter | org.json, javax.crypto, java.io, java.util, java.nio | 49 |
| `com/fairuniversal/offlineotp/Utilities/EmailSettingsInput.kt` | 173 | jvm-adapter | org.json, java.util | 16 |
| `com/fairuniversal/offlineotp/Utilities/EncryptedBackupCodec.kt` | 93 | jvm-adapter | javax.crypto | 34 |
| `com/fairuniversal/offlineotp/Utilities/EncryptedBackupHeader.kt` | 100 | jvm-adapter | javax.crypto | 19 |
| `com/fairuniversal/offlineotp/Utilities/EntryMetadataDetails.kt` | 37 | facade | shared-domain | 8 |
| `com/fairuniversal/offlineotp/Utilities/EntryUsage.kt` | 65 | facade | shared-domain | 25 |
| `com/fairuniversal/offlineotp/Utilities/ExpiringClipboard.kt` | 83 | facade | shared-domain | 15 |
| `com/fairuniversal/offlineotp/Utilities/GoogleAuthenticatorMigration.kt` | 103 | jvm-adapter | java.util | 15 |
| `com/fairuniversal/offlineotp/Utilities/HardwareFidoClient.kt` | 82 | jvm-adapter | com.yubico, java.util, java.security | 10 |
| `com/fairuniversal/offlineotp/Utilities/HardwareOathClient.kt` | 158 | jvm-adapter | com.yubico, java.nio | 20 |
| `com/fairuniversal/offlineotp/Utilities/HardwareUnlockEnvelope.kt` | 39 | jvm-adapter | java.security | 42 |
| `com/fairuniversal/offlineotp/Utilities/ImportBatch.kt` | 32 | kotlin-candidate |  | 2 |
| `com/fairuniversal/offlineotp/Utilities/InputPolicy.kt` | 70 | facade | shared-domain | 59 |
| `com/fairuniversal/offlineotp/Utilities/JvmOperationLock.kt` | 18 | jvm-adapter | java.util | 31 |
| `com/fairuniversal/offlineotp/Utilities/JvmVaultCryptoPrimitives.kt` | 48 | jvm-adapter | javax.crypto, java.security | 11 |
| `com/fairuniversal/offlineotp/Utilities/LoginBackupKey.kt` | 93 | jvm-adapter | javax.crypto | 9 |
| `com/fairuniversal/offlineotp/Utilities/OtpParseResult.kt` | 84 | facade | shared-domain | 6 |
| `com/fairuniversal/offlineotp/Utilities/OtpUriParser.kt` | 16 | facade | shared-domain | 6 |
| `com/fairuniversal/offlineotp/Utilities/PasswordCsvExport.kt` | 209 | jvm-adapter | java.util | 35 |
| `com/fairuniversal/offlineotp/Utilities/PasswordImport.kt` | 18 | kotlin-candidate |  | 47 |
| `com/fairuniversal/offlineotp/Utilities/PasswordMaterial.kt` | 27 | facade | shared-domain | 17 |
| `com/fairuniversal/offlineotp/Utilities/PasswordVault.kt` | 239 | jvm-adapter | javax.crypto, java.io, java.util | 46 |
| `com/fairuniversal/offlineotp/Utilities/PendingEntryImport.kt` | 29 | facade | shared-domain | 5 |
| `com/fairuniversal/offlineotp/Utilities/PendingMigrationImport.kt` | 30 | facade | shared-domain | 14 |
| `com/fairuniversal/offlineotp/Utilities/PreferenceTokens.kt` | 32 | kotlin-candidate |  | 6 |
| `com/fairuniversal/offlineotp/Utilities/PreferencesExport.kt` | 589 | jvm-adapter | org.json, java.nio | 79 |
| `com/fairuniversal/offlineotp/Utilities/QrImageDecoder.kt` | 11 | kotlin-candidate |  | 6 |
| `com/fairuniversal/offlineotp/Utilities/QrImport.kt` | 41 | kotlin-candidate |  | 5 |
| `com/fairuniversal/offlineotp/Utilities/RestoredEntries.kt` | 35 | kotlin-candidate |  | 9 |
| `com/fairuniversal/offlineotp/Utilities/ScreenTimerController.kt` | 116 | facade | shared-domain | 25 |
| `com/fairuniversal/offlineotp/Utilities/ScreenshotPolicy.kt` | 35 | kotlin-candidate |  | 18 |
| `com/fairuniversal/offlineotp/Utilities/SecurityPorts.kt` | 26 | kotlin-candidate |  | 3 |
| `com/fairuniversal/offlineotp/Utilities/SessionContracts.kt` | 194 | jvm-adapter | javax.crypto | 3 |
| `com/fairuniversal/offlineotp/Utilities/SshBoss1Codec.kt` | 124 | jvm-adapter | javax.crypto, java.util, java.security, java.nio | 7 |
| `com/fairuniversal/offlineotp/Utilities/SshBossCredentials.kt` | 149 | jvm-adapter | org.json, java.util, java.security, java.text | 23 |
| `com/fairuniversal/offlineotp/Utilities/SshBossIni.kt` | 391 | jvm-adapter | org.json, java.util, java.nio | 9 |
| `com/fairuniversal/offlineotp/Utilities/SshBossText.kt` | 49 | jvm-adapter | org.json, java.nio | 7 |
| `com/fairuniversal/offlineotp/Utilities/SshBossVault.kt` | 106 | jvm-adapter | javax.crypto, java.nio | 13 |
| `com/fairuniversal/offlineotp/Utilities/SshConnection.kt` | 128 | jvm-adapter | java.util | 22 |
| `com/fairuniversal/offlineotp/Utilities/SshKeyMaterial.kt` | 21 | facade | shared-domain | 10 |
| `com/fairuniversal/offlineotp/Utilities/TextCollation.kt` | 24 | jvm-adapter | java.text | 4 |
| `com/fairuniversal/offlineotp/Utilities/ThunderbirdCsv.kt` | 38 | facade | shared-domain | 31 |
| `com/fairuniversal/offlineotp/Utilities/ThunderbirdImport.kt` | 137 | jvm-adapter | java.util | 21 |
| `com/fairuniversal/offlineotp/Utilities/TokenCalculator.kt` | 42 | jvm-adapter | javax.crypto | 34 |
| `com/fairuniversal/offlineotp/Utilities/TokenFormat.kt` | 23 | jvm-adapter | java.util, java.text | 6 |
| `com/fairuniversal/offlineotp/Utilities/VaultContainer.kt` | 95 | jvm-adapter | javax.crypto, java.util | 46 |
| `com/fairuniversal/offlineotp/Utilities/VaultContracts.kt` | 41 | façade-over-domain + owned types | shared-domain, Database.Entry | 1 |
| `com/fairuniversal/offlineotp/Utilities/VaultRestoreMerge.kt` | 52 | facade | shared-domain | 15 |
| `com/fairuniversal/offlineotp/Utilities/VaultSession.kt` | 58 | jvm-adapter | javax.crypto | 165 |
| `com/fairuniversal/offlineotp/Utilities/VaultStoragePorts.kt` | 96 | jvm-adapter | java.io, java.nio | 3 |
| `com/fairuniversal/offlineotp/View/EntryActionTarget.kt` | 24 | kotlin-candidate |  | 3 |
| `com/fairuniversal/offlineotp/View/EntryIndexGuard.kt` | 7 | kotlin-candidate |  | 4 |
| `com/fairuniversal/offlineotp/View/EntryListPresentation.kt` | 142 | jvm-adapter | java.util | 38 |
| `com/fairuniversal/offlineotp/View/SshCopyPolicy.kt` | 26 | facade | shared-domain | 12 |
