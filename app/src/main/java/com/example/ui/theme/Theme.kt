package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.pixelisland.model.AppThemeMode
import com.example.pixelisland.model.IslandAccentPreset

val PixelIslandShapes = Shapes(
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(18.dp),
  large = RoundedCornerShape(24.dp),
  extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun resolveAccentColor(preset: IslandAccentPreset): Color {
  return when (preset) {
    IslandAccentPreset.DYNAMIC -> MaterialTheme.colorScheme.primary
    IslandAccentPreset.PIXEL_BLUE -> PixelBlue
    IslandAccentPreset.EMERALD -> EmeraldPulse
    IslandAccentPreset.AMBER -> AmberGlow
    IslandAccentPreset.VIOLET -> VioletAura
    IslandAccentPreset.PURE_WHITE -> CrispWhite
  }
}

@Composable
fun PixelIslandTheme(
  themeMode: AppThemeMode = AppThemeMode.OLED_DARK,
  accentPreset: IslandAccentPreset = IslandAccentPreset.PIXEL_BLUE,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val useDark = when (themeMode) {
    AppThemeMode.OLED_DARK -> true
    AppThemeMode.LIGHT -> false
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
  }

  val accent = when (accentPreset) {
    IslandAccentPreset.DYNAMIC -> {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dyn = if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dyn.primary
      } else {
        PixelBlue
      }
    }
    IslandAccentPreset.PIXEL_BLUE -> PixelBlue
    IslandAccentPreset.EMERALD -> EmeraldPulse
    IslandAccentPreset.AMBER -> AmberGlow
    IslandAccentPreset.VIOLET -> VioletAura
    IslandAccentPreset.PURE_WHITE -> if (useDark) CrispWhite else PixelBlue
  }

  val colorScheme = if (useDark) {
    darkColorScheme(
      primary = accent,
      onPrimary = if (accent == CrispWhite) OledBlack else CrispWhite,
      primaryContainer = ObsidianCardElevated,
      onPrimaryContainer = CrispWhite,
      secondary = CyanSpark,
      onSecondary = OledBlack,
      secondaryContainer = ObsidianCard,
      onSecondaryContainer = CrispWhite,
      tertiary = EmeraldPulse,
      background = ObsidianBg,
      onBackground = CrispWhite,
      surface = ObsidianSurface,
      onSurface = CrispWhite,
      surfaceVariant = ObsidianCard,
      onSurfaceVariant = MutedSlate,
      outline = ObsidianOutline,
      error = CrimsonAlert,
      onError = CrispWhite,
    )
  } else {
    lightColorScheme(
      primary = accent,
      onPrimary = Color.White,
      primaryContainer = LightCard,
      onPrimaryContainer = LightOnBg,
      secondary = VioletAura,
      onSecondary = Color.White,
      secondaryContainer = LightCard,
      onSecondaryContainer = LightOnBg,
      tertiary = EmeraldPulse,
      background = LightBg,
      onBackground = LightOnBg,
      surface = LightSurface,
      onSurface = LightOnBg,
      surfaceVariant = LightCard,
      onSurfaceVariant = LightOnSurfaceMuted,
      outline = LightOutline,
      error = CrimsonAlert,
      onError = Color.White,
    )
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = PixelIslandTypography,
    shapes = PixelIslandShapes,
    content = content,
  )
}
