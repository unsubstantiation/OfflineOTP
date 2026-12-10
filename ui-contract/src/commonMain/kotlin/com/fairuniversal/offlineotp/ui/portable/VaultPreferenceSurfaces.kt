package com.fairuniversal.offlineotp.ui.portable

/** Final shared screen definitions. Inputs are presentation snapshots, never platform model types. */
class VaultPreferenceSurfaces {
    /**
     * Every word these screens show. A host assigns its own [VaultPreferenceStrings] to translate them;
     * the default is the English they have always produced, so an existing host that assigns nothing
     * renders what it rendered before.
     */
    var strings: VaultPreferenceStrings = VaultPreferenceStrings()

    /** Fixed schema: unknown host/draft keys cannot create UI fields. Empty drafts stay explicit. */
    fun cardDisplay(current: Map<String, String>, draft: Map<String, String>): PortableSurfaceState {
        val text = strings
        val fields = listOf(
            "layout" to text.cardLayout, "labelDisplay" to text.labelDisplay,
            "labelSizeSp" to text.labelSize, "hideIssuer" to text.hideIssuer,
            "showPreviousToken" to text.showPreviousToken,
            "showIndividualTimeouts" to text.showIndividualTimeouts,
            "showThumbnails" to text.showThumbnails, "thumbnailSizeDp" to text.thumbnailSize,
            "highlightToken" to text.highlightToken, "tapSingle" to text.tapSingle,
            "tapDouble" to text.tapDouble, "hideGlobalTimeout" to text.hideGlobalTimeout,
            "tapToRevealTimeoutSeconds" to text.tapToRevealTimeout,
            "tokenGroupSize" to text.tokenGroupSize, "focusSearchOnStart" to text.focusSearchOnStart
        )
        return PortableSurfaceState("cardLayout", text.cardLayoutTitle, listOf(PortableSection("", fields.map { (key, title) ->
            PortableRow(key, title, value = draft[key] ?: current[key].orEmpty(), kind = PortableRow.KIND_INFO)
        })))
    }

    /** The appearance pair is validated whole; anything outside the vocabulary is refused. */
    fun appearanceChanges(draft: Map<String, String>): Map<String, String>? {
        val theme = (draft["theme"] ?: "system").trim().lowercase()
        if (theme !in setOf("system", "light", "dark", "black")) return null
        val blackAuto = draft["blackInAuto"] ?: "false"
        if (blackAuto !in setOf("true", "false")) return null
        return mapOf("theme" to theme, "blackInAuto" to blackAuto)
    }

    /** Partial updates are allowed; unknown fields cannot cross the settings capability boundary. */
    fun cardChanges(draft: Map<String, String>): Map<String, String>? {
        val changes = draft.filterKeys { field -> CARD_FIELDS.any { it == field } }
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
        val text = strings
        val relock = draft["relockOnBackground"] ?: currentRelock.toString()
        return PortableSurfaceState("autoLock", text.autoLockTitle, listOf(
            PortableSection(text.secondsSection, listOf(
                PortableRow("seconds", text.inactivityDelay, value = draft["seconds"] ?: currentSeconds.toString(), kind = PortableRow.KIND_TEXT),
                PortableRow("relockOnBackground", text.relock, value = relock,
                    kind = PortableRow.KIND_TOGGLE, checked = relock == "true")
            ))))
    }

    /**
     * The shared appearance switch: the portable `ui_theme` vocabulary (`system`, `light`, `dark`,
     * `black`) and the sibling black-in-auto flag, carried on two info rows the dialog reads. The
     * dialog itself draws the options; the rows exist so the values round-trip through the same
     * draft every other dialog edits. [current] anything unrecognized keeps the safe default,
     * follow the OS.
     */
    fun appearance(current: String, blackAuto: Boolean): PortableSurfaceState {
        val text = strings
        val theme = when (current.trim().lowercase()) {
            "light", "dark", "black" -> current.trim().lowercase()
            else -> "system"
        }
        return PortableSurfaceState("appearance", text.appearanceTitle, listOf(
            PortableSection("", listOf(
                PortableRow("theme", text.appearanceTitle, value = theme, kind = PortableRow.KIND_INFO),
                PortableRow("blackInAuto", text.appearanceTitle, value = if (blackAuto) "true" else "false",
                    kind = PortableRow.KIND_INFO)))),
            confirmLabel = text.done, dismissLabel = text.close, showConfirm = false)
    }

