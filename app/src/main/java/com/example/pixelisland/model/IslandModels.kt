package com.example.pixelisland.model

import android.app.PendingIntent
import android.graphics.Bitmap

enum class IslandPresentationState {
  HIDDEN,
  IDLE,
  COMPACT,
  MINIMAL,
  EXPANDED,
}

enum class ActivityCategory(val label: String) {
  CALL("Calls"),
  NOTIFICATION("Notifications"),
  TIMER("Timers"),
  MEDIA("Music & Media"),
  CHARGING("Battery & Charging"),
  VOLUME("Volume HUD"),
  TORCH("Flashlight"),
}

enum class IslandAccentPreset(val label: String, val colorHex: Long) {
  PIXEL_BLUE("Pixel Blue", 0xFF4C8DFF),
  DYNAMIC("Material You", 0xFF4C8DFF),
  EMERALD("Emerald Pulse", 0xFF10B981),
  AMBER("Amber Glow", 0xFFF59E0B),
  VIOLET("Violet Aura", 0xFF8B5CF6),
  PURE_WHITE("Pure White", 0xFFF8FAFC),
}

enum class AnimationSpeedPreset(
  val label: String,
  val stiffness: Float,
  val dampingRatio: Float,
) {
  SLOW("Silky", 240f, 0.82f),
  BALANCED("Elastic", 380f, 0.72f),
  SNAPPY("Snappy", 540f, 0.68f),
}

enum class AppThemeMode(val label: String) {
  OLED_DARK("OLED Dark"),
  SYSTEM("System"),
  LIGHT("Light"),
}

enum class TimerMode {
  COUNTDOWN,
  STOPWATCH,
}

data class PersistedTimerSnapshot(
  val id: String,
  val label: String,
  val mode: TimerMode,
  val remainingMs: Long,
  val totalMs: Long,
  val elapsedMs: Long,
  val isRunning: Boolean,
  val isCompleted: Boolean,
  val savedWallClockMs: Long,
  val lapsMs: List<Long> = emptyList(),
)

data class IslandSettings(
  val onboardingCompleted: Boolean = false,
  val overlayEnabled: Boolean = false,
  val autoStartOnBoot: Boolean = false,
  val compactWidthDp: Float = 148f,
  val expandedWidthDp: Float = 344f,
  val compactHeightDp: Float = 34f,
  val cornerRadiusDp: Float = 26f,
  val offsetXdp: Float = 0f,
  val offsetYdp: Float = 6f,
  val topMarginDp: Float = 0f,
  val cutoutGapDp: Float = 28f,
  val animationSpeed: AnimationSpeedPreset = AnimationSpeedPreset.BALANCED,
  val autoCollapseSeconds: Int = 6,
  val showWhenIdle: Boolean = true,
  val hapticFeedbackEnabled: Boolean = true,
  val swipeToDismissEnabled: Boolean = true,
  val accentPreset: IslandAccentPreset = IslandAccentPreset.PIXEL_BLUE,
  val themeMode: AppThemeMode = AppThemeMode.OLED_DARK,
  val enableNotifications: Boolean = true,
  val enableMedia: Boolean = true,
  val enableCalls: Boolean = true,
  val enableCharging: Boolean = true,
  val enableVolume: Boolean = true,
  val enableTimers: Boolean = true,
  val enableTorch: Boolean = true,
  val showTimerProgressBar: Boolean = true,
  val showNotificationPreview: Boolean = true,
  val hideSensitiveOnLockScreen: Boolean = true,
  val fullChargeAlertEnabled: Boolean = true,
  val blockedPackages: Set<String> = emptySet(),
  val activityPriorityOrder: List<ActivityCategory> = DEFAULT_PRIORITY_ORDER,
) {
  companion object {
    const val MIN_COMPACT_WIDTH_DP = 112f
    const val MAX_COMPACT_WIDTH_DP = 240f
    const val MIN_EXPANDED_WIDTH_DP = 280f
    const val MAX_EXPANDED_WIDTH_DP = 388f
    const val MIN_COMPACT_HEIGHT_DP = 26f
    const val MAX_COMPACT_HEIGHT_DP = 48f
    const val MIN_RADIUS_DP = 14f
    const val MAX_RADIUS_DP = 36f
    const val MIN_OFFSET_X_DP = -120f
    const val MAX_OFFSET_X_DP = 120f
    const val MIN_OFFSET_Y_DP = 0f
    const val MAX_OFFSET_Y_DP = 60f
    const val MIN_CUTOUT_GAP_DP = 0f
    const val MAX_CUTOUT_GAP_DP = 48f

    val DEFAULT_PRIORITY_ORDER = listOf(
      ActivityCategory.CALL,
      ActivityCategory.NOTIFICATION,
      ActivityCategory.TIMER,
      ActivityCategory.MEDIA,
      ActivityCategory.CHARGING,
      ActivityCategory.VOLUME,
      ActivityCategory.TORCH,
    )
  }
}

sealed interface IslandActivity {
  val id: String
  val category: ActivityCategory
  val priority: Int
  val timestampMs: Long
  val isTransient: Boolean

  data class CallActivity(
    override val id: String = "call",
    val callerLabel: String,
    val callStateLabel: String,
    val isIncoming: Boolean,
    val isOngoing: Boolean,
    val startedAtElapsedMs: Long,
    val packageName: String? = null,
    val contentIntent: PendingIntent? = null,
    override val timestampMs: Long = System.currentTimeMillis(),
  ) : IslandActivity {
    override val category: ActivityCategory = ActivityCategory.CALL
    override val priority: Int = 100
    override val isTransient: Boolean = false
  }

