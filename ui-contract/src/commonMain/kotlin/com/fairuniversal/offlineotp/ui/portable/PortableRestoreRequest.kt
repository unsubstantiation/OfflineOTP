package com.fairuniversal.offlineotp.ui.portable

/** Preview consumes credentials; confirmation only consumes a previously decoded capability ticket. */
class PortableRestorePreviewRequest internal constructor(val format: String, val variant: String, password: String,
    generation: Long) : PortableSubmitRequest("restore", generation) {
    private var password: String? = password
    fun takePassword(): String? = password.also { password = null }
    internal override fun discard() { password = null }
}
class PortableRestoreRequest internal constructor(val replace: Boolean, val format: String, val variant: String,
    generation: Long) : PortableSubmitRequest("restore", generation)
class PortableRestoreCompletion(val accepted: Boolean, val closeSurface: Boolean, val message: String,
    val clearFile: Boolean, val discardPreview: Boolean)
