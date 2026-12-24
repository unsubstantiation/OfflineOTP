package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.BoundedInputReader
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.SshBossCredentials
import java.io.File
import java.util.concurrent.Executor

class DesktopSshBossImport(
    state: DesktopVaultState, worker: Executor, dispatch: (Runnable) -> Unit, changed: () -> Unit,
    install: (List<Entry>) -> Int?,
    decode: (File, String) -> ArrayList<Entry> = ::readCredentials
) : DesktopFileImport<String>(state, worker, dispatch, changed, install, decode) {
    companion object {
        private fun readCredentials(source: File, password: String): ArrayList<Entry> {
            require(password.length <= InputPolicy.MAX_TEXT_CHARS)
            val bytes = source.inputStream().use { BoundedInputReader.read(it, SshBossCredentials.MAX_FILE_BYTES) }
            try {
                return SshBossCredentials.importBytes(bytes, password)
            } finally { bytes.fill(0) }
        }
    }
}
