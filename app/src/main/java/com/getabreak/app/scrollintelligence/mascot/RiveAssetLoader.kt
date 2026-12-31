package com.getabreak.app.scrollintelligence.mascot

import android.content.Context
import app.rive.runtime.kotlin.core.Rive
import timber.log.Timber

/**
 * Resolves and validates the local `res/raw/penguin_mascot.riv` asset without crashing
 * if the file has not yet been authored/supplied or is invalid.
 */
object RiveAssetLoader {

    @Volatile
    private var riveInitialized = false

    fun ensureRiveInitialized(context: Context): Boolean {
        if (riveInitialized) return true
        return synchronized(this) {
            if (riveInitialized) return@synchronized true
            runCatching {
                Rive.init(context.applicationContext)
                riveInitialized = true
                true
            }.onFailure {
                Timber.e(it, "Failed to initialize Rive native runtime")
            }.getOrDefault(false)
        }
    }

    fun resolveRawResId(context: Context): Int {
        return runCatching {
            context.resources.getIdentifier(
                PenguinRiveContract.RAW_RESOURCE_NAME,
                "raw",
                context.packageName
            )
        }.getOrDefault(0)
    }

    fun isValidRiveHeader(header: ByteArray): Boolean =
        header.size >= 4 &&
            header[0] == 'R'.code.toByte() &&
            header[1] == 'I'.code.toByte() &&
            header[2] == 'V'.code.toByte() &&
            header[3] == 'E'.code.toByte()

    fun isAssetAvailable(context: Context): Boolean {
        val resId = resolveRawResId(context)
        if (resId == 0) return false
        return runCatching {
            context.resources.openRawResource(resId).use { stream ->
                val header = ByteArray(4)
                val read = stream.read(header)
                read == 4 && isValidRiveHeader(header)
            }
        }.onFailure {
            Timber.w(it, "Failed to inspect Rive asset %s", PenguinRiveContract.RAW_RESOURCE_NAME)
        }.getOrDefault(false)
    }
}
