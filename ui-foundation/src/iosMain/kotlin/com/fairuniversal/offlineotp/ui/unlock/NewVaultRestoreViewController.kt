@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.ComposeUIViewController
import com.fairuniversal.offlineotp.ui.portable.PortableNewVaultRestoreController
import com.fairuniversal.offlineotp.ui.portable.PortableNewVaultRestorePort
import com.fairuniversal.offlineotp.ui.theme.ForestTheme
import platform.UIKit.UIViewController

interface NewVaultRestoreActions : PortableNewVaultRestorePort {
    fun dismiss(message: String?)
}

class NewVaultRestorePresentation(private val backupName: String) {
    private val controller = PortableNewVaultRestoreController()
    private var revision by mutableStateOf(0)
    fun close() { controller.close(); revision++ }

    private fun submit(actions: NewVaultRestoreActions, password: String, newPassword: String, confirmation: String,
                       format: String) {
        val completion = controller.submit(actions, password, newPassword, confirmation, format)
        revision++
        if (completion.accepted && completion.closeSurface) actions.dismiss(completion.message)
    }

    fun viewController(actions: NewVaultRestoreActions): UIViewController = ComposeUIViewController {
        ForestTheme {
            revision.let {
                if (controller.active) com.fairuniversal.offlineotp.ui.vault.TransferSurfaceContent(com.fairuniversal.offlineotp.ui.vault.TransferSurface.NewVault(
                    backupName = backupName, busy = controller.busy, error = controller.error,
                    onChooseBackup = {}, allowChooseBackup = false,
                    onRestore = { password, newPassword, confirmation ->
                        submit(actions, password, newPassword, confirmation, "vault-copy")
                    },
                    onRestoreSelected = { password, newPassword, confirmation, format ->
                        submit(actions, password, newPassword, confirmation, format)
                    },
                    onDismiss = { if (!controller.busy) { close(); actions.dismiss(null) } }))
            }
        }
    }
}
