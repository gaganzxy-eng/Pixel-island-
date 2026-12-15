package com.example.pixelisland.service

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.session.MediaSession
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap
import com.example.pixelisland.PixelIslandApp
import com.example.pixelisland.model.IslandActivity
import java.lang.ref.WeakReference

class IslandNotificationListenerService : NotificationListenerService() {

  private val app: PixelIslandApp
    get() = applicationContext as PixelIslandApp

  override fun onListenerConnected() {
    super.onListenerConnected()
    activeInstance = WeakReference(this)
    // Scan already-active MediaStyle / Call notifications immediately when service connects
    runCatching {
      activeNotifications.orEmpty().forEach { sbn ->
        val notif = sbn?.notification ?: return@forEach
        val extras = notif.extras ?: return@forEach
        if (isMediaNotification(notif, extras)) {
          forwardMediaNotification(sbn, notif, extras)
        }
      }
    }
    app.mediaMonitor.refreshSessions()
  }

  override fun onListenerDisconnected() {
    super.onListenerDisconnected()
    if (activeInstance?.get() === this) {
      activeInstance = null
    }
    app.coordinator.clearNotificationMemory()
    app.mediaMonitor.clear()
  }

  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    if (sbn == null) return
    if (sbn.packageName == packageName) return

    val notification = sbn.notification ?: return
    val extras = notification.extras

    // Ignore group summary containers
    if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

    // Forward media style notifications directly to MediaMonitor with session token & artwork fallback
    if (isMediaNotification(notification, extras)) {
      forwardMediaNotification(sbn, notification, extras)
      return
    }

    // Route call notifications into CallMonitor
    if (notification.category == Notification.CATEGORY_CALL) {
      val caller = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
      val status = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
      val isIncoming = (notification.flags and Notification.FLAG_INSISTENT) != 0 ||
        status.contains("incoming", ignoreCase = true)
      app.callMonitor.onCallNotificationPosted(
        key = sbn.key,
        packageName = sbn.packageName,
        callerTitle = caller,
        statusText = status,
        isIncoming = isIncoming,
        contentIntent = notification.contentIntent,
      )
      return
    }

    val settings = app.settingsState.value
    if (!settings.enableNotifications) return
    if (settings.blockedPackages.contains(sbn.packageName)) return

    val progressMaxRaw = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
    val progressRaw = extras.getInt(Notification.EXTRA_PROGRESS, 0)
    val isIndeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
    val hasDeterminateProgress = !isIndeterminate && progressMaxRaw > 0 && progressRaw in 0..progressMaxRaw

    // Skip low-priority silent ongoing background service notifications unless they carry active progress
    val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
    if (isOngoing && notification.category != Notification.CATEGORY_TRANSPORT && !hasDeterminateProgress) {
      return
    }

