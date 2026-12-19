package com.example

import com.example.model.CameraSlot
import com.example.model.WeatherLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun cameraSlot_injectsCredentialsIntoRtspUrl() {
    val slot =
      CameraSlot(
        slotIndex = 0,
        name = "Brána",
        streamUrl = "rtsp://192.168.1.50:554/stream1",
        username = "admin",
        password = "secret",
      )
    assertTrue(slot.isConfigured)
    assertEquals("rtsp://admin:secret@192.168.1.50:554/stream1", slot.effectivePlaybackUrl())
  }

  @Test
  fun cameraSlot_masksEmbeddedPasswordInDisplay() {
    val slot =
      CameraSlot(
        slotIndex = 1,
        streamUrl = "rtsp://user:mypassword@192.168.1.51:554/h264",
      )
    assertEquals("rtsp://user:***@192.168.1.51:554/h264", slot.maskedUrlDisplay())
  }

  @Test
  fun emptyCameraSlot_isNotConfigured() {
    val slot = CameraSlot(slotIndex = 2)
    assertFalse(slot.isConfigured)
    assertEquals("Nenastaveno", slot.maskedUrlDisplay())
  }

  @Test
  fun czechWeatherPresets_includePraha() {
    assertTrue(WeatherLocation.CzechPresets.any { it.name == "Praha" })
  }

  @Test
  fun radioStations_containAllFourRequestedStations() {
    val names = com.example.model.RadioStation.entries.map { it.displayName }
    assertEquals(listOf("Radio Kiss", "Evropa 2", "Blaník", "Frekvence 1"), names)
    assertEquals(com.example.model.RadioStation.BLANIK, com.example.model.RadioStation.fromId("blanik"))
    assertEquals(com.example.model.RadioStation.KISS, com.example.model.RadioStation.fromId(null))
  }

  @Test
  fun discoveredNetworkCamera_supportsNonOnvifProtocolsAndPresets() {
    val rtspCam =
      com.example.model.DiscoveredNetworkCamera(
        id = "rtsp_192.168.1.40_554",
        name = "RTSP Kamera (192.168.1.40)",
        ipAddress = "192.168.1.40",
        discoveryType = "RTSP",
        candidateStreamUrl = "rtsp://192.168.1.40:554/stream1",
      )
    assertEquals("RTSP", rtspCam.discoveryType)
    assertTrue(com.example.model.RtspPathPreset.CommonPresets.any { it.path == "/Streaming/Channels/101" })
    assertTrue(com.example.model.RtspPathPreset.CommonPresets.any { it.path.contains("channel=1&stream=0.sdp") })
    assertTrue(com.example.model.RtspPathPreset.CommonPresets.any { it.path.contains("/cam/realmonitor") })
    assertTrue(com.example.model.RtspPathPreset.CommonPresets.any { it.path == "/ch0_0.264" })
    assertTrue(com.example.model.RtspPathPreset.CommonPresets.any { it.path == "/live/ch00_0" })
    assertTrue(com.example.model.RtspPathPreset.IpCameraPresets.any { it.path.contains("/cgi-bin/snapshot.cgi?chn=0") && it.isHttp })
  }

  @Test
  fun cameraSlot_populatesHttpQueryCredentialsWithoutBreakingAuthority() {
    val slot =
      CameraSlot(
        slotIndex = 0,
        streamUrl = "http://192.168.1.50/cgi-bin/snapshot.cgi?chn=0&u=admin&p=",
        username = "jooan",
        password = "pass123",
      )
    assertEquals(
      "http://192.168.1.50/cgi-bin/snapshot.cgi?chn=0&u=jooan&p=pass123",
      slot.effectivePlaybackUrl(),
    )
    assertEquals(
      "http://192.168.1.50/cgi-bin/snapshot.cgi?chn=0&u=admin&p=",
      slot.maskedUrlDisplay(),
    )
  }

  @Test
  fun temperatureGrid_includesZeroAndThirtyDegreeLines() {
    val freezingGrid = com.example.ui.components.computeTemperatureGrid(-3.2, 8.4)
    assertTrue(0 in freezingGrid.ticksDeg)
    assertTrue(freezingGrid.axisMinC <= -3.2)
    assertTrue(freezingGrid.axisMaxC >= 8.4)

    val heatGrid = com.example.ui.components.computeTemperatureGrid(16.0, 31.5)
    assertTrue(30 in heatGrid.ticksDeg)
    assertTrue(heatGrid.axisMaxC >= 31.5)
  }

  @Test
  fun go2RtcClient_generatesJooanYamlAndTermuxCommand() {
    val yaml =
      com.example.data.Go2RtcClient.buildJooanGo2RtcYaml(
        nvrIp = "192.168.1.50",
        nvrPort = 80,
        username = "admin",
        password = "secret",
        startChannelZeroBased = 0,
        streamQualityIndex = 1,
      )
    assertTrue(yaml.contains("kam1: bubble://admin:secret@192.168.1.50:80/bubble/live?ch=0&stream=1"))
    assertTrue(yaml.contains("kam4: bubble://admin:secret@192.168.1.50:80/bubble/live?ch=3&stream=1"))

    val cmd = com.example.data.Go2RtcClient.buildTermuxInstallCommand(yaml)
    assertTrue(cmd.contains("go2rtc_linux_arm64"))
    assertTrue(cmd.contains("./go2rtc -c go2rtc.yaml"))
  }

  @Test
  fun dashboardTimeouts_useThirtySecondsForCameraSetupAndTenForWeather() {
    assertEquals(10, com.example.ui.DashboardViewModel.SETTINGS_INACTIVITY_TIMEOUT_SEC)
    assertEquals(30, com.example.ui.DashboardViewModel.CAMERA_SETTINGS_INACTIVITY_TIMEOUT_SEC)
    assertEquals(10, com.example.ui.DashboardViewModel.CAMERA_FULLSCREEN_DURATION_SEC)
  }

  @Test
  fun manualRtspBuilder_defaultsToPort80AdminAndNoPassword() {
    val defaultUrl = CameraSlot.buildManualStreamUrl(ipAddress = "192.168.1.77")
    assertEquals("rtsp://192.168.1.77:80/stream1", defaultUrl)

    val customPortUrl =
      CameraSlot.buildManualStreamUrl(
        ipAddress = "192.168.1.77",
        portText = "554",
        path = "/ch1_0.264",
      )
    assertEquals("rtsp://192.168.1.77:554/ch1_0.264", customPortUrl)
    assertEquals("192.168.1.77", CameraSlot.extractHost(customPortUrl))
    assertEquals("554", CameraSlot.extractPort(customPortUrl))
    assertEquals("/ch1_0.264", CameraSlot.extractPath(customPortUrl))

    val slot =
      CameraSlot(
        slotIndex = 0,
        streamUrl = defaultUrl,
        username = CameraSlot.DEFAULT_MANUAL_USERNAME,
        password = "",
      )
    assertEquals("rtsp://admin:@192.168.1.77:80/stream1", slot.effectivePlaybackUrl())
  }

  @Test
  fun channelAndQuality_switchesChannelsOneToEightAndMainSub() {
    val ch0 =
      CameraSlot.applyChannelAndQuality(
        streamUrl = "",
        fallbackIp = "192.168.1.60",
        fallbackPort = "80",
        channelZeroBased = 0,
        qualityIndex = 0,
      )
    assertEquals("rtsp://192.168.1.60:80/ch0_0.264", ch0)

    val ch6Sub =
      CameraSlot.applyChannelAndQuality(
        streamUrl = ch0,
        fallbackIp = "192.168.1.60",
        fallbackPort = "80",
        channelZeroBased = 5,
        qualityIndex = 1,
      )
    assertEquals("rtsp://192.168.1.60:80/ch5_1.264", ch6Sub)
    assertEquals(5, CameraSlot.extractChannelZeroBased(ch6Sub))
    assertEquals(1, CameraSlot.extractStreamQualityIndex(ch6Sub))
  }

  @Test
  fun temperatureCurveColorMode_switchesToBlueBelowZero() {
    assertEquals(
      com.example.ui.components.TemperatureCurveColorMode.WARM_ONLY,
      com.example.ui.components.resolveTemperatureCurveColorMode(0.0, 14.5),
    )
    assertEquals(
      com.example.ui.components.TemperatureCurveColorMode.COLD_ONLY,
      com.example.ui.components.resolveTemperatureCurveColorMode(-12.0, -0.5),
    )
    assertEquals(
      com.example.ui.components.TemperatureCurveColorMode.SPLIT_AT_ZERO,
      com.example.ui.components.resolveTemperatureCurveColorMode(-4.0, 6.0),
    )
    assertEquals(
      0.5f,
      com.example.ui.components.temperatureZeroFraction(yZero = 110f, chartTop = 10f, chartBottom = 210f),
      0.001f,
    )
  }

  @Test
  fun dayTempRange_formatsCompactlyAndDoublesMaxFont() {
    assertEquals("15°/12°", com.example.ui.components.formatDayTempRange(14.8, 12.1))
    assertEquals("-11°/-3°", com.example.ui.components.formatDayTempRange(-10.6, -3.4))
    assertTrue(com.example.ui.components.DAY_TEMP_MAX_FONT_SP >= 24f)
    assertTrue(com.example.ui.components.DAY_TEMP_MIN_FONT_SP <= 13f)
    assertTrue(com.example.ui.components.DAY_DATE_MAX_FONT_SP >= 19f)
    assertTrue(com.example.ui.components.DAY_DATE_MIN_FONT_SP <= 13f)
  }

  @Test
  fun nightWindow_andAutoBrightness_resolveCorrectly() {
    val math = com.example.model.DisplayBrightnessMath
    // Overnight schedule 22:00 -> 06:00
    assertTrue(math.isInNightWindow(22, 0, 22, 0, 6, 0))
    assertTrue(math.isInNightWindow(2, 30, 22, 0, 6, 0))
    assertTrue(math.isInNightWindow(5, 59, 22, 0, 6, 0))
    assertFalse(math.isInNightWindow(6, 0, 22, 0, 6, 0))
    assertFalse(math.isInNightWindow(14, 0, 22, 0, 6, 0))

    val darkBrightness = math.luxToScreenBrightness(1f)
    val indoorBrightness = math.luxToScreenBrightness(150f)
    val brightBrightness = math.luxToScreenBrightness(3000f)
    assertTrue(darkBrightness in 0.05f..0.1f)
    assertTrue(indoorBrightness > darkBrightness && indoorBrightness < brightBrightness)
    assertEquals(1.0f, brightBrightness, 0.001f)

    val settings =
      com.example.model.DisplaySettings(
        keepScreenOn = true,
        autoBrightnessEnabled = true,
        nightModeEnabled = true,
        nightStartHour = 22,
        nightStartMinute = 0,
        nightEndHour = 6,
        nightEndMinute = 0,
        nightBrightnessPercent = 3,
      )
    val (nightLevel, nightActive) =
      math.resolveEffectiveScreenBrightness(settings, currentHour = 23, currentMinute = 15, ambientLux = 400f)
    assertTrue(nightActive)
    assertEquals(0.03f, nightLevel, 0.001f)

    val (dayLevel, dayNightActive) =
      math.resolveEffectiveScreenBrightness(settings, currentHour = 12, currentMinute = 0, ambientLux = 150f)
    assertFalse(dayNightActive)
    assertEquals(indoorBrightness, dayLevel, 0.001f)

    val (previewLevel, previewScheduleActive) =
      math.resolveEffectiveScreenBrightness(
        settings,
        currentHour = 12,
        currentMinute = 0,
        ambientLux = 150f,
        previewNightBrightness = true,
      )
    assertFalse(previewScheduleActive)
    assertEquals(0.03f, previewLevel, 0.001f)
  }

  @Test
  fun shiftHourMinute_wrapsAroundMidnightCleanly() {
    assertEquals(0 to 0, com.example.ui.components.shiftHourMinute(23, 45, 15))
    assertEquals(23 to 0, com.example.ui.components.shiftHourMinute(0, 0, -60))
    assertEquals(23 to 45, com.example.ui.components.shiftHourMinute(0, 0, -15))
  }

  @Test
  fun appearancePresets_andActiveFavoriteRadio_resolveCorrectly() {
    assertEquals(
      com.example.model.AppColorSchemePreset.EMERALD_DARK,
      com.example.model.AppColorSchemePreset.fromId("emerald"),
    )
    assertEquals(
      com.example.model.AppColorSchemePreset.COBALT_DARK,
      com.example.model.AppColorSchemePreset.fromId("unknown"),
    )
    assertEquals(
      com.example.model.WeatherColorThemePreset.NEON_CONTRAST,
      com.example.model.WeatherColorThemePreset.fromId("neon"),
    )
    assertEquals(
      com.example.model.ClockStylePreset.PILL_FRAMED,
      com.example.model.ClockStylePreset.fromId("pill_framed"),
    )

    val dirStation =
      com.example.model.RadioDirectoryStation(
        uuid = "abc-123",
        name = "Radio Beat",
        streamUrl = "https://icecast.play.cz/radiobeat128.mp3",
        countryCode = "cz",
        codec = "mp3",
        bitrateKbps = 128,
      )
    val fav = dirStation.toFavorite()
    assertEquals("fav_abc-123", fav.id)
    assertEquals("RABE", fav.shortTag)
    assertEquals("CZ", fav.countryCode)
    assertEquals("MP3", fav.codec)

    val active = com.example.model.ActiveRadioStation.fromFavorite(fav)
    assertTrue(active.isFavorite)
    assertEquals("Radio Beat", active.displayName)
    assertEquals("https://icecast.play.cz/radiobeat128.mp3", active.primaryStreamUrl)
    assertTrue(active.subtitle.contains("CZ"))
    assertTrue(active.subtitle.contains("128 kbps"))
  }

  @Test
  fun languageAndGlobalWeatherProviders_resolveAndParseCorrectly() {
    assertEquals(com.example.model.AppLanguage.EN, com.example.model.AppLanguage.fromId("en"))
    assertEquals(com.example.model.AppLanguage.CS, com.example.model.AppLanguage.fromId("unknown"))

    assertEquals(com.example.model.WeatherProvider.OPEN_METEO_GLOBAL, com.example.model.WeatherProvider.fromId("open_meteo"))
    assertEquals(com.example.model.WeatherProvider.MET_NORWAY, com.example.model.WeatherProvider.fromId("yr_no"))
    assertEquals(com.example.model.WeatherProvider.ALADIN, com.example.model.WeatherProvider.fromId(null))

    assertTrue(WeatherLocation.GlobalPresets.any { it.name == "London" })
    assertTrue(WeatherLocation.GlobalPresets.any { it.name == "Tokyo" })
    assertEquals("EseeCloud", com.example.model.NvrProtocolPreset.ESEECLOUD_JOOAN.label)
    assertFalse(com.example.model.NvrProtocolPreset.ESEECLOUD_JOOAN.label.contains("Jooan", ignoreCase = true))

    val yamlCustom =
      com.example.data.Go2RtcClient.buildEseeCloudGo2RtcYaml(
        nvrIp = "192.168.1.50",
        nvrPort = 80,
        username = "admin",
        password = "pw",
        channelsZeroBased = listOf(1, 4, 7),
        streamQualityIndex = 1,
      )
    assertTrue(yamlCustom.contains("kam2: bubble://admin:pw@192.168.1.50:80/bubble/live?ch=1&stream=1"))
    assertTrue(yamlCustom.contains("kam5: bubble://admin:pw@192.168.1.50:80/bubble/live?ch=4&stream=1"))
    assertTrue(yamlCustom.contains("kam8: bubble://admin:pw@192.168.1.50:80/bubble/live?ch=7&stream=1"))
    assertFalse(yamlCustom.contains("kam1:"))

    assertEquals(95, com.example.data.WeatherRepository.mapMetSymbolToWmoCode("rainandthunder"))
    assertEquals(71, com.example.data.WeatherRepository.mapMetSymbolToWmoCode("heavysnow"))
    assertEquals(61, com.example.data.WeatherRepository.mapMetSymbolToWmoCode("lightrain"))
    assertEquals(0, com.example.data.WeatherRepository.mapMetSymbolToWmoCode("clearsky_day"))

    val sampleMetJson =
      """
      {
        "properties": {
          "timeseries": [
            {
              "time": "2026-11-23T12:00:00Z",
              "data": {
                "instant": {
                  "details": {
                    "air_temperature": 7.5,
                    "air_pressure_at_sea_level": 1015.2
                  }
                },
                "next_1_hours": {
                  "summary": { "symbol_code": "lightrain" },
                  "details": { "precipitation_amount": 1.4 }
                }
              }
            },
            {
              "time": "2026-11-24T12:00:00Z",
              "data": {
                "instant": {
                  "details": {
                    "air_temperature": 11.0,
                    "air_pressure_at_sea_level": 1020.0
                  }
                },
                "next_1_hours": {
                  "summary": { "symbol_code": "clearsky_day" },
                  "details": { "precipitation_amount": 0.0 }
                }
              }
            }
          ]
        }
      }
      """.trimIndent()
    val parsedMet =
      com.example.data.WeatherRepository.parseMetNorwayResponse(
        jsonText = sampleMetJson,
        location = WeatherLocation("London", "England, GB", 51.5074, -0.1278),
        language = com.example.model.AppLanguage.EN,
        today = java.time.LocalDate.of(2026, 11, 23),
        zoneId = java.time.ZoneOffset.UTC,
      )
    assertEquals(com.example.model.WeatherProvider.MET_NORWAY, parsedMet.provider)
    assertEquals("London", parsedMet.locationName)
    assertEquals(2, parsedMet.hourlyPoints.size)
    assertEquals("Today", parsedMet.daySummaries[0].title)
    assertEquals("Tomorrow", parsedMet.daySummaries[1].title)
    assertEquals(1.4, parsedMet.hourlyPoints[0].rainMm, 0.01)
    assertEquals(61, parsedMet.hourlyPoints[0].weatherCode)
  }

  @Test
  fun classicIpCamera_buildsHttpHttpsUrlsDetectsMjpegAndNormalizesBareIp() {
    val mjpegUrl =
      CameraSlot.buildManualStreamUrl(
        ipAddress = "192.168.1.44",
        portText = "8080",
        path = "/video",
        isHttp = true,
      )
    assertEquals("http://192.168.1.44:8080/video", mjpegUrl)
    assertTrue(CameraSlot.isHttpVideoOrMjpegUrl(mjpegUrl))

    val httpsUrl =
      CameraSlot.buildManualStreamUrl(
        ipAddress = "cam.example.com",
        portText = "443",
        path = "mjpeg",
        isHttp = true,
        useHttps = true,
      )
    assertEquals("https://cam.example.com:443/mjpeg", httpsUrl)
    assertTrue(CameraSlot.isHttpVideoOrMjpegUrl(httpsUrl))

    val snapshotUrl = "http://192.168.1.44:8080/shot.jpg"
    assertFalse(CameraSlot.isHttpVideoOrMjpegUrl(snapshotUrl))

    assertEquals(
      "http://192.168.1.99:8080/video",
      CameraSlot.normalizeManualUrl("192.168.1.99:8080/video", defaultIsHttp = true),
    )
    assertEquals(
      "https://192.168.1.99/snapshot.jpg",
      CameraSlot.normalizeManualUrl("https://192.168.1.99/snapshot.jpg", defaultIsHttp = true),
    )
    assertTrue(com.example.model.RtspPathPreset.IpCameraPresets.any { it.path == "/video" && it.isHttp })
    assertTrue(com.example.model.RtspPathPreset.IpCameraPresets.any { it.path == "/snapshot.jpg" && it.isHttp })
  }

  @Test
  fun cameraDisplayCount_andPrecipGrid_resolveCorrectly() {
    assertEquals(0, com.example.data.SettingsRepository.normalizeCameraDisplayCount(0))
    assertEquals(1, com.example.data.SettingsRepository.normalizeCameraDisplayCount(1))
    assertEquals(2, com.example.data.SettingsRepository.normalizeCameraDisplayCount(2))
    assertEquals(4, com.example.data.SettingsRepository.normalizeCameraDisplayCount(4))
    assertEquals(4, com.example.data.SettingsRepository.normalizeCameraDisplayCount(null))
    assertEquals(4, com.example.data.SettingsRepository.normalizeCameraDisplayCount(3))

    val lightRainPoints =
      listOf(
        com.example.model.AladinHourPoint("2026-11-25T10:00", 10, "10:00", 0, 12.0, 0.4, 0.0, 1015.0, 61),
        com.example.model.AladinHourPoint("2026-11-25T11:00", 11, "11:00", 0, 11.5, 1.8, 0.0, 1014.0, 63),
      )
    val lightRainGrid = com.example.ui.components.computePrecipGrid(lightRainPoints, showRain = true, showSnow = false)
    assertEquals(2.0, lightRainGrid.maxValue, 0.01)
    assertEquals(1.0, lightRainGrid.midValue, 0.01)
    assertEquals("mm", lightRainGrid.unitLabel)

    val heavySnowPoints =
      listOf(
        com.example.model.AladinHourPoint("2026-11-25T10:00", 10, "10:00", 0, -3.0, 0.0, 3.2, 1008.0, 73),
        com.example.model.AladinHourPoint("2026-11-25T11:00", 11, "11:00", 0, -4.0, 0.0, 7.5, 1006.0, 75),
      )
    val snowOnlyGrid = com.example.ui.components.computePrecipGrid(heavySnowPoints, showRain = false, showSnow = true)
    assertEquals(10.0, snowOnlyGrid.maxValue, 0.01)
    assertEquals("cm", snowOnlyGrid.unitLabel)
  }

  @Test
  fun currentTimeSample_andShowersAggregation_andHomeFeatureDefaults_workProperly() {
    val defaults = com.example.model.AppearanceSettings()
    assertTrue(defaults.showWeatherForecast)
    assertTrue(defaults.showOnlineRadio)
    assertFalse(defaults.showWeatherRadar)
    assertTrue(defaults.showBatteryStatus)
    assertTrue(defaults.showClockSeconds)

    val points =
      listOf(
        com.example.model.AladinHourPoint("2026-11-27T09:00", 9, "09:00", 0, 10.0, 0.0, 0.0, 1015.0, 2),
        com.example.model.AladinHourPoint("2026-11-27T10:00", 10, "10:00", 0, 14.0, 2.5, 0.0, 1014.0, 61),
        com.example.model.AladinHourPoint("2026-11-27T11:00", 11, "11:00", 0, 16.0, 5.2, 0.0, 1013.0, 80),
      )
    val sample =
      com.example.ui.components.computeCurrentTimeSample(
        points = points,
        now = java.time.LocalDateTime.of(2026, 11, 27, 9, 45),
      )
    assertTrue(sample != null)
    assertEquals(0.75f, sample!!.exactIndex, 0.001f)
    assertEquals(13.0, sample.temperatureC, 0.01)
    assertEquals("09:45", sample.timeLabel)

    val openMeteoWithShowers =
      com.example.data.OpenMeteoForecastResponse(
        hourly =
          com.example.data.OpenMeteoHourly(
            time = listOf("2026-11-27T12:00"),
            temperature2m = listOf(18.0),
            precipitation = listOf(6.8),
            rain = listOf(1.2),
            showers = listOf(5.6),
            snowfall = listOf(0.0),
            surfacePressure = listOf(1010.0),
            weatherCode = listOf(81),
          )
      )
    val parsedForecast =
      com.example.data.WeatherRepository.buildOpenMeteoForecast(
        response = openMeteoWithShowers,
        location = WeatherLocation("Praha", "CZ", 50.0755, 14.4378),
        provider = com.example.model.WeatherProvider.ALADIN,
        language = com.example.model.AppLanguage.CS,
        today = java.time.LocalDate.of(2026, 11, 27),
      )
    assertEquals(6.8, parsedForecast.hourlyPoints.first().rainMm, 0.01)
  }

  @Test
  fun recordingRetentionPolicy_enforcesQuotaDaysAndStreamQuality() {
    val slotHd =
      CameraSlot(
        slotIndex = 0,
        streamUrl = "rtsp://192.168.1.50:80/ch0_0.264",
        username = "admin",
        password = "",
      )
    assertEquals(
      "rtsp://admin:@192.168.1.50:80/ch0_1.264",
      com.example.model.RecordingRetentionPolicy.resolveStreamUrlForQuality(
        slotHd,
        com.example.model.RecordingQuality.SD,
      ),
    )
    assertEquals(
      "rtsp://admin:@192.168.1.50:80/ch0_0.264",
      com.example.model.RecordingRetentionPolicy.resolveStreamUrlForQuality(
        slotHd,
        com.example.model.RecordingQuality.HD,
      ),
    )

    val continuousName =
      com.example.model.RecordingRetentionPolicy.buildSegmentFileName(
        slotIndex = 1,
        timestampMs = 1_700_000_000_000L,
        quality = com.example.model.RecordingQuality.SD,
        isMotionEvent = false,
      )
    val motionName =
      com.example.model.RecordingRetentionPolicy.buildSegmentFileName(
        slotIndex = 1,
        timestampMs = 1_700_000_000_000L,
        quality = com.example.model.RecordingQuality.HD,
        isMotionEvent = true,
      )
    assertTrue(continuousName.startsWith("cam2_") && continuousName.endsWith("_sd.mp4"))
    assertFalse(com.example.model.RecordingRetentionPolicy.isMotionEventFileName(continuousName))
    assertTrue(motionName.endsWith("_evt_hd.mp4"))
    assertTrue(com.example.model.RecordingRetentionPolicy.isMotionEventFileName(motionName))
    assertEquals(1, com.example.model.RecordingRetentionPolicy.parseSlotIndexFromFileName(motionName))
    assertEquals(
      com.example.model.RecordingQuality.HD,
      com.example.model.RecordingRetentionPolicy.parseQualityFromFileName(motionName),
    )

    val now = 2_000_000_000_000L
    val dayMs = 86_400_000L
    val segExpired =
      com.example.model.RecordedSegmentInfo(
        id = "1",
        slotIndex = 0,
        fileName = "cam1_old_sd.mp4",
        uriString = "file:///cam1_old_sd.mp4",
        sizeBytes = 50L * 1024L * 1024L,
        createdAtMs = now - 3 * dayMs,
      )
    val segOldValid =
      com.example.model.RecordedSegmentInfo(
        id = "2",
        slotIndex = 0,
        fileName = "cam1_mid_sd.mp4",
        uriString = "file:///cam1_mid_sd.mp4",
        sizeBytes = 60L * 1024L * 1024L,
        createdAtMs = now - 10_000L,
      )
    val segNewest =
      com.example.model.RecordedSegmentInfo(
        id = "3",
        slotIndex = 0,
        fileName = "cam1_new_sd.mp4",
        uriString = "file:///cam1_new_sd.mp4",
        sizeBytes = 60L * 1024L * 1024L,
        createdAtMs = now - 5_000L,
      )
    val segActive =
      com.example.model.RecordedSegmentInfo(
        id = "4",
        slotIndex = 0,
        fileName = "cam1_active_sd.mp4",
        uriString = "file:///cam1_active_sd.mp4",
        sizeBytes = 50L * 1024L * 1024L,
        createdAtMs = now - 1_000L,
        isCurrentlyRecording = true,
      )

    val deleted =
      com.example.model.RecordingRetentionPolicy.planFilesToDeleteForRingBuffer(
        segments = listOf(segExpired, segOldValid, segNewest, segActive),
        maxStorageBytes = 100L * 1024L * 1024L,
        retentionDays = 2,
        nowMs = now,
      )
    // segExpired removed by 2-day retention; segOldValid removed so remaining (60MB) <= 100MB; segActive never touched
    assertEquals(listOf("1", "2"), deleted.map { it.id })
  }

  @Test
  fun motionDetectionMath_triggersAboveThresholdAccordingToSensitivity() {
    val staticFrameA = ByteArray(64 * 36) { 100.toByte() }
    val staticFrameB = ByteArray(64 * 36) { 105.toByte() }
    assertFalse(com.example.model.MotionDetectionMath.isMotionDetected(staticFrameA, staticFrameB, 90))

    val smallMotionFrame =
      ByteArray(64 * 36) { idx -> if (idx < 70) 200.toByte() else 100.toByte() } // ~3.0% changed
    assertFalse(com.example.model.MotionDetectionMath.isMotionDetected(staticFrameA, smallMotionFrame, 25))
    assertTrue(com.example.model.MotionDetectionMath.isMotionDetected(staticFrameA, smallMotionFrame, 85))
    assertEquals(
      1,
      com.example.model.RecordingRetentionPolicy.normalizeMotionDurationMinutes(1),
    )
    assertEquals(
      5,
      com.example.model.RecordingRetentionPolicy.normalizeMotionDurationMinutes(5),
    )
  }

  @Test
  fun recordingStorageLocation_normalizesToUnsetOrLocalOrExternalSd() {
    assertEquals(
      "Místní úložiště",
      com.example.model.RecordingStorageLocation.APP_EXTERNAL_PRIMARY.labelFor(com.example.model.AppLanguage.CS),
    )
    assertEquals(
      "Externí úložiště (karta SD)",
      com.example.model.RecordingStorageLocation.SD_CARD_APP.labelFor(com.example.model.AppLanguage.CS),
    )
    assertEquals(
      com.example.model.RecordingStorageLocation.UNSET,
      com.example.model.RecordingStorageLocation.fromId(null),
    )
    assertEquals(
      com.example.model.RecordingStorageLocation.APP_EXTERNAL_PRIMARY,
      com.example.model.RecordingStorageLocation.fromId("app_external"),
    )
    assertEquals(
      com.example.model.RecordingStorageLocation.SD_CARD_APP,
      com.example.model.RecordingStorageLocation.fromId("sd_card"),
    )

    val defaultStorage = com.example.model.RecordingStorageSettings()
    assertEquals(com.example.model.RecordingStorageLocation.UNSET, defaultStorage.locationType)
    assertFalse(defaultStorage.isFolderConfigured)

    val configuredLocal =
      com.example.model.RecordingStorageSettings(
        locationTypeId = com.example.model.RecordingStorageLocation.APP_EXTERNAL_PRIMARY.id,
        customTreeUri = "content://com.android.externalstorage.documents/tree/primary%3AMovies",
        customFolderLabel = "Movies",
      )
    assertTrue(configuredLocal.isFolderConfigured)
  }

  @Test
  fun tuyaSmartLifeBridge_buildsOpenApiAndAppAccountUrlsAndYaml() {
    val openApiUrl =
      com.example.data.Go2RtcClient.buildTuyaSourceUrl(
        region = com.example.data.TuyaRegion.EU,
        authMode = com.example.data.TuyaAuthMode.CLOUD_OPENAPI,
        deviceId = "bf123456",
        uid = "eu16900",
        clientId = "cid_abc",
        clientSecret = "sec_xyz",
        useSubStream = true,
      )
    assertEquals(
      "tuya://openapi.tuyaeu.com?device_id=bf123456&uid=eu16900&client_id=cid_abc&client_secret=sec_xyz&resolution=sd",
      openApiUrl,
    )

    val appUrl =
      com.example.data.Go2RtcClient.buildTuyaSourceUrl(
        region = com.example.data.TuyaRegion.US,
        authMode = com.example.data.TuyaAuthMode.APP_ACCOUNT,
        deviceId = "dev99",
        email = "user@example.com",
        password = "p@ss",
        useSubStream = false,
      )
    assertEquals(
      "tuya://protect-us.ismartlife.me?device_id=dev99&email=user%40example.com&password=p%40ss",
      appUrl,
    )

    val yaml =
      com.example.data.Go2RtcClient.buildTuyaGo2RtcYaml(
        streamName = "Vchod SmartLife!",
        region = com.example.data.TuyaRegion.EU,
        authMode = com.example.data.TuyaAuthMode.CLOUD_OPENAPI,
        deviceId = "bf123",
        uid = "u1",
        clientId = "c1",
        clientSecret = "s1",
      )
    assertTrue(yaml.contains("vchod_smartlife: tuya://openapi.tuyaeu.com?device_id=bf123"))
  }

  @Test
  fun extendedProtocols_tapoHikvisionUniviewLsc_andAllNvrsResolveCorrectly() {
    // 1. All 14 NVR protocol presets present (Hikvision, Dahua, Uniview, VIGI, LSC, etc.)
    val ids = com.example.model.NvrProtocolPreset.entries.map { it.id }.toSet()
    assertTrue("Hikvision" in ids)
    assertTrue("Tapo" in ids)
    assertTrue("VIGI" in ids)
    assertTrue("Uniview" in ids)
    assertTrue("Swann" in ids)
    assertTrue("Foscam" in ids)
    assertTrue("Synology" in ids)
    assertTrue("UniFi" in ids)
    assertTrue("LSC" in ids)
    assertEquals(7441, com.example.model.NvrProtocolPreset.UNIFI_PROTECT.defaultRtspPort)
    assertEquals(8554, com.example.model.NvrProtocolPreset.LSC_TUYA.defaultRtspPort)

    // 2. TP-Link Tapo stream presets & SD/HD quality resolution
    assertTrue(com.example.model.RtspPathPreset.TapoPresets.any { it.path == "/stream1" })
    assertTrue(com.example.model.RtspPathPreset.TapoPresets.any { it.path == "/stream2" })
    val tapoSlot =
      CameraSlot(
        slotIndex = 0,
        streamUrl = "rtsp://192.168.1.61:554/stream1",
        username = "tapouser",
        password = "tapopass",
      )
    assertEquals(
      "rtsp://tapouser:tapopass@192.168.1.61:554/stream2",
      com.example.model.RecordingRetentionPolicy.resolveStreamUrlForQuality(
        tapoSlot,
        com.example.model.RecordingQuality.SD,
      ),
    )

    // 3. Hikvision channel & sub-stream switching
    val hikMain = "rtsp://192.168.1.70:554/Streaming/Channels/101"
    val hikCh3Sub =
      CameraSlot.applyChannelAndQuality(
        streamUrl = hikMain,
        fallbackIp = "192.168.1.70",
        fallbackPort = "554",
        channelZeroBased = 2,
        qualityIndex = 1,
      )
    assertEquals("rtsp://192.168.1.70:554/Streaming/Channels/302", hikCh3Sub)
    assertEquals(2, CameraSlot.extractChannelZeroBased(hikCh3Sub))
    assertEquals(1, CameraSlot.extractStreamQualityIndex(hikCh3Sub))

    // 4. Extended schemes (rtsps, rtmp, rtmps, udp, rtp, mms)
    val rtmpUrl =
      CameraSlot.buildManualStreamUrl(
        ipAddress = "192.168.1.88",
        portText = "1935",
        path = "/bcs/channel0_main.bcs",
        explicitScheme = "rtmp",
      )
    assertEquals("rtmp://192.168.1.88:1935/bcs/channel0_main.bcs", rtmpUrl)
    assertEquals("rtmp", CameraSlot.extractScheme(rtmpUrl))
    assertEquals("192.168.1.88", CameraSlot.extractHost(rtmpUrl))
    assertEquals("1935", CameraSlot.extractPort(rtmpUrl))

    val udpUrl =
      CameraSlot.buildManualStreamUrl(
        ipAddress = "239.0.0.1",
        portText = "5004",
        path = "",
        explicitScheme = "udp",
      )
    assertEquals("udp://239.0.0.1:5004", udpUrl)
    assertEquals("udp", CameraSlot.extractScheme(udpUrl))
  }

  @Test
  fun orientationAndMediaSlot_andWeatherRadarMath_workProperly() {
    assertEquals(
      com.example.model.AppOrientationMode.PORTRAIT,
      com.example.model.AppOrientationMode.fromId("portrait"),
    )
    assertEquals(
      com.example.model.AppOrientationMode.LANDSCAPE,
      com.example.model.AppOrientationMode.fromId("unknown"),
    )
    assertEquals(
      com.example.model.DashboardMediaSlotMode.WEATHER_RADAR,
      com.example.model.DashboardMediaSlotMode.fromId("radar"),
    )
    assertEquals(
      com.example.model.DashboardMediaSlotMode.RADIO,
      com.example.model.DashboardMediaSlotMode.fromId(null),
    )

    val grid = com.example.data.WebMercatorTileMath.computeGridSpec(50.0755, 14.4378, zoom = 6)
    assertEquals(6, grid.zoom)
    assertEquals(34, grid.centerTileX)
    assertEquals(21, grid.centerTileY)
    assertTrue(grid.fracXInCenterTile in 0f..1f)
    assertTrue(grid.fracYInCenterTile in 0f..1f)

    val sampleRadarJson =
      """
      {
        "host": "https://tilecache.rainviewer.com",
        "radar": {
          "past": [
            { "time": 1700000000, "path": "/v2/radar/1700000000" },
            { "time": 1700000600, "path": "/v2/radar/1700000600" }
          ]
        }
      }
      """.trimIndent()
    val radar = com.example.data.WeatherRadarClient.parseRainViewerResponse(sampleRadarJson)
    assertEquals(1700000600L, radar.frameTimestampSec)
    assertEquals(
      "https://tilecache.rainviewer.com/v2/radar/1700000600/256/6/34/21/2/1_1.png",
      com.example.data.WeatherRadarClient.buildRadarOverlayTileUrl(radar, 6, 34, 21),
    )
    assertEquals(
      "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/6/21/34",
      com.example.data.WeatherRadarClient.buildBaseMapTileUrl(6, 34, 21),
    )
    assertEquals(
      "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Reference/MapServer/tile/6/21/34",
      com.example.data.WeatherRadarClient.buildBaseReferenceTileUrl(6, 34, 21),
    )
    assertEquals(
      "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Light_Gray_Base/MapServer/tile/6/21/34",
      com.example.data.WeatherRadarClient.buildBaseMapTileUrl(
        6,
        34,
        21,
        com.example.model.RadarMapThemeMode.LIGHT,
      ),
    )
    assertEquals(
      "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Light_Gray_Reference/MapServer/tile/6/21/34",
      com.example.data.WeatherRadarClient.buildBaseReferenceTileUrl(
        6,
        34,
        21,
        com.example.model.RadarMapThemeMode.LIGHT,
      ),
    )
    assertEquals(
      com.example.model.RadarMapThemeMode.LIGHT,
      com.example.model.RadarMapThemeMode.fromId("light"),
    )
    assertEquals(
      com.example.model.RadarMapThemeMode.DARK,
      com.example.model.AppearanceSettings().radarMapThemeMode,
    )
    assertFalse(com.example.model.AppearanceSettings().showIntercom)
  }

  @Test
  fun intercomDndMath_supports10MinTo12HoursAndInfinity() {
    val dnd = com.example.model.IntercomDndMath
    assertEquals(10, dnd.durationForSliderIndex(0))
    assertEquals(720, dnd.durationForSliderIndex(dnd.LAST_SLIDER_INDEX - 1))
    assertEquals(com.example.model.DND_INFINITE_MINUTES, dnd.durationForSliderIndex(dnd.LAST_SLIDER_INDEX))
    assertEquals("∞", dnd.formatDurationLabel(com.example.model.DND_INFINITE_MINUTES, com.example.model.AppLanguage.CS))
    assertEquals("12 hod", dnd.formatDurationLabel(720, com.example.model.AppLanguage.CS))
    assertEquals("10 min", dnd.formatDurationLabel(10, com.example.model.AppLanguage.CS))

    val now = 1_000_000L
    val infUntil = dnd.computeDndUntilMs(com.example.model.DND_INFINITE_MINUTES, now)
    assertEquals(com.example.model.DND_INFINITE_UNTIL_MS, infUntil)
    assertTrue(dnd.isDndActive(infUntil, now + 999_999_999L))
    assertEquals("∞", dnd.formatRemainingCountdown(infUntil, now))

    val tenMinUntil = dnd.computeDndUntilMs(10, now)
    assertTrue(dnd.isDndActive(tenMinUntil, now + 5_000L))
    assertFalse(dnd.isDndActive(tenMinUntil, tenMinUntil + 1L))
    assertEquals("09:55", dnd.formatRemainingCountdown(tenMinUntil, now + 5_000L))
  }

  @Test
  fun intercomPairingCrypto_andContactListMath_enforcePasswordAuthAndFourDevices() {
    val crypto = com.example.model.IntercomPairingCrypto
    assertEquals("", crypto.hashPassword("   "))
    val hashA = crypto.hashPassword("tajneHeslo42")
    val hashB = crypto.hashPassword("tajneHeslo42")
    val wrongHash = crypto.hashPassword("spatneHeslo")
    assertTrue(hashA.length >= 32)
    assertEquals(hashA, hashB)

    val nonce1 = "1122334455667788"
    val nonce2 = "8877665544332211"
    val proof = crypto.computeHmacHex(hashA, "PAIR:dev1:dev2:$nonce1:$nonce2")
    assertTrue(crypto.verifyHmacHex(hashB, "PAIR:dev1:dev2:$nonce1:$nonce2", proof))
    assertFalse(crypto.verifyHmacHex(wrongHash, "PAIR:dev1:dev2:$nonce1:$nonce2", proof))

    val keyFromA = crypto.derivePairKeyHex(hashA, "dev1", "dev2")
    val keyFromB = crypto.derivePairKeyHex(hashB, "dev2", "dev1")
    assertEquals(keyFromA, keyFromB)

    var contacts = emptyList<com.example.model.IntercomContact>()
    for (i in 1..5) {
      contacts =
        com.example.model.IntercomContactListMath.upsertPairedContact(
          contacts,
          com.example.model.IntercomContact(
            deviceId = "d$i",
            name = "Panel $i",
            ipAddress = "192.168.1.${10 + i}",
            port = 45820,
            pairKeyHex = keyFromA,
          ),
        )
    }
    assertEquals(4, contacts.size)
    assertEquals(listOf("d1", "d2", "d3", "d4"), contacts.map { it.deviceId })

    val reordered = com.example.model.IntercomContactListMath.reorderContact(contacts, "d3", -1)
    assertEquals(listOf("d1", "d3", "d2", "d4"), reordered.map { it.deviceId })

    val afterDelete = com.example.model.IntercomContactListMath.removeContact(reordered, "d3")
    assertEquals(listOf("d1", "d2", "d4"), afterDelete.map { it.deviceId })
    assertEquals(listOf(0, 1, 2), afterDelete.map { it.orderIndex })
  }

  @Test
  fun radioStationRestore_andAutoPlayOnLaunch_workCorrectly() {
    val fav =
      com.example.model.FavoriteRadioStation(
        id = "fav_beat_1",
        name = "Radio Beat",
        shortTag = "BEAT",
        streamUrl = "https://icecast.play.cz/radiobeat128.mp3",
      )
    val resolvedFav = com.example.model.ActiveRadioStation.resolveSavedStation("fav_beat_1", listOf(fav))
    assertTrue(resolvedFav.isFavorite)
    assertEquals("Radio Beat", resolvedFav.displayName)
    assertEquals("https://icecast.play.cz/radiobeat128.mp3", resolvedFav.primaryStreamUrl)

    val resolvedPreset = com.example.model.ActiveRadioStation.resolveSavedStation("evropa2", listOf(fav))
    assertFalse(resolvedPreset.isFavorite)
    assertEquals(com.example.model.RadioStation.EVROPA_2.id, resolvedPreset.id)

    val fallbackPreset = com.example.model.ActiveRadioStation.resolveSavedStation("missing_id", listOf(fav))
    assertEquals(com.example.model.RadioStation.KISS.id, fallbackPreset.id)

    assertFalse(com.example.model.ActiveRadioStation.shouldAutoPlayOnLaunch(autoPlayOnLaunch = false, showOnlineRadio = true))
    assertFalse(com.example.model.ActiveRadioStation.shouldAutoPlayOnLaunch(autoPlayOnLaunch = true, showOnlineRadio = false))
    assertTrue(com.example.model.ActiveRadioStation.shouldAutoPlayOnLaunch(autoPlayOnLaunch = true, showOnlineRadio = true))
  }

  @Test
  fun intercomWidgetHelper_mapsContactsDndAndSilentState() {
    val c1 =
      com.example.model.IntercomContact(
        deviceId = "panel-kitchen",
        name = "Kuchyň",
        ipAddress = "192.168.1.20",
        pairKeyHex = "a".repeat(32),
        orderIndex = 1,
      )
    val c0 =
      com.example.model.IntercomContact(
        deviceId = "panel-hall",
        name = "Chodba",
        ipAddress = "192.168.1.21",
        pairKeyHex = "b".repeat(32),
        orderIndex = 0,
      )
    val nowMs = 1_000_000L
    val settings =
      com.example.model.IntercomSettings(
        dndDurationMinutes = 60,
        dndUntilEpochMs = com.example.model.DND_INFINITE_UNTIL_MS,
        silentMode = true,
        autoAnswerEnabled = true,
        contacts = listOf(c1, c0),
      )
    val statuses =
      mapOf(
        "panel-hall" to
          com.example.model.IntercomPeerLiveStatus(
            deviceId = "panel-hall",
            name = "Chodba",
            ipAddress = "192.168.1.21",
            port = 45820,
            isOnline = true,
            isDnd = false,
            lastSeenMs = nowMs,
          ),
        "panel-kitchen" to
          com.example.model.IntercomPeerLiveStatus(
            deviceId = "panel-kitchen",
            name = "Kuchyň",
            ipAddress = "192.168.1.20",
            port = 45820,
            isOnline = true,
            isDnd = true,
            lastSeenMs = nowMs,
          ),
      )

    val snapshot =
      com.example.widget.IntercomWidgetHelper.buildUiSnapshot(
        settings = settings,
        peerStatuses = statuses,
        language = com.example.model.AppLanguage.CS,
        nowEpochMs = nowMs,
      )
    assertEquals("Interkom", snapshot.title)
    assertTrue(snapshot.autoAnswerBadgeVisible)
    assertTrue(snapshot.isDndActive)
    assertEquals("∞", snapshot.dndCountdownText)
    assertTrue(snapshot.isSilentMode)
    assertEquals(listOf("panel-hall", "panel-kitchen"), snapshot.contacts.map { it.contact.deviceId })
    assertTrue(snapshot.contacts[0].isAvailableForCall)
    assertFalse(snapshot.contacts[1].isAvailableForCall)
  }

  @Test
  fun fullscreenPreviewDurationMath_normalizesStepsAndFormatsLabels() {
    assertEquals(10, com.example.model.FullscreenPreviewDurationMath.DEFAULT_FULLSCREEN_SECONDS)
    assertEquals(0, com.example.model.FullscreenPreviewDurationMath.sliderIndexForSeconds(10))
    assertEquals(10, com.example.model.FullscreenPreviewDurationMath.secondsForSliderIndex(0))
    assertEquals(600, com.example.model.FullscreenPreviewDurationMath.secondsForSliderIndex(com.example.model.FullscreenPreviewDurationMath.LAST_SLIDER_INDEX - 1))
    assertEquals(
      com.example.model.FullscreenPreviewDurationMath.FULLSCREEN_INFINITE_SECONDS,
      com.example.model.FullscreenPreviewDurationMath.secondsForSliderIndex(com.example.model.FullscreenPreviewDurationMath.LAST_SLIDER_INDEX),
    )
    assertEquals(
      com.example.model.FullscreenPreviewDurationMath.FULLSCREEN_INFINITE_SECONDS,
      com.example.model.FullscreenPreviewDurationMath.normalizeDurationSeconds(-99),
    )
    assertTrue(com.example.model.FullscreenPreviewDurationMath.isInfinite(-1))
    assertFalse(com.example.model.FullscreenPreviewDurationMath.isInfinite(600))

    assertEquals("10 s", com.example.model.FullscreenPreviewDurationMath.formatDurationLabel(10, com.example.model.AppLanguage.CS))
    assertEquals("1 min 30 s", com.example.model.FullscreenPreviewDurationMath.formatDurationLabel(90, com.example.model.AppLanguage.EN))
    assertEquals("10 min", com.example.model.FullscreenPreviewDurationMath.formatDurationLabel(600, com.example.model.AppLanguage.CS))
    assertEquals("∞", com.example.model.FullscreenPreviewDurationMath.formatDurationLabel(-1, com.example.model.AppLanguage.CS))

    assertEquals("10 s", com.example.model.FullscreenPreviewDurationMath.formatCountdown(10))
    assertEquals("1:05", com.example.model.FullscreenPreviewDurationMath.formatCountdown(65))
    assertEquals("10:00", com.example.model.FullscreenPreviewDurationMath.formatCountdown(600))
    assertEquals("∞", com.example.model.FullscreenPreviewDurationMath.formatCountdown(-1))
  }

  @Test
  fun intercomRingtonePresets_synthesizeCleanAudioAndDoubleRingCadence() {
    assertEquals(
      com.example.model.IntercomRingtonePreset.CLASSIC_PHONE,
      com.example.model.IntercomRingtonePreset.fromId(null),
    )
    assertEquals(
      com.example.model.IntercomRingtonePreset.CLASSIC_PHONE.id,
      com.example.model.IntercomSettings().ringtoneId,
    )

    val player = com.example.data.IntercomRingtonePlayer()
    for (preset in com.example.model.IntercomRingtonePreset.entries) {
      val pcm = player.synthesizePcmForPreset(preset, 0.8f)
      assertTrue("PCM should not be empty for $preset", pcm.size > 44_100)
      val peak = pcm.maxOf { kotlin.math.abs(it.toInt()) }
      assertTrue("Peak amplitude should be clear yet non-clipping for $preset", peak in 12_000..28_000)
    }

    // Verify classic phone double-ring gap around 0.81s..0.85s stays near silent
    val classicPcm = player.synthesizePcmForPreset(com.example.model.IntercomRingtonePreset.CLASSIC_PHONE, 1.0f)
    val gapStart = (0.81 * 44_100).toInt()
    val gapEnd = (0.85 * 44_100).toInt()
    val gapPeak = (gapStart until gapEnd).maxOf { kotlin.math.abs(classicPcm[it].toInt()) }
    assertTrue("Expected quiet gap between double-ring bursts, peak=$gapPeak", gapPeak < 800)
  }

  @Test
  fun intercomRelayCodec_andConferenceCallState_roundTripCleanly() {
    val payload = byteArrayOf(10, 20, 30, 40, -1, 127)
    val encoded =
      com.example.model.IntercomRelayCodec.encode(
        originDeviceId = "panel-kuchyn",
        originName = "Kuchyň",
        payload = payload,
      )
    val decoded = com.example.model.IntercomRelayCodec.decode(encoded)
    assertTrue(decoded != null)
    assertEquals("panel-kuchyn", decoded!!.originDeviceId)
    assertEquals("Kuchyň", decoded.originName)
    assertTrue(decoded.data.contentEquals(payload))

    val conferenceState =
      com.example.model.IntercomCallState(
        phase = com.example.model.IntercomCallPhase.IN_CALL,
        peerDeviceId = "p1",
        peerName = "Kuchyň, Obývák, Garáž",
        participants =
          listOf(
            com.example.model.IntercomCallParticipant(deviceId = "p1", name = "Kuchyň", isConnecting = false),
            com.example.model.IntercomCallParticipant(deviceId = "p2", name = "Obývák", isConnecting = false),
            com.example.model.IntercomCallParticipant(deviceId = "p3", name = "Garáž", isConnecting = true),
          ),
        pendingJoinRequest = com.example.model.IncomingJoinRequest(deviceId = "p4", name = "Dílna"),
      )
    assertTrue(conferenceState.isConference)
    assertEquals(2, conferenceState.connectedParticipantCount)
    assertEquals("Dílna", conferenceState.pendingJoinRequest?.name)
  }

  @Test
  fun cameraStreamRetryPolicy_preservesTcpAndHardwareOnTransientDrops() {
    val policy = com.example.model.CameraStreamRetryPolicy

    // LibVLC args include HW when requested and --rtsp-tcp for RTSP
    val hwTcpArgs = policy.buildLibVlcArgs(isRtspSource = true, useRtspTcp = true, useHardwareDecoder = true)
    assertTrue("--rtsp-tcp" in hwTcpArgs)
    assertTrue("--drop-late-frames" in hwTcpArgs)
    assertFalse("--avcodec-hw=none" in hwTcpArgs)

    // Transient drop after video rendered: keeps TCP and HW, uses staggered fast delay
    val transientDrop =
      policy.nextRetryDecision(
        currentAttempt = 0,
        isRtspSource = true,
        currentUseRtspTcp = true,
        currentForceSoftwareDecoder = false,
        hadRenderedVideo = true,
        slotIndex = 2,
      )
    assertEquals(1, transientDrop.nextAttempt)
    assertTrue(transientDrop.useRtspTcp)
    assertFalse(transientDrop.forceSoftwareDecoder)
    assertEquals(1_500L + 700L, transientDrop.reconnectDelayMs)

    // Pre-frame failures: attempt 1 keeps HW & TCP; attempt 2 enables SW fallback; attempt 3 probes UDP
    val fail1 = policy.nextRetryDecision(0, true, true, false, false, 0)
    assertTrue(fail1.useRtspTcp)
    assertFalse(fail1.forceSoftwareDecoder)

    val fail2 = policy.nextRetryDecision(fail1.nextAttempt, true, fail1.useRtspTcp, fail1.forceSoftwareDecoder, false, 0)
    assertTrue(fail2.useRtspTcp)
    assertTrue(fail2.forceSoftwareDecoder)

    val fail3 = policy.nextRetryDecision(fail2.nextAttempt, true, fail2.useRtspTcp, fail2.forceSoftwareDecoder, false, 0)
    assertFalse(fail3.useRtspTcp)
    assertTrue(fail3.forceSoftwareDecoder)
  }

  @Test
  fun intercomCallNotificationHelper_attemptsAutoLaunchOnAutoAnswerWhenInBackground() {
    val helper = com.example.data.IntercomCallNotificationHelper
    assertFalse(helper.shouldAttemptAutoWindowLaunch(appCurrentlyInForeground = true, hasOverlayExemption = true, isAutoAnsweredCall = true))
    assertTrue(helper.shouldAttemptAutoWindowLaunch(appCurrentlyInForeground = false, hasOverlayExemption = true, isAutoAnsweredCall = true))
    assertTrue(helper.shouldAttemptAutoWindowLaunch(appCurrentlyInForeground = false, hasOverlayExemption = false, isAutoAnsweredCall = true))
    assertTrue(helper.shouldAttemptAutoWindowLaunch(appCurrentlyInForeground = false, hasOverlayExemption = true, isAutoAnsweredCall = false))
    assertFalse(helper.shouldAttemptAutoWindowLaunch(appCurrentlyInForeground = false, hasOverlayExemption = false, isAutoAnsweredCall = false))
  }

  @Test
  fun cameraDiscoveryManager_parsesAtypicalIpsCidrAndRanges() {
    val parsed =
      com.example.data.NetworkCameraDiscoveryManager.parseCustomIpOrSubnetTargets(
        "10.88.14.37, 172.16.9.20-23; 192.168.45.0/30 10.200.5",
      )
    assertTrue("10.88.14.37" in parsed)
    assertTrue("172.16.9.20" in parsed)
    assertTrue("172.16.9.23" in parsed)
    assertFalse("172.16.9.24" in parsed)
    assertTrue("192.168.45.1" in parsed)
    assertTrue("192.168.45.2" in parsed)
    assertTrue("10.200.5.1" in parsed)
    assertTrue("10.200.5.254" in parsed)
    assertTrue(com.example.data.NetworkCameraDiscoveryManager.parseCustomIpOrSubnetTargets("  ").isEmpty())
  }

  @Test
  fun lightThemesAndWidgetThemeMode_resolveHighContrastLightPalettes() {
    val beigePalette =
      com.example.ui.theme.resolveDashPalette(com.example.model.AppColorSchemePreset.WARM_BEIGE_LIGHT)
    val brownPalette =
      com.example.ui.theme.resolveDashPalette(com.example.model.AppColorSchemePreset.WARM_BROWN_LIGHT)
    val coffeePalette =
      com.example.ui.theme.resolveDashPalette(com.example.model.AppColorSchemePreset.CREAM_COFFEE_LIGHT)
    val cobaltPalette =
      com.example.ui.theme.resolveDashPalette(com.example.model.AppColorSchemePreset.COBALT_DARK)

    assertTrue(beigePalette.isLight)
    assertTrue(brownPalette.isLight)
    assertTrue(coffeePalette.isLight)
    assertFalse(cobaltPalette.isLight)
    assertTrue(beigePalette.textPrimary != beigePalette.background)
    assertTrue(brownPalette.textPrimary != brownPalette.background)

    assertTrue(
      com.example.model.WidgetThemeMode.FOLLOW_APP.resolveUseLightTheme(
        com.example.model.AppColorSchemePreset.WARM_BROWN_LIGHT,
      ),
    )
    assertEquals(
      com.example.model.WidgetThemeMode.LIGHT_WHITE,
      com.example.model.WidgetThemeMode.FOLLOW_APP.resolveEffectiveMode(
        com.example.model.AppColorSchemePreset.CREAM_COFFEE_LIGHT,
      ),
    )
    assertEquals(
      com.example.model.WidgetThemeMode.LIGHT_BROWN,
      com.example.model.WidgetThemeMode.FOLLOW_APP.resolveEffectiveMode(
        com.example.model.AppColorSchemePreset.WARM_BROWN_LIGHT,
      ),
    )
    assertFalse(
      com.example.model.WidgetThemeMode.FOLLOW_APP.resolveUseLightTheme(
        com.example.model.AppColorSchemePreset.COBALT_DARK,
      ),
    )
    assertTrue(
      com.example.model.WidgetThemeMode.LIGHT_BEIGE.resolveUseLightTheme(
        com.example.model.AppColorSchemePreset.COBALT_DARK,
      ),
    )
    assertFalse(
      com.example.model.WidgetThemeMode.DARK.resolveUseLightTheme(
        com.example.model.AppColorSchemePreset.WARM_BEIGE_LIGHT,
      ),
    )

    // Weather graph palette adapts background & contrast when app uses light white/beige/brown theme
    val lightWeatherPalette =
      com.example.ui.theme.resolveWeatherGraphPalette(
        com.example.model.WeatherColorThemePreset.CLASSIC_ALADIN,
        beigePalette,
      )
    val darkWeatherPalette =
      com.example.ui.theme.resolveWeatherGraphPalette(
        com.example.model.WeatherColorThemePreset.CLASSIC_ALADIN,
        cobaltPalette,
      )
    assertEquals(beigePalette.background, lightWeatherPalette.chartBackground)
    assertTrue(lightWeatherPalette.chartBackground != darkWeatherPalette.chartBackground)

    // Widget theme palettes resolve White / Beige / Brown drawables cleanly
    val whiteW = com.example.widget.WidgetThemePalette.resolve(com.example.model.WidgetThemeMode.LIGHT_WHITE)
    val beigeW = com.example.widget.WidgetThemePalette.resolve(com.example.model.WidgetThemeMode.LIGHT_BEIGE)
    val brownW = com.example.widget.WidgetThemePalette.resolve(com.example.model.WidgetThemeMode.LIGHT_BROWN)
    assertTrue(whiteW.isLight && beigeW.isLight && brownW.isLight)
    assertTrue(whiteW.cardBgRes != beigeW.cardBgRes && beigeW.cardBgRes != brownW.cardBgRes)
  }

}

