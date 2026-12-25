package com.erraticgalaxy.supermikubros.data

import android.content.Context
import android.content.SharedPreferences
import com.erraticgalaxy.supermikubros.BuildConfig
import com.erraticgalaxy.supermikubros.model.PlayableCharacter

enum class ControlStyle(val id: String, val label: String) {
    DPAD("dpad", "Classic D-Pad"),
    ANALOG("analog", "Touch Joystick");

    companion object {
        fun fromId(id: String?): ControlStyle =
            entries.firstOrNull { it.id == id } ?: DPAD
    }
}

enum class ControlLayoutMode(val id: String, val label: String) {
    RAISED_STAGE("raised", "Raised Stage (Clear View)"),
    OVERLAY("overlay", "Fullscreen Overlay");

    companion object {
        fun fromId(id: String?): ControlLayoutMode =
            entries.firstOrNull { it.id == id } ?: RAISED_STAGE
    }
}

enum class DifficultyMode(val id: String, val label: String, val startingLives: Int) {
    CLASSIC("classic", "Classic (3 Lives)", 3),
    CASUAL("casual", "Casual (7 Lives)", 7);

    companion object {
        fun fromId(id: String?): DifficultyMode =
            entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

enum class GraphicsQuality(
    val id: String,
    val label: String,
    val summary: String,
    val particleStride: Int,
    val enableGlowAndSpotlights: Boolean,
    val enableRichParallax: Boolean,
    val menuFrameDelayMs: Long
) {
    LOW("low", "LOW (Max FPS)", "Performance mode • Reduced effects for smooth tablet FPS", 4, false, false, 60L),
    REGULAR("regular", "REGULAR", "Balanced crisp 16-bit visuals & 60 FPS gameplay", 2, false, true, 33L),
    HIGH("high", "HIGH (HD)", "Full particles, sweeping spotlights & vibrant glow", 1, true, true, 24L),
    ULTRA_4K("ultra_4k", "ULTRA 4K", "Max clarity, neon concert bloom, lighting & 60 FPS UI", 1, true, true, 16L);

    companion object {
        fun fromId(id: String?): GraphicsQuality =
            entries.firstOrNull { it.id == id } ?: REGULAR
    }
}

class SettingsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var selectedCharacter: PlayableCharacter
        get() = PlayableCharacter.fromId(prefs.getString(KEY_CHARACTER, PlayableCharacter.MIKU.id))
        set(value) = prefs.edit().putString(KEY_CHARACTER, value.id).apply()

    var musicVolume: Float
        get() = prefs.getFloat(KEY_MUSIC_VOL, 0.75f).coerceIn(0f, 1f)
        set(value) = prefs.edit().putFloat(KEY_MUSIC_VOL, value.coerceIn(0f, 1f)).apply()

    var sfxVolume: Float
        get() = prefs.getFloat(KEY_SFX_VOL, 0.85f).coerceIn(0f, 1f)
        set(value) = prefs.edit().putFloat(KEY_SFX_VOL, value.coerceIn(0f, 1f)).apply()

    var muted: Boolean
        get() = prefs.getBoolean(KEY_MUTED, false)
        set(value) = prefs.edit().putBoolean(KEY_MUTED, value).apply()

    var musicMuted: Boolean
        get() = prefs.getBoolean(KEY_MUSIC_MUTED, false)
        set(value) = prefs.edit().putBoolean(KEY_MUSIC_MUTED, value).apply()

    var sfxMuted: Boolean
        get() = prefs.getBoolean(KEY_SFX_MUTED, false)
        set(value) = prefs.edit().putBoolean(KEY_SFX_MUTED, value).apply()

    var controlStyle: ControlStyle
        get() = ControlStyle.fromId(prefs.getString(KEY_CONTROL_STYLE, ControlStyle.DPAD.id))
        set(value) = prefs.edit().putString(KEY_CONTROL_STYLE, value.id).apply()

    var controlLayout: ControlLayoutMode
        get() = ControlLayoutMode.fromId(prefs.getString(KEY_CONTROL_LAYOUT, ControlLayoutMode.RAISED_STAGE.id))
        set(value) = prefs.edit().putString(KEY_CONTROL_LAYOUT, value.id).apply()

    var swapActionButtons: Boolean
        get() = prefs.getBoolean(KEY_SWAP_AB, false)
        set(value) = prefs.edit().putBoolean(KEY_SWAP_AB, value).apply()

    var leftHandedControls: Boolean
        get() = prefs.getBoolean(KEY_LEFT_HANDED, false)
        set(value) = prefs.edit().putBoolean(KEY_LEFT_HANDED, value).apply()

    /** Multiplier 0.75f..1.50f so both phones and large tablets feel comfortable */
    var buttonScale: Float
        get() = prefs.getFloat(KEY_BUTTON_SCALE, 1.0f).coerceIn(0.75f, 1.50f)
        set(value) = prefs.edit().putFloat(KEY_BUTTON_SCALE, value.coerceIn(0.75f, 1.50f)).apply()

    /** Touch button opacity 0.22f..0.90f (default translucent glass look so visibility stays crystal clear) */
    var buttonOpacity: Float
        get() = prefs.getFloat(KEY_BUTTON_OPACITY, 0.46f).coerceIn(0.22f, 0.90f)
        set(value) = prefs.edit().putFloat(KEY_BUTTON_OPACITY, value.coerceIn(0.22f, 0.90f)).apply()

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS, value).apply()

