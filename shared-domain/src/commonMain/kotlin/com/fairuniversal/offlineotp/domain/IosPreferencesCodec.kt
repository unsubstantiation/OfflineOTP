package com.fairuniversal.offlineotp.domain

/** Typed snapshot/plan item. Values must never appear in diagnostics. */
class PreferenceItem(val key: String, val kind: String, val booleanValue: Boolean = false,
    val integerValue: Int = 0, val text: String = "", val items: List<String> = emptyList()) {
    override fun toString() = "PreferenceItem(redacted)"
}
class IosPreferencesPlan(val error: String?, val source: String, val values: List<PreferenceItem>,
    val unknown: List<String>, val refused: List<String>) {
    override fun toString() = "IosPreferencesPlan(redacted)"
}
/** iOS portable catalog and complete interchange plan. Platform code only snapshots and atomically writes. */
class IosPreferencesCodec {
    val catalog: List<PreferenceRule> get() = listOf(
        PreferenceRule("ui_theme", "STRING"),
        PreferenceRule("ui_theme_black_auto", "BOOLEAN"),
        PreferenceRule("ui_sort_mode", "STRING"),
        PreferenceRule("ui_inactivity_lock_seconds", "INTEGER"),
        PreferenceRule("ui_card_layout", "STRING"),
        PreferenceRule("ui_label_display", "STRING"),
        PreferenceRule("ui_label_size_sp", "INTEGER"),
        PreferenceRule("ui_tag_functionality", "STRING"),
        PreferenceRule("ui_hide_issuer", "BOOLEAN"),
        PreferenceRule("ui_show_prev_token", "BOOLEAN"),
        PreferenceRule("ui_show_individual_timeouts", "BOOLEAN"),
        PreferenceRule("ui_hide_global_timeout", "BOOLEAN"),
        PreferenceRule("ui_show_thumbnails", "BOOLEAN"),
        PreferenceRule("ui_thumbnail_size_dp", "INTEGER"),
        PreferenceRule("ui_highlight_token", "BOOLEAN"),
        PreferenceRule("ui_tap_single", "STRING"),
        PreferenceRule("ui_tap_double", "STRING"),
        PreferenceRule("ui_tap_to_reveal_timeout", "INTEGER"),
        PreferenceRule("ui_focus_search_on_start", "BOOLEAN"),
        PreferenceRule("ui_relock_background", "BOOLEAN"),
        PreferenceRule("ui_backup_append_date_time", "BOOLEAN"),
        PreferenceRule("ui_split_group_size", "INTEGER"),
        PreferenceRule("ui_search_includes", "STRING_SET"),
        PreferenceRule("ui_selected_tags", "STRING_SET"),
        PreferenceRule("ui_untagged_selected", "BOOLEAN"))
    val deviceBound: List<String> get() = listOf("biometric_unlock", "ui_used_tokens_shown", "auth_method", "encryption",
        "auth_kdf", "auth_credentials", "auth_salt", "auth_iterations", "auth_memory_kib", "auth_parallelism")
    fun kind(key: String): String? = catalog.firstOrNull { it.key == key }?.kind
    fun plan(text: String): IosPreferencesPlan {
        val reply = PreferencesInterchangeCodec().decode(text, "ios", catalog, deviceBound)
        if (reply.error != null) return IosPreferencesPlan(reply.error, reply.source, emptyList(), emptyList(), emptyList())
        return try {
            val root = EntryJsonText.parse(checkNotNull(reply.json)) as EntryObject
            val settings = root["settings"] as EntryObject
            val values = reply.accepted.map { key ->
                val value = settings.fields.getValue(key)
                when (val type = checkNotNull(kind(key))) {
                    "BOOLEAN" -> PreferenceItem(key, type, booleanValue = (value as EntryBoolean).value)
                    "INTEGER" -> PreferenceItem(key, type, integerValue = (value as EntryNumber).decimal.toInt())
                    "STRING" -> PreferenceItem(key, type, text = (value as EntryText).value)
                    "STRING_SET" -> PreferenceItem(key, type, items = (value as EntryArray).values.map { (it as EntryText).value })
                    else -> throw IllegalArgumentException()
                }
            }
            // iOS never imports secrets, even if a foreign producer sets includesSecrets=true.
            IosPreferencesPlan(null, "ios", values, reply.unknown, reply.refused)
        } catch (_: IllegalArgumentException) { IosPreferencesPlan("VALUE", "ios", emptyList(), emptyList(), emptyList()) }
    }
    fun export(values: List<PreferenceItem>, storedKeys: List<String>): PreferencesReply {
        fun failure() = PreferencesReply(null, "VALUE", "ios", emptyList(), emptyList(), emptyList(), false)
        return try {
            require(values.size <= catalog.size && values.map { it.key }.distinct().size == values.size)
            require(storedKeys.size <= 10000 && storedKeys.all { it.length <= 65536 })
            val settings = linkedMapOf<String, EntryValue>()
            for (item in values) {
                require(item.kind == kind(item.key))
                require(item.text.length <= 65536 && item.items.size <= 256 && item.items.all { it.length <= 65536 })
                settings[item.key] = when (item.kind) {
                    "BOOLEAN" -> EntryBoolean(item.booleanValue)
                    "INTEGER" -> EntryNumber(item.integerValue.toString())
                    "STRING" -> EntryText(item.text)
                    "STRING_SET" -> EntryArray(item.items.map { EntryText(it) })
                    else -> throw IllegalArgumentException()
                }
            }
            val skipped = storedKeys.filter { kind(it) == null && it !in deviceBound }.distinct().sorted()
            val root = linkedMapOf<String, EntryValue>("format" to EntryText("offlineotp.preferences"), "version" to EntryNumber("1"),
                "platform" to EntryText("ios"), "includesSecrets" to EntryBoolean(false), "settings" to EntryObject(settings))
            if (skipped.isNotEmpty()) root["skipped"] = EntryArray(skipped.map { EntryText(it) })
            val reply = PreferencesInterchangeCodec().decode(EntryObject(root).json(), "ios", catalog, deviceBound)
            if (reply.error != null) reply else PreferencesReply(reply.json, null, "ios", reply.accepted, skipped, emptyList(), false)
        } catch (_: IllegalArgumentException) { failure() }
    }
}
