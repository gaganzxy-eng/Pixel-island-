package com.example.pixelisland.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.pixelisland.model.IslandActivity
import com.example.pixelisland.model.IslandCoordinatorState
import com.example.pixelisland.model.IslandSettings
import com.example.pixelisland.model.PermissionStatus
import com.example.pixelisland.ui.components.DynamicIslandPill
import com.example.pixelisland.ui.components.IslandCallbacks
import com.example.pixelisland.ui.components.formatExpandedTimer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PixelBlue
import com.example.ui.theme.VioletAura
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
  settings: IslandSettings,
  coordinatorState: IslandCoordinatorState,
  permissionStatus: PermissionStatus,
  callbacks: IslandCallbacks,
  onToggleOverlay: (Boolean) -> Unit,
  onRequestOverlayPermission: () -> Unit,
  onTestIsland: () -> Unit,
  onToggleCalibration: () -> Unit,
  onUpdateSettings: ((IslandSettings) -> IslandSettings) -> Unit,
  onTriggerCharging: () -> Unit,
  onTriggerVolume: () -> Unit,
  onTriggerNotification: () -> Unit,
  onTriggerCall: () -> Unit,
  onStartCountdown: (Int) -> Unit,
  onStartStopwatch: () -> Unit,
  modifier: Modifier = Modifier,
  isTorchOn: Boolean = false,
  ringerModeLabel: String = "Sound",
  onTriggerTorch: () -> Unit = {},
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
        .padding(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text("Pixel Island", style = MaterialTheme.typography.headlineMedium)
          Text(
            text = if (settings.overlayEnabled && permissionStatus.canDrawOverlays) {
              "Overlay active around Pixel camera"
            } else {
              "Preview & Studio mode"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (settings.overlayEnabled && permissionStatus.canDrawOverlays) {
              EmeraldPulse
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
          )
        }

        Surface(
          shape = CircleShape,
          color = if (settings.overlayEnabled) EmeraldPulse.copy(alpha = 0.16f)
          else MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Text(
            text = if (settings.overlayEnabled) "ACTIVE" else "STANDBY",
            style = MaterialTheme.typography.labelMedium,
            color = if (settings.overlayEnabled) EmeraldPulse else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
      }

      // Live Pixel 10 Cutout Simulator Bezel
      PixelBezelPreviewCard(
        settings = settings,
        coordinatorState = coordinatorState,
        callbacks = callbacks,
        isTorchOn = isTorchOn,
        ringerModeLabel = ringerModeLabel,
      )

      // Master Control Card
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(24.dp),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Dynamic Island Overlay", style = MaterialTheme.typography.titleMedium)
              Text(
                text = if (permissionStatus.canDrawOverlays) {
                  "Display system-wide pill around cutout"
                } else {
                  "Overlay permission required to draw over other apps"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = settings.overlayEnabled && permissionStatus.canDrawOverlays,
              onCheckedChange = { checked ->
                if (checked && !permissionStatus.canDrawOverlays) {
                  onRequestOverlayPermission()
                } else {
                  onToggleOverlay(checked)
                }
              },
              modifier = Modifier.testTag("master_overlay_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = onTestIsland,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("test_island_button"),
            ) {
              Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(8.dp))
              Text("Test Island")
            }

            if (coordinatorState.isCalibrationMode) {
              Button(
                onClick = onToggleCalibration,
                colors = ButtonDefaults.buttonColors(
                  containerColor = EmeraldPulse,
                  contentColor = Color.Black,
                ),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("calibrate_toggle_button"),
              ) {
                Icon(Icons.Rounded.OpenWith, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Done")
              }
            } else {
              OutlinedButton(
                onClick = onToggleCalibration,
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("calibrate_toggle_button"),
              ) {
                Icon(Icons.Rounded.OpenWith, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Calibrate")
              }
            }
          }
        }
      }

      // Interactive In-App Calibration Pad (controls real top overlay immediately without status bar interference)
      AnimatedVisibility(visible = coordinatorState.isCalibrationMode) {
        CalibrationPadCard(
          settings = settings,
          onUpdateSettings = onUpdateSettings,
        )
      }

      // Live Module Triggers
      Text("Live Pill Triggers", style = MaterialTheme.typography.titleMedium)
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        maxItemsInEachRow = 2,
      ) {
        QuickTriggerTile(
          icon = Icons.Rounded.NotificationsActive,
          label = "Notification",
          accent = PixelBlue,
          tag = "trigger_notification",
          onClick = onTriggerNotification,
          modifier = Modifier.weight(1f),
        )
        QuickTriggerTile(
          icon = Icons.Rounded.Bolt,
          label = "Charging",
          accent = EmeraldPulse,
          tag = "trigger_charging",
          onClick = onTriggerCharging,
          modifier = Modifier.weight(1f),
        )
        QuickTriggerTile(
          icon = Icons.AutoMirrored.Rounded.VolumeUp,
          label = "Volume HUD",
          accent = VioletAura,
          tag = "trigger_volume",
          onClick = onTriggerVolume,
          modifier = Modifier.weight(1f),
        )
        QuickTriggerTile(
          icon = Icons.Rounded.Call,
          label = "Call State",
          accent = AmberGlow,
          tag = "trigger_call",
          onClick = onTriggerCall,
          modifier = Modifier.weight(1f),
        )
        QuickTriggerTile(
          icon = Icons.Rounded.FlashlightOn,
          label = if (isTorchOn) "Torch (On)" else "Torch",
          accent = AmberGlow,
          tag = "trigger_torch",
          onClick = onTriggerTorch,
          modifier = Modifier.weight(1f),
        )
      }

      // Timer & Stopwatch Deck
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(24.dp),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Rounded.Timer, contentDescription = null, tint = AmberGlow)
              Text("Timers & Stopwatch", style = MaterialTheme.typography.titleMedium)
            }
            val activeTimer = coordinatorState.primaryActivity as? IslandActivity.TimerActivity
              ?: coordinatorState.secondaryActivity as? IslandActivity.TimerActivity
            if (activeTimer != null) {
              Text(
                text = formatExpandedTimer(activeTimer),
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                color = AmberGlow,
              )
            }
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(1, 5, 10, 25).forEach { mins ->
              FilledTonalButton(
                onClick = { onStartCountdown(mins) },
                modifier = Modifier
                  .height(44.dp)
                  .testTag("timer_preset_${mins}m"),
              ) {
                Text("${mins}m")
              }
            }
            Button(
              onClick = onStartStopwatch,
              colors = ButtonDefaults.buttonColors(containerColor = AmberGlow, contentColor = Color.Black),
              modifier = Modifier
                .height(44.dp)
                .testTag("stopwatch_start_button"),
            ) {
              Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(4.dp))
              Text("Stopwatch")
            }
          }
        }
      }

      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
