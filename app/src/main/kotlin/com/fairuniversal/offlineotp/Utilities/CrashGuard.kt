package com.fairuniversal.offlineotp.Utilities

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

import java.io.File

/**
 * Keeps the last fatal trace so a signed build can still be reported.
 *
 * A release build ships no readable log and the person holding the phone has neither a cable nor
 * adb: a crash then looks exactly like "the app closed", and the cause is unrecoverable. This
 * handler runs before the process dies and keeps the trace twice — in app-private storage, and on
 * the clipboard, so it can be pasted into a report from any chat app.
 *
 * The trace is the only thing captured: an exception type, message and stack frames. No vault
 * entry, key, password or file content reaches it, and nothing is sent anywhere by this class.
 */
internal object CrashGuard {
    private const val DIRECTORY = "crash"
    private const val FILE_NAME = "last-crash.txt"
    private const val MAX_CHARS = 10_000
    private const val CLIP_LABEL = "OfflineOTP crash report"

    private val lock = Any()
    @Volatile
    private var installed = false

    /**
     * Installs the process-wide handler once; every later call is a no-op.
     *
     * The earliest activity create calls this, so a crash anywhere after it — including inside the
     * unlock path this exists for — is captured, and the system crash handling still runs.
     */
    fun install(context: Context) {
        val app = try {
            context.getApplicationContext() ?: context
        } catch (_: Throwable) {
            context
        }
        synchronized(lock) {
            if (installed) return
            installed = true
        }
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try { record(app, error, "uncaught", clipboard = true) } catch (_: Throwable) { }
            if (previous != null) previous.uncaughtException(thread, error) else throw error
        }
    }

    /**
     * Stores [error] and returns what was stored; never throws, because every caller is already
     * handling a failure and must not gain a second one.
     *
     * [clipboard] is only set on the fatal path: a handled error keeps the app running, so putting
     * text on the person's clipboard behind their back would be a surprise rather than a report.
     */
    fun record(context: Context, error: Throwable, source: String, clipboard: Boolean = false): String {
        val text = describe(error, source)
        try {
            val directory = File(context.getFilesDir(), DIRECTORY)
            if (!directory.isDirectory) directory.mkdirs()
            // One small write from a process that is already going away: there is no second
            // writer and no reader until the next launch, so this keeps the crash path free of
            // the staging/rename dance that the vault's atomic file helper needs.
            File(directory, FILE_NAME).writeText(text)
        } catch (_: Throwable) {
            // Storage is best effort: losing the file must not lose the system crash handling.
        }
        if (clipboard) {
            try {
                val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                manager?.setPrimaryClip(ClipData.newPlainText(CLIP_LABEL, text))
            } catch (_: Throwable) {
                // A dying process may be refused the clipboard; the file is still there.
            }
        }
        return text
    }

    /** The stored form of [error]: origin, then the trace, bounded so one report stays pasteable. */
    fun describe(error: Throwable, source: String): String {
        val trace = try {
            error.stackTraceToString()
        } catch (_: Throwable) {
            error.toString()
        }
        return "$source\n$trace".take(MAX_CHARS)
    }
}
