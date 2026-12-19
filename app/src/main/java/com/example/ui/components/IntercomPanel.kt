package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.IntercomContact
import com.example.model.IntercomDndMath
import com.example.model.IntercomPeerLiveStatus
import com.example.model.IntercomSettings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalDashPalette
import com.example.ui.theme.tr

/**
 * Home dashboard Intercom tile:
 * - Header: "Interkom" (+ AUTO badge when auto-answer is active)
 * - Readable paired intercom contact list showing only contact names + green/red handset icons
 * - Bottom buttons: Do Not Disturb (with countdown or ∞) & Silent Mode
 */
@Composable
fun IntercomPanel(
  intercomSettings: IntercomSettings,
  peerStatuses: Map<String, IntercomPeerLiveStatus>,
  nowEpochMs: Long,
  onCallContact: (IntercomContact) -> Unit,
  onToggleDnd: () -> Unit,
  onToggleSilentMode: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalDashPalette.current
  val lang = LocalAppLanguage.current
  val shape = RoundedCornerShape(12.dp)
  val isDndActive = IntercomDndMath.isDndActive(intercomSettings.dndUntilEpochMs, nowEpochMs)
  val dndCountdownText =
    if (isDndActive) {
      IntercomDndMath.formatRemainingCountdown(intercomSettings.dndUntilEpochMs, nowEpochMs)
    } else {
      null
    }
  val orderedContacts = intercomSettings.contacts.sortedBy { it.orderIndex }

  BoxWithConstraints(
    modifier =
      modifier
        .clip(shape)
        .background(palette.surface)
        .border(1.dp, palette.surfaceBorder, shape)
        .padding(horizontal = 7.dp, vertical = 6.dp)
        .testTag("intercom_panel"),
  ) {
    val isCompactHeight = maxHeight < 210.dp
    val isNarrowWidth = maxWidth < 190.dp

    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 4.dp else 6.dp),
    ) {
      // Top Title: Interkom
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Rounded.RecordVoiceOver,
            contentDescription = null,
            tint = palette.accentBright,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = tr(lang, "Interkom", "Intercom"),
            style = MaterialTheme.typography.titleMedium,
            fontSize = if (isCompactHeight) 13.5.sp else 15.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (intercomSettings.autoAnswerEnabled) {
          Text(
            text = "AUTO",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = palette.statusSuccess,
            modifier =
              Modifier.clip(RoundedCornerShape(4.dp))
                .background(palette.statusSuccess.copy(alpha = 0.16f))
                .padding(horizontal = 4.dp, vertical = 1.dp),
          )
        }
      }

      // Vertical stack of paired intercom contact buttons (name + green/red handset only)
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (orderedContacts.isEmpty()) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surfaceElevated.copy(alpha = 0.55f))
                .border(1.dp, palette.surfaceBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text =
                tr(
                  lang,
                  "Žádné spárované interkomy. Přidejte je v Menu → Interkom.",
                  "No paired intercoms. Pair devices in Menu → Intercom.",
                ),
              style = MaterialTheme.typography.labelSmall,
              color = palette.textSecondary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        } else {
          orderedContacts.forEach { contact ->
            val live = peerStatuses[contact.deviceId]
            val isGreenActive = live?.isAvailableForCall == true
            val handsetColor = if (isGreenActive) palette.statusSuccess else palette.statusDanger

            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(
                    if (isGreenActive) palette.surfaceElevated else palette.surfaceElevated.copy(alpha = 0.65f)
                  )
                  .border(
                    1.dp,
                    if (isGreenActive) palette.statusSuccess.copy(alpha = 0.52f) else palette.surfaceBorder,
                    RoundedCornerShape(8.dp),
                  )
                  .clickable { onCallContact(contact) }
                  .padding(horizontal = if (isNarrowWidth) 6.dp else 8.dp, vertical = 5.dp)
                  .testTag("intercom_contact_${contact.deviceId}"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = contact.name,
                style = MaterialTheme.typography.labelLarge,
                fontSize = if (isNarrowWidth) 12.5.sp else 13.5.sp,
                lineHeight = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Box(
                modifier =
                  Modifier.size(28.dp)
                    .clip(CircleShape)
                    .background(handsetColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Call,
                  contentDescription = tr(lang, "Volat ${contact.name}", "Call ${contact.name}"),
                  tint = handsetColor,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }
      }

      // Bottom buttons: Do Not Disturb (with countdown or ∞) + Silent Mode
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Button(
          onClick = onToggleDnd,
          colors =
            ButtonDefaults.buttonColors(
              containerColor =
                if (isDndActive) palette.statusDanger.copy(alpha = 0.20f) else palette.surfaceElevated,
              contentColor =
                if (isDndActive) {
                  if (palette.isLight) palette.statusDanger else Color(0xFFFCA5A5)
                } else {
                  palette.textPrimary
                },
            ),
          shape = RoundedCornerShape(8.dp),
          contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
          modifier =
            Modifier.weight(1f)
              .heightIn(min = 48.dp)
              .border(
                1.dp,
                if (isDndActive) palette.statusDanger else palette.surfaceBorder,
                RoundedCornerShape(8.dp),
              )
              .testTag("intercom_dnd_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.DoNotDisturbOn,
            contentDescription = null,
            tint = if (isDndActive) palette.statusDanger else palette.textSecondary,
            modifier = Modifier.size(14.dp),
          )
          Spacer(Modifier.width(3.dp))
          Column(horizontalAlignment = Alignment.Start) {
            Text(
              text = tr(lang, "Nerušit", "DND"),
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
            if (dndCountdownText != null) {
              Text(
                text = dndCountdownText,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = palette.statusDanger,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }

        Button(
          onClick = onToggleSilentMode,
          colors =
            ButtonDefaults.buttonColors(
              containerColor =
                if (intercomSettings.silentMode) palette.statusWarning.copy(alpha = 0.22f)
                else palette.surfaceElevated,
              contentColor = if (intercomSettings.silentMode) palette.statusWarning else palette.textPrimary,
            ),
          shape = RoundedCornerShape(8.dp),
          contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
          modifier =
            Modifier.weight(1f)
              .heightIn(min = 48.dp)
              .border(
                1.dp,
                if (intercomSettings.silentMode) palette.statusWarning else palette.surfaceBorder,
                RoundedCornerShape(8.dp),
              )
              .testTag("intercom_silent_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.NotificationsOff,
            contentDescription = null,
            tint = if (intercomSettings.silentMode) palette.statusWarning else palette.textSecondary,
            modifier = Modifier.size(14.dp),
          )
          Spacer(Modifier.width(3.dp))
          Text(
            text =
              if (isNarrowWidth) tr(lang, "Tichý", "Silent")
              else tr(lang, "Tichý režim", "Silent"),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
