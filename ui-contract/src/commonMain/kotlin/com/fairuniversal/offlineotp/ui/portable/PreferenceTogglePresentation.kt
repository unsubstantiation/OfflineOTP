package com.fairuniversal.offlineotp.ui.portable

/** Native stores only read and persist a boolean. Common presentation chooses the requested value
 * and saved/failed feedback. A failed setter must not announce the requested value as applied.
 */
class PreferenceTogglePlan internal constructor(val action: String, val nextValue: Boolean) {
    fun completion(saved: Boolean, words: VaultPreferenceStrings): String = when {
        !saved -> words.settingSaveFailed
        action == "hideIssuer" -> if (nextValue) words.issuerHidden else words.issuerShown
        else -> if (nextValue) words.backupTimestampIncluded else words.backupTimestampOmitted
    }
}
object PreferenceTogglePresentation {
    fun plan(action: String, currentValue: Boolean): PreferenceTogglePlan? =
        if (action in setOf("hideIssuer", "backupTimestamp")) PreferenceTogglePlan(action, !currentValue) else null
}
