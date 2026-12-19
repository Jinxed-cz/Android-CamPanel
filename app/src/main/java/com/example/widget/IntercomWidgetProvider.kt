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
import com.example.MainActivity
import com.example.R
import com.example.data.SettingsRepository
import com.example.model.AppLanguage
import com.example.model.IntercomDndMath
import com.example.model.IntercomPeerLiveStatus
import com.example.model.IntercomSettings
import com.example.model.WidgetThemeMode
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Home Screen Widget mirroring CamPanel's IntercomPanel:
 * - Header ("Interkom", AUTO answer indicator, refresh button)
 * - Paired intercom contact buttons (up to 4) with live green (active) / red (offline or DND) dots;
 *   tapping a contact opens CamPanel and initiates the video intercom call directly
 * - Bottom buttons: Do Not Disturb toggle (showing remaining countdown or ∞) and Silent Mode toggle
 */
class IntercomWidgetProvider : AppWidgetProvider() {

  companion object {
    const val ACTION_TOGGLE_DND = "com.example.widget.INTERCOM_TOGGLE_DND"
    const val ACTION_TOGGLE_SILENT = "com.example.widget.INTERCOM_TOGGLE_SILENT"
    const val ACTION_REFRESH = "com.example.widget.INTERCOM_REFRESH"
    const val EXTRA_CALL_INTERCOM_DEVICE_ID = "extra_call_intercom_device_id"

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cachedPeerStatuses = ConcurrentHashMap<String, IntercomPeerLiveStatus>()

    fun pushStateSnapshot(
      context: Context,
      settings: IntercomSettings,
      peerStatuses: Map<String, IntercomPeerLiveStatus>,
      language: AppLanguage = AppLanguage.CS,
    ) {
      cachedPeerStatuses.clear()
      cachedPeerStatuses.putAll(peerStatuses)

      val appContext = context.applicationContext
      val snapshotStatuses = cachedPeerStatuses.toMap()
      syncScope.launch {
        val mgr = AppWidgetManager.getInstance(appContext) ?: return@launch
        val ids = mgr.getAppWidgetIds(ComponentName(appContext, IntercomWidgetProvider::class.java))
        if (ids.isEmpty()) return@launch

        val repo = SettingsRepository(appContext)
        val appearance = runCatching { repo.appearanceSettingsFlow.first() }.getOrNull()
        val effectiveThemeMode =
          appearance?.widgetThemeMode?.resolveEffectiveMode(appearance.appColorSchemePreset)
            ?: WidgetThemeMode.DARK

        val views = buildRemoteViews(appContext, settings, snapshotStatuses, language, effectiveThemeMode)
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
      val ids = mgr.getAppWidgetIds(ComponentName(appContext, IntercomWidgetProvider::class.java))
      if (ids.isEmpty()) return

      val repo = SettingsRepository(appContext)
      val settings = runCatching { repo.intercomSettingsFlow.first() }.getOrDefault(IntercomSettings())
      val lang = runCatching { repo.appLanguageFlow.first() }.getOrDefault(AppLanguage.CS)
      val appearance = runCatching { repo.appearanceSettingsFlow.first() }.getOrNull()
      val effectiveThemeMode =
        appearance?.widgetThemeMode?.resolveEffectiveMode(appearance.appColorSchemePreset)
          ?: WidgetThemeMode.DARK
      val views = buildRemoteViews(appContext, settings, cachedPeerStatuses, lang, effectiveThemeMode)
      ids.forEach { widgetId ->
        runCatching { mgr.updateAppWidget(widgetId, views) }
      }
    }

    internal fun buildRemoteViews(
      context: Context,
      settings: IntercomSettings,
      peerStatuses: Map<String, IntercomPeerLiveStatus>,
      language: AppLanguage,
      themeMode: WidgetThemeMode,
    ): RemoteViews {
      val palette = WidgetThemePalette.resolve(themeMode)
      val snapshot =
        IntercomWidgetHelper.buildUiSnapshot(
          settings = settings,
          peerStatuses = peerStatuses,
          language = language,
        )
      val views = RemoteViews(context.packageName, R.layout.widget_intercom)

      views.setInt(R.id.widget_ic_root, "setBackgroundResource", palette.cardBgRes)
      views.setInt(R.id.widget_ic_empty_box, "setBackgroundResource", palette.innerCardBgRes)
      views.setInt(R.id.widget_ic_refresh_btn, "setBackgroundResource", palette.btnElevatedRes)
      views.setInt(R.id.widget_ic_auto_badge, "setBackgroundResource", palette.badgeAutoBgRes)
      views.setImageViewBitmap(
        R.id.widget_ic_header_icon,
        WidgetBitmapHelper.renderTintedVectorBitmap(
          context,
          R.drawable.ic_widget_intercom,
          palette.accentColorInt,
          sizePx = 40,
        ),
      )
      views.setImageViewBitmap(
        R.id.widget_ic_refresh_icon,
        WidgetBitmapHelper.renderTintedVectorBitmap(
          context,
          R.drawable.ic_widget_refresh,
          palette.textPrimary,
          sizePx = 36,
        ),
      )

      views.setTextViewText(R.id.widget_ic_title, snapshot.title)
      views.setTextColor(R.id.widget_ic_title, palette.textPrimary)
      views.setTextColor(R.id.widget_ic_auto_badge, palette.successColorInt)
      views.setViewVisibility(
        R.id.widget_ic_auto_badge,
        if (snapshot.autoAnswerBadgeVisible) View.VISIBLE else View.GONE,
      )

      val pFlags =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
          PendingIntent.FLAG_UPDATE_CURRENT
        }

      // Header tap opens main CamPanel dashboard
      val openDashboardIntent =
        Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
      val openDashboardPending = PendingIntent.getActivity(context, 500, openDashboardIntent, pFlags)
      views.setOnClickPendingIntent(R.id.widget_ic_header, openDashboardPending)
      views.setOnClickPendingIntent(R.id.widget_ic_empty_box, openDashboardPending)

      // Refresh button
      val refreshIntent = Intent(context, IntercomWidgetProvider::class.java).apply { action = ACTION_REFRESH }
      views.setOnClickPendingIntent(
        R.id.widget_ic_refresh_btn,
        PendingIntent.getBroadcast(context, 501, refreshIntent, pFlags),
      )

      val rowIds =
        arrayOf(
          ContactRowIds(
            container = R.id.widget_ic_contact_0,
            name = R.id.widget_ic_name_0,
            callIcon = R.id.widget_ic_call_0,
          ),
          ContactRowIds(
            container = R.id.widget_ic_contact_1,
            name = R.id.widget_ic_name_1,
            callIcon = R.id.widget_ic_call_1,
          ),
          ContactRowIds(
            container = R.id.widget_ic_contact_2,
            name = R.id.widget_ic_name_2,
            callIcon = R.id.widget_ic_call_2,
          ),
          ContactRowIds(
            container = R.id.widget_ic_contact_3,
            name = R.id.widget_ic_name_3,
            callIcon = R.id.widget_ic_call_3,
          ),
        )

      if (snapshot.contacts.isEmpty()) {
        views.setViewVisibility(R.id.widget_ic_empty_box, View.VISIBLE)
        views.setTextViewText(R.id.widget_ic_empty_text, snapshot.emptyPlaceholderText)
        views.setTextColor(R.id.widget_ic_empty_text, palette.textSecondary)
        rowIds.forEach { views.setViewVisibility(it.container, View.GONE) }
      } else {
        views.setViewVisibility(R.id.widget_ic_empty_box, View.GONE)
        rowIds.forEachIndexed { idx, ids ->
          val row = snapshot.contacts.getOrNull(idx)
          if (row == null) {
            views.setViewVisibility(ids.container, View.GONE)
          } else {
            views.setViewVisibility(ids.container, View.VISIBLE)
            views.setInt(
              ids.container,
              "setBackgroundResource",
              if (row.isAvailableForCall) palette.contactActiveBgRes else palette.innerCardBgRes,
            )
            views.setTextViewText(ids.name, row.contact.name)
            views.setTextColor(ids.name, palette.textPrimary)
            views.setImageViewBitmap(
              ids.callIcon,
              WidgetBitmapHelper.renderTintedVectorBitmap(
                context,
                R.drawable.ic_widget_call,
                if (row.isAvailableForCall) palette.successColorInt else palette.dangerColorInt,
                sizePx = 40,
              ),
            )

            val callIntent =
              Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_CALL_INTERCOM_DEVICE_ID, row.contact.deviceId)
              }
            views.setOnClickPendingIntent(
              ids.container,
              PendingIntent.getActivity(context, 510 + idx, callIntent, pFlags),
            )
          }
        }
      }

