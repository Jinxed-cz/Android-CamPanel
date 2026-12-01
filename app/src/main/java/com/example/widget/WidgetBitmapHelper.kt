package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Shader
import androidx.core.content.ContextCompat
import com.example.R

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
        color = Color.argb(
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
}
