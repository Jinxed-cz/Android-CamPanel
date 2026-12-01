package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.AppLanguage
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Manages high-priority Incoming & Auto-Answered Call notifications + FullScreenIntent
 * + direct Background Activity Launch (when SYSTEM_ALERT_WINDOW / overlay exemption is granted)
 * so Intercom calls wake the screen or pop CamPanel over any active third-party app immediately.
 */
object IntercomCallNotificationHelper {

  const val CHANNEL_ID = "campanel_intercom_calls"
  const val NOTIFICATION_ID = 4409

  const val EXTRA_INTERCOM_ACTION = "extra_intercom_action"
  const val EXTRA_INTERCOM_POPUP = "extra_intercom_popup"
  const val ACTION_ACCEPT = "accept"
  const val ACTION_OPEN = "open"

  private val appInForeground = AtomicBoolean(false)

  fun setAppForeground(context: Context, isForeground: Boolean) {
    appInForeground.set(isForeground)
    if (isForeground) {
      cancelCallNotification(context)
    }
  }

  fun isAppInForeground(): Boolean = appInForeground.get()

  fun canDrawOverlaysCompat(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
    } else {
      true
    }

  fun canUseFullScreenIntentCompat(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
    val mgr = context.getSystemService(NotificationManager::class.java) ?: return true
    return mgr.canUseFullScreenIntent()
  }

  fun hasNotificationPermission(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }

