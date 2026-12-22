package com.fairuniversal.offlineotp.ui.portable

/** A locale-specific face of the shared portable vault vocabulary. Untranslated catalogue keys
 * retain their English defaults. Codes, keys and session authority never enter this value.
 */
class VaultLocalizedWording internal constructor(
    val surface: VaultSurfaceStrings, val controller: VaultControllerStrings
) {
    fun assignController(to: PortableVaultController): PortableVaultController {
        to.strings = controller
        to.surfaceStrings = surface
        return to
    }
    fun assignPreferences(to: VaultPreferenceSurfaces): VaultPreferenceSurfaces = to.also { it.strings = surface.preferences }
    fun assignOperations(to: VaultOperationSurfaces): VaultOperationSurfaces = to.also { it.strings = surface.operations }
    fun assignSettings(to: VaultSettingsSurfaces): VaultSettingsSurfaces = to.also { it.strings = surface.settings }
}

/** Host supplies the effective BCP-47 locale, not an OS API or display text. */
object VaultWordingResolver {
    fun of(locale: String?): VaultLocalizedWording {
        fun t(key: String, fallback: String) = ComposeLocales.of(locale, key) ?: fallback
        val defaults = VaultHostWording.surface
        val op = defaults.operations
        val pref = defaults.preferences
        val settings = defaults.settings
        val card = defaults.card
        val empty = defaults.emptyState
        val surface = defaults.copy(
            operations = op.copy(
                save = t("button_save", op.save), cancel = t("button_cancel", op.cancel),
                add = t("button_add", op.add), issuer = t("label_issuer", op.issuer),
                copyToken = t("button_card_copy", op.copyToken), editEntry = t("menu_popup_edit", op.editEntry),
                counter = t("compose_counter_label", op.counter)
            ),
            preferences = pref.copy(
                cardLayoutTitle = t("settings_title_card_layout", pref.cardLayoutTitle),
                cardLayout = t("settings_title_card_layout", pref.cardLayout),
                hideIssuer = t("settings_title_hide_issuer", pref.hideIssuer),
            ),
            settings = settings.copy(
                title = t("menu_main_settings", settings.title),
                cardLayout = t("settings_title_card_layout", settings.cardLayout),
                backupsTitle = t("backup_activity_title", settings.backupsTitle)
            ),
            card = card.copy(
                counter = t("compose_counter_label", card.counter),
                customPeriod = { seconds ->
                    // The generated Compose catalogue carries the same translated Android
                    // format string used by the JVM host. Avoid a second iOS-only phrase.
                    t("format_custom_period", "%d s")
                        .replace("%1${'$'}d", seconds.toString())
                        .replace("%d", seconds.toString())
                },
                pinRequired = t("compose_pin_required", card.pinRequired),
                noCode = t("compose_no_code", card.noCode),
                commandWord = { word -> when (word) {
                    VaultCardCommandWord.COPY_TOKEN -> t("button_card_copy", word.fallback)
                    VaultCardCommandWord.EDIT -> t("menu_popup_edit", word.fallback)
                    VaultCardCommandWord.PIN -> t("menu_popup_establish_pin", word.fallback)
                    else -> word.fallback
                } }
            ),
            emptyState = empty.copy(addEntry = t("button_add", empty.addEntry))
        )
        val controller = VaultHostWording.controller
        return VaultLocalizedWording(surface, controller.copy(
            actionSave = t("button_save", controller.actionSave),
            copiedToClipboard = t("toast_copied_to_clipboard", controller.copiedToClipboard)
        ))
    }
}
