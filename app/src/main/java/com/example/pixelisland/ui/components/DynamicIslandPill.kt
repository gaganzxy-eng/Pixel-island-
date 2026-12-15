package com.example.pixelisland.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pixelisland.model.IslandActivity
import com.example.pixelisland.model.IslandCoordinatorState
import com.example.pixelisland.model.IslandPresentationState
import com.example.pixelisland.model.IslandSettings
import com.example.pixelisland.model.TimerMode
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianCardElevated
import com.example.ui.theme.OledBlack
import com.example.ui.theme.PixelBlue
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.VioletAura
import com.example.ui.theme.resolveAccentColor
import kotlinx.coroutines.delay
import java.util.Locale

data class IslandCallbacks(
  val onTapPill: () -> Unit = {},
  val onLongPressPill: () -> Unit = {},
  val onSwipeDismiss: () -> Unit = {},
  val onDragCalibration: (deltaXdp: Float, deltaYdp: Float) -> Unit = { _, _ -> },
  val onDragCalibrationEnd: () -> Unit = {},
  val onMediaPlayPause: () -> Unit = {},
  val onMediaNext: () -> Unit = {},
  val onMediaPrevious: () -> Unit = {},
  val onMediaSeek: (Long) -> Unit = {},
  val onOpenMediaApp: () -> Unit = {},
  val onOpenNotification: (IslandActivity.NotificationActivity) -> Unit = {},
  val onDismissNotification: (IslandActivity.NotificationActivity) -> Unit = {},
  val onOpenCallScreen: () -> Unit = {},
  val onVolumeChange: (Int, Int) -> Unit = { _, _ -> },
  val onToggleMute: (Int) -> Unit = {},
  val onTimerPlayPause: () -> Unit = {},
  val onTimerAddMinute: () -> Unit = {},
  val onTimerLap: () -> Unit = {},
  val onTimerReset: () -> Unit = {},
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DynamicIslandPill(
  coordinatorState: IslandCoordinatorState,
  settings: IslandSettings,
  callbacks: IslandCallbacks,
  modifier: Modifier = Modifier,
  showSimulatedCameraDot: Boolean = false,
  isOverlayWindow: Boolean = false,
) {
  val presentation = coordinatorState.presentationState
  if (presentation == IslandPresentationState.HIDDEN) return

  val haptic = LocalHapticFeedback.current
  val accentColor = resolveAccentColor(settings.accentPreset)
  val springSpecDp = remember(settings.animationSpeed) {
    spring<Dp>(
      dampingRatio = settings.animationSpeed.dampingRatio,
      stiffness = settings.animationSpeed.stiffness,
    )
  }

  val targetWidth = when (presentation) {
    IslandPresentationState.HIDDEN -> 0.dp
    IslandPresentationState.IDLE -> (settings.compactWidthDp * 0.68f).coerceAtLeast(92f).dp
    IslandPresentationState.COMPACT -> settings.compactWidthDp.dp
    IslandPresentationState.MINIMAL -> (settings.compactWidthDp + 34f).coerceAtMost(264f).dp
    IslandPresentationState.EXPANDED -> settings.expandedWidthDp.dp
  }

  val targetHeight = when (presentation) {
    IslandPresentationState.HIDDEN -> 0.dp
    IslandPresentationState.IDLE -> settings.compactHeightDp.coerceAtMost(32f).dp
    IslandPresentationState.COMPACT,
    IslandPresentationState.MINIMAL,
    -> settings.compactHeightDp.dp
    IslandPresentationState.EXPANDED -> expandedHeightFor(
      coordinatorState.primaryActivity,
      extraTopClearanceDp = if (isOverlayWindow) 22.dp else 0.dp,
    )
  }

  val targetRadius = when (presentation) {
    IslandPresentationState.EXPANDED -> (settings.cornerRadiusDp + 6f).coerceIn(22f, 38f).dp
    else -> settings.cornerRadiusDp.dp
  }

  val animatedWidth by animateDpAsState(
    targetValue = targetWidth,
    animationSpec = springSpecDp,
    label = "island_width",
  )
  val animatedHeight by animateDpAsState(
    targetValue = targetHeight,
    animationSpec = springSpecDp,
    label = "island_height",
  )
  val animatedRadius by animateDpAsState(
    targetValue = targetRadius,
    animationSpec = springSpecDp,
    label = "island_radius",
  )

  val rimBrush = when {
    coordinatorState.isCalibrationMode -> Brush.linearGradient(listOf(accentColor, VioletAura))
    coordinatorState.primaryActivity is IslandActivity.CallActivity ->
      Brush.linearGradient(listOf(EmeraldPulse.copy(alpha = 0.7f), EmeraldPulse.copy(alpha = 0.25f)))
    coordinatorState.primaryActivity is IslandActivity.ChargingActivity ->
      Brush.linearGradient(listOf(EmeraldPulse.copy(alpha = 0.65f), accentColor.copy(alpha = 0.3f)))
    (coordinatorState.primaryActivity as? IslandActivity.TimerActivity)?.isCompleted == true ->
      Brush.linearGradient(listOf(AmberGlow, CrimsonAlert))
    else -> Brush.linearGradient(
      listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.05f)),
    )
  }

  var accumulatedSwipeY by remember { mutableFloatStateOf(0f) }

  val shape = RoundedCornerShape(animatedRadius)
  Box(
    modifier = modifier
      .testTag("dynamic_island_pill")
      .width(animatedWidth)
      .height(animatedHeight)
      .shadow(
        elevation = if (presentation == IslandPresentationState.EXPANDED) 18.dp else 8.dp,
        shape = shape,
        ambientColor = accentColor.copy(alpha = 0.35f),
        spotColor = Color.Black,
      )
      .clip(shape)
      .background(OledBlack)
      .border(width = if (coordinatorState.isCalibrationMode) 1.5.dp else 1.dp, brush = rimBrush, shape = shape)
      .then(
        if (coordinatorState.isCalibrationMode) {
          Modifier.pointerInput(Unit) {
            detectDragGestures(
              onDragEnd = { callbacks.onDragCalibrationEnd() },
            ) { change, dragAmount ->
              change.consume()
              callbacks.onDragCalibration(
                dragAmount.x / density,
                dragAmount.y / density,
              )
            }
          }
        } else {
          Modifier
            .combinedClickable(
              onClick = {
                if (settings.hapticFeedbackEnabled) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                callbacks.onTapPill()
              },
              onLongClick = {
                if (settings.hapticFeedbackEnabled) {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                callbacks.onLongPressPill()
              },
            )
            .then(
              if (settings.swipeToDismissEnabled) {
                Modifier.pointerInput(presentation) {
                  detectVerticalDragGestures(
                    onDragStart = { accumulatedSwipeY = 0f },
                    onDragEnd = {
                      if (accumulatedSwipeY < -44f) {
                        callbacks.onSwipeDismiss()
                      }
                      accumulatedSwipeY = 0f
                    },
                  ) { _, dragAmount ->
                    accumulatedSwipeY += dragAmount
                  }
                }
              } else {
                Modifier
              },
            )
        },
      ),
    contentAlignment = Alignment.Center,
  ) {
    AnimatedContent(
      targetState = Triple(presentation, coordinatorState.primaryActivity?.id, coordinatorState.isCalibrationMode),
      transitionSpec = {
        fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
      },
      label = "island_content",
    ) { (state, _, isCalibrating) ->
      when {
        isCalibrating -> CalibrationPillContent(
          cutoutGapDp = settings.cutoutGapDp.dp,
          accentColor = accentColor,
          showSimulatedCameraDot = showSimulatedCameraDot,
        )
        state == IslandPresentationState.IDLE -> IdlePillContent(
          cutoutGapDp = settings.cutoutGapDp.dp,
          showSimulatedCameraDot = showSimulatedCameraDot,
        )
        state == IslandPresentationState.EXPANDED -> ExpandedIslandContent(
          activity = coordinatorState.primaryActivity,
          settings = settings,
          isDeviceLocked = coordinatorState.isDeviceLocked,
          accentColor = accentColor,
          callbacks = callbacks,
          extraTopClearanceDp = if (isOverlayWindow) 22.dp else 0.dp,
        )
        state == IslandPresentationState.MINIMAL -> DualMinimalPillContent(
          primary = coordinatorState.primaryActivity,
          secondary = coordinatorState.secondaryActivity,
          cutoutGapDp = settings.cutoutGapDp.dp,
          accentColor = accentColor,
          showSimulatedCameraDot = showSimulatedCameraDot,
        )
        else -> CompactPillContent(
          activity = coordinatorState.primaryActivity,
          settings = settings,
          isDeviceLocked = coordinatorState.isDeviceLocked,
          accentColor = accentColor,
          showSimulatedCameraDot = showSimulatedCameraDot,
        )
      }
    }
  }
}