  fun shouldAttemptAutoWindowLaunch(
    appCurrentlyInForeground: Boolean,
    hasOverlayExemption: Boolean,
    isAutoAnsweredCall: Boolean,
  ): Boolean {
    if (appCurrentlyInForeground) return false
    return isAutoAnsweredCall || hasOverlayExemption
  }

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val mgr = context.getSystemService(NotificationManager::class.java) ?: return
      if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
        val channel =
          NotificationChannel(
            CHANNEL_ID,
            "Příchozí a aktivní hovory interkomu",
            NotificationManager.IMPORTANCE_HIGH,
          ).apply {
            description = "Zobrazí příchozí nebo automaticky přijatý hovor interkomu přes jiné aplikace."
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            setSound(null, null) // IntercomRingtonePlayer provides ringtone audio
          }
        mgr.createNotificationChannel(channel)
      }
    }
  }

  @SuppressLint("MissingPermission")
  fun notifyIncomingOrActiveCall(
    context: Context,
    peerName: String,
    isIncomingRinging: Boolean,
    participantCount: Int,
    language: AppLanguage,
    isSilentMode: Boolean,
  ) {
    if (appInForeground.get()) return
    val appContext = context.applicationContext
    ensureChannel(appContext)
    wakeScreenBrieflyIfAsleep(appContext)

    val pFlags =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      } else {
        PendingIntent.FLAG_UPDATE_CURRENT
      }

    val openIntent =
      Intent(appContext, MainActivity::class.java).apply {
        flags =
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        putExtra(EXTRA_INTERCOM_POPUP, true)
        putExtra(EXTRA_INTERCOM_ACTION, ACTION_OPEN)
      }
    val balOptionsBundle: Bundle? =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        ActivityOptions.makeBasic()
          .setPendingIntentBackgroundActivityStartMode(
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
          )
          .toBundle()
      } else {
        null
      }
    val openPending =
      if (balOptionsBundle != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        PendingIntent.getActivity(appContext, 601, openIntent, pFlags, balOptionsBundle)
      } else {
        PendingIntent.getActivity(appContext, 601, openIntent, pFlags)
      }

    val title =
      when {
        isIncomingRinging ->
          if (language == AppLanguage.EN) "Incoming intercom call" else "Příchozí hovor interkomu"
        participantCount > 1 ->
          if (language == AppLanguage.EN) {
            "Intercom conference ($participantCount)"
          } else {
            "Skupinový hovor interkomu ($participantCount)"
          }
        else ->
          if (language == AppLanguage.EN) "Intercom call connected" else "Interkom připojen · Probíhá hovor"
      }

    val bodyText =
      if (isIncomingRinging) {
        peerName
      } else {
        if (language == AppLanguage.EN) "$peerName · Tap to open video screen"
        else "$peerName · Klepnutím otevřete obrazovku hovoru"
      }

    val builder =
      NotificationCompat.Builder(appContext, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_widget_intercom)
        .setContentTitle(title)
        .setContentText(bodyText)
        .setCategory(NotificationCompat.CATEGORY_CALL)
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setOngoing(true)
        .setAutoCancel(false)
        .setContentIntent(openPending)
        .setFullScreenIntent(openPending, true)
        .setSilent(isSilentMode)

    if (isIncomingRinging) {
      val acceptIntent =
        Intent(appContext, MainActivity::class.java).apply {
          flags =
            Intent.FLAG_ACTIVITY_NEW_TASK or
              Intent.FLAG_ACTIVITY_SINGLE_TOP or
              Intent.FLAG_ACTIVITY_CLEAR_TOP or
              Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
          putExtra(EXTRA_INTERCOM_POPUP, true)
          putExtra(EXTRA_INTERCOM_ACTION, ACTION_ACCEPT)
        }
      val acceptPending =
        if (balOptionsBundle != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
          PendingIntent.getActivity(appContext, 602, acceptIntent, pFlags, balOptionsBundle)
        } else {
          PendingIntent.getActivity(appContext, 602, acceptIntent, pFlags)
        }

      val declineIntent =
        Intent(appContext, IntercomCallActionReceiver::class.java).apply {
          action = IntercomCallActionReceiver.ACTION_DECLINE
        }
      val declinePending = PendingIntent.getBroadcast(appContext, 603, declineIntent, pFlags)

      builder
        .addAction(R.drawable.ic_widget_call, if (language == AppLanguage.EN) "Accept" else "Přijmout", acceptPending)
        .addAction(R.drawable.ic_widget_stop, if (language == AppLanguage.EN) "Decline" else "Odmítnout", declinePending)
    } else {
      val hangupIntent =
        Intent(appContext, IntercomCallActionReceiver::class.java).apply {
          action = IntercomCallActionReceiver.ACTION_HANGUP
        }
      val hangupPending = PendingIntent.getBroadcast(appContext, 604, hangupIntent, pFlags)

      builder
        .addAction(R.drawable.ic_widget_intercom, if (language == AppLanguage.EN) "Open call" else "Otevřít hovor", openPending)
        .addAction(R.drawable.ic_widget_stop, if (language == AppLanguage.EN) "End call" else "Ukončit", hangupPending)
    }

    if (hasNotificationPermission(appContext)) {
      runCatching {
        NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, builder.build())
      }
    }

    val hasOverlayExemption = canDrawOverlaysCompat(appContext)
    if (shouldAttemptAutoWindowLaunch(appInForeground.get(), hasOverlayExemption, !isIncomingRinging)) {
      // Bring CamPanel immediately to foreground over any active app when permitted (SYSTEM_ALERT_WINDOW / MIUI popup / Android < 10)
      val launched =
        runCatching {
          appContext.startActivity(openIntent)
          true
        }.getOrDefault(false)
      if (!launched || hasOverlayExemption) {
        runCatching { openPending.send() }
      }
    }
  }

  fun cancelCallNotification(context: Context) {
    runCatching {
      NotificationManagerCompat.from(context.applicationContext).cancel(NOTIFICATION_ID)
    }
  }

  @Suppress("DEPRECATION")
  private fun wakeScreenBrieflyIfAsleep(context: Context) {
    runCatching {
      val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
      if (!pm.isInteractive) {
        val lock =
          pm.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
              PowerManager.ACQUIRE_CAUSES_WAKEUP or
              PowerManager.ON_AFTER_RELEASE,
            "CamPanel:IntercomIncomingCall",
          )
        lock.acquire(6_000L)
      }
    }
  }
}
