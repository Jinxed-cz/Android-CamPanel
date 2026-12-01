package com.example.model

import com.squareup.moshi.JsonClass
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

const val MAX_INTERCOM_CONTACTS = 4
const val MAX_CONFERENCE_REMOTE_PEERS = 3
const val INTERCOM_DISCOVERY_UDP_PORT = 45819
const val INTERCOM_DEFAULT_TCP_PORT = 45820
const val DND_INFINITE_MINUTES = -1
const val DND_INFINITE_UNTIL_MS = -1L

enum class IntercomRingtonePreset(
  val id: String,
  val labelCs: String,
  val labelEn: String,
  val subtitleCs: String,
  val subtitleEn: String,
) {
  CLASSIC_PHONE(
    id = "classic_phone",
    labelCs = "Jemný starý telefon",
    labelEn = "Soft Retro Phone",
    subtitleCs = "Tlumené dvojité zvonění klasického telefonu",
    subtitleEn = "Softened double-ring classic bell telephone",
  ),
  WARM_MARIMBA(
    id = "warm_marimba",
    labelCs = "Teplá marimba",
    labelEn = "Warm Marimba",
    subtitleCs = "Výraznější dřevěný tón s jemným náběhem",
    subtitleEn = "Clear wooden chime with smooth attack",
  ),
  GENTLE_BELLS(
    id = "gentle_bells",
    labelCs = "Jemné zvonky",
    labelEn = "Gentle Bells",
    subtitleCs = "Zřetelný domovní dvoutón bez ostrých výšek",
    subtitleEn = "Distinct two-tone chime without harsh highs",
  ),
  CALM_HARP(
    id = "calm_harp",
    labelCs = "Klidná harfa",
    labelEn = "Calm Harp",
    subtitleCs = "Zřetelné harmonické arpeggio",
    subtitleEn = "Clear warm harmonic arpeggio",
  ),
  SOFT_BREEZE(
    id = "soft_breeze",
    labelCs = "Měkký akord",
    labelEn = "Soft Breeze",
    subtitleCs = "Teplý plný akord s jemným dozněním",
    subtitleEn = "Warm full triad with smooth decay",
  );

  fun labelFor(language: AppLanguage): String = if (language == AppLanguage.EN) labelEn else labelCs

  fun subtitleFor(language: AppLanguage): String =
    if (language == AppLanguage.EN) subtitleEn else subtitleCs

  companion object {
    fun fromId(id: String?): IntercomRingtonePreset =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CLASSIC_PHONE
  }
}

@JsonClass(generateAdapter = true)
data class IntercomContact(
  val deviceId: String,
  val name: String,
  val ipAddress: String,
  val port: Int = INTERCOM_DEFAULT_TCP_PORT,
  val pairKeyHex: String = "",
  val orderIndex: Int = 0,
) {
  val isPaired: Boolean
    get() = deviceId.isNotBlank() && ipAddress.isNotBlank() && port in 1..65535 && pairKeyHex.length >= 32
}

@JsonClass(generateAdapter = true)
data class IntercomSettings(
  val localDeviceId: String = "",
  val deviceName: String = "",
  val pairingPasswordHash: String = "",
  val dndDurationMinutes: Int = 60,
  val dndUntilEpochMs: Long = 0L,
  val silentMode: Boolean = false,
  val ringtoneId: String = IntercomRingtonePreset.CLASSIC_PHONE.id,
  val ringtoneVolumePercent: Int = 65,
  val autoAnswerEnabled: Boolean = false,
  val contacts: List<IntercomContact> = emptyList(),
) {
  val ringtonePreset: IntercomRingtonePreset
    get() = IntercomRingtonePreset.fromId(ringtoneId)

  val hasPairingPassword: Boolean
    get() = pairingPasswordHash.length >= 32

  fun isDndActive(nowMs: Long = System.currentTimeMillis()): Boolean =
    IntercomDndMath.isDndActive(dndUntilEpochMs, nowMs)
}

data class DiscoveredIntercomPeer(
  val deviceId: String,
  val name: String,
  val ipAddress: String,
  val port: Int,
  val isDnd: Boolean,
  val isPaired: Boolean,
  val lastSeenMs: Long,
)

data class IntercomPeerLiveStatus(
  val deviceId: String,
  val name: String,
  val ipAddress: String,
  val port: Int,
  val isOnline: Boolean,
  val isDnd: Boolean,
  val lastSeenMs: Long,
) {
  val isAvailableForCall: Boolean
    get() = isOnline && !isDnd
}

