package com.getabreak.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface DailyGoalDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(goal: DailyGoal)

    @Query("SELECT * FROM daily_goals WHERE date = :date LIMIT 1")
    fun observeGoalForDate(date: LocalDate): Flow<DailyGoal?>

    @Query("SELECT * FROM daily_goals WHERE date = :date LIMIT 1")
    suspend fun getGoalForDate(date: LocalDate): DailyGoal?

    @Query("SELECT * FROM daily_goals ORDER BY date DESC LIMIT :limit")
    fun observeRecentGoals(limit: Int): Flow<List<DailyGoal>>

    @Query("SELECT * FROM daily_goals WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    suspend fun getGoalsInRange(startDate: LocalDate, endDate: LocalDate): List<DailyGoal>

    @Query("SELECT * FROM daily_goals ORDER BY date ASC")
    suspend fun getAllGoals(): List<DailyGoal>
}
