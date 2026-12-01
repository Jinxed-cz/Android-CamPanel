package com.example.model

/**
 * Pure retry, transport, and decoder fallback policy for live IP camera streams.
 * Ensures transient Wi-Fi glitches keep RTSP-over-TCP and hardware decoding intact
 * rather than causing cascading UDP stalls or CPU software-decode storms.
 */
data class StreamRetryDecision(
  val nextAttempt: Int,
  val useRtspTcp: Boolean,
  val forceSoftwareDecoder: Boolean,
  val reconnectDelayMs: Long,
)

object CameraStreamRetryPolicy {
  const val RUNNING_STALL_TIMEOUT_MS = 22_000L
  const val CONNECTING_STALL_TIMEOUT_MS = 22_000L

  fun buildLibVlcArgs(
    isRtspSource: Boolean,
    useRtspTcp: Boolean,
    useHardwareDecoder: Boolean,
  ): ArrayList<String> =
    arrayListOf(
      "--network-caching=1000",
      "--live-caching=1000",
      "--rtsp-frame-buffer-size=500000",
      "--clock-jitter=0",
      "--clock-synchro=0",
      "--drop-late-frames",
      "--skip-frames",
      "--no-stats",
    ).apply {
      if (!useHardwareDecoder) {
        add("--avcodec-hw=none")
      }
      if (isRtspSource && useRtspTcp) {
        add("--rtsp-tcp")
      }
    }

  fun nextRetryDecision(
    currentAttempt: Int,
    isRtspSource: Boolean,
    currentUseRtspTcp: Boolean,
    currentForceSoftwareDecoder: Boolean,
    hadRenderedVideo: Boolean,
    slotIndex: Int = 0,
  ): StreamRetryDecision {
    val nextAttempt = (currentAttempt + 1).coerceAtLeast(1)

    // Keep RTSP-over-TCP on transient drops after video had already rendered;
    // only probe UDP on every 3rd consecutive initial-connect failure.
    val nextTcp =
      when {
        !isRtspSource -> false
        hadRenderedVideo -> true
        nextAttempt % 3 == 0 -> !currentUseRtspTcp
        else -> true
      }

    // Keep hardware decoding active unless initial connect failed 2+ times before rendering any frame
    // (e.g. device MediaCodec decoder slot limit reached or unsupported codec profile).
    val nextForceSw =
      currentForceSoftwareDecoder || (!hadRenderedVideo && nextAttempt >= 2)

    val baseDelayMs =
      when (nextAttempt) {
        1 -> 1_500L
        2 -> 3_000L
        3 -> 6_000L
        4 -> 10_000L
        else -> 15_000L
      }
    val jitterMs = slotIndex.coerceIn(0, 3) * 350L

    return StreamRetryDecision(
      nextAttempt = nextAttempt,
      useRtspTcp = nextTcp,
      forceSoftwareDecoder = nextForceSw,
      reconnectDelayMs = baseDelayMs + jitterMs,
    )
  }
}
