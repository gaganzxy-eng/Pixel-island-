package com.example.pixelisland.system

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat

class LockScreenMonitor(
  private val context: Context,
  private val coordinator: IslandStateCoordinator,
) {

  private val keyguardManager =
    context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
  private var registered = false

  private val receiver = object : BroadcastReceiver() {
    override fun onReceive(ctx: Context?, intent: Intent?) {
      updateLockState()
    }
  }

  fun start() {
    if (registered) return
    updateLockState()
    val filter = IntentFilter().apply {
      addAction(Intent.ACTION_USER_PRESENT)
      addAction(Intent.ACTION_SCREEN_OFF)
      addAction(Intent.ACTION_SCREEN_ON)
    }
    ContextCompat.registerReceiver(
      context,
      receiver,
      filter,
      ContextCompat.RECEIVER_EXPORTED,
    )
    registered = true
  }

  fun stop() {
    if (!registered) return
    runCatching { context.unregisterReceiver(receiver) }
    registered = false
  }

  private fun updateLockState() {
    coordinator.setDeviceLocked(keyguardManager?.isKeyguardLocked == true)
  }
}
