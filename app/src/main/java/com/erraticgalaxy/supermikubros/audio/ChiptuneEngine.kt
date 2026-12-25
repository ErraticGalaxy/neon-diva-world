package com.erraticgalaxy.supermikubros.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class MusicTrack {
    NONE,
    SPLASH,
    TITLE,
    OVERWORLD,
    UNDERGROUND,
    CASTLE,
    STAR_POWER,
    VICTORY,
    GAME_OVER
}

enum class SfxType {
    JUMP,
    DOUBLE_JUMP,
    COIN,
    BLOCK_BUMP,
    BRICK_BREAK,
    POWERUP_SPAWN,
    POWERUP_COLLECT,
    STOMP,
    SHELL_KICK,
    PROJECTILE,
    DAMAGE,
    ONE_UP,
    FLAGPOLE,
    MENU_MOVE,
    MENU_CONFIRM,
    BOSS_HIT
}

/**
 * Real-time 16-bit retro Chiptune Synthesizer using Android AudioTrack.
 * Generates multi-voice square/pulse lead, harmony, triangle bass, and noise percussion
 * plus instant low-latency sound effects with zero external audio asset bloat.
 */
object ChiptuneEngine {

    private const val SAMPLE_RATE = 22050
    private const val CHUNK_SAMPLES = 512

    @Volatile private var running = false
    @Volatile private var paused = false
    @Volatile private var currentTrack: MusicTrack = MusicTrack.NONE
    @Volatile private var trackRestartRequested = false

    @Volatile var musicVolume: Float = 0.75f
    @Volatile var sfxVolume: Float = 0.85f
    @Volatile var muted: Boolean = false

    private var audioThread: Thread? = null

    private data class ActiveSfx(
        val type: SfxType,
        var elapsed: Float = 0f,
        val duration: Float
    )

    private val sfxQueue = ConcurrentLinkedQueue<ActiveSfx>()
    private val activeSfx = mutableListOf<ActiveSfx>()

    // MIDI note -> frequency helper
    private fun midiToFreq(midi: Int): Double {
        if (midi <= 0) return 0.0
        return 440.0 * Math.pow(2.0, (midi - 69) / 12.0)
    }

    // Track step definition: (leadMidi, bassMidi, drum: 0=none,1=kick,2=snare,3=hihat)
    private data class SongPattern(
        val stepDurationSec: Float,
        val loop: Boolean,
        val lead: IntArray,
        val bass: IntArray,
        val drums: IntArray
    )

