package com.getabreak.app.scrollintelligence.detection

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.ConcurrentHashMap

/**
 * Throttled, privacy-safe content-tree safety net for UNCERTAIN scroll events.
 *
 * Inspects only `viewIdResourceName` and `boundsInScreen` (never reads text or content
 * descriptions), capped at [MAX_DEPTH] depth, [MAX_NODES] visited nodes, and at most once
 * per [PROBE_COOLDOWN_MS] per package.
 */
object ContentTreeProbe {
    const val MAX_DEPTH = 12
    const val MAX_NODES = 150
    const val PROBE_COOLDOWN_MS = 1_500L
    const val MIN_SCREEN_COVERAGE = 0.60f

    private val genericHints = listOf("reel", "shorts", "clips", "spotlight")
    private val excludedHints = listOf("watch_list", "comment", "direct", "chat", "search", "composer", "results")
    private val lastProbeMsByPackage = ConcurrentHashMap<String, Long>()

    fun canProbe(packageName: String, nowMs: Long): Boolean {
        val last = lastProbeMsByPackage[packageName]
        if (last != null && nowMs - last < PROBE_COOLDOWN_MS) return false
        lastProbeMsByPackage[packageName] = nowMs
        return true
    }

    fun resetCooldowns() {
        lastProbeMsByPackage.clear()
    }

    fun probeRoot(
        root: AccessibilityNodeInfo?,
        screenWidthPx: Int,
        screenHeightPx: Int,
        knownIds: Set<String>
    ): String? {
        if (root == null || screenWidthPx <= 0 || screenHeightPx <= 0) {
            runCatching { root?.recycle() }
            return null
        }
        val screenArea = screenWidthPx.toFloat() * screenHeightPx.toFloat()
        val rect = Rect()
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.addLast(root to 0)
        var visited = 0
        var matchedId: String? = null

        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = queue.removeFirst()
            visited++

            val viewId = node.viewIdResourceName
            if (viewId != null && matchedId == null) {
                val lower = viewId.lowercase()
                val excluded = excludedHints.any { it in lower }
                val matchesHint = viewId in knownIds || genericHints.any { it in lower }
                if (!excluded && matchesHint) {
                    node.getBoundsInScreen(rect)
                    val w = rect.width().coerceAtLeast(0).toFloat()
                    val h = rect.height().coerceAtLeast(0).toFloat()
                    val coverage = (w * h) / screenArea
                    if (coverage >= MIN_SCREEN_COVERAGE) {
                        matchedId = viewId
                        node.recycle()
                        break
                    }
                }
            }

            if (depth < MAX_DEPTH && visited + queue.size < MAX_NODES) {
                val childCount = node.childCount
                for (i in 0 until childCount) {
                    if (visited + queue.size >= MAX_NODES) break
                    val child = runCatching { node.getChild(i) }.getOrNull()
                    if (child != null) {
                        queue.addLast(child to (depth + 1))
                    }
                }
            }
            node.recycle()
        }

        while (queue.isNotEmpty()) {
            queue.removeFirst().first.recycle()
        }
        return matchedId
    }
}
