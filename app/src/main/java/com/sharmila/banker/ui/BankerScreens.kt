package com.sharmila.banker.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharmila.banker.data.BankerRepository
import com.sharmila.banker.model.*
import com.sharmila.banker.notifications.StudyReminderWorker
import com.sharmila.banker.ui.theme.BankerDanger
import com.sharmila.banker.ui.theme.BankerEmerald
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankerApp(
    viewModel: BankerViewModel,
    onLaunchFloatingTimer: (Long, Boolean) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var activeTab by remember { mutableStateOf(BankerTab.DASHBOARD) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Banker ${AppMetadata.VERSION}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            "Hi, ${state.profile.aspirantName} • ${state.profile.targetExam}",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BankerNavy,
                    titleContentColor = Color.White
                )
            )
        },
        bottomBar = {
            NavigationBar {
                BankerTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = {
                            Icon(
                                imageVector = when (tab) {
                                    BankerTab.DASHBOARD -> Icons.Default.Home
                                    BankerTab.STUDY -> Icons.Default.MenuBook
                                    BankerTab.TIMER -> Icons.Default.Timer
                                    BankerTab.REVISION -> Icons.Default.Refresh
                                    BankerTab.AI_HUB -> Icons.Default.Psychology
                                },
                                contentDescription = tab.label
                            )
                        },
                        label = { Text(tab.label, fontSize = 11.sp) }
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (activeTab) {
                BankerTab.DASHBOARD -> DashboardScreen(state, viewModel)
                BankerTab.STUDY -> SubjectStudyScreen(state, viewModel)
                BankerTab.TIMER -> TimerScreen(state, viewModel, onLaunchFloatingTimer)
                BankerTab.REVISION -> MasteryRevisionScreen(state, viewModel)
                BankerTab.AI_HUB -> AiMoodMockProfileScreen(state, viewModel)
            }
        }
    }
}

