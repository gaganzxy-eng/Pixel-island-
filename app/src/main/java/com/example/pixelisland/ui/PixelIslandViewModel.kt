package com.example.pixelisland.ui

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pixelisland.PixelIslandApp
import com.example.pixelisland.model.InstalledAppInfo
import com.example.pixelisland.model.IslandActivity
import com.example.pixelisland.model.IslandCoordinatorState
import com.example.pixelisland.model.IslandSettings
import com.example.pixelisland.model.PermissionStatus
import com.example.pixelisland.service.IslandNotificationListenerService
import com.example.pixelisland.service.IslandOverlayService
import com.example.pixelisland.system.PermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppDestination(val route: String) {
  STUDIO("studio"),
  CUSTOMIZE("customize"),
  MODULES("modules"),
  PRIVACY("privacy"),
}

class PixelIslandViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as PixelIslandApp

  val settingsState: StateFlow<IslandSettings> = app.settingsState
  val coordinatorState: StateFlow<IslandCoordinatorState> = app.coordinator.state
  val isTorchOn: StateFlow<Boolean> = app.torchMonitor.isTorchOn

  private val _permissionStatus = MutableStateFlow(PermissionHelper.getPermissionStatus(app))
  val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

  private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
  private val _appSearchQuery = MutableStateFlow("")
  val appSearchQuery: StateFlow<String> = _appSearchQuery.asStateFlow()

  val filteredApps: StateFlow<List<InstalledAppInfo>> = combine(
    _installedApps,
    settingsState,
    _appSearchQuery,
  ) { apps, settings, query ->
    val q = query.trim().lowercase()
    apps
      .map { it.copy(isBlocked = settings.blockedPackages.contains(it.packageName)) }
      .filter { q.isEmpty() || it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000L),
    initialValue = emptyList(),
  )

  private val _statusBannerMessage = MutableStateFlow<String?>(null)
  val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

  init {
    loadInstalledApps()
    refreshPermissions()
    app.torchMonitor.start()
  }

  fun refreshPermissions() {
    val latest = PermissionHelper.getPermissionStatus(app)
    _permissionStatus.value = latest
    if (!latest.notificationListenerEnabled) {
      app.coordinator.clearNotificationMemory()
      app.mediaMonitor.clear()
    } else {
      app.mediaMonitor.start()
    }
    if (latest.readPhoneStateGranted && settingsState.value.overlayEnabled) {
      app.callMonitor.start()
    }
    if (settingsState.value.overlayEnabled && latest.canDrawOverlays && !IslandOverlayService.isServiceRunning) {
      IslandOverlayService.start(app)
    }
  }

  fun loadInstalledApps() {
    viewModelScope.launch {
      _installedApps.value = app.installedAppsProvider.loadLaunchableApps(
        settingsState.value.blockedPackages,
      )
    }
  }

  fun updateAppSearchQuery(query: String) {
    _appSearchQuery.value = query
  }

  fun clearBannerMessage() {
    _statusBannerMessage.value = null
  }

  fun completeOnboarding() {
    viewModelScope.launch {
      app.settingsRepository.updateSettings { it.copy(onboardingCompleted = true) }
    }
  }

  fun setOverlayEnabled(enabled: Boolean) {
    if (enabled && !Settings.canDrawOverlays(app)) {
      _statusBannerMessage.value = "Grant 'Display over other apps' permission first."
      return
    }
    viewModelScope.launch {
      app.settingsRepository.updateSettings { it.copy(overlayEnabled = enabled) }
      if (enabled) {
        IslandOverlayService.start(app)
      } else {
        app.coordinator.setCalibrationMode(false)
        IslandOverlayService.stop(app)
      }
    }
  }

  fun toggleCalibrationMode() {
    val next = !coordinatorState.value.isCalibrationMode
    app.coordinator.setCalibrationMode(next)
  }

  fun updateSettings(transform: (IslandSettings) -> IslandSettings) {
    viewModelScope.launch {
      app.settingsRepository.updateSettings(transform)
    }
  }

  fun toggleBlockedPackage(packageName: String) {
    viewModelScope.launch {
      app.settingsRepository.toggleBlockedPackage(packageName)
    }
  }

  fun resetAllSettings() {
    viewModelScope.launch {
      app.settingsRepository.resetToDefaults(keepOnboarding = true)
      _statusBannerMessage.value = "Island settings restored to Pixel 10 defaults."
    }
  }

  fun triggerTestIsland() {
    app.coordinator.showPreviewTest(
      title = "Pixel Island Ready",
      subtitle = "Tap pill to toggle • Long-press to calibrate",
    )
    if (settingsState.value.overlayEnabled && Settings.canDrawOverlays(app)) {
      IslandOverlayService.start(app, triggerTest = true)
    }
  }

  fun triggerChargingPreview() {
    app.batteryMonitor.triggerManualChargingPreview()
  }

  fun triggerVolumePreview() {
    app.volumeMonitor.triggerVolumePreview()
  }

  fun triggerTorchToggle() {
    if (!app.torchMonitor.isTorchAvailable()) {
      val next = coordinatorState.value.primaryActivity !is IslandActivity.TorchActivity
      app.coordinator.setTorch(next)
      if (!next) _statusBannerMessage.value = "Camera flash unavailable on this device."
    } else {
      app.torchMonitor.toggleTorch()
    }
  }

  fun turnOffTorch() {
    app.torchMonitor.turnOff()
  }

  fun cycleRingerMode() {
    app.volumeMonitor.cycleRingerMode()
  }

  fun currentRingerLabel(): String = app.volumeMonitor.currentRingerModeLabel()

  fun triggerNotificationPreview() {
    app.coordinator.showNotification(
      IslandActivity.NotificationActivity(
        id = "preview_notif",
        key = "preview_notif",
        packageName = app.packageName,
        appName = "Pixel Island",
        title = "Sample Notification Preview",
        text = "Held in RAM only. Swipe up to dismiss.",
        canDismiss = true,
      ),
    )
  }

  fun triggerCallPreview() {
    val currentlyShowingCall = coordinatorState.value.primaryActivity is IslandActivity.CallActivity
    if (currentlyShowingCall) {
      app.coordinator.setCall(null)
    } else {
      app.coordinator.setCall(
        IslandActivity.CallActivity(
          callerLabel = "Alex Rivera",
          callStateLabel = "Preview Call",
          isIncoming = false,
          isOngoing = true,
          startedAtElapsedMs = android.os.SystemClock.elapsedRealtime(),
        ),
      )
    }
  }

  fun startCountdown(minutes: Int) {
    app.timerEngine.startCountdown(minutes * 60_000L, "$minutes min Timer")
  }

  fun startStopwatch() {
    app.timerEngine.startStopwatch("Stopwatch")
  }

  fun toggleTimerPlayPause() {
    app.timerEngine.togglePlayPause()
  }

  fun addTimerMinute() {
    app.timerEngine.addOneMinute()
  }

  fun lapTimer() {
    app.timerEngine.recordLap()
  }

  fun resetTimer() {
    app.timerEngine.reset()
  }

  fun toggleIslandExpanded() {
    if (permissionStatus.value.notificationListenerEnabled) {
      app.mediaMonitor.refreshSessions()
    }
    app.coordinator.toggleExpanded()
  }

  fun collapseIsland() {
    app.coordinator.setExpanded(false)
  }

  fun dismissCurrentIsland() {
    app.coordinator.dismissCurrentTransient()
  }

  fun switchToNextActivity() = app.coordinator.switchToNextActivity()
  fun switchToPreviousActivity() = app.coordinator.switchToPreviousActivity()
  fun promoteSecondaryActivity() = app.coordinator.promoteSecondaryToPrimary()
  fun cycleTimer(forward: Boolean) = app.timerEngine.cycleActiveTimer(forward)

  fun movePriorityCategoryUp(category: com.example.pixelisland.model.ActivityCategory) {
    updateSettings { cur ->
      val list = cur.activityPriorityOrder.toMutableList()
      val idx = list.indexOf(category)
      if (idx > 0) {
        list.removeAt(idx)
        list.add(idx - 1, category)
      }
      cur.copy(activityPriorityOrder = list)
    }
  }

  fun onMediaPlayPause() = app.mediaMonitor.togglePlayPause()
  fun onMediaNext() = app.mediaMonitor.skipNext()
  fun onMediaPrevious() = app.mediaMonitor.skipPrevious()
  fun onMediaSeek(posMs: Long) = app.mediaMonitor.seekTo(posMs)
  fun onOpenMediaApp() = app.mediaMonitor.openMediaApp()
  fun onOpenCallScreen() = app.callMonitor.openInCallScreen()
  fun onVolumeChange(stream: Int, level: Int) = app.volumeMonitor.setStreamVolume(stream, level)
  fun onToggleMute(stream: Int) = app.volumeMonitor.toggleMute(stream)
  fun onOpenNotification(notif: IslandActivity.NotificationActivity) {
    IslandNotificationListenerService.openNotification(notif, app)
  }
  fun onDismissNotification(notif: IslandActivity.NotificationActivity) {
    IslandNotificationListenerService.dismissNotification(notif.key)
    app.coordinator.dismissNotificationByKey(notif.key)
  }
}
