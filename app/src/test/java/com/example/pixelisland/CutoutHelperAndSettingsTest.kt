package com.example.pixelisland

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import com.example.pixelisland.data.SettingsRepository
import com.example.pixelisland.model.AnimationSpeedPreset
import com.example.pixelisland.model.CutoutMetrics
import com.example.pixelisland.model.IslandAccentPreset
import com.example.pixelisland.model.IslandSettings
import com.example.pixelisland.system.CutoutHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CutoutHelperAndSettingsTest {

  @Test
  fun `cutout helper clamps horizontal and vertical offsets safely inside screen bounds`() {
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

    // halfScreen (206) - halfIsland (172) - edgePadding (10) = 24dp max shift -> 72px
    assertTrue(xPx <= (24f * density).toInt() + 1)
    assertTrue(yPx <= (cutout.screenHeightDp * 0.25f * density).toInt() + 1)
  }

  @Test
  fun `settings repository persists bounded dimensions, blocked packages, and resets cleanly`() =
    runTest {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val testScope = TestScope(UnconfinedTestDispatcher() + Job())
      val ds = PreferenceDataStoreFactory.create(
        scope = testScope,
        produceFile = { context.preferencesDataStoreFile("test_pixel_island_${System.nanoTime()}") },
      )
      val repo = SettingsRepository(ds)

      repo.updateSettings {
        it.copy(
          onboardingCompleted = true,
          compactWidthDp = 999f, // should clamp to MAX_COMPACT_WIDTH_DP
          accentPreset = IslandAccentPreset.EMERALD,
          animationSpeed = AnimationSpeedPreset.SNAPPY,
        )
      }
      repo.toggleBlockedPackage("com.example.spam")

      val saved = repo.settingsFlow.first()
      assertTrue(saved.onboardingCompleted)
      assertEquals(IslandSettings.MAX_COMPACT_WIDTH_DP, saved.compactWidthDp)
      assertEquals(IslandAccentPreset.EMERALD, saved.accentPreset)
      assertEquals(AnimationSpeedPreset.SNAPPY, saved.animationSpeed)
      assertTrue(saved.blockedPackages.contains("com.example.spam"))

      repo.resetToDefaults(keepOnboarding = true)
      val reset = repo.settingsFlow.first()
      assertTrue(reset.onboardingCompleted)
      assertEquals(IslandSettings().compactWidthDp, reset.compactWidthDp)
      assertFalse(reset.blockedPackages.contains("com.example.spam"))
    }
}
