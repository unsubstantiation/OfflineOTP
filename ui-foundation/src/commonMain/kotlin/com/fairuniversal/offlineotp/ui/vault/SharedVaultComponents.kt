package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplayDefaults
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestShape
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

/** Shared app bar across Android, Desktop and iOS vault screens. */
@Composable
fun SharedVaultTopBar(
    title: String,
    horizontalPaddingDp: Int = 16,
    verticalPaddingDp: Int = 6,
    trailingActions: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ForestPalette.appBar)
            .padding(horizontal = horizontalPaddingDp.dp, vertical = verticalPaddingDp.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            ForestText(text = title, style = ForestType.title, color = ForestPalette.textPrimary)
        }
        trailingActions?.invoke(this)
    }
}

/**
 * The header's two icon buttons: the plus that adds an entry and the three dots that open the tools.
 *
 * Both glyphs are drawn instead of typed. Inter carries neither a menu ellipsis nor a plus that reads
 * the same at every weight, and a fallback font would make the same button look different on the three
 * builds — the arrows in [SharedVaultReorderColumn] can be typed because Inter has them, these cannot.
 * [description] is what a screen reader says; the shapes say nothing on their own.
 */
@Composable
fun SharedVaultHeaderIconAction(
    description: String,
    onClick: () -> Unit,
    glyph: SharedVaultHeaderGlyph
) {
    val hover = rememberForestHover()
    // The palette getters are composable, so the colour is read here and captured by the draw block
    // rather than read inside it.
    val color = ForestPalette.textSecondary
    Canvas(
        modifier = Modifier
            .clip(ForestShape.chip)
            .forestHover(hover)
            .clickable { onClick() }
            .semantics { contentDescription = description }
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .size(GLYPH_SIZE_DP.dp)
    ) {
        // Both measurements are fractions of the box, so the glyph keeps its weight at any density
        // without asking the draw scope for a density it would have to convert.
        val stroke = size.minDimension * (GLYPH_STROKE_DP / GLYPH_SIZE_DP)
        when (glyph) {
            // A plus and two shorter crossing lines: the add-entry action, left of the menu.
            SharedVaultHeaderGlyph.ADD -> {
                drawLine(color, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height),
                    strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f),
                    strokeWidth = stroke, cap = StrokeCap.Round)
            }
            // Three dots down the middle: the standard overflow, on the right edge of the bar.
            SharedVaultHeaderGlyph.OVERFLOW -> {
                val radius = size.minDimension * (GLYPH_DOT_RADIUS_DP / GLYPH_SIZE_DP)
                val step = size.height / 4f
                listOf(1f, 2f, 3f).forEach { row ->
                    drawCircle(color, radius, Offset(size.width / 2f, step * row))
                }
            }
        }
    }
}

/** The two glyphs [SharedVaultHeaderIconAction] can draw. */
enum class SharedVaultHeaderGlyph { ADD, OVERFLOW }

/** The glyph box's side, in dp, and the stroke and dot sizes drawn inside it. */
private const val GLYPH_SIZE_DP = 18f
private const val GLYPH_STROKE_DP = 2f
private const val GLYPH_DOT_RADIUS_DP = 1.6f

/** Shared search input used by Android, Desktop and iOS vault screens. */
@Composable
fun SharedVaultSearchField(
    value: String,
    hint: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusOnStart: Boolean = false,
    focusKey: Any = Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusOnStart, focusKey) {
        if (focusOnStart) {
            runCatching { focusRequester.requestFocus() }
        }
    }
    ForestTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().focusRequester(focusRequester),
        singleLine = true,
        placeholder = { ForestText(text = hint, style = ForestType.body, color = ForestPalette.textHint) },
        shape = ForestShape.card
    )
}

/** Shared underlined category tab used by Android, Desktop and iOS vault screens. */
@Composable
fun SharedVaultTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) ForestPalette.accent else ForestPalette.textSecondary
    val hover = rememberForestHover()
    Column(
        modifier = Modifier
            .clip(ForestShape.chip)
            .forestHover(hover)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ForestText(text = label, style = ForestType.tab, color = color)
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(2.dp)
                .background(if (selected) ForestPalette.accent else Color.Transparent)
        )
    }
}

/** Shared horizontal category-tab strip across Android, Desktop and iOS vault screens. */
@Composable
fun SharedVaultCategoryBar(
    tabs: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit,
    horizontalPaddingDp: Int = 8
) {
    if (tabs.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = horizontalPaddingDp.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        tabs.forEachIndexed { index, (label, selected) ->
            SharedVaultTab(
                label = label,
                selected = selected,
                onClick = { onSelect(index) }
            )
        }
    }
}

