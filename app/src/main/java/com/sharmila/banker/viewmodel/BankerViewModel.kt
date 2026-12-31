package com.sharmila.banker.viewmodel

import android.app.Application
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sharmila.banker.ai.GeminiApiClient
import com.sharmila.banker.data.AiCoachEngine
import com.sharmila.banker.data.BankerRepository
import com.sharmila.banker.data.BankerStorage
import com.sharmila.banker.data.PersistedBankerData
import com.sharmila.banker.model.*
import com.sharmila.banker.notifications.MotivationAlarmReceiver
import com.sharmila.banker.service.AlarmSoundHelper
import com.sharmila.banker.widget.CountdownWidgetProvider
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
    val studySecondsByDate: Map<String, Long> = emptyMap(),
    val selectedStreakPeriod: StreakPeriod = StreakPeriod.THIS_WEEK,
    val dailyQuote: String = BankerRepository.quoteForToday(),
    val selectedSubject: Subject = Subject.ENGLISH,
    val startedQuizSubjects: Set<Subject> = emptySet(),
    val topics: List<StudyTopic> = BankerRepository.initialTopics(),
    val mcqIndexBySubject: Map<Subject, Int> = Subject.entries.associateWith { 0 },
    val mcqAttemptsByDate: Map<String, Map<String, McqAttemptRecord>> = emptyMap(),
    val currentMcqElapsedSeconds: Long = 0L,
    val mcqFeedback: String = "",
    val showCelebrationBurst: Boolean = false,
    val moodEntries: List<MoodEntry> = emptyList(),
    val moodValidationError: String = "",
    val hideMoodPreview: Boolean = true,
    val revisionQueue: List<RevisionItem> = emptyList(),
    val mistakeSheet: List<MistakeRecord> = emptyList(),
    val mockReports: List<MockTestReport> = emptyList(),
    val mockValidationError: String = "",
    val isAnalyzingMock: Boolean = false,
    val hideMockPreview: Boolean = true,
    val studyMaterialSession: StudyMaterialSession? = null,
    val savedAiQuizzes: List<SavedAiQuizRecord> = emptyList(),
    val isAnalyzingMaterial: Boolean = false,
    val materialGenProgress: Int = 0,
    val materialError: String = "",
    val materialFeedback: String = "",
    val flashcards: List<FlashcardItem> = BankerRepository.initialFlashcards(),
    val selectedFlashcardDeck: FlashcardDeckType = FlashcardDeckType.QUANT_FORMULAS,
    val isGeneratingFlashcards: Boolean = false,
    val flashcardError: String = "",
    val flashcardStatusBanner: String = "",
    val activeFlashcardExplanation: String = "",
    val isExplainingFlashcard: Boolean = false,
    val profileSaveBanner: String = "",
    val timerMode: TimerMode = TimerMode.POMODORO_25,
    val timerSeconds: Long = 25 * 60L,
    val isTimerRunning: Boolean = false,
    val isTimerAlarmRinging: Boolean = false,
    val activeTopicIdForTimer: String? = null,
    val customTimers: List<CustomTimerPreset> = BankerSeedDefaults.defaultCustomTimers(),
    val selectedTimerLabel: String = "Focus Session",
    val selectedTimerInitialSeconds: Long = 25 * 60L,
    val isFlipClockFullscreen: Boolean = false,
    val syllabusUnits: List<SyllabusUnitItem> = BankerSeedDefaults.defaultSyllabusUnits(),
    val activeSyllabusTarget: ActiveSyllabusTarget? = null,
    val isGeneratingMore: Boolean = false,
    val moreGenProgress: Int = 0,
    val countdowns: List<CountdownItem> = BankerSeedDefaults.defaultCountdowns()
) {
    fun todayIso(): String = LocalDate.now().toString()

    fun todayAttempts(): Map<String, McqAttemptRecord> = mcqAttemptsByDate[todayIso()].orEmpty()

    /** Bug #3: IDs answered on PREVIOUS days (never today) so today's 5 questions never repeat past days! */
    fun pastAnsweredIds(): Set<String> {
        val today = todayIso()
        return mcqAttemptsByDate
            .filterKeys { it != today }
            .values
            .flatMap { it.keys }
            .toSet()
    }

    fun dailyMcqsForSubject(subject: Subject): List<McqQuestion> {
        return BankerRepository.dailyMcqsForDate(
            subject = subject,
            date = LocalDate.now(),
            pastAnsweredIds = pastAnsweredIds()
        )
    }

    fun currentStreakCount(): Int {
        var count = 0
        var cursor = LocalDate.now()
        val todayCount = mcqAttemptsByDate[cursor.toString()]?.size ?: 0
        if (todayCount == 0) {
            cursor = cursor.minusDays(1)
        }
        while ((mcqAttemptsByDate[cursor.toString()]?.size ?: 0) > 0) {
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

    private fun datesInSelectedPeriod(): List<LocalDate> {
        val today = LocalDate.now()
        return when (selectedStreakPeriod) {
            StreakPeriod.THIS_WEEK -> {
                val mon = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                (0L..6L).map { mon.plusDays(it) }
            }
            StreakPeriod.LAST_WEEK -> {
                val mon = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)
                (0L..6L).map { mon.plusDays(it) }
            }
            StreakPeriod.THIS_MONTH -> {
                val ym = YearMonth.from(today)
                (1..ym.lengthOfMonth()).map { ym.atDay(it) }
            }
            StreakPeriod.LAST_MONTH -> {
                val ym = YearMonth.from(today).minusMonths(1)
                (1..ym.lengthOfMonth()).map { ym.atDay(it) }
            }
        }
    }

    fun periodMetricsForSelectedPeriod(): PeriodStudyMetrics {
        var totalSec = 0L
        var totalQ = 0
        var correctQ = 0
        var wrongQ = 0
        datesInSelectedPeriod().forEach { date ->
            val iso = date.toString()
            totalSec += studySecondsByDate[iso] ?: 0L
            val attempts = mcqAttemptsByDate[iso].orEmpty().values
            totalQ += attempts.size
            correctQ += attempts.count { it.isCorrect }
            wrongQ += attempts.count { !it.isCorrect }
        }
        return PeriodStudyMetrics(
            totalStudySeconds = totalSec,
            totalQuestions = totalQ,
            correctQuestions = correctQ,
            wrongQuestions = wrongQ
        )
    }

    /** Bug #10 Fix: Plot real Quiz/MCQ questions attempted per day (never inflated by Timer Start/Complete!). */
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
                        completedQuests = mcqAttemptsByDate[iso]?.size ?: 0,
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
                        completedQuests = mcqAttemptsByDate[iso]?.size ?: 0,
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
                sum += mcqAttemptsByDate[iso]?.size ?: 0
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
        val list = syllabusUnits.filter { it.subject == subject }
        if (list.isEmpty()) return 0f
        return list.map { it.progressFraction() }.average().toFloat()
    }

    fun syllabusSubjectProgress(subject: Subject): Float = subjectProgress(subject)

    fun syllabusOverallProgress(): Float {
        if (syllabusUnits.isEmpty()) return 0f
        return syllabusUnits.map { it.progressFraction() }.average().toFloat()
    }

    fun syllabusSubjectSeconds(subject: Subject): Long =
        syllabusUnits.filter { it.subject == subject }.sumOf { it.totalSeconds() }

    fun syllabusTotalSeconds(): Long =
        syllabusUnits.sumOf { it.totalSeconds() } + studySecondsByDate.values.sum()
}

class BankerViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = BankerStorage(application.applicationContext)
    private val _uiState: MutableStateFlow<BankerUiState>
    val uiState: StateFlow<BankerUiState>
    private val _isDarkMode: MutableStateFlow<Boolean>
    val isDarkMode: StateFlow<Boolean>
    private val _mcqElapsedSeconds = MutableStateFlow(0L)
    val mcqElapsedSeconds: StateFlow<Long> = _mcqElapsedSeconds.asStateFlow()
    private val _materialElapsedSeconds = MutableStateFlow(0L)
    val materialElapsedSeconds: StateFlow<Long> = _materialElapsedSeconds.asStateFlow()
    private val _materialSessionTotalSeconds = MutableStateFlow(0L)
    val materialSessionTotalSeconds: StateFlow<Long> = _materialSessionTotalSeconds.asStateFlow()
    private var isStudyTabActive = false
    private val _updateState = MutableStateFlow(AppUpdateUiState())
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    private var timerJob: Job? = null
    private var activeTimerRingtone: Ringtone? = null
    private var alarmAutoStopJob: Job? = null
    private var mcqTimerJob: Job? = null
    private var materialTimerJob: Job? = null

    init {
        val saved = storage.load()
        _uiState = MutableStateFlow(
            BankerUiState(
                profile = saved.profile,
                dailyActivityByDate = saved.dailyActivityByDate,
                studySecondsByDate = saved.studySecondsByDate,
                topics = saved.topics,
                mcqAttemptsByDate = saved.mcqAttemptsByDate,
                moodEntries = saved.moodEntries,
                revisionQueue = saved.revisionQueue,
                mistakeSheet = saved.mistakeSheet,
                mockReports = saved.mockReports,
                flashcards = saved.flashcards,
                savedAiQuizzes = saved.savedAiQuizzes,
                customTimers = saved.customTimers,
                syllabusUnits = saved.syllabusUnits,
                countdowns = saved.countdowns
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
            studySecondsByDate = state.studySecondsByDate,
            topics = state.topics,
            mcqAttemptsByDate = state.mcqAttemptsByDate,
            moodEntries = state.moodEntries,
            revisionQueue = state.revisionQueue,
            mistakeSheet = state.mistakeSheet,
            mockReports = state.mockReports,
            flashcards = state.flashcards,
            savedAiQuizzes = state.savedAiQuizzes,
            customTimers = state.customTimers,
            syllabusUnits = state.syllabusUnits,
            countdowns = state.countdowns
        )
        viewModelScope.launch(Dispatchers.IO) {
            storage.save(snapshot)
            CountdownWidgetProvider.refreshAllWidgets(getApplication())
        }
    }

    private fun incrementTodayStudySeconds(map: Map<String, Long>, deltaSec: Long): Map<String, Long> {
        if (deltaSec <= 0L) return map
        val today = LocalDate.now().toString()
        val current = map[today] ?: 0L
        return map + (today to (current + deltaSec))
    }

    fun setStudyTabActive(active: Boolean) {
        isStudyTabActive = active
        if (active) {
            val st = _uiState.value
            if (st.startedQuizSubjects.contains(st.selectedSubject) && mcqTimerJob?.isActive != true) {
                startMcqQuestionTimer()
            }
        } else {
            mcqTimerJob?.cancel()
            mcqTimerJob = null
        }
    }

    fun startDailyQuiz(subject: Subject) {
        _uiState.update {
            it.copy(
                selectedSubject = subject,
                startedQuizSubjects = it.startedQuizSubjects + subject,
                mcqFeedback = "",
                showCelebrationBurst = false
            )
        }
        startMcqQuestionTimer()
    }

    private fun startMcqQuestionTimer() {
        mcqTimerJob?.cancel()
        _mcqElapsedSeconds.value = 0L
        val currentState = _uiState.value
        if (!isStudyTabActive || !currentState.startedQuizSubjects.contains(currentState.selectedSubject)) return
        mcqTimerJob = viewModelScope.launch {
            while (isStudyTabActive) {
                delay(1000L)
                val st = _uiState.value
                val subj = st.selectedSubject
                if (!st.startedQuizSubjects.contains(subj)) break
                val mcqs = st.dailyMcqsForSubject(subj)
                val idx = st.mcqIndexBySubject[subj] ?: 0
                val q = mcqs.getOrNull(idx)
                val alreadyAnswered = q != null && st.todayAttempts().containsKey(q.id)
                if (!alreadyAnswered) {
                    _mcqElapsedSeconds.value = _mcqElapsedSeconds.value + 1L
                }
            }
        }
    }

    private fun startMaterialMcqTimer() {
        materialTimerJob?.cancel()
        _materialElapsedSeconds.value = 0L
        resumeMaterialMcqTimer()
    }

    private fun resumeMaterialMcqTimer() {
        materialTimerJob?.cancel()
        materialTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val session = _uiState.value.studyMaterialSession ?: break
                if (!session.isStarted || session.isPaused || session.isSubmitted) continue
                _materialSessionTotalSeconds.value = _materialSessionTotalSeconds.value + 1L
                val q = session.questions.getOrNull(session.currentQuestionIndex) ?: break
                if (!session.attempts.containsKey(q.id)) {
                    _materialElapsedSeconds.value = _materialElapsedSeconds.value + 1L
                }
            }
        }
    }

    private fun stopMaterialMcqTimer() {
        materialTimerJob?.cancel()
        materialTimerJob = null
    }

    private fun formatSecMmSs(sec: Long): String {
        val m = sec / 60L
        val s = sec % 60L
        return String.format("%02d:%02d sec", m, s)
    }

    fun selectStreakPeriod(period: StreakPeriod) {
        _uiState.update { it.copy(selectedStreakPeriod = period) }
    }

    fun selectSubject(subject: Subject) {
        _uiState.update { it.copy(selectedSubject = subject, mcqFeedback = "", showCelebrationBurst = false) }
        if (_uiState.value.startedQuizSubjects.contains(subject)) {
            startMcqQuestionTimer()
        } else {
            mcqTimerJob?.cancel()
            mcqTimerJob = null
            _mcqElapsedSeconds.value = 0L
        }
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
                targetExam = targetExam.trim().ifBlank { "IBPS PO / SBI PO 2027" },
                motivationHour = motivationHour.coerceIn(0, 23),
                motivationMinute = motivationMinute.coerceIn(0, 59),
                geminiApiKey = geminiApiKey.trim()
            )
            val next = state.copy(
                profile = updatedProfile,
                profileSaveBanner = "Profile & motivation alarm (${String.format("%02d:%02d", updatedProfile.motivationHour, updatedProfile.motivationMinute)}) saved! ✅"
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

    fun testGeminiApiKey(apiKeyInput: String) {
        val keyToTest = apiKeyInput.trim().ifBlank { _uiState.value.profile.geminiApiKey }
        if (keyToTest.isBlank()) {
            _uiState.update { it.copy(profileSaveBanner = "⚠️ Paste your Gemini AI Studio API key first.") }
            return
        }
        _uiState.update { it.copy(profileSaveBanner = "Testing Gemini API key...") }
        viewModelScope.launch {
            val res = GeminiApiClient.testApiKey(keyToTest)
            _uiState.update {
                it.copy(
                    profileSaveBanner = res.getOrElse { err ->
                        "❌ API Key Test Failed: ${err.message ?: "Check key & internet"}"
                    }
                )
            }
        }
    }

    fun updateMotivationTime(hour: Int, minute: Int) {
        val p = _uiState.value.profile
        updateProfile(p.aspirantName, p.targetExam, hour, minute, p.geminiApiKey)
    }

    fun submitMoodEntry(mood: MoodType, journalText: String) {
        val trimmed = journalText.trim().take(10_000)
        if (mood == MoodType.OTHER && trimmed.isBlank()) {
            _uiState.update {
                it.copy(moodValidationError = "Please describe your feelings in detail before requesting AI support.")
            }
            return
        }
        val effectiveText = if (trimmed.isNotBlank()) trimmed else "Feeling ${mood.label.lowercase()} during today's bank exam prep."
        val name = _uiState.value.profile.aspirantName
        val aiSupport = AiCoachEngine.generateEmotionalSupport(name, mood, effectiveText)
        val entry = MoodEntry(mood = mood, journalText = effectiveText, aiResponse = aiSupport)
        _uiState.update { state ->
            val next = state.copy(
                moodEntries = listOf(entry) + state.moodEntries,
                moodValidationError = "",
                hideMoodPreview = false
            )
            persist(next)
            next
        }
    }

    fun refreshMoodSection() {
        _uiState.update { it.copy(moodValidationError = "", hideMoodPreview = true) }
    }

    fun refreshMockSection() {
        _uiState.update { it.copy(mockValidationError = "", hideMockPreview = true) }
    }

    fun answerDailyMcq(question: McqQuestion, selectedOption: Int) {
        val state = _uiState.value
        val today = state.todayIso()
        val existingToday = state.mcqAttemptsByDate[today].orEmpty()
        if (existingToday.containsKey(question.id)) return

        val name = state.profile.aspirantName
        val isCorrect = selectedOption == question.correctIndex
        val duration = _mcqElapsedSeconds.value.coerceAtLeast(1L)
        val subjectQuestions = state.dailyMcqsForSubject(question.subject)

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
            "$burst Brilliant work, $name! Correct in ${duration}s! ${question.explanation}"
        } else {
            "Keep going, $name (${duration}s) — mistakes build exam memory! Correct answer: '${question.options[question.correctIndex]}'. ${question.explanation}\nSaved to your Mistake Sheet & Day 2 -> Day 4 -> Day 7 -> Day 14 -> Day 30 Revision!"
        }

        var updatedRevision = state.revisionQueue
        var updatedMistakes = state.mistakeSheet
        if (!isCorrect) {
            if (updatedRevision.none { it.question.id == question.id && !it.mastered }) {
                updatedRevision = updatedRevision + RevisionItem(
                    question = question,
                    bucket = RevisionBucket.DAY_2,
                    wrongAttempts = 1,
                    addedDateIso = today,
                    nextReviewDateIso = LocalDate.now().plusDays(1L).toString()
                )
            }
            updatedMistakes = listOf(
                MistakeRecord(
                    subject = question.subject,
                    source = "Daily MCQ (${duration}s)",
                    title = "${question.topicTag}: ${question.question.take(70)}",
                    mistakeDetail = "You chose: ${question.options.getOrElse(selectedOption) { "N/A" }} (Time: ${duration}s)",
                    correctionNote = "Correct: ${question.options[question.correctIndex]} — ${question.explanation}",
                    dateIso = today
                )
            ) + updatedMistakes
        } else {
            // Correct answer repeats once every 2 weeks (14 days) in Revision Queue
            if (updatedRevision.none { it.question.id == question.id }) {
                updatedRevision = updatedRevision + RevisionItem(
                    question = question,
                    bucket = RevisionBucket.DAY_14,
                    wrongAttempts = 0,
                    addedDateIso = today,
                    nextReviewDateIso = LocalDate.now().plusDays(14L).toString()
                )
            }
        }

        _uiState.update { st ->
            val next = st.copy(
                mcqAttemptsByDate = updatedAttemptsByDate,
                mcqFeedback = feedback,
                showCelebrationBurst = isCorrect,
                revisionQueue = updatedRevision,
                mistakeSheet = updatedMistakes,
                studySecondsByDate = incrementTodayStudySeconds(st.studySecondsByDate, duration)
            )
            persist(next)
            next
        }
    }

    /** Bug #2: Previous & Next question navigation */
    fun prevMcq(subject: Subject) {
        _uiState.update { state ->
            val current = state.mcqIndexBySubject[subject] ?: 0
            val prev = (current - 1).coerceAtLeast(0)
            state.copy(
                mcqIndexBySubject = state.mcqIndexBySubject + (subject to prev),
                mcqFeedback = "",
                showCelebrationBurst = false
            )
        }
        startMcqQuestionTimer()
    }

    fun nextMcq(subject: Subject) {
        val total = _uiState.value.dailyMcqsForSubject(subject).size.coerceAtLeast(1)
        _uiState.update { state ->
            val current = state.mcqIndexBySubject[subject] ?: 0
            val next = (current + 1).coerceAtMost(total - 1)
            state.copy(
                mcqIndexBySubject = state.mcqIndexBySubject + (subject to next),
                mcqFeedback = "",
                showCelebrationBurst = false
            )
        }
        startMcqQuestionTimer()
    }

    fun goToNextQuizSection(current: Subject): Boolean {
        val nextSubject = Subject.nextInQuizOrder(current) ?: return false
        _uiState.update {
            it.copy(
                selectedSubject = nextSubject,
                mcqIndexBySubject = it.mcqIndexBySubject + (nextSubject to 0),
                mcqFeedback = "",
                showCelebrationBurst = false
            )
        }
        if (_uiState.value.startedQuizSubjects.contains(nextSubject)) {
            startMcqQuestionTimer()
        } else {
            mcqTimerJob?.cancel()
            mcqTimerJob = null
            _mcqElapsedSeconds.value = 0L
        }
        return true
    }

    /** v2.0 AI Tutor: Progress % (7% -> 100%), Explicit Start Button, Language/Prompt Settings, History & Reports */
    fun analyzeStudyMaterial(
        subject: Subject,
        sourceLabel: String,
        sourceType: String,
        linkOrNotes: String,
        fileUri: Uri?,
        questionCount: Int = 5,
        difficulty: QuizDifficulty = QuizDifficulty.MEDIUM,
        questionType: QuizQuestionType = QuizQuestionType.MCQ,
        outputLanguage: String = "Auto",
        customPrompt: String = "",
        focusWeakAreas: List<String> = emptyList()
    ) {
        if (sourceLabel.isBlank() && linkOrNotes.isBlank() && fileUri == null) {
            _uiState.update { it.copy(materialError = "Attach a PDF/Word file, paste a YouTube link, or enter your notes first.") }
            return
        }
        val cleanLabel = sourceLabel.ifBlank { linkOrNotes.trim().take(48) }
        stopMaterialMcqTimer()
        _uiState.update {
            it.copy(
                isAnalyzingMaterial = true,
                materialGenProgress = 7,
                materialError = "",
                materialFeedback = ""
            )
        }
        viewModelScope.launch {
            val progressJob = launch {
                val milestones = listOf(14, 23, 35, 48, 61, 74, 83, 90, 95)
                for (pct in milestones) {
                    delay(450L)
                    _uiState.update { st ->
                        if (st.isAnalyzingMaterial) st.copy(materialGenProgress = pct) else st
                    }
                }
            }
            val state = _uiState.value
            val result = GeminiApiClient.analyzeStudyMaterial(
                context = getApplication<Application>().applicationContext,
                apiKey = state.profile.geminiApiKey,
                aspirantName = state.profile.aspirantName,
                subject = subject,
                sourceLabel = cleanLabel,
                sourceType = sourceType,
                linkOrNotes = linkOrNotes.trim(),
                fileUri = fileUri,
                questionCount = questionCount,
                difficulty = difficulty,
                questionType = questionType,
                outputLanguage = outputLanguage,
                customPrompt = customPrompt.trim(),
                focusWeakAreas = focusWeakAreas
            )
            progressJob.cancel()
            _uiState.update { it.copy(materialGenProgress = 100) }
            delay(180L)

            val session = StudyMaterialSession(
                sourceLabel = cleanLabel,
                sourceType = sourceType,
                subject = subject,
                simpleSummary = result.simpleSummary,
                questions = result.questions,
                difficulty = difficulty,
                questionType = questionType,
                isStarted = false,
                isPaused = false,
                isSubmitted = false,
                language = outputLanguage,
                customPrompt = customPrompt.trim(),
                sourceNotesSnapshot = linkOrNotes.trim().take(12_000),
                sourceFileUriString = fileUri?.toString().orEmpty()
            )
            _materialElapsedSeconds.value = 0L
            _materialSessionTotalSeconds.value = 0L
            _uiState.update {
                it.copy(
                    isAnalyzingMaterial = false,
                    materialGenProgress = 0,
                    studyMaterialSession = session,
                    materialFeedback = "",
                    materialError = ""
                )
            }
        }
    }

    /** Bug #2 Fix: Timer starts ONLY after user taps Start Quiz! */
    fun startMaterialQuiz() {
        val session = _uiState.value.studyMaterialSession ?: return
        _uiState.update {
            it.copy(
                studyMaterialSession = session.copy(isStarted = true, isPaused = false, isSubmitted = false),
                materialFeedback = ""
            )
        }
        startMaterialMcqTimer()
    }

    /** Feature #1: Pause / Resume quiz timer */
    fun togglePauseMaterialQuiz() {
        val session = _uiState.value.studyMaterialSession ?: return
        if (!session.isStarted || session.isSubmitted) return
        val nextPaused = !session.isPaused
        if (nextPaused) {
            stopMaterialMcqTimer()
        } else {
            resumeMaterialMcqTimer()
        }
        _uiState.update {
            it.copy(studyMaterialSession = session.copy(isPaused = nextPaused))
        }
    }

    /** NoteGPT Video Feature: Jump to next unanswered question */
    fun jumpToNextUnansweredMaterialMcq() {
        val session = _uiState.value.studyMaterialSession ?: return
        if (session.questions.isEmpty()) return
        val start = session.currentQuestionIndex
        val total = session.questions.size
        var targetIdx = -1
        for (offset in 1..total) {
            val idx = (start + offset) % total
            if (!session.attempts.containsKey(session.questions[idx].id)) {
                targetIdx = idx
                break
            }
        }
        if (targetIdx == -1) return
        _uiState.update {
            it.copy(studyMaterialSession = session.copy(currentQuestionIndex = targetIdx), materialFeedback = "")
        }
        if (!session.isPaused && !session.isSubmitted) startMaterialMcqTimer()
    }

    /** Feature #1 & #2 + Video: Submit Test anytime -> Save History Record + Generate AI Learning Insights Report */
    fun submitMaterialQuiz() {
        val state = _uiState.value
        val session = state.studyMaterialSession ?: return
        if (session.isSubmitted) return
        stopMaterialMcqTimer()

        val totalQs = session.questions.size.coerceAtLeast(1)
        val correctCount = session.questions.count { session.attempts[it.id]?.isCorrect == true }
        val accuracyPct = ((correctCount * 100.0) / totalQs).toInt()
        val totalDur = maxOf(_materialSessionTotalSeconds.value, session.attempts.values.sumOf { it.durationSeconds })
        val todayStr = LocalDate.now().format(DateTimeFormatter.ofPattern("MM/dd/yyyy"))

        val attemptSummary = QuizAttemptSummary(
            dateLabel = todayStr,
            score = correctCount,
            total = session.questions.size,
            accuracyPct = accuracyPct,
            durationSeconds = totalDur
        )

        val submittedSession = session.copy(
            isStarted = true,
            isPaused = false,
            isSubmitted = true,
            totalElapsedSeconds = totalDur,
            isLoadingInsights = true
        )

        val existingRecord = state.savedAiQuizzes.firstOrNull { it.id == session.id }
        val updatedRecord = if (existingRecord != null) {
            existingRecord.copy(
                latestAccuracyPct = accuracyPct,
                latestScore = correctCount,
                dateLabel = todayStr,
                attemptHistory = listOf(attemptSummary) + existingRecord.attemptHistory.take(14),
                lastAttempts = session.attempts,
                latestDurationSeconds = totalDur
            )
        } else {
            SavedAiQuizRecord(
                id = session.id,
                title = session.sourceLabel.ifBlank { "${session.subject.shortLabel} AI Quiz" },
                subject = session.subject,
                sourceType = session.sourceType,
                simpleSummary = session.simpleSummary,
                questions = session.questions,
                difficulty = session.difficulty,
                questionType = session.questionType,
                language = session.language,
                customPrompt = session.customPrompt,
                latestAccuracyPct = accuracyPct,
                latestScore = correctCount,
                dateLabel = todayStr,
                attemptHistory = listOf(attemptSummary),
                lastAttempts = session.attempts,
                latestDurationSeconds = totalDur
            )
        }

        val updatedList = (listOf(updatedRecord) + state.savedAiQuizzes.filterNot { it.id == updatedRecord.id }).take(25)

        _uiState.update { st ->
            val next = st.copy(
                studyMaterialSession = submittedSession,
                savedAiQuizzes = updatedList,
                materialFeedback = ""
            )
            persist(next)
            next
        }

        viewModelScope.launch {
            val st = _uiState.value
            val (strengths, weakAreas) = GeminiApiClient.generateQuizLearningInsights(
                apiKey = st.profile.geminiApiKey,
                aspirantName = st.profile.aspirantName,
                subject = session.subject,
                title = updatedRecord.title,
                questions = session.questions,
                attempts = session.attempts
            )
            _uiState.update { cur ->
                val curSession = cur.studyMaterialSession?.let { s ->
                    if (s.id == session.id) s.copy(strengths = strengths, areasToImprove = weakAreas, isLoadingInsights = false) else s
                }
                val curHistory = cur.savedAiQuizzes.map { rec ->
                    if (rec.id == session.id) rec.copy(strengths = strengths, areasToImprove = weakAreas) else rec
                }
                val next = cur.copy(studyMaterialSession = curSession, savedAiQuizzes = curHistory)
                persist(next)
                next
            }
        }
    }

    fun retakeActiveMaterialQuiz() {
        val session = _uiState.value.studyMaterialSession ?: return
        stopMaterialMcqTimer()
        _materialElapsedSeconds.value = 0L
        _materialSessionTotalSeconds.value = 0L
        _uiState.update {
            it.copy(
                studyMaterialSession = session.copy(
                    currentQuestionIndex = 0,
                    attempts = emptyMap(),
                    isStarted = false,
                    isPaused = false,
                    isSubmitted = false,
                    totalElapsedSeconds = 0L
                ),
                materialFeedback = ""
            )
        }
    }

    fun openSavedQuizReport(record: SavedAiQuizRecord) {
        stopMaterialMcqTimer()
        _materialElapsedSeconds.value = 0L
        val restored = StudyMaterialSession(
            id = record.id,
            sourceLabel = record.title,
            sourceType = record.sourceType,
            subject = record.subject,
            simpleSummary = record.simpleSummary,
            questions = record.questions,
            difficulty = record.difficulty,
            questionType = record.questionType,
            currentQuestionIndex = 0,
            attempts = record.lastAttempts,
            isStarted = true,
            isPaused = false,
            isSubmitted = true,
            totalElapsedSeconds = record.attemptHistory.firstOrNull()?.durationSeconds ?: 0L,
            language = record.language,
            customPrompt = record.customPrompt,
            strengths = record.strengths,
            areasToImprove = record.areasToImprove,
            isLoadingInsights = false
        )
        _uiState.update { it.copy(studyMaterialSession = restored, materialFeedback = "") }
    }

    fun retakeSavedQuiz(record: SavedAiQuizRecord) {
        stopMaterialMcqTimer()
        _materialElapsedSeconds.value = 0L
        val fresh = StudyMaterialSession(
            id = record.id,
            sourceLabel = record.title,
            sourceType = record.sourceType,
            subject = record.subject,
            simpleSummary = record.simpleSummary,
            questions = record.questions,
            difficulty = record.difficulty,
            questionType = record.questionType,
            currentQuestionIndex = 0,
            attempts = emptyMap(),
            isStarted = false,
            isPaused = false,
            isSubmitted = false,
            language = record.language,
            customPrompt = record.customPrompt
        )
        _uiState.update { it.copy(studyMaterialSession = fresh, materialFeedback = "") }
    }

    fun deleteSavedQuiz(recordId: String) {
        _uiState.update { st ->
            val next = st.copy(savedAiQuizzes = st.savedAiQuizzes.filterNot { it.id == recordId })
            persist(next)
            next
        }
    }

    /** Video 00:53 - 01:08: "+ More Question" modal -> generate new questions from All Topics or Areas to Improve */
    fun generateMoreQuestionsForSession(
        focusAreasToImprove: Boolean,
        count: Int,
        difficulty: QuizDifficulty
    ) {
        val session = _uiState.value.studyMaterialSession ?: return
        val weakList = if (focusAreasToImprove) {
            val fromInsights = session.areasToImprove
            val fromWrong = session.questions
                .filter { val a = session.attempts[it.id]; a != null && !a.isCorrect }
                .map { "${it.topicTag}: ${it.question.take(90)}" }
            (fromInsights + fromWrong).distinct().take(6)
        } else emptyList()

        val notesBase = buildString {
            if (session.sourceNotesSnapshot.isNotBlank()) {
                append(session.sourceNotesSnapshot)
            } else {
                append(session.simpleSummary)
                append("\nTopics covered: ")
                append(session.questions.joinToString("; ") { "${it.topicTag} - ${it.question}" })
            }
        }
        _uiState.update { it.copy(isGeneratingMore = true, moreGenProgress = 5) }
        viewModelScope.launch {
            val pJob = launch {
                for (pct in listOf(15, 28, 44, 60, 75, 88, 95)) {
                    delay(420L)
                    _uiState.update { st -> if (st.isGeneratingMore) st.copy(moreGenProgress = pct) else st }
                }
            }
            val state = _uiState.value
            val result = GeminiApiClient.analyzeStudyMaterial(
                context = getApplication<Application>().applicationContext,
                apiKey = state.profile.geminiApiKey,
                aspirantName = state.profile.aspirantName,
                subject = session.subject,
                sourceLabel = "${session.sourceLabel} (More Qs)",
                sourceType = session.sourceType,
                linkOrNotes = notesBase,
                fileUri = null,
                questionCount = count,
                difficulty = difficulty,
                questionType = session.questionType,
                outputLanguage = session.language,
                customPrompt = session.customPrompt,
                focusWeakAreas = weakList
            )
            pJob.cancel()
            _uiState.update { it.copy(moreGenProgress = 100) }
            delay(150L)
            stopMaterialMcqTimer()
            _materialElapsedSeconds.value = 0L
            val newSession = StudyMaterialSession(
                sourceLabel = "${session.sourceLabel} (More Qs)",
                sourceType = session.sourceType,
                subject = session.subject,
                simpleSummary = result.simpleSummary,
                questions = result.questions,
                difficulty = difficulty,
                questionType = session.questionType,
                isStarted = false,
                isPaused = false,
                isSubmitted = false,
                language = session.language,
                customPrompt = session.customPrompt,
                sourceNotesSnapshot = notesBase.take(12_000)
            )
            _uiState.update {
                it.copy(
                    isGeneratingMore = false,
                    moreGenProgress = 0,
                    studyMaterialSession = newSession,
                    materialFeedback = "",
                    materialError = ""
                )
            }
        }
    }

    fun answerMaterialMcq(question: McqQuestion, selectedOption: Int) {
        recordMaterialAnswer(
            question = question,
            selectedOption = selectedOption,
            isCorrect = selectedOption == question.correctIndex,
            userAnswerDisplay = question.options.getOrElse(selectedOption) { "N/A" },
            correctAnswerDisplay = question.options.getOrElse(question.correctIndex) { question.expectedTextAnswer }
        )
    }

    fun answerMaterialTextQuestion(question: McqQuestion, userAnswer: String) {
        val clean = userAnswer.trim()
        if (clean.isBlank()) return
        val expected = question.expectedTextAnswer.trim()
        val isCorrect = clean.equals(expected, ignoreCase = true) ||
            (expected.length >= 4 && clean.contains(expected, ignoreCase = true))
        recordMaterialAnswer(
            question = question,
            selectedOption = if (isCorrect) 0 else -1,
            isCorrect = isCorrect,
            userAnswerDisplay = clean,
            correctAnswerDisplay = expected
        )
    }

    private fun recordMaterialAnswer(
        question: McqQuestion,
        selectedOption: Int,
        isCorrect: Boolean,
        userAnswerDisplay: String,
        correctAnswerDisplay: String
    ) {
        val state = _uiState.value
        val session = state.studyMaterialSession ?: return
        if (session.attempts.containsKey(question.id)) return

        val today = state.todayIso()
        val duration = _materialElapsedSeconds.value.coerceAtLeast(1L)
        val record = McqAttemptRecord(
            questionId = question.id,
            subject = session.subject,
            selectedOption = selectedOption,
            isCorrect = isCorrect,
            durationSeconds = duration,
            dateIso = today
        )
        val updatedSession = session.copy(attempts = session.attempts + (question.id to record))
        val existingToday = state.mcqAttemptsByDate[today].orEmpty()
        val updatedAttemptsByDate = state.mcqAttemptsByDate + (today to (existingToday + (question.id to record)))

        var updatedRevision = state.revisionQueue
        var updatedMistakes = state.mistakeSheet
        val feedback = if (isCorrect) {
            if (question.options.size >= 2 && updatedRevision.none { it.question.id == question.id }) {
                updatedRevision = updatedRevision + RevisionItem(
                    question = question,
                    bucket = RevisionBucket.DAY_14,
                    wrongAttempts = 0,
                    addedDateIso = today,
                    nextReviewDateIso = LocalDate.now().plusDays(14L).toString()
                )
            }
            "🎉 Correct (${session.subject.shortLabel}) in ${formatSecMmSs(duration)}! Scheduled to repeat in 2 weeks (14 days).\nAnswer: $correctAnswerDisplay\nWhy: ${question.explanation}"
        } else {
            if (question.options.size >= 2 && updatedRevision.none { it.question.id == question.id && !it.mastered }) {
                updatedRevision = updatedRevision + RevisionItem(
                    question = question,
                    bucket = RevisionBucket.DAY_2,
                    wrongAttempts = 1,
                    addedDateIso = today,
                    nextReviewDateIso = LocalDate.now().plusDays(1L).toString()
                )
            }
            updatedMistakes = listOf(
                MistakeRecord(
                    subject = session.subject,
                    source = "AI Tutor (${session.sourceType})",
                    title = "${question.topicTag}: ${question.question.take(70)}",
                    mistakeDetail = "Your answer: '$userAnswerDisplay' (${duration}s)",
                    correctionNote = "Correct: '$correctAnswerDisplay' — ${question.explanation}",
                    dateIso = today
                )
            ) + updatedMistakes
            "❌ Wrong (${session.subject.shortLabel} · ${formatSecMmSs(duration)}) — Logged to ${session.subject.shortLabel} Mistake Sheet & Revision.\nCorrect Answer: $correctAnswerDisplay\nWhy: ${question.explanation}"
        }

        _uiState.update { st ->
            val next = st.copy(
                studyMaterialSession = updatedSession,
                materialFeedback = feedback,
                mcqAttemptsByDate = updatedAttemptsByDate,
                revisionQueue = updatedRevision,
                mistakeSheet = updatedMistakes,
                studySecondsByDate = incrementTodayStudySeconds(st.studySecondsByDate, duration)
            )
            persist(next)
            next
        }
    }

    fun prevMaterialMcq() {
        val session = _uiState.value.studyMaterialSession ?: return
        if (session.questions.isEmpty()) return
        val prevIdx = (session.currentQuestionIndex - 1).coerceAtLeast(0)
        _uiState.update {
            it.copy(
                studyMaterialSession = session.copy(currentQuestionIndex = prevIdx),
                materialFeedback = ""
            )
        }
        startMaterialMcqTimer()
    }

    fun nextMaterialMcq() {
        val session = _uiState.value.studyMaterialSession ?: return
        if (session.questions.isEmpty()) return
        val nextIdx = (session.currentQuestionIndex + 1) % session.questions.size
        _uiState.update {
            it.copy(
                studyMaterialSession = session.copy(currentQuestionIndex = nextIdx),
                materialFeedback = ""
            )
        }
        startMaterialMcqTimer()
    }

    fun clearStudyMaterialSession() {
        materialTimerJob?.cancel()
        materialTimerJob = null
        _materialElapsedSeconds.value = 0L
        _uiState.update { it.copy(studyMaterialSession = null, materialFeedback = "", materialError = "") }
    }

    /** Feature #4: AI Flashcard Maker + 4 Fixed Decks + Spaced Repetition */
    fun selectFlashcardDeck(deck: FlashcardDeckType) {
        _uiState.update {
            it.copy(selectedFlashcardDeck = deck, activeFlashcardExplanation = "", flashcardStatusBanner = "")
        }
    }

    fun generateFlashcards(
        deck: FlashcardDeckType,
        sourceLabel: String,
        notesOrLink: String,
        fileUri: Uri?,
        cardCount: Int,
        difficulty: QuizDifficulty,
        language: String,
        cardStyle: String,
        customPrompt: String
    ) {
        if (sourceLabel.isBlank() && notesOrLink.isBlank() && fileUri == null) {
            _uiState.update { it.copy(flashcardError = "Attach a file/photo, paste a link, or enter a topic/notes first.") }
            return
        }
        _uiState.update { it.copy(isGeneratingFlashcards = true, flashcardError = "", flashcardStatusBanner = "") }
        viewModelScope.launch {
            val st = _uiState.value
            val created = GeminiApiClient.generateFlashcards(
                context = getApplication<Application>().applicationContext,
                apiKey = st.profile.geminiApiKey,
                deck = deck,
                sourceLabel = sourceLabel,
                notesOrLink = notesOrLink,
                fileUri = fileUri,
                cardCount = cardCount,
                difficulty = difficulty,
                language = language,
                cardStyle = cardStyle,
                customPrompt = customPrompt
            )
            _uiState.update { state ->
                val next = state.copy(
                    isGeneratingFlashcards = false,
                    selectedFlashcardDeck = deck,
                    flashcards = created + state.flashcards,
                    flashcardStatusBanner = "✅ Added ${created.size} new card(s) to ${deck.title}! Tap Study Mode below."
                )
                persist(next)
                next
            }
        }
    }

    /** Spaced Repetition: Wrong -> stays in SAME session immediately; Right -> Tomorrow (+1d) -> +3d -> +7d */
    fun rateFlashcard(cardId: String, isRight: Boolean) {
        val today = LocalDate.now()
        _uiState.update { state ->
            val target = state.flashcards.firstOrNull { it.id == cardId } ?: return@update state
            val others = state.flashcards.filterNot { it.id == cardId }
            val updatedCard = if (isRight) {
                val nextStage = (target.stage + 1).coerceAtMost(3)
                val gapDays = when (nextStage) {
                    1 -> 1L  // Tomorrow
                    2 -> 3L  // After 3 days
                    else -> 7L // After 7 days
                }
                target.copy(
                    stage = nextStage,
                    nextReviewDateIso = today.plusDays(gapDays).toString()
                )
            } else {
                // Wrong -> stays due TODAY and moves right back into the same session queue!
                target.copy(
                    stage = 0,
                    wrongCount = target.wrongCount + 1,
                    nextReviewDateIso = today.toString()
                )
            }
            val banner = if (isRight) {
                val gapLabel = when (updatedCard.stage) {
                    1 -> "Tomorrow"
                    2 -> "in 3 days"
                    else -> "in 7 days"
                }
                "✅ Nice recall! Next review scheduled $gapLabel (${updatedCard.nextReviewDateIso})."
            } else {
                "🔁 Marked Wrong — this card will come back again in this same session!"
            }
            val next = state.copy(
                flashcards = others + updatedCard,
                activeFlashcardExplanation = "",
                flashcardStatusBanner = banner
            )
            persist(next)
            next
        }
    }

    fun analyzeFlashcardWithAi(card: FlashcardItem) {
        _uiState.update { it.copy(isExplainingFlashcard = true, activeFlashcardExplanation = "") }
        viewModelScope.launch {
            val explanation = GeminiApiClient.explainFlashcard(_uiState.value.profile.geminiApiKey, card)
            _uiState.update { it.copy(isExplainingFlashcard = false, activeFlashcardExplanation = explanation) }
        }
    }

    fun refreshFlashcardSection() {
        _uiState.update { it.copy(flashcardError = "", flashcardStatusBanner = "", activeFlashcardExplanation = "") }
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

    /** Bug #7: Edit & Delete Concept Learning Topics */
    fun editTopic(topicId: String, newTitle: String, newTargetEndIso: String) {
        if (newTitle.isBlank()) return
        _uiState.update { state ->
            val updated = state.topics.map { t ->
                if (t.id == topicId) t.copy(
                    title = newTitle.trim(),
                    targetEndDateIso = newTargetEndIso.ifBlank { t.targetEndDateIso }
                ) else t
            }
            val next = state.copy(topics = updated)
            persist(next)
            next
        }
    }

    fun deleteTopic(topicId: String) {
        _uiState.update { state ->
            val next = state.copy(
                topics = state.topics.filterNot { it.id == topicId },
                activeTopicIdForTimer = if (state.activeTopicIdForTimer == topicId) null else state.activeTopicIdForTimer
            )
            persist(next)
            next
        }
    }

    fun toggleTopicComplete(topicId: String) {
        _uiState.update { state ->
            val updated = state.topics.map { topic ->
                if (topic.id == topicId) topic.copy(isCompleted = !topic.isCompleted) else topic
            }
            val next = state.copy(topics = updated)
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

    /** Bug #5 Fix: Correct -> advances to Day 4/7/14/30; Wrong -> stays in TODAY's queue to re-appear until understood & answered right! */
    fun attemptRevisionItem(item: RevisionItem, selectedOption: Int): String {
        val name = _uiState.value.profile.aspirantName
        val isCorrect = selectedOption == item.question.correctIndex
        val nextStage = item.bucket.nextStage()
        val baseDate = runCatching { LocalDate.parse(item.addedDateIso) }.getOrElse { LocalDate.now() }
        val nextDueIso = if (nextStage != null) baseDate.plusDays(nextStage.offsetDaysFromDay1).toString() else LocalDate.now().toString()

        _uiState.update { state ->
            val remaining = state.revisionQueue.filterNot { it.question.id == item.question.id && it.bucket == item.bucket }
            val newQueue = if (isCorrect) {
                if (nextStage != null) {
                    remaining + item.copy(
                        bucket = nextStage,
                        nextReviewDateIso = nextDueIso,
                        mastered = false
                    )
                } else {
                    remaining + item.copy(mastered = true)
                }
            } else {
                // Re-queues in the SAME bucket (today) until user understands & marks correct!
                remaining + item.copy(wrongAttempts = item.wrongAttempts + 1, mastered = false)
            }
            val next = state.copy(revisionQueue = newQueue)
            persist(next)
            next
        }
        return if (isCorrect) {
            if (nextStage != null) {
                "🎉 Correct, $name! Moved from ${item.bucket.shortLabel} → ${nextStage.label} ($nextDueIso).\n${item.question.explanation}"
            } else {
                "🏆 30-Day Mastery Complete, $name!\n${item.question.explanation}"
            }
        } else {
            "❌ Incorrect — this question stays in ${item.bucket.shortLabel} and will re-appear until you master it!\nCorrect Answer: '${item.question.options[item.question.correctIndex]}'\nExplanation: ${item.question.explanation}"
        }
    }

    /** Bug #6 & #8 Fix: Unique analysis per attachment; NEVER pollute Revision queue with mock meta-questions! */
    fun analyzeMockTest(
        portal: MockPortal,
        subject: Subject,
        examTitle: String,
        attachmentName: String,
        attachmentMeta: String,
        notes: String,
        attachmentUri: Uri? = null,
        totalQs: Int? = null,
        attemptedQs: Int? = null,
        correctQs: Int? = null,
        wrongQs: Int? = null
    ) {
        if (notes.isBlank() && attachmentName.isBlank() && totalQs == null && correctQs == null) {
            _uiState.update {
                it.copy(mockValidationError = "Attach a screenshot/screen recording, enter your scores, or add notes first.")
            }
            return
        }
        _uiState.update { it.copy(isAnalyzingMock = true, mockValidationError = "", hideMockPreview = false) }

        viewModelScope.launch {
            val st = _uiState.value
            val name = st.profile.aspirantName
            val coachResult = GeminiApiClient.analyzeMockTestCoach(
                context = getApplication<Application>().applicationContext,
                apiKey = st.profile.geminiApiKey,
                aspirantName = name,
                portal = portal,
                subject = subject,
                examTitle = examTitle,
                notes = notes,
                attachmentName = attachmentName,
                attachmentMeta = attachmentMeta,
                attachmentUri = attachmentUri,
                totalQs = totalQs,
                attemptedQs = attemptedQs,
                correctQs = correctQs,
                wrongQs = wrongQs
            )
            val baseReport = AiCoachEngine.analyzeMockTest(name, portal, subject, examTitle, attachmentName, attachmentMeta, notes)
            val report = baseReport.copy(
                repeatedMistakes = coachResult.repeatedMistakes,
                newMistakes = coachResult.newMistakes,
                nextSteps = coachResult.nextSteps,
                detailedCoachFeedback = coachResult.detailedFeedback
            )

            val today = LocalDate.now().toString()
            val newMistake = MistakeRecord(
                subject = subject,
                source = "${portal.label} Mock",
                title = report.examTitle,
                mistakeDetail = coachResult.repeatedMistakes.joinToString(" | "),
                correctionNote = coachResult.nextSteps.firstOrNull().orEmpty(),
                dateIso = today
            )

            _uiState.update { state ->
                val next = state.copy(
                    isAnalyzingMock = false,
                    mockReports = listOf(report) + state.mockReports,
                    mockValidationError = "",
                    hideMockPreview = false,
                    mistakeSheet = listOf(newMistake) + state.mistakeSheet
                )
                persist(next)
                next
            }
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

    fun startFocusTimerImmediately() {
        if (!_uiState.value.isTimerRunning) {
            toggleTimerRunning()
        }
    }

    /** Feature #1: Start a 10-minute concept timer attached to the first incomplete topic */
    fun startTenMinuteConceptSession() {
        stopTimerJob()
        val firstTopic = _uiState.value.topics.firstOrNull { !it.isCompleted }
        _uiState.update {
            it.copy(
                timerMode = TimerMode.POMODORO_25,
                timerSeconds = 10 * 60L,
                activeTopicIdForTimer = firstTopic?.id ?: it.activeTopicIdForTimer,
                isTimerRunning = false
            )
        }
        toggleTimerRunning()
    }

    fun toggleTimerRunning() {
        if (_uiState.value.isTimerRunning) {
            stopTimerJob()
            _uiState.update { it.copy(isTimerRunning = false) }
        } else {
            stopTimerAlarm()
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
                        val target = state.activeSyllabusTarget
                        val updatedSyllabus = if (target != null) {
                            state.syllabusUnits.map { u ->
                                if (u.id != target.unitId) u
                                else if (target.chapterId == null) u.copy(cumulativeSeconds = u.cumulativeSeconds + 1L)
                                else u.copy(
                                    chapters = u.chapters.map { ch ->
                                        if (ch.id != target.chapterId) ch
                                        else if (target.topicId == null) ch.copy(cumulativeSeconds = ch.cumulativeSeconds + 1L)
                                        else ch.copy(
                                            topics = ch.topics.map { tp ->
                                                if (tp.id == target.topicId) tp.copy(cumulativeSeconds = tp.cumulativeSeconds + 1L) else tp
                                            }
                                        )
                                    }
                                )
                            }
                        } else state.syllabusUnits
                        val finished = state.timerMode == TimerMode.POMODORO_25 && nextSeconds == 0L
                        if (finished) {
                            stopTimerJob()
                            playTimerCompletionAlarm()
                        }
                        val next = state.copy(
                            timerSeconds = nextSeconds,
                            topics = updatedTopics,
                            syllabusUnits = updatedSyllabus,
                            studySecondsByDate = incrementTodayStudySeconds(state.studySecondsByDate, 1L),
                            isTimerRunning = !finished,
                            isTimerAlarmRinging = if (finished) true else state.isTimerAlarmRinging
                        )
                        if (nextSeconds % 15L == 0L || finished) persist(next)
                        next
                    }
                }
            }
        }
    }

    fun playTimerCompletionAlarm() {
        stopTimerAlarm()
        val ctx = getApplication<Application>().applicationContext
        AlarmSoundHelper.startAlarm(ctx, 20_000L)
        _uiState.update { it.copy(isTimerAlarmRinging = true) }
        alarmAutoStopJob?.cancel()
        alarmAutoStopJob = viewModelScope.launch {
            delay(20_000L)
            stopTimerAlarm()
        }
    }

    fun stopTimerAlarm() {
        alarmAutoStopJob?.cancel()
        alarmAutoStopJob = null
        AlarmSoundHelper.stopAlarm()
        runCatching { activeTimerRingtone?.stop() }
        activeTimerRingtone = null
        _uiState.update { it.copy(isTimerAlarmRinging = false) }
    }

    /** Bug #10 Fix: Completing a timer logs study seconds ONLY — never inflates quiz/question counts! */
    fun completeTimerSession(extraSeconds: Long = 0L) {
        val wasStopwatchWithProgress = _uiState.value.timerMode == TimerMode.STOPWATCH && _uiState.value.timerSeconds >= 1L
        stopTimerJob()
        if (wasStopwatchWithProgress) {
            playTimerCompletionAlarm()
        } else {
            stopTimerAlarm()
        }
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
                studySecondsByDate = incrementTodayStudySeconds(state.studySecondsByDate, extraSeconds)
            )
            persist(next)
            next
        }
    }


    // ==================== v3.0 Timer Presets, Picker & Flip Clock ====================
    fun setCustomTimerDuration(hours: Int, minutes: Int, seconds: Int, label: String = "Custom Timer") {
        stopTimerJob()
        val total = (hours.coerceIn(0, 23) * 3600L) + (minutes.coerceIn(0, 59) * 60L) + seconds.coerceIn(0, 59)
        val safeTotal = total.coerceAtLeast(10L)
        _uiState.update {
            it.copy(
                timerMode = TimerMode.POMODORO_25,
                timerSeconds = safeTotal,
                selectedTimerInitialSeconds = safeTotal,
                selectedTimerLabel = label.ifBlank { "Focus Session" },
                isTimerRunning = false
            )
        }
    }

    fun selectCustomTimerPreset(preset: CustomTimerPreset) {
        stopTimerJob()
        val safeSec = preset.durationSeconds.coerceAtLeast(10L)
        _uiState.update {
            it.copy(
                timerMode = TimerMode.POMODORO_25,
                timerSeconds = safeSec,
                selectedTimerInitialSeconds = safeSec,
                selectedTimerLabel = preset.label,
                isTimerRunning = false
            )
        }
    }

    fun addCustomTimerPreset(label: String, hours: Int, minutes: Int, seconds: Int, ringtoneLabel: String = "Default alarm sound") {
        val total = (hours.coerceIn(0, 23) * 3600L) + (minutes.coerceIn(0, 59) * 60L) + seconds.coerceIn(0, 59)
        if (total < 10L) return
        val preset = CustomTimerPreset(
            label = label.trim().ifBlank { "Study Session" },
            durationSeconds = total,
            ringtoneLabel = ringtoneLabel.ifBlank { "Default alarm sound" }
        )
        _uiState.update { state ->
            val next = state.copy(
                customTimers = listOf(preset) + state.customTimers,
                timerMode = TimerMode.POMODORO_25,
                timerSeconds = total,
                selectedTimerInitialSeconds = total,
                selectedTimerLabel = preset.label
            )
            persist(next)
            next
        }
    }

    fun deleteCustomTimerPreset(presetId: String) {
        _uiState.update { state ->
            val next = state.copy(customTimers = state.customTimers.filterNot { it.id == presetId })
            persist(next)
            next
        }
    }

    fun setFlipClockFullscreen(enabled: Boolean) {
        _uiState.update { it.copy(isFlipClockFullscreen = enabled) }
    }

    fun startFocusForSyllabusItem(
        unitId: String,
        chapterId: String? = null,
        topicId: String? = null,
        title: String,
        subject: Subject
    ) {
        stopTimerJob()
        val dur = _uiState.value.selectedTimerInitialSeconds.coerceAtLeast(60L)
        _uiState.update {
            it.copy(
                timerMode = TimerMode.POMODORO_25,
                timerSeconds = dur,
                selectedTimerLabel = title,
                activeSyllabusTarget = ActiveSyllabusTarget(
                    unitId = unitId,
                    chapterId = chapterId,
                    topicId = topicId,
                    title = title,
                    subject = subject
                ),
                isTimerRunning = false
            )
        }
        toggleTimerRunning()
    }

    fun clearActiveSyllabusTarget() {
        stopTimerJob()
        _uiState.update { it.copy(activeSyllabusTarget = null, isTimerRunning = false) }
    }

    // ==================== v3.0 3-Level Syllabus Tree (Unit -> Chapter -> Topic) ====================
    fun addSyllabusUnit(subject: Subject, title: String) {
        if (title.isBlank()) return
        val newUnit = SyllabusUnitItem(subject = subject, title = title.trim())
        _uiState.update { state ->
            val next = state.copy(syllabusUnits = state.syllabusUnits + newUnit)
            persist(next)
            next
        }
    }

    fun addSyllabusChapter(unitId: String, title: String) {
        if (title.isBlank()) return
        val newChapter = SyllabusChapterItem(title = title.trim())
        _uiState.update { state ->
            val updated = state.syllabusUnits.map { u ->
                if (u.id == unitId) u.copy(chapters = u.chapters + newChapter, isCompleted = false) else u
            }
            val next = state.copy(syllabusUnits = updated)
            persist(next)
            next
        }
    }

    fun addSyllabusTopic(unitId: String, chapterId: String, title: String) {
        if (title.isBlank()) return
        val newTopic = SyllabusTopicItem(title = title.trim())
        _uiState.update { state ->
            val updated = state.syllabusUnits.map { u ->
                if (u.id != unitId) u
                else u.copy(
                    isCompleted = false,
                    chapters = u.chapters.map { ch ->
                        if (ch.id == chapterId) ch.copy(topics = ch.topics + newTopic, isCompleted = false) else ch
                    }
                )
            }
            val next = state.copy(syllabusUnits = updated)
            persist(next)
            next
        }
    }

    fun toggleSyllabusUnitComplete(unitId: String) {
        _uiState.update { state ->
            val updated = state.syllabusUnits.map { u ->
                if (u.id != unitId) u
                else {
                    val targetDone = u.progressFraction() < 0.999f
                    u.copy(
                        isCompleted = targetDone,
                        chapters = u.chapters.map { ch ->
                            ch.copy(
                                isCompleted = targetDone,
                                topics = ch.topics.map { tp -> tp.copy(isCompleted = targetDone) }
                            )
                        }
                    )
                }
            }
            val next = state.copy(syllabusUnits = updated)
            persist(next)
            next
        }
    }

    fun toggleSyllabusChapterComplete(unitId: String, chapterId: String) {
        _uiState.update { state ->
            val updated = state.syllabusUnits.map { u ->
                if (u.id != unitId) u
                else {
                    val newChapters = u.chapters.map { ch ->
                        if (ch.id != chapterId) ch
                        else {
                            val targetDone = ch.progressFraction() < 0.999f
                            ch.copy(
                                isCompleted = targetDone,
                                topics = ch.topics.map { tp -> tp.copy(isCompleted = targetDone) }
                            )
                        }
                    }
                    u.copy(
                        chapters = newChapters,
                        isCompleted = newChapters.isNotEmpty() && newChapters.all { it.progressFraction() >= 0.999f }
                    )
                }
            }
            val next = state.copy(syllabusUnits = updated)
            persist(next)
            next
        }
    }

    fun toggleSyllabusTopicComplete(unitId: String, chapterId: String, topicId: String) {
        _uiState.update { state ->
            val updated = state.syllabusUnits.map { u ->
                if (u.id != unitId) u
                else {
                    val newChapters = u.chapters.map { ch ->
                        if (ch.id != chapterId) ch
                        else {
                            val newTopics = ch.topics.map { tp ->
                                if (tp.id == topicId) tp.copy(isCompleted = !tp.isCompleted) else tp
                            }
                            ch.copy(
                                topics = newTopics,
                                isCompleted = newTopics.isNotEmpty() && newTopics.all { it.isCompleted }
                            )
                        }
                    }
                    u.copy(
                        chapters = newChapters,
                        isCompleted = newChapters.isNotEmpty() && newChapters.all { it.progressFraction() >= 0.999f }
                    )
                }
            }
            val next = state.copy(syllabusUnits = updated)
            persist(next)
            next
        }
    }

    fun editSyllabusItem(unitId: String, chapterId: String?, topicId: String?, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isBlank()) return
        _uiState.update { state ->
            val updated = state.syllabusUnits.map { u ->
                if (u.id != unitId) u
                else if (chapterId == null) u.copy(title = clean)
                else u.copy(
                    chapters = u.chapters.map { ch ->
                        if (ch.id != chapterId) ch
                        else if (topicId == null) ch.copy(title = clean)
                        else ch.copy(
                            topics = ch.topics.map { tp -> if (tp.id == topicId) tp.copy(title = clean) else tp }
                        )
                    }
                )
            }
            val next = state.copy(syllabusUnits = updated)
            persist(next)
            next
        }
    }

    fun deleteSyllabusItem(unitId: String, chapterId: String?, topicId: String?) {
        _uiState.update { state ->
            val updated = if (chapterId == null) {
                state.syllabusUnits.filterNot { it.id == unitId }
            } else {
                state.syllabusUnits.map { u ->
                    if (u.id != unitId) u
                    else if (topicId == null) {
                        u.copy(chapters = u.chapters.filterNot { it.id == chapterId })
                    } else {
                        u.copy(
                            chapters = u.chapters.map { ch ->
                                if (ch.id != chapterId) ch
                                else ch.copy(topics = ch.topics.filterNot { it.id == topicId })
                            }
                        )
                    }
                }
            }
            val next = state.copy(syllabusUnits = updated)
            persist(next)
            next
        }
    }

    fun addSyllabusItemBelow(unitId: String, chapterId: String?, topicId: String?, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isBlank()) return
        _uiState.update { state ->
            val updated = if (chapterId == null) {
                val list = state.syllabusUnits.toMutableList()
                val idx = list.indexOfFirst { it.id == unitId }
                if (idx >= 0) {
                    list.add(idx + 1, SyllabusUnitItem(subject = list[idx].subject, title = clean))
                }
                list.toList()
            } else {
                state.syllabusUnits.map { u ->
                    if (u.id != unitId) u
                    else if (topicId == null) {
                        val list = u.chapters.toMutableList()
                        val idx = list.indexOfFirst { it.id == chapterId }
                        if (idx >= 0) list.add(idx + 1, SyllabusChapterItem(title = clean))
                        u.copy(chapters = list.toList(), isCompleted = false)
                    } else {
                        u.copy(
                            isCompleted = false,
                            chapters = u.chapters.map { ch ->
                                if (ch.id != chapterId) ch
                                else {
                                    val list = ch.topics.toMutableList()
                                    val idx = list.indexOfFirst { it.id == topicId }
                                    if (idx >= 0) list.add(idx + 1, SyllabusTopicItem(title = clean))
                                    ch.copy(topics = list.toList(), isCompleted = false)
                                }
                            }
                        )
                    }
                }
            }
            val next = state.copy(syllabusUnits = updated)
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
                studySecondsByDate = s.studySecondsByDate,
                topics = s.topics,
                mcqAttemptsByDate = s.mcqAttemptsByDate,
                moodEntries = s.moodEntries,
                revisionQueue = s.revisionQueue,
                mistakeSheet = s.mistakeSheet,
                mockReports = s.mockReports,
                flashcards = s.flashcards,
                savedAiQuizzes = s.savedAiQuizzes,
                customTimers = s.customTimers,
                syllabusUnits = s.syllabusUnits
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
                studySecondsByDate = restored.studySecondsByDate,
                topics = restored.topics,
                mcqAttemptsByDate = restored.mcqAttemptsByDate,
                moodEntries = restored.moodEntries,
                revisionQueue = restored.revisionQueue,
                mistakeSheet = restored.mistakeSheet,
                mockReports = restored.mockReports,
                flashcards = restored.flashcards,
                savedAiQuizzes = restored.savedAiQuizzes,
                customTimers = restored.customTimers,
                syllabusUnits = restored.syllabusUnits,
                profileSaveBanner = "Study backup restored successfully! All quizzes, flashcards, streaks & mistakes loaded."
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

    private var lastSilentUpdateCheckMs: Long = 0L

    override fun onCleared() {
        super.onCleared()
        stopTimerAlarm()
    }

    fun checkForAppUpdateOnResume() {
        val now = System.currentTimeMillis()
        if (now - lastSilentUpdateCheckMs < 180_000L) return
        checkForAppUpdate(silent = true)
    }

    fun checkForAppUpdate(silent: Boolean = false) {
        if (_updateState.value.isChecking || _updateState.value.isDownloading) return
        lastSilentUpdateCheckMs = System.currentTimeMillis()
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

    // =========================================================
    // v3.4: Offline Exam / Subject / Daily Goal Countdowns CRUD
    // =========================================================
    fun addCountdown(title: String, type: CountdownType, targetDateIso: String, subjectName: String = "") {
        val cleanTitle = title.trim().ifBlank { if (type == CountdownType.DAILY_GOAL) "Daily Study Target" else return }
        val safeDate = if (type == CountdownType.DAILY_GOAL) {
            LocalDate.now().toString()
        } else {
            runCatching { LocalDate.parse(targetDateIso.trim()).toString() }.getOrElse { LocalDate.now().plusDays(25).toString() }
        }
        val newItem = CountdownItem(
            title = cleanTitle,
            type = type,
            targetDateIso = safeDate,
            subjectName = subjectName.trim()
        )
        _uiState.update { it.copy(countdowns = listOf(newItem) + it.countdowns) }
        persist(_uiState.value)
    }

    fun updateCountdown(id: String, title: String, type: CountdownType, targetDateIso: String, subjectName: String = "") {
        val cleanTitle = title.trim().ifBlank { return }
        val safeDate = if (type == CountdownType.DAILY_GOAL) {
            LocalDate.now().toString()
        } else {
            runCatching { LocalDate.parse(targetDateIso.trim()).toString() }.getOrElse { LocalDate.now().plusDays(25).toString() }
        }
        _uiState.update { st ->
            st.copy(
                countdowns = st.countdowns.map { item ->
                    if (item.id == id) item.copy(title = cleanTitle, type = type, targetDateIso = safeDate, subjectName = subjectName.trim())
                    else item
                }
            )
        }
        persist(_uiState.value)
    }

    fun deleteCountdown(id: String) {
        _uiState.update { st ->
            st.copy(countdowns = st.countdowns.filterNot { it.id == id })
        }
        persist(_uiState.value)
    }
}