private fun expandedHeightFor(
  activity: IslandActivity?,
  extraTopClearanceDp: Dp = 0.dp,
): Dp {
  val base = when (activity) {
    is IslandActivity.MediaActivity -> 178.dp
    is IslandActivity.NotificationActivity -> 152.dp
    is IslandActivity.TimerActivity -> 156.dp
    is IslandActivity.CallActivity -> 136.dp
    is IslandActivity.ChargingActivity -> 134.dp
    is IslandActivity.VolumeActivity -> 124.dp
    is IslandActivity.PreviewTestActivity -> 136.dp
    null -> 112.dp
  }
  return base + extraTopClearanceDp
}

@Composable
private fun CameraCutoutSpacer(
  cutoutGapDp: Dp,
  showSimulatedCameraDot: Boolean,
) {
  Box(
    modifier = Modifier.width(cutoutGapDp.coerceAtLeast(8.dp)),
    contentAlignment = Alignment.Center,
  ) {
    if (showSimulatedCameraDot && cutoutGapDp >= 14.dp) {
      Box(
        modifier = Modifier
          .size(16.dp)
          .clip(CircleShape)
          .background(Color(0xFF0F131C))
          .border(1.dp, Color(0xFF222A3C), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(Color(0xFF1D3557)),
        )
      }
    }
  }
}

