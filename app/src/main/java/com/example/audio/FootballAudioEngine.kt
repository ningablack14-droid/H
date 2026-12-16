package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural PCM audio engine generating zero-asset football SFX:
 * ball kicks, bounces, net swishes, goalpost clangs, referee whistles,
 * crowd cheers/ambience, and victory/defeat fanfare.
 */
class FootballAudioEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050

    @Volatile var enabled: Boolean = true
    @Volatile var sfxVolume: Float = 0.9f
    @Volatile var crowdVolume: Float = 0.75f

    private var ambienceJob: Job? = null

    private val kickPassPcm by lazy { synthesizeKick(power = false) }
    private val kickPowerPcm by lazy { synthesizeKick(power = true) }
    private val bouncePcm by lazy { synthesizeBounce() }
    private val postClangPcm by lazy { synthesizePostClang() }
    private val netRustlePcm by lazy { synthesizeNetSwish() }
    private val whistleShortPcm by lazy { synthesizeWhistle(durationMs = 260, pulses = 1) }
    private val whistleTriplePcm by lazy { synthesizeWhistle(durationMs = 780, pulses = 3) }
    private val crowdCheerPcm by lazy { synthesizeCrowdCheer(durationMs = 2200) }
    private val crowdGaspPcm by lazy { synthesizeCrowdGasp() }
    private val victoryFanfarePcm by lazy { synthesizeFanfare(victory = true) }
    private val defeatFanfarePcm by lazy { synthesizeFanfare(victory = false) }

    fun playKick(powerful: Boolean) {
        if (!enabled) return
        playBuffer(if (powerful) kickPowerPcm else kickPassPcm, sfxVolume)
    }

    fun playBounce() {
        if (!enabled) return
        playBuffer(bouncePcm, sfxVolume * 0.6f)
    }

    fun playPostClang() {
        if (!enabled) return
        playBuffer(postClangPcm, sfxVolume)
    }

    fun playNetSwish() {
        if (!enabled) return
        playBuffer(netRustlePcm, sfxVolume)
    }

    fun playWhistle(fullTime: Boolean = false) {
        if (!enabled) return
        playBuffer(if (fullTime) whistleTriplePcm else whistleShortPcm, sfxVolume * 0.85f)
    }

    fun playGoalCelebration() {
        if (!enabled) return
        playBuffer(netRustlePcm, sfxVolume)
        playBuffer(crowdCheerPcm, crowdVolume)
    }

    fun playCrowdGasp() {
        if (!enabled) return
        playBuffer(crowdGaspPcm, crowdVolume * 0.7f)
    }

    fun playMatchResultFanfare(won: Boolean) {
        if (!enabled) return
        playBuffer(if (won) victoryFanfarePcm else defeatFanfarePcm, sfxVolume * 0.75f)
    }

    fun startStadiumAmbience() {
        if (ambienceJob?.isActive == true) return
        ambienceJob = scope.launch {
            val bufLen = sampleRate * 2
            val noise = ShortArray(bufLen)
            var lp = 0.0
            for (i in 0 until bufLen) {
                val white = Random.nextDouble(-1.0, 1.0)
                lp = lp * 0.92 + white * 0.08
                val swell = 0.7 + 0.3 * sin(2.0 * PI * i / bufLen)
                noise[i] = (lp * swell * 5500.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            while (isActive) {
                if (enabled && crowdVolume > 0.05f) {
                    playBufferBlocking(noise, crowdVolume * 0.25f)
                } else {
                    delay(400)
                }
            }
        }
    }

    fun stopStadiumAmbience() {
        ambienceJob?.cancel()
        ambienceJob = null
    }

    private fun playBuffer(pcm: ShortArray, gain: Float) {
        if (gain <= 0.01f) return
        scope.launch {
            playBufferBlocking(pcm, gain)
        }
    }

    private fun playBufferBlocking(pcm: ShortArray, gain: Float) {
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(pcm.size * 2)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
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
            track.setVolume(gain.coerceIn(0f, 1f))
            track.write(pcm, 0, pcm.size)
            track.play()
            val durationMs = (pcm.size * 1000L) / sampleRate + 40L
            Thread.sleep(durationMs)
            track.stop()
            track.release()
        } catch (_: Throwable) {
            // Safe fallback on headless JVM / Robolectric tests without AudioFlinger
        }
    }

    private fun synthesizeKick(power: Boolean): ShortArray {
        val len = (sampleRate * if (power) 0.19 else 0.12).toInt()
        val out = ShortArray(len)
        val baseFreq = if (power) 145.0 else 175.0
        for (i in 0 until len) {
            val t = i.toDouble() / sampleRate
            val freq = baseFreq * exp(-t * 28.0) + 42.0
            val thump = sin(2.0 * PI * freq * t) * exp(-t * 24.0)
            val snap = Random.nextDouble(-1.0, 1.0) * exp(-t * 65.0) * if (power) 0.55 else 0.3
            out[i] = ((thump * 0.8 + snap) * 28000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeBounce(): ShortArray {
        val len = (sampleRate * 0.08).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / sampleRate
            val s = sin(2.0 * PI * 115.0 * t) * exp(-t * 42.0)
            out[i] = (s * 16000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizePostClang(): ShortArray {
        val len = (sampleRate * 0.45).toInt()
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / sampleRate
            val s = (sin(2.0 * PI * 420.0 * t) + 0.6 * sin(2.0 * PI * 865.0 * t)) * exp(-t * 8.0)
            out[i] = (s * 16000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeNetSwish(): ShortArray {
        val len = (sampleRate * 0.28).toInt()
        val out = ShortArray(len)
        var lp = 0.0
        for (i in 0 until len) {
            val t = i.toDouble() / sampleRate
            lp = lp * 0.72 + Random.nextDouble(-1.0, 1.0) * 0.28
            val env = sin((i.toDouble() / len) * PI)
            out[i] = (lp * env * 21000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeWhistle(durationMs: Int, pulses: Int): ShortArray {
        val len = (sampleRate * durationMs) / 1000
        val out = ShortArray(len)
        for (i in 0 until len) {
            val t = i.toDouble() / sampleRate
            val pulsePhase = (i.toDouble() / len) * pulses
            val inPulse = (pulsePhase - pulsePhase.toInt()) < 0.72
            val trill = 2850.0 + 180.0 * sin(2.0 * PI * 38.0 * t)
            val s = if (inPulse) {
                (sin(2.0 * PI * trill * t) + 0.35 * sin(2.0 * PI * (trill * 1.02) * t)) * 0.6
            } else 0.0
            out[i] = (s * 20000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeCrowdCheer(durationMs: Int): ShortArray {
        val len = (sampleRate * durationMs) / 1000
        val out = ShortArray(len)
        var lp1 = 0.0
        var lp2 = 0.0
        for (i in 0 until len) {
            val progress = i.toDouble() / len
            val env = sin(progress * PI) * (1.0 - progress * 0.25)
            val w = Random.nextDouble(-1.0, 1.0)
            lp1 = lp1 * 0.86 + w * 0.14
            lp2 = lp2 * 0.70 + w * 0.30
            val roar = lp1 * 0.7 + lp2 * 0.4
            out[i] = (roar * env * 28000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeCrowdGasp(): ShortArray {
        val len = (sampleRate * 0.75).toInt()
        val out = ShortArray(len)
        var lp = 0.0
        for (i in 0 until len) {
            val p = i.toDouble() / len
            lp = lp * 0.84 + Random.nextDouble(-1.0, 1.0) * 0.16
            val env = sin(p * PI)
            out[i] = (lp * env * 19000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeFanfare(victory: Boolean): ShortArray {
        val notes = if (victory) doubleArrayOf(523.25, 659.25, 783.99, 1046.5) else doubleArrayOf(392.0, 349.23, 311.13)
        val noteSamples = (sampleRate * 0.18).toInt()
        val out = ShortArray(notes.size * noteSamples)
        notes.forEachIndexed { idx, freq ->
            for (j in 0 until noteSamples) {
                val t = j.toDouble() / sampleRate
                val env = exp(-t * 4.5)
                val s = sin(2.0 * PI * freq * t) + 0.3 * sin(2.0 * PI * freq * 2.0 * t)
                out[idx * noteSamples + j] = (s * env * 15000.0).toInt().coerceIn(-32767, 32767).toShort()
            }
        }
        return out
    }
}
