package com.sharmila.banker.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.sharmila.banker.MainActivity
import com.sharmila.banker.data.BankerRepository
import java.util.concurrent.TimeUnit

/**
 * Native Android Notifications for:
 * - Module 3: 2-Minute Rule Notifications
 * - Module 4: Daily Motivational Quotes
 */
class StudyReminderWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {

    override fun doWork(): Result {
        val type = inputData.getString(KEY_TYPE) ?: TYPE_TWO_MINUTE
        val title: String
        val body: String
        val notifId: Int

        if (type == TYPE_DAILY_QUOTE) {
            title = "Banker Daily Motivation"
            body = BankerRepository.quoteForToday()
            notifId = 3002
        } else {
            title = "2-Minute Rule Nudge"
            body = "Open Banker and study for just 2 minutes. One quick MCQ builds your streak!"
            notifId = 3001
        }

        showNotification(applicationContext, title, body, notifId)
        return Result.success()
    }

    companion object {
        private const val CHANNEL_ID = "banker_study_reminders"
        const val KEY_TYPE = "notification_type"
        const val TYPE_TWO_MINUTE = "two_minute_rule"
        const val TYPE_DAILY_QUOTE = "daily_quote"

        fun scheduleAll(context: Context) {
            val workManager = WorkManager.getInstance(context)

            val twoMinRequest = PeriodicWorkRequestBuilder<StudyReminderWorker>(4, TimeUnit.HOURS)
                .setInputData(workDataOf(KEY_TYPE to TYPE_TWO_MINUTE))
                .build()

            val dailyQuoteRequest = PeriodicWorkRequestBuilder<StudyReminderWorker>(24, TimeUnit.HOURS)
                .setInputData(workDataOf(KEY_TYPE to TYPE_DAILY_QUOTE))
                .build()

            workManager.enqueueUniquePeriodicWork(
                "banker_two_minute_rule",
                ExistingPeriodicWorkPolicy.KEEP,
                twoMinRequest
            )
            workManager.enqueueUniquePeriodicWork(
                "banker_daily_quote",
                ExistingPeriodicWorkPolicy.KEEP,
                dailyQuoteRequest
            )
        }

        fun sendInstantNudge(context: Context, type: String) {
            val title = if (type == TYPE_DAILY_QUOTE) "Banker Daily Motivation" else "2-Minute Rule Nudge"
            val body = if (type == TYPE_DAILY_QUOTE) {
                BankerRepository.quoteForToday()
            } else {
                "Just 2 minutes right now! Open Banker and knock out 1 MCQ to protect your streak."
            }
            showNotification(context, title, body, if (type == TYPE_DAILY_QUOTE) 3002 else 3001)
        }

        private fun showNotification(context: Context, title: String, body: String, id: Int) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Banker Study Reminders & Quotes",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                id,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            manager.notify(id, notification)
        }
    }
}
