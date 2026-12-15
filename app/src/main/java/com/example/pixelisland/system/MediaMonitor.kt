package com.example.pixelisland.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.example.pixelisland.model.IslandActivity
import com.example.pixelisland.service.IslandNotificationListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MediaMonitor(
  private val context: Context,
  private val coordinator: IslandStateCoordinator,
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {

  private val mediaSessionManager =
    context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
  private val listenerComponent =
    ComponentName(context, IslandNotificationListenerService::class.java)

  private var activeController: MediaController? = null
  private var listening = false
  private var progressTickerJob: Job? = null

  private val sessionsChangedListener =
    MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
      bindBestController(controllers.orEmpty())
    }

  private val controllerCallback = object : MediaController.Callback() {
    override fun onPlaybackStateChanged(state: PlaybackState?) {
      publishFromActiveController()
    }

    override fun onMetadataChanged(metadata: MediaMetadata?) {
      publishFromActiveController()
    }

    override fun onSessionDestroyed() {
      activeController = null
      progressTickerJob?.cancel()
      coordinator.setMedia(null)
    }
  }

  fun start() {
    if (listening) {
      refreshSessions()
      return
    }
    if (!PermissionHelper.getPermissionStatus(context).notificationListenerEnabled) {
      return
    }
    runCatching {
      mediaSessionManager?.addOnActiveSessionsChangedListener(
        sessionsChangedListener,
        listenerComponent,
        Handler(Looper.getMainLooper()),
      )
      listening = true
      refreshSessions()
    }.onFailure {
      listening = false
    }
  }

  fun stop() {
    if (listening) {
      runCatching {
        mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
      }
      listening = false
    }
    clear()
  }

  fun refreshSessions() {
    if (!PermissionHelper.getPermissionStatus(context).notificationListenerEnabled) {
      clear()
      return
    }
    if (!listening) {
      start()
      return
    }
    runCatching {
      val sessions = mediaSessionManager?.getActiveSessions(listenerComponent).orEmpty()
      bindBestController(sessions)
    }.onFailure {
      clear()
    }
  }

  fun clear() {
    activeController?.unregisterCallback(controllerCallback)
    activeController = null
    progressTickerJob?.cancel()
    coordinator.setMedia(null)
  }

  fun togglePlayPause() {
    val controller = activeController ?: return
    val state = controller.playbackState?.state
    if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
      controller.transportControls.pause()
    } else {
      controller.transportControls.play()
    }
    coordinator.refreshInteractionTimer()
  }

  fun skipNext() {
    activeController?.transportControls?.skipToNext()
    coordinator.refreshInteractionTimer()
  }

  fun skipPrevious() {
    activeController?.transportControls?.skipToPrevious()
    coordinator.refreshInteractionTimer()
  }

  fun seekTo(positionMs: Long) {
    activeController?.transportControls?.seekTo(positionMs.coerceAtLeast(0L))
    coordinator.refreshInteractionTimer()
  }

  fun openMediaApp() {
    val controller = activeController ?: return
    val launchedViaPending = runCatching {
      controller.sessionActivity?.send()
      controller.sessionActivity != null
    }.getOrDefault(false)

    if (!launchedViaPending) {
      val launchIntent = context.packageManager.getLaunchIntentForPackage(controller.packageName)
      if (launchIntent != null) {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(launchIntent) }
      }
    }
  }

  private fun bindBestController(controllers: List<MediaController>) {
    val preferred = controllers.firstOrNull {
      val st = it.playbackState?.state
      st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING
    } ?: controllers.firstOrNull {
      it.metadata != null
    }

    if (preferred?.sessionToken == activeController?.sessionToken && preferred != null) {
      publishFromActiveController()
      return
    }

    activeController?.unregisterCallback(controllerCallback)
    activeController = preferred
    if (preferred == null) {
      progressTickerJob?.cancel()
      coordinator.setMedia(null)
      return
    }

    preferred.registerCallback(controllerCallback, Handler(Looper.getMainLooper()))
    publishFromActiveController()
  }

  private fun publishFromActiveController() {
    val controller = activeController ?: run {
      coordinator.setMedia(null)
      return
    }
    val metadata = controller.metadata
    val playbackState = controller.playbackState
    val stateCode = playbackState?.state ?: PlaybackState.STATE_NONE

    if (stateCode == PlaybackState.STATE_STOPPED || stateCode == PlaybackState.STATE_NONE) {
      if (metadata == null) {
        progressTickerJob?.cancel()
        coordinator.setMedia(null)
        return
      }
    }

    val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
      ?.takeIf { it.isNotBlank() }
      ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
      ?.takeIf { it.isNotBlank() }
      ?: "Now Playing"
    val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
      ?.takeIf { it.isNotBlank() }
      ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
      ?: getAppLabel(controller.packageName)
    val album = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
    val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
    val isPlaying = stateCode == PlaybackState.STATE_PLAYING || stateCode == PlaybackState.STATE_BUFFERING
    val speed = playbackState?.playbackSpeed?.takeIf { it > 0f } ?: 1f

    val rawArt = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
      ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
    val scaledArt = rawArt?.let { scaleBitmapSafely(it, 160) }

    val basePos = playbackState?.position?.coerceAtLeast(0L) ?: 0L
    val updateTime = playbackState?.lastPositionUpdateTime ?: 0L
    val interpolatedPos = if (isPlaying && updateTime > 0L) {
      val elapsed = (SystemClock.elapsedRealtime() - updateTime).coerceAtLeast(0L)
      (basePos + (elapsed * speed).toLong()).let { pos ->
        if (duration > 0L) pos.coerceAtMost(duration) else pos
      }
    } else {
      basePos
    }

    coordinator.setMedia(
      IslandActivity.MediaActivity(
        packageName = controller.packageName,
        appName = getAppLabel(controller.packageName),
        title = title,
        artist = artist,
        album = album,
        artwork = scaledArt,
        isPlaying = isPlaying,
        positionMs = interpolatedPos,
        durationMs = duration,
        playbackSpeed = speed,
        sessionActivity = controller.sessionActivity,
      ),
    )

    updateProgressTicker(isPlaying)
  }

  private fun updateProgressTicker(isPlaying: Boolean) {
    progressTickerJob?.cancel()
    if (!isPlaying) return
    progressTickerJob = scope.launch {
      while (isActive) {
        delay(1000L)
        val controller = activeController ?: break
        val pb = controller.playbackState ?: break
        if (pb.state == PlaybackState.STATE_PLAYING) {
          publishFromActiveController()
        } else {
          break
        }
      }
    }
  }

  private fun getAppLabel(packageName: String): String {
    return runCatching {
      val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
      context.packageManager.getApplicationLabel(appInfo).toString()
    }.getOrDefault(packageName)
  }

  private fun scaleBitmapSafely(bitmap: Bitmap, maxDim: Int): Bitmap {
    if (bitmap.width <= maxDim && bitmap.height <= maxDim) return bitmap
    val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
    val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
    val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
  }
}
