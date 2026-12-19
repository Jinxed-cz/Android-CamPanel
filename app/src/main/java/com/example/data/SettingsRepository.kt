package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppColorSchemePreset
import com.example.model.AppLanguage
import com.example.model.AppOrientationMode
import com.example.model.AppearanceSettings
import com.example.model.CameraSlot
import com.example.model.ClockStylePreset
import com.example.model.DashboardMediaSlotMode
import com.example.model.DisplaySettings
import android.os.Build
import com.example.model.DND_INFINITE_MINUTES
import com.example.model.FavoriteRadioStation
import com.example.model.FullscreenPreviewDurationMath
import com.example.model.IntercomContact
import com.example.model.IntercomDndMath
import com.example.model.IntercomPairingCrypto
import com.example.model.IntercomRingtonePreset
import com.example.model.IntercomSettings
import com.example.model.MAX_INTERCOM_CONTACTS
import com.example.model.RadarMapThemeMode
import com.example.model.RadioStation
import com.example.model.RecordingStorageLocation
import com.example.model.RecordingStorageSettings
import com.example.model.WeatherColorThemePreset
import com.example.model.WeatherLocation
import com.example.model.WeatherMetricToggle
import com.example.model.WeatherProvider
import com.example.model.WidgetThemeMode
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dashboardDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "campanel_prefs")

class SettingsRepository(private val context: Context) {

  private val moshi = Moshi.Builder().build()
  private val cameraListType =
    Types.newParameterizedType(List::class.java, CameraSlot::class.java)
  private val cameraListAdapter = moshi.adapter<List<CameraSlot>>(cameraListType)
  private val weatherListType =
    Types.newParameterizedType(List::class.java, WeatherLocation::class.java)
  private val weatherListAdapter = moshi.adapter<List<WeatherLocation>>(weatherListType)
  private val favoriteRadioListType =
    Types.newParameterizedType(List::class.java, FavoriteRadioStation::class.java)
  private val favoriteRadioListAdapter =
    moshi.adapter<List<FavoriteRadioStation>>(favoriteRadioListType)

  private val intercomContactListType =
    Types.newParameterizedType(List::class.java, IntercomContact::class.java)
  private val intercomContactListAdapter =
    moshi.adapter<List<IntercomContact>>(intercomContactListType)

