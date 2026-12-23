package com.sharmila.banker.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

object AppMetadata {
    const val APP_NAME = "Banker"
    const val CREATOR = "Sharmila Devi"
    const val CREATION_DATE = "17/12/2026"
    const val VERSION = "v0.0"
    const val TARGET_AUDIENCE = "Bank Exam Students & Aspirants (IBPS PO/Clerk, SBI PO/Clerk, RBI, RRB)"
    const val REPOSITORY_URL = "https://github.com/SharmilaDevi1220/Banker.git"
}

enum class Subject(val label: String, val shortLabel: String, val nextMainTopic: String) {
    ENGLISH("English", "English", "Reading Comprehension & Para Jumbles"),
    REASONING("Reasoning", "Reasoning", "Seating Arrangement & Floor Puzzles"),
    QUANT("Quantitative Aptitude", "Quant", "Data Interpretation & Caselets"),
    STATIC_GK("Static GK", "Static GK", "Banking Awareness & RBI Monetary Policy"),
    CURRENT_AFFAIRS("Current Affairs", "Current", "Last 6 Months Financial & Economic Updates")
}

enum class MoodType(val label: String, val emoji: String) {
    MOTIVATED("Motivated", "🔥"),
    CALM("Calm", "😌"),
    STRESSED("Stressed", "😣"),
    TIRED("Tired", "😴"),
    CONFIDENT("Confident", "💪"),
    ANXIOUS("Anxious", "😟")
}

enum class RevisionBucket(val label: String) {
    YESTERDAY("Yesterday Revision"),
    ONE_WEEK("One-Week Revision")
}

enum class MockPortal(val label: String) {
    OLIVEBOARD("Oliveboard"),
    TESTBOOK("Testbook"),
    PRACTICEMOCK("PracticeMock"),
    GUIDELY("Guidely")
}

enum class TimerMode(val label: String) {
    POMODORO_25("25-Min Timer"),
    STOPWATCH("Stopwatch")
}

data class DailyStreakPoint(
    val dayLabel: String,
    val completedQuests: Int,
    val dateIso: String = LocalDate.now().toString()
)

data class MoodEntry(
    val id: String = UUID.randomUUID().toString(),
    val mood: MoodType,
    val journalText: String,
    val aiResponse: String,
    val timestamp: String = LocalDate.now().toString()
)

data class McqQuestion(
    val id: String,
    val subject: Subject,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val topicTag: String
)

data class StudyTopic(
    val id: String = UUID.randomUUID().toString(),
    val subject: Subject,
    val title: String,
    val startDateIso: String,
    val targetEndDateIso: String,
    val cumulativeSeconds: Long = 0L,
    val isCompleted: Boolean = false,
    val delayReason: String = "",
    val aiCorrectionPlan: String = ""
) {
    fun daysRemaining(today: LocalDate = LocalDate.now()): Long {
        return runCatching {
            ChronoUnit.DAYS.between(today, LocalDate.parse(targetEndDateIso))
        }.getOrDefault(0L)
    }

    fun isOverdue(today: LocalDate = LocalDate.now()): Boolean {
        return !isCompleted && daysRemaining(today) < 0
    }
}

data class RevisionItem(
    val question: McqQuestion,
    val bucket: RevisionBucket,
    val wrongAttempts: Int = 1,
    val mastered: Boolean = false
)

data class MockTestReport(
    val id: String = UUID.randomUUID().toString(),
    val portal: MockPortal,
    val examTitle: String,
    val attachmentName: String,
    val notes: String,
    val repeatedMistakes: List<String>,
    val newMistakes: List<String>,
    val nextSteps: List<String>,
    val openUiLang: String = "",
    val dateIso: String = LocalDate.now().toString()
)

data class UserProfile(
    val aspirantName: String = "Sharmila Devi",
    val targetExam: String = "IBPS PO / SBI PO 2026",
    val dailyGoalMinutes: Int = 180,
    val twoMinuteNudgeEnabled: Boolean = true,
    val dailyQuoteNotificationEnabled: Boolean = true
)
