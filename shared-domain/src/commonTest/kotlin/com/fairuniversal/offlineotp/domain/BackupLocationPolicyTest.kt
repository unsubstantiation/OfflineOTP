package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class BackupLocationPolicyTest {
    @Test fun pathsAreAbsoluteBoundedUtf8AndContainNoNul() {
        for (path in listOf("/", "/local/folder", "/โฟลเดอร์", "/" + "a".repeat(4095))) assertTrue(BackupLocationPolicy.validPath(path))
        for (path in listOf("", "relative", "file:///local", "/bad\u0000path", "/" + "a".repeat(4096), "/" + "🔒".repeat(1024))) {
            assertFalse(BackupLocationPolicy.validPath(path))
        }
    }
    @Test fun presentEmptyOrOversizedBookmarksCannotBecomePathFallback() {
        assertTrue(BackupLocationPolicy.canResolve("/local", null))
        assertTrue(BackupLocationPolicy.canResolve("/local", 1))
        assertTrue(BackupLocationPolicy.canResolve("/local", 32768))
        for (size in listOf(-1, 0, 32769, Int.MAX_VALUE)) assertFalse(BackupLocationPolicy.canResolve("/local", size))
        assertFalse(BackupLocationPolicy.canResolve("relative", 1))
    }
    @Test fun grantedAccessIsStoppedOnlyOnceAndDeniedStartsNeverStop() {
        val granted = SecurityScopeRelease(true)
        assertTrue(granted.takeStop()); assertFalse(granted.takeStop()); assertFalse(granted.takeStop())
        val local = SecurityScopeRelease(false)
        assertFalse(local.takeStop()); assertFalse(local.takeStop())
        assertEquals("SecurityScopeRelease(redacted)", granted.toString())
    }
}
