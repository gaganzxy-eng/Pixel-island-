package com.example.pixelisland.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.R
import com.example.pixelisland.PixelIslandApp
import com.example.pixelisland.model.IslandPresentationState
import com.example.pixelisland.model.IslandSettings
import com.example.pixelisland.system.CutoutHelper
import com.example.pixelisland.ui.components.DynamicIslandPill
import com.example.pixelisland.ui.components.IslandCallbacks
import com.example.ui.theme.PixelIslandTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class IslandOverlayService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val lifecycleOwner = OverlayLifecycleOwner()

  private var windowManager: WindowManager? = null
  private var overlayContainer: View? = null
  private var layoutParams: WindowManager.LayoutParams? = null
  private var lastAppliedPresentation: IslandPresentationState? = null
  private var expandedAtElapsedMs: Long = 0L

  private val app: PixelIslandApp
    get() = applicationContext as PixelIslandApp

  override fun onCreate() {
    super.onCreate()
    isServiceRunning = true
    lifecycleOwner.onCreate()
    startForegroundWithNotification()

    if (!Settings.canDrawOverlays(this)) {
      stopSelf()
      return
    }

    windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    app.coordinator.updateCutoutMetrics(CutoutHelper.readCutoutMetrics(this))

    startSystemMonitors()
    attachOverlayWindow()
    observeLayoutUpdates()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_PAUSE_OVERLAY -> {
        serviceScope.launch {
          app.settingsRepository.updateSettings { it.copy(overlayEnabled = false) }
          stopSelf()
        }
        return START_NOT_STICKY
      }
      ACTION_TRIGGER_TEST -> {
        app.coordinator.showPreviewTest(
          title = "Pixel Island Active",
          subtitle = "Live overlay running around Pixel camera cutout",
        )
      }
    }
    return START_STICKY
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    val cutout = CutoutHelper.readCutoutMetrics(this)
    app.coordinator.updateCutoutMetrics(cutout)
    updateWindowPosition(
      settings = app.settingsState.value,
      presentation = app.coordinator.state.value.presentationState,
    )
  }

  override fun onDestroy() {
    isServiceRunning = false
    stopSystemMonitors()
    detachOverlayWindow()
    lifecycleOwner.onDestroy()
    serviceScope.cancel()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun startSystemMonitors() {
    app.batteryMonitor.start()
    app.volumeMonitor.start()
    app.mediaMonitor.start()
    app.callMonitor.start()
    app.lockScreenMonitor.start()
    app.torchMonitor.start()
  }

  private fun stopSystemMonitors() {
    app.batteryMonitor.stop()
    app.volumeMonitor.stop()
    app.mediaMonitor.stop()
    app.callMonitor.stop()
    app.lockScreenMonitor.stop()
    app.torchMonitor.stop()
  }

  private fun attachOverlayWindow() {
    val wm = windowManager ?: return
    val settings = app.settingsState.value
    val cutout = app.coordinator.state.value.cutoutMetrics
    val density = resources.displayMetrics.density.coerceAtLeast(1f)
    val (xPx, yPx) = CutoutHelper.computeSafeWindowOffsetPx(
      settings = settings,
      cutout = cutout,
      islandWidthDp = settings.compactWidthDp + 16f,
      density = density,
    )

    val params = WindowManager.LayoutParams(
      WindowManager.LayoutParams.WRAP_CONTENT,
      WindowManager.LayoutParams.WRAP_CONTENT,
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
      },
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
        WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
      PixelFormat.TRANSLUCENT,
    ).apply {
      gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
      x = xPx
      y = yPx
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
      } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        layoutInDisplayCutoutMode =
          WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
      }
    }

    val composeView = ComposeView(this).apply {
      setViewTreeLifecycleOwner(lifecycleOwner)
      setViewTreeSavedStateRegistryOwner(lifecycleOwner)
      setViewTreeViewModelStoreOwner(lifecycleOwner)
      setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
      setContent {
        val uiSettings by app.settingsState.collectAsStateWithLifecycle()
        val coordState by app.coordinator.state.collectAsStateWithLifecycle()
        val torchOn by app.torchMonitor.isTorchOn.collectAsStateWithLifecycle()

        PixelIslandTheme(
          themeMode = uiSettings.themeMode,
          accentPreset = uiSettings.accentPreset,
        ) {
          Box(modifier = Modifier.wrapContentSize()) {
            DynamicIslandPill(
              coordinatorState = coordState,
              settings = uiSettings,
              callbacks = buildOverlayCallbacks(),
              showSimulatedCameraDot = false,
              isOverlayWindow = true,
              isTorchOn = torchOn,
              ringerModeLabel = app.volumeMonitor.currentRingerModeLabel(),
            )
          }
        }
      }
    }

    val container = object : FrameLayout(this) {
      override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.action == MotionEvent.ACTION_OUTSIDE &&
          app.coordinator.state.value.presentationState == IslandPresentationState.EXPANDED &&
          android.os.SystemClock.elapsedRealtime() - expandedAtElapsedMs > 160L
        ) {
          app.coordinator.setExpanded(false)
        }
        return super.dispatchTouchEvent(ev)
      }
    }.apply {
      setViewTreeLifecycleOwner(lifecycleOwner)
      setViewTreeSavedStateRegistryOwner(lifecycleOwner)
      setViewTreeViewModelStoreOwner(lifecycleOwner)
      addView(
        composeView,
        FrameLayout.LayoutParams(
          FrameLayout.LayoutParams.WRAP_CONTENT,
          FrameLayout.LayoutParams.WRAP_CONTENT,
        ),
      )
    }

    runCatching {
      wm.addView(container, params)
      overlayContainer = container
      layoutParams = params
      lastAppliedPresentation = app.coordinator.state.value.presentationState
    }
  }

  private fun detachOverlayWindow() {
    val view = overlayContainer ?: return
    runCatching {
      windowManager?.removeViewImmediate(view)
    }
    overlayContainer = null
    layoutParams = null
    lastAppliedPresentation = null
  }

  private fun observeLayoutUpdates() {
    serviceScope.launch {
      combine(app.settingsState, app.coordinator.state) { settings, coord ->
        settings to coord.presentationState
      }.collect { (settings, presentation) ->
        if (!Settings.canDrawOverlays(this@IslandOverlayService)) {
          stopSelf()
          return@collect
        }
        updateWindowPosition(settings, presentation)
      }
    }
  }

  private fun updateWindowPosition(
    settings: IslandSettings,
    presentation: IslandPresentationState,
  ) {
    val view = overlayContainer ?: return
    val params = layoutParams ?: return
    val wm = windowManager ?: return

    val widthDp = when (presentation) {
      IslandPresentationState.EXPANDED -> settings.expandedWidthDp
      IslandPresentationState.MINIMAL -> (settings.compactWidthDp + 34f).coerceAtMost(264f) + 16f
      else -> settings.compactWidthDp + 16f
    }
    val density = resources.displayMetrics.density.coerceAtLeast(1f)
    val (xPx, yPx) = CutoutHelper.computeSafeWindowOffsetPx(
      settings = settings,
      cutout = app.coordinator.state.value.cutoutMetrics,
      islandWidthDp = widthDp,
      density = density,
    )

    val presentationChanged = lastAppliedPresentation != presentation
    if (presentationChanged && presentation == IslandPresentationState.EXPANDED) {
      expandedAtElapsedMs = android.os.SystemClock.elapsedRealtime()
    }
    if (params.x != xPx || params.y != yPx || presentationChanged) {
      params.x = xPx
      params.y = yPx
      lastAppliedPresentation = presentation
      if (presentationChanged) {
        view.requestLayout()
      }
      runCatching { wm.updateViewLayout(view, params) }
    }
  }

  private fun buildOverlayCallbacks(): IslandCallbacks {
    return IslandCallbacks(
      onTapPill = {
        app.mediaMonitor.refreshSessions()
        app.coordinator.toggleExpanded()
      },
      onLongPressPill = {
        val currentCalib = app.coordinator.state.value.isCalibrationMode
        app.coordinator.setCalibrationMode(!currentCalib)
      },
      onSwipeDismiss = { app.coordinator.dismissCurrentTransient() },
      onSwipeNextActivity = { app.coordinator.switchToNextActivity() },
      onSwipePreviousActivity = { app.coordinator.switchToPreviousActivity() },
      onPromoteSecondaryActivity = { app.coordinator.promoteSecondaryToPrimary() },
      onCollapse = { app.coordinator.setExpanded(false) },
      onDragCalibration = { deltaXdp, deltaYdp ->
        serviceScope.launch {
          app.settingsRepository.updateSettings { cur ->
            cur.copy(
              offsetXdp = (cur.offsetXdp + deltaXdp).coerceIn(
                IslandSettings.MIN_OFFSET_X_DP,
                IslandSettings.MAX_OFFSET_X_DP,
              ),
              offsetYdp = (cur.offsetYdp + deltaYdp).coerceIn(
                IslandSettings.MIN_OFFSET_Y_DP,
                IslandSettings.MAX_OFFSET_Y_DP,
              ),
            )
          }
        }
      },
      onDragCalibrationEnd = {},
      onMediaPlayPause = { app.mediaMonitor.togglePlayPause() },
      onMediaNext = { app.mediaMonitor.skipNext() },
      onMediaPrevious = { app.mediaMonitor.skipPrevious() },
      onMediaSeek = { ms -> app.mediaMonitor.seekTo(ms) },
      onOpenMediaApp = {
        app.coordinator.setExpanded(false)
        app.mediaMonitor.openMediaApp()
      },
      onOpenNotification = { notif ->
        app.coordinator.setExpanded(false)
        IslandNotificationListenerService.openNotification(notif, this)
      },
      onDismissNotification = { notif ->
        IslandNotificationListenerService.dismissNotification(notif.key)
        app.coordinator.dismissNotificationByKey(notif.key)
      },
      onOpenCallScreen = {
        app.coordinator.setExpanded(false)
        app.callMonitor.openInCallScreen()
      },
      onVolumeChange = { stream, level ->
        app.volumeMonitor.setStreamVolume(stream, level)
        app.coordinator.refreshInteractionTimer()
      },
      onToggleMute = { stream ->
        app.volumeMonitor.toggleMute(stream)
        app.coordinator.refreshInteractionTimer()
      },
      onTimerPlayPause = {
        app.timerEngine.togglePlayPause()
        app.coordinator.refreshInteractionTimer()
      },
      onTimerAddMinute = {
        app.timerEngine.addOneMinute()
        app.coordinator.refreshInteractionTimer()
      },
      onTimerLap = {
        app.timerEngine.recordLap()
        app.coordinator.refreshInteractionTimer()
      },
      onTimerReset = {
        app.timerEngine.reset()
        app.coordinator.setExpanded(false)
      },
      onCycleTimer = { forward ->
        app.timerEngine.cycleActiveTimer(forward)
        app.coordinator.refreshInteractionTimer()
      },
      onToggleTorch = {
        app.torchMonitor.toggleTorch()
        app.coordinator.refreshInteractionTimer()
      },
      onTurnOffTorch = {
        app.torchMonitor.turnOff()
        app.coordinator.setExpanded(false)
      },
      onCycleRinger = {
        app.volumeMonitor.cycleRingerMode()
        app.coordinator.refreshInteractionTimer()
      },
      onStartQuickTimer = { mins ->
        app.timerEngine.startCountdown(mins * 60_000L, "$mins min Timer")
        app.coordinator.setExpanded(true)
      },
      onStartStopwatch = {
        app.timerEngine.startStopwatch("Stopwatch")
        app.coordinator.setExpanded(true)
      },
      onTriggerVolume = {
        app.volumeMonitor.triggerVolumePreview()
        app.coordinator.setExpanded(true)
      },
      onOpenApp = {
        app.coordinator.setExpanded(false)
        val intent = Intent(this, MainActivity::class.java).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        runCatching { startActivity(intent) }
      },
    )
  }

  private fun startForegroundWithNotification() {
    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(
        CHANNEL_OVERLAY_SERVICE,
        getString(R.string.overlay_service_channel_name),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = getString(R.string.overlay_service_channel_desc)
        setShowBadge(false)
      }
      nm.createNotificationChannel(channel)
    }

    val openAppIntent = PendingIntent.getActivity(
      this,
      0,
      Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val pauseIntent = PendingIntent.getService(
      this,
      1,
      Intent(this, IslandOverlayService::class.java).setAction(ACTION_PAUSE_OVERLAY),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(this, CHANNEL_OVERLAY_SERVICE)
      .setSmallIcon(android.R.drawable.ic_dialog_info)
      .setContentTitle(getString(R.string.overlay_service_notif_title))
      .setContentText(getString(R.string.overlay_service_notif_text))
      .setContentIntent(openAppIntent)
      .addAction(0, getString(R.string.overlay_service_action_pause), pauseIntent)
      .setOngoing(true)
      .setSilent(true)
      .build()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(
        NOTIF_ID_OVERLAY_SERVICE,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
      )
    } else {
      startForeground(NOTIF_ID_OVERLAY_SERVICE, notification)
    }
  }

  companion object {
    @Volatile
    var isServiceRunning: Boolean = false
      private set
    const val CHANNEL_OVERLAY_SERVICE = "pixel_island_overlay_channel"
    const val NOTIF_ID_OVERLAY_SERVICE = 4001
    const val ACTION_PAUSE_OVERLAY = "com.example.pixelisland.ACTION_PAUSE_OVERLAY"
    const val ACTION_TRIGGER_TEST = "com.example.pixelisland.ACTION_TRIGGER_TEST"

    fun start(context: Context, triggerTest: Boolean = false) {
      val intent = Intent(context, IslandOverlayService::class.java).apply {
        if (triggerTest) action = ACTION_TRIGGER_TEST
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      context.stopService(Intent(context, IslandOverlayService::class.java))
    }
  }
}
