package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.OtpTiming

/**
 * Toolkit-free presentation values for the shared production renderer and Apple host bridge.
 *
 * JVM entry projections are adapters in `:ui-model/jvmHostMain`, not portable UI dependencies.
 * Both JVM and Apple adapters feed the engine-free VaultCardContent contract. Legacy bridge values
 * here contain strings, numbers and booleans only; no engine type enters the Compose framework.
 */

/** One vault card. [index] is an index into the host's live entry array, never a row position. */
data class PortableCard(
    val index: Int,
    val title: String,
    val subtitle: String,
    val concealedTitle: String,
    val code: String,
    val previousCode: String,
    val metadata: String,
    val secondsLeft: Int,
    val revealed: Boolean,
    val canStep: Boolean,
    val hasCode: Boolean,
    val mark: String,
    val tags: List<String>,
    val canReorder: Boolean = false,
    val canCopy: Boolean = hasCode,
    val canCopyAccount: Boolean = false,
    val canCopyPassword: Boolean = false,
    val detailLabel: String = "",
    val revealedContent: String = "",
    val isNote: Boolean = false,
    val pinRequired: Boolean = false,
    val periodSeconds: Int = OtpTiming.PERIOD_SECONDS,
    val showCountdown: Boolean = true,
    val counterLabel: String = "",
    val isEmail: Boolean = false,
    /** Opaque identity supplied by native owners, stable across display reordering. */
    val stableId: Long = index.toLong(),
    /**
     * An OTP row (TOTP, HOTP, mOTP or Steam), whether or not a code is available yet. The card needs
     * this to keep its code row when there is nothing to mask yet; declared last so every existing
     * positional construction still lines up.
     */
    val isOtp: Boolean = false
) {
    constructor(
        index: Int,
        title: String,
        subtitle: String,
        concealedTitle: String,
        code: String,
        previousCode: String,
        metadata: String,
        secondsLeft: Int,
        revealed: Boolean,
        canStep: Boolean,
        hasCode: Boolean,
        mark: String,
        tags: List<String>,
        canReorder: Boolean,
        canCopy: Boolean,
        canCopyAccount: Boolean,
        canCopyPassword: Boolean,
        detailLabel: String,
        revealedContent: String,
        isNote: Boolean,
        pinRequired: Boolean,
        /** Declared last so every existing positional construction still lines up. */
        isOtp: Boolean = false
    ) : this(
        index = index,
        title = title,
        subtitle = subtitle,
        concealedTitle = concealedTitle,
        code = code,
        previousCode = previousCode,
        metadata = metadata,
        secondsLeft = secondsLeft,
        revealed = revealed,
        canStep = canStep,
        hasCode = hasCode,
        mark = mark,
        tags = tags,
        canReorder = canReorder,
        canCopy = canCopy,
        canCopyAccount = canCopyAccount,
        canCopyPassword = canCopyPassword,
        detailLabel = detailLabel,
        revealedContent = revealedContent,
        isNote = isNote,
        isOtp = isOtp,
        pinRequired = pinRequired,
        periodSeconds = OtpTiming.PERIOD_SECONDS,
        showCountdown = true,
        counterLabel = "",
        isEmail = false
    )

    /** The name shown while the row is concealed, never the hidden label. */
    fun visibleTitle(hideIssuer: Boolean): String =
        if (revealed || !hideIssuer) title else concealedTitle

    /** Brand thumbnail name or tile seed while visible; falls back to [concealedTitle] when issuer hiding is active. */
    fun visibleMark(hideIssuer: Boolean): String =
        if (revealed || !hideIssuer) mark else concealedTitle

    /** A displayed code is never guessed from a hidden entry. */
    fun visibleCode(): String = if (revealed && hasCode) code else ""

    /** Connection/detail summary is disclosed only while the card is revealed. */
    fun visibleDetailLabel(): String = if (revealed) detailLabel else ""

    /** Revealed body (note text, SSH public key, password URL, email address) is hidden until revealed. */
    fun visibleRevealedContent(): String = if (revealed) revealedContent else ""

    /**
     * Whether the row is inside the rollover warning window the whole vault shares
     * ([OtpTiming.EXPIRY_WARNING_SECONDS], 8 s). This used to be its own 5-second window, so an
     * iPhone card turned red three seconds after the phone's and the desktop's.
     */
    val isExpiring: Boolean
        get() = hasCode && secondsLeft in 1..OtpTiming.EXPIRY_WARNING_SECONDS

    /** Normalized countdown arc fraction for time-based OTP cards (`0f` when hidden or counter-based). */
    val countdownProgress: Float
        get() {
            if (!hasCode || secondsLeft <= 0) return 0f
            val step = if (metadata.startsWith("MOTP")) OtpTiming.MOTP_STEP_SECONDS else maxOf(periodSeconds.coerceAtLeast(1), secondsLeft)
            return (secondsLeft.toFloat() / step.toFloat()).coerceIn(0f, 1f)
        }

    /** Non-default rollover interval summary matching `:ui-model`'s custom-period card label. */
    val customPeriodLabel: String
        get() = if (revealed && hasCode && periodSeconds > 0 && periodSeconds != OtpTiming.PERIOD_SECONDS && !metadata.startsWith("MOTP")) {
            "${periodSeconds}s period"
        } else {
            ""
        }

    /** Redacts secret-bearing strings from diagnostic logs and assertion failures. */
    override fun toString(): String =
        "PortableCard(index=$index, revealed=$revealed, hasCode=$hasCode, pinRequired=$pinRequired)"
}

