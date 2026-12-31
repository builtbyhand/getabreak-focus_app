package com.getabreak.app.scrollintelligence.habits

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.getabreak.app.data.AppDatabase
import com.getabreak.app.data.DailyGoal
import com.getabreak.app.data.repository.ScrollIntelligenceRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class ScrollIntelligenceRolloverTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: ScrollIntelligenceRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = ScrollIntelligenceRepository(
            reelEventDao = db.reelEventDao(),
            scrollingSessionDao = db.scrollingSessionDao(),
            dailyGoalDao = db.dailyGoalDao()
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `process killed overnight backfills zero-reel days and preserves streak`() = runBlocking {
        val day1 = LocalDate.of(2026, 12, 27)
        val day2 = day1.plusDays(1)
        val day3 = day1.plusDays(2) // today

        // Day 1 was active (in-progress anchor or completed goal), then process died overnight on day 2 with 0 Reels
        repo.backfillMissingZeroDays(day1)
        // Simulate process restart on day 3 (no midnight rollover happened on day 2)
        repo.backfillMissingZeroDays(day3)

        val goals = repo.getAllGoals()
        val summary = HabitProgressCalculator.evaluate(
            today = day3,
            goals = goals,
            dailyTotals = emptyList(),
            fallbackDailyTarget = 100
        )

        assertTrue(goals.any { it.date == day1 && it.isCompleted })
        assertTrue(goals.any { it.date == day2 && it.isCompleted })
        assertEquals(2, summary.currentStreak)
    }

    @Test
    fun `target edited mid-day updates stale false isCompleted on rollover`() = runBlocking {
        val day = LocalDate.of(2026, 12, 29)
        repo.upsertGoal(
            DailyGoal(
                date = day,
                combinedTarget = 50,
                perAppTargetsJson = "{}",
                isCompleted = false,
                totalDetectedAtCompletion = 0
            )
        )

        // Day ended with 40 Reels <= 50 target
        repo.recordDailyRolloverGoal(day, totalDetected = 40)

        val updated = db.dailyGoalDao().getGoalForDate(day)!!
        assertTrue(updated.isCompleted)
    }

    @Test
    fun `days before first run are not backfilled`() = runBlocking {
        val today = LocalDate.of(2026, 12, 31)
        repo.backfillMissingZeroDays(today)

        val goals = repo.getAllGoals()
        assertEquals(1, goals.size)
        assertEquals(today, goals.first().date)
        assertFalse(goals.first().isCompleted)
        assertNull(db.dailyGoalDao().getGoalForDate(today.minusDays(1)))
    }
}