private fun CalibrationPadCard(
  settings: IslandSettings,
  onUpdateSettings: ((IslandSettings) -> IslandSettings) -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    shape = RoundedCornerShape(22.dp),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(22.dp)),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text("Live Cutout Calibration", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "X: ${settings.offsetXdp.roundToInt()}dp • Y: ${settings.offsetYdp.roundToInt()}dp • W: ${settings.compactWidthDp.roundToInt()}dp",
            style = MaterialTheme.typography.labelMedium,
            fontFamily = JetBrainsMonoFontFamily,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        TextButton(
          onClick = {
            onUpdateSettings {
              it.copy(
                offsetXdp = 0f,
                offsetYdp = 6f,
                compactWidthDp = 148f,
                compactHeightDp = 34f,
                cutoutGapDp = 28f,
              )
            }
          },
          modifier = Modifier.testTag("calibration_center_button"),
        ) {
          Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(4.dp))
          Text("Center")
        }
      }

      // Nudge D-Pad
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FilledTonalIconButton(
          onClick = { onUpdateSettings { it.copy(offsetXdp = it.offsetXdp - 2f) } },
          modifier = Modifier.size(48.dp),
        ) {
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Move left")
        }
        Column(
          verticalArrangement = Arrangement.spacedBy(6.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          FilledTonalIconButton(
            onClick = { onUpdateSettings { it.copy(offsetYdp = it.offsetYdp - 2f) } },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Move up")
          }
          FilledTonalIconButton(
            onClick = { onUpdateSettings { it.copy(offsetYdp = it.offsetYdp + 2f) } },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Move down")
          }
        }
        FilledTonalIconButton(
          onClick = { onUpdateSettings { it.copy(offsetXdp = it.offsetXdp + 2f) } },
          modifier = Modifier.size(48.dp),
        ) {
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Move right")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = { onUpdateSettings { it.copy(compactWidthDp = it.compactWidthDp - 6f) } },
          modifier = Modifier.weight(1f).height(44.dp),
        ) {
          Text("Width -")
        }
        OutlinedButton(
          onClick = { onUpdateSettings { it.copy(compactWidthDp = it.compactWidthDp + 6f) } },
          modifier = Modifier.weight(1f).height(44.dp),
        ) {
          Text("Width +")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = { onUpdateSettings { it.copy(cutoutGapDp = it.cutoutGapDp - 2f) } },
          modifier = Modifier.weight(1f).height(44.dp),
        ) {
          Text("Gap -")
        }
        OutlinedButton(
          onClick = { onUpdateSettings { it.copy(cutoutGapDp = it.cutoutGapDp + 2f) } },
          modifier = Modifier.weight(1f).height(44.dp),
        ) {
          Text("Gap +")
        }
      }
    }
  }
}

