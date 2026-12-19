package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AladinDaySummary
import com.example.model.AladinForecastData
import com.example.model.AladinHourPoint
import com.example.model.AppLanguage
import com.example.model.WeatherMetricToggle
import com.example.model.WeatherProvider
import com.example.model.WeatherUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalDashPalette
import com.example.ui.theme.LocalWeatherGraphPalette
import com.example.ui.theme.WeatherGraphPalette
import com.example.ui.theme.tr
import java.time.Duration
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Passive, non-interactive 3-day weather forecast panel. Intentionally has zero clickable
 * modifiers or tap feedback ("samotná předpověď počasí by byla bez reakce při kliknutí").
 */
@Composable
fun AladinWeatherPanel(
  weatherState: WeatherUiState,
  toggles: WeatherMetricToggle,
  locationName: String,
  activeProvider: WeatherProvider = WeatherProvider.ALADIN,
  currentTimeMinuteKey: String = "",
  modifier: Modifier = Modifier,
) {
  val palette = LocalDashPalette.current
  val lang = LocalAppLanguage.current
  val shape = RoundedCornerShape(12.dp)
  val displayedProvider =
    when (weatherState) {
      is WeatherUiState.Ready -> weatherState.data.provider
      is WeatherUiState.Error -> weatherState.cachedData?.provider ?: activeProvider
      is WeatherUiState.Loading -> activeProvider
    }
  Column(
    modifier =
      modifier
        .clip(shape)
        .background(palette.surface)
        .border(1.dp, palette.surfaceBorder, shape)
        .padding(horizontal = 10.dp, vertical = 7.dp)
        .testTag("aladin_weather_panel")
  ) {
    // Header row: bounded location name never pushes status label off-screen
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.weight(1f).padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(5.dp))
              .background(palette.accentBright.copy(alpha = 0.22f))
              .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Text(
            text = displayedProvider.badgeText,
            style = MaterialTheme.typography.labelSmall,
            color = palette.accentBright,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
          )
        }
        Text(
          text = locationName,
          style = MaterialTheme.typography.titleMedium,
          color = palette.textPrimary,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
      }

      val statusLabel =
        when (weatherState) {
          is WeatherUiState.Loading -> tr(lang, "Načítám...", "Loading...")
          is WeatherUiState.Ready ->
            "${tr(lang, "Akt.", "Upd.")} ${weatherState.data.updatedAtLabel} · 10m"
          is WeatherUiState.Error ->
            if (weatherState.cachedData != null) {
              "Offline (${weatherState.cachedData.updatedAtLabel})"
            } else {
              tr(lang, "Chyba sítě", "Network error")
            }
        }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        if (weatherState is WeatherUiState.Ready && weatherState.isRefreshing) {
          CircularProgressIndicator(
            modifier = Modifier.size(11.dp),
            strokeWidth = 1.5.dp,
            color = palette.accentBright,
          )
        }
        Text(
          text = statusLabel,
          style = MaterialTheme.typography.labelSmall,
          color = palette.textMuted,
          maxLines = 1,
          softWrap = false,
        )
      }
    }

    Spacer(Modifier.height(5.dp))

    when (weatherState) {
      is WeatherUiState.Loading -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(
            modifier = Modifier.size(24.dp),
            color = palette.accentBright,
            strokeWidth = 2.5.dp,
          )
        }
      }
      is WeatherUiState.Error -> {
        val cached = weatherState.cachedData
        if (cached != null) {
          ForecastBody(
            data = cached,
            toggles = toggles,
            currentTimeMinuteKey = currentTimeMinuteKey,
          )
        } else {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
              text = weatherState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = palette.statusDanger,
            )
          }
        }
      }
      is WeatherUiState.Ready -> {
        ForecastBody(
          data = weatherState.data,
          toggles = toggles,
          currentTimeMinuteKey = currentTimeMinuteKey,
        )
      }
    }
  }
}

@Composable
private fun MetricLegendRow(toggles: WeatherMetricToggle, modifier: Modifier = Modifier) {
  val dashPalette = LocalDashPalette.current
  val weatherPalette = LocalWeatherGraphPalette.current
  val lang = LocalAppLanguage.current
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (toggles.showTemperature) LegendDot("°C", weatherPalette.tempWarm)
    if (toggles.showRain) LegendDot(tr(lang, "Déšť", "Rain"), weatherPalette.rainBar)
    if (toggles.showSnow) {
      LegendDot(
        tr(lang, "Sníh", "Snow"),
        if (dashPalette.isLight) weatherPalette.snowBar else Color.White,
      )
    }
    if (toggles.showPressure) LegendDot("hPa", weatherPalette.pressureLine)
  }
}

@Composable
private fun LegendDot(label: String, color: Color) {
  val dashPalette = LocalDashPalette.current
  val labelColor = if (dashPalette.isLight) dashPalette.textPrimary else Color(0xFFCBD5E1)
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = labelColor)
  }
}

@Composable
private fun ForecastBody(
  data: AladinForecastData,
  toggles: WeatherMetricToggle,
  currentTimeMinuteKey: String = "",
) {
  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isVeryCompactHeight = maxHeight < 185.dp
    val sectionGap = if (isVeryCompactHeight) 3.dp else 5.dp

    Column(modifier = Modifier.fillMaxSize()) {
      // 3-Day Summary Columns
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        data.daySummaries.forEach { summary ->
          DaySummaryStrip(
            summary = summary,
            toggles = toggles,
            compact = isVeryCompactHeight,
            modifier = Modifier.weight(1f),
          )
        }
      }

      Spacer(Modifier.height(sectionGap))

      // 72-hour Meteogram Chart
      AladinMeteogramCanvas(
        points = data.hourlyPoints,
        toggles = toggles,
        currentTimeMinuteKey = currentTimeMinuteKey,
        modifier = Modifier.fillMaxWidth().weight(1f),
      )
    }
  }
}

