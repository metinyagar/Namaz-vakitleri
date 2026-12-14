package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.SensorsOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.CityEntity
import com.example.domain.QiblaCalculator
import com.example.qibla.rememberCompassReading
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun QiblaCompassView(
    selectedCity: CityEntity?,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val lat = selectedCity?.latitude ?: 41.0082
    val lon = selectedCity?.longitude ?: 28.9784
    val cityLabel = selectedCity?.let {
        if (it.cityName == it.stateName) it.cityName else "${it.cityName}, ${it.stateName}"
    } ?: "İstanbul"

    val qiblaBearing = QiblaCalculator.calculateQiblaBearingDegrees(lat, lon)
    val distanceKm = QiblaCalculator.calculateDistanceToKaabaKm(lat, lon)
    val compassReading by rememberCompassReading(latitude = lat, longitude = lon)

    val signedDelta = QiblaCalculator.shortestSignedDelta(
        targetBearingDeg = qiblaBearing,
        currentHeadingDeg = compassReading.trueNorthHeadingDeg.toDouble(),
    )
    val isAligned = compassReading.hasSensor && abs(signedDelta) <= 3.5

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("qibla_compass_view"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (compassReading.needsCalibration) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qibla_calibration_warning"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.primaryContainer),
                border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = stringResource(R.string.qibla_calibration_warning),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        if (!compassReading.hasSensor) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qibla_no_sensor_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SensorsOff,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.qibla_no_sensor_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Alignment status pill
        Surface(
            shape = CircleShape,
            color = if (isAligned) colorScheme.tertiaryContainer else colorScheme.surface,
            border = BorderStroke(
                1.dp,
                if (isAligned) colorScheme.tertiary else colorScheme.outline.copy(alpha = 0.4f),
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (isAligned) Icons.Rounded.CheckCircle else Icons.Rounded.Explore,
                    contentDescription = null,
                    tint = if (isAligned) colorScheme.tertiary else colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = when {
                        !compassReading.hasSensor -> "Gerçek Kuzeyden ${"%.1f".format(Locale.US, qiblaBearing)}°"
                        isAligned -> stringResource(R.string.qibla_aligned_label)
                        signedDelta > 0 -> "${abs(signedDelta).roundToInt()}° sağa dönün"
                        else -> "${abs(signedDelta).roundToInt()}° sola dönün"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isAligned) colorScheme.onTertiaryContainer else colorScheme.onSurface,
                )
            }
        }

        // Custom Responsive Warm Stone & Soft Amber Canvas Compass
        Box(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .fillMaxWidth(0.84f)
                .aspectRatio(1f)
                .semantics {
                    contentDescription =
                        "$cityLabel için Kıble açısı ${qiblaBearing.roundToInt()} derece, Kâbe mesafesi ${distanceKm.roundToInt()} kilometre."
                },
            contentAlignment = Alignment.Center,
        ) {
            val ringColor = if (isAligned) colorScheme.tertiary else colorScheme.outline
            val surfaceColor = colorScheme.surface
            val tickColor = colorScheme.onSurfaceVariant
            val amberColor = colorScheme.primary
            val northAccent = colorScheme.error
            val centerDotColor = colorScheme.onSurface
            val pulseTransition = rememberInfiniteTransition(label = "qibla_pulse")
            val radarPulse by pulseTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "qibla_radar_pulse",
            )

            Canvas(modifier = Modifier.matchParentSize()) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                if (isAligned) {
                    drawCircle(
                        color = ringColor.copy(alpha = (1f - radarPulse) * 0.42f),
                        radius = radius * (0.90f + radarPulse * 0.10f),
                        center = center,
                        style = Stroke(width = 6f * (1f - radarPulse * 0.6f)),
                    )
                }

                // Outer stone circle
                drawCircle(
                    color = surfaceColor,
                    radius = radius * 0.94f,
                    center = center,
                )
                drawCircle(
                    color = ringColor.copy(alpha = if (isAligned) 0.9f else 0.45f),
                    radius = radius * 0.94f,
                    center = center,
                    style = Stroke(width = if (isAligned) 8f else 4f),
                )

                // Rotate dial opposite to true-north heading so North stays pointing toward real North
                val dialRotation = if (compassReading.hasSensor) -compassReading.trueNorthHeadingDeg else 0f
                rotate(degrees = dialRotation, pivot = center) {
                    // 72 degree ticks (every 5°)
                    for (deg in 0 until 360 step 5) {
                        val isCardinal = deg % 90 == 0
                        val isMajor = deg % 30 == 0
                        val angleRad = Math.toRadians((deg - 90).toDouble())
                        val outerR = radius * 0.88f
                        val innerR = when {
                            isCardinal -> radius * 0.73f
                            isMajor -> radius * 0.78f
                            else -> radius * 0.83f
                        }
                        val start = Offset(
                            center.x + (innerR * cos(angleRad)).toFloat(),
                            center.y + (innerR * sin(angleRad)).toFloat(),
                        )
                        val end = Offset(
                            center.x + (outerR * cos(angleRad)).toFloat(),
                            center.y + (outerR * sin(angleRad)).toFloat(),
                        )
                        drawLine(
                            color = if (deg == 0) northAccent else tickColor.copy(alpha = if (isMajor) 0.85f else 0.35f),
                            start = start,
                            end = end,
                            strokeWidth = if (isCardinal) 5f else if (isMajor) 3f else 1.5f,
                            cap = StrokeCap.Round,
                        )
                    }

                    // Qibla Arrow rotated to Qibla Bearing from True North
                    rotate(degrees = qiblaBearing.toFloat(), pivot = center) {
                        val tipY = center.y - radius * 0.72f
                        val baseY = center.y + radius * 0.24f
                        val arrowPath = Path().apply {
                            moveTo(center.x, tipY)
                            lineTo(center.x - radius * 0.09f, center.y - radius * 0.14f)
                            lineTo(center.x, center.y - radius * 0.22f)
                            lineTo(center.x + radius * 0.09f, center.y - radius * 0.14f)
                            close()
                        }
                        drawPath(path = arrowPath, color = amberColor)
                        drawLine(
                            color = amberColor,
                            start = Offset(center.x, center.y - radius * 0.20f),
                            end = Offset(center.x, baseY),
                            strokeWidth = 6f,
                            cap = StrokeCap.Round,
                        )
                        // Subtle Kaaba square marker at tip
                        drawCircle(
                            color = amberColor,
                            radius = radius * 0.06f,
                            center = Offset(center.x, center.y - radius * 0.80f),
                        )
                    }
                }

                // Fixed top phone heading pointer
                drawLine(
                    color = centerDotColor.copy(alpha = 0.75f),
                    start = Offset(center.x, center.y - radius * 0.99f),
                    end = Offset(center.x, center.y - radius * 0.89f),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round,
                )

                // Center pivot
                drawCircle(color = amberColor, radius = 10f, center = center)
                drawCircle(color = surfaceColor, radius = 4f, center = center)
            }
        }

        // Metric Summary Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QiblaMetricCard(
                label = "Kıble Açısı",
                value = "${"%.1f".format(Locale.US, qiblaBearing)}°",
                modifier = Modifier.weight(1f),
            )
            QiblaMetricCard(
                label = "Sapma (Geom.)",
                value = "${if (compassReading.magneticDeclinationDeg >= 0) "+" else ""}${"%.1f".format(Locale.US, compassReading.magneticDeclinationDeg)}°",
                modifier = Modifier.weight(1f),
            )
            QiblaMetricCard(
                label = "Kâbe Mesafe",
                value = "${distanceKm.roundToInt()} km",
                modifier = Modifier.weight(1f),
            )
        }

        Text(
            text = "Konum: $cityLabel · Kâbe: 21.4225° K, 39.8262° D · Manyetik sapma GeomagneticField ile düzeltilir.",
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun QiblaMetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.3f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
    }
}
