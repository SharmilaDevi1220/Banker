package com.sharmila.banker.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharmila.banker.data.BankerRepository
import com.sharmila.banker.model.*
import com.sharmila.banker.notifications.StudyReminderWorker
import com.sharmila.banker.ui.motion.*
import com.sharmila.banker.ui.openui.OpenUiRenderer
import com.sharmila.banker.ui.theme.BankerDanger
import com.sharmila.banker.ui.theme.BankerEmerald
import com.sharmila.banker.ui.theme.LocalBankerColors
import com.sharmila.banker.ui.theme.BankerGold
import com.sharmila.banker.ui.theme.BankerNavy
import com.sharmila.banker.viewmodel.BankerUiState
import com.sharmila.banker.viewmodel.BankerViewModel
import java.time.LocalDate

enum class BankerTab(val label: String) {
    DASHBOARD("Home"),
    STUDY("Subjects"),
    TIMER("Timer"),
    REVISION("Revision"),
    AI_HUB("AI & Mood")
}

private fun inspectUriMetadata(context: Context, uri: Uri): Pair<String, String> {
    var displayName = uri.lastPathSegment ?: "attached_media"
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

    var extra = when {
        mime.startsWith("video/") -> "Screen Recording ($sizeKb)"
        mime.startsWith("image/") -> {
            val dims = runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                if (opts.outWidth > 0 && opts.outHeight > 0) "${opts.outWidth}x${opts.outHeight}, " else ""
            }.getOrDefault("")
            "Screenshot (${dims}$sizeKb)"
        }
        else -> "Media ($sizeKb)"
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
    LaunchedEffect(activeTab) {
        viewModel.setStudyTabActive(activeTab == BankerTab.STUDY)
    }
    val streakCount = state.currentStreakCount()
    val colors = LocalBankerColors.current
    val isDark = state.profile.isDarkMode

    Scaffold(
        containerColor = colors.bg,
        topBar = {
            Surface(
                color = colors.bg,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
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
                            Text(
                                text = "Banker",
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = colors.textPrimary
                            )
                            Text(
                                text = AppMetadata.VERSION,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textSecondary
                            )
                            OpalStreakFlameBadge(streakCount = streakCount)
                        }
                        Text(
                            text = "${state.profile.aspirantName} · ${state.profile.targetExam}",
                            fontSize = 11.5.sp,
                            color = colors.textSecondary,
                            maxLines = 1
                        )
                    }

                    // Compact 1-tap Light/Dark toggle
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
                BankerTab.STUDY -> SubjectStudyScreen(state, viewModel)
                BankerTab.TIMER -> TimerScreen(state, viewModel, onLaunchFloatingTimer)
                BankerTab.REVISION -> MasteryRevisionScreen(state, viewModel)
                BankerTab.AI_HUB -> AiMoodMockProfileScreen(state, viewModel, onInstallDownloadedApk)
            }
        }
    }
}

