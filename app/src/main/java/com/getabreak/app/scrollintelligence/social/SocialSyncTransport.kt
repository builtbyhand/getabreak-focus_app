package com.getabreak.app.scrollintelligence.social

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pluggable transport seam for optional remote social synchronization.
 *
 * GetABreak ships offline-first without requiring INTERNET permission or backend credentials;
 * [OfflineOnlySocialSyncTransport] is used by default and handles offline state gracefully.
 */
interface SocialSyncTransport {
    val isRemoteConfigured: Boolean
    suspend fun syncSnapshot(snapshot: SharedWellbeingSnapshot): SocialSyncStatus
    suspend fun fetchUpdates(currentUserId: String): Result<List<SharedWellbeingSnapshot>>
}

@Singleton
class OfflineOnlySocialSyncTransport @Inject constructor() : SocialSyncTransport {
    override val isRemoteConfigured: Boolean = false

    override suspend fun syncSnapshot(snapshot: SharedWellbeingSnapshot): SocialSyncStatus =
        SocialSyncStatus.OFFLINE_LOCAL_ONLY

    override suspend fun fetchUpdates(currentUserId: String): Result<List<SharedWellbeingSnapshot>> =
        Result.success(emptyList())
}
