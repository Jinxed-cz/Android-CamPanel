package com.example.ui.components

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DeviceLocationResolver
import com.example.data.Go2RtcBridgeSourceType
import com.example.data.Go2RtcClient
import com.example.data.TuyaAuthMode
import com.example.data.TuyaRegion
import com.example.model.AppLanguage
import com.example.model.AppearanceSettings
import com.example.model.BatteryRuntimeStatus
import com.example.model.CameraRecordingRuntimeStatus
import com.example.model.CameraSlot
import com.example.model.DiscoveredIntercomPeer
import com.example.model.DiscoveredNetworkCamera
import com.example.model.DisplayRuntimeStatus
import com.example.model.DisplaySettings
import com.example.model.FavoriteRadioStation
import com.example.model.FullscreenPreviewDurationMath
import com.example.model.IntercomPeerLiveStatus
import com.example.model.IntercomRingtonePreset
import com.example.model.IntercomSettings
import com.example.model.NvrProtocolPreset
import com.example.model.RadioDirectoryStation
import com.example.model.RecordedSegmentInfo
import com.example.model.RecordingMode
import com.example.model.RecordingQuality
import com.example.model.RecordingRetentionPolicy
import com.example.model.RecordingStorageLocation
import com.example.model.RecordingStorageSettings
import com.example.model.RecordingStorageStats
import com.example.model.RtspPathPreset
import com.example.model.WeatherLocation
import com.example.model.WeatherMetricToggle
import com.example.model.WeatherProvider
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalDashPalette
import com.example.ui.theme.LocalWeatherGraphPalette
import com.example.ui.theme.tr
import kotlin.math.roundToInt

private enum class SettingsTab {
  APPEARANCE,
  WEATHER,
  CAMERAS,
  RADIO,
  INTERCOM,
  DISPLAY,
  ABOUT,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsOverlay(
  appLanguage: AppLanguage = AppLanguage.CS,
  onSelectLanguage: (AppLanguage) -> Unit = {},
  weatherProvider: WeatherProvider = WeatherProvider.ALADIN,
  onSelectWeatherProvider: (WeatherProvider) -> Unit = {},
  inactivityRemainingSec: Int,
  inactivityTotalSec: Int,
  isTimerPaused: Boolean = false,
  onSetTimerPause: (String, Boolean) -> Unit = { _, _ -> },
  weatherLocation: WeatherLocation,
  weatherToggles: WeatherMetricToggle,
  savedWeatherLocations: List<WeatherLocation> = emptyList(),
  locationSearchResults: List<WeatherLocation>,
  isSearchingLocations: Boolean,
  locationSearchError: String?,
  useDeviceWeatherLocation: Boolean = false,
  isResolvingDeviceLocation: Boolean = false,
  deviceLocationError: String? = null,
  onToggleUseDeviceWeatherLocation: (Boolean) -> Unit = {},
  onDetectDeviceLocation: () -> Unit = {},
  cameras: List<CameraSlot>,
  cameraDisplayCount: Int = 4,
  onSelectCameraDisplayCount: (Int) -> Unit = {},
  cameraFullscreenDurationSec: Int = FullscreenPreviewDurationMath.DEFAULT_FULLSCREEN_SECONDS,
  onUpdateCameraFullscreenDurationSec: (Int) -> Unit = {},
  discoveredCameras: List<DiscoveredNetworkCamera>,
  isScanningOnvif: Boolean,
  onvifStatusMessage: String?,
  onCameraTabChanged: (Boolean) -> Unit,
  onUserActivity: () -> Unit,
  onClose: () -> Unit,
  onSearchLocations: (String) -> Unit,
  onSelectLocation: (WeatherLocation) -> Unit,
  onSaveWeatherLocation: (WeatherLocation) -> Unit = {},
  onRemoveSavedWeatherLocation: (WeatherLocation) -> Unit = {},
  onUpdateWeatherToggles: ((WeatherMetricToggle) -> WeatherMetricToggle) -> Unit,
  onScanOnvif: (String) -> Unit,
  onAssignDiscoveredCamera: (DiscoveredNetworkCamera, Int, String, String, Int) -> Unit,
  onAssignAllFourNvrChannels: (DiscoveredNetworkCamera, String, String, Int) -> Unit,
  onConnectManualNvr: (String, NvrProtocolPreset, Int, String, String, List<Int>, (Boolean, String) -> Unit) -> Unit,
  onImportFromGo2Rtc: (String, Int, Int, (Boolean, String) -> Unit) -> Unit,
  onRegisterEseeCloudInGo2Rtc: (String, Int, Int, String, Int, String, String, List<Int>, Int, (Boolean, String) -> Unit) -> Unit,
  onRegisterTuyaInGo2Rtc: (String, Int, Int, Int, String, TuyaRegion, TuyaAuthMode, String, String, String, String, String, String, Boolean, (Boolean, String) -> Unit) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
  onSaveCameraSlot: (CameraSlot) -> Unit,
  onClearCameraSlot: (Int) -> Unit,
  onMoveCameraSlot: (Int, Int) -> Unit,
  radioSearchResults: List<RadioDirectoryStation> = emptyList(),
  isSearchingRadios: Boolean = false,
  radioSearchError: String? = null,
  favoriteRadios: List<FavoriteRadioStation> = emptyList(),
  radioAutoPlayOnLaunch: Boolean = false,
  onToggleRadioAutoPlayOnLaunch: (Boolean) -> Unit = {},
  onSearchRadios: (String) -> Unit = {},
  onLoadCzechRadios: () -> Unit = {},
  onToggleFavoriteRadio: (RadioDirectoryStation) -> Unit = {},
  onRemoveFavoriteRadio: (String) -> Unit = {},
  displaySettings: DisplaySettings = DisplaySettings(),
  displayRuntimeStatus: DisplayRuntimeStatus = DisplayRuntimeStatus(),
  onUpdateDisplaySettings: ((DisplaySettings) -> DisplaySettings) -> Unit = {},
  onSetNightPreview: (Boolean) -> Unit = {},
  appearanceSettings: AppearanceSettings = AppearanceSettings(),
  batteryStatus: BatteryRuntimeStatus = BatteryRuntimeStatus(),
  onUpdateAppearanceSettings: ((AppearanceSettings) -> AppearanceSettings) -> Unit = {},
  recordingStorageSettings: RecordingStorageSettings = RecordingStorageSettings(),
  recordingStatuses: Map<Int, CameraRecordingRuntimeStatus> = emptyMap(),
  recordedSegments: List<RecordedSegmentInfo> = emptyList(),
  recordingStorageStats: RecordingStorageStats = RecordingStorageStats(),
  onSelectRecordingStorageLocation: (RecordingStorageLocation) -> Unit = {},
  onSelectCustomSafFolder: (Uri, String) -> Unit = { _, _ -> },
  onSelectRecordingFolder: (RecordingStorageLocation, Uri, String) -> Unit = { _, uri, label -> onSelectCustomSafFolder(uri, label) },
  onRefreshRecordings: () -> Unit = {},
  onDeleteRecordedSegment: (RecordedSegmentInfo) -> Unit = {},
  onClearCameraRecordings: (Int) -> Unit = {},
  intercomSettings: IntercomSettings = IntercomSettings(),
  discoveredIntercomPeers: List<DiscoveredIntercomPeer> = emptyList(),
  intercomPeerStatuses: Map<String, IntercomPeerLiveStatus> = emptyMap(),
  isScanningIntercom: Boolean = false,
  intercomStatusBanner: String? = null,
  onSaveIntercomDeviceName: (String) -> Unit = {},
  onSaveIntercomPairingPassword: (String) -> Unit = {},
  onScanIntercomNetwork: () -> Unit = {},
  onPairWithIntercomPeer: (DiscoveredIntercomPeer, String, (Boolean, String) -> Unit) -> Unit = { _, _, _ -> },
  onReorderIntercomContact: (String, Int) -> Unit = { _, _ -> },
  onRemoveIntercomContact: (String) -> Unit = {},
  onUpdateIntercomDndDuration: (Int) -> Unit = {},
  onSelectIntercomRingtone: (IntercomRingtonePreset) -> Unit = {},
  onPreviewIntercomRingtone: (IntercomRingtonePreset, Int) -> Unit = { _, _ -> },
  onUpdateIntercomRingtoneVolume: (Int) -> Unit = {},
  onToggleIntercomAutoAnswer: (Boolean) -> Unit = {},
  customLanSubnets: String = "",
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onClose)

  val palette = LocalDashPalette.current
  val lang = appLanguage
  val visibleTabs =
    remember(
      appearanceSettings.showWeatherForecast,
      appearanceSettings.showOnlineRadio,
      appearanceSettings.showIntercom,
      cameraDisplayCount,
    ) {
      buildList {
        add(SettingsTab.APPEARANCE)
        if (appearanceSettings.showWeatherForecast) add(SettingsTab.WEATHER)
        if (cameraDisplayCount > 0) add(SettingsTab.CAMERAS)
        if (appearanceSettings.showOnlineRadio) add(SettingsTab.RADIO)
        if (appearanceSettings.showIntercom) add(SettingsTab.INTERCOM)
        add(SettingsTab.DISPLAY)
        add(SettingsTab.ABOUT)
      }
    }

  var selectedTab by remember {
    mutableStateOf(SettingsTab.APPEARANCE)
  }
  LaunchedEffect(visibleTabs) {
    if (selectedTab !in visibleTabs) {
      selectedTab = SettingsTab.APPEARANCE
    }
  }
  LaunchedEffect(selectedTab) {
    onCameraTabChanged(selectedTab != SettingsTab.WEATHER)
  }

