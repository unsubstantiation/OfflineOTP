package com.fairuniversal.offlineotp.domain

/** Apple location metadata bounds. A bookmark is an opaque capability, never a parsed path.
 * A present invalid/stale bookmark MUST fail rather than silently fall back to a stored path.
 */
object BackupLocationPolicy {
    const val MAX_BOOKMARK_BYTES = 32768
    fun validPath(path: String): Boolean = path.startsWith('/') && '\u0000' !in path &&
        path.length <= 4096 && EntryDocumentCodec.utf8Size(path) <= 4096
    fun validBookmark(size: Int): Boolean = size in 1..MAX_BOOKMARK_BYTES
    fun canResolve(path: String, bookmarkBytes: Int?): Boolean = validPath(path) &&
        (bookmarkBytes == null || validBookmark(bookmarkBytes))
}

/** Serialized by the owning native lock. A denied start is normal for app-local URLs and must not
 * result in an unmatched stop. A successful grant is balanced at most once by explicit close.
 */
class SecurityScopeRelease(private var granted: Boolean) {
    fun takeStop(): Boolean {
        val shouldStop = granted
        granted = false
        return shouldStop
    }
    override fun toString() = "SecurityScopeRelease(redacted)"
}
