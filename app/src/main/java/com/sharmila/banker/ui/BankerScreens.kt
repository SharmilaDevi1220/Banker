package com.sharmila.banker.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.widget.Toast
import java.util.Locale
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharmila.banker.model.*
import com.sharmila.banker.notifications.StudyReminderWorker
import com.sharmila.banker.ui.motion.*
import com.sharmila.banker.ui.openui.OpenUiRenderer
import com.sharmila.banker.ui.theme.BankerDanger
import com.sharmila.banker.ui.theme.BankerEmerald
import com.sharmila.banker.ui.theme.BankerGold
import com.sharmila.banker.ui.theme.LocalBankerColors
import com.sharmila.banker.viewmodel.BankerUiState
import com.sharmila.banker.viewmodel.BankerViewModel
import kotlinx.coroutines.delay
import java.io.File
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.lazy.rememberLazyListState
import com.sharmila.banker.widget.CountdownWidgetProvider
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private fun formatMmSs(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return String.format("%02d:%02d sec", mins, secs)
}


private fun formatHhMmSs(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val h = safe / 3600L
    val m = (safe % 3600L) / 60L
    val s = safe % 60L
    return String.format("%02d:%02d:%02d", h, m, s)
}

private fun formatCompactHm(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val h = safe / 3600L
    val m = (safe % 3600L) / 60L
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

private fun buildTtsQuestionWithOptions(q: McqQuestion): String {
    return buildString {
        append(q.question)
        if (q.options.isNotEmpty()) {
            append(". ")
            q.options.forEachIndexed { idx, opt ->
                append("Option ${'A' + idx}: $opt. ")
            }
        }
    }
}


@Composable
private fun GuidelyPassageAndChartCard(
    passage: String,
    sourceFileUriString: String = "",
    sourcePageNumber: Int = 0,
    hasVisualChart: Boolean = false
) {
    val c = LocalBankerColors.current
    val context = LocalContext.current
    var showPdfPageImage by remember(sourcePageNumber, sourceFileUriString) { mutableStateOf(hasVisualChart) }

    // Render attached PDF page bitmap on demand (for DI bar/pie/line charts & visual diagrams)
    val pageBitmap by produceState<Bitmap?>(initialValue = null, sourceFileUriString, sourcePageNumber, showPdfPageImage) {
        value = if (showPdfPageImage && sourcePageNumber > 0 && sourceFileUriString.isNotBlank()) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val uri = Uri.parse(sourceFileUriString)
                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            val idx = (sourcePageNumber - 1).coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                            renderer.openPage(idx).use { page ->
                                val targetW = 1080
                                val targetH = ((page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()) * targetW).toInt().coerceIn(400, 1800)
                                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bmp
                            }
                        }
                    }
                }.getOrNull()
            }
        } else null
    }

    if (passage.isNotBlank() || (sourcePageNumber > 0 && sourceFileUriString.isNotBlank())) {
        Surface(
            color = c.sunk,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.2.dp, c.accent.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (sourcePageNumber > 0) "📘 Directions & Data (Page $sourcePageNumber)" else "📘 Directions & Puzzle / Passage Data",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = c.accent
                    )
                    if (sourcePageNumber > 0 && sourceFileUriString.isNotBlank()) {
                        TextButton(
                            onClick = { showPdfPageImage = !showPdfPageImage },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text(
                                if (showPdfPageImage) "Hide Chart/Page ▲" else "📊 View PDF Page $sourcePageNumber ▼",
                                fontSize = 11.sp,
                                color = BankerEmerald,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                if (passage.isNotBlank()) {
                    Text(
                        text = passage,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = c.textPrimary
                    )
                }
                if (showPdfPageImage && pageBitmap != null) {
                    Surface(
                        color = androidx.compose.ui.graphics.Color.White,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, c.border)
                    ) {
                        Image(
                            bitmap = pageBitmap!!.asImageBitmap(),
                            contentDescription = "PDF Page $sourcePageNumber Chart",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberBankerTts(): (String) -> Unit {
    val context = LocalContext.current
    val ttsHolder = remember { arrayOfNulls<TextToSpeech>(1) }
    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsHolder[0]?.language = Locale.US
            }
        }
        ttsHolder[0] = engine
        onDispose {
            runCatching { engine.stop(); engine.shutdown() }
            ttsHolder[0] = null
        }
    }
    return { text ->
        runCatching {
            ttsHolder[0]?.speak(text.take(1200), TextToSpeech.QUEUE_FLUSH, null, "banker_tts")
        }
    }
}

enum class BankerTab(val label: String) {
    DASHBOARD("Home"),
    STUDY("Subjects"),
    TIMER("Timer"),
    REVISION("Revision"),
    AI_HUB("AI & Mood")
}

private fun inspectUriMetadata(context: Context, uri: Uri): Pair<String, String> {
    var displayName = uri.lastPathSegment ?: "attached_file"
    var sizeBytes = -1L
    runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
            }
        }
    }
    val mime = context.contentResolver.getType(uri) ?: ""
    val sizeKb = if (sizeBytes > 0) "${(sizeBytes / 1024).coerceAtLeast(1)} KB" else "size unknown"

    val extra = when {
        mime.startsWith("video/") -> "Screen Recording ($sizeKb)"
        mime.startsWith("image/") -> {
            val dims = runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                if (opts.outWidth > 0 && opts.outHeight > 0) "${opts.outWidth}x${opts.outHeight}, " else ""
            }.getOrDefault("")
            "Image (${dims}$sizeKb)"
        }
        mime.contains("pdf") || displayName.lowercase().endsWith(".pdf") -> "PDF ($sizeKb)"
        displayName.lowercase().endsWith(".docx") || displayName.lowercase().endsWith(".doc") -> "Word ($sizeKb)"
        displayName.lowercase().endsWith(".pptx") -> "PPT ($sizeKb)"
        else -> "File ($sizeKb)"
    }
    return displayName to extra
}

@OptIn(ExperimentalMaterial3Api::class)

/**
 * Bug #1 (v3.4): Renders the attached PDF's solution page image INSIDE the AI Analysis box
 * ONLY AFTER the user completes and submits the quiz (never during active quiz taking).
 */
@Composable
private fun PostSubmitSolutionImageCard(
    sourceFileUriString: String,
    solutionPageNumber: Int,
    fallbackQuestionPageNumber: Int
) {
    if (sourceFileUriString.isBlank()) return
    val context = LocalContext.current
    val c = LocalBankerColors.current
    val initialPage = when {
        solutionPageNumber > 0 -> solutionPageNumber
        fallbackQuestionPageNumber > 0 -> fallbackQuestionPageNumber + 1
        else -> 1
    }
    var showSolutionImg by remember(sourceFileUriString, solutionPageNumber) {
        mutableStateOf(solutionPageNumber > 0)
    }
    var activePage by remember(sourceFileUriString, initialPage) { mutableIntStateOf(initialPage) }
    var totalPages by remember(sourceFileUriString) { mutableIntStateOf(0) }

    val pageBitmap by produceState<Bitmap?>(
        initialValue = null,
        sourceFileUriString,
        activePage,
        showSolutionImg
    ) {
        value = if (showSolutionImg && sourceFileUriString.isNotBlank()) {
            runCatching {
                val uri = Uri.parse(sourceFileUriString)
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        totalPages = renderer.pageCount
                        if (renderer.pageCount > 0) {
                            val idx = (activePage - 1).coerceIn(0, renderer.pageCount - 1)
                            renderer.openPage(idx).use { page ->
                                val scale = (1100f / page.width.coerceAtLeast(1)).coerceIn(1f, 2.2f)
                                val bmp = Bitmap.createBitmap(
                                    (page.width * scale).toInt().coerceAtLeast(1),
                                    (page.height * scale).toInt().coerceAtLeast(1),
                                    Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bmp
                            }
                        } else null
                    }
                }
            }.getOrNull()
        } else null
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (solutionPageNumber > 0) "Solution Image (PDF Page $activePage)" else "Attach PDF Solution Page",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = BankerEmerald
            )
            TextButton(
                onClick = { showSolutionImg = !showSolutionImg },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    if (showSolutionImg) "Hide Image ▲" else "View Solution Image ▼",
                    fontSize = 11.sp,
                    color = c.accent
                )
            }
        }
        if (showSolutionImg) {
            if (pageBitmap != null) {
                Surface(
                    color = androidx.compose.ui.graphics.Color.White,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, c.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Image(
                        bitmap = pageBitmap!!.asImageBitmap(),
                        contentDescription = "Solution PDF Page $activePage",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth().padding(4.dp)
                    )
                }
                if (totalPages > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { activePage = (activePage - 1).coerceAtLeast(1) },
                            enabled = activePage > 1,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                        ) { Text("← Prev Page", fontSize = 11.sp) }
                        Text("Page $activePage / $totalPages", fontSize = 11.sp, color = c.textSecondary)
                        OutlinedButton(
                            onClick = { activePage = (activePage + 1).coerceAtMost(totalPages) },
                            enabled = activePage < totalPages,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                        ) { Text("Next Page →", fontSize = 11.sp) }
                    }
                }
            } else {
                Text(
                    "Unable to render PDF page (ensure the original PDF file is still accessible on your device).",
                    fontSize = 11.sp,
                    color = c.textSecondary
                )
            }
        }
    }
}

@Composable
fun BankerApp(
    viewModel: BankerViewModel,
    onLaunchFloatingTimer: (Long, Boolean) -> Unit,
    onInstallDownloadedApk: (File) -> Unit = {},
    openCountdownSignal: Int = 0
) {
    val state by viewModel.uiState.collectAsState()
    var activeTab by remember { mutableStateOf(BankerTab.DASHBOARD) }
    // Concept-first entry popup (0=none, 1=concept?, 2=10s warning, 3=daily quiz nudge)
    var conceptPopupStep by remember { mutableIntStateOf(0) }
    var hasAnsweredConceptPrompt by remember { mutableStateOf(false) }

    // Feature #1: All-daily-quizzes-completed popup (0=none, 1=10min concept?, 2=15s warning "Success is going far")
    var allDonePopupStep by remember { mutableIntStateOf(0) }

    // v1.6: Global In-App Auto-Update Modal Popup
    val globalUpdateState by viewModel.updateState.collectAsState()
    var dismissedUpdateTag by remember { mutableStateOf("") }

    LaunchedEffect(openCountdownSignal) {
        if (openCountdownSignal > 0) {
            activeTab = BankerTab.DASHBOARD
        }
    }

    LaunchedEffect(activeTab) {
        viewModel.setStudyTabActive(activeTab == BankerTab.STUDY)
        if (activeTab == BankerTab.STUDY && !hasAnsweredConceptPrompt) {
            conceptPopupStep = 1
        }
    }

    val streakCount = state.currentStreakCount()
    val colors = LocalBankerColors.current
    val isDark = state.profile.isDarkMode

    Scaffold(
        containerColor = colors.bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                color = colors.bg,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Banker", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = colors.textPrimary)
                            Text(AppMetadata.VERSION, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = colors.textSecondary)
                            OpalStreakFlameBadge(streakCount = streakCount)
                        }
                        Text(
                            text = "${state.profile.aspirantName} · ${state.profile.targetExam}",
                            fontSize = 11.5.sp,
                            color = colors.textSecondary,
                            maxLines = 1
                        )
                    }

                    Surface(
                        color = colors.surfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .size(36.dp)
                            .clickable { viewModel.toggleDarkMode() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = if (isDark) "Switch to light mode" else "Switch to dark mode",
                                tint = if (isDark) colors.gold else colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            OpalFloatingNavBar(
                activeTab = activeTab,
                onSelectTab = { activeTab = it }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
                .padding(padding)
        ) {
            when (activeTab) {
                BankerTab.DASHBOARD -> DashboardScreen(state, viewModel, onInstallDownloadedApk, openCountdownSignal)
                BankerTab.STUDY -> SubjectStudyScreen(
                    state = state,
                    viewModel = viewModel,
                    onAllQuizzesDone = { allDonePopupStep = 1 },
                    onOpenTimerTab = { activeTab = BankerTab.TIMER }
                )
                BankerTab.TIMER -> TimerScreen(state, viewModel, onLaunchFloatingTimer)
                BankerTab.REVISION -> MasteryRevisionScreen(state, viewModel)
                BankerTab.AI_HUB -> AiMoodMockProfileScreen(state, viewModel, onInstallDownloadedApk)
            }
            if (state.isFlipClockFullscreen) {
                FullScreenFlipClockOverlay(
                    state = state,
                    viewModel = viewModel
                )
            }
        }
    }

    // v1.6 Global Auto-Update Popup Dialog (shows over any tab when a newer GitHub Release exists)
    val availableUpdate = globalUpdateState.updateInfo
    if (availableUpdate != null && dismissedUpdateTag != availableUpdate.latestTag && conceptPopupStep == 0 && allDonePopupStep == 0) {
        AlertDialog(
            onDismissRequest = {
                if (!globalUpdateState.isDownloading) {
                    dismissedUpdateTag = availableUpdate.latestTag
                }
            },
            title = {
                Text(
                    "🚀 Update Available · ${availableUpdate.latestTag}",
                    fontWeight = FontWeight.Bold,
                    color = BankerEmerald
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        availableUpdate.releaseName,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = colors.textPrimary
                    )
                    if (availableUpdate.releaseNotes.isNotBlank()) {
                        Text(
                            availableUpdate.releaseNotes,
                            fontSize = 12.sp,
                            color = colors.textSecondary,
                            maxLines = 5
                        )
                    } else {
                        Text(
                            "A newer version of Banker is ready to download and install. All your study data stays intact.",
                            fontSize = 12.5.sp,
                            color = colors.textSecondary
                        )
                    }
                    if (globalUpdateState.isDownloading) {
                        LinearProgressIndicator(
                            progress = { globalUpdateState.downloadProgress / 100f },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = BankerEmerald
                        )
                        Text(
                            "Downloading ${availableUpdate.apkFileName} (${globalUpdateState.downloadProgress}%)...",
                            fontSize = 11.5.sp,
                            color = BankerEmerald
                        )
                    }
                    if (globalUpdateState.errorMessage.isNotBlank()) {
                        Text(globalUpdateState.errorMessage, fontSize = 11.5.sp, color = BankerDanger)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.downloadLatestUpdate(onInstallDownloadedApk) },
                    enabled = !globalUpdateState.isDownloading,
                    colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald)
                ) {
                    Text(
                        if (globalUpdateState.isDownloading) "${globalUpdateState.downloadProgress}%" else "Install ${availableUpdate.latestTag}",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                if (!globalUpdateState.isDownloading) {
                    OutlinedButton(onClick = { dismissedUpdateTag = availableUpdate.latestTag }) {
                        Text("Later")
                    }
                }
            }
        )
    }

    // Concept-First 3-Step Accountability Popup
    if (conceptPopupStep == 1) {
        AlertDialog(
            onDismissRequest = { hasAnsweredConceptPrompt = true; conceptPopupStep = 0 },
            title = { Text("Concept Check First?", fontWeight = FontWeight.Bold) },
            text = { Text("Would you like to complete the concept first before taking your daily quiz?") },
            confirmButton = {
                Button(
                    onClick = {
                        hasAnsweredConceptPrompt = true
                        conceptPopupStep = 0
                        activeTab = BankerTab.TIMER
                        viewModel.startFocusTimerImmediately()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald)
                ) { Text("Yes, Start Timer") }
            },
            dismissButton = {
                OutlinedButton(onClick = { conceptPopupStep = 2 }) { Text("No") }
            }
        )
    } else if (conceptPopupStep == 2) {
        var secondsLeft by remember { mutableIntStateOf(10) }
        LaunchedEffect(Unit) {
            while (secondsLeft > 0) { delay(1000L); secondsLeft-- }
            if (conceptPopupStep == 2) conceptPopupStep = 3
        }
        AlertDialog(
            onDismissRequest = { },
            title = { Text("⚠️ Accountability Check (${secondsLeft}s)", fontWeight = FontWeight.Bold, color = BankerGold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Do you want to clear your bank exam this year (2027) — or keep postponing it?", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Every skipped concept adds up. Stay honest with your goal, ${state.profile.aspirantName}!", fontSize = 12.5.sp, color = colors.textSecondary)
                }
            },
            confirmButton = {
                Button(onClick = { conceptPopupStep = 3 }) { Text("Skip (${secondsLeft}s)") }
            }
        )
    } else if (conceptPopupStep == 3) {
        AlertDialog(
            onDismissRequest = { hasAnsweredConceptPrompt = true; conceptPopupStep = 0 },
            title = { Text("🔥 Keep Your Streak Alive!", fontWeight = FontWeight.Bold, color = BankerEmerald) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("At least take your daily quizzes — it hardly takes 10 minutes to continue your streak!", fontSize = 14.sp)
                    Surface(color = BankerGold.copy(alpha = 0.12f), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, BankerGold.copy(alpha = 0.35f))) {
                        Text("“${state.dailyQuote}”", modifier = Modifier.padding(10.dp), fontSize = 12.5.sp, color = colors.textPrimary)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { hasAnsweredConceptPrompt = true; conceptPopupStep = 0 },
                    colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald)
                ) { Text("Go to Daily Quizzes") }
            }
        )
    }

    // Feature #1: All Daily Quizzes Completed Popup -> Yes (10 min concept timer) / No (15s "Success is going far")
    if (allDonePopupStep == 1) {
        val nextTopic = state.topics.firstOrNull { !it.isCompleted }
        AlertDialog(
            onDismissRequest = { allDonePopupStep = 0 },
            title = { Text("🎉 All Daily Quizzes Completed!", fontWeight = FontWeight.Bold, color = BankerEmerald) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("You have successfully completed all daily quizzes! Would you like to learn a few concepts for 10 min?")
                    if (nextTopic != null) {
                        Text(
                            "Next topic ready: ${nextTopic.subject.shortLabel} — ${nextTopic.title}",
                            fontSize = 12.sp,
                            color = colors.accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        allDonePopupStep = 0
                        viewModel.startTenMinuteConceptSession()
                        activeTab = BankerTab.TIMER
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald)
                ) { Text("Yes, 10 Min Concept") }
            },
            dismissButton = {
                OutlinedButton(onClick = { allDonePopupStep = 2 }) { Text("No") }
            }
        )
    } else if (allDonePopupStep == 2) {
        var warnSec by remember { mutableIntStateOf(15) }
        LaunchedEffect(Unit) {
            while (warnSec > 0) { delay(1000L); warnSec-- }
            if (allDonePopupStep == 2) allDonePopupStep = 0
        }
        AlertDialog(
            onDismissRequest = { },
            title = { Text("⚠️ Warning (${warnSec}s)", fontWeight = FontWeight.Bold, color = BankerDanger) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Success is going far.", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = BankerDanger)
                    Text(
                        "Just 10 focused minutes on one concept today separates final selection from missing the cutoff by 1 mark.",
                        fontSize = 13.sp,
                        color = colors.textSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        allDonePopupStep = 0
                        viewModel.startTenMinuteConceptSession()
                        activeTab = BankerTab.TIMER
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald)
                ) { Text("Fine, Start 10m Timer") }
            },
            dismissButton = {
                TextButton(onClick = { allDonePopupStep = 0 }) { Text("Skip (${warnSec}s)") }
            }
        )
    }
}

