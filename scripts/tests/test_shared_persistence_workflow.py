"""Chunk-6 sequencing guards; not proof of filesystem durability or native ABI correctness."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]

def text(path):
    return (ROOT / path).read_text()

class SharedPersistenceWorkflowTest(unittest.TestCase):
    def test_explicit_conversion_delegates_to_common_verified_owner(self):
        native = text('ios/Sources/OfflineOTPKit/PasswordVault.swift').split('public func migrateToContainer', 1)[1].split('\n    }', 1)[0]
        self.assertIn('persistence.convertToContainer', native)
        for forbidden in ['vaultFile.read', 'VaultContainer.seal', 'crypto.open', 'fromSettings', 'persistence.commit']:
            self.assertNotIn(forbidden, native)
        bridge = text('ios/App/Sources/SharedPersistenceAdapter.swift')
        self.assertIn('engine.convertToContainer', bridge)
        owner = text('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPasswordOperations.kt')
        conversion = owner.split('fun convertToContainer', 1)[1].split('/** Normal save', 1)[0]
        self.assertIn('persistence.commit', conversion)
        self.assertIn('keepBackup = true, initialize = false', conversion)
        self.assertIn('EntryModelCodec().decode(document)', conversion)

    def test_android_normal_save_uses_opaque_verified_owner_and_shared_gate(self):
        source = text('app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/DatabaseHelper.kt')
        save = source.split('private fun writeEntries(', 1)[1].split('/** Legacy metadata callback', 1)[0]
        self.assertIn('persistence.saveWithKey(', save)
        self.assertIn('JvmVaultKeyEncryption(key)', save)
        for forbidden in ['encryptedEntries(', 'VaultContainer.header', 'PersistenceWorkflow(', 'FileHelper.writeBytesToFile']:
            self.assertNotIn(forbidden, save)
        self.assertIn('journalTransactions.blocked', source)
        self.assertNotIn('fun backupDatabase(', source)
        self.assertNotIn('fun restoreDatabaseBackup(', source)
        self.assertIn('VaultSnapshotExecutor().snapshotWithKey(', source)

    def test_android_conversion_uses_common_owner_and_shared_quarantine(self):
        source = text('app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/DatabaseHelper.kt')
        body = source.split('fun migrateToContainer(', 1)[1].split('private fun writeEntries', 1)[0]
        self.assertIn('operations.convertWithSessionKey(', body)
        self.assertIn('VaultPasswordCredentials(JvmVaultPasswordDerivation), persistence)', body)
        for retired in ['key.encoded', 'VaultContainer.seal(', 'PersistenceWorkflow(', 'FileHelper.writeBytesToFile', 'deriveVaultCredentials(']:
            self.assertNotIn(retired, body)

    def test_android_reset_only_reopens_after_common_verified_deletion(self):
        source = text('app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/DatabaseHelper.kt')
        reset = source.split('fun wipeDatabase(', 1)[1].split('fun entriesToString', 1)[0]
        self.assertIn('VaultResetExecutor(saveAdmission)', reset)
        self.assertLess(reset.index('if (!complete) throw'), reset.index('saveAdmission ='))
        self.assertIn('check(PendingAutomaticBackup.clear(context))', reset)
        self.assertIn('File(path.path + ".new").exists()', reset)
        recovery = source.split('fun portableRecoveryKey(', 1)[1].split('fun isPortableVault', 1)[0]
        self.assertLess(recovery.index('recoverPendingDatabase(context)'), recovery.index('FileHelper.readFileToBytes'))

    def test_shared_policy_has_no_secret_or_filesystem_ownership(self):
        policy = text('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/PersistenceWorkflow.kt')
        for forbidden in ['import java.', 'import android.', 'import platform.', 'ByteArray', 'SecretKey', 'password:', 'callback', 'File(']:
            self.assertNotIn(forbidden, policy)
        for marker in ['metadataCommitted', 'PersistencePhase.RECOVERY_REQUIRED', 'JournalAction.BLOCK', 'markerMatches', 'requiresBackup', 'PersistenceWorkflow(redacted)']:
            self.assertIn(marker, policy)

    def test_jvm_credentials_are_not_published_before_self_contained_promotion(self):
        source = text('jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordVault.kt')
        create = source.split('fun create(password: String, initialEntries:', 1)[1].split('fun open(', 1)[0]
        rekey = source.split('fun changePassword(', 1)[1].split('private fun provisionCredentials', 1)[0]
        self.assertIn('operations.create(', create)
        self.assertIn('operations.rekeyFromSettings(', rekey)
        for retired in ['class CredentialTransaction', 'class CredentialSettings', 'writeEncrypted', 'provisionCredentials']:
            self.assertNotIn(retired, source)
        common = text('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPasswordOperations.kt')
        self.assertIn('persistence.commit(', common)
        self.assertIn('publication.publish(staged.strings, staged.integers)', common)
        executor = text('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPersistenceExecutor.kt')
        self.assertLess(executor.index('val promoted = promote('), executor.index('publishSettings(publication)', executor.index('val promoted = promote(')))
        self.assertIn('authenticate(candidate, key, document)', executor)
        self.assertIn('private val admission: VaultMutationAdmission', executor)

    def test_android_journal_retains_native_locks_and_uses_shared_commit_recovery_policy(self):
        source = text('app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/DatabaseHelper.kt')
        self.assertIn('JournalRecoveryExecutor.recover(', source)
        recovery = source.split('private fun recoverPendingDatabaseLocked', 1)[1].split('@JvmStatic', 1)[0]
        self.assertNotIn('JournalAction.', recovery)
        self.assertNotIn('copyOfRange', recovery)
        common = text('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/JournalRecoveryExecutor.kt')
        self.assertIn('PersistenceRecoveryPolicy.journal(', common)
        self.assertIn('candidate.contentEquals(actual)', common)
        self.assertIn('!port.journalExists()', common)
        transaction = source.split('fun changeVaultEncryptionWithContainer(', 1)[1].split('fun canInitialize', 1)[0]
        self.assertIn('synchronized(DatabaseFileLock)', transaction)
        self.assertIn('persistence.changeKeyWithJournal(', transaction)
        self.assertNotIn('encryptedEntries(', source)
        self.assertNotIn('backupDatabase(context)', transaction)
        for retired in ['workflow.metadataCommitted(', 'metadataCommitInProgress', 'transactionPoisoned', 'System.arraycopy']:
            self.assertNotIn(retired, source)
        self.assertIn('JournalTransactionExecutor(saveAdmission)', source)
        self.assertIn('admission.quarantine()', common)
        self.assertIn('private var active = false', common)
        self.assertIn('persistence.canInitialize(', source)

    def test_apple_production_injects_shared_policy_without_runtime_oracle_fallback(self):
        store = text('ios/App/Sources/VaultStore.swift')
        self.assertIn('persistence: SharedPersistenceAdapter()', store)
        adapter = text('ios/App/Sources/SharedPersistenceAdapter.swift')
        self.assertIn('IosVaultPersistence()', adapter)
        self.assertIn('engine.commit(', adapter)
        self.assertIn('IosAtomicFileStore(path:', adapter)
        self.assertNotIn('NativePersistenceAdapter', adapter)
        vault = text('ios/Sources/OfflineOTPKit/PasswordVault.swift')
        rekey = vault.split('public func changePassword(', 1)[1].split('public func snapshot', 1)[0]
        self.assertIn('persistence.rekey(', rekey)
        self.assertNotIn('writeEncrypted(', rekey)
        self.assertNotIn('restoreBackup()', rekey)
        operations = text('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPasswordOperations.kt')
        self.assertIn('keepBackup = prior != null, initialize = prior == null', operations)
        executor = text('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPersistenceExecutor.kt')
        self.assertIn('writeChecked(backup, prior)', executor)
        self.assertIn('recoveryRequired = true', executor)
        storeRekey = store.split('public func changePassword(', 1)[1].split('// MARK: - The list', 1)[0]
        self.assertIn('error == .ioFailure || error == .recoveryRequired', storeRekey)
        self.assertIn('lock()', storeRekey)
        self.assertIn('PortableRekeyInput.shared.recoveryMessage()', storeRekey)
        # The sentence moved to the catalogue R10 gave the contract; the guard follows the wording.
        contract = text('ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultControllerStrings.kt')
        self.assertIn('then the new password if necessary', contract)
        self.assertNotIn('persistence.transaction(', vault)
        self.assertNotIn('struct FileByteStore:', vault)
        self.assertNotIn('NativePersistenceAdapter', text('ios/Sources/OfflineOTPKit/PersistenceAdapter.swift'))
        self.assertIn('storageLock.lock()', vault)

    def test_apple_atomic_storage_and_executor_have_runtime_gates(self):
        native = text('shared-domain/src/iosMain/kotlin/com/fairuniversal/offlineotp/domain/IosAtomicFileStore.kt')
        for marker in ['O_NOFOLLOW', 'fstat(', 'MAX_BYTES', 'mkstemp(', 'fsync(', 'rename(', 'promoted.contentEquals(bytes)']:
            self.assertIn(marker, native)
        self.assertNotIn('Data.write', native)
        runtime = text('shared-domain/src/iosTest/kotlin/com/fairuniversal/offlineotp/domain/ApplePersistenceTest.kt')
        self.assertIn('nativeAtomicStoreAndExecutorCreateBackupRekeyRestore', runtime)
        self.assertIn('orphanIsPreservedAndBlocksInitialization', runtime)
        host = text('shared-domain/src/desktopTest/kotlin/com/fairuniversal/offlineotp/domain/VaultPersistenceExecutorTest.kt')
        for marker in ['backupFailureBeforeOrAfterAcknowledgment', 'promotionBeforeAfterAndCorruptReadback', 'portableHeaderIsAuthenticated', 'restartWithOrphan']:
            self.assertIn(marker, host)

    def test_interruption_tests_cover_ambiguous_promotion_and_legacy_rekey(self):
        jvm = text('jvm-adapters/src/test/kotlin/com/fairuniversal/offlineotp/Utilities/PasswordVaultTest.kt')
        self.assertIn('rekeyCrashAfterPromotionBeforeSettingsLeavesSelfContainedRecoveryAndOldBackup', jvm)
        self.assertIn('rekeySettingsFailureCannotRollBackAnAlreadyPromotedPortableFile', jvm)
        self.assertIn('failedRekeyDoesNotChangeCredentialsOrOverwriteRollback', jvm)
        apple = text('ios/Tests/OfflineOTPKitTests/PersistenceInterruptionTests.swift')
        self.assertIn('testLegacyRekeyKeepsOriginalSettingsUntilPromotion', apple)
        self.assertIn('testAcknowledgmentFailureAfterRekeyDoesNotOverwriteRecoverableCandidate', apple)
        self.assertIn('testSharedJournalDoesNotDiscardAmbiguousOrCommittedWork', text('ios/App/Tests/SharedPersistenceAdapterTests.swift'))
