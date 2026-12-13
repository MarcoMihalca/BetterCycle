package ro.utcn.healthconnectapp.ui.components

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ro.utcn.healthconnectapp.data.HeartRateSummary
import ro.utcn.healthconnectapp.data.formatCalories
import ro.utcn.healthconnectapp.data.formatDistanceKm
import ro.utcn.healthconnectapp.data.formatDuration
import ro.utcn.healthconnectapp.data.formatSpeedKmh
import ro.utcn.healthconnectapp.data.formatSteps
import ro.utcn.healthconnectapp.ml.CyclingEffortPrediction
import ro.utcn.healthconnectapp.ui.theme.HealthTheme

private val SurfaceShape = RoundedCornerShape(16.dp)
private const val LARGE_FONT_SCALE_THRESHOLD = 1.35f

/**
 * Cycling-first primary summary surface pairing Distance, Average Speed, and Cycling Time
 * above a hairline divider, and Heart Rate + Cardiac Zone below — zero nested cards.
 */
@Composable
fun PrimaryMetricsSection(
    distanceMeters: Double,
    avgSpeedKmh: Double,
    totalCyclingMinutes: Long,
    heartRate: HeartRateSummary?,
    heartRateZone: String? = null,
    modifier: Modifier = Modifier
) {
    val extendedColors = HealthTheme.extendedColors
    val isLargeFont = LocalConfiguration.current.fontScale >= LARGE_FONT_SCALE_THRESHOLD

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = SurfaceShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Cycling primary block: Distance + Speed & Cycling Duration
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                MetricLabelRow(
                    icon = Icons.AutoMirrored.Rounded.DirectionsBike,
                    label = "Distanță pedalată",
                    iconTint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = formatDistanceKm(distanceMeters),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (isLargeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CyclingSubMetric(
                            icon = Icons.Rounded.Speed,
                            label = "Viteză medie",
                            value = formatSpeedKmh(avgSpeedKmh)
                        )
                        CyclingSubMetric(
                            icon = Icons.Rounded.Schedule,
                            label = "Timp pe bicicletă",
                            value = formatDuration(totalCyclingMinutes)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CyclingSubMetric(
                            icon = Icons.Rounded.Speed,
                            label = "Viteză medie",
                            value = formatSpeedKmh(avgSpeedKmh),
                            modifier = Modifier.weight(1f)
                        )
                        CyclingSubMetric(
                            icon = Icons.Rounded.Schedule,
                            label = "Timp pe bicicletă",
                            value = formatDuration(totalCyclingMinutes),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // Heart Rate + Cardiac Zone block
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                if (isLargeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MetricLabelRow(
                            icon = Icons.Rounded.Favorite,
                            label = "Puls & zonă cardiacă",
                            iconTint = extendedColors.heartRate
                        )
                        if (heartRate != null && !heartRateZone.isNullOrBlank()) {
                            HeartRateZoneBadge(zone = heartRateZone)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetricLabelRow(
                            icon = Icons.Rounded.Favorite,
                            label = "Puls & zonă cardiacă",
                            iconTint = extendedColors.heartRate
                        )
                        if (heartRate != null && !heartRateZone.isNullOrBlank()) {
                            HeartRateZoneBadge(zone = heartRateZone)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (heartRate != null) {
                    if (isLargeFont) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            HeartRateAverageReadout(averageBpm = heartRate.averageBpm)
                            Text(
                                text = "Min ${heartRate.minBpm} · Max ${heartRate.maxBpm} bpm",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            HeartRateAverageReadout(averageBpm = heartRate.averageBpm)
                            Text(
                                text = "Min ${heartRate.minBpm} · Max ${heartRate.maxBpm}",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    }
                } else {
                    Text(
                        text = "— bpm",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Nicio măsurătoare în intervalul selectat",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CyclingSubMetric(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun HeartRateZoneBadge(zone: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = zone,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HeartRateAverageReadout(averageBpm: Int) {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = averageBpm.toString(),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "bpm medie",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 3.dp)
        )
    }
}

/**
 * Compact 2-column horizontal strip for Calories burned and Daily steps,
 * stacking vertically at large accessibility font scales so numbers never wrap awkwardly.
 */
@Composable
fun SecondaryMetricsRow(
    totalCaloriesKcal: Double,
    steps: Long,
    modifier: Modifier = Modifier
) {
    val isLargeFont = LocalConfiguration.current.fontScale >= LARGE_FONT_SCALE_THRESHOLD

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = SurfaceShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        if (isLargeFont) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SecondaryMetricCell(
                    icon = Icons.Rounded.LocalFireDepartment,
                    label = "Calorii arse",
                    value = formatCalories(totalCaloriesKcal),
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                SecondaryMetricCell(
                    icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                    label = "Pași zilnici",
                    value = formatSteps(steps),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                SecondaryMetricCell(
                    icon = Icons.Rounded.LocalFireDepartment,
                    label = "Calorii arse",
                    value = formatCalories(totalCaloriesKcal),
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                SecondaryMetricCell(
                    icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                    label = "Pași zilnici",
                    value = formatSteps(steps),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Restrained single-surface preview strip of the on-device MLP cycling effort prediction,
 * linking directly to the Analiză ML tab.
 */
@Composable
fun MlEffortPreviewStrip(
    prediction: CyclingEffortPrediction,
    onOpenMlTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLargeFont = LocalConfiguration.current.fontScale >= LARGE_FONT_SCALE_THRESHOLD

    Surface(
        onClick = onOpenMlTab,
        modifier = modifier.fillMaxWidth(),
        shape = SurfaceShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        if (isLargeFont) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MlPreviewSummary(prediction = prediction)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Analiză ML",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MlPreviewSummary(
                    prediction = prediction,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Analiză ML",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MlPreviewSummary(
    prediction: CyclingEffortPrediction,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Insights,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = prediction.effortLevel.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "Scor ${prediction.effortScore}/100 · Risc oboseală ${prediction.fatigueRiskPercent}%",
            style = MaterialTheme.typography.bodySmall.copy(
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SecondaryMetricCell(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        MetricLabelRow(
            icon = icon,
            label = label,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MetricLabelRow(
    icon: ImageVector,
    label: String,
    iconTint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Calm pulsing skeleton matching the exact structure of the cycling dashboard
 * so loading never drops a bare spinner in an empty screen.
 */
@Composable
fun DashboardSkeleton(modifier: Modifier = Modifier) {
    val extendedColors = HealthTheme.extendedColors
    val infiniteTransition = rememberInfiniteTransition(label = "skeletonPulse")
    val pulseColor by infiniteTransition.animateColor(
        initialValue = extendedColors.skeletonBase,
        targetValue = extendedColors.skeletonHighlight,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonColor"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .semantics { contentDescription = "Se încarcă datele de ciclism și sănătate" }
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Segmented toggle placeholder
        SkeletonBar(
            color = pulseColor,
            height = 40.dp,
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp
        )

        // Primary cycling + HR metrics placeholder
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = SurfaceShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                    SkeletonBar(color = pulseColor, height = 14.dp, modifier = Modifier.width(120.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    SkeletonBar(color = pulseColor, height = 36.dp, modifier = Modifier.width(156.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        SkeletonBar(color = pulseColor, height = 28.dp, modifier = Modifier.weight(1f))
                        SkeletonBar(color = pulseColor, height = 28.dp, modifier = Modifier.weight(1f))
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    SkeletonBar(color = pulseColor, height = 14.dp, modifier = Modifier.width(136.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SkeletonBar(color = pulseColor, height = 24.dp, modifier = Modifier.width(110.dp))
                        SkeletonBar(color = pulseColor, height = 18.dp, modifier = Modifier.width(108.dp))
                    }
                }
            }
        }

        // ML Effort Preview strip placeholder
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = SurfaceShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkeletonBar(color = pulseColor, height = 14.dp, modifier = Modifier.width(132.dp))
                    SkeletonBar(color = pulseColor, height = 12.dp, modifier = Modifier.width(176.dp))
                }
                SkeletonBar(color = pulseColor, height = 16.dp, modifier = Modifier.width(76.dp))
            }
        }

        // Secondary metrics placeholder
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = SurfaceShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    SkeletonBar(color = pulseColor, height = 14.dp, modifier = Modifier.width(84.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    SkeletonBar(color = pulseColor, height = 24.dp, modifier = Modifier.width(96.dp))
                }
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    SkeletonBar(color = pulseColor, height = 14.dp, modifier = Modifier.width(72.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    SkeletonBar(color = pulseColor, height = 24.dp, modifier = Modifier.width(88.dp))
                }
            }
        }

        // Exercises section placeholder
        SkeletonBar(color = pulseColor, height = 16.dp, modifier = Modifier.width(140.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = SurfaceShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                repeat(2) { index ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SkeletonBar(
                            color = pulseColor,
                            height = 36.dp,
                            modifier = Modifier.width(36.dp),
                            cornerRadius = 10.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            SkeletonBar(color = pulseColor, height = 14.dp, modifier = Modifier.width(136.dp))
                            Spacer(modifier = Modifier.height(6.dp))
                            SkeletonBar(color = pulseColor, height = 12.dp, modifier = Modifier.width(104.dp))
                        }
                        SkeletonBar(color = pulseColor, height = 14.dp, modifier = Modifier.width(48.dp))
                    }
                    if (index == 0) {
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SkeletonBar(
    color: Color,
    height: Dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 6.dp
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(color)
    )
}