/**
 * Shared filter/navigation header container across Android, Desktop and iOS vault screens,
 * keeping search, category tabs and sort options in one consistent layout.
 */
@Composable
fun SharedVaultFilterHeader(
    horizontalPaddingDp: Int = 16,
    verticalPaddingDp: Int = 5,
    itemSpacingDp: Int = 5,
    searchContent: @Composable () -> Unit,
    categoryContent: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPaddingDp.dp, vertical = verticalPaddingDp.dp),
        verticalArrangement = Arrangement.spacedBy(itemSpacingDp.dp)
    ) {
        searchContent()
        categoryContent()
    }
}

/** The two words the reorder arrows announce; a host with translated words supplies them. */
data class SharedReorderStrings(
    val moveUp: String = "Move up",
    val moveDown: String = "Move down"
)

/**
 * The manual-order control every platform draws: one column of two arrows at the left of a row.
 *
 * The vault has no automatic ordering any more — the sort menu is gone — so a row's place is the
 * user's. Dragging (long-press, then move) already reorders; these buttons are the same operation
 * made visible, and they work with a mouse, a finger and a switch: a tap moves the row one place.
 * Both directions come from the list's own answer, never from a position this control guesses, so
 * the first row's up arrow and the last row's down arrow are disabled rather than merely useless.
 */
@Composable
fun SharedVaultReorderColumn(
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    strings: SharedReorderStrings,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(end = 4.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SharedReorderArrow("▲", canMoveUp, strings.moveUp, onMoveUp)
        SharedReorderArrow("▼", canMoveDown, strings.moveDown, onMoveDown)
    }
}

@Composable
private fun SharedReorderArrow(glyph: String, enabled: Boolean, description: String, onClick: () -> Unit) {
    val hover = rememberForestHover()
    ForestText(
        text = glyph,
        style = ForestType.label,
        color = if (enabled) ForestPalette.textSecondary else ForestPalette.textHint,
        modifier = Modifier
            .clip(ForestShape.chip)
            .forestHover(hover, enabled = enabled)
            .clickable(enabled = enabled) { onClick() }
            .semantics { contentDescription = description }
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

/** Shared centred empty/filtered vault message across Android, Desktop and iOS. */
@Composable
fun SharedVaultEmptyState(
    title: String,
    description: String = "",
    actionLabel: String? = null,
    actionDescription: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (title.isNotEmpty()) {
            ForestText(text = title, style = ForestType.title, color = ForestPalette.textPrimary)
        }
        if (description.isNotEmpty()) {
            if (title.isNotEmpty()) Spacer(modifier = Modifier.height(3.dp))
            ForestText(text = description, style = ForestType.body, color = ForestPalette.textSecondary)
        }
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(4.dp))
            ForestTextAction(
                text = actionLabel,
                onClick = onAction,
                contentDescription = actionDescription
            )
        }
    }
}

