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
    decode: (File, Input) -> ArrayList<Entry> = ::readCredentials
) : DesktopFileImport<DesktopSshBossImport.Input>(state, worker, dispatch, changed, install, decode) {
    class Input(val password: String, val masterKeyFile: File? = null) {
        override fun toString() = "SshBossImportInput(redacted)"
    }
    companion object {
        private fun readCredentials(source: File, input: Input): ArrayList<Entry> {
            require(input.password.length <= InputPolicy.MAX_TEXT_CHARS)
            val bytes = source.inputStream().use { BoundedInputReader.read(it, SshBossCredentials.MAX_FILE_BYTES) }
            try {
                require(input.masterKeyFile == null) { "SSHBoss backups do not use a master-key file" }
                return SshBossCredentials.importBytes(bytes, input.password)
            } finally { bytes.fill(0) }
        }
    }
}
