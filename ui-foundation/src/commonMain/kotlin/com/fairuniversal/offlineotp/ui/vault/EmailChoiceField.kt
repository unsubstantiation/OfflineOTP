package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.vault.ForestDropdownMenu
import com.fairuniversal.offlineotp.ui.vault.ForestDropdownMenuItem
import com.fairuniversal.offlineotp.ui.vault.ForestOutlinedButton
import com.fairuniversal.offlineotp.ui.vault.ForestText

/**
 * One compact selector shared by email creation and editing. Unknown imported values stay visible.
 *
 * The button's line was `"$label: $value"` and its fallback `"Unknown ($value)"`, both built here — so the colon
 * (which a language may not use, or may surround differently) and the word "Unknown" were decided in Kotlin.
 * [line] and [unknown] are the seams; the dialogs pass theirs. [options] pairs travel with their own labels
 * because the choice words are the value's too — see [emailEncryptionOptions].
 */
@Composable
fun EmailChoiceField(label: String, value: String, options: List<Pair<String, String>>, enabled: Boolean = true,
                     line: (String, String) -> String = { prefix, shown -> "$prefix: $shown" },
                     unknown: (String) -> String = { raw -> "Unknown ($raw)" },
                     onChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        ForestOutlinedButton(enabled = enabled, onClick = { expanded = true }) {
            ForestText(line(label, options.firstOrNull { it.first == value }?.second ?: unknown(value)))
        }
        ForestDropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            options.forEach { (key, text) ->
                ForestDropdownMenuItem(enabled = enabled, text = { ForestText(text) }, onClick = { expanded = false; onChange(key) })
            }
        }
    }
}
/** IMAP and POP3 are protocol names, not words: no language spells them differently. */
val EMAIL_PROTOCOL_OPTIONS = listOf("0" to "IMAP", "1" to "POP3")

/**
 * SSL and STARTTLS are also protocol names, but the third choice is a sentence — "None (unencrypted)" — so it
 * comes in as the value's word rather than being written here.
 */
fun emailEncryptionOptions(noneLabel: String): List<Pair<String, String>> =
    listOf("0" to "SSL", "1" to "STARTTLS", "2" to noneLabel)
