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

  private val settingsFlow = MutableStateFlow(IslandSettings())
  private val callFlow = MutableStateFlow<IslandActivity.CallActivity?>(null)
  private val volumeFlow = MutableStateFlow<IslandActivity.VolumeActivity?>(null)
  private val timerFlow = MutableStateFlow<IslandActivity.TimerActivity?>(null)
  private val chargingFlow = MutableStateFlow<IslandActivity.ChargingActivity?>(null)
  private val notificationFlow = MutableStateFlow<IslandActivity.NotificationActivity?>(null)
  private val mediaFlow = MutableStateFlow<IslandActivity.MediaActivity?>(null)
  private val previewTestFlow = MutableStateFlow<IslandActivity.PreviewTestActivity?>(null)

  private val expandedFlow = MutableStateFlow(false)
  private val calibrationModeFlow = MutableStateFlow(false)
  private val deviceLockedFlow = MutableStateFlow(false)
  private val cutoutMetricsFlow = MutableStateFlow(CutoutMetrics())

  private var autoCollapseJob: Job? = null
  private var volumeTimeoutJob: Job? = null
  private var chargingTimeoutJob: Job? = null
  private var notificationTimeoutJob: Job? = null
  private var previewTimeoutJob: Job? = null

  private val activitiesFlow = combine(
    callFlow,
    volumeFlow,
    timerFlow,
    chargingFlow,
    notificationFlow,
    mediaFlow,
    previewTestFlow,
  ) { values ->
    @Suppress("UNCHECKED_CAST")
    listOfNotNull(
      values[0] as? IslandActivity,
      values[1] as? IslandActivity,
      values[2] as? IslandActivity,
      values[3] as? IslandActivity,
      values[4] as? IslandActivity,
      values[5] as? IslandActivity,
      values[6] as? IslandActivity,
    )
  }

  val state: StateFlow<IslandCoordinatorState> = combine(
    settingsFlow,
    activitiesFlow,
    expandedFlow,
    calibrationModeFlow,
    deviceLockedFlow,
    cutoutMetricsFlow,
  ) { values ->
    val settings = values[0] as IslandSettings
    @Suppress("UNCHECKED_CAST")
    val rawActivities = values[1] as List<IslandActivity>
    val isExpanded = values[2] as Boolean
    val isCalibration = values[3] as Boolean
    val isLocked = values[4] as Boolean
    val cutout = values[5] as CutoutMetrics

    val enabledActivities = rawActivities
      .filter { isActivityEnabled(it, settings) }
      .sortedWith(compareByDescending<IslandActivity> { it.priority }.thenByDescending { it.timestampMs })

    val primary = enabledActivities.firstOrNull()
    val secondary = enabledActivities
      .drop(1)
      .firstOrNull { !it.isTransient }

    val presentation = when {
      isCalibration -> IslandPresentationState.COMPACT
      primary == null -> if (settings.showWhenIdle) IslandPresentationState.IDLE else IslandPresentationState.HIDDEN
      isExpanded -> IslandPresentationState.EXPANDED
      secondary != null -> IslandPresentationState.MINIMAL
      else -> IslandPresentationState.COMPACT
    }

    IslandCoordinatorState(
      primaryActivity = primary,
      secondaryActivity = secondary,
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
      notificationFlow.value = null
    }
    if (!settings.enableMedia) {
      mediaFlow.value = null
    }
    if (!settings.enableCalls) {
      callFlow.value = null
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
    if (state.value.primaryActivity == null && expanded) return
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

  fun setCall(call: IslandActivity.CallActivity?) {
    callFlow.value = call
    if (call == null && state.value.primaryActivity == null) {
      expandedFlow.value = false
    }
  }

  fun setMedia(media: IslandActivity.MediaActivity?) {
    mediaFlow.value = media
    if (media == null && state.value.primaryActivity == null) {
      expandedFlow.value = false
    }
  }

  fun setTimer(timer: IslandActivity.TimerActivity?) {
    timerFlow.value = timer
    if (timer == null && state.value.primaryActivity == null) {
      expandedFlow.value = false
    }
  }

  fun showVolume(volume: IslandActivity.VolumeActivity) {
    if (!settingsFlow.value.enableVolume) return
    volumeFlow.value = volume
    volumeTimeoutJob?.cancel()
    volumeTimeoutJob = scope.launch {
      delay(2_400L)
      if (!expandedFlow.value) {
        volumeFlow.value = null
      } else {
        delay(2_400L)
        volumeFlow.value = null
      }
    }
  }

  fun showCharging(charging: IslandActivity.ChargingActivity) {
    if (!settingsFlow.value.enableCharging) return
    chargingFlow.value = charging
    chargingTimeoutJob?.cancel()
    chargingTimeoutJob = scope.launch {
      delay(4_000L)
      chargingFlow.value = null
    }
  }

  fun showNotification(notification: IslandActivity.NotificationActivity) {
    val settings = settingsFlow.value
    if (!settings.enableNotifications) return
    if (settings.blockedPackages.contains(notification.packageName)) return
    notificationFlow.value = notification
    notificationTimeoutJob?.cancel()
    notificationTimeoutJob = scope.launch {
      val timeoutMs = (settings.autoCollapseSeconds.coerceIn(3, 20) * 1000L)
      delay(timeoutMs)
      if (!expandedFlow.value) {
        notificationFlow.value = null
      }
    }
  }

  fun dismissNotificationByKey(key: String) {
    if (notificationFlow.value?.key == key) {
      notificationFlow.value = null
      notificationTimeoutJob?.cancel()
      if (state.value.primaryActivity == null) {
        expandedFlow.value = false
      }
    }
  }

  fun clearNotificationMemory() {
    notificationTimeoutJob?.cancel()
    notificationFlow.value = null
  }

  fun showPreviewTest(title: String, subtitle: String) {
    previewTestFlow.value = IslandActivity.PreviewTestActivity(
      title = title,
      subtitle = subtitle,
    )
    expandedFlow.value = true
    previewTimeoutJob?.cancel()
    previewTimeoutJob = scope.launch {
      delay(8_000L)
      previewTestFlow.value = null
      expandedFlow.value = false
    }
    scheduleAutoCollapseIfNeeded(true)
  }

  fun dismissCurrentTransient() {
    val current = state.value.primaryActivity ?: return
    when (current) {
      is IslandActivity.NotificationActivity -> {
        notificationFlow.value = null
        notificationTimeoutJob?.cancel()
      }
      is IslandActivity.ChargingActivity -> {
        chargingFlow.value = null
        chargingTimeoutJob?.cancel()
      }
      is IslandActivity.VolumeActivity -> {
        volumeFlow.value = null
        volumeTimeoutJob?.cancel()
      }
      is IslandActivity.PreviewTestActivity -> {
        previewTestFlow.value = null
        previewTimeoutJob?.cancel()
      }
      is IslandActivity.TimerActivity -> {
        if (current.isCompleted) {
          timerFlow.value = null
        }
      }
      is IslandActivity.MediaActivity, is IslandActivity.CallActivity -> {
        // Ongoing system activities collapse rather than disappearing permanently
      }
    }
    expandedFlow.value = false
  }

  private fun scheduleAutoCollapseIfNeeded(expanded: Boolean) {
    autoCollapseJob?.cancel()
    if (!expanded) return
    val seconds = settingsFlow.value.autoCollapseSeconds.coerceIn(2, 30)
    autoCollapseJob = scope.launch {
      delay(seconds * 1000L)
      expandedFlow.value = false
      if (notificationFlow.value != null) {
        notificationFlow.value = null
      }
    }
  }

  private fun isActivityEnabled(activity: IslandActivity, settings: IslandSettings): Boolean {
    return when (activity) {
      is IslandActivity.CallActivity -> settings.enableCalls
      is IslandActivity.VolumeActivity -> settings.enableVolume
      is IslandActivity.TimerActivity -> settings.enableTimers
      is IslandActivity.ChargingActivity -> settings.enableCharging
      is IslandActivity.NotificationActivity ->
        settings.enableNotifications && !settings.blockedPackages.contains(activity.packageName)
      is IslandActivity.MediaActivity -> settings.enableMedia
      is IslandActivity.PreviewTestActivity -> true
    }
  }
}
