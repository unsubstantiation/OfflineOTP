/*
 * Copyright (C) 2018-2020 Jakob Nixdorf
 * Copyright (C) 2018-2020 Richy HBM
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.fairuniversal.offlineotp.Receivers

import android.content.BroadcastReceiver
import com.fairuniversal.offlineotp.domain.BackupTriggerPort
import com.fairuniversal.offlineotp.domain.BackupTriggerFailure
import com.fairuniversal.offlineotp.domain.PendingBackupTrigger
import android.content.Context
import android.content.Intent

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager

import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Tasks.EncryptedBackupWorker
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.LoginBackupPolicy
import com.fairuniversal.offlineotp.Utilities.PendingAutomaticBackup
import com.fairuniversal.offlineotp.Utilities.NotificationHelper
import com.fairuniversal.offlineotp.Utilities.Settings

/**
 * Queues a pending legacy automatic-backup retry when [ACTION] is received.
 *
 * Manifest signature permission `CONTROL_VAULT` restricts callers to same-signer apps.
 */
open class EncryptedBackupBroadcastReceiver : BroadcastReceiver() {
    companion object {
        /** The unique work name of the queued backup. */
        const val UNIQUE_WORK_NAME = "encrypted_backup"

        /** The broadcast action this receiver answers to. */
        const val ACTION = "com.fairuniversal.offlineotp.broadcast.ENCRYPTED_BACKUP"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null || !ACTION.equals(intent.getAction())) return
        val settings = Settings(context)

        PendingBackupTrigger().receive(object : BackupTriggerPort {
            override fun enabled() = settings.isEncryptedBackupBroadcastEnabled()
            override fun locationAvailable() = settings.isBackupLocationSet()
            override fun unlocked() = com.fairuniversal.offlineotp.Utilities.VaultSession.getKey() != null
            override fun vaultCopy() = LoginBackupPolicy.usesVaultCopy(context)
            override fun loginPassword() = LoginBackupPolicy.usesLoginPassword(context)
            override fun automaticEnabled() = settings.getAutoBackupEncryptedPasswordsEnabled()
            override fun pending() = PendingAutomaticBackup.read(context) != null
            override fun acquireSlot() = settings.tryAcquireBroadcastBackupSlot()
            override fun passwordAvailable() = settings.getBackupPasswordEnc().isNotEmpty()
            override fun supportedEncryption() = settings.getEncryption() == Constants.EncryptionType.KEYSTORE
            override fun failed(reason: BackupTriggerFailure) {
                val message = when (reason) {
                    BackupTriggerFailure.DISABLED -> R.string.backup_receiver_encrypted_disabled
                    BackupTriggerFailure.NO_LOCATION -> R.string.backup_receiver_no_location_set
                    BackupTriggerFailure.NO_PASSWORD -> R.string.backup_receiver_no_password_set
                    BackupTriggerFailure.UNSUPPORTED_ENCRYPTION -> R.string.backup_receiver_custom_encryption_failed
                }
                NotificationHelper.notify(context, Constants.NotificationChannel.BACKUP_FAILED,
                    R.string.backup_receiver_title_backup_failed, message)
            }
            override fun enqueueUnique() {
                WorkManager.getInstance(context).enqueueUniqueWork(
                    UNIQUE_WORK_NAME, ExistingWorkPolicy.KEEP,
                    OneTimeWorkRequest.Builder(EncryptedBackupWorker::class.java).build())
            }
        })
    }
}
