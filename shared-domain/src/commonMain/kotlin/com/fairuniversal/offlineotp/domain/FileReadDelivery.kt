package com.fairuniversal.offlineotp.domain

/** One read's revocable byte ownership. Native caller must serialize these methods with its lock.
 * Offer transfers ownership even on rejection; take transfers it to a synchronous consumer.
 */
class FileReadDelivery(private val maxBytes: Int) {
    private var finished = false
    private var offered = false
    private var result: ByteArray? = null
    init { require(maxBytes in 1..EntryDocumentCodec.MAX_BYTES) }
    val active: Boolean get() = !finished
    fun offer(bytes: ByteArray?): Boolean {
        if (finished || offered) { bytes?.fill(0); return false }
        offered = true
        result = bytes?.takeIf { it.isNotEmpty() && it.size <= maxBytes }
        if (result == null) bytes?.fill(0)
        return true
    }
    fun take(): ByteArray? {
        if (finished || !offered) return null
        finished = true
        val bytes = result; result = null
        return bytes
    }
    fun cancel() { finished = true; result?.fill(0); result = null }
    override fun toString() = "FileReadDelivery(redacted)"
}
