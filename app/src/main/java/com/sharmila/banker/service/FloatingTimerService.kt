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
import kotlin.math.abs

/**
 * Floating Study Bubble Overlay (v3.0):
 * Draggable over YouTube / PDFs / other apps with 1-tap Minimize (tiny time pill) & Maximize (full controls).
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
    private var layoutParams: WindowManager.LayoutParams? = null
    private lateinit var timeLabel: TextView
    private lateinit var pauseResumeBtn: TextView
    private lateinit var minusBtn: TextView
    private lateinit var plusBtn: TextView
    private lateinit var controlsRow: LinearLayout
    private lateinit var rootContainer: LinearLayout

    private val handler = Handler(Looper.getMainLooper())
    private var isCountdown = true
    private var currentSeconds = 25 * 60L
    private var elapsedSeconds = 0L
    private var isRunning = true
    private var isMinimized = false

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (isRunning) {
                elapsedSeconds++
                if (isCountdown) {
                    if (currentSeconds > 0) {
                        currentSeconds--
                        if (currentSeconds == 0L) {
                            isRunning = false
                            AlarmSoundHelper.startAlarm(this@FloatingTimerService)
                        }
                    } else isRunning = false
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
        isMinimized = false

        startForeground(NOTIFICATION_ID, buildNotification())
        if (overlayView == null) {
            attachFloatingBubble()
            handler.post(tickRunnable)
        } else {
            applyBubbleSizeAndMode()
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
            .setContentText("Focus timer running over your reference apps. Tap bubble to minimize/maximize.")
            .setSmallIcon(R.drawable.ic_banker_notification)
            .setOngoing(true)
            .build()
    }

    private fun attachFloatingBubble() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        rootContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(16, 14, 16, 14)
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        minusBtn = makeControlButton("−") {
            currentSeconds = (currentSeconds - 60L).coerceAtLeast(0L)
            updateTimeText()
        }

        timeLabel = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(6, 0, 6, 0)
            text = formatTime(currentSeconds)
            setOnClickListener {
                // Tap time text when minimized to expand back!
                if (isMinimized) {
                    isMinimized = false
                    applyBubbleSizeAndMode()
                }
            }
        }

        plusBtn = makeControlButton("+") {
            currentSeconds += 60L
            updateTimeText()
        }

        topRow.addView(minusBtn)
        topRow.addView(timeLabel)
        topRow.addView(plusBtn)

        controlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 0)
        }

        val minimizeBtn = makeControlButton("▁") {
            isMinimized = true
            applyBubbleSizeAndMode()
        }

        val returnBtn = makeControlButton("↗") {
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

        controlsRow.addView(minimizeBtn)
        controlsRow.addView(returnBtn)
        controlsRow.addView(pauseResumeBtn)
        controlsRow.addView(completeBtn)

        rootContainer.addView(topRow)
        rootContainer.addView(controlsRow)

        val sizePx = (144 * resources.displayMetrics.density).toInt()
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
        layoutParams = params

        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        rootContainer.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = initX + dx
                    params.y = initY + dy
                    windowManager.updateViewLayout(rootContainer, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved && isMinimized) {
                        isMinimized = false
                        applyBubbleSizeAndMode()
                    }
                    true
                }
                else -> false
            }
        }

        overlayView = rootContainer
        applyBubbleSizeAndMode()
        windowManager.addView(rootContainer, params)
    }

    private fun applyBubbleSizeAndMode() {
        val density = resources.displayMetrics.density
        val params = layoutParams ?: return
        if (isMinimized) {
            minusBtn.visibility = View.GONE
            plusBtn.visibility = View.GONE
            controlsRow.visibility = View.GONE
            timeLabel.textSize = 13f
            rootContainer.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 24f * density
                setColor(Color.parseColor("#E60F2A4A"))
                setStroke(3, Color.parseColor("#10B981"))
            }
            params.width = (84 * density).toInt()
            params.height = (38 * density).toInt()
        } else {
            minusBtn.visibility = View.VISIBLE
            plusBtn.visibility = View.VISIBLE
            controlsRow.visibility = View.VISIBLE
            timeLabel.textSize = 14f
            rootContainer.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#F00F2A4A"))
                setStroke(4, Color.parseColor("#10B981"))
            }
            val sizePx = (148 * density).toInt()
            params.width = sizePx
            params.height = sizePx
        }
        if (overlayView?.isAttachedToWindow == true) {
            windowManager.updateViewLayout(rootContainer, params)
        }
    }

    private fun makeControlButton(symbol: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = symbol
            setTextColor(Color.parseColor("#E2F8F0"))
            textSize = 14f
            setPadding(8, 4, 8, 4)
            setOnClickListener { onClick() }
        }
    }

    private fun updateTimeText() {
        if (::timeLabel.isInitialized) {
            timeLabel.text = formatTime(currentSeconds)
        }
    }

    private fun formatTime(sec: Long): String {
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
    }

    override fun onDestroy() {
        AlarmSoundHelper.stopAlarm()
        handler.removeCallbacks(tickRunnable)
        overlayView?.let { windowManager.removeView(it) }
        overlayView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
