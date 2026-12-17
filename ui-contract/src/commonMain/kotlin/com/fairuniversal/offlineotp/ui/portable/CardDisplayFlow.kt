package com.fairuniversal.offlineotp.ui.portable

/** Typed native preference I/O; no form or completion decisions. */
interface CardDisplayPort {
    fun generation(): Long
    fun authorized(): Boolean
    fun persist(selection: PortableCardDisplaySelection): Boolean
}

/** Map-shaped boundary for the portable controller, including Kotlin/Native hosts. */
interface CardDisplayWritePort {
    fun generation(): Long
    fun authorized(): Boolean
    fun persist(values: Map<String, String>): Boolean
}

/** Same execution owner for typed native forms and the portable route. */
object CardDisplaySubmission {
    fun submit(controller: PortableVaultController, port: CardDisplayWritePort): PortablePreferenceCompletion {
        val request = controller.beginPreferences(port.generation(), port.authorized(), false)
            ?: return PortablePreferenceCompletion(false, false, controller.submitError, false, false, false)
        // Authorization callbacks may synchronously replace or close the form. Recheck ownership
        // immediately before dispatch; the native port must still guard the actual atomic write.
        val admitted = port.authorized() && request.generation == port.generation() && controller.ownsSubmission(request)
        val saved = if (admitted && request.operation == "cardLayout") {
            try { port.persist(request.values) } catch (_: Exception) { false }
        } else false
        val live = port.authorized() && request.generation == port.generation() && controller.ownsSubmission(request)
        return controller.completePreferences(request, if (saved) "saved" else "failed", 0,
            port.generation(), live)
    }
}

/** One field vocabulary for native typed snapshots and the portable preference operation. */
object CardDisplayFields {
    fun storedLayout(raw: String?): String = PortableCardLayout.values()
        .firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }?.name
        ?: PortableCardDisplayDefaults.layout.name

    fun storedLabelDisplay(raw: String?): String = PortableLabelDisplay.values()
        .firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }?.name
        ?: PortableCardDisplayDefaults.labelDisplay.name

    /** Native hosts retain their own storage, but interpret stored display values identically. */
    fun storedTapMode(raw: String?, fallback: String): String =
        PortableTapMode.fromName(raw, PortableTapMode.fromName(fallback)).name

    /** Null means a malformed form value; specialized stored gestures survive an ordinary COPY. */
    fun storedTapToken(chosen: String, existing: String?): String? =
        PortableTapMode.values().firstOrNull { it.name == chosen }?.let {
            PortableTapMode.storeToken(it, existing)
        }

    fun storedGroupSize(value: Int): Int = PortableCodeFormat.normalizeGroupSize(value)

    fun values(selection: PortableCardDisplaySelection): Map<String, String> = with(selection) {
        mapOf("layout" to layout.name, "hideIssuer" to hideIssuer.toString(),
            "showPreviousToken" to showPreviousToken.toString(), "tokenGroupSize" to (tokenGroupSize ?: 3).toString(),
            "showIndividualTimeouts" to showIndividualCountdowns.toString(), "labelDisplay" to labelDisplay.name,
            "showThumbnails" to showThumbnails.toString(), "labelSizeSp" to labelSizeSp.toString(),
            "highlightToken" to highlightExpiringTokens.toString(), "tapSingle" to tapSingle.name,
            "tapDouble" to tapDouble.name, "hideGlobalTimeout" to hideGlobalTimeout.toString(),
            "tapToRevealTimeoutSeconds" to tapToRevealTimeoutSeconds.toString(),
            "thumbnailSizeDp" to thumbnailSizeDp.toString(), "focusSearchOnStart" to focusSearchOnStart.toString())
    }

    fun valid(selection: PortableCardDisplaySelection, allowDefaultGrouping: Boolean): Boolean =
        (selection.tokenGroupSize != null || allowDefaultGrouping) &&
            VaultPreferenceSurfaces().cardChanges(values(selection)) != null
}

/** Dialog-owned admission, validation, retry and single-use save completion. */
class CardDisplayFlow(
    private val port: CardDisplayPort,
    val current: PortableCardDisplaySelection,
    val allowDefaultGrouping: Boolean = false,
    val minimizeOnCopySupported: Boolean = false,
    private val strings: VaultControllerStrings = VaultHostWording.controller
) {
    private val generation = port.generation()
    private val controller = PortableVaultController().also {
        it.strings = strings
        it.open("cardLayout", generation, false)
    }
    private var closed = false
    var submitting: Boolean = false
        private set
    var error: String = ""
        private set
    var selection: PortableCardDisplaySelection = current
        private set
    val failed: Boolean get() = error.isNotEmpty()

    private fun live(): Boolean = port.authorized() && !closed && port.generation() == generation

    fun submit(value: PortableCardDisplaySelection): Boolean {
        if (closed || submitting || !live()) return false
        selection = if (minimizeOnCopySupported) value else value.copy(minimizeOnCopy = current.minimizeOnCopy)
        if (!CardDisplayFields.valid(selection, allowDefaultGrouping)) {
            error = strings.cardDisplayInvalid
            return false
        }
        submitting = true
        error = ""
        CardDisplayFields.values(selection).forEach { (key, value) -> controller.change(key, value, true, false) }
        val result = CardDisplaySubmission.submit(controller, object : CardDisplayWritePort {
            override fun generation() = port.generation()
            override fun authorized() = live()
            override fun persist(values: Map<String, String>) = port.persist(selection)
        })
        submitting = false
        error = result.message.takeUnless { result.closeSurface }.orEmpty()
        if (result.closeSurface) closed = true
        return result.closeSurface
    }

    fun close() { closed = true; controller.close() }
}
