package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.ActiveRadioStation
import com.example.model.AppLanguage
import com.example.model.AppOrientationMode
import com.example.model.AppearanceSettings
import com.example.model.BatteryRuntimeStatus
import com.example.model.CameraRecordingRuntimeStatus
import com.example.model.CameraSlot
import com.example.model.ClockStylePreset
import com.example.model.FullscreenPreviewDurationMath
import com.example.model.IntercomCallPhase
import com.example.model.IntercomContact
import com.example.model.RadioUiState
import com.example.model.WeatherLocation
import com.example.model.WeatherRadarUiState
import com.example.ui.components.AladinWeatherPanel
import com.example.ui.components.CameraTile
import com.example.ui.components.IntercomCallOverlay
import com.example.ui.components.IntercomPanel
import com.example.ui.components.OnlineRadioPanel
import com.example.ui.components.SettingsOverlay
import com.example.ui.components.WeatherRadarMapPanel
import com.example.ui.theme.CamPanelTheme
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalDashPalette
import kotlin.math.abs
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
  viewModel: DashboardViewModel = viewModel(),
  requestedIntercomCallDeviceId: String? = null,
  onConsumedRequestedIntercomCall: () -> Unit = {},
) {

  val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
  val weatherProvider by viewModel.weatherProvider.collectAsStateWithLifecycle()
  val cameras by viewModel.cameras.collectAsStateWithLifecycle()
  val cameraDisplayCount by viewModel.cameraDisplayCount.collectAsStateWithLifecycle()
  val cameraFullscreenDurationSec by viewModel.cameraFullscreenDurationSec.collectAsStateWithLifecycle()
  val weatherLocation by viewModel.weatherLocation.collectAsStateWithLifecycle()
  val weatherToggles by viewModel.weatherToggles.collectAsStateWithLifecycle()
  val savedWeatherLocations by viewModel.savedWeatherLocations.collectAsStateWithLifecycle()
  val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
  val weatherRadarState by viewModel.weatherRadarState.collectAsStateWithLifecycle()

  val radioState by viewModel.radioState.collectAsStateWithLifecycle()
  val favoriteRadios by viewModel.favoriteRadios.collectAsStateWithLifecycle()
  val radioAutoPlayOnLaunch by viewModel.radioAutoPlayOnLaunch.collectAsStateWithLifecycle()
  val availableRadioStations by viewModel.availableRadioStations.collectAsStateWithLifecycle()
  val radioSearchResults by viewModel.radioSearchResults.collectAsStateWithLifecycle()
  val isSearchingRadios by viewModel.isSearchingRadios.collectAsStateWithLifecycle()
  val radioSearchError by viewModel.radioSearchError.collectAsStateWithLifecycle()

  val displaySettings by viewModel.displaySettings.collectAsStateWithLifecycle()
  val displayRuntimeStatus by viewModel.displayRuntimeStatus.collectAsStateWithLifecycle()
  val appearanceSettings by viewModel.appearanceSettings.collectAsStateWithLifecycle()
  val batteryStatus by viewModel.batteryStatus.collectAsStateWithLifecycle()

  val clockTime by viewModel.clockTime.collectAsStateWithLifecycle()
  val clockDate by viewModel.clockDate.collectAsStateWithLifecycle()

  val fullscreenSlot by viewModel.fullscreenSlot.collectAsStateWithLifecycle()
  val fullscreenRemainingSec by viewModel.fullscreenRemainingSec.collectAsStateWithLifecycle()

  val isSettingsOpen by viewModel.isSettingsOpen.collectAsStateWithLifecycle()
  val settingsTimeoutSec by viewModel.settingsTimeoutSec.collectAsStateWithLifecycle()
  val settingsRemainingSec by viewModel.settingsRemainingSec.collectAsStateWithLifecycle()
  val isSettingsTimerPaused by viewModel.isSettingsTimerPaused.collectAsStateWithLifecycle()

  val locationSearchResults by viewModel.locationSearchResults.collectAsStateWithLifecycle()
  val isSearchingLocations by viewModel.isSearchingLocations.collectAsStateWithLifecycle()
  val locationSearchError by viewModel.locationSearchError.collectAsStateWithLifecycle()
  val useDeviceWeatherLocation by viewModel.useDeviceWeatherLocation.collectAsStateWithLifecycle()
  val isResolvingDeviceLocation by viewModel.isResolvingDeviceLocation.collectAsStateWithLifecycle()
  val deviceLocationError by viewModel.deviceLocationError.collectAsStateWithLifecycle()

  val discoveredCameras by viewModel.discoveredCameras.collectAsStateWithLifecycle()
  val isScanningOnvif by viewModel.isScanningOnvif.collectAsStateWithLifecycle()
  val onvifStatusMessage by viewModel.onvifStatusMessage.collectAsStateWithLifecycle()

  val recordingStorageSettings by viewModel.recordingStorageSettings.collectAsStateWithLifecycle()
  val recordingStatuses by viewModel.recordingStatuses.collectAsStateWithLifecycle()
  val recordedSegments by viewModel.recordedSegments.collectAsStateWithLifecycle()
  val recordingStorageStats by viewModel.recordingStorageStats.collectAsStateWithLifecycle()

  val intercomSettings by viewModel.intercomSettings.collectAsStateWithLifecycle()
  val intercomCallState by viewModel.intercomCallState.collectAsStateWithLifecycle()
  val discoveredIntercomPeers by viewModel.discoveredIntercomPeers.collectAsStateWithLifecycle()
  val intercomPeerStatuses by viewModel.intercomPeerStatuses.collectAsStateWithLifecycle()
  val isScanningIntercom by viewModel.isScanningIntercom.collectAsStateWithLifecycle()
  val intercomStatusBanner by viewModel.intercomStatusBanner.collectAsStateWithLifecycle()
  val nowEpochMs by viewModel.nowEpochMs.collectAsStateWithLifecycle()

  val customLanSubnets by viewModel.customLanSubnets.collectAsStateWithLifecycle()

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var pendingCallContact by remember { mutableStateOf<IntercomContact?>(null) }

  val intercomPermissionsLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
      val pending = pendingCallContact
      pendingCallContact = null
      val camGranted =
        results[Manifest.permission.CAMERA] == true ||
          ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
          PackageManager.PERMISSION_GRANTED
      val micGranted =
        results[Manifest.permission.RECORD_AUDIO] == true ||
          ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
          PackageManager.PERMISSION_GRANTED
      if (pending != null && (camGranted || micGranted)) {
        viewModel.callIntercomContact(pending)
      }
    }

  val initiateIntercomCallWithPermissions: (IntercomContact) -> Unit = { contact ->
    val camGranted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    val micGranted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    val notifGranted =
      Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    if (camGranted && micGranted && notifGranted) {
      viewModel.callIntercomContact(contact)
    } else if (camGranted && micGranted && !notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pendingCallContact = contact
      intercomPermissionsLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
    } else {
      pendingCallContact = contact
      val req =
        buildList {
          add(Manifest.permission.CAMERA)
          add(Manifest.permission.RECORD_AUDIO)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
          }
        }.toTypedArray()
      intercomPermissionsLauncher.launch(req)
    }
  }

  LaunchedEffect(intercomCallState.phase != IntercomCallPhase.IDLE) {
    val activity = context.findActivity() ?: return@LaunchedEffect
    val active = intercomCallState.phase != IntercomCallPhase.IDLE
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      activity.setShowWhenLocked(active)
      activity.setTurnScreenOn(active)
    } else if (active) {
      @Suppress("DEPRECATION")
      activity.window.addFlags(
        WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
          WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
      )
    }
  }

  LaunchedEffect(requestedIntercomCallDeviceId, intercomSettings.contacts) {
    val targetId = requestedIntercomCallDeviceId?.trim()
    if (!targetId.isNullOrBlank()) {
      val contact = intercomSettings.contacts.firstOrNull { it.deviceId == targetId }
      if (contact != null) {
        onConsumedRequestedIntercomCall()
        initiateIntercomCallWithPermissions(contact)
      }
    }
  }

  LaunchedEffect(intercomStatusBanner) {
    if (!intercomStatusBanner.isNullOrBlank()) {
      delay(3_500L)
      viewModel.clearIntercomStatusBanner()
    }
  }

  var isAppStarted by
    remember(lifecycleOwner) {
      mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

  DisposableEffect(lifecycleOwner) {
    val observer =
      LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_START -> {
            isAppStarted = true
            viewModel.startLightMonitoring()
          }
          Lifecycle.Event.ON_STOP -> {
            isAppStarted = false
            viewModel.stopLightMonitoring()
          }
          else -> Unit
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
      isAppStarted = true
      viewModel.startLightMonitoring()
    }
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      viewModel.stopLightMonitoring()
    }
  }

  LaunchedEffect(displaySettings.keepScreenOn, displayRuntimeStatus.effectiveBrightness) {
    val window = context.findActivity()?.window ?: return@LaunchedEffect
    if (displaySettings.keepScreenOn) {
      window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
      window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    val targetBrightness = displayRuntimeStatus.effectiveBrightness
    val attrs = window.attributes
    if (abs(attrs.screenBrightness - targetBrightness) > 0.005f) {
      attrs.screenBrightness = targetBrightness
      window.attributes = attrs
    }
  }

  LaunchedEffect(appearanceSettings.orientationModeId) {
    val activity = context.findActivity() ?: return@LaunchedEffect
    val desiredOrientation =
      if (appearanceSettings.orientationMode == AppOrientationMode.PORTRAIT) {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
      } else {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
      }
    if (activity.requestedOrientation != desiredOrientation) {
      activity.requestedOrientation = desiredOrientation
    }
  }

  CamPanelTheme(appearance = appearanceSettings, language = appLanguage) {
    val palette = LocalDashPalette.current

    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var rootSizePx by remember { mutableStateOf(IntSize.Zero) }
    val slotRects = remember { mutableStateMapOf<Int, IntRect>() }

    BoxWithConstraints(
      modifier =
        Modifier.fillMaxSize()
          .background(palette.background)
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .onGloballyPositioned { coords ->
            rootCoords = coords
            rootSizePx = coords.size
          }
    ) {
      val availW = maxWidth
      val availH = maxHeight
      val isPortraitLayout = availH > availW
      val isCompactWidth = availW < 680.dp
      val isCompactHeight = availH < 370.dp
      val isExpandedScreen = availW >= 960.dp

      val outerPad =
        when {
          isPortraitLayout && availW < 420.dp -> 6.dp
          isCompactWidth || isCompactHeight -> 5.dp
          isExpandedScreen -> 10.dp
          else -> 8.dp
        }
      val gridGap =
        when {
          isPortraitLayout && availW < 420.dp -> 6.dp
          isCompactWidth || isCompactHeight -> 5.dp
          isExpandedScreen -> 10.dp
          else -> 8.dp
        }
      val topRowWeight = if (isCompactHeight) 0.49f else 0.54f
      val bottomRowWeight = 1f - topRowWeight
      val clockColWidth = (availW * 0.175f).coerceIn(124.dp, 220.dp)
      val radioColWidth = (availW * 0.21f).coerceIn(160.dp, 250.dp)
      val isDashboardStreamsActive =
        isAppStarted &&
          !isSettingsOpen &&
          intercomCallState.phase != IntercomCallPhase.IN_CALL

      // Render grid cells as layout anchors; the actual live CameraTile views stay mounted in one
      // stationary Box layer at root level so toggling fullscreen never detaches TextureView/LibVLC.
      @Composable
      fun RenderGridCameraSlot(
        slot: CameraSlot,
        activeTileCount: Int,
        tileModifier: Modifier,
      ) {
        DisposableEffect(slot.slotIndex) {
          onDispose { slotRects.remove(slot.slotIndex) }
        }
        Box(
          modifier =
            tileModifier
              .clip(RoundedCornerShape(10.dp))
              .background(palette.surface)
              .onGloballyPositioned { cellCoords ->
                val root = rootCoords
                if (root != null && root.isAttached && cellCoords.isAttached) {
                  val topLeft = root.localPositionOf(cellCoords, Offset.Zero)
                  val cellSize = cellCoords.size
                  if (cellSize.width > 0 && cellSize.height > 0) {
                    val left = topLeft.x.roundToInt()
                    val top = topLeft.y.roundToInt()
                    val rect = IntRect(left, top, left + cellSize.width, top + cellSize.height)
                    if (slotRects[slot.slotIndex] != rect) {
                      slotRects[slot.slotIndex] = rect
                    }
                  }
                }
              },
        )
      }

      val showWeather = appearanceSettings.showWeatherForecast
      val showRadio = appearanceSettings.showOnlineRadio
      val showRadar = appearanceSettings.showWeatherRadar
      val showIntercom = appearanceSettings.showIntercom
      val hasAnyMedia = showRadio || showRadar || showIntercom
      val intercomColWidth = (availW * 0.21f).coerceIn(156.dp, 240.dp)

      @Composable
      fun RenderMediaAndRadarBlock(blockModifier: Modifier, forceSideBySide: Boolean = false) {
        val tailCount = if (showIntercom) 1 else 0
        val hasLeftMedia = showRadio || showRadar
        val activePanelCount = (if (showRadio) 1 else 0) + (if (showRadar) 1 else 0) + tailCount

        // On smaller displays or portrait layout with 3 modules, stack into 2 rows
        // cleanly instead of squeezing panels so nothing overlaps or truncates unreadably.
        val shouldSplitTwoRows =
          activePanelCount >= 3 && hasLeftMedia && tailCount > 0 && (isPortraitLayout || availW < 860.dp)

        if (shouldSplitTwoRows) {
          Column(
            modifier = blockModifier,
            verticalArrangement = Arrangement.spacedBy(gridGap),
          ) {
            if (hasLeftMedia) {
              Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(gridGap),
              ) {
                if (showRadio) {
                  OnlineRadioPanel(
                    radioState = radioState,
                    availableStations = availableRadioStations,
                    onSelectStation = { viewModel.selectActiveRadioStation(it) },
                    onTogglePlayStop = { viewModel.toggleRadioPlayStop() },
                    onVolumeUp = { viewModel.increaseRadioVolume() },
                    onVolumeDown = { viewModel.decreaseRadioVolume() },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                  )
                }
                if (showRadar) {
                  WeatherRadarMapPanel(
                    location = weatherLocation,
                    radarState = weatherRadarState,
                    onRefresh = { viewModel.refreshWeatherRadar() },
                    mapTheme = appearanceSettings.radarMapThemeMode,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                  )
                }
              }
            }
            if (showIntercom) {
              IntercomPanel(
                intercomSettings = intercomSettings,
                peerStatuses = intercomPeerStatuses,
                nowEpochMs = nowEpochMs,
                onCallContact = initiateIntercomCallWithPermissions,
                onToggleDnd = { viewModel.toggleIntercomDnd() },
                onToggleSilentMode = { viewModel.toggleIntercomSilentMode() },
                modifier = Modifier.fillMaxWidth().weight(1f),
              )
            }
          }
          return
        }

        val leftWeight =
          when {
            !hasLeftMedia -> 0f
            tailCount == 0 -> 1f
            showRadio && showRadar && tailCount >= 2 -> 0.44f
            showRadio && showRadar -> 0.58f
            tailCount >= 2 -> 0.36f
            else -> 0.54f
          }
        val singleTailWeight =
          if (tailCount == 0) 0f else (1f - leftWeight) / tailCount.toFloat()

        Row(
          modifier = blockModifier,
          horizontalArrangement = Arrangement.spacedBy(gridGap),
        ) {
          if (showRadio && showRadar) {
            if (forceSideBySide || availW >= 880.dp || !showWeather) {
              Row(
                modifier = Modifier.weight(leftWeight).fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(gridGap),
              ) {
                OnlineRadioPanel(
                  radioState = radioState,
                  availableStations = availableRadioStations,
                  onSelectStation = { viewModel.selectActiveRadioStation(it) },
                  onTogglePlayStop = { viewModel.toggleRadioPlayStop() },
                  onVolumeUp = { viewModel.increaseRadioVolume() },
                  onVolumeDown = { viewModel.decreaseRadioVolume() },
                  modifier = Modifier.weight(0.48f).fillMaxHeight(),
                )
                WeatherRadarMapPanel(
                  location = weatherLocation,
                  radarState = weatherRadarState,
                  onRefresh = { viewModel.refreshWeatherRadar() },
                  mapTheme = appearanceSettings.radarMapThemeMode,
                  modifier = Modifier.weight(0.52f).fillMaxHeight(),
                )
              }
            } else {
              Column(
                modifier = Modifier.weight(leftWeight).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(gridGap),
              ) {
                OnlineRadioPanel(
                  radioState = radioState,
                  availableStations = availableRadioStations,
                  onSelectStation = { viewModel.selectActiveRadioStation(it) },
                  onTogglePlayStop = { viewModel.toggleRadioPlayStop() },
                  onVolumeUp = { viewModel.increaseRadioVolume() },
                  onVolumeDown = { viewModel.decreaseRadioVolume() },
                  modifier = Modifier.fillMaxWidth().weight(0.48f),
                )
                WeatherRadarMapPanel(
                  location = weatherLocation,
                  radarState = weatherRadarState,
                  onRefresh = { viewModel.refreshWeatherRadar() },
                  mapTheme = appearanceSettings.radarMapThemeMode,
                  modifier = Modifier.fillMaxWidth().weight(0.52f),
                )
              }
            }
          } else if (showRadio) {
            OnlineRadioPanel(
              radioState = radioState,
              availableStations = availableRadioStations,
              onSelectStation = { viewModel.selectActiveRadioStation(it) },
              onTogglePlayStop = { viewModel.toggleRadioPlayStop() },
              onVolumeUp = { viewModel.increaseRadioVolume() },
              onVolumeDown = { viewModel.decreaseRadioVolume() },
              modifier = Modifier.weight(leftWeight).fillMaxHeight(),
            )
          } else if (showRadar) {
            WeatherRadarMapPanel(
              location = weatherLocation,
              radarState = weatherRadarState,
              onRefresh = { viewModel.refreshWeatherRadar() },
              mapTheme = appearanceSettings.radarMapThemeMode,
              modifier = Modifier.weight(leftWeight).fillMaxHeight(),
            )
          }

          if (showIntercom) {
            IntercomPanel(
              intercomSettings = intercomSettings,
              peerStatuses = intercomPeerStatuses,
              nowEpochMs = nowEpochMs,
              onCallContact = initiateIntercomCallWithPermissions,
              onToggleDnd = { viewModel.toggleIntercomDnd() },
              onToggleSilentMode = { viewModel.toggleIntercomSilentMode() },
              modifier = Modifier.weight(singleTailWeight.coerceAtLeast(0.1f)).fillMaxHeight(),
            )
          }
        }
      }

      if (isPortraitLayout) {
        val topHeaderHeight = (availH * 0.088f).coerceIn(66.dp, 92.dp)
        val hasCameras = cameraDisplayCount > 0
        val lowerSectionsCount = (if (showWeather) 1 else 0) + (if (hasAnyMedia) 1 else 0)
        val cameraWeight =
          when {
            !hasCameras -> 0f
            lowerSectionsCount == 0 -> 1f
            lowerSectionsCount == 1 -> if (cameraDisplayCount == 4) 0.56f else 0.50f
            else -> if (cameraDisplayCount == 2) 0.28f else 0.36f
          }
        val weatherWeight =
          when {
            !showWeather -> 0f
            !hasCameras && !hasAnyMedia -> 1f
            !hasCameras && hasAnyMedia -> 0.54f
            !hasAnyMedia -> 0.44f
            cameraDisplayCount == 2 -> 0.37f
            else -> 0.33f
          }
        val mediaWeight =
          when {
            !hasAnyMedia -> 0f
            !hasCameras && !showWeather -> 1f
            !hasCameras -> 0.46f
            !showWeather -> 0.44f
            cameraDisplayCount == 2 -> 0.35f
            else -> 0.31f
          }

        Column(
          modifier = Modifier.fillMaxSize().padding(outerPad).testTag("layout_portrait_$cameraDisplayCount"),
          verticalArrangement = Arrangement.spacedBy(gridGap),
        ) {
          ClockAndMenuColumn(
            timeText = clockTime,
            dateText = clockDate,
            appearanceSettings = appearanceSettings,
            batteryStatus = batteryStatus,
            onMenuClick = { viewModel.openSettings() },
            modifier =
              if (!hasCameras && !showWeather && !hasAnyMedia) {
                Modifier.fillMaxWidth().weight(1f)
              } else {
                Modifier.fillMaxWidth().height(topHeaderHeight)
              },
          )

          if (hasCameras) {
            when (cameraDisplayCount) {
              1 -> {
                RenderGridCameraSlot(
                  slot = cameras.first(),
                  activeTileCount = 1,
                  tileModifier = Modifier.fillMaxWidth().weight(cameraWeight),
                )
              }
              2 -> {
                Row(
                  modifier = Modifier.fillMaxWidth().weight(cameraWeight),
                  horizontalArrangement = Arrangement.spacedBy(gridGap),
                ) {
                  cameras.take(2).forEach { slot ->
                    RenderGridCameraSlot(
                      slot = slot,
                      activeTileCount = 2,
                      tileModifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                  }
                }
              }
              else -> {
                Column(
                  modifier = Modifier.fillMaxWidth().weight(cameraWeight),
                  verticalArrangement = Arrangement.spacedBy(gridGap),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(gridGap),
                  ) {
                    cameras.take(2).forEach { slot ->
                      RenderGridCameraSlot(
                        slot = slot,
                        activeTileCount = 4,
                        tileModifier = Modifier.weight(1f).fillMaxHeight(),
                      )
                    }
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(gridGap),
                  ) {
                    cameras.drop(2).take(2).forEach { slot ->
                      RenderGridCameraSlot(
                        slot = slot,
                        activeTileCount = 4,
                        tileModifier = Modifier.weight(1f).fillMaxHeight(),
                      )
                    }
                  }
                }
              }
            }
          }

          if (showWeather) {
            AladinWeatherPanel(
              weatherState = weatherState,
              toggles = weatherToggles,
              locationName = weatherLocation.name,
              activeProvider = weatherProvider,
              currentTimeMinuteKey = clockTime.take(5),
              modifier = Modifier.fillMaxWidth().weight(weatherWeight),
            )
          }

          if (hasAnyMedia) {
            RenderMediaAndRadarBlock(
              blockModifier = Modifier.fillMaxWidth().weight(mediaWeight),
              forceSideBySide = true,
            )
          }
        }
      } else {
        // Main Landscape Dashboard Layout supporting 0, 1, 2, or 4 visible cameras + toggled widgets
        when (cameraDisplayCount) {
          0 -> {
            Column(
              modifier = Modifier.fillMaxSize().padding(outerPad).testTag("layout_0_cameras"),
              verticalArrangement = Arrangement.spacedBy(gridGap),
            ) {
              if (showWeather && hasAnyMedia) {
                AladinWeatherPanel(
                  weatherState = weatherState,
                  toggles = weatherToggles,
                  locationName = weatherLocation.name,
                  activeProvider = weatherProvider,
              currentTimeMinuteKey = clockTime.take(5),
                  modifier = Modifier.fillMaxWidth().weight(0.54f),
                )
                Row(
                  modifier = Modifier.fillMaxWidth().weight(0.46f),
                  horizontalArrangement = Arrangement.spacedBy(gridGap),
                ) {
                  ClockAndMenuColumn(
                    timeText = clockTime,
                    dateText = clockDate,
                    appearanceSettings = appearanceSettings,
                    batteryStatus = batteryStatus,
                    onMenuClick = { viewModel.openSettings() },
                    modifier = Modifier.width(clockColWidth).fillMaxHeight(),
                  )
                  RenderMediaAndRadarBlock(
                    blockModifier = Modifier.weight(1f).fillMaxHeight(),
                    forceSideBySide = true,
                  )
                }
              } else if (showWeather) {
                Row(
                  modifier = Modifier.fillMaxSize(),
                  horizontalArrangement = Arrangement.spacedBy(gridGap),
                ) {
                  ClockAndMenuColumn(
                    timeText = clockTime,
                    dateText = clockDate,
                    appearanceSettings = appearanceSettings,
                    batteryStatus = batteryStatus,
                    onMenuClick = { viewModel.openSettings() },
                    modifier = Modifier.width(clockColWidth).fillMaxHeight(),
                  )
                  AladinWeatherPanel(
                    weatherState = weatherState,
                    toggles = weatherToggles,
                    locationName = weatherLocation.name,
                    activeProvider = weatherProvider,
              currentTimeMinuteKey = clockTime.take(5),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                  )
                }
              } else if (hasAnyMedia) {
                Row(
                  modifier = Modifier.fillMaxSize(),
                  horizontalArrangement = Arrangement.spacedBy(gridGap),
                ) {
                  ClockAndMenuColumn(
                    timeText = clockTime,
                    dateText = clockDate,
                    appearanceSettings = appearanceSettings,
                    batteryStatus = batteryStatus,
                    onMenuClick = { viewModel.openSettings() },
                    modifier = Modifier.width(clockColWidth).fillMaxHeight(),
                  )
                  RenderMediaAndRadarBlock(
                    blockModifier = Modifier.weight(1f).fillMaxHeight(),
                    forceSideBySide = true,
                  )
                }
              } else {
                ClockAndMenuColumn(
                  timeText = clockTime,
                  dateText = clockDate,
                  appearanceSettings = appearanceSettings,
                  batteryStatus = batteryStatus,
                  onMenuClick = { viewModel.openSettings() },
                  modifier = Modifier.fillMaxSize(),
                )
              }
            }
          }
          1 -> {
            val bothMediaActive =
              ((if (showRadio) 1 else 0) + (if (showRadar) 1 else 0) + (if (showIntercom) 1 else 0)) >= 2
            val cameraPaneWeight =
              when {
                !showWeather && !hasAnyMedia -> 0.72f
                bothMediaActive -> 0.34f
                else -> 0.35f
              }
            val rightPaneWidth = (availW - outerPad * 2f - gridGap) * (1f - cameraPaneWeight)
            val splitClockColWidth =
              if (bothMediaActive) (rightPaneWidth * 0.24f).coerceIn(96.dp, 148.dp)
              else (rightPaneWidth * 0.31f).coerceIn(112.dp, 185.dp)
            val weatherRowWeight =
              when {
                bothMediaActive && isCompactHeight -> 0.49f
                bothMediaActive -> 0.50f
                isCompactHeight -> 0.55f
                else -> 0.57f
              }
            val bottomControlWeight = 1f - weatherRowWeight

            Row(
              modifier = Modifier.fillMaxSize().padding(outerPad).testTag("layout_1_camera"),
              horizontalArrangement = Arrangement.spacedBy(gridGap),
            ) {
              RenderGridCameraSlot(
                slot = cameras.first(),
                activeTileCount = 1,
                tileModifier = Modifier.weight(cameraPaneWeight).fillMaxHeight(),
              )

              if (!showWeather && !hasAnyMedia) {
                ClockAndMenuColumn(
                  timeText = clockTime,
                  dateText = clockDate,
                  appearanceSettings = appearanceSettings,
                  batteryStatus = batteryStatus,
                  onMenuClick = { viewModel.openSettings() },
                  modifier = Modifier.weight(1f - cameraPaneWeight).fillMaxHeight(),
                )
              } else {
                Column(
                  modifier = Modifier.weight(1f - cameraPaneWeight).fillMaxHeight(),
                  verticalArrangement = Arrangement.spacedBy(gridGap),
                ) {
                  if (showWeather) {
                    AladinWeatherPanel(
                      weatherState = weatherState,
                      toggles = weatherToggles,
                      locationName = weatherLocation.name,
                      activeProvider = weatherProvider,
                      currentTimeMinuteKey = clockTime.take(5),
                      modifier = Modifier.fillMaxWidth().weight(if (hasAnyMedia) weatherRowWeight else 0.64f),
                    )
                  }

                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .weight(if (showWeather) bottomControlWeight else 1f),
                    horizontalArrangement = Arrangement.spacedBy(gridGap),
                  ) {
                    if (hasAnyMedia) {
                      RenderMediaAndRadarBlock(
                        blockModifier = Modifier.weight(1f).fillMaxHeight(),
                        forceSideBySide = true,
                      )
                    }

                    ClockAndMenuColumn(
                      timeText = clockTime,
                      dateText = clockDate,
                      appearanceSettings = appearanceSettings,
                      batteryStatus = batteryStatus,
                      onMenuClick = { viewModel.openSettings() },
                      modifier =
                        if (hasAnyMedia) Modifier.width(splitClockColWidth).fillMaxHeight()
                        else Modifier.weight(1f).fillMaxHeight(),
                    )
                  }
                }
              }
            }
          }
          2 -> {
            val bothMediaActive =
              ((if (showRadio) 1 else 0) + (if (showRadar) 1 else 0) + (if (showIntercom) 1 else 0)) >= 2
            val cameraPaneWeight =
              when {
                !showWeather && !hasAnyMedia -> 0.72f
                bothMediaActive && showWeather -> 0.34f
                bothMediaActive -> 0.36f
                else -> 0.38f
              }
            val rightPaneWidth = (availW - outerPad * 2f - gridGap) * (1f - cameraPaneWeight)
            val splitClockColWidth =
              if (bothMediaActive) (rightPaneWidth * 0.24f).coerceIn(96.dp, 148.dp)
              else (rightPaneWidth * 0.31f).coerceIn(110.dp, 180.dp)
            val weatherRowWeight =
              when {
                bothMediaActive && isCompactHeight -> 0.49f
                bothMediaActive -> 0.50f
                isCompactHeight -> 0.52f
                else -> 0.54f
              }
            val bottomControlWeight = 1f - weatherRowWeight

            Row(
              modifier = Modifier.fillMaxSize().padding(outerPad).testTag("layout_2_cameras"),
              horizontalArrangement = Arrangement.spacedBy(gridGap),
            ) {
              Column(
                modifier = Modifier.weight(cameraPaneWeight).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(gridGap),
              ) {
                cameras.take(2).forEach { slot ->
                  RenderGridCameraSlot(
                    slot = slot,
                    activeTileCount = 2,
                    tileModifier = Modifier.fillMaxWidth().weight(1f),
                  )
                }
              }

              if (!showWeather && !hasAnyMedia) {
                ClockAndMenuColumn(
                  timeText = clockTime,
                  dateText = clockDate,
                  appearanceSettings = appearanceSettings,
                  batteryStatus = batteryStatus,
                  onMenuClick = { viewModel.openSettings() },
                  modifier = Modifier.weight(1f - cameraPaneWeight).fillMaxHeight(),
                )
              } else {
                Column(
                  modifier = Modifier.weight(1f - cameraPaneWeight).fillMaxHeight(),
                  verticalArrangement = Arrangement.spacedBy(gridGap),
                ) {
                  if (showWeather) {
                    AladinWeatherPanel(
                      weatherState = weatherState,
                      toggles = weatherToggles,
                      locationName = weatherLocation.name,
                      activeProvider = weatherProvider,
                      currentTimeMinuteKey = clockTime.take(5),
                      modifier = Modifier.fillMaxWidth().weight(if (hasAnyMedia) weatherRowWeight else 0.64f),
                    )
                  }

                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .weight(if (showWeather) bottomControlWeight else 1f),
                    horizontalArrangement = Arrangement.spacedBy(gridGap),
                  ) {
                    if (hasAnyMedia) {
                      RenderMediaAndRadarBlock(
                        blockModifier = Modifier.weight(1f).fillMaxHeight(),
                        forceSideBySide = true,
                      )
                    }

                    ClockAndMenuColumn(
                      timeText = clockTime,
                      dateText = clockDate,
                      appearanceSettings = appearanceSettings,
                      batteryStatus = batteryStatus,
                      onMenuClick = { viewModel.openSettings() },
                      modifier =
                        if (hasAnyMedia) Modifier.width(splitClockColWidth).fillMaxHeight()
                        else Modifier.weight(1f).fillMaxHeight(),
                    )
                  }
                }
              }
            }
          }
          else -> {
            // 4-camera top-row + adaptive bottom info row
            val effectiveTopWeight = if (!showWeather && !hasAnyMedia) 0.72f else topRowWeight
            val effectiveBottomWeight = 1f - effectiveTopWeight
            val dualMediaWidth = (availW * 0.36f).coerceIn(240.dp, 400.dp)

            Column(
              modifier = Modifier.fillMaxSize().padding(outerPad).testTag("layout_4_cameras"),
              verticalArrangement = Arrangement.spacedBy(gridGap),
            ) {
              // TOP PART: 4 online cameras in a row
              Row(
                modifier = Modifier.fillMaxWidth().weight(effectiveTopWeight),
                horizontalArrangement = Arrangement.spacedBy(gridGap),
              ) {
                cameras.take(4).forEach { slot ->
                  RenderGridCameraSlot(
                    slot = slot,
                    activeTileCount = 4,
                    tileModifier = Modifier.weight(1f).fillMaxHeight(),
                  )
                }
              }

              // BOTTOM PART: Left (Date/Time + Menu/Battery) + Optional Weather + Optional Radio/Radar
              Row(
                modifier = Modifier.fillMaxWidth().weight(effectiveBottomWeight),
                horizontalArrangement = Arrangement.spacedBy(gridGap),
              ) {
                ClockAndMenuColumn(
                  timeText = clockTime,
                  dateText = clockDate,
                  appearanceSettings = appearanceSettings,
                  batteryStatus = batteryStatus,
                  onMenuClick = { viewModel.openSettings() },
                  modifier =
                    if (!showWeather && !hasAnyMedia) Modifier.fillMaxSize()
                    else Modifier.width(clockColWidth).fillMaxHeight(),
                )

                if (showWeather) {
                  AladinWeatherPanel(
                    weatherState = weatherState,
                    toggles = weatherToggles,
                    locationName = weatherLocation.name,
                    activeProvider = weatherProvider,
              currentTimeMinuteKey = clockTime.take(5),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                  )
                }

                if (hasAnyMedia) {
                  val activeMediaSubCount =
                    (if (showRadio) 1 else 0) + (if (showRadar) 1 else 0) + (if (showIntercom) 1 else 0)
                  val expandedMediaWidth =
                    when {
                      activeMediaSubCount >= 3 -> (availW * 0.50f).coerceIn(330.dp, 600.dp)
                      activeMediaSubCount == 2 -> dualMediaWidth
                      showIntercom -> intercomColWidth
                      else -> radioColWidth
                    }
                  val mediaModifier =
                    if (!showWeather) Modifier.weight(1f).fillMaxHeight()
                    else Modifier.width(expandedMediaWidth).fillMaxHeight()
                  RenderMediaAndRadarBlock(
                    blockModifier = mediaModifier,
                    forceSideBySide = !showWeather || availW >= 880.dp,
                  )
                }
              }
            }
          }
        }
      }

      // Stationary Live Camera Layer (grid tiles + fullscreen zoom stay in the same Box parent
      // so AndroidView / TextureView / LibVLC are never detached from window during zoom).
      val visibleCameraCount =
        when (cameraDisplayCount) {
          0 -> 0
          1 -> 1
          2 -> 2
          else -> 4
        }
      val activeFullscreenSlot = fullscreenSlot
      val fullscreenCamera = activeFullscreenSlot?.let { cameras.getOrNull(it) }
      val persistentOverlaySlots =
        remember(cameras, visibleCameraCount, fullscreenCamera?.slotIndex) {
          val visible = cameras.take(visibleCameraCount)
          if (fullscreenCamera != null && visible.none { it.slotIndex == fullscreenCamera.slotIndex }) {
            visible + fullscreenCamera
          } else {
            visible
          }
        }

      if (fullscreenCamera != null) {
        BackHandler { viewModel.closeCameraFullscreen() }
        Box(
          modifier =
            Modifier.fillMaxSize()
              .zIndex(19f)
              .background(Color.Black),
        )
      }

      persistentOverlaySlots.forEach { slot ->
        key(slot.slotIndex) {
          val isThisFullscreen = fullscreenCamera?.slotIndex == slot.slotIndex
          val targetRect = slotRects[slot.slotIndex]
          val hasValidGridRect = targetRect != null && targetRect.width > 0 && targetRect.height > 0
          val hasValidFullscreenSize = rootSizePx.width > 0 && rootSizePx.height > 0
          if ((isThisFullscreen && hasValidFullscreenSize) || hasValidGridRect) {
            val boxOffsetX = if (isThisFullscreen) 0 else targetRect!!.left
            val boxOffsetY = if (isThisFullscreen) 0 else targetRect!!.top
            val boxW = if (isThisFullscreen) rootSizePx.width else targetRect!!.width
            val boxH = if (isThisFullscreen) rootSizePx.height else targetRect!!.height

            CameraTile(
              slot = slot,
              isFullscreen = isThisFullscreen,
              isStreamActive = isDashboardStreamsActive,
              activeTileCount = visibleCameraCount.coerceAtLeast(1),
              recordingStatus = recordingStatuses[slot.slotIndex],
              onClick = {
                if (isThisFullscreen) {
                  viewModel.closeCameraFullscreen()
                } else {
                  viewModel.openCameraFullscreen(slot.slotIndex)
                }
              },
              modifier =
                Modifier
                  .zIndex(if (isThisFullscreen) 20f else 1f)
                  .offset { IntOffset(boxOffsetX, boxOffsetY) }
                  .layout { measurable, _ ->
                    val placeable = measurable.measure(Constraints.fixed(boxW, boxH))
                    layout(boxW, boxH) { placeable.place(0, 0) }
                  },
            )
          }
        }
      }

      if (fullscreenCamera != null) {
        val isInfinitePreview =
          fullscreenRemainingSec == FullscreenPreviewDurationMath.FULLSCREEN_INFINITE_SECONDS
        val badgeLabel =
          if (isInfinitePreview) {
            if (appLanguage == AppLanguage.EN) "∞ · Close" else "∞ · Zavřít"
          } else {
            val formatted = FullscreenPreviewDurationMath.formatCountdown(fullscreenRemainingSec)
            if (appLanguage == AppLanguage.EN) "Return in $formatted" else "Návrat za $formatted"
          }

        // Top-right countdown / manual close pill
        Row(
          modifier =
            Modifier.align(Alignment.TopEnd)
              .zIndex(21f)
              .padding(12.dp)
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(Color.Black.copy(alpha = 0.72f))
              .border(1.dp, palette.surfaceBorder, RoundedCornerShape(24.dp))
              .clickable { viewModel.closeCameraFullscreen() }
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .testTag("fullscreen_countdown_badge"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = badgeLabel,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
          )
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription =
              if (appLanguage == AppLanguage.EN) "Close fullscreen"
              else "Zavřít celou obrazovku",
            tint = Color.White.copy(alpha = 0.8f),
            modifier = Modifier.size(16.dp),
          )
        }
      }

      // Settings Overlay (10s / 30s inactivity auto return)
      AnimatedVisibility(
        visible = isSettingsOpen,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.zIndex(30f),
      ) {
        SettingsOverlay(
          appLanguage = appLanguage,
          onSelectLanguage = { viewModel.setAppLanguage(it) },
          weatherProvider = weatherProvider,
          onSelectWeatherProvider = { viewModel.selectWeatherProvider(it) },
          inactivityRemainingSec = settingsRemainingSec,
          inactivityTotalSec = settingsTimeoutSec,
          isTimerPaused = isSettingsTimerPaused,
          onSetTimerPause = { key, paused -> viewModel.setSettingsTimerPause(key, paused) },
          weatherLocation = weatherLocation,
          weatherToggles = weatherToggles,
          savedWeatherLocations = savedWeatherLocations,
          locationSearchResults = locationSearchResults,
          isSearchingLocations = isSearchingLocations,
          locationSearchError = locationSearchError,
          useDeviceWeatherLocation = useDeviceWeatherLocation,
          isResolvingDeviceLocation = isResolvingDeviceLocation,
          deviceLocationError = deviceLocationError,
          onToggleUseDeviceWeatherLocation = { viewModel.setUseDeviceWeatherLocation(it) },
          onDetectDeviceLocation = { viewModel.detectAndSelectDeviceWeatherLocation() },
          cameras = cameras,
          cameraDisplayCount = cameraDisplayCount,
          onSelectCameraDisplayCount = { viewModel.setCameraDisplayCount(it) },
          cameraFullscreenDurationSec = cameraFullscreenDurationSec,
          onUpdateCameraFullscreenDurationSec = { viewModel.setCameraFullscreenDurationSec(it) },
          discoveredCameras = discoveredCameras,
          isScanningOnvif = isScanningOnvif,
          onvifStatusMessage = onvifStatusMessage,
          onCameraTabChanged = { isCamTab -> viewModel.setSettingsCameraTabActive(isCamTab) },
          onUserActivity = { viewModel.resetSettingsInactivityTimer() },
          onClose = {
            viewModel.closeSettings()
          },
          onSearchLocations = { viewModel.searchLocations(it) },
          onSelectLocation = { viewModel.selectWeatherLocation(it) },
          onSaveWeatherLocation = { viewModel.saveWeatherCity(it) },
          onRemoveSavedWeatherLocation = { viewModel.removeSavedWeatherCity(it) },
          onUpdateWeatherToggles = { viewModel.updateWeatherToggles(it) },
          onScanOnvif = { customSubnets -> viewModel.scanOnvifCameras(customSubnets) },
          onAssignDiscoveredCamera = { cam, idx, user, pass, ch ->
            viewModel.assignDiscoveredCameraToSlot(cam, idx, user, pass, ch)
          },
          onAssignAllFourNvrChannels = { cam, user, pass, startCh ->
            viewModel.assignAllFourNvrChannels(cam, user, pass, startCh)
          },
          onConnectManualNvr = { ip, preset, port, user, pass, channels, onDone ->
            viewModel.connectManualNvrChannels(ip, preset, port, user, pass, channels, onDone)
          },
          onImportFromGo2Rtc = { host, apiPort, rtspPort, onDone ->
            viewModel.importStreamsFromGo2Rtc(host, apiPort, rtspPort, onDone)
          },
          onRegisterEseeCloudInGo2Rtc = { goHost, apiPort, rtspPort, nvrIp, nvrPort, user, pass, channels, quality, onDone ->
            viewModel.registerEseeCloudInGo2Rtc(goHost, apiPort, rtspPort, nvrIp, nvrPort, user, pass, channels, quality, onDone)
          },
          onRegisterTuyaInGo2Rtc = { goHost, apiPort, rtspPort, targetSlot, streamName, region, authMode, deviceId, email, pass, uid, clientId, clientSecret, useSub, onDone ->
            viewModel.registerTuyaInGo2Rtc(
              go2RtcHost = goHost,
              apiPort = apiPort,
              rtspPort = rtspPort,
              targetSlotIndex = targetSlot,
              streamName = streamName,
              region = region,
              authMode = authMode,
              deviceId = deviceId,
              email = email,
              password = pass,
              uid = uid,
              clientId = clientId,
              clientSecret = clientSecret,
              useSubStream = useSub,
              onCompleted = onDone,
            )
          },
          onSaveCameraSlot = { viewModel.saveCameraSlot(it) },
          onClearCameraSlot = { viewModel.clearCameraSlot(it) },
          onMoveCameraSlot = { from, to -> viewModel.moveCameraSlot(from, to) },
          radioSearchResults = radioSearchResults,
          isSearchingRadios = isSearchingRadios,
          radioSearchError = radioSearchError,
          favoriteRadios = favoriteRadios,
          radioAutoPlayOnLaunch = radioAutoPlayOnLaunch,
          onToggleRadioAutoPlayOnLaunch = { viewModel.setRadioAutoPlayOnLaunch(it) },
          onSearchRadios = { viewModel.searchInternetRadios(it) },
          onLoadCzechRadios = { viewModel.loadCzechInternetRadios() },
          onToggleFavoriteRadio = { viewModel.toggleFavoriteRadio(it) },
          onRemoveFavoriteRadio = { viewModel.removeFavoriteRadio(it) },
          displaySettings = displaySettings,
          displayRuntimeStatus = displayRuntimeStatus,
          onUpdateDisplaySettings = { viewModel.updateDisplaySettings(it) },
          onSetNightPreview = { viewModel.setNightBrightnessPreview(it) },
          appearanceSettings = appearanceSettings,
          batteryStatus = batteryStatus,
          onUpdateAppearanceSettings = { viewModel.updateAppearanceSettings(it) },
          recordingStorageSettings = recordingStorageSettings,
          recordingStatuses = recordingStatuses,
          recordedSegments = recordedSegments,
          recordingStorageStats = recordingStorageStats,
          onSelectRecordingStorageLocation = { viewModel.updateRecordingStorageLocation(it) },
          onSelectCustomSafFolder = { uri, label -> viewModel.setCustomRecordingFolder(uri, label) },
          onSelectRecordingFolder = { loc, uri, label -> viewModel.setCustomRecordingFolder(uri, label, loc) },
          onRefreshRecordings = { viewModel.refreshRecordings() },
          onDeleteRecordedSegment = { viewModel.deleteRecordedSegment(it) },
          onClearCameraRecordings = { viewModel.clearCameraRecordings(it) },
          intercomSettings = intercomSettings,
          discoveredIntercomPeers = discoveredIntercomPeers,
          intercomPeerStatuses = intercomPeerStatuses,
          isScanningIntercom = isScanningIntercom,
          intercomStatusBanner = intercomStatusBanner,
          onSaveIntercomDeviceName = { viewModel.saveIntercomDeviceName(it) },
          onSaveIntercomPairingPassword = { viewModel.saveIntercomPairingPassword(it) },
          onScanIntercomNetwork = { viewModel.scanIntercomNetwork() },
          onPairWithIntercomPeer = { peer, pass, onDone ->
            viewModel.pairWithIntercomPeer(peer, pass, onDone)
          },
          onReorderIntercomContact = { id, delta -> viewModel.reorderIntercomContact(id, delta) },
          onRemoveIntercomContact = { viewModel.removeIntercomContact(it) },
          onUpdateIntercomDndDuration = { viewModel.updateIntercomDndDuration(it) },
          onSelectIntercomRingtone = { viewModel.selectIntercomRingtone(it) },
          onPreviewIntercomRingtone = { preset, vol -> viewModel.previewIntercomRingtone(preset, vol) },
          onUpdateIntercomRingtoneVolume = { viewModel.updateIntercomRingtoneVolume(it) },
          onToggleIntercomAutoAnswer = { viewModel.toggleIntercomAutoAnswer(it) },
          customLanSubnets = customLanSubnets,
        )
      }

      // Transient Intercom Status Notification Pill
      AnimatedVisibility(
        visible = !intercomStatusBanner.isNullOrBlank(),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter).zIndex(35f).padding(top = 14.dp),
      ) {
        Text(
          text = intercomStatusBanner.orEmpty(),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          modifier =
            Modifier.clip(RoundedCornerShape(20.dp))
              .background(Color.Black.copy(alpha = 0.82f))
              .border(1.dp, palette.accentBright, RoundedCornerShape(20.dp))
              .clickable { viewModel.clearIntercomStatusBanner() }
              .padding(horizontal = 16.dp, vertical = 9.dp)
              .testTag("intercom_status_banner"),
        )
      }

      // Fullscreen Incoming / Outgoing / Active Multi-Party Video Intercom Overlay
      if (intercomCallState.phase != IntercomCallPhase.IDLE) {
        Box(modifier = Modifier.fillMaxSize().zIndex(40f)) {
          IntercomCallOverlay(
            callState = intercomCallState,
            silentModeActive = intercomSettings.silentMode,
            availableContacts = intercomSettings.contacts,
            peerStatuses = intercomPeerStatuses,
            onAcceptCall = { viewModel.acceptIntercomCall() },
            onDeclineCall = { viewModel.declineIntercomCall() },
            onHangUp = { viewModel.hangUpIntercomCall() },
            onToggleMicMute = { viewModel.toggleIntercomMicMute() },
            onLocalVideoFrame = { viewModel.submitLocalIntercomVideoFrame(it) },
            onInviteParticipant = { viewModel.inviteIntercomContact(it) },
            onAcceptPendingJoin = { viewModel.acceptIntercomJoinRequest() },
            onDeclinePendingJoin = { viewModel.declineIntercomJoinRequest() },
            onCancelOutgoingParticipant = { viewModel.cancelOutgoingIntercomParticipant(it) },
            onHangUpParticipant = { viewModel.hangUpIntercomParticipant(it) },
          )
        }
      }
    }
  }
}

