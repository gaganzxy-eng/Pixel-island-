package com.example.pixelisland.service

import android.app.Notification
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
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

    // Skip media style notifications here because MediaMonitor handles live MediaSession controls
    val template = extras.getString(Notification.EXTRA_TEMPLATE)
    if (template == "android.app.Notification\$MediaStyle") {
      app.mediaMonitor.refreshSessions()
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

    // Skip low-priority silent ongoing background service notifications
    val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
    if (isOngoing && notification.category != Notification.CATEGORY_TRANSPORT) return

    val appName = getAppLabel(sbn.packageName)
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
    val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
      ?: extras.getCharSequence(Notification.EXTRA_TEXT))
      ?.toString()?.trim().orEmpty()

    if (title.isBlank() && text.isBlank()) return

    val isSensitive = notification.visibility == Notification.VISIBILITY_PRIVATE ||
      notification.visibility == Notification.VISIBILITY_SECRET

    val iconBitmap = extractBoundedIcon(sbn)

    app.coordinator.showNotification(
      IslandActivity.NotificationActivity(
        id = "notif_${sbn.key}",
        key = sbn.key,
        packageName = sbn.packageName,
        appName = appName,
        title = title.ifBlank { appName },
        text = text,
        appIcon = iconBitmap,
        isSensitive = isSensitive,
        contentIntent = notification.contentIntent,
        canDismiss = sbn.isClearable,
      ),
    )
  }

  override fun onNotificationRemoved(sbn: StatusBarNotification?) {
    if (sbn == null) return
    app.coordinator.dismissNotificationByKey(sbn.key)
    app.callMonitor.onCallNotificationRemoved(sbn.key)
  }

  private fun getAppLabel(pkg: String): String {
    return runCatching {
      val info = packageManager.getApplicationInfo(pkg, 0)
      packageManager.getApplicationLabel(info).toString()
    }.getOrDefault(pkg)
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

    fun openNotification(activity: IslandActivity.NotificationActivity, appContext: android.content.Context): Boolean {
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
