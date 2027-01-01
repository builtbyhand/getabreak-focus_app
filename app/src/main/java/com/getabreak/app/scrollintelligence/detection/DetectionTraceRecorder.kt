package com.getabreak.app.scrollintelligence.detection

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DetectionTraceEntry(
    val timestampMs: Long,
    val packageName: String,
    val className: String,
    val sourceViewId: String?,
    val matchedSurfaceId: String?,
    val ancestorIds: List<String>,
    val fromIndex: Int,
    val toIndex: Int,
    val itemCount: Int,
    val scrollDeltaY: Int,
    val resultCategory: String,
    val reason: String,
    val feedVisibility: String
)

data class DetectionTraceState(
    val enabled: Boolean = false,
    val expiresAtMs: Long = 0L,
    val entries: List<DetectionTraceEntry> = emptyList()
)

data class TraceAppSummary(
    val packageName: String,
    val total: Int,
    val confirmed: Int,
    val estimated: Int,
    val duplicate: Int,
    val uncertain: Int
)

/**
 * In-memory-only debug trace for the last [MAX_ENTRIES] scroll events in supported apps.
 * Never persisted to disk, never records text or content descriptions, and auto-disables after
 * [AUTO_OFF_MS].
 */
object DetectionTraceRecorder {

    const val MAX_ENTRIES = 200
    const val AUTO_OFF_MS = 10 * 60 * 1000L

    @Volatile
    internal var nowMsProvider: () -> Long = { System.currentTimeMillis() }

    private val lock = Any()
    private val buffer = ArrayDeque<DetectionTraceEntry>(MAX_ENTRIES)
    private val _state = MutableStateFlow(DetectionTraceState())
    val state: StateFlow<DetectionTraceState> = _state.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        synchronized(lock) {
            val now = nowMsProvider()
            _state.value = if (enabled) {
                DetectionTraceState(
                    enabled = true,
                    expiresAtMs = now + AUTO_OFF_MS,
                    entries = buffer.toList()
                )
            } else {
                DetectionTraceState(
                    enabled = false,
                    expiresAtMs = 0L,
                    entries = buffer.toList()
                )
            }
        }
    }

    fun isEnabled(): Boolean {
        synchronized(lock) {
            val current = _state.value
            if (!current.enabled) return false
            if (nowMsProvider() >= current.expiresAtMs) {
                _state.value = current.copy(enabled = false, expiresAtMs = 0L)
                return false
            }
            return true
        }
    }

    fun record(entry: DetectionTraceEntry) {
        synchronized(lock) {
            if (!isEnabled()) return
            while (buffer.size >= MAX_ENTRIES) {
                buffer.removeFirst()
            }
            buffer.addLast(entry)
            _state.value = _state.value.copy(entries = buffer.toList())
        }
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            _state.value = _state.value.copy(entries = emptyList())
        }
    }

    fun summarizeByApp(entries: List<DetectionTraceEntry> = _state.value.entries): List<TraceAppSummary> {
        return entries.groupBy { it.packageName }.map { (pkg, list) ->
            TraceAppSummary(
                packageName = pkg,
                total = list.size,
                confirmed = list.count { it.resultCategory == "CONFIRMED" },
                estimated = list.count { it.resultCategory == "ESTIMATED" },
                duplicate = list.count { it.resultCategory == "DUPLICATE" },
                uncertain = list.count { it.resultCategory == "UNCERTAIN" }
            )
        }
    }

    fun formatReport(): String {
        val snapshot = synchronized(lock) { buffer.toList() }
        if (snapshot.isEmpty()) return "No detection trace events recorded."
        val fmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
        return buildString {
            appendLine("=== GetaBreak Detection Trace (${snapshot.size} events) ===")
            appendLine("--- Per-App Summary ---")
            summarizeByApp(snapshot).forEach { s ->
                appendLine("${s.packageName}: total=${s.total}, CONFIRMED=${s.confirmed}, ESTIMATED=${s.estimated}, DUPLICATE=${s.duplicate}, UNCERTAIN=${s.uncertain}")
            }
            appendLine("--- Events ---")
            snapshot.forEach { e ->
                appendLine(
                    "${fmt.format(Date(e.timestampMs))} | ${e.packageName} | cls=${e.className} | " +
                        "srcId=${e.sourceViewId} | surface=${e.matchedSurfaceId} | " +
                        "ancestors=${e.ancestorIds.joinToString(",")} | " +
                        "idx=${e.fromIndex}->${e.toIndex}/${e.itemCount} dy=${e.scrollDeltaY} | " +
                        "${e.resultCategory}(${e.reason}) | vis=${e.feedVisibility}"
                )
            }
        }
    }
}
