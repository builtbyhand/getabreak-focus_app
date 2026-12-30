package com.getabreak.app.data

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context, AppDatabase::class.java, "getabreak-stats"
        ).addMigrations(
            AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4,
            AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7
        ).build()
    }

    @Provides
    fun provideDailyAppUsageDao(database: AppDatabase): DailyAppUsageDao {
        return database.dailyAppUsageDao()
    }

    @Provides
    fun provideDailyGrayscaleStatsDao(database: AppDatabase): DailyGrayscaleStatsDao {
        return database.dailyGrayscaleStatsDao()
    }

    @Provides
    fun provideDailyDeviceStatsDao(database: AppDatabase): DailyDeviceStatsDao {
        return database.dailyDeviceStatsDao()
    }

    @Provides
    fun provideSelfMeasuredAppUsageDao(database: AppDatabase): SelfMeasuredAppUsageDao {
        return database.selfMeasuredAppUsageDao()
    }

    @Provides
    fun provideDailyWebsiteUsageDao(database: AppDatabase): DailyWebsiteUsageDao {
        return database.dailyWebsiteUsageDao()
    }

    @Provides
    fun provideReelEventDao(database: AppDatabase): ReelEventDao {
        return database.reelEventDao()
    }

    @Provides
    fun provideScrollingSessionDao(database: AppDatabase): ScrollingSessionDao {
        return database.scrollingSessionDao()
    }

    @Provides
    fun provideDailyGoalDao(database: AppDatabase): DailyGoalDao {
        return database.dailyGoalDao()
    }

    @Provides
    fun provideSocialDao(database: AppDatabase): SocialDao {
        return database.socialDao()
    }

    @Provides
    @Singleton
    fun provideSocialSyncTransport(): com.getabreak.app.scrollintelligence.social.SocialSyncTransport {
        return com.getabreak.app.scrollintelligence.social.OfflineOnlySocialSyncTransport()
    }

    @Provides
    @Singleton
    fun provideScrollIntelligenceSink(
        repository: com.getabreak.app.data.repository.ScrollIntelligenceRepository
    ): com.getabreak.app.data.repository.ScrollIntelligenceSink {
        return repository
    }
}
