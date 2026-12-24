"""Source guards, not native execution evidence, for the portable file-copy boundary."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


def source(path):
    return (ROOT / path).read_text()


class PortableVaultContainerWiringTest(unittest.TestCase):
    def test_android_stages_header_with_ciphertext_before_committing_metadata(self):
        db = source("app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/DatabaseHelper.kt")
        body = db.split("fun changeVaultEncryption(", 1)[1]
        self.assertIn("persistence.changeKeyWithJournal(", body)
        self.assertIn("JvmVaultKeyEncryption(credentials.key), credentials.header,", body)
        self.assertIn("commit.commit(transactionId).portable()", body)
        common = source("shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/JournalRecoveryExecutor.kt")
        self.assertLess(common.index("port.writeJournal(bytes)"), common.index("port.commitMetadata(id)"))
        self.assertLess(common.index("bytes.contentEquals(actual)"), common.index("port.commitMetadata(id)"))
        owner = source("shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPersistenceExecutor.kt")
        self.assertLess(owner.index("authenticate(candidate, newKey, document)"), owner.index("transactions.publish(journal"))
        self.assertIn("VaultContainer.openWithKey(key, bytes)", db)

    def test_android_copied_file_is_its_own_password_authority(self):
        settings = source("app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Settings.kt")
        setup = settings.split("open fun isSetupComplete()", 1)[1].split("open fun ", 1)[0]
        self.assertIn("DatabaseHelper.hasPortableVault(context) ||", setup)
        auth = source("app/src/main/kotlin/com/fairuniversal/offlineotp/Tasks/AuthenticationTask.kt")
        self.assertIn("DatabaseHelper.portableRecoveryKey(applicationContext, password)", auth)
        self.assertNotIn("Settings", auth)
        db = source("app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/DatabaseHelper.kt")
        recover = db.split("fun portableRecoveryKey", 1)[1].split("/** Ciphertext-only", 1)[0]
        self.assertIn("VaultContainer.header(bytes)", recover)
        self.assertIn("VaultContainer.openWithKey(key, bytes)", recover)
        self.assertNotIn("settings", recover)

    def test_full_copy_does_not_serialize_live_entries_or_reencrypt(self):
        android = source("app/src/main/kotlin/com/fairuniversal/offlineotp/Tasks/EncryptedBackupTask.kt").split("open class VaultSnapshotBackupTask", 1)[1]
        self.assertIn("DatabaseHelper.vaultSnapshot", android)
        self.assertIn("check(canWrite())", android)
        self.assertIn('override fun doBackup(): Boolean = writePayload {', android)
        worker = source('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/AutomaticBackupWorker.kt')
        self.assertIn('encrypted?.fill(0)', worker)
        self.assertNotIn("entriesToString", android)
        self.assertNotIn("EncryptedBackupCodec.seal", android)
        desktop = source("desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEncryptedExport.kt")
        self.assertIn("fun submitSnapshot", desktop)
        self.assertIn("input.close(); encrypted?.fill(0)", desktop)
        swift = source("ios/App/Sources/VaultStore.swift").split("public func exportVaultSnapshot", 1)[1].split("/// Previews", 1)[0]
        self.assertIn("vault.snapshot(key: key)", swift)
        self.assertNotIn("VaultDocument.encode", swift)
        self.assertNotIn("EncryptedBackup.seal", swift)

    def test_all_restore_decoders_recognize_container_before_other_framing(self):
        kotlin = source("jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/EncryptedBackupCodec.kt")
        swift = source("ios/Sources/OfflineOTPKit/EncryptedBackup.swift")
        shared = source("shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/BackupDocumentOpen.kt")
        self.assertIn("BackupRoute.VAULT_COPY ->", shared)
        self.assertIn("containers.openContainer(password, bytes)", shared)
        # The JVM codec is a doorway to that reader, not a second decoder.
        self.assertIn("BackupDocumentOpen(", kotlin)
        bridge = source("ios/App/Sources/SharedBackupDocumentOpen.swift")
        self.assertIn("IosBackupDocumentOpen()", bridge)
        self.assertNotIn("VaultContainer.open", swift)  # Kit opens nothing; the shared reader does
        policy = source("shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultProtocol.kt")
        # The container magic is checked before any other framing, in the automatic reader and in the
        # explicit current-backup selection alike.
        self.assertLess(policy.index("if (vault) return route(BackupRoute.VAULT_COPY)"),
                        policy.index("if (sshboss) return route(BackupRoute.SSHBOSS)"))
        selection = policy[policy.index('if (format == "vault-copy")'):]
        self.assertLess(selection.index("if (vault) return route(BackupRoute.VAULT_COPY)"),
                        selection.index("backupHeader(prefix, totalBytes)"))
        container = source("jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/VaultContainer.kt")
        self.assertIn("protocol.isVault(data)", container)
        self.assertIn("public static func open(",
                      source("ios/Sources/OfflineOTPKit/VaultContainer.swift"))

    def test_swift_device_unlock_identity_uses_container_salt(self):
        swift = source("ios/Sources/OfflineOTPKit/PasswordVault.swift")
        identity = swift.split("public var vaultIdentifier", 1)[1].split("/// Provisions", 1)[0]
        self.assertIn("header.salt", identity)

    def test_a_full_vault_copy_completes_through_the_shared_export_owner(self):
        swift = source("ios/App/Sources/ComposeVaultHost.swift")
        self.assertIn('controller.completeBackupExport(request: request, generated: snapshot != nil,', swift)

    def test_automatic_copies_have_separate_mode_without_reinterpreting_export_versions(self):
        codec = source("jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AutomaticBackupCredentialCodec.kt")
        self.assertIn('configuration.encode(folder, "", minutes, keep, true)', codec)
        desktop = source("desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopAutomaticBackup.kt")
        self.assertIn('override fun snapshotDocument() = snapshot()', desktop)
        self.assertIn('override fun snapshotVault() = rawSnapshot?.invoke(state.key)', desktop)
        self.assertIn('AutomaticBackupExecutor().prune(', desktop)
        swift = source("ios/App/Sources/ComposeVaultHost.swift")
        self.assertIn('self.store.exportVaultSnapshot()?.data', swift)
        common = source('shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/AutomaticBackupWorker.kt')
        self.assertIn('if (vaultCopy) checkNotNull(bytes)', common)
        self.assertIn('vaultSnapshot: vaultCopy ?', swift)
        android = source("app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/EntryPersistence.kt")
        self.assertIn('TrackedSnapshotBackupTask(context, finished)', android)
        self.assertIn('val copy = LoginBackupPolicy.usesVaultCopy(context)', android)

    def test_paused_export_mode_is_not_defaulted_to_snapshot_mode(self):
        desktop = source("desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt")
        self.assertIn('automaticVaultCopyMode = loaded.vaultCopy', desktop)
        self.assertIn('initialVaultCopy = automaticVaultCopyMode', desktop)
        swift = source("ios/App/Sources/ComposeVaultHost.swift")
        self.assertIn('guard let config = try store.loadAutomaticBackupConfiguration()', swift)
        self.assertIn('self.automaticVaultCopyMode = config.vaultCopy', swift)
        self.assertIn('vaultCopy: automaticBackup.enabled ? automaticBackup.vaultCopy : automaticVaultCopyMode', swift)
        common = source("ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableAutomaticBackupSettings.kt")
        self.assertIn('draft["automaticVaultCopy"]?.let { it == "true" } ?: state.vaultCopy', common)
