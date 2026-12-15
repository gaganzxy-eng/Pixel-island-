package com.example.pixelisland.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.pixelisland.model.PermissionStatus
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.PixelBlue
import com.example.ui.theme.VioletAura

private enum class PendingPermissionDialog {
  OVERLAY,
  NOTIFICATION_LISTENER,
  PHONE_STATE,
  BATTERY_OPTIMIZATION,
}

@Composable
fun PrivacyPermissionsScreen(
  permissionStatus: PermissionStatus,
  onOpenOverlaySettings: () -> Unit,
  onOpenNotificationListenerSettings: () -> Unit,
  onRequestPostNotifications: () -> Unit,
  onRequestPhoneState: () -> Unit,
  onOpenBatteryOptimization: () -> Unit,
  onResetSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var pendingDialog by remember { mutableStateOf<PendingPermissionDialog?>(null) }
  var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
  var showResetConfirmDialog by remember { mutableStateOf(false) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 680.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text("Permissions & Privacy", style = MaterialTheme.typography.headlineMedium)

      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(22.dp),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = null,
            tint = EmeraldPulse,
            modifier = Modifier.size(32.dp),
          )
          Column {
            Text("Zero-Collection Pledge", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "No internet permission, no Accessibility Service, no contacts/mic/location, and zero disk storage of notifications.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Text("Special & Runtime Permissions", style = MaterialTheme.typography.titleMedium)

      PermissionDashboardCard(
        icon = Icons.Rounded.Layers,
        title = "Display Over Other Apps",
        subtitle = "Required to render the Dynamic Island pill above apps around the camera cutout.",
        granted = permissionStatus.canDrawOverlays,
        accent = PixelBlue,
        actionLabel = if (permissionStatus.canDrawOverlays) "Manage" else "Explain & Grant",
        tag = "perm_card_overlay",
        onClick = { pendingDialog = PendingPermissionDialog.OVERLAY },
      )

      PermissionDashboardCard(
        icon = Icons.Rounded.NotificationsActive,
        title = "Notification & Media Listener",
        subtitle = "Allows reading active notifications and MediaSession controls in RAM only.",
        granted = permissionStatus.notificationListenerEnabled,
        accent = VioletAura,
        actionLabel = if (permissionStatus.notificationListenerEnabled) "Manage" else "Explain & Grant",
        tag = "perm_card_listener",
        onClick = { pendingDialog = PendingPermissionDialog.NOTIFICATION_LISTENER },
      )

      PermissionDashboardCard(
        icon = Icons.Rounded.NotificationsNone,
        title = "Post Notifications (Android 13+)",
        subtitle = "Shows the persistent foreground overlay status chip and timer completion alerts.",
        granted = permissionStatus.postNotificationsGranted,
        accent = EmeraldPulse,
        actionLabel = if (permissionStatus.postNotificationsGranted) "Granted" else "Grant",
        tag = "perm_card_post_notif",
        onClick = {
          if (!permissionStatus.postNotificationsGranted) {
            onRequestPostNotifications()
          }
        },
      )

      PermissionDashboardCard(
        icon = Icons.Rounded.Call,
        title = "Read Phone State (Optional)",
        subtitle = "Displays cellular ringing/ongoing call state. Never answers, rejects, or records calls.",
        granted = permissionStatus.readPhoneStateGranted,
        accent = AmberGlow,
        actionLabel = if (permissionStatus.readPhoneStateGranted) "Granted" else "Explain & Grant",
        tag = "perm_card_phone",
        onClick = {
          if (!permissionStatus.readPhoneStateGranted) {
            pendingDialog = PendingPermissionDialog.PHONE_STATE
          }
        },
      )

      PermissionDashboardCard(
        icon = Icons.Rounded.BatterySaver,
        title = "Unrestricted Battery Usage",
        subtitle = "Prevents Pixel Adaptive Battery from sleeping the overlay service in the background.",
        granted = permissionStatus.batteryOptimizationIgnored,
        accent = EmeraldPulse,
        actionLabel = if (permissionStatus.batteryOptimizationIgnored) "Unrestricted" else "Configure",
        tag = "perm_card_battery",
        onClick = { pendingDialog = PendingPermissionDialog.BATTERY_OPTIMIZATION },
      )

      // Documentation & Reset Actions
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(22.dp),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("Transparency & Controls", style = MaterialTheme.typography.titleMedium)

          OutlinedButton(
            onClick = { showPrivacyPolicyDialog = true },
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("view_privacy_policy_button"),
          ) {
            Icon(Icons.Rounded.Policy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Privacy Policy & Data Flow")
          }

          OutlinedButton(
            onClick = { showResetConfirmDialog = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("reset_all_settings_button"),
          ) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Reset All Settings to Defaults")
          }
        }
      }

      Spacer(Modifier.height(12.dp))
    }
  }

  pendingDialog?.let { dialogType ->
    val (title, body, confirmAction) = when (dialogType) {
      PendingPermissionDialog.OVERLAY -> Triple(
        "Display Over Other Apps",
        "Pixel Island uses Android's SYSTEM_ALERT_WINDOW only to render the Dynamic Island pill at the top edge around your camera cutout. It never blocks system controls or intercepts passwords.",
        onOpenOverlaySettings,
      )
      PendingPermissionDialog.NOTIFICATION_LISTENER -> Triple(
        "Notification & Media Access",
        "Android requires Notification Listener access both for notification previews and for MediaSessionManager playback controls. Pixel Island keeps notifications in RAM only and clears them immediately on dismissal or revocation.",
        onOpenNotificationListenerSettings,
      )
      PendingPermissionDialog.PHONE_STATE -> Triple(
        "Optional Call State Access",
        "READ_PHONE_STATE lets Pixel Island show when a cellular call is ringing or active. Pixel Island never requests contacts, call logs, microphone, or permission to answer/end calls.",
        onRequestPhoneState,
      )
      PendingPermissionDialog.BATTERY_OPTIMIZATION -> Triple(
        "Battery Optimization Guidance",
        "Google Pixel's Adaptive Battery may pause background overlay services after long idle periods. Setting Pixel Island to Unrestricted ensures smooth wake-up around the camera cutout.",
        onOpenBatteryOptimization,
      )
    }

    AlertDialog(
      onDismissRequest = { pendingDialog = null },
      title = { Text(title) },
      text = { Text(body) },
      confirmButton = {
        Button(
          onClick = {
            pendingDialog = null
            confirmAction()
          },
        ) {
          Text("Continue")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDialog = null }) {
          Text("Cancel")
        }
      },
    )
  }

  if (showPrivacyPolicyDialog) {
    AlertDialog(
      onDismissRequest = { showPrivacyPolicyDialog = false },
      title = { Text("Privacy Policy & Data Flow") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("1. Offline & Zero Network Access", style = MaterialTheme.typography.titleSmall)
          Text(
            "Pixel Island does not declare android.permission.INTERNET and cannot transmit any data off your device.",
            style = MaterialTheme.typography.bodyMedium,
          )
          Text("2. Volatile In-Memory Notifications", style = MaterialTheme.typography.titleSmall)
          Text(
            "Notification titles, text, and icons are held strictly in volatile memory (RAM) for the duration of the pill and discarded immediately on dismissal or access revocation.",
            style = MaterialTheme.typography.bodyMedium,
          )
          Text("3. Preferences Only in DataStore", style = MaterialTheme.typography.titleSmall)
          Text(
            "Only your layout dimensions, accent color, module toggles, and blocked package names are stored locally via Jetpack DataStore.",
            style = MaterialTheme.typography.bodyMedium,
          )
          Text("4. No Accessibility Service", style = MaterialTheme.typography.titleSmall)
          Text(
            "Pixel Island never requests BIND_ACCESSIBILITY_SERVICE, contacts, microphone, or location permissions.",
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      },
      confirmButton = {
        Button(onClick = { showPrivacyPolicyDialog = false }) {
          Text("Close")
        }
      },
    )
  }

  if (showResetConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showResetConfirmDialog = false },
      title = { Text("Reset All Settings?") },
      text = {
        Text("This restores pill dimensions, offsets, accent colors, module toggles, and app filters back to Pixel 10 defaults.")
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
          onClick = {
            showResetConfirmDialog = false
            onResetSettings()
          },
        ) {
          Text("Reset")
        }
      },
      dismissButton = {
        TextButton(onClick = { showResetConfirmDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun PermissionDashboardCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  granted: Boolean,
  accent: Color,
  actionLabel: String,
  tag: String,
  onClick: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    shape = RoundedCornerShape(20.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(42.dp)
          .clip(CircleShape)
          .background(accent.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = accent)
      }

      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(title, style = MaterialTheme.typography.titleSmall)
          if (granted) {
            Icon(
              Icons.Rounded.CheckCircle,
              contentDescription = "Granted",
              tint = EmeraldPulse,
              modifier = Modifier.size(16.dp),
            )
          }
        }
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Surface(
        onClick = onClick,
        color = if (granted) EmeraldPulse.copy(alpha = 0.16f) else accent.copy(alpha = 0.2f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.testTag(tag),
      ) {
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelLarge,
          color = if (granted) EmeraldPulse else accent,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
      }
    }
  }
}
