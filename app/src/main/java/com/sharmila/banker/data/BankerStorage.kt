package com.sharmila.banker.data

import android.content.Context
import com.google.gson.Gson
import com.sharmila.banker.model.*

data class PersistedBankerData(
    val profile: UserProfile = UserProfile(),
    val dailyActivityByDate: Map<String, Int> = emptyMap(),
    val topics: List<StudyTopic> = BankerRepository.initialTopics(),
    val mcqAttemptsByDate: Map<String, Map<String, McqAttemptRecord>> = emptyMap(),
    val moodEntries: List<MoodEntry> = emptyList(),
    val revisionQueue: List<RevisionItem> = emptyList(),
    val mistakeSheet: List<MistakeRecord> = emptyList(),
    val mockReports: List<MockTestReport> = emptyList()
)

class BankerStorage(context: Context) {
    private val prefs = context.getSharedPreferences("banker_app_storage_v1", Context.MODE_PRIVATE)
    private val gson = Gson()

    @Suppress("USELESS_ELVIS")
    private fun sanitize(raw: PersistedBankerData?): PersistedBankerData {
        if (raw == null) return PersistedBankerData()
        val safeProfile = raw.profile ?: UserProfile()
        return PersistedBankerData(
            profile = safeProfile.copy(
                aspirantName = safeProfile.aspirantName ?: "Aspirant",
                targetExam = safeProfile.targetExam ?: "IBPS PO / SBI PO 2026",
                geminiApiKey = safeProfile.geminiApiKey ?: ""
            ),
            dailyActivityByDate = raw.dailyActivityByDate ?: emptyMap(),
            topics = raw.topics ?: BankerRepository.initialTopics(),
            mcqAttemptsByDate = raw.mcqAttemptsByDate ?: emptyMap(),
            moodEntries = raw.moodEntries ?: emptyList(),
            revisionQueue = raw.revisionQueue ?: emptyList(),
            mistakeSheet = raw.mistakeSheet ?: emptyList(),
            mockReports = raw.mockReports ?: emptyList()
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

    fun exportJson(data: PersistedBankerData): String {
        return gson.toJson(data)
    }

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