  var editingSlot by remember { mutableStateOf<CameraSlot?>(null) }
  var showDiscoveryDialog by remember { mutableStateOf(false) }
  var showGo2RtcDialog by remember { mutableStateOf(false) }
  var showRecordingArchiveDialog by remember { mutableStateOf(false) }

  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxSize()
        .background(palette.background.copy(alpha = 0.96f))
        .pointerInput(Unit) {
          awaitPointerEventScope {
            while (true) {
              awaitPointerEvent(PointerEventPass.Initial)
              onUserActivity()
            }
          }
        }
        .testTag("settings_overlay")
  ) {
    val isTinyWidth = maxWidth < 430.dp
    val isNarrowWidth = maxWidth < 900.dp
    val isCompactTabs = maxWidth < 760.dp
    val isCompactScreen = maxWidth < 620.dp || maxHeight < 400.dp
    val outerPad = if (isCompactScreen) 5.dp else 12.dp
    val innerPad = if (isCompactScreen) 7.dp else 10.dp

    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(outerPad)
          .clip(RoundedCornerShape(14.dp))
          .background(palette.surface)
          .border(1.dp, palette.surfaceBorder, RoundedCornerShape(14.dp))
          .padding(innerPad)
    ) {
      @Composable
      fun RenderTabButton(tab: SettingsTab, compact: Boolean, extraCompact: Boolean) {
        val (icon, label, tag) =
          when (tab) {
            SettingsTab.APPEARANCE ->
              Triple(Icons.Rounded.Palette, tr(lang, "Vzhled", "Appearance"), "tab_appearance")
            SettingsTab.WEATHER ->
              Triple(Icons.Rounded.WbSunny, tr(lang, "Počasí", "Weather"), "tab_weather")
            SettingsTab.CAMERAS ->
              Triple(Icons.Rounded.Videocam, tr(lang, "Kamery", "Cameras"), "tab_cameras")
            SettingsTab.RADIO ->
              Triple(Icons.Rounded.Radio, tr(lang, "Rádio", "Radio"), "tab_radio")
            SettingsTab.INTERCOM ->
              Triple(Icons.Rounded.RecordVoiceOver, tr(lang, "Interkom", "Intercom"), "tab_intercom")
            SettingsTab.DISPLAY ->
              Triple(Icons.Rounded.Brightness6, tr(lang, "Displej", "Display"), "tab_display")
            SettingsTab.ABOUT ->
              Triple(Icons.Rounded.Info, tr(lang, "O aplikaci", "About"), "tab_about")
          }
        TabSelectorButton(
          selected = selectedTab == tab,
          icon = icon,
          label = label,
          testTag = tag,
          compact = compact,
          extraCompact = extraCompact,
          onClick = {
            selectedTab = tab
            if (tab != SettingsTab.DISPLAY) {
              onSetNightPreview(false)
            }
            onCameraTabChanged(tab != SettingsTab.WEATHER)
          },
        )
      }

      @Composable
      fun RenderTabsContainer(containerModifier: Modifier, wrapRows: Boolean) {
        if (wrapRows) {
          FlowRow(
            modifier = containerModifier,
            horizontalArrangement = Arrangement.spacedBy(if (isTinyWidth) 4.dp else 6.dp),
            verticalArrangement = Arrangement.spacedBy(if (isTinyWidth) 4.dp else 6.dp),
          ) {
            visibleTabs.forEach { tab ->
              RenderTabButton(tab = tab, compact = isCompactTabs, extraCompact = isTinyWidth)
            }
          }
        } else {
          Row(
            modifier = containerModifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            visibleTabs.forEach { tab ->
              RenderTabButton(tab = tab, compact = false, extraCompact = false)
            }
          }
        }
      }

      @Composable
      fun RenderHeaderControls(compactControls: Boolean) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(if (compactControls) 4.dp else 6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          LanguageSwitcherPill(
            selectedLanguage = lang,
            compact = compactControls,
            onSelectLanguage = { targetLang ->
              onUserActivity()
              onSelectLanguage(targetLang)
            },
          )

          Column(
            modifier =
              Modifier.width(if (compactControls) 56.dp else 64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surfaceElevated)
                .border(
                  1.dp,
                  if (isTimerPaused) palette.statusWarning else palette.surfaceBorder,
                  RoundedCornerShape(8.dp),
                )
                .padding(horizontal = 4.dp, vertical = 4.dp)
                .testTag("settings_inactivity_pill"),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Icon(
                imageVector = if (isTimerPaused) Icons.Rounded.Pause else Icons.Rounded.Timer,
                contentDescription = tr(lang, "Automatický návrat", "Auto return"),
                tint = if (isTimerPaused) palette.statusWarning else palette.accentBright,
                modifier = Modifier.size(12.dp),
              )
              Text(
                text = if (isTimerPaused) tr(lang, "Pauza", "Pause") else "${inactivityRemainingSec}s",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isTimerPaused) palette.statusWarning else palette.textPrimary,
                maxLines = 1,
                softWrap = false,
              )
            }
            Spacer(Modifier.height(2.dp))
            LinearProgressIndicator(
              progress = {
                val denom = inactivityTotalSec.coerceAtLeast(1).toFloat()
                (inactivityRemainingSec.toFloat() / denom).coerceIn(0f, 1f)
              },
              modifier = Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp)),
              color = if (isTimerPaused) palette.statusWarning else palette.accentBright,
              trackColor = palette.surfaceBorder,
            )
          }

          Button(
            onClick = onClose,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent,
              ),
            contentPadding = PaddingValues(horizontal = if (compactControls) 9.dp else 12.dp),
            modifier = Modifier.height(48.dp).testTag("settings_close_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = tr(lang, "Zavřít nastavení", "Close settings"),
              modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(tr(lang, "Zpět", "Back"), maxLines = 1, softWrap = false)
          }
        }
      }

      // Visually separated header container for tabs & system controls
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.background.copy(alpha = 0.78f))
            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = if (isTinyWidth) 6.dp else 8.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (isNarrowWidth) {
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = tr(lang, "Nastavení", "Settings"),
              style = if (isTinyWidth) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
              color = palette.textPrimary,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.align(Alignment.CenterVertically).padding(end = 6.dp),
            )
            RenderHeaderControls(compactControls = isTinyWidth)
          }
          RenderTabsContainer(Modifier.fillMaxWidth(), wrapRows = true)
        } else {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            RenderTabsContainer(Modifier.weight(1f).padding(end = 8.dp), wrapRows = false)
            RenderHeaderControls(compactControls = false)
          }
        }
      }

      Spacer(Modifier.height(6.dp))
      HorizontalDivider(
        thickness = 1.5.dp,
        color = palette.accentBright.copy(alpha = 0.4f),
      )
      Spacer(Modifier.height(8.dp))

      when (selectedTab) {
        SettingsTab.APPEARANCE -> {
          AppearanceSettingsTab(
            settings = appearanceSettings,
            cameraDisplayCount = cameraDisplayCount,
            weatherLocationName = weatherLocation.name,
            onSelectCameraDisplayCount = onSelectCameraDisplayCount,
            onUserActivity = onUserActivity,
            onPauseInactivityTimer = onSetTimerPause,
            onUpdateSettings = onUpdateAppearanceSettings,
            modifier = Modifier.fillMaxSize(),
          )
        }
        SettingsTab.WEATHER -> {
          AladinSettingsTab(
            weatherProvider = weatherProvider,
            onSelectWeatherProvider = onSelectWeatherProvider,
            currentLocation = weatherLocation,
            savedLocations = savedWeatherLocations,
            toggles = weatherToggles,
            searchResults = locationSearchResults,
            isSearching = isSearchingLocations,
            searchError = locationSearchError,
            useDeviceLocation = useDeviceWeatherLocation,
            isResolvingDeviceLocation = isResolvingDeviceLocation,
            deviceLocationError = deviceLocationError,
            onToggleUseDeviceLocation = onToggleUseDeviceWeatherLocation,
            onDetectDeviceLocation = onDetectDeviceLocation,
            onUserActivity = onUserActivity,
            onSearch = onSearchLocations,
            onSelectLocation = onSelectLocation,
            onSaveLocation = onSaveWeatherLocation,
            onRemoveSavedLocation = onRemoveSavedWeatherLocation,
            onUpdateToggles = onUpdateWeatherToggles,
            modifier = Modifier.fillMaxSize(),
          )
        }
        SettingsTab.CAMERAS -> {
          CameraSettingsTab(
            cameras = cameras,
            cameraDisplayCount = cameraDisplayCount,
            cameraFullscreenDurationSec = cameraFullscreenDurationSec,
            discoveredCount = discoveredCameras.size,
            isScanning = isScanningOnvif,
            statusMessage = onvifStatusMessage,
            recordingStorageSettings = recordingStorageSettings,
            recordingStatuses = recordingStatuses,
            recordedSegmentsCount = recordedSegments.size,
            recordingStorageStats = recordingStorageStats,
            onUserActivity = onUserActivity,
            onUpdateFullscreenDurationSec = onUpdateCameraFullscreenDurationSec,
            onOpenDiscoveryDialog = {
              onUserActivity()
              showDiscoveryDialog = true
              if (discoveredCameras.isEmpty() && !isScanningOnvif) {
                onScanOnvif(customLanSubnets)
              }
            },
            onOpenGo2RtcDialog = {
              onUserActivity()
              showGo2RtcDialog = true
            },
            onOpenRecordingArchiveDialog = {
              onUserActivity()
              onRefreshRecordings()
              showRecordingArchiveDialog = true
            },
            onEditSlot = { slot ->
              onUserActivity()
              editingSlot = slot
            },
            onClearSlot = onClearCameraSlot,
            onMoveSlot = onMoveCameraSlot,
            modifier = Modifier.fillMaxSize(),
          )
        }
        SettingsTab.RADIO -> {
          RadioSettingsTab(
            searchResults = radioSearchResults,
            isSearching = isSearchingRadios,
            searchError = radioSearchError,
            favoriteRadios = favoriteRadios,
            autoPlayOnLaunch = radioAutoPlayOnLaunch,
            onToggleAutoPlayOnLaunch = onToggleRadioAutoPlayOnLaunch,
            onUserActivity = onUserActivity,
            onSearchRadios = onSearchRadios,
            onLoadCzechRadios = onLoadCzechRadios,
            onToggleFavorite = onToggleFavoriteRadio,
            onRemoveFavorite = onRemoveFavoriteRadio,
            modifier = Modifier.fillMaxSize(),
          )
        }
        SettingsTab.INTERCOM -> {
          IntercomSettingsTab(
            settings = intercomSettings,
            discoveredPeers = discoveredIntercomPeers,
            peerStatuses = intercomPeerStatuses,
            isScanning = isScanningIntercom,
            statusMessage = intercomStatusBanner,
            onUserActivity = onUserActivity,
            onSaveDeviceName = onSaveIntercomDeviceName,
            onSavePairingPassword = onSaveIntercomPairingPassword,
            onScanNetwork = onScanIntercomNetwork,
            onPairWithPeer = onPairWithIntercomPeer,
            onReorderContact = onReorderIntercomContact,
            onRemoveContact = onRemoveIntercomContact,
            onUpdateDndDurationMinutes = onUpdateIntercomDndDuration,
            onSelectRingtone = onSelectIntercomRingtone,
            onPreviewRingtone = onPreviewIntercomRingtone,
            onUpdateRingtoneVolume = onUpdateIntercomRingtoneVolume,
            onToggleAutoAnswer = onToggleIntercomAutoAnswer,
            onPauseInactivityTimer = onSetTimerPause,
            modifier = Modifier.fillMaxSize(),
          )
        }
        SettingsTab.DISPLAY -> {
          DisplaySettingsTab(
            settings = displaySettings,
            runtimeStatus = displayRuntimeStatus,
            onUserActivity = onUserActivity,
            onUpdateSettings = onUpdateDisplaySettings,
            onSetNightPreview = onSetNightPreview,
            modifier = Modifier.fillMaxSize(),
          )
        }
        SettingsTab.ABOUT -> {
          AboutSettingsTab(
            onUserActivity = onUserActivity,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
    }

    if (showDiscoveryDialog) {
      CameraDiscoveryFullscreenDialog(
        discoveredCameras = discoveredCameras,
        isScanning = isScanningOnvif,
        statusMessage = onvifStatusMessage,
        initialUsername = cameras.firstOrNull { it.username.isNotBlank() }?.username ?: "admin",
        initialPassword = cameras.firstOrNull { it.password.isNotBlank() }?.password ?: "",
        initialCustomSubnets = customLanSubnets,
        onUserActivity = onUserActivity,
        onScanOnvif = onScanOnvif,
        onAssignDiscovered = onAssignDiscoveredCamera,
        onAssignAllFourNvr = onAssignAllFourNvrChannels,
        onPauseInactivityTimer = onSetTimerPause,
        onDismiss = {
          onUserActivity()
          showDiscoveryDialog = false
        },
      )
    }

    editingSlot?.let { slot ->
      CameraEditDialog(
        slot = slot,
        onUserActivity = onUserActivity,
        onPauseInactivityTimer = onSetTimerPause,
        onDismiss = {
          onUserActivity()
          editingSlot = null
        },
        onSave = { updated ->
          onSaveCameraSlot(updated)
          editingSlot = null
        },
      )
    }

    if (showGo2RtcDialog) {
      val suggestedIp =
        discoveredCameras.firstOrNull { it.isNvr }?.ipAddress
          ?: cameras.firstOrNull { it.onvifDeviceAddress.isNotBlank() && it.onvifDeviceAddress != "127.0.0.1" }?.onvifDeviceAddress
          ?: ""
      Go2RtcBridgeDialog(
        initialNvrIp = suggestedIp,
        onUserActivity = onUserActivity,
        onPauseInactivityTimer = onSetTimerPause,
        onDismiss = {
          onUserActivity()
          showGo2RtcDialog = false
        },
        onImportStreams = onImportFromGo2Rtc,
        onRegisterEseeCloud = onRegisterEseeCloudInGo2Rtc,
        onRegisterTuya = onRegisterTuyaInGo2Rtc,
      )
    }

    if (showRecordingArchiveDialog) {
      RecordingArchiveDialog(
        cameras = cameras,
        storageSettings = recordingStorageSettings,
        storageStats = recordingStorageStats,
        recordedSegments = recordedSegments,
        onUserActivity = onUserActivity,
        onSelectStorageLocation = onSelectRecordingStorageLocation,
        onSelectCustomSafFolder = onSelectCustomSafFolder,
        onSelectFolderForLocation = onSelectRecordingFolder,
        onRefreshRecordings = onRefreshRecordings,
        onDeleteSegment = onDeleteRecordedSegment,
        onClearCameraRecordings = onClearCameraRecordings,
        onPauseInactivityTimer = onSetTimerPause,
        onDismiss = {
          onUserActivity()
          showRecordingArchiveDialog = false
        },
      )
    }
  }
}

