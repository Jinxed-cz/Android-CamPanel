package com.example.widget

import com.example.model.AppLanguage
import com.example.model.IntercomContact
import com.example.model.IntercomDndMath
import com.example.model.IntercomPeerLiveStatus
import com.example.model.IntercomSettings
import com.example.model.MAX_INTERCOM_CONTACTS

data class IntercomWidgetContactRow(
  val contact: IntercomContact,
  val isAvailableForCall: Boolean,
)

data class IntercomWidgetUiSnapshot(
  val title: String,
  val autoAnswerBadgeVisible: Boolean,
  val contacts: List<IntercomWidgetContactRow>,
  val emptyPlaceholderText: String,
  val dndLabel: String,
  val isDndActive: Boolean,
  val dndCountdownText: String?,
  val silentLabel: String,
  val isSilentMode: Boolean,
)

/**
 * Pure presentation mapper for CamPanel's Home Screen Intercom Widget so contact ordering,
 * green/red handset availability states, DND countdown/infinity badge, and localization stay unit-testable.
 */
object IntercomWidgetHelper {

  fun buildUiSnapshot(
    settings: IntercomSettings,
    peerStatuses: Map<String, IntercomPeerLiveStatus>,
    language: AppLanguage = AppLanguage.CS,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): IntercomWidgetUiSnapshot {
    val ordered =
      settings.contacts
        .sortedBy { it.orderIndex }
        .take(MAX_INTERCOM_CONTACTS)
        .map { contact ->
          val live = peerStatuses[contact.deviceId]
          IntercomWidgetContactRow(
            contact = contact,
            isAvailableForCall = live?.isAvailableForCall == true,
          )
        }

    val isDndActive = IntercomDndMath.isDndActive(settings.dndUntilEpochMs, nowEpochMs)
    val dndCountdown =
      if (isDndActive) {
        IntercomDndMath.formatRemainingCountdown(settings.dndUntilEpochMs, nowEpochMs)
      } else {
        null
      }

    return IntercomWidgetUiSnapshot(
      title = if (language == AppLanguage.EN) "Intercom" else "Interkom",
      autoAnswerBadgeVisible = settings.autoAnswerEnabled,
      contacts = ordered,
      emptyPlaceholderText =
        if (language == AppLanguage.EN) {
          "No paired intercoms. Tap to open CamPanel settings."
        } else {
          "Žádné spárované interkomy. Klikněte pro nastavení."
        },
      dndLabel = if (language == AppLanguage.EN) "DND" else "Nerušit",
      isDndActive = isDndActive,
      dndCountdownText = dndCountdown,
      silentLabel = if (language == AppLanguage.EN) "Silent" else "Tichý režim",
      isSilentMode = settings.silentMode,
    )
  }
}