  private object Keys {
    val CAMERAS_JSON = stringPreferencesKey("cameras_json")
    val LOC_NAME = stringPreferencesKey("weather_loc_name")
    val LOC_REGION = stringPreferencesKey("weather_loc_region")
    val LOC_LAT = doublePreferencesKey("weather_loc_lat")
    val LOC_LON = doublePreferencesKey("weather_loc_lon")
    val WEATHER_PROVIDER = stringPreferencesKey("weather_provider")
    val APP_LANGUAGE = stringPreferencesKey("app_language")
    val SHOW_RAIN = booleanPreferencesKey("show_rain")
    val SHOW_SNOW = booleanPreferencesKey("show_snow")
    val SHOW_TEMP = booleanPreferencesKey("show_temp")
    val SHOW_PRESSURE = booleanPreferencesKey("show_pressure")
    val RADIO_STATION_ID = stringPreferencesKey("radio_station_id")
    val RADIO_AUTO_PLAY_ON_LAUNCH = booleanPreferencesKey("radio_auto_play_on_launch")
    val DISPLAY_KEEP_SCREEN_ON = booleanPreferencesKey("display_keep_screen_on")
    val DISPLAY_AUTO_BRIGHTNESS = booleanPreferencesKey("display_auto_brightness")
    val DISPLAY_NIGHT_MODE_ENABLED = booleanPreferencesKey("display_night_mode_enabled")
    val DISPLAY_NIGHT_START_HOUR = intPreferencesKey("display_night_start_hour")
    val DISPLAY_NIGHT_START_MIN = intPreferencesKey("display_night_start_min")
    val DISPLAY_NIGHT_END_HOUR = intPreferencesKey("display_night_end_hour")
    val DISPLAY_NIGHT_END_MIN = intPreferencesKey("display_night_end_min")
    val DISPLAY_NIGHT_BRIGHTNESS_PCT = intPreferencesKey("display_night_brightness_pct")
    val SAVED_WEATHER_LOCATIONS_JSON = stringPreferencesKey("saved_weather_locations_json")
    val FAVORITE_RADIOS_JSON = stringPreferencesKey("favorite_radios_json")
    val APPEARANCE_APP_SCHEME = stringPreferencesKey("appearance_app_scheme")
    val APPEARANCE_WEATHER_THEME = stringPreferencesKey("appearance_weather_theme")
    val APPEARANCE_CLOCK_STYLE = stringPreferencesKey("appearance_clock_style")
    val APPEARANCE_CLOCK_SECONDS = booleanPreferencesKey("appearance_clock_seconds")
    val APPEARANCE_BATTERY_VISIBLE = booleanPreferencesKey("appearance_battery_visible")
    val APPEARANCE_ORIENTATION_MODE = stringPreferencesKey("appearance_orientation_mode")
    val APPEARANCE_MEDIA_SLOT_MODE = stringPreferencesKey("appearance_media_slot_mode")
    val APPEARANCE_FEATURE_WEATHER = booleanPreferencesKey("appearance_feature_weather")
    val APPEARANCE_FEATURE_RADIO = booleanPreferencesKey("appearance_feature_radio")
    val APPEARANCE_FEATURE_RADAR = booleanPreferencesKey("appearance_feature_radar")
    val APPEARANCE_FEATURE_INTERCOM = booleanPreferencesKey("appearance_feature_intercom")
    val APPEARANCE_WIDGET_THEME = stringPreferencesKey("appearance_widget_theme")
    val APPEARANCE_RADAR_MAP_THEME = stringPreferencesKey("appearance_radar_map_theme")
    val USE_DEVICE_WEATHER_LOCATION = booleanPreferencesKey("use_device_weather_location")
    val CUSTOM_LAN_SUBNETS = stringPreferencesKey("custom_lan_subnets")
    val CAMERA_DISPLAY_COUNT = intPreferencesKey("camera_display_count")
    val CAMERA_FULLSCREEN_DURATION_SEC = intPreferencesKey("camera_fullscreen_duration_sec")
    val RECORDING_STORAGE_LOCATION = stringPreferencesKey("recording_storage_location")
    val RECORDING_CUSTOM_TREE_URI = stringPreferencesKey("recording_custom_tree_uri")
    val RECORDING_CUSTOM_FOLDER_LABEL = stringPreferencesKey("recording_custom_folder_label")
    val INTERCOM_DEVICE_ID = stringPreferencesKey("intercom_device_id")
    val INTERCOM_DEVICE_NAME = stringPreferencesKey("intercom_device_name")
    val INTERCOM_PAIRING_PASS_HASH = stringPreferencesKey("intercom_pairing_pass_hash")
    val INTERCOM_DND_DURATION_MIN = intPreferencesKey("intercom_dnd_duration_min")
    val INTERCOM_DND_UNTIL_MS = stringPreferencesKey("intercom_dnd_until_ms")
    val INTERCOM_SILENT_MODE = booleanPreferencesKey("intercom_silent_mode")
    val INTERCOM_RINGTONE_ID = stringPreferencesKey("intercom_ringtone_id")
    val INTERCOM_RINGTONE_VOL = intPreferencesKey("intercom_ringtone_vol")
    val INTERCOM_AUTO_ANSWER = booleanPreferencesKey("intercom_auto_answer")
    val INTERCOM_CONTACTS_JSON = stringPreferencesKey("intercom_contacts_json")
  }

  companion object {
    fun normalizeCameraDisplayCount(rawCount: Int?): Int =
      when (rawCount) {
        0 -> 0
        1 -> 1
        2 -> 2
        else -> 4
      }
  }

