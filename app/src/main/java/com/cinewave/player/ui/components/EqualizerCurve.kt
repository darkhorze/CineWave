package com.cinewave.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinewave.player.data.model.EQ_FREQUENCY_LABELS
import com.cinewave.player.ui.theme.CineColors

@Composable
fun EqualizerCurve(
    bandsDb: List<Float>,
    enabled: Boolean,
    onBandChanged: (index: Int, gainDb: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = if (enabled) CineColors.Cyan else CineColors.TextMuted
    val paddedBands = List(10) { i -> bandsDb.getOrElse(i) { 0f }.coerceIn(-12f, 12f) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0E1017))
            .border(1.dp, CineColors.GlassStroke, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
                .pointerInput(enabled) {
                    detectTapGestures { offset ->
                        val stepX = size.width / 10f
                        val idx = (offset.x / stepX).toInt().coerceIn(0, 9)
                        val normY = 1f - (offset.y / size.height).coerceIn(0f, 1f)
                        val db = (normY * 24f - 12f).coerceIn(-12f, 12f)
                        onBandChanged(idx, db)
                    }
                }
                .pointerInput(enabled) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val pos = change.position
                        val stepX = size.width / 10f
                        val idx = (pos.x / stepX).toInt().coerceIn(0, 9)
                        val normY = 1f - (pos.y / size.height).coerceIn(0f, 1f)
                        val db = (normY * 24f - 12f).coerceIn(-12f, 12f)
                        onBandChanged(idx, db)
                    }
                }
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val midY = h / 2f

                // Horizontal dB grid lines (+12, +6, 0, -6, -12)
                for (i in 0..4) {
                    val y = h * (i / 4f)
                    drawLine(
                        color = if (i == 2) Color(0x38FFFFFF) else Color(0x16FFFFFF),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = if (i == 2) 1.5f else 1f
                    )
                }

                // Compute band node coordinates
                val pts = paddedBands.mapIndexed { idx, db ->
                    val x = w * ((idx + 0.5f) / 10f)
                    val norm = (db + 12f) / 24f
                    val y = h - norm * h
                    Offset(x, y)
                }

                // Vertical slider guides
                pts.forEach { p ->
                    drawLine(
                        color = Color(0x1AFFFFFF),
                        start = Offset(p.x, 0f),
                        end = Offset(p.x, h),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = activeColor.copy(alpha = 0.45f),
                        start = Offset(p.x, midY),
                        end = p,
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )
                }

                // Smooth spline curve through nodes
                val curvePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 0 until pts.size - 1) {
                        val p0 = pts[i]
                        val p1 = pts[i + 1]
                        val cx = (p0.x + p1.x) / 2f
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(curvePath)
                    lineTo(pts.last().x, midY)
                    lineTo(pts.first().x, midY)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(activeColor.copy(alpha = 0.28f), activeColor.copy(alpha = 0.02f))
                    )
                )

                drawPath(
                    path = curvePath,
                    color = activeColor,
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                pts.forEach { p ->
                    drawCircle(color = activeColor.copy(alpha = 0.24f), radius = 9.dp.toPx(), center = p)
                    drawCircle(color = CineColors.Obsidian, radius = 5.dp.toPx(), center = p)
                    drawCircle(color = activeColor, radius = 5.dp.toPx(), center = p, style = Stroke(width = 2.4f))
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            EQ_FREQUENCY_LABELS.forEachIndexed { idx, label ->
                Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    Text(
                        text = label,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CineColors.TextMuted
                    )
                    val db = paddedBands[idx]
                    Text(
                        text = String.format("%+.0f", db),
                        fontSize = 8.sp,
                        color = if (enabled && kotlin.math.abs(db) > 0.2f) activeColor else CineColors.TextMuted
                    )
                }
            }
        }
    }
}
