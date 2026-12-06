package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestType

/** Engine-free full-page backup overview. Hosts own format availability, picker I/O and task state. */
@Composable
fun SharedBackupScreen(
    title: String,
    description: String,
    groups: List<PortableToolGroup>,
    warning: String,
    busy: Boolean,
    onSelectTool: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    navigation: SharedNavigationStrings = SharedNavigationStrings()
) {
    SharedVaultToolsScreen(title, description, groups, warning, busy, onSelectTool, onBack, navigation)
}

/**
 * Shared full-page grouped settings/tools surface; format and platform policy stay in the host.
 *
 * A host that shows this page *over* its main screen supplies [onBack] and gets the shared page
 * navigation above the body; a host that reaches the page some other way leaves it null and the page
 * has no Back control, as before.
 */
@Composable
fun SharedVaultToolsScreen(
    title: String,
    description: String,
    groups: List<PortableToolGroup>,
    warning: String,
    busy: Boolean,
    onSelectTool: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    navigation: SharedNavigationStrings = SharedNavigationStrings()
) {
    SharedPageNavigation(onBack = onBack, strings = navigation) {
        Column(
            modifier = Modifier.fillMaxSize().background(ForestPalette.backgroundDeep)
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = title, style = ForestType.title, color = ForestPalette.textPrimary)
            Text(text = description, style = ForestType.body, color = ForestPalette.textSecondary)
            if (busy) LinearProgressIndicator()
            SharedVaultToolGroups(groups = groups, message = warning, enabled = !busy, onSelectTool = onSelectTool)
        }
    }
}