/** A tab or tag chip. Counts are supplied by the host so the model never re-derives them. */
data class PortableChip(
    val label: String,
    val count: Int,
    val selected: Boolean
)

/** The unlocked vault screen: everything a host has already decided, ready to draw. */
data class PortableVaultState(
    val tabs: List<PortableChip>,
    val query: String,
    val tags: List<PortableChip>,
    val includeUntagged: Boolean,
    val tagFunctionality: String = "OR",
    val cards: List<PortableCard>,
    val sortLabel: String,
    val toast: String,
    val hiddenTitleEnabled: Boolean = false,
    val countLabel: String = "",
    val sortOptions: List<PortableChip> = emptyList(),
    val labelDisplayName: String = "TRUNCATE",
    val showThumbnails: Boolean = true,
    val labelSizeSp: Int = 0,
    val highlightExpiringTokens: Boolean = true,
    val tapSingleName: String = "REVEAL",
    val tapDoubleName: String = "NOTHING",
    val globalProgress: Float = 0f,
    val globalExpiring: Boolean = false,
    val hideGlobalTimeout: Boolean = false,
    val customThumbnailSizeDp: Int = 0,
    val focusSearchOnStart: Boolean = false,
    val toolGroups: List<PortableToolGroup> = emptyList(),
    /** The words the empty state shows. A host assigns its own value to translate them. */
    val strings: PortableEmptyStateStrings = PortableEmptyStateStrings(),
    /**
     * How many rows in the current filter carry no tags. The page words the chip
     * ([PortableVaultWording.UNTAGGED]) and decides whether it is worth showing, so the host passes a
     * count rather than a sentence — this used to be a `PortableChip(label: "Untagged", count: -1)`.
     */
    val untaggedCount: Int = 0
) {
    val labelDisplay: PortableLabelDisplay
        get() = PortableLabelDisplay.values().firstOrNull { it.name == labelDisplayName }
            ?: PortableLabelDisplay.TRUNCATE

    val tapSingle: PortableTapMode
        get() = PortableTapMode.fromName(tapSingleName, fallback = PortableTapMode.REVEAL)

    val tapDouble: PortableTapMode
        get() = PortableTapMode.fromName(tapDoubleName, fallback = PortableTapMode.NOTHING)

    constructor(
        tabs: List<PortableChip>,
        query: String,
        tags: List<PortableChip>,
        includeUntagged: Boolean,
        tagFunctionality: String,
        cards: List<PortableCard>,
        sortLabel: String,
        toast: String,
        hiddenTitleEnabled: Boolean,
        countLabel: String,
        sortOptions: List<PortableChip>,
        labelDisplayName: String,
        showThumbnails: Boolean,
        labelSizeSp: Int,
        highlightExpiringTokens: Boolean,
        tapSingleName: String,
        tapDoubleName: String,
        globalProgress: Float,
        globalExpiring: Boolean,
        hideGlobalTimeout: Boolean,
        customThumbnailSizeDp: Int,
        focusSearchOnStart: Boolean
    ) : this(
        tabs = tabs,
        query = query,
        tags = tags,
        includeUntagged = includeUntagged,
        tagFunctionality = tagFunctionality,
        cards = cards,
        sortLabel = sortLabel,
        toast = toast,
        hiddenTitleEnabled = hiddenTitleEnabled,
        countLabel = countLabel,
        sortOptions = sortOptions,
        labelDisplayName = labelDisplayName,
        showThumbnails = showThumbnails,
        labelSizeSp = labelSizeSp,
        highlightExpiringTokens = highlightExpiringTokens,
        tapSingleName = tapSingleName,
        tapDoubleName = tapDoubleName,
        globalProgress = globalProgress,
        globalExpiring = globalExpiring,
        hideGlobalTimeout = hideGlobalTimeout,
        customThumbnailSizeDp = customThumbnailSizeDp,
        focusSearchOnStart = focusSearchOnStart,
        toolGroups = emptyList()
    )

    constructor(
        tabs: List<PortableChip>,
        query: String,
        tags: List<PortableChip>,
        includeUntagged: Boolean,
        tagFunctionality: String,
        cards: List<PortableCard>,
        sortLabel: String,
        toast: String,
        hiddenTitleEnabled: Boolean,
        countLabel: String,
        sortOptions: List<PortableChip>,
        labelDisplayName: String,
        showThumbnails: Boolean,
        labelSizeSp: Int,
        highlightExpiringTokens: Boolean,
        tapSingleName: String,
        tapDoubleName: String,
        globalProgress: Float,
        globalExpiring: Boolean,
        hideGlobalTimeout: Boolean
    ) : this(
        tabs = tabs,
        query = query,
        tags = tags,
        includeUntagged = includeUntagged,
        tagFunctionality = tagFunctionality,
        cards = cards,
        sortLabel = sortLabel,
        toast = toast,
        hiddenTitleEnabled = hiddenTitleEnabled,
        countLabel = countLabel,
        sortOptions = sortOptions,
        labelDisplayName = labelDisplayName,
        showThumbnails = showThumbnails,
        labelSizeSp = labelSizeSp,
        highlightExpiringTokens = highlightExpiringTokens,
        tapSingleName = tapSingleName,
        tapDoubleName = tapDoubleName,
        globalProgress = globalProgress,
        globalExpiring = globalExpiring,
        hideGlobalTimeout = hideGlobalTimeout,
        customThumbnailSizeDp = 0,
        focusSearchOnStart = false
    )

    constructor(
        tabs: List<PortableChip>,
        query: String,
        tags: List<PortableChip>,
        includeUntagged: Boolean,
        tagFunctionality: String,
        cards: List<PortableCard>,
        sortLabel: String,
        toast: String,
        hiddenTitleEnabled: Boolean,
        countLabel: String,
        sortOptions: List<PortableChip>,
        labelDisplayName: String,
        showThumbnails: Boolean,
        labelSizeSp: Int,
        highlightExpiringTokens: Boolean,
        tapSingleName: String,
        tapDoubleName: String
    ) : this(
        tabs = tabs,
        query = query,
        tags = tags,
        includeUntagged = includeUntagged,
        tagFunctionality = tagFunctionality,
        cards = cards,
        sortLabel = sortLabel,
        toast = toast,
        hiddenTitleEnabled = hiddenTitleEnabled,
        countLabel = countLabel,
        sortOptions = sortOptions,
        labelDisplayName = labelDisplayName,
        showThumbnails = showThumbnails,
        labelSizeSp = labelSizeSp,
        highlightExpiringTokens = highlightExpiringTokens,
        tapSingleName = tapSingleName,
        tapDoubleName = tapDoubleName,
        globalProgress = 0f,
        globalExpiring = false,
        hideGlobalTimeout = false
    )

    constructor(
        tabs: List<PortableChip>,
        query: String,
        tags: List<PortableChip>,
        includeUntagged: Boolean,
        tagFunctionality: String,
        cards: List<PortableCard>,
        sortLabel: String,
        toast: String,
        hiddenTitleEnabled: Boolean,
        countLabel: String
    ) : this(
        tabs = tabs,
        query = query,
        tags = tags,
        includeUntagged = includeUntagged,
        tagFunctionality = tagFunctionality,
        cards = cards,
        sortLabel = sortLabel,
        toast = toast,
        hiddenTitleEnabled = hiddenTitleEnabled,
        countLabel = countLabel,
        sortOptions = emptyList(),
        labelDisplayName = "TRUNCATE",
        showThumbnails = true,
        labelSizeSp = 0,
        highlightExpiringTokens = true,
        tapSingleName = "REVEAL",
        tapDoubleName = "NOTHING"
    )

    constructor(
        tabs: List<PortableChip>,
        query: String,
        tags: List<PortableChip>,
        includeUntagged: Boolean,
        tagFunctionality: String,
        cards: List<PortableCard>,
        sortLabel: String,
        toast: String,
        hiddenTitleEnabled: Boolean,
        countLabel: String,
        sortOptions: List<PortableChip>
    ) : this(
        tabs = tabs,
        query = query,
        tags = tags,
        includeUntagged = includeUntagged,
        tagFunctionality = tagFunctionality,
        cards = cards,
        sortLabel = sortLabel,
        toast = toast,
        hiddenTitleEnabled = hiddenTitleEnabled,
        countLabel = countLabel,
        sortOptions = sortOptions,
        labelDisplayName = "TRUNCATE",
        showThumbnails = true,
        labelSizeSp = 0,
        highlightExpiringTokens = true,
        tapSingleName = "REVEAL",
        tapDoubleName = "NOTHING"
    )

    constructor(
        tabs: List<PortableChip>,
        query: String,
        tags: List<PortableChip>,
        includeUntagged: Boolean,
        tagFunctionality: String,
        cards: List<PortableCard>,
        sortLabel: String,
        toast: String,
        hiddenTitleEnabled: Boolean,
        countLabel: String,
        sortOptions: List<PortableChip>,
        labelDisplayName: String,
        showThumbnails: Boolean
    ) : this(
        tabs = tabs,
        query = query,
        tags = tags,
        includeUntagged = includeUntagged,
        tagFunctionality = tagFunctionality,
        cards = cards,
        sortLabel = sortLabel,
        toast = toast,
        hiddenTitleEnabled = hiddenTitleEnabled,
        countLabel = countLabel,
        sortOptions = sortOptions,
        labelDisplayName = labelDisplayName,
        showThumbnails = showThumbnails,
        labelSizeSp = 0,
        highlightExpiringTokens = true,
        tapSingleName = "REVEAL",
        tapDoubleName = "NOTHING"
    )

    val hasTagFilter: Boolean
        get() = includeUntagged || tags.any { it.selected }

    val hasActiveFilter: Boolean
        get() = query.isNotEmpty() || hasTagFilter

    private val hasEntriesInAnyTab: Boolean
        get() = tabs.any { it.count > 0 }

    val emptyTitle: String
        get() = when {
            hasActiveFilter -> strings.noMatches
            hasEntriesInAnyTab -> strings.emptyTab
            else -> strings.noEntries
        }

    val emptyMessage: String
        get() = when {
            hasActiveFilter -> strings.noMatchesMessage
            hasEntriesInAnyTab -> strings.emptyTabMessage
            else -> strings.noEntriesMessage
        }

    val emptyActionLabel: String
        get() = when (tabs.firstOrNull { it.selected }?.label) {
            "Emails" -> strings.addEmailAccount
            "Passwords" -> strings.addPassword
            else -> strings.addEntry
        }

    override fun toString(): String =
        "PortableVaultState(tabs=${tabs.size}, cards=${cards.size}, hasQuery=${query.isNotEmpty()})"

    companion object {
        val EMPTY = PortableVaultState(
            tabs = emptyList(), query = "", tags = emptyList(), includeUntagged = false,
            tagFunctionality = "OR", cards = emptyList(), sortLabel = "Order", toast = ""
        )
    }
}