enum class IntercomCallPhase {
  IDLE,
  OUTGOING_RINGING,
  INCOMING_RINGING,
  IN_CALL,
}

data class IntercomCallParticipant(
  val deviceId: String,
  val name: String,
  val ipAddress: String = "",
  val isDirectConnection: Boolean = true,
  val isConnecting: Boolean = false,
  val frameBytes: ByteArray? = null,
  val frameSeq: Long = 0L,
  val joinedAtMs: Long = 0L,
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is IntercomCallParticipant) return false
    return deviceId == other.deviceId &&
      name == other.name &&
      ipAddress == other.ipAddress &&
      isDirectConnection == other.isDirectConnection &&
      isConnecting == other.isConnecting &&
      frameSeq == other.frameSeq &&
      joinedAtMs == other.joinedAtMs
  }

  override fun hashCode(): Int {
    var result = deviceId.hashCode()
    result = 31 * result + name.hashCode()
    result = 31 * result + ipAddress.hashCode()
    result = 31 * result + isDirectConnection.hashCode()
    result = 31 * result + isConnecting.hashCode()
    result = 31 * result + frameSeq.hashCode()
    result = 31 * result + joinedAtMs.hashCode()
    return result
  }
}

data class IncomingJoinRequest(
  val deviceId: String,
  val name: String,
  val ipAddress: String = "",
)

data class IntercomCallState(
  val phase: IntercomCallPhase = IntercomCallPhase.IDLE,
  val peerDeviceId: String = "",
  val peerName: String = "",
  val peerIpAddress: String = "",
  val isMicMuted: Boolean = false,
  val remoteFrameBytes: ByteArray? = null,
  val remoteFrameSeq: Long = 0L,
  val callStartedAtMs: Long = 0L,
  val statusNote: String? = null,
  val participants: List<IntercomCallParticipant> = emptyList(),
  val pendingJoinRequest: IncomingJoinRequest? = null,
) {
  val connectedParticipantCount: Int
    get() = participants.count { !it.isConnecting }

  val isConference: Boolean
    get() = participants.size > 1

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is IntercomCallState) return false
    return phase == other.phase &&
      peerDeviceId == other.peerDeviceId &&
      peerName == other.peerName &&
      peerIpAddress == other.peerIpAddress &&
      isMicMuted == other.isMicMuted &&
      remoteFrameSeq == other.remoteFrameSeq &&
      callStartedAtMs == other.callStartedAtMs &&
      statusNote == other.statusNote &&
      participants == other.participants &&
      pendingJoinRequest == other.pendingJoinRequest
  }

  override fun hashCode(): Int {
    var result = phase.hashCode()
    result = 31 * result + peerDeviceId.hashCode()
    result = 31 * result + peerName.hashCode()
    result = 31 * result + peerIpAddress.hashCode()
    result = 31 * result + isMicMuted.hashCode()
    result = 31 * result + remoteFrameSeq.hashCode()
    result = 31 * result + callStartedAtMs.hashCode()
    result = 31 * result + (statusNote?.hashCode() ?: 0)
    result = 31 * result + participants.hashCode()
    result = 31 * result + (pendingJoinRequest?.hashCode() ?: 0)
    return result
  }
}

data class RelayedMediaPayload(
  val originDeviceId: String,
  val originName: String,
  val data: ByteArray,
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is RelayedMediaPayload) return false
    return originDeviceId == other.originDeviceId &&
      originName == other.originName &&
      data.contentEquals(other.data)
  }

  override fun hashCode(): Int {
    var result = originDeviceId.hashCode()
    result = 31 * result + originName.hashCode()
    result = 31 * result + data.contentHashCode()
    return result
  }
}

object IntercomRelayCodec {
  private const val MAX_META_LEN = 256

  fun encode(originDeviceId: String, originName: String, payload: ByteArray): ByteArray {
    val idBytes = originDeviceId.take(64).toByteArray(Charsets.UTF_8)
    val nameBytes = originName.take(64).toByteArray(Charsets.UTF_8)
    val out = ByteArray(4 + idBytes.size + nameBytes.size + payload.size)
    out[0] = ((idBytes.size ushr 8) and 0xFF).toByte()
    out[1] = (idBytes.size and 0xFF).toByte()
    System.arraycopy(idBytes, 0, out, 2, idBytes.size)
    val nameHeaderOffset = 2 + idBytes.size
    out[nameHeaderOffset] = ((nameBytes.size ushr 8) and 0xFF).toByte()
    out[nameHeaderOffset + 1] = (nameBytes.size and 0xFF).toByte()
    System.arraycopy(nameBytes, 0, out, nameHeaderOffset + 2, nameBytes.size)
    val dataOffset = nameHeaderOffset + 2 + nameBytes.size
    System.arraycopy(payload, 0, out, dataOffset, payload.size)
    return out
  }

