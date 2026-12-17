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
    val locale: String? = null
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
    private var epoch = 0L
    var active by mutableStateOf(true)
        private set

    fun open(page: VaultSecondaryPage) {
        if (!active) return
        epoch++
        this.page = page
    }

    /** Lazy projection: no secondary-page rows, wording or callbacks are built at the vault root. */
    fun request(project: (VaultSecondaryPage, () -> Unit) -> VaultSecondaryPresentation?): VaultSecondaryPresentation? {
        if (!active) return null
        val selected = page ?: return null
        val ticket = epoch
        val request = project(selected) {
            if (active && epoch == ticket && page == selected) {
                epoch++
                page = null
            }
        }
        return request.takeIf { active && epoch == ticket && page == selected }
    }

    fun close() {
        active = false
        epoch++
        page = null
    }

    override fun toString(): String = "VaultPageNavigation(redacted)"
}

/** A page replaces the vault body; transient dialogs remain in their existing common owners. */
@Composable
fun VaultWorkspaceContent(
    navigation: VaultPageNavigation,
    page: (VaultSecondaryPage, () -> Unit) -> VaultSecondaryPresentation?,
    vault: @Composable () -> Unit
) {
    if (!navigation.active) return
    if (navigation.page == null) {
        vault()
    } else {
        val request = navigation.request(page)
        if (request != null) VaultSecondaryPageContent(
            body = request.body,
            groups = request.groups,
            onSelectTool = request.onSelectTool,
            onBack = request.onBack,
            words = request.words,
            busy = request.busy,
            locale = request.locale
        )
    }
}