  val camerasFlow: Flow<List<CameraSlot>> =
    context.dashboardDataStore.data.map { prefs ->
      val raw = prefs[Keys.CAMERAS_JSON]
      val parsed =
        if (!raw.isNullOrBlank()) {
          runCatching { cameraListAdapter.fromJson(raw) }.getOrNull()
        } else {
          null
        }
      normalizeSlots(parsed)
    }

  val cameraDisplayCountFlow: Flow<Int> =
    context.dashboardDataStore.data.map { prefs ->
      normalizeCameraDisplayCount(prefs[Keys.CAMERA_DISPLAY_COUNT])
    }

  val cameraFullscreenDurationSecFlow: Flow<Int> =
    context.dashboardDataStore.data.map { prefs ->
      val raw =
        prefs[Keys.CAMERA_FULLSCREEN_DURATION_SEC]
          ?: FullscreenPreviewDurationMath.DEFAULT_FULLSCREEN_SECONDS
      FullscreenPreviewDurationMath.normalizeDurationSeconds(raw)
    }

  val weatherLocationFlow: Flow<WeatherLocation> =
    context.dashboardDataStore.data.map { prefs ->
      WeatherLocation(
        name = prefs[Keys.LOC_NAME] ?: "Praha",
        region = prefs[Keys.LOC_REGION] ?: "Hlavní město Praha, CZ",
        latitude = prefs[Keys.LOC_LAT] ?: 50.0755,
        longitude = prefs[Keys.LOC_LON] ?: 14.4378,
      )
    }

  val weatherProviderFlow: Flow<WeatherProvider> =
    context.dashboardDataStore.data.map { prefs ->
      WeatherProvider.fromId(prefs[Keys.WEATHER_PROVIDER])
    }

  val appLanguageFlow: Flow<AppLanguage> =
    context.dashboardDataStore.data.map { prefs ->
      AppLanguage.fromId(prefs[Keys.APP_LANGUAGE])
    }

  val weatherTogglesFlow: Flow<WeatherMetricToggle> =
    context.dashboardDataStore.data.map { prefs ->
      WeatherMetricToggle(
        showRain = prefs[Keys.SHOW_RAIN] ?: true,
        showSnow = prefs[Keys.SHOW_SNOW] ?: true,
        showTemperature = prefs[Keys.SHOW_TEMP] ?: true,
        showPressure = prefs[Keys.SHOW_PRESSURE] ?: true,
      )
    }

  val radioStationFlow: Flow<RadioStation> =
    context.dashboardDataStore.data.map { prefs ->
      RadioStation.fromId(prefs[Keys.RADIO_STATION_ID])
    }

  val selectedRadioIdFlow: Flow<String> =
    context.dashboardDataStore.data.map { prefs ->
      prefs[Keys.RADIO_STATION_ID] ?: RadioStation.KISS.id
    }

  val radioAutoPlayOnLaunchFlow: Flow<Boolean> =
    context.dashboardDataStore.data.map { prefs ->
      prefs[Keys.RADIO_AUTO_PLAY_ON_LAUNCH] ?: false
    }

  val savedWeatherLocationsFlow: Flow<List<WeatherLocation>> =
    context.dashboardDataStore.data.map { prefs ->
      val raw = prefs[Keys.SAVED_WEATHER_LOCATIONS_JSON]
      if (!raw.isNullOrBlank()) {
        runCatching { weatherListAdapter.fromJson(raw) }.getOrNull().orEmpty()
      } else {
        emptyList()
      }
    }

  val favoriteRadiosFlow: Flow<List<FavoriteRadioStation>> =
    context.dashboardDataStore.data.map { prefs ->
      val raw = prefs[Keys.FAVORITE_RADIOS_JSON]
      if (!raw.isNullOrBlank()) {
        runCatching { favoriteRadioListAdapter.fromJson(raw) }.getOrNull().orEmpty()
      } else {
        emptyList()
      }
    }

