package com.eventos.banana.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import com.eventos.banana.R

@Composable
fun RatingBadgeChip(
    badge: String,
    averageRating: Double,
    ratingCount: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    var showTooltip by remember { mutableStateOf(false) }

    val containerColor = when {
        badge == "🍌💫" -> Color(0xFFFFF3E0)
        badge == "🏆" -> Color(0xFFE8F5E9)
        badge == "🍌" -> Color(0xFFFFF8E1)
        badge == "⭐" -> Color(0xFFE3F2FD)
        badge == "👍" -> MaterialTheme.colorScheme.surfaceVariant
        badge == "🌱" -> Color(0xFFF3E5F5)
        badge == "⚠️" -> Color(0xFFFFEBEE)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    val badgeLabel = when (badge) {
        "🍌💫" -> stringResource(R.string.rating_badge_streak)
        "🏆" -> stringResource(R.string.rating_badge_perfect)
        "🍌" -> stringResource(R.string.rating_badge_reliable)
        "⭐" -> stringResource(R.string.rating_badge_good)
        "👍" -> stringResource(R.string.rating_badge_ok)
        "🌱" -> stringResource(R.string.rating_badge_new)
        "⚠️" -> stringResource(R.string.rating_badge_caution)
        else -> badge
    }

    Box {
        if (compact) {
            Row(
                modifier = modifier.clickable { if (ratingCount > 0) showTooltip = true },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(badge, fontSize = 12.sp)
                if (ratingCount > 0) {
                    Text(
                        String.format("%.1f", averageRating),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Row(
                modifier = modifier
                    .clickable { if (ratingCount > 0) showTooltip = true }
                    .background(containerColor, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(badge, fontSize = 14.sp)
                if (ratingCount > 0) {
                    Text(
                        "${String.format("%.1f", averageRating)} ($ratingCount)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (showTooltip && ratingCount > 0) {
            Popup(
                alignment = Alignment.TopCenter,
                onDismissRequest = { showTooltip = false }
            ) {
                Column(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.inverseSurface, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                        .widthIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(badge, fontSize = 20.sp)
                        Text(badgeLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.inverseOnSurface)
                    }
                    Text(
                        stringResource(R.string.rating_tooltip_average, String.format("%.2f", averageRating)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface
                    )
                    Text(
                        stringResource(R.string.rating_tooltip_count, ratingCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface
                    )
                }
            }
        }
    }
}
