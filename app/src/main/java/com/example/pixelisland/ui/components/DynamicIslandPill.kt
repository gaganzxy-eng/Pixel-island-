package com.example.pixelisland.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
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
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.OledBlack
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.VioletAura
import com.example.ui.theme.resolveAccentColor
import kotlin.math.abs

data class IslandCallbacks(
  val onTapPill: () -> Unit = {},
  val onLongPressPill: () -> Unit = {},
  val onSwipeDismiss: () -> Unit = {},
  val onSwipeNextActivity: () -> Unit = {},
  val onSwipePreviousActivity: () -> Unit = {},
  val onPromoteSecondaryActivity: () -> Unit = {},
  val onCollapse: () -> Unit = {},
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
  val onCycleTimer: (Boolean) -> Unit = {},
  val onToggleTorch: () -> Unit = {},
  val onTurnOffTorch: () -> Unit = {},
  val onCycleRinger: () -> Unit = {},
  val onStartQuickTimer: (Int) -> Unit = {},
  val onStartStopwatch: () -> Unit = {},
  val onTriggerVolume: () -> Unit = {},
  val onOpenApp: () -> Unit = {},
)

@Composable
fun DynamicIslandPill(
  coordinatorState: IslandCoordinatorState,
  settings: IslandSettings,
  callbacks: IslandCallbacks,
  modifier: Modifier = Modifier,
  showSimulatedCameraDot: Boolean = false,
  isOverlayWindow: Boolean = false,
  isTorchOn: Boolean = false,
  ringerModeLabel: String = "Sound",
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
    IslandPresentationState.IDLE -> (settings.compactWidthDp * 0.72f).coerceAtLeast(100f).dp
    IslandPresentationState.COMPACT -> settings.compactWidthDp.dp
    IslandPresentationState.MINIMAL -> (settings.compactWidthDp + 34f).coerceAtMost(264f).dp
    IslandPresentationState.EXPANDED -> settings.expandedWidthDp.dp
  }

  val targetHeight = when (presentation) {
    IslandPresentationState.HIDDEN -> 0.dp
    IslandPresentationState.IDLE -> settings.compactHeightDp.coerceIn(30f, 36f).dp
    IslandPresentationState.COMPACT,
    IslandPresentationState.MINIMAL,
    -> settings.compactHeightDp.dp
    IslandPresentationState.EXPANDED -> expandedHeightFor(
      activity = coordinatorState.primaryActivity,
      extraTopClearanceDp = if (isOverlayWindow) 24.dp else 0.dp,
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
    (coordinatorState.primaryActivity as? IslandActivity.ChargingActivity)?.isLowBattery == true ->
      Brush.linearGradient(listOf(AmberGlow, CrimsonAlert))
    coordinatorState.primaryActivity is IslandActivity.ChargingActivity ->
      Brush.linearGradient(listOf(EmeraldPulse.copy(alpha = 0.65f), accentColor.copy(alpha = 0.3f)))
    coordinatorState.primaryActivity is IslandActivity.TorchActivity ->
      Brush.linearGradient(listOf(AmberGlow.copy(alpha = 0.75f), AmberGlow.copy(alpha = 0.25f)))
    (coordinatorState.primaryActivity as? IslandActivity.TimerActivity)?.isCompleted == true ->
      Brush.linearGradient(listOf(AmberGlow, CrimsonAlert))
    else -> Brush.linearGradient(
      listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.06f)),
    )
  }

  val shape = RoundedCornerShape(animatedRadius)
  val isExpanded = presentation == IslandPresentationState.EXPANDED
  val hitBottomPadding = if (isOverlayWindow && !isExpanded) 20.dp else 0.dp
  val hitHorizontalPadding = if (isOverlayWindow && !isExpanded) 8.dp else 0.dp

  val gestureModifier = if (coordinatorState.isCalibrationMode) {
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
    Modifier.pointerInput(
      settings.swipeToDismissEnabled,
      settings.hapticFeedbackEnabled,
    ) {
      val touchSlop = viewConfiguration.touchSlop
      val tapSlop = maxOf(touchSlop, 22.dp.toPx())
      val swipeThresholdPx = 36.dp.toPx()
      val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis.coerceAtLeast(420L)

      awaitEachGesture {
        val down = awaitFirstDown(
          requireUnconsumed = false,
          pass = PointerEventPass.Final,
        )
        var totalDx = 0f
        var totalDy = 0f
        var lastPos = down.position
        var consumedByChild = down.isConsumed
        var longPressTriggered = false
        val downTimeMs = System.currentTimeMillis()

        while (true) {
          val elapsed = System.currentTimeMillis() - downTimeMs
          val remainingMs = (longPressTimeoutMs - elapsed).coerceAtLeast(1L)
          val event = if (!longPressTriggered && !consumedByChild) {
            withTimeoutOrNull(remainingMs) {
              awaitPointerEvent(PointerEventPass.Final)
            }
          } else {
            awaitPointerEvent(PointerEventPass.Final)
          }

          if (event == null) {
            if (!consumedByChild && abs(totalDx) <= tapSlop && abs(totalDy) <= tapSlop) {
              longPressTriggered = true
              if (settings.hapticFeedbackEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              }
              callbacks.onLongPressPill()
            }
            continue
          }

          val change = event.changes.firstOrNull { it.id == down.id } ?: break
          if (change.isConsumed) {
            consumedByChild = true
          }
          totalDx += change.position.x - lastPos.x
          totalDy += change.position.y - lastPos.y
          lastPos = change.position

          if (!change.pressed) {
            break
          }
        }

        if (!longPressTriggered && !consumedByChild) {
          if (abs(totalDx) <= tapSlop && abs(totalDy) <= tapSlop) {
            if (settings.hapticFeedbackEnabled) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            callbacks.onTapPill()
          } else if (abs(totalDx) > swipeThresholdPx && abs(totalDx) > abs(totalDy)) {
            if (totalDx < 0f) {
              callbacks.onSwipeNextActivity()
            } else {
              callbacks.onSwipePreviousActivity()
            }
          } else if (settings.swipeToDismissEnabled && totalDy < -swipeThresholdPx && abs(totalDy) >= abs(totalDx)) {
            callbacks.onSwipeDismiss()
          }
        }
      }
    }
  }

  Box(
    modifier = modifier
      .then(gestureModifier)
      .padding(
        start = hitHorizontalPadding,
        end = hitHorizontalPadding,
        top = 0.dp,
        bottom = hitBottomPadding,
      ),
    contentAlignment = Alignment.TopCenter,
  ) {
    Box(
      modifier = Modifier
        .testTag("dynamic_island_pill")
        .width(animatedWidth)
        .height(animatedHeight)
        .shadow(
          elevation = if (isExpanded) 18.dp else 8.dp,
          shape = shape,
          ambientColor = accentColor.copy(alpha = 0.35f),
          spotColor = Color.Black,
        )
        .clip(shape)
        .background(OledBlack)
        .border(
          width = if (coordinatorState.isCalibrationMode) 1.5.dp else 1.dp,
          brush = rimBrush,
          shape = shape,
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
          coordinatorState = coordinatorState,
          settings = settings,
          isTorchOn = isTorchOn,
          ringerModeLabel = ringerModeLabel,
          accentColor = accentColor,
          callbacks = callbacks,
          extraTopClearanceDp = if (isOverlayWindow) 24.dp else 0.dp,
        )
        state == IslandPresentationState.MINIMAL -> DualMinimalPillContent(
          primary = coordinatorState.primaryActivity,
          secondary = coordinatorState.secondaryActivity,
          cutoutGapDp = settings.cutoutGapDp.dp,
          accentColor = accentColor,
          showSimulatedCameraDot = showSimulatedCameraDot,
          onTapSecondary = callbacks.onPromoteSecondaryActivity,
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
}

private fun expandedHeightFor(
  activity: IslandActivity?,
  extraTopClearanceDp: Dp = 0.dp,
): Dp {
  val base = when (activity) {
    is IslandActivity.MediaActivity -> 196.dp
    is IslandActivity.NotificationActivity ->
      if (activity.progressMax != null) 172.dp else 156.dp
    is IslandActivity.TimerActivity -> 164.dp
    is IslandActivity.CallActivity -> 140.dp
    is IslandActivity.ChargingActivity -> 140.dp
    is IslandActivity.VolumeActivity -> 128.dp
    is IslandActivity.TorchActivity -> 134.dp
    is IslandActivity.PreviewTestActivity -> 136.dp
    null -> 174.dp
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
        .background(Color.White.copy(alpha = 0.16f)),
    )
    CameraCutoutSpacer(cutoutGapDp, showSimulatedCameraDot)
    Box(
      modifier = Modifier
        .size(6.dp)
        .clip(CircleShape)
        .background(Color.White.copy(alpha = 0.1f)),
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
        val p = activity.progress
        val pMax = activity.progressMax
        val label = when {
          p != null && pMax != null && pMax > 0 -> "${((p.toFloat() / pMax) * 100).toInt()}%"
          redact || !settings.showNotificationPreview -> "NEW"
          else -> activity.appName.take(6)
        }
        Text(
          text = label,
          color = CrispWhite,
          fontSize = 11.sp,
          fontFamily = if (pMax != null) JetBrainsMonoFontFamily else PlusJakartaSansFontFamily,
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
        val tint = when {
          activity.isLowBattery -> AmberGlow
          activity.isDisconnected -> MutedSlate
          else -> EmeraldPulse
        }
        val icon = when {
          activity.isLowBattery -> Icons.Rounded.BatteryAlert
          activity.isFull -> Icons.Rounded.BatteryChargingFull
          else -> Icons.Rounded.Bolt
        }
        Icon(
          imageVector = icon,
          contentDescription = "Charging",
          tint = tint,
          modifier = Modifier.size(18.dp),
        )
        CameraCutoutSpacer(settings.cutoutGapDp.dp, showSimulatedCameraDot)
        Text(
          text = "${activity.percentage}%",
          color = tint,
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

      is IslandActivity.TorchActivity -> {
        Icon(
          imageVector = Icons.Rounded.FlashlightOn,
          contentDescription = "Flashlight on",
          tint = AmberGlow,
          modifier = Modifier.size(18.dp),
        )
        CameraCutoutSpacer(settings.cutoutGapDp.dp, showSimulatedCameraDot)
        Text(
          text = "TORCH",
          color = AmberGlow,
          fontSize = 10.sp,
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
  onTapSecondary: () -> Unit,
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
    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(10.dp))
        .clickable(onClick = onTapSecondary)
        .testTag("secondary_activity_badge"),
    ) {
      MiniActivityBadge(activity = secondary, accentColor = EmeraldPulse)
    }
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
    is IslandActivity.ChargingActivity -> Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Icon(Icons.Rounded.Bolt, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(14.dp))
      Text(
        text = "${activity.percentage}%",
        color = EmeraldPulse,
        fontSize = 10.sp,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
      )
    }
    is IslandActivity.NotificationActivity -> Icon(
      Icons.Rounded.NotificationsActive,
      contentDescription = null,
      tint = accentColor,
      modifier = Modifier.size(14.dp),
    )
    is IslandActivity.TorchActivity -> Icon(
      Icons.Rounded.FlashlightOn,
      contentDescription = null,
      tint = AmberGlow,
      modifier = Modifier.size(14.dp),
    )
    else -> Box(
      modifier = Modifier
        .size(8.dp)
        .clip(CircleShape)
        .background(accentColor),
    )
  }
}
