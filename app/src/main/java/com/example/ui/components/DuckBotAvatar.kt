package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SafetyAmber

enum class DuckBotMood {
    IDLE,
    THINKING,
    LISTENING,
    HAPPY,
    ALERT
}

/**
 * High-FPS Compose Canvas animated duck-robot mascot inspired by playful mini desktop bots.
 * Automatically syncs its glowing visor and rings to the active accent color or per-agent tint.
 */
@Composable
fun DuckBotAvatar(
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    mood: DuckBotMood = DuckBotMood.IDLE
) {
    val infinite = rememberInfiniteTransition(label = "duck_bot")
    val bob by infinite.animateFloat(
        initialValue = -0.04f,
        targetValue = 0.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (mood == DuckBotMood.THINKING) 650 else 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bob"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (mood == DuckBotMood.LISTENING) 550 else 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val blinkPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600),
            repeatMode = RepeatMode.Restart
        ),
        label = "blink"
    )

    val isBlinking = mood == DuckBotMood.IDLE && blinkPhase in 0.90f..0.96f
    val visorColor = if (mood == DuckBotMood.ALERT) SafetyAmber else accentColor

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f + h * bob

        // Outer halo glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(visorColor.copy(alpha = 0.42f * pulse), Color.Transparent),
                center = Offset(cx, cy),
                radius = w * 0.56f
            ),
            radius = w * 0.56f,
            center = Offset(cx, cy)
        )

        // Listening sound rings
        if (mood == DuckBotMood.LISTENING) {
            drawCircle(
                color = visorColor.copy(alpha = 0.55f * (1f - pulse + 0.35f)),
                radius = w * (0.43f + 0.1f * pulse),
                center = Offset(cx, cy),
                style = Stroke(width = w * 0.025f)
            )
        }

        // Tiny glowing hair/antenna tufts
        drawOval(
            color = Color(0xFFEAF2FF),
            topLeft = Offset(cx - w * 0.09f, cy - h * 0.44f),
            size = Size(w * 0.11f, h * 0.12f)
        )
        drawOval(
            color = Color.White,
            topLeft = Offset(cx - w * 0.01f, cy - h * 0.46f),
            size = Size(w * 0.12f, h * 0.13f)
        )

        // Ear pods
        drawCircle(
            color = Color(0xFFCDE1F5),
            radius = w * 0.1f,
            center = Offset(cx - w * 0.33f, cy - h * 0.12f)
        )
        drawCircle(
            color = Color(0xFFCDE1F5),
            radius = w * 0.1f,
            center = Offset(cx + w * 0.33f, cy - h * 0.12f)
        )
        drawCircle(
            color = visorColor,
            radius = w * 0.04f,
            center = Offset(cx - w * 0.33f, cy - h * 0.12f)
        )
        drawCircle(
            color = visorColor,
            radius = w * 0.04f,
            center = Offset(cx + w * 0.33f, cy - h * 0.12f)
        )

        // Glossy white rounded duck-bot shell
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFDCE8FA)),
                startY = cy - h * 0.36f,
                endY = cy + h * 0.38f
            ),
            topLeft = Offset(cx - w * 0.37f, cy - h * 0.34f),
            size = Size(w * 0.74f, h * 0.72f),
            cornerRadius = CornerRadius(w * 0.34f, h * 0.32f)
        )

        // Dark glowing visor screen
        drawRoundRect(
            color = Color(0xFF0A1428),
            topLeft = Offset(cx - w * 0.27f, cy - h * 0.21f),
            size = Size(w * 0.54f, h * 0.32f),
            cornerRadius = CornerRadius(w * 0.15f, h * 0.15f)
        )
        drawRoundRect(
            color = visorColor.copy(alpha = 0.85f * pulse),
            topLeft = Offset(cx - w * 0.27f, cy - h * 0.21f),
            size = Size(w * 0.54f, h * 0.32f),
            cornerRadius = CornerRadius(w * 0.15f, h * 0.15f),
            style = Stroke(width = w * 0.025f)
        )

        // Expressive visor eyes
        val eyeY = cy - h * 0.06f
        val leftEyeX = cx - w * 0.12f
        val rightEyeX = cx + w * 0.12f
        val eyeStroke = Stroke(width = w * 0.048f, cap = StrokeCap.Round)

        when {
            isBlinking -> {
                drawLine(visorColor, Offset(leftEyeX - w * 0.055f, eyeY), Offset(leftEyeX + w * 0.055f, eyeY), strokeWidth = w * 0.042f, cap = StrokeCap.Round)
                drawLine(visorColor, Offset(rightEyeX - w * 0.055f, eyeY), Offset(rightEyeX + w * 0.055f, eyeY), strokeWidth = w * 0.042f, cap = StrokeCap.Round)
            }
            mood == DuckBotMood.THINKING -> {
                drawCircle(visorColor.copy(alpha = pulse), radius = w * 0.048f, center = Offset(leftEyeX, eyeY))
                drawCircle(visorColor.copy(alpha = 1.25f - pulse), radius = w * 0.048f, center = Offset(rightEyeX, eyeY))
            }
            mood == DuckBotMood.ALERT -> {
                drawLine(SafetyAmber, Offset(leftEyeX - w * 0.05f, eyeY - h * 0.03f), Offset(leftEyeX + w * 0.05f, eyeY + h * 0.02f), strokeWidth = w * 0.042f, cap = StrokeCap.Round)
                drawLine(SafetyAmber, Offset(rightEyeX + w * 0.05f, eyeY - h * 0.03f), Offset(rightEyeX - w * 0.05f, eyeY + h * 0.02f), strokeWidth = w * 0.042f, cap = StrokeCap.Round)
            }
            else -> {
                val arcLeft = Path().apply {
                    moveTo(leftEyeX - w * 0.06f, eyeY + h * 0.025f)
                    quadraticTo(leftEyeX, eyeY - h * 0.07f, leftEyeX + w * 0.06f, eyeY + h * 0.025f)
                }
                val arcRight = Path().apply {
                    moveTo(rightEyeX - w * 0.06f, eyeY + h * 0.025f)
                    quadraticTo(rightEyeX, eyeY - h * 0.07f, rightEyeX + w * 0.06f, eyeY + h * 0.025f)
                }
                drawPath(arcLeft, color = visorColor, style = eyeStroke)
                drawPath(arcRight, color = visorColor, style = eyeStroke)
            }
        }

        // Warm golden-amber duck beak
        val beakPath = Path().apply {
            moveTo(cx - w * 0.17f, cy + h * 0.14f)
            quadraticTo(cx, cy + h * 0.02f, cx + w * 0.17f, cy + h * 0.14f)
            quadraticTo(cx, cy + h * 0.28f, cx - w * 0.17f, cy + h * 0.14f)
            close()
        }
        drawPath(
            path = beakPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFD86B), Color(0xFFF59E0B)),
                startY = cy + h * 0.05f,
                endY = cy + h * 0.26f
            )
        )
        // Smile highlight line on beak
        drawLine(
            color = Color(0xFF92400E).copy(alpha = 0.65f),
            start = Offset(cx - w * 0.09f, cy + h * 0.16f),
            end = Offset(cx + w * 0.09f, cy + h * 0.16f),
            strokeWidth = w * 0.018f,
            cap = StrokeCap.Round
        )
    }
}