    val appName = getAppLabel(sbn.packageName)
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
    val rawText = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
      ?: extras.getCharSequence(Notification.EXTRA_TEXT))
      ?.toString()?.trim().orEmpty()
    val (senderFromMessaging, messagingText) = extractMessagingSnippet(extras)
    val resolvedText = messagingText.ifBlank { rawText }
    val senderName = senderFromMessaging
      .ifBlank { extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim().orEmpty() }
      .ifBlank { extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty() }

    if (title.isBlank() && resolvedText.isBlank() && !hasDeterminateProgress) return

    val isSensitive = notification.visibility == Notification.VISIBILITY_PRIVATE ||
      notification.visibility == Notification.VISIBILITY_SECRET
    val isImportant = notification.category == Notification.CATEGORY_MESSAGE ||
      notification.category == Notification.CATEGORY_ALARM ||
      @Suppress("DEPRECATION")
      (notification.priority >= Notification.PRIORITY_HIGH)

    val iconBitmap = extractBoundedIcon(sbn)

    app.coordinator.showNotification(
      IslandActivity.NotificationActivity(
        id = "notif_${sbn.key}",
        key = sbn.key,
        packageName = sbn.packageName,
        appName = appName,
        title = title.ifBlank { appName },
        text = resolvedText,
        senderName = senderName,
        groupKey = sbn.groupKey.orEmpty(),
        isImportant = isImportant,
        appIcon = iconBitmap,
        isSensitive = isSensitive,
        progress = if (hasDeterminateProgress) progressRaw else null,
        progressMax = if (hasDeterminateProgress) progressMaxRaw else null,
        contentIntent = notification.contentIntent,
        canDismiss = sbn.isClearable,
      ),
    )
  }

  override fun onNotificationRemoved(sbn: StatusBarNotification?) {
    if (sbn == null) return
    val notif = sbn.notification
    val extras = notif?.extras
    if (notif != null && extras != null && isMediaNotification(notif, extras)) {
      app.mediaMonitor.onMediaNotificationRemoved(sbn.packageName)
    }
    app.coordinator.dismissNotificationByKey(sbn.key)
    app.callMonitor.onCallNotificationRemoved(sbn.key)
  }

  private fun isMediaNotification(notification: Notification, extras: Bundle): Boolean {
    val template = extras.getString(Notification.EXTRA_TEMPLATE)
    return template == "android.app.Notification\$MediaStyle" ||
      template == "android.app.Notification\$DecoratedMediaCustomViewStyle" ||
      extras.containsKey(Notification.EXTRA_MEDIA_SESSION)
  }

  private fun forwardMediaNotification(
    sbn: StatusBarNotification,
    notification: Notification,
    extras: Bundle,
  ) {
    val token = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
    } else {
      @Suppress("DEPRECATION")
      extras.getParcelable(Notification.EXTRA_MEDIA_SESSION) as? MediaSession.Token
    }
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
    val artist = (extras.getCharSequence(Notification.EXTRA_TEXT)
      ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
      ?.toString()?.trim().orEmpty()

    val largeIconBitmap = runCatching {
      notification.getLargeIcon()?.loadDrawable(this)?.toBitmap(width = 144, height = 144)
    }.getOrNull() ?: run {
      @Suppress("DEPRECATION")
      extras.getParcelable(Notification.EXTRA_LARGE_ICON) as? Bitmap
    }

    app.mediaMonitor.onMediaNotificationPosted(
      token = token,
      packageName = sbn.packageName,
      title = title,
      artist = artist,
      artwork = largeIconBitmap,
      contentIntent = notification.contentIntent,
    )
  }

  private fun extractMessagingSnippet(extras: Bundle): Pair<String, String> {
    @Suppress("DEPRECATION")
    val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES) ?: return "" to ""
    val lastBundle = messages.lastOrNull() as? Bundle ?: return "" to ""
    val text = lastBundle.getCharSequence("text")?.toString()?.trim().orEmpty()
    val sender = lastBundle.getCharSequence("sender")?.toString()?.trim().orEmpty()
    return sender to text
  }

  private fun getAppLabel(pkg: String): String {
    return when (pkg) {
      "com.whatsapp" -> "WhatsApp"
      "com.instagram.android" -> "Instagram"
      "org.telegram.messenger" -> "Telegram"
      "com.snapchat.android" -> "Snapchat"
      "com.discord" -> "Discord"
      "com.google.android.gm" -> "Gmail"
      "com.google.android.apps.messaging" -> "Messages"
      "com.facebook.katana", "com.facebook.orca" -> "Facebook"
      "com.google.android.youtube" -> "YouTube"
      else -> runCatching {
        val info = packageManager.getApplicationInfo(pkg, 0)
        packageManager.getApplicationLabel(info).toString()
      }.getOrDefault(pkg)
    }
  }

  private fun extractBoundedIcon(sbn: StatusBarNotification): Bitmap? {
    return runCatching {
      val appDrawable = runCatching { packageManager.getApplicationIcon(sbn.packageName) }.getOrNull()
      val drawable = appDrawable ?: sbn.notification.smallIcon?.loadDrawable(this)
      drawable?.toBitmap(width = 72, height = 72)
    }.getOrNull()
  }

  companion object {
    @Volatile
    private var activeInstance: WeakReference<IslandNotificationListenerService>? = null

    fun dismissNotification(key: String): Boolean {
      val service = activeInstance?.get() ?: return false
      return runCatching {
        service.cancelNotification(key)
        true
      }.getOrDefault(false)
    }

    fun openNotification(activity: IslandActivity.NotificationActivity, appContext: Context): Boolean {
      val pending = activity.contentIntent
      if (pending != null) {
        val sent = runCatching {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val opts = android.app.ActivityOptions.makeBasic()
            opts.pendingIntentBackgroundActivityStartMode =
              android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            pending.send(appContext, 0, null, null, null, null, opts.toBundle())
          } else {
            pending.send()
          }
          true
        }.getOrDefault(false)
        if (sent) return true
      }

      val launch = appContext.packageManager.getLaunchIntentForPackage(activity.packageName)
      if (launch != null) {
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
          appContext.startActivity(launch)
          true
        }.getOrDefault(false)
      }
      return false
    }
  }
}
