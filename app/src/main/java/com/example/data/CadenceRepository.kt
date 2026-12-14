package com.example.data

import android.content.Context
import com.example.R
import com.example.model.DailyLog
import com.example.model.DefaultRoutineSeeds
import com.example.model.DomainCategory
import com.example.model.FocusTrack
import com.example.model.Milestone
import com.example.model.MilestonePriority
import com.example.model.UserScheduleProfile
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CadenceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Authenticated user changed; refusing cross-user access." }
        return uid
    }

    private fun handleStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        return firestoreError ?: error
    }

    fun observeProfile(userId: String): Flow<UserScheduleProfile?> = flow {
        val uid = requireUserId(userId)
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserScheduleProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    throw handleStreamError(error, OperationType.GET, docRef.path, uid)
                }
        )
    }

    fun observeTracks(userId: String): Flow<List<FocusTrack>> = flow {
        val uid = requireUserId(userId)
        val colRef = db.collection("users").document(uid).collection("tracks")
        emitAll(
            colRef.orderBy("sortOrder")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FocusTrack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    throw handleStreamError(error, OperationType.LIST, colRef.path, uid)
                }
        )
    }

    fun observeMilestones(userId: String): Flow<List<Milestone>> = flow {
        val uid = requireUserId(userId)
        val colRef = db.collection("users").document(uid).collection("milestones")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Milestone::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    throw handleStreamError(error, OperationType.LIST, colRef.path, uid)
                }
        )
    }

    fun observeDailyLogs(userId: String): Flow<List<DailyLog>> = flow {
        val uid = requireUserId(userId)
        val colRef = db.collection("users").document(uid).collection("dailyLogs")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DailyLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    throw handleStreamError(error, OperationType.LIST, colRef.path, uid)
                }
        )
    }

    suspend fun ensureInitializedProfileAndDefaults(userId: String): Result<Unit> {
        val profilePath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userRef = db.collection("users").document(uid)
            val snapshot = userRef.get().await()

            val alreadySeeded: Boolean
            if (!snapshot.exists()) {
                val initialProfile = mapOf(
                    "userId" to uid,
                    "dayStartMinute" to 420L,
                    "dayEndMinute" to 1380L,
                    "dailyTargetMinutes" to 600L,
                    "weeklyTargetDays" to 7L,
                    "seededDefaults" to false,
                    "activeTimerTrackId" to "",
                    "activeTimerStartEpochMs" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(initialProfile).await()
                alreadySeeded = false
            } else {
                alreadySeeded = snapshot.getBoolean("seededDefaults") ?: false
            }

            if (!alreadySeeded) {
                val existingTracks = userRef.collection("tracks").limit(1).get().await()
                if (existingTracks.isEmpty) {
                    // Step 1: Create parent tracks first so milestone create rules' exists() check succeeds
                    val trackBatch = db.batch()
                    for (spec in DefaultRoutineSeeds.tracks) {
                        val trackRef = userRef.collection("tracks").document(spec.id)
                        val trackPayload = mapOf(
                            "userId" to uid,
                            "title" to spec.title,
                            "domain" to spec.domain.name,
                            "minTargetMinutes" to spec.minMinutes,
                            "maxTargetMinutes" to spec.maxMinutes,
                            "accentColor" to spec.accent,
                            "sortOrder" to spec.sortOrder,
                            "flexible" to spec.flexible,
                            "archived" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        trackBatch.set(trackRef, trackPayload)
                    }
                    trackBatch.commit().await()

                    // Step 2: Create starter sub-milestones and mark seededDefaults = true
                    val milestoneBatch = db.batch()
                    var msIndex = 0
                    for (spec in DefaultRoutineSeeds.tracks) {
                        for ((msTitle, msNotes) in spec.starterMilestones) {
                            msIndex++
                            val msRef = userRef.collection("milestones").document("seed_ms_$msIndex")
                            val msPayload = mapOf(
                                "userId" to uid,
                                "trackId" to spec.id,
                                "title" to msTitle,
                                "notes" to msNotes,
                                "domain" to spec.domain.name,
                                "priority" to MilestonePriority.HIGH.name,
                                "completed" to false,
                                "targetDateKey" to "",
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            milestoneBatch.set(msRef, msPayload)
                        }
                    }
                    milestoneBatch.update(
                        userRef,
                        mapOf(
                            "seededDefaults" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    milestoneBatch.commit().await()
                } else {
                    userRef.update(
                        mapOf(
                            "seededDefaults" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    suspend fun updateDaySchedule(
        userId: String,
        dayStartMinute: Int,
        dayEndMinute: Int,
        dailyTargetMinutes: Int,
        weeklyTargetDays: Int
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeStart = dayStartMinute.coerceIn(0, 1439).toLong()
            val safeEnd = dayEndMinute.coerceIn(0, 1439).toLong()
            val safeTarget = dailyTargetMinutes.coerceIn(30, 1440).toLong()
            val safeDays = weeklyTargetDays.coerceIn(1, 7).toLong()

            db.collection("users").document(uid).update(
                mapOf(
                    "dayStartMinute" to safeStart,
                    "dayEndMinute" to safeEnd,
                    "dailyTargetMinutes" to safeTarget,
                    "weeklyTargetDays" to safeDays,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startTrackTimer(
        userId: String,
        trackId: String,
        currentDateKey: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            require(trackId.isNotBlank() && trackId.length <= 128) { "Invalid trackId" }
            val userRef = db.collection("users").document(uid)
            val profileSnap = userRef.get().await()
            val existingTrackId = profileSnap.getString("activeTimerTrackId") ?: ""
            val existingStart = profileSnap.getLong("activeTimerStartEpochMs") ?: 0L

            if (existingTrackId.isNotBlank() && existingStart > 0L && existingTrackId != trackId) {
                val elapsedMin = ((System.currentTimeMillis() - existingStart) / 60_000L).toInt()
                if (elapsedMin >= 1) {
                    logTrackMinutes(uid, currentDateKey, existingTrackId, elapsedMin).getOrThrow()
                }
            }

            userRef.update(
                mapOf(
                    "activeTimerTrackId" to trackId,
                    "activeTimerStartEpochMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun stopAndLogTrackTimer(userId: String, currentDateKey: String): Result<Int> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userRef = db.collection("users").document(uid)
            val profileSnap = userRef.get().await()
            val activeTrackId = profileSnap.getString("activeTimerTrackId") ?: ""
            val startEpoch = profileSnap.getLong("activeTimerStartEpochMs") ?: 0L

            val loggedMinutes = if (activeTrackId.isNotBlank() && startEpoch > 0L) {
                val elapsedMs = (System.currentTimeMillis() - startEpoch).coerceAtLeast(0L)
                val rawMin = (elapsedMs / 60_000L).toInt()
                // If the user ran the timer for at least 15 seconds, credit minimum 1 minute so quick tests/sessions feel responsive
                val creditedMin = when {
                    rawMin >= 1 -> rawMin
                    elapsedMs >= 15_000L -> 1
                    else -> 0
                }
                if (creditedMin > 0) {
                    logTrackMinutes(uid, currentDateKey, activeTrackId, creditedMin).getOrThrow()
                }
                creditedMin
            } else {
                0
            }

            userRef.update(
                mapOf(
                    "activeTimerTrackId" to "",
                    "activeTimerStartEpochMs" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(loggedMinutes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelTrackTimer(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "activeTimerTrackId" to "",
                    "activeTimerStartEpochMs" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logTrackMinutes(
        userId: String,
        dateKey: String,
        trackId: String,
        deltaMinutes: Int
    ): Result<Unit> {
        val path = "users/$userId/dailyLogs/$dateKey"
        return try {
            val uid = requireUserId(userId)
            require(dateKey.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) { "Invalid dateKey" }
            require(trackId.isNotBlank() && trackId.length <= 128) { "Invalid trackId" }

            val docRef = db.collection("users").document(uid).collection("dailyLogs").document(dateKey)
            db.runTransaction { txn ->
                val snap = txn.get(docRef)
                if (!snap.exists()) {
                    val safeInitial = deltaMinutes.coerceIn(0, 1440).toLong()
                    val trackMap = if (safeInitial > 0L) mapOf(trackId to safeInitial) else emptyMap()
                    val payload = mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "totalMinutes" to safeInitial,
                        "trackMinutes" to trackMap,
                        "reflectionNote" to "",
                        "focusRating" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    txn.set(docRef, payload)
                } else {
                    val rawMap = snap.get("trackMinutes") as? Map<*, *> ?: emptyMap<Any, Any>()
                    val updatedMap = mutableMapOf<String, Long>()
                    for ((k, v) in rawMap) {
                        val key = k as? String ?: continue
                        val value = (v as? Number)?.toLong() ?: 0L
                        if (value > 0L) updatedMap[key] = value
                    }
                    val currentForTrack = updatedMap[trackId] ?: 0L
                    val nextForTrack = (currentForTrack + deltaMinutes.toLong()).coerceIn(0L, 1440L)
                    if (nextForTrack > 0L) {
                        updatedMap[trackId] = nextForTrack
                    } else {
                        updatedMap.remove(trackId)
                    }
                    val total = updatedMap.values.sum().coerceIn(0L, 1440L)
                    txn.update(
                        docRef,
                        mapOf(
                            "totalMinutes" to total,
                            "trackMinutes" to updatedMap,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDailyReflection(
        userId: String,
        dateKey: String,
        reflectionNote: String,
        focusRating: Int
    ): Result<Unit> {
        val path = "users/$userId/dailyLogs/$dateKey"
        return try {
            val uid = requireUserId(userId)
            require(dateKey.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) { "Invalid dateKey" }
            val safeNote = reflectionNote.trim().take(500)
            val safeRating = focusRating.coerceIn(0, 5).toLong()

            val docRef = db.collection("users").document(uid).collection("dailyLogs").document(dateKey)
            db.runTransaction { txn ->
                val snap = txn.get(docRef)
                if (!snap.exists()) {
                    txn.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "dateKey" to dateKey,
                            "totalMinutes" to 0L,
                            "trackMinutes" to emptyMap<String, Long>(),
                            "reflectionNote" to safeNote,
                            "focusRating" to safeRating,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    txn.update(
                        docRef,
                        mapOf(
                            "reflectionNote" to safeNote,
                            "focusRating" to safeRating,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addTrack(
        userId: String,
        title: String,
        domain: DomainCategory,
        minTargetMinutes: Int,
        maxTargetMinutes: Int,
        accentColor: String,
        flexible: Boolean,
        sortOrder: Int
    ): Result<Unit> {
        var docPath = "users/$userId/tracks"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Track title cannot be empty" }
            val safeMin = minTargetMinutes.coerceIn(0, 720).toLong()
            val safeMax = maxTargetMinutes.coerceIn(safeMin.toInt(), 720).toLong()
            val safeSort = sortOrder.coerceIn(0, 1000).toLong()

            val docRef = db.collection("users").document(uid).collection("tracks").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "domain" to domain.name,
                    "minTargetMinutes" to safeMin,
                    "maxTargetMinutes" to safeMax,
                    "accentColor" to accentColor,
                    "sortOrder" to safeSort,
                    "flexible" to flexible,
                    "archived" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTrack(
        userId: String,
        trackId: String,
        title: String,
        domain: DomainCategory,
        minTargetMinutes: Int,
        maxTargetMinutes: Int,
        accentColor: String,
        flexible: Boolean,
        archived: Boolean
    ): Result<Unit> {
        val path = "users/$userId/tracks/$trackId"
        return try {
            val uid = requireUserId(userId)
            require(trackId.isNotBlank()) { "Track ID cannot be blank" }
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Track title cannot be empty" }
            val safeMin = minTargetMinutes.coerceIn(0, 720).toLong()
            val safeMax = maxTargetMinutes.coerceIn(safeMin.toInt(), 720).toLong()

            db.collection("users").document(uid).collection("tracks").document(trackId)
                .update(
                    mapOf(
                        "title" to cleanTitle,
                        "domain" to domain.name,
                        "minTargetMinutes" to safeMin,
                        "maxTargetMinutes" to safeMax,
                        "accentColor" to accentColor,
                        "flexible" to flexible,
                        "archived" to archived,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrack(userId: String, trackId: String): Result<Unit> {
        val path = "users/$userId/tracks/$trackId"
        return try {
            val uid = requireUserId(userId)
            require(trackId.isNotBlank()) { "Track ID cannot be blank" }
            val userRef = db.collection("users").document(uid)

            val linkedMilestones = userRef.collection("milestones")
                .whereEqualTo("trackId", trackId)
                .get()
                .await()

            val batch = db.batch()
            for (doc in linkedMilestones.documents) {
                batch.delete(doc.reference)
            }
            batch.delete(userRef.collection("tracks").document(trackId))
            batch.commit().await()

            val profileSnap = userRef.get().await()
            if (profileSnap.getString("activeTimerTrackId") == trackId) {
                userRef.update(
                    mapOf(
                        "activeTimerTrackId" to "",
                        "activeTimerStartEpochMs" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addMilestone(
        userId: String,
        trackId: String,
        title: String,
        notes: String,
        domain: DomainCategory,
        priority: MilestonePriority,
        targetDateKey: String = ""
    ): Result<Unit> {
        var docPath = "users/$userId/milestones"
        return try {
            val uid = requireUserId(userId)
            require(trackId.isNotBlank()) { "Parent track ID required" }
            val cleanTitle = title.trim().take(140)
            require(cleanTitle.isNotEmpty()) { "Milestone title cannot be empty" }
            val cleanNotes = notes.trim().take(400)
            val safeDateKey = if (targetDateKey.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) targetDateKey else ""

            val docRef = db.collection("users").document(uid).collection("milestones").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "trackId" to trackId,
                    "title" to cleanTitle,
                    "notes" to cleanNotes,
                    "domain" to domain.name,
                    "priority" to priority.name,
                    "completed" to false,
                    "targetDateKey" to safeDateKey,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleMilestone(userId: String, milestoneId: String, completed: Boolean): Result<Unit> {
        val path = "users/$userId/milestones/$milestoneId"
        return try {
            val uid = requireUserId(userId)
            require(milestoneId.isNotBlank()) { "Milestone ID required" }
            db.collection("users").document(uid).collection("milestones").document(milestoneId)
                .update(
                    mapOf(
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMilestone(
        userId: String,
        milestoneId: String,
        title: String,
        notes: String,
        domain: DomainCategory,
        priority: MilestonePriority,
        targetDateKey: String,
        completed: Boolean
    ): Result<Unit> {
        val path = "users/$userId/milestones/$milestoneId"
        return try {
            val uid = requireUserId(userId)
            require(milestoneId.isNotBlank()) { "Milestone ID required" }
            val cleanTitle = title.trim().take(140)
            require(cleanTitle.isNotEmpty()) { "Milestone title cannot be empty" }
            val cleanNotes = notes.trim().take(400)
            val safeDateKey = if (targetDateKey.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$"))) targetDateKey else ""

            db.collection("users").document(uid).collection("milestones").document(milestoneId)
                .update(
                    mapOf(
                        "title" to cleanTitle,
                        "notes" to cleanNotes,
                        "domain" to domain.name,
                        "priority" to priority.name,
                        "targetDateKey" to safeDateKey,
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMilestone(userId: String, milestoneId: String): Result<Unit> {
        val path = "users/$userId/milestones/$milestoneId"
        return try {
            val uid = requireUserId(userId)
            require(milestoneId.isNotBlank()) { "Milestone ID required" }
            db.collection("users").document(uid).collection("milestones").document(milestoneId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
