package com.fairuniversal.offlineotp.ui.portable

class SortCompletion(val message: String?, val showUsageNotice: Boolean, val closeSortSurface: Boolean)

/** Stable option order, titles and post-save navigation shared by native vocabulary adapters. */
object SortPresentation {
    val ids: List<String> = listOf("UNSORTED", "ISSUER", "LABEL", "LAST_USED", "MOST_USED")
    fun idAt(index: Int): String? = ids.getOrNull(index)
    fun title(id: String, words: VaultPreferenceStrings): String? = when (id) {
        "UNSORTED" -> words.sortUnsorted
        "ISSUER" -> words.sortIssuer
        "LABEL" -> words.sortLabel
        "LAST_USED" -> words.sortLastUsed
        "MOST_USED" -> words.sortMostUsed
        else -> null
    }
    fun needsUsageNotice(id: String, noticeShown: Boolean): Boolean =
        !noticeShown && id in setOf("LAST_USED", "MOST_USED")

    fun completion(id: String, saved: Boolean, noticeShown: Boolean, sortSurfaceOpen: Boolean,
                   announce: Boolean, words: VaultPreferenceStrings): SortCompletion {
        val label = title(id, words)
        if (!saved || label == null) return SortCompletion(if (announce) words.settingSaveFailed else null, false, false)
        val notice = needsUsageNotice(id, noticeShown)
        return SortCompletion(if (announce) words.sortSaved(label) else null, notice, sortSurfaceOpen && !notice)
    }
}