  fun decode(raw: ByteArray): RelayedMediaPayload? {
    if (raw.size < 4) return null
    val idLen = ((raw[0].toInt() and 0xFF) shl 8) or (raw[1].toInt() and 0xFF)
    if (idLen <= 0 || idLen > MAX_META_LEN || 2 + idLen + 2 > raw.size) return null
    val originId = String(raw, 2, idLen, Charsets.UTF_8)
    val nameHeaderOffset = 2 + idLen
    val nameLen = ((raw[nameHeaderOffset].toInt() and 0xFF) shl 8) or (raw[nameHeaderOffset + 1].toInt() and 0xFF)
    val dataOffset = nameHeaderOffset + 2 + nameLen
    if (nameLen < 0 || nameLen > MAX_META_LEN || dataOffset > raw.size) return null
    val originName = String(raw, nameHeaderOffset + 2, nameLen, Charsets.UTF_8)
    val data = raw.copyOfRange(dataOffset, raw.size)
    return RelayedMediaPayload(originDeviceId = originId, originName = originName, data = data)
  }
}

object IntercomDndMath {
  /**
   * Discrete slider stops from 10 minutes up to 12 hours, with Infinity (`-1`) as the final stop.
   */
  val DND_MINUTES_STEPS =
    listOf(10, 15, 20, 30, 45, 60, 90, 120, 180, 240, 360, 480, 600, 720, DND_INFINITE_MINUTES)

  val LAST_SLIDER_INDEX: Int
    get() = DND_MINUTES_STEPS.lastIndex

  fun sliderIndexForDuration(minutes: Int): Int {
    if (minutes < 0) return LAST_SLIDER_INDEX
    val clamped = minutes.coerceIn(10, 720)
    return DND_MINUTES_STEPS
      .dropLast(1)
      .withIndex()
      .minByOrNull { (_, value) -> abs(value - clamped) }
      ?.index ?: 5
  }

  fun durationForSliderIndex(index: Int): Int =
    DND_MINUTES_STEPS[index.coerceIn(0, LAST_SLIDER_INDEX)]

  fun normalizeDurationMinutes(rawMinutes: Int): Int =
    if (rawMinutes < 0) DND_INFINITE_MINUTES
    else durationForSliderIndex(sliderIndexForDuration(rawMinutes))

  fun formatDurationLabel(minutes: Int, language: AppLanguage): String {
    if (minutes < 0) return "∞"
    val hours = minutes / 60
    val remMin = minutes % 60
    return when {
      hours == 0 -> "$minutes min"
      remMin == 0 -> if (language == AppLanguage.EN) "$hours h" else "$hours hod"
      else -> if (language == AppLanguage.EN) "${hours}h ${remMin}m" else "$hours h $remMin m"
    }
  }

  fun computeDndUntilMs(durationMinutes: Int, nowMs: Long = System.currentTimeMillis()): Long =
    if (durationMinutes < 0) DND_INFINITE_UNTIL_MS
    else nowMs + durationMinutes.coerceIn(10, 720) * 60_000L

  fun isDndActive(dndUntilEpochMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean =
    dndUntilEpochMs == DND_INFINITE_UNTIL_MS || dndUntilEpochMs > nowMs

  fun formatRemainingCountdown(
    dndUntilEpochMs: Long,
    nowMs: Long = System.currentTimeMillis(),
  ): String {
    if (dndUntilEpochMs == DND_INFINITE_UNTIL_MS) return "∞"
    val remainingSec = ((dndUntilEpochMs - nowMs) / 1000L).coerceAtLeast(0L)
    val h = remainingSec / 3600L
    val m = (remainingSec % 3600L) / 60L
    val s = remainingSec % 60L
    return if (h > 0L) {
      String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
      String.format(Locale.US, "%02d:%02d", m, s)
    }
  }
}

object IntercomPairingCrypto {
  private val secureRandom = SecureRandom()

