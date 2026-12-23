package com.sharmila.banker.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sharmila.banker.data.AiCoachEngine
import com.sharmila.banker.data.BankerRepository
import com.sharmila.banker.data.BankerStorage
import com.sharmila.banker.data.PersistedBankerData
import com.sharmila.banker.model.*
import com.sharmila.banker.notifications.MotivationAlarmReceiver
import com.sharmila.banker.update.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

data class BankerUiState(
    val profile: UserProfile = UserProfile(),
    val dailyActivityByDate: Map<String, Int> = emptyMap(),
    val selectedStreakPeriod: StreakPeriod = StreakPeriod.THIS_WEEK,
    val dailyQuote: String = BankerRepository.quoteForToday(),
    val selectedSubject: Subject = Subject.ENGLISH,
    val topics: List<StudyTopic> = BankerRepository.initialTopics(),
    val mcqIndexBySubject: Map<Subject, Int> = Subject.entries.associateWith { 0 },
    val mcqAttemptsByDate: Map<String, Map<String, McqAttemptRecord>> = emptyMap(),
    val currentMcqElapsedSeconds: Long = 0L,
    val mcqFeedback: String = "",
    val showCelebrationBurst: Boolean = false,
    val moodEntries: List<MoodEntry> = emptyList(),
    val moodValidationError: String = "",
    val revisionQueue: List<RevisionItem> = emptyList(),
    val mistakeSheet: List<MistakeRecord> = emptyList(),
    val mockReports: List<MockTestReport> = emptyList(),
    val mockValidationError: String = "",
    val profileSaveBanner: String = "",
    val timerMode: TimerMode = TimerMode.POMODORO_25,
    val timerSeconds: Long = 25 * 60L,
    val isTimerRunning: Boolean = false,
    val activeTopicIdForTimer: String? = null
) {
    fun todayIso(): String = LocalDate.now().toString()

    fun todayAttempts(): Map<String, McqAttemptRecord> = mcqAttemptsByDate[todayIso()].orEmpty()

    fun currentStreakCount(): Int {
        var count = 0
        var cursor = LocalDate.now()
        if ((dailyActivityByDate[cursor.toString()] ?: 0) == 0) {
            cursor = cursor.minusDays(1)
        }
        while ((dailyActivityByDate[cursor.toString()] ?: 0) > 0) {
            count++
            cursor = cursor.minusDays(1)
        }
        return count
    }

    fun streakPeriodTitle(): String {
        val today = LocalDate.now()
        val fmtMonthYr = DateTimeFormatter.ofPattern("MMMM yyyy")
        val fmtShort = DateTimeFormatter.ofPattern("dd MMM yyyy")
        return when (selectedStreakPeriod) {
            StreakPeriod.THIS_WEEK -> {
                val mon = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val sun = mon.plusDays(6)
                "${mon.format(fmtShort)} – ${sun.format(fmtShort)}"
            }
            StreakPeriod.LAST_WEEK -> {
                val mon = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)
                val sun = mon.plusDays(6)
                "${mon.format(fmtShort)} – ${sun.format(fmtShort)}"
            }
            StreakPeriod.THIS_MONTH -> YearMonth.from(today).format(fmtMonthYr)
            StreakPeriod.LAST_MONTH -> YearMonth.from(today).minusMonths(1).format(fmtMonthYr)
        }
    }

    fun streakPointsForSelectedPeriod(): List<DailyStreakPoint> {
        val today = LocalDate.now()
        val dayShortFmt = DateTimeFormatter.ofPattern("EEE")
        val fullFmt = DateTimeFormatter.ofPattern("dd MMM (EEE), yyyy")

        return when (selectedStreakPeriod) {
            StreakPeriod.THIS_WEEK -> {
                val mon = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                (0L..6L).map { offset ->
                    val d = mon.plusDays(offset)
                    val iso = d.toString()
                    DailyStreakPoint(
                        dayLabel = "${d.format(dayShortFmt)}\n${d.dayOfMonth}",
                        fullDateLabel = d.format(fullFmt),
                        completedQuests = dailyActivityByDate[iso] ?: 0,
                        dateIso = iso
                    )
                }
            }
            StreakPeriod.LAST_WEEK -> {
                val mon = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)
                (0L..6L).map { offset ->
                    val d = mon.plusDays(offset)
                    val iso = d.toString()
                    DailyStreakPoint(
                        dayLabel = "${d.format(dayShortFmt)}\n${d.dayOfMonth}",
                        fullDateLabel = d.format(fullFmt),
                        completedQuests = dailyActivityByDate[iso] ?: 0,
                        dateIso = iso
                    )
                }
            }
            StreakPeriod.THIS_MONTH -> buildMonthWeeklyBuckets(YearMonth.from(today))
            StreakPeriod.LAST_MONTH -> buildMonthWeeklyBuckets(YearMonth.from(today).minusMonths(1))
        }
    }

    private fun buildMonthWeeklyBuckets(ym: YearMonth): List<DailyStreakPoint> {
        val daysInMonth = ym.lengthOfMonth()
        val monthShort = ym.format(DateTimeFormatter.ofPattern("MMM yyyy"))
        val ranges = listOf(1..7, 8..14, 15..21, 22..daysInMonth)
        return ranges.mapIndexed { idx, range ->
            var sum = 0
            for (day in range) {
                val iso = ym.atDay(day).toString()
                sum += dailyActivityByDate[iso] ?: 0
            }
            DailyStreakPoint(
                dayLabel = "W${idx + 1}\n${range.first}-${range.last}",
                fullDateLabel = "Week ${idx + 1} (${range.first}–${range.last} $monthShort)",
                completedQuests = sum,
                dateIso = ym.atDay(range.first).toString()
            )
        }
    }

    fun overallProgress(): Float {
        if (topics.isEmpty()) return 0f
        return topics.count { it.isCompleted }.toFloat() / topics.size.toFloat()
    }

    fun subjectProgress(subject: Subject): Float {
        val list = topics.filter { it.subject == subject }
        if (list.isEmpty()) return 0f
        return list.count { it.isCompleted }.toFloat() / list.size.toFloat()
    }
}

class BankerViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = BankerStorage(application.applicationContext)
    private val _uiState: MutableStateFlow<BankerUiState>
    val uiState: StateFlow<BankerUiState>
    private val _isDarkMode: MutableStateFlow<Boolean>
    val isDarkMode: StateFlow<Boolean>
    private val _mcqElapsedSeconds = MutableStateFlow(0L)
    val mcqElapsedSeconds: StateFlow<Long> = _mcqElapsedSeconds.asStateFlow()
    private var isStudyTabActive = false
    private val _updateState = MutableStateFlow(AppUpdateUiState())
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    private var timerJob: Job? = null
    private var mcqTimerJob: Job? = null

    init {
        val saved = storage.load()
        _uiState = MutableStateFlow(
            BankerUiState(
                profile = saved.profile,
                dailyActivityByDate = saved.dailyActivityByDate,
                topics = saved.topics,
                mcqAttemptsByDate = saved.mcqAttemptsByDate,
                moodEntries = saved.moodEntries,
                revisionQueue = saved.revisionQueue,
                mistakeSheet = saved.mistakeSheet,
                mockReports = saved.mockReports
            )
        )
        uiState = _uiState.asStateFlow()
        _isDarkMode = MutableStateFlow(saved.profile.isDarkMode)
        isDarkMode = _isDarkMode.asStateFlow()
        checkForAppUpdate(silent = true)
    }

    private fun persist(state: BankerUiState) {
        val snapshot = PersistedBankerData(
            profile = state.profile,
            dailyActivityByDate = state.dailyActivityByDate,
            topics = state.topics,
            mcqAttemptsByDate = state.mcqAttemptsByDate,
            moodEntries = state.moodEntries,
            revisionQueue = state.revisionQueue,
            mistakeSheet = state.mistakeSheet,
            mockReports = state.mockReports
        )
        viewModelScope.launch(Dispatchers.IO) {
            storage.save(snapshot)
        }
    }

    private fun incrementTodayActivity(map: Map<String, Int>, delta: Int = 1): Map<String, Int> {
        val today = LocalDate.now().toString()
        val current = map[today] ?: 0
        return map + (today to (current + delta))
    }

    fun setStudyTabActive(active: Boolean) {
        isStudyTabActive = active
        if (active) {
            if (mcqTimerJob?.isActive != true) startMcqQuestionTimer()
        } else {
            mcqTimerJob?.cancel()
            mcqTimerJob = null
        }
    }

    private fun startMcqQuestionTimer() {
        mcqTimerJob?.cancel()
        _mcqElapsedSeconds.value = 0L
        if (!isStudyTabActive) return
        mcqTimerJob = viewModelScope.launch {
            while (isStudyTabActive) {
                delay(1000L)
                val st = _uiState.value
                val subj = st.selectedSubject
                val mcqs = BankerRepository.dailyMcqsForDate(subj)
                val idx = st.mcqIndexBySubject[subj] ?: 0
                val q = mcqs.getOrNull(idx)
                val alreadyAnswered = q != null && st.todayAttempts().containsKey(q.id)
                if (!alreadyAnswered) {
                    _mcqElapsedSeconds.value = _mcqElapsedSeconds.value + 1L
                }
            }
        }
    }

    fun selectStreakPeriod(period: StreakPeriod) {
        _uiState.update { it.copy(selectedStreakPeriod = period) }
    }

    fun selectSubject(subject: Subject) {
        _uiState.update { it.copy(selectedSubject = subject, mcqFeedback = "", showCelebrationBurst = false) }
        startMcqQuestionTimer()
    }

    fun updateProfile(
        name: String,
        targetExam: String,
        motivationHour: Int,
        motivationMinute: Int,
        geminiApiKey: String
    ) {
        _uiState.update { state ->
            val updatedProfile = state.profile.copy(
                aspirantName = name.trim().ifBlank { "Aspirant" },
                targetExam = targetExam.trim().ifBlank { "IBPS PO / SBI PO" },
                motivationHour = motivationHour.coerceIn(0, 23),
                motivationMinute = motivationMinute.coerceIn(0, 59),
                geminiApiKey = geminiApiKey.trim()
            )
            val next = state.copy(
                profile = updatedProfile,
                profileSaveBanner = "Profile & motivation alarm (${String.format("%02d:%02d", updatedProfile.motivationHour, updatedProfile.motivationMinute)}) saved successfully! ✅"
            )
            persist(next)
            next
        }
        MotivationAlarmReceiver.scheduleDailyMotivation(
            getApplication<Application>().applicationContext,
            motivationHour.coerceIn(0, 23),
            motivationMinute.coerceIn(0, 59)
        )
    }

    fun updateMotivationTime(hour: Int, minute: Int) {
        val p = _uiState.value.profile
        updateProfile(p.aspirantName, p.targetExam, hour, minute, p.geminiApiKey)
    }

    fun submitMoodEntry(mood: MoodType, journalText: String) {
        val trimmed = journalText.trim().take(10_000)
        if (trimmed.isBlank()) {
            _uiState.update {
                it.copy(moodValidationError = "Please write your thoughts in the Mood Journal before requesting AI support.")
            }
            return
        }
        val name = _uiState.value.profile.aspirantName
        val aiSupport = AiCoachEngine.generateEmotionalSupport(name, mood, trimmed)
        val entry = MoodEntry(mood = mood, journalText = trimmed, aiResponse = aiSupport)
        _uiState.update { state ->
            val next = state.copy(
                moodEntries = listOf(entry) + state.moodEntries,
                moodValidationError = ""
            )
            persist(next)
            next
        }
    }

    fun answerDailyMcq(question: McqQuestion, selectedOption: Int) {
        val state = _uiState.value
        val today = state.todayIso()
        val existingToday = state.mcqAttemptsByDate[today].orEmpty()
        if (existingToday.containsKey(question.id)) return

        val name = state.profile.aspirantName
        val isCorrect = selectedOption == question.correctIndex
        val duration = _mcqElapsedSeconds.value.coerceAtLeast(1L)
        val subjectQuestions = BankerRepository.dailyMcqsForDate(question.subject)

        val record = McqAttemptRecord(
            questionId = question.id,
            subject = question.subject,
            selectedOption = selectedOption,
            isCorrect = isCorrect,
            durationSeconds = duration,
            dateIso = today
        )
        val updatedTodayMap = existingToday + (question.id to record)
        val updatedAttemptsByDate = state.mcqAttemptsByDate + (today to updatedTodayMap)
        val answeredCount = subjectQuestions.count { updatedTodayMap.containsKey(it.id) }

        val celebratoryEmojis = listOf("🎉🎊🥳", "🏆✨🎉", "🚀🎯🎉", "🌟👏🎊", "🔥🥳🎉")
        val burst = celebratoryEmojis[answeredCount % celebratoryEmojis.size]

        val feedback = if (isCorrect) {
            val base = "$burst Brilliant work, $name! Correct in ${duration}s! ${question.explanation}"
            if (answeredCount == subjectQuestions.size) {
                "$base\n\n🏆 All 5 daily ${question.subject.label} MCQs complete for today! Next recommended topic: ${question.subject.nextMainTopic}. Fresh questions unlock tomorrow!"
            } else {
                base
            }
        } else {
            "Keep going, $name (${duration}s) — mistakes build exam memory! Correct answer: '${question.options[question.correctIndex]}'. ${question.explanation}\nSaved to your ${question.subject.label} Mistake Sheet & Weekly Revision queue."
        }

        // Queue missed question in BOTH Yesterday & One-Week / Weekend Revision + Permanent Mistake Sheet
        var updatedRevision = state.revisionQueue
        var updatedMistakes = state.mistakeSheet
        if (!isCorrect) {
            if (updatedRevision.none { it.question.id == question.id && it.bucket == RevisionBucket.YESTERDAY && !it.mastered }) {
                updatedRevision = updatedRevision + RevisionItem(question = question, bucket = RevisionBucket.YESTERDAY, wrongAttempts = 1)
            }
            if (updatedRevision.none { it.question.id == question.id && it.bucket == RevisionBucket.ONE_WEEK && !it.mastered }) {
                updatedRevision = updatedRevision + RevisionItem(question = question, bucket = RevisionBucket.ONE_WEEK, wrongAttempts = 1)
            }
            updatedMistakes = listOf(
                MistakeRecord(
                    subject = question.subject,
                    source = "Daily MCQ",
                    title = "${question.topicTag}: ${question.question.take(70)}",
                    mistakeDetail = "Selected: ${question.options.getOrElse(selectedOption) { "N/A" }} (${duration}s)",
                    correctionNote = "Correct: ${question.options[question.correctIndex]} — ${question.explanation}",
                    dateIso = today
                )
            ) + updatedMistakes
        }

        _uiState.update { st ->
            val next = st.copy(
                mcqAttemptsByDate = updatedAttemptsByDate,
                mcqFeedback = feedback,
                showCelebrationBurst = isCorrect,
                revisionQueue = updatedRevision,
                mistakeSheet = updatedMistakes,
                dailyActivityByDate = incrementTodayActivity(st.dailyActivityByDate, 1)
            )
            persist(next)
            next
        }
    }

    fun nextMcq(subject: Subject) {
        val total = BankerRepository.dailyMcqsForDate(subject).size.coerceAtLeast(1)
        _uiState.update { state ->
            val current = state.mcqIndexBySubject[subject] ?: 0
            val next = (current + 1) % total
            state.copy(
                mcqIndexBySubject = state.mcqIndexBySubject + (subject to next),
                mcqFeedback = "",
                showCelebrationBurst = false
            )
        }
        startMcqQuestionTimer()
    }

    fun addDynamicTopic(subject: Subject, title: String, startIso: String, endIso: String) {
        if (title.isBlank()) return
        val newTopic = StudyTopic(
            subject = subject,
            title = title.trim(),
            startDateIso = startIso.ifBlank { LocalDate.now().toString() },
            targetEndDateIso = endIso.ifBlank { LocalDate.now().plusDays(3).toString() }
        )
        _uiState.update { state ->
            val next = state.copy(topics = listOf(newTopic) + state.topics)
            persist(next)
            next
        }
    }

    fun toggleTopicComplete(topicId: String) {
        _uiState.update { state ->
            var becameCompleted = false
            val updated = state.topics.map { topic ->
                if (topic.id == topicId) {
                    becameCompleted = !topic.isCompleted
                    topic.copy(isCompleted = !topic.isCompleted)
                } else topic
            }
            val next = state.copy(
                topics = updated,
                dailyActivityByDate = if (becameCompleted) incrementTodayActivity(state.dailyActivityByDate, 1) else state.dailyActivityByDate
            )
            persist(next)
            next
        }
    }

    fun logDelayReasonAndAnalyze(topicId: String, reason: String) {
        if (reason.isBlank()) return
        val name = _uiState.value.profile.aspirantName
        _uiState.update { state ->
            val updated = state.topics.map { topic ->
                if (topic.id == topicId) {
                    val plan = AiCoachEngine.analyzeDelayRootCause(name, topic, reason.trim())
                    topic.copy(delayReason = reason.trim(), aiCorrectionPlan = plan)
                } else topic
            }
            val next = state.copy(topics = updated)
            persist(next)
            next
        }
    }

    fun attemptRevisionItem(item: RevisionItem, selectedOption: Int): String {
        val name = _uiState.value.profile.aspirantName
        val isCorrect = selectedOption == item.question.correctIndex
        _uiState.update { state ->
            val remaining = state.revisionQueue.filterNot { it.question.id == item.question.id && it.bucket == item.bucket }
            val newQueue = if (isCorrect) {
                remaining + item.copy(mastered = true)
            } else {
                remaining + item.copy(wrongAttempts = item.wrongAttempts + 1, mastered = false)
            }
            val next = state.copy(
                revisionQueue = newQueue,
                dailyActivityByDate = if (isCorrect) incrementTodayActivity(state.dailyActivityByDate, 1) else state.dailyActivityByDate
            )
            persist(next)
            next
        }
        return if (isCorrect) {
            "🎉 Mastered with zero mistakes, $name! ${item.question.explanation}"
        } else {
            "Looped back into your ${item.bucket.label} queue! Review: ${item.question.explanation}"
        }
    }

    fun analyzeMockTest(
        portal: MockPortal,
        subject: Subject,
        examTitle: String,
        attachmentName: String,
        attachmentMeta: String,
        notes: String
    ) {
        if (notes.isBlank() && attachmentName.isBlank()) {
            _uiState.update {
                it.copy(mockValidationError = "Please attach a mock screenshot/screen recording or enter your mock notes before analyzing.")
            }
            return
        }

        val name = _uiState.value.profile.aspirantName
        val report = AiCoachEngine.analyzeMockTest(name, portal, subject, examTitle, attachmentName, attachmentMeta, notes)

        // Automatically record mock mistakes into the Permanent Mistake Sheet AND queue a Weekly Revision card
        val newMistake = MistakeRecord(
            subject = subject,
            source = "${portal.label} Mock",
            title = report.examTitle,
            mistakeDetail = report.repeatedMistakes.joinToString(" | "),
            correctionNote = report.nextSteps.firstOrNull().orEmpty(),
            dateIso = LocalDate.now().toString()
        )

        val mockRevisionQ = McqQuestion(
            id = "mock_${report.id.take(8)}",
            subject = subject,
            question = "[${portal.label} Mock Review — ${report.examTitle}] Which action fixes your flagged mistake: '${notes.trim().ifBlank { attachmentName }.take(80)}'?",
            options = listOf(
                report.nextSteps.firstOrNull() ?: "Re-solve skipped/wrong questions untimed",
                "Skip reviewing wrong mock questions and jump straight to the next mock",
                "Guess 50-50 options faster to increase attempts",
                "Ignore weak topics until the final exam week"
            ),
            correctIndex = 0,
            explanation = "Logged from ${portal.label} (${report.examTitle}): ${report.nextSteps.joinToString(" ")}",
            topicTag = "${portal.label} Mock Mistake"
        )

        _uiState.update { state ->
            val next = state.copy(
                mockReports = listOf(report) + state.mockReports,
                mockValidationError = "",
                mistakeSheet = listOf(newMistake) + state.mistakeSheet,
                revisionQueue = state.revisionQueue + RevisionItem(question = mockRevisionQ, bucket = RevisionBucket.ONE_WEEK, wrongAttempts = 1),
                dailyActivityByDate = incrementTodayActivity(state.dailyActivityByDate, 1)
            )
            persist(next)
            next
        }
    }

    fun setTimerMode(mode: TimerMode) {
        stopTimerJob()
        _uiState.update {
            it.copy(
                timerMode = mode,
                timerSeconds = if (mode == TimerMode.POMODORO_25) 25 * 60L else 0L,
                isTimerRunning = false
            )
        }
    }

    fun adjustTimerMinutes(deltaMinutes: Int) {
        _uiState.update { state ->
            val nextSec = (state.timerSeconds + deltaMinutes * 60L).coerceAtLeast(60L)
            state.copy(timerSeconds = nextSec)
        }
    }

    fun selectActiveTopicForTimer(topicId: String?) {
        _uiState.update { it.copy(activeTopicIdForTimer = topicId) }
    }

    fun toggleTimerRunning() {
        if (_uiState.value.isTimerRunning) {
            stopTimerJob()
            _uiState.update { it.copy(isTimerRunning = false) }
        } else {
            _uiState.update { it.copy(isTimerRunning = true) }
            timerJob = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    _uiState.update { state ->
                        val nextSeconds = when (state.timerMode) {
                            TimerMode.POMODORO_25 -> (state.timerSeconds - 1L).coerceAtLeast(0L)
                            TimerMode.STOPWATCH -> state.timerSeconds + 1L
                        }
                        val updatedTopics = state.topics.map { topic ->
                            if (topic.id == state.activeTopicIdForTimer && !topic.isCompleted) {
                                topic.copy(cumulativeSeconds = topic.cumulativeSeconds + 1L)
                            } else topic
                        }
                        val finished = state.timerMode == TimerMode.POMODORO_25 && nextSeconds == 0L
                        if (finished) stopTimerJob()
                        val next = state.copy(
                            timerSeconds = nextSeconds,
                            topics = updatedTopics,
                            isTimerRunning = !finished
                        )
                        if (nextSeconds % 15L == 0L || finished) persist(next)
                        next
                    }
                }
            }
        }
    }

    fun completeTimerSession(extraSeconds: Long = 0L) {
        stopTimerJob()
        _uiState.update { state ->
            val updatedTopics = if (extraSeconds > 0L && state.activeTopicIdForTimer != null) {
                state.topics.map { topic ->
                    if (topic.id == state.activeTopicIdForTimer) {
                        topic.copy(cumulativeSeconds = topic.cumulativeSeconds + extraSeconds)
                    } else topic
                }
            } else state.topics

            val next = state.copy(
                isTimerRunning = false,
                timerSeconds = if (state.timerMode == TimerMode.POMODORO_25) 25 * 60L else 0L,
                topics = updatedTopics,
                dailyActivityByDate = incrementTodayActivity(state.dailyActivityByDate, 1)
            )
            persist(next)
            next
        }
    }

    private fun stopTimerJob() {
        timerJob?.cancel()
        timerJob = null
    }

    fun exportStudyBackup(): String {
        val s = _uiState.value
        return storage.exportJson(
            PersistedBankerData(
                profile = s.profile,
                dailyActivityByDate = s.dailyActivityByDate,
                topics = s.topics,
                mcqAttemptsByDate = s.mcqAttemptsByDate,
                moodEntries = s.moodEntries,
                revisionQueue = s.revisionQueue,
                mistakeSheet = s.mistakeSheet,
                mockReports = s.mockReports
            )
        )
    }

    fun restoreStudyBackup(json: String): Boolean {
        val restored = storage.parseBackupJson(json) ?: return false
        _isDarkMode.value = restored.profile.isDarkMode
        viewModelScope.launch(Dispatchers.IO) { storage.save(restored) }
        _uiState.update {
            it.copy(
                profile = restored.profile,
                dailyActivityByDate = restored.dailyActivityByDate,
                topics = restored.topics,
                mcqAttemptsByDate = restored.mcqAttemptsByDate,
                moodEntries = restored.moodEntries,
                revisionQueue = restored.revisionQueue,
                mistakeSheet = restored.mistakeSheet,
                mockReports = restored.mockReports,
                profileSaveBanner = "Study backup restored successfully! All quizzes, streaks & mistakes loaded."
            )
        }
        return true
    }


    fun toggleDarkMode() {
        val nextDark = !_uiState.value.profile.isDarkMode
        _isDarkMode.value = nextDark
        _uiState.update { state ->
            state.copy(profile = state.profile.copy(isDarkMode = nextDark))
        }
        persist(_uiState.value)
    }


    fun checkForAppUpdate(silent: Boolean = false) {
        if (_updateState.value.isChecking || _updateState.value.isDownloading) return
        _updateState.update {
            it.copy(
                isChecking = true,
                errorMessage = "",
                statusMessage = if (silent) it.statusMessage else "Checking GitHub releases..."
            )
        }
        viewModelScope.launch {
            val result = AppUpdater.checkLatestRelease(AppMetadata.VERSION)
            result.onSuccess { info ->
                if (info != null) {
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            updateInfo = info,
                            statusMessage = "Update ${info.latestTag} is ready to install.",
                            errorMessage = ""
                        )
                    }
                } else {
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            updateInfo = null,
                            statusMessage = if (silent) "" else "Banker ${AppMetadata.VERSION} is up to date.",
                            errorMessage = ""
                        )
                    }
                }
            }.onFailure { err ->
                _updateState.update {
                    it.copy(
                        isChecking = false,
                        statusMessage = "",
                        errorMessage = if (silent) "" else (err.message ?: "Could not check for updates.")
                    )
                }
            }
        }
    }

    fun downloadLatestUpdate(onApkReady: (java.io.File) -> Unit) {
        val info = _updateState.value.updateInfo ?: return
        if (_updateState.value.isDownloading) return
        _updateState.update {
            it.copy(
                isDownloading = true,
                downloadProgress = 0,
                errorMessage = "",
                statusMessage = "Downloading ${info.apkFileName}..."
            )
        }
        viewModelScope.launch {
            val result = AppUpdater.downloadApk(
                context = getApplication(),
                info = info,
                onProgress = { pct ->
                    _updateState.update { it.copy(downloadProgress = pct) }
                }
            )
            result.onSuccess { file ->
                _updateState.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = 100,
                        statusMessage = "Downloaded ${info.latestTag}. Launching installer..."
                    )
                }
                onApkReady(file)
            }.onFailure { err ->
                _updateState.update {
                    it.copy(
                        isDownloading = false,
                        errorMessage = err.message ?: "APK download failed."
                    )
                }
            }
        }
    }

}
