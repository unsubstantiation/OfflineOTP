package com.fairuniversal.offlineotp.ui.portable

/** Shared one-shot capture state; platform hosts own permission and camera effects. */
class QrCaptureLifecycle {
    private enum class Phase { IDLE, REQUESTING, SCANNING, CLOSED }
    private var phase = Phase.IDLE
    val closed: Boolean get() = phase == Phase.CLOSED

    fun begin(): Boolean {
        if (phase != Phase.IDLE) return false
        phase = Phase.REQUESTING
        return true
    }

    fun beginScanning(): Boolean {
        if (phase != Phase.REQUESTING) return false
        phase = Phase.SCANNING
        return true
    }

    fun pauseScanning() {
        if (phase == Phase.SCANNING) phase = Phase.REQUESTING
    }

    fun finish(): Boolean {
        if (phase != Phase.REQUESTING && phase != Phase.SCANNING) return false
        phase = Phase.CLOSED
        return true
    }

    fun cancel() { phase = Phase.CLOSED }
}