  data class VolumeActivity(
    override val id: String = "volume",
    val streamType: Int,
    val streamLabel: String,
    val currentLevel: Int,
    val maxLevel: Int,
    val isMuted: Boolean,
    override val timestampMs: Long = System.currentTimeMillis(),
  ) : IslandActivity {
    override val category: ActivityCategory = ActivityCategory.VOLUME
    override val priority: Int = 92
    override val isTransient: Boolean = true

    val fraction: Float
      get() = if (maxLevel <= 0) 0f else (currentLevel.toFloat() / maxLevel.toFloat()).coerceIn(0f, 1f)
  }

  data class TimerActivity(
    override val id: String = "timer",
    val label: String,
    val mode: TimerMode,
    val remainingMs: Long,
    val totalMs: Long,
    val elapsedMs: Long,
    val isRunning: Boolean,
    val isCompleted: Boolean,
    val lapsMs: List<Long> = emptyList(),
    override val timestampMs: Long = System.currentTimeMillis(),
  ) : IslandActivity {
    override val category: ActivityCategory = ActivityCategory.TIMER
    override val priority: Int = if (isCompleted) 95 else 82
    override val isTransient: Boolean = false

    val progressFraction: Float
      get() = when (mode) {
        TimerMode.COUNTDOWN ->
          if (totalMs <= 0L) 0f else (1f - (remainingMs.toFloat() / totalMs.toFloat())).coerceIn(0f, 1f)
        TimerMode.STOPWATCH -> ((elapsedMs % 60_000L) / 60_000f).coerceIn(0f, 1f)
      }
  }

  data class ChargingActivity(
    override val id: String = "charging",
    val percentage: Int,
    val isCharging: Boolean,
    val isFull: Boolean,
    val sourceLabel: String,
    val wattsEstimate: Float? = null,
    val isDisconnected: Boolean = false,
    val isLowBattery: Boolean = false,
    val isBatterySaver: Boolean = false,
    val isWireless: Boolean = false,
    val temperatureC: Float? = null,
    override val timestampMs: Long = System.currentTimeMillis(),
  ) : IslandActivity {
    override val category: ActivityCategory = ActivityCategory.CHARGING
    override val priority: Int = if (isLowBattery || isFull) 84 else 80
    override val isTransient: Boolean = true
  }

  data class NotificationActivity(
    override val id: String,
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val senderName: String = "",
    val groupKey: String = "",
    val isImportant: Boolean = false,
    val appIcon: Bitmap? = null,
    val isSensitive: Boolean = false,
    val progress: Int? = null,
    val progressMax: Int? = null,
    val contentIntent: PendingIntent? = null,
    val canDismiss: Boolean = true,
    override val timestampMs: Long = System.currentTimeMillis(),
  ) : IslandActivity {
    override val category: ActivityCategory = ActivityCategory.NOTIFICATION
    override val priority: Int = if (isImportant) 86 else 78
    override val isTransient: Boolean = progressMax == null
  }

  data class MediaActivity(
    override val id: String = "media",
    val packageName: String,
    val appName: String,
    val title: String,
    val artist: String,
    val album: String,
    val artwork: Bitmap? = null,
    val isPlaying: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val playbackSpeed: Float = 1f,
    val audioOutputLabel: String = "",
    val playbackStateLabel: String = if (isPlaying) "Playing" else "Paused",
    val sessionActivity: PendingIntent? = null,
    override val timestampMs: Long = System.currentTimeMillis(),
  ) : IslandActivity {
    override val category: ActivityCategory = ActivityCategory.MEDIA
    override val priority: Int = 65
    override val isTransient: Boolean = false

    val remainingMs: Long
      get() = if (durationMs <= 0L) 0L else (durationMs - positionMs).coerceAtLeast(0L)

    val progressFraction: Float
      get() = if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
  }

  data class TorchActivity(
    override val id: String = "torch",
    val isEnabled: Boolean,
    override val timestampMs: Long = System.currentTimeMillis(),
  ) : IslandActivity {
    override val category: ActivityCategory = ActivityCategory.TORCH
    override val priority: Int = 74
    override val isTransient: Boolean = false
  }

  data class PreviewTestActivity(
    override val id: String = "preview_test",
    val title: String,
    val subtitle: String,
    override val timestampMs: Long = System.currentTimeMillis(),
  ) : IslandActivity {
    override val category: ActivityCategory = ActivityCategory.NOTIFICATION
    override val priority: Int = 88
    override val isTransient: Boolean = true
  }
}

data class CutoutMetrics(
  val hasCutout: Boolean = true,
  val cutoutWidthDp: Float = 24f,
  val cutoutHeightDp: Float = 24f,
  val cutoutTopDp: Float = 10f,
  val cutoutCenterFractionX: Float = 0.5f,
  val screenWidthDp: Float = 412f,
  val screenHeightDp: Float = 915f,
  val isLandscape: Boolean = false,
)

data class IslandCoordinatorState(
  val primaryActivity: IslandActivity? = null,
  val secondaryActivity: IslandActivity? = null,
  val activeActivities: List<IslandActivity> = emptyList(),
  val activeTimers: List<IslandActivity.TimerActivity> = emptyList(),
  val notificationQueueSize: Int = 0,
  val presentationState: IslandPresentationState = IslandPresentationState.IDLE,
  val isCalibrationMode: Boolean = false,
  val isDeviceLocked: Boolean = false,
  val cutoutMetrics: CutoutMetrics = CutoutMetrics(),
)

data class PermissionStatus(
  val canDrawOverlays: Boolean = false,
  val notificationListenerEnabled: Boolean = false,
  val postNotificationsGranted: Boolean = false,
  val readPhoneStateGranted: Boolean = false,
  val batteryOptimizationIgnored: Boolean = false,
)

data class InstalledAppInfo(
  val packageName: String,
  val appName: String,
  val isBlocked: Boolean,
)
