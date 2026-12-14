package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DomainCategory
import com.example.model.FocusTrack
import com.example.model.Milestone
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.trackAccentColor
import com.example.ui.viewmodel.CadenceUiState
import com.example.util.DateUtils

@Composable
fun TodayScreen(
    state: CadenceUiState.Ready,
    onShiftDate: (Int) -> Unit,
    onSelectToday: () -> Unit,
    onOpenScheduleSettings: () -> Unit,
    onStartTimer: (trackId: String) -> Unit,
    onStopAndLogTimer: () -> Unit,
    onCancelTimer: () -> Unit,
    onLogMinutes: (trackId: String, deltaMinutes: Int) -> Unit,
    onOpenCustomMinutes: (FocusTrack) -> Unit,
    onToggleMilestone: (milestoneId: String, completed: Boolean) -> Unit,
    onOpenAddMilestone: (trackId: String) -> Unit,
    onOpenAddTrack: () -> Unit,
    onOpenReflection: () -> Unit,
    modifier: Modifier = Modifier
) {
    var domainFilter by remember { mutableStateOf<DomainCategory?>(null) }
    val expandedTrackIds = remember { mutableStateMapOf<String, Boolean>() }

    val selectedLog = state.dailyLogsByDate[state.selectedDateKey]
    val loggedTodayMinutes = (selectedLog?.totalMinutes ?: 0L).toInt()
    val dailyTarget = state.profile.dailyTargetMinutes.toInt().coerceAtLeast(30)

    val activeTracks = remember(state.tracks, domainFilter) {
        state.tracks
            .filter { !it.archived }
            .filter { domainFilter == null || it.domainEnum == domainFilter }
    }

    val milestonesByTrack = remember(state.milestones) {
        state.milestones.groupBy { it.trackId }
    }

    val activeTimerTrack = state.tracks.firstOrNull { it.id == state.profile.activeTimerTrackId }
    val isTimerRunning = activeTimerTrack != null && state.profile.activeTimerStartEpochMs > 0L

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Date selector & Day Window pill
            item {
                DayHeaderBar(
                    selectedDateKey = state.selectedDateKey,
                    dayStartMinute = state.profile.dayStartMinute.toInt(),
                    dayEndMinute = state.profile.dayEndMinute.toInt(),
                    onShiftDate = onShiftDate,
                    onSelectToday = onSelectToday,
                    onOpenScheduleSettings = onOpenScheduleSettings
                )
            }

            // 2. Live Stopwatch Banner (when active)
            if (isTimerRunning) {
                item {
                    val elapsedMs = (state.nowEpochMs - state.profile.activeTimerStartEpochMs).coerceAtLeast(0L)
                    LiveTimerBanner(
                        track = activeTimerTrack!!,
                        elapsedMs = elapsedMs,
                        onFinishAndLog = onStopAndLogTimer,
                        onDiscard = onCancelTimer
                    )
                }
            }

            // 3. Hero Non-Negotiable Progress + Day Window Pacing Card
            item {
                DailyHeroCard(
                    loggedMinutes = loggedTodayMinutes,
                    targetMinutes = dailyTarget,
                    dayStartMinute = state.profile.dayStartMinute.toInt(),
                    dayEndMinute = state.profile.dayEndMinute.toInt(),
                    nowMinute = state.nowMinuteOfDay,
                    isToday = state.selectedDateKey == DateUtils.todayDateKey(),
                    tracksCompletedCount = state.tracks.count { track ->
                        !track.archived && !track.flexible &&
                            ((selectedLog?.trackMinutes?.get(track.id) ?: 0L) >= track.minTargetMinutes)
                    },
                    coreTracksCount = state.tracks.count { !it.archived && !it.flexible },
                    onEditSchedule = onOpenScheduleSettings
                )
            }

            // 4. Domain Filter Strip + Add Block action
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = domainFilter == null,
                        onClick = { domainFilter = null },
                        label = { Text("All (${state.tracks.count { !it.archived }})") }
                    )
                    DomainCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = domainFilter == cat,
                            onClick = { domainFilter = if (domainFilter == cat) null else cat },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                    TextButton(
                        onClick = onOpenAddTrack,
                        modifier = Modifier.testTag("today_add_track_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Track")
                    }
                }
            }

            // 5. Track Cards
            if (activeTracks.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No tracks in this domain yet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Add an Academic, Research, or Life block to evolve your daily system.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(onClick = onOpenAddTrack) {
                                Text("Add Focus Track")
                            }
                        }
                    }
                }
            } else {
                items(activeTracks, key = { it.id }) { track ->
                    val loggedForTrack = (selectedLog?.trackMinutes?.get(track.id) ?: 0L).toInt()
                    val trackMilestones = milestonesByTrack[track.id].orEmpty()
                    val isThisTimerActive = isTimerRunning && state.profile.activeTimerTrackId == track.id
                    val isExpanded = expandedTrackIds[track.id] ?: false

                    FocusTrackCard(
                        track = track,
                        loggedMinutes = loggedForTrack,
                        milestones = trackMilestones,
                        isTimerActive = isThisTimerActive,
                        isExpanded = isExpanded,
                        onToggleExpand = { expandedTrackIds[track.id] = !isExpanded },
                        onStartOrStopTimer = {
                            if (isThisTimerActive) onStopAndLogTimer() else onStartTimer(track.id)
                        },
                        onQuickLog = { delta -> onLogMinutes(track.id, delta) },
                        onOpenCustomMinutes = { onOpenCustomMinutes(track) },
                        onToggleMilestone = onToggleMilestone,
                        onAddMilestone = { onOpenAddMilestone(track.id) }
                    )
                }
            }

            // 6. Daily Reflection & Memory Recall Card
            item {
                DailyReflectionCard(
                    dateLabel = DateUtils.displayDateLabel(state.selectedDateKey),
                    reflectionNote = selectedLog?.reflectionNote.orEmpty(),
                    focusRating = (selectedLog?.focusRating ?: 0L).toInt(),
                    onClick = onOpenReflection
                )
            }
        }
    }
}

