package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.RestoreFailure
import kotlin.test.*

class FirstRunRestoreExecutionTest {
    private class Port : FirstRunRestoreExecutionPort {
        var epoch = 1L
        var allowed = true
        var empty = true
        var decoded: FirstRunRestoreDecoded? = FirstRunRestoreDecoded(2, true)
        var saved = true
        var installs = 0
        var releases = 0
        var onDecode: () -> Unit = {}
        override fun generation() = epoch
        override fun permitted() = allowed
        override fun destinationEmpty() = empty
        override fun decode(): FirstRunRestoreDecoded? { onDecode(); return decoded }
        override fun install(): Boolean { installs++; return saved }
        override fun releaseDecoded() { releases++ }
    }
    @Test fun validFirstRunIncludingEmptyBackupsInstallsOnceAndReleasesPayload() {
        for (count in listOf(0, 2)) {
            val port = Port().apply { decoded = FirstRunRestoreDecoded(count, true) }
            val executor = FirstRunRestoreExecution()
            val result = executor.execute(port)
            assertTrue(result.installed)
            assertTrue(result.installStarted)
            assertNull(result.failure)
            assertEquals(1, port.installs)
            assertEquals(1, port.releases)
            assertFalse(executor.execute(port).installed)
            assertEquals(1, port.installs)
            assertEquals(1, port.releases)
        }
    }
    @Test fun invalidOrDuplicateBackupsNeverReachNativeStorage() {
        for (decoded in listOf(null, FirstRunRestoreDecoded(-1, true), FirstRunRestoreDecoded(2001, true), FirstRunRestoreDecoded(2, false))) {
            val port = Port().apply { this.decoded = decoded }
            val result = FirstRunRestoreExecution().execute(port)
            assertFalse(result.installed)
            assertFalse(result.installStarted)
            assertEquals(0, port.installs)
            assertEquals(1, port.releases)
        }
    }
    @Test fun authorityAndDestinationAreRecheckedAfterNativeDecode() {
        for (revoke in listOf<(Port) -> Unit>({ it.epoch++ }, { it.allowed = false }, { it.empty = false })) {
            val port = Port().apply { onDecode = { revoke(this) } }
            val result = FirstRunRestoreExecution().execute(port)
            assertEquals(RestoreFailure.STALE, result.failure)
            assertEquals(0, port.installs)
            assertEquals(1, port.releases)
        }
    }
    @Test fun nativeFailureAndCallbackReentryCannotRetryInstallation() {
        val executor = FirstRunRestoreExecution()
        val port = Port().apply { saved = false }
        port.onDecode = { assertEquals(RestoreFailure.STALE, executor.execute(port).failure) }
        val result = executor.execute(port)
        assertFalse(result.installed)
        assertTrue(result.installStarted)
        assertEquals(RestoreFailure.STORAGE, result.failure)
        assertEquals(1, port.installs)
        assertEquals(1, port.releases)
    }
    @Test fun throwingDecodeReleasesAnyPartiallyOwnedPayload() {
        val port = Port().apply { onDecode = { throw IllegalStateException("decode") } }
        val result = FirstRunRestoreExecution().execute(port)
        assertEquals(RestoreFailure.READ, result.failure)
        assertEquals(0, port.installs)
        assertEquals(1, port.releases)
    }
}
