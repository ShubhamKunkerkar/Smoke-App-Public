package com.example.feature.home.impl

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.SmokingRooms
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.feature.home.api.DayCount
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * "My week": Sun–Sat of the current week, read-only, from the server (Supabase sensor_data).
 * Each day shows a badge: check = smoke-free, cigarette = smoked (count below),
 * empty ring = future / not tracked / not loaded yet. The flame shows the current streak.
 */
@Composable
internal fun MyWeekCard(
    week: List<DayCount>?,
    today: LocalDate?,
    streak: Int?,
    modifier: Modifier = Modifier,
) {
    // Before the first load, show the current week with every day unknown.
    val currentDay = today ?: LocalDate.now()
    val days = week ?: (0L..6L).map {
        DayCount(
            date = currentDay.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).plusDays(it),
            cigarettes = 0,
            tracked = false,
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    "My week",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Outlined.LocalFireDepartment,
                    contentDescription = "Smoke-free streak",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "${streak ?: "-"}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.padding(top = 10.dp))
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                days.forEach { day ->
                    val isToday = day.date == currentDay
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (isToday) Modifier
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                                    .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                                else Modifier,
                            )
                            .padding(vertical = 6.dp),
                    ) {
                        DayBadge(day)
                        Spacer(Modifier.padding(top = 4.dp))
                        Text(
                            day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        )
                        Text(
                            text = if (day.tracked) day.cigarettes.toString() else "-",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun DayBadge(day: DayCount) {
    val colors = MaterialTheme.colorScheme
    val badge = Modifier
        .size(30.dp)
        .clip(CircleShape)
    when {
        !day.tracked -> Box(
            modifier = badge.border(1.5.dp, colors.outlineVariant, CircleShape),
        )
        day.cigarettes == 0 -> Box(
            contentAlignment = Alignment.Center,
            modifier = badge.background(colors.primary),
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "Smoke-free",
                tint = colors.onPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
        else -> Box(
            contentAlignment = Alignment.Center,
            modifier = badge.background(colors.errorContainer),
        ) {
            Icon(
                imageVector = Icons.Outlined.SmokingRooms,
                contentDescription = "Smoked",
                tint = colors.onErrorContainer,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
