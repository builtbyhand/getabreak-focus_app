package com.getabreak.app.scrollintelligence.social

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.getabreak.app.data.DataStoreProperty
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists the user's local social identity and strictly opt-in sharing preferences.
 * Reuses the app's single DataStore instance.
 */
object SocialSettings {
    private const val PREFIX = "social"

    private var userIdProp: String by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_userId"), ""
    )
    private var usernameProp: String by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_username"), ""
    )
    private var friendCodeProp: String by DataStoreProperty(
        stringPreferencesKey("${PREFIX}_friendCode"), ""
    )

    private var shareDailyGoalProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_shareDailyGoal"), false
    )
    private var shareStreakProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_shareStreak"), false
    )
    private var shareWeeklyConsistencyProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_shareWeeklyConsistency"), false
    )
    private var shareAchievementsProp: Boolean by DataStoreProperty(
        booleanPreferencesKey("${PREFIX}_shareAchievements"), false
    )

    private val _identity = MutableStateFlow(ensureIdentity())
    val identity: StateFlow<SocialIdentity> = _identity.asStateFlow()

    private val _sharingPrefs = MutableStateFlow(sharingSnapshot())
    val sharingPrefs: StateFlow<SocialSharingPreferences> = _sharingPrefs.asStateFlow()

    @Synchronized
    fun ensureIdentity(): SocialIdentity {
        if (userIdProp.isBlank() || usernameProp.isBlank() || friendCodeProp.isBlank()) {
            val generated = SocialPrivacyFilter.generateDefaultIdentity()
            userIdProp = generated.userId
            usernameProp = generated.username
            friendCodeProp = generated.friendCode
        }
        return SocialIdentity(
            userId = userIdProp,
            username = usernameProp,
            friendCode = friendCodeProp
        )
    }

    fun updateUsername(raw: String): SocialActionResult {
        val normalized = SocialPrivacyFilter.normalizeUsername(raw)
        if (!SocialPrivacyFilter.isValidUsername(normalized)) {
            return SocialActionResult.Error("Username must be 3–20 lowercase letters, numbers, or underscores.")
        }
        ensureIdentity()
        usernameProp = normalized
        _identity.value = ensureIdentity()
        return SocialActionResult.Success
    }

    fun sharingSnapshot(): SocialSharingPreferences = SocialSharingPreferences(
        shareDailyGoalStatus = shareDailyGoalProp,
        shareCurrentStreak = shareStreakProp,
        shareWeeklyConsistency = shareWeeklyConsistencyProp,
        shareAchievements = shareAchievementsProp
    )

    fun setShareDailyGoal(enabled: Boolean) {
        shareDailyGoalProp = enabled
        _sharingPrefs.value = sharingSnapshot()
    }

    fun setShareCurrentStreak(enabled: Boolean) {
        shareStreakProp = enabled
        _sharingPrefs.value = sharingSnapshot()
    }

    fun setShareWeeklyConsistency(enabled: Boolean) {
        shareWeeklyConsistencyProp = enabled
        _sharingPrefs.value = sharingSnapshot()
    }

    fun setShareAchievements(enabled: Boolean) {
        shareAchievementsProp = enabled
        _sharingPrefs.value = sharingSnapshot()
    }

    fun revokeAllSharing() {
        shareDailyGoalProp = false
        shareStreakProp = false
        shareWeeklyConsistencyProp = false
        shareAchievementsProp = false
        _sharingPrefs.value = sharingSnapshot()
    }
}
