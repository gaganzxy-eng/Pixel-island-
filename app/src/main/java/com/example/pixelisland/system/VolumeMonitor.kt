package com.example.pixelisland.system

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.pixelisland.model.IslandActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class VolumeMonitor(
  private val context: Context,
  private val coordinator: IslandStateCoordinator,
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {

  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
  private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
  private val notificationManager =
    context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

  private var registered = false
  private var watcherJob: Job? = null

  private var lastMusicVol = -1
  private var lastRingVol = -1
  private var lastAlarmVol = -1
  private var lastCallVol = -1
  private var lastMusicMuted = false
  private var lastRingMuted = false
  private var lastAlarmMuted = false
  private var lastCallMuted = false
  private var lastRingerMode = -1

  private val volumeReceiver = object : BroadcastReceiver() {
    override fun onReceive(ctx: Context?, intent: Intent?) {
      when (intent?.action) {
        ACTION_VOLUME_CHANGED -> {
          val streamType = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, AudioManager.STREAM_MUSIC)
          publishStreamVolume(streamType)
        }
        AudioManager.RINGER_MODE_CHANGED_ACTION -> {
          val ringer = audioManager?.ringerMode ?: return
          if (ringer != lastRingerMode) {
            lastRingerMode = ringer
            publishStreamVolume(AudioManager.STREAM_RING)
          }
        }
        Intent.ACTION_SCREEN_ON -> startScreenOnWatcherIfNeeded()
        Intent.ACTION_SCREEN_OFF -> stopScreenOnWatcher()
      }
    }
  }

  private val settingsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
    override fun onChange(selfChange: Boolean) {
      checkPolledVolumeChanges()
    }
  }

  fun start() {
    if (registered) return
    snapshotCurrentVolumes()
    val filter = IntentFilter().apply {
      addAction(ACTION_VOLUME_CHANGED)
      addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
      addAction(Intent.ACTION_SCREEN_ON)
      addAction(Intent.ACTION_SCREEN_OFF)
    }
    ContextCompat.registerReceiver(
      context,
      volumeReceiver,
      filter,
      ContextCompat.RECEIVER_EXPORTED,
    )
    runCatching {
      context.contentResolver.registerContentObserver(
        Settings.System.CONTENT_URI,
        true,
        settingsObserver,
      )
    }
    registered = true
    startScreenOnWatcherIfNeeded()
  }

  fun stop() {
    if (!registered) return
    stopScreenOnWatcher()
    runCatching { context.unregisterReceiver(volumeReceiver) }
    runCatching { context.contentResolver.unregisterContentObserver(settingsObserver) }
    registered = false
  }

  fun setStreamVolume(streamType: Int, targetLevel: Int) {
    val am = audioManager ?: return
    val max = am.getStreamMaxVolume(streamType)
    val clamped = targetLevel.coerceIn(0, max)
    runCatching {
      am.setStreamVolume(streamType, clamped, 0)
    }
    publishStreamVolume(streamType)
  }

  fun toggleMute(streamType: Int) {
    val am = audioManager ?: return
    val current = am.getStreamVolume(streamType)
    val isMuted = am.isStreamMute(streamType) || current == 0
    val direction = if (isMuted) AudioManager.ADJUST_UNMUTE else AudioManager.ADJUST_MUTE
    runCatching {
      am.adjustStreamVolume(streamType, direction, 0)
    }
    publishStreamVolume(streamType)
  }

  fun cycleRingerMode(): String {
    val am = audioManager ?: return "Ring"
    val current = am.ringerMode
    val canSetSilent = notificationManager?.isNotificationPolicyAccessGranted == true
    val next = when (current) {
      AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
      AudioManager.RINGER_MODE_VIBRATE ->
        if (canSetSilent) AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_NORMAL
      else -> AudioManager.RINGER_MODE_NORMAL
    }
    runCatching {
      am.ringerMode = next
    }
    lastRingerMode = am.ringerMode
    publishStreamVolume(AudioManager.STREAM_RING)
    return currentRingerModeLabel()
  }

  fun currentRingerModeLabel(): String {
    return when (audioManager?.ringerMode) {
      AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
      AudioManager.RINGER_MODE_SILENT -> "Silent"
      else -> "Sound"
    }
  }

  fun triggerVolumePreview() {
    publishStreamVolume(AudioManager.STREAM_MUSIC)
  }

  private fun startScreenOnWatcherIfNeeded() {
    if (!registered) return
    if (powerManager?.isInteractive == false) return
    if (watcherJob?.isActive == true) return
    watcherJob = scope.launch {
      while (isActive) {
        delay(220L)
        if (powerManager?.isInteractive == false) {
          break
        }
        checkPolledVolumeChanges()
      }
    }
  }

  private fun stopScreenOnWatcher() {
    watcherJob?.cancel()
    watcherJob = null
  }

  private fun snapshotCurrentVolumes() {
    val am = audioManager ?: return
    lastMusicVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
    lastRingVol = am.getStreamVolume(AudioManager.STREAM_RING)
    lastAlarmVol = am.getStreamVolume(AudioManager.STREAM_ALARM)
    lastCallVol = am.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
    lastMusicMuted = am.isStreamMute(AudioManager.STREAM_MUSIC)
    lastRingMuted = am.isStreamMute(AudioManager.STREAM_RING)
    lastAlarmMuted = am.isStreamMute(AudioManager.STREAM_ALARM)
    lastCallMuted = am.isStreamMute(AudioManager.STREAM_VOICE_CALL)
    lastRingerMode = am.ringerMode
  }

  private fun checkPolledVolumeChanges() {
    val am = audioManager ?: return
    val music = am.getStreamVolume(AudioManager.STREAM_MUSIC)
    val musicMuted = am.isStreamMute(AudioManager.STREAM_MUSIC)
    if (music != lastMusicVol || musicMuted != lastMusicMuted) {
      lastMusicVol = music
      lastMusicMuted = musicMuted
      publishStreamVolume(AudioManager.STREAM_MUSIC)
      return
    }
    val call = am.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
    val callMuted = am.isStreamMute(AudioManager.STREAM_VOICE_CALL)
    if (call != lastCallVol || callMuted != lastCallMuted) {
      lastCallVol = call
      lastCallMuted = callMuted
      publishStreamVolume(AudioManager.STREAM_VOICE_CALL)
      return
    }
    val ring = am.getStreamVolume(AudioManager.STREAM_RING)
    val ringMuted = am.isStreamMute(AudioManager.STREAM_RING)
    if (ring != lastRingVol || ringMuted != lastRingMuted) {
      lastRingVol = ring
      lastRingMuted = ringMuted
      publishStreamVolume(AudioManager.STREAM_RING)
      return
    }
    val alarm = am.getStreamVolume(AudioManager.STREAM_ALARM)
    val alarmMuted = am.isStreamMute(AudioManager.STREAM_ALARM)
    if (alarm != lastAlarmVol || alarmMuted != lastAlarmMuted) {
      lastAlarmVol = alarm
      lastAlarmMuted = alarmMuted
      publishStreamVolume(AudioManager.STREAM_ALARM)
      return
    }
    val ringer = am.ringerMode
    if (ringer != lastRingerMode) {
      lastRingerMode = ringer
      publishStreamVolume(AudioManager.STREAM_RING)
    }
  }

  private fun publishStreamVolume(streamType: Int) {
    val am = audioManager ?: return
    val normalizedStream = when (streamType) {
      AudioManager.STREAM_MUSIC,
      AudioManager.STREAM_RING,
      AudioManager.STREAM_ALARM,
      AudioManager.STREAM_VOICE_CALL,
      AudioManager.STREAM_NOTIFICATION,
      -> streamType
      else -> AudioManager.STREAM_MUSIC
    }
    val current = am.getStreamVolume(normalizedStream)
    val max = am.getStreamMaxVolume(normalizedStream).coerceAtLeast(1)
    val streamMuted = am.isStreamMute(normalizedStream)
    val muted = streamMuted || current == 0

    when (normalizedStream) {
      AudioManager.STREAM_MUSIC -> {
        lastMusicVol = current
        lastMusicMuted = streamMuted
      }
      AudioManager.STREAM_RING -> {
        lastRingVol = current
        lastRingMuted = streamMuted
      }
      AudioManager.STREAM_ALARM -> {
        lastAlarmVol = current
        lastAlarmMuted = streamMuted
      }
      AudioManager.STREAM_VOICE_CALL -> {
        lastCallVol = current
        lastCallMuted = streamMuted
      }
    }
    lastRingerMode = am.ringerMode

    val label = when (normalizedStream) {
      AudioManager.STREAM_MUSIC -> "Media Volume"
      AudioManager.STREAM_RING -> "Ring (${currentRingerModeLabel()})"
      AudioManager.STREAM_ALARM -> "Alarm Volume"
      AudioManager.STREAM_VOICE_CALL -> "Call Volume"
      else -> "System Volume"
    }

    coordinator.showVolume(
      IslandActivity.VolumeActivity(
        streamType = normalizedStream,
        streamLabel = label,
        currentLevel = current,
        maxLevel = max,
        isMuted = muted,
      ),
    )
  }

  companion object {
    private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
    private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
  }
}
