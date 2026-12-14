package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CadenceRepository
import com.example.model.DailyLog
import com.example.model.DomainCategory
import com.example.model.FocusTrack
import com.example.model.Milestone
import com.example.model.MilestonePriority
import com.example.model.UserScheduleProfile
import com.example.util.DateUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CadenceUiState {
    data object Loading : CadenceUiState
    data class Ready(
        val profile: UserScheduleProfile,
        val tracks: List<FocusTrack>,
        val milestones: List<Milestone>,
        val dailyLogsByDate: Map<String, DailyLog>,
        val selectedDateKey: String,
        val weekOffset: Int,
        val nowEpochMs: Long,
        val nowMinuteOfDay: Int
    ) : CadenceUiState
    data class Error(val message: String) : CadenceUiState
}

class CadenceViewModel(
    private val repository: CadenceRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedDateKey = MutableStateFlow(DateUtils.todayDateKey())
    private val _weekOffset = MutableStateFlow(0)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving = _isSaving.asStateFlow()

    private val tickerFlow: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000L)
        }
    }

    init {
        viewModelScope.launch {
            repository.ensureInitializedProfileAndDefaults(currentUserId)
                .onFailure { error ->
                    Log.w(TAG, "Initialization warning: ${error.message}")
                }
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreErrors(label: String): Flow<Result<T>> =
        map { Result.success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(Result.failure(rootError))
            }

    private val streamsFlow = combine(
        repository.observeProfile(currentUserId).unwrapFirestoreErrors("profile"),
        repository.observeTracks(currentUserId).unwrapFirestoreErrors("tracks"),
        repository.observeMilestones(currentUserId).unwrapFirestoreErrors("milestones"),
        repository.observeDailyLogs(currentUserId).unwrapFirestoreErrors("dailyLogs")
    ) { profileRes, tracksRes, milestonesRes, logsRes ->
        val firstError = listOf(profileRes, tracksRes, milestonesRes, logsRes)
            .firstNotNullOfOrNull { it.exceptionOrNull() }
        if (firstError != null) {
            Result.failure(firstError)
        } else {
            val profile = profileRes.getOrNull() ?: UserScheduleProfile(userId = currentUserId)
            val tracks = tracksRes.getOrNull().orEmpty()
            val milestones = milestonesRes.getOrNull().orEmpty()
            val logsMap = logsRes.getOrNull().orEmpty().associateBy { it.dateKey }
            Result.success(Quad(profile, tracks, milestones, logsMap))
        }
    }

    val uiState: StateFlow<CadenceUiState> = combine(
        streamsFlow,
        _selectedDateKey,
        _weekOffset,
        tickerFlow
    ) { dataRes, dateKey, weekOff, nowMs ->
        dataRes.fold(
            onSuccess = { (profile, tracks, milestones, logsMap) ->
                CadenceUiState.Ready(
                    profile = profile,
                    tracks = tracks,
                    milestones = milestones,
                    dailyLogsByDate = logsMap,
                    selectedDateKey = dateKey,
                    weekOffset = weekOff,
                    nowEpochMs = nowMs,
                    nowMinuteOfDay = DateUtils.currentMinuteOfDay()
                )
            },
            onFailure = { error ->
                CadenceUiState.Error(error.message ?: "Unable to sync your schedule data")
            }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CadenceUiState.Loading
    )

    fun selectDateKey(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun shiftSelectedDate(daysDelta: Int) {
        val current = _selectedDateKey.value
        val cal = DateUtils.parseDateKey(current) ?: return
        cal.add(java.util.Calendar.DAY_OF_YEAR, daysDelta)
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        _selectedDateKey.value = fmt.format(cal.time)
    }

    fun shiftWeek(delta: Int) {
        _weekOffset.value = (_weekOffset.value + delta).coerceAtMost(0)
    }

    fun jumpToCurrentWeek() {
        _weekOffset.value = 0
    }

    fun updateDaySchedule(
        dayStartMinute: Int,
        dayEndMinute: Int,
        dailyTargetMinutes: Int,
        weeklyTargetDays: Int
    ) {
        launchMutation("Day schedule updated") {
            repository.updateDaySchedule(
                userId = currentUserId,
                dayStartMinute = dayStartMinute,
                dayEndMinute = dayEndMinute,
                dailyTargetMinutes = dailyTargetMinutes,
                weeklyTargetDays = weeklyTargetDays
            )
        }
    }

    fun startTimer(trackId: String) {
        val today = DateUtils.todayDateKey()
        launchMutation("Focus timer started") {
            repository.startTrackTimer(currentUserId, trackId, today)
        }
    }

    fun stopAndLogTimer() {
        val today = DateUtils.todayDateKey()
        viewModelScope.launch {
            _isSaving.value = true
            repository.stopAndLogTrackTimer(currentUserId, today)
                .onSuccess { minutes ->
                    if (minutes > 0) {
                        _events.emit("Logged ${DateUtils.formatMinutesCompact(minutes)} from focus timer")
                    } else {
                        _events.emit("Timer stopped (under 15s, not logged)")
                    }
                }
                .onFailure { e ->
                    _events.emit(e.localizedMessage ?: "Failed to stop timer")
                }
            _isSaving.value = false
        }
    }

    fun cancelTimer() {
        launchMutation("Focus timer discarded") {
            repository.cancelTrackTimer(currentUserId)
        }
    }

    fun logMinutes(dateKey: String, trackId: String, deltaMinutes: Int) {
        val label = if (deltaMinutes >= 0) "+${deltaMinutes}m logged" else "${deltaMinutes}m adjusted"
        launchMutation(label) {
            repository.logTrackMinutes(currentUserId, dateKey, trackId, deltaMinutes)
        }
    }

    fun saveReflection(dateKey: String, note: String, rating: Int) {
        launchMutation("Daily reflection saved") {
            repository.saveDailyReflection(currentUserId, dateKey, note, rating)
        }
    }

    fun addTrack(
        title: String,
        domain: DomainCategory,
        minMinutes: Int,
        maxMinutes: Int,
        accentColor: String,
        flexible: Boolean,
        sortOrder: Int
    ) {
        launchMutation("Track \"$title\" added") {
            repository.addTrack(
                userId = currentUserId,
                title = title,
                domain = domain,
                minTargetMinutes = minMinutes,
                maxTargetMinutes = maxMinutes,
                accentColor = accentColor,
                flexible = flexible,
                sortOrder = sortOrder
            )
        }
    }

    fun updateTrack(
        trackId: String,
        title: String,
        domain: DomainCategory,
        minMinutes: Int,
        maxMinutes: Int,
        accentColor: String,
        flexible: Boolean,
        archived: Boolean
    ) {
        launchMutation("Track updated") {
            repository.updateTrack(
                userId = currentUserId,
                trackId = trackId,
                title = title,
                domain = domain,
                minTargetMinutes = minMinutes,
                maxTargetMinutes = maxMinutes,
                accentColor = accentColor,
                flexible = flexible,
                archived = archived
            )
        }
    }

    fun deleteTrack(trackId: String) {
        launchMutation("Track removed") {
            repository.deleteTrack(currentUserId, trackId)
        }
    }

    fun addMilestone(
        trackId: String,
        title: String,
        notes: String,
        domain: DomainCategory,
        priority: MilestonePriority,
        targetDateKey: String = ""
    ) {
        launchMutation("Milestone added") {
            repository.addMilestone(
                userId = currentUserId,
                trackId = trackId,
                title = title,
                notes = notes,
                domain = domain,
                priority = priority,
                targetDateKey = targetDateKey
            )
        }
    }

    fun toggleMilestone(milestoneId: String, completed: Boolean) {
        launchMutation(null) {
            repository.toggleMilestone(currentUserId, milestoneId, completed)
        }
    }

    fun updateMilestone(
        milestoneId: String,
        title: String,
        notes: String,
        domain: DomainCategory,
        priority: MilestonePriority,
        targetDateKey: String,
        completed: Boolean
    ) {
        launchMutation("Milestone updated") {
            repository.updateMilestone(
                userId = currentUserId,
                milestoneId = milestoneId,
                title = title,
                notes = notes,
                domain = domain,
                priority = priority,
                targetDateKey = targetDateKey,
                completed = completed
            )
        }
    }

    fun deleteMilestone(milestoneId: String) {
        launchMutation("Milestone deleted") {
            repository.deleteMilestone(currentUserId, milestoneId)
        }
    }

    private fun launchMutation(successMessage: String?, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isSaving.value = true
            block()
                .onSuccess {
                    if (!successMessage.isNullOrBlank()) {
                        _events.emit(successMessage)
                    }
                }
                .onFailure { e ->
                    _events.emit(e.localizedMessage ?: "Action failed")
                }
            _isSaving.value = false
        }
    }

    private data class Quad<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )

    private companion object {
        const val TAG = "CadenceVM"
    }
}
