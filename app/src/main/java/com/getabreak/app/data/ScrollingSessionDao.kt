package com.getabreak.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface ScrollingSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: ScrollingSession)

    @Query("SELECT * FROM scrolling_sessions WHERE localDate = :date ORDER BY startTimestampMs DESC")
    fun observeSessionsForDate(date: LocalDate): Flow<List<ScrollingSession>>

    @Query("SELECT * FROM scrolling_sessions WHERE localDate = :date ORDER BY startTimestampMs DESC")
    suspend fun getSessionsForDate(date: LocalDate): List<ScrollingSession>

    @Query(
        "SELECT * FROM scrolling_sessions WHERE localDate BETWEEN :startDate AND :endDate " +
            "ORDER BY startTimestampMs DESC"
    )
    suspend fun getSessionsInRange(startDate: LocalDate, endDate: LocalDate): List<ScrollingSession>

    @Query("SELECT * FROM scrolling_sessions WHERE session_id = :sessionId LIMIT 1")
    suspend fun getById(sessionId: String): ScrollingSession?
}
