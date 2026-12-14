package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class DomainCategory(val label: String, val shortLabel: String) {
    CAREER("Career & Engineering", "Career"),
    ACADEMIC("Academic", "Academic"),
    RESEARCH("Research & ML", "Research"),
    LIFE("Life & Memory", "Life");

    companion object {
        fun fromRaw(raw: String?): DomainCategory =
            entries.firstOrNull { it.name == raw } ?: CAREER
    }
}

enum class MilestonePriority(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low");

    companion object {
        fun fromRaw(raw: String?): MilestonePriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

@Keep
@IgnoreExtraProperties
data class UserScheduleProfile(
    val userId: String = "",
    val dayStartMinute: Long = 420L, // 07:00
    val dayEndMinute: Long = 1380L, // 23:00
    val dailyTargetMinutes: Long = 600L, // 10 hours non-negotiable
    val weeklyTargetDays: Long = 7L,
    val seededDefaults: Boolean = false,
    val activeTimerTrackId: String = "",
    val activeTimerStartEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FocusTrack(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val domain: String = DomainCategory.CAREER.name,
    val minTargetMinutes: Long = 60L,
    val maxTargetMinutes: Long = 60L,
    val accentColor: String = "teal",
    val sortOrder: Long = 0L,
    val flexible: Boolean = false,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val domainEnum: DomainCategory
        get() = DomainCategory.fromRaw(domain)

    val effectiveTargetMinutes: Int
        get() = ((minTargetMinutes + maxTargetMinutes) / 2L).toInt().coerceAtLeast(15)

    fun targetRangeLabel(): String {
        val minH = minTargetMinutes / 60.0
        val maxH = maxTargetMinutes / 60.0
        return when {
            flexible && minTargetMinutes == 0L -> "Rest of day"
            flexible -> "Bonus (${formatHours(minH)})"
            minTargetMinutes == maxTargetMinutes -> "${formatHours(minH)} / day"
            else -> "${formatHours(minH)}–${formatHours(maxH)} / day"
        }
    }

    private fun formatHours(hours: Double): String {
        val rounded = (hours * 10).toInt()
        return if (rounded % 10 == 0) "${rounded / 10}h" else String.format(java.util.Locale.US, "%.1fh", hours)
    }
}

@Keep
@IgnoreExtraProperties
data class Milestone(
    @DocumentId val id: String = "",
    val userId: String = "",
    val trackId: String = "",
    val title: String = "",
    val notes: String = "",
    val domain: String = DomainCategory.CAREER.name,
    val priority: String = MilestonePriority.MEDIUM.name,
    val completed: Boolean = false,
    val targetDateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val domainEnum: DomainCategory
        get() = DomainCategory.fromRaw(domain)

    val priorityEnum: MilestonePriority
        get() = MilestonePriority.fromRaw(priority)
}

@Keep
@IgnoreExtraProperties
data class DailyLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val totalMinutes: Long = 0L,
    val trackMinutes: Map<String, Long> = emptyMap(),
    val reflectionNote: String = "",
    val focusRating: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SeedTrackSpec(
    val id: String,
    val title: String,
    val domain: DomainCategory,
    val minMinutes: Long,
    val maxMinutes: Long,
    val accent: String,
    val sortOrder: Long,
    val flexible: Boolean = false,
    val starterMilestones: List<Pair<String, String>> = emptyList()
)

object DefaultRoutineSeeds {
    val tracks: List<SeedTrackSpec> = listOf(
        SeedTrackSpec(
            id = "track_dsa",
            title = "DSA Daily",
            domain = DomainCategory.CAREER,
            minMinutes = 180L,
            maxMinutes = 240L,
            accent = "teal",
            sortOrder = 0L,
            starterMilestones = listOf(
                "Graphs, Shortest Paths & Union-Find" to "Solve 20 medium/hard problems and review time complexity proofs.",
                "Dynamic Programming Patterns" to "Bitmask DP, Tree DP, and state compression drills."
            )
        ),
        SeedTrackSpec(
            id = "track_sysdesign",
            title = "System Design",
            domain = DomainCategory.CAREER,
            minMinutes = 60L,
            maxMinutes = 60L,
            accent = "indigo",
            sortOrder = 1L,
            starterMilestones = listOf(
                "Distributed Rate Limiter & Sharding" to "Design token bucket + consistent hashing architecture notes."
            )
        ),
        SeedTrackSpec(
            id = "track_springboot",
            title = "Java / Spring Boot",
            domain = DomainCategory.CAREER,
            minMinutes = 60L,
            maxMinutes = 120L,
            accent = "amber",
            sortOrder = 2L,
            starterMilestones = listOf(
                "Production REST Service & Concurrency" to "Implement transactional JPA layer, JWT auth, and integration tests."
            )
        ),
        SeedTrackSpec(
            id = "track_python_ml",
            title = "Python (Coding ML)",
            domain = DomainCategory.RESEARCH,
            minMinutes = 60L,
            maxMinutes = 60L,
            accent = "violet",
            sortOrder = 3L,
            starterMilestones = listOf(
                "Implement Paper & PyTorch Training Loop" to "Build clean tensor pipeline and benchmark evaluation metrics."
            )
        ),
        SeedTrackSpec(
            id = "track_opensource",
            title = "Open Source",
            domain = DomainCategory.CAREER,
            minMinutes = 120L,
            maxMinutes = 180L,
            accent = "emerald",
            sortOrder = 4L,
            starterMilestones = listOf(
                "Ship PR & Issue Triage" to "Read codebase architecture, write unit tests, and submit clean PR."
            )
        ),
        SeedTrackSpec(
            id = "track_development",
            title = "Development",
            domain = DomainCategory.CAREER,
            minMinutes = 120L,
            maxMinutes = 120L,
            accent = "sky",
            sortOrder = 5L,
            starterMilestones = listOf(
                "Core Product Feature Build" to "End-to-end implementation, profiling, and deployment check."
            )
        ),
        SeedTrackSpec(
            id = "track_memory",
            title = "Memory Mastery",
            domain = DomainCategory.LIFE,
            minMinutes = 30L,
            maxMinutes = 120L,
            accent = "rose",
            sortOrder = 6L,
            flexible = true,
            starterMilestones = listOf(
                "Active Recall & Spaced Repetition" to "Review Anki decks, mental palaces, and key concept summaries."
            )
        )
    )
}
