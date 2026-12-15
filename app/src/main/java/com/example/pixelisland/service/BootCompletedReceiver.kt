package com.example.pixelisland.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.pixelisland.data.SettingsRepository
import com.example.pixelisland.system.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent?) {
    if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val settings = SettingsRepository(context).settingsFlow.first()
        val perms = PermissionHelper.getPermissionStatus(context)
        if (settings.overlayEnabled && settings.autoStartOnBoot && perms.canDrawOverlays) {
          IslandOverlayService.start(context)
        }
      } finally {
        pendingResult.finish()
      }
    }
  }
}
