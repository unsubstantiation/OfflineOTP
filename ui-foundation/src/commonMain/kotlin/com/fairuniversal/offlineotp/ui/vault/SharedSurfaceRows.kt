package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.portable.PortableRow
import com.fairuniversal.offlineotp.ui.portable.PortableToolItem
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.vault.ForestCheckbox
import com.fairuniversal.offlineotp.ui.vault.ForestLinearProgressIndicator
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

/**
 * The one layout for a list of settings, backup and operation rows — on every build, in a page and
 * in a dialog.
 *
 * Two hosts used to draw this list themselves. Android's and the desktop's pages ran
 * `SharedVaultToolGroups` over `PortableToolGroup`s, while the iPhone's row-based surfaces ran
 * `PortableRowView` over `PortableRow`s inside their own dialog: the same rows, drawn twice, with
 * different spacing (8 dp between every row versus none, 2 dp after a group versus 10 dp between
 * groups), a different header gap (8 dp versus 4 dp) and a different action shape (a text action
 * when a row had no detail, versus a full-width row for every row). Neither renderer could draw the
 * other's rows: toggles and inline fields existed only on the iPhone, and nothing else could show a
 * page's value column.
 *
 * Both contracts still describe their rows in their own vocabulary — that is what the contract is
 * for — and both are projected onto [SurfaceRow] here, so there is exactly one place that decides
 * what a row looks like. [SurfaceRowMetrics] names the numbers, so a guard can compare them instead
 * of trusting two files to agree.
 */
enum class SurfaceRowKind {
    /** Presses something. Draws as a text action when it has no detail or value, else as a full row. */
    ACTION,

    /** Shows something; never presses, even when the contract marks it interactive. */
    INFO,

    /** A two-state row: the label on the left, the checkbox on the right. */
    TOGGLE,

    /** An inline single-line text field; [SurfaceRow.secure] masks what it holds. */
    FIELD
}

/**
 * One row, whichever contract it came from.
 *
 * [key] is the identifier the host's dispatch already answers: the row is drawn here and answered
 * there, with no translation table in between.
 */
class SurfaceRow(
    val key: String,
    val title: String,
    val detail: String = "",
    val value: String = "",
    val enabled: Boolean = true,
    val kind: SurfaceRowKind = SurfaceRowKind.ACTION,
    val checked: Boolean = false,
    val secure: Boolean = false
)

/** A titled group of [SurfaceRow]s. A body never invents a section. */
class SurfaceSection(val title: String, val rows: List<SurfaceRow>)

/** A row that came from a page/tools catalogue (Android, desktop and the iPhone's pages). */
fun PortableToolItem.asSurfaceRow(): SurfaceRow = SurfaceRow(
    key = key,
    title = label,
    detail = detail,
    value = value,
    enabled = enabled,
    kind = if (interactive) SurfaceRowKind.ACTION else SurfaceRowKind.INFO
)

/** A row that came from a portable surface dialog: every kind the iPhone already drew. */
fun PortableRow.asSurfaceRow(): SurfaceRow = SurfaceRow(
    key = key,
    title = title,
    detail = detail,
    value = value,
    enabled = enabled,
    kind = when (kind) {
        PortableRow.KIND_INFO -> SurfaceRowKind.INFO
        PortableRow.KIND_TOGGLE -> SurfaceRowKind.TOGGLE
        PortableRow.KIND_TEXT, PortableRow.KIND_SECURE -> SurfaceRowKind.FIELD
        else -> SurfaceRowKind.ACTION
    },
    checked = checked,
    secure = kind == PortableRow.KIND_SECURE
)

/**
 * The metrics every row list uses. Named rather than spelled at each call site so the page and the
 * dialog cannot drift apart again, and so the guards can compare them.
 */
object SurfaceRowMetrics {
    /** Between two sections. */
    const val SECTION_SPACING_DP = 6

    /** Between a section's title and its first row. */
    const val TITLE_SPACING_DP = 2

    /** Between two rows of one section. */
    const val ROW_SPACING_DP = 1

    /** Inside a row that carries a detail or a value. */
    const val ROW_VERTICAL_PADDING_DP = 2

    /** Inside a row that only shows text. */
    const val INFO_VERTICAL_PADDING_DP = 1

