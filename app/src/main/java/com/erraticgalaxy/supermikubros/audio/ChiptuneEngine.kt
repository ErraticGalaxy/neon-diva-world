package com.erraticgalaxy.supermikubros.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

enum class MusicTrack {
    NONE,
    SPLASH,
    TITLE,
    OVERWORLD,      // World 1-1: Miku Leek-Spin Polka (Ievan Polkka 16-bit synth!)
    UNDERGROUND,    // World 1-2: Cyber-Diva Electro-Club (Vocaloid house/synthwave)
    SKY_SYNTH,      // World 1-3: Starlight Vocaloid J-Pop Anthem (IV-V-iii-vi soaring synth)
    CASTLE,         // World 1-4: Dark Diva Symphonic Synth-Rock Boss Theme
    STAR_POWER,     // Hyper-BPM Miku Encore Fever Rush!
    VICTORY,        // Idol Concert Stage Clear Fanfare
    GAME_OVER,      // Retro Synth Power-Down Jingle
    // Purchasable Diva Shop Tracks
    POP_PARTY,        // Miku Pop Party: upbeat chiptune electropop anthem
    TWIN_DRILL_TURBO, // Twin-Drill Turbo: fast crunchy D-minor synth-rock
    SAKURA_MOONLIGHT  // Sakura Moonlight: dreamy sparkling night-time idol ballad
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
    BOSS_HIT,
    CHECKPOINT,
    STAR_COIN,
    PIPE_WARP,
    SPEED_BOOST,
    CANNON_FIRE,
    BEAT_TICK,
    SHOP_BUY
}

/**
 * Real-time 16-bit Vocaloid-inspired Chiptune Synthesizer using Android AudioTrack.
 * Features 4-channel synthesis:
 *   1) Expressive Lead Synth (pulse wave with subtle Vocaloid vibrato)
 *   2) Sparkling Arpeggio / Harmony Synth
 *   3) Punchy Triangle/Saw Bassline
 *   4) Electronic 16-bit Drums (Kick, Snare, Hi-Hat)
 * Plus instant low-latency sound effects.
 */
object ChiptuneEngine {

    private const val SAMPLE_RATE = 22050
    private const val CHUNK_SAMPLES = 512

    @Volatile private var running = false
    @Volatile private var paused = false
    @Volatile private var appBackgrounded = false
    @Volatile private var liveTrack: AudioTrack? = null
    @Volatile private var currentTrack: MusicTrack = MusicTrack.NONE
    @Volatile private var trackRestartRequested = false

    private val isEffectivelyPaused: Boolean
        get() = paused || appBackgrounded

    @Volatile var musicVolume: Float = 0.75f
    @Volatile var sfxVolume: Float = 0.85f
    @Volatile var muted: Boolean = false
    @Volatile var menuMusicOverride: MusicTrack? = null
    @Volatile var stageMusicOverride: MusicTrack? = null

    private var audioThread: Thread? = null

    private data class ActiveSfx(
        val type: SfxType,
        var elapsed: Float = 0f,
        val duration: Float
    )

    private val sfxQueue = ConcurrentLinkedQueue<ActiveSfx>()
    private val activeSfx = mutableListOf<ActiveSfx>()

    private fun midiToFreq(midi: Int): Double {
        if (midi <= 0) return 0.0
        return 440.0 * Math.pow(2.0, (midi - 69) / 12.0)
    }

    private data class SongPattern(
        val stepDurationSec: Float,
        val loop: Boolean,
        val lead: IntArray,
        val arp: IntArray,
        val bass: IntArray,
        val drums: IntArray // 0=none, 1=kick, 2=snare, 3=hihat, 4=kick+hat
    )

