package com.sharmila.banker.model

import com.sharmila.banker.BuildConfig
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

object AppMetadata {
    const val APP_NAME = "Banker"
    const val CREATOR = "Sharmila Devi"
    const val CREATION_DATE = "17/12/2026"
    val VERSION: String = "v${BuildConfig.VERSION_NAME}"
    const val TARGET_AUDIENCE = "Bank Exam Students & Aspirants (IBPS PO/Clerk, SBI PO/Clerk, RBI, RRB)"
    const val REPOSITORY_URL = "https://github.com/SharmilaDevi1220/Banker.git"
}

enum class Subject(val label: String, val shortLabel: String, val nextMainTopic: String) {
    ENGLISH("English", "English", "Reading Comprehension & Para Jumbles"),
    REASONING("Reasoning", "Reasoning", "Seating Arrangement & Floor Puzzles"),
    QUANT("Quantitative Aptitude", "Quant", "Data Interpretation & Caselets"),
    STATIC_GK("Static GK", "Static GK", "Banking Awareness & RBI Monetary Policy"),
    CURRENT_AFFAIRS("Current Affairs", "Current", "Last 6 Months Financial & Economic Updates");

    companion object {
        // Bug #2: English -> Quant -> Reasoning -> Static GK -> Current Affairs (last)
        val dailyQuizOrder: List<Subject> = listOf(
            ENGLISH, QUANT, REASONING, STATIC_GK, CURRENT_AFFAIRS
        )

        fun nextInQuizOrder(current: Subject): Subject? {
            val idx = dailyQuizOrder.indexOf(current)
            return if (idx in 0 until dailyQuizOrder.lastIndex) dailyQuizOrder[idx + 1] else null
        }
    }
}

enum class MoodType(val label: String, val emoji: String) {
    MOTIVATED("Motivated", "🔥"),
    CALM("Calm", "😌"),
    STRESSED("Stressed", "😣"),
    TIRED("Tired", "😴"),
    CONFIDENT("Confident", "💪"),
    ANXIOUS("Anxious", "😟"),
    OTHER("Other Feelings", "✍️")
}

enum class RevisionBucket(val label: String, val shortLabel: String, val offsetDaysFromDay1: Long) {
    DAY_2("Day 2 (Next Day)", "Day 2", 1L),
    DAY_4("Day 4 Revision", "Day 4", 3L),
    DAY_7("Day 7 (Weekly)", "Day 7", 6L),
    DAY_14("Day 14 (2-Week)", "Day 14", 13L),
    DAY_30("Day 30 (Monthly)", "Day 30", 29L);

    fun nextStage(): RevisionBucket? = when (this) {
        DAY_2 -> DAY_4
        DAY_4 -> DAY_7
        DAY_7 -> DAY_14
        DAY_14 -> DAY_30
        DAY_30 -> null
    }
}

enum class StreakPeriod(val label: String) {
    THIS_WEEK("This Week"),
    LAST_WEEK("Last Week"),
    THIS_MONTH("This Month"),
    LAST_MONTH("Last Month")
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

enum class QuizDifficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard")
}

enum class QuizQuestionType(val label: String) {
    MCQ("MCQ (5 Options)"),
    TRUE_FALSE("True / False"),
    FILL_BLANK("Fill in Blanks"),
    ONE_WORD("One-Word Answer")
}

enum class FlashcardDeckType(val title: String, val subtitle: String, val shortLabel: String) {
    QUANT_FORMULAS("Deck 1: Quant Formulas", "Squares 1-30, Cubes 1-20, SI/CI, Speed-Distance, % Tricks", "Quant Formulas"),
    ENGLISH_VOCAB("Deck 2: English Vocab", "High-frequency exam words — Synonyms & Antonyms", "English Vocab"),
    REASONING_RULES("Deck 3: Reasoning Rules", "Blood Relations, Direction Sense, Syllogism & Seating", "Reasoning Rules"),
    GA_CURRENT_AFFAIRS("Deck 4: GA & Current Affairs", "RBI, Monetary Policy, Banking Awareness & Weekly CA", "GA / CA")
}

data class FlashcardItem(
    val id: String = UUID.randomUUID().toString(),
    val deck: FlashcardDeckType,
    val front: String,
    val back: String,
    val cardStyle: String = "Q & A",
    val aiDetailedNote: String = "",
    val stage: Int = 0, // 0 = New/Wrong (Same session), 1 = Tomorrow (+1d), 2 = +3d, 3 = +7d
    val nextReviewDateIso: String = LocalDate.now().toString(),
    val wrongCount: Int = 0
)

