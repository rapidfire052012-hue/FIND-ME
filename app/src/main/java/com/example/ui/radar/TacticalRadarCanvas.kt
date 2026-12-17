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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.data.model.GameZoneMath
import com.example.data.model.LobbyPlayer
import com.example.data.model.PlayerGameStatus
import com.example.data.model.PlayerRole
import com.example.location.GpsFix
import com.example.location.TrailPoint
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
    streetZoomMode: Boolean = false,
    trailPoints: List<TrailPoint> = emptyList(),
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
            textSize = 25f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = TextPrimary.toArgb()
            textAlign = Paint.Align.CENTER
        }
    }

    val cardinalPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textSize = 23f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = TextSecondary.toArgb()
            textAlign = Paint.Align.CENTER
        }
    }

    val scalePaint = remember {
        Paint().apply {
            isAntiAlias = true
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = ElectricCyan.toArgb()
            textAlign = Paint.Align.LEFT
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
            val maxDisplayRadiusPx = (min(w, h) / 2f) * 0.85f

            val myPlayer = players.firstOrNull { it.uid == myUid }
            val myLat = myFix?.latitude ?: myPlayer?.lat
            val myLng = myFix?.longitude ?: myPlayer?.lng
            val hasMyFix = myFix != null || (myPlayer?.hasLocation == true)

            // In Street Zoom Mode, camera centers on YOU with a 100m span so society/street walks are crisp!
            val anchorLat = if (streetZoomMode && hasMyFix && myLat != null) myLat else centerLat
            val anchorLng = if (streetZoomMode && hasMyFix && myLng != null) myLng else centerLng
            val displayMaxMeters = if (streetZoomMode) 100f else (initialRadiusMeters * 1.12f).coerceAtLeast(100f)
            val pxPerMeter = maxDisplayRadiusPx / displayMaxMeters

            fun toCanvasOffset(lat: Double, lng: Double, clampToEdge: Boolean = true): Offset {
                val (distMeters, bearingDeg) = GameZoneMath.distanceAndBearing(
                    anchorLat, anchorLng, lat, lng
                )
                val adjustedBearingRad = Math.toRadians((bearingDeg + rotationOffsetDeg).toDouble())
                val rawDistPx = distMeters * pxPerMeter
                val finalDistPx = if (clampToEdge) rawDistPx.coerceAtMost(maxDisplayRadiusPx * 1.02f) else rawDistPx
                val dx = (sin(adjustedBearingRad) * finalDistPx).toFloat()
                val dy = (-cos(adjustedBearingRad) * finalDistPx).toFloat()
                return Offset(cx + dx, cy + dy)
            }

            clipRect {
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

                // Street/Society tactical metric grid (every 50m in full zone, 25m in street zoom)
                val gridStepMeters = if (streetZoomMode) 25f else 50f
                val gridStepPx = gridStepMeters * pxPerMeter
                if (gridStepPx >= 18f) {
                    var gx = cx % gridStepPx
                    while (gx < w) {
                        drawLine(
                            color = TacticalBorder.copy(alpha = 0.25f),
                            start = Offset(gx, 0f),
                            end = Offset(gx, h),
                            strokeWidth = 1f
                        )
                        gx += gridStepPx
                    }
                    var gy = cy % gridStepPx
                    while (gy < h) {
                        drawLine(
                            color = TacticalBorder.copy(alpha = 0.25f),
                            start = Offset(0f, gy),
                            end = Offset(w, gy),
                            strokeWidth = 1f
                        )
                        gy += gridStepPx
                    }
                }

                // Concentric range rings
                val ringMeters = if (streetZoomMode) listOf(25f, 50f, 75f, 100f) else listOf(
                    initialRadiusMeters * 0.25f,
                    initialRadiusMeters * 0.50f,
                    initialRadiusMeters * 0.75f,
                    initialRadiusMeters.toFloat()
                )
                ringMeters.forEach { m ->
                    drawCircle(
                        color = TacticalBorder.copy(alpha = 0.65f),
                        radius = m * pxPerMeter,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5f)
                    )
                }

                // Crosshair axis lines + N/E/S/W labels
                val axesAngles = listOf(0f, 90f, 180f, 270f)
                val cardinals = listOf("N", "E", "S", "W")
                axesAngles.forEachIndexed { idx, baseAngle ->
                    val rad = Math.toRadians((baseAngle + rotationOffsetDeg).toDouble())
                    val ex = cx + (sin(rad) * maxDisplayRadiusPx).toFloat()
                    val ey = cy - (cos(rad) * maxDisplayRadiusPx).toFloat()
                    drawLine(
                        color = TacticalBorder.copy(alpha = 0.45f),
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
                        1.0f to NeonEmerald.copy(alpha = 0.20f),
                        center = Offset(cx, cy)
                    ),
                    startAngle = sweepAngle - 90f,
                    sweepAngle = 70f,
                    useCenter = true,
                    topLeft = Offset(cx - maxDisplayRadiusPx, cy - maxDisplayRadiusPx),
                    size = Size(maxDisplayRadiusPx * 2f, maxDisplayRadiusPx * 2f)
                )

                val zoneCenterOffset = toCanvasOffset(centerLat, centerLng, clampToEdge = false)

                // Initial zone outer boundary (dashed)
                drawCircle(
                    color = ElectricCyan.copy(alpha = 0.45f),
                    radius = initialRadiusMeters * pxPerMeter,
                    center = zoneCenterOffset,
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
                        center = zoneCenterOffset,
                        style = Stroke(
                            width = 2.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                        )
                    )
                }

                // Current active shrinking safe zone circle
                val activeZonePx = currentRadiusMeters * pxPerMeter
                drawCircle(
                    color = NeonEmerald.copy(alpha = 0.09f),
                    radius = activeZonePx,
                    center = zoneCenterOffset
                )
                drawCircle(
                    color = NeonEmerald,
                    radius = activeZonePx,
                    center = zoneCenterOffset,
                    style = Stroke(width = 4.5f)
                )

                // Zone center flag dot
                drawCircle(
                    color = ElectricCyan.copy(alpha = 0.4f),
                    radius = 10f,
                    center = zoneCenterOffset
                )
                drawCircle(
                    color = ElectricCyan,
                    radius = 4f,
                    center = zoneCenterOffset
                )

                // Movement Breadcrumb Trail (shows where you walked/ran!)
                if (trailPoints.size >= 2) {
                    val path = Path()
                    trailPoints.forEachIndexed { index, pt ->
                        val off = toCanvasOffset(pt.latitude, pt.longitude, clampToEdge = false)
                        if (index == 0) path.moveTo(off.x, off.y) else path.lineTo(off.x, off.y)
                    }
                    drawPath(
                        path = path,
                        color = ElectricCyan.copy(alpha = 0.72f),
                        style = Stroke(
                            width = 5f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                // Other players' radar blips
                players.filter { it.uid != myUid && it.hasLocation }.forEach { player ->
                    val pLat = if (player.pingLat != 0.0 || player.pingLng != 0.0) player.pingLat else player.lat
                    val pLng = if (player.pingLat != 0.0 || player.pingLng != 0.0) player.pingLng else player.lng
                    val pos = toCanvasOffset(pLat, pLng, clampToEdge = true)

                    val isCaught = player.gameStatus == PlayerGameStatus.CAUGHT
                    val isHunter = player.playerRole == PlayerRole.HUNTER

                    val blipColor = when {
                        isCaught -> TextSecondary.copy(alpha = 0.55f)
                        isHunter -> CrimsonHunt
                        else -> NeonEmerald
                    }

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
                        drawCircle(color = blipColor, radius = if (isTargetForMe) 9.5f else 6.5f, center = pos)
                        drawCircle(color = Color.White, radius = 3f, center = pos)
                    }

                    val tag = player.displayName.take(8)
                    labelPaint.color = blipColor.toArgb()
                    drawContext.canvas.nativeCanvas.drawText(tag, pos.x, pos.y - 16f, labelPaint)
                }

                // Draw MY real-time live position + accuracy radius + heading cone
                if (hasMyFix && myLat != null && myLng != null) {
                    val myPos = toCanvasOffset(myLat, myLng, clampToEdge = true)
                    val accuracyPx = ((myFix?.accuracyMeters ?: 6f) * pxPerMeter).coerceIn(14f, 64f)

                    // Live GPS accuracy halo
                    drawCircle(
                        color = ElectricCyan.copy(alpha = 0.16f),
                        radius = accuracyPx,
                        center = myPos
                    )
                    drawCircle(
                        color = ElectricCyan.copy(alpha = 0.45f),
                        radius = accuracyPx,
                        center = myPos,
                        style = Stroke(width = 1.5f)
                    )

                    // Heading cone (from compass or movement bearing)
                    val activeHeading = compassHeadingDeg ?: myFix?.bearingDeg
                    if (activeHeading != null) {
                        val headingAdj = activeHeading + rotationOffsetDeg
                        drawArc(
                            color = ElectricCyan.copy(alpha = 0.35f),
                            startAngle = headingAdj - 90f - 25f,
                            sweepAngle = 50f,
                            useCenter = true,
                            topLeft = myPos - Offset(38f, 38f),
                            size = Size(76f, 76f)
                        )
                    }

                    drawCircle(color = ElectricCyan, radius = 10f, center = myPos)
                    drawCircle(color = Color.White, radius = 4.5f, center = myPos)
                    labelPaint.color = ElectricCyan.toArgb()
                    drawContext.canvas.nativeCanvas.drawText("YOU", myPos.x, myPos.y + 28f, labelPaint)
                }

                // Calibrated distance scale bar at bottom-left
                val scaleMeters = if (streetZoomMode) 25f else 50f
                val scaleBarPx = scaleMeters * pxPerMeter
                val barStartX = 18f
                val barY = h - 18f
                drawLine(
                    color = ElectricCyan,
                    start = Offset(barStartX, barY),
                    end = Offset(barStartX + scaleBarPx, barY),
                    strokeWidth = 4f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = ElectricCyan,
                    start = Offset(barStartX, barY - 6f),
                    end = Offset(barStartX, barY + 2f),
                    strokeWidth = 3f
                )
                drawLine(
                    color = ElectricCyan,
                    start = Offset(barStartX + scaleBarPx, barY - 6f),
                    end = Offset(barStartX + scaleBarPx, barY + 2f),
                    strokeWidth = 3f
                )
                drawContext.canvas.nativeCanvas.drawText(
                    "${scaleMeters.toInt()}m",
                    barStartX,
                    barY - 10f,
                    scalePaint
                )
            }
        }
    }
}