/** One row in a portable dialog. [key] is stable for the lifetime of the request. */
data class PortableRow(
    val key: String,
    val title: String,
    val value: String = "",
    val kind: String = KIND_BUTTON,
    val checked: Boolean = false,
    val enabled: Boolean = true,
    val detail: String = ""
) {
    companion object {
        const val KIND_BUTTON = "button"
        const val KIND_TOGGLE = "toggle"
        const val KIND_TEXT = "text"
        const val KIND_SECURE = "secure"
        const val KIND_INFO = "info"
        const val KIND_ACTION = "action"
    }
}

/** A titled group of rows. The renderer never invents a section. */
data class PortableSection(val title: String, val rows: List<PortableRow>)

/**
 * A dialog whose content is entirely host-supplied. Migration, backup, editor, detail and settings
 * surfaces share this one renderer; the host owns validation and every state change.
 */
data class PortableSurfaceState(
    val key: String,
    val title: String,
    val sections: List<PortableSection>,
    val confirmLabel: String = "Save",
    val dismissLabel: String = "Cancel",
    val showConfirm: Boolean = true,
    val message: String = "",
    val busy: Boolean = false
) {
    /** Rows the host marked as editable or actionable, in display order. */
    val interactiveRows: List<PortableRow>
        get() = sections.flatMap { it.rows }.filter {
            it.kind != PortableRow.KIND_INFO && it.enabled
        }
}

