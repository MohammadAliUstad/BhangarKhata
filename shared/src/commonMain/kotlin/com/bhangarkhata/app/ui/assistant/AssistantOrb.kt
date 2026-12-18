package com.bhangarkhata.app.ui.assistant

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class OrbMode { IDLE, LISTENING, THINKING }

private val OrbBase = listOf(Color(0xFFFF8A3D), Color(0xFFC2410C))
private val OrbBlobs = listOf(Color(0xFFFFC069), Color(0xFFE8590C), Color(0xFF0E7490), Color(0xFFFF6B6B))

/**
 * The assistant herself, after Mynt's voice sphere: warm rust and amber light moving inside a
 * sphere. Listening, she swells with the voice; thinking, the light turns quickly.
 */
@Composable
fun AssistantOrb(mode: OrbMode, level: Float, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "orb")
    val slowSpin by transition.animateFloat(
        0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "slowSpin"
    )
    val fastSpin by transition.animateFloat(
        0f, 360f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "fastSpin"
    )
    val breathe by transition.animateFloat(
        0.97f, 1.03f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "breathe"
    )
    val voice by animateFloatAsState(
        if (mode == OrbMode.LISTENING) level else 0f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "voice"
    )
    val thinking by animateFloatAsState(if (mode == OrbMode.THINKING) 1f else 0f, tween(400), label = "thinking")

    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxR = size.minDimension / 2f
        val r = maxR * (0.8f + 0.14f * voice) * (if (mode == OrbMode.LISTENING) 1f else breathe)
        val spin = slowSpin + (fastSpin - slowSpin) * thinking

        // Glow around her while she hears something.
        if (voice > 0.02f) {
            drawCircle(
                Brush.radialGradient(
                    listOf(OrbBlobs[1].copy(alpha = 0.35f * voice), Color.Transparent),
                    center, maxR
                ),
                radius = maxR, center = center
            )
        }

        drawCircle(Brush.radialGradient(OrbBase, center, r), radius = r, center = center)

        val sphere = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, r)) }
        clipPath(sphere) {
            OrbBlobs.forEachIndexed { i, color ->
                val angle = ((spin * (1f + i * 0.35f) + i * 90f) * PI / 180f).toFloat()
                val reach = r * (0.38f + 0.18f * voice + 0.1f * thinking)
                val c = Offset(center.x + cos(angle) * reach, center.y + sin(angle) * reach)
                val blobR = r * (0.72f + 0.1f * sin(angle * 2))
                drawCircle(
                    Brush.radialGradient(listOf(color.copy(alpha = 0.85f), Color.Transparent), c, blobR),
                    radius = blobR, center = c
                )
            }
            // A soft highlight, top left, so it reads as a sphere.
            val shine = Offset(center.x - r * 0.35f, center.y - r * 0.4f)
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), shine, r * 0.6f),
                radius = r * 0.6f, center = shine
            )
        }
    }
}
