package com.fairuniversal.offlineotp.ui

import android.content.Context
import android.net.Uri
import com.fairuniversal.offlineotp.Utilities.*
import com.fairuniversal.offlineotp.ui.portable.*
import java.util.function.BooleanSupplier

/** Native settings serialization, URI I/O and session capability only. */
object AndroidPreferencesExportFlow {
    fun flow(context: Context, isAuthorized: () -> Boolean) = PreferencesExportFlow(object : PreferencesExportPort {
        override fun generation() = VaultSession.generation()
        override fun authorized() = isAuthorized()
        override fun prepare(includeSecrets: Boolean): PreferencesExportPayload {
            val exported = PreferencesExport.export(AndroidPreferencesPort(context, Settings(context)), includeSecrets,
                platform = PreferencesExport.PLATFORM_ANDROID)
            return PreferencesExportPayload(exported.bytes, exported.keysWritten, exported.includesSecrets)
        }
        override fun write(destination: String, payload: PreferencesExportPayload, authorized: () -> Boolean) =
            StorageAccessHelper.saveFile(context, Uri.parse(destination), payload.bytes, BooleanSupplier { authorized() })
    })
}
