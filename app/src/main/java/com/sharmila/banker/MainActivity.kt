package com.sharmila.banker

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.sharmila.banker.notifications.StudyReminderWorker
import com.sharmila.banker.service.FloatingTimerService
import com.sharmila.banker.ui.BankerApp
import com.sharmila.banker.ui.theme.BankerTheme
import com.sharmila.banker.viewmodel.BankerViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: BankerViewModel by viewModels()

    private val timerCompletedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val elapsed = intent?.getLongExtra(FloatingTimerService.EXTRA_ELAPSED_SECONDS, 0L) ?: 0L
            viewModel.completeTimerSession(extraSeconds = elapsed)
            Toast.makeText(
                this@MainActivity,
                "Floating study session logged (${elapsed / 60}m ${elapsed % 60}s)!",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestNotificationPermissionIfNeeded()
        StudyReminderWorker.scheduleAll(this)

        ContextCompat.registerReceiver(
            this,
            timerCompletedReceiver,
            IntentFilter(FloatingTimerService.ACTION_TIMER_COMPLETED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        setContent {
            BankerTheme {
                BankerApp(
                    viewModel = viewModel,
                    onLaunchFloatingTimer = { seconds, isCountdown ->
                        launchFloatingOverlay(seconds, isCountdown)
                    }
                )
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }
    }

    private fun launchFloatingOverlay(seconds: Long, isCountdown: Boolean) {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(
                this,
                "Enable 'Display over other apps' for Banker to use the floating bubble.",
                Toast.LENGTH_LONG
            ).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return
        }

        val serviceIntent = Intent(this, FloatingTimerService::class.java).apply {
            putExtra(FloatingTimerService.EXTRA_INITIAL_SECONDS, seconds)
            putExtra(FloatingTimerService.EXTRA_IS_COUNTDOWN, isCountdown)
        }
        ContextCompat.startForegroundService(this, serviceIntent)
        moveTaskToBack(true)
    }

    override fun onDestroy() {
        unregisterReceiver(timerCompletedReceiver)
        super.onDestroy()
    }
}
