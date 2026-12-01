package com.example.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.IntercomRingtonePreset
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Generates gentle, warm, non-startling polyphonic chimes via [AudioTrack] so the intercom
 * requires no external ringtone assets and softens transients smoothly.
 */
class IntercomRingtonePlayer {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var activeJob: Job? = null

  @Volatile
  private var activeTrack: AudioTrack? = null

  fun playPreview(preset: IntercomRingtonePreset, volumePercent: Int) {
    stop()
    val vol = (volumePercent.coerceIn(0, 100) / 100f)
    if (vol <= 0.01f) return
    activeJob =
      scope.launch {
        playMelodyOnce(preset, vol)
      }
  }

  fun startRingingLoop(preset: IntercomRingtonePreset, volumePercent: Int) {
    stop()
    val vol = (volumePercent.coerceIn(0, 100) / 100f)
    if (vol <= 0.01f) return
    activeJob =
      scope.launch {
        var cycle = 0
        while (isActive) {
          // First cycle slightly moderated (86%) then full configured volume on repeat
          val gentleFactor = if (cycle == 0) 0.86f else 1.0f
          playMelodyOnce(preset, (vol * gentleFactor).coerceIn(0.05f, 1.0f))
          cycle++
          val gapMs =
            if (preset == IntercomRingtonePreset.CLASSIC_PHONE) 1250L else 1350L
          delay(gapMs)
        }
      }
  }

