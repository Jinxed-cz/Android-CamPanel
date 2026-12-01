package com.example.data

import com.example.model.RadarMapThemeMode
import com.example.model.WeatherRadarData
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi

@JsonClass(generateAdapter = true)
internal data class RainViewerFrameDto(
  val time: Long = 0L,
  val path: String = "",
)

@JsonClass(generateAdapter = true)
internal data class RainViewerRadarDto(
  val past: List<RainViewerFrameDto> = emptyList(),
  val nowcast: List<RainViewerFrameDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
internal data class RainViewerResponseDto(
  val host: String = "https://tilecache.rainviewer.com",
  val radar: RainViewerRadarDto? = null,
)

data class WebMercatorGridSpec(
  val zoom: Int,
  val centerTileX: Int,
  val centerTileY: Int,
  /** Fractional position inside the center tile in [0f..1f), from left edge */
  val fracXInCenterTile: Float,
  /** Fractional position inside the center tile in [0f..1f), from top edge */
  val fracYInCenterTile: Float,
  val maxTileIndex: Int,
)

object WebMercatorTileMath {
  fun latLonToFractionalTile(latitude: Double, longitude: Double, zoom: Int): Pair<Double, Double> {
    val z = zoom.coerceIn(1, 14)
    val n = 2.0.pow(z.toDouble())
    val clampedLat = latitude.coerceIn(-85.0511, 85.0511)
    val latRad = Math.toRadians(clampedLat)
    val x = ((longitude + 180.0) / 360.0) * n
    val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    return x.coerceIn(0.0, n - 1e-6) to y.coerceIn(0.0, n - 1e-6)
  }

  fun computeGridSpec(latitude: Double, longitude: Double, zoom: Int): WebMercatorGridSpec {
    val z = zoom.coerceIn(1, 14)
    val maxIdx = (1 shl z)
    val (fx, fy) = latLonToFractionalTile(latitude, longitude, z)
    val cx = floor(fx).toInt().coerceIn(0, maxIdx - 1)
    val cy = floor(fy).toInt().coerceIn(0, maxIdx - 1)
    val fracX = (fx - cx).toFloat().coerceIn(0f, 0.9999f)
    val fracY = (fy - cy).toFloat().coerceIn(0f, 0.9999f)
    return WebMercatorGridSpec(
      zoom = z,
      centerTileX = cx,
      centerTileY = cy,
      fracXInCenterTile = fracX,
      fracYInCenterTile = fracY,
      maxTileIndex = maxIdx,
    )
  }

  fun wrapTileX(x: Int, maxTileIndex: Int): Int {
    if (maxTileIndex <= 0) return 0
    return ((x % maxTileIndex) + maxTileIndex) % maxTileIndex
  }
}

class WeatherRadarClient {

  private val client =
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .build()

  suspend fun fetchLatestRadar(): WeatherRadarData =
    withContext(Dispatchers.IO) {
      val request =
        Request.Builder()
          .url("https://api.rainviewer.com/public/weather-maps.json")
          .header("User-Agent", "CamPanel/1.3 (Android)")
          .build()
      client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
          throw IOException("RainViewer HTTP ${response.code}")
        }
        val body = response.body?.string().orEmpty()
        parseRainViewerResponse(body)
      }
    }

  companion object {
    private val moshi = Moshi.Builder().build()
    private val responseAdapter = moshi.adapter(RainViewerResponseDto::class.java)

    fun parseRainViewerResponse(jsonString: String): WeatherRadarData {
      val root =
        runCatching { responseAdapter.fromJson(jsonString) }.getOrNull()
          ?: throw IOException("Invalid RainViewer radar JSON")
      val host =
        root.host.trim().trimEnd('/').ifBlank { "https://tilecache.rainviewer.com" }
      val radarObj =
        root.radar ?: throw IOException("RainViewer payload missing radar object")

      var chosenTime = 0L
      var chosenPath = ""
      var isForecast = false

      val lastPast = radarObj.past.lastOrNull { it.path.isNotBlank() }
      if (lastPast != null) {
        chosenTime = lastPast.time
        chosenPath = lastPast.path
      } else {
        val firstNow = radarObj.nowcast.firstOrNull { it.path.isNotBlank() }
        if (firstNow != null) {
          chosenTime = firstNow.time
          chosenPath = firstNow.path
          isForecast = true
        }
      }

      if (chosenPath.isBlank()) {
        throw IOException("No RainViewer radar frames available")
      }

      return WeatherRadarData(
        hostUrl = host,
        framePath = chosenPath,
        frameTimestampSec = chosenTime,
        fetchedAtMs = System.currentTimeMillis(),
        isForecastFrame = isForecast,
      )
    }

    fun buildBaseMapTileUrl(
      z: Int,
      x: Int,
      y: Int,
      theme: RadarMapThemeMode = RadarMapThemeMode.DARK,
    ): String {
      val service =
        if (theme == RadarMapThemeMode.LIGHT) "World_Light_Gray_Base"
        else "World_Dark_Gray_Base"
      return "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/$service/MapServer/tile/$z/$y/$x"
    }

    fun buildBaseReferenceTileUrl(
      z: Int,
      x: Int,
      y: Int,
      theme: RadarMapThemeMode = RadarMapThemeMode.DARK,
    ): String {
      val service =
        if (theme == RadarMapThemeMode.LIGHT) "World_Light_Gray_Reference"
        else "World_Dark_Gray_Reference"
      return "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/$service/MapServer/tile/$z/$y/$x"
    }

    fun buildRadarOverlayTileUrl(data: WeatherRadarData, z: Int, x: Int, y: Int): String =
      "${data.hostUrl.trimEnd('/')}${data.framePath}/256/$z/$x/$y/2/1_1.png"
  }
}