    var graphicsQuality: GraphicsQuality
        get() = GraphicsQuality.fromId(prefs.getString(KEY_GRAPHICS_QUALITY, GraphicsQuality.REGULAR.id))
        set(value) = prefs.edit().putString(KEY_GRAPHICS_QUALITY, value.id).apply()

    var crtScanlines: Boolean
        get() = prefs.getBoolean(KEY_CRT_SCANLINES, true)
        set(value) = prefs.edit().putBoolean(KEY_CRT_SCANLINES, value).apply()

    var screenFlashEffects: Boolean
        get() = prefs.getBoolean(KEY_SCREEN_FLASH, true)
        set(value) = prefs.edit().putBoolean(KEY_SCREEN_FLASH, value).apply()

    var highParticles: Boolean
        get() = prefs.getBoolean(KEY_HIGH_PARTICLES, true)
        set(value) = prefs.edit().putBoolean(KEY_HIGH_PARTICLES, value).apply()

    var keepScreenAwake: Boolean
        get() = prefs.getBoolean(KEY_KEEP_AWAKE, true)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_AWAKE, value).apply()

    var showFps: Boolean
        get() = prefs.getBoolean(KEY_SHOW_FPS, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_FPS, value).apply()

    var difficulty: DifficultyMode
        get() = DifficultyMode.fromId(prefs.getString(KEY_DIFFICULTY, DifficultyMode.CLASSIC.id))
        set(value) = prefs.edit().putString(KEY_DIFFICULTY, value.id).apply()

    var autoCheckUpdates: Boolean
        get() = prefs.getBoolean(KEY_AUTO_UPDATE, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_UPDATE, value).apply()

    var includePrereleases: Boolean
        get() = prefs.getBoolean(KEY_INCLUDE_PRERELEASES, true)
        set(value) = prefs.edit().putBoolean(KEY_INCLUDE_PRERELEASES, value).apply()

    var highScore: Int
        get() = prefs.getInt(KEY_HIGH_SCORE, 0)
        set(value) {
            if (value > highScore) {
                prefs.edit().putInt(KEY_HIGH_SCORE, value).apply()
            }
        }

    fun isLevelCleared(levelIndex: Int): Boolean =
        prefs.getBoolean("${KEY_LEVEL_CLEARED}_$levelIndex", false)

    fun markLevelCleared(levelIndex: Int) {
        prefs.edit().putBoolean("${KEY_LEVEL_CLEARED}_$levelIndex", true).apply()
    }

    fun getBestScoreForLevel(levelIndex: Int): Int =
        prefs.getInt("${KEY_LEVEL_SCORE}_$levelIndex", 0)

    fun recordLevelScore(levelIndex: Int, score: Int) {
        if (score > getBestScoreForLevel(levelIndex)) {
            prefs.edit().putInt("${KEY_LEVEL_SCORE}_$levelIndex", score).apply()
        }
        highScore = score
    }

    fun getStarCoinsMask(levelIndex: Int): Int =
        prefs.getInt("${KEY_LEVEL_STARS}_$levelIndex", 0) and 0b111

    fun recordStarCoinsMask(levelIndex: Int, mask: Int) {
        val merged = (getStarCoinsMask(levelIndex) or mask) and 0b111
        prefs.edit().putInt("${KEY_LEVEL_STARS}_$levelIndex", merged).apply()
    }

    fun getStarCoinCount(levelIndex: Int): Int =
        Integer.bitCount(getStarCoinsMask(levelIndex))

    fun getTotalStarCoins(): Int =
        (0 until 8).sumOf { getStarCoinCount(it) }

    fun getMiniGameBest(gameId: String): Int =
        prefs.getInt("${KEY_MINIGAME_BEST}_$gameId", 0)

    fun recordMiniGameScore(gameId: String, score: Int): Boolean {
        val prev = getMiniGameBest(gameId)
        if (score > prev) {
            prefs.edit().putInt("${KEY_MINIGAME_BEST}_$gameId", score).apply()
            return true
        }
        return false
    }

    /** Restores audio, control, and display settings to defaults without wiping scores or saves. */
    fun resetSettingsToDefaults() {
        prefs.edit()
            .remove(KEY_MUSIC_VOL)
            .remove(KEY_SFX_VOL)
            .remove(KEY_MUTED)
            .remove(KEY_MUSIC_MUTED)
            .remove(KEY_SFX_MUTED)
            .remove(KEY_CONTROL_STYLE)
            .remove(KEY_CONTROL_LAYOUT)
            .remove(KEY_SWAP_AB)
            .remove(KEY_LEFT_HANDED)
            .remove(KEY_BUTTON_SCALE)
            .remove(KEY_BUTTON_OPACITY)
            .remove(KEY_HAPTICS)
            .remove(KEY_GRAPHICS_QUALITY)
            .remove(KEY_CRT_SCANLINES)
            .remove(KEY_SCREEN_FLASH)
            .remove(KEY_HIGH_PARTICLES)
            .remove(KEY_KEEP_AWAKE)
            .remove(KEY_SHOW_FPS)
            .remove(KEY_DIFFICULTY)
            .remove(KEY_AUTO_UPDATE)
            .remove(KEY_INCLUDE_PRERELEASES)
            .apply()
    }

    fun resetProgress() {
        val editor = prefs.edit()
        editor.putInt(KEY_HIGH_SCORE, 0)
        for (i in 0..7) {
            editor.remove("${KEY_LEVEL_CLEARED}_$i")
            editor.remove("${KEY_LEVEL_SCORE}_$i")
            editor.remove("${KEY_LEVEL_STARS}_$i")
        }
        editor.apply()
    }

    companion object {
        private const val PREFS_NAME = "super_miku_bros_prefs"
        private const val KEY_CHARACTER = "selected_character"
        private const val KEY_MUSIC_VOL = "music_volume"
        private const val KEY_SFX_VOL = "sfx_volume"
        private const val KEY_MUTED = "muted"
        private const val KEY_MUSIC_MUTED = "music_muted"
        private const val KEY_SFX_MUTED = "sfx_muted"
        private const val KEY_CONTROL_STYLE = "control_style"
        private const val KEY_CONTROL_LAYOUT = "control_layout"
        private const val KEY_SWAP_AB = "swap_action_buttons"
        private const val KEY_LEFT_HANDED = "left_handed_controls"
        private const val KEY_BUTTON_SCALE = "button_scale"
        private const val KEY_BUTTON_OPACITY = "button_opacity"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_GRAPHICS_QUALITY = "graphics_quality"
        private const val KEY_CRT_SCANLINES = "crt_scanlines"
        private const val KEY_SCREEN_FLASH = "screen_flash_effects"
        private const val KEY_HIGH_PARTICLES = "high_particles"
        private const val KEY_KEEP_AWAKE = "keep_screen_awake"
        private const val KEY_SHOW_FPS = "show_fps"
        private const val KEY_DIFFICULTY = "difficulty"
        private const val KEY_AUTO_UPDATE = "auto_check_updates"
        private const val KEY_INCLUDE_PRERELEASES = "include_prereleases"
        private const val KEY_HIGH_SCORE = "high_score"
        private const val KEY_LEVEL_CLEARED = "level_cleared"
        private const val KEY_LEVEL_SCORE = "level_score"
        private const val KEY_LEVEL_STARS = "level_star_coins"
        private const val KEY_MINIGAME_BEST = "minigame_best"
    }
}
