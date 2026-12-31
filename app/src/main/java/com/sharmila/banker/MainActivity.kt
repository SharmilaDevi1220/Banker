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
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import com.sharmila.banker.ui.theme.OpalDarkPalette
import com.sharmila.banker.ui.theme.OpalLightPalette
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.compose.runtime.mutableIntStateOf
import com.sharmila.banker.notifications.CountdownReminderReceiver
import com.sharmila.banker.notifications.MotivationAlarmReceiver
import com.sharmila.banker.widget.CountdownWidgetProvider
import com.sharmila.banker.notifications.StudyReminderWorker
import com.sharmila.banker.service.FloatingTimerService
import com.sharmila.banker.ui.BankerApp
import com.sharmila.banker.ui.theme.BankerTheme
import com.sharmila.banker.update.AppUpdater
import com.sharmila.banker.viewmodel.BankerViewModel
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: BankerViewModel by viewModels()

    private var pendingFloatingSeconds: Long? = null
    private var pendingFloatingCountdown: Boolean = true
    private var pendingInstallApk: File? = null
    private val openCountdownSignal = mutableIntStateOf(0)

    companion object {
        const val EXTRA_OPEN_SECTION = "extra_open_section"
        const val SECTION_COUNTDOWN = "countdown"
    }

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
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        requestNotificationPermissionIfNeeded()
        StudyReminderWorker.scheduleAll(this)
        val profile = viewModel.uiState.value.profile
        MotivationAlarmReceiver.scheduleDailyMotivation(this, profile.motivationHour, profile.motivationMinute)
        CountdownReminderReceiver.scheduleDaily9Am(this)
        CountdownWidgetProvider.refreshAllWidgets(this)
        handleDeepLinkIntent(intent)

        ContextCompat.registerReceiver(
            this,
            timerCompletedReceiver,
            IntentFilter(FloatingTimerService.ACTION_TIMER_COMPLETED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        setContent {
            val isDark by viewModel.isDarkMode.collectAsState()
            SideEffect {
                val barColor = if (isDark) OpalDarkPalette.bg else OpalLightPalette.bg
                @Suppress("DEPRECATION")
                window.statusBarColor = barColor.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = barColor.toArgb()
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
            BankerTheme(darkTheme = isDark) {
                BankerApp(
                    viewModel = viewModel,
                    onLaunchFloatingTimer = { seconds, isCountdown ->
                        launchFloatingOverlay(seconds, isCountdown)
                    },
                    onInstallDownloadedApk = { apkFile ->
                        installUpdateApk(apkFile)
                    },
                    openCountdownSignal = openCountdownSignal.intValue
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        if (intent?.getStringExtra(EXTRA_OPEN_SECTION) == SECTION_COUNTDOWN) {
            openCountdownSignal.intValue += 1
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkForAppUpdateOnResume()
        val pendingSec = pendingFloatingSeconds
        if (pendingSec != null && Settings.canDrawOverlays(this)) {
            pendingFloatingSeconds = null
            startFloatingBubbleService(pendingSec, pendingFloatingCountdown)
        }
        val pendingApk = pendingInstallApk
        if (pendingApk != null && pendingApk.exists() && AppUpdater.canInstallPackages(this)) {
            pendingInstallApk = null
            AppUpdater.launchApkInstaller(this, pendingApk)
        }
    }

    private fun installUpdateApk(apkFile: File) {
        if (!AppUpdater.canInstallPackages(this)) {
            pendingInstallApk = apkFile
            Toast.makeText(
                this,
                "Allow 'Install unknown apps' for Banker, then press Back to install automatically.",
                Toast.LENGTH_LONG
            ).show()
            startActivity(AppUpdater.createInstallPermissionIntent(this))
            return
        }
        AppUpdater.launchApkInstaller(this, apkFile)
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
            pendingFloatingSeconds = seconds
            pendingFloatingCountdown = isCountdown
            Toast.makeText(
                this,
                "Toggle 'Allow display over other apps' for Banker, then press Back — the bubble will start automatically!",
                Toast.LENGTH_LONG
            ).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return
        }
        startFloatingBubbleService(seconds, isCountdown)
    }

    private fun startFloatingBubbleService(seconds: Long, isCountdown: Boolean) {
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
