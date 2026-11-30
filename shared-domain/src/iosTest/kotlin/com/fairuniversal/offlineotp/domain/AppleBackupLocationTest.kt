@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.fairuniversal.offlineotp.domain

import kotlinx.cinterop.*
import platform.Foundation.*
import kotlin.test.*

/** Real Foundation binding tests. Provider grants/stale bookmark scenarios also need device gates. */
class AppleBackupLocationTest {
    @Test fun localLocationsAndExplicitLeaseClosePreserveUrlAndDoNotNeedProviderGrants() {
        val engine = IosBackupLocation()
        val url = NSURL.fileURLWithPath(NSTemporaryDirectory(), isDirectory = true)
        val path = checkNotNull(url.path)
        val lease = engine.lease(url)
        try {
            val local = engine.destination(path, null)
            assertEquals(path, local.path, "Local directory URL round-trip must preserve its path")
            assertEquals("file", local.scheme, "Local destination must retain the file scheme")
            val optionalBookmark = engine.bookmark(url)
            if (optionalBookmark != null) {
                try { assertEquals(checkNotNull(url.URLByResolvingSymlinksInPath?.path),
                    checkNotNull(engine.destination(path, optionalBookmark).URLByResolvingSymlinksInPath?.path),
                    "Security-scoped bookmark must preserve the directory path") }
                finally { optionalBookmark.fill(0) }
            }
        } finally { lease.close(); lease.close() }
    }
    @Test fun resolvingARealBookmarkAndInvalidBookmarkNeverSilentlyFallsBack(): Unit = memScoped {
        val url = NSURL.fileURLWithPath(NSTemporaryDirectory(), isDirectory = true)
        val error = alloc<ObjCObjectVar<NSError?>>(); error.value = null
        val data = checkNotNull(url.bookmarkDataWithOptions(NSURLBookmarkCreationMinimalBookmark,
            includingResourceValuesForKeys = null, relativeToURL = null, error = error.ptr))
        val bytes = checkNotNull(data.bytes).reinterpret<ByteVar>().readBytes(data.length.toInt())
        try {
            val engine = IosBackupLocation()
            // A bookmarked URL takes precedence over an unrelated stored path.
            assertEquals(checkNotNull(url.URLByResolvingSymlinksInPath?.path),
                checkNotNull(engine.destination("/unrelated-fallback", bytes).URLByResolvingSymlinksInPath?.path),
                "Minimal bookmark must resolve the original directory, not the fallback")
            assertFails("Malformed bookmark must not fall back") { engine.destination("/unrelated-fallback", byteArrayOf(1, 2, 3)) }
            assertFails("Empty bookmark must not fall back") { engine.destination("/unrelated-fallback", byteArrayOf()) }
            assertFails("Relative directory must be rejected") { engine.destination("relative", null) }
            assertFails("Non-file lease must be rejected") { engine.lease(checkNotNull(NSURL.URLWithString("https://example.invalid/"))) }
        } finally { bytes.fill(0) }
    }
}