@Composable
private fun LanguageSwitcherPill(
  selectedLanguage: AppLanguage,
  compact: Boolean = false,
  onSelectLanguage: (AppLanguage) -> Unit,
) {
  val palette = LocalDashPalette.current
  Row(
    modifier =
      Modifier.height(48.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(palette.surfaceElevated)
        .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
        .padding(3.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    AppLanguage.entries.forEach { option ->
      val isSelected = selectedLanguage == option
      Box(
        modifier =
          Modifier.fillMaxHeight()
            .clip(RoundedCornerShape(7.dp))
            .background(if (isSelected) palette.accent else Color.Transparent)
            .clickable { onSelectLanguage(option) }
            .padding(horizontal = if (compact) 7.dp else 9.dp)
            .testTag("lang_switch_${option.id}"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = option.shortLabel,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = if (isSelected) palette.onAccent else palette.textSecondary,
          maxLines = 1,
          softWrap = false,
        )
      }
    }
  }
}

@Composable
private fun TabSelectorButton(
  selected: Boolean,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  testTag: String,
  compact: Boolean = false,
  extraCompact: Boolean = false,
  onClick: () -> Unit,
) {
  val palette = LocalDashPalette.current
  val bg = if (selected) palette.accent else palette.surfaceElevated
  val border = if (selected) palette.accentBright else palette.surfaceBorder
  Row(
    modifier =
      Modifier.heightIn(min = 48.dp)
        .clip(RoundedCornerShape(if (compact || extraCompact) 9.dp else 10.dp))
        .background(bg)
        .border(
          if (selected) 1.5.dp else 1.dp,
          border,
          RoundedCornerShape(if (compact || extraCompact) 9.dp else 10.dp),
        )
        .clickable(onClick = onClick)
        .padding(
          horizontal =
            when {
              extraCompact -> 7.dp
              compact -> 8.dp
              else -> 10.dp
            },
          vertical = 6.dp,
        )
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(if (extraCompact) 4.dp else 5.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (selected) palette.onAccent else palette.textPrimary,
      modifier = Modifier.size(if (extraCompact) 14.dp else if (compact) 15.dp else 17.dp),
    )
    Text(
      text = label,
      style =
        when {
          extraCompact -> MaterialTheme.typography.labelSmall
          compact -> MaterialTheme.typography.labelMedium
          else -> MaterialTheme.typography.labelLarge
        },
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = if (selected) palette.onAccent else palette.textPrimary,
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun AladinSettingsTab(
  weatherProvider: WeatherProvider,
  onSelectWeatherProvider: (WeatherProvider) -> Unit,
  currentLocation: WeatherLocation,
  savedLocations: List<WeatherLocation>,
  toggles: WeatherMetricToggle,
  searchResults: List<WeatherLocation>,
  isSearching: Boolean,
  searchError: String?,
  useDeviceLocation: Boolean,
  isResolvingDeviceLocation: Boolean,
  deviceLocationError: String?,
  onToggleUseDeviceLocation: (Boolean) -> Unit,
  onDetectDeviceLocation: () -> Unit,
  onUserActivity: () -> Unit,
  onSearch: (String) -> Unit,
  onSelectLocation: (WeatherLocation) -> Unit,
  onSaveLocation: (WeatherLocation) -> Unit,
  onRemoveSavedLocation: (WeatherLocation) -> Unit,
  onUpdateToggles: ((WeatherMetricToggle) -> WeatherMetricToggle) -> Unit,
  modifier: Modifier = Modifier,
) {
  val lang = LocalAppLanguage.current
  val palette = LocalDashPalette.current
  val weatherPalette = LocalWeatherGraphPalette.current
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  var searchQuery by remember { mutableStateOf("") }
  var pendingLocationPermissionAction by remember { mutableStateOf<String?>(null) }

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      onUserActivity()
      val action = pendingLocationPermissionAction
      pendingLocationPermissionAction = null
      if (granted) {
        if (action == "toggle") {
          onToggleUseDeviceLocation(true)
        } else {
          onDetectDeviceLocation()
        }
      }
    }

  fun submitSearch() {
    onUserActivity()
    focusManager.clearFocus()
    keyboardController?.hide()
    onSearch(searchQuery)
  }

  fun isLocationSaved(loc: WeatherLocation): Boolean =
    savedLocations.any {
      it.name == loc.name && it.latitude == loc.latitude && it.longitude == loc.longitude
    }

  BoxWithConstraints(modifier = modifier.imePadding()) {
    val isNarrow = maxWidth < 620.dp

    @Composable
    fun RenderWeatherProviderBlock() {
      var providerMenuExpanded by remember { mutableStateOf(false) }
      Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = {
            onUserActivity()
            providerMenuExpanded = true
          },
          border = androidx.compose.foundation.BorderStroke(1.dp, palette.accentBright.copy(alpha = 0.65f)),
          colors = ButtonDefaults.outlinedButtonColors(containerColor = palette.surface),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("weather_provider_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Public,
            contentDescription = null,
            tint = palette.accentBright,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = "${tr(lang, "Poskytovatel", "Provider")}: ${weatherProvider.labelFor(lang)}",
            style = MaterialTheme.typography.labelLarge,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Icon(
            imageVector = Icons.Rounded.ArrowDropDown,
            contentDescription = tr(lang, "Vybrat poskytovatele dat", "Select weather provider"),
            tint = palette.accentBright,
            modifier = Modifier.size(22.dp),
          )
        }

        DropdownMenu(
          expanded = providerMenuExpanded,
          onDismissRequest = { providerMenuExpanded = false },
          modifier = Modifier.background(palette.surfaceElevated),
        ) {
          WeatherProvider.entries.forEach { provider ->
            val selected = weatherProvider == provider
            DropdownMenuItem(
              text = {
                Text(
                  text = provider.labelFor(lang),
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  color = if (selected) palette.accentBright else palette.textPrimary,
                )
              },
              leadingIcon = {
                Icon(
                  imageVector = if (selected) Icons.Rounded.Check else Icons.Rounded.Public,
                  contentDescription = null,
                  tint = if (selected) palette.accentBright else palette.textSecondary,
                  modifier = Modifier.size(18.dp),
                )
              },
              onClick = {
                onUserActivity()
                onSelectWeatherProvider(provider)
                providerMenuExpanded = false
              },
              modifier = Modifier.testTag("weather_provider_${provider.id}"),
            )
          }
        }
      }
    }

    @Composable
    fun RenderWeatherHeaderAndSearchBlock() {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(18.dp))
        Text(tr(lang, "Místo předpovědi", "Forecast location"), style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
        Spacer(Modifier.weight(1f))
        Text(
          text = "${tr(lang, "Aktuální", "Current")}: ${currentLocation.name}",
          style = MaterialTheme.typography.labelMedium,
          color = palette.statusSuccess,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!isLocationSaved(currentLocation)) {
          IconButton(
            onClick = { onSaveLocation(currentLocation) },
            modifier = Modifier.size(40.dp).testTag("save_current_city_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.BookmarkAdd,
              contentDescription = tr(lang, "Uložit aktuální město", "Save current city"),
              tint = palette.accentBright,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Spacer(Modifier.height(6.dp))

      // Automatic device location toggle + manual detect action
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(palette.surface)
            .border(1.dp, if (useDeviceLocation) palette.accentBright else palette.surfaceBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
              text = tr(lang, "Předpověď dle polohy zařízení", "Forecast by device location"),
              style = MaterialTheme.typography.labelLarge,
              color = palette.textPrimary,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text =
                tr(
                  lang,
                  "Automaticky zjistí polohu podle sítě/GPS při spuštění a obnoví předpověď",
                  "Automatically resolves coarse device location and updates forecast",
                ),
              style = MaterialTheme.typography.labelSmall,
              color = palette.textSecondary,
            )
          }
          Switch(
            checked = useDeviceLocation,
            onCheckedChange = { checked ->
              onUserActivity()
              if (checked && !DeviceLocationResolver.hasLocationPermission(context)) {
                pendingLocationPermissionAction = "toggle"
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
              } else {
                onToggleUseDeviceLocation(checked)
              }
            },
            modifier = Modifier.testTag("use_device_location_switch"),
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
              ),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              onUserActivity()
              if (!DeviceLocationResolver.hasLocationPermission(context)) {
                pendingLocationPermissionAction = "detect"
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
              } else {
                onDetectDeviceLocation()
              }
            },
            enabled = !isResolvingDeviceLocation,
            border = androidx.compose.foundation.BorderStroke(1.dp, palette.accentBright.copy(alpha = 0.65f)),
            modifier = Modifier.height(48.dp).testTag("detect_device_location_button"),
          ) {
            if (isResolvingDeviceLocation) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = palette.accentBright,
                strokeWidth = 2.dp,
              )
              Spacer(Modifier.width(6.dp))
              Text(
                tr(lang, "Zjišťuji polohu...", "Detecting location..."),
                color = palette.textPrimary,
                style = MaterialTheme.typography.labelMedium,
              )
            } else {
              Icon(
                Icons.Rounded.MyLocation,
                contentDescription = null,
                tint = palette.accentBright,
                modifier = Modifier.size(17.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(
                tr(lang, "Zjistit polohu", "Detect location"),
                color = palette.textPrimary,
                style = MaterialTheme.typography.labelMedium,
              )
            }
          }
          if (!deviceLocationError.isNullOrBlank()) {
            Text(
              text = deviceLocationError,
              style = MaterialTheme.typography.labelSmall,
              color = palette.statusDanger,
              modifier = Modifier.weight(1f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Spacer(Modifier.height(6.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = {
            onUserActivity()
            searchQuery = it
          },
          placeholder = {
            Text(
              tr(
                lang,
                "Hledat město kdekoliv na světě (např. London, Tokyo, Praha)",
                "Search any city worldwide (e.g. London, Tokyo, Prague)",
              ),
              style = MaterialTheme.typography.bodyMedium,
            )
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
          colors = textFieldColors(),
          modifier = Modifier.weight(1f).testTag("location_search_input"),
        )
        Button(
          onClick = { submitSearch() },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = palette.accent,
              contentColor = palette.onAccent,
            ),
          modifier = Modifier.height(52.dp).testTag("location_search_button"),
        ) {
          if (isSearching) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = palette.onAccent, strokeWidth = 2.dp)
          } else {
            Icon(Icons.Rounded.Search, contentDescription = tr(lang, "Hledat", "Search"))
            Spacer(Modifier.width(4.dp))
            Text(tr(lang, "Hledat", "Search"))
          }
        }
      }
    }

    @Composable
    fun RenderWeatherSavedAndPresetsBlock() {
      if (savedLocations.isNotEmpty()) {
        Text(
          text = "${tr(lang, "Uložená města", "Saved cities")} (${savedLocations.size})",
          style = MaterialTheme.typography.labelSmall,
          color = palette.textSecondary,
          fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(4.dp))
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          savedLocations.forEach { saved ->
            val isSelected =
              saved.name == currentLocation.name &&
                saved.latitude == currentLocation.latitude &&
                saved.longitude == currentLocation.longitude
            Row(
              modifier =
                Modifier.height(38.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (isSelected) palette.accent else palette.surface)
                  .border(
                    1.dp,
                    if (isSelected) palette.accentBright else palette.surfaceBorder,
                    RoundedCornerShape(8.dp),
                  )
                  .clickable { onSelectLocation(saved) }
                  .padding(start = 10.dp, end = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = saved.name,
                style = MaterialTheme.typography.labelMedium,
                color = if (isSelected) palette.onAccent else palette.textPrimary,
                maxLines = 1,
              )
              IconButton(
                onClick = { onRemoveSavedLocation(saved) },
                modifier = Modifier.size(32.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = tr(lang, "Odebrat město ${saved.name}", "Remove city ${saved.name}"),
                  tint = if (isSelected) palette.onAccent else palette.statusDanger,
                  modifier = Modifier.size(15.dp),
                )
              }
            }
          }
        }
        Spacer(Modifier.height(6.dp))
      }

      val combinedPresets =
        remember(weatherProvider) {
          if (weatherProvider == WeatherProvider.ALADIN) {
            WeatherLocation.CzechPresets + WeatherLocation.GlobalPresets
          } else {
            WeatherLocation.GlobalPresets + WeatherLocation.CzechPresets
          }
        }
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        combinedPresets.forEach { preset ->
          val isSelected = preset.name == currentLocation.name
          FilterChip(
            selected = isSelected,
            onClick = { onSelectLocation(preset) },
            label = { Text(preset.name, style = MaterialTheme.typography.bodyMedium) },
            leadingIcon =
              if (isSelected) {
                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
              } else null,
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = palette.accent,
                selectedLabelColor = palette.onAccent,
                containerColor = palette.surface,
                labelColor = palette.textSecondary,
              ),
          )
        }
      }

      if (searchError != null) {
        Spacer(Modifier.height(6.dp))
        Text(
          text = searchError,
          style = MaterialTheme.typography.bodyMedium,
          color = palette.statusDanger,
          modifier = Modifier.padding(vertical = 4.dp),
        )
      }
    }

    @Composable
    fun RenderWeatherResultRow(loc: WeatherLocation) {
      val isCurrent = loc.name == currentLocation.name && loc.latitude == currentLocation.latitude
      val isSaved = isLocationSaved(loc)
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isCurrent) palette.accent.copy(alpha = 0.25f) else palette.surface)
            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(8.dp))
            .clickable { onSelectLocation(loc) }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
          Text(loc.name, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
          Text(loc.region, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          OutlinedButton(
            onClick = {
              if (isSaved) onRemoveSavedLocation(loc) else onSaveLocation(loc)
            },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.height(38.dp),
          ) {
            Icon(
              imageVector = if (isSaved) Icons.Rounded.Check else Icons.Rounded.BookmarkAdd,
              contentDescription =
                if (isSaved) tr(lang, "Uloženo", "Saved") else tr(lang, "Uložit město", "Save city"),
              tint = if (isSaved) palette.statusSuccess else palette.accentBright,
              modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = if (isSaved) tr(lang, "Uloženo", "Saved") else tr(lang, "Uložit", "Save"),
              style = MaterialTheme.typography.labelSmall,
              color = if (isSaved) palette.statusSuccess else palette.accentBright,
            )
          }
          Text(
            text = if (isCurrent) tr(lang, "Vybráno", "Selected") else tr(lang, "Vybrat", "Select"),
            style = MaterialTheme.typography.labelMedium,
            color = if (isCurrent) palette.statusSuccess else palette.accentBright,
          )
        }
      }
    }

    @Composable
    fun RenderWeatherLocationCard(cardModifier: Modifier, useLazyResults: Boolean) {
      val cardStyleModifier =
        cardModifier
          .clip(RoundedCornerShape(10.dp))
          .background(palette.surfaceElevated.copy(alpha = 0.6f))
          .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
          .padding(10.dp)

      if (useLazyResults) {
        // Unified LazyColumn prevents upper controls from squeezing search results out of view on landscape screens
        LazyColumn(
          modifier = cardStyleModifier.testTag("weather_location_scroll_list"),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          item(key = "provider") { RenderWeatherProviderBlock() }
          item(key = "search") { RenderWeatherHeaderAndSearchBlock() }
          item(key = "presets") { RenderWeatherSavedAndPresetsBlock() }
          if (searchResults.isNotEmpty()) {
            item(key = "results_header") {
              Text(
                text = "${tr(lang, "Nalezená místa", "Search results")} (${searchResults.size})",
                style = MaterialTheme.typography.labelSmall,
                color = palette.accentBright,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 2.dp),
              )
            }
            items(
              items = searchResults,
              key = { "${it.name}_${it.latitude}_${it.longitude}" },
            ) { loc ->
              RenderWeatherResultRow(loc)
            }
          }
          item(key = "bottom_spacer") { Spacer(Modifier.height(6.dp)) }
        }
      } else {
        Column(
          modifier = cardStyleModifier,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          RenderWeatherProviderBlock()
          RenderWeatherHeaderAndSearchBlock()
          RenderWeatherSavedAndPresetsBlock()
          if (searchResults.isNotEmpty()) {
            Text(
              text = "${tr(lang, "Nalezená místa", "Search results")} (${searchResults.size})",
              style = MaterialTheme.typography.labelSmall,
              color = palette.accentBright,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(top = 2.dp),
            )
            Column(
              modifier = Modifier.fillMaxWidth().testTag("weather_location_results_column"),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              searchResults.forEach { loc ->
                RenderWeatherResultRow(loc)
              }
            }
          }
        }
      }
    }

    @Composable
    fun RenderWeatherMetricsCard(cardModifier: Modifier) {
      Column(
        modifier =
          cardModifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceElevated.copy(alpha = 0.6f))
            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(tr(lang, "Zobrazované hodnoty", "Displayed metrics"), style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)

        MetricToggleRow(
          label = tr(lang, "Teplota (°C)", "Temperature (°C)"),
          subtitle = tr(lang, "Hodinová křivka a denní min/max", "Hourly curve & daily min/max"),
          accentColor = weatherPalette.tempWarm,
          checked = toggles.showTemperature,
          testTag = "toggle_temperature",
          onCheckedChange = { checked -> onUpdateToggles { it.copy(showTemperature = checked) } },
        )
        MetricToggleRow(
          label = tr(lang, "Srážky – déšť (mm)", "Rain precipitation (mm)"),
          subtitle = tr(lang, "Sloupcový graf dešťových srážek", "Hourly rainfall bar chart"),
          accentColor = weatherPalette.rainBar,
          checked = toggles.showRain,
          testTag = "toggle_rain",
          onCheckedChange = { checked -> onUpdateToggles { it.copy(showRain = checked) } },
        )
        MetricToggleRow(
          label = tr(lang, "Sněžení (cm)", "Snowfall (cm)"),
          subtitle = tr(lang, "Hodinové úhrny sněhových srážek", "Hourly snowfall amounts"),
          accentColor = weatherPalette.snowBar,
          checked = toggles.showSnow,
          testTag = "toggle_snow",
          onCheckedChange = { checked -> onUpdateToggles { it.copy(showSnow = checked) } },
        )
        MetricToggleRow(
          label = tr(lang, "Tlak (hPa)", "Pressure (hPa)"),
          subtitle = tr(lang, "Přerušovaná křivka atmosférického tlaku", "Dashed atmospheric pressure curve"),
          accentColor = weatherPalette.pressureLine,
          checked = toggles.showPressure,
          testTag = "toggle_pressure",
          onCheckedChange = { checked -> onUpdateToggles { it.copy(showPressure = checked) } },
        )
      }
    }

    if (isNarrow) {
      Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        RenderWeatherLocationCard(Modifier.fillMaxWidth(), useLazyResults = false)
        RenderWeatherMetricsCard(Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
      }
    } else {
      Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        RenderWeatherLocationCard(Modifier.weight(1.2f).fillMaxHeight(), useLazyResults = true)
        RenderWeatherMetricsCard(Modifier.weight(0.8f).fillMaxHeight().verticalScroll(rememberScrollState()))
      }
    }
  }
}

