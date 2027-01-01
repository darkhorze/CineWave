package com.cinewave.player.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinewave.player.data.model.AudioSettings
import com.cinewave.player.data.model.DolbyEffectMode
import com.cinewave.player.data.model.DtsEffectMode
import com.cinewave.player.ui.theme.CineColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SurroundStageVisualizer(
    settings: AudioSettings,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val pulseTransition = rememberInfiniteTransition(label = "radarPulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave"
    )

    val is71 = settings.virtual71Enabled
    val is3d = settings.surround3dEnabled
    val isDolby = settings.dolbyEffectMode != DolbyEffectMode.OFF
    val isDts = settings.dtsEffectMode != DtsEffectMode.OFF
    val isSpatialActive = is71 || is3d || isDolby || isDts

    val accentColor = when {
        isDts && !isDolby -> CineColors.DtsViolet
        isDolby -> CineColors.Amber
        else -> CineColors.Cyan
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF182030), Color(0xFF0C0E14)),
                    radius = 480f
                )
            )
            .border(1.dp, CineColors.GlassStroke, RoundedCornerShape(18.dp))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f + 4f
            val radius = (minOf(size.width, size.height) * 0.37f) *
                (0.88f + (if (is71) settings.virtual71RoomSize * 0.16f else 0f))

            // Concentric soundstage rings
            val ringDash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            drawCircle(
                color = Color(0x22FFFFFF),
                radius = radius * 1.1f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5f, pathEffect = ringDash)
            )
            drawCircle(
                color = Color(0x2BFFFFFF),
                radius = radius * 0.68f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.2f)
            )

            // Animated acoustic wavefront
            if (isSpatialActive) {
                val waveRadius = radius * (0.28f + pulse * 0.85f)
                val alpha = (1f - pulse).coerceIn(0f, 1f) * 0.38f
                drawCircle(
                    color = accentColor.copy(alpha = alpha),
                    radius = waveRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5f)
                )
            }

            // Virtual 7.1 Speaker Positions (angles in degrees, -90 is straight ahead/top)
            data class Spk(val label: String, val angleDeg: Double, val distScale: Float, val active: Boolean, val color: Color)

            val frontSpread = 30.0 + if (is71) settings.virtual71FrontWidth * 18.0 else 0.0
            val speakers = listOf(
                Spk("FL", -90.0 - frontSpread, 1.0f, true, accentColor),
                Spk("FR", -90.0 + frontSpread, 1.0f, true, accentColor),
                Spk("C", -90.0, 0.92f, is71 || isDolby || isDts, CineColors.Amber),
                Spk("LFE", -62.0, 0.56f, is71 || settings.bassBoost > 0.15f || isDts, CineColors.Emerald),
                Spk("SL", 180.0, 1.05f, is71 || is3d || isDts, accentColor),
                Spk("SR", 0.0, 1.05f, is71 || is3d || isDts, accentColor),
                Spk("BL", 132.0, 1.04f, is71 || isDts, accentColor),
                Spk("BR", 48.0, 1.04f, is71 || isDts, accentColor)
            )

            // Draw acoustic beams from active speakers to listener
            speakers.forEach { spk ->
                val rad = spk.angleDeg * PI / 180.0
                val sx = cx + (cos(rad) * radius * spk.distScale).toFloat()
                val sy = cy + (sin(rad) * radius * spk.distScale).toFloat()

                if (spk.active && isSpatialActive) {
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(spk.color.copy(alpha = 0.5f), spk.color.copy(alpha = 0.05f)),
                            start = Offset(sx, sy),
                            end = Offset(cx, cy)
                        ),
                        start = Offset(sx, sy),
                        end = Offset(cx, cy),
                        strokeWidth = 2.2f
                    )
                }

                // Speaker node glow
                if (spk.active) {
                    drawCircle(
                        color = spk.color.copy(alpha = if (isSpatialActive) 0.25f else 0.1f),
                        radius = if (spk.label == "LFE") 14.dp.toPx() else 16.dp.toPx(),
                        center = Offset(sx, sy)
                    )
                }
                drawCircle(
                    color = if (spk.active) spk.color else Color(0xFF343A4A),
                    radius = if (spk.label == "LFE") 7.dp.toPx() else 8.dp.toPx(),
                    center = Offset(sx, sy)
                )

                val txt = measurer.measure(
                    spk.label,
                    style = TextStyle(
                        color = if (spk.active) CineColors.TextPrimary else CineColors.TextMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                drawText(
                    txt,
                    topLeft = Offset(sx - txt.size.width / 2f, sy + 10.dp.toPx())
                )
            }

            // Height overhead indicator ring when Atmos-style or DTS:X height is active
            val heightActive = isDts && (settings.dtsEffectMode == DtsEffectMode.X_IMMERSIVE || settings.dtsEffectMode == DtsEffectMode.HEADPHONE_X) ||
                (isDolby && settings.virtual71Enabled && is3d)
            if (heightActive) {
                drawCircle(
                    color = CineColors.DtsViolet.copy(alpha = 0.45f),
                    radius = radius * 0.38f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.8f, pathEffect = ringDash)
                )
            }

            // Listener center icon (headphones arc + dot)
            drawCircle(color = Color(0xFF1F2433), radius = 15.dp.toPx(), center = Offset(cx, cy))
            drawCircle(color = accentColor.copy(alpha = 0.85f), radius = 15.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 2f))
            drawCircle(color = CineColors.TextPrimary, radius = 4.5.dp.toPx(), center = Offset(cx, cy))
        }
    }
}
