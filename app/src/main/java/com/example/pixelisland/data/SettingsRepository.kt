package com.example.pixelisland.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.pixelisland.model.ActivityCategory
import com.example.pixelisland.model.AnimationSpeedPreset
import com.example.pixelisland.model.AppThemeMode
import com.example.pixelisland.model.IslandAccentPreset
import com.example.pixelisland.model.IslandSettings
import com.example.pixelisland.model.PersistedTimerSnapshot
import com.example.pixelisland.model.TimerMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.pixelIslandDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "pixel_island_preferences"
)

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

  constructor(context: Context) : this(context.applicationContext.pixelIslandDataStore)

  private object Keys {
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
    val AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")
    val COMPACT_WIDTH_DP = floatPreferencesKey("compact_width_dp")
    val EXPANDED_WIDTH_DP = floatPreferencesKey("expanded_width_dp")
    val COMPACT_HEIGHT_DP = floatPreferencesKey("compact_height_dp")
    val CORNER_RADIUS_DP = floatPreferencesKey("corner_radius_dp")
    val OFFSET_X_DP = floatPreferencesKey("offset_x_dp")
    val OFFSET_Y_DP = floatPreferencesKey("offset_y_dp")
    val TOP_MARGIN_DP = floatPreferencesKey("top_margin_dp")
    val CUTOUT_GAP_DP = floatPreferencesKey("cutout_gap_dp")
    val ANIMATION_SPEED = stringPreferencesKey("animation_speed")
    val AUTO_COLLAPSE_SECONDS = intPreferencesKey("auto_collapse_seconds")
    val SHOW_WHEN_IDLE = booleanPreferencesKey("show_when_idle")
    val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
    val SWIPE_TO_DISMISS = booleanPreferencesKey("swipe_to_dismiss")
    val ACCENT_PRESET = stringPreferencesKey("accent_preset")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val ENABLE_NOTIFICATIONS = booleanPreferencesKey("enable_notifications")
    val ENABLE_MEDIA = booleanPreferencesKey("enable_media")
    val ENABLE_CALLS = booleanPreferencesKey("enable_calls")
    val ENABLE_CHARGING = booleanPreferencesKey("enable_charging")
    val ENABLE_VOLUME = booleanPreferencesKey("enable_volume")
    val ENABLE_TIMERS = booleanPreferencesKey("enable_timers")
    val ENABLE_TORCH = booleanPreferencesKey("enable_torch")
    val SHOW_TIMER_PROGRESS_BAR = booleanPreferencesKey("show_timer_progress_bar")
    val SHOW_NOTIFICATION_PREVIEW = booleanPreferencesKey("show_notification_preview")
    val HIDE_SENSITIVE_ON_LOCK_SCREEN = booleanPreferencesKey("hide_sensitive_on_lock_screen")
    val FULL_CHARGE_ALERT = booleanPreferencesKey("full_charge_alert")
    val BLOCKED_PACKAGES = stringSetPreferencesKey("blocked_packages")
    val PRIORITY_ORDER = stringPreferencesKey("activity_priority_order")
    val PERSISTED_TIMERS = stringPreferencesKey("persisted_timers_v1")
  }

  val settingsFlow: Flow<IslandSettings> =
    dataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(emptyPreferences())
        } else {
          throw exception
        }
      }
      .map { prefs -> mapPreferencesToSettings(prefs) }

  suspend fun updateSettings(transform: (IslandSettings) -> IslandSettings) {
    dataStore.edit { prefs ->
      val current = mapPreferencesToSettings(prefs)
      val updated = transform(current)
      prefs[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
      prefs[Keys.OVERLAY_ENABLED] = updated.overlayEnabled
      prefs[Keys.AUTO_START_ON_BOOT] = updated.autoStartOnBoot
      prefs[Keys.COMPACT_WIDTH_DP] = updated.compactWidthDp.coerceIn(
        IslandSettings.MIN_COMPACT_WIDTH_DP,
        IslandSettings.MAX_COMPACT_WIDTH_DP,
      )
      prefs[Keys.EXPANDED_WIDTH_DP] = updated.expandedWidthDp.coerceIn(
        IslandSettings.MIN_EXPANDED_WIDTH_DP,
        IslandSettings.MAX_EXPANDED_WIDTH_DP,
      )
      prefs[Keys.COMPACT_HEIGHT_DP] = updated.compactHeightDp.coerceIn(
        IslandSettings.MIN_COMPACT_HEIGHT_DP,
        IslandSettings.MAX_COMPACT_HEIGHT_DP,
      )
      prefs[Keys.CORNER_RADIUS_DP] = updated.cornerRadiusDp.coerceIn(
        IslandSettings.MIN_RADIUS_DP,
        IslandSettings.MAX_RADIUS_DP,
      )
      prefs[Keys.OFFSET_X_DP] = updated.offsetXdp.coerceIn(
        IslandSettings.MIN_OFFSET_X_DP,
        IslandSettings.MAX_OFFSET_X_DP,
      )
      prefs[Keys.OFFSET_Y_DP] = updated.offsetYdp.coerceIn(
        IslandSettings.MIN_OFFSET_Y_DP,
        IslandSettings.MAX_OFFSET_Y_DP,
      )
      prefs[Keys.TOP_MARGIN_DP] = updated.topMarginDp.coerceIn(0f, 48f)
      prefs[Keys.CUTOUT_GAP_DP] = updated.cutoutGapDp.coerceIn(
        IslandSettings.MIN_CUTOUT_GAP_DP,
        IslandSettings.MAX_CUTOUT_GAP_DP,
      )
      prefs[Keys.ANIMATION_SPEED] = updated.animationSpeed.name
      prefs[Keys.AUTO_COLLAPSE_SECONDS] = updated.autoCollapseSeconds.coerceIn(2, 30)
      prefs[Keys.SHOW_WHEN_IDLE] = updated.showWhenIdle
      prefs[Keys.HAPTIC_FEEDBACK] = updated.hapticFeedbackEnabled
      prefs[Keys.SWIPE_TO_DISMISS] = updated.swipeToDismissEnabled
      prefs[Keys.ACCENT_PRESET] = updated.accentPreset.name
      prefs[Keys.THEME_MODE] = updated.themeMode.name
      prefs[Keys.ENABLE_NOTIFICATIONS] = updated.enableNotifications
      prefs[Keys.ENABLE_MEDIA] = updated.enableMedia
      prefs[Keys.ENABLE_CALLS] = updated.enableCalls
      prefs[Keys.ENABLE_CHARGING] = updated.enableCharging
      prefs[Keys.ENABLE_VOLUME] = updated.enableVolume
      prefs[Keys.ENABLE_TIMERS] = updated.enableTimers
      prefs[Keys.ENABLE_TORCH] = updated.enableTorch
      prefs[Keys.SHOW_TIMER_PROGRESS_BAR] = updated.showTimerProgressBar
      prefs[Keys.SHOW_NOTIFICATION_PREVIEW] = updated.showNotificationPreview
      prefs[Keys.HIDE_SENSITIVE_ON_LOCK_SCREEN] = updated.hideSensitiveOnLockScreen
      prefs[Keys.FULL_CHARGE_ALERT] = updated.fullChargeAlertEnabled
      prefs[Keys.BLOCKED_PACKAGES] = updated.blockedPackages
      prefs[Keys.PRIORITY_ORDER] = normalizePriorityOrder(updated.activityPriorityOrder)
        .joinToString(",") { it.name }
    }
  }

  suspend fun toggleBlockedPackage(packageName: String) {
    updateSettings { current ->
      val next = current.blockedPackages.toMutableSet()
      if (!next.add(packageName)) {
        next.remove(packageName)
      }
      current.copy(blockedPackages = next)
    }
  }

  suspend fun resetToDefaults(keepOnboarding: Boolean = true) {
    updateSettings { current ->
      IslandSettings(
        onboardingCompleted = if (keepOnboarding) current.onboardingCompleted else false,
        overlayEnabled = current.overlayEnabled,
      )
    }
  }

  suspend fun saveTimerSnapshots(snapshots: List<PersistedTimerSnapshot>) {
    dataStore.edit { prefs ->
      if (snapshots.isEmpty()) {
        prefs.remove(Keys.PERSISTED_TIMERS)
      } else {
        prefs[Keys.PERSISTED_TIMERS] = serializeTimerSnapshots(snapshots)
      }
    }
  }

  suspend fun loadTimerSnapshots(): List<PersistedTimerSnapshot> {
    val prefs = dataStore.data
      .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
      .first()
    val raw = prefs[Keys.PERSISTED_TIMERS].orEmpty()
    return deserializeTimerSnapshots(raw)
  }

  private fun mapPreferencesToSettings(prefs: Preferences): IslandSettings {
    val defaults = IslandSettings()
    val animSpeed = prefs[Keys.ANIMATION_SPEED]
      ?.let { runCatching { AnimationSpeedPreset.valueOf(it) }.getOrNull() }
      ?: defaults.animationSpeed
    val accent = prefs[Keys.ACCENT_PRESET]
      ?.let { runCatching { IslandAccentPreset.valueOf(it) }.getOrNull() }
      ?: defaults.accentPreset
    val themeMode = prefs[Keys.THEME_MODE]
      ?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
      ?: defaults.themeMode
    val priorityOrder = prefs[Keys.PRIORITY_ORDER]
      ?.split(",")
      ?.mapNotNull { token -> runCatching { ActivityCategory.valueOf(token.trim()) }.getOrNull() }
      ?.let { normalizePriorityOrder(it) }
      ?: defaults.activityPriorityOrder

    return IslandSettings(
      onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: defaults.onboardingCompleted,
      overlayEnabled = prefs[Keys.OVERLAY_ENABLED] ?: defaults.overlayEnabled,
      autoStartOnBoot = prefs[Keys.AUTO_START_ON_BOOT] ?: defaults.autoStartOnBoot,
      compactWidthDp = prefs[Keys.COMPACT_WIDTH_DP] ?: defaults.compactWidthDp,
      expandedWidthDp = prefs[Keys.EXPANDED_WIDTH_DP] ?: defaults.expandedWidthDp,
      compactHeightDp = prefs[Keys.COMPACT_HEIGHT_DP] ?: defaults.compactHeightDp,
      cornerRadiusDp = prefs[Keys.CORNER_RADIUS_DP] ?: defaults.cornerRadiusDp,
      offsetXdp = prefs[Keys.OFFSET_X_DP] ?: defaults.offsetXdp,
      offsetYdp = prefs[Keys.OFFSET_Y_DP] ?: defaults.offsetYdp,
      topMarginDp = prefs[Keys.TOP_MARGIN_DP] ?: defaults.topMarginDp,
      cutoutGapDp = prefs[Keys.CUTOUT_GAP_DP] ?: defaults.cutoutGapDp,
      animationSpeed = animSpeed,
      autoCollapseSeconds = prefs[Keys.AUTO_COLLAPSE_SECONDS] ?: defaults.autoCollapseSeconds,
      showWhenIdle = prefs[Keys.SHOW_WHEN_IDLE] ?: defaults.showWhenIdle,
      hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: defaults.hapticFeedbackEnabled,
      swipeToDismissEnabled = prefs[Keys.SWIPE_TO_DISMISS] ?: defaults.swipeToDismissEnabled,
      accentPreset = accent,
      themeMode = themeMode,
      enableNotifications = prefs[Keys.ENABLE_NOTIFICATIONS] ?: defaults.enableNotifications,
      enableMedia = prefs[Keys.ENABLE_MEDIA] ?: defaults.enableMedia,
      enableCalls = prefs[Keys.ENABLE_CALLS] ?: defaults.enableCalls,
      enableCharging = prefs[Keys.ENABLE_CHARGING] ?: defaults.enableCharging,
      enableVolume = prefs[Keys.ENABLE_VOLUME] ?: defaults.enableVolume,
      enableTimers = prefs[Keys.ENABLE_TIMERS] ?: defaults.enableTimers,
      enableTorch = prefs[Keys.ENABLE_TORCH] ?: defaults.enableTorch,
      showTimerProgressBar = prefs[Keys.SHOW_TIMER_PROGRESS_BAR] ?: defaults.showTimerProgressBar,
      showNotificationPreview = prefs[Keys.SHOW_NOTIFICATION_PREVIEW] ?: defaults.showNotificationPreview,
      hideSensitiveOnLockScreen = prefs[Keys.HIDE_SENSITIVE_ON_LOCK_SCREEN] ?: defaults.hideSensitiveOnLockScreen,
      fullChargeAlertEnabled = prefs[Keys.FULL_CHARGE_ALERT] ?: defaults.fullChargeAlertEnabled,
      blockedPackages = prefs[Keys.BLOCKED_PACKAGES] ?: defaults.blockedPackages,
      activityPriorityOrder = priorityOrder,
    )
  }

  private fun normalizePriorityOrder(order: List<ActivityCategory>): List<ActivityCategory> {
    val distinct = order.distinct().toMutableList()
    for (cat in IslandSettings.DEFAULT_PRIORITY_ORDER) {
      if (!distinct.contains(cat)) distinct.add(cat)
    }
    return distinct
  }

  companion object {
    fun serializeTimerSnapshots(snapshots: List<PersistedTimerSnapshot>): String {
      return snapshots.joinToString("\n") { snap ->
        val safeLabel = snap.label.replace("|", " ").replace("\n", " ")
        val lapsStr = snap.lapsMs.joinToString(",")
        listOf(
          snap.id,
          safeLabel,
          snap.mode.name,
          snap.remainingMs.toString(),
          snap.totalMs.toString(),
          snap.elapsedMs.toString(),
          snap.isRunning.toString(),
          snap.isCompleted.toString(),
          snap.savedWallClockMs.toString(),
          lapsStr,
        ).joinToString("|")
      }
    }

    fun deserializeTimerSnapshots(raw: String): List<PersistedTimerSnapshot> {
      if (raw.isBlank()) return emptyList()
      return raw.lineSequence()
        .filter { it.isNotBlank() }
        .mapNotNull { line ->
          val parts = line.split("|")
          if (parts.size < 9) return@mapNotNull null
          val mode = runCatching { TimerMode.valueOf(parts[2]) }.getOrNull() ?: return@mapNotNull null
          val laps = parts.getOrNull(9)
            ?.split(",")
            ?.mapNotNull { it.toLongOrNull() }
            ?: emptyList()
          PersistedTimerSnapshot(
            id = parts[0],
            label = parts[1],
            mode = mode,
            remainingMs = parts[3].toLongOrNull() ?: 0L,
            totalMs = parts[4].toLongOrNull() ?: 0L,
            elapsedMs = parts[5].toLongOrNull() ?: 0L,
            isRunning = parts[6].toBooleanStrictOrNull() ?: false,
            isCompleted = parts[7].toBooleanStrictOrNull() ?: false,
            savedWallClockMs = parts[8].toLongOrNull() ?: 0L,
            lapsMs = laps,
          )
        }
        .toList()
    }
  }
}
