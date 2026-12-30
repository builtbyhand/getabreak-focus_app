package com.getabreak.app

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.getabreak.app.data.AppDatabase
import com.getabreak.app.data.DailyGoal
import com.getabreak.app.data.ReelEvent
import com.getabreak.app.data.ScrollingSession
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class AppDatabaseMigrationTest {

    @Test
    fun `migration 5 to 6 creates Scroll Intelligence tables and passes Room schema validation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test-migration-5-6.db"
        context.deleteDatabase(dbName)

        // Create a v5 database with the pre-existing v5 tables
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `daily_app_usage` (" +
                                "`row_id` TEXT NOT NULL, `date` TEXT NOT NULL, `packageName` TEXT NOT NULL, " +
                                "`totalTimeMs` INTEGER NOT NULL, `sessionCount` INTEGER NOT NULL, " +
                                "`launchCount` INTEGER NOT NULL, `scrollCount` INTEGER NOT NULL, " +
                                "`breakCount` INTEGER NOT NULL, `blockCount` INTEGER NOT NULL, " +
                                "`scrollDistancePx` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`row_id`))"
                        )
                        db.execSQL(
                            "CREATE INDEX IF NOT EXISTS `index_daily_app_usage_date` " +
                                "ON `daily_app_usage` (`date`)"
                        )
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `daily_grayscale_stats` (" +
                                "`date` TEXT NOT NULL, `grayscale_time_ms` INTEGER NOT NULL, PRIMARY KEY(`date`))"
                        )
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `daily_device_stats` (" +
                                "`date` TEXT NOT NULL, `unlockCount` INTEGER NOT NULL, " +
                                "`unlockHourBuckets` TEXT NOT NULL, `launchHourBuckets` TEXT NOT NULL, PRIMARY KEY(`date`))"
                        )
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `self_measured_app_usage` (" +
                                "`row_id` TEXT NOT NULL, `date` TEXT NOT NULL, `packageName` TEXT NOT NULL, " +
                                "`foregroundTimeMs` INTEGER NOT NULL, `launchCount` INTEGER NOT NULL, PRIMARY KEY(`row_id`))"
                        )
                        db.execSQL(
                            "CREATE INDEX IF NOT EXISTS `index_self_measured_app_usage_date` " +
                                "ON `self_measured_app_usage` (`date`)"
                        )
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `daily_website_usage` (" +
                                "`row_id` TEXT NOT NULL, `date` TEXT NOT NULL, `site` TEXT NOT NULL, " +
                                "`timeMs` INTEGER NOT NULL, `visitCount` INTEGER NOT NULL, PRIMARY KEY(`row_id`))"
                        )
                        db.execSQL(
                            "CREATE INDEX IF NOT EXISTS `index_daily_website_usage_date` " +
                                "ON `daily_website_usage` (`date`)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        helper.writableDatabase.close()

        // Open with Room at v7 using MIGRATION_5_6 + MIGRATION_6_7 (Room validates schema on open)
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7)
            .allowMainThreadQueries()
            .build()

        try {
            val today = LocalDate.of(2026, 12, 30)
            runBlocking {
                roomDb.reelEventDao().insert(
                    ReelEvent(
                        eventId = "evt-1",
                        packageName = "com.instagram.android",
                        timestampMs = 1_700_000_000_000L,
                        localDate = today,
                        sessionId = "sess-1",
                        confidence = "CONFIRMED",
                        sourceType = "VIEW_ID_INDEX"
                    )
                )
                roomDb.scrollingSessionDao().upsert(
                    ScrollingSession(
                        sessionId = "sess-1",
                        packageName = "com.instagram.android",
                        localDate = today,
                        startTimestampMs = 1_700_000_000_000L,
                        endTimestampMs = 1_700_000_060_000L,
                        videosDetected = 1,
                        confirmedVideos = 1,
                        estimatedVideos = 0,
                        durationMs = 60_000L,
                        isFeedConfirmed = true
                    )
                )
                roomDb.dailyGoalDao().upsert(
                    DailyGoal(
                        date = today,
                        combinedTarget = 100,
                        perAppTargetsJson = """{"com.instagram.android":50}""",
                        isCompleted = false,
                        totalDetectedAtCompletion = 0
                    )
                )

                roomDb.socialDao().upsertConnection(
                    com.getabreak.app.data.FriendConnection(
                        userId = "u1",
                        username = "peer_one",
                        friendCode = "PIP-1234-ABCD",
                        status = "ACCEPTED",
                        requesterUserId = "me",
                        recipientUserId = "u1"
                    )
                )

                assertEquals(1, roomDb.reelEventDao().getTotalCountForDate(today))
                assertNotNull(roomDb.scrollingSessionDao().getById("sess-1"))
                assertEquals(100, roomDb.dailyGoalDao().getGoalForDate(today)?.combinedTarget)
                assertEquals("peer_one", roomDb.socialDao().getByUserId("u1")?.username)
            }
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }
}
