package com.example.pixelisland.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pixelisland.model.IslandActivity
import com.example.pixelisland.model.IslandCoordinatorState
import com.example.pixelisland.model.IslandSettings
import com.example.pixelisland.model.TimerMode
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianCardElevated
import com.example.ui.theme.OledBlack
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
internal fun ExpandedIslandContent(
  coordinatorState: IslandCoordinatorState,
  settings: IslandSettings,
  isTorchOn: Boolean,
  ringerModeLabel: String,
  accentColor: Color,
  callbacks: IslandCallbacks,
  extraTopClearanceDp: Dp = 0.dp,
) {
  val activity = coordinatorState.primaryActivity
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(
        start = 16.dp,
        end = 16.dp,
        top = 12.dp + extraTopClearanceDp,
        bottom = 14.dp,
      ),
  ) {
    when (activity) {
      is IslandActivity.MediaActivity -> ExpandedMediaCard(
        media = activity,
        isTorchOn = isTorchOn,
        accentColor = accentColor,
        callbacks = callbacks,
      )
      is IslandActivity.NotificationActivity -> ExpandedNotificationCard(
        activity = activity,
        queueCount = coordinatorState.notificationQueueSize,
        showPreview = settings.showNotificationPreview &&
          !(settings.hideSensitiveOnLockScreen && coordinatorState.isDeviceLocked && activity.isSensitive),
        accentColor = accentColor,
        callbacks = callbacks,
      )
      is IslandActivity.CallActivity -> ExpandedCallCard(activity, callbacks)
      is IslandActivity.ChargingActivity -> ExpandedChargingCard(activity, callbacks)
      is IslandActivity.VolumeActivity -> ExpandedVolumeCard(activity, accentColor, callbacks)
      is IslandActivity.TimerActivity -> ExpandedTimerCard(
        timer = activity,
        timerCount = coordinatorState.activeTimers.size,
        showProgressBar = settings.showTimerProgressBar,
        accentColor = accentColor,
        callbacks = callbacks,
      )
      is IslandActivity.TorchActivity -> ExpandedTorchCard(callbacks)
      is IslandActivity.PreviewTestActivity -> ExpandedPreviewTestCard(activity, accentColor, callbacks)
      null -> ExpandedIdleQuickHub(
        isTorchOn = isTorchOn,
        ringerModeLabel = ringerModeLabel,
        accentColor = accentColor,
        callbacks = callbacks,
      )
    }
  }
}

