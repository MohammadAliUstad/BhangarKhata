package com.bhangarkhata.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import com.bhangarkhata.app.ui.theme.Paper
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.action_back
import bhangarkhata.shared.generated.resources.action_cancel
import bhangarkhata.shared.generated.resources.action_delete
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Radius
import com.bhangarkhata.app.ui.theme.Space
import com.bhangarkhata.app.ui.theme.Tabular
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/** The app's language right now: "hi", "ur" or "en". */
@Composable
fun currentLanguage(): String = Locale.current.language

private val FieldShape = RectangleShape

/** Buttons are squared off like a register's printed boxes, not pills. */
val ButtonShape = RoundedCornerShape(Radius.s)

// ---- Bars -------------------------------------------------------------------------------------

/** A round, softly filled icon button: the back button and top-bar actions use it. */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    container: Color = MaterialTheme.colorScheme.surface
) {
    Box(
        modifier
            .size(40.dp)
            .pressClickable(RoundedCornerShape(Radius.m), pressedScale = 0.9f, onClick = onClick)
            .background(container, RoundedCornerShape(Radius.m))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(Radius.m)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/**
 * A register page's heading: the back button and actions on one line, then a large serif title
 * with a double rule under it, like the top of a ledger page.
 */
@Composable
fun AppTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable () -> Unit = {}
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(top = Space.s)
    ) {
        Row(Modifier.fillMaxWidth().height(44.dp).padding(horizontal = Space.l), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                RoundIconButton(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    stringResource(Res.string.action_back),
                    onBack
                )
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) { actions() }
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = Space.l, end = Space.l, top = Space.xs)
        )
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = Space.l)
            )
        }
        DoubleRule(Modifier.padding(top = Space.s, bottom = Space.xs))
    }
}

/** Two ink lines, a thick one over a thin one, as under a ledger page's heading. */
@Composable
fun DoubleRule(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onBackground) {
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(color))
        Spacer(Modifier.height(2.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(color))
    }
}

// ---- Cards ------------------------------------------------------------------------------------

@Composable
private fun cardBorder(): BorderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

/**
 * The app's card: soft corners, a hairline edge, no shadow. With [onClick] it shrinks a touch
 * under the finger and springs back.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    shape: Shape = RoundedCornerShape(Radius.l),
    border: BorderStroke? = cardBorder(),
    contentPadding: Dp = Space.l,
    content: @Composable ColumnScope.() -> Unit
) {
    val inner: @Composable () -> Unit = {
        Column(Modifier.padding(contentPadding), content = content)
    }
    if (onClick != null) {
        val source = remember { MutableInteractionSource() }
        Surface(
            onClick = onClick,
            modifier = modifier.pressScale(source),
            shape = shape,
            color = containerColor,
            border = border,
            interactionSource = source,
            content = inner
        )
    } else {
        Surface(modifier = modifier, shape = shape, color = containerColor, border = border, content = inner)
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    icon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    AppCard(modifier = modifier.autoEnter().fillMaxWidth(), onClick = onClick, containerColor = containerColor) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
            if (title != null || trailing != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (icon != null) {
                        Icon(icon, null, tint = Paper.KhataRed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(Space.s))
                    }
                    Text(
                        title.orEmpty(),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    trailing?.invoke()
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
            }
            content()
        }
    }
}

/**
 * A figure with its label. The value rolls when it changes; pass [number] (the raw value) so it
 * knows whether to roll up or down.
 */
@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    valueColor: Color = Color.Unspecified,
    icon: ImageVector? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    number: Double? = null,
    onClick: (() -> Unit)? = null
) {
    AppCard(modifier = modifier, onClick = onClick, contentPadding = Space.l) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(Space.s))
        RollingText(
            value,
            style = MaterialTheme.typography.headlineSmall,
            color = if (valueColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else valueColor,
            value = number
        )
        if (sub != null) {
            Text(
                sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ValueRow(label: String, value: String, bold: Boolean = false, valueColor: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = (if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium).merge(Tabular),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = valueColor
        )
    }
}

// ---- Small pieces -----------------------------------------------------------------------------

/** An icon on a soft wash of its own colour, in a rounded square. */
@Composable
fun IconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = size * 0.5f
) {
    Box(
        modifier
            .size(size)
            .background(tint.copy(alpha = 0.07f), RoundedCornerShape(Radius.m))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(Radius.m)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Muted inks, so each name keeps one colour without the page turning into confetti. */
private val AvatarColors = listOf(
    Color(0xFFB8322A), Color(0xFF2B4C7E), Color(0xFF2F6B3A), Color(0xFF7A4B1E),
    Color(0xFF5B3A78), Color(0xFF8A2F55), Color(0xFF3F6470), Color(0xFF6B6A1E)
)

/** A person's initials on a colour that's always the same for the same name. */
@Composable
fun InitialsAvatar(name: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val color = AvatarColors[abs(name.trim().lowercase().hashCode()) % AvatarColors.size]
    val initials = name.trim().split(' ', '.').filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.take(1).uppercase() }.ifBlank { "?" }
    Box(
        modifier
            .size(size)
            .background(color.copy(alpha = 0.06f), CircleShape)
            .border(1.dp, color.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initials,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
            color = color,
            maxLines = 1
        )
    }
}

/**
 * A rubber stamp: a squared, inked border with spaced capitals, tilted a little, that thuds onto
 * the page when it first shows. Statuses (PAID, UDHAR, a truck's state) use it.
 */
@Composable
fun Stamp(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tilt: Float = -4f
) {
    val drop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 700f)) }
    Row(
        modifier = modifier
            .graphicsLayer {
                val p = drop.value
                val s = 1.6f - 0.6f * p
                scaleX = s
                scaleY = s
                alpha = p.coerceIn(0f, 1f)
                rotationZ = tilt
            }
            .border(1.5.dp, color.copy(alpha = 0.85f), RoundedCornerShape(3.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp),
            color = color.copy(alpha = 0.9f),
            maxLines = 1
        )
    }
}

