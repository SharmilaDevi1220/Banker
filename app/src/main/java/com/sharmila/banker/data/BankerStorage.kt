package com.sharmila.banker.data

import android.content.Context
import com.google.gson.Gson
import com.sharmila.banker.model.*
import java.time.LocalDate

data class PersistedBankerData(
    val profile: UserProfile = UserProfile(),
    val dailyActivityByDate: Map<String, Int> = emptyMap(),
    val studySecondsByDate: Map<String, Long> = emptyMap(),
    val topics: List<StudyTopic> = BankerRepository.initialTopics(),
    val mcqAttemptsByDate: Map<String, Map<String, McqAttemptRecord>> = emptyMap(),
    val moodEntries: List<MoodEntry> = emptyList(),
    val revisionQueue: List<RevisionItem> = emptyList(),
    val mistakeSheet: List<MistakeRecord> = emptyList(),
    val mockReports: List<MockTestReport> = emptyList(),
    val flashcards: List<FlashcardItem> = BankerRepository.initialFlashcards(),
    val savedAiQuizzes: List<SavedAiQuizRecord> = emptyList(),
    val customTimers: List<CustomTimerPreset> = BankerSeedDefaults.defaultCustomTimers(),
    val syllabusUnits: List<SyllabusUnitItem> = BankerSeedDefaults.defaultSyllabusUnits(),
    val countdowns: List<CountdownItem> = BankerSeedDefaults.defaultCountdowns()
)

class BankerStorage(context: Context) {
    private val prefs = context.getSharedPreferences("banker_app_storage_v1", Context.MODE_PRIVATE)
    private val gson = Gson()

    @Suppress("USELESS_ELVIS")
    private fun sanitize(raw: PersistedBankerData?): PersistedBankerData {
        if (raw == null) return PersistedBankerData()
        val safeProfile = raw.profile ?: UserProfile()
        // Bug #6: Remove any legacy mock-analysis meta-questions so only topic questions appear in Revision
        val safeQueue = (raw.revisionQueue ?: emptyList()).mapNotNull { item ->
            if (item == null || item.question == null) null
            else if (item.question.id.startsWith("mock_")) null
            else item.copy(
                question = item.question.copy(
                    formula = item.question.formula ?: "",
                    stepByStep = item.question.stepByStep ?: "",
                    questionType = item.question.questionType ?: QuizQuestionType.MCQ,
                    expectedTextAnswer = item.question.expectedTextAnswer ?: "",
                    passage = item.question.passage ?: ""
                ),
                bucket = item.bucket ?: RevisionBucket.DAY_2,
                addedDateIso = item.addedDateIso ?: LocalDate.now().toString(),
                nextReviewDateIso = item.nextReviewDateIso ?: LocalDate.now().plusDays(1L).toString()
            )
        }
        val safeReports = (raw.mockReports ?: emptyList()).mapNotNull { r ->
            if (r == null) null
            else r.copy(
                detailedCoachFeedback = r.detailedCoachFeedback ?: "",
                openUiLang = r.openUiLang ?: ""
            )
        }
        val safeCards = (raw.flashcards ?: emptyList()).mapNotNull { c ->
            if (c == null || c.front == null || c.back == null) null
            else c.copy(
                deck = c.deck ?: FlashcardDeckType.QUANT_FORMULAS,
                cardStyle = c.cardStyle ?: "Q & A",
                aiDetailedNote = c.aiDetailedNote ?: "",
                nextReviewDateIso = c.nextReviewDateIso ?: LocalDate.now().toString()
            )
        }.ifEmpty { BankerRepository.initialFlashcards() }

        return PersistedBankerData(
            profile = safeProfile.copy(
                aspirantName = safeProfile.aspirantName ?: "Sharmila Devi",
                targetExam = safeProfile.targetExam ?: "IBPS PO / SBI PO 2027",
                geminiApiKey = safeProfile.geminiApiKey ?: ""
            ),
            dailyActivityByDate = raw.dailyActivityByDate ?: emptyMap(),
            studySecondsByDate = raw.studySecondsByDate ?: emptyMap(),
            topics = raw.topics ?: BankerRepository.initialTopics(),
            mcqAttemptsByDate = raw.mcqAttemptsByDate ?: emptyMap(),
            moodEntries = raw.moodEntries ?: emptyList(),
            revisionQueue = safeQueue,
            mistakeSheet = raw.mistakeSheet ?: emptyList(),
            mockReports = safeReports,
            flashcards = safeCards,
            savedAiQuizzes = (raw.savedAiQuizzes ?: emptyList()).mapNotNull { q ->
                if (q == null || q.title == null || q.questions == null) null
                else q.copy(
                    subject = q.subject ?: Subject.QUANT,
                    difficulty = q.difficulty ?: QuizDifficulty.MEDIUM,
                    questionType = q.questionType ?: QuizQuestionType.MCQ,
                    language = q.language ?: "Auto",
                    customPrompt = q.customPrompt ?: "",
                    attemptHistory = q.attemptHistory ?: emptyList(),
                    lastAttempts = q.lastAttempts ?: emptyMap(),
                    strengths = q.strengths ?: emptyList(),
                    areasToImprove = q.areasToImprove ?: emptyList()
                )
            },
            customTimers = (raw.customTimers ?: emptyList()).mapNotNull { t ->
                if (t == null || t.label == null) null
                else t.copy(ringtoneLabel = t.ringtoneLabel ?: "Default alarm sound")
            }.ifEmpty { BankerSeedDefaults.defaultCustomTimers() },
            syllabusUnits = (raw.syllabusUnits ?: emptyList()).mapNotNull { u ->
                if (u == null || u.title == null || u.subject == null) null
                else u.copy(
                    chapters = (u.chapters ?: emptyList()).mapNotNull { ch ->
                        if (ch == null || ch.title == null) null
                        else ch.copy(
                            topics = (ch.topics ?: emptyList()).mapNotNull { tp ->
                                if (tp == null || tp.title == null) null else tp
                            }
                        )
                    }
                )
            }.ifEmpty { BankerSeedDefaults.defaultSyllabusUnits() },
            countdowns = (raw.countdowns ?: emptyList()).mapNotNull { cd ->
                if (cd == null || cd.title == null) null
                else cd.copy(
                    id = cd.id ?: java.util.UUID.randomUUID().toString(),
                    type = cd.type ?: CountdownType.EXAM,
                    targetDateIso = cd.targetDateIso ?: LocalDate.now().plusDays(25).toString(),
                    subjectName = cd.subjectName ?: ""
                )
            }.ifEmpty { BankerSeedDefaults.defaultCountdowns() }
        )
    }

    fun load(): PersistedBankerData {
        val raw = prefs.getString(KEY_STATE, null) ?: return PersistedBankerData()
        return runCatching {
            sanitize(gson.fromJson(raw, PersistedBankerData::class.java))
        }.getOrElse { PersistedBankerData() }
    }

    fun save(data: PersistedBankerData) {
        runCatching {
            prefs.edit().putString(KEY_STATE, gson.toJson(data)).apply()
        }
    }

    fun exportJson(data: PersistedBankerData): String = gson.toJson(data)

    fun parseBackupJson(json: String): PersistedBankerData? {
        if (json.isBlank()) return null
        return runCatching {
            val parsed = gson.fromJson(json.trim(), PersistedBankerData::class.java)
            if (parsed == null) null else sanitize(parsed)
        }.getOrNull()
    }

    companion object {
        private const val KEY_STATE = "persisted_banker_data"
    }
}