@Composable
private fun DashboardScreen(state: BankerUiState, viewModel: BankerViewModel) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Module 4: Daily Motivational Quote
        item {
            Card(colors = CardDefaults.cardColors(containerColor = BankerNavy)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Daily Motivation", color = BankerGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(""${state.dailyQuote}"", color = Color.White, fontSize = 15.sp, lineHeight = 22.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                StudyReminderWorker.sendInstantNudge(context, StudyReminderWorker.TYPE_TWO_MINUTE)
                            }
                        ) {
                            Text("Test 2-Min Nudge", color = Color.White, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                StudyReminderWorker.sendInstantNudge(context, StudyReminderWorker.TYPE_DAILY_QUOTE)
                            }
                        ) {
                            Text("Quote Alert", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Module 1: Study Streak & Interactive Line Graph
        item {
            Card {
                Column(Modifier.padding(16.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Study Streak & Quest Graph", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        AssistChip(
                            onClick = {},
                            label = { Text("${state.streakDays}-Day Streak 🔥") }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    StreakLineGraph(state.streakPoints)
                }
            }
        }

        // Module 14: Overall & Subject-Wise Roadmap
        item {
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Overall & Subject-Wise Roadmap", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    val overallPct = (state.overallProgress() * 100).toInt()
                    Text("Overall Syllabus Completion: $overallPct%", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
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
                            color = BankerNavy
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakLineGraph(points: List<DailyStreakPoint>) {
    var selectedIndex by remember { mutableIntStateOf(points.lastIndex.coerceAtLeast(0)) }
    val maxVal = (points.maxOfOrNull { it.completedQuests } ?: 10).coerceAtLeast(5)

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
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
                    fontSize = 11.sp,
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
    val mcqs = BankerRepository.dailyMcqsBySubject[subject].orEmpty()
    val currentIdx = state.mcqIndexBySubject[subject] ?: 0
    val currentMcq = mcqs.getOrNull(currentIdx)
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
                .background(BankerNavy.copy(alpha = 0.08f))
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
            // Module 7: Daily 5 MCQs per Subject
            if (currentMcq != null) {
                item {
                    Card {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Daily 5 MCQs • ${subject.shortLabel}", fontWeight = FontWeight.Bold)
                                Text("Q${currentIdx + 1} / ${mcqs.size}", color = BankerEmerald, fontWeight = FontWeight.Bold)
                            }
                            Text(currentMcq.question, fontWeight = FontWeight.Medium)
                            val chosen = state.mcqAnswers[currentMcq.id]
                            currentMcq.options.forEachIndexed { idx, opt ->
                                val bg = when {
                                    chosen == null -> Color.Transparent
                                    idx == currentMcq.correctIndex -> BankerEmerald.copy(alpha = 0.16f)
                                    idx == chosen -> BankerDanger.copy(alpha = 0.16f)
                                    else -> Color.Transparent
                                }
                                OutlinedCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.answerDailyMcq(currentMcq, idx) },
                                    colors = CardDefaults.outlinedCardColors(containerColor = bg)
                                ) {
                                    Text(opt, modifier = Modifier.padding(12.dp), fontSize = 14.sp)
                                }
                            }
                            if (state.mcqFeedback.isNotBlank()) {
                                Text(state.mcqFeedback, fontSize = 13.sp, color = BankerNavy)
                            }
                            Button(onClick = { viewModel.nextMcq(subject) }) {
                                Text("Next Question")
                            }
                        }
                    }
                }
            }

            // Module 8 & 9: Dynamic Topics with Start/End Dates & Cumulative Duration
            item {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

            // Module 9, 10, 11: Topic List, Target Countdowns, Delay Capture & AI Root-Cause Analyzer
            items(subjectTopics, key = { it.id }) { topic ->
                val daysLeft = topic.daysRemaining()
                Card {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            color = Color.Gray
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
                            Surface(
                                color = BankerGold.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    topic.aiCorrectionPlan,
                                    modifier = Modifier.padding(10.dp),
                                    fontSize = 12.sp
                                )
                            }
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
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
        Text(
            text = String.format("%02d:%02d", mins, secs),
            fontSize = 54.sp,
            fontWeight = FontWeight.ExtraBold,
            color = BankerNavy
        )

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
            Text("Launch Floating Bubble Over Apps (YouTube)")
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
    var selectedBucket by remember { mutableStateOf(RevisionBucket.YESTERDAY) }
    var lastFeedback by remember { mutableStateOf("") }
    val activeItems = state.revisionQueue.filter { it.bucket == selectedBucket && !it.mastered }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Mastery Revision Engine", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(
            "Missed MCQs automatically loop back into the queue until you answer with zero mistakes.",
            fontSize = 13.sp,
            color = Color.Gray
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RevisionBucket.entries.forEach { bucket ->
                FilterChip(
                    selected = selectedBucket == bucket,
                    onClick = { selectedBucket = bucket; lastFeedback = "" },
                    label = { Text(bucket.label) }
                )
            }
        }

        if (lastFeedback.isNotBlank()) {
            Surface(color = BankerEmerald.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
                Text(lastFeedback, modifier = Modifier.padding(10.dp), fontSize = 13.sp)
            }
        }

        if (activeItems.isEmpty()) {
            Card {
                Column(Modifier.padding(20.dp)) {
                    Text("Zero-Mistake Mastery Achieved!", fontWeight = FontWeight.Bold, color = BankerEmerald)
                    Text("Every question in ${selectedBucket.label} has been cleared cleanly.")
                }
            }
        } else {
            val current = activeItems.first()
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${current.question.subject.label} • Loops remaining: ${activeItems.size} • Past misses: ${current.wrongAttempts}",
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

@Composable
private fun AiMoodMockProfileScreen(state: BankerUiState, viewModel: BankerViewModel) {
    // Module 2: Mood Journal (10,000 chars)
    var selectedMood by remember { mutableStateOf(MoodType.MOTIVATED) }
    var journalText by remember { mutableStateOf("") }

    // Module 13: Mock Test AI Analysis
    var selectedPortal by remember { mutableStateOf(MockPortal.OLIVEBOARD) }
    var mockTitle by remember { mutableStateOf("") }
    var mockNotes by remember { mutableStateOf("") }
    var attachedMediaLabel by remember { mutableStateOf("") }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        attachedMediaLabel = uri?.lastPathSegment ?: ""
    }

    // Module 15: Personalized User Profile
    var nameInput by remember(state.profile.aspirantName) { mutableStateOf(state.profile.aspirantName) }
    var examInput by remember(state.profile.targetExam) { mutableStateOf(state.profile.targetExam) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Module 2: Mood Journal & AI Emotional Support
        item {
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    Button(onClick = {
                        viewModel.submitMoodEntry(selectedMood, journalText)
                        journalText = ""
                    }) {
                        Text("Get Empathetic AI Support")
                    }
                    state.moodEntries.firstOrNull()?.let { latest ->
                        Surface(color = BankerEmerald.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Text("${latest.mood.emoji} AI Coach for ${state.profile.aspirantName}", fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(latest.aiResponse, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        // Module 13: Mock Test AI Analysis
        item {
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    OutlinedTextField(
                        value = mockTitle,
                        onValueChange = { mockTitle = it },
                        label = { Text("Mock Name (e.g., IBPS PO Prelims Mock #4)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = { mediaPicker.launch("*/*") }) {
                        Text(
                            if (attachedMediaLabel.isBlank()) "Attach Screenshot / Screen Recording"
                            else "Attached: $attachedMediaLabel"
                        )
                    }
                    OutlinedTextField(
                        value = mockNotes,
                        onValueChange = { mockNotes = it },
                        label = { Text("Notes on wrong/skipped questions & time pressure") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = {
                        viewModel.analyzeMockTest(selectedPortal, mockTitle, attachedMediaLabel, mockNotes)
                        mockNotes = ""
                    }) {
                        Text("Analyze Mock Mistakes")
                    }
                    state.mockReports.firstOrNull()?.let { report ->
                        Surface(color = BankerNavy.copy(alpha = 0.06f), shape = RoundedCornerShape(8.dp)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${report.portal.label} • ${report.examTitle}", fontWeight = FontWeight.Bold)
                                Text("Repeated Mistakes:", fontWeight = FontWeight.SemiBold, color = BankerDanger)
                                report.repeatedMistakes.forEach { Text("• $it", fontSize = 12.sp) }
                                Text("New Mistakes:", fontWeight = FontWeight.SemiBold, color = BankerGold)
                                report.newMistakes.forEach { Text("• $it", fontSize = 12.sp) }
                                Text("Next Steps:", fontWeight = FontWeight.SemiBold, color = BankerEmerald)
                                report.nextSteps.forEach { Text("• $it", fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }
        }

        // Module 15: Personalized User Profile & App Metadata
        item {
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        label = { Text("Target Bank Exam") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = {
                        viewModel.updateProfile(
                            nameInput,
                            examInput,
                            state.profile.twoMinuteNudgeEnabled,
                            state.profile.dailyQuoteNotificationEnabled
                        )
                    }) {
                        Text("Save Profile")
                    }
                    HorizontalDivider()
                    Text(
                        "${AppMetadata.APP_NAME} ${AppMetadata.VERSION} • Created by ${AppMetadata.CREATOR} (${AppMetadata.CREATION_DATE})",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            }
        }
    }
}
