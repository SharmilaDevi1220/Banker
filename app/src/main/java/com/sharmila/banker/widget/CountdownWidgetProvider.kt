package com.sharmila.banker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.sharmila.banker.MainActivity
import com.sharmila.banker.R
import com.sharmila.banker.data.BankerStorage
import com.sharmila.banker.model.CountdownItem
import com.sharmila.banker.model.CountdownType
import com.sharmila.banker.model.CountdownUrgency
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 100% Offline Home Screen Countdown Widget Provider (v3.4):
 * - Exam Countdown, Subject Countdown, and Daily Goal Countdown
 * - Live Days / Hours / Minutes display
 * - Urgency color coding (Green >15d, Yellow 7..15d, Red <7d)
 * - Dynamic motivational message
 * - Tap to open Banker directly to the Countdown section
 * - Supports multiple independent home-screen widgets
 */
class CountdownWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (widgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        for (widgetId in appWidgetIds) {
            prefs.remove(keyForWidget(widgetId))
        }
        prefs.apply()
    }

    companion object {
        private const val PREFS_NAME = "banker_widgets_prefs"

        private fun keyForWidget(appWidgetId: Int): String = "widget_countdown_id_$appWidgetId"

        fun saveWidgetCountdownId(context: Context, appWidgetId: Int, countdownId: String) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(keyForWidget(appWidgetId), countdownId)
                .apply()
        }

        fun getWidgetCountdownId(context: Context, appWidgetId: Int): String? {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(keyForWidget(appWidgetId), null)
        }

        fun refreshAllWidgets(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, CountdownWidgetProvider::class.java))
                for (id in ids) {
                    updateSingleWidget(context, manager, id)
                }
            }
        }

        fun updateSingleWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val storage = BankerStorage(context)
            val data = storage.load()
            val savedId = getWidgetCountdownId(context, appWidgetId)
            val item: CountdownItem = data.countdowns.firstOrNull { it.id == savedId }
                ?: data.countdowns.firstOrNull()
                ?: CountdownItem(
                    title = "OICL AO",
                    type = CountdownType.EXAM,
                    targetDateIso = LocalDate.now().plusDays(25).toString()
                )

            val today = LocalDate.now()
            val now = LocalDateTime.now()
            val todayStudyMinutes = (data.studySecondsByDate[today.toString()] ?: 0L) / 60L
            val dailyGoalMinutes = data.profile.dailyGoalMinutes.toLong().coerceAtLeast(30L)
            val remainingDailyMin = (dailyGoalMinutes - todayStudyMinutes).coerceAtLeast(0L)

            val urgency = item.urgency(today = today, remainingDailyMinutes = remainingDailyMin)
            val bgRes = when (urgency) {
                CountdownUrgency.GREEN -> R.drawable.widget_bg_green
                CountdownUrgency.YELLOW -> R.drawable.widget_bg_yellow
                CountdownUrgency.RED -> R.drawable.widget_bg_red
            }
            val accentColor = when (urgency) {
                CountdownUrgency.GREEN -> Color.parseColor("#10B981")
                CountdownUrgency.YELLOW -> Color.parseColor("#F59E0B")
                CountdownUrgency.RED -> Color.parseColor("#EF4444")
            }

            val badgeText = when (item.type) {
                CountdownType.EXAM -> "EXAM COUNTDOWN"
                CountdownType.SUBJECT -> "SUBJECT COUNTDOWN"
                CountdownType.DAILY_GOAL -> "DAILY GOAL"
            }

            val dateText: String
            val liveTimerText: String

            if (item.type == CountdownType.DAILY_GOAL) {
                dateText = "Today"
                if (remainingDailyMin <= 0L) {
                    liveTimerText = "Goal Done!"
                } else {
                    val h = remainingDailyMin / 60L
                    val m = remainingDailyMin % 60L
                    liveTimerText = if (h > 0L) "${h}h ${m}m left" else "${m}m left"
                }
            } else {
                val targetDate = runCatching { LocalDate.parse(item.targetDateIso) }.getOrElse { today.plusDays(25) }
                dateText = targetDate.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                val targetDateTime = targetDate.atStartOfDay()
                val diff = Duration.between(now, targetDateTime)
                if (diff.isNegative || diff.isZero) {
                    liveTimerText = "0d 0h 0m"
                } else {
                    val totalMinutes = diff.toMinutes()
                    val days = totalMinutes / (24L * 60L)
                    val hours = (totalMinutes % (24L * 60L)) / 60L
                    val mins = totalMinutes % 60L
                    liveTimerText = "${days}d ${hours}h ${mins}m"
                }
            }

            val motivation = item.motivationalMessage(today = today, remainingDailyMinutes = remainingDailyMin)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                action = "com.sharmila.banker.OPEN_COUNTDOWN_$appWidgetId"
                putExtra(MainActivity.EXTRA_OPEN_SECTION, MainActivity.SECTION_COUNTDOWN)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                7000 + appWidgetId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val views = RemoteViews(context.packageName, R.layout.widget_countdown).apply {
                setInt(R.id.widget_root, "setBackgroundResource", bgRes)
                setTextViewText(R.id.widget_badge, badgeText)
                setTextViewText(R.id.widget_date, dateText)
                setTextViewText(R.id.widget_title, item.title)
                setTextViewText(R.id.widget_live_timer, liveTimerText)
                setTextColor(R.id.widget_live_timer, accentColor)
                setTextViewText(R.id.widget_motivation, motivation)
                setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
