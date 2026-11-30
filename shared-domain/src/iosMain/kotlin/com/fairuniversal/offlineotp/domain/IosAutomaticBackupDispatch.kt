@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import platform.Foundation.*
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create
import platform.darwin.dispatch_queue_attr_make_with_qos_class
// QoS constants are declared by POSIX pthread headers; dispatch functions live in darwin.
import platform.posix.QOS_CLASS_UTILITY

/** OS execution capabilities only. Session/runtime policy decides when to queue, fire or revoke. */
class IosAutomaticBackupTimer internal constructor(private var timer: NSTimer?) : AutomaticBackupTimer {
    override fun cancel() { timer?.invalidate(); timer = null }
    override fun toString() = "IosAutomaticBackupTimer(redacted)"
}

class IosAutomaticBackupDispatch {
    fun enqueue(action: () -> Unit) { dispatch_async(worker) { action() } }
    fun onMain(action: () -> Unit) { dispatch_async(dispatch_get_main_queue()) { action() } }
    /** Called on the main presentation executor; does not create a background/unlocked-vault job. */
    fun schedule(delaySeconds: Double, action: () -> Unit): IosAutomaticBackupTimer {
        require(delaySeconds.isFinite() && delaySeconds > 0)
        return IosAutomaticBackupTimer(NSTimer.scheduledTimerWithTimeInterval(delaySeconds, repeats = false, block = { _ -> action() }))
    }
    private companion object {
        val worker = dispatch_queue_create("OfflineOTP.automatic-backup", dispatch_queue_attr_make_with_qos_class(null, QOS_CLASS_UTILITY, 0))
    }
    override fun toString() = "IosAutomaticBackupDispatch(redacted)"
}
