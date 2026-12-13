package ro.utcn.healthconnectapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt
import ro.utcn.healthconnectapp.data.formatSpeedKmh
import ro.utcn.healthconnectapp.ml.CyclingEffortPrediction
import ro.utcn.healthconnectapp.ml.CyclingMlInput
import ro.utcn.healthconnectapp.ui.theme.HealthTheme

private val PanelShape = RoundedCornerShape(16.dp)
private val ActionButtonShape = RoundedCornerShape(10.dp)
private const val LARGE_FONT_SCALE_THRESHOLD = 1.35f

/**
 * Operate-mode screen displaying the real on-device MLP neural network prediction
 * and interactive What-If sliders that re-infer live on the device.
 */
@Composable
fun MlEffortScreen(
    prediction: CyclingEffortPrediction?,
    activeInput: CyclingMlInput,
    isWhatIfMode: Boolean,
    onUpdateWhatIf: (CyclingMlInput) -> Unit,
    onResetToHealthConnect: () -> Unit,
    onAskAiAboutEffort: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isLargeFont = LocalConfiguration.current.fontScale >= LARGE_FONT_SCALE_THRESHOLD
    val extendedColors = HealthTheme.extendedColors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (prediction != null) {
            // 1. Primary Readout Surface
            item(key = "ml_primary_readout") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = PanelShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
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
                                    text = "Nivel efort",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isWhatIfMode) {
                                            extendedColors.warningContainer
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (isWhatIfMode) "Simulare" else "Health Connect",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isWhatIfMode) {
                                        extendedColors.warning
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (isLargeFont) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                EffortScoreReadout(score = prediction.effortScore)
                                Text(
                                    text = prediction.effortLevel.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                EffortScoreReadout(score = prediction.effortScore)
                                Text(
                                    text = prediction.effortLevel.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = extendedColors.heartRate,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Zona cardiacă: ${prediction.heartRateZone}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = prediction.effortLevel.guidance,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 2. Hairline-separated 2x2 metric table (single surface, no nested cards)
            item(key = "ml_metrics_table") {
                val fatigueTint = if (prediction.fatigueRiskPercent >= 65) {
                    extendedColors.warning
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = PanelShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    if (isLargeFont) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            MlTableCell(
                                icon = Icons.Rounded.ErrorOutline,
                                iconTint = fatigueTint,
                                label = "Risc oboseală",
                                value = "${prediction.fatigueRiskPercent}%",
                                modifier = Modifier.fillMaxWidth()
                            )
                            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            MlTableCell(
                                icon = Icons.Rounded.Bedtime,
                                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                label = "Recuperare recomandată",
                                value = "${prediction.recoveryHours} ore",
                                modifier = Modifier.fillMaxWidth()
                            )
                            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            MlTableCell(
                                icon = Icons.Rounded.Speed,
                                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                label = "Cadență optimă",
                                value = "${prediction.recommendedCadenceRpm} RPM",
                                modifier = Modifier.fillMaxWidth()
                            )
                            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            MlTableCell(
                                icon = Icons.Rounded.Verified,
                                iconTint = MaterialTheme.colorScheme.primary,
                                label = "Pregătire / Formă",
                                value = "${prediction.readinessScore}/100",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                            ) {
                                MlTableCell(
                                    icon = Icons.Rounded.ErrorOutline,
                                    iconTint = fatigueTint,
                                    label = "Risc oboseală",
                                    value = "${prediction.fatigueRiskPercent}%",
                                    modifier = Modifier.weight(1f)
                                )
                                VerticalDivider(
                                    modifier = Modifier.fillMaxHeight(),
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                                MlTableCell(
                                    icon = Icons.Rounded.Bedtime,
                                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    label = "Recuperare",
                                    value = "${prediction.recoveryHours} ore",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                            ) {
                                MlTableCell(
                                    icon = Icons.Rounded.Speed,
                                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    label = "Cadență optimă",
                                    value = "${prediction.recommendedCadenceRpm} RPM",
                                    modifier = Modifier.weight(1f)
                                )
                                VerticalDivider(
                                    modifier = Modifier.fillMaxHeight(),
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                                MlTableCell(
                                    icon = Icons.Rounded.Verified,
                                    iconTint = MaterialTheme.colorScheme.primary,
                                    label = "Pregătire",
                                    value = "${prediction.readinessScore}/100",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "ml_empty_state") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = PanelShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Modelul ML este pregătit",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Conectează Health Connect pentru a analiza datele tale reale de ciclism sau pornește o simulare What-If mai jos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = {
                                onUpdateWhatIf(
                                    CyclingMlInput(
                                        avgHeartRateBpm = 145,
                                        maxHeartRateBpm = 165,
                                        distanceKm = 20.0,
                                        durationMinutes = 50.0,
                                        avgSpeedKmh = 24.0,
                                        caloriesKcal = 525.0
                                    )
                                )
                            },
                            shape = ActionButtonShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Pornește simulare What-If")
                        }
                    }
                }
            }
        }

        // 3. Interactive What-If ML Simulation
        item(key = "ml_what_if_panel") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = PanelShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Simulare „Ce-ar fi dacă?”",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Text(
                        text = "Modifică pulsul, distanța sau durata pentru a recalcula instant rețeaua neuronală.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Slider 1: Avg Heart Rate (95..195 BPM)
                    val hrValue = activeInput.avgHeartRateBpm.coerceIn(95, 195).toFloat()
                    WhatIfSliderRow(
                        label = "Puls mediu",
                        valueLabel = "${hrValue.roundToInt()} bpm",
                        value = hrValue,
                        valueRange = 95f..195f,
                        onValueChange = { newHrFloat ->
                            val newAvgHr = newHrFloat.roundToInt()
                            val newMaxHr = (newAvgHr + 18).coerceIn(newAvgHr, 205)
                            val estCalories = estimateCalories(
                                durationMinutes = activeInput.durationMinutes,
                                avgHr = newAvgHr
                            )
                            onUpdateWhatIf(
                                activeInput.copy(
                                    avgHeartRateBpm = newAvgHr,
                                    maxHeartRateBpm = newMaxHr,
                                    caloriesKcal = estCalories
                                )
                            )
                        }
                    )

                    // Slider 2: Distance (0..120 km)
                    val distValue = activeInput.distanceKm.toFloat().coerceIn(0f, 120f)
                    WhatIfSliderRow(
                        label = "Distanță",
                        valueLabel = String.format(Locale("ro", "RO"), "%.1f km", distValue),
                        value = distValue,
                        valueRange = 0f..120f,
                        onValueChange = { newDistFloat ->
                            val newDist = (newDistFloat * 10f).roundToInt() / 10.0
                            val newSpeed = computeSpeedKmh(newDist, activeInput.durationMinutes)
                            onUpdateWhatIf(
                                activeInput.copy(
                                    distanceKm = newDist,
                                    avgSpeedKmh = newSpeed
                                )
                            )
                        }
                    )

                    // Slider 3: Duration (10..240 min)
                    val durValue = activeInput.durationMinutes.toFloat().coerceIn(10f, 240f)
                    WhatIfSliderRow(
                        label = "Durată",
                        valueLabel = "${durValue.roundToInt()} min",
                        value = durValue,
                        valueRange = 10f..240f,
                        onValueChange = { newDurFloat ->
                            val newDur = newDurFloat.roundToInt().toDouble()
                            val newSpeed = computeSpeedKmh(activeInput.distanceKm, newDur)
                            val estCalories = estimateCalories(
                                durationMinutes = newDur,
                                avgHr = activeInput.avgHeartRateBpm
                            )
                            onUpdateWhatIf(
                                activeInput.copy(
                                    durationMinutes = newDur,
                                    avgSpeedKmh = newSpeed,
                                    caloriesKcal = estCalories
                                )
                            )
                        }
                    )

                    if (isLargeFont) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Viteză rezultată: ${formatSpeedKmh(activeInput.avgSpeedKmh)}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (isWhatIfMode) {
                                TextButton(onClick = onResetToHealthConnect) {
                                    Icon(
                                        imageVector = Icons.Rounded.Restore,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = "Revino la datele reale")
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Viteză rezultată: ${formatSpeedKmh(activeInput.avgSpeedKmh)}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (isWhatIfMode) {
                                TextButton(onClick = onResetToHealthConnect) {
                                    Icon(
                                        imageVector = Icons.Rounded.Restore,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = "Revino la datele reale")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Ask AI Coach CTA
        item(key = "ml_ask_ai_cta") {
            Button(
                onClick = {
                    val prompt = buildEffortCoachPrompt(prediction, activeInput)
                    onAskAiAboutEffort(prompt)
                },
                shape = ActionButtonShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Întreabă Antrenorul AI despre acest efort")
            }
        }

        // 5. Compact Model Transparency Footer
        if (prediction != null) {
            item(key = "ml_model_footer") {
                val formattedMs = String.format(
                    Locale("ro", "RO"),
                    "%.2f",
                    prediction.inferenceTimeMs
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 12.dp, start = 2.dp, end = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = prediction.modelSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Inferență locală: $formattedMs ms",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EffortScoreReadout(score: Int) {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = score.toString(),
            style = MaterialTheme.typography.displaySmall.copy(
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "/100",
            style = MaterialTheme.typography.titleMedium.copy(
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp)
        )
    }
}

@Composable
private fun MlTableCell(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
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
private fun WhatIfSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = label }
        )
    }
}

private fun computeSpeedKmh(distanceKm: Double, durationMinutes: Double): Double {
    if (durationMinutes <= 0.0 || distanceKm <= 0.0) return 0.0
    return (distanceKm / (durationMinutes / 60.0)).coerceIn(0.0, 55.0)
}

private fun estimateCalories(durationMinutes: Double, avgHr: Int): Double {
    if (durationMinutes <= 0.0) return 0.0
    val intensityFactor = (avgHr / 145.0).coerceIn(0.5, 1.5)
    return (durationMinutes * 10.5 * intensityFactor).coerceAtLeast(0.0)
}

private fun buildEffortCoachPrompt(
    prediction: CyclingEffortPrediction?,
    input: CyclingMlInput
): String {
    val dist = String.format(Locale("ro", "RO"), "%.1f", input.distanceKm)
    val dur = input.durationMinutes.roundToInt()
    return if (prediction != null) {
        "Am un scor de efort ${prediction.effortScore}/100 (${prediction.effortLevel.label}), risc de oboseală ${prediction.fatigueRiskPercent}%, puls mediu ${input.avgHeartRateBpm} bpm pe $dist km în $dur min. Cum interpretezi acest efort și ce îmi recomanzi pentru recuperare?"
    } else {
        "Am pedalat $dist km în $dur min cu puls mediu ${input.avgHeartRateBpm} bpm. Cum evaluezi acest efort și ce îmi recomanzi?"
    }
}