@Composable
fun PixelBezelPreviewCard(
  settings: IslandSettings,
  coordinatorState: IslandCoordinatorState,
  callbacks: IslandCallbacks,
  modifier: Modifier = Modifier,
  isTorchOn: Boolean = false,
  ringerModeLabel: String = "Sound",
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = ObsidianBg),
    shape = RoundedCornerShape(28.dp),
    modifier = modifier
      .fillMaxWidth()
      .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(28.dp)),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.radialGradient(
            listOf(
              MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
              ObsidianBg,
            ),
          ),
        )
        .padding(top = 14.dp, bottom = 16.dp, start = 12.dp, end = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "9:41",
          color = Color.White.copy(alpha = 0.7f),
          fontFamily = JetBrainsMonoFontFamily,
          style = MaterialTheme.typography.labelSmall,
        )
        Text(
          text = "PIXEL 10 PREVIEW",
          color = MaterialTheme.colorScheme.primary,
          fontFamily = JetBrainsMonoFontFamily,
          style = MaterialTheme.typography.labelSmall,
        )
      }

      Spacer(Modifier.height(6.dp))

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(if (coordinatorState.presentationState.name == "EXPANDED") 216.dp else 72.dp),
        contentAlignment = Alignment.TopCenter,
      ) {
        DynamicIslandPill(
          coordinatorState = coordinatorState,
          settings = settings,
          callbacks = callbacks,
          showSimulatedCameraDot = true,
          isTorchOn = isTorchOn,
          ringerModeLabel = ringerModeLabel,
          modifier = Modifier.offset(
            x = (settings.offsetXdp * 0.45f).dp,
            y = (settings.offsetYdp * 0.45f).dp,
          ),
        )
      }

      Text(
        text = if (coordinatorState.isCalibrationMode) {
          "Drag the pill above or use the D-Pad below to align with your camera"
        } else {
          "Tap pill to expand • Long-press or tap Calibrate to align • Swipe up to dismiss"
        },
        style = MaterialTheme.typography.labelSmall,
        color = Color.White.copy(alpha = 0.55f),
      )
    }
  }
}

@Composable
private fun QuickTriggerTile(
  icon: ImageVector,
  label: String,
  accent: Color,
  tag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    onClick = onClick,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    shape = RoundedCornerShape(18.dp),
    modifier = modifier.testTag(tag),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .background(accent.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
      }
      Text(label, style = MaterialTheme.typography.titleSmall)
    }
  }
}
