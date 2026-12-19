package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.model.AppColorSchemePreset
import com.example.model.AppLanguage
import com.example.model.AppearanceSettings
import com.example.model.WeatherColorThemePreset

data class DashPalette(
  val background: Color,
  val surface: Color,
  val surfaceElevated: Color,
  val surfaceBorder: Color,
  val accent: Color,
  val accentBright: Color,
  val accentContainer: Color,
  val textPrimary: Color = DashTextPrimary,
  val textSecondary: Color = DashTextSecondary,
  val textMuted: Color = DashTextMuted,
  val isLight: Boolean = false,
  val onAccent: Color = Color.White,
  val statusSuccess: Color = LiveEmerald,
  val statusWarning: Color = TempAmber,
  val statusDanger: Color = OfflineRed,
  val statusInfo: Color = RainCyan,
)

data class WeatherGraphPalette(
  val chartBackground: Color,
  val tempWarm: Color,
  val tempHot: Color,
  val tempColdTop: Color,
  val tempColdBottom: Color,
  val rainBar: Color,
  val snowBar: Color,
  val pressureLine: Color,
)

private val CobaltDashPalette =
  DashPalette(
    background = Color(0xFF070B12),
    surface = Color(0xFF0F172A),
    surfaceElevated = Color(0xFF16213A),
    surfaceBorder = Color(0xFF243454),
    accent = Color(0xFF2563EB),
    accentBright = Color(0xFF3B82F6),
    accentContainer = Color(0xFF1E3A8A),
  )

private val EmeraldDashPalette =
  DashPalette(
    background = Color(0xFF050D0B),
    surface = Color(0xFF0C1D18),
    surfaceElevated = Color(0xFF132D25),
    surfaceBorder = Color(0xFF204A3D),
    accent = Color(0xFF059669),
    accentBright = Color(0xFF10B981),
    accentContainer = Color(0xFF064E3B),
  )

private val AmberDashPalette =
  DashPalette(
    background = Color(0xFF0F0B06),
    surface = Color(0xFF1C160E),
    surfaceElevated = Color(0xFF2B2114),
    surfaceBorder = Color(0xFF473620),
    accent = Color(0xFFD97706),
    accentBright = Color(0xFFF59E0B),
    accentContainer = Color(0xFF78350F),
  )

private val VioletDashPalette =
  DashPalette(
    background = Color(0xFF090712),
    surface = Color(0xFF141026),
    surfaceElevated = Color(0xFF1F183B),
    surfaceBorder = Color(0xFF342961),
    accent = Color(0xFF7C3AED),
    accentBright = Color(0xFF8B5CF6),
    accentContainer = Color(0xFF4C1D95),
  )

private val PureOledDashPalette =
  DashPalette(
    background = Color(0xFF000000),
    surface = Color(0xFF0A0D14),
    surfaceElevated = Color(0xFF141926),
    surfaceBorder = Color(0xFF253047),
    accent = Color(0xFF0284C7),
    accentBright = Color(0xFF38BDF8),
    accentContainer = Color(0xFF0C4A6E),
  )

private val WarmBeigeLightDashPalette =
  DashPalette(
    background = Color(0xFFF2EAE0),
    surface = Color(0xFFFFFBF5),
    surfaceElevated = Color(0xFFE9DDCE),
    surfaceBorder = Color(0xFFC5B197),
    accent = Color(0xFF8B5E34),
    accentBright = Color(0xFF6B421D),
    accentContainer = Color(0xFFE0CEB6),
    textPrimary = Color(0xFF221811),
    textSecondary = Color(0xFF544234),
    textMuted = Color(0xFF766252),
    isLight = true,
    onAccent = Color(0xFFFFFBF5),
    statusSuccess = Color(0xFF047857),
    statusWarning = Color(0xFFB45309),
    statusDanger = Color(0xFFB91C1C),
    statusInfo = Color(0xFF0369A1),
  )

private val CreamCoffeeLightDashPalette =
  DashPalette(
    background = Color(0xFFFAF8F5),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF1ECE4),
    surfaceBorder = Color(0xFFD5C8B8),
    accent = Color(0xFF8B5E34),
    accentBright = Color(0xFF6B421D),
    accentContainer = Color(0xFFEFE3D4),
    textPrimary = Color(0xFF1A1410),
    textSecondary = Color(0xFF4F4035),
    textMuted = Color(0xFF756558),
    isLight = true,
    onAccent = Color(0xFFFFFFFF),
    statusSuccess = Color(0xFF047857),
    statusWarning = Color(0xFFB45309),
    statusDanger = Color(0xFFB91C1C),
    statusInfo = Color(0xFF0369A1),
  )

