package com.example.pixelisland.system

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.view.DisplayCutout
import android.view.WindowManager
import com.example.pixelisland.model.CutoutMetrics
import com.example.pixelisland.model.IslandSettings
import kotlin.math.abs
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
        ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          @Suppress("DEPRECATION")
          wm?.defaultDisplay?.cutout
        } else {
          null
        }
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
        val rawCenter = rect.exactCenterX() / widthPx.toFloat().coerceAtLeast(1f)
        // Snap near-center Pixel punch-hole cutouts cleanly to 0.5f so tiny inset jitter doesn't shift the pill
        val normalizedCenter = if (abs(rawCenter - 0.5f) < 0.08f) 0.5f else rawCenter.coerceIn(0.15f, 0.85f)
        return CutoutMetrics(
          hasCutout = true,
          cutoutWidthDp = (rect.width() / density).coerceIn(16f, 48f),
          cutoutHeightDp = (rect.height() / density).coerceIn(16f, 48f),
          cutoutTopDp = (rect.top / density).coerceIn(0f, 36f),
          cutoutCenterFractionX = normalizedCenter,
          screenWidthDp = screenWidthDp,
          screenHeightDp = screenHeightDp,
          isLandscape = isLandscape,
        )
      }
    }

    return CutoutMetrics(
      hasCutout = true,
      cutoutWidthDp = 24f,
      cutoutHeightDp = 24f,
      cutoutTopDp = 8f,
      cutoutCenterFractionX = 0.5f,
      screenWidthDp = screenWidthDp,
      screenHeightDp = screenHeightDp,
      isLandscape = isLandscape,
    )
  }

  /**
   * Computes edge-safe WindowManager (x, y) pixel coordinates relative to TOP | CENTER_HORIZONTAL
   * so the island stays centered around the camera cutout and never clips off screen edges.
   */
  fun computeSafeWindowOffsetPx(
    settings: IslandSettings,
    cutout: CutoutMetrics,
    islandWidthDp: Float,
    density: Float,
  ): Pair<Int, Int> {
    val halfScreenDp = cutout.screenWidthDp / 2f
    val halfIslandDp = islandWidthDp / 2f
    val edgePaddingDp = 8f
    val maxHorizontalShiftDp = (halfScreenDp - halfIslandDp - edgePaddingDp).coerceAtLeast(0f)

    val cutoutCenterDeltaDp = if (!cutout.isLandscape) {
      (cutout.cutoutCenterFractionX - 0.5f) * cutout.screenWidthDp
    } else {
      0f
    }

    val desiredXdp = (cutoutCenterDeltaDp + settings.offsetXdp)
      .coerceIn(-maxHorizontalShiftDp, maxHorizontalShiftDp)

    val maxVerticalDp = (cutout.screenHeightDp * 0.25f).coerceAtLeast(48f)
    val safeYdp = settings.offsetYdp.coerceIn(0f, maxVerticalDp)

    return Pair((desiredXdp * density).roundToInt(), (safeYdp * density).roundToInt())
  }
}
