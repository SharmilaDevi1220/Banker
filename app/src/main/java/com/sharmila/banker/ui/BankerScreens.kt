package com.sharmila.banker.ui

import android.content.Context
import android.graphics.BitmapFactory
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
import java.time.LocalDate

private fun formatMmSs(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return String.format("%02d:%02d sec", mins, secs)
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
            ttsHolder[0]?.speak(text.take(400), TextToSpeech.QUEUE_FLUSH, null, "banker_tts")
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
@Composable
fun BankerApp(
    viewModel: BankerViewModel,
    onLaunchFloatingTimer: (Long, Boolean) -> Unit,
    onInstallDownloadedApk: (File) -> Unit = {}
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
                BankerTab.DASHBOARD -> DashboardScreen(state, viewModel, onInstallDownloadedApk)
                BankerTab.STUDY -> SubjectStudyScreen(
                    state = state,
                    viewModel = viewModel,
                    onAllQuizzesDone = { allDonePopupStep = 1 }
                )
                BankerTab.TIMER -> TimerScreen(state, viewModel, onLaunchFloatingTimer)
                BankerTab.REVISION -> MasteryRevisionScreen(state, viewModel)
                BankerTab.AI_HUB -> AiMoodMockProfileScreen(state, viewModel, onInstallDownloadedApk)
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
private fun DashboardScreen(state: BankerUiState, viewModel: BankerViewModel, onInstallDownloadedApk: (File) -> Unit) {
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

    LazyColumn(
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
    onAllQuizzesDone: () -> Unit
) {
    val context = LocalContext.current
    val subject = state.selectedSubject
    val mcqs = remember(subject, state.mcqAttemptsByDate.keys) { state.dailyMcqsForSubject(subject) }
    val currentIdx = (state.mcqIndexBySubject[subject] ?: 0).coerceIn(0, (mcqs.lastIndex).coerceAtLeast(0))
    val currentMcq = mcqs.getOrNull(currentIdx)
    val todayAttempts = state.todayAttempts()
    val subjectAttempts = mcqs.mapNotNull { todayAttempts[it.id] }
    val correctAttempts = subjectAttempts.filter { it.isCorrect }
    val wrongAttempts = subjectAttempts.filter { !it.isCorrect }
    val correctTime = correctAttempts.sumOf { it.durationSeconds }
    val wrongTime = wrongAttempts.sumOf { it.durationSeconds }
    val quizStarted = state.startedQuizSubjects.contains(subject) || subjectAttempts.isNotEmpty()
    val nextQuizSection = Subject.nextInQuizOrder(subject)

    val subjectTopics = state.topics.filter { it.subject == subject }

    var newTopicTitle by remember { mutableStateOf("") }
    var targetDays by remember { mutableStateOf("3") }
    var delayDialogTopic by remember { mutableStateOf<StudyTopic?>(null) }
    var delayReasonInput by remember { mutableStateOf("") }
    // Bug #7: Edit Topic state
    var editDialogTopic by remember { mutableStateOf<StudyTopic?>(null) }
    var editTitleInput by remember { mutableStateOf("") }
    var editTargetDateInput by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        // Ordered tabs matching quiz flow: English -> Quant -> Reasoning -> Static GK -> Current Affairs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LocalBankerColors.current.sunk)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Subject.dailyQuizOrder.forEach { subj ->
                FilterChip(
                    selected = subj == subject,
                    onClick = { viewModel.selectSubject(subj) },
                    label = { Text(subj.shortLabel) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                OpalCard {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Today's ${subject.label} Summary (${subjectAttempts.size}/${mcqs.size} done • ${state.todayIso()})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = LocalBankerColors.current.accent
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("✅ Correct: ${correctAttempts.size} (${correctTime}s)", fontSize = 12.sp, color = BankerEmerald, fontWeight = FontWeight.SemiBold)
                            Text("❌ Wrong: ${wrongAttempts.size} (${wrongTime}s)", fontSize = 12.sp, color = BankerDanger, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (currentMcq != null) {
                item {
                    if (!quizStarted) {
                        OpalCard(glowAccent = LocalBankerColors.current.emerald) {
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Daily 5 MCQs • ${subject.label}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    "Fresh non-repeating questions for today! Timer stays paused until you tap Start Test.",
                                    fontSize = 13.sp,
                                    color = LocalBankerColors.current.textSecondary
                                )
                                Button(
                                    onClick = { viewModel.startDailyQuiz(subject) },
                                    colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Start ${subject.shortLabel} Test", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        val existingAttempt = todayAttempts[currentMcq.id]
                        val c = LocalBankerColors.current
                        OpalCard(glowAccent = c.emerald) {
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Daily 5 MCQs • ${subject.shortLabel}", fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("⏱ ", fontSize = 12.sp)
                                            FinmaRollingDigits(
                                                text = if (existingAttempt != null) formatMmSs(existingAttempt.durationSeconds) else formatMmSs(viewModel.mcqElapsedSeconds.collectAsState().value),
                                                color = BankerGold, fontWeight = FontWeight.Bold, fontSize = 12.sp
                                            )
                                        }
                                        FinmaRollingDigits(
                                            text = "Q${currentIdx + 1}/${mcqs.size}",
                                            color = BankerEmerald, fontWeight = FontWeight.Bold, fontSize = 12.sp
                                        )
                                    }
                                }
                                DuolingoMcqProgressBar(
                                    answeredCount = subjectAttempts.size,
                                    totalCount = mcqs.size,
                                    justAnsweredCorrect = state.showCelebrationBurst || (existingAttempt?.isCorrect == true)
                                )
                                Text(currentMcq.question, fontWeight = FontWeight.Medium)

                                currentMcq.options.forEachIndexed { idx, opt ->
                                    BrilliantSpringMcqOption(
                                        optionIndex = idx,
                                        optionText = opt,
                                        chosenIndex = existingAttempt?.selectedOption,
                                        correctIndex = currentMcq.correctIndex,
                                        onSelect = { viewModel.answerDailyMcq(currentMcq, idx) }
                                    )
                                }

                                DuolingoSuccessPulseBanner(visible = state.showCelebrationBurst || (existingAttempt?.isCorrect == true))

                                if (state.mcqFeedback.isNotBlank()) {
                                    Text(state.mcqFeedback, fontSize = 13.sp, color = c.accent)
                                } else if (existingAttempt != null) {
                                    Text("Saved (${formatMmSs(existingAttempt.durationSeconds)}) — ${currentMcq.explanation}", fontSize = 12.sp, color = c.textSecondary)
                                }

                                // Bug #4 Fix: Show Formula + Step-by-Step Solution for Quant (both correct & incorrect!)
                                if (existingAttempt != null && (currentMcq.formula.isNotBlank() || currentMcq.stepByStep.isNotBlank())) {
                                    Surface(
                                        color = c.sunk,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, c.gold.copy(alpha = 0.4f))
                                    ) {
                                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (currentMcq.formula.isNotBlank()) {
                                                Text("📐 Formula:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = c.gold)
                                                Text(currentMcq.formula, fontSize = 12.sp, color = c.textPrimary, fontWeight = FontWeight.SemiBold)
                                            }
                                            if (currentMcq.stepByStep.isNotBlank()) {
                                                Spacer(Modifier.height(2.dp))
                                                Text("📝 Step-by-Step Solution:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = c.emerald)
                                                Text(currentMcq.stepByStep, fontSize = 12.sp, lineHeight = 18.sp, color = c.textPrimary)
                                            }
                                        }
                                    }
                                }

                                // Bug #2 Fix: Previous + Next Question + Next Section Quiz + Done (Current Affairs Q5)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (currentIdx > 0) {
                                        OutlinedButton(
                                            onClick = { viewModel.prevMcq(subject) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("← Previous") }
                                    }
                                    if (currentIdx < mcqs.lastIndex) {
                                        Button(
                                            onClick = { viewModel.nextMcq(subject) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Next Question →") }
                                    } else if (nextQuizSection != null) {
                                        Button(
                                            onClick = { viewModel.goToNextQuizSection(subject) },
                                            colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald),
                                            modifier = Modifier.weight(1.3f)
                                        ) { Text("Next: ${nextQuizSection.shortLabel} Quiz →") }
                                    } else {
                                        Button(
                                            onClick = { onAllQuizzesDone() },
                                            colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald),
                                            modifier = Modifier.weight(1.3f)
                                        ) { Text("Done ✓ (All Quizzes)") }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Concept Learning: Add Dynamic Topic
            item {
                OpalCard {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Concept Learning · Add Topic (${subject.label})", fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = newTopicTitle,
                            onValueChange = { newTopicTitle = it },
                            label = { Text("Topic Name (e.g., Mensuration, Para Jumbles)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = targetDays,
                            onValueChange = { targetDays = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Target Days from Today") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(onClick = {
                            val days = targetDays.toLongOrNull() ?: 3L
                            val today = LocalDate.now()
                            viewModel.addDynamicTopic(subject, newTopicTitle, today.toString(), today.plusDays(days).toString())
                            newTopicTitle = ""
                        }) { Text("Add Topic") }
                    }
                }
            }

            // Bug #7 Fix: Concept Learning Topic Cards with Edit & Delete buttons
            items(subjectTopics, key = { it.id }) { topic ->
                val daysLeft = topic.daysRemaining()
                OpalCard {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(topic.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = {
                                    editDialogTopic = topic
                                    editTitleInput = topic.title
                                    editTargetDateInput = topic.targetEndDateIso
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit topic", tint = LocalBankerColors.current.accent, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    viewModel.deleteTopic(topic.id)
                                    Toast.makeText(context, "Deleted '${topic.title}'", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete topic", tint = BankerDanger, modifier = Modifier.size(18.dp))
                            }
                            Checkbox(
                                checked = topic.isCompleted,
                                onCheckedChange = { viewModel.toggleTopicComplete(topic.id) }
                            )
                        }
                        Text("Start: ${topic.startDateIso} • Target End: ${topic.targetEndDateIso}", fontSize = 12.sp, color = LocalBankerColors.current.textSecondary)
                        val mins = topic.cumulativeSeconds / 60
                        val countdownText = when {
                            topic.isCompleted -> "Completed • Total Study Time: $mins min"
                            daysLeft < 0 -> "Overdue by ${-daysLeft} day(s) • Logged: $mins min"
                            else -> "Countdown: $daysLeft day(s) left • Logged: $mins min"
                        }
                        Text(countdownText, fontSize = 13.sp, color = if (topic.isOverdue()) BankerDanger else BankerEmerald, fontWeight = FontWeight.SemiBold)
                        if (topic.isOverdue()) {
                            OutlinedButton(onClick = { delayDialogTopic = topic; delayReasonInput = topic.delayReason }) {
                                Text("Log Delay Reason & Run AI Root-Cause Analyzer")
                            }
                        }
                        if (topic.aiCorrectionPlan.isNotBlank()) {
                            OpenUiRenderer(openUiLang = topic.aiCorrectionPlan)
                        }
                    }
                }
            }
        }
    }

    if (editDialogTopic != null) {
        AlertDialog(
            onDismissRequest = { editDialogTopic = null },
            title = { Text("Edit Concept Topic") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editTitleInput, onValueChange = { editTitleInput = it }, label = { Text("Topic Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editTargetDateInput, onValueChange = { editTargetDateInput = it }, label = { Text("Target End Date (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    editDialogTopic?.let { viewModel.editTopic(it.id, editTitleInput, editTargetDateInput) }
                    editDialogTopic = null
                    Toast.makeText(context, "Topic updated!", Toast.LENGTH_SHORT).show()
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editDialogTopic = null }) { Text("Cancel") }
            }
        )
    }

    if (delayDialogTopic != null) {
        AlertDialog(
            onDismissRequest = { delayDialogTopic = null },
            title = { Text("Why was '${delayDialogTopic?.title}' delayed?") },
            text = {
                OutlinedTextField(
                    value = delayReasonInput,
                    onValueChange = { delayReasonInput = it },
                    label = { Text("Enter delay reason") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    delayDialogTopic?.let { viewModel.logDelayReasonAndAnalyze(it.id, delayReasonInput) }
                    delayDialogTopic = null
                }) { Text("Analyze Root Cause") }
            },
            dismissButton = {
                TextButton(onClick = { delayDialogTopic = null }) { Text("Cancel") }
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
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Focus Timer & Floating Bubble", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimerMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.timerMode == mode,
                    onClick = { viewModel.setTimerMode(mode) },
                    label = { Text(mode.label) }
                )
            }
        }

        val mins = state.timerSeconds / 60
        val secs = state.timerSeconds % 60
        val maxSec = if (state.timerMode == TimerMode.POMODORO_25) 1500f else 3600f
        val progress = (state.timerSeconds.toFloat() / maxSec).coerceIn(0.02f, 1f)
        OpalFocusTimerRing(
            timeText = String.format("%02d:%02d", mins, secs),
            progressFraction = progress,
            isRunning = state.isTimerRunning
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedButton(onClick = { viewModel.adjustTimerMinutes(-1) }) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease 1 min")
                Spacer(Modifier.width(4.dp))
                Text("-1 min")
            }
            OutlinedButton(onClick = { viewModel.adjustTimerMinutes(1) }) {
                Icon(Icons.Default.Add, contentDescription = "Increase 1 min")
                Spacer(Modifier.width(4.dp))
                Text("+1 min")
            }
        }

        if (state.isTimerAlarmRinging) {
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

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { viewModel.toggleTimerRunning() }) {
                Text(if (state.isTimerRunning) "Pause" else "Start")
            }
            OutlinedButton(onClick = { viewModel.completeTimerSession() }) {
                Text("Complete & Reset")
            }
        }

        Button(
            onClick = { onLaunchFloatingTimer(state.timerSeconds, state.timerMode == TimerMode.POMODORO_25) },
            colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald)
        ) { Text("Launch Floating Bubble (+ / - Controls)") }

        HorizontalDivider()
        Text("Attach Study Time to Topic:", fontWeight = FontWeight.SemiBold)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(state.topics.filter { !it.isCompleted }) { topic ->
                FilterChip(
                    selected = state.activeTopicIdForTimer == topic.id,
                    onClick = { viewModel.selectActiveTopicForTimer(topic.id) },
                    label = { Text("${topic.subject.shortLabel}: ${topic.title} (${topic.cumulativeSeconds / 60}m)") }
                )
            }
        }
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
    var materialType by remember { mutableStateOf("PDF / Notes") }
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
                    Text("Upload PDF/Notes or paste a YouTube link -> Auto-generate timed quizzes strictly from your material.", fontSize = 12.sp, color = c.textSecondary)

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PDF / Notes", "YouTube Link", "Paste Text").forEach { kind ->
                            FilterChip(selected = materialType == kind, onClick = { materialType = kind }, label = { Text(kind, fontSize = 12.sp) })
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Subject.dailyQuizOrder.forEach { subj ->
                            FilterChip(selected = materialSubject == subj, onClick = { materialSubject = subj }, label = { Text(subj.shortLabel, fontSize = 11.5.sp) })
                        }
                    }

                    val notesClipboard = LocalClipboardManager.current
                    if (materialType == "PDF / Notes") {
                        OutlinedButton(
                            onClick = { docPicker.launch(arrayOf("application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "text/plain", "*/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (materialFileName.isBlank()) "Attach PDF / Word / Text Chapter" else "Attached: $materialFileName") }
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
                                if (materialType == "Paste Text") "Paste chapter text below" else if (materialType == "YouTube Link") "YouTube URL & topic" else "Optional focus prompt / extra notes"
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
                                    "YouTube Link" -> "Paste YouTube Class URL & Topic"
                                    "Paste Text" -> "Paste your notes or chapter text"
                                    else -> "Focus instruction (e.g., idioms section) or extra notes"
                                }
                            )
                        },
                        minLines = if (materialType == "Paste Text") 5 else 2,
                        maxLines = if (materialType == "Paste Text") 9 else 5,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        "Section: ${materialSubject.shortLabel} (logged for mistakes & accuracy) · $quizCount Qs · ${quizDifficulty.label}",
                        fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5, 10, 15, 20, 30).forEach { n ->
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
                    // Video Feature: Output Language + Prompt Settings
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Auto", "English", "Tamil", "Hindi").forEach { lang ->
                            FilterChip(selected = quizOutputLang == lang, onClick = { quizOutputLang = lang }, label = { Text("Lang: $lang", fontSize = 11.sp) })
                        }
                        FilterChip(
                            selected = showPromptSettings || quizPromptSettings.isNotBlank(),
                            onClick = { showPromptSettings = !showPromptSettings },
                            label = { Text("⚙ Prompt Settings", fontSize = 11.sp) }
                        )
                    }
                    if (showPromptSettings) {
                        OutlinedTextField(
                            value = quizPromptSettings,
                            onValueChange = { quizPromptSettings = it },
                            label = { Text("Custom Prompt Settings (e.g., Focus on dates, shortcuts, exam traps)") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )
                    }

                    if (state.materialError.isNotBlank()) {
                        Text(state.materialError, color = BankerDanger, fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            textAnswerInput = ""
                            reviewFilterTab = "All"
                            expandInsights = false
                            val effectiveUri = if (materialType == "PDF / Notes") materialFileUri else null
                            val effectiveLabel = when (materialType) {
                                "PDF / Notes" -> materialFileName
                                "Paste Text" -> "Pasted Chapter Notes"
                                else -> "YouTube Class"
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
                                            Text(rec.dateLabel, fontSize = 10.5.sp, color = c.textSecondary)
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
                                                Text("${origIdx + 1}. ${rq.question}", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                                                IconButton(onClick = { speakAloud(rq.question) }, modifier = Modifier.size(28.dp)) {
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
                                                Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text("AI Analysis", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = c.accent)
                                                    Text(rq.explanation, fontSize = 11.5.sp, lineHeight = 16.sp, color = c.textSecondary)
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
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Q${session.currentQuestionIndex + 1}/${session.questions.size} · ${session.subject.shortLabel}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("⏱ ", fontSize = 12.sp)
                                        FinmaRollingDigits(
                                            text = if (attempt != null) formatMmSs(attempt.durationSeconds) else formatMmSs(viewModel.materialElapsedSeconds.collectAsState().value),
                                            color = BankerGold, fontWeight = FontWeight.Bold, fontSize = 12.sp
                                        )
                                        IconButton(onClick = { speakAloud(q.question) }, modifier = Modifier.size(28.dp)) {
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
                                        onClick = { viewModel.submitMaterialQuiz() },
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
                                                onClick = { viewModel.submitMaterialQuiz() },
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
                        Text("Time", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = c.textSecondary)
                        Text("Score", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = c.textSecondary)
                        Text("Accuracy", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = c.textSecondary)
                    }
                    HorizontalDivider()
                    rec.attemptHistory.take(6).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(row.dateLabel, fontSize = 12.sp, color = c.accent)
                            Text("${row.score}/${row.total}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("${row.accuracyPct}%", fontSize = 12.sp, color = BankerEmerald, fontWeight = FontWeight.Bold)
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

    // Video 00:53-01:08: "+ More Question" Modal Dialog (Focus / Questions / Difficulty)
    if (showMoreQuestionsDialog) {
        AlertDialog(
            onDismissRequest = { showMoreQuestionsDialog = false },
            title = { Text("Add More Questions", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Focus", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !moreFocusAreas, onClick = { moreFocusAreas = false }, label = { Text("All Topics", fontSize = 12.sp) })
                        FilterChip(selected = moreFocusAreas, onClick = { moreFocusAreas = true }, label = { Text("Areas to Improve", fontSize = 12.sp) })
                    }
                    Text("Questions", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5, 10, 15, 20).forEach { n ->
                            FilterChip(selected = moreCount == n, onClick = { moreCount = n }, label = { Text("$n", fontSize = 12.sp) })
                        }
                    }
                    Text("Difficulty Level", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuizDifficulty.entries.forEach { d ->
                            FilterChip(selected = moreDifficulty == d, onClick = { moreDifficulty = d }, label = { Text(d.label, fontSize = 12.sp) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMoreQuestionsDialog = false
                        viewModel.generateMoreQuestionsForSession(
                            focusAreasToImprove = moreFocusAreas,
                            count = moreCount,
                            difficulty = moreDifficulty
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent)
                ) { Text("Generate") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showMoreQuestionsDialog = false }) { Text("Cancel") }
            }
        )
    }
}