      // Do Not Disturb toggle button
      views.setInt(
        R.id.widget_ic_dnd_btn,
        "setBackgroundResource",
        if (snapshot.isDndActive) palette.btnDndActiveRes else palette.btnElevatedRes,
      )
      views.setImageViewBitmap(
        R.id.widget_ic_dnd_icon,
        WidgetBitmapHelper.renderTintedVectorBitmap(
          context,
          R.drawable.ic_widget_dnd,
          if (snapshot.isDndActive) palette.dangerColorInt else palette.textSecondary,
          sizePx = 36,
        ),
      )
      views.setTextViewText(R.id.widget_ic_dnd_label, snapshot.dndLabel)
      views.setTextColor(
        R.id.widget_ic_dnd_label,
        if (snapshot.isDndActive) palette.dangerColorInt else palette.textPrimary,
      )
      if (snapshot.dndCountdownText != null) {
        views.setViewVisibility(R.id.widget_ic_dnd_countdown, View.VISIBLE)
        views.setTextViewText(R.id.widget_ic_dnd_countdown, snapshot.dndCountdownText)
        views.setTextColor(R.id.widget_ic_dnd_countdown, palette.dangerColorInt)
      } else {
        views.setViewVisibility(R.id.widget_ic_dnd_countdown, View.GONE)
      }
      val dndIntent = Intent(context, IntercomWidgetProvider::class.java).apply { action = ACTION_TOGGLE_DND }
      views.setOnClickPendingIntent(
        R.id.widget_ic_dnd_btn,
        PendingIntent.getBroadcast(context, 502, dndIntent, pFlags),
      )

