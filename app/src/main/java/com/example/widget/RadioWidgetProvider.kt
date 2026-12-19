package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.data.RadioPlaybackService
import com.example.data.RadioPlayerController
import com.example.data.SettingsRepository
import com.example.model.ActiveRadioStation
import com.example.model.RadioStation
import com.example.model.RadioUiState
import com.example.model.WidgetThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Home Screen Widget mirroring CamPanel's OnlineRadioPanel card:
 * - Top clickable station card with accent color badge, BT/speaker volume %, and status
 * - Thin accent volume progress bar
 * - Bottom row with Volume -, Play/Stop toggle, and Volume + controls
 */
class RadioWidgetProvider : AppWidgetProvider() {

  companion object {
    const val ACTION_VOL_UP = "com.example.widget.RADIO_VOL_UP"
    const val ACTION_VOL_DOWN = "com.example.widget.RADIO_VOL_DOWN"
    const val ACTION_REFRESH = "com.example.widget.RADIO_REFRESH"

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun pushStateSnapshot(context: Context, state: RadioUiState) {
      val appContext = context.applicationContext
      syncScope.launch {
        val mgr = AppWidgetManager.getInstance(appContext) ?: return@launch
        val ids = mgr.getAppWidgetIds(ComponentName(appContext, RadioWidgetProvider::class.java))
        if (ids.isEmpty()) return@launch

        val repo = SettingsRepository(appContext)
        val appearance = runCatching { repo.appearanceSettingsFlow.first() }.getOrNull()
        val effectiveThemeMode =
          appearance?.widgetThemeMode?.resolveEffectiveMode(appearance.appColorSchemePreset)
            ?: WidgetThemeMode.DARK

        val views = buildRemoteViews(appContext, state, effectiveThemeMode)
        ids.forEach { widgetId ->
          mgr.updateAppWidget(widgetId, views)
        }
      }
    }

    fun requestSyncFromRepository(context: Context) {
      val appContext = context.applicationContext
      syncScope.launch {
        syncWidgetsDirectFromRepository(appContext)
      }
    }

    private suspend fun syncWidgetsDirectFromRepository(appContext: Context) {
      val mgr = AppWidgetManager.getInstance(appContext) ?: return
      val ids = mgr.getAppWidgetIds(ComponentName(appContext, RadioWidgetProvider::class.java))
      if (ids.isEmpty()) return

      val repo = SettingsRepository(appContext)
      val savedId = runCatching { repo.selectedRadioIdFlow.first() }.getOrDefault(RadioStation.KISS.id)
      val favs = runCatching { repo.favoriteRadiosFlow.first() }.getOrDefault(emptyList())
      val appearance = runCatching { repo.appearanceSettingsFlow.first() }.getOrNull()
      val effectiveThemeMode =
        appearance?.widgetThemeMode?.resolveEffectiveMode(appearance.appColorSchemePreset)
          ?: WidgetThemeMode.DARK

      val resolved = ActiveRadioStation.resolveSavedStation(savedId, favs)
      val state =
        runCatching {
          withContext(Dispatchers.Main.immediate) {
            val controller = RadioPlayerController.getInstance(appContext)
            if (controller.state.value.activeStation.id != resolved.id) {
              controller.setSelectedActiveStation(resolved, RadioStation.fromId(resolved.id))
            }
            controller.state.value
          }
        }.getOrElse {
          RadioUiState(
            selectedStation = RadioStation.fromId(resolved.id),
            activeStation = resolved,
          )
        }

      val views = buildRemoteViews(appContext, state, effectiveThemeMode)
      ids.forEach { widgetId ->
        runCatching { mgr.updateAppWidget(widgetId, views) }
      }
    }

    internal fun buildRemoteViews(
      context: Context,
      state: RadioUiState,
      themeMode: WidgetThemeMode,
    ): RemoteViews {
      val palette = WidgetThemePalette.resolve(themeMode)
      val views = RemoteViews(context.packageName, R.layout.widget_online_radio)
      val station = state.activeStation
      val accentColor = (station.accentColorHex and 0xFFFFFFFFL).toInt()
      val isActive = state.isPlaying || state.isBuffering

      views.setInt(R.id.widget_radio_root, "setBackgroundResource", palette.cardBgRes)
      views.setInt(R.id.widget_radio_station_box, "setBackgroundResource", palette.innerCardBgRes)
      views.setInt(R.id.widget_radio_vol_down, "setBackgroundResource", palette.btnElevatedRes)
      views.setInt(R.id.widget_radio_vol_up, "setBackgroundResource", palette.btnElevatedRes)
      views.setImageViewBitmap(
        R.id.widget_radio_vol_down_icon,
        WidgetBitmapHelper.renderTintedVectorBitmap(
          context,
          R.drawable.ic_widget_minus,
          palette.textPrimary,
          sizePx = 40,
        ),
      )
      views.setImageViewBitmap(
        R.id.widget_radio_vol_up_icon,
        WidgetBitmapHelper.renderTintedVectorBitmap(
          context,
          R.drawable.ic_widget_plus,
          palette.textPrimary,
          sizePx = 40,
        ),
      )

      // Top station card tint + circular icon badge
      views.setImageViewBitmap(
        R.id.widget_radio_card_tint,
        WidgetBitmapHelper.renderTopCardTintBitmap(accentColor),
      )
      views.setImageViewBitmap(
        R.id.widget_radio_badge,
        WidgetBitmapHelper.renderRadioBadgeBitmap(context, accentColor, 96),
      )

      // Output badge (BT vs speaker %)
      views.setImageViewBitmap(
        R.id.widget_radio_output_icon,
        WidgetBitmapHelper.renderTintedVectorBitmap(
          context,
          if (state.isBluetoothConnected) R.drawable.ic_widget_bluetooth else R.drawable.ic_widget_volume,
          if (state.isBluetoothConnected) palette.infoColorInt else palette.textSecondary,
          sizePx = 32,
        ),
      )
      views.setTextViewText(
        R.id.widget_radio_output_text,
        if (state.isBluetoothConnected) "BT" else "${state.volumePercent}%",
      )
      views.setTextColor(
        R.id.widget_radio_output_text,
        if (state.isBluetoothConnected) palette.infoColorInt else palette.textSecondary,
      )

      // Station title & status text
      views.setTextViewText(R.id.widget_radio_station_name, station.displayName)
      views.setTextColor(R.id.widget_radio_station_name, palette.textPrimary)
      val statusText =
        when {
          state.errorMessage != null -> state.errorMessage
          state.isBuffering -> "Připojuji..."
          state.isPlaying -> "Hraje · ${state.outputDeviceName}"
          else -> "Klikni pro stanici"
        }
      val statusColor =
        when {
          state.errorMessage != null -> palette.dangerColorInt
          state.isPlaying -> palette.successColorInt
          else -> palette.textMuted
        }
      views.setTextViewText(R.id.widget_radio_status_text, statusText)
      views.setTextColor(R.id.widget_radio_status_text, statusColor)

      // Volume progress bar bitmap
      views.setImageViewBitmap(
        R.id.widget_radio_volume_bar,
        WidgetBitmapHelper.renderVolumeBarBitmap(
          percent = state.volumePercent,
          isLight = palette.isLight,
          fillColorInt = palette.accentColorInt,
        ),
      )

      // Play / Stop button look & buffering spinner
      views.setInt(
        R.id.widget_radio_play_stop,
        "setBackgroundResource",
        if (isActive) palette.btnStopRes else palette.btnAccentRes,
      )
      if (state.isBuffering) {
        views.setViewVisibility(R.id.widget_radio_play_stop_icon, View.GONE)
        views.setViewVisibility(R.id.widget_radio_buffering_spinner, View.VISIBLE)
      } else {
        views.setViewVisibility(R.id.widget_radio_buffering_spinner, View.GONE)
        views.setViewVisibility(R.id.widget_radio_play_stop_icon, View.VISIBLE)
        views.setImageViewBitmap(
          R.id.widget_radio_play_stop_icon,
          WidgetBitmapHelper.renderTintedVectorBitmap(
            context,
            if (isActive) R.drawable.ic_widget_stop else R.drawable.ic_widget_play,
            palette.onAccentTextColorInt,
            sizePx = 48,
          ),
        )
      }

      val pFlags =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
          PendingIntent.FLAG_UPDATE_CURRENT
        }

      // Station box -> Station Picker dialog activity
      val pickerIntent =
        Intent(context, RadioWidgetStationPickerActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
      views.setOnClickPendingIntent(
        R.id.widget_radio_station_box,
        PendingIntent.getActivity(context, 201, pickerIntent, pFlags),
      )

      // Play / Stop -> Foreground Service (on API 26+, getForegroundService is exempted on widget tap)
      val playStopIntent =
        Intent(context, RadioPlaybackService::class.java).apply {
          action = if (isActive) RadioPlaybackService.ACTION_STOP else RadioPlaybackService.ACTION_PLAY_STOP
        }
      val playStopPending =
        if (!isActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          PendingIntent.getForegroundService(context, 202, playStopIntent, pFlags)
        } else {
          PendingIntent.getService(context, 202, playStopIntent, pFlags)
        }
      views.setOnClickPendingIntent(R.id.widget_radio_play_stop, playStopPending)

      // Volume - / + -> Broadcast handled directly via AudioManager
      val volDownIntent = Intent(context, RadioWidgetProvider::class.java).apply { action = ACTION_VOL_DOWN }
      views.setOnClickPendingIntent(
        R.id.widget_radio_vol_down,
        PendingIntent.getBroadcast(context, 203, volDownIntent, pFlags),
      )

      val volUpIntent = Intent(context, RadioWidgetProvider::class.java).apply { action = ACTION_VOL_UP }
      views.setOnClickPendingIntent(
        R.id.widget_radio_vol_up,
        PendingIntent.getBroadcast(context, 204, volUpIntent, pFlags),
      )

      return views
    }
  }

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    super.onUpdate(context, appWidgetManager, appWidgetIds)
    runCatching {
      val fallback = buildRemoteViews(context, RadioUiState(), WidgetThemeMode.DARK)
      appWidgetIds.forEach { widgetId ->
        appWidgetManager.updateAppWidget(widgetId, fallback)
      }
    }
    val pending = goAsync()
    val appContext = context.applicationContext
    syncScope.launch {
      try {
        syncWidgetsDirectFromRepository(appContext)
      } finally {
        pending.finish()
      }
    }
  }

  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)
    when (intent.action) {
      ACTION_VOL_UP -> {
        val controller = RadioPlayerController.getInstance(context)
        controller.increaseVolume()
        pushStateSnapshot(context, controller.state.value)
      }
      ACTION_VOL_DOWN -> {
        val controller = RadioPlayerController.getInstance(context)
        controller.decreaseVolume()
        pushStateSnapshot(context, controller.state.value)
      }
      ACTION_REFRESH -> requestSyncFromRepository(context)
    }
  }
}
