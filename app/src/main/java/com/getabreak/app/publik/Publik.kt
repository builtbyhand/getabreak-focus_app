package com.getabreak.app.publik

import android.content.Context
import android.os.Build
import com.getabreak.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

object Publik {
    const val APP_SLUG = "getabreak-focus"
    val APP_VERSION: String get() = BuildConfig.VERSION_NAME
    const val USES_AI = false

    private const val ORIGIN = "https://publikhq.com"
    private const val INSTALLS_PATH = "/api/v1/installs"
    private const val WALLET_PATH = "/api/v1/wallet"
    private const val TELEMETRY_PATH = "/api/v1/telemetry"
    private const val EVENT_APP_OPENED = "app_opened"
    private const val EVENT_ACTIVE_SESSION = "active_session"
    private const val TELEMETRY_INTERVAL_MS = 1_800_000L

    private const val PREFS_NAME = "publik_install_prefs"
    private const val KEY_INSTALL_KEY = "install_key"
    private const val KEY_INSTALL_ID = "install_id"
    private const val KEY_CLAIM_URL = "claim_url"
    private const val KEY_EMBED_URL = "embed_url"
    private const val KEY_CLAIMED = "claimed"
    private const val KEY_TELEMETRY_ID = "telemetry_install_id"
    private const val KEY_COUNT_USE = "count_use"

    const val UNREACHABLE_MESSAGE = "publik is not reachable. Check your connection."

    data class StoredInstall(
        val key: String,
        val installId: String,
        val claimUrl: String?,
        val embedUrl: String?,
        val claimed: Boolean
    )

    data class Wallet(
        val claimState: String,
        val claimUrl: String?,
        val embedUrl: String?,
        val handle: String?
    )

    sealed class GateCheckResult {
        data class SignedIn(val key: String, val offline: Boolean) : GateCheckResult()
        data class NeedsSignIn(val embedUrl: String?, val note: String? = null) : GateCheckResult()
        data class Unreachable(val message: String = UNREACHABLE_MESSAGE) : GateCheckResult()
    }

    private val telemetryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var telemetryJob: Job? = null
    @Volatile
    private var telemetryStarted = false
    @Volatile
    private var isForeground = true

    fun currentInstallKey(context: Context): String? = load(context)?.key

