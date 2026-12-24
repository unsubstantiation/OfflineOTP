"""Source-level guards for the converted document I/O helpers.

Pins the security-relevant policy of ``Utilities/BackupHelper.kt`` and
``Utilities/StorageAccessHelper.kt``: unique automatic-backup names (never truncating the last
recoverable backup), the encrypted-backup framing, the `content:`-only write path with its
chunked permission re-checks, and the bounded reads of untrusted documents.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BACKUP_HELPER = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/BackupHelper.kt"
STORAGE = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/StorageAccessHelper.kt"
# The encrypted-backup framing was extracted into the Android-free :jvm-adapters codec so the desktop
# client produces byte-identical backups; the framing guard therefore follows it there.
BACKUP_CODEC = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/EncryptedBackupCodec.kt"


class BackupHelperGuardTest(unittest.TestCase):
    def setUp(self):
        self.text = BACKUP_HELPER.read_text(encoding="utf-8")

    def test_automatic_backup_names_are_unique(self):
        """A new UUID-named document is created; no existing backup is ever truncated."""
        # The name comes from the rule retention validates, not from a local format string, so a
        # written automatic backup is always one the folder sweep recognises.
        self.assertIn("BackupRetention.automaticName(UUID.randomUUID().toString())", self.text)
        self.assertNotIn("createFile(backupMimeType(type), Constants.BACKUP_FILENAME", self.text,
                         "automatic backups must not write a fixed, truncatable filename")

    def test_backup_password_and_permission_gate(self):
        tasks = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Tasks'
        encrypted = (tasks / 'EncryptedBackupTask.kt').read_text()
        generic = (tasks / 'GenericBackupTask.kt').read_text()
        self.assertIn('password == null || password.isEmpty()', encrypted)
        self.assertIn('AutomaticBackupWorker().execute(', generic)
        self.assertIn('override fun active() = canWrite()', generic)
        self.assertIn('BooleanSupplier { admission.active() }', generic)
        self.assertNotIn('fun backupToFile(', self.text)

    def test_task_callers_supply_cancellation_or_permission_guards(self):
        """Tasks route through the shared admitted worker."""
        tasks = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/Tasks"
        encrypted = (tasks / "EncryptedBackupTask.kt").read_text(encoding="utf-8")
        change = (tasks / "ChangeCredentialsTask.kt").read_text(encoding="utf-8")
        self.assertIn("writePayload { EncryptedBackupCodec.seal(requireNotNull(password), payload) }",
                      encrypted)
        self.assertIn("check(canWrite())", encrypted.split("open class VaultSnapshotBackupTask", 1)[1])
        self.assertIn("if (isCanceled() || !VaultSession.isCurrent(epoch)) VaultCommitDecision.CANCELED", change)

    def test_backup_helper_delegates_framing_to_core_codec(self):
        """BackupHelper owns only document I/O; byte framing is delegated to the shared codec."""
        task = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Tasks/EncryptedBackupTask.kt').read_text()
        self.assertIn('EncryptedBackupCodec.seal(requireNotNull(password), payload)', task)
        self.assertNotIn('EncryptedBackupCodec', self.text)
        self.assertNotIn("ByteBuffer", self.text,
                         "framing must live in the core codec, not be rebuilt in BackupHelper")

    def test_encrypted_backup_framing(self):
        """New backups use the versioned Argon2id header; legacy PBKDF2 backups remain readable."""
        codec = BACKUP_CODEC.read_text(encoding="utf-8")
        header = (ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/EncryptedBackupHeader.kt").read_text(encoding="utf-8")
        self.assertIn("EncryptedBackupWriter(", codec)
        self.assertIn("Argon2id.deriveFromPassword(password, salt, memoryKiB, iterations, parallelism, 32)", codec)
        self.assertIn("VaultProtocol().makeBackupHeader", header)
        self.assertIn("descriptor.bytes() + encrypted", header)
        self.assertIn("VaultProtocol().backupHeader", header)
        policy = (ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultProtocol.kt").read_text()
        self.assertIn("BACKUP_MAGIC.copyInto(bytes)", policy)
        self.assertIn("putInt(bytes, 5, memoryKiB)", policy)
        self.assertIn("putInt(bytes, 9, iterations)", policy)
        self.assertIn("bytes[13] = parallelism.toByte()", policy)
        self.assertIn("salt.copyInto(bytes, 14)", policy)


class StorageAccessHelperGuardTest(unittest.TestCase):
    def setUp(self):
        self.text = STORAGE.read_text(encoding="utf-8")

    def test_writes_are_content_scheme_only_and_bounded(self):
        self.assertIn('"content" != file.getScheme()', self.text)
        self.assertIn("file.toString().length > InputPolicy.MAX_URI_CHARS", self.text)
        self.assertIn("data.size > BoundedInputReader.MAX_DOCUMENT_BYTES", self.text)

    def test_write_chunking_rechecks_permission(self):
        """The permission is re-checked before the stream, inside the chunk loop and after flush."""
        self.assertIn("WRITE_CHUNK_BYTES", self.text)
        self.assertIn("private const val WRITE_CHUNK_BYTES = 8192", self.text)
        self.assertIn("if (descriptor == null || !permitted.getAsBoolean()) return false", self.text)
        self.assertIn("if (!permitted.getAsBoolean()) return false\n                        output.write", self.text)
        self.assertIn("permitted.getAsBoolean()\n                }", self.text)

    def test_reads_are_bounded_and_file_uris_restricted(self):
        """loadFile enforces the byte limit and allows file: URIs only inside the cache dir."""
        self.assertIn("BoundedInputReader.read(inputStream, BoundedInputReader.MAX_DOCUMENT_BYTES)",
                      self.text)
        self.assertIn('"file" != file.getScheme() || path == null', self.text)
        self.assertIn(
            "File(path).canonicalPath.startsWith(context.getCacheDir().canonicalPath + File.separator)",
            self.text)

    def test_display_name_is_bounded_and_control_stripped(self):
        self.assertIn("MAX_TEXT_CHARS", self.text)
        self.assertIn('name.replace(Regex("[\\\\p{Cntrl}]"), "")', self.text)


if __name__ == "__main__":
    unittest.main()
