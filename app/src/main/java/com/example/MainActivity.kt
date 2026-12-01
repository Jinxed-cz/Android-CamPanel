package com.example

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.IntercomCallNotificationHelper
import com.example.data.IntercomEngine
import com.example.ui.DashboardScreen
import com.example.ui.theme.CamPanelTheme
import com.example.widget.IntercomWidgetProvider

class MainActivity : ComponentActivity() {

  private var pendingIntercomCallDeviceId by mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    IntercomCallNotificationHelper.ensureChannel(applicationContext)
    handleIncomingIntent(intent)

    // Immersive dashboard experience
    val insetsController = WindowCompat.getInsetsController(window, window.decorView)
    insetsController.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    insetsController.hide(WindowInsetsCompat.Type.systemBars())

    setContent {
      CamPanelTheme {
        DashboardScreen(
          requestedIntercomCallDeviceId = pendingIntercomCallDeviceId,
          onConsumedRequestedIntercomCall = { pendingIntercomCallDeviceId = null },
        )
      }
    }
  }

  override fun onResume() {
    super.onResume()
    IntercomCallNotificationHelper.setAppForeground(applicationContext, true)
  }

  override fun onPause() {
    IntercomCallNotificationHelper.setAppForeground(applicationContext, false)
    super.onPause()
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIncomingIntent(intent)
  }

  private fun handleIncomingIntent(intent: Intent?) {
    if (intent == null) return

    if (intent.getBooleanExtra(IntercomCallNotificationHelper.EXTRA_INTERCOM_POPUP, false)) {
      applyLockScreenCallWake(true)
      intent.removeExtra(IntercomCallNotificationHelper.EXTRA_INTERCOM_POPUP)
    }

    val action = intent.getStringExtra(IntercomCallNotificationHelper.EXTRA_INTERCOM_ACTION)
    if (action == IntercomCallNotificationHelper.ACTION_ACCEPT) {
      IntercomEngine.getInstance(applicationContext).acceptIncomingCall()
      intent.removeExtra(IntercomCallNotificationHelper.EXTRA_INTERCOM_ACTION)
    } else if (!action.isNullOrBlank()) {
      intent.removeExtra(IntercomCallNotificationHelper.EXTRA_INTERCOM_ACTION)
    }

    val deviceId =
      intent.getStringExtra(IntercomWidgetProvider.EXTRA_CALL_INTERCOM_DEVICE_ID)?.trim()
    if (!deviceId.isNullOrBlank()) {
      pendingIntercomCallDeviceId = deviceId
      intent.removeExtra(IntercomWidgetProvider.EXTRA_CALL_INTERCOM_DEVICE_ID)
    }
  }

  private fun applyLockScreenCallWake(enable: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(enable)
      setTurnScreenOn(enable)
      if (enable) {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        km?.requestDismissKeyguard(this, null)
      }
    } else if (enable) {
      @Suppress("DEPRECATION")
      window.addFlags(
        WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
          WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
      )
    }
  }
}