internal const val DAY_TEMP_MAX_FONT_SP = 26f
internal const val DAY_TEMP_MIN_FONT_SP = 12f
internal const val DAY_DATE_MAX_FONT_SP = 20f
internal const val DAY_DATE_MIN_FONT_SP = 12f

internal fun formatDayTempRange(minTempC: Double, maxTempC: Double): String =
  "${minTempC.roundToInt()}°/${maxTempC.roundToInt()}°"

private fun fitSingleLineFontSizeSp(
  textMeasurer: androidx.compose.ui.text.TextMeasurer,
  text: String,
  baseStyle: TextStyle,
  maxWidthPx: Float,
  maxFontSp: Float,
  minFontSp: Float,
): Float {
  var candidateSp = maxFontSp
  while (candidateSp > minFontSp) {
    val measuredWidth =
      textMeasurer
        .measure(
          text = text,
          style = baseStyle.copy(fontSize = candidateSp.sp),
          maxLines = 1,
          softWrap = false,
        )
        .size
        .width
    if (measuredWidth <= maxWidthPx) break
    candidateSp -= 0.5f
  }
  return candidateSp.coerceAtLeast(minFontSp)
}

@Composable
private fun DaySummaryStrip(
  summary: AladinDaySummary,
  toggles: WeatherMetricToggle,
  compact: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val dashPalette = LocalDashPalette.current
  val weatherPalette = LocalWeatherGraphPalette.current
  val (icon, iconTint) = wmoWeatherIcon(summary.dominantWeatherCode, weatherPalette, dashPalette.textSecondary, dashPalette.isLight)
  val density = LocalDensity.current
  val textMeasurer = rememberTextMeasurer()
  val titleStyle =
    MaterialTheme.typography.titleMedium.copy(
      fontSize = if (compact) 12.sp else 13.5.sp,
      lineHeight = if (compact) 13.sp else 15.sp,
      fontWeight = FontWeight.Bold,
    )
  val baseDateStyle =
    MaterialTheme.typography.titleMedium.copy(
      fontWeight = FontWeight.SemiBold,
      letterSpacing = (-0.2).sp,
    )
  val baseTempStyle =
    MaterialTheme.typography.labelMedium.copy(
      fontWeight = FontWeight.Bold,
      letterSpacing = (-0.3).sp,
    )

  BoxWithConstraints(
    modifier =
      modifier
        .clip(RoundedCornerShape(7.dp))
        .background(dashPalette.surfaceElevated.copy(alpha = 0.72f))
        .padding(horizontal = 6.dp, vertical = if (compact) 2.5.dp else 4.dp)
  ) {
    val innerWidthPx = constraints.maxWidth.toFloat()
    val iconAndGapPx = with(density) { (18.dp + 4.dp).toPx() }
    val betweenColsPx = with(density) { 4.dp.toPx() }

    val maxLeftPx = (innerWidthPx * 0.48f).coerceAtLeast(iconAndGapPx)
    val leftTextMaxWidthPx = (maxLeftPx - iconAndGapPx).coerceAtLeast(1f)
    val fittedDateFontSp =
      remember(summary.dateShort, leftTextMaxWidthPx, baseDateStyle) {
        fitSingleLineFontSizeSp(
          textMeasurer = textMeasurer,
          text = summary.dateShort,
          baseStyle = baseDateStyle,
          maxWidthPx = leftTextMaxWidthPx,
          maxFontSp = DAY_DATE_MAX_FONT_SP,
          minFontSp = DAY_DATE_MIN_FONT_SP,
        )
      }
    val naturalLeftPx =
      remember(summary.title, summary.dateShort, titleStyle, baseDateStyle, fittedDateFontSp) {
        val titleWidth = textMeasurer.measure(summary.title, style = titleStyle, maxLines = 1).size.width
        val dateWidth =
          textMeasurer
            .measure(
              text = summary.dateShort,
              style = baseDateStyle.copy(fontSize = fittedDateFontSp.sp),
              maxLines = 1,
            )
            .size
            .width
        iconAndGapPx + maxOf(titleWidth, dateWidth)
      }
    val reservedLeftPx = naturalLeftPx.coerceAtMost(maxLeftPx)
    val minTempColPx = with(density) { 44.dp.toPx() }
    val tempMaxWidthPx =
      (innerWidthPx - reservedLeftPx - betweenColsPx).coerceAtLeast(minTempColPx)
    val tempMaxWidthDp = with(density) { tempMaxWidthPx.toDp() }

    val tempText = formatDayTempRange(summary.minTempC, summary.maxTempC)
    val fittedTempFontSp =
      remember(tempText, tempMaxWidthPx, baseTempStyle) {
        fitSingleLineFontSizeSp(
          textMeasurer = textMeasurer,
          text = tempText,
          baseStyle = baseTempStyle,
          maxWidthPx = tempMaxWidthPx,
          maxFontSp = DAY_TEMP_MAX_FONT_SP,
          minFontSp = DAY_TEMP_MIN_FONT_SP,
        )
      }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.weight(1f).padding(end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.size(18.dp),
        )
        Column {
          Text(
            text = summary.title,
            style = titleStyle,
            color = dashPalette.textPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = summary.dateShort,
            style = baseDateStyle,
            color = dashPalette.textPrimary.copy(alpha = 0.88f),
            fontSize = fittedDateFontSp.sp,
            lineHeight = (fittedDateFontSp + 1f).sp,
            maxLines = 1,
            softWrap = false,
          )
        }
      }

      Column(horizontalAlignment = Alignment.End) {
        if (toggles.showTemperature) {
          val tempTint =
            if (dashPalette.isLight) {
              if (summary.maxTempC < 0.0) dashPalette.statusInfo else dashPalette.statusWarning
            } else {
              if (summary.maxTempC < 0.0) weatherPalette.tempColdTop else weatherPalette.tempWarm
            }
          Text(
            text = tempText,
            style = baseTempStyle,
            color = tempTint,
            fontSize = fittedTempFontSp.sp,
            lineHeight = (fittedTempFontSp + 1f).sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(max = tempMaxWidthDp),
          )
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (toggles.showRain) {
            val hasRain = summary.totalRainMm >= 0.1
            val rainTextColor =
              if (dashPalette.isLight) {
                if (hasRain) dashPalette.statusInfo else dashPalette.textSecondary
              } else {
                if (hasRain) Color(0xFF7DD3FC) else weatherPalette.rainBar.copy(alpha = 0.85f)
              }
            Text(
              text = String.format(Locale.US, "%.1fmm", summary.totalRainMm),
              style = MaterialTheme.typography.labelSmall,
              color = rainTextColor,
              fontSize = 11.5.sp,
              lineHeight = 13.sp,
              fontWeight = if (hasRain) FontWeight.Bold else FontWeight.SemiBold,
            )
          }
          if (toggles.showSnow && (summary.totalSnowCm > 0.0 || !toggles.showRain)) {
            val hasSnow = summary.totalSnowCm >= 0.1
            val snowTextColor =
              if (dashPalette.isLight) dashPalette.statusInfo else weatherPalette.snowBar
            Text(
              text = String.format(Locale.US, "%.1fcm", summary.totalSnowCm),
              style = MaterialTheme.typography.labelSmall,
              color = snowTextColor,
              fontSize = 11.5.sp,
              lineHeight = 13.sp,
              fontWeight = if (hasSnow) FontWeight.Bold else FontWeight.SemiBold,
            )
          }
        }
      }
    }
  }
}

