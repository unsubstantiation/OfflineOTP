import com.fairuniversal.offlineotp.SandboxHarness
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestShape
import com.fairuniversal.offlineotp.ui.theme.ForestTypeScale
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.vault.asSurfaceRow
import com.fairuniversal.offlineotp.ui.vault.toPortable
import com.fairuniversal.offlineotp.ui.vault.toModel
import com.fairuniversal.offlineotp.ui.vault.toEntryInput
import com.fairuniversal.offlineotp.ui.theme.forestColorScheme
import com.fairuniversal.offlineotp.ui.theme.forestShapes
import com.fairuniversal.offlineotp.ui.theme.forestTypography
import com.fairuniversal.offlineotp.Utilities.BiometricKeyStore
import com.fairuniversal.offlineotp.Activities.requestPasswordCsvExport
// Non-authoritative sandbox checks; see scripts/kotlin-sandbox/README.md before trusting a result.
// Runs the converted utility classes on a desktop JVM against hand-written platform stubs and
// mirrors the repository's own tests for them. It is not the Gradle unit/lint/instrumentation
// gate, and no Android behaviour (Handler, KeyEvent, resources) is exercised here.
import com.fairuniversal.offlineotp.Utilities.applySeparateBackupPassword
import com.fairuniversal.offlineotp.Utilities.applyBackupPasswordSource
import com.fairuniversal.offlineotp.Utilities.PolicyChecklist
import com.fairuniversal.offlineotp.Utilities.applyPolicyChecklist
import com.fairuniversal.offlineotp.Utilities.applyAutoBackupMode
import com.fairuniversal.offlineotp.Utilities.applyBackupRetention
import com.fairuniversal.offlineotp.Tasks.AuthenticationError
import com.fairuniversal.offlineotp.Tasks.AuthenticationOutcome
import com.fairuniversal.offlineotp.Tasks.AuthenticationTask
import com.fairuniversal.offlineotp.Tasks.BackupTaskResult
import com.fairuniversal.offlineotp.Tasks.ChangeCredentialsTask
import com.fairuniversal.offlineotp.Tasks.EncryptedBackupTask
import com.fairuniversal.offlineotp.Tasks.LoginEncryptedBackupTask
import com.fairuniversal.offlineotp.Utilities.HardwareKeyDiscovery
import com.fairuniversal.offlineotp.Utilities.HardwareFidoClient
import com.fairuniversal.offlineotp.Utilities.HardwareOathClient
import com.fairuniversal.offlineotp.Utilities.HardwareUnlockEnvelope
import com.fairuniversal.offlineotp.Utilities.HardwareUnlockStore
import com.fairuniversal.offlineotp.Tasks.EncryptedRestoreTask
import com.fairuniversal.offlineotp.Tasks.FinishIntroTask
import com.fairuniversal.offlineotp.Tasks.GenericBackupTask
import com.fairuniversal.offlineotp.Tasks.GenericRestoreTask
import com.fairuniversal.offlineotp.Tasks.TaskCancellation
import com.fairuniversal.offlineotp.Tasks.TaskCompletion
import com.fairuniversal.offlineotp.Tasks.TaskController
import com.fairuniversal.offlineotp.Tasks.TaskFailure
import com.fairuniversal.offlineotp.Tasks.TaskOutcome
import com.fairuniversal.offlineotp.Tasks.TaskStart
import com.fairuniversal.offlineotp.Tasks.TaskState
import com.fairuniversal.offlineotp.Tasks.UiBasedBackgroundTask
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryDraft
import com.fairuniversal.offlineotp.Database.EntryList
import com.fairuniversal.offlineotp.Database.EntryJson
import com.fairuniversal.offlineotp.Database.EntryJsonError
import com.fairuniversal.offlineotp.Database.EntryJsonResult
import com.fairuniversal.offlineotp.Database.ValidatedEntry
import com.fairuniversal.offlineotp.Utilities.EntryThumbnail
import com.fairuniversal.offlineotp.Utilities.BoundedInputReader
import com.fairuniversal.offlineotp.Utilities.AutomaticBackupPruner
import com.fairuniversal.offlineotp.Utilities.BackupHelper
import com.fairuniversal.offlineotp.Utilities.StorageAccessHelper
import com.fairuniversal.offlineotp.Utilities.NotificationHelper
import com.fairuniversal.offlineotp.Utilities.ScanQRCodeFromFile
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.EntryPersistence
import com.fairuniversal.offlineotp.Utilities.EncryptionHelper
import com.fairuniversal.offlineotp.Utilities.KeyStoreHelper
import com.fairuniversal.offlineotp.Utilities.LoginBackupKey
import com.fairuniversal.offlineotp.Utilities.LoginBackupPolicy
import com.fairuniversal.offlineotp.Utilities.MigrationBatchCollector
import com.fairuniversal.offlineotp.Utilities.MigrationPayload
import com.fairuniversal.offlineotp.Utilities.PendingMigrationImport
import com.fairuniversal.offlineotp.Utilities.PendingAutomaticBackup
import com.fairuniversal.offlineotp.domain.PersistenceReadFailure
import com.fairuniversal.offlineotp.Utilities.VaultReadResult
import com.fairuniversal.offlineotp.Utilities.VaultCommitDecision
import com.fairuniversal.offlineotp.domain.PersistenceCommitState
import com.fairuniversal.offlineotp.Utilities.VaultWriteResult
import com.fairuniversal.offlineotp.Utilities.DimensionConverter
import com.fairuniversal.offlineotp.Utilities.SecretKeyWrapper
import com.fairuniversal.offlineotp.Utilities.BoundedOutput
import com.fairuniversal.offlineotp.Utilities.EditorActionHelper
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupHeader
import com.fairuniversal.offlineotp.Utilities.HandlerTimerScheduler
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.BrowserPasswordCsv
import com.fairuniversal.offlineotp.Utilities.PasswordCsvExport
import com.fairuniversal.offlineotp.Utilities.PasswordImport
import com.fairuniversal.offlineotp.domain.EntryRecordAlgorithm
import com.fairuniversal.offlineotp.domain.EntryRecordKind
import com.fairuniversal.offlineotp.Utilities.OtpParseResult
import com.fairuniversal.offlineotp.Utilities.OwnedSecret
import com.fairuniversal.offlineotp.Utilities.SessionCommandResult
import com.fairuniversal.offlineotp.Utilities.SessionController
import com.fairuniversal.offlineotp.domain.SessionFailure
import com.fairuniversal.offlineotp.domain.SessionLockReason
import com.fairuniversal.offlineotp.domain.SessionRejection
import com.fairuniversal.offlineotp.Utilities.SessionState
import com.fairuniversal.offlineotp.Utilities.ValidatedOtp
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.applyPortableAppearance
import com.fairuniversal.offlineotp.Utilities.getPortableAppearanceBlackAuto
import com.fairuniversal.offlineotp.Utilities.ScreenTimerController
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.AndroidPreferencesPort
import com.fairuniversal.offlineotp.Utilities.currentAutoLockSeconds
import com.fairuniversal.offlineotp.Utilities.currentCardDisplaySelection
import com.fairuniversal.offlineotp.Utilities.applyCardDisplaySelection
import com.fairuniversal.offlineotp.Utilities.setSearchValues
import com.fairuniversal.offlineotp.Utilities.PreferencesExport
import com.fairuniversal.offlineotp.Utilities.SshConnection
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import com.fairuniversal.offlineotp.Utilities.Tools
import com.fairuniversal.offlineotp.Utilities.UIHelper
import com.fairuniversal.offlineotp.Activities.BaseActivity
import com.fairuniversal.offlineotp.Activities.PanicResponderActivity
import com.fairuniversal.offlineotp.Activities.SecureCaptureActivity
import com.fairuniversal.offlineotp.Utilities.AboutFlavorLinks
import com.fairuniversal.offlineotp.Receivers.EncryptedBackupBroadcastReceiver
import com.fairuniversal.offlineotp.Tasks.EncryptedBackupWorker
import com.fairuniversal.offlineotp.Utilities.BackupAgent
import com.fairuniversal.offlineotp.Activities.AuthenticateActivity
import com.fairuniversal.offlineotp.Activities.BackupActivity
import com.fairuniversal.offlineotp.Activities.BackgroundTaskActivity
import com.fairuniversal.offlineotp.Activities.IntroScreenActivity
import com.fairuniversal.offlineotp.Activities.MainActivity
import com.fairuniversal.offlineotp.Activities.SettingsActivity
import com.fairuniversal.offlineotp.View.AndroidVaultController
import com.fairuniversal.offlineotp.View.EntryCardEvents
import com.fairuniversal.offlineotp.View.EntryActionDialogs
import com.fairuniversal.offlineotp.R

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import android.widget.Filterable
import android.widget.FrameLayout
import android.widget.ImageButton
import androidx.cardview.widget.CardView
import androidx.documentfile.provider.DocumentFile
import javax.crypto.SecretKey
import java.io.ByteArrayOutputStream
import android.net.Uri
import android.database.Cursor
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.SystemClock
import android.text.TextWatcher
import android.text.method.PasswordTransformationMethod
import android.text.method.TransformationMethod
import android.util.Base64
import android.util.DisplayMetrics
import android.graphics.ColorFilter
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewStub
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.appcompat.app.AppCompatDialog
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentPagerAdapter
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.material.tabs.TabLayout
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.journeyapps.barcodescanner.BarcodeView
import com.mikepenz.aboutlibraries.LibsFragment
import com.google.zxing.BarcodeFormat
import com.google.zxing.ChecksumException
import com.google.zxing.DecodeHintType
import com.google.zxing.FormatException
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.qrcode.QRCodeReader

import android.content.res.Configuration
import android.content.res.Resources
import android.preference.FakeSharedPreferences
import android.preference.PreferenceManager

import org.json.JSONObject

import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.util.Arrays
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private var failures = 0

private fun check(name: String, body: () -> Unit) {
    try {
        body()
        println("PASS  $name")
    } catch (t: Throwable) {
        failures++
        println("FAIL  $name -> $t")
        // A one-line failure is enough for assertions, but a harness bug (a missing stub member, a
        // class that cannot be loaded) is only debuggable with the frame that raised it.
        if (System.getenv("SANDBOX_CHECK_TRACE") != null) t.printStackTrace()
    }
}

private fun expect(condition: Boolean, message: () -> String) {
    if (!condition) throw AssertionError(message())
}

private fun expectThrows(type: Class<out Throwable>, body: () -> Unit) {
    try {
        body()
    } catch (t: Throwable) {
        if (type.isInstance(t)) return
        throw AssertionError("Expected ${type.simpleName}, got ${t.javaClass.name}: ${t.message}")
    }
    throw AssertionError("Expected ${type.simpleName}, nothing was thrown")
}

// --- entry document helpers (the stored JSON format) -------------------------------------------

// The seed "1234567890": canonical, unpadded Base32; every fixture below uses it.
private const val ENTRY_SEED = "GEZDGNBVGY3TQOJQ"

/** The document the previous Java serializer produced for a TOTP entry, in field order. */
private const val STORED_ENTRY_JSON =
    "{\"secret\":\"IRQXGICTPFZXIZLNEBUXG5BAONUWG2DFOI======\",\"issuer\":\"\"," +
            "\"label\":\"5 von 5 Sterne\",\"digits\":6,\"type\":\"TOTP\",\"algorithm\":\"SHA1\"," +
            "\"thumbnail\":\"Default\",\"last_used\":0,\"used_frequency\":0,\"period\":30" +
            "}"

private fun entryDocument(secret: String = ENTRY_SEED, label: String = "synthetic"): JSONObject =
    JSONObject().put("secret", secret).put("label", label)

private fun entryValue(json: JSONObject): ValidatedEntry {
    val result = EntryJson.parse(json)
    expect(result is EntryJsonResult.Success, { "expected a parsed entry, got ${result}" })
    return (result as EntryJsonResult.Success).value
}

private fun entryError(json: JSONObject): EntryJsonError {
    val result = EntryJson.parse(json)
    expect(result is EntryJsonResult.Failure, { "expected a rejected entry, got Success" })
    return (result as EntryJsonResult.Failure).error
}

private fun ascii(text: String): ByteArray = text.toByteArray(StandardCharsets.US_ASCII)

// --- independent OTP implementation used to cross-check the converted class -------------------

private fun ownHash(algorithm: String, key: ByteArray, data: ByteArray): ByteArray {
    val mac = Mac.getInstance("Hmac$algorithm")
    mac.init(SecretKeySpec(key, "Hmac$algorithm"))
    return mac.doFinal(data)
}

private fun ownTruncated(algorithm: String, key: ByteArray, counter: Long): Int {
    val hash = ownHash(algorithm, key, ByteBuffer.allocate(8).putLong(counter).array())
    val offset = hash[hash.size - 1].toInt() and 0xF
    return ((hash[offset].toInt() and 0x7F) shl 0x18) or
            ((hash[offset + 1].toInt() and 0xFF) shl 0x10) or
            ((hash[offset + 2].toInt() and 0xFF) shl 0x08) or
            (hash[offset + 3].toInt() and 0xFF)
}

private fun ownTotp(algorithm: String, key: ByteArray, period: Int, time: Long, digits: Int, offset: Int): Int {
    val div = Math.pow(10.0, digits.toDouble()).toInt()
    return ownTruncated(algorithm, key, time / period + offset) % div
}

private fun ownSteam(algorithm: String, key: ByteArray, period: Int, time: Long, offset: Int): String {
    val alphabet = "23456789BCDFGHJKMNPQRTVWXY"
    var fullToken = ownTruncated(algorithm, key, time / period + offset)
    val builder = StringBuilder()
    repeat(5) {
        builder.append(alphabet[fullToken % alphabet.length])
        fullToken /= alphabet.length
    }
    return builder.toString()
}

private fun ownMotp(pin: String, secret: String, epoch: Long, offset: Int): String {
    val text = ((epoch / 10) + offset).toString() + secret + pin
    val digest = MessageDigest.getInstance("MD5").digest(text.toByteArray())
    val hex = StringBuilder()
    for (b in digest) hex.append(String.format("%02x", b.toInt() and 0xFF))
    return hex.substring(0, 6)
}

// --- reflection helpers for the Java-visible API shapes ---------------------------------------

private fun methodSignature(method: Method): String {
    val parameters = method.parameterTypes.joinToString(",") { it.simpleName }
    val prefix = if (Modifier.isStatic(method.modifiers)) "static " else ""
    return "$prefix${method.returnType.simpleName} ${method.name}($parameters)"
}

/**
 * The public methods of a type, by signature.
 *
 * A method whose signature names a type this sandbox cannot load (a platform class without a stub)
 * cannot be resolved here. Such a method is skipped and asserted by name and arity instead; see
 * expectMethodArity. Utilities/Constants is compiled from Kotlin, so its enums load.
 */
private fun publicMethods(type: Class<*>): List<String> =
        type.declaredMethods.filter { Modifier.isPublic(it.modifiers) }
                .mapNotNull { method ->
                    try {
                        methodSignature(method)
                    } catch (error: NoClassDefFoundError) {
                        null
                    }
                }.sorted()

private val INT_TYPE: Class<*> = Int::class.javaPrimitiveType!!
private val LONG_TYPE: Class<*> = Long::class.javaPrimitiveType!!
private val BOOLEAN_TYPE: Class<*> = Boolean::class.javaPrimitiveType!!

private fun field(type: Class<*>, name: String): java.lang.reflect.Field? =
        type.declaredFields.firstOrNull { it.name == name }

private fun expectField(type: Class<*>, name: String, fieldType: Class<*>, isStatic: Boolean) {
    val found = field(type, name) ?: throw AssertionError("Missing field ${type.simpleName}.$name")
    expect(found.type == fieldType, { "${type.simpleName}.$name type ${found.type} != $fieldType" })
    expect(Modifier.isStatic(found.modifiers) == isStatic, { "${type.simpleName}.$name static mismatch" })
    if (isStatic) expect(Modifier.isFinal(found.modifiers), { "${type.simpleName}.$name is not final" })
}

private fun expectPublicFieldValue(type: Class<*>, name: String, expected: Any, fieldType: Class<*>, isStatic: Boolean) {
    expectField(type, name, fieldType, isStatic)
    val found = field(type, name)!!
    found.isAccessible = true
    val actual = found.get(if (Modifier.isStatic(found.modifiers)) null else null)
    expect(actual == expected, { "${type.simpleName}.$name = $actual, expected $expected" })
}

private fun expectMethod(type: Class<*>, signature: String) {
    expect(publicMethods(type).contains(signature), { "${type.simpleName} is missing [$signature]; has ${publicMethods(type)}" })
}

/** Asserts that a public method exists, without resolving its parameter types. */
private fun expectMethodArity(type: Class<*>, name: String, parameterCount: Int) {
    expectDeclaredMethod(type, name, parameterCount) { Modifier.isPublic(it) }
}

private fun expectDeclaredMethod(type: Class<*>, name: String, parameterCount: Int,
                                 visibility: (Int) -> Boolean) {
    val found = type.declaredMethods.any {
        it.name == name && it.parameterCount == parameterCount && visibility(it.modifiers)
    }
    expect(found, { "${type.simpleName} is missing a $name() with $parameterCount parameter(s)" })
}


/**
 * Finds a host method by its Kotlin name, tolerating Kotlin's JVM mangling of internal declarations
 * (`name$module`) and the host split moving dialog/import/view wiring into top-level extensions in
 * the sibling `MainActivity*Kt` files. Member lookups still hit [MainActivity] first.
 */
private fun findHostMethod(simpleName: String, vararg parameterTypes: Class<*>): Method {
    val facades = buildList {
        add(MainActivity::class.java)
        for (name in listOf("MainActivityDialogsKt", "MainActivityImportExportKt", "MainActivityVaultViewKt")) {
            try {
                add(Class.forName("com.fairuniversal.offlineotp.Activities.$name"))
            } catch (_: ClassNotFoundException) {
                // facade absent in this source list; its extensions cannot match anyway
            }
        }
    }
    fun isSimpleNameMatch(name: String): Boolean {
        if (name == simpleName) return true
        if (!name.startsWith("$simpleName$")) return false
        // Kotlin mangles `internal` declarations as `name$module`; synthetic lambdas/bridges
        // carry further `$` segments or a `$default` suffix and are not the declaration itself.
        val suffix = name.substringAfter("$simpleName$")
        return suffix.isNotEmpty() && !suffix.contains('$') && suffix != "default"
    }

    for (facade in facades) {
        facade.declaredMethods
            .filter { isSimpleNameMatch(it.name) }
            .sortedByDescending { if (it.name == simpleName) 1 else 0 }
            .firstOrNull {
                it.parameterTypes.takeLast(parameterTypes.size) == parameterTypes.toList() &&
                    it.parameterCount >= parameterTypes.size
            }?.let { return it }
    }
    throw NoSuchMethodException(simpleName)
}

private fun Method.invokeFor(activity: Any, vararg args: Any?): Any? {
    isAccessible = true
    if (Modifier.isStatic(modifiers)) {
        val all = arrayOfNulls<Any?>(args.size + 1)
        all[0] = activity
        args.copyInto(all, 1)
        return invoke(null, *all)
    }
    return invoke(activity, *args)
}

// --- fake scheduler for the timer controller --------------------------------------------------

private class FakeScheduler : ScreenTimerController.Scheduler {
    private val pending = LinkedHashMap<Runnable, Long>()
    private var now = 0L

    override fun postDelayed(runnable: Runnable, delayMillis: Long) {
        pending[runnable] = now + delayMillis
        lastPosted = runnable
    }

    override fun remove(runnable: Runnable) {
        pending.remove(runnable)
    }

    override fun elapsedRealtime(): Long = now

    /** Runs every callback that comes due, moving the virtual clock forward. */
    fun advance(millis: Long) {
        val target = now + millis
        while (true) {
            val next = pending.entries.filter { it.value <= target }.minByOrNull { it.value } ?: break
            pending.remove(next.key)
            now = next.value
            next.key.run()
        }
        now = target
    }

    /** Moves the clock without running callbacks (device asleep). */
    fun skip(millis: Long) {
        now += millis
    }

    var lastPosted: Runnable? = null
        private set

    fun runNext(): Boolean {
        val next = pending.entries.minByOrNull { it.value } ?: return false
        pending.remove(next.key)
        next.key.run()
        return true
    }

    fun scheduledCount(): Int = pending.size
}

/** Captures what a listener posts; the platform view would schedule it on its handler. */
private class FakeView : View() {
    val posted = ArrayList<Runnable>()
    var lastDelay = -1L
        private set

    override fun postDelayed(runnable: Runnable, delayMillis: Long): Boolean {
        posted.add(runnable)
        lastDelay = delayMillis
        return true
    }
}


// --- fakes for the dialog and password helper checks ------------------------------------------


private class RecordingInputMethodManager : InputMethodManager() {
    val shownViews = ArrayList<View>()
    val hiddenTokens = ArrayList<IBinder?>()
    var toggles = 0

    override fun showSoftInput(view: View, flags: Int): Boolean {
        shownViews.add(view)
        return true
    }

    override fun hideSoftInputFromWindow(windowToken: IBinder?, flags: Int): Boolean {
        hiddenTokens.add(windowToken)
        return true
    }

    override fun toggleSoftInput(showFlags: Int, hideFlags: Int) {
        toggles++
    }
}

private class FakeUiContext : Context() {
    val imm = RecordingInputMethodManager()

    override fun getSystemService(name: String): Any? {
        return if (name == Context.INPUT_METHOD_SERVICE) imm else null
    }
}

private class FakePasswordInput : TextInputEditText() {
    val selections = ArrayList<Int>()

    override var transformationMethod: TransformationMethod? = null
    override val selectionEnd: Int = 7

    override fun setSelection(index: Int) {
        selections.add(index)
    }
}


// --- fakes for the background runner checks ----------------------------------------------------

/** Waits until the worker thread has queued its delivery on the fake main loop. */
private fun awaitQueuedDelivery() {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
    while (Handler.posted.isEmpty() && System.nanoTime() < deadline) Thread.sleep(10)
    expect(!Handler.posted.isEmpty(), { "the runner never queued a delivery" })
}

/** Synchronously runs what the runner posted until the fake main queue stays empty. */
private fun drainMainThreadDeliveries() {
    var rounds = 0
    while (rounds++ < 50) {
        var ran = false
        while (true) {
            val runnable = Handler.posted.poll() ?: break
            ran = true
            runnable.run()
        }
        if (!ran) break
    }
}

private class BlockingRunnerTask(fallback: String) : UiBasedBackgroundTask<String>(fallback) {
    val started = CountDownLatch(1)
    val release = CountDownLatch(1)
    val discarded = AtomicInteger(0)
    val discardedOnce = CountDownLatch(1)
    val cleanupRuns = AtomicInteger(0)

    override fun doInBackground(): String {
        started.countDown()
        try {
            release.await(5, TimeUnit.SECONDS)
        } catch (interrupted: InterruptedException) {
            // Unwind after the interrupt; the late value must still be disposed, like on device.
        }
        return "late-value"
    }

    override fun discardResult(result: String) {
        if (discarded.incrementAndGet() == 1) discardedOnce.countDown()
    }

    override fun onCancellation() {
        cleanupRuns.incrementAndGet()
    }
}

private class FailingRunnerTask(fallback: String, private val failure: IllegalStateException) : UiBasedBackgroundTask<String>(fallback) {
    override fun doInBackground(): String = throw failure
}

private class NullRunnerTask(fallback: String?) : UiBasedBackgroundTask<String?>(fallback) {
    override fun doInBackground(): String? = null
}

/** A task that finishes at once and records that it ran and that it was canceled. */
private class RecordingTask : UiBasedBackgroundTask<String>("failed") {
    /** Whether the worker thread ran the task. */
    @Volatile
    var started: Boolean = false

    /** Whether the task was canceled. */
    @Volatile
    var canceled: Boolean = false

    override fun doInBackground(): String {
        started = true
        return "done"
    }

    override fun onCancellation() {
        canceled = true
    }
}

/** A task that runs until it is canceled, and records that it ran and that it was canceled. */
private class BlockingRecordingTask : UiBasedBackgroundTask<String>("failed") {
    /** Whether the worker thread ran the task. */
    @Volatile
    var started: Boolean = false

    /** Whether the task was canceled. */
    @Volatile
    var canceled: Boolean = false

    override fun doInBackground(): String {
        started = true
        try {
            // The cancellation interrupts the worker.
            Thread.sleep(5000)
        } catch (interrupted: InterruptedException) {
            // Unwind after the interrupt.
        }
        return "done"
    }

    override fun onCancellation() {
        canceled = true
    }
}

// --- fake document provider for the storage helper -------------------------------------------

/** A `content:` URI built through the replicated `Uri.Builder` (the stub's `parse` stays inert). */
private fun contentUri(vararg segments: String): Uri {
    val builder = Uri.Builder().scheme("content").authority("org.example.documents")
    for (segment in segments) builder.appendPath(segment)
    return builder.build()
}

/** A `file:` URI over an absolute path, one segment at a time so `..` survives unnormalized. */
private fun fileUri(path: String): Uri {
    val builder = Uri.Builder().scheme("file")
    for (segment in path.split('/').filter { it.isNotEmpty() }) builder.appendPath(segment)
    return builder.build()
}

/** Serves one row (or none) of document metadata and records that it was closed. */
private class FakeCursor(private val displayName: String?, private val hasRow: Boolean = true,
                         private val column: Int = 0) : Cursor {
    var closed = false
    override fun moveToFirst(): Boolean = hasRow
    override fun moveToNext(): Boolean = false
    override fun getColumnIndex(columnName: String?): Int =
        if (columnName == OpenableColumns.DISPLAY_NAME) column else -1
    override fun getColumnIndexOrThrow(columnName: String?): Int = getColumnIndex(columnName)
    override fun getString(columnIndex: Int): String? = displayName
    override fun getInt(columnIndex: Int): Int = 0
    override fun isNull(columnIndex: Int): Boolean = displayName == null
    override fun close() {
        closed = true
    }
}

/** Records every provider call; writes go to [target] through the replicated descriptor. */
private class FakeResolver : android.content.ContentResolver() {
    val calls = ArrayList<String>()
    var target: File? = null
    var descriptor: ParcelFileDescriptor? = null
    var failure: RuntimeException? = null
    var cursor: Cursor? = null
    var projection: List<String>? = null
    var input: InputStream? = null
    var readWrittenDocument = false

    override fun openFileDescriptor(uri: Uri?, mode: String?): ParcelFileDescriptor? {
        calls.add("open $mode")
        failure?.let { throw it }
        val file = target ?: return null
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode)).also { descriptor = it }
    }

    override fun query(uri: Uri?, projection: Array<String>?, selection: String?,
                       selectionArgs: Array<String>?, sortOrder: String?): Cursor? {
        calls.add("query")
        this.projection = projection?.toList()
        failure?.let { throw it }
        return cursor
    }

    override fun openInputStream(uri: Uri?): InputStream? {
        calls.add("read")
        failure?.let { throw it }
        return if (readWrittenDocument) target?.inputStream() else input
    }
}

private class FakeStorageContext(val resolver: FakeResolver, private val cache: File) : Context() {
    override fun getContentResolver(): android.content.ContentResolver = resolver
    override fun getCacheDir(): File = cache
}

/** Answers the permission checks from a script and counts how often it was asked. */
private class ScriptedPermission(private val refuseAt: Int = -1) : java.util.function.BooleanSupplier {
    var asked = 0
    override fun getAsBoolean(): Boolean {
        asked++
        return asked != refuseAt
    }
}

/** A stream that reports whether it was closed. */
private class ClosingStream(bytes: ByteArray) : ByteArrayInputStream(bytes) {
    var closed = false
    override fun close() {
        closed = true
        super.close()
    }
}

/** Produces [size] zero bytes lazily, so an oversized document needs no large fixture. */
private class ZeroStream(private val size: Long) : InputStream() {
    private var produced = 0L
    override fun read(): Int = if (produced++ < size) 0 else -1
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (produced >= size) return -1
        val count = minOf(length.toLong(), size - produced).toInt()
        java.util.Arrays.fill(buffer, offset, offset + count, 0.toByte())
        produced += count
        return count
    }
}

// --- crypto/keystore helper fixtures (fifteenth batch) ------------------------------------------

/**
 * The GCM nonce length and the backup iteration bounds. Constants.kt holds the real values as
 * `internal const val`s; these are an independent expectation, kept equal by the Python guards.
 */
private const val ENCRYPTION_IV_BYTES = 12
private const val BACKUP_ITERATIONS_MIN = 140000
private const val BACKUP_ITERATIONS_MAX = 160000
private const val AUTH_ITERATIONS_MIN = 30000

private fun hex(bytes: ByteArray): String = bytes.joinToString("") { String.format("%02x", it.toInt() and 0xFF) }

/** Independent PBKDF2-HMAC-SHA1 derivation used to cross-check the converted credential factory. */
private fun ownPbkdf2(password: String, salt: ByteArray, iterations: Int, lengthBytes: Int): ByteArray {
    val spec = PBEKeySpec(password.toCharArray(), salt, iterations, lengthBytes * 8)
    try {
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
    } finally {
        spec.clearPassword()
    }
}

/**
 * The Java callers compile against the static forwarder, so assert exactly that one. Candidates are
 * filtered by name and arity before their parameter types are read, so overloads that mention a
 * type without a class file (a platform class without a stub) cannot break the lookup for the ones
 * that do load.
 */
private fun staticMethod(type: Class<*>, name: String, parameters: List<Class<*>>): Method {
    for (candidate in type.declaredMethods.filter {
        it.name == name && Modifier.isStatic(it.modifiers) && it.parameterCount == parameters.size
    }) {
        val types = try { candidate.parameterTypes.toList() } catch (_: Throwable) { null } ?: continue
        if (types == parameters) return candidate
    }
    throw AssertionError("${type.simpleName}.$name(${parameters.joinToString(",") { it.simpleName }}) is missing")
}

/**
 * The Java-visible surface of a compiled class, read from its own class file.
 *
 * `Class.getDeclaredMethods()` resolves each declared signature eagerly, so a class whose signature
 * names a type this sandbox cannot load cannot be described by reflection: the JVM throws while
 * collecting the members, before a name is compared. Parsing the class file reports the same names,
 * descriptors and access flags without resolving a single referenced type, which is exactly what a
 * Java caller compiles against.
 */
private class CompiledClass(bytes: ByteArray) {
    class Member(val name: String, val descriptor: String, val flags: Int) {
        /** `getBoolean(IZ)Z` for a method, `context Landroid/content/Context;` for a field. */
        val signature: String get() = if (descriptor.startsWith("(")) name + descriptor else "$name $descriptor"
        val isPublic: Boolean get() = Modifier.isPublic(flags)
        val isPrivate: Boolean get() = Modifier.isPrivate(flags)
        val isStatic: Boolean get() = Modifier.isStatic(flags)
        val isFinal: Boolean get() = Modifier.isFinal(flags)

        /** Kotlin's own artefacts: `..$lambda$0`, accessors of a companion holder. */
        val isSynthetic: Boolean get() = name.contains('$')
    }

    private val input = DataInputStream(ByteArrayInputStream(bytes))
    private val utf8 = HashMap<Int, String>()
    private val classNames = HashMap<Int, Int>()

    val flags: Int
    val name: String
    val superName: String
    val fields: List<Member>
    val methods: List<Member>

    init {
        if (input.readInt() != 0xCAFEBABE.toInt()) throw AssertionError("not a class file")
        input.readUnsignedShort()                       // minor_version
        input.readUnsignedShort()                       // major_version
        val poolSize = input.readUnsignedShort()
        var index = 1
        while (index < poolSize) {
            when (val tag = input.readUnsignedByte()) {
                1 -> utf8[index] = readUtf8()
                3, 4 -> skip(4)
                5, 6 -> { skip(8); index++ }            // eight-byte constants occupy two slots
                7 -> classNames[index] = input.readUnsignedShort()
                8, 16, 19, 20 -> skip(2)
                9, 10, 11, 12, 17, 18 -> skip(4)
                15 -> skip(3)
                else -> throw AssertionError("unknown constant pool tag $tag")
            }
            index++
        }
        flags = input.readUnsignedShort()
        name = className(input.readUnsignedShort())
        superName = className(input.readUnsignedShort())
        skip(input.readUnsignedShort() * 2)             // interfaces
        fields = readMembers()
        methods = readMembers()
    }

    val publicMembers: List<Member> get() = methods.filter { it.isPublic && !it.isSynthetic }
    val privateMembers: List<Member> get() = methods.filter { it.isPrivate && !it.isSynthetic }

    private fun readMembers(): List<Member> {
        val members = ArrayList<Member>()
        repeat(input.readUnsignedShort()) {
            val accessFlags = input.readUnsignedShort()
            val memberName = utf8.getValue(input.readUnsignedShort())
            val descriptor = utf8.getValue(input.readUnsignedShort())
            readAttributes()
            members.add(Member(memberName, descriptor, accessFlags))
        }
        return members
    }

    /** Attributes (code, exceptions, …) are not needed, but their lengths have to be walked over. */
    private fun readAttributes() {
        repeat(input.readUnsignedShort()) {
            input.readUnsignedShort()
            skip(input.readInt())
        }
    }

    private fun readUtf8(): String {
        val bytes = ByteArray(input.readUnsignedShort())
        input.readFully(bytes)
        return bytes.toString(Charsets.UTF_8)
    }

    private fun className(index: Int): String = utf8.getValue(classNames.getValue(index))

    private fun skip(count: Int) {
        input.skipBytes(count)
    }
}

/** Reads the class file the class loader holds for [type]. */
private fun compiledClass(type: Class<*>): CompiledClass {
    val entry = type.name.substringAfterLast('.') + ".class"
    val stream = type.getResourceAsStream(entry)
            ?: throw AssertionError("no class file for ${type.name}")
    return stream.use { CompiledClass(it.readBytes()) }
}

private fun expectThrowsClause(type: Class<*>, name: String, parameters: List<Class<*>>, vararg declared: Class<out Throwable>) {
    val method = staticMethod(type, name, parameters)
    expect(method.exceptionTypes.toSet() == declared.toSet(),
            { "${type.simpleName}.$name throws ${method.exceptionTypes.toList()}, expected ${declared.toList()}" })
}

// --- converted settings facade -------------------------------------------------------------------

/**
 * The preference-key and default-value view for `Settings`, which addresses everything through
 * string resources: keys are distinct synthetic strings per id and the *default* strings the
 * code parses into enums carry the values `app/src/main/res/values/settings.xml` declares, so an
 * empty store behaves like a fresh install. Every lookup is recorded so a check can assert which
 * resource an accessor resolved.
 */
private fun settingsDefaultValue(id: Int): String? = when (id) {
    R.string.settings_default_encryption -> "keystore"
    R.string.settings_default_lang -> "system"
    R.string.settings_default_theme_mode -> "auto"
    R.string.settings_default_theme -> "light"
    R.string.settings_default_label_display -> "truncate"
    R.string.settings_default_card_layout -> "default"
    R.string.settings_default_tap_single -> "nothing"
    R.string.settings_default_tap_double -> "nothing"
    R.string.settings_default_thumbnail_size -> "46dp"
    R.string.settings_default_split_group_size -> "3"
    R.string.settings_default_auto_backup_password_enc -> "off"
    else -> null
}

private class SettingsResources(
    private val consulted: MutableList<Int>,
    private val config: Configuration
) : Resources() {

    override fun getInteger(id: Int): Int = when (id) {
        // settings.xml: settings_default_auth_inactivity_delay / settings_default_tap_to_reveal_timeout / settings_default_label_size
        R.integer.settings_default_auth_inactivity_delay -> 600
        R.integer.settings_default_tap_to_reveal_timeout -> 30
        R.integer.settings_min_tap_to_reveal_timeout -> 5
        R.integer.settings_max_tap_to_reveal_timeout -> 60
        R.integer.settings_default_label_size -> 18
        R.integer.settings_auth_min_inactivity_delay -> 10
        R.integer.settings_auth_max_inactivity_delay -> 3600
        else -> id
    }

    override fun getString(id: Int): String {
        consulted.add(id)
        return settingsDefaultValue(id) ?: "res:" + id
    }

    override fun getStringArray(id: Int): Array<String> =
        when (id) {
            R.array.settings_entries_auth -> arrayOf("None", "Password", "Device")
            R.array.settings_entries_encryption -> arrayOf("KeyStore", "Password")
            R.array.settings_values_encryption -> arrayOf("keystore", "password")
            R.array.settings_entries_lang -> arrayOf("System", "Asturianu", "Bahasa Indonesia", "Català", "Deutsch", "English", "Español", "Euskara", "Français", "Galego", "Italiano", "Magyar", "Nederlands", "Polski", "Português (Brasil)", "Slovenčina", "Slovenščina", "Svenska", "Türkçe", "Čeština", "Ελληνικά", "Русский", "Українська", "български", "српски", "עִברִית", "العربية", "فارسی", "हिन्दी", "日本語", "简体中文", "繁體中文")
            R.array.settings_values_lang -> arrayOf("system", "ast", "in", "ca", "de", "en", "es", "eu", "fr", "gl", "it", "hu", "nl", "pl", "pt_BR", "sk", "sl", "sv", "tr", "cs", "el", "ru", "uk", "bg", "sr", "iw", "ar", "fa", "hi", "ja", "zh_CN", "zh_TW")
            R.array.settings_entries_panic -> arrayOf("Wipe accounts", "Reset settings")
            R.array.settings_values_panic -> arrayOf("accounts", "settings")
            R.array.settings_entries_backup_broadcasts -> arrayOf("Encrypted backups")
            R.array.settings_values_backup_broadcasts -> arrayOf("encrypted")
            R.array.settings_entries_auto_backup_password_enc -> arrayOf("Off", "New entries", "Any edits")
            R.array.settings_values_auto_backup_password_enc -> arrayOf("off", "new_entries", "all_edits")
            R.array.settings_entries_auto_backup_keep -> arrayOf("Off", "Keep 5", "Keep 10", "Keep 20", "Keep 50")
            R.array.settings_values_auto_backup_keep -> arrayOf("0", "5", "10", "20", "50")
            R.array.settings_entries_black_auto -> arrayOf("Use dark theme", "Use black theme")
            R.array.settings_values_black_auto -> arrayOf("false", "true")
            R.array.settings_entries_theme_mode -> arrayOf("Automatic", "Manual")
            R.array.settings_values_theme_mode -> arrayOf("auto", "manual")
            R.array.settings_entries_theme -> arrayOf("Light", "Dark", "Black")
            R.array.settings_values_theme -> arrayOf("light", "dark", "black")
            R.array.settings_defaults_search_includes -> arrayOf("label", "issuer")
            R.array.settings_entries_tap -> arrayOf("Nothing", "Reveal/Hide", "Copy", "Copy and go to background", "Share as keystrokes")
            else -> emptyArray()
        }

    override val displayMetrics: DisplayMetrics get() = METRICS

    override val configuration: Configuration get() = config

    companion object {
        /** 2x density, so the "46dp" default resolves to 92 px and the checks can see the formula run. */
        val METRICS: DisplayMetrics = DisplayMetrics().apply {
            density = 2.0f
            scaledDensity = 2.0f
            xdpi = 320f
            ydpi = 320f
        }
    }
}

/** Context whose resource strings are the preference keys themselves, plus the default values above. */
private open class SettingsContext : Context() {
    val consulted = ArrayList<Int>()
    val config = Configuration()
    private val settingsResources = SettingsResources(consulted, config)

    override val resources: Resources get() = settingsResources

    override fun getString(resId: Int): String {
        consulted.add(resId)
        return settingsDefaultValue(resId) ?: settingsKey(resId)
    }

    /**
     * The formatted overload keeps the arguments, so a check can see what a content description
     * or a hint was built from (the platform substitutes them into the string resource).
     */
    override fun getString(resId: Int, vararg formatArgs: Any?): String {
        consulted.add(resId)
        val base = settingsDefaultValue(resId) ?: settingsKey(resId)
        return if (formatArgs.isEmpty()) base else base + " " + formatArgs.joinToString(" ")
    }
}

/**
 * Context for the converted components: it reads the settings like [SettingsContext] and hands
 * out a recording notification manager, so a check can see which message was posted.
 */
private class BackupSettingsContext(private val resolver: FakeResolver) : SettingsContext() {
    override fun getContentResolver(): android.content.ContentResolver = resolver
}

private class ComponentContext : SettingsContext() {
    /** The notifications that were posted through this context. */
    val notifications = NotificationManager()

    override fun getSystemService(name: String): Any? =
        if (name == Context.NOTIFICATION_SERVICE) notifications else null
}

/**
 * The converted base activity, driven by the checks: it reads the settings like
 * [SettingsContext] and records what the base class delivered.
 */
private class ScreenActivity : BaseActivity() {
    /** How often the vault lock was delivered to the activity. */
    var lockEvents = 0

    /** How often the screen-off callback was delivered. */
    var screenOffEvents = 0

    /** Whether the activity requires an open vault session. */
    var requiresSession: Boolean = false

    /** Whether the activity is closed when the screen turns off. */
    var destroyOnScreenOff: Boolean = true

    /** The settings of the activity are read from the in-memory store. */
    override fun getString(resId: Int): String = settingsKey(resId)

    fun create() {
        onCreate(null)
    }

    fun resume() {
        onResume()
    }

    fun destroy() {
        onDestroy()
    }

    /** Runs the deliveries that were posted to the UI thread. */
    fun drainUiThread() {
        while (uiThreadDeliveries.isNotEmpty()) uiThreadDeliveries.removeAt(0).run()
    }

    override fun requiresVaultSession(): Boolean = requiresSession

    override fun onVaultLocked() {
        lockEvents++
    }

    override fun shouldDestroyOnScreenOff(): Boolean = destroyOnScreenOff
}

/** The preference key the fake context maps a resource id to. */
private fun settingsKey(resId: Int): String = "key:" + resId

/**
 * The converted panic responder, driven by the checks: it answers with a controllable intent and
 * reads the settings like [SettingsContext].
 */
private class PanicActivity : PanicResponderActivity() {
    /** The intent the activity was started with. */
    var launchIntent: Intent? = null

    override fun getIntent(): Intent? = launchIntent

    override fun getString(resId: Int): String = settingsKey(resId)

    fun create() {
        onCreate(null)
    }
}

/**
 * The converted QR scanner activity, driven by the checks: it reads the settings like
 * [SettingsContext] and hands out its window, so the checks can see the flags.
 */
private class ScannerActivity : SecureCaptureActivity() {
    /** The resources the activity reads; the checks read the applied locale from them. */
    val config = Configuration()

    override fun getString(resId: Int): String = settingsKey(resId)

    override val resources: Resources get() = ScannerResources(config)

    var cameraPermission = android.content.pm.PackageManager.PERMISSION_DENIED
    override fun checkSelfPermission(permission: String): Int = cameraPermission
    fun initialize() { onCreate(null) }
    fun grantCamera() {
        cameraPermission = android.content.pm.PackageManager.PERMISSION_GRANTED
        onRequestPermissionsResult(6420, arrayOf(android.Manifest.permission.CAMERA), intArrayOf(cameraPermission))
    }
    fun denyCamera() {
        onRequestPermissionsResult(6420, arrayOf(android.Manifest.permission.CAMERA),
            intArrayOf(android.content.pm.PackageManager.PERMISSION_DENIED))
    }
    fun destroyScanner() { onDestroy() }

}

/** Scanner resources keep a separate configuration; the sandbox records localized wrapping on Context. */
private class ScannerResources(private val config: Configuration) : Resources() {
    override val configuration: Configuration get() = config
}

/**
 * Runs the block with the vault transaction poisoned. The converted construction runs
 * `DatabaseHelper.recoverPendingDatabase`, and the pending-file transaction it would otherwise
 * touch refuses to run here (FileHelper over the AtomicFile stand-in), so a dropped short-circuit
 * would fail loudly.
 */
private fun <T> withPoisonedTransaction(block: () -> T): T {
    val poison = DatabaseHelper::class.java.getDeclaredField("saveAdmission")
    poison.isAccessible = true
    // The flag is restored, not cleared: a nested block (a settings fixture inside a component
    // check) must not un-poison the block around it.
    val admission = poison.get(null) as com.fairuniversal.offlineotp.domain.VaultMutationAdmission
    val blocked = admission.javaClass.getDeclaredField("blocked").apply { isAccessible = true }
    val previous = blocked.getBoolean(admission)
    admission.quarantine()
    try {
        return block()
    } finally {
        blocked.setBoolean(admission, previous)
    }
}

/** One clean in-memory preference store plus the `Settings` instance reading and writing it. */
private class SettingsFixture(fixtureContext: SettingsContext = SettingsContext()) {
    val context: SettingsContext = fixtureContext
    val settings: Settings
    val store: FakeSharedPreferences

    init {
        PreferenceManager.reset()
        settings = withPoisonedTransaction { Settings(context) }
        store = PreferenceManager.getDefaultSharedPreferences(context) as FakeSharedPreferences
    }

    fun seed(resId: Int, value: String) {
        store.edit().putString(settingsKey(resId), value).commit()
    }

    fun seed(resId: Int, value: Boolean) {
        store.edit().putBoolean(settingsKey(resId), value).commit()
    }

    fun stored(resId: Int): String? = store.getString(settingsKey(resId), null)

    fun storedSet(resId: Int): MutableSet<String> = HashSet(store.getStringSet(settingsKey(resId), emptySet())!!)
}

// --- fakes for the about-screen checks ----------------------------------------------------------

/** The intro wizard, with the protected lifecycle method the platform calls for the check. */
private class IntroWizard : IntroScreenActivity() {
    fun createWizard() {
        onCreate(null)
    }
}

/** Step wording for the shared wizard checks; the text is irrelevant to the guards. */
private fun wizardStrings() = com.fairuniversal.offlineotp.ui.unlock.SharedSetupWizardStrings(
    welcomeTitle = "Welcome", welcomeDescription = "Welcome description",
    passwordTitle = "Password", passwordDescription = "Password description",
    passwordLabel = "Password", confirmationLabel = "Confirm",
    createLabel = "Create", restoreLabel = "Restore",
    completionTitle = "Choose", completionMessage = "Choose a step",
    progressTitle = "Working", progressMessage = "Working description",
    failedTitle = "Failed", doneTitle = "Done", doneMessage = "Done description")

/** A shared wizard wired to the given callbacks, as the intro activity wires it. */
private fun setupWizard(
    validate: (String, String) -> String? = { _, _ -> null },
    finish: () -> Unit = {},
    create: (String) -> Unit = {},
    restore: () -> Unit = {}
) = com.fairuniversal.offlineotp.ui.host.SetupWizardComposeView(android.app.Activity(), wizardStrings(),
    com.fairuniversal.offlineotp.ui.unlock.SharedSetupStrings(), validate, finish, create, restore)

/** An inflated entry card: scripted children per id, so the card binding can be observed. */
private class CardRoot : View() {
    val children = HashMap<Int, View>()

    @Suppress("UNCHECKED_CAST")
    override fun <T : View> findViewById(id: Int): T? = children[id] as T?
}

/** Scripted activity views for the manual editor. */
private class ManualDialogHost : MainActivity() {
    val container = FrameLayout(this)

    @Suppress("UNCHECKED_CAST")
    override fun <T : View> findViewById(id: Int): T? = when (id) {
        android.R.id.content -> container as T?
        else -> null
    }
}

/** A manually assembled editor layout; it does not emulate XML inflation or view layout. */
private class ScriptedViewStub(private val root: View) : ViewStub() {
    var inflations = 0
        private set

    override fun inflate(): View {
        inflations++
        return root
    }
}

/** Resources that serve one scripted raw library document instead of a real raw resource. */
private class AboutLibResources(private val libJson: String) : Resources() {
    override fun openRawResource(id: Int): InputStream =
        ByteArrayInputStream(libJson.toByteArray(Charsets.UTF_8))
}

/**
 * The host of the about fragment: mapped strings, a recording clipboard and recording (or
 * refusing) activity starts, like [SettingsContext] plus the clipboard service.
 */
private class AboutHost : FragmentActivity() {
    val started = ArrayList<Intent>()
    val clipboard = ClipboardManager()
    /** When set, `startActivity` throws this instead of recording the start. */
    var startFailure: RuntimeException? = null

    override fun getString(resId: Int): String = settingsKey(resId)

    override fun getSystemService(name: String): Any? =
        if (name == Context.CLIPBOARD_SERVICE) clipboard else null

    override fun startActivity(intent: Intent) {
        val failure = startFailure
        if (failure != null) throw failure
        started.add(intent)
    }
}

/**
 * Active shared About page fixture: localized strings, generated library metadata, and the frame
 * container the page is drawn into now that it is not a window of its own.
 */
private class AboutScreenActivity(private val libJson: String) : MainActivity() {
    val container = FrameLayout(this)
    override fun getString(resId: Int): String = settingsKey(resId)
    override val resources: Resources get() = AboutLibResources(libJson)

    fun host(): com.fairuniversal.offlineotp.Activities.AboutPageHost =
        com.fairuniversal.offlineotp.Activities.AboutPageHost(this, container).also { it.open() }

    fun up(): Boolean = onSupportNavigateUp()

    fun back() {
        onBackPressed()
    }
}

/** Exercises the Android controller through its actual shared Compose host, not hidden Views. */
private class HardwarePageFixture : AutoCloseable {
    val activity = com.fairuniversal.offlineotp.Activities.HardwareKeyActivity()
    private val controller: com.fairuniversal.offlineotp.Activities.HardwarePageController
    private val type: Class<*>
    val discovery: HardwareKeyDiscovery
    val page: com.fairuniversal.offlineotp.ui.host.HardwareKeysComposeView
    val handler: Handler
    init {
        Handler.posted.clear()
        VaultSession.open(SecretKeySpec(ByteArray(16) { 75 }, "AES"))
        val generation = VaultSession.generation()
        page = com.fairuniversal.offlineotp.ui.host.HardwareKeysComposeView(activity, ::dispatch)
        // The activity is only the context now: the page's state and commands live on the
        // controller the vault frame will own, so the fixture drives that object directly.
        controller = com.fairuniversal.offlineotp.Activities.HardwarePageController(
            activity, { activity.settings }, generation)
        controller.attach(page)
        discovery = HardwareKeyDiscovery(activity) { VaultSession.isCurrent(generation) }
        type = controller.javaClass
        set("discovery", discovery)
        handler = type.getDeclaredField("handler").apply { isAccessible = true }.get(controller) as Handler
        publish()
    }
    fun set(name: String, value: Any) { type.getDeclaredField(name).apply { isAccessible = true }.set(controller, value) }
    fun publish() { type.getDeclaredMethod("publishHardwarePage").apply { isAccessible = true }.invoke(controller) }
    fun clear() { type.getDeclaredMethod("clearSensitiveUi").apply { isAccessible = true }.invoke(controller) }
    fun render(accounts: HardwareOathClient.Accounts) {
        type.getDeclaredMethod("renderAccounts", HardwareOathClient.Accounts::class.java).apply { isAccessible = true }.invoke(controller, accounts)
    }
    fun dispatch(key: String, pin: CharArray) {
        type.getDeclaredMethod("dispatch", String::class.java, CharArray::class.java).apply { isAccessible = true }.invoke(controller, key, pin)
    }
    @Suppress("UNCHECKED_CAST")
    fun items(): List<com.fairuniversal.offlineotp.ui.portable.PortableToolItem> =
        (page.javaClass.getDeclaredMethod("getGroups").apply { isAccessible = true }.invoke(page)
            as List<com.fairuniversal.offlineotp.ui.portable.PortableToolGroup>).flatMap { it.items }
    fun select(prefix: String, pin: CharArray = charArrayOf()) {
        page.selectTool(items().first { it.key.startsWith("$prefix:") || it.key == prefix }.key, pin)
    }
    fun status(): String = (page.javaClass.getDeclaredField("status\$delegate").apply { isAccessible = true }.get(page)
        as androidx.compose.runtime.MutableState<String>).value
    fun feedback(resource: Int) {
        type.getDeclaredMethod("showHardwareStatus", Int::class.javaPrimitiveType).apply { isAccessible = true }.invoke(controller, resource)
    }
    /** The account list's revision and the HOTP consent, read where the activity used to hold them. */
    fun revision(): Int = type.getDeclaredField("listRevision").apply { isAccessible = true }.getInt(controller)
    fun confirmHotp(deviceId: String, account: HardwareOathClient.Account, revision: Int, pin: CharArray) {
        type.getDeclaredMethod("confirmHotp", String::class.java, HardwareOathClient.Account::class.java,
            Int::class.javaPrimitiveType, CharArray::class.java)
            .apply { isAccessible = true }.invoke(controller, deviceId, account, revision, pin)
    }
    /** The prompts the controller owns; the fixture reads them where the activity used to hold them. */
    val dialog: com.fairuniversal.offlineotp.ui.host.ComposeDialogHost? get() = controller.dialog
    val composeDialog: com.fairuniversal.offlineotp.ui.host.ComposeDialogHost? get() = controller.composeDialog
    override fun close() { clear(); page.close(); discovery.close(); VaultSession.lock(); Handler.posted.clear() }
}
fun main() {
    val keySha1 = ascii("12345678901234567890")
    val keySha256 = ascii("12345678901234567890123456789012")
    val keySha512 = ascii("1234567890123456789012345678901234567890123456789012345678901234")

    check("RFC 6238 TOTP vectors (SHA-1/256/512, eight digits)") {
        val vectors = listOf(
                59L to Triple(94287082, 46119246, 90693936),
                1111111109L to Triple(7081804, 68084774, 25091201),
                1111111111L to Triple(14050471, 67062674, 99943326),
                1234567890L to Triple(89005924, 91819424, 93441116),
                2000000000L to Triple(69279037, 90698825, 38618901),
                20000000000L to Triple(65353130, 77737706, 47863826)
        )
        for ((time, expected) in vectors) {
            val period = TokenCalculator.TOTP_DEFAULT_PERIOD
            expect(TokenCalculator.TOTP_RFC6238(keySha1, period, time, 8, TokenCalculator.HashAlgorithm.SHA1) == expected.first,
                    { "SHA1 @$time" })
            expect(TokenCalculator.TOTP_RFC6238(keySha256, period, time, 8, TokenCalculator.HashAlgorithm.SHA256) == expected.second,
                    { "SHA256 @$time" })
            expect(TokenCalculator.TOTP_RFC6238(keySha512, period, time, 8, TokenCalculator.HashAlgorithm.SHA512) == expected.third,
                    { "SHA512 @$time" })
        }
    }

    check("RFC 4226 HOTP vectors") {
        val expected = listOf("755224", "287082", "359152", "969429", "338314",
                "254676", "287922", "162583", "399871", "520489")
        expected.forEachIndexed { counter, token ->
            expect(TokenCalculator.HOTP(keySha1, counter.toLong(), 6, TokenCalculator.HashAlgorithm.SHA1) == token,
                    { "HOTP counter $counter" })
        }
    }

    check("one counter-text rule for the phone and the desktop") {
        // `CounterAdvance.isValidText` is the only copy of this rule. Both hosts used to ask their
        // own questions and disagreed about `" 42"`; the desktop is covered by its own test run, and
        // the sandbox can only reach the phone's side of the same function.
        val counter = com.fairuniversal.offlineotp.domain.CounterAdvance
        for (text in listOf("0", "1", "42", " 42", "42 ", "\t7\n", counter.MAX_COUNTER.toString())) {
            expect(counter.isValidText(text), { "rejected valid counter text \"$text\"" })
        }
        for (text in listOf("", " ", "-1", "+5", "abc", "4.2", "0x10", "\u0661\u0662",
                "9223372036854775808", Long.MAX_VALUE.toString())) {
            expect(!counter.isValidText(text), { "accepted invalid counter text \"$text\"" })
        }
        expect(com.fairuniversal.offlineotp.View.EntryActionDialogs.isValidCounter(" 42"),
                { "the Android dialog refuses a counter the shared rule accepts" })
        expect(!com.fairuniversal.offlineotp.View.EntryActionDialogs.isValidCounter("+5"),
                { "the Android dialog kept a rule of its own" })
    }

    check("TOTP/HOTP agree with an independent HMAC implementation") {
        val algorithms = mapOf(
                TokenCalculator.HashAlgorithm.SHA1 to "SHA1",
                TokenCalculator.HashAlgorithm.SHA256 to "SHA256",
                TokenCalculator.HashAlgorithm.SHA512 to "SHA512")
        for ((algorithm, name) in algorithms) {
            val key = when (algorithm) {
                TokenCalculator.HashAlgorithm.SHA1 -> keySha1
                TokenCalculator.HashAlgorithm.SHA256 -> keySha256
                else -> keySha512
            }
            for (time in listOf(0L, 1L, 59L, 1111111109L, 1234567890L, 2000000000L)) {
                for (period in listOf(1, 30, 60, 86400)) {
                    expect(TokenCalculator.TOTP_RFC6238(key, period, time, 8, algorithm) == ownTotp(name, key, period, time, 8, 0),
                            { "$name period $period time $time" })
                }
                expect(TokenCalculator.TOTP_RFC6238(key, 30, time, 8, algorithm, 1) == ownTotp(name, key, 30, time, 8, 1),
                        { "$name offset step at $time" })
                expect(TokenCalculator.TOTP_RFC6238(key, 30, time, 8, algorithm, -1) == ownTotp(name, key, 30, time, 8, -1),
                        { "$name negative offset at $time" })
            }
        }
    }

    check("token strings keep leading zeros and reject unsafe parameters") {
        expect(Tools.formatTokenString(7081804, 8) == "07081804", { Tools.formatTokenString(7081804, 8) })
        expect(Tools.formatTokenString(0, 6) == "000000", { Tools.formatTokenString(0, 6) })
        val padded = TokenCalculator.TOTP_RFC6238(keySha1, 30, 1111111109L, 8, TokenCalculator.HashAlgorithm.SHA1)
        expect(Tools.formatTokenString(padded, 8) == "07081804", { Tools.formatTokenString(padded, 8) })
        expectThrows(IllegalArgumentException::class.java) {
            TokenCalculator.TOTP_RFC6238(keySha1, 0, 59L, 6, TokenCalculator.HashAlgorithm.SHA1)
        }
        expectThrows(IllegalArgumentException::class.java) {
            TokenCalculator.HOTP(keySha1, Long.MAX_VALUE, 6, TokenCalculator.HashAlgorithm.SHA1)
        }
        expectThrows(IllegalArgumentException::class.java) {
            TokenCalculator.HOTP(keySha1, 0L, 10, TokenCalculator.HashAlgorithm.SHA1)
        }
    }

    check("Steam tokens match the alphabet mapping of the same truncation") {
        val time = 1700000000L
        val token = TokenCalculator.TOTP_SteamAt(keySha1, TokenCalculator.TOTP_DEFAULT_PERIOD, time,
                TokenCalculator.STEAM_DEFAULT_DIGITS, TokenCalculator.HashAlgorithm.SHA1, 0)
        expect(token.length == 5, { token })
        expect(token.all { it in "23456789BCDFGHJKMNPQRTVWXY" }, { token })
        val expected = ownSteam("SHA1", keySha1, 30, time, 0)
        expect(token == expected, { "Steam token $token did not match $expected" })
    }

    check("current-time TOTP and Steam compatibility overloads use the current step") {
        val period = 30
        val beforeTotp = System.currentTimeMillis() / 1000
        val totp = TokenCalculator.TOTP_RFC6238(keySha1, period, 8, TokenCalculator.HashAlgorithm.SHA1, 0)
        val afterTotp = System.currentTimeMillis() / 1000
        val expectedTotp = setOf(beforeTotp, afterTotp).map {
            String.format(Locale.ROOT, "%08d", ownTotp("SHA1", keySha1, period, it, 8, 0))
        }
        expect(totp in expectedTotp, { "current-time TOTP $totp not in $expectedTotp" })

        val beforeSteam = System.currentTimeMillis() / 1000
        val steam = TokenCalculator.TOTP_Steam(keySha1, period, 5, TokenCalculator.HashAlgorithm.SHA1, 0)
        val afterSteam = System.currentTimeMillis() / 1000
        val expectedSteam = setOf(beforeSteam, afterSteam).map { ownSteam("SHA1", keySha1, period, it, 0) }
        expect(steam in expectedSteam, { "current-time Steam token $steam not in $expectedSteam" })
    }

    check("mOTP matches an independent MD5 computation") {
        val epoch = 1697055600L
        expect(TokenCalculator.MOTP("1234", "0123456789abcdef", epoch, 0) == ownMotp("1234", "0123456789abcdef", epoch, 0),
                { TokenCalculator.MOTP("1234", "0123456789abcdef", epoch, 0) })
        expect(TokenCalculator.MOTP("1234", "0123456789abcdef", epoch, 1) == ownMotp("1234", "0123456789abcdef", epoch, 1),
                { TokenCalculator.MOTP("1234", "0123456789abcdef", epoch, 1) })
        expect(TokenCalculator.MOTP("p", "s", epoch, 0).length == 6, { TokenCalculator.MOTP("p", "s", epoch, 0) })
    }

    check("input policy keeps the documented bounds") {
        expect(!InputPolicy.validImage(0, 100), { "zero width" })
        expect(!InputPolicy.validImage(-1, -1), { "negative" })
        expect(!InputPolicy.validImage(Int.MAX_VALUE, Int.MAX_VALUE), { "overflow" })
        expect(!InputPolicy.validImage(8192, 8192), { "pixel ceiling" })
        expect(InputPolicy.validImage(2000, 2000), { "accepted" })
        expect(!InputPolicy.validImage(2001, 2000), { "over pixel ceiling" })

        val deep = StringBuilder()
        repeat(InputPolicy.MAX_JSON_DEPTH + 1) { deep.append('[') }
        expectThrows(IllegalArgumentException::class.java) { InputPolicy.jsonDepth(deep.toString()) }
        InputPolicy.jsonDepth("""[{"label":"brackets [] {} and \"escaped quote"}]""")
        expectThrows(IllegalArgumentException::class.java) { InputPolicy.jsonDepth("[{}") }
        expectThrows(IllegalArgumentException::class.java) { InputPolicy.jsonDepth("{'single':1}") }
        expectThrows(IllegalArgumentException::class.java) { InputPolicy.jsonDepth("// comment") }

        expectThrows(IllegalArgumentException::class.java) { InputPolicy.tokenParameters(0, 6, 0) }
        expectThrows(IllegalArgumentException::class.java) { InputPolicy.tokenParameters(86401, 6, 0) }
        expectThrows(IllegalArgumentException::class.java) { InputPolicy.tokenParameters(30, 10, 0) }
        expectThrows(IllegalArgumentException::class.java) { InputPolicy.tokenParameters(30, 6, -1) }
        expectThrows(IllegalArgumentException::class.java) { InputPolicy.tokenParameters(30, 6, Long.MAX_VALUE) }
        InputPolicy.tokenParameters(1, 1, 0)
        InputPolicy.tokenParameters(86400, 9, Long.MAX_VALUE - 1)

        expect(BoundedInputReader.MAX_DOCUMENT_BYTES == 16 * 1024 * 1024, { "document byte limit" })
    }

    check("entry documents keep the stored format, field order and defaults") {
        val parsed = entryValue(JSONObject(STORED_ENTRY_JSON))
        try {
            expect(parsed.kind == EntryRecordKind.TOTP, { "kind" })
            expect(parsed.label == "5 von 5 Sterne", { "label" })
            expect(parsed.issuer.isEmpty(), { "issuer" })
            expect(parsed.period == 30 && parsed.digits == 6 && parsed.counter == 0L, { "OTP parameters" })
            expect(parsed.algorithm == EntryRecordAlgorithm.SHA1, { "algorithm" })
            expect(parsed.thumbnailName == "Default", { "thumbnail" })
            expect(parsed.lastUsed == 0L && parsed.usedFrequency == 0L, { "usage metadata" })
            expect(parsed.copySecret().contentEquals("Das System ist sicher".toByteArray(StandardCharsets.UTF_8)),
                    { "seed" })

            // The stored format is the Java serializer's: same names, same order, same values.
            val written = EntryJson.serialize(parsed.kind, parsed.copySecret(), parsed.issuer, parsed.label,
                    parsed.digits, parsed.period, parsed.counter, parsed.algorithm, parsed.thumbnailName!!,
                    parsed.lastUsed, parsed.usedFrequency, "")
            expect(written.toString() == STORED_ENTRY_JSON, { "stored form changed: $written" })
            expect(written.keys().asSequence().toList() == listOf("secret", "issuer", "label", "digits", "type",
                    "algorithm", "thumbnail", "last_used", "used_frequency", "period"),
                    { "field order changed: ${written.keys().asSequence().toList()}" })
        } finally {
            parsed.close()
        }

        // A legacy document that predates most fields keeps the documented defaults.
        val legacy = entryValue(JSONObject().put("secret", ENTRY_SEED).put("label", "legacy"))
        try {
            expect(legacy.kind == EntryRecordKind.TOTP && legacy.period == 30 && legacy.digits == 6, { "legacy defaults" })
            expect(legacy.counter == 0L && legacy.algorithm == EntryRecordAlgorithm.SHA1, { "legacy parameters" })
            expect(legacy.issuer.isEmpty(), { "legacy text" })
            expect(legacy.thumbnailName == null && legacy.lastUsed == 0L && legacy.usedFrequency == 0L,
                    { "legacy metadata" })
        } finally {
            legacy.close()
        }

        // Steam keeps its own digit default, and a document may carry numbers as strings.
        val steam = entryValue(entryDocument().put("type", "STEAM"))
        try {
            expect(steam.kind == EntryRecordKind.STEAM && steam.digits == 5, { "Steam digit default" })
        } finally {
            steam.close()
        }
        val strings = entryValue(entryDocument().put("period", "0030").put("digits", "8"))
        try {
            expect(strings.period == 30 && strings.digits == 8, { "numeric strings" })
        } finally {
            strings.close()
        }

        // HOTP writes its counter and no period; TOTP writes its period and no counter.
        val hotp = EntryJson.serialize(EntryRecordKind.HOTP, ascii("12345678901234567890"), "", "hotp", 8, 30, 42L,
                EntryRecordAlgorithm.SHA256, "GitHub", 5L, 7L, "")
        expect(hotp.getString("type") == "HOTP" && hotp.getString("algorithm") == "SHA256", { "HOTP fields" })
        expect(hotp.getLong("counter") == 42L && !hotp.has("period"), { "HOTP counter/period" })
        expect(hotp.getLong("last_used") == 5L && hotp.getLong("used_frequency") == 7L, { "usage metadata" })
        expect(!hotp.has("tags"), { "removed metadata was serialized" })
        val totp = EntryJson.serialize(EntryRecordKind.TOTP, ascii("12345678901234567890"), "ACME", "totp", 6, 60, 0L,
                EntryRecordAlgorithm.SHA1, "Default", 0L, 0L, "")
        expect(totp.getInt("period") == 60 && !totp.has("counter"), { "TOTP period/counter" })
        expect(totp.getString("issuer") == "ACME" && !totp.has("tags"), { "TOTP fields" })
    }

    check("the mOTP PIN is stored, round-trips and defaults to empty in older documents") {
        // An mOTP entry that has a PIN carries it, and the document survives a round trip.
        val written = EntryJson.serialize(EntryRecordKind.MOTP, ascii("0123456789abcdef"), "ACME", "alice", 6, 30, 0L,
                EntryRecordAlgorithm.SHA1, "Default", 0L, 0L, "1234")
        expect(written.has("pin") && written.getString("pin") == "1234", { "the PIN was not written" })
        val parsed = entryValue(JSONObject(written.toString()))
        try {
            expect(parsed.kind == EntryRecordKind.MOTP && parsed.pin == "1234",
                    { "the stored PIN did not survive the round trip" })
            val again = EntryJson.serialize(parsed.kind, parsed.copySecret(), parsed.issuer, parsed.label,
                    parsed.digits, parsed.period, parsed.counter, parsed.algorithm, parsed.thumbnailName!!,
                    parsed.lastUsed, parsed.usedFrequency, parsed.pin)
            expect(again.toString() == written.toString(), { "the mOTP document changed: $again" })
        } finally {
            parsed.close()
        }

        // Only an mOTP entry that actually has a PIN writes the field, so every document the Java
        // serializer produced stays byte-identical.
        expect(!EntryJson.serialize(EntryRecordKind.MOTP, ascii("0123456789abcdef"), "", "alice", 6, 30, 0L,
                EntryRecordAlgorithm.SHA1, "Default", 0L, 0L, "").has("pin"),
                { "an empty mOTP PIN must not be written" })
        expect(!EntryJson.serialize(EntryRecordKind.TOTP, ascii("12345678901234567890"), "", "totp", 6, 30, 0L,
                EntryRecordAlgorithm.SHA1, "Default", 0L, 0L, "1234").has("pin"),
                { "a PIN on a non-mOTP entry must not be written" })

        // A document written before the field existed reads back as an empty PIN.
        val legacy = entryValue(entryDocument().put("type", "MOTP"))
        try {
            expect(legacy.kind == EntryRecordKind.MOTP && legacy.pin.isEmpty(), { "the legacy mOTP PIN default" })
        } finally {
            legacy.close()
        }

        // The PIN is bounded like the other entry text, and a non-string PIN is a rejected field.
        expect(entryError(entryDocument().put("type", "MOTP")
                .put("pin", "5".repeat(InputPolicy.MAX_PIN_CHARS + 1))) == EntryJsonError.TEXT_TOO_LONG,
                { "an oversized PIN must be rejected" })
        expect(entryError(entryDocument().put("type", "MOTP").put("pin", 5))
                == EntryJsonError.INVALID_TEXT, { "a numeric PIN must be rejected" })

        // The Entry adapter carries the stored PIN into the model and back into the document.
        val entry = Entry(JSONObject(written.toString()))
        try {
            expect(entry.getPin() == "1234", { "the adapter did not carry the stored PIN" })
            expect(entry.toJSON().toString() == written.toString(), { "the adapter round trip changed it" })
        } finally {
            entry.destroy()
        }

        // mOTP always rolls over on TokenCalculator.MOTP_STEP_SECONDS, never on the stored period
        // (serialize() never writes one, the otpauth:// parser forces 30); a period on a foreign/crafted
        // mOTP document must not surface as a misleading "custom period" and is ignored on parse.
        val motpWithForeignPeriod = entryValue(entryDocument().put("type", "MOTP").put("pin", "1234").put("period", 60))
        try {
            expect(motpWithForeignPeriod.period == 30,
                    { "a foreign period on an mOTP document must be ignored, got ${motpWithForeignPeriod.period}" })
        } finally {
            motpWithForeignPeriod.close()
        }

        // serialize() only ever writes "pin" for mOTP; a pin on another kind is foreign/crafted data and
        // must not reach the parsed entry (Entry.getPin() is otherwise only read for mOTP token calc).
        val totpWithForeignPin = entryValue(entryDocument().put("type", "TOTP").put("pin", "1234"))
        try {
            expect(totpWithForeignPin.pin.isEmpty(), { "a foreign PIN on a non-mOTP document must be ignored" })
        } finally {
            totpWithForeignPin.close()
        }
    }

    check("entry documents reject malformed fields with a closed error set") {
        expect(EntryJsonError.values().map { it.name } == listOf("INVALID_TEXT", "TEXT_TOO_LONG",
                "MISSING_SECRET", "INVALID_SECRET", "INVALID_NUMBER", "MISSING_COUNTER",
                "INVALID_PARAMETERS", "UNSUPPORTED_TYPE", "INVALID_ALGORITHM"),
                { "the error set is no longer closed: ${EntryJsonError.values().map { it.name }}" })

        // Same cases the device test EntryInputSecurityTest asserts an exception for.
        expect(entryError(entryDocument().put("period", 0)) == EntryJsonError.INVALID_PARAMETERS, { "period 0" })
        expect(entryError(entryDocument().put("period", -1)) == EntryJsonError.INVALID_PARAMETERS, { "period -1" })
        expect(entryError(entryDocument().put("period", 86401)) == EntryJsonError.INVALID_PARAMETERS, { "period max" })
        expect(entryError(entryDocument().put("period", 4294967326L)) == EntryJsonError.INVALID_NUMBER,
                { "period beyond an int" })
        expect(entryError(entryDocument().put("period", 1.5)) == EntryJsonError.INVALID_NUMBER, { "period 1.5" })
        expect(entryError(entryDocument().put("period", "1.5")) == EntryJsonError.INVALID_NUMBER,
                { "period \"1.5\"" })
        expect(entryError(entryDocument().put("period", "9223372036854775808")) == EntryJsonError.INVALID_NUMBER,
                { "period overflow" })
        expect(entryError(entryDocument().put("digits", 10)) == EntryJsonError.INVALID_PARAMETERS, { "digits 10" })
        expect(entryError(entryDocument().put("digits", 0)) == EntryJsonError.INVALID_PARAMETERS, { "digits 0" })
        expect(entryError(entryDocument().put("type", "STEAM").put("digits", 6)) == EntryJsonError.INVALID_PARAMETERS,
                { "Steam digits" })

        // Counter-based entries require a usable counter.
        expect(entryError(entryDocument().put("type", "HOTP")) == EntryJsonError.MISSING_COUNTER,
                { "missing HOTP counter" })
        expect(entryError(entryDocument().put("type", "HOTP").put("counter", Long.MAX_VALUE)) ==
                EntryJsonError.INVALID_PARAMETERS, { "HOTP counter ceiling" })
        expect(entryError(entryDocument().put("type", "HOTP").put("counter", -1)) == EntryJsonError.INVALID_PARAMETERS,
                { "negative HOTP counter" })
        val counter = entryValue(entryDocument().put("type", "HOTP").put("counter", 42L))
        try {
            expect(counter.kind == EntryRecordKind.HOTP && counter.counter == 42L, { "HOTP counter" })
        } finally {
            counter.close()
        }

        // Text fields: missing, JSON null and non-string values all reject, names stay case-sensitive.
        expect(entryError(JSONObject().put("label", "no secret")) == EntryJsonError.MISSING_SECRET,
                { "missing secret" })
        expect(entryError(entryDocument().put("secret", JSONObject.NULL)) == EntryJsonError.INVALID_TEXT,
                { "null secret" })
        expect(entryError(entryDocument().put("secret", 5)) == EntryJsonError.INVALID_TEXT, { "numeric secret" })
        expect(entryError(JSONObject().put("secret", ENTRY_SEED)) == EntryJsonError.INVALID_TEXT, { "missing label" })
        expect(entryError(entryDocument().put("label", 5)) == EntryJsonError.INVALID_TEXT, { "numeric label" })
        expect(entryError(entryDocument().put("type", "totp")) == EntryJsonError.UNSUPPORTED_TYPE,
                { "lowercase type" })
        expect(entryError(entryDocument().put("type", 7)) == EntryJsonError.INVALID_TEXT, { "numeric type" })
        expect(entryError(entryDocument().put("algorithm", "sha1")) == EntryJsonError.INVALID_ALGORITHM,
                { "lowercase algorithm" })
        expect(entryError(entryDocument().put("algorithm", 5)) == EntryJsonError.INVALID_TEXT, { "numeric algorithm" })
        expect(entryError(entryDocument().put("label", "x".repeat(InputPolicy.MAX_TEXT_CHARS + 1))) ==
                EntryJsonError.TEXT_TOO_LONG, { "oversized label" })

        // Seeds must be canonical Base32 and stay within the seed bounds.
        expect(entryError(entryDocument(secret = "")) == EntryJsonError.INVALID_SECRET, { "empty seed" })
        expect(entryError(entryDocument(secret = "!!!")) == EntryJsonError.INVALID_SECRET, { "non-Base32 seed" })
        expect(entryError(entryDocument(secret = "$ENTRY_SEED=")) == EntryJsonError.INVALID_SECRET,
                { "non-canonical seed" })
        expect(entryError(entryDocument(secret = "A".repeat(InputPolicy.MAX_SECRET_BYTES * 2 + 1))) ==
                EntryJsonError.INVALID_SECRET, { "oversized seed" })

        // Removed entry metadata is ignored regardless of its former type or bounds.
        for (payload in listOf<Any>(org.json.JSONArray().put(42), "not an array", org.json.JSONObject.NULL)) {
            val value = Entry(entryDocument().put("tags", payload))
            try { expect(!value.toJSON().has("tags"), { "removed metadata was retained" }) }
            finally { value.destroy() }
        }

        // Seeds are accepted in either letter case and without padding.
        val lower = entryValue(entryDocument(secret = ENTRY_SEED.lowercase()))
        try {
            expect(lower.copySecret().contentEquals(ascii("1234567890")), { "lowercase seed" })
        } finally {
            lower.close()
        }

        // Display metadata is best-effort: an unknown/oversized/absent name is not a rejection.
        val unknownThumbnail = entryValue(entryDocument().put("thumbnail", "NotAThumbnail"))
        try {
            expect(unknownThumbnail.thumbnailName == "NotAThumbnail", { "unknown thumbnail name carried" })
        } finally {
            unknownThumbnail.close()
        }
        val oversizedThumbnail = entryValue(entryDocument().put("thumbnail", "x".repeat(InputPolicy.MAX_TEXT_CHARS + 1)))
        try {
            expect(oversizedThumbnail.thumbnailName == null, { "oversized thumbnail name dropped" })
        } finally {
            oversizedThumbnail.close()
        }
        val unreadableUsage = entryValue(entryDocument().put("last_used", "x").put("used_frequency", 1.5))
        try {
            expect(unreadableUsage.lastUsed == 0L && unreadableUsage.usedFrequency == 1L,
                    { "usage fallbacks: ${unreadableUsage.lastUsed}/${unreadableUsage.usedFrequency}" })
        } finally {
            unreadableUsage.close()
        }
    }

    check("entry document values are one-use, redacted and wipe their seed") {
        val value = entryValue(entryDocument(label = "redact-me"))
        val seedField = ValidatedEntry::class.java.getDeclaredField("seed")
        seedField.isAccessible = true
        val seed = seedField.get(value) as ByteArray
        expect(seed.contentEquals(ascii("1234567890")), { "stored seed" })

        val copy = value.copySecret()
        copy.fill(0)
        expect(value.copySecret().contentEquals(ascii("1234567890")),
                { "a returned copy must not be the stored seed" })
        expect(!value.toString().contains("redact-me") && !value.toString().contains("GEZD"),
                { "value diagnostics leaked: $value" })
        value.close()
        expect(seed.all { it == 0.toByte() }, { "close() did not wipe the stored seed" })
        value.close()
        expectThrows(IllegalStateException::class.java) { value.copySecret() }

        val success = EntryJsonResult.Success(entryValue(entryDocument()))
        expect(!success.toString().contains("GEZD") && !success.toString().contains("synthetic"),
                { "success diagnostics leaked: $success" })
        (success.value).close()

        val failure = EntryJson.parse(entryDocument(secret = "not-a-seed"))
        expect(failure is EntryJsonResult.Failure, { "invalid seed accepted" })
        expect(failure.toString() == "Failure(error=INVALID_SECRET)", { "failure diagnostics: $failure" })
    }

    check("entry secret checks keep the Base32 and mOTP hex rules") {
        expect(Entry.validateSecret(ENTRY_SEED, Entry.OTPType.TOTP), { "canonical Base32" })
        expect(Entry.validateSecret(ENTRY_SEED.lowercase(), Entry.OTPType.TOTP), { "lowercase Base32" })
        expect(Entry.validateSecret("IRQXGICTPFZXIZLNEBUXG5BAONUWG2DFOI======", Entry.OTPType.TOTP),
                { "padded Base32" })
        expect(!Entry.validateSecret("$ENTRY_SEED=", Entry.OTPType.TOTP), { "non-canonical Base32" })
        expect(!Entry.validateSecret("", Entry.OTPType.TOTP), { "empty Base32" })
        expect(!Entry.validateSecret(null, Entry.OTPType.TOTP), { "null Base32" })
        expect(!Entry.validateSecret("!!!", Entry.OTPType.TOTP), { "invalid Base32" })
        expect(!Entry.validateSecret("A".repeat(InputPolicy.MAX_SECRET_BYTES * 2 + 1), Entry.OTPType.TOTP),
                { "oversized Base32" })
        expect(!Entry.validateSecret("GEZDGNBVGY3TQOJQ", Entry.OTPType.MOTP), { "Base32 is not mOTP hex" })
        expect(Entry.validateSecret("0123456789abcdef", Entry.OTPType.MOTP), { "mOTP hex" })
        expect(Entry.validateSecret("0123456789ABCDEF", Entry.OTPType.MOTP), { "uppercase mOTP hex" })
        expect(!Entry.validateSecret("012", Entry.OTPType.MOTP), { "odd mOTP hex" })
        // The historical check accepted an empty mOTP secret; commons-codec decodes it to nothing.
        expect(Entry.validateSecret("", Entry.OTPType.MOTP), { "empty mOTP hex" })

        expect(EntryJson.decodeBase32Secret(ENTRY_SEED)!!.contentEquals(ascii("1234567890")),
                { "decodeBase32Secret" })
        expect(EntryJson.decodeBase32Secret(null) == null, { "null seed" })
        expect(EntryJson.decodeBase32Secret("$ENTRY_SEED=") == null, { "non-canonical seed" })
    }

    check("the converted entry class keeps its Java-visible shapes") {
        val entry = Entry::class.java
        expect(Modifier.isPublic(entry.modifiers), { "Entry is not public" })
        expect(!Modifier.isFinal(entry.modifiers), { "Entry must stay extendable like the Java class" })
        expect(Entry.OTPType.values().map { it.name } == listOf("TOTP", "HOTP", "MOTP", "STEAM", "NOTE", "SSH_KEY", "PASSWORD", "PASSWORD_ARCHIVE", "EMAIL"),
                { "OTPType constants changed" })
        expect(Entry.COLOR_RED == 1, { "COLOR_RED" })

        fun constructorOf(vararg parameters: Class<*>): java.lang.reflect.Constructor<*> =
            entry.declaredConstructors.firstOrNull { it.parameterTypes.contentEquals(parameters) }
                ?: throw AssertionError("missing Entry constructor ${parameters.map { it.simpleName }}")

        expect(entry.declaredConstructors.any { it.parameterTypes.isEmpty() }, { "missing Entry()" })
        constructorOf(Entry.OTPType::class.java, String::class.java, Int::class.javaPrimitiveType!!,
                Int::class.javaPrimitiveType!!, String::class.java, String::class.java,
                TokenCalculator.HashAlgorithm::class.java, String::class.java)
        constructorOf(Entry.OTPType::class.java, String::class.java, LONG_TYPE, Int::class.javaPrimitiveType!!,
                String::class.java, String::class.java, TokenCalculator.HashAlgorithm::class.java,
                String::class.java)
        constructorOf(Entry.OTPType::class.java, String::class.java, String::class.java, String::class.java,
                String::class.java)

        // The legacy adapters keep declaring the checked exception their Java callers catch.
        for (parameters in listOf(arrayOf<Class<*>>(String::class.java), arrayOf<Class<*>>(JSONObject::class.java))) {
            val constructor = constructorOf(*parameters)
            expect(constructor.exceptionTypes.contains(Exception::class.java),
                    { "Entry(${parameters.first().simpleName}) no longer declares throws Exception" })
        }

        expect(entry.getMethod("getThumbnailName").returnType == String::class.java,
                { "thumbnail name getter type changed" })
    }

    check("thumbnail names retain exact and ordered whole-word lookup semantics") {
        val thumbnails = EntryThumbnail.EntryThumbnails.values()
        for (thumbnail in thumbnails) {
            expect(EntryThumbnail.EntryThumbnails.valueOfIgnoreCase(thumbnail.name.lowercase()) == thumbnail,
                    { "case-insensitive lookup: ${thumbnail.name}" })
            expect(thumbnail.assetType == EntryThumbnail.AssetType.Vector, { "asset default" })
        }
        expect(EntryThumbnail.EntryThumbnails.valueOfFuzzy("GitHub Inc.") == EntryThumbnail.EntryThumbnails.GitHub,
                { "whole-word lookup" })
        // Declaration order, not textual position or longest match: Git precedes GitHub.
        expect(EntryThumbnail.EntryThumbnails.valueOfFuzzy("GitHub and Git") == EntryThumbnail.EntryThumbnails.Git,
                { "lookup order changed" })
        for (unknown in listOf("not-a-brand", "MyGitHubAccount", "GitHub_extra", "")) {
            expectThrows(IllegalArgumentException::class.java) { EntryThumbnail.EntryThumbnails.valueOfFuzzy(unknown) }
        }
        for (unknown in listOf(null, " GitHub", "GitHub ", "unknown")) {
            expectThrows(IllegalArgumentException::class.java) { EntryThumbnail.EntryThumbnails.valueOfIgnoreCase(unknown) }
        }
    }

    check("thumbnail helpers retain their Java-visible entry points") {
        val thumbnail = EntryThumbnail::class.java
        expect(!Modifier.isFinal(thumbnail.modifiers), { "EntryThumbnail was extendable" })
        thumbnail.getConstructor()
        val graphic = thumbnail.getMethod("loadBundledMark", Context::class.java, Int::class.javaPrimitiveType!!, EntryThumbnail.EntryThumbnails::class.java)
        expect(Modifier.isStatic(graphic.modifiers) && graphic.returnType == android.graphics.Bitmap::class.java,
                { "static graphic API" })
        val enum = EntryThumbnail.EntryThumbnails::class.java
        for (name in listOf("valueOfIgnoreCase", "valueOfFuzzy")) {
            val method = enum.getMethod(name, String::class.java)
            expect(Modifier.isStatic(method.modifiers) && method.returnType == enum, { name })
        }
        expect(enum.getMethod("getResource").returnType == Int::class.javaPrimitiveType, { "resource getter" })
        expect(enum.getMethod("getAssetType").returnType == EntryThumbnail.AssetType::class.java, { "asset getter" })

    }





    check("common authentication autofill preserves provenance, policy, gating and clearing") {
        val submitted = mutableListOf<String>()
        fun host(blocked: Boolean = false) = com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView(
            Context(), "Auth", "Message", "Unlock", "Busy", "Hardware", "Biometric",
            "Password", "Show", "Hide", false, blocked, { submitted.add(it) }, {})
        fun state(view: com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView) =
            view.javaClass.getDeclaredField("credential").apply { isAccessible = true }.get(view) as com.fairuniversal.offlineotp.ui.unlock.CredentialInputState
        val view = host()
        // A real Android View.foreground is a drawable, independent of lifecycle admission.
        view.foreground = object : android.graphics.drawable.Drawable() {}
        expect(!view.receiveAutofill("background"), { "drawable foreground bypassed background autofill rejection" })
        view.render(false, false, false, true, true)
        view.foreground = null
        state(view).change("typed")
        expect(submitted.isEmpty(), { "ordinary typing triggered autofill unlock" })
        expect(view.receiveAutofill("filled"), { "foreground autofill refused" })
        expect(submitted == listOf("filled") && state(view).value.isEmpty(), { "autofill handoff or clearing failed" })
        expect(!view.receiveAutofill("duplicate"), { "second autofill dispatch while busy accepted" })
        view.render(false, false, false, true, false)
        expect(view.receiveAutofill("manual") && state(view).value == "manual" && submitted.size == 1,
            { "autofill ignored manual-submit preference" })
        view.selectAction("unlock")
        expect(submitted == listOf("filled", "manual"), { "manual submit lost autofilled value" })
        view.render(false, true, true, true, true)
        state(view).change("shortcut-secret")
        view.selectAction("hardware")
        expect(state(view).value.isEmpty(), { "shortcut retained typed password" })
        view.render(false, false, false, false, true)
        expect(!view.receiveAutofill("late"), { "stopped host accepted autofill" })
        view.close()
        view.render(false, false, false, true, true)
        expect(!view.receiveAutofill("closed") && state(view).closed, { "closed host revived" })
        val blocked = host(true)
        blocked.render(false, false, false, true, true)
        expect(!blocked.receiveAutofill("blocked") && state(blocked).value.isEmpty(), { "blocked autofill accepted" })
        val oversized = host()
        oversized.render(false, false, false, true, true)
        expect(!oversized.receiveAutofill("x".repeat(InputPolicy.MAX_TEXT_CHARS + 1)), { "oversized autofill accepted" })
    }

    check("shared thumbnail picker preserves catalog order and supports reset search") {
        val names = listOf("GitHub", "Instagram", "Default")
        expect(com.fairuniversal.offlineotp.ui.vault.filterThumbnailNames(names, " ") == names,
            { "blank query changed catalog order" })
        expect(com.fairuniversal.offlineotp.ui.vault.filterThumbnailNames(names, "  git  ") == listOf("GitHub"),
            { "trimmed picker search lost the matching mark" })
    }

    fun numericSettingsFlow(write: (Int) -> Unit) = com.fairuniversal.offlineotp.ui.portable.NumericSettingsFlow(
        com.fairuniversal.offlineotp.ui.portable.NumericSettingsSchema(3, 9),
        object : com.fairuniversal.offlineotp.ui.portable.NumericSettingsPort {
            override fun generation() = 1L
            override fun authorized() = true
            override fun read() = 5
            override fun save(value: Int): Boolean { write(value); return true }
        }, com.fairuniversal.offlineotp.ui.portable.NumericSettingsStrings("Number", "Value", "Save", "Cancel"))

    check("shared numeric preference accepts bounds and rejects invalid input") {
        val saved = mutableListOf<Int>()
        fun form() = com.fairuniversal.offlineotp.ui.host.NumericPreferenceComposeView(
            android.app.Activity(), numericSettingsFlow { saved.add(it) }, {}, {})
        val invalid = form()
        for (text in listOf("", "abc", "2", "10", "2147483648")) invalid.submitValue(text)
        expect(saved.isEmpty(), { "invalid or out-of-range numeric edit persisted" })
        invalid.submitValue("3")
        form().submitValue("9")
        expect(saved == listOf(3, 9), { "numeric boundary values were rejected" })
    }

    check("shared numeric preference cancellation never persists") {
        var writes = 0
        val form = com.fairuniversal.offlineotp.ui.host.NumericPreferenceComposeView(
            android.app.Activity(), numericSettingsFlow { writes++ }, {}, {})
        form.dismiss()
        form.submitValue("7")
        expect(writes == 0, { "dismissed numeric form submitted an edit" })
    }

    check("shared numeric preference submits only once") {
        val saved = mutableListOf<Int>()
        val form = com.fairuniversal.offlineotp.ui.host.NumericPreferenceComposeView(
            android.app.Activity(), numericSettingsFlow { saved.add(it) }, {}, {})
        form.submitValue("7"); form.submitValue("8")
        expect(saved == listOf(7), { "numeric callback replayed after successful submit" })
    }

    check("shared numeric preference opening does not write a default") {
        var writes = 0
        com.fairuniversal.offlineotp.ui.host.NumericPreferenceComposeView(
            android.app.Activity(), numericSettingsFlow { writes++ }, {}, {})
        expect(writes == 0, { "opening numeric preferences changed saved value" })
    }

    check("the converted vault repository keeps its Java-visible surface and fails closed") {
        val helper = DatabaseHelper::class.java
        expect(Modifier.isPublic(helper.modifiers), { "DatabaseHelper is not public" })
        // Static-only utility: the deliberate `object` delta is INSTANCE plus static forwarders.
        expectPublicFieldValue(helper, "INSTANCE", DatabaseHelper, DatabaseHelper::class.java, true)
        // The lock every vault transaction is serialized on, shared with the Java callers that
        // synchronize on DatabaseHelper.DatabaseFileLock.
        expectPublicFieldValue(helper, "DatabaseFileLock", VaultSession.MutationLock, Any::class.java, true)
        expect(DatabaseHelper.DatabaseFileLock === VaultSession.MutationLock, { "vault lock identity" })
        expectPublicFieldValue(helper, "TRANSACTION_ID", "vault_transaction_id", String::class.java, true)
        expectPublicFieldValue(helper, "PENDING_FILE", "secrets.pending", String::class.java, true)

        for (signature in listOf(
                "static boolean recoverPendingDatabase(Context)",
                "static VaultReadResult readVault(Context,SecretKey)",
                "static LoadResult loadDatabaseResult(Context,SecretKey)",
                "static ArrayList loadDatabase(Context,SecretKey)",
                "static VaultWriteResult saveVault(Context,ArrayList,SecretKey)",
                "static boolean saveDatabase(Context,ArrayList,SecretKey)",
                "static boolean changeEncryption(Context,SecretKey,SecretKey,boolean,SettingsCommit)",
                "static VaultWriteResult changeVaultEncryption(Context,SecretKey,SecretKey,boolean,VaultSettingsCommit)",
                "static boolean canInitialize(Context)",
                "static void wipeDatabase(Context)",
                "static String entriesToString(ArrayList)",
                "static ArrayList stringToEntries(String)")) {
            expectMethod(helper, signature)
        }

        // Nested types stay named the way Java callers and the instrumentation tests refer to them.
        val status = DatabaseHelper.Status::class.java
        expect(status.isEnum, { "Status is not an enum" })
        expect(DatabaseHelper.Status.values().map { it.name } == listOf("SUCCESS", "MISSING", "MISSING_KEY",
                "AUTHENTICATION_FAILED", "CORRUPT", "IO_FAILURE"), { "Status constants changed" })
        expectField(DatabaseHelper.VaultException::class.java, "status", DatabaseHelper.Status::class.java, false)
        expect(IllegalStateException::class.java.isAssignableFrom(DatabaseHelper.VaultException::class.java),
                { "VaultException no longer is an IllegalStateException" })
        expectField(DatabaseHelper.LoadResult::class.java, "status", DatabaseHelper.Status::class.java, false)
        // Both legacy `status` members were public final fields in Java and stay fields, not getters,
        // and neither nested type gained a Java-callable constructor (Kotlin's synthetic accessor
        // for the companion factory is not callable from Java source).
        for (owner in listOf(DatabaseHelper.VaultException::class.java, DatabaseHelper.LoadResult::class.java)) {
            val statusField = field(owner, "status")!!
            expect(Modifier.isPublic(statusField.modifiers) && Modifier.isFinal(statusField.modifiers),
                    { "${owner.simpleName}.status is no longer a public final field" })
            expect(owner.declaredMethods.none { it.name == "getStatus" },
                    { "${owner.simpleName} grew a getStatus() accessor" })
            expect(owner.declaredConstructors.none { !it.isSynthetic && !Modifier.isPrivate(it.modifiers) },
                    { "${owner.simpleName} gained a Java-callable constructor" })
        }
        expect(AutoCloseable::class.java.isAssignableFrom(DatabaseHelper.LoadResult::class.java),
                { "LoadResult is not AutoCloseable" })
        expectMethod(DatabaseHelper.LoadResult::class.java, "boolean isSuccess()")
        expectMethod(DatabaseHelper.LoadResult::class.java, "ArrayList requireEntries()")
        expectMethod(DatabaseHelper.LoadResult::class.java, "void close()")
        // Both metadata callbacks stay single-method interfaces so Java lambdas keep compiling.
        for (callback in listOf(DatabaseHelper.SettingsCommit::class.java,
                DatabaseHelper.VaultSettingsCommit::class.java)) {
            expect(callback.isInterface, { "${callback.simpleName} is not an interface" })
            expect(callback.declaredMethods.count { Modifier.isPublic(it.modifiers) } == 1,
                    { "${callback.simpleName} is no longer a single-method interface" })
        }
        expectMethod(DatabaseHelper.SettingsCommit::class.java, "boolean commit(String)")
        expectMethod(DatabaseHelper.VaultSettingsCommit::class.java, "VaultCommitDecision commit(String)")

        // Every read error keeps a legacy Status, including the mapping the instrumented
        // "failed preference commit" test depends on, and an empty vault is Loaded(empty).
        expect(DatabaseHelper.LoadResult.create(VaultReadResult.Unavailable(PersistenceReadFailure.MISSING)).status
                == DatabaseHelper.Status.MISSING, { "MISSING mapping" })
        expect(DatabaseHelper.LoadResult.create(VaultReadResult.Unavailable(PersistenceReadFailure.MISSING_KEY)).status
                == DatabaseHelper.Status.MISSING_KEY, { "MISSING_KEY mapping" })
        expect(DatabaseHelper.LoadResult.create(VaultReadResult.Unavailable(PersistenceReadFailure.AUTHENTICATION_FAILED)).status
                == DatabaseHelper.Status.AUTHENTICATION_FAILED, { "AUTHENTICATION_FAILED mapping" })
        expect(DatabaseHelper.LoadResult.create(VaultReadResult.Unavailable(PersistenceReadFailure.CORRUPT)).status
                == DatabaseHelper.Status.CORRUPT, { "CORRUPT mapping" })
        expect(DatabaseHelper.LoadResult.create(VaultReadResult.Unavailable(PersistenceReadFailure.IO_FAILURE)).status
                == DatabaseHelper.Status.IO_FAILURE, { "IO_FAILURE mapping" })
        // The legacy status set has no recovery value, and the instrumented test that wipes a failed
        // preference commit expects IO_FAILURE rather than a thrown IllegalArgumentException.
        expect(DatabaseHelper.LoadResult.create(VaultReadResult.Unavailable(PersistenceReadFailure.RECOVERY_REQUIRED)).status
                == DatabaseHelper.Status.IO_FAILURE, { "RECOVERY_REQUIRED mapping" })

        val missing = DatabaseHelper.LoadResult.create(VaultReadResult.Unavailable(PersistenceReadFailure.MISSING))
        expect(!missing.isSuccess(), { "an unavailable vault reported itself as loaded" })
        missing.close()
        missing.close()
        val empty = DatabaseHelper.LoadResult.create(VaultReadResult.Loaded(ArrayList()))
        expect(empty.status == DatabaseHelper.Status.SUCCESS && empty.isSuccess(), { "empty vault load" })
        expect(empty.requireEntries().isEmpty(), { "empty vault entries" })
        empty.close()

        val unavailable = DatabaseHelper.LoadResult.create(VaultReadResult.Unavailable(PersistenceReadFailure.AUTHENTICATION_FAILED))
        val raised = try {
            unavailable.requireEntries()
            null
        } catch (error: DatabaseHelper.VaultException) {
            error
        }
        expect(raised?.status == DatabaseHelper.Status.AUTHENTICATION_FAILED, { "VaultException status" })
        expect(raised?.message == "Vault unavailable: AUTHENTICATION_FAILED",
                { "VaultException message: ${raised?.message}" })

        // The document boundary fails closed on the desktop JVM too: every rejection is a
        // VaultException with CORRUPT, never a short/empty list that could overwrite a vault.
        fun expectCorrupt(data: String?) {
            val error = try {
                DatabaseHelper.stringToEntries(data)
                null
            } catch (thrown: DatabaseHelper.VaultException) {
                thrown
            }
            expect(error?.status == DatabaseHelper.Status.CORRUPT, { "expected CORRUPT for [$data], got $error" })
        }
        expectCorrupt(null)
        expectCorrupt("")
        expectCorrupt("{")
        expectCorrupt("{\"secret\":\"GEZDGNBVGY3TQOJQ\"}")   // an object, not an array of entries
        expectCorrupt("[] []")                                    // trailing content after the array
        expectCorrupt("[{'secret':'GEZDGNBVGY3TQOJQ'}]")          // the vault format is double-quoted
        expect(DatabaseHelper.stringToEntries("[]").isEmpty(), { "an empty vault document is an empty list" })
        expect(DatabaseHelper.stringToEntries(" [ ] ").isEmpty(), { "whitespace around the array" })

        // Caller errors stay caller errors: they must not be reported as a corrupt vault.
        expectThrows(IllegalArgumentException::class.java) { DatabaseHelper.entriesToString(null) }
        expect(DatabaseHelper.entriesToString(ArrayList()) == "[]", { "empty vault serializes to []" })
    }


    check("the vault document round-trips real entries and rejects a partial document whole") {
        // Entry and its thumbnail catalogue are both Kotlin now, so the repository's document path
        // runs over real entries here; the encrypted file transaction around it still does not.
        val stored = "[$STORED_ENTRY_JSON]"
        val entries = DatabaseHelper.stringToEntries(stored)
        try {
            expect(entries.size == 1, { "expected one entry, got ${entries.size}" })
            expect(entries[0].getLabel() == "5 von 5 Sterne", { "label ${entries[0].getLabel()}" })
            // The writer reproduces the stored document byte for byte: field order and defaults.
            val rewritten = DatabaseHelper.entriesToString(entries)
            expect(rewritten == stored, { "rewritten vault differs: $rewritten" })
        } finally {
            for (entry in entries) entry.destroy()
        }
        // One bad entry rejects the whole document; the valid prefix is never returned.
        for (document in listOf("[$STORED_ENTRY_JSON,{}]",
                "[$STORED_ENTRY_JSON,{\"secret\":\"\"}]",
                "[$STORED_ENTRY_JSON,1]",
                "[$STORED_ENTRY_JSON")) {
            val error = try {
                DatabaseHelper.stringToEntries(document)
                null
            } catch (thrown: DatabaseHelper.VaultException) {
                thrown
            }
            expect(error?.status == DatabaseHelper.Status.CORRUPT, { "expected CORRUPT for [$document], got $error" })
        }
        // A destroyed (seedless) entry cannot be written: CORRUPT, never a partial document.
        val destroyed = DatabaseHelper.stringToEntries(stored)
        destroyed[0].destroy()
        val writeError = try {
            DatabaseHelper.entriesToString(destroyed)
            null
        } catch (thrown: DatabaseHelper.VaultException) {
            thrown
        }
        expect(writeError?.status == DatabaseHelper.Status.CORRUPT, { "destroyed entry write: $writeError" })
        // The entry-count bound is a caller error, checked before any entry is serialized.
        val oversized = ArrayList(java.util.Collections.nCopies(InputPolicy.MAX_ENTRIES + 1, destroyed[0]))
        expectThrows(IllegalArgumentException::class.java) { DatabaseHelper.entriesToString(oversized) }
    }

    check("a poisoned vault transaction short-circuits every entry point before storage") {
        // `transactionPoisoned` is what an ambiguous metadata commit leaves behind; that commit path
        // needs FileHelper over the AtomicFile stand-in (which refuses) and SharedPreferences, so the
        // flag is set directly. Every entry point below must then return before touching storage:
        // reaching FileHelper would fail with UnsupportedOperationException, so a dropped guard
        // cannot pass silently.
        val poison = DatabaseHelper::class.java.getDeclaredField("saveAdmission")
        expect(Modifier.isPrivate(poison.modifiers) && Modifier.isStatic(poison.modifiers) &&
                poison.type == com.fairuniversal.offlineotp.domain.VaultMutationAdmission::class.java,
                { "shared admission shape changed" })
        poison.isAccessible = true
        val context = Context()
        val key = SecretKeySpec(ByteArray(32), "AES")
        val commits = AtomicInteger()
        val originalAdmission = poison.get(null)
        val admission = originalAdmission as com.fairuniversal.offlineotp.domain.VaultMutationAdmission
        admission.quarantine()
        try {
            expect(!DatabaseHelper.recoverPendingDatabase(context), { "recovery ran while poisoned" })
            val read = DatabaseHelper.readVault(context, key)
            expect(read == VaultReadResult.Unavailable(PersistenceReadFailure.RECOVERY_REQUIRED), { "read: $read" })
            DatabaseHelper.loadDatabaseResult(context, key).use { legacy ->
                expect(legacy.status == DatabaseHelper.Status.IO_FAILURE, { "legacy load: ${legacy.status}" })
            }
            val saved = DatabaseHelper.saveVault(context, ArrayList(), key)
            expect(saved == VaultWriteResult.RecoveryRequired(PersistenceCommitState.UNKNOWN), { "save: $saved" })
            expect(VaultSession.snapshot() is SessionState.Failed, { "a poisoned write left the session usable" })
            // A null list is accepted at the boundary (the Java reported it after the read).
            expect(!DatabaseHelper.saveDatabase(context, null, key), { "legacy save while poisoned" })
            val changed = DatabaseHelper.changeVaultEncryption(context, key, key, false) {
                commits.incrementAndGet()
                VaultCommitDecision.COMMITTED
            }
            expect(changed == VaultWriteResult.RecoveryRequired(PersistenceCommitState.UNKNOWN), { "change: $changed" })
            expect(!DatabaseHelper.changeEncryption(context, key, key, true) { commits.incrementAndGet() > 0 },
                    { "legacy change while poisoned" })
            expect(commits.get() == 0, { "a metadata commit ran while poisoned" })
            expect(!DatabaseHelper.canInitialize(context), { "initialization allowed while poisoned" })
        } finally {
            // Restore the same gate after the synthetic test; production never clears quarantine.
            val blockedField = admission.javaClass.getDeclaredField("blocked").apply { isAccessible = true }
            blockedField.setBoolean(admission, false)
            VaultSession.lock(SessionLockReason.RESET) // leave no failed session behind for later checks
        }
    }

    check("live metadata callbacks defer Settings startup recovery and migration") {
        // The real callback/promotion sequence is an Android test. Here the guard is set directly
        // to check that reentrant Settings construction and repository reads stay out of storage.
        val ownerField = DatabaseHelper::class.java.getDeclaredField("journalTransactions").apply { isAccessible = true }
        val owner = ownerField.get(null)
        val active = owner.javaClass.getDeclaredField("active").apply { isAccessible = true }
        val previous = active.getBoolean(owner)
        val context = SettingsContext()
        PreferenceManager.reset()
        val store = PreferenceManager.getDefaultSharedPreferences(context)
        store.edit().putString("perf_theme_mode", "manual").commit()
        active.setBoolean(owner, true)
        try {
            expect(!DatabaseHelper.recoverPendingDatabase(context), { "live journal treated as abandoned" })
            Settings(context)
            expect(store.contains("perf_theme_mode"), { "Settings migrated during a live metadata callback" })
            expect(DatabaseHelper.readVault(context, null) ==
                    VaultReadResult.Unavailable(PersistenceReadFailure.RECOVERY_REQUIRED), { "read during commit" })
            expect(!DatabaseHelper.canInitialize(context), { "nested initialization during commit" })
        } finally {
            active.setBoolean(owner, previous)
            PreferenceManager.reset()
        }
    }

    check("document writes are content-only, bounded and re-check permission around every chunk") {
        val directory = java.nio.file.Files.createTempDirectory("offlineotp-sandbox").toFile()
        try {
            val resolver = FakeResolver()
            val context = FakeStorageContext(resolver, File(directory, "cache"))
            val document = File(directory, "backup.json.aes")
            val uri = contentUri("document", "backup.json.aes")
            val data = ByteArray(20000) { (it % 251).toByte() }

            // Three 8 KiB chunks: asked before opening, after opening, before each chunk and after the flush.
            resolver.target = document
            val permission = ScriptedPermission()
            expect(StorageAccessHelper.saveFile(context, uri, data, permission), { "a permitted write failed" })
            expect(document.readBytes().contentEquals(data), { "written bytes differ" })
            expect(permission.asked == 6, { "permission asked ${permission.asked} times, expected 6" })
            expect(resolver.calls == listOf("open wt"), { "provider calls ${resolver.calls}" })
            expect(!resolver.descriptor!!.getFileDescriptor().valid(), { "descriptor left open after a write" })

            // Revoked before the third chunk: false, the write stops there and nothing stays open.
            val revoked = ScriptedPermission(refuseAt = 5)
            expect(!StorageAccessHelper.saveFile(context, uri, data, revoked), { "a revoked write reported success" })
            expect(document.length() == 16384L, { "revocation wrote ${document.length()} bytes" })
            expect(revoked.asked == 5, { "a revoked write kept asking: ${revoked.asked}" })
            expect(!resolver.descriptor!!.getFileDescriptor().valid(), { "descriptor left open after revocation" })

            // Refused right after opening (nothing written) and after the final flush (all written, still false).
            expect(!StorageAccessHelper.saveFile(context, uri, data, ScriptedPermission(refuseAt = 2)), { "after-open refusal" })
            expect(document.length() == 0L, { "after-open refusal wrote ${document.length()} bytes" })
            expect(!StorageAccessHelper.saveFile(context, uri, data, ScriptedPermission(refuseAt = 6)), { "final refusal" })
            expect(document.length() == data.size.toLong(), { "final refusal must not truncate what was written" })

            // An empty document is opened, flushed and permitted three times.
            val empty = ScriptedPermission()
            expect(StorageAccessHelper.saveFile(context, uri, ByteArray(0), empty) && empty.asked == 3, { "empty write" })
            expect(StorageAccessHelper.saveFile(context, uri, "Grüße"), { "legacy String overload" })
            expect(document.readText(Charsets.UTF_8) == "Grüße", { "legacy String overload encoding" })
            val legacyBytes = byteArrayOf(1, 2, 3)
            expect(StorageAccessHelper.saveFile(context, uri, legacyBytes), { "legacy byte-array overload" })
            expect(document.readBytes().contentEquals(legacyBytes), { "legacy byte-array write changed" })

            // Refused before the provider is touched: the scheme, the bounds, a missing URI/data,
            // and a permission that is already gone.
            resolver.calls.clear()
            val longUri = contentUri("x".repeat(InputPolicy.MAX_URI_CHARS))
            expect(!StorageAccessHelper.saveFile(context, null, data), { "legacy writer accepted a null URI" })
            expect(!StorageAccessHelper.saveFile(context, uri, null as ByteArray?), { "legacy writer accepted null data" })
            for ((label, refused) in listOf(
                    "null uri" to { StorageAccessHelper.saveFile(context, null, data, ScriptedPermission()) },
                    "null data" to { StorageAccessHelper.saveFile(context, uri, null as ByteArray?, ScriptedPermission()) },
                    "file scheme" to { StorageAccessHelper.saveFile(context, fileUri(document.path), data, ScriptedPermission()) },
                    "long uri" to { StorageAccessHelper.saveFile(context, longUri, data, ScriptedPermission()) },
                    "oversized" to { StorageAccessHelper.saveFile(context, uri, ByteArray(BoundedInputReader.MAX_DOCUMENT_BYTES + 1), ScriptedPermission()) },
                    "not permitted" to { StorageAccessHelper.saveFile(context, uri, data, ScriptedPermission(refuseAt = 1)) })) {
                expect(!refused(), { "$label was written" })
            }
            expect(resolver.calls.isEmpty(), { "the provider was reached by a refused write: ${resolver.calls}" })
            // The exact bound is still accepted.
            expect(StorageAccessHelper.saveFile(context, uri, ByteArray(BoundedInputReader.MAX_DOCUMENT_BYTES), ScriptedPermission()), { "exact bound" })

            // Provider failures are false, never an exception: no descriptor, or a SecurityException.
            resolver.target = null
            expect(!StorageAccessHelper.saveFile(context, uri, data, ScriptedPermission()), { "a missing descriptor reported success" })
            resolver.failure = SecurityException("revoked grant")
            expect(!StorageAccessHelper.saveFile(context, uri, data, ScriptedPermission()), { "a provider exception reported success" })
        } finally {
            directory.deleteRecursively()
        }
    }

    check("an unpermitted encryption change stops before reading the vault") {
        try {
            val key = SecretKeySpec(ByteArray(32), "AES")
            val generation = VaultSession.beginUnlock().generation
            expect(VaultSession.activate(key, generation) is SessionCommandResult.Applied, { "session not active" })
            var checks = 0
            val result = EncryptionHelper.tryEncryptionChange(
                    Context(), key, Constants.EncryptionType.KEYSTORE, null, null) {
                checks++
                false
            }
            expect(result == EncryptionHelper.EncryptionChangeResult.DECRYPTION_FAILED && checks == 1,
                    { "an unpermitted change did not stop at its first gate" })
        } finally {
            VaultSession.lock(SessionLockReason.RESET)
        }
    }

    check("encrypted backups round-trip through the SAF writer and reject wrong passwords/tampering") {
        val directory = java.nio.file.Files.createTempDirectory("offlineotp-encrypted-backup").toFile()
        try {
            val resolver = FakeResolver()
            val context = FakeStorageContext(resolver, File(directory, "cache"))
            val document = File(directory, "accounts.json.aes")
            val uri = contentUri("document", "accounts.json.aes")
            val password = "backup password ! with punctuation"
            val plaintext = "[{\"secret\":\"JBSWY3DPEHPK3PXP\",\"label\":\"alice\"}]"
            val permitted = ScriptedPermission()
            fun write(password: String, permission: java.util.function.BooleanSupplier): Boolean = object : GenericBackupTask(context, uri) {
                override fun getBackupType() = Constants.BackupType.ENCRYPTED
                override fun canWrite() = password.isNotEmpty() && permission.asBoolean
                override fun doBackup() = writePayload {
                    com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec.seal(password, plaintext)
                }
                fun runWrite() = doBackup()
            }.runWrite()

            resolver.target = document
            expect(write(password, permitted),
                    { "encrypted backup write failed" })
            expect(permitted.asked >= 5, { "permission checked ${permitted.asked} times" })

            // Read back through the same content-provider boundary used by import, not a raw path.
            resolver.input = ByteArrayInputStream(document.readBytes())
            val header = EncryptedBackupHeader.parse(StorageAccessHelper.loadFile(context, uri))
            expect(header.isArgon2id() && header.getMemoryKiB() == Constants.ARGON2_MEMORY_KIB &&
                    header.getIterations() == Constants.ARGON2_ITERATIONS &&
                    header.getParallelism() == Constants.ARGON2_PARALLELISM,
                    { "unexpected Argon2id backup header" })
            val key = header.deriveKey(password)
            val restored = String(EncryptionHelper.decrypt(key, header.getEncrypted()), StandardCharsets.UTF_8)
            expect(restored == plaintext, { "backup plaintext changed: $restored" })

            val wrongKey = header.deriveKey("$password-wrong")
            expectThrows(GeneralSecurityException::class.java) {
                EncryptionHelper.decrypt(wrongKey, header.getEncrypted())
            }
            val damaged = header.getEncrypted().apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() }
            expectThrows(GeneralSecurityException::class.java) { EncryptionHelper.decrypt(key, damaged) }

            val callsBeforeReject = resolver.calls.size
            expect(!write("", ScriptedPermission()), { "empty backup password accepted" })
            val denied = ScriptedPermission(refuseAt = 1)
            expect(!write(password, denied), { "denied backup succeeded" })
            expect(denied.asked == 1, { "backup permission was not checked first" })
            expect(resolver.calls.size == callsBeforeReject, { "a refused backup reached the provider" })
        } finally {
            directory.deleteRecursively()
        }
    }

    check("Android encrypted restore accepts framed backups and rejects headerless SHA-256 backups") {
        val directory = java.nio.file.Files.createTempDirectory("offlineotp-restore-formats").toFile()
        try {
            val resolver = FakeResolver()
            val context = FakeStorageContext(resolver, File(directory, "cache"))
            val uri = contentUri("document", "accounts.json.aes")
            val password = "fixture password"
            val plaintext = "[{\"secret\":\"JBSWY3DPEHPK3PXP\",\"label\":\"alice\"}]"
            val iterations = 1_000 // A supported historical PBKDF2 count, below today's writer range.
            val salt = ByteArray(12) { (it + 1).toByte() }
            val nonce = ByteArray(12) { (it + 21).toByte() }
            val key = EncryptionHelper.generateSymmetricKeyPBKDF2(password, iterations, salt)
            val ciphertext = EncryptionHelper.encrypt(key, javax.crypto.spec.IvParameterSpec(nonce),
                    plaintext.toByteArray(StandardCharsets.UTF_8))
            val current = ByteBuffer.allocate(4 + salt.size + nonce.size + ciphertext.size)
                .putInt(iterations).put(salt).put(nonce).put(ciphertext).array()

            fun restore(data: ByteArray): BackupTaskResult {
                resolver.input = ByteArrayInputStream(data)
                return withPoisonedTransaction {
                    object : EncryptedRestoreTask(context, uri, password) {
                        fun runNow(): BackupTaskResult = doInBackground()
                    }.runNow()
                }
            }

            val restored = restore(current)
            expect(restored.success && restored.payload == plaintext,
                    { "supported framed backup failed to restore" })

            // Produce an authentic pre-0.6.3 frame only as a negative test. Its nonce happens to
            // start with a valid current-format iteration count, so it passes the framing guard.
            val oldNonce = ByteBuffer.allocate(12).putInt(iterations).putLong(0x1020304050607080L).array()
            val oldKey = SecretKeySpec(MessageDigest.getInstance("SHA-256")
                .digest(password.toByteArray(StandardCharsets.UTF_8)), "AES")
            val oldCipher = Cipher.getInstance("AES/GCM/NoPadding")
            oldCipher.init(Cipher.ENCRYPT_MODE, oldKey, javax.crypto.spec.GCMParameterSpec(128, oldNonce))
            val headerless = oldNonce + oldCipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            expect(EncryptedBackupHeader.parse(headerless).getIterations() == iterations,
                    { "negative fixture did not reach the authentication step" })
            val rejected = restore(headerless)
            expect(!rejected.success && rejected.payload == null &&
                    rejected.messageId == R.string.backup_toast_import_decryption_failed,
                    { "headerless backup did not fail safely" })
        } finally {
            directory.deleteRecursively()
        }
    }

    check("automatic backups create unique documents under a selected SAF tree") {
        val requestedTypes = ArrayList<String?>()
        val requestedNames = ArrayList<String?>()
        val treeUri = contentUri("tree", "drive-root")
        val tree = object : DocumentFile() {
            override fun getUri(): Uri = treeUri
            override fun delete(): Boolean = false
            override fun createFile(mimeType: String?, name: String?): DocumentFile? {
                requestedTypes.add(mimeType)
                requestedNames.add(name)
                return object : DocumentFile() {
                    override fun getUri(): Uri = contentUri("document", name ?: "missing")
                    override fun delete(): Boolean = true
                    override fun canWrite(): Boolean = true
                }
            }
        }
        val resolver = FakeResolver()
        val context = FakeStorageContext(resolver, File("/tmp/offlineotp-cache"))
        DocumentFile.treeFactory = { _, _ -> tree }
        try {
            val first = BackupHelper.backupFile(context, treeUri, Constants.BackupType.ENCRYPTED)
            val second = BackupHelper.backupFile(context, treeUri, Constants.BackupType.ENCRYPTED)
            expect(first.errorMessage == 0 && first.file != null, { "first tree backup file was not created" })
            expect(second.errorMessage == 0 && second.file != null, { "second tree backup file was not created" })
            expect(requestedTypes == listOf(Constants.BACKUP_MIMETYPE_CRYPT,
                    Constants.BACKUP_MIMETYPE_CRYPT), { "unexpected backup MIME types $requestedTypes" })
            expect(requestedNames.size == 2 && requestedNames[0] != requestedNames[1],
                    { "automatic backup would overwrite an earlier document: $requestedNames" })
            expect(requestedNames.all { it != null && it.startsWith("otp_accounts_") && it.endsWith(".json.aes") },
                    { "unexpected encrypted backup names $requestedNames" })
        } finally {
            DocumentFile.treeFactory = null
        }
    }

    check("document reads are bounded and file URIs stay confined to the private cache") {
        val directory = java.nio.file.Files.createTempDirectory("offlineotp-sandbox").toFile()
        try {
            val resolver = FakeResolver()
            val cache = File(directory, "cache").apply { mkdirs() }
            val context = FakeStorageContext(resolver, cache)
            val bytes = "{\"version\":1}".toByteArray(Charsets.UTF_8)

            // A content document is read through the provider, and the provider's stream is closed.
            val stream = ClosingStream(bytes)
            resolver.input = stream
            expect(StorageAccessHelper.loadFile(context, contentUri("document", "a")).contentEquals(bytes), { "content read" })
            expect(stream.closed, { "the provider stream was left open" })
            resolver.input = ByteArrayInputStream(bytes)
            expect(StorageAccessHelper.loadFileString(context, contentUri("document", "a")) == "{\"version\":1}", { "text read" })

            // A cache fixture is allowed, through the same provider path.
            resolver.input = ByteArrayInputStream(bytes)
            expect(StorageAccessHelper.loadFile(context, fileUri(File(cache, "fixture.png").path)).contentEquals(bytes),
                    { "a private cache fixture was refused" })

            // Everything else is an IOException before the provider is asked for a stream.
            resolver.calls.clear()
            val sibling = File(directory, "cache-evil/fixture.png").path      // shares the cache prefix
            val traversal = cache.path + "/../secrets.dat"                     // canonicalized out of the cache
            for ((label, uri) in listOf(
                    "null" to null,
                    "long" to contentUri("x".repeat(InputPolicy.MAX_URI_CHARS)),
                    "http" to Uri.Builder().scheme("https").authority("example.org").appendPath("a").build(),
                    "outside" to fileUri(File(directory, "secrets.dat").path),
                    "sibling" to fileUri(sibling),
                    "traversal" to fileUri(traversal),
                    "cache itself" to fileUri(cache.path),
                    "empty path" to Uri.Builder().scheme("file").build())) {
                expectThrows(IOException::class.java) { StorageAccessHelper.loadFile(context, uri) }
                expect(StorageAccessHelper.loadFileString(context, uri) == "", { "$label produced text" })
            }
            expect(resolver.calls.isEmpty(), { "a refused URI reached the provider: ${resolver.calls}" })

            // The byte limit holds regardless of what the provider reports or streams.
            resolver.input = ZeroStream(BoundedInputReader.MAX_DOCUMENT_BYTES + 1L)
            expectThrows(IOException::class.java) { StorageAccessHelper.loadFile(context, contentUri("big")) }
            resolver.input = null
            expectThrows(IOException::class.java) { StorageAccessHelper.loadFile(context, contentUri("none")) }
            // Provider exceptions propagate from loadFile but are mapped to an empty string by its legacy text adapter.
            resolver.failure = SecurityException("revoked grant")
            expectThrows(SecurityException::class.java) { StorageAccessHelper.loadFile(context, contentUri("a")) }
            expect(StorageAccessHelper.loadFileString(context, contentUri("a")) == "", { "provider failure produced text" })
        } finally {
            directory.deleteRecursively()
        }
    }

    check("document display names are advisory, bounded and lose ASCII control characters") {
        val resolver = FakeResolver()
        val context = FakeStorageContext(resolver, File("."))
        val uri = contentUri("document", "last-segment.json")

        val cursor = FakeCursor("My\u0000Backup\n\t.json\u007F")
        resolver.cursor = cursor
        expect(StorageAccessHelper.getContentFileName(context, uri) == "MyBackup.json", { "control characters kept" })
        expect(cursor.closed, { "the metadata cursor was left open" })
        expect(resolver.projection == listOf(OpenableColumns.DISPLAY_NAME), { "projection ${resolver.projection}" })
        // \p{Cntrl} is the ASCII set of java.util.regex: a C1 control such as U+0085 is not stripped.
        resolver.cursor = FakeCursor("name\u0085")
        expect(StorageAccessHelper.getContentFileName(context, uri) == "name\u0085", { "C1 control handling changed" })

        // Unusable metadata falls back to the last path segment.
        for (unusable in listOf<Cursor?>(null, FakeCursor("x", hasRow = false), FakeCursor("x", column = -1), FakeCursor(null))) {
            resolver.cursor = unusable
            expect(StorageAccessHelper.getContentFileName(context, uri) == "last-segment.json", { "fallback for $unusable" })
        }
        resolver.failure = IllegalStateException("provider died")
        expect(StorageAccessHelper.getContentFileName(context, uri) == "last-segment.json", { "query failure" })
        resolver.failure = null

        // The length bound applies before stripping; bad input yields the "backup" placeholder.
        resolver.cursor = FakeCursor("\u0000".repeat(InputPolicy.MAX_TEXT_CHARS + 1))
        expect(StorageAccessHelper.getContentFileName(context, uri) == "backup", { "the bound was applied after stripping" })
        resolver.cursor = FakeCursor("n".repeat(InputPolicy.MAX_TEXT_CHARS))
        expect(StorageAccessHelper.getContentFileName(context, uri) == "n".repeat(InputPolicy.MAX_TEXT_CHARS), { "exact bound" })
        resolver.cursor = null
        expect(StorageAccessHelper.getContentFileName(context, null) == "backup", { "null uri" })
        expect(StorageAccessHelper.getContentFileName(context, contentUri("x".repeat(InputPolicy.MAX_URI_CHARS))) == "backup",
                { "long uri" })
        expect(StorageAccessHelper.getContentFileName(context, Uri.Builder().scheme("content").authority("a").build()) == "backup",
                { "no metadata and no path segment" })

        // Only content URIs are queried; a file URI goes straight to its last segment.
        resolver.calls.clear()
        expect(StorageAccessHelper.getContentFileName(context, fileUri("/data/cache/plain.png")) == "plain.png", { "file name" })
        expect(resolver.calls.isEmpty(), { "a file URI was queried: ${resolver.calls}" })
    }

    check("the storage and backup helpers keep their static Java surface") {
        val storage = StorageAccessHelper::class.java
        expectPublicFieldValue(storage, "INSTANCE", StorageAccessHelper, storage, true)
        for (signature in listOf(
                "static boolean saveFile(Context,Uri,byte[])",
                "static boolean saveFile(Context,Uri,byte[],BooleanSupplier)",
                "static boolean saveFile(Context,Uri,String)",
                "static String getContentFileName(Context,Uri)",
                "static byte[] loadFile(Context,Uri)",
                "static String loadFileString(Context,Uri)")) {
            expectMethod(storage, signature)
        }
        // Java callers (ScanQRCodeFromFile) catch IOException around loadFile, so it must stay declared.
        val load = storage.getMethod("loadFile", Context::class.java, Uri::class.java)
        expect(load.exceptionTypes.toList() == listOf(IOException::class.java), { "loadFile throws ${load.exceptionTypes.toList()}" })
        expect(storage.declaredMethods.filter { Modifier.isPublic(it.modifiers) && Modifier.isStatic(it.modifiers) }
                .none { it.exceptionTypes.isNotEmpty() && it.name != "loadFile" }, { "an unexpected checked exception appeared" })

        expect(BackupHelper::class.java.declaredMethods.none { it.name == "backupToFile" },
                { "superseded encryption/write wrapper returned" })
        for (signature in listOf(
                "static EncryptionChangeResult tryEncryptionChange(Context,SecretKey,EncryptionType,byte[],EncryptionChangeCallback)",
                "static EncryptionChangeResult tryEncryptionChange(Context,SecretKey,EncryptionType,byte[],EncryptionChangeCallback,BooleanSupplier)")) {
            expectMethod(EncryptionHelper::class.java, signature)
        }

        // BackupFile stays a mutable, extendable Java-style holder with public fields.
        val backupFile = BackupHelper.BackupFile::class.java
        expect(!Modifier.isFinal(backupFile.modifiers) && Modifier.isStatic(backupFile.modifiers),
                { "BackupFile is final or no longer a static nested class" })
        expect(backupFile.enclosingClass == BackupHelper::class.java, { "BackupFile moved" })
        for ((name, fieldType) in listOf("file" to androidx.documentfile.provider.DocumentFile::class.java, "errorMessage" to INT_TYPE)) {
            val found = field(backupFile, name)!!
            expect(found.type == fieldType && Modifier.isPublic(found.modifiers) && !Modifier.isFinal(found.modifiers) &&
                    !Modifier.isStatic(found.modifiers), { "BackupFile.$name is no longer a public mutable field" })
        }
        val fresh = BackupHelper.BackupFile()
        expect(fresh.file == null && fresh.errorMessage == 0, { "BackupFile defaults changed" })
        expect(backupFile.declaredMethods.none { it.name.startsWith("get") || it.name.startsWith("set") },
                { "BackupFile grew accessors instead of fields" })
    }

    check("QR image decoding keeps its bounds, two decode passes and the last failure's message") {
        val resolver = FakeResolver()
        val context = FakeStorageContext(resolver, File("."))
        val image = contentUri("document", "qr.png")
        val decodes = ArrayList<Boolean>()        // inJustDecodeBounds of every BitmapFactory call
        var fullDecodeConfig: Bitmap.Config? = null
        fun serve(boundsWidth: Int, boundsHeight: Int, bitmap: Bitmap?) {
            resolver.input = ByteArrayInputStream(byteArrayOf(1, 2, 3))
            decodes.clear()
            BitmapFactory.decoder = { bounds, options ->
                decodes.add(bounds)
                if (bounds) {
                    options.outWidth = boundsWidth
                    options.outHeight = boundsHeight
                    null
                } else {
                    fullDecodeConfig = options.inPreferredConfig
                    bitmap
                }
            }
        }
        fun scan(uri: Uri? = image): Pair<String?, List<Int>> {
            Toast.shown.clear()
            QRCodeReader.calls.clear()
            val failures = ArrayList<Int>()
            val contents = ScanQRCodeFromFile.scanQRImageReporting(context, uri) { failures.add(it) }
            expect(Toast.shown.isEmpty(), { "reporting QR decoder opened native feedback" })
            return contents to failures
        }
        val loadError = null to listOf(R.string.toast_file_load_error)
        val stderr = System.err
        val printed = java.io.ByteArrayOutputStream()
        System.setErr(java.io.PrintStream(printed, true))
        try {
            // Unreadable documents: an IOException (no URI) and a provider RuntimeException.
            serve(4, 3, Bitmap(4, 3))
            expect(scan(null) == loadError, { "missing document" })
            resolver.failure = SecurityException("revoked grant")
            expect(scan() == loadError, { "provider failure" })
            resolver.failure = null
            expect(decodes.isEmpty(), { "an unreadable document reached the decoder" })

            // Bounds are checked before the full decode: undecodable, empty and oversized images.
            for ((width, height) in listOf(-1 to -1, 0 to 3, InputPolicy.MAX_IMAGE_DIMENSION + 1 to 3, 3000 to 3000)) {
                serve(width, height, Bitmap(4, 3))
                expect(scan() == loadError, { "bounds ${width}x$height were accepted" })
                expect(decodes == listOf(true), { "the full decode ran after rejected bounds ${width}x$height" })
            }
            // The full decode may still fail, or disagree with the bounds; the bitmap is recycled.
            serve(4, 3, null)
            expect(scan() == loadError && decodes == listOf(true, false), { "a failed full decode" })
            val shrunk = Bitmap(0, 3)
            serve(4, 3, shrunk)
            expect(scan() == loadError && shrunk.isRecycled(), { "an invalid decoded bitmap was kept" })
            expect(QRCodeReader.calls.isEmpty(), { "a rejected image reached the QR reader" })

            // First pass: ARGB_8888 pixels copied row by row, the bitmap recycled, QR-only hints.
            val pixels = IntArray(12) { it * 7 + 1 }
            val bitmap = Bitmap(4, 3, pixels)
            serve(4, 3, bitmap)
            QRCodeReader.script.add(com.google.zxing.Result("otpauth://totp/synthetic?secret=GEZDGNBVGY3TQOJQ"))
            expect(scan() == ("otpauth://totp/synthetic?secret=GEZDGNBVGY3TQOJQ" to emptyList<Int>()), { "first pass" })
            expect(bitmap.isRecycled() && fullDecodeConfig == Bitmap.Config.ARGB_8888, { "decode config or recycling" })
            expect(QRCodeReader.calls.size == 1, { "a successful first pass was retried" })
            val (decoded, firstHints) = QRCodeReader.calls[0]
            val source = decoded.binarizerForChecks().getLuminanceSource() as RGBLuminanceSource
            expect(source.getWidth() == 4 && source.getHeight() == 3 && source.pixels.contentEquals(pixels),
                    { "the luminance source does not carry the bitmap's pixels" })
            expect(firstHints == mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)),
                    { "first-pass hints $firstHints" })

            // Second pass with TRY_HARDER on the same binary bitmap, after a failure or a textless result.
            for (first in listOf<Any>(NotFoundException.getNotFoundInstance(), com.google.zxing.Result(null))) {
                serve(4, 3, Bitmap(4, 3, IntArray(12)))
                QRCodeReader.script.add(first)
                QRCodeReader.script.add(com.google.zxing.Result("second"))
                expect(scan() == ("second" to emptyList<Int>()), { "retry after $first" })
                expect(QRCodeReader.calls.size == 2 && QRCodeReader.calls[0].first === QRCodeReader.calls[1].first,
                        { "the retry decoded a different bitmap" })
                expect(QRCodeReader.calls[1].second == mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                        DecodeHintType.TRY_HARDER to true), { "retry hints ${QRCodeReader.calls[1].second}" })
            }

            // Both passes fail: the last ReaderException decides the message; none means "not found".
            val checksum = ChecksumException.getChecksumInstance()
            val format = FormatException.getFormatInstance()
            val notFound = NotFoundException.getNotFoundInstance()
            for ((outcomes, message) in listOf(
                    listOf<Any>(checksum, format) to R.string.toast_qr_format_error,
                    listOf<Any>(format, checksum) to R.string.toast_qr_checksum_exception,
                    listOf<Any>(notFound, notFound) to R.string.toast_qr_error,
                    listOf<Any>(checksum, com.google.zxing.Result(null)) to R.string.toast_qr_checksum_exception,
                    listOf<Any>(com.google.zxing.Result(null), com.google.zxing.Result(null)) to R.string.toast_qr_error)) {
                serve(4, 3, Bitmap(4, 3, IntArray(12)))
                QRCodeReader.script.addAll(outcomes)
                expect(scan() == (null to listOf(message)), { "failure message for $outcomes" })
            }
            expect(R.string.toast_qr_error != R.string.toast_qr_format_error, { "resource stand-ins are not distinct" })
            // The no-logs convention: decode failures report through the callback/toast, never stderr.
            expect(printed.toString().isEmpty(), { "decode failures wrote to stderr" })
        } finally {
            System.setErr(stderr)
            BitmapFactory.decoder = null
            QRCodeReader.script.clear()
            QRCodeReader.calls.clear()
            Toast.shown.clear()
        }
    }

    check("View-free defaults preserve typed values credentials file identity and initialization marker") {
        val fixture = SettingsFixture()
        val context = fixture.context
        val store = fixture.store
        val preferences = com.fairuniversal.offlineotp.Utilities.AppPreferences
        expect(preferences.getDefaultSharedPreferences(context) === store, { "default preference file changed" })
        fixture.seed(R.string.settings_key_encryption, "password")
        fixture.seed(R.string.settings_key_auth_credentials, "keep-verifier")
        fixture.seed(R.string.settings_key_backup_password_enc, "keep-encrypted-backup")
        store.edit().putInt(context.getString(R.string.settings_key_auth_inactivity_delay), 777).commit()
        preferences.setDefaultValues(context, R.xml.preferences, false)
        expect(fixture.settings.getEncryption() == Constants.EncryptionType.PASSWORD, { "default replaced encryption" })
        expect(fixture.settings.getAuthCredentials() == "keep-verifier", { "default replaced credentials" })
        expect(store.getString(context.getString(R.string.settings_key_backup_password_enc), "") == "keep-encrypted-backup",
            { "default touched encrypted backup password" })
        expect(fixture.settings.getAuthInactivityDelay() == 777, { "default replaced chosen timeout" })
        expect(store.getInt(context.getString(R.string.settings_key_tap_to_reveal_timeout), -1) == 30,
            { "number default lost integer type" })
        expect(store.getString(context.getString(R.string.settings_key_auto_backup_keep), "missing") == "0",
            { "list default lost string type" })
        // Every field the settings screen offers, which is what the desktop and Apple hosts search too.
        expect(store.getStringSet(context.getString(R.string.settings_key_search_includes), emptySet()) ==
            Constants.SearchIncludes.values().map { it.name.lowercase() }.toSet(),
            { "a fresh vault must search every field the settings screen offers" })
        expect(store.getBoolean(context.getString(R.string.settings_key_relock_screen_off), false), { "boolean default missing" })
        store.edit().remove(context.getString(R.string.settings_key_relock_screen_off)).commit()
        preferences.setDefaultValues(context, R.xml.preferences, false)
        expect(!store.contains(context.getString(R.string.settings_key_relock_screen_off)), { "ignored initialization marker" })
        preferences.setDefaultValues(context, R.xml.preferences, true)
        expect(store.getBoolean(context.getString(R.string.settings_key_relock_screen_off), false), { "reset failed to reapply defaults" })
        expect(fixture.settings.getAuthCredentials() == "keep-verifier", { "reset defaults overwrote credentials" })
        expect(android.content.Context.preferenceFileRequests.all { it.second == android.content.Context.MODE_PRIVATE },
            { "preference file permissions changed" })
        expectThrows(IllegalArgumentException::class.java) { preferences.setDefaultValues(context, -1, true) }
    }

    check("Settings host transactions use the same existing preference store") {
        val context = Context()
        val original = android.preference.PreferenceManager.getDefaultSharedPreferences(context)
        val settings = Settings(context)
        expect(settings.preferenceStore() === original, { "Compose settings switched preference files" })
    }

    check("the notification permission request is gated on Android 13 and a missing grant") {
        class FakeActivity(private val granted: Boolean) : android.app.Activity() {
            override fun checkSelfPermission(permission: String): Int =
                if (granted && permission == android.Manifest.permission.POST_NOTIFICATIONS) PackageManager.PERMISSION_GRANTED
                else PackageManager.PERMISSION_DENIED
        }
        val sdk = android.os.Build.VERSION.SDK_INT
        try {
            android.os.Build.VERSION.SDK_INT = 32
            val beforeTiramisu = FakeActivity(granted = false)
            NotificationHelper.requestNotificationPermission(beforeTiramisu)
            expect(beforeTiramisu.requested.isEmpty(), { "asked for a runtime permission before Android 13" })

            android.os.Build.VERSION.SDK_INT = 33
            val missing = FakeActivity(granted = false)
            NotificationHelper.requestNotificationPermission(missing)
            expect(missing.requested == listOf(listOf("android.permission.POST_NOTIFICATIONS") to 1),
                    { "request ${missing.requested}" })
            val granted = FakeActivity(granted = true)
            NotificationHelper.requestNotificationPermission(granted)
            expect(granted.requested.isEmpty(), { "asked again although granted" })
        } finally {
            android.os.Build.VERSION.SDK_INT = sdk
        }
    }

    check("the QR and notification helpers keep their static Java surface") {
        val qr = ScanQRCodeFromFile::class.java
        expectPublicFieldValue(qr, "INSTANCE", ScanQRCodeFromFile, qr, true)
        expect(publicMethods(qr) == listOf("String scanQRImageReporting(Context,Uri,Function1)"), { "QR surface ${publicMethods(qr)}" })
        // The hint maps are built once: QR only, and the retry map is a copy that adds TRY_HARDER.
        fun hints(name: String): Map<*, *> = field(qr, name)!!.let {
            it.isAccessible = true
            it.get(null) as Map<*, *>
        }
        val normal = hints("HINTS")
        val harder = hints("HINTS_HARDER")
        expect(normal is java.util.EnumMap<*, *> && harder is java.util.EnumMap<*, *> && normal !== harder,
                { "hint maps are not separate EnumMaps" })
        expect(normal[DecodeHintType.POSSIBLE_FORMATS] is java.util.Vector<*>, { "barcode formats container changed" })
        expect(normal == mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)), { "normal hints $normal" })
        expect(harder == mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true), { "harder hints $harder" })

        // NotificationHelper's channel and notification members are not reflected here (the Python
        // guards pin them); its fields are.
        val notifications = NotificationHelper::class.java
        expectPublicFieldValue(notifications, "INSTANCE", NotificationHelper, notifications, true)
        val permission = field(notifications, "POST_NOTIFICATIONS_PERMISSION")!!
        permission.isAccessible = true
        expect(Modifier.isPrivate(permission.modifiers) && permission.get(null) == "android.permission.POST_NOTIFICATIONS",
                { "permission constant changed" })
    }

    check("bounded document reads reject oversize input and keep the caller's stream") {
        expect(BoundedInputReader.read(ByteArrayInputStream(ByteArray(0)), 0).isEmpty(), { "empty" })
        val exact = byteArrayOf(0, 1, 255.toByte())
        expect(BoundedInputReader.read(ByteArrayInputStream(exact), exact.size).contentEquals(exact), { "exact" })
        expectThrows(IOException::class.java) { BoundedInputReader.read(ByteArrayInputStream(ByteArray(4)), 3) }
        expectThrows(IOException::class.java) { BoundedInputReader.read(ByteArrayInputStream(ByteArray(1)), 0) }
        expectThrows(IOException::class.java) { BoundedInputReader.read(null, 10) }
        expectThrows(IllegalArgumentException::class.java) { BoundedInputReader.read(ByteArrayInputStream(ByteArray(0)), -1) }
        expectThrows(IllegalArgumentException::class.java) { BoundedInputReader.read(ByteArrayInputStream(ByteArray(0)), Int.MAX_VALUE) }

        var consumed = 0
        val unending = object : InputStream() {
            override fun read(): Int {
                consumed++
                return 7
            }
        }
        expectThrows(IOException::class.java) { BoundedInputReader.read(unending, 9000) }
        expect(consumed == 9001, { "consumed $consumed" })

        val data = ByteArray(9000) { 7 }
        val shortReader = object : ByteArrayInputStream(data) {
            private var returnZero = true
            override fun read(bytes: ByteArray, offset: Int, count: Int): Int {
                if (returnZero) {
                    returnZero = false
                    return 0
                }
                return super.read(bytes, offset, minOf(count, 3))
            }
        }
        expect(BoundedInputReader.read(shortReader, data.size).contentEquals(data), { "short reads" })

        val broken = object : InputStream() {
            override fun read(): Int = throw IOException("provider failed")
        }
        expectThrows(IOException::class.java) { BoundedInputReader.read(broken, 10) }

        var closed = false
        val owned = object : ByteArrayInputStream(byteArrayOf(1)) {
            override fun close() {
                closed = true
            }
        }
        BoundedInputReader.read(owned, 1)
        expect(!closed, { "caller stream was closed" })
    }

    check("bounded provider output cannot become partial data") {
        val output = BoundedOutput(3)
        output.write(byteArrayOf(1, 2, 3), 0, 3)
        expectThrows(IllegalStateException::class.java) { output.write(4) }
        expect(output.overflowed(), { "overflow flag" })
        expect(output.size() == 3, { "size ${output.size()}" })

        val fresh = BoundedOutput(0)
        expect(!fresh.overflowed(), { "flag before writes" })
        fresh.write(ByteArray(0), 0, 0)
        expectThrows(IllegalStateException::class.java) { fresh.write(byteArrayOf(1), 0, 1) }
        expect(fresh.overflowed() && fresh.size() == 0, { "size after rejected write" })
        expectThrows(IllegalArgumentException::class.java) { BoundedOutput(-1) }

        val negative = BoundedOutput(2)
        expectThrows(IllegalStateException::class.java) { negative.write(byteArrayOf(1), 0, -1) }
        expect(negative.overflowed(), { "negative length counts as overflow" })
        // A negative offset is still the superclass's business (platform IndexOutOfBoundsException).
        val offset = BoundedOutput(2)
        expectThrows(IndexOutOfBoundsException::class.java) { offset.write(byteArrayOf(1), -1, 1) }
    }

    check("encrypted backup header framing is validated before derivation") {
        fun backup(iterations: Int): ByteArray {
            val data = ByteArray(EncryptedBackupHeader.MIN_BACKUP_BYTES)
            ByteBuffer.wrap(data).putInt(iterations)
            Arrays.fill(data, 4, data.size, 7.toByte())
            return data
        }
        expect(EncryptedBackupHeader.MIN_BACKUP_BYTES == 44, { "minimum size" })
        for (count in intArrayOf(1, 10000, 140000, 160000, EncryptedBackupHeader.MAX_ITERATIONS)) {
            val header = EncryptedBackupHeader.parse(backup(count))
            expect(header.getIterations() == count, { "iterations $count" })
            expect(header.getSalt().size == 12, { "salt size" })
            expect(header.getEncrypted().size == 28, { "cipher size" })
        }
        expectThrows(IllegalArgumentException::class.java) { EncryptedBackupHeader.parse(null) }
        for (length in 0 until EncryptedBackupHeader.MIN_BACKUP_BYTES) {
            val truncated = Arrays.copyOf(backup(140000), length)
            expectThrows(IllegalArgumentException::class.java) { EncryptedBackupHeader.parse(truncated) }
        }
        for (count in intArrayOf(Int.MIN_VALUE, -1, 0, EncryptedBackupHeader.MAX_ITERATIONS + 1, Int.MAX_VALUE)) {
            expectThrows(IllegalArgumentException::class.java) { EncryptedBackupHeader.parse(backup(count)) }
        }
        val oversized = ByteArray(BoundedInputReader.MAX_DOCUMENT_BYTES + 1)
        ByteBuffer.wrap(oversized).putInt(140000)
        expectThrows(IllegalArgumentException::class.java) { EncryptedBackupHeader.parse(oversized) }

        val data = backup(140000)
        val header = EncryptedBackupHeader.parse(data)
        Arrays.fill(data, 0)
        expect(header.getIterations() == 140000, { "iterations after source wipe" })
        expect(header.getSalt()[0] == 7.toByte(), { "salt after source wipe" })
        expect(header.getEncrypted()[0] == 7.toByte(), { "cipher after source wipe" })
        header.getSalt()[0] = 0
        header.getEncrypted()[0] = 0
        expect(header.getSalt()[0] == 7.toByte(), { "salt copy" })
        expect(header.getEncrypted()[0] == 7.toByte(), { "cipher copy" })
    }

    check("screen timers stay single-loop, cancellable and permanently closed") {
        var ticks = 0
        var expiries = 0
        val scheduler = FakeScheduler()
        val timers = ScreenTimerController(scheduler, Runnable { ticks++ }, Runnable { expiries++ })

        timers.startTicks()
        timers.startTicks()
        scheduler.advance(3000)
        expect(ticks == 4, { "ticks after 3s with double start: $ticks" })

        timers.pause()
        val ticksAfterPause = ticks
        scheduler.advance(5000)
        expect(ticks == ticksAfterPause, { "ticks after pause: $ticks" })

        timers.startTicks()
        scheduler.advance(2000)
        expect(ticks == ticksAfterPause + 3, { "ticks after resume: $ticks" })

        timers.restartInactivity(5000)
        scheduler.advance(4999)
        expect(expiries == 0, { "expired early: $expiries" })
        scheduler.advance(1)
        expect(expiries == 1, { "expiry missing: $expiries" })

        timers.restartInactivity(1000)
        timers.restartInactivity(10000)
        scheduler.advance(2000)
        expect(expiries == 1, { "superseded inactivity fired: $expiries" })

        timers.cancelInactivity()
        scheduler.advance(60000)
        expect(expiries == 1, { "cancelled inactivity fired: $expiries" })

        timers.close()
        val ticksAfterClose = ticks
        timers.startTicks()
        timers.restartInactivity(1)
        scheduler.advance(60000)
        expect(ticks == ticksAfterClose && expiries == 1, { "closed controller restarted" })
    }

    check("stale timer callbacks cannot restart a stopped or closed controller") {
        var ticks = 0
        val scheduler = FakeScheduler()
        val timers = ScreenTimerController(scheduler, Runnable { ticks++ }, Runnable {})
        timers.startTicks()
        val stale = scheduler.runNext()
        expect(stale && ticks == 1, { "first tick" })
        val dequeued = scheduler.lastPosted!!
        timers.stopTicks()
        dequeued.run()
        expect(ticks == 1, { "dequeued tick still ran the callback" })
        expect(!scheduler.runNext(), { "stopped timer rescheduled itself" })

        var expired = 0
        val closing = FakeScheduler()
        lateinit var closeTimers: ScreenTimerController
        closeTimers = ScreenTimerController(closing, Runnable { closeTimers.stopTicks() }, Runnable { expired++ })
        closeTimers.startTicks()
        closing.advance(5000)
        expect(ticks == 1, { "self-stopping tick loop kept running" })

        closeTimers.restartInactivity(3000)
        val pendingExpiry = closing.lastPosted!!
        closing.skip(10000)
        closeTimers.close()
        pendingExpiry.run()
        expect(expired == 0, { "closed controller expired the session: $expired" })
    }

    check("inactivity uses elapsed time and survives a device sleep") {
        var expired = 0
        val scheduler = FakeScheduler()
        val timers = ScreenTimerController(scheduler, Runnable {}, Runnable { expired++ })
        timers.restartInactivity(5000)
        scheduler.advance(1000)
        expect(expired == 0, { "early expiry" })
        scheduler.skip(60000)
        scheduler.advance(0)
        expect(expired == 1, { "expiry missed after sleep: $expired" })

        var disabled = 0
        val other = FakeScheduler()
        val zero = ScreenTimerController(other, Runnable {}, Runnable { disabled++ })
        zero.restartInactivity(0)
        other.advance(60000)
        expect(disabled == 0, { "zero delay expired" })
        zero.restartInactivity(-5)
        other.advance(60000)
        expect(disabled == 0, { "negative delay expired" })
    }

    check("session contract keeps one authority and one-use secrets") {
        val session = SessionController(Any())
        expect(session.snapshot() is SessionState.Locked, { "initial state" })
        val attempt = session.beginUnlock()
        expect(session.currentKey() == null, { "key before activation" })
        val first = SecretKeySpec(ByteArray(16), "AES")
        expect(session.activate(first, attempt.generation) is SessionCommandResult.Applied, { "activation" })
        expect(session.currentKey() === first, { "current key" })
        val epoch = session.snapshot().generation
        session.activate(first, epoch)
        expect(session.snapshot().generation == epoch, { "same key advanced the generation" })
        session.activate(SecretKeySpec(ByteArray(16), "AES"), epoch)
        expect(!session.isCurrent(epoch), { "stale generation is still current" })
    }

    check("stale activation and a failed session never install a key") {
        val session = SessionController(Any())
        val epoch = session.beginUnlock().generation
        session.lock(SessionLockReason.SCREEN_OFF)
        val stale = session.activate(SecretKeySpec(ByteArray(16), "AES"), epoch) as SessionCommandResult.Rejected
        expect(stale.reason == SessionRejection.STALE_GENERATION, { "stale rejection" })
        session.fail(SessionFailure.RECOVERY_REQUIRED)
        val rejected = session.activate(SecretKeySpec(ByteArray(16), "AES"),
                session.snapshot().generation) as SessionCommandResult.Rejected
        expect(rejected.reason == SessionRejection.FAILED_SESSION, { "failed rejection" })
        expect(session.currentKey() == null, { "key installed into a failed session" })
        session.beginUnlock()
        expect(session.snapshot() is SessionState.Unlocking, { "a fresh attempt is explicit" })
    }

    check("owned secrets are one-use and redacted") {
        val source = byteArrayOf(1, 2, 3)
        val secret = OwnedSecret.copyOf(source)
        source.fill(0)
        expect(secret.toString() == "OwnedSecret(redacted)", { secret.toString() })
        val transferred = secret.takeBytes()
        expect(transferred.contentEquals(byteArrayOf(1, 2, 3)), { "transferred bytes" })
        secret.close()
        expect(transferred.contentEquals(byteArrayOf(1, 2, 3)), { "ownership stayed with the caller" })
        expectThrows(IllegalStateException::class.java) { secret.takeBytes() }
        transferred.fill(0)

        val closed = OwnedSecret.copyOf(ByteArray(16))
        closed.close()
        closed.close()
        expectThrows(IllegalStateException::class.java) { closed.takeBytes() }
        expectThrows(IllegalArgumentException::class.java) { OwnedSecret.copyOf(ByteArray(0)) }
        expectThrows(IllegalArgumentException::class.java) { OwnedSecret.copyOf(ByteArray(65)) }
    }

    check("task lifecycle is one-shot and revocation replaces pending completion") {
        val task = TaskController(10)
        expect(task.snapshot() is TaskState.Ready, { "ready" })
        expect(task.start() == TaskStart.STARTED, { "start" })
        expect(task.snapshot() is TaskState.Running, { "running" })
        expect(task.start() == TaskStart.ALREADY_SUBMITTED, { "double start" })
        expect(task.complete(TaskCompletion.VALUE), { "complete" })
        expect(task.claimDelivery(), { "claim delivery" })
        expect((task.snapshot() as TaskState.Delivered).completion == TaskCompletion.VALUE, { "delivered value" })
        expect(task.deliveryConsumed(), { "delivery consumed" })
        expect(!task.claimDelivery(), { "second claim" })
        expect(!task.cancel(TaskCancellation.EXPLICIT), { "cancel after delivery" })

        val revoked = TaskController(5)
        revoked.start()
        revoked.complete(TaskCompletion.VALUE)
        revoked.observeGeneration(6)
        expect((revoked.snapshot() as TaskState.Cancelled).reason == TaskCancellation.SESSION_REVOKED, { "revocation" })
        expect(revoked.claimDelivery(), { "cancellation delivery" })
        expect(!revoked.complete(TaskCompletion.FAILURE), { "complete after revocation" })

        val delivered = TaskController(5)
        delivered.start()
        delivered.complete(TaskCompletion.VALUE)
        delivered.claimDelivery()
        delivered.observeGeneration(6)
        expect(delivered.snapshot() is TaskState.Delivered, { "delivered state must survive revocation" })

        val preStart = TaskController(0)
        expect(preStart.cancel(TaskCancellation.EXPLICIT), { "pre-start cancel" })
        expect(preStart.start() == TaskStart.CANCELED, { "start after cancel" })
        expect(!preStart.complete(TaskCompletion.VALUE), { "complete without start" })
        expect(preStart.claimDelivery(), { "first cancellation delivery" })
        expect(!preStart.claimDelivery(), { "second cancellation delivery" })
        expect(preStart.start() == TaskStart.ALREADY_SUBMITTED, { "restart after cancel" })

        val firstReason = TaskController(1)
        firstReason.cancel(TaskCancellation.EXPLICIT)
        firstReason.observeGeneration(2)
        expect((firstReason.snapshot() as TaskState.Cancelled).reason == TaskCancellation.EXPLICIT,
                { "the first cancellation reason wins" })
        expect(!firstReason.cancel(TaskCancellation.SESSION_REVOKED), { "second cancellation" })
    }

    check("outcome and OTP diagnostics never print secrets") {
        expect(TaskOutcome.Value("synthetic-secret").toString() == "TaskOutcome.Value(redacted)",
                { TaskOutcome.Value("synthetic-secret").toString() })
        expect(TaskOutcome.Failure<String>(TaskFailure.NULL_RESULT).error == TaskFailure.NULL_RESULT, { "failure error" })
        val otp = ValidatedOtp.create(EntryRecordKind.TOTP, byteArrayOf(1, 2), 30, 6, 0, "issuer", "label",
                EntryRecordAlgorithm.SHA1)
        expect(otp.toString() == "ValidatedOtp(redacted)", { otp.toString() })
        expect(OtpParseResult.Success(otp).toString() == "OtpParseResult.Success(redacted)",
                { OtpParseResult.Success(otp).toString() })
        expect(otp.copySecret().contentEquals(byteArrayOf(1, 2)), { "secret copy" })
        otp.close()
        expectThrows(IllegalStateException::class.java) { otp.copySecret() }
        val verified = AuthenticationOutcome.verified(ByteArray(32), 7)
        expect(verified.toString() == "AuthenticationOutcome.Verified(redacted)", { verified.toString() })
        expect(verified.generation == 7L, { "outcome generation" })
        verified.close()
        expect(AuthenticationOutcome.Rejected(AuthenticationError.DENIED).error == AuthenticationError.DENIED,
                { "rejected outcome" })
    }

    check("secret key wrapper round-trips AES keys through real RSA wrapping") {
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(2048)
        val pair = generator.generateKeyPair()
        val wrapper = SecretKeyWrapper(pair)

        val raw = ByteArray(16) { (it + 1).toByte() }
        val wrapped = wrapper.wrap(SecretKeySpec(raw, "AES"))
        expect(wrapped.size == 256, { "wrapped length ${wrapped.size} is not the RSA modulus size" })
        expect(!wrapped.contentEquals(raw), { "wrapped blob exposes the key" })

        val unwrapped = wrapper.unwrap(wrapped)
        expect(unwrapped.algorithm == "AES", { "unwrapped algorithm ${unwrapped.algorithm}" })
        expect(unwrapped.encoded.contentEquals(raw), { "round trip changed the key bytes" })

        // Proves the transformation is the mirrored RSA/PKCS#1 v1.5 constant, not just any round trip.
        val manual = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        manual.init(Cipher.DECRYPT_MODE, pair.private)
        expect(manual.doFinal(wrapped).contentEquals(raw), { "wrapped bytes are not RSA/PKCS1Padding output" })

        val tampered = wrapped.copyOf()
        tampered[10] = (tampered[10].toInt() xor 0x01).toByte()
        expectThrows(GeneralSecurityException::class.java) { wrapper.unwrap(tampered) }
        expectThrows(GeneralSecurityException::class.java) { SecretKeyWrapper(generator.generateKeyPair()).unwrap(wrapped) }
        expectThrows(GeneralSecurityException::class.java) { wrapper.unwrap(ByteArray(8)) }
        expectThrows(GeneralSecurityException::class.java) { wrapper.unwrap(ByteArray(300)) }

        // A 32-byte key (the largest AES size used by the vault) still round-trips.
        val longKey = ByteArray(32) { (it * 7 + 3).toByte() }
        expect(wrapper.unwrap(wrapper.wrap(SecretKeySpec(longKey, "AES"))).encoded.contentEquals(longKey),
                { "AES-256 round trip changed the key bytes" })
    }


    check("dimension strings convert with the documented units and rounding") {
        val metrics = DisplayMetrics()
        metrics.density = 2.0f
        metrics.scaledDensity = 2.5f
        metrics.xdpi = 320f
        metrics.ydpi = 320f

        expect(DimensionConverter.stringToDimensionPixelSize("12dp", metrics) == 24, { "12dp" })
        expect(DimensionConverter.stringToDimensionPixelSize("12dip", metrics) == 24, { "12dip" })
        expect(DimensionConverter.stringToDimensionPixelSize("12px", metrics) == 12, { "12px" })
        expect(DimensionConverter.stringToDimensionPixelSize("12DP", metrics) == 24, { "12DP" })
        expect(DimensionConverter.stringToDimensionPixelSize(" 12 dp ", metrics) == 24, { "padded input" })
        expect(DimensionConverter.stringToDimensionPixelSize("1.5sp", metrics) == 4, { "1.5sp rounding" })
        expect(DimensionConverter.stringToDimensionPixelSize("2in", metrics) == 640, { "2in" })
        expect(DimensionConverter.stringToDimensionPixelSize("72pt", metrics) == 320, { "72pt" })
        expect(DimensionConverter.stringToDimensionPixelSize("25.4mm", metrics) == 320, { "25.4mm" })
        expect(DimensionConverter.stringToDimensionPixelSize("0dp", metrics) == 0, { "0dp" })
        expect(DimensionConverter.stringToDimension("12dp", metrics) == 24.0f, { "stringToDimension" })

        // Values that round to zero pixels still become one pixel when positive.
        val sparse = DisplayMetrics()
        sparse.density = 0.001f
        expect(DimensionConverter.stringToDimensionPixelSize("12dp", sparse) == 1, { "sub-pixel value" })

        for (invalid in listOf("12", "12zz", "", "dp12", "12.5.5dp", "-12dp", "12 dp x")) {
            expectThrows(NumberFormatException::class.java) {
                DimensionConverter.stringToDimensionPixelSize(invalid, metrics)
            }
        }

        // Lowercasing the unit suffix is a locale-independent operation: Turkish turns "IN" into
        // "ın", which is not a unit at all.
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            expect(DimensionConverter.stringToDimensionPixelSize("2IN", metrics) == 640,
                    { "2IN did not convert under a Turkish default locale" })
            expect(DimensionConverter.stringToDimensionPixelSize("12DIP", metrics) == 24,
                    { "12DIP did not convert under a Turkish default locale" })
            expect(DimensionConverter.stringToDimensionPixelSize("25.4MM", metrics) == 320,
                    { "25.4MM did not convert under a Turkish default locale" })
        } finally {
            Locale.setDefault(previous)
        }

        val lookup = DimensionConverter.dimensionConstantLookup
        expect(lookup.size == 7, { "lookup size ${lookup.size}" })
        expect(lookup["px"] == 0 && lookup["dip"] == 1 && lookup["dp"] == 1 && lookup["sp"] == 2
                && lookup["pt"] == 3 && lookup["in"] == 4 && lookup["mm"] == 5, { "unit mapping changed" })
        expectThrows(UnsupportedOperationException::class.java) {
            @Suppress("UNCHECKED_CAST")
            (lookup as MutableMap<String, Int>)["xx"] = 1
        }
    }


    check("keyboard helpers keep their wiring") {
        // The generic confirm dialog moved to the shared Compose surfaces; `UIHelper` is the
        // keyboard only now, and this pins its request/toggle/hide contract.
        val context = FakeUiContext()
        val view = FakeView()

        UIHelper.showKeyboard(context, view)
        expect(context.imm.shownViews == listOf<View>(view) && context.imm.toggles == 0,
                { "default showKeyboard must request, not toggle" })

        UIHelper.showKeyboard(context, view, true)
        expect(context.imm.toggles == 1, { "forced showKeyboard must toggle" })

        // A null flag was never passed; the Java unboxing would have thrown for one.
        expectThrows(NullPointerException::class.java) { UIHelper.showKeyboard(context, view, null) }

        UIHelper.hideKeyboard(context, view)
        expect(context.imm.hiddenTokens.size == 1, { "hideKeyboard did not hide" })

        // A missing view stays a no-op, exactly like the original null guards.
        UIHelper.showKeyboard(context, null)
        UIHelper.hideKeyboard(context, null)
        expect(context.imm.shownViews.size == 1 && context.imm.hiddenTokens.size == 1 && context.imm.toggles == 1,
                { "a missing view must stay a no-op" })
    }

    check("common credential pair visibility, matching, clear and replay protection") {
        val state = com.fairuniversal.offlineotp.ui.unlock.CredentialPairState { value, _ -> value.length >= 8 }
        expect(!state.valid, { "empty auth credential accepted" })
        state.changePassword("password"); state.changeConfirmation("different")
        expect(state.take() == null, { "mismatch accepted" })
        state.changeConfirmation("password")
        state.toggleVisibility()
        expect(state.revealed && state.valid, { "common visibility/validity failed" })
        expect(state.take() == "password", { "matching secret not handed off" })
        expect(state.password.isEmpty() && state.confirmation.isEmpty() && !state.revealed,
            { "handoff retained field state" })
        state.changePassword("late"); state.changeConfirmation("late"); state.toggleVisibility()
        expect(state.take() == null && state.password.isEmpty() && !state.revealed,
            { "closed credential state accepted late input or replay" })
    }

    check("backup task results keep their factories, defaults and redaction") {
        val success = BackupTaskResult.success(BackupTaskResult.ResultType.BACKUP, "offlineotp-backup.json")
        expect(success.success && success.resultType == BackupTaskResult.ResultType.BACKUP,
                { "success reports the wrong state" })
        expect(success.payload == "offlineotp-backup.json", { "file name payload changed" })
        expect(success.messageId == R.string.backup_toast_export_success, { "success message id changed" })

        val failure = BackupTaskResult.failure(BackupTaskResult.ResultType.RESTORE, 4242)
        expect(!failure.success && failure.payload == null && failure.messageId == 4242,
                { "failure reports the wrong state" })

        // payload can be the whole parsed database; the default toString must not broadcast it.
        expect(!success.toString().contains("offlineotp-backup"), { "payload leaked through toString" })
        expect(BackupTaskResult.ResultType.values().map { it.name } == listOf("NONE", "BACKUP", "RESTORE"),
                { "ResultType constants changed" })
        expect(BackupTaskResult.ResultType.valueOf("NONE") == BackupTaskResult.ResultType.NONE, { "valueOf broke" })
    }

    check("background runner delivers one owned value through the fake main loop") {
        Handler.posted.clear()
        val task = BlockingRunnerTask("fallback")
        val delivered = ArrayList<TaskOutcome<String>>()
        task.setOutcomeCallback { delivered.add(it) }
        task.setOutcomeCallback(null) // rebinding before start must be a no-op, not a delivery leak
        task.setOutcomeCallback { delivered.add(it) }
        task.execute()
        expect(task.started.await(5, TimeUnit.SECONDS), { "background work never started" })
        task.release.countDown()
        awaitQueuedDelivery()
        drainMainThreadDeliveries()
        expect(delivered.size == 1, { "delivered ${delivered.size} outcomes" })
        val value = delivered[0] as? TaskOutcome.Value<*> ?: throw AssertionError("not a value: ${delivered[0]}")
        expect(value.value == "late-value", { "wrong payload ${value.value}" })
        expect(task.getState() is TaskState.Delivered, { "state ${task.getState()}" })

        // A binding after the delivery was consumed is ignored instead of replaying it.
        val late = ArrayList<TaskOutcome<String>>()
        task.setOutcomeCallback { late.add(it) }
        drainMainThreadDeliveries()
        expect(late.isEmpty(), { "a consumed delivery was replayed" })
        expectThrows(IllegalStateException::class.java) { task.execute() }
    }

    check("null and thrown results become typed failures and legacy clients get the fallback") {
        Handler.posted.clear()
        val nullTask = NullRunnerTask("fallback")
        val outcomes = ArrayList<TaskOutcome<String?>>()
        nullTask.setOutcomeCallback { outcomes.add(it) }
        nullTask.execute()
        awaitQueuedDelivery()
        drainMainThreadDeliveries()
        expect(outcomes.size == 1 && outcomes[0] is TaskOutcome.Failure, { "a null result was not a typed failure" })
        expect((outcomes[0] as TaskOutcome.Failure<*>).error == TaskFailure.NULL_RESULT, { "wrong failure code" })

        val legacyNull = NullRunnerTask("fallback")
        var legacyResult: String? = "unset"
        legacyNull.setCallback { legacyResult = it }
        legacyNull.execute()
        awaitQueuedDelivery()
        drainMainThreadDeliveries()
        expect(legacyResult == "fallback", { "legacy callback received $legacyResult" })

        val failing = FailingRunnerTask("legacy-fallback", IllegalStateException("synthetic-provider-failure"))
        val typed = ArrayList<TaskOutcome<String>>()
        failing.setOutcomeCallback { typed.add(it) }
        failing.execute()
        awaitQueuedDelivery()
        drainMainThreadDeliveries()
        expect(typed.size == 1 && typed[0] is TaskOutcome.Failure, { "a thrown result was not a typed failure" })
        expect((typed[0] as TaskOutcome.Failure<*>).error == TaskFailure.UNEXPECTED_EXCEPTION,
                { "wrong failure kind ${typed[0]}" })
        expect(failing.getState() is TaskState.Delivered, { "failure was not delivered" })
    }

    check("cancellation is one-shot, cleans up once and disposes the fallback") {
        val task = BlockingRunnerTask("fallback")
        val delivered = ArrayList<TaskOutcome<String>>()
        task.setOutcomeCallback { delivered.add(it) }
        task.cancel()
        expect(task.cleanupRuns.get() == 1, { "cancel() did not run owned-input cleanup" })
        task.release.countDown() // the worker never started; this is harmless
        drainMainThreadDeliveries()
        expect(delivered.size == 1 && delivered[0] is TaskOutcome.Cancelled, { "cancel did not deliver cancellation" })
        expect((delivered[0] as TaskOutcome.Cancelled<*>).reason == TaskCancellation.EXPLICIT, { "wrong reason" })

        // A cancelled task can still be started once: the CANCELED path disposes the fallback,
        // keeps the cleanup idempotent and does not deliver again (the callback was consumed).
        task.execute()
        expect(task.cleanupRuns.get() == 1, { "cleanup must stay idempotent" })
        expect(task.discarded.get() == 1, { "the cancelled start did not dispose the fallback" })
        drainMainThreadDeliveries()
        expect(delivered.size == 1, { "a cancelled start delivered again" })
        expectThrows(IllegalStateException::class.java) { task.execute() }
    }

    check("explicit cancellation disposes the late result and delivers cancellation") {
        val task = BlockingRunnerTask("fallback")
        val delivered = ArrayList<TaskOutcome<String>>()
        task.setOutcomeCallback { delivered.add(it) }
        task.execute()
        expect(task.started.await(5, TimeUnit.SECONDS), { "work never started" })
        task.cancel()
        task.release.countDown()
        expect(task.discardedOnce.await(5, TimeUnit.SECONDS), { "the late value was never disposed" })
        drainMainThreadDeliveries()
        expect(delivered.size == 1 && delivered[0] is TaskOutcome.Cancelled,
                { "a cancelled task delivered a value instead: $delivered" })
        expect((delivered[0] as TaskOutcome.Cancelled<*>).reason == TaskCancellation.EXPLICIT,
                { "wrong cancellation reason" })
        expect(task.discarded.get() == 1, { "unexpected disposal count ${task.discarded.get()}" })
    }

    check("legacy task callbacks deliver values and suppress cancellation") {
        Handler.posted.clear()
        val completed = BlockingRunnerTask("fallback")
        var result: String? = null
        completed.setCallback { result = it }
        completed.execute()
        expect(completed.started.await(5, TimeUnit.SECONDS), { "legacy task never started" })
        completed.release.countDown()
        awaitQueuedDelivery()
        drainMainThreadDeliveries()
        expect(result == "late-value", { "legacy callback received $result" })

        val cancelled = BlockingRunnerTask("fallback")
        val calls = AtomicInteger(0)
        cancelled.setCallback { calls.incrementAndGet() }
        cancelled.execute()
        expect(cancelled.started.await(5, TimeUnit.SECONDS), { "legacy task never started" })
        cancelled.cancel()
        cancelled.release.countDown()
        expect(cancelled.discardedOnce.await(5, TimeUnit.SECONDS), { "late legacy value was not disposed" })
        drainMainThreadDeliveries()
        expect(calls.get() == 0, { "a cancelled task delivered a legacy result" })
        expect(cancelled.discarded.get() == 1, { "legacy late result disposal count changed" })
    }

    check("session revocation cancels in-flight work and disposes its result") {
        val task = BlockingRunnerTask("fallback")
        val delivered = ArrayList<TaskOutcome<String>>()
        task.setOutcomeCallback { delivered.add(it) }
        task.execute()
        expect(task.started.await(5, TimeUnit.SECONDS), { "work never started" })
        VaultSession.lock() // advances the generation; the captured one is stale now
        task.release.countDown()
        expect(task.discardedOnce.await(5, TimeUnit.SECONDS), { "the produced value was never disposed" })
        drainMainThreadDeliveries()
        expect(delivered.size == 1 && delivered[0] is TaskOutcome.Cancelled, { "revocation did not deliver cancellation" })
        expect((delivered[0] as TaskOutcome.Cancelled<*>).reason == TaskCancellation.SESSION_REVOKED, { "wrong reason" })
        expect(task.cleanupRuns.get() == 1, { "revocation cleanup ran ${task.cleanupRuns.get()} times" })
    }

    check("a task captured before revocation is cancelled before its work begins") {
        val task = BlockingRunnerTask("fallback")
        VaultSession.lock() // stale generation before start
        val delivered = ArrayList<TaskOutcome<String>>()
        task.setOutcomeCallback { delivered.add(it) }
        task.execute()
        drainMainThreadDeliveries()
        expect(task.cleanupRuns.get() == 1, { "cancelled start did not run cleanup" })
        expect(delivered.size == 1 && delivered[0] is TaskOutcome.Cancelled, { "stale start was not cancelled" })
        expect((delivered[0] as TaskOutcome.Cancelled<*>).reason == TaskCancellation.SESSION_REVOKED, { "wrong reason" })
        expect(task.discarded.get() == 1, { "the fallback was not disposed on the cancelled start" })
    }



    check("throwing task cleanup hooks cannot strand cancellation delivery or replay cleanup") {
        var cleaned = 0; var discarded = 0; var executions = 0
        val task = object : UiBasedBackgroundTask<String>("failed") {
            override fun doInBackground(): String { executions++; return "unexpected" }
            override fun onCancellation() { cleaned++; throw IllegalStateException("redacted") }
            override fun discardResult(result: String) { discarded++; throw IllegalStateException("redacted") }
        }
        task.cancel()
        val outcomes = mutableListOf<TaskOutcome<String>>()
        task.setOutcomeCallback { outcomes.add(it) }
        task.execute()
        drainMainThreadDeliveries()
        expect(cleaned == 1 && discarded == 1 && executions == 0,
            { "cleanup failure retried a partial hook or started revoked work" })
        expect(outcomes.size == 1 && outcomes.single() is TaskOutcome.Cancelled,
            { "cleanup failure lost cancellation delivery" })
        task.cancel(); task.setOutcomeCallback { outcomes.add(it) }
        drainMainThreadDeliveries()
        expect(cleaned == 1 && outcomes.size == 1, { "consumed cancellation replayed hooks or delivery" })
        task.disposeOutcome(TaskOutcome.Value("orphan"))
        expect(discarded == 2, { "orphan disposal did not call the resource hook" })
    }

    check("the background runner keeps its Java-visible API shapes") {
        val runner = UiBasedBackgroundTask::class.java
        expect(!Modifier.isFinal(runner.modifiers), { "the runner must stay extendable by task subclasses" })
        val constructors = runner.declaredConstructors.filter { !it.isSynthetic }
        expect(constructors.size == 1 &&
                constructors[0].parameterTypes.contentEquals(arrayOf<Class<*>>(Object::class.java)),
                { "the runner constructor changed: ${constructors.map { it.toGenericString() }}" })
        expectMethod(runner, "void setCallback(UiCallback)")
        expectMethod(runner, "void setOutcomeCallback(OutcomeCallback)")
        expectMethod(runner, "TaskState getState()")
        expectMethod(runner, "boolean isCanceled()")
        // The Java method was overridable and EncryptedBackupTask overrides it; a final isCanceled
        // would not even compile against the (Java or Kotlin) subclass.
        expect(!Modifier.isFinal(runner.declaredMethods.first { it.name == "isCanceled" }.modifiers),
                { "isCanceled() must stay overridable for broadcast-mode tasks" })
        expectMethod(runner, "void cancel()")
        expectMethod(runner, "void execute()")
        expectMethod(runner, "void disposeOutcome(TaskOutcome)")

        val background = runner.declaredMethods.first { it.name == "doInBackground" }
        expect(Modifier.isProtected(background.modifiers) && Modifier.isAbstract(background.modifiers),
                { "doInBackground must stay protected and abstract" })
        expect(background.exceptionTypes.contains(Exception::class.java), { "doInBackground lost its throws clause" })
        for (overridable in listOf("onCancellation", "discardResult")) {
            val method = runner.declaredMethods.first { it.name == overridable }
            expect(Modifier.isProtected(method.modifiers) && !Modifier.isFinal(method.modifiers) &&
                    !Modifier.isStatic(method.modifiers),
                    { "$overridable must stay protected and overridable" })
        }
        for (helper in listOf("wasCanceled", "taskGeneration")) {
            val method = runner.declaredMethods.first { it.name == helper }
            expect(Modifier.isProtected(method.modifiers) && Modifier.isFinal(method.modifiers),
                    { "$helper must stay protected final" })
        }

        val nested = runner.declaredClasses.filter { it.isInterface }.map { it.simpleName }.sorted()
        expect(nested == listOf("OutcomeCallback", "UiCallback"), { "nested interfaces changed: $nested" })
        val outcomeCallback = runner.declaredClasses.first { it.simpleName == "OutcomeCallback" }
        expect(outcomeCallback.declaredMethods.single { !it.isSynthetic && Modifier.isAbstract(it.modifiers) }.name == "onOutcome",
                { "OutcomeCallback abstract method changed" })

        val uiCallback = runner.declaredClasses.first { it.simpleName == "UiCallback" }
        expect(uiCallback.declaredMethods.single { !it.isSynthetic && Modifier.isAbstract(it.modifiers) }.name == "onResult",
                { "UiCallback abstract method changed" })

        // The runner reads the live session through the real VaultSession facade.
        expectField(VaultSession::class.java, "MutationLock", Any::class.java, true)
        expectMethod(VaultSession::class.java, "static long generation()")
        expectMethod(VaultSession::class.java, "static void addChangeListener(Runnable)")
        expectMethod(VaultSession::class.java, "static void removeChangeListener(Runnable)")
    }

    check("converted task subclasses keep their Java-visible API shapes") {
        /*
         * Reflection can only see signatures whose referenced types are on this classpath. Members
         * mentioning a type outside the compiled set (a platform class without a stub) are covered by
         * the Python source guards instead; the converted Kotlin sources, Constants included, are
         * all compiled and on the classpath. Generic erasure is why EncryptedBackupTask's constructors are
         * still checkable: ArrayList<Entry> erases to ArrayList.
         */
        val runner = UiBasedBackgroundTask::class.java
        // ChangeEncryptionTask implements EncryptionHelper.EncryptionChangeCallback, a platform-free
        // interface that is compiled here; the Python source guards pin the rest of its shape.
        for (task in listOf(AuthenticationTask::class.java, GenericBackupTask::class.java,
                GenericRestoreTask::class.java,
                EncryptedBackupTask::class.java, EncryptedRestoreTask::class.java,
                ChangeCredentialsTask::class.java, FinishIntroTask::class.java)) {
            expect(Modifier.isPublic(task.modifiers), { "${task.simpleName} is not public" })
            expect(!Modifier.isFinal(task.modifiers),
                    { "${task.simpleName} must stay extendable like the Java class" })
            expect(runner.isAssignableFrom(task), { "${task.simpleName} no longer extends the runner" })
        }
        expect(Modifier.isAbstract(GenericBackupTask::class.java.modifiers), { "GenericBackupTask must stay abstract" })
        expect(Modifier.isAbstract(GenericRestoreTask::class.java.modifiers), { "GenericRestoreTask must stay abstract" })

        fun constructorParameters(type: Class<*>, parameterCount: Int): List<Class<*>> {
            val constructor = type.declaredConstructors.single { !it.isSynthetic && it.parameterCount == parameterCount }
            return constructor.parameterTypes.toList()
        }

        // The backup bases keep the (Context, Uri) constructor the concrete tasks delegate to.
        for (base in listOf(GenericBackupTask::class.java, GenericRestoreTask::class.java)) {
            expect(constructorParameters(base, 2) == listOf(Context::class.java, Uri::class.java),
                    { "${base.simpleName} constructor changed" })
        }

        // EncryptedBackupTask: both Java constructors survive (erasure drops the Entry element type).
        expect(constructorParameters(EncryptedBackupTask::class.java, 4) ==
                listOf(Context::class.java, java.util.ArrayList::class.java, String::class.java, Uri::class.java),
                { "EncryptedBackupTask(Context,ArrayList,String,Uri) changed" })
        expect(constructorParameters(EncryptedBackupTask::class.java, 6) ==
                listOf(Context::class.java, java.util.ArrayList::class.java, String::class.java, Uri::class.java,
                        EncryptedBackupTask.Mode::class.java, java.util.function.BooleanSupplier::class.java),
                { "EncryptedBackupTask(Context,ArrayList,String,Uri,Mode,BooleanSupplier) changed" })
        expect(EncryptedBackupTask.Mode::class.java.isEnum, { "Mode is not an enum" })
        expect(EncryptedBackupTask.Mode.values().map { it.name } == listOf("USER", "AUTO_EDIT", "BROADCAST"),
                { "Mode constants changed" })

        // Tasks whose signatures reference only compiled types keep their full member shapes.
        expect(constructorParameters(AuthenticationTask::class.java, 4) ==
                listOf(Context::class.java, BOOLEAN_TYPE, String::class.java, String::class.java),
                { "AuthenticationTask(Context,boolean,String,String) changed" })
        expect(constructorParameters(EncryptedRestoreTask::class.java, 3) ==
                listOf(Context::class.java, Uri::class.java, String::class.java),
                { "EncryptedRestoreTask(Context,Uri,String) changed" })
        fun expectProtected(type: Class<*>, name: String, returnType: Class<*>) {
            // Generic overrides also produce public volatile bridge methods; assert the real one.
            val method = type.declaredMethods.first { it.name == name && !it.isBridge && !it.isSynthetic }
            expect(Modifier.isProtected(method.modifiers) && !Modifier.isStatic(method.modifiers),
                    { "${type.simpleName}.$name must stay a protected instance method" })
            expect(method.returnType == returnType, { "${type.simpleName}.$name return type changed" })
            expect(!Modifier.isFinal(method.modifiers), { "${type.simpleName}.$name must stay overridable" })
        }
        expectProtected(AuthenticationTask::class.java, "doInBackground", AuthenticationOutcome::class.java)
        expectProtected(AuthenticationTask::class.java, "discardResult", Void.TYPE)
        expectProtected(EncryptedRestoreTask::class.java, "doInBackground", BackupTaskResult::class.java)

        // The intro result keeps both Java constructors and its public final fields.
        val introResult = FinishIntroTask.Result::class.java
        expect(constructorParameters(introResult, 2) == listOf(BOOLEAN_TYPE, ByteArray::class.java),
                { "FinishIntroTask.Result(boolean,byte[]) changed" })
        expect(constructorParameters(introResult, 3) ==
                listOf(BOOLEAN_TYPE, ByteArray::class.java, LONG_TYPE),
                { "FinishIntroTask.Result(boolean,byte[],long) changed" })
        for ((name, fieldType) in listOf("saveSuccessful" to BOOLEAN_TYPE,
                "encryptionKey" to ByteArray::class.java, "generation" to LONG_TYPE)) {
            val found = introResult.declaredFields.first { it.name == name }
            expect(Modifier.isPublic(found.modifiers) && Modifier.isFinal(found.modifiers),
                    { "FinishIntroTask.Result.$name must stay a public final field" })
            expect(found.type == fieldType, { "FinishIntroTask.Result.$name type changed" })
        }
    }

    check("credential derivation matches an independent PBKDF2 and the RFC 6070 vector") {
        // RFC 6070, PBKDF2-HMAC-SHA1, P = "passwordPASSWORDpassword",
        // S = "saltSALTsaltSALTsaltSALTsaltSALTsalt", c = 4096, dkLen = 200 bits.
        // The factory derives 256 bits, so the vector is the 25-byte prefix of its output.
        val password = "passwordPASSWORDpassword"
        val salt = ascii("saltSALTsaltSALTsaltSALTsaltSALTsalt")
        val derived = EncryptionHelper.generatePBKDF2Credentials(password, salt, 4096)
        val combined = derived.key + derived.password
        expect(hex(combined.copyOfRange(0, 25)) == "3d2eec4fe41c849b80c8d83662c0e44a8b291a964cf2f07038",
                { "RFC 6070 prefix mismatch: ${hex(combined)}" })

        val own = ownPbkdf2(password, salt, 4096, 32)
        expect(hex(combined) == hex(own), { "the independent PBKDF2 derivation differs" })
        expect(derived.password.size == 16 && derived.key.size == 16, { "the halves must stay 16 bytes" })
        expect(hex(derived.key) == hex(own.copyOfRange(0, 16)), { "the key must be the lower half" })
        expect(hex(derived.password) == hex(own.copyOfRange(16, 32)), { "the password must be the upper half" })

        // Fresh arrays per call: wiping one result must not corrupt the next.
        val again = EncryptionHelper.generatePBKDF2Credentials(password, salt, 4096)
        expect(again.key !== derived.key && again.password !== derived.password, { "results share arrays" })
        Arrays.fill(derived.key, 0.toByte())
        Arrays.fill(derived.password, 0.toByte())
        expect(hex(again.key + again.password) == hex(own), { "wiping one result changed another" })

        // The backup key is the same PBKDF2 output without the split.
        val backupKey = EncryptionHelper.generateSymmetricKeyPBKDF2(password, 4096, salt)
        expect(backupKey.algorithm == "AES", { "backup key algorithm ${backupKey.algorithm}" })
        expect(backupKey.encoded.contentEquals(own), { "backup key derivation differs from PBKDF2" })
    }

    check("credential derivation rejects the Java-invalid parameters before the provider") {
        val salt = ByteArray(8) { 1 }
        val tooLong = "x".repeat(InputPolicy.MAX_TEXT_CHARS + 1)
        for ((label, invalid) in listOf<Pair<String, () -> Unit>>(
                "null password" to { EncryptionHelper.generatePBKDF2Credentials(null, salt, 1000) },
                "null salt" to { EncryptionHelper.generatePBKDF2Credentials("password", null, 1000) },
                "short salt" to { EncryptionHelper.generatePBKDF2Credentials("password", ByteArray(7) { 1 }, 1000) },
                "zero iterations" to { EncryptionHelper.generatePBKDF2Credentials("password", salt, 0) },
                "too many iterations" to { EncryptionHelper.generatePBKDF2Credentials("password", salt, 20_000_001) },
                "over-long password" to { EncryptionHelper.generatePBKDF2Credentials(tooLong, salt, 1000) },
                "backup: null password" to { EncryptionHelper.generateSymmetricKeyPBKDF2(null, 1000, salt) },
                "backup: null salt" to { EncryptionHelper.generateSymmetricKeyPBKDF2("password", 1000, null) },
                "backup: short salt" to { EncryptionHelper.generateSymmetricKeyPBKDF2("password", 1000, ByteArray(7)) },
                "backup: zero iterations" to { EncryptionHelper.generateSymmetricKeyPBKDF2("password", 0, salt) })) {
            expectThrows(IllegalArgumentException::class.java, invalid)
        }
        // The boundaries themselves stay accepted: an 8-byte salt, MAX_TEXT_CHARS password, one iteration.
        expect(EncryptionHelper.generatePBKDF2Credentials("y".repeat(InputPolicy.MAX_TEXT_CHARS), salt, 1).key.size == 16,
                { "the maximum accepted password was rejected" })
        expect(EncryptionHelper.generateSymmetricKeyPBKDF2("password", 1, salt).algorithm == "AES",
                { "the minimum accepted backup parameters were rejected" })
    }

    check("raw byte key wrapping is unchanged") {
        expect(EncryptionHelper.generateSymmetricKey(ByteArray(16) { 7 }).encoded.contentEquals(ByteArray(16) { 7 }),
                { "generateSymmetricKey must wrap the given bytes" })
    }

    check("the framed AES/GCM reader rejects null and every short frame before provider work") {
        // AES-GCM itself now runs in the host suite through GCMParameterSpec (including the NIST
        // vector and encrypted-backup round trip above). This check pins the separate framing
        // guard: null and every frame shorter than nonce + 128-bit tag fail before provider work.
        val key = SecretKeySpec(ByteArray(16) { 3 }, "AES")
        expectThrows(IllegalArgumentException::class.java) { EncryptionHelper.decrypt(key, null) }
        for (length in 0 until ENCRYPTION_IV_BYTES + 16) {
            expectThrows(IllegalArgumentException::class.java) { EncryptionHelper.decrypt(key, ByteArray(length)) }
        }
        // A frame that is long enough reaches the provider instead, so it is not this guard's job.
        expect(ENCRYPTION_IV_BYTES + 16 == 28, { "the frame guard bound changed" })
    }

    check("asymmetric helpers encrypt and decrypt with a real RSA key pair") {
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(2048)
        val pair = generator.generateKeyPair()
        val plain = ascii("synthetic-backup-password")
        val cipherText = EncryptionHelper.encrypt(pair.public, plain)
        expect(cipherText.size == 256, { "PKCS#1 v1.5 ciphertext length ${cipherText.size}" })
        expect(!cipherText.contentEquals(plain), { "RSA ciphertext exposes the plaintext" })
        expect(EncryptionHelper.decrypt(pair.private, cipherText).contentEquals(plain), { "RSA round trip changed the secret" })
        expectThrows(GeneralSecurityException::class.java) { EncryptionHelper.decrypt(generator.generateKeyPair().private, cipherText) }
        expectThrows(GeneralSecurityException::class.java) { EncryptionHelper.decrypt(pair.private, ByteArray(8)) }
    }

    check("random helpers keep their lengths and the documented iteration bounds") {
        expect(EncryptionHelper.generateRandom(0).isEmpty(), { "zero-length random returned bytes" })
        expect(EncryptionHelper.generateRandom(ENCRYPTION_IV_BYTES).size == ENCRYPTION_IV_BYTES, { "nonce length" })
        expect(EncryptionHelper.generateRandom(64).size == 64, { "random length" })
        val first = EncryptionHelper.generateRandom(32)
        val second = EncryptionHelper.generateRandom(32)
        expect(!first.contentEquals(second), { "two 32-byte draws were identical" })

        // Constants.PBKDF2_MIN/MAX_BACKUP_ITERATIONS and PBKDF2_MIN_AUTH_ITERATIONS are
        // package-private Java constants; the Python guard pins these literals against them.
        val seen = HashSet<Int>()
        repeat(300) {
            val iterations = EncryptionHelper.generateRandomIterations()
            expect(iterations in BACKUP_ITERATIONS_MIN..BACKUP_ITERATIONS_MAX, { "backup iterations out of range: $iterations" })
            seen.add(iterations)
        }
        expect(seen.size > 1, { "generateRandomIterations returned a constant" })

        val benchmarked = EncryptionHelper.benchmarkIterations("synthetic-password", ByteArray(16) { 5 })
        expect(benchmarked in AUTH_ITERATIONS_MIN..2000000, { "benchmarked iterations out of range: $benchmarked" })
    }

    check("converted crypto and keystore helpers keep their Java-visible API shapes") {
        // EncryptionHelper's static surface, throws clauses and callback interface are pinned by the
        // Python source guard, because the signatures that name the platform's crypto types and the
        // nested callback are not all reflected here. Everything that can be reflected is asserted
        // below.
        val helper = EncryptionHelper::class.java
        expect(Modifier.isFinal(helper.modifiers), { "EncryptionHelper must be the final object class" })
        expect(Modifier.isPrivate(helper.declaredConstructors.single().modifiers), { "the object constructor must stay private" })

        val credentials = EncryptionHelper.PBKDF2Credentials::class.java
        expect(!Modifier.isFinal(credentials.modifiers), { "PBKDF2Credentials must stay extendable like the Java class" })
        expect(Modifier.isPublic(credentials.declaredConstructors.single().modifiers),
                { "PBKDF2Credentials must keep its public no-arg constructor" })
        for (name in listOf("password", "key")) {
            val found = field(credentials, name) ?: throw AssertionError("PBKDF2Credentials.$name is missing")
            expect(found.type == ByteArray::class.java, { "PBKDF2Credentials.$name type ${found.type}" })
            expect(Modifier.isPublic(found.modifiers) && !Modifier.isStatic(found.modifiers) && !Modifier.isFinal(found.modifiers),
                    { "PBKDF2Credentials.$name must stay a public mutable instance field" })
        }

        expect(EncryptionHelper.EncryptionChangeResult::class.java.isEnum, { "EncryptionChangeResult must stay an enum" })
        expect(EncryptionHelper.EncryptionChangeResult.values().map { it.name } ==
                listOf("SUCCESS", "CHANGE_FAILURE", "BACKUP_FAILURE", "MISSING_NEW_KEY", "DECRYPTION_FAILED", "TASK_CREATION_FAILED"),
                { "EncryptionChangeResult constants changed" })

        // KeyStoreHelper's signatures only mention types that load here, so its whole surface is
        // reflectable: five static members with their unchanged parameter and throws clauses.
        val keyStore = KeyStoreHelper::class.java
        expect(Modifier.isFinal(keyStore.modifiers), { "KeyStoreHelper must be the final object class" })
        expect(Modifier.isPrivate(keyStore.declaredConstructors.single().modifiers), { "the object constructor must stay private" })
        expect(publicMethods(keyStore).containsAll(listOf(
                "static void wipeKeys(Context)",
                "static KeyPair loadAsymmetricKeyPair(Context,String)",
                "static KeyPair loadOrGenerateAsymmetricKeyPair(Context,String)",
                "static SecretKey loadEncryptionKeyFromKeyStore(Context,boolean)",
                "static SecretKey createEncryptionKey(Context)")),
                { "KeyStoreHelper's static surface changed: ${publicMethods(keyStore)}" })
        expectThrowsClause(keyStore, "loadAsymmetricKeyPair", listOf(Context::class.java, String::class.java),
                GeneralSecurityException::class.java, IOException::class.java)
        expectThrowsClause(keyStore, "loadOrGenerateAsymmetricKeyPair", listOf(Context::class.java, String::class.java),
                GeneralSecurityException::class.java, IOException::class.java)
        for ((name, parameters) in listOf("wipeKeys" to listOf(Context::class.java),
                "loadEncryptionKeyFromKeyStore" to listOf(Context::class.java, BOOLEAN_TYPE),
                "createEncryptionKey" to listOf(Context::class.java))) {
            val method = staticMethod(keyStore, name, parameters)
            expect(method.exceptionTypes.isEmpty(), { "KeyStoreHelper.$name gained checked exceptions" })
        }
    }


    check("the compiled settings class keeps the Java-visible surface of Settings.java") {
        // `Class.getDeclaredMethods()` resolves every declared signature eagerly, so the compiled class
        // file is read directly: it carries the same names, descriptors and access flags, without
        // resolving a single referenced type — the surface every Java caller compiles against.
        val compiled = compiledClass(Settings::class.java)

        expect(Modifier.isPublic(compiled.flags), { "Settings must stay public" })
        expect(!Modifier.isFinal(compiled.flags) && !Modifier.isAbstract(compiled.flags),
                { "Settings must stay an open, instantiable class (androidTest subclasses it)" })
        expect(compiled.superName == "java/lang/Object", { "Settings gained a superclass: ${compiled.superName}" })

        // The public surface, verbatim and complete, reviewed member by member against the Java file.
        // Adding or dropping one is a deliberate change to the Java-visible contract.
        val expectedPublic = listOf(
            "<init>(Landroid/content/Context;)V",
            "clear(Z)V",
            "commitVaultSettings(Ljava/lang/String;Lcom/fairuniversal/offlineotp/Utilities/Constants\$EncryptionType;Lcom/fairuniversal/offlineotp/Utilities/Constants\$AuthMethod;Lcom/fairuniversal/offlineotp/Utilities/Settings\$PreparedCredentials;Z)Z",
            "deriveVaultCredentials(Ljava/lang/String;)Lcom/fairuniversal/offlineotp/Utilities/EncryptionHelper\$PBKDF2Credentials;",
            "disableAutomaticBackups()V",
            "preferenceStore()Landroid/content/SharedPreferences;",
            "getAndroidBackupServiceEnabled()Z",
            "getComposeAppearance()Lcom/fairuniversal/offlineotp/ui/theme/ForestAppearance;",
            "selectComposeAppearance()V",
            "getAuthCredentials()Ljava/lang/String;",
            "getAuthInactivity()Z",
            "getAuthInactivityDelay()I",
            "getAuthKdf()Ljava/lang/String;",
            "getAuthMemoryKiB()I",
            "getAuthMethod()Lcom/fairuniversal/offlineotp/Utilities/Constants\$AuthMethod;",
            "getAuthParallelism()I",
            "getAutoBackupEncryptedFullEnabled()Z",
            "getAutoBackupEncryptedPasswordsEnabled()Z",
            "getAutoUnlockAfterAutofill()Z",
            "getBackupAsk()Z",
            "getBackupBroadcasts()Ljava/util/Set;",
            "getBackupLocation()Landroid/net/Uri;",
            "getBackupPassword()Ljava/lang/String;",
            "getBackupPasswordEnc()Ljava/lang/String;",
            "getBlockAccessibility()Z",
            "getBlockAutofill()Z",
            "getBoolean(IZ)Z",
            "getCardLayout()Lcom/fairuniversal/offlineotp/Utilities/Constants\$CardLayouts;",
            "getDefaultBackupType()Lcom/fairuniversal/offlineotp/Utilities/Constants\$BackupType;",
            "getEncryption()Lcom/fairuniversal/offlineotp/Utilities/Constants\$EncryptionType;",
            "getFirstTimeWarningShown()Z",
            "getHideInAppSwitcher()Z",
            "getIsAppendingDateTimeToBackups()Z",
            "getIterations()I",
            "getLabelDisplay()Lcom/fairuniversal/offlineotp/Utilities/Constants\$LabelDisplay;",
            "getLabelSize()I",
            "getLocale()Ljava/util/Locale;",
            "getOldCredentials(Lcom/fairuniversal/offlineotp/Utilities/Constants\$AuthMethod;)Ljava/lang/String;",
            "getAutoBackupKeepCount()I",
            "getPanicResponse()Ljava/util/Set;",
            "getRelockOnBackground()Z",
            "getRelockOnScreenOff()Z",
            "getSalt()[B",
            "getScreenshotsEnabled()Z",
            "getSearchValues()Ljava/util/List;",
            "getShowPrevToken()Z",
            "getSpecialFeatures()Z",
            "getTapDouble()Lcom/fairuniversal/offlineotp/Utilities/Constants\$TapMode;",
            "getTapSingle()Lcom/fairuniversal/offlineotp/Utilities/Constants\$TapMode;",
            "getTapToReveal()Z",
            "getTapToRevealTimeout()I",
            "getTheme()I",
            "getThumbnailSize()I",
            "getThumbnailVisible()Z",
            "getTokenSplitGroupSize()I",
            "isBackupLocationSet()Z",
            "isEncryptedBackupBroadcastEnabled()Z",
            "isFocusSearchOnStartEnabled()Z",
            "isHideGlobalTimeoutEnabled()Z",
            "isHideIssuerEnabled()Z",
            "isHighlightTokenOptionEnabled()Z",
            "isMinimizeAppOnCopyEnabled()Z",
            "isShowIndividualTimeoutsEnabled()Z",
            "prepareAuthCredentials(Ljava/lang/String;)Lcom/fairuniversal/offlineotp/Utilities/Settings\$PreparedCredentials;",
            "registerPreferenceChangeListener(Landroid/content/SharedPreferences\$OnSharedPreferenceChangeListener;)V",
            "removeAuthPasswordHash()V",
            "setAndroidBackupServiceEnabled(Z)V",
            "setAuthCredentials(Ljava/lang/String;)[B",
            "setAuthCredentials(Ljava/lang/String;Ljava/util/function/BooleanSupplier;)[B",
            "setAuthMethod(Lcom/fairuniversal/offlineotp/Utilities/Constants\$AuthMethod;)V",
            "setBackupLocation(Landroid/net/Uri;)V",
            "setBackupPassword(Ljava/lang/String;)Z",
            "setBoolean(IZ)V",
            "setDefaultBackupType(Lcom/fairuniversal/offlineotp/Utilities/Constants\$BackupType;)V",
            "setEncryption(Ljava/lang/String;)V",
            "setEncryption(Lcom/fairuniversal/offlineotp/Utilities/Constants\$EncryptionType;)V",
            "setFirstTimeWarningShown(Z)V",
            "setIterations(I)V",
            "setLocale(Ljava/lang/String;)V",
            "setSalt([B)V",
            "setSpecialFeatures(Z)V",
            "tryAcquireBroadcastBackupSlot()Z",
            "unregisterPreferenceChangeListener(Landroid/content/SharedPreferences\$OnSharedPreferenceChangeListener;)V",
        )
        val publicSurface = compiled.publicMembers.map { it.signature }
        expect(publicSurface.toSet() == expectedPublic.toSet() && publicSurface.size == expectedPublic.size, {
            "the public surface changed: missing ${expectedPublic.filterNot { it in publicSurface }}, " +
                    "unexpected ${publicSurface.filterNot { it in expectedPublic }}"
        })

        // Everything else stayed private, exactly as in the Java class: an accessor that had widened to
        // public or protected shows up in the list above, one that lost a modifier shows up here.
        val expectedPrivate = listOf(
            "getAutoBackupEncryptedSetting()Lcom/fairuniversal/offlineotp/Utilities/Constants\$AutoBackup;",
            "getInt(II)I",
            "getIntValue(II)I",
            "getLong(IJ)J",
            "getResInt(I)I",
            "getResString(I)Ljava/lang/String;",
            "getString(II)Ljava/lang/String;",
            "getString(ILjava/lang/String;)Ljava/lang/String;",
            "getStringSet(ILjava/util/Set;)Ljava/util/Set;",
            "migrateDeprecatedSettings()V",
            "remove(I)V",
            "setInt(II)V",
            "setString(ILjava/lang/String;)V",
            "setStringSet(ILjava/util/Set;)V",
        )
        val privateSurface = compiled.privateMembers.map { it.signature }
        expect(privateSurface.toSet() == expectedPrivate.toSet() && privateSurface.size == expectedPrivate.size,
                { "the private members changed: ${privateSurface.sorted()}" })
        val widened = compiled.methods.filter { !it.isPublic && !it.isPrivate && !it.isSynthetic && it.name != "<clinit>" }
        expect(widened.isEmpty(), { "a member became protected or package-private: ${widened.map { it.signature }}" })
        expect(compiled.methods.none { it.isSynthetic && !it.isPrivate },
                { "a synthetic member leaked into the Java-visible surface" })

        // Java reaches every member through an instance and subclasses may override them, so nothing
        // may become static or final.
        expect(compiled.publicMembers.all { !it.isStatic && !it.isFinal },
                { "static or final public members: " +
                        compiled.publicMembers.filter { it.isStatic || it.isFinal }.map { it.signature } })

        // Two private collaborators, the two language lists and the single companion placeholder
        // Kotlin adds; nothing else may become a field.
        expect(compiled.fields.map { it.signature }.toSet() == setOf(
                "Companion Lcom/fairuniversal/offlineotp/Utilities/Settings\$Companion;",
                "context Landroid/content/Context;",
                "settings Landroid/content/SharedPreferences;",
                "LEGACY_AUTH_PIN_KEY Ljava/lang/String;",
                "LEGACY_AUTH_PIN_HASH_KEY Ljava/lang/String;",
                "LEGACY_PIN_KEYS Ljava/util/List;",
                "newLangs Ljava/util/List;",
                "oldLangs Ljava/util/List;"),
                { "the fields changed: ${compiled.fields.map { it.signature }}" })
        val companion = compiled.fields.single { it.name == "Companion" }
        expect(companion.isPublic && companion.isStatic && companion.isFinal,
                { "the companion holder must stay public static final" })
        for (fieldName in listOf("context", "settings")) {
            val field = compiled.fields.single { it.name == fieldName }
            expect(field.isPrivate && field.isFinal && !field.isStatic,
                    { "$fieldName must stay a private final instance field: ${field.flags}" })
        }
        for (fieldName in listOf("newLangs", "oldLangs")) {
            val field = compiled.fields.single { it.name == fieldName }
            expect(field.isPrivate && field.isFinal && field.isStatic,
                    { "$fieldName must stay a private static final list: ${field.flags}" })
        }
        expect(compiled.fields.single { it.name == "context" }.descriptor == "Landroid/content/Context;" &&
                compiled.fields.single { it.name == "settings" }.descriptor == "Landroid/content/SharedPreferences;",
                { "the two collaborators changed type" })

        // The nested holder is what Java builds in `prepareAuthCredentials` and reads `credentials.key`
        // from: public final, public final JvmField members, plus the container staging adapter.
        val prepared = compiledClass(Settings.PreparedCredentials::class.java)
        expect(Modifier.isPublic(prepared.flags) && Modifier.isFinal(prepared.flags) &&
                !Modifier.isAbstract(prepared.flags), { "PreparedCredentials must stay a public final class" })
        expect(prepared.methods.map { it.signature }.toSet() ==
                setOf(
                    "<init>([BLjava/lang/String;Ljava/lang/String;I)V",
                    "<init>([BLjava/lang/String;Ljava/lang/String;ILjava/lang/String;II)V",
                    "destroy()V",
                    "containerHeader()Lcom/fairuniversal/offlineotp/Utilities/VaultContainer\$Header;"
                ),
                { "PreparedCredentials methods changed: ${prepared.methods.map { it.signature }}" })
        expect(prepared.fields.map { it.signature }.toSet() ==
                setOf(
                    "key [B",
                    "verifier Ljava/lang/String;",
                    "salt Ljava/lang/String;",
                    "iterations I",
                    "kdf Ljava/lang/String;",
                    "memoryKiB I",
                    "parallelism I"
                ),
                { "PreparedCredentials fields changed: ${prepared.fields.map { it.signature }}" })
        expect(prepared.fields.all { it.isPublic && it.isFinal },
                { "a PreparedCredentials field stopped being public final" })
        expect(prepared.privateMembers.isEmpty(), { "an unexpected private member appeared" })
    }

    check("the settings facade keeps the stored keys and the documented non-enum defaults") {
        val fixture = SettingsFixture()
        val settings = fixture.settings

        // An empty store must behave like a fresh install: every accessor falls back to its default.
        expect(settings.getRelockOnScreenOff(), { "relock on screen off must default to true" })
        expect(!settings.getRelockOnBackground(), { "relock on background must default to false" })
        expect(!settings.getBlockAccessibility(), { "block accessibility" })
        expect(!settings.getBlockAutofill(), { "block autofill" })
        expect(!settings.getAutoUnlockAfterAutofill(), { "auto unlock after autofill" })
        expect(!settings.getScreenshotsEnabled(), { "screenshots" })
        expect(settings.getShowPrevToken(), { "show previous token" })
        expect(settings.getBackupAsk(), { "backup ask" })
        expect(settings.getIsAppendingDateTimeToBackups(), { "append date/time to backups" })
        expect(settings.isHighlightTokenOptionEnabled(), { "highlight token" })
        expect(!settings.isHideGlobalTimeoutEnabled(), { "hide global timeout" })
        expect(!settings.isShowIndividualTimeoutsEnabled(), { "show individual timeouts" })
        expect(!settings.isFocusSearchOnStartEnabled(), { "focus search on start" })
        expect(!settings.isHideIssuerEnabled(), { "hide issuer" })
        expect(!settings.isMinimizeAppOnCopyEnabled(), { "minimize on copy" })
        expect(settings.getAuthInactivity(), { "auth inactivity must default to enabled" })
        // Default inactivity lockdown is 10 minutes (600 seconds) from the preference resource.
        expect(settings.getAuthInactivityDelay() ==
                fixture.context.resources.getInteger(R.integer.settings_default_auth_inactivity_delay),
                { "auth inactivity delay must default to the preference resource" })
        expect(settings.getAuthInactivityDelay() == 600, { "auth inactivity delay must default to 600 seconds (10 minutes)" })
        expect(!settings.getFirstTimeWarningShown(), { "first-time warning" })
        expect(!settings.getSpecialFeatures(), { "special features" })
        expect(!settings.isBackupLocationSet(), { "no backup location is configured by default" })
        expect(settings.getBackupPassword() == "" && settings.getBackupPasswordEnc() == "",
                { "the backup password must default to empty" })
        expect(settings.getAuthCredentials() == "", { "the credentials must default to empty" })
        expect(settings.getPanicResponse().isEmpty(), { "the panic response must default to empty" })
        expect(settings.getBackupBroadcasts().isEmpty() && !settings.isEncryptedBackupBroadcastEnabled(),
                { "no backup broadcast is enabled by default" })
        expect(!settings.getAndroidBackupServiceEnabled(), { "the platform backup service stays off" })
        expect(settings.getTapToRevealTimeout() == 30, { "tap to reveal timeout default" })
        expect(settings.getLabelSize() == 18, { "label size default" })
        expect(settings.getTokenSplitGroupSize() == 3, { "split group size default" })
        expect(settings.getIterations() == 30000, { "the iteration default must stay PBKDF2_MIN_AUTH_ITERATIONS" })
        expect(settings.getThumbnailSize() == 92 && settings.getThumbnailVisible(),
                { "the 46dp default at density 2 must resolve through DimensionConverter: ${settings.getThumbnailSize()}" })

        // The defaults this code parses into enums are resource values; they are read here and
        // asserted (as the strings the code then parses) so the XML defaults stay reachable, and the
        // enum mapping itself is pinned by the source guard and KotlinSettingsInteropTest.
        fixture.context.consulted.clear()
        settings.getRelockOnBackground()
        expect(fixture.context.consulted == listOf(R.string.settings_key_relock_background),
                { "consulted ${fixture.context.consulted}" })
        fixture.context.consulted.clear()
        settings.getThumbnailSize()
        // Which resources are read is the contract; the order they are evaluated in is not.
        expect(fixture.context.consulted.toSet() ==
                setOf(R.string.settings_key_thumbnail_size, R.string.settings_default_thumbnail_size) &&
                fixture.context.consulted.size == 2,
                { "consulted ${fixture.context.consulted}" })

        // Setters write exactly the key they read and nothing else.
        fixture.store.edit().clear().commit()
        settings.setFirstTimeWarningShown(true)
        expect(settings.getFirstTimeWarningShown(), { "warning state did not round-trip" })
        expect(fixture.store.getAll().keys == setOf(
                settingsKey(R.string.settings_key_security_backup_warning)),
                { "setter wrote unexpected keys: ${fixture.store.getAll().keys}" })
        settings.setIterations(42000)
        expect(settings.getIterations() == 42000, { "iterations did not round-trip" })

        settings.setLocale("de_DE")
        expect(settings.getLocale() == Locale("de", "DE"), { "locale ${settings.getLocale()}" })
        settings.setLocale("de")
        expect(settings.getLocale() == Locale("de"), { "locale ${settings.getLocale()}" })
        settings.setLocale("system")
        expect(settings.getLocale() == Tools.getSystemLocale(),
                { "the literal system language must resolve through Tools.getSystemLocale()" })

        settings.setBackupLocation(Uri.parse("content://org.example.backup/vault.aes"))
        expect(settings.isBackupLocationSet(), { "a stored location must be reported as set" })
        expect(settings.getBackupLocation().toString() == "content://org.example.backup/vault.aes",
                { "backup location round trip: ${settings.getBackupLocation()}" })

        // The salt/verifier pair is Base64 URL_SAFE; the compatibility setter and getter round-trip.
        val expectedSalt = ByteArray(16) { (it + 1).toByte() }
        settings.setSalt(expectedSalt)
        expect(settings.getSalt().contentEquals(expectedSalt), { "salt did not round-trip" })
        expect(fixture.stored(R.string.settings_key_auth_salt) == java.util.Base64.getUrlEncoder().encodeToString(expectedSalt),
                { "the stored salt must use URL-safe Base64" })

        // The language migration lists are private static data on the class itself; the mapping they
        // encode is asserted here and applied by migrateDeprecatedSettings, which needs the file
        // transaction and stays device-tested.
        fun languageList(name: String): List<String> {
            val field = Settings::class.java.getDeclaredField(name).also { it.isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            return field.get(null) as List<String>
        }
        val newLangs = languageList("newLangs")
        val oldLangs = languageList("oldLangs")
        expect(newLangs.size == 25 && oldLangs.size == 25, { "language list sizes: ${newLangs.size}/${oldLangs.size}" })
        for ((old, new) in listOf(
            "ar_SA" to "ar", "de_DE" to "de", "en_US" to "en", "pt_BR" to "pt_BR",
            "zh_TW" to "zh_TW", "fr_FR" to "fr", "uk_UA" to "uk"
        )) {
            expect(newLangs[oldLangs.indexOf(old)] == new, { "the $old migration maps to ${newLangs[oldLangs.indexOf(old)]}" })
        }
    }



    check("the broadcast-backup slot is throttled, survives a backwards clock and is cleared") {
        val fixture = SettingsFixture()
        val settings = fixture.settings

        expect(settings.tryAcquireBroadcastBackupSlot(), { "the first broadcast backup must be granted" })
        expect(!settings.tryAcquireBroadcastBackupSlot(), { "a second one within the window must be refused" })
        expect(fixture.store.getLong("last_broadcast_backup_elapsed", -1) > 0,
                { "the granted slot must be stamped with the elapsed realtime" })

        // A clock that moved backwards must not block the slot forever (`now >= last` guard).
        fixture.store.edit().putLong("last_broadcast_backup_elapsed", SystemClock.elapsedRealtime() + 60000).commit()
        expect(settings.tryAcquireBroadcastBackupSlot(), { "a backwards clock must not block the slot" })
        // An expired window is granted again.
        fixture.store.edit().putLong("last_broadcast_backup_elapsed", SystemClock.elapsedRealtime() - 60000).commit()
        expect(settings.tryAcquireBroadcastBackupSlot(), { "an expired window must be granted" })

        fixture.store.edit().putStringSet(settingsKey(R.string.settings_key_backup_broadcasts), setOf("encrypted")).commit()
        expect(settings.isEncryptedBackupBroadcastEnabled(), { "the encrypted broadcast opt-in" })
        settings.disableAutomaticBackups()
        expect(!settings.isEncryptedBackupBroadcastEnabled(), { "disabling must clear the opt-in" })
        expect(fixture.storedSet(R.string.settings_key_backup_broadcasts).isEmpty(),
                { "disabling must store an empty broadcast set" })
        expect(fixture.stored(R.string.settings_key_auto_backup_password_enc) == "off",
                { "disabling must store the off value: ${fixture.stored(R.string.settings_key_auto_backup_password_enc)}" })
    }

    check("login-key automatic backup writes portable files, preserves completed files and stops on revocation") {
      withPoisonedTransaction {
        val directory = java.nio.file.Files.createTempDirectory("offlineotp-login-backup").toFile()
        val resolver = FakeResolver().apply { readWrittenDocument = true }
        val context = BackupSettingsContext(resolver)
        val fixture = SettingsFixture(context)
        val treeUri = contentUri("tree", "backup")
        val created = ArrayList<File>()
        val deleted = ArrayList<File>()
        val tree = object : DocumentFile() {
            override fun getUri(): Uri = treeUri
            override fun delete(): Boolean = false
            override fun createFile(mimeType: String?, name: String?): DocumentFile {
                val file = File(directory, requireNotNull(name))
                created.add(file)
                resolver.target = file
                return object : DocumentFile() {
                    override fun getUri(): Uri = contentUri("document", file.name)
                    override fun delete(): Boolean { deleted.add(file); return file.delete() }
                }
            }
        }
        DocumentFile.treeFactory = { _, _ -> tree }
        fixture.seed(R.string.settings_key_backup_location, treeUri.toString())
        fixture.seed(R.string.settings_key_auth, "password")
        fixture.seed(R.string.settings_key_auto_backup_password_enc, "all_edits")
        fixture.seed(R.string.settings_key_auto_backup_use_login, true)
        // Even an unreadable legacy preference must never be consulted in login mode.
        fixture.seed(R.string.settings_key_backup_password_enc, "not-a-keystore-value")
        val entries = arrayListOf(Entry("otpauth://totp/alice?secret=JBSWY3DPEHPK3PXP&issuer=Example"))
        val password = "correct horse battery staple"
        try {
            VaultSession.lock()
            val attempt = VaultSession.beginUnlock()
            LoginBackupKey.derive(password).use { expect(VaultSession.offerBackupKey(it, attempt.generation), { "handoff failed" }) }
            expect(VaultSession.activate(SecretKeySpec(ByteArray(32) { 7 }, "AES"), attempt.generation)
                    is SessionCommandResult.Applied, { "session activation failed" })
            expect(BackupHelper.autoBackupType(context) == Constants.BackupType.ENCRYPTED,
                    { "login mode required an Android Keystore" })
            expect(fixture.settings.applyAutoBackupMode(context, Constants.AutoBackup.NEW_ENTRIES) &&
                !fixture.settings.getAutoBackupEncryptedFullEnabled() && fixture.settings.getAutoBackupEncryptedPasswordsEnabled(),
                { "ready auto-backup mode failed to save new-entry trigger" })
            expect(fixture.settings.applyAutoBackupMode(context, Constants.AutoBackup.ALL_EDITS) && fixture.settings.getAutoBackupEncryptedFullEnabled(),
                { "ready auto-backup mode failed to save all-edits trigger" })
            drainMainThreadDeliveries()
            fun runBackup(): Pair<BackupTaskResult, Boolean?> {
                var finished: Boolean? = null
                var outcome: TaskOutcome<BackupTaskResult>? = null
                val task = LoginEncryptedBackupTask(context, entries, requireNotNull(VaultSession.copyBackupKey()),
                    onFinished = { finished = it })
                task.setOutcomeCallback { outcome = it }
                task.execute()
                awaitQueuedDelivery()
                drainMainThreadDeliveries()
                val value = outcome as? TaskOutcome.Value<BackupTaskResult>
                    ?: throw AssertionError("automatic task did not return a value: $outcome")
                return Pair(value.value, finished)
            }
            val first = runBackup()
            expect(first.first.success && first.second == true && created.size == 1, { "first backup failed" })
            val header = EncryptedBackupHeader.parse(created.single().readBytes())
            val backupKey = header.deriveKey(password)
            val restored = String(EncryptionHelper.decrypt(backupKey, header.getEncrypted()), Charsets.UTF_8)
            expect(restored.contains("alice"), { "login password could not restore snapshot" })

            // A user-selected manual export uses the same session key even when auto mode is off.
            val manual = File(directory, "manual.json.aes")
            resolver.target = manual
            fixture.seed(R.string.settings_key_auto_backup_password_enc, "off")
            var manualOutcome: TaskOutcome<BackupTaskResult>? = null
            val manualTask = LoginEncryptedBackupTask(context, entries, requireNotNull(VaultSession.copyBackupKey()),
                onFinished = {}, uri = contentUri("document", "manual.json.aes"), automatic = false)
            manualTask.setOutcomeCallback { manualOutcome = it }
            manualTask.execute()
            awaitQueuedDelivery()
            drainMainThreadDeliveries()
            expect((manualOutcome as? TaskOutcome.Value<BackupTaskResult>)?.value?.success == true,
                    { "manual login-password export failed" })
            val manualHeader = EncryptedBackupHeader.parse(manual.readBytes())
            val manualKey = manualHeader.deriveKey(password)
            expect(String(EncryptionHelper.decrypt(manualKey, manualHeader.getEncrypted()), Charsets.UTF_8).contains("alice"),
                    { "manual export did not use the app password" })
            var defaultManualOutcome: TaskOutcome<BackupTaskResult>? = null
            val defaultManualTask = LoginEncryptedBackupTask(context, entries, requireNotNull(VaultSession.copyBackupKey()),
                onFinished = {}, automatic = false)
            defaultManualTask.setOutcomeCallback { defaultManualOutcome = it }
            defaultManualTask.execute()
            awaitQueuedDelivery()
            drainMainThreadDeliveries()
            expect((defaultManualOutcome as? TaskOutcome.Value<BackupTaskResult>)?.value?.success == true && created.size == 2,
                    { "manual export to the configured folder failed" })
            fixture.seed(R.string.settings_key_auto_backup_password_enc, "all_edits")

            resolver.failure = SecurityException("revoked grant")
            val failed = runBackup()
            expect(!failed.first.success && failed.second == false, { "provider failure reported success" })
            expect(created.size == 3 && deleted == listOf(created[2]) && created[0].exists() && created[1].exists(),
                    { "failed snapshot deleted a completed backup" })
            resolver.failure = null

            // Cancellation runs under the task callback lock. It must not wait for MutationLock.
            val pending = PendingAutomaticBackup.stage(context, null).marker
            expect(PendingAutomaticBackup.claim(context, pending.token), { "could not claim retry marker" })
            val cancellationLease = requireNotNull(VaultSession.copyBackupKey())
            val cancellationTask = LoginEncryptedBackupTask(context, entries, cancellationLease, onFinished = { success ->
                if (success) PendingAutomaticBackup.complete(context, pending.token)
                PendingAutomaticBackup.release(pending.token)
            })
            val cancelled = CountDownLatch(1)
            synchronized(VaultSession.MutationLock) {
                Thread { try { cancellationTask.cancel() } finally { cancelled.countDown() } }.start()
                expect(cancelled.await(3, TimeUnit.SECONDS), { "cancellation acquired the vault mutation lock" })
            }
            expect(cancellationLease.key.copy() == null && PendingAutomaticBackup.read(context) == pending,
                    { "cancellation lost the retry marker or retained key bytes" })
            PendingAutomaticBackup.complete(context, pending.token)

            val changedLease = requireNotNull(VaultSession.copyBackupKey())
            var changedFinished: Boolean? = null
            val changed = LoginEncryptedBackupTask(context, entries, changedLease, onFinished = { changedFinished = it })
            changed.setOutcomeCallback { }
            LoginBackupKey.derive("a different strong password").use {
                expect(VaultSession.replaceBackupKeyWithoutNotification(it, VaultSession.generation()), { "password replacement failed" })
            }
            VaultSession.notifyBackupKeyChanged()
            changed.execute()
            awaitQueuedDelivery()
            drainMainThreadDeliveries()
            expect(changedFinished == false && changedLease.key.copy() == null && created.size == 3,
                    { "replaced credentials retained or used an old backup-key copy" })

            val staleLease = requireNotNull(VaultSession.copyBackupKey())
            var staleFinished: Boolean? = null
            val stale = LoginEncryptedBackupTask(context, entries, staleLease, onFinished = { staleFinished = it })
            stale.setOutcomeCallback { }
            VaultSession.lock()
            stale.execute()
            awaitQueuedDelivery()
            drainMainThreadDeliveries()
            expect(staleFinished == false && created.size == 3 && staleLease.key.copy() == null,
                    { "revoked session wrote or retained its backup-key copy" })
        } finally {
            VaultSession.lock()
            entries.forEach { it.destroy() }
            DocumentFile.treeFactory = null
            directory.deleteRecursively()
        }
      }
    }

    check("vault copy backup source is explicit and excludes login and detached legacy export modes") {
        val context = SettingsContext(); PreferenceManager.reset()
        try {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            expect(!LoginBackupPolicy.usesVaultCopy(context), { "existing settings silently opted into file copies" })
            prefs.edit().putBoolean(LoginBackupPolicy.VAULT_COPY, true)
                .putBoolean(context.getString(R.string.settings_key_auto_backup_use_login), true).commit()
            expect(LoginBackupPolicy.usesVaultCopy(context), { "explicit copy mode not selected" })
            expect(!LoginBackupPolicy.usesLoginPassword(context), { "copy mode also selected login export" })
            val settings = Settings(context)
            expect(settings.applyBackupPasswordSource(context, useLogin = false), { "could not reselect separate export" })
            expect(!LoginBackupPolicy.usesVaultCopy(context), { "copy mode survived explicit export mode selection" })
            expect(!LoginBackupPolicy.usesLoginPassword(context), { "separate export selected login mode" })
        } finally { PreferenceManager.reset() }
    }

    check("automatic backup password mode preserves legacy configuration and defaults new users to login") {
        val fixture = SettingsFixture()
        expect(LoginBackupPolicy.usesLoginPassword(fixture.context), { "new users should use the login password" })
        fixture.seed(R.string.settings_key_backup_password_enc, "existing-encrypted-value")
        expect(!LoginBackupPolicy.usesLoginPassword(fixture.context), { "legacy backup password must remain selected" })
        fixture.seed(R.string.settings_key_auto_backup_use_login, true)
        expect(LoginBackupPolicy.usesLoginPassword(fixture.context), { "explicit login mode must win" })
        fixture.seed(R.string.settings_key_auto_backup_use_login, false)
        expect(!LoginBackupPolicy.usesLoginPassword(fixture.context), { "explicit legacy mode must win" })
        fixture.store.edit().remove(settingsKey(R.string.settings_key_auto_backup_use_login))
            .remove(settingsKey(R.string.settings_key_backup_password_enc)).commit()
        fixture.seed(R.string.settings_key_backup_password, "old-password")
        expect(!LoginBackupPolicy.usesLoginPassword(fixture.context), { "unmigrated legacy credentials must not silently switch modes" })
    }

    check("automatic backup retry markers coalesce changes without storing entry data") {
        val fixture = SettingsFixture()
        val context = fixture.context
        val key = SecretKeySpec(ByteArray(16) { 42 }, "AES")
        val before = PendingAutomaticBackup.fingerprint("sensitive entry content", key)
        val first = PendingAutomaticBackup.stage(context, before)
        expect(first.durable && first.previous == null, { "first marker was not committed" })
        val second = PendingAutomaticBackup.stage(context, PendingAutomaticBackup.fingerprint("new data", key))
        expect(second.marker.before == before && second.previous == first.marker,
                { "concurrent changes must retain the first pre-change fingerprint" })
        expect(!fixture.store.getAll().toString().contains("sensitive entry content"), { "marker leaked entry data" })
        PendingAutomaticBackup.rollback(context, second)
        expect(PendingAutomaticBackup.read(context) == first.marker, { "failed save did not restore the prior marker" })
        expect(PendingAutomaticBackup.claim(context, first.marker.token), { "older snapshot was not claimed" })
        val newer = PendingAutomaticBackup.stage(context, PendingAutomaticBackup.fingerprint("new data", key))
        expect(!PendingAutomaticBackup.canDropReverted(context, newer.marker, before),
                { "reversion was dropped while an older snapshot could still finish" })
        PendingAutomaticBackup.complete(context, first.marker.token)
        PendingAutomaticBackup.release(first.marker.token)
        val surviving = PendingAutomaticBackup.read(context)
        expect(surviving?.token == newer.marker.token && surviving.before == null,
                { "older successful backup must retain the newer change without its obsolete reversion digest" })
        expect(!PendingAutomaticBackup.canDropReverted(context, requireNotNull(surviving), before),
                { "reversion was dropped after an older snapshot completed" })
        PendingAutomaticBackup.complete(context, newer.marker.token)
        val last = PendingAutomaticBackup.stage(context, before)
        expect(PendingAutomaticBackup.canDropReverted(context, last.marker, before),
                { "unchanged pre-write state should not require a backup without overlapping work" })
        expect(PendingAutomaticBackup.claim(context, last.marker.token), { "first task did not claim marker" })
        expect(!PendingAutomaticBackup.claim(context, last.marker.token), { "a duplicate task claimed marker" })
        PendingAutomaticBackup.release(last.marker.token)
        expect(PendingAutomaticBackup.claim(context, last.marker.token), { "released marker could not be retried" })
        PendingAutomaticBackup.release(last.marker.token)
        PendingAutomaticBackup.complete(context, last.marker.token)
        expect(PendingAutomaticBackup.read(context) == null, { "completed marker was not removed" })
    }

    check("backup notification failures cannot escape into vault mutation") {
        val fixture = SettingsFixture()
        val persistence = EntryPersistence(fixture.context)
        val report = EntryPersistence::class.java.getDeclaredMethod("reportOutcome",
            UiBasedBackgroundTask.OutcomeCallback::class.java, TaskOutcome::class.java).apply { isAccessible = true }
        var calls = 0
        val callback = UiBasedBackgroundTask.OutcomeCallback<BackupTaskResult> {
            calls++
            throw IllegalStateException("synthetic UI failure")
        }
        report.invoke(persistence, callback, TaskOutcome.Failure<BackupTaskResult>(TaskFailure.UNEXPECTED_EXCEPTION))
        expect(calls == 1, { "notification callback was not attempted" })
    }

    check("credential staging derives the key/verifier split and refuses without consent") {
        val fixture = SettingsFixture()
        val settings = fixture.settings

        expectThrows(IllegalArgumentException::class.java) { settings.prepareAuthCredentials(null) }
        expectThrows(IllegalArgumentException::class.java) { settings.prepareAuthCredentials("") }
        expectThrows(IllegalArgumentException::class.java) {
            settings.prepareAuthCredentials("x".repeat(InputPolicy.MAX_TEXT_CHARS + 1))
        }
        expectThrows(IllegalStateException::class.java) { settings.getSalt() }
        fixture.seed(R.string.settings_key_split_group_size, "not-a-number")
        expect(settings.getTokenSplitGroupSize() == 3, { "malformed group size must fall back without crashing" })
        fixture.store.edit().remove(settingsKey(R.string.settings_key_split_group_size)).commit()

        val prepared = settings.prepareAuthCredentials("synthetic-password")
        try {
            // Argon2id 512-bit output is split into the 256-bit (32-byte) AES-256 vault key and the 256-bit verifier.
            expect(prepared.key.size == 32, { "the derived key must be 256 bits (32 bytes), was ${prepared.key.size}" })
            expect(prepared.kdf == Constants.KDF_ARGON2ID, { "prepared KDF must be argon2id: ${prepared.kdf}" })
            expect(prepared.memoryKiB == Constants.ARGON2_MEMORY_KIB, { "prepared memoryKiB: ${prepared.memoryKiB}" })
            expect(prepared.iterations == Constants.ARGON2_ITERATIONS, { "prepared iterations: ${prepared.iterations}" })
            expect(prepared.parallelism == Constants.ARGON2_PARALLELISM, { "prepared parallelism: ${prepared.parallelism}" })
            val salt = Base64.decode(prepared.salt, Base64.URL_SAFE)
            expect(salt.size == 16, { "the stored salt must be 16 bytes, was ${salt.size}" })
            val derived = EncryptionHelper.generateArgon2idCredentials(
                "synthetic-password", salt, prepared.memoryKiB, prepared.iterations, prepared.parallelism)
            try {
                expect(derived.key.contentEquals(prepared.key),
                        { "the prepared key must be the derived key for the stored salt/iterations" })
                expect(Base64.decode(prepared.verifier, Base64.URL_SAFE).contentEquals(derived.password),
                        { "the verifier must be the Base64 URL_SAFE form of the derived password half" })
                expect(!prepared.salt.contains('+') && !prepared.verifier.contains('+'),
                        { "prepared material must use the URL-safe alphabet" })
            } finally {
                derived.key.fill(0)
                derived.password.fill(0)
            }

            // destroy() wipes the copy it owns and nothing else.
            val foreign = prepared.key.clone()
            prepared.destroy()
            expect(prepared.key.all { it == 0.toByte() }, { "destroy must wipe the owned key" })
            expect(foreign.any { it != 0.toByte() }, { "destroy must not touch a foreign array" })
        } finally {
            prepared.destroy()
        }

        // No mutation may be staged without the caller's consent: the supplier is asked first, so the
        // consent-free path cannot reach the encryption type / vault read at all here.
        val untouched = fixture.store.getAll()
        expect(settings.setAuthCredentials("synthetic-password") { false } == null,
                { "the permission supplier must be asked before the commit" })
        expect(fixture.store.getAll() == untouched, { "a non-consenting upgrade must not write preferences" })
    }

    check("theme selection follows the stored portable appearance pair, the night configuration and the defaults") {
        val fixture = SettingsFixture()
        val settings = fixture.settings

        expect(settings.getTheme() == R.style.AppTheme_NoActionBar, { "the default appearance must follow the OS (light in this harness)" })
        fixture.store.edit().putString(PreferencesExport.UI_THEME, "dark").commit()
        expect(settings.getTheme() == R.style.AppTheme_Dark_NoActionBar, { "the dark theme" })
        fixture.store.edit().putString(PreferencesExport.UI_THEME, "black").commit()
        expect(settings.getTheme() == R.style.AppTheme_Black_NoActionBar, { "the black theme" })
        fixture.store.edit().putString(PreferencesExport.UI_THEME, "purple").commit()
        expect(settings.getTheme() == R.style.AppTheme_NoActionBar,
                { "an unknown stored value must fall back to following the OS" })

        // Follow-the-OS (`system`) needs API 29+ and reads the night mode from the configuration.
        val previousSdk = Build.VERSION.SDK_INT
        try {
            fixture.store.edit().putString(PreferencesExport.UI_THEME, "system").commit()
            fixture.store.edit().putBoolean(PreferencesExport.UI_THEME_BLACK_AUTO, false).commit()
            Build.VERSION.SDK_INT = Build.VERSION_CODES.Q - 1
            expect(settings.getTheme() == R.style.AppTheme_NoActionBar,
                    { "below API 29 the stored system theme follows the light default" })

            Build.VERSION.SDK_INT = Build.VERSION_CODES.Q
            fixture.context.config.uiMode = Configuration.UI_MODE_NIGHT_YES
            expect(settings.getTheme() == R.style.AppTheme_Dark_NoActionBar,
                    { "night mode following the OS must use the dark theme" })
            fixture.store.edit().putBoolean(PreferencesExport.UI_THEME_BLACK_AUTO, true).commit()
            expect(settings.getTheme() == R.style.AppTheme_Black_NoActionBar,
                    { "the black-in-auto flag must select the black theme in night mode" })
            fixture.context.config.uiMode = Configuration.UI_MODE_NIGHT_NO
            expect(settings.getTheme() == R.style.AppTheme_NoActionBar,
                    { "a non-night configuration following the OS must use the light theme" })
            fixture.context.config.uiMode = Configuration.UI_MODE_NIGHT_UNDEFINED
            expect(settings.getTheme() == R.style.AppTheme_NoActionBar,
                    { "an undefined night mode must fall back to the light theme" })
        } finally {
            Build.VERSION.SDK_INT = previousSdk
            fixture.context.config.uiMode = Configuration.UI_MODE_NIGHT_UNDEFINED
        }

        // One-shot migration from the retired pref_theme_* keys: manual + named theme derives
        // the portable pair, the retired keys are removed, and a stored portable value wins.
        val migrated = SettingsFixture()
        migrated.seed(R.string.settings_key_theme_mode, "manual")
        migrated.seed(R.string.settings_key_theme, "black")
        expect(migrated.settings.getTheme() == R.style.AppTheme_Black_NoActionBar,
                { "a vault from before the appearance switch must migrate its stored theme" })
        expect(migrated.store.getString(PreferencesExport.UI_THEME, "") == "black",
                { "migration must write the portable key" })
        expect(migrated.store.getString(settingsKey(R.string.settings_key_theme_mode), null) == null &&
                migrated.store.getString(settingsKey(R.string.settings_key_theme), null) == null,
                { "migration must remove the retired keys" })

        val autoMigrated = SettingsFixture()
        autoMigrated.seed(R.string.settings_key_theme_mode, "auto")
        autoMigrated.seed(R.string.settings_key_theme_black_auto, true)
        expect(autoMigrated.settings.getPortableAppearanceBlackAuto(autoMigrated.context),
                { "automatic mode must carry the black-in-auto flag forward" })
        expect(autoMigrated.store.getString(PreferencesExport.UI_THEME, "") == "system",
                { "automatic mode must derive the system appearance" })
    }

    check("settings never re-enable the platform backup service, whatever the stored value says") {
        val fixture = SettingsFixture()
        fixture.store.edit().putBoolean(settingsKey(R.string.settings_key_enable_android_backup_service), true).commit()
        expect(!fixture.settings.getAndroidBackupServiceEnabled(),
                { "the getter must stay hard-false like the Java one" })
        fixture.settings.setAndroidBackupServiceEnabled(true)
        expect(!fixture.store.getBoolean(settingsKey(R.string.settings_key_enable_android_backup_service), true),
                { "the setter must keep writing false" })
    }

    check("the backup broadcast receiver ignores every broadcast that is not its own") {
        // The action gate is the first thing the receiver does: another action is not ours and
        // must not reach the settings, the notifications or the work manager. The failure paths
        // behind it need the AndroidKeyStore and the device's notification channels, so they are
        // covered by the source guards and the device test instead.
        val context = ComponentContext()
        val work = WorkManager.getInstance(context)
        work.reset()
        val receiver = EncryptedBackupBroadcastReceiver()
        val foreign = Intent()
        foreign.intentAction = "com.fairuniversal.offlineotp.broadcast.SOMETHING_ELSE"

        receiver.onReceive(context, null)
        receiver.onReceive(context, foreign)
        expect(context.notifications.posted.isEmpty(),
                { "an unrelated broadcast notified: ${context.notifications.posted}" })
        expect(work.enqueued.isEmpty(), { "an unrelated broadcast queued work" })
    }

    check("the backup worker fails early when the broadcast is disabled or the work is stopped") {
      // The worker builds its own Settings, whose construction recovers a pending vault file.
      // That recovery needs the file transaction (FileHelper over AtomicFile), which refuses to run here.
      withPoisonedTransaction {
        val context = ComponentContext()
        val fixture = SettingsFixture(context)
        val worker = EncryptedBackupWorker(context, WorkerParameters())

        // The broadcast opt-in is missing: the work fails without a notification.
        expect(worker.doWork().kind == "failure", { "the disabled broadcast did not fail the work" })
        expect(context.notifications.posted.isEmpty(),
                { "the disabled broadcast notified: ${context.notifications.posted}" })

        // Stopped work fails the same way, before any settings are read.
        fixture.store.edit().putStringSet(settingsKey(R.string.settings_key_backup_broadcasts), setOf("encrypted")).commit()
        worker.stopped = true
        expect(worker.doWork().kind == "failure", { "the stopped work did not fail" })
        expect(context.notifications.posted.isEmpty(),
                { "the stopped work notified: ${context.notifications.posted}" })
      }
    }

    check("the legacy backup agent still refuses the platform restore") {
        val agent = BackupAgent()
        agent.onCreate()
        agent.onBackup(null, null, null)
        agent.onFullBackup(null)
        // The refusal must not be preceded by a Kotlin null check on the platform's arguments.
        val failure = try {
            agent.onRestore(null, 1, null)
            null
        } catch (error: IOException) {
            error
        }
        expect(failure != null, { "the platform restore was not refused" })
        expect(failure!!.message == "Platform restore is disabled; use portable encrypted backups",
                { "wrong message: ${failure!!.message}" })
    }

    check("the converted backup components keep their Java-visible API shapes") {
        // The two constants stay public static final fields: the panic responder and the settings
        // screen cancel the queued work by its name.
        for ((name, value) in listOf("UNIQUE_WORK_NAME" to "encrypted_backup",
                "ACTION" to "com.fairuniversal.offlineotp.broadcast.ENCRYPTED_BACKUP")) {
            val field = EncryptedBackupBroadcastReceiver::class.java.getDeclaredField(name)
            expect(Modifier.isPublic(field.modifiers) && Modifier.isStatic(field.modifiers)
                    && Modifier.isFinal(field.modifiers), { "$name must stay a public static final field" })
            expect(field.type == String::class.java, { "$name must stay a String" })
            expect(field.get(null) == value, { "$name changed: ${field.get(null)}" })
        }

        expect(!Modifier.isFinal(EncryptedBackupBroadcastReceiver::class.java.modifiers),
                { "the receiver must stay extendable" })
        expect(EncryptedBackupBroadcastReceiver::class.java.superclass == android.content.BroadcastReceiver::class.java,
                { "the receiver should bind the common trigger directly" })

        // The worker keeps its WorkManager constructor and its result type.
        val worker = EncryptedBackupWorker::class.java
        expect(!Modifier.isFinal(worker.modifiers), { "the worker must stay extendable" })
        val constructor = worker.getDeclaredConstructor(Context::class.java, WorkerParameters::class.java)
        expect(Modifier.isPublic(constructor.modifiers), { "the worker constructor must stay public" })
        val doWork = worker.getDeclaredMethod("doWork")
        expect(doWork.returnType.name == "androidx.work.ListenableWorker\$Result",
                { "the worker must keep returning the WorkManager result: ${doWork.returnType.name}" })

        // The legacy agent keeps its class shape and the refused callback.
        expect(!Modifier.isFinal(BackupAgent::class.java.modifiers), { "the backup agent must stay extendable" })
        val restore = BackupAgent::class.java.getDeclaredMethod("onRestore",
                android.app.backup.BackupDataInput::class.java, Int::class.javaPrimitiveType,
                android.os.ParcelFileDescriptor::class.java)
        expect(Modifier.isPublic(restore.modifiers), { "onRestore must stay public" })
        expect(restore.exceptionTypes.toList() == listOf(IOException::class.java),
                { "onRestore must keep declaring IOException" })
    }

    check("the base activity locks the vault when the screen turns off") {
      // The activity builds its own Settings, whose construction recovers a pending vault file.
      // That recovery needs the file transaction (FileHelper over AtomicFile), which refuses to run here.
      withPoisonedTransaction {
        val activity = ScreenActivity()
        activity.create()

        // The screen-off receiver is registered with the platform's action.
        expect(activity.registeredReceivers.size == 1, { "the screen-off receiver was not registered" })
        val filter = activity.registeredReceivers[0].second
        expect(filter.action == Intent.ACTION_SCREEN_OFF, { "wrong filter: ${filter.action}" })
        val receiver = activity.registeredReceivers[0].first

        // Another action is not ours: nothing happens.
        receiver.onReceive(activity, Intent())
        expect(activity.finishes == 0, { "another broadcast finished the activity" })
        expect(activity.screenOffEvents == 0, { "another broadcast notified the callback" })

        // The screen-off broadcast notifies the callback, locks the vault and finishes.
        activity.setBroadcastCallback { activity.screenOffEvents++ }
        val screenOff = Intent()
        screenOff.intentAction = Intent.ACTION_SCREEN_OFF
        receiver.onReceive(activity, screenOff)
        expect(activity.screenOffEvents == 1, { "the screen-off callback was not delivered" })
        expect(activity.finishes == 1, { "the activity was not finished: ${activity.finishes}" })

        // The lock is delivered to the activity on the UI thread.
        activity.drainUiThread()
        expect(activity.lockEvents == 1, { "the vault lock was not delivered: ${activity.lockEvents}" })

        // The receiver is unregistered when the activity is destroyed.
        activity.destroy()
        expect(activity.registeredReceivers.isEmpty(), { "the screen-off receiver was not unregistered" })
      }
    }

    check("the base activity rejects the touches of an obscured window") {
        val activity = ScreenActivity()

        val obscured = MotionEvent()
        obscured.eventFlags = MotionEvent.FLAG_WINDOW_IS_OBSCURED
        expect(!activity.dispatchTouchEvent(obscured), { "an obscured touch was accepted" })
        expect(activity.dispatchedTouches.isEmpty(), { "an obscured touch reached the activity" })

        val normal = MotionEvent()
        expect(activity.dispatchTouchEvent(normal), { "a normal touch was rejected" })
        expect(activity.dispatchedTouches.size == 1, { "the normal touch was not dispatched" })

        // From Android 10 on, a partially obscured window is refused as well.
        val sdk = Build.VERSION.SDK_INT
        try {
            Build.VERSION.SDK_INT = Build.VERSION_CODES.Q
            val partial = MotionEvent()
            partial.eventFlags = MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED
            expect(!activity.dispatchTouchEvent(partial), { "a partially obscured touch was accepted" })
            expect(activity.dispatchedTouches.size == 1, { "the partially obscured touch reached the activity" })
        } finally {
            Build.VERSION.SDK_INT = sdk
        }
    }

    check("the derived-key handoff is generation-bound and one-use") {
        try {
            val generation = VaultSession.beginUnlock().generation
            val secret = ByteArray(32) { it.toByte() }
            expect(VaultSession.offerDerivedKey(secret, generation), { "key was not published" })
            expect(VaultSession.takeDerivedKey(generation - 1) == null, { "stale generation consumed the key" })
            val received = VaultSession.takeDerivedKey(generation)
            expect(received != null && received.contentEquals(secret), { "the key handoff changed" })
            expect(VaultSession.takeDerivedKey(generation) == null, { "the key was handed out twice" })
            received?.fill(0)
        } finally {
            VaultSession.lock(SessionLockReason.RESET)
        }
    }

    check("legacy session adapters still open and transfer a handoff once") {
        try {
            VaultSession.lock(SessionLockReason.RESET)
            val key = SecretKeySpec(ByteArray(32), "AES")
            VaultSession.open(key)
            expect(VaultSession.getKey() === key, { "legacy bootstrap did not activate the key" })
            val secret = ByteArray(32) { it.toByte() }
            expect(VaultSession.offerDerivedKey(secret, VaultSession.generation()), { "handoff was not published" })
            val received = VaultSession.takeDerivedKey()
            expect(received != null && received.contentEquals(secret), { "legacy handoff changed" })
            expect(VaultSession.takeDerivedKey() == null, { "legacy handoff was consumed twice" })
            received?.fill(0)
        } finally {
            VaultSession.lock(SessionLockReason.RESET)
        }
    }

    check("the panic responder wipes only what the panic action asks for") {
        PreferenceManager.reset()
        val activity = PanicActivity()
        val work = WorkManager.getInstance(activity)
        work.reset()
        val store = PreferenceManager.getDefaultSharedPreferences(activity) as FakeSharedPreferences

        try {
            // The activity builds its own Settings, whose construction recovers a pending vault
            // file. That recovery needs the file transaction (FileHelper over AtomicFile), which refuses here.
            withPoisonedTransaction {
            // A foreign action changes nothing at all.
            val foreign = Intent()
            foreign.intentAction = "info.guardianproject.panic.action.OTHER"
            activity.launchIntent = foreign
            activity.create()
            expect(activity.removedTasks == 1, { "the task was not removed" })
            expect(work.cancelled.isEmpty(), { "a foreign action cancelled the backup work" })
            expect(store.getString(settingsKey(R.string.settings_key_auto_backup_password_enc), null) == null,
                    { "a foreign action disabled the automatic backups" })
            expect(VaultSession.getKey() == null, { "a foreign action opened the vault" })

            // The panic action without a configured response only removes the task.
            val trigger = Intent()
            trigger.intentAction = PanicResponderActivity.PANIC_TRIGGER_ACTION
            activity.launchIntent = trigger
            activity.create()
            expect(activity.removedTasks == 2, { "the task was not removed" })
            expect(work.cancelled.isEmpty(), { "the panic action cancelled the backup work without a response" })
            expect(store.getString(settingsKey(R.string.settings_key_auto_backup_password_enc), null) == null,
                    { "the panic action disabled the automatic backups without a response" })

            // A configured "settings" response disables the automatic backups, cancels the pending
            // encrypted backup and locks the vault.
            store.edit().putStringSet(settingsKey(R.string.settings_key_panic), setOf("settings")).commit()
            work.reset()
            val generation = VaultSession.beginUnlock().generation
            expect(VaultSession.activate(SecretKeySpec(ByteArray(32), "AES"), generation)
                    is SessionCommandResult.Applied, { "the vault session could not be opened" })
            expect(VaultSession.getKey() != null, { "the vault session was not unlocked" })
            activity.create()
            expect(activity.removedTasks == 3, { "the task was not removed" })
            expect(work.cancelled == listOf(EncryptedBackupBroadcastReceiver.UNIQUE_WORK_NAME),
                    { "the pending encrypted backup was not cancelled: ${work.cancelled}" })
            expect(store.getString(settingsKey(R.string.settings_key_auto_backup_password_enc), "") == "off",
                    { "the automatic backups were not disabled" })
            expect(store.stringSet(settingsKey(R.string.settings_key_backup_broadcasts)).isEmpty(),
                    { "the backup broadcasts were not disabled" })
            expect(VaultSession.getKey() == null, { "the vault was not locked" })

            // A configured "accounts" response reaches the wipe of the database and the keys. The
            // wipe itself needs the file transaction (FileHelper over AtomicFile), which refuses to
            // run here, so the check can only see that the wipe was reached: its first file
            // operation fails inside the common reset and is reported as an incomplete-reset IOException.
            store.edit().putStringSet(settingsKey(R.string.settings_key_panic), setOf("accounts")).commit()
            work.reset()
            expectThrows(java.io.IOException::class.java) { activity.create() }
            expect(work.cancelled == listOf(EncryptedBackupBroadcastReceiver.UNIQUE_WORK_NAME),
                    { "the pending encrypted backup was not cancelled: ${work.cancelled}" })
            val state = VaultSession.snapshot()
            expect(state is SessionState.Locked && state.reason == SessionLockReason.RESET,
                    { "the database wipe was not reached: $state" })
            }
        } finally {
            // The session is global; no check may leave an open vault behind.
            VaultSession.lock(SessionLockReason.RESET)
        }
    }

    check("the QR scanner activity honours the theme, the language and the app switcher policy") {
        PreferenceManager.reset()
        val activity = ScannerActivity()
        val store = PreferenceManager.getDefaultSharedPreferences(activity) as FakeSharedPreferences
        store.edit().putString(settingsKey(R.string.settings_key_lang), "de_DE").commit()

        val sdk = Build.VERSION.SDK_INT
        val defaultLocale = Locale.getDefault()
        try {
            // The platform calls attachBaseContext before onCreate; drive that hook explicitly here.
            activity.attachBaseContext(activity)
            expect(activity.createdConfiguration?.currentLocale == Locale("de", "DE"),
                    { "the wrong language context was created: ${activity.createdConfiguration?.currentLocale}" })

            // Below Android 11 the system bars are hidden with the fullscreen flag.
            Build.VERSION.SDK_INT = Build.VERSION_CODES.Q
            withPoisonedTransaction { activity.initialize() }

            expect(activity.appliedTheme == R.style.AppTheme_NoActionBar,
                    { "the wrong theme was applied: ${activity.appliedTheme}" })

            val flags = activity.getWindow().flagCalls.map { it.first }
            expect(flags.contains(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED),
                    { "the hardware acceleration was not requested" })
            expect(flags.contains(WindowManager.LayoutParams.FLAG_SECURE),
                    { "the screenshots were not blocked" })
            expect(flags.contains(WindowManager.LayoutParams.FLAG_FULLSCREEN),
                    { "the system bars were not hidden" })

            // The camera preview and any QR code in it stay out of the app switcher even when the
            // user allows screenshots elsewhere in the app.
            store.edit().putBoolean(settingsKey(R.string.settings_key_enable_screenshot), true).commit()
            val second = ScannerActivity()
            withPoisonedTransaction { second.initialize() }
            expect(second.getWindow().flagCalls.map { it.first }.contains(WindowManager.LayoutParams.FLAG_SECURE),
                    { "the scanner window was left capturable although it shows the camera feed" })
            second.getWindow().clearedFlags.clear()
            second.onPause()
            expect(second.getWindow().flagCalls.map { it.first }.contains(WindowManager.LayoutParams.FLAG_SECURE),
                    { "the scanner window was not secured when the app switcher recorded it" })
            expect(second.getWindow().clearedFlags.isEmpty(),
                    { "the scanner window released FLAG_SECURE while backgrounded: ${second.getWindow().clearedFlags}" })

            // From Android 11 on the system bars are hidden with the insets controller.
            Build.VERSION.SDK_INT = Build.VERSION_CODES.R
            val third = ScannerActivity()
            val controller = WindowInsetsController()
            third.getWindow().windowInsetsController = controller
            withPoisonedTransaction { third.initialize() }
            expect(controller.hiddenTypes == (WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars()),
                    { "the system bars were not hidden: ${controller.hiddenTypes}" })
            expect(controller.behavior == WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE,
                    { "the wrong system bar behaviour was requested: ${controller.behavior}" })
            expect(!third.getWindow().flagCalls.map { it.first }.contains(WindowManager.LayoutParams.FLAG_FULLSCREEN),
                    { "the fullscreen flag was set although the insets controller was used" })
        } finally {
            Build.VERSION.SDK_INT = sdk
            Locale.setDefault(defaultLocale)
        }
    }

    check("raw camera capture requests permission, returns one QR and rejects stale callbacks") {
        PreferenceManager.reset()
        val activity = ScannerActivity()
        withPoisonedTransaction { activity.initialize() }
        (PreferenceManager.getDefaultSharedPreferences(activity) as FakeSharedPreferences)
            .edit().putString(settingsKey(R.string.settings_key_lang), "en").commit()
        val preview = BarcodeView.latest!!
        expect(preview.factory?.formats == listOf(com.google.zxing.BarcodeFormat.QR_CODE), { "decoder widened beyond QR" })
        activity.onResume()
        expect(activity.requested.last().first == listOf(android.Manifest.permission.CAMERA), { "no OS camera permission request" })
        expect(preview.resumes == 0, { "camera opened before consent" })
        activity.grantCamera()
        expect(preview.resumes == 1, { "camera did not start after consent" })
        val oldCallback = preview.callback!!
        activity.onPause()
        oldCallback.barcodeResult(com.journeyapps.barcodescanner.BarcodeResult("old-secret"))
        expect(activity.resultCode == android.app.Activity.RESULT_CANCELED && activity.finishes == 0, { "background result escaped" })
        activity.onResume()
        oldCallback.barcodeResult(com.journeyapps.barcodescanner.BarcodeResult("stale-secret"))
        expect(activity.resultCode == android.app.Activity.RESULT_CANCELED, { "old callback accepted after resume" })
        val callback = preview.callback!!
        callback.barcodeResult(com.journeyapps.barcodescanner.BarcodeResult("otpauth://totp/test?secret=ABC"))
        expect(activity.resultCode == android.app.Activity.RESULT_OK, { "fresh result not returned" })
        expect(activity.resultData?.getStringExtra("SCAN_RESULT") == "otpauth://totp/test?secret=ABC", { "IntentIntegrator payload contract changed" })
        expect(activity.resultData?.getStringExtra("SCAN_RESULT_FORMAT") == "QR_CODE", { "format contract changed" })
        callback.barcodeResult(com.journeyapps.barcodescanner.BarcodeResult("duplicate"))
        expect(activity.finishes == 1, { "duplicate callback finished twice" })
        activity.destroyScanner()
        expect(preview.callback == null && preview.pauses >= 2, { "camera not disposed" })
    }

    check("raw camera denial and camera errors remain cancelled and never publish decoded data") {
        for (deny in listOf(true, false)) {
            PreferenceManager.reset()
            val activity = ScannerActivity()
            withPoisonedTransaction { activity.initialize() }
            (PreferenceManager.getDefaultSharedPreferences(activity) as FakeSharedPreferences)
            .edit().putString(settingsKey(R.string.settings_key_lang), "en").commit()
            val preview = BarcodeView.latest!!
            activity.onResume()
            if (deny) activity.denyCamera() else activity.grantCamera()
            val callback = preview.callback
            if (!deny) preview.listener!!.cameraError(IllegalStateException("device path must not reach UI"))
            callback?.barcodeResult(com.journeyapps.barcodescanner.BarcodeResult("late-secret"))
            activity.onResume()
            expect(preview.callback == null && activity.resultCode == android.app.Activity.RESULT_CANCELED,
                { "failed capture resumed or published data" })
            val host = activity.contentView as com.fairuniversal.offlineotp.ui.host.ScannerComposeView
            // Rendering is stubbed, but failure state and safe-message ownership are exercised.
            host.Content()
            activity.destroyScanner()
        }
    }

    check("the app switcher preview is shown by default and blanked only on request") {
        val fixture = SettingsFixture()
        val secure = WindowManager.LayoutParams.FLAG_SECURE

        // Default: screenshots are blocked while the app is visible, but the switcher keeps its
        // preview, so the window releases FLAG_SECURE as the activity pauses.
        expect(!fixture.settings.getScreenshotsEnabled(), { "screenshots must stay blocked by default" })
        expect(!fixture.settings.getHideInAppSwitcher(), { "the app switcher preview must be shown by default" })
        val foreground = Window()
        Tools.applyScreenshotPolicy(foreground, fixture.settings.getScreenshotsEnabled())
        expect(foreground.flagCalls.map { it.first }.contains(secure),
                { "the visible window was left capturable" })
        val paused = Window()
        Tools.applyAppSwitcherPolicy(paused, fixture.settings.getScreenshotsEnabled(),
                fixture.settings.getHideInAppSwitcher())
        expect(paused.clearedFlags.contains(secure), { "the preview was blanked without being asked for" })
        expect(!paused.flagCalls.map { it.first }.contains(secure),
                { "the preview was blanked without being asked for" })

        // Opt-in: the paused window keeps FLAG_SECURE, so the switcher shows a blank card.
        fixture.seed(R.string.settings_key_hide_in_app_switcher, true)
        expect(fixture.settings.getHideInAppSwitcher(), { "the setting was not read back" })
        val hidden = Window()
        Tools.applyAppSwitcherPolicy(hidden, fixture.settings.getScreenshotsEnabled(),
                fixture.settings.getHideInAppSwitcher())
        expect(hidden.flagCalls.map { it.first }.contains(secure), { "the preview was not blanked" })
        expect(hidden.clearedFlags.isEmpty(), { "the preview was not blanked" })

        // Allowing screenshots wins over the switcher setting: nothing is hidden anywhere.
        fixture.seed(R.string.settings_key_enable_screenshot, true)
        val open = Window()
        Tools.applyAppSwitcherPolicy(open, fixture.settings.getScreenshotsEnabled(),
                fixture.settings.getHideInAppSwitcher())
        expect(open.clearedFlags.contains(secure), { "allowing screenshots must also show the preview" })
        expect(!open.flagCalls.map { it.first }.contains(secure),
                { "allowing screenshots must also show the preview" })
    }

    check("Active Compose About version taps publish counts and ignore destroyed hosts") {
        val activity = AboutScreenActivity("{}")
        val host = activity.host()
        val page = activity.container.getChildAt(0) as com.fairuniversal.offlineotp.ui.host.AboutScreenComposeView
        val type = com.fairuniversal.offlineotp.Activities.AboutPageHost::class.java
        val taps = type.getDeclaredField("taps").apply { isAccessible = true }
        val lastTap = type.getDeclaredField("lastTap").apply { isAccessible = true }
        val tap = type.getDeclaredMethod("versionTap").apply { isAccessible = true }
        taps.setInt(host, 2)
        lastTap.setLong(host, System.currentTimeMillis())
        tap.invoke(host)
        val notice = page.javaClass.getDeclaredField("notice\$delegate").apply { isAccessible = true }
        fun message() = (notice.get(page) as androidx.compose.runtime.MutableState<String>).value
        expect(taps.getInt(host) == 3 && message() == "3", { "active About count missing" })
        lastTap.setLong(host, 0L)
        tap.invoke(host)
        expect(taps.getInt(host) == 0 && message().isEmpty(), { "slow tap retained old count" })
        host.close()
        tap.invoke(host)
        expect(message().isEmpty(), { "destroyed About host accepted taps" })
        expect(activity.container.childCount == 0 && !host.isOpen, { "closing left the About page on screen" })
    }

    check("About page hosts shared content and preserves generated library licenses and flavor actions") {
        val json = """{"libraries":[{"name":"Example","artifactVersion":"1.2","uniqueId":"example:a","licenses":["mit"]}],"licenses":{"mit":{"name":"MIT","url":"https://example.org/license","licenseContent":"Full license text"}}}"""
        val notices = com.fairuniversal.offlineotp.Activities.AboutPageHost.parseLibraryNotices(json)
        expect(notices.single().name == "Example 1.2", { "library version missing" })
        expect(notices.single().license == "MIT\n\nhttps://example.org/license\n\nFull license text", { "full license lost" })
        expect(com.fairuniversal.offlineotp.Activities.AboutPageHost.parseLibraryNotices("{}").isEmpty(),
            { "empty catalog invented dependencies" })
        val activity = AboutScreenActivity(json)
        val host = activity.host()
        val view = activity.container.getChildAt(0) as com.fairuniversal.offlineotp.ui.host.AboutScreenComposeView
        expect(view.libraries == notices + com.fairuniversal.offlineotp.ui.vault.AboutLibraries.interFont,
            { "generated metadata not passed to common UI, or the bundled typeface notice missing" })
        expect(AboutFlavorLinks.extras().size == 2, { "F-Droid donations missing" })
        host.close()
        expect(activity.container.childCount == 0, { "closing left the About page on screen" })
        host.open()
        expect(activity.container.childCount == 1 && host.isOpen, { "the page did not come back" })
        // A locked or finishing frame closes the page with it; opening again is a no-op afterwards.
        host.close()
        expect(activity.container.childCount == 0, { "the closed page stayed on screen" })
    }

    check("import confirmations are dismissed on lock and reject a reopened session") {
        val fixture = SettingsFixture()
        val activity = MainActivity()
        val adapter = SandboxHarness(fixture.context)
        MainActivity::class.java.getDeclaredField("adapter").apply { isAccessible = true }.set(activity, adapter.controller)
        val activeDialogField = MainActivity::class.java.getDeclaredField("activeImportDialog").apply { isAccessible = true }
        val show = findHostMethod("showDuplicateIssuerConfirmation",
            Entry::class.java, String::class.java).apply { isAccessible = true }
        val lockUi = MainActivity::class.java.getDeclaredMethod("onVaultLocked").apply { isAccessible = true }
        fun confirmOf(host: com.fairuniversal.offlineotp.ui.host.ComposeDialogHost): () -> Unit {
            @Suppress("UNCHECKED_CAST")
            return host.javaClass.getDeclaredField("onConfirm").apply { isAccessible = true }.get(host) as () -> Unit
        }
        val key = SecretKeySpec(ByteArray(32) { 7 }, "AES")
        val firstUnlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, firstUnlock.generation) is SessionCommandResult.Applied, { "unlock" })
        adapter.encryptionKey = key
        try {
            val stale = Entry("otpauth://totp/alice?secret=JBSWY3DPEHPK3PXP&issuer=Example")
            show.invokeFor(activity, stale, "Example")
            val staleDialog = activeDialogField.get(activity) as? com.fairuniversal.offlineotp.ui.host.DeleteConfirmationComposeView
                ?: throw AssertionError("no confirmation")
            VaultSession.lock()
            val reopen = VaultSession.beginUnlock()
            expect(VaultSession.activate(key, reopen.generation) is SessionCommandResult.Applied, { "reopen" })
            confirmOf(staleDialog).invoke()
            expect(stale.getSecret() == null && adapter.getEntries().isEmpty(),
                { "a confirmation from an older session must not insert an entry" })
            staleDialog.dismiss()

            val pending = Entry("otpauth://totp/bob?secret=JBSWY3DPEHPK3PXP&issuer=Example")
            show.invokeFor(activity, pending, "Example")
            val pendingDialog = activeDialogField.get(activity) as? com.fairuniversal.offlineotp.ui.host.DeleteConfirmationComposeView
                ?: throw AssertionError("no second confirmation")
            lockUi.invoke(activity)
            expect(pending.getSecret() == null && pendingDialog.dismissals > 0,
                { "lock cleanup must wipe and dismiss the pending import" })
            confirmOf(pendingDialog).invoke()
            expect(adapter.getEntries().isEmpty(), { "a dismissed confirmation must stay inert" })
        } finally {
            adapter.lockEntries()
            VaultSession.lock()
        }
    }

    check("Google export QR batches reject mixing and wipe confirmations on lock or cancel") {
        val fixture = SettingsFixture()
        val activity = MainActivity()
        val adapter = SandboxHarness(fixture.context)
        MainActivity::class.java.getDeclaredField("adapter").apply { isAccessible = true }.set(activity, adapter.controller)
        val add = findHostMethod("addQRCode", String::class.java, Boolean::class.javaPrimitiveType!!).apply { isAccessible = true }
        val lockUi = MainActivity::class.java.getDeclaredMethod("onVaultLocked").apply { isAccessible = true }
        val collectorField = MainActivity::class.java.getDeclaredField("migrationCollector").apply { isAccessible = true }
        val pendingField = MainActivity::class.java.getDeclaredField("pendingMigrationImport").apply { isAccessible = true }
        val firstPart = "otpauth-migration://offline?data=CiIKCkhlbGxvId6tvu8SBWFsaWNlGgdFeGFtcGxlIAEoATACEAIYAiAAKLlg"
        val secondPart = "otpauth-migration://offline?data=CioKFDEyMzQ1Njc4OTAxMjM0NTY3ODkwEgNib2IaB0V4YW1wbGUgASgBMAIQAhgCIAEouWA%3D"
        val wrongPart = "otpauth-migration://offline?data=CioKFDEyMzQ1Njc4OTAxMjM0NTY3ODkwEgNib2IaB0V4YW1wbGUgASgBMAIQAhgCIAEoAw%3D%3D"
        val key = SecretKeySpec(ByteArray(32) { 7 }, "AES")
        val firstUnlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, firstUnlock.generation) is SessionCommandResult.Applied, { "unlock" })
        adapter.encryptionKey = key
        try {
            add.invokeFor(activity, firstPart, true)
            val collector = collectorField.get(activity) as MigrationBatchCollector
            expect(collector.received == 1 && collector.expected == 2 && collector.allowAdditional,
                { "the first part did not start a batch with its issuer choice" })
            val dialogField = MainActivity::class.java.getDeclaredField("activeMigrationDialog").apply { isAccessible = true }
            val oldProgress = dialogField.get(activity) as com.fairuniversal.offlineotp.ui.host.SingleChoiceSelectionComposeView
            add.invokeFor(activity, firstPart, false)
            add.invokeFor(activity, wrongPart, false)
            expect(collector.received == 1 && collector.allowAdditional,
                { "duplicate or foreign QR changed the batch policy or contents" })
            add.invokeFor(activity, secondPart, false)
            expect(collectorField.get(activity) == null, { "complete batch was not transferred" })
            val pending = pendingField.get(activity) as PendingMigrationImport
            expect(pending.allowAdditional, { "completion did not retain the first-code policy" })
            val field = PendingMigrationImport::class.java.getDeclaredField("owned").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val entries = ArrayList(field.get(pending) as ArrayList<Entry>)
            expect(entries.map { it.getLabel() } == listOf("alice", "bob"), { "batch order or labels changed" })
            val confirmation = dialogField.get(activity) as com.fairuniversal.offlineotp.ui.host.DeleteConfirmationComposeView
            val oldDismiss = oldProgress.javaClass.getDeclaredField("onDismiss").apply { isAccessible = true }.get(oldProgress) as () -> Unit
            oldDismiss()
            expect(entries.all { it.getSecret() != null }, { "an old progress dismissal cleared a newer confirmation" })
            VaultSession.lock()
            lockUi.invoke(activity)
            expect(entries.all { it.getSecret() == null } && confirmation.dismissals > 0,
                { "lock did not clear the confirmation" })
            val reopen = VaultSession.beginUnlock()
            expect(VaultSession.activate(key, reopen.generation) is SessionCommandResult.Applied, { "reopen" })
            adapter.encryptionKey = key
            val confirm = confirmation.javaClass.getDeclaredField("onConfirm").apply { isAccessible = true }.get(confirmation) as () -> Unit
            confirm()
            expect(adapter.getEntries().isEmpty(), { "stale confirmation inserted accounts" })

            add.invokeFor(activity, firstPart, false)
            val cancelled = collectorField.get(activity) as MigrationBatchCollector
            val partsField = MigrationBatchCollector::class.java.getDeclaredField("parts").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val parts = partsField.get(cancelled) as Map<Int, MigrationPayload>
            val part = parts.values.single()
            val ownedField = MigrationPayload::class.java.getDeclaredField("owned").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val secretOwner = (ownedField.get(part) as ArrayList<ValidatedOtp>).single()
            val progress = dialogField.get(activity) as com.fairuniversal.offlineotp.ui.host.SingleChoiceSelectionComposeView
            progress.dismiss()
            expect(collectorField.get(activity) == null, { "cancel left the batch attached" })
            val wiped = try { secretOwner.copySecret(); false } catch (_: IllegalStateException) { true }
            expect(wiped, { "cancel did not close the buffered secret" })
        } finally {
            adapter.lockEntries()
            VaultSession.lock()
        }
    }

    check("batch import skips duplicates and rolls back rejected or invalid writes") {
        val emptyFiles = java.nio.file.Files.createTempDirectory("offlineotp-batch-test").toFile()
        val fixture = SettingsFixture(object : SettingsContext() {
            override fun getFilesDir(): File = emptyFiles
        })
        val adapter = SandboxHarness(fixture.context)
        val list = AndroidVaultController::class.java.getDeclaredField("entries").apply { isAccessible = true }
            .get(adapter.controller) as EntryList
        val existing = Entry("otpauth://totp/alice?secret=JBSWY3DPEHPK3PXP&issuer=Example")
        list.addEntry(existing)
        val key = SecretKeySpec(ByteArray(32) { 5 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        adapter.encryptionKey = key
        try {
            val duplicate = Entry("otpauth://totp/alice?secret=JBSWY3DPEHPK3PXP&issuer=Example")
            val result = withPoisonedTransaction { adapter.importEntries(arrayListOf(duplicate)) }
            expect(result?.added == 0 && result.skipped == 1 && duplicate.getSecret() == null,
                { "an identical account was not skipped and wiped" })
            expect(existing.getSecret() != null && list.getEntries().size == 1, { "existing account changed" })
            val valid = Entry("otpauth://totp/bob?secret=JBSWY3DPEHPK3PXP")
            val invalid = Entry("otpauth://totp/carol?secret=JBSWY3DPEHPK3PXP").also { it.destroy() }
            expectThrows(IllegalArgumentException::class.java) {
                withPoisonedTransaction { adapter.importEntries(arrayListOf(valid, invalid)) }
            }
            expect(valid.getSecret() == null && list.getEntries().size == 1,
                { "invalid input left a partial batch or an owned secret" })

            // An unreadable/missing vault rejects the write; the pending account must not appear.
            val unwritten = Entry("otpauth://totp/dave?secret=JBSWY3DPEHPK3PXP")
            expect(adapter.importEntries(arrayListOf(unwritten)) == null, { "missing vault reported success" })
            expect(unwritten.getSecret() == null && existing.getSecret() != null && list.getEntries().size == 1,
                { "a rejected vault write left a partial import or destroyed an existing account" })
        } finally {
            adapter.lockEntries()
            VaultSession.lock()
            emptyFiles.deleteRecursively()
        }
    }

    check("the adapter keeps a live search across entry refreshes") {
        val fixture = SettingsFixture()
        val adapter = SandboxHarness(fixture.context)
        val field = AndroidVaultController::class.java.getDeclaredField("entries").apply { isAccessible = true }
        val entries = field.get(adapter.controller) as EntryList
        val first = Entry(Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, "", "alice-work",
            TokenCalculator.HashAlgorithm.SHA1)
        val second = Entry(Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, "", "alice-home",
            TokenCalculator.HashAlgorithm.SHA1)
        val third = Entry(Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, "", "bob",
            TokenCalculator.HashAlgorithm.SHA1)
        entries.addEntry(first)
        entries.addEntry(second)
        entries.addEntry(third)
        val key = SecretKeySpec(ByteArray(32) { 7 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        adapter.encryptionKey = key
        try {
            adapter.controller.refreshSearch()
            expect(adapter.getItemCount() == 3, { "the initial projection" })
            adapter.setSearchQuery("alice")
            expect(adapter.getItemCount() == 2, { "search must include both matching entries" })
            adapter.controller.refreshSearch()
            expect(adapter.getItemCount() == 2, { "refresh must not discard the active search" })
            third.setLabel("alice-new")
            expect(adapter.getItemCount() == 2, { "an entry change must rerun the active search" })
            adapter.setSearchQuery("")
            expect(adapter.getItemCount() == 3, { "clearing search must restore every entry" })
        } finally {
            adapter.lockEntries()
            VaultSession.lock()
        }
    }

    check("Compose issuer artwork caches bounded named assets without recycling live images") {
        val fixture = SettingsFixture()
        val reads = ArrayList<String>()
        val cache = com.fairuniversal.offlineotp.View.AndroidIssuerArtwork(fixture.context, capacity = 2) { asset ->
            reads.add(asset.name)
            android.graphics.Bitmap.createBitmap(2, 2, android.graphics.Bitmap.Config.ARGB_8888)
        }
        expect(cache.load("Default") == null && cache.load("../unknown") == null && reads.isEmpty(),
            { "default/unknown artwork should stay a shared letter tile" })
        val github = cache.load("GitHub")!!
        cache.load("Google")
        expect(cache.load("GitHub") === github, { "a token tick reloaded the same artwork" })
        cache.load("Amazon") // Google is least recently used.
        expect(cache.load("GitHub") === github, { "recent artwork was evicted" })
        cache.load("Google")
        expect(reads == listOf("GitHub", "Google", "Amazon", "Google"), { "cache did not honor its bound/LRU order" })
        expect(!github.isRecycled(), { "eviction invalidated a bitmap that a row may still use" })
        var failures = 0
        val broken = com.fairuniversal.offlineotp.View.AndroidIssuerArtwork(fixture.context) {
            failures++
            throw IllegalStateException("asset load failed")
        }
        expect(broken.load("GitHub") == null && broken.load("GitHub") == null && failures == 1,
            { "failed artwork was not cached as a fallback" })
        expectThrows(IllegalArgumentException::class.java) {
            com.fairuniversal.offlineotp.View.AndroidIssuerArtwork(fixture.context, capacity = 0)
        }
    }

    check("Android SSHBoss read uses the shared form with retry and secret cleanup") {
        val fixture = SettingsFixture()
        val activity = MainActivity()
        val view = com.fairuniversal.offlineotp.ui.vault.VaultViewHost(com.fairuniversal.offlineotp.ui.vault.VaultStrings.English, com.fairuniversal.offlineotp.ui.vault.VaultActions())
        MainActivity::class.java.getDeclaredField("composeVaultView").apply { isAccessible = true }.set(activity, view)
        val prompt = findHostMethod("promptSshBossSecret", ByteArray::class.java,
            INT_TYPE, Function1::class.java).apply { isAccessible = true }
        val getter = view.javaClass.getDeclaredMethod("getSshBossRead").apply { isAccessible = true }
        val key = SecretKeySpec(ByteArray(32) { 4 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        try {
            val bytes = byteArrayOf(1, 2, 3)
            var calls = 0
            val selection = Any()
            val callback: (String) -> Unit = { value ->
                calls++
                if (value != "right") throw IllegalArgumentException("invalid secret")
                view.showSshBossImport(selection, listOf("Session"), {}) { null }
            }
            prompt.invokeFor(activity, bytes, R.string.sshboss_backup_password, callback)
            val request = requireNotNull(getter.invoke(view))
            @Suppress("UNCHECKED_CAST")
            val submit = request.javaClass.getDeclaredField("submit").apply { isAccessible = true }.get(request)
                as (String) -> String?
            expect(submit("wrong") != null && bytes.contentEquals(byteArrayOf(1, 2, 3)), { "failed read lost retry data" })
            expect(submit("right") == null, { "correct secret failed" })
            expect(bytes.all { it == 0.toByte() } && view.ownsSshBossImport(selection), { "transition did not release bytes or preserve next stage" })
            expect(submit("late") != null && calls == 2, { "old reader retained authority" })
            val master = byteArrayOf(4, 5)
            prompt.invokeFor(activity, master, R.string.sshboss_master_key_prompt, callback)
            expect(getter.invoke(view) != null, { "master-key prompt not shared" })
            view.clearEntryEditor()
            expect(master.all { it == 0.toByte() }, { "cancel retained master-key source" })
            val locked = byteArrayOf(6, 7)
            prompt.invokeFor(activity, locked, R.string.sshboss_backup_password, callback)
            val pending = requireNotNull(getter.invoke(view))
            @Suppress("UNCHECKED_CAST")
            val stale = pending.javaClass.getDeclaredField("submit").apply { isAccessible = true }.get(pending)
                as (String) -> String?
            VaultSession.lock()
            expect(stale("right") != null && calls == 2, { "locked reader decoded" })
            view.clear()
            expect(locked.all { it == 0.toByte() }, { "host close retained bytes" })
            val late = byteArrayOf(8)
            prompt.invokeFor(activity, late, R.string.sshboss_backup_password, callback)
            expect(late[0] == 0.toByte(), { "late prompt retained bytes" })
        } finally { view.clear(); VaultSession.lock() }
    }

    check("Android SSHBoss import shares selection and releases staged secrets on dismissal and lock") {
        val fixture = SettingsFixture()
        val activity = MainActivity()
        val controller = SandboxHarness(fixture.context).controller
        val view = com.fairuniversal.offlineotp.ui.vault.VaultViewHost(com.fairuniversal.offlineotp.ui.vault.VaultStrings.English, com.fairuniversal.offlineotp.ui.vault.VaultActions())
        MainActivity::class.java.getDeclaredField("adapter").apply { isAccessible = true }.set(activity, controller)
        MainActivity::class.java.getDeclaredField("composeVaultView").apply { isAccessible = true }.set(activity, view)
        val open = findHostMethod("finishSshBossImport", ArrayList::class.java, LONG_TYPE).apply { isAccessible = true }
        val getter = view.javaClass.getDeclaredMethod("getSshBossImport").apply { isAccessible = true }
        fun incoming() = arrayListOf(Entry.passwordFields("alice", "site", listOf("url" to "site", "username" to "alice", "password" to "secret")))
        val key = SecretKeySpec(ByteArray(32) { 5 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        controller.encryptionKey = key
        val generation = VaultSession.generation()
        try {
            val staged = incoming()
            open.invokeFor(activity, staged, generation)
            val request = requireNotNull(getter.invoke(view))
            @Suppress("UNCHECKED_CAST")
            val submit = request.javaClass.getDeclaredField("submit").apply { isAccessible = true }.get(request)
                as (Set<Int>) -> String?
            expect(submit(emptySet()) != null && submit(setOf(2)) != null, { "invalid selection accepted" })
            expect(submit(setOf(0)) != null, { "missing disk vault reported success" })
            expect(staged.single().getPasswordFields().value("password") == "secret", { "failed persistence consumed staged secrets" })
            val second = incoming()
            open.invokeFor(activity, second, generation)
            expect(staged.isEmpty(), { "replacing dialog retained secrets" })
            expect(submit(setOf(0)) != null, { "replaced callback retained authority" })
            view.clearEntryEditor()
            expect(second.isEmpty(), { "dismiss retained staged entries" })
            val third = incoming()
            open.invokeFor(activity, third, generation)
            val current = requireNotNull(getter.invoke(view))
            @Suppress("UNCHECKED_CAST")
            val currentSubmit = current.javaClass.getDeclaredField("submit").apply { isAccessible = true }.get(current)
                as (Set<Int>) -> String?
            VaultSession.lock()
            expect(currentSubmit(setOf(0)) != null, { "locked callback imported" })
            view.clear()
            expect(third.isEmpty() && getter.invoke(view) == null, { "closed host retained secrets" })
            val late = incoming()
            open.invokeFor(activity, late, generation)
            expect(late.isEmpty(), { "late import retained secrets" })
        } finally { view.clear(); controller.lockEntries(); VaultSession.lock() }
    }

    check("Android SSHBoss export uses the shared form and rejects stale or invalid submissions") {
        val fixture = SettingsFixture()
        val activity = MainActivity()
        val controller = SandboxHarness(fixture.context).controller
        val source = AndroidVaultController::class.java.getDeclaredField("entries").apply { isAccessible = true }
            .get(controller) as EntryList
        source.addEntry(Entry.passwordFields("alice", "site", listOf("url" to "site", "username" to "alice", "password" to "secret")))
        val view = com.fairuniversal.offlineotp.ui.vault.VaultViewHost(com.fairuniversal.offlineotp.ui.vault.VaultStrings.English, com.fairuniversal.offlineotp.ui.vault.VaultActions())
        MainActivity::class.java.getDeclaredField("adapter").apply { isAccessible = true }.set(activity, controller)
        MainActivity::class.java.getDeclaredField("composeVaultView").apply { isAccessible = true }.set(activity, view)
        val open = findHostMethod("chooseSshBossExport").apply { isAccessible = true }
        val getter = view.javaClass.getDeclaredMethod("getSshBossExport").apply { isAccessible = true }
        val key = SecretKeySpec(ByteArray(32) { 8 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        controller.encryptionKey = key
        try {
            open.invokeFor(activity)
            val request = requireNotNull(getter.invoke(view))
            @Suppress("UNCHECKED_CAST")
            val submit = request.javaClass.getDeclaredField("submit").apply { isAccessible = true }.get(request)
                as (Set<Int>, Boolean, String, String) -> String?
            expect(submit(emptySet(), true, "", "") != null, { "empty selection accepted" })
            expect(submit(setOf(2), true, "", "") != null, { "invalid index accepted" })
            expect(submit(setOf(0), false, "", "") != null, { "blank implicitly enabled plain text" })
            expect(submit(setOf(0), false, "a", "b") != null, { "mismatched confirmation accepted" })
            open.invokeFor(activity)
            expect(submit(setOf(0), true, "", "") != null, { "replaced request kept export authority" })
            view.clearEntryEditor()
            expect(submit(setOf(0), true, "", "") != null, { "dismissed request exported" })
            open.invokeFor(activity)
            val current = requireNotNull(getter.invoke(view))
            @Suppress("UNCHECKED_CAST")
            val currentSubmit = current.javaClass.getDeclaredField("submit").apply { isAccessible = true }.get(current)
                as (Set<Int>, Boolean, String, String) -> String?
            expect(currentSubmit(setOf(0), true, "", "") == null, { "explicit plain export failed" })
            // The staged payload is one shared owner now; `staged` is its only public state.
            val pending = MainActivity::class.java.getDeclaredField("sshBossExport").apply { isAccessible = true }
            val pendingOwner = pending.get(activity) as com.fairuniversal.offlineotp.ui.portable.PendingPlaintextExport
            expect(pendingOwner.staged, { "plain selection staged nothing" })
            val bytes = requireNotNull(pendingOwner.take()).bytes
            expect(!com.fairuniversal.offlineotp.Utilities.SshBossCredentials.isEncryptedVault(bytes), { "plain selection emitted encrypted bytes" })
            val importedDocument = com.fairuniversal.offlineotp.domain.SshBossInterchangeCodec()
                .importDocument(bytes.toString(Charsets.UTF_8))
            val imported = DatabaseHelper.stringToEntries(importedDocument)
            expect(imported.size == 1 && imported.single().isPassword() &&
                imported.single().getLabel() == "alice" &&
                imported.single().getPasswordFields().value("password") == "secret",
                { "wrong selection exported" })
            imported.forEach { it.destroy() }; bytes.fill(0); pendingOwner.clear()
            val removed = source.getEntries().single()
            source.removeEntry(0)
            expect(currentSubmit(setOf(0), true, "", "") != null, { "removed entry still exported" })
            removed.destroy()
            VaultSession.lock()
            expect(currentSubmit(setOf(0), true, "", "") != null, { "locked request exported" })
            view.clear()
            expect(getter.invoke(view) == null, { "closed host retained export state" })
        } finally { view.clear(); controller.lockEntries(); VaultSession.lock() }
    }

    check("MainActivity publishes Compose views and replaces them across session generations") {
        val fixture = SettingsFixture()
        val container = FrameLayout(fixture.context)
        val activity = object : MainActivity() {
            @Suppress("UNCHECKED_CAST")
            override fun <T : View> findViewById(id: Int): T? =
                if (id == R.id.cardList) container as T else null
        }
        activity.settings = fixture.settings
        val renderer = SandboxHarness(fixture.context)
        val controller = renderer.controller
        MainActivity::class.java.getDeclaredField("adapter").apply { isAccessible = true }.set(activity, controller)
        val publish = findHostMethod("publishComposeVault").apply { isAccessible = true }
        val viewField = MainActivity::class.java.getDeclaredField("composeVaultView").apply { isAccessible = true }
        val key = SecretKeySpec(ByteArray(32) { 9 }, "AES")
        try {
            val unlock = VaultSession.beginUnlock()
            expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
            controller.encryptionKey = key
            publish.invokeFor(activity)
            val first = viewField.get(activity)
            expect(first is com.fairuniversal.offlineotp.ui.vault.VaultViewHost, { "Activity did not create the vault host" })
            expect(container.childCount == 1 &&
                container.getChildAt(0) is androidx.compose.ui.platform.ComposeView,
                { "Activity did not mount a ComposeView" })
            publish.invokeFor(activity)
            expect(viewField.get(activity) === first, { "a token tick rebuilt the Compose view" })
            controller.lockEntries()
            publish.invokeFor(activity)
            expect(viewField.get(activity) == null, { "locked Activity retained its view" })
            val reopen = VaultSession.beginUnlock()
            expect(VaultSession.activate(key, reopen.generation) is SessionCommandResult.Applied, { "reopen" })
            controller.encryptionKey = key
            publish.invokeFor(activity)
            expect(viewField.get(activity) != null && viewField.get(activity) !== first,
                { "new session reused a terminated Compose host" })
        } finally {
            controller.lockEntries()
            publish.invokeFor(activity)
            VaultSession.lock()
        }
    }

    check("Android OTP and note Edit use the shared form and reject stale editor saves") {
        val fixture = SettingsFixture()
        fixture.seed(R.string.settings_key_tap_single, "nothing")
        fixture.seed(R.string.settings_key_tap_double, "nothing")
        val controller = SandboxHarness(fixture.context).controller
        val source = AndroidVaultController::class.java.getDeclaredField("entries").apply { isAccessible = true }
            .get(controller) as EntryList
        val note = Entry(Entry.OTPType.NOTE, "full note body", "", "note").apply { setDetailsVisible(true) }
        val key = SecretKeySpec(ByteArray(32) { 7 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        controller.encryptionKey = key; source.addEntry(note)
        controller.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.NOTES)
        controller.setSearchQuery("")
        val strings = com.fairuniversal.offlineotp.ui.vault.VaultStrings.English
        val view = com.fairuniversal.offlineotp.ui.vault.VaultViewHost(strings,
            com.fairuniversal.offlineotp.ui.vault.VaultActions())
        controller.attachComposeEditor(view)
        try {
            val frame = controller.composeFrame(60_000L, strings)!!
            view.render(frame.state)
            val getter = view.javaClass.getDeclaredMethod("getEditor").apply { isAccessible = true }
            expect(controller.openSharedCreation(Entry.OTPType.NOTE), { "shared creation rejected" })
            val creation = getter.invoke(view)!!
            expect(creation.javaClass.getDeclaredField("editing").apply { isAccessible = true }.get(creation) == false,
                { "creation opened edit-only form" })
            @Suppress("UNCHECKED_CAST")
            val add = creation.javaClass.getDeclaredField("submit").apply { isAccessible = true }.get(creation)
                as (com.fairuniversal.offlineotp.ui.vault.ManualEntryInput) -> String?
            @Suppress("UNCHECKED_CAST")
            val addPasswordFromShared = creation.javaClass.getDeclaredField("onPasswordSubmit").apply { isAccessible = true }.get(creation)
                as? (com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput) -> String?
            expect(addPasswordFromShared != null, { "shared creation missing password switcher callback" })
            @Suppress("UNCHECKED_CAST")
            val addEmailFromShared = creation.javaClass.getDeclaredField("onEmailSubmit").apply { isAccessible = true }.get(creation)
                as? (com.fairuniversal.offlineotp.ui.vault.EmailEntryInput) -> String?
            expect(addEmailFromShared != null, { "shared creation missing email switcher callback" })
            expect(addPasswordFromShared!!(com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput(issuer = "Site", password = "")) != null,
                { "blank password accepted in shared creation" })
            val draft = com.fairuniversal.offlineotp.ui.vault.ManualEntryInput(type = Entry.OTPType.NOTE, label = "new", secret = "new body")
            expect(add(draft) != null, { "missing vault reported creation success" })
            expect(source.getEntries().size == 1, { "failed creation adopted a draft" })
            view.clearEntryEditor()
            expect(add(draft) != null, { "dismissed creation retained authority" })
            expect(addPasswordFromShared(com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput(issuer = "Site", password = "pw")) != null,
                { "dismissed creation retained password authority" })
            val pwCreateGetter = view.javaClass.getDeclaredMethod("getPasswordCreation").apply { isAccessible = true }
            expect(controller.openPasswordCreation(), { "direct password creation rejected" })
            val pwCreate = pwCreateGetter.invoke(view)!!
            @Suppress("UNCHECKED_CAST")
            val submitPwCreate = pwCreate.javaClass.getDeclaredField("submit").apply { isAccessible = true }.get(pwCreate)
                as (com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput) -> String?
            expect(submitPwCreate(com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput(issuer = "Site", password = "")) != null,
                { "direct password creation accepted blank password" })
            view.clearEntryEditor()
            expect(submitPwCreate(com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput(issuer = "Site", password = "pw")) != null,
                { "dismissed direct password creation retained authority" })
            expect(frame.perform(note.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.EDIT), { "shared edit rejected" })
            val editor = getter.invoke(view)!!
            val initial = editor.javaClass.getDeclaredField("initial").apply { isAccessible = true }.get(editor)
                as com.fairuniversal.offlineotp.ui.vault.ManualEntryInput
            expect(initial.secret == "full note body", { "shared note editor did not preload body" })
            @Suppress("UNCHECKED_CAST")
            val submit = editor.javaClass.getDeclaredField("submit").apply { isAccessible = true }.get(editor)
                as (com.fairuniversal.offlineotp.ui.vault.ManualEntryInput) -> String?
            expect(submit(initial.copy(type = Entry.OTPType.TOTP)) != null, { "cross-category conversion allowed" })
            expect(note.getNote() == "full note body", { "invalid edit mutated original" })
            view.clearEntryEditor()
            expect(submit(initial.copy(secret = "dismissed write")) != null, { "dismissed editor retained authority" })
            expect(frame.perform(note.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.EDIT), { "reopen editor" })
            controller.lockEntries()
            expect(getter.invoke(view) == null, { "lock retained editor credentials" })
            expect(submit(initial.copy(secret = "late write")) != null, { "stale editor retained write authority" })
        } finally { view.clear(); controller.lockEntries(); VaultSession.lock() }
    }

    // The native Dialogs.ManualEntryDialog these assertions used to drive is gone, and its views with
    // it; ManualEntryInput is the model the shared editors read, so the rule is asserted on the model.
    check("the shared entry form seeds notes, keys and seeds without a view tree") {
        val note = Entry(Entry.OTPType.NOTE, "full note body", "", "note")
        val noteDraft = com.fairuniversal.offlineotp.ui.vault.ManualEntryInput.forEntryEdit(note)
        expect(noteDraft.type == Entry.OTPType.NOTE, { "NOTE edit form lost its kind" })
        expect(noteDraft.secret == "full note body", { "NOTE edit form did not seed the body" })

        val keyEntry = Entry.sshKey("public-key", "private-key", "host", "Key",
            SshConnection.of("edge.example", 2222, "alice", "s3cret"))
        val keyDraft = com.fairuniversal.offlineotp.ui.vault.ManualEntryInput.forEntryEdit(keyEntry)
        expect(keyDraft.type == Entry.OTPType.SSH_KEY, { "SSH edit form lost its kind" })
        expect(keyDraft.publicKey == "public-key", { "SSH edit form did not seed the public key" })
        expect(keyDraft.sshHost == "edge.example" && keyDraft.sshPort == "2222" && keyDraft.sshUser == "alice",
            { "SSH edit form did not seed the connection" })
        expect(keyDraft.secret.isEmpty() && keyDraft.sshPassword.isEmpty(),
            { "SSH edit form preloaded the private key or its password" })

        // Metadata-only seeding is what a creation form gets: it must never carry a stored secret.
        expect(com.fairuniversal.offlineotp.ui.vault.ManualEntryInput.fromEntry(note).secret.isEmpty() &&
            com.fairuniversal.offlineotp.ui.vault.ManualEntryInput.fromEntry(keyEntry).publicKey.isEmpty(),
            { "the creation form was seeded from a stored secret" })

        val otp = Entry(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", "issuer", "label")
        val seedDraft = com.fairuniversal.offlineotp.ui.vault.ManualEntryInput.forEntryEdit(otp)
        expect(seedDraft.secret.isNotEmpty(), { "the OTP edit form did not seed the seed it already holds" })
        expect(seedDraft.build(otp).getSecretEncoded() == otp.getSecretEncoded(),
            { "saving the seeded OTP edit changed the stored seed" })

        // A blank note body on edit keeps the stored body; every other blank field keeps its stored value.
        val kept = com.fairuniversal.offlineotp.ui.vault.ManualEntryInput(type = Entry.OTPType.NOTE, label = "note")
            .build(note)
        expect(kept.getNote() == "full note body", { "a blank edit blanked the stored note body" })
        val keptKey = com.fairuniversal.offlineotp.ui.vault.ManualEntryInput(type = Entry.OTPType.SSH_KEY, label = "Key")
            .build(keyEntry)
        expect(keptKey.getSshKeys().privateKey == "private-key",
            { "a blank edit blanked the stored SSH key" })

        // The form refuses what the native one refused, before anything reaches the vault.
        expectThrows(IllegalArgumentException::class.java) {
            com.fairuniversal.offlineotp.ui.vault.ManualEntryInput(type = Entry.OTPType.TOTP, secret = "X")
                .build(note)
        }
        expectThrows(IllegalArgumentException::class.java) {
            com.fairuniversal.offlineotp.ui.vault.ManualEntryInput(type = Entry.OTPType.HOTP).build(otp)
        }
        expectThrows(IllegalArgumentException::class.java) {
            com.fairuniversal.offlineotp.ui.vault.ManualEntryInput(type = Entry.OTPType.TOTP, clearPin = true)
                .build(null)
        }

        // Dismissal wipes what the form held: one call, the one the shared dialog makes.
        val filled = com.fairuniversal.offlineotp.ui.vault.ManualEntryInput(
            type = Entry.OTPType.SSH_KEY, secret = "s", pin = "1234", publicKey = "p",
            sshPassword = "pw", hiddenLabel = "h", clearPin = true)
        val wiped = filled.withoutSecrets()
        expect(wiped.secret.isEmpty() && wiped.pin.isEmpty() && wiped.publicKey.isEmpty() &&
            wiped.sshPassword.isEmpty() && wiped.hiddenLabel.isEmpty(), { "dismissal left a secret in the form" })
        expect(!wiped.clearPin, { "dismissal left a removal request in the form" })
    }

    check("Android Keys and Password Edit share desktop forms and stale callbacks cannot save") {
        val fixture = SettingsFixture()
        val controller = SandboxHarness(fixture.context).controller
        val source = AndroidVaultController::class.java.getDeclaredField("entries").apply { isAccessible = true }
            .get(controller) as EntryList
        val password = Entry.passwordFields("alice", "site", listOf("url" to "site", "username" to "alice", "password" to "keep", "notes" to "preserve"))
        val keyEntry = Entry.sshKey("public", "private", "host", "Key", SshConnection.of("host", 22, "alice", "keep"))
        password.setDetailsVisible(true); keyEntry.setDetailsVisible(true)
        val key = SecretKeySpec(ByteArray(32) { 7 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        controller.encryptionKey = key; source.addEntry(password); source.addEntry(keyEntry)
        val strings = com.fairuniversal.offlineotp.ui.vault.VaultStrings.English
        val view = com.fairuniversal.offlineotp.ui.vault.VaultViewHost(strings,
            com.fairuniversal.offlineotp.ui.vault.VaultActions())
        controller.attachComposeEditor(view)
        try {
            controller.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.SSH_KEYS)
            controller.setSearchQuery("")
            val keys = controller.composeFrame(60_000L, strings)!!
            expect(keys.perform(keyEntry.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.EDIT), { "Keys Edit did not open shared form" })
            val manual = view.javaClass.getDeclaredMethod("getEditor").apply { isAccessible = true }.invoke(view)
            expect(manual != null, { "no key editor" })
            controller.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.PASSWORDS)
            val frame = controller.composeFrame(60_000L, strings)!!
            expect(frame.perform(password.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.EDIT), { "Password Edit did not open shared form" })
            val getter = view.javaClass.getDeclaredMethod("getPasswordEditor").apply { isAccessible = true }
            val editor = getter.invoke(view)!!
            val initial = editor.javaClass.getDeclaredField("initial").apply { isAccessible = true }.get(editor)
                as com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput
            expect(initial.password.isEmpty(), { "stored password preloaded" })
            expect(initial.username == "alice", { "wrong entry seeded" })
            @Suppress("UNCHECKED_CAST")
            val submit = editor.javaClass.getDeclaredField("submit").apply { isAccessible = true }.get(editor)
                as (com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput) -> String?
            expect(submit(initial.copy(password = "changed")) != null, { "missing disk vault reported success" })
            expect(password.getPasswordFields().value("password") == "keep", { "failed write changed original" })
            view.clearEntryEditor()
            expect(submit(initial.copy(password = "late")) != null, { "dismissed form still has authority" })
            expect(frame.perform(password.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.EDIT), { "cannot reopen" })
            controller.lockEntries()
            expect(getter.invoke(view) == null, { "lock retained password editor" })
            expect(submit(initial) != null, { "locked callback saved" })
        } finally { view.clear(); controller.lockEntries(); VaultSession.lock() }
    }

    check("Android copies a hidden OTP without revealing either current or previous token") {
        val clipboard = ClipboardManager()
        val fixture = SettingsFixture(object : SettingsContext() {
            override fun getSystemService(name: String): Any? =
                if (name == Context.CLIPBOARD_SERVICE) clipboard else null
        })
        fixture.seed(R.string.settings_key_tap_single, "nothing")
        fixture.seed(R.string.settings_key_tap_double, "nothing")
        val controller = SandboxHarness(fixture.context).controller
        val source = AndroidVaultController::class.java.getDeclaredField("entries").apply { isAccessible = true }
            .get(controller) as EntryList
        val entry = Entry(Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, "", "test",
            TokenCalculator.HashAlgorithm.SHA1).apply { setDetailsVisible(true); updateOTP(false) }
        val key = SecretKeySpec(ByteArray(32) { 7 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        controller.encryptionKey = key; source.addEntry(entry)
        controller.setSearchQuery("")
        val strings = com.fairuniversal.offlineotp.ui.vault.VaultStrings.English
        try {
            val initial = controller.composeFrame(System.currentTimeMillis(), strings)!!
            expect(initial.state.cards.single().previousToken != null, { "previous token is not enabled by default" })
            initial.perform(entry.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.TOGGLE_REVEAL)
            val hidden = controller.composeFrame(System.currentTimeMillis(), strings)!!
            expect(hidden.state.cards.single().copyable && !hidden.state.cards.single().tokenVisible, { "hidden OTP not copyable" })
            expect(hidden.perform(entry.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.COPY), { "copy dispatch rejected" })
            // No disk vault exists in this fixture: failed usage persistence must not publish.
            expect(clipboard.clips.isEmpty(), { "clipboard published despite failed usage save" })
            expect(!controller.composeFrame(System.currentTimeMillis(), strings)!!.state.cards.single().revealed,
                { "copy revealed OTP on screen" })
        } finally { controller.lockEntries(); VaultSession.lock() }
    }

    check("Android explicit Hide and Reveal ignore tap preference without advancing HOTP") {
        for (tap in listOf("nothing", "reveal")) {
            val fixture = SettingsFixture()
            fixture.seed(R.string.settings_key_tap_single, tap)
            fixture.seed(R.string.settings_key_tap_double, "nothing")
            val adapter = SandboxHarness(fixture.context)
            val controller = adapter.controller
            val source = AndroidVaultController::class.java.getDeclaredField("entries").apply { isAccessible = true }
                .get(controller) as EntryList
            val hotp = Entry(Entry.OTPType.HOTP, ENTRY_SEED, 42L, 6, "", "counter",
                TokenCalculator.HashAlgorithm.SHA1).apply { setDetailsVisible(true); setVisible(true) }
            val note = Entry(Entry.OTPType.NOTE, "private body", "", "note").apply { setDetailsVisible(true) }
            val key = SecretKeySpec(ByteArray(32) { 7 }, "AES")
            val unlock = VaultSession.beginUnlock()
            expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
            controller.encryptionKey = key
            source.addEntry(hotp); source.addEntry(note)
            val command = com.fairuniversal.offlineotp.View.AndroidCardCommand.TOGGLE_REVEAL
            val strings = com.fairuniversal.offlineotp.ui.vault.VaultStrings.English
            try {
                for (entry in listOf(hotp, note)) {
                    controller.setCategory(if (entry === note) com.fairuniversal.offlineotp.View.EntryListPresentation.Category.NOTES else com.fairuniversal.offlineotp.View.EntryListPresentation.Category.OTP)
                    controller.setSearchQuery("")
                    val initial = controller.composeFrame(60_000L, strings)!!
                    expect(initial.state.cards.single().revealed, { "initial visibility" })
                    expect(initial.perform(entry.getListId(), command), { "hide rejected" })
                    val hidden = controller.composeFrame(60_000L, strings)!!
                    expect(!hidden.state.cards.single().revealed && hidden.state.cards.single().revealedContent == null,
                        { "explicit Hide was ignored for $tap" })
                    expect(entry.areDetailsVisible(), { "Hide changed persistent privacy" })
                    expect(hidden.perform(entry.getListId(), command), { "reveal rejected" })
                    expect(controller.composeFrame(60_000L, strings)!!.state.cards.single().revealed, { "Reveal failed" })
                    expect(hotp.getCounter() == 42L, { "visibility advanced HOTP" })
                }
                val stale = controller.composeFrame(60_000L, strings)!!
                val staleId = note.getListId()
                controller.lockEntries()
                expect(!stale.perform(staleId, command), { "locked frame changed reveal state" })
            } finally { controller.lockEntries(); VaultSession.lock() }
        }
    }

    check("Android shared frames preserve projection and reject stale card commands") {
        val fixture = SettingsFixture()
        val adapter = SandboxHarness(fixture.context)
        val controller = adapter.controller
        val field = AndroidVaultController::class.java.getDeclaredField("entries").apply { isAccessible = true }
        val source = field.get(controller) as EntryList
        val first = Entry(Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, "Bank", "alice",
            TokenCalculator.HashAlgorithm.SHA1)
        val second = Entry(Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, "Bank", "bob",
            TokenCalculator.HashAlgorithm.SHA1)
        val strings = com.fairuniversal.offlineotp.ui.vault.VaultStrings.English
        val copy = com.fairuniversal.offlineotp.View.AndroidCardCommand.COPY
        val privacy = com.fairuniversal.offlineotp.View.AndroidCardCommand.PRIVACY
        val key = SecretKeySpec(ByteArray(32) { 7 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        controller.encryptionKey = key
        source.addEntry(first)
        source.addEntry(second)
        try {
            controller.setSearchQuery("alice")
            val frame = controller.composeFrame(1_000L, strings)!!
            expect(frame.state.cards.map { it.id } == listOf(first.getListId()), { "frame ignored async projection" })
            expect(frame.state.filter.query == "alice", { "frame lost search metadata" })
            expect(frame.state.cards.single().token == null,
                { "a concealed Android card retained protected details" })
            expect(!frame.perform(second.getListId(), privacy), { "a row absent from the frame gained authority" })
            first.setDetailsVisible(false)
            expect(!frame.perform(first.getListId(), copy), { "hidden entry could be copied" })
            first.setDetailsVisible(true)
            first.setVisible(true)
            fixture.seed(R.string.settings_key_split_group_size, "2")
            fixture.store.edit()
                .putBoolean(settingsKey(R.string.settings_key_hide_issuer), true)
                .putBoolean(settingsKey(R.string.settings_key_show_prev_token), false)
                .putBoolean(settingsKey(R.string.settings_key_show_individual_timeouts), false).commit()
            val styled = controller.composeFrame(60_000L, strings)!!.state.cards.single()
            expect(styled.title == "alice" && styled.issuer.isEmpty(), { "Hide issuer was ignored by Compose" })
            expect(styled.token == Tools.formatToken(first.getCurrentOTP(), 2), { "configured grouping drifted" })
            expect(styled.previousToken == null && !styled.showCountdown, { "hidden token adornments were still published" })
            fixture.store.edit()
                .putBoolean(settingsKey(R.string.settings_key_show_prev_token), true)
                .putBoolean(settingsKey(R.string.settings_key_show_individual_timeouts), true).commit()
            val enabled = controller.composeFrame(60_000L, strings)!!.state.cards.single()
            expect(enabled.previousToken != null && enabled.showCountdown, { "display toggles did not reach the frame" })
            first.setPeriod(45)
            expect(controller.composeFrame(61_000L, strings)!!.state.cards.single().customPeriodSeconds == 45,
                { "custom period was not published independently of remaining time" })
            first.setDetailsVisible(false)
            expect(controller.composeFrame(61_000L, strings)!!.state.cards.single().customPeriodSeconds == null,
                { "a concealed frame retained the custom period" })
            first.setDetailsVisible(true)
            first.setPeriod(30)
            fixture.seed(R.string.settings_key_card_layout, "full")
            fixture.seed(R.string.settings_key_label_display, "multiline")
            fixture.seed(R.string.settings_key_thumbnail_size, "48dp")
            fixture.store.edit().putInt(settingsKey(R.string.settings_key_label_size), 22).commit()
            val metrics = fixture.context.resources.displayMetrics
            val oldDensity = metrics.density
            try {
                metrics.density = 2f
                val appearance = controller.composeAppearance()
                expect(appearance.labelSizeSp == 22 && appearance.labelMaxLines == 10,
                    { "label preferences did not reach shared layout" })
                expect(appearance.codeBelowIdentity, { "Full layout did not stack the token" })
                expect(appearance.thumbnailSizeDp == 48f, { "thumbnail pixels were not converted back to dp" })
            } finally { metrics.density = oldDensity }
            // Replacing with the same stable id must not transfer old-frame authority.
            val replacement = Entry(Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, "Bank", "new",
                TokenCalculator.HashAlgorithm.SHA1)
            source.replaceEntry(0, replacement)
            expect(!frame.perform(first.getListId(), privacy), { "replaced entry inherited stale callback" })
            controller.lockEntries()
            expect(controller.composeFrame(1_000L, strings) == null, { "locked controller emitted a frame" })
            expect(!frame.perform(first.getListId(), privacy), { "locked frame kept command authority" })
        } finally {
            controller.lockEntries()
            first.destroy()
            second.destroy()
            VaultSession.lock()
        }
    }


    check("the retained task fragment starts, hands over and cancels the task") {
        val fragment = BackgroundTaskActivity.TaskFragment<String>()
        val task = RecordingTask()

        fragment.startTask(task)
        // The fragment hands the outcome to the registered callback.
        var delivered: String? = null
        fragment.setOutcomeCallback { outcome ->
            if (outcome is TaskOutcome.Value) delivered = outcome.value
        }
        awaitQueuedDelivery()
        drainMainThreadDeliveries()
        expect(task.started, { "the task was not started" })
        expect(delivered == "done", { "the outcome was not delivered: $delivered" })
        expect(!fragment.isCanceled(), { "a finished task must not be canceled" })

        // Cancelling a running task is what the activity does when the screen is locked.
        val running = BlockingRecordingTask()
        val second = BackgroundTaskActivity.TaskFragment<String>()
        second.startTask(running)
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!running.started && System.nanoTime() < deadline) Thread.sleep(10)
        expect(running.started, { "the task never started" })
        second.cancelTask()
        expect(running.canceled, { "the running task was not canceled" })
        expect(second.isCanceled(), { "the canceled fragment does not report the cancellation" })
    }

    check("token grouping terminates for non-positive chunks; entry hash follows content equality") {
        expect(Tools.formatToken("12345678", 0) == "12345678", { "chunk 0 must return the input" })
        expect(Tools.formatToken("12345678", -3) == "12345678", { "negative chunk must return the input" })
        expect(Tools.formatToken("12345678", 3) == "12 345 678", { Tools.formatToken("12345678", 3).toString() })
        expect(Tools.formatToken(null, 3) == null, { "null must stay null" })

        // Two entries built from the same seed text hold distinct arrays but equal content.
        val first = Entry(Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, "ACME", "label",
            TokenCalculator.HashAlgorithm.SHA1)
        val second = Entry(Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, "ACME", "label",
            TokenCalculator.HashAlgorithm.SHA1)
        expect(first == second, { "content-equal entries must be equal" })
        expect(first.hashCode() == second.hashCode(), { "equal entries must hash alike" })
    }

    check("a non-default Steam period survives JSON and URI round trips; defaults stay unchanged") {
        val steam = Entry(Entry.OTPType.STEAM, ENTRY_SEED, 60, TokenCalculator.STEAM_DEFAULT_DIGITS, "ACME", "steam",
            TokenCalculator.HashAlgorithm.SHA1)
        val json = steam.toJSON()
        expect(json.getInt("period") == 60, { "the Steam period was not serialized: $json" })
        val restored = Entry(json)
        expect(restored.getPeriod() == 60, { "the Steam period was lost on JSON restore: ${restored.getPeriod()}" })

        val uri = steam.toUriString()
        expect(uri.contains("period=60"), { "the Steam period is missing from the URI: $uri" })

        val defaultSteam = Entry(Entry.OTPType.STEAM, ENTRY_SEED, 30, TokenCalculator.STEAM_DEFAULT_DIGITS, "ACME", "steam",
            TokenCalculator.HashAlgorithm.SHA1)
        expect(!defaultSteam.toJSON().has("period"), { "a default Steam period must not be written" })
        expect(!defaultSteam.toUriString().contains("period="), { "a default Steam period must not be in the URI" })
    }

    check("the previous token is the one for the period before the current one; an empty mOTP PIN shows none") {
        val key = ascii("1234567890")
        val totp = Entry(Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, "ACME", "label",
            TokenCalculator.HashAlgorithm.SHA1)
        val before = System.currentTimeMillis() / 1000
        totp.updateOTP(true)
        val after = System.currentTimeMillis() / 1000
        // The previous token is the one for the period before the update's own time; the period
        // boundary may pass between the two clock reads, so either reading is accepted.
        fun prevAt(time: Long): String = Tools.formatTokenString(
            TokenCalculator.TOTP_RFC6238(key, 30, time, 6, TokenCalculator.HashAlgorithm.SHA1, -1), 6)
        val prev = totp.getPrevOTP()
        expect(prev == prevAt(before) || prev == prevAt(after), { "unexpected previous token: $prev" })
        expect(prev != totp.getCurrentOTP(), { "the previous token must differ from the current one" })

        val motp = Entry(Entry.OTPType.MOTP, ENTRY_SEED, 10, 6, "ACME", "motp",
            TokenCalculator.HashAlgorithm.SHA1)
        motp.updateOTP(true)
        expect(motp.getCurrentOTP() == "PINREQ", { "an empty PIN must show the placeholder: ${motp.getCurrentOTP()}" })
        expect(motp.getPrevOTP() == "", { "the placeholder must not be shown as a previous token: ${motp.getPrevOTP()}" })
    }

    check("TOTP and Steam tokens refresh after the wall clock moves backwards") {
        val key = ascii("1234567890")
        val totp = Entry(Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, "ACME", "label",
            TokenCalculator.HashAlgorithm.SHA1)
        expect(totp.updateOTPAt(300L, false), { "the initial future-step token was not calculated" })
        val futureToken = Tools.formatTokenString(
            TokenCalculator.TOTP_RFC6238(key, 30, 300L, 6, TokenCalculator.HashAlgorithm.SHA1, 0), 6)
        expect(totp.getCurrentOTP() == futureToken, { "the explicit TOTP time was not used" })
        expect(totp.updateOTPAt(60L, false), { "a backwards clock jump did not refresh the TOTP" })
        val rewoundToken = Tools.formatTokenString(
            TokenCalculator.TOTP_RFC6238(key, 30, 60L, 6, TokenCalculator.HashAlgorithm.SHA1, 0), 6)
        val rewoundPrevious = Tools.formatTokenString(
            TokenCalculator.TOTP_RFC6238(key, 30, 60L, 6, TokenCalculator.HashAlgorithm.SHA1, -1), 6)
        expect(totp.getCurrentOTP() == rewoundToken, { "the TOTP still shows its future-step token" })
        expect(totp.getPrevOTP() == rewoundPrevious, { "the previous TOTP was not recalculated after rewind" })
        expect(!totp.updateOTPAt(60L, false), { "the same time step should not recalculate repeatedly" })

        val steam = Entry(Entry.OTPType.STEAM, ENTRY_SEED, 30, TokenCalculator.STEAM_DEFAULT_DIGITS,
            "ACME", "steam", TokenCalculator.HashAlgorithm.SHA1)
        steam.updateOTPAt(300L, false)
        expect(steam.updateOTPAt(60L, false), { "a backwards clock jump did not refresh the Steam token" })
        expect(steam.getCurrentOTP() == TokenCalculator.TOTP_SteamAt(key, 30, 60L,
            TokenCalculator.STEAM_DEFAULT_DIGITS, TokenCalculator.HashAlgorithm.SHA1, 0),
            { "the Steam token still uses the future step" })
        expect(steam.getPrevOTP() == TokenCalculator.TOTP_SteamAt(key, 30, 60L,
            TokenCalculator.STEAM_DEFAULT_DIGITS, TokenCalculator.HashAlgorithm.SHA1, -1),
            { "the previous Steam token was not recalculated after rewind" })

        val replacement = ascii("new time-based secret")
        totp.setSecret(replacement)
        expect(totp.getCurrentOTP() == "", { "changing the secret left a cached OTP visible" })
        expect(totp.updateOTPAt(60L, false), { "changing the secret did not invalidate the cached time step" })
        expect(totp.getCurrentOTP() == Tools.formatTokenString(
            TokenCalculator.TOTP_RFC6238(replacement, 30, 60L, 6, TokenCalculator.HashAlgorithm.SHA1, 0), 6),
            { "the TOTP was not recalculated with the replacement secret" })

        val motpSeed = ascii("motp seed")
        val motp = Entry(Entry.OTPType.MOTP, "motp seed", "ACME", "motp")
        motp.setPin("1234")
        expect(motp.updateOTPAt(60L, false), { "the initial mOTP was not calculated" })
        motp.setPin("4321")
        expect(motp.getCurrentOTP() == "", { "changing the mOTP PIN left a cached OTP visible" })
        expect(motp.updateOTPAt(60L, false), { "changing the mOTP PIN did not invalidate the cached time step" })
        expect(motp.getCurrentOTP() == TokenCalculator.MOTP("4321", String(motpSeed), 60L, 0),
            { "the mOTP was not recalculated with the replacement PIN" })
    }

    check("mOTP refreshes on its 10-second step even when the stored period is 30") {
        val pin = "1234"
        val motpSeed = "motp seed"
        val motp = Entry(Entry.OTPType.MOTP, motpSeed, "ACME", "motp")
        expect(motp.getPeriod() == 30, { "an mOTP entry keeps the stored period 30: ${motp.getPeriod()}" })
        expect(motp.getTokenStepSeconds() == 10, { "mOTP must step every 10 seconds" })
        motp.setPin(pin)
        expect(motp.updateOTPAt(60L, false), { "the initial mOTP was not calculated" })
        expect(motp.getCurrentOTP() == TokenCalculator.MOTP(pin, motpSeed, 60L, 0),
            { "the mOTP at 60s is wrong: ${motp.getCurrentOTP()}" })
        expect(!motp.updateOTPAt(65L, false), { "mOTP recalculated inside its 10-second step" })
        expect(motp.updateOTPAt(70L, false), { "mOTP did not refresh at the 10-second boundary" })
        expect(motp.getCurrentOTP() == TokenCalculator.MOTP(pin, motpSeed, 70L, 0),
            { "the mOTP at 70s is wrong: ${motp.getCurrentOTP()}" })
        expect(motp.getPrevOTP() == TokenCalculator.MOTP(pin, motpSeed, 60L, 0),
            { "the previous mOTP at 70s should be the 60s token: ${motp.getPrevOTP()}" })
        expect(motp.updateOTPAt(95L, false), { "mOTP did not refresh after a skipped step" })
        expect(motp.getCurrentOTP() == TokenCalculator.MOTP(pin, motpSeed, 95L, 0),
            { "the mOTP at 95s is wrong: ${motp.getCurrentOTP()}" })
    }



    check("credential changes reject a too-short or unconfirmed password") {
        expect(!com.fairuniversal.offlineotp.Utilities.CredentialPolicy.canSaveCredentials(Constants.AuthMethod.PASSWORD,
                Constants.AUTH_MIN_PASSWORD_LENGTH, "abc", "abc"),
                { "a too-short password was accepted" })
        expect(com.fairuniversal.offlineotp.Utilities.CredentialPolicy.canSaveCredentials(Constants.AuthMethod.PASSWORD,
                Constants.AUTH_MIN_PASSWORD_LENGTH, "abcdefgh", "abcdefgh"),
                { "a valid password was rejected" })
        expect(!com.fairuniversal.offlineotp.Utilities.CredentialPolicy.canSaveCredentials(Constants.AuthMethod.PASSWORD,
                Constants.AUTH_MIN_PASSWORD_LENGTH, "abcdefgh", "abcdefg"),
                { "a mismatched confirmation was accepted" })
        expect(!com.fairuniversal.offlineotp.Utilities.CredentialPolicy.canSaveCredentials(Constants.AuthMethod.PASSWORD,
                Constants.AUTH_MIN_PASSWORD_LENGTH, "", ""),
                { "an empty password was accepted" })
        expect(com.fairuniversal.offlineotp.Utilities.CredentialPolicy.canSaveCredentials(Constants.AuthMethod.NONE, 0, "", ""),
                { "NONE must stay saveable without a credential" })
        expect(com.fairuniversal.offlineotp.Utilities.CredentialPolicy.canSaveCredentials(Constants.AuthMethod.DEVICE, 0, null, null),
                { "DEVICE must stay saveable without a credential" })
    }

    check("the counter dialog never offers a value the entry model rejects") {
        // InputPolicy.tokenParameters rejects negatives and Long.MAX_VALUE; the dialog's own guard
        // must agree, or the user gets an unexplained "could not save" after closing it.
        expect(EntryActionDialogs.isValidCounter("0"), { "counter 0 was rejected" })
        expect(EntryActionDialogs.isValidCounter("42"), { "counter 42 was rejected" })
        expect(!EntryActionDialogs.isValidCounter(Long.MAX_VALUE.toString()),
                { "Long.MAX_VALUE was accepted but the entry model rejects it" })
        expect(EntryActionDialogs.isValidCounter((Long.MAX_VALUE - 1).toString()),
                { "Long.MAX_VALUE - 1 was rejected" })
        expect(!EntryActionDialogs.isValidCounter("-1"), { "a negative counter was accepted" })
        expect(!EntryActionDialogs.isValidCounter(""), { "an empty counter was accepted" })
        expect(!EntryActionDialogs.isValidCounter("12a"), { "a malformed counter was accepted" })
        expect(!EntryActionDialogs.isValidCounter(Long.MIN_VALUE.toString()),
                { "Long.MIN_VALUE was accepted" })
    }

    check("a rejected edit leaves the live entry unchanged") {
        val entry = Entry(Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, "ACME", "label",
            TokenCalculator.HashAlgorithm.SHA1)
        entry.updateOTP(false)
        val previousToken = entry.getCurrentOTP()

        // 12 digits is outside InputPolicy's 1..9 range: the setters accept it, validate() does not.
        expectThrows(IllegalArgumentException::class.java) {
            entry.applyEdit { edited ->
                edited.setIssuer("Other", true)
                edited.setLabel("changed")
                edited.setDigits(12)
                edited.setPeriod(15)
            }
        }
        // Every applied value must be rolled back, or the card and the next vault write use them.
        expect(entry.getDigits() == 6, { "the rejected digits stayed on the entry: ${entry.getDigits()}" })
        expect(entry.getPeriod() == 30, { "the rejected period stayed on the entry: ${entry.getPeriod()}" })
        expect(entry.getIssuer() == "ACME", { "the rejected issuer stayed on the entry: ${entry.getIssuer()}" })
        expect(entry.getLabel() == "label", { "the rejected label stayed on the entry: ${entry.getLabel()}" })
        expect(previousToken != null && !previousToken.isNullOrEmpty(),
                { "the fixture produced no token before the failed edit" })
        entry.updateOTP(true)
        expect(!entry.getCurrentOTP().isNullOrEmpty(),
                { "the restored entry no longer produces tokens" })

        // An HOTP counter of Long.MAX_VALUE is rejected by the model for the same reason.
        val hotp = Entry(Entry.OTPType.HOTP, ENTRY_SEED, 42L, 6, "ACME", "hotp",
            TokenCalculator.HashAlgorithm.SHA1)
        expectThrows(IllegalArgumentException::class.java) {
            hotp.applyEdit { edited -> edited.setCounter(Long.MAX_VALUE) }
        }
        expect(hotp.getCounter() == 42L, { "the rejected counter stayed on the entry: ${hotp.getCounter()}" })

        // A valid edit is kept.
        entry.applyEdit { edited ->
            edited.setLabel("renamed")
            edited.setDigits(8)
        }
        expect(entry.getLabel() == "renamed" && entry.getDigits() == 8,
                { "a valid edit was not applied: ${entry.getLabel()}/${entry.getDigits()}" })
        entry.destroy()
        hotp.destroy()
    }

    check("thumbnail search ignores the default locale's case rules") {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            val names = listOf("Instagram", "GitHub", "Default")
            val shown = com.fairuniversal.offlineotp.ui.vault.filterThumbnailNames(names, "instagram")
            expect(shown == listOf("Instagram"),
                { "the Turkish default locale broke shared thumbnail search: $shown" })
            expect(com.fairuniversal.offlineotp.ui.vault.filterThumbnailNames(names, "zzz").isEmpty(),
                { "a non-matching filter retained thumbnails" })
        } finally {
            Locale.setDefault(previous)
        }
    }

    check("stored machine tokens survive a Turkish default locale") {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            val fixture = SettingsFixture()
            // Stored machine tokens must not depend on the display locale.


            fixture.settings.setEncryption(Constants.EncryptionType.KEYSTORE)
            expect(fixture.stored(R.string.settings_key_encryption) == "keystore",
                    { "the stored encryption token is locale-dependent: ${fixture.stored(R.string.settings_key_encryption)}" })
            expect(fixture.settings.getEncryption() == Constants.EncryptionType.KEYSTORE,
                    { "the encryption token did not round trip under Turkish" })
        } finally {
            Locale.setDefault(previous)
        }
    }

    check("backup notifications keep a failure visible next to a success") {
        val context = ComponentContext()
        NotificationHelper.notify(context, Constants.NotificationChannel.BACKUP_FAILED,
                R.string.backup_receiver_title_backup_failed, "failure")
        NotificationHelper.notify(context, Constants.NotificationChannel.BACKUP_SUCCESS,
                R.string.backup_receiver_title_backup_success, "success")

        val ids = context.notifications.posted.map { it.first }
        expect(ids.size == 2, { "both notifications were not posted: $ids" })
        expect(ids[0] != ids[1], { "the success replaced the failure notification: $ids" })
    }

    check("notification channel ids stay stable under a Turkish default locale") {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            val context = ComponentContext()
            NotificationHelper.initializeNotificationChannels(context)
            val ids = context.notifications.channels.map { it.getId() }
            expect(ids.contains("andOTP_backup_failed") && ids.contains("andOTP_backup_success"),
                    { "the channel ids depend on the default locale: $ids" })

            // Posting creates the channel again; the id must keep the stored (ASCII) form.
            context.notifications.channels.clear()
            NotificationHelper.notify(context, Constants.NotificationChannel.BACKUP_FAILED,
                    R.string.backup_receiver_title_backup_failed, "failure")
            val created = context.notifications.channels.map { it.getId() }
            expect(created == listOf("andOTP_backup_failed"),
                    { "posting under Turkish created $created" })
        } finally {
            Locale.setDefault(previous)
        }
    }

    check("common letter tiles preserve supplementary scalars and bound every palette hash") {
        fun initial(text: String) = com.fairuniversal.offlineotp.ui.vault.vaultLetterInitial(text)
        expect(initial("\uD840\uDC00Account") == "\uD840\uDC00", { "supplementary CJK glyph was split" })
        expect(initial("\uD801\uDC28Account") == "\uD801\uDC00", { "supplementary uppercase mapping failed" })
        expect(initial("  account") == "A" && initial("9 codes") == "9", { "basic glyph mapping changed" })
        for (text in listOf("", "  ", "\uD800", "\uDC00"))
            expect(initial(text) == "?", { "empty or invalid scalar became a broken glyph" })
        val palette = com.fairuniversal.offlineotp.ui.theme.ForestPalette
        expect(palette.letterTileTint("polygenelubricants") == palette.letterTileTint(""),
            { "Integer.MIN_VALUE hash escaped palette bounds" })
        expect(palette.letterTileTint("a") == androidx.compose.ui.graphics.Color(0xFF00695C),
            { "stable UTF-16 palette mapping changed" })
        expect(EntryThumbnail.loadBundledMark(Context(), 48, EntryThumbnail.EntryThumbnails.Default) == null,
            { "native default mark bypassed the common fallback" })
    }

    check("editor action helper returns false instead of throwing when IME supplies no KeyEvent") {
        expect(EditorActionHelper.isActionDoneOrKeyboardEnter(EditorInfo.IME_ACTION_DONE, null),
                { "IME_ACTION_DONE with null event must succeed" })
        expect(!EditorActionHelper.isActionDoneOrKeyboardEnter(EditorInfo.IME_ACTION_NEXT, null),
                { "IME_ACTION_NEXT with null event must return false, not throw" })
        expect(!EditorActionHelper.isActionDoneOrKeyboardEnter(0, null),
                { "IME_ACTION_UNSPECIFIED (0) with null event must return false, not throw" })
        expect(!EditorActionHelper.isActionUpKeyboardEnter(null),
                { "isActionUpKeyboardEnter(null) must return false, not throw" })
        expect(EditorActionHelper.isActionDoneOrKeyboardEnter(0, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER)),
                { "hardware Enter key-down must succeed" })
        expect(EditorActionHelper.isActionUpKeyboardEnter(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_NUMPAD_ENTER)),
                { "hardware Numpad Enter key-up must succeed" })
    }

    check("notifications populate both collapsed contentText and expanded bigText") {
        val context = ComponentContext()
        NotificationHelper.notify(context, Constants.NotificationChannel.BACKUP_FAILED,
                R.string.backup_receiver_title_backup_failed, "detailed failure body")
        val posted = context.notifications.posted.single().second
        expect(posted.contentText?.toString() == "detailed failure body",
                { "collapsed notification lost its body text: ${posted.contentText}" })
        expect(posted.bigText?.toString() == "detailed failure body",
                { "expanded notification lost its body text: ${posted.bigText}" })
    }

    check("a phone copy is armed to expire and never erases another app's clip") {
        // The rule itself is :jvm-adapters ExpiringClipboard; this proves the phone is wired to it, which a
        // source guard alone could not show.
        val host = AboutHost()
        Handler.delayedAnywhere.clear()
        try {
            Tools.copyToClipboard(host, "123456")
            expect(host.clipboard.primaryClip != null, { "the copy wrote no clip" })
            expect(Handler.delayedAnywhere.size == 1, { "the copy armed no expiry" })
            Handler.delayedAnywhere.toList().forEach { it.run() }
            expect(host.clipboard.primaryClip == null, { "the expiry left this app's clip on the clipboard" })

            Handler.delayedAnywhere.clear()
            Tools.copyToClipboard(host, "123456")
            host.clipboard.setPrimaryClip(ClipData.newPlainText("other", "user replacement"))
            Handler.delayedAnywhere.toList().forEach { it.run() }
            expect(host.clipboard.primaryClip?.getItemAt(0)?.text?.toString() == "user replacement",
                    { "the expiry erased another app's clip" })
        } finally { Handler.delayedAnywhere.clear() }
    }

    check("copied tokens are marked sensitive and the screenshot policy follows the setting") {
        val host = AboutHost()
        Tools.copyToClipboard(host, "123456")
        val clip = host.clipboard.clips.single()
        expect(clip.description.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true,
                { "the copied token was not marked sensitive" })

        val blocked = Window()
        Tools.applyScreenshotPolicy(blocked, false)
        expect(blocked.flagCalls.any { it.first == WindowManager.LayoutParams.FLAG_SECURE &&
                it.second == WindowManager.LayoutParams.FLAG_SECURE },
                { "screenshots must be blocked unless the user enabled them" })
        val allowed = Window()
        Tools.applyScreenshotPolicy(allowed, true)
        expect(allowed.clearedFlags.contains(WindowManager.LayoutParams.FLAG_SECURE),
                { "enabling screenshots must clear FLAG_SECURE" })
        expect(allowed.flagCalls.none { it.first == WindowManager.LayoutParams.FLAG_SECURE },
                { "enabling screenshots must not set FLAG_SECURE" })
    }

    check("hardware discovery discards late worker results and releases owned inputs once") {
        Handler.posted.clear()
        val device = object : com.yubico.yubikit.core.YubiKeyDevice {
            override fun <T> openConnection(type: Class<T>): T = throw UnsupportedOperationException("fake device")
        }
        val discovery = HardwareKeyDiscovery(android.app.Activity()) { true }
        val started = CountDownLatch(1)
        val unblock = CountDownLatch(1)
        val released = AtomicInteger(0)
        val canceled = AtomicInteger(0)
        val discarded = AtomicInteger(0)
        val completed = AtomicInteger(0)
        try {
            discovery.start(HardwareKeyDiscovery.Protocol.FIDO, { _, _ ->
                started.countDown()
                unblock.await(5, TimeUnit.SECONDS)
                byteArrayOf(7)
            }, { value -> value.fill(0); discarded.incrementAndGet() },
                { released.incrementAndGet() }, { canceled.incrementAndGet() }) { _, _ -> completed.incrementAndGet() }
            val callback = com.yubico.yubikit.android.YubiKitManager.usbCallback!!
            callback(device)
            expect(started.await(5, TimeUnit.SECONDS), { "fake worker never started" })
            discovery.cancel()
            discovery.cancel()
            expect(canceled.get() == 1 && released.get() == 0, { "cancellation/release raced the worker" })
            unblock.countDown()
            awaitQueuedDelivery()
            drainMainThreadDeliveries()
            expect(discarded.get() == 1 && released.get() == 1 && completed.get() == 0,
                { "late result was delivered or not cleaned up" })
            callback(device)
            expect(released.get() == 1, { "late device callback released twice" })
        } finally {
            unblock.countDown()
            discovery.close()
            Handler.posted.clear()
        }
    }

    check("USB discovery remembers supported IDs for detach and rejects unrelated interfaces") {
        val manager = android.hardware.usb.UsbManager()
        val activity = object : android.app.Activity() {
            override fun getSystemService(name: String): Any? =
                if (name == Context.USB_SERVICE) manager else null
        }
        val discovery = HardwareKeyDiscovery(activity) { true }
        val ccid = android.hardware.usb.UsbDevice(7, 8,
            listOf(android.hardware.usb.UsbInterface(android.hardware.usb.UsbConstants.USB_CLASS_CSCID, 0, 2)))
        val unrelated = android.hardware.usb.UsbDevice(9, 10,
            listOf(android.hardware.usb.UsbInterface(android.hardware.usb.UsbConstants.USB_CLASS_HID, 1, 1)))
        val fido = android.hardware.usb.UsbDevice(11, 12,
            listOf(android.hardware.usb.UsbInterface(android.hardware.usb.UsbConstants.USB_CLASS_HID, 0, 2)))
        try {
            manager.deviceList = mapOf("ccid" to ccid, "unrelated" to unrelated, "fido" to fido)
            discovery.start(HardwareKeyDiscovery.Protocol.OATH, { _, _ -> true }, {}, {}, {}) { _, _ -> }
            val oathFilter = requireNotNull(com.yubico.yubikit.android.YubiKitManager.usbConfiguration?.filter)
            expect(oathFilter.checkVendorProductIds(7, 8) && !oathFilter.checkVendorProductIds(9, 10) &&
                !oathFilter.checkVendorProductIds(11, 12), { "OATH filter accepted the wrong interface" })
            manager.deviceList = emptyMap()
            expect(oathFilter.checkVendorProductIds(7, 8), { "detach lost the previously accepted ID" })
            expect(oathFilter.checkUsbDevice(manager, ccid) && !oathFilter.checkUsbDevice(manager, unrelated),
                { "USB descriptor check was not retained" })
            manager.deviceList = mapOf("fido" to fido, "ccid" to ccid)
            discovery.start(HardwareKeyDiscovery.Protocol.FIDO, { _, _ -> true }, {}, {}, {}) { _, _ -> }
            val fidoFilter = requireNotNull(com.yubico.yubikit.android.YubiKitManager.usbConfiguration?.filter)
            expect(fidoFilter.checkVendorProductIds(11, 12) && !fidoFilter.checkVendorProductIds(7, 8),
                { "FIDO filter accepted the wrong interface" })
        } finally { discovery.close() }
    }

    check("hardware discovery closes when authorization changes without an explicit cancel") {
        Handler.posted.clear()
        val valid = java.util.concurrent.atomic.AtomicBoolean(true)
        val device = object : com.yubico.yubikit.core.YubiKeyDevice {
            override fun <T> openConnection(type: Class<T>): T = throw UnsupportedOperationException("fake device")
        }
        val discovery = HardwareKeyDiscovery(android.app.Activity()) { valid.get() }
        val started = CountDownLatch(1)
        val unblock = CountDownLatch(1)
        val released = AtomicInteger(0)
        val discarded = AtomicInteger(0)
        val failed = AtomicInteger(0)
        try {
            discovery.start(HardwareKeyDiscovery.Protocol.OATH, { _, _ ->
                started.countDown()
                unblock.await(5, TimeUnit.SECONDS)
                byteArrayOf(1)
            }, { it.fill(0); discarded.incrementAndGet() }, { released.incrementAndGet() }, {}) { _, success ->
                if (!success) failed.incrementAndGet()
            }
            com.yubico.yubikit.android.YubiKitManager.usbCallback!!(device)
            expect(started.await(5, TimeUnit.SECONDS), { "fake worker never started" })
            valid.set(false)
            unblock.countDown()
            awaitQueuedDelivery()
            drainMainThreadDeliveries()
            expect(released.get() == 1 && discarded.get() == 1 && failed.get() == 1,
                { "stale result was not cleaned and closed" })
            expect(com.yubico.yubikit.android.YubiKitManager.usbCallback == null, { "discovery remained active" })
        } finally {
            unblock.countDown()
            discovery.close()
            Handler.posted.clear()
        }
    }

    check("a hardware discovery timeout completes once and discards the late worker result") {
        Handler.posted.clear()
        Handler.delayedAnywhere.clear()
        val device = object : com.yubico.yubikit.core.YubiKeyDevice {
            override fun <T> openConnection(type: Class<T>): T = throw UnsupportedOperationException("fake device")
        }
        val discovery = HardwareKeyDiscovery(android.app.Activity()) { true }
        val started = CountDownLatch(1)
        val unblock = CountDownLatch(1)
        val released = AtomicInteger(0)
        val discarded = AtomicInteger(0)
        val completed = AtomicInteger(0)
        val wrong = AtomicInteger(0)
        try {
            discovery.start(HardwareKeyDiscovery.Protocol.OATH, { _, _ ->
                started.countDown()
                unblock.await(5, TimeUnit.SECONDS)
                byteArrayOf(9)
            }, { value -> value.fill(0); discarded.incrementAndGet() },
                { released.incrementAndGet() }, {}) { value, success ->
                completed.incrementAndGet()
                if (value != null || success) wrong.incrementAndGet()
            }
            val timeout = Handler.delayedAnywhere.lastOrNull()
            expect(timeout != null, { "starting a discovery queued no timeout" })
            com.yubico.yubikit.android.YubiKitManager.usbCallback!!(device)
            expect(started.await(5, TimeUnit.SECONDS), { "fake worker never started" })
            timeout!!.run()
            // The timeout ends the operation while the worker still owns the device.
            expect(completed.get() == 1 && wrong.get() == 0, { "the timeout did not report one failed operation" })
            expect(released.get() == 0, { "the timeout released a device the worker still owns" })
            unblock.countDown()
            awaitQueuedDelivery()
            drainMainThreadDeliveries()
            expect(completed.get() == 1 && wrong.get() == 0, { "the timed-out operation was completed twice" })
            expect(discarded.get() == 1, { "the late result was kept after the timeout" })
            expect(released.get() == 1, { "the claimed device was not released exactly once" })
        } finally {
            unblock.countDown()
            discovery.close()
            Handler.posted.clear()
        }
    }

    check("a second hardware discovery supersedes the first and only the live one completes") {
        Handler.posted.clear()
        Handler.delayedAnywhere.clear()
        fun fakeDevice() = object : com.yubico.yubikit.core.YubiKeyDevice {
            override fun <T> openConnection(type: Class<T>): T = throw UnsupportedOperationException("fake device")
        }
        val discovery = HardwareKeyDiscovery(android.app.Activity()) { true }
        val firstStarted = CountDownLatch(1)
        val unblockFirst = CountDownLatch(1)
        val released = AtomicInteger(0)
        val discarded = AtomicInteger(0)
        val completed = AtomicInteger(0)
        val delivered = java.util.concurrent.ConcurrentLinkedQueue<String>()
        try {
            discovery.start(HardwareKeyDiscovery.Protocol.OATH, { _, _ ->
                firstStarted.countDown()
                unblockFirst.await(5, TimeUnit.SECONDS)
                "first"
            }, { discarded.incrementAndGet() }, { released.incrementAndGet() }, {}) { value, _ ->
                completed.incrementAndGet(); delivered.add(value ?: "none")
            }
            com.yubico.yubikit.android.YubiKitManager.usbCallback!!(fakeDevice())
            expect(firstStarted.await(5, TimeUnit.SECONDS), { "the first worker never started" })
            // A new command starts while the first key is mid-operation. Both operations share the
            // discovery's single worker, so the second task waits behind the first one.
            discovery.start(HardwareKeyDiscovery.Protocol.FIDO, { _, _ -> "second" },
                { discarded.incrementAndGet() }, { released.incrementAndGet() }, {}) { value, _ ->
                completed.incrementAndGet(); delivered.add(value ?: "none")
            }
            com.yubico.yubikit.android.YubiKitManager.usbCallback!!(fakeDevice())
            unblockFirst.countDown()
            awaitQueuedDelivery()
            drainMainThreadDeliveries()
            expect(completed.get() == 1 && delivered.peek() == "second",
                { "only the live operation may complete: $delivered" })
            expect(discarded.get() == 1, { "the superseded result was kept: ${discarded.get()}" })
            expect(released.get() == 2, { "each claimed device must be released exactly once: ${released.get()}" })
            // An abandoned timeout must not resurrect a finished operation.
            Handler.delayedAnywhere.toList().forEach { it.run() }
            expect(completed.get() == 1, { "a stale timeout completed a finished operation" })
        } finally {
            unblockFirst.countDown()
            discovery.close()
            Handler.posted.clear()
            Handler.delayedAnywhere.clear()
        }
    }

    check("OATH wrapper refuses duplicates and canceled writes or HOTP calculations in the fake backend") {
        val fake = com.yubico.yubikit.oath.OathSandbox
        fake.reset()
        val device = object : com.yubico.yubikit.core.YubiKeyDevice {
            override fun <T> openConnection(type: Class<T>): T = type.cast(
                object : com.yubico.yubikit.core.smartcard.SmartCardConnection { override fun close() {} })!!
        }
        val entry = Entry(Entry.OTPType.HOTP, ENTRY_SEED, 12L, 6, "Example", "alice",
            TokenCalculator.HashAlgorithm.SHA1)
        try {
            expectThrows(IllegalStateException::class.java) { HardwareOathClient.copyToKey(device, null, entry, true) { false } }
            expect(fake.writes == 0 && fake.lastData?.destroyed == true, { "canceled copy wrote or retained data" })
            val duplicate = fake.lastData!!.id
            fake.credentials = listOf(com.yubico.yubikit.oath.Credential(duplicate))
            expectThrows(IllegalArgumentException::class.java) { HardwareOathClient.copyToKey(device, null, entry, true) { true } }
            expect(fake.writes == 0 && fake.lastData?.destroyed == true, { "duplicate copy wrote or retained data" })
            fake.credentials = emptyList()
            HardwareOathClient.copyToKey(device, null, entry, true) { true }
            expect(fake.writes == 1 && fake.lastTouch && fake.lastData?.destroyed == true,
                { "copy did not forward touch or wipe owned data" })
            expect(entry.getSecret()?.any { it != 0.toByte() } == true, { "copy damaged the app entry" })
            val account = com.yubico.yubikit.oath.Credential(byteArrayOf(1), com.yubico.yubikit.oath.OathType.HOTP)
            expectThrows(IllegalArgumentException::class.java) {
                HardwareOathClient.calculate(device, null, "different-device", account, true) { true }
            }
            expectThrows(IllegalStateException::class.java) {
                HardwareOathClient.calculate(device, null, "fake-device", account, true) { false }
            }
            expect(fake.calculations == 0, { "stale HOTP advanced" })
            HardwareOathClient.calculate(device, null, "fake-device", account, true) { true }
            expect(fake.calculations == 1, { "authorized HOTP did not calculate" })
            fake.locked = true
            expectThrows(IllegalArgumentException::class.java) { HardwareOathClient.copyToKey(device, null, entry, false) { true } }
            expect(fake.writes == 1, { "locked key accepted a write" })
            var checks = 0
            expectThrows(IllegalStateException::class.java) {
                HardwareOathClient.list(device, charArrayOf('1', '2', '3', '4')) { ++checks < 2 }
            }
            expect(fake.unlockCalls == 0, { "canceled operation tried the OATH password" })
        } finally {
            entry.destroy()
            fake.reset()
        }
    }

    check("OATH copies preserve period and names or reject ambiguous hardware IDs") {
        val fake = com.yubico.yubikit.oath.OathSandbox
        fake.reset()
        val device = object : com.yubico.yubikit.core.YubiKeyDevice {
            override fun <T> openConnection(type: Class<T>): T = type.cast(
                object : com.yubico.yubikit.core.smartcard.SmartCardConnection { override fun close() {} })!!
        }
        val entries = mutableListOf<Entry>()
        fun totp(period: Int, issuer: String, label: String): Entry =
            Entry(Entry.OTPType.TOTP, ENTRY_SEED, period, 6, issuer, label,
                TokenCalculator.HashAlgorithm.SHA1).also(entries::add)
        fun copiedId(entry: Entry): String {
            HardwareOathClient.copyToKey(device, null, entry, false) { true }
            return String(requireNotNull(fake.lastData).id, Charsets.UTF_8)
        }
        try {
            val idPattern = Regex("^((\\d+)/)?(([^:]+):)?(.+)$")
            val examples = listOf(
                Triple(totp(30, "60/Issuer", "alice"), "60/Issuer", "alice"),
                Triple(totp(30, "", "60/alice"), "", "60/alice"),
                Triple(totp(60, "60/Issuer", "alice"), "60/Issuer", "alice"),
                Triple(totp(30, "", "alice"), "", "alice"),
                Triple(totp(30, "Issuer", "name:alice"), "Issuer", "name:alice")
            )
            for ((entry, expectedIssuer, expectedAccount) in examples) {
                val id = copiedId(entry)
                val match = requireNotNull(idPattern.matchEntire(id))
                val parsedPeriod = match.groupValues[2].ifEmpty { "30" }.toInt()
                expect(parsedPeriod == entry.getPeriod() && match.groupValues[4] == expectedIssuer &&
                    match.groupValues[5] == expectedAccount, { "OATH ID did not preserve its period and name" })
            }
            expect(copiedId(totp(30, "", "é".repeat(32))).toByteArray(Charsets.UTF_8).size == 64,
                { "64-byte hardware ID was rejected" })
            val tooLargeCounter = Entry(Entry.OTPType.HOTP, ENTRY_SEED, Int.MAX_VALUE.toLong() + 1, 6,
                "", "alice", TokenCalculator.HashAlgorithm.SHA1).also(entries::add)
            val unsupported = listOf(totp(30, "Issuer:Other", "alice"), totp(30, "", "issuer:alice"),
                totp(60, "Issuer", "alice\nother"), totp(30, "", ""),
                totp(30, "", "é".repeat(33)), totp(30, "", "a\u200fb"),
                totp(30, "", "\ud800"), tooLargeCounter)
            val writes = fake.writes
            for (entry in unsupported) {
                expect(!HardwareOathClient.canCopy(entry), { "ambiguous OATH ID was offered" })
                expectThrows(IllegalArgumentException::class.java) {
                    HardwareOathClient.copyToKey(device, null, entry, false) { true }
                }
            }
            expect(fake.writes == writes, { "unsupported OATH ID reached the key" })
        } finally {
            entries.forEach { it.destroy() }
            fake.reset()
        }
    }

    check("hardware TOTP codes use both clock boundaries while HOTP does not expire") {
        val totp = com.yubico.yubikit.oath.Credential(byteArrayOf(1), com.yubico.yubikit.oath.OathType.TOTP)
        val hotp = com.yubico.yubikit.oath.Credential(byteArrayOf(2), com.yubico.yubikit.oath.OathType.HOTP)
        val timed = HardwareOathClient.Account(totp, "123456", 2_000, 1_000)
        val counter = HardwareOathClient.Account(hotp, "654321", Long.MAX_VALUE, 1_000)
        val missing = HardwareOathClient.Account(totp, null, 2_000, 1_000)
        expect(!timed.usableAt(999) && timed.usableAt(1_000) && timed.usableAt(1_999) && !timed.usableAt(2_000),
            { "TOTP remained valid outside its interval" })
        expect(counter.usableAt(999) && counter.usableAt(2_000) && !missing.usableAt(1_500),
            { "HOTP or missing-code handling was wrong" })
    }

    check("OATH list and calculate preserve the hardware code validity interval") {
        val fake = com.yubico.yubikit.oath.OathSandbox
        fake.reset()
        val device = object : com.yubico.yubikit.core.YubiKeyDevice {
            override fun <T> openConnection(type: Class<T>): T = type.cast(
                object : com.yubico.yubikit.core.smartcard.SmartCardConnection { override fun close() {} })!!
        }
        val totp = com.yubico.yubikit.oath.Credential(byteArrayOf(1), com.yubico.yubikit.oath.OathType.TOTP)
        val hotp = com.yubico.yubikit.oath.Credential(byteArrayOf(2), com.yubico.yubikit.oath.OathType.HOTP)
        try {
            fake.codes = mapOf(totp to com.yubico.yubikit.oath.Code("123456", 1_000L, 2_000L), hotp to null)
            val listed = HardwareOathClient.list(device, null) { true }.items
            val timed = listed.single { it.credential === totp }
            expect(!timed.usableAt(999) && timed.usableAt(1_000) && !timed.usableAt(2_000),
                { "list dropped a code boundary" })
            expect(!listed.single { it.credential === hotp }.usableAt(1_500), { "a null HOTP became usable" })
            fake.calculatedCode = com.yubico.yubikit.oath.Code("654321", 3_000L, 4_000L)
            val calculated = HardwareOathClient.calculate(device, null, "fake-device", totp, false) { true }
            expect(!calculated.usableAt(2_999) && calculated.usableAt(3_000) && !calculated.usableAt(4_000),
                { "calculate dropped a code boundary" })
        } finally { fake.reset() }
    }

    check("OATH calculation admits counter consent and representable periods through the shared policy") {
        val fake = com.yubico.yubikit.oath.OathSandbox
        fake.reset()
        val device = object : com.yubico.yubikit.core.YubiKeyDevice {
            override fun <T> openConnection(type: Class<T>): T = type.cast(
                object : com.yubico.yubikit.core.smartcard.SmartCardConnection { override fun close() {} })!!
        }
        // The SDK reports a counter-based credential with period 0; the simple fake constructor
        // defaults to 30, so the period is stated here rather than inherited from the default.
        val hotp = com.yubico.yubikit.oath.Credential(byteArrayOf(1),
            com.yubico.yubikit.oath.OathType.HOTP, "Example", "counter", 0)
        val totp = com.yubico.yubikit.oath.Credential(byteArrayOf(2), com.yubico.yubikit.oath.OathType.TOTP)
        val zeroPeriod = com.yubico.yubikit.oath.Credential(byteArrayOf(3),
            com.yubico.yubikit.oath.OathType.TOTP, "Example", "zero", 0)
        val tooLong = com.yubico.yubikit.oath.Credential(byteArrayOf(4),
            com.yubico.yubikit.oath.OathType.TOTP, "Example", "long", 90_000)
        try {
            // The counter lives on the key: a refused calculation must never advance it.
            expectThrows(IllegalArgumentException::class.java) {
                HardwareOathClient.calculate(device, null, "fake-device", hotp, false) { true }
            }
            expect(fake.calculations == 0, { "an unconsented counter code reached the key" })
            HardwareOathClient.calculate(device, null, "fake-device", hotp, true) { true }
            expect(fake.calculations == 1, { "a consented counter code did not calculate" })
            HardwareOathClient.calculate(device, null, "fake-device", totp, false) { true }
            expect(fake.calculations == 2, { "a time code needed counter consent" })
            // A period the app cannot represent is refused even without a counter.
            expectThrows(IllegalArgumentException::class.java) {
                HardwareOathClient.calculate(device, null, "fake-device", zeroPeriod, false) { true }
            }
            expectThrows(IllegalArgumentException::class.java) {
                HardwareOathClient.calculate(device, null, "fake-device", tooLong, false) { true }
            }
            expect(fake.calculations == 2, { "a refused code still reached the key" })
        } finally { fake.reset() }
    }

    check("FIDO adapter requests verified PRF bytes and rejects invalid or canceled results") {
        val fake = com.yubico.yubikit.fido.client.FidoSandbox
        val device = object : com.yubico.yubikit.core.YubiKeyDevice {
            override fun <T> openConnection(type: Class<T>): T = throw UnsupportedOperationException("fake device")
        }
        val id = byteArrayOf(3, 1, 4, 1, 5)
        val prf = ByteArray(32) { (it + 1).toByte() }
        val registrationExtensions = com.yubico.yubikit.fido.webauthn.Extensions(mapOf("prf" to mapOf("enabled" to true)))
        val assertionExtensions = com.yubico.yubikit.fido.webauthn.Extensions(mapOf("prf" to mapOf("results" to mapOf("first" to prf))))
        fake.reset()
        try {
            fake.enrollment = com.yubico.yubikit.fido.webauthn.PublicKeyCredential(id, registrationExtensions)
            fake.assertion = com.yubico.yubikit.fido.webauthn.PublicKeyCredential(id.clone(), assertionExtensions)
            HardwareFidoClient.enroll(device, null, com.yubico.yubikit.core.application.CommandState()) { true }.use { result ->
                expect(result.credentialId.contentEquals(id) && result.salt.size == 32 && result.prf === prf,
                    { "enrollment did not return the scripted PRF bytes" })
                val selection = fake.creationOptions!!.value["authenticatorSelection"] as Map<*, *>
                val request = fake.requestOptions!!.value
                expect(selection["userVerification"] == "required" && request["userVerification"] == "required" &&
                    request["rpId"] == "offlineotp.invalid", { "FIDO options did not require user verification" })
                expect(assertionExtensions.lastSerialization == com.yubico.yubikit.fido.webauthn.SerializationType.CBOR,
                    { "PRF was converted to an immutable JSON string" })
            }
            expect(prf.all { it == 0.toByte() }, { "owned PRF bytes were not cleared" })

            fake.reset()
            fake.enrollment = com.yubico.yubikit.fido.webauthn.PublicKeyCredential(id, registrationExtensions)
            var checks = 0
            expectThrows(IllegalStateException::class.java) {
                HardwareFidoClient.enroll(device, null, com.yubico.yubikit.core.application.CommandState()) { ++checks == 1 }
            }
            expect(fake.makeCalls == 1 && fake.assertionCalls == 0, { "canceled enrollment performed the assertion" })

            val envelope = HardwareUnlockEnvelope.seal(id, ByteArray(32) { 7 }, ByteArray(32) { 8 }, ByteArray(16) { 9 })
            val request = requireNotNull(HardwareUnlockEnvelope.request(envelope))
            val badPrf = byteArrayOf(1, 2, 3)
            fake.assertion = com.yubico.yubikit.fido.webauthn.PublicKeyCredential(id,
                com.yubico.yubikit.fido.webauthn.Extensions(mapOf("prf" to mapOf("results" to mapOf("first" to badPrf)))))
            expectThrows(IllegalStateException::class.java) {
                HardwareFidoClient.calculate(device, request, null, com.yubico.yubikit.core.application.CommandState())
            }
            expect(badPrf.all { it == 0.toByte() }, { "invalid PRF bytes were not cleared" })
            val wrongIdPrf = ByteArray(32) { 17 }
            fake.assertion = com.yubico.yubikit.fido.webauthn.PublicKeyCredential(byteArrayOf(9),
                com.yubico.yubikit.fido.webauthn.Extensions(mapOf("prf" to mapOf("results" to mapOf("first" to wrongIdPrf)))))
            expectThrows(IllegalStateException::class.java) {
                HardwareFidoClient.calculate(device, request, null, com.yubico.yubikit.core.application.CommandState())
            }
            expect(wrongIdPrf.all { it == 0.toByte() }, { "mismatched credential left PRF bytes uncleared" })
        } finally { fake.reset() }
    }

    check("hardware account pickers sanitize directional and control characters") {
        val activity = com.fairuniversal.offlineotp.Activities.HardwareKeyActivity()
        val page = com.fairuniversal.offlineotp.Activities.HardwarePageController(
            activity, { activity.settings }, VaultSession.generation())
        val name = page.javaClass.getDeclaredMethod("displayName", String::class.java, String::class.java)
        name.isAccessible = true
        val result = name.invoke(page, "Example\u202e", "alice\n\u200fbob") as String
        // The join, the character set and the bound come from `domain.AccountName`, which removes an
        // invisible format character (a bidi override is not a word break) and turns a line separator
        // into a space. This pins both the result and the property.
        expect(result == "Example — alice bob", { "unsafe label characters were not sanitized" })
        expect(result.none {
            it.isISOControl() || it == '\u2028' || it == '\u2029' || Character.getType(it) == Character.FORMAT.toInt()
        }, { "unsafe label characters survived sanitizing" })
        expect((name.invoke(page, "", "") as String).isNotEmpty(), { "blank labels were not named" })
    }

    check("hardware TOTP display rechecks clock rollback and does not copy a stale code") {
        HardwarePageFixture().use { fixture ->
            var now = 1_500L; fixture.set("clock", { now })
            val credential = com.yubico.yubikit.oath.Credential(byteArrayOf(5), com.yubico.yubikit.oath.OathType.TOTP, "Example", "alice")
            val accounts = HardwareOathClient.Accounts("fake-device", listOf(HardwareOathClient.Account(credential, "123456", 2_000, 1_000)))
            fixture.render(accounts)
            fun codeShown() = fixture.items().any { it.key.startsWith("account:") && it.label.contains("123456") }
            expect(codeShown() && fixture.handler.delayed.single().second == 500L, { "Compose omitted live TOTP or bounded expiry" })
            now = 999L; fixture.handler.delayed.removeAt(0).first.run()
            expect(!codeShown(), { "clock rollback retained a future code" })
            now = 1_500L; val pin = "fresh".toCharArray(); fixture.select("account", pin)
            expect(pin.all { it == '\u0000' }, { "shared page retained submitted password" })
            expect(com.yubico.yubikit.android.YubiKitManager.usbCallback != null, { "stale display copied cached code instead of recalculating" })
            fixture.dialog!!.dismiss()
            now = 999L; fixture.render(accounts); expect(!codeShown(), { "code shown before validity" })
            now = 2_000L; fixture.render(accounts); expect(!codeShown(), { "code shown at expiry" })
        }
    }

    check("interrupted HOTP calculation discards the old displayed code and warns") {
        HardwarePageFixture().use { fixture ->
            val credential = com.yubico.yubikit.oath.Credential(byteArrayOf(4), com.yubico.yubikit.oath.OathType.HOTP, "Example", "alice")
            fixture.render(HardwareOathClient.Accounts("fake-device", listOf(HardwareOathClient.Account(credential, "123456", Long.MAX_VALUE))))
            expect(fixture.items().any { it.label.contains("123456") }, { "cached HOTP omitted" })
            fixture.select("next", "fresh".toCharArray())
            val confirmation = fixture.composeDialog ?: throw AssertionError("missing HOTP consent")
            val confirm = { (confirmation as com.fairuniversal.offlineotp.ui.host.HardwareConsentComposeView).confirm() }
            confirm()
            expect(fixture.items().none { it.label.contains("123456") }, { "old HOTP survived a new calculation" })
            val progress = fixture.dialog as? com.fairuniversal.offlineotp.ui.host.BusyProgressComposeView ?: throw AssertionError("missing cancellable progress")
            expect(progress.cancelLabel != null, { "progress lost cancellation" }); progress.dismiss()
            expect(fixture.dialog == null && fixture.status() == fixture.activity.getString(R.string.hardware_hotp_uncertain), { "cancelled HOTP lost uncertainty feedback" })
            expect(com.yubico.yubikit.android.YubiKitManager.usbCallback == null, { "cancel left discovery running" })
        }
    }

    check("hardware deletion confirmation is revision-bound and cancellation retires stale codes") {
        HardwarePageFixture().use { fixture ->
            val account = HardwareOathClient.Account(com.yubico.yubikit.oath.Credential(byteArrayOf(4)), "123456", Long.MAX_VALUE)
            val accounts = HardwareOathClient.Accounts("fake-device", listOf(account)); fixture.render(accounts)
            fixture.select("delete")
            val confirmation = fixture.composeDialog ?: throw AssertionError("missing shared deletion confirmation")
            @Suppress("UNCHECKED_CAST")
            val confirm = confirmation.javaClass.getDeclaredField("onConfirm").apply { isAccessible = true }.get(confirmation) as (CharArray) -> Unit
            val pin = "fresh".toCharArray(); confirm(pin)
            expect(fixture.items().none { ':' in it.key }, { "deletion retained stale accounts" })
            fixture.dialog!!.dismiss()
            expect(fixture.status() == fixture.activity.getString(R.string.hardware_delete_uncertain), { "cancelled deletion lost uncertainty feedback" })
            expect(pin.all { it == '\u0000' }, { "cancelled deletion retained password" })
            fixture.render(accounts); val stale = charArrayOf('x'); confirm(stale)
            expect(stale.all { it == '\u0000' } && fixture.dialog == null, { "stale deletion started hardware operation or retained password" })
        }
    }

    check("hardware rename validates names and rejects stale confirmations without retaining passwords") {
        HardwarePageFixture().use { fixture ->
            val account = HardwareOathClient.Account(com.yubico.yubikit.oath.Credential("old".toByteArray()), null, 0)
            val accounts = HardwareOathClient.Accounts("fake-device", listOf(account)); fixture.render(accounts)
            fixture.select("rename")
            val confirmation = fixture.composeDialog ?: throw AssertionError("missing shared rename dialog")
            @Suppress("UNCHECKED_CAST")
            val confirm = confirmation.javaClass.getDeclaredField("onConfirm").apply { isAccessible = true }.get(confirmation) as (CharArray, String, String) -> Unit
            val invalid = charArrayOf('x'); confirm(invalid, "bad:issuer", "new")
            expect(invalid.all { it == '\u0000' } && fixture.dialog == null, { "invalid rename started operation or retained password" })
            expect(fixture.status() == fixture.activity.getString(R.string.hardware_rename_invalid), { "invalid rename lost feedback" })
            val late = charArrayOf('x'); confirm(late, "issuer", "new")
            expect(late.all { it == '\u0000' } && fixture.dialog == null, { "dismissed rename prompt retained authority" })
            fixture.select("rename")
            val replacement = fixture.composeDialog ?: throw AssertionError("missing replacement rename form")
            @Suppress("UNCHECKED_CAST")
            val retry = replacement.javaClass.getDeclaredField("onConfirm").apply { isAccessible = true }.get(replacement) as (CharArray, String, String) -> Unit
            val pin = "fresh".toCharArray(); retry(pin, "issuer", "new")
            expect(fixture.items().none { ':' in it.key }, { "rename retained stale account selection" })
            fixture.dialog!!.dismiss()
            expect(pin.all { it == '\u0000' }, { "cancelled rename retained password" })
            expect(fixture.status() == fixture.activity.getString(R.string.hardware_rename_uncertain), { "cancelled rename lost uncertainty feedback" })
            fixture.render(accounts); val stale = charArrayOf('x'); confirm(stale, "issuer", "new")
            expect(stale.all { it == '\u0000' } && fixture.dialog == null, { "stale rename started hardware operation" })
        }
    }

    check("dismissed deletion prompt cannot authorize a command against the same account revision") {
        HardwarePageFixture().use { fixture ->
            val account = HardwareOathClient.Account(com.yubico.yubikit.oath.Credential(byteArrayOf(1)), null, 0)
            fixture.render(HardwareOathClient.Accounts("fake-device", listOf(account)))
            fixture.select("delete")
            val view = fixture.composeDialog ?: throw AssertionError("no deletion form")
            @Suppress("UNCHECKED_CAST")
            val confirm = view.javaClass.getDeclaredField("onConfirm").apply { isAccessible = true }.get(view) as (CharArray) -> Unit
            val dismiss = view.javaClass.getDeclaredField("onDismiss").apply { isAccessible = true }.get(view) as () -> Unit
            dismiss()
            fixture.select("delete"); val next = fixture.composeDialog
            val late = charArrayOf('x'); confirm(late)
            expect(late.all { it == '\u0000' } && fixture.dialog == null, { "dismissed deletion retained authority/password" })
            expect(fixture.composeDialog === next, { "old deletion dismissed a replacement prompt" })
        }
    }

    check("pending HOTP consent owns a wipeable password until cancellation or stop") {
        HardwarePageFixture().use { fixture ->
            val account = HardwareOathClient.Account(com.yubico.yubikit.oath.Credential(byteArrayOf(1), com.yubico.yubikit.oath.OathType.HOTP), null, 0)
            fixture.render(HardwareOathClient.Accounts("fake-device", listOf(account)))
            val revision = fixture.revision()
            val pin = "pending".toCharArray()
            fixture.confirmHotp("fake-device", account, revision, pin)
            val view = fixture.composeDialog ?: throw AssertionError("no consent")
            val lateConfirm = { (view as com.fairuniversal.offlineotp.ui.host.HardwareConsentComposeView).confirm() }
            expect(pin.any { it != '\u0000' }, { "password unavailable before consent" })
            fixture.clear()
            expect(pin.all { it == '\u0000' }, { "stop retained pending password" })
            lateConfirm(); expect(fixture.dialog == null, { "late consent restarted work" })
        }
    }

    check("hardware unlock enrollment is session-bound, verified, cancellable and invalidated with rekey") {
        val fixture = SettingsFixture()
        fixture.seed(R.string.settings_key_auth, "password")
        fixture.seed(R.string.settings_key_encryption, "password")
        val raw = ByteArray(16) { (0x80 + it).toByte() }
        val prf = ByteArray(32) { (0x40 + it).toByte() }
        val key = SecretKeySpec(raw, "AES")
        val envelope = HardwareUnlockEnvelope.seal(ByteArray(32) { (it + 1).toByte() }, ByteArray(32) { 9 }, prf, raw)
        try {
            VaultSession.open(key)
            val generation = VaultSession.generation()
            withPoisonedTransaction {
                expect(!HardwareUnlockStore.save(fixture.context, generation + 1, key, envelope, prf) { true },
                    { "stale generation enrolled" })
                expect(!HardwareUnlockStore.save(fixture.context, generation, SecretKeySpec(raw, "AES"), envelope, prf) { true },
                    { "different key object enrolled" })
                expect(!HardwareUnlockStore.save(fixture.context, generation, key, envelope, ByteArray(32)) { true },
                    { "wrong PRF enrolled" })
                var permissions = 0
                expect(!HardwareUnlockStore.save(fixture.context, generation, key, envelope, prf) { ++permissions == 1 },
                    { "late cancellation enrolled" })
                expect(HardwareUnlockStore.read(fixture.context) == null, { "failed enrollments wrote a wrapper" })
                expect(HardwareUnlockStore.save(fixture.context, generation, key, envelope, prf) { true },
                    { "valid enrollment failed" })
                expect(HardwareUnlockStore.read(fixture.context)?.contentEquals(envelope) == true,
                    { "saved wrapper differs" })
                val encoded = fixture.store.getString("internal_hardware_unlock_v1", null)!!
                expect(!encoded.contains(java.util.Base64.getEncoder().encodeToString(raw)) &&
                    !encoded.contains(java.util.Base64.getEncoder().encodeToString(prf)),
                    { "unencrypted vault key or PRF was stored" })
                fixture.settings.commitVaultSettings(null, Constants.EncryptionType.PASSWORD, null, null, false)
                expect(HardwareUnlockStore.read(fixture.context) != null, { "auth-only metadata removed wrapper" })
                val before = fixture.store.commitCount
                expect(fixture.settings.commitVaultSettings("transaction", Constants.EncryptionType.PASSWORD, null, null, false),
                    { "metadata transaction failed" })
                expect(fixture.store.commitCount == before + 1 && HardwareUnlockStore.read(fixture.context) == null,
                    { "rekey did not remove wrapper in the metadata commit" })
                expect(HardwareUnlockStore.save(fixture.context, generation, key, envelope, prf) { true },
                    { "second enrollment failed" })
                expect(!HardwareUnlockStore.remove(fixture.context, generation + 1, key), { "stale session removed wrapper" })
                VaultSession.lock()
                expect(!HardwareUnlockStore.save(fixture.context, generation, key, envelope, prf) { true },
                    { "locked session enrolled" })
            }
        } finally {
            VaultSession.lock()
            raw.fill(0)
            prf.fill(0)
        }
    }

    check("a key-only session retains pending login backups until password unlock") {
      withPoisonedTransaction {
        Handler.posted.clear()
        val directory = java.nio.file.Files.createTempDirectory("offlineotp-hardware-backup").toFile()
        val resolver = FakeResolver().apply { readWrittenDocument = true }
        val context = BackupSettingsContext(resolver)
        val fixture = SettingsFixture(context)
        val treeUri = contentUri("tree", "hardware-backup")
        val created = ArrayList<File>()
        val tree = object : DocumentFile() {
            override fun getUri(): Uri = treeUri
            override fun delete(): Boolean = false
            override fun createFile(mimeType: String?, name: String?): DocumentFile {
                val target = File(directory, requireNotNull(name))
                created.add(target)
                resolver.target = target
                return object : DocumentFile() {
                    override fun getUri(): Uri = contentUri("document", target.name)
                    override fun delete(): Boolean = target.delete()
                }
            }
        }
        DocumentFile.treeFactory = { _, _ -> tree }
        fixture.seed(R.string.settings_key_backup_location, treeUri.toString())
        fixture.seed(R.string.settings_key_auth, "password")
        fixture.seed(R.string.settings_key_auto_backup_use_login, true)
        fixture.seed(R.string.settings_key_auto_backup_password_enc, "all_edits")
        val key = SecretKeySpec(ByteArray(16) { 81 }, "AES")
        val entries = arrayListOf(Entry("otpauth://totp/alice?secret=JBSWY3DPEHPK3PXP"))
        val password = "a test password for a pending backup"
        try {
            VaultSession.open(key) // Equivalent to a hardware handoff: no login backup key.
            val marker = PendingAutomaticBackup.stage(context, null).marker
            val persistence = EntryPersistence(context)
            val schedule = EntryPersistence::class.java.getDeclaredMethod("schedule", java.util.ArrayList::class.java,
                com.fairuniversal.offlineotp.domain.PendingBackupMarker::class.java, UiBasedBackgroundTask.OutcomeCallback::class.java)
            schedule.isAccessible = true
            var outcome: TaskOutcome<BackupTaskResult>? = null
            val callback = UiBasedBackgroundTask.OutcomeCallback<BackupTaskResult> { outcome = it }
            schedule.invoke(persistence, entries, marker, callback)
            val waiting = (outcome as? TaskOutcome.Value<BackupTaskResult>)?.value
            expect(waiting?.success == false && waiting.messageId == R.string.backup_toast_wait_password &&
                PendingAutomaticBackup.read(context) == marker && created.isEmpty(),
                { "hardware session failed to retain and explain the pending backup" })
            expect(PendingAutomaticBackup.claim(context, marker.token), { "pending marker remained claimed" })
            PendingAutomaticBackup.release(marker.token)

            VaultSession.lock()
            val attempt = VaultSession.beginUnlock()
            LoginBackupKey.derive(password).use { expect(VaultSession.offerBackupKey(it, attempt.generation), { "backup key handoff failed" }) }
            expect(VaultSession.activate(key, attempt.generation) is SessionCommandResult.Applied, { "password session failed" })
            outcome = null
            schedule.invoke(persistence, entries, marker, callback)
            awaitQueuedDelivery()
            drainMainThreadDeliveries()
            expect((outcome as? TaskOutcome.Value<BackupTaskResult>)?.value?.success == true &&
                PendingAutomaticBackup.read(context) == null && created.size == 1,
                { "password session did not finish the retained backup" })
            val header = EncryptedBackupHeader.parse(created.single().readBytes())
            val backupKey = header.deriveKey(password)
            expect(String(EncryptionHelper.decrypt(backupKey, header.getEncrypted()), Charsets.UTF_8).contains("alice"),
                { "retained backup did not use the app password" })
        } finally {
            VaultSession.lock()
            entries.forEach { it.destroy() }
            DocumentFile.treeFactory = null
            directory.deleteRecursively()
            Handler.posted.clear()
        }
      }
    }

    check("reset invalidates hardware shortcut even if vault file deletion fails") {
        val fixture = SettingsFixture()
        val raw = ByteArray(16) { 77 }
        val prf = ByteArray(32) { 78 }
        val key = SecretKeySpec(raw, "AES")
        fixture.seed(R.string.settings_key_auth, "password")
        fixture.seed(R.string.settings_key_encryption, "password")
        try {
            VaultSession.open(key)
            withPoisonedTransaction {
                val envelope = HardwareUnlockEnvelope.seal(byteArrayOf(1), ByteArray(32), prf, raw)
                expect(HardwareUnlockStore.save(fixture.context, VaultSession.generation(), key, envelope, prf) { true },
                    { "setup enrollment failed" })
                try { DatabaseHelper.wipeDatabase(fixture.context) } catch (_: java.io.IOException) { }
                expect(HardwareUnlockStore.read(fixture.context) == null, { "reset left the shortcut in preferences" })
            }
        } finally {
            VaultSession.lock()
            raw.fill(0)
            prf.fill(0)
        }
    }

    check("manual entry drafts assemble every offerable type through one builder") {
        // Both dialogs clean the typed secret first: wrapping whitespace is a typing artefact.
        val totp = EntryDraft.create(Entry.OTPType.TOTP, "issuer", "label",
            EntryDraft.sanitizeSecret(Entry.OTPType.TOTP, "JBSW Y3DP\nEHPK 3PXP"),
            " 8 ", " 45 ", TokenCalculator.HashAlgorithm.SHA1)
        val hotp = EntryDraft.create(Entry.OTPType.HOTP, "issuer", "label",
            "JBSWY3DPEHPK3PXP", "6", "17", TokenCalculator.HashAlgorithm.SHA256)
        val note = EntryDraft.create(Entry.OTPType.NOTE, "issuer", "label",
            "two\nlines", "nonsense", "", TokenCalculator.HashAlgorithm.SHA1)
        val motp = EntryDraft.create(Entry.OTPType.MOTP, "issuer", "label",
            "raw seed", "nonsense", "", TokenCalculator.HashAlgorithm.SHA1, pin = "1234")
        try {
            expect(totp.getDigits() == 8 && totp.getPeriod() == 45 && totp.getAlgorithm() == TokenCalculator.HashAlgorithm.SHA1,
                    { "TOTP draft lost its typed parameters: ${totp.getDigits()}/${totp.getPeriod()}" })
            expect(hotp.getCounter() == 17L, { "HOTP draft did not read the counter: ${hotp.getCounter()}" })
            expect(note.getNote() == "two\nlines" && note.getDigits() == TokenCalculator.TOTP_DEFAULT_DIGITS,
                    { "a note kept OTP parameters it cannot use" })
            expect(motp.getSecretEncoded() == "raw seed" && motp.getPin() == "1234",
                    { "mOTP draft changed its raw seed or lost its PIN" })
            // A new entry is stamped as used now; an edited draft keeps the stamp it was given.
            expect(totp.getLastUsed() == 0L && totp.getUsedFrequency() == 0L,
                    { "an edit draft was stamped as new" })
            val fresh = EntryDraft.create(Entry.OTPType.TOTP, "issuer", "label",
                "JBSWY3DPEHPK3PXP", "6", "30", TokenCalculator.HashAlgorithm.SHA1, newEntry = true)
            try {
                expect(fresh.getLastUsed() > 0L, { "a new draft was not stamped as used now" })
            } finally { fresh.destroy() }
            // Unparsable form fields are a rejection the dialog can report, not a crash.
            var rejected = 0
            for (bad in listOf("six", "", "6.0")) {
                try {
                    EntryDraft.create(Entry.OTPType.TOTP, "issuer", "label", "JBSWY3DPEHPK3PXP",
                        bad, "30", TokenCalculator.HashAlgorithm.SHA1)
                } catch (_: IllegalArgumentException) { rejected++ }
            }
            expect(rejected == 3, { "only $rejected of 3 unparsable digits fields were rejected" })
            try {
                EntryDraft.create(Entry.OTPType.EMAIL, "issuer", "label", "{}", "6", "30",
                    TokenCalculator.HashAlgorithm.SHA1)
                throw AssertionError("the draft builder assembled an email entry")
            } catch (_: IllegalArgumentException) { }
        } finally {
            totp.destroy(); hotp.destroy(); note.destroy(); motp.destroy()
        }
    }

    check("Argon2id credentials and backups round-trip while legacy PBKDF2 remains readable") {
        val fixture = SettingsFixture()
        val prepared = fixture.settings.prepareAuthCredentials("argon2id-passphrase")
        expect(prepared.key.size == 32 &&
            prepared.kdf == Constants.KDF_ARGON2ID &&
            prepared.memoryKiB == Constants.ARGON2_MEMORY_KIB &&
            prepared.iterations == Constants.ARGON2_ITERATIONS &&
            prepared.parallelism == Constants.ARGON2_PARALLELISM,
            { "prepared credentials did not use Argon2id profile" })
        expect(fixture.settings.commitVaultSettings(
            "tx-argon2id", Constants.EncryptionType.PASSWORD, Constants.AuthMethod.PASSWORD, prepared, true),
            { "commitVaultSettings failed for Argon2id" })
        expect(fixture.settings.getAuthKdf() == Constants.KDF_ARGON2ID, { "stored KDF was not argon2id" })
        val derived = fixture.settings.deriveVaultCredentials("argon2id-passphrase")
        val derivedVerifier = android.util.Base64.encodeToString(derived.password, android.util.Base64.URL_SAFE)
        expect(java.security.MessageDigest.isEqual(prepared.key, derived.key) &&
            derivedVerifier == prepared.verifier,
            { "Settings.deriveVaultCredentials did not match Argon2id prepared material" })
        derived.key?.fill(0)
        derived.password?.fill(0)
        prepared.destroy()

        // Legacy PBKDF2 vault settings without auth_kdf continue to derive through PBKDF2.
        val legacyFixture = SettingsFixture()
        val legacySalt = ByteArray(16) { it.toByte() }
        val legacyDerived = EncryptionHelper.generatePBKDF2Credentials("legacy-pass", legacySalt, 4096)
        legacyFixture.settings.setSalt(legacySalt)
        legacyFixture.settings.setIterations(4096)
        legacyFixture.seed(R.string.settings_key_auth_password_hash,
            android.util.Base64.encodeToString(legacyDerived.password!!, android.util.Base64.URL_SAFE))
        expect(legacyFixture.settings.getAuthKdf() == Constants.KDF_PBKDF2,
            { "unset auth_kdf did not default to pbkdf2" })
        val reopenedLegacy = legacyFixture.settings.deriveVaultCredentials("legacy-pass")
        expect(java.security.MessageDigest.isEqual(legacyDerived.key, reopenedLegacy.key) &&
            java.security.MessageDigest.isEqual(legacyDerived.password, reopenedLegacy.password),
            { "legacy PBKDF2 settings failed to derive" })
        reopenedLegacy.key?.fill(0)
        reopenedLegacy.password?.fill(0)
        legacyDerived.key?.fill(0)
        legacyDerived.password?.fill(0)

        val sealed = com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec.seal("backup-pass", "[{\"label\":\"a\"}]")
        val header = EncryptedBackupHeader.parse(sealed)
        expect(header.isArgon2id() && header.getMemoryKiB() == Constants.ARGON2_MEMORY_KIB &&
            header.getIterations() == Constants.ARGON2_ITERATIONS &&
            header.getParallelism() == Constants.ARGON2_PARALLELISM,
            { "EncryptedBackupCodec.seal did not write Argon2id header" })
        expect(com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec.open("backup-pass", sealed) == "[{\"label\":\"a\"}]",
            { "EncryptedBackupCodec.open failed on Argon2id backup" })
    }

    check("every Material element reads the one palette, type scale and corner scale") {
        // Type styles require the same Inter registration as production. Here resource Font and
        // the composition calls are stubs: this checks initialization order, not font rendering.
        com.fairuniversal.offlineotp.ui.theme.ForestTheme { }
        // Type: Material's roles are the app's own styles. A dialog title, a confirm button, a text
        // field's label and a checkbox all resolve through these, so a mismatch shows up as three
        // sizes on one screen.
        expect(forestTypography.bodyLarge === ForestType.body,
            { "Material body text is not ForestType.body" })
        expect(forestTypography.bodySmall === ForestType.subtitle,
            { "Material small body text is not ForestType.subtitle" })
        expect(forestTypography.headlineSmall === ForestType.title,
            { "a dialog title is not the app's title style" })
        expect(forestTypography.titleLarge === ForestType.title,
            { "a large title is not the app's title style" })
        expect(forestTypography.labelLarge === ForestType.navAction,
            { "a dialog or wizard action is not the app's action style" })
        expect(forestTypography.labelMedium === ForestType.label,
            { "a Material label is not the app's label style" })
        // The sizes themselves are generated, so the native text appearances and these styles name
        // the same numbers: a native button and a shared dialog action cannot be two sizes.
        expect(ForestType.title.fontSize.value == ForestTypeScale.title.toFloat() &&
            ForestType.navAction.fontSize.value == ForestTypeScale.navAction.toFloat() &&
            ForestType.body.fontSize.value == ForestTypeScale.body.toFloat() &&
            ForestType.label.fontSize.value == ForestTypeScale.label.toFloat() &&
            ForestType.mono.fontSize.value == ForestTypeScale.mono.toFloat(),
            { "a type style does not read the generated scale" })
        // Inter is the only face: every style names it, and the digits that must not jog carry
        // tabular figures rather than the old platform monospace.
        expect(listOf(ForestType.title, ForestType.section, ForestType.navAction, ForestType.subtitle,
                ForestType.body, ForestType.code, ForestType.previousCode, ForestType.label,
                ForestType.tab, ForestType.mono).all { it.fontFamily != null },
            { "a type style does not name the bundled Inter family" })
        expect(ForestType.code.fontFeatureSettings == "tnum" &&
            ForestType.previousCode.fontFeatureSettings == "tnum" &&
            ForestType.mono.fontFeatureSettings == "tnum",
            { "the tabular figures are missing from the digits that must not jog" })
        expect(ForestTypeScale.title == 20 && ForestTypeScale.navAction == 16 &&
            ForestTypeScale.body == 14 && ForestTypeScale.label == 12,
            { "the generated type scale drifted from 20/16/14/12" })

        // Colour: every role is a palette entry. A role left to Material's baseline is a purple-grey
        // dialog, dropdown or field outline inside a green app.
        expect(forestColorScheme.surfaceContainer == ForestPalette.surface &&
            forestColorScheme.surfaceContainerHigh == ForestPalette.surfaceElevated &&
            forestColorScheme.surfaceContainerHighest == ForestPalette.surfaceVariant,
            { "a Material surface role is not an app surface" })
        expect(forestColorScheme.outline == ForestPalette.divider &&
            forestColorScheme.outlineVariant == ForestPalette.divider,
            { "a Material outline is not the app divider" })
        expect(forestColorScheme.onSurfaceVariant == ForestPalette.textSecondary &&
            forestColorScheme.onSurface == ForestPalette.textPrimary,
            { "Material content colours are not the app's text colours" })
        expect(forestColorScheme.inverseSurface == ForestPalette.thumbnailBackground &&
            forestColorScheme.inverseOnSurface == ForestPalette.backgroundDeep,
            { "an inverted Material surface is not the palette's light tone" })
        expect(forestColorScheme.primaryContainer == ForestPalette.colorPrimaryVariant &&
            forestColorScheme.scrim == ForestPalette.scrim &&
            forestColorScheme.error == ForestPalette.warning,
            { "a Material container, scrim or error role is not a palette entry" })

        // Corners: Material's five roles are the three generated radii.
        expect(forestShapes.extraSmall === ForestShape.chip && forestShapes.small === ForestShape.chip,
            { "a small Material shape is not the chip radius" })
        expect(forestShapes.medium === ForestShape.card && forestShapes.large === ForestShape.card,
            { "a card Material shape is not the card radius" })
        expect(forestShapes.extraLarge === ForestShape.dialog,
            { "a dialog Material shape is not the dialog radius" })
        expect(ForestShape.chipDp == 8 && ForestShape.cardDp == 12 && ForestShape.dialogDp == 16,
            { "the generated corner scale changed" })
    }

    check("one shared reader opens every backup family the wizard restores") {
        val engine = com.fairuniversal.offlineotp.domain.VaultCryptoEngine(
            com.fairuniversal.offlineotp.Utilities.JvmVaultCryptoPrimitives)
        val shared = com.fairuniversal.offlineotp.domain.BackupDocumentOpen(engine)
        val document = "[$STORED_ENTRY_JSON]"

        // This app's own export, written by the JVM writer, read by the shared opener.
        val exported = com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec.seal("backup-pass", document)
        for (format in listOf("auto", "vault-copy")) {
            val opened = shared.open("backup-pass", exported, format)
            expect(opened.take() == document, { "the shared opener lost the Argon2id export ($format)" })
        }
        expect(shared.open("backup-pass-wrong", exported, "auto").failure ==
            com.fairuniversal.offlineotp.domain.BackupDocumentFailure.PASSWORD,
            { "a wrong password was not reported as one" })

        // andOTP 0.6.3+ (and the OfflineOTP export written before Argon2id, which is its bytes):
        // BE32 iterations, 12-byte salt, then nonce + ciphertext + tag from PBKDF2-HMAC-SHA1.
        val salt = ByteArray(12) { (it + 1).toByte() }
        val nonce = ByteArray(12) { (it + 7).toByte() }
        val iterations = 10_000
        val key = com.fairuniversal.offlineotp.Utilities.JvmVaultCryptoPrimitives.pbkdf2(
            "andotp-pass".encodeToByteArray(), salt, iterations)
        val body = engine.seal(document.encodeToByteArray(), key, nonce, byteArrayOf())
        val header = ByteArray(4) { ((iterations ushr (24 - it * 8)) and 255).toByte() }
        val andotp = header + salt + body
        key.fill(0)
        for (format in listOf("auto", "andotp")) {
            expect(shared.open("andotp-pass", andotp, format).take() == document,
                { "the shared opener lost the PBKDF2 backup ($format)" })
        }
        // Naming the app's own family refuses it before any password is used — the wrong-answer the
        // first-run picker used to make the only possible one.
        expect(shared.open("andotp-pass", andotp, "vault-copy").failure ==
            com.fairuniversal.offlineotp.domain.BackupDocumentFailure.FORMAT,
            { "vault-copy accepted a PBKDF2 backup" })
        expect(com.fairuniversal.offlineotp.Utilities.EncryptedBackupCodec.openSelected(
            "andotp-pass", andotp, "auto") == document,
            { "the JVM doorway did not reach the shared reader" })

        // A copied vault container: the shared sealer, both readers.
        val vaultSalt = ByteArray(16) { (it * 3 + 1).toByte() }
        val descriptor = requireNotNull(com.fairuniversal.offlineotp.domain.VaultProtocol().makeVaultHeader(
            kdf = "argon2id", salt = vaultSalt, memoryKiB = 65_536, iterations = 3, parallelism = 4).header).bytes()
        // The container key is half of the 64-byte tag: key ‖ verifier, as a stored credential is.
        val derived = engine.argon2id("vault-pass", vaultSalt, 65_536, 3, 4, 64)
        val containerKey = derived.copyOfRange(0, 32)
        derived.fill(0)
        val sealed = requireNotNull(com.fairuniversal.offlineotp.domain.VaultContainerCrypto(engine)
            .seal(document.encodeToByteArray(), containerKey, descriptor).bytes())
        containerKey.fill(0)
        expect(com.fairuniversal.offlineotp.Utilities.VaultContainer.open("vault-pass", sealed)
            .decodeToString() == document, { "the JVM container reader disagreed with the shared sealer" })
        expect(shared.open("vault-pass", sealed, "vault-copy").take() == document,
            { "the shared opener lost a copied vault container" })
        expect(shared.open("vault-pass", sealed, "andotp").failure ==
            com.fairuniversal.offlineotp.domain.BackupDocumentFailure.FORMAT,
            { "andotp accepted a vault container" })
    }

    check("SSHBoss credential interchange enriches linked keys and decrypts sshboss1$ vectors") {
        val masterKey = ByteArray(32) { it.toByte() }
        val sshboss1Token =
            "sshboss1\$EBESExQVFhcYGRobHB0eHzfSflhWKtrxw7CWXQ0tev2ZLbtAnV4q7VdVGwhxs1mlFY7+Uj/fcrlOxw/OFYgAoQ=="
        expect(com.fairuniversal.offlineotp.Utilities.SshBossCredentials.decryptSshBoss1Password(sshboss1Token, masterKey) == "S3cr3t!Pass#2026",
            { "sshboss1$ decryption disagreed with SSHBoss reference vector" })

        val sshKey = Entry.sshKey(
            "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIEdge root@edge.example",
            "-----BEGIN OPENSSH PRIVATE KEY-----\nZWRnZS1rZXk=\n-----END OPENSSH PRIVATE KEY-----\n",
            "",
            "Edge Node [SSHBoss SSH key]",
            com.fairuniversal.offlineotp.Utilities.SshConnection.of("edge.example", 2222, "root", "")
        )
        val linkedSession = Entry.passwordFields(
            "Edge Node",
            "",
            listOf(
                "url" to "sftp://edge.example:2222",
                "username" to "root",
                "password" to "S3cr3t!Pass#2026",
                com.fairuniversal.offlineotp.Utilities.SshBossCredentials.SESSION_JSON_COLUMN to
                    "{\"name\":\"Edge Node\",\"protocol\":\"sftp\",\"host\":\"edge.example\",\"port\":2222,\"username\":\"root\"}",
                com.fairuniversal.offlineotp.Utilities.SshBossCredentials.SSH_KEY_LABEL_COLUMN to "Edge Node [SSHBoss SSH key]"
            )
        )
        val plainExport = com.fairuniversal.offlineotp.Utilities.SshBossCredentials.exportPlain(listOf(sshKey, linkedSession))
        val importedDocument = try {
            com.fairuniversal.offlineotp.domain.SshBossInterchangeCodec()
                .importDocument(plainExport.toString(java.nio.charset.StandardCharsets.UTF_8))
        } finally { plainExport.fill(0) }
        val roundTripped = DatabaseHelper.stringToEntries(importedDocument)
        expect(roundTripped.size == 2 &&
            roundTripped.single { it.isSshKey() }.getSshConnection()?.password == "S3cr3t!Pass#2026" &&
            roundTripped.single { it.isPassword() }.getPasswordFields().value("password") == "S3cr3t!Pass#2026",
            { "SSHBoss credential import did not enrich linked SSH key password" })

        roundTripped.forEach { it.destroy() }
        sshKey.destroy()
        linkedSession.destroy()
    }

    check("automatic backup retention prunes only this app's old automatic backups") {
        val uuidEnd = "-9b4d-4f6a-8e21-7c5d0b9a1e33"
        val treeUri = contentUri("tree", "retention-folder")
        val deleted = ArrayList<String>()
        val documents = ArrayList<DocumentFile>()
        // Fixed timestamps so the plan is deterministic: older index = older file.
        fun add(name: String, modified: Long, deletable: Boolean = true) {
            documents.add(object : DocumentFile() {
                override fun getUri(): Uri = contentUri("document", name)
                override fun getName(): String = name
                override fun lastModified(): Long = modified
                override fun isDirectory(): Boolean = false
                override fun delete(): Boolean {
                    if (!deletable) return false
                    deleted.add(name)
                    return true
                }
            })
        }
        for (i in 1..6) add("otp_accounts_0000000$i$uuidEnd.json.aes", i * 1_000L)
        // A user's own dated export and unrelated files are older than everything and must survive.
        add("otp_accounts_2026-01-01_00-00-00.json.aes", 1L)
        add("otp_accounts.json.aes", 1L)
        add("holiday.jpg", 1L)
        // An automatic backup the provider refuses to delete: it is the oldest, so it is in the
        // plan, and the run must count the refusal instead of claiming success. (A timestamp of 0
        // would mean "unknown" and would be treated as newest — covered by the unit test.)
        add("otp_accounts_00000000$uuidEnd.json.aes", 500L, deletable = false)
        val tree = object : DocumentFile() {
            override fun getUri(): Uri = treeUri
            override fun delete(): Boolean = false
            override fun listFiles(): Array<DocumentFile> = documents.toTypedArray()
        }
        DocumentFile.treeFactory = { _, _ -> tree }
        val context = BackupSettingsContext(FakeResolver())
        val fixture = SettingsFixture(context)
        try {
            // Off by default: nothing is deleted and the setting reads as "keep everything".
            expect(fixture.settings.getAutoBackupKeepCount() == 0, { "retention must default to off" })
            expect(AutomaticBackupPruner.pruneTree(context, treeUri, 0).deleted == 0 && deleted.isEmpty(),
                { "retention off deleted files" })

            // Keep 3: the 7 automatic backups leave the 3 newest and delete the 4 oldest.
            deleted.clear()
            val result = AutomaticBackupPruner.pruneTree(context, treeUri, 3)
            expect(result.deleted == 3 && result.failed == 1,
                { "unexpected prune result $result" })
            expect(deleted.all { it.startsWith("otp_accounts_0000000") },
                { "a non-automatic file was pruned: $deleted" })
            expect("otp_accounts_00000004$uuidEnd.json.aes" !in deleted &&
                "otp_accounts_00000005$uuidEnd.json.aes" !in deleted &&
                "otp_accounts_00000006$uuidEnd.json.aes" !in deleted,
                { "the newest copies were pruned: $deleted" })
            expect("otp_accounts_2026-01-01_00-00-00.json.aes" !in deleted &&
                "otp_accounts.json.aes" !in deleted && "holiday.jpg" !in deleted,
                { "a user file was pruned: $deleted" })

            // A provider refusal is counted, never reported as success, and never retried blindly.
            expect(deleted.none { it == "otp_accounts_00000000$uuidEnd.json.aes" },
                { "the read-only copy was reported as deleted" })

            // A newly verified document can have the oldest timestamp after clock rollback.
            deleted.clear()
            val protected = contentUri("document", "otp_accounts_00000001$uuidEnd.json.aes")
            AutomaticBackupPruner.pruneTree(context, treeUri, 3, protectedUri = protected)
            expect("otp_accounts_00000001$uuidEnd.json.aes" !in deleted && deleted.size == 2,
                { "retention removed the just-verified copy: $deleted" })

            // Cancellation during a delete stops before any subsequent provider mutation.
            deleted.clear()
            var allowed = true
            var removals = 0
            val revoking = object : DocumentFile() {
                override fun getUri(): Uri = treeUri
                override fun delete() = false
                override fun listFiles(): Array<DocumentFile> = (1..4).map { index ->
                    object : DocumentFile() {
                        override fun getUri() = contentUri("document", "revoke-$index")
                        override fun getName() = "otp_accounts_0000000$index$uuidEnd.json.aes"
                        override fun lastModified() = index * 1000L
                        override fun isDirectory() = false
                        override fun delete(): Boolean { removals++; allowed = false; return true }
                    }
                }.toTypedArray()
            }
            DocumentFile.treeFactory = { _, _ -> revoking }
            val revoked = AutomaticBackupPruner.pruneTree(context, treeUri, 1,
                java.util.function.BooleanSupplier { allowed })
            expect(removals == 1 && revoked.deleted == 1, { "revoked retention kept deleting" })
            // Provider metadata may change between listing and mutation. Preserve both renamed
            // documents and objects that became directories rather than deleting recursively.
            for (becomesDirectory in listOf(true, false)) {
                var unsafeDeletes = 0
                val morphing = object : DocumentFile() {
                    override fun getUri() = treeUri
                    override fun delete() = false
                    override fun listFiles(): Array<DocumentFile> = (1..3).map { index ->
                        object : DocumentFile() {
                            private var names = 0
                            private var kinds = 0
                            override fun getUri() = contentUri("document", "morph-$index")
                            override fun getName(): String {
                                names++
                                return if (!becomesDirectory && names > 1) "manual-export.aes"
                                else "otp_accounts_0000000$index$uuidEnd.json.aes"
                            }
                            override fun lastModified() = index * 1000L
                            override fun isDirectory(): Boolean { kinds++; return becomesDirectory && kinds > 1 }
                            override fun delete(): Boolean { unsafeDeletes++; return true }
                        }
                    }.toTypedArray()
                }
                DocumentFile.treeFactory = { _, _ -> morphing }
                val result = AutomaticBackupPruner.pruneTree(context, treeUri, 1)
                expect(unsafeDeletes == 0 && result.failed == 2, { "changed provider objects were deleted" })
            }
            DocumentFile.treeFactory = { _, _ -> tree }

            // The stored setting is read through the core normalizer.
            fixture.seed(R.string.settings_key_auto_backup_keep, "10")
            expect(fixture.settings.getAutoBackupKeepCount() == 10, { "stored retention was not read" })
            fixture.seed(R.string.settings_key_auto_backup_keep, "9999")
            expect(fixture.settings.getAutoBackupKeepCount() == 0,
                { "an out-of-range retention must fall back to keeping everything" })
            fixture.seed(R.string.settings_key_auto_backup_keep, "not a number")
            expect(fixture.settings.getAutoBackupKeepCount() == 0,
                { "an unparsable retention must fall back to keeping everything" })
        } finally {
            DocumentFile.treeFactory = null
        }
    }

    check("browser passwords can be edited and re-exported without losing their columns") {
        // The same CSV the browser import accepts, one row per browser dialect.
        val chrome = ("name,url,username,password,note\n"
                + "Site,https://site.test,alice,s3cret,first note\n").toByteArray()
        val firefox = ("url,username,password,httpRealm,formActionOrigin,guid\n"
                + "https://ff.test,bob,ffpw,,,ABC-123\n").toByteArray()
        val safari = ("Title,URL,Username,Password,Notes,OTPAuth\n"
                + "Site,https://site.test,alice,pw,note,otpauth://example\n").toByteArray()
        fun entry(bytes: ByteArray): Entry =
            PasswordImport.prepare(bytes, "passwords.csv", PasswordImport.Mode.INDIVIDUAL).single()

        val chromeEntry = entry(chrome)
        val firefoxEntry = entry(firefox)
        val safariEntry = entry(safari)
        val session = Entry.passwordFields("alice@host", "host",
            listOf("url" to "ssh://host:22", "username" to "alice", "password" to "pw",
                "sshboss_session_json" to "{}"))
        try {
            // Only browser-shaped column sets may leave as a browser CSV: a SSHBoss session would
            // lose its session JSON, so it is refused instead of silently flattened.
            val chromeSupport = PasswordCsvExport.support(chromeEntry)
            expect(chromeSupport is PasswordCsvExport.Support.Exportable &&
                (chromeSupport as PasswordCsvExport.Support.Exportable).dialect == PasswordCsvExport.Dialect.CHROME,
                { "a Chrome import was not recognised as a Chrome CSV: $chromeSupport" })
            expect((PasswordCsvExport.support(firefoxEntry) as PasswordCsvExport.Support.Exportable).dialect ==
                PasswordCsvExport.Dialect.FIREFOX, { "a Firefox import lost its dialect" })
            expect((PasswordCsvExport.support(safariEntry) as PasswordCsvExport.Support.Exportable).dialect ==
                PasswordCsvExport.Dialect.SAFARI, { "a Safari import lost its dialect" })
            expect(PasswordCsvExport.support(session) is PasswordCsvExport.Support.Foreign,
                { "a SSHBoss session claimed a browser CSV form" })
            try {
                PasswordCsvExport.exportCsv(listOf(session), PasswordCsvExport.Dialect.FIREFOX)
                throw AssertionError("a foreign column set was exported")
            } catch (_: IllegalArgumentException) { }

            // A single entry keeps its own header: no column is renamed, added or dropped.
            val single = PasswordCsvExport.exportCsv(listOf(chromeEntry), PasswordCsvExport.Dialect.CHROME)
            val parsed = BrowserPasswordCsv.parse(single) as BrowserPasswordCsv.Result.Success
            expect(parsed.columns == chromeEntry.getPasswordFields().columns(),
                { "the exported header changed: ${parsed.columns}" })
            expect(parsed.rows.size == 1 && parsed.rows[0].valueAt(3) == "s3cret" &&
                parsed.rows[0].valueAt(4) == "first note",
                { "the exported row lost a column" })

            // Editing changes exactly the three shared fields, keeping notes, GUIDs and OTPAuth.
            val edited = PasswordCsvExport.withEditedFields(chromeEntry, username = "carol", password = "new pw")
            try {
                val fields = edited.getPasswordFields()
                expect(fields.value("username") == "carol" && fields.value("password") == "new pw" &&
                    fields.value("url") == "https://site.test" && fields.value("note") == "first note",
                    { "the edit touched an unrequested column" })
                expect(edited.getLabel() == "carol", { "the card label did not follow the username" })
                val safariEdited = PasswordCsvExport.withEditedFields(safariEntry, url = "https://moved.test")
                try {
                    expect(safariEdited.getPasswordFields().value("otpauth") == "otpauth://example",
                        { "editing dropped the stored OTPAuth column" })
                } finally { safariEdited.destroy() }
            } finally { edited.destroy() }

            // An empty password is refused rather than written as a login that cannot work.
            try {
                PasswordCsvExport.withEditedFields(chromeEntry, password = "")
                throw AssertionError("an empty password was accepted")
            } catch (_: IllegalArgumentException) { }

            // Mixed column sets still produce one importable file under the dialect's own header.
            val mixed = PasswordCsvExport.exportCsv(listOf(chromeEntry, safariEntry),
                PasswordCsvExport.Dialect.FIREFOX)
            val mixedParsed = BrowserPasswordCsv.parse(mixed) as BrowserPasswordCsv.Result.Success
            expect(mixedParsed.columns == PasswordCsvExport.canonicalHeader(PasswordCsvExport.Dialect.FIREFOX),
                { "a mixed export did not use the canonical header: ${mixedParsed.columns}" })
            expect(mixedParsed.rows[0].valueAt(0) == "https://site.test" &&
                mixedParsed.rows[1].valueAt(0) == "https://site.test",
                { "a mixed export lost an entry's URL" })

        } finally {
            chromeEntry.destroy(); firefoxEntry.destroy(); safariEntry.destroy(); session.destroy()
        }
    }

    // --- portable preferences export ---------------------------------------------------------
    // The codec's own semantics live in `PreferencesExportTest` (twelve cases, run by
    // compile-jvm-adapters.sh); what is executed here is the *Android* half, which the core suite cannot
    // reach: reading a real SharedPreferences store through the port and writing back into it.
    check("portable preferences export reads and writes the real Android store") {
        val fixture = SettingsFixture()
        // A setting the catalog declares, plus two the port must not touch.
        fixture.store.edit().putString("pref_auth", "password").apply()
        fixture.store.edit().putInt("pref_auth_inactivity_timeout", 600).apply()
        fixture.store.edit().putBoolean("pref_enable_screenshot", true).apply()
        fixture.store.edit().putString("pref_auth_salt", "device-salt").apply()
        val port = AndroidPreferencesPort(fixture.context, fixture.settings)

        // The enumeration is the store's, not the catalog's: a newer release's key is still seen
        // (and so lands in `skipped`) instead of vanishing.
        expect(port.storedKeys().contains("pref_auth_salt"),
            { "the port does not enumerate the whole store" })

        val plain = PreferencesExport.export(port, includeSecrets = false)
        expect(!plain.includesSecrets, { "a secrets-free export claimed to hold a secret" })
        expect(plain.keysWritten == 3, { "expected 3 portable settings, got ${plain.keysWritten}" })
        expect("device-salt" !in String(plain.bytes), { "a device-bound value reached the file" })
        expect("pref_auth_salt" !in String(plain.bytes), { "a device-bound key was named in the file" })
        // The salt is in the store but not in the file: the wrapped password cannot be attacked
        // offline, which is the whole reason it is device-bound.
        expect(fixture.store.getString("pref_auth_salt", null) == "device-salt",
            { "the fixture store is not the one the port read" })

        val roundTrip = SettingsFixture()
        roundTrip.store.edit().putString("pref_auth", "none").apply()
        roundTrip.store.edit().putInt("pref_auth_inactivity_timeout", 30).apply()
        val restore = PreferencesExport.import(plain.bytes, AndroidPreferencesPort(roundTrip.context, roundTrip.settings))
        expect(restore.applied == 3, { "expected 3 applied settings, got ${restore.applied}" })
        expect(roundTrip.store.getString("pref_auth", null) == "password",
            { "the imported value did not reach the store" })
        expect(roundTrip.store.getInt("pref_auth_inactivity_timeout", -1) == 600,
            { "the imported integer lost its type" })
        expect(roundTrip.store.getBoolean("pref_enable_screenshot", false),
            { "the imported boolean did not reach the store" })
        expect(roundTrip.store.getString("pref_auth_salt", null) == null,
            { "an import invented a device-bound value" })
        plain.zero()

        // A file for the desktop client is refused before a single write, so the store is intact.
        val foreign = PreferencesExport.export(port, includeSecrets = false,
            platform = PreferencesExport.PLATFORM_DESKTOP)
        val before = roundTrip.store.getAll().toMap()
        var refused = false
        try {
            PreferencesExport.import(foreign.bytes, AndroidPreferencesPort(roundTrip.context, roundTrip.settings))
        } catch (_: PreferencesExport.WrongPlatformException) {
            refused = true
        }
        expect(refused, { "a desktop document was applied to Android" })
        expect(roundTrip.store.getAll().toMap() == before, { "a refused import still wrote" })
        foreign.zero()

        // The one movable secret goes through Settings, so it stays wrapped by the Keystore.
        expect(port.readBackupPassword() == null, { "an unset backup password read back as a value" })
    }

    check("the removal prompt names an entry the way every client does") {
        // Android, desktop (removalConfirmationMessage) and iOS (the shared delete surface, spelled in
        // VaultOperationSurfaces.deleteEntry) all ask "remove the account \"<name>\"?" and all name it by
        // the label, or by the issuer when the label is blank. The shared rule is Entry.privacyTitle();
        // the adapter must use it, because getLabel() alone asked to remove the account "" for a scanned
        // entry.
        fun totp(issuer: String, label: String): Entry =
            Entry(Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, issuer, label,
                TokenCalculator.HashAlgorithm.SHA1)
        val labelled = totp("GitHub", "alice")
        val unlabelled = totp("GitHub", "")
        val anonymous = totp("", "")
        expect(labelled.privacyTitle() == "alice", { "a label identifies the entry" })
        expect(unlabelled.privacyTitle() == "GitHub", { "a blank label falls back to the issuer" })
        expect(unlabelled.privacyTitle() != unlabelled.getLabel(),
            { "the raw label is still blank, which is what the prompt used to print" })
        expect(anonymous.privacyTitle() == "", { "no label and no issuer names nothing" })
        for (entry in listOf(labelled, unlabelled, anonymous)) entry.destroy()

        // Read from the repository root, which is where run.sh starts this program.
        val adapter = java.io.File(
            "app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt").readText()
        val removal = adapter.substringAfter("fun removeItem(").substringBefore("\n    }\n")
        expect(removal.contains("dialogs.delete(entry.privacyTitle(),"),
            { "the Android removal prompt must use the shared identity rule" })
        expect(!removal.contains("dialogs.delete(entry.getLabel()"),
            { "the raw label re-introduces the empty-quote prompt" })
    }

    check("Android Edit dialog consolidates QR, keystrokes, artwork, details, and Delete across entry types") {
        val fixture = SettingsFixture()
        fixture.seed(R.string.settings_key_tap_single, "reveal")
        val activity = object : MainActivity() {
            override val resources: Resources get() = fixture.context.resources
            override fun getString(resId: Int): String = fixture.context.getString(resId)
        }
        val controller = withPoisonedTransaction {
            SandboxHarness(activity).controller
        }
        val source = AndroidVaultController::class.java.getDeclaredField("entries").apply { isAccessible = true }
            .get(controller) as EntryList
        val hotp = Entry(Entry.OTPType.HOTP, ENTRY_SEED, 3L, 6, "GitHub", "alice",
            TokenCalculator.HashAlgorithm.SHA1).apply { setDetailsVisible(true) }
        val pw = com.fairuniversal.offlineotp.Utilities.PasswordImport.prepare(
            "name,url,username,password,note\nGitHub,https://github.com,alice,pw-123,ops-note\n".toByteArray(),
            "chrome.csv",
            com.fairuniversal.offlineotp.Utilities.PasswordImport.Mode.INDIVIDUAL
        ).single().apply { setDetailsVisible(true) }
        val key = SecretKeySpec(ByteArray(32) { 5 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        controller.encryptionKey = key
        source.addEntry(hotp)
        source.addEntry(pw)
        controller.refreshSearch()
        controller.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.OTP)
        controller.setSearchQuery("")
        val strings = com.fairuniversal.offlineotp.ui.vault.VaultStrings.English
        val composeView = com.fairuniversal.offlineotp.ui.vault.VaultViewHost(strings, com.fairuniversal.offlineotp.ui.vault.VaultActions()
        )
        controller.attachComposeEditor(composeView)
        val editorField = com.fairuniversal.offlineotp.ui.vault.VaultViewHost::class.java
            .getDeclaredField("editor\$delegate").apply { isAccessible = true }
        val pwEditorField = com.fairuniversal.offlineotp.ui.vault.VaultViewHost::class.java
            .getDeclaredField("passwordEditor\$delegate").apply { isAccessible = true }
        try {
            // Reveal HOTP and open Edit: editor provides QR, Share as keystrokes, and Delete.
            val otpFrame = controller.composeFrame(60_000L, strings)!!
            expect(otpFrame.perform(hotp.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.TOGGLE_REVEAL),
                { "HOTP reveal failed" })
            val revealedOtpFrame = controller.composeFrame(60_000L, strings)!!
            expect(revealedOtpFrame.perform(hotp.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.EDIT),
                { "HOTP EDIT failed" })
            val editorState = (editorField.get(composeView) as androidx.compose.runtime.MutableState<*>).value!!
            expect(editorState.javaClass.getDeclaredField("onShowQrCode").apply { isAccessible = true }.get(editorState) != null,
                { "OTP Edit missing Show QR code callback" })
            expect(editorState.javaClass.getDeclaredField("onShareKeystrokes").apply { isAccessible = true }.get(editorState) != null,
                { "OTP Edit missing Share as keystrokes callback" })
            expect(editorState.javaClass.getDeclaredField("onDelete").apply { isAccessible = true }.get(editorState) != null,
                { "OTP Edit missing Delete callback" })

            // Switch to Passwords: non-OTP entries start revealed, toggle hides canEditPassword, toggle back restores it.
            controller.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.PASSWORDS)
            val pwFrame = controller.composeFrame(60_000L, strings)!!
            expect(pwFrame.state.cards.single().canEditPassword,
                { "Revealed password card did not expose canEditPassword" })
            expect(pwFrame.perform(pw.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.TOGGLE_REVEAL),
                { "Password hide failed" })
            val hiddenPwFrame = controller.composeFrame(60_000L, strings)!!
            expect(!hiddenPwFrame.state.cards.single().canEditPassword,
                { "Concealed password card still exposed canEditPassword" })
            expect(hiddenPwFrame.perform(pw.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.TOGGLE_REVEAL),
                { "Password re-reveal failed" })
            val revealedPwFrame = controller.composeFrame(60_000L, strings)!!
            expect(revealedPwFrame.state.cards.single().canEditPassword,
                { "Re-revealed password card did not expose canEditPassword" })
            expect(revealedPwFrame.perform(pw.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.EDIT),
                { "Password EDIT failed" })
            val pwEditorState = (pwEditorField.get(composeView) as androidx.compose.runtime.MutableState<*>).value!!
            expect(pwEditorState.javaClass.getDeclaredField("onDelete").apply { isAccessible = true }.get(pwEditorState) != null,
                { "Password Edit missing Delete callback" })
        } finally {
            composeView.clear()
            controller.lockEntries()
            VaultSession.lock()
        }
    }

    check("Android revealed and hidden states persist across reloads edits and tap-to-reveal without reverting") {
        val fixture = SettingsFixture()
        fixture.seed(R.string.settings_key_tap_single, "reveal")
        fixture.seed(R.string.settings_key_tap_double, "nothing")
        val adapter = SandboxHarness(fixture.context)
        val controller = adapter.controller
        val entriesField = AndroidVaultController::class.java.getDeclaredField("entries").apply { isAccessible = true }
        val overridesField = AndroidVaultController::class.java.getDeclaredField("composeRevealOverrides").apply { isAccessible = true }
        val keysField = AndroidVaultController::class.java.getDeclaredField("composeVisibilityKeys").apply { isAccessible = true }
        val source = entriesField.get(controller) as EntryList
        val key = SecretKeySpec(ByteArray(32) { 19 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        controller.encryptionKey = key
        fun reloadInPlace(target: AndroidVaultController) {
            val list = entriesField.get(target) as EntryList
            val snapshots = list.getEntries().map { it.toJSON() }
            (overridesField.get(target) as MutableMap<*, *>).clear()
            (keysField.get(target) as MutableMap<*, *>).clear()
            for (old in list.getEntries()) old.destroy()
            list.updateEntries(ArrayList(), false)
            list.updateEntries(ArrayList(snapshots.map { Entry(it) }), true)
            target.setSearchQuery("")
        }
        val totp = Entry("otpauth://totp/GitHub:alice?secret=JBSWY3DPEHPK3PXP&issuer=GitHub").apply { setDetailsVisible(true) }
        val note = Entry(Entry.OTPType.NOTE, "recovery body", "Ops", "note-one").apply { setDetailsVisible(true) }
        source.addEntry(totp)
        source.addEntry(note)
        val strings = com.fairuniversal.offlineotp.ui.vault.VaultStrings.English
        try {
            // TOTP starts hidden under tap_single=reveal until explicitly revealed; reveal it via card tap, verify no auto-hide task, and verify reload keeps it revealed.
            controller.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.OTP)
            controller.setSearchQuery("")
            val otpInitial = controller.composeFrame(60_000L, strings)!!
            expect(!otpInitial.state.cards.single().revealed, { "TOTP should start hidden under tap_single=reveal" })
            expect(otpInitial.perform(otpInitial.state.cards.single().id, com.fairuniversal.offlineotp.View.AndroidCardCommand.SINGLE_TAP),
                { "SINGLE_TAP reveal failed" })
            val liveTotp = source.getEntries().first { it.isTimeBased() }
            expect(liveTotp.getHideTask() == null, { "SINGLE_TAP scheduled an auto-hide timer" })
            expect(controller.composeFrame(60_000L, strings)!!.state.cards.single().revealed, { "TOTP did not reveal" })
            reloadInPlace(controller)
            controller.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.OTP)
            expect(controller.composeFrame(60_000L, strings)!!.state.cards.single().revealed,
                { "Revealed TOTP reverted to hidden after reload" })

            // Hide both TOTP and Note and verify neither reverts to revealed across reload (onResume) or fresh controller.
            val otpBeforeHide = controller.composeFrame(60_000L, strings)!!
            expect(otpBeforeHide.perform(otpBeforeHide.state.cards.single().id, com.fairuniversal.offlineotp.View.AndroidCardCommand.TOGGLE_REVEAL),
                { "TOGGLE_REVEAL hide TOTP failed" })
            controller.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.NOTES)
            val noteBeforeHide = controller.composeFrame(60_000L, strings)!!
            expect(noteBeforeHide.state.cards.single().revealed, { "Note initial state" })
            expect(noteBeforeHide.perform(noteBeforeHide.state.cards.single().id, com.fairuniversal.offlineotp.View.AndroidCardCommand.SINGLE_TAP),
                { "SINGLE_TAP hide Note failed" })
            expect(!controller.composeFrame(60_000L, strings)!!.state.cards.single().revealed, { "Note did not hide" })

            reloadInPlace(controller)
            controller.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.OTP)
            expect(!controller.composeFrame(60_000L, strings)!!.state.cards.single().revealed,
                { "Hidden TOTP reverted to revealed after reload" })
            controller.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.NOTES)
            expect(!controller.composeFrame(60_000L, strings)!!.state.cards.single().revealed,
                { "Hidden Note reverted to revealed after reload" })

            // Fresh controller instance (app restart / activity recreate) also preserves hidden and revealed states.
            val restarted = SandboxHarness(fixture.context).controller
            restarted.encryptionKey = key
            val restartedList = entriesField.get(restarted) as EntryList
            restartedList.updateEntries(ArrayList(source.getEntries().map { Entry(it.toJSON()) }), true)
            restarted.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.NOTES)
            restarted.setSearchQuery("")
            expect(!restarted.composeFrame(60_000L, strings)!!.state.cards.single().revealed,
                { "Hidden Note reverted to revealed on fresh controller" })
            restarted.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.OTP)
            expect(!restarted.composeFrame(60_000L, strings)!!.state.cards.single().revealed,
                { "Hidden TOTP reverted to revealed on fresh controller" })
            restarted.lockEntries()
        } finally {
            controller.lockEntries()
            VaultSession.lock()
        }
    }

    check("Android display settings tolerate newer tokens without crashing or changing stored values") {
        val fixture = SettingsFixture()
        val settings = fixture.settings
        val keys = listOf(R.string.settings_key_card_layout,
            R.string.settings_key_label_display,
            R.string.settings_key_tap_single, R.string.settings_key_tap_double,
            R.string.settings_key_split_group_size)
        val priorLocale = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale("tr", "TR"))
            for (unknown in listOf("future-mode", "", "2147483648", "-1")) {
                keys.forEach { fixture.seed(it, unknown) }
                expect(settings.getCardLayout() == Constants.CardLayouts.DEFAULT, { "invalid layout fallback" })
                expect(settings.getLabelDisplay() == Constants.LabelDisplay.TRUNCATE, { "invalid label fallback" })

                expect(settings.getTapSingle() == Constants.TapMode.NOTHING && settings.getTapDouble() == Constants.TapMode.NOTHING,
                    { "unknown tap must not copy or reveal secrets" })
                expect(settings.getTokenSplitGroupSize() == 3, { "invalid grouping fallback" })
                keys.forEach { expect(fixture.store.getString(settingsKey(it), null) == unknown, { "read rewrote newer setting" }) }
            }
            fixture.seed(R.string.settings_key_card_layout, " compact ")
            fixture.seed(R.string.settings_key_split_group_size, " 2 ")
            expect(settings.getCardLayout() == Constants.CardLayouts.COMPACT, { "known padded layout lost" })

            expect(settings.getTokenSplitGroupSize() == 2, { "known grouping lost" })
            fixture.store.edit().putStringSet(settingsKey(R.string.settings_key_search_includes), setOf("issuer", "future")).commit()
            expect(settings.getSearchValues() == listOf(Constants.SearchIncludes.ISSUER), { "unknown search token hid known field" })
            fixture.store.edit().putStringSet(settingsKey(R.string.settings_key_search_includes), setOf("future")).commit()
            expect(settings.getSearchValues().toSet() == Constants.SearchIncludes.values().toSet(), { "unknown search fields disabled search" })
        } finally { java.util.Locale.setDefault(priorLocale) }
    }

    check("default 10-minute inactivity timeout arms and locks down after 600 seconds without use") {
        expect(com.fairuniversal.offlineotp.ui.vault.AutoLockOptions.DEFAULT_SECONDS == 600,
            { "AutoLockOptions.DEFAULT_SECONDS must be 600" })
        expect(600 in com.fairuniversal.offlineotp.ui.vault.AutoLockOptions.seconds,
            { "AutoLockOptions.seconds must include 600" })
        val durationLabel = com.fairuniversal.offlineotp.ui.vault.AutoLockStrings().durationLabel
        expect(durationLabel(600) == "10 minutes", { "the shared default must say 10 minutes" })
        expect(durationLabel(60) == "1 minute" && durationLabel(1) == "1 second" &&
            durationLabel(0) == "Disabled" && durationLabel(90) == "90 seconds",
            { "the shared default must keep the singular forms and the disabled row" })

        val fixture = SettingsFixture()
        fixture.seed(R.string.settings_key_auth, "password")
        val settings = Settings(fixture.context)
        expect(settings.getAuthInactivity(), { "inactivity lock must be enabled by default" })
        expect(settings.getAuthInactivityDelay() == 600, { "inactivity delay must default to 600s" })

        val scheduler = FakeScheduler()
        var locked = 0
        val timers = ScreenTimerController(scheduler, Runnable {}, Runnable { locked++ })
        try {
            timers.restartInactivity(1000L * settings.getAuthInactivityDelay())
            scheduler.skip(599_000L)
            scheduler.advance(0)
            expect(!timers.hasInactivityExpired() && locked == 0, { "locked before 10 minutes elapsed" })
            scheduler.skip(1_000L)
            scheduler.advance(0)
            expect(locked == 1, { "10-minute inactivity callback did not fire lockdown" })
        } finally {
            timers.close()
        }
    }

    check("Android email details and stored password archive export are wired from shared Edit dialogs") {
        val fixture = SettingsFixture()
        var startedRequestCode = -1
        val activity = object : MainActivity() {
            override val resources: Resources get() = fixture.context.resources
            override fun getString(resId: Int): String = fixture.context.getString(resId)
            override fun startActivityForResult(intent: Intent, requestCode: Int) {
                startedRequestCode = requestCode
            }
        }
        val controller = withPoisonedTransaction {
            SandboxHarness(activity).controller
        }
        MainActivity::class.java.getDeclaredField("adapter").apply { isAccessible = true }.set(activity, controller)
        val source = AndroidVaultController::class.java.getDeclaredField("entries").apply { isAccessible = true }
            .get(controller) as EntryList
        val archiveBytes = "url,username,password\nhttps://example.org,bob,s3cr3t\n".toByteArray()
        val archive = Entry.passwordArchive("vault-export.csv", archiveBytes).apply { setDetailsVisible(true) }
        val email = com.fairuniversal.offlineotp.ui.vault.EmailEntryInput(
            address = "ops@example.org",
            incomingHost = "imap.example.org",
            incomingPort = "993",
            incomingUser = "ops@example.org",
            incomingPassword = "imap-secret",
            outgoingHost = "smtp.example.org",
            outgoingPort = "465",
            outgoingUser = "ops@example.org",
            outgoingPassword = "smtp-secret"
        ).build().apply { setDetailsVisible(true) }
        val key = SecretKeySpec(ByteArray(32) { 9 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        controller.encryptionKey = key
        source.addEntry(archive)
        source.addEntry(email)
        controller.refreshSearch()
        val strings = com.fairuniversal.offlineotp.ui.vault.VaultStrings.English
        val composeView = com.fairuniversal.offlineotp.ui.vault.VaultViewHost(strings, com.fairuniversal.offlineotp.ui.vault.VaultActions()
        )
        controller.attachComposeEditor(composeView)
        val emailEditorField = com.fairuniversal.offlineotp.ui.vault.VaultViewHost::class.java
            .getDeclaredField("emailEditor\$delegate").apply { isAccessible = true }
        val pwEditorField = com.fairuniversal.offlineotp.ui.vault.VaultViewHost::class.java
            .getDeclaredField("passwordEditor\$delegate").apply { isAccessible = true }
        val activeEmailField = AndroidVaultController::class.java
            .getDeclaredField("activeEmailDialog").apply { isAccessible = true }
        val exportNameField = MainActivity::class.java
            .getDeclaredField("passwordExportName").apply { isAccessible = true }
        val exportDigestField = MainActivity::class.java
            .getDeclaredField("passwordExportDigest").apply { isAccessible = true }
        try {
            controller.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.EMAILS)
            controller.setSearchQuery("")
            val emailFrame = controller.composeFrame(60_000L, strings)!!
            expect(emailFrame.perform(email.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.EDIT),
                { "EMAIL EDIT failed" })
            val emailEditor = (emailEditorField.get(composeView) as androidx.compose.runtime.MutableState<*>).value!!
            @Suppress("UNCHECKED_CAST")
            val viewDetails = emailEditor.javaClass.getDeclaredField("onViewDetails").apply { isAccessible = true }
                .get(emailEditor) as (() -> Unit)?
            expect(viewDetails != null, { "Email editor missing onViewDetails" })
            viewDetails!!.invoke()
            expect((emailEditorField.get(composeView) as androidx.compose.runtime.MutableState<*>).value == null,
                { "Email editor stayed open after onViewDetails" })
            expect(activeEmailField.get(controller) != null, { "Email details dialog did not open" })

            controller.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.PASSWORDS)
            val pwFrame = controller.composeFrame(60_000L, strings)!!
            expect(pwFrame.perform(archive.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.EDIT),
                { "PASSWORD_ARCHIVE EDIT failed" })
            val pwEditor = (pwEditorField.get(composeView) as androidx.compose.runtime.MutableState<*>).value!!
            @Suppress("UNCHECKED_CAST")
            val exportArchive = pwEditor.javaClass.getDeclaredField("onExportArchive").apply { isAccessible = true }
                .get(pwEditor) as (() -> Unit)?
            expect(exportArchive != null, { "Password archive editor missing onExportArchive" })
            exportArchive!!.invoke()
            expect(startedRequestCode == Constants.INTENT_MAIN_PASSWORD_EXPORT,
                { "Password archive export did not launch INTENT_MAIN_PASSWORD_EXPORT" })
            val stagedName = exportNameField.get(activity) as String?
            val stagedDigest = exportDigestField.get(activity) as String?
            expect(stagedName == "vault-export.csv" && !stagedDigest.isNullOrEmpty(),
                { "Password archive export did not stage name/digest" })
            val resolved = controller.findPasswordArchive(stagedName!!, stagedDigest!!)
            expect(resolved === archive, { "findPasswordArchive did not resolve exact archive" })
            expect(controller.passwordArchiveForExport(resolved!!, VaultSession.generation())!!.contentEquals(archiveBytes),
                { "Exported archive bytes mismatched" })
            expect(pwFrame.perform(archive.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.REVEAL_TOKEN),
                { "PASSWORD_ARCHIVE hide toggle failed" })
            expect(archive.areDetailsVisible() && !controller.isEntryRevealed(archive),
                { "Concealing archive in Compose did not update isEntryRevealed" })
            expect(!controller.canExportPasswordArchive(archive, VaultSession.generation()),
                { "Concealed password archive remained exportable" })
            expect(controller.passwordArchiveForExport(archive, VaultSession.generation()) == null,
                { "Concealed password archive still returned bytes" })
        } finally {
            controller.lockEntries()
            VaultSession.lock()
        }
    }

    check("Android shared URI import dialog enforces duplicate-issuer opt-in and wipes migration batches on lock") {
        val fixture = SettingsFixture()
        val activity = MainActivity()
        val adapter = SandboxHarness(fixture.context)
        val entries = AndroidVaultController::class.java.getDeclaredField("entries").apply { isAccessible = true }
            .get(adapter.controller) as EntryList
        entries.addEntry(Entry("otpauth://totp/alice?secret=JBSWY3DPEHPK3PXP&issuer=Example"))
        MainActivity::class.java.getDeclaredField("adapter").apply { isAccessible = true }.set(activity, adapter.controller)
        val openUri = findHostMethod("openUriImportDialog").apply { isAccessible = true }
        val lockUi = MainActivity::class.java.getDeclaredMethod("onVaultLocked").apply { isAccessible = true }
        val uriField = MainActivity::class.java.getDeclaredField("uriImportPrompt").apply { isAccessible = true }
        val collectorField = MainActivity::class.java.getDeclaredField("migrationCollector").apply { isAccessible = true }
        val key = SecretKeySpec(ByteArray(32) { 9 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        adapter.encryptionKey = key
        try {
            openUri.invokeFor(activity)
            val dialog = uriField.get(activity) as? com.fairuniversal.offlineotp.ui.host.UriImportComposeView
                ?: throw AssertionError("no UriImportComposeView")
            @Suppress("UNCHECKED_CAST")
            val onSubmit = dialog.javaClass.getDeclaredField("onSubmit").apply { isAccessible = true }
                .get(dialog) as (String, Boolean) -> String?
            // Duplicate issuer without allowAdditional returns inline error instead of silently overwriting.
            val dupErr = onSubmit("otpauth://totp/bob?secret=JBSWY3DPEHPK3PXP&issuer=Example", false)
            expect(dupErr != null && entries.getEntries().size == 1,
                { "duplicate issuer without allowAdditional should return inline error" })
            // Partial Google migration part sets collectingBatch and is wiped when the vault locks.
            val firstPart = "otpauth-migration://offline?data=CiIKCkhlbGxvId6tvu8SBWFsaWNlGgdFeGFtcGxlIAEoATACEAIYAiAAKLlg"
            val progressMsg = onSubmit(firstPart, false)
            expect(progressMsg != null && dialog.collectingBatch && collectorField.get(activity) != null,
                { "first migration part did not stage collector in UriImportComposeView" })
            lockUi.invoke(activity)
            expect(dialog.dismissals > 0 && uriField.get(activity) == null && collectorField.get(activity) == null,
                { "locking did not dismiss UriImportComposeView and wipe staged migration collector" })
        } finally {
            adapter.lockEntries()
            VaultSession.lock()
        }
    }

    check("Android shared password export and archive export dialogs group dialects and dismiss on lock") {
        val fixture = SettingsFixture()
        val activity = MainActivity()
        val adapter = SandboxHarness(fixture.context)
        val entries = AndroidVaultController::class.java.getDeclaredField("entries").apply { isAccessible = true }
            .get(adapter.controller) as EntryList
        val chromeCsv = "name,url,username,password,note\nExample,https://example.com,alice,s3cr3t,\n".toByteArray(Charsets.UTF_8)
        val firefoxCsv = "url,username,password,httpRealm,formActionOrigin,guid\nhttps://example.org,bob,p4ss,,,g1\n".toByteArray(Charsets.UTF_8)
        val chromeEntries = com.fairuniversal.offlineotp.Utilities.PasswordImport.prepare(
            chromeCsv, "chrome.csv", com.fairuniversal.offlineotp.Utilities.PasswordImport.Mode.INDIVIDUAL)
        val firefoxEntries = com.fairuniversal.offlineotp.Utilities.PasswordImport.prepare(
            firefoxCsv, "firefox.csv", com.fairuniversal.offlineotp.Utilities.PasswordImport.Mode.INDIVIDUAL)
        val archiveEntries = com.fairuniversal.offlineotp.Utilities.PasswordImport.prepare(
            byteArrayOf(1, 2, 3, 4), "vault.bin", com.fairuniversal.offlineotp.Utilities.PasswordImport.Mode.ARCHIVE)
        (chromeEntries + firefoxEntries + archiveEntries).forEach {
            it.setDetailsVisible(true)
            entries.addEntry(it)
        }
        MainActivity::class.java.getDeclaredField("adapter").apply { isAccessible = true }.set(activity, adapter.controller)
        val lockUi = MainActivity::class.java.getDeclaredMethod("onVaultLocked").apply { isAccessible = true }
        val exportField = MainActivity::class.java.getDeclaredField("passwordExportPrompt").apply { isAccessible = true }
        val key = SecretKeySpec(ByteArray(32) { 11 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        adapter.encryptionKey = key
        try {
            activity.requestPasswordCsvExport(null)
            val chooser = exportField.get(activity) as? com.fairuniversal.offlineotp.ui.host.PasswordExportComposeView
                ?: throw AssertionError("expected PasswordExportComposeView for mixed Chrome+Firefox+Archive")
            @Suppress("UNCHECKED_CAST")
            val groups = chooser.javaClass.getDeclaredField("groups").apply { isAccessible = true }
                .get(chooser) as List<String>
            val archivesCount = chooser.javaClass.getDeclaredField("archives").apply { isAccessible = true }
                .getInt(chooser)
            expect(groups.size == 2 && archivesCount == 1,
                { "expected 2 browser CSV groups and 1 archive, got groups=$groups archives=$archivesCount" })
            lockUi.invoke(activity)
            expect(chooser.dismissals > 0 && exportField.get(activity) == null,
                { "locking did not dismiss PasswordExportComposeView" })

            // Re-unlock with only an archive revealed -> ArchiveExportComposeView
            val unlock2 = VaultSession.beginUnlock()
            expect(VaultSession.activate(key, unlock2.generation) is SessionCommandResult.Applied, { "unlock2" })
            adapter.encryptionKey = key
            com.fairuniversal.offlineotp.Utilities.PasswordImport.prepare(
                byteArrayOf(1, 2, 3, 4), "vault.bin", com.fairuniversal.offlineotp.Utilities.PasswordImport.Mode.ARCHIVE
            ).forEach {
                it.setDetailsVisible(true)
                entries.addEntry(it)
            }
            activity.requestPasswordCsvExport(null)
            val archiveDialog = exportField.get(activity) as? com.fairuniversal.offlineotp.ui.host.ArchiveExportComposeView
                ?: throw AssertionError("expected ArchiveExportComposeView when only archives are revealed")
            @Suppress("UNCHECKED_CAST")
            val labels = archiveDialog.javaClass.getDeclaredField("labels").apply { isAccessible = true }
                .get(archiveDialog) as List<String>
            expect(labels == listOf("vault.bin"), { "unexpected archive labels: $labels" })
        } finally {
            adapter.lockEntries()
            VaultSession.lock()
        }
    }

    check("Android shared HardwareCopy and StorageLocation dialogs enforce filters and dismiss on lock") {
        val key = SecretKeySpec(ByteArray(32) { 29 }, "AES")
        val tempDir = java.io.File(System.getProperty("java.io.tmpdir"), "offlineotp-hw-copy-check-${System.nanoTime()}").apply { mkdirs() }
        val hwActivity = com.fairuniversal.offlineotp.Activities.HardwareKeyActivity()
        val totp = Entry(
            Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, "Example", "alice",
            TokenCalculator.HashAlgorithm.SHA1)
        val nonCopyable = Entry(
            Entry.OTPType.STEAM, ENTRY_SEED, 30, 5, "Steam", "valve",
            TokenCalculator.HashAlgorithm.SHA1)
        VaultSession.open(key)
        val generation = VaultSession.generation()
        val discovery = HardwareKeyDiscovery(hwActivity) { VaultSession.isCurrent(generation) }
        val hwPage = com.fairuniversal.offlineotp.Activities.HardwarePageController(
            hwActivity, { hwActivity.settings }, generation)
        hwPage.attach(com.fairuniversal.offlineotp.ui.host.HardwareKeysComposeView(hwActivity) { _, _ -> })
        try {
            hwPage.javaClass.getDeclaredField("discovery").apply { isAccessible = true }.set(hwPage, discovery)
            hwPage.openCopyChooser(listOf(totp, nonCopyable))
            expect(nonCopyable.getSecret()?.all { it == 0.toByte() } != false, { "non-copyable candidate secret was not destroyed immediately" })
            val copyView = hwPage.composeDialog as? com.fairuniversal.offlineotp.ui.host.HardwareCopyComposeView
                ?: throw AssertionError("expected HardwareCopyComposeView on HardwareKeyActivity")
            expect(copyView.labels == listOf("Example — alice (TOTP)") && copyView.selecting,
                { "HardwareCopyComposeView must list only OATH-copyable entries, got ${copyView.labels}" })
            copyView.selectEntry(0)
            expect(!copyView.selecting && copyView.selectedIndex == 0,
                { "selecting an entry did not advance HardwareCopyComposeView to confirmation" })
            val hwLock = hwPage.javaClass.getDeclaredMethod("locked").apply { isAccessible = true }
            hwLock.invoke(hwPage)
            expect(copyView.dismissals > 0 && hwPage.composeDialog == null,
                { "locking did not dismiss HardwareCopyComposeView" })
            expect(totp.getSecret()?.all { it == 0.toByte() } != false, { "locking did not destroy staged hardware copy secret" })

            val hwFixture = SettingsFixture()
            hwFixture.seed(R.string.settings_key_auth, "password")
            hwFixture.seed(R.string.settings_key_encryption, "password")
            hwActivity.settings = withPoisonedTransaction { Settings(hwFixture.context) }
            val confirmEnrollment = hwPage.javaClass.getDeclaredMethod("confirmEnrollment").apply { isAccessible = true }
            confirmEnrollment.invoke(hwPage)
            val enrollmentView = hwPage.composeDialog as? com.fairuniversal.offlineotp.ui.host.HardwareConsentComposeView
                ?: throw AssertionError("expected HardwareConsentComposeView on HardwareKeyActivity")
            hwLock.invoke(hwPage)
            expect(enrollmentView.dismissals > 0 && hwPage.composeDialog == null,
                { "locking did not dismiss HardwareConsentComposeView" })

            // StorageLocationComposeView on SettingsActivity
            VaultSession.open(key)
            val settingsActivity = object : SettingsActivity() {
                override fun getFilesDir(): java.io.File = tempDir
            }
            settingsActivity.showStorageLocation()
            val storageDialog = settingsActivity.settingsConfirmationPrompt as? com.fairuniversal.offlineotp.ui.host.StorageLocationComposeView
                ?: throw AssertionError("expected StorageLocationComposeView on SettingsActivity")
            expect(
                storageDialog.directory == tempDir.absolutePath &&
                    storageDialog.filenames == listOf(
                        Constants.FILENAME_ENCRYPTED_KEY,
                        Constants.FILENAME_DATABASE,
                        Constants.FILENAME_DATABASE_BACKUP
                    ),
                { "unexpected StorageLocationComposeView state: ${storageDialog.directory} / ${storageDialog.filenames}" }
            )
            val settingsLock = SettingsActivity::class.java.getDeclaredMethod("onVaultLocked").apply { isAccessible = true }
            val setupTaskUi = SettingsActivity::class.java.getDeclaredMethod("setupUiForTaskState", Boolean::class.javaPrimitiveType)
                .apply { isAccessible = true }
            VaultSession.open(key)
            setupTaskUi.invoke(settingsActivity, true)
            val encryptionProgress = settingsActivity.inProgress as? com.fairuniversal.offlineotp.ui.host.SecurityTaskProgressComposeView
                ?: throw AssertionError("expected SecurityTaskProgressComposeView on SettingsActivity")
            setupTaskUi.invoke(settingsActivity, false)
            expect(encryptionProgress.dismissals > 0 && settingsActivity.inProgress == null,
                { "completing encryption task did not dismiss SecurityTaskProgressComposeView" })
            setupTaskUi.invoke(settingsActivity, true)
            val lockProgress = settingsActivity.inProgress as? com.fairuniversal.offlineotp.ui.host.SecurityTaskProgressComposeView
                ?: throw AssertionError("expected SecurityTaskProgressComposeView before lock")
            settingsLock.invoke(settingsActivity)
            expect(storageDialog.dismissals > 0 && settingsActivity.settingsConfirmationPrompt == null,
                { "locking did not dismiss StorageLocationComposeView" })
            expect(lockProgress.dismissals > 0 && settingsActivity.inProgress == null,
                { "locking did not dismiss SettingsActivity inProgress dialog" })
        } finally {
            discovery.close()
            VaultSession.lock()
            PreferenceManager.reset()
            tempDir.deleteRecursively()
        }
    }

    check("shared vault viewport drag scroll and Android editor Password details hooks work end-to-end") {
        expect(com.fairuniversal.offlineotp.ui.vault.sharedVaultViewportScroll(10f, 0, 400) == -12f,
            { "expected upward viewport scroll near top edge" })
        expect(com.fairuniversal.offlineotp.ui.vault.sharedVaultViewportScroll(200f, 0, 400) == 0f,
            { "expected zero viewport scroll in middle" })
        expect(com.fairuniversal.offlineotp.ui.vault.sharedVaultViewportScroll(390f, 0, 400) == 12f,
            { "expected downward viewport scroll near bottom edge" })

        val fixture = SettingsFixture()
        fixture.seed(R.string.settings_key_tap_single, "reveal")
        val activity = object : MainActivity() {
            override val resources: Resources get() = fixture.context.resources
            override fun getString(resId: Int): String = fixture.context.getString(resId)
        }
        val adapter = withPoisonedTransaction {
            SandboxHarness(activity)
        }
        val controller = adapter.controller
        val strings = com.fairuniversal.offlineotp.ui.vault.VaultStrings.English
        val composeView = com.fairuniversal.offlineotp.ui.vault.VaultViewHost(strings, com.fairuniversal.offlineotp.ui.vault.VaultActions()
        )
        controller.attachComposeEditor(composeView)
        val entries = AndroidVaultController::class.java.getDeclaredField("entries").apply { isAccessible = true }
            .get(controller) as EntryList
        val pwEntry = com.fairuniversal.offlineotp.Utilities.PasswordImport.prepare(
            "name,url,username,password,note\nGitHub,https://github.com,alice,s3cr3t,prod account\n".toByteArray(Charsets.UTF_8),
            "chrome.csv",
            com.fairuniversal.offlineotp.Utilities.PasswordImport.Mode.INDIVIDUAL
        ).single().apply { setDetailsVisible(true) }
        val key = SecretKeySpec(ByteArray(32) { 31 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        controller.encryptionKey = key
        entries.addEntry(pwEntry)
        controller.refreshSearch()
        controller.setCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.PASSWORDS)
        controller.setSearchQuery("")
        val pwEditorField = com.fairuniversal.offlineotp.ui.vault.VaultViewHost::class.java
            .getDeclaredField("passwordEditor\$delegate").apply { isAccessible = true }
        try {
            val frame1 = controller.composeFrame(60_000L, strings)!!
            expect(frame1.state.cards.single().canEditPassword, { "expected revealed password card" })
            expect(frame1.perform(pwEntry.getListId(), com.fairuniversal.offlineotp.View.AndroidCardCommand.EDIT),
                { "password EDIT failed" })
            val pwEditor = (pwEditorField.get(composeView) as androidx.compose.runtime.MutableState<*>).value
                ?: throw AssertionError("expected passwordEditor")
            @Suppress("UNCHECKED_CAST")
            val onViewDetails = pwEditor.javaClass.getDeclaredField("onViewDetails").apply { isAccessible = true }
                .get(pwEditor) as? (() -> Unit) ?: throw AssertionError("expected onViewDetails on PasswordEditor")
            onViewDetails.invoke()
            val pwDialogField = AndroidVaultController::class.java.getDeclaredField("activePasswordDialog")
                .apply { isAccessible = true }
            val detailsDialog = pwDialogField.get(controller) as? com.fairuniversal.offlineotp.ui.host.EntryDetailsComposeView
                ?: throw AssertionError("expected EntryDetailsComposeView from PasswordEditor onViewDetails")
            val body = detailsDialog.javaClass.getDeclaredField("body").apply { isAccessible = true }
                .get(detailsDialog) as String
            expect(body.contains("https://github.com") && body.contains("prod account"),
                { "unexpected password details body: $body" })

            adapter.lockEntries()
            expect(detailsDialog.dismissals > 0 && pwDialogField.get(controller) == null,
                { "locking did not dismiss EntryDetailsComposeView" })
        } finally {
            adapter.lockEntries()
            VaultSession.lock()
            PreferenceManager.reset()
        }
    }

    check("Shared URI import camera action preserves staged migration batch until scan returns or vault locks") {
        val fixture = SettingsFixture()
        val activity = MainActivity()
        val adapter = SandboxHarness(fixture.context)
        MainActivity::class.java.getDeclaredField("adapter").apply { isAccessible = true }.set(activity, adapter.controller)
        val openUri = findHostMethod("openUriImportDialog").apply { isAccessible = true }
        val lockUi = MainActivity::class.java.getDeclaredMethod("onVaultLocked").apply { isAccessible = true }
        val uriField = MainActivity::class.java.getDeclaredField("uriImportPrompt").apply { isAccessible = true }
        val collectorField = MainActivity::class.java.getDeclaredField("migrationCollector").apply { isAccessible = true }
        val awaitingField = MainActivity::class.java.getDeclaredField("awaitingMigrationQr").apply { isAccessible = true }
        val key = SecretKeySpec(ByteArray(32) { 33 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        adapter.encryptionKey = key
        try {
            openUri.invokeFor(activity)
            val dialog = uriField.get(activity) as? com.fairuniversal.offlineotp.ui.host.UriImportComposeView
                ?: throw AssertionError("no UriImportComposeView")
            @Suppress("UNCHECKED_CAST")
            val onSubmit = dialog.javaClass.getDeclaredField("onSubmit").apply { isAccessible = true }
                .get(dialog) as (String, Boolean) -> String?
            @Suppress("UNCHECKED_CAST")
            val onScanCamera = dialog.javaClass.getDeclaredField("onScanCamera").apply { isAccessible = true }
                .get(dialog) as? ((Boolean) -> Unit) ?: throw AssertionError("expected policy-aware onScanCamera on UriImportComposeView")
            val firstPart = "otpauth-migration://offline?data=CiIKCkhlbGxvId6tvu8SBWFsaWNlGgdFeGFtcGxlIAEoATACEAIYAiAAKLlg"
            val progressMsg = onSubmit(firstPart, false)
            expect(progressMsg != null && dialog.collectingBatch && collectorField.get(activity) != null,
                { "expected staged migration collector" })
            onScanCamera.invoke(false)
            expect(dialog.dismissals > 0 && collectorField.get(activity) != null && awaitingField.getBoolean(activity),
                { "onScanCamera should preserve migrationCollector and set awaitingMigrationQr across host close" })
            lockUi.invoke(activity)
            expect(collectorField.get(activity) == null && !awaitingField.getBoolean(activity),
                { "onVaultLocked did not clear migrationCollector and awaitingMigrationQr" })

            // Verify PortableTapMode, reveal-timeout normalization, and the desktop preferences catalog parity
            // The desktop catalog states 32 keys: the portable settings it stores beside the vault,
            // including the ten twins of the phone's settings-page rows (language, special features,
            // panic, backup broadcasts, the privacy toggles and the backup-file prompt) that arrived
            // when the desktop grew those rows. `ui_backup_folder` and `ui_backup_retention` are
            // deliberately absent — a folder path is meaningful only on the machine that chose it,
            // and a retention is only a pre-configuration default — so the count is 32, not 33: this
            // number is the size of the list above, and `scripts/tests/test_preferences_catalogs.py`
            // is what ties its *keys* to the iPhone's catalog. Asserting the size here would have
            // caught a key added to one list and not the other; the key-level guard already does.
            expect(PreferencesExport.desktopCatalog.size == 32,
                { "expected 32 desktop preferences keys, got ${PreferencesExport.desktopCatalog.size}" })
            expect(PreferencesExport.setting(PreferencesExport.UI_LANGUAGE, PreferencesExport.PLATFORM_DESKTOP) != null,
                { "expected ui_language in desktopCatalog" })
            expect(PreferencesExport.setting(PreferencesExport.UI_THEME_BLACK_AUTO, PreferencesExport.PLATFORM_DESKTOP) != null,
                { "expected the ui_theme_black_auto sibling in desktopCatalog" })
            expect(PreferencesExport.setting(PreferencesExport.UI_MINIMIZE_ON_COPY, PreferencesExport.PLATFORM_DESKTOP) != null,
                { "expected minimize-on-copy in desktopCatalog" })
            val seedMail = com.fairuniversal.offlineotp.Utilities.EmailMaterial.create(
                "Personal", "alice@example.com",
                "imap.example.com", 993, 0, 0, "alice", "in-pw", 1,
                "smtp.example.com", 465, 0, "alice", "out-pw", 1
            )
            val mailEntry = Entry.email(seedMail.account, seedMail.identity, seedMail.identities)
            try {
                val baseSettings = com.fairuniversal.offlineotp.Utilities.EmailSettingsInput.fromEntry(mailEntry)
                val addedSmtp = com.fairuniversal.offlineotp.Utilities.AddedEmailIdentityInput(
                    identity = com.fairuniversal.offlineotp.Utilities.EmailIdentityInput("Support", "support@example.com"),
                    connection = com.fairuniversal.offlineotp.Utilities.EmailConnectionInput("smtp2.example.com", "587", 1, "support", "1"),
                    password = "added-secret"
                )
                val stagedSettings = baseSettings.copy(primaryIdentityIndex = 1, addedIdentities = listOf(addedSmtp))
                expect(stagedSettings.withoutSecrets().addedIdentities.single().password.isEmpty(),
                    { "withoutSecrets must scrub added SMTP password" })
                val promotedMail = stagedSettings.build(mailEntry)
                try {
                    val decoded = promotedMail.getEmailAccount()
                    expect(decoded.identities.size == 2 &&
                        decoded.identity.getString("email") == "support@example.com" &&
                        decoded.identity.getBoolean("primary") &&
                        !decoded.identities[1].getBoolean("primary"),
                        { "EmailSettingsInput failed to add and promote primary SMTP identity" })
                } finally {
                    promotedMail.destroy()
                }
            } finally {
                mailEntry.destroy()
            }
            expect(com.fairuniversal.offlineotp.ui.portable.PortableTapMode.fromName("copy") ==
                com.fairuniversal.offlineotp.ui.portable.PortableTapMode.COPY,
                { "expected COPY tap mode" })
            expect(com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeLabelSizeSp(18) == 18 &&
                com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeLabelSizeSp(0) == 0 &&
                com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeLabelSizeSp(7) == 12 &&
                com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeLabelSizeSp(99) == 24,
                { "unexpected label size normalization" })
            expect(com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeRevealTimeoutSeconds(0) == 0 &&
                com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeRevealTimeoutSeconds(30) == 30 &&
                com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeRevealTimeoutSeconds(2) == 5 &&
                com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeRevealTimeoutSeconds(999) == 600,
                { "unexpected reveal timeout normalization" })
            expect(com.fairuniversal.offlineotp.Utilities.BackupFileNames.encrypted(java.util.Date(0L), false) == "otp_accounts.json.aes",
                { "BackupFileNames appendTimestamp=false should emit undated backup names" })

            val drawableDir = java.io.File("app/src/main/res/drawable")
            val thumbXmlFiles = drawableDir.listFiles { _, name ->
                name.startsWith("thumb_") && name.endsWith(".xml")
            }?.sortedBy { it.name } ?: emptyList()
            expect(thumbXmlFiles.size >= 460, { "expected bundled thumb_*.xml vector drawables, got ${thumbXmlFiles.size}" })
            for (xmlFile in thumbXmlFiles) {
                val parsedDoc = com.fairuniversal.offlineotp.ui.portable.PortableVectorDocument.parse(
                    xmlFile.readText(Charsets.UTF_8)
                )
                expect(parsedDoc != null && parsedDoc.nodes.isNotEmpty(),
                    { "PortableVectorDocument failed to parse ${xmlFile.name}" })
            }
        } finally {
            adapter.lockEntries()
            VaultSession.lock()
        }
    }

    check("Android shared CardDisplay, SearchFields, and AutoLock Compose dialogs persist typed settings and clear on lock") {
        val fixture = SettingsFixture()
        val activity = object : MainActivity() {
            override fun getString(resId: Int): String = fixture.context.getString(resId)
            override val resources: Resources get() = fixture.context.resources
        }
        activity.settings = fixture.settings
        val adapter = SandboxHarness(fixture.context)
        MainActivity::class.java.getDeclaredField("adapter").apply { isAccessible = true }.set(activity, adapter.controller)
        val openCardDisplay = findHostMethod("openCardDisplayDialog")
            .apply { isAccessible = true }
        val openSearchFields = findHostMethod("openSearchFieldsDialog")
            .apply { isAccessible = true }
        val openAutoLock = findHostMethod("openAutoLockDialog")
            .apply { isAccessible = true }
        val lockUi = MainActivity::class.java.getDeclaredMethod("onVaultLocked").apply { isAccessible = true }
        val cardDisplayField = MainActivity::class.java.getDeclaredField("cardDisplayPrompt").apply { isAccessible = true }
        val searchFieldsField = MainActivity::class.java.getDeclaredField("searchFieldsPrompt").apply { isAccessible = true }
        val autoLockField = MainActivity::class.java.getDeclaredField("autoLockPrompt").apply { isAccessible = true }
        val recreateField = MainActivity::class.java.getDeclaredField("recreateActivity").apply { isAccessible = true }

        val key = SecretKeySpec(ByteArray(32) { 41 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        adapter.encryptionKey = key
        try {
            // Seed specialized Android single-tap SEND_KEYSTROKES to verify PortableTapMode.COPY preserves it.
            fixture.seed(R.string.settings_key_tap_single, "send_keystrokes")
            val initialDisplay = fixture.settings.currentCardDisplaySelection(fixture.context)
            expect(initialDisplay.tapSingle == com.fairuniversal.offlineotp.ui.portable.PortableTapMode.COPY,
                { "expected SEND_KEYSTROKES to project as COPY in shared dialog: $initialDisplay" })

            openCardDisplay.invokeFor(activity)
            val cardDialog = cardDisplayField.get(activity) as? com.fairuniversal.offlineotp.ui.host.CardDisplayComposeView
                ?: throw AssertionError("expected CardDisplayComposeView")
            val updatedSelection = com.fairuniversal.offlineotp.ui.portable.PortableCardDisplaySelection(
                layout = com.fairuniversal.offlineotp.ui.portable.PortableCardLayout.COMPACT,
                hideIssuer = true,
                showPreviousToken = false,
                tokenGroupSize = 2,
                showIndividualCountdowns = true,
                labelDisplay = com.fairuniversal.offlineotp.ui.portable.PortableLabelDisplay.MULTILINE,
                showThumbnails = true,
                labelSizeSp = 20,
                highlightExpiringTokens = false,
                tapSingle = com.fairuniversal.offlineotp.ui.portable.PortableTapMode.COPY,
                tapDouble = com.fairuniversal.offlineotp.ui.portable.PortableTapMode.REVEAL,
                hideGlobalTimeout = true,
                tapToRevealTimeoutSeconds = 0,
                thumbnailSizeDp = 64,
                focusSearchOnStart = true,
                minimizeOnCopy = true
            )
            cardDialog.saveSelection(updatedSelection)
            expect(cardDialog.dismissals > 0 && cardDisplayField.get(activity) == null,
                { "saving card display selection did not close CardDisplayComposeView" })
            expect(!recreateField.getBoolean(activity),
                { "live card display save should not leave recreateActivity pending" })
            expect(fixture.settings.getCardLayout() == Constants.CardLayouts.COMPACT &&
                fixture.settings.isHideIssuerEnabled() &&
                !fixture.settings.getShowPrevToken() &&
                fixture.settings.getTokenSplitGroupSize() == 2 &&
                fixture.settings.isShowIndividualTimeoutsEnabled() &&
                fixture.settings.getLabelDisplay() == Constants.LabelDisplay.MULTILINE &&
                fixture.settings.getLabelSize() == 20 &&
                !fixture.settings.isHighlightTokenOptionEnabled() &&
                fixture.settings.getTapSingle() == Constants.TapMode.SEND_KEYSTROKES &&
                fixture.settings.getTapDouble() == Constants.TapMode.REVEAL &&
                fixture.settings.isHideGlobalTimeoutEnabled() &&
                fixture.settings.getTapToRevealTimeout() == 0 &&
                fixture.settings.getThumbnailVisible() &&
                fixture.settings.isFocusSearchOnStartEnabled() &&
                fixture.settings.isMinimizeAppOnCopyEnabled(),
                { "CardDisplayComposeView did not persist all typed Android card preferences" })

            // Search fields dialog updates search_includes and rejects empty selections.
            expect(!fixture.settings.setSearchValues(fixture.context, emptyList()),
                { "empty search-field set must be rejected" })
            openSearchFields.invokeFor(activity)
            val searchDialog = searchFieldsField.get(activity) as? com.fairuniversal.offlineotp.ui.host.SearchFieldsComposeView
                ?: throw AssertionError("expected SearchFieldsComposeView for search fields")
            expect(searchDialog.initialSelected == Constants.SearchIncludes.values().indices.toSet(),
                { "a fresh vault must offer every search field, got ${searchDialog.initialSelected}" })
            searchDialog.confirmSelection(setOf(0))
            expect(searchDialog.dismissals > 0 && searchFieldsField.get(activity) == null,
                { "confirming search fields did not close SearchFieldsComposeView" })
            expect(fixture.settings.getSearchValues().toSet() ==
                setOf(Constants.SearchIncludes.LABEL),
                { "unexpected stored search fields: ${fixture.settings.getSearchValues()}" })

            // Auto-lock dialog requires non-NONE auth, saves presets, and preserves stored delay when disabled.
            fixture.settings.setAuthMethod(Constants.AuthMethod.NONE)
            openAutoLock.invokeFor(activity)
            expect(autoLockField.get(activity) == null,
                { "AutoLockComposeView must not open while AuthMethod.NONE is configured" })
            fixture.settings.setAuthMethod(Constants.AuthMethod.PASSWORD)
            openAutoLock.invokeFor(activity)
            val autoLockDialog = autoLockField.get(activity) as? com.fairuniversal.offlineotp.ui.host.AutoLockComposeView
                ?: throw AssertionError("expected AutoLockComposeView")
            autoLockDialog.saveTimeout(900, backgroundRelock = true)
            expect(autoLockDialog.dismissals > 0 && autoLockField.get(activity) == null &&
                fixture.settings.getAuthInactivity() && fixture.settings.getAuthInactivityDelay() == 900 &&
                fixture.settings.currentAutoLockSeconds() == 900 &&
                fixture.settings.getRelockOnBackground(),
                { "AutoLockComposeView failed to persist 900s timeout and background relock" })
            openAutoLock.invokeFor(activity)
            val disableDialog = autoLockField.get(activity) as? com.fairuniversal.offlineotp.ui.host.AutoLockComposeView
                ?: throw AssertionError("expected second AutoLockComposeView")
            disableDialog.saveTimeout(0, backgroundRelock = false)
            expect(!fixture.settings.getAuthInactivity() &&
                fixture.settings.getAuthInactivityDelay() == 900 &&
                fixture.settings.currentAutoLockSeconds() == 0 &&
                !fixture.settings.getRelockOnBackground(),
                { "disabling auto-lock should turn off auth_inactivity while preserving stored delay" })

            // The shared modal owner replaces instead of stacking, exactly as the desktop retires
            // its forms: each open retires the previous prompt, so only the newest one is live.
            openCardDisplay.invokeFor(activity)
            val openCard = cardDisplayField.get(activity) as com.fairuniversal.offlineotp.ui.host.CardDisplayComposeView
            openSearchFields.invokeFor(activity)
            expect(cardDisplayField.get(activity) == null && openCard.dismissals > 0,
                { "opening the search-fields prompt did not retire the card-display prompt" })
            val openSearch = searchFieldsField.get(activity) as com.fairuniversal.offlineotp.ui.host.SearchFieldsComposeView
            openAutoLock.invokeFor(activity)
            expect(searchFieldsField.get(activity) == null && openSearch.dismissals > 0,
                { "opening the auto-lock prompt did not retire the search-fields prompt" })
            val openLock = autoLockField.get(activity) as com.fairuniversal.offlineotp.ui.host.AutoLockComposeView
            // Vault lock dismisses the remaining prompt and ignores stale session callbacks.
            lockUi.invoke(activity)
            expect(openLock.dismissals > 0 &&
                cardDisplayField.get(activity) == null && searchFieldsField.get(activity) == null &&
                autoLockField.get(activity) == null,
                { "onVaultLocked did not dismiss the AutoLock prompt" })
            VaultSession.lock()
            openLock.saveTimeout(120)
            expect(fixture.settings.currentAutoLockSeconds() == 0,
                { "stale AutoLockComposeView callback mutated settings after vault lock" })
        } finally {
            adapter.lockEntries()
            VaultSession.lock()
            PreferenceManager.reset()
        }
    }

    check("Android creation mode switcher and PasswordChangeComposeView enforce parity and session guards") {
        val fixture = SettingsFixture()
        val activity = object : MainActivity() {
            override fun getString(resId: Int): String = fixture.context.getString(resId)
            override val resources: Resources get() = fixture.context.resources
            override fun getApplicationContext(): Context = fixture.context
        }
        activity.settings = fixture.settings
        val adapter = SandboxHarness(fixture.context)
        val controller = adapter.controller
        MainActivity::class.java.getDeclaredField("adapter").apply { isAccessible = true }.set(activity, controller)

        val composeView = com.fairuniversal.offlineotp.ui.vault.VaultViewHost(com.fairuniversal.offlineotp.ui.vault.VaultStrings.English,
            com.fairuniversal.offlineotp.ui.vault.VaultActions()
        )
        var uriImportOpened = 0
        composeView.onOpenUriImport = { uriImportOpened++ }
        controller.attachComposeEditor(composeView)

        val editorGetter = composeView.javaClass.getDeclaredMethod("getEditor").apply { isAccessible = true }
        val pwCreateGetter = composeView.javaClass.getDeclaredMethod("getPasswordCreation").apply { isAccessible = true }
        val emailCreateGetter = composeView.javaClass.getDeclaredMethod("getEmailCreation").apply { isAccessible = true }

        val openPasswordChange = findHostMethod("openPasswordChangeDialog")
            .apply { isAccessible = true }
        val lockUi = MainActivity::class.java.getDeclaredMethod("onVaultLocked").apply { isAccessible = true }
        val pwChangeField = MainActivity::class.java.getDeclaredField("passwordChangePrompt")
            .apply { isAccessible = true }

        val prepared = fixture.settings.prepareAuthCredentials("correct-horse-battery")
            ?: throw AssertionError("prepareAuthCredentials returned null")
        val initialKey = SecretKeySpec(prepared.key.clone(), "AES")
        try {
            fixture.seed(R.string.settings_key_auth_credentials, prepared.verifier)
            fixture.seed(R.string.settings_key_auth_salt, prepared.salt)
            fixture.seed(R.string.settings_key_auth_kdf, prepared.kdf)
            fixture.store.edit()
                .putInt(settingsKey(R.string.settings_key_auth_memory_kib), prepared.memoryKiB)
                .putInt(settingsKey(R.string.settings_key_auth_iterations), prepared.iterations)
                .putInt(settingsKey(R.string.settings_key_auth_parallelism), prepared.parallelism)
                .commit()
        } finally {
            prepared.destroy()
        }

        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(initialKey, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        controller.encryptionKey = initialKey
        try {
            // 1. Category-aware creation opens the matching form and supports bidirectional mode switching.
            expect(controller.openCreationForCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.NOTES),
                { "openCreationForCategory(NOTES) rejected" })
            val noteEditor = editorGetter.invoke(composeView) ?: throw AssertionError("expected ManualEntryDialog state")
            val noteInitial = noteEditor.javaClass.getDeclaredField("initial").apply { isAccessible = true }
                .get(noteEditor) as com.fairuniversal.offlineotp.ui.vault.ManualEntryInput
            expect(noteInitial.type == Entry.OTPType.NOTE, { "NOTES category did not preload NOTE type" })

            expect(controller.openCreationForCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.SSH_KEYS),
                { "openCreationForCategory(SSH_KEYS) rejected" })
            val sshEditor = editorGetter.invoke(composeView) ?: throw AssertionError("expected SSH editor state")
            val sshInitial = sshEditor.javaClass.getDeclaredField("initial").apply { isAccessible = true }
                .get(sshEditor) as com.fairuniversal.offlineotp.ui.vault.ManualEntryInput
            expect(sshInitial.type == Entry.OTPType.SSH_KEY, { "SSH_KEYS category did not preload SSH_KEY type" })

            expect(controller.openCreationForCategory(com.fairuniversal.offlineotp.View.EntryListPresentation.Category.PASSWORDS),
                { "openCreationForCategory(PASSWORDS) rejected" })
            val pwCreate = pwCreateGetter.invoke(composeView) ?: throw AssertionError("expected PasswordCreation")
            expect(editorGetter.invoke(composeView) == null && emailCreateGetter.invoke(composeView) == null,
                { "PasswordCreation left another creation slot populated" })
            @Suppress("UNCHECKED_CAST")
            val pwToEmail = pwCreate.javaClass.getDeclaredField("onSwitchToEmail").apply { isAccessible = true }
                .get(pwCreate) as? (() -> Unit) ?: throw AssertionError("PasswordCreation missing onSwitchToEmail")
            pwToEmail.invoke()
            val emailCreate = emailCreateGetter.invoke(composeView) ?: throw AssertionError("expected EmailCreation after switch")
            expect(pwCreateGetter.invoke(composeView) == null,
                { "switching from PasswordCreation to EmailCreation retained PasswordCreation" })
            // Stale switch callback from the superseded PasswordCreation must be a no-op.
            pwToEmail.invoke()
            expect(emailCreateGetter.invoke(composeView) === emailCreate,
                { "stale PasswordCreation switcher mutated active EmailCreation" })

            @Suppress("UNCHECKED_CAST")
            val emailToManual = emailCreate.javaClass.getDeclaredField("onSwitchToManual").apply { isAccessible = true }
                .get(emailCreate) as? (() -> Unit) ?: throw AssertionError("EmailCreation missing onSwitchToManual")
            emailToManual.invoke()
            expect(editorGetter.invoke(composeView) != null && emailCreateGetter.invoke(composeView) == null,
                { "EmailCreation onSwitchToManual did not open ManualEntryDialog" })
            composeView.clearEntryEditor()
            expect(uriImportOpened == 0, { "unexpected URI import trigger" })

            // 2. PasswordChangeComposeView requires PASSWORD encryption + PASSWORD auth.
            fixture.settings.setEncryption(Constants.EncryptionType.KEYSTORE)
            fixture.settings.setAuthMethod(Constants.AuthMethod.PASSWORD)
            openPasswordChange.invokeFor(activity)
            expect(pwChangeField.get(activity) == null,
                { "PasswordChangeComposeView must not open when EncryptionType is KEYSTORE" })

            fixture.settings.setEncryption(Constants.EncryptionType.PASSWORD)
            fixture.settings.setAuthMethod(Constants.AuthMethod.NONE)
            openPasswordChange.invokeFor(activity)
            expect(pwChangeField.get(activity) == null,
                { "PasswordChangeComposeView must not open when AuthMethod is NONE" })

            fixture.settings.setAuthMethod(Constants.AuthMethod.PASSWORD)
            openPasswordChange.invokeFor(activity)
            val pwDialog = pwChangeField.get(activity) as? com.fairuniversal.offlineotp.ui.host.PasswordChangeComposeView
                ?: throw AssertionError("expected PasswordChangeComposeView")

            // Invalid inputs (same password or mismatched confirmation) flag invalid without starting background work.
            pwDialog.submitPasswordChange("correct-horse-battery", "correct-horse-battery", "correct-horse-battery")
            expect(pwDialog.invalid && !pwDialog.busy, { "identical current/new password must set invalid = true" })
            pwDialog.submitPasswordChange("correct-horse-battery", "new-pass-1", "new-pass-2")
            expect(pwDialog.invalid && !pwDialog.busy, { "mismatched confirmation must set invalid = true" })

            // Wrong current password runs AuthenticationTask and reports error without changing session key.
            Handler.posted.clear()
            pwDialog.submitPasswordChange("wrong-current-password", "new-vault-password", "new-vault-password")
            expect(pwDialog.busy, { "expected busy while verifying current password" })
            awaitQueuedDelivery()
            drainMainThreadDeliveries()
            expect(!pwDialog.busy && pwDialog.errorText != null && VaultSession.getKey() === initialKey,
                { "wrong current password did not surface error or mutated session key" })

            // Vault lock cancels and dismisses PasswordChangeComposeView cleanly.
            lockUi.invoke(activity)
            expect(pwDialog.dismissals > 0 && pwChangeField.get(activity) == null,
                { "onVaultLocked did not dismiss PasswordChangeComposeView" })
        } finally {
            composeView.clear()
            adapter.lockEntries()
            VaultSession.lock()
            PreferenceManager.reset()
        }
    }

    check("Shared tools handoffs reject stale generations and unsupported backup actions") {
        var launched: Intent? = null
        var requestCode = -1
        val main = object : MainActivity() {
            override fun startActivityForResult(intent: Intent, code: Int) {
                launched = intent
                requestCode = code
            }
        }
        val launch = findHostMethod("launchBackupTool", INT_TYPE)
            .apply { isAccessible = true }
        val read = com.fairuniversal.offlineotp.Activities.BackupActivity::class.java
            .getDeclaredMethod("requestedVaultTool").apply { isAccessible = true }
        val backup = object : com.fairuniversal.offlineotp.Activities.BackupActivity() {
            override fun getIntent(): Intent? = launched
        }
        VaultSession.lock()
        launch.invokeFor(main, Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT)
        expect(launched == null, { "locked tools must not launch" })
        val unlock = VaultSession.beginUnlock()
        VaultSession.activate(SecretKeySpec(ByteArray(32) { 32 }, "AES"), unlock.generation)
        try {
            for (action in listOf(Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT,
                Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT)) {
                launch.invokeFor(main, action)
                expect(requestCode == Constants.INTENT_MAIN_BACKUP, { "backup result route" })
                expect(read.invoke(backup) == action, { "same-session action must be accepted" })
            }
            launched = Intent().putExtra(Constants.EXTRA_VAULT_TOOL_ACTION, -42)
                .putExtra(Constants.EXTRA_VAULT_TOOL_GENERATION, VaultSession.generation().toString())
            expect(read.invoke(backup) == null, { "unknown backup action" })
            launch.invokeFor(main, Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT)
            VaultSession.lock()
            expect(read.invoke(backup) == null, { "handoff must expire on lock" })
            val next = VaultSession.beginUnlock()
            VaultSession.activate(SecretKeySpec(ByteArray(32) { 33 }, "AES"), next.generation)
            expect(read.invoke(backup) == null, { "fresh unlock must not revive old handoff" })
        } finally { VaultSession.lock() }
    }

    check("Shared preferences export confirmation refuses stale or replaced Android prompts") {
        val fixture = SettingsFixture()
        var pickers = 0
        val activity = object : com.fairuniversal.offlineotp.Activities.SettingsActivity() {
            override fun getString(resId: Int): String = fixture.context.getString(resId)
            override val resources: Resources get() = fixture.context.resources
            override fun startActivityForResult(intent: Intent, code: Int) { pickers++ }
        }
        activity.settings = fixture.settings
        val hostField = com.fairuniversal.offlineotp.Activities.SettingsActivity::class.java
            .getDeclaredField("settingsConfirmationPrompt").apply { isAccessible = true }
        fun callback(): (Boolean) -> Unit {
            val host = hostField.get(activity)
            expect(host is com.fairuniversal.offlineotp.ui.host.PreferencesExportComposeView,
                { "must mount dedicated shared export disclosure" })
            return { include -> (host as com.fairuniversal.offlineotp.ui.host.PreferencesExportComposeView).confirm(include) }
        }
        val unlock = VaultSession.beginUnlock()
        VaultSession.activate(SecretKeySpec(ByteArray(32) { 19 }, "AES"), unlock.generation)
        try {
            com.fairuniversal.offlineotp.Activities.SettingsActivity::class.java.getDeclaredField("encryptionKey").apply { isAccessible = true }.set(activity, VaultSession.getKey())
            com.fairuniversal.offlineotp.Activities.SettingsActivity::class.java.getDeclaredField("overviewGeneration").apply { isAccessible = true }.setLong(activity, VaultSession.generation())
            activity.confirmPreferencesExport()
            val replaced = callback()
            activity.confirmPreferencesExport()
            replaced(false)
            expect(pickers == 0, { "replaced prompt must not export" })
            val stale = callback()
            VaultSession.lock()
            stale(true)
            expect(pickers == 0, { "locked prompt must not read saved backup password or open picker" })
        } finally { VaultSession.lock(); PreferenceManager.reset() }
    }

    check("Shared restore stages a read-only Android preview and rejects replaced or stale confirmations") {
        val fixture = SettingsFixture()
        var pickers = 0
        val activity = object : com.fairuniversal.offlineotp.Activities.BackupActivity() {
            override fun startActivityForResult(intent: Intent, code: Int) { pickers++ }
        }
        activity.settings = fixture.settings
        val type = com.fairuniversal.offlineotp.Activities.BackupActivity::class.java
        fun field(name: String) = type.getDeclaredField(name).apply { isAccessible = true }
        val choose = type.getDeclaredMethod("chooseRestoreSource", Int::class.javaPrimitiveType).apply { isAccessible = true }
        val preview = type.getDeclaredMethod("previewRestore", String::class.java, Boolean::class.javaPrimitiveType).apply { isAccessible = true }
        fun callback(name: String): Any {
            val host = field("activePasswordDialog").get(activity) ?: throw AssertionError("confirmation missing")
            expect(host is com.fairuniversal.offlineotp.ui.host.EncryptedRestorePasswordComposeView, { "validated count confirmation" })
            return host.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(host)
        }
        val key = SecretKeySpec(ByteArray(32) { 17 }, "AES")
        val unlock = VaultSession.beginUnlock(); VaultSession.activate(key, unlock.generation)
        field("encryptionKey").set(activity, key)
        val text = """[{"type":"TOTP","secret":"JBSWY3DPEHPK3PXP","label":"synthetic","digits":6,"algorithm":"SHA1","period":30}]"""
        try {
            choose.invoke(activity, Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT)
            expect(pickers == 0, { "not a restore source" })
            choose.invoke(activity, Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT)
            expect(pickers == 1 && !field("replaceExisting").getBoolean(activity), { "read-only picker defaults to merge" })
            preview.invoke(activity, text, false)
            expect(field("pendingRestoreDocument").get(activity) == text, { "preview owns validated document without writing" })
            @Suppress("UNCHECKED_CAST") val replaced = callback("onConfirm") as (Boolean) -> Unit
            preview.invoke(activity, text, false)
            replaced(true)
            expect(field("pendingRestoreDocument").get(activity) == text && !field("replaceExisting").getBoolean(activity), { "replaced callback must not consume new preview" })
            @Suppress("UNCHECKED_CAST") val stale = callback("onConfirm") as (Boolean) -> Unit
            VaultSession.lock(); stale(true)
            expect(field("pendingRestoreDocument").get(activity) == null && field("pendingRestoreWorkflow").get(activity) == null,
                { "stale confirmation must release its payload and never install" })
            val next = VaultSession.beginUnlock(); VaultSession.activate(key, next.generation); field("encryptionKey").set(activity, key)
            preview.invoke(activity, text, false)
            @Suppress("UNCHECKED_CAST") val dismiss = callback("onDismiss") as () -> Unit
            dismiss()
            expect(field("pendingRestoreDocument").get(activity) == null, { "dismiss must release staged secrets" })
        } finally { VaultSession.lock(); PreferenceManager.reset() }
    }

    check("Shared backup overview honors disabled, busy and closed frames and Android picker state") {
        val fixture = SettingsFixture()
        val selected = arrayListOf<String>()
        val view = com.fairuniversal.offlineotp.ui.host.VaultPageComposeView(fixture.context,
            com.fairuniversal.offlineotp.ui.portable.VaultPageBody.BACKUPS, { selected.add(it) })
        val groups = listOf(com.fairuniversal.offlineotp.ui.portable.PortableToolGroup("Backup", listOf(
            com.fairuniversal.offlineotp.ui.portable.PortableToolItem(key = "backup", label = "Backup"),
            com.fairuniversal.offlineotp.ui.portable.PortableToolItem(key = "restore", label = "Restore", enabled = false),
            com.fairuniversal.offlineotp.ui.portable.PortableToolItem(key = "info", label = "Info", interactive = false)
        )))
        view.render(groups, "", busy = false)
        view.selectTool("restore"); view.selectTool("unknown"); view.selectTool("info"); view.selectTool("backup")
        expect(selected == listOf("backup"), { "only enabled interactive actions" })
        view.render(groups, "", busy = true)
        view.selectTool("backup")
        view.clear("Vault locked")
        view.render(groups, "", busy = false)
        view.selectTool("backup")
        expect(selected == listOf("backup"), { "busy and cleared frames must not dispatch" })

        var pickers = 0
        val activity = object : com.fairuniversal.offlineotp.Activities.BackupActivity() {
            override fun startActivityForResult(intent: Intent, code: Int) { pickers++ }
        }
        activity.settings = fixture.settings
        val type = com.fairuniversal.offlineotp.Activities.BackupActivity::class.java
        fun field(name: String) = type.getDeclaredField(name).apply { isAccessible = true }
        val frameView = com.fairuniversal.offlineotp.ui.host.VaultPageComposeView(fixture.context,
            com.fairuniversal.offlineotp.ui.portable.VaultPageBody.BACKUPS, {})
        field("backupOverview").set(activity, frameView)
        val publish = type.getDeclaredMethod("publishBackupOverview").apply { isAccessible = true }
        val dispatch = type.getDeclaredMethod("dispatchBackupOverviewAction", String::class.java).apply { isAccessible = true }
        val handedOff = com.fairuniversal.offlineotp.ui.portable.VaultPageBody.BACKUPS.rows().map { it.key }
            .filter { it !in setOf("backupExport", "backupImport") }
        val key = SecretKeySpec(ByteArray(32) { 14 }, "AES")
        val unlock = VaultSession.beginUnlock()
        VaultSession.activate(key, unlock.generation)
        field("encryptionKey").set(activity, key)
        try {
            field("backupEnabled").setBoolean(activity, false)
            field("restoreEnabled").setBoolean(activity, true)
            publish.invokeFor(activity)
            val readGroups = frameView.javaClass.getDeclaredMethod("getGroups").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val rendered = readGroups.invoke(frameView) as List<com.fairuniversal.offlineotp.ui.portable.PortableToolGroup>
            expect(!rendered.flatMap { it.items }.single { it.key == "backupExport" }.enabled,
                { "native provider availability must reach shared frame" })
            expect(rendered.map { it.items.firstOrNull()?.key } == listOf(
                "backupExport", "csvExport", "fairEmailExport", "sshBossExport"),
                { "the page draws the four sections the body states, in its order" })
            expect(rendered.flatMap { it.items }.single { it.key == "backupImport" }.enabled,
                { "an available restore stays enabled while its provider is on" })
            // The body states every row once, and the page draws every row it answers — the
            // automatic-backup row included since the GUI unification: this host hands it to the
            // vault screen, which runs the same shared form the desktop runs. A row going missing
            // for any reason fails here instead of quietly shrinking the page.
            val pageKeys = com.fairuniversal.offlineotp.ui.portable.VaultPageBody.BACKUPS.rows().map { it.key }
            val renderedKeys = rendered.flatMap { it.items }.map { it.key }
            expect(pageKeys.toSet() - renderedKeys.toSet() == emptySet<String>(),
                { "the page draws every row it answers" })
            expect(renderedKeys == pageKeys,
                { "every answered row is drawn once, in inventory order" })
            val expectedHandedOff = pageKeys.filter { it in handedOff }
            expect(expectedHandedOff.isNotEmpty() &&
                rendered.flatMap { it.items }.filter { it.key in handedOff }.map { it.key } == expectedHandedOff &&
                rendered.flatMap { it.items }.filter { it.key in handedOff }.all { it.enabled },
                { "every handed-off row is drawn enabled while the session is live" })
            val handOff = com.fairuniversal.offlineotp.Activities.BackupActivity
                .backupPageToolHandOff("csvExport", true)
            expect(handOff.getStringExtra(Constants.EXTRA_BACKUP_PAGE_TOOL) == "csvExport" &&
                handOff.getBooleanExtra("reload", false) &&
                handOff.getStringExtra(Constants.EXTRA_VAULT_TOOL_GENERATION) == VaultSession.generation().toString(),
                { "the handoff names the row and the session it was drawn for" })
            dispatch.invoke(activity, "backupExport")
            expect(pickers == 0, { "disabled backup dispatched" })
            dispatch.invoke(activity, "backupImport")
            expect(pickers == 1, { "enabled restore must open a read-only picker before preview" })
            field("pendingPickerRequestCode").set(activity, Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT)
            dispatch.invoke(activity, "backupImport")
            expect(pickers == 1, { "pending picker must block duplicate actions" })
            field("pendingPickerRequestCode").set(activity, null)
            field("allowExit").set(activity, false)
            dispatch.invoke(activity, "backupImport")
            expect(pickers == 1, { "running task must block actions" })
            field("allowExit").set(activity, true)
            VaultSession.lock()
            dispatch.invoke(activity, "RESTORE_ENCRYPTED")
            expect(pickers == 1, { "locked activity must reject stale action" })
        } finally { VaultSession.lock(); PreferenceManager.reset() }
    }

    check("Shared hardware page wipes passwords and rejects stale, busy and stopped account actions") {
        val fixture = SettingsFixture()
        var dispatched = 0
        val page = com.fairuniversal.offlineotp.ui.host.HardwareKeysComposeView(fixture.context) { _, _ -> dispatched++ }
        val groups = listOf(com.fairuniversal.offlineotp.ui.portable.PortableToolGroup("", listOf(
            com.fairuniversal.offlineotp.ui.portable.PortableToolItem(key = "list", label = "Read"),
            com.fairuniversal.offlineotp.ui.portable.PortableToolItem(key = "disabled", label = "Disabled", enabled = false)
        )))
        fun submit(key: String) {
            val secret = "oath-password".toCharArray()
            page.selectTool(key, secret)
            expect(secret.all { it == '\u0000' }, { "every hardware callback must consume/wipe password array" })
        }
        page.render("Keys", "USB/NFC", "OATH password", groups, "", false)
        submit("disabled"); submit("unknown"); submit("list")
        expect(dispatched == 1, { "only enabled actions dispatch" })
        page.render("Keys", "USB/NFC", "OATH password", groups, "", true)
        submit("list")
        page.clear(); submit("list")
        page.render("Keys", "USB/NFC", "OATH password", groups, "", false)
        submit("list")
        page.close()
        page.render("Keys", "USB/NFC", "OATH password", groups, "", false)
        submit("list")
        expect(dispatched == 2, { "stop may resume; destroyed pages must stay closed" })

        HardwarePageFixture().use { fixture ->
            fixture.feedback(R.string.hardware_copy_done)
            val completed = fixture.status(); expect(completed.isNotEmpty(), { "completion did not reach shared status" })
            fixture.set("generation", -1L); fixture.feedback(R.string.hardware_failed)
            expect(fixture.status() == completed, { "stale operation replaced feedback" })
            fixture.set("generation", VaultSession.generation())
            val account = HardwareOathClient.Account(com.yubico.yubikit.oath.Credential(byteArrayOf(1)), null, 0)
            fixture.render(HardwareOathClient.Accounts("fake-device", listOf(account)))
            val oldKey = fixture.items().first { it.key.startsWith("account:") }.key
            fixture.render(HardwareOathClient.Accounts("fake-device", listOf(account)))
            val stale = "stale".toCharArray(); fixture.dispatch(oldKey, stale)
            expect(stale.all { it == '\u0000' } && fixture.dialog == null, { "stale revision dispatched or retained password" })
            val current = fixture.items().first { it.key.startsWith("account:") }.key
            fixture.set("deviceBusy", true); fixture.dispatch(current, charArrayOf('x'))
            expect(fixture.dialog == null, { "busy operation dispatched" })
            fixture.set("deviceBusy", false)
            val pin = "fresh".toCharArray(); fixture.page.selectTool(current, pin)
            expect(pin.all { it == '\u0000' } && fixture.dialog != null, { "shared account action failed to own password/dispatch" })
            fixture.clear()
            expect(fixture.items().isEmpty() && fixture.dialog == null, { "stop retained shared accounts/work" })
            fixture.dispatch(current, charArrayOf('x')); expect(fixture.dialog == null, { "stopped callback dispatched" })
            VaultSession.lock(); fixture.dispatch(current, charArrayOf('x'))
            expect(fixture.dialog == null, { "locked callback dispatched" })
        }
    }

    check("the vault frame hosts the hardware page instead of opening a window") {
        // The activity is only the context and the content view: the page the host adds is the
        // same shared Compose view the standalone activity inflates, and nothing here touches an
        // Intent, a task or a second window.
        val activity = object : com.fairuniversal.offlineotp.Activities.MainActivity() {
            val overlay = FrameLayout(this)
            @Suppress("UNCHECKED_CAST")
            override fun <T : View> findViewById(id: Int): T? = when (id) {
                android.R.id.content -> overlay as T?
                else -> null
            }
        }
        val host = com.fairuniversal.offlineotp.Activities.HardwarePageHost(
            activity, activity.overlay, { null })
        VaultSession.open(SecretKeySpec(ByteArray(16) { 12 }, "AES"))
        try {
            host.open(com.fairuniversal.offlineotp.ui.vault.HardwarePageAction.LIST)
            expect(host.isOpen, { "the hardware page did not open over the vault frame" })
            expect(activity.overlay.childCount == 1, { "the page is not the frame's only overlay" })
            expect(activity.overlay.getChildAt(0) is com.fairuniversal.offlineotp.ui.host.HardwareKeysComposeView,
                { "the overlay is not the shared hardware page" })
            host.open(com.fairuniversal.offlineotp.ui.vault.HardwarePageAction.COPY)
            expect(activity.overlay.childCount == 1, { "a second shortcut stacked another page" })
            host.pause(); host.resume(); host.locked()
            host.close()
            expect(!host.isOpen && activity.overlay.childCount == 0,
                { "closing the page left it on screen" })
            // A locked session must not open it at all: the page reads the key, never a cached one.
            VaultSession.lock()
            host.open()
            expect(!host.isOpen && activity.overlay.childCount == 0,
                { "a locked session opened the hardware page" })
        } finally {
            host.close()
            VaultSession.lock()
        }
    }

    check("Shared hardware unlock PIN form is single-use and session/lifecycle guarded") {
        val activity = com.fairuniversal.offlineotp.Activities.HardwareUnlockActivity()
        var submissions = 0
        var cancellations = 0
        var supplied = ""
        // The harness passes the shared English value: this activity is never attached, so it has no resources.
        fun host() = com.fairuniversal.offlineotp.ui.host.HardwareUnlockComposeView(
            activity, "USB/NFC", "FIDO PIN", "Unlock", null,
            { pin -> submissions++; supplied = String(pin) }, { cancellations++ },
            com.fairuniversal.offlineotp.ui.unlock.HardwareUnlockStrings())
        val first = host()
        val pin = "123456".toCharArray()
        first.submitPin(pin)
        first.submitPin("retry".toCharArray())
        first.cancelToPassword()
        expect(submissions == 1 && supplied == "123456" && pin.all { it == '\u0000' },
            { "single-use form must wipe submitted PIN" })
        expect(cancellations == 0, { "consumed form cannot cancel a later attempt" })
        val canceled = host()
        canceled.cancelToPassword()
        val canceledPin = "late".toCharArray()
        canceled.submitPin(canceledPin)
        expect(cancellations == 1 && submissions == 1 && canceledPin.all { it == '\u0000' },
            { "cancel must revoke PIN submission" })
        val closed = host()
        closed.close()
        val closedPin = "late".toCharArray()
        closed.submitPin(closedPin)
        expect(submissions == 1 && closedPin.all { it == '\u0000' }, { "closed callback must be inert and scrubbed" })

        val type = activity.javaClass
        fun field(name: String) = type.getDeclaredField(name).apply { isAccessible = true }
        val show = type.getDeclaredMethod("showUnlockForm").apply { isAccessible = true }
        val cleanup = type.getDeclaredMethod("cleanup").apply { isAccessible = true }
        val cancelAttempt = type.getDeclaredMethod("cancelUnlockAttempt",
            com.fairuniversal.offlineotp.ui.host.ComposeDialogHost::class.java).apply { isAccessible = true }
        fun progressHost() = com.fairuniversal.offlineotp.ui.host.BusyProgressComposeView(
            activity, "Keys", "Waiting", "Cancel", {})
        val oldProgress = progressHost()
        val newProgress = progressHost()
        field("progress").set(activity, newProgress)
        cancelAttempt.invoke(activity, oldProgress)
        expect(newProgress.dismissals == 0 && oldProgress.dismissals == 0,
            { "old cancellation callback must not dismiss current attempt" })
        cancelAttempt.invoke(activity, newProgress)
        expect(newProgress.dismissals == 1, { "matching cancellation callback must dismiss its prompt" })
        field("progress").set(activity, null)
        val attempt = VaultSession.beginUnlock()
        field("generation").set(activity, attempt.generation)
        try {
            val unlock = type.getDeclaredMethod("unlock", CharArray::class.java).apply { isAccessible = true }
            val rejected = "background".toCharArray(); unlock.invoke(activity, rejected)
            expect(rejected.all { it == '\u0000' }, { "background unlock retained PIN" })
            show.invokeFor(activity)
            expect(field("unlockForm").get(activity) == null, { "background activity must not present a credential form" })
            field("foreground").set(activity, true)
            show.invokeFor(activity)
            val current = field("unlockForm").get(activity) as? com.fairuniversal.offlineotp.ui.host.HardwareUnlockComposeView
                ?: throw AssertionError("shared unlock form was not shown")
            cleanup.invoke(activity)
            val stoppedPin = "stopped".toCharArray()
            current.submitPin(stoppedPin)
            expect(field("unlockForm").get(activity) == null && stoppedPin.all { it == '\u0000' },
                { "cleanup must dismiss form and revoke its callback" })
            show.invokeFor(activity)
            val stale = field("unlockForm").get(activity) as com.fairuniversal.offlineotp.ui.host.HardwareUnlockComposeView
            VaultSession.lock()
            val stalePin = "stale".toCharArray()
            stale.submitPin(stalePin)
            expect(field("progress").get(activity) == null && stalePin.all { it == '\u0000' },
                { "a stale unlock generation must not start device discovery" })
        } finally { cleanup.invoke(activity); VaultSession.lock() }
    }

    check("Shared Settings overview persists typed dialogs and rejects obsolete native navigation") {
        val fixture = SettingsFixture()
        var recreations = 0
        val activity = object : com.fairuniversal.offlineotp.Activities.SettingsActivity() {
            override fun getString(resId: Int): String = fixture.context.getString(resId)
            override val resources: Resources get() = fixture.context.resources
            override fun recreate() { recreations++ }
        }
        activity.settings = fixture.settings
        val type = com.fairuniversal.offlineotp.Activities.SettingsActivity::class.java
        fun field(name: String) = type.getDeclaredField(name).apply { isAccessible = true }
        val dispatch = type.getDeclaredMethod("dispatchSettingsOverviewAction", String::class.java).apply { isAccessible = true }
        val publish = type.getDeclaredMethod("publishSettingsOverview").apply { isAccessible = true }
        val overview = com.fairuniversal.offlineotp.ui.host.VaultPageComposeView(activity,
            com.fairuniversal.offlineotp.ui.portable.VaultPageBody.SETTINGS, { dispatch.invoke(activity, it) })
        field("settingsOverview").set(activity, overview)
        val key = SecretKeySpec(ByteArray(32) { 12 }, "AES")
        val unlock = VaultSession.beginUnlock()
        VaultSession.activate(key, unlock.generation)
        field("encryptionKey").set(activity, key)
        field("overviewGeneration").set(activity, VaultSession.generation())
        try {
            fixture.settings.setAuthMethod(Constants.AuthMethod.PASSWORD)
            publish.invokeFor(activity)
            overview.selectTool("cardLayout")
            val display = field("settingsConfirmationPrompt").get(activity) as? com.fairuniversal.offlineotp.ui.host.CardDisplayComposeView
                ?: throw AssertionError("Settings must use shared card display form")
            val chosen = fixture.settings.currentCardDisplaySelection(fixture.context).copy(hideIssuer = true, labelSizeSp = 18)
            display.saveSelection(chosen)
            for (invalid in listOf(chosen.copy(labelSizeSp = 99, hideIssuer = false),
                chosen.copy(thumbnailSizeDp = 97, hideIssuer = false),
                chosen.copy(tapToRevealTimeoutSeconds = 601, hideIssuer = false),
                chosen.copy(tokenGroupSize = 1, hideIssuer = false))) {
                expect(!fixture.settings.applyCardDisplaySelection(fixture.context, invalid),
                    { "invalid card selection reached Android storage" })
                expect(fixture.settings.currentCardDisplaySelection(fixture.context).hideIssuer,
                    { "invalid card selection partially updated Android storage" })
            }
            expect(fixture.settings.currentCardDisplaySelection(fixture.context).hideIssuer && fixture.settings.getLabelSize() == 18,
                { "shared Settings display form did not persist typed values" })
            overview.selectTool("autoLock")
            val auto = field("settingsConfirmationPrompt").get(activity) as? com.fairuniversal.offlineotp.ui.host.AutoLockComposeView
                ?: throw AssertionError("Settings must use shared auto-lock form")
            auto.saveTimeout(120, true)
            expect(fixture.settings.currentAutoLockSeconds() == 120 && fixture.settings.getRelockOnBackground(),
                { "shared Settings auto-lock did not persist" })
            overview.selectTool("searchIncludes")
            val search = field("settingsConfirmationPrompt").get(activity) as? com.fairuniversal.offlineotp.ui.host.SearchFieldsComposeView
                ?: throw AssertionError("Settings must use shared search-fields form")
            search.confirmSelection(setOf(1))
            expect(fixture.settings.getSearchValues().toSet() == setOf(Constants.SearchIncludes.ISSUER),
                { "shared Settings search selection did not persist" })
            overview.selectTool("singleTap")
            val tap = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.ChoiceSettingsComposeView
            tap.confirmSelection(-1)
            expect(fixture.settings.getTapSingle() == Constants.TapMode.NOTHING, { "invalid tap selection wrote settings" })
            tap.confirmSelection(2)
            tap.confirmSelection(4)
            expect(fixture.settings.getTapSingle() == Constants.TapMode.COPY, { "single-use tap selection failed" })
            for ((index, mode) in Constants.TapMode.values().withIndex()) {
                overview.selectTool("doubleTap")
                val doubleTap = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.ChoiceSettingsComposeView
                doubleTap.confirmSelection(index)
                expect(fixture.settings.getTapDouble() == mode, { "tap mode mapping changed for $mode" })
            }
            overview.selectTool("singleTap")
            val dismissed = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.ChoiceSettingsComposeView
            dismissed.dismiss()
            dismissed.confirmSelection(0)
            expect(fixture.settings.getTapSingle() == Constants.TapMode.COPY, { "dismissed tap form committed" })
            expect(!fixture.settings.applyPortableAppearance(activity, "purple", false),
                { "appearance adapter accepted unknown wire value" })
            expect(fixture.settings.applyPortableAppearance(activity, "system", true) &&
                fixture.store.getString(com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THEME, "") == "system" &&
                fixture.store.getBoolean(com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THEME_BLACK_AUTO, false),
                { "automatic black theme must be stored under the portable keys as a boolean, not text" })
            overview.selectTool("language")
            val language = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.ChoiceSettingsComposeView
            language.confirmSelection(com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsKind.LANGUAGE.values.indexOf("en"))
            expect(fixture.store.getString(activity.getString(R.string.settings_key_lang), "") == "en",
                { "shared language choice did not preserve resource wire value" })
            expect(recreations == 1, { "accepted language save must close and recreate exactly once" })
            overview.selectTool("appearance")
            val appearance = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.AppearanceComposeView
            appearance.save("black", false)
            expect(fixture.store.getString(com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THEME, "") == "black" &&
                !fixture.store.getBoolean(com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THEME_BLACK_AUTO, true),
                { "shared appearance switch did not persist" })
            overview.selectTool("language")
            val canceledLanguage = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.ChoiceSettingsComposeView
            canceledLanguage.dismiss()
            canceledLanguage.confirmSelection(0)
            expect(fixture.store.getString(activity.getString(R.string.settings_key_lang), "") == "en",
                { "dismissed language form changed locale" })
            overview.selectTool("screenPrivacy")
            val privacy = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView
            expect(privacy.initialSelected == setOf(2), { "privacy form did not preserve secure defaults" })
            privacy.confirmSelection(setOf(9))
            expect(!fixture.settings.getScreenshotsEnabled(), { "invalid privacy index changed settings" })
            privacy.confirmSelection(setOf(0, 1, 2))
            expect(fixture.settings.getScreenshotsEnabled() && fixture.settings.getHideInAppSwitcher() && fixture.settings.getRelockOnScreenOff(),
                { "privacy selection failed to persist all policies" })
            privacy.confirmSelection(emptySet())
            expect(fixture.settings.getScreenshotsEnabled(), { "consumed privacy prompt saved twice" })
            overview.selectTool("screenPrivacy")
            val emptyPrivacy = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView
            emptyPrivacy.confirmSelection(emptySet())
            expect(!fixture.settings.getScreenshotsEnabled() && !fixture.settings.getHideInAppSwitcher() && !fixture.settings.getRelockOnScreenOff(),
                { "privacy form must allow all options unchecked" })
            overview.selectTool("screenPrivacy")
            val canceledPrivacy = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView
            canceledPrivacy.dismiss()
            canceledPrivacy.confirmSelection(setOf(0, 1, 2))
            expect(!fixture.settings.getScreenshotsEnabled(), { "dismissed privacy form wrote settings" })
            overview.selectTool("revealTimeout")
            val reveal = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.NumericPreferenceComposeView
            for (invalid in listOf("", "abc", "4", "61", "2147483648", "1.5")) reveal.submitValue(invalid)
            expect(fixture.settings.getTapToRevealTimeout() == 30, { "invalid reveal timeout was committed" })
            reveal.submitValue("5")
            reveal.submitValue("60")
            expect(fixture.settings.getTapToRevealTimeout() == 5, { "reveal timeout must be bounded and single use" })
            overview.selectTool("revealTimeout")
            val maximumReveal = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.NumericPreferenceComposeView
            maximumReveal.submitValue("60")
            expect(fixture.settings.getTapToRevealTimeout() == 60, { "maximum reveal timeout was rejected" })
            overview.selectTool("inputProtection")
            val protection = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView
            expect(protection.initialSelected.isEmpty(), { "input protections must preserve existing defaults" })
            protection.confirmSelection(setOf(0, 1, 2))
            expect(fixture.settings.getBlockAccessibility() && fixture.settings.getBlockAutofill() && fixture.settings.getAutoUnlockAfterAutofill(),
                { "input protection typed settings did not persist" })
            overview.selectTool("inputProtection")
            val uncheckProtection = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView
            uncheckProtection.confirmSelection(emptySet())
            expect(!fixture.settings.getBlockAccessibility() && !fixture.settings.getBlockAutofill() && !fixture.settings.getAutoUnlockAfterAutofill(),
                { "unchecking input protections must be supported" })
            overview.selectTool("revealTimeout")
            val dismissedReveal = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.NumericPreferenceComposeView
            dismissedReveal.dismiss()
            dismissedReveal.submitValue("30")
            expect(fixture.settings.getTapToRevealTimeout() == 60, { "dismissed reveal form wrote settings" })
            overview.selectTool("backupFiles")
            val backupFiles = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView
            expect(backupFiles.initialSelected == setOf(0, 1), { "manual backup defaults changed" })
            backupFiles.confirmSelection(emptySet())
            expect(!fixture.settings.getBackupAsk() && !fixture.settings.getIsAppendingDateTimeToBackups(),
                { "manual backup options did not save empty selection" })
            backupFiles.confirmSelection(setOf(0, 1))
            expect(!fixture.settings.getBackupAsk(), { "consumed backup form saved twice" })
            overview.selectTool("backupFiles")
            val backupFilesRestore = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView
            backupFilesRestore.confirmSelection(setOf(0, 1))
            expect(fixture.settings.getBackupAsk() && fixture.settings.getIsAppendingDateTimeToBackups(),
                { "manual backup options did not restore checked choices" })
            expect(!fixture.settings.applyBackupRetention(activity, 1), { "unsupported retention choice was accepted" })
            for ((index, keep) in listOf(0, 5, 10, 20, 50).withIndex()) {
                overview.selectTool("backupRetention")
                val retention = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.ChoiceSettingsComposeView
                retention.confirmSelection(index)
                expect(fixture.settings.getAutoBackupKeepCount() == keep, { "retention wire value mapping changed for $keep" })
            }
            overview.selectTool("backupRetention")
            val dismissedRetention = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.ChoiceSettingsComposeView
            dismissedRetention.dismiss()
            dismissedRetention.confirmSelection(0)
            expect(fixture.settings.getAutoBackupKeepCount() == 50, { "dismissed retention form changed policy" })
            overview.selectTool("vaultBehavior")
            val behavior = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView
            expect(behavior.initialSelected.isEmpty(), { "vault behavior defaults changed" })
            behavior.confirmSelection(setOf(3))
            expect(!fixture.settings.isMinimizeAppOnCopyEnabled(), { "invalid vault behavior index wrote settings" })
            behavior.confirmSelection(setOf(0, 1, 2))
            expect(fixture.settings.isMinimizeAppOnCopyEnabled() && fixture.settings.isFocusSearchOnStartEnabled() && fixture.settings.isHideGlobalTimeoutEnabled(),
                { "vault behavior choices did not persist" })
            behavior.confirmSelection(emptySet())
            expect(fixture.settings.isMinimizeAppOnCopyEnabled(), { "consumed behavior form saved twice" })
            overview.selectTool("vaultBehavior")
            val clearBehavior = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView
            clearBehavior.confirmSelection(emptySet())
            expect(!fixture.settings.isMinimizeAppOnCopyEnabled() && !fixture.settings.isFocusSearchOnStartEnabled() && !fixture.settings.isHideGlobalTimeoutEnabled(),
                { "all-unchecked vault behavior failed" })
            val importState = android.os.Bundle().apply {
                putLong("settings_import_feedback_generation", VaultSession.generation())
                putInt("settings_import_feedback_applied", 3)
                putInt("settings_import_feedback_skipped", 2)
                putBoolean("settings_import_feedback_secrets", false)
            }
            val restoreImport = type.getDeclaredMethod("restoreImportFeedback", android.os.Bundle::class.java).apply { isAccessible = true }
            restoreImport.invoke(activity, importState)
            val noticeState = overview.javaClass.getDeclaredField("notice\$delegate").apply { isAccessible = true }
            fun importNotice() = (noticeState.get(overview) as androidx.compose.runtime.MutableState<String>).value
            expect(importNotice().isNotEmpty(), { "same-session import result was not presented" })
            val afterImport = android.os.Bundle()
            type.getDeclaredMethod("saveImportFeedback", android.os.Bundle::class.java).apply { isAccessible = true }.invoke(activity, afterImport)
            expect(afterImport.values.isEmpty(), { "consumed import feedback was saved again" })
            val visibleImportNotice = importNotice()
            importState.putLong("settings_import_feedback_generation", -1L)
            importState.putBoolean("settings_import_feedback_secrets", true)
            restoreImport.invoke(activity, importState)
            expect(importNotice() == visibleImportNotice, { "stale import handoff replaced current feedback" })
            fixture.seed(R.string.settings_key_auto_backup_password_enc, "all_edits")
            overview.selectTool("autoBackupMode")
            val autoBackupMode = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.ChoiceSettingsComposeView
            autoBackupMode.confirmSelection(1)
            expect(fixture.settings.getAutoBackupEncryptedFullEnabled(), { "missing requirements allowed enabling auto backups" })
            autoBackupMode.confirmSelection(0)
            expect(!fixture.settings.getAutoBackupEncryptedPasswordsEnabled(), { "missing requirements prevented disabling backups" })
            expect(!fixture.settings.applyAutoBackupMode(activity, Constants.AutoBackup.ALL_EDITS),
                { "auto-backup persistence adapter bypassed readiness" })
            overview.selectTool("panicActions")
            val panicActions = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView
            expect(panicActions.initialSelected.isEmpty(), { "panic actions must remain opt-in" })
            panicActions.confirmSelection(setOf(0, 1))
            expect(fixture.settings.getPanicResponse() == setOf("accounts", "settings"), { "panic policy values were not preserved" })
            expect(!fixture.settings.isFocusSearchOnStartEnabled(),
                { "configuring panic actions reset unrelated preferences immediately" })
            overview.selectTool("panicActions")
            val clearPanic = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView
            clearPanic.confirmSelection(emptySet())
            expect(fixture.settings.getPanicResponse().isEmpty(), { "empty panic action set was rejected" })
            expect(!fixture.settings.applyPolicyChecklist(activity, PolicyChecklist.PANIC, setOf("invalid")),
                { "policy adapter accepted an unknown action" })
            overview.selectTool("backupBroadcasts")
            val broadcasts = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView
            broadcasts.confirmSelection(setOf(1))
            expect(fixture.settings.getBackupBroadcasts().isEmpty(), { "invalid backup broadcast index saved" })
            broadcasts.confirmSelection(setOf(0))
            expect(fixture.settings.getBackupBroadcasts() == setOf("encrypted"), { "backup broadcast policy was not persisted" })
            broadcasts.confirmSelection(emptySet())
            expect(fixture.settings.isEncryptedBackupBroadcastEnabled(), { "consumed policy prompt saved twice" })
            overview.selectTool("backupBroadcasts")
            val clearBroadcasts = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView
            clearBroadcasts.confirmSelection(emptySet())
            expect(!fixture.settings.isEncryptedBackupBroadcastEnabled(), { "backup broadcast policy could not be disabled" })
            fixture.seed(R.string.settings_key_backup_password, "legacy-secret")
            fixture.seed(R.string.settings_key_backup_password_enc, "wrapped-secret")
            fixture.seed(R.string.settings_key_auto_backup_use_login, false)
            expect(!fixture.settings.applyBackupPasswordSource(activity, true), { "legacy backup password was removed without consent" })
            overview.selectTool("backupPasswordSource")
            val source = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BackupSourceComposeView
            source.confirmSelection(0)
            val cancelRemoval = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BackupSourceComposeView
            expect(fixture.settings.getBackupPassword() == "legacy-secret" && !LoginBackupPolicy.usesLoginPassword(activity),
                { "source selection changed storage before deletion confirmation" })
            cancelRemoval.dismiss()
            expect(fixture.settings.getBackupPassword() == "legacy-secret", { "canceling legacy deletion changed password" })
            overview.selectTool("backupPasswordSource")
            val sourceAgain = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BackupSourceComposeView
            sourceAgain.confirmSelection(0)
            val removal = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BackupSourceComposeView
            val confirmRemoval = { removal.confirmLegacyRemoval() }
            confirmRemoval()
            expect(fixture.settings.getBackupPassword().isEmpty() && LoginBackupPolicy.usesLoginPassword(activity),
                { "confirmed legacy removal/source selection did not persist together" })
            expect(fixture.store.getString(activity.getString(R.string.settings_key_backup_password_enc), "") == "wrapped-secret",
                { "source selection erased wrapped backup password" })
            overview.selectTool("backupPasswordSource")
            val separateSource = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BackupSourceComposeView
            separateSource.confirmSelection(1)
            confirmRemoval()
            expect(!LoginBackupPolicy.usesLoginPassword(activity), { "stale deletion confirmation changed newer source selection" })
            fun credentialState(host: com.fairuniversal.offlineotp.ui.host.BackupPasswordComposeView): com.fairuniversal.offlineotp.ui.unlock.CredentialPairState =
                (host.javaClass.getDeclaredField("form").apply { isAccessible = true }.get(host) as com.fairuniversal.offlineotp.ui.vault.BackupPasswordForm).input
            overview.selectTool("separateBackupPassword")
            val editBackupPassword = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BackupPasswordComposeView
            val pair = credentialState(editBackupPassword)
            expect(pair.password.isEmpty() && pair.confirmation.isEmpty() && pair.valid,
                { "separate credential form preloaded input or disallowed blank clearing" })
            pair.changePassword("one"); pair.changeConfirmation("two")
            editBackupPassword.confirm()
            expect(field("settingsConfirmationPrompt").get(activity) === editBackupPassword,
                { "mismatching credentials were submitted" })
            pair.changePassword(""); pair.changeConfirmation("")
            editBackupPassword.confirm()
            expect(pair.closed && pair.password.isEmpty() && pair.confirmation.isEmpty(),
                { "submitted credential retained secrets" })
            expect(fixture.store.getString(activity.getString(R.string.settings_key_backup_password_enc), "missing") == "",
                { "blank confirmed credential did not clear without KeyStore" })
            expect(!LoginBackupPolicy.usesLoginPassword(activity), { "separate password editor changed source selection" })
            overview.selectTool("separateBackupPassword")
            val canceledBackupPassword = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BackupPasswordComposeView
            val canceledPair = credentialState(canceledBackupPassword)
            canceledPair.changePassword("typed-secret"); canceledPair.changeConfirmation("typed-secret")
            canceledBackupPassword.dismiss()
            canceledBackupPassword.confirm()
            expect(canceledPair.closed && canceledPair.password.isEmpty() && canceledPair.confirmation.isEmpty(),
                { "dismissed credential input retained secrets" })
            expect(!fixture.settings.applySeparateBackupPassword(activity, "x".repeat(InputPolicy.MAX_TEXT_CHARS + 1)),
                { "oversized separate password reached KeyStore wrapping" })
            overview.selectTool("resetKeyStore")
            expect(field("settingsConfirmationPrompt").get(activity) == null, { "KeyStore reset was available before special-feature opt-in" })
            overview.selectTool("specialFeatures")
            val special = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.ChoiceSettingsComposeView
            special.confirmSelection(1)
            expect(fixture.settings.getSpecialFeatures(), { "shared special-feature selection did not persist" })
            fixture.seed(R.string.settings_key_backup_password_enc, "reset-must-not-run")
            overview.selectTool("resetKeyStore")
            val cancelReset = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.KeyStoreResetComposeView
            cancelReset.dismiss()
            expect(fixture.store.getString(activity.getString(R.string.settings_key_backup_password_enc), "") == "reset-must-not-run",
                { "canceling reset changed backup credentials" })
            overview.selectTool("resetKeyStore")
            val revokedReset = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.KeyStoreResetComposeView
            fixture.seed(R.string.settings_key_special_features, false)
            val resetCallback = { revokedReset.confirm() }
            resetCallback()
            expect(fixture.store.getString(activity.getString(R.string.settings_key_backup_password_enc), "") == "reset-must-not-run",
                { "revoked special-feature reset confirmation erased backup credentials" })
            revokedReset.dismiss()
            publish.invokeFor(activity)
            overview.selectTool("specialFeatures")
            val disableSpecial = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.ChoiceSettingsComposeView
            disableSpecial.confirmSelection(0)
            resetCallback()
            expect(!fixture.settings.getSpecialFeatures(), { "stale reset confirmation changed newer settings" })
            fixture.seed(R.string.settings_key_encryption, "password")
            // Enrollment moved to password screens; Settings only exposes revocation.
            BiometricKeyStore.setEnabled(activity, true)
            type.getDeclaredMethod("showSharedBiometricSelection").apply { isAccessible = true }.invoke(activity)
            val biometricSelection = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BiometricDisableComposeView
            val revoke = { biometricSelection.confirm() }
            revoke()
            expect(!BiometricKeyStore.isEnabled(activity), { "shared biometric disabling failed" })
            var permitted: (() -> Boolean)? = null
            var deliver: ((Boolean, BiometricKeyStore.BiometricError?) -> Unit)? = null
            var callbacks = 0
            var accepted = false
            val enrollment = com.fairuniversal.offlineotp.Utilities.PasswordBiometricEnrollment(activity) { _, _, owns, done ->
                permitted = owns
                deliver = done
            }
            val cancelledKey = ByteArray(32) { 7 }
            enrollment.start(cancelledKey, VaultSession.generation()) { key -> callbacks++; accepted = key != null }
            expect(enrollment.pending && permitted!!.invoke(), { "verified enrollment did not hold its owned key" })
            enrollment.cancel()
            expect(!enrollment.pending && !permitted!!.invoke() && cancelledKey.all { it == 0.toByte() } && callbacks == 1 && !accepted,
                { "stopping enrollment did not revoke persistence and wipe key" })
            deliver!!.invoke(true, null)
            expect(callbacks == 1, { "late biometric result completed a cancelled unlock" })
            val acceptedKey = ByteArray(32) { 9 }
            enrollment.start(acceptedKey, VaultSession.generation()) { key ->
                callbacks++
                accepted = key?.all { it == 9.toByte() } == true
            }
            deliver!!.invoke(false, BiometricKeyStore.BiometricError.CANCELLED)
            expect(callbacks == 2 && accepted && acceptedKey.all { it == 0.toByte() },
                { "optional enrollment cancellation lost password unlock or retained key" })
            deliver!!.invoke(true, null)
            expect(callbacks == 2, { "duplicate enrollment callback repeated unlock" })
            var rejectedEnrollment: BiometricKeyStore.BiometricError? = null
            BiometricKeyStore.save(activity, ByteArray(32), permitted = { false }) { success, error ->
                expect(!success, { "revoked biometric persistence succeeded" })
                rejectedEnrollment = error
            }
            expect(rejectedEnrollment == BiometricKeyStore.BiometricError.CANCELLED, { "guarded biometric store did not reject revoked ownership" })
            val beforeObsoleteNavigation = recreations
            overview.selectTool("advanced")
            expect(activity.settingsConfirmationPrompt == null && recreations == beforeObsoleteNavigation,
                { "obsolete native destination must not reopen" })
            overview.selectTool("authentication")
            val authSelection = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.AuthenticationSelectionComposeView
            authSelection.confirmSelection(0)
            expect(fixture.settings.getAuthMethod() == Constants.AuthMethod.PASSWORD,
                { "password encryption accepted no authentication" })
            activity.dismissSettingsPrompts()
            overview.selectTool("encryption")
            val encSelection = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.EncryptionSelectionComposeView
            // Cancel preserves the current encryption and never launches a destructive task.
            encSelection.dismiss()
            activity.dismissSettingsPrompts()
            expect(fixture.settings.getEncryption() == Constants.EncryptionType.PASSWORD, { "cancel changed encryption" })
            field("canGoBack").set(activity, false)
            publish.invokeFor(activity)
            overview.selectTool("cardLayout")
            expect(field("settingsConfirmationPrompt").get(activity) == null, { "task-busy overview dispatched settings action" })
            field("canGoBack").set(activity, true)
            field("overviewPickerPending").set(activity, true)
            publish.invokeFor(activity)
            overview.selectTool("cardLayout")
            expect(field("settingsConfirmationPrompt").get(activity) == null, { "pending picker must block more settings actions" })
            field("overviewPickerPending").set(activity, false)
            publish.invokeFor(activity)
            overview.selectTool("singleTap")
            val staleTap = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.ChoiceSettingsComposeView
            staleTap.dismiss()
            overview.selectTool("autoLock")
            val stale = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.AutoLockComposeView
            activity.onSuccessfulEncryptionChange(Constants.EncryptionType.PASSWORD,
                SecretKeySpec(ByteArray(32) { 11 }, "AES"))
            stale.saveTimeout(600, false)
            expect(fixture.settings.currentAutoLockSeconds() == 120, { "old dialog crossed an authorized key change" })
            overview.selectTool("autoLock")
            val afterKeyChange = field("settingsConfirmationPrompt").get(activity) as? com.fairuniversal.offlineotp.ui.host.AutoLockComposeView
                ?: throw AssertionError("overview was not rebound after authorized key change")
            // Replace the current form to capture a live privacy callback before locking.
            afterKeyChange.dismiss()
            field("settingsConfirmationPrompt").set(activity, null)
            overview.selectTool("screenPrivacy")
            val stalePrivacy = field("settingsConfirmationPrompt").get(activity) as com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView
            VaultSession.lock()
            afterKeyChange.saveTimeout(600, false)
            dismissedRetention.confirmSelection(0)
            expect(fixture.settings.getAutoBackupKeepCount() == 50, { "old retention callback changed policy after lock" })
            stalePrivacy.confirmSelection(setOf(0, 1, 2))
            expect(!fixture.settings.getScreenshotsEnabled(), { "locked privacy form changed settings" })
            staleTap.confirmSelection(0)
            expect(fixture.settings.getTapSingle() == Constants.TapMode.COPY, { "stale tap form changed settings after lock" })
            expect(fixture.settings.currentAutoLockSeconds() == 120 && fixture.settings.getRelockOnBackground(),
                { "stale shared Settings callback changed preferences" })
        } finally { overview.clear(); VaultSession.lock(); PreferenceManager.reset() }
    }

    check("Biometric form bridge rejects pending and dismissed password submissions") {
        var submissions = 0
        val prompt = com.fairuniversal.offlineotp.ui.host.BiometricEnableComposeView(
            android.app.Activity(), "Biometric", "Confirm", "Password", "Enable", "Cancel",
            { submissions++; "Fixture failure" }, {})
        expect(prompt.submitPassword("fixture") == "Fixture failure" && submissions == 1,
            { "idle form did not report verifier error" })
        prompt.updateOperation(true)
        prompt.submitPassword("duplicate")
        expect(submissions == 1, { "pending biometric operation accepted duplicate password" })
        prompt.updateOperation(false, "Enrollment cancelled")
        prompt.submitPassword("retry")
        expect(submissions == 2, { "failed biometric operation prevented retry" })
        prompt.dismiss()
        prompt.updateOperation(false, "late failure")
        prompt.submitPassword("late")
        expect(submissions == 2, { "dismissed biometric form dispatched a password" })
    }

    check("Preference import host consumes actions once and rejects dismissed callbacks") {
        var imports = 0
        var cancellations = 0
        fun prompt() = com.fairuniversal.offlineotp.ui.host.PreferencesImportComposeView(
            android.app.Activity(), 1, 0, "Apply", { imports++ }, { cancellations++ },
            com.fairuniversal.offlineotp.ui.vault.PreferencesImportStrings())
        val accepted = prompt()
        accepted.confirm(); accepted.confirm(); accepted.cancel()
        expect(imports == 1 && cancellations == 0, { "import confirmation replayed" })
        val cancelled = prompt()
        cancelled.cancel(); cancelled.confirm(); cancelled.cancel()
        expect(imports == 1 && cancellations == 1, { "cancelled import applied or cancelled twice" })
        val dismissed = prompt()
        dismissed.dismiss(); dismissed.confirm(); dismissed.cancel()
        expect(imports == 1 && cancellations == 1, { "externally dismissed import dispatched callbacks" })
    }

    check("Shared settings export rejects stale writes and wipes detached buffers") {
        var active = true
        var bytes = byteArrayOf(1, 2, 3)
        var writes = 0
        val flow = com.fairuniversal.offlineotp.ui.portable.PreferencesExportFlow(object : com.fairuniversal.offlineotp.ui.portable.PreferencesExportPort {
            override fun generation() = 1L
            override fun authorized() = active
            override fun prepare(includeSecrets: Boolean) = com.fairuniversal.offlineotp.ui.portable.PreferencesExportPayload(bytes, 1, false)
            override fun write(destination: String, payload: com.fairuniversal.offlineotp.ui.portable.PreferencesExportPayload, authorized: () -> Boolean): Boolean { writes++; return true }
        })
        expect(flow.prepare(false), { "prepare" })
        active = false
        expect(flow.save("content://fixture/never-write") == null && writes == 0 && bytes.all { it == 0.toByte() },
            { "stale export retained settings or wrote without authority" })
        active = true; bytes = byteArrayOf(4, 5, 6)
        expect(flow.prepare(false), { "prepare cancel" })
        flow.clear()
        expect(bytes.all { it == 0.toByte() } && flow.save("content://fixture/never-write") == null && writes == 0,
            { "cancelled export buffer not wiped or late save wrote" })
    }

    check("fatal authentication result revokes the vault before mounting common acknowledgement") {
        val app = ComponentContext()
        val activity = object : MainActivity() {
            override fun getString(resId: Int): String = app.getString(resId)
        }
        val key = SecretKeySpec(ByteArray(32) { 86 }, "AES")
        val attempt = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, attempt.generation) is SessionCommandResult.Applied, { "unlock" })
        try {
            val result = MainActivity::class.java.getDeclaredMethod("onActivityResult", INT_TYPE, INT_TYPE, Intent::class.java)
                .apply { isAccessible = true }
            result.invoke(activity, Constants.INTENT_MAIN_AUTHENTICATE, android.app.Activity.RESULT_CANCELED, null)
            expect(VaultSession.getKey() == null, { "rejected authentication retained vault authority" })
            expect(activity.contentView is com.fairuniversal.offlineotp.ui.host.TerminalFailureComposeView,
                { "terminal failure did not mount the common renderer" })
            expect(activity.removedTasks == 0, { "failure disappeared before it could be acknowledged" })
            activity.authenticate(R.string.auth_msg_authenticate)
            expect(activity.startedRequests.isEmpty(), { "terminal screen reopened authentication" })
            val view = activity.contentView!!
            val action = view.javaClass.getDeclaredField("onClose").apply { isAccessible = true }.get(view) as () -> Unit
            action()
            expect(activity.removedTasks == 1, { "acknowledgement did not remove the task" })
        } finally { VaultSession.lock(); PreferenceManager.reset() }
    }

    check("terminal password failure clears input and rejects late submission") {
        val app = ComponentContext()
        val activity = object : AuthenticateActivity() {
            override fun getString(resId: Int): String = app.getString(resId)
        }
        val type = AuthenticateActivity::class.java
        val failure = type.getDeclaredMethod("showTerminalFailure", INT_TYPE).apply { isAccessible = true }
        failure.invoke(activity, R.string.auth_toast_password_missing)
        expect(activity.contentView is com.fairuniversal.offlineotp.ui.host.TerminalFailureComposeView,
            { "password failure did not mount common acknowledgement" })
        type.getDeclaredField("authForeground").apply { isAccessible = true }.setBoolean(activity, true)
        type.getDeclaredMethod("startAuthTask", String::class.java).apply { isAccessible = true }.invoke(activity, "late")
        expect(!type.getDeclaredField("authTaskRunning").apply { isAccessible = true }.getBoolean(activity),
            { "terminal failure accepted a late credential submission" })
        val state = android.os.Bundle()
        type.getDeclaredMethod("onSaveInstanceState", android.os.Bundle::class.java).apply { isAccessible = true }.invoke(activity, state)
        expect(state.getInt("terminal_auth_failure", 0) == R.string.auth_toast_password_missing,
            { "terminal failure status did not survive recreation" })
        val view = activity.contentView!!
        val action = view.javaClass.getDeclaredField("onClose").apply { isAccessible = true }.get(view) as () -> Unit
        action()
        expect(activity.isFinishing() && activity.resultCode != android.app.Activity.RESULT_OK,
            { "terminal acknowledgement returned authentication success" })
    }

    check("controller backup outcomes use shared foreground feedback and safe post-close notifications") {
        val app = ComponentContext()
        val activity = object : MainActivity() {
            override fun getString(resId: Int): String = app.getString(resId)
            override fun getApplicationContext(): Context = app
        }
        val type = MainActivity::class.java
        fun field(name: String) = type.getDeclaredField(name).apply { isAccessible = true }
        val adapter = SandboxHarness(activity)
        val page = com.fairuniversal.offlineotp.ui.vault.VaultViewHost(com.fairuniversal.offlineotp.ui.vault.VaultStrings.English,
            com.fairuniversal.offlineotp.ui.vault.VaultActions())
        val key = SecretKeySpec(ByteArray(32) { 87 }, "AES")
        val attempt = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, attempt.generation) is SessionCommandResult.Applied, { "unlock" })
        adapter.encryptionKey = key
        field("adapter").set(activity, adapter.controller)
        field("composeVaultView").set(activity, page)
        field("composeVaultGeneration").setLong(activity, VaultSession.generation())
        field("feedbackForeground").setBoolean(activity, true)
        val make = AndroidVaultController::class.java.getDeclaredMethod("backupFeedbackCallback").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        fun callback() = make.invoke(adapter.controller) as UiBasedBackgroundTask.OutcomeCallback<BackupTaskResult>
        val noticeField = page.javaClass.getDeclaredField("notice\$delegate").apply { isAccessible = true }
        fun notice() = (noticeField.get(page) as androidx.compose.runtime.MutableState<String>).value
        try {
            callback().onOutcome(TaskOutcome.Value(BackupTaskResult.success(BackupTaskResult.ResultType.BACKUP, "private-path")))
            expect(notice().isNotEmpty() && app.notifications.posted.isEmpty(), { "foreground backup did not use shared notice" })
            field("feedbackForeground").setBoolean(activity, false)
            val late = callback()
            late.onOutcome(TaskOutcome.Failure(TaskFailure.UNEXPECTED_EXCEPTION))
            expect(app.notifications.posted.size == 1, { "paused host swallowed backup failure" })
            val before = app.notifications.posted.size
            callback().onOutcome(TaskOutcome.Cancelled(com.fairuniversal.offlineotp.Tasks.TaskCancellation.EXPLICIT))
            expect(app.notifications.posted.size == before, { "cancelled backup emitted a result" })
            field("feedbackForeground").setBoolean(activity, true)
            val old = callback()
            val previousNotice = notice()
            VaultSession.lock()
            old.onOutcome(TaskOutcome.Value(BackupTaskResult.success(BackupTaskResult.ResultType.BACKUP, "private-path")))
            expect(notice() == previousNotice && app.notifications.posted.size == before + 1,
                { "stale backup reached the foreground or lost its post-close outcome" })
            expect(app.notifications.posted.none { it.second.contentText?.toString()?.contains("private-path") == true },
                { "backup notification disclosed task payload" })
        } finally {
            type.getDeclaredMethod("clearVaultFeedbackTimer").apply { isAccessible = true }.invoke(activity)
            page.clear(); adapter.lockEntries(); VaultSession.lock(); PreferenceManager.reset()
        }
    }

    check("Backup result feedback waits for a matching vault frame and rejects stale or unknown kinds") {
        val fixture = SettingsFixture()
        val activity = object : MainActivity() {
            override fun getString(resId: Int): String = fixture.context.getString(resId)
        }
        val type = MainActivity::class.java
        fun field(name: String) = type.getDeclaredField(name).apply { isAccessible = true }
        val accept = type.getDeclaredMethod("acceptBackupFeedback", android.content.Intent::class.java).apply { isAccessible = true }
        val deliver = findHostMethod("deliverBackupFeedback").apply { isAccessible = true }
        val adapter = SandboxHarness(fixture.context)
        field("adapter").set(activity, adapter.controller)
        val page = com.fairuniversal.offlineotp.ui.vault.VaultViewHost(com.fairuniversal.offlineotp.ui.vault.VaultStrings.English,
            com.fairuniversal.offlineotp.ui.vault.VaultActions())
        val key = SecretKeySpec(ByteArray(32) { 41 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        adapter.encryptionKey = key
        fun result(kind: String, generation: Long = VaultSession.generation()) = android.content.Intent()
            .putExtra("backup_feedback_kind", kind)
            .putExtra("backup_feedback_generation", generation.toString())
        val noticeField = page.javaClass.getDeclaredField("notice\$delegate").apply { isAccessible = true }
        fun message() = (noticeField.get(page) as androidx.compose.runtime.MutableState<String>).value
        try {
            accept.invoke(activity, result("arbitrary-provider-text"))
            expect(field("pendingBackupNotice").get(activity) == null, { "unknown result kind accepted" })
            accept.invoke(activity, result("export_success"))
            expect(field("pendingBackupNotice").get(activity) != null, { "result lost before frame existed" })
            field("composeVaultView").set(activity, page)
            field("composeVaultGeneration").setLong(activity, -1L)
            deliver.invokeFor(activity)
            expect(message().isEmpty(), { "result published into mismatched frame" })
            field("composeVaultGeneration").setLong(activity, VaultSession.generation())
            deliver.invokeFor(activity)
            expect(message().isEmpty() && field("pendingBackupNotice").get(activity) != null,
                { "background delivery consumed the pending result" })
            field("feedbackForeground").setBoolean(activity, true)
            deliver.invokeFor(activity)
            expect(message().isNotEmpty() && field("pendingBackupNotice").get(activity) == null,
                { "matching result not consumed/presented" })
            val revisionField = page.javaClass.getDeclaredField("noticeRevision\$delegate").apply { isAccessible = true }
            fun revision() = (revisionField.get(page) as androidx.compose.runtime.MutableState<Long>).value
            val shownRevision = revision()
            val feedback = findHostMethod("showVaultFeedback", INT_TYPE, LONG_TYPE).apply { isAccessible = true }
            feedback.invokeFor(activity, R.string.email_export_success, -1L)
            expect(revision() == shownRevision, { "old export result crossed sessions" })
            feedback.invokeFor(activity, R.string.email_export_success, VaultSession.generation())
            expect(revision() > shownRevision, { "current export result was rejected" })
            val currentRevision = revision()
            deliver.invokeFor(activity)
            accept.invoke(activity, result("import_success", -1L))
            expect(revision() == currentRevision, { "consumed or stale result republished" })
            VaultSession.lock()
            accept.invoke(activity, result("import_success"))
            expect(revision() == currentRevision, { "locked session accepted success" })
        } finally {
            type.getDeclaredMethod("clearVaultFeedbackTimer").apply { isAccessible = true }.invoke(activity)
            page.clear(); adapter.lockEntries(); VaultSession.lock(); PreferenceManager.reset()
        }
    }

    check("Google batch duplicate warning is rendered in the shared progress dialog without dropping the batch") {
        val fixture = SettingsFixture()
        val activity = object : MainActivity() {
            override fun getString(resId: Int): String = fixture.context.getString(resId)
        }
        val type = MainActivity::class.java
        val adapter = SandboxHarness(fixture.context)
        type.getDeclaredField("adapter").apply { isAccessible = true }.set(activity, adapter.controller)
        val key = SecretKeySpec(ByteArray(32) { 52 }, "AES")
        val unlock = VaultSession.beginUnlock()
        expect(VaultSession.activate(key, unlock.generation) is SessionCommandResult.Applied, { "unlock" })
        adapter.encryptionKey = key
        val scan = findHostMethod("addMigrationQRCode", String::class.java, Boolean::class.javaPrimitiveType!!).apply { isAccessible = true }
        val collector = type.getDeclaredField("migrationCollector").apply { isAccessible = true }
        val dialog = type.getDeclaredField("activeMigrationDialog").apply { isAccessible = true }
        val firstPart = "otpauth-migration://offline?data=CiIKCkhlbGxvId6tvu8SBWFsaWNlGgdFeGFtcGxlIAEoATACEAIYAiAAKLlg"
        try {
            scan.invokeFor(activity, firstPart, true)
            val pending = collector.get(activity) as? MigrationBatchCollector
            expect(pending != null && pending.allowAdditional, { "batch was not staged with its issuer policy" })
            scan.invokeFor(activity, firstPart, false)
            val progress = dialog.get(activity) as com.fairuniversal.offlineotp.ui.host.SingleChoiceSelectionComposeView
            val message = progress.javaClass.getDeclaredField("message").apply { isAccessible = true }.get(progress) as String
            expect(message.endsWith(fixture.context.getString(R.string.google_import_already_scanned)) &&
                collector.get(activity) === pending, { "duplicate warning was not in dialog or discarded the batch" })
            findHostMethod("addQRCode", String::class.java, Boolean::class.javaPrimitiveType!!)
                .invokeFor(activity, "otpauth://totp/Example?secret=JBSWY3DPEHPK3PXP", false)
            val wrongFormat = dialog.get(activity) as com.fairuniversal.offlineotp.ui.host.SingleChoiceSelectionComposeView
            val warning = wrongFormat.javaClass.getDeclaredField("message").apply { isAccessible = true }.get(wrongFormat) as String
            expect(warning.endsWith(fixture.context.getString(R.string.google_import_expected_qr)) &&
                collector.get(activity) === pending, { "ordinary QR displaced active batch or warning was hidden" })
        } finally {
            findHostMethod("dismissMigrationImport").invokeFor(activity)
            adapter.lockEntries(); VaultSession.lock(); PreferenceManager.reset()
        }
    }

    check("Authentication feedback is foreground-only and cleared on retry background and close") {
        val page = com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView(
            Context(), "Authenticate", "Fixture", "Unlock", "Unlocking",
            "Hardware", "Biometric", "Password", "Show", "Hide", false, false, {}, {})
        val field = page.javaClass.getDeclaredField("feedback\$delegate").apply { isAccessible = true }
        fun message() = (field.get(page) as androidx.compose.runtime.MutableState<String?>).value
        page.showFeedback("Hidden")
        expect(message() == null, { "background auth accepted feedback" })
        page.render(false, false, true, true)
        page.showFeedback("Biometric cancelled")
        expect(message() == "Biometric cancelled", { "foreground feedback missing" })
        page.selectAction("biometric")
        expect(message() == null, { "retry retained old authentication error" })
        page.showFeedback("IME retry")
        page.clearFeedback()
        expect(message() == null, { "host retry retained old authentication error" })
        page.showFeedback("Unavailable")
        page.render(false, false, true, false)
        expect(message() == null, { "background transition retained feedback" })
        page.render(false, false, true, true)
        page.showFeedback("Pending")
        page.close(); page.showFeedback("Late")
        expect(message() == null, { "closed authentication page retained feedback" })
    }

    check("Export surfaces count what the host found and say what an import would do") {
        val surfaces = com.fairuniversal.offlineotp.ui.portable.VaultExportSurfaces()
        val summary = com.fairuniversal.offlineotp.ui.portable.PortableExportSummary()
        summary.foreignPasswords = 3
        summary.archives = 1
        summary.passwordGroups = listOf(
            com.fairuniversal.offlineotp.ui.portable.PortableExportGroup("Firefox", 2),
            com.fairuniversal.offlineotp.ui.portable.PortableExportGroup("Chrome", 1))
        val passwords = surfaces.passwords(summary)
        val rows = passwords.sections.flatMap { it.rows }
        expect(rows.map { it.key } == listOf("foreign", "archives", "pwGroup:0", "pwGroup:1"),
            { "password export rows: ${rows.map { it.key }}" })
        expect(rows.first { it.key == "foreign" }.value == "3", { "the host's count was ignored" })
        expect(rows.last().title == "Group 2: Chrome — 1 records", { "group row: ${rows.last().title}" })
        // The window's own confirm button is the export, and it is not a row: each group is a row the
        // dispatch answers, so nothing here can start the write early.
        expect(!passwords.showConfirm && passwords.confirmLabel == "Export",
            { "export confirm: ${passwords.confirmLabel} / ${passwords.showConfirm}" })

        val archives = surfaces.archives(com.fairuniversal.offlineotp.ui.portable.PortableExportSummary())
        expect(archives.sections.flatMap { it.rows }.isEmpty(), { "an empty archive picker listed a row" })
        summary.archiveCandidates = listOf(
            com.fairuniversal.offlineotp.ui.portable.PortableExportCandidate(6, "Bank archive"))
        expect(surfaces.archives(summary).sections.flatMap { it.rows }.single().key == "archiveExportSelect:6",
            { "the picked archive row lost its index" })

        // An unreadable preferences file replaces the counts with its reason.
        summary.preferencesFailure = com.fairuniversal.offlineotp.ui.portable.PreferencesImportFailure.INVALID
        val refused = surfaces.preferencesImport(summary)
        val refusedRows = refused.sections.flatMap { it.rows }
        expect(refusedRows.map { it.key } == listOf("info"), { "refused import rows: ${refusedRows.map { it.key }}" })
        expect(!refused.showConfirm, { "unreadable preferences offered Apply" })
        expect(refused.message.startsWith("That file"), { "refused import message: ${refused.message}" })
        summary.preferencesFailure = null
        summary.preferencesApplied = 7
        summary.preferencesSkipped = 2
        val preview = surfaces.preferencesImport(summary).sections.flatMap { it.rows }
        expect(preview.map { it.key } == listOf("info", "count", "skipped"), { "preview rows: ${preview.map { it.key }}" })
        expect(preview.first { it.key == "skipped" }.value == "2", { "skipped count: ${preview.first { it.key == "skipped" }.value}" })
    }

    check("hardware admission policy exhaustively gates consent, capability, busy state and typed words") {
        val policy = com.fairuniversal.offlineotp.ui.portable.HardwareInteractionPolicy
        val surfaces = com.fairuniversal.offlineotp.ui.portable.VaultHardwareSurfaces()
        for (busy in listOf(false, true)) for (consent in listOf(false, true))
            for (supported in listOf(false, true)) for (selected in listOf(false, true)) {
                expect(policy.canCopy(busy, selected, consent, supported) == (!busy && selected && consent && supported),
                    { "copy admission changed" })
                val summary = com.fairuniversal.offlineotp.ui.portable.PortableHardwareSummary()
                summary.busy = busy; summary.copyConsent = consent; summary.copyIndex = if (selected) 0 else -1
                summary.supportedNfc = supported; summary.supportedUsb = supported
                val page = surfaces.seedCopy(summary)
                val actions = page.sections.flatMap { it.rows }.filter { it.key in listOf("hardwareSeedNFC", "hardwareSeedUSB") }
                expect(actions.all { it.enabled == (!busy && supported) }, { "copy rows lost transport capability projection" })
                expect(page.busy == busy, { "dedicated copy form lost busy projection" })
                for (counterBased in listOf(false, true)) {
                    summary.counterConsent = consent
                    summary.accounts = listOf(com.fairuniversal.offlineotp.ui.portable.PortableHardwareAccount("account", counterBased, supported))
                    val calculate = surfaces.oath(summary).sections.flatMap { it.rows }.first { it.key == "hardwareCalculate:0" }
                    expect(calculate.enabled == !busy, { "OATH capability projection changed; consent belongs to shared form" })
                }
                val remove = surfaces.remove(summary).sections.flatMap { it.rows }.first { it.key == "hardwareRemoveConfirm" }
                expect(remove.enabled == !busy, { "removal offered during work" })
            }
        for (busy in listOf(false, true)) for (capable in listOf(false, true))
            for (name in listOf("", "account")) for (word in listOf("", "rename", "RENAME", "DELETE")) {
                val summary = com.fairuniversal.offlineotp.ui.portable.PortableHardwareSummary()
                summary.busy = busy; summary.renameName = name; summary.renameConfirmation = word
                summary.renameIndex = 0; summary.deleteIndex = 0; summary.deleteConfirmation = word
                summary.accounts = listOf(com.fairuniversal.offlineotp.ui.portable.PortableHardwareAccount("account", false, capable))
                val rows = surfaces.oath(summary).sections.flatMap { it.rows }
                expect(rows.first { it.key == "hardwareRenameConfirm" }.enabled ==
                    (!busy && capable && name.isNotEmpty() && word == "RENAME"), { "rename readiness changed" })
                expect(rows.first { it.key == "hardwareDeleteConfirm" }.enabled == (!busy && word == "DELETE"),
                    { "delete readiness changed" })
            }
    }

    check("Hardware enrollment offers only the transports the host has and the PIN it typed") {
        val surfaces = com.fairuniversal.offlineotp.ui.portable.VaultHardwareSurfaces()
        val summary = com.fairuniversal.offlineotp.ui.portable.PortableHardwareSummary()
        summary.supportedNfc = true
        summary.supportedUsb = false
        summary.fidoPin = "1234"
        summary.transportStatus = "Hold the key to the phone"
        val idle = surfaces.enroll(summary)
        expect(idle.key == "hardwareEnroll", { "enroll key: ${idle.key}" })
        val rows = idle.sections.flatMap { it.rows }
        expect(rows.map { it.key } == listOf("hardwareEnrollInfo", "hardwareFidoPIN",
            "hardwareEnrollNFC", "hardwareEnrollUSB"), { "enroll rows: ${rows.map { it.key }}" })
        expect(rows.first { it.key == "hardwareFidoPIN" }.value == "1234", { "typed PIN was not shown" })
        expect(rows.first { it.key == "hardwareFidoPIN" }.kind ==
            com.fairuniversal.offlineotp.ui.portable.PortableRow.KIND_SECURE, { "PIN row is not masked" })
        expect(rows.first { it.key == "hardwareEnrollNFC" }.enabled, { "NFC was offered but unavailable" })
        expect(!rows.first { it.key == "hardwareEnrollUSB" }.enabled, { "USB was offered but unavailable" })
        expect(idle.message == "Hold the key to the phone", { "status line: ${idle.message}" })
        // A running operation disables everything and says what it is waiting for.
        summary.busy = true
        summary.message = "The key did not answer."
        val busy = surfaces.enroll(summary)
        expect(busy.sections.flatMap { it.rows }.none {
            it.enabled && it.kind != com.fairuniversal.offlineotp.ui.portable.PortableRow.KIND_INFO
        }, { "busy enrollment still offered actions" })
        expect(busy.message.contains("Waiting for key") && !busy.message.contains("did not answer"),
            { "busy message: ${busy.message}" })
    }

    check("OATH page lists what the key holds and gates the typed confirmations") {
        val surfaces = com.fairuniversal.offlineotp.ui.portable.VaultHardwareSurfaces()
        val summary = com.fairuniversal.offlineotp.ui.portable.PortableHardwareSummary()
        summary.supportedNfc = true
        summary.accounts = listOf(
            com.fairuniversal.offlineotp.ui.portable.PortableHardwareAccount("alice@example.org", false, true),
            com.fairuniversal.offlineotp.ui.portable.PortableHardwareAccount("bob@example.org", true, false))
        summary.renameIndex = 0
        summary.renameConfirmation = "RENAM"
        val rows = surfaces.oath(summary).sections.flatMap { it.rows }
        val keys = rows.map { it.key }
        expect(keys.take(5) == listOf("hardwareInfo", "hardwarePassword", "hardwareCounterConsent",
            "hardwareNFC", "hardwareUSB"), { "oath header rows: $keys" })
        expect(keys.contains("hardwareCalculate:1") && keys.contains("hardwareDeleteSelect:1"),
            { "account rows missing: $keys" })
        // A key whose ID cannot be renamed safely says so instead of offering the command.
        val rename = rows.first { it.key == "hardwareRenameSelect:1" }
        expect(!rename.enabled && rename.detail.contains("Noncanonical"), { "rename gate: ${rename.detail}" })
        // The rename command stays disabled until the word is typed exactly.
        expect(!rows.first { it.key == "hardwareRenameConfirm" }.enabled, { "rename confirmed too early" })
        summary.renameConfirmation = "RENAME"
        summary.renameName = "alice"
        val confirmed = surfaces.oath(summary).sections.flatMap { it.rows }
        expect(confirmed.first { it.key == "hardwareRenameConfirm" }.enabled, { "typed word ignored" })
        // A delete confirmation is gated the same way, and its explanation names the account.
        summary.renameIndex = -1
        summary.deleteIndex = 1
        summary.deleteConfirmation = "DELETE"
        val deleting = surfaces.oath(summary).sections.flatMap { it.rows }
        expect(deleting.first { it.key == "hardwareDeleteConfirm" }.enabled, { "typed delete word ignored" })
        expect(deleting.first { it.key == "hardwareDeleteWarning" }.title.contains("bob@example.org"),
            { "delete warning does not name the account" })
        // No code, no code row: an expired code is the host's to withhold.
        expect(!deleting.any { it.key == "hardwareCode" }, { "an expired code was still drawn" })
    }

    check("Seed copy picks a candidate, or says there is none") {
        val surfaces = com.fairuniversal.offlineotp.ui.portable.VaultHardwareSurfaces()
        val summary = com.fairuniversal.offlineotp.ui.portable.PortableHardwareSummary()
        val picker = surfaces.seedCopy(summary).sections.flatMap { it.rows }
        expect(picker.map { it.key } == listOf("hardwareSeedInfo", "hardwareSeedEmpty"),
            { "empty picker rows: ${picker.map { it.key }}" })
        summary.copyCandidates = listOf(
            com.fairuniversal.offlineotp.ui.portable.PortableHardwareCandidate(4, "Example: alice"))
        val listed = surfaces.seedCopy(summary).sections.flatMap { it.rows }
        expect(listed.map { it.key } == listOf("hardwareSeedInfo", "hardwareSeedSelect:4"),
            { "picker rows: ${listed.map { it.key }}" })
        summary.copyIndex = 4
        summary.copyName = "Example: alice"
        summary.supportedUsb = true
        val chosen = surfaces.seedCopy(summary).sections.flatMap { it.rows }
        expect(chosen.map { it.key } == listOf("hardwareSeedInfo", "hardwareSeedSelected",
            "hardwareSeedPassword", "hardwareSeedTouch", "hardwareSeedConsent",
            "hardwareSeedNFC", "hardwareSeedUSB"), { "chosen rows: ${chosen.map { it.key }}" })
        expect(chosen.first { it.key == "hardwareSeedConsent" }.checked == false,
            { "consent was pre-granted" })
        expect(!chosen.first { it.key == "hardwareSeedNFC" }.enabled && chosen.first { it.key == "hardwareSeedUSB" }.enabled,
            { "copy transport capability projection changed; consent is enforced by the shared form" })
        summary.copyConsent = true
        val consented = surfaces.seedCopy(summary).sections.flatMap { it.rows }
        expect(!consented.first { it.key == "hardwareSeedNFC" }.enabled && consented.first { it.key == "hardwareSeedUSB" }.enabled,
            { "transport availability ignored after consent" })
    }

    check("Removing hardware unlock describes what it does not touch") {
        val surfaces = com.fairuniversal.offlineotp.ui.portable.VaultHardwareSurfaces()
        val summary = com.fairuniversal.offlineotp.ui.portable.PortableHardwareSummary()
        summary.message = "No key unlock is enrolled."
        val page = surfaces.remove(summary)
        expect(page.key == "hardwareRemove" && !page.showConfirm, { "remove key/confirm: ${page.key}" })
        val rows = page.sections.flatMap { it.rows }
        expect(rows.map { it.key } == listOf("hardwareRemoveInfo", "hardwareRemoveConfirm"),
            { "remove rows: ${rows.map { it.key }}" })
        expect(rows.first().kind == com.fairuniversal.offlineotp.ui.portable.PortableRow.KIND_INFO,
            { "the explanation is not an info row" })
        expect(page.message == "No key unlock is enrolled.", { "remove message: ${page.message}" })
        expect(page.dismissLabel == "Cancel", { "remove dismiss: ${page.dismissLabel}" })
    }

    check("Entry action sheet shows the rows the entry has, in the sheet's order") {
        val surfaces = com.fairuniversal.offlineotp.ui.portable.VaultOperationSurfaces()
        val summary = com.fairuniversal.offlineotp.ui.portable.PortableEntrySummary()
        summary.index = 4
        summary.kind = "HOTP"
        summary.revealed = true
        summary.hasOtpUri = true
        summary.accountToCopy = "alice@example.org"
        val sheet = surfaces.entryActions(summary)
        expect(sheet.key == "more:4", { "action sheet key: ${sheet.key}" })
        expect(!sheet.showConfirm, { "the action sheet offered a confirm button" })
        val keys = sheet.sections.flatMap { it.rows }.map { it.key }
        expect(keys == listOf("copy:4", "copyAccount:4", "reveal:4", "edit:4", "details:4",
            "thumbnail:4", "qr:4", "step:4", "counter:4", "delete:4"), { "action rows: $keys" })
        // Nothing to copy means no row: a hidden entry offers no copy and no export.
        val hidden = com.fairuniversal.offlineotp.ui.portable.PortableEntrySummary()
        hidden.kind = "NOTE"
        val hiddenKeys = surfaces.entryActions(hidden).sections.flatMap { it.rows }.map { it.key }
        expect(hiddenKeys == listOf("reveal:0", "thumbnail:0", "delete:0"),
            { "hidden note rows: $hiddenKeys" })
        // An entry the host does not have answers with the sheet's own empty shape.
        val missing = surfaces.entryActions(com.fairuniversal.offlineotp.ui.portable.PortableEntrySummary())
        expect(missing.key == "more:" && missing.sections.isEmpty(), { "empty action sheet: ${missing.key}" })
    }

    check("Details page keeps secret fields behind reveal and names its actions") {
        val surfaces = com.fairuniversal.offlineotp.ui.portable.VaultOperationSurfaces()
        val summary = com.fairuniversal.offlineotp.ui.portable.PortableEntrySummary()
        summary.index = 2
        summary.kind = "TOTP"
        summary.issuer = "Example"
        summary.label = "alice"
        summary.hiddenLabel = "secret note"
        summary.digits = 6
        summary.period = 30
        val hidden = surfaces.entryDetails(summary, secretsVisible = false)
        val hiddenRows = hidden.sections.flatMap { it.rows }
        expect(hiddenRows.none { it.title == "Password" }, { "a concealed entry showed its password field" })
        expect(hiddenRows.none { it.title == "Tags" }, { "removed metadata row" })
        summary.revealed = true
        val shown = surfaces.entryDetails(summary, secretsVisible = false).sections.flatMap { it.rows }
        expect(shown.any { it.title == "Password" && it.value == "secret note" }, { "revealed password missing" })
        expect(shown.any { it.title == "Period" && it.value == "30 s" }, { "period row: ${shown.map { it.title }}" })
        expect(shown.map { it.key }.takeLast(2) == listOf("edit:2", "delete:2"), { "detail actions" })
        // Info rows are keyed by position, so a translated label cannot change a key.
        expect(shown.filter { it.kind == com.fairuniversal.offlineotp.ui.portable.PortableRow.KIND_INFO }
            .all { it.key.startsWith("info:") || it.key.startsWith("pwField:") }, { "info keys" })
    }

    check("Password editor tags secret columns and keeps text ones readable") {
        val surfaces = com.fairuniversal.offlineotp.ui.portable.VaultOperationSurfaces()
        val summary = com.fairuniversal.offlineotp.ui.portable.PortableEntrySummary()
        summary.index = 7
        summary.kind = "PASSWORD"
        summary.issuer = "Bank"
        summary.label = "alice"
        summary.thumbnail = ""
        summary.passwordColumns = listOf(
            com.fairuniversal.offlineotp.ui.portable.PortableEntryColumn("username", "alice"),
            com.fairuniversal.offlineotp.ui.portable.PortableEntryColumn("password", "stored"),
            com.fairuniversal.offlineotp.ui.portable.PortableEntryColumn("Notes", "kept"))
        val rows = surfaces.passwordEdit(mapOf("issuer" to "Bank Ltd"), summary, listOf("bank", "mail"))
            .sections.flatMap { it.rows }
        val columns = rows.filter { it.key.startsWith("pwCol:") }
        expect(columns.size == 3, { "column rows: ${columns.map { it.key }}" })
        expect(columns[0].key == "pwCol:0:TEXT:username", { "text column key: ${columns[0].key}" })
        expect(columns[0].value == "alice", { "text column value was masked" })
        expect(columns[1].key == "pwCol:1:SECRET:password" && columns[1].value.isEmpty(),
            { "secret column key/value: ${columns[1].key} / ${columns[1].value}" })
        expect(rows.first { it.key == "issuer" }.value == "Bank Ltd", { "the draft did not reach the editor" })
        expect(rows.any { it.key == "thumbnailCatalog" && it.value == "bank,mail" }, { "catalogue row" })
        val other = com.fairuniversal.offlineotp.ui.portable.PortableEntrySummary()
        other.kind = "TOTP"
        val refused = surfaces.passwordEdit(emptyMap(), other, emptyList())
        expect(refused.message.isNotEmpty() && refused.sections.isEmpty(), { "password editor accepted an OTP entry" })
    }

    check("Copy pickers name email identities by their stored position") {
        val surfaces = com.fairuniversal.offlineotp.ui.portable.VaultOperationSurfaces()
        val summary = com.fairuniversal.offlineotp.ui.portable.PortableEntrySummary()
        summary.index = 1
        summary.kind = "EMAIL"
        summary.emailIncomingSecret = true
        summary.emailOutgoingIdentities = listOf(0, 2)
        val rows = surfaces.copySelect(summary).sections.flatMap { it.rows }
        expect(rows.map { it.key } == listOf("copyImapPassword:1", "copySmtpPassword:1", "copySmtpPasswordIdx:1:2"),
            { "email copy rows: ${rows.map { it.key }}" })
        expect(rows[2].title == "Outgoing #3 password", { "indexed title: ${rows[2].title}" })
        val passwords = com.fairuniversal.offlineotp.ui.portable.PortableEntrySummary()
        passwords.index = 1
        passwords.kind = "PASSWORD"
        passwords.passwordChoices = listOf("Main", "Old")
        val choices = surfaces.copyPasswordSelect(passwords).sections.flatMap { it.rows }
        expect(choices.map { it.key } == listOf("copyPasswordChoice:1:0", "copyPasswordChoice:1:1"),
            { "choice keys: ${choices.map { it.key }}" })
    }

    check("QR overlay carries the payload and the matrix the host drew") {
        val surfaces = com.fairuniversal.offlineotp.ui.portable.VaultOperationSurfaces()
        val sized = surfaces.qr("otpauth://x", 3, "1110", "qr")
        expect(sized.title == "QR code" && !sized.showConfirm, { "qr surface title/confirm" })
        expect(sized.sections.flatMap { it.rows }.map { it.key } == listOf("info", "matrixSize", "matrixBits"),
            { "qr rows: ${sized.sections.flatMap { it.rows }.map { it.key }}" })
        // No matrix (the payload had no drawing) leaves the payload row only, which is what the host falls
        // back on when it has to show the plain surface instead of a QR dialog.
        val plain = surfaces.qr("otpauth://x", 0, "", "qr")
        expect(plain.sections.flatMap { it.rows }.map { it.key } == listOf("info"), { "qr fallback rows" })
    }

    check("About feedback replacement and close reject stale dismissal and publication") {
        val page = com.fairuniversal.offlineotp.ui.host.AboutScreenComposeView(
            android.app.Activity(), "fixture", emptyList(), emptyList(), { true }, {}, {},
            com.fairuniversal.offlineotp.ui.vault.AboutStrings(),
            com.fairuniversal.offlineotp.ui.vault.SharedNavigationStrings())
        val field = page.javaClass.getDeclaredField("notice\$delegate").apply { isAccessible = true }
        fun message() = (field.get(page) as androidx.compose.runtime.MutableState<String>).value
        val old = page.showNotice("Copied")
        val current = page.showNotice("Copied")
        page.dismissNotice(old)
        expect(message() == "Copied", { "stale About expiry removed replacement" })
        page.dismissNotice(current)
        expect(message().isEmpty(), { "About feedback could not be dismissed" })
        page.showNotice("Pending")
        page.close(); page.showNotice("Late")
        expect(message().isEmpty(), { "closed About retained feedback" })
    }

    check("Activity content reserves navigation cutout and IME space once without accumulating padding") {
        val view = android.view.View(Context())
        view.setPadding(2, 3, 4, 5)
        com.fairuniversal.offlineotp.Utilities.ActivityContentInsets.applyTo(view)
        fun dispatch(bars: androidx.core.view.Insets, cutout: androidx.core.view.Insets, ime: androidx.core.view.Insets) {
            val insets = androidx.core.view.WindowInsetsCompat(mapOf(1 to bars, 2 to cutout, 4 to ime))
            val consumed = androidx.core.view.ViewCompat.dispatchApplyWindowInsets(view, insets)
            expect(consumed === androidx.core.view.WindowInsetsCompat.CONSUMED, { "children would apply system insets twice" })
        }
        val none = androidx.core.view.Insets(0, 0, 0, 0)
        val bars = androidx.core.view.Insets(0, 24, 0, 48)
        dispatch(bars, none, none)
        expect(view.paddingTop == 27 && view.paddingBottom == 53, { "navigation/status bar overlaps content" })
        dispatch(bars, none, none)
        expect(view.paddingBottom == 53, { "insets accumulated on redispatch" })
        dispatch(bars, none, androidx.core.view.Insets(0, 0, 0, 300))
        expect(view.paddingBottom == 305, { "IME and navigation insets were added rather than unioned" })
        dispatch(androidx.core.view.Insets(48, 0, 0, 0), androidx.core.view.Insets(60, 0, 0, 0), none)
        expect(view.paddingLeft == 62 && view.paddingBottom == 5, { "landscape cutout/navigation or keyboard dismissal failed" })
    }

    check("Dialog content owns IME insets independently from the activity") {
        val content = android.view.View(Context())
        content.setPadding(1, 2, 3, 4)
        val dialogWindow = object : android.view.Window() {
            override val decorView = object : android.view.View(Context()) {
                @Suppress("UNCHECKED_CAST")
                override fun <T : android.view.View> findViewById(id: Int): T? =
                    if (id == android.R.id.content) content as T else null
            }
        }
        com.fairuniversal.offlineotp.Utilities.ActivityContentInsets.installDialog(null)
        com.fairuniversal.offlineotp.Utilities.ActivityContentInsets.installDialog(dialogWindow)
        val keyboard = androidx.core.view.WindowInsetsCompat(mapOf(
            1 to androidx.core.view.Insets(0, 24, 0, 48),
            4 to androidx.core.view.Insets(0, 0, 0, 300)))
        androidx.core.view.ViewCompat.dispatchApplyWindowInsets(content, keyboard)
        expect(content.paddingTop == 26 && content.paddingBottom == 304,
            { "dialog content overlaps system bars or keyboard" })
        androidx.core.view.ViewCompat.dispatchApplyWindowInsets(content, keyboard)
        expect(content.paddingBottom == 304, { "dialog padding accumulated on IME redispatch" })
        androidx.core.view.ViewCompat.dispatchApplyWindowInsets(content, androidx.core.view.WindowInsetsCompat())
        expect(content.paddingBottom == 4, { "dialog keyboard dismissal retained IME padding" })
    }

    check("Email import password bridge permits failure retry but rejects consumed and dismissed reads") {
        var reads = 0
        val page = com.fairuniversal.offlineotp.ui.host.EmailImportPasswordComposeView(
            android.app.Activity(), { reads++; reads >= 2 }, {},
            com.fairuniversal.offlineotp.ui.vault.EmailImportStrings())
        page.readPassword("wrong")
        page.readPassword("correct")
        page.readPassword("duplicate")
        expect(reads == 2, { "email password form replayed success or blocked failure retry" })
        val closed = com.fairuniversal.offlineotp.ui.host.EmailImportPasswordComposeView(
            android.app.Activity(), { reads++; true }, {},
            com.fairuniversal.offlineotp.ui.vault.EmailImportStrings())
        closed.dismiss(); closed.readPassword("late")
        expect(reads == 2, { "dismissed email form dispatched password" })
    }

    check("Vault host feedback expires by revision and cannot survive session close") {
        val page = com.fairuniversal.offlineotp.ui.vault.VaultViewHost(com.fairuniversal.offlineotp.ui.vault.VaultStrings.English,
            com.fairuniversal.offlineotp.ui.vault.VaultActions())
        val field = page.javaClass.getDeclaredField("notice\$delegate").apply { isAccessible = true }
        fun message() = (field.get(page) as androidx.compose.runtime.MutableState<String>).value
        val old = page.showNotice("Picker failure")
        val current = page.showNotice("Picker failure")
        page.dismissNotice(old)
        expect(message() == "Picker failure", { "stale vault expiry removed replacement" })
        page.dismissNotice(current)
        expect(message().isEmpty(), { "current vault notice failed to dismiss" })
        page.showNotice("Pending")
        page.clear(); page.showNotice("Late callback")
        expect(message().isEmpty(), { "vault feedback survived closing frame" })
    }

    check("Backup feedback rejects stale dismissals and closed-host publication") {
        val page = com.fairuniversal.offlineotp.ui.host.VaultPageComposeView(Context(),
            com.fairuniversal.offlineotp.ui.portable.VaultPageBody.BACKUPS, {})
        val field = page.javaClass.getDeclaredField("notice\$delegate").apply { isAccessible = true }
        fun message() = (field.get(page) as androidx.compose.runtime.MutableState<String>).value
        val first = page.showNotice("Picker failed")
        val second = page.showNotice("Picker failed")
        page.dismissNotice(first)
        expect(message() == "Picker failed", { "old timer cleared replacement backup feedback" })
        page.dismissNotice(second)
        expect(message().isEmpty(), { "current backup feedback could not be dismissed" })
        val closing = page.showNotice("Another failure")
        page.clear()
        page.showNotice("Late failure"); page.dismissNotice(closing)
        expect(message().isEmpty(), { "closed backup page republished feedback" })
    }

    check("Shared Settings feedback rejects stale expiry, repeated-message dismissals and closed updates") {
        val page = com.fairuniversal.offlineotp.ui.host.VaultPageComposeView(Context(),
            com.fairuniversal.offlineotp.ui.portable.VaultPageBody.SETTINGS, { })
        val field = page.javaClass.getDeclaredField("notice\$delegate").apply { isAccessible = true }
        fun message(): String = (field.get(page) as androidx.compose.runtime.MutableState<String>).value
        val old = page.showNotice("Save failed")
        val current = page.showNotice("Save failed")
        expect(current > old, { "repeated notice did not replace ownership" })
        page.dismissNotice(old)
        expect(message() == "Save failed", { "stale notice expiry cleared replacement" })
        page.dismissNotice(current)
        expect(message().isEmpty(), { "current notice could not be dismissed" })
        val closing = page.showNotice("Another failure")
        page.clear()
        page.dismissNotice(closing)
        page.showNotice("late notice")
        expect(message().isEmpty(), { "closed page retained or republished feedback" })
    }

    check("the intro activity mounts the shared Compose wizard instead of the library pager") {
        val wizard = IntroWizard()
        wizard.createWizard()
        expect(wizard.contentView is com.fairuniversal.offlineotp.ui.host.SetupWizardComposeView,
            { "the wizard still mounts the native library controls" })
    }

    check("the shared wizard is welcome-and-password then completion, and gates the password page") {
        val view = setupWizard(validate = { password, confirmation ->
            if (password != confirmation) "Passwords must match." else null
        })
        // The welcome text and the password fields are one page, so the first step already gates on
        // the credentials: there is no Next that only turns a page of prose.
        expect(view.currentStep() == 0, { "the wizard must open on the credential page" })
        view.changePassword("secret"); view.changeConfirmation("other")
        view.goNext()
        expect(view.currentStep() == 0, { "mismatched credentials advanced the wizard" })
        view.changeConfirmation("secret")
        view.goNext()
        expect(view.currentStep() == 1, { "valid credentials did not reach the completion step" })
        view.goBack()
        expect(view.currentStep() == 0, { "back from the completion step was lost" })
        view.render(busy = true, completed = false)
        view.goNext(); view.goBack()
        expect(view.currentStep() == 0, { "busy wizard navigated" })
        view.render(busy = false, completed = false)
        view.close()
        view.goNext(); view.goBack(); view.submitCreate(); view.submitRestore()
        expect(view.currentStep() == 0, { "destroyed wizard navigated" })
    }

    check("the shared wizard sends one completion action and finishes only after success") {
        var creates = 0
        var restores = 0
        var finishes = 0
        val view = setupWizard(finish = { finishes++ },
            create = { _ -> creates++ }, restore = { restores++ })
        view.goNext(); view.goNext()
        expect(view.currentStep() == 1, { "the wizard did not reach the completion step" })
        view.submitRestore(); view.submitCreate(); view.submitRestore()
        expect(restores == 1 && creates == 0, { "the completion step dispatched more than one action" })
        view.goNext()
        expect(finishes == 0, { "an unfinished setup finished the wizard" })
        view.render(busy = false, completed = true)
        view.goNext()
        expect(finishes == 1, { "a completed setup could not finish" })
        view.submitCreate()
        expect(creates == 0, { "a completed setup created another vault" })
        view.goBack()
        expect(view.currentStep() == 1, { "a completed setup reopened the credential step" })
        view.close()
    }

    check("a failed first-run restore leaves the completion step usable") {
        val state = com.fairuniversal.offlineotp.ui.unlock.SetupWizardState()
        state.changePassword("a secret passphrase"); state.changeConfirmation("a secret passphrase")
        state.goNext()
        expect(state.currentStep() == 1, { "the wizard did not reach the completion step" })
        expect(state.pressRestore(), { "the completion step refused a restore press" })
        expect(state.busy, { "a restore press did not mark the step busy" })
        state.goBack()
        expect(state.currentStep() == 1, { "a step navigated while the restore was in flight" })
        // The host reports the outcome; a bad backup password must not strand the page. It used to:
        // `busy` stayed set, which disabled Back, Next, Create and Restore at once.
        state.renderRestore(false, "The backup password was incorrect.")
        expect(!state.busy, { "a reported restore failure left the step busy" })
        expect(state.notice.isNotEmpty(), { "the failure was not published" })
        expect(state.completionTitle(com.fairuniversal.offlineotp.ui.unlock.SharedSetupWizardStrings())
            .isNotEmpty(), { "a failed restore showed no title" })
        state.goBack()
        expect(state.currentStep() == 0, { "a failed restore could not go back" })
        state.goNext()
        expect(state.pressRestore(), { "a failed restore could not be retried" })
        expect(!state.pressRestore(), { "a second restore press dispatched again" })
        state.close()
    }

    check("the shared wizard refuses an unpaired surrogate by default") {
        val state = com.fairuniversal.offlineotp.ui.unlock.SetupWizardState()
        state.changePassword("secret\uD800"); state.changeConfirmation("secret\uD800")
        state.goNext()
        expect(state.currentStep() == 0, { "the wizard accepted a broken character" })
        state.changeConfirmation("secret")
        state.goNext()
        expect(state.currentStep() == 0, { "the wizard advanced on mismatch after a broken character" })
    }

    check("the shared wizard bounds credential input and drops it once setup owns it") {
        val view = setupWizard()
        view.goNext()
        view.changePassword("x".repeat(InputPolicy.MAX_TEXT_CHARS + 1))
        expect(view.passwordSnapshot().isEmpty(), { "oversized setup password was accepted" })
        view.changePassword("secret"); view.changeConfirmation("secret")
        expect(view.passwordSnapshot() == "secret", { "credential changes were not bridged" })
        view.clearCredentials()
        expect(view.passwordSnapshot().isEmpty(), { "credential snapshot survived ownership transfer" })
        view.changePassword("later")
        view.close()
        view.changePassword("stale"); view.changeConfirmation("stale"); view.goNext()
        expect(view.passwordSnapshot().isEmpty(), { "destroyed wizard accepted a late credential" })
    }

    check("Shared authentication host rejects hidden shortcuts and stale/background actions") {
        val actions = ArrayList<String>()
        val host = com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView(android.app.Activity(),
            "Unlock", "Message", "Unlock", "Unlocking", "Hardware", "Biometric",
            "Password", "Show", "Hide", false, false, { actions.add("unlock") }, { actions.add(it) })
        host.render(false, false, false, true)
        host.selectAction("hardware"); host.selectAction("biometric"); host.selectAction("unknown")
        expect(actions.isEmpty(), { "unavailable authentication shortcut dispatched" })
        host.selectAction("unlock"); host.selectAction("unlock")
        expect(actions == listOf("unlock"), { "authentication host dispatched duplicate attempts" })
        host.render(false, true, true, false)
        host.selectAction("hardware")
        expect(actions.size == 1, { "background authentication host dispatched" })
        host.render(false, true, true, true)
        host.selectAction("hardware")
        host.render(true, true, true, true)
        host.selectAction("biometric")
        expect(actions == listOf("unlock", "hardware"), { "busy authentication host dispatched shortcut" })
        host.render(false, true, true, true)
        host.selectAction("biometric")
        host.close()
        host.render(false, true, true, true)
        host.selectAction("unlock")
        expect(actions == listOf("unlock", "hardware", "biometric"), { "closed authentication view dispatched" })
        val credential = host.javaClass.getDeclaredField("credential").apply { isAccessible = true }.get(host) as com.fairuniversal.offlineotp.ui.unlock.CredentialInputState
        expect(credential.closed && credential.value.isEmpty(), { "closed authentication host retained credential state" })
    }

    check("a restore adopts its entries visible and leaves the vault's own entries alone") {
        fun totp(label: String) = Entry(Entry.OTPType.TOTP, ENTRY_SEED, 30, 6, "", label,
            TokenCalculator.HashAlgorithm.SHA1)
        // The document format writes `details_visible` only when it is true, so an entry restored from
        // a backup that never carried the field arrives concealed: the row would lose its code,
        // timings and every copy/edit affordance and keep the Reveal button alone.
        val imported = arrayListOf(totp("restored"), totp("restored-two"))
        val hidden = totp("kept").apply { setDetailsVisible(false) }
        expect(imported.none { it.areDetailsVisible() }, { "the fixture did not start concealed" })
        val merged = com.fairuniversal.offlineotp.Utilities.VaultRestoreMerge.plan(imported, listOf(hidden), replace = false)
        expect(merged.filter { it !== hidden }.all { it.areDetailsVisible() }, { "a restored entry stayed concealed" })
        expect(!hidden.areDetailsVisible(), { "a merge revealed an entry the vault already held" })
        val replaced = com.fairuniversal.offlineotp.Utilities.VaultRestoreMerge.plan(
            arrayListOf(totp("replacement")), listOf(hidden), replace = true)
        expect(replaced.single().areDetailsVisible(), { "a replacing restore stayed concealed" })
        // Idempotent, and never a way to conceal anything.
        com.fairuniversal.offlineotp.Utilities.RestoredEntries.show(merged)
        expect(merged.filter { it !== hidden }.all { it.areDetailsVisible() }, { "adoption was not idempotent" })
        merged.forEach { it.destroy() }; hidden.destroy(); replaced.forEach { it.destroy() }
    }

    check("every settings row is one row, whichever contract it came from") {
        // The page/dialog split used to mean two row renderers with different spacing and a
        // different shape for a bare action. One projection now feeds both.
        val tool = com.fairuniversal.offlineotp.ui.portable.PortableToolItem("CARD_LAYOUT", "Card layout",
            detail = "Full", value = "3", enabled = false)
        val action = tool.asSurfaceRow()
        expect(action.key == "CARD_LAYOUT" && action.title == "Card layout", { "tool row lost its identity" })
        expect(action.detail == "Full" && action.value == "3" && !action.enabled, { "tool row lost its state" })
        expect(action.kind == com.fairuniversal.offlineotp.ui.vault.SurfaceRowKind.ACTION, { "tool action is not an action" })
        val info = com.fairuniversal.offlineotp.ui.portable.PortableToolItem("info", "12 entries",
            interactive = false).asSurfaceRow()
        expect(info.kind == com.fairuniversal.offlineotp.ui.vault.SurfaceRowKind.INFO, { "info row is actionable" })
        // The iPhone's surfaces already drew toggles, inline fields and info; the shared row keeps
        // every kind instead of dropping the ones a page has never needed.
        fun portable(kind: String, checked: Boolean = false) =
            com.fairuniversal.offlineotp.ui.portable.PortableRow("key", "Title", value = "v", kind = kind, checked = checked)
        val kinds = listOf(
            com.fairuniversal.offlineotp.ui.portable.PortableRow.KIND_BUTTON to
                com.fairuniversal.offlineotp.ui.vault.SurfaceRowKind.ACTION,
            com.fairuniversal.offlineotp.ui.portable.PortableRow.KIND_ACTION to
                com.fairuniversal.offlineotp.ui.vault.SurfaceRowKind.ACTION,
            com.fairuniversal.offlineotp.ui.portable.PortableRow.KIND_INFO to
                com.fairuniversal.offlineotp.ui.vault.SurfaceRowKind.INFO,
            com.fairuniversal.offlineotp.ui.portable.PortableRow.KIND_TOGGLE to
                com.fairuniversal.offlineotp.ui.vault.SurfaceRowKind.TOGGLE,
            com.fairuniversal.offlineotp.ui.portable.PortableRow.KIND_TEXT to
                com.fairuniversal.offlineotp.ui.vault.SurfaceRowKind.FIELD,
            com.fairuniversal.offlineotp.ui.portable.PortableRow.KIND_SECURE to
                com.fairuniversal.offlineotp.ui.vault.SurfaceRowKind.FIELD,
        )
        for ((kind, expected) in kinds) {
            val row = portable(kind, checked = true).asSurfaceRow()
            expect(row.kind == expected, { "portable row kind $kind became ${row.kind}" })
            expect(row.title == "Title" && row.value == "v", { "portable row $kind lost its text" })
            if (kind == com.fairuniversal.offlineotp.ui.portable.PortableRow.KIND_TOGGLE)
                expect(row.checked, { "a toggle row lost its state" })
        }
        expect(portable(com.fairuniversal.offlineotp.ui.portable.PortableRow.KIND_SECURE).asSurfaceRow().secure,
            { "a secure field is not masked" })
        expect(!portable(com.fairuniversal.offlineotp.ui.portable.PortableRow.KIND_TEXT).asSurfaceRow().secure,
            { "a plain field was masked" })
        // The numbers a page and a dialog share are named once.
        val metrics = com.fairuniversal.offlineotp.ui.vault.SurfaceRowMetrics
        expect(metrics.SECTION_SPACING_DP == 12 && metrics.TITLE_SPACING_DP == 4 && metrics.ROW_SPACING_DP == 2,
            { "row metrics drifted" })
        expect(com.fairuniversal.offlineotp.ui.vault.PAGE_INSET_DP == 16 &&
            com.fairuniversal.offlineotp.ui.vault.PAGE_SPACING_DP == 12, { "page metrics drifted" })
    }

    check("filtered-empty portable vault retains the common global countdown") {
        val empty = com.fairuniversal.offlineotp.ui.portable.PortableVaultState.EMPTY
        val filtered = empty.copy(
            query = "no matching account", cards = emptyList(),
            tabs = listOf(com.fairuniversal.offlineotp.ui.portable.PortableChip("OTP", 4, true)),
            globalProgress = 0.5f
        )
        expect(filtered.cards.isEmpty() && filtered.hasEntriesInAnyTab, { "filter lost the vault count" })
        val policy = com.fairuniversal.offlineotp.ui.vault.SharedVaultHeaderPolicy.of(
            hasEntries = filtered.hasEntriesInAnyTab, globalProgress = filtered.globalProgress)
        expect(policy.showProgress, { "filtered-empty vault hid the countdown" })
        expect(!empty.hasEntriesInAnyTab, { "empty vault reported entries" })
        val emptyPolicy = com.fairuniversal.offlineotp.ui.vault.SharedVaultHeaderPolicy.of(
            hasEntries = empty.hasEntriesInAnyTab, globalProgress = 0.5f)
        expect(!emptyPolicy.showProgress, { "empty vault drew a countdown" })
    }

    check("common entry creation navigation normalizes capabilities and rejects stale switches") {
        val modes = com.fairuniversal.offlineotp.ui.vault.EntryCreationMode.values()
        for (editing in listOf(false, true)) for (password in listOf(false, true)) for (email in listOf(false, true)) {
            for (initial in modes) {
                val navigation = com.fairuniversal.offlineotp.ui.vault.EntryCreationNavigation(initial, editing, password, email)
                val allowedInitial = !editing && when (initial) {
                    com.fairuniversal.offlineotp.ui.vault.EntryCreationMode.PASSWORD -> password
                    com.fairuniversal.offlineotp.ui.vault.EntryCreationMode.EMAIL -> email
                    else -> true
                }
                expect(navigation.mode == if (allowedInitial) initial else modes[0], { "unsupported initial editor selected" })
                for (next in modes) {
                    val oldMode = navigation.mode
                    val epoch = navigation.epoch
                    val available = !editing && when (next) {
                        com.fairuniversal.offlineotp.ui.vault.EntryCreationMode.PASSWORD -> password
                        com.fairuniversal.offlineotp.ui.vault.EntryCreationMode.EMAIL -> email
                        else -> true
                    }
                    val accepted = navigation.switchTo(next, epoch)
                    expect(accepted == (available && next != oldMode), { "mode switch policy diverged" })
                    expect(navigation.epoch == epoch + if (accepted) 1L else 0L, { "epoch changed on refused switch" })
                    if (accepted) {
                        expect(!navigation.switchTo(oldMode, epoch), { "removed editor callback changed a newer form" })
                        expect(navigation.mode == next, { "stale callback changed mode" })
                    }
                }
            }
        }
    }

    check("entry-family shared presentation preserves editing busy artwork and safe diagnostics") {
        val picker = com.fairuniversal.offlineotp.ui.vault.SharedThumbnailPickerStrings(
            automatic = "auto-caption", keepCurrentArtwork = "keep-caption")
        val emailWords = com.fairuniversal.offlineotp.ui.vault.SharedEmailAccountStrings(automatic = "email-caption")
        for (editing in listOf(false, true)) for (busy in listOf(false, true)) for (catalog in listOf(emptyList(), listOf("mark"))) {
            val surfaces = listOf(
                com.fairuniversal.offlineotp.ui.vault.EntryEditorSurface.Manual(
                    inputKey = "manual", initial = com.fairuniversal.offlineotp.ui.portable.PortableEntryDraft(secret = "private-sentinel"),
                    editing = editing, busy = busy, error = null, onSubmit = {}, onDismiss = {},
                    thumbnailNames = catalog, pickerStrings = picker),
                com.fairuniversal.offlineotp.ui.vault.EntryEditorSurface.Password(
                    inputKey = "password", initial = com.fairuniversal.offlineotp.ui.portable.PortablePasswordEditDraft(password = "private-sentinel"),
                    editing = editing, busy = busy, failed = false, onSubmit = {}, onDismiss = {},
                    thumbnailNames = catalog, pickerStrings = picker),
                com.fairuniversal.offlineotp.ui.vault.EntryEditorSurface.Email(
                    inputKey = "email", initial = com.fairuniversal.offlineotp.ui.portable.PortableEmailAccountDraft(incomingPassword = "private-sentinel"),
                    editing = editing, busy = busy, error = null, onSubmit = {}, onDismiss = {},
                    thumbnailNames = catalog, pickerStrings = picker, strings = emailWords))
            for (surface in surfaces) {
                expect(surface.switchesEnabled == (!editing && !busy), { "edit/busy form offered creation switches" })
                expect(surface.editActionsEnabled == (editing && !busy), { "create/busy form offered edit tools" })
                expect(surface.artworkAvailable == catalog.isNotEmpty(), { "empty catalogue invented an artwork capability" })
                val expected = if (editing) "keep-caption" else if (surface is com.fairuniversal.offlineotp.ui.vault.EntryEditorSurface.Email) "email-caption" else "auto-caption"
                expect(surface.artworkCaption == expected, { "editor/picker wording handoff changed" })
                expect(!surface.toString().contains("private-sentinel"), { "presentation diagnostics included credentials" })
            }
        }
    }

    check("plaintext export notices never turn progress or results into another write") {
        for (kind in com.fairuniversal.offlineotp.ui.vault.PlaintextExportKind.values()) {
            for (phase in com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.entries.filter { it != com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.SELECT }) {
                var writes = 0
                var closes = 0
                val notice = com.fairuniversal.offlineotp.ui.vault.PlaintextExportNotice(
                    kind, phase, { writes++ }, { closes++ }, count = 7, selectedPosition = 3)
                notice.confirm()
                val confirmation = phase == com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.CONFIRM
                expect(writes == (if (confirmation) 1 else 0) && closes == (if (confirmation) 0 else 1),
                    { "export acknowledgement requested a write: $kind/$phase" })
                val words = notice.strings.message(notice)
                expect(words.isNotBlank(), { "export notice lost its disclosure/result" })
                if (confirmation) {
                    expect(words.contains("Anyone with the file can read") && words.contains("not be overwritten"),
                        { "plaintext disclosure lost confidentiality/overwrite warning" })
                }
                if (phase == com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.FAILED)
                    expect(words.contains("partial plaintext file may remain"), { "partial-file warning disappeared" })
                if (phase == com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.EXISTS)
                    expect(words.contains("was not overwritten"), { "overwrite outcome was misreported" })
            }
        }
        val email = com.fairuniversal.offlineotp.ui.vault.PlaintextExportNotice(
            com.fairuniversal.offlineotp.ui.vault.PlaintextExportKind.EMAIL,
            com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.CONFIRM, {}, {}, allAccounts = true)
        expect(email.strings.message(email).contains("ALL email accounts"), { "all-account scope became selected scope" })
        val translated = com.fairuniversal.offlineotp.ui.vault.PlaintextExportNoticeStrings(
            confirmation = { _, count, position, _ -> "translated $count/$position" })
        val notice = com.fairuniversal.offlineotp.ui.vault.PlaintextExportNotice(
            email.kind, email.phase, {}, {}, count = 7, selectedPosition = 3, strings = translated)
        expect(translated.message(notice) == "translated 7/3", { "export notice discarded supplied wording" })
    }

    check("transfer requests preserve backup formats, snapshots, disclosures and selection effects") {
        val key = Any()
        var decoded = ""
        var format = ""
        var replaced = false
        var first = ""
        var second = ""
        var selection = emptySet<Int>()
        var plain = false
        var selectedIndex = -1
        var snapshots = 0
        for (busy in listOf(false, true)) for (count in listOf(null, 0, 7)) {
            val restore = com.fairuniversal.offlineotp.ui.vault.TransferSurface.Restore(
                key, busy, count, false, { decoded = it }, { replaced = it }, {},
                onDecodeSelected = { secret, source -> decoded = secret; format = source })
            expect(restore.inputKey === key && restore.busy == busy && restore.count == count,
                { "restore identity/preview changed" })
            restore.onDecodeSelected!!.invoke("new-secret", "andotp")
            restore.onConfirm(false)
            expect(decoded == "new-secret" && format == "andotp" && !replaced,
                { "restore source format or merge intent changed" })
            val backup = com.fairuniversal.offlineotp.ui.vault.TransferSurface.BackupExport(
                key, busy, null, { a, b -> first = a; second = b }, {},
                onSnapshot = { snapshots++ }, onMigrateAndSnapshot = { decoded = it },
                title = "translated export", description = "translated disclosure")
            backup.onSubmit("one", "two")
            backup.onSnapshot!!.invoke()
            backup.onMigrateAndSnapshot!!.invoke("recovery-secret")
            expect(first == "one" && second == "two" && decoded == "recovery-secret" &&
                backup.title == "translated export" && backup.description == "translated disclosure",
                { "backup lost secret effects or host disclosures" })
            expect(!restore.toString().contains("new-secret") && !backup.toString().contains("recovery-secret"),
                { "transfer diagnostics leaked callback inputs" })
        }
        expect(snapshots == 6, { "snapshot callback handoff changed" })
        val sshBoss = com.fairuniversal.offlineotp.ui.vault.TransferSurface.SshBoss(
            key, listOf("first", "second"), false, null,
            { indices, plaintext, a, b -> selection = indices; plain = plaintext; first = a; second = b }, {})
        sshBoss.onSubmit(setOf(1), true, "", "")
        expect(selection == setOf(1) && plain && first.isEmpty() && second.isEmpty(),
            { "SSHBoss selection/plaintext policy changed" })
        val archive = com.fairuniversal.offlineotp.ui.vault.TransferSurface.Archive(
            listOf("first", "second"), { selectedIndex = it }, {})
        archive.onSelect(1)
        expect(selectedIndex == 1, { "archive selection index changed" })
        var newVaultFormat = ""
        val newVault = com.fairuniversal.offlineotp.ui.vault.TransferSurface.NewVault(
            "backup", false, null, {}, allowChooseBackup = false, onRestore = { _, _, _ -> }, onDismiss = {},
            onRestoreSelected = { _, _, _, source -> newVaultFormat = source }, knownNewPassword = "wizard-secret")
        newVault.onRestoreSelected!!.invoke("backup-secret", "wizard-secret", "wizard-secret", "vault-copy")
        expect(newVaultFormat == "vault-copy" && !newVault.allowChooseBackup &&
            !newVault.toString().contains("wizard-secret"), { "first-run restore handoff/capability/redaction changed" })
        val prefs = com.fairuniversal.offlineotp.ui.vault.TransferSurface.Preferences(key, {}, {})
        expect(!prefs.allowBackupPassword, { "preferences export invented saved-password capability" })
    }

    check("hardware requests retain PIN buffer ownership, cancellation and safe capability defaults") {
        val pin = charArrayOf('1', '2')
        var received: CharArray? = null
        var dismissed = 0
        var cancelled = 0
        val unlock = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.Unlock(
            true, null, { received = it }, { dismissed++ }, onCancel = { cancelled++ })
        unlock.onSubmit(pin)
        expect(received === pin, { "hardware adapter copied/converted PIN buffer ownership" })
        unlock.onCancel()
        expect(cancelled == 1 && dismissed == 0, { "busy cancellation was converted into dismissal" })
        var transportUsb = false
        val transport = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.Transport(
            false, null, false, true, { _, usb -> transportUsb = usb }, {})
        transport.onSubmit("new-pin", true)
        expect(!transport.nfcAvailable && transport.usbAvailable && transportUsb &&
            !transport.toString().contains("new-pin"), { "explicit hardware transport capability/handoff changed" })
        val fallback = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.Unlock(false, null, {}, { dismissed++ })
        fallback.onCancel()
        expect(dismissed == 1, { "fallback cancellation no longer delegates to dismiss" })
        var touch = false
        val copy = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.Copy(
            Unit, listOf("account"), 0, false, true, null, {}, { received = it }, {},
            onSubmitWithTouch = { value, required -> received = value; touch = required })
        expect(copy.initialRequireTouch && copy.requireTouchLabel == null,
            { "hardware copy silently weakened touch default or invented a checkbox capability" })
        copy.onSubmitWithTouch!!.invoke(pin, true)
        expect(received === pin && touch, { "touch consent/PIN effect changed" })
        val oath = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.Oath(
            Unit, listOf("account"), listOf("private-code"), listOf(false), false, null, { value, _ -> received = value }, {})
        expect(oath.onDelete == null && oath.onRename == null && oath.onCopyCode == null,
            { "hardware request invented unsupported effects" })
        expect(!oath.toString().contains("private-code"), { "OATH request diagnostics leaked codes" })
        pin.fill('\u0000')
        expect(received!!.all { it == '\u0000' }, { "PIN buffer was retained in an unerasable copy" })
    }

    check("OATH transport reader shares account consent, native indices, capability and PIN handoff guards") {
        fun account(index: Int = 7, counter: Boolean = false, rename: Boolean = true, delete: Boolean = true) =
            com.fairuniversal.offlineotp.ui.vault.HardwareOathAccountAction(index, "account", counter,
                "calculate", "detail", true, "rename", rename, "delete", delete)
        for (busy in listOf(false, true)) for (counter in listOf(false, true)) for (consent in listOf(false, true)) {
            var commands = 0; var copies = 0; var closed = 0; var received: CharArray? = null
            val controls = com.fairuniversal.offlineotp.ui.vault.HardwareOathTransportControls(
                busy, listOf(com.fairuniversal.offlineotp.ui.vault.HardwareOathReadAction("nfc", "NFC", true)),
                listOf(account(counter = counter)), "consent", "private-code", "copy", true,
                { _, _, _ -> error("calculate used read effect") },
                { index, pin, authorized -> expect(index == 7 && authorized == consent, { "native account index/consent changed" }); commands++; received = pin },
                {}, {}, { copies++ }, { closed++ })
            expect(controls.canCalculate(0, consent) == (!busy && (!counter || consent)), { "HOTP consent/TOTP readiness changed" })
            val invalid = charArrayOf('0'); controls.calculate(-1, invalid, true)
            expect(commands == 0 && invalid.all { it == '\u0000' }, { "invalid account reached effect" })
            controls.copy()
            expect(copies == if (busy) 0 else 1, { "copy busy gate changed" })
            val pin = charArrayOf('1'); controls.calculate(0, pin, consent)
            val admitted = !busy && (!counter || consent)
            expect(commands == if (admitted) 1 else 0, { "OATH calculation bypassed consent/busy" })
            if (admitted) expect(received === pin, { "OATH reader lost PIN ownership" })
            else expect(pin.all { it == '\u0000' }, { "rejected OATH calculation retained PIN" })
            if (admitted) {
                val duplicate = charArrayOf('2'); controls.calculate(0, duplicate, true)
                expect(commands == 1 && duplicate.all { it == '\u0000' }, { "OATH reader repeated command" })
            }
            controls.dismiss(); val after = charArrayOf('3'); controls.calculate(0, after, true)
            expect(closed == 1 && after.all { it == '\u0000' }, { "dismissed reader remained actionable" })
            expect(!controls.toString().contains("private-code"), { "reader diagnostic exposed code" })
            pin.fill('\u0000')
        }
        for (busy in listOf(false, true)) for (supported in listOf(false, true)) for (consent in listOf(false, true)) {
            var reads = 0
            val controls = com.fairuniversal.offlineotp.ui.vault.HardwareOathTransportControls(
                busy, listOf(com.fairuniversal.offlineotp.ui.vault.HardwareOathReadAction("usb", "USB", supported)),
                emptyList(), "consent", null, "copy", false,
                { id, pin, authorized -> expect(id == "usb" && authorized == consent, { "reader transport/consent changed" }); reads++; pin.fill('\u0000') },
                { _, _, _ -> error("read used calculation effect") }, {}, {}, {}, {})
            val unknown = charArrayOf('0'); controls.read("unknown", unknown, consent)
            expect(reads == 0 && unknown.all { it == '\u0000' }, { "unknown OATH transport admitted" })
            controls.read("usb", charArrayOf(), consent)
            expect(reads == if (!busy && supported) 1 else 0, { "transport capability or optional password changed" })
        }
        var renames = 0; var deletes = 0
        fun selection(rename: Boolean, delete: Boolean, duplicate: Boolean = false) = com.fairuniversal.offlineotp.ui.vault.HardwareOathTransportControls(
            false, emptyList(), if (duplicate) listOf(account(), account()) else listOf(account(rename = rename, delete = delete)),
            "consent", null, "copy", true, { _, _, _ -> }, { _, _, _ -> },
            { index -> expect(index == 7, { "rename native index changed" }); renames++ },
            { index -> expect(index == 7, { "delete native index changed" }); deletes++ }, { error("missing code copied") }, {})
        selection(false, false).apply { selectRename(0); selectDelete(0); copy() }
        selection(true, true, true).apply { selectRename(0); selectDelete(0) }
        expect(renames == 0 && deletes == 0, { "unsupported or ambiguous account mutation admitted" })
        selection(true, true).selectRename(0); selection(true, true).selectDelete(0)
        expect(renames == 1 && deletes == 1, { "native mutation selection lost" })
    }

    check("hardware removal projects typed outcomes and never repeats a completed or dismissed deletion") {
        val surfaces = com.fairuniversal.offlineotp.ui.portable.VaultHardwareSurfaces()
        for (phase in com.fairuniversal.offlineotp.ui.portable.PortableHardwareRemovalPhase.values()) for (busy in listOf(false, true)) {
            val summary = com.fairuniversal.offlineotp.ui.portable.PortableHardwareSummary()
            summary.removalPhase = phase; summary.busy = busy
            // Misleading/equal result text cannot change command admission.
            summary.message = "same translated status"
            val page = surfaces.remove(summary)
            val rows = page.sections.flatMap { it.rows }
            val projected = if (busy && phase == com.fairuniversal.offlineotp.ui.portable.PortableHardwareRemovalPhase.CONFIRM)
                com.fairuniversal.offlineotp.ui.portable.PortableHardwareRemovalPhase.REMOVING else phase
            expect(rows.first { it.key == "hardwareRemoveInfo" }.value == projected.name, { "removal inferred phase from prose" })
            expect(rows.first { it.key == "hardwareRemoveConfirm" }.enabled ==
                (!busy && phase == com.fairuniversal.offlineotp.ui.portable.PortableHardwareRemovalPhase.CONFIRM),
                { "result/working removal still offered deletion" })
            var commands = 0; var acknowledgements = 0
            val request = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.Removal(projected, { commands++ }, { acknowledgements++ })
            request.confirm(); request.confirm()
            val input = projected == com.fairuniversal.offlineotp.ui.portable.PortableHardwareRemovalPhase.CONFIRM
            expect(commands == if (input) 1 else 0, { "removal progress/result/duplicate callback deleted again" })
            expect(acknowledgements == if (input) 0 else 1, { "removal result acknowledged more than once" })
            val closed = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.Removal(projected, { commands++ }, { acknowledgements++ })
            closed.dismiss(); val before = commands; val beforeAcks = acknowledgements
            closed.confirm()
            expect(commands == before && acknowledgements == beforeAcks, { "dismissed removal remained actionable" })
        }
    }

    check("OATH typed confirmation requests share busy, capability, bounds, one-shot and erasure policy") {
        for (busy in listOf(false, true)) for (capable in listOf(false, true)) for (validName in listOf(false, true)) {
            var commands = 0; var closed = 0; var received: CharArray? = null
            val request = com.fairuniversal.offlineotp.ui.vault.HardwareAccountConfirmationSurface.Rename(
                Unit, "account", busy, { pin, _, _ -> commands++; received = pin }, { closed++ }, capable = capable)
            val invalid = CharArray(1025) { '1' }; request.confirm(invalid, "issuer", "name")
            expect(commands == 0 && invalid.all { it == '\u0000' }, { "oversized confirmation PIN admitted" })
            val pin = charArrayOf('2'); request.confirm(pin, "issuer", if (validName) "name" else "")
            val admitted = !busy && capable && validName
            expect(commands == if (admitted) 1 else 0, { "rename readiness changed" })
            if (admitted) {
                expect(received === pin, { "rename confirmation changed PIN ownership" })
                val repeated = charArrayOf('3'); request.confirm(repeated, "issuer", "name")
                expect(commands == 1 && repeated.all { it == '\u0000' }, { "rename repeated device command" })
            } else expect(pin.all { it == '\u0000' }, { "refused rename PIN retained" })
            request.dismiss()
            val after = charArrayOf('4'); request.confirm(after, "issuer", "name")
            expect(closed == 1 && after.all { it == '\u0000' }, { "rename close blocked or dismissed request submitted" })
            pin.fill('\u0000')
        }
        for (busy in listOf(false, true)) {
            var commands = 0; var closes = 0
            val request = com.fairuniversal.offlineotp.ui.vault.HardwareAccountConfirmationSurface.Delete(
                Unit, "account", busy, { pin -> commands++; pin.fill('\u0000') }, { closes++ })
            val invalid = CharArray(1025) { '1' }; request.confirm(invalid)
            expect(commands == 0 && invalid.all { it == '\u0000' }, { "oversized deletion PIN admitted" })
            request.confirm(charArrayOf())
            expect(commands == if (busy) 0 else 1, { "delete busy admission or optional password changed" })
            val repeated = charArrayOf('1'); request.confirm(repeated)
            expect(commands == if (busy) 0 else 1, { "deletion repeated device command" })
            expect(repeated.all { it == '\u0000' }, { "rejected delete PIN retained" })
            request.dismiss(); val after = charArrayOf('2'); request.confirm(after)
            expect(closes == 1 && after.all { it == '\u0000' }, { "dismissed delete remained actionable" })
        }
        val summary = com.fairuniversal.offlineotp.ui.portable.PortableHardwareSummary()
        summary.accounts = listOf(com.fairuniversal.offlineotp.ui.portable.PortableHardwareAccount("same-label", false, false),
            com.fairuniversal.offlineotp.ui.portable.PortableHardwareAccount("same-label", false, true))
        val surfaces = com.fairuniversal.offlineotp.ui.portable.VaultHardwareSurfaces()
        for (index in 0..1) {
            summary.renameIndex = index; summary.deleteIndex = index
            val rows = surfaces.oath(summary).sections.flatMap { it.rows }
            val rename = rows.first { it.key == "hardwareRenameWarning" }
            val delete = rows.first { it.key == "hardwareDeleteWarning" }
            expect(rename.value == index.toString() && delete.value == index.toString(), { "equal-label account confirmation lost selected identity" })
            expect(rename.enabled == (index == 1), { "selected rename capability lost" })
        }
    }

    check("shared seed-copy transports preserve explicit consent, touch, candidate identity and PIN ownership") {
        for (busy in listOf(false, true)) for (supported in listOf(false, true)) for (consent in listOf(false, true))
            for (touch in listOf(false, true)) for (selected in listOf(-1, 0, 1)) {
                var commands = 0; var selections = 0; var closed = 0
                var received: CharArray? = null
                val request = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.SeedCopyTransports(
                    Unit, listOf("account"), selected, busy, null, "notice", "touch", "consent", true,
                    listOf(com.fairuniversal.offlineotp.ui.vault.HardwareCopyTransport("nfc", "NFC", supported)),
                    { selections++ }, { id, pin, required, authorized ->
                        expect(id == "nfc" && required == touch && authorized, { "seed transport/consent/touch handoff changed" })
                        commands++; received = pin
                    }, { closed++ }, com.fairuniversal.offlineotp.ui.vault.HardwareCopyStrings())
                request.select(-1); request.select(1); request.select(0)
                expect(selections == if (!busy && selected < 0) 1 else 0, { "candidate selection bypassed readiness" })
                val invalid = charArrayOf('0'); request.submit("unknown", invalid, touch, consent)
                expect(invalid.all { it == '\u0000' } && commands == 0, { "unknown seed transport reached effect" })
                val pin = charArrayOf('1'); request.submit("nfc", pin, touch, consent)
                val admitted = !busy && supported && consent && selected == 0
                expect(commands == if (admitted) 1 else 0, { "seed write bypassed selection/consent/capability/busy" })
                if (admitted) {
                    expect(received === pin, { "seed-copy PIN ownership was converted" })
                    val repeated = charArrayOf('2'); request.submit("nfc", repeated, touch, true)
                    expect(commands == 1 && repeated.all { it == '\u0000' }, { "seed-copy repeated a device write" })
                } else expect(pin.all { it == '\u0000' }, { "refused seed-copy PIN retained" })
                request.dismiss()
                val after = charArrayOf('3'); request.submit("nfc", after, touch, true)
                expect(closed == 1 && after.all { it == '\u0000' }, { "seed-copy cancellation blocked or request remained active" })
                pin.fill('\u0000')
            }
    }

    check("transport enrollment shares the native form contract and guards capability, PIN ownership and cancellation") {
        for (busy in listOf(false, true)) for (enabled in listOf(false, true)) for (id in listOf("nfc", "usb", "unknown")) {
            var commands = 0; var closed = 0; var received: CharArray? = null
            val actions = mutableListOf(com.fairuniversal.offlineotp.ui.unlock.HardwareEnrollmentAction("nfc", "NFC", enabled),
                com.fairuniversal.offlineotp.ui.unlock.HardwareEnrollmentAction("usb", "USB", false))
            val request = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.EnrollmentTransports(
                Unit, busy, "title", "warning", "recovery", "PIN", "waiting", "cancel", null, actions,
                { _, pin -> commands++; received = pin }, { closed++ })
            actions.clear()
            val pin = charArrayOf('1', '2'); request.submit(id, pin)
            val admitted = !busy && enabled && id == "nfc"
            expect(commands == if (admitted) 1 else 0, { "transport enrollment capability/busy/identity gate changed" })
            if (admitted) {
                expect(received === pin, { "transport enrollment lost original PIN ownership" })
                val duplicate = charArrayOf('3'); request.submit(id, duplicate)
                expect(commands == 1 && duplicate.all { it == '\u0000' }, { "enrollment transport request repeated command" })
            } else expect(pin.all { it == '\u0000' }, { "rejected transport enrollment PIN retained" })
            request.dismiss()
            val afterClose = charArrayOf('4'); request.submit("nfc", afterClose)
            expect(closed == 1 && afterClose.all { it == '\u0000' }, { "enrollment cancellation blocked or request remained actionable" })
            pin.fill('\u0000')
        }
        var commands = 0
        val request = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.EnrollmentTransports(
            Unit, false, "title", "warning", "recovery", "PIN", "waiting", "cancel", null,
            listOf(com.fairuniversal.offlineotp.ui.unlock.HardwareEnrollmentAction("nfc", "NFC", true)),
            { _, pin -> commands++; pin.fill('\u0000') }, {})
        val oversized = CharArray(1025) { '1' }; request.submit("nfc", oversized)
        expect(commands == 0 && oversized.all { it == '\u0000' }, { "oversized PIN reached transport effect" })
        request.submit("nfc", charArrayOf())
        expect(commands == 1, { "empty PIN for built-in UV rejected or invalid input consumed retry" })
        val summary = com.fairuniversal.offlineotp.ui.portable.PortableHardwareSummary()
        summary.busy = true
        expect(com.fairuniversal.offlineotp.ui.portable.VaultHardwareSurfaces().enroll(summary).busy,
            { "portable enrollment lost typed busy projection" })
    }

    check("shared action chooser snapshots labels and admits only live idle enabled indices") {
        for (busy in listOf(false, true)) for (restricted in listOf(false, true)) {
            val labels = mutableListOf("first", "second")
            val enabled = mutableSetOf(1)
            val selected = mutableListOf<Int>(); var dismissals = 0
            val chooser = com.fairuniversal.offlineotp.ui.vault.ActionChooserSurface(
                labels, { selected.add(it) }, { dismissals++ }, busy = busy,
                enabledIndices = if (restricted) enabled else null)
            labels.clear(); enabled.clear()
            expect(chooser.fields == listOf("first", "second"), { "chooser aliased mutable labels" })
            if (restricted) expect(chooser.enabledIndices == setOf(1), { "chooser aliased mutable capability indices" })
            for (index in -1..2) {
                expect(chooser.canSelect(index) == (!busy && index in 0..1 && (!restricted || index == 1)),
                    { "chooser readiness changed" })
                chooser.select(index)
            }
            expect(selected == if (busy) emptyList<Int>() else if (restricted) listOf(1) else listOf(0, 1),
                { "chooser admitted busy/disabled/out-of-range action" })
            chooser.dismiss(); chooser.select(1)
            expect(dismissals == 1 && !chooser.canSelect(1), { "dismissed chooser remained actionable" })
        }
        val fields = com.fairuniversal.offlineotp.ui.vault.CopyFieldKind.values()
        val words = com.fairuniversal.offlineotp.ui.vault.CopyFieldStrings()
        expect(fields.all { words.label(it).isNotBlank() }, { "copy field missing shared label" })
        expect(words.label(com.fairuniversal.offlineotp.ui.vault.CopyFieldKind.ENTRY_PASSWORD) ==
            words.label(com.fairuniversal.offlineotp.ui.vault.CopyFieldKind.PASSWORD), { "identical password fields diverged" })
        val translated = com.fairuniversal.offlineotp.ui.vault.CopyFieldStrings(tokenOrNote = "translated-token", privateKey = "translated-key")
        expect(translated.label(com.fairuniversal.offlineotp.ui.vault.CopyFieldKind.TOKEN_OR_NOTE) == "translated-token" &&
            translated.label(com.fairuniversal.offlineotp.ui.vault.CopyFieldKind.SSH_PRIVATE_KEY) == "translated-key", { "copy-field translation ignored" })
    }

    check("common workspace navigation projects lazily and rejects stale back callbacks") {
        val navigation = com.fairuniversal.offlineotp.ui.vault.VaultPageNavigation()
        val words = com.fairuniversal.offlineotp.ui.portable.VaultSettingsStrings(title = "translated settings")
        var reads = 0; var effects = 0
        val project: (com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPage, () -> Unit) -> com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPresentation? = { selected, back ->
            reads++
            com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPresentation(selected.body, emptyList(),
                { effects++ }, back, words, busy = true, locale = "translated locale")
        }
        expect(navigation.active && navigation.page == null && navigation.request(project) == null && reads == 0,
            { "vault root eagerly built secondary page rows" })
        for (page in com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPage.values()) {
            val beforeEffects = effects
            navigation.open(page)
            val request = navigation.request(project)!!
            expect(request.body === page.body && request.words === words && request.busy && request.locale == "translated locale" && effects == beforeEffects,
                { "workspace changed selected page payload or issued effects on projection" })
            expect(page.sections === page.body.sections && request.toString() == "VaultSecondaryPresentation(redacted)",
                { "page catalogue or redacted presentation diagnostics changed" })
            // A second explicit opening of even the same page is a different navigation lifetime.
            navigation.open(page)
            request.onSelectTool("stale")
            expect(effects == beforeEffects, { "stale row invoked a later visit" })
            request.onBack()
            expect(navigation.page === page, { "stale back closed a later visit to the same page" })
            val current = navigation.request(project)!!
            val other = com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPage.values().first { it != page }
            navigation.open(other)
            current.onBack()
            expect(navigation.page === other, { "old page back closed a different page" })
            expect(navigation.request { _, _ -> null } == null && navigation.page === other,
                { "unavailable page projection invented a root fallback" })
            val live = navigation.request(project)!!
            live.onSelectTool("test")
            expect(effects > 0, { "workspace dropped native tool callback" })
            navigation.openAbout()
            val backFromAbout = navigation.aboutBack()
            live.onBack()
            expect(navigation.aboutOpen && navigation.request(project) == null, { "About exposed its parent" })
            backFromAbout()
            navigation.openAbout()
            backFromAbout()
            expect(navigation.aboutOpen, { "stale back closed a later About visit" })
            navigation.aboutBack()()
            expect(navigation.page === other, { "About lost its parent" })
            navigation.request(project)!!.onBack()
            live.onBack()
            live.onSelectTool("closed")
            expect(effects == beforeEffects + 1, { "row survived navigation back" })
            val before = reads
            expect(navigation.page == null && navigation.request(project) == null && before == reads,
                { "back did not return to the vault without projecting page values" })
        }
        navigation.open(com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPage.SETTINGS)
        val stale = navigation.request(project)!!
        navigation.close()
        stale.onBack()
        navigation.open(com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPage.BACKUPS)
        expect(!navigation.active && navigation.page == null && navigation.request(project) == null && navigation.toString() == "VaultPageNavigation(redacted)",
            { "closed workspace resurrected a page or exposed route diagnostics" })
        val reentrant = com.fairuniversal.offlineotp.ui.vault.VaultPageNavigation()
        reentrant.open(com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPage.SETTINGS)
        expect(reentrant.request { page, back ->
            reentrant.open(com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPage.BACKUPS)
            com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPresentation(page.body, emptyList(), {}, back, words)
        } == null, { "projection that replaced its own route returned a stale page" })
        val back: () -> Unit = { effects++ }
        // The page a route carries and the projection that fills it are two statements now: the body
        // says the rows; the host's snapshot states the facts those rows read. This asserts the
        // frame carries the projection's identity through untouched, that every inventory row is
        // drawn, and that a row the snapshot cannot back is present but not enabled.
        val snapshot = com.fairuniversal.offlineotp.ui.portable.SettingsOverviewSnapshot(
            authenticationRequired = true, passwordEncryption = true, passwordAuthentication = false,
            specialFeaturesEnabled = false,
            autoLockLabel = "2 min", revealTimeoutSeconds = 30, cardLayout = "SINGLE",
            searchFieldsLabel = "label")
        val groups = com.fairuniversal.offlineotp.ui.portable.SettingsOverviewProjection.groups(snapshot, "fr") { it.name }
        val dispatched = arrayListOf<String>()
        val jvm = com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPresentation(
            body = com.fairuniversal.offlineotp.ui.portable.VaultPageBody.SETTINGS, groups = groups,
            onSelectTool = { key -> dispatched.add(key) },
            onBack = back, words = words, locale = "fr")
        val drawn = jvm.groups.flatMap { it.items }.map { it.key }
        expect(jvm.onBack === back && jvm.words === words && jvm.locale == "fr" &&
            jvm.body === com.fairuniversal.offlineotp.ui.portable.VaultPageBody.SETTINGS &&
            drawn == com.fairuniversal.offlineotp.ui.portable.VaultPageBody.SETTINGS.rows().map { it.key },
            { "JVM route projection changed rows or native callback identity" })
        jvm.onSelectTool("passwordChange")
        expect(dispatched == listOf("passwordChange") && effects > 0,
            { "the frame dropped a row's key" })
        val rows = jvm.groups.flatMap { it.items }.associateBy { it.key }
        expect(!rows.getValue("resetKeyStore").enabled && !rows.getValue("biometricUnlock").enabled,
            { "a row the snapshot cannot back came up reachable" })
        expect(rows.getValue("autoLock").enabled,
            { "a row the snapshot backs did not come up reachable" })
    }

    check("portable settings overview answers the portable vault's fixed facts once") {
        // The desktop used to write this snapshot itself, with four literal `true`s and its own mode `if`.
        // The facts it cannot vary are now stated once, where a portable vault is defined.
        val manual = com.fairuniversal.offlineotp.ui.portable.PortableVaultOverview.snapshot(
            appearance = "dark", specialFeaturesEnabled = true, autoLockLabel = "2 min",
            revealTimeoutSeconds = 30, cardLayout = "SINGLE", searchFieldsLabel = "label")
        expect(manual.authenticationRequired && manual.passwordEncryption && manual.passwordAuthentication &&
            !manual.biometricEnabled && manual.appearanceValue == "dark" &&
            manual.cardLayout == "SINGLE" && manual.revealTimeoutSeconds == 30,
            { "the portable settings snapshot changed a fixed fact" })
        fun rows(state: com.fairuniversal.offlineotp.ui.portable.SettingsOverviewSnapshot) =
            com.fairuniversal.offlineotp.ui.portable.SettingsOverviewProjection.groups(state, "en") { it.name }
                .flatMap { it.items }.associateBy { it.key }
        val chosen = rows(manual)
        expect(chosen.getValue("appearance").value == "dark",
            { "the appearance row stopped reporting the stored appearance" })
        expect(chosen.getValue("resetKeyStore").enabled,
            { "the reset row closed while special features are on" })
        val plain = rows(com.fairuniversal.offlineotp.ui.portable.PortableVaultOverview.snapshot(
            appearance = "system", specialFeaturesEnabled = false, autoLockLabel = "never",
            revealTimeoutSeconds = 0, cardLayout = "SINGLE", searchFieldsLabel = ""))
        expect(!plain.getValue("resetKeyStore").enabled,
            { "the reset row opened while special features are off" })
    }

    check("portable surface stack owns page dialog transitions, refreshes and origin-bound refusals") {
        fun surface(key: String, message: String = "") = com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState(
            key, "translated-$key", emptyList(), message = message)
        val pageSlot = com.fairuniversal.offlineotp.ui.vault.PortableSurfaceSlot.PAGE
        val dialogSlot = com.fairuniversal.offlineotp.ui.vault.PortableSurfaceSlot.DIALOG
        // Every page kind must behave the same with every non-page dialog family.
        for (pageKey in listOf("settings", "backups")) for (dialogKey in listOf("about", "autoLock", "hardware", "unknown")) {
            val stack = com.fairuniversal.offlineotp.ui.vault.PortableSurfaceStack()
            expect(stack.page == null && stack.dialog == null && stack.ticket(pageSlot) == null && stack.ticket(dialogSlot) == null,
                { "empty stack invented a frame or ticket" })
            stack.update(null)
            val page = surface(pageKey)
            stack.update(page)
            val pageTicket = stack.ticket(pageSlot)!!
            expect(stack.page === page && stack.dialog == null && stack.current(pageTicket), { "page was copied or routed as a dialog" })
            stack.reportFailure(pageTicket, "page refusal")
            stack.update(surface(pageKey))
            expect(stack.page?.message == "page refusal" && stack.current(pageTicket), { "same-key refresh cleared page refusal or identity" })
            stack.update(surface(pageKey, "new page message"))
            expect(stack.page?.message == "new page message", { "incoming page message was replaced with old feedback" })
            val dialog = surface(dialogKey)
            stack.update(dialog)
            val dialogTicket = stack.ticket(dialogSlot)!!
            expect(stack.dialog === dialog && stack.page?.key == pageKey && stack.current(pageTicket), { "dialog replaced its underlying page" })
            stack.reportFailure(dialogTicket, "dialog refusal")
            stack.update(surface(dialogKey))
            expect(stack.dialog?.message == "dialog refusal" && stack.page?.message == "new page message" && stack.current(dialogTicket),
                { "dialog refresh crossed page feedback or revoked the live dialog" })
            stack.update(surface(dialogKey, "new dialog message"))
            expect(stack.dialog?.message == "new dialog message", { "dialog explicit message lost" })
            stack.update(null)
            expect(stack.dialog == null && stack.page?.key == pageKey && !stack.current(dialogTicket) && stack.current(pageTicket),
                { "top-slot dismiss closed or revoked the underlying page" })
            stack.update(surface(dialogKey))
            expect(!stack.current(dialogTicket), { "same-key reopened dialog accepted a closed ticket" })
            stack.reportFailure(dialogTicket, "stale dialog refusal")
            expect(stack.dialog?.message == "", { "old refusal reached a reopened dialog" })
            stack.update(surface(if (pageKey == "settings") "backups" else "settings"))
            expect(stack.dialog == null && !stack.current(pageTicket), { "new page failed to clear dialog or revoke old page" })
            stack.reportFailure(pageTicket, "stale page refusal")
            expect(stack.page?.message == "", { "old page effect delivered feedback to its replacement" })
            val replacement = stack.ticket(pageSlot)!!
            stack.update(null)
            expect(stack.page == null && !stack.current(replacement), { "page back did not empty the stack" })
            stack.update(page)
            val beforeClear = stack.ticket(pageSlot)!!
            stack.clear(); stack.update(page)
            expect(!stack.current(beforeClear) && !stack.current(replacement), { "frame clear revived an old callback" })
            val other = com.fairuniversal.offlineotp.ui.vault.PortableSurfaceStack()
            other.update(page)
            other.reportFailure(stack.ticket(pageSlot), "foreign stack refusal")
            expect(other.page === page, { "one presentation could change another stack with a foreign ticket" })
            expect(stack.toString() == "PortableSurfaceStack(redacted)" && beforeClear.toString() == "PortableSurfaceTicket(redacted)",
                { "stack diagnostics leaked rows, messages or keys" })
        }
        val stack = com.fairuniversal.offlineotp.ui.vault.PortableSurfaceStack()
        stack.update(surface("about"))
        val firstDialog = stack.ticket(dialogSlot)!!
        stack.update(surface("autoLock"))
        stack.reportFailure(firstDialog, "late refusal")
        stack.reportFailure(null, "missing origin")
        expect(!stack.current(firstDialog) && stack.dialog?.key == "autoLock" && stack.dialog?.message == "" && stack.page == null,
            { "standalone dialog replacement accepted another dialog's feedback" })
        stack.clear()
        expect(stack.dialog == null && stack.page == null, { "clear left a dialog intercepting the vault" })
    }

    check("common secondary page heading policy uses page identity and translated wording") {
        val words = com.fairuniversal.offlineotp.ui.portable.VaultSettingsStrings(
            title = "translated settings", description = "settings description",
            backupsTitle = "translated backups", backupsDescription = "backups description")
        for (body in com.fairuniversal.offlineotp.ui.portable.VaultPageBody.values()) {
            val settings = body.page == com.fairuniversal.offlineotp.ui.portable.SurfacePage.SETTINGS
            expect(com.fairuniversal.offlineotp.ui.vault.vaultSecondaryTitle(body, words) == if (settings) words.title else words.backupsTitle,
                { "common heading policy changed across page hosts" })
            expect(com.fairuniversal.offlineotp.ui.vault.vaultSecondaryDescription(body, words) == if (settings) words.description else words.backupsDescription,
                { "common page description used a host-specific title comparison" })
        }
    }

    check("portable page and dialog requests preserve independent payloads and guarded effects") {
        val pageState = com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState(
            "settings", "translated page", emptyList(), message = "page refusal", busy = true)
        val dialogState = com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState(
            "about", "translated dialog", emptyList(), message = "dialog refusal")
        val events = mutableListOf<String>()
        var active = true
        val pageAction: (String) -> Unit = { if (active) events.add("page:$it") }
        val dialogAction: (String) -> String? = { if (active) { events.add("dialog:$it"); "refused" } else "closed" }
        val dismiss: () -> Unit = { if (active) events.add("dismiss") }
        val actions = object : com.fairuniversal.offlineotp.ui.vault.PortableSurfaceActions {
            override fun change(key: String, value: String) { if (active) events.add("change:$key:$value") }
            override fun action(key: String): String? = dialogAction(key)
        }
        val words = com.fairuniversal.offlineotp.ui.vault.PortableSurfaceRendererStrings.Ios
        val libraries = com.fairuniversal.offlineotp.ui.vault.AboutLibraries.ios
        val page = com.fairuniversal.offlineotp.ui.vault.PortablePageRequest(pageState, pageAction)
        val dialog = com.fairuniversal.offlineotp.ui.vault.PortableDialogRequest(
            dialogState, "native platform", libraries, words, "about:17", null, actions, dialogAction, dismiss)
        expect(events.isEmpty() && page.state === pageState && page.onAction === pageAction &&
            dialog.state === dialogState && dialog.platformName == "native platform" &&
            dialog.libraries === libraries && dialog.strings === words && dialog.dialogKey == "about:17" &&
            dialog.artwork == null && dialog.surfaceActions === actions && dialog.onAction === dialogAction && dialog.onDismiss === dismiss,
            { "layer request changed metadata, callback identity or issued a native effect" })
        expect(page.toString() == "PortablePageRequest(redacted)" && dialog.toString() == "PortableDialogRequest(redacted)",
            { "layer diagnostics exposed the page/dialog payload" })
        page.onAction("dismiss"); dialog.surfaceActions.change("draft", "changed")
        expect(dialog.onAction("confirm") == "refused", { "dialog refusal was lost" })
        dialog.onDismiss()
        expect(events == listOf("page:dismiss", "change:draft:changed", "dialog:confirm", "dismiss"),
            { "page and dialog callback routing mixed slots" })
        active = false
        page.onAction("dismiss"); dialog.surfaceActions.change("draft", "stale"); dialog.onDismiss()
        expect(dialog.onAction("confirm") == "closed" && events.size == 4,
            { "request projection bypassed the native lifetime guard" })
    }

    check("common startup selects only the requested typed surface without credentials or native effects") {
        var effects = 0; var setupReads = 0; var unlockReads = 0
        val state = com.fairuniversal.offlineotp.ui.unlock.SetupWizardState()
        state.changePassword("private-startup-sentinel"); state.changeConfirmation("private-startup-sentinel")
        val setupWords = com.fairuniversal.offlineotp.ui.unlock.SharedSetupWizardStrings(welcomeTitle = "translated welcome")
        val setup = com.fairuniversal.offlineotp.ui.unlock.StartupSurface.Setup(state, setupWords,
            onCreate = { _, _ -> effects++ }, onRestore = { effects++ }, onFinish = { effects++ })
        val words = com.fairuniversal.offlineotp.ui.unlock.UnlockStrings(title = "translated title", passwordLabel = "translated password")
        val unlock = com.fairuniversal.offlineotp.ui.unlock.StartupSurface.Unlock(
            words, { effects++ }, error = "translated error", busy = true, hint = "translated hint",
            onHardwareUnlock = { effects++ }, quickUnlockLabel = "translated quick",
            onSecurityKeyUnlock = { effects++ }, title = "translated title", message = "translated message",
            credentialInput = { effects++ }, hostCanSubmit = false, onBiometric = { effects++ }, biometricLabel = "translated biometric")
        for (creating in listOf(false, true)) {
            val beforeSetup = setupReads; val beforeUnlock = unlockReads
            val request = com.fairuniversal.offlineotp.ui.unlock.StartupPresentation(creating,
                setup = { setupReads++; setup }, unlock = { unlockReads++; unlock })
            expect(effects == 0 && setupReads == beforeSetup && unlockReads == beforeUnlock, { "startup constructor evaluated an unrelated projection" })
            val selected = request.request()
            expect(selected === if (creating) setup else unlock, { "startup selected or copied the wrong form" })
            expect(setupReads == beforeSetup + (if (creating) 1 else 0) && unlockReads == beforeUnlock + (if (creating) 0 else 1),
                { "startup loaded both credential projections" })
            expect(effects == 0 && request.toString() == "StartupPresentation(redacted)" && selected.toString() == "StartupSurface(redacted)",
                { "startup selection issued an effect or exposed diagnostics" })
            expect(com.fairuniversal.offlineotp.ui.unlock.StartupPresentation(creating, { null }, { null }).request() == null,
                { "unavailable startup projection invented an alternate credential form" })
        }
        expect(setup.state === state && setup.strings === setupWords && unlock.strings === words &&
            unlock.busy && unlock.error == "translated error" && unlock.hint == "translated hint" &&
            unlock.credentialInput != null && !unlock.hostCanSubmit && unlock.biometricLabel == "translated biometric",
            { "startup lost wizard state, native credential policy or translated context" })
        state.close()
        val jvmWords = com.fairuniversal.offlineotp.ui.vault.VaultStrings(
            appTitle = "native title", passwordLabel = "native password", unlockAction = "native unlock", unlocking = "native busy")
        val projected = com.fairuniversal.offlineotp.ui.unlock.unlockPresentation(jvmWords, { effects++ },
            error = "native error", busy = true, hint = "native hint", onHardwareUnlock = { effects++ })
        // The heading and its line are the shared value's, not the vault value's app title: the desktop used
        // to print "OfflineOTP" where the phone printed "Authenticate", and printed no line at all.
        expect(projected.strings == com.fairuniversal.offlineotp.ui.unlock.UnlockStrings(
                passwordLabel = "native password", unlockAction = "native unlock", unlocking = "native busy") &&
            projected.strings.title == "Authenticate" && projected.title == "Authenticate" &&
            projected.message == "Authenticate to start OfflineOTP." &&
            projected.error == "native error" && projected.busy && projected.hint == "native hint" && effects == 0,
            { "JVM startup value/effect conversion changed" })
    }

    check("common URI camera navigation revokes old epochs and capture validates device and native authority") {
        val navigation = com.fairuniversal.offlineotp.ui.vault.UriImportNavigation()
        expect(!navigation.showingCamera && navigation.epoch == 0L, { "URI flow started in a camera prompt" })
        expect(!navigation.openCamera(0, false) && navigation.epoch == 0L, { "unavailable camera changed forms" })
        expect(navigation.openCamera(0, true) && navigation.showingCamera && navigation.epoch == 1L, { "camera prompt not selected" })
        var effects = 0
        expect(!navigation.openCamera(0, true) && !navigation.capture(0, true) { effects++ }, { "old URI/camera epoch retained authority" })
        expect(!navigation.capture(1, false) { effects++ } && navigation.showingCamera && effects == 0, { "invalid device dismissed camera or captured" })
        expect(navigation.cancelCamera(1) && !navigation.showingCamera && navigation.epoch == 2L, { "camera cancellation did not return to URI form" })
        expect(!navigation.capture(1, true) { effects++ } && !navigation.cancelCamera(1), { "cancelled camera retained callbacks" })
        expect(navigation.openCamera(2, true), { "camera could not be retried" })
        expect(navigation.capture(3, true) {
            expect(!navigation.showingCamera && navigation.epoch == 4L, { "capture effect ran before its UI epoch was revoked" })
            effects++
        }, { "valid capture not accepted" })
        expect(effects == 1 && !navigation.capture(3, true) { effects++ }, { "duplicate capture effect admitted" })
        navigation.close(); val closedEpoch = navigation.epoch; navigation.close()
        expect(navigation.epoch == closedEpoch && !navigation.openCamera(closedEpoch, true) &&
            !navigation.capture(closedEpoch, true) { effects++ }, { "disposed URI flow retained effects" })
        var active = true; val devices = mutableListOf<String>()
        val request = com.fairuniversal.offlineotp.ui.vault.CameraCaptureRequest("private-device", { active }, { devices.add(it) })
        val valid = listOf("/dev/video0", "0", "DirectShow camera name", "x".repeat(256))
        val invalid = listOf("", "  ", "line\nfeed", "tab\tdevice", "control\u0000", "x".repeat(257))
        for (device in valid) { expect(com.fairuniversal.offlineotp.ui.vault.CameraCapturePolicy.validDevice(device), { "valid camera device rejected" }); request.capture(device) }
        for (device in invalid) { expect(!com.fairuniversal.offlineotp.ui.vault.CameraCapturePolicy.validDevice(device), { "invalid camera device admitted" }); request.capture(device) }
        expect(devices == valid, { "camera capture bypassed shared validation" })
        active = false; request.capture("0")
        expect(devices == valid && !request.available() && request.toString() == "CameraCaptureRequest(redacted)", { "inactive capture leaked authority or diagnostics" })
    }

    check("URI camera handoff preserves every native review field and replaces only the scan action") {
        var oldScans = 0; var newScans = 0; var submits = 0; var dismissals = 0; var images = 0
        var oldScanPolicy: Boolean? = null; var newScanPolicy: Boolean? = null
        val strings = com.fairuniversal.offlineotp.ui.vault.UriImportStrings()
        val surface = com.fairuniversal.offlineotp.ui.vault.ImportSurface.Uri(
            inputKey = Any(), message = "translated-message", collecting = true,
            onSubmit = { _, _ -> submits++ }, allowAdditionalInitially = true, onDismiss = { dismissals++ },
            imageBusy = true, imageReady = true, imageFailed = true,
            onChooseImage = { images++ }, onDiscardImage = { images++ }, onImportImage = { images++ },
            onScanCamera = { oldScanPolicy = it; oldScans++ }, cameraInput = true, strings = strings)
        val projected = surface.withCameraAction { newScanPolicy = it; newScans++ }
        expect(projected.inputKey === surface.inputKey && projected.message == surface.message &&
            projected.collecting && projected.allowAdditionalInitially && projected.imageBusy &&
            projected.imageReady && projected.imageFailed && projected.cameraInput && projected.strings === strings,
            { "URI handoff lost review status, identity, policy or words" })
        expect(projected.onSubmit === surface.onSubmit && projected.onDismiss === surface.onDismiss &&
            projected.onChooseImage === surface.onChooseImage && projected.onDiscardImage === surface.onDiscardImage &&
            projected.onImportImage === surface.onImportImage, { "URI handoff rewrote an effect callback" })
        projected.onScanCamera?.invoke(true)
        expect(newScans == 1 && newScanPolicy == true && oldScans == 0 && submits == 0 && dismissals == 0 && images == 0,
            { "URI handoff issued an unrelated effect or lost its policy" })
        surface.onScanCamera?.invoke(false)
        expect(oldScans == 1 && oldScanPolicy == false, { "native scanner capability callback mutated" })
    }

    check("credential export selection snapshots and rejects invalid busy or dismissed submissions") {
        for (busy in listOf(false, true)) {
            val labels = mutableListOf("translated first", "translated second")
            val initial = mutableSetOf(-1, 0, 9); val submitted = mutableListOf<Set<Int>>(); var dismissed = 0
            val request = com.fairuniversal.offlineotp.ui.vault.CredentialExportSelection(
                Unit, "translated title", "translated message", labels, "translated export", "translated cancel",
                { submitted.add(it) }, { dismissed++ }, initial, busy, "translated error")
            labels.clear(); initial.clear()
            expect(request.items.size == 2 && request.initialSelected == setOf(0), { "export selection retained mutable native collections" })
            for (selection in listOf(emptySet(), setOf(-1), setOf(2), setOf(0, 9))) request.confirm(selection)
            val selection = mutableSetOf(0, 1); request.confirm(selection); selection.clear()
            expect(submitted == if (busy) emptyList<Set<Int>>() else listOf(setOf(0, 1)), { "invalid/busy export admitted or selection snapshot lost" })
            request.confirm(setOf(1))
            expect(submitted.size == if (busy) 0 else 2, { "export selection lost retry semantics" })
            request.dismiss(); request.dismiss(); request.confirm(setOf(0))
            expect(dismissed == 1 && submitted.size == if (busy) 0 else 2, { "dismissed export retained effects" })
            expect(request.title == "translated title" && request.error == "translated error" && request.toString() == "CredentialExportSelection(redacted)",
                { "export localization or safe diagnostics changed" })
        }
        var reentrantEffects = 0
        lateinit var reentrant: com.fairuniversal.offlineotp.ui.vault.CredentialExportSelection
        reentrant = com.fairuniversal.offlineotp.ui.vault.CredentialExportSelection.emailExport(
            "fairEmailExportSelect", Unit, listOf("first"), true,
            onConfirm = { reentrantEffects++; reentrant.confirm(setOf(0)) }, onDismiss = {})
        reentrant.confirm(setOf(0))
        expect(reentrantEffects == 1, { "credential selection reentered its native picker/effect callback" })
        expect(reentrant.initialSelected == setOf(0), { "common credential default selection was lost" })
        var projections = 0
        fun selection(): com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentation.Selection {
            projections++
            return com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentation.Selection.Credentials(
                com.fairuniversal.offlineotp.ui.vault.CredentialExportSelection(Unit, "title", "message", listOf("first"), "export", "cancel", {}, {}))
        }
        val selecting = com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentation(
            com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.SELECT,
            com.fairuniversal.offlineotp.ui.vault.PlaintextExportKind.THUNDERBIRD, {}, {}, selection = ::selection)
        expect(projections == 0 && selecting.selectedForm() != null && projections == 1, { "export candidate projection was eager or lost" })
        for (phase in com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.entries.filter { it != com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.SELECT }) {
            val request = com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentation(
                phase,
                com.fairuniversal.offlineotp.ui.vault.PlaintextExportKind.THUNDERBIRD, {}, {}, selection = ::selection)
            expect(request.notice?.phase == phase && request.selectedForm() == null && projections == 1,
                { "export consent/progress/result reopened selection or rewrote native effects" })
            expect(request.toString() == "PlaintextExportPresentation(redacted)", { "export phase diagnostics exposed native values" })
        }
    }

    check("all plaintext export families share lazy phase selection without rewriting requests or issuing effects") {
        var effects = 0; var projections = 0
        val archive = com.fairuniversal.offlineotp.ui.vault.TransferSurface.Archive(listOf("translated archive"), { effects++ }, { effects++ })
        val password = com.fairuniversal.offlineotp.ui.vault.TransferSurface.Password(listOf("translated group"), 2, 3, { effects++ }, { effects++ })
        val credentials = com.fairuniversal.offlineotp.ui.vault.CredentialExportSelection(Unit, "title", "message", listOf("translated account"), "export", "cancel", { effects++ }, { effects++ })
        val selections = listOf(
            com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentation.Selection.Archive(archive),
            com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentation.Selection.Password(password),
            com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentation.Selection.Credentials(credentials))
        for (selection in selections) {
            val presentation = com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentation(
                com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.SELECT,
                com.fairuniversal.offlineotp.ui.vault.PlaintextExportKind.ARCHIVE, {}, {}) { projections++; selection }
            val before = projections
            expect(presentation.selectedForm() === selection && projections == before + 1 && effects == 0,
                { "plaintext selection owner rewrote a request, evaluated twice or issued an effect" })
            when (selection) {
                is com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentation.Selection.Archive -> expect(selection.request === archive, { "archive request lost" })
                is com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentation.Selection.Password -> expect(selection.request === password, { "password group request lost" })
                is com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentation.Selection.Credentials -> expect(selection.request === credentials, { "credential request lost" })
            }
            expect(selection.toString() == "PlaintextExportSelection(redacted)", { "plaintext selection diagnostics exposed labels" })
            for (kind in com.fairuniversal.offlineotp.ui.vault.PlaintextExportKind.entries)
                for (phase in com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.entries.filter { it != com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.SELECT }) {
                    val exportEffect: () -> Unit = { effects++; Unit }
                    val dismissEffect: () -> Unit = { effects++; Unit }
                    val request = com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentation(
                        phase, kind,
                        exportEffect, dismissEffect) { throw AssertionError("result read candidate projection") }
                    expect(request.notice?.kind == kind && request.notice?.phase == phase &&
                        request.notice?.onExport === exportEffect && request.notice?.onDismiss === dismissEffect &&
                        request.selectedForm() == null && effects == 0,
                        { "consent/progress/result changed its metadata or issued an effect" })
                }
        }
        expect(com.fairuniversal.offlineotp.ui.vault.PlaintextExportPresentation(
            com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase.SELECT,
            com.fairuniversal.offlineotp.ui.vault.PlaintextExportKind.ARCHIVE, {}, {}) { null }.selectedForm() == null,
            { "expired export selection invented a fallback" })
    }

    check("common edit presentation evaluates only its selected typed projection and never falls back") {
        for (kind in com.fairuniversal.offlineotp.ui.portable.EntryEditKind.entries) {
            val evaluated = mutableListOf<String>(); val submitted = mutableListOf<String>(); var dismissed = 0
            val manual = com.fairuniversal.offlineotp.ui.vault.EntryEditorSurface.Manual(
                Unit, com.fairuniversal.offlineotp.ui.portable.PortableEntryDraft(), true, "translated-error",
                { submitted.add("manual") }, { dismissed++ })
            val password = com.fairuniversal.offlineotp.ui.vault.EntryEditorSurface.Password(
                Unit, com.fairuniversal.offlineotp.ui.portable.PortablePasswordEditDraft(), false,
                { submitted.add("password") }, { dismissed++ })
            val account = com.fairuniversal.offlineotp.ui.vault.EmailEditorSurface.Account(
                Unit, com.fairuniversal.offlineotp.ui.portable.PortableEmailEditDraft(), emptyList(), null,
                { submitted.add("account") }, { dismissed++ })
            val connections = com.fairuniversal.offlineotp.ui.vault.EmailEditorSurface.Connections(
                Unit, com.fairuniversal.offlineotp.ui.portable.PortableEmailSettingsDraft(), false,
                onSubmit = { submitted.add("connections") }, onDismiss = { dismissed++ })
            val credentials = com.fairuniversal.offlineotp.ui.vault.EmailEditorSurface.Credentials(
                Unit, com.fairuniversal.offlineotp.ui.portable.PortableEmailPasswordDraft(), false,
                onSubmit = { submitted.add("credentials") }, onDismiss = { dismissed++ })
            val presentation = com.fairuniversal.offlineotp.ui.vault.EntryEditPresentation(kind,
                manual = { evaluated.add("manual"); manual }, password = { evaluated.add("password"); password },
                account = { evaluated.add("account"); account }, connections = { evaluated.add("connections"); connections },
                credentials = { evaluated.add("credentials"); credentials })
            expect(evaluated.isEmpty() && submitted.isEmpty() && dismissed == 0, { "edit constructor read a native draft or issued effects" })
            val expected = when (kind) {
                com.fairuniversal.offlineotp.ui.portable.EntryEditKind.MANUAL -> "manual"
                com.fairuniversal.offlineotp.ui.portable.EntryEditKind.PASSWORD -> "password"
                com.fairuniversal.offlineotp.ui.portable.EntryEditKind.EMAIL_ACCOUNT -> "account"
                com.fairuniversal.offlineotp.ui.portable.EntryEditKind.EMAIL_CONNECTIONS -> "connections"
                com.fairuniversal.offlineotp.ui.portable.EntryEditKind.EMAIL_CREDENTIALS -> "credentials"
            }
            val request = presentation.request() ?: throw AssertionError("edit projection lost")
            expect(evaluated == listOf(expected), { "edit owner evaluated unrelated credentials" })
            val surface: Any = when (request) {
                is com.fairuniversal.offlineotp.ui.vault.EntryEditPresentation.Request.Entry -> request.surface
                is com.fairuniversal.offlineotp.ui.vault.EntryEditPresentation.Request.Email -> request.surface
            }
            expect(surface === when (expected) {
                "manual" -> manual; "password" -> password; "account" -> account
                "connections" -> connections; else -> credentials
            }, { "edit owner rewrote the projected draft or callbacks" })
            expect(submitted.isEmpty() && dismissed == 0, { "render selection submitted or dismissed the native request" })
            expect(presentation.toString() == "EntryEditPresentation(redacted)" && request.toString() == "EntryEditRequest(redacted)",
                { "edit diagnostics exposed a draft" })
            expect(com.fairuniversal.offlineotp.ui.vault.EntryEditPresentation(kind).request() == null,
                { "unavailable/expired edit fell back to an unrelated editor" })
        }
    }

    check("entry action requests share bounds, busy admission, snapshots, dismissal and safe diagnostics") {
        for (busy in listOf(false, true)) {
            val pins = mutableListOf<String>(); val numbers = mutableListOf<String>()
            var dismissals = 0
            val pin = com.fairuniversal.offlineotp.ui.vault.EntryActionSurface.Pin(
                3, "translated-title", "translated-pin", "translated-save", "translated-cancel", 4,
                { pins.add(it) }, { dismissals++ }, initialValue = "1234", busy = busy)
            for (text in listOf("", "1", "1234", "12345")) pin.submit(text)
            expect(pins == if (busy) emptyList<String>() else listOf("1", "1234"), { "PIN bounds or busy gate changed" })
            val number = com.fairuniversal.offlineotp.ui.vault.EntryActionSurface.Number(
                Unit, "7", "translated-title", "translated-counter", "translated-save", "translated-cancel",
                { it == "7" || it.length == 21 }, { numbers.add(it) }, {}, busy = busy)
            for (text in listOf("", "7", "8", "1".repeat(21))) number.submit(text)
            expect(numbers == if (busy) emptyList<String>() else listOf("7"), { "numeric host validation or input bounds changed" })
            expect(pin.title == "translated-title" && pin.initialValue == "1234" && number.initialCounter == "7",
                { "entry words or initial values changed" })
            pin.dismiss(); pin.dismiss(); number.dismiss()
            val before = pins.size + numbers.size
            pin.submit("1"); number.submit("7")
            expect(pins.size + numbers.size == before && dismissals == 1, { "dismissed entry editor retained an effect" })
            val catalog = mutableListOf("first", "first", "second"); val selected = mutableListOf<String>()
            val artwork = com.fairuniversal.offlineotp.ui.vault.EntryActionSurface.Artwork(
                catalogNames = catalog, onSelect = { selected.add(it) }, onDismiss = {}, busy = busy)
            catalog.clear()
            expect(artwork.catalogNames == listOf("first", "second"), { "artwork catalog changed or kept duplicate lazy keys" })
            for (name in listOf("", "first", "unknown")) artwork.select(name)
            expect(selected == if (busy) emptyList<String>() else listOf("", "first"), { "artwork accepted unknown/busy selection" })
            artwork.dismiss(); artwork.select("second")
            expect(selected.size == if (busy) 0 else 2, { "dismissed artwork retained effects" })
            val labels = mutableListOf("first", "second"); val actions = mutableListOf<Int>()
            val details = com.fairuniversal.offlineotp.ui.vault.EntryActionSurface.Details(
                "title", "private-body", "close", {}, labels, { actions.add(it) }, busy)
            labels.clear()
            for (index in -1..2) details.select(index)
            expect(actions == if (busy) emptyList<Int>() else listOf(0, 1), { "detail action bounds or snapshots changed" })
            details.dismiss(); details.select(0)
            expect(actions.size == if (busy) 0 else 2, { "dismissed details retained effects" })
            expect(listOf(pin, number, artwork, details).all { it.toString() == "EntryActionSurface(redacted)" },
                { "entry request diagnostics expose values" })
        }
        fun qr(size: Int, bits: String) = com.fairuniversal.offlineotp.ui.vault.EntryActionSurface.QrMatrix("title", size, bits, "close", {})
        for ((size, bits) in listOf(0 to "", -1 to "1", Int.MAX_VALUE to "1", 1025 to "1", 2 to "111", 1 to "x"))
            expect(!qr(size, bits).valid, { "malformed or overflowed QR metadata admitted" })
        expect(qr(1, "1").valid && qr(2, "0101").valid && qr(2, "01010").valid,
            { "valid QR grid or previously supported trailing modules rejected" })
    }

    check("entry tool selection lives in common and preserves native callbacks and filtered unavailable values") {
        val kinds = com.fairuniversal.offlineotp.ui.portable.PortableEntryActionKind.entries
        for (kind in kinds) {
            var artwork = 0; var counters = 0; var dismissals = 0
            var chosen: String? = "not-reset"
            val catalog = mutableListOf("brand")
            val presentation = com.fairuniversal.offlineotp.ui.vault.EntryActionPresentation(kind, Unit, "translated-title", { dismissals++ },
                { chosen = it; artwork++ }, { counters++ }, { it == "7" },
                matrixSize = 1, matrixBits = "1", catalogNames = catalog,
                initialCounter = "7", detailsText = "private-body", closeLabel = "translated-close", saveLabel = "translated-save")
            catalog.clear()
            val request = presentation.request() ?: throw AssertionError("supported entry kind lost its request")
            when (kind) {
                com.fairuniversal.offlineotp.ui.portable.PortableEntryActionKind.QR -> {
                    expect(request is com.fairuniversal.offlineotp.ui.vault.EntryActionSurface.QrMatrix && request.valid, { "QR selected wrong form" })
                }
                com.fairuniversal.offlineotp.ui.portable.PortableEntryActionKind.THUMBNAIL -> {
                    val form = request as com.fairuniversal.offlineotp.ui.vault.EntryActionSurface.Artwork
                    expect(form.catalogNames == listOf("brand"), { "tool artwork snapshot lost" }); form.select("")
                    expect(chosen == null, { "artwork reset no longer maps to native null" })
                }
                com.fairuniversal.offlineotp.ui.portable.PortableEntryActionKind.COUNTER -> {
                    val form = request as com.fairuniversal.offlineotp.ui.vault.EntryActionSurface.Number
                    expect(form.confirmLabel == "translated-save" && form.initialCounter == "7", { "numeric words/state lost" }); form.submit("7")
                }
                com.fairuniversal.offlineotp.ui.portable.PortableEntryActionKind.PASSWORD_DETAILS,
                com.fairuniversal.offlineotp.ui.portable.PortableEntryActionKind.ENTRY_DETAILS -> {
                    val form = request as com.fairuniversal.offlineotp.ui.vault.EntryActionSurface.Details
                    expect(form.body == "private-body" && form.confirmLabel == "translated-close", { "detail words/body lost" })
                }
            }
            expect(artwork == if (kind == com.fairuniversal.offlineotp.ui.portable.PortableEntryActionKind.THUMBNAIL) 1 else 0, { "tool routed wrong artwork effect" })
            expect(counters == if (kind == com.fairuniversal.offlineotp.ui.portable.PortableEntryActionKind.COUNTER) 1 else 0, { "tool routed wrong counter effect" })
            request.dismiss(); expect(dismissals == 1, { "tool lost native dismissal" })
            expect(presentation.toString() == "EntryActionPresentation(redacted)", { "tool diagnostics expose values" })
            val unavailable = com.fairuniversal.offlineotp.ui.vault.EntryActionPresentation(kind, Unit, "title", {}, {}, {}, { false })
            expect((unavailable.request() == null) == (kind in listOf(
                com.fairuniversal.offlineotp.ui.portable.PortableEntryActionKind.QR,
                com.fairuniversal.offlineotp.ui.portable.PortableEntryActionKind.PASSWORD_DETAILS,
                com.fairuniversal.offlineotp.ui.portable.PortableEntryActionKind.ENTRY_DETAILS)), { "missing/reveal-filtered metadata selected a secret form" })
        }
    }

    check("shared email details snapshots rows, admits only available idle actions and retires callbacks") {
        for (available in listOf(false, true)) for (busy in listOf(false, true))
            for (toggle in listOf(false, true)) for (passwords in listOf(false, true))
                for (settings in listOf(false, true)) {
                    val input = mutableListOf(com.fairuniversal.offlineotp.ui.portable.PortableDetailRow("private-label", "private-value"))
                    var toggles = 0; var passwordEdits = 0; var settingsEdits = 0; var dismissals = 0
                    val words = com.fairuniversal.offlineotp.ui.vault.SharedEmailDetailsStrings(showSecrets = "same", hideSecrets = "same")
                    val request = com.fairuniversal.offlineotp.ui.vault.EmailEditorSurface.Details(
                        rows = input.takeIf { available }, secretsVisible = true, busy = busy, strings = words,
                        onToggleSecrets = if (toggle) ({ toggles++ }) else null,
                        onEditPasswords = if (passwords) ({ passwordEdits++ }) else null,
                        onEditSettings = if (settings) ({ settingsEdits++ }) else null,
                        onDismiss = { dismissals++ })
                    input.clear()
                    expect(request.rows?.size == if (available) 1 else null, { "email details aliased mutable rows" })
                    expect(request.canToggle == (available && !busy && toggle) &&
                        request.canEditPasswords == (available && !busy && passwords) &&
                        request.canEditSettings == (available && !busy && settings), { "email detail capabilities changed" })
                    request.toggle(); request.editPasswords(); request.editSettings()
                    expect(toggles == if (available && !busy && toggle) 1 else 0, { "unavailable email toggle ran" })
                    expect(passwordEdits == if (available && !busy && passwords) 1 else 0, { "unavailable email password edit ran" })
                    expect(settingsEdits == if (available && !busy && settings) 1 else 0, { "unavailable email settings edit ran" })
                    val before = listOf(toggles, passwordEdits, settingsEdits)
                    request.dismiss(); request.dismiss(); request.toggle(); request.editPasswords(); request.editSettings()
                    expect(before == listOf(toggles, passwordEdits, settingsEdits) && dismissals == 1,
                        { "dismissed email details kept callbacks" })
                    expect(request.secretsVisible && request.strings === words, { "email visibility inferred from identical words" })
                    expect(!request.toString().contains("private-value") && !request.toString().contains("private-label"),
                        { "email details diagnostic leaked credentials" })
                }
    }

    check("shared automatic backup form guards mode, service readiness, folder authority and configuration retries") {
        for (enabled in listOf(false, true)) for (busy in listOf(false, true))
            for (submitting in listOf(false, true)) for (remembered in listOf(false, true))
                for (capable in listOf(false, true)) {
                    var exports = 0; var snapshots = 0; var runs = 0; var disables = 0; var folders = 0; var dismissed = 0
                    fun request() = com.fairuniversal.offlineotp.ui.vault.AutomaticBackupSurface(
                        inputKey = Unit, initialFolder = "private-folder", enabled = enabled, busy = busy,
                        submitting = submitting, remembered = remembered, status = "status",
                        onEnable = { folder, password, confirmation, minutes, keep ->
                            expect(folder == "chosen" && password == confirmation && minutes == 15 && keep == 10,
                                { "backup configuration values changed before native effect" })
                            exports++; true
                        },
                        onEnableSnapshots = if (capable) ({ _, _, _ -> snapshots++; true }) else null,
                        onChooseFolder = if (capable) ({ folders++ }) else null,
                        onRunNow = { runs++ }, onDisable = { disables++ }, onDismiss = { dismissed++ })
                    val export = request()
                    val idleConfiguration = !enabled && !busy && !submitting
                    expect(export.enable("chosen", "secret", "secret", 15, 10) == idleConfiguration,
                        { "backup export admission changed" })
                    expect(!export.enable("chosen", "secret", "secret", 15, 10),
                        { "accepted export configured twice or busy export became active" })
                    val snapshot = request()
                    expect(snapshot.enableSnapshots("chosen", 15, 10) == (idleConfiguration && capable),
                        { "backup snapshot admission changed" })
                    expect(exports == if (idleConfiguration) 1 else 0, { "wrong backup export callback" })
                    expect(snapshots == if (idleConfiguration && capable) 1 else 0, { "wrong backup snapshot callback" })
                    val actions = request()
                    actions.runNow(); actions.disable(); actions.chooseFolder()
                    expect(runs == if (enabled && !busy && !submitting) 1 else 0, { "run-now admitted an unavailable worker" })
                    expect(disables == if (!submitting && (enabled || remembered)) 1 else 0,
                        { "disable lost worker cancellation or overlapped configuration" })
                    expect(folders == if (idleConfiguration && capable) 1 else 0, { "folder picker capability ignored" })
                    actions.dismiss(); actions.dismiss()
                    val before = listOf(exports, snapshots, runs, disables, folders)
                    actions.enable("chosen", "secret", "secret", 15, 10)
                    actions.enableSnapshots("chosen", 15, 10); actions.runNow(); actions.disable(); actions.chooseFolder()
                    expect(before == listOf(exports, snapshots, runs, disables, folders) && dismissed == 1,
                        { "dismissed automatic backup retained an effect or dismissed twice" })
                    expect(!actions.toString().contains("private-folder"), { "backup request leaked destination" })
                }
        var effects = 0
        val request = com.fairuniversal.offlineotp.ui.vault.AutomaticBackupSurface(
            Unit, "private-folder", false, false, "",
            onEnable = { _, _, _, _, _ -> effects++; false },
            onDisable = {}, onRunNow = {}, onDismiss = {},
            onEnableSnapshots = { _, _, _ -> effects++; false })
        for (folder in listOf("", " ", "x".repeat(4097))) {
            expect(!request.enable(folder, "p", "p", 15, 10) && !request.enableSnapshots(folder, 15, 10),
                { "backup accepted a blank or unbounded destination" })
        }
        for (minutes in listOf(0, 1441)) for (keep in listOf(0, 101)) {
            expect(!request.enable("chosen", "p", "p", minutes, keep) && !request.enableSnapshots("chosen", minutes, keep),
                { "backup accepted out-of-bounds policy" })
        }
        for ((password, confirmation) in listOf("" to "", "p" to "q", "x".repeat(4097) to "x".repeat(4097)))
            expect(!request.enable("chosen", password, confirmation, 15, 10), { "backup accepted invalid passwords" })
        expect(effects == 0, { "invalid backup configuration reached native effect" })
        request.enable("chosen", "p", "p", 15, 10); request.enable("chosen", "p", "p", 15, 10)
        expect(effects == 2, { "refused backup configuration cannot retry" })
        lateinit var reentrant: com.fairuniversal.offlineotp.ui.vault.AutomaticBackupSurface
        reentrant = com.fairuniversal.offlineotp.ui.vault.AutomaticBackupSurface(Unit, "folder", false, false, "",
            onEnable = { _, _, _, _, _ ->
                expect(!reentrant.enable("chosen", "p", "p", 15, 10), { "reentrant backup configured twice" }); true
            }, onDisable = {}, onRunNow = {}, onDismiss = {})
        expect(reentrant.enable("chosen", "p", "p", 15, 10), { "initial backup configuration refused" })
    }

    check("shared card display owns canonical saves, capability grouping, busy admission and retry") {
        val initial = com.fairuniversal.offlineotp.ui.portable.PortableCardDisplaySelection(
            layout = com.fairuniversal.offlineotp.ui.portable.PortableCardLayout.FULL,
            hideIssuer = true, showPreviousToken = false, tokenGroupSize = 3,
            showIndividualCountdowns = false,
            labelDisplay = com.fairuniversal.offlineotp.ui.portable.PortableLabelDisplay.MULTILINE,
            showThumbnails = false, labelSizeSp = 20, highlightExpiringTokens = false,
            tapSingle = com.fairuniversal.offlineotp.ui.portable.PortableTapMode.COPY,
            tapDouble = com.fairuniversal.offlineotp.ui.portable.PortableTapMode.REVEAL,
            hideGlobalTimeout = true, tapToRevealTimeoutSeconds = 30,
            thumbnailSizeDp = 64, focusSearchOnStart = true, minimizeOnCopy = true)
        for (busy in listOf(false, true)) for (defaults in listOf(false, true))
            for (minimizeSupported in listOf(false, true)) for (group in listOf(null, -1, 0, 1, 2, 3, 4)) {
                val saved = mutableListOf<com.fairuniversal.offlineotp.ui.portable.PortableCardDisplaySelection>()
                var dismissed = 0
                val words = com.fairuniversal.offlineotp.ui.vault.SharedCardLayoutStrings(save = "localized-save")
                val request = com.fairuniversal.offlineotp.ui.vault.SettingsSurface.CardDisplay(
                    inputKey = initial, current = initial, onSave = { saved.add(it) }, onDismiss = { dismissed++ },
                    allowDefaultGrouping = defaults, minimizeOnCopySupported = minimizeSupported,
                    failed = true, error = "localized-error", busy = busy, strings = words)
                val changed = initial.copy(tokenGroupSize = group, minimizeOnCopy = false)
                request.save(changed)
                val admitted = !busy && (group in listOf(0, 2, 3) || (defaults && group == null))
                expect(saved.size == if (admitted) 1 else 0, { "display admitted busy/unsupported grouping" })
                if (admitted) {
                    expect(saved.single() == changed.copy(minimizeOnCopy = !minimizeSupported),
                        { "display lost fields or allowed a hidden minimize preference to change" })
                    request.save(changed)
                    expect(saved.size == 2, { "display failure cannot be retried" })
                }
                val count = saved.size
                request.dismiss(); request.save(changed)
                expect(saved.size == count && dismissed == 1, { "dismissed display remained actionable" })
                expect(request.current === initial && request.strings === words && request.error == "localized-error" && request.failed,
                    { "display changed input identity or translated failure metadata" })
            }
    }

    check("shared biometric confirmation gates busy, empty, oversized and dismissed submissions while allowing error retry") {
        for (busy in listOf(false, true)) {
            var confirmations = 0; var dismissals = 0
            var submitted = ""
            val request = com.fairuniversal.offlineotp.ui.vault.SettingsSurface.Biometric(
                Unit, "title", "detail", "password", "confirm", "cancel", null,
                { password -> confirmations++; submitted = password; "retry-error" }, { dismissals++ }, busy = busy)
            expect(request.confirm("") == null && request.confirm("x".repeat(1025)) == null && confirmations == 0,
                { "invalid biometric field reached native effect" })
            val result = request.confirm("vault-password")
            expect(confirmations == if (busy) 0 else 1, { "busy biometric request submitted password" })
            if (!busy) {
                expect(result == "retry-error" && submitted == "vault-password", { "biometric failure feedback/handoff changed" })
                request.confirm("retry-password")
                expect(confirmations == 2, { "biometric synchronous rejection prevented retry" })
            }
            expect(!request.toString().contains("vault-password"), { "biometric request diagnostics exposed credential" })
            request.dismiss()
            val prior = confirmations
            request.confirm("after-dismiss")
            expect(confirmations == prior && dismissals == 1, { "dismissed biometric request remained actionable or busy close blocked" })
        }
        var lengths = 0
        val boundary = com.fairuniversal.offlineotp.ui.vault.SettingsSurface.Biometric(
            Unit, "title", "detail", "password", "confirm", "cancel", "initial-error",
            { password -> lengths = password.length; null }, {}, operationError = "async-error")
        expect(boundary.confirm("x".repeat(1024)) == null && lengths == 1024, { "biometric admission rejected configured field boundary" })
        expect(boundary.initialError == "initial-error" && boundary.operationError == "async-error", { "biometric error sources lost" })
    }

    check("shared OATH account requests reject busy, invalid, repeated and dismissed commands and erase rejected PINs") {
        for (busy in listOf(false, true)) for (index in listOf<Int?>(null, -1, 0, 1))
            for (operation in listOf("submit", "delete", "rename")) for (supported in listOf(false, true)) {
                var effects = 0
                var received: CharArray? = null
                val request = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.Oath(
                    Unit, listOf("account"), listOf("private-code"), listOf(false), busy, null,
                    { pin, _ -> effects++; received = pin }, {},
                    onDelete = if (supported) ({ pin: CharArray, _: Int -> effects++; received = pin }) else null,
                    onRename = if (supported) ({ pin: CharArray, _: Int, _: String, _: String -> effects++; received = pin }) else null)
                val pin = charArrayOf('1', '2')
                when (operation) {
                    "submit" -> request.submit(pin, index)
                    "delete" -> request.delete(pin, index ?: -1)
                    "rename" -> request.rename(pin, index ?: -1, "issuer", "account")
                }
                val admitted = !busy && (index == 0 || (index == null && operation == "submit")) &&
                    (operation == "submit" || supported)
                expect(effects == if (admitted) 1 else 0, { "OATH busy/index/capability admission changed" })
                if (admitted) {
                    expect(received === pin, { "OATH handoff copied PIN into unerasable storage" })
                    val repeated = charArrayOf('3'); request.submit(repeated, null)
                    expect(effects == 1 && repeated.all { it == '\u0000' }, { "same request repeated a command" })
                } else expect(pin.all { it == '\u0000' }, { "rejected OATH PIN was not erased" })
                pin.fill('\u0000')
            }
        var commands = 0; var copies = 0; var dismissed = 0
        fun request(busy: Boolean = false) = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.Oath(
            Unit, listOf("live", "expired"), listOf("private-code", null), listOf(false, true), busy, null,
            { pin, _ -> commands++; pin.fill('\u0000') }, { dismissed++ }, onCopyCode = { copies++ },
            onRename = { pin, _, _, _ -> commands++; pin.fill('\u0000') })
        val active = request()
        for (index in -1..2) active.copy(index)
        expect(copies == 1, { "OATH copied expired or out-of-range code" })
        val invalidName = charArrayOf('1'); active.rename(invalidName, 0, "issuer", "")
        expect(commands == 0 && invalidName.all { it == '\u0000' }, { "empty rename name reached effect" })
        // Rejected input must not consume the next valid command.
        active.submit(charArrayOf('1'), 0)
        expect(commands == 1, { "rejected rename consumed command admission" })
        active.copy(0)
        expect(copies == 1, { "consumed OATH request copied stale code" })
        val closed = request(); closed.dismiss()
        val pin = charArrayOf('1'); closed.submit(pin, null); closed.copy(0)
        expect(commands == 1 && copies == 1 && dismissed == 1 && pin.all { it == '\u0000' }, { "dismissed OATH request remained actionable" })
        request(true).copy(0)
        expect(copies == 1, { "busy OATH request copied code" })
    }

    check("common failure presentation preserves operation-specific recovery and translated wording") {
        val words = com.fairuniversal.offlineotp.ui.portable.VaultFailureStrings()
        expect(words.entry(null, false) == null && words.entry(null, true) == null && words.backup(null) == null,
            { "successful operation acquired a failure" })
        for (editing in listOf(false, true)) for (kind in com.fairuniversal.offlineotp.ui.portable.EntryFailureKind.values()) {
            val message = words.entry(kind, editing)!!
            expect(message.contains("re-enter", ignoreCase = true), { "entry failure lost secret re-entry requirement" })
            if (editing && kind == com.fairuniversal.offlineotp.ui.portable.EntryFailureKind.SAVE_FAILED)
                expect(message.contains("original entry was retained"), { "editing failure lost retained-original guarantee" })
        }
        for (kind in com.fairuniversal.offlineotp.ui.portable.BackupExportFailureKind.values())
            expect(words.backup(kind)!!.isNotBlank(), { "backup failure missing" })
        expect(words.backup(com.fairuniversal.offlineotp.ui.portable.BackupExportFailureKind.EXPORT)!!.contains("partial file may remain"),
            { "backup export lost partial-file warning" })
        expect(words.backup(com.fairuniversal.offlineotp.ui.portable.BackupExportFailureKind.EXISTS)!!.contains("new filename"),
            { "backup export lost no-overwrite recovery" })
        for (kind in com.fairuniversal.offlineotp.ui.portable.VaultOpenFailureKind.values())
            expect(words.unlock(kind).isNotBlank(), { "vault open failure missing" })
        expect(words.unlock(com.fairuniversal.offlineotp.ui.portable.VaultOpenFailureKind.AUTHENTICATION_FAILED) ==
            com.fairuniversal.offlineotp.ui.portable.VaultSentences.controller.authenticationFailed,
            { "authentication wording split from controller catalogue" })
        expect(words.unlock(com.fairuniversal.offlineotp.ui.portable.VaultOpenFailureKind.HARDWARE).contains("password unlock"),
            { "hardware failure lost password fallback" })
        val translated = com.fairuniversal.offlineotp.ui.portable.VaultFailureStrings(
            createInvalid = "create-invalid", createFailed = "create-failed", editInvalid = "edit-invalid", editFailed = "edit-failed",
            backupPassword = "backup-password", backupExists = "backup-exists", backupFailed = "backup-failed",
            controller = com.fairuniversal.offlineotp.ui.portable.VaultControllerStrings(authenticationFailed = "auth-translated"))
        expect(translated.entry(com.fairuniversal.offlineotp.ui.portable.EntryFailureKind.INVALID_INPUT, false) == "create-invalid" &&
            translated.entry(com.fairuniversal.offlineotp.ui.portable.EntryFailureKind.SAVE_FAILED, false) == "create-failed" &&
            translated.entry(com.fairuniversal.offlineotp.ui.portable.EntryFailureKind.INVALID_INPUT, true) == "edit-invalid" &&
            translated.entry(com.fairuniversal.offlineotp.ui.portable.EntryFailureKind.SAVE_FAILED, true) == "edit-failed",
            { "translated entry errors lost operation identity" })
        expect(translated.backup(com.fairuniversal.offlineotp.ui.portable.BackupExportFailureKind.EXPORT) == "backup-failed" &&
            translated.unlock(com.fairuniversal.offlineotp.ui.portable.VaultOpenFailureKind.AUTHENTICATION_FAILED) == "auth-translated",
            { "translated failure wording ignored" })
    }

    check("shared password-change requests gate phases, bound fields and preserve lock-first recovery") {
        for (phase in com.fairuniversal.offlineotp.ui.vault.PasswordChangePhase.values()) {
            var submissions = 0; var dismissals = 0
            val workflow = com.fairuniversal.offlineotp.ui.vault.PasswordChangeSurface.Workflow(
                Unit, phase, { _, _, _ -> submissions++ }, { dismissals++ }, 8)
            val form = workflow.form()
            val input = phase == com.fairuniversal.offlineotp.ui.vault.PasswordChangePhase.INPUT ||
                phase == com.fairuniversal.offlineotp.ui.vault.PasswordChangePhase.INVALID_INPUT
            expect(form.requiresUnlock, { "lock-first rekey lost unlock requirement" })
            expect(form.busy == (phase == com.fairuniversal.offlineotp.ui.vault.PasswordChangePhase.WORKING), { "rekey busy phase changed" })
            for ((current, next, confirmation) in listOf(Triple("", "new", "new"), Triple("old", "", ""),
                Triple("old", "old", "old"), Triple("old", "new", "other"), Triple("123456789", "new-pass", "new-pass"),
                Triple("old", "123456789", "123456789"), Triple("old", "short", "short"))) form.submit(current, next, confirmation)
            expect(submissions == 0, { "invalid rekey fields reached effects" })
            form.submit("old", "new-pass", "new-pass")
            expect(submissions == if (input) 1 else 0, { "busy/terminal rekey submitted credentials" })
            form.dismiss()
            expect(dismissals == if (form.busy) 0 else 1, { "busy rekey admitted close" })
            if (phase == com.fairuniversal.offlineotp.ui.vault.PasswordChangePhase.FAILED)
                expect(form.result!!.contains("Preserve the vault files") && form.result!!.contains("do not create a replacement vault"),
                    { "rekey failure lost recovery disclosure" })
            expect(!form.toString().contains("old"), { "rekey request exposes credentials" })
        }
        val words = com.fairuniversal.offlineotp.ui.vault.PasswordChangeOutcomeStrings("changed-translated", "failed-translated")
        val failed = com.fairuniversal.offlineotp.ui.vault.PasswordChangeSurface.Workflow(Unit,
            com.fairuniversal.offlineotp.ui.vault.PasswordChangePhase.FAILED, { _, _, _ -> }, {}, 8, outcomes = words).form()
        expect(failed.result == "failed-translated", { "rekey workflow lost translated outcome" })
        val inline = com.fairuniversal.offlineotp.ui.vault.PasswordChangeSurface.Form(Unit, false, "done", false,
            { _, _, _ -> error("terminal in-session rekey submitted") }, {}, 8, requiresUnlock = false)
        inline.submit("old", "new-pass", "new-pass")
        expect(!inline.requiresUnlock, { "in-session rekey silently adopted lock-first mode" })
    }

    check("operation progress and result notices only acknowledge and preserve recovery disclosures") {
        val words = com.fairuniversal.offlineotp.ui.vault.VaultOperationNoticeStrings()
        val outcomes = com.fairuniversal.offlineotp.ui.vault.VaultTransactionOutcome.values().toList() + listOf(null)
        for (outcome in outcomes) {
            var acknowledgements = 0
            val notice = com.fairuniversal.offlineotp.ui.vault.VaultOperationNotice.Transaction(outcome, { acknowledgements++ })
            notice.confirm()
            expect(acknowledgements == 1, { "transaction notice failed to acknowledge" })
            expect(words.confirmLabel(notice) == words.lockVault && words.dismissLabel(notice) == words.lockVault,
                { "transaction notice lost lock-only actions" })
            expect(words.message(notice).contains("Unlock again"), { "transaction lost re-unlock instruction" })
            if (outcome == null) expect(words.message(notice).contains("cannot undo a write already started"), { "progress lost in-flight write warning" })
            if (outcome == com.fairuniversal.offlineotp.ui.vault.VaultTransactionOutcome.SAVE_FAILED)
                expect(words.message(notice).contains("preserve your backup"), { "failure lost recovery warning" })
        }
        for (phase in com.fairuniversal.offlineotp.ui.vault.SettingsExportPhase.values()) {
            var acknowledgements = 0
            val notice = com.fairuniversal.offlineotp.ui.vault.VaultOperationNotice.SettingsExport(phase, 7, { acknowledgements++ })
            notice.confirm(); notice.onDismiss()
            expect(acknowledgements == 2, { "settings progress/result changed acknowledgement effect" })
            expect(words.dismissLabel(notice) == words.close, { "settings notice lost close action" })
            expect(words.confirmLabel(notice) == if (phase == com.fairuniversal.offlineotp.ui.vault.SettingsExportPhase.WRITING) words.cancel else words.ok,
                { "settings progress cancel/result acknowledgement changed" })
            if (phase == com.fairuniversal.offlineotp.ui.vault.SettingsExportPhase.SAVED)
                expect(words.message(notice).contains("7 portable settings") && words.message(notice).contains("No vault entries, passwords or authentication material"),
                    { "settings result lost count or scope disclosure" })
            if (phase == com.fairuniversal.offlineotp.ui.vault.SettingsExportPhase.FAILED)
                expect(words.message(notice).contains("partial settings file"), { "settings failure lost partial-file warning" })
        }
        for (kind in com.fairuniversal.offlineotp.ui.vault.VaultAcknowledgementKind.values()) {
            var acknowledgements = 0
            val notice = com.fairuniversal.offlineotp.ui.vault.VaultOperationNotice.Acknowledgement(kind, { acknowledgements++ })
            notice.confirm()
            expect(acknowledgements == 1 && words.message(notice).isNotBlank() && words.title(notice).isNotBlank(),
                { "completion/warning notice lost acknowledgement or disclosure" })
        }
        val translated = com.fairuniversal.offlineotp.ui.vault.VaultOperationNoticeStrings(
            settingsTitle = "Translated title", settingsSavedPrefix = "Count: ", settingsSavedSuffix = " settings", ok = "Accept")
        val notice = com.fairuniversal.offlineotp.ui.vault.VaultOperationNotice.SettingsExport(
            com.fairuniversal.offlineotp.ui.vault.SettingsExportPhase.SAVED, 3, {}, translated)
        expect(translated.title(notice) == "Translated title" && translated.message(notice) == "Count: 3 settings" &&
            translated.confirmLabel(notice) == "Accept", { "operation presentation discarded translated wording" })
    }

    check("common confirmations reject busy, empty, disabled and out-of-bounds submissions") {
        for (busy in listOf(false, true)) {
            var calls = 0
            val message = com.fairuniversal.offlineotp.ui.vault.ConfirmationSurface.Message(
                "title", "private-message", "confirm", "cancel", { calls++ }, {}, busy = busy)
            message.confirm()
            expect(calls == if (busy) 0 else 1, { "busy confirmation invoked its effect" })
            expect(!message.toString().contains("private-message"), { "confirmation diagnostic exposed contents" })
            for (emptyAllowed in listOf(false, true)) {
                val selections = mutableListOf<Set<Int>>()
                val choice = com.fairuniversal.offlineotp.ui.vault.ConfirmationSurface.MultiChoice(
                    Unit, "title", "message", listOf("one", "two"), "confirm", "cancel", { selections.add(it) }, {},
                    allowEmpty = emptyAllowed, busy = busy)
                choice.confirm(setOf(-1)); choice.confirm(setOf(2)); choice.confirm(emptySet())
                val selected = mutableSetOf(1)
                choice.confirm(selected); selected.clear()
                expect(selections.size == (if (busy) 0 else if (emptyAllowed) 2 else 1),
                    { "invalid/empty multi-selection admission changed" })
                if (!busy) expect(selections.last() == setOf(1), { "selected-index snapshot aliased caller mutation" })
            }
        }
        val selected = mutableListOf<Int>()
        val choice = com.fairuniversal.offlineotp.ui.vault.ConfirmationSurface.SingleChoice(
            Unit, "title", listOf("one", "two"), -1, "confirm", "cancel", { selected.add(it) }, {}, enabledIndices = setOf(1))
        for (index in -1..2) choice.confirm(index)
        expect(selected == listOf(1), { "single-choice admitted a disabled/out-of-bounds item" })
        var hidden = false
        val notice = com.fairuniversal.offlineotp.ui.vault.ConfirmationSurface.Hideable(
            Unit, "title", "message", "hide", "ok", true, { hidden = it }, {})
        expect(notice.initialHidden, { "notice lost initial preference" })
        notice.onHiddenChanged(false)
        expect(!hidden, { "notice preference effect changed" })
    }

    check("hardware phase presentation keeps writes distinct from progress and terminal acknowledgement") {
        for (phase in com.fairuniversal.offlineotp.ui.vault.HardwareRemovalPhase.values()) {
            var removes = 0; var closes = 0
            val surface = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.Removal(phase, { removes++ }, { closes++ })
            surface.confirm()
            val confirm = phase == com.fairuniversal.offlineotp.ui.vault.HardwareRemovalPhase.CONFIRM
            expect(removes == if (confirm) 1 else 0, { "hardware removal acknowledgement repeated deletion" })
            expect(closes == if (confirm) 0 else 1, { "hardware removal result did not acknowledge" })
            expect(surface.message.isNotBlank(), { "hardware removal lost disclosure" })
        }
        for (phase in com.fairuniversal.offlineotp.ui.vault.HardwareCopyPhase.values()) for (index in listOf(-1, 0, 1)) {
            var writes = 0; var selections = 0
            val surface = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.CopyWorkflow(
                Unit, listOf("account"), index, phase, { selections++ }, { writes++; it.fill('\u0000') }, {})
            surface.select(-1); surface.select(1); surface.select(0)
            expect(selections == if (phase == com.fairuniversal.offlineotp.ui.vault.HardwareCopyPhase.SELECT) 1 else 0,
                { "copy phase admitted invalid selection or selected outside selection phase" })
            val pin = charArrayOf('1', '2'); surface.submit(pin)
            val confirm = phase == com.fairuniversal.offlineotp.ui.vault.HardwareCopyPhase.CONFIRM && index == 0
            expect(writes == if (confirm) 1 else 0, { "hardware progress/invalid selection initiated write" })
            expect(pin.all { it == '\u0000' }, { "rejected PIN buffer was not erased" })
            if (phase == com.fairuniversal.offlineotp.ui.vault.HardwareCopyPhase.FAILED)
                expect(surface.message!!.contains("no automatic retry"), { "uncertain hardware write warning disappeared" })
        }
        for (phase in com.fairuniversal.offlineotp.ui.vault.HardwareEnrollmentPhase.values()) {
            var enrolls = 0
            val surface = com.fairuniversal.offlineotp.ui.vault.HardwareSurface.EnrollmentWorkflow(
                Unit, phase, { enrolls++; it.fill('\u0000') }, {})
            val pin = charArrayOf('1'); surface.submit(pin)
            expect(enrolls == if (phase == com.fairuniversal.offlineotp.ui.vault.HardwareEnrollmentPhase.INPUT) 1 else 0,
                { "enrollment progress/result initiated enrollment" })
            expect(pin.all { it == '\u0000' }, { "enrollment PIN buffer was not erased" })
        }
    }

    check("Thunderbird preview owns confirmation readiness and preserves portable retry metadata") {
        for (busy in listOf(false, true)) for (failed in listOf(false, true))
            for (count in listOf(null, 0, 3)) for (retry in listOf(false, true)) {
                var imports = 0
                var closes = 0
                val preview = com.fairuniversal.offlineotp.ui.vault.ImportSurface.Thunderbird(
                    busy, count, failed, { imports++ }, { closes++ }, retryAllowed = retry)
                val ready = count != null && !busy && (!failed || retry)
                expect(preview.canImport == ready, { "Thunderbird readiness changed" })
                preview.confirm()
                expect(imports == (if (ready) 1 else 0) && closes == (if (!busy && !ready) 1 else 0),
                    { "Thunderbird busy/not-ready preview invoked an import effect" })
                expect(preview.displayMessage.isNotBlank(), { "Thunderbird preview lost feedback" })
            }
        val forms = com.fairuniversal.offlineotp.ui.portable.VaultOperationSurfaces()
        for (count in listOf(0, 1, 7)) {
            val surface = forms.thunderbirdImport(count.toString())
            val metadata = surface.sections.flatMap { it.rows }.single { it.key == "previewCount" }
            expect(metadata.value == count.toString(), { "portable preview lost typed count metadata" })
        }
        val preview = com.fairuniversal.offlineotp.ui.vault.ImportSurface.Thunderbird(
            false, 7, true, {}, {}, retryAllowed = true, title = "translated title",
            message = "translated question", errorText = "safe install error", confirmLabel = "translated import")
        expect(preview.canImport && preview.displayMessage == "translated question" && preview.title == "translated title" &&
            preview.errorText == "safe install error" && preview.confirmLabel == "translated import",
            { "portable retry or translated disclosure was lost" })
    }

    check("import completion notices have acknowledgement effects only and preserve all disclosures") {
        for (kind in com.fairuniversal.offlineotp.ui.vault.ImportResultKind.values()) {
            var acknowledgements = 0
            val notice = com.fairuniversal.offlineotp.ui.vault.ImportResultNotice(kind, 7, { acknowledgements++ })
            notice.onDismiss()
            expect(acknowledgements == 1 && notice.strings.title(kind).isNotBlank() &&
                notice.strings.message(kind, notice.count).contains("7"), { "import result lost count/title/acknowledgement" })
            when (kind) {
                com.fairuniversal.offlineotp.ui.vault.ImportResultKind.THUNDERBIRD,
                com.fairuniversal.offlineotp.ui.vault.ImportResultKind.PASSWORDS ->
                    expect(notice.strings.message(kind, 7).contains("Protect or remove the original plaintext"),
                        { "import result lost source-file protection warning" })
                com.fairuniversal.offlineotp.ui.vault.ImportResultKind.RESTORE ->
                    expect(notice.strings.message(kind, 7).contains("unchanged when merging"), { "restore merge disclosure changed" })
                com.fairuniversal.offlineotp.ui.vault.ImportResultKind.PREFERENCES ->
                    expect(notice.strings.message(kind, 7).contains("authentication material were not changed"),
                        { "preferences result lost authentication isolation disclosure" })
                else -> Unit
            }
        }
        val words = com.fairuniversal.offlineotp.ui.vault.ImportResultNoticeStrings(message = { _, count -> "translated $count" })
        val notice = com.fairuniversal.offlineotp.ui.vault.ImportResultNotice(
            com.fairuniversal.offlineotp.ui.vault.ImportResultKind.EMAIL, 3, {}, words)
        expect(notice.strings.message(notice.kind, notice.count) == "translated 3", { "result discarded supplied wording" })
    }

    check("import presentation retains callback identity, capabilities and translated wording") {
        var submitted = ""
        var selected = emptySet<Int>()
        var extra = false
        var mode = com.fairuniversal.offlineotp.ui.portable.PortablePasswordImportMode.INDIVIDUAL
        var confirmed = 0
        val key = Any()
        val words = com.fairuniversal.offlineotp.ui.vault.EmailImportStrings(title = "translated import")
        for (busy in listOf(false, true)) for (count in listOf(null, 0, 2)) for (failed in listOf(false, true)) {
            val email = com.fairuniversal.offlineotp.ui.vault.ImportSurface.Email(
                key, busy, count, failed, { submitted = it }, { confirmed++ }, {}, words)
            expect(email.inputKey === key && email.busy == busy && email.count == count && email.failed == failed,
                { "email import request changed preview identity/state" })
            expect(email.strings === words, { "email import discarded host translations" })
            email.onRead("new-secret")
            expect(submitted == "new-secret", { "email import read effect changed" })
            email.onConfirm()
            val password = com.fairuniversal.offlineotp.ui.vault.ImportSurface.Password(
                key, busy, count, failed, { mode = it }, {}, {})
            password.onRead(com.fairuniversal.offlineotp.ui.portable.PortablePasswordImportMode.ARCHIVE)
            expect(mode == com.fairuniversal.offlineotp.ui.portable.PortablePasswordImportMode.ARCHIVE,
                { "password archive import mode was dropped" })
            val sshBoss = com.fairuniversal.offlineotp.ui.vault.ImportSurface.SshBoss(
                key, busy, count, failed, false, {}, {}, { submitted = it }, { selected = it }, {},
                listOf("first", "second"), allowKeyFileSelection = false)
            sshBoss.onConfirm(setOf(1))
            expect(selected == setOf(1) && !sshBoss.allowKeyFileSelection && sshBoss.choices.size == 2,
                { "SSHBoss import changed selected indices or invented key-file capability" })
            for (request in listOf(email, password, sshBoss)) {
                expect(!request.toString().contains("new-secret"), { "import request diagnostics leaked a secret" })
            }
        }
        expect(confirmed == 12, { "email import confirmation effect count changed" })
        val uri = com.fairuniversal.offlineotp.ui.vault.ImportSurface.Uri(
            key, "safe message", collecting = true,
            onSubmit = { text, allow -> submitted = text; extra = allow }, onDismiss = {},
            imageReady = true, onImportImage = { extra = it }, onScanCamera = null, onChooseImage = null)
        uri.onSubmit("secret-uri", true)
        expect(submitted == "secret-uri" && extra && uri.collecting && uri.imageReady,
            { "URI import callback/state changed" })
        expect(uri.onScanCamera == null && uri.onChooseImage == null, { "URI request invented native capabilities" })
        uri.onImportImage(false)
        expect(!extra && !uri.toString().contains("secret-uri"), { "URI image effect or redaction changed" })
        val prefs = com.fairuniversal.offlineotp.ui.vault.ImportSurface.Preferences(
            false, 3, 2, true, {}, {}, platformName = "translated platform", applyDetail = "translated detail",
            failureText = "safe failure")
        expect(prefs.platformName == "translated platform" && prefs.applyDetail == "translated detail" &&
            prefs.failureText == "safe failure" && prefs.skipped == 2,
            { "preference import lost platform-specific disclosure" })
    }

    check("imported email account conversion preserves typed extensions and all identities") {
        val fields = com.fairuniversal.offlineotp.Utilities.EmailFieldInput.Kind.values().mapIndexed { i, kind ->
            com.fairuniversal.offlineotp.Utilities.EmailFieldInput("extension-$i", "value-$i", kind)
        }
        val input = com.fairuniversal.offlineotp.Utilities.EmailEditInput(
            "issuer", "label", "hidden", "art", fields, listOf(fields.reversed(), fields))
        expect(input.toPortable().toModel() == input, { "typed account round trip lost fields or identity order" })
        for (catalog in listOf(emptyList(), listOf("art"))) {
            val surface = com.fairuniversal.offlineotp.ui.vault.EmailEditorSurface.Account(
                inputKey = "account", initial = input.toPortable(), thumbnailNames = catalog,
                error = null, onSubmit = {}, onDismiss = {})
            expect(surface.artworkAvailable == catalog.isNotEmpty(), { "account artwork capability changed" })
            expect(!surface.toString().contains("issuer"), { "account diagnostics exposed imported values" })
        }
    }

    check("imported email connections preserve multiple identities but never seed staged secrets") {
        val connection = com.fairuniversal.offlineotp.Utilities.EmailConnectionInput("host", "993", 2, "user", "1")
        val identity = com.fairuniversal.offlineotp.Utilities.EmailIdentityInput("sender", "sender@example.invalid")
        val input = com.fairuniversal.offlineotp.Utilities.EmailSettingsInput(
            protocol = 1, incoming = connection, outgoing = listOf(connection, connection.copy(port = "587")),
            identities = listOf(identity, identity.copy(name = "second")), accountName = "account",
            removedIdentities = setOf(1), removableIdentities = setOf(0, 1), primaryIdentityIndex = 2,
            addedIdentities = listOf(com.fairuniversal.offlineotp.Utilities.AddedEmailIdentityInput(
                identity, connection, "private-sentinel")))
        val portable = input.toPortable()
        expect(portable.toModel() == input.withoutSecrets(), { "connection conversion lost non-secret state" })
        // Newly typed secrets survive submission, but a newly opened request never seeds them.
        val staged = portable.copy(addedIdentities = portable.addedIdentities.map { it.copy(password = "typed-secret") })
        expect(staged.toModel().addedIdentities.single().password == "typed-secret", { "submit dropped new secret" })
        val surface = com.fairuniversal.offlineotp.ui.vault.EmailEditorSurface.Connections(
            inputKey = "connections", initial = staged, failed = false, onSubmit = {}, onDismiss = {})
        expect(surface.initial == portable, { "connection presentation seeded staged secrets" })
        expect(!surface.toString().contains("typed-secret"), { "connection diagnostic leaked secret" })
        val credentials = com.fairuniversal.offlineotp.ui.vault.EmailEditorSurface.Credentials(
            inputKey = "credentials", initial = com.fairuniversal.offlineotp.ui.portable.PortableEmailPasswordDraft(
                "private-sentinel", listOf("first", "second")), failed = false, onSubmit = {}, onDismiss = {})
        expect(credentials.initial.incoming.isEmpty() && credentials.initial.outgoing == listOf("", ""),
            { "credential presentation seeded a secret or changed identity count" })
        expect(!credentials.toString().contains("private-sentinel"), { "credential diagnostic leaked secret" })
    }

    check("portable email editing metadata is independent of translated or identical titles") {
        val forms = com.fairuniversal.offlineotp.ui.portable.VaultOperationSurfaces()
        forms.strings = com.fairuniversal.offlineotp.ui.portable.VaultOperationStrings(
            editEmailAccount = "same translated title", addEmailAccount = "same translated title")
        for (editing in listOf(false, true)) {
            val surface = forms.emailAccount(emptyMap(), editing, emptyList())
            expect(surface.title == "same translated title", { "fixture did not remove title identity" })
            val row = surface.sections.flatMap { it.rows }.single { it.key == com.fairuniversal.offlineotp.ui.portable.VaultOperationSurfaces.editingKey }
            expect(row.value == editing.toString(), { "portable form lost typed edit metadata" })
        }
    }

    check("routed and direct email/password forms share lossless portable conversions") {
        expect(com.fairuniversal.offlineotp.Utilities.BrowserPasswordCsv.MAX_FIELD_CHARS ==
            com.fairuniversal.offlineotp.ui.portable.PortableInputBounds.MAX_PASSWORD_FIELD_CHARS &&
            com.fairuniversal.offlineotp.Utilities.InputPolicy.MAX_TEXT_CHARS ==
            com.fairuniversal.offlineotp.ui.portable.PortableInputBounds.MAX_TEXT_CHARS &&
            com.fairuniversal.offlineotp.Utilities.EmailMaterial.MAX_CREDENTIAL_CHARS ==
            com.fairuniversal.offlineotp.ui.portable.PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS,
            { "routed common forms no longer preserve the engine field bounds" })
        val email = com.fairuniversal.offlineotp.ui.portable.PortableEmailAccountDraft(
            name = "name", address = "address", protocol = 1, incomingHost = "in", incomingPort = "995",
            incomingEncryption = 2, incomingAuth = "PASSWORD", incomingUser = "iu", incomingPassword = "ip",
            outgoingHost = "out", outgoingPort = "465", outgoingEncryption = 1, outgoingAuth = "PASSWORD",
            outgoingUser = "ou", outgoingPassword = "op", thumbnail = "")
        val mapped = email.toEntryInput()
        expect(mapped.name == email.name && mapped.address == email.address && mapped.protocol == email.protocol &&
            mapped.incomingHost == email.incomingHost && mapped.incomingPort == email.incomingPort &&
            mapped.incomingEncryption == email.incomingEncryption && mapped.incomingAuth == email.incomingAuth &&
            mapped.incomingUser == email.incomingUser && mapped.incomingPassword == email.incomingPassword &&
            mapped.outgoingHost == email.outgoingHost && mapped.outgoingPort == email.outgoingPort &&
            mapped.outgoingEncryption == email.outgoingEncryption && mapped.outgoingAuth == email.outgoingAuth &&
            mapped.outgoingUser == email.outgoingUser && mapped.outgoingPassword == email.outgoingPassword &&
            mapped.thumbnailName == null, { "email converter dropped or changed a field" })
        val password = com.fairuniversal.offlineotp.ui.portable.PortablePasswordEditDraft(
            url = "url", username = "user", password = "pw", issuer = "issuer", label = "label",
            thumbnail = "mark", customColumnsMode = true, archiveMode = true, archiveSizeBytes = 123, note = "note",
            extraFields = listOf(com.fairuniversal.offlineotp.ui.portable.PortableEmailField("custom", "value", "SECRET")))
        val converted = password.toEntryInput()
        expect(converted.url == password.url && converted.username == password.username && converted.password == password.password &&
            converted.issuer == password.issuer && converted.label == password.label &&
            converted.thumbnail == password.thumbnail && converted.extraFields == password.extraFields &&
            converted.customColumnsMode == password.customColumnsMode && converted.archiveMode == password.archiveMode &&
            converted.archiveSizeBytes == password.archiveSizeBytes && converted.note == password.note,
            { "password converter dropped or changed a field" })
        expect(password.copy(thumbnail = "").toEntryInput().thumbnail == null, { "blank artwork no longer maps to automatic" })
    }

    check("one header policy answers for every host's vault screen") {
        // The two composition roots each decided which header regions existed. The differences were
        // real - the desktop hides the whole control band with "show controls", the iPhone keeps its
        // countdown and app bar - and they lived in one table. Neither build ever shipped a state
        // that hid the controls, so the two per-host exceptions collapsed into the one rule: controls
        // off hides everything, on every build.
        fun p(showControls: Boolean = true, hasTools: Boolean = true,
              hideGlobalTimeout: Boolean = false, hasEntries: Boolean = true,
              globalProgress: Float = 0.5f) =
            com.fairuniversal.offlineotp.ui.vault.SharedVaultHeaderPolicy.of(showControls, hasTools,
                hideGlobalTimeout, hasEntries, globalProgress)

        val everything = p()
        expect(everything.showTopBar && everything.showTools && everything.showSearch &&
            everything.showCategories && everything.showProgress, { "controls on lost a region" })
        // Progress is about the data, not the controls: no entries or no progress means no bar.
        expect(!p(globalProgress = 0f).showProgress, { "a zero total still drew progress" })
        expect(!p(hasEntries = false).showProgress, { "an empty vault still drew progress" })
        expect(!p(hideGlobalTimeout = true).showProgress, { "a hidden global timeout still drew progress" })
        // Absent data never draws its band, even with controls on.
        expect(!p(hasTools = false).showTools, { "a band with nothing in it was drawn" })
        // Controls off hides the whole band, app bar and countdown included, on every build.
        val closed = p(showControls = false)
        expect(!closed.showTopBar && !closed.showProgress && !closed.showTools &&
            !closed.showSearch && !closed.showCategories,
            { "the controls-hidden vault kept a region" })
    }

    check("a fatal trace is kept under the app's own crash directory and never raises") {
        val directory = java.nio.file.Files.createTempDirectory("offlineotp-crash-guard").toFile()
        val clipboard = android.content.ClipboardManager()
        val context = object : android.content.Context() {
            override fun getFilesDir(): java.io.File = directory
            override fun getSystemService(name: String): Any? =
                if (name == android.content.Context.CLIPBOARD_SERVICE) clipboard else null
        }
        val crash = IllegalStateException("vault closed during handoff")

        val text = com.fairuniversal.offlineotp.Utilities.CrashGuard.record(context, crash, "biometric unlock")
        expect(text.startsWith("biometric unlock\n"), { "the trace lost the path that produced it" })
        expect(text.contains("IllegalStateException: vault closed during handoff"),
            { "the trace lost the exception the process died of" })
        expect(text.lines().size >= 3, { "the trace carries no frames" })
        val stored = java.io.File(java.io.File(directory, "crash"), "last-crash.txt")
        expect(stored.isFile && stored.readText() == text, { "the trace was not stored privately" })
        // A handled error keeps the app running: the person's clipboard is not touched behind them.
        expect(clipboard.primaryClip == null, { "a handled error reached the clipboard" })

        // The fatal path is the one that needs a report the person can paste.
        com.fairuniversal.offlineotp.Utilities.CrashGuard.record(context, crash, "uncaught", clipboard = true)
        expect(clipboard.primaryClip != null, { "the fatal path left no report to paste" })
        expect(clipboard.primaryClip?.getItemAt(0)?.text.toString().contains("uncaught"),
            { "the clipboard did not carry the trace" })

        // Storage that refuses the write must not turn a crash report into a second crash.
        val refusing = object : android.content.Context() {
            override fun getFilesDir(): java.io.File = throw SecurityException("no storage")
            override fun getSystemService(name: String): Any? = null
        }
        val still = com.fairuniversal.offlineotp.Utilities.CrashGuard.record(refusing, crash, "uncaught", clipboard = true)
        expect(still.contains("uncaught"), { "a refused directory lost the trace in memory" })
        stored.delete()
    }

    check("a crash report is bounded and carries no vault content of its own") {
        val long = IllegalStateException("x".repeat(20_000))
        val text = com.fairuniversal.offlineotp.Utilities.CrashGuard.describe(long, "uncaught")
        expect(text.length <= 10_000, { "one report grew past a pasteable size: ${text.length}" })
        expect(text.startsWith("uncaught\n"), { "the report lost its origin" })
        // Only the throwable reaches the report: the guard adds no entry, key or file content.
        expect(com.fairuniversal.offlineotp.Utilities.CrashGuard.describe(long, "src") ==
            ("src\n" + long.stackTraceToString()).take(10_000), { "the report gained content of its own" })
    }

    if (failures == 0) {
        println("\nAll sandbox checks passed.")
    } else {
        println("\n$failures sandbox check(s) failed.")
        kotlin.system.exitProcess(1)
    }
}