  val appearanceSettingsFlow: Flow<AppearanceSettings> =
    context.dashboardDataStore.data.map { prefs ->
      AppearanceSettings(
        appColorSchemeId =
          AppColorSchemePreset.fromId(prefs[Keys.APPEARANCE_APP_SCHEME]).id,
        weatherColorThemeId =
          WeatherColorThemePreset.fromId(prefs[Keys.APPEARANCE_WEATHER_THEME]).id,
        clockStyleId =
          ClockStylePreset.fromId(prefs[Keys.APPEARANCE_CLOCK_STYLE]).id,
        showClockSeconds = true,
        showBatteryStatus = true,
        orientationModeId =
          AppOrientationMode.fromId(prefs[Keys.APPEARANCE_ORIENTATION_MODE]).id,
        dashboardMediaSlotId =
          DashboardMediaSlotMode.fromId(prefs[Keys.APPEARANCE_MEDIA_SLOT_MODE]).id,
        showWeatherForecast = prefs[Keys.APPEARANCE_FEATURE_WEATHER] ?: true,
        showOnlineRadio = prefs[Keys.APPEARANCE_FEATURE_RADIO] ?: true,
        showWeatherRadar = prefs[Keys.APPEARANCE_FEATURE_RADAR] ?: false,
        showIntercom = prefs[Keys.APPEARANCE_FEATURE_INTERCOM] ?: false,
        widgetThemeId =
          WidgetThemeMode.fromId(prefs[Keys.APPEARANCE_WIDGET_THEME]).id,
        radarMapThemeId =
          RadarMapThemeMode.fromId(prefs[Keys.APPEARANCE_RADAR_MAP_THEME]).id,
      )
    }

  val useDeviceWeatherLocationFlow: Flow<Boolean> =
    context.dashboardDataStore.data.map { prefs ->
      prefs[Keys.USE_DEVICE_WEATHER_LOCATION] ?: false
    }

  val customLanSubnetsFlow: Flow<String> =
    context.dashboardDataStore.data.map { prefs ->
      prefs[Keys.CUSTOM_LAN_SUBNETS].orEmpty()
    }

  val displaySettingsFlow: Flow<DisplaySettings> =
    context.dashboardDataStore.data.map { prefs ->
      DisplaySettings(
        keepScreenOn = prefs[Keys.DISPLAY_KEEP_SCREEN_ON] ?: true,
        autoBrightnessEnabled = prefs[Keys.DISPLAY_AUTO_BRIGHTNESS] ?: true,
        nightModeEnabled = prefs[Keys.DISPLAY_NIGHT_MODE_ENABLED] ?: false,
        nightStartHour = (prefs[Keys.DISPLAY_NIGHT_START_HOUR] ?: 22).coerceIn(0, 23),
        nightStartMinute = (prefs[Keys.DISPLAY_NIGHT_START_MIN] ?: 0).coerceIn(0, 59),
        nightEndHour = (prefs[Keys.DISPLAY_NIGHT_END_HOUR] ?: 6).coerceIn(0, 23),
        nightEndMinute = (prefs[Keys.DISPLAY_NIGHT_END_MIN] ?: 0).coerceIn(0, 59),
        nightBrightnessPercent = (prefs[Keys.DISPLAY_NIGHT_BRIGHTNESS_PCT] ?: 3).coerceIn(1, 50),
      )
    }

  val recordingStorageSettingsFlow: Flow<RecordingStorageSettings> =
    context.dashboardDataStore.data.map { prefs ->
      RecordingStorageSettings(
        locationTypeId =
          RecordingStorageLocation.fromId(prefs[Keys.RECORDING_STORAGE_LOCATION]).id,
        customTreeUri = prefs[Keys.RECORDING_CUSTOM_TREE_URI].orEmpty(),
        customFolderLabel = prefs[Keys.RECORDING_CUSTOM_FOLDER_LABEL].orEmpty(),
      )
    }