/** Sharedvault card shell across Android, Desktop and iOS. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SharedVaultEntryCard(
    title: String,
    subtitle: String = "",
    revealed: Boolean,
    showThumbnail: Boolean = true,
    thumbnailSizeDp: Float = PortableCardDisplayDefaults.thumbnailSizeDp.toFloat(),
    tileSeed: String = title,
    artworkSlot: (@Composable () -> Unit)? = null,
    scrollLabels: Boolean = false,
    labelSizeSp: Int? = null,
    labelMaxLines: Int = 1,
    verticalPaddingDp: Int = 6,
    outerVerticalPaddingDp: Int = 0,
    codeBelowIdentity: Boolean = false,
    showCodeArea: Boolean = false,
    customPeriodLabel: String? = null,
    detailLabel: String? = null,
    revealedContent: String? = null,
    isNote: Boolean = false,
    interactionModifier: Modifier? = null,
    onClick: (() -> Unit)? = null,
    onDoubleClick: (() -> Unit)? = null,
    codeAreaContent: (@Composable () -> Unit)? = null,
    actionsContent: @Composable RowScope.() -> Unit
) {
    // Rounded on the left, straight to the right: the card's right side meets its neighbour with a
    // flat edge, so it neither curves nor takes a border or inset on that side.
    val shape = RoundedCornerShape(
        topStart = ForestShape.cardDp.dp,
        topEnd = 0.dp,
        bottomStart = ForestShape.cardDp.dp,
        bottomEnd = 0.dp
    )
    val density = LocalDensity.current
    // Read the role in composition: the Compose compiler rejects a palette read inside a draw lambda.
    val divider = ForestPalette.divider
    val textModifier = if (scrollLabels) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier
    val hover = rememberForestHover()
    val clickMod = when {
        interactionModifier != null -> interactionModifier
        onClick != null && onDoubleClick != null -> Modifier.combinedClickable(
            onClick = onClick,
            onDoubleClick = onDoubleClick
        )
        onClick != null -> Modifier.clickable(onClick = onClick)
        else -> Modifier
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = outerVerticalPaddingDp.dp)
            .clip(shape)
            .background(if (revealed) ForestPalette.surfaceElevated else ForestPalette.surface)
            .forestHover(hover, enabled = clickMod !== Modifier)
            .drawWithContent {
                drawContent()
                // Border on the top, left and bottom only. The right edge is left bare so the
                // card's flat right side meets its neighbour with no line. The path is inset by
                // half the stroke so the full 1 dp width stays inside the clipped shape, and the
                // left corners follow the shape's rounded arc.
                val strokePx = density.toPx(1.dp)
                val half = strokePx / 2f
                val r = density.toPx(ForestShape.cardDp.dp)
                val w = size.width
                val h = size.height
                val path = Path()
                // Top edge: from the top-left corner arc to the top-right corner (sharp).
                path.moveTo(r, half)
                path.lineTo(w - half, half)
                // Bottom edge: from the bottom-left corner arc to the bottom-right corner (sharp).
                path.moveTo(r, h - half)
                path.lineTo(w - half, h - half)
                // Left side: top-left arc, straight left edge, bottom-left arc.
                // Top-left arc: (r, half) -> (half, r), quadratic control (half, half).
                path.moveTo(r, half)
                path.quadraticTo(half, half, half, r)
                // Left edge: (half, r) -> (half, h - r).
                path.lineTo(half, h - r)
                // Bottom-left arc: (half, h - r) -> (r, h - half), control (half, h - half).
                path.quadraticTo(half, h - half, r, h - half)
                drawPath(path, color = divider, style = Stroke(width = strokePx))
            }
            .let { base -> if (clickMod === Modifier) base else base.then(clickMod) }
            .padding(start = 11.2.dp, top = verticalPaddingDp.dp, bottom = verticalPaddingDp.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            if (showThumbnail) {
                if (artworkSlot != null) {
                    artworkSlot()
                } else {
                    VaultLetterTile(seed = tileSeed, title = title, sizeDp = thumbnailSizeDp)
                }
                Spacer(modifier = Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                ForestText(
                    text = title,
                    modifier = textModifier,
                    fontSize = labelSizeSp?.sp ?: TextUnit.Unspecified,
                    style = ForestType.title,
                    color = ForestPalette.textPrimary,
                    maxLines = labelMaxLines,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotEmpty()) {
                    ForestText(
                        text = subtitle,
                        modifier = textModifier,
                        fontSize = labelSizeSp?.sp ?: TextUnit.Unspecified,
                        style = ForestType.subtitle,
                        color = ForestPalette.textSecondary,
                        maxLines = labelMaxLines,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!customPeriodLabel.isNullOrEmpty()) {
                    ForestText(text = customPeriodLabel, style = ForestType.label, color = ForestPalette.textHint)
                }
                if (!detailLabel.isNullOrEmpty()) {
                    ForestText(text = detailLabel, style = ForestType.label, color = ForestPalette.textSecondary)
                }
                if (!revealedContent.isNullOrEmpty()) {
                    ForestText(
                        text = revealedContent,
                        style = ForestType.mono,
                        color = ForestPalette.textSecondary,
                        maxLines = if (isNote) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (showCodeArea && !codeBelowIdentity && codeAreaContent != null) {
                Spacer(modifier = Modifier.width(12.dp))
                codeAreaContent()
            }
        }
        if (showCodeArea && codeBelowIdentity && codeAreaContent != null) {
            Spacer(modifier = Modifier.height(4.dp))
            codeAreaContent()
        }

        Spacer(modifier = Modifier.height(3.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(1.2.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actionsContent
        )
    }
}

/** Shared OTP code, previous code, countdown ring, HOTP counter and mOTP PIN display across platforms. */
@Composable
fun SharedVaultCodeArea(
    displayedToken: String?,
    tokenVisible: Boolean,
    showsExpiry: Boolean = false,
    previousToken: String? = null,
    showCountdown: Boolean = false,
    progress: Float = 0f,
    remainingSeconds: Int = 0,
    showSecondsText: Boolean = true,
    pinRequired: Boolean = false,
    pinRequiredLabel: String? = null,
    counterText: String? = null,
    noCodeLabel: String = "",
    contentDescription: String? = null,
    previousSemanticsModifier: Modifier? = null,
    strings: SharedCodeAreaStrings = SharedCodeAreaWording.of()
) {
    val codeColor = if (showsExpiry) ForestPalette.warning else ForestPalette.otpAmber
    Column(horizontalAlignment = Alignment.End) {
        when {
            displayedToken != null -> {
                ForestText(
                    text = displayedToken,
                    style = ForestType.code,
                    color = if (tokenVisible) codeColor else ForestPalette.textHint,
                    maxLines = 1,
                    modifier = if (tokenVisible) {
                        val desc = contentDescription ?: strings.codeDescription(displayedToken.toCharArray().joinToString(" "))
                        Modifier.semantics { this.contentDescription = desc }
                    } else {
                        Modifier
                    }
                )
                if (!previousToken.isNullOrEmpty() && tokenVisible) {
                    val prevModifier = previousSemanticsModifier ?: Modifier.semantics {
                        this.contentDescription = strings.previousTokenDescription(previousToken.toCharArray().joinToString(" "))
                    }
                    ForestText(
                        text = previousToken,
                        style = ForestType.previousCode,
                        color = ForestPalette.otpAmberMuted,
                        maxLines = 1,
                        modifier = prevModifier
                    )
                }
                if (showCountdown) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CountdownRing(
                            progress = progress,
                            expiring = showsExpiry,
                            diameter = 16.dp
                        )
                        if (showSecondsText) {
                            Spacer(modifier = Modifier.width(6.dp))
                            ForestText(
                                text = strings.secondsRemaining(remainingSeconds),
                                style = ForestType.label,
                                color = ForestPalette.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (!showCountdown && tokenVisible && !counterText.isNullOrEmpty()) {
                    ForestText(
                        text = counterText,
                        style = ForestType.mono,
                        color = ForestPalette.textSecondary,
                        maxLines = 1
                    )
                }
            }
            pinRequired -> ForestText(
                text = pinRequiredLabel ?: strings.pinRequired,
                style = ForestType.label,
                color = ForestPalette.warning,
                maxLines = 1
            )
            counterText != null -> ForestText(
                text = counterText,
                style = ForestType.mono,
                color = ForestPalette.textSecondary,
                maxLines = 1
            )
            noCodeLabel.isNotEmpty() -> ForestText(
                text = noCodeLabel,
                style = ForestType.label,
                color = ForestPalette.textHint,
                maxLines = 1
            )
        }
    }
}

/** Shared circular "time left in this step" indicator across Android, Desktop and iOS. */
@Composable
fun CountdownRing(progress: Float, expiring: Boolean, diameter: Dp) {
    val sweepColor = if (expiring) ForestPalette.warning else ForestPalette.otpAmber
    val trackColor = ForestPalette.otpAmberMuted
    Canvas(modifier = Modifier.size(diameter)) {
        val strokeWidth = size.minDimension / 7f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        drawArc(
            color = trackColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokeWidth)
        )
        drawArc(
            color = sweepColor,
            startAngle = -90f,
            sweepAngle = 360f * progress.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
    }
}

/** Shared 30-second vault rollover progress bar across Android, Desktop and iOS. */
@Composable
fun SharedVaultGlobalProgressBar(
    progress: Float,
    expiring: Boolean,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    val barColor = if (expiring) ForestPalette.warning else ForestPalette.otpAmber
    val trackColor = ForestPalette.otpAmberMuted
    Canvas(modifier = modifier.fillMaxWidth().height(3.dp)) {
        drawRect(color = trackColor, size = size)
        drawRect(
            color = barColor,
            size = Size(size.width * clamped, size.height)
        )
    }
}

/** Shared circular initial tile used when an entry has no resolved brand mark. */
@Composable
fun VaultLetterTile(seed: String, title: String, sizeDp: Float) {
    Box(
        modifier = Modifier
            .size(sizeDp.coerceAtLeast(0f).dp)
            .clip(CircleShape)
            .background(ForestPalette.letterTileTint(seed)),
        contentAlignment = Alignment.Center
    ) {
        ForestText(
            text = vaultLetterInitial(title),
            style = ForestType.title,
            color = ForestPalette.thumbnailBackground
        )
    }
}

/** One complete UTF-16 scalar, never half a supplementary glyph. String uppercase is common
 * Kotlin's Unicode mapping (including supplementary scripts), not the host's current locale.
 */
fun vaultLetterInitial(title: String): String {
    val text = title.trim()
    if (text.isEmpty()) return "?"
    val first = text[0]
    val length = if (first in '\uD800'..'\uDBFF') {
        if (text.length < 2 || text[1] !in '\uDC00'..'\uDFFF') return "?"
        2
    } else {
        if (first in '\uDC00'..'\uDFFF') return "?"
        1
    }
    return text.take(length).uppercase()
}