@Composable
private fun ExpandedIdleQuickHub(
  isTorchOn: Boolean,
  ringerModeLabel: String,
  accentColor: Color,
  callbacks: IslandCallbacks,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("island_quick_hub"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column {
        Text(
          text = "PIXEL ISLAND HUB",
          color = accentColor,
          fontSize = 10.sp,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Quick Controls",
          color = CrispWhite,
          fontFamily = SpaceGroteskFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 15.sp,
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        IconButton(
          onClick = callbacks.onOpenApp,
          modifier = Modifier
            .size(34.dp)
            .testTag("island_hub_open_app"),
        ) {
          Icon(
            Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = "Open Pixel Island",
            tint = MutedSlate,
            modifier = Modifier.size(18.dp),
          )
        }
        IconButton(
          onClick = callbacks.onCollapse,
          modifier = Modifier
            .size(34.dp)
            .testTag("island_hub_close"),
        ) {
          Icon(
            Icons.Rounded.Close,
            contentDescription = "Collapse island",
            tint = MutedSlate,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      QuickHubChip(
        icon = if (isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
        label = if (isTorchOn) "Torch On" else "Torch",
        containerColor = if (isTorchOn) AmberGlow else ObsidianCardElevated,
        contentColor = if (isTorchOn) OledBlack else CrispWhite,
        onClick = callbacks.onToggleTorch,
        modifier = Modifier
          .weight(1f)
          .testTag("island_hub_torch"),
      )
      QuickHubChip(
        icon = Icons.Rounded.NotificationsNone,
        label = ringerModeLabel,
        containerColor = ObsidianCardElevated,
        contentColor = CrispWhite,
        onClick = callbacks.onCycleRinger,
        modifier = Modifier
          .weight(1f)
          .testTag("island_hub_ringer"),
      )
      QuickHubChip(
        icon = Icons.AutoMirrored.Rounded.VolumeUp,
        label = "Volume",
        containerColor = ObsidianCardElevated,
        contentColor = CrispWhite,
        onClick = callbacks.onTriggerVolume,
        modifier = Modifier
          .weight(1f)
          .testTag("island_hub_volume"),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      QuickHubChip(
        icon = Icons.Rounded.Timer,
        label = "1m",
        containerColor = ObsidianCardElevated,
        contentColor = CrispWhite,
        onClick = { callbacks.onStartQuickTimer(1) },
        modifier = Modifier
          .weight(1f)
          .testTag("island_hub_timer_1m"),
      )
      QuickHubChip(
        icon = Icons.Rounded.Timer,
        label = "5m",
        containerColor = ObsidianCardElevated,
        contentColor = CrispWhite,
        onClick = { callbacks.onStartQuickTimer(5) },
        modifier = Modifier
          .weight(1f)
          .testTag("island_hub_timer_5m"),
      )
      QuickHubChip(
        icon = Icons.Rounded.PlayArrow,
        label = "Stopwatch",
        containerColor = accentColor.copy(alpha = 0.22f),
        contentColor = accentColor,
        onClick = callbacks.onStartStopwatch,
        modifier = Modifier
          .weight(1.25f)
          .testTag("island_hub_stopwatch"),
      )
    }
  }
}

@Composable
private fun QuickHubChip(
  icon: ImageVector,
  label: String,
  containerColor: Color,
  contentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    color = containerColor,
    shape = RoundedCornerShape(14.dp),
    modifier = modifier.height(42.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.size(16.dp),
      )
      Spacer(Modifier.width(5.dp))
      Text(
        text = label,
        color = contentColor,
        fontSize = 11.sp,
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun ExpandedTorchCard(callbacks: IslandCallbacks) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("island_torch_card"),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(42.dp)
          .clip(CircleShape)
          .background(AmberGlow.copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Rounded.FlashlightOn, contentDescription = null, tint = AmberGlow)
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "FLASHLIGHT ACTIVE",
          color = AmberGlow,
          fontSize = 10.sp,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Rear LED Torch On",
          color = CrispWhite,
          fontFamily = SpaceGroteskFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 15.sp,
        )
      }
      IconButton(onClick = callbacks.onCollapse, modifier = Modifier.size(34.dp)) {
        Icon(Icons.Rounded.Close, contentDescription = "Collapse", tint = MutedSlate, modifier = Modifier.size(18.dp))
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) {
      Surface(
        onClick = callbacks.onOpenApp,
        color = ObsidianCardElevated,
        shape = RoundedCornerShape(14.dp),
      ) {
        Text(
          text = "Open App",
          color = CrispWhite,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
        )
      }
      Surface(
        onClick = callbacks.onTurnOffTorch,
        color = AmberGlow,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.testTag("island_torch_turn_off"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(Icons.Rounded.FlashlightOff, contentDescription = null, tint = OledBlack, modifier = Modifier.size(16.dp))
          Text("Turn Off", color = OledBlack, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun ExpandedMediaCard(
  media: IslandActivity.MediaActivity,
  isTorchOn: Boolean,
  accentColor: Color,
  callbacks: IslandCallbacks,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (media.artwork != null) {
        Image(
          bitmap = media.artwork.asImageBitmap(),
          contentDescription = media.title,
          modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(12.dp)),
          contentScale = ContentScale.Crop,
        )
      } else {
        Box(
          modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianCardElevated),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = accentColor)
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        val metaLine = buildString {
          append(media.appName)
          append(" • ")
          append(media.playbackStateLabel)
          if (media.audioOutputLabel.isNotBlank()) {
            append(" • ")
            append(media.audioOutputLabel)
          }
        }
        Text(
          text = metaLine.uppercase(Locale.getDefault()),
          color = accentColor,
          fontSize = 9.sp,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = media.title,
          color = CrispWhite,
          fontFamily = SpaceGroteskFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 15.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = media.artist,
          color = MutedSlate,
          fontFamily = PlusJakartaSansFontFamily,
          fontSize = 12.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      AudioWaveformBars(isPlaying = media.isPlaying, color = accentColor, barCount = 4)

      IconButton(
        onClick = callbacks.onOpenMediaApp,
        modifier = Modifier
          .size(34.dp)
          .testTag("island_media_open_app"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
          contentDescription = "Open media app",
          tint = MutedSlate,
          modifier = Modifier.size(18.dp),
        )
      }
      IconButton(
        onClick = callbacks.onCollapse,
        modifier = Modifier.size(32.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = "Collapse",
          tint = MutedSlate,
          modifier = Modifier.size(17.dp),
        )
      }
    }

    if (media.durationMs > 0L) {
      Column {
        Slider(
          value = media.progressFraction,
          onValueChange = { frac ->
            callbacks.onMediaSeek((frac * media.durationMs).toLong())
          },
          colors = SliderDefaults.colors(
            thumbColor = CrispWhite,
            activeTrackColor = accentColor,
            inactiveTrackColor = Color.White.copy(alpha = 0.16f),
          ),
          modifier = Modifier
            .fillMaxWidth()
            .height(22.dp),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = formatDurationMs(media.positionMs),
            color = MutedSlate,
            fontSize = 10.sp,
            fontFamily = JetBrainsMonoFontFamily,
          )
          Text(
            text = "-${formatDurationMs(media.remainingMs)}",
            color = MutedSlate,
            fontSize = 10.sp,
            fontFamily = JetBrainsMonoFontFamily,
          )
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = callbacks.onToggleTorch,
        modifier = Modifier
          .size(36.dp)
          .testTag("island_media_torch"),
      ) {
        Icon(
          imageVector = if (isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
          contentDescription = "Toggle torch",
          tint = if (isTorchOn) AmberGlow else MutedSlate,
          modifier = Modifier.size(18.dp),
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        IconButton(
          onClick = callbacks.onMediaPrevious,
          modifier = Modifier.testTag("island_media_prev"),
        ) {
          Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track", tint = CrispWhite)
        }
        FilledTonalIconButton(
          onClick = callbacks.onMediaPlayPause,
          colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = CrispWhite,
            contentColor = OledBlack,
          ),
          modifier = Modifier
            .size(44.dp)
            .testTag("island_media_play_pause"),
        ) {
          Icon(
            imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (media.isPlaying) "Pause" else "Play",
          )
        }
        IconButton(
          onClick = callbacks.onMediaNext,
          modifier = Modifier.testTag("island_media_next"),
        ) {
          Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", tint = CrispWhite)
        }
      }

      IconButton(
        onClick = callbacks.onTriggerVolume,
        modifier = Modifier.size(36.dp),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
          contentDescription = "Adjust volume",
          tint = MutedSlate,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun ExpandedNotificationCard(
  activity: IslandActivity.NotificationActivity,
  queueCount: Int,
  showPreview: Boolean,
  accentColor: Color,
  callbacks: IslandCallbacks,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (activity.appIcon != null) {
        Image(
          bitmap = activity.appIcon.asImageBitmap(),
          contentDescription = activity.appName,
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape),
          contentScale = ContentScale.Crop,
        )
      } else {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.2f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = accentColor)
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        val headerLabel = buildString {
          append(activity.appName.uppercase(Locale.getDefault()))
          if (queueCount > 1) {
            append(" • +${queueCount - 1}")
          }
        }
        Text(
          text = headerLabel,
          color = accentColor,
          fontSize = 10.sp,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
        )
        val displayTitle = if (!showPreview) {
          "Sensitive notification"
        } else if (activity.senderName.isNotBlank() && activity.senderName != activity.title) {
          "${activity.senderName} • ${activity.title}"
        } else {
          activity.title
        }
        Text(
          text = displayTitle,
          color = CrispWhite,
          fontFamily = SpaceGroteskFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 15.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = if (showPreview) {
            activity.text.ifBlank { "Tap Open to view in ${activity.appName}" }
          } else {
            "Content hidden for privacy"
          },
          color = MutedSlate,
          fontFamily = PlusJakartaSansFontFamily,
          fontSize = 13.sp,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (!showPreview) {
        Icon(Icons.Rounded.Lock, contentDescription = "Protected", tint = MutedSlate, modifier = Modifier.size(16.dp))
      } else {
        IconButton(onClick = callbacks.onCollapse, modifier = Modifier.size(32.dp)) {
          Icon(Icons.Rounded.Close, contentDescription = "Collapse", tint = MutedSlate, modifier = Modifier.size(17.dp))
        }
      }
    }

    val p = activity.progress
    val pMax = activity.progressMax
    if (p != null && pMax != null && pMax > 0) {
      val fraction = (p.toFloat() / pMax.toFloat()).coerceIn(0f, 1f)
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LinearProgressIndicator(
          progress = { fraction },
          color = accentColor,
          trackColor = Color.White.copy(alpha = 0.14f),
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp)),
        )
        Text(
          text = "${(fraction * 100).toInt()}% progress",
          color = MutedSlate,
          fontSize = 10.sp,
          fontFamily = JetBrainsMonoFontFamily,
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) {
      if (activity.canDismiss) {
        Surface(
          onClick = { callbacks.onDismissNotification(activity) },
          color = ObsidianCardElevated,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag("island_notif_dismiss"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Rounded.Close, contentDescription = null, tint = MutedSlate, modifier = Modifier.size(16.dp))
            Text("Dismiss", color = CrispWhite, fontSize = 12.sp, fontWeight = FontWeight.Medium)
          }
        }
      }
      Surface(
        onClick = { callbacks.onOpenNotification(activity) },
        color = accentColor,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.testTag("island_notif_open"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text("Open", color = OledBlack, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          Icon(
            Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            tint = OledBlack,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun ExpandedCallCard(
  call: IslandActivity.CallActivity,
  callbacks: IslandCallbacks,
) {
  val statusColor = if (call.isIncoming) AmberGlow else EmeraldPulse
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(42.dp)
          .clip(CircleShape)
          .background(statusColor.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Rounded.Call, contentDescription = null, tint = statusColor)
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = call.callStateLabel.uppercase(Locale.getDefault()),
          color = statusColor,
          fontSize = 10.sp,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = call.callerLabel,
          color = CrispWhite,
          fontFamily = SpaceGroteskFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 16.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      CallCompactLabel(call, statusColor)
      IconButton(onClick = callbacks.onCollapse, modifier = Modifier.size(32.dp)) {
        Icon(Icons.Rounded.Close, contentDescription = "Collapse", tint = MutedSlate, modifier = Modifier.size(17.dp))
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Read-only call status",
        color = MutedSlate,
        fontSize = 11.sp,
        fontFamily = PlusJakartaSansFontFamily,
      )
      Surface(
        onClick = callbacks.onOpenCallScreen,
        color = statusColor,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.testTag("island_call_open"),
      ) {
        Text(
          text = "Open Phone",
          color = OledBlack,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
      }
    }
  }
}

@Composable
private fun ExpandedChargingCard(
  charging: IslandActivity.ChargingActivity,
  callbacks: IslandCallbacks,
) {
  val statusTint = when {
    charging.isLowBattery -> AmberGlow
    charging.isDisconnected -> MutedSlate
    else -> EmeraldPulse
  }
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(statusTint.copy(alpha = 0.18f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = when {
              charging.isLowBattery -> Icons.Rounded.BatteryAlert
              charging.isFull -> Icons.Rounded.BatteryChargingFull
              else -> Icons.Rounded.Bolt
            },
            contentDescription = null,
            tint = statusTint,
          )
        }
        Column {
          Text(
            text = when {
              charging.isFull -> "Fully Charged"
              charging.isDisconnected -> "Charger Unplugged"
              else -> charging.sourceLabel
            },
            color = CrispWhite,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
          )
          val metaParts = buildList {
            charging.wattsEstimate?.let { add(String.format(Locale.US, "%.1f W", it)) }
            charging.temperatureC?.let { add(String.format(Locale.US, "%.1f°C", it)) }
            if (charging.isBatterySaver) add("Saver On")
          }
          Text(
            text = if (metaParts.isNotEmpty()) metaParts.joinToString(" • ") else "Battery Monitor",
            color = MutedSlate,
            fontSize = 12.sp,
            fontFamily = PlusJakartaSansFontFamily,
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "${charging.percentage}%",
          color = statusTint,
          fontSize = 22.sp,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
        )
        IconButton(onClick = callbacks.onCollapse, modifier = Modifier.size(30.dp)) {
          Icon(Icons.Rounded.Close, contentDescription = "Collapse", tint = MutedSlate, modifier = Modifier.size(16.dp))
        }
      }
    }

    LinearProgressIndicator(
      progress = { (charging.percentage / 100f).coerceIn(0f, 1f) },
      color = statusTint,
      trackColor = Color.White.copy(alpha = 0.14f),
      modifier = Modifier
        .fillMaxWidth()
        .height(8.dp)
        .clip(RoundedCornerShape(4.dp)),
    )
  }
}

@Composable
private fun ExpandedVolumeCard(
  volume: IslandActivity.VolumeActivity,
  accentColor: Color,
  callbacks: IslandCallbacks,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        IconButton(
          onClick = { callbacks.onToggleMute(volume.streamType) },
          modifier = Modifier.size(36.dp),
        ) {
          Icon(
            imageVector = if (volume.isMuted) {
              Icons.AutoMirrored.Rounded.VolumeOff
            } else {
              Icons.AutoMirrored.Rounded.VolumeUp
            },
            contentDescription = "Toggle mute",
            tint = if (volume.isMuted) MutedSlate else accentColor,
          )
        }
        Text(
          text = volume.streamLabel,
          color = CrispWhite,
          fontFamily = SpaceGroteskFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 15.sp,
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = if (volume.isMuted) "MUTED" else "${(volume.fraction * 100).toInt()}%",
          color = if (volume.isMuted) MutedSlate else accentColor,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 14.sp,
        )
        IconButton(onClick = callbacks.onCollapse, modifier = Modifier.size(30.dp)) {
          Icon(Icons.Rounded.Close, contentDescription = "Collapse", tint = MutedSlate, modifier = Modifier.size(16.dp))
        }
      }
    }

    Slider(
      value = volume.currentLevel.toFloat(),
      onValueChange = { value ->
        callbacks.onVolumeChange(volume.streamType, value.toInt())
      },
      valueRange = 0f..volume.maxLevel.toFloat().coerceAtLeast(1f),
      colors = SliderDefaults.colors(
        thumbColor = CrispWhite,
        activeTrackColor = accentColor,
        inactiveTrackColor = Color.White.copy(alpha = 0.16f),
      ),
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

@Composable
private fun ExpandedTimerCard(
  timer: IslandActivity.TimerActivity,
  timerCount: Int,
  showProgressBar: Boolean,
  accentColor: Color,
  callbacks: IslandCallbacks,
) {
  val tint = when {
    timer.isCompleted -> AmberGlow
    timer.isRunning -> accentColor
    else -> MutedSlate
  }
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Rounded.Timer, contentDescription = null, tint = tint)
        Column {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = timer.label,
              color = CrispWhite,
              fontFamily = SpaceGroteskFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 15.sp,
            )
            if (timerCount > 1) {
              IconButton(
                onClick = { callbacks.onCycleTimer(false) },
                modifier = Modifier.size(22.dp),
              ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous timer", tint = MutedSlate, modifier = Modifier.size(16.dp))
              }
              IconButton(
                onClick = { callbacks.onCycleTimer(true) },
                modifier = Modifier.size(22.dp),
              ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next timer", tint = MutedSlate, modifier = Modifier.size(16.dp))
              }
            }
          }
          Text(
            text = when {
              timer.isCompleted -> "Complete"
              timer.mode == TimerMode.STOPWATCH -> "Stopwatch (${timer.lapsMs.size} laps)"
              timer.isRunning -> if (timerCount > 1) "Countdown ($timerCount active)" else "Countdown running"
              else -> "Paused"
            },
            color = tint,
            fontSize = 11.sp,
            fontFamily = PlusJakartaSansFontFamily,
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = formatExpandedTimer(timer),
          color = if (timer.isCompleted) AmberGlow else CrispWhite,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 22.sp,
        )
        IconButton(onClick = callbacks.onCollapse, modifier = Modifier.size(30.dp)) {
          Icon(Icons.Rounded.Close, contentDescription = "Collapse", tint = MutedSlate, modifier = Modifier.size(16.dp))
        }
      }
    }

    if (showProgressBar && timer.mode == TimerMode.COUNTDOWN && timer.totalMs > 0L) {
      LinearProgressIndicator(
        progress = { timer.progressFraction },
        color = tint,
        trackColor = Color.White.copy(alpha = 0.14f),
        modifier = Modifier
          .fillMaxWidth()
          .height(6.dp)
          .clip(RoundedCornerShape(3.dp)),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) {
      Surface(
        onClick = callbacks.onTimerReset,
        color = ObsidianCardElevated,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.testTag("island_timer_reset"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(Icons.Rounded.Refresh, contentDescription = null, tint = MutedSlate, modifier = Modifier.size(16.dp))
          Text(
            text = if (timer.isCompleted) "Dismiss" else "Reset",
            color = CrispWhite,
            fontSize = 12.sp,
          )
        }
      }

      if (timer.mode == TimerMode.COUNTDOWN) {
        Surface(
          onClick = callbacks.onTimerAddMinute,
          color = ObsidianCardElevated,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag("island_timer_add_min"),
        ) {
          Text(
            text = "+1m",
            color = CrispWhite,
            fontSize = 12.sp,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      } else {
        Surface(
          onClick = callbacks.onTimerLap,
          color = ObsidianCardElevated,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag("island_timer_lap"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(Icons.Rounded.Flag, contentDescription = null, tint = CrispWhite, modifier = Modifier.size(15.dp))
            Text("Lap", color = CrispWhite, fontSize = 12.sp)
          }
        }
      }

      if (!timer.isCompleted) {
        Surface(
          onClick = callbacks.onTimerPlayPause,
          color = tint,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag("island_timer_play_pause"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = null,
              tint = OledBlack,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = if (timer.isRunning) "Pause" else "Resume",
              color = OledBlack,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ExpandedPreviewTestCard(
  preview: IslandActivity.PreviewTestActivity,
  accentColor: Color,
  callbacks: IslandCallbacks,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(accentColor.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = accentColor)
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = preview.title,
          color = CrispWhite,
          fontFamily = SpaceGroteskFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 16.sp,
        )
        Text(
          text = preview.subtitle,
          color = MutedSlate,
          fontSize = 12.sp,
          fontFamily = PlusJakartaSansFontFamily,
        )
      }
      IconButton(onClick = callbacks.onSwipeDismiss) {
        Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = MutedSlate)
      }
    }
    Text(
      text = "Tap pill to collapse • Swipe up to dismiss",
      color = accentColor,
      fontSize = 11.sp,
      fontFamily = JetBrainsMonoFontFamily,
    )
  }
}

@Composable
internal fun AudioWaveformBars(
  isPlaying: Boolean,
  color: Color,
  barCount: Int = 4,
) {
  if (!isPlaying) {
    Icon(
      imageVector = Icons.Rounded.Pause,
      contentDescription = "Paused",
      tint = color,
      modifier = Modifier.size(15.dp),
    )
    return
  }

  val transition = rememberInfiniteTransition(label = "waveform")
  val phase by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 700, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "wave_phase",
  )

  Row(
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(barCount) { index ->
      val offset = ((phase + index * 0.28f) % 1f)
      val heightFraction = 0.35f + (kotlin.math.sin(offset * Math.PI).toFloat() * 0.65f)
      Box(
        modifier = Modifier
          .width(3.dp)
          .height((14f * heightFraction).dp)
          .clip(RoundedCornerShape(2.dp))
          .background(color),
      )
    }
  }
}

@Composable
internal fun CallCompactLabel(call: IslandActivity.CallActivity, color: Color) {
  var elapsedSec by remember(call.startedAtElapsedMs, call.isOngoing) {
    mutableLongStateOf(
      if (call.isOngoing && call.startedAtElapsedMs > 0L) {
        ((SystemClock.elapsedRealtime() - call.startedAtElapsedMs) / 1000L).coerceAtLeast(0L)
      } else {
        0L
      },
    )
  }

  LaunchedEffect(call.isOngoing, call.startedAtElapsedMs) {
    if (call.isOngoing && call.startedAtElapsedMs > 0L) {
      while (true) {
        elapsedSec = ((SystemClock.elapsedRealtime() - call.startedAtElapsedMs) / 1000L)
          .coerceAtLeast(0L)
        delay(1000L)
      }
    }
  }

  Text(
    text = if (call.isOngoing && call.startedAtElapsedMs > 0L) {
      String.format(Locale.US, "%02d:%02d", elapsedSec / 60L, elapsedSec % 60L)
    } else {
      "CALL"
    },
    color = color,
    fontSize = 11.sp,
    fontFamily = JetBrainsMonoFontFamily,
    fontWeight = FontWeight.Bold,
  )
}

fun formatCompactTimer(timer: IslandActivity.TimerActivity): String {
  if (timer.isCompleted) return "DONE"
  val ms = if (timer.mode == TimerMode.COUNTDOWN) timer.remainingMs else timer.elapsedMs
  return formatDurationMs(ms)
}

fun formatExpandedTimer(timer: IslandActivity.TimerActivity): String {
  if (timer.isCompleted) return "00:00"
  val ms = if (timer.mode == TimerMode.COUNTDOWN) timer.remainingMs else timer.elapsedMs
  return formatDurationMs(ms)
}

fun formatDurationMs(ms: Long): String {
  val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
  val hours = totalSeconds / 3600L
  val minutes = (totalSeconds % 3600L) / 60L
  val seconds = totalSeconds % 60L
  return if (hours > 0L) {
    String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
  } else {
    String.format(Locale.US, "%02d:%02d", minutes, seconds)
  }
}
