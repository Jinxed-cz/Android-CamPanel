package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.WidgetThemeMode

data class WidgetThemePalette(
  val isLight: Boolean,
  val cardBgRes: Int,
  val innerCardBgRes: Int,
  val btnElevatedRes: Int,
  val btnAccentRes: Int,
  val btnStopRes: Int,
  val badgeAutoBgRes: Int,
  val btnDndActiveRes: Int,
  val btnSilentActiveRes: Int,
  val contactActiveBgRes: Int,
  val textPrimary: Int,
  val textSecondary: Int,
  val textMuted: Int,
  val accentColorInt: Int,
  val onAccentTextColorInt: Int,
  val successColorInt: Int,
  val warningColorInt: Int,
  val dangerColorInt: Int,
  val infoColorInt: Int,
  val dialTrackColorInt: Int,
  val dialSurfaceColorInt: Int,
) {
  companion object {
    fun resolve(mode: WidgetThemeMode): WidgetThemePalette =
      when (mode) {
        WidgetThemeMode.LIGHT_WHITE ->
          WidgetThemePalette(
            isLight = true,
            cardBgRes = R.drawable.widget_card_bg_white,
            innerCardBgRes = R.drawable.widget_inner_card_bg_white,
            btnElevatedRes = R.drawable.widget_btn_elevated_white,
            btnAccentRes = R.drawable.widget_btn_accent_white,
            btnStopRes = R.drawable.widget_btn_stop_light,
            badgeAutoBgRes = R.drawable.widget_badge_auto_bg_light,
            btnDndActiveRes = R.drawable.widget_btn_dnd_active_light,
            btnSilentActiveRes = R.drawable.widget_btn_silent_active_light,
            contactActiveBgRes = R.drawable.widget_contact_active_bg_white,
            textPrimary = 0xFF1F1711.toInt(),
            textSecondary = 0xFF53453A.toInt(),
            textMuted = 0xFF7B6B5E.toInt(),
            accentColorInt = 0xFFA47148.toInt(),
            onAccentTextColorInt = 0xFFFFFFFF.toInt(),
            successColorInt = 0xFF047857.toInt(),
            warningColorInt = 0xFFB45309.toInt(),
            dangerColorInt = 0xFFB91C1C.toInt(),
            infoColorInt = 0xFF0369A1.toInt(),
            dialTrackColorInt = 0xFFD9DEE5.toInt(),
            dialSurfaceColorInt = 0xFFFFFFFF.toInt(),
          )

        WidgetThemeMode.LIGHT_BEIGE ->
          WidgetThemePalette(
            isLight = true,
            cardBgRes = R.drawable.widget_card_bg_light,
            innerCardBgRes = R.drawable.widget_inner_card_bg_light,
            btnElevatedRes = R.drawable.widget_btn_elevated_light,
            btnAccentRes = R.drawable.widget_btn_accent_light,
            btnStopRes = R.drawable.widget_btn_stop_light,
            badgeAutoBgRes = R.drawable.widget_badge_auto_bg_light,
            btnDndActiveRes = R.drawable.widget_btn_dnd_active_light,
            btnSilentActiveRes = R.drawable.widget_btn_silent_active_light,
            contactActiveBgRes = R.drawable.widget_contact_active_bg_light,
            textPrimary = 0xFF221811.toInt(),
            textSecondary = 0xFF544234.toInt(),
            textMuted = 0xFF7D6957.toInt(),
            accentColorInt = 0xFF8B5E34.toInt(),
            onAccentTextColorInt = 0xFFFFFFFF.toInt(),
            successColorInt = 0xFF047857.toInt(),
            warningColorInt = 0xFFB45309.toInt(),
            dangerColorInt = 0xFFB91C1C.toInt(),
            infoColorInt = 0xFF0369A1.toInt(),
            dialTrackColorInt = 0xFFD8C6B0.toInt(),
            dialSurfaceColorInt = 0xFFFAF3EA.toInt(),
          )

        WidgetThemeMode.LIGHT_BROWN ->
          WidgetThemePalette(
            isLight = true,
            cardBgRes = R.drawable.widget_card_bg_brown,
            innerCardBgRes = R.drawable.widget_inner_card_bg_brown,
            btnElevatedRes = R.drawable.widget_btn_elevated_brown,
            btnAccentRes = R.drawable.widget_btn_accent_brown,
            btnStopRes = R.drawable.widget_btn_stop_light,
            badgeAutoBgRes = R.drawable.widget_badge_auto_bg_light,
            btnDndActiveRes = R.drawable.widget_btn_dnd_active_light,
            btnSilentActiveRes = R.drawable.widget_btn_silent_active_light,
            contactActiveBgRes = R.drawable.widget_contact_active_bg_brown,
            textPrimary = 0xFF1C1008.toInt(),
            textSecondary = 0xFF47301E.toInt(),
            textMuted = 0xFF6B503B.toInt(),
            accentColorInt = 0xFF5B3618.toInt(),
            onAccentTextColorInt = 0xFFFFFFFF.toInt(),
            successColorInt = 0xFF046C4E.toInt(),
            warningColorInt = 0xFF9A3412.toInt(),
            dangerColorInt = 0xFFB91C1C.toInt(),
            infoColorInt = 0xFF075985.toInt(),
            dialTrackColorInt = 0xFFC5A888.toInt(),
            dialSurfaceColorInt = 0xFFF3E7D9.toInt(),
          )

        WidgetThemeMode.DARK,
        WidgetThemeMode.FOLLOW_APP ->
          WidgetThemePalette(
            isLight = false,
            cardBgRes = R.drawable.widget_card_bg,
            innerCardBgRes = R.drawable.widget_inner_card_bg,
            btnElevatedRes = R.drawable.widget_btn_elevated,
            btnAccentRes = R.drawable.widget_btn_accent,
            btnStopRes = R.drawable.widget_btn_stop,
            badgeAutoBgRes = R.drawable.widget_badge_auto_bg,
            btnDndActiveRes = R.drawable.widget_btn_dnd_active,
            btnSilentActiveRes = R.drawable.widget_btn_silent_active,
            contactActiveBgRes = R.drawable.widget_contact_active_bg,
            textPrimary = 0xFFF8FAFC.toInt(),
            textSecondary = 0xFF94A3B8.toInt(),
            textMuted = 0xFF64748B.toInt(),
            accentColorInt = 0xFF38BDF8.toInt(),
            onAccentTextColorInt = 0xFFFFFFFF.toInt(),
            successColorInt = 0xFF10B981.toInt(),
            warningColorInt = 0xFFF59E0B.toInt(),
            dangerColorInt = 0xFFEF4444.toInt(),
            infoColorInt = 0xFF3B82F6.toInt(),
            dialTrackColorInt = 0xFF23324D.toInt(),
            dialSurfaceColorInt = 0xFF0F172A.toInt(),
          )
      }

    fun resolve(isLight: Boolean): WidgetThemePalette =
      resolve(if (isLight) WidgetThemeMode.LIGHT_BEIGE else WidgetThemeMode.DARK)
  }
}

