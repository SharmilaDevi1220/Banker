package com.sharmila.banker.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper

/**
 * Bulletproof Alarm Sound Engine for Timer, Stopwatch & Floating Bubble.
 * Uses MediaPlayer (USAGE_ALARM, looping) -> Ringtone fallback -> ToneGenerator (STREAM_ALARM) fallback
 * so sound ALWAYS plays reliably across Samsung, OnePlus, Xiaomi, Vivo, and Pixel devices.
 */
object AlarmSoundHelper {
    private var mediaPlayer: MediaPlayer? = null
    private var ringtone: Ringtone? = null
    private var toneGenerator: ToneGenerator? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var beepRunnable: Runnable? = null

    @Synchronized
    fun startAlarm(context: Context, maxDurationMs: Long = 20_000L) {
        stopAlarm()
        val appCtx = context.applicationContext
        var started = false

        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        // Layer 1: MediaPlayer with explicit USAGE_ALARM + looping
        if (alarmUri != null) {
            runCatching {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(appCtx, alarmUri)
                    isLooping = true
                    setVolume(1.0f, 1.0f)
                    prepare()
                    start()
                }
                mediaPlayer = mp
                started = true
            }
        }

        // Layer 2: Ringtone fallback
        if (!started && alarmUri != null) {
            runCatching {
                val rt = RingtoneManager.getRingtone(appCtx, alarmUri)
                rt?.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                rt?.play()
                ringtone = rt
                started = rt != null
            }
        }

        // Layer 3: ToneGenerator (STREAM_ALARM) guaranteed fallback beep
        if (!started) {
            runCatching {
                val tg = ToneGenerator(AudioManager.STREAM_ALARM, 100)
                toneGenerator = tg
                var count = 0
                val r = object : Runnable {
                    override fun run() {
                        if (toneGenerator == null || count >= 12) return
                        runCatching { tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600) }
                        count++
                        mainHandler.postDelayed(this, 1000L)
                    }
                }
                beepRunnable = r
                mainHandler.post(r)
            }
        }

        mainHandler.postDelayed({ stopAlarm() }, maxDurationMs)
    }

    @Synchronized
    fun stopAlarm() {
        beepRunnable?.let { mainHandler.removeCallbacks(it) }
        beepRunnable = null
        mainHandler.removeCallbacksAndMessages(null)
        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        mediaPlayer = null
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }
}
