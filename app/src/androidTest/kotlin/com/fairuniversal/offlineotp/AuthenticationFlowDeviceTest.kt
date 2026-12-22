/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * Regression coverage for the two authentication reports in issue #39:
 *
 *  - #208 "Back takes you back to app bypassing password": the unlock prompt fails closed, so a
 *    cancelled prompt revokes the session and MainActivity removes its task instead of showing
 *    the entry list. The positive case (the right password still unlocks) is asserted too, so the
 *    fail-closed path cannot be satisfied by simply never unlocking.
 *  - #712 "Re-lock on inactivity not working": the idle deadline uses elapsed realtime and is
 *    kept across a pause, so time spent with the app in the background still counts. The test
 *    unlocks, covers the screen with another activity, waits past the deadline, and comes back.
 *
 * MainActivity starts the authentication screen from onResume and therefore never settles in
 * RESUMED while the vault is locked, so these tests start it through
 * [DeviceTestSupport.startActivity] instead of ActivityScenario.launch.
 *
 * The suite owns the vault it creates and wipes it (and the preferences) afterwards.
 */
package com.fairuniversal.offlineotp

import android.content.Context
import android.os.SystemClock
import android.widget.Button
import android.widget.EditText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import com.fairuniversal.offlineotp.Activities.AuthenticateActivity
import com.fairuniversal.offlineotp.Activities.MainActivity
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.EncryptionHelper
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupHeader
import com.fairuniversal.offlineotp.Utilities.SessionCommandResult
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultCommitDecision
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.VaultWriteResult
import javax.crypto.SecretKey

