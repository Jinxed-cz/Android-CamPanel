package com.example.ui.components

import android.graphics.drawable.Drawable
import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.R
import com.example.model.CameraRecordingRuntimeStatus
import com.example.model.CameraSlot
import com.example.model.CameraStreamRetryPolicy
import com.example.model.RecordingMode
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalDashPalette
import com.example.ui.theme.tr
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

@Composable
fun CameraTile(
  slot: CameraSlot,
  isFullscreen: Boolean,
  onClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
  isStreamActive: Boolean = true,
  activeTileCount: Int = 4,
  recordingStatus: CameraRecordingRuntimeStatus? = null,
) {
  val palette = LocalDashPalette.current
  val shape = if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(10.dp)
  val borderColor =
    if (slot.isConfigured) palette.surfaceBorder else palette.surfaceBorder.copy(alpha = 0.65f)

  Box(
    modifier =
      modifier
        .clip(shape)
        .background(palette.surface)
        .then(if (!isFullscreen) Modifier.border(1.dp, borderColor, shape) else Modifier)
        .then(
          if (onClick != null) {
            Modifier.clickable(onClick = onClick)
          } else {
            Modifier
          }
        )
        .testTag(if (isFullscreen) "fullscreen_camera_view" else "camera_tile_${slot.slotIndex}")
  ) {
    if (slot.isConfigured) {
      if (!isStreamActive) {
        // Release network sockets & video decoders while fullscreen or settings overlay is open
        Box(modifier = Modifier.fillMaxSize().background(Color.Black))
      } else {
        val playbackUrl = remember(slot) { slot.effectivePlaybackUrl() }
        val isHttpUrl =
          playbackUrl.startsWith("http://", ignoreCase = true) ||
            playbackUrl.startsWith("https://", ignoreCase = true)
        val isHttpVideoStream = CameraSlot.isHttpVideoOrMjpegUrl(playbackUrl)

        if (isHttpUrl && !isHttpVideoStream) {
          HttpSnapshotFeed(
            url = playbackUrl,
            username = slot.username,
            password = slot.password,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          CameraVideoFeed(
            slotIndex = slot.slotIndex,
            streamUrl = playbackUrl,
            username = slot.username,
            password = slot.password,
            isFullscreen = isFullscreen,
            activeTileCount = activeTileCount,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
    } else {
      EmptyCameraPlaceholder(slot = slot, isFullscreen = isFullscreen)
    }

    // Subtle top gradient scrim (on configured dark video) + camera badge + recording indicator
    val topBarModifier =
      if (slot.isConfigured) {
        Modifier.fillMaxWidth()
          .background(
            Brush.verticalGradient(
              colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
            )
          )
      } else {
        Modifier.fillMaxWidth()
      }
    Row(
      modifier =
        topBarModifier
          .padding(horizontal = 8.dp, vertical = 6.dp)
          .align(Alignment.TopCenter),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      val lang = LocalAppLanguage.current
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.weight(1f),
      ) {
        Box(
          modifier =
            Modifier.size(7.dp)
              .clip(CircleShape)
              .background(if (slot.isConfigured) Color(0xFF10B981) else palette.textMuted)
        )
        Text(
          text = "K${slot.slotIndex + 1}",
          style = MaterialTheme.typography.labelSmall,
          color =
            if (slot.isConfigured) {
              if (palette.isLight) Color(0xFFFCD34D) else palette.accentBright
            } else {
              palette.accentBright
            },
          fontWeight = FontWeight.Bold,
        )
        val displaySlotName =
          if (slot.name.startsWith("Kamera ") && lang == com.example.model.AppLanguage.EN) {
            slot.name.replaceFirst("Kamera ", "Camera ")
          } else {
            slot.name
          }
        Text(
          text = displaySlotName,
          style = MaterialTheme.typography.bodyMedium,
          color = if (slot.isConfigured) Color.White else palette.textPrimary,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (slot.isConfigured && slot.recordingEnabled) {
        val isRec = recordingStatus?.isRecording == true
        val isMotionMode = slot.recordingMode == RecordingMode.MOTION_EVENTS
        val isArmed = recordingStatus?.isMotionArmed == true || isMotionMode
        val badgeColor =
          when {
            isRec -> Color(0xFFEF4444)
            isArmed -> Color(0xFFF59E0B)
            else -> Color(0xFF94A3B8)
          }
        val badgeText =
          when {
            isRec && isMotionMode -> tr(lang, "POHYB REC", "MOTION REC")
            isRec -> "REC ${slot.recordingQuality.id.uppercase()}"
            isArmed -> tr(lang, "POHYB", "MOTION")
            else -> "REC"
          }
        Row(
          modifier =
            Modifier.clip(RoundedCornerShape(6.dp))
              .background(Color.Black.copy(alpha = 0.68f))
              .border(1.dp, badgeColor.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
              .padding(horizontal = 6.dp, vertical = 2.dp)
              .testTag("camera_rec_badge_${slot.slotIndex}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Box(
            modifier =
              Modifier.size(6.dp)
                .clip(CircleShape)
                .background(badgeColor)
          )
          Text(
            text = badgeText,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            softWrap = false,
          )
        }
      }
    }
  }
}

private object LibVlcLifecycleCoordinator {
  val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val workers = ConcurrentHashMap<String, CoroutineDispatcher>()

  fun workerFor(key: String): CoroutineDispatcher =
    workers.computeIfAbsent(key) { k ->
      Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LibVlc-$k").apply { isDaemon = true }
      }.asCoroutineDispatcher()
    }
}

@Composable
private fun CameraVideoFeed(
  slotIndex: Int,
  streamUrl: String,
  username: String,
  password: String,
  isFullscreen: Boolean,
  activeTileCount: Int,
  modifier: Modifier = Modifier,
) {
  val lower = remember(streamUrl) { streamUrl.trim().lowercase(java.util.Locale.ROOT) }
  val isLibVlcNativeProtocol =
    lower.startsWith("rtsp://") ||
      lower.startsWith("rtsps://") ||
      lower.startsWith("rtspt://") ||
      lower.startsWith("rtmp://") ||
      lower.startsWith("rtmps://") ||
      lower.startsWith("udp://") ||
      lower.startsWith("rtp://") ||
      lower.startsWith("mms://")
  val isHttpMjpegOrFlv =
    CameraSlot.isHttpVideoOrMjpegUrl(streamUrl) &&
      (lower.contains("/video") ||
        lower.contains("mjpeg") ||
        lower.contains(".mjpg") ||
        lower.contains("video.cgi") ||
        lower.contains("nphmotionjpeg") ||
        lower.contains("videostream") ||
        lower.contains("action=stream") ||
        lower.contains(".flv"))

  // Prefer LibVLC directly for RTSP/RTSPS/RTMP/UDP/RTP/MMS, FLV, & HTTP-MJPEG live camera streams.
  val preferLibVlcDirectly = remember(streamUrl) { isLibVlcNativeProtocol || isHttpMjpegOrFlv }
  val libVlcUrl =
    remember(streamUrl, username, password) {
      if (isHttpMjpegOrFlv && username.isNotBlank() && !streamUrl.contains("@") && streamUrl.contains("://")) {
        val schemeEnd = streamUrl.indexOf("://") + 3
        val encUser = java.net.URLEncoder.encode(username.trim(), "UTF-8").replace("+", "%20")
        val encPass = java.net.URLEncoder.encode(password, "UTF-8").replace("+", "%20")
        streamUrl.substring(0, schemeEnd) + "$encUser:$encPass@" + streamUrl.substring(schemeEnd)
      } else {
        streamUrl
      }
    }
  var useLibVlc by remember(streamUrl) { mutableStateOf(preferLibVlcDirectly) }

  if (useLibVlc) {
    LibVlcVideoFeed(
      slotIndex = slotIndex,
      rtspUrl = libVlcUrl,
      isFullscreen = isFullscreen,
      useHardwareDecoder = true,
      modifier = modifier,
    )
  } else {
    RtspExoPlayerFeed(
      rtspUrl = streamUrl,
      username = username,
      password = password,
      isFullscreen = isFullscreen,
      onRtspPlaybackFailure = { useLibVlc = true },
      modifier = modifier,
    )
  }
}

@OptIn(UnstableApi::class)
@Composable
private fun RtspExoPlayerFeed(
  rtspUrl: String,
  username: String,
  password: String,
  isFullscreen: Boolean,
  onRtspPlaybackFailure: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var isBuffering by remember(rtspUrl) { mutableStateOf(true) }
  var errorMsg by remember(rtspUrl) { mutableStateOf<String?>(null) }

  val exoPlayer =
    remember(rtspUrl) {
      ExoPlayer.Builder(context)
        .setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus= */ false)
        .build()
        .apply {
          volume = if (isFullscreen) 1f else 0f
          playWhenReady = true
        }
    }

  LaunchedEffect(isFullscreen) { exoPlayer.volume = if (isFullscreen) 1f else 0f }

  // Watchdog: if ExoPlayer connects and stays READY/BUFFERING without advancing frames, fall back cleanly
  LaunchedEffect(rtspUrl, exoPlayer) {
    var lastPos = -1L
    var stalledTicks = 0
    while (isActive) {
      delay(2500L)
      val state = exoPlayer.playbackState
      val pos = exoPlayer.currentPosition
      if (state == Player.STATE_READY && exoPlayer.playWhenReady) {
        if (pos == lastPos && pos > 0L) {
          stalledTicks++
          if (stalledTicks >= 3) {
            onRtspPlaybackFailure()
            break
          }
        } else {
          stalledTicks = 0
          lastPos = pos
        }
      }
    }
  }

  DisposableEffect(rtspUrl) {
    val listener =
      object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
          when (playbackState) {
            Player.STATE_BUFFERING -> isBuffering = true
            Player.STATE_READY -> {
              isBuffering = false
              errorMsg = null
            }
            Player.STATE_ENDED -> {
              isBuffering = false
              onRtspPlaybackFailure()
            }
            Player.STATE_IDLE -> Unit
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          isBuffering = false
          onRtspPlaybackFailure()
        }
      }
    exoPlayer.addListener(listener)

    runCatching {
      if (rtspUrl.startsWith("http://", ignoreCase = true) ||
        rtspUrl.startsWith("https://", ignoreCase = true)
      ) {
        val httpFactory =
          DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(6000)
            .setReadTimeoutMs(6000)
            .setAllowCrossProtocolRedirects(true)
            .apply {
              if (username.isNotBlank()) {
                val authHeader = okhttp3.Credentials.basic(username, password)
                setDefaultRequestProperties(mapOf("Authorization" to authHeader))
              }
            }
        val mediaSource =
          DefaultMediaSourceFactory(httpFactory)
            .createMediaSource(MediaItem.fromUri(Uri.parse(rtspUrl)))
        exoPlayer.setMediaSource(mediaSource)
      } else {
        val mediaSource =
          RtspMediaSource.Factory()
            .setForceUseRtpTcp(true)
            .setTimeoutMs(5000L)
            .createMediaSource(MediaItem.fromUri(Uri.parse(rtspUrl)))
        exoPlayer.setMediaSource(mediaSource)
      }
      exoPlayer.prepare()
    }.onFailure {
      isBuffering = false
      onRtspPlaybackFailure()
    }

    onDispose {
      exoPlayer.removeListener(listener)
      exoPlayer.release()
    }
  }

  Box(modifier = modifier.background(Color.Black)) {
    AndroidView(
      factory = { ctx ->
        (LayoutInflater.from(ctx).inflate(R.layout.exo_texture_player_view, null, false) as PlayerView).apply {
          useController = false
          isClickable = false
          isFocusable = false
          layoutParams =
            ViewGroup.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.MATCH_PARENT,
            )
          resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
          player = exoPlayer
        }
      },
      update = { view ->
        if (view.player !== exoPlayer) {
          view.player = exoPlayer
        }
        view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
      },
      modifier = Modifier.fillMaxSize(),
    )

    if (isBuffering && errorMsg == null) {
      val palette = LocalDashPalette.current
      CircularProgressIndicator(
        modifier = Modifier.size(24.dp).align(Alignment.Center),
        color = palette.accentBright,
        strokeWidth = 2.5.dp,
      )
    }

    if (errorMsg != null) {
      Column(
        modifier = Modifier.align(Alignment.Center).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Icon(
          imageVector = Icons.Rounded.VideocamOff,
          contentDescription = "Kamera offline",
          tint = Color(0xFFEF4444),
          modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = errorMsg.orEmpty(),
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFCBD5E1),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun LibVlcVideoFeed(
  slotIndex: Int,
  rtspUrl: String,
  isFullscreen: Boolean,
  useHardwareDecoder: Boolean,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val appContext = remember(context) { context.applicationContext }
  val lang = LocalAppLanguage.current
  val latestIsFullscreen by rememberUpdatedState(isFullscreen)
  val isRtspSource = remember(rtspUrl) { rtspUrl.startsWith("rtsp", ignoreCase = true) }
  var isBuffering by remember(rtspUrl) { mutableStateOf(true) }
  var errorMsg by remember(rtspUrl) { mutableStateOf<String?>(null) }
  // Default to RTSP-over-TCP for reliable continuous frame delivery in multi-tile LAN streaming
  var useRtspTcp by remember(rtspUrl) { mutableStateOf(isRtspSource) }
  var forceSoftwareDecoder by remember(rtspUrl) { mutableStateOf(false) }
  var reconnectNonce by remember(rtspUrl) { mutableIntStateOf(0) }
  var retryAttempt by remember(rtspUrl) { mutableIntStateOf(0) }
  var reconnectDelayMs by remember(rtspUrl) { mutableLongStateOf(1_500L) }
  var isWaitingForReconnect by remember(rtspUrl) { mutableStateOf(false) }
  var lastProgressMs by remember(rtspUrl) { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
  var connectStartMs by remember(rtspUrl) { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
  var hasRenderedVideo by remember(rtspUrl) { mutableStateOf(false) }

  val effectiveHardwareDecoder = useHardwareDecoder && !forceSoftwareDecoder
  val workerKey = remember(slotIndex, rtspUrl) { "slot_$slotIndex" }
  val workerDispatcher = remember(workerKey) { LibVlcLifecycleCoordinator.workerFor(workerKey) }

  // Persistent VLCVideoLayout per slot+URL so TextureView & SurfaceTexture are never destroyed on reconnect
  val vlcLayout =
    remember(slotIndex, rtspUrl) {
      VLCVideoLayout(context).apply {
        layoutParams =
          ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )
      }
    }

  val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
  var activePlayer by remember(rtspUrl) { mutableStateOf<MediaPlayer?>(null) }

  fun scheduleReconnect(message: String? = null) {
    if (isWaitingForReconnect) return
    val decision =
      CameraStreamRetryPolicy.nextRetryDecision(
        currentAttempt = retryAttempt,
        isRtspSource = isRtspSource,
        currentUseRtspTcp = useRtspTcp,
        currentForceSoftwareDecoder = forceSoftwareDecoder,
        hadRenderedVideo = hasRenderedVideo,
        slotIndex = slotIndex,
      )
    hasRenderedVideo = false
    isBuffering = true
    errorMsg = message
    useRtspTcp = decision.useRtspTcp
    if (useHardwareDecoder && decision.forceSoftwareDecoder) {
      forceSoftwareDecoder = true
    }
    retryAttempt = decision.nextAttempt
    reconnectDelayMs = decision.reconnectDelayMs
    isWaitingForReconnect = true
  }

  LaunchedEffect(isFullscreen, activePlayer) {
    activePlayer?.let { player ->
      runCatching {
        player.volume = if (isFullscreen) 100 else 0
        player.videoScale = MediaPlayer.ScaleType.SURFACE_BEST_FIT
      }
    }
    vlcLayout.post { vlcLayout.requestLayout() }
  }

  // Wait after triggering off-main-thread teardown so IP cameras cleanly close their previous RTSP slot
  LaunchedEffect(rtspUrl, isWaitingForReconnect, retryAttempt) {
    if (isWaitingForReconnect) {
      delay(reconnectDelayMs)
      connectStartMs = android.os.SystemClock.elapsedRealtime()
      lastProgressMs = connectStartMs
      isWaitingForReconnect = false
      reconnectNonce++
    }
  }

  // Watchdog: recover if running stream genuinely stalls (> 22 s) OR initial connection hangs (> 22 s)
  LaunchedEffect(rtspUrl, reconnectNonce, useRtspTcp, effectiveHardwareDecoder, isWaitingForReconnect) {
    if (isWaitingForReconnect) return@LaunchedEffect
    while (isActive) {
      delay(3_000L)
      val now = android.os.SystemClock.elapsedRealtime()
      val stalledRunning =
        hasRenderedVideo && (now - lastProgressMs > CameraStreamRetryPolicy.RUNNING_STALL_TIMEOUT_MS)
      val stalledConnecting =
        !hasRenderedVideo && (now - connectStartMs > CameraStreamRetryPolicy.CONNECTING_STALL_TIMEOUT_MS)
      if (stalledRunning || stalledConnecting) {
        scheduleReconnect(message = tr(lang, "Obnovuji spojení…", "Reconnecting…"))
        break
      }
    }
  }

  DisposableEffect(
    rtspUrl,
    useRtspTcp,
    effectiveHardwareDecoder,
    reconnectNonce,
    isWaitingForReconnect,
  ) {
    if (isWaitingForReconnect) {
      return@DisposableEffect onDispose {}
    }

    val sessionAlive = AtomicBoolean(true)
    val createdLibVlc = java.util.concurrent.atomic.AtomicReference<LibVLC?>(null)
    val createdPlayer = java.util.concurrent.atomic.AtomicReference<MediaPlayer?>(null)
    val attachedToView = AtomicBoolean(false)
    connectStartMs = android.os.SystemClock.elapsedRealtime()
    lastProgressMs = connectStartMs

    // Run LibVLC native initialization & RTSP open on serialized background worker so UI thread never stalls
    LibVlcLifecycleCoordinator.scope.launch(workerDispatcher) {
      if (!sessionAlive.get()) return@launch

      val initOutcome =
        runCatching {
          val args =
            CameraStreamRetryPolicy.buildLibVlcArgs(
              isRtspSource = isRtspSource,
              useRtspTcp = useRtspTcp,
              useHardwareDecoder = effectiveHardwareDecoder,
            )
          val vlc = LibVLC(appContext, args)
          createdLibVlc.set(vlc)
          val player =
            MediaPlayer(vlc).apply {
              volume = if (latestIsFullscreen) 100 else 0
              videoScale = MediaPlayer.ScaleType.SURFACE_BEST_FIT
              setEventListener { event ->
                if (!sessionAlive.get()) return@setEventListener
                when (event.type) {
                  MediaPlayer.Event.Playing,
                  MediaPlayer.Event.Vout,
                  MediaPlayer.Event.TimeChanged,
                  MediaPlayer.Event.PositionChanged -> {
                    mainHandler.post {
                      if (!sessionAlive.get()) return@post
                      lastProgressMs = android.os.SystemClock.elapsedRealtime()
                      if (event.type == MediaPlayer.Event.Vout ||
                        event.type == MediaPlayer.Event.TimeChanged
                      ) {
                        hasRenderedVideo = true
                        isBuffering = false
                        errorMsg = null
                        retryAttempt = 0
                      }
                    }
                  }
                  MediaPlayer.Event.Buffering -> {
                    if (event.buffering >= 100f) {
                      mainHandler.post {
                        if (!sessionAlive.get()) return@post
                        lastProgressMs = android.os.SystemClock.elapsedRealtime()
                        isBuffering = false
                      }
                    }
                  }
                  MediaPlayer.Event.EndReached -> {
                    mainHandler.post {
                      if (!sessionAlive.get()) return@post
                      scheduleReconnect(
                        message = tr(lang, "Spojení ukončeno, obnovuji…", "Stream ended, reconnecting…"),
                      )
                    }
                  }
                  MediaPlayer.Event.EncounteredError -> {
                    mainHandler.post {
                      if (!sessionAlive.get()) return@post
                      scheduleReconnect(
                        message = tr(lang, "Kamera nedostupná, zkouším znovu…", "Camera unavailable, retrying…"),
                      )
                    }
                  }
                }
              }
            }
          createdPlayer.set(player)
          val media =
            Media(vlc, Uri.parse(rtspUrl)).apply {
              setHWDecoderEnabled(effectiveHardwareDecoder, false)
              addOption(":network-caching=1000")
              addOption(":live-caching=1000")
              if (isRtspSource && useRtspTcp) addOption(":rtsp-tcp")
            }
          player.media = media
          media.release()
          player
        }

      val player =
        initOutcome.getOrElse { err ->
          val partialPlayer = createdPlayer.getAndSet(null)
          val partialVlc = createdLibVlc.getAndSet(null)
          runCatching { partialPlayer?.setEventListener(null) }
          runCatching { partialPlayer?.release() }
          runCatching { partialVlc?.release() }
          if (sessionAlive.get()) {
            withContext(Dispatchers.Main) {
              if (sessionAlive.get()) {
                scheduleReconnect(message = err.localizedMessage ?: "Chyba VLC přehrávače")
              }
            }
          }
          return@launch
        }

      if (!sessionAlive.get()) return@launch

      withContext(Dispatchers.Main) {
        if (!sessionAlive.get()) return@withContext
        activePlayer = player
        runCatching {
          player.attachViews(vlcLayout, null, false, /* textureView= */ true)
          attachedToView.set(true)
          player.volume = if (latestIsFullscreen) 100 else 0
          player.videoScale = MediaPlayer.ScaleType.SURFACE_BEST_FIT
          vlcLayout.requestLayout()
          player.play()
        }.onFailure { err ->
          scheduleReconnect(message = err.localizedMessage ?: "Chyba spuštění streamu")
        }
      }
    }

    onDispose {
      sessionAlive.set(false)
      activePlayer = null
      // Queue teardown strictly FIFO onto the same single-threaded worker so UI thread never blocks
      // on MediaPlayer.stop() and old RTSP sockets always close completely before next connect.
      LibVlcLifecycleCoordinator.scope.launch(workerDispatcher + NonCancellable) {
        val playerRef = createdPlayer.getAndSet(null)
        val vlcRef = createdLibVlc.getAndSet(null)
        val wasAttached = attachedToView.getAndSet(false)
        runCatching { playerRef?.setEventListener(null) }
        runCatching { playerRef?.stop() }
        if (wasAttached && playerRef != null) {
          withContext(Dispatchers.Main.immediate) {
            runCatching { playerRef.detachViews() }
          }
        }
        runCatching { playerRef?.release() }
        runCatching { vlcRef?.release() }
      }
    }
  }

  Box(modifier = modifier.background(Color.Black)) {
    AndroidView(
      factory = { vlcLayout },
      update = {
        activePlayer?.let { player ->
          runCatching { player.videoScale = MediaPlayer.ScaleType.SURFACE_BEST_FIT }
        }
      },
      modifier = Modifier.fillMaxSize(),
    )

    if (isBuffering && errorMsg == null) {
      val palette = LocalDashPalette.current
      CircularProgressIndicator(
        modifier = Modifier.size(24.dp).align(Alignment.Center),
        color = palette.accentBright,
        strokeWidth = 2.5.dp,
      )
    }

    if (errorMsg != null) {
      Column(
        modifier = Modifier.align(Alignment.Center).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Icon(
          imageVector = Icons.Rounded.VideocamOff,
          contentDescription = "Kamera offline",
          tint = Color(0xFFEF4444),
          modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = errorMsg.orEmpty(),
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFCBD5E1),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun HttpSnapshotFeed(
  url: String,
  username: String,
  password: String,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lang = LocalAppLanguage.current
  var refreshTick by remember(url) { mutableLongStateOf(0L) }
  var hasError by remember(url) { mutableStateOf(false) }
  var lastDrawable by remember(url) { mutableStateOf<Drawable?>(null) }

  LaunchedEffect(url) {
    while (isActive) {
      delay(400L)
      refreshTick++
    }
  }

  val sep = if (url.contains("?")) "&" else "?"
  val requestUrl = "$url${sep}_t=$refreshTick"
  val authHeader =
    remember(username, password) {
      if (username.isNotBlank()) okhttp3.Credentials.basic(username, password) else null
    }

  Box(modifier = modifier.background(Color.Black)) {
    AsyncImage(
      model =
        ImageRequest.Builder(context)
          .data(requestUrl)
          .apply {
            if (authHeader != null) addHeader("Authorization", authHeader)
            addHeader("Cache-Control", "no-cache, no-store, must-revalidate")
            addHeader("Pragma", "no-cache")
            if (lastDrawable != null) placeholder(lastDrawable)
          }
          .memoryCachePolicy(CachePolicy.DISABLED)
          .diskCachePolicy(CachePolicy.DISABLED)
          .crossfade(false)
          .listener(
            onSuccess = { _, result ->
              lastDrawable = result.drawable
              hasError = false
            },
            onError = { _, _ -> hasError = true },
          )
          .build(),
      contentDescription = tr(lang, "Živý snímek kamery", "Live camera snapshot"),
      contentScale = ContentScale.Fit,
      modifier = Modifier.fillMaxSize(),
    )

    if (hasError && lastDrawable == null) {
      Column(
        modifier = Modifier.align(Alignment.Center).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Icon(
          imageVector = Icons.Rounded.VideocamOff,
          contentDescription = tr(lang, "Kamera nedostupná", "Camera unavailable"),
          tint = Color(0xFFEF4444),
          modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = tr(lang, "HTTP kamera nedostupná", "HTTP camera unavailable"),
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFCBD5E1),
        )
      }
    }
  }
}

@Composable
private fun EmptyCameraPlaceholder(slot: CameraSlot, isFullscreen: Boolean) {
  val palette = LocalDashPalette.current
  val lang = LocalAppLanguage.current
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.radialGradient(
            colors = listOf(palette.surfaceElevated, palette.background),
          )
        )
  ) {
    // Subtle precision surveillance reticle grid
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val lineColor = palette.surfaceBorder.copy(alpha = 0.7f)
      drawLine(lineColor, Offset(w / 2f, 0f), Offset(w / 2f, h), strokeWidth = 1f)
      drawLine(lineColor, Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 1f)
    }

    Column(
      modifier = Modifier.align(Alignment.Center).padding(8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Icon(
        imageVector = Icons.Rounded.Videocam,
        contentDescription =
          tr(
            lang,
            "Kamera ${slot.slotIndex + 1} nenastavena",
            "Camera ${slot.slotIndex + 1} not configured",
          ),
        tint = palette.textMuted,
        modifier = Modifier.size(if (isFullscreen) 44.dp else 26.dp),
      )
      Spacer(Modifier.height(4.dp))
      Text(
        text =
          tr(
            lang,
            "Kamera ${slot.slotIndex + 1} nenastavena",
            "Camera ${slot.slotIndex + 1} not configured",
          ),
        style =
          if (isFullscreen) MaterialTheme.typography.titleMedium
          else MaterialTheme.typography.labelSmall,
        color = palette.textSecondary,
      )
      if (isFullscreen) {
        Spacer(Modifier.height(4.dp))
        Text(
          text =
            tr(
              lang,
              "Přidejte kameru v Menu → Kamery",
              "Add camera in Menu → Cameras",
            ),
          style = MaterialTheme.typography.bodyMedium,
          color = palette.textMuted,
          fontSize = 12.sp,
        )
      }
    }
  }
}
