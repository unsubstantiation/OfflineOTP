#!/usr/bin/env bash
#
# Non-authoritative sandbox check for converted Kotlin sources.
#
# Compiles the listed Kotlin sources plus the platform stubs in ./stubs against a locally installed
# Kotlin compiler, then runs ./Checks.kt on a desktop JVM. It exists because an environment without
# the Android SDK, AndroidX artifacts and their dependency graph cannot run the Gradle unit-test,
# lint or instrumentation gates. It is NOT that gate: it says nothing about Android runtime
# behaviour, resources, manifest, packaging, lint or the other app sources. Read README.md first.
set -euo pipefail

SANDBOX="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$SANDBOX/../.." && pwd)"
KOTLIN_APP="$ROOT/app/src/main/kotlin/com/fairuniversal/offlineotp"
KOTLIN_CORE="$ROOT/core/src/main/kotlin/com/fairuniversal/offlineotp"
OUT="${KOTLIN_SANDBOX_OUT:-$ROOT/reports/kotlin-sandbox/out}"

KOTLINC="${KOTLINC:-$(command -v kotlinc-jvm || command -v kotlinc || true)}"
JAVA_BIN="${JAVA_BIN:-$(command -v java || true)}"
if [[ -z "$KOTLINC" || -z "$JAVA_BIN" ]]; then
    echo "kotlinc and java are required; set KOTLINC=/path/to/kotlinc-jvm and JAVA_BIN=/path/to/java" >&2
    exit 2
fi

# The kotlin-stdlib jar sits next to the compiler in a normal distribution.
STDLIB="${KOTLIN_STDLIB:-}"
if [[ -z "$STDLIB" ]]; then
    KOTLINC_REAL="$(readlink -f "$KOTLINC")"
    for candidate in "$(dirname "$KOTLINC_REAL")/../lib/kotlin-stdlib.jar" "$(dirname "$KOTLINC")/../lib/kotlin-stdlib.jar"; do
        if [[ -f "$candidate" ]]; then
            STDLIB="$(cd "$(dirname "$candidate")" && pwd)/$(basename "$candidate")"
            break
        fi
    done
fi
if [[ -z "$STDLIB" || ! -f "$STDLIB" ]]; then
    echo "kotlin-stdlib.jar not found; set KOTLIN_STDLIB=/path/to/kotlin-stdlib.jar" >&2
    exit 2
fi

