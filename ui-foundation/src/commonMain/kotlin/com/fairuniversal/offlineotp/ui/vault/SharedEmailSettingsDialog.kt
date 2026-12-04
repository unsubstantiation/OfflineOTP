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
    strings: EmailDialogStrings = EmailDialogStrings(),
    onSubmit: (PortableEmailSettingsDraft) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember(inputKey) { mutableStateOf(initial.withoutSecrets()) }
    val effectivePrimary = input.primaryIdentityIndex ?: 0
    val survivingCount = (input.outgoing.size - input.removedIdentities.size) + input.addedIdentities.size
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.settingsTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(PortableInputBounds.EMAIL_EDIT_WARNING)
                input.accountName?.let { name ->
                    OutlinedTextField(enabled = !busy,
                        value = name,
                        onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) input = input.copy(accountName = it) },
                        singleLine = true,
                        label = { Text(strings.accountDisplayName) }
                    )
                }
                Text(strings.protocolField)
                Row {
                    listOf(0 to "IMAP", 1 to "POP").forEach { (value, label) ->
                        ForestTextAction(
                            if (input.protocol == value) "[$label]" else label,
                            enabled = !busy, onClick = { input = input.copy(protocol = value) }
                        )
                    }
                }
                SharedConnectionFields(strings, strings.incomingSection, input.incoming, !busy) {
                    input = input.copy(incoming = it)
                }
                input.outgoing.forEachIndexed { index, connection ->
                    val title = strings.outgoingTitle(index + 1)
                    val removed = index in input.removedIdentities
                    val isPrimary = effectivePrimary == index
                    if (removed) {
                        Text(strings.markedForRemoval(title))
                        ForestTextAction(strings.undoRemoval, enabled = !busy, onClick = {
                            input = input.copy(removedIdentities = input.removedIdentities - index)
                        })
                    } else {
                        Row {
                            if (isPrimary) {
                                Text(strings.primaryTitle(title))
                            } else {
                                ForestTextAction(strings.makePrimary(index + 1), enabled = !busy, onClick = {
                                    input = input.copy(primaryIdentityIndex = index)
                                })
                            }
                            val canRemove = !isPrimary && survivingCount > 1 &&
                                (index in input.removableIdentities || input.primaryIdentityIndex != null)
                            if (canRemove) {
                                ForestTextAction(strings.removeOnSave(index + 1), enabled = !busy, onClick = {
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
                                label = { Text(strings.senderDisplayName(title)) }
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
                                label = { Text(strings.senderAddress(title)) }
                            )
                        }
                        SharedConnectionFields(strings, title, connection, !busy) { next ->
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
                    val title = strings.newOutgoing(combinedIndex + 1)
                    val isPrimary = effectivePrimary == combinedIndex
                    Row {
                        if (isPrimary) {
                            Text(strings.primaryTitle(title))
                        } else {
                            ForestTextAction(strings.makeNewPrimary(addedIndex + 1), enabled = !busy, onClick = {
                                input = input.copy(primaryIdentityIndex = combinedIndex)
                            })
                        }
                        if (survivingCount > 1 || !isPrimary) {
                            ForestTextAction(strings.discardNew(addedIndex + 1), enabled = !busy, onClick = {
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
                        label = { Text(strings.senderDisplayName(title)) }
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
                        label = { Text(strings.senderAddress(title)) }
                    )
                    SharedConnectionFields(strings, title, added.connection, !busy) { nextConn ->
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
                        label = { Text(strings.passwordFor(title)) }
                    )
                }
                if (survivingCount < PortableInputBounds.MAX_EMAIL_IDENTITIES) {
                    ForestTextAction(strings.addIdentity, enabled = !busy, onClick = {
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
                    ?: if (failed) strings.settingsFailure else null
                SharedStatusMessage(failureMessage)
            }
        },
        confirmButton = {
            ForestTextAction(if (busy) strings.saving else strings.save, enabled = !busy, onClick = {
                val submitted = input
                input = input.withoutSecrets()
                onSubmit(submitted)
            })
        },
        dismissButton = {
            ForestTextAction(strings.cancel, onClick = onDismiss)
        }
    )
}

@Composable
private fun SharedConnectionFields(
    strings: EmailDialogStrings,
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
        label = { Text(strings.serverField(title)) }
    )
    OutlinedTextField(enabled = enabled,
        value = value.port,
        onValueChange = { change(value.copy(port = it.filter(Char::isDigit).take(5))) },
        singleLine = true,
        label = { Text(strings.portField(title)) }
    )
    OutlinedTextField(enabled = enabled,
        value = value.username,
        onValueChange = { if (it.length <= PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS) change(value.copy(username = it)) },
        singleLine = true,
        label = { Text(strings.usernameField(title)) }
    )
    value.authentication?.let { auth ->
        OutlinedTextField(enabled = enabled,
            value = auth,
            onValueChange = { change(value.copy(authentication = it.filter(Char::isDigit).take(10))) },
            singleLine = true,
            label = { Text(strings.authTypeField(title)) }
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
