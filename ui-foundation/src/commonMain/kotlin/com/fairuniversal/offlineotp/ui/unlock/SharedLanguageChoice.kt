package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.portable.ComposeLocales
import com.fairuniversal.offlineotp.ui.portable.PortableLocale
import com.fairuniversal.offlineotp.ui.portable.PortablePageChrome
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.vault.ForestDropdownMenu
import com.fairuniversal.offlineotp.ui.vault.ForestDropdownMenuItem
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextAction
import com.fairuniversal.offlineotp.ui.vault.SharedWordingLocale

/**
 * The first-run language choice.
 *
 * First run is the worst moment to be stuck in a language one cannot read: the settings page that
 * carries the same choice is behind the vault this wizard has not created yet. So the welcome step
 * carries the row itself, above the only field the wizard asks for. The rows and their words are
 * shared — a host supplies storage (where the value is saved, and what its own wording does next),
 * never a language list of its own. [PortableLocale.CHOICES] stays the one list, in the one order,
 * because it is what the settings dialog offers on every build.
 *
 * The language names are native names and are never translated: someone who cannot read the current
 * language has to recognise their own. Only the row's label and the "System default" row are words.
 */

/** The row's words. English defaults for previews, tests and hosts without a catalogue. */
data class SharedLanguageChoiceStrings(
    val label: String = "Language",
    val systemDefault: String = "System default"
)

/** The catalogue's words for the row, in the language the host published. */
object SharedLanguageChoiceWording {
    fun of(locale: String? = SharedWordingLocale.tag): SharedLanguageChoiceStrings {
        val defaults = SharedLanguageChoiceStrings()
        return SharedLanguageChoiceStrings(
            label = ComposeLocales.of(locale, "settings_title_lang") ?: defaults.label,
            systemDefault = PortablePageChrome.systemDefaultLanguage(locale)
        )
    }
}

/**
 * Which row a stored `pref_lang` value is, and what each row writes back.
 *
 * A stored value is the tag the picker has always written (`system`, `de`, the legacy `pt_BR`,
 * `in`, `iw`, `zh_CN`, `zh_TW`), so the comparison normalizes both sides: `pt-BR` and `pt_BR` are
 * one row, and so are `he` and `iw`. A value the list does not know — or none at all — is shown as
 * the system row, which is where the app's wording falls back to the OS anyway.
 */
object SharedLanguageChoice {
    /** Every row in display order: the system row first, then each language in its own words. */
    fun rows(strings: SharedLanguageChoiceStrings = SharedLanguageChoiceWording.of()): List<PortableLocale.Choice> =
        PortableLocale.CHOICES.map { choice ->
            if (choice.tag == PortableLocale.SYSTEM) PortableLocale.Choice(choice.tag, strings.systemDefault)
            else choice
        }

    /** The selected row for a stored value; row 0 (system) when nothing is stored or it is unknown. */
    fun indexOf(stored: String?, rows: List<PortableLocale.Choice>): Int {
        val tag = PortableLocale.normalize(stored)
        if (tag == null || tag == PortableLocale.SYSTEM) return 0
        val index = rows.indexOfFirst { PortableLocale.normalize(it.tag) == tag }
        return if (index < 0) 0 else index
    }

    /** The word the row's action shows for the stored value. */
    fun labelOf(stored: String?, rows: List<PortableLocale.Choice>): String =
        rows.getOrNull(indexOf(stored, rows))?.label ?: ""
}

/**
 * A host's half of the row: the value it starts from, and where a choice goes.
 *
 * The wizard only reports the tag the user picked; saving it, rewording the window and any host
 * restart stay with the host, exactly as the same choice does in settings. [enabled] is false while
 * the step is busy or completed, so a language switch cannot race a provisioning task.
 */
class SharedLanguageSelection(
    val selected: String,
    val onChoose: (String) -> Unit,
    val enabled: Boolean = true
)

/** The row itself: its label, the current language's own name, and every row behind it. */
@Composable
fun SharedLanguageRow(
    selection: SharedLanguageSelection,
    strings: SharedLanguageChoiceStrings = SharedLanguageChoiceWording.of(),
    rows: List<PortableLocale.Choice> = SharedLanguageChoice.rows(strings)
) {
    var expanded by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        ForestText(text = strings.label, style = ForestType.body, color = ForestPalette.textSecondary)
        Box {
            ForestTextAction(
                text = SharedLanguageChoice.labelOf(selection.selected, rows),
                onClick = { expanded = true },
                enabled = selection.enabled)
            // One menu, opened by the language currently in force, with every row in its own words.
            ForestDropdownMenu(expanded = expanded && selection.enabled, onDismissRequest = { expanded = false }) {
                rows.forEach { row ->
                    ForestDropdownMenuItem(enabled = selection.enabled, text = { ForestText(row.label) },
                        onClick = { expanded = false; selection.onChoose(row.tag) })
                }
            }
        }
    }
}
