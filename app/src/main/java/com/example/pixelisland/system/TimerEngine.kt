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
import com.example.pixelisland.data.SettingsRepository
import com.example.pixelisland.model.IslandActivity
import com.example.pixelisland.model.PersistedTimerSnapshot
import com.example.pixelisland.model.TimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class TimerEngine(
  private val context: Context,
  private val coordinator: IslandStateCoordinator,
  private val settingsRepository: SettingsRepository? = null,
  private val clockMs: () -> Long = { SystemClock.elapsedRealtime() },
  private val wallClockMs: () -> Long = { System.currentTimeMillis() },
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {

  private data class TimerSlot(
    val id: String,
    var label: String,
    val mode: TimerMode,
    var totalMs: Long,
    var remainingMs: Long,
    var elapsedMs: Long,
    var isRunning: Boolean,
    var isCompleted: Boolean,
    val lapsMs: MutableList<Long> = mutableListOf(),
    var lastTickClockMs: Long,
  )

  private val slots = ConcurrentHashMap<String, TimerSlot>()
  private val idCounter = AtomicInteger(1)
  private var activeSlotId: String? = null
  private var tickerJob: Job? = null
  private var hapticEnabled: Boolean = true

  fun setHapticEnabled(enabled: Boolean) {
    hapticEnabled = enabled
  }

  fun startCountdown(durationMs: Long, customLabel: String = "Timer"): String {
    val safeDuration = durationMs.coerceAtLeast(1_000L)
    val id = "timer_${idCounter.getAndIncrement()}"
    val slot = TimerSlot(
      id = id,
      label = customLabel.ifBlank { "Timer" },
      mode = TimerMode.COUNTDOWN,
      totalMs = safeDuration,
      remainingMs = safeDuration,
      elapsedMs = 0L,
      isRunning = true,
      isCompleted = false,
      lastTickClockMs = clockMs(),
    )
    slots[id] = slot
    activeSlotId = id
    publishSlot(slot)
    coordinator.selectActivityById(id)
    ensureTickerRunning()
    persistSnapshots()
    return id
  }

  fun startStopwatch(customLabel: String = "Stopwatch"): String {
    val existingStopwatch = slots.values.firstOrNull { it.mode == TimerMode.STOPWATCH }
    if (existingStopwatch != null) {
      activeSlotId = existingStopwatch.id
      if (!existingStopwatch.isRunning) {
        existingStopwatch.isRunning = true
        existingStopwatch.lastTickClockMs = clockMs()
      }
      publishSlot(existingStopwatch)
      coordinator.selectActivityById(existingStopwatch.id)
      ensureTickerRunning()
      persistSnapshots()
      return existingStopwatch.id
    }

    val id = "stopwatch_${idCounter.getAndIncrement()}"
    val slot = TimerSlot(
      id = id,
      label = customLabel.ifBlank { "Stopwatch" },
      mode = TimerMode.STOPWATCH,
      totalMs = 0L,
      remainingMs = 0L,
      elapsedMs = 0L,
      isRunning = true,
      isCompleted = false,
      lastTickClockMs = clockMs(),
    )
    slots[id] = slot
    activeSlotId = id
    publishSlot(slot)
    coordinator.selectActivityById(id)
    ensureTickerRunning()
    persistSnapshots()
    return id
  }

  fun restorePersistedTimers() {
    val repo = settingsRepository ?: return
    scope.launch {
      val snapshots = runCatching { repo.loadTimerSnapshots() }.getOrDefault(emptyList())
      if (snapshots.isEmpty()) return@launch
      restoreFromSnapshots(snapshots)
    }
  }

  fun restoreFromSnapshots(snapshots: List<PersistedTimerSnapshot>) {
    val nowWall = wallClockMs()
    val nowMono = clockMs()
    var anyRunning = false

    snapshots.forEach { snap ->
      val wallDelta = (nowWall - snap.savedWallClockMs).coerceAtLeast(0L)
      var remaining = snap.remainingMs
      var elapsed = snap.elapsedMs
      var running = snap.isRunning
      var completed = snap.isCompleted

      if (running) {
        when (snap.mode) {
          TimerMode.COUNTDOWN -> {
            remaining = (remaining - wallDelta).coerceAtLeast(0L)
            if (remaining == 0L) {
              running = false
              completed = true
            }
          }
          TimerMode.STOPWATCH -> {
            elapsed += wallDelta
          }
        }
      }

      if (running) anyRunning = true
      val slot = TimerSlot(
        id = snap.id,
        label = snap.label,
        mode = snap.mode,
        totalMs = snap.totalMs,
        remainingMs = remaining,
        elapsedMs = elapsed,
        isRunning = running,
        isCompleted = completed,
        lapsMs = snap.lapsMs.toMutableList(),
        lastTickClockMs = nowMono,
      )
      slots[snap.id] = slot
      if (activeSlotId == null) activeSlotId = snap.id
      publishSlot(slot)
      if (completed) {
        onTimerCompleted(slot)
      }
    }

    if (anyRunning) {
      ensureTickerRunning()
    }
  }

  fun togglePlayPause(timerId: String? = null) {
    val slot = resolveTargetSlot(timerId) ?: return
    if (slot.isCompleted) {
      reset(slot.id)
      return
    }
    if (slot.isRunning) {
      updateSlotDelta(slot, clockMs())
      slot.isRunning = false
      publishSlot(slot)
      stopTickerIfIdle()
    } else if (slot.mode == TimerMode.STOPWATCH || slot.remainingMs > 0L) {
      slot.isRunning = true
      slot.lastTickClockMs = clockMs()
      publishSlot(slot)
      ensureTickerRunning()
    }
    persistSnapshots()
  }

  fun addOneMinute(timerId: String? = null) {
    val slot = resolveTargetSlot(timerId) ?: return
    if (slot.mode != TimerMode.COUNTDOWN) return
    val bonus = 60_000L
    slot.totalMs += bonus
    slot.remainingMs += bonus
    slot.isCompleted = false
    if (!slot.isRunning) {
      slot.isRunning = true
      slot.lastTickClockMs = clockMs()
      ensureTickerRunning()
    }
    publishSlot(slot)
    persistSnapshots()
  }

  fun recordLap(timerId: String? = null) {
    val slot = resolveTargetSlot(timerId) ?: return
    if (slot.mode != TimerMode.STOPWATCH) return
    updateSlotDelta(slot, clockMs())
    slot.lapsMs.add(0, slot.elapsedMs)
    if (slot.lapsMs.size > 10) {
      slot.lapsMs.removeAt(slot.lapsMs.lastIndex)
    }
    publishSlot(slot)
    persistSnapshots()
  }

  fun cycleActiveTimer(forward: Boolean = true) {
    val ids = slots.keys.toList().sorted()
    if (ids.size <= 1) return
    val curIdx = ids.indexOf(activeSlotId).coerceAtLeast(0)
    val nextIdx = if (forward) (curIdx + 1) % ids.size else (curIdx - 1 + ids.size) % ids.size
    val nextId = ids[nextIdx]
    activeSlotId = nextId
    coordinator.selectActivityById(nextId)
  }

  fun reset(timerId: String? = null) {
    if (timerId == null && slots.size <= 1) {
      val onlyId = slots.keys.firstOrNull()
      slots.clear()
      activeSlotId = null
      tickerJob?.cancel()
      if (onlyId != null) {
        coordinator.removeTimer(onlyId)
      } else {
        coordinator.setTimer(null)
      }
      persistSnapshots()
      return
    }

    val target = resolveTargetSlot(timerId) ?: return
    slots.remove(target.id)
    coordinator.removeTimer(target.id)
    activeSlotId = slots.keys.firstOrNull()
    activeSlotId?.let { coordinator.selectActivityById(it) }
    stopTickerIfIdle()
    persistSnapshots()
  }

  fun getActiveTimersSnapshot(): List<PersistedTimerSnapshot> {
    val nowWall = wallClockMs()
    return slots.values.map { slot ->
      PersistedTimerSnapshot(
        id = slot.id,
        label = slot.label,
        mode = slot.mode,
        remainingMs = slot.remainingMs,
        totalMs = slot.totalMs,
        elapsedMs = slot.elapsedMs,
        isRunning = slot.isRunning,
        isCompleted = slot.isCompleted,
        savedWallClockMs = nowWall,
        lapsMs = slot.lapsMs.toList(),
      )
    }
  }

  private fun resolveTargetSlot(explicitId: String?): TimerSlot? {
    if (explicitId != null) {
      slots[explicitId]?.let { return it }
    }
    val primaryTimer = coordinator.state.value.primaryActivity as? IslandActivity.TimerActivity
    if (primaryTimer != null && slots.containsKey(primaryTimer.id)) {
      activeSlotId = primaryTimer.id
      return slots[primaryTimer.id]
    }
    return activeSlotId?.let { slots[it] } ?: slots.values.firstOrNull()
  }

  private fun ensureTickerRunning() {
    if (tickerJob?.isActive == true) return
    tickerJob = scope.launch {
      while (isActive && slots.values.any { it.isRunning }) {
        delay(200L)
        val now = clockMs()
        var completedAny = false
        slots.values.forEach { slot ->
          if (slot.isRunning) {
            val finishedNow = updateSlotDelta(slot, now)
            publishSlot(slot)
            if (finishedNow) completedAny = true
          }
        }
        if (completedAny) {
          persistSnapshots()
        }
      }
      tickerJob = null
    }
  }

  private fun stopTickerIfIdle() {
    if (slots.values.none { it.isRunning }) {
      tickerJob?.cancel()
      tickerJob = null
    }
  }

  private fun updateSlotDelta(slot: TimerSlot, now: Long): Boolean {
    val delta = (now - slot.lastTickClockMs).coerceAtLeast(0L)
    slot.lastTickClockMs = now
    if (!slot.isRunning) return false

    when (slot.mode) {
      TimerMode.COUNTDOWN -> {
        slot.remainingMs = (slot.remainingMs - delta).coerceAtLeast(0L)
        if (slot.remainingMs == 0L) {
          slot.isRunning = false
          slot.isCompleted = true
          onTimerCompleted(slot)
          return true
        }
      }
      TimerMode.STOPWATCH -> {
        slot.elapsedMs += delta
      }
    }
    return false
  }

  private fun onTimerCompleted(slot: TimerSlot) {
    if (hapticEnabled) {
      triggerVibration()
    }
    postCompletionNotification(slot)
    coordinator.selectActivityById(slot.id)
    coordinator.setExpanded(true)
  }

  private fun persistSnapshots() {
    val repo = settingsRepository ?: return
    val snaps = getActiveTimersSnapshot()
    scope.launch {
      runCatching { repo.saveTimerSnapshots(snaps) }
    }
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

  private fun postCompletionNotification(slot: TimerSlot) {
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
      .setContentTitle("${slot.label} complete")
      .setContentText("Your Dynamic Island timer has finished.")
      .setAutoCancel(true)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .build()

    nm.notify(NOTIF_ID_TIMER_COMPLETE + slot.id.hashCode(), notification)
  }

  private fun publishSlot(slot: TimerSlot) {
    coordinator.upsertTimer(
      IslandActivity.TimerActivity(
        id = slot.id,
        label = slot.label,
        mode = slot.mode,
        remainingMs = slot.remainingMs,
        totalMs = slot.totalMs,
        elapsedMs = slot.elapsedMs,
        isRunning = slot.isRunning,
        isCompleted = slot.isCompleted,
        lapsMs = slot.lapsMs.toList(),
      ),
    )
  }

  companion object {
    const val CHANNEL_TIMER_ALERTS = "pixel_island_timer_alerts"
    const val NOTIF_ID_TIMER_COMPLETE = 4102
  }
}
