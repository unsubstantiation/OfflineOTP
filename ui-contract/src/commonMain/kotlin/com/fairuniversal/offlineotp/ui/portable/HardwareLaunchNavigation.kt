package com.fairuniversal.offlineotp.ui.portable

enum class HardwareLaunchRoute { ENROLL, REMOVE, COPY, OATH, PLATFORM_ENROLL, PLATFORM_REMOVE }

interface HardwareLaunchPort {
    fun generation(): Long
    fun authorized(): Boolean
    fun activeRoutes(): Set<HardwareLaunchRoute>
    fun transferActive(): Boolean
    fun retireForms(): Boolean
}

/** Hardware operations are mutually exclusive and cannot overlap a transfer disclosure/worker.
 * Native adapters report occupancy and execute transport/window effects; this owner selects admission
 * and the retire-before-open sequence. UI-executor confined; never holds PINs, keys or device handles.
 */
class HardwareLaunchNavigation(private val port: HardwareLaunchPort) {
    private var closed = false
    private var launching: HardwareLaunchRoute? = null

    val occupied: Boolean get() = launching != null || port.activeRoutes().isNotEmpty()

    fun launch(route: HardwareLaunchRoute, open: () -> Unit): Boolean {
        if (closed || launching != null) return false
        launching = route
        try {
            val generation = port.generation()
            fun current(): Boolean = !closed && port.authorized() && port.generation() == generation && !closed
            fun idle(): Boolean = port.activeRoutes().isEmpty() && !port.transferActive()
            if (!current() || !idle() || !current()) return false
            if (!port.retireForms() || !idle() || !current()) return false
            open()
            return true
        } finally { launching = null }
    }

    fun close() { closed = true }
}