@Composable
private fun IdlePillContent(
  cutoutGapDp: Dp,
  showSimulatedCameraDot: Boolean,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Box(
      modifier = Modifier
        .size(6.dp)
        .clip(CircleShape)
        .background(Color.White.copy(alpha = 0.14f)),
    )
    CameraCutoutSpacer(cutoutGapDp, showSimulatedCameraDot)
    Box(
      modifier = Modifier
        .size(6.dp)
        .clip(CircleShape)
        .background(Color.White.copy(alpha = 0.08f)),
    )
  }
}

@Composable
private fun CalibrationPillContent(
  cutoutGapDp: Dp,
  accentColor: Color,
  showSimulatedCameraDot: Boolean,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = "DRAG",
      color = accentColor,
      fontSize = 10.sp,
      fontFamily = JetBrainsMonoFontFamily,
      fontWeight = FontWeight.Bold,
    )
    CameraCutoutSpacer(cutoutGapDp, showSimulatedCameraDot)
    Text(
      text = "ALIGN",
      color = CrispWhite,
      fontSize = 10.sp,
      fontFamily = JetBrainsMonoFontFamily,
      fontWeight = FontWeight.Medium,
    )
  }
}

@Composable
private fun CompactPillContent(
  activity: IslandActivity?,
  settings: IslandSettings,
  isDeviceLocked: Boolean,
  accentColor: Color,
  showSimulatedCameraDot: Boolean,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    when (activity) {
      is IslandActivity.MediaActivity -> {
        if (activity.artwork != null) {
          Image(
            bitmap = activity.artwork.asImageBitmap(),
            contentDescription = "Album art",
            modifier = Modifier
              .size(22.dp)
              .clip(CircleShape),
            contentScale = ContentScale.Crop,
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = "Media playing",
            tint = accentColor,
            modifier = Modifier.size(18.dp),
          )
        }
        CameraCutoutSpacer(settings.cutoutGapDp.dp, showSimulatedCameraDot)
        AudioWaveformBars(isPlaying = activity.isPlaying, color = accentColor)
      }

      is IslandActivity.NotificationActivity -> {
        if (activity.appIcon != null) {
          Image(
            bitmap = activity.appIcon.asImageBitmap(),
            contentDescription = activity.appName,
            modifier = Modifier
              .size(20.dp)
              .clip(CircleShape),
            contentScale = ContentScale.Crop,
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.NotificationsActive,
            contentDescription = "Notification",
            tint = accentColor,
            modifier = Modifier.size(18.dp),
          )
        }
        CameraCutoutSpacer(settings.cutoutGapDp.dp, showSimulatedCameraDot)
        val redact = settings.hideSensitiveOnLockScreen && isDeviceLocked && activity.isSensitive
        Text(
          text = if (redact || !settings.showNotificationPreview) "NEW" else activity.appName.take(6),
          color = CrispWhite,
          fontSize = 11.sp,
          fontFamily = PlusJakartaSansFontFamily,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      is IslandActivity.CallActivity -> {
        val tint = if (activity.isIncoming) AmberGlow else EmeraldPulse
        Icon(
          imageVector = Icons.Rounded.Call,
          contentDescription = "Active call",
          tint = tint,
          modifier = Modifier.size(18.dp),
        )
        CameraCutoutSpacer(settings.cutoutGapDp.dp, showSimulatedCameraDot)
        CallCompactLabel(activity, tint)
      }

      is IslandActivity.ChargingActivity -> {
        Icon(
          imageVector = if (activity.isFull) Icons.Rounded.BatteryChargingFull else Icons.Rounded.Bolt,
          contentDescription = "Charging",
          tint = EmeraldPulse,
          modifier = Modifier.size(18.dp),
        )
        CameraCutoutSpacer(settings.cutoutGapDp.dp, showSimulatedCameraDot)
        Text(
          text = "${activity.percentage}%",
          color = EmeraldPulse,
          fontSize = 12.sp,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
        )
      }

      is IslandActivity.VolumeActivity -> {
        Icon(
          imageVector = if (activity.isMuted) {
            Icons.AutoMirrored.Rounded.VolumeOff
          } else {
            Icons.AutoMirrored.Rounded.VolumeUp
          },
          contentDescription = "Volume",
          tint = if (activity.isMuted) MutedSlate else accentColor,
          modifier = Modifier.size(18.dp),
        )
        CameraCutoutSpacer(settings.cutoutGapDp.dp, showSimulatedCameraDot)
        val pct = (activity.fraction * 100).toInt()
        Text(
          text = if (activity.isMuted) "MUTE" else "$pct%",
          color = CrispWhite,
          fontSize = 11.sp,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
        )
      }

      is IslandActivity.TimerActivity -> {
        val tint = when {
          activity.isCompleted -> AmberGlow
          activity.isRunning -> accentColor
          else -> MutedSlate
        }
        Icon(
          imageVector = Icons.Rounded.Timer,
          contentDescription = "Timer",
          tint = tint,
          modifier = Modifier.size(18.dp),
        )
        CameraCutoutSpacer(settings.cutoutGapDp.dp, showSimulatedCameraDot)
        Text(
          text = formatCompactTimer(activity),
          color = if (activity.isCompleted) AmberGlow else CrispWhite,
          fontSize = 11.sp,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
        )
      }

      is IslandActivity.PreviewTestActivity -> {
        Icon(
          imageVector = Icons.Rounded.GraphicEq,
          contentDescription = "Preview",
          tint = accentColor,
          modifier = Modifier.size(18.dp),
        )
        CameraCutoutSpacer(settings.cutoutGapDp.dp, showSimulatedCameraDot)
        Text(
          text = "LIVE",
          color = accentColor,
          fontSize = 11.sp,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
        )
      }

      null -> IdlePillContent(settings.cutoutGapDp.dp, showSimulatedCameraDot)
    }
  }
}

@Composable
private fun DualMinimalPillContent(
  primary: IslandActivity?,
  secondary: IslandActivity?,
  cutoutGapDp: Dp,
  accentColor: Color,
  showSimulatedCameraDot: Boolean,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    MiniActivityBadge(activity = primary, accentColor = accentColor)
    CameraCutoutSpacer(cutoutGapDp, showSimulatedCameraDot)
    MiniActivityBadge(activity = secondary, accentColor = EmeraldPulse)
  }
}

