package com.example.pixelisland.system

import com.example.pixelisland.model.CutoutMetrics
import com.example.pixelisland.model.IslandActivity
import com.example.pixelisland.model.IslandCoordinatorState
import com.example.pixelisland.model.IslandPresentationState
import com.example.pixelisland.model.IslandSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class IslandStateCoordinator(
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {

  val activityManager = ActivityManager(scope)

  private val settingsFlow = MutableStateFlow(IslandSettings())
  private val expandedFlow = MutableStateFlow(false)
  private val calibrationModeFlow = MutableStateFlow(false)
  private val deviceLockedFlow = MutableStateFlow(false)
  private val cutoutMetricsFlow = MutableStateFlow(CutoutMetrics())

  private var autoCollapseJob: Job? = null

  val state: StateFlow<IslandCoordinatorState> = combine(
    settingsFlow,
    activityManager.registry,
    activityManager.selectedActivityId,
    expandedFlow,
    calibrationModeFlow,
    deviceLockedFlow,
    cutoutMetricsFlow,
  ) { values ->
    val settings = values[0] as IslandSettings
    @Suppress("UNCHECKED_CAST")
    val registry = values[1] as Map<String, IslandActivity>
    val selectedId = values[2] as String?
    val isExpanded = values[3] as Boolean
    val isCalibration = values[4] as Boolean
    val isLocked = values[5] as Boolean
    val cutout = values[6] as CutoutMetrics

    // Use sorted resolution honoring user priority & manual selection
    val sorted = activityManager.resolveSortedActivities(settings)
    val primary = sorted.firstOrNull()
    val secondary = sorted.drop(1).firstOrNull { it.id != primary?.id }
    val timers = sorted.filterIsInstance<IslandActivity.TimerActivity>()
    val notifCount = sorted.count { it is IslandActivity.NotificationActivity }

    val presentation = when {
      isCalibration -> IslandPresentationState.COMPACT
      isExpanded -> IslandPresentationState.EXPANDED
      primary == null -> if (settings.showWhenIdle) IslandPresentationState.IDLE else IslandPresentationState.HIDDEN
      secondary != null -> IslandPresentationState.MINIMAL
      else -> IslandPresentationState.COMPACT
    }

    IslandCoordinatorState(
      primaryActivity = primary,
      secondaryActivity = secondary,
      activeActivities = sorted,
      activeTimers = timers,
      notificationQueueSize = notifCount,
      presentationState = presentation,
      isCalibrationMode = isCalibration,
      isDeviceLocked = isLocked,
      cutoutMetrics = cutout,
    )
  }.stateIn(
    scope = scope,
    started = SharingStarted.Eagerly,
    initialValue = IslandCoordinatorState(),
  )

  fun updateSettings(settings: IslandSettings) {
    settingsFlow.value = settings
    if (!settings.enableNotifications) {
      clearNotificationMemory()
    }
    if (!settings.enableMedia) {
      activityManager.remove(ID_MEDIA)
    }
    if (!settings.enableCalls) {
      activityManager.remove(ID_CALL)
    }
    if (!settings.enableTorch) {
      activityManager.remove(ID_TORCH)
    }
  }

  fun updateCutoutMetrics(metrics: CutoutMetrics) {
    cutoutMetricsFlow.value = metrics
  }

  fun setDeviceLocked(locked: Boolean) {
    deviceLockedFlow.value = locked
  }

  fun setCalibrationMode(enabled: Boolean) {
    calibrationModeFlow.value = enabled
    if (enabled) {
      expandedFlow.value = false
    }
  }

  fun setExpanded(expanded: Boolean) {
    expandedFlow.value = expanded
    scheduleAutoCollapseIfNeeded(expanded)
  }

  fun toggleExpanded() {
    setExpanded(!expandedFlow.value)
  }

  fun refreshInteractionTimer() {
    if (expandedFlow.value) {
      scheduleAutoCollapseIfNeeded(true)
    }
  }

  fun switchToNextActivity() {
    activityManager.switchToNext(settingsFlow.value)
    refreshInteractionTimer()
  }

  fun switchToPreviousActivity() {
    activityManager.switchToPrevious(settingsFlow.value)
    refreshInteractionTimer()
  }

  fun promoteSecondaryToPrimary() {
    val secondary = state.value.secondaryActivity ?: return
    activityManager.selectActivity(secondary.id)
    refreshInteractionTimer()
  }

  fun selectActivityById(id: String) {
    activityManager.selectActivity(id)
    refreshInteractionTimer()
  }

  fun setCall(call: IslandActivity.CallActivity?) {
    if (call == null) {
      activityManager.remove(ID_CALL)
      collapseIfEmpty()
    } else {
      activityManager.registerOrUpdate(call.copy(id = ID_CALL))
    }
  }

  fun setMedia(media: IslandActivity.MediaActivity?) {
    if (media == null) {
      activityManager.remove(ID_MEDIA)
      collapseIfEmpty()
    } else {
      activityManager.registerOrUpdate(media.copy(id = ID_MEDIA))
    }
  }

  fun setTimer(timer: IslandActivity.TimerActivity?) {
    if (timer == null) {
      activityManager.removeAllByPredicate { it is IslandActivity.TimerActivity }
      collapseIfEmpty()
    } else {
      activityManager.registerOrUpdate(timer)
    }
  }

  fun upsertTimer(timer: IslandActivity.TimerActivity) {
    activityManager.registerOrUpdate(timer)
  }

  fun removeTimer(timerId: String) {
    activityManager.remove(timerId)
    collapseIfEmpty()
  }

  fun setTorch(enabled: Boolean) {
    if (!enabled) {
      activityManager.remove(ID_TORCH)
      collapseIfEmpty()
    } else {
      activityManager.registerOrUpdate(IslandActivity.TorchActivity(id = ID_TORCH, isEnabled = true))
    }
  }

  fun showVolume(volume: IslandActivity.VolumeActivity) {
    if (!settingsFlow.value.enableVolume) return
    val ttl = if (expandedFlow.value) 5_200L else 2_600L
    activityManager.registerOrUpdate(volume.copy(id = ID_VOLUME), ttlMs = ttl)
  }

  fun showCharging(charging: IslandActivity.ChargingActivity) {
    if (!settingsFlow.value.enableCharging) return
    val ttl = if (charging.isLowBattery) 6_000L else 4_200L
    activityManager.registerOrUpdate(charging.copy(id = ID_CHARGING), ttlMs = ttl)
  }

  fun showNotification(notification: IslandActivity.NotificationActivity) {
    val settings = settingsFlow.value
    if (!settings.enableNotifications) return
    if (settings.blockedPackages.contains(notification.packageName)) return
    val ttl = if (notification.progressMax == null) {
      settings.autoCollapseSeconds.coerceIn(3, 20) * 1000L
    } else {
      null
    }
    activityManager.registerOrUpdate(notification, ttlMs = null)
    if (ttl != null) {
      activityManager.scheduleExpiration(notification.id, ttl) {
        !expandedFlow.value || state.value.primaryActivity?.id != notification.id
      }
    }
  }

  fun dismissNotificationByKey(key: String) {
    activityManager.removeAllByPredicate {
      it is IslandActivity.NotificationActivity && it.key == key
    }
    collapseIfEmpty()
  }

  fun clearNotificationMemory() {
    activityManager.removeAllByPredicate { it is IslandActivity.NotificationActivity }
    collapseIfEmpty()
  }

  fun showPreviewTest(title: String, subtitle: String) {
    activityManager.registerOrUpdate(
      IslandActivity.PreviewTestActivity(
        id = ID_PREVIEW,
        title = title,
        subtitle = subtitle,
      ),
      ttlMs = 8_000L,
      pinOnInsert = true,
    )
    expandedFlow.value = true
    scheduleAutoCollapseIfNeeded(true)
  }

  fun dismissCurrentTransient() {
    val current = state.value.primaryActivity
    when (current) {
      is IslandActivity.NotificationActivity,
      is IslandActivity.ChargingActivity,
      is IslandActivity.VolumeActivity,
      is IslandActivity.PreviewTestActivity,
      -> activityManager.remove(current.id)
      is IslandActivity.TimerActivity -> {
        if (current.isCompleted) {
          activityManager.remove(current.id)
        }
      }
      is IslandActivity.TorchActivity,
      is IslandActivity.MediaActivity,
      is IslandActivity.CallActivity,
      null,
      -> Unit
    }
    activityManager.clearSelection()
    expandedFlow.value = false
  }

  private fun collapseIfEmpty() {
    if (activityManager.registry.value.isEmpty()) {
      expandedFlow.value = false
    }
  }

  private fun scheduleAutoCollapseIfNeeded(expanded: Boolean) {
    autoCollapseJob?.cancel()
    if (!expanded) return
    val seconds = settingsFlow.value.autoCollapseSeconds.coerceIn(3, 30)
    autoCollapseJob = scope.launch {
      delay(seconds * 1000L)
      expandedFlow.value = false
      val primary = state.value.primaryActivity
      if (primary is IslandActivity.NotificationActivity && primary.progressMax == null) {
        activityManager.remove(primary.id)
      }
    }
  }

  companion object {
    const val ID_CALL = "call"
    const val ID_MEDIA = "media"
    const val ID_CHARGING = "charging"
    const val ID_VOLUME = "volume"
    const val ID_TORCH = "torch"
    const val ID_PREVIEW = "preview_test"
  }
}
