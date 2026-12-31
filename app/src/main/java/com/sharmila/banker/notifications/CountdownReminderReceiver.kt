package com.sharmila.banker.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.sharmila.banker.MainActivity
import com.sharmila.banker.R
import com.sharmila.banker.data.BankerStorage
import com.sharmila.banker.model.CountdownType
import com.sharmila.banker.widget.CountdownWidgetProvider
import java.time.LocalDate
import java.util.Calendar

/**
 * 100% Offline Daily 9:00 AM Countdown Reminder Notification (v3.4):
 * Fires: "Today you have 25 days left for OICL AO. Start studying."
 * Tapping opens Banker directly to the Countdown section.
 */
class CountdownReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val data = BankerStorage(context).load()
        val primary = data.countdowns
            .filter { it.type != CountdownType.DAILY_GOAL }
            .minByOrNull { it.daysRemaining() }
            ?: data.countdowns.firstOrNull()

        if (primary != null) {
            val today = LocalDate.now()
            val body = if (primary.type == CountdownType.DAILY_GOAL) {
                "Daily study target: ${data.profile.dailyGoalMinutes / 60}h ${data.profile.dailyGoalMinutes % 60}m. Start studying now!"
            } else {
                val days = primary.daysRemaining(today)
                "Today you have $days days left for ${primary.title}. Start studying."
            }
            showNotification(context, "Banker Exam Countdown", body)
        }

        // Also refresh all home-screen widgets at 9 AM!
        CountdownWidgetProvider.refreshAllWidgets(context)
        // Re-schedule for tomorrow 9:00 AM
        scheduleDaily9Am(context)
    }

    private fun showNotification(context: Context, title: String, message: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Exam Countdown 9 AM Reminder",
            NotificationManager.IMPORTANCE_HIGH
        )
        manager.createNotificationChannel(channel)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_SECTION, MainActivity.SECTION_COUNTDOWN)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pi = PendingIntent.getActivity(
            context,
            5209,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_banker_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }

    companion object {
        private const val CHANNEL_ID = "banker_countdown_9am_channel"
        private const val NOTIFICATION_ID = 5209
        private const val REQUEST_CODE = 5209

        fun scheduleDaily9Am(context: Context) {
            runCatching {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val intent = Intent(context, CountdownReminderReceiver::class.java)
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    REQUEST_CODE,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 9)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) {
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                }
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    cal.timeInMillis,
                    pendingIntent
                )
            }
        }
    }
}
