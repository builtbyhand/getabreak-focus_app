package com.getabreak.app.publik

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.getabreak.app.BugButton
import com.getabreak.app.ReportPage

@Composable
fun PublikGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var checkResult by remember { mutableStateOf<Publik.GateCheckResult?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var activeEmbedUrl by remember { mutableStateOf<String?>(null) }
    var showBugReport by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTrigger) {
        checkResult = null
        checkResult = Publik.checkGate(context)
    }

    when (val state = checkResult) {
        is Publik.GateCheckResult.SignedIn -> {
            content()
        }
        null -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        is Publik.GateCheckResult.NeedsSignIn,
        is Publik.GateCheckResult.Unreachable -> {
            val isUnreachable = state is Publik.GateCheckResult.Unreachable
            val bodyText = when (state) {
                is Publik.GateCheckResult.Unreachable -> state.message
                is Publik.GateCheckResult.NeedsSignIn ->
                    "This app uses your publik account. Tap Sign in with publik and sign in here. No browser opens."
                else -> ""
            }
            val noteText = (state as? Publik.GateCheckResult.NeedsSignIn)?.note

            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Sign in with publik",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = bodyText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!noteText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = noteText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = {
                            if (isUnreachable) {
                                refreshTrigger++
                            } else {
                                val embed = (state as Publik.GateCheckResult.NeedsSignIn).embedUrl
                                if (embed != null) {
                                    activeEmbedUrl = embed
                                } else {
                                    refreshTrigger++
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isUnreachable) "Retry" else "Sign in with publik")
                    }
                }

                BugButton(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(end = 16.dp, top = 8.dp),
                    onClick = { showBugReport = true }
                )

                if (showBugReport) {
                    ReportPage(onClose = { showBugReport = false })
                }

                activeEmbedUrl?.let { url ->
                    PublikSignInDialog(
                        url = url,
                        onClose = {
                            activeEmbedUrl = null
                            refreshTrigger++
                        }
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PublikSignInDialog(
    url: String,
    onClose: () -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onClose) {
                        Text("Close")
                    }
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        CookieManager.getInstance().removeAllCookies(null)
                        WebStorage.getInstance().deleteAllData()
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.setSupportMultipleWindows(false)
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val target = request?.url?.toString() ?: return true
                                    return !target.startsWith("https://")
                                }

                                override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                                    if (Publik.isEmbedDoneUrl(finishedUrl)) {
                                        onClose()
                                    }
                                }
                            }
                            loadUrl(url)
                        }
                    }
                )
            }
        }
    }
}
