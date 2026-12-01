package com.example.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.ActiveRadioStation
import com.example.model.RadioStation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground MediaPlayback service enabling Online Radio playback directly from the Home Screen
 * Widget even when CamPanel's main activity is backgrounded or closed.
 */
class RadioPlaybackService : Service() {

  companion object {
    const val ACTION_PLAY_STOP = "com.example.action.RADIO_PLAY_STOP"
    const val ACTION_PLAY = "com.example.action.RADIO_PLAY"
    const val ACTION_STOP = "com.example.action.RADIO_STOP"
    const val ACTION_SELECT_STATION = "com.example.action.RADIO_SELECT_STATION"
    const val EXTRA_STATION_ID = "extra_station_id"

    private const val CHANNEL_ID = "campanel_radio_channel"
    private const val NOTIFICATION_ID = 4402

    @Volatile
    var isServiceActive: Boolean = false
      private set
  }

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val controller = RadioPlayerController.getInstance(applicationContext)
    val action = intent?.action ?: ACTION_PLAY_STOP

    when (action) {
      ACTION_STOP -> {
        controller.stopPlayback()
        stopForegroundCompat()
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_PLAY_STOP -> {
        val current = controller.state.value
        if (current.isPlaying || current.isBuffering) {
          controller.stopPlayback()
          stopForegroundCompat()
          stopSelf()
          return START_NOT_STICKY
        }
        startForegroundNotification(current.activeStation.displayName, buffering = true)
        serviceScope.launch {
          ensureSavedStationLoaded(controller)
          controller.startPlaybackIfNotPlaying()
          startForegroundNotification(
            controller.state.value.activeStation.displayName,
            buffering = controller.state.value.isBuffering,
          )
        }
      }
      ACTION_PLAY -> {
        startForegroundNotification(controller.state.value.activeStation.displayName, buffering = true)
        serviceScope.launch {
          ensureSavedStationLoaded(controller)
          controller.startPlaybackIfNotPlaying()
          startForegroundNotification(
            controller.state.value.activeStation.displayName,
            buffering = controller.state.value.isBuffering,
          )
        }
      }
      ACTION_SELECT_STATION -> {
        val stationId = intent?.getStringExtra(EXTRA_STATION_ID)
        startForegroundNotification(controller.state.value.activeStation.displayName, buffering = false)
        serviceScope.launch {
          val repo = SettingsRepository(applicationContext)
          val favs = withContext(Dispatchers.IO) { repo.favoriteRadiosFlow.first() }
          val target = ActiveRadioStation.resolveSavedStation(stationId, favs)
          withContext(Dispatchers.IO) { repo.saveSelectedRadioId(target.id) }
          controller.setSelectedActiveStation(target, RadioStation.fromId(target.id))
          if (controller.state.value.isPlaying || controller.state.value.isBuffering) {
            startForegroundNotification(target.displayName, buffering = controller.state.value.isBuffering)
          } else {
            stopForegroundCompat()
            stopSelf()
          }
        }
      }
    }
    return START_STICKY
  }

  private suspend fun ensureSavedStationLoaded(controller: RadioPlayerController) {
    val repo = SettingsRepository(applicationContext)
    val (savedId, favs) =
      withContext(Dispatchers.IO) {
        repo.selectedRadioIdFlow.first() to repo.favoriteRadiosFlow.first()
      }
    val resolved = ActiveRadioStation.resolveSavedStation(savedId, favs)
    if (controller.state.value.activeStation.id != resolved.id) {
      controller.setSelectedActiveStation(resolved, RadioStation.fromId(resolved.id))
    }
  }

  private fun startForegroundNotification(stationName: String, buffering: Boolean) {
    isServiceActive = true
    val notification = buildNotification(stationName, buffering)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  private fun stopForegroundCompat() {
    isServiceActive = false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      stopForeground(STOP_FOREGROUND_REMOVE)
    } else {
      @Suppress("DEPRECATION")
      stopForeground(true)
    }
  }

  private fun buildNotification(stationName: String, buffering: Boolean): Notification {
    val pFlags =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      } else {
        PendingIntent.FLAG_UPDATE_CURRENT
      }

    val openIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val openPending = PendingIntent.getActivity(this, 10, openIntent, pFlags)

    val stopIntent = Intent(this, RadioPlaybackService::class.java).apply { action = ACTION_STOP }
    val stopPending = PendingIntent.getService(this, 11, stopIntent, pFlags)

    val subtitle = if (buffering) "Připojuji · $stationName" else "Hraje · $stationName"
    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_widget_radio)
      .setContentTitle("CamPanel · Online rádio")
      .setContentText(subtitle)
      .setOngoing(true)
      .setSilent(true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setContentIntent(openPending)
      .addAction(R.drawable.ic_widget_stop, "Stop", stopPending)
      .build()
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val mgr = getSystemService(NotificationManager::class.java) ?: return
      if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
        val channel =
          NotificationChannel(
            CHANNEL_ID,
            "Online rádio přehrávání",
            NotificationManager.IMPORTANCE_LOW,
          ).apply {
            description = "Přehrávání online rozhlasových stanic na pozadí i z widgetu."
            setShowBadge(false)
          }
        mgr.createNotificationChannel(channel)
      }
    }
  }

  override fun onDestroy() {
    isServiceActive = false
    serviceScope.cancel()
    super.onDestroy()
  }
}
