package com.getabreak.app.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DailyAppUsage::class,
        DailyGrayscaleStats::class,
        DailyDeviceStats::class,
        SelfMeasuredAppUsage::class,
        DailyWebsiteUsage::class,
        ReelEvent::class,
        ScrollingSession::class,
        DailyGoal::class
    ],
    version = 6,
    exportSchema = false
)
@TypeConverters(LocalDbTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dailyAppUsageDao(): DailyAppUsageDao
    abstract fun dailyGrayscaleStatsDao(): DailyGrayscaleStatsDao
    abstract fun dailyDeviceStatsDao(): DailyDeviceStatsDao
    abstract fun selfMeasuredAppUsageDao(): SelfMeasuredAppUsageDao
    abstract fun dailyWebsiteUsageDao(): DailyWebsiteUsageDao
    abstract fun reelEventDao(): ReelEventDao
    abstract fun scrollingSessionDao(): ScrollingSessionDao
    abstract fun dailyGoalDao(): DailyGoalDao

    companion object {
        /** v2 adds the [DailyDeviceStats] table (persisted unlock counts and hour histograms). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `daily_device_stats` (" +
                        "`date` TEXT NOT NULL, " +
                        "`unlockCount` INTEGER NOT NULL, " +
                        "`unlockHourBuckets` TEXT NOT NULL, " +
                        "`launchHourBuckets` TEXT NOT NULL, " +
                        "PRIMARY KEY(`date`))"
                )
            }
        }

        /** v3 adds the scroll-odometer column ([DailyAppUsage.scrollDistancePx]). */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `daily_app_usage` " +
                        "ADD COLUMN `scrollDistancePx` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /** v4 adds the [SelfMeasuredAppUsage] table (foreground time we measured ourselves). */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `self_measured_app_usage` (" +
                        "`row_id` TEXT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`packageName` TEXT NOT NULL, " +
                        "`foregroundTimeMs` INTEGER NOT NULL, " +
                        "`launchCount` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`row_id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_self_measured_app_usage_date` " +
                        "ON `self_measured_app_usage` (`date`)"
                )
            }
        }

        /** v5 adds the [DailyWebsiteUsage] table (time on websites, while it is counted). */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `daily_website_usage` (" +
                        "`row_id` TEXT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`site` TEXT NOT NULL, " +
                        "`timeMs` INTEGER NOT NULL, " +
                        "`visitCount` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`row_id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_daily_website_usage_date` " +
                        "ON `daily_website_usage` (`date`)"
                )
            }
        }

        /** v6 adds Scroll Intelligence tables: [ReelEvent], [ScrollingSession], and [DailyGoal]. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reel_events` (" +
                        "`event_id` TEXT NOT NULL, " +
                        "`packageName` TEXT NOT NULL, " +
                        "`timestampMs` INTEGER NOT NULL, " +
                        "`localDate` TEXT NOT NULL, " +
                        "`sessionId` TEXT NOT NULL, " +
                        "`confidence` TEXT NOT NULL, " +
                        "`sourceType` TEXT NOT NULL, " +
                        "PRIMARY KEY(`event_id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_reel_events_packageName_localDate` " +
                        "ON `reel_events` (`packageName`, `localDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_reel_events_localDate` " +
                        "ON `reel_events` (`localDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_reel_events_timestampMs` " +
                        "ON `reel_events` (`timestampMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_reel_events_sessionId` " +
                        "ON `reel_events` (`sessionId`)"
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `scrolling_sessions` (" +
                        "`session_id` TEXT NOT NULL, " +
                        "`packageName` TEXT NOT NULL, " +
                        "`localDate` TEXT NOT NULL, " +
                        "`startTimestampMs` INTEGER NOT NULL, " +
                        "`endTimestampMs` INTEGER NOT NULL, " +
                        "`videosDetected` INTEGER NOT NULL, " +
                        "`confirmedVideos` INTEGER NOT NULL, " +
                        "`estimatedVideos` INTEGER NOT NULL, " +
                        "`durationMs` INTEGER NOT NULL, " +
                        "`isFeedConfirmed` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`session_id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_scrolling_sessions_packageName_localDate` " +
                        "ON `scrolling_sessions` (`packageName`, `localDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_scrolling_sessions_localDate` " +
                        "ON `scrolling_sessions` (`localDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_scrolling_sessions_startTimestampMs` " +
                        "ON `scrolling_sessions` (`startTimestampMs`)"
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `daily_goals` (" +
                        "`date` TEXT NOT NULL, " +
                        "`combinedTarget` INTEGER NOT NULL, " +
                        "`perAppTargetsJson` TEXT NOT NULL, " +
                        "`isCompleted` INTEGER NOT NULL, " +
                        "`totalDetectedAtCompletion` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`date`))"
                )
            }
        }
    }
}
