package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.domain.PasswordEntryCodec

/**
 * Turns imported password entries back into a browser CSV.
 *
 * The browser import keeps every source column (see [PasswordMaterial]) precisely so an entry can
 * be written back out in the file's own dialect. Chrome, Firefox and Safari disagree about the
 * header of that dialect, though, so what can be written back is narrower than what can be read:
 * this object only understands the headers it knows it round-trips.
 *
 * An entry that came from a SSHBoss export or any other import carries
 * the same [PasswordMaterial] payload but a column set no browser understands, and exporting it as
 * a browser CSV would hand the user a file that silently drops columns. Those entries are reported
 * as [Support.NONE] instead, and the client offers the SSHBoss/Thunderbird export instead.
 *
 * Callers must protect the returned bytes: they are a plaintext password export.
 */
object PasswordCsvExport {

    /** Which browser dialect a stored column set belongs to, and whether it can be written back. */
    enum class Dialect { CHROME, FIREFOX, SAFARI }

    sealed class Support {
        /** The entry's columns form a complete, known browser dialect. */
        class Exportable(val dialect: Dialect) : Support() {
            override fun toString(): String = "PasswordCsvExport.Support.Exportable($dialect)"
        }
        /** The entry has password material, but no known browser writes these columns. */
        object Foreign : Support() {
            override fun toString(): String = "PasswordCsvExport.Support.Foreign"
        }
        /** The entry carries no password material at all (OTP, note, archive, email…). */
        object NotPassword : Support() {
            override fun toString(): String = "PasswordCsvExport.Support.NotPassword"
        }
    }

    /** Contract for the common URL/username/password form, shared by all JVM hosts. */
    @JvmStatic
    fun supportsCommonEdit(entry: Entry): Boolean {
        if (!entry.isPassword()) return false
        return com.fairuniversal.offlineotp.domain.BrowserCsvPolicy().commonEdit(entry.getPasswordFields().columns())
    }

    /** Human-readable name of a dialect, used for the export warning and the file extension. */
    @JvmStatic
    fun browserName(dialect: Dialect): String = when (dialect) {
        Dialect.CHROME -> "Chrome"
        Dialect.FIREFOX -> "Firefox"
        Dialect.SAFARI -> "Safari"
    }

    /**
     * Decides whether [entry] can be exported as a browser CSV. The result depends only on the
     * stored columns, so an entry imported from Chrome stays a Chrome CSV even after its password
     * is edited here — the header is what identifies the dialect, not the file it came from.
     */
    @JvmStatic
    fun support(entry: Entry): Support {
        if (!entry.isPassword()) return Support.NotPassword
        val fields = try {
            entry.getPasswordFields()
        } catch (_: IllegalArgumentException) {
            // A PASSWORD entry always validates, so a payload that will not decode is not something
            // a browser could have written either.
            return Support.Foreign
        } catch (_: IllegalStateException) {
            return Support.Foreign
        }
        val dialect = com.fairuniversal.offlineotp.domain.BrowserCsvPolicy().dialect(fields.columns())
            ?: return Support.Foreign
        return Support.Exportable(Dialect.valueOf(dialect))
    }

    /**
     * Writes the given entries as one CSV in [dialect]'s header. The entries' own header is kept when
     * they all share one of that dialect; otherwise the dialect's complete header is used.
     *
     * @param entries password entries; each must report [Support.Exportable].
     */
    @JvmStatic
    fun exportCsv(entries: List<Entry>, dialect: Dialect): ByteArray =
        requireNotNull(PasswordEntryCodec().exportCsv(VaultJson.entriesToString(entries), dialect.name)) {
            "Only browser-imported password entries can be exported as a browser CSV"
        }
}