    /** Around an inline field. */
    const val FIELD_VERTICAL_PADDING_DP = 1

    /** A sheet's scroll window: the tallest a row list may grow before it scrolls inside the dialog. */
    const val DIALOG_MAX_HEIGHT_DP = 400

    /** Between a dialog body's own elements: a paragraph, then the field or row under it. */
    const val DIALOG_CONTENT_SPACING_DP = 4

    /** Between the scrim and the card, and around the card's own content. */
    const val DIALOG_INSET_DP = 24

    /** The card's padding. Material's dialog uses the same 24 dp; the frame states it once. */
    const val DIALOG_CARD_PADDING_DP = 20

    /** The vertical half of [DIALOG_CARD_PADDING_DP]. */
    const val DIALOG_CARD_VERTICAL_PADDING_DP = 10

    /** The vertical half of [DIALOG_INSET_DP]. */
    const val DIALOG_INSET_VERTICAL_DP = 12

    /**
     * The card's reading width. Material's dialog grew to whatever the window allowed, so the same
     * warning wrapped on a phone and ran as one long line on a desktop; a shared card stops at a
     * width a paragraph can be read at and lets the body scroll instead.
     */
    const val DIALOG_MAX_WIDTH_DP = 480

    /** Between the two dialog actions, which are chips rather than Material buttons. */
    const val DIALOG_ACTION_SPACING_DP = 8
}

/**
 * The one frame for a secondary page: navigation, background, title, prose, a page-specific control,
 * progress, then the row list.
 *
 * `SharedVaultToolsScreen` (settings, backups) and `SharedHardwareKeysScreen` each spelled this
 * column out — the same `backgroundDeep`, the same 16 dp inset, the same 12 dp spacing, the same
 * order — which is how a page can end up different from the page beside it. A host that wants the
 * rows as a page instead of a sheet now supplies a title and gets the frame it already knows.
 */
@Composable
fun SharedSurfacePage(
    title: String,
    description: String = "",
    sections: List<SurfaceSection>,
    warning: String = "",
    busy: Boolean = false,
    onAction: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    navigation: SharedNavigationStrings = SharedNavigationStrings(),
    /** A control this page owns between the prose and the rows, such as the hardware PIN field. */
    fields: (@Composable () -> Unit)? = null
) {
    SharedPageNavigation(onBack = onBack, enabled = !busy, strings = navigation) {
        Column(
            modifier = Modifier.fillMaxSize().background(ForestPalette.backgroundDeep)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PAGE_INSET_DP.dp, vertical = PAGE_INSET_VERTICAL_DP.dp),
            verticalArrangement = Arrangement.spacedBy(PAGE_SPACING_DP.dp)
        ) {
            ForestText(text = title, style = ForestType.title, color = ForestPalette.textPrimary)
            if (description.isNotEmpty()) {
                ForestText(text = description, style = ForestType.body, color = ForestPalette.textSecondary)
            }
            fields?.invoke()
            if (busy) ForestLinearProgressIndicator()
            SharedSurfaceBody(sections = sections, enabled = !busy, message = warning, onAction = onAction)
        }
    }
}

/** The inset and spacing every secondary page uses; named here, not at each page. */
const val PAGE_INSET_DP = 16
const val PAGE_INSET_VERTICAL_DP = 8
const val PAGE_SPACING_DP = 6

/**
 * Draws [sections] as one list: section title, its rows, [SurfaceRowMetrics] apart, then [message].
 *
 * A page and a dialog frame this the same way; only the frame differs. [enabled] is the surface's
 * own busy/authority state and only ever removes an action — it never hides a row the host put here.
 */
@Composable
fun SharedSurfaceBody(
    sections: List<SurfaceSection>,
    enabled: Boolean = true,
    message: String = "",
    onChange: (String, String) -> Unit = { _, _ -> },
    onAction: (String) -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(SurfaceRowMetrics.SECTION_SPACING_DP.dp)) {
        for (section in sections) {
            if (section.rows.isEmpty()) continue
            Column(verticalArrangement = Arrangement.spacedBy(SurfaceRowMetrics.TITLE_SPACING_DP.dp)) {
                if (section.title.isNotEmpty()) {
                    ForestText(text = section.title, style = ForestType.label, color = ForestPalette.accent)
                }
                Column(verticalArrangement = Arrangement.spacedBy(SurfaceRowMetrics.ROW_SPACING_DP.dp)) {
                    for (row in section.rows) SharedSurfaceRow(row, enabled, onChange, onAction)
                }
            }
        }
        SharedStatusMessage(message)
    }
}

