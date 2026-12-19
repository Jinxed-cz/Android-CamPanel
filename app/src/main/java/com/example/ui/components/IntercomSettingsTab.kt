package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.data.IntercomCallNotificationHelper
import com.example.model.DiscoveredIntercomPeer
import com.example.model.IntercomDndMath
import com.example.model.IntercomPeerLiveStatus
import com.example.model.IntercomRingtonePreset
import com.example.model.IntercomSettings
import com.example.model.MAX_INTERCOM_CONTACTS
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalDashPalette
import com.example.ui.theme.tr
import kotlin.math.roundToInt

/**
 * Settings tab for LAN Front-Camera Intercom:
 * - Device name & pairing password
 * - LAN discovery & password-verified pairing (up to 4 devices)
 * - Paired contacts ordering & removal
 * - DND duration slider (10 min .. 12 h .. ∞)
 * - Pleasant ringtone selection (+ preview playback) & volume slider
 * - Auto-answer switch
 */
@Composable
fun IntercomSettingsTab(
  settings: IntercomSettings,
  discoveredPeers: List<DiscoveredIntercomPeer>,
  peerStatuses: Map<String, IntercomPeerLiveStatus>,
  isScanning: Boolean,
  statusMessage: String?,
  onUserActivity: () -> Unit,
  onSaveDeviceName: (String) -> Unit,
  onSavePairingPassword: (String) -> Unit,
  onScanNetwork: () -> Unit,
  onPairWithPeer: (DiscoveredIntercomPeer, String, (Boolean, String) -> Unit) -> Unit,
  onReorderContact: (String, Int) -> Unit,
  onRemoveContact: (String) -> Unit,
  onUpdateDndDurationMinutes: (Int) -> Unit,
  onSelectRingtone: (IntercomRingtonePreset) -> Unit,
  onPreviewRingtone: (IntercomRingtonePreset, Int) -> Unit,
  onUpdateRingtoneVolume: (Int) -> Unit,
  onToggleAutoAnswer: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  onPauseInactivityTimer: (String, Boolean) -> Unit = { _, _ -> },
) {
  val palette = LocalDashPalette.current
  val lang = LocalAppLanguage.current
  val context = LocalContext.current

  var deviceNameDraft by remember(settings.deviceName) { mutableStateOf(settings.deviceName) }
  var passwordDraft by remember { mutableStateOf("") }
  var pairingTargetPeer by remember { mutableStateOf<DiscoveredIntercomPeer?>(null) }
  var pairFeedback by remember(statusMessage) { mutableStateOf(statusMessage) }

  val lifecycleOwner = LocalLifecycleOwner.current
  var permRefreshTick by remember { mutableIntStateOf(0) }
  DisposableEffect(lifecycleOwner) {
    val obs =
      LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_RESUME) {
          permRefreshTick++
        }
      }
    lifecycleOwner.lifecycle.addObserver(obs)
    onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
  }

  var hasHardwarePermissions by
    remember(permRefreshTick) {
      mutableStateOf(
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
          PackageManager.PERMISSION_GRANTED &&
          ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
          PackageManager.PERMISSION_GRANTED
      )
    }

  val permissionsLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
      hasHardwarePermissions =
        (results[Manifest.permission.CAMERA] == true ||
          ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
          PackageManager.PERMISSION_GRANTED) &&
          (results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED)
      permRefreshTick++
    }

  val textFieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedTextColor = palette.textPrimary,
      unfocusedTextColor = palette.textPrimary,
      focusedBorderColor = palette.accentBright,
      unfocusedBorderColor = palette.surfaceBorder,
      focusedLabelColor = palette.accentBright,
      unfocusedLabelColor = palette.textSecondary,
      cursorColor = palette.accentBright,
    )

  BoxWithConstraints(modifier = modifier) {
    val isNarrowPortrait = maxWidth < 620.dp
    val outerGap = 8.dp
    val cardPad = 10.dp

    val leftColumn: @Composable (Modifier) -> Unit = { colMod ->
      Column(modifier = colMod, verticalArrangement = Arrangement.spacedBy(outerGap)) {
        // 0. Camera & Mic permissions prompt if not granted
        if (!hasHardwarePermissions) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.statusWarning.copy(alpha = 0.16f))
                .border(1.dp, palette.statusWarning.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                .padding(cardPad),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.Videocam, contentDescription = null, tint = palette.statusWarning)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = tr(lang, "Povolit kameru a mikrofon", "Grant Camera & Microphone"),
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = tr(lang, "Vyžadováno pro videohovory interkomu", "Required for intercom video calls"),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
              )
            }
            Button(
              onClick = {
                onUserActivity()
                permissionsLauncher.launch(
                  arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                )
              },
              colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
              modifier = Modifier.heightIn(min = 48.dp).testTag("intercom_grant_permissions_button"),
            ) {
              Text(tr(lang, "Povolit", "Allow"), color = palette.onAccent, fontWeight = FontWeight.Bold)
            }
          }
        }

        // 0b. Overlay + Notification + Full-Screen Popup permission helper for auto-opening CamPanel
        val hasOverlayPerm =
          remember(settings.autoAnswerEnabled, permRefreshTick) {
            IntercomCallNotificationHelper.canDrawOverlaysCompat(context)
          }
        val hasNotifPerm =
          remember(settings.autoAnswerEnabled, permRefreshTick) {
            IntercomCallNotificationHelper.hasNotificationPermission(context)
          }
        val hasFullScreenPerm =
          remember(settings.autoAnswerEnabled, permRefreshTick) {
            IntercomCallNotificationHelper.canUseFullScreenIntentCompat(context)
          }
        if (!hasOverlayPerm || !hasNotifPerm || !hasFullScreenPerm) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.accent.copy(alpha = 0.14f))
                .border(1.dp, palette.accentBright.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                .padding(cardPad),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.Call, contentDescription = null, tint = palette.accentBright)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text =
                  if (!hasOverlayPerm) {
                    tr(
                      lang,
                      "Povolit zobrazení přes jiné aplikace",
                      "Allow Display Over Other Apps",
                    )
                  } else {
                    tr(
                      lang,
                      "Povolit oznámení hovoru přes jiné aplikace",
                      "Allow Call Popup Notifications",
                    )
                  },
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text =
                  if (!hasOverlayPerm) {
                    tr(
                      lang,
                      "Nutné pro automatické otevření okna s kamerou při auto-přijetí (na Xiaomi/MIUI povolte také vyskakovací okna na pozadí).",
                      "Required to auto-open the video call window over active apps on Auto-Answer.",
                    )
                  } else {
                    tr(
                      lang,
                      "Zobrazí okno volajícího i na zamčené obrazovce nebo při práci v jiné aplikaci.",
                      "Shows caller screen on lock screen or while using another app.",
                    )
                  },
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
              )
            }
            Button(
              onClick = {
                onUserActivity()
                when {
                  !hasOverlayPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                    runCatching {
                      val intent =
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                          data = Uri.fromParts("package", context.packageName, null)
                        }
                      context.startActivity(intent)
                    }
                  }
                  !hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    permissionsLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                  }
                  !hasFullScreenPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                    runCatching {
                      val intent =
                        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                          data = Uri.fromParts("package", context.packageName, null)
                        }
                      context.startActivity(intent)
                    }
                  }
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
              modifier = Modifier.heightIn(min = 48.dp).testTag("intercom_popup_permission_button"),
            ) {
              Text(tr(lang, "Povolit", "Enable"), color = palette.onAccent, fontWeight = FontWeight.Bold)
            }
          }
        }

        // 1. Device Name & Pairing Password
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(palette.surfaceElevated.copy(alpha = 0.6f))
              .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
              .padding(cardPad),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.Badge, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(17.dp))
            Text(
              text = tr(lang, "Identita a párovací heslo", "Device Identity & Password"),
              style = MaterialTheme.typography.titleMedium,
              fontSize = 15.sp,
              color = palette.textPrimary,
              fontWeight = FontWeight.Bold,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            OutlinedTextField(
              value = deviceNameDraft,
              onValueChange = {
                onUserActivity()
                deviceNameDraft = it.take(28)
              },
              label = { Text(tr(lang, "Název zařízení", "Device Name")) },
              singleLine = true,
              colors = textFieldColors,
              modifier = Modifier.weight(1f).testTag("intercom_device_name_input"),
            )
            Button(
              onClick = {
                onUserActivity()
                onSaveDeviceName(deviceNameDraft)
              },
              colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
              modifier = Modifier.height(52.dp).testTag("intercom_save_name_button"),
            ) {
              Text(tr(lang, "Uložit", "Save"), color = palette.onAccent, fontWeight = FontWeight.Bold)
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            OutlinedTextField(
              value = passwordDraft,
              onValueChange = {
                onUserActivity()
                passwordDraft = it.take(32)
              },
              label = {
                Text(
                  if (settings.hasPairingPassword) {
                    tr(lang, "Nové heslo k připojení (nastaveno)", "New pairing password (set)")
                  } else {
                    tr(lang, "Heslo k připojení", "Pairing password")
                  }
                )
              },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              colors = textFieldColors,
              modifier = Modifier.weight(1f).testTag("intercom_pairing_password_input"),
            )
            Button(
              onClick = {
                onUserActivity()
                if (passwordDraft.isNotBlank()) {
                  onSavePairingPassword(passwordDraft)
                  passwordDraft = ""
                }
              },
              enabled = passwordDraft.isNotBlank(),
              colors = ButtonDefaults.buttonColors(containerColor = palette.statusSuccess),
              modifier = Modifier.height(52.dp).testTag("intercom_save_password_button"),
            ) {
              Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(tr(lang, "Nastavit", "Set"), color = Color.White, fontWeight = FontWeight.Bold)
            }
          }
          Text(
            text =
              if (settings.hasPairingPassword) {
                tr(
                  lang,
                  "Heslo je aktivní. Ostatní panely se připojí pouze se shodným heslem.",
                  "Password active. Other panels can pair only with the matching password.",
                )
              } else {
                tr(
                  lang,
                  "Nastavte heslo alespoň na jednom zařízení, pod kterým se ostatní spárují.",
                  "Set a pairing password on at least one panel so others can pair with it.",
                )
              },
            style = MaterialTheme.typography.labelSmall,
            color = if (settings.hasPairingPassword) palette.statusSuccess else palette.statusWarning,
          )
        }

        // 2. Network Intercom Discovery
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(palette.surfaceElevated.copy(alpha = 0.6f))
              .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
              .padding(cardPad),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(17.dp))
              Text(
                text = tr(lang, "Vyhledat interkomy v síti", "LAN Intercom Discovery"),
                style = MaterialTheme.typography.titleMedium,
                fontSize = 15.sp,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Button(
              onClick = {
                onUserActivity()
                onScanNetwork()
              },
              enabled = !isScanning,
              colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
              modifier = Modifier.heightIn(min = 48.dp).testTag("intercom_scan_lan_button"),
            ) {
              if (isScanning) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.onAccent)
              } else {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.onAccent, modifier = Modifier.size(16.dp))
              }
              Spacer(Modifier.width(5.dp))
              Text(tr(lang, "Hledat", "Scan"), color = palette.onAccent, fontWeight = FontWeight.Bold)
            }
          }

          if (!pairFeedback.isNullOrBlank()) {
            Text(
              text = pairFeedback!!,
              style = MaterialTheme.typography.labelSmall,
              color = palette.accentBright,
            )
          }

          if (discoveredPeers.isEmpty()) {
            Text(
              text =
                tr(
                  lang,
                  "Žádné jiné panely zatím nenalezeny na Wi-Fi. Ujistěte se, že mají zapnutý Interkom.",
                  "No other panels found on Wi-Fi yet. Ensure Intercom is enabled on target panels.",
                ),
              style = MaterialTheme.typography.labelSmall,
              color = palette.textSecondary,
            )
          } else {
            discoveredPeers.forEach { peer ->
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(10.dp)
                      .clip(CircleShape)
                      .background(if (!peer.isDnd) palette.statusSuccess else palette.statusDanger)
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = peer.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${peer.ipAddress}:${peer.port}",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = palette.textSecondary,
                  )
                }
                if (peer.isPaired) {
                  Text(
                    text = tr(lang, "Spárováno", "Paired"),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.statusSuccess,
                    fontWeight = FontWeight.Bold,
                    modifier =
                      Modifier.clip(RoundedCornerShape(6.dp))
                        .background(palette.statusSuccess.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                } else {
                  OutlinedButton(
                    onClick = {
                      onUserActivity()
                      pairingTargetPeer = peer
                    },
                    enabled = settings.contacts.size < MAX_INTERCOM_CONTACTS,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("intercom_pair_peer_${peer.deviceId}"),
                  ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.accentBright)
                    Spacer(Modifier.width(4.dp))
                    Text(tr(lang, "Spárovat", "Pair"), fontWeight = FontWeight.Bold, color = palette.textPrimary)
                  }
                }
              }
            }
          }
        }

        // 3. Paired Contacts & Ordering (Up to 4)
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(palette.surfaceElevated.copy(alpha = 0.6f))
              .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
              .padding(cardPad),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text =
              tr(
                lang,
                "Spárované interkomy a pořadí (${settings.contacts.size}/$MAX_INTERCOM_CONTACTS)",
                "Paired Intercoms & Order (${settings.contacts.size}/$MAX_INTERCOM_CONTACTS)",
              ),
            style = MaterialTheme.typography.titleMedium,
            fontSize = 15.sp,
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold,
          )

          val ordered = settings.contacts.sortedBy { it.orderIndex }
          if (ordered.isEmpty()) {
            Text(
              text = tr(lang, "Zatím žádná spárovaná zařízení.", "No paired devices yet."),
              style = MaterialTheme.typography.labelSmall,
              color = palette.textSecondary,
            )
          } else {
            ordered.forEachIndexed { idx, contact ->
              val live = peerStatuses[contact.deviceId]
              val isGreen = live?.isAvailableForCall == true
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  modifier =
                    Modifier.size(10.dp)
                      .clip(CircleShape)
                      .background(if (isGreen) palette.statusSuccess else palette.statusDanger)
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${idx + 1}. ${contact.name}",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = contact.ipAddress,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = palette.textSecondary,
                  )
                }
                IconButton(
                  onClick = {
                    onUserActivity()
                    onReorderContact(contact.deviceId, -1)
                  },
                  enabled = idx > 0,
                  modifier = Modifier.size(48.dp).testTag("intercom_move_up_${contact.deviceId}"),
                ) {
                  Icon(
                    Icons.Rounded.ArrowUpward,
                    contentDescription = tr(lang, "Posunout výš", "Move up"),
                    tint = if (idx > 0) palette.textPrimary else palette.textSecondary.copy(alpha = 0.35f),
                  )
                }
                IconButton(
                  onClick = {
                    onUserActivity()
                    onReorderContact(contact.deviceId, +1)
                  },
                  enabled = idx < ordered.lastIndex,
                  modifier = Modifier.size(48.dp).testTag("intercom_move_down_${contact.deviceId}"),
                ) {
                  Icon(
                    Icons.Rounded.ArrowDownward,
                    contentDescription = tr(lang, "Posunout níž", "Move down"),
                    tint = if (idx < ordered.lastIndex) palette.textPrimary else palette.textSecondary.copy(alpha = 0.35f),
                  )
                }
                IconButton(
                  onClick = {
                    onUserActivity()
                    onRemoveContact(contact.deviceId)
                  },
                  modifier = Modifier.size(48.dp).testTag("intercom_remove_${contact.deviceId}"),
                ) {
                  Icon(
                    Icons.Rounded.Delete,
                    contentDescription = tr(lang, "Odebrat", "Remove"),
                    tint = palette.statusDanger,
                  )
                }
              }
            }
          }
        }
      }
    }

    val rightColumn: @Composable (Modifier) -> Unit = { colMod ->
      Column(modifier = colMod, verticalArrangement = Arrangement.spacedBy(outerGap)) {
        // 4. DND Duration Slider (10 min .. 12 h .. ∞) & Auto-Answer
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(palette.surfaceElevated.copy(alpha = 0.6f))
              .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
              .padding(cardPad),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Rounded.DoNotDisturbOn, contentDescription = null, tint = palette.statusDanger, modifier = Modifier.size(17.dp))
              Text(
                text = tr(lang, "Trvání režimu Nerušit", "Do Not Disturb Duration"),
                style = MaterialTheme.typography.titleMedium,
                fontSize = 15.sp,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
              )
            }
            Text(
              text = IntercomDndMath.formatDurationLabel(settings.dndDurationMinutes, lang),
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp,
              color = palette.accentBright,
            )
          }

          val sliderIndex = IntercomDndMath.sliderIndexForDuration(settings.dndDurationMinutes)
          Slider(
            value = sliderIndex.toFloat(),
            onValueChange = { raw ->
              onUserActivity()
              val stepIdx = raw.roundToInt().coerceIn(0, IntercomDndMath.LAST_SLIDER_INDEX)
              onUpdateDndDurationMinutes(IntercomDndMath.durationForSliderIndex(stepIdx))
            },
            valueRange = 0f..IntercomDndMath.LAST_SLIDER_INDEX.toFloat(),
            steps = IntercomDndMath.LAST_SLIDER_INDEX - 1,
            colors =
              SliderDefaults.colors(
                thumbColor = palette.accentBright,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.surfaceBorder,
              ),
            modifier = Modifier.fillMaxWidth().testTag("intercom_dnd_duration_slider"),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("10 min", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            Text(tr(lang, "6 hod", "6 h"), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            Text(tr(lang, "12 hod", "12 h"), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            Text("∞", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.accentBright)
          }

          HorizontalDivider(color = palette.surfaceBorder)

          Row(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable {
                  onUserActivity()
                  onToggleAutoAnswer(!settings.autoAnswerEnabled)
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Rounded.Call, contentDescription = null, tint = palette.statusSuccess, modifier = Modifier.size(18.dp))
              Column {
                Text(
                  text = tr(lang, "Automatické přijetí hovoru", "Auto-Answer Incoming Calls"),
                  style = MaterialTheme.typography.labelLarge,
                  color = palette.textPrimary,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text =
                    tr(
                      lang,
                      "Okamžitě spojí příchozí hovor od spárovaného interkomu",
                      "Immediately connects calls from paired intercoms without tapping",
                    ),
                  style = MaterialTheme.typography.labelSmall,
                  color = palette.textSecondary,
                )
              }
            }
            Switch(
              checked = settings.autoAnswerEnabled,
              onCheckedChange = {
                onUserActivity()
                onToggleAutoAnswer(it)
              },
              colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.statusSuccess),
              modifier = Modifier.testTag("intercom_auto_answer_switch"),
            )
          }
        }

        // 5. Pleasant Ringtone Selection & Ringtone Volume
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(palette.surfaceElevated.copy(alpha = 0.6f))
              .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
              .padding(cardPad),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(17.dp))
            Text(
              text = tr(lang, "Příjemný vyzváněcí tón", "Pleasant Ringtone"),
              style = MaterialTheme.typography.titleMedium,
              fontSize = 15.sp,
              color = palette.textPrimary,
              fontWeight = FontWeight.Bold,
            )
          }

          IntercomRingtonePreset.entries.forEach { preset ->
            val selected = settings.ringtonePreset == preset
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (selected) palette.accent.copy(alpha = 0.22f) else palette.surface)
                  .border(
                    1.dp,
                    if (selected) palette.accentBright else palette.surfaceBorder,
                    RoundedCornerShape(8.dp),
                  )
                  .clickable {
                    onUserActivity()
                    onSelectRingtone(preset)
                  }
                  .padding(horizontal = 8.dp, vertical = 4.dp)
                  .testTag("intercom_ringtone_${preset.id}"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(16.dp))
              } else {
                Spacer(Modifier.width(16.dp))
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = preset.labelFor(lang),
                  style = MaterialTheme.typography.labelLarge,
                  color = palette.textPrimary,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  maxLines = 1,
                )
                Text(
                  text = preset.subtitleFor(lang),
                  style = MaterialTheme.typography.labelSmall,
                  color = palette.textSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              IconButton(
                onClick = {
                  onUserActivity()
                  onPreviewRingtone(preset, settings.ringtoneVolumePercent)
                },
                modifier = Modifier.size(48.dp).testTag("intercom_preview_${preset.id}"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = tr(lang, "Přehrát ukázku", "Preview ringtone"),
                  tint = palette.accentBright,
                )
              }
            }
          }

          HorizontalDivider(color = palette.surfaceBorder)

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = palette.accentBright, modifier = Modifier.size(17.dp))
              Text(
                text = tr(lang, "Hlasitost vyzvánění", "Ringtone Volume"),
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
              )
            }
            Text(
              text = "${settings.ringtoneVolumePercent}%",
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold,
              color = palette.accentBright,
            )
          }
          Slider(
            value = settings.ringtoneVolumePercent.toFloat(),
            onValueChange = {
              onUserActivity()
              onUpdateRingtoneVolume(it.roundToInt().coerceIn(0, 100))
            },
            valueRange = 0f..100f,
            colors =
              SliderDefaults.colors(
                thumbColor = palette.accentBright,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.surfaceBorder,
              ),
            modifier = Modifier.fillMaxWidth().testTag("intercom_ringtone_volume_slider"),
          )
        }
      }
    }

    if (isNarrowPortrait) {
      Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(outerGap),
      ) {
        leftColumn(Modifier.fillMaxWidth())
        rightColumn(Modifier.fillMaxWidth())
      }
    } else {
      Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(outerGap),
      ) {
        leftColumn(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()))
        rightColumn(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()))
      }
    }
  }

  pairingTargetPeer?.let { target ->
    PairWithPasswordDialog(
      peer = target,
      onPauseInactivityTimer = onPauseInactivityTimer,
      onDismiss = { pairingTargetPeer = null },
      onConfirmPair = { enteredPassword, setBusy, setError ->
        setBusy(true)
        onPairWithPeer(target, enteredPassword) { ok, msg ->
          setBusy(false)
          if (ok) {
            pairFeedback = msg
            pairingTargetPeer = null
          } else {
            setError(msg)
          }
        }
      },
    )
  }
}

