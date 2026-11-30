package com.fairuniversal.offlineotp.ui.portable

/** Final shared screen definitions. Inputs are presentation snapshots, never platform model types. */
class VaultPreferenceSurfaces {
    /** Fixed schema: unknown host/draft keys cannot create UI fields. Empty drafts stay explicit. */
    fun cardDisplay(current: Map<String, String>, draft: Map<String, String>): PortableSurfaceState =
        PortableSurfaceState("cardLayout", "Card layout", listOf(PortableSection("", CARD_FIELDS.map { (key, title) ->
            PortableRow(key, title, value = draft[key] ?: current[key].orEmpty(), kind = PortableRow.KIND_INFO)
        })))

    /** Partial updates are allowed; unknown fields cannot cross the settings capability boundary. */
    fun cardChanges(draft: Map<String, String>): Map<String, String>? {
        val changes = draft.filterKeys { field -> CARD_FIELDS.any { it.first == field } }
        val enums = mapOf("layout" to setOf("DEFAULT", "COMPACT", "FULL"),
            "labelDisplay" to setOf("TRUNCATE", "SCROLL", "MULTILINE"),
            "tapSingle" to setOf("NOTHING", "REVEAL", "COPY"), "tapDouble" to setOf("NOTHING", "REVEAL", "COPY"))
        for ((field, allowed) in enums) if (field in changes && changes[field] !in allowed) return null
        for (field in listOf("hideIssuer", "showPreviousToken", "showIndividualTimeouts", "showThumbnails",
            "highlightToken", "hideGlobalTimeout", "focusSearchOnStart")) {
            if (field in changes && changes[field] !in setOf("true", "false")) return null
        }
        for ((field, range) in mapOf("labelSizeSp" to 12L..24L, "thumbnailSizeDp" to 20L..96L,
            "tapToRevealTimeoutSeconds" to 5L..600L)) {
            if (field !in changes) continue
            val number = changes[field]?.toLongOrNull() ?: return null
            if (number != 0L && number !in range) return null
        }
        if ("tokenGroupSize" in changes && changes["tokenGroupSize"]?.toLongOrNull() !in setOf(0L, 2L, 3L)) return null
        return changes
    }

    fun autoLock(currentSeconds: Long, currentRelock: Boolean, draft: Map<String, String>): PortableSurfaceState {
        val relock = draft["relockOnBackground"] ?: currentRelock.toString()
        return PortableSurfaceState("autoLock", "Auto-lock after inactivity", listOf(
            PortableSection("Seconds (0 disables auto-lock)", listOf(
                PortableRow("seconds", "Inactivity delay", value = draft["seconds"] ?: currentSeconds.toString(), kind = PortableRow.KIND_TEXT),
                PortableRow("relockOnBackground", "Lock immediately when backgrounded", value = relock,
                    kind = PortableRow.KIND_TOGGLE, checked = relock == "true")
            ))))
    }

    fun about(version: String, build: String?): PortableSurfaceState = PortableSurfaceState(
        "about", "About OfflineOTP", listOf(PortableSection("Offline authenticator and encrypted credential vault", listOf(
            PortableRow("info", "Version", value = version, kind = PortableRow.KIND_INFO),
            PortableRow("build", "Build", value = build ?: "Build version unavailable", kind = PortableRow.KIND_INFO),
            PortableRow("aboutLink:website", "Source and changelog", kind = PortableRow.KIND_ACTION),
            PortableRow("aboutLink:issues", "Report a problem", kind = PortableRow.KIND_ACTION)
        ))), confirmLabel = "Done", dismissLabel = "Close", showConfirm = false
    )

    fun passwordImportChoice(previewCount: String?): PortableSurfaceState {
        val rows = listOf(
            PortableRow("passwordImportMode:individual", "Individual credentials (browser CSV)"),
            PortableRow("passwordImportMode:archive", "Keep original file as archive")
        ) + if (previewCount == null) emptyList() else listOf(
            PortableRow("previewCount", "Items", value = previewCount, kind = PortableRow.KIND_INFO)
        )
        return PortableSurfaceState("passwordImportChoice", "Import passwords",
            listOf(PortableSection("Choose how to store this file", rows)),
            confirmLabel = "Import", showConfirm = false)
    }

    fun tokenUsageNotice(dontShowAgain: Boolean): PortableSurfaceState = PortableSurfaceState(
        "usedTokensNotice", "Token usage", listOf(PortableSection("", listOf(
            PortableRow("dontShowAgain", "Don't show this message again", value = dontShowAgain.toString(),
                kind = PortableRow.KIND_TOGGLE, checked = dontShowAgain)
        ))), confirmLabel = "OK", dismissLabel = "OK",
        message = "OfflineOTP records token usage (revealing or copying a token) so entries can be sorted by \"Most used\" or \"Last used\"."
    )

    fun searchFields(selected: List<String>): PortableSurfaceState = PortableSurfaceState(
        "searchIncludes", "Search fields", listOf(PortableSection(
            "Choose which entry fields match when searching the vault.",
            SEARCH_FIELDS.map { (id, title) -> PortableRow("choice:$id", title,
                kind = PortableRow.KIND_TOGGLE, checked = id in selected) }
        ))
    )

    /** Empty means invalid: the caller must not save or dismiss. Unknown choices are ignored. */
    fun searchSelection(raw: String): List<String> = raw.split(',').map { it.trim().uppercase() }
        .filter { value -> SEARCH_FIELDS.any { it.first == value } }.distinct()

    val searchSelectionError: String get() = "Select at least one search field."
    val searchSavedMessage: String get() = "Search fields updated."

    fun sortEntries(selected: String): PortableSurfaceState = PortableSurfaceState(
        "sort", "Sort entries", listOf(PortableSection("Order", SORT_MODES.map { (id, title) ->
            PortableRow("sort:$id", if (id == selected) "✓ $title" else title, kind = PortableRow.KIND_ACTION)
        })), confirmLabel = "Done", dismissLabel = "Close", showConfirm = false
    )

    private companion object {
        val CARD_FIELDS = listOf(
            "layout" to "Card layout", "labelDisplay" to "Label display", "labelSizeSp" to "Label size",
            "hideIssuer" to "Hide issuer", "showPreviousToken" to "Show previous code",
            "showIndividualTimeouts" to "Show individual countdown timers", "showThumbnails" to "Show entry thumbnails",
            "thumbnailSizeDp" to "Thumbnail size", "highlightToken" to "Highlight expiring tokens",
            "tapSingle" to "Single-tap action", "tapDouble" to "Double-tap action",
            "hideGlobalTimeout" to "Hide global timeout bar", "tapToRevealTimeoutSeconds" to "Auto-hide revealed codes",
            "tokenGroupSize" to "Token grouping", "focusSearchOnStart" to "Focus search on start"
        )
        val SEARCH_FIELDS = listOf("LABEL" to "Account", "ISSUER" to "Issuer", "TAGS" to "Tags")
        val SORT_MODES = listOf("UNSORTED" to "Unsorted", "ISSUER" to "Issuer", "LABEL" to "Account",
            "LAST_USED" to "Last used", "MOST_USED" to "Most used")
    }
}
