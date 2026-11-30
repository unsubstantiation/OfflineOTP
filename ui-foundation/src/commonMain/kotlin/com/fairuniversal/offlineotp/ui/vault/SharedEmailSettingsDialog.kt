package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableAddedEmailIdentityDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEmailConnectionDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEmailIdentityDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEmailSettingsDraft
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

/**
 * Shared email connection & sender identity settings editor across Android, Desktop and iOS.
 *
 * Supports editing account display name, incoming protocol/server/port/username/authentication/encryption,
 * per-identity sender display name/email/server/port/username/authentication/encryption, primary-identity
 * reassignment, staged creation of additional SMTP identities with masked credentials, and staged
 * removal of non-primary SMTP identities with undo before saving.
 */
@Composable
fun SharedEmailSettingsDialog(
    inputKey: Any,
    initial: PortableEmailSettingsDraft,
    failed: Boolean,
    errorText: String? = null,
    busy: Boolean = false,
    onSubmit: (PortableEmailSettingsDraft) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember(inputKey) { mutableStateOf(initial.withoutSecrets()) }
    val effectivePrimary = input.primaryIdentityIndex ?: 0
    val survivingCount = (input.outgoing.size - input.removedIdentities.size) + input.addedIdentities.size
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit email settings") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(PortableInputBounds.EMAIL_EDIT_WARNING)
                input.accountName?.let { name ->
                    OutlinedTextField(enabled = !busy,
                        value = name,
                        onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) input = input.copy(accountName = it) },
                        singleLine = true,
                        label = { Text("Account display name") }
                    )
                }
                Text("Protocol")
                Row {
                    listOf(0 to "IMAP", 1 to "POP").forEach { (value, label) ->
                        ForestTextAction(
                            if (input.protocol == value) "[$label]" else label,
                            enabled = !busy, onClick = { input = input.copy(protocol = value) }
                        )
                    }
                }
                SharedConnectionFields("Incoming", input.incoming, !busy) {
                    input = input.copy(incoming = it)
                }
                input.outgoing.forEachIndexed { index, connection ->
                    val title = if (index == 0) "Outgoing" else "Outgoing #${index + 1}"
                    val removed = index in input.removedIdentities
                    val isPrimary = effectivePrimary == index
                    if (removed) {
                        Text("$title marked for removal; Save deletes this identity and its credential.")
                        ForestTextAction("Undo removal", enabled = !busy, onClick = {
                            input = input.copy(removedIdentities = input.removedIdentities - index)
                        })
                    } else {
                        Row {
                            if (isPrimary) {
                                Text("$title [Primary]")
                            } else {
                                ForestTextAction("Make SMTP #${index + 1} primary", enabled = !busy, onClick = {
                                    input = input.copy(primaryIdentityIndex = index)
                                })
                            }
                            val canRemove = !isPrimary && survivingCount > 1 &&
                                (index in input.removableIdentities || input.primaryIdentityIndex != null)
                            if (canRemove) {
                                ForestTextAction("Remove SMTP #${index + 1} on Save", enabled = !busy, onClick = {
                                    input = input.copy(removedIdentities = input.removedIdentities + index)
                                })
                            }
                        }
                        input.identities?.getOrNull(index)?.let { identity ->
                            OutlinedTextField(enabled = !busy,
                                value = identity.name,
                                onValueChange = { next ->
                                    if (next.length <= PortableInputBounds.MAX_TEXT_CHARS) {
                                        input = input.copy(
                                            identities = input.identities?.mapIndexed { i, old ->
                                                if (i == index) old.copy(name = next) else old
                                            }
                                        )
                                    }
                                },
                                singleLine = true,
                                label = { Text("$title sender display name") }
                            )
                            OutlinedTextField(enabled = !busy,
                                value = identity.address,
                                onValueChange = { next ->
                                    if (next.length <= PortableInputBounds.MAX_TEXT_CHARS) {
                                        input = input.copy(
                                            identities = input.identities?.mapIndexed { i, old ->
                                                if (i == index) old.copy(address = next) else old
                                            }
                                        )
                                    }
                                },
                                singleLine = true,
                                label = { Text("$title sender email address") }
                            )
                        }
                        SharedConnectionFields(title, connection, !busy) { next ->
                            input = input.copy(
                                outgoing = input.outgoing.mapIndexed { i, old ->
                                    if (i == index) next else old
                                }
                            )
                        }
                    }
                }
                input.addedIdentities.forEachIndexed { addedIndex, added ->
                    val combinedIndex = input.outgoing.size + addedIndex
                    val title = "New outgoing #${combinedIndex + 1}"
                    val isPrimary = effectivePrimary == combinedIndex
                    Row {
                        if (isPrimary) {
                            Text("$title [Primary]")
                        } else {
                            ForestTextAction("Make new SMTP #${addedIndex + 1} primary", enabled = !busy, onClick = {
                                input = input.copy(primaryIdentityIndex = combinedIndex)
                            })
                        }
                        if (survivingCount > 1 || !isPrimary) {
                            ForestTextAction("Discard new SMTP #${addedIndex + 1}", enabled = !busy, onClick = {
                                val nextAdded = input.addedIdentities.filterIndexed { i, _ -> i != addedIndex }
                                val currentPrimary = input.primaryIdentityIndex
                                val nextPrimary = when {
                                    currentPrimary == null -> null
                                    currentPrimary == combinedIndex ->
                                        (0 until input.outgoing.size).firstOrNull { it !in input.removedIdentities }
                                            ?.takeIf { it != 0 }
                                    currentPrimary > combinedIndex -> currentPrimary - 1
                                    else -> currentPrimary
                                }
                                input = input.copy(
                                    addedIdentities = nextAdded,
                                    primaryIdentityIndex = nextPrimary
                                )
                            })
                        }
                    }
                    OutlinedTextField(enabled = !busy,
                        value = added.identity.name,
                        onValueChange = { next ->
                            if (next.length <= PortableInputBounds.MAX_TEXT_CHARS) {
                                input = input.copy(
                                    addedIdentities = input.addedIdentities.mapIndexed { i, old ->
                                        if (i == addedIndex) old.copy(identity = old.identity.copy(name = next)) else old
                                    }
                                )
                            }
                        },
                        singleLine = true,
                        label = { Text("$title sender display name") }
                    )
                    OutlinedTextField(enabled = !busy,
                        value = added.identity.address,
                        onValueChange = { next ->
                            if (next.length <= PortableInputBounds.MAX_TEXT_CHARS) {
                                input = input.copy(
                                    addedIdentities = input.addedIdentities.mapIndexed { i, old ->
                                        if (i == addedIndex) old.copy(identity = old.identity.copy(address = next)) else old
                                    }
                                )
                            }
                        },
                        singleLine = true,
                        label = { Text("$title sender email address") }
                    )
                    SharedConnectionFields(title, added.connection, !busy) { nextConn ->
                        input = input.copy(
                            addedIdentities = input.addedIdentities.mapIndexed { i, old ->
                                if (i == addedIndex) old.copy(connection = nextConn) else old
                            }
                        )
                    }
                    OutlinedTextField(enabled = !busy,
                        value = added.password,
                        onValueChange = { next ->
                            if (next.length <= PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS) {
                                input = input.copy(
                                    addedIdentities = input.addedIdentities.mapIndexed { i, old ->
                                        if (i == addedIndex) old.copy(password = next) else old
                                    }
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        label = { Text("$title password") }
                    )
                }
                if (survivingCount < PortableInputBounds.MAX_EMAIL_IDENTITIES) {
                    ForestTextAction("Add SMTP identity", enabled = !busy, onClick = {
                        val template = input.outgoing.firstOrNull()
                        val seedConnection = PortableEmailConnectionDraft(
                            host = template?.host.orEmpty(),
                            port = template?.port?.ifBlank { "587" } ?: "587",
                            encryption = template?.encryption ?: 1,
                            username = "",
                            authentication = template?.authentication?.ifBlank { "1" } ?: "1"
                        )
                        input = input.copy(
                            addedIdentities = input.addedIdentities + PortableAddedEmailIdentityDraft(
                                identity = PortableEmailIdentityDraft(),
                                connection = seedConnection,
                                password = ""
                            )
                        )
                    })
                }
                val failureMessage = errorText
                    ?: if (failed) "Could not save email settings. Check server, port and storage; original retained." else null
                SharedStatusMessage(failureMessage)
            }
        },
        confirmButton = {
            ForestTextAction(if (busy) "Saving…" else "Save", enabled = !busy, onClick = {
                val submitted = input
                input = input.withoutSecrets()
                onSubmit(submitted)
            })
        },
        dismissButton = {
            ForestTextAction("Cancel", onClick = onDismiss)
        }
    )
}

