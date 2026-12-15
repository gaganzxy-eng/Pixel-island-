package com.example.pixelisland.system

import com.example.pixelisland.model.ActivityCategory
import com.example.pixelisland.model.IslandActivity
import com.example.pixelisland.model.IslandSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Centralized Multi-Activity Registry & Prioritization Engine.
 * Supports simultaneous Music, Multiple Timers, Notifications Queue, Charging, Calls, Volume, and Torch
 * without overwriting or destroying one activity when another updates.
 */
class ActivityManager(
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {

  private val _registry = MutableStateFlow<Map<String, IslandActivity>>(emptyMap())
  val registry: StateFlow<Map<String, IslandActivity>> = _registry.asStateFlow()

  private val _selectedActivityId = MutableStateFlow<String?>(null)
  val selectedActivityId: StateFlow<String?> = _selectedActivityId.asStateFlow()

  private val expirationJobs = ConcurrentHashMap<String, Job>()

  fun registerOrUpdate(
    activity: IslandActivity,
    ttlMs: Long? = null,
    pinOnInsert: Boolean = false,
  ) {
    expirationJobs.remove(activity.id)?.cancel()

    _registry.update { current ->
      val next = current.toMutableMap()
      // Avoid stale duplicate notifications sharing the exact same non-empty groupKey & packageName
      if (activity is IslandActivity.NotificationActivity && activity.groupKey.isNotBlank()) {
        val dupIds = next.values
          .filterIsInstance<IslandActivity.NotificationActivity>()
          .filter {
            it.id != activity.id &&
              it.packageName == activity.packageName &&
              it.groupKey == activity.groupKey &&
              it.title == activity.title
          }
          .map { it.id }
        dupIds.forEach { dupId ->
          expirationJobs.remove(dupId)?.cancel()
          next.remove(dupId)
        }
      }
      next[activity.id] = activity
      next
    }

    if (pinOnInsert) {
      _selectedActivityId.value = activity.id
    }

    if (ttlMs != null && ttlMs > 0L) {
      expirationJobs[activity.id] = scope.launch {
        delay(ttlMs)
        remove(activity.id)
      }
    }
  }

  fun cancelExpiration(id: String) {
    expirationJobs.remove(id)?.cancel()
  }

  fun scheduleExpiration(id: String, ttlMs: Long, predicate: () -> Boolean = { true }) {
    expirationJobs.remove(id)?.cancel()
    if (ttlMs <= 0L) return
    expirationJobs[id] = scope.launch {
      delay(ttlMs)
      if (predicate()) {
        remove(id)
      }
    }
  }

  fun remove(id: String) {
    expirationJobs.remove(id)?.cancel()
    _registry.update { current ->
      if (!current.containsKey(id)) current else current - id
    }
    if (_selectedActivityId.value == id) {
      _selectedActivityId.value = null
    }
  }

  fun removeAllByPredicate(predicate: (IslandActivity) -> Boolean) {
    val idsToRemove = _registry.value.values.filter(predicate).map { it.id }
    if (idsToRemove.isEmpty()) return
    idsToRemove.forEach { expirationJobs.remove(it)?.cancel() }
    _registry.update { current ->
      current - idsToRemove.toSet()
    }
    if (_selectedActivityId.value in idsToRemove) {
      _selectedActivityId.value = null
    }
  }

  fun selectActivity(id: String?) {
    if (id == null || _registry.value.containsKey(id)) {
      _selectedActivityId.value = id
    }
  }

  fun clearSelection() {
    _selectedActivityId.value = null
  }

  fun resolveSortedActivities(settings: IslandSettings): List<IslandActivity> {
    val filtered = _registry.value.values
      .filter { isActivityEnabled(it, settings) }
      .sortedWith(
        compareByDescending<IslandActivity> { effectivePriority(it, settings.activityPriorityOrder) }
          .thenByDescending { it.timestampMs }
          .thenBy { it.id },
      )

    val selectedId = _selectedActivityId.value
    if (selectedId != null) {
      val selectedIdx = filtered.indexOfFirst { it.id == selectedId }
      if (selectedIdx > 0) {
        val selected = filtered[selectedIdx]
        return listOf(selected) + filtered.filterIndexed { i, _ -> i != selectedIdx }
      }
    }
    return filtered
  }

  fun switchToNext(settings: IslandSettings): IslandActivity? {
    val sorted = resolveSortedActivities(settings)
    if (sorted.size <= 1) return sorted.firstOrNull()
    val next = sorted[1]
    _selectedActivityId.value = next.id
    return next
  }

  fun switchToPrevious(settings: IslandSettings): IslandActivity? {
    val sorted = resolveSortedActivities(settings)
    if (sorted.size <= 1) return sorted.firstOrNull()
    val prev = sorted.last()
    _selectedActivityId.value = prev.id
    return prev
  }

  private fun effectivePriority(
    activity: IslandActivity,
    priorityOrder: List<ActivityCategory>,
  ): Int {
    val orderIdx = priorityOrder.indexOf(activity.category)
    val baseScore = if (orderIdx >= 0) {
      (priorityOrder.size - orderIdx) * 100
    } else {
      activity.priority
    }

    val urgencyBoost = when (activity) {
      is IslandActivity.CallActivity -> if (activity.isIncoming) 800 else 250
      is IslandActivity.VolumeActivity -> 820
      is IslandActivity.NotificationActivity -> if (activity.isImportant) 360 else 280
      is IslandActivity.ChargingActivity -> if (activity.isLowBattery || activity.isFull) 480 else 420
      is IslandActivity.TimerActivity -> if (activity.isCompleted) 680 else 60
      is IslandActivity.TorchActivity -> 360
      is IslandActivity.PreviewTestActivity -> 550
      is IslandActivity.MediaActivity -> 40
    }
    return baseScore + urgencyBoost
  }

  private fun isActivityEnabled(activity: IslandActivity, settings: IslandSettings): Boolean {
    return when (activity) {
      is IslandActivity.CallActivity -> settings.enableCalls
      is IslandActivity.VolumeActivity -> settings.enableVolume
      is IslandActivity.TimerActivity -> settings.enableTimers
      is IslandActivity.ChargingActivity -> settings.enableCharging
      is IslandActivity.TorchActivity -> settings.enableTorch
      is IslandActivity.NotificationActivity ->
        settings.enableNotifications && !settings.blockedPackages.contains(activity.packageName)
      is IslandActivity.MediaActivity -> settings.enableMedia
      is IslandActivity.PreviewTestActivity -> true
    }
  }
}