@Composable
private fun MetricToggleRow(
  label: String,
  subtitle: String,
  accentColor: Color,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  val palette = LocalDashPalette.current
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(palette.surface)
        .border(1.dp, palette.surfaceBorder, RoundedCornerShape(8.dp))
        .clickable { onCheckedChange(!checked) }
        .padding(horizontal = 10.dp, vertical = 7.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.weight(1f),
    ) {
      Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(accentColor))
      Column {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary, fontWeight = FontWeight.Medium)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
      }
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = palette.onAccent,
          checkedTrackColor = palette.accent,
        ),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CameraSettingsTab(
  cameras: List<CameraSlot>,
  cameraDisplayCount: Int,
  cameraFullscreenDurationSec: Int,
  discoveredCount: Int,
  isScanning: Boolean,
  statusMessage: String?,
  recordingStorageSettings: RecordingStorageSettings,
  recordingStatuses: Map<Int, CameraRecordingRuntimeStatus>,
  recordedSegmentsCount: Int,
  recordingStorageStats: RecordingStorageStats,
  onUserActivity: () -> Unit,
  onUpdateFullscreenDurationSec: (Int) -> Unit,
  onOpenDiscoveryDialog: () -> Unit,
  onOpenGo2RtcDialog: () -> Unit,
  onOpenRecordingArchiveDialog: () -> Unit,
  onEditSlot: (CameraSlot) -> Unit,
  onClearSlot: (Int) -> Unit,
  onMoveSlot: (Int, Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val lang = LocalAppLanguage.current
  val palette = LocalDashPalette.current
  BoxWithConstraints(modifier = modifier) {
    val isNarrow = maxWidth < 620.dp

    @Composable
    fun RenderCameraToolsCard(cardModifier: Modifier) {
      Column(
        modifier =
          cardModifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceElevated.copy(alpha = 0.6f))
            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(tr(lang, "Vyhledávání kamer v síti", "Network Camera Discovery"), style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
        Text(
          text =
            tr(
              lang,
              "Přehledný výběr nalezených kamer a NVR kanálů (Hikvision, Tapo, ONVIF, EseeCloud, XMEye, Dahua, Reolink, RTSP/RTMP/HTTP).",
              "Browse discovered LAN cameras and NVR channels (Hikvision, Tapo, ONVIF, EseeCloud, XMEye, Dahua, Reolink, RTSP/RTMP/HTTP).",
            ),
          style = MaterialTheme.typography.bodySmall,
          color = palette.textSecondary,
        )

      Button(
        onClick = onOpenDiscoveryDialog,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = palette.accent,
            contentColor = palette.onAccent,
          ),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_camera_discovery_button"),
      ) {
        if (isScanning) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), color = palette.onAccent, strokeWidth = 2.dp)
        } else {
          Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(
          text =
            when {
              isScanning -> tr(lang, "Hledám kamery... (Otevřít přehled)", "Scanning cameras... (Open browser)")
              discoveredCount > 0 -> tr(lang, "Vyhledat kamery v síti ($discoveredCount nalezeno)", "Discover LAN cameras ($discoveredCount found)")
              else -> tr(lang, "Vyhledat kamery v síti", "Discover LAN cameras")
            },
          style = MaterialTheme.typography.titleMedium,
          color = palette.onAccent,
        )
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Rounded.OpenInFull, contentDescription = null, modifier = Modifier.size(16.dp))
      }

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onOpenGo2RtcDialog,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier.weight(1f).widthIn(min = 140.dp).height(52.dp).testTag("open_go2rtc_button"),
        ) {
          Icon(Icons.Rounded.SettingsEthernet, contentDescription = null, tint = palette.statusSuccess, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "go2rtc",
              style = MaterialTheme.typography.labelLarge,
              color = palette.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "SmartLife / LSC / Termux",
              style = MaterialTheme.typography.labelSmall,
              color = palette.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        // Recording Storage Location & Recorded MP4 Archive Entry
        OutlinedButton(
          onClick = onOpenRecordingArchiveDialog,
          border = androidx.compose.foundation.BorderStroke(1.dp, palette.accentBright.copy(alpha = 0.65f)),
          colors = ButtonDefaults.outlinedButtonColors(containerColor = palette.surface),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier.weight(1f).widthIn(min = 160.dp).height(52.dp).testTag("open_recording_archive_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.VideoLibrary,
            contentDescription = null,
            tint = palette.statusDanger,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${tr(lang, "Místo ukládání", "Recording Storage")} ($recordedSegmentsCount)",
              style = MaterialTheme.typography.labelLarge,
              color = palette.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (!recordingStorageSettings.isFolderConfigured) {
                  tr(lang, "Vyberte složku", "Choose folder")
                } else {
                  "${recordingStorageSettings.locationType.labelFor(lang)} · " +
                    RecordingRetentionPolicy.formatBytes(recordingStorageStats.usedByAppBytes)
                },
              style = MaterialTheme.typography.labelSmall,
              color = if (!recordingStorageSettings.isFolderConfigured) palette.statusWarning else palette.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(Modifier.width(4.dp))
          Icon(Icons.Rounded.SdStorage, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(16.dp))
        }
      }

      // Fullscreen Preview Duration Slider (10 s .. 10 min .. ∞)
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(palette.surface)
            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Rounded.Timer, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(17.dp))
            Text(
              text = tr(lang, "Délka náhledu", "Fullscreen Preview Duration"),
              style = MaterialTheme.typography.titleSmall,
              color = palette.textPrimary,
              fontWeight = FontWeight.Bold,
            )
          }
          Text(
            text = FullscreenPreviewDurationMath.formatDurationLabel(cameraFullscreenDurationSec, lang),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = palette.accentBright,
            modifier = Modifier.testTag("camera_fullscreen_duration_value"),
          )
        }
        Text(
          text =
            tr(
              lang,
              "Zobrazení přes celou obrazovku po klepnutí (∞ = do ručního zavření).",
              "Fullscreen duration after tap (∞ = until manually closed).",
            ),
          style = MaterialTheme.typography.labelSmall,
          color = palette.textSecondary,
        )
        val durationSliderIndex =
          FullscreenPreviewDurationMath.sliderIndexForSeconds(cameraFullscreenDurationSec)
        Slider(
          value = durationSliderIndex.toFloat(),
          onValueChange = { raw ->
            onUserActivity()
            val idx = raw.roundToInt().coerceIn(0, FullscreenPreviewDurationMath.LAST_SLIDER_INDEX)
            onUpdateFullscreenDurationSec(FullscreenPreviewDurationMath.secondsForSliderIndex(idx))
          },
          valueRange = 0f..FullscreenPreviewDurationMath.LAST_SLIDER_INDEX.toFloat(),
          steps = FullscreenPreviewDurationMath.LAST_SLIDER_INDEX - 1,
          colors =
            SliderDefaults.colors(
              thumbColor = palette.accentBright,
              activeTrackColor = palette.accent,
              inactiveTrackColor = palette.surfaceBorder,
            ),
          modifier = Modifier.fillMaxWidth().testTag("camera_fullscreen_duration_slider"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("10 s", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
          Text("1 min", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
          Text("5 min", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
          Text("10 min", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
          Text("∞", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.accentBright)
        }
      }

      if (!statusMessage.isNullOrBlank()) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(palette.surface)
              .border(1.dp, palette.surfaceBorder, RoundedCornerShape(8.dp))
              .padding(10.dp)
        ) {
          Text(
            text = statusMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.accentBright,
          )
        }
      }
      }
    }

    @Composable
    fun RenderCameraSlotsCard(cardModifier: Modifier, useLazySlots: Boolean) {
      val visibleSlots = cameras.take(cameraDisplayCount.coerceIn(0, 4))
      Column(
        modifier =
          cardModifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceElevated.copy(alpha = 0.6f))
            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
            .padding(10.dp)
      ) {
        Text(
          text =
            if (visibleSlots.size <= 1) {
              tr(lang, "Uspořádání kamery (1)", "Camera slot (1)")
            } else {
              tr(lang, "Uspořádání kamer (1–${visibleSlots.size})", "Camera slots (1–${visibleSlots.size})")
            },
          style = MaterialTheme.typography.titleMedium,
          color = palette.textPrimary,
        )
        Spacer(Modifier.height(6.dp))

        @Composable
        fun RenderCameraSlotRow(slot: CameraSlot) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surface)
                .border(1.dp, palette.surfaceBorder, RoundedCornerShape(8.dp))
                .clickable { onEditSlot(slot) }
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              modifier =
                Modifier.size(28.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(if (slot.isConfigured) palette.accent else palette.surfaceElevated),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "${slot.slotIndex + 1}",
                style = MaterialTheme.typography.labelMedium,
                color = if (slot.isConfigured) palette.onAccent else palette.textPrimary,
                fontWeight = FontWeight.Bold,
              )
            }

            val recRuntime = recordingStatuses[slot.slotIndex]
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = slot.name,
                  style = MaterialTheme.typography.bodyLarge,
                  color = palette.textPrimary,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (slot.recordingEnabled) {
                  val modeShort =
                    if (slot.recordingMode == RecordingMode.MOTION_EVENTS) {
                      "${tr(lang, "POHYB", "MOT")} ${slot.motionEventDurationMinutes}m"
                    } else {
                      "REC 15m"
                    }
                  Text(
                    text = "$modeShort · ${slot.recordingQuality.id.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (recRuntime?.isRecording == true) palette.statusDanger else palette.statusWarning,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                  )
                }
              }
              Text(
                text =
                  if (slot.recordingEnabled) {
                    val usedText =
                      recRuntime?.usedBytes?.takeIf { it > 0L }?.let {
                        " · ${RecordingRetentionPolicy.formatBytes(it)}"
                      }.orEmpty()
                    "${slot.maskedUrlDisplay(lang)}$usedText"
                  } else {
                    slot.maskedUrlDisplay(lang)
                  },
                style = MaterialTheme.typography.labelSmall,
                color = if (slot.isConfigured) palette.statusSuccess else palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            IconButton(
              onClick = { onMoveSlot(slot.slotIndex, slot.slotIndex - 1) },
              enabled = slot.slotIndex > 0,
            ) {
              Icon(
                Icons.Rounded.ArrowUpward,
                contentDescription = tr(lang, "Posunout doleva / nahoru", "Move up / left"),
                tint = if (slot.slotIndex > 0) palette.textPrimary else palette.textMuted,
              )
            }
            IconButton(
              onClick = { onMoveSlot(slot.slotIndex, slot.slotIndex + 1) },
              enabled = slot.slotIndex < visibleSlots.size - 1,
            ) {
              Icon(
                Icons.Rounded.ArrowDownward,
                contentDescription = tr(lang, "Posunout doprava / dolů", "Move down / right"),
                tint = if (slot.slotIndex < visibleSlots.size - 1) palette.textPrimary else palette.textMuted,
              )
            }
            IconButton(
              onClick = { onEditSlot(slot) },
              modifier = Modifier.testTag("edit_camera_${slot.slotIndex}"),
            ) {
              Icon(Icons.Rounded.Edit, contentDescription = tr(lang, "Upravit kameru", "Edit camera"), tint = palette.accentBright)
            }
            if (slot.isConfigured) {
              IconButton(onClick = { onClearSlot(slot.slotIndex) }) {
                Icon(Icons.Rounded.Delete, contentDescription = tr(lang, "Vymazat kameru", "Clear camera"), tint = palette.statusDanger)
              }
            }
          }
        }

        if (useLazySlots) {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            items(visibleSlots, key = { it.slotIndex }) { slot ->
              RenderCameraSlotRow(slot)
            }
          }
        } else {
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            visibleSlots.forEach { slot ->
              RenderCameraSlotRow(slot)
            }
          }
        }
      }
    }

    if (isNarrow) {
      Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        RenderCameraToolsCard(Modifier.fillMaxWidth())
        RenderCameraSlotsCard(Modifier.fillMaxWidth(), useLazySlots = false)
      }
    } else {
      Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        RenderCameraToolsCard(Modifier.weight(0.95f).fillMaxHeight().verticalScroll(rememberScrollState()))
        RenderCameraSlotsCard(Modifier.weight(1.05f).fillMaxHeight(), useLazySlots = true)
      }
    }
  }
}

private enum class CameraConnectionMode {
  RTSP,
  TAPO,
  IP_CAMERA,
  EXTENDED,
}

private val ExtendedStreamSchemes = listOf("rtsps", "rtmp", "rtmps", "udp", "rtp", "mms")