    private val songs: Map<MusicTrack, SongPattern> = mapOf(
        MusicTrack.SPLASH to SongPattern(
            stepDurationSec = 0.11f,
            loop = false,
            lead = intArrayOf(76, 79, 84, 88, 0, 84, 88, 91, 91, 91, 0, 0),
            bass = intArrayOf(48, 52, 55, 60, 0, 55, 60, 64, 64, 60, 0, 0),
            drums = intArrayOf(1, 0, 3, 2, 0, 1, 3, 2, 0, 0, 0, 0)
        ),
        MusicTrack.TITLE to SongPattern(
            // Bright upbeat Vocaloid-pop 16-bit anthem
            stepDurationSec = 0.135f,
            loop = true,
            lead = intArrayOf(
                76, 79, 81, 83, 84, 0, 83, 81, 79, 0, 76, 79, 81, 0, 79, 0,
                74, 77, 79, 81, 83, 0, 81, 79, 77, 0, 74, 76, 79, 0, 76, 0,
                84, 84, 83, 81, 79, 0, 76, 79, 81, 83, 84, 86, 88, 0, 86, 84,
                83, 0, 81, 79, 81, 83, 84, 0, 79, 0, 76, 0, 72, 0, 0, 0
            ),
            bass = intArrayOf(
                48, 0, 60, 0, 48, 0, 60, 0, 45, 0, 57, 0, 45, 0, 57, 0,
                41, 0, 53, 0, 41, 0, 53, 0, 43, 0, 55, 0, 43, 0, 55, 0,
                48, 0, 60, 0, 52, 0, 64, 0, 45, 0, 57, 0, 48, 0, 60, 0,
                43, 0, 55, 0, 43, 0, 55, 0, 48, 0, 55, 0, 48, 0, 0, 0
            ),
            drums = intArrayOf(
                1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3, 1, 1, 2, 3,
                1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 2,
                1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3, 1, 1, 2, 3,
                1, 3, 2, 3, 1, 3, 2, 3, 1, 2, 1, 2, 1, 0, 3, 0
            )
        ),
        MusicTrack.OVERWORLD to SongPattern(
            // Bouncy Mario-style joyful platformer theme
            stepDurationSec = 0.13f,
            loop = true,
            lead = intArrayOf(
                76, 76, 0, 76, 0, 72, 76, 0, 79, 0, 0, 0, 67, 0, 0, 0,
                72, 0, 0, 67, 0, 0, 64, 0, 0, 69, 0, 71, 0, 70, 69, 0,
                67, 76, 79, 81, 0, 77, 79, 0, 76, 0, 72, 74, 71, 0, 0, 0,
                72, 74, 76, 79, 81, 0, 79, 76, 74, 0, 76, 74, 72, 0, 0, 0
            ),
            bass = intArrayOf(
                48, 0, 55, 0, 48, 0, 55, 0, 43, 0, 55, 0, 43, 0, 50, 0,
                48, 0, 52, 0, 43, 0, 47, 0, 45, 0, 52, 0, 41, 0, 48, 0,
                43, 0, 50, 0, 41, 0, 48, 0, 48, 0, 52, 0, 43, 0, 50, 0,
                48, 0, 55, 0, 41, 0, 48, 0, 43, 0, 50, 0, 48, 0, 55, 0
            ),
            drums = intArrayOf(
                1, 0, 3, 0, 2, 0, 3, 0, 1, 0, 3, 0, 2, 0, 3, 3,
                1, 0, 3, 0, 2, 0, 3, 0, 1, 0, 3, 0, 2, 0, 3, 0,
                1, 0, 3, 0, 2, 0, 3, 0, 1, 0, 3, 0, 2, 3, 2, 0,
                1, 0, 3, 0, 2, 0, 3, 0, 1, 3, 2, 3, 1, 0, 0, 0
            )
        ),
        MusicTrack.UNDERGROUND to SongPattern(
            // Funky minor synth-club cavern groove
            stepDurationSec = 0.14f,
            loop = true,
            lead = intArrayOf(
                60, 72, 57, 69, 58, 70, 0, 0, 60, 72, 57, 69, 58, 70, 0, 0,
                63, 75, 62, 74, 60, 72, 0, 0, 67, 0, 65, 0, 63, 62, 60, 0
            ),
            bass = intArrayOf(
                36, 48, 33, 45, 34, 46, 0, 34, 36, 48, 33, 45, 34, 46, 0, 34,
                39, 51, 38, 50, 36, 48, 0, 36, 43, 0, 41, 0, 39, 38, 36, 0
            ),
            drums = intArrayOf(
                1, 3, 0, 3, 2, 3, 1, 3, 1, 3, 0, 3, 2, 3, 1, 2,
                1, 3, 0, 3, 2, 3, 1, 3, 1, 3, 2, 3, 1, 2, 1, 0
            )
        ),
        MusicTrack.CASTLE to SongPattern(
            // Dramatic retro fortress boss march
            stepDurationSec = 0.115f,
            loop = true,
            lead = intArrayOf(
                64, 65, 64, 63, 64, 67, 64, 0, 64, 65, 64, 63, 64, 71, 70, 0,
                69, 71, 72, 71, 69, 67, 65, 64, 63, 64, 67, 71, 76, 0, 75, 0
            ),
            bass = intArrayOf(
                40, 40, 43, 40, 47, 40, 46, 40, 40, 40, 43, 40, 47, 40, 46, 40,
                45, 45, 48, 45, 43, 43, 41, 41, 39, 39, 43, 47, 40, 0, 39, 0
            ),
            drums = intArrayOf(
                1, 3, 1, 3, 2, 3, 1, 3, 1, 3, 1, 3, 2, 2, 1, 3,
                1, 3, 1, 3, 2, 3, 1, 3, 1, 2, 1, 2, 1, 2, 2, 2
            )
        ),
        MusicTrack.STAR_POWER to SongPattern(
            // High-speed rainbow invincibility rush!
            stepDurationSec = 0.095f,
            loop = true,
            lead = intArrayOf(
                84, 84, 84, 0, 84, 0, 84, 84, 83, 83, 83, 0, 83, 0, 83, 83,
                81, 81, 81, 0, 81, 0, 81, 83, 84, 86, 88, 86, 84, 83, 81, 79
            ),
            bass = intArrayOf(
                48, 60, 48, 60, 48, 60, 48, 60, 47, 59, 47, 59, 47, 59, 47, 59,
                45, 57, 45, 57, 45, 57, 45, 57, 43, 55, 43, 55, 43, 55, 43, 55
            ),
            drums = intArrayOf(
                1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3,
                1, 3, 2, 3, 1, 3, 2, 3, 1, 2, 1, 2, 1, 2, 2, 2
            )
        ),
        MusicTrack.VICTORY to SongPattern(
            stepDurationSec = 0.11f,
            loop = false,
            lead = intArrayOf(67, 72, 76, 79, 84, 88, 91, 91, 0, 88, 91, 91, 91, 0, 96, 96),
            bass = intArrayOf(48, 52, 55, 60, 64, 67, 72, 72, 0, 67, 72, 72, 72, 0, 60, 60),
            drums = intArrayOf(1, 3, 2, 3, 1, 3, 2, 0, 0, 1, 2, 0, 0, 0, 1, 2)
        ),
        MusicTrack.GAME_OVER to SongPattern(
            stepDurationSec = 0.17f,
            loop = false,
            lead = intArrayOf(72, 0, 67, 0, 64, 0, 69, 71, 69, 68, 70, 68, 67, 65, 67, 0),
            bass = intArrayOf(48, 0, 43, 0, 40, 0, 41, 0, 41, 44, 0, 44, 43, 0, 36, 0),
            drums = intArrayOf(1, 0, 2, 0, 1, 0, 0, 0, 2, 0, 0, 0, 1, 0, 1, 0)
        )
    )

