// "Report a Bug" for an app with Jetpack Compose and Material 3. It needs PublikReport.kt in the same package.
// The button and the page use the colors of your MaterialTheme.
// NOT TESTED: nobody has compiled or run this file since its last change.
package com.getabreak.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.GetMultipleContents
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.delay

/** The round button, 36 dp, in a touch area of 48 dp. With no `onClick` it opens ReportActivity. */
@Composable
fun BugButton(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val context = LocalContext.current
    Surface(
        onClick = onClick ?: { PublikReport.open(context) }, modifier = modifier.size(36.dp).semantics { contentDescription = PublikReport.TITLE },
        shape = CircleShape, color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) { Box(contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_publik_bug), null, Modifier.size(20.dp)) } }
}

/** The step "Found a bug? Have an idea?", one time for each install: put it on the first main page after the sign-in. ReportActivity shows it, with PublikReport.colors.
 *  `ready` is false while a task runs or a page is about to open. While a dialog, a menu or another page is in front, it waits by itself. */
@Composable
fun FeedbackStepOnce(ready: Boolean = true) {
    val context = LocalContext.current
    val front = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(ready, front) {
        if (!ready || !front) return@LaunchedEffect
        delay(600) // the page comes to rest first
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()?.let(PublikReport::showStepOnce)
    }
}

/** The step as the last of the app's own first pages. Show it only while `PublikReport.stepDue(context)` is true.
 *  `onClose(true)`: the person wants to write. Go to the main page, then call `PublikReport.open(context)`. */
@Composable
fun FeedbackStep(ok: String? = null, onClose: (send: Boolean) -> Unit) {
    val context = LocalContext.current
    val words = remember { PublikReport.words(context) }
    val app = remember { context.packageManager.getApplicationLabel(context.applicationInfo).toString() }
    val start = remember { FocusRequester() }
    val close = { send: Boolean -> PublikReport.stepSeen(context); onClose(send) }
    BackHandler { close(false) }
    LaunchedEffect(Unit) { start.requestFocus() }
    Surface(Modifier.fillMaxSize().onKeyEvent { (it.key == Key.Escape).also { yes -> if (yes) close(false) } }, color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding().fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                Surface(Modifier.size(56.dp), CircleShape, MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Box(contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_publik_bug), null, Modifier.size(30.dp)) }
                }
                Text(words.stepTitle, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(words.stepText.replace("%s", app), textAlign = TextAlign.Center)
                Text(words.stepAnswer, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
            OutlinedButton({ close(true) }, Modifier.fillMaxWidth().padding(16.dp, 12.dp).height(48.dp)) { Text(words.stepSend) }
            Button({ close(false) }, Modifier.focusRequester(start).fillMaxWidth().padding(16.dp, 0.dp, 16.dp, 12.dp).height(48.dp)) { Text(ok ?: words.stepOk) }
        }
    }
}

