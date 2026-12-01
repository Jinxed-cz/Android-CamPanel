package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.net.wifi.WifiManager
import android.os.Build
import com.example.model.AppLanguage
import com.example.model.DiscoveredIntercomPeer
import com.example.model.INTERCOM_DEFAULT_TCP_PORT
import com.example.model.INTERCOM_DISCOVERY_UDP_PORT
import com.example.model.IncomingJoinRequest
import com.example.model.IntercomCallParticipant
import com.example.model.IntercomCallPhase
import com.example.model.IntercomCallState
import com.example.model.IntercomContact
import com.example.model.IntercomContactListMath
import com.example.model.IntercomPairingCrypto
import com.example.model.IntercomPeerLiveStatus
import com.example.model.IntercomRelayCodec
import com.example.model.IntercomRingtonePreset
import com.example.model.IntercomSettings
import com.example.model.MAX_CONFERENCE_REMOTE_PEERS
import com.example.model.MAX_INTERCOM_CONTACTS
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Full-duplex LAN Intercom engine supporting:
 * - UDP LAN broadcast discovery & live availability / DND status heartbeats (zero password broadcast)
 * - TCP HMAC-SHA256 challenge-response pairing and mutual call authorization
 * - 1:1 and multi-party conference calls (up to 4 devices) with star-relay audio/video forwarding
 *   so all participants see and hear one another simultaneously
 * - Background incoming & auto-answered call notifications with FullScreenIntent popup
 */
class IntercomEngine private constructor(context: Context) {

  companion object {
    private const val PROTOCOL_VERSION = 1
    private const val CONF_CAPABILITY_TAG = "CONF=1"
    private const val PEER_STALE_TIMEOUT_MS = 9_000L
    private const val BEACON_INTERVAL_MS = 2_400L
    private const val AUDIO_SAMPLE_RATE = 16_000
    private const val MAX_CONTROL_LINE_BYTES = 4_096
    private const val MAX_VIDEO_FRAME_BYTES = 262_144
    private const val MAX_AUDIO_FRAME_BYTES = 8_192

    private const val FRAME_VIDEO_JPEG: Byte = 1
    private const val FRAME_AUDIO_PCM: Byte = 2
    private const val FRAME_HANGUP: Byte = 3
    private const val FRAME_RELAY_VIDEO: Byte = 4
    private const val FRAME_RELAY_AUDIO: Byte = 5
    private const val FRAME_RELAY_LEFT: Byte = 6

    @Volatile
    private var instance: IntercomEngine? = null

    fun getInstance(context: Context): IntercomEngine =
      instance ?: synchronized(this) {
        instance ?: IntercomEngine(context.applicationContext).also { instance = it }
      }
  }

  private val appContext: Context = context.applicationContext
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val ringtonePlayer = IntercomRingtonePlayer()

  @Volatile
  private var onSaveContactsCallback: suspend (List<IntercomContact>) -> Unit = {}

  @Volatile
  private var onCallTransitionActiveCallback: (Boolean) -> Unit = {}

  private val _callState = MutableStateFlow(IntercomCallState())
  val callState: StateFlow<IntercomCallState> = _callState.asStateFlow()

  private val _discoveredPeers = MutableStateFlow<List<DiscoveredIntercomPeer>>(emptyList())
  val discoveredPeers: StateFlow<List<DiscoveredIntercomPeer>> = _discoveredPeers.asStateFlow()

  private val _peerStatuses = MutableStateFlow<Map<String, IntercomPeerLiveStatus>>(emptyMap())
  val peerStatuses: StateFlow<Map<String, IntercomPeerLiveStatus>> = _peerStatuses.asStateFlow()

  private val _isScanning = MutableStateFlow(false)
  val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  private val observedPeersMap = ConcurrentHashMap<String, IntercomPeerLiveStatus>()
  private val frameSequence = AtomicLong(0L)
  private val callAudioActive = AtomicBoolean(false)

  private val stateLock = Any()
  private val participantsMap = LinkedHashMap<String, IntercomCallParticipant>()
  private val directSessions = ConcurrentHashMap<String, DirectPeerSession>()
  private val dialingSessions = ConcurrentHashMap<String, DialingOutgoingSession>()

  @Volatile
  private var callStartedAtMs: Long = 0L

  @Volatile
  private var currentPhase: IntercomCallPhase = IntercomCallPhase.IDLE

  @Volatile
  private var isMicMutedFlag: Boolean = false

  @Volatile
  private var pendingJoinReq: IncomingJoinRequest? = null

  @Volatile
  private var primaryCallWasReportedActive: Boolean = false

  @Volatile
  private var incomingSocket: Socket? = null

  @Volatile
  private var incomingDecisionDeferred: CompletableDeferred<Boolean>? = null

  @Volatile
  private var pendingJoinDeferred: Pair<String, CompletableDeferred<Boolean>>? = null

  @Volatile
  private var settings: IntercomSettings = IntercomSettings()

  @Volatile
  private var featureEnabled: Boolean = false

  @Volatile
  private var language: AppLanguage = AppLanguage.CS

  @Volatile
  private var localTcpPort: Int = INTERCOM_DEFAULT_TCP_PORT

  @Volatile
  private var serverSocket: ServerSocket? = null

  @Volatile
  private var udpSocket: DatagramSocket? = null

  private var multicastLock: WifiManager.MulticastLock? = null
  private val engineJobs: MutableList<Job> = mutableListOf()
  private var micCaptureJob: Job? = null
  private var prevAudioMode: Int? = null
  private var prevSpeakerphone: Boolean? = null

  private data class RelayPacket(
    val frameType: Byte,
    val originId: String,
    val originName: String,
    val data: ByteArray,
  )

  private data class DialingOutgoingSession(
    val peerDeviceId: String,
    val socket: Socket,
    val job: Job,
    @Volatile var cancelled: Boolean = false,
  )

