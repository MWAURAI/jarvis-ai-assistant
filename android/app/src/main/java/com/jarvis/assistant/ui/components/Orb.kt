package com.jarvis.assistant.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.jarvis.assistant.ui.Phase
import com.jarvis.assistant.ui.theme.JarvisColors
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * The animated JARVIS orb.
 * Idle: slow breathing. Listening: pulses with your voice. Thinking: spinning arcs.
 * Speaking: rippling waves. Waiting for wake word: dim, slow glow.
 */
@Composable
fun JarvisOrb(phase: Phase, level: Float, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "orb")
    val spin by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (phase == Phase.THINKING) 1400 else 9000, easing = LinearEasing)),
        label = "spin",
    )
    val breathe by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200), RepeatMode.Reverse),
        label = "breathe",
    )
    val wave by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing)),
        label = "wave",
    )
    val voice by animateFloatAsState(if (phase == Phase.LISTENING) level else 0f, tween(120), label = "voice")

    val accent by animateColorAsState(
        when (phase) {
            Phase.THINKING -> JarvisColors.Amber
            Phase.SPEAKING -> JarvisColors.Blue
            Phase.WAITING_FOR_WAKE_WORD -> JarvisColors.Violet
            else -> JarvisColors.Cyan
        },
        tween(500), label = "accent",
    )
    val intensity by animateFloatAsState(
        when (phase) {
            Phase.IDLE -> 0.55f
            Phase.WAITING_FOR_WAKE_WORD -> 0.4f
            else -> 1f
        },
        tween(500), label = "intensity",
    )

    val description = when (phase) {
        Phase.IDLE -> "JARVIS is idle"
        Phase.WAITING_FOR_WAKE_WORD -> "JARVIS is waiting for the wake word"
        Phase.LISTENING -> "JARVIS is listening"
        Phase.THINKING -> "JARVIS is thinking"
        Phase.SPEAKING -> "JARVIS is speaking"
    }

    Canvas(modifier.semantics { contentDescription = description }) {
        val c = center
        val r = min(size.width, size.height) / 2f * 0.62f
        val pulse = 1f + 0.04f * breathe + 0.22f * voice

        // Outer halo
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accent.copy(alpha = 0.35f * intensity), Color.Transparent),
                center = c, radius = r * 1.6f * pulse,
            ),
            radius = r * 1.6f * pulse, center = c,
        )

        // Speaking ripples
        if (phase == Phase.SPEAKING) {
            for (i in 0 until 3) {
                val t = (wave + i / 3f) % 1f
                drawCircle(
                    color = accent.copy(alpha = (1f - t) * 0.6f),
                    radius = r * (1.0f + 0.55f * t),
                    center = c,
                    style = Stroke(width = r * 0.025f),
                )
            }
        }

        // Rotating segmented rings
        rotate(spin, c) {
            val ring = r * 1.18f
            val arcSize = Size(ring * 2, ring * 2)
            val topLeft = Offset(c.x - ring, c.y - ring)
            for (i in 0 until 4) {
                drawArc(
                    color = accent.copy(alpha = 0.85f * intensity),
                    startAngle = i * 90f + 12f, sweepAngle = if (phase == Phase.THINKING) 50f else 62f,
                    useCenter = false, topLeft = topLeft, size = arcSize,
                    style = Stroke(width = r * 0.045f, cap = StrokeCap.Round),
                )
            }
        }
        rotate(-spin * 1.6f, c) {
            val ring = r * 1.34f
            for (i in 0 until 12) {
                drawArc(
                    color = JarvisColors.CyanSoft.copy(alpha = 0.35f * intensity),
                    startAngle = i * 30f, sweepAngle = 14f, useCenter = false,
                    topLeft = Offset(c.x - ring, c.y - ring), size = Size(ring * 2, ring * 2),
                    style = Stroke(width = r * 0.018f, cap = StrokeCap.Round),
                )
            }
        }

        // Core sphere
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White, JarvisColors.CyanSoft, accent, accent.copy(alpha = 0.15f)),
                center = Offset(c.x - r * 0.18f, c.y - r * 0.2f),
                radius = r * pulse,
            ),
            radius = r * 0.78f * pulse, center = c,
        )

        // Listening equaliser ring that follows your voice
        if (phase == Phase.LISTENING) {
            val bars = 48
            for (i in 0 until bars) {
                val angle = (i.toFloat() / bars) * 2f * PI.toFloat()
                val jitter = 0.5f + 0.5f * sin(angle * 3f + spin / 20f)
                val len = r * (0.06f + 0.28f * voice * jitter)
                val start = r * 0.9f * pulse
                val dir = Offset(kotlin.math.cos(angle), kotlin.math.sin(angle))
                drawLine(
                    color = accent.copy(alpha = 0.9f),
                    start = c + dir * start,
                    end = c + dir * (start + len),
                    strokeWidth = r * 0.03f,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
