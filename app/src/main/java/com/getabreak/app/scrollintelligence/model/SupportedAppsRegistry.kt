package com.getabreak.app.scrollintelligence.model

enum class CustomAppPreset(val label: String, val defaultFeedLabel: String) {
    YOUTUBE_SHORTS("YouTube / Morphe / ReVanced", "Shorts"),
    INSTAGRAM_REELS("Instagram / Clone", "Reels"),
    FACEBOOK_REELS("Facebook / Clone", "Reels"),
    SNAPCHAT_SPOTLIGHT("Snapchat", "Spotlight"),
    GENERIC_PAGER("Generic Short-Video Pager", "Shorts")
}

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
    val supportsConfirmedPagerId: Boolean = true,
    val preset: CustomAppPreset? = null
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

    const val MORPHE_YOUTUBE = "app.morphe.android.youtube"
    const val REVANCED_YOUTUBE = "app.revanced.android.youtube"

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
    fun syncCustomApps(apps: List<SupportedApp>) {
        customApps.clear()
        apps.forEach { app ->
            if (app.packageName !in defaultApps) {
                customApps[app.packageName] = app
            }
        }
    }

    fun isBuiltIn(packageName: String): Boolean = packageName in defaultApps

    @Synchronized
    fun customAppsList(): List<SupportedApp> = customApps.values.toList()

    fun createCustomApp(
        packageName: String,
        displayName: String? = null,
        preset: CustomAppPreset = inferPreset(packageName)
    ): SupportedApp {
        val cleanPkg = packageName.trim()
        val resolvedName = displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: when (cleanPkg) {
                MORPHE_YOUTUBE -> "YouTube (Morphe)"
                REVANCED_YOUTUBE -> "YouTube (ReVanced)"
                else -> cleanPkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
            }
        val pagerIds = when (preset) {
            CustomAppPreset.YOUTUBE_SHORTS -> setOf(
                "$cleanPkg:id/reel_recycler",
                "$cleanPkg:id/reel_player_page_container",
                "$cleanPkg:id/reel_watch_pager",
                "$cleanPkg:id/shorts_player_pager"
            )
            CustomAppPreset.INSTAGRAM_REELS -> setOf(
                "$cleanPkg:id/clips_viewer_view_pager",
                "$cleanPkg:id/clips_viewer_recycler_view"
            )
            CustomAppPreset.FACEBOOK_REELS -> setOf(
                "$cleanPkg:id/reels_viewer_pager",
                "$cleanPkg:id/fb_shorts_viewer_pager"
            )
            CustomAppPreset.SNAPCHAT_SPOTLIGHT -> setOf(
                "$cleanPkg:id/spotlight_container",
                "$cleanPkg:id/spotlight_view_pager"
            )
            CustomAppPreset.GENERIC_PAGER -> emptySet()
        }
        return SupportedApp(
            packageName = cleanPkg,
            displayName = resolvedName,
            shortFeedLabel = preset.defaultFeedLabel,
            knownPagerIds = pagerIds,
            supportsConfirmedPagerId = preset != CustomAppPreset.GENERIC_PAGER,
            preset = preset
        )
    }

    fun inferPreset(packageName: String): CustomAppPreset {
        val lower = packageName.lowercase()
        return when {
            "youtube" in lower || "morphe" in lower || "revanced" in lower -> CustomAppPreset.YOUTUBE_SHORTS
            "instagram" in lower || "insta" in lower -> CustomAppPreset.INSTAGRAM_REELS
            "facebook" in lower -> CustomAppPreset.FACEBOOK_REELS
            "snapchat" in lower -> CustomAppPreset.SNAPCHAT_SPOTLIGHT
            else -> CustomAppPreset.GENERIC_PAGER
        }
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
