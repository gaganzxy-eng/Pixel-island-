package com.example.pixelisland.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.pixelisland.model.ActivityCategory
import com.example.pixelisland.model.InstalledAppInfo
import com.example.pixelisland.model.IslandSettings
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ModulesScreen(
  settings: IslandSettings,
  apps: List<InstalledAppInfo>,
  searchQuery: String,
  onSearchQueryChange: (String) -> Unit,
  onUpdateSettings: ((IslandSettings) -> IslandSettings) -> Unit,
  onToggleBlockedPackage: (String) -> Unit,
  modifier: Modifier = Modifier,
  onMovePriorityUp: (ActivityCategory) -> Unit = {},
) {
  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .widthIn(max = 680.dp)
        .fillMaxSize()
        .padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Spacer(Modifier.height(16.dp))
        Text("Modules & App Filters", style = MaterialTheme.typography.headlineMedium)
      }

      item {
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
            Text("Active Island Modules", style = MaterialTheme.typography.titleMedium)

            ToggleRow(
              title = "Notifications",
              subtitle = "Show incoming alerts in memory only",
              checked = settings.enableNotifications,
              onCheckedChange = { c -> onUpdateSettings { it.copy(enableNotifications = c) } },
              testTagName = "module_notifications_switch",
            )
            ToggleRow(
              title = "Media Playback",
              subtitle = "Album art, track progress & transport controls",
              checked = settings.enableMedia,
              onCheckedChange = { c -> onUpdateSettings { it.copy(enableMedia = c) } },
              testTagName = "module_media_switch",
            )
            ToggleRow(
              title = "Calls (Read-Only)",
              subtitle = "Display incoming/ongoing call state & elapsed timer",
              checked = settings.enableCalls,
              onCheckedChange = { c -> onUpdateSettings { it.copy(enableCalls = c) } },
              testTagName = "module_calls_switch",
            )
            ToggleRow(
              title = "Charging & Full Alert",
              subtitle = "Show plug-in animations, wattage & 100% alert",
              checked = settings.enableCharging,
              onCheckedChange = { c -> onUpdateSettings { it.copy(enableCharging = c) } },
              testTagName = "module_charging_switch",
            )
            ToggleRow(
              title = "Volume HUD",
              subtitle = "Animated volume level pill on hardware key press",
              checked = settings.enableVolume,
              onCheckedChange = { c -> onUpdateSettings { it.copy(enableVolume = c) } },
              testTagName = "module_volume_switch",
            )
            ToggleRow(
              title = "Timers & Stopwatch",
              subtitle = "Live countdown & stopwatch inside the capsule",
              checked = settings.enableTimers,
              onCheckedChange = { c -> onUpdateSettings { it.copy(enableTimers = c) } },
              testTagName = "module_timers_switch",
            )
            ToggleRow(
              title = "Flashlight / Torch",
              subtitle = "Quick Hub torch toggle & active rear LED pill",
              checked = settings.enableTorch,
              onCheckedChange = { c -> onUpdateSettings { it.copy(enableTorch = c) } },
              testTagName = "module_torch_switch",
            )
            ToggleRow(
              title = "Timer Progress Bar",
              subtitle = "Show countdown progress bar inside expanded card",
              checked = settings.showTimerProgressBar,
              onCheckedChange = { c -> onUpdateSettings { it.copy(showTimerProgressBar = c) } },
            )
          }
        }
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          shape = RoundedCornerShape(22.dp),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text("Activity Priority Order", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "Tap the arrow to promote an activity category when multiple are active.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            settings.activityPriorityOrder.forEachIndexed { idx, category ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "${idx + 1}. ${category.label}",
                  style = MaterialTheme.typography.bodyMedium,
                )
                IconButton(
                  onClick = { onMovePriorityUp(category) },
                  enabled = idx > 0,
                  modifier = Modifier.testTag("priority_up_${category.name}"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "Move ${category.label} up",
                  )
                }
              }
            }
          }
        }
      }

      item {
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
            Text("Notification Privacy", style = MaterialTheme.typography.titleMedium)
            ToggleRow(
              title = "Show Title & Text Previews",
              subtitle = "Disable to show only the app icon and badge",
              checked = settings.showNotificationPreview,
              onCheckedChange = { c -> onUpdateSettings { it.copy(showNotificationPreview = c) } },
            )
            ToggleRow(
              title = "Hide Sensitive on Lock Screen",
              subtitle = "Redact private notifications when device is locked",
              checked = settings.hideSensitiveOnLockScreen,
              onCheckedChange = { c -> onUpdateSettings { it.copy(hideSensitiveOnLockScreen = c) } },
            )
            ToggleRow(
              title = "Full Charge Notification",
              subtitle = "Pulse emerald badge when battery reaches 100%",
              checked = settings.fullChargeAlertEnabled,
              onCheckedChange = { c -> onUpdateSettings { it.copy(fullChargeAlertEnabled = c) } },
            )
          }
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("App Notification Filters", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "Turn off any app below to silence its notifications from Pixel Island.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchQueryChange("") }) {
                  Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                }
              }
            },
            placeholder = { Text("Search installed apps") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("app_filter_search"),
          )
        }
      }

      if (apps.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(18.dp),
          ) {
            Text(
              text = "No matching launcher apps found.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        items(apps, key = { it.packageName }) { appInfo ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                  text = appInfo.appName,
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = appInfo.packageName,
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFontFamily,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Switch(
                checked = !appInfo.isBlocked,
                onCheckedChange = { onToggleBlockedPackage(appInfo.packageName) },
                modifier = Modifier.testTag("app_filter_switch_${appInfo.packageName}"),
              )
            }
          }
        }
      }

      item {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        Spacer(Modifier.height(16.dp))
      }
    }
  }
}
