package com.sharmila.banker.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.sharmila.banker.MainActivity
import com.sharmila.banker.R
import kotlin.math.abs

/**
 * Floating Study Bubble Overlay (v3.4):
 * - Minimized state: Compact emerald-bordered pill with the Banker App Icon + live time.
 * - Expanded state: Modern icon controls (Banker App Icon to open app, Minimize, -1m, Pause/Play, +1m, Done).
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
    private lateinit var appIconView: ImageView
    private lateinit var timeLabel: TextView
    private lateinit var minimizeIconBtn: ImageView
    private lateinit var pauseResumeIconBtn: ImageView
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
                            updatePausePlayIcon()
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
            updatePausePlayIcon()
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
            .setContentText("Focus timer running over your study apps. Tap bubble to expand or minimize.")
            .setSmallIcon(R.drawable.ic_banker_notification)
            .setOngoing(true)
            .build()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun attachFloatingBubble() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        rootContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // Banker App Icon — visible in BOTH minimized pill and expanded card!
        appIconView = ImageView(this).apply {
            setImageResource(R.mipmap.ic_launcher)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply {
                marginEnd = dp(6)
            }
            contentDescription = "Banker App"
            setOnClickListener {
                if (isMinimized) {
                    isMinimized = false
                    applyBubbleSizeAndMode()
                } else {
                    val returnIntent = Intent(this@FloatingTimerService, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    startActivity(returnIntent)
                }
            }
        }

        timeLabel = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(4), 0, dp(4), 0)
            text = formatTime(currentSeconds)
            setOnClickListener {
                if (isMinimized) {
                    isMinimized = false
                    applyBubbleSizeAndMode()
                }
            }
        }

        minimizeIconBtn = makeCircularIconButton(
            resId = android.R.drawable.arrow_down_float,
            bgHex = "#243B53",
            tintHex = "#CBD5E1",
            sizeDp = 24,
            padDp = 5
        ) {
            isMinimized = true
            applyBubbleSizeAndMode()
        }

        topRow.addView(appIconView)
        topRow.addView(timeLabel)
        topRow.addView(minimizeIconBtn)

        controlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        }

        minusBtn = makePillTextButton("-1m") {
            currentSeconds = (currentSeconds - 60L).coerceAtLeast(0L)
            updateTimeText()
        }

        pauseResumeIconBtn = makeCircularIconButton(
            resId = android.R.drawable.ic_media_pause,
            bgHex = "#10B981",
            tintHex = "#06141F",
            sizeDp = 30,
            padDp = 6
        ) {
            isRunning = !isRunning
            if (!isRunning) AlarmSoundHelper.stopAlarm()
            updatePausePlayIcon()
        }

        plusBtn = makePillTextButton("+1m") {
            currentSeconds += 60L
            updateTimeText()
        }

        val completeIconBtn = makeCircularIconButton(
            resId = android.R.drawable.ic_menu_save,
            bgHex = "#1E3A5F",
            tintHex = "#34D399",
            sizeDp = 30,
            padDp = 6
        ) {
            AlarmSoundHelper.stopAlarm()
            sendBroadcast(Intent(ACTION_TIMER_COMPLETED).apply {
                setPackage(packageName)
                putExtra(EXTRA_ELAPSED_SECONDS, elapsedSeconds)
            })
            stopSelf()
        }

        controlsRow.addView(minusBtn)
        controlsRow.addView(pauseResumeIconBtn)
        controlsRow.addView(plusBtn)
        controlsRow.addView(completeIconBtn)

        rootContainer.addView(topRow)
        rootContainer.addView(controlsRow)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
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

    private fun updatePausePlayIcon() {
        if (::pauseResumeIconBtn.isInitialized) {
            pauseResumeIconBtn.setImageResource(
                if (isRunning) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            )
        }
    }

    private fun applyBubbleSizeAndMode() {
        val density = resources.displayMetrics.density
        val params = layoutParams ?: return
        if (isMinimized) {
            minimizeIconBtn.visibility = View.GONE
            controlsRow.visibility = View.GONE
            appIconView.layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply {
                marginEnd = dp(6)
            }
            timeLabel.textSize = 13.5f
            rootContainer.setPadding(dp(8), dp(6), dp(12), dp(6))
            rootContainer.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 24f * density
                setColor(Color.parseColor("#EB0B1B2E"))
                setStroke(dp(2), Color.parseColor("#10B981"))
            }
        } else {
            minimizeIconBtn.visibility = View.VISIBLE
            controlsRow.visibility = View.VISIBLE
            appIconView.layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply {
                marginEnd = dp(8)
            }
            timeLabel.textSize = 16f
            rootContainer.setPadding(dp(12), dp(10), dp(12), dp(10))
            rootContainer.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 22f * density
                setColor(Color.parseColor("#F20B1B2E"))
                setStroke(dp(2), Color.parseColor("#10B981"))
            }
        }
        params.width = WindowManager.LayoutParams.WRAP_CONTENT
        params.height = WindowManager.LayoutParams.WRAP_CONTENT
        if (overlayView?.isAttachedToWindow == true) {
            windowManager.updateViewLayout(rootContainer, params)
        }
    }

    private fun makeCircularIconButton(
        resId: Int,
        bgHex: String,
        tintHex: String,
        sizeDp: Int,
        padDp: Int,
        onClick: () -> Unit
    ): ImageView {
        return ImageView(this).apply {
            setImageResource(resId)
            setColorFilter(Color.parseColor(tintHex))
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(bgHex))
            }
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply {
                marginStart = dp(4)
                marginEnd = dp(4)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makePillTextButton(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.parseColor("#E2F8F0"))
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(5), dp(8), dp(5))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 14f * resources.displayMetrics.density
                setColor(Color.parseColor("#1E293B"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
            }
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