@Composable
private fun MiniActivityBadge(activity: IslandActivity?, accentColor: Color) {
  when (activity) {
    is IslandActivity.MediaActivity -> Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = accentColor, modifier = Modifier.size(15.dp))
      AudioWaveformBars(isPlaying = activity.isPlaying, color = accentColor, barCount = 3)
    }
    is IslandActivity.TimerActivity -> Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(Icons.Rounded.Timer, contentDescription = null, tint = AmberGlow, modifier = Modifier.size(14.dp))
      Text(
        text = formatCompactTimer(activity),
        color = CrispWhite,
        fontSize = 11.sp,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
      )
    }
    is IslandActivity.CallActivity -> Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(Icons.Rounded.Call, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(14.dp))
      CallCompactLabel(activity, EmeraldPulse)
    }
    else -> Box(
      modifier = Modifier
        .size(8.dp)
        .clip(CircleShape)
        .background(accentColor),
    )
  }
}

@Composable
private fun ExpandedIslandContent(
  activity: IslandActivity?,
  settings: IslandSettings,
  isDeviceLocked: Boolean,
  accentColor: Color,
  callbacks: IslandCallbacks,
  extraTopClearanceDp: Dp = 0.dp,
) {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(
        start = 18.dp,
        end = 18.dp,
        top = 14.dp + extraTopClearanceDp,
        bottom = 14.dp,
      ),
  ) {
    when (activity) {
      is IslandActivity.MediaActivity -> ExpandedMediaCard(activity, accentColor, callbacks)
      is IslandActivity.NotificationActivity -> ExpandedNotificationCard(
        activity = activity,
        showPreview = settings.showNotificationPreview && !(settings.hideSensitiveOnLockScreen && isDeviceLocked && activity.isSensitive),
        accentColor = accentColor,
        callbacks = callbacks,
      )
      is IslandActivity.CallActivity -> ExpandedCallCard(activity, callbacks)
      is IslandActivity.ChargingActivity -> ExpandedChargingCard(activity, accentColor)
      is IslandActivity.VolumeActivity -> ExpandedVolumeCard(activity, accentColor, callbacks)
      is IslandActivity.TimerActivity -> ExpandedTimerCard(activity, accentColor, callbacks)
      is IslandActivity.PreviewTestActivity -> ExpandedPreviewTestCard(activity, accentColor, callbacks)
      null -> Text(
        text = "Pixel Island ready",
        color = MutedSlate,
        fontFamily = PlusJakartaSansFontFamily,
        fontSize = 14.sp,
      )
    }
  }
}

