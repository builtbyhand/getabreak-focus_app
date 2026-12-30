package com.getabreak.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * A single detected short-form video transition (Reel / Short / Spotlight).
 *
 * Stores only minimal metadata required for per-package and combined daily counting,
 * historical trends, and session attribution. Never stores screenshots, messages,
 * video content, or accessibility tree dumps.
 */
@Entity(
    tableName = "reel_events",
    indices = [
        Index(value = ["packageName", "localDate"]),
        Index(value = ["localDate"]),
        Index(value = ["timestampMs"]),
        Index(value = ["sessionId"])
    ]
)
data class ReelEvent(
    @PrimaryKey
    @ColumnInfo(name = "event_id")
    val eventId: String,
    val packageName: String,
    val timestampMs: Long,
    val localDate: LocalDate,
    val sessionId: String,
    val confidence: String,
    val sourceType: String
)