private fun defaultPortForScheme(scheme: String): String =
  when (scheme.lowercase()) {
    "http" -> "80"
    "https" -> "443"
    "rtsps" -> "7441"
    "rtmp" -> "1935"
    "rtmps" -> "443"
    "udp", "rtp" -> "5004"
    "mms" -> "1755"
    else -> "554"
  }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CameraEditDialog(
  slot: CameraSlot,
  onUserActivity: () -> Unit,
  onPauseInactivityTimer: (String, Boolean) -> Unit = { _, _ -> },
  onDismiss: () -> Unit,
  onSave: (CameraSlot) -> Unit,
) {
  val lang = LocalAppLanguage.current
  val palette = LocalDashPalette.current
  DisposableEffect(slot.slotIndex) {
    onPauseInactivityTimer("camera_edit_dialog_${slot.slotIndex}", true)
    onDispose { onPauseInactivityTimer("camera_edit_dialog_${slot.slotIndex}", false) }
  }

  val initialScheme = CameraSlot.extractScheme(slot.streamUrl, "rtsp")
  val initiallyHttp = initialScheme == "http" || initialScheme == "https"
  val initiallyExtended = initialScheme in ExtendedStreamSchemes
  val initiallyTapo =
    !initiallyHttp && !initiallyExtended && (
      slot.protocolLabel.contains("Tapo", ignoreCase = true) ||
        slot.streamUrl.contains("/stream1", ignoreCase = true) ||
        slot.streamUrl.contains("/stream2", ignoreCase = true)
      )

  var connectionMode by remember {
    mutableStateOf(
      when {
        initiallyHttp -> CameraConnectionMode.IP_CAMERA
        initiallyExtended -> CameraConnectionMode.EXTENDED
        initiallyTapo -> CameraConnectionMode.TAPO
        else -> CameraConnectionMode.RTSP
      }
    )
  }
  var useHttps by remember { mutableStateOf(initialScheme == "https") }
  var selectedExtendedScheme by remember {
    mutableStateOf(if (initiallyExtended) initialScheme else "rtmp")
  }
  var name by remember { mutableStateOf(slot.name) }
  var ipAddress by remember {
    mutableStateOf(CameraSlot.extractHost(slot.streamUrl, slot.onvifDeviceAddress))
  }
  var portText by remember {
    mutableStateOf(
      CameraSlot.extractPort(
        slot.streamUrl,
        when {
          initiallyHttp -> if (initialScheme == "https") "443" else "80"
          initiallyExtended -> defaultPortForScheme(initialScheme)
          initiallyTapo -> "554"
          else -> CameraSlot.DEFAULT_MANUAL_RTSP_PORT.toString()
        },
      )
    )
  }
  var selectedChannel by remember {
    mutableIntStateOf(CameraSlot.extractChannelZeroBased(slot.streamUrl, slot.slotIndex))
  }
  var selectedQuality by remember {
    mutableIntStateOf(CameraSlot.extractStreamQualityIndex(slot.streamUrl, 0))
  }
  var ipEndpointPath by remember {
    mutableStateOf(
      if (initiallyHttp) CameraSlot.extractPath(slot.streamUrl, "/video") else "/video"
    )
  }
  var tapoStreamPath by remember {
    mutableStateOf(
      if (initiallyTapo && slot.streamUrl.contains("/stream2", ignoreCase = true)) "/stream2" else "/stream1"
    )
  }
  var extendedPath by remember {
    mutableStateOf(
      if (initiallyExtended) CameraSlot.extractPath(slot.streamUrl, "/live/stream") else "/live/stream"
    )
  }
  var url by remember { mutableStateOf(slot.streamUrl) }
  var username by remember {
    mutableStateOf(
      if (!slot.isConfigured && slot.username.isBlank()) CameraSlot.DEFAULT_MANUAL_USERNAME
      else slot.username
    )
  }
  var password by remember { mutableStateOf(slot.password) }

  // Per-camera Recording & Motion Event Configuration State (edited in Nahrávání submenu)
  var showRecordingSubmenu by remember { mutableStateOf(false) }
  var recordingEnabled by remember { mutableStateOf(slot.recordingEnabled) }
  var recordingMode by remember { mutableStateOf(slot.recordingMode) }
  var recordingQuality by remember { mutableStateOf(slot.recordingQuality) }
  var recordingMaxSizeMb by remember { mutableIntStateOf(slot.recordingMaxSizeMb) }
  var recordingRetentionDays by remember { mutableIntStateOf(slot.recordingRetentionDays) }
  var motionSensitivity by remember {
    mutableIntStateOf(RecordingRetentionPolicy.normalizeMotionSensitivity(slot.motionSensitivity))
  }
  var motionDurationMinutes by remember {
    mutableIntStateOf(
      RecordingRetentionPolicy.normalizeMotionDurationMinutes(slot.motionEventDurationMinutes)
    )
  }

  fun defaultChannelPath(): String = "/ch${selectedChannel}_${selectedQuality}.264"

  fun activeSchemeFor(mode: CameraConnectionMode, httpsFlag: Boolean, extScheme: String): String =
    when (mode) {
      CameraConnectionMode.IP_CAMERA -> if (httpsFlag) "https" else "http"
      CameraConnectionMode.EXTENDED -> extScheme
      CameraConnectionMode.TAPO, CameraConnectionMode.RTSP -> "rtsp"
    }

  fun rebuildUrlFromIpAndPort(
    newIp: String = ipAddress,
    newPort: String = portText,
    overridePath: String? = null,
    targetMode: CameraConnectionMode = connectionMode,
    httpsFlag: Boolean = useHttps,
    extScheme: String = selectedExtendedScheme,
  ) {
    val activeScheme = activeSchemeFor(targetMode, httpsFlag, extScheme)
    val activePath =
      overridePath
        ?: when (targetMode) {
          CameraConnectionMode.IP_CAMERA -> ipEndpointPath.ifBlank { "/video" }
          CameraConnectionMode.TAPO -> tapoStreamPath.ifBlank { "/stream1" }
          CameraConnectionMode.EXTENDED ->
            if (activeScheme == "udp" || activeScheme == "rtp") "" else extendedPath.ifBlank { "/live/stream" }
          CameraConnectionMode.RTSP -> CameraSlot.extractPath(url, defaultChannelPath())
        }
    url =
      CameraSlot.buildManualStreamUrl(
        ipAddress = newIp,
        portText = newPort,
        path = activePath,
        isHttp = targetMode == CameraConnectionMode.IP_CAMERA,
        useHttps = targetMode == CameraConnectionMode.IP_CAMERA && httpsFlag,
        explicitScheme = activeScheme,
      )
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier =
        Modifier.fillMaxWidth(0.96f)
          .widthIn(max = 960.dp)
          .fillMaxHeight(0.94f)
          .heightIn(max = 720.dp)
          .imePadding()
          .pointerInput(Unit) {
            awaitPointerEventScope {
              while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                onUserActivity()
              }
            }
          },
      shape = RoundedCornerShape(16.dp),
      color = palette.surface,
      border = androidx.compose.foundation.BorderStroke(1.dp, palette.surfaceBorder),
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isNarrow = maxWidth < 620.dp

        Column(
          modifier = Modifier.fillMaxSize().padding(if (isNarrow) 10.dp else 14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          // Header: Title + Close, followed by wrapping FlowRow mode chips
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  tr(lang, "Upravit kameru ${slot.slotIndex + 1}", "Edit camera ${slot.slotIndex + 1}"),
                  style = MaterialTheme.typography.titleMedium,
                  color = palette.textPrimary,
                )
                Text(
                  when (connectionMode) {
                    CameraConnectionMode.IP_CAMERA ->
                      tr(
                        lang,
                        "IP / HTTP / HLS / DASH: zadejte IP a cestu (např. /video, /stream.m3u8, /snapshot.jpg)",
                        "IP / HTTP / HLS / DASH: enter IP and path (e.g. /video, /stream.m3u8, /snapshot.jpg)",
                      )
                    CameraConnectionMode.TAPO ->
                      tr(
                        lang,
                        "TP-Link Tapo: port 554, účet kamery z aplikace Tapo (Pokročilé nastavení → Účet kamery)",
                        "TP-Link Tapo: port 554, Camera Account from Tapo app (Advanced → Camera Account)",
                      )
                    CameraConnectionMode.EXTENDED ->
                      tr(
                        lang,
                        "Další protokoly: RTSPS (TLS), RTMP/RTMPS, UDP, RTP, MMS přímo přes LibVLC",
                        "Extended protocols: RTSPS (TLS), RTMP/RTMPS, UDP, RTP, MMS via LibVLC",
                      )
                    CameraConnectionMode.RTSP ->
                      tr(
                        lang,
                        "RTSP / Hikvision / Dahua / EseeCloud / XMEye / Reolink / Uniview / VIGI / LSC",
                        "RTSP / Hikvision / Dahua / EseeCloud / XMEye / Reolink / Uniview / VIGI / LSC",
                      )
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = palette.textSecondary,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Zavřít", "Close"), tint = palette.textSecondary)
              }
            }

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              FilterChip(
                selected = connectionMode == CameraConnectionMode.RTSP,
                onClick = {
                  onUserActivity()
                  connectionMode = CameraConnectionMode.RTSP
                  useHttps = false
                  if (portText in listOf("8080", "81", "443", "1935", "5004", "1755", "7441", "322")) {
                    portText = CameraSlot.DEFAULT_MANUAL_RTSP_PORT.toString()
                  }
                  if (ipAddress.isNotBlank()) {
                    rebuildUrlFromIpAndPort(
                      overridePath = defaultChannelPath(),
                      targetMode = CameraConnectionMode.RTSP,
                      httpsFlag = false,
                    )
                  } else if (url.startsWith("http", ignoreCase = true)) {
                    url = ""
                  }
                },
                label = { Text("RTSP", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) },
                leadingIcon =
                  if (connectionMode == CameraConnectionMode.RTSP) {
                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                  } else null,
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accent,
                    selectedLabelColor = palette.onAccent,
                  ),
                modifier = Modifier.height(48.dp).testTag("camera_mode_rtsp"),
              )

              FilterChip(
                selected = connectionMode == CameraConnectionMode.TAPO,
                onClick = {
                  onUserActivity()
                  connectionMode = CameraConnectionMode.TAPO
                  useHttps = false
                  if (portText.isBlank() || portText in listOf("80", "8080", "81", "443", "1935", "5004", "1755", "7441", "322")) {
                    portText = "554"
                  }
                  if (ipAddress.isNotBlank()) {
                    rebuildUrlFromIpAndPort(
                      newPort = portText,
                      overridePath = tapoStreamPath,
                      targetMode = CameraConnectionMode.TAPO,
                      httpsFlag = false,
                    )
                  }
                },
                label = { Text("TP-Link Tapo", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) },
                leadingIcon =
                  if (connectionMode == CameraConnectionMode.TAPO) {
                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                  } else null,
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accent,
                    selectedLabelColor = palette.onAccent,
                  ),
                modifier = Modifier.height(48.dp).testTag("camera_mode_tapo"),
              )

              FilterChip(
                selected = connectionMode == CameraConnectionMode.IP_CAMERA,
                onClick = {
                  onUserActivity()
                  connectionMode = CameraConnectionMode.IP_CAMERA
                  if (portText in listOf("1935", "5004", "1755", "7441", "322")) {
                    portText = if (useHttps) "443" else "80"
                  }
                  if (ipAddress.isNotBlank()) {
                    rebuildUrlFromIpAndPort(
                      overridePath = ipEndpointPath.ifBlank { "/video" },
                      targetMode = CameraConnectionMode.IP_CAMERA,
                    )
                  } else if (url.startsWith("rtsp", ignoreCase = true)) {
                    url = ""
                  }
                },
                label = {
                  Text(
                    tr(lang, "HTTP / HLS / IP", "HTTP / HLS / IP"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                  )
                },
                leadingIcon =
                  {
                    Icon(
                      imageVector = if (connectionMode == CameraConnectionMode.IP_CAMERA) Icons.Rounded.Check else Icons.Rounded.Language,
                      contentDescription = null,
                      modifier = Modifier.size(15.dp),
                    )
                  },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accent,
                    selectedLabelColor = palette.onAccent,
                  ),
                modifier = Modifier.height(48.dp).testTag("camera_mode_ip"),
              )

              FilterChip(
                selected = connectionMode == CameraConnectionMode.EXTENDED,
                onClick = {
                  onUserActivity()
                  connectionMode = CameraConnectionMode.EXTENDED
                  useHttps = false
                  if (portText in listOf("80", "554", "8080", "81") || portText.isBlank()) {
                    portText = defaultPortForScheme(selectedExtendedScheme)
                  }
                  if (ipAddress.isNotBlank()) {
                    rebuildUrlFromIpAndPort(
                      newPort = portText,
                      targetMode = CameraConnectionMode.EXTENDED,
                      extScheme = selectedExtendedScheme,
                    )
                  }
                },
                label = {
                  Text(
                    "RTSPS / RTMP / UDP",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                  )
                },
                leadingIcon =
                  if (connectionMode == CameraConnectionMode.EXTENDED) {
                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                  } else null,
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accent,
                    selectedLabelColor = palette.onAccent,
                  ),
                modifier = Modifier.height(48.dp).testTag("camera_mode_extended"),
              )

              FilterChip(
                selected = recordingEnabled,
                onClick = {
                  onUserActivity()
                  showRecordingSubmenu = true
                },
                label = {
                  Text(
                    text = tr(lang, "Nahrávání", "Recording"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                  )
                },
                leadingIcon =
                  {
                    Icon(
                      imageVector = Icons.Rounded.FiberManualRecord,
                      contentDescription = null,
                      tint = if (recordingEnabled) palette.statusDanger else palette.textMuted,
                      modifier = Modifier.size(14.dp),
                    )
                  },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.statusDanger.copy(alpha = 0.24f),
                    selectedLabelColor = palette.textPrimary,
                    containerColor = palette.surfaceElevated,
                    labelColor = palette.textSecondary,
                  ),
                border =
                  FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = recordingEnabled,
                    selectedBorderColor = palette.statusDanger,
                    borderColor = palette.surfaceBorder,
                  ),
                modifier = Modifier.height(48.dp).testTag("camera_recording_submenu_button"),
              )
            }
          }

          @Composable
          fun RenderLeftAddressFields(modifier: Modifier) {
            Column(
              modifier = modifier,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (connectionMode == CameraConnectionMode.IP_CAMERA) {
                FlowRow(
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  FilterChip(
                    selected = !useHttps,
                    onClick = {
                      onUserActivity()
                      useHttps = false
                      if (portText == "443") portText = "80"
                      if (ipAddress.isNotBlank()) rebuildUrlFromIpAndPort(httpsFlag = false)
                    },
                    label = { Text("HTTP", style = MaterialTheme.typography.labelSmall) },
                  )
                  FilterChip(
                    selected = useHttps,
                    onClick = {
                      onUserActivity()
                      useHttps = true
                      if (portText == "80" || portText.isBlank()) portText = "443"
                      if (ipAddress.isNotBlank()) rebuildUrlFromIpAndPort(httpsFlag = true)
                    },
                    label = { Text("HTTPS", style = MaterialTheme.typography.labelSmall) },
                  )
                }
              }

              if (connectionMode == CameraConnectionMode.EXTENDED) {
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  ExtendedStreamSchemes.forEach { scheme ->
                    FilterChip(
                      selected = selectedExtendedScheme == scheme,
                      onClick = {
                        onUserActivity()
                        selectedExtendedScheme = scheme
                        val nextPort = defaultPortForScheme(scheme)
                        portText = nextPort
                        if (ipAddress.isNotBlank()) {
                          rebuildUrlFromIpAndPort(
                            newPort = nextPort,
                            targetMode = CameraConnectionMode.EXTENDED,
                            extScheme = scheme,
                          )
                        }
                      },
                      label = { Text(scheme.uppercase(), style = MaterialTheme.typography.labelSmall) },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = palette.accent,
                          selectedLabelColor = palette.onAccent,
                        ),
                    )
                  }
                }
              }

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = ipAddress,
                  onValueChange = {
                    onUserActivity()
                    ipAddress = it
                    rebuildUrlFromIpAndPort(newIp = it)
                  },
                  label = {
                    Text(
                      if (connectionMode == CameraConnectionMode.IP_CAMERA || connectionMode == CameraConnectionMode.EXTENDED) {
                        tr(lang, "IP adresa / doména", "IP address / host")
                      } else {
                        tr(lang, "IP adresa", "IP address")
                      }
                    )
                  },
                  placeholder = { Text("192.168.1.50") },
                  singleLine = true,
                  colors = textFieldColors(),
                  modifier = Modifier.weight(1.5f).testTag("camera_manual_ip_input"),
                )
                OutlinedTextField(
                  value = portText,
                  onValueChange = {
                    onUserActivity()
                    val digits = it.filter { ch -> ch.isDigit() }.take(5)
                    portText = digits
                    if (ipAddress.isNotBlank()) {
                      rebuildUrlFromIpAndPort(newPort = digits)
                    }
                  },
                  label = { Text("Port") },
                  placeholder = {
                    Text(
                      when (connectionMode) {
                        CameraConnectionMode.IP_CAMERA -> "8080"
                        CameraConnectionMode.TAPO -> "554"
                        CameraConnectionMode.EXTENDED -> defaultPortForScheme(selectedExtendedScheme)
                        CameraConnectionMode.RTSP -> "80"
                      }
                    )
                  },
                  singleLine = true,
                  colors = textFieldColors(),
                  modifier = Modifier.weight(0.65f).testTag("camera_manual_port_input"),
                )
              }

              if (connectionMode == CameraConnectionMode.IP_CAMERA) {
                OutlinedTextField(
                  value = ipEndpointPath,
                  onValueChange = {
                    onUserActivity()
                    ipEndpointPath = it
                    if (ipAddress.isNotBlank()) {
                      rebuildUrlFromIpAndPort(overridePath = it)
                    }
                  },
                  label = { Text(tr(lang, "Cesta IP kamery (např. /video, /stream.m3u8)", "IP camera endpoint (e.g. /video, /stream.m3u8)")) },
                  placeholder = { Text("/video") },
                  singleLine = true,
                  colors = textFieldColors(),
                  modifier = Modifier.fillMaxWidth().testTag("camera_ip_path_input"),
                )
              } else if (connectionMode == CameraConnectionMode.EXTENDED && selectedExtendedScheme != "udp" && selectedExtendedScheme != "rtp") {
                OutlinedTextField(
                  value = extendedPath,
                  onValueChange = {
                    onUserActivity()
                    extendedPath = it
                    if (ipAddress.isNotBlank()) {
                      rebuildUrlFromIpAndPort(overridePath = it)
                    }
                  },
                  label = { Text(tr(lang, "Cesta streamu (např. /live/stream)", "Stream path (e.g. /live/stream)")) },
                  placeholder = { Text("/live/stream") },
                  singleLine = true,
                  colors = textFieldColors(),
                  modifier = Modifier.fillMaxWidth(),
                )
              }

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = username,
                  onValueChange = {
                    onUserActivity()
                    username = it
                  },
                  label = { Text(tr(lang, "Jméno", "Username")) },
                  placeholder = { Text("admin") },
                  singleLine = true,
                  colors = textFieldColors(),
                  modifier = Modifier.weight(1f).testTag("camera_manual_user_input"),
                )
                OutlinedTextField(
                  value = password,
                  onValueChange = {
                    onUserActivity()
                    password = it
                  },
                  label = { Text(tr(lang, "Heslo (volitelné)", "Password (optional)")) },
                  placeholder = { Text(tr(lang, "Bez hesla", "No password")) },
                  singleLine = true,
                  visualTransformation = PasswordVisualTransformation(),
                  colors = textFieldColors(),
                  modifier = Modifier.weight(1f).testTag("camera_manual_pass_input"),
                )
              }

              OutlinedTextField(
                value = name,
                onValueChange = {
                  onUserActivity()
                  name = it
                },
                label = { Text(tr(lang, "Název kamery", "Camera name")) },
                singleLine = true,
                colors = textFieldColors(),
                modifier = Modifier.fillMaxWidth(),
              )

              OutlinedTextField(
                value = url,
                onValueChange = {
                  onUserActivity()
                  url = it
                  val trimmed = it.trim()
                  val parsedScheme = CameraSlot.extractScheme(trimmed, "")
                  when {
                    parsedScheme == "http" || parsedScheme == "https" -> {
                      connectionMode = CameraConnectionMode.IP_CAMERA
                      useHttps = parsedScheme == "https"
                      ipEndpointPath = CameraSlot.extractPath(trimmed, ipEndpointPath)
                    }
                    parsedScheme in ExtendedStreamSchemes -> {
                      connectionMode = CameraConnectionMode.EXTENDED
                      selectedExtendedScheme = parsedScheme
                      extendedPath = CameraSlot.extractPath(trimmed, extendedPath)
                    }
                    parsedScheme == "rtsp" && (trimmed.contains("/stream1", true) || trimmed.contains("/stream2", true)) -> {
                      connectionMode = CameraConnectionMode.TAPO
                      tapoStreamPath = if (trimmed.contains("/stream2", true)) "/stream2" else "/stream1"
                    }
                    parsedScheme == "rtsp" -> {
                      connectionMode = CameraConnectionMode.RTSP
                      useHttps = false
                    }
                  }
                  val parsedHost = CameraSlot.extractHost(it)
                  if (parsedHost.isNotBlank()) ipAddress = parsedHost
                  val parsedPort = CameraSlot.extractPort(it, "")
                  if (parsedPort.isNotBlank()) portText = parsedPort
                  if (connectionMode == CameraConnectionMode.RTSP) {
                    selectedChannel = CameraSlot.extractChannelZeroBased(it, selectedChannel)
                    selectedQuality = CameraSlot.extractStreamQualityIndex(it, selectedQuality)
                  }
                },
                label = {
                  Text(
                    when (connectionMode) {
                      CameraConnectionMode.IP_CAMERA ->
                        tr(lang, "Kompletní adresa IP kamery (HTTP/HTTPS/HLS/DASH)", "Full IP camera URL (HTTP/HTTPS/HLS/DASH)")
                      CameraConnectionMode.TAPO ->
                        tr(lang, "Tapo RTSP URL", "Tapo RTSP URL")
                      CameraConnectionMode.EXTENDED ->
                        tr(lang, "Kompletní URL (${selectedExtendedScheme.uppercase()})", "Full URL (${selectedExtendedScheme.uppercase()})")
                      CameraConnectionMode.RTSP ->
                        tr(lang, "RTSP URL streamu", "RTSP stream URL")
                    }
                  )
                },
                placeholder = {
                  Text(
                    when (connectionMode) {
                      CameraConnectionMode.IP_CAMERA -> "http://192.168.1.50:8080/video"
                      CameraConnectionMode.TAPO -> "rtsp://192.168.1.50:554/stream1"
                      CameraConnectionMode.EXTENDED -> "${selectedExtendedScheme}://192.168.1.50:${defaultPortForScheme(selectedExtendedScheme)}/live/stream"
                      CameraConnectionMode.RTSP -> "rtsp://192.168.1.50:554/Streaming/Channels/101"
                    }
                  )
                },
                singleLine = true,
                colors = textFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("camera_manual_url_input"),
              )
            }
          }

          @Composable
          fun RenderRightPresetsCard(modifier: Modifier) {
            Column(
              modifier =
                modifier
                  .clip(RoundedCornerShape(10.dp))
                  .background(palette.surfaceElevated.copy(alpha = 0.6f))
                  .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
                  .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              when (connectionMode) {
                CameraConnectionMode.RTSP -> {
                  OutlinedButton(
                    onClick = {
                      onUserActivity()
                      portText = CameraSlot.DEFAULT_MANUAL_RTSP_PORT.toString()
                      username = CameraSlot.DEFAULT_MANUAL_USERNAME
                      password = ""
                      if (ipAddress.isNotBlank()) {
                        rebuildUrlFromIpAndPort(
                          newIp = ipAddress,
                          newPort = CameraSlot.DEFAULT_MANUAL_RTSP_PORT.toString(),
                          overridePath = defaultChannelPath(),
                          targetMode = CameraConnectionMode.RTSP,
                          httpsFlag = false,
                        )
                      }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("camera_manual_rtsp_preset_button"),
                  ) {
                    Text(
                      tr(lang, "Výchozí RTSP (port 80, admin, bez hesla)", "Default RTSP (port 80, admin, no pass)"),
                      style = MaterialTheme.typography.labelSmall,
                      color = palette.accentBright,
                    )
                  }

                  Text(tr(lang, "Kanál NVR (K1–K8)", "NVR Channel (K1–K8)"), style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                  FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    (0..7).forEach { ch ->
                      FilterChip(
                        selected = selectedChannel == ch,
                        onClick = {
                          onUserActivity()
                          selectedChannel = ch
                          url =
                            CameraSlot.applyChannelAndQuality(
                              streamUrl = url,
                              fallbackIp = ipAddress,
                              fallbackPort = portText,
                              channelZeroBased = ch,
                              qualityIndex = selectedQuality,
                            )
                          if (ipAddress.isBlank()) ipAddress = CameraSlot.extractHost(url)
                        },
                        label = { Text("K${ch + 1}", style = MaterialTheme.typography.labelSmall) },
                      )
                    }
                  }

                  FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    FilterChip(
                      selected = selectedQuality == 0,
                      onClick = {
                        onUserActivity()
                        selectedQuality = 0
                        url =
                          CameraSlot.applyChannelAndQuality(
                            streamUrl = url,
                            fallbackIp = ipAddress,
                            fallbackPort = portText,
                            channelZeroBased = selectedChannel,
                            qualityIndex = 0,
                          )
                        if (ipAddress.isBlank()) ipAddress = CameraSlot.extractHost(url)
                      },
                      label = { Text(tr(lang, "Hlavní stream (HD)", "Main stream (HD)"), style = MaterialTheme.typography.labelSmall) },
                    )
                    FilterChip(
                      selected = selectedQuality == 1,
                      onClick = {
                        onUserActivity()
                        selectedQuality = 1
                        url =
                          CameraSlot.applyChannelAndQuality(
                            streamUrl = url,
                            fallbackIp = ipAddress,
                            fallbackPort = portText,
                            channelZeroBased = selectedChannel,
                            qualityIndex = 1,
                          )
                        if (ipAddress.isBlank()) ipAddress = CameraSlot.extractHost(url)
                      },
                      label = { Text(tr(lang, "Vedlejší stream (SD)", "Sub stream (SD)"), style = MaterialTheme.typography.labelSmall) },
                    )
                  }

                  Text(
                    tr(lang, "Výrobci a šablony (Hikvision, Dahua, EseeCloud, Uniview, VIGI, LSC…)", "Brands & presets (Hikvision, Dahua, EseeCloud, Uniview, VIGI, LSC…)"),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                  )
                  FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    val go2RtcPath = "/kam${selectedChannel + 1}"
                    FilterChip(
                      selected = url.endsWith(go2RtcPath),
                      onClick = {
                        onUserActivity()
                        val targetHost = ipAddress.ifBlank { "127.0.0.1" }
                        val targetPort = if (ipAddress.isBlank() && portText == "80") "8554" else portText
                        ipAddress = targetHost
                        portText = targetPort
                        url = CameraSlot.buildManualStreamUrl(targetHost, targetPort, go2RtcPath, isHttp = false)
                      },
                      label = { Text("go2rtc ($go2RtcPath)", style = MaterialTheme.typography.labelSmall) },
                    )
                    RtspPathPreset.CommonPresets.filterNot { it.isHttp }.forEach { preset ->
                      val adjustedPresetPath =
                        CameraSlot.extractPath(
                          CameraSlot.applyChannelAndQuality(
                            streamUrl = "rtsp://host:554${preset.path}",
                            fallbackIp = "host",
                            fallbackPort = "554",
                            channelZeroBased = selectedChannel,
                            qualityIndex = selectedQuality,
                          ),
                          preset.path,
                        ).let { transformed ->
                          if (preset.path == "/stream1" || preset.path == "/stream2" || preset.path == "/unicast" || preset.path == "/h264Preview_01_sub" || preset.path == "/h264_stream") {
                            preset.path
                          } else {
                            transformed
                          }
                        }
                      FilterChip(
                        selected = url.endsWith(adjustedPresetPath),
                        onClick = {
                          onUserActivity()
                          val targetHost = ipAddress.ifBlank { "192.168.1.50" }
                          val targetPort =
                            if (preset.defaultPort != null && (portText == "80" || portText == "8554" || ipAddress.isBlank())) {
                              preset.defaultPort.toString()
                            } else {
                              portText.ifBlank { (preset.defaultPort ?: 554).toString() }
                            }
                          ipAddress = targetHost
                          portText = targetPort
                          url = CameraSlot.buildManualStreamUrl(targetHost, targetPort, adjustedPresetPath, isHttp = false)
                        },
                        label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                      )
                    }
                  }
                }

                CameraConnectionMode.TAPO -> {
                  Text(
                    text = "TP-Link Tapo (RTSP :554 · ONVIF :2020)",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Box(
                    modifier =
                      Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.surfaceBorder, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                  ) {
                    Text(
                      text =
                        tr(
                          lang,
                          "V aplikaci Tapo otevřete Nastavení kamery → Pokročilé nastavení → Účet kamery a vytvořte přihlašovací jméno a heslo. Toto jméno a heslo zadejte vlevo (ne přihlášení k TP-Link ID).",
                          "In the Tapo app go to Device Settings → Advanced Settings → Camera Account and create a username & password. Enter that Camera Account here (not your TP-Link cloud login).",
                        ),
                      style = MaterialTheme.typography.labelSmall,
                      color = palette.textSecondary,
                    )
                  }
                  FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    RtspPathPreset.TapoPresets.forEach { preset ->
                      val isSelected = tapoStreamPath.equals(preset.path, ignoreCase = true)
                      FilterChip(
                        selected = isSelected,
                        onClick = {
                          onUserActivity()
                          val targetHost = ipAddress.ifBlank { "192.168.1.50" }
                          ipAddress = targetHost
                          portText = "554"
                          tapoStreamPath = preset.path
                          rebuildUrlFromIpAndPort(
                            newIp = targetHost,
                            newPort = "554",
                            overridePath = preset.path,
                            targetMode = CameraConnectionMode.TAPO,
                          )
                        },
                        label = { Text(preset.label, style = MaterialTheme.typography.labelMedium) },
                        colors =
                          FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent,
                          ),
                        modifier = Modifier.height(48.dp),
                      )
                    }
                  }
                }

                CameraConnectionMode.IP_CAMERA -> {
                  Text(
                    tr(lang, "Šablony HTTP / HTTPS / MJPEG / HLS / DASH", "HTTP / HTTPS / MJPEG / HLS / DASH presets"),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                  )
                  Text(
                    tr(
                      lang,
                      "Podporuje živý MJPEG (/video, /mjpeg), HLS (.m3u8), MPEG-DASH (.mpd), HTTP-FLV (.flv) i periodické snímky (.jpg, /capture).",
                      "Supports live MJPEG (/video, /mjpeg), HLS (.m3u8), MPEG-DASH (.mpd), HTTP-FLV (.flv), and snapshots (.jpg, /capture).",
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                  )

                  FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    RtspPathPreset.IpCameraPresets.forEach { preset ->
                      val isSelected = ipEndpointPath.equals(preset.path, ignoreCase = true)
                      FilterChip(
                        selected = isSelected,
                        onClick = {
                          onUserActivity()
                          val targetHost = ipAddress.ifBlank { "192.168.1.50" }
                          val targetPort = (preset.defaultPort ?: 80).toString()
                          ipAddress = targetHost
                          portText = targetPort
                          ipEndpointPath = preset.path
                          rebuildUrlFromIpAndPort(
                            newIp = targetHost,
                            newPort = targetPort,
                            overridePath = preset.path,
                            targetMode = CameraConnectionMode.IP_CAMERA,
                          )
                        },
                        label = {
                          Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        },
                        colors =
                          FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent,
                          ),
                      )
                    }
                  }
                }

                CameraConnectionMode.EXTENDED -> {
                  Text(
                    tr(lang, "Šablony RTSPS / RTMP / UDP / RTP / MMS", "RTSPS / RTMP / UDP / RTP / MMS presets"),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                  )
                  Text(
                    tr(
                      lang,
                      "Pro kamery UniFi Protect (RTSPS :7441), Reolink RTMP (:1935), multicast MPEG-TS (UDP/RTP) a MMS streamy.",
                      "For UniFi Protect (RTSPS :7441), Reolink RTMP (:1935), MPEG-TS multicast (UDP/RTP), and MMS cameras.",
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                  )
                  FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    RtspPathPreset.ExtendedProtocolPresets.forEach { preset ->
                      val isSelected =
                        selectedExtendedScheme == preset.scheme &&
                          (preset.path.isEmpty() || extendedPath.equals(preset.path, ignoreCase = true))
                      FilterChip(
                        selected = isSelected,
                        onClick = {
                          onUserActivity()
                          val targetHost = ipAddress.ifBlank { "192.168.1.50" }
                          val targetPort = (preset.defaultPort ?: 1935).toString()
                          selectedExtendedScheme = preset.scheme
                          extendedPath = preset.path
                          ipAddress = targetHost
                          portText = targetPort
                          rebuildUrlFromIpAndPort(
                            newIp = targetHost,
                            newPort = targetPort,
                            overridePath = preset.path,
                            targetMode = CameraConnectionMode.EXTENDED,
                            extScheme = preset.scheme,
                          )
                        },
                        label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                        colors =
                          FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent,
                          ),
                      )
                    }
                  }
                }
              }
            }
          }

          if (isNarrow) {
            Column(
              modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              RenderLeftAddressFields(Modifier.fillMaxWidth())
              RenderRightPresetsCard(Modifier.fillMaxWidth())
            }
          } else {
            Row(
              modifier = Modifier.weight(1f).fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              RenderLeftAddressFields(Modifier.weight(1.1f).fillMaxHeight().verticalScroll(rememberScrollState()))
              RenderRightPresetsCard(Modifier.weight(0.95f).fillMaxHeight().verticalScroll(rememberScrollState()))
            }
          }

          HorizontalDivider(color = palette.surfaceBorder)

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
              Text(tr(lang, "Zrušit", "Cancel"), color = palette.textSecondary)
            }
            Spacer(Modifier.width(8.dp))
            Button(
              onClick = {
                val activeScheme = activeSchemeFor(connectionMode, useHttps, selectedExtendedScheme)
                val isIpMode = connectionMode == CameraConnectionMode.IP_CAMERA
                val rawOrBuilt =
                  url.trim().ifBlank {
                    CameraSlot.buildManualStreamUrl(
                      ipAddress = ipAddress,
                      portText = portText,
                      path =
                        when (connectionMode) {
                          CameraConnectionMode.IP_CAMERA -> ipEndpointPath.ifBlank { "/video" }
                          CameraConnectionMode.TAPO -> tapoStreamPath
                          CameraConnectionMode.EXTENDED ->
                            if (activeScheme == "udp" || activeScheme == "rtp") "" else extendedPath.ifBlank { "/live/stream" }
                          CameraConnectionMode.RTSP -> defaultChannelPath()
                        },
                      isHttp = isIpMode,
                      useHttps = isIpMode && useHttps,
                      explicitScheme = activeScheme,
                    )
                  }
                val resolvedUrl =
                  CameraSlot.normalizeManualUrl(
                    rawInput = rawOrBuilt,
                    defaultIsHttp = isIpMode,
                    useHttps = isIpMode && useHttps,
                    defaultScheme = activeScheme,
                  )
                val resolvedScheme = CameraSlot.extractScheme(resolvedUrl, activeScheme)
                val resolvedProtocolLabel =
                  when {
                    resolvedScheme == "http" || resolvedScheme == "https" -> "HTTP/IP"
                    connectionMode == CameraConnectionMode.TAPO -> "TP-Link Tapo"
                    resolvedScheme in ExtendedStreamSchemes -> resolvedScheme.uppercase()
                    else -> "RTSP"
                  }
                val resolvedHost = CameraSlot.extractHost(resolvedUrl, ipAddress)
                onSave(
                  slot.copy(
                    name = name.trim().ifBlank { "${tr(lang, "Kamera", "Camera")} ${slot.slotIndex + 1}" },
                    streamUrl = resolvedUrl,
                    username = username.trim(),
                    password = password,
                    onvifDeviceAddress = resolvedHost,
                    protocolLabel = resolvedProtocolLabel,
                    recordingEnabled = recordingEnabled,
                    recordingQualityId = recordingQuality.id,
                    recordingMaxSizeMb = recordingMaxSizeMb,
                    recordingRetentionDays = recordingRetentionDays,
                    recordingModeId = recordingMode.id,
                    motionSensitivity = motionSensitivity,
                    motionEventDurationMinutes = motionDurationMinutes,
                  )
                )
              },
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = palette.accent,
                  contentColor = palette.onAccent,
                ),
              modifier = Modifier.height(48.dp).testTag("camera_save_button"),
            ) {
              Text(tr(lang, "Uložit kameru", "Save camera"))
            }
          }
        }
      }
    }

    if (showRecordingSubmenu) {
      CameraRecordingSubmenuDialog(
        slotIndex = slot.slotIndex,
        cameraName = name,
        initialEnabled = recordingEnabled,
        initialMode = recordingMode,
        initialQuality = recordingQuality,
        initialMaxSizeMb = recordingMaxSizeMb,
        initialRetentionDays = recordingRetentionDays,
        initialMotionSensitivity = motionSensitivity,
        initialMotionDurationMinutes = motionDurationMinutes,
        onUserActivity = onUserActivity,
        onConfirm = { en, md, ql, maxMb, days, sens, durMin ->
          recordingEnabled = en
          recordingMode = md
          recordingQuality = ql
          recordingMaxSizeMb = maxMb
          recordingRetentionDays = days
          motionSensitivity = sens
          motionDurationMinutes = durMin
          showRecordingSubmenu = false
        },
        onPauseInactivityTimer = onPauseInactivityTimer,
        onDismiss = {
          onUserActivity()
          showRecordingSubmenu = false
        },
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NvrSetupDialog(
  initialIp: String,
  onUserActivity: () -> Unit,
  onPauseInactivityTimer: (String, Boolean) -> Unit = { _, _ -> },
  onDismiss: () -> Unit,
  onConnect: (String, NvrProtocolPreset, Int, String, String, List<Int>, (Boolean, String) -> Unit) -> Unit,
) {
  val lang = LocalAppLanguage.current
  val palette = LocalDashPalette.current
  DisposableEffect(Unit) {
    onPauseInactivityTimer("nvr_setup_dialog", true)
    onDispose { onPauseInactivityTimer("nvr_setup_dialog", false) }
  }
  var selectedPreset by remember { mutableStateOf(NvrProtocolPreset.ESEECLOUD_JOOAN) }
  var ipAddress by remember { mutableStateOf(initialIp) }
  var rtspPortText by remember { mutableStateOf("554") }
  var username by remember { mutableStateOf("admin") }
  var password by remember { mutableStateOf("") }
  var selectedChannels by remember { mutableStateOf(listOf(0, 1, 2, 3)) }
  var isConnecting by remember { mutableStateOf(false) }
  var feedbackMsg by remember { mutableStateOf<String?>(null) }
  var feedbackSuccess by remember { mutableStateOf(false) }

  fun toggleSpecificChannel(ch: Int) {
    onUserActivity()
    selectedChannels =
      if (ch in selectedChannels) {
        if (selectedChannels.size > 1) selectedChannels - ch else selectedChannels
      } else {
        if (selectedChannels.size < 4) {
          (selectedChannels + ch).sorted()
        } else {
          (selectedChannels.drop(1) + ch).sorted()
        }
      }
  }

  Dialog(
    onDismissRequest = { if (!isConnecting) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier =
        Modifier.fillMaxWidth(0.96f)
          .widthIn(max = 940.dp)
          .fillMaxHeight(0.94f)
          .heightIn(max = 700.dp)
          .imePadding()
          .pointerInput(Unit) {
            awaitPointerEventScope {
              while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                onUserActivity()
              }
            }
          },
      shape = RoundedCornerShape(16.dp),
      color = palette.surface,
      border = androidx.compose.foundation.BorderStroke(1.dp, palette.surfaceBorder),
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isNarrow = maxWidth < 620.dp

        Column(
          modifier = Modifier.fillMaxSize().padding(if (isNarrow) 10.dp else 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                tr(lang, "Přidat NVR (Hikvision, Dahua, EseeCloud a všechny ostatní)", "Add NVR (Hikvision, Dahua, EseeCloud & all others)"),
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
              )
              Text(
                tr(
                  lang,
                  "Hikvision / Dahua / EseeCloud / XMEye / Reolink / Uniview / VIGI / Tapo / ONVIF / Synology / LSC",
                  "Hikvision / Dahua / EseeCloud / XMEye / Reolink / Uniview / VIGI / Tapo / ONVIF / Synology / LSC",
                ),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(onClick = { if (!isConnecting) onDismiss() }, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Zavřít", "Close"), tint = palette.textSecondary)
            }
          }

          @Composable
          fun RenderNvrLeftInputs(modifier: Modifier) {
            Column(
              modifier = modifier,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = ipAddress,
                  onValueChange = {
                    onUserActivity()
                    ipAddress = it
                  },
                  label = { Text(tr(lang, "IP adresa NVR / kamery", "NVR / camera IP address")) },
                  placeholder = { Text("192.168.1.50") },
                  singleLine = true,
                  colors = textFieldColors(),
                  modifier = Modifier.weight(1.6f).testTag("nvr_ip_input"),
                )
                OutlinedTextField(
                  value = rtspPortText,
                  onValueChange = {
                    onUserActivity()
                    rtspPortText = it.filter { ch -> ch.isDigit() }
                  },
                  label = { Text(tr(lang, "Port", "Port")) },
                  singleLine = true,
                  colors = textFieldColors(),
                  modifier = Modifier.weight(0.8f),
                )
              }

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = username,
                  onValueChange = {
                    onUserActivity()
                    username = it
                  },
                  label = { Text(tr(lang, "Jméno NVR", "NVR username")) },
                  singleLine = true,
                  colors = textFieldColors(),
                  modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                  value = password,
                  onValueChange = {
                    onUserActivity()
                    password = it
                  },
                  label = { Text(tr(lang, "Heslo NVR", "NVR password")) },
                  singleLine = true,
                  visualTransformation = PasswordVisualTransformation(),
                  colors = textFieldColors(),
                  modifier = Modifier.weight(1f),
                )
              }

              Text(
                tr(
                  lang,
                  "Tip: Výchozí RTSP port pro Hikvision / Dahua / EseeCloud / XMEye / Reolink / Uniview / VIGI je 554, UniFi Protect používá 7441 a LSC/Tuya bridge 8554.",
                  "Tip: Default RTSP port for Hikvision / Dahua / EseeCloud / XMEye / Reolink / Uniview / VIGI is 554; UniFi Protect uses 7441 and LSC/Tuya bridge uses 8554.",
                ),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
              )
            }
          }

          @Composable
          fun RenderNvrRightPresets(modifier: Modifier) {
            Column(
              modifier =
                modifier
                  .clip(RoundedCornerShape(10.dp))
                  .background(palette.surfaceElevated.copy(alpha = 0.6f))
                  .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
                  .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(tr(lang, "Protokol / výrobce NVR", "NVR protocol / brand"), style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                NvrProtocolPreset.entries.forEach { preset ->
                  FilterChip(
                    selected = selectedPreset == preset,
                    onClick = {
                      onUserActivity()
                      selectedPreset = preset
                      rtspPortText = preset.defaultRtspPort.toString()
                    },
                    label = { Text(preset.labelFor(lang), style = MaterialTheme.typography.labelSmall) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent,
                      ),
                  )
                }
              }

              Text(tr(lang, "Rychlá sada kanálů", "Quick channel batch"), style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                FilterChip(
                  selected = selectedChannels == listOf(0, 1, 2, 3),
                  onClick = {
                    onUserActivity()
                    selectedChannels = listOf(0, 1, 2, 3)
                  },
                  label = { Text(tr(lang, "Kanály 1–4", "Channels 1–4"), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                  selected = selectedChannels == listOf(4, 5, 6, 7),
                  onClick = {
                    onUserActivity()
                    selectedChannels = listOf(4, 5, 6, 7)
                  },
                  label = { Text(tr(lang, "Kanály 5–8", "Channels 5–8"), style = MaterialTheme.typography.labelSmall) },
                )
              }

              Text(
                tr(lang, "Nebo vyberte konkrétní kanály (1–4):", "Or select specific channels (1–4):"),
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
              )
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                (0..7).forEach { ch ->
                  val isSelected = ch in selectedChannels
                  FilterChip(
                    selected = isSelected,
                    onClick = { toggleSpecificChannel(ch) },
                    label = { Text("K${ch + 1}", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon =
                      if (isSelected) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(13.dp)) }
                      } else null,
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent,
                      ),
                    modifier = Modifier.testTag("nvr_channel_${ch}"),
                  )
                }
              }

              val mappingSummary =
                selectedChannels.mapIndexed { idx, ch ->
                  val camPrefix = tr(lang, "Kam", "Cam")
                  "K${ch + 1} → $camPrefix ${idx + 1}"
                }.joinToString(" · ")
              Text(
                text = "${tr(lang, "Mapování", "Mapping")}: $mappingSummary",
                style = MaterialTheme.typography.labelSmall,
                color = palette.accentBright,
              )

              if (!feedbackMsg.isNullOrBlank()) {
                Text(
                  text = feedbackMsg.orEmpty(),
                  style = MaterialTheme.typography.bodyMedium,
                  color = if (feedbackSuccess) palette.statusSuccess else palette.statusDanger,
                )
              }
            }
          }

          if (isNarrow) {
            Column(
              modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              RenderNvrLeftInputs(Modifier.fillMaxWidth())
              RenderNvrRightPresets(Modifier.fillMaxWidth())
            }
          } else {
            Row(
              modifier = Modifier.weight(1f).fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              RenderNvrLeftInputs(Modifier.weight(0.9f).fillMaxHeight().verticalScroll(rememberScrollState()))
              RenderNvrRightPresets(Modifier.weight(1.1f).fillMaxHeight().verticalScroll(rememberScrollState()))
            }
          }

          HorizontalDivider(color = palette.surfaceBorder)

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TextButton(onClick = onDismiss, enabled = !isConnecting, modifier = Modifier.height(48.dp)) {
              Text(tr(lang, "Zrušit", "Cancel"), color = palette.textSecondary)
            }
            Spacer(Modifier.width(8.dp))
            Button(
              onClick = {
                onUserActivity()
                isConnecting = true
                feedbackMsg = null
                val port = rtspPortText.toIntOrNull() ?: selectedPreset.defaultRtspPort
                onConnect(
                  ipAddress.trim(),
                  selectedPreset,
                  port,
                  username.trim(),
                  password,
                  selectedChannels,
                ) { ok, msg ->
                  isConnecting = false
                  feedbackSuccess = ok
                  feedbackMsg = msg
                  if (ok) onDismiss()
                }
              },
              enabled = !isConnecting && ipAddress.isNotBlank() && selectedChannels.isNotEmpty(),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = palette.accent,
                  contentColor = palette.onAccent,
                ),
              modifier = Modifier.height(48.dp).testTag("nvr_connect_button"),
            ) {
              if (isConnecting) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = palette.onAccent, strokeWidth = 2.dp)
                Spacer(Modifier.width(6.dp))
                Text(tr(lang, "Připojuji...", "Connecting..."))
              } else {
                Text(
                  tr(
                    lang,
                    "Připojit (${selectedChannels.size})",
                    "Connect (${selectedChannels.size})",
                  )
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Go2RtcBridgeDialog(
  initialNvrIp: String,
  onUserActivity: () -> Unit,
  onPauseInactivityTimer: (String, Boolean) -> Unit = { _, _ -> },
  onDismiss: () -> Unit,
  onImportStreams: (String, Int, Int, (Boolean, String) -> Unit) -> Unit,
  onRegisterEseeCloud: (String, Int, Int, String, Int, String, String, List<Int>, Int, (Boolean, String) -> Unit) -> Unit,
  onRegisterTuya: (String, Int, Int, Int, String, TuyaRegion, TuyaAuthMode, String, String, String, String, String, String, Boolean, (Boolean, String) -> Unit) -> Unit,
) {
  val lang = LocalAppLanguage.current
  val palette = LocalDashPalette.current
  val context = LocalContext.current
  DisposableEffect(Unit) {
    onPauseInactivityTimer("go2rtc_bridge_dialog", true)
    onDispose { onPauseInactivityTimer("go2rtc_bridge_dialog", false) }
  }
  var goHost by remember { mutableStateOf("127.0.0.1") }
  var apiPortText by remember { mutableStateOf("1984") }
  var rtspPortText by remember { mutableStateOf("8554") }

  var sourceType by remember { mutableStateOf(Go2RtcBridgeSourceType.ESEECLOUD) }

  // EseeCloud NVR state
  var nvrIp by remember { mutableStateOf(initialNvrIp) }
  var nvrBubblePort by remember { mutableIntStateOf(80) }
  var username by remember { mutableStateOf("admin") }
  var password by remember { mutableStateOf("") }
  var selectedChannels by remember { mutableStateOf(listOf(0, 1, 2, 3)) }
  var streamQuality by remember { mutableIntStateOf(1) } // 1 = Sub-stream, 0 = Main HD

  // Tuya / SmartLife / LSC state
  var tuyaTargetSlot by remember { mutableIntStateOf(0) }
  var tuyaStreamName by remember { mutableStateOf("smartlife_1") }
  var tuyaRegion by remember { mutableStateOf(TuyaRegion.EU) }
  var tuyaAuthMode by remember { mutableStateOf(TuyaAuthMode.CLOUD_OPENAPI) }
  var tuyaDeviceId by remember { mutableStateOf("") }
  var tuyaEmail by remember { mutableStateOf("") }
  var tuyaPassword by remember { mutableStateOf("") }
  var tuyaUid by remember { mutableStateOf("") }
  var tuyaClientId by remember { mutableStateOf("") }
  var tuyaClientSecret by remember { mutableStateOf("") }
  var tuyaUseSubStream by remember { mutableStateOf(true) }

  var isWorking by remember { mutableStateOf(false) }
  var feedbackMsg by remember { mutableStateOf<String?>(null) }
  var feedbackSuccess by remember { mutableStateOf(false) }

  val apiPort = apiPortText.toIntOrNull() ?: 1984
  val rtspPort = rtspPortText.toIntOrNull() ?: 8554

  fun buildActiveYaml(): String =
    when (sourceType) {
      Go2RtcBridgeSourceType.ESEECLOUD ->
        Go2RtcClient.buildEseeCloudGo2RtcYaml(
          nvrIp = nvrIp,
          nvrPort = nvrBubblePort,
          username = username,
          password = password,
          channelsZeroBased = selectedChannels,
          streamQualityIndex = streamQuality,
          apiPort = apiPort,
          rtspPort = rtspPort,
        )
      Go2RtcBridgeSourceType.TUYA_SMARTLIFE ->
        Go2RtcClient.buildTuyaGo2RtcYaml(
          streamName = tuyaStreamName,
          region = tuyaRegion,
          authMode = tuyaAuthMode,
          deviceId = tuyaDeviceId,
          email = tuyaEmail,
          password = tuyaPassword,
          uid = tuyaUid,
          clientId = tuyaClientId,
          clientSecret = tuyaClientSecret,
          useSubStream = tuyaUseSubStream,
          apiPort = apiPort,
          rtspPort = rtspPort,
        )
    }

  val isPushEnabled =
    when (sourceType) {
      Go2RtcBridgeSourceType.ESEECLOUD ->
        !isWorking && nvrIp.isNotBlank() && selectedChannels.isNotEmpty()
      Go2RtcBridgeSourceType.TUYA_SMARTLIFE ->
        !isWorking &&
          tuyaDeviceId.isNotBlank() &&
          if (tuyaAuthMode == TuyaAuthMode.CLOUD_OPENAPI) {
            tuyaUid.isNotBlank() && tuyaClientId.isNotBlank() && tuyaClientSecret.isNotBlank()
          } else {
            tuyaEmail.isNotBlank() && tuyaPassword.isNotBlank()
          }
    }

  fun toggleChannel(ch: Int) {
    onUserActivity()
    selectedChannels =
      if (ch in selectedChannels) {
        if (selectedChannels.size > 1) selectedChannels - ch else selectedChannels
      } else {
        if (selectedChannels.size < 4) {
          (selectedChannels + ch).sorted()
        } else {
          (selectedChannels.drop(1) + ch).sorted()
        }
      }
  }

  fun copyToClipboard(label: String, text: String, successNote: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    feedbackSuccess = true
    feedbackMsg = successNote
  }

  Dialog(
    onDismissRequest = { if (!isWorking) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier =
        Modifier.fillMaxWidth(0.96f)
          .widthIn(max = 940.dp)
          .fillMaxHeight(0.94f)
          .heightIn(max = 720.dp)
          .imePadding()
          .pointerInput(Unit) {
            awaitPointerEventScope {
              while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                onUserActivity()
              }
            }
          },
      shape = RoundedCornerShape(16.dp),
      color = palette.surface,
      border = androidx.compose.foundation.BorderStroke(1.dp, palette.surfaceBorder),
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isNarrow = maxWidth < 620.dp

        Column(
          modifier = Modifier.fillMaxSize().padding(if (isNarrow) 10.dp else 14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          // Header Bar
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                tr(lang, "go2rtc most (Telefon / Termux / Home Assistant)", "go2rtc bridge (Phone / Termux / Home Assistant)"),
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
              )
              Text(
                if (sourceType == Go2RtcBridgeSourceType.ESEECLOUD) {
                  tr(
                    lang,
                    "Převádí nativní protokol EseeCloud bubble:// do RTSP pro CamPanel",
                    "Bridges native EseeCloud bubble:// protocol to RTSP for CamPanel",
                  )
                } else {
                  tr(
                    lang,
                    "Převádí kamery Tuya / SmartLife / LSC Smart Connect (tuya://) na RTSP (vyžaduje go2rtc 1.9.13+)",
                    "Bridges Tuya / SmartLife / LSC Smart Connect cameras (tuya://) to RTSP (requires go2rtc 1.9.13+)",
                  )
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(onClick = { if (!isWorking) onDismiss() }, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Zavřít", "Close"), tint = palette.textSecondary)
            }
          }

          @Composable
          fun RenderBridgeLeftPane(modifier: Modifier) {
            Column(
              modifier =
                modifier
                  .clip(RoundedCornerShape(10.dp))
                  .background(palette.surfaceElevated.copy(alpha = 0.6f))
                  .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
                  .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                tr(lang, "1. Adresa běžícího go2rtc", "1. Running go2rtc address"),
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                  value = goHost,
                  onValueChange = {
                    onUserActivity()
                    goHost = it
                  },
                  label = { Text("go2rtc IP") },
                  singleLine = true,
                  colors = textFieldColors(),
                  modifier = Modifier.weight(1.4f).testTag("go2rtc_host_input"),
                )
                OutlinedTextField(
                  value = apiPortText,
                  onValueChange = {
                    onUserActivity()
                    apiPortText = it.filter { ch -> ch.isDigit() }
                  },
                  label = { Text("API") },
                  singleLine = true,
                  colors = textFieldColors(),
                  modifier = Modifier.weight(0.75f),
                )
                OutlinedTextField(
                  value = rtspPortText,
                  onValueChange = {
                    onUserActivity()
                    rtspPortText = it.filter { ch -> ch.isDigit() }
                  },
                  label = { Text("RTSP") },
                  singleLine = true,
                  colors = textFieldColors(),
                  modifier = Modifier.weight(0.75f),
                )
              }

              OutlinedButton(
                onClick = {
                  onUserActivity()
                  isWorking = true
                  feedbackMsg = null
                  onImportStreams(goHost, apiPort, rtspPort) { ok, msg ->
                    isWorking = false
                    feedbackSuccess = ok
                    feedbackMsg = msg
                    if (ok) onDismiss()
                  }
                },
                enabled = !isWorking,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("go2rtc_import_button"),
              ) {
                Text(tr(lang, "Načíst běžící streamy z go2rtc", "Import running streams from go2rtc"), color = palette.statusSuccess, style = MaterialTheme.typography.labelMedium)
              }

              Text(
                if (sourceType == Go2RtcBridgeSourceType.ESEECLOUD) {
                  tr(lang, "Spuštění v Termuxu (EseeCloud):", "Run in Termux (EseeCloud):")
                } else {
                  tr(lang, "Spuštění v Termuxu (Tuya / SmartLife / LSC):", "Run in Termux (Tuya / SmartLife / LSC):")
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
              )

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                  onClick = {
                    onUserActivity()
                    val yaml = buildActiveYaml()
                    copyToClipboard(
                      "termux_cmd",
                      Go2RtcClient.buildTermuxInstallCommand(yaml),
                      tr(
                        lang,
                        "Příkaz pro Termux zkopírován do schránky. Vložte jej do Termuxu a spusťte.",
                        "Termux command copied to clipboard. Paste and run it in Termux.",
                      ),
                    )
                  },
                  modifier = Modifier.weight(1f).height(48.dp),
                ) {
                  Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(Modifier.width(5.dp))
                  Text(tr(lang, "Příkaz Termux", "Termux cmd"), style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                  onClick = {
                    onUserActivity()
                    copyToClipboard(
                      "go2rtc_yaml",
                      buildActiveYaml(),
                      tr(
                        lang,
                        "Konfigurace go2rtc.yaml zkopírována do schránky.",
                        "go2rtc.yaml configuration copied to clipboard.",
                      ),
                    )
                  },
                  modifier = Modifier.weight(1f).height(48.dp),
                ) {
                  Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(Modifier.width(5.dp))
                  Text("go2rtc.yaml", style = MaterialTheme.typography.labelSmall)
                }
              }
            }
          }

          @Composable
          fun RenderBridgeRightPane(modifier: Modifier) {
            Column(
              modifier =
                modifier
                  .clip(RoundedCornerShape(10.dp))
                  .background(palette.surfaceElevated.copy(alpha = 0.6f))
                  .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
                  .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                FilterChip(
                  selected = sourceType == Go2RtcBridgeSourceType.ESEECLOUD,
                  onClick = {
                    onUserActivity()
                    sourceType = Go2RtcBridgeSourceType.ESEECLOUD
                    feedbackMsg = null
                  },
                  label = { Text("EseeCloud (bubble://)", style = MaterialTheme.typography.labelSmall) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = palette.accent,
                      selectedLabelColor = palette.onAccent,
                    ),
                  modifier = Modifier.height(48.dp).testTag("go2rtc_mode_eseecloud"),
                )
                FilterChip(
                  selected = sourceType == Go2RtcBridgeSourceType.TUYA_SMARTLIFE,
                  onClick = {
                    onUserActivity()
                    sourceType = Go2RtcBridgeSourceType.TUYA_SMARTLIFE
                    feedbackMsg = null
                  },
                  label = { Text("Tuya / SmartLife / LSC", style = MaterialTheme.typography.labelSmall) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = palette.accent,
                      selectedLabelColor = palette.onAccent,
                    ),
                  modifier = Modifier.height(48.dp).testTag("go2rtc_mode_tuya"),
                )
              }

              if (sourceType == Go2RtcBridgeSourceType.ESEECLOUD) {
                Text(
                  tr(lang, "2. Parametry NVR EseeCloud (bubble://)", "2. EseeCloud NVR settings (bubble://)"),
                  style = MaterialTheme.typography.labelMedium,
                  color = palette.textPrimary,
                  fontWeight = FontWeight.SemiBold,
                )

                OutlinedTextField(
                  value = nvrIp,
                  onValueChange = {
                    onUserActivity()
                    nvrIp = it
                  },
                  label = { Text(tr(lang, "Místní IP adresa NVR", "Local NVR IP address")) },
                  placeholder = { Text("192.168.1.50") },
                  singleLine = true,
                  colors = textFieldColors(),
                  modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = username,
                    onValueChange = {
                      onUserActivity()
                      username = it
                    },
                    label = { Text(tr(lang, "Jméno NVR", "NVR username")) },
                    singleLine = true,
                    colors = textFieldColors(),
                    modifier = Modifier.weight(1f),
                  )
                  OutlinedTextField(
                    value = password,
                    onValueChange = {
                      onUserActivity()
                      password = it
                    },
                    label = { Text(tr(lang, "Heslo NVR", "NVR password")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = textFieldColors(),
                    modifier = Modifier.weight(1f),
                  )
                }

                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  listOf(80, 10000, 8080).forEach { p ->
                    FilterChip(
                      selected = nvrBubblePort == p,
                      onClick = {
                        onUserActivity()
                        nvrBubblePort = p
                      },
                      label = { Text("Port $p", style = MaterialTheme.typography.labelSmall) },
                    )
                  }
                  FilterChip(
                    selected = streamQuality == 1,
                    onClick = {
                      onUserActivity()
                      streamQuality = if (streamQuality == 1) 0 else 1
                    },
                    label = {
                      Text(
                        if (streamQuality == 1) tr(lang, "Sub (rychlý)", "Sub (fast)") else "Main HD",
                        style = MaterialTheme.typography.labelSmall,
                      )
                    },
                  )
                }

                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  FilterChip(
                    selected = selectedChannels == listOf(0, 1, 2, 3),
                    onClick = {
                      onUserActivity()
                      selectedChannels = listOf(0, 1, 2, 3)
                    },
                    label = { Text("K1–4", style = MaterialTheme.typography.labelSmall) },
                  )
                  FilterChip(
                    selected = selectedChannels == listOf(4, 5, 6, 7),
                    onClick = {
                      onUserActivity()
                      selectedChannels = listOf(4, 5, 6, 7)
                    },
                    label = { Text("K5–8", style = MaterialTheme.typography.labelSmall) },
                  )
                  (0..7).forEach { ch ->
                    val isSelected = ch in selectedChannels
                    FilterChip(
                      selected = isSelected,
                      onClick = { toggleChannel(ch) },
                      label = { Text("K${ch + 1}", style = MaterialTheme.typography.labelSmall) },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = palette.accent,
                          selectedLabelColor = palette.onAccent,
                        ),
                    )
                  }
                }
              } else {
                Text(
                  tr(lang, "2. Parametry kamery Tuya / SmartLife / LSC", "2. Tuya / SmartLife / LSC camera settings"),
                  style = MaterialTheme.typography.labelMedium,
                  color = palette.textPrimary,
                  fontWeight = FontWeight.SemiBold,
                )

                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  (0..3).forEach { idx ->
                    FilterChip(
                      selected = tuyaTargetSlot == idx,
                      onClick = {
                        onUserActivity()
                        tuyaTargetSlot = idx
                        if (tuyaStreamName.startsWith("smartlife_")) {
                          tuyaStreamName = "smartlife_${idx + 1}"
                        }
                      },
                      label = { Text("K${idx + 1}", style = MaterialTheme.typography.labelSmall) },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = palette.accent,
                          selectedLabelColor = palette.onAccent,
                        ),
                    )
                  }
                  TuyaRegion.entries.forEach { reg ->
                    FilterChip(
                      selected = tuyaRegion == reg,
                      onClick = {
                        onUserActivity()
                        tuyaRegion = reg
                      },
                      label = { Text(reg.shortLabel, style = MaterialTheme.typography.labelSmall) },
                    )
                  }
                  FilterChip(
                    selected = tuyaUseSubStream,
                    onClick = {
                      onUserActivity()
                      tuyaUseSubStream = !tuyaUseSubStream
                    },
                    label = {
                      Text(
                        if (tuyaUseSubStream) "Sub SD" else "Main HD",
                        style = MaterialTheme.typography.labelSmall,
                      )
                    },
                  )
                }

                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  FilterChip(
                    selected = tuyaAuthMode == TuyaAuthMode.CLOUD_OPENAPI,
                    onClick = {
                      onUserActivity()
                      tuyaAuthMode = TuyaAuthMode.CLOUD_OPENAPI
                    },
                    label = {
                      Text(
                        tr(lang, "Tuya Cloud API (SmartLife / LSC)", "Tuya Cloud API (SmartLife / LSC)"),
                        style = MaterialTheme.typography.labelSmall,
                      )
                    },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent,
                      ),
                  )
                  FilterChip(
                    selected = tuyaAuthMode == TuyaAuthMode.APP_ACCOUNT,
                    onClick = {
                      onUserActivity()
                      tuyaAuthMode = TuyaAuthMode.APP_ACCOUNT
                    },
                    label = {
                      Text(
                        tr(lang, "Účet Tuya Smart", "Tuya Smart account"),
                        style = MaterialTheme.typography.labelSmall,
                      )
                    },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent,
                      ),
                  )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = tuyaDeviceId,
                    onValueChange = {
                      onUserActivity()
                      tuyaDeviceId = it
                    },
                    label = { Text("Device ID") },
                    placeholder = { Text("bf123456...") },
                    singleLine = true,
                    colors = textFieldColors(),
                    modifier = Modifier.weight(1.3f).testTag("tuya_device_id_input"),
                  )
                  OutlinedTextField(
                    value = tuyaStreamName,
                    onValueChange = {
                      onUserActivity()
                      tuyaStreamName = it
                    },
                    label = { Text(tr(lang, "Název streamu", "Stream name")) },
                    placeholder = { Text("smartlife_1") },
                    singleLine = true,
                    colors = textFieldColors(),
                    modifier = Modifier.weight(1f),
                  )
                }

                if (tuyaAuthMode == TuyaAuthMode.CLOUD_OPENAPI) {
                  OutlinedTextField(
                    value = tuyaUid,
                    onValueChange = {
                      onUserActivity()
                      tuyaUid = it
                    },
                    label = { Text("Tuya UID") },
                    placeholder = { Text("eu169...") },
                    singleLine = true,
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("tuya_uid_input"),
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                      value = tuyaClientId,
                      onValueChange = {
                        onUserActivity()
                        tuyaClientId = it
                      },
                      label = { Text("Client ID") },
                      singleLine = true,
                      colors = textFieldColors(),
                      modifier = Modifier.weight(1f).testTag("tuya_client_id_input"),
                    )
                    OutlinedTextField(
                      value = tuyaClientSecret,
                      onValueChange = {
                        onUserActivity()
                        tuyaClientSecret = it
                      },
                      label = { Text("Client Secret") },
                      singleLine = true,
                      visualTransformation = PasswordVisualTransformation(),
                      colors = textFieldColors(),
                      modifier = Modifier.weight(1f).testTag("tuya_client_secret_input"),
                    )
                  }
                  Text(
                    text =
                      tr(
                        lang,
                        "Device ID najdete v SmartLife i LSC Smart Connect → Nastavení kamery → Informace o zařízení. UID, Client ID a Secret z iot.tuya.com.",
                        "Find Device ID in SmartLife or LSC Smart Connect → Camera Settings → Device Info. UID, Client ID & Secret from iot.tuya.com.",
                      ),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                  )
                } else {
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                      value = tuyaEmail,
                      onValueChange = {
                        onUserActivity()
                        tuyaEmail = it
                      },
                      label = { Text(tr(lang, "E-mail (Tuya Smart)", "Email (Tuya Smart)")) },
                      singleLine = true,
                      colors = textFieldColors(),
                      modifier = Modifier.weight(1f).testTag("tuya_email_input"),
                    )
                    OutlinedTextField(
                      value = tuyaPassword,
                      onValueChange = {
                        onUserActivity()
                        tuyaPassword = it
                      },
                      label = { Text(tr(lang, "Heslo", "Password")) },
                      singleLine = true,
                      visualTransformation = PasswordVisualTransformation(),
                      colors = textFieldColors(),
                      modifier = Modifier.weight(1f).testTag("tuya_password_input"),
                    )
                  }
                  Text(
                    text =
                      tr(
                        lang,
                        "Pozn.: Přímé přihlášení e-mailem v go2rtc vyžaduje účet Tuya Smart (pro SmartLife a LSC použijte Tuya Cloud API).",
                        "Note: Direct email login in go2rtc requires a Tuya Smart account (for SmartLife and LSC use Tuya Cloud API).",
                      ),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                  )
                }
              }
            }
          }

          if (isNarrow) {
            Column(
              modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              RenderBridgeLeftPane(Modifier.fillMaxWidth())
              RenderBridgeRightPane(Modifier.fillMaxWidth())
            }
          } else {
            Row(
              modifier = Modifier.weight(1f).fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              RenderBridgeLeftPane(Modifier.weight(0.9f).fillMaxHeight().verticalScroll(rememberScrollState()))
              RenderBridgeRightPane(Modifier.weight(1.1f).fillMaxHeight().verticalScroll(rememberScrollState()))
            }
          }

          HorizontalDivider(color = palette.surfaceBorder)

          // Footer Bar (adapts nicely on narrow portrait phones)
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text =
                feedbackMsg
                  ?: tr(
                    lang,
                    "Výchozí pro go2rtc přímo v telefonu (Termux) je 127.0.0.1.",
                    "Default host for go2rtc running on this phone (Termux) is 127.0.0.1.",
                  ),
              style = MaterialTheme.typography.bodySmall,
              color =
                when {
                  feedbackMsg == null -> palette.textMuted
                  feedbackSuccess -> palette.statusSuccess
                  else -> palette.statusDanger
                },
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.widthIn(max = if (isNarrow) 500.dp else 440.dp).align(Alignment.CenterVertically),
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              TextButton(onClick = onDismiss, enabled = !isWorking, modifier = Modifier.height(48.dp)) {
                Text(tr(lang, "Zavřít", "Close"), color = palette.textSecondary)
              }
              Button(
                onClick = {
                  onUserActivity()
                  isWorking = true
                  feedbackMsg = null
                  if (sourceType == Go2RtcBridgeSourceType.ESEECLOUD) {
                    onRegisterEseeCloud(
                      goHost,
                      apiPort,
                      rtspPort,
                      nvrIp,
                      nvrBubblePort,
                      username,
                      password,
                      selectedChannels,
                      streamQuality,
                    ) { ok, msg ->
                      isWorking = false
                      feedbackSuccess = ok
                      feedbackMsg = msg
                      if (ok) onDismiss()
                    }
                  } else {
                    onRegisterTuya(
                      goHost,
                      apiPort,
                      rtspPort,
                      tuyaTargetSlot,
                      tuyaStreamName,
                      tuyaRegion,
                      tuyaAuthMode,
                      tuyaDeviceId,
                      tuyaEmail,
                      tuyaPassword,
                      tuyaUid,
                      tuyaClientId,
                      tuyaClientSecret,
                      tuyaUseSubStream,
                    ) { ok, msg ->
                      isWorking = false
                      feedbackSuccess = ok
                      feedbackMsg = msg
                      if (ok) onDismiss()
                    }
                  }
                },
                enabled = isPushEnabled,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                  ),
                modifier = Modifier.height(48.dp).testTag("go2rtc_register_button"),
              ) {
                if (isWorking) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), color = palette.onAccent, strokeWidth = 2.dp)
                  Spacer(Modifier.width(6.dp))
                  Text(tr(lang, "Odesílám...", "Sending..."))
                } else {
                  Text(tr(lang, "Odeslat do go2rtc a připojit", "Push to go2rtc & connect"))
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun textFieldColors(): androidx.compose.material3.TextFieldColors {
  val palette = LocalDashPalette.current
  return OutlinedTextFieldDefaults.colors(
    focusedBorderColor = palette.accentBright,
    unfocusedBorderColor = palette.surfaceBorder,
    focusedTextColor = palette.textPrimary,
    unfocusedTextColor = palette.textPrimary,
    focusedLabelColor = palette.accentBright,
    unfocusedLabelColor = palette.textSecondary,
    cursorColor = palette.accentBright,
  )
}