/** Label/value row for read-only detail dialogs shared across Android, Desktop and iOS. */
data class PortableDetailRow(val label: String, val value: String) {
    override fun toString(): String = "PortableDetailRow($label=<redacted>)"
}

/** Ephemeral password / archive creation and edit fields; never exposes credentials in diagnostics. */
data class PortablePasswordEditDraft(
    val url: String = "",
    val username: String = "",
    val password: String = "",
    val issuer: String = "",
    val label: String = "",
    val tags: String = "",
    val thumbnail: String = "",
    val extraFields: List<PortableEmailField> = emptyList(),
    val customColumnsMode: Boolean = false,
    val archiveMode: Boolean = false,
    val archiveSizeBytes: Int = 0,
    val note: String = ""
) {
    constructor(
        url: String,
        username: String,
        password: String,
        issuer: String,
        label: String,
        tags: String,
        thumbnail: String,
        extraFields: List<PortableEmailField>,
        customColumnsMode: Boolean,
        archiveMode: Boolean,
        archiveSizeBytes: Int
    ) : this(
        url = url,
        username = username,
        password = password,
        issuer = issuer,
        label = label,
        tags = tags,
        thumbnail = thumbnail,
        extraFields = extraFields,
        customColumnsMode = customColumnsMode,
        archiveMode = archiveMode,
        archiveSizeBytes = archiveSizeBytes,
        note = ""
    )

    fun withoutPassword(): PortablePasswordEditDraft = copy(
        password = "",
        extraFields = extraFields.map { field ->
            if (field.kind == PortableEmailField.KIND_SECRET) field.copy(value = "") else field
        }
    )
    override fun toString(): String = "PortablePasswordEditDraft(redacted)"
}

