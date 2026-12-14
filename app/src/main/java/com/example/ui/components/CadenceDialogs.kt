package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.DomainCategory
import com.example.model.FocusTrack
import com.example.model.Milestone
import com.example.model.MilestonePriority
import com.example.model.UserScheduleProfile
import com.example.ui.theme.trackAccentColor
import com.example.util.DateUtils

private val ACCENT_KEYS = listOf("teal", "indigo", "amber", "violet", "emerald", "sky", "rose", "gold")

@Composable
fun ScheduleSettingsDialog(
    profile: UserScheduleProfile,
    onDismiss: () -> Unit,
    onSave: (dayStartMinute: Int, dayEndMinute: Int, dailyTargetMinutes: Int, weeklyTargetDays: Int) -> Unit
) {
    var startMin by remember(profile) { mutableIntStateOf(profile.dayStartMinute.toInt()) }
    var endMin by remember(profile) { mutableIntStateOf(profile.dayEndMinute.toInt()) }
    var targetMin by remember(profile) { mutableIntStateOf(profile.dailyTargetMinutes.toInt()) }
    var weeklyDays by remember(profile) { mutableIntStateOf(profile.weeklyTargetDays.toInt()) }

    val windowMetrics = DateUtils.computeDayWindowMetrics(startMin, endMin)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Day Schedule & Target",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Active window: ${DateUtils.formatMinutesCompact(windowMetrics.totalWindowMinutes)} (${DateUtils.formatMinuteOfDay(startMin)} → ${DateUtils.formatMinuteOfDay(endMin)})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                TimeStepperRow(
                    label = "Day Starts",
                    valueText = DateUtils.formatMinuteOfDay(startMin),
                    onDecrement = { startMin = (startMin - 30 + 1440) % 1440 },
                    onIncrement = { startMin = (startMin + 30) % 1440 },
                    testTagPrefix = "day_start"
                )

                TimeStepperRow(
                    label = "Day Ends",
                    valueText = DateUtils.formatMinuteOfDay(endMin),
                    onDecrement = { endMin = (endMin - 30 + 1440) % 1440 },
                    onIncrement = { endMin = (endMin + 30) % 1440 },
                    testTagPrefix = "day_end"
                )

                TimeStepperRow(
                    label = "Daily Non-Negotiable",
                    valueText = DateUtils.formatMinutesCompact(targetMin),
                    onDecrement = { targetMin = (targetMin - 30).coerceAtLeast(60) },
                    onIncrement = { targetMin = (targetMin + 30).coerceAtMost(1440) },
                    testTagPrefix = "daily_target"
                )

                TimeStepperRow(
                    label = "Weekly Target Days",
                    valueText = "$weeklyDays days / wk",
                    onDecrement = { weeklyDays = (weeklyDays - 1).coerceAtLeast(1) },
                    onIncrement = { weeklyDays = (weeklyDays + 1).coerceAtMost(7) },
                    testTagPrefix = "weekly_days"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(startMin, endMin, targetMin, weeklyDays) },
                modifier = Modifier.testTag("save_schedule_button")
            ) {
                Text("Save Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun TimeStepperRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    testTagPrefix: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onDecrement,
                modifier = Modifier.testTag("${testTagPrefix}_dec")
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label")
            }
            IconButton(
                onClick = onIncrement,
                modifier = Modifier.testTag("${testTagPrefix}_inc")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase $label")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditTrackDialog(
    existingTrack: FocusTrack? = null,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        domain: DomainCategory,
        minMinutes: Int,
        maxMinutes: Int,
        accentColor: String,
        flexible: Boolean,
        archived: Boolean
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var title by remember(existingTrack) { mutableStateOf(existingTrack?.title.orEmpty()) }
    var domain by remember(existingTrack) { mutableStateOf(existingTrack?.domainEnum ?: DomainCategory.CAREER) }
    var minMinutes by remember(existingTrack) { mutableIntStateOf(existingTrack?.minTargetMinutes?.toInt() ?: 60) }
    var maxMinutes by remember(existingTrack) { mutableIntStateOf(existingTrack?.maxTargetMinutes?.toInt() ?: 60) }
    var accentColor by remember(existingTrack) { mutableStateOf(existingTrack?.accentColor ?: "teal") }
    var flexible by remember(existingTrack) { mutableStateOf(existingTrack?.flexible ?: false) }
    var archived by remember(existingTrack) { mutableStateOf(existingTrack?.archived ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingTrack == null) "New Focus Track" else "Edit Focus Track",
                    style = MaterialTheme.typography.titleLarge
                )
                if (existingTrack != null && onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_track_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete track",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text("Track Name") },
                    placeholder = { Text("e.g., Thesis Research, DSA, Algorithms") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("track_title_input")
                )

                Text("Domain", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DomainCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = domain == cat,
                            onClick = { domain = cat },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                }

                TimeStepperRow(
                    label = "Minimum Daily Target",
                    valueText = DateUtils.formatMinutesCompact(minMinutes),
                    onDecrement = {
                        minMinutes = (minMinutes - 15).coerceAtLeast(0)
                    },
                    onIncrement = {
                        minMinutes = (minMinutes + 15).coerceAtMost(720)
                        if (maxMinutes < minMinutes) maxMinutes = minMinutes
                    },
                    testTagPrefix = "track_min"
                )

                TimeStepperRow(
                    label = "Maximum Daily Target",
                    valueText = DateUtils.formatMinutesCompact(maxMinutes),
                    onDecrement = {
                        maxMinutes = (maxMinutes - 15).coerceAtLeast(minMinutes)
                    },
                    onIncrement = {
                        maxMinutes = (maxMinutes + 15).coerceAtMost(720)
                    },
                    testTagPrefix = "track_max"
                )

                Text("Accent Color", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ACCENT_KEYS.forEach { key ->
                        val color = trackAccentColor(key)
                        val selected = accentColor == key
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else color.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                                .clickable { accentColor = key },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "$key selected",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Flexible / Rest-of-day block", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Ideal for memory drills or open-ended reading",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = flexible, onCheckedChange = { flexible = it })
                }

                if (existingTrack != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Archive from Today view", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Preserves history without showing in daily checklist",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = archived, onCheckedChange = { archived = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().isNotEmpty()) {
                        onSave(title, domain, minMinutes, maxMinutes.coerceAtLeast(minMinutes), accentColor, flexible, archived)
                    }
                },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_track_button")
            ) {
                Text(if (existingTrack == null) "Add Track" else "Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditMilestoneDialog(
    tracks: List<FocusTrack>,
    initialTrackId: String?,
    existingMilestone: Milestone? = null,
    onDismiss: () -> Unit,
    onSave: (
        trackId: String,
        title: String,
        notes: String,
        domain: DomainCategory,
        priority: MilestonePriority,
        targetDateKey: String
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val activeTracks = remember(tracks) { tracks.filter { !it.archived }.ifEmpty { tracks } }
    var selectedTrackId by remember(existingMilestone, initialTrackId, activeTracks) {
        mutableStateOf(
            existingMilestone?.trackId
                ?: initialTrackId
                ?: activeTracks.firstOrNull()?.id.orEmpty()
        )
    }
    var title by remember(existingMilestone) { mutableStateOf(existingMilestone?.title.orEmpty()) }
    var notes by remember(existingMilestone) { mutableStateOf(existingMilestone?.notes.orEmpty()) }
    var priority by remember(existingMilestone) { mutableStateOf(existingMilestone?.priorityEnum ?: MilestonePriority.MEDIUM) }
    var targetDateKey by remember(existingMilestone) { mutableStateOf(existingMilestone?.targetDateKey.orEmpty()) }

    val parentTrack = activeTracks.firstOrNull { it.id == selectedTrackId } ?: tracks.firstOrNull { it.id == selectedTrackId }
    val resolvedDomain = parentTrack?.domainEnum ?: (existingMilestone?.domainEnum ?: DomainCategory.CAREER)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingMilestone == null) "Add Sub-Milestone" else "Edit Sub-Milestone",
                    style = MaterialTheme.typography.titleLarge
                )
                if (existingMilestone != null && onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_milestone_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete milestone",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (existingMilestone == null && activeTracks.isNotEmpty()) {
                    Text("Parent Track", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeTracks.forEach { track ->
                            FilterChip(
                                selected = selectedTrackId == track.id,
                                onClick = { selectedTrackId = track.id },
                                label = { Text(track.title) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 140) title = it },
                    label = { Text("Sub-Milestone") },
                    placeholder = { Text("e.g., Complete Distributed Cache Lab") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("milestone_title_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 400) notes = it },
                    label = { Text("Details / Acceptance Criteria (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Priority", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MilestonePriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) }
                        )
                    }
                }

                Text("Target Date", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = targetDateKey.isEmpty(),
                        onClick = { targetDateKey = "" },
                        label = { Text("Open") }
                    )
                    FilterChip(
                        selected = targetDateKey == DateUtils.todayDateKey(),
                        onClick = { targetDateKey = DateUtils.todayDateKey() },
                        label = { Text("Today") }
                    )
                    val in3Days = DateUtils.dateKeyOffset(3)
                    FilterChip(
                        selected = targetDateKey == in3Days,
                        onClick = { targetDateKey = in3Days },
                        label = { Text("+3d") }
                    )
                    val in7Days = DateUtils.dateKeyOffset(7)
                    FilterChip(
                        selected = targetDateKey == in7Days,
                        onClick = { targetDateKey = in7Days },
                        label = { Text("+1 wk") }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().isNotEmpty() && selectedTrackId.isNotBlank()) {
                        onSave(selectedTrackId, title, notes, resolvedDomain, priority, targetDateKey)
                    }
                },
                enabled = title.trim().isNotEmpty() && selectedTrackId.isNotBlank(),
                modifier = Modifier.testTag("save_milestone_button")
            ) {
                Text(if (existingMilestone == null) "Add Milestone" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun CustomMinutesDialog(
    track: FocusTrack,
    currentMinutesToday: Int,
    onDismiss: () -> Unit,
    onApplyDelta: (deltaMinutes: Int) -> Unit
) {
    var delta by remember { mutableIntStateOf(45) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Adjust Time · ${track.title}", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Logged so far: ${DateUtils.formatMinutesCompact(currentMinutesToday)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TimeStepperRow(
                    label = if (delta >= 0) "Add Minutes" else "Subtract Minutes",
                    valueText = if (delta >= 0) "+${delta}m" else "${delta}m",
                    onDecrement = {
                        val minAllowed = -currentMinutesToday
                        delta = (delta - 15).coerceAtLeast(minAllowed)
                    },
                    onIncrement = {
                        delta = (delta + 15).coerceAtMost(480)
                    },
                    testTagPrefix = "custom_minutes"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(25, 45, 90, 120).forEach { preset ->
                        OutlinedButton(
                            onClick = { delta = preset },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+${preset}m", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApplyDelta(delta) },
                enabled = delta != 0,
                modifier = Modifier.testTag("confirm_custom_minutes_button")
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun DailyReflectionDialog(
    dateLabel: String,
    initialNote: String,
    initialRating: Int,
    onDismiss: () -> Unit,
    onSave: (note: String, rating: Int) -> Unit
) {
    var note by remember(initialNote) { mutableStateOf(initialNote) }
    var rating by remember(initialRating) { mutableIntStateOf(initialRating) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Daily Reflection · $dateLabel", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Focus & Memory Rating", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (star in 1..5) {
                        IconButton(onClick = { rating = star }) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = "Rate $star stars",
                                tint = if (star <= rating) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 500) note = it },
                    label = { Text("What did you solve, build, or recall today?") },
                    placeholder = { Text("Key DSA insights, Spring Boot API progress, memory recall notes...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reflection_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(note, rating) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("save_reflection_button")
            ) {
                Text("Save Reflection")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
