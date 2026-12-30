package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

/** Engine-free hardware management page. Native hosts own discovery, expiry and device authority. */
@Composable
fun SharedHardwareKeysScreen(
    inputKey: Any,
    title: String,
    introduction: String,
    passwordLabel: String,
    groups: List<PortableToolGroup>,
    status: String,
    busy: Boolean,
    onSelectTool: (String, CharArray) -> Unit
) {
    var password by remember(inputKey) { mutableStateOf("") }
    SharedSurfacePage(
        title = title,
        description = introduction,
        sections = groups.filter { it.items.isNotEmpty() }.map { group ->
            SurfaceSection(group.title, group.items.map { it.asSurfaceRow() })
        },
        warning = status,
        busy = busy,
        onAction = { key ->
            val submitted = password.toCharArray()
            password = ""
            try { onSelectTool(key, submitted) } finally { submitted.fill('\u0000') }
        },
        fields = {
            ForestTextField(
                value = password,
                onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it },
                enabled = !busy,
                label = { ForestText(text = passwordLabel) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation()
            )
        }
    )
}
