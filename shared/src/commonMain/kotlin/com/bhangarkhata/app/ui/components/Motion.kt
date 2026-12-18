package com.bhangarkhata.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.bhangarkhata.app.ui.theme.Tabular
import kotlinx.coroutines.delay
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** Material's emphasized curve: quick to start, long soft landing. Used for screen changes. */
val EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

// ---- Press ------------------------------------------------------------------------------------

/** How far a pressed card shrinks before springing back (as in Sessions and Mynt). */
const val PRESSED_SCALE = 0.97f

/**
 * Shrinks the element a touch while [interactionSource] is pressed and springs it back on
 * release, so taps feel physical. Share the source with the element's clickable.
 */
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = PRESSED_SCALE
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "pressScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** [clickable] with [pressScale] on the same press. [shape] clips the ripple. */
fun Modifier.pressClickable(
    shape: Shape? = null,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    pressedScale: Float = PRESSED_SCALE,
    onClick: () -> Unit
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    pressScale(source, pressedScale)
        .then(if (shape != null) Modifier.clip(shape) else Modifier)
        .clickable(
            interactionSource = source,
            indication = LocalIndication.current,
            enabled = enabled,
            onClickLabel = onClickLabel,
            onClick = onClick
        )
}

// ---- Entrance ---------------------------------------------------------------------------------

/**
 * Remembers which list items have already made their entrance, so scrolling back to one doesn't
 * play it again. One per list.
 */
@Stable
class Appearances {
    internal val seen = HashSet<Any>()
}

@Composable
fun rememberAppearances(): Appearances = remember { Appearances() }

/** Items further down than this all come in together, so a long list never makes you wait. */
private const val MAX_STAGGER_STEPS = 8
private const val STAGGER_MS = 45L

/**
 * The staggered entrance used through the app: each item rises a little and fades in, a beat
 * after the one above it. With [appearances] and a [key], an item that has already appeared
 * (scrolled away and back) just shows.
 */
fun Modifier.enter(
    index: Int,
    appearances: Appearances? = null,
    key: Any? = null,
    distance: Dp = 18.dp
): Modifier = composed {
    val already = appearances != null && key != null && key in appearances.seen
    val progress = remember { Animatable(if (already) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(index.coerceIn(0, MAX_STAGGER_STEPS) * STAGGER_MS)
            progress.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
        }
        if (appearances != null && key != null) appearances.seen.add(key)
    }
    graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * distance.toPx()
        val s = 0.98f + 0.02f * p
        scaleX = s
        scaleY = s
    }
}

/**
 * Hands out entrance places to the cards of one screen in the order they first appear, so a
 * screen's cards rise in one after another without each one being numbered by hand.
 */
@Stable
class Stagger {
    internal var next = 0
    internal val bornAt = TimeSource.Monotonic.markNow()
}

val LocalStagger = staticCompositionLocalOf<Stagger?> { null }

/** Gives everything inside its own [Stagger]: wrap a whole screen in it. */
@Composable
fun StaggeredEntrance(content: @Composable () -> Unit) {
    val stagger = remember { Stagger() }
    CompositionLocalProvider(LocalStagger provides stagger, content = content)
}

/** Only what shows while the screen is opening makes an entrance; later cards just appear. */
private val STAGGER_WINDOW = 700.milliseconds

/** [enter] with the next place from the screen's [Stagger]; does nothing outside one. */
fun Modifier.autoEnter(): Modifier = composed {
    val stagger = LocalStagger.current
    val index = remember { if (stagger != null && stagger.bornAt.elapsedNow() < STAGGER_WINDOW) stagger.next++ else -1 }
    if (index < 0) Modifier else Modifier.enter(index)
}

// ---- Rolling numbers --------------------------------------------------------------------------

private const val DIGIT_ROLL_MS = 380
private const val DIGIT_STAGGER_MS = 24
private const val NO_CHAR = '\u0000'

