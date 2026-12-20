package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.OperationLock
import java.util.concurrent.locks.ReentrantLock

/**
 * The JVM lock both clients hand to [com.fairuniversal.offlineotp.domain.OperationHandoff].
 *
 * Android and the desktop client share `:jvm-adapters`, so the handoff is locked the same way on both; the
 * Apple clients supply their own adapter over a `Mutex`, which is why the interface lives in
 * `:shared-domain` rather than here.
 */
class JvmOperationLock : OperationLock {
    private val native = ReentrantLock()

    override fun lock() = native.lock()
    override fun unlock() = native.unlock()
}