@Composable
private fun PairWithPasswordDialog(
  peer: DiscoveredIntercomPeer,
  onPauseInactivityTimer: (String, Boolean) -> Unit,
  onDismiss: () -> Unit,
  onConfirmPair: (String, (Boolean) -> Unit, (String) -> Unit) -> Unit,
) {
  DisposableEffect(peer.deviceId) {
    onPauseInactivityTimer("intercom_pair_dialog", true)
    onDispose { onPauseInactivityTimer("intercom_pair_dialog", false) }
  }
  val palette = LocalDashPalette.current
  val lang = LocalAppLanguage.current
  var password by remember { mutableStateOf("") }
  var isBusy by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  Dialog(onDismissRequest = { if (!isBusy) onDismiss() }) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .widthIn(max = 420.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(palette.surface)
          .border(1.dp, palette.surfaceBorder, RoundedCornerShape(14.dp))
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = tr(lang, "Spárovat s ${peer.name}", "Pair with ${peer.name}"),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = palette.textPrimary,
      )
      Text(
        text =
          tr(
            lang,
            "Zadejte párovací heslo nastavené na zařízení ${peer.name} (${peer.ipAddress}).",
            "Enter the pairing password configured on ${peer.name} (${peer.ipAddress}).",
          ),
        style = MaterialTheme.typography.bodySmall,
        color = palette.textSecondary,
      )
      OutlinedTextField(
        value = password,
        onValueChange = {
          password = it.take(32)
          errorText = null
        },
        label = { Text(tr(lang, "Heslo k připojení", "Pairing password")) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedBorderColor = palette.accentBright,
            unfocusedBorderColor = palette.surfaceBorder,
            focusedLabelColor = palette.accentBright,
            unfocusedLabelColor = palette.textSecondary,
            cursorColor = palette.accentBright,
          ),
        modifier = Modifier.fillMaxWidth().testTag("intercom_pair_dialog_password"),
      )
      if (!errorText.isNullOrBlank()) {
        Text(text = errorText!!, style = MaterialTheme.typography.labelSmall, color = palette.statusDanger)
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(onClick = onDismiss, enabled = !isBusy, modifier = Modifier.heightIn(min = 48.dp)) {
          Text(tr(lang, "Zrušit", "Cancel"), color = palette.textSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Button(
          onClick = {
            onConfirmPair(password, { isBusy = it }, { errorText = it })
          },
          enabled = !isBusy && password.isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = palette.statusSuccess),
          modifier = Modifier.heightIn(min = 48.dp).testTag("intercom_pair_dialog_confirm"),
        ) {
          if (isBusy) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
          } else {
            Text(tr(lang, "Spárovat", "Pair"), color = Color.White, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}