@RunWith(AndroidJUnit4::class)
class AuthenticationFlowDeviceTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private fun credentialState(activity: AuthenticateActivity): com.fairuniversal.offlineotp.ui.unlock.CredentialInputState {
        val host = AuthenticateActivity::class.java.getDeclaredField("sharedAuthentication").apply { isAccessible = true }.get(activity)
        return host.javaClass.getDeclaredField("credential").apply { isAccessible = true }.get(host) as com.fairuniversal.offlineotp.ui.unlock.CredentialInputState
    }

    @Test fun portableSessionAuthorityAndNativeHandoffsRejectStaleResults() {
        val authority = com.fairuniversal.offlineotp.domain.SessionAuthority()
        val pending = authority.beginUnlock()
        assertNull(authority.activate(pending, true))
        val active = authority.generation
        authority.lock(com.fairuniversal.offlineotp.domain.SessionLockReason.SCREEN_OFF)
        assertEquals(com.fairuniversal.offlineotp.domain.SessionRejection.STALE_GENERATION, authority.activate(active, true))
        val attempt = com.fairuniversal.offlineotp.domain.UnlockAttemptPolicy()
        val ticket = attempt.start(1, true); attempt.cancel()
        assertTrue(!attempt.complete(ticket, 1, true, true))
        val native = com.fairuniversal.offlineotp.Utilities.SessionController(Any())
        val generation = native.beginUnlock().generation
        assertTrue(native.publishDerived(ByteArray(32) { 7 }, generation) is SessionCommandResult.Applied)
        native.lock(com.fairuniversal.offlineotp.domain.SessionLockReason.BACKGROUND)
        assertTrue(native.consumeDerived(generation) is com.fairuniversal.offlineotp.Utilities.SessionHandoff.Unavailable)
    }

    @Test
    fun synchronousPreferenceListenerCannotRecoverOrInitializeDuringMetadataCommit() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val key = installPasswordVault(context, PASSWORD)
        val preferences = com.fairuniversal.offlineotp.Utilities.AppPreferences.getDefaultSharedPreferences(context)
        val callbacks = java.util.concurrent.atomic.AtomicInteger()
        var result: VaultWriteResult? = null
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
            if (changed == DatabaseHelper.TRANSACTION_ID) {
                callbacks.incrementAndGet()
                assertTrue("listener recovered a live transaction", !DatabaseHelper.recoverPendingDatabase(context))
                assertTrue("listener initialized during publication", !DatabaseHelper.canInitialize(context))
                assertEquals(com.fairuniversal.offlineotp.Utilities.VaultReadResult.Unavailable(
                    com.fairuniversal.offlineotp.domain.PersistenceReadFailure.RECOVERY_REQUIRED),
                    DatabaseHelper.readVault(context, key))
                // Settings startup must also defer recovery/migration during this callback.
                Settings(context)
            }
        }
        try {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                preferences.registerOnSharedPreferenceChangeListener(listener)
                try {
                    result = DatabaseHelper.changeVaultEncryption(context, key, key, false) { id ->
                        VaultCommitDecision.fromCommit(preferences.edit()
                            .putString(DatabaseHelper.TRANSACTION_ID, id).commit())
                    }
                } finally { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
            }
            assertEquals("real preference listener was not invoked", 1, callbacks.get())
            assertEquals(VaultWriteResult.Saved, result)
            assertTrue(DatabaseHelper.recoverPendingDatabase(context))
            val loaded = DatabaseHelper.readVault(context, key)
            assertTrue(loaded is com.fairuniversal.offlineotp.Utilities.VaultReadResult.Loaded)
            (loaded as com.fairuniversal.offlineotp.Utilities.VaultReadResult.Loaded).close()
            assertTrue(!java.io.File(context.getFilesDir(), DatabaseHelper.PENDING_FILE).exists())
        } finally {
            preferences.unregisterOnSharedPreferenceChangeListener(listener)
            cleanUp(context)
        }
    }

    @Test fun canceledMetadataTransactionKeepsRecoverableVaultAndDiscardsOnlyUncommittedJournal() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val key = installPasswordVault(context, PASSWORD)
        try {
            val file = java.io.File(context.getFilesDir(), Constants.FILENAME_DATABASE)
            val prior = file.readBytes()
            val result = DatabaseHelper.changeVaultEncryption(context, key, key, false) {
                VaultCommitDecision.CANCELED
            }
            assertEquals(VaultWriteResult.Rejected(com.fairuniversal.offlineotp.domain.PersistenceWriteFailure.CANCELED), result)
            assertTrue(prior.contentEquals(file.readBytes()))
            assertTrue(prior.contentEquals(java.io.File(context.getFilesDir(), Constants.FILENAME_DATABASE_BACKUP).readBytes()))
            assertTrue(DatabaseHelper.recoverPendingDatabase(context))
            assertTrue(!java.io.File(context.getFilesDir(), DatabaseHelper.PENDING_FILE).exists())
            assertTrue(prior.contentEquals(file.readBytes()))
            DatabaseHelper.readVault(context, key).let { loaded ->
                assertTrue(loaded is com.fairuniversal.offlineotp.Utilities.VaultReadResult.Loaded)
                (loaded as com.fairuniversal.offlineotp.Utilities.VaultReadResult.Loaded).close()
            }
        } finally { cleanUp(context) }
    }

    @Test
    fun explicitPasswordMigrationPreservesRollbackBytesAndPortableRecovery() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val key = installPasswordVault(context, PASSWORD) // legacy raw fixture, deliberately not new setup
        try {
            val file = java.io.File(context.getFilesDir(), Constants.FILENAME_DATABASE)
            val rollback = java.io.File(context.getFilesDir(), Constants.FILENAME_DATABASE_BACKUP)
            val original = file.readBytes()
            assertTrue(!com.fairuniversal.offlineotp.Utilities.VaultContainer.isContainer(original))
            assertTrue(DatabaseHelper.migrateToContainer(context, "wrong password", key) { true } is VaultWriteResult.Rejected)
            assertTrue(original.contentEquals(file.readBytes()))
            var checks = 0
            assertTrue(DatabaseHelper.migrateToContainer(context, PASSWORD, key) { ++checks < 2 } is VaultWriteResult.Rejected)
            assertTrue(original.contentEquals(file.readBytes()))
            assertTrue(DatabaseHelper.migrateToContainer(context, PASSWORD, key) { true } is VaultWriteResult.Saved)
            assertTrue(original.contentEquals(rollback.readBytes()))
            val copied = DatabaseHelper.vaultSnapshot(context, key)
            assertTrue(copied.contentEquals(file.readBytes()))
            assertEquals("[]", com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec.open(PASSWORD, copied))
            assertTrue(DatabaseHelper.saveVault(context, arrayListOf(), key) is VaultWriteResult.Saved)
            assertTrue(com.fairuniversal.offlineotp.Utilities.VaultContainer.isContainer(file.readBytes()))
            assertEquals("[]", com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec.open(PASSWORD, file.readBytes()))
        } finally { cleanUp(context) }
    }

    @Test
    fun copiedPortableFileOverridesMissingOrStaleDeviceSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val key = installPasswordVault(context, PASSWORD)
        try {
            assertTrue(DatabaseHelper.migrateToContainer(context, PASSWORD, key) { true } is VaultWriteResult.Saved)
            val copied = java.io.File(context.getFilesDir(), Constants.FILENAME_DATABASE).readBytes()
            // Simulate a file copied into a fresh installation, with no credential sidecar.
            DeviceTestSupport.wipePreferences(context)
            val settings = Settings(context)
            assertEquals(Constants.AuthMethod.PASSWORD, settings.getAuthMethod())
            assertEquals(Constants.EncryptionType.PASSWORD, settings.getEncryption())
            assertTrue(settings.getFirstTimeWarningShown())
            val recovered = DatabaseHelper.portableRecoveryKey(context, PASSWORD)
            assertTrue(DatabaseHelper.vaultSnapshot(context, recovered).contentEquals(copied))
            // Unrelated destination credentials must not override the authenticated file header.
            com.fairuniversal.offlineotp.Utilities.AppPreferences.getDefaultSharedPreferences(context).edit()
                .putString(context.getString(R.string.settings_key_auth_credentials), "c3RhbGU=")
                .putString(context.getString(R.string.settings_key_auth_salt), "c3RhbGU=")
                .commit()
            settings.setAuthMethod(Constants.AuthMethod.DEVICE)
            settings.setEncryption(Constants.EncryptionType.KEYSTORE)
            assertTrue(DatabaseHelper.vaultSnapshot(context,
                DatabaseHelper.portableRecoveryKey(context, PASSWORD)).contentEquals(copied))
            var rejected = false
            try { DatabaseHelper.portableRecoveryKey(context, "unrelated destination password") }
            catch (_: Exception) { rejected = true }
            assertTrue(rejected)
            assertTrue(copied.contentEquals(java.io.File(context.getFilesDir(), Constants.FILENAME_DATABASE).readBytes()))
            DeviceTestSupport.startActivity(context, MainActivity::class.java)
            val prompt = DeviceTestSupport.awaitResumed<AuthenticateActivity>()
            assertNotNull("copied vault must request its recovery password instead of setup/device auth", prompt)
            instrumentation.runOnMainSync {
                credentialState(prompt!!).change(PASSWORD)
                (AuthenticateActivity::class.java.getDeclaredField("sharedAuthentication").apply { isAccessible = true }
                    .get(prompt) as com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView).selectAction("unlock")
            }
            assertTrue("copied vault recovery failed with unrelated settings", awaitVaultKey())
            assertNotNull(DeviceTestSupport.awaitResumed<MainActivity>())
        } finally { DeviceTestSupport.finishActivities(); cleanUp(context) }
    }

    @Test
    fun aCancelledUnlockPromptCannotRevealTheVault() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        installPasswordVault(context, PASSWORD)
        try {
            assertNull("the test vault must start locked", VaultSession.getKey())

            val main = DeviceTestSupport.startActivity(context, MainActivity::class.java)
            val prompt = DeviceTestSupport.awaitResumed<AuthenticateActivity>()
            assertNotNull("the locked vault did not request authentication", prompt)

            instrumentation.runOnMainSync { prompt!!.onBackPressed() }
            instrumentation.waitForIdleSync()

            assertNull("cancelling authentication left a vault key", VaultSession.getKey())
            // The frame stays to say why: the shared failure page replaces the vault, offers no
            // retry, and leaving it ends the activity.
            assertTrue("a cancelled unlock did not replace the vault with the failure page",
                awaitTerminalFailure(main))
            instrumentation.runOnMainSync { (main as MainActivity).onBackPressed() }
            assertTrue("MainActivity stayed reachable after leaving the failure page",
                DeviceTestSupport.awaitFinishing(main))
            assertNull("the entry list came back after a cancelled unlock",
                DeviceTestSupport.awaitResumed<MainActivity>(timeoutMillis = 2_000))
        } finally {
            DeviceTestSupport.finishActivities()
            cleanUp(context)
        }
    }

    @Test
    fun theConfiguredPasswordStillUnlocksTheVault() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        installPasswordVault(context, PASSWORD)
        try {
            DeviceTestSupport.startActivity(context, MainActivity::class.java)
            val prompt = DeviceTestSupport.awaitResumed<AuthenticateActivity>()
            assertNotNull("the locked vault did not request authentication", prompt)

            instrumentation.runOnMainSync {
                credentialState(prompt!!).change(PASSWORD)
                (AuthenticateActivity::class.java.getDeclaredField("sharedAuthentication").apply { isAccessible = true }
                    .get(prompt) as com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView).selectAction("unlock")
            }

            assertTrue("the correct password did not restore the vault session", awaitVaultKey())
            val main = DeviceTestSupport.awaitResumed<MainActivity>()
            assertNotNull("the main screen did not come back", main)
            instrumentation.runOnMainSync {
                val cards = requireNotNull(main!!.findViewById<android.view.View>(R.id.cardList))
                assertEquals("the entry list is not visible after unlocking", android.view.View.VISIBLE,
                    cards.visibility)
            }
        } finally {
            DeviceTestSupport.finishActivities()
            cleanUp(context)
        }
    }

    @Test
    fun aVaultStoredAsAPinStillOpensThroughThePasswordPrompt() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        installPasswordVault(context, LEGACY_PIN)
        try {
            // What an older release left behind: the credential is a short PIN and the stored
            // method names a login this build no longer offers.
            com.fairuniversal.offlineotp.Utilities.AppPreferences.getDefaultSharedPreferences(context).edit()
                .putString(context.getString(R.string.settings_key_auth), "pin")
                .commit()
            assertEquals("a removed method must read as a password, not crash",
                Constants.AuthMethod.PASSWORD, Settings(context).getAuthMethod())

            DeviceTestSupport.startActivity(context, MainActivity::class.java)
            val prompt = DeviceTestSupport.awaitResumed<AuthenticateActivity>()
            assertNotNull("the legacy vault did not ask for its credential", prompt)

            instrumentation.runOnMainSync {
                credentialState(prompt!!).change(LEGACY_PIN)
                (AuthenticateActivity::class.java.getDeclaredField("sharedAuthentication").apply { isAccessible = true }
                    .get(prompt) as com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView).selectAction("unlock")
            }

            assertTrue("the PIN credential no longer opened its vault", awaitVaultKey())
            val main = DeviceTestSupport.awaitResumed<MainActivity>()
            assertNotNull("the main screen did not come back", main)
        } finally {
            DeviceTestSupport.finishActivities()
            cleanUp(context)
        }
    }

    @Test
    fun aPasswordUnlockProvidesASeparatePortableBackupKey() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        installPasswordVault(context, PASSWORD)
        try {
            DeviceTestSupport.startActivity(context, MainActivity::class.java)
            val prompt = DeviceTestSupport.awaitResumed<AuthenticateActivity>()
            assertNotNull("the password prompt was not shown", prompt)
            instrumentation.runOnMainSync {
                credentialState(prompt!!).change(PASSWORD)
                (AuthenticateActivity::class.java.getDeclaredField("sharedAuthentication").apply { isAccessible = true }
                    .get(prompt) as com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView).selectAction("unlock")
            }
            assertTrue("the correct password did not unlock", awaitVaultKey())
            val lease = VaultSession.copyBackupKey()
            assertNotNull("the password unlock did not publish a backup key", lease)
            lease!!.use {
                val plaintext = "[]".toByteArray(Charsets.UTF_8)
                val frame = EncryptedBackupHeader.parse(it.key.encrypt(plaintext))
                val recoveryKey = frame.deriveKey(PASSWORD)
                assertTrue(EncryptionHelper.decrypt(recoveryKey, frame.getEncrypted()).contentEquals(plaintext))
            }
            VaultSession.lock()
            assertNull("locking retained the backup key", VaultSession.copyBackupKey())
        } finally {
            DeviceTestSupport.finishActivities()
            cleanUp(context)
        }
    }

    @Test
    fun backgroundTimeCountsTowardsTheInactivityRelock() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val key = installPasswordVault(context, PASSWORD)
        enableInactivityRelock(context, seconds = INACTIVITY_SECONDS)
        try {
            val generation = VaultSession.beginUnlock().generation
            assertTrue("the test session could not be activated",
                VaultSession.activate(key, generation) is SessionCommandResult.Applied)

            DeviceTestSupport.startActivity(context, MainActivity::class.java)
            assertNotNull("MainActivity did not resume on an active session; on screen: " +
                DeviceTestSupport.resumedActivityNames(),
                DeviceTestSupport.awaitResumed<MainActivity>())
            assertNotNull("an active session was dropped on launch", VaultSession.getKey())
            assertNull("the inactivity timeout fired while the screen was in front",
                DeviceTestSupport.awaitResumed<AuthenticateActivity>(timeoutMillis = 500))

            // Another activity in front is the device equivalent of the app being backgrounded;
            // the session must not survive on the strength of the idle timer being paused.
            val cover = DeviceTestSupport.startActivity(context, TestHostActivity::class.java)
            assertNotNull("the covering activity did not resume", DeviceTestSupport.awaitResumed<TestHostActivity>())
            assertNull("covering the screen did not pause MainActivity",
                DeviceTestSupport.awaitResumed<MainActivity>(timeoutMillis = 500))
            SystemClock.sleep(INACTIVITY_SECONDS * 1_000L + 700L)
            // finish(), not finishAndRemoveTask(): the latter finishes every activity in the task,
            // which would destroy MainActivity instead of resuming it.
            instrumentation.runOnMainSync { cover.finish() }

            // MainActivity.onResume hits the expired deadline before it can settle in RESUMED:
            // it revokes the session and immediately starts the prompt, so the observable
            // outcome is the prompt, not a resumed entry list.
            assertNotNull("background time did not trigger the inactivity prompt; on screen: " +
                DeviceTestSupport.resumedActivityNames(),
                DeviceTestSupport.awaitResumed<AuthenticateActivity>())
            assertNull("the idle-expired session still held a vault key", VaultSession.getKey())
            assertNull("the entry list came back after the inactivity timeout",
                DeviceTestSupport.awaitResumed<MainActivity>(timeoutMillis = 1_000))
        } finally {
            DeviceTestSupport.finishActivities()
            cleanUp(context)
        }
    }

    /** Creates a password-encrypted vault and returns the key it was written with. */
    private fun installPasswordVault(context: Context, password: String): SecretKey {
        assumeTrue("a vault already exists; refusing to overwrite it", DatabaseHelper.canInitialize(context))
        DeviceTestSupport.freshPreferences(context)
        val settings = Settings(context)
        val prepared = settings.prepareAuthCredentials(password)
        val key = EncryptionHelper.generateSymmetricKey(prepared.key)
        try {
            assertTrue("password vault initialization failed", DatabaseHelper.changeVaultEncryption(context, null, key, true) { id ->
                VaultCommitDecision.fromCommit(settings.commitVaultSettings(id, Constants.EncryptionType.PASSWORD,
                    Constants.AuthMethod.PASSWORD, prepared, true))
            } is VaultWriteResult.Saved)
        } finally {
            prepared.destroy()
        }
        VaultSession.lock()
        return key
    }

    private fun enableInactivityRelock(context: Context, seconds: Int) {
        com.fairuniversal.offlineotp.Utilities.AppPreferences.getDefaultSharedPreferences(context).edit()
            .putBoolean(context.getString(R.string.settings_key_auth_inactivity), true)
            .putInt(context.getString(R.string.settings_key_auth_inactivity_delay), seconds)
            .commit()
    }

    private fun cleanUp(context: Context) {
        // Let the activities finish (and close their timers) before wiping the vault, otherwise a
        // late inactivity callback could revoke the session of the next test.
        DeviceTestSupport.finishActivities()
        DatabaseHelper.wipeDatabase(context)
        DeviceTestSupport.wipePreferences(context)
    }

    /** The rejected result reaches [activity] after the prompt finishes, so wait for its page. */
    private fun awaitTerminalFailure(activity: android.app.Activity, timeoutMillis: Long = 10_000): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMillis
        while (SystemClock.uptimeMillis() < deadline) {
            instrumentation.waitForIdleSync()
            var shown = false
            instrumentation.runOnMainSync {
                val content = requireNotNull(activity.findViewById<android.view.ViewGroup>(android.R.id.content))
                shown = content.getChildAt(0) is com.fairuniversal.offlineotp.ui.host.TerminalFailureComposeView
            }
            if (shown) return true
            SystemClock.sleep(50)
        }
        return false
    }

    private fun awaitVaultKey(timeoutMillis: Long = 30_000): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMillis
        while (SystemClock.uptimeMillis() < deadline) {
            if (VaultSession.getKey() != null) return true
            SystemClock.sleep(50)
        }
        return false
    }

    private companion object {
        /** The credential an older release's PIN login would have left in the vault. */
        const val LEGACY_PIN = "1234"
        const val PASSWORD = "correct horse battery staple"
        const val INACTIVITY_SECONDS = 4
    }
}
