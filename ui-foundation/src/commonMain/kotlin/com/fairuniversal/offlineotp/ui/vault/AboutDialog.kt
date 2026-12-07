package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.portable.PortableLibraryCatalog
import com.fairuniversal.offlineotp.ui.portable.PortableLibraryNotice
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestType

/**
 * The numbers About draws with. They were literals inside the composable, which is how the page ended
 * up the one page in the vault that did not sit inside the page frame.
 */
object AboutMetrics {
    /** Around the standalone About link above the vault, before and after unlock. */
    const val NAVIGATION_ROW_HORIZONTAL_DP = 12
    const val NAVIGATION_ROW_VERTICAL_DP = 6

    /** Between the tab row and the content under it. */
    const val TAB_ROW_BOTTOM_DP = 8

    /** Between the About and Libraries tabs. */
    const val TAB_SPACING_DP = 4

    /** Between two paragraphs — denser than a page's sections, because these are one section. */
    const val PARAGRAPH_SPACING_DP = 6

    /** Above the credits heading and above the disclaimer. */
    const val GROUP_SPACING_DP = 4

    /** Around one library notice. */
    const val LIBRARY_SPACING_DP = 4

    /**
     * A dialog's body window: the tallest About may grow before it scrolls inside [SharedDialogFrame].
     *
     * A page has no window — it scrolls as a page, the way the settings and backups pages do — so this
     * is the *dialog's* number, not About's.
     */
    const val DIALOG_WINDOW_DP = 380
}

/** Shared content; only embedded build metadata and explicit external-link dispatch come from hosts. */
@Composable
fun AboutContent(
    version: String,
    onOpenLink: (String) -> Boolean,
    libraries: List<PortableLibraryNotice> = PortableLibraryCatalog.bundled,
    extraLinks: List<AboutLink> = emptyList(),
    onVersionTap: (() -> Unit)? = null,
    strings: AboutStrings = AboutStrings(),
    /**
     * Whether the body scrolls inside a bounded window ([AboutMetrics.DIALOG_WINDOW_DP]) or grows with
     * the frame that owns the scroll. A dialog's body needs the window; a page must not have one.
     */
    windowed: Boolean = true
) {
    var selectedTab by remember { mutableStateOf(0) }
    var failedLink by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = AboutMetrics.TAB_ROW_BOTTOM_DP.dp),
            horizontalArrangement = Arrangement.spacedBy(AboutMetrics.TAB_SPACING_DP.dp)
        ) {
            SharedVaultTab(label = strings.aboutTab, selected = selectedTab == 0, onClick = { selectedTab = 0 })
            SharedVaultTab(label = strings.librariesTab, selected = selectedTab == 1, onClick = { selectedTab = 1 })
        }
        val body: @Composable () -> Unit = {
            if (selectedTab == 0) {
                Text(text = strings.description, style = ForestType.body, color = ForestPalette.textPrimary)
                Text(text = strings.cryptographyLine(strings.cryptographyValue), style = ForestType.label, color = ForestPalette.textSecondary)
                Text(text = strings.networkLine(strings.networkValue), style = ForestType.label, color = ForestPalette.textSecondary)
                if (onVersionTap == null) {
                    Text(text = strings.versionLine(version), style = ForestType.label, color = ForestPalette.accent)
                } else {
                    ForestTextAction(text = strings.versionLine(version), onClick = onVersionTap)
                }
                Text(text = strings.buildTimeLine(strings.buildTimeValue), style = ForestType.label, color = ForestPalette.textSecondary)
                Text(text = AboutInfo.copyright, style = ForestType.body, color = ForestPalette.textPrimary)
                Text(text = AboutInfo.attribution, style = ForestType.body, color = ForestPalette.textSecondary)
                (AboutInfo.links + extraLinks).forEach { link ->
                    if (link.id == "author1") {
                        Spacer(modifier = Modifier.height(AboutMetrics.GROUP_SPACING_DP.dp))
                        Text(text = strings.credits, style = ForestType.label, color = ForestPalette.accent)
                    }
                    ForestTextAction(text = link.label, onClick = { failedLink = if (onOpenLink(link.url)) null else link.url })
                }
                failedLink?.let {
                    Text(
                        text = strings.linkFailed(it),
                        style = ForestType.label,
                        color = ForestPalette.warning
                    )
                }
                Spacer(modifier = Modifier.height(AboutMetrics.GROUP_SPACING_DP.dp))
                Text(text = strings.thumbnailDisclaimerHeading, style = ForestType.label, color = ForestPalette.accent)
                strings.thumbnailDisclaimer.forEach {
                    Text(text = it, style = ForestType.label, color = ForestPalette.textSecondary)
                }
                Text(
                    text = strings.thirdPartyNote,
                    style = ForestType.label,
                    color = ForestPalette.textHint
                )
            } else {
                Text(
                    text = strings.librariesIntro,
                    style = ForestType.body,
                    color = ForestPalette.textSecondary
                )
                libraries.forEach { lib ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = AboutMetrics.LIBRARY_SPACING_DP.dp)) {
                        Text(text = lib.name, style = ForestType.body, color = ForestPalette.textPrimary)
                        Text(text = lib.license, style = ForestType.label, color = ForestPalette.accent)
                        if (lib.scope.isNotEmpty()) {
                            Text(text = lib.scope, style = ForestType.label, color = ForestPalette.textHint)
                        }
                    }
                }
            }
        }
        if (windowed) {
            Column(
                modifier = Modifier.heightIn(max = AboutMetrics.DIALOG_WINDOW_DP.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AboutMetrics.PARAGRAPH_SPACING_DP.dp)
            ) { body() }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(AboutMetrics.PARAGRAPH_SPACING_DP.dp)) { body() }
        }
    }
}

