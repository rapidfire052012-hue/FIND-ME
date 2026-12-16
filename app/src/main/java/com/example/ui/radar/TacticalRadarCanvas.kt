package com.example.ui.radar

import android.graphics.Paint
import android.graphics.Typeface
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.data.model.GameZoneMath
import com.example.data.model.LobbyPlayer
import com.example.data.model.PlayerGameStatus
import com.example.data.model.PlayerRole
import com.example.location.GpsFix
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonHunt
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.RadarNavySurface
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun TacticalRadarCanvas(
    centerLat: Double,
    centerLng: Double,
    initialRadiusMeters: Int,
    currentRadiusMeters: Int,
    nextRadiusMeters: Int,
    isFinalStage: Boolean,
    myUid: String,
    myRole: PlayerRole,
    myGameStatus: PlayerGameStatus,
    myFix: GpsFix?,
    players: List<LobbyPlayer>,
    compassHeadingDeg: Float?,
    compassOriented: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "radar_anim")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_angle"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )

    val labelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = TextPrimary.toArgb()
            textAlign = Paint.Align.CENTER
        }
    }

    val cardinalPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = TextSecondary.toArgb()
            textAlign = Paint.Align.CENTER
        }
    }

    val rotationOffsetDeg = if (compassOriented && compassHeadingDeg != null) -compassHeadingDeg else 0f

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(RadarNavySurface)
            .border(1.dp, TacticalBorder, RoundedCornerShape(24.dp))
            .padding(8.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val maxDisplayRadiusPx = (min(w, h) / 2f) * 0.86f
            val displayMaxMeters = (initialRadiusMeters * 1.12f).coerceAtLeast(100f)
            val pxPerMeter = maxDisplayRadiusPx / displayMaxMeters

            fun toCanvasOffset(lat: Double, lng: Double): Offset {
                val (distMeters, bearingDeg) = GameZoneMath.distanceAndBearing(
                    centerLat, centerLng, lat, lng
                )
                val adjustedBearingRad = Math.toRadians((bearingDeg + rotationOffsetDeg).toDouble())
                val clampedDistPx = (distMeters * pxPerMeter).coerceAtMost(maxDisplayRadiusPx * 1.05f)
                val dx = (sin(adjustedBearingRad) * clampedDistPx).toFloat()
                val dy = (-cos(adjustedBearingRad) * clampedDistPx).toFloat()
                return Offset(cx + dx, cy + dy)
            }

            // Background radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonEmerald.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = maxDisplayRadiusPx
                ),
                radius = maxDisplayRadiusPx,
                center = Offset(cx, cy)
            )

            // Concentric tactical range rings
            val ringFractions = listOf(0.25f, 0.50f, 0.75f, 1.0f)
            ringFractions.forEach { frac ->
                drawCircle(
                    color = TacticalBorder.copy(alpha = 0.65f),
                    radius = (initialRadiusMeters * frac) * pxPerMeter,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5f)
                )
            }

            // Crosshair axis lines (rotated with compass if enabled)
            val axesAngles = listOf(0f, 90f, 180f, 270f)
            val cardinals = listOf("N", "E", "S", "W")
            axesAngles.forEachIndexed { idx, baseAngle ->
                val rad = Math.toRadians((baseAngle + rotationOffsetDeg).toDouble())
                val ex = cx + (sin(rad) * maxDisplayRadiusPx).toFloat()
                val ey = cy - (cos(rad) * maxDisplayRadiusPx).toFloat()
                drawLine(
                    color = TacticalBorder.copy(alpha = 0.5f),
                    start = Offset(cx, cy),
                    end = Offset(ex, ey),
                    strokeWidth = 1.5f
                )
                val lx = cx + (sin(rad) * (maxDisplayRadiusPx + 20f)).toFloat()
                val ly = cy - (cos(rad) * (maxDisplayRadiusPx + 20f)).toFloat() + 8f
                cardinalPaint.color = if (idx == 0) CrimsonHunt.toArgb() else TextSecondary.toArgb()
                drawContext.canvas.nativeCanvas.drawText(cardinals[idx], lx, ly, cardinalPaint)
            }

            // Rotating radar sweep cone
            drawArc(
                brush = Brush.sweepGradient(
                    0.0f to Color.Transparent,
                    0.82f to Color.Transparent,
                    1.0f to NeonEmerald.copy(alpha = 0.22f),
                    center = Offset(cx, cy)
                ),
                startAngle = sweepAngle - 90f,
                sweepAngle = 70f,
                useCenter = true,
                topLeft = Offset(cx - maxDisplayRadiusPx, cy - maxDisplayRadiusPx),
                size = Size(maxDisplayRadiusPx * 2f, maxDisplayRadiusPx * 2f)
            )

            // Initial zone outer boundary (dashed)
            drawCircle(
                color = ElectricCyan.copy(alpha = 0.45f),
                radius = initialRadiusMeters * pxPerMeter,
                center = Offset(cx, cy),
                style = Stroke(
                    width = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                )
            )

            // Next shrink target circle (amber dashed)
            if (!isFinalStage && nextRadiusMeters < currentRadiusMeters) {
                drawCircle(
                    color = AmberAlert.copy(alpha = 0.55f),
                    radius = nextRadiusMeters * pxPerMeter,
                    center = Offset(cx, cy),
                    style = Stroke(
                        width = 2.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    )
                )
            }

            // Current active shrinking safe zone circle
            val activeZonePx = currentRadiusMeters * pxPerMeter
            drawCircle(
                color = NeonEmerald.copy(alpha = 0.10f),
                radius = activeZonePx,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = NeonEmerald,
                radius = activeZonePx,
                center = Offset(cx, cy),
                style = Stroke(width = 4.5f)
            )

            // Zone center flag dot
            drawCircle(
                color = ElectricCyan.copy(alpha = 0.4f),
                radius = 10f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = ElectricCyan,
                radius = 4f,
                center = Offset(cx, cy)
            )

            // Draw other players based on role & ping visibility
            players.filter { it.uid != myUid && it.hasLocation }.forEach { player ->
                val pLat = if (player.pingLat != 0.0 || player.pingLng != 0.0) player.pingLat else player.lat
                val pLng = if (player.pingLat != 0.0 || player.pingLng != 0.0) player.pingLng else player.lng
                val pos = toCanvasOffset(pLat, pLng)

                val isCaught = player.gameStatus == PlayerGameStatus.CAUGHT
                val isHunter = player.playerRole == PlayerRole.HUNTER

                val blipColor = when {
                    isCaught -> TextSecondary.copy(alpha = 0.55f)
                    isHunter -> CrimsonHunt
                    else -> NeonEmerald
                }

                // Highlight enemy targets with radar pulse ring
                val isTargetForMe = when {
                    myGameStatus == PlayerGameStatus.CAUGHT -> true
                    myRole == PlayerRole.HUNTER && !isHunter && !isCaught -> true
                    myRole == PlayerRole.RUNNER && isHunter -> true
                    else -> false
                }

                if (isTargetForMe && !isCaught) {
                    drawCircle(
                        color = blipColor.copy(alpha = (1.6f - pulseScale).coerceIn(0f, 0.65f)),
                        radius = 12f * pulseScale,
                        center = pos,
                        style = Stroke(width = 3f)
                    )
                }

                if (isCaught) {
                    drawLine(blipColor, pos + Offset(-7f, -7f), pos + Offset(7f, 7f), strokeWidth = 3f)
                    drawLine(blipColor, pos + Offset(7f, -7f), pos + Offset(-7f, 7f), strokeWidth = 3f)
                } else {
                    drawCircle(color = blipColor, radius = if (isTargetForMe) 9f else 6.5f, center = pos)
                    drawCircle(color = Color.White, radius = 3f, center = pos)
                }

                val tag = player.displayName.take(8)
                labelPaint.color = blipColor.toArgb()
                drawContext.canvas.nativeCanvas.drawText(tag, pos.x, pos.y - 16f, labelPaint)
            }

            // Draw MY real-time live position
            val myPlayer = players.firstOrNull { it.uid == myUid }
            val myLat = myFix?.latitude ?: myPlayer?.lat
            val myLng = myFix?.longitude ?: myPlayer?.lng
            val hasMyFix = myFix != null || (myPlayer?.hasLocation == true)

            if (hasMyFix && myLat != null && myLng != null) {
                val myPos = toCanvasOffset(myLat, myLng)
                // Accuracy / self halo
                drawCircle(
                    color = ElectricCyan.copy(alpha = 0.25f),
                    radius = 18f,
                    center = myPos
                )
                // Heading cone if compass available
                if (compassHeadingDeg != null) {
                    val headingAdj = compassHeadingDeg + rotationOffsetDeg
                    drawArc(
                        color = ElectricCyan.copy(alpha = 0.35f),
                        startAngle = headingAdj - 90f - 24f,
                        sweepAngle = 48f,
                        useCenter = true,
                        topLeft = myPos - Offset(34f, 34f),
                        size = Size(68f, 68f)
                    )
                }
                drawCircle(color = ElectricCyan, radius = 10f, center = myPos)
                drawCircle(color = Color.White, radius = 4.5f, center = myPos)
                labelPaint.color = ElectricCyan.toArgb()
                drawContext.canvas.nativeCanvas.drawText("YOU", myPos.x, myPos.y + 28f, labelPaint)
            }
        }
    }
}
