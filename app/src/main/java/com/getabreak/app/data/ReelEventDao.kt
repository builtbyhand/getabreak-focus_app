package com.getabreak.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class PackageReelCount(
    val packageName: String,
    val count: Int
)

data class DailyReelTotal(
    val localDate: LocalDate,
    val count: Int
)

@Dao
interface ReelEventDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: ReelEvent)

    @Query("SELECT COUNT(*) FROM reel_events WHERE localDate = :date")
    fun observeCountForDate(date: LocalDate): Flow<Int>

    @Query(
        "SELECT packageName, COUNT(*) AS count FROM reel_events " +
            "WHERE localDate = :date GROUP BY packageName"
    )
    fun observeCountsByPackageForDate(date: LocalDate): Flow<List<PackageReelCount>>

    @Query("SELECT COUNT(*) FROM reel_events WHERE packageName = :packageName AND localDate = :date")
    suspend fun getCountForPackageAndDate(packageName: String, date: LocalDate): Int

    @Query("SELECT COUNT(*) FROM reel_events WHERE localDate = :date")
    suspend fun getTotalCountForDate(date: LocalDate): Int

    @Query(
        "SELECT packageName, COUNT(*) AS count FROM reel_events " +
            "WHERE localDate = :date GROUP BY packageName"
    )
    suspend fun getCountsByPackageForDate(date: LocalDate): List<PackageReelCount>

    @Query(
        "SELECT packageName, COUNT(*) AS count FROM reel_events " +
            "WHERE localDate = :date AND confidence = 'CONFIRMED' GROUP BY packageName"
    )
    suspend fun getConfirmedCountsByPackageForDate(date: LocalDate): List<PackageReelCount>

    @Query(
        "SELECT packageName, COUNT(*) AS count FROM reel_events " +
            "WHERE localDate = :date AND confidence = 'CONFIRMED' GROUP BY packageName"
    )
    fun observeConfirmedCountsByPackageForDate(date: LocalDate): Flow<List<PackageReelCount>>

    @Query(
        "SELECT * FROM reel_events WHERE localDate BETWEEN :startDate AND :endDate " +
            "ORDER BY timestampMs DESC"
    )
    suspend fun getEventsInRange(startDate: LocalDate, endDate: LocalDate): List<ReelEvent>

    @Query(
        "SELECT localDate, COUNT(*) AS count FROM reel_events " +
            "WHERE localDate BETWEEN :startDate AND :endDate " +
            "GROUP BY localDate ORDER BY localDate ASC"
    )
    fun observeDailyTotalsInRange(
        startDate: LocalDate,
        endDate: LocalDate
    ): Flow<List<DailyReelTotal>>
}