    fun load(context: Context): StoredInstall? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = prefs.getString(KEY_INSTALL_KEY, null)?.takeIf { it.startsWith("pk_") } ?: return null
        val installId = prefs.getString(KEY_INSTALL_ID, null) ?: return null
        return StoredInstall(
            key = key,
            installId = installId,
            claimUrl = prefs.getString(KEY_CLAIM_URL, null),
            embedUrl = prefs.getString(KEY_EMBED_URL, null),
            claimed = prefs.getBoolean(KEY_CLAIMED, false)
        )
    }

    private fun save(context: Context, stored: StoredInstall) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_INSTALL_KEY, stored.key)
            .putString(KEY_INSTALL_ID, stored.installId)
            .putString(KEY_CLAIM_URL, stored.claimUrl)
            .putString(KEY_EMBED_URL, stored.embedUrl)
            .putBoolean(KEY_CLAIMED, stored.claimed)
            .apply()
    }

    private fun clearInstall(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove(KEY_INSTALL_KEY)
            .remove(KEY_CLAIM_URL)
            .remove(KEY_EMBED_URL)
            .remove(KEY_CLAIMED)
            .apply()
    }

    private fun readAppToken(context: Context): String? = runCatching {
        context.applicationContext.assets.open("publik-app-token.txt").bufferedReader().use {
            it.readText().trim()
        }
    }.getOrNull()?.takeIf { it.startsWith("pat_") }

    fun isSafePublikLink(url: String?): Boolean =
        url != null && url.startsWith("$ORIGIN/") && !url.any { it.isWhitespace() || it == '\\' }

    fun isEmbedClaimUrl(url: String?): Boolean =
        url != null && url.startsWith("$ORIGIN/embed/claim/") && !url.any { it.isWhitespace() || it == '\\' }

    fun isEmbedDoneUrl(url: String?): Boolean =
        url != null && url.startsWith("$ORIGIN/embed/done")

    fun embedUrlFor(embed: String?, claim: String?): String? {
        val candidate = embed ?: claim?.replace("/claim/", "/embed/claim/")
        return if (isEmbedClaimUrl(candidate)) candidate else null
    }

    suspend fun checkGate(context: Context): GateCheckResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        var stored = load(appContext)
        if (stored == null) {
            val prov = provision(appContext)
            if (prov.stored == null) {
                return@withContext GateCheckResult.Unreachable(prov.errorMessage ?: UNREACHABLE_MESSAGE)
            }
            stored = prov.stored
        }

        val walletRes = readWallet(stored.key)
        if (walletRes.unreachable) {
            if (stored.claimed) {
                startTelemetry(appContext)
                return@withContext GateCheckResult.SignedIn(stored.key, offline = true)
            }
            return@withContext GateCheckResult.Unreachable(UNREACHABLE_MESSAGE)
        }

        if (walletRes.status == 401 || walletRes.status == 403) {
            clearInstall(appContext)
            val prov = provision(appContext)
            val reStored = prov.stored
                ?: return@withContext GateCheckResult.Unreachable(prov.errorMessage ?: UNREACHABLE_MESSAGE)
            val retryWallet = readWallet(reStored.key)
            if (retryWallet.unreachable || retryWallet.wallet == null) {
                return@withContext GateCheckResult.Unreachable(
                    retryWallet.errorMessage ?: walletRes.errorMessage ?: UNREACHABLE_MESSAGE
                )
            }
            stored = reStored
            val w = retryWallet.wallet
            return@withContext evaluateWallet(appContext, stored, w)
        }

        val wallet = walletRes.wallet
            ?: return@withContext GateCheckResult.Unreachable(walletRes.errorMessage ?: UNREACHABLE_MESSAGE)
        evaluateWallet(appContext, stored, wallet)
    }

    private fun evaluateWallet(
        appContext: Context,
        stored: StoredInstall,
        wallet: Wallet
    ): GateCheckResult {
        val isClaimed = wallet.claimState == "claimed"
        val updated = stored.copy(
            claimUrl = wallet.claimUrl ?: stored.claimUrl,
            embedUrl = wallet.embedUrl ?: stored.embedUrl,
            claimed = isClaimed
        )
        if (updated != stored) save(appContext, updated)

        if (!isClaimed) {
            val embed = embedUrlFor(updated.embedUrl, updated.claimUrl)
            val note = if (embed == null) {
                "publik did not send a sign-in link for this phone. Tap Sign in with publik to try again."
            } else null
            return GateCheckResult.NeedsSignIn(embedUrl = embed, note = note)
        }

        startTelemetry(appContext)
        return GateCheckResult.SignedIn(updated.key, offline = false)
    }

    private data class ProvisionResult(val stored: StoredInstall?, val errorMessage: String? = null)

    private fun provision(context: Context): ProvisionResult {
        val token = readAppToken(context)
            ?: return ProvisionResult(null, "This build has no publik app token. Ask the developer for a new build.")
        val prior = load(context)
        var installId = prior?.installId ?: UUID.randomUUID().toString().lowercase()
        repeat(2) {
            val payload = JSONObject().apply {
                put("app_token", token)
                put("app_slug", APP_SLUG)
                put("app_version", APP_VERSION)
                put("os", "android")
                put("os_version", Build.VERSION.RELEASE.orEmpty().take(32))
                put("device_name", Build.MODEL.orEmpty().ifBlank { "Android phone" }.take(64))
                put("install_id", installId)
                put("disclosure_version", 1)
                put("dialects", JSONArray(listOf("chat_completions")))
            }
            val resp = postJson("$ORIGIN$INSTALLS_PATH", payload.toString(), bearer = null)
                ?: return ProvisionResult(null, UNREACHABLE_MESSAGE)
            val json = runCatching { JSONObject(resp.body) }.getOrNull()
            val key = json?.optString("key").orEmpty()
            if (resp.status == 201 && key.startsWith("pk_")) {
                val claimUrl = json?.optString("claim_url")?.takeIf { isSafePublikLink(it) }
                val embedUrl = json?.optString("embed_url")?.takeIf { isEmbedClaimUrl(it) }
                val claimed = json?.optString("claim_state") == "claimed"
                val stored = StoredInstall(
                    key = key,
                    installId = json?.optString("install_id")?.takeIf { it.isNotBlank() } ?: installId,
                    claimUrl = claimUrl,
                    embedUrl = embedUrl,
                    claimed = claimed
                )
                save(context, stored)
                return ProvisionResult(stored)
            }
            val errType = json?.optJSONObject("error")?.optString("type").orEmpty()
            val errMsg = json?.optJSONObject("error")?.optString("message").orEmpty().ifBlank { null }
            if (resp.status == 200 || errType == "install_revoked") {
                installId = UUID.randomUUID().toString().lowercase()
                return@repeat
            }
            if (resp.status == 401) {
                return ProvisionResult(null, "This app token is not valid. Ask the developer for a new build.")
            }
            if (resp.status == 429) {
                return ProvisionResult(null, "Too many phones on this network signed in to publik in the last hour. Try again later.")
            }
            if (resp.status == 408 || resp.status >= 500) {
                return ProvisionResult(null, UNREACHABLE_MESSAGE)
            }
            return ProvisionResult(null, errMsg ?: "publik could not set up this phone (${resp.status}).")
        }
        return ProvisionResult(null, UNREACHABLE_MESSAGE)
    }

    private data class WalletResponse(
        val status: Int,
        val wallet: Wallet? = null,
        val errorMessage: String? = null,
        val unreachable: Boolean = false
    )

    private fun readWallet(key: String): WalletResponse {
        val resp = getJson("$ORIGIN$WALLET_PATH", bearer = key) ?: return WalletResponse(0, unreachable = true)
        val json = runCatching { JSONObject(resp.body) }.getOrNull()
            ?: return WalletResponse(resp.status, unreachable = true)
        if (resp.status == 408 || resp.status == 429 || resp.status >= 500) {
            return WalletResponse(resp.status, unreachable = true)
        }
        if (resp.status !in 200..299) {
            val errObj = json.optJSONObject("error")
                ?: return WalletResponse(resp.status, unreachable = true)
            val errMsg = errObj.optString("message").takeIf { it.isNotBlank() }
            if (errObj.optString("type").isBlank() && errMsg == null) {
                return WalletResponse(resp.status, unreachable = true)
            }
            return WalletResponse(resp.status, errorMessage = errMsg)
        }
        val claimState = json.optString("claim_state").takeIf { it.isNotBlank() }
            ?: return WalletResponse(resp.status, unreachable = true)
        val claimUrl = json.optString("claim_url").takeIf { isSafePublikLink(it) }
        val embedUrl = json.optString("embed_url").takeIf { isEmbedClaimUrl(it) }
        val handle = json.optJSONObject("account")?.optString("handle")?.takeIf { it.isNotBlank() }
        return WalletResponse(
            status = resp.status,
            wallet = Wallet(claimState = claimState, claimUrl = claimUrl, embedUrl = embedUrl, handle = handle)
        )
    }

    fun onForegroundChanged(context: Context, foreground: Boolean) {
        isForeground = foreground
        if (foreground && telemetryStarted && telemetryJob == null) {
            armTelemetry(context.applicationContext)
        } else if (!foreground) {
            telemetryJob?.cancel()
            telemetryJob = null
        }
    }

    fun startTelemetry(context: Context) {
        val appContext = context.applicationContext
        if (telemetryStarted) return
        telemetryStarted = true
        armTelemetry(appContext)
        telemetryScope.launch { sendTelemetryEvent(appContext, EVENT_APP_OPENED) }
    }

    private fun armTelemetry(appContext: Context) {
        telemetryJob?.cancel()
        telemetryJob = telemetryScope.launch {
            while (isActive) {
                delay(TELEMETRY_INTERVAL_MS)
                if (isForeground && telemetryStarted) {
                    sendTelemetryEvent(appContext, EVENT_ACTIVE_SESSION)
                }
            }
        }
    }

    private fun telemetryInstallId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_TELEMETRY_ID, null)
        if (!saved.isNullOrBlank()) return saved
        val fresh = UUID.randomUUID().toString().lowercase()
        prefs.edit().putString(KEY_TELEMETRY_ID, fresh).apply()
        return fresh
    }

    private fun isTelemetryEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_COUNT_USE, true)
    }

    private fun sendTelemetryEvent(context: Context, event: String) {
        if (!isTelemetryEnabled(context)) return
        val key = load(context)?.key
        val payload = JSONObject().apply {
            put("v", 1)
            put("app", APP_SLUG)
            put("install_id", telemetryInstallId(context))
            put("event", event)
            put("app_version", APP_VERSION.removePrefix("v").removePrefix("V"))
            put("os", "android")
        }
        postJson("$ORIGIN$TELEMETRY_PATH", payload.toString(), bearer = key, timeoutMs = 5_000)
    }

    private data class HttpResp(val status: Int, val body: String)

    private fun getJson(urlStr: String, bearer: String?, timeoutMs: Int = 15_000): HttpResp? =
        runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                if (!bearer.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $bearer")
            }
            readHttpResponse(conn)
        }.getOrNull()

    private fun postJson(
        urlStr: String,
        body: String,
        bearer: String?,
        timeoutMs: Int = 15_000
    ): HttpResp? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("Content-Type", "application/json")
            if (!bearer.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $bearer")
            outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        readHttpResponse(conn)
    }.getOrNull()

    private fun readHttpResponse(conn: HttpURLConnection): HttpResp = try {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } } ?: ""
        HttpResp(code, text)
    } finally {
        conn.disconnect()
    }
}
