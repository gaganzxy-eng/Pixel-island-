package com.example.pixelisland.system

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.view.DisplayCutout
import android.view.WindowInsets
import android.view.WindowManager
import com.example.pixelisland.model.CutoutMetrics
import com.example.pixelisland.model.IslandSettings
import kotlin.math.roundToInt

object CutoutHelper {

  fun readCutoutMetrics(context: Context, cutoutFromInsets: DisplayCutout? = null): CutoutMetrics {
    val resources = context.resources
    val density = resources.displayMetrics.density.coerceAtLeast(1f)
    val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val (widthPx, heightPx, cutout) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val wm = context.getSystemService(WindowManager::class.java)
      val metrics = wm?.currentWindowMetrics
      val bounds = metrics?.bounds
      val windowCutout = cutoutFromInsets
        ?: metrics?.windowInsets?.displayCutout
      Triple(
        bounds?.width() ?: resources.displayMetrics.widthPixels,
        bounds?.height() ?: resources.displayMetrics.heightPixels,
        windowCutout,
      )
    } else {
      Triple(
        resources.displayMetrics.widthPixels,
        resources.displayMetrics.heightPixels,
        cutoutFromInsets,
      )
    }

    val screenWidthDp = widthPx / density
    val screenHeightDp = heightPx / density

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && cutout != null) {
      val rect = cutout.boundingRects.firstOrNull()
      if (rect != null && rect.width() > 0 && rect.height() > 0) {
        val cutoutCenterX = rect.exactCenterX() / widthPx.toFloat().coerceAtLeast(1f)
        return CutoutMetrics(
          hasCutout = true,
          cutoutWidthDp = (rect.width() / density).coerceIn(16f, 48f),
          cutoutHeightDp = (rect.height() / density).coerceIn(16f, 48f),
          cutoutTopDp = (rect.top / density).coerceIn(0f, 36f),
          cutoutCenterFractionX = cutoutCenterX.coerceIn(0.1f, 0.9f),
          screenWidthDp = screenWidthDp,
          screenHeightDp = screenHeightDp,
          isLandscape = isLandscape,
        )
      }
    }

    // Pixel 10 fallback geometry (centered punch-hole in status bar)
    return CutoutMetrics(
      hasCutout = true,
      cutoutWidthDp = 24f,
      cutoutHeightDp = 24f,
      cutoutTopDp = 10f,
      cutoutCenterFractionX = 0.5f,
      screenWidthDp = screenWidthDp,
      screenHeightDp = screenHeightDp,
      isLandscape = isLandscape,
    )
  }

  /**
   * Computes edge-safe WindowManager (x, y) pixel coordinates relative to TOP | CENTER_HORIZONTAL
   * so the island never clips off screen edges or covers bottom/side system gestures.
   */
  fun computeSafeWindowOffsetPx(
    settings: IslandSettings,
    cutout: CutoutMetrics,
    islandWidthDp: Float,
    density: Float,
  ): Pair<Int, Int> {
    val halfScreenDp = cutout.screenWidthDp / 2f
    val halfIslandDp = islandWidthDp / 2f
    val edgePaddingDp = 10f
    val maxHorizontalShiftDp = (halfScreenDp - halfIslandDp - edgePaddingDp).coerceAtLeast(0f)

    // Align horizontally around detected cutout center when in portrait, or center in landscape
    val cutoutCenterDeltaDp = if (!cutout.isLandscape) {
      (cutout.cutoutCenterFractionX - 0.5f) * cutout.screenWidthDp
    } else {
      0f
    }

    val desiredXdp = (cutoutCenterDeltaDp + settings.offsetXdp)
      .coerceIn(-maxHorizontalShiftDp, maxHorizontalShiftDp)

    val maxVerticalDp = (cutout.screenHeightDp * 0.25f).coerceAtLeast(48f)
    val baseTopDp = settings.topMarginDp + settings.offsetYdp
    val safeYdp = baseTopDp.coerceIn(2f, maxVerticalDp)

    return Pair((desiredXdp * density).roundToInt(), (safeYdp * density).roundToInt())
  }
}