@Composable
fun AboutDialog(
    version: String,
    onDismiss: () -> Unit,
    onOpenLink: (String) -> Boolean,
    libraries: List<PortableLibraryNotice> = PortableLibraryCatalog.bundled,
    strings: AboutStrings = AboutStrings()
) {
    SharedDialogFrame(
        title = strings.title,
        onDismiss = onDismiss,
        confirmLabel = strings.close,
        onConfirm = onDismiss,
        content = { AboutContent(version = version, onOpenLink = onOpenLink, libraries = libraries, strings = strings) }
    )
}

/**
 * The About page: the shared frame, then [AboutContent].
 *
 * A host that shows About as a page (rather than the [AboutDialog]) calls this, so the Back row is the
 * same one the settings and backups pages draw and its word comes from the host like theirs does.
 */
@Composable
fun SharedAboutScreen(
    version: String,
    onOpenLink: (String) -> Boolean,
    libraries: List<PortableLibraryNotice> = PortableLibraryCatalog.bundled,
    extraLinks: List<AboutLink> = emptyList(),
    onVersionTap: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    strings: AboutStrings = AboutStrings(),
    navigation: SharedNavigationStrings = SharedNavigationStrings()
) {
    // The page frame the settings, backups and hardware pages draw: the same Back row, the same
    // background, the same [PAGE_INSET_DP] inset and [PAGE_SPACING_DP] rhythm, and a page that scrolls
    // as a page instead of a 380 dp body inside it.
    SharedSurfacePage(
        title = strings.title,
        sections = emptyList(),
        onAction = {},
        onBack = onBack,
        navigation = navigation,
        fields = {
            AboutContent(
                version = version, onOpenLink = onOpenLink, libraries = libraries,
                extraLinks = extraLinks, onVersionTap = onVersionTap, strings = strings,
                windowed = false
            )
        }
    )
}

/** Direct navigation, outside the vault: available both before and after unlock. */
@Composable
fun AboutNavigation(onAbout: () -> Unit, strings: AboutStrings = AboutStrings(),
                    content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(modifier = Modifier.padding(
            horizontal = AboutMetrics.NAVIGATION_ROW_HORIZONTAL_DP.dp,
            vertical = AboutMetrics.NAVIGATION_ROW_VERTICAL_DP.dp
        )) {
            ForestTextAction(text = strings.aboutTab, onClick = onAbout, contentDescription = strings.title)
        }
        Box(Modifier.weight(1f)) { content() }
    }
}