/** Statuses are stamped now; kept so existing screens pick up the stamp. */
@Composable
fun Pill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) = Stamp(text, color, modifier, icon)

/** A list section's title, with an optional "see all" pill on the right. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = Space.m, bottom = Space.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.6.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(start = Space.xs)
        )
        if (trailing != null) {
            Text(
                trailing,
                style = MaterialTheme.typography.bodySmall.merge(Tabular),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (actionLabel != null && onAction != null) {
            Row(
                modifier = Modifier
                    .pressClickable(RoundedCornerShape(Radius.s), onClick = onAction)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(Radius.s))
                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium)
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * One line of the ledger (a slip, a party, a truck): no card, just an entry written on the page
 * between ruled lines, with the khata's red margin down the left. Leading badge or avatar, a title
 * and a quiet line under it, and the figure on the right. The whole line presses.
 */
@Composable
fun ListRow(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    leading: @Composable (() -> Unit)? = null,
    titleBadge: @Composable (() -> Unit)? = null,
    trailingTop: String? = null,
    trailingTopColor: Color = MaterialTheme.colorScheme.onSurface,
    trailingBottom: String? = null,
    trailingBottomColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trailingContent: @Composable (() -> Unit)? = null
) {
    Row(
        modifier
            .fillMaxWidth()
            .ledgerLine()
            .then(if (onClick != null) Modifier.pressClickable(RectangleShape, pressedScale = 0.985f, onClick = onClick) else Modifier)
            .padding(start = 14.dp, end = Space.xs, top = Space.s, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(Space.m))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (titleBadge != null) {
                    Spacer(Modifier.width(Space.xs))
                    titleBadge()
                }
            }
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingTop != null || trailingBottom != null || trailingContent != null) {
            Spacer(Modifier.width(Space.s))
            Column(horizontalAlignment = Alignment.End) {
                trailingContent?.invoke()
                if (trailingTop != null) {
                    Text(
                        trailingTop,
                        style = MaterialTheme.typography.titleMedium.merge(Tabular).copy(fontFamily = MaterialTheme.typography.titleLarge.fontFamily),
                        color = trailingTopColor,
                        maxLines = 1
                    )
                }
                if (trailingBottom != null) {
                    Text(
                        trailingBottom,
                        style = MaterialTheme.typography.bodySmall.merge(Tabular),
                        color = trailingBottomColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Draws a ledger line's paper: a ruled line along the bottom and the khata's double red margin
 * down the left. The margin reaches up over the gap to the line above, so a list of these reads
 * as one continuous page.
 */
fun Modifier.ledgerLine(gapAbove: Dp = Space.s): Modifier = composed {
    val rule = MaterialTheme.colorScheme.outlineVariant
    val margin = Paper.KhataRed.copy(alpha = 0.55f)
    drawBehind {
        val hair = 1.dp.toPx()
        drawLine(rule, Offset(0f, size.height - hair / 2), Offset(size.width, size.height - hair / 2), hair)
        val top = -gapAbove.toPx()
        drawLine(margin, Offset(hair / 2, top), Offset(hair / 2, size.height), hair)
        drawLine(margin, Offset(3.dp.toPx(), top), Offset(3.dp.toPx(), size.height), hair)
    }
}

// ---- Inputs -----------------------------------------------------------------------------------

/** Paper-form fields: no box, just the label and a ruled line you write on. */
@Composable
fun fieldColors() = TextFieldDefaults.colors(
    unfocusedContainerColor = Color.Transparent,
    focusedContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent,
    errorContainerColor = Color.Transparent,
    unfocusedIndicatorColor = MaterialTheme.colorScheme.outline,
    focusedIndicatorColor = MaterialTheme.colorScheme.onSurface,
    focusedLabelColor = MaterialTheme.colorScheme.onSurface,
    cursorColor = Paper.KhataRed
)

/** A number field with the decimal keypad. Accepts Devanagari digits too. */
@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    isError: Boolean = false
) {
    TextField(
        value = value,
        onValueChange = { text -> onValueChange(text.filter { it.isDigit() || it == '.' || it in "०१२३४५६७८९" }) },
        label = { Text(label, maxLines = 1) },
        suffix = suffix?.let { { Text(it) } },
        singleLine = true,
        isError = isError,
        shape = FieldShape,
        colors = fieldColors(),
        textStyle = MaterialTheme.typography.bodyLarge.merge(Tabular),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

@Composable
fun TextInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        shape = FieldShape,
        colors = fieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier.fillMaxWidth()
    )
}

/**
 * A pill you can select: it fills with colour and a tick slides in when chosen. Used for payment
 * modes, filters and party types.
 */
@Composable
fun ChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val container by animateColorAsState(
        if (selected) color else Color.Transparent,
        tween(220),
        label = "pillBg"
    )
    val content by animateColorAsState(
        if (selected) contentColorOn(color) else MaterialTheme.colorScheme.onSurface,
        tween(220),
        label = "pillFg"
    )
    val edge by animateColorAsState(
        if (selected) color else MaterialTheme.colorScheme.outline,
        tween(220),
        label = "pillEdge"
    )
    Row(
        modifier
            .pressClickable(ButtonShape, pressedScale = 0.94f, onClick = onClick)
            .background(container, ButtonShape)
            .border(1.dp, edge, ButtonShape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(
            visible = selected,
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut()
        ) {
            Icon(Icons.Rounded.Check, null, tint = content, modifier = Modifier.padding(end = 4.dp).size(16.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
    }
}

/**
 * A two-or-more-way switch drawn like a register's index tabs: the labels sit on a ruled line and
 * a red underline springs across to the chosen one.
 */
@Composable
fun SegmentedSwitch(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val rule = MaterialTheme.colorScheme.outlineVariant
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .drawBehind {
                val hair = 1.dp.toPx()
                drawLine(rule, Offset(0f, size.height - hair / 2), Offset(size.width, size.height - hair / 2), hair)
            }
    ) {
        val segment = maxWidth / options.size.coerceAtLeast(1)
        val offset by animateDpAsState(
            segment * selected,
            spring(dampingRatio = 0.7f, stiffness = 500f),
            label = "segThumb"
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { index, label ->
                val color by animateColorAsState(
                    if (index == selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    tween(200),
                    label = "segText"
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { if (index != selected) onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label.uppercase(),
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
                        color = color,
                        maxLines = 1
                    )
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .offset(x = offset + segment * 0.2f)
                .width(segment * 0.6f)
                .height(3.dp)
                .background(Paper.KhataRed)
        )
    }
}

private fun contentColorOn(color: Color): Color =
    if (color.red * 0.299f + color.green * 0.587f + color.blue * 0.114f > 0.62f) BrandColors.Steel else Color.White

@Composable
fun PaymentModeChips(
    selected: PaymentMode,
    onSelect: (PaymentMode) -> Unit,
    modes: List<PaymentMode> = listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.BANK, PaymentMode.CREDIT)
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        modes.forEach { mode ->
            ChoicePill(
                label = paymentModeLabel(mode),
                selected = mode == selected,
                onClick = { onSelect(mode) },
                color = if (mode == PaymentMode.CREDIT) Paper.KhataRed else MaterialTheme.colorScheme.primary
            )
        }
    }
}

// ---- States and dialogs -----------------------------------------------------------------------

/** Nothing here yet: an icon that bobs gently on a soft disc, and one quiet line. */
@Composable
fun EmptyState(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Inventory2
) {
    val bob = rememberInfiniteTransition(label = "emptyBob")
    val offset by bob.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "emptyOffset"
    )
    Box(modifier.fillMaxSize().padding(Space.xl), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(84.dp)
                    .graphicsLayer { translationY = offset * density }
                    .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.height(Space.l))
            Text(
                text,
                style = MaterialTheme.typography.titleLarge.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ConfirmDeleteDialog(title: String, message: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { IconBadge(Icons.Rounded.DeleteOutline, MaterialTheme.colorScheme.error, size = 52.dp) },
        title = { Text(title, textAlign = TextAlign.Center) },
        text = { Text(message, textAlign = TextAlign.Center) },
        shape = RoundedCornerShape(Radius.m),
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) {
                Text(stringResource(Res.string.action_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        }
    )
}
