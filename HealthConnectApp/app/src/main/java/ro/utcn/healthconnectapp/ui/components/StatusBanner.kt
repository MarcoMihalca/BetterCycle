package ro.utcn.healthconnectapp.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import ro.utcn.healthconnectapp.data.HealthConnectAvailability
import ro.utcn.healthconnectapp.data.TimeRange
import ro.utcn.healthconnectapp.ui.theme.HealthTheme

private val PanelShape = RoundedCornerShape(16.dp)
private val ActionButtonShape = RoundedCornerShape(10.dp)

/**
 * Shown when Google Health Connect is missing, outdated, or unsupported on the device.
 */
@Composable
fun UnavailableState(
    availability: HealthConnectAvailability,
    onInstallOrUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = HealthTheme.extendedColors
    val title = when (availability) {
        HealthConnectAvailability.NOT_INSTALLED -> "Google Health Connect nu este instalat"
        HealthConnectAvailability.UPDATE_REQUIRED -> "Actualizare necesară pentru Health Connect"
        HealthConnectAvailability.NOT_SUPPORTED -> "Dispozitiv incompatibil cu Health Connect"
        HealthConnectAvailability.AVAILABLE -> "Health Connect disponibil"
    }
    val description = when (availability) {
        HealthConnectAvailability.NOT_INSTALLED ->
            "Pentru a citi pașii, ritmul cardiac și antrenamentele tale reale, instalează aplicația oficială Google Health Connect din Google Play."
        HealthConnectAvailability.UPDATE_REQUIRED ->
            "Versiunea curentă de Google Health Connect necesită o actualizare din Google Play înainte de a putea sincroniza datele."
        HealthConnectAvailability.NOT_SUPPORTED ->
            "Acest dispozitiv sau versiunea de Android nu suportă serviciul Google Health Connect (necesită Android 8.0+ și servicii Google Play)."
        HealthConnectAvailability.AVAILABLE -> ""
    }
    val buttonLabel = when (availability) {
        HealthConnectAvailability.NOT_INSTALLED -> "Instalează din Google Play"
        HealthConnectAvailability.UPDATE_REQUIRED -> "Actualizează din Google Play"
        else -> null
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(extendedColors.warningContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = extendedColors.warning,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (buttonLabel != null) {
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onInstallOrUpdate,
                    shape = ActionButtonShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = buttonLabel)
                }
            }
        }
    }
}

/**
 * Actionable onboarding view listing the 5 metrics read from Google Health Connect
 * and providing a single primary CTA to request permissions.
 */
@Composable
fun PermissionsOnboardingState(
    grantedCount: Int,
    totalCount: Int,
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = listOf(
        Triple(Icons.AutoMirrored.Rounded.DirectionsWalk, "Pași", "Numărul total de pași parcurși"),
        Triple(Icons.Rounded.Favorite, "Ritm cardiac", "Media, minimul și maximul în bpm"),
        Triple(Icons.Rounded.LocalFireDepartment, "Calorii arse", "Energia totală consumată"),
        Triple(Icons.Rounded.Straighten, "Distanță", "Distanța parcursă în kilometri"),
        Triple(Icons.Rounded.FitnessCenter, "Sesiuni de exerciții", "Tipul, durata și ora antrenamentelor")
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = PanelShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HealthAndSafety,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Permisiuni Google Health Connect",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Acordă acces la datele tale de sănătate stocate local pe telefon. Datele nu părăsesc dispozitivul.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (grantedCount > 0 && totalCount > 0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "$grantedCount din $totalCount permisiuni acordate până acum",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                metrics.forEachIndexed { index, (icon, label, detail) ->
                    PermissionMetricRow(
                        icon = icon,
                        label = label,
                        detail = detail
                    )
                    if (index < metrics.lastIndex) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                Box(modifier = Modifier.padding(20.dp)) {
                    Button(
                        onClick = onRequestPermissions,
                        shape = ActionButtonShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Conectează Google Health Connect")
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionMetricRow(
    icon: ImageVector,
    label: String,
    detail: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Shown when Health Connect is connected and permissions are granted,
 * but there are 0 records in the selected time range.
 */
@Composable
fun EmptyDataNotice(
    timeRange: TimeRange,
    onOpenHealthConnectSettings: () -> Unit,
    onInsertSampleData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val windowText = when (timeRange) {
        TimeRange.TODAY -> "pentru azi"
        TimeRange.LAST_7_DAYS -> "în ultimele 7 zile"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                text = "Nu există înregistrări $windowText",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Conexiunea cu Google Health Connect este activă, însă nu au fost găsite date în acest interval. Conectează Google Fit, Samsung Health sau ceasul tău în setările Health Connect, ori adaugă date reale de test pe emulator.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = onOpenHealthConnectSettings,
                shape = ActionButtonShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Deschide Setări Health Connect")
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onInsertSampleData,
                shape = ActionButtonShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Science,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Adaugă date de test (Emulator)")
            }
        }
    }
}

/**
 * Actionable error state naming the problem and offering a direct retry.
 */
@Composable
fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Nu am putut citi datele de sănătate",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = onRetry,
                shape = ActionButtonShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Încearcă din nou")
            }
        }
    }
}

/**
 * Compact inline notice shown in Ready state when some read permissions were denied,
 * giving the user a direct one-tap recovery path.
 */
@Composable
fun PartialPermissionsBanner(
    missingCount: Int,
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = if (missingCount == 1) {
        "Lipsește o permisiune de citire"
    } else {
        "Lipsesc $missingCount permisiuni de citire"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRequestPermissions) {
                Text(
                    text = "Acordă",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
