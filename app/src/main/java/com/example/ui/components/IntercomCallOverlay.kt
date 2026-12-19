package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.IntercomCallParticipant
import com.example.model.IntercomCallPhase
import com.example.model.IntercomCallState
import com.example.model.IntercomContact
import com.example.model.IntercomPeerLiveStatus
import com.example.model.MAX_CONFERENCE_REMOTE_PEERS
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalDashPalette
import com.example.ui.theme.tr
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.Executors
import kotlinx.coroutines.delay

/**
 * Overlay windows for Intercom call states:
 * 1. OUTGOING_RINGING: "Volám na <intercom>" + Hang Up button
 * 2. INCOMING_RINGING: "Příchozí videohovor od <intercom>" + Accept / Decline
 * 3. IN_CALL: 1:1 or Multi-Party Conference adaptive grid showing all participants simultaneously
 *    + Add participant drawer + Pending join prompt + local CameraX front camera preview
 */
@Composable
fun IntercomCallOverlay(
  callState: IntercomCallState,
  silentModeActive: Boolean,
  availableContacts: List<IntercomContact> = emptyList(),
  peerStatuses: Map<String, IntercomPeerLiveStatus> = emptyMap(),
  onAcceptCall: () -> Unit,
  onDeclineCall: () -> Unit,
  onHangUp: () -> Unit,
  onToggleMicMute: () -> Unit,
  onLocalVideoFrame: (ByteArray) -> Unit,
  onInviteParticipant: (IntercomContact) -> Unit = {},
  onAcceptPendingJoin: () -> Unit = {},
  onDeclinePendingJoin: () -> Unit = {},
  onCancelOutgoingParticipant: (String) -> Unit = {},
  onHangUpParticipant: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  if (callState.phase == IntercomCallPhase.IDLE) return

  BackHandler {
    when (callState.phase) {
      IntercomCallPhase.INCOMING_RINGING -> onDeclineCall()
      IntercomCallPhase.OUTGOING_RINGING,
      IntercomCallPhase.IN_CALL -> onHangUp()
      IntercomCallPhase.IDLE -> Unit
    }
  }

  val palette = LocalDashPalette.current
  val lang = LocalAppLanguage.current

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.90f))
        .testTag("intercom_call_overlay"),
    contentAlignment = Alignment.Center,
  ) {
    when (callState.phase) {
      IntercomCallPhase.OUTGOING_RINGING -> {
        BoxWithConstraints(
          modifier =
            Modifier.fillMaxWidth(0.92f)
              .widthIn(max = 520.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(palette.surface)
              .border(1.5.dp, palette.accentBright.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
              .padding(20.dp)
              .testTag("intercom_outgoing_dialog"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Box(
              modifier =
                Modifier.size(64.dp)
                  .clip(CircleShape)
                  .background(palette.accent.copy(alpha = 0.22f))
                  .border(1.5.dp, palette.accentBright, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.Call,
                contentDescription = null,
                tint = palette.accentBright,
                modifier = Modifier.size(32.dp),
              )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = tr(lang, "Volám na interkom…", "Calling intercom…"),
                style = MaterialTheme.typography.titleMedium,
                color = palette.textSecondary,
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text = callState.peerName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Button(
              onClick = onHangUp,
              colors = ButtonDefaults.buttonColors(containerColor = palette.statusDanger),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("intercom_outgoing_hangup"),
            ) {
              Icon(Icons.Rounded.CallEnd, contentDescription = null, tint = Color.White)
              Spacer(Modifier.width(8.dp))
              Text(
                text = tr(lang, "Ukončit hovor", "End Call"),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
              )
            }
          }
        }
      }

      IntercomCallPhase.INCOMING_RINGING -> {
        BoxWithConstraints(
          modifier =
            Modifier.fillMaxWidth(0.92f)
              .widthIn(max = 540.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(palette.surface)
              .border(2.dp, palette.statusSuccess.copy(alpha = 0.75f), RoundedCornerShape(18.dp))
              .padding(20.dp)
              .testTag("intercom_incoming_dialog"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Box(
              modifier =
                Modifier.size(66.dp)
                  .clip(CircleShape)
                  .background(palette.statusSuccess.copy(alpha = 0.2f))
                  .border(1.5.dp, palette.statusSuccess, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.Videocam,
                contentDescription = null,
                tint = palette.statusSuccess,
                modifier = Modifier.size(34.dp),
              )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = tr(lang, "Příchozí videohovor", "Incoming video call"),
                style = MaterialTheme.typography.titleMedium,
                color = palette.statusSuccess,
                fontWeight = FontWeight.SemiBold,
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text = callState.peerName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (silentModeActive) {
                Spacer(Modifier.height(4.dp))
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.NotificationsOff,
                    contentDescription = null,
                    tint = palette.statusWarning,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = tr(lang, "Tichý režim — vyzvánění ztlumeno", "Silent mode — ringtone muted"),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.statusWarning,
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = onDeclineCall,
                colors = ButtonDefaults.buttonColors(containerColor = palette.statusDanger),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("intercom_decline_button"),
              ) {
                Icon(Icons.Rounded.CallEnd, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(6.dp))
                Text(
                  text = tr(lang, "Odmítnout", "Decline"),
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                  fontSize = 15.sp,
                )
              }

              Button(
                onClick = onAcceptCall,
                colors = ButtonDefaults.buttonColors(containerColor = palette.statusSuccess),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("intercom_accept_button"),
              ) {
                Icon(Icons.Rounded.Call, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(6.dp))
                Text(
                  text = tr(lang, "Přijmout", "Accept"),
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                  fontSize = 15.sp,
                )
              }
            }
          }
        }
      }

      IntercomCallPhase.IN_CALL -> {
        ActiveVideoCallView(
          callState = callState,
          availableContacts = availableContacts,
          peerStatuses = peerStatuses,
          onToggleMicMute = onToggleMicMute,
          onHangUp = onHangUp,
          onLocalVideoFrame = onLocalVideoFrame,
          onInviteParticipant = onInviteParticipant,
          onAcceptPendingJoin = onAcceptPendingJoin,
          onDeclinePendingJoin = onDeclinePendingJoin,
          onCancelOutgoingParticipant = onCancelOutgoingParticipant,
          onHangUpParticipant = onHangUpParticipant,
        )
      }

      IntercomCallPhase.IDLE -> Unit
    }
  }
}

@Composable
private fun ActiveVideoCallView(
  callState: IntercomCallState,
  availableContacts: List<IntercomContact>,
  peerStatuses: Map<String, IntercomPeerLiveStatus>,
  onToggleMicMute: () -> Unit,
  onHangUp: () -> Unit,
  onLocalVideoFrame: (ByteArray) -> Unit,
  onInviteParticipant: (IntercomContact) -> Unit,
  onAcceptPendingJoin: () -> Unit,
  onDeclinePendingJoin: () -> Unit,
  onCancelOutgoingParticipant: (String) -> Unit,
  onHangUpParticipant: (String) -> Unit,
) {
  val palette = LocalDashPalette.current
  val lang = LocalAppLanguage.current
  val context = LocalContext.current
  val hasCameraPermission =
    remember {
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    }

  var showInvitePicker by remember { mutableStateOf(false) }

  var elapsedSec by remember(callState.callStartedAtMs) { mutableLongStateOf(0L) }
  LaunchedEffect(callState.callStartedAtMs) {
    while (true) {
      elapsedSec =
        if (callState.callStartedAtMs > 0L) {
          ((System.currentTimeMillis() - callState.callStartedAtMs) / 1000L).coerceAtLeast(0L)
        } else {
          0L
        }
      delay(1000L)
    }
  }
  val timerLabel =
    String.format(Locale.US, "%02d:%02d", elapsedSec / 60L, elapsedSec % 60L)

  val participants = callState.participants
  val invitableContacts =
    remember(availableContacts, participants) {
      val currentIds = participants.map { it.deviceId }.toSet()
      availableContacts
        .filter { it.isPaired && it.deviceId !in currentIds }
        .sortedBy { it.orderIndex }
    }
  val canInviteMore =
    participants.size < MAX_CONFERENCE_REMOTE_PEERS && invitableContacts.isNotEmpty()

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .padding(8.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(Color(0xFF090D16))
        .border(1.5.dp, palette.surfaceBorder, RoundedCornerShape(16.dp))
        .testTag("intercom_active_call_view"),
  ) {
    val isPortrait = maxHeight > maxWidth

    // 1. Adaptive participant video grid
    when {
      participants.size >= 3 -> {
        // 2x2 conference grid: 3 remote tiles + local CameraX self tile in bottom-right cell
        Column(
          modifier = Modifier.fillMaxSize().padding(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            ParticipantVideoTile(
              participant = participants[0],
              canDropIndividually = true,
              onDrop = {
                if (participants[0].isConnecting) onCancelOutgoingParticipant(participants[0].deviceId)
                else onHangUpParticipant(participants[0].deviceId)
              },
              modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            ParticipantVideoTile(
              participant = participants[1],
              canDropIndividually = true,
              onDrop = {
                if (participants[1].isConnecting) onCancelOutgoingParticipant(participants[1].deviceId)
                else onHangUpParticipant(participants[1].deviceId)
              },
              modifier = Modifier.weight(1f).fillMaxHeight(),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            ParticipantVideoTile(
              participant = participants[2],
              canDropIndividually = true,
              onDrop = {
                if (participants[2].isConnecting) onCancelOutgoingParticipant(participants[2].deviceId)
                else onHangUpParticipant(participants[2].deviceId)
              },
              modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            SelfCameraGridTile(
              hasCameraPermission = hasCameraPermission,
              onLocalVideoFrame = onLocalVideoFrame,
              modifier = Modifier.weight(1f).fillMaxHeight(),
            )
          }
        }
      }

      participants.size == 2 -> {
        if (isPortrait) {
          Column(
            modifier = Modifier.fillMaxSize().padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            participants.forEach { peer ->
              ParticipantVideoTile(
                participant = peer,
                canDropIndividually = true,
                onDrop = {
                  if (peer.isConnecting) onCancelOutgoingParticipant(peer.deviceId)
                  else onHangUpParticipant(peer.deviceId)
                },
                modifier = Modifier.fillMaxWidth().weight(1f),
              )
            }
          }
        } else {
          Row(
            modifier = Modifier.fillMaxSize().padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            participants.forEach { peer ->
              ParticipantVideoTile(
                participant = peer,
                canDropIndividually = true,
                onDrop = {
                  if (peer.isConnecting) onCancelOutgoingParticipant(peer.deviceId)
                  else onHangUpParticipant(peer.deviceId)
                },
                modifier = Modifier.weight(1f).fillMaxHeight(),
              )
            }
          }
        }
      }

      participants.size == 1 -> {
        ParticipantVideoTile(
          participant = participants.first(),
          canDropIndividually = false,
          onDrop = onHangUp,
          modifier = Modifier.fillMaxSize(),
        )
      }

      else -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text(
            text = tr(lang, "Navazování spojení…", "Connecting…"),
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFF94A3B8),
          )
        }
      }
    }

    // 2. Top-left caller/conference header & live duration badge
    Row(
      modifier =
        Modifier.align(Alignment.TopStart)
          .padding(12.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(Color.Black.copy(alpha = 0.72f))
          .border(1.dp, palette.surfaceBorder, RoundedCornerShape(12.dp))
          .padding(horizontal = 12.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF10B981))
      )
      Text(
        text =
          if (participants.size > 1) {
            tr(lang, "Multihovor · ${participants.size + 1} zařízení", "Group · ${participants.size + 1} panels")
          } else {
            participants.firstOrNull()?.name ?: callState.peerName
          },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = timerLabel,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        color = Color(0xFF10B981),
      )
    }

    // 3. Pending incoming caller join request during an active conference
    val pendingJoin = callState.pendingJoinRequest
    if (pendingJoin != null) {
      Row(
        modifier =
          Modifier.align(Alignment.TopCenter)
            .padding(top = 60.dp, start = 12.dp, end = 12.dp)
            .widthIn(max = 520.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0F172A).copy(alpha = 0.94f))
            .border(1.5.dp, Color(0xFF10B981), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("intercom_pending_join_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Call,
          contentDescription = null,
          tint = Color(0xFF10B981),
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = tr(lang, "Připojit: ${pendingJoin.name}", "Join: ${pendingJoin.name}"),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Button(
          onClick = onAcceptPendingJoin,
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier.heightIn(min = 48.dp).testTag("intercom_accept_join_button"),
        ) {
          Text(tr(lang, "Přijmout", "Join"), color = Color.White, fontWeight = FontWeight.Bold)
        }
        Button(
          onClick = onDeclinePendingJoin,
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier.heightIn(min = 48.dp).testTag("intercom_decline_join_button"),
        ) {
          Text(tr(lang, "Odmítnout", "Decline"), color = Color.White, fontWeight = FontWeight.Bold)
        }
      }
    }

    // 4. Local CameraX PiP overlay when <= 2 remote peers
    if (hasCameraPermission && participants.size < 3) {
      Box(
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .padding(end = 12.dp, bottom = 74.dp)
            .size(
              width = if (participants.size == 2) 96.dp else 112.dp,
              height = if (participants.size == 2) 124.dp else 148.dp,
            )
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black)
            .border(1.5.dp, palette.accentBright.copy(alpha = 0.8f), RoundedCornerShape(12.dp)),
      ) {
        FrontCameraCapturePreview(
          onJpegFrame = onLocalVideoFrame,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }

    // 5. Inline "Add Participant" drawer
    if (showInvitePicker && canInviteMore) {
      Column(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .padding(bottom = 76.dp, start = 16.dp, end = 16.dp)
            .widthIn(max = 420.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface.copy(alpha = 0.96f))
            .border(1.dp, palette.accentBright.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("intercom_invite_picker"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = tr(lang, "Přidat účastníka do hovoru", "Add participant to call"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
          )
          IconButton(
            onClick = { showInvitePicker = false },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = tr(lang, "Zavřít", "Close"),
              tint = palette.textSecondary,
            )
          }
        }
        invitableContacts.forEach { contact ->
          val live = peerStatuses[contact.deviceId]
          val isGreen = live?.isAvailableForCall == true
          val handsetColor = if (isGreen) palette.statusSuccess else palette.statusDanger
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isGreen) palette.surfaceElevated else palette.surfaceElevated.copy(alpha = 0.5f))
                .border(
                  1.dp,
                  if (isGreen) palette.statusSuccess.copy(alpha = 0.5f) else palette.surfaceBorder,
                  RoundedCornerShape(10.dp),
                )
                .clickable(enabled = isGreen) {
                  showInvitePicker = false
                  onInviteParticipant(contact)
                }
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("intercom_invite_contact_${contact.deviceId}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = contact.name,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = if (isGreen) palette.textPrimary else palette.textSecondary,
              maxLines = 1,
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
                contentDescription = tr(lang, "Přidat ${contact.name}", "Add ${contact.name}"),
                tint = handsetColor,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
      }
    }

    // 6. Bottom center controls (Mute Mic + Invite Participant + Hang Up)
    Row(
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .padding(bottom = 14.dp, start = 10.dp, end = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Button(
        onClick = onToggleMicMute,
        colors =
          ButtonDefaults.buttonColors(
            containerColor =
              if (callState.isMicMuted) Color(0xFFD97706)
              else Color.Black.copy(alpha = 0.72f),
            contentColor = Color.White,
          ),
        shape = RoundedCornerShape(24.dp),
        modifier =
          Modifier.heightIn(min = 50.dp)
            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(24.dp))
            .testTag("intercom_mute_button"),
      ) {
        Icon(
          imageVector = if (callState.isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
          contentDescription =
            if (callState.isMicMuted) tr(lang, "Mikrofon ztlumen", "Mic muted")
            else tr(lang, "Ztlumit mikrofon", "Mute mic"),
          tint = Color.White,
        )
        Spacer(Modifier.width(6.dp))
        Text(
          text =
            if (callState.isMicMuted) tr(lang, "Ztlumeno", "Muted")
            else tr(lang, "Mikrofon", "Mic"),
          fontWeight = FontWeight.Bold,
        )
      }

      if (canInviteMore) {
        Button(
          onClick = { showInvitePicker = !showInvitePicker },
          colors =
            ButtonDefaults.buttonColors(
              containerColor =
                if (showInvitePicker) palette.accent else Color.Black.copy(alpha = 0.72f),
              contentColor = if (showInvitePicker) palette.onAccent else Color.White,
            ),
          shape = RoundedCornerShape(24.dp),
          modifier =
            Modifier.heightIn(min = 50.dp)
              .border(1.dp, palette.accentBright.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
              .testTag("intercom_add_participant_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.PersonAdd,
            contentDescription = tr(lang, "Přidat účastníka", "Add participant"),
            tint = if (showInvitePicker) palette.onAccent else Color.White,
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = tr(lang, "Přidat", "Add"),
            fontWeight = FontWeight.Bold,
          )
        }
      }

      Button(
        onClick = onHangUp,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.heightIn(min = 50.dp).testTag("intercom_active_hangup"),
      ) {
        Icon(Icons.Rounded.CallEnd, contentDescription = null, tint = Color.White)
        Spacer(Modifier.width(8.dp))
        Text(
          text = tr(lang, "Ukončit hovor", "End Call"),
          color = Color.White,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun ParticipantVideoTile(
  participant: IntercomCallParticipant,
  canDropIndividually: Boolean,
  onDrop: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalDashPalette.current
  val lang = LocalAppLanguage.current
  val remoteBitmap =
    remember(participant.deviceId, participant.frameSeq) {
      participant.frameBytes?.let { bytes ->
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
      }
    }

  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .background(Color(0xFF0E1625))
        .border(
          1.dp,
          if (participant.isConnecting) Color(0xFFF59E0B).copy(alpha = 0.7f) else palette.surfaceBorder,
          RoundedCornerShape(12.dp),
        )
        .testTag("intercom_participant_tile_${participant.deviceId}"),
  ) {
    if (remoteBitmap != null && !participant.isConnecting) {
      Image(
        bitmap = remoteBitmap,
        contentDescription = tr(lang, "Kamera ${participant.name}", "${participant.name} camera"),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Icon(
          imageVector = if (participant.isConnecting) Icons.Rounded.Call else Icons.Rounded.Videocam,
          contentDescription = null,
          tint = if (participant.isConnecting) Color(0xFFF59E0B) else Color(0xFF93C5FD),
          modifier = Modifier.size(38.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
          text = participant.name,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
          text =
            if (participant.isConnecting) tr(lang, "Připojování…", "Calling…")
            else tr(lang, "Čekání na obraz…", "Waiting for video…"),
          style = MaterialTheme.typography.labelMedium,
          color = if (participant.isConnecting) Color(0xFFF59E0B) else Color(0xFFCBD5E1),
        )
      }
    }

    if (canDropIndividually) {
      Row(
        modifier =
          Modifier.align(Alignment.TopEnd)
            .padding(8.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.68f))
            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
            .padding(start = 10.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Box(
          modifier =
            Modifier.size(8.dp)
              .clip(CircleShape)
              .background(if (participant.isConnecting) Color(0xFFF59E0B) else Color(0xFF10B981))
        )
        Text(
          text = participant.name,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        IconButton(
          onClick = onDrop,
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = tr(lang, "Odpojit ${participant.name}", "Remove ${participant.name}"),
            tint = Color(0xFFEF4444),
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun SelfCameraGridTile(
  hasCameraPermission: Boolean,
  onLocalVideoFrame: (ByteArray) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalDashPalette.current
  val lang = LocalAppLanguage.current
  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .background(Color.Black)
        .border(1.5.dp, palette.accentBright.copy(alpha = 0.8f), RoundedCornerShape(12.dp)),
  ) {
    if (hasCameraPermission) {
      FrontCameraCapturePreview(
        onJpegFrame = onLocalVideoFrame,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.Videocam,
          contentDescription = null,
          tint = Color(0xFFCBD5E1),
        )
      }
    }
    Text(
      text = tr(lang, "Já (přední kamera)", "Me (front camera)"),
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Bold,
      color = Color.White,
      modifier =
        Modifier.align(Alignment.TopStart)
          .padding(8.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(Color.Black.copy(alpha = 0.65f))
          .padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}

@Composable
private fun FrontCameraCapturePreview(
  onJpegFrame: (ByteArray) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
  val previewView =
    remember {
      PreviewView(context).apply {
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        scaleType = PreviewView.ScaleType.FILL_CENTER
      }
    }
  var cameraUnavailable by remember { mutableStateOf(false) }
  var isLifecycleActive by
    remember(lifecycleOwner) {
      mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

  DisposableEffect(lifecycleOwner) {
    val observer =
      LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_RESUME -> {
            isLifecycleActive = true
            cameraUnavailable = false
          }
          Lifecycle.Event.ON_PAUSE -> {
            isLifecycleActive = false
          }
          else -> Unit
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
      isLifecycleActive = true
    }
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  DisposableEffect(lifecycleOwner, isLifecycleActive) {
    if (!isLifecycleActive) {
      return@DisposableEffect onDispose {}
    }
    cameraUnavailable = false
    val future = ProcessCameraProvider.getInstance(context)
    var provider: ProcessCameraProvider? = null
    val listener =
      Runnable {
        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@Runnable
        runCatching {
          val camProvider = future.get()
          provider = camProvider
          val selector =
            if (camProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
              CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
              CameraSelector.DEFAULT_BACK_CAMERA
            }
          val preview =
            Preview.Builder().build().also {
              it.surfaceProvider = previewView.surfaceProvider
            }
          val analyzer =
            ImageAnalysis.Builder()
              .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
              .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
              .build()

          var lastSentMs = 0L
          analyzer.setAnalyzer(analysisExecutor) { image ->
            try {
              val now = System.currentTimeMillis()
              if (now - lastSentMs >= 85L) { // ~12 fps smooth LAN video
                lastSentMs = now
                encodeRgbaImageProxyToJpeg(image)?.let(onJpegFrame)
              }
            } finally {
              image.close()
            }
          }

          camProvider.unbindAll()
          camProvider.bindToLifecycle(lifecycleOwner, selector, preview, analyzer)
        }.onFailure {
          cameraUnavailable = true
        }
      }
    future.addListener(listener, ContextCompat.getMainExecutor(context))

    onDispose {
      runCatching { provider?.unbindAll() }
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      analysisExecutor.shutdown()
    }
  }

  if (cameraUnavailable) {
    Box(
      modifier = modifier.background(Color(0xFF1A2233)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.Videocam,
        contentDescription = null,
        tint = Color(0xFFCBD5E1),
      )
    }
  } else {
    AndroidView(
      factory = { previewView },
      modifier = modifier,
    )
  }
}

private fun encodeRgbaImageProxyToJpeg(image: ImageProxy): ByteArray? {
  val plane = image.planes.firstOrNull() ?: return null
  val srcWidth = image.width
  val srcHeight = image.height
  if (srcWidth <= 0 || srcHeight <= 0) return null

  val pixelStride = plane.pixelStride.coerceAtLeast(4)
  val rowStride = plane.rowStride
  val rowBytes = srcWidth * 4
  val buffer = plane.buffer
  buffer.rewind()

  val tightBuffer: ByteBuffer =
    if (rowStride == rowBytes) {
      buffer
    } else {
      val dst = ByteArray(rowBytes * srcHeight)
      val rowTemp = ByteArray(rowStride)
      for (y in 0 until srcHeight) {
        val toRead = minOf(rowStride, buffer.remaining())
        if (toRead < rowBytes) break
        buffer.get(rowTemp, 0, toRead)
        System.arraycopy(rowTemp, 0, dst, y * rowBytes, rowBytes)
      }
      ByteBuffer.wrap(dst)
    }

  val fullBitmap = Bitmap.createBitmap(srcWidth, srcHeight, Bitmap.Config.ARGB_8888)
  fullBitmap.copyPixelsFromBuffer(tightBuffer)

  val maxDim = 320f
  val scale = minOf(1f, maxDim / maxOf(srcWidth, srcHeight).toFloat())
  val matrix =
    Matrix().apply {
      postScale(scale, scale)
      if (image.imageInfo.rotationDegrees != 0) {
        postRotate(image.imageInfo.rotationDegrees.toFloat())
      }
    }
  val scaledBitmap =
    Bitmap.createBitmap(fullBitmap, 0, 0, srcWidth, srcHeight, matrix, true)
  if (scaledBitmap !== fullBitmap) {
    fullBitmap.recycle()
  }

  return try {
    val out = ByteArrayOutputStream(16_384)
    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 55, out)
    out.toByteArray()
  } finally {
    scaledBitmap.recycle()
  }
}
