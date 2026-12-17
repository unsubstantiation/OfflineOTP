package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.portable.VaultPageBody
import com.fairuniversal.offlineotp.ui.portable.VaultSettingsStrings

/** Route identity uses the common navigation catalogue, never translated headings. */
enum class VaultSecondaryPage(val route: com.fairuniversal.offlineotp.ui.portable.VaultRoute) {
    SETTINGS(com.fairuniversal.offlineotp.ui.portable.VaultRoute.SETTINGS),
    BACKUPS(com.fairuniversal.offlineotp.ui.portable.VaultRoute.BACKUPS);

    val body: VaultPageBody get() = route.body
    val sections: List<String> get() = body.sections
}

/** Values/effects for the common secondary-page renderer; no engine/session objects. */
class VaultSecondaryPresentation(
    val body: VaultPageBody,
    val groups: List<PortableToolGroup>,
    val onSelectTool: (String) -> Unit,
    val onBack: () -> Unit,
    val words: VaultSettingsStrings,
    val busy: Boolean = false,
    val locale: String? = null,
    val warning: String = ""
) {
    override fun toString(): String = "VaultSecondaryPresentation(redacted)"
}

/**
 * Common page-versus-vault navigation. A Back callback belongs to the page opening that produced
 * it, not a later visit to the same page. Native adapters still decide whether an open is authorized.
 */
class VaultPageNavigation {
    var page by mutableStateOf<VaultSecondaryPage?>(null)
        private set
    var aboutOpen by mutableStateOf(false)
        private set
    private var epoch by mutableStateOf(0L)
    var active by mutableStateOf(true)
        private set

    fun open(page: VaultSecondaryPage) {
        if (!active) return
        epoch++
        aboutOpen = false
        this.page = page
    }

    /** About replaces, rather than covers, the current page. Back restores its parent. */
    fun openAbout() {
        if (!active || aboutOpen) return
        epoch++
        aboutOpen = true
    }

    fun aboutBack(): () -> Unit {
        val ticket = epoch
        return {
            if (active && aboutOpen && epoch == ticket) {
                epoch++
                aboutOpen = false
            }
        }
    }

    /** Lazy projection: no secondary-page rows, wording or callbacks are built at the vault root. */
    fun request(project: (VaultSecondaryPage, () -> Unit) -> VaultSecondaryPresentation?): VaultSecondaryPresentation? {
        if (!active || aboutOpen) return null
        val selected = page ?: return null
        val ticket = epoch
        val request = project(selected) {
            if (active && epoch == ticket && page == selected) {
                epoch++
                page = null
            }
        }
        val current = request.takeIf { active && epoch == ticket && page == selected } ?: return null
        return VaultSecondaryPresentation(
            body = current.body,
            groups = current.groups,
            onSelectTool = { key ->
                if (active && epoch == ticket && page == selected) current.onSelectTool(key)
            },
            onBack = current.onBack,
            words = current.words,
            busy = current.busy,
            locale = current.locale,
            warning = current.warning
        )
    }

    fun close() {
        active = false
        aboutOpen = false
        epoch++
        page = null
    }

    override fun toString(): String = "VaultPageNavigation(redacted)"
}

/** A page replaces the vault body; transient dialogs remain in their existing common owners. */
@Composable
fun VaultWorkspaceContent(
    navigation: VaultPageNavigation,
    about: (() -> Unit) -> SettingsSurface.AboutPage,
    overlays: @Composable () -> Unit = {},
    page: (VaultSecondaryPage, () -> Unit) -> VaultSecondaryPresentation?,
    vault: @Composable () -> Unit
) {
    if (!navigation.active) return
    val aboutPage = if (navigation.aboutOpen) about(navigation.aboutBack()) else null
    val selected = navigation.page != null
    val request = navigation.request(page)
    // Never fall through to the vault when a selected page cannot be authorized.
    if (!navigation.active || (selected && request == null && aboutPage == null)) return
    OfflineOtpWorkspace(
        showPage = selected || aboutPage != null,
        page = {
            if (aboutPage != null) SettingsSurfaceContent(aboutPage)
            else if (request != null) VaultWorkspacePage(request)
        },
        overlays = overlays,
        vault = vault
    )
}

/** Shared page root for embedded navigation and native activity windows alike. */
@Composable
fun VaultWorkspacePage(
    request: VaultSecondaryPresentation,
    notice: String = "",
    onDismissNotice: () -> Unit = {}
) {
    SharedFeedbackPage(notice, onDismissNotice) {
        VaultSecondaryPageContent(
            body = request.body,
            groups = request.groups,
            onSelectTool = request.onSelectTool,
            onBack = request.onBack,
            words = request.words,
            busy = request.busy,
            locale = request.locale,
            warning = request.warning
        )
    }
}

/** One unlocked composition tree. Replacing the vault removes its focus targets and
 * accessibility nodes; a dialog alone keeps the current screen mounted underneath. */
@Composable
fun OfflineOtpWorkspace(
    showPage: Boolean = false,
    page: @Composable () -> Unit = {},
    overlays: @Composable () -> Unit = {},
    vault: @Composable () -> Unit
) {
    OfflineOtpApp(AppDestination.Workspace(showPage, page, overlays, vault))
}

/** Ephemeral by construction: a locked destination cannot retain workspace callbacks.
 * Hosts revoke the old destination on session loss; no destination is saved or restored. */
internal sealed class AppDestination {
    class Locked(val surface: com.fairuniversal.offlineotp.ui.unlock.StartupSurface) : AppDestination()
    class Workspace(
        val showPage: Boolean,
        val page: @Composable () -> Unit,
        val overlays: @Composable () -> Unit,
        val vault: @Composable () -> Unit
    ) : AppDestination()

    final override fun toString() = "AppDestination(redacted)"
}

@Composable
internal fun OfflineOtpApp(destination: AppDestination) {
    com.fairuniversal.offlineotp.ui.theme.ForestTheme {
        when (destination) {
            is AppDestination.Locked ->
                com.fairuniversal.offlineotp.ui.unlock.StartupBody(destination.surface)
            is AppDestination.Workspace -> with(destination) {
                if (showPage) page() else vault()
                overlays()
            }
        }
    }
}