/** Ephemeral email account creation/editing draft shared across Desktop, Android and iOS. */
data class PortableEmailAccountDraft(
    val name: String = "",
    val address: String = "",
    val protocol: Int = 0,
    val incomingHost: String = "",
    val incomingPort: String = "993",
    val incomingEncryption: Int = 0,
    val incomingAuth: String = "1",
    val incomingUser: String = "",
    val incomingPassword: String = "",
    val outgoingHost: String = "",
    val outgoingPort: String = "465",
    val outgoingEncryption: Int = 0,
    val outgoingAuth: String = "1",
    val outgoingUser: String = "",
    val outgoingPassword: String = "",
    val tags: String = "",
    val thumbnail: String = ""
) {
    constructor(
        name: String,
        address: String,
        protocol: Int,
        incomingHost: String,
        incomingPort: String,
        incomingEncryption: Int,
        incomingAuth: String,
        incomingUser: String,
        incomingPassword: String,
        outgoingHost: String,
        outgoingPort: String,
        outgoingEncryption: Int,
        outgoingAuth: String,
        outgoingUser: String,
        outgoingPassword: String,
        tags: String
    ) : this(
        name = name,
        address = address,
        protocol = protocol,
        incomingHost = incomingHost,
        incomingPort = incomingPort,
        incomingEncryption = incomingEncryption,
        incomingAuth = incomingAuth,
        incomingUser = incomingUser,
        incomingPassword = incomingPassword,
        outgoingHost = outgoingHost,
        outgoingPort = outgoingPort,
        outgoingEncryption = outgoingEncryption,
        outgoingAuth = outgoingAuth,
        outgoingUser = outgoingUser,
        outgoingPassword = outgoingPassword,
        tags = tags,
        thumbnail = ""
    )

    fun withoutSecrets(): PortableEmailAccountDraft = copy(incomingPassword = "", outgoingPassword = "")
    override fun toString(): String = "PortableEmailAccountDraft(redacted)"
}

/** Ephemeral manual OTP / Note / SSH-key entry draft for native-compatible Compose editors. */
data class PortableEntryDraft(
    val kind: String = "TOTP",
    val issuer: String = "",
    val label: String = "",
    val hiddenLabel: String = "",
    val secret: String = "",
    val digits: String = "6",
    val period: String = OtpTiming.PERIOD_SECONDS.toString(),
    val counter: String = "0",
    val algorithm: String = "SHA1",
    val pin: String = "",
    val publicKey: String = "",
    val privateKey: String = "",
    val sshHost: String = "",
    val sshPort: String = "",
    val sshUsername: String = "",
    val sshPassword: String = "",
    val tags: String = "",
    val thumbnail: String = "",
    val clearHiddenLabel: Boolean = false,
    val clearPin: Boolean = false,
    val clearSshPassword: Boolean = false
) {
    fun withoutSecrets(): PortableEntryDraft =
        copy(secret = "", pin = "", hiddenLabel = "", privateKey = "", sshPassword = "")

    override fun toString(): String = "PortableEntryDraft(kind=$kind, redacted)"
}

/** Toolkit-free mirror of `PasswordImport.Mode` for `:ui-foundation`. */
enum class PortablePasswordImportMode {
    INDIVIDUAL,
    ARCHIVE
}

/** Toolkit-free mirror of `Constants.CardLayouts` for `:ui-foundation`. */
enum class PortableCardLayout {
    COMPACT,
    DEFAULT,
    FULL;

    val cardVerticalPaddingDp: Int
        get() = if (this == COMPACT) 8 else 12

    val codeBelowIdentity: Boolean
        get() = this == FULL

    val truncatedLabelMaxLines: Int
        get() = if (this == FULL) 2 else 1

    val thumbnailSizeDp: Float
        get() = when (this) {
            COMPACT -> 32f
            DEFAULT -> 40f
            FULL -> 44f
        }

    fun effectiveThumbnailSizeDp(customSizeDp: Int): Float {
        val normalized = normalizeThumbnailSizeDp(customSizeDp)
        return if (normalized > 0) normalized.toFloat() else thumbnailSizeDp
    }

    companion object {
        val THUMBNAIL_SIZE_OPTIONS: List<Int> = listOf(0, 24, 32, 40, 48, 64)

        fun normalizeThumbnailSizeDp(value: Int): Int =
            if (value <= 0) 0 else value.coerceIn(20, 96)

        fun thumbnailSizeLabel(value: Int): String {
            val normalized = normalizeThumbnailSizeDp(value)
            return if (normalized <= 0) "Default" else "$normalized dp"
        }
    }
}

/** Toolkit-free mirror of `Constants.LabelDisplay` shared across `:ui-model` and `:ui-foundation`. */
enum class PortableLabelDisplay {
    TRUNCATE,
    SCROLL,
    MULTILINE;

    val scrollLabels: Boolean
        get() = this == SCROLL

    fun labelMaxLines(layout: PortableCardLayout): Int = when (this) {
        MULTILINE -> 10
        SCROLL -> 1
        TRUNCATE -> layout.truncatedLabelMaxLines
    }
}