    // Note reference: C4=60, D4=62, E4=64, F4=65, F#4=66, G4=67, G#4=68, A4=69, Bb4=70, B4=71
    // C5=72, C#5=73, D5=74, Eb5=75, E5=76, F5=77, F#5=78, G5=79, G#5=80, A5=81, B5=83, C6=84
    private val songs: Map<MusicTrack, SongPattern> = mapOf(

        // Bright Vocaloid boot chime ("Mi-ku! Mi-ku!")
        MusicTrack.SPLASH to SongPattern(
            stepDurationSec = 0.105f,
            loop = false,
            lead = intArrayOf(76, 79, 83, 88, 0, 86, 83, 88, 91, 91, 0, 0),
            arp  = intArrayOf(64, 67, 71, 76, 0, 74, 71, 76, 79, 79, 0, 0),
            bass = intArrayOf(48, 52, 55, 60, 0, 55, 59, 60, 64, 60, 0, 0),
            drums = intArrayOf(1, 3, 2, 3, 0, 1, 3, 2, 4, 0, 0, 0)
        ),

        // TITLE: Upbeat High-BPM Vocaloid Concert Pop Anthem (E minor / G major J-pop idol vibe)
        MusicTrack.TITLE to SongPattern(
            stepDurationSec = 0.115f,
            loop = true,
            lead = intArrayOf(
                // Catchy Vocaloid synth-pop hook (IV - V - iii - vi in G major)
                76, 79, 83, 86, 84, 0, 83, 79, 81, 0, 79, 76, 74, 0, 76, 79,
                83, 83, 84, 83, 81, 0, 79, 76, 79, 0, 81, 83, 86, 0, 0, 0,
                88, 86, 84, 83, 84, 0, 83, 81, 79, 76, 79, 83, 81, 0, 79, 0,
                76, 79, 81, 83, 86, 84, 83, 81, 79, 0, 76, 0, 79, 0, 0, 0
            ),
            arp = intArrayOf(
                60, 64, 67, 72, 60, 64, 67, 72, 62, 66, 69, 74, 62, 66, 69, 74,
                59, 62, 66, 71, 59, 62, 66, 71, 64, 67, 71, 76, 64, 67, 71, 76,
                60, 64, 67, 72, 62, 66, 69, 74, 64, 67, 71, 76, 59, 62, 66, 71,
                60, 64, 67, 72, 62, 66, 69, 74, 67, 71, 74, 79, 67, 0, 71, 0
            ),
            bass = intArrayOf(
                48, 0, 60, 48, 48, 0, 60, 48, 50, 0, 62, 50, 50, 0, 62, 50,
                47, 0, 59, 47, 47, 0, 59, 47, 52, 0, 64, 52, 52, 50, 47, 45,
                48, 0, 60, 48, 50, 0, 62, 50, 52, 0, 64, 52, 47, 0, 59, 47,
                48, 0, 60, 48, 50, 0, 62, 50, 43, 0, 55, 43, 43, 0, 50, 0
            ),
            drums = intArrayOf(
                1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3, 1, 1, 2, 3,
                1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3, 1, 2, 2, 3,
                1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3, 1, 1, 2, 3,
                1, 3, 2, 3, 1, 3, 2, 3, 1, 2, 1, 2, 4, 0, 2, 0
            )
        ),

        // WORLD 1-1 OVERWORLD: Iconic Miku Leek-Spin Polka! (Traditional Ievan Polkka in F# minor, 16-bit synth!)
        MusicTrack.OVERWORLD to SongPattern(
            stepDurationSec = 0.118f,
            loop = true,
            lead = intArrayOf(
                // Part A: Classic bouncy Miku leek-spin folk melody (F#m -> E -> F#m)
                73, 73, 73, 74, 73, 71, 69, 69, 69, 73, 76, 76, 74, 73, 71, 0,
                71, 71, 71, 73, 71, 69, 68, 68, 68, 71, 74, 74, 73, 71, 69, 0,
                73, 73, 73, 74, 73, 71, 69, 69, 69, 73, 76, 76, 78, 76, 74, 71,
                74, 74, 73, 71, 69, 71, 73, 76, 74, 71, 69, 68, 66, 0, 66, 0,
                // Part B: High soaring polka chorus!
                78, 0, 78, 76, 74, 71, 73, 73, 73, 74, 73, 71, 69, 73, 76, 0,
                76, 0, 76, 74, 73, 71, 74, 74, 74, 76, 74, 73, 71, 68, 71, 0,
                78, 0, 78, 76, 74, 71, 73, 73, 73, 74, 73, 71, 69, 73, 76, 78,
                81, 78, 76, 74, 73, 71, 74, 73, 71, 68, 66, 0, 66, 0, 0, 0
            ),
            arp = intArrayOf(
                66, 69, 73, 69, 66, 69, 73, 69, 66, 69, 73, 69, 64, 68, 71, 68,
                64, 68, 71, 68, 64, 68, 71, 68, 64, 68, 71, 68, 66, 69, 73, 69,
                66, 69, 73, 69, 66, 69, 73, 69, 69, 73, 76, 73, 64, 68, 71, 68,
                62, 66, 69, 66, 64, 68, 71, 68, 64, 68, 71, 68, 66, 69, 73, 69,
                66, 69, 73, 69, 62, 66, 71, 66, 66, 69, 73, 69, 69, 73, 76, 73,
                64, 68, 71, 68, 64, 68, 71, 68, 62, 66, 71, 66, 64, 68, 71, 68,
                66, 69, 73, 69, 62, 66, 71, 66, 66, 69, 73, 69, 69, 73, 76, 73,
                62, 66, 69, 66, 64, 68, 71, 68, 66, 69, 73, 69, 66, 0, 73, 0
            ),
            bass = intArrayOf(
                42, 0, 49, 0, 42, 0, 49, 0, 42, 0, 49, 0, 40, 0, 47, 0,
                40, 0, 47, 0, 40, 0, 47, 0, 40, 0, 47, 0, 42, 0, 49, 0,
                42, 0, 49, 0, 42, 0, 49, 0, 45, 0, 52, 0, 47, 0, 40, 0,
                47, 0, 40, 0, 42, 0, 45, 0, 47, 0, 40, 0, 42, 0, 49, 0,
                42, 0, 49, 0, 47, 0, 42, 0, 42, 0, 49, 0, 45, 0, 52, 0,
                40, 0, 47, 0, 40, 0, 47, 0, 47, 0, 40, 0, 40, 0, 47, 0,
                42, 0, 49, 0, 47, 0, 42, 0, 42, 0, 49, 0, 45, 0, 52, 0,
                47, 0, 42, 0, 40, 0, 47, 0, 42, 0, 49, 0, 42, 0, 42, 0
            ),
            drums = intArrayOf(
                1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3,
                1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3,
                1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 2,
                1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3, 1, 2, 1, 3,
                4, 3, 2, 3, 1, 3, 2, 3, 4, 3, 2, 3, 1, 3, 2, 3,
                4, 3, 2, 3, 1, 3, 2, 3, 4, 3, 2, 3, 1, 2, 2, 3,
                4, 3, 2, 3, 1, 3, 2, 3, 4, 3, 2, 3, 1, 3, 2, 3,
                1, 3, 2, 3, 1, 3, 2, 3, 1, 2, 1, 2, 4, 0, 2, 0
            )
        ),

        // WORLD 1-2 UNDERGROUND: Cyber-Diva Electro-Club (135 BPM Vocaloid Future-Bass / House!)
        MusicTrack.UNDERGROUND to SongPattern(
            stepDurationSec = 0.112f,
            loop = true,
            lead = intArrayOf(
                72, 0, 75, 79, 0, 77, 75, 72, 74, 0, 70, 74, 75, 0, 72, 0,
                79, 0, 82, 84, 0, 82, 79, 77, 75, 77, 79, 75, 74, 0, 0, 0,
                84, 84, 82, 79, 77, 0, 75, 77, 79, 0, 75, 72, 70, 0, 72, 74,
                75, 77, 79, 82, 84, 0, 82, 79, 77, 0, 75, 74, 72, 0, 0, 0
            ),
            arp = intArrayOf(
                60, 63, 67, 72, 60, 63, 67, 72, 58, 62, 65, 70, 58, 62, 65, 70,
                56, 60, 63, 68, 56, 60, 63, 68, 55, 58, 62, 67, 55, 58, 62, 67,
                60, 63, 67, 72, 56, 60, 63, 68, 58, 62, 65, 70, 55, 58, 62, 67,
                56, 60, 63, 68, 58, 62, 65, 70, 60, 63, 67, 72, 60, 67, 72, 0
            ),
            bass = intArrayOf(
                36, 48, 36, 48, 36, 48, 36, 48, 34, 46, 34, 46, 34, 46, 34, 46,
                32, 44, 32, 44, 32, 44, 32, 44, 31, 43, 31, 43, 31, 43, 34, 43,
                36, 48, 36, 48, 32, 44, 32, 44, 34, 46, 34, 46, 31, 43, 31, 43,
                32, 44, 32, 44, 34, 46, 34, 46, 36, 48, 36, 48, 36, 0, 43, 0
            ),
            drums = intArrayOf(
                1, 3, 3, 3, 2, 3, 1, 3, 1, 3, 3, 3, 2, 3, 1, 3,
                1, 3, 3, 3, 2, 3, 1, 3, 1, 3, 2, 3, 1, 2, 2, 3,
                4, 3, 3, 3, 2, 3, 4, 3, 4, 3, 3, 3, 2, 3, 1, 3,
                4, 3, 3, 3, 2, 3, 4, 3, 1, 2, 1, 2, 4, 3, 2, 0
            )
        ),

        // WORLD 1-3 SKY SYNTHWAY: Dreamy High-Flying Vocaloid Idol Sky-Pop (Bright D Major / B Minor)
        MusicTrack.SKY_SYNTH to SongPattern(
            stepDurationSec = 0.115f,
            loop = true,
            lead = intArrayOf(
                81, 83, 86, 0, 85, 83, 81, 78, 79, 81, 83, 0, 81, 78, 76, 0,
                74, 76, 78, 81, 83, 0, 81, 79, 78, 0, 76, 74, 76, 0, 0, 0,
                86, 86, 85, 83, 81, 0, 83, 85, 86, 0, 88, 86, 85, 83, 81, 0,
                79, 81, 83, 86, 85, 83, 81, 78, 79, 78, 76, 74, 74, 0, 0, 0
            ),
            arp = intArrayOf(
                62, 66, 69, 74, 62, 66, 69, 74, 59, 62, 66, 71, 59, 62, 66, 71,
                55, 59, 62, 67, 57, 61, 64, 69, 62, 66, 69, 74, 57, 61, 64, 69,
                55, 59, 62, 67, 57, 61, 64, 69, 59, 62, 66, 71, 61, 64, 69, 73,
                55, 59, 62, 67, 57, 61, 64, 69, 62, 66, 69, 74, 62, 69, 74, 0
            ),
            bass = intArrayOf(
                50, 0, 62, 50, 50, 0, 62, 50, 47, 0, 59, 47, 47, 0, 59, 47,
                43, 0, 55, 43, 45, 0, 57, 45, 50, 0, 62, 50, 45, 0, 57, 45,
                43, 0, 55, 43, 45, 0, 57, 45, 47, 0, 59, 47, 49, 0, 61, 49,
                43, 0, 55, 43, 45, 0, 57, 45, 50, 0, 62, 50, 50, 0, 57, 0
            ),
            drums = intArrayOf(
                1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3,
                1, 3, 2, 3, 1, 3, 2, 3, 1, 3, 2, 3, 1, 1, 2, 3,
                4, 3, 2, 3, 4, 3, 2, 3, 4, 3, 2, 3, 1, 1, 2, 3,
                4, 3, 2, 3, 1, 3, 2, 3, 1, 2, 1, 2, 4, 0, 2, 0
            )
        ),

        // WORLD 1-4 DIVA CASTLE: Dramatic High-BPM Vocaloid Symphonic Synth-Rock Boss Theme!
        MusicTrack.CASTLE to SongPattern(
            stepDurationSec = 0.098f,
            loop = true,
            lead = intArrayOf(
                76, 76, 79, 76, 83, 0, 82, 79, 76, 79, 81, 83, 84, 0, 83, 0,
                81, 81, 84, 81, 88, 0, 86, 84, 83, 81, 79, 78, 76, 0, 75, 0,
                76, 79, 83, 88, 86, 84, 83, 81, 79, 81, 83, 86, 84, 83, 81, 79,
                78, 79, 81, 83, 84, 83, 81, 78, 76, 0, 79, 0, 88, 0, 0, 0
            ),
            arp = intArrayOf(
                64, 67, 71, 76, 64, 67, 71, 76, 60, 64, 67, 72, 62, 66, 69, 74,
                57, 60, 64, 69, 57, 60, 64, 69, 59, 63, 66, 71, 59, 63, 66, 71,
                64, 67, 71, 76, 60, 64, 67, 72, 62, 66, 69, 74, 59, 62, 66, 71,
                57, 60, 64, 69, 59, 63, 66, 71, 64, 67, 71, 76, 64, 71, 76, 0
            ),
            bass = intArrayOf(
                40, 40, 52, 40, 40, 40, 52, 40, 36, 36, 48, 36, 38, 38, 50, 38,
                33, 33, 45, 33, 33, 33, 45, 33, 35, 35, 47, 35, 35, 47, 35, 39,
                40, 40, 52, 40, 36, 36, 48, 36, 38, 38, 50, 38, 35, 35, 47, 35,
                33, 33, 45, 33, 35, 35, 47, 35, 40, 40, 47, 40, 40, 0, 52, 0
            ),
            drums = intArrayOf(
                1, 1, 2, 3, 1, 1, 2, 3, 1, 1, 2, 3, 1, 2, 2, 3,
                1, 1, 2, 3, 1, 1, 2, 3, 1, 1, 2, 2, 1, 2, 1, 2,
                4, 1, 2, 3, 4, 1, 2, 3, 4, 1, 2, 3, 1, 2, 2, 3,
                4, 1, 2, 3, 1, 2, 2, 2, 4, 1, 2, 1, 4, 2, 2, 0
            )
        ),

        // STAR POWER: Hyper-BPM Miku Encore Fever!
        MusicTrack.STAR_POWER to SongPattern(
            stepDurationSec = 0.082f,
            loop = true,
            lead = intArrayOf(
                84, 86, 88, 91, 88, 86, 84, 88, 83, 84, 86, 89, 86, 84, 83, 86,
                81, 83, 84, 88, 84, 83, 81, 84, 79, 81, 83, 86, 88, 86, 84, 83
            ),
            arp = intArrayOf(
                72, 76, 79, 84, 72, 76, 79, 84, 71, 74, 79, 83, 71, 74, 79, 83,
                69, 72, 76, 81, 69, 72, 76, 81, 67, 71, 74, 79, 67, 71, 74, 79
            ),
            bass = intArrayOf(
                48, 60, 48, 60, 48, 60, 48, 60, 47, 59, 47, 59, 47, 59, 47, 59,
                45, 57, 45, 57, 45, 57, 45, 57, 43, 55, 43, 55, 43, 55, 43, 55
            ),
            drums = intArrayOf(
                4, 3, 2, 3, 4, 3, 2, 3, 4, 3, 2, 3, 4, 3, 2, 3,
                4, 3, 2, 3, 4, 3, 2, 3, 4, 2, 1, 2, 4, 2, 2, 2
            )
        ),

        // VICTORY: Idol Concert Stage Clear Fanfare
        MusicTrack.VICTORY to SongPattern(
            stepDurationSec = 0.105f,
            loop = false,
            lead = intArrayOf(72, 76, 79, 84, 86, 88, 91, 91, 0, 88, 91, 93, 96, 96, 96, 0),
            arp  = intArrayOf(60, 64, 67, 72, 74, 76, 79, 79, 0, 76, 79, 81, 84, 84, 84, 0),
            bass = intArrayOf(48, 52, 55, 60, 62, 64, 67, 67, 0, 64, 67, 69, 72, 60, 60, 0),
            drums = intArrayOf(1, 3, 2, 3, 1, 3, 2, 0, 0, 1, 2, 2, 4, 0, 2, 0)
        ),

        // GAME OVER: Synth Power-Down Jingle
        MusicTrack.GAME_OVER to SongPattern(
            stepDurationSec = 0.155f,
            loop = false,
            lead = intArrayOf(76, 74, 72, 0, 71, 69, 67, 0, 65, 64, 62, 60, 60, 0, 0, 0),
            arp  = intArrayOf(64, 62, 60, 0, 59, 57, 55, 0, 53, 52, 50, 48, 48, 0, 0, 0),
            bass = intArrayOf(48, 0, 43, 0, 45, 0, 40, 0, 41, 0, 43, 36, 36, 0, 0, 0),
            drums = intArrayOf(1, 0, 2, 0, 1, 0, 2, 0, 1, 0, 2, 1, 0, 0, 0, 0)
        ),

        // SHOP TRACK 1: Miku Pop Party (Upbeat 136 BPM F-major chiptune electropop anthem)
        MusicTrack.POP_PARTY to SongPattern(
            stepDurationSec = 0.110f,
            loop = true,
            lead = intArrayOf(
                77, 81, 84, 0, 81, 84, 81, 77, 79, 81, 79, 76, 72, 0, 76, 79,
                81, 81, 84, 81, 77, 0, 74, 77, 82, 81, 77, 74, 77, 0, 0, 0,
                84, 0, 84, 81, 84, 86, 84, 81, 79, 0, 79, 76, 79, 81, 79, 76,
                77, 79, 81, 84, 86, 84, 81, 79, 82, 81, 79, 77, 77, 0, 84, 0
            ),
            arp = intArrayOf(
                65, 69, 72, 77, 65, 69, 72, 77, 60, 64, 67, 72, 60, 64, 67, 72,
                62, 65, 69, 74, 62, 65, 69, 74, 58, 62, 65, 70, 58, 62, 65, 70,
                65, 69, 72, 77, 65, 69, 72, 77, 60, 64, 67, 72, 60, 64, 67, 72,
                62, 65, 69, 74, 58, 62, 65, 70, 60, 64, 67, 72, 65, 69, 72, 77
            ),
            bass = intArrayOf(
                41, 53, 41, 53, 41, 53, 41, 53, 48, 60, 48, 60, 48, 60, 48, 55,
                50, 62, 50, 62, 50, 62, 50, 57, 46, 58, 46, 58, 46, 58, 48, 55,
                41, 53, 41, 53, 41, 53, 45, 53, 48, 60, 48, 60, 48, 60, 43, 55,
                50, 62, 50, 62, 46, 58, 46, 58, 48, 60, 48, 55, 41, 53, 41, 0
            ),
            drums = intArrayOf(
                4, 3, 2, 3, 4, 3, 2, 3, 4, 3, 2, 3, 4, 1, 2, 3,
                4, 3, 2, 3, 4, 3, 2, 3, 4, 3, 2, 3, 1, 2, 2, 3,
                4, 3, 2, 3, 4, 3, 2, 3, 4, 3, 2, 3, 4, 1, 2, 3,
                4, 3, 2, 3, 4, 3, 2, 3, 1, 2, 1, 2, 4, 3, 2, 0
            )
        ),

        // SHOP TRACK 2: Twin-Drill Turbo (Fast crunchy D-minor synth-rock shred)
        MusicTrack.TWIN_DRILL_TURBO to SongPattern(
            stepDurationSec = 0.096f,
            loop = true,
            lead = intArrayOf(
                74, 74, 77, 74, 81, 0, 79, 77, 76, 77, 79, 81, 82, 0, 81, 0,
                86, 86, 84, 81, 82, 0, 81, 79, 77, 76, 74, 73, 74, 0, 0, 0,
                81, 82, 84, 86, 88, 86, 84, 81, 82, 81, 79, 77, 79, 81, 82, 0,
                84, 82, 81, 79, 77, 76, 77, 79, 81, 0, 73, 0, 74, 0, 86, 0
            ),
            arp = intArrayOf(
                62, 65, 69, 74, 62, 65, 69, 74, 58, 62, 65, 70, 60, 64, 67, 72,
                62, 65, 69, 74, 58, 62, 65, 70, 57, 61, 64, 69, 57, 61, 64, 69,
                62, 65, 69, 74, 60, 64, 67, 72, 58, 62, 65, 70, 55, 58, 62, 67,
                58, 62, 65, 70, 57, 61, 64, 69, 62, 65, 69, 74, 62, 69, 74, 0
            ),
            bass = intArrayOf(
                38, 38, 50, 38, 38, 38, 50, 38, 34, 34, 46, 34, 36, 36, 48, 36,
                38, 38, 50, 38, 34, 34, 46, 34, 33, 33, 45, 33, 33, 45, 37, 45,
                38, 38, 50, 38, 36, 36, 48, 36, 34, 34, 46, 34, 31, 31, 43, 31,
                34, 34, 46, 34, 33, 33, 45, 33, 38, 38, 45, 38, 38, 0, 50, 0
            ),
            drums = intArrayOf(
                4, 1, 2, 3, 4, 1, 2, 3, 4, 1, 2, 3, 1, 2, 2, 3,
                4, 1, 2, 3, 4, 1, 2, 3, 4, 1, 2, 2, 1, 2, 1, 2,
                4, 1, 2, 3, 4, 1, 2, 3, 4, 1, 2, 3, 4, 1, 2, 3,
                4, 1, 2, 3, 1, 2, 2, 2, 4, 1, 2, 1, 4, 2, 4, 0
            )
        ),

        // SHOP TRACK 3: Sakura Moonlight (Dreamy sparkling night-time idol ballad)
        MusicTrack.SAKURA_MOONLIGHT to SongPattern(
            stepDurationSec = 0.132f,
            loop = true,
            lead = intArrayOf(
                76, 0, 79, 84, 83, 0, 79, 76, 81, 0, 79, 76, 74, 0, 0, 0,
                77, 0, 79, 81, 79, 0, 76, 72, 74, 76, 79, 76, 74, 0, 0, 0,
                84, 0, 83, 81, 79, 0, 81, 84, 88, 0, 86, 84, 83, 0, 79, 0,
                81, 83, 84, 81, 79, 0, 76, 74, 72, 0, 76, 79, 84, 0, 0, 0
            ),
            arp = intArrayOf(
                60, 64, 67, 72, 67, 72, 76, 72, 57, 60, 64, 69, 64, 69, 72, 69,
                53, 57, 60, 65, 60, 65, 69, 65, 55, 59, 62, 67, 62, 67, 71, 67,
                60, 64, 67, 72, 55, 59, 62, 67, 57, 60, 64, 69, 52, 55, 59, 64,
                53, 57, 60, 65, 55, 59, 62, 67, 60, 64, 67, 72, 64, 67, 72, 0
            ),
            bass = intArrayOf(
                48, 0, 55, 0, 48, 0, 55, 0, 45, 0, 52, 0, 45, 0, 52, 0,
                41, 0, 48, 0, 41, 0, 48, 0, 43, 0, 50, 0, 43, 0, 50, 0,
                48, 0, 55, 0, 43, 0, 50, 0, 45, 0, 52, 0, 40, 0, 47, 0,
                41, 0, 48, 0, 43, 0, 50, 0, 48, 0, 55, 0, 48, 0, 0, 0
            ),
            drums = intArrayOf(
                1, 0, 3, 0, 2, 0, 3, 0, 1, 0, 3, 0, 2, 0, 3, 3,
                1, 0, 3, 0, 2, 0, 3, 0, 1, 0, 3, 0, 2, 3, 2, 0,
                1, 0, 3, 0, 2, 0, 3, 0, 1, 0, 3, 0, 2, 0, 3, 0,
                1, 0, 3, 0, 2, 0, 3, 0, 1, 0, 3, 0, 1, 0, 0, 0
            )
        )
    )

