package com.example.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Base64
import com.example.model.CameraSlot
import com.example.model.DiscoveredNetworkCamera
import com.example.model.NvrProtocolPreset
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStreamReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/**
 * Discovers ALL IP cameras and multi-channel NVRs on the local LAN across multiple protocols:
 * 1. ONVIF WS-Discovery (UDP multicast 239.255.255.250:3702) + TCP port 8899/80 ONVIF probe
 * 2. EseeCloud / Juanvision NVR & IP cameras (TCP 10000 / 8000 / 8899 / 80 / 554)
 * 3. XMEye / NetSurveillance / XiongMai Sofia (UDP broadcast 34569 + TCP 34567)
 * 4. Dahua / Amcrest DHIP DHDiscover (UDP multicast/broadcast 37810 + TCP 37777)
 * 5. SSDP / UPnP M-SEARCH (UDP multicast 239.255.255.250:1900)
 * 6. mDNS / Bonjour (_rtsp._tcp.) via Android NsdManager
 * 7. Fast parallel /24 local subnet port sweep (RTSP 554/8554/80 + HTTP/MJPEG 81/8080/80 + SDK ports)
 */
class NetworkCameraDiscoveryManager(private val context: Context) {

  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(2, TimeUnit.SECONDS)
      .readTimeout(3, TimeUnit.SECONDS)
      .writeTimeout(2, TimeUnit.SECONDS)
      .build()

  private val commonRtspPaths =
    listOf(
      "/stream1",
      "/stream2",
      "/ch0_0.264",
      "/ch0_1.264",
      "/live/ch00_0",
      "/live/ch00_1",
      "/ch0_0",
      "/ch0_1",
      "/live",
      "/live/ch0",
      "/h264Preview_01_sub",
      "/h264Preview_01_main",
      "/Streaming/Channels/101",
      "/Streaming/Channels/102",
      "/cam/realmonitor?channel=1&subtype=1",
      "/cam/realmonitor?channel=1&subtype=0",
      "/axis-media/media.amp",
      "/videoMain",
      "/videoSub",
      "/h264_stream",
      "/ch0_0.h264",
      "/11",
      "/12",
      "/unicast",
      "/",
    )

  private val commonHttpSnapshotPaths =
    listOf(
      "/cgi-bin/snapshot.cgi?chn=0&u=admin&p=",
      "/cgi-bin/snapshot.cgi?chn=1&u=admin&p=",
      "/capture",
      "/snapshot.jpg",
      "/snap.jpg",
      "/jpg/image.jpg",
      "/mjpeg",
      "/video.mjpg",
      "/axis-cgi/mjpg/video.cgi",
      "/axis-cgi/jpg/image.cgi",
    )

  suspend fun discoverAllCameras(
    customSubnetsOrIps: String = "",
  ): List<DiscoveredNetworkCamera> =
    withContext(Dispatchers.IO) {
      val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
      val multicastLock =
        wifiManager?.createMulticastLock("campanel_camera_discovery")?.apply {
          setReferenceCounted(true)
          runCatching { acquire() }
        }

      val resultsByKey = ConcurrentHashMap<String, DiscoveredNetworkCamera>()
      val localIp = findLocalLanIpv4()
      val subnetBroadcast = localIp?.let {
        val parts = it.split(".")
        if (parts.size == 4) "${parts[0]}.${parts[1]}.${parts[2]}.255" else null
      }

      try {
        coroutineScope {
          val onvifJob = async {
            discoverOnvif().forEach { cam ->
              val key = cam.ipAddress.ifBlank { cam.id }
              resultsByKey[key] = cam
            }
          }
          val hikvisionJob = async {
            discoverHikvisionSadp().forEach { cam ->
              val key = cam.ipAddress.ifBlank { cam.id }
              resultsByKey.putIfAbsent(key, cam)
            }
          }
          val xmeyeJob = async {
            discoverXmeye(subnetBroadcast).forEach { cam ->
              val key = cam.ipAddress.ifBlank { cam.id }
              resultsByKey.putIfAbsent(key, cam)
            }
          }
          val dahuaJob = async {
            discoverDahua(subnetBroadcast).forEach { cam ->
              val key = cam.ipAddress.ifBlank { cam.id }
              resultsByKey.putIfAbsent(key, cam)
            }
          }
          val ssdpJob = async {
            discoverSsdp().forEach { cam ->
              val key = cam.ipAddress.ifBlank { cam.id }
              resultsByKey.putIfAbsent(key, cam)
            }
          }
          val mdnsJob = async {
            discoverMdnsRtsp().forEach { cam ->
              val key = cam.ipAddress.ifBlank { cam.id }
              resultsByKey.putIfAbsent(key, cam)
            }
          }
          val tuyaUdpJob = async {
            discoverTuyaLscUdpCameras().forEach { cam ->
              val key = cam.ipAddress.ifBlank { cam.id }
              resultsByKey.putIfAbsent(key, cam)
            }
          }
          val subnetJob = async {
            scanAllSubnetsAndCustomTargets(localIp, customSubnetsOrIps).forEach { cam ->
              val key = cam.ipAddress.ifBlank { cam.id }
              val existing = resultsByKey[key]
              if (existing == null) {
                resultsByKey[key] = cam
              } else {
                resultsByKey[key] =
                  existing.copy(
                    candidateStreamUrl = existing.candidateStreamUrl.ifBlank { cam.candidateStreamUrl },
                    rtspPort = if (existing.rtspPort != 554) existing.rtspPort else cam.rtspPort,
                    hardwareInfo = existing.hardwareInfo.ifBlank { cam.hardwareInfo },
                    isNvr = existing.isNvr || cam.isNvr,
                    detectedChannels = maxOf(existing.detectedChannels, cam.detectedChannels),
                    xAddrs = existing.xAddrs.ifBlank { cam.xAddrs },
                  )
              }
            }
          }
          awaitAll(onvifJob, hikvisionJob, xmeyeJob, dahuaJob, ssdpJob, mdnsJob, tuyaUdpJob, subnetJob)
        }
      } finally {
        if (multicastLock?.isHeld == true) {
          runCatching { multicastLock.release() }
        }
      }

      resultsByKey.values.sortedWith(
        compareBy<DiscoveredNetworkCamera> {
          when (it.discoveryType) {
            "LSC Cloud" -> 0
            "Tapo" -> 1
            "ONVIF" -> 2
            "EseeCloud" -> 3
            "LSC" -> 4
            "XMEye" -> 5
            "Dahua" -> 6
            "Hikvision" -> 7
            "RTSP" -> 8
            "RTSPS" -> 9
            "RTMP" -> 10
            "mDNS" -> 11
            "HTTP/MJPEG" -> 12
            else -> 13
          }
        }.thenBy { it.ipAddress }
      )
    }

  /**
   * Resolves a playable RTSP or HTTP URL for any discovered camera (channel 0 by default).
   */
  suspend fun resolveStreamUri(
    camera: DiscoveredNetworkCamera,
    username: String,
    password: String,
  ): Result<String> = resolveChannelStreamUri(camera, channelIndex = 0, username = username, password = password)