    fun about(version: String, build: String?): PortableSurfaceState {
        val text = strings
        return PortableSurfaceState(
            "about", text.aboutTitle, listOf(PortableSection(text.aboutIntro, listOf(
                PortableRow("info", text.version, value = version, kind = PortableRow.KIND_INFO),
                PortableRow("build", text.build, value = build ?: text.buildUnavailable, kind = PortableRow.KIND_INFO),
                PortableRow("aboutLink:website", text.sourceAndChangelog, kind = PortableRow.KIND_ACTION),
                PortableRow("aboutLink:issues", text.reportProblem, kind = PortableRow.KIND_ACTION)
            ))), confirmLabel = text.done, dismissLabel = text.close, showConfirm = false
        )
    }

    fun passwordImportChoice(previewCount: String?): PortableSurfaceState {
        val text = strings
        val rows = listOf(
            PortableRow("passwordImportMode:individual", text.importIndividual),
            PortableRow("passwordImportMode:archive", text.importArchive)
        ) + if (previewCount == null) emptyList() else listOf(
            PortableRow("previewCount", text.items, value = previewCount, kind = PortableRow.KIND_INFO)
        )
        return PortableSurfaceState("passwordImportChoice", text.passwordImportTitle,
            listOf(PortableSection(text.passwordImportIntro, rows)),
            confirmLabel = text.importConfirm, showConfirm = false)
    }

    fun tokenUsageNotice(dontShowAgain: Boolean): PortableSurfaceState {
        val text = strings
        return PortableSurfaceState(
            "usedTokensNotice", text.tokenUsageTitle, listOf(PortableSection("", listOf(
                PortableRow("dontShowAgain", text.dontShowAgain, value = dontShowAgain.toString(),
                    kind = PortableRow.KIND_TOGGLE, checked = dontShowAgain)
            ))), confirmLabel = text.ok, dismissLabel = text.ok,
            message = text.tokenUsageMessage
        )
    }

    fun searchFields(selected: List<String>): PortableSurfaceState {
        val text = strings
        val fields = listOf("LABEL" to text.searchAccount, "ISSUER" to text.searchIssuer, "TAGS" to text.searchTags)
        return PortableSurfaceState(
            "searchIncludes", text.searchTitle, listOf(PortableSection(
                text.searchIntro,
                fields.map { (id, title) -> PortableRow("choice:$id", title,
                    kind = PortableRow.KIND_TOGGLE, checked = id in selected) }
            ))
        )
    }

    /** Empty means invalid: the caller must not save or dismiss. Unknown choices are ignored. */
    fun searchSelection(raw: String): List<String> = raw.split(',').map { it.trim().uppercase() }
        .filter { value -> SEARCH_FIELDS.any { it == value } }.distinct()

    val searchSelectionError: String get() = strings.searchSelectionError
    val searchSavedMessage: String get() = strings.searchSavedMessage

    fun sortEntries(selected: String): PortableSurfaceState {
        val text = strings
        val modes = listOf("UNSORTED" to text.sortUnsorted, "ISSUER" to text.sortIssuer,
            "LABEL" to text.sortLabel, "LAST_USED" to text.sortLastUsed, "MOST_USED" to text.sortMostUsed)
        return PortableSurfaceState(
            "sort", text.sortTitle, listOf(PortableSection(text.sortSection, modes.map { (id, title) ->
                PortableRow("sort:$id", if (id == selected) text.sortSelected(title) else title, kind = PortableRow.KIND_ACTION)
            })), confirmLabel = text.done, dismissLabel = text.close, showConfirm = false
        )
    }

    private companion object {
        /** Field ids only: the titles live in [VaultPreferenceStrings], one per row. */
        val CARD_FIELDS = listOf("layout", "labelDisplay", "labelSizeSp", "hideIssuer", "showPreviousToken",
            "showIndividualTimeouts", "showThumbnails", "thumbnailSizeDp", "highlightToken", "tapSingle",
            "tapDouble", "hideGlobalTimeout", "tapToRevealTimeoutSeconds", "tokenGroupSize", "focusSearchOnStart")
        val SEARCH_FIELDS = listOf("LABEL", "ISSUER", "TAGS")
    }
}