data class DailyStreakPoint(
    val dayLabel: String,
    val fullDateLabel: String,
    val completedQuests: Int,
    val dateIso: String
)

data class PeriodStudyMetrics(
    val totalStudySeconds: Long = 0L,
    val totalQuestions: Int = 0,
    val correctQuestions: Int = 0,
    val wrongQuestions: Int = 0
) {
    fun formattedStudyTime(): String {
        val hrs = totalStudySeconds / 3600L
        val mins = (totalStudySeconds % 3600L) / 60L
        return if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
    }
}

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
    val topicTag: String,
    val formula: String = "",
    val stepByStep: String = "",
    val questionType: QuizQuestionType = QuizQuestionType.MCQ,
    val expectedTextAnswer: String = "",
    val passage: String = "",
    val sourcePageNumber: Int = 0,
    val hasVisualChart: Boolean = false,
    val solutionPageNumber: Int = 0
)

data class McqAttemptRecord(
    val questionId: String,
    val subject: Subject,
    val selectedOption: Int,
    val isCorrect: Boolean,
    val durationSeconds: Long,
    val dateIso: String = LocalDate.now().toString()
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
    val bucket: RevisionBucket = RevisionBucket.DAY_2,
    val wrongAttempts: Int = 1,
    val mastered: Boolean = false,
    val addedDateIso: String = LocalDate.now().toString(),
    val nextReviewDateIso: String = LocalDate.now().plusDays(1L).toString()
)

data class MistakeRecord(
    val id: String = UUID.randomUUID().toString(),
    val subject: Subject,
    val source: String,
    val title: String,
    val mistakeDetail: String,
    val correctionNote: String,
    val dateIso: String = LocalDate.now().toString()
)

data class MockTestReport(
    val id: String = UUID.randomUUID().toString(),
    val portal: MockPortal,
    val subject: Subject,
    val examTitle: String,
    val attachmentName: String,
    val attachmentMeta: String,
    val notes: String,
    val repeatedMistakes: List<String>,
    val newMistakes: List<String>,
    val nextSteps: List<String>,
    val openUiLang: String = "",
    val detailedCoachFeedback: String = "",
    val dateIso: String = LocalDate.now().toString()
)

data class QuizAttemptSummary(
    val dateLabel: String,
    val score: Int,
    val total: Int,
    val accuracyPct: Int,
    val durationSeconds: Long = 0L
)

data class SavedAiQuizRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val subject: Subject,
    val sourceType: String,
    val simpleSummary: String,
    val questions: List<McqQuestion>,
    val difficulty: QuizDifficulty = QuizDifficulty.MEDIUM,
    val questionType: QuizQuestionType = QuizQuestionType.MCQ,
    val language: String = "Auto",
    val customPrompt: String = "",
    val latestAccuracyPct: Int = 0,
    val latestScore: Int = 0,
    val dateLabel: String = LocalDate.now().toString(),
    val attemptHistory: List<QuizAttemptSummary> = emptyList(),
    val lastAttempts: Map<String, McqAttemptRecord> = emptyMap(),
    val strengths: List<String> = emptyList(),
    val areasToImprove: List<String> = emptyList(),
    val latestDurationSeconds: Long = 0L
)

data class StudyMaterialSession(
    val id: String = UUID.randomUUID().toString(),
    val sourceLabel: String,
    val sourceType: String,
    val subject: Subject,
    val simpleSummary: String,
    val questions: List<McqQuestion>,
    val difficulty: QuizDifficulty = QuizDifficulty.MEDIUM,
    val questionType: QuizQuestionType = QuizQuestionType.MCQ,
    val currentQuestionIndex: Int = 0,
    val attempts: Map<String, McqAttemptRecord> = emptyMap(),
    val isStarted: Boolean = false,
    val isPaused: Boolean = false,
    val isSubmitted: Boolean = false,
    val totalElapsedSeconds: Long = 0L,
    val language: String = "Auto",
    val customPrompt: String = "",
    val sourceNotesSnapshot: String = "",
    val strengths: List<String> = emptyList(),
    val areasToImprove: List<String> = emptyList(),
    val isLoadingInsights: Boolean = false,
    val sourceFileUriString: String = ""
)

