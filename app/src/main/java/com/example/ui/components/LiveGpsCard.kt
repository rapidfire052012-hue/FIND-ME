package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.GameZoneMath
import com.example.location.GpsFix
import com.example.location.GpsSignalQuality
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonHunt
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.RadarElevatedSurface
import com.example.ui.theme.RadarNavySurface
import com.example.ui.theme.TacticalBorder
import kotlin.math.roundToInt

@Composable
fun LiveGpsCard(
    hasPermission: Boolean,
    currentFix: GpsFix?,
    placeName: String?,
    compassHeadingDeg: Float?,
    zoneDistanceMeters: Float? = null,
    zoneBearingDeg: Float? = null,
    activeZoneRadiusMeters: Int? = null,
    onRequestPermission: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val quality = currentFix?.signalQuality
    val accent = when {
        !hasPermission -> CrimsonHunt
        currentFix == null -> AmberAlert
        quality == GpsSignalQuality.EXCELLENT || quality == GpsSignalQuality.GOOD -> NeonEmerald
        quality == GpsSignalQuality.FAIR -> ElectricCyan
        else -> AmberAlert
    }

    Surface(
        color = RadarElevatedSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Icon(
                        imageVector = if (hasPermission) Icons.Default.GpsFixed else Icons.Default.GpsOff,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            !hasPermission -> "GPS PERMISSION NEEDED"
                            currentFix == null -> "SCANNING SATELLITES..."
                            else -> "LIVE GPS • ${quality?.label} (±${currentFix.accuracyMeters.roundToInt()}m)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!hasPermission && onRequestPermission != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onRequestPermission,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonHunt),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("ALLOW", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (hasPermission && currentFix != null) {
                // Street / Society / City Location Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = placeName ?: "Resolving street / society area...",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Telemetry Chips Grid (Coordinates, Movement, Compass / Zone Edge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = RadarNavySurface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Text("COORDINATES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${"%.5f".format(currentFix.latitude)}, ${"%.5f".format(currentFix.longitude)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        color = RadarNavySurface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Text("MOVEMENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val dir = (currentFix.bearingDeg ?: compassHeadingDeg)?.let {
                                " • ${GameZoneMath.compassDirection(it)}"
                            } ?: ""
                            Text(
                                text = currentFix.movementLabel + dir,
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonEmerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (zoneDistanceMeters != null && activeZoneRadiusMeters != null) {
                    val insideRemaining = (activeZoneRadiusMeters - zoneDistanceMeters).roundToInt()
                    val centerDir = zoneBearingDeg?.let { GameZoneMath.compassDirection(it) } ?: ""
                    val inside = insideRemaining >= 0
                    Surface(
                        color = (if (inside) NeonEmerald else CrimsonHunt).copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, (if (inside) NeonEmerald else CrimsonHunt).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = null,
                                tint = if (inside) NeonEmerald else CrimsonHunt,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (inside) {
                                    "${zoneDistanceMeters.roundToInt()}m $centerDir from center • ${insideRemaining}m inside ${activeZoneRadiusMeters}m zone"
                                } else {
                                    "${(-insideRemaining)}m OUTSIDE ${activeZoneRadiusMeters}m zone — head back!"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (inside) NeonEmerald else CrimsonHunt
                            )
                        }
                    }
                }
            } else if (hasPermission) {
                Text(
                    text = "Locking onto high-accuracy GPS satellites for your street/society position...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "Allow precise GPS so Find Me can track where you stand, your movement trail, and the play circle.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