/**
 * Text whose digits roll to their new value, each place a beat after the next (Mynt's amounts).
 * Rolls up when the number grows, down when it shrinks. On first show the digits roll in.
 */
@Composable
fun RollingText(
    text: String,
    style: TextStyle,
    color: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
    /** Compared to decide the roll direction; pass the raw number when there is one. */
    value: Double? = null
) {
    val digitStyle = remember(style) { style.merge(Tabular) }
    var previous by remember { mutableStateOf(value ?: 0.0) }
    val rollUp = (value ?: 0.0) >= previous
    SideEffect { previous = value ?: 0.0 }
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = text },
        verticalAlignment = Alignment.CenterVertically
    ) {
        text.forEachIndexed { index, char ->
            val place = text.length - 1 - index
            key(place) {
                // Every place rolls in when it first appears: on first show, and when the number grows a digit.
                var arrived by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { arrived = true }
                AnimatedContent(
                    targetState = if (arrived) char else NO_CHAR,
                    transitionSpec = {
                        val swap: ContentTransform = if (!targetState.isDigit()) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            val delayMs = place * DIGIT_STAGGER_MS
                            val slide = tween<IntOffset>(DIGIT_ROLL_MS, delayMillis = delayMs, easing = FastOutSlowInEasing)
                            val fade = tween<Float>(DIGIT_ROLL_MS / 2, delayMillis = delayMs)
                            (slideInVertically(slide) { h -> if (rollUp) h else -h } + fadeIn(fade)) togetherWith
                                (slideOutVertically(slide) { h -> if (rollUp) -h else h } + fadeOut(fade))
                        }
                        swap.using(SizeTransform(clip = true))
                    },
                    label = "digit"
                ) { shown ->
                    Text(
                        text = if (shown == NO_CHAR) "" else shown.toString(),
                        style = digitStyle,
                        color = color,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

// ---- Progress ---------------------------------------------------------------------------------

/** A rounded bar that fills with a spring when its value changes, and grows in on first show. */
@Composable
fun AnimatedBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
    track: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val fill by animateFloatAsState(
        if (shown) progress.coerceIn(0f, 1f) else 0f,
        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessVeryLow),
        label = "bar"
    )
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(track)
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fill)
                .clip(CircleShape)
                .background(color)
        )
    }
}

// ---- Screen transitions (Mynt's NavTransitions) ------------------------------------------------

private const val NAV_MS = 320
private const val FADE_OUT_SHARE = 0.3f
private val fadeOutMs = (NAV_MS * FADE_OUT_SHARE).toInt()

private fun fadeInSpec() = tween<Float>(NAV_MS - fadeOutMs, delayMillis = fadeOutMs, easing = LinearOutSlowInEasing)
private fun fadeOutSpec() = tween<Float>(fadeOutMs, easing = FastOutLinearInEasing)

/** Material shared-axis X: the new screen slides in a little from the side as the old one fades. */
fun sharedAxisIn(forward: Boolean, distancePx: Int): EnterTransition =
    slideInHorizontally(tween(NAV_MS, easing = EmphasizedEasing)) { if (forward) distancePx else -distancePx } +
        fadeIn(fadeInSpec())

fun sharedAxisOut(forward: Boolean, distancePx: Int): ExitTransition =
    slideOutHorizontally(tween(NAV_MS, easing = EmphasizedEasing)) { if (forward) -distancePx else distancePx } +
        fadeOut(fadeOutSpec())

/** Fade through: for switching between tabs that aren't next to each other in meaning. */
fun fadeThroughIn(): EnterTransition =
    fadeIn(fadeInSpec()) + scaleIn(tween(NAV_MS - fadeOutMs, delayMillis = fadeOutMs, easing = EmphasizedEasing), initialScale = 0.94f)

fun fadeThroughOut(): ExitTransition = fadeOut(fadeOutSpec())
