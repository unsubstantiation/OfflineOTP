package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.Utilities.EmailIdentityInput
import com.fairuniversal.offlineotp.ui.portable.PortableAddedEmailIdentityDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEmailConnectionDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEmailIdentityDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEmailSettingsDraft
import com.fairuniversal.offlineotp.Utilities.EmailSettingsInput
import com.fairuniversal.offlineotp.Utilities.EmailConnectionInput
import com.fairuniversal.offlineotp.Utilities.AddedEmailIdentityInput

/** Thin `:ui` adapter mapping [EmailSettingsInput] onto [SharedEmailSettingsDialog] in `:ui-foundation`. */
@Composable
fun EmailSettingsDialog(
    inputKey: Any,
    initial: EmailSettingsInput,
    failed: Boolean,
    onSubmit: (EmailSettingsInput) -> Unit,
    onDismiss: () -> Unit,
    errorText: String? = null,
    strings: EmailDialogStrings = EmailDialogWording.of()
) {
    EmailEditorSurfaceContent(emailSettingsPresentation(
        inputKey = inputKey,
        initial = initial,
        failed = failed,
        onSubmit = onSubmit,
        onDismiss = onDismiss,
        errorText = errorText,
        strings = strings
    ))
}

private fun EmailConnectionInput.toPortable(): PortableEmailConnectionDraft = PortableEmailConnectionDraft(
    host = host,
    port = port,
    encryption = encryption,
    username = username,
    authentication = authentication
)

private fun PortableEmailConnectionDraft.toModel(): EmailConnectionInput = EmailConnectionInput(
    host = host,
    port = port,
    encryption = encryption,
    username = username,
    authentication = authentication
)

internal fun EmailSettingsInput.toPortable(): PortableEmailSettingsDraft = PortableEmailSettingsDraft(
    protocol = protocol,
    incoming = incoming.toPortable(),
    outgoing = outgoing.map { it.toPortable() },
    identities = identities?.map { PortableEmailIdentityDraft(name = it.name, address = it.address) },
    accountName = accountName,
    removedIdentities = removedIdentities,
    removableIdentities = removableIdentities,
    primaryIdentityIndex = primaryIdentityIndex,
    addedIdentities = addedIdentities.map { added ->
        PortableAddedEmailIdentityDraft(
            identity = PortableEmailIdentityDraft(
                name = added.identity.name,
                address = added.identity.address
            ),
            connection = added.connection.toPortable(),
            password = ""
        )
    }
)

internal fun PortableEmailSettingsDraft.toModel(): EmailSettingsInput = EmailSettingsInput(
    protocol = protocol,
    incoming = incoming.toModel(),
    outgoing = outgoing.map { it.toModel() },
    identities = identities?.map { EmailIdentityInput(name = it.name, address = it.address) },
    accountName = accountName,
    removedIdentities = removedIdentities,
    removableIdentities = removableIdentities,
    primaryIdentityIndex = primaryIdentityIndex,
    addedIdentities = addedIdentities.map { added ->
        AddedEmailIdentityInput(
            identity = EmailIdentityInput(
                name = added.identity.name,
                address = added.identity.address
            ),
            connection = added.connection.toModel(),
            password = added.password
        )
    }
)

/** Pure JVM value/effect projection; common code selects whether this request is needed. */
fun emailSettingsPresentation(
    inputKey: Any,
    initial: EmailSettingsInput,
    failed: Boolean,
    onSubmit: (EmailSettingsInput) -> Unit,
    onDismiss: () -> Unit,
    errorText: String? = null,
    strings: EmailDialogStrings = EmailDialogWording.of()
): EmailEditorSurface.Connections {
    return EmailEditorSurface.Connections(
        inputKey = inputKey,
        initial = initial.toPortable(),
        failed = failed,
        errorText = errorText,
        strings = strings,
        onSubmit = { draft -> onSubmit(draft.toModel()) },
        onDismiss = onDismiss
    )
}
