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

    fun load(): PersistedBankerData {
        val raw = prefs.getString(KEY_STATE, null) ?: return PersistedBankerData()
        return runCatching {
            gson.fromJson(raw, PersistedBankerData::class.java) ?: PersistedBankerData()
        }.getOrElse { PersistedBankerData() }
    }

    fun save(data: PersistedBankerData) {
        runCatching {
            prefs.edit().putString(KEY_STATE, gson.toJson(data)).apply()
        }
    }

    companion object {
        private const val KEY_STATE = "persisted_banker_data"
    }
}