@Composable
private fun ExpandedMediaCard(
  media: IslandActivity.MediaActivity,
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
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (media.artwork != null) {
        Image(
          bitmap = media.artwork.asImageBitmap(),
          contentDescription = media.title,
          modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp)),
          contentScale = ContentScale.Crop,
        )
      } else {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianCardElevated),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = accentColor)
        }
      }

      Column(modifier = Modifier.weight(1f)) {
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
          fontSize = 13.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      AudioWaveformBars(isPlaying = media.isPlaying, color = accentColor, barCount = 4)

      IconButton(
        onClick = callbacks.onOpenMediaApp,
        modifier = Modifier
          .size(36.dp)
          .testTag("island_media_open_app"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
          contentDescription = "Open media app",
          tint = MutedSlate,
          modifier = Modifier.size(18.dp),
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
            text = formatDurationMs(media.durationMs),
            color = MutedSlate,
            fontSize = 10.sp,
            fontFamily = JetBrainsMonoFontFamily,
          )
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = callbacks.onMediaPrevious,
        modifier = Modifier.testTag("island_media_prev"),
      ) {
        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track", tint = CrispWhite)
      }
      Spacer(Modifier.width(12.dp))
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
      Spacer(Modifier.width(12.dp))
      IconButton(
        onClick = callbacks.onMediaNext,
        modifier = Modifier.testTag("island_media_next"),
      ) {
        Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", tint = CrispWhite)
      }
    }
  }
}