data class UserProfile(
    val aspirantName: String = "Sharmila Devi",
    val targetExam: String = "IBPS PO / SBI PO 2027",
    val dailyGoalMinutes: Int = 180,
    val twoMinuteNudgeEnabled: Boolean = true,
    val dailyQuoteNotificationEnabled: Boolean = true,
    val motivationHour: Int = 8,
    val motivationMinute: Int = 0,
    val geminiApiKey: String = "",
    val isDarkMode: Boolean = true
)

data class CustomTimerPreset(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val durationSeconds: Long,
    val ringtoneLabel: String = "Default alarm sound"
)

data class SyllabusTopicItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val isCompleted: Boolean = false,
    val cumulativeSeconds: Long = 0L
)

data class SyllabusChapterItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val isCompleted: Boolean = false,
    val cumulativeSeconds: Long = 0L,
    val topics: List<SyllabusTopicItem> = emptyList()
) {
    fun progressFraction(): Float {
        if (topics.isEmpty()) return if (isCompleted) 1f else 0f
        return topics.count { it.isCompleted }.toFloat() / topics.size.toFloat()
    }

    fun totalSeconds(): Long = cumulativeSeconds + topics.sumOf { it.cumulativeSeconds }
}

data class SyllabusUnitItem(
    val id: String = UUID.randomUUID().toString(),
    val subject: Subject,
    val title: String,
    val isCompleted: Boolean = false,
    val cumulativeSeconds: Long = 0L,
    val chapters: List<SyllabusChapterItem> = emptyList()
) {
    fun progressFraction(): Float {
        if (chapters.isEmpty()) return if (isCompleted) 1f else 0f
        return chapters.map { it.progressFraction() }.average().toFloat()
    }

    fun totalSeconds(): Long = cumulativeSeconds + chapters.sumOf { it.totalSeconds() }
}

data class ActiveSyllabusTarget(
    val unitId: String,
    val chapterId: String? = null,
    val topicId: String? = null,
    val title: String,
    val subject: Subject
)


enum class CountdownType(val label: String) {
    EXAM("Exam Countdown"),
    SUBJECT("Subject Countdown"),
    DAILY_GOAL("Daily Goal Countdown")
}

enum class CountdownUrgency {
    GREEN,
    YELLOW,
    RED
}

data class CountdownItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val type: CountdownType = CountdownType.EXAM,
    val targetDateIso: String = LocalDate.now().plusDays(25).toString(),
    val subjectName: String = ""
) {
    fun daysRemaining(today: LocalDate = LocalDate.now()): Long {
        if (type == CountdownType.DAILY_GOAL) return 0L
        val target = runCatching { LocalDate.parse(targetDateIso) }.getOrElse { today.plusDays(25) }
        return ChronoUnit.DAYS.between(today, target).coerceAtLeast(0L)
    }

    fun urgency(today: LocalDate = LocalDate.now(), remainingDailyMinutes: Long = 0L): CountdownUrgency {
        if (type == CountdownType.DAILY_GOAL) {
            return when {
                remainingDailyMinutes <= 0L -> CountdownUrgency.GREEN
                remainingDailyMinutes <= 60L -> CountdownUrgency.YELLOW
                else -> CountdownUrgency.RED
            }
        }
        val d = daysRemaining(today)
        return when {
            d < 7L -> CountdownUrgency.RED
            d <= 15L -> CountdownUrgency.YELLOW
            else -> CountdownUrgency.GREEN
        }
    }

    fun motivationalMessage(today: LocalDate = LocalDate.now(), remainingDailyMinutes: Long = 0L): String {
        if (type == CountdownType.DAILY_GOAL) {
            return when {
                remainingDailyMinutes <= 0L -> "Daily target crushed! Great consistency."
                remainingDailyMinutes <= 45L -> "Almost there! Finish your last stretch."
                else -> "Stay focused — complete your daily study target."
            }
        }
        val d = daysRemaining(today)
        return when {
            d == 0L -> "Exam day is here! Stay calm and give your best."
            d == 1L -> "Only 1 day left. Light revision & confidence!"
            d < 7L -> "Only $d days left. Keep going!"
            d <= 15L -> "$d days left. Time for full mocks & revision!"
            else -> "$d days left. Build daily momentum!"
        }
    }
}

object BankerSeedDefaults {
    fun defaultCustomTimers(): List<CustomTimerPreset> = listOf(
        CustomTimerPreset(id = "preset_session_30", label = "1 session", durationSeconds = 30 * 60L),
        CustomTimerPreset(id = "preset_speed_math", label = "speed math", durationSeconds = 5 * 60L),
        CustomTimerPreset(id = "preset_examine", label = "Examine ur understanding", durationSeconds = 20 * 60L),
        CustomTimerPreset(id = "preset_dont_give_up", label = "don't give up 👏", durationSeconds = 4 * 60L)
    )