/**
 * Bitmap drawing helpers for CamPanel's Home Screen AppWidgets.
 */
object WidgetBitmapHelper {

  fun renderRadioBadgeBitmap(
    context: Context,
    accentColorInt: Int,
    sizePx: Int = 96,
  ): Bitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = sizePx / 2f
    val cy = sizePx / 2f
    val radius = sizePx * 0.46f

    val fillPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color =
          Color.argb(
            62,
            Color.red(accentColorInt),
            Color.green(accentColorInt),
            Color.blue(accentColorInt),
          )
      }
    canvas.drawCircle(cx, cy, radius, fillPaint)

    val strokePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = sizePx * 0.045f
        color = accentColorInt
      }
    canvas.drawCircle(cx, cy, radius, strokePaint)

    ContextCompat.getDrawable(context, R.drawable.ic_widget_radio)?.mutate()?.let { drawable ->
      val pad = (sizePx * 0.24f).toInt()
      drawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
      drawable.colorFilter = PorterDuffColorFilter(accentColorInt, PorterDuff.Mode.SRC_IN)
      drawable.draw(canvas)
    }
    return bmp
  }

  fun renderTopCardTintBitmap(accentColorInt: Int): Bitmap {
    val w = 8
    val h = 48
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val topColor =
      Color.argb(
        58,
        Color.red(accentColorInt),
        Color.green(accentColorInt),
        Color.blue(accentColorInt),
      )
    val paint =
      Paint().apply {
        shader =
          LinearGradient(
            0f,
            0f,
            0f,
            h.toFloat(),
            topColor,
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP,
          )
      }
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    return bmp
  }

  fun renderVolumeBarBitmap(
    percent: Int,
    isLight: Boolean,
    fillColorInt: Int,
  ): Bitmap {
    val w = 240
    val h = 8
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val radius = h / 2f
    val trackPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = if (isLight) 0xFFD9C7B2.toInt() else 0xFF16213A.toInt()
      }
    canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, trackPaint)

    val clamped = percent.coerceIn(0, 100)
    if (clamped > 0) {
      val fillWidth = (w * (clamped / 100f)).coerceAtLeast(h.toFloat())
      val fillPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          color = fillColorInt
        }
      canvas.drawRoundRect(RectF(0f, 0f, fillWidth, h.toFloat()), radius, radius, fillPaint)
    }
    return bmp
  }

  fun renderTintedVectorBitmap(
    context: Context,
    drawableRes: Int,
    tintColorInt: Int,
    sizePx: Int = 44,
  ): Bitmap {
    val safeSize = sizePx.coerceIn(16, 128)
    val bmp = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    ContextCompat.getDrawable(context, drawableRes)?.mutate()?.let { drawable ->
      drawable.setBounds(0, 0, safeSize, safeSize)
      drawable.colorFilter = PorterDuffColorFilter(tintColorInt, PorterDuff.Mode.SRC_IN)
      drawable.draw(canvas)
    }
    return bmp
  }
}
