package com.example.pixelisland.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.example.pixelisland.model.IslandActivity
import kotlin.math.abs

class BatteryMonitor(
  private val context: Context,
  private val coordinator: IslandStateCoordinator,
) {

  private var registered = false
  private var lastWasCharging: Boolean? = null
  private var fullChargeAlertShownForCycle = false
  private var fullChargeAlertEnabled = true

  private val receiver = object : BroadcastReceiver() {
    override fun onReceive(ctx: Context?, intent: Intent?) {
      if (intent == null) return
      when (intent.action) {
        Intent.ACTION_POWER_CONNECTED -> handleBatteryIntent(intent, forceShow = true)
        Intent.ACTION_POWER_DISCONNECTED -> {
          lastWasCharging = false
          fullChargeAlertShownForCycle = false
        }
        Intent.ACTION_BATTERY_CHANGED -> handleBatteryIntent(intent, forceShow = false)
      }
    }
  }

  fun setFullChargeAlertEnabled(enabled: Boolean) {
    fullChargeAlertEnabled = enabled
  }

  fun start() {
    if (registered) return
    val filter = IntentFilter().apply {
      addAction(Intent.ACTION_BATTERY_CHANGED)
      addAction(Intent.ACTION_POWER_CONNECTED)
      addAction(Intent.ACTION_POWER_DISCONNECTED)
    }
    val sticky = ContextCompat.registerReceiver(
      context,
      receiver,
      filter,
      ContextCompat.RECEIVER_EXPORTED,
    )
    registered = true
    if (sticky != null) {
      handleBatteryIntent(sticky, forceShow = false, initializeOnly = true)
    }
  }

  fun stop() {
    if (!registered) return
    runCatching { context.unregisterReceiver(receiver) }
    registered = false
  }

  fun triggerManualChargingPreview() {
    val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
    val sticky = ContextCompat.registerReceiver(
      context,
      null,
      filter,
      ContextCompat.RECEIVER_EXPORTED,
    )
    if (sticky != null) {
      handleBatteryIntent(sticky, forceShow = true)
    } else {
      coordinator.showCharging(
        IslandActivity.ChargingActivity(
          percentage = 84,
          isCharging = true,
          isFull = false,
          sourceLabel = "USB-C Fast Charge",
          wattsEstimate = 27.0f,
        ),
      )
    }
  }

  private fun handleBatteryIntent(
    intent: Intent,
    forceShow: Boolean,
    initializeOnly: Boolean = false,
  ) {
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
    val percentage = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0

    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
      status == BatteryManager.BATTERY_STATUS_FULL ||
      plugged != 0
    val isFull = status == BatteryManager.BATTERY_STATUS_FULL || (isCharging && percentage >= 100)

    val sourceLabel = when (plugged) {
      BatteryManager.BATTERY_PLUGGED_AC -> "Fast Charge"
      BatteryManager.BATTERY_PLUGGED_USB -> "USB Charge"
      BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Pixel Stand / Qi"
      BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock Charge"
      else -> if (isCharging) "Charging" else "Battery"
    }

    val watts = estimateChargingWatts(intent, isCharging)

    if (initializeOnly) {
      lastWasCharging = isCharging
      if (isFull) fullChargeAlertShownForCycle = true
      return
    }

    val justPluggedIn = isCharging && (lastWasCharging == false || lastWasCharging == null)
    val shouldNotifyFull = isFull && fullChargeAlertEnabled && !fullChargeAlertShownForCycle

    if (!isCharging) {
      fullChargeAlertShownForCycle = false
    } else if (isFull) {
      fullChargeAlertShownForCycle = true
    }

    lastWasCharging = isCharging

    if (forceShow || justPluggedIn || shouldNotifyFull) {
      coordinator.showCharging(
        IslandActivity.ChargingActivity(
          percentage = percentage,
          isCharging = isCharging,
          isFull = isFull,
          sourceLabel = sourceLabel,
          wattsEstimate = watts,
        ),
      )
    }
  }

  private fun estimateChargingWatts(intent: Intent, isCharging: Boolean): Float? {
    if (!isCharging) return null
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return null
    val microAmps = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
    val milliVolts = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
    if (microAmps == Int.MIN_VALUE || microAmps == 0 || milliVolts <= 0) return null
    val amps = abs(microAmps) / 1_000_000f
    val volts = milliVolts / 1000f
    val watts = amps * volts
    return if (watts in 0.5f..120f) watts else null
  }
}
