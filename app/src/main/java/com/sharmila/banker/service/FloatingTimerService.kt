package com.sharmila.banker.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.sharmila.banker.MainActivity
import com.sharmila.banker.R

/**
 * Floating Circle Overlay (Module 5 + Upgrade #7):
 * Runs as a compact, draggable circle over 3rd-party apps (such as YouTube for video references)
 * with controls to Increase (+), Decrease (-), Maximize/Return (↗), Pause/Resume (⏸/▶), and Complete (✓).
 */
class FloatingTimerService : Service() {

    companion object {
        const val EXTRA_INITIAL_SECONDS = "extra_initial_seconds"
        const val EXTRA_IS_COUNTDOWN = "extra_is_countdown"
        const val ACTION_TIMER_COMPLETED = "com.sharmila.banker.TIMER_COMPLETED"
        const val EXTRA_ELAPSED_SECONDS = "extra_elapsed_seconds"
        private const val CHANNEL_ID = "banker_floating_timer_channel"
        private const val NOTIFICATION_ID = 4025
    }

    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null
    private lateinit var timeLabel: TextView
    private lateinit var pauseResumeBtn: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var isCountdown = true
    private var currentSeconds = 25 * 60L
    private var elapsedSeconds = 0L
    private var isRunning = true

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (isRunning) {
                elapsedSeconds++
                if (isCountdown) {
                    if (currentSeconds > 0) currentSeconds-- else isRunning = false
                } else {
                    currentSeconds++
                }
                updateTimeText()
            }
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        currentSeconds = intent?.getLongExtra(EXTRA_INITIAL_SECONDS, 25 * 60L) ?: (25 * 60L)
        isCountdown = intent?.getBooleanExtra(EXTRA_IS_COUNTDOWN, true) ?: true
        isRunning = true

        startForeground(NOTIFICATION_ID, buildNotification())
        if (overlayView == null) {
            attachFloatingBubble()
            handler.post(tickRunnable)
        } else {
            updateTimeText()
        }
        return START_STICKY
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Banker Floating Study Timer",
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Banker Study Bubble Active")
            .setContentText("Focus timer running over your reference apps.")
            .setSmallIcon(R.drawable.ic_banker_notification)
            .setOngoing(true)
            .build()
    }

    private fun attachFloatingBubble() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(18, 18, 18, 18)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#0F2A4A"))
                setStroke(4, Color.parseColor("#10B981"))
            }
        }

        // Top row: -  TIME  +
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val minusBtn = makeControlButton("−") {
            currentSeconds = (currentSeconds - 60L).coerceAtLeast(0L)
            updateTimeText()
        }

        timeLabel = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(6, 0, 6, 0)
            text = formatTime(currentSeconds)
        }

        val plusBtn = makeControlButton("+") {
            currentSeconds += 60L
            updateTimeText()
        }

        topRow.addView(minusBtn)
        topRow.addView(timeLabel)
        topRow.addView(plusBtn)

        // Bottom row: ↗  ⏸/▶  ✓
        val controlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 0)
        }

        val maximizeBtn = makeControlButton("↗") {
            val returnIntent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(returnIntent)
        }

        pauseResumeBtn = makeControlButton("⏸") {
            isRunning = !isRunning
            pauseResumeBtn.text = if (isRunning) "⏸" else "▶"
        }

        val completeBtn = makeControlButton("✓") {
            sendBroadcast(Intent(ACTION_TIMER_COMPLETED).apply {
                setPackage(packageName)
                putExtra(EXTRA_ELAPSED_SECONDS, elapsedSeconds)
            })
            stopSelf()
        }

        controlsRow.addView(maximizeBtn)
        controlsRow.addView(pauseResumeBtn)
        controlsRow.addView(completeBtn)

        container.addView(topRow)
        container.addView(controlsRow)

        val sizePx = (136 * resources.displayMetrics.density).toInt()
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 260
        }

        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initX + (event.rawX - touchX).toInt()
                    params.y = initY + (event.rawY - touchY).toInt()
                    windowManager.updateViewLayout(container, params)
                    true
                }
                else -> false
            }
        }

        overlayView = container
        windowManager.addView(container, params)
    }

    private fun makeControlButton(symbol: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = symbol
            setTextColor(Color.parseColor("#E2F8F0"))
            textSize = 15f
            setPadding(10, 4, 10, 4)
            setOnClickListener { onClick() }
        }
    }

    private fun updateTimeText() {
        if (::timeLabel.isInitialized) {
            timeLabel.text = formatTime(currentSeconds)
        }
    }

    private fun formatTime(sec: Long): String {
        val m = sec / 60
        val s = sec % 60
        return String.format("%02d:%02d", m, s)
    }

    override fun onDestroy() {
        handler.removeCallbacks(tickRunnable)
        overlayView?.let { windowManager.removeView(it) }
        overlayView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
