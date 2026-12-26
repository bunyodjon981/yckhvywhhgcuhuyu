package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val AlderThinkingPhrases = listOf(
    "Alder tahlil qilmoqda…",
    "G'oyalarni jamlayapti…",
    "Javobni sayqallayapti…"
)

/**
 * Distinctive Alder agent emblem: geometric botanical crest with amber apex spark.
 */
@Composable
fun ClaudeSparkLogo(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    accentColor: Color = MaterialTheme.colorScheme.tertiary,
    isAnimating: Boolean = false,
    showGlow: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "alder_emblem")
    val rotation by if (isAnimating) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "alder_emblem_rotation"
        )
    } else {
        rememberConst(0f)
    }

    val pulse by if (isAnimating) {
        infiniteTransition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "alder_emblem_pulse"
        )
    } else {
        rememberConst(1f)
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (showGlow || isAnimating) {
            Canvas(
                modifier = Modifier
                    .size(size * 1.5f)
                    .scale(pulse)
            ) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            color.copy(alpha = if (isAnimating) 0.30f else 0.16f),
                            color.copy(alpha = 0f)
                        )
                    )
                )
            }
        }

        Canvas(
            modifier = Modifier
                .size(size)
                .scale(pulse)
        ) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val stroke = this.size.minDimension * 0.11f

            // Subtle outer orbital arc when animating
            if (isAnimating) {
                rotate(degrees = rotation, pivot = center) {
                    drawCircle(
                        color = color.copy(alpha = 0.28f),
                        radius = this.size.minDimension * 0.46f,
                        center = center,
                        style = Stroke(width = stroke * 0.45f)
                    )
                    drawCircle(
                        color = accentColor,
                        radius = stroke * 0.55f,
                        center = Offset(center.x, center.y - this.size.minDimension * 0.46f)
                    )
                }
            }

            // Geometric stylized "A" / alder crest
            val aPath = Path().apply {
                moveTo(w * 0.20f, h * 0.80f)
                lineTo(w * 0.50f, h * 0.24f)
                lineTo(w * 0.80f, h * 0.80f)
            }
            drawPath(
                path = aPath,
                color = color,
                style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Inner alder leaf vein
            val leafPath = Path().apply {
                moveTo(w * 0.50f, h * 0.78f)
                quadraticTo(w * 0.30f, h * 0.62f, w * 0.50f, h * 0.42f)
                quadraticTo(w * 0.70f, h * 0.62f, w * 0.50f, h * 0.78f)
                close()
            }
            drawPath(path = leafPath, color = color.copy(alpha = 0.28f))
            drawLine(
                color = color,
                start = Offset(w * 0.50f, h * 0.82f),
                end = Offset(w * 0.50f, h * 0.46f),
                strokeWidth = stroke * 0.55f,
                cap = StrokeCap.Round
            )

            // Warm amber 4-point star spark at the apex
            val sx = w * 0.50f
            val sy = h * 0.16f
            val sr = this.size.minDimension * 0.13f
            val si = sr * 0.34f
            val starPath = Path().apply {
                moveTo(sx, sy - sr)
                lineTo(sx + si, sy - si)
                lineTo(sx + sr, sy)
                lineTo(sx + si, sy + si)
                lineTo(sx, sy + sr)
                lineTo(sx - si, sy + si)
                lineTo(sx - sr, sy)
                lineTo(sx - si, sy - si)
                close()
            }
            drawPath(path = starPath, color = accentColor)
        }
    }
}

@Composable
private fun rememberConst(value: Float): androidx.compose.runtime.State<Float> {
    return androidx.compose.runtime.rememberUpdatedState(value)
}

/**
 * Unique Alder agent orbital thinking animation:
 * rotating orbital ring with 3 pulsing nodes (emerald + amber) + crest + cycling Uzbek phrases.
 */
@Composable
fun ClaudeThinkingIndicator(
    text: String? = null,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.tertiary
    val ring = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val infiniteTransition = rememberInfiniteTransition(label = "alder_orbital")

    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )
    val wave by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wave"
    )

    var phraseIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(text) {
        if (text == null) {
            while (true) {
                delay(1800)
                phraseIdx = (phraseIdx + 1) % AlderThinkingPhrases.size
            }
        }
    }
    val displayPhrase = text ?: AlderThinkingPhrases[phraseIdx]

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(30.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(30.dp)) {
                val r = this.size.minDimension / 2f - 2.dp.toPx()
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                drawCircle(
                    color = ring,
                    radius = r * (0.86f + wave * 0.14f),
                    center = c,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                for (i in 0 until 3) {
                    val angle = (orbitAngle + i * 120f) * PI / 180.0
                    val dotPos = Offset(
                        x = c.x + (cos(angle) * r).toFloat(),
                        y = c.y + (sin(angle) * r).toFloat()
                    )
                    val dotColor = if (i == 0) accent else primary.copy(alpha = 0.78f)
                    val dotSize = if (i == 0) 3.2.dp.toPx() else 2.2.dp.toPx()
                    drawCircle(
                        color = dotColor,
                        radius = dotSize,
                        center = dotPos
                    )
                }
            }
            ClaudeSparkLogo(size = 16.dp, isAnimating = false)
        }

        AnimatedContent(
            targetState = displayPhrase,
            transitionSpec = {
                fadeIn(tween(240)) togetherWith fadeOut(tween(180))
            },
            label = "alder_thinking_phrase"
        ) { phrase ->
            Text(
                text = phrase,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alpha(0.62f + wave * 0.38f)
            )
        }
    }
}

@Composable
fun ClaudeStreamingDot(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "typewriter_cursor")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursor_alpha"
    )
    Box(
        modifier = modifier
            .width(3.dp)
            .height(18.dp)
            .alpha(alpha)
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
    )
}