internal data class TemperatureGridSpec(
  val axisMinC: Double,
  val axisMaxC: Double,
  val stepDeg: Int,
  val ticksDeg: List<Int>,
)

internal fun computeTemperatureGrid(minTempC: Double, maxTempC: Double): TemperatureGridSpec {
  val safeMin = minTempC
  val safeMax = maxTempC.coerceAtLeast(safeMin + 2.0)

  val candidateSteps = listOf(5, 10, 15, 20)
  for (step in candidateSteps) {
    val gridMin = (floor((safeMin - 0.5) / step) * step).toInt()
    val gridMax = (ceil((safeMax + 0.5) / step) * step).toInt().coerceAtLeast(gridMin + step)
    val count = ((gridMax - gridMin) / step) + 1
    if (count <= 6 || step == candidateSteps.last()) {
      val ticks = (gridMin..gridMax step step).toList()
      return TemperatureGridSpec(
        axisMinC = gridMin.toDouble(),
        axisMaxC = gridMax.toDouble(),
        stepDeg = step,
        ticksDeg = ticks,
      )
    }
  }
  return TemperatureGridSpec(0.0, 30.0, 10, listOf(0, 10, 20, 30))
}

internal enum class TemperatureCurveColorMode {
  WARM_ONLY,
  COLD_ONLY,
  SPLIT_AT_ZERO,
}

internal fun resolveTemperatureCurveColorMode(
  minTempC: Double,
  maxTempC: Double,
): TemperatureCurveColorMode =
  when {
    maxTempC < 0.0 -> TemperatureCurveColorMode.COLD_ONLY
    minTempC >= 0.0 -> TemperatureCurveColorMode.WARM_ONLY
    else -> TemperatureCurveColorMode.SPLIT_AT_ZERO
  }

internal fun temperatureZeroFraction(
  yZero: Float,
  chartTop: Float,
  chartBottom: Float,
): Float {
  val height = (chartBottom - chartTop).coerceAtLeast(1f)
  return ((yZero - chartTop) / height).coerceIn(0.02f, 0.98f)
}

private fun buildTemperatureCurveBrush(
  minTempC: Double,
  maxTempC: Double,
  yZero: Float,
  chartTop: Float,
  chartBottom: Float,
  weatherPalette: WeatherGraphPalette,
): Brush =
  when (resolveTemperatureCurveColorMode(minTempC, maxTempC)) {
    TemperatureCurveColorMode.WARM_ONLY ->
      Brush.horizontalGradient(
        listOf(weatherPalette.tempWarm, weatherPalette.tempHot, weatherPalette.tempWarm)
      )
    TemperatureCurveColorMode.COLD_ONLY ->
      Brush.verticalGradient(
        colors = listOf(weatherPalette.tempColdTop, weatherPalette.tempColdBottom),
        startY = chartTop,
        endY = chartBottom,
      )
    TemperatureCurveColorMode.SPLIT_AT_ZERO -> {
      val zeroFrac = temperatureZeroFraction(yZero, chartTop, chartBottom)
      val warmEnd = (zeroFrac - 0.005f).coerceAtLeast(0.01f)
      val coldStart = (zeroFrac + 0.005f).coerceAtMost(0.99f)
      Brush.verticalGradient(
        colorStops =
          arrayOf(
            0f to weatherPalette.tempHot,
            warmEnd to weatherPalette.tempWarm,
            coldStart to weatherPalette.tempColdTop,
            1f to weatherPalette.tempColdBottom,
          ),
        startY = chartTop,
        endY = chartBottom,
      )
    }
  }

internal data class PrecipGridSpec(
  val maxValue: Double,
  val midValue: Double,
  val unitLabel: String,
)

