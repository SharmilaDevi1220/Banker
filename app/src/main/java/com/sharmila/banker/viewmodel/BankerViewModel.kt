package com.sharmila.banker.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sharmila.banker.data.AiCoachEngine
import com.sharmila.banker.data.BankerRepository
import com.sharmila.banker.model.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class BankerUiState(
    val profile: UserProfile = UserProfile(),
    val streakDays: Int = 7,
    val streakPoints: List<DailyStreakPoint> = BankerRepository.initialStreakHistory(),
    val dailyQuote: String = BankerRepository.quoteForToday(),
    val selectedSubject: Subject = Subject.ENGLISH,
    val topics: List<StudyTopic> = BankerRepository.initialTopics(),
    val mcqIndexBySubject: Map<Subject, Int> = Subject.entries.associateWith { 0 },
    val mcqAnswers: Map<String, Int> = emptyMap(),
    val mcqFeedback: String = "",
    val moodEntries: List<MoodEntry> = emptyList(),
    val revisionQueue: List<RevisionItem> = BankerRepository.initialRevisionItems(),
    val mockReports: List<MockTestReport> = emptyList(),
    val timerMode: TimerMode = TimerMode.POMODORO_25,
    val timerSeconds: Long = 25 * 60L,
    val isTimerRunning: Boolean = false,
    val activeTopicIdForTimer: String? = null
) {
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

class BankerViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(BankerUiState())
    val uiState: StateFlow<BankerUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null

    fun selectSubject(subject: Subject) {
        _uiState.update { it.copy(selectedSubject = subject, mcqFeedback = "") }
    }

    fun updateProfile(name: String, targetExam: String, twoMinEnabled: Boolean, quoteNotifEnabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                profile = state.profile.copy(
                    aspirantName = name.ifBlank { "Aspirant" },
                    targetExam = targetExam.ifBlank { "IBPS / SBI PO" },
                    twoMinuteNudgeEnabled = twoMinEnabled,
                    dailyQuoteNotificationEnabled = quoteNotifEnabled
                )
            )
        }
    }

    fun submitMoodEntry(mood: MoodType, journalText: String) {
        val trimmed = journalText.take(10_000)
        val name = _uiState.value.profile.aspirantName
        val aiSupport = AiCoachEngine.generateEmotionalSupport(name, mood, trimmed)
        val entry = MoodEntry(mood = mood, journalText = trimmed, aiResponse = aiSupport)
        _uiState.update { it.copy(moodEntries = listOf(entry) + it.moodEntries) }
    }

    fun answerDailyMcq(question: McqQuestion, selectedOption: Int) {
        val state = _uiState.value
        val name = state.profile.aspirantName
        val isCorrect = selectedOption == question.correctIndex
        val subjectQuestions = BankerRepository.dailyMcqsBySubject[question.subject].orEmpty()
        val updatedAnswers = state.mcqAnswers + (question.id to selectedOption)
        val answeredCount = subjectQuestions.count { updatedAnswers.containsKey(it.id) }

        val feedback = if (isCorrect) {
            val base = "Awesome work, $name! Correct answer. ${question.explanation}"
            if (answeredCount == subjectQuestions.size) {
                "$base\n\nAll 5 daily ${question.subject.label} MCQs complete! Next recommended main topic: ${question.subject.nextMainTopic}."
            } else {
                base
            }
        } else {
            "Keep going, $name — mistakes build exam memory! Correct option: '${question.options[question.correctIndex]}'. ${question.explanation} Added to Mastery Revision so you master it with zero mistakes."
        }

        val updatedRevision = if (!isCorrect && state.revisionQueue.none { it.question.id == question.id }) {
            state.revisionQueue + RevisionItem(question = question, bucket = RevisionBucket.YESTERDAY, wrongAttempts = 1)
        } else {
            state.revisionQueue
        }

        val updatedPoints = state.streakPoints.mapIndexed { idx, pt ->
            if (idx == state.streakPoints.lastIndex && !state.mcqAnswers.containsKey(question.id)) {
                pt.copy(completedQuests = pt.completedQuests + 1)
            } else pt
        }

        _uiState.update {
            it.copy(
                mcqAnswers = updatedAnswers,
                mcqFeedback = feedback,
                revisionQueue = updatedRevision,
                streakPoints = updatedPoints
            )
        }
    }

    fun nextMcq(subject: Subject) {
        val total = BankerRepository.dailyMcqsBySubject[subject]?.size ?: 5
        _uiState.update { state ->
            val current = state.mcqIndexBySubject[subject] ?: 0
            val next = (current + 1) % total
            state.copy(
                mcqIndexBySubject = state.mcqIndexBySubject + (subject to next),
                mcqFeedback = ""
            )
        }
    }

    fun addDynamicTopic(subject: Subject, title: String, startIso: String, endIso: String) {
        if (title.isBlank()) return
        val newTopic = StudyTopic(
            subject = subject,
            title = title.trim(),
            startDateIso = startIso.ifBlank { LocalDate.now().toString() },
            targetEndDateIso = endIso.ifBlank { LocalDate.now().plusDays(3).toString() }
        )
        _uiState.update { it.copy(topics = listOf(newTopic) + it.topics) }
    }

    fun toggleTopicComplete(topicId: String) {
        _uiState.update { state ->
            val updated = state.topics.map { topic ->
                if (topic.id == topicId) topic.copy(isCompleted = !topic.isCompleted) else topic
            }
            val updatedPoints = state.streakPoints.mapIndexed { idx, pt ->
                if (idx == state.streakPoints.lastIndex) pt.copy(completedQuests = pt.completedQuests + 1) else pt
            }
            state.copy(topics = updated, streakPoints = updatedPoints)
        }
    }

    fun logDelayReasonAndAnalyze(topicId: String, reason: String) {
        val name = _uiState.value.profile.aspirantName
        _uiState.update { state ->
            val updated = state.topics.map { topic ->
                if (topic.id == topicId) {
                    val plan = AiCoachEngine.analyzeDelayRootCause(name, topic, reason)
                    topic.copy(delayReason = reason.trim(), aiCorrectionPlan = plan)
                } else topic
            }
            state.copy(topics = updated)
        }
    }

    // Mastery Revision Engine: wrong answer loops back to end of queue until 0 mistakes
    fun attemptRevisionItem(item: RevisionItem, selectedOption: Int): String {
        val name = _uiState.value.profile.aspirantName
        val isCorrect = selectedOption == item.question.correctIndex
        _uiState.update { state ->
            val remaining = state.revisionQueue.filterNot { it.question.id == item.question.id && it.bucket == item.bucket }
            val newQueue = if (isCorrect) {
                remaining + item.copy(mastered = true)
            } else {
                // Loop missed question back to the end of the active queue
                remaining + item.copy(wrongAttempts = item.wrongAttempts + 1, mastered = false)
            }
            state.copy(revisionQueue = newQueue)
        }
        return if (isCorrect) {
            "Mastered with zero mistakes, $name! ${item.question.explanation}"
        } else {
            "Looped back into your ${item.bucket.label} queue! Review: ${item.question.explanation}"
        }
    }

    fun analyzeMockTest(portal: MockPortal, examTitle: String, attachmentName: String, notes: String) {
        val name = _uiState.value.profile.aspirantName
        val report = AiCoachEngine.analyzeMockTest(name, portal, examTitle, attachmentName, notes)
        _uiState.update { it.copy(mockReports = listOf(report) + it.mockReports) }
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
                        state.copy(
                            timerSeconds = nextSeconds,
                            topics = updatedTopics,
                            isTimerRunning = !finished
                        )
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

            state.copy(
                isTimerRunning = false,
                timerSeconds = if (state.timerMode == TimerMode.POMODORO_25) 25 * 60L else 0L,
                topics = updatedTopics
            )
        }
    }

    private fun stopTimerJob() {
        timerJob?.cancel()
        timerJob = null
    }
}