private val WarmBrownLightDashPalette =
  DashPalette(
    background = Color(0xFFDCC7AE),
    surface = Color(0xFFEBDCCB),
    surfaceElevated = Color(0xFFD1B798),
    surfaceBorder = Color(0xFF9F7E5B),
    accent = Color(0xFF5B3618),
    accentBright = Color(0xFF44260D),
    accentContainer = Color(0xFFC7A885),
    textPrimary = Color(0xFF1C1008),
    textSecondary = Color(0xFF432C1C),
    textMuted = Color(0xFF614530),
    isLight = true,
    onAccent = Color(0xFFFFFFFF),
    statusSuccess = Color(0xFF065F46),
    statusWarning = Color(0xFF9A3412),
    statusDanger = Color(0xFF991B1B),
    statusInfo = Color(0xFF075985),
  )

private val ClassicWeatherPalette =
  WeatherGraphPalette(
    chartBackground = Color(0xFF0A101E),
    tempWarm = TempAmber,
    tempHot = TempWarm,
    tempColdTop = MenuBlueBright,
    tempColdBottom = RainCyan,
    rainBar = RainCyan,
    snowBar = SnowIce,
    pressureLine = PressureViolet,
  )

private val NeonWeatherPalette =
  WeatherGraphPalette(
    chartBackground = Color(0xFF070C17),
    tempWarm = Color(0xFFFACC15),
    tempHot = Color(0xFFFB7185),
    tempColdTop = Color(0xFF22D3EE),
    tempColdBottom = Color(0xFF38BDF8),
    rainBar = Color(0xFF06B6D4),
    snowBar = Color(0xFFF0F9FF),
    pressureLine = Color(0xFFC084FC),
  )

private val IceWeatherPalette =
  WeatherGraphPalette(
    chartBackground = Color(0xFF08101C),
    tempWarm = Color(0xFFBAE6FD),
    tempHot = Color(0xFFFDE68A),
    tempColdTop = Color(0xFF38BDF8),
    tempColdBottom = Color(0xFF2563EB),
    rainBar = Color(0xFF7DD3FC),
    snowBar = Color(0xFFFFFFFF),
    pressureLine = Color(0xFF818CF8),
  )

private val AutumnWeatherPalette =
  WeatherGraphPalette(
    chartBackground = Color(0xFF110D0A),
    tempWarm = Color(0xFFFB923C),
    tempHot = Color(0xFFEF4444),
    tempColdTop = Color(0xFF60A5FA),
    tempColdBottom = Color(0xFF38BDF8),
    rainBar = Color(0xFF2DD4BF),
    snowBar = Color(0xFFE2E8F0),
    pressureLine = Color(0xFFF472B6),
  )

private val WarmEarthDarkWeatherPalette =
  WeatherGraphPalette(
    chartBackground = Color(0xFF140F0A),
    tempWarm = Color(0xFFF59E0B),
    tempHot = Color(0xFFEF4444),
    tempColdTop = Color(0xFF38BDF8),
    tempColdBottom = Color(0xFF2563EB),
    rainBar = Color(0xFF38BDF8),
    snowBar = Color(0xFFF8FAFC),
    pressureLine = Color(0xFFD97706),
  )

fun resolveDashPalette(preset: AppColorSchemePreset): DashPalette =
  when (preset) {
    AppColorSchemePreset.COBALT_DARK -> CobaltDashPalette
    AppColorSchemePreset.EMERALD_DARK -> EmeraldDashPalette
    AppColorSchemePreset.AMBER_DARK -> AmberDashPalette
    AppColorSchemePreset.VIOLET_DARK -> VioletDashPalette
    AppColorSchemePreset.PURE_OLED -> PureOledDashPalette
    AppColorSchemePreset.WARM_BEIGE_LIGHT -> WarmBeigeLightDashPalette
    AppColorSchemePreset.CREAM_COFFEE_LIGHT -> CreamCoffeeLightDashPalette
    AppColorSchemePreset.WARM_BROWN_LIGHT -> WarmBrownLightDashPalette
  }

fun resolveWeatherGraphPalette(preset: WeatherColorThemePreset): WeatherGraphPalette =
  when (preset) {
    WeatherColorThemePreset.CLASSIC_ALADIN -> ClassicWeatherPalette
    WeatherColorThemePreset.NEON_CONTRAST -> NeonWeatherPalette
    WeatherColorThemePreset.ICE_BLUE -> IceWeatherPalette
    WeatherColorThemePreset.AUTUMN_WARM -> AutumnWeatherPalette
    WeatherColorThemePreset.WARM_EARTH -> WarmEarthDarkWeatherPalette
  }