internal fun computePrecipGrid(
  points: List<AladinHourPoint>,
  showRain: Boolean,
  showSnow: Boolean,
): PrecipGridSpec {
  val maxRain = if (showRain) points.maxOfOrNull { it.rainMm } ?: 0.0 else 0.0
  val maxSnow = if (showSnow) points.maxOfOrNull { it.snowCm } ?: 0.0 else 0.0
  val rawPeak = maxOf(maxRain, maxSnow)
  val candidates = listOf(1.0, 2.0, 3.0, 4.0, 6.0, 10.0, 15.0, 20.0, 30.0, 50.0)
  val maxValue = candidates.firstOrNull { rawPeak <= it } ?: ceil(rawPeak / 10.0) * 10.0
  val unitLabel = if (showSnow && !showRain) "cm" else "mm"
  return PrecipGridSpec(
    maxValue = maxValue,
    midValue = maxValue / 2.0,
    unitLabel = unitLabel,
  )
}

internal data class CurrentTimeChartSample(
  val exactIndex: Float,
  val temperatureC: Double,
  val timeLabel: String,
)

internal fun computeCurrentTimeSample(
  points: List<AladinHourPoint>,
  now: LocalDateTime = LocalDateTime.now(),
): CurrentTimeChartSample? {
  if (points.isEmpty()) return null
  val parsed =
    points.mapIndexedNotNull { index, point ->
      runCatching { LocalDateTime.parse(point.isoTime) }.getOrNull()?.let { dt ->
        Triple(index, dt, point)
      }
    }
  if (parsed.isEmpty()) return null

  val timeLabel = String.format(Locale.US, "%02d:%02d", now.hour, now.minute)
  val first = parsed.first()
  val last = parsed.last()

  if (now.isBefore(first.second)) {
    val minutesBefore = Duration.between(now, first.second).toMinutes()
    return if (minutesBefore in 0L..90L) {
      CurrentTimeChartSample(
        exactIndex = first.first.toFloat(),
        temperatureC = first.third.temperatureC,
        timeLabel = timeLabel,
      )
    } else {
      null
    }
  }

  if (now.isAfter(last.second)) {
    val minutesAfter = Duration.between(last.second, now).toMinutes()
    return if (minutesAfter in 0L..60L) {
      CurrentTimeChartSample(
        exactIndex = last.first.toFloat(),
        temperatureC = last.third.temperatureC,
        timeLabel = timeLabel,
      )
    } else {
      null
    }
  }

  if (parsed.size == 1) {
    return CurrentTimeChartSample(
      exactIndex = first.first.toFloat(),
      temperatureC = first.third.temperatureC,
      timeLabel = timeLabel,
    )
  }

  for (k in 0 until parsed.lastIndex) {
    val p0 = parsed[k]
    val p1 = parsed[k + 1]
    if (!now.isBefore(p0.second) && !now.isAfter(p1.second)) {
      val totalSec = Duration.between(p0.second, p1.second).seconds.coerceAtLeast(1L)
      val elapsedSec = Duration.between(p0.second, now).seconds.coerceIn(0L, totalSec)
      val frac = elapsedSec.toFloat() / totalSec.toFloat()
      val exactIdx = p0.first.toFloat() + (p1.first - p0.first).toFloat() * frac
      val interpTemp = p0.third.temperatureC + (p1.third.temperatureC - p0.third.temperatureC) * frac
      return CurrentTimeChartSample(
        exactIndex = exactIdx,
        temperatureC = interpTemp,
        timeLabel = timeLabel,
      )
    }
  }
  return null
}

private fun evaluateHermiteCubicY(c0: Offset, c1: Offset, targetX: Float): Float {
  val dx = c1.x - c0.x
  if (dx <= 1e-4f) return (c0.y + c1.y) * 0.5f
  val tx = ((targetX - c0.x) / dx).coerceIn(0f, 1f)
  var lo = 0f
  var hi = 1f
  repeat(8) {
    val mid = (lo + hi) * 0.5f
    val bx = 1.5f * mid - 1.5f * mid * mid + mid * mid * mid
    if (bx < tx) lo = mid else hi = mid
  }
  val u = (lo + hi) * 0.5f
  val smoothU = 3f * u * u - 2f * u * u * u
  return c0.y + (c1.y - c0.y) * smoothU
}

private fun formatCurrentTemperatureLabel(tempC: Double): String {
  val clean = if (abs(tempC) < 0.05) 0.0 else tempC
  return if (clean > 0.0) {
    String.format(Locale.US, "+%.1f°C", clean)
  } else {
    String.format(Locale.US, "%.1f°C", clean)
  }
}

