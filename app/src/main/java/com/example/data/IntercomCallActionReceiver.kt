package com.example.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Handles Decline / Hang-Up actions directly from the Heads-Up incoming/active intercom call
 * notification without forcing the user to leave their active app.
 */
class IntercomCallActionReceiver : BroadcastReceiver() {

  companion object {
    const val ACTION_DECLINE = "com.example.action.INTERCOM_DECLINE_CALL"
    const val ACTION_HANGUP = "com.example.action.INTERCOM_HANGUP_CALL"
  }

  override fun onReceive(context: Context, intent: Intent) {
    val engine = IntercomEngine.getInstance(context)
    when (intent.action) {
      ACTION_DECLINE -> {
        engine.declineIncomingCall()
        IntercomCallNotificationHelper.cancelCallNotification(context)
      }
      ACTION_HANGUP -> {
        engine.hangUpCall()
        IntercomCallNotificationHelper.cancelCallNotification(context)
      }
    }
  }
}