/** Toolkit-free mirror of portable card single/double-tap actions across Desktop and iOS. */
enum class PortableTapMode {
    NOTHING,
    REVEAL,
    COPY;

    companion object {
        val LABEL_SIZE_OPTIONS: List<Int> = listOf(0, 14, 16, 18, 20, 24)
        val REVEAL_TIMEOUT_OPTIONS: List<Int> = listOf(0, 15, 30, 60, 120)

        /**
         * The one reading of a stored label size: `0` (or a missing, negative or unreadable value)
         * means "no explicit size — use the host's default", and any other number is clamped into the
         * supported band. Every host that reads the setting goes through it; it used to be four
         * readings, two of which clamped and two of which threw an out-of-band value away, and the
         * phone clamped a stored `0` up to 12 sp first so its dialog offered a size its cards never used.
         */
        fun normalizeLabelSizeSp(value: Int): Int =
            if (value <= 0) 0 else value.coerceIn(12, 24)

        fun normalizeRevealTimeoutSeconds(value: Int): Int =
            if (value <= 0) 0 else value.coerceIn(5, 600)

        fun revealTimeoutLabel(seconds: Int): String =
            if (seconds <= 0) PortableCardStrings.current.stayVisible else "${seconds}s"

        /**
         * The one reading of a stored tap token.
         *
         * The phone stores two copy gestures this vocabulary has no name for: copying in the
         * background so the vault can step aside, and sending the code to the previously used app as
         * keystrokes. Both are a copy. Reading them as *no match* turned an imported copy-on-tap into
         * a reveal-on-tap on the other two hosts — the secret shown where the phone hides the app —
         * and made a double-tap of `SEND_KEYSTROKES` do nothing at all.
         */
        fun fromName(raw: String?, fallback: PortableTapMode = NOTHING): PortableTapMode {
            val normalized = raw?.trim()?.uppercase() ?: return fallback
            if (normalized == SPECIALIZED_COPY_BACKGROUND || normalized == SPECIALIZED_SEND_KEYSTROKES) return COPY
            return values().firstOrNull { it.name == normalized } ?: fallback
        }

        /** Stored spellings the phone uses for a copy; no other host can perform them. */
        const val SPECIALIZED_COPY_BACKGROUND = "COPY_BACKGROUND"
        const val SPECIALIZED_SEND_KEYSTROKES = "SEND_KEYSTROKES"

        /**
         * What to store after the user picks a gesture in the shared card display dialog.
         *
         * A host that cannot perform the phone's two specialised copies still has to keep their
         * spelling. Picking "copy" on the desktop is the same intent as the phone's copy-in-the-
         * background, so writing `COPY` over a stored `copy_background` would take that gesture away
         * the next time the same vault is opened on the phone. Every other choice is stored as its own
         * name. The comparison is case-insensitive without upper-casing, so no locale can rewrite a
         * token.
         */
        fun storeToken(chosen: PortableTapMode, existing: String?): String {
            val current = existing?.trim()
            val specialized = current != null && (current.equals(SPECIALIZED_COPY_BACKGROUND, ignoreCase = true) ||
                current.equals(SPECIALIZED_SEND_KEYSTROKES, ignoreCase = true))
            return if (chosen == COPY && specialized) current else chosen.name
        }
    }
}

