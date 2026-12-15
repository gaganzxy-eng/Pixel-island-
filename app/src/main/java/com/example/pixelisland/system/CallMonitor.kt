package com.example.pixelisland.system

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.pixelisland.model.IslandActivity

class CallMonitor(
  private val context: Context,
  private val coordinator: IslandStateCoordinator,
) {

  private val telephonyManager =
    context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
  private val telecomManager =
    context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager

  private var registeredCallback: Any? = null
  @Suppress("DEPRECATION")
  private var legacyListener: PhoneStateListener? = null
  private var activeNotificationKey: String? = null
  private var lastCallStartedElapsedMs: Long = 0L

  fun start() {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE)
      != PackageManager.PERMISSION_GRANTED
    ) {
      return
    }
    if (registeredCallback != null || legacyListener != null) return

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
        override fun onCallStateChanged(state: Int) {
          handleTelephonyCallState(state)
        }
      }
      runCatching {
        telephonyManager?.registerTelephonyCallback(context.mainExecutor, callback)
        registeredCallback = callback
      }
    } else {
      @Suppress("DEPRECATION")
      val listener = object : PhoneStateListener() {
        @Deprecated("Deprecated in Java")
        override fun onCallStateChanged(state: Int, phoneNumber: String?) {
          handleTelephonyCallState(state)
        }
      }
      @Suppress("DEPRECATION")
      runCatching {
        telephonyManager?.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
        legacyListener = listener
      }
    }
  }

  fun stop() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val cb = registeredCallback as? TelephonyCallback
      if (cb != null) {
        runCatching { telephonyManager?.unregisterTelephonyCallback(cb) }
      }
      registeredCallback = null
    } else {
      @Suppress("DEPRECATION")
      val listener = legacyListener
      if (listener != null) {
        @Suppress("DEPRECATION")
        runCatching { telephonyManager?.listen(listener, PhoneStateListener.LISTEN_NONE) }
      }
      legacyListener = null
    }
  }

  fun onCallNotificationPosted(
    key: String,
    packageName: String,
    callerTitle: String,
    statusText: String,
    isIncoming: Boolean,
    contentIntent: PendingIntent?,
  ) {
    activeNotificationKey = key
    if (lastCallStartedElapsedMs == 0L && !isIncoming) {
      lastCallStartedElapsedMs = SystemClock.elapsedRealtime()
    }
    coordinator.setCall(
      IslandActivity.CallActivity(
        callerLabel = callerTitle.ifBlank { "Active Call" },
        callStateLabel = statusText.ifBlank { if (isIncoming) "Incoming call" else "Ongoing call" },
        isIncoming = isIncoming,
        isOngoing = !isIncoming,
        startedAtElapsedMs = lastCallStartedElapsedMs,
        packageName = packageName,
        contentIntent = contentIntent,
      ),
    )
  }

  fun onCallNotificationRemoved(key: String) {
    if (activeNotificationKey == key) {
      activeNotificationKey = null
      lastCallStartedElapsedMs = 0L
      coordinator.setCall(null)
    }
  }

  @SuppressLint("MissingPermission")
  fun openInCallScreen() {
    val currentCall = coordinator.state.value.primaryActivity as? IslandActivity.CallActivity
    val launched = runCatching {
      currentCall?.contentIntent?.send()
      currentCall?.contentIntent != null
    }.getOrDefault(false)

    if (!launched && ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_PHONE_STATE,
      ) == PackageManager.PERMISSION_GRANTED
    ) {
      val shown = runCatching {
        telecomManager?.showInCallScreen(false)
        true
      }.getOrDefault(false)
      if (!shown && currentCall?.packageName != null) {
        context.packageManager.getLaunchIntentForPackage(currentCall.packageName)?.let {
          it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          runCatching { context.startActivity(it) }
        }
      }
    }
  }

  private fun handleTelephonyCallState(state: Int) {
    when (state) {
      TelephonyManager.CALL_STATE_RINGING -> {
        lastCallStartedElapsedMs = 0L
        val existing = coordinator.state.value.primaryActivity as? IslandActivity.CallActivity
        coordinator.setCall(
          IslandActivity.CallActivity(
            callerLabel = existing?.callerLabel ?: "Incoming Call",
            callStateLabel = "Ringing",
            isIncoming = true,
            isOngoing = false,
            startedAtElapsedMs = 0L,
            packageName = existing?.packageName,
            contentIntent = existing?.contentIntent,
          ),
        )
      }
      TelephonyManager.CALL_STATE_OFFHOOK -> {
        if (lastCallStartedElapsedMs == 0L) {
          lastCallStartedElapsedMs = SystemClock.elapsedRealtime()
        }
        val existing = coordinator.state.value.primaryActivity as? IslandActivity.CallActivity
        coordinator.setCall(
          IslandActivity.CallActivity(
            callerLabel = existing?.callerLabel ?: "Ongoing Call",
            callStateLabel = "In call",
            isIncoming = false,
            isOngoing = true,
            startedAtElapsedMs = lastCallStartedElapsedMs,
            packageName = existing?.packageName,
            contentIntent = existing?.contentIntent,
          ),
        )
      }
      TelephonyManager.CALL_STATE_IDLE -> {
        lastCallStartedElapsedMs = 0L
        if (activeNotificationKey == null) {
          coordinator.setCall(null)
        }
      }
    }
  }
}
