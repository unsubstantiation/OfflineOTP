package com.fairuniversal.offlineotp.desktop.storage

import java.io.File
import java.io.IOException
import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BlockedVaultDirectoryTest {
    @Test fun obstructionFailsRealWritesAndRestoresOriginalBytesForRetry() {
        val directory = Files.createTempDirectory("blocked-vault-test-").toFile()
        val target = File(directory, "vault.dat")
        val original = byteArrayOf(0, 1, 2, -1)
        val store = NioAtomicFileStore(target)
        try {
            store.writeAtomic(original)
            BlockedVaultDirectory.block(directory)
            assertThrows(IOException::class.java) { store.writeAtomic(byteArrayOf(3)) }
            BlockedVaultDirectory.restore(directory)
            assertArrayEquals(original, store.read())
            store.writeAtomic(byteArrayOf(4))
            assertArrayEquals(byteArrayOf(4), store.read())
        } finally {
            BlockedVaultDirectory.restore(directory)
            directory.deleteRecursively()
        }
    }
}