@Composable
private fun DayHeaderBar(
    selectedDateKey: String,
    dayStartMinute: Int,
    dayEndMinute: Int,
    onShiftDate: (Int) -> Unit,
    onSelectToday: () -> Unit,
    onOpenScheduleSettings: () -> Unit
) {
    val isToday = selectedDateKey == DateUtils.todayDateKey()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { onShiftDate(-1) },
                modifier = Modifier.testTag("prev_day_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous day"
                )
            }
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onSelectToday)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = DateUtils.displayDateLabel(selectedDateKey),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (!isToday) {
                    Text(
                        text = "Tap to jump to Today",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(
                onClick = { onShiftDate(1) },
                modifier = Modifier.testTag("next_day_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next day"
                )
            }
        }

        Surface(
            onClick = onOpenScheduleSettings,
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("day_window_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${DateUtils.formatMinuteOfDay24(dayStartMinute)}–${DateUtils.formatMinuteOfDay24(dayEndMinute)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun LiveTimerBanner(
    track: FocusTrack,
    elapsedMs: Long,
    onFinishAndLog: () -> Unit,
    onDiscard: () -> Unit
) {
    val accent = trackAccentColor(track.accentColor)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, accent, RoundedCornerShape(20.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = "ACTIVE FOCUS · ${track.title.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = DateUtils.formatStopwatch(elapsedMs),
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDiscard,
                    modifier = Modifier.testTag("discard_timer_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Discard timer",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onFinishAndLog,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("stop_and_log_timer_button")
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log")
                }
            }
        }
    }
}