    fun defaultSyllabusUnits(): List<SyllabusUnitItem> = listOf(
        SyllabusUnitItem(
            id = "u_quant_di",
            subject = Subject.QUANT,
            title = "DI",
            chapters = listOf(
                SyllabusChapterItem(
                    id = "c_quant_table_di",
                    title = "Table DI",
                    topics = listOf(
                        SyllabusTopicItem(id = "t_quant_table_class", title = "Class"),
                        SyllabusTopicItem(id = "t_quant_table_practice", title = "Practice")
                    )
                ),
                SyllabusChapterItem(
                    id = "c_quant_bar_di",
                    title = "Bar Graph DI",
                    topics = listOf(
                        SyllabusTopicItem(id = "t_quant_bar_class", title = "Class"),
                        SyllabusTopicItem(id = "t_quant_bar_practice", title = "Practice")
                    )
                )
            )
        ),
        SyllabusUnitItem(
            id = "u_quant_pct",
            subject = Subject.QUANT,
            title = "Percentage & Ratio",
            chapters = listOf(
                SyllabusChapterItem(
                    id = "c_quant_pct_basics",
                    title = "Percentage Basics",
                    topics = listOf(
                        SyllabusTopicItem(id = "t_quant_pct_class", title = "Class"),
                        SyllabusTopicItem(id = "t_quant_pct_practice", title = "Practice")
                    )
                )
            )
        ),
        SyllabusUnitItem(
            id = "u_eng_rc",
            subject = Subject.ENGLISH,
            title = "Reading Comprehension",
            chapters = listOf(
                SyllabusChapterItem(
                    id = "c_eng_editorial",
                    title = "Editorial Analysis",
                    topics = listOf(
                        SyllabusTopicItem(id = "t_eng_vocab", title = "Vocab & Idioms"),
                        SyllabusTopicItem(id = "t_eng_rc_practice", title = "Practice")
                    )
                )
            )
        ),
        SyllabusUnitItem(
            id = "u_reas_puzzles",
            subject = Subject.REASONING,
            title = "Puzzles & Seating",
            chapters = listOf(
                SyllabusChapterItem(
                    id = "c_reas_floor",
                    title = "Floor & Flat Puzzles",
                    topics = listOf(
                        SyllabusTopicItem(id = "t_reas_floor_class", title = "Class"),
                        SyllabusTopicItem(id = "t_reas_floor_practice", title = "Practice")
                    )
                )
            )
        ),
        SyllabusUnitItem(
            id = "u_static_rbi",
            subject = Subject.STATIC_GK,
            title = "Banking Awareness",
            chapters = listOf(
                SyllabusChapterItem(
                    id = "c_static_rbi_policy",
                    title = "RBI & Monetary Policy",
                    topics = listOf(
                        SyllabusTopicItem(id = "t_static_rbi_notes", title = "Notes"),
                        SyllabusTopicItem(id = "t_static_rbi_quiz", title = "Practice")
                    )
                )
            )
        ),
        SyllabusUnitItem(
            id = "u_ca_monthly",
            subject = Subject.CURRENT_AFFAIRS,
            title = "Monthly Financial CA",
            chapters = listOf(
                SyllabusChapterItem(
                    id = "c_ca_banking_news",
                    title = "Banking & Economy News",
                    topics = listOf(
                        SyllabusTopicItem(id = "t_ca_read", title = "Weekly Digest"),
                        SyllabusTopicItem(id = "t_ca_revise", title = "Revision Quiz")
                    )
                )
            )
        )
    )

    fun defaultCountdowns(): List<CountdownItem> = listOf(
        CountdownItem(
            id = "cd_oicl_ao",
            title = "OICL AO",
            type = CountdownType.EXAM,
            targetDateIso = LocalDate.now().plusDays(25).toString()
        ),
        CountdownItem(
            id = "cd_quants_syllabus",
            title = "Quants Syllabus",
            type = CountdownType.SUBJECT,
            targetDateIso = LocalDate.now().plusDays(10).toString(),
            subjectName = "Quantitative Aptitude"
        ),
        CountdownItem(
            id = "cd_daily_goal",
            title = "Daily Study Target",
            type = CountdownType.DAILY_GOAL,
            targetDateIso = LocalDate.now().toString()
        )
    )
}
