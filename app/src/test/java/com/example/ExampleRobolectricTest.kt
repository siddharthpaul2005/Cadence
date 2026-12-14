package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.model.DailyLog
import com.example.model.DomainCategory
import com.example.model.FocusTrack
import com.example.model.Milestone
import com.example.model.UserScheduleProfile
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.CadenceTheme
import com.example.ui.viewmodel.CadenceUiState
import com.example.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app name and firestore database id resolve cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Cadence", context.getString(R.string.app_name))
        val dbId = context.getString(R.string.firestore_database_id)
        assertEquals(true, dbId.isNotBlank())
    }

    @Test
    fun `today screen renders tracks and daily target`() {
        val today = DateUtils.todayDateKey()
        val state = CadenceUiState.Ready(
            profile = UserScheduleProfile(
                userId = "test_uid",
                dayStartMinute = 420L,
                dayEndMinute = 1380L,
                dailyTargetMinutes = 600L,
                weeklyTargetDays = 7L,
                seededDefaults = true
            ),
            tracks = listOf(
                FocusTrack(
                    id = "track_dsa",
                    userId = "test_uid",
                    title = "DSA Daily",
                    domain = DomainCategory.CAREER.name,
                    minTargetMinutes = 180L,
                    maxTargetMinutes = 240L,
                    accentColor = "teal",
                    sortOrder = 0L
                )
            ),
            milestones = listOf(
                Milestone(
                    id = "ms_1",
                    userId = "test_uid",
                    trackId = "track_dsa",
                    title = "Graphs & DP",
                    domain = DomainCategory.CAREER.name
                )
            ),
            dailyLogsByDate = mapOf(
                today to DailyLog(
                    id = today,
                    userId = "test_uid",
                    dateKey = today,
                    totalMinutes = 120L,
                    trackMinutes = mapOf("track_dsa" to 120L)
                )
            ),
            selectedDateKey = today,
            weekOffset = 0,
            nowEpochMs = System.currentTimeMillis(),
            nowMinuteOfDay = 720
        )

        composeTestRule.setContent {
            CadenceTheme {
                TodayScreen(
                    state = state,
                    onShiftDate = {},
                    onSelectToday = {},
                    onOpenScheduleSettings = {},
                    onStartTimer = {},
                    onStopAndLogTimer = {},
                    onCancelTimer = {},
                    onLogMinutes = { _, _ -> },
                    onOpenCustomMinutes = {},
                    onToggleMilestone = { _, _ -> },
                    onOpenAddMilestone = {},
                    onOpenAddTrack = {},
                    onOpenReflection = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("DSA Daily").assertIsDisplayed()
        composeTestRule.onNodeWithTag("track_card_track_dsa").assertIsDisplayed()
    }
}