/** Complete portable card layout and interaction configuration saved from [SharedCardLayoutDialog]. */
data class PortableCardDisplaySelection(
    val layout: PortableCardLayout,
    val hideIssuer: Boolean,
    val showPreviousToken: Boolean,
    val tokenGroupSize: Int?,
    val showIndividualCountdowns: Boolean,
    val labelDisplay: PortableLabelDisplay,
    val showThumbnails: Boolean,
    val labelSizeSp: Int,
    val highlightExpiringTokens: Boolean,
    val tapSingle: PortableTapMode,
    val tapDouble: PortableTapMode,
    val hideGlobalTimeout: Boolean = false,
    val tapToRevealTimeoutSeconds: Int = 0,
    val thumbnailSizeDp: Int = 0,
    val focusSearchOnStart: Boolean = false,
    val minimizeOnCopy: Boolean = false
) {
    constructor(
        layout: PortableCardLayout,
        hideIssuer: Boolean,
        showPreviousToken: Boolean,
        tokenGroupSize: Int?,
        showIndividualCountdowns: Boolean,
        labelDisplay: PortableLabelDisplay,
        showThumbnails: Boolean,
        labelSizeSp: Int,
        highlightExpiringTokens: Boolean,
        tapSingle: PortableTapMode,
        tapDouble: PortableTapMode,
        hideGlobalTimeout: Boolean,
        tapToRevealTimeoutSeconds: Int
    ) : this(
        layout = layout,
        hideIssuer = hideIssuer,
        showPreviousToken = showPreviousToken,
        tokenGroupSize = tokenGroupSize,
        showIndividualCountdowns = showIndividualCountdowns,
        labelDisplay = labelDisplay,
        showThumbnails = showThumbnails,
        labelSizeSp = labelSizeSp,
        highlightExpiringTokens = highlightExpiringTokens,
        tapSingle = tapSingle,
        tapDouble = tapDouble,
        hideGlobalTimeout = hideGlobalTimeout,
        tapToRevealTimeoutSeconds = tapToRevealTimeoutSeconds,
        thumbnailSizeDp = 0,
        focusSearchOnStart = false,
        minimizeOnCopy = false
    )

    constructor(
        layout: PortableCardLayout,
        hideIssuer: Boolean,
        showPreviousToken: Boolean,
        tokenGroupSize: Int?,
        showIndividualCountdowns: Boolean,
        labelDisplay: PortableLabelDisplay,
        showThumbnails: Boolean,
        labelSizeSp: Int,
        highlightExpiringTokens: Boolean,
        tapSingle: PortableTapMode,
        tapDouble: PortableTapMode,
        hideGlobalTimeout: Boolean,
        tapToRevealTimeoutSeconds: Int,
        thumbnailSizeDp: Int,
        focusSearchOnStart: Boolean
    ) : this(
        layout = layout,
        hideIssuer = hideIssuer,
        showPreviousToken = showPreviousToken,
        tokenGroupSize = tokenGroupSize,
        showIndividualCountdowns = showIndividualCountdowns,
        labelDisplay = labelDisplay,
        showThumbnails = showThumbnails,
        labelSizeSp = labelSizeSp,
        highlightExpiringTokens = highlightExpiringTokens,
        tapSingle = tapSingle,
        tapDouble = tapDouble,
        hideGlobalTimeout = hideGlobalTimeout,
        tapToRevealTimeoutSeconds = tapToRevealTimeoutSeconds,
        thumbnailSizeDp = thumbnailSizeDp,
        focusSearchOnStart = focusSearchOnStart,
        minimizeOnCopy = false
    )
}

/**
 * Typed, lossless FairEmail account/identity field for shared multi-identity editing across
 * Android, Desktop and iOS.
 */
data class PortableEmailField(
    val name: String,
    val value: String,
    val kind: String = KIND_TEXT
) {
    override fun toString(): String = "PortableEmailField(redacted)"

    companion object {
        const val KIND_TEXT: String = "TEXT"
        const val KIND_SECRET: String = "SECRET"
        const val KIND_NUMBER: String = "NUMBER"
        const val KIND_BOOLEAN: String = "BOOLEAN"
        const val KIND_OBJECT: String = "OBJECT"
        const val KIND_ARRAY: String = "ARRAY"
        const val KIND_NULL: String = "NULL"

        /** Updates [index] and keeps legacy `pop` / `starttls` compatibility flags synchronized. */
        fun updated(fields: List<PortableEmailField>, index: Int, value: String): List<PortableEmailField> {
            val name = fields[index].name
            return fields.mapIndexed { i, old ->
                val linked = when {
                    name == "protocol" && old.name == "pop" -> (value == "1").toString()
                    name == "pop" && old.name == "protocol" -> if (value == "true") "1" else "0"
                    name == "encryption" && old.name == "starttls" -> (value == "1").toString()
                    name == "starttls" && old.name == "encryption" -> if (value == "true") "1" else "0"
                    else -> old.value
                }
                old.copy(value = if (i == index) value else linked)
            }
        }
    }
}

/** Comprehensive multi-identity email edit draft shared across Android, Desktop and iOS. */
data class PortableEmailEditDraft(
    val issuer: String = "",
    val label: String = "",
    val hiddenLabel: String = "",
    val tags: String = "",
    val thumbnail: String = "",
    val account: List<PortableEmailField> = emptyList(),
    val identities: List<List<PortableEmailField>> = emptyList()
) {
    fun tagValues(): List<String> = tags.split('\n', '\r', '\u000B', '\u000C', '\u0085', '\u2028', '\u2029')
        .map { it.trim() }

    fun withoutSecrets(): PortableEmailEditDraft = copy(
        account = account.map { if (it.name == "password") it.copy(value = "") else it },
        identities = identities.map { fields ->
            fields.map { if (it.name == "password") it.copy(value = "") else it }
        }
    )

    override fun toString(): String = "PortableEmailEditDraft(redacted)"
}

/** Masked credential-only email password/token draft; blank fields preserve stored credentials. */
data class PortableEmailPasswordDraft(
    val incoming: String = "",
    val outgoing: List<String> = emptyList()
) {
    fun withoutSecrets(): PortableEmailPasswordDraft =
        PortableEmailPasswordDraft(outgoing = List(outgoing.size) { "" })

    override fun toString(): String = "PortableEmailPasswordDraft(redacted)"
}

/** Transport connection metadata for one incoming account or SMTP identity (never carries secrets). */
data class PortableEmailConnectionDraft(
    val host: String = "",
    val port: String = "",
    val encryption: Int = 0,
    val username: String = "",
    val authentication: String? = null
) {
    override fun toString(): String = "PortableEmailConnectionDraft(redacted)"
}