CORE_SOURCES=(
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ImageLimits.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/UnicodeSurrogates.kt"
    # The code clock: `Entry.EXPIRY_TIME` and `TokenCalculator`'s step constants read it.
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/OtpTiming.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ExportFileNames.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/LinScpInterchangeCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/LinScpTransport.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/FairEmailImport.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/IosPreferencesCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SshEntryCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/MigrationAccountCollector.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/MigrationImportWorkflow.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/MigrationInstallPlanner.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/MigrationPresentation.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ProvisioningEntryCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ThunderbirdEntryCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/AccountName.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/OathOperationPolicy.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/OathCopyPolicy.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/OathRenamePolicy.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/FileReadDelivery.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/FairEmailBackupCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EmailEntryCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EmailFieldSync.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PasswordEntryCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryListPolicy.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryMutationCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryPublicationPolicy.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryCommitAdmission.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/CounterAdvance.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryDraftCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/Blake2b.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PortableArgon2id.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/LegacyMotpDigest.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/OtpEngine.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryMetadata.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryValue.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultProtocol.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultCryptoEngine.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/RestoreWorkflow.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/SessionAuthority.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/OperationHandoff.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PersistenceWorkflow.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/JournalRecoveryExecutor.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultResetExecutor.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPersistenceExecutor.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultOpenExecutor.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPasswordCredentials.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPasswordProvisioning.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultStoredPasswordCredentials.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPasswordSettings.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPasswordOpen.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPasswordOperations.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BackupPasswordOpen.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultContainerCrypto.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BackupDocumentOpen.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultSaveExecutor.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultByteCopy.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultSnapshotExecutor.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/CsvSyntax.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/CsvPrelude.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BrowserCsvPolicy.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/InterchangeWorkflow.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/AutomaticBackupPolicy.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/AutomaticBackupRuntime.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/AutomaticBackupHandoff.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/AutomaticBackupWorker.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PendingAutomaticBackup.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/AutomaticBackupSession.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/RememberedAutomaticBackup.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EncryptedBackupWriter.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/AutomaticBackupExecutor.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BiometricKeyPolicy.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/AutomaticBackupCredentials.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BackupLocationPolicy.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BackupCoordination.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VerifiedSettingsStore.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/AutomaticBackupConfigurationCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/LinScpSessionCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/CredentialDocumentCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PreferencesInterchangeCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/CredentialMaterialCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/CredentialPresentationCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/InterchangeCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BrowserCsvCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ThunderbirdCsvCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/InterchangeEncoding.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/ProvisioningCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PortableOtp.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/MigrationInterchangeCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryRecord.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryModelCodec.kt"
    "$ROOT/shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryDocumentCodec.kt"
    "$KOTLIN_CORE/Database/Entry.kt"
    "$KOTLIN_CORE/Database/EntryDraft.kt"
    "$KOTLIN_CORE/Database/EntryJson.kt"
    "$KOTLIN_CORE/Database/EntryJsonResult.kt"
    "$KOTLIN_CORE/Database/EntryList.kt"
    "$KOTLIN_CORE/Database/EntryTagFilter.kt"
    "$KOTLIN_CORE/Database/VaultJson.kt"
    "$KOTLIN_CORE/Tasks/AuthenticationOutcome.kt"
    "$KOTLIN_CORE/Tasks/TaskContracts.kt"
    "$KOTLIN_CORE/Utilities/Argon2id.kt"
    "$KOTLIN_CORE/Utilities/AuthenticationResultPolicy.kt"
    "$KOTLIN_CORE/Utilities/BackupScreenOffPolicy.kt"
    "$KOTLIN_CORE/Utilities/BackupRetention.kt"
    "$KOTLIN_CORE/Utilities/ExpiringClipboard.kt"
    "$KOTLIN_CORE/Utilities/JvmOperationLock.kt"
    "$KOTLIN_CORE/Utilities/PasswordCsvExport.kt"
    "$KOTLIN_CORE/Utilities/PreferencesExport.kt"
    "$KOTLIN_CORE/Utilities/PreferenceTokens.kt"
    "$KOTLIN_CORE/Utilities/BackupFileNames.kt"
    "$KOTLIN_CORE/Utilities/Blake2b.kt"
    "$KOTLIN_CORE/Utilities/BoundedInputReader.kt"
    "$KOTLIN_CORE/Utilities/BrowserPasswordCsv.kt"
    "$KOTLIN_CORE/Utilities/PasswordMaterial.kt"
    "$KOTLIN_CORE/Utilities/EmailSettingsInput.kt"
    "$KOTLIN_CORE/Utilities/EmailEditInput.kt"
    "$KOTLIN_CORE/Utilities/EmailMaterial.kt"
    "$KOTLIN_CORE/Utilities/ImportBatch.kt"
    "$KOTLIN_CORE/Utilities/PasswordImport.kt"
    "$KOTLIN_CORE/Utilities/ThunderbirdCsv.kt"
    "$KOTLIN_CORE/Utilities/ThunderbirdImport.kt"
    "$KOTLIN_CORE/Utilities/LinScpCredentials.kt"
    "$KOTLIN_CORE/Utilities/LinScpVault.kt"
    "$KOTLIN_CORE/Utilities/LinScpIni.kt"
    "$KOTLIN_CORE/Utilities/LinScpRows.kt"
    "$KOTLIN_CORE/Utilities/LinScp1Codec.kt"
    "$KOTLIN_CORE/Utilities/LinScpText.kt"
    "$KOTLIN_CORE/Utilities/EntryMetadataDetails.kt"
    "$KOTLIN_CORE/Utilities/BoundedOutput.kt"
    "$KOTLIN_CORE/Utilities/Constants.kt"
    "$KOTLIN_CORE/Utilities/CredentialPolicy.kt"
    "$KOTLIN_CORE/Utilities/CryptoPrimitives.kt"
    "$KOTLIN_CORE/Utilities/EncryptedBackupCodec.kt"
    "$KOTLIN_CORE/Utilities/EncryptedBackupHeader.kt"
    "$KOTLIN_CORE/Utilities/EntryUsage.kt"
    "$KOTLIN_CORE/Utilities/GoogleAuthenticatorMigration.kt"
    "$KOTLIN_CORE/Utilities/HardwareFidoClient.kt"
    "$KOTLIN_CORE/Utilities/HardwareOathClient.kt"
    "$KOTLIN_CORE/Utilities/HardwareUnlockEnvelope.kt"
    "$KOTLIN_CORE/Utilities/AutomaticBackupCredentialCodec.kt"
    "$KOTLIN_CORE/Utilities/InputPolicy.kt"
    "$KOTLIN_CORE/Utilities/SshKeyMaterial.kt"
    "$KOTLIN_CORE/Utilities/SshConnection.kt"
    "$KOTLIN_CORE/Utilities/LoginBackupKey.kt"
    "$KOTLIN_CORE/Utilities/OtpParseResult.kt"
    "$KOTLIN_CORE/Utilities/OtpUriParser.kt"
    "$KOTLIN_CORE/Utilities/JvmVaultCryptoPrimitives.kt"
    "$KOTLIN_CORE/Utilities/PasswordVault.kt"
    "$KOTLIN_CORE/Utilities/VaultContainer.kt"
    "$KOTLIN_CORE/Utilities/PendingEntryImport.kt"
    "$KOTLIN_CORE/Utilities/PendingMigrationImport.kt"
    "$KOTLIN_CORE/Utilities/QrImageDecoder.kt"
    "$KOTLIN_CORE/Utilities/QrImport.kt"
    "$KOTLIN_CORE/Utilities/ScreenshotPolicy.kt"
    "$KOTLIN_CORE/Utilities/ScreenTimerController.kt"
    "$KOTLIN_CORE/Utilities/SecurityPorts.kt"
    "$KOTLIN_CORE/Utilities/SessionContracts.kt"
    "$KOTLIN_CORE/Utilities/ThumbnailCatalog.kt"
    "$KOTLIN_CORE/Utilities/TokenCalculator.kt"
    "$KOTLIN_CORE/Utilities/TextCollation.kt"
    "$KOTLIN_CORE/Utilities/TokenFormat.kt"
    "$KOTLIN_CORE/Utilities/VaultContracts.kt"
    "$KOTLIN_CORE/Utilities/VaultRestoreMerge.kt"
    "$KOTLIN_CORE/Utilities/RestoredEntries.kt"
    "$KOTLIN_CORE/Utilities/VaultSession.kt"
    "$KOTLIN_CORE/Utilities/VaultStoragePorts.kt"
    "$KOTLIN_CORE/View/EntryActionTarget.kt"
    "$KOTLIN_CORE/View/EntryIndexGuard.kt"
    "$KOTLIN_CORE/View/EntryListPresentation.kt"
    "$KOTLIN_CORE/View/TapSequenceController.kt"
)

