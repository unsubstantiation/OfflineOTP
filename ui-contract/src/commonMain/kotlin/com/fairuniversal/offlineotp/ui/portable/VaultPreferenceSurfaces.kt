package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.AutomaticBackupRetention
import com.fairuniversal.offlineotp.domain.PreferenceItem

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
        val theme = (draft["theme"] ?: PortableAppearance.SYSTEM).trim().lowercase()
        if (theme !in setOf(PortableAppearance.SYSTEM, *PortableAppearance.themes.toTypedArray())) return null
        val blackAuto = draft["blackInAuto"] ?: "false"
        if (blackAuto !in setOf("true", "false")) return null
        return mapOf("theme" to theme, "blackInAuto" to (theme == "system" && blackAuto == "true").toString())
    }

    /** Persistence accepts a complete pair, not the defaults used to fill an editor draft. */
    fun appearancePreferenceBatch(values: Map<String, String>): List<PreferenceItem>? {
        val theme = values["theme"] ?: return null
        if ("blackInAuto" !in values) return null
        val resolved = appearanceChanges(values) ?: return null
        if (theme != resolved["theme"]) return null
        return listOf(
            PreferenceItem("ui_theme", "STRING", text = theme),
            PreferenceItem("ui_theme_black_auto", "BOOLEAN",
                booleanValue = resolved["blackInAuto"] == "true")
        )
    }

    fun autoLockPreferenceBatch(seconds: Int, relockOnBackground: Boolean): List<PreferenceItem>? {
        if (seconds < 0) return null
        return listOf(
            PreferenceItem("ui_inactivity_lock_seconds", "INTEGER", integerValue = seconds),
            PreferenceItem("ui_relock_background", "BOOLEAN", booleanValue = relockOnBackground)
        )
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

    /** Translate an admitted card draft into one typed preference batch for the storage adapter. */
    fun cardPreferenceBatch(draft: Map<String, String>, existingSingleTap: String?,
                            existingDoubleTap: String?): List<PreferenceItem>? {
        val changes = cardChanges(draft) ?: return null
        val batch = mutableListOf<PreferenceItem>()
        for ((field, key) in listOf("layout" to "ui_card_layout", "labelDisplay" to "ui_label_display")) {
            changes[field]?.let { batch.add(PreferenceItem(key, "STRING", text = it)) }
        }
        for ((field, key, existing) in listOf(
            Triple("tapSingle", "ui_tap_single", existingSingleTap),
            Triple("tapDouble", "ui_tap_double", existingDoubleTap)
        )) {
            val chosen = changes[field] ?: continue
            val token = CardDisplayFields.storedTapToken(chosen, existing) ?: return null
            batch.add(PreferenceItem(key, "STRING", text = token))
        }
        for ((field, key) in listOf(
            "hideIssuer" to "ui_hide_issuer", "showPreviousToken" to "ui_show_prev_token",
            "showIndividualTimeouts" to "ui_show_individual_timeouts", "showThumbnails" to "ui_show_thumbnails",
            "highlightToken" to "ui_highlight_token", "hideGlobalTimeout" to "ui_hide_global_timeout",
            "focusSearchOnStart" to "ui_focus_search_on_start"
        )) {
            changes[field]?.let { batch.add(PreferenceItem(key, "BOOLEAN", booleanValue = it == "true")) }
        }
        for ((field, key) in listOf(
            "labelSizeSp" to "ui_label_size_sp", "thumbnailSizeDp" to "ui_thumbnail_size_dp",
            "tapToRevealTimeoutSeconds" to "ui_tap_to_reveal_timeout", "tokenGroupSize" to "ui_split_group_size"
        )) {
            val raw = changes[field] ?: continue
            val number = raw.toIntOrNull() ?: return null
            batch.add(PreferenceItem(key, "INTEGER", integerValue = number))
        }
        return batch.toList()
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

    fun searchFields(selected: List<String>): PortableSurfaceState {
        val text = strings
        val fields = listOf("LABEL" to text.searchAccount, "ISSUER" to text.searchIssuer)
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

    /** Read the plist string, including legacy comma-separated values. Empty/unknown means all fields. */
    fun storedSearchFields(raw: String?): List<String> = raw.orEmpty().split(',', '\n')
        .map { it.trim().uppercase() }.toSet().let { selected ->
            SEARCH_FIELDS.filter { it in selected }.ifEmpty { SEARCH_FIELDS.toList() }
        }

    /** A submitted empty or malformed selection must not change the stored preference. */
    fun searchPreferenceBatch(selection: List<String>): List<PreferenceItem>? {
        if (selection.isEmpty() || selection.any { it !in SEARCH_FIELDS }) return null
        return listOf(PreferenceItem("ui_search_includes", "STRING_SET", items = SEARCH_FIELDS.filter { it in selection }))
    }

    val searchSelectionError: String get() = strings.searchSelectionError
    val searchSavedMessage: String get() = strings.searchSavedMessage

    /** The automatic-backup retention editor (C5): one text field over the offered keep counts. */
    fun backupRetention(currentKeep: Int, draft: Map<String, String>): PortableSurfaceState {
        val text = strings
        return PortableSurfaceState(
            "backupRetention", text.backupRetentionTitle, listOf(PortableSection(
                text.backupRetentionIntro,
                listOf(PortableRow("keep", text.backupRetentionField,
                    value = draft["keep"] ?: currentKeep.toString(), kind = PortableRow.KIND_TEXT)
                ))))
    }

    /**
     * The retention a portable host may apply. The offered counts are the shared
     * [AutomaticBackupRetention.KEEP_CHOICES] without 0: the automatic-backup configuration
     * record's timing validation (1–100) cannot store "keep everything", and this surface
     * exists only where that record (or the default the next configuration starts from)
     * is what applies the choice — storing 0 here would store a protection nothing applies.
     */
    fun backupRetentionChanges(draft: Map<String, String>): Map<String, String>? {
        val keep = draft["keep"]?.trim()?.toIntOrNull() ?: return null
        if (keep == 0 || keep !in AutomaticBackupRetention.KEEP_CHOICES) return null
        return mapOf("keep" to keep.toString())
    }

    private companion object {
        /** Field ids only: the titles live in [VaultPreferenceStrings], one per row. */
        val CARD_FIELDS = listOf("layout", "labelDisplay", "labelSizeSp", "hideIssuer", "showPreviousToken",
            "showIndividualTimeouts", "showThumbnails", "thumbnailSizeDp", "highlightToken", "tapSingle",
            "tapDouble", "hideGlobalTimeout", "tapToRevealTimeoutSeconds", "tokenGroupSize", "focusSearchOnStart")
        val SEARCH_FIELDS = listOf("LABEL", "ISSUER")
    }
}