@Composable
private fun DashboardScreen(state: BankerUiState, viewModel: BankerViewModel, onInstallDownloadedApk: (File) -> Unit) {
    val context = LocalContext.current
    var periodDropdownOpen by remember { mutableStateOf(false) }
    var alarmHour by remember(state.profile.motivationHour) { mutableIntStateOf(state.profile.motivationHour) }
    var alarmMin by remember(state.profile.motivationMinute) { mutableIntStateOf(state.profile.motivationMinute) }

    val periodPoints = remember(state.dailyActivityByDate, state.selectedStreakPeriod) {
        state.streakPointsForSelectedPeriod()
    }
    val streakCount = remember(state.dailyActivityByDate) {
        state.currentStreakCount()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // In-App Update Banner (shows automatically when a newer GitHub Release exists)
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
                            Text(
                                "Update Available · ${info.latestTag}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = c.emerald
                            )
                            Text(
                                info.releaseName,
                                fontSize = 12.sp,
                                color = c.textSecondary,
                                maxLines = 1
                            )
                        }
                        Button(
                            onClick = { viewModel.downloadLatestUpdate(onInstallDownloadedApk) },
                            enabled = !upd.isDownloading,
                            colors = ButtonDefaults.buttonColors(containerColor = c.emerald),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                if (upd.isDownloading) "${upd.downloadProgress}%" else "Install",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (upd.isDownloading) {
                        LinearProgressIndicator(
                            progress = { upd.downloadProgress / 100f },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = c.emerald
                        )
                    }
                    if (upd.errorMessage.isNotBlank()) {
                        Text(upd.errorMessage, fontSize = 11.sp, color = c.danger)
                    }
                }
            }
        }

        // Module 4 + Upgrade #3: Daily Motivation & Alarm Time Picker (Unslopped layout)
        item {
            val c = LocalBankerColors.current
            OpalCard {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Daily Focus",
                        color = c.gold,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    Text(
                        "Alarm ${String.format("%02d:%02d", alarmHour, alarmMin)}",
                        color = c.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Text(
                    "“${state.dailyQuote}”",
                    color = c.textPrimary,
                    fontSize = 14.5.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Medium
                )
                HorizontalDivider(color = c.border)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { alarmHour = (alarmHour + 23) % 24 },
                        modifier = Modifier.weight(1f).height(34.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) { Text("-1h", color = c.textPrimary, fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = { alarmHour = (alarmHour + 1) % 24 },
                        modifier = Modifier.weight(1f).height(34.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) { Text("+1h", color = c.textPrimary, fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = { alarmMin = (alarmMin + 55) % 60 },
                        modifier = Modifier.weight(1f).height(34.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) { Text("-5m", color = c.textPrimary, fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = { alarmMin = (alarmMin + 5) % 60 },
                        modifier = Modifier.weight(1f).height(34.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) { Text("+5m", color = c.textPrimary, fontSize = 11.sp) }
                    Button(
                        onClick = {
                            viewModel.updateMotivationTime(alarmHour, alarmMin)
                            Toast.makeText(
                                context,
                                "Alarm set for ${String.format("%02d:%02d", alarmHour, alarmMin)}",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier.weight(1.35f).height(34.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.emerald)
                    ) { Text("Save", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            StudyReminderWorker.sendInstantNudge(context, StudyReminderWorker.TYPE_TWO_MINUTE)
                        },
                        modifier = Modifier.weight(1f).height(36.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("2-Min Nudge", color = c.textPrimary, fontSize = 12.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            StudyReminderWorker.sendInstantNudge(context, StudyReminderWorker.TYPE_DAILY_QUOTE)
                        },
                        modifier = Modifier.weight(1f).height(36.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Test Quote", color = c.textPrimary, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }

        // Module 1 + Upgrade #1 + Unslopped Fold & Duolingo Scrubbable Streak Graph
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
                    streakCount = streakCount
                )
            }
        }

        // Module 14: Overall & Subject-Wise Roadmap (starts at 0% real user progress)
        item {
            OpalCard {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Overall & Subject-Wise Roadmap", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    val overallPct = (state.overallProgress() * 100).toInt()
                    val doneCount = state.topics.count { it.isCompleted }
                    Text(
                        "Overall Syllabus Completion: $overallPct% ($doneCount / ${state.topics.size} topics)",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    LinearProgressIndicator(
                        progress = { state.overallProgress() },
                        modifier = Modifier.fillMaxWidth().height(10.dp),
                        color = BankerEmerald
                    )
                    HorizontalDivider()
                    Subject.entries.forEach { subject ->
                        val pct = (state.subjectProgress(subject) * 100).toInt()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(subject.label, fontSize = 13.sp)
                            Text("$pct%", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { state.subjectProgress(subject) },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = LocalBankerColors.current.accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakLineGraph(points: List<DailyStreakPoint>) {
    var selectedIndex by remember(points) { mutableIntStateOf(points.lastIndex.coerceAtLeast(0)) }
    val maxVal = (points.maxOfOrNull { it.completedQuests } ?: 5).coerceAtLeast(5)
    val selectedPt = points.getOrNull(selectedIndex)

    Column {
        if (selectedPt != null) {
            Text(
                "${selectedPt.fullDateLabel}: ${selectedPt.completedQuests} quest(s) completed",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = LocalBankerColors.current.accent
            )
            Spacer(Modifier.height(4.dp))
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            if (points.size < 2) return@Canvas
            val stepX = size.width / (points.size - 1)
            val path = Path()
            val coords = points.mapIndexed { idx, pt ->
                val x = idx * stepX
                val y = size.height - (pt.completedQuests.toFloat() / maxVal) * (size.height - 20f)
                Offset(x, y)
            }
            coords.forEachIndexed { idx, pt ->
                if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }
            drawPath(path = path, color = BankerEmerald, style = Stroke(width = 6f))
            coords.forEachIndexed { idx, pt ->
                drawCircle(
                    color = if (idx == selectedIndex) BankerGold else BankerNavy,
                    radius = if (idx == selectedIndex) 12f else 8f,
                    center = pt
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            points.forEachIndexed { idx, pt ->
                Text(
                    text = "${pt.dayLabel}\n(${pt.completedQuests})",
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == selectedIndex) BankerNavy else Color.Gray,
                    modifier = Modifier.clickable { selectedIndex = idx }
                )
            }
        }
    }
}

@Composable
private fun SubjectStudyScreen(state: BankerUiState, viewModel: BankerViewModel) {
    val subject = state.selectedSubject
    val mcqs = BankerRepository.dailyMcqsForDate(subject)
    val currentIdx = state.mcqIndexBySubject[subject] ?: 0
    val currentMcq = mcqs.getOrNull(currentIdx)
    val todayAttempts = state.todayAttempts()
    val subjectAttempts = mcqs.mapNotNull { todayAttempts[it.id] }
    val correctAttempts = subjectAttempts.filter { it.isCorrect }
    val wrongAttempts = subjectAttempts.filter { !it.isCorrect }
    val correctTime = correctAttempts.sumOf { it.durationSeconds }
    val wrongTime = wrongAttempts.sumOf { it.durationSeconds }

    val subjectTopics = state.topics.filter { it.subject == subject }

    var newTopicTitle by remember { mutableStateOf("") }
    var targetDays by remember { mutableStateOf("3") }
    var delayDialogTopic by remember { mutableStateOf<StudyTopic?>(null) }
    var delayReasonInput by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        // Module 6: 5-Subject Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LocalBankerColors.current.sunk)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Subject.entries.forEach { subj ->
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
            // Upgrade #6: Today's Subject Performance & Duration Summary
            item {
                OpalCard {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Today's ${subject.label} Summary (${subjectAttempts.size}/${mcqs.size} done • Saved for ${state.todayIso()})",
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

            // Module 7 + Upgrades #4, #5, #9: Daily 5 MCQs with Live Duration & Crackers Celebration
            if (currentMcq != null) {
                item {
                    val existingAttempt = todayAttempts[currentMcq.id]
                    OpalCard(glowAccent = LocalBankerColors.current.emerald) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Daily 5 MCQs • ${subject.shortLabel}", fontWeight = FontWeight.Bold)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("⏱ ", fontSize = 12.sp)
                                        FinmaRollingDigits(
                                            text = if (existingAttempt != null) "${existingAttempt.durationSeconds}s" else "${viewModel.mcqElapsedSeconds.collectAsState().value}s",
                                            color = BankerGold,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                    FinmaRollingDigits(
                                        text = "Q${currentIdx + 1}/${mcqs.size}",
                                        color = BankerEmerald,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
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

                            // Upgrade #9 + v0.6 Duolingo Green Pulse + Crackers Celebration
                            DuolingoSuccessPulseBanner(
                                visible = state.showCelebrationBurst || (existingAttempt?.isCorrect == true)
                            )

                            if (state.mcqFeedback.isNotBlank()) {
                                Text(state.mcqFeedback, fontSize = 13.sp, color = LocalBankerColors.current.accent)
                            } else if (existingAttempt != null) {
                                Text(
                                    "Saved (${existingAttempt.durationSeconds}s) — ${currentMcq.explanation}",
                                    fontSize = 12.sp,
                                    color = LocalBankerColors.current.textSecondary
                                )
                            }

                            Button(onClick = { viewModel.nextMcq(subject) }) {
                                Text("Next Question")
                            }
                        }
                    }
                }
            }

            // Module 8 & 9: Dynamic Topics
            item {
                OpalCard {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Add Dynamic Topic (${subject.label})", fontWeight = FontWeight.Bold)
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
                            viewModel.addDynamicTopic(
                                subject,
                                newTopicTitle,
                                today.toString(),
                                today.plusDays(days).toString()
                            )
                            newTopicTitle = ""
                        }) {
                            Text("Add Topic")
                        }
                    }
                }
            }

            // Module 9, 10, 11: Topic List & AI Delay Root-Cause Analyzer
            items(subjectTopics, key = { it.id }) { topic ->
                val daysLeft = topic.daysRemaining()
                OpalCard {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(topic.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Checkbox(
                                checked = topic.isCompleted,
                                onCheckedChange = { viewModel.toggleTopicComplete(topic.id) }
                            )
                        }
                        Text(
                            "Start: ${topic.startDateIso} • Target End: ${topic.targetEndDateIso}",
                            fontSize = 12.sp,
                            color = LocalBankerColors.current.textSecondary
                        )
                        val mins = topic.cumulativeSeconds / 60
                        val countdownText = when {
                            topic.isCompleted -> "Completed • Total Study Time: $mins min"
                            daysLeft < 0 -> "Overdue by ${-daysLeft} day(s) • Logged: $mins min"
                            else -> "Countdown: $daysLeft day(s) left • Logged: $mins min"
                        }
                        Text(
                            countdownText,
                            fontSize = 13.sp,
                            color = if (topic.isOverdue()) BankerDanger else BankerEmerald,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (topic.isOverdue()) {
                            OutlinedButton(onClick = {
                                delayDialogTopic = topic
                                delayReasonInput = topic.delayReason
                            }) {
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

    if (delayDialogTopic != null) {
        AlertDialog(
            onDismissRequest = { delayDialogTopic = null },
            title = { Text("Why was '${delayDialogTopic?.title}' delayed?") },
            text = {
                OutlinedTextField(
                    value = delayReasonInput,
                    onValueChange = { delayReasonInput = it },
                    label = { Text("Enter delay reason (e.g., tough concepts, distractions, busy)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    delayDialogTopic?.let { viewModel.logDelayReasonAndAnalyze(it.id, delayReasonInput) }
                    delayDialogTopic = null
                }) {
                    Text("Analyze Root Cause")
                }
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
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

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { viewModel.toggleTimerRunning() }) {
                Text(if (state.isTimerRunning) "Pause" else "Start")
            }
            OutlinedButton(onClick = { viewModel.completeTimerSession() }) {
                Text("Complete & Reset")
            }
        }

        Button(
            onClick = {
                onLaunchFloatingTimer(
                    state.timerSeconds,
                    state.timerMode == TimerMode.POMODORO_25
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald)
        ) {
            Text("Launch Floating Bubble (+ / - Controls)")
        }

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

@Composable
private fun MasteryRevisionScreen(state: BankerUiState, viewModel: BankerViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var viewMode by remember { mutableIntStateOf(0) } // 0 = Yesterday, 1 = One-Week, 2 = Mistake Sheet
    var lastFeedback by remember { mutableStateOf("") }
    var sheetSubjectFilter by remember { mutableStateOf<Subject?>(null) }

    val selectedBucket = if (viewMode == 0) RevisionBucket.YESTERDAY else RevisionBucket.ONE_WEEK
    val activeItems = state.revisionQueue.filter { it.bucket == selectedBucket && !it.mastered }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Mastery Revision & Mistake Sheet", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = viewMode == 0, onClick = { viewMode = 0; lastFeedback = "" }, label = { Text("Yesterday (${state.revisionQueue.count { it.bucket == RevisionBucket.YESTERDAY && !it.mastered }})") })
            FilterChip(selected = viewMode == 1, onClick = { viewMode = 1; lastFeedback = "" }, label = { Text("One-Week (${state.revisionQueue.count { it.bucket == RevisionBucket.ONE_WEEK && !it.mastered }})") })
            FilterChip(selected = viewMode == 2, onClick = { viewMode = 2 }, label = { Text("Mistake Sheet (${state.mistakeSheet.size})") })
        }

        if (viewMode == 2) {
            // Upgrade #8: Permanent Subject-Wise Mistake Sheet (Beginning to Exam Crack)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = sheetSubjectFilter == null, onClick = { sheetSubjectFilter = null }, label = { Text("All") })
                Subject.entries.forEach { subj ->
                    FilterChip(
                        selected = sheetSubjectFilter == subj,
                        onClick = { sheetSubjectFilter = subj },
                        label = { Text(subj.shortLabel) }
                    )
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
                            appendLine("   Fix: ${m.correctionNote}")
                        }
                    }
                    clipboard.setText(AnnotatedString(exportText))
                    Toast.makeText(context, "Copied ${filteredMistakes.size} mistake(s) for pre-exam revision!", Toast.LENGTH_SHORT).show()
                },
                enabled = filteredMistakes.isNotEmpty()
            ) {
                Text("Copy Mistake Sheet for Exam Revision")
            }

            if (filteredMistakes.isEmpty()) {
                Card {
                    Column(Modifier.padding(18.dp)) {
                        Text("No Mistakes Logged Yet", fontWeight = FontWeight.Bold, color = BankerEmerald)
                        Text(
                            "Every wrong Daily MCQ and Mock Test mistake is automatically saved here by subject from day 1 until you crack your exam.",
                            fontSize = 13.sp,
                            color = LocalBankerColors.current.textSecondary
                        )
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filteredMistakes, key = { it.id }) { m ->
                        Card {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${m.subject.label} • ${m.source} • ${m.dateIso}", fontSize = 11.sp, color = BankerGold, fontWeight = FontWeight.Bold)
                                Text(m.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(m.mistakeDetail, fontSize = 12.sp, color = BankerDanger)
                                Text(m.correctionNote, fontSize = 12.sp, color = BankerEmerald)
                            }
                        }
                    }
                }
            }
        } else {
            if (lastFeedback.isNotBlank()) {
                Surface(color = BankerEmerald.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
                    Text(lastFeedback, modifier = Modifier.padding(10.dp), fontSize = 13.sp)
                }
            }

            if (activeItems.isEmpty()) {
                Card {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Queue Clear — Zero Unmastered Mistakes!", fontWeight = FontWeight.Bold, color = BankerEmerald)
                        Text(
                            "Whenever you miss a Daily MCQ or log a Mock Test mistake, it automatically appears here and loops until you answer with zero mistakes.",
                            fontSize = 13.sp,
                            color = LocalBankerColors.current.textSecondary
                        )
                    }
                }
            } else {
                val current = activeItems.first()
                OpalCard {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "${current.question.subject.label} • Remaining in queue: ${activeItems.size} • Past misses: ${current.wrongAttempts}",
                            fontSize = 12.sp,
                            color = BankerGold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(current.question.question, fontWeight = FontWeight.Medium)
                        current.question.options.forEachIndexed { idx, opt ->
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    lastFeedback = viewModel.attemptRevisionItem(current, idx)
                                }
                            ) {
                                Text(opt, modifier = Modifier.padding(12.dp))
                            }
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

    // Module 2: Mood Journal
    var selectedMood by remember { mutableStateOf(MoodType.MOTIVATED) }
    var journalText by remember { mutableStateOf("") }

    // Module 13: Mock Test AI Analysis
    var selectedPortal by remember { mutableStateOf(MockPortal.OLIVEBOARD) }
    var selectedMockSubject by remember { mutableStateOf(Subject.QUANT) }
    var mockTitle by remember { mutableStateOf("") }
    var mockNotes by remember { mutableStateOf("") }
    var attachedMediaName by remember { mutableStateOf("") }
    var attachedMediaMeta by remember { mutableStateOf("") }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val (name, meta) = inspectUriMetadata(context, uri)
            attachedMediaName = name
            attachedMediaMeta = meta
        }
    }

    // Module 15: Personalized User Profile
    var nameInput by remember(state.profile.aspirantName) { mutableStateOf(state.profile.aspirantName) }
    var examInput by remember(state.profile.targetExam) { mutableStateOf(state.profile.targetExam) }
    var apiKeyInput by remember(state.profile.geminiApiKey) { mutableStateOf(state.profile.geminiApiKey) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Module 2: Mood Journal & Text-Aware OpenUI AI Emotional Support
        item {
            OpalCard {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Mood Journal & AI Emotional Support", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Column {
                        MoodType.entries.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth()) {
                                pair.forEach { mood ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f).clickable { selectedMood = mood }
                                    ) {
                                        RadioButton(
                                            selected = selectedMood == mood,
                                            onClick = { selectedMood = mood }
                                        )
                                        Text("${mood.emoji} ${mood.label}", fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = journalText,
                        onValueChange = { if (it.length <= 10_000) journalText = it },
                        label = { Text("Share how your prep feels today (${journalText.length}/10,000)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (state.moodValidationError.isNotBlank()) {
                        Text(state.moodValidationError, color = BankerDanger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Button(onClick = {
                        viewModel.submitMoodEntry(selectedMood, journalText)
                        if (journalText.isNotBlank()) journalText = ""
                    }) {
                        Text("Get Empathetic AI Support")
                    }
                    state.moodEntries.firstOrNull()?.let { latest ->
                        OpenUiRenderer(openUiLang = latest.aiResponse)
                    }
                }
            }
        }

        // Module 13: Mock Test AI Analysis with Real Media Inspection + Mistake Sheet Sync
        item {
            OpalCard {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Mock Test AI Analysis", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MockPortal.entries.forEach { portal ->
                            FilterChip(
                                selected = selectedPortal == portal,
                                onClick = { selectedPortal = portal },
                                label = { Text(portal.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Subject.entries.forEach { subj ->
                            FilterChip(
                                selected = selectedMockSubject == subj,
                                onClick = { selectedMockSubject = subj },
                                label = { Text(subj.shortLabel) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = mockTitle,
                        onValueChange = { mockTitle = it },
                        label = { Text("Mock Name (e.g., IBPS PO Prelims Mock #4)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = { mediaPicker.launch("*/*") }) {
                        Text(
                            if (attachedMediaName.isBlank()) "Attach Screenshot / Screen Recording"
                            else "Attached: $attachedMediaName ($attachedMediaMeta)"
                        )
                    }
                    OutlinedTextField(
                        value = mockNotes,
                        onValueChange = { mockNotes = it },
                        label = { Text("Describe your wrong/skipped questions & time traps") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (state.mockValidationError.isNotBlank()) {
                        Text(state.mockValidationError, color = BankerDanger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Button(onClick = {
                        viewModel.analyzeMockTest(
                            selectedPortal,
                            selectedMockSubject,
                            mockTitle,
                            attachedMediaName,
                            attachedMediaMeta,
                            mockNotes
                        )
                        if (mockNotes.isNotBlank() || attachedMediaName.isNotBlank()) {
                            mockNotes = ""
                            attachedMediaName = ""
                            attachedMediaMeta = ""
                        }
                    }) {
                        Text("Analyze Mock & Save to Mistake Sheet")
                    }
                    state.mockReports.firstOrNull()?.let { report ->
                        OpenUiRenderer(openUiLang = report.openUiLang)
                    }
                }
            }
        }

        // Module 15: Personalized User Profile (Fully Persisted + Success Banner & Toast)
        item {
            OpalCard {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Personalized Aspirant Profile", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Aspirant Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = examInput,
                        onValueChange = { examInput = it },
                        label = { Text("Target Bank Exam (e.g., SBI PO 2027)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("Optional Gemini API Key (saved locally)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = {
                        viewModel.updateProfile(
                            nameInput,
                            examInput,
                            state.profile.motivationHour,
                            state.profile.motivationMinute,
                            apiKeyInput
                        )
                        Toast.makeText(context, "Profile updated successfully! ✅", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("Save Profile")
                    }
                    if (state.profileSaveBanner.isNotBlank()) {
                        Surface(
                            color = BankerEmerald.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BankerEmerald)
                        ) {
                            Text(
                                state.profileSaveBanner,
                                color = BankerEmerald,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                modifier = Modifier.fillMaxWidth().padding(10.dp)
                            )
                        }
                    }
                    HorizontalDivider()
                    val upd by viewModel.updateState.collectAsState()
                    val c = LocalBankerColors.current
                    Text("App Updates (${AppMetadata.VERSION})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.accent)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.checkForAppUpdate(silent = false) },
                            enabled = !upd.isChecking && !upd.isDownloading
                        ) {
                            Text(if (upd.isChecking) "Checking..." else "Check for Updates", fontSize = 12.sp)
                        }
                        val info = upd.updateInfo
                        if (info != null) {
                            Button(
                                onClick = { viewModel.downloadLatestUpdate(onInstallDownloadedApk) },
                                enabled = !upd.isDownloading,
                                colors = ButtonDefaults.buttonColors(containerColor = c.emerald)
                            ) {
                                Text(
                                    if (upd.isDownloading) "Downloading ${upd.downloadProgress}%" else "Install ${info.latestTag}",
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                    if (upd.isDownloading) {
                        LinearProgressIndicator(
                            progress = { upd.downloadProgress / 100f },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = c.emerald
                        )
                    }
                    if (upd.statusMessage.isNotBlank()) {
                        Text(upd.statusMessage, fontSize = 12.sp, color = c.emerald)
                    }
                    if (upd.errorMessage.isNotBlank()) {
                        Text(upd.errorMessage, fontSize = 12.sp, color = c.danger)
                    }
                    HorizontalDivider()
                    Text("Backup & Restore Study Data", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = LocalBankerColors.current.accent)
                    Text(
                        "Future upgrades from v0.7+ automatically preserve all your quizzes, streaks, roadmap & mistake sheet. You can also copy or restore a JSON backup anytime:",
                        fontSize = 11.sp,
                        color = LocalBankerColors.current.textSecondary
                    )
                    val clipboardManager = LocalClipboardManager.current
                    var restoreInput by remember { mutableStateOf("") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            clipboardManager.setText(AnnotatedString(viewModel.exportStudyBackup()))
                            Toast.makeText(context, "Full study backup copied to clipboard!", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("Copy Backup JSON", fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                val ok = viewModel.restoreStudyBackup(restoreInput)
                                if (ok) {
                                    restoreInput = ""
                                    Toast.makeText(context, "Study data restored successfully!", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Paste a valid Banker backup JSON first.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BankerEmerald)
                        ) {
                            Text("Restore Backup", fontSize = 12.sp)
                        }
                    }
                    OutlinedTextField(
                        value = restoreInput,
                        onValueChange = { restoreInput = it },
                        label = { Text("Paste Backup JSON to Restore") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )
                    HorizontalDivider()
                    Text(
                        "${AppMetadata.APP_NAME} ${AppMetadata.VERSION} • Created by ${AppMetadata.CREATOR} (${AppMetadata.CREATION_DATE})",
                        fontSize = 12.sp,
                        color = LocalBankerColors.current.textSecondary
                    )
                }
            }
        }
    }
}
