package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.StayCurrentLandscape
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AppColorSchemePreset
import com.example.model.AppOrientationMode
import com.example.model.AppearanceSettings
import com.example.model.ClockStylePreset
import com.example.model.RadarMapThemeMode
import com.example.model.WeatherColorThemePreset
import com.example.model.WidgetThemeMode
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalDashPalette
import com.example.ui.theme.tr

/**
 * Responsive Appearance ("Vzhled") tab:
 * 1. First item: Home Screen Features submenu ("Funkce na hlavní obrazovce") controlling
 *    cameras (1/2/4/off), 3-day weather, Online Radio, Weather Radar, and Intercom.
 * 2. Screen Orientation (Landscape / Portrait)
 * 3. App Color Theme (dark + warm light beige presets), Widget Theme Mode, Weather Color Theme, Clock & Date Style
 * (Battery badge and clock seconds are permanently active on the home screen.)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSettingsTab(
  settings: AppearanceSettings,
  cameraDisplayCount: Int,
  weatherLocationName: String,
  onSelectCameraDisplayCount: (Int) -> Unit,
  onUserActivity: () -> Unit,
  onPauseInactivityTimer: (String, Boolean) -> Unit = { _, _ -> },
  onUpdateSettings: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalDashPalette.current
  val lang = LocalAppLanguage.current
  var showFeaturesSubmenu by remember { mutableStateOf(false) }

  val activeSummary =
    remember(settings, cameraDisplayCount, lang) {
      buildList {
        when (cameraDisplayCount) {
          1 -> add(tr(lang, "1 kamera", "1 camera"))
          2 -> add(tr(lang, "2 kamery", "2 cameras"))
          4 -> add(tr(lang, "4 kamery", "4 cameras"))
        }
        if (settings.showWeatherForecast) add(tr(lang, "Počasí", "Weather"))
        if (settings.showOnlineRadio) add(tr(lang, "Rádio", "Radio"))
        if (settings.showWeatherRadar) {
          add("${tr(lang, "Meteoradar", "Radar")} (${settings.radarMapThemeMode.labelFor(lang)})")
        }
        if (settings.showIntercom) add(tr(lang, "Interkom", "Intercom"))
      }.ifEmpty { listOf(tr(lang, "Pouze hodiny a menu", "Clock & menu only")) }
        .joinToString(" · ")
    }

  BoxWithConstraints(modifier = modifier) {
    val isNarrowPortrait = maxWidth < 620.dp
    val isCompactHeight = maxHeight < 360.dp
    val outerGap = if (isCompactHeight) 8.dp else 10.dp
    val cardPad = if (isCompactHeight) 8.dp else 10.dp
    val innerGap = if (isCompactHeight) 6.dp else 8.dp

    val leftColumnContent: @Composable (Modifier) -> Unit = { colModifier ->
      Column(
        modifier = colModifier,
        verticalArrangement = Arrangement.spacedBy(outerGap),
      ) {
        // 1. FIRST ITEM: Home Screen Features Submenu
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(palette.accent.copy(alpha = 0.16f))
              .border(1.5.dp, palette.accentBright.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
              .clickable {
                onUserActivity()
                showFeaturesSubmenu = true
              }
              .padding(cardPad)
              .testTag("open_home_features_submenu_button"),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Rounded.DashboardCustomize,
                contentDescription = null,
                tint = palette.accentBright,
                modifier = Modifier.size(19.dp),
              )
              Text(
                text = tr(lang, "Funkce na hlavní obrazovce", "Home Screen Features"),
                style = MaterialTheme.typography.titleMedium,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Icon(
              imageVector = Icons.Rounded.ChevronRight,
              contentDescription = tr(lang, "Otevřít submenu funkcí", "Open features submenu"),
              tint = palette.accentBright,
              modifier = Modifier.size(22.dp),
            )
          }
          Text(
            text = activeSummary,
            style = MaterialTheme.typography.labelMedium,
            color = palette.statusSuccess,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }

        // 2. Screen Orientation (Landscape / Portrait)
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(palette.surfaceElevated.copy(alpha = 0.6f))
              .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
              .padding(cardPad),
          verticalArrangement = Arrangement.spacedBy(innerGap),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Rounded.ScreenRotation, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(16.dp))
            Text(
              text = tr(lang, "Orientace zobrazení", "Screen Orientation"),
              style = MaterialTheme.typography.titleMedium,
              fontSize = 15.sp,
              color = palette.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(innerGap),
          ) {
            AppOrientationMode.entries.forEach { mode ->
              val selected = settings.orientationMode == mode
              val icon =
                if (mode == AppOrientationMode.PORTRAIT) Icons.Rounded.StayCurrentPortrait
                else Icons.Rounded.StayCurrentLandscape
              ChoiceIconCard(
                label = mode.labelFor(lang),
                icon = icon,
                selected = selected,
                testTag = "orientation_mode_${mode.id}",
                onClick = {
                  onUserActivity()
                  onUpdateSettings { it.copy(orientationModeId = mode.id) }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
              )
            }
          }
        }

        // 3. App Color Scheme
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(palette.surfaceElevated.copy(alpha = 0.6f))
              .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
              .padding(cardPad),
          verticalArrangement = Arrangement.spacedBy(innerGap),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Rounded.Palette, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(16.dp))
            Text(
              text = tr(lang, "Barevné schéma aplikace", "App Color Theme"),
              style = MaterialTheme.typography.titleMedium,
              fontSize = 15.sp,
              color = palette.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          val appPresets = AppColorSchemePreset.entries
          val chunkSize = if (isNarrowPortrait) 2 else 3
          appPresets.chunked(chunkSize).forEach { rowItems ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(innerGap),
            ) {
              rowItems.forEach { preset ->
                AppThemeOptionCard(
                  label = preset.labelFor(lang),
                  swatchColor = Color(preset.swatchColorHex),
                  selected = settings.appColorSchemeId == preset.id,
                  testTag = "theme_app_${preset.id}",
                  onClick = {
                    onUserActivity()
                    onUpdateSettings { it.copy(appColorSchemeId = preset.id) }
                  },
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                )
              }
              repeat(chunkSize - rowItems.size) {
                Box(modifier = Modifier.weight(1f))
              }
            }
          }
        }

        // 3b. Widget Theme Mode (Follow App / Dark / Light Beige)
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(palette.surfaceElevated.copy(alpha = 0.6f))
              .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
              .padding(cardPad),
          verticalArrangement = Arrangement.spacedBy(innerGap),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Rounded.Widgets, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(16.dp))
            Text(
              text = tr(lang, "Vzhled widgetů na ploše", "Home Widget Appearance"),
              style = MaterialTheme.typography.titleMedium,
              fontSize = 15.sp,
              color = palette.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(innerGap),
            verticalArrangement = Arrangement.spacedBy(innerGap),
          ) {
            WidgetThemeMode.entries.forEach { mode ->
              val selected = settings.widgetThemeMode == mode
              val icon =
                when (mode) {
                  WidgetThemeMode.FOLLOW_APP -> Icons.Rounded.Style
                  WidgetThemeMode.DARK -> Icons.Rounded.DarkMode
                  WidgetThemeMode.LIGHT_WHITE,
                  WidgetThemeMode.LIGHT_BEIGE,
                  WidgetThemeMode.LIGHT_BROWN -> Icons.Rounded.LightMode
                }
              ChoiceIconCard(
                label = mode.labelFor(lang),
                icon = icon,
                selected = selected,
                testTag = "widget_theme_${mode.id}",
                onClick = {
                  onUserActivity()
                  onUpdateSettings { it.copy(widgetThemeId = mode.id) }
                },
                modifier = Modifier.widthIn(min = 112.dp).heightIn(min = 48.dp),
              )
            }
          }
        }
      }
    }

    val rightColumnContent: @Composable (Modifier) -> Unit = { colModifier ->
      Column(
        modifier = colModifier,
        verticalArrangement = Arrangement.spacedBy(outerGap),
      ) {
        // 4. Weather Color Theme (2x2 grid)
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(palette.surfaceElevated.copy(alpha = 0.6f))
              .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
              .padding(cardPad),
          verticalArrangement = Arrangement.spacedBy(innerGap),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(16.dp))
            Text(
              text = tr(lang, "Barevný styl počasí", "Weather Color Theme"),
              style = MaterialTheme.typography.titleMedium,
              fontSize = 15.sp,
              color = palette.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          val weatherPresets = WeatherColorThemePreset.entries
          weatherPresets.chunked(2).forEach { rowItems ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(innerGap),
            ) {
              rowItems.forEach { preset ->
                WeatherThemeOptionCard(
                  label = preset.labelFor(lang),
                  warmColor = Color(preset.warmSwatchHex),
                  coldColor = Color(preset.coldSwatchHex),
                  selected = settings.weatherColorThemeId == preset.id,
                  testTag = "theme_weather_${preset.id}",
                  onClick = {
                    onUserActivity()
                    onUpdateSettings { it.copy(weatherColorThemeId = preset.id) }
                  },
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                )
              }
            }
          }
        }

        // 5. Clock & Date Style (2x2 grid)
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(palette.surfaceElevated.copy(alpha = 0.6f))
              .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
              .padding(cardPad),
          verticalArrangement = Arrangement.spacedBy(innerGap),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(16.dp))
            Text(
              text = tr(lang, "Vzhled hodin a datumu", "Clock & Date Style"),
              style = MaterialTheme.typography.titleMedium,
              fontSize = 15.sp,
              color = palette.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          val clockPresets = ClockStylePreset.entries
          clockPresets.chunked(2).forEach { rowItems ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(innerGap),
            ) {
              rowItems.forEach { preset ->
                ClockStyleOptionCard(
                  label = preset.labelFor(lang),
                  selected = settings.clockStyleId == preset.id,
                  testTag = "clock_style_${preset.id}",
                  onClick = {
                    onUserActivity()
                    onUpdateSettings { it.copy(clockStyleId = preset.id) }
                  },
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                )
              }
            }
          }
        }

        // 6. Weather Radar Basemap Style (visible when Meteoradar is active)
        if (settings.showWeatherRadar) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.surfaceElevated.copy(alpha = 0.6f))
                .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
                .padding(cardPad),
            verticalArrangement = Arrangement.spacedBy(innerGap),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Rounded.Map, contentDescription = null, tint = palette.statusInfo, modifier = Modifier.size(16.dp))
              Text(
                text = tr(lang, "Mapový podklad meteoradaru", "Weather Radar Basemap"),
                style = MaterialTheme.typography.titleMedium,
                fontSize = 15.sp,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(innerGap),
            ) {
              RadarMapThemeMode.entries.forEach { mode ->
                val selected = settings.radarMapThemeMode == mode
                val icon =
                  if (mode == RadarMapThemeMode.LIGHT) Icons.Rounded.LightMode
                  else Icons.Rounded.DarkMode
                ChoiceIconCard(
                  label = mode.labelFor(lang),
                  icon = icon,
                  selected = selected,
                  testTag = "radar_map_theme_${mode.id}",
                  onClick = {
                    onUserActivity()
                    onUpdateSettings { it.copy(radarMapThemeId = mode.id) }
                  },
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                )
              }
            }
          }
        }
      }
    }

    if (isNarrowPortrait) {
      Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(outerGap),
      ) {
        leftColumnContent(Modifier.fillMaxWidth())
        rightColumnContent(Modifier.fillMaxWidth())
      }
    } else {
      Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(outerGap),
      ) {
        leftColumnContent(
          Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())
        )
        rightColumnContent(
          Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())
        )
      }
    }
  }

  if (showFeaturesSubmenu) {
    HomeFeaturesSubmenuDialog(
      settings = settings,
      cameraDisplayCount = cameraDisplayCount,
      weatherLocationName = weatherLocationName,
      onSelectCameraDisplayCount = onSelectCameraDisplayCount,
      onUpdateSettings = onUpdateSettings,
      onUserActivity = onUserActivity,
      onPauseInactivityTimer = onPauseInactivityTimer,
      onDismiss = {
        onUserActivity()
        showFeaturesSubmenu = false
      },
    )
  }
}

@Composable
private fun HomeFeaturesSubmenuDialog(
  settings: AppearanceSettings,
  cameraDisplayCount: Int,
  weatherLocationName: String,
  onSelectCameraDisplayCount: (Int) -> Unit,
  onUpdateSettings: ((AppearanceSettings) -> AppearanceSettings) -> Unit,
  onUserActivity: () -> Unit,
  onPauseInactivityTimer: (String, Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  DisposableEffect(Unit) {
    val key = "home_features_submenu"
    onPauseInactivityTimer(key, true)
    onDispose { onPauseInactivityTimer(key, false) }
  }

  val palette = LocalDashPalette.current
  val lang = LocalAppLanguage.current

  data class FeatureTileItem(
    val icon: ImageVector,
    val iconTint: Color,
    val title: String,
    val hint: String,
    val checked: Boolean,
    val testTag: String,
    val onToggle: (Boolean) -> Unit,
  )

  val items =
    listOf(
      FeatureTileItem(
        icon = Icons.Rounded.Videocam,
        iconTint = palette.accentBright,
        title = tr(lang, "1 kamera", "1 camera"),
        hint = tr(lang, "1 slot v menu Kamery", "1 slot in Cameras tab"),
        checked = cameraDisplayCount == 1,
        testTag = "feature_toggle_1_camera",
        onToggle = { checked ->
          onUserActivity()
          onSelectCameraDisplayCount(if (checked) 1 else 0)
        },
      ),
      FeatureTileItem(
        icon = Icons.Rounded.Videocam,
        iconTint = palette.accentBright,
        title = tr(lang, "2 kamery", "2 cameras"),
        hint = tr(lang, "2 sloty v menu Kamery", "2 slots in Cameras tab"),
        checked = cameraDisplayCount == 2,
        testTag = "feature_toggle_2_cameras",
        onToggle = { checked ->
          onUserActivity()
          onSelectCameraDisplayCount(if (checked) 2 else 0)
        },
      ),
      FeatureTileItem(
        icon = Icons.Rounded.Videocam,
        iconTint = palette.accentBright,
        title = tr(lang, "4 kamery", "4 cameras"),
        hint = tr(lang, "V základu aktivní", "Default on"),
        checked = cameraDisplayCount == 4,
        testTag = "feature_toggle_4_cameras",
        onToggle = { checked ->
          onUserActivity()
          onSelectCameraDisplayCount(if (checked) 4 else 0)
        },
      ),
      FeatureTileItem(
        icon = Icons.Rounded.WbSunny,
        iconTint = palette.statusWarning,
        title = tr(lang, "Předpověď počasí na 3 dny", "3-Day Weather Forecast"),
        hint = tr(lang, "V základu aktivní", "Default on"),
        checked = settings.showWeatherForecast,
        testTag = "feature_toggle_weather",
        onToggle = { checked ->
          onUserActivity()
          onUpdateSettings { it.copy(showWeatherForecast = checked) }
        },
      ),
      FeatureTileItem(
        icon = Icons.Rounded.Radio,
        iconTint = palette.statusSuccess,
        title = tr(lang, "Online rádio", "Online Radio"),
        hint = tr(lang, "V základu aktivní", "Default on"),
        checked = settings.showOnlineRadio,
        testTag = "feature_toggle_radio",
        onToggle = { checked ->
          onUserActivity()
          onUpdateSettings { it.copy(showOnlineRadio = checked) }
        },
      ),
      FeatureTileItem(
        icon = Icons.Rounded.Radar,
        iconTint = palette.statusInfo,
        title = tr(lang, "Meteoradar á 10 minut", "Weather Radar (10m)"),
        hint = weatherLocationName,
        checked = settings.showWeatherRadar,
        testTag = "feature_toggle_radar",
        onToggle = { checked ->
          onUserActivity()
          onUpdateSettings { it.copy(showWeatherRadar = checked) }
        },
      ),
      FeatureTileItem(
        icon = Icons.Rounded.RecordVoiceOver,
        iconTint = palette.statusInfo,
        title = tr(lang, "Interkom (kamery)", "Video Intercom"),
        hint = tr(lang, "Až 4 zařízení v síti", "Up to 4 LAN devices"),
        checked = settings.showIntercom,
        testTag = "feature_toggle_intercom",
        onToggle = { checked ->
          onUserActivity()
          onUpdateSettings { it.copy(showIntercom = checked) }
        },
      ),
    )

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      val useFourColumns = maxWidth >= 660.dp
      val useTwoColumns = maxWidth >= 340.dp
      val isCompactHeight = maxHeight < 420.dp
      val colCount =
        when {
          useFourColumns -> 4
          useTwoColumns -> 2
          else -> 1
        }
      val rows = items.chunked(colCount)
      val cardModifier =
        if (useFourColumns) {
          Modifier.fillMaxWidth().widthIn(max = 940.dp)
        } else {
          Modifier.fillMaxWidth()
        }

      Column(
        modifier =
          cardModifier
            .heightIn(max = maxHeight * 0.94f)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = if (isCompactHeight) 8.dp else 11.dp)
            .testTag("home_features_submenu_dialog"),
        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.DashboardCustomize,
              contentDescription = null,
              tint = palette.accentBright,
              modifier = Modifier.size(20.dp),
            )
            Column {
              Text(
                text = tr(lang, "Funkce na hlavní obrazovce", "Home Screen Features"),
                style = MaterialTheme.typography.titleMedium,
                fontSize = if (isCompactHeight || !useTwoColumns) 14.sp else 16.sp,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              if (!isCompactHeight) {
                Text(
                  text = tr(
                    lang,
                    "Vypnuté položky se skryjí i z horního menu",
                    "Disabled items also hide from the top settings menu",
                  ),
                  style = MaterialTheme.typography.labelSmall,
                  color = palette.textSecondary,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }

          Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
            modifier = Modifier.height(48.dp).testTag("home_features_submenu_done"),
          ) {
            Text(tr(lang, "Hotovo", "Done"), color = palette.onAccent, fontWeight = FontWeight.Bold)
          }
        }

        HorizontalDivider(color = palette.surfaceBorder)

        Column(
          modifier =
            Modifier.fillMaxWidth()
              .weight(1f, fill = false)
              .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 8.dp),
        ) {
          rows.forEach { rowItems ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 8.dp),
            ) {
              rowItems.forEach { item ->
                CompactFeatureGridTile(
                  icon = item.icon,
                  iconTint = item.iconTint,
                  title = item.title,
                  hint = item.hint,
                  checked = item.checked,
                  compact = isCompactHeight,
                  testTag = item.testTag,
                  onCheckedChange = item.onToggle,
                  modifier = Modifier.weight(1f),
                )
              }
              repeat(colCount - rowItems.size) {
                Spacer(modifier = Modifier.weight(1f))
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CompactFeatureGridTile(
  icon: ImageVector,
  iconTint: Color,
  title: String,
  hint: String,
  checked: Boolean,
  compact: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalDashPalette.current
  Column(
    modifier =
      modifier
        .heightIn(min = if (compact) 68.dp else 80.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(
          if (checked) palette.accent.copy(alpha = 0.16f)
          else palette.surfaceElevated.copy(alpha = 0.58f)
        )
        .border(
          1.dp,
          if (checked) palette.accentBright.copy(alpha = 0.72f) else palette.surfaceBorder,
          RoundedCornerShape(10.dp),
        )
        .clickable { onCheckedChange(!checked) }
        .padding(horizontal = 9.dp, vertical = if (compact) 6.dp else 8.dp),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (checked) iconTint else palette.textSecondary,
        modifier = Modifier.size(18.dp),
      )
      Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.testTag(testTag),
        colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.accent),
      )
    }

    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontSize = if (compact) 12.sp else 13.sp,
        lineHeight = if (compact) 14.sp else 15.sp,
        color = palette.textPrimary,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = hint,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        color = if (checked) palette.statusSuccess else palette.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun ChoiceIconCard(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalDashPalette.current
  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(8.dp))
        .background(if (selected) palette.accent.copy(alpha = 0.24f) else palette.surface)
        .border(
          1.dp,
          if (selected) palette.accentBright else palette.surfaceBorder,
          RoundedCornerShape(8.dp),
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 6.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (selected) palette.accentBright else palette.textSecondary,
      modifier = Modifier.size(16.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = palette.textPrimary,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (selected) {
      Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(15.dp))
    }
  }
}

@Composable
private fun AppThemeOptionCard(
  label: String,
  swatchColor: Color,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalDashPalette.current
  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(8.dp))
        .background(if (selected) palette.accent.copy(alpha = 0.24f) else palette.surface)
        .border(
          1.dp,
          if (selected) palette.accentBright else palette.surfaceBorder,
          RoundedCornerShape(8.dp),
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 6.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier =
        Modifier.size(14.dp)
          .clip(CircleShape)
          .background(swatchColor)
          .border(1.dp, palette.surfaceBorder, CircleShape)
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = palette.textPrimary,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (selected) {
      Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(15.dp))
    }
  }
}

@Composable
private fun WeatherThemeOptionCard(
  label: String,
  warmColor: Color,
  coldColor: Color,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalDashPalette.current
  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(8.dp))
        .background(if (selected) palette.accent.copy(alpha = 0.24f) else palette.surface)
        .border(
          1.dp,
          if (selected) palette.accentBright else palette.surfaceBorder,
          RoundedCornerShape(8.dp),
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 6.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
      Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(warmColor))
      Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(coldColor))
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = palette.textPrimary,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (selected) {
      Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(15.dp))
    }
  }
}

@Composable
private fun ClockStyleOptionCard(
  label: String,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalDashPalette.current
  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(8.dp))
        .background(if (selected) palette.accent.copy(alpha = 0.24f) else palette.surface)
        .border(
          1.dp,
          if (selected) palette.accentBright else palette.surfaceBorder,
          RoundedCornerShape(8.dp),
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 6.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = palette.textPrimary,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (selected) {
      Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(15.dp))
    }
  }
}