@Composable
private fun DailyHeroCard(
    loggedMinutes: Int,
    targetMinutes: Int,
    dayStartMinute: Int,
    dayEndMinute: Int,
    nowMinute: Int,
    isToday: Boolean,
    tracksCompletedCount: Int,
    coreTracksCount: Int,
    onEditSchedule: () -> Unit
) {
    val rawProgress = if (targetMinutes > 0) loggedMinutes.toFloat() / targetMinutes.toFloat() else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "daily_progress"
    )
    val windowMetrics = DateUtils.computeDayWindowMetrics(dayStartMinute, dayEndMinute, nowMinute)
    val remainingToTarget = (targetMinutes - loggedMinutes).coerceAtLeast(0)
    val goalHit = loggedMinutes >= targetMinutes

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackBgColor = MaterialTheme.colorScheme.outlineVariant

    val statusText = when {
        goalHit -> "NON-NEGOTIABLE COMPLETE"
        !isToday -> "LOGGED FOR DAY"
        rawProgress >= windowMetrics.progressFraction -> "ON PACE"
        else -> "PUSH REQUIRED"
    }
    val statusColor = when {
        goalHit -> primaryColor
        rawProgress >= windowMetrics.progressFraction -> primaryColor
        else -> secondaryColor
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(116.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 11.dp.toPx()
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                        drawArc(
                            color = trackBgColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = if (goalHit) primaryColor else primaryColor.copy(alpha = 0.95f),
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = DateUtils.formatMinutesDecimalHours(loggedMinutes),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "/ ${DateUtils.formatMinutesDecimalHours(targetMinutes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = statusColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = if (goalHit) {
                            "10h+ target locked in!"
                        } else {
                            "${DateUtils.formatMinutesCompact(remainingToTarget)} left to hit daily goal"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$tracksCompletedCount / $coreTracksCount core blocks hit minimum today",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Day Window Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DAY WINDOW · ${DateUtils.formatMinuteOfDay(dayStartMinute)} → ${DateUtils.formatMinuteOfDay(dayEndMinute)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onEditSchedule)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Edit day start and end time",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isToday) "${DateUtils.formatMinutesCompact(windowMetrics.remainingMinutes)} left" else "Adjust",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { if (isToday) windowMetrics.progressFraction else 1f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FocusTrackCard(
    track: FocusTrack,
    loggedMinutes: Int,
    milestones: List<Milestone>,
    isTimerActive: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onStartOrStopTimer: () -> Unit,
    onQuickLog: (Int) -> Unit,
    onOpenCustomMinutes: () -> Unit,
    onToggleMilestone: (String, Boolean) -> Unit,
    onAddMilestone: () -> Unit
) {
    val accent = trackAccentColor(track.accentColor)
    val minTarget = track.minTargetMinutes.toInt()
    val targetDenominator = track.effectiveTargetMinutes
    val progress = (loggedMinutes.toFloat() / targetDenominator.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "track_progress"
    )
    val minHit = !track.flexible && minTarget > 0 && loggedMinutes >= minTarget
    val completedMilestones = milestones.count { it.completed }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isTimerActive) 1.5.dp else 1.dp,
                color = if (isTimerActive) accent else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(20.dp)
            )
            .testTag("track_card_${track.id}")
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Colored vertical accent bar
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accent)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (minHit) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Minimum target met",
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = track.domainEnum.shortLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                            Text(
                                text = "· ${track.targetRangeLabel()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = DateUtils.formatMinutesCompact(loggedMinutes),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (loggedMinutes > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (track.maxTargetMinutes > 0) {
                            Text(
                                text = "${(progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                // Quick Controls Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onStartOrStopTimer,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isTimerActive) MaterialTheme.colorScheme.error else accent.copy(alpha = 0.18f),
                            contentColor = if (isTimerActive) MaterialTheme.colorScheme.onError else accent
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("timer_toggle_${track.id}")
                    ) {
                        Icon(
                            imageVector = if (isTimerActive) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = if (isTimerActive) "Stop timer" else "Start timer",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isTimerActive) "Stop" else "Focus",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    listOf(15, 30, 60).forEach { mins ->
                        OutlinedButton(
                            onClick = { onQuickLog(mins) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("quick_log_${mins}_${track.id}")
                        ) {
                            Text(
                                text = if (mins == 60) "+1h" else "+${mins}m",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenCustomMinutes,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("±", style = MaterialTheme.typography.labelMedium)
                    }
                }

                // Expandable Sub-Milestones Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onToggleExpand)
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (milestones.isEmpty()) {
                            "No sub-milestones yet · tap to add"
                        } else {
                            "Sub-milestones: $completedMilestones / ${milestones.size} done"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse milestones" else "Expand milestones",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(visible = isExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        milestones.forEach { ms ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onToggleMilestone(ms.id, !ms.completed) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = ms.completed,
                                    onCheckedChange = { checked -> onToggleMilestone(ms.id, checked) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ms.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textDecoration = if (ms.completed) TextDecoration.LineThrough else TextDecoration.None,
                                        color = if (ms.completed) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (ms.notes.isNotBlank()) {
                                        Text(
                                            text = ms.notes,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        TextButton(
                            onClick = onAddMilestone,
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add sub-milestone")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyReflectionCard(
    dateLabel: String,
    reflectionNote: String,
    focusRating: Int,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .testTag("daily_reflection_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = "$dateLabel Reflection & Memory Log",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (focusRating > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "$focusRating/5",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
            Text(
                text = reflectionNote.ifBlank {
                    "Tap to record key takeaways, memory recall drills, or research notes for $dateLabel."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (reflectionNote.isBlank()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}