# The app sources covered by this check; Checks.kt exercises selected behavior and JVM-visible
# shapes. F-Droid AboutFlavorLinks is compiled as representative flavor metadata;
# the Play flavor differs only by having no extras and is pinned by
# the Python source guards instead.
APP_SOURCES=(
    "$KOTLIN_APP/Activities/AboutPageHost.kt"
    "$KOTLIN_APP/Activities/VaultPageHost.kt"
    "$KOTLIN_APP/Activities/AuthenticateActivity.kt"
    "$KOTLIN_APP/Activities/BackgroundTaskActivity.kt"
    "$KOTLIN_APP/Activities/BackupActivity.kt"
    "$KOTLIN_APP/Activities/BaseActivity.kt"
    "$KOTLIN_APP/Activities/HardwareKeyActivity.kt"
    "$KOTLIN_APP/Activities/HardwarePageHost.kt"
    "$KOTLIN_APP/Activities/HardwareUnlockActivity.kt"
    "$KOTLIN_APP/Activities/IntroScreenActivity.kt"
    "$KOTLIN_APP/Activities/MainActivity.kt"
    "$KOTLIN_APP/Activities/MainActivityDialogs.kt"
    "$KOTLIN_APP/Activities/MainActivityImportExport.kt"
    "$KOTLIN_APP/Activities/MainActivityVaultView.kt"
    "$KOTLIN_APP/Activities/PanicResponderActivity.kt"
    "$KOTLIN_APP/Activities/SecureCaptureActivity.kt"
    "$KOTLIN_APP/Activities/SettingsActivity.kt"
    "$KOTLIN_APP/Activities/ThemedActivity.kt"
    "$KOTLIN_APP/Utilities/ActivityContentInsets.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailEditDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailChoiceField.kt"
    "$KOTLIN_APP/Receivers/EncryptedBackupBroadcastReceiver.kt"
    "$KOTLIN_APP/Tasks/AuthenticationTask.kt"
    "$KOTLIN_APP/Tasks/BackupTaskResult.kt"
    "$KOTLIN_APP/Tasks/ChangeCredentialsTask.kt"
    "$KOTLIN_APP/Tasks/ChangeEncryptionTask.kt"
    "$KOTLIN_APP/Tasks/EncryptedBackupTask.kt"
    "$KOTLIN_APP/Tasks/EncryptedBackupWorker.kt"
    "$KOTLIN_APP/Tasks/EncryptedRestoreTask.kt"
    "$KOTLIN_APP/Tasks/FinishIntroTask.kt"
    "$KOTLIN_APP/Tasks/FirstRunBackupRestoreTask.kt"
    "$KOTLIN_APP/Tasks/GenericBackupTask.kt"
    "$KOTLIN_APP/Tasks/GenericRestoreTask.kt"
    "$KOTLIN_APP/Tasks/LoginEncryptedBackupTask.kt"
    "$KOTLIN_APP/Tasks/UiBasedBackgroundTask.kt"
    "$KOTLIN_APP/Utilities/BackupAgent.kt"
    "$KOTLIN_APP/Utilities/AndroidPreferencesPort.kt"
    "$KOTLIN_APP/Utilities/AutomaticBackupPruner.kt"
    "$KOTLIN_APP/Utilities/BackupHelper.kt"
    "$KOTLIN_APP/Utilities/BiometricKeyStore.kt"
    "$KOTLIN_APP/Utilities/ClipboardLease.kt"
    "$KOTLIN_APP/Utilities/DatabaseHelper.kt"
    "$KOTLIN_APP/Utilities/DimensionConverter.kt"
    "$KOTLIN_APP/Utilities/EditorActionHelper.kt"
    "$KOTLIN_APP/Utilities/EncryptionHelper.kt"
    "$KOTLIN_APP/Utilities/EntryPersistence.kt"
    "$KOTLIN_APP/Utilities/EntryThumbnail.kt"
    "$KOTLIN_APP/Utilities/FileHelper.kt"
    "$KOTLIN_APP/Utilities/HandlerTimerScheduler.kt"
    "$KOTLIN_APP/Utilities/HardwareKeyDiscovery.kt"
    "$KOTLIN_APP/Utilities/HardwareUnlockStore.kt"
    "$KOTLIN_APP/Utilities/KeyStoreHelper.kt"
    "$KOTLIN_APP/Utilities/LocaleContextHelper.kt"
    "$KOTLIN_APP/Utilities/LoginBackupPolicy.kt"
    "$KOTLIN_APP/Utilities/NotificationHelper.kt"
    "$KOTLIN_APP/Utilities/PendingAutomaticBackup.kt"
    "$KOTLIN_APP/Utilities/ScanQRCodeFromFile.kt"
    "$KOTLIN_APP/Utilities/SecretKeyWrapper.kt"
    "$KOTLIN_APP/Utilities/Settings.kt"
    "$KOTLIN_APP/Utilities/AppPreferences.kt"
    "$KOTLIN_APP/Utilities/StorageAccessHelper.kt"
    "$KOTLIN_APP/Utilities/Tools.kt"
    "$KOTLIN_APP/Utilities/UIHelper.kt"
    "$KOTLIN_APP/Utilities/VaultRestoreOperation.kt"
    "$KOTLIN_APP/View/EntryEditorHost.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/TokenDisplay.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultActions.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultTools.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCardState.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCardPresentation.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCards.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultClock.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultDialogs.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultFrameHost.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultPresenter.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultProjection.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultStrings.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultStrings.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailSettingsInput.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailPasswordInput.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailEntryInput.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailEditInput.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutInfo.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutLinkTrust.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutLibraries.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedFeedback.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupShell.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedPreVaultFrame.kt"
    # The whole contract, not a hand-kept list of it: the list had fallen to 17 of 40 files and the app
    # sources stopped compiling here for a whole pass without anyone noticing.
    "$ROOT"/ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/*/*.kt
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ManualEntryInput.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordEntryInput.kt"
    "$ROOT/ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultUiState.kt"
    "$ROOT/ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt"
    "$ROOT/ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/TimedNotice.kt"
    "$ROOT/ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ScannerComposeView.kt"
    "$ROOT/ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultComposeView.kt"
    "$KOTLIN_APP/ui/AndroidVaultStrings.kt"
    "$KOTLIN_APP/ui/AndroidLocale.kt"
    "$KOTLIN_APP/ui/AndroidEmailDialogStrings.kt"
    "$KOTLIN_APP/ui/AndroidEmailImportStrings.kt"
    "$KOTLIN_APP/ui/AndroidThunderbirdImportStrings.kt"
    "$KOTLIN_APP/ui/AndroidPreferencesImportStrings.kt"
    "$KOTLIN_APP/ui/AndroidSharedPasswordImportStrings.kt"
    "$KOTLIN_APP/ui/AndroidSharedEmailAccountStrings.kt"
    "$KOTLIN_APP/ui/AndroidPasswordChangeStrings.kt"
    "$KOTLIN_APP/ui/AndroidSharedThumbnailPickerStrings.kt"
    "$KOTLIN_APP/ui/AndroidArchiveExportStrings.kt"
    "$KOTLIN_APP/ui/AndroidPasswordExportStrings.kt"
    "$KOTLIN_APP/ui/AndroidEmailDetailsStrings.kt"
    "$KOTLIN_APP/ui/AndroidAutoLockStrings.kt"
    "$KOTLIN_APP/ui/AndroidHardwareCopyStrings.kt"
    "$KOTLIN_APP/ui/AndroidStorageLocationStrings.kt"
    "$KOTLIN_APP/ui/AndroidHardwareUnlockStrings.kt"
    "$KOTLIN_APP/ui/AndroidSharedProgressStrings.kt"
    "$KOTLIN_APP/ui/AndroidSharedCodeAreaStrings.kt"
    "$KOTLIN_APP/ui/AndroidSharedCardLayoutStrings.kt"
    "$KOTLIN_APP/ui/AndroidSharedSetupStrings.kt"
    "$KOTLIN_APP/ui/AndroidSetupWizardStrings.kt"
    "$KOTLIN_APP/ui/AndroidPreferencesExportStrings.kt"
    "$KOTLIN_APP/ui/AndroidBackupDialogStrings.kt"
    "$KOTLIN_APP/ui/AndroidHardwareOathDialogStrings.kt"
    "$KOTLIN_APP/ui/AndroidLinScpExportStrings.kt"
    "$KOTLIN_APP/ui/AndroidLinScpImportStrings.kt"
    "$KOTLIN_APP/ui/AndroidAboutStrings.kt"
    "$KOTLIN_APP/ui/AndroidUriImportStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestPalette.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestLightPalette.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestBlackPalette.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestShape.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestTypeScale.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/theme/ForestTheme.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/HardwareEnrollmentDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/HardwareEnrollmentStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupCredentialsScreen.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupCompletionScreen.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupWizard.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupWizardStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/HardwareUnlockDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/HardwareTransportDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/HardwareTransportStrings.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockScreen.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedUnlockScreen.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/StartupSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedCredentialField.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedCredentialInput.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedCredentialPair.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedStartupFailureScreen.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/UnlockStrings.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/Countdown.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/BiometricEnableDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryConfirmationDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryCounterDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryDetailsDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HideableDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEntryPinDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultEntryDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultEntryStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/TagsDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutoLockDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/DialogComponents.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/MultiChoiceSelectionDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/QrCodeDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedCardLayoutDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedCardLayoutStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedThumbnailPickerDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedArtworkThumbnailPicker.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/FormSubmit.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PreferencesImportDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PreferencesImportStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PreferencesExportDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ConfirmedSecretPreferenceDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EncryptedExportDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EncryptedRestoreDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/UriImportDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/UriImportStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryCopyDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ActionChooserSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/CopyFieldStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/BackupDialogStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailDialogStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEmailEditDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEmailPasswordDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEmailSettingsDialog.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailSettingsDialog.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailPasswordDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEmailAccountDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEmailAccountStrings.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailEntryDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedManualEntryDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEntryEditorDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryEditorSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryEditPresentation.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailEditorSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ImportSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ConfirmationSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ImportResultNotice.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultOperationNotice.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultOperationNoticeStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ImportResultNoticeStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ThunderbirdImportStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareOperationStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/TransferSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PlaintextExportNotice.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PlaintextExportPresentation.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/CredentialExportSelection.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PlaintextExportNoticeStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedManualEntryStrings.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ManualEntryDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ArchiveExportDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ArchiveExportStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordExportStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEmailDetailsStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutoLockStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareCopyStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/StorageLocationStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/HardwareUnlockStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedProgressStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedCodeAreaStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedNavigationStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/SharedSetupStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PreferencesExportStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryCopyStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/BusyProgressDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareCopyDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareOathDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareOathTransportControls.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareAccountConfirmationSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/HardwareOathDialogStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/StorageLocationDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordChangeDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordChangeSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordChangeOutcomeStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordChangeStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordExportDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPasswordEntryDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPasswordEntryStrings.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordEntryDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPasswordImportDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPasswordImportStrings.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordImportDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailImportDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailImportStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/LinScpImportDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/LinScpImportStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultScreenStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedThumbnailPickerStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/unlock/NewVaultRestoreDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutomaticBackupDialogStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/CameraCaptureDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/UriImportFlow.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/CameraCaptureStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/LinScpExportDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/LinScpExportStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/RestoreModeSelection.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedEmailDetailsDialog.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailDetailsDialog.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ThumbnailPicker.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultComponents.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AppearanceDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AppearanceStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultScreen.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultPage.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultScreenRoot.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultScreenContent.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableSurfaceStack.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutomaticBackupSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryActionSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SettingsSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableSurfaceRendererStrings.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedScannerControls.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedScannerSurface.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultRenderer.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultToolsScreen.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultWorkspace.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedHardwareKeysScreen.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultToolsDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedSurfaceRows.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PortableVaultScreen.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutomaticBackupDialog.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVectorArtwork.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultComponents.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultEntryDialog.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultScreen.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultToolsBar.kt"
    "$ROOT/ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultSecondaryScreen.kt"
    "$KOTLIN_APP/View/AndroidIssuerArtwork.kt"
    "$ROOT/ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultArtwork.kt"
    "$KOTLIN_APP/View/AndroidVaultFrame.kt"
    "$KOTLIN_APP/View/AndroidVaultController.kt"
    "$KOTLIN_APP/View/EntryCardEvents.kt"
    "$KOTLIN_APP/View/EntryActionDialogs.kt"
    "$KOTLIN_APP/View/TagsAdapter.kt"
    "$ROOT/app/src/fdroid/kotlin/com/fairuniversal/offlineotp/Utilities/AboutFlavorLinks.kt"
)

STUBS=("$SANDBOX"/stubs/android/*.kt
    "$SANDBOX"/stubs/androidx/work/*.kt
    "$SANDBOX"/stubs/androidx/documentfile/provider/*.kt
    "$SANDBOX"/stubs/androidx/appcompat/app/*.kt
    "$SANDBOX"/stubs/androidx/appcompat/widget/*.kt
    "$SANDBOX"/stubs/androidx/fragment/app/*.kt
    "$SANDBOX"/stubs/androidx/viewpager/widget/*.kt
    "$SANDBOX"/stubs/androidx/appcompat/content/res/*.kt
    "$SANDBOX"/stubs/androidx/core/app/*.kt
    "$SANDBOX"/stubs/androidx/core/content/*.kt
    "$SANDBOX"/stubs/androidx/lifecycle/*.kt
    "$SANDBOX"/stubs/androidx/core/view/*.kt
    "$SANDBOX"/stubs/androidx/core/content/res/*.kt
    "$SANDBOX"/stubs/androidx/drawerlayout/widget/*.kt
    "$SANDBOX"/stubs/androidx/cardview/widget/*.kt
    "$SANDBOX"/stubs/androidx/biometric/*.kt
    "$SANDBOX"/stubs/com/google/zxing/integration/android/*.kt
    "$SANDBOX"/stubs/com/google/android/material/snackbar/*.kt
    "$SANDBOX"/stubs/com/google/android/material/switchmaterial/*.kt
    "$SANDBOX"/stubs/com/google/android/material/textfield/*.kt
    "$SANDBOX"/stubs/com/google/android/material/tabs/*.kt
    "$SANDBOX"/stubs/com/journeyapps/barcodescanner/*.kt
    "$SANDBOX"/stubs/com/google/zxing/*.kt
    "$SANDBOX"/stubs/com/google/zxing/common/*.kt
    "$SANDBOX"/stubs/com/google/zxing/qrcode/*.kt
    "$SANDBOX"/stubs/com/mikepenz/aboutlibraries/*.kt
    "$SANDBOX/stubs/com/fairuniversal/offlineotp/R.kt"
    "$SANDBOX"/stubs/com/yubico/yubikit/*.kt
    "$SANDBOX"/stubs/org/json/*.kt
    "$SANDBOX"/stubs/org/apache/commons/codec/binary/*.kt
    "$SANDBOX"/stubs/org/apache/commons/codec/digest/*.kt
    "$SANDBOX/stubs-compose/android/androidx/compose/ui/viewinterop/AndroidView.kt"
    "$SANDBOX/stubs-compose/android/androidx/compose/ui/platform/ComposeView.kt"
    "$SANDBOX/stubs-compose/androidx/compose/foundation/Foundation.kt"
    "$SANDBOX/stubs-compose/androidx/compose/foundation/text/Keyboard.kt"
    "$SANDBOX/stubs-compose/androidx/compose/foundation/text/selection/Selection.kt"
    "$SANDBOX/stubs-compose/androidx/compose/foundation/gestures/Drag.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/input/key/Key.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/input/pointer/Pointer.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/graphics/GraphicsLayer.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/ZIndex.kt"
    "$SANDBOX/stubs-compose/androidx/compose/foundation/layout/Layout.kt"
    "$SANDBOX/stubs-compose/androidx/compose/foundation/lazy/Lazy.kt"
    "$SANDBOX/stubs-compose/androidx/compose/foundation/shape/Shape.kt"
    "$SANDBOX/stubs-compose/androidx/compose/material3/Material3.kt"
    "$SANDBOX/stubs-compose/androidx/compose/runtime/Runtime.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/Alignment.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/Modifier.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/draw/Clip.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/geometry/Geometry.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/graphics/Color.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/graphics/Shape.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/graphics/drawscope/DrawScope.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/graphics/painter/Painter.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/semantics/Semantics.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/autofill/ContentType.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/platform/SoftwareKeyboardController.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/text/TextStyle.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/text/font/Font.kt"
    "$SANDBOX/stubs-compose/org/jetbrains/compose/resources/Resources.kt"
    "$SANDBOX/stubs-compose/com/fairuniversal/offlineotp/ui/theme/generated/Res.kt"
    "$SANDBOX/stubs-compose/com/fairuniversal/offlineotp/ui/theme/generated/FontAccessors.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/text/input/VisualTransformation.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/text/style/TextStyle.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/unit/Unit.kt"
    "$SANDBOX/stubs-compose/kotlinx/coroutines/Coroutines.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/graphics/ImageBitmap.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/graphics/VectorGraphics.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/focus/FocusRequester.kt"
    "$SANDBOX/stubs-compose/androidx/compose/ui/layout/ContentScale.kt"
    "$SANDBOX/stubs-compose/androidx/compose/foundation/Image.kt"
    "$SANDBOX/stubs-compose/android/androidx/compose/ui/graphics/ImageBitmap.kt"
)

# No Java source is left in the app: the last two (Utilities/Constants and Utilities/FileHelper) are
# compiled from Kotlin like everything else, so kotlinc reads no Java and produces class files for
# every declaration it checks. FileHelper runs over the AtomicFile stand-in, which refuses every
# operation, so the file transaction fails loudly here instead of touching the working directory.

# Phase 1 compiles the shared :core module standalone with NO android/androidx/R stubs on the
# classpath — only the pure-JVM third-party stubs the module declares. A core source that reaches
# for an Android API fails here, which is the desktop-reuse boundary. This mirrors Gradle compiling
# :core before :app ever sees it.
# Portable third-party stubs only. The yubikit android/nfc/usb transport stubs are deliberately
# excluded: core uses the PC/SC-capable yubikit core/oath/fido surface, never the Android transports.
YUBIKIT_CORE_STUBS=(
    "$SANDBOX"/stubs/com/yubico/yubikit/core.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/commandstate.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/smartcard.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/oath.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/fidoclient.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/clientdata.kt
    "$SANDBOX"/stubs/com/yubico/yubikit/webauthn.kt
)
CORE_STUBS=("$SANDBOX"/stubs/org/apache/commons/codec/binary/*.kt
    "$SANDBOX"/stubs/org/json/*.kt
    "${YUBIKIT_CORE_STUBS[@]}")

rm -rf "$OUT"
mkdir -p "$OUT/core" "$OUT/app"

echo "kotlinc: $KOTLINC"
echo "java:    $JAVA_BIN"
echo "stdlib:  $STDLIB"
echo "output:  $OUT"

"$KOTLINC" -jvm-target 11 -nowarn "${CORE_SOURCES[@]}" "${CORE_STUBS[@]}" -d "$OUT/core"

# Phase 2 compiles the app and its Checks harness against core's compiled output exactly as a Gradle
# project dependency (core sources are deliberately absent here), plus the full platform stub set.
"$KOTLINC" -jvm-target 11 -nowarn -cp "$OUT/core:$STDLIB" \
    "${APP_SOURCES[@]}" "${STUBS[@]}" -d "$OUT/app"
# Compile the checks separately: production cannot accidentally depend on legacy fixtures.
"$KOTLINC" -jvm-target 11 -nowarn -cp "$OUT/app:$OUT/core:$STDLIB" \
    -Xfriend-paths="$OUT/app" "$SANDBOX/Checks.kt" "$SANDBOX/Harness.kt" -d "$OUT/checks"
"$JAVA_BIN" -cp "$OUT/checks:$OUT/app:$OUT/core:$STDLIB" ChecksKt

# Phase 3 runs ui-contract's own commonTest — the module's real test source set, which Gradle compiles
# for the JVM, Android and both iOS targets. Nothing local ran it before: `:ui-contract:desktopTest` is
# only reached by the Kotlin Native workflow, so `VaultPageBodyTest` failed there for a week while every
# gate that runs here stayed green. The classes are listed from the directory, so a new test file needs
# no edit here; the assertions are `contract-tests/kotlin/test/SandboxTest.kt`, a deliberate subset of
# `kotlin.test`. The Gradle edge is `ui-contract -> shared-domain`, so the whole domain source set is
# compiled here inline — the previous single-file classpath silently broke the moment the contract
# referenced a second domain symbol.
CONTRACT_COMMON_TEST="$ROOT/ui-contract/src/commonTest"
CONTRACT_TEST_CLASSES=()
while IFS= read -r file; do
    package="$(grep -m1 '^package ' "$file" | sed 's/^package //')"
    CONTRACT_TEST_CLASSES+=("$package.$(basename "$file" .kt)")
done < <(find "$CONTRACT_COMMON_TEST" -name '*.kt' | sort)

mkdir -p "$OUT/contract"
"$KOTLINC" -jvm-target 11 -nowarn -Xallow-kotlin-package \
    $(find "$ROOT/ui-contract/src/commonMain" -name '*.kt' | sort) \
    $(find "$ROOT/shared-domain/src/commonMain" -name '*.kt' | sort) \
    $(find "$CONTRACT_COMMON_TEST" -name '*.kt' | sort) \
    "$SANDBOX/contract-tests/kotlin/test/SandboxTest.kt" \
    "$SANDBOX/contract-tests/Runner.kt" -d "$OUT/contract"
"$JAVA_BIN" -cp "$OUT/contract:$STDLIB" RunnerKt "${CONTRACT_TEST_CLASSES[@]}"

# Phase 4 compiles and runs the desktop's Java2D artwork rasteriser over every bundled mark. It is the
# only gate in this sandbox that reaches a `:desktop` source, and it exists because the file used to
# carry its own unbounded XML parser: the parser is `:ui-contract`'s now, so what remains is the drawing
# and this proves it still draws the marks the app ships.
ARTWORK_OUT="$OUT/artwork"
mkdir -p "$ARTWORK_OUT"
"$KOTLINC" -jvm-target 11 -nowarn -cp "$OUT/contract:$STDLIB" \
    "$ROOT/desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/ui/VectorArtwork.kt" \
    "$SANDBOX/artwork-tests/ArtworkChecks.kt" -d "$ARTWORK_OUT"
"$JAVA_BIN" -cp "$ARTWORK_OUT:$OUT/contract:$STDLIB" ArtworkChecksKt "$ROOT/app/src/main/res/drawable"