@Composable
private fun DashboardScreen(state: BankerUiState, viewModel: BankerViewModel, onInstallDownloadedApk: (File) -> Unit, openCountdownSignal: Int = 0) {
    val context = LocalContext.current
    var alarmHour by remember(state.profile.motivationHour) { mutableIntStateOf(state.profile.motivationHour) }
    var alarmMin by remember(state.profile.motivationMinute) { mutableIntStateOf(state.profile.motivationMinute) }
    // Bug #11: Alarm modification controls hidden until user taps Alarm Time!
    var showAlarmEditor by remember { mutableStateOf(false) }

    val periodPoints = remember(state.mcqAttemptsByDate, state.selectedStreakPeriod) {
        state.streakPointsForSelectedPeriod()
    }
    val periodMetrics = remember(state.studySecondsByDate, state.mcqAttemptsByDate, state.selectedStreakPeriod) {
        state.periodMetricsForSelectedPeriod()
    }
    val streakCount = remember(state.mcqAttemptsByDate) {
        state.currentStreakCount()
    }

    val listState = rememberLazyListState()
    var showCountdownDialog by remember { mutableStateOf(false) }
    var editingCountdown by remember { mutableStateOf<CountdownItem?>(null) }
    var liveNowTick by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            liveNowTick = LocalDateTime.now()
            delay(30_000L)
        }
    }

    LaunchedEffect(openCountdownSignal) {
        if (openCountdownSignal > 0) {
            listState.animateScrollToItem(1)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // In-App Update Banner
        item {
            val upd by viewModel.updateState.collectAsState()
            val info = upd.updateInfo
            if (info != null) {
                val c = LocalBankerColors.current
                OpalCard(glowAccent = c.emerald) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Update Available · ${info.latestTag}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.emerald)
                            Text(info.releaseName, fontSize = 12.sp, color = c.textSecondary, maxLines = 1)
                        }
                        Button(
                            onClick = { viewModel.downloadLatestUpdate(onInstallDownloadedApk) },
                            enabled = !upd.isDownloading,
                            colors = ButtonDefaults.buttonColors(containerColor = c.emerald),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text(if (upd.isDownloading) "${upd.downloadProgress}%" else "Install", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                    if (upd.isDownloading) {
                        LinearProgressIndicator(progress = { upd.downloadProgress / 100f }, modifier = Modifier.fillMaxWidth().height(6.dp), color = c.emerald)
                    }
                    if (upd.errorMessage.isNotBlank()) {
                        Text(upd.errorMessage, fontSize = 11.sp, color = c.danger)
                    }
                }
            }
        }

        // v3.4: Offline Exam, Subject & Daily Goal Countdowns + Home Screen Widget Pinning
        item {
            val c = LocalBankerColors.current
            val today = liveNowTick.toLocalDate()
            val todayStudyMin = (state.studySecondsByDate[today.toString()] ?: 0L) / 60L
            val dailyGoalMin = state.profile.dailyGoalMinutes.toLong().coerceAtLeast(30L)
            val remainingDailyMin = (dailyGoalMin - todayStudyMin).coerceAtLeast(0L)

            OpalCard(glowAccent = if (openCountdownSignal > 0) c.emerald else null) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Exam, Subject & Daily Goal Countdowns", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.textPrimary)
                        Text("100% Offline · Auto-updates live · 9 AM daily reminder", fontSize = 11.sp, color = c.textSecondary)
                    }
                    OutlinedButton(
                        onClick = {
                            editingCountdown = null
                            showCountdownDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) { Text("+ Add", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                }

                Spacer(Modifier.height(8.dp))

                state.countdowns.forEach { cd ->
                    val urgency = cd.urgency(today = today, remainingDailyMinutes = remainingDailyMin)
                    val urgencyColor = when (urgency) {
                        CountdownUrgency.GREEN -> BankerEmerald
                        CountdownUrgency.YELLOW -> BankerGold
                        CountdownUrgency.RED -> BankerDanger
                    }
                    val liveDisplay = if (cd.type == CountdownType.DAILY_GOAL) {
                        if (remainingDailyMin <= 0L) "Target Completed!"
                        else {
                            val h = remainingDailyMin / 60L
                            val m = remainingDailyMin % 60L
                            if (h > 0L) "${h}h ${m}m left today" else "${m}m left today"
                        }
                    } else {
                        val targetDate = runCatching { LocalDate.parse(cd.targetDateIso) }.getOrElse { today.plusDays(25) }
                        val diff = Duration.between(liveNowTick, targetDate.atStartOfDay())
                        if (diff.isNegative || diff.isZero) "0d 0h 0m"
                        else {
                            val totalMin = diff.toMinutes()
                            val d = totalMin / (24L * 60L)
                            val h = (totalMin % (24L * 60L)) / 60L
                            val m = totalMin % 60L
                            "${d}d ${h}h ${m}m"
                        }
                    }
                    val subtitle = if (cd.type == CountdownType.DAILY_GOAL) {
                        "Daily Goal · ${todayStudyMin}m / ${dailyGoalMin}m done"
                    } else {
                        val fmtDate = runCatching {
                            LocalDate.parse(cd.targetDateIso).format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                        }.getOrElse { cd.targetDateIso }
                        "${cd.type.label} · $fmtDate"
                    }

                    Surface(
                        color = c.sunk,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, urgencyColor.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(cd.title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = c.textPrimary)
                                    Text(subtitle, fontSize = 11.sp, color = c.textSecondary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            editingCountdown = cd
                                            showCountdownDialog = true
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Countdown", tint = c.textSecondary, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteCountdown(cd.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Countdown", tint = BankerDanger, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            Text(liveDisplay, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = urgencyColor)
                            Text(
                                cd.motivationalMessage(today = today, remainingDailyMinutes = remainingDailyMin),
                                fontSize = 11.5.sp,
                                color = c.textPrimary.copy(alpha = 0.9f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        val awm = AppWidgetManager.getInstance(context)
                        val provider = ComponentName(context, CountdownWidgetProvider::class.java)
                        if (awm.isRequestPinAppWidgetSupported) {
                            awm.requestPinAppWidget(provider, null, null)
                        } else {
                            Toast.makeText(
                                context,
                                "Long-press your Home Screen -> Widgets -> Banker Countdown to add multiple widgets!",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.emerald),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Countdown Widget to Home Screen", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (showCountdownDialog) {
                var cdTitle by remember(editingCountdown) { mutableStateOf(editingCountdown?.title ?: "") }
                var cdType by remember(editingCountdown) { mutableStateOf(editingCountdown?.type ?: CountdownType.EXAM) }
                var cdDate by remember(editingCountdown) {
                    mutableStateOf(editingCountdown?.targetDateIso ?: LocalDate.now().plusDays(25).toString())
                }
                AlertDialog(
                    onDismissRequest = { showCountdownDialog = false },
                    title = { Text(if (editingCountdown == null) "New Countdown" else "Edit Countdown") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CountdownType.entries.forEach { t ->
                                    FilterChip(
                                        selected = cdType == t,
                                        onClick = { cdType = t },
                                        label = {
                                            Text(
                                                when (t) {
                                                    CountdownType.EXAM -> "Exam"
                                                    CountdownType.SUBJECT -> "Subject"
                                                    CountdownType.DAILY_GOAL -> "Daily Goal"
                                                },
                                                fontSize = 11.sp
                                            )
                                        }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = cdTitle,
                                onValueChange = { cdTitle = it },
                                label = { Text("Title (e.g. OICL AO, UIIC, Quants)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (cdType != CountdownType.DAILY_GOAL) {
                                OutlinedTextField(
                                    value = cdDate,
                                    onValueChange = { cdDate = it },
                                    label = { Text("Target Date (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(7L, 15L, 25L, 45L).forEach { d ->
                                        AssistChip(
                                            onClick = { cdDate = LocalDate.now().plusDays(d).toString() },
                                            label = { Text("+${d}d", fontSize = 10.5.sp) }
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            val existing = editingCountdown
                            if (existing == null) {
                                viewModel.addCountdown(cdTitle, cdType, cdDate)
                            } else {
                                viewModel.updateCountdown(existing.id, cdTitle, cdType, cdDate)
                            }
                            showCountdownDialog = false
                        }) { Text("Save") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCountdownDialog = false }) { Text("Cancel") }
                    }
                )
            }
        }

        // Daily Motivation & Tap-to-Edit Alarm (Bug #11 Fix)
        item {
            val c = LocalBankerColors.current
            OpalCard {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Daily Focus", color = c.gold, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Surface(
                        color = c.sunk,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (showAlarmEditor) c.emerald else c.border),
                        modifier = Modifier.clickable { showAlarmEditor = !showAlarmEditor }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Alarm, contentDescription = "Edit alarm", tint = c.accent, modifier = Modifier.size(14.dp))
                            Text(
                                "Alarm ${String.format("%02d:%02d", alarmHour, alarmMin)}",
                                color = c.textPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = c.textSecondary, modifier = Modifier.size(12.dp))
                        }
                    }
                }
                Text("“${state.dailyQuote}”", color = c.textPrimary, fontSize = 14.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)

                if (showAlarmEditor) {
                    HorizontalDivider(color = c.border)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(onClick = { alarmHour = (alarmHour + 23) % 24 }, modifier = Modifier.weight(1f).height(34.dp), contentPadding = PaddingValues(0.dp)) { Text("-1h", color = c.textPrimary, fontSize = 11.sp) }
                        OutlinedButton(onClick = { alarmHour = (alarmHour + 1) % 24 }, modifier = Modifier.weight(1f).height(34.dp), contentPadding = PaddingValues(0.dp)) { Text("+1h", color = c.textPrimary, fontSize = 11.sp) }
                        OutlinedButton(onClick = { alarmMin = (alarmMin + 55) % 60 }, modifier = Modifier.weight(1f).height(34.dp), contentPadding = PaddingValues(0.dp)) { Text("-5m", color = c.textPrimary, fontSize = 11.sp) }
                        OutlinedButton(onClick = { alarmMin = (alarmMin + 5) % 60 }, modifier = Modifier.weight(1f).height(34.dp), contentPadding = PaddingValues(0.dp)) { Text("+5m", color = c.textPrimary, fontSize = 11.sp) }
                        Button(
                            onClick = {
                                viewModel.updateMotivationTime(alarmHour, alarmMin)
                                showAlarmEditor = false
                                Toast.makeText(context, "Alarm saved for ${String.format("%02d:%02d", alarmHour, alarmMin)}", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1.35f).height(34.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.emerald)
                        ) { Text("Save", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { StudyReminderWorker.sendInstantNudge(context, StudyReminderWorker.TYPE_TWO_MINUTE) },
                        modifier = Modifier.weight(1f).height(36.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) { Text("2-Min Nudge", color = c.textPrimary, fontSize = 12.sp, maxLines = 1) }
                    OutlinedButton(
                        onClick = { StudyReminderWorker.sendInstantNudge(context, StudyReminderWorker.TYPE_DAILY_QUOTE) },
                        modifier = Modifier.weight(1f).height(36.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) { Text("Test Quote", color = c.textPrimary, fontSize = 12.sp, maxLines = 1) }
                }
            }
        }

        // Study Activity Graph (Bug #1 today default + Bug #10 clean question count)
        item {
            OpalCard {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Study Activity", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = LocalBankerColors.current.textPrimary)
                    Text(state.streakPeriodTitle(), fontSize = 11.5.sp, color = LocalBankerColors.current.textSecondary)
                }
                FoldCalendarTabStrip(
                    selectedPeriod = state.selectedStreakPeriod,
                    onSelectPeriod = { viewModel.selectStreakPeriod(it) }
                )
                FoldScrubbableStreakGraph(
                    points = periodPoints,
                    streakCount = streakCount,
                    metrics = periodMetrics
                )
            }
        }

        // Overall & Subject-Wise Roadmap
        item {
            OpalCard {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Overall & Subject-Wise Roadmap", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    val overallPct = (state.overallProgress() * 100).toInt()
                    val doneCount = state.topics.count { it.isCompleted }
                    Text("Overall Syllabus Completion: $overallPct% ($doneCount / ${state.topics.size} topics)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    LinearProgressIndicator(progress = { state.overallProgress() }, modifier = Modifier.fillMaxWidth().height(10.dp), color = BankerEmerald)
                    HorizontalDivider()
                    Subject.dailyQuizOrder.forEach { subject ->
                        val pct = (state.subjectProgress(subject) * 100).toInt()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(subject.label, fontSize = 13.sp)
                            Text("$pct%", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(progress = { state.subjectProgress(subject) }, modifier = Modifier.fillMaxWidth().height(6.dp), color = LocalBankerColors.current.accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectStudyScreen(
    state: BankerUiState,
    viewModel: BankerViewModel,
    onAllQuizzesDone: () -> Unit,
    onOpenTimerTab: () -> Unit
) {
    val context = LocalContext.current
    val c = LocalBankerColors.current
    val subject = state.selectedSubject
    val mcqs = remember(subject, state.mcqAttemptsByDate.keys) { state.dailyMcqsForSubject(subject) }
    val currentIdx = (state.mcqIndexBySubject[subject] ?: 0).coerceIn(0, (mcqs.lastIndex).coerceAtLeast(0))
    val currentMcq = mcqs.getOrNull(currentIdx)
    val todayAttempts = state.todayAttempts()
    val subjectAttempts = mcqs.mapNotNull { todayAttempts[it.id] }
    val correctAttempts = subjectAttempts.filter { it.isCorrect }
    val wrongAttempts = subjectAttempts.filter { !it.isCorrect }
    val quizStarted = state.startedQuizSubjects.contains(subject) || subjectAttempts.isNotEmpty()
    val nextQuizSection = Subject.nextInQuizOrder(subject)

    // v3.0 3-Level Syllabus Tree UI State
    var filterMode by remember { mutableStateOf("All") } // "All" or "Due"
    var showDailyMcqSection by remember { mutableStateOf(false) }
    var expandedSubjects by remember { mutableStateOf(setOf(Subject.QUANT)) }
    var expandedUnits by remember { mutableStateOf(setOf("u_quant_di")) }
    var expandedChapters by remember { mutableStateOf(setOf("c_quant_table_di")) }

    // Add / Edit / Options dialogs for Unit -> Chapter -> Topic
    var addDialogMode by remember { mutableStateOf<String?>(null) } // "UNIT", "CHAPTER", "TOPIC", "BELOW"
    var addTargetSubject by remember { mutableStateOf(Subject.QUANT) }
    var addTargetUnitId by remember { mutableStateOf("") }
    var addTargetChapterId by remember { mutableStateOf<String?>(null) }
    var addTargetTopicId by remember { mutableStateOf<String?>(null) }
    var addTitleInput by remember { mutableStateOf("") }

    var optionsMenuTarget by remember { mutableStateOf<Triple<String, String?, String?>?>(null) }
    var optionsMenuTitle by remember { mutableStateOf("") }
    var editDialogTarget by remember { mutableStateOf<Triple<String, String?, String?>?>(null) }
    var editTitleInput by remember { mutableStateOf("") }

    val overallPct = (state.syllabusOverallProgress() * 100f)
    val totalUnitsCount = state.syllabusUnits.size
    val dueUnitsCount = state.syllabusUnits.count { it.progressFraction() < 0.999f }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentPadding = PaddingValues(bottom = if (state.activeSyllabusTarget != null) 84.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Summary Bar: All / Due + Overall Completed % + Total Time Spent
            item {
                OpalCard(glowAccent = c.accent) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = filterMode == "All",
                                    onClick = { filterMode = "All" },
                                    label = { Text("All ($totalUnitsCount)", fontSize = 11.5.sp) }
                                )
                                FilterChip(
                                    selected = filterMode == "Due",
                                    onClick = { filterMode = "Due" },
                                    label = { Text("Due ($dueUnitsCount)", fontSize = 11.5.sp) }
                                )
                            }
                            TextButton(
                                onClick = { showDailyMcqSection = !showDailyMcqSection },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    if (showDailyMcqSection) "Hide Daily 5 MCQs ▲" else "Daily 5 MCQs ▼",
                                    fontSize = 11.5.sp,
                                    color = c.accent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Overall Completed", fontSize = 11.sp, color = c.textSecondary)
                                Text(
                                    String.format("%.2f%%", overallPct),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                    color = BankerEmerald
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Total Time Spent", fontSize = 11.sp, color = c.textSecondary)
                                Text(
                                    formatCompactHm(state.syllabusTotalSeconds()),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                    color = BankerGold
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { (overallPct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = BankerEmerald,
                            trackColor = c.sunk
                        )
                    }
                }
            }

            // Collapsible Daily 5 MCQs section (preserves full Daily Quiz workflow cleanly)
            if (showDailyMcqSection) {
                item {
                    OpalCard(glowAccent = BankerGold) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Daily 5 MCQs (${subject.label} · ${subjectAttempts.size}/${mcqs.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = BankerGold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Subject.dailyQuizOrder.forEach { subj ->
                                    FilterChip(
                                        selected = subj == subject,
                                        onClick = { viewModel.selectSubject(subj) },
                                        label = { Text(subj.shortLabel, fontSize = 11.5.sp) }
                                    )
                                }
                            }
                            if (!quizStarted && currentMcq != null) {
                                Button(
                                    onClick = { viewModel.startDailyQuiz(subject) },
                                    colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("▶ Start Today's ${subject.shortLabel} 5 MCQs", fontWeight = FontWeight.Bold) }
                            } else if (currentMcq != null) {
                                val attempt = todayAttempts[currentMcq.id]
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Q${currentIdx + 1}/${mcqs.size} · ${currentMcq.topicTag}", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                    Text(
                                        "⏱ " + formatMmSs(attempt?.durationSeconds ?: viewModel.mcqElapsedSeconds.collectAsState().value),
                                        fontSize = 12.sp,
                                        color = BankerGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (currentMcq.passage.isNotBlank()) {
                                    GuidelyPassageAndChartCard(passage = currentMcq.passage)
                                }
                                Text(currentMcq.question, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                currentMcq.options.forEachIndexed { idx, opt ->
                                    BrilliantSpringMcqOption(
                                        optionIndex = idx,
                                        optionText = opt,
                                        chosenIndex = attempt?.selectedOption,
                                        correctIndex = currentMcq.correctIndex,
                                        onSelect = { viewModel.answerDailyMcq(currentMcq, idx) }
                                    )
                                }
                                if (state.mcqFeedback.isNotBlank()) {
                                    Surface(color = c.sunk, shape = RoundedCornerShape(8.dp)) {
                                        Text(state.mcqFeedback, modifier = Modifier.padding(8.dp), fontSize = 11.5.sp, color = c.accent)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (currentIdx > 0) {
                                        OutlinedButton(onClick = { viewModel.prevMcq(subject) }, modifier = Modifier.weight(1f)) { Text("← Prev") }
                                    }
                                    if (currentIdx < mcqs.lastIndex) {
                                        Button(onClick = { viewModel.nextMcq(subject) }, modifier = Modifier.weight(1f)) { Text("Next →") }
                                    } else if (nextQuizSection != null) {
                                        Button(onClick = { viewModel.goToNextQuizSection(subject) }, modifier = Modifier.weight(1f)) {
                                            Text("Next: ${nextQuizSection.shortLabel} →")
                                        }
                                    } else {
                                        Button(onClick = onAllQuizzesDone, colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald), modifier = Modifier.weight(1f)) {
                                            Text("Finish All 5 ✓")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Expandable Subject Cards with 3-Level Syllabus Tree: Subject -> Unit -> Chapter -> Topic
            items(Subject.dailyQuizOrder, key = { it.name }) { subj ->
                val subjUnitsAll = state.syllabusUnits.filter { it.subject == subj }
                val subjUnits = if (filterMode == "Due") subjUnitsAll.filter { it.progressFraction() < 0.999f } else subjUnitsAll
                val subjProgress = state.syllabusSubjectProgress(subj)
                val subjSec = state.syllabusSubjectSeconds(subj)
                val isExpanded = expandedSubjects.contains(subj)

                OpalCard(glowAccent = if (isExpanded) c.accent else null) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Subject Card Header
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(46.dp)) {
                                    CircularProgressIndicator(
                                        progress = { subjProgress.coerceIn(0f, 1f) },
                                        modifier = Modifier.size(46.dp),
                                        color = BankerEmerald,
                                        trackColor = c.sunk,
                                        strokeWidth = 4.dp
                                    )
                                    Text(
                                        "${(subjProgress * 100).toInt()}%",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.textPrimary
                                    )
                                }
                                Column {
                                    Text(subj.label, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.textPrimary)
                                    Text(
                                        "${subjUnitsAll.size} Units · ${formatCompactHm(subjSec)}",
                                        fontSize = 11.5.sp,
                                        color = c.textSecondary
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = {
                                        val firstUnit = subjUnitsAll.firstOrNull()
                                        if (firstUnit != null) {
                                            viewModel.startFocusForSyllabusItem(firstUnit.id, null, null, "${subj.shortLabel}: ${firstUnit.title}", subj)
                                            Toast.makeText(context, "Focus Timer started for ${subj.shortLabel}", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Start Subject Timer", tint = BankerEmerald, modifier = Modifier.size(22.dp))
                                }
                                TextButton(
                                    onClick = {
                                        expandedSubjects = if (isExpanded) expandedSubjects - subj else expandedSubjects + subj
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(if (isExpanded) "Hide Details ⌃" else "See Details ⌄", fontSize = 11.5.sp, color = c.accent, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        // Expanded 3-Level Tree
                        if (isExpanded) {
                            HorizontalDivider(color = c.border)
                            subjUnits.forEach { unit ->
                                val unitPct = (unit.progressFraction() * 100).toInt()
                                val unitExp = expandedUnits.contains(unit.id)

                                Surface(
                                    color = c.sunk,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, c.border)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        // LEVEL 1: UNIT ROW
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { viewModel.toggleSyllabusUnitComplete(unit.id) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (unitPct >= 100) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                    contentDescription = "Complete Unit",
                                                    tint = if (unitPct >= 100) BankerEmerald else c.textSecondary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable {
                                                        expandedUnits = if (unitExp) expandedUnits - unit.id else expandedUnits + unit.id
                                                    }
                                                    .padding(horizontal = 6.dp)
                                            ) {
                                                Text("${unit.title}  ${if (unitExp) "⌄" else "›"}", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    LinearProgressIndicator(
                                                        progress = { unit.progressFraction().coerceIn(0f, 1f) },
                                                        modifier = Modifier.width(80.dp).height(4.dp),
                                                        color = BankerEmerald,
                                                        trackColor = c.surfaceElevated
                                                    )
                                                    Text("$unitPct% · ${formatCompactHm(unit.totalSeconds())}", fontSize = 10.5.sp, color = c.textSecondary)
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    viewModel.startFocusForSyllabusItem(unit.id, null, null, unit.title, subj)
                                                    Toast.makeText(context, "Timer running: ${unit.title}", Toast.LENGTH_SHORT).show()
                                                },
                                                modifier = Modifier.size(28.dp)
                                            ) { Icon(Icons.Default.PlayArrow, contentDescription = "Focus Unit", tint = BankerEmerald, modifier = Modifier.size(18.dp)) }
                                            IconButton(
                                                onClick = {
                                                    optionsMenuTarget = Triple(unit.id, null, null)
                                                    optionsMenuTitle = unit.title
                                                },
                                                modifier = Modifier.size(28.dp)
                                            ) { Icon(Icons.Default.MoreVert, contentDescription = "Unit Options", tint = c.textSecondary, modifier = Modifier.size(18.dp)) }
                                        }

                                        // LEVEL 2: CHAPTERS UNDER UNIT
                                        if (unitExp) {
                                            unit.chapters.forEach { chapter ->
                                                val chPct = (chapter.progressFraction() * 100).toInt()
                                                val chExp = expandedChapters.contains(chapter.id)

                                                Surface(
                                                    color = c.surfaceElevated,
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp)
                                                ) {
                                                    Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                            IconButton(
                                                                onClick = { viewModel.toggleSyllabusChapterComplete(unit.id, chapter.id) },
                                                                modifier = Modifier.size(26.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = if (chPct >= 100) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                                    contentDescription = "Complete Chapter",
                                                                    tint = if (chPct >= 100) BankerEmerald else c.textSecondary,
                                                                    modifier = Modifier.size(18.dp)
                                                                )
                                                            }
                                                            Column(
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .clickable {
                                                                        expandedChapters = if (chExp) expandedChapters - chapter.id else expandedChapters + chapter.id
                                                                    }
                                                                    .padding(horizontal = 6.dp)
                                                            ) {
                                                                Text("${chapter.title}  ${if (chExp) "⌄" else "›"}", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                                    LinearProgressIndicator(
                                                                        progress = { chapter.progressFraction().coerceIn(0f, 1f) },
                                                                        modifier = Modifier.width(64.dp).height(3.5.dp),
                                                                        color = c.accent,
                                                                        trackColor = c.sunk
                                                                    )
                                                                    Text("$chPct% · ${formatCompactHm(chapter.totalSeconds())}", fontSize = 10.sp, color = c.textSecondary)
                                                                }
                                                            }
                                                            IconButton(
                                                                onClick = {
                                                                    viewModel.startFocusForSyllabusItem(unit.id, chapter.id, null, chapter.title, subj)
                                                                    Toast.makeText(context, "Timer running: ${chapter.title}", Toast.LENGTH_SHORT).show()
                                                                },
                                                                modifier = Modifier.size(26.dp)
                                                            ) { Icon(Icons.Default.PlayArrow, contentDescription = "Focus Chapter", tint = BankerEmerald, modifier = Modifier.size(17.dp)) }
                                                            IconButton(
                                                                onClick = {
                                                                    optionsMenuTarget = Triple(unit.id, chapter.id, null)
                                                                    optionsMenuTitle = chapter.title
                                                                },
                                                                modifier = Modifier.size(26.dp)
                                                            ) { Icon(Icons.Default.MoreVert, contentDescription = "Chapter Options", tint = c.textSecondary, modifier = Modifier.size(16.dp)) }
                                                        }

                                                        // LEVEL 3: TOPICS UNDER CHAPTER
                                                        if (chExp) {
                                                            chapter.topics.forEach { topic ->
                                                                Row(
                                                                    Modifier
                                                                        .fillMaxWidth()
                                                                        .padding(start = 18.dp, top = 2.dp, bottom = 2.dp),
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    IconButton(
                                                                        onClick = { viewModel.toggleSyllabusTopicComplete(unit.id, chapter.id, topic.id) },
                                                                        modifier = Modifier.size(24.dp)
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = if (topic.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                                            contentDescription = "Complete Topic",
                                                                            tint = if (topic.isCompleted) BankerEmerald else c.textSecondary,
                                                                            modifier = Modifier.size(17.dp)
                                                                        )
                                                                    }
                                                                    Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                                                                        Text(topic.title, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                                                        Text(
                                                                            "${if (topic.isCompleted) "100%" else "0%"} · ${formatCompactHm(topic.cumulativeSeconds)}",
                                                                            fontSize = 10.sp,
                                                                            color = if (topic.isCompleted) BankerEmerald else c.textSecondary
                                                                        )
                                                                    }
                                                                    IconButton(
                                                                        onClick = {
                                                                            viewModel.startFocusForSyllabusItem(unit.id, chapter.id, topic.id, topic.title, subj)
                                                                            Toast.makeText(context, "Timer running: ${topic.title}", Toast.LENGTH_SHORT).show()
                                                                        },
                                                                        modifier = Modifier.size(24.dp)
                                                                    ) { Icon(Icons.Default.PlayArrow, contentDescription = "Focus Topic", tint = BankerEmerald, modifier = Modifier.size(16.dp)) }
                                                                    IconButton(
                                                                        onClick = {
                                                                            optionsMenuTarget = Triple(unit.id, chapter.id, topic.id)
                                                                            optionsMenuTitle = topic.title
                                                                        },
                                                                        modifier = Modifier.size(24.dp)
                                                                    ) { Icon(Icons.Default.MoreVert, contentDescription = "Topic Options", tint = c.textSecondary, modifier = Modifier.size(15.dp)) }
                                                                }
                                                            }
                                                            TextButton(
                                                                onClick = {
                                                                    addDialogMode = "TOPIC"
                                                                    addTargetUnitId = unit.id
                                                                    addTargetChapterId = chapter.id
                                                                    addTitleInput = ""
                                                                },
                                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                                modifier = Modifier.padding(start = 18.dp)
                                                            ) { Text("+ Add New Topic", fontSize = 11.5.sp, color = c.accent, fontWeight = FontWeight.SemiBold) }
                                                        }
                                                    }
                                                }
                                            }
                                            TextButton(
                                                onClick = {
                                                    addDialogMode = "CHAPTER"
                                                    addTargetUnitId = unit.id
                                                    addTitleInput = ""
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                modifier = Modifier.padding(start = 12.dp)
                                            ) { Text("+ Add New Chapter", fontSize = 11.5.sp, color = BankerEmerald, fontWeight = FontWeight.SemiBold) }
                                        }
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    addDialogMode = "UNIT"
                                    addTargetSubject = subj
                                    addTitleInput = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("+ Add New Unit to ${subj.shortLabel}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
            }
        }

        // Mini Active Syllabus Timer Bar pinned at bottom when a topic/chapter/unit timer is active
        state.activeSyllabusTarget?.let { activeTarget ->
            Surface(
                color = c.surfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, BankerEmerald),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTimerTab() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(activeTarget.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                        Text(
                            "${activeTarget.subject.shortLabel} · ${formatHhMmSs(state.timerSeconds)}",
                            fontSize = 12.sp,
                            color = BankerGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.toggleTimerRunning() }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = if (state.isTimerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Pause/Resume",
                                tint = BankerEmerald
                            )
                        }
                        IconButton(onClick = { viewModel.setFlipClockFullscreen(true) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Fullscreen, contentDescription = "Flip Clock", tint = BankerGold)
                        }
                        IconButton(onClick = { viewModel.clearActiveSyllabusTarget() }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Stop Focus", tint = BankerDanger)
                        }
                    }
                }
            }
        }
    }

    // Add Unit / Chapter / Topic / Add Below Dialog
    if (addDialogMode != null) {
        val labelTitle = when (addDialogMode) {
            "UNIT" -> "Add New Unit (${addTargetSubject.shortLabel})"
            "CHAPTER" -> "Add New Chapter"
            "TOPIC" -> "Add New Topic"
            else -> "Add Item Below"
        }
        AlertDialog(
            onDismissRequest = { addDialogMode = null },
            title = { Text(labelTitle, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = addTitleInput,
                    onValueChange = { addTitleInput = it },
                    label = { Text("Enter name (e.g., Table DI, Practice)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (addDialogMode) {
                            "UNIT" -> viewModel.addSyllabusUnit(addTargetSubject, addTitleInput)
                            "CHAPTER" -> viewModel.addSyllabusChapter(addTargetUnitId, addTitleInput)
                            "TOPIC" -> addTargetChapterId?.let { chId -> viewModel.addSyllabusTopic(addTargetUnitId, chId, addTitleInput) }
                            "BELOW" -> viewModel.addSyllabusItemBelow(addTargetUnitId, addTargetChapterId, addTargetTopicId, addTitleInput)
                        }
                        addDialogMode = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald)
                ) { Text("Add") }
            },
            dismissButton = {
                OutlinedButton(onClick = { addDialogMode = null }) { Text("Cancel") }
            }
        )
    }

    // Options Dialog (⋮): + Add Below, Edit, Delete
    optionsMenuTarget?.let { (uId, chId, tpId) ->
        AlertDialog(
            onDismissRequest = { optionsMenuTarget = null },
            title = { Text(optionsMenuTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            addTargetUnitId = uId
                            addTargetChapterId = chId
                            addTargetTopicId = tpId
                            addTitleInput = ""
                            addDialogMode = "BELOW"
                            optionsMenuTarget = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("+ Add Below") }
                    OutlinedButton(
                        onClick = {
                            editDialogTarget = Triple(uId, chId, tpId)
                            editTitleInput = optionsMenuTitle
                            optionsMenuTarget = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("✎ Edit Name") }
                    Button(
                        onClick = {
                            viewModel.deleteSyllabusItem(uId, chId, tpId)
                            optionsMenuTarget = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BankerDanger),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("🗑 Delete") }
                }
            },
            confirmButton = {
                TextButton(onClick = { optionsMenuTarget = null }) { Text("Close") }
            }
        )
    }

    // Edit Name Dialog
    editDialogTarget?.let { (uId, chId, tpId) ->
        AlertDialog(
            onDismissRequest = { editDialogTarget = null },
            title = { Text("Edit Name", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = editTitleInput,
                    onValueChange = { editTitleInput = it },
                    label = { Text("New Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.editSyllabusItem(uId, chId, tpId, editTitleInput)
                        editDialogTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald)
                ) { Text("Save") }
            },
            dismissButton = {
                OutlinedButton(onClick = { editDialogTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TimerScreen(
    state: BankerUiState,
    viewModel: BankerViewModel,
    onLaunchFloatingTimer: (Long, Boolean) -> Unit
) {
    val c = LocalBankerColors.current
    var showAddTimerDialog by remember { mutableStateOf(false) }
    var newLabel by remember { mutableStateOf("") }
    var newH by remember { mutableIntStateOf(0) }
    var newM by remember { mutableIntStateOf(15) }
    var newS by remember { mutableIntStateOf(0) }
    var newRingtone by remember { mutableStateOf("Default alarm sound") }

    // Smooth visual centiseconds when Stopwatch is running
    var stopwatchCentis by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.isTimerRunning, state.timerMode) {
        if (state.isTimerRunning && state.timerMode == TimerMode.STOPWATCH) {
            while (true) {
                delay(50L)
                stopwatchCentis = (stopwatchCentis + 5) % 100
            }
        } else {
            stopwatchCentis = 0
        }
    }

    val curH = (state.timerSeconds / 3600L).toInt()
    val curM = ((state.timerSeconds % 3600L) / 60L).toInt()
    val curS = (state.timerSeconds % 60L).toInt()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Timer & Stopwatch", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            if (state.isTimerAlarmRinging) viewModel.stopTimerAlarm()
                            else viewModel.playTimerCompletionAlarm()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            if (state.isTimerAlarmRinging) "🔇 Stop" else "🔊 Test Sound",
                            fontSize = 11.5.sp,
                            color = if (state.isTimerAlarmRinging) BankerDanger else BankerEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = { viewModel.setFlipClockFullscreen(true) }) {
                        Icon(Icons.Default.Fullscreen, contentDescription = "Full-Screen Flip Clock", tint = BankerGold)
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = state.timerMode == TimerMode.POMODORO_25,
                    onClick = { viewModel.setTimerMode(TimerMode.POMODORO_25) },
                    label = { Text("Timer") }
                )
                FilterChip(
                    selected = state.timerMode == TimerMode.STOPWATCH,
                    onClick = { viewModel.setTimerMode(TimerMode.STOPWATCH) },
                    label = { Text("Stopwatch") }
                )
            }
        }

        if (state.activeSyllabusTarget != null || state.selectedTimerLabel.isNotBlank()) {
            item {
                Text(
                    text = state.activeSyllabusTarget?.let { "🎯 Focusing: ${it.subject.shortLabel} · ${it.title}" }
                        ?: "⏱ ${state.selectedTimerLabel}",
                    fontSize = 12.5.sp,
                    color = c.accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Main Dial (Timer HH:MM:SS or Stopwatch MM:SS.cc)
        item {
            val maxSec = if (state.timerMode == TimerMode.POMODORO_25) {
                state.selectedTimerInitialSeconds.coerceAtLeast(60L).toFloat()
            } else 3600f
            val progress = (state.timerSeconds.toFloat() / maxSec).coerceIn(0.02f, 1f)
            val dialText = if (state.timerMode == TimerMode.STOPWATCH) {
                String.format("%02d:%02d.%02d", state.timerSeconds / 60L, state.timerSeconds % 60L, stopwatchCentis)
            } else {
                formatHhMmSs(state.timerSeconds)
            }
            OpalFocusTimerRing(
                timeText = dialText,
                progressFraction = progress,
                isRunning = state.isTimerRunning
            )
        }

        // Interactive HH : MM : SS Wheel/Stepper Picker when Timer is not running
        if (state.timerMode == TimerMode.POMODORO_25 && !state.isTimerRunning) {
            item {
                OpalCard {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Set Duration (HH : MM : SS)", fontSize = 12.sp, color = c.textSecondary, fontWeight = FontWeight.SemiBold)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TimerWheelColumn(
                                label = "Hours",
                                value = curH,
                                onUp = { viewModel.setCustomTimerDuration((curH + 1) % 24, curM, curS, state.selectedTimerLabel) },
                                onDown = { viewModel.setCustomTimerDuration((curH + 23) % 24, curM, curS, state.selectedTimerLabel) }
                            )
                            Text(":", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
                            TimerWheelColumn(
                                label = "Min",
                                value = curM,
                                onUp = { viewModel.setCustomTimerDuration(curH, (curM + 1) % 60, curS, state.selectedTimerLabel) },
                                onDown = { viewModel.setCustomTimerDuration(curH, (curM + 59) % 60, curS, state.selectedTimerLabel) }
                            )
                            Text(":", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = c.textSecondary)
                            TimerWheelColumn(
                                label = "Sec",
                                value = curS,
                                onUp = { viewModel.setCustomTimerDuration(curH, curM, (curS + 5) % 60, state.selectedTimerLabel) },
                                onDown = { viewModel.setCustomTimerDuration(curH, curM, (curS + 55) % 60, state.selectedTimerLabel) }
                            )
                        }
                    }
                }
            }
        }

        if (state.isTimerAlarmRinging) {
            item {
                Button(
                    onClick = { viewModel.stopTimerAlarm() },
                    colors = ButtonDefaults.buttonColors(containerColor = BankerDanger),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.NotificationsOff, contentDescription = "Stop Alarm", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Time's Up! Tap to Stop Alarm", fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { viewModel.toggleTimerRunning() },
                    colors = ButtonDefaults.buttonColors(containerColor = if (state.isTimerRunning) BankerGold else BankerEmerald),
                    modifier = Modifier.weight(1f)
                ) { Text(if (state.isTimerRunning) "⏸ Pause" else "▶ Start", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { viewModel.completeTimerSession() },
                    modifier = Modifier.weight(1f)
                ) { Text("Complete & Reset") }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onLaunchFloatingTimer(state.timerSeconds, state.timerMode == TimerMode.POMODORO_25) },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                    modifier = Modifier.weight(1.3f)
                ) { Text("Floating Bubble (Min/Max)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                OutlinedButton(
                    onClick = { viewModel.setFlipClockFullscreen(true) },
                    modifier = Modifier.weight(1f)
                ) { Text("⛶ Flip Clock", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
        }

        // Frequently Used Timers + "+ Add" Custom Timer
        if (state.timerMode == TimerMode.POMODORO_25) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Frequently Used Timers", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    TextButton(onClick = {
                        newLabel = ""
                        newH = 0; newM = 15; newS = 0
                        newRingtone = "Default alarm sound"
                        showAddTimerDialog = true
                    }) { Text("+ Add", fontWeight = FontWeight.Bold, color = BankerEmerald) }
                }
            }
            items(state.customTimers, key = { it.id }) { preset ->
                Surface(
                    color = c.surfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (state.selectedTimerLabel == preset.label && state.selectedTimerInitialSeconds == preset.durationSeconds) BankerEmerald else c.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.selectCustomTimerPreset(preset) }
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(preset.label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(preset.ringtoneLabel, fontSize = 11.sp, color = c.textSecondary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                formatHhMmSs(preset.durationSeconds),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = c.accent
                            )
                            IconButton(
                                onClick = { viewModel.deleteCustomTimerPreset(preset.id) },
                                modifier = Modifier.size(28.dp)
                            ) { Icon(Icons.Default.Delete, contentDescription = "Delete preset", tint = BankerDanger, modifier = Modifier.size(16.dp)) }
                        }
                    }
                }
            }
        }
    }

    // "+ Add" Custom Timer Dialog (HH:MM:SS + Label + Ringtone)
    if (showAddTimerDialog) {
        AlertDialog(
            onDismissRequest = { showAddTimerDialog = false },
            title = { Text("Add Timer Preset", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        TimerWheelColumn("H", newH, onUp = { newH = (newH + 1) % 24 }, onDown = { newH = (newH + 23) % 24 })
                        Text(":", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        TimerWheelColumn("M", newM, onUp = { newM = (newM + 1) % 60 }, onDown = { newM = (newM + 59) % 60 })
                        Text(":", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        TimerWheelColumn("S", newS, onUp = { newS = (newS + 5) % 60 }, onDown = { newS = (newS + 55) % 60 })
                    }
                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it },
                        label = { Text("Label (e.g., speed math, 1 session)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Ringtone", fontSize = 11.5.sp, color = c.textSecondary, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Default alarm sound", "Gentle Chime", "Exam Bell").forEach { rt ->
                            FilterChip(selected = newRingtone == rt, onClick = { newRingtone = rt }, label = { Text(rt, fontSize = 11.sp) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addCustomTimerPreset(newLabel, newH, newM, newS, newRingtone)
                        showAddTimerDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald)
                ) { Text("Save Timer") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAddTimerDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TimerWheelColumn(label: String, value: Int, onUp: () -> Unit, onDown: () -> Unit) {
    val c = LocalBankerColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 10.5.sp, color = c.textSecondary)
        IconButton(onClick = onUp, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Increase $label", tint = c.accent)
        }
        Surface(
            color = c.sunk,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, c.border)
        ) {
            Text(
                String.format("%02d", value),
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
        IconButton(onClick = onDown, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Decrease $label", tint = c.accent)
        }
    }
}

@Composable
private fun FullScreenFlipClockOverlay(
    state: BankerUiState,
    viewModel: BankerViewModel
) {
    val h = (state.timerSeconds / 3600L).toInt()
    val m = ((state.timerSeconds % 3600L) / 60L).toInt()
    val s = (state.timerSeconds % 60L).toInt()
    val title = state.activeSyllabusTarget?.title ?: state.selectedTimerLabel

    Surface(
        color = androidx.compose.ui.graphics.Color(0xFF0A0A0D),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title.ifBlank { "Focus Session" },
                    color = BankerGold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                IconButton(onClick = { viewModel.setFlipClockFullscreen(false) }) {
                    Icon(Icons.Default.FullscreenExit, contentDescription = "Exit Flip Clock", tint = androidx.compose.ui.graphics.Color.White)
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    if (state.timerMode == TimerMode.POMODORO_25) "REMAINING" else "ELAPSED",
                    color = androidx.compose.ui.graphics.Color(0xFF9CA3AF),
                    fontSize = 12.sp,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    FlipDigitTile(String.format("%02d", h), "HRS")
                    Text(":", color = BankerGold, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
                    FlipDigitTile(String.format("%02d", m), "MIN")
                    Text(":", color = BankerGold, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
                    FlipDigitTile(String.format("%02d", s), "SEC")
                }
                if (state.isTimerAlarmRinging) {
                    Button(
                        onClick = { viewModel.stopTimerAlarm() },
                        colors = ButtonDefaults.buttonColors(containerColor = BankerDanger)
                    ) { Text("Stop Alarm", fontWeight = FontWeight.Bold) }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Button(
                    onClick = { viewModel.toggleTimerRunning() },
                    colors = ButtonDefaults.buttonColors(containerColor = if (state.isTimerRunning) BankerGold else BankerEmerald)
                ) { Text(if (state.isTimerRunning) "⏸ Pause" else "▶ Resume", fontWeight = FontWeight.Bold) }
                OutlinedButton(onClick = { viewModel.setFlipClockFullscreen(false) }) {
                    Text("Back to App", color = androidx.compose.ui.graphics.Color.White)
                }
            }
        }
    }
}

@Composable
private fun FlipDigitTile(digits: String, unit: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
            color = androidx.compose.ui.graphics.Color(0xFF1A1B22),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, BankerGold.copy(alpha = 0.55f))
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    digits,
                    color = BankerGold,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        Text(unit, color = androidx.compose.ui.graphics.Color(0xFF9CA3AF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

/** Bug #5 & #6 Fix: Clean topic-only Spaced Revision where wrong items re-appear in Today until answered right! */
@Composable
private fun MasteryRevisionScreen(state: BankerUiState, viewModel: BankerViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableStateOf<RevisionBucket?>(RevisionBucket.DAY_2) }
    var lastFeedback by remember { mutableStateOf("") }
    var sheetSubjectFilter by remember { mutableStateOf<Subject?>(null) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Spaced Revision & Mistake Sheet", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Correct → Day 4 / 7 / 14 / 30 • Wrong → stays in Today until mastered", fontSize = 11.5.sp, color = LocalBankerColors.current.textSecondary)
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RevisionBucket.entries.forEach { bucket ->
                val count = state.revisionQueue.count { it.bucket == bucket && !it.mastered }
                FilterChip(
                    selected = selectedTab == bucket,
                    onClick = { selectedTab = bucket; lastFeedback = "" },
                    label = { Text("${bucket.shortLabel} ($count)") }
                )
            }
            FilterChip(
                selected = selectedTab == null,
                onClick = { selectedTab = null },
                label = { Text("Mistake Sheet (${state.mistakeSheet.size})") }
            )
        }

        if (selectedTab == null) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = sheetSubjectFilter == null, onClick = { sheetSubjectFilter = null }, label = { Text("All") })
                Subject.dailyQuizOrder.forEach { subj ->
                    FilterChip(selected = sheetSubjectFilter == subj, onClick = { sheetSubjectFilter = subj }, label = { Text(subj.shortLabel) })
                }
            }
            val filteredMistakes = state.mistakeSheet.filter { sheetSubjectFilter == null || it.subject == sheetSubjectFilter }
            Button(
                onClick = {
                    val exportText = buildString {
                        appendLine("BANKER PERMANENT MISTAKE SHEET — ${state.profile.aspirantName}")
                        filteredMistakes.forEachIndexed { i, m ->
                            appendLine("${i + 1}. [${m.subject.label} | ${m.dateIso} | ${m.source}] ${m.title}")
                            appendLine("   Mistake: ${m.mistakeDetail}")
                            appendLine("   Detailed Fix: ${m.correctionNote}")
                        }
                    }
                    clipboard.setText(AnnotatedString(exportText))
                    Toast.makeText(context, "Copied ${filteredMistakes.size} mistake(s)!", Toast.LENGTH_SHORT).show()
                },
                enabled = filteredMistakes.isNotEmpty()
            ) { Text("Copy Detailed Mistake Sheet") }

            if (filteredMistakes.isEmpty()) {
                OpalCard {
                    Text("No Mistakes Logged Yet", fontWeight = FontWeight.Bold, color = BankerEmerald)
                    Text("Every wrong Daily MCQ, AI Tutor question, and Mock Test note is saved here.", fontSize = 13.sp, color = LocalBankerColors.current.textSecondary)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filteredMistakes, key = { it.id }) { m ->
                        OpalCard {
                            Text("${m.subject.label} • ${m.source} • ${m.dateIso}", fontSize = 11.sp, color = BankerGold, fontWeight = FontWeight.Bold)
                            Text(m.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(m.mistakeDetail, fontSize = 12.sp, color = BankerDanger)
                            Text(m.correctionNote, fontSize = 12.sp, color = BankerEmerald)
                        }
                    }
                }
            }
        } else {
            val activeBucket = selectedTab!!
            val activeItems = state.revisionQueue.filter { it.bucket == activeBucket && !it.mastered }

            if (lastFeedback.isNotBlank()) {
                val isErr = lastFeedback.startsWith("❌")
                Surface(
                    color = (if (isErr) BankerDanger else BankerEmerald).copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, (if (isErr) BankerDanger else BankerEmerald).copy(alpha = 0.35f))
                ) {
                    Text(lastFeedback, modifier = Modifier.padding(10.dp), fontSize = 12.5.sp)
                }
            }

            if (activeItems.isEmpty()) {
                OpalCard {
                    Text("${activeBucket.label} Queue Clear!", fontWeight = FontWeight.Bold, color = BankerEmerald)
                    Text("Only real topic-based missed questions appear here. Correct answers promote to Day 4 → Day 7 → Day 14 → Day 30.", fontSize = 13.sp, color = LocalBankerColors.current.textSecondary)
                }
            } else {
                val current = activeItems.first()
                OpalCard {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${current.question.subject.label} • ${activeBucket.label} • Due: ${current.nextReviewDateIso}", fontSize = 12.sp, color = BankerGold, fontWeight = FontWeight.Bold)
                        Text("Remaining: ${activeItems.size} • Past misses: ${current.wrongAttempts}", fontSize = 11.5.sp, color = LocalBankerColors.current.textSecondary)
                        Text(current.question.question, fontWeight = FontWeight.Medium)
                        current.question.options.forEachIndexed { idx, opt ->
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    lastFeedback = viewModel.attemptRevisionItem(current, idx)
                                }
                            ) { Text(opt, modifier = Modifier.padding(12.dp)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiMoodMockProfileScreen(state: BankerUiState, viewModel: BankerViewModel, onInstallDownloadedApk: (File) -> Unit) {
    val context = LocalContext.current
    val c = LocalBankerColors.current

    // Feature #3: AI Tutor Auto Question Generator state
    var materialType by remember { mutableStateOf("File") }
    var materialSubject by remember { mutableStateOf(Subject.QUANT) }
    var materialLinkInput by remember { mutableStateOf("") }
    var materialFileName by remember { mutableStateOf("") }
    var materialFileUri by remember { mutableStateOf<Uri?>(null) }
    var quizCount by remember { mutableIntStateOf(5) }
    var quizDifficulty by remember { mutableStateOf(QuizDifficulty.MEDIUM) }
    var quizType by remember { mutableStateOf(QuizQuestionType.MCQ) }
    var quizOutputLang by remember { mutableStateOf("Auto") }
    var quizPromptSettings by remember { mutableStateOf("") }
    var showPromptSettings by remember { mutableStateOf(false) }
    var textAnswerInput by remember { mutableStateOf("") }
    var reviewFilterTab by remember { mutableStateOf("All") }
    var expandInsights by remember { mutableStateOf(false) }
    var selectedHistoryRecord by remember { mutableStateOf<SavedAiQuizRecord?>(null) }
    var showMoreQuestionsDialog by remember { mutableStateOf(false) }
    var showSubmitConfirmDialog by remember { mutableStateOf(false) }
    var promptDraftInput by remember { mutableStateOf("") }
    var moreFocusAreas by remember { mutableStateOf(false) }
    var moreCount by remember { mutableIntStateOf(10) }
    var moreDifficulty by remember { mutableStateOf(QuizDifficulty.MEDIUM) }
    val speakAloud = rememberBankerTts()
    var fcSessionKnown by remember { mutableIntStateOf(0) }
    var fcSessionReview by remember { mutableIntStateOf(0) }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val (name, _) = inspectUriMetadata(context, uri)
            materialFileName = name
            materialFileUri = uri
        }
    }

    // Feature #4: AI Flashcard Maker state
    var fcModeStudy by remember { mutableStateOf(false) }
    var fcCount by remember { mutableIntStateOf(10) }
    var fcDifficulty by remember { mutableStateOf(QuizDifficulty.MEDIUM) }
    var fcLanguage by remember { mutableStateOf("English") }
    var fcCardStyle by remember { mutableStateOf("Q & A") }
    var fcInputText by remember { mutableStateOf("") }
    var fcCustomPrompt by remember { mutableStateOf("") }
    var fcFileName by remember { mutableStateOf("") }
    var fcFileUri by remember { mutableStateOf<Uri?>(null) }
    var isCardFlipped by remember { mutableStateOf(false) }

    val fcPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val (name, _) = inspectUriMetadata(context, uri)
            fcFileName = name
            fcFileUri = uri
        }
    }

    // Bug #8: Mock Test AI Coach state
    var selectedPortal by remember { mutableStateOf(MockPortal.OLIVEBOARD) }
    var selectedMockSubject by remember { mutableStateOf(Subject.QUANT) }
    var mockTitle by remember { mutableStateOf("") }
    var mockNotes by remember { mutableStateOf("") }
    var attachedMediaName by remember { mutableStateOf("") }
    var attachedMediaMeta by remember { mutableStateOf("") }
    var attachedMediaUri by remember { mutableStateOf<Uri?>(null) }
    var totalQsInput by remember { mutableStateOf("") }
    var attemptedQsInput by remember { mutableStateOf("") }
    var correctQsInput by remember { mutableStateOf("") }
    var wrongQsInput by remember { mutableStateOf("") }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val (name, meta) = inspectUriMetadata(context, uri)
            attachedMediaName = name
            attachedMediaMeta = meta
            attachedMediaUri = uri
        }
    }

    // Bug #9: Mood Journal (clears automatically at end of day)
    var selectedMood by remember { mutableStateOf(MoodType.MOTIVATED) }
    var journalText by remember { mutableStateOf("") }

    // Profile
    var nameInput by remember(state.profile.aspirantName) { mutableStateOf(state.profile.aspirantName) }
    var examInput by remember(state.profile.targetExam) { mutableStateOf(state.profile.targetExam) }
    var apiKeyInput by remember(state.profile.geminiApiKey) { mutableStateOf(state.profile.geminiApiKey) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Feature #3 + Feature #2 (Refresh): AI Tutor — Auto Question Generator
        item {
            OpalCard(glowAccent = c.accent) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("AI Tutor · Auto Quiz Generator", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        IconButton(
                            onClick = {
                                materialLinkInput = ""
                                materialFileName = ""
                                materialFileUri = null
                                textAnswerInput = ""
                                viewModel.clearStudyMaterialSession()
                                Toast.makeText(context, "AI Tutor refreshed", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(32.dp)
                        ) { Icon(Icons.Default.Refresh, contentDescription = "Refresh AI Tutor", tint = c.accent, modifier = Modifier.size(18.dp)) }
                    }
                    Text("Upload File (max 100 MB), enter any Topic/Notes, Article Link, or YouTube URL to generate unique exam quizzes.", fontSize = 12.sp, color = c.textSecondary)

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("File", "Text", "Article Link", "YouTube").forEach { kind ->
                            FilterChip(selected = materialType == kind, onClick = { materialType = kind }, label = { Text(kind, fontSize = 12.sp) })
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Subject.dailyQuizOrder.forEach { subj ->
                            FilterChip(selected = materialSubject == subj, onClick = { materialSubject = subj }, label = { Text(subj.shortLabel, fontSize = 11.5.sp) })
                        }
                    }

                    val notesClipboard = LocalClipboardManager.current
                    if (materialType == "File") {
                        OutlinedButton(
                            onClick = { docPicker.launch(arrayOf("application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "text/plain", "*/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (materialFileName.isBlank()) "Upload PDF / PPT / Word / Image (Max 100 MB)" else "Attached: $materialFileName") }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val wordCount = remember(materialLinkInput) {
                            materialLinkInput.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
                        }
                        Text(
                            text = if (materialLinkInput.isBlank()) {
                                when (materialType) { "Text" -> "Type a topic (e.g., Indian CMs) or paste notes"; "Article Link" -> "Paste public article URL"; "YouTube" -> "Paste YouTube video URL"; else -> "Optional focus prompt for attached file" }
                            } else "$wordCount words · ${materialLinkInput.length} chars",
                            fontSize = 11.sp,
                            color = c.textSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(
                                onClick = {
                                    val clip = notesClipboard.getText()?.text.orEmpty()
                                    if (clip.isNotBlank()) {
                                        materialLinkInput = clip
                                        Toast.makeText(context, "Pasted ${clip.length} characters", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) { Text("Paste", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
                            if (materialLinkInput.isNotBlank()) {
                                TextButton(
                                    onClick = { materialLinkInput = "" },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) { Text("Clear", fontSize = 11.5.sp, color = BankerDanger) }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = materialLinkInput,
                        onValueChange = { materialLinkInput = it },
                        label = {
                            Text(
                                when (materialType) {
                                    "YouTube" -> "Paste YouTube video URL & optional topic"
                                    "Article Link" -> "Paste web article URL (https://...)"
                                    "Text" -> "Ask any topic (e.g., Make a quiz of CM names in India) or paste notes"
                                    else -> "Focus instruction for attached file (e.g., idioms section)"
                                }
                            )
                        },
                        minLines = if (materialType == "Text") 4 else 2,
                        maxLines = if (materialType == "Text") 8 else 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        "Section: ${materialSubject.shortLabel} (logged for mistakes & accuracy) · $quizCount Qs · ${quizDifficulty.label}",
                        fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5, 10, 15, 20, 25, 30, 35, 40, 45, 50).forEach { n ->
                            FilterChip(selected = quizCount == n, onClick = { quizCount = n }, label = { Text("$n Qs", fontSize = 11.sp) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuizDifficulty.entries.forEach { d ->
                            FilterChip(selected = quizDifficulty == d, onClick = { quizDifficulty = d }, label = { Text(d.label, fontSize = 11.sp) })
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuizQuestionType.entries.forEach { t ->
                            FilterChip(selected = quizType == t, onClick = { quizType = t }, label = { Text(t.label, fontSize = 11.sp) })
                        }
                    }
                    // Prompt Settings button (Language selector intentionally omitted per user preference)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = quizPromptSettings.isNotBlank(),
                            onClick = {
                                promptDraftInput = quizPromptSettings
                                showPromptSettings = true
                            },
                            label = {
                                Text(
                                    if (quizPromptSettings.isBlank()) "⚙ Prompt Settings" else "⚙ Prompt Settings (Active)",
                                    fontSize = 11.5.sp
                                )
                            }
                        )
                        if (quizPromptSettings.isNotBlank()) {
                            TextButton(
                                onClick = { quizPromptSettings = "" },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) { Text("Clear", fontSize = 11.sp, color = BankerDanger) }
                        }
                    }

                    if (state.materialError.isNotBlank()) {
                        Text(state.materialError, color = BankerDanger, fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            textAnswerInput = ""
                            reviewFilterTab = "All"
                            expandInsights = false
                            val effectiveUri = if (materialType == "File") materialFileUri else null
                            val effectiveLabel = when (materialType) {
                                "File" -> materialFileName.ifBlank { "Uploaded File" }
                                "Text" -> materialLinkInput.trim().take(42).ifBlank { "Custom Topic Quiz" }
                                "Article Link" -> "Article Quiz"
                                else -> "YouTube Quiz"
                            }
                            viewModel.analyzeStudyMaterial(
                                subject = materialSubject,
                                sourceLabel = effectiveLabel,
                                sourceType = materialType,
                                linkOrNotes = materialLinkInput,
                                fileUri = effectiveUri,
                                questionCount = quizCount,
                                difficulty = quizDifficulty,
                                questionType = quizType,
                                outputLanguage = quizOutputLang,
                                customPrompt = quizPromptSettings
                            )
                        },
                        enabled = !state.isAnalyzingMaterial,
                        colors = ButtonDefaults.buttonColors(containerColor = c.emerald),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (state.isAnalyzingMaterial) "Generating Quiz... (${state.materialGenProgress}%)"
                            else "Generate $quizCount ${quizType.label}"
                        )
                    }
                    // Bug #1 Fix: Live Generation Progress Bar (7% -> 100%)
                    if (state.isAnalyzingMaterial) {
                        LinearProgressIndicator(
                            progress = { (state.materialGenProgress / 100f).coerceIn(0.05f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = c.emerald
                        )
                    }

                    // Video 00:00-00:13: Saved Quiz History Carousel
                    if (state.savedAiQuizzes.isNotEmpty()) {
                        Text("Recent AI Quizzes (${state.savedAiQuizzes.size})", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = c.textSecondary)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.savedAiQuizzes.forEach { rec ->
                                Surface(
                                    color = c.sunk,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, c.border),
                                    modifier = Modifier
                                        .width(195.dp)
                                        .clickable { selectedHistoryRecord = rec }
                                ) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(rec.title, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 2)
                                        Text(
                                            "${rec.subject.shortLabel} · Latest accuracy: ${rec.latestAccuracyPct}%",
                                            fontSize = 11.5.sp,
                                            color = c.accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val recDur = rec.latestDurationSeconds.takeIf { it > 0L } ?: rec.attemptHistory.firstOrNull()?.durationSeconds ?: 0L
                                            Text("${rec.dateLabel} · ⏱ ${formatMmSs(recDur)}", fontSize = 10.5.sp, color = c.textSecondary)
                                            IconButton(
                                                onClick = { viewModel.deleteSavedQuiz(rec.id) },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete quiz", tint = BankerDanger, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    state.studyMaterialSession?.let { session ->
                        HorizontalDivider(color = c.border)
                        Surface(color = c.sunk, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, c.border)) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Material Summary (${session.subject.shortLabel} · ${session.difficulty.label})", fontWeight = FontWeight.Bold, color = c.accent, fontSize = 12.5.sp)
                                Text(session.simpleSummary, fontSize = 12.sp, lineHeight = 17.sp)
                            }
                        }

                        if (!session.isStarted && !session.isSubmitted) {
                            // Bug #2 Fix: Explicit Start Quiz Gate before timer begins
                            Surface(color = c.surfaceElevated, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, c.emerald.copy(alpha = 0.5f))) {
                                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${session.questions.size} ${session.questionType.label} Ready (${session.subject.shortLabel})", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("Timer stays at 00:00 sec until you tap Start Quiz.", fontSize = 11.5.sp, color = c.textSecondary)
                                    Button(
                                        onClick = { viewModel.startMaterialQuiz() },
                                        colors = ButtonDefaults.buttonColors(containerColor = c.emerald),
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("▶ Start Quiz", fontWeight = FontWeight.Bold) }
                                }
                            }
                        } else if (session.isSubmitted) {
                            // Feature #2 + Video 00:14-01:08: Full Post-Submit Overall Report, Learning Insights & Filterable My Test
                            val totalQs = session.questions.size.coerceAtLeast(1)
                            val correctCount = session.questions.count { session.attempts[it.id]?.isCorrect == true }
                            val incorrectCount = session.questions.count { val a = session.attempts[it.id]; a != null && !a.isCorrect }
                            val unansweredCount = session.questions.count { !session.attempts.containsKey(it.id) }
                            val accPct = ((correctCount * 100.0) / totalQs).toInt()

                            Surface(color = c.surfaceElevated, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, c.emerald.copy(alpha = 0.45f))) {
                                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                if (accPct >= 75) "👋 Great job! Strong grip on this material."
                                                else "💪 Good effort! Review your weak spots below.",
                                                fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = c.textPrimary
                                            )
                                            Text(
                                                "${session.subject.shortLabel} · Time: ${formatMmSs(session.totalElapsedSeconds)}",
                                                fontSize = 11.5.sp, color = c.textSecondary
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("$correctCount/${session.questions.size}", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = c.emerald)
                                            Text("Accuracy $accPct%", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = c.accent)
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { textAnswerInput = ""; viewModel.retakeActiveMaterialQuiz() },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("↻ Retake Quiz", fontSize = 12.sp) }
                                        Button(
                                            onClick = {
                                                moreFocusAreas = incorrectCount > 0
                                                moreCount = 10
                                                moreDifficulty = session.difficulty
                                                showMoreQuestionsDialog = true
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("+ More Question", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                    }
                                }
                            }

                            // Learning Insights Card (Strengths + Areas to Improve + Read More / Show Less)
                            Surface(color = c.sunk, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, c.border)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("✨ Learning Insights", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.accent)
                                    if (session.isLoadingInsights) {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(4.dp), color = c.accent)
                                        Text("Generating AI Strengths & Areas to Improve...", fontSize = 11.5.sp, color = c.textSecondary)
                                    } else {
                                        if (session.strengths.isNotEmpty()) {
                                            Text("Strengths", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.emerald)
                                            val showS = if (expandInsights) session.strengths else session.strengths.take(1)
                                            showS.forEachIndexed { idx, s ->
                                                Text("${idx + 1}. $s", fontSize = 12.sp, lineHeight = 17.sp)
                                            }
                                        }
                                        if (expandInsights && session.areasToImprove.isNotEmpty()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text("Areas to Improve", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = BankerGold)
                                            session.areasToImprove.forEachIndexed { idx, w ->
                                                Text("${idx + 1}. $w", fontSize = 12.sp, lineHeight = 17.sp)
                                            }
                                        }
                                        TextButton(
                                            onClick = { expandInsights = !expandInsights },
                                            modifier = Modifier.align(Alignment.CenterHorizontally)
                                        ) {
                                            Text(if (expandInsights) "Show Less ▲" else "Read More (Strengths & Areas to Improve) ▼", fontSize = 11.5.sp)
                                        }
                                    }
                                }
                            }

                            // Video 00:30-00:48: My Test Filterable Review (All / Correct / Incorrect / Unanswered)
                            Text("My Test Review", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "All" to "All (${session.questions.size})",
                                    "Correct" to "Correct ($correctCount)",
                                    "Incorrect" to "Incorrect ($incorrectCount)",
                                    "Unanswered" to "Unanswered ($unansweredCount)"
                                ).forEach { (key, lbl) ->
                                    FilterChip(selected = reviewFilterTab == key, onClick = { reviewFilterTab = key }, label = { Text(lbl, fontSize = 11.sp) })
                                }
                            }

                            val filteredQs = session.questions.mapIndexed { idx, q -> idx to q }.filter { (_, q) ->
                                val a = session.attempts[q.id]
                                when (reviewFilterTab) {
                                    "Correct" -> a?.isCorrect == true
                                    "Incorrect" -> a != null && !a.isCorrect
                                    "Unanswered" -> a == null
                                    else -> true
                                }
                            }
                            if (filteredQs.isEmpty()) {
                                Text("No questions in '$reviewFilterTab'.", fontSize = 12.sp, color = c.textSecondary)
                            } else {
                                filteredQs.forEach { (origIdx, rq) ->
                                    val a = session.attempts[rq.id]
                                    Surface(color = c.sunk, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, c.border)) {
                                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    if (rq.passage.isNotBlank() || rq.sourcePageNumber > 0) {
                                                        GuidelyPassageAndChartCard(
                                                            passage = rq.passage,
                                                            sourceFileUriString = session.sourceFileUriString,
                                                            sourcePageNumber = rq.sourcePageNumber,
                                                            hasVisualChart = rq.hasVisualChart
                                                        )
                                                    }
                                                    Text("${origIdx + 1}. ${rq.question}", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                                }
                                                IconButton(onClick = { speakAloud(buildTtsQuestionWithOptions(rq)) }, modifier = Modifier.size(28.dp)) {
                                                    Icon(Icons.Default.VolumeUp, contentDescription = "Read Aloud", tint = c.accent, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                            if (rq.options.isNotEmpty()) {
                                                rq.options.forEachIndexed { oIdx, optText ->
                                                    val isRight = oIdx == rq.correctIndex
                                                    val isUserWrong = a != null && a.selectedOption == oIdx && !isRight
                                                    val bgCol = when {
                                                        isRight -> BankerEmerald.copy(alpha = 0.18f)
                                                        isUserWrong -> BankerDanger.copy(alpha = 0.18f)
                                                        else -> c.surfaceElevated
                                                    }
                                                    val borderCol = when {
                                                        isRight -> BankerEmerald
                                                        isUserWrong -> BankerDanger
                                                        else -> c.border
                                                    }
                                                    Surface(color = bgCol, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, borderCol)) {
                                                        Column(Modifier.fillMaxWidth().padding(8.dp)) {
                                                            Text("${('A' + oIdx)}. $optText", fontSize = 12.sp, fontWeight = if (isRight || isUserWrong) FontWeight.Bold else FontWeight.Normal)
                                                            if (isRight) Text("✓ Correct answer" + if (a?.selectedOption == oIdx) " (Your answer)" else "", fontSize = 10.5.sp, color = BankerEmerald)
                                                            if (isUserWrong) Text("✕ Your answer", fontSize = 10.5.sp, color = BankerDanger)
                                                        }
                                                    }
                                                }
                                            } else {
                                                Text("Correct Answer: ${rq.expectedTextAnswer}", fontSize = 12.sp, color = BankerEmerald, fontWeight = FontWeight.Bold)
                                            }
                                            Surface(color = c.surfaceElevated, shape = RoundedCornerShape(8.dp)) {
                                                Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text("AI Analysis", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = c.accent)
                                                    Text(rq.explanation, fontSize = 11.5.sp, lineHeight = 16.sp, color = c.textSecondary)
                                                    if (session.sourceFileUriString.isNotBlank()) {
                                                        PostSubmitSolutionImageCard(
                                                            sourceFileUriString = session.sourceFileUriString,
                                                            solutionPageNumber = rq.solutionPageNumber,
                                                            fallbackQuestionPageNumber = rq.sourcePageNumber
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Active Quiz Screen (Bug #3 MM:SS sec, Feature #1 Pause & Submit, Video Speaker & Next Unanswered)
                            val q = session.questions.getOrNull(session.currentQuestionIndex)
                            if (q != null) {
                                val attempt = session.attempts[q.id]
                                val overallQuizSec = viewModel.materialSessionTotalSeconds.collectAsState().value
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text("Q${session.currentQuestionIndex + 1}/${session.questions.size} · ${session.subject.shortLabel}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("Overall: ${formatMmSs(overallQuizSec)}", fontSize = 11.sp, color = BankerEmerald, fontWeight = FontWeight.SemiBold)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Q ⏱ ", fontSize = 11.5.sp, color = c.textSecondary)
                                        FinmaRollingDigits(
                                            text = if (attempt != null) formatMmSs(attempt.durationSeconds) else formatMmSs(viewModel.materialElapsedSeconds.collectAsState().value),
                                            color = BankerGold, fontWeight = FontWeight.Bold, fontSize = 12.sp
                                        )
                                        IconButton(onClick = { speakAloud(buildTtsQuestionWithOptions(q)) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.VolumeUp, contentDescription = "Read Question", tint = c.accent, modifier = Modifier.size(17.dp))
                                        }
                                    }
                                }

                                // Pause + Submit Test + Next Unanswered Bar
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { viewModel.togglePauseMaterialQuiz() },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) { Text(if (session.isPaused) "▶ Resume" else "⏸ Pause", fontSize = 11.5.sp) }
                                    OutlinedButton(
                                        onClick = { textAnswerInput = ""; viewModel.jumpToNextUnansweredMaterialMcq() },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1.1f)
                                    ) { Text("Unanswered (${session.attempts.size}/${session.questions.size})", fontSize = 11.sp) }
                                    Button(
                                        onClick = {
                                            if (session.attempts.size < session.questions.size) showSubmitConfirmDialog = true else viewModel.submitMaterialQuiz()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = BankerGold),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Submit", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                                }

                                if (session.isPaused) {
                                    Surface(color = c.sunk, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, BankerGold)) {
                                        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("⏸ Quiz Paused", fontWeight = FontWeight.Bold, color = BankerGold)
                                            Text("Timer is frozen. Tap Resume whenever you're ready.", fontSize = 12.sp, color = c.textSecondary)
                                        }
                                    }
                                } else {
                                    GuidelyPassageAndChartCard(
                                        passage = q.passage,
                                        sourceFileUriString = session.sourceFileUriString,
                                        sourcePageNumber = q.sourcePageNumber,
                                        hasVisualChart = q.hasVisualChart
                                    )
                                    Text(q.question, fontWeight = FontWeight.Medium, fontSize = 13.5.sp)

                                    if (q.questionType == QuizQuestionType.MCQ || q.questionType == QuizQuestionType.TRUE_FALSE) {
                                        q.options.forEachIndexed { idx, opt ->
                                            BrilliantSpringMcqOption(
                                                optionIndex = idx,
                                                optionText = opt,
                                                chosenIndex = attempt?.selectedOption,
                                                correctIndex = q.correctIndex,
                                                onSelect = { viewModel.answerMaterialMcq(q, idx) }
                                            )
                                        }
                                    } else {
                                        OutlinedTextField(
                                            value = textAnswerInput,
                                            onValueChange = { textAnswerInput = it },
                                            label = { Text("Type your answer") },
                                            enabled = attempt == null,
                                            modifier = Modifier.fillMaxWidth(),
                                            singleLine = true
                                        )
                                        if (attempt == null) {
                                            Button(onClick = { viewModel.answerMaterialTextQuestion(q, textAnswerInput) }) {
                                                Text("Check Answer")
                                            }
                                        }
                                    }

                                    if (state.materialFeedback.isNotBlank()) {
                                        Surface(color = c.sunk, shape = RoundedCornerShape(8.dp)) {
                                            Text(state.materialFeedback, modifier = Modifier.padding(10.dp), fontSize = 12.sp, color = c.accent)
                                        }
                                    }

                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (session.currentQuestionIndex > 0) {
                                            OutlinedButton(onClick = { textAnswerInput = ""; viewModel.prevMaterialMcq() }, modifier = Modifier.weight(1f)) {
                                                Text("← Prev")
                                            }
                                        }
                                        if (session.currentQuestionIndex < session.questions.lastIndex) {
                                            Button(onClick = { textAnswerInput = ""; viewModel.nextMaterialMcq() }, modifier = Modifier.weight(1f)) {
                                                Text("Next →")
                                            }
                                        } else {
                                            Button(
                                                onClick = {
                                                    if (session.attempts.size < session.questions.size) showSubmitConfirmDialog = true else viewModel.submitMaterialQuiz()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = c.emerald),
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Submit & View Report ✓", fontWeight = FontWeight.Bold) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Feature #4 + Feature #2 (Refresh): AI Flashcard Maker (4 Fixed Decks + Flip Study Mode + Spaced Repetition)
        item {
            val todayIso = state.todayIso()
            val deckCards = state.flashcards.filter { it.deck == state.selectedFlashcardDeck }
            val dueCards = deckCards.filter { it.nextReviewDateIso <= todayIso }.ifEmpty { deckCards }
            val activeCard = dueCards.firstOrNull()

            OpalCard(glowAccent = c.emerald) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("AI Flashcard Maker (Active Recall)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        IconButton(
                            onClick = {
                                fcInputText = ""
                                fcCustomPrompt = ""
                                fcFileName = ""
                                fcFileUri = null
                                isCardFlipped = false
                                viewModel.refreshFlashcardSection()
                                Toast.makeText(context, "Flashcard Maker refreshed", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(32.dp)
                        ) { Icon(Icons.Default.Refresh, contentDescription = "Refresh Flashcards", tint = c.emerald, modifier = Modifier.size(18.dp)) }
                    }

                    // 4 Fixed Decks Only
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FlashcardDeckType.entries.forEach { deck ->
                            val cnt = state.flashcards.count { it.deck == deck }
                            FilterChip(
                                selected = state.selectedFlashcardDeck == deck,
                                onClick = { isCardFlipped = false; viewModel.selectFlashcardDeck(deck) },
                                label = { Text("${deck.shortLabel} ($cnt)", fontSize = 11.5.sp) }
                            )
                        }
                    }
                    Text(state.selectedFlashcardDeck.subtitle, fontSize = 11.5.sp, color = c.textSecondary)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !fcModeStudy, onClick = { fcModeStudy = false }, label = { Text("Create Cards") })
                        FilterChip(selected = fcModeStudy, onClick = { fcModeStudy = true; isCardFlipped = false }, label = { Text("Study Mode (${dueCards.size} due)") })
                    }

                    if (!fcModeStudy) {
                        OutlinedButton(
                            onClick = { fcPicker.launch(arrayOf("application/pdf", "image/*", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/vnd.openxmlformats-officedocument.presentationml.presentation", "*/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (fcFileName.isBlank()) "Attach PDF / PPT / Word / Handwritten Photo" else "Attached: $fcFileName") }

                        OutlinedTextField(
                            value = fcInputText,
                            onValueChange = { fcInputText = it },
                            label = { Text("YouTube link, topic (e.g., Seating Arrangement Rules), or paste notes") },
                            minLines = 2,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(10, 20, 30, 50).forEach { n ->
                                FilterChip(selected = fcCount == n, onClick = { fcCount = n }, label = { Text("$n", fontSize = 11.sp) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuizDifficulty.entries.forEach { d ->
                                FilterChip(selected = fcDifficulty == d, onClick = { fcDifficulty = d }, label = { Text(d.label, fontSize = 11.sp) })
                            }
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("English", "Tamil", "Hindi", "Telugu", "Malayalam", "Kannada").forEach { lang ->
                                FilterChip(selected = fcLanguage == lang, onClick = { fcLanguage = lang }, label = { Text(lang, fontSize = 11.sp) })
                            }
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Q & A", "Word - Meaning", "Formula", "Concept", "GA").forEach { style ->
                                FilterChip(selected = fcCardStyle == style, onClick = { fcCardStyle = style }, label = { Text(style, fontSize = 11.sp) })
                            }
                        }
                        OutlinedTextField(
                            value = fcCustomPrompt,
                            onValueChange = { fcCustomPrompt = it },
                            label = { Text("Custom Prompt (e.g., Make cards only for formulas, in simple English)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        if (state.flashcardError.isNotBlank()) {
                            Text(state.flashcardError, color = BankerDanger, fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                viewModel.generateFlashcards(
                                    deck = state.selectedFlashcardDeck,
                                    sourceLabel = fcFileName,
                                    notesOrLink = fcInputText,
                                    fileUri = fcFileUri,
                                    cardCount = fcCount,
                                    difficulty = fcDifficulty,
                                    language = fcLanguage,
                                    cardStyle = fcCardStyle,
                                    customPrompt = fcCustomPrompt
                                )
                            },
                            enabled = !state.isGeneratingFlashcards,
                            colors = ButtonDefaults.buttonColors(containerColor = c.emerald),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (state.isGeneratingFlashcards) "Generating Flashcards..." else "Generate $fcCount Cards into ${state.selectedFlashcardDeck.shortLabel}") }
                    } else {
                        // Interactive Flip Study Mode + AI Analysis + Spaced Repetition
                        if (activeCard == null) {
                            Text("All cards in this deck are reviewed!", color = BankerEmerald, fontWeight = FontWeight.Bold)
                        } else {
                            Surface(
                                color = c.sunk,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.5.dp, if (isCardFlipped) BankerEmerald else c.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isCardFlipped = !isCardFlipped }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        if (isCardFlipped) "BACK · ANSWER / TRICK (tap to flip)" else "FRONT · ${activeCard.cardStyle.uppercase()} (tap to flip)",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCardFlipped) BankerEmerald else c.accent
                                    )
                                    Text(
                                        text = if (isCardFlipped) activeCard.back else activeCard.front,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        color = c.textPrimary
                                    )
                                }
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { viewModel.analyzeFlashcardWithAi(activeCard) },
                                    enabled = !state.isExplainingFlashcard,
                                    modifier = Modifier.weight(1f)
                                ) { Text(if (state.isExplainingFlashcard) "Explaining..." else "✨ AI Analysis", fontSize = 12.sp) }
                                OutlinedButton(
                                    onClick = { isCardFlipped = !isCardFlipped },
                                    modifier = Modifier.weight(1f)
                                ) { Text(if (isCardFlipped) "Show Front" else "Flip Card", fontSize = 12.sp) }
                            }

                            if (state.activeFlashcardExplanation.isNotBlank()) {
                                Surface(color = c.sunk, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, c.gold.copy(alpha = 0.4f))) {
                                    Text(state.activeFlashcardExplanation, modifier = Modifier.padding(10.dp), fontSize = 12.sp, lineHeight = 18.sp)
                                }
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { isCardFlipped = false; viewModel.rateFlashcard(activeCard.id, isRight = false) },
                                    colors = ButtonDefaults.buttonColors(containerColor = BankerDanger),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Wrong (Again Now)", fontSize = 11.5.sp) }
                                Button(
                                    onClick = { isCardFlipped = false; viewModel.rateFlashcard(activeCard.id, isRight = true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Right (+1d/+3d/+7d)", fontSize = 11.5.sp) }
                            }
                        }
                    }

                    if (state.flashcardStatusBanner.isNotBlank()) {
                        Text(state.flashcardStatusBanner, fontSize = 12.sp, color = BankerEmerald, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Bug #8 + Feature #2 (Refresh): Mock Test AI Coach
        item {
            OpalCard(glowAccent = c.gold) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Mock Test AI Coach", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        IconButton(
                            onClick = {
                                mockTitle = ""
                                mockNotes = ""
                                attachedMediaName = ""
                                attachedMediaMeta = ""
                                attachedMediaUri = null
                                totalQsInput = ""
                                attemptedQsInput = ""
                                correctQsInput = ""
                                wrongQsInput = ""
                                viewModel.refreshMockSection()
                                Toast.makeText(context, "Mock Coach refreshed", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(32.dp)
                        ) { Icon(Icons.Default.Refresh, contentDescription = "Refresh Mock Coach", tint = c.gold, modifier = Modifier.size(18.dp)) }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MockPortal.entries.forEach { portal ->
                            FilterChip(selected = selectedPortal == portal, onClick = { selectedPortal = portal }, label = { Text(portal.label) })
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Subject.dailyQuizOrder.forEach { subj ->
                            FilterChip(selected = selectedMockSubject == subj, onClick = { selectedMockSubject = subj }, label = { Text(subj.shortLabel) })
                        }
                    }
                    OutlinedTextField(value = mockTitle, onValueChange = { mockTitle = it }, label = { Text("Exam Name (e.g., IBPS Clerk Prelims Mock)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { mediaPicker.launch("*/*") }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (attachedMediaName.isBlank()) "Attach Answer Key Screenshot / Screen Recording" else "Attached: $attachedMediaName ($attachedMediaMeta)")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = totalQsInput, onValueChange = { totalQsInput = it.filter(Char::isDigit) }, label = { Text("Total", fontSize = 11.sp) }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = attemptedQsInput, onValueChange = { attemptedQsInput = it.filter(Char::isDigit) }, label = { Text("Att.", fontSize = 11.sp) }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = correctQsInput, onValueChange = { correctQsInput = it.filter(Char::isDigit) }, label = { Text("Right", fontSize = 11.sp) }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = wrongQsInput, onValueChange = { wrongQsInput = it.filter(Char::isDigit) }, label = { Text("Wrong", fontSize = 11.sp) }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(value = mockNotes, onValueChange = { mockNotes = it }, label = { Text("Notes / skipped puzzle sets / time traps") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    if (state.mockValidationError.isNotBlank()) {
                        Text(state.mockValidationError, color = BankerDanger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = {
                            viewModel.analyzeMockTest(
                                portal = selectedPortal,
                                subject = selectedMockSubject,
                                examTitle = mockTitle,
                                attachmentName = attachedMediaName,
                                attachmentMeta = attachedMediaMeta,
                                notes = mockNotes,
                                attachmentUri = attachedMediaUri,
                                totalQs = totalQsInput.toIntOrNull(),
                                attemptedQs = attemptedQsInput.toIntOrNull(),
                                correctQs = correctQsInput.toIntOrNull(),
                                wrongQs = wrongQsInput.toIntOrNull()
                            )
                            mockNotes = ""
                            attachedMediaName = ""
                            attachedMediaMeta = ""
                            attachedMediaUri = null
                        },
                        enabled = !state.isAnalyzingMock,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (state.isAnalyzingMock) "Analyzing Attachment..." else "Get Detailed Coach Review & Log Mistakes") }

                    if (!state.hideMockPreview) {
                        state.mockReports.firstOrNull()?.let { report ->
                            if (report.detailedCoachFeedback.isNotBlank()) {
                                Surface(color = c.sunk, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, c.gold.copy(alpha = 0.4f))) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Coach Report · ${report.examTitle}", fontWeight = FontWeight.Bold, color = c.gold, fontSize = 13.5.sp)
                                        Text(report.detailedCoachFeedback, fontSize = 12.5.sp, lineHeight = 19.sp, color = c.textPrimary)
                                    }
                                }
                            } else if (report.openUiLang.isNotBlank()) {
                                OpenUiRenderer(openUiLang = report.openUiLang)
                            }
                        }
                    }
                }
            }
        }

        // Bug #9 (Daily Auto-Clear) + Feature #2 (Refresh): Mood Journal
        item {
            OpalCard {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Mood Journal & AI Support", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        IconButton(
                            onClick = {
                                selectedMood = MoodType.MOTIVATED
                                journalText = ""
                                viewModel.refreshMoodSection()
                                Toast.makeText(context, "Mood Journal refreshed", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(32.dp)
                        ) { Icon(Icons.Default.Refresh, contentDescription = "Refresh Mood Journal", tint = c.accent, modifier = Modifier.size(18.dp)) }
                    }
                    Column {
                        MoodType.entries.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth()) {
                                pair.forEach { mood ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f).clickable { selectedMood = mood }
                                    ) {
                                        RadioButton(selected = selectedMood == mood, onClick = { selectedMood = mood })
                                        Text("${mood.emoji} ${mood.label}", fontSize = 13.sp)
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    if (selectedMood == MoodType.OTHER) {
                        OutlinedTextField(
                            value = journalText,
                            onValueChange = { if (it.length <= 10_000) journalText = it },
                            label = { Text("Describe your feelings in detail (${journalText.length}/10,000)") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (state.moodValidationError.isNotBlank()) {
                        Text(state.moodValidationError, color = BankerDanger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Button(onClick = {
                        viewModel.submitMoodEntry(selectedMood, if (selectedMood == MoodType.OTHER) journalText else "")
                        if (selectedMood == MoodType.OTHER && journalText.isNotBlank()) journalText = ""
                    }) { Text("Get Empathetic AI Support") }

                    // Bug #9 Fix: Only show TODAY's AI reply; automatically clears on a new day!
                    if (!state.hideMoodPreview) {
                        state.moodEntries.firstOrNull { it.timestamp == state.todayIso() }?.let { latestToday ->
                            OpenUiRenderer(openUiLang = latestToday.aiResponse)
                        }
                    }
                }
            }
        }

        // Personalized User Profile, In-App Updater & Backup
        item {
            OpalCard {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Personalized Aspirant Profile", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text("Aspirant Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = examInput, onValueChange = { examInput = it }, label = { Text("Target Bank Exam (e.g., SBI PO 2027)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = apiKeyInput, onValueChange = { apiKeyInput = it }, label = { Text("Free Gemini API Key (for live PDF/Vision/Flashcard AI)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            viewModel.updateProfile(nameInput, examInput, state.profile.motivationHour, state.profile.motivationMinute, apiKeyInput)
                            Toast.makeText(context, "Profile & API key saved! ✅", Toast.LENGTH_SHORT).show()
                        }) { Text("Save Profile") }
                        OutlinedButton(onClick = {
                            viewModel.updateProfile(nameInput, examInput, state.profile.motivationHour, state.profile.motivationMinute, apiKeyInput)
                            viewModel.testGeminiApiKey(apiKeyInput)
                        }) { Text("Test API Key") }
                    }
                    if (state.profileSaveBanner.isNotBlank()) {
                        Surface(color = BankerEmerald.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, BankerEmerald)) {
                            Text(state.profileSaveBanner, color = BankerEmerald, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(10.dp))
                        }
                    }
                    HorizontalDivider()
                    val upd by viewModel.updateState.collectAsState()
                    Text("App Updates (${AppMetadata.VERSION})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.accent)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.checkForAppUpdate(silent = false) }, enabled = !upd.isChecking && !upd.isDownloading) {
                            Text(if (upd.isChecking) "Checking..." else "Check for Updates", fontSize = 12.sp)
                        }
                        val info = upd.updateInfo
                        if (info != null) {
                            Button(onClick = { viewModel.downloadLatestUpdate(onInstallDownloadedApk) }, enabled = !upd.isDownloading, colors = ButtonDefaults.buttonColors(containerColor = c.emerald)) {
                                Text(if (upd.isDownloading) "Downloading ${upd.downloadProgress}%" else "Install ${info.latestTag}", fontSize = 12.sp)
                            }
                        }
                    }
                    if (upd.isDownloading) {
                        LinearProgressIndicator(progress = { upd.downloadProgress / 100f }, modifier = Modifier.fillMaxWidth().height(6.dp), color = c.emerald)
                    }
                    if (upd.statusMessage.isNotBlank()) Text(upd.statusMessage, fontSize = 12.sp, color = c.emerald)
                    if (upd.errorMessage.isNotBlank()) Text(upd.errorMessage, fontSize = 12.sp, color = c.danger)
                    HorizontalDivider()
                    Text("Backup & Restore Study Data", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.accent)
                    val clipboardManager = LocalClipboardManager.current
                    var restoreInput by remember { mutableStateOf("") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            clipboardManager.setText(AnnotatedString(viewModel.exportStudyBackup()))
                            Toast.makeText(context, "Full study backup copied to clipboard!", Toast.LENGTH_SHORT).show()
                        }) { Text("Copy Backup JSON", fontSize = 12.sp) }
                        Button(
                            onClick = {
                                val ok = viewModel.restoreStudyBackup(restoreInput)
                                if (ok) {
                                    restoreInput = ""
                                    Toast.makeText(context, "Study data restored!", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Paste a valid Banker backup JSON first.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald)
                        ) { Text("Restore Backup", fontSize = 12.sp) }
                    }
                    OutlinedTextField(value = restoreInput, onValueChange = { restoreInput = it }, label = { Text("Paste Backup JSON to Restore") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
                    HorizontalDivider()
                    Text("${AppMetadata.APP_NAME} ${AppMetadata.VERSION} • Created by ${AppMetadata.CREATOR} (${AppMetadata.CREATION_DATE})", fontSize = 12.sp, color = c.textSecondary)
                }
            }
        }
    }

    // Video 00:12-00:13: Quiz Record Popup (Time | Score | Accuracy + View Report + Retake Quiz)
    selectedHistoryRecord?.let { rec ->
        AlertDialog(
            onDismissRequest = { selectedHistoryRecord = null },
            title = { Text("Quiz Record · ${rec.subject.shortLabel}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(rec.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Date", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = c.textSecondary)
                        Text("Score", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = c.textSecondary)
                        Text("Accuracy", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = c.textSecondary)
                        Text("Total Time", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = c.textSecondary)
                    }
                    HorizontalDivider()
                    rec.attemptHistory.take(6).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(row.dateLabel, fontSize = 11.5.sp, color = c.accent)
                            Text("${row.score}/${row.total}", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("${row.accuracyPct}%", fontSize = 11.5.sp, color = BankerEmerald, fontWeight = FontWeight.Bold)
                            Text(formatMmSs(row.durationSeconds), fontSize = 11.5.sp, color = BankerGold, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.retakeSavedQuiz(rec)
                        selectedHistoryRecord = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent)
                ) { Text("↻ Retake Quiz") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        viewModel.openSavedQuizReport(rec)
                        selectedHistoryRecord = null
                    }
                ) { Text("View Report") }
            }
        )
    }

    // Auto-close More Questions dialog once generation finishes
    LaunchedEffect(state.isGeneratingMore) {
        if (!state.isGeneratingMore && showMoreQuestionsDialog && state.studyMaterialSession?.isSubmitted == false) {
            showMoreQuestionsDialog = false
        }
    }

    // Prompt Settings Modal Dialog (Clear / Cancel / Save)
    if (showPromptSettings) {
        AlertDialog(
            onDismissRequest = { showPromptSettings = false },
            title = { Text("Prompt Settings", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Add custom instructions for the AI quiz generator (e.g., focus on recent dates, exam traps, short tricks).", fontSize = 12.sp, color = c.textSecondary)
                    OutlinedTextField(
                        value = promptDraftInput,
                        onValueChange = { promptDraftInput = it },
                        label = { Text("Custom Prompt Instructions") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (promptDraftInput.isNotBlank()) {
                        TextButton(
                            onClick = { promptDraftInput = "" },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) { Text("Clear Text", color = BankerDanger, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        quizPromptSettings = promptDraftInput.trim()
                        showPromptSettings = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald)
                ) { Text("Save") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showPromptSettings = false }) { Text("Cancel") }
            }
        )
    }

    // Confirm Submit Quiz Popup when unanswered questions remain
    if (showSubmitConfirmDialog) {
        val activeSess = state.studyMaterialSession
        val unansweredRem = if (activeSess != null) (activeSess.questions.size - activeSess.attempts.size).coerceAtLeast(0) else 0
        AlertDialog(
            onDismissRequest = { showSubmitConfirmDialog = false },
            title = { Text("Confirm Submit", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Are you sure you want to submit the quiz? You still have $unansweredRem unanswered question(s).",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirmDialog = false
                        viewModel.submitMaterialQuiz()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald)
                ) { Text("Submit") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showSubmitConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }

    // "+ More Question" Modal Dialog with Live Generating (X%) inside modal
    if (showMoreQuestionsDialog) {
        AlertDialog(
            onDismissRequest = { if (!state.isGeneratingMore) showMoreQuestionsDialog = false },
            title = { Text("Add More Questions", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Focus", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !moreFocusAreas, onClick = { if (!state.isGeneratingMore) moreFocusAreas = false }, label = { Text("All Topics", fontSize = 12.sp) })
                        FilterChip(selected = moreFocusAreas, onClick = { if (!state.isGeneratingMore) moreFocusAreas = true }, label = { Text("Areas to Improve", fontSize = 12.sp) })
                    }
                    Text("Questions", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5, 10, 15, 20).forEach { n ->
                            FilterChip(selected = moreCount == n, onClick = { if (!state.isGeneratingMore) moreCount = n }, label = { Text("$n", fontSize = 12.sp) })
                        }
                    }
                    Text("Difficulty Level", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuizDifficulty.entries.forEach { d ->
                            FilterChip(selected = moreDifficulty == d, onClick = { if (!state.isGeneratingMore) moreDifficulty = d }, label = { Text(d.label, fontSize = 12.sp) })
                        }
                    }
                    if (state.isGeneratingMore) {
                        LinearProgressIndicator(
                            progress = { (state.moreGenProgress / 100f).coerceIn(0.05f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = BankerEmerald
                        )
                        Text("Generating (${state.moreGenProgress}%)...", fontSize = 12.sp, color = BankerEmerald, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.generateMoreQuestionsForSession(
                            focusAreasToImprove = moreFocusAreas,
                            count = moreCount,
                            difficulty = moreDifficulty
                        )
                    },
                    enabled = !state.isGeneratingMore,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent)
                ) { Text(if (state.isGeneratingMore) "Generating (${state.moreGenProgress}%)" else "Generate") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showMoreQuestionsDialog = false },
                    enabled = !state.isGeneratingMore
                ) { Text("Cancel") }
            }
        )
    }
}