/**
 * A two-state row, drawn by [SharedSurfaceRow] — the same row a settings page's toggles draw.
 *
 * Nine dialogs spelled this out for themselves before — a row holding a checkbox and a label — with the
 * checkbox on the left in most of them and on the right in the page's, an 8 dp gap here and none
 * there, and 4 dp of vertical padding or 8 or none, per file. One concept, one renderer: the label
 * on the left, the checkbox on the right, [SurfaceRowMetrics] around it.
 */
@Composable
fun SharedToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    detail: String = "",
    onCheckedChange: (Boolean) -> Unit
) {
    SharedSurfaceRow(
        row = SurfaceRow(
            key = "", title = label, detail = detail,
            enabled = enabled, kind = SurfaceRowKind.TOGGLE, checked = checked
        ),
        enabled = enabled,
        onAction = { if (enabled) onCheckedChange(!checked) }
    )
}

/** One row of a [SharedSurfaceBody]. Every kind draws here and nowhere else. */
@Composable
fun SharedSurfaceRow(
    row: SurfaceRow,
    enabled: Boolean = true,
    onChange: (String, String) -> Unit = { _, _ -> },
    onAction: (String) -> Unit = {}
) {
    val active = enabled && row.enabled
    val hover = rememberForestHover()
    when (row.kind) {
        SurfaceRowKind.INFO -> Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = SurfaceRowMetrics.INFO_VERTICAL_PADDING_DP.dp)
        ) {
            ForestText(text = row.title, style = ForestType.body, color = ForestPalette.textPrimary)
            if (row.detail.isNotEmpty()) {
                ForestText(text = row.detail, style = ForestType.label, color = ForestPalette.textSecondary)
            }
            if (row.value.isNotEmpty()) {
                ForestText(text = row.value, style = ForestType.label, color = ForestPalette.textSecondary)
            }
        }

        SurfaceRowKind.TOGGLE -> Row(
            modifier = Modifier.fillMaxWidth().forestHover(hover, enabled = active)
                .clickable(active) { if (active) onAction(row.key) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                ForestText(text = row.title, style = ForestType.body,
                    color = if (active) ForestPalette.textPrimary else ForestPalette.textHint)
                if (row.detail.isNotEmpty()) {
                    ForestText(text = row.detail, style = ForestType.label, color = ForestPalette.textSecondary)
                }
            }
            ForestCheckbox(checked = row.checked, onCheckedChange = null, enabled = active)
        }

        SurfaceRowKind.FIELD -> ForestTextField(
            value = row.value,
            onValueChange = { text -> if (active) onChange(row.key, text) },
            modifier = Modifier.fillMaxWidth().padding(vertical = SurfaceRowMetrics.FIELD_VERTICAL_PADDING_DP.dp),
            singleLine = true,
            enabled = active,
            label = { ForestText(row.title, style = ForestType.label) },
            visualTransformation = if (row.secure) PasswordVisualTransformation() else VisualTransformation.None
        )

        SurfaceRowKind.ACTION -> if (row.detail.isEmpty() && row.value.isEmpty()) {
            ForestTextAction(text = row.title, enabled = active, onClick = { if (active) onAction(row.key) })
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().forestHover(hover, enabled = active)
                    .clickable(active) { if (active) onAction(row.key) }
                    .padding(vertical = SurfaceRowMetrics.ROW_VERTICAL_PADDING_DP.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    ForestText(text = row.title, style = ForestType.body,
                        color = if (active) ForestPalette.textPrimary else ForestPalette.textHint)
                    if (row.detail.isNotEmpty()) {
                        ForestText(text = row.detail, style = ForestType.label, color = ForestPalette.textSecondary)
                    }
                }
                if (row.value.isNotEmpty()) {
                    ForestText(text = row.value, style = ForestType.label, color = ForestPalette.textSecondary)
                }
            }
        }
    }
}
