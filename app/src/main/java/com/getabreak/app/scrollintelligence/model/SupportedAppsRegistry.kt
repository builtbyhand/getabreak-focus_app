package com.getabreak.app.scrollintelligence.model

/**
 * Metadata for an application supported by Scroll Intelligence.
 *
 * All tracking and counting is keyed strictly by [packageName] (never by brand name),
 * so e.g. `com.instagram.android` and `com.instagram.lite` always remain independent.
 */
data class SupportedApp(
    val packageName: String,
    val displayName: String,
    val shortFeedLabel: String,
    val knownPagerIds: Set<String> = emptySet(),
    val supportsConfirmedPagerId: Boolean = true
)

/**
 * Extensible registry of supported short-form video applications.
 */
object SupportedAppsRegistry {
    const val INSTAGRAM = "com.instagram.android"
    const val INSTAGRAM_LITE = "com.instagram.lite"
    const val YOUTUBE = "com.google.android.youtube"
    const val FACEBOOK = "com.facebook.katana"
    const val FACEBOOK_LITE = "com.facebook.lite"
    const val SNAPCHAT = "com.snapchat.android"

    private val defaultApps = linkedMapOf(
        INSTAGRAM to SupportedApp(
            packageName = INSTAGRAM,
            displayName = "Instagram",
            shortFeedLabel = "Reels",
            knownPagerIds = setOf(
                "$INSTAGRAM:id/clips_viewer_view_pager"
            ),
            supportsConfirmedPagerId = true
        ),
        INSTAGRAM_LITE to SupportedApp(
            packageName = INSTAGRAM_LITE,
            displayName = "Instagram Lite",
            shortFeedLabel = "Reels",
            knownPagerIds = setOf(
                "$INSTAGRAM_LITE:id/clips_viewer_view_pager",
                "$INSTAGRAM_LITE:id/reel_viewer_view_pager"
            ),
            supportsConfirmedPagerId = false
        ),
        YOUTUBE to SupportedApp(
            packageName = YOUTUBE,
            displayName = "YouTube",
            shortFeedLabel = "Shorts",
            knownPagerIds = setOf(
                "$YOUTUBE:id/reel_recycler"
            ),
            supportsConfirmedPagerId = true
        ),
        FACEBOOK to SupportedApp(
            packageName = FACEBOOK,
            displayName = "Facebook",
            shortFeedLabel = "Reels",
            knownPagerIds = setOf(
                "$FACEBOOK:id/reels_viewer_pager",
                "$FACEBOOK:id/fb_shorts_viewer_pager"
            ),
            supportsConfirmedPagerId = true
        ),
        FACEBOOK_LITE to SupportedApp(
            packageName = FACEBOOK_LITE,
            displayName = "Facebook Lite",
            shortFeedLabel = "Reels",
            knownPagerIds = setOf(
                "$FACEBOOK_LITE:id/reels_viewer_pager"
            ),
            supportsConfirmedPagerId = false
        ),
        SNAPCHAT to SupportedApp(
            packageName = SNAPCHAT,
            displayName = "Snapchat",
            shortFeedLabel = "Spotlight",
            knownPagerIds = setOf(
                "$SNAPCHAT:id/spotlight_container"
            ),
            supportsConfirmedPagerId = true
        )
    )

    private val customApps = linkedMapOf<String, SupportedApp>()

    @Synchronized
    fun register(app: SupportedApp) {
        customApps[app.packageName] = app
    }

    @Synchronized
    fun unregisterCustom(packageName: String) {
        customApps.remove(packageName)
    }

    @Synchronized
    fun findByPackage(packageName: String): SupportedApp? =
        customApps[packageName] ?: defaultApps[packageName]

    @Synchronized
    fun isSupported(packageName: String): Boolean =
        packageName in customApps || packageName in defaultApps

    @Synchronized
    fun all(): List<SupportedApp> =
        (defaultApps.values + customApps.values).distinctBy { it.packageName }

    @Synchronized
    fun allPackageNames(): Set<String> =
        defaultApps.keys + customApps.keys
}
