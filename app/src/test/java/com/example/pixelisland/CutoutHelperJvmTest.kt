package com.example.pixelisland

import com.example.pixelisland.model.CutoutMetrics
import com.example.pixelisland.model.IslandActivity
import com.example.pixelisland.model.IslandSettings
import com.example.pixelisland.model.TimerMode
import com.example.pixelisland.system.CutoutHelper
import com.example.pixelisland.ui.components.formatCompactTimer
import com.example.pixelisland.ui.components.formatDurationMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CutoutHelperJvmTest {

  @Test
  fun `cutout helper clamps horizontal and vertical offsets safely inside Pixel 10 bounds`() {
    val cutout = CutoutMetrics(
      hasCutout = true,
      cutoutWidthDp = 24f,
      cutoutHeightDp = 24f,
      cutoutTopDp = 10f,
      cutoutCenterFractionX = 0.5f,
      screenWidthDp = 412f,
      screenHeightDp = 915f,
      isLandscape = false,
    )
    val extremeSettings = IslandSettings(
      offsetXdp = 500f,
      offsetYdp = 500f,
      topMarginDp = 40f,
    )
    val density = 3f
    val (xPx, yPx) = CutoutHelper.computeSafeWindowOffsetPx(
      settings = extremeSettings,
      cutout = cutout,
      islandWidthDp = 344f,
      density = density,
    )

    assertTrue(xPx <= (26f * density).toInt() + 1)
    assertTrue(yPx <= (cutout.screenHeightDp * 0.25f * density).toInt() + 1)
  }

  @Test
  fun `cutout helper respects off-center cutout fraction in portrait and centers in landscape`() {
    val leftCutout = CutoutMetrics(
      hasCutout = true,
      cutoutCenterFractionX = 0.25f,
      screenWidthDp = 400f,
      screenHeightDp = 900f,
      isLandscape = false,
    )
    val (portraitX, _) = CutoutHelper.computeSafeWindowOffsetPx(
      settings = IslandSettings(offsetXdp = 0f),
      cutout = leftCutout,
      islandWidthDp = 160f,
      density = 2f,
    )
    assertTrue(portraitX < 0)

    val landscapeCutout = leftCutout.copy(isLandscape = true)
    val (landscapeX, _) = CutoutHelper.computeSafeWindowOffsetPx(
      settings = IslandSettings(offsetXdp = 0f),
      cutout = landscapeCutout,
      islandWidthDp = 160f,
      density = 2f,
    )
    assertEquals(0, landscapeX)
  }

  @Test
  fun `timer and duration formatting produces crisp tabular timestamps`() {
    assertEquals("05:00", formatDurationMs(300_000L))
    assertEquals("1:01:05", formatDurationMs(3_665_000L))

    val activeTimer = IslandActivity.TimerActivity(
      label = "Focus",
      mode = TimerMode.COUNTDOWN,
      remainingMs = 90_000L,
      totalMs = 180_000L,
      elapsedMs = 90_000L,
      isRunning = true,
      isCompleted = false,
    )
    assertEquals("01:30", formatCompactTimer(activeTimer))
    assertEquals(0.5f, activeTimer.progressFraction, 0.001f)

    val doneTimer = activeTimer.copy(remainingMs = 0L, isRunning = false, isCompleted = true)
    assertEquals("DONE", formatCompactTimer(doneTimer))
  }
}