    fun hasSongPattern(track: MusicTrack): Boolean = songs.containsKey(track)

    fun resolveTrack(requested: MusicTrack): MusicTrack = when (requested) {
        MusicTrack.TITLE -> menuMusicOverride ?: MusicTrack.TITLE
        MusicTrack.OVERWORLD, MusicTrack.UNDERGROUND, MusicTrack.SKY_SYNTH, MusicTrack.CASTLE ->
            stageMusicOverride ?: requested
        else -> requested
    }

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
        if (isEffectivelyPaused) {
            pauseAndFlushLiveTrack()
        }
    }

    fun setAppBackgrounded(backgrounded: Boolean) {
        appBackgrounded = backgrounded
        if (backgrounded) {
            sfxQueue.clear()
            pauseAndFlushLiveTrack()
        }
    }

    private fun pauseAndFlushLiveTrack() {
        val t = liveTrack ?: return
        try {
            if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                t.pause()
                t.flush()
            }
        } catch (_: Throwable) {
        }
    }

    fun playMusic(track: MusicTrack, forceRestart: Boolean = false) {
        if (!running) start()
        val effective = resolveTrack(track)
        if (currentTrack != effective || forceRestart) {
            currentTrack = effective
            trackRestartRequested = true
        }
    }

    fun playSfx(type: SfxType) {
        if (muted || sfxVolume <= 0.01f || appBackgrounded) return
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
            SfxType.CHECKPOINT -> 0.38f
            SfxType.STAR_COIN -> 0.44f
            SfxType.PIPE_WARP -> 0.42f
            SfxType.SPEED_BOOST -> 0.22f
            SfxType.CANNON_FIRE -> 0.19f
            SfxType.BEAT_TICK -> 0.05f
            SfxType.SHOP_BUY -> 0.36f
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

        liveTrack = track
        val buffer = ShortArray(CHUNK_SAMPLES)
        var leadPhase = 0.0
        var arpPhase = 0.0
        var bassPhase = 0.0
        var vibratoClock = 0.0
        var stepTimer = 0f
        var stepIdx = 0
        var songFinished = false
        var trackIsPaused = false
        val dt = 1f / SAMPLE_RATE

        try {
            if (!isEffectivelyPaused) {
                track.play()
            } else {
                trackIsPaused = true
            }
            while (running) {
                if (isEffectivelyPaused) {
                    if (!trackIsPaused) {
                        trackIsPaused = true
                        try {
                            track.pause()
                            track.flush()
                        } catch (_: Throwable) {
                        }
                    }
                    Thread.sleep(30)
                    continue
                } else if (trackIsPaused) {
                    trackIsPaused = false
                    try {
                        track.play()
                    } catch (_: Throwable) {
                    }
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
                    vibratoClock += dt

                    // --- 4-Channel Vocaloid Synth-Pop Music ---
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
                            val noteEnv = (1.0 - (stepTimer / song.stepDurationSec) * 0.42).coerceIn(0.25, 1.0)
                            val leadMidi = song.lead[stepIdx % song.lead.size]
                            val arpMidi = song.arp[stepIdx % song.arp.size]
                            val bassMidi = song.bass[stepIdx % song.bass.size]
                            val drum = song.drums[stepIdx % song.drums.size]

                            // 1) Expressive Vocaloid Lead Synth (25% pulse + subtle vibrato)
                            if (leadMidi > 0) {
                                val vib = 1.0 + sin(vibratoClock * 2.0 * PI * 6.2) * 0.0055
                                val f = midiToFreq(leadMidi) * vib
                                leadPhase = (leadPhase + f / SAMPLE_RATE) % 1.0
                                val pulse = if (leadPhase < 0.28) 1.0 else -1.0
                                mix += pulse * 0.50 * noteEnv * mVol
                            }

                            // 2) Sparkling Synth-Pop Arpeggio Voice (12.5% bright chime pulse)
                            if (arpMidi > 0) {
                                val af = midiToFreq(arpMidi)
                                arpPhase = (arpPhase + af / SAMPLE_RATE) % 1.0
                                val sparkle = if (arpPhase < 0.18) 1.0 else -1.0
                                val arpEnv = (1.0 - (stepTimer / song.stepDurationSec) * 0.72).coerceIn(0.1, 1.0)
                                mix += sparkle * 0.24 * arpEnv * mVol
                            }

                            // 3) Punchy Electro-Pop Bass (Triangle + subtle saw bite)
                            if (bassMidi > 0) {
                                val bf = midiToFreq(bassMidi)
                                bassPhase = (bassPhase + bf / SAMPLE_RATE) % 1.0
                                val tri = 4.0 * abs(bassPhase - 0.5) - 1.0
                                val saw = 2.0 * bassPhase - 1.0
                                mix += (tri * 0.75 + saw * 0.25) * 0.52 * mVol
                            }

                            // 4) Electronic 16-bit Percussion
                            if (drum > 0) {
                                if ((drum == 1 || drum == 4) && stepTimer < 0.055f) {
                                    val kf = 155.0 - (stepTimer / 0.055f) * 105.0
                                    mix += sin(2.0 * PI * kf * stepTimer) * (1.0 - stepTimer / 0.055) * 0.55 * mVol
                                }
                                if (drum == 2 && stepTimer < 0.06f) {
                                    mix += (Random.nextDouble() * 2.0 - 1.0) * (1.0 - stepTimer / 0.06) * 0.40 * mVol
                                }
                                if ((drum == 3 || drum == 4) && stepTimer < 0.024f) {
                                    mix += (Random.nextDouble() * 2.0 - 1.0) * (1.0 - stepTimer / 0.024) * 0.18 * mVol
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
            // Safe teardown
        } finally {
            liveTrack = null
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
            SfxType.JUMP -> square((240.0 + p * 460.0) * t) * env * 0.7
            SfxType.DOUBLE_JUMP -> square((380.0 + p * 640.0) * t) * env * 0.75
            SfxType.COIN -> square((if (p < 0.35) 988.0 else 1318.5) * t) * (1.0 - p * 0.6) * 0.65
            SfxType.BLOCK_BUMP -> square((180.0 - p * 90.0) * t) * env * 0.75
            SfxType.BRICK_BREAK -> ((Random.nextDouble() * 2.0 - 1.0) * 0.55 + square((160.0 - p * 110.0) * t) * 0.45) * env * 0.85
            SfxType.POWERUP_SPAWN -> square((330.0 + (p * 5).toInt() * 110.0) * t) * 0.65
            SfxType.POWERUP_COLLECT -> {
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5, 1318.5)
                square(notes[(p * notes.size).toInt().coerceAtMost(notes.lastIndex)] * t) * (1.0 - p * 0.3) * 0.7
            }
            SfxType.STOMP -> square((420.0 - p * 290.0) * t) * env * 0.8
            SfxType.SHELL_KICK -> square((520.0 - p * 220.0) * t) * env * 0.75
            SfxType.PROJECTILE -> square((880.0 - p * 460.0) * t) * env * 0.55
            SfxType.DAMAGE -> square((300.0 - p * 220.0 + sin(t * 70.0) * 30.0) * t) * env * 0.8
            SfxType.ONE_UP -> {
                val notes = doubleArrayOf(659.25, 783.99, 1318.5, 1046.5, 1174.66, 1567.98)
                square(notes[(p * notes.size).toInt().coerceAtMost(notes.lastIndex)] * t) * 0.7
            }
            SfxType.FLAGPOLE -> square((440.0 + p * 660.0) * t) * (1.0 - p * 0.25) * 0.7
            SfxType.MENU_MOVE -> square(660.0 * t) * env * 0.45
            SfxType.MENU_CONFIRM -> square((if (p < 0.45) 784.0 else 1046.5) * t) * env * 0.6
            SfxType.BOSS_HIT -> (square((220.0 - p * 120.0) * t) * 0.6 + (Random.nextDouble() * 2.0 - 1.0) * 0.5) * env * 0.9
            SfxType.CHECKPOINT -> {
                val notes = doubleArrayOf(587.33, 880.0, 1174.66, 1567.98)
                square(notes[(p * notes.size).toInt().coerceAtMost(notes.lastIndex)] * t) * (1.0 - p * 0.35) * 0.72
            }
            SfxType.STAR_COIN -> {
                val notes = doubleArrayOf(783.99, 1046.5, 1318.5, 1567.98, 2093.0)
                square(notes[(p * notes.size).toInt().coerceAtMost(notes.lastIndex)] * t) * (1.0 - p * 0.25) * 0.78
            }
            SfxType.PIPE_WARP -> {
                val phase = (p * 3.0) % 1.0
                square((460.0 - phase * 290.0) * t) * (1.0 - phase * 0.5) * 0.75
            }
            SfxType.SPEED_BOOST -> square((420.0 + p * 1100.0) * t) * (1.0 - p * 0.45) * 0.68
            SfxType.CANNON_FIRE -> ((Random.nextDouble() * 2.0 - 1.0) * 0.65 + square((135.0 - p * 95.0) * t) * 0.55) * env * 0.88
            SfxType.BEAT_TICK -> square(1480.0 * t) * env * 0.38
            SfxType.SHOP_BUY -> {
                val notes = doubleArrayOf(880.0, 1108.73, 1318.5, 1760.0)
                square(notes[(p * notes.size).toInt().coerceAtMost(notes.lastIndex)] * t) * (1.0 - p * 0.3) * 0.72
            }
        }
    }

    private fun square(cycles: Double): Double {
        val frac = cycles - floor(cycles)
        return if (frac < 0.5) 1.0 else -1.0
    }
}
