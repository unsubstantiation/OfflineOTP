package com.fairuniversal.offlineotp.desktop.storage

import com.fairuniversal.offlineotp.domain.AutomaticBackupExecutor
import com.fairuniversal.offlineotp.domain.BackupWorkAdmission
import java.nio.file.Files
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Test

class DesktopManagedBackupDirectoryTest {
    @Test fun exclusiveCreationReadbackAndRetentionUseTheCommonExecutor() {
        val root = Files.createTempDirectory("backup-directory-").toFile()
        try {
            val directory = DesktopManagedBackupDirectory(root)
            val executor = AutomaticBackupExecutor()
            val admission = object : BackupWorkAdmission { override fun active() = true }
            val old = requireNotNull(executor.name(1, "00000000-0000-0000-0000-000000000000", "aes"))
            val new = requireNotNull(executor.name(2, "00000000-0000-0000-0000-000000000000", "aes"))
            assertTrue(executor.write(directory, admission, old, byteArrayOf(1), 1, "aes").saved)
            assertFalse(executor.write(directory, admission, old, byteArrayOf(2), 1, "aes").saved)
            assertTrue(directory.read(old).contentEquals(byteArrayOf(1)))
            assertTrue(executor.write(directory, admission, new, byteArrayOf(2, 3), 1, "aes").saved)
            assertEquals(listOf(new), directory.regularNames())
            assertTrue(directory.read(new).contentEquals(byteArrayOf(2, 3)))
        } finally { root.deleteRecursively() }
    }
    @Test fun traversalSymlinksAndNonregularPathsNeverBecomeCapabilities() {
        val root = Files.createTempDirectory("backup-directory-links-").toFile()
        val outside = Files.createTempFile("backup-outside-", ".aes").toFile().apply { writeText("keep") }
        try {
            val directory = DesktopManagedBackupDirectory(root)
            val link = File(root, "link")
            Files.createSymbolicLink(link.toPath(), outside.toPath())
            for (operation in listOf<() -> Unit>({ directory.read("link") }, { directory.removeRegular("link") },
                { directory.writeNew("link", byteArrayOf(1)) }, { directory.read("../outside") },
                { directory.writeNew("/absolute", byteArrayOf(1)) }, { directory.removeRegular(".") })) {
                var failed = false
                try { operation() } catch (_: Exception) { failed = true }
                assertTrue(failed)
            }
            assertTrue(directory.regularNames().isEmpty())
            assertTrue(Files.isSymbolicLink(link.toPath())); assertEquals("keep", outside.readText())
            File(root, "nested").mkdir()
            var failed = false
            try { directory.read("nested") } catch (_: Exception) { failed = true }
            assertTrue(failed)
        } finally { root.deleteRecursively(); outside.delete() }
    }
}