fun resolveWeatherGraphPalette(
  preset: WeatherColorThemePreset,
  dashPalette: DashPalette,
): WeatherGraphPalette {
  val base = resolveWeatherGraphPalette(preset)
  if (!dashPalette.isLight) return base
  val lightChartBg = dashPalette.background
  return when (preset) {
    WeatherColorThemePreset.CLASSIC_ALADIN ->
      WeatherGraphPalette(
        chartBackground = lightChartBg,
        tempWarm = Color(0xFFC2590A),
        tempHot = Color(0xFFDC2626),
        tempColdTop = Color(0xFF0284C7),
        tempColdBottom = Color(0xFF1D4ED8),
        rainBar = Color(0xFF0284C7),
        snowBar = Color(0xFF64748B),
        pressureLine = Color(0xFF6D28D9),
      )
    WeatherColorThemePreset.NEON_CONTRAST ->
      WeatherGraphPalette(
        chartBackground = lightChartBg,
        tempWarm = Color(0xFFB45309),
        tempHot = Color(0xFFBE123C),
        tempColdTop = Color(0xFF0E7490),
        tempColdBottom = Color(0xFF1D4ED8),
        rainBar = Color(0xFF0891B2),
        snowBar = Color(0xFF475569),
        pressureLine = Color(0xFF7E22CE),
      )
    WeatherColorThemePreset.ICE_BLUE ->
      WeatherGraphPalette(
        chartBackground = lightChartBg,
        tempWarm = Color(0xFF0369A1),
        tempHot = Color(0xFFB45309),
        tempColdTop = Color(0xFF0284C7),
        tempColdBottom = Color(0xFF1E3A8A),
        rainBar = Color(0xFF0284C7),
        snowBar = Color(0xFF334155),
        pressureLine = Color(0xFF4338CA),
      )
    WeatherColorThemePreset.AUTUMN_WARM ->
      WeatherGraphPalette(
        chartBackground = lightChartBg,
        tempWarm = Color(0xFFC2410C),
        tempHot = Color(0xFFB91C1C),
        tempColdTop = Color(0xFF1D4ED8),
        tempColdBottom = Color(0xFF0369A1),
        rainBar = Color(0xFF0F766E),
        snowBar = Color(0xFF475569),
        pressureLine = Color(0xFF9D174D),
      )
    WeatherColorThemePreset.WARM_EARTH ->
      WeatherGraphPalette(
        chartBackground = lightChartBg,
        tempWarm = Color(0xFF9A3412),
        tempHot = Color(0xFFB91C1C),
        tempColdTop = Color(0xFF0369A1),
        tempColdBottom = Color(0xFF1E40AF),
        rainBar = Color(0xFF0369A1),
        snowBar = Color(0xFF57534E),
        pressureLine = Color(0xFF5B3618),
      )
  }
}

val LocalDashPalette = staticCompositionLocalOf { CobaltDashPalette }
val LocalWeatherGraphPalette = staticCompositionLocalOf { ClassicWeatherPalette }

@Composable
fun CamPanelTheme(
  appearance: AppearanceSettings = AppearanceSettings(),
  language: AppLanguage = AppLanguage.CS,
  content: @Composable () -> Unit,
) {
  val palette = resolveDashPalette(AppColorSchemePreset.fromId(appearance.appColorSchemeId))
  val weatherPalette =
    resolveWeatherGraphPalette(
      preset = WeatherColorThemePreset.fromId(appearance.weatherColorThemeId),
      dashPalette = palette,
    )

  val colorScheme =
    if (palette.isLight) {
      lightColorScheme(
        primary = palette.accent,
        onPrimary = palette.onAccent,
        primaryContainer = palette.accentContainer,
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.statusInfo,
        onSecondary = Color.White,
        tertiary = palette.statusWarning,
        onTertiary = Color.White,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.surfaceBorder,
        error = palette.statusDanger,
        onError = Color.White,
      )
    } else {
      darkColorScheme(
        primary = palette.accentBright,
        onPrimary = Color.White,
        primaryContainer = palette.accentContainer,
        onPrimaryContainer = palette.textPrimary,
        secondary = RainCyan,
        onSecondary = palette.background,
        tertiary = weatherPalette.tempWarm,
        onTertiary = palette.background,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.surfaceBorder,
        error = OfflineRed,
        onError = Color.White,
      )
    }

  CompositionLocalProvider(
    LocalDashPalette provides palette,
    LocalWeatherGraphPalette provides weatherPalette,
    LocalAppLanguage provides language,
  ) {
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
  }
}