      // Silent Mode toggle button
      views.setInt(
        R.id.widget_ic_silent_btn,
        "setBackgroundResource",
        if (snapshot.isSilentMode) palette.btnSilentActiveRes else palette.btnElevatedRes,
      )
      views.setImageViewBitmap(
        R.id.widget_ic_silent_icon,
        WidgetBitmapHelper.renderTintedVectorBitmap(
          context,
          R.drawable.ic_widget_silent,
          if (snapshot.isSilentMode) palette.warningColorInt else palette.textSecondary,
          sizePx = 36,
        ),
      )
      views.setTextViewText(R.id.widget_ic_silent_label, snapshot.silentLabel)
      views.setTextColor(
        R.id.widget_ic_silent_label,
        if (snapshot.isSilentMode) palette.warningColorInt else palette.textPrimary,
      )
      val silentIntent =
        Intent(context, IntercomWidgetProvider::class.java).apply { action = ACTION_TOGGLE_SILENT }
      views.setOnClickPendingIntent(
        R.id.widget_ic_silent_btn,
        PendingIntent.getBroadcast(context, 503, silentIntent, pFlags),
      )

      return views
    }
  }

  private data class ContactRowIds(
    val container: Int,
    val name: Int,
    val callIcon: Int,
  )

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    super.onUpdate(context, appWidgetManager, appWidgetIds)
    runCatching {
      val fallback =
        buildRemoteViews(
          context = context,
          settings = IntercomSettings(),
          peerStatuses = cachedPeerStatuses,
          language = AppLanguage.CS,
          themeMode = WidgetThemeMode.DARK,
        )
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
      ACTION_TOGGLE_DND -> toggleDndAsync(context)
      ACTION_TOGGLE_SILENT -> toggleSilentAsync(context)
      ACTION_REFRESH -> requestSyncFromRepository(context)
    }
  }

  private fun toggleDndAsync(context: Context) {
    val pending = goAsync()
    val appContext = context.applicationContext
    syncScope.launch {
      try {
        val repo = SettingsRepository(appContext)
        val current = runCatching { repo.intercomSettingsFlow.first() }.getOrDefault(IntercomSettings())
        val lang = runCatching { repo.appLanguageFlow.first() }.getOrDefault(AppLanguage.CS)
        val now = System.currentTimeMillis()
        val nextUntil =
          if (IntercomDndMath.isDndActive(current.dndUntilEpochMs, now)) 0L
          else IntercomDndMath.computeDndUntilMs(current.dndDurationMinutes, now)
        val updated = current.copy(dndUntilEpochMs = nextUntil)
        repo.saveIntercomSettings(updated)
        pushStateSnapshot(appContext, updated, cachedPeerStatuses, lang)
      } finally {
        pending.finish()
      }
    }
  }

  private fun toggleSilentAsync(context: Context) {
    val pending = goAsync()
    val appContext = context.applicationContext
    syncScope.launch {
      try {
        val repo = SettingsRepository(appContext)
        val current = runCatching { repo.intercomSettingsFlow.first() }.getOrDefault(IntercomSettings())
        val lang = runCatching { repo.appLanguageFlow.first() }.getOrDefault(AppLanguage.CS)
        val updated = current.copy(silentMode = !current.silentMode)
        repo.saveIntercomSettings(updated)
        pushStateSnapshot(appContext, updated, cachedPeerStatuses, lang)
      } finally {
        pending.finish()
      }
    }
  }
}
