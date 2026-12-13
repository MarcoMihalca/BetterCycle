package ro.utcn.healthconnectapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Hiking
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ro.utcn.healthconnectapp.data.ExerciseItem
import ro.utcn.healthconnectapp.data.formatDuration

/**
 * Clean divider-separated list row for a single ExerciseSessionRecord.
 * Designed to live directly inside a single container surface (no nested cards).
 */
@Composable
fun ExerciseRow(
    item: ExerciseItem,
    modifier: Modifier = Modifier
) {
    val subtitle = if (item.title.equals(item.typeLabel, ignoreCase = true)) {
        item.startTimeFormatted
    } else {
        "${item.typeLabel} · ${item.startTimeFormatted}"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = exerciseIconFor(item.typeLabel),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = formatDuration(item.durationMinutes),
            style = MaterialTheme.typography.labelLarge.copy(
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun exerciseIconFor(typeLabel: String): ImageVector {
    val normalized = typeLabel.lowercase()
    return when {
        "alerg" in normalized || "run" in normalized -> Icons.AutoMirrored.Rounded.DirectionsRun
        "mers" in normalized || "walk" in normalized -> Icons.AutoMirrored.Rounded.DirectionsWalk
        "cicl" in normalized || "bicicl" in normalized || "bik" in normalized -> Icons.AutoMirrored.Rounded.DirectionsBike
        "înot" in normalized || "inot" in normalized || "swim" in normalized -> Icons.Rounded.Pool
        "yoga" in normalized || "pilates" in normalized || "stretch" in normalized -> Icons.Rounded.SelfImprovement
        "drume" in normalized || "hik" in normalized -> Icons.Rounded.Hiking
        else -> Icons.Rounded.FitnessCenter
    }
}