@Composable
private fun AladinMeteogramCanvas(
  points: List<AladinHourPoint>,
  toggles: WeatherMetricToggle,
  currentTimeMinuteKey: String = "",
  modifier: Modifier = Modifier,
) {
  if (points.isEmpty()) return

  val dashPalette = LocalDashPalette.current
  val weatherPalette = LocalWeatherGraphPalette.current
  val minTemp = points.minOf { it.temperatureC }
  val maxTemp = points.maxOf { it.temperatureC }
  val tempGrid = computeTemperatureGrid(minTemp, maxTemp)
  val precipGrid = computePrecipGrid(points, toggles.showRain, toggles.showSnow)
  val currentTimeSample =
    remember(points, currentTimeMinuteKey) {
      computeCurrentTimeSample(points, LocalDateTime.now())
    }
  val textMeasurer = rememberTextMeasurer()

  val isLightChart = dashPalette.isLight
  val rainHighlightColor = if (isLightChart) weatherPalette.rainBar else Color(0xFF7DD3FC)
  val rainTopColor = if (isLightChart) weatherPalette.rainBar.copy(alpha = 0.85f) else Color(0xFF38BDF8)
  val rainBottomColor = if (isLightChart) weatherPalette.tempColdBottom else Color(0xFF1E40AF)
  val snowBrightColor = if (isLightChart) weatherPalette.snowBar else Color.White
  val snowBottomColor = if (isLightChart) Color(0xFF94A3B8) else Color(0xFFBAE6FD)
  val gridLineBaseColor = if (isLightChart) dashPalette.surfaceBorder.copy(alpha = 0.72f) else Color(0xFF1E2D47)
  val axisLabelDefaultColor = if (isLightChart) dashPalette.textSecondary else Color(0xFFCBD5E1)
  val sepLineColor = if (isLightChart) dashPalette.surfaceBorder.copy(alpha = 0.85f) else Color(0xFF23324D)

  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(8.dp))
        .background(weatherPalette.chartBackground)
        .border(1.dp, dashPalette.surfaceBorder.copy(alpha = if (isLightChart) 0.85f else 0.55f), RoundedCornerShape(8.dp))
  ) {
    Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 5.dp)) {
      val n = points.size
      if (n < 2) return@Canvas

      val leftGutterPx = if (toggles.showTemperature) 31.dp.toPx() else 0f
      val rightGutterPx = 0f
      val topPad = 6.dp.toPx()
      val bottomPad = 5.dp.toPx()
      val chartLeft = leftGutterPx
      val chartRight = (size.width - rightGutterPx).coerceAtLeast(chartLeft + 10f)
      val chartWidth = (chartRight - chartLeft).coerceAtLeast(1f)
      val chartTop = topPad
      val chartBottom = (size.height - bottomPad).coerceAtLeast(chartTop + 1f)
      val chartHeight = chartBottom - chartTop

      fun tempToY(tempC: Double): Float {
        val norm = ((tempC - tempGrid.axisMinC) / (tempGrid.axisMaxC - tempGrid.axisMinC))
          .toFloat()
          .coerceIn(0f, 1f)
        return chartBottom - norm * chartHeight
      }

      // Visually keep precipitation in roughly the lower half (~45%) so heavy rain has headroom
      val precipMaxHeight = chartHeight * 0.45f
      fun precipToY(amount: Double): Float {
        val ratio = (amount / precipGrid.maxValue).coerceIn(0.0, 1.0)
        val norm = ratio.pow(0.72).toFloat()
        return chartBottom - norm * precipMaxHeight
      }

      // Freeze (< 0°C) & Hot (>= +30°C) subtle background bands + degree horizontal gridlines
      if (toggles.showTemperature) {
        if (tempGrid.axisMinC < 0.0 && tempGrid.axisMaxC >= 0.0) {
          val yZero = tempToY(0.0)
          drawRect(
            color = weatherPalette.tempColdBottom.copy(alpha = if (isLightChart) 0.08f else 0.09f),
            topLeft = Offset(chartLeft, yZero),
            size = Size(chartWidth, (chartBottom - yZero).coerceAtLeast(0f)),
          )
        }
        if (tempGrid.axisMaxC > 30.0 && tempGrid.axisMinC <= 30.0) {
          val yThirty = tempToY(30.0)
          drawRect(
            color = weatherPalette.tempHot.copy(alpha = if (isLightChart) 0.08f else 0.09f),
            topLeft = Offset(chartLeft, chartTop),
            size = Size(chartWidth, (yThirty - chartTop).coerceAtLeast(0f)),
          )
        }

        val gridDash = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
        tempGrid.ticksDeg.forEach { deg ->
          val y = tempToY(deg.toDouble())
          val isZero = deg == 0
          val isHot = deg >= 30
          val lineColor =
            when {
              isZero -> weatherPalette.tempColdBottom.copy(alpha = 0.80f)
              isHot -> weatherPalette.tempHot.copy(alpha = 0.75f)
              else -> gridLineBaseColor
            }
          val labelColor =
            when {
              isZero -> weatherPalette.tempColdBottom
              isHot -> weatherPalette.tempHot
              deg < 0 -> weatherPalette.tempColdBottom.copy(alpha = 0.90f)
              else -> axisLabelDefaultColor
            }

          drawLine(
            color = lineColor,
            start = Offset(chartLeft, y),
            end = Offset(chartRight, y),
            strokeWidth = if (isZero || isHot) 1.5.dp.toPx() else 1f,
            pathEffect = if (isZero || isHot) null else gridDash,
          )

          val degText =
            when {
              deg > 0 -> "+$deg°"
              else -> "$deg°"
            }
          val textLayout =
            textMeasurer.measure(
              text = degText,
              style =
                TextStyle(
                  fontFamily = JetBrainsMonoFamily,
                  fontSize = 8.5.sp,
                  fontWeight = if (isZero || isHot) FontWeight.Bold else FontWeight.Medium,
                  color = labelColor,
                ),
            )
          val textX = (chartLeft - textLayout.size.width - 4.dp.toPx()).coerceAtLeast(0f)
          val textY =
            (y - textLayout.size.height / 2f).coerceIn(0f, (size.height - textLayout.size.height).coerceAtLeast(0f))
          drawText(textLayout, topLeft = Offset(textX, textY))
        }
      } else {
        drawLine(
          gridLineBaseColor,
          Offset(chartLeft, chartTop + chartHeight * 0.5f),
          Offset(chartRight, chartTop + chartHeight * 0.5f),
          strokeWidth = 1f,
        )
      }

      // Day separator lines at 1/3 and 2/3 of the chart plot area
      drawLine(
        sepLineColor,
        Offset(chartLeft + chartWidth / 3f, chartTop),
        Offset(chartLeft + chartWidth / 3f, chartBottom),
        strokeWidth = 1.4f,
      )
      drawLine(
        sepLineColor,
        Offset(chartLeft + 2f * chartWidth / 3f, chartTop),
        Offset(chartLeft + 2f * chartWidth / 3f, chartBottom),
        strokeWidth = 1.4f,
      )

      val stepX = chartWidth / (n - 1).coerceAtLeast(1)
      val slotWidth = (chartWidth / n).coerceAtLeast(3.5.dp.toPx())
      val minBarHeightPx = 4.dp.toPx()

      // 1. Visual-only Rain area + columns (no numeric labels in graph)
      if (toggles.showRain) {
        val rainAreaPath = Path().apply { moveTo(chartLeft, chartBottom) }
        val rainLinePath = Path()
        var hasAnyRain = false

        points.forEachIndexed { idx, pt ->
          val x = (chartLeft + idx * stepX).coerceIn(chartLeft, chartRight)
          val y =
            if (pt.rainMm >= 0.05) {
              hasAnyRain = true
              precipToY(pt.rainMm).coerceAtMost(chartBottom - minBarHeightPx)
            } else {
              chartBottom
            }
          rainAreaPath.lineTo(x, y)
          if (idx == 0) rainLinePath.moveTo(x, y) else rainLinePath.lineTo(x, y)
        }
        rainAreaPath.lineTo(chartRight, chartBottom)
        rainAreaPath.close()

        if (hasAnyRain) {
          drawPath(
            path = rainAreaPath,
            brush =
              Brush.verticalGradient(
                colors =
                  listOf(
                    rainHighlightColor.copy(alpha = 0.56f),
                    rainTopColor.copy(alpha = 0.36f),
                    rainBottomColor.copy(alpha = 0.18f),
                  ),
                startY = chartBottom - precipMaxHeight,
                endY = chartBottom,
              ),
          )
          drawPath(
            path = rainLinePath,
            color = rainHighlightColor.copy(alpha = 0.95f),
            style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
        }

        points.forEachIndexed { idx, pt ->
          if (pt.rainMm >= 0.05) {
            val hasCoincidentSnow = toggles.showSnow && pt.snowCm >= 0.05
            val barW =
              if (hasCoincidentSnow) (slotWidth * 0.50f).coerceAtLeast(2.6.dp.toPx())
              else (slotWidth * 0.96f).coerceAtLeast(3.5.dp.toPx())
            val centerX = chartLeft + idx * stepX
            val leftX =
              if (hasCoincidentSnow) (centerX - barW).coerceIn(chartLeft, (chartRight - barW).coerceAtLeast(chartLeft))
              else (centerX - barW / 2f).coerceIn(chartLeft, (chartRight - barW).coerceAtLeast(chartLeft))
            val barTop = precipToY(pt.rainMm).coerceAtMost(chartBottom - minBarHeightPx)
            val barH = (chartBottom - barTop).coerceAtLeast(minBarHeightPx)
            val isHeavyRain = pt.rainMm >= precipGrid.maxValue * 0.45

            if (isHeavyRain) {
              val glowPad = 1.4.dp.toPx()
              drawRoundRect(
                color = rainHighlightColor.copy(alpha = 0.28f),
                topLeft =
                  Offset(
                    (leftX - glowPad).coerceAtLeast(chartLeft),
                    (barTop - glowPad).coerceAtLeast(chartTop),
                  ),
                size = Size(barW + glowPad * 2f, (barH + glowPad).coerceAtMost(chartBottom - chartTop)),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
              )
            }

            drawRoundRect(
              brush =
                Brush.verticalGradient(
                  colors = listOf(rainHighlightColor, rainTopColor, rainBottomColor),
                  startY = barTop,
                  endY = chartBottom,
                ),
              topLeft = Offset(leftX, barTop),
              size = Size(barW, barH),
              cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx()),
            )
            // Bright horizontal cap on every rain column so intensity pops cleanly
            drawLine(
              color = if (isLightChart) Color(0xFF0369A1) else Color(0xFFE0F2FE),
              start = Offset(leftX, barTop),
              end = Offset(leftX + barW, barTop),
              strokeWidth = 1.9.dp.toPx(),
            )
          }
        }
      }

      // 2. Visual-only Snow area + bright ice-white columns (no numeric labels in graph)
      if (toggles.showSnow) {
        val snowAreaPath = Path().apply { moveTo(chartLeft, chartBottom) }
        val snowLinePath = Path()
        var hasAnySnow = false

        points.forEachIndexed { idx, pt ->
          val x = (chartLeft + idx * stepX).coerceIn(chartLeft, chartRight)
          val y =
            if (pt.snowCm >= 0.05) {
              hasAnySnow = true
              precipToY(pt.snowCm).coerceAtMost(chartBottom - minBarHeightPx)
            } else {
              chartBottom
            }
          snowAreaPath.lineTo(x, y)
          if (idx == 0) snowLinePath.moveTo(x, y) else snowLinePath.lineTo(x, y)
        }
        snowAreaPath.lineTo(chartRight, chartBottom)
        snowAreaPath.close()

        if (hasAnySnow) {
          drawPath(
            path = snowAreaPath,
            brush =
              Brush.verticalGradient(
                colors = listOf(snowBrightColor.copy(alpha = 0.44f), snowBottomColor.copy(alpha = 0.14f)),
                startY = chartBottom - precipMaxHeight,
                endY = chartBottom,
              ),
          )
          drawPath(
            path = snowLinePath,
            color = snowBrightColor.copy(alpha = 0.95f),
            style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
        }

        points.forEachIndexed { idx, pt ->
          if (pt.snowCm >= 0.05) {
            val hasCoincidentRain = toggles.showRain && pt.rainMm >= 0.05
            val barW =
              if (hasCoincidentRain) (slotWidth * 0.50f).coerceAtLeast(2.6.dp.toPx())
              else (slotWidth * 0.94f).coerceAtLeast(3.5.dp.toPx())
            val centerX = chartLeft + idx * stepX
            val leftX =
              if (hasCoincidentRain) centerX.coerceIn(chartLeft, (chartRight - barW).coerceAtLeast(chartLeft))
              else (centerX - barW / 2f).coerceIn(chartLeft, (chartRight - barW).coerceAtLeast(chartLeft))
            val barTop = precipToY(pt.snowCm).coerceAtMost(chartBottom - minBarHeightPx)
            val barH = (chartBottom - barTop).coerceAtLeast(minBarHeightPx)

            drawRoundRect(
              brush =
                Brush.verticalGradient(
                  colors = listOf(snowBrightColor, snowBottomColor),
                  startY = barTop,
                  endY = chartBottom,
                ),
              topLeft = Offset(leftX, barTop),
              size = Size(barW, barH),
              cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx()),
            )
            drawRoundRect(
              color = if (isLightChart) dashPalette.textSecondary else Color.White,
              topLeft = Offset(leftX, barTop),
              size = Size(barW, barH),
              cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx()),
              style = Stroke(width = 1.1.dp.toPx()),
            )
          }
        }
      }

      // 3. Atmospheric Pressure curve (dashed violet)
      val pressureCoords =
        if (toggles.showPressure) {
          val minP = points.minOf { it.pressureHpa } - 2.0
          val maxP = (points.maxOf { it.pressureHpa } + 2.0).coerceAtLeast(minP + 6.0)
          points.mapIndexed { idx, pt ->
            val x = chartLeft + idx * stepX
            val norm = ((pt.pressureHpa - minP) / (maxP - minP)).toFloat()
            val y = chartBottom - chartHeight * 0.1f - norm * (chartHeight * 0.75f)
            Offset(x, y)
          }
        } else {
          emptyList()
        }
      if (pressureCoords.isNotEmpty()) {
        val pPath = Path()
        pressureCoords.forEachIndexed { idx, pt ->
          if (idx == 0) pPath.moveTo(pt.x, pt.y) else pPath.lineTo(pt.x, pt.y)
        }
        drawPath(
          path = pPath,
          color = weatherPalette.pressureLine.copy(alpha = 0.85f),
          style =
            Stroke(
              width = 1.8.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
            ),
        )
      }

      // 4. Bold Temperature smooth line mapped accurately onto degree gridlines
      val tempCoords =
        points.mapIndexed { idx, pt ->
          Offset(chartLeft + idx * stepX, tempToY(pt.temperatureC))
        }
      if (toggles.showTemperature) {
        val tPath = Path()
        tempCoords.forEachIndexed { idx, pt ->
          if (idx == 0) {
            tPath.moveTo(pt.x, pt.y)
          } else {
            val prev = tempCoords[idx - 1]
            val midX = (prev.x + pt.x) / 2f
            tPath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
          }
        }
        // Contrast casing so thick temperature line stays crisp over bars
        drawPath(
          path = tPath,
          color = if (isLightChart) dashPalette.surface.copy(alpha = 0.90f) else Color.Black.copy(alpha = 0.62f),
          style = Stroke(width = 5.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawPath(
          path = tPath,
          brush =
            buildTemperatureCurveBrush(
              minTempC = minTemp,
              maxTempC = maxTemp,
              yZero = tempToY(0.0),
              chartTop = chartTop,
              chartBottom = chartBottom,
              weatherPalette = weatherPalette,
            ),
          style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
      }

      // 5. Full-height Current Time vertical line + non-overlapping current temperature pill
      if (currentTimeSample != null) {
        val nowX = (chartLeft + currentTimeSample.exactIndex * stepX).coerceIn(chartLeft, chartRight)
        val nowLineColor = if (isLightChart) dashPalette.accentBright else Color(0xFFFEF08A)

        // Contrast casing behind vertical line
        drawLine(
          color = if (isLightChart) dashPalette.surface.copy(alpha = 0.90f) else Color.Black.copy(alpha = 0.68f),
          start = Offset(nowX, chartTop),
          end = Offset(nowX, chartBottom),
          strokeWidth = 3.2.dp.toPx(),
        )
        // Full-height current-time line
        drawLine(
          color = nowLineColor.copy(alpha = 0.94f),
          start = Offset(nowX, chartTop),
          end = Offset(nowX, chartBottom),
          strokeWidth = 1.5.dp.toPx(),
        )

        if (toggles.showTemperature) {
          val i0 = floor(currentTimeSample.exactIndex).toInt().coerceIn(0, n - 1)
          val i1 = ceil(currentTimeSample.exactIndex).toInt().coerceIn(0, n - 1)
          val curveY =
            if (i0 == i1) tempCoords[i0].y
            else evaluateHermiteCubicY(tempCoords[i0], tempCoords[i1], nowX)

          val dotColor =
            when {
              currentTimeSample.temperatureC < 0.0 -> weatherPalette.tempColdBottom
              currentTimeSample.temperatureC >= 30.0 -> weatherPalette.tempHot
              else -> weatherPalette.tempWarm
            }

          // Ringed anchor dot strictly on the curve
          drawCircle(
            color = dotColor.copy(alpha = 0.30f),
            radius = 7.dp.toPx(),
            center = Offset(nowX, curveY),
          )
          drawCircle(
            color = if (isLightChart) dashPalette.surface else Color(0xFF060B14),
            radius = 4.6.dp.toPx(),
            center = Offset(nowX, curveY),
          )
          drawCircle(
            color = dotColor,
            radius = 3.2.dp.toPx(),
            center = Offset(nowX, curveY),
          )
          drawCircle(
            color = Color.White,
            radius = 1.2.dp.toPx(),
            center = Offset(nowX, curveY),
          )

          // Current temperature callout pill placed beside the line and strictly clear of all curves
          val tempLabel = formatCurrentTemperatureLabel(currentTimeSample.temperatureC)
          val tempLayout =
            textMeasurer.measure(
              text = tempLabel,
              style =
                TextStyle(
                  fontFamily = JetBrainsMonoFamily,
                  fontSize = 9.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = dotColor,
                ),
            )
          val pillPadH = 4.5.dp.toPx()
          val pillPadV = 2.dp.toPx()
          val pillW = tempLayout.size.width + pillPadH * 2f
          val pillH = tempLayout.size.height + pillPadV * 2f
          val edgeMargin = 2.dp.toPx()
          val gapFromLine = 6.dp.toPx()
          val minYBound = chartTop + edgeMargin
          val maxYBound = (chartBottom - pillH - edgeMargin).coerceAtLeast(minYBound)
          val minXBound = chartLeft + edgeMargin
          val maxXBound = (chartRight - pillW - edgeMargin).coerceAtLeast(minXBound)

          val candidateXs = buildList {
            val rightX = nowX + gapFromLine
            if (rightX <= maxXBound) add(rightX)
            val leftX = nowX - gapFromLine - pillW
            if (leftX >= minXBound) add(leftX)
            if (isEmpty()) add(rightX.coerceIn(minXBound, maxXBound))
          }

          val minCurveClearancePx = 7.dp.toPx()
          val xPadPx = 4.dp.toPx()

          fun curveClearanceForRect(rx: Float, ry: Float): Float {
            var minDist = Float.MAX_VALUE
            val checkCurve: (List<Offset>) -> Unit = { coordsList ->
              for (idx in coordsList.indices) {
                val p = coordsList[idx]
                if (p.x in (rx - xPadPx)..(rx + pillW + xPadPx)) {
                  val dist =
                    when {
                      p.y < ry -> ry - p.y
                      p.y > ry + pillH -> p.y - (ry + pillH)
                      else -> -minOf(p.y - ry, ry + pillH - p.y)
                    }
                  if (dist < minDist) minDist = dist
                }
                if (idx + 1 < coordsList.size) {
                  val pNext = coordsList[idx + 1]
                  val midX = (p.x + pNext.x) * 0.5f
                  val midY = (p.y + pNext.y) * 0.5f
                  if (midX in (rx - xPadPx)..(rx + pillW + xPadPx)) {
                    val dist =
                      when {
                        midY < ry -> ry - midY
                        midY > ry + pillH -> midY - (ry + pillH)
                        else -> -minOf(midY - ry, ry + pillH - midY)
                      }
                    if (dist < minDist) minDist = dist
                  }
                }
              }
            }
            checkCurve(tempCoords)
            if (pressureCoords.isNotEmpty()) checkCurve(pressureCoords)
            return minDist
          }

          fun overlapsTopRightLegend(rx: Float, ry: Float): Boolean =
            (rx + pillW > chartRight - 135.dp.toPx()) && (ry < chartTop + 22.dp.toPx())

          val candidateYs =
            listOf(
              curveY - pillH - 9.dp.toPx(),
              curveY + 9.dp.toPx(),
              curveY - pillH - 18.dp.toPx(),
              curveY + 18.dp.toPx(),
              curveY - pillH - 28.dp.toPx(),
              curveY + 28.dp.toPx(),
              minYBound,
              maxYBound,
            ).map { it.coerceIn(minYBound, maxYBound) }.distinct()

          data class PillCandidate(val x: Float, val y: Float, val clearance: Float, val distFromCurveY: Float)

          val allCandidates =
            candidateXs.flatMap { cx ->
              candidateYs.map { cy ->
                val rawClearance = curveClearanceForRect(cx, cy)
                val adjustedClearance = if (overlapsTopRightLegend(cx, cy)) -100f else rawClearance
                PillCandidate(
                  x = cx,
                  y = cy,
                  clearance = adjustedClearance,
                  distFromCurveY = abs((cy + pillH * 0.5f) - curveY),
                )
              }
            }

          val bestPill =
            allCandidates
              .filter { it.clearance >= minCurveClearancePx }
              .minByOrNull { it.distFromCurveY }
              ?: allCandidates.maxByOrNull { it.clearance }
              ?: PillCandidate(candidateXs.first(), minYBound, 0f, 0f)

          drawRoundRect(
            color = if (isLightChart) dashPalette.surface.copy(alpha = 0.96f) else Color(0xFF060D1A).copy(alpha = 0.94f),
            topLeft = Offset(bestPill.x, bestPill.y),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
          )
          drawRoundRect(
            color = dotColor.copy(alpha = 0.88f),
            topLeft = Offset(bestPill.x, bestPill.y),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = Stroke(width = 1.1.dp.toPx()),
          )
          drawText(tempLayout, topLeft = Offset(bestPill.x + pillPadH, bestPill.y + pillPadV))
        }
      }
    }

    // Compact legend pill tucked cleanly in top-right corner inside the plot area
    if (toggles.showTemperature || toggles.showRain || toggles.showSnow || toggles.showPressure) {
      MetricLegendRow(
        toggles = toggles,
        modifier =
          Modifier.align(Alignment.TopEnd)
            .padding(top = 4.dp, end = 4.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(weatherPalette.chartBackground.copy(alpha = 0.82f))
            .padding(horizontal = 5.dp, vertical = 2.dp),
      )
    }
  }
}

private fun wmoWeatherIcon(
  code: Int,
  weatherPalette: WeatherGraphPalette,
  cloudColor: Color,
  isLightSurface: Boolean,
): Pair<ImageVector, Color> =
  when (code) {
    0, 1 -> Icons.Rounded.WbSunny to if (isLightSurface) Color(0xFFD97706) else weatherPalette.tempWarm
    2, 3, 45, 48 -> Icons.Rounded.Cloud to cloudColor
    in 51..67, in 80..82 -> Icons.Rounded.WaterDrop to if (isLightSurface) Color(0xFF0369A1) else weatherPalette.rainBar
    in 71..77, 85, 86 -> Icons.Rounded.AcUnit to if (isLightSurface) Color(0xFF0284C7) else weatherPalette.snowBar
    in 95..99 -> Icons.Rounded.Thunderstorm to if (isLightSurface) Color(0xFFB91C1C) else weatherPalette.tempHot
    else -> Icons.Rounded.Cloud to cloudColor
  }
