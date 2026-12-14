package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DomainCategory
import com.example.model.FocusTrack
import com.example.model.Milestone
import com.example.model.MilestonePriority
import com.example.ui.theme.trackAccentColor
import com.example.ui.viewmodel.CadenceUiState

@Composable
fun MilestonesScreen(
    state: CadenceUiState.Ready,
    onAddTrack: () -> Unit,
    onEditTrack: (FocusTrack) -> Unit,
    onAddMilestone: (trackId: String?) -> Unit,
    onEditMilestone: (Milestone) -> Unit,
    onToggleMilestone: (milestoneId: String, completed: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var domainFilter by remember { mutableStateOf<DomainCategory?>(null) }
    var showCompleted by remember { mutableStateOf(true) }
    var showArchivedTracks by remember { mutableStateOf(false) }

    val visibleTracks = remember(state.tracks, domainFilter, showArchivedTracks) {
        state.tracks
            .filter { showArchivedTracks || !it.archived }
            .filter { domainFilter == null || it.domainEnum == domainFilter }
    }

    val milestonesByTrack = remember(state.milestones, showCompleted) {
        state.milestones
            .filter { showCompleted || !it.completed }
            .groupBy { it.trackId }
    }

    val totalOpen = state.milestones.count { !it.completed }
    val totalDone = state.milestones.count { it.completed }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header & Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Evolving Roadmap",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "$totalOpen open · $totalDone completed across ${state.tracks.count { !it.archived }} tracks",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onAddTrack,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("roadmap_add_track_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Track")
                        }
                        Button(
                            onClick = { onAddMilestone(visibleTracks.firstOrNull()?.id) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("roadmap_add_milestone_button")
                        ) {
                            Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Milestone")
                        }
                    }
                }
            }

            // Domain & Visibility Filters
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
                        label = { Text("All Domains") }
                    )
                    DomainCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = domainFilter == cat,
                            onClick = { domainFilter = if (domainFilter == cat) null else cat },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                    FilterChip(
                        selected = showCompleted,
                        onClick = { showCompleted = !showCompleted },
                        label = { Text(if (showCompleted) "Showing Done" else "Open Only") }
                    )
                    if (state.tracks.any { it.archived }) {
                        FilterChip(
                            selected = showArchivedTracks,
                            onClick = { showArchivedTracks = !showArchivedTracks },
                            label = { Text("Archived") }
                        )
                    }
                }
            }

            if (visibleTracks.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Build out this domain",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Add an Academic course, Research paper, Career skill, or Life habit track and break it into sub-milestones.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(onClick = onAddTrack) {
                                Text("Create Track")
                            }
                        }
                    }
                }
            } else {
                items(visibleTracks, key = { it.id }) { track ->
                    val trackMilestones = milestonesByTrack[track.id].orEmpty()
                    val accent = trackAccentColor(track.accentColor)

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
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Column {
                                        Text(
                                            text = if (track.archived) "${track.title} (Archived)" else track.title,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "${track.domainEnum.label} · ${track.targetRangeLabel()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = { onAddMilestone(track.id) },
                                        modifier = Modifier.testTag("add_ms_for_${track.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Add sub-milestone to ${track.title}",
                                            tint = accent
                                        )
                                    }
                                    IconButton(
                                        onClick = { onEditTrack(track) },
                                        modifier = Modifier.testTag("edit_track_${track.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit ${track.title}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (trackMilestones.isEmpty()) {
                                TextButton(
                                    onClick = { onAddMilestone(track.id) },
                                    modifier = Modifier.align(Alignment.Start)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add first sub-milestone")
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    trackMilestones.forEach { ms ->
                                        MilestoneRowItem(
                                            milestone = ms,
                                            onToggle = { onToggleMilestone(ms.id, !ms.completed) },
                                            onEdit = { onEditMilestone(ms) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MilestoneRowItem(
    milestone: Milestone,
    onToggle: () -> Unit,
    onEdit: () -> Unit
) {
    val priorityColor = when (milestone.priorityEnum) {
        MilestonePriority.HIGH -> MaterialTheme.colorScheme.error
        MilestonePriority.MEDIUM -> MaterialTheme.colorScheme.secondary
        MilestonePriority.LOW -> MaterialTheme.colorScheme.primary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .clickable(onClick = onEdit)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = milestone.completed,
            onCheckedChange = { onToggle() }
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = milestone.title,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (milestone.completed) TextDecoration.LineThrough else TextDecoration.None,
                color = if (milestone.completed) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            if (milestone.notes.isNotBlank()) {
                Text(
                    text = milestone.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = priorityColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = milestone.priorityEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = priorityColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (milestone.targetDateKey.isNotBlank()) {
                    Text(
                        text = "Due ${milestone.targetDateKey}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        IconButton(onClick = onEdit) {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Edit milestone",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
