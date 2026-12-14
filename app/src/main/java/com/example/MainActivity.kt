package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.signOutUser
import com.example.data.CadenceRepository
import com.example.model.FocusTrack
import com.example.model.Milestone
import com.example.ui.components.AddEditMilestoneDialog
import com.example.ui.components.AddEditTrackDialog
import com.example.ui.components.CustomMinutesDialog
import com.example.ui.components.DailyReflectionDialog
import com.example.ui.components.ScheduleSettingsDialog
import com.example.ui.screens.MilestonesScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.WeeklyScreen
import com.example.ui.theme.CadenceTheme
import com.example.ui.viewmodel.CadenceUiState
import com.example.ui.viewmodel.CadenceViewModel
import com.example.util.DateUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class CadenceTab(
    val routeId: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    TODAY("today", R.string.nav_today, Icons.Rounded.Today, Icons.Outlined.Today),
    WEEKLY("weekly", R.string.nav_weekly, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    MILESTONES("milestones", R.string.nav_roadmap, Icons.Rounded.Flag, Icons.Outlined.Flag)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CadenceTheme {
                CadenceAppRoot()
            }
        }
    }
}

@Composable
fun CadenceAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            CadenceAuthenticatedShell(
                currentUserId = uid,
                userDisplayName = user.displayName ?: user.email.orEmpty()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadenceAuthenticatedShell(
    currentUserId: String,
    userDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CadenceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CadenceViewModel(CadenceRepository(db), currentUserId)
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var currentTab by remember { mutableStateOf(CadenceTab.TODAY) }
    if (currentTab != CadenceTab.TODAY) {
        BackHandler { currentTab = CadenceTab.TODAY }
    }

    // Dialog states
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showAddTrackDialog by remember { mutableStateOf(false) }
    var editingTrack by remember { mutableStateOf<FocusTrack?>(null) }
    var addMilestoneTrackId by remember { mutableStateOf<String?>(null) }
    var showAddMilestoneDialog by remember { mutableStateOf(false) }
    var editingMilestone by remember { mutableStateOf<Milestone?>(null) }
    var customMinutesTrack by remember { mutableStateOf<FocusTrack?>(null) }
    var showReflectionDialog by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                if (userDisplayName.isNotBlank()) {
                                    Text(
                                        text = userDisplayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showScheduleDialog = true },
                            modifier = Modifier.testTag("top_schedule_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Configure day start and end schedule"
                            )
                        }
                        IconButton(
                            onClick = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign out"
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        CadenceTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_${tab.routeId}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(12.dp))
                        CadenceTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_${tab.routeId}")
                            )
                        }
                    }
                }

                when (val state = uiState) {
                    is CadenceUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Syncing your deep-work system...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is CadenceUiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    is CadenceUiState.Ready -> {
                        when (currentTab) {
                            CadenceTab.TODAY -> TodayScreen(
                                state = state,
                                onShiftDate = viewModel::shiftSelectedDate,
                                onSelectToday = { viewModel.selectDateKey(DateUtils.todayDateKey()) },
                                onOpenScheduleSettings = { showScheduleDialog = true },
                                onStartTimer = viewModel::startTimer,
                                onStopAndLogTimer = viewModel::stopAndLogTimer,
                                onCancelTimer = viewModel::cancelTimer,
                                onLogMinutes = { trackId, delta ->
                                    viewModel.logMinutes(state.selectedDateKey, trackId, delta)
                                },
                                onOpenCustomMinutes = { track -> customMinutesTrack = track },
                                onToggleMilestone = viewModel::toggleMilestone,
                                onOpenAddMilestone = { trackId ->
                                    addMilestoneTrackId = trackId
                                    showAddMilestoneDialog = true
                                },
                                onOpenAddTrack = { showAddTrackDialog = true },
                                onOpenReflection = { showReflectionDialog = true },
                                modifier = Modifier.fillMaxSize()
                            )

                            CadenceTab.WEEKLY -> WeeklyScreen(
                                state = state,
                                onShiftWeek = viewModel::shiftWeek,
                                onJumpCurrentWeek = viewModel::jumpToCurrentWeek,
                                onInspectDayInToday = { dateKey ->
                                    viewModel.selectDateKey(dateKey)
                                    currentTab = CadenceTab.TODAY
                                },
                                modifier = Modifier.fillMaxSize()
                            )

                            CadenceTab.MILESTONES -> MilestonesScreen(
                                state = state,
                                onAddTrack = { showAddTrackDialog = true },
                                onEditTrack = { track -> editingTrack = track },
                                onAddMilestone = { trackId ->
                                    addMilestoneTrackId = trackId
                                    showAddMilestoneDialog = true
                                },
                                onEditMilestone = { ms -> editingMilestone = ms },
                                onToggleMilestone = viewModel::toggleMilestone,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Dialogs bound to Ready state
                        if (showScheduleDialog) {
                            ScheduleSettingsDialog(
                                profile = state.profile,
                                onDismiss = { showScheduleDialog = false },
                                onSave = { startMin, endMin, dailyMin, weeklyDays ->
                                    viewModel.updateDaySchedule(startMin, endMin, dailyMin, weeklyDays)
                                    showScheduleDialog = false
                                }
                            )
                        }

                        if (showAddTrackDialog || editingTrack != null) {
                            val currentEdit = editingTrack
                            AddEditTrackDialog(
                                existingTrack = currentEdit,
                                onDismiss = {
                                    showAddTrackDialog = false
                                    editingTrack = null
                                },
                                onSave = { title, domain, minM, maxM, accent, flexible, archived ->
                                    if (currentEdit == null) {
                                        viewModel.addTrack(
                                            title = title,
                                            domain = domain,
                                            minMinutes = minM,
                                            maxMinutes = maxM,
                                            accentColor = accent,
                                            flexible = flexible,
                                            sortOrder = state.tracks.size
                                        )
                                    } else {
                                        viewModel.updateTrack(
                                            trackId = currentEdit.id,
                                            title = title,
                                            domain = domain,
                                            minMinutes = minM,
                                            maxMinutes = maxM,
                                            accentColor = accent,
                                            flexible = flexible,
                                            archived = archived
                                        )
                                    }
                                    showAddTrackDialog = false
                                    editingTrack = null
                                },
                                onDelete = if (currentEdit != null) {
                                    {
                                        viewModel.deleteTrack(currentEdit.id)
                                        editingTrack = null
                                    }
                                } else {
                                    null
                                }
                            )
                        }

                        if (showAddMilestoneDialog || editingMilestone != null) {
                            val currentMs = editingMilestone
                            AddEditMilestoneDialog(
                                tracks = state.tracks,
                                initialTrackId = addMilestoneTrackId,
                                existingMilestone = currentMs,
                                onDismiss = {
                                    showAddMilestoneDialog = false
                                    editingMilestone = null
                                    addMilestoneTrackId = null
                                },
                                onSave = { trackId, title, notes, domain, priority, targetDateKey ->
                                    if (currentMs == null) {
                                        viewModel.addMilestone(
                                            trackId = trackId,
                                            title = title,
                                            notes = notes,
                                            domain = domain,
                                            priority = priority,
                                            targetDateKey = targetDateKey
                                        )
                                    } else {
                                        viewModel.updateMilestone(
                                            milestoneId = currentMs.id,
                                            title = title,
                                            notes = notes,
                                            domain = domain,
                                            priority = priority,
                                            targetDateKey = targetDateKey,
                                            completed = currentMs.completed
                                        )
                                    }
                                    showAddMilestoneDialog = false
                                    editingMilestone = null
                                    addMilestoneTrackId = null
                                },
                                onDelete = if (currentMs != null) {
                                    {
                                        viewModel.deleteMilestone(currentMs.id)
                                        editingMilestone = null
                                    }
                                } else {
                                    null
                                }
                            )
                        }

                        customMinutesTrack?.let { track ->
                            val currentMins = (state.dailyLogsByDate[state.selectedDateKey]
                                ?.trackMinutes?.get(track.id) ?: 0L).toInt()
                            CustomMinutesDialog(
                                track = track,
                                currentMinutesToday = currentMins,
                                onDismiss = { customMinutesTrack = null },
                                onApplyDelta = { delta ->
                                    viewModel.logMinutes(state.selectedDateKey, track.id, delta)
                                    customMinutesTrack = null
                                }
                            )
                        }

                        if (showReflectionDialog) {
                            val log = state.dailyLogsByDate[state.selectedDateKey]
                            DailyReflectionDialog(
                                dateLabel = DateUtils.displayDateLabel(state.selectedDateKey),
                                initialNote = log?.reflectionNote.orEmpty(),
                                initialRating = (log?.focusRating ?: 0L).toInt(),
                                onDismiss = { showReflectionDialog = false },
                                onSave = { note, rating ->
                                    viewModel.saveReflection(state.selectedDateKey, note, rating)
                                    showReflectionDialog = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