    @Synchronized
    fun start() {
        if (running) return
        running = true
        paused = false
        audioThread = Thread(::audioLoop, "ChiptuneSynthThread").apply {
            priority = Thread.MAX_PRIORITY - 1
            isDaemon = true
            start()
        }
    }

    @Synchronized
    fun stop() {
        running = false
        audioThread?.interrupt()
        audioThread = null
    }

    fun setPaused(isPaused: Boolean) {
        paused = isPaused
    }

    fun playMusic(track: MusicTrack, forceRestart: Boolean = false) {
        if (!running) start()
        if (currentTrack != track || forceRestart) {
            currentTrack = track
            trackRestartRequested = true
        }
    }

    fun playSfx(type: SfxType) {
        if (muted || sfxVolume <= 0.01f) return
        if (!running) start()
        val dur = when (type) {
            SfxType.JUMP -> 0.16f
            SfxType.DOUBLE_JUMP -> 0.20f
            SfxType.COIN -> 0.15f
            SfxType.BLOCK_BUMP -> 0.10f
            SfxType.BRICK_BREAK -> 0.18f
            SfxType.POWERUP_SPAWN -> 0.28f
            SfxType.POWERUP_COLLECT -> 0.36f
            SfxType.STOMP -> 0.13f
            SfxType.SHELL_KICK -> 0.14f
            SfxType.PROJECTILE -> 0.11f
            SfxType.DAMAGE -> 0.30f
            SfxType.ONE_UP -> 0.45f
            SfxType.FLAGPOLE -> 0.42f
            SfxType.MENU_MOVE -> 0.06f
            SfxType.MENU_CONFIRM -> 0.14f
            SfxType.BOSS_HIT -> 0.24f
        }
        sfxQueue.offer(ActiveSfx(type, 0f, dur))
    }