@Composable
private fun SharedConnectionFields(
    title: String,
    value: PortableEmailConnectionDraft,
    enabled: Boolean,
    change: (PortableEmailConnectionDraft) -> Unit
) {
    Text(title)
    OutlinedTextField(enabled = enabled,
        value = value.host,
        onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) change(value.copy(host = it)) },
        singleLine = true,
        label = { Text("$title server") }
    )
    OutlinedTextField(enabled = enabled,
        value = value.port,
        onValueChange = { change(value.copy(port = it.filter(Char::isDigit).take(5))) },
        singleLine = true,
        label = { Text("$title port") }
    )
    OutlinedTextField(enabled = enabled,
        value = value.username,
        onValueChange = { if (it.length <= PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS) change(value.copy(username = it)) },
        singleLine = true,
        label = { Text("$title username") }
    )
    value.authentication?.let { auth ->
        OutlinedTextField(enabled = enabled,
            value = auth,
            onValueChange = { change(value.copy(authentication = it.filter(Char::isDigit).take(10))) },
            singleLine = true,
            label = { Text("$title authentication type ID") }
        )
    }
    Row {
        listOf(0 to "SSL", 1 to "STARTTLS", 2 to "None").forEach { (mode, label) ->
            ForestTextAction(
                if (value.encryption == mode) "[$label]" else label,
                enabled = enabled, onClick = { change(value.copy(encryption = mode)) }
            )
        }
    }
}
