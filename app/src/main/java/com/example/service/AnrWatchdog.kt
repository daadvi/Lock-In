package com.example.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.os.SystemClock

/**
 * Registra atrasos da main thread sem abrir telas ou interromper outro aplicativo.
 */
object AnrWatchdog {
    private const val TAG = "AnrWatchdog"
    private const val BEAT_INTERVAL_MS = 1_000L
    private const val STALL_THRESHOLD_MS = 4_500L
    private const val RECOVERY_COOLDOWN_MS = 120_000L

    @Volatile
    private var started = false

    @Volatile
    private var lastBeat = 0L

    @Volatile
    private var lastRecovery = 0L

    /** Regra pura (testável): a main thread perdeu o batimento por tempo demais. */
    internal fun isStalled(lastBeatMs: Long, nowMs: Long, thresholdMs: Long = STALL_THRESHOLD_MS): Boolean =
        lastBeatMs > 0L && nowMs - lastBeatMs >= thresholdMs

    fun ensureStarted(context: Context) {
        if (started) return
        started = true
        val handler = Handler(Looper.getMainLooper())

        val beat = object : Runnable {
            override fun run() {
                lastBeat = SystemClock.uptimeMillis()
                handler.postDelayed(this, BEAT_INTERVAL_MS)
            }
        }
        handler.post(beat)

        Thread({
            while (true) {
                try {
                    Thread.sleep(BEAT_INTERVAL_MS)
                    val now = SystemClock.uptimeMillis()
                    if (!isStalled(lastBeat, now)) continue
                    if (now - lastRecovery < RECOVERY_COOLDOWN_MS) continue
                    lastRecovery = now
                    Log.w(TAG, "Main thread stalled ${now - lastBeat}ms")
                } catch (_: InterruptedException) {
                    return@Thread
                }
            }
        }, "anr-watchdog").apply { isDaemon = true }.start()
    }

}