@Composable
private fun ExpandedNotificationCard(
  activity: IslandActivity.NotificationActivity,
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
        Text(
          text = activity.appName.uppercase(Locale.getDefault()),
          color = accentColor,
          fontSize = 10.sp,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = if (showPreview) activity.title else "Sensitive notification",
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
  accentColor: Color,
) {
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
            .background(EmeraldPulse.copy(alpha = 0.18f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (charging.isFull) Icons.Rounded.BatteryChargingFull else Icons.Rounded.Bolt,
            contentDescription = null,
            tint = EmeraldPulse,
          )
        }
        Column {
          Text(
            text = if (charging.isFull) "Fully Charged" else charging.sourceLabel,
            color = CrispWhite,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
          )
          val wattText = charging.wattsEstimate?.let {
            String.format(Locale.US, "%.1f W estimated", it)
          } ?: "Battery Monitor"
          Text(
            text = wattText,
            color = MutedSlate,
            fontSize = 12.sp,
            fontFamily = PlusJakartaSansFontFamily,
          )
        }
      }

      Text(
        text = "${charging.percentage}%",
        color = EmeraldPulse,
        fontSize = 24.sp,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
      )
    }

    LinearProgressIndicator(
      progress = { (charging.percentage / 100f).coerceIn(0f, 1f) },
      color = EmeraldPulse,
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

      Text(
        text = if (volume.isMuted) "MUTED" else "${(volume.fraction * 100).toInt()}%",
        color = if (volume.isMuted) MutedSlate else accentColor,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
      )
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
          Text(
            text = timer.label,
            color = CrispWhite,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
          )
          Text(
            text = when {
              timer.isCompleted -> "Complete"
              timer.mode == TimerMode.STOPWATCH -> "Stopwatch (${timer.lapsMs.size} laps)"
              timer.isRunning -> "Countdown running"
              else -> "Paused"
            },
            color = tint,
            fontSize = 11.sp,
            fontFamily = PlusJakartaSansFontFamily,
          )
        }
      }

      Text(
        text = formatExpandedTimer(timer),
        color = if (timer.isCompleted) AmberGlow else CrispWhite,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
      )
    }

    if (timer.mode == TimerMode.COUNTDOWN && timer.totalMs > 0L) {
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
private fun AudioWaveformBars(
  isPlaying: Boolean,
  color: Color,
  barCount: Int = 4,
) {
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
      val heightFraction = if (isPlaying) {
        val offset = ((phase + index * 0.28f) % 1f)
        0.35f + (kotlin.math.sin(offset * Math.PI).toFloat() * 0.65f)
      } else {
        0.3f
      }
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
private fun CallCompactLabel(call: IslandActivity.CallActivity, color: Color) {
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