  fun sanitizeDeviceName(raw: String, fallback: String = "Panel"): String {
    val clean = raw.trim().replace(Regex("[\\r\\n\\t]+"), " ").take(28).trim()
    return clean.ifBlank { fallback }
  }

  fun generateNonceHex(numBytes: Int = 16): String {
    val bytes = ByteArray(numBytes.coerceIn(8, 32))
    secureRandom.nextBytes(bytes)
    return bytesToHex(bytes)
  }

  fun hashPassword(password: String): String {
    val normalized = password.trim()
    if (normalized.isEmpty()) return ""
    val digest = MessageDigest.getInstance("SHA-256")
    val bytes = digest.digest("CamPanelIntercom:v1:$normalized".toByteArray(Charsets.UTF_8))
    return bytesToHex(bytes)
  }

  fun derivePairKeyHex(passwordHashHex: String, deviceA: String, deviceB: String): String {
    if (passwordHashHex.isBlank() || deviceA.isBlank() || deviceB.isBlank()) return ""
    val first = minOf(deviceA.trim(), deviceB.trim())
    val second = maxOf(deviceA.trim(), deviceB.trim())
    return computeHmacHex(passwordHashHex, "PAIR_KEY:$first:$second")
  }

  fun computeHmacHex(secretHex: String, message: String): String {
    if (secretHex.isBlank()) return ""
    val keyBytes = hexToBytes(secretHex) ?: return ""
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(keyBytes, "HmacSHA256"))
    return bytesToHex(mac.doFinal(message.toByteArray(Charsets.UTF_8)))
  }

  fun verifyHmacHex(secretHex: String, message: String, candidateHex: String): Boolean {
    if (secretHex.isBlank() || candidateHex.isBlank()) return false
    val expected = hexToBytes(computeHmacHex(secretHex, message)) ?: return false
    val candidate = hexToBytes(candidateHex.trim()) ?: return false
    return MessageDigest.isEqual(expected, candidate)
  }

  private fun bytesToHex(bytes: ByteArray): String =
    buildString(bytes.size * 2) {
      for (b in bytes) {
        append(String.format(Locale.US, "%02x", b.toInt() and 0xFF))
      }
    }

  private fun hexToBytes(hex: String): ByteArray? {
    val clean = hex.trim()
    if (clean.isEmpty() || clean.length % 2 != 0) return null
    val out = ByteArray(clean.length / 2)
    for (i in out.indices) {
      val hi = Character.digit(clean[i * 2], 16)
      val lo = Character.digit(clean[i * 2 + 1], 16)
      if (hi < 0 || lo < 0) return null
      out[i] = ((hi shl 4) or lo).toByte()
    }
    return out
  }
}

object IntercomContactListMath {
  fun upsertPairedContact(
    existing: List<IntercomContact>,
    incoming: IntercomContact,
    maxContacts: Int = MAX_INTERCOM_CONTACTS,
  ): List<IntercomContact> {
    if (!incoming.isPaired) return existing
    val idx = existing.indexOfFirst { it.deviceId == incoming.deviceId }
    val updated =
      if (idx >= 0) {
        existing.mapIndexed { i, c ->
          if (i == idx) incoming.copy(orderIndex = i) else c.copy(orderIndex = i)
        }
      } else {
        if (existing.size >= maxContacts) return existing
        existing.mapIndexed { i, c -> c.copy(orderIndex = i) } +
          incoming.copy(orderIndex = existing.size)
      }
    return updated.take(maxContacts).mapIndexed { index, contact ->
      contact.copy(orderIndex = index)
    }
  }

  fun reorderContact(
    existing: List<IntercomContact>,
    deviceId: String,
    delta: Int,
  ): List<IntercomContact> {
    val ordered = existing.sortedBy { it.orderIndex }.toMutableList()
    val idx = ordered.indexOfFirst { it.deviceId == deviceId }
    if (idx < 0) return existing
    val targetIdx = (idx + delta).coerceIn(0, ordered.lastIndex)
    if (targetIdx == idx) return existing
    val item = ordered.removeAt(idx)
    ordered.add(targetIdx, item)
    return ordered.mapIndexed { i, c -> c.copy(orderIndex = i) }
  }

  fun removeContact(
    existing: List<IntercomContact>,
    deviceId: String,
  ): List<IntercomContact> =
    existing
      .filterNot { it.deviceId == deviceId }
      .sortedBy { it.orderIndex }
      .mapIndexed { i, c -> c.copy(orderIndex = i) }
}