  fun stop() {
    activeJob?.cancel()
    activeJob = null
    runCatching {
      activeTrack?.let { track ->
        if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
          track.stop()
        }
        track.release()
      }
    }
    activeTrack = null
  }

  fun release() {
    stop()
  }

  private suspend fun playMelodyOnce(preset: IntercomRingtonePreset, volume: Float) {
    val pcm = synthesizePcmForPreset(preset, volume)
    val sampleRate = 44_100
    val minBuf =
      AudioTrack.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      ).coerceAtLeast(pcm.size * 2)

    val track =
      AudioTrack.Builder()
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        )
        .setAudioFormat(
          AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        )
        .setBufferSizeInBytes(minBuf)
        .setTransferMode(AudioTrack.MODE_STATIC)
        .build()

    activeTrack = track
    try {
      track.write(pcm, 0, pcm.size)
      track.play()
      val durationMs = ((pcm.size.toDouble() / sampleRate) * 1000.0).toLong()
      val steps = (durationMs / 50L).coerceAtLeast(1L)
      for (i in 0 until steps) {
        if (!coroutineContext.isActive) break
        delay(50L)
      }
    } finally {
      runCatching {
        if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
          track.stop()
        }
        track.release()
      }
      if (activeTrack === track) {
        activeTrack = null
      }
    }
  }

  private data class ChimeNote(
    val freqHz: Double,
    val startSec: Double,
    val durationSec: Double,
    val weight: Double = 1.0,
  )

  internal fun synthesizePcmForPreset(preset: IntercomRingtonePreset, volume: Float): ShortArray {
    return if (preset == IntercomRingtonePreset.CLASSIC_PHONE) {
      synthesizeClassicPhonePcm(volume)
    } else {
      synthesizeChimePcm(preset, volume)
    }
  }

  /**
   * Warm, softened vintage double-bell telephone cadence ("crrr — crrr").
   * Uses smooth mid-range brass bell partials (390 / 620 / 780 Hz + mild overtones) modulated by
   * a soft 17.5 Hz clapper trill so it is unmistakable across a room yet never shrill or harsh.
   */
  private fun synthesizeClassicPhonePcm(volume: Float): ShortArray {
    val sampleRate = 44_100
    val totalSec = 1.80
    val sampleCount = (totalSec * sampleRate).toInt()
    val mix = DoubleArray(sampleCount)

    val bursts = listOf(0.00 to 0.64, 0.86 to 1.54)
    val fadeInSec = 0.030
    val fadeOutSec = 0.13

    for ((burstStart, burstEnd) in bursts) {
      val startIdx = (burstStart * sampleRate).toInt().coerceIn(0, sampleCount - 1)
      val tailEndIdx = ((burstEnd + 0.16) * sampleRate).toInt().coerceIn(startIdx, sampleCount)
      val activeDur = burstEnd - burstStart
      for (i in startIdx until tailEndIdx) {
        val t = (i - startIdx).toDouble() / sampleRate
        val inEnv = (t / fadeInSec).coerceIn(0.0, 1.0)
        val smoothIn = 0.5 - 0.5 * kotlin.math.cos(PI * inEnv)

        val env =
          if (t <= activeDur) {
            val outT = ((activeDur - t) / fadeOutSec).coerceIn(0.0, 1.0)
            val smoothOut = 0.5 - 0.5 * kotlin.math.cos(PI * outT)
            val trill = 0.64 + 0.36 * (0.5 + 0.5 * sin(2.0 * PI * 17.5 * t))
            smoothIn * (if (t > activeDur - fadeOutSec) 0.45 + 0.55 * smoothOut else 1.0) * trill
          } else {
            // Smooth natural brass bell ring-out tail after hammer stops
            val tailT = t - activeDur
            0.45 * exp(-16.0 * tailT)
          }

        val bellWave =
          0.16 * sin(2.0 * PI * 390.0 * t) +
            0.44 * sin(2.0 * PI * 620.0 * t) +
            0.30 * sin(2.0 * PI * 780.0 * t) +
            0.07 * sin(2.0 * PI * 1240.0 * t) +
            0.03 * sin(2.0 * PI * 1560.0 * t)

        mix[i] += bellWave * env
      }
    }

    val maxAbs = mix.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(1e-6) ?: 1.0
    val scale = (0.76 * volume.coerceIn(0f, 1f).toDouble() * 32767.0) / maxAbs
    return ShortArray(sampleCount) { idx ->
      (mix[idx] * scale).toInt().coerceIn(-32767, 32767).toShort()
    }
  }

  private fun synthesizeChimePcm(preset: IntercomRingtonePreset, volume: Float): ShortArray {
    val sampleRate = 44_100
    val (notes, totalSec) =
      when (preset) {
        IntercomRingtonePreset.CLASSIC_PHONE,
        IntercomRingtonePreset.WARM_MARIMBA ->
          listOf(
            ChimeNote(523.25, 0.00, 0.55, 0.90), // C5
            ChimeNote(659.25, 0.14, 0.55, 0.92), // E5
            ChimeNote(783.99, 0.28, 0.68, 0.96), // G5
            ChimeNote(1046.50, 0.43, 0.85, 0.82), // C6
          ) to 1.38
        IntercomRingtonePreset.GENTLE_BELLS ->
          listOf(
            ChimeNote(783.99, 0.00, 0.72, 0.95), // G5
            ChimeNote(659.25, 0.26, 1.02, 0.92), // E5
          ) to 1.35
        IntercomRingtonePreset.CALM_HARP ->
          listOf(
            ChimeNote(349.23, 0.00, 0.72, 0.86), // F4
            ChimeNote(440.00, 0.12, 0.72, 0.90), // A4
            ChimeNote(523.25, 0.24, 0.82, 0.94), // C5
            ChimeNote(698.46, 0.36, 0.92, 0.88), // F5
          ) to 1.38
        IntercomRingtonePreset.SOFT_BREEZE ->
          listOf(
            ChimeNote(587.33, 0.00, 1.22, 0.88), // D5
            ChimeNote(739.99, 0.13, 1.15, 0.84), // F#5
            ChimeNote(880.00, 0.26, 1.10, 0.82), // A5
          ) to 1.44
      }

    val sampleCount = (totalSec * sampleRate).toInt()
    val mix = DoubleArray(sampleCount)
    val attackSec = 0.015

    for (note in notes) {
      val startIdx = (note.startSec * sampleRate).toInt().coerceIn(0, sampleCount - 1)
      val endIdx = ((note.startSec + note.durationSec) * sampleRate).toInt().coerceIn(startIdx, sampleCount)
      for (i in startIdx until endIdx) {
        val t = (i - startIdx).toDouble() / sampleRate
        val attackEnv = (t / attackSec).coerceIn(0.0, 1.0)
        val smoothAttack = 0.5 - 0.5 * kotlin.math.cos(PI * attackEnv)
        val decayEnv = exp(-3.1 * (t / note.durationSec))
        val env = smoothAttack * decayEnv * note.weight
        // Warm fundamental + articulate 2nd & subtle 3rd harmonic -> fuller presence on tablet speakers
        val wave =
          0.70 * sin(2.0 * PI * note.freqHz * t) +
            0.22 * sin(2.0 * PI * (note.freqHz * 2.0) * t) * exp(-3.2 * t) +
            0.08 * sin(2.0 * PI * (note.freqHz * 3.0) * t) * exp(-5.0 * t)
        mix[i] += wave * env
      }
    }

    val maxAbs = mix.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(1e-6) ?: 1.0
    val scale = (0.76 * volume.coerceIn(0f, 1f).toDouble() * 32767.0) / maxAbs
    return ShortArray(sampleCount) { idx ->
      (mix[idx] * scale).toInt().coerceIn(-32767, 32767).toShort()
    }
  }
}
