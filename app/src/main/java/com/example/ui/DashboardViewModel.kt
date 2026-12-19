package com.example.ui

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AmbientLightMonitor
import com.example.data.BatteryMonitor
import com.example.data.CameraRecordingCoordinator
import com.example.data.DeviceLocationResolver
import com.example.data.Go2RtcClient
import com.example.data.IntercomEngine
import com.example.data.TuyaAuthMode
import com.example.data.TuyaRegion
import com.example.data.NetworkCameraDiscoveryManager
import com.example.data.RadioDirectoryClient
import com.example.data.RadioPlayerController
import com.example.data.SettingsRepository
import com.example.data.WeatherRadarClient
import com.example.data.WeatherRepository
import com.example.model.ActiveRadioStation
import com.example.model.AladinForecastData
import com.example.model.AppLanguage
import com.example.model.AppearanceSettings
import com.example.model.BatteryRuntimeStatus
import com.example.model.CameraRecordingRuntimeStatus
import com.example.model.CameraSlot
import com.example.model.DiscoveredIntercomPeer
import com.example.model.DiscoveredNetworkCamera
import com.example.model.DisplayBrightnessMath
import com.example.model.DisplayRuntimeStatus
import com.example.model.DisplaySettings
import com.example.model.FavoriteRadioStation
import com.example.model.FullscreenPreviewDurationMath
import com.example.model.IntercomCallState
import com.example.model.IntercomContact
import com.example.model.IntercomContactListMath
import com.example.model.IntercomDndMath
import com.example.model.IntercomPairingCrypto
import com.example.model.IntercomPeerLiveStatus
import com.example.model.IntercomRingtonePreset
import com.example.model.IntercomSettings
import com.example.model.NvrProtocolPreset
import com.example.model.RadioDirectoryStation
import com.example.model.RadioStation
import com.example.model.RadioUiState
import com.example.model.RecordedSegmentInfo
import com.example.model.RecordingStorageLocation
import com.example.model.RecordingStorageSettings
import com.example.model.RecordingStorageStats
import com.example.model.WeatherLocation
import com.example.model.WeatherMetricToggle
import com.example.model.WeatherProvider
import com.example.model.WeatherRadarData
import com.example.model.WeatherRadarUiState
import com.example.model.WeatherUiState
import com.example.widget.IntercomWidgetProvider
import com.example.widget.RadioWidgetProvider
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Collections
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

  companion object {
    const val CAMERA_FULLSCREEN_DURATION_SEC = 10
    const val SETTINGS_INACTIVITY_TIMEOUT_SEC = 10
    const val CAMERA_SETTINGS_INACTIVITY_TIMEOUT_SEC = 30
    const val WEATHER_REFRESH_INTERVAL_MS = 10L * 60L * 1000L // 10 minutes
  }

  private val settingsRepo = SettingsRepository(application)
  private val weatherRepo = WeatherRepository()
  private val weatherRadarClient = WeatherRadarClient()
  private val cameraDiscoveryManager = NetworkCameraDiscoveryManager(application)
  private val go2RtcClient = Go2RtcClient()
  private val radioDirectoryClient = RadioDirectoryClient()
  private val radioController = RadioPlayerController.getInstance(application)
  private val ambientLightMonitor = AmbientLightMonitor(application)
  private val batteryMonitor = BatteryMonitor(application)
  private val recordingCoordinator = CameraRecordingCoordinator.getInstance(application)

  @Volatile
  private var resumeRadioAfterIntercomCall = false

  private val intercomEngine =
    IntercomEngine.getInstance(application).apply {
      attachCallbacks(
        onSaveContacts = { updatedContacts ->
          val current = intercomSettings.value
          settingsRepo.saveIntercomSettings(current.copy(contacts = updatedContacts))
        },
        onCallTransitionActive = { active ->
          viewModelScope.launch(Dispatchers.Main) {
            if (active) {
              val rs = radioController.state.value
              if (rs.isPlaying || rs.isBuffering) {
                resumeRadioAfterIntercomCall = true
                radioController.stopPlayback()
              }
            } else if (resumeRadioAfterIntercomCall) {
              resumeRadioAfterIntercomCall = false
              if (!radioController.state.value.isPlaying) {
                radioController.togglePlayStop()
              }
            }
          }
        },
      )
    }

  val radioState: StateFlow<RadioUiState> = radioController.state
  val batteryStatus: StateFlow<BatteryRuntimeStatus> = batteryMonitor.status
  val recordingStatuses: StateFlow<Map<Int, CameraRecordingRuntimeStatus>> = recordingCoordinator.statuses
  val recordedSegments: StateFlow<List<RecordedSegmentInfo>> = recordingCoordinator.segments
  val recordingStorageStats: StateFlow<RecordingStorageStats> = recordingCoordinator.storageStats
  val intercomCallState: StateFlow<IntercomCallState> = intercomEngine.callState
  val discoveredIntercomPeers: StateFlow<List<DiscoveredIntercomPeer>> = intercomEngine.discoveredPeers
  val intercomPeerStatuses: StateFlow<Map<String, IntercomPeerLiveStatus>> = intercomEngine.peerStatuses
  val isScanningIntercom: StateFlow<Boolean> = intercomEngine.isScanning
  val intercomStatusBanner: StateFlow<String?> = intercomEngine.statusBanner

  private val czechLocale = Locale.forLanguageTag("cs-CZ")
  private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", czechLocale)
  private val czechDateFormatter = DateTimeFormatter.ofPattern("EEE d. M. yyyy", czechLocale)
  private val englishDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH)

  val appLanguage: StateFlow<AppLanguage> =
    settingsRepo.appLanguageFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = AppLanguage.CS,
    )

  val weatherProvider: StateFlow<WeatherProvider> =
    settingsRepo.weatherProviderFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = WeatherProvider.ALADIN,
    )

  val cameras: StateFlow<List<CameraSlot>> =
    settingsRepo.camerasFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = (0..3).map { CameraSlot(slotIndex = it) },
    )

  val cameraDisplayCount: StateFlow<Int> =
    settingsRepo.cameraDisplayCountFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = 4,
    )

  val cameraFullscreenDurationSec: StateFlow<Int> =
    settingsRepo.cameraFullscreenDurationSecFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = FullscreenPreviewDurationMath.DEFAULT_FULLSCREEN_SECONDS,
    )

  val weatherLocation: StateFlow<WeatherLocation> =
    settingsRepo.weatherLocationFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = WeatherLocation(),
    )

  val weatherToggles: StateFlow<WeatherMetricToggle> =
    settingsRepo.weatherTogglesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = WeatherMetricToggle(),
    )

  val savedWeatherLocations: StateFlow<List<WeatherLocation>> =
    settingsRepo.savedWeatherLocationsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = emptyList(),
    )

  val favoriteRadios: StateFlow<List<FavoriteRadioStation>> =
    settingsRepo.favoriteRadiosFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = emptyList(),
    )

  val radioAutoPlayOnLaunch: StateFlow<Boolean> =
    settingsRepo.radioAutoPlayOnLaunchFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = false,
    )

  val availableRadioStations: StateFlow<List<ActiveRadioStation>> =
    favoriteRadios
      .map { favs ->
        RadioStation.entries.map { ActiveRadioStation.fromPreset(it) } +
          favs.map { ActiveRadioStation.fromFavorite(it) }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = RadioStation.entries.map { ActiveRadioStation.fromPreset(it) },
      )

  val appearanceSettings: StateFlow<AppearanceSettings> =
    settingsRepo.appearanceSettingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = AppearanceSettings(),
    )

  val displaySettings: StateFlow<DisplaySettings> =
    settingsRepo.displaySettingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = DisplaySettings(),
    )

  val recordingStorageSettings: StateFlow<RecordingStorageSettings> =
    settingsRepo.recordingStorageSettingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = RecordingStorageSettings(),
    )

  val intercomSettings: StateFlow<IntercomSettings> =
    settingsRepo.intercomSettingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = IntercomSettings(),
    )

  val customLanSubnets: StateFlow<String> =
    settingsRepo.customLanSubnetsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = "",
    )

  val useDeviceWeatherLocation: StateFlow<Boolean> =
    settingsRepo.useDeviceWeatherLocationFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = false,
    )

  private val _isResolvingDeviceLocation = MutableStateFlow(false)
  val isResolvingDeviceLocation: StateFlow<Boolean> = _isResolvingDeviceLocation.asStateFlow()

  private val _deviceLocationError = MutableStateFlow<String?>(null)
  val deviceLocationError: StateFlow<String?> = _deviceLocationError.asStateFlow()

  private val _nowEpochMs = MutableStateFlow(System.currentTimeMillis())
  val nowEpochMs: StateFlow<Long> = _nowEpochMs.asStateFlow()

  private val _nightPreviewActive = MutableStateFlow(false)
  private val _currentHourMinute =
    MutableStateFlow(LocalDateTime.now().let { it.hour to it.minute })

  val displayRuntimeStatus: StateFlow<DisplayRuntimeStatus> =
    combine(
      displaySettings,
      ambientLightMonitor.ambientLux,
      _currentHourMinute,
      _nightPreviewActive,
    ) { settings, lux, (hour, minute), preview ->
      val (brightness, nightActive) =
        DisplayBrightnessMath.resolveEffectiveScreenBrightness(
          settings = settings,
          currentHour = hour,
          currentMinute = minute,
          ambientLux = lux,
          previewNightBrightness = preview,
        )
      DisplayRuntimeStatus(
        effectiveBrightness = brightness,
        isNightModeActive = nightActive,
        isPreviewActive = preview,
        ambientLux = lux,
        hasLightSensor = ambientLightMonitor.hasLightSensor,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = DisplayRuntimeStatus(hasLightSensor = ambientLightMonitor.hasLightSensor),
    )

  private val _clockTime = MutableStateFlow(LocalDateTime.now().format(timeFormatter))
  val clockTime: StateFlow<String> = _clockTime.asStateFlow()

  private val _clockDate = MutableStateFlow(formatDateNow())
  val clockDate: StateFlow<String> = _clockDate.asStateFlow()

  private val _weatherState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
  val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

  private val _weatherRadarState = MutableStateFlow<WeatherRadarUiState>(WeatherRadarUiState.Loading)
  val weatherRadarState: StateFlow<WeatherRadarUiState> = _weatherRadarState.asStateFlow()

  // Fullscreen camera state (10-second auto-return)
  private val _fullscreenSlot = MutableStateFlow<Int?>(null)
  val fullscreenSlot: StateFlow<Int?> = _fullscreenSlot.asStateFlow()

  private val _fullscreenRemainingSec = MutableStateFlow(0)
  val fullscreenRemainingSec: StateFlow<Int> = _fullscreenRemainingSec.asStateFlow()

  // Settings overlay state (10s weather / 30s camera setup inactivity auto-return)
  private val _isSettingsOpen = MutableStateFlow(false)
  val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

  private val _settingsTimeoutSec = MutableStateFlow(SETTINGS_INACTIVITY_TIMEOUT_SEC)
  val settingsTimeoutSec: StateFlow<Int> = _settingsTimeoutSec.asStateFlow()

  private val _settingsRemainingSec = MutableStateFlow(SETTINGS_INACTIVITY_TIMEOUT_SEC)
  val settingsRemainingSec: StateFlow<Int> = _settingsRemainingSec.asStateFlow()

  private val activeTimerPauseKeys: MutableSet<String> = Collections.synchronizedSet(HashSet())
  private val _isSettingsTimerPaused = MutableStateFlow(false)
  val isSettingsTimerPaused: StateFlow<Boolean> = _isSettingsTimerPaused.asStateFlow()

  // Location search state
  private val _locationSearchResults = MutableStateFlow<List<WeatherLocation>>(emptyList())
  val locationSearchResults: StateFlow<List<WeatherLocation>> = _locationSearchResults.asStateFlow()

  private val _isSearchingLocations = MutableStateFlow(false)
  val isSearchingLocations: StateFlow<Boolean> = _isSearchingLocations.asStateFlow()

  private val _locationSearchError = MutableStateFlow<String?>(null)
  val locationSearchError: StateFlow<String?> = _locationSearchError.asStateFlow()

  // ONVIF discovery state
  private val _isScanningOnvif = MutableStateFlow(false)
  val isScanningOnvif: StateFlow<Boolean> = _isScanningOnvif.asStateFlow()

  private val _discoveredCameras = MutableStateFlow<List<DiscoveredNetworkCamera>>(emptyList())
  val discoveredCameras: StateFlow<List<DiscoveredNetworkCamera>> = _discoveredCameras.asStateFlow()

  private val _onvifStatusMessage = MutableStateFlow<String?>(null)
  val onvifStatusMessage: StateFlow<String?> = _onvifStatusMessage.asStateFlow()

  // Internet Radio directory search state
  private val _radioSearchResults = MutableStateFlow<List<RadioDirectoryStation>>(emptyList())
  val radioSearchResults: StateFlow<List<RadioDirectoryStation>> = _radioSearchResults.asStateFlow()

  private val _isSearchingRadios = MutableStateFlow(false)
  val isSearchingRadios: StateFlow<Boolean> = _isSearchingRadios.asStateFlow()

  private val _radioSearchError = MutableStateFlow<String?>(null)
  val radioSearchError: StateFlow<String?> = _radioSearchError.asStateFlow()

  private var fullscreenTimerJob: Job? = null
  private var settingsInactivityJob: Job? = null
  private var cachedForecast: AladinForecastData? = null
  private var cachedRadarData: WeatherRadarData? = null
  private var hasHandledInitialRadioAutoStart = false

  init {
    startClockTicker()
    observeLocationAndAutoRefreshWeather()
    observeAutoDeviceLocationOnStartup()
    observeRadarAutoRefresh()
    observeSavedRadioStation()
    observeCameraRecordingConfig()
    observeIntercomConfig()
    observeActiveScanPause()
  }

  private fun observeActiveScanPause() {
    viewModelScope.launch {
      combine(
        _isScanningOnvif,
        _isResolvingDeviceLocation,
      ) { onvifScan, resolvingLoc ->
        onvifScan || resolvingLoc
      }.distinctUntilChanged().collect { busy ->
        setSettingsTimerPause("active_network_scan", busy)
      }
    }
  }

  private fun observeAutoDeviceLocationOnStartup() {
    viewModelScope.launch {
      val autoEnabled = runCatching { settingsRepo.useDeviceWeatherLocationFlow.first() }.getOrDefault(false)
      if (autoEnabled && DeviceLocationResolver.hasLocationPermission(getApplication())) {
        detectAndSelectDeviceWeatherLocationInternal(silent = true)
      }
    }
  }

  private fun observeIntercomConfig() {
    viewModelScope.launch {
      settingsRepo.ensureIntercomDeviceIdentity(Build.MODEL ?: "Panel")
      combine(
        appearanceSettings.map { it.showIntercom },
        intercomSettings,
        appLanguage,
      ) { enabled, icSettings, lang ->
        Triple(enabled, icSettings, lang)
      }.distinctUntilChanged().collect { (enabled, icSettings, lang) ->
        intercomEngine.updateConfiguration(
          enabled = enabled,
          intercomSettings = icSettings,
          appLanguage = lang,
        )
        com.example.widget.IntercomWidgetProvider.pushStateSnapshot(
          context = getApplication(),
          settings = icSettings,
          peerStatuses = intercomPeerStatuses.value,
          language = lang,
        )
      }
    }
    viewModelScope.launch {
      combine(
        intercomSettings,
        intercomPeerStatuses,
        appLanguage,
      ) { icSettings, peerMap, lang ->
        Triple(icSettings, peerMap, lang)
      }.distinctUntilChanged().collect { (icSettings, peerMap, lang) ->
        com.example.widget.IntercomWidgetProvider.pushStateSnapshot(
          context = getApplication(),
          settings = icSettings,
          peerStatuses = peerMap,
          language = lang,
        )
      }
    }
  }

  private fun observeCameraRecordingConfig() {
    viewModelScope.launch {
      combine(
        settingsRepo.camerasFlow,
        settingsRepo.recordingStorageSettingsFlow,
        settingsRepo.cameraDisplayCountFlow,
      ) { slots, storage, displayCount ->
        Triple(slots, storage, displayCount)
      }
        .distinctUntilChanged()
        .collect { (slots, storage, _) ->
          recordingCoordinator.syncConfiguration(slots, storage)
        }
    }
  }

  private fun observeSavedRadioStation() {
    viewModelScope.launch {
      val (initialId, initialFavs, autoPlay, showRadio) =
        combine(
          settingsRepo.selectedRadioIdFlow,
          settingsRepo.favoriteRadiosFlow,
          settingsRepo.radioAutoPlayOnLaunchFlow,
          settingsRepo.appearanceSettingsFlow.map { it.showOnlineRadio },
        ) { selectedId, favs, autoPlayOnLaunch, showOnlineRadio ->
          InitialRadioLaunchConfig(selectedId, favs, autoPlayOnLaunch, showOnlineRadio)
        }.first()

      val initialActive = ActiveRadioStation.resolveSavedStation(initialId, initialFavs)
      radioController.setSelectedActiveStation(
        station = initialActive,
        preset = RadioStation.fromId(initialActive.id),
      )
      if (!hasHandledInitialRadioAutoStart) {
        hasHandledInitialRadioAutoStart = true
        if (ActiveRadioStation.shouldAutoPlayOnLaunch(autoPlay, showRadio)) {
          radioController.startPlaybackIfNotPlaying()
        }
      }

      combine(settingsRepo.selectedRadioIdFlow, availableRadioStations) { selectedId, allStations ->
        allStations.firstOrNull { it.id == selectedId }
          ?: ActiveRadioStation.fromPreset(RadioStation.fromId(selectedId))
      }.collect { active ->
        radioController.setSelectedActiveStation(
          station = active,
          preset = RadioStation.fromId(active.id),
        )
      }
    }
  }

  private data class InitialRadioLaunchConfig(
    val selectedId: String,
    val favorites: List<FavoriteRadioStation>,
    val autoPlayOnLaunch: Boolean,
    val showOnlineRadio: Boolean,
  )

  private fun formatDateNow(language: AppLanguage = appLanguage.value): String {
    val locale = if (language == AppLanguage.EN) Locale.ENGLISH else czechLocale
    val fmt = if (language == AppLanguage.EN) englishDateFormatter else czechDateFormatter
    return LocalDateTime.now().format(fmt).replaceFirstChar { it.titlecase(locale) }
  }

  private fun startClockTicker() {
    viewModelScope.launch {
      while (isActive) {
        val now = LocalDateTime.now()
        val epochMs = System.currentTimeMillis()
        _nowEpochMs.value = epochMs
        val currentIntercom = intercomSettings.value
        if (currentIntercom.dndUntilEpochMs > 0L && epochMs >= currentIntercom.dndUntilEpochMs) {
          settingsRepo.saveIntercomSettings(currentIntercom.copy(dndUntilEpochMs = 0L))
        }
        val lang = appLanguage.value
        val locale = if (lang == AppLanguage.EN) Locale.ENGLISH else czechLocale
        val fmt = if (lang == AppLanguage.EN) englishDateFormatter else czechDateFormatter
        _clockTime.value = now.format(timeFormatter)
        _clockDate.value = now.format(fmt).replaceFirstChar { it.titlecase(locale) }
        val hm = now.hour to now.minute
        if (_currentHourMinute.value != hm) {
          _currentHourMinute.value = hm
        }
        delay(1000L)
      }
    }
  }

  private fun observeLocationAndAutoRefreshWeather() {
    viewModelScope.launch {
      combine(
        settingsRepo.weatherLocationFlow,
        settingsRepo.weatherProviderFlow,
        settingsRepo.appLanguageFlow,
      ) { loc, prov, lang -> Triple(loc, prov, lang) }
        .distinctUntilChanged()
        .collectLatest { (location, provider, language) ->
          fetchWeatherNow(location, provider, language)
        }
    }
    viewModelScope.launch {
      while (isActive) {
        delay(WEATHER_REFRESH_INTERVAL_MS)
        fetchWeatherNow(weatherLocation.value, weatherProvider.value, appLanguage.value)
      }
    }
  }

  private suspend fun fetchWeatherNow(
    location: WeatherLocation,
    provider: WeatherProvider = weatherProvider.value,
    language: AppLanguage = appLanguage.value,
  ) {
    val previous = cachedForecast
    if (previous != null && previous.locationName == location.name && previous.provider == provider) {
      _weatherState.value = WeatherUiState.Ready(previous, isRefreshing = true)
    } else {
      _weatherState.value = WeatherUiState.Loading
    }

    runCatching { weatherRepo.fetchThreeDayForecast(location, provider, language) }
      .onSuccess { data ->
        cachedForecast = data
        _weatherState.value = WeatherUiState.Ready(data, isRefreshing = false)
      }
      .onFailure { err ->
        val fallbackMsg =
          if (language == AppLanguage.EN) "Failed to load weather forecast"
          else "Nepodařilo se načíst předpověď počasí"
        _weatherState.value =
          WeatherUiState.Error(
            message = err.localizedMessage ?: fallbackMsg,
            cachedData = cachedForecast,
          )
      }
  }

  private fun observeRadarAutoRefresh() {
    viewModelScope.launch {
      combine(
        settingsRepo.weatherLocationFlow.map { it.latitude to it.longitude },
        settingsRepo.appearanceSettingsFlow.map { it.showWeatherRadar },
      ) { coords, radarEnabled -> coords to radarEnabled }
        .distinctUntilChanged()
        .collectLatest { (_, radarEnabled) ->
          if (radarEnabled) {
            fetchWeatherRadarNow()
          }
        }
    }
    viewModelScope.launch {
      while (isActive) {
        delay(WEATHER_REFRESH_INTERVAL_MS) // 10 minutes
        if (appearanceSettings.value.showWeatherRadar) {
          fetchWeatherRadarNow()
        }
      }
    }
  }

  fun refreshWeatherRadar() {
    viewModelScope.launch { fetchWeatherRadarNow() }
  }

  private suspend fun fetchWeatherRadarNow() {
    val previous = cachedRadarData
    if (previous != null) {
      _weatherRadarState.value = WeatherRadarUiState.Ready(previous, isRefreshing = true)
    } else {
      _weatherRadarState.value = WeatherRadarUiState.Loading
    }

    runCatching { weatherRadarClient.fetchLatestRadar() }
      .onSuccess { data ->
        cachedRadarData = data
        _weatherRadarState.value = WeatherRadarUiState.Ready(data, isRefreshing = false)
      }
      .onFailure { err ->
        val lang = appLanguage.value
        val fallbackMsg =
          if (lang == AppLanguage.EN) "Radar unavailable" else "Radar není dostupný"
        _weatherRadarState.value =
          WeatherRadarUiState.Error(
            message = err.localizedMessage ?: fallbackMsg,
            cachedData = cachedRadarData,
          )
      }
  }

  // --- Fullscreen Camera (configurable 10s..10min or infinite manual close) ---

  fun openCameraFullscreen(slotIndex: Int) {
    _fullscreenSlot.value = slotIndex
    fullscreenTimerJob?.cancel()
    val durationSec =
      FullscreenPreviewDurationMath.normalizeDurationSeconds(cameraFullscreenDurationSec.value)
    if (FullscreenPreviewDurationMath.isInfinite(durationSec)) {
      _fullscreenRemainingSec.value = FullscreenPreviewDurationMath.FULLSCREEN_INFINITE_SECONDS
    } else {
      fullscreenTimerJob =
        viewModelScope.launch {
          for (sec in durationSec downTo 1) {
            _fullscreenRemainingSec.value = sec
            delay(1000L)
          }
          _fullscreenSlot.value = null
          _fullscreenRemainingSec.value = 0
        }
    }
  }

  fun closeCameraFullscreen() {
    fullscreenTimerJob?.cancel()
    _fullscreenSlot.value = null
    _fullscreenRemainingSec.value = 0
  }

  // --- Settings Menu (10s weather / 30s camera setup inactivity auto return) ---

  fun openSettings() {
    _nightPreviewActive.value = false
    _settingsTimeoutSec.value = SETTINGS_INACTIVITY_TIMEOUT_SEC
    _isSettingsOpen.value = true
    resetSettingsInactivityTimer()
  }

  fun closeSettings() {
    settingsInactivityJob?.cancel()
    activeTimerPauseKeys.clear()
    _isSettingsTimerPaused.value = false
    _nightPreviewActive.value = false
    _isSettingsOpen.value = false
    _settingsTimeoutSec.value = SETTINGS_INACTIVITY_TIMEOUT_SEC
    _settingsRemainingSec.value = SETTINGS_INACTIVITY_TIMEOUT_SEC
    _onvifStatusMessage.value = null
  }

  fun setSettingsCameraTabActive(isCameraTab: Boolean) {
    val targetTimeout =
      if (isCameraTab) CAMERA_SETTINGS_INACTIVITY_TIMEOUT_SEC
      else SETTINGS_INACTIVITY_TIMEOUT_SEC
    _settingsTimeoutSec.value = targetTimeout
    resetSettingsInactivityTimer()
  }

  fun setSettingsTimerPause(key: String, paused: Boolean) {
    if (paused) {
      activeTimerPauseKeys.add(key)
    } else {
      activeTimerPauseKeys.remove(key)
    }
    val nowPaused = activeTimerPauseKeys.isNotEmpty()
    val wasPaused = _isSettingsTimerPaused.value
    _isSettingsTimerPaused.value = nowPaused
    if (wasPaused && !nowPaused && _isSettingsOpen.value) {
      resetSettingsInactivityTimer()
    }
  }

  fun resetSettingsInactivityTimer() {
    if (!_isSettingsOpen.value) return
    val timeoutSec = _settingsTimeoutSec.value
    _settingsRemainingSec.value = timeoutSec
    settingsInactivityJob?.cancel()
    settingsInactivityJob =
      viewModelScope.launch {
        var sec = timeoutSec
        while (sec > 0 && isActive) {
          _settingsRemainingSec.value = sec
          delay(1000L)
          if (!_isSettingsTimerPaused.value) {
            sec--
          }
        }
        if (isActive && !_isSettingsTimerPaused.value) {
          _nightPreviewActive.value = false
          _isSettingsOpen.value = false
        }
      }
  }

  // --- Language & Weather Settings ---

  fun setAppLanguage(language: AppLanguage) {
    resetSettingsInactivityTimer()
    _clockDate.value = formatDateNow(language)
    viewModelScope.launch { settingsRepo.saveAppLanguage(language) }
  }

  fun selectWeatherProvider(provider: WeatherProvider) {
    resetSettingsInactivityTimer()
    if (provider == weatherProvider.value) {
      viewModelScope.launch { fetchWeatherNow(weatherLocation.value, provider, appLanguage.value) }
    } else {
      cachedForecast = null
      _weatherState.value = WeatherUiState.Loading
      viewModelScope.launch { settingsRepo.saveWeatherProvider(provider) }
    }
  }

  fun searchLocations(query: String) {
    resetSettingsInactivityTimer()
    if (query.trim().length < 2) {
      _locationSearchResults.value = emptyList()
      _locationSearchError.value = null
      return
    }
    viewModelScope.launch {
      val lang = appLanguage.value
      _isSearchingLocations.value = true
      _locationSearchError.value = null
      runCatching { weatherRepo.searchLocations(query, lang) }
        .onSuccess { results ->
          _locationSearchResults.value = results
          if (results.isEmpty()) {
            _locationSearchError.value =
              if (lang == AppLanguage.EN) "Location not found" else "Místo nenalezeno"
          }
        }
        .onFailure { e ->
          _locationSearchError.value =
            e.localizedMessage
              ?: if (lang == AppLanguage.EN) "Location search failed" else "Chyba vyhledávání místa"
        }
      _isSearchingLocations.value = false
    }
  }

  fun selectWeatherLocation(location: WeatherLocation) {
    resetSettingsInactivityTimer()
    if (location == weatherLocation.value) {
      viewModelScope.launch { fetchWeatherNow(location, weatherProvider.value, appLanguage.value) }
    } else {
      cachedForecast = null
      _weatherState.value = WeatherUiState.Loading
      viewModelScope.launch {
        settingsRepo.saveWeatherLocation(location)
      }
    }
  }

  fun setUseDeviceWeatherLocation(enabled: Boolean) {
    resetSettingsInactivityTimer()
    _deviceLocationError.value = null
    viewModelScope.launch {
      settingsRepo.saveUseDeviceWeatherLocation(enabled)
      if (enabled && DeviceLocationResolver.hasLocationPermission(getApplication())) {
        detectAndSelectDeviceWeatherLocationInternal(silent = false)
      }
    }
  }

  fun detectAndSelectDeviceWeatherLocation() {
    resetSettingsInactivityTimer()
    viewModelScope.launch {
      detectAndSelectDeviceWeatherLocationInternal(silent = false)
    }
  }

  fun clearDeviceLocationError() {
    _deviceLocationError.value = null
  }

  private suspend fun detectAndSelectDeviceWeatherLocationInternal(silent: Boolean) {
    _isResolvingDeviceLocation.value = true
    _deviceLocationError.value = null
    val res = DeviceLocationResolver.resolveCurrentWeatherLocation(getApplication(), appLanguage.value)
    res.fold(
      onSuccess = { detected ->
        cachedForecast = null
        settingsRepo.saveWeatherLocation(detected)
      },
      onFailure = { err ->
        if (!silent) {
          _deviceLocationError.value =
            err.message
              ?: if (appLanguage.value == AppLanguage.EN) "Failed to detect device location."
              else "Polohu zařízení se nepodařilo zjistit."
        }
      },
    )
    _isResolvingDeviceLocation.value = false
  }

  fun updateWeatherToggles(transform: (WeatherMetricToggle) -> WeatherMetricToggle) {
    resetSettingsInactivityTimer()
    val updated = transform(weatherToggles.value)
    viewModelScope.launch { settingsRepo.saveWeatherToggles(updated) }
  }

  fun saveWeatherCity(location: WeatherLocation) {
    resetSettingsInactivityTimer()
    val existing = savedWeatherLocations.value
    if (existing.any { it.name == location.name && it.latitude == location.latitude && it.longitude == location.longitude }) {
      return
    }
    viewModelScope.launch { settingsRepo.saveSavedWeatherLocations(existing + location) }
  }

  fun removeSavedWeatherCity(location: WeatherLocation) {
    resetSettingsInactivityTimer()
    val updated =
      savedWeatherLocations.value.filterNot {
        it.name == location.name && it.latitude == location.latitude && it.longitude == location.longitude
      }
    viewModelScope.launch { settingsRepo.saveSavedWeatherLocations(updated) }
  }

  // --- Display, Auto-Brightness, Battery & Night Mode ---

  fun startLightMonitoring() {
    ambientLightMonitor.start()
    batteryMonitor.start()
  }

  fun stopLightMonitoring() {
    ambientLightMonitor.stop()
    batteryMonitor.stop()
    persistSelectedRadioStationNow()
  }

  fun updateDisplaySettings(transform: (DisplaySettings) -> DisplaySettings) {
    resetSettingsInactivityTimer()
    val updated = transform(displaySettings.value)
    viewModelScope.launch { settingsRepo.saveDisplaySettings(updated) }
  }

  fun setNightBrightnessPreview(enabled: Boolean) {
    resetSettingsInactivityTimer()
    _nightPreviewActive.value = enabled
  }

  fun updateAppearanceSettings(transform: (AppearanceSettings) -> AppearanceSettings) {
    resetSettingsInactivityTimer()
    val previous = appearanceSettings.value
    val updated = transform(previous)
    viewModelScope.launch {
      settingsRepo.saveAppearanceSettings(updated)
      if (previous.widgetThemeId != updated.widgetThemeId || previous.appColorSchemeId != updated.appColorSchemeId) {
        val ctx = getApplication<Application>()
        RadioWidgetProvider.requestSyncFromRepository(ctx)
        IntercomWidgetProvider.requestSyncFromRepository(ctx)
      }
    }
  }

  // --- Camera Settings & Multi-Protocol Network Discovery ---

  fun setCameraDisplayCount(count: Int) {
    resetSettingsInactivityTimer()
    val normalized = SettingsRepository.normalizeCameraDisplayCount(count)
    viewModelScope.launch { settingsRepo.saveCameraDisplayCount(normalized) }
  }

  fun setCameraFullscreenDurationSec(seconds: Int) {
    resetSettingsInactivityTimer()
    val normalized = FullscreenPreviewDurationMath.normalizeDurationSeconds(seconds)
    viewModelScope.launch { settingsRepo.saveCameraFullscreenDurationSec(normalized) }
  }

  fun scanOnvifCameras(customSubnetsOrIps: String? = null) {
    resetSettingsInactivityTimer()
    if (_isScanningOnvif.value) return
    val isEn = appLanguage.value == AppLanguage.EN
    viewModelScope.launch {
      val effectiveSubnets =
        if (customSubnetsOrIps != null) {
          val trimmed = customSubnetsOrIps.trim()
          settingsRepo.saveCustomLanSubnets(trimmed)
          trimmed
        } else {
          customLanSubnets.value
        }
      _isScanningOnvif.value = true
      _onvifStatusMessage.value =
        if (isEn) "Scanning LAN (Tapo, ONVIF, EseeCloud, XMEye, Dahua, LSC, RTSP, HTTP)..."
        else "Prohledávám síť (Tapo, ONVIF, EseeCloud, XMEye, Dahua, LSC, RTSP, HTTP)..."
      val found =
        cameraDiscoveryManager.discoverAllCameras(
          customSubnetsOrIps = effectiveSubnets,
        )
      _discoveredCameras.value = found
      _onvifStatusMessage.value =
        if (found.isEmpty()) {
          if (isEn) "No network cameras found. Check custom IPs/subnets or \"Add NVR\"."
          else "Žádné kamery nebyly nalezeny. Zkuste vlastní IP/podsítě nebo „Přidat NVR“."
        } else {
          if (isEn) "Found ${found.size} device(s). Pick a channel and camera slot 1–4."
          else "Nalezeno zařízení v síti: ${found.size}. Vyberte kanál a pozici 1–4."
        }
      _isScanningOnvif.value = false
      resetSettingsInactivityTimer()
    }
  }

  fun assignDiscoveredCameraToSlot(
    discovered: DiscoveredNetworkCamera,
    targetSlotIndex: Int,
    username: String,
    password: String,
    channelIndex: Int = 0,
  ) {
    resetSettingsInactivityTimer()
    viewModelScope.launch {
      _discoveredCameras.update { list ->
        list.map {
          if (it.id == discovered.id) it.copy(isResolvingUri = true, resolveError = null) else it
        }
      }

      val resolvedResult =
        cameraDiscoveryManager.resolveChannelStreamUri(
          camera = discovered,
          channelIndex = channelIndex,
          username = username.trim(),
          password = password,
        )

      resolvedResult
        .onSuccess { streamUri ->
          _discoveredCameras.update { list ->
            list.map {
              if (it.id == discovered.id) {
                it.copy(isResolvingUri = false, resolvedStreamUrl = streamUri)
              } else {
                it
              }
            }
          }
          val slotTitle =
            if (discovered.isNvr || channelIndex > 0) {
              "${discovered.name.take(18)} K${channelIndex + 1}"
            } else {
              discovered.name.take(24)
            }
          val isCloudAllocated = discovered.discoveryType.equals("LSC Cloud", ignoreCase = true)
          val updatedSlot =
            CameraSlot(
              slotIndex = targetSlotIndex,
              name = slotTitle,
              streamUrl = streamUri,
              username = if (isCloudAllocated) "" else username.trim(),
              password = if (isCloudAllocated) "" else password,
              onvifDeviceAddress = discovered.ipAddress,
              protocolLabel = discovered.discoveryType,
            )
          saveSingleSlot(updatedSlot)
          _onvifStatusMessage.value =
            "Kamera ${updatedSlot.name} (${discovered.discoveryType}) uložena do pozice ${targetSlotIndex + 1}."
        }
        .onFailure { err ->
          _discoveredCameras.update { list ->
            list.map {
              if (it.id == discovered.id) {
                it.copy(
                  isResolvingUri = false,
                  resolveError = err.localizedMessage ?: "Nepodařilo se získat adresu streamu",
                )
              } else {
                it
              }
            }
          }
          _onvifStatusMessage.value = err.localizedMessage ?: "Chyba při připojování ke kameře"
        }
      resetSettingsInactivityTimer()
    }
  }

  fun assignAllFourNvrChannels(
    discovered: DiscoveredNetworkCamera,
    username: String,
    password: String,
    startChannelZeroBased: Int = 0,
  ) {
    resetSettingsInactivityTimer()
    viewModelScope.launch {
      _discoveredCameras.update { list ->
        list.map {
          if (it.id == discovered.id) it.copy(isResolvingUri = true, resolveError = null) else it
        }
      }
      _onvifStatusMessage.value = "Připojuji 4 kanály NVR (${discovered.ipAddress})..."

      val preset =
        NvrProtocolPreset.entries.firstOrNull {
          it.id.equals(discovered.discoveryType, ignoreCase = true)
        } ?: NvrProtocolPreset.ESEECLOUD_JOOAN

      val batchResult =
        cameraDiscoveryManager.connectNvrFourChannels(
          ipAddress = discovered.ipAddress,
          preset = preset,
          rtspPort = discovered.rtspPort,
          username = username.trim(),
          password = password,
          startChannelZeroBased = startChannelZeroBased,
        )

      batchResult
        .onSuccess { res ->
          settingsRepo.saveCameras(res.slots)
          _discoveredCameras.update { list ->
            list.map {
              if (it.id == discovered.id) it.copy(isResolvingUri = false, resolveError = null) else it
            }
          }
          _onvifStatusMessage.value = res.statusMessage
        }
        .onFailure { err ->
          val msg = err.localizedMessage ?: "Nepodařilo se připojit kanály NVR"
          _discoveredCameras.update { list ->
            list.map {
              if (it.id == discovered.id) it.copy(isResolvingUri = false, resolveError = msg) else it
            }
          }
          _onvifStatusMessage.value = msg
        }
      resetSettingsInactivityTimer()
    }
  }

  fun connectManualNvr(
    ipAddress: String,
    preset: NvrProtocolPreset,
    rtspPort: Int,
    username: String,
    password: String,
    startChannelZeroBased: Int,
    onCompleted: (Boolean, String) -> Unit,
  ) {
    connectManualNvrChannels(
      ipAddress = ipAddress,
      preset = preset,
      rtspPort = rtspPort,
      username = username,
      password = password,
      channelsZeroBased = (0..3).map { (startChannelZeroBased + it).coerceIn(0, 7) },
      onCompleted = onCompleted,
    )
  }

  fun connectManualNvrChannels(
    ipAddress: String,
    preset: NvrProtocolPreset,
    rtspPort: Int,
    username: String,
    password: String,
    channelsZeroBased: List<Int>,
    onCompleted: (Boolean, String) -> Unit,
  ) {
    resetSettingsInactivityTimer()
    viewModelScope.launch {
      val result =
        cameraDiscoveryManager.connectNvrChannels(
          ipAddress = ipAddress,
          preset = preset,
          rtspPort = rtspPort,
          username = username.trim(),
          password = password,
          channelsZeroBased = channelsZeroBased,
          existingSlots = cameras.value,
        )
      result
        .onSuccess { res ->
          settingsRepo.saveCameras(res.slots)
          _onvifStatusMessage.value = res.statusMessage
          onCompleted(true, res.statusMessage)
        }
        .onFailure { err ->
          val msg = err.localizedMessage ?: "Chyba při připojování k NVR"
          _onvifStatusMessage.value = msg
          onCompleted(false, msg)
        }
      resetSettingsInactivityTimer()
    }
  }

  fun importStreamsFromGo2Rtc(
    host: String,
    apiPort: Int,
    rtspPort: Int,
    onCompleted: (Boolean, String) -> Unit,
  ) {
    resetSettingsInactivityTimer()
    viewModelScope.launch {
      go2RtcClient.fetchStreams(host = host, apiPort = apiPort, rtspPort = rtspPort)
        .onSuccess { res ->
          val topFour = res.streams.take(4)
          val updatedSlots =
            (0..3).map { idx ->
              val stream = topFour.getOrNull(idx)
              if (stream != null) {
                CameraSlot(
                  slotIndex = idx,
                  name = stream.name.take(24),
                  streamUrl = stream.rtspUrl,
                  onvifDeviceAddress = host.trim(),
                  protocolLabel = "go2rtc",
                )
              } else {
                cameras.value.getOrNull(idx) ?: CameraSlot(slotIndex = idx)
              }
            }
          settingsRepo.saveCameras(updatedSlots)
          _onvifStatusMessage.value = res.statusMessage
          onCompleted(true, res.statusMessage)
        }
        .onFailure { err ->
          val msg = err.localizedMessage ?: "Nepodařilo se připojit k go2rtc"
          _onvifStatusMessage.value = msg
          onCompleted(false, msg)
        }
      resetSettingsInactivityTimer()
    }
  }

  fun registerEseeCloudInGo2Rtc(
    go2RtcHost: String,
    apiPort: Int,
    rtspPort: Int,
    nvrIp: String,
    nvrPort: Int,
    username: String,
    password: String,
    channelsZeroBased: List<Int>,
    streamQualityIndex: Int,
    onCompleted: (Boolean, String) -> Unit,
  ) {
    resetSettingsInactivityTimer()
    viewModelScope.launch {
      go2RtcClient.registerEseeCloudBubbleStreams(
        go2RtcHost = go2RtcHost,
        apiPort = apiPort,
        rtspPort = rtspPort,
        nvrIp = nvrIp,
        nvrPort = nvrPort,
        username = username,
        password = password,
        channelsZeroBased = channelsZeroBased,
        streamQualityIndex = streamQualityIndex,
      )
        .onSuccess { res ->
          val current = cameras.value
          val updatedSlots =
            (0..3).map { idx ->
              val stream = res.streams.getOrNull(idx)
              if (stream != null) {
                CameraSlot(
                  slotIndex = idx,
                  name = stream.name.uppercase(),
                  streamUrl = stream.rtspUrl,
                  onvifDeviceAddress = nvrIp.trim(),
                  protocolLabel = "go2rtc",
                )
              } else {
                current.getOrNull(idx)?.copy(slotIndex = idx) ?: CameraSlot(slotIndex = idx)
              }
            }
          settingsRepo.saveCameras(updatedSlots)
          _onvifStatusMessage.value = res.statusMessage
          onCompleted(true, res.statusMessage)
        }
        .onFailure { err ->
          val msg = err.localizedMessage ?: "Nepodařilo se odeslat streamy do go2rtc"
          _onvifStatusMessage.value = msg
          onCompleted(false, msg)
        }
      resetSettingsInactivityTimer()
    }
  }

  fun registerTuyaInGo2Rtc(
    go2RtcHost: String,
    apiPort: Int,
    rtspPort: Int,
    targetSlotIndex: Int,
    streamName: String,
    region: TuyaRegion,
    authMode: TuyaAuthMode,
    deviceId: String,
    email: String,
    password: String,
    uid: String,
    clientId: String,
    clientSecret: String,
    useSubStream: Boolean,
    onCompleted: (Boolean, String) -> Unit,
  ) {
    resetSettingsInactivityTimer()
    viewModelScope.launch {
      go2RtcClient.registerTuyaStream(
        go2RtcHost = go2RtcHost,
        apiPort = apiPort,
        rtspPort = rtspPort,
        streamName = streamName,
        region = region,
        authMode = authMode,
        deviceId = deviceId,
        email = email,
        password = password,
        uid = uid,
        clientId = clientId,
        clientSecret = clientSecret,
        useSubStream = useSubStream,
      )
        .onSuccess { res ->
          val stream = res.streams.firstOrNull()
          if (stream != null) {
            val safeIdx = targetSlotIndex.coerceIn(0, 3)
            val existing = cameras.value.getOrNull(safeIdx) ?: CameraSlot(slotIndex = safeIdx)
            val updatedSlot =
              existing.copy(
                slotIndex = safeIdx,
                name = existing.name.ifBlank { stream.name.replace('_', ' ').replaceFirstChar { it.uppercase() } },
                streamUrl = stream.rtspUrl,
                onvifDeviceAddress = go2RtcHost.trim().ifBlank { "127.0.0.1" },
                protocolLabel = "go2rtc · Tuya",
              )
            saveSingleSlot(updatedSlot)
          }
          _onvifStatusMessage.value = res.statusMessage
          onCompleted(true, res.statusMessage)
        }
        .onFailure { err ->
          val msg = err.localizedMessage ?: "Nepodařilo se odeslat Tuya/SmartLife stream do go2rtc"
          _onvifStatusMessage.value = msg
          onCompleted(false, msg)
        }
      resetSettingsInactivityTimer()
    }
  }

  fun saveCameraSlot(slot: CameraSlot) {
    resetSettingsInactivityTimer()
    viewModelScope.launch { saveSingleSlot(slot) }
  }

  fun clearCameraSlot(slotIndex: Int) {
    resetSettingsInactivityTimer()
    viewModelScope.launch { saveSingleSlot(CameraSlot(slotIndex = slotIndex)) }
  }

  fun moveCameraSlot(fromIndex: Int, toIndex: Int) {
    resetSettingsInactivityTimer()
    if (fromIndex !in 0..3 || toIndex !in 0..3 || fromIndex == toIndex) return
    val current = cameras.value.toMutableList()
    val a = current[fromIndex]
    val b = current[toIndex]
    current[fromIndex] = b.copy(slotIndex = fromIndex)
    current[toIndex] = a.copy(slotIndex = toIndex)
    viewModelScope.launch { settingsRepo.saveCameras(current) }
  }

  private suspend fun saveSingleSlot(slot: CameraSlot) {
    val updated =
      cameras.value.map { existing ->
        if (existing.slotIndex == slot.slotIndex) slot else existing
      }
    settingsRepo.saveCameras(updated)
  }

  // --- Camera Continuous & Motion Recording Storage & Archive ---

  fun updateRecordingStorageLocation(location: RecordingStorageLocation) {
    resetSettingsInactivityTimer()
    val updated = recordingStorageSettings.value.copy(locationTypeId = location.id)
    viewModelScope.launch { settingsRepo.saveRecordingStorageSettings(updated) }
  }

  fun setCustomRecordingFolder(
    treeUri: Uri,
    displayLabel: String,
    location: RecordingStorageLocation = RecordingStorageLocation.APP_EXTERNAL_PRIMARY,
  ) {
    resetSettingsInactivityTimer()
    recordingCoordinator.storageManager.persistSafPermission(treeUri)
    val targetLocation =
      if (location == RecordingStorageLocation.SD_CARD_APP) {
        RecordingStorageLocation.SD_CARD_APP
      } else {
        RecordingStorageLocation.APP_EXTERNAL_PRIMARY
      }
    val updated =
      RecordingStorageSettings(
        locationTypeId = targetLocation.id,
        customTreeUri = treeUri.toString(),
        customFolderLabel = displayLabel,
      )
    viewModelScope.launch { settingsRepo.saveRecordingStorageSettings(updated) }
  }

  fun refreshRecordings() {
    resetSettingsInactivityTimer()
    recordingCoordinator.refreshNow()
  }

  fun deleteRecordedSegment(segment: RecordedSegmentInfo) {
    resetSettingsInactivityTimer()
    recordingCoordinator.deleteSegment(segment)
  }

  fun clearCameraRecordings(slotIndex: Int) {
    resetSettingsInactivityTimer()
    recordingCoordinator.clearAllSegmentsForCamera(slotIndex)
  }

  // --- Online Radio Controls & Internet Directory ---

  fun selectRadioStation(station: RadioStation) {
    selectActiveRadioStation(ActiveRadioStation.fromPreset(station))
  }

  fun selectActiveRadioStation(station: ActiveRadioStation) {
    radioController.setSelectedActiveStation(
      station = station,
      preset = RadioStation.fromId(station.id),
    )
    viewModelScope.launch { settingsRepo.saveSelectedRadioId(station.id) }
  }

  fun searchInternetRadios(query: String) {
    resetSettingsInactivityTimer()
    if (query.trim().length < 2) {
      _radioSearchResults.value = emptyList()
      _radioSearchError.value = null
      return
    }
    viewModelScope.launch {
      _isSearchingRadios.value = true
      _radioSearchError.value = null
      runCatching { radioDirectoryClient.searchStations(query) }
        .onSuccess { results ->
          _radioSearchResults.value = results
          if (results.isEmpty()) {
            _radioSearchError.value = "Žádná stanice nenalezena"
          }
        }
        .onFailure { err ->
          _radioSearchError.value = err.localizedMessage ?: "Chyba vyhledávání rádií"
        }
      _isSearchingRadios.value = false
    }
  }

  fun loadCzechInternetRadios() {
    resetSettingsInactivityTimer()
    viewModelScope.launch {
      _isSearchingRadios.value = true
      _radioSearchError.value = null
      runCatching { radioDirectoryClient.fetchCzechStations() }
        .onSuccess { results ->
          _radioSearchResults.value = results
          if (results.isEmpty()) {
            _radioSearchError.value = "Žádná česká stanice nenalezena"
          }
        }
        .onFailure { err ->
          _radioSearchError.value = err.localizedMessage ?: "Nepodařilo se načíst česká rádia"
        }
      _isSearchingRadios.value = false
    }
  }

  fun toggleFavoriteRadio(station: RadioDirectoryStation) {
    resetSettingsInactivityTimer()
    val fav = station.toFavorite()
    val current = favoriteRadios.value
    val exists = current.any { it.id == fav.id || it.streamUrl.equals(fav.streamUrl, ignoreCase = true) }
    val updated =
      if (exists) {
        current.filterNot { it.id == fav.id || it.streamUrl.equals(fav.streamUrl, ignoreCase = true) }
      } else {
        current + fav
      }
    viewModelScope.launch { settingsRepo.saveFavoriteRadios(updated) }
  }

  fun removeFavoriteRadio(favoriteId: String) {
    resetSettingsInactivityTimer()
    val updated = favoriteRadios.value.filterNot { it.id == favoriteId }
    viewModelScope.launch {
      settingsRepo.saveFavoriteRadios(updated)
      if (radioState.value.activeStation.id == favoriteId) {
        selectRadioStation(RadioStation.KISS)
      }
    }
  }

  fun setRadioAutoPlayOnLaunch(enabled: Boolean) {
    resetSettingsInactivityTimer()
    viewModelScope.launch {
      settingsRepo.saveRadioAutoPlayOnLaunch(enabled)
    }
  }

  fun persistSelectedRadioStationNow() {
    val activeId = radioController.state.value.activeStation.id
    if (activeId.isBlank()) return
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      withContext(NonCancellable) {
        runCatching { settingsRepo.saveSelectedRadioId(activeId) }
      }
    }
  }

  fun toggleRadioPlayStop() {
    radioController.togglePlayStop()
  }

  fun increaseRadioVolume() {
    radioController.increaseVolume()
  }

  fun decreaseRadioVolume() {
    radioController.decreaseVolume()
  }

  // --- Video & Audio LAN Intercom Controls ---

  fun saveIntercomDeviceName(rawName: String) {
    resetSettingsInactivityTimer()
    val cleanName = IntercomPairingCrypto.sanitizeDeviceName(rawName, Build.MODEL ?: "Panel")
    viewModelScope.launch {
      settingsRepo.saveIntercomSettings(intercomSettings.value.copy(deviceName = cleanName))
    }
  }

  fun saveIntercomPairingPassword(rawPassword: String) {
    resetSettingsInactivityTimer()
    val hash = IntercomPairingCrypto.hashPassword(rawPassword)
    viewModelScope.launch {
      settingsRepo.saveIntercomSettings(intercomSettings.value.copy(pairingPasswordHash = hash))
    }
  }

  fun scanIntercomNetwork() {
    resetSettingsInactivityTimer()
    intercomEngine.scanNetworkNow()
  }

  fun pairWithIntercomPeer(
    peer: DiscoveredIntercomPeer,
    passwordPlaintext: String,
    onCompleted: (Boolean, String) -> Unit,
  ) {
    resetSettingsInactivityTimer()
    viewModelScope.launch {
      val result = intercomEngine.pairWithPeer(peer, passwordPlaintext)
      result
        .onSuccess { contact ->
          val msg =
            if (appLanguage.value == AppLanguage.EN) "${contact.name} paired"
            else "Spárováno s ${contact.name}"
          onCompleted(true, msg)
        }
        .onFailure { err ->
          onCompleted(
            false,
            err.localizedMessage
              ?: if (appLanguage.value == AppLanguage.EN) "Pairing failed" else "Párování se nezdařilo",
          )
        }
      resetSettingsInactivityTimer()
    }
  }

  fun reorderIntercomContact(deviceId: String, delta: Int) {
    resetSettingsInactivityTimer()
    val current = intercomSettings.value
    val reordered = IntercomContactListMath.reorderContact(current.contacts, deviceId, delta)
    viewModelScope.launch {
      settingsRepo.saveIntercomSettings(current.copy(contacts = reordered))
    }
  }

  fun removeIntercomContact(deviceId: String) {
    resetSettingsInactivityTimer()
    val current = intercomSettings.value
    val updated = IntercomContactListMath.removeContact(current.contacts, deviceId)
    viewModelScope.launch {
      settingsRepo.saveIntercomSettings(current.copy(contacts = updated))
    }
  }

  fun updateIntercomDndDuration(durationMinutes: Int) {
    resetSettingsInactivityTimer()
    val normalized = IntercomDndMath.normalizeDurationMinutes(durationMinutes)
    val current = intercomSettings.value
    val updatedUntil =
      if (current.isDndActive()) IntercomDndMath.computeDndUntilMs(normalized)
      else current.dndUntilEpochMs
    viewModelScope.launch {
      settingsRepo.saveIntercomSettings(
        current.copy(dndDurationMinutes = normalized, dndUntilEpochMs = updatedUntil)
      )
    }
  }

  fun toggleIntercomDnd() {
    val current = intercomSettings.value
    val now = System.currentTimeMillis()
    val nextUntil =
      if (IntercomDndMath.isDndActive(current.dndUntilEpochMs, now)) 0L
      else IntercomDndMath.computeDndUntilMs(current.dndDurationMinutes, now)
    viewModelScope.launch {
      settingsRepo.saveIntercomSettings(current.copy(dndUntilEpochMs = nextUntil))
    }
  }

  fun toggleIntercomSilentMode() {
    val current = intercomSettings.value
    viewModelScope.launch {
      settingsRepo.saveIntercomSettings(current.copy(silentMode = !current.silentMode))
    }
  }

  fun selectIntercomRingtone(preset: IntercomRingtonePreset) {
    resetSettingsInactivityTimer()
    viewModelScope.launch {
      settingsRepo.saveIntercomSettings(intercomSettings.value.copy(ringtoneId = preset.id))
    }
  }

  fun previewIntercomRingtone(preset: IntercomRingtonePreset, volumePercent: Int) {
    resetSettingsInactivityTimer()
    intercomEngine.previewRingtone(preset, volumePercent)
  }

  fun updateIntercomRingtoneVolume(volumePercent: Int) {
    resetSettingsInactivityTimer()
    viewModelScope.launch {
      settingsRepo.saveIntercomSettings(
        intercomSettings.value.copy(ringtoneVolumePercent = volumePercent.coerceIn(0, 100))
      )
    }
  }

  fun toggleIntercomAutoAnswer(enabled: Boolean) {
    resetSettingsInactivityTimer()
    viewModelScope.launch {
      settingsRepo.saveIntercomSettings(intercomSettings.value.copy(autoAnswerEnabled = enabled))
    }
  }

  fun callIntercomContact(contact: IntercomContact) {
    intercomEngine.startOutgoingCall(contact)
  }

  fun inviteIntercomContact(contact: IntercomContact) {
    intercomEngine.inviteContactToActiveCall(contact)
  }

  fun acceptIntercomCall() {
    intercomEngine.acceptIncomingCall()
  }

  fun declineIntercomCall() {
    intercomEngine.declineIncomingCall()
  }

  fun acceptIntercomJoinRequest() {
    intercomEngine.acceptPendingJoinCall()
  }

  fun declineIntercomJoinRequest() {
    intercomEngine.declinePendingJoinCall()
  }

  fun cancelOutgoingIntercomParticipant(deviceId: String) {
    intercomEngine.cancelOutgoingParticipant(deviceId)
  }

  fun hangUpIntercomParticipant(deviceId: String) {
    intercomEngine.hangUpParticipant(deviceId)
  }

  fun hangUpIntercomCall() {
    intercomEngine.hangUpCall()
  }

  fun toggleIntercomMicMute() {
    intercomEngine.toggleMicMute()
  }

  fun submitLocalIntercomVideoFrame(jpegBytes: ByteArray) {
    intercomEngine.submitLocalVideoFrame(jpegBytes)
  }

  fun clearIntercomStatusBanner() {
    intercomEngine.clearStatusBanner()
  }

  override fun onCleared() {
    persistSelectedRadioStationNow()
    super.onCleared()
    fullscreenTimerJob?.cancel()
    settingsInactivityJob?.cancel()
    ambientLightMonitor.stop()
    batteryMonitor.stop()
    if (!com.example.data.RadioPlaybackService.isServiceActive) {
      radioController.stopPlayback()
    }
  }
}
