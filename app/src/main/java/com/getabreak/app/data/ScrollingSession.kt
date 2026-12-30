package com.getabreak.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * A contiguous short-form video watching session for one exact application package.
 */
@Entity(
    tableName = "scrolling_sessions",
    indices = [
        Index(value = ["packageName", "localDate"]),
        Index(value = ["localDate"]),
        Index(value = ["startTimestampMs"])
    ]
)
data class ScrollingSession(
    @PrimaryKey
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    val packageName: String,
    val localDate: LocalDate,
    val startTimestampMs: Long,
    val endTimestampMs: Long,
    val videosDetected: Int,
    val confirmedVideos: Int,
    val estimatedVideos: Int,
    val durationMs: Long,
    val isFeedConfirmed: Boolean
)