    private fun audioLoop() {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(CHUNK_SAMPLES * 4)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            running = false
            return
        }

        val buffer = ShortArray(CHUNK_SAMPLES)
        var leadPhase = 0.0
        var harmPhase = 0.0
        var bassPhase = 0.0
        var stepTimer = 0f
        var stepIdx = 0
        var songFinished = false
        val dt = 1f / SAMPLE_RATE

        try {
            track.play()
            while (running) {
                if (paused) {
                    Thread.sleep(30)
                    continue
                }

                if (trackRestartRequested) {
                    trackRestartRequested = false
                    stepIdx = 0
                    stepTimer = 0f
                    songFinished = false
                }

                while (sfxQueue.isNotEmpty()) {
                    val s = sfxQueue.poll() ?: break
                    if (activeSfx.size < 8) activeSfx.add(s)
                }

                val song = songs[currentTrack]
                val mVol = if (muted) 0f else musicVolume * 0.30f
                val sVol = if (muted) 0f else sfxVolume * 0.48f

                for (i in 0 until CHUNK_SAMPLES) {
                    var mix = 0.0

                    // --- Music Synthesis ---
                    if (song != null && !songFinished && mVol > 0.001f) {
                        stepTimer += dt
                        if (stepTimer >= song.stepDurationSec) {
                            stepTimer -= song.stepDurationSec
                            stepIdx++
                            if (stepIdx >= song.lead.size) {
                                if (song.loop) {
                                    stepIdx = 0
                                } else {
                                    songFinished = true
                                }
                            }
                        }

                        if (!songFinished) {
                            val noteEnv = (1.0 - (stepTimer / song.stepDurationSec) * 0.45).coerceIn(0.2, 1.0)
                            val leadMidi = song.lead[stepIdx % song.lead.size]
                            val bassMidi = song.bass[stepIdx % song.bass.size]
                            val drum = song.drums[stepIdx % song.drums.size]

                            if (leadMidi > 0) {
                                val f = midiToFreq(leadMidi)
                                leadPhase = (leadPhase + f / SAMPLE_RATE) % 1.0
                                // 25% duty cycle retro pulse wave
                                val pulse = if (leadPhase < 0.25) 1.0 else -1.0
                                // Soft fifth/octave sparkle harmony
                                harmPhase = (harmPhase + (f * 0.5) / SAMPLE_RATE) % 1.0
                                val harm = if (harmPhase < 0.5) 0.28 else -0.28
                                mix += (pulse * 0.55 + harm) * noteEnv * mVol
                            }

                            if (bassMidi > 0) {
                                val bf = midiToFreq(bassMidi)
                                bassPhase = (bassPhase + bf / SAMPLE_RATE) % 1.0
                                // Warm NES triangle bass wave
                                val tri = 4.0 * kotlin.math.abs(bassPhase - 0.5) - 1.0
                                mix += tri * 0.55 * mVol
                            }

                            if (drum > 0) {
                                when (drum) {
                                    1 -> if (stepTimer < 0.055f) {
                                        val kf = 140.0 - (stepTimer / 0.055f) * 95.0
                                        mix += sin(2.0 * PI * kf * stepTimer) * (1.0 - stepTimer / 0.055) * 0.55 * mVol
                                    }
                                    2 -> if (stepTimer < 0.06f) {
                                        mix += (Random.nextDouble() * 2.0 - 1.0) * (1.0 - stepTimer / 0.06) * 0.42 * mVol
                                    }
                                    3 -> if (stepTimer < 0.025f) {
                                        mix += (Random.nextDouble() * 2.0 - 1.0) * (1.0 - stepTimer / 0.025) * 0.20 * mVol
                                    }
                                }
                            }
                        }
                    }

                    // --- Active SFX Synthesis ---
                    if (activeSfx.isNotEmpty() && sVol > 0.001f) {
                        var idx = activeSfx.size - 1
                        while (idx >= 0) {
                            val sfx = activeSfx[idx]
                            mix += synthesizeSfxSample(sfx) * sVol
                            sfx.elapsed += dt
                            if (sfx.elapsed >= sfx.duration) {
                                activeSfx.removeAt(idx)
                            }
                            idx--
                        }
                    }

                    val clamped = mix.coerceIn(-0.95, 0.95)
                    buffer[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
                }

                track.write(buffer, 0, CHUNK_SAMPLES)
            }
        } catch (_: InterruptedException) {
            // Normal shutdown
        } catch (_: Throwable) {
            // Safe audio teardown
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun synthesizeSfxSample(sfx: ActiveSfx): Double {
        val t = sfx.elapsed.toDouble()
        val p = (t / sfx.duration).coerceIn(0.0, 1.0)
        val env = 1.0 - p
        return when (sfx.type) {
            SfxType.JUMP -> {
                val freq = 240.0 + p * 460.0
                square(freq * t) * env * 0.7
            }
            SfxType.DOUBLE_JUMP -> {
                val freq = 380.0 + p * 640.0
                square(freq * t) * env * 0.75
            }
            SfxType.COIN -> {
                val freq = if (p < 0.35) 988.0 else 1318.5
                square(freq * t) * (1.0 - p * 0.6) * 0.65
            }
            SfxType.BLOCK_BUMP -> {
                val freq = 180.0 - p * 90.0
                square(freq * t) * env * 0.75
            }
            SfxType.BRICK_BREAK -> {
                val noise = (Random.nextDouble() * 2.0 - 1.0) * env
                val crunch = square((160.0 - p * 110.0) * t) * env
                (noise * 0.55 + crunch * 0.45) * 0.85
            }
            SfxType.POWERUP_SPAWN -> {
                val freq = 330.0 + (p * 5).toInt() * 110.0
                square(freq * t) * 0.65
            }
            SfxType.POWERUP_COLLECT -> {
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5, 1318.5)
                val freq = notes[(p * notes.size).toInt().coerceAtMost(notes.lastIndex)]
                square(freq * t) * (1.0 - p * 0.3) * 0.7
            }
            SfxType.STOMP -> {
                val freq = 420.0 - p * 290.0
                square(freq * t) * env * 0.8
            }
            SfxType.SHELL_KICK -> {
                val freq = 520.0 - p * 220.0
                square(freq * t) * env * 0.75
            }
            SfxType.PROJECTILE -> {
                val freq = 880.0 - p * 460.0
                square(freq * t) * env * 0.55
            }
            SfxType.DAMAGE -> {
                val freq = 300.0 - p * 220.0 + sin(t * 70.0) * 30.0
                square(freq * t) * env * 0.8
            }
            SfxType.ONE_UP -> {
                val notes = doubleArrayOf(659.25, 783.99, 1318.5, 1046.5, 1174.66, 1567.98)
                val freq = notes[(p * notes.size).toInt().coerceAtMost(notes.lastIndex)]
                square(freq * t) * 0.7
            }
            SfxType.FLAGPOLE -> {
                val freq = 440.0 + p * 660.0
                square(freq * t) * (1.0 - p * 0.25) * 0.7
            }
            SfxType.MENU_MOVE -> {
                square(660.0 * t) * env * 0.45
            }
            SfxType.MENU_CONFIRM -> {
                val freq = if (p < 0.45) 784.0 else 1046.5
                square(freq * t) * env * 0.6
            }
            SfxType.BOSS_HIT -> {
                val freq = 220.0 - p * 120.0
                val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.5
                (square(freq * t) * 0.6 + noise) * env * 0.9
            }
        }
    }

    private fun square(cycles: Double): Double {
        val frac = cycles - kotlin.math.floor(cycles)
        return if (frac < 0.5) 1.0 else -1.0
    }
}
