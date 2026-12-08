package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class FightSoundEngine(context: Context) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val sampleRate = 22050
  private var sfxVolume = 0.85f
  private var arenaVolume = 0.65f
  private var tts: TextToSpeech? = null
  private var ttsReady = false

  private val punchPcm by lazy { synthImpact(freqStart = 180f, freqEnd = 52f, durMs = 135, noiseMix = 0.45f) }
  private val heavyPunchPcm by lazy { synthImpact(freqStart = 150f, freqEnd = 38f, durMs = 240, noiseMix = 0.55f) }
  private val kickPcm by lazy { synthImpact(freqStart = 240f, freqEnd = 58f, durMs = 165, noiseMix = 0.60f) }
  private val blockPcm by lazy { synthImpact(freqStart = 120f, freqEnd = 70f, durMs = 95, noiseMix = 0.25f) }
  private val whooshPcm by lazy { synthWhoosh(durMs = 110) }
  private val bellPcm by lazy { synthBell(durMs = 850) }
  private val crowdPcm by lazy { synthCrowdCheer(durMs = 1200) }
  private val koBoomPcm by lazy { synthImpact(freqStart = 110f, freqEnd = 26f, durMs = 520, noiseMix = 0.50f) }

  init {
    scope.launch {
      punchPcm
      heavyPunchPcm
      kickPcm
      blockPcm
      whooshPcm
      bellPcm
      crowdPcm
      koBoomPcm
      kotlinx.coroutines.delay(900L)
      try {
        tts = TextToSpeech(context.applicationContext) { status ->
          if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            ttsReady = true
          }
        }
      } catch (_: Exception) {
        ttsReady = false
      }
    }
  }

  fun setVolumes(sfx: Float, arena: Float) {
    sfxVolume = sfx.coerceIn(0f, 1f)
    arenaVolume = arena.coerceIn(0f, 1f)
  }

  fun playPunch(heavy: Boolean = false) = playBuffer(if (heavy) heavyPunchPcm else punchPcm, sfxVolume)
  fun playKick(heavy: Boolean = false) = playBuffer(if (heavy) heavyPunchPcm else kickPcm, sfxVolume)
  fun playBlock() = playBuffer(blockPcm, sfxVolume * 0.85f)
  fun playWhoosh() = playBuffer(whooshPcm, sfxVolume * 0.5f)
  fun playBell() = playBuffer(bellPcm, sfxVolume)
  fun playCrowdRoar() = playBuffer(crowdPcm, arenaVolume * 0.85f)
  fun playKoBoom() = playBuffer(koBoomPcm, sfxVolume)

  fun speakReferee(text: String) {
    if (!ttsReady || sfxVolume <= 0.05f) return
    try {
      tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ref_${System.currentTimeMillis()}")
    } catch (_: Exception) {
    }
  }

  fun release() {
    try {
      tts?.stop()
      tts?.shutdown()
    } catch (_: Exception) {
    }
  }

  private fun playBuffer(pcm: ShortArray, volume: Float) {
    if (volume <= 0.02f) return
    scope.launch {
      try {
        val byteLen = pcm.size * 2
        val track = AudioTrack(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build(),
          AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build(),
          byteLen,
          AudioTrack.MODE_STATIC,
          AudioManager.AUDIO_SESSION_ID_GENERATE,
        )
        track.write(pcm, 0, pcm.size)
        track.setVolume(volume)
        track.play()
        kotlinx.coroutines.delay((pcm.size * 1000L / sampleRate) + 60L)
        track.release()
      } catch (_: Exception) {
      }
    }
  }

  private fun synthImpact(freqStart: Float, freqEnd: Float, durMs: Int, noiseMix: Float): ShortArray {
    val count = sampleRate * durMs / 1000
    val out = ShortArray(count)
    var phase = 0.0
    for (i in 0 until count) {
      val t = i.toFloat() / count
      val env = exp(-t * 6.5f)
      val freq = freqStart + (freqEnd - freqStart) * t
      phase += 2.0 * PI * freq / sampleRate
      val body = sin(phase).toFloat() * (1f - noiseMix)
      val snap = (Random.nextFloat() * 2f - 1f) * noiseMix * exp(-t * 14f)
      out[i] = ((body + snap) * env * 28000f).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }

  private fun synthWhoosh(durMs: Int): ShortArray {
    val count = sampleRate * durMs / 1000
    val out = ShortArray(count)
    var lp = 0f
    for (i in 0 until count) {
      val t = i.toFloat() / count
      val env = sin(t * PI).toFloat()
      val n = Random.nextFloat() * 2f - 1f
      lp = lp * 0.82f + n * 0.18f
      out[i] = (lp * env * 12000f).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }

  private fun synthBell(durMs: Int): ShortArray {
    val count = sampleRate * durMs / 1000
    val out = ShortArray(count)
    for (i in 0 until count) {
      val t = i.toFloat() / sampleRate
      val env = exp(-t * 4.2f)
      val wave =
        sin(2.0 * PI * 980.0 * t).toFloat() * 0.55f +
          sin(2.0 * PI * 1965.0 * t).toFloat() * 0.30f +
          sin(2.0 * PI * 2940.0 * t).toFloat() * 0.15f
      out[i] = (wave * env * 24000f).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }

  private fun synthCrowdCheer(durMs: Int): ShortArray {
    val count = sampleRate * durMs / 1000
    val out = ShortArray(count)
    var lp = 0f
    for (i in 0 until count) {
      val t = i.toFloat() / count
      val env = sin(t * PI).toFloat()
      val n = Random.nextFloat() * 2f - 1f
      lp = lp * 0.72f + n * 0.28f
      val swell = 0.75f + 0.25f * sin(t * 18.0).toFloat()
      out[i] = (lp * env * swell * 18000f).toInt().coerceIn(-32767, 32767).toShort()
    }
    return out
  }
}
