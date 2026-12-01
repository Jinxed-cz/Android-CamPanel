package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.WeatherRadarClient
import com.example.data.WebMercatorTileMath
import com.example.model.AppLanguage
import com.example.model.RadarMapThemeMode
import com.example.model.WeatherLocation
import com.example.model.WeatherRadarData
import com.example.model.WeatherRadarUiState
import com.example.ui.theme.DashTextPrimary
import com.example.ui.theme.DashTextSecondary
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalDashPalette
import com.example.ui.theme.OfflineRed
import com.example.ui.theme.RainCyan
import com.example.ui.theme.tr
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Live RainViewer meteorological radar map centered on the configured forecast location,
 * automatically refreshed every 10 minutes via [WeatherRadarClient].
 * Supports both Dark and Light basemap appearances via [mapTheme].
 */
@Composable
fun WeatherRadarMapPanel(
  location: WeatherLocation,
  radarState: WeatherRadarUiState,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
  mapTheme: RadarMapThemeMode = RadarMapThemeMode.DARK,
) {
  val palette = LocalDashPalette.current
  val lang = LocalAppLanguage.current
  val shape = RoundedCornerShape(12.dp)
  val zoomLevel = 7
  val isLightMap = mapTheme == RadarMapThemeMode.LIGHT

  val readyData: WeatherRadarData? =
    when (radarState) {
      is WeatherRadarUiState.Ready -> radarState.data
      is WeatherRadarUiState.Error -> radarState.cachedData
      WeatherRadarUiState.Loading -> null
    }
  val isRefreshing = (radarState as? WeatherRadarUiState.Ready)?.isRefreshing == true ||
    radarState is WeatherRadarUiState.Loading

  val timeLabel =
    remember(readyData?.frameTimestampSec) {
      val ts = readyData?.frameTimestampSec ?: 0L
      if (ts > 0L) {
        val local = Instant.ofEpochSecond(ts).atZone(ZoneId.systemDefault()).toLocalTime()
        local.format(DateTimeFormatter.ofPattern("HH:mm"))
      } else {
        "--:--"
      }
    }

  val gridSpec =
    remember(location.latitude, location.longitude, zoomLevel) {
      WebMercatorTileMath.computeGridSpec(location.latitude, location.longitude, zoomLevel)
    }

  val pulseAnim = rememberInfiniteTransition(label = "radar_pin_pulse")
  val pulseScale by
    pulseAnim.animateFloat(
      initialValue = 0.7f,
      targetValue = 1.45f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1500),
          repeatMode = RepeatMode.Restart,
        ),
      label = "pulse_scale",
    )
  val pulseAlpha by
    pulseAnim.animateFloat(
      initialValue = 0.7f,
      targetValue = 0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1500),
          repeatMode = RepeatMode.Restart,
        ),
      label = "pulse_alpha",
    )

  val mapBackdropColor = if (isLightMap) Color(0xFFE8ECEF) else Color(0xFF0A1220)
  val topScrimColor = if (isLightMap) Color(0xFFF8FAFC).copy(alpha = 0.88f) else Color.Black.copy(alpha = 0.78f)
  val bottomScrimColor = if (isLightMap) Color(0xFFF8FAFC).copy(alpha = 0.90f) else Color.Black.copy(alpha = 0.82f)
  val headerTitleColor = if (isLightMap) Color(0xFF0F172A) else DashTextPrimary
  val secondaryChromeColor = if (isLightMap) Color(0xFF334155) else DashTextSecondary
  val timeChipBgColor = if (isLightMap) Color(0xFF0F172A).copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.55f)
  val radarHeaderIconTint = if (isLightMap) Color(0xFF0284C7) else RainCyan
  val liveTimestampColor = if (isLightMap) Color(0xFF4ADE80) else LiveEmerald
  val offlineBadgeColor = if (isLightMap) Color(0xFFDC2626) else OfflineRed

  BoxWithConstraints(
    modifier =
      modifier
        .clip(shape)
        .background(palette.surface)
        .border(1.dp, palette.surfaceBorder, shape)
        .clipToBounds()
        .testTag("weather_radar_panel"),
  ) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val widthPx = with(density) { maxWidth.toPx() }
    val heightPx = with(density) { maxHeight.toPx() }
    val isCompactHeader = maxWidth < 210.dp

    // Choose tile pixel size without an artificial 360px cap so a 3x3 grid covers any screen/DPI,
    // and snap origin + exact fixed pixel Constraints to avoid subpixel stripes between adjacent tiles.
    val tilePx = remember(widthPx, heightPx) {
      (maxOf(widthPx, heightPx) * 0.60f).roundToInt().coerceAtLeast(220)
    }
    val originX = (widthPx / 2f - gridSpec.fracXInCenterTile * tilePx).roundToInt()
    val originY = (heightPx / 2f - gridSpec.fracYInCenterTile * tilePx).roundToInt()

    // Background 3x3 Slippy Map base tiles + RainViewer live precipitation overlay tiles
    Box(
      modifier = Modifier.fillMaxSize().background(mapBackdropColor),
    ) {
      for (dy in -1..1) {
        val tileY = gridSpec.centerTileY + dy
        if (tileY in 0 until gridSpec.maxTileIndex) {
          for (dx in -1..1) {
            val tileX = WebMercatorTileMath.wrapTileX(gridSpec.centerTileX + dx, gridSpec.maxTileIndex)
            val offsetX = originX + dx * tilePx
            val offsetY = originY + dy * tilePx

            Box(
              modifier =
                Modifier.offset { IntOffset(offsetX, offsetY) }
                  .layout { measurable, _ ->
                    val placeable = measurable.measure(Constraints.fixed(tilePx, tilePx))
                    layout(tilePx, tilePx) { placeable.place(0, 0) }
                  },
            ) {
              val baseUrl = WeatherRadarClient.buildBaseMapTileUrl(gridSpec.zoom, tileX, tileY, mapTheme)
              AsyncImage(
                model =
                  ImageRequest.Builder(context)
                    .data(baseUrl)
                    .addHeader("User-Agent", "CamPanel/1.3 (Android)")
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
              )

              if (readyData != null) {
                val radarUrl = WeatherRadarClient.buildRadarOverlayTileUrl(readyData, gridSpec.zoom, tileX, tileY)
                AsyncImage(
                  model =
                    ImageRequest.Builder(context)
                      .data(radarUrl)
                      .addHeader("User-Agent", "CamPanel/1.3 (Android)")
                      .crossfade(false)
                      .build(),
                  contentDescription = null,
                  contentScale = ContentScale.FillBounds,
                  modifier = Modifier.fillMaxSize().alpha(if (isLightMap) 0.84f else 0.80f),
                )
              }

              val refUrl = WeatherRadarClient.buildBaseReferenceTileUrl(gridSpec.zoom, tileX, tileY, mapTheme)
              AsyncImage(
                model =
                  ImageRequest.Builder(context)
                    .data(refUrl)
                    .addHeader("User-Agent", "CamPanel/1.3 (Android)")
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize().alpha(if (isLightMap) 0.88f else 0.78f),
              )
            }
          }
        }
      }

      // Centered Forecast Location Target Crosshair + Pulsing Ring
      Canvas(modifier = Modifier.fillMaxSize()) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val pulseColor = if (isLightMap) Color(0xFF0284C7) else palette.accentBright
        val outerRingColor = if (isLightMap) Color(0xFF0F172A) else Color.White
        val innerDotColor = if (isLightMap) Color(0xFF0284C7) else palette.accentBright
        drawCircle(
          color = pulseColor.copy(alpha = pulseAlpha),
          radius = 12.dp.toPx() * pulseScale,
          center = c,
        )
        drawCircle(
          color = outerRingColor,
          radius = 5.5.dp.toPx(),
          center = c,
        )
        drawCircle(
          color = innerDotColor,
          radius = 3.5.dp.toPx(),
          center = c,
        )
      }
    }

    // Top Header Overlay: Location + Radar Timestamp + Refresh (always fits cleanly on a single row)
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(
            Brush.verticalGradient(
              colors = listOf(topScrimColor, Color.Transparent),
            )
          )
          .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
          .align(Alignment.TopCenter),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.weight(1f).padding(end = 4.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Radar,
          contentDescription = null,
          tint = radarHeaderIconTint,
          modifier = Modifier.size(15.dp),
        )
        Text(
          text = location.name,
          style = MaterialTheme.typography.labelLarge,
          color = headerTitleColor,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(5.dp))
              .background(timeChipBgColor)
              .padding(horizontal = 5.dp, vertical = 2.dp),
        ) {
          Text(
            text = if (isCompactHeader) timeLabel else "${tr(lang, "Radar", "Radar")} $timeLabel",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = if (readyData != null) liveTimestampColor else DashTextSecondary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
          )
        }
      }

      RadarControlPill(
        onClick = onRefresh,
        enabled = !isRefreshing,
        isLightMap = isLightMap,
        testTag = "radar_refresh_button",
      ) {
        if (isRefreshing) {
          CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            color = radarHeaderIconTint,
            strokeWidth = 2.dp,
          )
        } else {
          Icon(
            Icons.Rounded.Refresh,
            contentDescription = tr(lang, "Aktualizovat radar", "Refresh radar"),
            tint = radarHeaderIconTint,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    // Bottom Compact Precipitation Legend + Auto-refresh Indicator
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(
            Brush.verticalGradient(
              colors = listOf(Color.Transparent, bottomScrimColor),
            )
          )
          .padding(horizontal = 8.dp, vertical = 5.dp)
          .align(Alignment.BottomCenter),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          Icons.Rounded.MyLocation,
          contentDescription = null,
          tint = radarHeaderIconTint,
          modifier = Modifier.size(12.dp),
        )
        Text(
          text =
            if (radarState is WeatherRadarUiState.Error && readyData == null) {
              tr(lang, "Radar nedostupný", "Radar offline")
            } else {
              tr(lang, "Auto · 10m", "Auto · 10m")
            },
          style = MaterialTheme.typography.labelSmall,
          fontSize = 10.sp,
          fontWeight = FontWeight.Medium,
          color =
            if (radarState is WeatherRadarUiState.Error && readyData == null) offlineBadgeColor
            else secondaryChromeColor,
          maxLines = 1,
        )
      }

      // Color gradient bar for precipitation intensity (light rain -> heavy storm)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = tr(lang, "Slabé", "Light"),
          style = MaterialTheme.typography.labelSmall,
          fontSize = 9.sp,
          fontWeight = FontWeight.Medium,
          color = secondaryChromeColor,
        )
        Box(
          modifier =
            Modifier.width(if (isCompactHeader) 42.dp else 56.dp)
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp))
              .background(
                Brush.horizontalGradient(
                  colors = listOf(
                    Color(0xFF38BDF8),
                    Color(0xFF2563EB),
                    Color(0xFFFACC15),
                    Color(0xFFEA580C),
                    Color(0xFFDC2626),
                  )
                )
              )
        )
        Text(
          text = tr(lang, "Silné", "Heavy"),
          style = MaterialTheme.typography.labelSmall,
          fontSize = 9.sp,
          fontWeight = FontWeight.Medium,
          color = secondaryChromeColor,
        )
      }
    }
  }
}

@Composable
private fun RadarControlPill(
  onClick: () -> Unit,
  enabled: Boolean,
  isLightMap: Boolean,
  testTag: String,
  content: @Composable () -> Unit,
) {
  val bg = if (isLightMap) Color.White.copy(alpha = 0.88f) else Color.Black.copy(alpha = 0.65f)
  val border = if (isLightMap) Color(0xFF94A3B8).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.22f)
  Box(
    modifier =
      Modifier.size(48.dp)
        .clip(CircleShape)
        .clickable(enabled = enabled, onClick = onClick)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.size(30.dp)
          .clip(CircleShape)
          .background(bg)
          .border(1.dp, border, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      content()
    }
  }
}
