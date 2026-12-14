package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DomainCategory
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.trackAccentColor
import com.example.ui.viewmodel.CadenceUiState
import com.example.util.DateUtils

@Composable
fun WeeklyScreen(
    state: CadenceUiState.Ready,
    onShiftWeek: (Int) -> Unit,
    onJumpCurrentWeek: () -> Unit,
    onInspectDayInToday: (dateKey: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val weekKeys = remember(state.weekOffset) { DateUtils.weekDateKeys(state.weekOffset) }
    var inspectedDateKey by remember(state.weekOffset) {
        mutableStateOf(
            if (state.weekOffset == 0) DateUtils.todayDateKey() else weekKeys.first()
        )
    }

    val dailyTarget = state.profile.dailyTargetMinutes.toInt().coerceAtLeast(30)
    val weeklyTargetDays = state.profile.weeklyTargetDays.toInt().coerceIn(1, 7)
    val weeklyTargetMinutes = dailyTarget * weeklyTargetDays

    val weekLogs = remember(weekKeys, state.dailyLogsByDate) {
        weekKeys.map { key -> key to state.dailyLogsByDate[key] }
    }
    val totalWeekMinutes = weekLogs.sumOf { (_, log) -> (log?.totalMinutes ?: 0L).toInt() }
    val daysHitGoal = weekLogs.count { (_, log) -> ((log?.totalMinutes ?: 0L).toInt()) >= dailyTarget }

    // Streak ending today or yesterday
    val streakDays = remember(state.dailyLogsByDate, dailyTarget) {
        var streak = 0
        var offset = 0
        val todayTotal = (state.dailyLogsByDate[DateUtils.todayDateKey()]?.totalMinutes ?: 0L).toInt()
        if (todayTotal < dailyTarget) {
            offset = -1
        }
        while (offset > -365) {
            val key = DateUtils.dateKeyOffset(offset)
            val mins = (state.dailyLogsByDate[key]?.totalMinutes ?: 0L).toInt()
            if (mins >= dailyTarget) {
                streak++
                offset--
            } else {
                break
            }
        }
        streak
    }

    val activeTracks = remember(state.tracks) { state.tracks.filter { !it.archived } }
    val trackWeeklyMinutes = remember(weekLogs, activeTracks) {
        val map = mutableMapOf<String, Int>()
        for (track in activeTracks) {
            map[track.id] = weekLogs.sumOf { (_, log) ->
                (log?.trackMinutes?.get(track.id) ?: 0L).toInt()
            }
        }
        map
    }

    val domainTotals = remember(activeTracks, trackWeeklyMinutes) {
        DomainCategory.entries.associateWith { domain ->
            activeTracks.filter { it.domainEnum == domain }
                .sumOf { trackWeeklyMinutes[it.id] ?: 0 }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Week Switcher
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onShiftWeek(-1) },
                        modifier = Modifier.testTag("prev_week_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous week")
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onJumpCurrentWeek)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (state.weekOffset == 0) "This Week" else DateUtils.weekRangeLabel(state.weekOffset),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = DateUtils.weekRangeLabel(state.weekOffset),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onShiftWeek(1) },
                        enabled = state.weekOffset < 0,
                        modifier = Modifier.testTag("next_week_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next week")
                    }
                }
            }

            // 2. KPI Metrics Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WeeklyStatTile(
                        label = "WEEKLY TOTAL",
                        value = DateUtils.formatMinutesDecimalHours(totalWeekMinutes),
                        subtext = "/ ${DateUtils.formatMinutesDecimalHours(weeklyTargetMinutes)}",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    WeeklyStatTile(
                        label = "GOAL DAYS HIT",
                        value = "$daysHitGoal / $weeklyTargetDays",
                        subtext = "${DateUtils.formatMinutesCompact(dailyTarget)}+/day",
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    WeeklyStatTile(
                        label = "STREAK",
                        value = "${streakDays}d",
                        subtext = "consecutive",
                        accent = MaterialTheme.colorScheme.tertiary,
                        showFlame = streakDays > 0,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3. 7-Day Interactive Bar Chart
            item {
                val inspectedLog = state.dailyLogsByDate[inspectedDateKey]
                val inspectedMinutes = (inspectedLog?.totalMinutes ?: 0L).toInt()
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Daily Non-Negotiable Cadence",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Dashed line = ${DateUtils.formatMinutesCompact(dailyTarget)} target",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "${DateUtils.displayDateLabel(inspectedDateKey)}: ${DateUtils.formatMinutesCompact(inspectedMinutes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }

                        WeeklyBarChart(
                            weekLogs = weekLogs.map { (k, log) -> k to ((log?.totalMinutes ?: 0L).toInt()) },
                            dailyTargetMinutes = dailyTarget,
                            selectedDateKey = inspectedDateKey,
                            onSelectDateKey = { inspectedDateKey = it }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val notePreview = inspectedLog?.reflectionNote.orEmpty()
                            Text(
                                text = if (notePreview.isNotBlank()) notePreview else "Tap any day bar to inspect or edit logs.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 2
                            )
                            TextButton(
                                onClick = { onInspectDayInToday(inspectedDateKey) },
                                modifier = Modifier.testTag("open_day_in_today_button")
                            ) {
                                Text("Edit Day")
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // 4. Domain Balance Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Domain Time Balance", style = MaterialTheme.typography.titleMedium)
                        val maxDomain = (domainTotals.values.maxOrNull() ?: 1).coerceAtLeast(1)
                        DomainCategory.entries.forEach { domain ->
                            val mins = domainTotals[domain] ?: 0
                            val fraction = (mins.toFloat() / maxDomain.toFloat()).coerceIn(0f, 1f)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = domain.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.width(72.dp)
                                )
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = when (domain) {
                                        DomainCategory.CAREER -> MaterialTheme.colorScheme.primary
                                        DomainCategory.RESEARCH -> MaterialTheme.colorScheme.tertiary
                                        DomainCategory.ACADEMIC -> MaterialTheme.colorScheme.secondary
                                        DomainCategory.LIFE -> MaterialTheme.colorScheme.error
                                    },
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Text(
                                    text = DateUtils.formatMinutesDecimalHours(mins),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFamily,
                                    modifier = Modifier.width(48.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 5. Per-Track Weekly Targets
            item {
                Text(
                    text = "Track Breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(activeTracks, key = { it.id }) { track ->
                val logged = trackWeeklyMinutes[track.id] ?: 0
                val weeklyGoal = (track.effectiveTargetMinutes * weeklyTargetDays).coerceAtLeast(30)
                val progress = (logged.toFloat() / weeklyGoal.toFloat()).coerceIn(0f, 1f)
                val accent = trackAccentColor(track.accentColor)

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                                Text(track.title, style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "${DateUtils.formatMinutesCompact(logged)} / ${DateUtils.formatMinutesDecimalHours(weeklyGoal)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFamily,
                                color = accent
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = accent,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyStatTile(
    label: String,
    value: String,
    subtext: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    showFlame: Boolean = false
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showFlame) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WeeklyBarChart(
    weekLogs: List<Pair<String, Int>>,
    dailyTargetMinutes: Int,
    selectedDateKey: String,
    onSelectDateKey: (String) -> Unit
) {
    val maxMinutes = (weekLogs.maxOfOrNull { it.second } ?: 0)
        .coerceAtLeast(dailyTargetMinutes + 60)
        .coerceAtLeast(120)

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val barBgColor = MaterialTheme.colorScheme.surfaceVariant
    val thresholdColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barCount = weekLogs.size.coerceAtLeast(1)
                val slotWidth = size.width / barCount
                val barWidth = (slotWidth * 0.46f).coerceAtMost(34.dp.toPx())
                val chartHeight = size.height

                // Target threshold dashed line
                val targetY = chartHeight * (1f - (dailyTargetMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f))
                drawLine(
                    color = thresholdColor,
                    start = Offset(0f, targetY),
                    end = Offset(size.width, targetY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )

                weekLogs.forEachIndexed { index, (dateKey, mins) ->
                    val centerX = slotWidth * index + slotWidth / 2f
                    val left = centerX - barWidth / 2f
                    val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                    // Background track
                    drawRoundRect(
                        color = barBgColor,
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, chartHeight),
                        cornerRadius = radius
                    )

                    val ratio = (mins.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
                    val barHeight = (chartHeight * ratio).coerceAtLeast(if (mins > 0) 6.dp.toPx() else 0f)
                    if (barHeight > 0f) {
                        val hitTarget = mins >= dailyTargetMinutes
                        val isSelected = dateKey == selectedDateKey
                        val color = when {
                            hitTarget -> primaryColor
                            isSelected -> secondaryColor
                            else -> primaryColor.copy(alpha = 0.55f)
                        }
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(left, chartHeight - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = radius
                        )
                    }
                }
            }

            // Invisible touch overlays aligned to each column
            Row(modifier = Modifier.fillMaxSize()) {
                weekLogs.forEach { (dateKey, _) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable { onSelectDateKey(dateKey) }
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            weekLogs.forEach { (dateKey, _) ->
                val isSelected = dateKey == selectedDateKey
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectDateKey(dateKey) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = DateUtils.shortDayLabel(dateKey),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = DateUtils.dayNumberLabel(dateKey),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
