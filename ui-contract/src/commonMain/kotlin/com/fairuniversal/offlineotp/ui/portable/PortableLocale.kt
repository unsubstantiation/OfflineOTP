package com.fairuniversal.offlineotp.ui.portable

/**
 * The per-app language override, stated once for every build (`pref_lang`).
 *
 * The stored value is the one the Android store has always used: `system` to follow the OS, otherwise
 * the legacy tag strings (`in`, `iw`, `pt_BR`, `zh_CN`, `zh_TW`) the Android picker writes. Resolution
 * normalizes them to BCP-47 (`id`, `he`, `pt-BR`, `zh-CN`, `zh-TW`) and never invents a language the
 * build does not carry — a stored tag the catalogue cannot resolve falls back to the English default,
 * exactly what a locale without a resource does on the phone.
 *
 * Hosts keep the storage where they already keep theirs: Android in its preferences store, the desktop
 * in its own settings file beside the vault. Both go through [PreferencesExport] when the user moves
 * settings between builds, so the key and the value list are stated here, once.
 */
object PortableLocale {
    /** The preferences key, the same string on every build. */
    const val STORAGE_KEY = "pref_lang"

    /** The stored value that means "follow the OS"; every other stored value is a language tag. */
    const val SYSTEM = "system"

    /** One row of the picker. The label is a native name (untranslated); the system row's is a word. */
    data class Choice(val tag: String, val label: String)

    /**
     * The picker's rows, in display order — the list the Android settings page has always shown.
     * The system row carries no native name; its label is the translated `System default` word the
     * shared chrome face carries (`settings_lang_sys_default`).
     */
    val CHOICES: List<Choice> = listOf(
        Choice(SYSTEM, ""),
        Choice("ast", "Asturianu"),
        Choice("in", "Bahasa Indonesia"),
        Choice("ca", "Català"),
        Choice("de", "Deutsch"),
        Choice("en", "English"),
        Choice("es", "Español"),
        Choice("eu", "Euskara"),
        Choice("fr", "Français"),
        Choice("gl", "Galego"),
        Choice("it", "Italiano"),
        Choice("hu", "Magyar"),
        Choice("nl", "Nederlands"),
        Choice("pl", "Polski"),
        Choice("pt_BR", "Português (Brasil)"),
        Choice("sk", "Slovenčina"),
        Choice("sl", "Slovenščina"),
        Choice("sv", "Svenska"),
        Choice("tr", "Türkçe"),
        Choice("cs", "Čeština"),
        Choice("el", "Ελληνικά"),
        Choice("ru", "Русский"),
        Choice("uk", "Українська"),
        Choice("bg", "български"),
        Choice("sr", "српски"),
        Choice("iw", "עִברִית"),
        Choice("ar", "العربية"),
        Choice("fa", "فارسی"),
        Choice("hi", "हिन्दी"),
        Choice("ja", "日本語"),
        Choice("zh_CN", "简体中文"),
        Choice("zh_TW", "繁體中文")
    )

    private val KNOWN = CHOICES.map { it.tag }.toSet()

    /** Whether [value] is one of the stored values a host may persist — validation on write, never on read. */
    fun accepts(value: String?): Boolean = value != null && value in KNOWN

    /** Resource-directory tags that do not name a BCP-47 language subtag. */
    private val LEGACY_LANGUAGE = mapOf("iw" to "he", "in" to "id", "ji" to "yi")

    /**
     * A stored tag in BCP-47 form (`pt_BR`/`pt-BR` → `pt-BR`, legacy `iw` → `he`); `SYSTEM` and an
     * empty value stay as they are — the caller resolves "system" against the OS tag — and an
     * unrecognized tag is returned normalized rather than rejected, so a hand-edited store degrades
     * to the language-only fallback instead of a reset.
     */
    fun normalize(tag: String?): String? {
        val raw = tag?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (raw.equals(SYSTEM, ignoreCase = true)) return SYSTEM
        val parts = raw.replace('_', '-').split('-', ' ').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        val language = LEGACY_LANGUAGE[parts[0].lowercase()] ?: parts[0].lowercase()
        val script = parts.getOrNull(1)?.takeIf { it.length == 4 }?.replaceFirstChar { it.uppercaseChar() }
        val rest = parts.drop(if (script != null) 2 else 1)
        var region = rest.firstOrNull()?.let { token ->
            // Android resource qualifiers use rXX, but a two-letter region such as ru or rs
            // is already a BCP-47 subtag and must not lose its first letter.
            val regionToken = if (token.length == 3 && token[0] == 'r' &&
                token.drop(1).all { it in 'a'..'z' || it in 'A'..'Z' }) token.drop(1) else token
            regionToken.uppercase().takeIf { it.isNotEmpty() }
        }
        // Android reports Chinese as `zh-CN` / `zh-TW` (and `zh-Hans-CN` / `zh-Hant-TW` on some builds);
        // the stored and supported forms are the region pair, so a script-only tag folds onto them.
        if (language == "zh" && region == null) {
            region = when (script) { "Hant" -> "TW"; "Hans" -> "CN"; else -> null }
        }
        if (language == "zh" && region != null && script != null) {
            return "zh-$region"
        }
        return listOfNotNull(language, script, region).joinToString("-")
    }

    /**
     * The effective BCP-47 tag for a stored [value], given the OS's BCP-47 tag — what the wording
     * resolves against. `SYSTEM` (or empty) follows the OS; anything else is the stored tag.
     */
    fun effective(stored: String?, systemTag: String): String {
        val normalized = normalize(stored)
        return if (normalized == null || normalized == SYSTEM) systemTag else normalized
    }
}
