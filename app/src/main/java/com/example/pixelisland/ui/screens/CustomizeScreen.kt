package com.example.pixelisland.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.pixelisland.model.AnimationSpeedPreset
import com.example.pixelisland.model.AppThemeMode
import com.example.pixelisland.model.IslandAccentPreset
import com.example.pixelisland.model.IslandCoordinatorState
import com.example.pixelisland.model.IslandSettings
import com.example.pixelisland.ui.components.IslandCallbacks
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomizeScreen(
  settings: IslandSettings,
  coordinatorState: IslandCoordinatorState,
  callbacks: IslandCallbacks,
  onUpdateSettings: ((IslandSettings) -> IslandSettings) -> Unit,
  modifier: Modifier = Modifier,
) {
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
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text("Customize Island", style = MaterialTheme.typography.headlineMedium)

      PixelBezelPreviewCard(
        settings = settings,
        coordinatorState = coordinatorState,
        callbacks = callbacks,
      )

      // Geometry Card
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
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Geometry & Cutout Alignment", style = MaterialTheme.typography.titleMedium)
            TextButton(
              onClick = {
                onUpdateSettings {
                  it.copy(
                    compactWidthDp = 148f,
                    expandedWidthDp = 344f,
                    compactHeightDp = 34f,
                    cornerRadiusDp = 26f,
                    offsetXdp = 0f,
                    offsetYdp = 6f,
                    topMarginDp = 0f,
                    cutoutGapDp = 28f,
                  )
                }
              },
              modifier = Modifier.testTag("reset_geometry_button"),
            ) {
              Text("Reset")
            }
          }

          SliderSettingRow(
            label = "Compact Width",
            value = settings.compactWidthDp,
            unit = "dp",
            range = IslandSettings.MIN_COMPACT_WIDTH_DP..IslandSettings.MAX_COMPACT_WIDTH_DP,
            onValueChange = { v -> onUpdateSettings { it.copy(compactWidthDp = v) } },
          )
          SliderSettingRow(
            label = "Expanded Width",
            value = settings.expandedWidthDp,
            unit = "dp",
            range = IslandSettings.MIN_EXPANDED_WIDTH_DP..IslandSettings.MAX_EXPANDED_WIDTH_DP,
            onValueChange = { v -> onUpdateSettings { it.copy(expandedWidthDp = v) } },
          )
          SliderSettingRow(
            label = "Pill Height",
            value = settings.compactHeightDp,
            unit = "dp",
            range = IslandSettings.MIN_COMPACT_HEIGHT_DP..IslandSettings.MAX_COMPACT_HEIGHT_DP,
            onValueChange = { v -> onUpdateSettings { it.copy(compactHeightDp = v) } },
          )
          SliderSettingRow(
            label = "Corner Radius",
            value = settings.cornerRadiusDp,
            unit = "dp",
            range = IslandSettings.MIN_RADIUS_DP..IslandSettings.MAX_RADIUS_DP,
            onValueChange = { v -> onUpdateSettings { it.copy(cornerRadiusDp = v) } },
          )
          SliderSettingRow(
            label = "Camera Cutout Gap",
            value = settings.cutoutGapDp,
            unit = "dp",
            range = IslandSettings.MIN_CUTOUT_GAP_DP..IslandSettings.MAX_CUTOUT_GAP_DP,
            onValueChange = { v -> onUpdateSettings { it.copy(cutoutGapDp = v) } },
          )
          SliderSettingRow(
            label = "Horizontal Offset",
            value = settings.offsetXdp,
            unit = "dp",
            range = IslandSettings.MIN_OFFSET_X_DP..IslandSettings.MAX_OFFSET_X_DP,
            onValueChange = { v -> onUpdateSettings { it.copy(offsetXdp = v) } },
          )
          SliderSettingRow(
            label = "Top Margin / Y Offset",
            value = settings.offsetYdp,
            unit = "dp",
            range = IslandSettings.MIN_OFFSET_Y_DP..IslandSettings.MAX_OFFSET_Y_DP,
            onValueChange = { v -> onUpdateSettings { it.copy(offsetYdp = v, topMarginDp = 0f) } },
          )
        }
      }

      // Motion & Behavior
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(22.dp),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text("Motion & Behavior", style = MaterialTheme.typography.titleMedium)

          Text("Spring Animation Feel", style = MaterialTheme.typography.bodyMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimationSpeedPreset.entries.forEach { preset ->
              FilterChip(
                selected = settings.animationSpeed == preset,
                onClick = { onUpdateSettings { it.copy(animationSpeed = preset) } },
                label = { Text(preset.label) },
              )
            }
          }

          SliderSettingRow(
            label = "Auto-Collapse Timeout",
            value = settings.autoCollapseSeconds.toFloat(),
            unit = "s",
            range = 2f..30f,
            onValueChange = { v -> onUpdateSettings { it.copy(autoCollapseSeconds = v.roundToInt()) } },
          )

          ToggleRow(
            title = "Show Idle Capsule",
            subtitle = "Keep a subtle minimal pill around the cutout when idle",
            checked = settings.showWhenIdle,
            onCheckedChange = { c -> onUpdateSettings { it.copy(showWhenIdle = c) } },
          )
          ToggleRow(
            title = "Haptic Feedback",
            subtitle = "Tactile vibration on tap, long-press, and timer alerts",
            checked = settings.hapticFeedbackEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(hapticFeedbackEnabled = c) } },
          )
          ToggleRow(
            title = "Swipe Up to Dismiss",
            subtitle = "Flick transient pills upward to clear them",
            checked = settings.swipeToDismissEnabled,
            onCheckedChange = { c -> onUpdateSettings { it.copy(swipeToDismissEnabled = c) } },
          )
          ToggleRow(
            title = "Start on Boot",
            subtitle = "Resume overlay automatically after device restart",
            checked = settings.autoStartOnBoot,
            onCheckedChange = { c -> onUpdateSettings { it.copy(autoStartOnBoot = c) } },
          )
        }
      }

      // Colors & Theme
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(22.dp),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text("Accent & Theme", style = MaterialTheme.typography.titleMedium)

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            IslandAccentPreset.entries.forEach { preset ->
              val selected = settings.accentPreset == preset
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                  .clip(RoundedCornerShape(14.dp))
                  .background(
                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                    else MaterialTheme.colorScheme.surface,
                  )
                  .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(14.dp),
                  )
                  .clickable { onUpdateSettings { it.copy(accentPreset = preset) } }
                  .padding(horizontal = 12.dp, vertical = 10.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Color(preset.colorHex)),
                )
                Text(preset.label, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }

          Text("Dashboard Theme", style = MaterialTheme.typography.bodyMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppThemeMode.entries.forEach { mode ->
              FilterChip(
                selected = settings.themeMode == mode,
                onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                label = { Text(mode.label) },
              )
            }
          }
        }
      }

      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
private fun SliderSettingRow(
  label: String,
  value: Float,
  unit: String,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
) {
  Column {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(label, style = MaterialTheme.typography.bodyMedium)
      Text(
        text = "${value.roundToInt()} $unit",
        style = MaterialTheme.typography.labelMedium,
        fontFamily = JetBrainsMonoFontFamily,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
    )
  }
}

@Composable
fun ToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTagName: String? = null,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(title, style = MaterialTheme.typography.titleSmall)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = if (testTagName != null) Modifier.testTag(testTagName) else Modifier,
    )
  }
}
