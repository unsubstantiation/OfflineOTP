package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.Utilities.*
import com.fairuniversal.offlineotp.ui.portable.*

/** Native codec/platform identity and storage only. Preview never writes settings. */
object AndroidPreferencesImportFlow {
    fun flow(context: Context, bytes: ByteArray, isAuthorized: () -> Boolean) = PreferencesImportFlow(object : PreferencesImportPort {
        override fun generation() = VaultSession.generation()
        override fun authorized() = isAuthorized()
        override fun preview(bytes: ByteArray): PreferencesImportSummary = decode(bytes, object : PreferencesExport.SettingsPort {
            override fun storedKeys(): Set<String> = emptySet()
            override fun read(key: String): PreferencesExport.Value? = null
            override fun readBackupPassword(): String? = null
            override fun write(key: String, value: PreferencesExport.Value) { }
        })
        override fun apply(bytes: ByteArray): PreferencesImportSummary = synchronized(VaultSession.MutationLock) {
            if (!authorized()) throw PreferencesImportRejected(PreferencesImportFailure.INVALID)
            decode(bytes, AndroidPreferencesPort(context, Settings(context)))
        }
    }, bytes)
    private fun decode(bytes: ByteArray, port: PreferencesExport.SettingsPort): PreferencesImportSummary {
        try {
            val result = PreferencesExport.import(bytes, port, PreferencesExport.PLATFORM_ANDROID)
            return PreferencesImportSummary(result.applied, result.unknownKeys.size + result.refusedKeys.size, result.includesSecrets)
        } catch (_: PreferencesExport.WrongPlatformException) {
            throw PreferencesImportRejected(PreferencesImportFailure.WRONG_PLATFORM)
        }
    }
}
