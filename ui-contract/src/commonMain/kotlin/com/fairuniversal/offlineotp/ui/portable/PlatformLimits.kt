package com.fairuniversal.offlineotp.ui.portable

/** The five apps. */
enum class AppPlatform { ANDROID, IPHONE, WINDOWS, MACOS, LINUX }

/** A setting the system decides: what it always does, and why the row cannot change it. */
class FixedSetting(val value: Boolean, val reason: BooleanSettingsText)

/**
 * What a system never lets an app do. The rows stay on the page and say so, so a protection that does
 * not exist is never offered as a checkbox. Everything not listed here works on every app.
 */
class PlatformLimits(
    val fixed: Map<BooleanSetting, FixedSetting> = emptyMap(),
    val unavailableTaps: Set<PortableTapMode> = emptySet(),
    private val defaults: Map<StoredSetting, String> = emptyMap()
) {
    /** The gesture this system performs for a stored one; both unavailable gestures are still a copy. */
    fun performed(mode: PortableTapMode): PortableTapMode = if (mode in unavailableTaps) PortableTapMode.COPY else mode

    /** What a yes/no setting does on this system, from its stored text (null when never stored). */
    fun flag(setting: BooleanSetting, stored: String?): Boolean {
        val row = StoredSetting.valueOf(setting.name)
        return fixed[setting]?.value ?: StoredSettings.flag(row, stored ?: defaults[row])
    }

    companion object {
        private val noPanicTrigger = mapOf(
            BooleanSetting.PANIC_WIPE_ACCOUNTS to FixedSetting(false, BooleanSettingsText.NO_PANIC_TRIGGER),
            BooleanSetting.PANIC_RESET_SETTINGS to FixedSetting(false, BooleanSettingsText.NO_PANIC_TRIGGER))

        /** [canSendKeys] is false under a Wayland session, which lets no app type into another. */
        fun of(platform: AppPlatform, canSendKeys: Boolean = true): PlatformLimits = when (platform) {
            AppPlatform.ANDROID -> PlatformLimits()
            AppPlatform.IPHONE -> PlatformLimits(noPanicTrigger + mapOf(
                BooleanSetting.ALLOW_SCREENSHOTS to FixedSetting(true, BooleanSettingsText.SYSTEM_DECIDES),
                BooleanSetting.AUTO_UNLOCK_AFTER_AUTOFILL to FixedSetting(false, BooleanSettingsText.SYSTEM_DECIDES),
                BooleanSetting.MINIMIZE_ON_COPY to FixedSetting(false, BooleanSettingsText.SYSTEM_DECIDES)),
                setOf(PortableTapMode.COPY_BACKGROUND),
                // Android starts with screenshots blocked, which hides the preview too. An iPhone cannot
                // block them, so it starts with the preview hidden.
                mapOf(StoredSetting.HIDE_IN_APP_SWITCHER to "true"))
            AppPlatform.WINDOWS, AppPlatform.MACOS, AppPlatform.LINUX -> PlatformLimits(noPanicTrigger + mapOf(
                BooleanSetting.ALLOW_SCREENSHOTS to FixedSetting(true, BooleanSettingsText.SYSTEM_DECIDES),
                BooleanSetting.BLOCK_AUTOFILL to FixedSetting(true, BooleanSettingsText.NO_AUTOFILL),
                BooleanSetting.AUTO_UNLOCK_AFTER_AUTOFILL to FixedSetting(false, BooleanSettingsText.NO_AUTOFILL)),
                if (canSendKeys) emptySet() else setOf(PortableTapMode.SEND_KEYSTROKES))
        }
    }
}