/** Sender display name and email address for one SMTP identity. */
data class PortableEmailIdentityDraft(
    val name: String = "",
    val address: String = ""
) {
    override fun toString(): String = "PortableEmailIdentityDraft(redacted)"
}

/** Newly created additional SMTP identity staged inside [PortableEmailSettingsDraft]. */
data class PortableAddedEmailIdentityDraft(
    val identity: PortableEmailIdentityDraft = PortableEmailIdentityDraft(),
    val connection: PortableEmailConnectionDraft = PortableEmailConnectionDraft(
        port = "587",
        encryption = 1,
        authentication = "1"
    ),
    val password: String = ""
) {
    fun withoutSecret(): PortableAddedEmailIdentityDraft = copy(password = "")

    override fun toString(): String = "PortableAddedEmailIdentityDraft(redacted)"
}

/** Multi-identity email connection & sender settings draft, including staged SMTP additions, primary reassignment, and removals. */
data class PortableEmailSettingsDraft(
    val protocol: Int = 0,
    val incoming: PortableEmailConnectionDraft = PortableEmailConnectionDraft(),
    val outgoing: List<PortableEmailConnectionDraft> = emptyList(),
    val identities: List<PortableEmailIdentityDraft>? = null,
    val accountName: String? = null,
    val removedIdentities: Set<Int> = emptySet(),
    val removableIdentities: Set<Int> = emptySet(),
    val primaryIdentityIndex: Int? = null,
    val addedIdentities: List<PortableAddedEmailIdentityDraft> = emptyList()
) {
    constructor(
        protocol: Int,
        incoming: PortableEmailConnectionDraft,
        outgoing: List<PortableEmailConnectionDraft>,
        identities: List<PortableEmailIdentityDraft>?,
        accountName: String?,
        removedIdentities: Set<Int>,
        removableIdentities: Set<Int>
    ) : this(
        protocol = protocol,
        incoming = incoming,
        outgoing = outgoing,
        identities = identities,
        accountName = accountName,
        removedIdentities = removedIdentities,
        removableIdentities = removableIdentities,
        primaryIdentityIndex = null,
        addedIdentities = emptyList()
    )

    val protocolMode: Int get() = protocol

    fun withoutSecrets(): PortableEmailSettingsDraft =
        copy(addedIdentities = addedIdentities.map { it.withoutSecret() })

    override fun toString(): String = "PortableEmailSettingsDraft(redacted)"
}

/** One secondary vault tool item in a grouped tools menu across Android, Desktop and iOS. */
data class PortableToolItem(
    val key: String,
    val label: String,
    val detail: String = "",
    val value: String = "",
    val enabled: Boolean = true,
    val interactive: Boolean = true
) {
    constructor(key: String, label: String) : this(
        key = key,
        label = label,
        detail = "",
        value = "",
        enabled = true,
        interactive = true
    )
}

/** A titled section of secondary vault tools (Import, Backup & export, Settings). */
data class PortableToolGroup(
    val title: String,
    val items: List<PortableToolItem>
)

/** Portable entry-action dialog kind shared across Android, Desktop and iOS. */
enum class PortableEntryDialogKind {
    PIN,
    COUNTER,
    DELETE
}

/** Open-source component and license notice rendered in the shared About dialog's Libraries tab. */
data class PortableLibraryNotice(
    val name: String,
    val license: String,
    val scope: String = ""
)

/** Toolkit-free catalog of third-party open-source dependencies across OfflineOTP's shared and native layers. */
object PortableLibraryCatalog {
    val bundled: List<PortableLibraryNotice> = listOf(
        PortableLibraryNotice(
            name = "Kotlin Standard Library & kotlinx-coroutines",
            license = "Apache License 2.0",
            scope = "Android, Desktop, iOS"
        ),
        PortableLibraryNotice(
            name = "JetBrains Compose Multiplatform & AndroidX Compose",
            license = "Apache License 2.0",
            scope = "Android, Desktop, iOS"
        ),
        PortableLibraryNotice(
            name = "ZXing (Zebra Crossing)",
            license = "Apache License 2.0",
            scope = "Android, Desktop, iOS (QR matrix encoding & decoding)"
        ),
        PortableLibraryNotice(
            name = "Yubico YubiKit",
            license = "Apache License 2.0",
            scope = "Android, Desktop (OATH & FIDO2 hardware keys)"
        ),
        PortableLibraryNotice(
            name = "Yubico YubiKit Swift 1.5.0",
            license = "Apache License 2.0",
            scope = "iOS (native NFC / USB-C OATH and WebAuthn PRF)"
        ),
        PortableLibraryNotice(
            name = "Apple SwiftLog 1.17.2",
            license = "Apache License 2.0",
            scope = "iOS (YubiKit logging interface; SDK log output disabled)"
        ),
    )
}