/** The page. Show it over the whole window: `if (report) ReportPage { report = false }` as the last part of your root Box. */
@Composable
fun ReportPage(onClose: () -> Unit) {
    val context = LocalContext.current
    val report = PublikReport
    val words = remember { report.words(context) }
    var turn by remember { mutableIntStateOf(0) } // a new number shows the state of `report` again
    DisposableEffect(Unit) {
        val change = { turn++; Unit }
        // Two pages can be open: one in the app and one from the menu of its icon. The one in front shows and gets everything.
        val front = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_START) { report.changed = change; turn++ } }
        val owner = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<LifecycleOwner>().firstOrNull()
        report.changed = change; owner?.lifecycle?.addObserver(front); report.begin(context); turn++
        onDispose { owner?.lifecycle?.removeObserver(front); if (report.changed === change) report.changed = {} }
    }
    BackHandler(onBack = onClose)
    val picked = { from: List<android.net.Uri> -> report.add(context, from) }
    val pick = rememberLauncherForActivityResult(PickMultipleVisualMedia(PublikReport.PICTURES), picked)
    val pickOld = rememberLauncherForActivityResult(GetMultipleContents(), picked)
    Surface(Modifier.fillMaxSize().onKeyEvent { (it.key == Key.Escape).also { yes -> if (yes) onClose() } }, color = MaterialTheme.colorScheme.background) {
        if (turn < 0) return@Surface // it reads `turn`, so a change shows the page again
        Column(Modifier.safeDrawingPadding().fillMaxSize()) {
            if (report.state == PublikReport.State.SENT) {
                val app = remember { context.packageManager.getApplicationLabel(context.applicationInfo).toString() }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(8.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                    Text("Report sent", Modifier.semantics { liveRegion = LiveRegionMode.Polite; heading() }, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                    Text("Thank you. It is now with the people who build $app.", textAlign = TextAlign.Center)
                    if (report.email.isNotBlank()) Text(words.answer, textAlign = TextAlign.Center)
                }
                MainButton("Done", true, onClose)
                return@Column
            }
            Box(Modifier.fillMaxWidth().height(56.dp)) {
                TextButton(onClose, Modifier.size(56.dp).semantics { contentDescription = "Close" }) { Text("×", fontSize = 28.sp) }
                Text(PublikReport.TITLE, Modifier.align(Alignment.Center).semantics { heading() }, fontWeight = FontWeight.SemiBold)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp)) {
                Label(words.what)
                OutlinedTextField(report.text, { report.text = it.take(PublikReport.MOST); report.error = ""; turn++ }, Modifier.fillMaxWidth().semantics { contentDescription = words.what },
                    placeholder = { Text(words.whatHint) }, minLines = 6, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                Label("Screenshots (optional)")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    report.pictures.forEachIndexed { i, p ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val image = remember(p) { BitmapFactory.decodeByteArray(p, 0, p.size, BitmapFactory.Options().apply { inSampleSize = 4 }).asImageBitmap() }
                            Image(image, "Screenshot ${i + 1}", Modifier.size(72.dp, 96.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                            TextButton({ report.pictures = report.pictures - p; turn++ }, Modifier.semantics { contentDescription = "Remove Screenshot ${i + 1}" }) { Text("Remove") }
                        }
                    }
                    if (report.pictures.size < PublikReport.PICTURES) OutlinedButton({
                        try { pick.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) } catch (e: ActivityNotFoundException) {
                            try { pickOld.launch("image/*") } catch (e: ActivityNotFoundException) { report.error = "This phone has no app that opens pictures."; turn++ }
                        }
                    }, Modifier.size(72.dp, 96.dp).semantics { contentDescription = "Add Screenshot" }, shape = RoundedCornerShape(10.dp)) { Text("+", fontSize = 24.sp) }
                }
                Label("Email (optional)")
                OutlinedTextField(report.email, { report.email = it.take(320); turn++ }, Modifier.fillMaxWidth().semantics { contentDescription = "Email (optional)" },
                    placeholder = { Text(words.emailHint) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                val also = "Also sent:\n${report.details}" + if (report.key != null) "\n\nThe publik key of this app goes with it, so that we can answer to your publik account." else ""
                SelectionContainer { Text(also, fontSize = 12.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (report.error.isNotEmpty()) Text(report.error, Modifier.padding(16.dp, 12.dp, 16.dp).semantics { liveRegion = LiveRegionMode.Assertive }, fontSize = 14.sp)
            val writes = report.state == PublikReport.State.WRITE
            MainButton(if (writes) "Send Report" else "Sending...", writes && report.text.trim().length >= PublikReport.LEAST) { report.send(context) }
        }
    }
}

@Composable
private fun MainButton(text: String, on: Boolean, run: () -> Unit) = Button(run, Modifier.fillMaxWidth().padding(16.dp, 12.dp).height(48.dp), enabled = on) { Text(text) }

@Composable
private fun Label(text: String) = Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
