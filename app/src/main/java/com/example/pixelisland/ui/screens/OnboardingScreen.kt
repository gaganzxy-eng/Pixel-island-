package com.example.pixelisland.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pixelisland.model.PermissionStatus
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.PixelBlue
import com.example.ui.theme.VioletAura

@Composable
fun OnboardingScreen(
  permissionStatus: PermissionStatus,
  onRequestOverlay: () -> Unit,
  onRequestNotificationListener: () -> Unit,
  onRequestPostNotifications: () -> Unit,
  onComplete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var step by remember { mutableIntStateOf(0) }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surface,
          ),
        ),
      ),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 600.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 20.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          repeat(3) { index ->
            Box(
              modifier = Modifier
                .height(6.dp)
                .size(width = if (index == step) 28.dp else 10.dp, height = 6.dp)
                .clip(CircleShape)
                .background(
                  if (index <= step) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outline,
                ),
            )
          }
        }

        TextButton(
          onClick = onComplete,
          modifier = Modifier.testTag("onboarding_skip_button"),
        ) {
          Text("Skip")
        }
      }

      when (step) {
        0 -> OnboardingWelcomeStep()
        1 -> OnboardingPermissionsStep(
          permissionStatus = permissionStatus,
          onRequestOverlay = onRequestOverlay,
          onRequestNotificationListener = onRequestNotificationListener,
          onRequestPostNotifications = onRequestPostNotifications,
        )
        else -> OnboardingReadyStep(permissionStatus = permissionStatus)
      }

      Spacer(modifier = Modifier.weight(1f))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (step > 0) {
          OutlinedButton(
            onClick = { step -= 1 },
            modifier = Modifier
              .weight(1f)
              .height(52.dp),
          ) {
            Text("Back")
          }
        }
        Button(
          onClick = {
            if (step < 2) {
              step += 1
            } else {
              onComplete()
            }
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
          ),
          modifier = Modifier
            .weight(1f)
            .height(52.dp)
            .testTag("onboarding_next_button"),
        ) {
          Text(if (step < 2) "Continue" else "Enter Studio")
        }
      }
    }
  }
}

@Composable
private fun OnboardingWelcomeStep() {
  Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Image(
      painter = painterResource(id = R.drawable.img_island_hero),
      contentDescription = "Pixel Island surrounding Pixel camera cutout",
      modifier = Modifier
        .fillMaxWidth()
        .height(210.dp)
        .clip(RoundedCornerShape(26.dp))
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(26.dp)),
      contentScale = ContentScale.Crop,
    )

    Text(
      text = "Pixel Island",
      style = MaterialTheme.typography.displayLarge,
      color = MaterialTheme.colorScheme.onBackground,
    )
    Text(
      text = "An OLED-black Dynamic Island built around your Pixel 10 front camera cutout. Live media, timers, charging, volume, calls, and notifications — strictly on-device.",
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
      shape = RoundedCornerShape(20.dp),
    ) {
      Row(
        modifier = Modifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Rounded.Shield,
          contentDescription = null,
          tint = EmeraldPulse,
          modifier = Modifier.size(28.dp),
        )
        Column {
          Text(
            text = "Privacy-First Architecture",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "No internet permission, no Accessibility Service, no analytics, and notifications stay in memory only.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun OnboardingPermissionsStep(
  permissionStatus: PermissionStatus,
  onRequestOverlay: () -> Unit,
  onRequestNotificationListener: () -> Unit,
  onRequestPostNotifications: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Text(
      text = "Permission Transparency",
      style = MaterialTheme.typography.headlineMedium,
    )
    Text(
      text = "Pixel Island only uses standard Android permissions for the exact features you turn on. Nothing is bypassed or hidden.",
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    OnboardingPermTile(
      icon = Icons.Rounded.Layers,
      title = "Display Over Other Apps",
      description = "Draws the Dynamic Island capsule at the top of your screen around the camera cutout.",
      granted = permissionStatus.canDrawOverlays,
      accent = PixelBlue,
      tag = "onboarding_perm_overlay",
      onClick = onRequestOverlay,
    )

    OnboardingPermTile(
      icon = Icons.Rounded.NotificationsActive,
      title = "Notification & Media Access",
      description = "Reads active notifications and MediaSession playback in RAM only so you can preview, open, or control tracks.",
      granted = permissionStatus.notificationListenerEnabled,
      accent = VioletAura,
      tag = "onboarding_perm_listener",
      onClick = onRequestNotificationListener,
    )

    OnboardingPermTile(
      icon = Icons.Rounded.NotificationsNone,
      title = "Status & Timer Alerts",
      description = "Required by Android 13+ for the foreground overlay indicator and countdown completion alerts.",
      granted = permissionStatus.postNotificationsGranted,
      accent = EmeraldPulse,
      tag = "onboarding_perm_post_notif",
      onClick = onRequestPostNotifications,
    )
  }
}

@Composable
private fun OnboardingPermTile(
  icon: ImageVector,
  title: String,
  description: String,
  granted: Boolean,
  accent: Color,
  tag: String,
  onClick: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    shape = RoundedCornerShape(20.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(icon, contentDescription = null, tint = accent)
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(title, style = MaterialTheme.typography.titleMedium)
          Text(
            text = if (granted) "Granted" else "Tap below to open Settings",
            style = MaterialTheme.typography.labelMedium,
            color = if (granted) EmeraldPulse else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (granted) {
          Icon(Icons.Rounded.CheckCircle, contentDescription = "Granted", tint = EmeraldPulse)
        }
      }
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (!granted) {
        Surface(
          onClick = onClick,
          color = accent.copy(alpha = 0.2f),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag(tag),
        ) {
          Text(
            text = "Grant in Android Settings",
            style = MaterialTheme.typography.labelLarge,
            color = accent,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun OnboardingReadyStep(permissionStatus: PermissionStatus) {
  Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Text(
      text = "Ready for Pixel 10",
      style = MaterialTheme.typography.headlineMedium,
    )
    Text(
      text = "Inside Studio you can toggle the live overlay, calibrate X/Y alignment around your punch-hole camera, test every module, and customize springs and colors.",
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
      shape = RoundedCornerShape(20.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text("Current Readiness", style = MaterialTheme.typography.titleMedium)
        ReadinessLine("Overlay window", permissionStatus.canDrawOverlays)
        ReadinessLine("Notifications & Media", permissionStatus.notificationListenerEnabled)
        ReadinessLine("Foreground alerts", permissionStatus.postNotificationsGranted)
      }
    }
  }
}

@Composable
private fun ReadinessLine(label: String, ready: Boolean) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium)
    Text(
      text = if (ready) "Ready" else "Optional / Pending",
      style = MaterialTheme.typography.labelMedium,
      color = if (ready) EmeraldPulse else MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
