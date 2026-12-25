package com.fairuniversal.offlineotp.ui.portable

/** A locale-specific face of the shared portable vault vocabulary. Untranslated catalogue keys
 * retain their English defaults. Codes, keys and session authority never enter this value.
 */
class VaultLocalizedWording internal constructor(
    val surface: VaultSurfaceStrings, val controller: VaultControllerStrings, private val locale: String?
) {
    fun assignController(to: PortableVaultController): PortableVaultController {
        to.strings = controller
        to.surfaceStrings = surface
        return to
    }
    fun assignPreferences(to: VaultPreferenceSurfaces): VaultPreferenceSurfaces = to.also { it.strings = surface.preferences }
    fun assignOperations(to: VaultOperationSurfaces): VaultOperationSurfaces = to.also { it.strings = surface.operations }
    fun assignSettings(to: VaultSettingsSurfaces): VaultSettingsSurfaces = to.also {
        it.strings = surface.settings
        it.locale = locale
    }
}

/** Host supplies the effective BCP-47 locale, not an OS API or display text. */
object VaultWordingResolver {
    fun of(locale: String?): VaultLocalizedWording {
        fun t(key: String, fallback: String) = ComposeLocales.of(locale, key) ?: fallback
        val defaults = VaultHostWording.surface
        val op = defaults.operations
        val pref = defaults.preferences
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
                // The phone's re-lock sentence (chunk C16): the shared default is already that
                // sentence, and the catalogue face wins where a locale carries one.
                relock = t("compose_auto_lock_relock", pref.relock),
            ),
            // The page words the desktop draws, so both hosts translate the same rows.
            settings = PortablePageChrome.of(locale),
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
                // The command descriptions (DV-04, chunk C6): the entry's name goes inside the
                // sentence, so a translation can move it. No locale carries these keys yet; the
                // fallback is the catalogue's own English default, exactly as on the JVM face.
                revealDescription = { title ->
                    val pattern = ComposeLocales.of(locale, "compose_card_reveal_description")
                    if (pattern != null) pattern.replace("%1${'$'}s", title) else card.revealDescription(title)
                },
                moveUp = { title ->
                    val pattern = ComposeLocales.of(locale, "compose_card_move_up_description")
                    if (pattern != null) pattern.replace("%1${'$'}s", title) else card.moveUp(title)
                },
                moveDown = { title ->
                    val pattern = ComposeLocales.of(locale, "compose_card_move_down_description")
                    if (pattern != null) pattern.replace("%1${'$'}s", title) else card.moveDown(title)
                },
                commandDescription = { label, title ->
                    val pattern = ComposeLocales.of(locale, "compose_card_command_description")
                    if (pattern != null) {
                        pattern.replace("%1${'$'}s", label).replace("%2${'$'}s", title)
                    } else {
                        card.commandDescription(label, title)
                    }
                },
                // Every command word resolves through the same catalogue keys the JVM hosts'
                // SharedVaultStrings uses, so a translated locale shows translated card actions
                // on the iPhone too instead of English fallbacks (docs/ui-convergence-plan.md,
                // DV-03). Fallbacks are the catalogue's English defaults.
                commandWord = { word -> when (word) {
                    VaultCardCommandWord.COPY_TOKEN -> t("button_card_copy", word.fallback)
                    VaultCardCommandWord.COPY_CONTENT -> t("compose_copy_content", word.fallback)
                    VaultCardCommandWord.COPY_ACCOUNT -> t("compose_copy_account", word.fallback)
                    VaultCardCommandWord.COPY_PASSWORD -> t("compose_copy_password", word.fallback)
                    VaultCardCommandWord.PIN -> t("menu_popup_establish_pin", word.fallback)
                    VaultCardCommandWord.STEP -> t("compose_next_code", word.fallback)
                    VaultCardCommandWord.HIDE -> t("compose_hide_token", word.fallback)
                    VaultCardCommandWord.REVEAL -> t("compose_reveal_token", word.fallback)
                    VaultCardCommandWord.EMAIL_DETAILS -> t("compose_email_details", word.fallback)
                    VaultCardCommandWord.EDIT -> t("menu_popup_edit", word.fallback)
                    VaultCardCommandWord.MOVE_UP -> t("compose_move_up", word.fallback)
                    VaultCardCommandWord.MOVE_DOWN -> t("compose_move_down", word.fallback)
                } }
            ),
            emptyState = empty.copy(addEntry = t("button_add", empty.addEntry))
        )
        val controller = VaultHostWording.controller
        return VaultLocalizedWording(surface, locale = locale, controller = controller.copy(
            actionSave = t("button_save", controller.actionSave),
            copiedToClipboard = t("toast_copied_to_clipboard", controller.copiedToClipboard),
            // The duplicate-issuer dialog's words, reused from the phone's own resources (DV-12).
            duplicateIssuerTitle = t("dialog_title_duplicate_issuer", controller.duplicateIssuerTitle),
            duplicateIssuerMessageFormat = t("dialog_msg_duplicate_issuer", controller.duplicateIssuerMessageFormat),
            duplicateIssuerAddAnyway = t("button_add_anyway", controller.duplicateIssuerAddAnyway)
        ))
    }
}
