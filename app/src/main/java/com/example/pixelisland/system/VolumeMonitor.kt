package com.example.pixelisland.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.pixelisland.model.IslandActivity

class VolumeMonitor(
  private val context: Context,
  private val coordinator: IslandStateCoordinator,
) {

  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
  private var registered = false
  private var lastMusicVol = -1
  private var lastRingVol = -1
  private var lastAlarmVol = -1

  private val volumeReceiver = object : BroadcastReceiver() {
    override fun onReceive(ctx: Context?, intent: Intent?) {
      if (intent?.action == ACTION_VOLUME_CHANGED) {
        val streamType = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, AudioManager.STREAM_MUSIC)
        publishStreamVolume(streamType)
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
    val filter = IntentFilter(ACTION_VOLUME_CHANGED)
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
  }

  fun stop() {
    if (!registered) return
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

  fun triggerVolumePreview() {
    publishStreamVolume(AudioManager.STREAM_MUSIC)
  }

  private fun snapshotCurrentVolumes() {
    val am = audioManager ?: return
    lastMusicVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
    lastRingVol = am.getStreamVolume(AudioManager.STREAM_RING)
    lastAlarmVol = am.getStreamVolume(AudioManager.STREAM_ALARM)
  }

  private fun checkPolledVolumeChanges() {
    val am = audioManager ?: return
    val music = am.getStreamVolume(AudioManager.STREAM_MUSIC)
    if (music != lastMusicVol) {
      lastMusicVol = music
      publishStreamVolume(AudioManager.STREAM_MUSIC)
      return
    }
    val ring = am.getStreamVolume(AudioManager.STREAM_RING)
    if (ring != lastRingVol) {
      lastRingVol = ring
      publishStreamVolume(AudioManager.STREAM_RING)
      return
    }
    val alarm = am.getStreamVolume(AudioManager.STREAM_ALARM)
    if (alarm != lastAlarmVol) {
      lastAlarmVol = alarm
      publishStreamVolume(AudioManager.STREAM_ALARM)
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
    val muted = am.isStreamMute(normalizedStream) || current == 0

    when (normalizedStream) {
      AudioManager.STREAM_MUSIC -> lastMusicVol = current
      AudioManager.STREAM_RING -> lastRingVol = current
      AudioManager.STREAM_ALARM -> lastAlarmVol = current
    }

    val label = when (normalizedStream) {
      AudioManager.STREAM_MUSIC -> "Media Volume"
      AudioManager.STREAM_RING -> "Ringtone"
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
