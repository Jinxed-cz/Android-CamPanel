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
      val mgr = AppWidgetManager.getInstance(appContext) ?: return
      val ids = mgr.getAppWidgetIds(ComponentName(appContext, IntercomWidgetProvider::class.java))
      if (ids.isEmpty()) return

      val views = buildRemoteViews(appContext, settings, cachedPeerStatuses, language)
      ids.forEach { widgetId ->
        mgr.updateAppWidget(widgetId, views)
      }
    }

    fun requestSyncFromRepository(context: Context) {
      val appContext = context.applicationContext
      syncScope.launch {
        val mgr = AppWidgetManager.getInstance(appContext) ?: return@launch
        val ids = mgr.getAppWidgetIds(ComponentName(appContext, IntercomWidgetProvider::class.java))
        if (ids.isEmpty()) return@launch

        val repo = SettingsRepository(appContext)
        val settings = runCatching { repo.intercomSettingsFlow.first() }.getOrDefault(IntercomSettings())
        val lang = runCatching { repo.appLanguageFlow.first() }.getOrDefault(AppLanguage.CS)
        val views = buildRemoteViews(appContext, settings, cachedPeerStatuses, lang)
        ids.forEach { widgetId ->
          mgr.updateAppWidget(widgetId, views)
        }
      }
    }

    private fun buildRemoteViews(
      context: Context,
      settings: IntercomSettings,
      peerStatuses: Map<String, IntercomPeerLiveStatus>,
      language: AppLanguage,
    ): RemoteViews {
      val snapshot =
        IntercomWidgetHelper.buildUiSnapshot(
          settings = settings,
          peerStatuses = peerStatuses,
          language = language,
        )
      val views = RemoteViews(context.packageName, R.layout.widget_intercom)

      views.setTextViewText(R.id.widget_ic_title, snapshot.title)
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
              if (row.isAvailableForCall) R.drawable.widget_contact_active_bg else R.drawable.widget_inner_card_bg,
            )
            views.setTextViewText(ids.name, row.contact.name)
            views.setTextColor(ids.name, 0xFFF8FAFC.toInt())
            views.setInt(
              ids.callIcon,
              "setColorFilter",
              if (row.isAvailableForCall) 0xFF10B981.toInt() else 0xFFEF4444.toInt(),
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
        if (snapshot.isDndActive) R.drawable.widget_btn_dnd_active else R.drawable.widget_btn_elevated,
      )
      views.setInt(
        R.id.widget_ic_dnd_icon,
        "setColorFilter",
        if (snapshot.isDndActive) 0xFFEF4444.toInt() else 0xFF94A3B8.toInt(),
      )
      views.setTextViewText(R.id.widget_ic_dnd_label, snapshot.dndLabel)
      views.setTextColor(
        R.id.widget_ic_dnd_label,
        if (snapshot.isDndActive) 0xFFFCA5A5.toInt() else 0xFFF8FAFC.toInt(),
      )
      if (snapshot.dndCountdownText != null) {
        views.setViewVisibility(R.id.widget_ic_dnd_countdown, View.VISIBLE)
        views.setTextViewText(R.id.widget_ic_dnd_countdown, snapshot.dndCountdownText)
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
        if (snapshot.isSilentMode) R.drawable.widget_btn_silent_active else R.drawable.widget_btn_elevated,
      )
      views.setInt(
        R.id.widget_ic_silent_icon,
        "setColorFilter",
        if (snapshot.isSilentMode) 0xFFF59E0B.toInt() else 0xFF94A3B8.toInt(),
      )
      views.setTextViewText(R.id.widget_ic_silent_label, snapshot.silentLabel)
      views.setTextColor(
        R.id.widget_ic_silent_label,
        if (snapshot.isSilentMode) 0xFFF59E0B.toInt() else 0xFFF8FAFC.toInt(),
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
    requestSyncFromRepository(context)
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
