package com.example.pixelisland.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.example.pixelisland.model.IslandActivity
import kotlin.math.abs

class BatteryMonitor(
  private val context: Context,
  private val coordinator: IslandStateCoordinator,
) {

  private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
  private var registered = false
  private var lastWasCharging: Boolean? = null
  private var lastPercentage: Int = -1
  private var lastLowBatteryWarned = false
  private var fullChargeAlertShownForCycle = false
  private var fullChargeAlertEnabled = true

  private val receiver = object : BroadcastReceiver() {
    override fun onReceive(ctx: Context?, intent: Intent?) {
      if (intent == null) return
      when (intent.action) {
        Intent.ACTION_POWER_CONNECTED -> handleBatteryIntent(intent, forceShow = true)
        Intent.ACTION_POWER_DISCONNECTED -> {
          val pct = readStickyPercentage() ?: lastPercentage.coerceAtLeast(0)
          val batterySaver = powerManager?.isPowerSaveMode == true
          lastWasCharging = false
          fullChargeAlertShownForCycle = false
          coordinator.showCharging(
            IslandActivity.ChargingActivity(
              percentage = pct,
              isCharging = false,
              isFull = false,
              sourceLabel = "Charger Unplugged",
              isDisconnected = true,
              isBatterySaver = batterySaver,
            ),
          )
        }
        Intent.ACTION_BATTERY_LOW -> {
          lastLowBatteryWarned = true
          handleBatteryIntent(intent, forceShow = true, forceLowWarning = true)
        }
        PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
          val sticky = ContextCompat.registerReceiver(
            context,
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_EXPORTED,
          )
          if (sticky != null) {
            handleBatteryIntent(sticky, forceShow = true)
          }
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
      addAction(Intent.ACTION_BATTERY_LOW)
      addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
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
    }
  }

  private fun readStickyPercentage(): Int? {
    val sticky = ContextCompat.registerReceiver(
      context,
      null,
      IntentFilter(Intent.ACTION_BATTERY_CHANGED),
      ContextCompat.RECEIVER_EXPORTED,
    ) ?: return null
    val level = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
    return if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else null
  }

  private fun handleBatteryIntent(
    intent: Intent,
    forceShow: Boolean,
    initializeOnly: Boolean = false,
    forceLowWarning: Boolean = false,
  ) {
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
    val percentage = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else lastPercentage.coerceAtLeast(0)
    lastPercentage = percentage

    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
      status == BatteryManager.BATTERY_STATUS_FULL ||
      plugged != 0
    val isFull = status == BatteryManager.BATTERY_STATUS_FULL || (isCharging && percentage >= 100)
    val isWireless = plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS
    val isBatterySaver = powerManager?.isPowerSaveMode == true
    val isLowBattery = forceLowWarning || (!isCharging && percentage in 1..15)

    val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
    val temperatureC = if (tempTenths != Int.MIN_VALUE && tempTenths > -200 && tempTenths < 1200) {
      tempTenths / 10f
    } else {
      null
    }

    val sourceLabel = when {
      isLowBattery -> "Low Battery"
      plugged == BatteryManager.BATTERY_PLUGGED_AC -> "Fast Charge"
      plugged == BatteryManager.BATTERY_PLUGGED_USB -> "USB Charge"
      isWireless -> "Wireless / Qi"
      plugged == BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock Charge"
      isBatterySaver -> "Battery Saver"
      isCharging -> "Charging"
      else -> "Battery Status"
    }

    val watts = estimateChargingWatts(intent, isCharging)

    if (initializeOnly) {
      lastWasCharging = isCharging
      if (isFull) fullChargeAlertShownForCycle = true
      if (isLowBattery) lastLowBatteryWarned = true
      return
    }

    val justPluggedIn = isCharging && (lastWasCharging == false || lastWasCharging == null)
    val shouldNotifyFull = isFull && fullChargeAlertEnabled && !fullChargeAlertShownForCycle
    val shouldWarnLow = isLowBattery && !lastLowBatteryWarned

    if (!isCharging) {
      fullChargeAlertShownForCycle = false
    } else if (isFull) {
      fullChargeAlertShownForCycle = true
    }
    if (!isLowBattery) {
      lastLowBatteryWarned = false
    } else if (shouldWarnLow) {
      lastLowBatteryWarned = true
    }

    lastWasCharging = isCharging

    val existingChargingVisible = coordinator.state.value.activeActivities
      .any { it is IslandActivity.ChargingActivity }

    if (forceShow || justPluggedIn || shouldNotifyFull || shouldWarnLow || (isCharging && existingChargingVisible)) {
      coordinator.showCharging(
        IslandActivity.ChargingActivity(
          percentage = percentage,
          isCharging = isCharging,
          isFull = isFull,
          sourceLabel = sourceLabel,
          wattsEstimate = watts,
          isDisconnected = false,
          isLowBattery = isLowBattery,
          isBatterySaver = isBatterySaver,
          isWireless = isWireless,
          temperatureC = temperatureC,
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
