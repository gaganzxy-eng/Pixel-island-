package com.example.pixelisland.system

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.pixelisland.model.IslandActivity
import com.example.pixelisland.model.TimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TimerEngine(
  private val context: Context,
  private val coordinator: IslandStateCoordinator,
  private val clockMs: () -> Long = { SystemClock.elapsedRealtime() },
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {

  private var mode: TimerMode = TimerMode.COUNTDOWN
  private var label: String = "Focus Timer"
  private var totalMs: Long = 0L
  private var remainingMs: Long = 0L
  private var elapsedMs: Long = 0L
  private var isRunning: Boolean = false
  private var isCompleted: Boolean = false
  private var lapsMs: MutableList<Long> = mutableListOf()
  private var lastTickClockMs: Long = 0L
  private var tickerJob: Job? = null
  private var hapticEnabled: Boolean = true

  fun setHapticEnabled(enabled: Boolean) {
    hapticEnabled = enabled
  }

  fun startCountdown(durationMs: Long, customLabel: String = "Timer") {
    val safeDuration = durationMs.coerceAtLeast(1_000L)
    mode = TimerMode.COUNTDOWN
    label = customLabel
    totalMs = safeDuration
    remainingMs = safeDuration
    elapsedMs = 0L
    lapsMs.clear()
    isCompleted = false
    isRunning = true
    lastTickClockMs = clockMs()
    publishState()
    startTicker()
  }

  fun startStopwatch(customLabel: String = "Stopwatch") {
    mode = TimerMode.STOPWATCH
    label = customLabel
    totalMs = 0L
    remainingMs = 0L
    elapsedMs = 0L
    lapsMs.clear()
    isCompleted = false
    isRunning = true
    lastTickClockMs = clockMs()
    publishState()
    startTicker()
  }

  fun togglePlayPause() {
    if (isCompleted) {
      reset()
      return
    }
    if (isRunning) {
      updateAccumulatedDelta()
      isRunning = false
      tickerJob?.cancel()
      publishState()
    } else if (mode == TimerMode.STOPWATCH || remainingMs > 0L) {
      isRunning = true
      lastTickClockMs = clockMs()
      publishState()
      startTicker()
    }
  }

  fun addOneMinute() {
    if (mode != TimerMode.COUNTDOWN) return
    val bonus = 60_000L
    totalMs += bonus
    remainingMs += bonus
    isCompleted = false
    publishState()
    if (!isRunning) {
      isRunning = true
      lastTickClockMs = clockMs()
      startTicker()
    }
  }

  fun recordLap() {
    if (mode != TimerMode.STOPWATCH) return
    updateAccumulatedDelta()
    lapsMs.add(0, elapsedMs)
    if (lapsMs.size > 10) {
      lapsMs.removeAt(lapsMs.lastIndex)
    }
    publishState()
  }

  fun reset() {
    tickerJob?.cancel()
    isRunning = false
    isCompleted = false
    remainingMs = 0L
    totalMs = 0L
    elapsedMs = 0L
    lapsMs.clear()
    coordinator.setTimer(null)
  }

  private fun startTicker() {
    tickerJob?.cancel()
    tickerJob = scope.launch {
      while (isActive && isRunning) {
        delay(100L)
        updateAccumulatedDelta()
        publishState()
      }
    }
  }

  private fun updateAccumulatedDelta() {
    val now = clockMs()
    val delta = (now - lastTickClockMs).coerceAtLeast(0L)
    lastTickClockMs = now
    if (!isRunning) return

    when (mode) {
      TimerMode.COUNTDOWN -> {
        remainingMs = (remainingMs - delta).coerceAtLeast(0L)
        if (remainingMs == 0L) {
          isRunning = false
          isCompleted = true
          tickerJob?.cancel()
          onTimerCompleted()
        }
      }
      TimerMode.STOPWATCH -> {
        elapsedMs += delta
      }
    }
  }

  private fun onTimerCompleted() {
    if (hapticEnabled) {
      triggerVibration()
    }
    postCompletionNotification()
    coordinator.setExpanded(true)
  }

  private fun triggerVibration() {
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator?.vibrate(
          VibrationEffect.createWaveform(longArrayOf(0, 180, 100, 180), -1),
        )
      } else {
        @Suppress("DEPRECATION")
        val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          vib?.vibrate(VibrationEffect.createOneShot(220L, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
          @Suppress("DEPRECATION")
          vib?.vibrate(220L)
        }
      }
    }
  }

  private fun postCompletionNotification() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) return
    }

    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(
        CHANNEL_TIMER_ALERTS,
        context.getString(R.string.timer_alert_channel_name),
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = context.getString(R.string.timer_alert_channel_desc)
      }
      nm.createNotificationChannel(channel)
    }

    val notification = NotificationCompat.Builder(context, CHANNEL_TIMER_ALERTS)
      .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setContentTitle("$label complete")
      .setContentText("Your Dynamic Island timer has finished.")
      .setAutoCancel(true)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .build()

    nm.notify(NOTIF_ID_TIMER_COMPLETE, notification)
  }

  private fun publishState() {
    coordinator.setTimer(
      IslandActivity.TimerActivity(
        label = label,
        mode = mode,
        remainingMs = remainingMs,
        totalMs = totalMs,
        elapsedMs = elapsedMs,
        isRunning = isRunning,
        isCompleted = isCompleted,
        lapsMs = lapsMs.toList(),
      ),
    )
  }

  companion object {
    const val CHANNEL_TIMER_ALERTS = "pixel_island_timer_alerts"
    const val NOTIF_ID_TIMER_COMPLETE = 4102
  }
}