  val intercomSettingsFlow: Flow<IntercomSettings> =
    context.dashboardDataStore.data.map { prefs ->
      val fallbackName = (Build.MODEL ?: "Panel").take(24).ifBlank { "Panel" }
      val rawContacts = prefs[Keys.INTERCOM_CONTACTS_JSON]
      val parsedContacts =
        if (!rawContacts.isNullOrBlank()) {
          runCatching { intercomContactListAdapter.fromJson(rawContacts) }
            .getOrNull()
            .orEmpty()
            .filter { it.isPaired }
            .sortedBy { it.orderIndex }
            .take(MAX_INTERCOM_CONTACTS)
            .mapIndexed { idx, c -> c.copy(orderIndex = idx) }
        } else {
          emptyList()
        }
      val rawDuration = prefs[Keys.INTERCOM_DND_DURATION_MIN] ?: 60
      val normalizedDuration =
        if (rawDuration == DND_INFINITE_MINUTES) DND_INFINITE_MINUTES
        else IntercomDndMath.normalizeDurationMinutes(rawDuration)
      IntercomSettings(
        localDeviceId = prefs[Keys.INTERCOM_DEVICE_ID].orEmpty(),
        deviceName = IntercomPairingCrypto.sanitizeDeviceName(prefs[Keys.INTERCOM_DEVICE_NAME].orEmpty(), fallbackName),
        pairingPasswordHash = prefs[Keys.INTERCOM_PAIRING_PASS_HASH].orEmpty(),
        dndDurationMinutes = normalizedDuration,
        dndUntilEpochMs = prefs[Keys.INTERCOM_DND_UNTIL_MS]?.toLongOrNull() ?: 0L,
        silentMode = prefs[Keys.INTERCOM_SILENT_MODE] ?: false,
        ringtoneId = IntercomRingtonePreset.fromId(prefs[Keys.INTERCOM_RINGTONE_ID]).id,
        ringtoneVolumePercent = (prefs[Keys.INTERCOM_RINGTONE_VOL] ?: 65).coerceIn(0, 100),
        autoAnswerEnabled = prefs[Keys.INTERCOM_AUTO_ANSWER] ?: false,
        contacts = parsedContacts,
      )
    }

  suspend fun saveCameras(slots: List<CameraSlot>) {
    val normalized = normalizeSlots(slots)
    context.dashboardDataStore.edit { prefs ->
      prefs[Keys.CAMERAS_JSON] = cameraListAdapter.toJson(normalized)
    }
  }

  suspend fun saveCameraDisplayCount(count: Int) {
    val normalized = normalizeCameraDisplayCount(count)
    context.dashboardDataStore.edit { prefs ->
      prefs[Keys.CAMERA_DISPLAY_COUNT] = normalized
    }
  }

  suspend fun saveCameraFullscreenDurationSec(seconds: Int) {
    val normalized = FullscreenPreviewDurationMath.normalizeDurationSeconds(seconds)
    context.dashboardDataStore.edit { prefs ->
      prefs[Keys.CAMERA_FULLSCREEN_DURATION_SEC] = normalized
    }
  }

  suspend fun saveWeatherLocation(location: WeatherLocation) {
    context.dashboardDataStore.edit { prefs ->
      prefs[Keys.LOC_NAME] = location.name
      prefs[Keys.LOC_REGION] = location.region
      prefs[Keys.LOC_LAT] = location.latitude
      prefs[Keys.LOC_LON] = location.longitude
    }
  }

  suspend fun saveWeatherProvider(provider: WeatherProvider) {
    context.dashboardDataStore.edit { prefs -> prefs[Keys.WEATHER_PROVIDER] = provider.id }
  }

  suspend fun saveAppLanguage(language: AppLanguage) {
    context.dashboardDataStore.edit { prefs -> prefs[Keys.APP_LANGUAGE] = language.id }
  }

