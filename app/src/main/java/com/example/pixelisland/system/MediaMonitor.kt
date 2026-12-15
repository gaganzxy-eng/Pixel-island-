package com.example.pixelisland.system

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.LruCache
import android.view.KeyEvent
import androidx.core.graphics.drawable.toBitmap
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

  private data class MediaNotificationFallback(
    val packageName: String,
    val title: String,
    val artist: String,
    val artwork: Bitmap?,
    val contentIntent: PendingIntent?,
    val token: MediaSession.Token?,
    val updatedAtMs: Long,
  )

  private val mediaSessionManager =
    context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
  private val audioManager =
    context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
  private val listenerComponent =
    ComponentName(context, IslandNotificationListenerService::class.java)
  private val mainHandler = Handler(Looper.getMainLooper())

  private val artworkCache = LruCache<String, Bitmap>(12)
  private val notifFallbacks = mutableMapOf<String, MediaNotificationFallback>()

  private var activeController: MediaController? = null
  private var listening = false
  private var playbackCallbackRegistered = false
  private var progressTickerJob: Job? = null

  private val sessionsChangedListener =
    MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
      bindBestController(controllers.orEmpty())
    }

  private val audioPlaybackCallback: AudioManager.AudioPlaybackCallback? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
          mainHandler.post {
            refreshSessions()
          }
        }
      }
    } else {
      null
    }

  private val controllerCallback = object : MediaController.Callback() {
    override fun onPlaybackStateChanged(state: PlaybackState?) {
      val code = state?.state ?: PlaybackState.STATE_NONE
      if (isTerminatedState(code)) {
        activeController?.unregisterCallback(this)
        activeController = null
        refreshSessions()
      } else {
        publishFromActiveController()
      }
    }

    override fun onMetadataChanged(metadata: MediaMetadata?) {
      publishFromActiveController()
    }

    override fun onSessionDestroyed() {
      activeController = null
      progressTickerJob?.cancel()
      refreshSessions()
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
        mainHandler,
      )
      val cb = audioPlaybackCallback
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && cb != null && !playbackCallbackRegistered) {
        audioManager?.registerAudioPlaybackCallback(cb, mainHandler)
        playbackCallbackRegistered = true
      }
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
    val cb = audioPlaybackCallback
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && playbackCallbackRegistered && cb != null) {
      runCatching {
        audioManager?.unregisterAudioPlaybackCallback(cb)
      }
      playbackCallbackRegistered = false
    }
    clear()
  }

  fun refreshSessions() {
    if (!PermissionHelper.getPermissionStatus(context).notificationListenerEnabled) {
      clear()
      return
    }
    if (!listening) {
      runCatching {
        mediaSessionManager?.addOnActiveSessionsChangedListener(
          sessionsChangedListener,
          listenerComponent,
          mainHandler,
        )
        val cb = audioPlaybackCallback
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && cb != null && !playbackCallbackRegistered) {
          audioManager?.registerAudioPlaybackCallback(cb, mainHandler)
          playbackCallbackRegistered = true
        }
        listening = true
      }
    }
    runCatching {
      val sessions = mediaSessionManager?.getActiveSessions(listenerComponent).orEmpty()
      bindBestController(sessions)
    }.onFailure {
      if (activeController != null) {
        publishFromActiveController()
      } else {
        clear()
      }
    }
  }

  /**
   * Called directly from IslandNotificationListenerService when a MediaStyle notification
   * (Spotify, YouTube, YouTube Music, Chrome, etc.) is posted or scanned on listener connect.
   */
  fun onMediaNotificationPosted(
    token: MediaSession.Token?,
    packageName: String,
    title: String,
    artist: String,
    artwork: Bitmap?,
    contentIntent: PendingIntent?,
  ) {
    val previousToken = notifFallbacks[packageName]?.token
    val resolvedToken = token ?: previousToken
    val scaledArt = artwork?.let { scaleBitmapSafely(it, 160) }
    notifFallbacks[packageName] = MediaNotificationFallback(
      packageName = packageName,
      title = title,
      artist = artist,
      artwork = scaledArt,
      contentIntent = contentIntent,
      token = resolvedToken,
      updatedAtMs = System.currentTimeMillis(),
    )

    val existing = runCatching {
      mediaSessionManager?.getActiveSessions(listenerComponent).orEmpty()
    }.getOrDefault(emptyList())

    val candidateTokens = buildList {
      if (resolvedToken != null) add(resolvedToken)
      notifFallbacks.values.mapNotNullTo(this) { it.token }
    }.distinct()

    val extraControllers = candidateTokens.mapNotNull { candidate ->
      if (existing.any { it.sessionToken == candidate }) null
      else runCatching { MediaController(context, candidate) }.getOrNull()
    }
    val merged = extraControllers + existing
    if (merged.isNotEmpty()) {
      bindBestController(merged)
      return
    }

    refreshSessions()
  }

  fun onMediaNotificationRemoved(packageName: String) {
    notifFallbacks.remove(packageName)
    if (activeController?.packageName == packageName) {
      refreshSessions()
    }
  }

  fun clear() {
    activeController?.unregisterCallback(controllerCallback)
    activeController = null
    progressTickerJob?.cancel()
    notifFallbacks.clear()
    artworkCache.evictAll()
    coordinator.setMedia(null)
  }

  fun togglePlayPause() {
    val controller = activeController ?: return
    val pb = controller.playbackState
    val playing = isActivelyPlayingState(pb?.state)
    val controls = controller.transportControls
    if (playing) {
      controls.pause()
    } else {
      controls.play()
    }
    val actions = pb?.actions ?: 0L
    val supportsTransport = if (playing) {
      (actions and PlaybackState.ACTION_PAUSE) != 0L || (actions and PlaybackState.ACTION_PLAY_PAUSE) != 0L
    } else {
      (actions and PlaybackState.ACTION_PLAY) != 0L || (actions and PlaybackState.ACTION_PLAY_PAUSE) != 0L
    }
    if (!supportsTransport || pb == null) {
      dispatchMediaKey(controller, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    }
    coordinator.refreshInteractionTimer()
    scope.launch {
      delay(260L)
      publishFromActiveController()
    }
  }

  fun skipNext() {
    val controller = activeController ?: return
    val actions = controller.playbackState?.actions ?: 0L
    controller.transportControls.skipToNext()
    if ((actions and PlaybackState.ACTION_SKIP_TO_NEXT) == 0L) {
      dispatchMediaKey(controller, KeyEvent.KEYCODE_MEDIA_NEXT)
    }
    coordinator.refreshInteractionTimer()
    scope.launch {
      delay(300L)
      publishFromActiveController()
    }
  }

  fun skipPrevious() {
    val controller = activeController ?: return
    val actions = controller.playbackState?.actions ?: 0L
    controller.transportControls.skipToPrevious()
    if ((actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) == 0L) {
      dispatchMediaKey(controller, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }
    coordinator.refreshInteractionTimer()
    scope.launch {
      delay(300L)
      publishFromActiveController()
    }
  }

  fun seekTo(positionMs: Long) {
    activeController?.transportControls?.seekTo(positionMs.coerceAtLeast(0L))
    coordinator.refreshInteractionTimer()
  }

  fun openMediaApp() {
    val controller = activeController ?: return
    val fallbackIntent = notifFallbacks[controller.packageName]?.contentIntent
    val pending = controller.sessionActivity ?: fallbackIntent
    val launchedViaPending = runCatching {
      if (pending != null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
          val opts = android.app.ActivityOptions.makeBasic()
          opts.pendingIntentBackgroundActivityStartMode =
            android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
          pending.send(context, 0, null, null, null, null, opts.toBundle())
        } else {
          pending.send()
        }
        true
      } else {
        false
      }
    }.getOrDefault(false)

    if (!launchedViaPending) {
      val launchIntent = context.packageManager.getLaunchIntentForPackage(controller.packageName)
      if (launchIntent != null) {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(launchIntent) }
      }
    }
  }

  private fun dispatchMediaKey(controller: MediaController, keyCode: Int) {
    runCatching {
      controller.dispatchMediaButtonEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
      controller.dispatchMediaButtonEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
  }

  private fun bindBestController(controllers: List<MediaController>) {
    val preferred = controllers.firstOrNull {
      isActivelyPlayingState(it.playbackState?.state)
    } ?: controllers.firstOrNull {
      val st = it.playbackState?.state
      val hasFallback = notifFallbacks.containsKey(it.packageName)
      st == PlaybackState.STATE_PAUSED && (it.metadata != null || hasFallback)
    } ?: controllers.firstOrNull {
      val st = it.playbackState?.state
      notifFallbacks.containsKey(it.packageName) &&
        st != PlaybackState.STATE_STOPPED &&
        st != PlaybackState.STATE_ERROR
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

    preferred.registerCallback(controllerCallback, mainHandler)
    publishFromActiveController()
  }

  private fun publishFromActiveController() {
    val controller = activeController ?: run {
      coordinator.setMedia(null)
      return
    }
    val metadata = controller.metadata
    val playbackState = controller.playbackState
    val fallback = notifFallbacks[controller.packageName]
    val stateCode = playbackState?.state ?: if (fallback != null) PlaybackState.STATE_PAUSED else PlaybackState.STATE_NONE

    if (isTerminatedState(stateCode) && fallback == null) {
      progressTickerJob?.cancel()
      coordinator.setMedia(null)
      return
    }

    val appLabel = resolveMediaAppLabel(controller.packageName)
    val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
      ?.takeIf { it.isNotBlank() }
      ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
      ?.takeIf { it.isNotBlank() }
      ?: fallback?.title?.takeIf { it.isNotBlank() }
      ?: appLabel
    val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
      ?.takeIf { it.isNotBlank() }
      ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
      ?.takeIf { it.isNotBlank() }
      ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
      ?.takeIf { it.isNotBlank() }
      ?: fallback?.artist?.takeIf { it.isNotBlank() }
      ?: appLabel
    val album = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
    val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
    val isPlaying = isActivelyPlayingState(stateCode)
    val stateLabel = when (stateCode) {
      PlaybackState.STATE_BUFFERING,
      PlaybackState.STATE_CONNECTING,
      -> "Buffering"
      PlaybackState.STATE_PLAYING,
      PlaybackState.STATE_FAST_FORWARDING,
      PlaybackState.STATE_REWINDING,
      -> "Playing"
      else -> "Paused"
    }
    val speed = playbackState?.playbackSpeed?.takeIf { it > 0f } ?: 1f

    val cacheKey = "${controller.packageName}|$title|$artist"
    val artwork = extractAndCacheArtwork(cacheKey, metadata, fallback, controller.packageName)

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
        appName = appLabel,
        title = title,
        artist = artist,
        album = album,
        artwork = artwork,
        isPlaying = isPlaying,
        positionMs = interpolatedPos,
        durationMs = duration,
        playbackSpeed = speed,
        audioOutputLabel = resolveAudioOutputLabel(),
        playbackStateLabel = stateLabel,
        sessionActivity = controller.sessionActivity ?: fallback?.contentIntent,
      ),
    )

    updateProgressTicker(isPlaying)
  }

  private fun extractAndCacheArtwork(
    cacheKey: String,
    metadata: MediaMetadata?,
    fallback: MediaNotificationFallback?,
    packageName: String,
  ): Bitmap? {
    val directBitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
      ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
      ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
    if (directBitmap != null) {
      return scaleBitmapSafely(directBitmap, 160).also { artworkCache.put(cacheKey, it) }
    }

    if (fallback?.artwork != null) {
      artworkCache.put(cacheKey, fallback.artwork)
      return fallback.artwork
    }

    artworkCache.get(cacheKey)?.let { cached ->
      if (!cached.isRecycled) return cached
    }

    val uriString = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
      ?: metadata?.getString(MediaMetadata.METADATA_KEY_ART_URI)
      ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)

    if (!uriString.isNullOrBlank()) {
      val parsed = runCatching { Uri.parse(uriString) }.getOrNull()
      val scheme = parsed?.scheme
      if (parsed != null && (scheme == "content" || scheme == "android.resource")) {
        val loaded = runCatching {
          context.contentResolver.openInputStream(parsed)?.use { stream ->
            BitmapFactory.decodeStream(stream)
          }
        }.getOrNull()
        if (loaded != null) {
          return scaleBitmapSafely(loaded, 160).also { artworkCache.put(cacheKey, it) }
        }
      }
    }

    return runCatching {
      context.packageManager.getApplicationIcon(packageName).toBitmap(width = 96, height = 96)
    }.getOrNull()?.also { artworkCache.put(cacheKey, it) }
  }

  private fun resolveMediaAppLabel(packageName: String): String {
    return when (packageName) {
      "com.spotify.music" -> "Spotify"
      "com.google.android.apps.youtube.music" -> "YouTube Music"
      "com.apple.android.music" -> "Apple Music"
      "com.amazon.mp3" -> "Amazon Music"
      "com.google.android.youtube" -> "YouTube"
      "com.android.chrome" -> "Chrome"
      else -> runCatching {
        val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(appInfo).toString()
      }.getOrDefault(packageName)
    }
  }

  private fun resolveAudioOutputLabel(): String {
    val am = audioManager ?: return "Phone"
    val outputs = runCatching {
      am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    }.getOrNull() ?: return "Phone"

    for (device in outputs) {
      when (device.type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_BLE_BROADCAST,
        -> return "Bluetooth"
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        -> return "Wired"
      }
    }
    return "Phone"
  }

  private fun isActivelyPlayingState(state: Int?): Boolean {
    return state == PlaybackState.STATE_PLAYING ||
      state == PlaybackState.STATE_BUFFERING ||
      state == PlaybackState.STATE_FAST_FORWARDING ||
      state == PlaybackState.STATE_REWINDING ||
      state == PlaybackState.STATE_CONNECTING
  }

  private fun isTerminatedState(state: Int): Boolean {
    return state == PlaybackState.STATE_STOPPED ||
      state == PlaybackState.STATE_NONE ||
      state == PlaybackState.STATE_ERROR
  }

  private fun updateProgressTicker(isPlaying: Boolean) {
    progressTickerJob?.cancel()
    if (!isPlaying) return
    progressTickerJob = scope.launch {
      while (isActive) {
        delay(1000L)
        val controller = activeController ?: break
        val pb = controller.playbackState ?: break
        if (isActivelyPlayingState(pb.state)) {
          publishFromActiveController()
        } else {
          break
        }
      }
    }
  }

  private fun scaleBitmapSafely(bitmap: Bitmap, maxDim: Int): Bitmap {
    if (bitmap.width <= maxDim && bitmap.height <= maxDim) return bitmap
    val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
    val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
    val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
  }
}
