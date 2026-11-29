@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import kotlinx.cinterop.*
import platform.Foundation.*

/** Explicit capability lifetime. Swift's temporary owner calls close on deinit; detached backup work
 * retains that owner until the coordinated write completes. No Kotlin GC-finalizer timing dependency.
 * A false start is allowed for app-local URLs, exactly as in the previous native implementation.
 */
class IosSecurityScopedLease internal constructor(private val url: NSURL) {
    private val lock = NSLock()
    private val release: SecurityScopeRelease
    init {
        require(url.scheme == "file" && BackupLocationPolicy.validPath(checkNotNull(url.path)))
        release = SecurityScopeRelease(url.startAccessingSecurityScopedResource())
    }
    fun close() {
        lock.lock()
        try { if (release.takeStop()) url.stopAccessingSecurityScopedResource() }
        finally { lock.unlock() }
    }
    override fun toString() = "IosSecurityScopedLease(redacted)"
}

/** Bookmark creation/resolution is Apple service execution, not Swift URL or JSON policy.
 * Return the resolved NSURL itself: rebuilding it from its path would discard the provider grant.
 */
class IosBackupLocation {
    @Throws(Exception::class)
    fun lease(url: NSURL): IosSecurityScopedLease = IosSecurityScopedLease(url)
    @Throws(Exception::class)
    fun bookmark(url: NSURL): ByteArray? {
        require(url.scheme == "file" && BackupLocationPolicy.validPath(checkNotNull(url.path)))
        val granted = url.startAccessingSecurityScopedResource()
        try {
            if (!granted) return null
            return memScoped {
                val error = alloc<ObjCObjectVar<NSError?>>(); error.value = null
                val data = checkNotNull(url.bookmarkDataWithOptions(NSURLBookmarkCreationMinimalBookmark,
                    includingResourceValuesForKeys = null, relativeToURL = null, error = error.ptr))
                require(data.length <= BackupLocationPolicy.MAX_BOOKMARK_BYTES.toULong() && data.length > 0uL)
                checkNotNull(data.bytes).reinterpret<ByteVar>().readBytes(data.length.toInt())
            }
        } finally { if (granted) url.stopAccessingSecurityScopedResource() }
    }
    @Throws(Exception::class)
    fun destination(path: String, bookmark: ByteArray?): NSURL {
        require(BackupLocationPolicy.canResolve(path, bookmark?.size))
        if (bookmark == null) return NSURL.fileURLWithPath(path, isDirectory = true)
        return bookmark.usePinned { pinned ->
            val data = NSData.create(bytes = pinned.addressOf(0), length = bookmark.size.convert())
            memScoped {
                val stale = alloc<BooleanVar>(); stale.value = false
                val error = alloc<ObjCObjectVar<NSError?>>(); error.value = null
                val url = checkNotNull(NSURL.URLByResolvingBookmarkData(data, options = NSURLBookmarkResolutionWithoutUI,
                    relativeToURL = null, bookmarkDataIsStale = stale.ptr, error = error.ptr))
                require(!stale.value && url.scheme == "file" && BackupLocationPolicy.validPath(checkNotNull(url.path)))
                url
            }
        }
    }
    override fun toString() = "IosBackupLocation(redacted)"
}