  /**
   * Resolves a playable RTSP or HTTP URL for a specific NVR/camera channel (`channelIndex` 0 = K1).
   */
  suspend fun resolveChannelStreamUri(
    camera: DiscoveredNetworkCamera,
    channelIndex: Int,
    username: String,
    password: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val ch = channelIndex.coerceAtLeast(0)
        val ip = camera.ipAddress.trim()

        // 0. Pre-allocated stream URL (e.g., if directly provided on the camera entry)
        if (camera.discoveryType == "LSC Cloud" || camera.xAddrs.startsWith("tuya_cloud://")) {
          val existingCloudUrl = camera.resolvedStreamUrl?.takeIf { it.isNotBlank() } ?: camera.candidateStreamUrl
          if (existingCloudUrl.startsWith("rtsp", ignoreCase = true) ||
            existingCloudUrl.startsWith("http", ignoreCase = true)
          ) {
            return@runCatching existingCloudUrl
          }
          error("Kamera nemá přiřazenou RTSP/HLS adresu. Přidejte ji ručně pomocí RTSP nebo go2rtc bridge.")
        }

        // 1. Try ONVIF GetProfiles + GetStreamUri (supports multi-channel NVRs on xAddrs or port 2020/8899/80)
        val candidateXAddrs =
          buildList {
            if (camera.xAddrs.isNotBlank()) add(camera.xAddrs)
            if (ip.isNotBlank()) {
              if (isTcpPortOpen(ip, 2020, 250)) add("http://$ip:2020/onvif/device_service")
              if (isTcpPortOpen(ip, 8899, 250)) add("http://$ip:8899/onvif/device_service")
              if (isTcpPortOpen(ip, 80, 250)) add("http://$ip/onvif/device_service")
            }
          }.distinct()

        for (xAddr in candidateXAddrs) {
          val onvifUri =
            runCatching {
              resolveOnvifStreamUriForChannel(xAddr, ch, username, password)
            }.getOrNull()
          if (!onvifUri.isNullOrBlank()) {
            return@runCatching onvifUri
          }
        }

        // 2. If single-channel HTTP/MJPEG camera already has a verified snapshot URL (and channel == 0)
        if (ch == 0 && camera.discoveryType == "HTTP/MJPEG" && camera.candidateStreamUrl.startsWith("http")) {
          return@runCatching camera.candidateStreamUrl
        }

        // 3. Probe RTSP paths prioritized by camera/NVR family across candidate RTSP ports
        var sawAuthFailure = false
        if (ip.isNotBlank() && !ip.equals("Cloud", ignoreCase = true)) {
          val portsToTry =
            listOf(camera.rtspPort, 554, 80, 8554, 10554, 6554, 1554, 7447, 5554)
              .distinct()
              .filter { isTcpPortOpen(ip, it, 280) }
          val candidatePaths = buildPrioritizedRtspPaths(camera.discoveryType, ch, username, password)
          for (port in portsToTry) {
            val probeOutcome =
              probeWorkingRtspPath(
                ip = ip,
                port = port,
                username = username,
                password = password,
                paths = candidatePaths,
              )
            if (probeOutcome.workingUrl != null) {
              return@runCatching probeOutcome.workingUrl
            }
            if (probeOutcome.sawUnauthorized) {
              sawAuthFailure = true
            }
          }
        }

        // 4. Probe EseeCloud HTTP /livestream/ & CGI snapshot (works on firmware without RTSP)
        if (ip.isNotBlank() && (camera.discoveryType == "EseeCloud" || camera.isNvr)) {
          val httpLive = probeEseeCloudHttpLivestream(ip, ch, username, password)
          if (httpLive != null) {
            return@runCatching httpLive
          }
          val httpSnap = probeEseeCloudHttpSnapshot(ip, ch, username, password)
          if (httpSnap != null) {
            return@runCatching httpSnap
          }
        }

        if (sawAuthFailure) {
          error("Kamera/NVR na $ip odmítla přihlášení (401). Zkontrolujte jméno a heslo zařízení.")
        }

        // 5. Fallback ONLY when RTSP/RTMP/RTSPS port actually responds on the host
        if ((camera.discoveryType == "RTMP") && ip.isNotBlank() && isTcpPortOpen(ip, 1935, 250)) {
          return@runCatching camera.candidateStreamUrl.ifBlank { "rtmp://$ip:1935/bcs/channel${ch}_main.bcs" }
        }
        if ((camera.discoveryType == "RTSPS" || camera.discoveryType == "UniFi") && ip.isNotBlank() && isTcpPortOpen(ip, 7441, 250)) {
          return@runCatching camera.candidateStreamUrl.ifBlank { "rtsps://$ip:7441/stream" }
        }
        if (ip.isNotBlank() && rtspPortAvailable(ip, camera.rtspPort)) {
          val u = username.ifBlank { "admin" }
          val chTwo = String.format(Locale.US, "%02d", ch + 1)
          return@runCatching when (camera.discoveryType) {
            "Tapo" -> "rtsp://$ip:${camera.rtspPort}/stream1"
            "EseeCloud" -> "rtsp://$ip:${camera.rtspPort}/ch${ch}_0.264"
            "XMEye" -> "rtsp://$ip:${camera.rtspPort}/user=$u&password=$password&channel=${ch + 1}&stream=0.sdp"
            "Dahua" -> "rtsp://$ip:${camera.rtspPort}/cam/realmonitor?channel=${ch + 1}&subtype=1"
            "Hikvision" -> "rtsp://$ip:${camera.rtspPort}/Streaming/Channels/${ch + 1}02"
            "Reolink" -> "rtsp://$ip:${camera.rtspPort}/h264Preview_${chTwo}_sub"
            "Uniview" -> "rtsp://$ip:${camera.rtspPort}/unicast/c${ch + 1}/s1/live"
            "VIGI" -> "rtsp://$ip:${camera.rtspPort}/ch${ch + 1}/sub/av_stream"
            "Swann" -> "rtsp://$ip:${camera.rtspPort}/ch${chTwo}/1"
            "Foscam" -> "rtsp://$ip:${camera.rtspPort}/videoSub"
            "Synology" -> "rtsp://$ip:${camera.rtspPort}/Sms=${ch + 1}.unicast"
            "UniFi" -> "rtsp://$ip:${camera.rtspPort}/stream"
            "LSC" -> "rtsp://$ip:${camera.rtspPort}/h264_stream"
            else ->
              if (ch == 0 && camera.candidateStreamUrl.isNotBlank()) camera.candidateStreamUrl
              else "rtsp://$ip:${camera.rtspPort}/ch${ch}_0.264"
          }
        }

        if (ch == 0 && camera.candidateStreamUrl.startsWith("http")) {
          return@runCatching camera.candidateStreamUrl
        }

        error(
          "Na $ip (kanál ${ch + 1}) neodpovídá RTSP (port ${camera.rtspPort}/80), ONVIF (8899) ani HTTP snímek. V menu NVR na monitoru povolte RTSP/ONVIF a ověřte heslo."
        )
      }
    }

  data class NvrBatchResult(
    val slots: List<CameraSlot>,
    val connectedCount: Int,
    val statusMessage: String,
  )

  /**
   * Connects 4 consecutive channels (`startChannelZeroBased` .. `+3`) from a multi-channel NVR
   * such as EseeCloud, ONVIF NVR, XMEye, Dahua, or Hikvision.
   */
  suspend fun connectNvrFourChannels(
    ipAddress: String,
    preset: NvrProtocolPreset,
    rtspPort: Int,
    username: String,
    password: String,
    startChannelZeroBased: Int = 0,
  ): Result<NvrBatchResult> =
    connectNvrChannels(
      ipAddress = ipAddress,
      preset = preset,
      rtspPort = rtspPort,
      username = username,
      password = password,
      channelsZeroBased = (0..3).map { (startChannelZeroBased + it).coerceIn(0, 7) },
    )

  /**
   * Connects specific NVR channels (`channelsZeroBased`, 1..4 unique channels in `0..7`) sequentially
   * into dashboard slots `0 until channels.size`, preserving any untouched slots from `existingSlots`.
   */
  suspend fun connectNvrChannels(
    ipAddress: String,
    preset: NvrProtocolPreset,
    rtspPort: Int,
    username: String,
    password: String,
    channelsZeroBased: List<Int>,
    existingSlots: List<CameraSlot> = (0..3).map { CameraSlot(slotIndex = it) },
  ): Result<NvrBatchResult> =
    withContext(Dispatchers.IO) {
      runCatching {
        val ip = ipAddress.trim()
        require(ip.isNotBlank()) { "Zadejte IP adresu NVR v místní síti." }

        val targetChannels =
          channelsZeroBased.map { it.coerceIn(0, 7) }.distinct().take(4).ifEmpty { listOf(0, 1, 2, 3) }

        val reachablePorts =
          listOf(rtspPort, 554, 80, 2020, 8000, 8080, 8899, 8554, 9000, 1935, 7441, 7447, 5000, 88, 888, 5555, 10000, 34567, 37777, 64444)
            .distinct()
            .filter { isTcpPortOpen(ip, it, timeoutMs = 450) }

        if (reachablePorts.isEmpty()) {
          error("NVR na adrese $ip není v síti dostupné (neodpovídá žádný port 80/554/2020/8899/10000). Zkontrolujte místní IP adresu a Wi-Fi.")
        }

        val xAddrs =
          when {
            2020 in reachablePorts -> "http://$ip:2020/onvif/device_service"
            8899 in reachablePorts -> "http://$ip:8899/onvif/device_service"
            80 in reachablePorts -> "http://$ip/onvif/device_service"
            else -> ""
          }

        val nvrDevice =
          DiscoveredNetworkCamera(
            id = "nvr_manual_$ip",
            name = preset.label,
            ipAddress = ip,
            discoveryType = preset.id,
            xAddrs = xAddrs,
            rtspPort = rtspPort.takeIf { it > 0 } ?: 554,
            isNvr = true,
            detectedChannels = targetChannels.size,
          )

        val resolvedSlots =
          (0..3).map { idx -> existingSlots.getOrNull(idx)?.copy(slotIndex = idx) ?: CameraSlot(slotIndex = idx) }.toMutableList()
        var successCount = 0
        var lastError: String? = null

        targetChannels.forEachIndexed { slotIdx, ch ->
          val res =
            resolveChannelStreamUri(
              camera = nvrDevice,
              channelIndex = ch,
              username = username.trim(),
              password = password,
            )
          res
            .onSuccess { uri ->
              successCount++
              resolvedSlots[slotIdx] =
                CameraSlot(
                  slotIndex = slotIdx,
                  name = "NVR K${ch + 1}",
                  streamUrl = uri,
                  username = username.trim(),
                  password = password,
                  onvifDeviceAddress = ip,
                  protocolLabel = preset.id,
                )
            }
            .onFailure { err ->
              lastError = err.localizedMessage
              resolvedSlots[slotIdx] =
                CameraSlot(
                  slotIndex = slotIdx,
                  name = "NVR K${ch + 1}",
                  streamUrl = "",
                  username = username.trim(),
                  password = password,
                  onvifDeviceAddress = ip,
                  protocolLabel = preset.id,
                )
            }
        }

        if (successCount == 0) {
          val portsHint = reachablePorts.joinToString(", ")
          val chSummary = targetChannels.joinToString(", ") { "K${it + 1}" }
          error(
            lastError
              ?: "NVR na $ip odpovídá na portech [$portsHint], ale nepodařilo se otevřít kanály ($chSummary)."
          )
        }

        val chSummary = targetChannels.joinToString(", ") { "K${it + 1}" }
        val msg =
          if (successCount == targetChannels.size) {
            "Připojeno $successCount kanálů NVR (${preset.label}: $chSummary) z $ip."
          } else {
            "Připojeno $successCount z ${targetChannels.size} kanálů NVR ($chSummary) z $ip.${lastError?.let { " ($it)" } ?: ""}"
          }
        NvrBatchResult(slots = resolvedSlots, connectedCount = successCount, statusMessage = msg)
      }
    }

  private fun rtspPortAvailable(ip: String, port: Int): Boolean =
    isTcpPortOpen(ip, port, timeoutMs = 250)

  private fun buildPrioritizedRtspPaths(
    discoveryType: String,
    channelIndex: Int,
    username: String,
    password: String,
  ): List<String> {
    val u = username.ifBlank { "admin" }
    val ch = channelIndex.coerceAtLeast(0)
    val chTwoDigit = String.format(Locale.US, "%02d", ch)
    val chOneBased = ch + 1
    val chOneTwoDigit = String.format(Locale.US, "%02d", chOneBased)

    val eseeJooanPaths =
      listOf(
        "/ch${ch}_1.264",
        "/ch${ch}_0.264",
        "/live/ch${chTwoDigit}_1",
        "/live/ch${chTwoDigit}_0",
        "/ch${ch}_1",
        "/ch${ch}_0",
        "/live/ch$ch",
        "/live/ch$chOneBased",
        "/11",
        "/12",
      )
    val xmeyePaths =
      listOf(
        "/user=$u&password=$password&channel=$chOneBased&stream=1.sdp",
        "/user=${u}_password=${password}_channel=${chOneBased}_stream=1.sdp",
        "/user=$u&password=$password&channel=$chOneBased&stream=0.sdp",
        "/user=${u}_password=${password}_channel=${chOneBased}_stream=0.sdp",
      )
    val dahuaPaths =
      listOf(
        "/cam/realmonitor?channel=$chOneBased&subtype=1",
        "/cam/realmonitor?channel=$chOneBased&subtype=0",
      )
    val hikvisionPaths =
      listOf(
        "/Streaming/Channels/${chOneBased}02",
        "/Streaming/Channels/${chOneBased}01",
        "/h264/ch$chOneBased/sub/av_stream",
        "/h264/ch$chOneBased/main/av_stream",
        "/ISAPI/Streaming/channels/${chOneBased}02",
        "/ISAPI/Streaming/channels/${chOneBased}01",
      )
    val reolinkPaths =
      listOf(
        "/h264Preview_${chOneTwoDigit}_sub",
        "/h264Preview_${chOneTwoDigit}_main",
        "/Preview_${chOneTwoDigit}_sub",
        "/Preview_${chOneTwoDigit}_main",
      )

    val tapoPaths =
      listOf(
        "/stream1",
        "/stream2",
        "/stream3",
      )

    val univiewPaths =
      listOf(
        "/unicast/c$chOneBased/s1/live",
        "/unicast/c$chOneBased/s0/live",
        "/media/video2",
        "/media/video1",
      )

    val vigiPaths =
      listOf(
        "/ch$chOneBased/sub/av_stream",
        "/ch$chOneBased/main/av_stream",
        "/stream2",
        "/stream1",
      )

    val swannZosiPaths =
      listOf(
        "/ch$chOneTwoDigit/1",
        "/ch$chOneTwoDigit/0",
        "/Streaming/Channels/${chOneBased}02",
        "/Streaming/Channels/${chOneBased}01",
        "/live/ch${chTwoDigit}_1",
        "/live/ch${chTwoDigit}_0",
      )

    val foscamPaths =
      listOf(
        "/videoSub",
        "/videoMain",
        "/live/ch$chOneBased",
      )

    val synologyPaths =
      listOf(
        "/Sms=$chOneBased.unicast",
        "/cam$chOneBased",
        "/live/ch$chOneBased",
      )

    val lscTuyaPaths =
      listOf(
        "/h264_stream",
        "/live/ch0",
        "/live/ch00_0",
        "/live/ch00_1",
        "/stream0",
        "/stream1",
        "/stream2",
        "/mpeg4",
        "/ch0_0.264",
        "/main",
        "/sub",
        "/onvif1",
        "/Streaming/Channels/101",
      )

    return when (discoveryType) {
      "Tapo" -> (tapoPaths + commonRtspPaths).distinct()
      "EseeCloud" -> (eseeJooanPaths + xmeyePaths + dahuaPaths + commonRtspPaths).distinct()
      "XMEye" -> (xmeyePaths + eseeJooanPaths + commonRtspPaths).distinct()
      "Dahua" -> (dahuaPaths + eseeJooanPaths + commonRtspPaths).distinct()
      "Hikvision" -> (hikvisionPaths + swannZosiPaths + eseeJooanPaths + commonRtspPaths).distinct()
      "Reolink" -> (reolinkPaths + commonRtspPaths).distinct()
      "Uniview" -> (univiewPaths + commonRtspPaths).distinct()
      "VIGI" -> (vigiPaths + tapoPaths + hikvisionPaths + commonRtspPaths).distinct()
      "Swann" -> (swannZosiPaths + hikvisionPaths + eseeJooanPaths + commonRtspPaths).distinct()
      "Foscam" -> (foscamPaths + commonRtspPaths).distinct()
      "Synology" -> (synologyPaths + commonRtspPaths).distinct()
      "UniFi" -> listOf("/stream", "/$chOneBased") + commonRtspPaths
      "LSC" -> (lscTuyaPaths + commonRtspPaths).distinct()
      else ->
        if (ch == 0) {
          (commonRtspPaths + hikvisionPaths + eseeJooanPaths + xmeyePaths + dahuaPaths + reolinkPaths + univiewPaths + lscTuyaPaths).distinct()
        } else {
          (hikvisionPaths + eseeJooanPaths + xmeyePaths + dahuaPaths + reolinkPaths + univiewPaths + vigiPaths + swannZosiPaths + synologyPaths).distinct()
        }
    }
  }

  // --- 1. ONVIF WS-Discovery ---

  private fun discoverOnvif(timeoutMs: Long = 2600L): List<DiscoveredNetworkCamera> {
    val discovered = LinkedHashMap<String, DiscoveredNetworkCamera>()
    var socket: DatagramSocket? = null
    try {
      socket =
        DatagramSocket(null).apply {
          reuseAddress = true
          bind(InetSocketAddress(0))
          soTimeout = 500
        }
      val multicastAddr = InetAddress.getByName("239.255.255.250")
      val probes =
        listOf(
          buildWsDiscoveryProbe("dn:NetworkVideoTransmitter"),
          buildWsDiscoveryProbe("tds:Device"),
        )
      for (probe in probes) {
        val bytes = probe.toByteArray(Charsets.UTF_8)
        runCatching { socket.send(DatagramPacket(bytes, bytes.size, multicastAddr, 3702)) }
      }
      val deadline = System.currentTimeMillis() + timeoutMs
      val buf = ByteArray(16384)
      while (System.currentTimeMillis() < deadline) {
        val rxPacket = DatagramPacket(buf, buf.size)
        try {
          socket.receive(rxPacket)
          val xml = String(rxPacket.data, 0, rxPacket.length, Charsets.UTF_8)
          val senderIp = rxPacket.address?.hostAddress.orEmpty()
          val parsed = parseProbeMatch(xml, senderIp)
          if (parsed != null && parsed.xAddrs.isNotBlank()) {
            discovered[parsed.ipAddress.ifBlank { parsed.xAddrs }] = parsed
          }
        } catch (_: SocketTimeoutException) {
          // continue until deadline
        }
      }
    } finally {
      runCatching { socket?.close() }
    }
    return discovered.values.toList()
  }

  // --- 2. SSDP / UPnP Discovery ---

  private fun discoverSsdp(timeoutMs: Long = 2200L): List<DiscoveredNetworkCamera> {
    val found = LinkedHashMap<String, DiscoveredNetworkCamera>()
    var socket: DatagramSocket? = null
    try {
      socket =
        DatagramSocket(null).apply {
          reuseAddress = true
          bind(InetSocketAddress(0))
          soTimeout = 450
        }
      val mSearch =
        "M-SEARCH * HTTP/1.1\r\n" +
          "HOST: 239.255.255.250:1900\r\n" +
          "MAN: \"ssdp:discover\"\r\n" +
          "MX: 2\r\n" +
          "ST: ssdp:all\r\n\r\n"
      val bytes = mSearch.toByteArray(Charsets.UTF_8)
      val addr = InetAddress.getByName("239.255.255.250")
      runCatching { socket.send(DatagramPacket(bytes, bytes.size, addr, 1900)) }

      val deadline = System.currentTimeMillis() + timeoutMs
      val buf = ByteArray(8192)
      while (System.currentTimeMillis() < deadline) {
        val pkt = DatagramPacket(buf, buf.size)
        try {
          socket.receive(pkt)
          val resp = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
          val ip = pkt.address?.hostAddress.orEmpty()
          if (ip.isBlank()) continue
          val lower = resp.lowercase(Locale.US)
          val looksLikeCamera =
            lower.contains("camera") ||
              lower.contains("ipcam") ||
              lower.contains("nvr") ||
              lower.contains("dvr") ||
              lower.contains("hikvision") ||
              lower.contains("dahua") ||
              lower.contains("uniview") ||
              lower.contains("axis") ||
              lower.contains("reolink") ||
              lower.contains("foscam") ||
              lower.contains("tapo") ||
              lower.contains("vigi") ||
              lower.contains("tuya") ||
              lower.contains("smartlife") ||
              lower.contains("digitalsecuritycamera")
          if (!looksLikeCamera) continue

          val serverHeader =
            Regex("(?im)^SERVER:\\s*(.+)$").find(resp)?.groupValues?.getOrNull(1)?.trim().orEmpty()
          found[ip] =
            DiscoveredNetworkCamera(
              id = "ssdp_$ip",
              name = serverHeader.take(28).ifBlank { "UPnP Kamera ($ip)" },
              ipAddress = ip,
              discoveryType = "SSDP",
              candidateStreamUrl = "rtsp://$ip:554/stream1",
              hardwareInfo = serverHeader.take(40),
            )
        } catch (_: SocketTimeoutException) {
          // continue
        }
      }
    } finally {
      runCatching { socket?.close() }
    }
    return found.values.toList()
  }

  // --- 3. mDNS / Bonjour (_rtsp._tcp.) ---

  private suspend fun discoverMdnsRtsp(timeoutMs: Long = 2400L): List<DiscoveredNetworkCamera> {
    val found = ConcurrentHashMap<String, DiscoveredNetworkCamera>()
    val nsdManager =
      context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
        ?: return emptyList()

    val listener =
      object : NsdManager.DiscoveryListener {
        override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
        override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
        override fun onDiscoveryStarted(serviceType: String?) = Unit
        override fun onDiscoveryStopped(serviceType: String?) = Unit
        override fun onServiceLost(serviceInfo: NsdServiceInfo?) = Unit

        override fun onServiceFound(serviceInfo: NsdServiceInfo?) {
          val info = serviceInfo ?: return
          @Suppress("DEPRECATION")
          nsdManager.resolveService(
            info,
            object : NsdManager.ResolveListener {
              override fun onResolveFailed(si: NsdServiceInfo?, err: Int) = Unit
              override fun onServiceResolved(resolved: NsdServiceInfo?) {
                val res = resolved ?: return
                val hostAddr =
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    res.hostAddresses.firstOrNull { it is Inet4Address }?.hostAddress
                  } else {
                    @Suppress("DEPRECATION")
                    res.host?.hostAddress
                  } ?: return
                val port = res.port.takeIf { it > 0 } ?: 554
                val name = res.serviceName?.takeIf { it.isNotBlank() } ?: "RTSP ($hostAddr)"
                found[hostAddr] =
                  DiscoveredNetworkCamera(
                    id = "mdns_${hostAddr}_$port",
                    name = name.take(28),
                    ipAddress = hostAddr,
                    discoveryType = "mDNS",
                    rtspPort = port,
                    candidateStreamUrl = "rtsp://$hostAddr:$port/stream1",
                    hardwareInfo = "Bonjour _rtsp._tcp:$port",
                  )
              }
            },
          )
        }
      }

    runCatching {
      nsdManager.discoverServices("_rtsp._tcp.", NsdManager.PROTOCOL_DNS_SD, listener)
      delay(timeoutMs)
    }
    runCatching { nsdManager.stopServiceDiscovery(listener) }
    return found.values.toList()
  }

  // --- 1b. XMEye / NetSurveillance / XiongMai Discovery (UDP 34569) ---

  private fun discoverXmeye(
    subnetBroadcast: String?,
    timeoutMs: Long = 2200L,
  ): List<DiscoveredNetworkCamera> {
    val found = LinkedHashMap<String, DiscoveredNetworkCamera>()
    var socket: DatagramSocket? = null
    try {
      socket =
        DatagramSocket(null).apply {
          reuseAddress = true
          broadcast = true
          bind(InetSocketAddress(0))
          soTimeout = 450
        }
      // XiongMai / Sofia 20-byte search packet: ff 00..00 fa 05 00 00 00 00
      val probe =
        byteArrayOf(
          0xFF.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
          0x00, 0x00, 0x00, 0x00, 0xFA.toByte(), 0x05, 0x00, 0x00, 0x00, 0x00,
        )
      val targets =
        listOfNotNull("255.255.255.255", subnetBroadcast).distinct()
      for (host in targets) {
        runCatching {
          socket.send(DatagramPacket(probe, probe.size, InetAddress.getByName(host), 34569))
        }
      }

      val deadline = System.currentTimeMillis() + timeoutMs
      val buf = ByteArray(8192)
      while (System.currentTimeMillis() < deadline) {
        val pkt = DatagramPacket(buf, buf.size)
        try {
          socket.receive(pkt)
          val ip = pkt.address?.hostAddress.orEmpty()
          if (ip.isBlank()) continue
          val payload = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
          val hostName =
            Regex("\"HostName\"\\s*:\\s*\"([^\"]+)\"")
              .find(payload)?.groupValues?.getOrNull(1)?.trim()
          val version =
            Regex("\"Version\"\\s*:\\s*\"([^\"]+)\"")
              .find(payload)?.groupValues?.getOrNull(1)?.trim().orEmpty()
          val tcpPort =
            Regex("\"TCPPort\"\\s*:\\s*(\\d+)")
              .find(payload)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 34567

          found[ip] =
            DiscoveredNetworkCamera(
              id = "xmeye_$ip",
              name = hostName?.takeIf { it.isNotBlank() } ?: "XMEye Kamera ($ip)",
              ipAddress = ip,
              discoveryType = "XMEye",
              rtspPort = 554,
              candidateStreamUrl = "rtsp://$ip:554/user=admin&password=&channel=1&stream=0.sdp",
              hardwareInfo =
                "Sofia :$tcpPort" +
                  if (version.isNotBlank()) " · ${version.take(18)}" else "",
            )
        } catch (_: SocketTimeoutException) {
          // continue
        }
      }
    } finally {
      runCatching { socket?.close() }
    }
    return found.values.toList()
  }

  // --- 1c. Dahua / Amcrest / Lorex DHDiscover (UDP 37810) ---

  private fun discoverDahua(
    subnetBroadcast: String?,
    timeoutMs: Long = 2200L,
  ): List<DiscoveredNetworkCamera> {
    val found = LinkedHashMap<String, DiscoveredNetworkCamera>()
    var socket: DatagramSocket? = null
    try {
      socket =
        DatagramSocket(null).apply {
          reuseAddress = true
          broadcast = true
          bind(InetSocketAddress(0))
          soTimeout = 450
        }
      // Dahua DHIP/DHDiscover JSON-RPC search payload
      val jsonSearch =
        """{"method":"DHDiscover.search","params":{"mac":"","uni":1}}"""
          .toByteArray(Charsets.UTF_8)
      val dhipHeader =
        byteArrayOf(
          0x20, 0x00, 0x00, 0x00, 0x44, 0x48, 0x49, 0x50, // "DHIP"
          0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
          jsonSearch.size.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
          jsonSearch.size.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        ) + jsonSearch

      val targets =
        listOfNotNull("239.255.255.251", "255.255.255.255", subnetBroadcast).distinct()
      for (host in targets) {
        val addr = runCatching { InetAddress.getByName(host) }.getOrNull() ?: continue
        runCatching { socket.send(DatagramPacket(dhipHeader, dhipHeader.size, addr, 37810)) }
        runCatching { socket.send(DatagramPacket(jsonSearch, jsonSearch.size, addr, 37810)) }
      }

      val deadline = System.currentTimeMillis() + timeoutMs
      val buf = ByteArray(8192)
      while (System.currentTimeMillis() < deadline) {
        val pkt = DatagramPacket(buf, buf.size)
        try {
          socket.receive(pkt)
          val ip = pkt.address?.hostAddress.orEmpty()
          if (ip.isBlank()) continue
          val payload = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
          val deviceType =
            Regex("\"DeviceType\"\\s*:\\s*\"([^\"]+)\"")
              .find(payload)?.groupValues?.getOrNull(1)?.trim()
          val machineName =
            Regex("\"MachineName\"\\s*:\\s*\"([^\"]+)\"")
              .find(payload)?.groupValues?.getOrNull(1)?.trim()
          val serial =
            Regex("\"SerialNo\"\\s*:\\s*\"([^\"]+)\"")
              .find(payload)?.groupValues?.getOrNull(1)?.trim().orEmpty()

          found[ip] =
            DiscoveredNetworkCamera(
              id = "dahua_$ip",
              name = (machineName?.takeIf { it.isNotBlank() } ?: deviceType ?: "Dahua ($ip)").take(28),
              ipAddress = ip,
              discoveryType = "Dahua",
              rtspPort = 554,
              candidateStreamUrl = "rtsp://$ip:554/cam/realmonitor?channel=1&subtype=1",
              hardwareInfo =
                listOfNotNull(deviceType, serial.takeIf { it.isNotBlank() })
                  .joinToString(" · ")
                  .ifBlank { "DHIP :37777" },
            )
        } catch (_: SocketTimeoutException) {
          // continue
        }
      }
    } finally {
      runCatching { socket?.close() }
    }
    return found.values.toList()
  }

  // --- 1d. Hikvision / HiLook / Annke SADP Discovery (UDP 239.255.255.250:37020) ---

  private fun discoverHikvisionSadp(timeoutMs: Long = 2200L): List<DiscoveredNetworkCamera> {
    val found = LinkedHashMap<String, DiscoveredNetworkCamera>()
    var socket: DatagramSocket? = null
    try {
      socket =
        DatagramSocket(null).apply {
          reuseAddress = true
          broadcast = true
          bind(InetSocketAddress(0))
          soTimeout = 450
        }
      val sadpUuid = UUID.randomUUID().toString().uppercase(Locale.US)
      val sadpProbe =
        """<?xml version="1.0" encoding="utf-8"?><Probe><Uuid>$sadpUuid</Uuid><Types>inquiry</Types></Probe>"""
          .toByteArray(Charsets.UTF_8)
      val targets = listOf("239.255.255.250", "255.255.255.255")
      for (host in targets) {
        runCatching {
          socket.send(DatagramPacket(sadpProbe, sadpProbe.size, InetAddress.getByName(host), 37020))
        }
      }

      val deadline = System.currentTimeMillis() + timeoutMs
      val buf = ByteArray(16384)
      while (System.currentTimeMillis() < deadline) {
        val pkt = DatagramPacket(buf, buf.size)
        try {
          socket.receive(pkt)
          val xml = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
          val ipFromXml = extractFirstTagText(xml, "IPv4Address").orEmpty().trim()
          val ip = ipFromXml.ifBlank { pkt.address?.hostAddress.orEmpty() }
          if (ip.isBlank()) continue
          val deviceDesc = extractFirstTagText(xml, "DeviceDescription").orEmpty().trim()
          val deviceSn = extractFirstTagText(xml, "DeviceSN").orEmpty().trim()
          val cmdPort = extractFirstTagText(xml, "CommandPort")?.toIntOrNull() ?: 8000
          val lowerDesc = "$deviceDesc $xml".lowercase(Locale.US)
          val looksNvr =
            lowerDesc.contains("nvr") ||
              lowerDesc.contains("dvr") ||
              lowerDesc.contains("ds-7") ||
              lowerDesc.contains("ds-8") ||
              lowerDesc.contains("ds-9") ||
              (extractFirstTagText(xml, "DigitalChannelNum")?.toIntOrNull() ?: 0) > 1
          val channelCount =
            extractFirstTagText(xml, "DigitalChannelNum")?.toIntOrNull()
              ?: extractFirstTagText(xml, "AnalogChannelNum")?.toIntOrNull()
              ?: if (looksNvr) 4 else 1

          found[ip] =
            DiscoveredNetworkCamera(
              id = "hikvision_sadp_$ip",
              name = deviceDesc.ifBlank { "Hikvision ($ip)" }.take(30),
              ipAddress = ip,
              discoveryType = "Hikvision",
              xAddrs = "http://$ip/onvif/device_service",
              rtspPort = 554,
              candidateStreamUrl = "rtsp://$ip:554/Streaming/Channels/101",
              hardwareInfo =
                buildList {
                  add("SADP :$cmdPort")
                  if (deviceSn.isNotBlank()) add(deviceSn.takeLast(9))
                }.joinToString(" · "),
              isNvr = looksNvr,
              detectedChannels = channelCount.coerceAtLeast(1),
            )
        } catch (_: SocketTimeoutException) {
          // continue
        }
      }
    } finally {
      runCatching { socket?.close() }
    }
    return found.values.toList()
  }

  // --- 4. Multi-Subnet, ARP & Atypical IP Camera/NVR Sweep ---

  private suspend fun scanAllSubnetsAndCustomTargets(
    localIp: String?,
    customSubnetsOrIps: String,
  ): List<DiscoveredNetworkCamera> =
    coroutineScope {
      val targets = LinkedHashSet<String>()
      targets += parseCustomIpOrSubnetTargets(customSubnetsOrIps)
      targets += readArpNeighborIpv4s()
      targets += collectLocalInterfaceSubnetIps()

      if (targets.isEmpty() && localIp != null) {
        val parts = localIp.split(".")
        if (parts.size == 4) {
          val prefix = "${parts[0]}.${parts[1]}.${parts[2]}"
          for (host in 1..254) {
            targets += "$prefix.$host"
          }
        }
      }
      if (targets.isEmpty()) return@coroutineScope emptyList()
      targets.remove(localIp)

      val semaphore = Semaphore(48)
      val jobs =
        targets.map { ip ->
          async(Dispatchers.IO) {
            semaphore.withPermit {
              probeHostForCameraServices(ip)
            }
          }
        }

      jobs.awaitAll().filterNotNull()
    }

  private fun discoverTuyaLscUdpCameras(timeoutMs: Long = 2600L): List<DiscoveredNetworkCamera> {
    val found = ConcurrentHashMap<String, DiscoveredNetworkCamera>()
    val deadline = System.currentTimeMillis() + timeoutMs
    for (port in listOf(6667, 6666)) {
      var socket: DatagramSocket? = null
      try {
        socket =
          DatagramSocket(null).apply {
            reuseAddress = true
            broadcast = true
            bind(InetSocketAddress(port))
            soTimeout = 400
          }
        val buf = ByteArray(4096)
        while (System.currentTimeMillis() < deadline) {
          val pkt = DatagramPacket(buf, buf.size)
          try {
            socket.receive(pkt)
            val bytes = pkt.data.copyOfRange(pkt.offset, pkt.offset + pkt.length)
            val json = decryptTuyaUdpDiscoveryJson(bytes) ?: continue
            val gwId = json.optString("gwId").trim()
            val ip = json.optString("ip").ifBlank { pkt.address?.hostAddress.orEmpty() }
            if (ip.isBlank()) continue
            val productKey = json.optString("productKey")
            val openRtsp =
              listOf(554, 8554, 10554, 6554, 1554, 80, 8080, 8888, 8899)
                .firstOrNull { isTcpPortOpen(ip, it, 200) }
            val hasMediaPort = openRtsp != null
            if (hasMediaPort || productKey.contains("cam", true) || productKey.contains("lsc", true)) {
              val effPort = if (openRtsp in listOf(554, 8554, 10554, 6554, 1554)) openRtsp!! else 554
              found[ip] =
                DiscoveredNetworkCamera(
                  id = "lsc_udp_${gwId.ifBlank { ip }}",
                  name = "LSC / Tuya Kamera ($ip)",
                  ipAddress = ip,
                  discoveryType = "LSC",
                  xAddrs = if (openRtsp == 8899) "http://$ip:8899/onvif/device_service" else "",
                  rtspPort = effPort,
                  candidateStreamUrl = "rtsp://$ip:$effPort/h264_stream",
                  hardwareInfo = buildList {
                    add("Tuya UDP:$port")
                    if (openRtsp != null) add("Port :$openRtsp")
                    if (productKey.isNotBlank()) add(productKey.take(12))
                  }.joinToString(" · "),
                )
            }
          } catch (_: SocketTimeoutException) {
            break
          }
        }
      } catch (_: Throwable) {
        // Port might be occupied by another listener; continue
      } finally {
        runCatching { socket?.close() }
      }
    }
    return found.values.toList()
  }

  private fun decryptTuyaUdpDiscoveryJson(rawBytes: ByteArray): org.json.JSONObject? =
    runCatching {
      val asText = rawBytes.toString(Charsets.UTF_8)
      val braceIdx = asText.indexOf('{')
      val lastBraceIdx = asText.lastIndexOf('}')
      if (braceIdx >= 0 && lastBraceIdx > braceIdx) {
        return@runCatching org.json.JSONObject(asText.substring(braceIdx, lastBraceIdx + 1))
      }
      if (rawBytes.size < 28) return@runCatching null
      val prefix =
        ((rawBytes[0].toInt() and 0xFF) shl 24) or
          ((rawBytes[1].toInt() and 0xFF) shl 16) or
          ((rawBytes[2].toInt() and 0xFF) shl 8) or
          (rawBytes[3].toInt() and 0xFF)
      if (prefix != 0x000055AA) return@runCatching null
      val payloadEnd = rawBytes.size - 8
      if (payloadEnd <= 20) return@runCatching null
      val encrypted = rawBytes.copyOfRange(20, payloadEnd)
      val keyBytes = java.security.MessageDigest.getInstance("MD5").digest("yGAdlopoPVldABfn".toByteArray(Charsets.UTF_8))
      val cipher = javax.crypto.Cipher.getInstance("AES/ECB/PKCS5Padding")
      cipher.init(javax.crypto.Cipher.DECRYPT_MODE, javax.crypto.spec.SecretKeySpec(keyBytes, "AES"))
      val plain = cipher.doFinal(encrypted).toString(Charsets.UTF_8).trim()
      val i = plain.indexOf('{')
      val j = plain.lastIndexOf('}')
      if (i >= 0 && j > i) org.json.JSONObject(plain.substring(i, j + 1)) else null
    }.getOrNull()

  private fun probeHostForCameraServices(ip: String): DiscoveredNetworkCamera? {
    // Check proprietary & standard camera/NVR ports:
    // Tapo ONVIF 2020, RTSP 554/8554/10554/6554/1554/7447, XMEye 34567, Dahua 37777, EseeCloud 10000, ONVIF 8899,
    // Hikvision 8000, RTMP 1935, UniFi RTSPS 7441
    val hasTapoOnvif = isTcpPortOpen(ip, 2020, timeoutMs = 170)
    val rtspPort =
      when {
        isTcpPortOpen(ip, 554, timeoutMs = 210) -> 554
        isTcpPortOpen(ip, 8554, timeoutMs = 210) -> 8554
        isTcpPortOpen(ip, 10554, timeoutMs = 170) -> 10554
        isTcpPortOpen(ip, 6554, timeoutMs = 170) -> 6554
        isTcpPortOpen(ip, 1554, timeoutMs = 170) -> 1554
        isTcpPortOpen(ip, 7447, timeoutMs = 170) -> 7447
        else -> null
      }
    val hasHikvisionPort = !hasTapoOnvif && isTcpPortOpen(ip, 8000, timeoutMs = 170)
    val hasReolinkPort = !hasTapoOnvif && !hasHikvisionPort && isTcpPortOpen(ip, 9000, timeoutMs = 170)
    val hasXmeyePort = !hasTapoOnvif && !hasHikvisionPort && isTcpPortOpen(ip, 34567, timeoutMs = 170)
    val hasDahuaPort = !hasTapoOnvif && !hasHikvisionPort && !hasXmeyePort && isTcpPortOpen(ip, 37777, timeoutMs = 170)
    val hasEseePort = !hasTapoOnvif && !hasHikvisionPort && !hasXmeyePort && !hasDahuaPort && isTcpPortOpen(ip, 10000, timeoutMs = 180)
    val hasOnvif8899 = isTcpPortOpen(ip, 8899, timeoutMs = 170)
    val onvifXAddr =
      when {
        hasTapoOnvif -> "http://$ip:2020/onvif/device_service"
        hasOnvif8899 -> "http://$ip:8899/onvif/device_service"
        else -> ""
      }

    if (hasTapoOnvif) {
      val port = rtspPort ?: 554
      return DiscoveredNetworkCamera(
        id = "tapo_tcp_$ip",
        name = "TP-Link Tapo ($ip)",
        ipAddress = ip,
        discoveryType = "Tapo",
        xAddrs = onvifXAddr,
        rtspPort = port,
        candidateStreamUrl = "rtsp://$ip:$port/stream1",
        hardwareInfo = "TP-Link Tapo · ONVIF :2020 · RTSP :$port",
        isNvr = false,
        detectedChannels = 1,
      )
    }

    if (hasHikvisionPort) {
      val port = rtspPort ?: 554
      return DiscoveredNetworkCamera(
        id = "hikvision_tcp_$ip",
        name = "Hikvision / HiLook ($ip)",
        ipAddress = ip,
        discoveryType = "Hikvision",
        xAddrs = onvifXAddr.ifBlank { "http://$ip/onvif/device_service" },
        rtspPort = port,
        candidateStreamUrl = "rtsp://$ip:$port/Streaming/Channels/101",
        hardwareInfo = "Port 8000 (Hikvision SDK) · RTSP $port",
        isNvr = true,
        detectedChannels = 4,
      )
    }

    if (hasReolinkPort) {
      val port = rtspPort ?: 554
      return DiscoveredNetworkCamera(
        id = "reolink_tcp_$ip",
        name = "Reolink ($ip)",
        ipAddress = ip,
        discoveryType = "Reolink",
        xAddrs = onvifXAddr.ifBlank { "http://$ip/onvif/device_service" },
        rtspPort = port,
        candidateStreamUrl = "rtsp://$ip:$port/h264Preview_01_sub",
        hardwareInfo = "Port 9000 (Reolink) · RTSP $port",
        isNvr = true,
        detectedChannels = 4,
      )
    }

    if (hasXmeyePort) {
      val port = rtspPort ?: 554
      return DiscoveredNetworkCamera(
        id = "xmeye_tcp_$ip",
        name = "XMEye / NetSurv ($ip)",
        ipAddress = ip,
        discoveryType = "XMEye",
        xAddrs = onvifXAddr,
        rtspPort = port,
        candidateStreamUrl = "rtsp://$ip:$port/user=admin&password=&channel=1&stream=0.sdp",
        hardwareInfo = "Port 34567 (Sofia) · RTSP $port",
        isNvr = true,
        detectedChannels = 4,
      )
    }

    if (hasDahuaPort) {
      val port = rtspPort ?: 554
      return DiscoveredNetworkCamera(
        id = "dahua_tcp_$ip",
        name = "Dahua / Generic ($ip)",
        ipAddress = ip,
        discoveryType = "Dahua",
        xAddrs = onvifXAddr,
        rtspPort = port,
        candidateStreamUrl = "rtsp://$ip:$port/cam/realmonitor?channel=1&subtype=1",
        hardwareInfo = "Port 37777 (DHIP) · RTSP $port",
        isNvr = true,
        detectedChannels = 4,
      )
    }

    if (hasEseePort) {
      val effectiveRtspPort =
        rtspPort ?: if (isTcpPortOpen(ip, 80, 170) && probeRtspServerBanner(ip, 80) != null) 80 else 554
      return DiscoveredNetworkCamera(
        id = "esee_tcp_$ip",
        name = "EseeCloud ($ip)",
        ipAddress = ip,
        discoveryType = "EseeCloud",
        xAddrs = onvifXAddr,
        rtspPort = effectiveRtspPort,
        candidateStreamUrl =
          if (rtspPort != null || effectiveRtspPort == 80) "rtsp://$ip:$effectiveRtspPort/ch0_0.264"
          else "http://$ip/cgi-bin/snapshot.cgi?chn=0&u=admin&p=",
        hardwareInfo =
          buildList {
            add("Port 10000 (EseeCloud)")
            if (rtspPort != null) add("RTSP $rtspPort")
            if (hasOnvif8899) add("ONVIF 8899")
          }.joinToString(" · "),
        isNvr = true,
        detectedChannels = 4,
      )
    }

    if (hasOnvif8899) {
      val port = rtspPort ?: 554
      return DiscoveredNetworkCamera(
        id = "onvif_8899_$ip",
        name = "ONVIF NVR ($ip)",
        ipAddress = ip,
        discoveryType = "ONVIF",
        xAddrs = onvifXAddr,
        rtspPort = port,
        candidateStreamUrl = "rtsp://$ip:$port/ch0_0.264",
        hardwareInfo = "ONVIF :8899" + if (rtspPort != null) " · RTSP $rtspPort" else "",
        isNvr = true,
        detectedChannels = 4,
      )
    }

    if (rtspPort != null) {
      val serverBanner = probeRtspServerBanner(ip, rtspPort)
      val isTapoBanner =
        serverBanner?.contains("tapo", ignoreCase = true) == true ||
          serverBanner?.contains("tp-link", ignoreCase = true) == true
      val isHikBanner = serverBanner?.contains("hikvision", ignoreCase = true) == true
      val isReolinkBanner = serverBanner?.contains("reolink", ignoreCase = true) == true
      val isUniviewBanner = serverBanner?.contains("uniview", ignoreCase = true) == true || serverBanner?.contains("unv", ignoreCase = true) == true
      val isTuyaLscBanner = serverBanner?.contains("tuya", ignoreCase = true) == true || serverBanner?.contains("lsc", ignoreCase = true) == true
      val type =
        when {
          isTapoBanner -> "Tapo"
          isHikBanner -> "Hikvision"
          isReolinkBanner -> "Reolink"
          isUniviewBanner -> "Uniview"
          isTuyaLscBanner -> "LSC"
          rtspPort == 7447 -> "UniFi"
          else -> "RTSP"
        }
      val displayName =
        when {
          isTapoBanner -> "TP-Link Tapo ($ip)"
          isHikBanner -> "Hikvision ($ip)"
          isTuyaLscBanner -> "LSC / Tuya ($ip)"
          serverBanner?.isNotBlank() == true -> "$serverBanner ($ip)"
          else -> "Generic RTSP ($ip)"
        }
      return DiscoveredNetworkCamera(
        id = "rtsp_${ip}_$rtspPort",
        name = displayName.take(30),
        ipAddress = ip,
        discoveryType = type,
        rtspPort = rtspPort,
        candidateStreamUrl =
          when (type) {
            "Hikvision" -> "rtsp://$ip:$rtspPort/Streaming/Channels/101"
            "Reolink" -> "rtsp://$ip:$rtspPort/h264Preview_01_sub"
            "Uniview" -> "rtsp://$ip:$rtspPort/unicast/c1/s0/live"
            "LSC" -> "rtsp://$ip:$rtspPort/h264_stream"
            else -> "rtsp://$ip:$rtspPort/stream1"
          },
        hardwareInfo = serverBanner?.let { "Port $rtspPort · $it" } ?: "Port $rtspPort",
      )
    }

    if (isTcpPortOpen(ip, 7441, timeoutMs = 170)) {
      return DiscoveredNetworkCamera(
        id = "rtsps_${ip}_7441",
        name = "RTSPS / UniFi ($ip)",
        ipAddress = ip,
        discoveryType = "RTSPS",
        rtspPort = 7441,
        candidateStreamUrl = "rtsps://$ip:7441/stream",
        hardwareInfo = "RTSPS TLS :7441",
      )
    }

    if (isTcpPortOpen(ip, 1935, timeoutMs = 170)) {
      return DiscoveredNetworkCamera(
        id = "rtmp_${ip}_1935",
        name = "RTMP Camera ($ip)",
        ipAddress = ip,
        discoveryType = "RTMP",
        rtspPort = 1935,
        candidateStreamUrl = "rtmp://$ip:1935/bcs/channel0_main.bcs",
        hardwareInfo = "RTMP :1935",
      )
    }

    // Check common HTTP/MJPEG webcam ports (81 for ESP32-CAM, 8080, 80, 8888) + RTSP-over-80 on EseeCloud
    for (httpPort in listOf(81, 8080, 80, 8888)) {
      if (!isTcpPortOpen(ip, httpPort, timeoutMs = 180)) continue
      if (httpPort == 80 && probeRtspServerBanner(ip, 80) != null) {
        return DiscoveredNetworkCamera(
          id = "rtsp_${ip}_80",
          name = "EseeCloud / RTSP:80 ($ip)",
          ipAddress = ip,
          discoveryType = "EseeCloud",
          rtspPort = 80,
          candidateStreamUrl = "rtsp://$ip:80/ch0_0.264",
          hardwareInfo = "RTSP na portu 80",
          isNvr = true,
          detectedChannels = 4,
        )
      }
      val httpCam = probeHttpCameraEndpoint(ip, httpPort)
      if (httpCam != null) return httpCam
    }

    return null
  }

  private fun isTcpPortOpen(ip: String, port: Int, timeoutMs: Int): Boolean {
    return runCatching {
      Socket().use { socket ->
        socket.connect(InetSocketAddress(ip, port), timeoutMs)
        true
      }
    }.getOrDefault(false)
  }

  private fun probeRtspServerBanner(ip: String, port: Int): String? {
    return runCatching {
      Socket().use { socket ->
        socket.connect(InetSocketAddress(ip, port), 500)
        socket.soTimeout = 700
        val req = "OPTIONS rtsp://$ip:$port/ RTSP/1.0\r\nCSeq: 1\r\nUser-Agent: CamPanel\r\n\r\n"
        socket.getOutputStream().write(req.toByteArray(Charsets.US_ASCII))
        val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
        var server: String? = null
        var lines = 0
        while (lines < 12) {
          val line = reader.readLine() ?: break
          if (line.isBlank()) break
          if (line.startsWith("Server:", ignoreCase = true)) {
            server = line.substringAfter(":").trim()
          }
          lines++
        }
        server
      }
    }.getOrNull()
  }

  private fun probeEseeCloudHttpLivestream(
    ip: String,
    channelIndex: Int,
    username: String,
    password: String,
  ): String? {
    val authHeader = if (username.isNotBlank()) Credentials.basic(username, password) else null
    val candidatePorts = listOf(80, 8080, 5555).filter { isTcpPortOpen(ip, it, 220) }
    val chOne = channelIndex + 1
    val paths = listOf("/livestream/${chOne}2", "/livestream/${chOne}1", "/livestream/1$chOne").distinct()

    for (port in candidatePorts) {
      for (path in paths) {
        val url = "http://$ip:$port$path"
        val reqBuilder = Request.Builder().url(url).get()
        if (authHeader != null) reqBuilder.addHeader("Authorization", authHeader)
        val ok =
          runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
              val ct = resp.header("Content-Type").orEmpty().lowercase(Locale.US)
              resp.isSuccessful &&
                !ct.contains("text/html") &&
                (ct.contains("video/") ||
                  ct.contains("octet-stream") ||
                  ct.contains("mp2t") ||
                  ct.isBlank())
            }
          }.getOrDefault(false)
        if (ok) return url
      }
    }
    return null
  }

  private fun probeEseeCloudHttpSnapshot(
    ip: String,
    channelIndex: Int,
    username: String,
    password: String,
  ): String? {
    val u = URLEncoder.encode(username.ifBlank { "admin" }, "UTF-8").replace("+", "%20")
    val p = URLEncoder.encode(password, "UTF-8").replace("+", "%20")
    val authHeader = if (username.isNotBlank()) Credentials.basic(username, password) else null
    val candidatePorts = listOf(80, 8080).filter { isTcpPortOpen(ip, it, 220) }
    val channelVariants = listOf(channelIndex, channelIndex + 1).distinct()
    val querySuffixes = listOf("", "&q=0&d=1")

    for (port in candidatePorts) {
      for (chn in channelVariants) {
        for (suffix in querySuffixes) {
          val url = "http://$ip:$port/cgi-bin/snapshot.cgi?chn=$chn&u=$u&p=$p$suffix"
          val reqBuilder = Request.Builder().url(url).get()
          if (authHeader != null) reqBuilder.addHeader("Authorization", authHeader)
          val ok =
            runCatching {
              httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val ct = resp.header("Content-Type").orEmpty().lowercase(Locale.US)
                resp.isSuccessful && (ct.contains("image/") || ct.contains("octet-stream"))
              }
            }.getOrDefault(false)
          if (ok) return url
        }
      }
    }
    return null
  }

  private fun probeHttpCameraEndpoint(ip: String, port: Int): DiscoveredNetworkCamera? {
    for (path in commonHttpSnapshotPaths) {
      val url = "http://$ip:$port$path"
      val req = Request.Builder().url(url).get().build()
      val matched =
        runCatching {
          httpClient.newCall(req).execute().use { resp ->
            val contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.US)
            val server = resp.header("Server").orEmpty()
            val authRealm = resp.header("WWW-Authenticate").orEmpty()
            val isMediaStream =
              resp.isSuccessful &&
                (contentType.contains("image/") ||
                  contentType.contains("multipart/x-mixed-replace"))
            val isAuthCamera =
              resp.code == 401 &&
                (authRealm.contains("cam", ignoreCase = true) ||
                  authRealm.contains("ipcam", ignoreCase = true) ||
                  authRealm.contains("axis", ignoreCase = true) ||
                  authRealm.contains("foscam", ignoreCase = true) ||
                  path.contains("snapshot.cgi", ignoreCase = true))

            if (isMediaStream || isAuthCamera) {
              val isEseeSnap = path.contains("snapshot.cgi", ignoreCase = true)
              DiscoveredNetworkCamera(
                id = "http_${ip}_$port",
                name =
                  if (isEseeSnap) "EseeCloud / HTTP ($ip)"
                  else server.take(20).ifBlank { "HTTP Kamera ($ip)" },
                ipAddress = ip,
                discoveryType = if (isEseeSnap) "EseeCloud" else "HTTP/MJPEG",
                candidateStreamUrl = url,
                hardwareInfo = "HTTP :$port${path.substringBefore("?")}",
                isNvr = isEseeSnap,
                detectedChannels = if (isEseeSnap) 4 else 1,
              )
            } else {
              null
            }
          }
        }.getOrNull()
      if (matched != null) return matched
    }
    return null
  }

  private data class RtspProbeOutcome(
    val workingUrl: String?,
    val sawUnauthorized: Boolean,
  )

  private fun probeWorkingRtspPath(
    ip: String,
    port: Int,
    username: String,
    password: String,
    paths: List<String> = commonRtspPaths,
  ): RtspProbeOutcome {
    var sawUnauthorized = false
    for (path in paths) {
      val rawUrl = "rtsp://$ip:$port$path"
      val status = sendRtspDescribe(ip, port, rawUrl, username, password)
      if (status == 200) {
        return RtspProbeOutcome(workingUrl = rawUrl, sawUnauthorized = false)
      }
      if (status == 401) {
        sawUnauthorized = true
      }
    }
    return RtspProbeOutcome(workingUrl = null, sawUnauthorized = sawUnauthorized)
  }

  private fun sendRtspDescribe(
    ip: String,
    port: Int,
    rtspUrl: String,
    username: String,
    password: String,
  ): Int {
    return runCatching {
      Socket().use { socket ->
        socket.connect(InetSocketAddress(ip, port), 500)
        socket.soTimeout = 700
        val out = socket.getOutputStream()
        val reader = BufferedReader(InputStreamReader(socket.getInputStream()))

        val firstReq =
          "DESCRIBE $rtspUrl RTSP/1.0\r\nCSeq: 1\r\nAccept: application/sdp\r\nUser-Agent: CamPanel\r\n\r\n"
        out.write(firstReq.toByteArray(Charsets.US_ASCII))
        val firstResp = readRtspHeaders(reader)
        if (firstResp.statusCode == 200 || firstResp.statusCode != 401) {
          return@use firstResp.statusCode
        }

        val effectiveUser = username.ifBlank { "admin" }
        val authHeader =
          buildRtspAuthorizationHeader(
            wwwAuth = firstResp.wwwAuthenticate,
            method = "DESCRIBE",
            uri = rtspUrl,
            username = effectiveUser,
            password = password,
          ) ?: return@use 401

        val secondReq =
          "DESCRIBE $rtspUrl RTSP/1.0\r\nCSeq: 2\r\nAccept: application/sdp\r\nAuthorization: $authHeader\r\nUser-Agent: CamPanel\r\n\r\n"
        out.write(secondReq.toByteArray(Charsets.US_ASCII))
        val secondResp = readRtspHeaders(reader)
        secondResp.statusCode
      }
    }.getOrDefault(-1)
  }

  private data class RtspHeaderResult(val statusCode: Int, val wwwAuthenticate: String)

  private fun readRtspHeaders(reader: BufferedReader): RtspHeaderResult {
    val statusLine = reader.readLine().orEmpty()
    val code =
      Regex("RTSP/1\\.0\\s+(\\d{3})").find(statusLine)?.groupValues?.getOrNull(1)?.toIntOrNull()
        ?: -1
    var wwwAuth = ""
    var count = 0
    while (count < 20) {
      val line = reader.readLine() ?: break
      if (line.isBlank()) break
      if (line.startsWith("WWW-Authenticate:", ignoreCase = true)) {
        wwwAuth = line.substringAfter(":").trim()
      }
      count++
    }
    return RtspHeaderResult(code, wwwAuth)
  }

  companion object {
    fun buildRtspAuthorizationHeader(
      wwwAuth: String,
      method: String,
      uri: String,
      username: String,
      password: String,
      cnonceOverride: String? = null,
    ): String? {
      if (wwwAuth.startsWith("Basic", ignoreCase = true)) {
        val token = Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return "Basic $token"
      }
      if (wwwAuth.startsWith("Digest", ignoreCase = true)) {
        val realm = Regex("realm=\"([^\"]*)\"").find(wwwAuth)?.groupValues?.getOrNull(1).orEmpty()
        val nonce = Regex("nonce=\"([^\"]*)\"").find(wwwAuth)?.groupValues?.getOrNull(1).orEmpty()
        val qopRaw =
          Regex("qop=\"?([^\",\\s]+)\"?").find(wwwAuth)?.groupValues?.getOrNull(1).orEmpty()
        val opaque = Regex("opaque=\"([^\"]*)\"").find(wwwAuth)?.groupValues?.getOrNull(1)
        if (nonce.isBlank()) return null

        val ha1 = md5Hex("$username:$realm:$password")
        val ha2 = md5Hex("$method:$uri")
        val useQopAuth = qopRaw.split(',').any { it.trim().equals("auth", ignoreCase = true) }

        return if (useQopAuth) {
          val nc = "00000001"
          val cnonce = cnonceOverride ?: "%08x".format(SecureRandom().nextInt())
          val response = md5Hex("$ha1:$nonce:$nc:$cnonce:auth:$ha2")
          buildString {
            append("Digest username=\"$username\", realm=\"$realm\", nonce=\"$nonce\", uri=\"$uri\", ")
            append("qop=auth, nc=$nc, cnonce=\"$cnonce\", response=\"$response\"")
            if (!opaque.isNullOrBlank()) append(", opaque=\"$opaque\"")
          }
        } else {
          val response = md5Hex("$ha1:$nonce:$ha2")
          buildString {
            append("Digest username=\"$username\", realm=\"$realm\", nonce=\"$nonce\", uri=\"$uri\", response=\"$response\"")
            if (!opaque.isNullOrBlank()) append(", opaque=\"$opaque\"")
          }
        }
      }
      return null
    }

    private fun md5Hex(input: String): String {
      val bytes = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
      return bytes.joinToString("") { "%02x".format(it) }
    }

    private val IPV4_EXACT_REGEX =
      Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")
    private val IPV4_CIDR_REGEX =
      Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})/(\\d{1,2})$")
    private val IPV4_PREFIX_REGEX =
      Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.?$")
    private val IPV4_RANGE_REGEX =
      Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})-(\\d{1,3})$")

    fun parseCustomIpOrSubnetTargets(rawInput: String): List<String> {
      if (rawInput.isBlank()) return emptyList()
      val result = LinkedHashSet<String>()
      val tokens =
        rawInput
          .split(',', ';', '\n', ' ', '\t')
          .map { it.trim() }
          .filter { it.isNotBlank() }

      for (token in tokens) {
        IPV4_RANGE_REGEX.matchEntire(token)?.let { m ->
          val o1 = m.groupValues[1].toIntOrNull() ?: return@let
          val o2 = m.groupValues[2].toIntOrNull() ?: return@let
          val o3 = m.groupValues[3].toIntOrNull() ?: return@let
          val start = m.groupValues[4].toIntOrNull() ?: return@let
          val end = m.groupValues[5].toIntOrNull() ?: return@let
          if (o1 in 0..255 && o2 in 0..255 && o3 in 0..255) {
            val lo = minOf(start, end).coerceIn(1, 254)
            val hi = maxOf(start, end).coerceIn(1, 254)
            for (host in lo..hi) {
              result += "$o1.$o2.$o3.$host"
            }
          }
          continue
        }

        IPV4_CIDR_REGEX.matchEntire(token)?.let { m ->
          val o1 = m.groupValues[1].toIntOrNull() ?: return@let
          val o2 = m.groupValues[2].toIntOrNull() ?: return@let
          val o3 = m.groupValues[3].toIntOrNull() ?: return@let
          val o4 = m.groupValues[4].toIntOrNull() ?: return@let
          val prefixLen = m.groupValues[5].toIntOrNull() ?: return@let
          if (o1 in 0..255 && o2 in 0..255 && o3 in 0..255 && o4 in 0..255 && prefixLen in 20..32) {
            result += expandCidr(o1, o2, o3, o4, prefixLen, maxHosts = 512)
          }
          continue
        }

        IPV4_EXACT_REGEX.matchEntire(token)?.let { m ->
          val o1 = m.groupValues[1].toIntOrNull() ?: return@let
          val o2 = m.groupValues[2].toIntOrNull() ?: return@let
          val o3 = m.groupValues[3].toIntOrNull() ?: return@let
          val o4 = m.groupValues[4].toIntOrNull() ?: return@let
          if (o1 in 0..255 && o2 in 0..255 && o3 in 0..255 && o4 in 0..255) {
            result += "$o1.$o2.$o3.$o4"
          }
          continue
        }

        IPV4_PREFIX_REGEX.matchEntire(token)?.let { m ->
          val o1 = m.groupValues[1].toIntOrNull() ?: return@let
          val o2 = m.groupValues[2].toIntOrNull() ?: return@let
          val o3 = m.groupValues[3].toIntOrNull() ?: return@let
          if (o1 in 0..255 && o2 in 0..255 && o3 in 0..255) {
            for (host in 1..254) {
              result += "$o1.$o2.$o3.$host"
            }
          }
        }
      }
      return result.toList()
    }

    internal fun expandCidr(
      o1: Int,
      o2: Int,
      o3: Int,
      o4: Int,
      prefixLen: Int,
      maxHosts: Int = 512,
    ): List<String> {
      val clampedPrefix = prefixLen.coerceIn(20, 32)
      val ipInt = (o1 shl 24) or (o2 shl 16) or (o3 shl 8) or o4
      if (clampedPrefix == 32) return listOf("$o1.$o2.$o3.$o4")
      val hostBits = 32 - clampedPrefix
      val mask = (-1 shl hostBits)
      val network = ipInt and mask
      val broadcast = network or mask.inv()
      val totalUsable = (broadcast - network - 1).coerceAtLeast(1)
      val ips = ArrayList<String>(minOf(totalUsable, maxHosts))
      val firstHost = if (totalUsable <= maxHosts) network + 1 else maxOf(network + 1, ipInt - maxHosts / 2)
      val lastHost = minOf(broadcast - 1, firstHost + maxHosts - 1)
      for (cur in firstHost..lastHost) {
        val a = (cur ushr 24) and 0xFF
        val b = (cur ushr 16) and 0xFF
        val c = (cur ushr 8) and 0xFF
        val d = cur and 0xFF
        if (d in 1..254) {
          ips += "$a.$b.$c.$d"
        }
      }
      return ips
    }

    fun readArpNeighborIpv4s(): List<String> {
      return runCatching {
        val arpFile = File("/proc/net/arp")
        if (!arpFile.exists() || !arpFile.canRead()) return@runCatching emptyList()
        arpFile
          .readLines()
          .drop(1)
          .mapNotNull { line ->
            val cols = line.trim().split(Regex("\\s+"))
            val ip = cols.firstOrNull().orEmpty()
            val flags = cols.getOrNull(2).orEmpty()
            if (IPV4_EXACT_REGEX.matches(ip) && flags != "0x0" && ip != "0.0.0.0") ip else null
          }
          .distinct()
      }.getOrDefault(emptyList())
    }

    fun collectLocalInterfaceSubnetIps(): List<String> {
      return runCatching {
        val collected = LinkedHashSet<String>()
        val seenSubnets = HashSet<String>()
        val ifaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching emptyList()
        while (ifaces.hasMoreElements()) {
          val iface = ifaces.nextElement()
          if (!iface.isUp || iface.isLoopback) continue
          val ifaceName = iface.name.orEmpty().lowercase()
          if (ifaceName.startsWith("rmnet") || ifaceName.startsWith("ccmni") || ifaceName.startsWith("pdp")) {
            continue
          }
          for (ifAddr in iface.interfaceAddresses) {
            val addr = ifAddr.address
            if (addr !is Inet4Address || addr.isLoopbackAddress) continue
            val host = addr.hostAddress ?: continue
            val parts = host.split('.').mapNotNull { it.toIntOrNull() }
            if (parts.size != 4) continue
            val prefixLen = ifAddr.networkPrefixLength.toInt().coerceIn(22, 24)
            val key = "${parts[0]}.${parts[1]}.${parts[2]}/$prefixLen"
            if (seenSubnets.add(key)) {
              collected += expandCidr(parts[0], parts[1], parts[2], parts[3], prefixLen, maxHosts = 512)
            }
          }
        }
        collected.toList()
      }.getOrDefault(emptyList())
    }
  }

  private fun findLocalLanIpv4(): String? {
    return runCatching {
      val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
      var fallback: String? = null
      for (iface in interfaces) {
        if (!iface.isUp || iface.isLoopback) continue
        val name = iface.name.lowercase(Locale.US)
        if (name.contains("rmnet") || name.contains("tun") || name.contains("ppp")) continue
        for (addr in iface.inetAddresses) {
          if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
            val host = addr.hostAddress ?: continue
            if (name.contains("wlan") || name.contains("eth")) return host
            if (fallback == null) fallback = host
          }
        }
      }
      fallback
    }.getOrNull()
  }

  // --- ONVIF SOAP Media Resolution ---

  private fun resolveOnvifStreamUriForChannel(
    xAddrs: String,
    channelIndex: Int,
    username: String,
    password: String,
  ): String {
    val primaryXAddr = xAddrs.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
    require(primaryXAddr.startsWith("http")) { "Neplatná adresa ONVIF služby: $xAddrs" }

    val mediaUrl = fetchMediaServiceUrl(primaryXAddr, username, password) ?: primaryXAddr
    val profileTokens = fetchProfileTokens(mediaUrl, username, password)
    require(profileTokens.isNotEmpty()) { "Kamera nevrátila žádný ONVIF video profil" }

    val selectedToken = selectOnvifProfileForChannel(profileTokens, channelIndex)
    val streamUri = fetchStreamUri(mediaUrl, selectedToken, username, password)
    require(streamUri.isNotBlank()) { "Kamera nevrátila RTSP URI" }
    return streamUri
  }

  private fun selectOnvifProfileForChannel(profileTokens: List<String>, channelIndex: Int): String {
    if (profileTokens.size == 1) return profileTokens.first()

    val chZero = channelIndex.coerceAtLeast(0)
    val chOne = chZero + 1
    // Match explicit channel markers commonly returned by Jooan / EseeCloud / XM / Dahua ONVIF NVRs
    val explicitMatches =
      profileTokens.filter { token ->
        val low = token.lowercase(Locale.US)
        low.contains("ch0$chZero") ||
          low.contains("ch${chZero}_") ||
          low.contains("channel$chOne") ||
          low.contains("profile_$chOne") ||
          low.contains("profile$chOne") ||
          Regex("(?:^|[_-])0*$chOne(?:sub|main|[_-]|\$)").containsMatchIn(low)
      }
    if (explicitMatches.isNotEmpty()) {
      return explicitMatches.lastOrNull { it.contains("sub", ignoreCase = true) }
        ?: explicitMatches.first()
    }

    // If NVR returns main+sub pairs per channel (e.g. 8 or 16 profiles for 4/8 channels)
    if (profileTokens.size >= 8 && (chZero * 2 + 1) < profileTokens.size) {
      return profileTokens[chZero * 2 + 1]
    }
    if (chZero < profileTokens.size) {
      return profileTokens[chZero]
    }
    return profileTokens.lastOrNull { it.contains("sub", ignoreCase = true) }
      ?: profileTokens.first()
  }

  private fun fetchMediaServiceUrl(deviceUrl: String, username: String, password: String): String? {
    val body =
      """<tds:GetCapabilities xmlns:tds="http://www.onvif.org/ver10/device/wsdl">
           <tds:Category>Media</tds:Category>
         </tds:GetCapabilities>"""
    val xml = postSoap(deviceUrl, body, username, password) ?: return null
    return extractFirstTagText(xml, "XAddr")?.takeIf { it.startsWith("http") }
  }

  private fun fetchProfileTokens(mediaUrl: String, username: String, password: String): List<String> {
    val body = """<trt:GetProfiles xmlns:trt="http://www.onvif.org/ver10/media/wsdl"/>"""
    val xml = postSoap(mediaUrl, body, username, password) ?: return emptyList()
    val tokens = mutableListOf<String>()
    val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
    parser.setInput(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)), "UTF-8")
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      if (event == XmlPullParser.START_TAG && parser.name.equals("Profiles", ignoreCase = true)) {
        val token = parser.getAttributeValue(null, "token")
        if (!token.isNullOrBlank()) tokens.add(token)
      }
      event = parser.next()
    }
    return tokens
  }

  private fun fetchStreamUri(
    mediaUrl: String,
    profileToken: String,
    username: String,
    password: String,
  ): String {
    val safeToken = xmlEscape(profileToken)
    val body =
      """<trt:GetStreamUri xmlns:trt="http://www.onvif.org/ver10/media/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema">
           <trt:StreamSetup>
             <tt:Stream>RTP-Unicast</tt:Stream>
             <tt:Transport><tt:Protocol>RTSP</tt:Protocol></tt:Transport>
           </trt:StreamSetup>
           <trt:ProfileToken>$safeToken</trt:ProfileToken>
         </trt:GetStreamUri>"""
    val xml = postSoap(mediaUrl, body, username, password) ?: return ""
    return extractFirstTagText(xml, "Uri").orEmpty().trim()
  }

  private fun postSoap(
    url: String,
    bodyContent: String,
    username: String,
    password: String,
  ): String? {
    val headerXml = if (username.isNotBlank()) buildWsSecurityHeader(username, password) else ""
    val envelope =
      """<?xml version="1.0" encoding="utf-8"?>
         <s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope">
           $headerXml
           <s:Body>$bodyContent</s:Body>
         </s:Envelope>"""
    val req =
      Request.Builder()
        .url(url)
        .post(envelope.toRequestBody("application/soap+xml; charset=utf-8".toMediaType()))
        .build()
    return runCatching {
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) null else resp.body?.string()
      }
    }.getOrNull()
  }

  private fun buildWsSecurityHeader(username: String, password: String): String {
    val nonceBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
      timeZone = TimeZone.getTimeZone("UTC")
    }
    val created = sdf.format(Date())
    val sha1 =
      MessageDigest.getInstance("SHA-1").apply {
        update(nonceBytes)
        update(created.toByteArray(Charsets.UTF_8))
        update(password.toByteArray(Charsets.UTF_8))
      }.digest()
    val digestB64 = Base64.encodeToString(sha1, Base64.NO_WRAP)
    val nonceB64 = Base64.encodeToString(nonceBytes, Base64.NO_WRAP)
    return """
      <s:Header>
        <Security s:mustUnderstand="1" xmlns="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd">
          <UsernameToken>
            <Username>${xmlEscape(username)}</Username>
            <Password Type="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-username-token-profile-1.0#PasswordDigest">$digestB64</Password>
            <Nonce EncodingType="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-soap-message-security-1.0#Base64Binary">$nonceB64</Nonce>
            <Created xmlns="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd">$created</Created>
          </UsernameToken>
        </Security>
      </s:Header>
    """.trimIndent()
  }

  private fun buildWsDiscoveryProbe(types: String): String {
    val msgId = UUID.randomUUID().toString()
    return """<?xml version="1.0" encoding="utf-8"?>
      <e:Envelope xmlns:e="http://www.w3.org/2003/05/soap-envelope"
                  xmlns:w="http://schemas.xmlsoap.org/ws/2004/08/addressing"
                  xmlns:d="http://schemas.xmlsoap.org/ws/2005/04/discovery"
                  xmlns:dn="http://www.onvif.org/ver10/network/wsdl"
                  xmlns:tds="http://www.onvif.org/ver10/device/wsdl">
        <e:Header>
          <w:MessageID>uuid:$msgId</w:MessageID>
          <w:To e:mustUnderstand="true">urn:schemas-xmlsoap-org:ws:2005:04:discovery</w:To>
          <w:Action e:mustUnderstand="true">http://schemas.xmlsoap.org/ws/2005/04/discovery/Probe</w:Action>
        </e:Header>
        <e:Body>
          <d:Probe>
            <d:Types>$types</d:Types>
          </d:Probe>
        </e:Body>
      </e:Envelope>""".trimIndent()
  }

  private fun parseProbeMatch(xml: String, senderIp: String): DiscoveredNetworkCamera? {
    var xAddrs = ""
    var scopes = ""
    var address = ""
    runCatching {
      val parser =
        XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
      parser.setInput(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)), "UTF-8")
      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        if (event == XmlPullParser.START_TAG) {
          when {
            parser.name.equals("XAddrs", ignoreCase = true) -> xAddrs = parser.nextText().trim()
            parser.name.equals("Scopes", ignoreCase = true) -> scopes = parser.nextText().trim()
            parser.name.equals("Address", ignoreCase = true) -> address = parser.nextText().trim()
          }
        }
        event = parser.next()
      }
    }
    if (xAddrs.isBlank()) return null

    val scopeTokens = scopes.split(Regex("\\s+"))
    val nameFromScope =
      scopeTokens
        .firstOrNull { it.contains("onvif://www.onvif.org/name/", ignoreCase = true) }
        ?.substringAfter("name/")
        ?.replace("%20", " ")
        ?.trim()
    val hwFromScope =
      scopeTokens
        .firstOrNull { it.contains("onvif://www.onvif.org/hardware/", ignoreCase = true) }
        ?.substringAfter("hardware/")
        ?.replace("%20", " ")
        ?.trim()
        .orEmpty()

    val resolvedIp =
      senderIp.ifBlank {
        Regex("https?://([^:/]+)").find(xAddrs)?.groupValues?.getOrNull(1).orEmpty()
      }
    val combinedHint = "${nameFromScope.orEmpty()} $hwFromScope $scopes".lowercase(Locale.US)
    val looksLikeNvr =
      combinedHint.contains("nvr") ||
        combinedHint.contains("dvr") ||
        combinedHint.contains("ja-") ||
        combinedHint.contains("8108") ||
        combinedHint.contains("juan") ||
        combinedHint.contains("esee") ||
        xAddrs.contains(":8899")

    return DiscoveredNetworkCamera(
      id = address.ifBlank { xAddrs },
      name = nameFromScope?.takeIf { it.isNotBlank() } ?: "ONVIF Kamera ($resolvedIp)",
      ipAddress = resolvedIp,
      discoveryType = "ONVIF",
      xAddrs = xAddrs,
      hardwareInfo = hwFromScope,
      isNvr = looksLikeNvr,
      detectedChannels = if (looksLikeNvr) 4 else 1,
    )
  }

  private fun extractFirstTagText(xml: String, targetTag: String): String? {
    return runCatching {
      val parser =
        XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
      parser.setInput(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)), "UTF-8")
      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        if (event == XmlPullParser.START_TAG && parser.name.equals(targetTag, ignoreCase = true)) {
          return parser.nextText()
        }
        event = parser.next()
      }
      null
    }.getOrNull()
  }

  private fun xmlEscape(value: String): String =
    value
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&apos;")
}