  suspend fun saveWeatherToggles(toggles: WeatherMetricToggle) {
    context.dashboardDataStore.edit { prefs ->
      prefs[Keys.SHOW_RAIN] = toggles.showRain
      prefs[Keys.SHOW_SNOW] = toggles.showSnow
      prefs[Keys.SHOW_TEMP] = toggles.showTemperature
      prefs[Keys.SHOW_PRESSURE] = toggles.showPressure
    }
  }

  suspend fun saveRadioStation(station: RadioStation) {
    context.dashboardDataStore.edit { prefs -> prefs[Keys.RADIO_STATION_ID] = station.id }
  }

  suspend fun saveSelectedRadioId(radioId: String) {
    context.dashboardDataStore.edit { prefs -> prefs[Keys.RADIO_STATION_ID] = radioId }
  }

  suspend fun saveRadioAutoPlayOnLaunch(enabled: Boolean) {
    context.dashboardDataStore.edit { prefs -> prefs[Keys.RADIO_AUTO_PLAY_ON_LAUNCH] = enabled }
  }

  suspend fun saveSavedWeatherLocations(locations: List<WeatherLocation>) {
    context.dashboardDataStore.edit { prefs ->
      prefs[Keys.SAVED_WEATHER_LOCATIONS_JSON] = weatherListAdapter.toJson(locations)
    }
  }

  suspend fun saveFavoriteRadios(favorites: List<FavoriteRadioStation>) {
    context.dashboardDataStore.edit { prefs ->
      prefs[Keys.FAVORITE_RADIOS_JSON] = favoriteRadioListAdapter.toJson(favorites)
    }
  }

  suspend fun saveAppearanceSettings(settings: AppearanceSettings) {
    context.dashboardDataStore.edit { prefs ->
      prefs[Keys.APPEARANCE_APP_SCHEME] = settings.appColorSchemeId
      prefs[Keys.APPEARANCE_WEATHER_THEME] = settings.weatherColorThemeId
      prefs[Keys.APPEARANCE_CLOCK_STYLE] = settings.clockStyleId
      prefs[Keys.APPEARANCE_CLOCK_SECONDS] = true
      prefs[Keys.APPEARANCE_BATTERY_VISIBLE] = true
      prefs[Keys.APPEARANCE_ORIENTATION_MODE] = settings.orientationMode.id
      prefs[Keys.APPEARANCE_MEDIA_SLOT_MODE] = settings.dashboardMediaSlotMode.id
      prefs[Keys.APPEARANCE_FEATURE_WEATHER] = settings.showWeatherForecast
      prefs[Keys.APPEARANCE_FEATURE_RADIO] = settings.showOnlineRadio
      prefs[Keys.APPEARANCE_FEATURE_RADAR] = settings.showWeatherRadar
      prefs[Keys.APPEARANCE_FEATURE_INTERCOM] = settings.showIntercom
      prefs[Keys.APPEARANCE_WIDGET_THEME] = settings.widgetThemeMode.id
      prefs[Keys.APPEARANCE_RADAR_MAP_THEME] = settings.radarMapThemeMode.id
    }
  }

  suspend fun saveUseDeviceWeatherLocation(enabled: Boolean) {
    context.dashboardDataStore.edit { prefs ->
      prefs[Keys.USE_DEVICE_WEATHER_LOCATION] = enabled
    }
  }

  suspend fun saveCustomLanSubnets(subnetsText: String) {
    context.dashboardDataStore.edit { prefs ->
      prefs[Keys.CUSTOM_LAN_SUBNETS] = subnetsText.trim()
    }
  }