  private class DirectPeerSession(
    val peerDeviceId: String,
    val peerName: String,
    val peerIp: String,
    val socket: Socket,
    val input: DataInputStream,
    val output: DataOutputStream,
    val supportsRelay: Boolean,
  ) {
    val writeLock = Any()
    val audioOutQueue = Channel<ByteArray>(capacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val videoOutQueue = Channel<ByteArray>(capacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val relayOutQueue = Channel<RelayPacket>(capacity = 24, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val relayedAudioTracks = ConcurrentHashMap<String, AudioTrack>()
    val relayedPeerIds = ConcurrentHashMap.newKeySet<String>()
    val mediaJobs = mutableListOf<Job>()
    val closed = AtomicBoolean(false)
  }

  fun attachCallbacks(
    onSaveContacts: suspend (List<IntercomContact>) -> Unit,
    onCallTransitionActive: (Boolean) -> Unit,
  ) {
    onSaveContactsCallback = onSaveContacts
    onCallTransitionActiveCallback = onCallTransitionActive
  }

  fun updateConfiguration(
    enabled: Boolean,
    intercomSettings: IntercomSettings,
    appLanguage: AppLanguage,
  ) {
    val wasEnabled = featureEnabled
    featureEnabled = enabled
    settings = intercomSettings
    language = appLanguage
    refreshPeerViews()

    if (enabled && !wasEnabled) {
      startNetworkServices()
    } else if (!enabled && wasEnabled) {
      hangUpCall()
      stopNetworkServices()
    }
  }

  fun previewRingtone(preset: IntercomRingtonePreset, volumePercent: Int) {
    ringtonePlayer.playPreview(preset, volumePercent)
  }

  fun stopRingtonePreview() {
    if (_callState.value.phase != IntercomCallPhase.INCOMING_RINGING) {
      ringtonePlayer.stop()
    }
  }

  fun scanNetworkNow() {
    if (!featureEnabled) return
    scope.launch {
      _isScanning.value = true
      sendBeaconBurst()
      delay(1_200L)
      pruneStalePeers()
      refreshPeerViews()
      _isScanning.value = false
    }
  }

  fun clearStatusBanner() {
    _statusBanner.value = null
  }

  /**
   * Pairs with a discovered LAN intercom using the pairing password entered by the user.
   * Performs mutual HMAC-SHA256 challenge-response without ever sending the password over LAN.
   */
  suspend fun pairWithPeer(
    peer: DiscoveredIntercomPeer,
    passwordPlaintext: String,
  ): Result<IntercomContact> =
    withContext(Dispatchers.IO) {
      val currentSettings = settings
      val localId = currentSettings.localDeviceId
      if (localId.isBlank()) {
        return@withContext Result.failure(
          IllegalStateException(
            if (language == AppLanguage.EN) "Device ID is not initialized" else "ID zařízení není inicializováno"
          )
        )
      }
      if (passwordPlaintext.isBlank()) {
        return@withContext Result.failure(
          IllegalArgumentException(
            if (language == AppLanguage.EN) "Enter pairing password" else "Zadejte heslo k připojení"
          )
        )
      }
      val alreadyExists = currentSettings.contacts.any { it.deviceId == peer.deviceId }
      if (!alreadyExists && currentSettings.contacts.size >= MAX_INTERCOM_CONTACTS) {
        return@withContext Result.failure(
          IllegalStateException(
            if (language == AppLanguage.EN) "Maximum 4 intercom devices can be paired"
            else "Lze spárovat maximálně 4 interkomy současně"
          )
        )
      }
      if (peer.port !in 1..65535 || peer.ipAddress.isBlank()) {
        return@withContext Result.failure(
          IllegalArgumentException(
            if (language == AppLanguage.EN) "Invalid peer network address" else "Neplatná síťová adresa zařízení"
          )
        )
      }

      val candidateHash = IntercomPairingCrypto.hashPassword(passwordPlaintext)
      val clientNonce = IntercomPairingCrypto.generateNonceHex()
      val localName =
        IntercomPairingCrypto.sanitizeDeviceName(
          currentSettings.deviceName,
          Build.MODEL ?: "Panel",
        )

      val socket = Socket()
      try {
        socket.soTimeout = 6_000
        socket.connect(InetSocketAddress(peer.ipAddress, peer.port), 4_500)
        val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
        val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))

        writeControlLine(output, "PAIR_HELLO|$localId|$localName|$localTcpPort|$clientNonce")
        val challengeParts = (readControlLine(input) ?: "").split("|")
        if (challengeParts.firstOrNull() == "PAIR_ERR") {
          val reason = mapPairingError(challengeParts.getOrNull(1).orEmpty())
          return@withContext Result.failure(IllegalStateException(reason))
        }
        if (challengeParts.size < 4 || challengeParts[0] != "PAIR_CHALLENGE") {
          return@withContext Result.failure(
            IllegalStateException(
              if (language == AppLanguage.EN) "Unexpected pairing handshake response"
              else "Neplatná odpověď při párování"
            )
          )
        }
        val remoteId = challengeParts[1]
        val remoteName = IntercomPairingCrypto.sanitizeDeviceName(challengeParts[2], peer.name)
        val serverNonce = challengeParts[3]

        val proof =
          IntercomPairingCrypto.computeHmacHex(
            candidateHash,
            "PAIR:$localId:$remoteId:$clientNonce:$serverNonce",
          )
        writeControlLine(output, "PAIR_VERIFY|$proof")

        val replyParts = (readControlLine(input) ?: "").split("|")
        if (replyParts.firstOrNull() != "PAIR_OK") {
          val reason = mapPairingError(replyParts.getOrNull(1).orEmpty())
          return@withContext Result.failure(IllegalStateException(reason))
        }
        val serverAck = replyParts.getOrNull(1).orEmpty()
        val ackValid =
          IntercomPairingCrypto.verifyHmacHex(
            candidateHash,
            "PAIR_ACK:$remoteId:$localId:$clientNonce:$serverNonce",
            serverAck,
          )
        if (!ackValid) {
          return@withContext Result.failure(
            IllegalStateException(
              if (language == AppLanguage.EN) "Mutual verification failed"
              else "Vzájemné ověření hesla selhalo"
            )
          )
        }

        val pairKeyHex = IntercomPairingCrypto.derivePairKeyHex(candidateHash, localId, remoteId)
        val contact =
          IntercomContact(
            deviceId = remoteId,
            name = remoteName,
            ipAddress = peer.ipAddress,
            port = peer.port,
            pairKeyHex = pairKeyHex,
            orderIndex = currentSettings.contacts.size,
          )
        val updatedContacts = IntercomContactListMath.upsertPairedContact(currentSettings.contacts, contact)
        onSaveContactsCallback(updatedContacts)
        return@withContext Result.success(contact)
      } catch (e: Exception) {
        return@withContext Result.failure(e)
      } finally {
        runCatching { socket.close() }
      }
    }

  fun startOutgoingCall(contact: IntercomContact) {
    if (!featureEnabled || !contact.isPaired) return
    val phase = synchronized(stateLock) { currentPhase }
    if (phase == IntercomCallPhase.IN_CALL) {
      inviteContactToActiveCall(contact)
      return
    }
    if (phase != IntercomCallPhase.IDLE) return

    val resolved = resolveReachableTarget(contact) ?: return
    val (targetIp, targetPort) = resolved

    synchronized(stateLock) {
      if (currentPhase != IntercomCallPhase.IDLE) return
      participantsMap.clear()
      participantsMap[contact.deviceId] =
        IntercomCallParticipant(
          deviceId = contact.deviceId,
          name = contact.name,
          ipAddress = targetIp,
          isDirectConnection = true,
          isConnecting = true,
        )
      currentPhase = IntercomCallPhase.OUTGOING_RINGING
      isMicMutedFlag = false
      callStartedAtMs = 0L
      pendingJoinReq = null
      publishCallStateLocked()
    }
    notifyCallActiveTransitionIfNeeded(true)
    dialPeerInternal(contact, targetIp, targetPort, isJoiningExistingCall = false)
  }

  fun inviteContactToActiveCall(contact: IntercomContact) {
    if (!featureEnabled || !contact.isPaired) return
    synchronized(stateLock) {
      if (currentPhase != IntercomCallPhase.IN_CALL) return
      if (participantsMap.size >= MAX_CONFERENCE_REMOTE_PEERS) return
      if (participantsMap.containsKey(contact.deviceId)) return
    }
    val resolved = resolveReachableTarget(contact) ?: return
    val (targetIp, targetPort) = resolved

    synchronized(stateLock) {
      if (currentPhase != IntercomCallPhase.IN_CALL) return
      if (participantsMap.size >= MAX_CONFERENCE_REMOTE_PEERS) return
      if (participantsMap.containsKey(contact.deviceId)) return
      participantsMap[contact.deviceId] =
        IntercomCallParticipant(
          deviceId = contact.deviceId,
          name = contact.name,
          ipAddress = targetIp,
          isDirectConnection = true,
          isConnecting = true,
        )
      publishCallStateLocked()
    }
    dialPeerInternal(contact, targetIp, targetPort, isJoiningExistingCall = true)
  }

  private fun resolveReachableTarget(contact: IntercomContact): Pair<String, Int>? {
    val live = observedPeersMap[contact.deviceId]
    val targetIp = live?.ipAddress?.takeIf { it.isNotBlank() } ?: contact.ipAddress
    val targetPort = live?.port?.takeIf { it in 1..65535 } ?: contact.port
    if (live == null || (System.currentTimeMillis() - live.lastSeenMs) > PEER_STALE_TIMEOUT_MS) {
      _statusBanner.value =
        if (language == AppLanguage.EN) "${contact.name} is offline"
        else "${contact.name} není dostupný"
      return null
    }
    if (live.isDnd) {
      _statusBanner.value =
        if (language == AppLanguage.EN) "${contact.name} is in Do Not Disturb"
        else "${contact.name} má režim Nerušit"
      return null
    }
    return targetIp to targetPort
  }

  private fun dialPeerInternal(
    contact: IntercomContact,
    targetIp: String,
    targetPort: Int,
    isJoiningExistingCall: Boolean,
  ) {
    val socket = Socket()
    val dialSession = DialingOutgoingSession(peerDeviceId = contact.deviceId, socket = socket, job = Job())
    val job =
      scope.launch {
        val localId = settings.localDeviceId
        val localName =
          IntercomPairingCrypto.sanitizeDeviceName(settings.deviceName, Build.MODEL ?: "Panel")
        val clientNonce = IntercomPairingCrypto.generateNonceHex()
        try {
          socket.tcpNoDelay = true
          socket.soTimeout = 7_000
          socket.connect(InetSocketAddress(targetIp, targetPort), 4_500)
          val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
          val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))

          writeControlLine(output, "CALL_HELLO|$localId|$localName|$clientNonce|$CONF_CAPABILITY_TAG")
          val challengeParts = (readControlLine(input) ?: "").split("|")
          if (challengeParts.firstOrNull() == "CALL_ERR") {
            handleOutgoingDialFailure(
              contact.deviceId,
              mapCallError(challengeParts.getOrNull(1).orEmpty()),
              socket,
            )
            return@launch
          }
          if (challengeParts.size < 3 || challengeParts[0] != "CALL_CHALLENGE") {
            handleOutgoingDialFailure(
              contact.deviceId,
              if (language == AppLanguage.EN) "Connection failed" else "Spojení se nezdařilo",
              socket,
            )
            return@launch
          }
          val remoteId = challengeParts[1]
          val serverNonce = challengeParts[2]
          val authHmac =
            IntercomPairingCrypto.computeHmacHex(
              contact.pairKeyHex,
              "CALL:$localId:$remoteId:$clientNonce:$serverNonce",
            )
          writeControlLine(output, "CALL_AUTH|$authHmac")

          socket.soTimeout = 35_000
          while (isActive && !dialSession.cancelled) {
            val line = readControlLine(input)
            if (line == null) {
              handleOutgoingDialFailure(contact.deviceId, null, socket)
              return@launch
            }
            val parts = line.split("|")
            when (parts.firstOrNull()) {
              "CALL_RINGING" -> Unit
              "CALL_ACCEPT" -> {
                if (dialSession.cancelled) {
                  runCatching { writeHangupFrame(output) }
                  handleOutgoingDialFailure(contact.deviceId, null, socket)
                  return@launch
                }
                val peerSupportsRelay = parts.drop(1).any { it == CONF_CAPABILITY_TAG }
                dialingSessions.remove(contact.deviceId)
                joinActivePeerSession(
                  socket = socket,
                  input = input,
                  output = output,
                  peerId = contact.deviceId,
                  peerName = contact.name,
                  peerIp = targetIp,
                  supportsRelay = peerSupportsRelay,
                )
                return@launch
              }
              "CALL_BUSY_DND" -> {
                handleOutgoingDialFailure(
                  contact.deviceId,
                  if (language == AppLanguage.EN) "${contact.name} is in Do Not Disturb"
                  else "${contact.name} má režim Nerušit",
                  socket,
                )
                return@launch
              }
              "CALL_BUSY_IN_CALL" -> {
                handleOutgoingDialFailure(
                  contact.deviceId,
                  if (language == AppLanguage.EN) "${contact.name} is in another call"
                  else "${contact.name} právě telefonuje",
                  socket,
                )
                return@launch
              }
              "CALL_REJECT" -> {
                handleOutgoingDialFailure(
                  contact.deviceId,
                  if (isJoiningExistingCall) {
                    if (language == AppLanguage.EN) "${contact.name} declined" else "${contact.name} hovor odmítl"
                  } else {
                    if (language == AppLanguage.EN) "Call declined" else "Hovor odmítnut"
                  },
                  socket,
                )
                return@launch
              }
              "CALL_ERR" -> {
                handleOutgoingDialFailure(
                  contact.deviceId,
                  mapCallError(parts.getOrNull(1).orEmpty()),
                  socket,
                )
                return@launch
              }
            }
          }
          handleOutgoingDialFailure(contact.deviceId, null, socket)
        } catch (_: Exception) {
          val msg =
            if (!dialSession.cancelled) {
              if (language == AppLanguage.EN) "Unable to reach ${contact.name}"
              else "Nelze se spojit s ${contact.name}"
            } else {
              null
            }
          handleOutgoingDialFailure(contact.deviceId, msg, socket)
        }
      }
    dialingSessions[contact.deviceId] = dialSession.copy(job = job)
  }

  fun cancelOutgoingParticipant(deviceId: String) {
    val dial = dialingSessions.remove(deviceId) ?: return
    dial.cancelled = true
    scope.launch {
      runCatching {
        if (!dial.socket.isClosed) {
          val output = DataOutputStream(BufferedOutputStream(dial.socket.getOutputStream()))
          writeControlLine(output, "CALL_CANCEL")
        }
      }
      runCatching { dial.socket.close() }
      dial.job.cancel()
      removeParticipantAndCheckIdle(deviceId, bannerMessage = null)
    }
  }

  fun hangUpParticipant(deviceId: String) {
    if (dialingSessions.containsKey(deviceId)) {
      cancelOutgoingParticipant(deviceId)
      return
    }
    val session = directSessions.remove(deviceId)
    if (session != null) {
      scope.launch {
        closeDirectSessionGracefully(session, sendHangup = true)
        removeParticipantAndCheckIdle(deviceId, bannerMessage = null)
      }
    }
  }

  fun acceptIncomingCall() {
    incomingDecisionDeferred?.complete(true)
  }

  fun declineIncomingCall() {
    incomingDecisionDeferred?.complete(false)
  }

  fun acceptPendingJoinCall() {
    pendingJoinDeferred?.second?.complete(true)
  }

  fun declinePendingJoinCall() {
    pendingJoinDeferred?.second?.complete(false)
  }

  fun hangUpCall() {
    ringtonePlayer.stop()
    incomingDecisionDeferred?.complete(false)
    pendingJoinDeferred?.second?.complete(false)
    IntercomCallNotificationHelper.cancelCallNotification(appContext)

    val dialCopy = dialingSessions.values.toList()
    dialingSessions.clear()
    val sessionsCopy = directSessions.values.toList()
    directSessions.clear()
    val pendingIncoming = incomingSocket
    incomingSocket = null

    scope.launch {
      dialCopy.forEach { dial ->
        dial.cancelled = true
        runCatching {
          if (!dial.socket.isClosed) {
            val out = DataOutputStream(BufferedOutputStream(dial.socket.getOutputStream()))
            writeControlLine(out, "CALL_CANCEL")
          }
        }
        runCatching { dial.socket.close() }
        dial.job.cancel()
      }
      sessionsCopy.forEach { closeDirectSessionGracefully(it, sendHangup = true) }
      runCatching { pendingIncoming?.close() }
      resetAllToIdle(bannerMessage = null)
    }
  }

  fun toggleMicMute() {
    synchronized(stateLock) {
      isMicMutedFlag = !isMicMutedFlag
      publishCallStateLocked()
    }
  }

  fun submitLocalVideoFrame(jpegBytes: ByteArray) {
    if (currentPhase != IntercomCallPhase.IN_CALL) return
    if (jpegBytes.isEmpty() || jpegBytes.size > MAX_VIDEO_FRAME_BYTES) return
    directSessions.values.forEach { session ->
      session.videoOutQueue.trySend(jpegBytes)
    }
  }

  fun release() {
    hangUpCall()
    stopNetworkServices()
    ringtonePlayer.release()
  }

  private fun startNetworkServices() {
    stopNetworkServices()
    acquireMulticastLock()
    startUdpDiscoveryServer()
    startUdpBeaconLoop()
    startTcpControlServer()
  }

  private fun stopNetworkServices() {
    engineJobs.forEach { it.cancel() }
    engineJobs.clear()
    runCatching { serverSocket?.close() }
    serverSocket = null
    runCatching { udpSocket?.close() }
    udpSocket = null
    releaseMulticastLock()
    observedPeersMap.clear()
    refreshPeerViews()
  }

  private fun acquireMulticastLock() {
    runCatching {
      val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
      if (multicastLock == null && wifi != null) {
        multicastLock =
          wifi.createMulticastLock("CamPanelIntercomDiscovery").apply {
            setReferenceCounted(false)
          }
      }
      multicastLock?.takeIf { !it.isHeld }?.acquire()
    }
  }

  private fun releaseMulticastLock() {
    runCatching {
      multicastLock?.takeIf { it.isHeld }?.release()
    }
  }

  private fun startUdpDiscoveryServer() {
    val job =
      scope.launch {
        runCatching {
          val ds = DatagramSocket(null).apply {
            reuseAddress = true
            broadcast = true
            bind(InetSocketAddress(INTERCOM_DISCOVERY_UDP_PORT))
            soTimeout = 2_000
          }
          udpSocket = ds
          val buf = ByteArray(2048)
          while (isActive && featureEnabled) {
            val packet = DatagramPacket(buf, buf.size)
            try {
              ds.receive(packet)
              val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
              val senderIp = packet.address?.hostAddress.orEmpty()
              handleIncomingBeacon(text, senderIp)
            } catch (_: SocketTimeoutException) {
              pruneStalePeers()
              refreshPeerViews()
            }
          }
        }
      }
    engineJobs.add(job)
  }

  private fun startUdpBeaconLoop() {
    val job =
      scope.launch {
        while (isActive && featureEnabled) {
          sendBeaconBurst()
          pruneStalePeers()
          refreshPeerViews()
          delay(BEACON_INTERVAL_MS)
        }
      }
    engineJobs.add(job)
  }

  private fun sendBeaconBurst() {
    val current = settings
    val localId = current.localDeviceId
    if (localId.isBlank()) return
    val name =
      IntercomPairingCrypto.sanitizeDeviceName(current.deviceName, Build.MODEL ?: "Panel")
    val payloadJson =
      JSONObject()
        .put("p", PROTOCOL_VERSION)
        .put("id", localId)
        .put("name", name)
        .put("tcp", localTcpPort)
        .put("dnd", current.isDndActive())
        .toString()
        .toByteArray(Charsets.UTF_8)

    val targets = resolveBroadcastAddresses()
    runCatching {
      DatagramSocket().use { sender ->
        sender.broadcast = true
        for (addr in targets) {
          runCatching {
            val pkt = DatagramPacket(payloadJson, payloadJson.size, addr, INTERCOM_DISCOVERY_UDP_PORT)
            sender.send(pkt)
          }
        }
      }
    }
  }

  private fun resolveBroadcastAddresses(): List<InetAddress> {
    val out = LinkedHashSet<InetAddress>()
    runCatching { out.add(InetAddress.getByName("255.255.255.255")) }
    runCatching {
      val ifaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
      while (ifaces.hasMoreElements()) {
        val iface = ifaces.nextElement()
        if (!iface.isUp || iface.isLoopback) continue
        for (ifaceAddr in iface.interfaceAddresses) {
          val bcast = ifaceAddr.broadcast
          if (bcast is Inet4Address) {
            out.add(bcast)
          }
        }
      }
    }
    return out.toList()
  }

  private fun handleIncomingBeacon(rawJson: String, senderIp: String) {
    if (senderIp.isBlank()) return
    runCatching {
      val json = JSONObject(rawJson)
      if (json.optInt("p", 0) != PROTOCOL_VERSION) return
      val peerId = json.optString("id", "").trim()
      if (peerId.isBlank() || peerId == settings.localDeviceId) return
      val peerName =
        IntercomPairingCrypto.sanitizeDeviceName(json.optString("name", "Panel"), "Panel")
      val tcpPort = json.optInt("tcp", INTERCOM_DEFAULT_TCP_PORT).takeIf { it in 1..65535 } ?: return
      val isDnd = json.optBoolean("dnd", false)
      val now = System.currentTimeMillis()
      observedPeersMap[peerId] =
        IntercomPeerLiveStatus(
          deviceId = peerId,
          name = peerName,
          ipAddress = senderIp,
          port = tcpPort,
          isOnline = true,
          isDnd = isDnd,
          lastSeenMs = now,
        )
      refreshPeerViews()
    }
  }

  private fun pruneStalePeers() {
    val now = System.currentTimeMillis()
    val iter = observedPeersMap.entries.iterator()
    while (iter.hasNext()) {
      val entry = iter.next()
      if ((now - entry.value.lastSeenMs) > PEER_STALE_TIMEOUT_MS) {
        iter.remove()
      }
    }
  }

  private fun refreshPeerViews() {
    val currentSettings = settings
    val pairedIds = currentSettings.contacts.map { it.deviceId }.toSet()
    val now = System.currentTimeMillis()
    val liveSnapshot = observedPeersMap.values.associateBy { it.deviceId }
    _peerStatuses.value = liveSnapshot
    _discoveredPeers.value =
      liveSnapshot.values
        .sortedWith(compareByDescending<IntercomPeerLiveStatus> { it.deviceId in pairedIds }.thenBy { it.name.lowercase() })
        .map { live ->
          DiscoveredIntercomPeer(
            deviceId = live.deviceId,
            name = live.name,
            ipAddress = live.ipAddress,
            port = live.port,
            isDnd = live.isDnd,
            isPaired = live.deviceId in pairedIds,
            lastSeenMs = now,
          )
        }
  }

  private fun startTcpControlServer() {
    val job =
      scope.launch {
        val ss =
          runCatching {
            ServerSocket().apply {
              reuseAddress = true
              bind(InetSocketAddress(INTERCOM_DEFAULT_TCP_PORT))
            }
          }.getOrElse {
            ServerSocket(0).apply { reuseAddress = true }
          }
        serverSocket = ss
        localTcpPort = ss.localPort
        while (isActive && featureEnabled && !ss.isClosed) {
          try {
            val client = ss.accept()
            launch { handleIncomingTcpClient(client) }
          } catch (_: Exception) {
            if (!featureEnabled || ss.isClosed) break
          }
        }
      }
    engineJobs.add(job)
  }

  private suspend fun handleIncomingTcpClient(socket: Socket) {
    try {
      socket.tcpNoDelay = true
      socket.soTimeout = 7_000
      val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
      val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
      val header = readControlLine(input) ?: run {
        socket.close()
        return
      }
      val parts = header.split("|")
      when (parts.firstOrNull()) {
        "PAIR_HELLO" -> handleServerPairing(socket, input, output, parts)
        "CALL_HELLO" -> handleServerIncomingCall(socket, input, output, parts)
        else -> socket.close()
      }
    } catch (_: Exception) {
      runCatching { socket.close() }
    }
  }

  private suspend fun handleServerPairing(
    socket: Socket,
    input: DataInputStream,
    output: DataOutputStream,
    parts: List<String>,
  ) {
    try {
      if (parts.size < 5) {
        writeControlLine(output, "PAIR_ERR|BAD_REQUEST")
        socket.close()
        return
      }
      val remoteId = parts[1].trim()
      val remoteName = IntercomPairingCrypto.sanitizeDeviceName(parts[2], "Interkom")
      val remotePort = parts[3].toIntOrNull()?.takeIf { it in 1..65535 } ?: INTERCOM_DEFAULT_TCP_PORT
      val clientNonce = parts[4].trim()
      val current = settings

      if (remoteId.isBlank() || remoteId == current.localDeviceId || clientNonce.length < 8) {
        writeControlLine(output, "PAIR_ERR|BAD_REQUEST")
        socket.close()
        return
      }
      if (!current.hasPairingPassword) {
        writeControlLine(output, "PAIR_ERR|NO_PASSWORD")
        socket.close()
        return
      }
      val alreadyPaired = current.contacts.any { it.deviceId == remoteId }
      if (!alreadyPaired && current.contacts.size >= MAX_INTERCOM_CONTACTS) {
        writeControlLine(output, "PAIR_ERR|MAX_CONTACTS")
        socket.close()
        return
      }

      val localId = current.localDeviceId
      val localName =
        IntercomPairingCrypto.sanitizeDeviceName(current.deviceName, Build.MODEL ?: "Panel")
      val serverNonce = IntercomPairingCrypto.generateNonceHex()
      writeControlLine(output, "PAIR_CHALLENGE|$localId|$localName|$serverNonce")

      val verifyParts = (readControlLine(input) ?: "").split("|")
      if (verifyParts.size < 2 || verifyParts[0] != "PAIR_VERIFY") {
        writeControlLine(output, "PAIR_ERR|BAD_REQUEST")
        socket.close()
        return
      }
      val candidateProof = verifyParts[1].trim()
      val valid =
        IntercomPairingCrypto.verifyHmacHex(
          current.pairingPasswordHash,
          "PAIR:$remoteId:$localId:$clientNonce:$serverNonce",
          candidateProof,
        )
      if (!valid) {
        writeControlLine(output, "PAIR_ERR|WRONG_PASSWORD")
        socket.close()
        return
      }

      val ackHmac =
        IntercomPairingCrypto.computeHmacHex(
          current.pairingPasswordHash,
          "PAIR_ACK:$localId:$remoteId:$clientNonce:$serverNonce",
        )
      val pairKeyHex =
        IntercomPairingCrypto.derivePairKeyHex(current.pairingPasswordHash, remoteId, localId)
      val remoteIp = socket.inetAddress?.hostAddress.orEmpty()
      val newContact =
        IntercomContact(
          deviceId = remoteId,
          name = remoteName,
          ipAddress = remoteIp,
          port = remotePort,
          pairKeyHex = pairKeyHex,
          orderIndex = current.contacts.size,
        )
      val updated = IntercomContactListMath.upsertPairedContact(current.contacts, newContact)
      onSaveContactsCallback(updated)
      writeControlLine(output, "PAIR_OK|$ackHmac")
    } finally {
      runCatching { socket.close() }
    }
  }

  private suspend fun handleServerIncomingCall(
    socket: Socket,
    input: DataInputStream,
    output: DataOutputStream,
    parts: List<String>,
  ) {
    if (parts.size < 4) {
      writeControlLine(output, "CALL_ERR|BAD_REQUEST")
      socket.close()
      return
    }
    val callerId = parts[1].trim()
    val callerName = IntercomPairingCrypto.sanitizeDeviceName(parts[2], "Interkom")
    val clientNonce = parts[3].trim()
    val peerSupportsRelay = parts.drop(4).any { it == CONF_CAPABILITY_TAG }
    val current = settings
    val matchedContact = current.contacts.firstOrNull { it.deviceId == callerId && it.isPaired }
    if (matchedContact == null) {
      writeControlLine(output, "CALL_ERR|NOT_PAIRED")
      socket.close()
      return
    }

    val serverNonce = IntercomPairingCrypto.generateNonceHex()
    writeControlLine(output, "CALL_CHALLENGE|${current.localDeviceId}|$serverNonce")

    val authParts = (readControlLine(input) ?: "").split("|")
    if (authParts.size < 2 || authParts[0] != "CALL_AUTH") {
      writeControlLine(output, "CALL_ERR|AUTH_FAILED")
      socket.close()
      return
    }
    val authValid =
      IntercomPairingCrypto.verifyHmacHex(
        matchedContact.pairKeyHex,
        "CALL:$callerId:${current.localDeviceId}:$clientNonce:$serverNonce",
        authParts[1].trim(),
      )
    if (!authValid) {
      writeControlLine(output, "CALL_ERR|AUTH_FAILED")
      socket.close()
      return
    }

    if (current.isDndActive()) {
      writeControlLine(output, "CALL_BUSY_DND")
      socket.close()
      return
    }

    val displayCallerName = matchedContact.name.ifBlank { callerName }
    val remoteIp = socket.inetAddress?.hostAddress.orEmpty()

    val currentPhaseSnapshot = synchronized(stateLock) { currentPhase }
    if (currentPhaseSnapshot == IntercomCallPhase.IN_CALL) {
      handleIncomingJoinWhileInCall(
        socket = socket,
        input = input,
        output = output,
        callerId = callerId,
        displayCallerName = displayCallerName,
        remoteIp = remoteIp,
        peerSupportsRelay = peerSupportsRelay,
        currentSettings = current,
      )
      return
    }

    if (currentPhaseSnapshot != IntercomCallPhase.IDLE) {
      writeControlLine(output, "CALL_BUSY_IN_CALL")
      socket.close()
      return
    }

    if (current.autoAnswerEnabled) {
      notifyCallActiveTransitionIfNeeded(true)
      writeControlLine(output, "CALL_ACCEPT|$CONF_CAPABILITY_TAG")
      joinActivePeerSession(
        socket = socket,
        input = input,
        output = output,
        peerId = callerId,
        peerName = displayCallerName,
        peerIp = remoteIp,
        supportsRelay = peerSupportsRelay,
      )
      IntercomCallNotificationHelper.notifyIncomingOrActiveCall(
        context = appContext,
        peerName = displayCallerName,
        isIncomingRinging = false,
        participantCount = 1,
        language = language,
        isSilentMode = current.silentMode,
      )
      return
    }

    val decision = CompletableDeferred<Boolean>()
    incomingSocket = socket
    incomingDecisionDeferred = decision
    synchronized(stateLock) {
      participantsMap.clear()
      participantsMap[callerId] =
        IntercomCallParticipant(
          deviceId = callerId,
          name = displayCallerName,
          ipAddress = remoteIp,
          isDirectConnection = true,
          isConnecting = true,
        )
      currentPhase = IntercomCallPhase.INCOMING_RINGING
      callStartedAtMs = 0L
      isMicMutedFlag = false
      pendingJoinReq = null
      publishCallStateLocked()
    }
    notifyCallActiveTransitionIfNeeded(true)
    writeControlLine(output, "CALL_RINGING")

    if (!current.silentMode) {
      ringtonePlayer.startRingingLoop(current.ringtonePreset, current.ringtoneVolumePercent)
    }

    IntercomCallNotificationHelper.notifyIncomingOrActiveCall(
      context = appContext,
      peerName = displayCallerName,
      isIncomingRinging = true,
      participantCount = 1,
      language = language,
      isSilentMode = current.silentMode,
    )

    val cancelWatcher =
      scope.launch {
        runCatching {
          socket.soTimeout = 35_000
          val nextLine = readControlLine(input)
          if (nextLine == null || nextLine.startsWith("CALL_CANCEL")) {
            decision.complete(false)
          }
        }.onFailure {
          decision.complete(false)
        }
      }

    val accepted = decision.await()
    ringtonePlayer.stop()
    incomingDecisionDeferred = null
    incomingSocket = null
    cancelWatcher.cancel()

    if (accepted && !socket.isClosed) {
      writeControlLine(output, "CALL_ACCEPT|$CONF_CAPABILITY_TAG")
      joinActivePeerSession(
        socket = socket,
        input = input,
        output = output,
        peerId = callerId,
        peerName = displayCallerName,
        peerIp = remoteIp,
        supportsRelay = peerSupportsRelay,
      )
      IntercomCallNotificationHelper.notifyIncomingOrActiveCall(
        context = appContext,
        peerName = displayCallerName,
        isIncomingRinging = false,
        participantCount = 1,
        language = language,
        isSilentMode = current.silentMode,
      )
    } else {
      IntercomCallNotificationHelper.cancelCallNotification(appContext)
      runCatching { writeControlLine(output, "CALL_REJECT") }
      runCatching { socket.close() }
      resetAllToIdle(bannerMessage = null)
    }
  }

  private suspend fun handleIncomingJoinWhileInCall(
    socket: Socket,
    input: DataInputStream,
    output: DataOutputStream,
    callerId: String,
    displayCallerName: String,
    remoteIp: String,
    peerSupportsRelay: Boolean,
    currentSettings: IntercomSettings,
  ) {
    val canJoin =
      synchronized(stateLock) {
        currentPhase == IntercomCallPhase.IN_CALL &&
          !participantsMap.containsKey(callerId) &&
          participantsMap.size < MAX_CONFERENCE_REMOTE_PEERS &&
          pendingJoinDeferred == null
      }
    if (!canJoin) {
      writeControlLine(output, "CALL_BUSY_IN_CALL")
      runCatching { socket.close() }
      return
    }

    if (currentSettings.autoAnswerEnabled) {
      writeControlLine(output, "CALL_ACCEPT|$CONF_CAPABILITY_TAG")
      joinActivePeerSession(
        socket = socket,
        input = input,
        output = output,
        peerId = callerId,
        peerName = displayCallerName,
        peerIp = remoteIp,
        supportsRelay = peerSupportsRelay,
      )
      IntercomCallNotificationHelper.notifyIncomingOrActiveCall(
        context = appContext,
        peerName = buildParticipantsSummaryName(),
        isIncomingRinging = false,
        participantCount = _callState.value.connectedParticipantCount,
        language = language,
        isSilentMode = currentSettings.silentMode,
      )
      return
    }

    val decision = CompletableDeferred<Boolean>()
    pendingJoinDeferred = callerId to decision
    synchronized(stateLock) {
      pendingJoinReq = IncomingJoinRequest(deviceId = callerId, name = displayCallerName, ipAddress = remoteIp)
      publishCallStateLocked()
    }
    writeControlLine(output, "CALL_RINGING")

    if (!currentSettings.silentMode) {
      ringtonePlayer.playPreview(currentSettings.ringtonePreset, currentSettings.ringtoneVolumePercent)
    }
    IntercomCallNotificationHelper.notifyIncomingOrActiveCall(
      context = appContext,
      peerName = "$displayCallerName + ${buildParticipantsSummaryName()}",
      isIncomingRinging = false,
      participantCount = _callState.value.connectedParticipantCount,
      language = language,
      isSilentMode = currentSettings.silentMode,
    )

    val cancelWatcher =
      scope.launch {
        runCatching {
          socket.soTimeout = 35_000
          val nextLine = readControlLine(input)
          if (nextLine == null || nextLine.startsWith("CALL_CANCEL")) {
            decision.complete(false)
          }
        }.onFailure {
          decision.complete(false)
        }
      }

    val accepted = decision.await()
    ringtonePlayer.stop()
    cancelWatcher.cancel()
    pendingJoinDeferred = null
    synchronized(stateLock) {
      pendingJoinReq = null
      publishCallStateLocked()
    }

    if (accepted && !socket.isClosed && currentPhase == IntercomCallPhase.IN_CALL) {
      writeControlLine(output, "CALL_ACCEPT|$CONF_CAPABILITY_TAG")
      joinActivePeerSession(
        socket = socket,
        input = input,
        output = output,
        peerId = callerId,
        peerName = displayCallerName,
        peerIp = remoteIp,
        supportsRelay = peerSupportsRelay,
      )
    } else {
      runCatching { writeControlLine(output, "CALL_REJECT") }
      runCatching { socket.close() }
    }
  }

  private fun joinActivePeerSession(
    socket: Socket,
    input: DataInputStream,
    output: DataOutputStream,
    peerId: String,
    peerName: String,
    peerIp: String,
    supportsRelay: Boolean,
  ) {
    ringtonePlayer.stop()
    runCatching { socket.soTimeout = 15_000 }

    val session =
      DirectPeerSession(
        peerDeviceId = peerId,
        peerName = peerName,
        peerIp = peerIp,
        socket = socket,
        input = input,
        output = output,
        supportsRelay = supportsRelay,
      )

    directSessions.put(peerId, session)?.let { old ->
      scope.launch { closeDirectSessionGracefully(old, sendHangup = false) }
    }

    synchronized(stateLock) {
      if (currentPhase != IntercomCallPhase.IN_CALL || callStartedAtMs <= 0L) {
        callStartedAtMs = System.currentTimeMillis()
      }
      currentPhase = IntercomCallPhase.IN_CALL
      val existing = participantsMap[peerId]
      participantsMap[peerId] =
        IntercomCallParticipant(
          deviceId = peerId,
          name = peerName,
          ipAddress = peerIp,
          isDirectConnection = true,
          isConnecting = false,
          frameBytes = existing?.frameBytes,
          frameSeq = existing?.frameSeq ?: 0L,
          joinedAtMs = existing?.joinedAtMs?.takeIf { it > 0L } ?: System.currentTimeMillis(),
        )
      publishCallStateLocked()
    }

    if (!callAudioActive.getAndSet(true)) {
      configureCommunicationAudio(active = true)
      micCaptureJob?.cancel()
      micCaptureJob = scope.launch { captureMicrophonePcm() }
    }

    val videoSenderJob =
      scope.launch {
        for (jpeg in session.videoOutQueue) {
          if (!isActive || session.closed.get() || socket.isClosed) break
          runCatching {
            synchronized(session.writeLock) {
              writeMediaFrame(session.output, FRAME_VIDEO_JPEG, jpeg)
            }
          }.onFailure { break }
        }
      }

    val audioSenderJob =
      scope.launch {
        for (pcm in session.audioOutQueue) {
          if (!isActive || session.closed.get() || socket.isClosed) break
          runCatching {
            synchronized(session.writeLock) {
              writeMediaFrame(session.output, FRAME_AUDIO_PCM, pcm)
            }
          }.onFailure { break }
        }
      }

    val relaySenderJob =
      scope.launch {
        for (pkt in session.relayOutQueue) {
          if (!isActive || session.closed.get() || socket.isClosed) break
          val encoded = IntercomRelayCodec.encode(pkt.originId, pkt.originName, pkt.data)
          runCatching {
            synchronized(session.writeLock) {
              writeMediaFrame(session.output, pkt.frameType, encoded)
            }
          }.onFailure { break }
        }
      }

    val readerJob =
      scope.launch {
        runPeerMediaReader(session)
        directSessions.remove(peerId, session)
        closeDirectSessionGracefully(session, sendHangup = false)
        notifyRemainingPeersParticipantLeft(peerId, peerName)
        removeParticipantAndCheckIdle(peerId, bannerMessage = null, extraRelayedIds = session.relayedPeerIds)
      }

    session.mediaJobs.addAll(listOf(videoSenderJob, audioSenderJob, relaySenderJob, readerJob))
  }

  private fun relayPacketToOtherSessions(
    excludePeerId: String,
    frameType: Byte,
    originId: String,
    originName: String,
    payload: ByteArray,
  ) {
    val pkt = RelayPacket(frameType = frameType, originId = originId, originName = originName, data = payload)
    directSessions.values.forEach { target ->
      if (target.peerDeviceId != excludePeerId && target.supportsRelay && !target.closed.get()) {
        target.relayOutQueue.trySend(pkt)
      }
    }
  }

  private fun notifyRemainingPeersParticipantLeft(leftPeerId: String, leftPeerName: String) {
    relayPacketToOtherSessions(
      excludePeerId = leftPeerId,
      frameType = FRAME_RELAY_LEFT,
      originId = leftPeerId,
      originName = leftPeerName,
      payload = ByteArray(0),
    )
  }

  @SuppressLint("MissingPermission")
  private fun captureMicrophonePcm() {
    val minRecBuf =
      AudioRecord.getMinBufferSize(
        AUDIO_SAMPLE_RATE,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      ).coerceAtLeast(1280)

    val record =
      runCatching {
        AudioRecord(
          MediaRecorder.AudioSource.VOICE_COMMUNICATION,
          AUDIO_SAMPLE_RATE,
          AudioFormat.CHANNEL_IN_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
          minRecBuf * 2,
        )
      }.getOrNull() ?: return

    var aec: AcousticEchoCanceler? = null
    var ns: NoiseSuppressor? = null
    runCatching {
      if (AcousticEchoCanceler.isAvailable()) {
        aec = AcousticEchoCanceler.create(record.audioSessionId)?.apply { enabled = true }
      }
      if (NoiseSuppressor.isAvailable()) {
        ns = NoiseSuppressor.create(record.audioSessionId)?.apply { enabled = true }
      }
    }

    val chunk = ByteArray(1024) // ~32 ms @ 16kHz 16-bit mono
    try {
      if (record.state != AudioRecord.STATE_INITIALIZED) return
      record.startRecording()
      while (callAudioActive.get() && currentPhase == IntercomCallPhase.IN_CALL) {
        val read = record.read(chunk, 0, chunk.size)
        if (read > 0 && !isMicMutedFlag) {
          val copy = chunk.copyOf(read)
          directSessions.values.forEach { session ->
            if (!session.closed.get()) {
              session.audioOutQueue.trySend(copy)
            }
          }
        }
      }
    } catch (_: Exception) {
      // Stopped or mic permission absent
    } finally {
      runCatching { aec?.release() }
      runCatching { ns?.release() }
      runCatching {
        if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
          record.stop()
        }
        record.release()
      }
    }
  }

  private fun createVoiceAudioTrack(): AudioTrack? {
    val minPlayBuf =
      AudioTrack.getMinBufferSize(
        AUDIO_SAMPLE_RATE,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      ).coerceAtLeast(1280)
    return runCatching {
      AudioTrack.Builder()
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        )
        .setAudioFormat(
          AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(AUDIO_SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        )
        .setBufferSizeInBytes(minPlayBuf * 2)
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()
        .apply { play() }
    }.getOrNull()
  }

  private fun releaseAudioTrackSafely(track: AudioTrack?) {
    runCatching {
      track?.let {
        if (it.playState == AudioTrack.PLAYSTATE_PLAYING) it.stop()
        it.release()
      }
    }
  }

  private fun runPeerMediaReader(session: DirectPeerSession) {
    val directTrack = createVoiceAudioTrack()
    val localId = settings.localDeviceId

    try {
      while (!session.closed.get() && !session.socket.isClosed && currentPhase == IntercomCallPhase.IN_CALL) {
        val frameType = session.input.readByte()
        val length = session.input.readInt()
        when (frameType) {
          FRAME_VIDEO_JPEG -> {
            if (length <= 0 || length > MAX_VIDEO_FRAME_BYTES) break
            val bytes = ByteArray(length)
            session.input.readFully(bytes)
            val seq = frameSequence.incrementAndGet()
            updateParticipantFrame(session.peerDeviceId, session.peerName, session.peerIp, isDirect = true, bytes = bytes, seq = seq)
            relayPacketToOtherSessions(
              excludePeerId = session.peerDeviceId,
              frameType = FRAME_RELAY_VIDEO,
              originId = session.peerDeviceId,
              originName = session.peerName,
              payload = bytes,
            )
          }
          FRAME_AUDIO_PCM -> {
            if (length <= 0 || length > MAX_AUDIO_FRAME_BYTES) break
            val pcm = ByteArray(length)
            session.input.readFully(pcm)
            directTrack?.write(pcm, 0, pcm.size)
            relayPacketToOtherSessions(
              excludePeerId = session.peerDeviceId,
              frameType = FRAME_RELAY_AUDIO,
              originId = session.peerDeviceId,
              originName = session.peerName,
              payload = pcm,
            )
          }
          FRAME_RELAY_VIDEO -> {
            if (length <= 0 || length > MAX_VIDEO_FRAME_BYTES + 512) break
            val raw = ByteArray(length)
            session.input.readFully(raw)
            val decoded = IntercomRelayCodec.decode(raw) ?: continue
            if (decoded.originDeviceId == localId || directSessions.containsKey(decoded.originDeviceId)) continue
            session.relayedPeerIds.add(decoded.originDeviceId)
            val seq = frameSequence.incrementAndGet()
            updateParticipantFrame(
              peerId = decoded.originDeviceId,
              peerName = decoded.originName.ifBlank { decoded.originDeviceId },
              peerIp = "",
              isDirect = false,
              bytes = decoded.data,
              seq = seq,
            )
          }
          FRAME_RELAY_AUDIO -> {
            if (length <= 0 || length > MAX_AUDIO_FRAME_BYTES + 512) break
            val raw = ByteArray(length)
            session.input.readFully(raw)
            val decoded = IntercomRelayCodec.decode(raw) ?: continue
            if (decoded.originDeviceId == localId || directSessions.containsKey(decoded.originDeviceId)) continue
            session.relayedPeerIds.add(decoded.originDeviceId)
            ensureRelayedParticipantPresent(decoded.originDeviceId, decoded.originName)
            val rTrack =
              session.relayedAudioTracks.getOrPut(decoded.originDeviceId) {
                createVoiceAudioTrack() ?: continue
              }
            rTrack.write(decoded.data, 0, decoded.data.size)
          }
          FRAME_RELAY_LEFT -> {
            if (length < 0 || length > 1024) break
            val raw = ByteArray(length)
            if (length > 0) session.input.readFully(raw)
            val decoded = IntercomRelayCodec.decode(raw) ?: continue
            session.relayedPeerIds.remove(decoded.originDeviceId)
            releaseAudioTrackSafely(session.relayedAudioTracks.remove(decoded.originDeviceId))
            if (!directSessions.containsKey(decoded.originDeviceId)) {
              removeParticipantAndCheckIdle(decoded.originDeviceId, bannerMessage = null)
            }
          }
          FRAME_HANGUP -> break
          else -> {
            if (length > 0 && length <= MAX_VIDEO_FRAME_BYTES) {
              session.input.skipBytes(length)
            } else {
              break
            }
          }
        }
      }
    } catch (_: Exception) {
      // Peer disconnected or socket closed
    } finally {
      releaseAudioTrackSafely(directTrack)
      session.relayedAudioTracks.values.forEach { releaseAudioTrackSafely(it) }
      session.relayedAudioTracks.clear()
    }
  }

  private fun ensureRelayedParticipantPresent(peerId: String, peerName: String) {
    synchronized(stateLock) {
      if (currentPhase != IntercomCallPhase.IN_CALL) return
      if (!participantsMap.containsKey(peerId) && participantsMap.size < MAX_CONFERENCE_REMOTE_PEERS + 1) {
        participantsMap[peerId] =
          IntercomCallParticipant(
            deviceId = peerId,
            name = peerName.ifBlank { "Interkom" },
            ipAddress = "",
            isDirectConnection = false,
            isConnecting = false,
            joinedAtMs = System.currentTimeMillis(),
          )
        publishCallStateLocked()
      }
    }
  }

  private fun updateParticipantFrame(
    peerId: String,
    peerName: String,
    peerIp: String,
    isDirect: Boolean,
    bytes: ByteArray,
    seq: Long,
  ) {
    synchronized(stateLock) {
      if (currentPhase != IntercomCallPhase.IN_CALL) return
      val existing = participantsMap[peerId]
      participantsMap[peerId] =
        (existing ?: IntercomCallParticipant(
          deviceId = peerId,
          name = peerName.ifBlank { "Interkom" },
          ipAddress = peerIp,
          isDirectConnection = isDirect,
          isConnecting = false,
          joinedAtMs = System.currentTimeMillis(),
        )).copy(
          frameBytes = bytes,
          frameSeq = seq,
          isConnecting = false,
        )
      publishCallStateLocked()
    }
  }

  private suspend fun closeDirectSessionGracefully(session: DirectPeerSession, sendHangup: Boolean) {
    if (!session.closed.compareAndSet(false, true)) return
    if (sendHangup) {
      runCatching {
        synchronized(session.writeLock) {
          if (!session.socket.isClosed) {
            writeHangupFrame(session.output)
          }
        }
      }
    }
    session.audioOutQueue.close()
    session.videoOutQueue.close()
    session.relayOutQueue.close()
    session.mediaJobs.forEach { it.cancel() }
    session.mediaJobs.clear()
    session.relayedAudioTracks.values.forEach { releaseAudioTrackSafely(it) }
    session.relayedAudioTracks.clear()
    runCatching { session.socket.close() }
  }

  private fun handleOutgoingDialFailure(deviceId: String, note: String?, socket: Socket) {
    dialingSessions.remove(deviceId)
    runCatching { socket.close() }
    removeParticipantAndCheckIdle(deviceId, bannerMessage = note)
  }

  private fun removeParticipantAndCheckIdle(
    deviceId: String,
    bannerMessage: String?,
    extraRelayedIds: Set<String> = emptySet(),
  ) {
    var transitionedToIdle = false
    synchronized(stateLock) {
      participantsMap.remove(deviceId)
      extraRelayedIds.forEach { relayedId ->
        if (!directSessions.containsKey(relayedId)) {
          participantsMap.remove(relayedId)
        }
      }
      if (directSessions.isEmpty() && dialingSessions.isEmpty() && participantsMap.isEmpty()) {
        transitionedToIdle = true
      } else {
        publishCallStateLocked()
      }
    }
    if (transitionedToIdle) {
      resetAllToIdle(bannerMessage)
    } else if (!bannerMessage.isNullOrBlank()) {
      _statusBanner.value = bannerMessage
    }
  }

  private fun resetAllToIdle(bannerMessage: String?) {
    ringtonePlayer.stop()
    callAudioActive.set(false)
    micCaptureJob?.cancel()
    micCaptureJob = null
    configureCommunicationAudio(active = false)
    IntercomCallNotificationHelper.cancelCallNotification(appContext)
    synchronized(stateLock) {
      participantsMap.clear()
      currentPhase = IntercomCallPhase.IDLE
      isMicMutedFlag = false
      callStartedAtMs = 0L
      pendingJoinReq = null
      publishCallStateLocked()
    }
    if (!bannerMessage.isNullOrBlank()) {
      _statusBanner.value = bannerMessage
    }
    notifyCallActiveTransitionIfNeeded(false)
  }

  private fun notifyCallActiveTransitionIfNeeded(active: Boolean) {
    if (primaryCallWasReportedActive != active) {
      primaryCallWasReportedActive = active
      onCallTransitionActiveCallback(active)
    }
  }

  private fun buildParticipantsSummaryName(): String {
    val names = synchronized(stateLock) { participantsMap.values.map { it.name } }
    return names.joinToString(", ").ifBlank { "Interkom" }
  }

  private fun publishCallStateLocked() {
    val list = participantsMap.values.toList()
    val lead = list.firstOrNull()
    _callState.value =
      IntercomCallState(
        phase = currentPhase,
        peerDeviceId = lead?.deviceId.orEmpty(),
        peerName = list.joinToString(", ") { it.name },
        peerIpAddress = lead?.ipAddress.orEmpty(),
        isMicMuted = isMicMutedFlag,
        remoteFrameBytes = lead?.frameBytes,
        remoteFrameSeq = lead?.frameSeq ?: 0L,
        callStartedAtMs = callStartedAtMs,
        participants = list,
        pendingJoinRequest = pendingJoinReq,
      )
  }

  private fun configureCommunicationAudio(active: Boolean) {
    val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    runCatching {
      if (active) {
        if (prevAudioMode == null) prevAudioMode = am.mode
        @Suppress("DEPRECATION")
        if (prevSpeakerphone == null) prevSpeakerphone = am.isSpeakerphoneOn
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        @Suppress("DEPRECATION")
        am.isSpeakerphoneOn = true
      } else {
        prevAudioMode?.let { am.mode = it }
        @Suppress("DEPRECATION")
        prevSpeakerphone?.let { am.isSpeakerphoneOn = it }
        prevAudioMode = null
        prevSpeakerphone = null
      }
    }
  }

  private fun writeControlLine(output: DataOutputStream, line: String) {
    val bytes = (line.replace("\n", " ") + "\n").toByteArray(Charsets.UTF_8)
    output.write(bytes)
    output.flush()
  }

  private fun readControlLine(input: DataInputStream): String? {
    val buf = ArrayList<Byte>(128)
    while (buf.size < MAX_CONTROL_LINE_BYTES) {
      val b = input.read()
      if (b == -1) return null
      if (b == '\n'.code) break
      if (b != '\r'.code) buf.add(b.toByte())
    }
    return String(buf.toByteArray(), Charsets.UTF_8)
  }

  private fun writeMediaFrame(output: DataOutputStream, type: Byte, payload: ByteArray) {
    output.writeByte(type.toInt())
    output.writeInt(payload.size)
    output.write(payload)
    output.flush()
  }

  private fun writeHangupFrame(output: DataOutputStream) {
    output.writeByte(FRAME_HANGUP.toInt())
    output.writeInt(0)
    output.flush()
  }

  private fun mapPairingError(code: String): String =
    when (code) {
      "WRONG_PASSWORD" ->
        if (language == AppLanguage.EN) "Incorrect pairing password" else "Nesprávné párovací heslo"
      "NO_PASSWORD" ->
        if (language == AppLanguage.EN) "Target intercom has no pairing password configured"
        else "Cílový interkom nemá nastavené párovací heslo"
      "MAX_CONTACTS" ->
        if (language == AppLanguage.EN) "Target intercom already has 4 paired devices"
        else "Cílový interkom už má plný limit 4 zařízení"
      else ->
        if (language == AppLanguage.EN) "Pairing failed ($code)" else "Párování se nezdařilo ($code)"
    }

  private fun mapCallError(code: String): String =
    when (code) {
      "NOT_PAIRED" ->
        if (language == AppLanguage.EN) "Devices are not paired under the same password"
        else "Zařízení nejsou spárována pod stejným heslem"
      "AUTH_FAILED" ->
        if (language == AppLanguage.EN) "Pairing verification failed" else "Ověření párování selhalo"
      else ->
        if (language == AppLanguage.EN) "Call error ($code)" else "Chyba spojení ($code)"
    }
}
