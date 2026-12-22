package com.fairuniversal.offlineotp

import com.fairuniversal.offlineotp.Activities.addQRCode
import com.fairuniversal.offlineotp.ui.host.ComposeDialogHost
import com.fairuniversal.offlineotp.ui.host.DeleteConfirmationComposeView
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import com.fairuniversal.offlineotp.Activities.MainActivity
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.EncryptionHelper
import com.fairuniversal.offlineotp.Utilities.GoogleAuthenticatorMigration
import com.fairuniversal.offlineotp.Utilities.MigrationBatchCollector
import com.fairuniversal.offlineotp.Utilities.MigrationBatchStatus
import com.fairuniversal.offlineotp.Utilities.MigrationParseResult
import com.fairuniversal.offlineotp.Utilities.SessionCommandResult
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultCommitDecision
import com.fairuniversal.offlineotp.Utilities.VaultReadResult
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.VaultWriteResult
import com.fairuniversal.offlineotp.View.AndroidVaultController

/** Uses a disposable real vault to exercise batch persistence and duplicate handling. */
@RunWith(AndroidJUnit4::class)
class GoogleMigrationDeviceTest {
    @Test
    fun multipartAccountsAreSavedTogetherAndDuplicatesAreSkipped() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DeviceTestSupport.finishActivities()
        VaultSession.lock()
        assumeTrue("refusing to overwrite an existing vault", DatabaseHelper.canInitialize(context))
        DeviceTestSupport.freshPreferences(context)
        val settings = Settings(context)
        val prepared = settings.prepareAuthCredentials("a strong test passphrase")
        val key = EncryptionHelper.generateSymmetricKey(prepared.key)
        var vault: AndroidVaultController? = null
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        try {
            assertTrue(DatabaseHelper.changeVaultEncryption(context, null, key, true) { id ->
                VaultCommitDecision.fromCommit(settings.commitVaultSettings(id, Constants.EncryptionType.PASSWORD,
                    Constants.AuthMethod.PASSWORD, prepared, true))
            } is VaultWriteResult.Saved)
            val attempt = VaultSession.beginUnlock().generation
            assertTrue(VaultSession.activate(key, attempt) is SessionCommandResult.Applied)
            val epoch = VaultSession.generation()
            val collector = MigrationBatchCollector(epoch)
            fun part(uri: String) = (GoogleAuthenticatorMigration.parse(uri) as MigrationParseResult.Success).payload
            assertEquals(MigrationBatchStatus.ADDED, collector.add(part(PART_TWO), epoch, true))
            assertEquals(MigrationBatchStatus.COMPLETE, collector.add(part(PART_ONE), epoch, true))
            val values = requireNotNull(collector.takeAccounts(epoch, true))
            val imported = try { ArrayList(values.map { Entry(it) }) } finally { values.forEach { it.close() } }
            // An exact duplicate within the batch must not produce a third account.
            imported.add(successAccounts(PART_ONE).single())
            instrumentation.runOnMainSync {
                // The retired test-only renderer used to be the handle on this controller. The controller
                // is the subject here, so the test drives it directly with an inert change callback.
                val created = AndroidVaultController(context,  inertChanges)
                vault = created
                created.encryptionKey = key
                assertTrue(created.loadEntries())
                val result = requireNotNull(created.importEntries(imported))
                assertEquals(2, result.added)
                assertEquals(1, result.skipped)
                assertEquals(listOf("alice", "bob"), created.getEntries().map { it.getLabel() })
            }
            val stored = DatabaseHelper.readVault(context, key) as VaultReadResult.Loaded
            stored.use {
                val entries = stored.takeEntries()
                try { assertEquals(listOf("alice", "bob"), entries.map { it.getLabel() }) }
                finally { entries.forEach { it.destroy() } }
            }

            // A bad second item is rejected before any item is committed.
            val valid = Entry("otpauth://totp/new?secret=JBSWY3DPEHPK3PXP")
            val invalid = Entry("otpauth://totp/bad?secret=JBSWY3DPEHPK3PXP").also { it.destroy() }
            instrumentation.runOnMainSync {
                try { requireNotNull(vault).importEntries(arrayListOf(valid, invalid)) }
                catch (_: IllegalArgumentException) { }
                assertNull(valid.getSecret())
                assertEquals(2, requireNotNull(vault).getEntries().size)
            }
            val after = DatabaseHelper.readVault(context, key) as VaultReadResult.Loaded
            after.use {
                val entries = after.takeEntries()
                try { assertEquals(2, entries.size) } finally { entries.forEach { it.destroy() } }
            }
        } finally {
            instrumentation.runOnMainSync { vault?.lockEntries() }
            prepared.destroy()
            VaultSession.lock()
            DatabaseHelper.wipeDatabase(context)
            DeviceTestSupport.wipePreferences(context)
        }
    }

    @Test
    fun activityRequiresConfirmationAndRelockDismissesStaleBatches() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DeviceTestSupport.finishActivities()
        VaultSession.lock()
        assumeTrue("refusing to overwrite an existing vault", DatabaseHelper.canInitialize(context))
        DeviceTestSupport.freshPreferences(context)
        val settings = Settings(context)
        settings.setBoolean(R.string.settings_key_dialog_hide_auto_time, true)
        val prepared = settings.prepareAuthCredentials("a strong test passphrase")
        val key = EncryptionHelper.generateSymmetricKey(prepared.key)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        try {
            assertTrue(DatabaseHelper.changeVaultEncryption(context, null, key, true) { id ->
                VaultCommitDecision.fromCommit(settings.commitVaultSettings(id, Constants.EncryptionType.PASSWORD,
                    Constants.AuthMethod.PASSWORD, prepared, true))
            } is VaultWriteResult.Saved)
            val epoch = VaultSession.beginUnlock().generation
            assertTrue(VaultSession.activate(key, epoch) is SessionCommandResult.Applied)
            DeviceTestSupport.startActivity(context, MainActivity::class.java)
            val main = requireNotNull(DeviceTestSupport.awaitResumed<MainActivity>())
            val dialogField = MainActivity::class.java.getDeclaredField("activeMigrationDialog").apply { isAccessible = true }
            val collectorField = MainActivity::class.java.getDeclaredField("migrationCollector").apply { isAccessible = true }
            instrumentation.runOnMainSync {
                // Both fixture accounts are issued by "Example": saving the second one takes the
                // "additional accounts" choice, which the batch keeps from its first part.
                main.addQRCode(PART_ONE, allowAdditional = true)
                val progress = dialogField.get(main) as ComposeDialogHost
                assertNotNull(progress.parent)
                main.addQRCode(PART_TWO)
                val confirmation = dialogField.get(main) as DeleteConfirmationComposeView
                assertNotNull(confirmation.parent)
                val confirm = confirmation.javaClass.getDeclaredField("onConfirm").apply { isAccessible = true }
                    .get(confirmation) as Function0<*>
                confirm.invoke()
            }
            instrumentation.waitForIdleSync()
            var read = DatabaseHelper.readVault(context, key) as VaultReadResult.Loaded
            read.use {
                val entries = read.takeEntries()
                try { assertEquals(listOf("alice", "bob"), entries.map { it.getLabel() }) }
                finally { entries.forEach { it.destroy() } }
            }
            instrumentation.runOnMainSync {
                main.addQRCode(PART_ONE)
                main.addQRCode(PART_TWO)
                val stale = dialogField.get(main) as DeleteConfirmationComposeView
                val confirm = stale.javaClass.getDeclaredField("onConfirm").apply { isAccessible = true }
                    .get(stale) as Function0<*>
                VaultSession.lock()
                assertNull(stale.parent)
                assertNull(collectorField.get(main))
                confirm.invoke() // A delayed common-dialog callback must do nothing.
            }
            read = DatabaseHelper.readVault(context, key) as VaultReadResult.Loaded
            read.use {
                val entries = read.takeEntries()
                try { assertEquals(2, entries.size) } finally { entries.forEach { it.destroy() } }
            }
        } finally {
            DeviceTestSupport.finishActivities()
            prepared.destroy()
            VaultSession.lock()
            DatabaseHelper.wipeDatabase(context)
            DeviceTestSupport.wipePreferences(context)
        }
    }

    private fun successAccounts(uri: String): List<Entry> {
        val payload = (GoogleAuthenticatorMigration.parse(uri) as MigrationParseResult.Success).payload
        payload.use {
            val values = payload.takeAccounts()
            return try { values.map { Entry(it) } } finally { values.forEach { it.close() } }
        }
    }

    /** Nothing is rendering this vault, so every notification is a no-op. */
    private val inertChanges = object : AndroidVaultController.Changes {
        override fun changed() = Unit
        override fun itemChanged(position: Int) = Unit
        override fun itemMoved(from: Int, to: Int) = Unit
        override fun itemRemoved(position: Int) = Unit
    }

    private companion object {
        const val PART_ONE = "otpauth-migration://offline?data=CiIKCkhlbGxvId6tvu8SBWFsaWNlGgdFeGFtcGxlIAEoATACEAIYAiAAKLlg"
        const val PART_TWO = "otpauth-migration://offline?data=CioKFDEyMzQ1Njc4OTAxMjM0NTY3ODkwEgNib2IaB0V4YW1wbGUgASgBMAIQAhgCIAEouWA%3D"
    }
}
