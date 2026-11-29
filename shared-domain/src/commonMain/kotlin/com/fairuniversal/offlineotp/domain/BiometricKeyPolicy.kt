package com.fairuniversal.offlineotp.domain

enum class BiometricFailure { UNAVAILABLE, NOT_ENROLLED, CANCELLED, LOCKED_OUT, FAILED, MISSING }
enum class BiometricSensor { FACE, TOUCH, OPTIC, OTHER }
enum class BiometricDeviceState { AVAILABLE, NOT_ENROLLED, UNAVAILABLE }
class BiometricDevice(val sensor: BiometricSensor, val state: BiometricDeviceState)
/** Single-use owned transfer; the receiving adapter must destroy even if the session went stale. */
class BiometricKeyDelivery internal constructor(key: ByteArray?, val failure: BiometricFailure?) {
    private var bytes = key
    fun keyBytes(): ByteArray? = bytes?.copyOf()
    fun destroy() { bytes?.fill(0); bytes = null }
    override fun toString() = "BiometricKeyDelivery(redacted)"
}
object BiometricKeyPolicy {
    const val SERVICE = "com.fairuniversal.offlineotp.vault-key"
    fun validAccount(account: String): Boolean = account.isNotEmpty() && account.length <= 1024 && '\u0000' !in account
    fun validKey(bytes: Int): Boolean = bytes == 16 || bytes == 24 || bytes == 32
    /** Apple LAError codes, kept separate from OSStatus and never presented verbatim. */
    fun authenticationError(code: Long?): BiometricFailure = when (code) {
        -2L, -3L, -4L, -9L -> BiometricFailure.CANCELLED
        -7L -> BiometricFailure.NOT_ENROLLED
        -8L -> BiometricFailure.LOCKED_OUT
        -6L, -5L -> BiometricFailure.UNAVAILABLE
        else -> BiometricFailure.FAILED
    }
    fun readStatus(status: Int): BiometricFailure? = when (status) {
        0 -> null
        -25300, -25293, -25308 -> BiometricFailure.MISSING
        else -> BiometricFailure.FAILED
    }
    fun delivery(key: ByteArray?, failure: BiometricFailure?): BiometricKeyDelivery {
        if (failure != null) return BiometricKeyDelivery(null, failure)
        if (key == null || !validKey(key.size)) return BiometricKeyDelivery(null, BiometricFailure.MISSING)
        return BiometricKeyDelivery(key.copyOf(), null)
    }
}