  suspend fun saveDisplaySettings(settings: DisplaySettings) {
    context.dashboardDataStore.edit { prefs ->
      prefs[Keys.DISPLAY_KEEP_SCREEN_ON] = settings.keepScreenOn
      prefs[Keys.DISPLAY_AUTO_BRIGHTNESS] = settings.autoBrightnessEnabled
      prefs[Keys.DISPLAY_NIGHT_MODE_ENABLED] = settings.nightModeEnabled
      prefs[Keys.DISPLAY_NIGHT_START_HOUR] = settings.nightStartHour.coerceIn(0, 23)
      prefs[Keys.DISPLAY_NIGHT_START_MIN] = settings.nightStartMinute.coerceIn(0, 59)
      prefs[Keys.DISPLAY_NIGHT_END_HOUR] = settings.nightEndHour.coerceIn(0, 23)
      prefs[Keys.DISPLAY_NIGHT_END_MIN] = settings.nightEndMinute.coerceIn(0, 59)
      prefs[Keys.DISPLAY_NIGHT_BRIGHTNESS_PCT] = settings.nightBrightnessPercent.coerceIn(1, 50)
    }
  }

  suspend fun saveRecordingStorageSettings(settings: RecordingStorageSettings) {
    context.dashboardDataStore.edit { prefs ->
      prefs[Keys.RECORDING_STORAGE_LOCATION] = settings.locationType.id
      prefs[Keys.RECORDING_CUSTOM_TREE_URI] = settings.customTreeUri
      prefs[Keys.RECORDING_CUSTOM_FOLDER_LABEL] = settings.customFolderLabel
    }
  }

  suspend fun ensureIntercomDeviceIdentity(fallbackModelName: String): String {
    var resolvedId = ""
    context.dashboardDataStore.edit { prefs ->
      val currentId = prefs[Keys.INTERCOM_DEVICE_ID].orEmpty()
      resolvedId = currentId.ifBlank { UUID.randomUUID().toString().replace("-", "").take(16) }
      if (currentId.isBlank()) {
        prefs[Keys.INTERCOM_DEVICE_ID] = resolvedId
      }
      if (prefs[Keys.INTERCOM_DEVICE_NAME].isNullOrBlank()) {
        prefs[Keys.INTERCOM_DEVICE_NAME] =
          IntercomPairingCrypto.sanitizeDeviceName(fallbackModelName, "Panel")
      }
    }
    return resolvedId
  }

  suspend fun saveIntercomSettings(settings: IntercomSettings) {
    val cleanContacts =
      settings.contacts
        .filter { it.isPaired }
        .sortedBy { it.orderIndex }
        .take(MAX_INTERCOM_CONTACTS)
        .mapIndexed { i, c -> c.copy(orderIndex = i) }
    context.dashboardDataStore.edit { prefs ->
      if (settings.localDeviceId.isNotBlank()) {
        prefs[Keys.INTERCOM_DEVICE_ID] = settings.localDeviceId
      }
      prefs[Keys.INTERCOM_DEVICE_NAME] =
        IntercomPairingCrypto.sanitizeDeviceName(settings.deviceName, "Panel")
      prefs[Keys.INTERCOM_PAIRING_PASS_HASH] = settings.pairingPasswordHash
      prefs[Keys.INTERCOM_DND_DURATION_MIN] = settings.dndDurationMinutes
      prefs[Keys.INTERCOM_DND_UNTIL_MS] = settings.dndUntilEpochMs.toString()
      prefs[Keys.INTERCOM_SILENT_MODE] = settings.silentMode
      prefs[Keys.INTERCOM_RINGTONE_ID] = IntercomRingtonePreset.fromId(settings.ringtoneId).id
      prefs[Keys.INTERCOM_RINGTONE_VOL] = settings.ringtoneVolumePercent.coerceIn(0, 100)
      prefs[Keys.INTERCOM_AUTO_ANSWER] = settings.autoAnswerEnabled
      prefs[Keys.INTERCOM_CONTACTS_JSON] = intercomContactListAdapter.toJson(cleanContacts)
    }
  }

  private fun normalizeSlots(raw: List<CameraSlot>?): List<CameraSlot> {
    val byIdx = raw?.associateBy { it.slotIndex } ?: emptyMap()
    return (0..3).map { idx ->
      byIdx[idx]?.copy(slotIndex = idx) ?: CameraSlot(slotIndex = idx)
    }
  }
}
