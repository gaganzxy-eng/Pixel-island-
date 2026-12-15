package com.example.pixelisland.system

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.pixelisland.model.PermissionStatus

object PermissionHelper {

  fun getPermissionStatus(context: Context): PermissionStatus {
    val canDrawOverlays = Settings.canDrawOverlays(context)
    val notifListenerEnabled = NotificationManagerCompat
      .getEnabledListenerPackages(context)
      .contains(context.packageName)

    val postNotificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }

    val readPhoneStateGranted = ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.READ_PHONE_STATE,
    ) == PackageManager.PERMISSION_GRANTED

    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val batteryOptimizationIgnored =
      powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true

    return PermissionStatus(
      canDrawOverlays = canDrawOverlays,
      notificationListenerEnabled = notifListenerEnabled,
      postNotificationsGranted = postNotificationsGranted,
      readPhoneStateGranted = readPhoneStateGranted,
      batteryOptimizationIgnored = batteryOptimizationIgnored,
    )
  }

  fun overlaySettingsIntent(context: Context): Intent {
    return Intent(
      Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
      Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }

  fun notificationListenerSettingsIntent(): Intent {
    return Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }

  fun batteryOptimizationSettingsIntent(context: Context): Intent {
    return Intent(
      Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
      Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }

  fun batteryOptimizationListIntent(): Intent {
    return Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }

  fun appDetailsSettingsIntent(context: Context): Intent {
    return Intent(
      Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }
}