@Composable
private fun ClockAndMenuColumn(
  timeText: String,
  dateText: String,
  appearanceSettings: AppearanceSettings,
  batteryStatus: BatteryRuntimeStatus,
  onMenuClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalDashPalette.current
  val shape = RoundedCornerShape(12.dp)
  val clockStyle = ClockStylePreset.fromId(appearanceSettings.clockStyleId)
  val displayedTime = timeText

  BoxWithConstraints(
    modifier =
      modifier
        .clip(shape)
        .background(palette.surface)
        .border(1.dp, palette.surfaceBorder, shape)
        .padding(horizontal = 6.dp, vertical = 5.dp),
  ) {
    val isHorizontalStrip = maxWidth > maxHeight * 1.45f
    val isCompactClockCol = maxWidth < 126.dp
    val timeFont =
      when (clockStyle) {
        ClockStylePreset.MODERN_LARGE -> FontFamily.SansSerif
        else -> JetBrainsMonoFamily
      }
    val timeColor =
      when (clockStyle) {
        ClockStylePreset.ACCENT_TINT -> palette.accentBright
        else -> palette.textPrimary
      }

    if (isHorizontalStrip) {
      val rowScale = (maxHeight.value / 72f).coerceIn(0.8f, 1.3f)
      val timeSize = (22f * rowScale).coerceIn(17f, 32f).sp
      val dateSize = (13.5f * rowScale).coerceIn(11f, 18f).sp

      Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier =
            Modifier.weight(1f)
              .then(
                if (clockStyle == ClockStylePreset.PILL_FRAMED) {
                  Modifier.padding(end = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.accentBright.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                } else {
                  Modifier.padding(end = 8.dp)
                }
              ),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = displayedTime,
            fontFamily = timeFont,
            fontWeight = FontWeight.Bold,
            fontSize = timeSize,
            lineHeight = (timeSize.value + 2f).sp,
            color = timeColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.testTag("dashboard_clock"),
          )
          Text(
            text = dateText,
            style = MaterialTheme.typography.titleMedium,
            fontSize = dateSize,
            lineHeight = (dateSize.value + 2f).sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary.copy(alpha = 0.88f),
            maxLines = 2,
            modifier = Modifier.testTag("dashboard_date"),
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          BatteryStatusBadge(
            batteryStatus = batteryStatus,
            compact = false,
            modifier = Modifier.width(60.dp).height(48.dp),
          )
          MenuTriggerButton(
            accent = palette.accent,
            accentBright = palette.accentBright,
            onAccent = palette.onAccent,
            compact = false,
            onClick = onMenuClick,
            modifier = Modifier.width(56.dp).height(48.dp),
          )
        }
      }
    } else {
      val colScale = minOf(maxWidth.value / 136f, maxHeight.value / 150f).coerceIn(0.60f, 1.4f)
      val baseTimeSp =
        when (clockStyle) {
          ClockStylePreset.MODERN_LARGE -> 23f
          ClockStylePreset.PILL_FRAMED -> 19.5f
          else -> 21.5f
        }
      val timeFontSize = (baseTimeSp * colScale).coerceIn(13.5f, 40f).sp
      val baseDateSp = if (clockStyle == ClockStylePreset.PILL_FRAMED) 15f else 16.5f
      val dateFontSize = (baseDateSp * colScale).coerceIn(10.5f, 24f).sp

      Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        // Current Time & Date above the menu & battery row
        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .then(
                if (clockStyle == ClockStylePreset.PILL_FRAMED) {
                  Modifier.padding(bottom = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.accentBright.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 4.dp, vertical = 3.dp)
                } else {
                  Modifier
                }
              ),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Text(
              text = displayedTime,
              fontFamily = timeFont,
              fontWeight = FontWeight.Bold,
              fontSize = timeFontSize,
              lineHeight = (timeFontSize.value + 3f).sp,
              color = timeColor,
              textAlign = TextAlign.Center,
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.testTag("dashboard_clock"),
            )

            if (clockStyle == ClockStylePreset.ACCENT_TINT) {
              Spacer(Modifier.height(3.dp))
              Box(
                modifier =
                  Modifier.width((38f * colScale).dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(palette.accentBright)
              )
              Spacer(Modifier.height(3.dp))
            } else {
              Spacer(Modifier.height(2.dp))
            }

            Text(
              text = dateText,
              style = MaterialTheme.typography.titleMedium,
              fontSize = dateFontSize,
              lineHeight = (dateFontSize.value + 2.5f).sp,
              fontWeight = FontWeight.SemiBold,
              color = palette.textPrimary.copy(alpha = 0.88f),
              textAlign = TextAlign.Center,
              maxLines = 2,
              modifier = Modifier.testTag("dashboard_date"),
            )
          }
        }

        // Bottom Menu Button & permanent Battery + Charging Badge
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(if (isCompactClockCol) 4.dp else 5.dp),
        ) {
          MenuTriggerButton(
            accent = palette.accent,
            accentBright = palette.accentBright,
            onAccent = palette.onAccent,
            compact = isCompactClockCol,
            onClick = onMenuClick,
            modifier = Modifier.width(48.dp).height(48.dp),
          )
          BatteryStatusBadge(
            batteryStatus = batteryStatus,
            compact = isCompactClockCol,
            modifier = Modifier.weight(1f).height(48.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun MenuTriggerButton(
  accent: Color,
  accentBright: Color,
  onAccent: Color = Color.White,
  compact: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .shadow(4.dp, RoundedCornerShape(8.dp))
        .clip(RoundedCornerShape(8.dp))
        .background(Brush.verticalGradient(listOf(accentBright, accent)))
        .clickable(onClick = onClick)
        .testTag("menu_button"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      repeat(3) {
        Box(
          modifier =
            Modifier.width(if (compact) 21.dp else 26.dp)
              .height(if (compact) 2.5.dp else 3.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(onAccent)
        )
      }
    }
  }
}

@Composable
private fun BatteryStatusBadge(
  batteryStatus: BatteryRuntimeStatus,
  compact: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val palette = LocalDashPalette.current
  val pct = batteryStatus.levelPercent.coerceIn(0, 100)
  val fillColor =
    when {
      batteryStatus.isCharging -> palette.statusSuccess
      pct <= 15 -> palette.statusDanger
      pct <= 35 -> palette.statusWarning
      else -> palette.statusSuccess
    }

  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(8.dp))
        .background(palette.surfaceElevated)
        .border(1.dp, palette.surfaceBorder, RoundedCornerShape(8.dp))
        .padding(horizontal = if (compact) 3.dp else 5.dp, vertical = 4.dp)
        .testTag("battery_status_badge"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Canvas(modifier = Modifier.width(if (compact) 20.dp else 26.dp).height(if (compact) 11.dp else 13.dp)) {
        val bodyWidth = size.width - 3.dp.toPx()
        val bodyHeight = size.height
        val strokePx = 1.4.dp.toPx()
        drawRoundRect(
          color = palette.textPrimary.copy(alpha = 0.85f),
          topLeft = Offset(0f, 0f),
          size = Size(bodyWidth, bodyHeight),
          cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
          style = Stroke(width = strokePx),
        )
        // Battery cap nub
        drawRoundRect(
          color = palette.textPrimary.copy(alpha = 0.85f),
          topLeft = Offset(bodyWidth + 0.8.dp.toPx(), bodyHeight * 0.27f),
          size = Size(2.2.dp.toPx(), bodyHeight * 0.46f),
          cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
        )
        // Fill bar inside
        val pad = strokePx + 1.dp.toPx()
        val maxFillW = (bodyWidth - pad * 2f).coerceAtLeast(1f)
        val fillW = maxFillW * (pct / 100f)
        if (fillW > 0f) {
          drawRoundRect(
            color = fillColor,
            topLeft = Offset(pad, pad),
            size = Size(fillW, (bodyHeight - pad * 2f).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
          )
        }
      }
      if (batteryStatus.isCharging) {
        Icon(
          imageVector = Icons.Rounded.Bolt,
          contentDescription = null,
          tint = palette.statusWarning,
          modifier = Modifier.size(if (compact) 11.dp else 14.dp),
        )
      }
    }
    Spacer(Modifier.height(1.dp))
    Text(
      text = "$pct%",
      fontFamily = JetBrainsMonoFamily,
      fontWeight = FontWeight.Bold,
      fontSize = if (compact) 10.sp else 11.sp,
      lineHeight = if (compact) 11.sp else 13.sp,
      color = palette.textPrimary,
      maxLines = 1,
      softWrap = false,
    )
  }
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

