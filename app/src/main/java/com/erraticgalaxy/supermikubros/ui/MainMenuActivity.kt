package com.erraticgalaxy.supermikubros.ui

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.BuildConfig
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.MusicTrack
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.game.GameEngine
import com.erraticgalaxy.supermikubros.game.GameSurfaceView
import com.erraticgalaxy.supermikubros.game.LevelLibrary
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.graphics.SpritePose
import com.erraticgalaxy.supermikubros.model.PlayableCharacter
import com.erraticgalaxy.supermikubros.updater.GitHubUpdater
import com.erraticgalaxy.supermikubros.updater.UpdateCheckResult
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Redesigned 16-bit Arcade Concert Start Screen!
 * Combines a live scrolling pixel world backdrop with a custom 3D neon title banner,
 * an animated Diva Hero Spotlight card on the left, and vibrant beveled arcade buttons on the right.
 */
class MainMenuActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private lateinit var bgGameView: GameSurfaceView
    private lateinit var heroStageView: DivaStagePreviewView
    private lateinit var heroCard: LinearLayout
    private lateinit var heroNameText: TextView
    private lateinit var heroAbilityBadge: TextView
    private lateinit var highScoreBadge: TextView
    private lateinit var worldsClearedBadge: TextView
    private lateinit var updateBannerBtn: Button

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)
        RetroUi.syncAudioSettings(this)

        val root = FrameLayout(this).apply {
            setBackgroundColor(RetroUi.BG_DARK)
        }

        // 1. Live attract-mode pixel world scrolling behind the arcade UI
        bgGameView = GameSurfaceView(this).apply {
            val demoEngine = GameEngine(
                character = settings.selectedCharacter,
                startingLives = 99,
                enableAudio = false,
                attractMode = true
            )
            attachEngine(demoEngine, enableControls = false)
        }
        root.addView(
            bgGameView,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        // Atmospheric concert night gradient scrim so UI elements glow sharply
        val scrim = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#B5090D22"),
                    Color.parseColor("#78101633"),
                    Color.parseColor("#CC0A0D20")
                )
            )
        }
        root.addView(
            scrim,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        // 2. Main Arcade Foreground Container
        val mainCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(RetroUi.dp(context, 20f), RetroUi.dp(context, 10f), RetroUi.dp(context, 20f), RetroUi.dp(context, 10f))
        }

        // Top Animated 3D Neon Arcade Logo Banner
        val logoBanner = ArcadeLogoView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, RetroUi.dp(context, 78f)).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        mainCol.addView(logoBanner)

        // Two-Column Arcade Body: Left = Animated Diva Spotlight Card, Right = Beveled Action Menu
        val bodyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        // --- LEFT COLUMN: Holographic Diva Spotlight Stage ---
        heroCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = RetroUi.panelBackground(context, Color.parseColor("#D8131B38"), RetroUi.MIKU_TEAL, 16f, 2.5f)
            setPadding(RetroUi.dp(context, 14f), RetroUi.dp(context, 10f), RetroUi.dp(context, 14f), RetroUi.dp(context, 10f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.95f).apply {
                marginEnd = RetroUi.dp(context, 16f)
            }
        }

        // Top stat pills inside hero card
        val statStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        highScoreBadge = RetroUi.pillBadge(this, "★ 000000", RetroUi.GOLD, 10f).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = RetroUi.dp(context, 6f)
            }
        }
        worldsClearedBadge = RetroUi.pillBadge(this, "🗺 0/4", RetroUi.MIKU_TEAL, 10f)
        statStrip.addView(highScoreBadge)
        statStrip.addView(worldsClearedBadge)
        heroCard.addView(statStrip)

        // Live Animated Diva Stage Canvas
        heroStageView = DivaStagePreviewView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            setOnClickListener {
                startActivity(Intent(this@MainMenuActivity, CharacterSelectActivity::class.java))
            }
        }
        heroCard.addView(heroStageView)

        heroNameText = RetroUi.retroTitle(this, "HATSUNE MIKU", 16f, RetroUi.MIKU_TEAL).apply {
            gravity = Gravity.CENTER
        }
        heroCard.addView(heroNameText)

        heroAbilityBadge = RetroUi.pillBadge(this, "PERK: RESONANT LEEK", RetroUi.MIKU_PINK, 10f).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = RetroUi.dp(context, 4f)
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        heroCard.addView(heroAbilityBadge)

        heroCard.addView(
            RetroUi.retroButton(
                this,
                "⇄ SWAP CHARACTER",
                RetroUi.MIKU_TEAL,
                Color.parseColor("#133344"),
                textSizeSp = 11f
            ) {
                startActivity(Intent(this, CharacterSelectActivity::class.java))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            }
        )
        bodyRow.addView(heroCard)

        // --- RIGHT COLUMN: Vibrant Beveled Arcade Menu Buttons ---
        val menuCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.25f)
        }

        // Pulsing Update Alert Banner
        updateBannerBtn = RetroUi.retroButton(
            context = this,
            label = "⬇ UPDATE AVAILABLE — TAP TO INSTALL",
            accentColor = RetroUi.GOLD,
            fillColor = Color.parseColor("#543A08"),
            textSizeSp = 12f
        ) {
            val rel = GitHubUpdater.cachedAvailableUpdate
            if (rel != null) {
                RetroUi.showUpdateDialog(this, rel, BuildConfig.VERSION_NAME)
            }
        }.apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 10f)
            }
        }
        menuCol.addView(updateBannerBtn)

        // Hero PLAY button
        menuCol.addView(
            RetroUi.retroButton(
                context = this,
                label = "▶   PLAY SUPER MIKU BROS.",
                accentColor = RetroUi.MIKU_PINK,
                fillColor = Color.parseColor("#8A174B"),
                textSizeSp = 17f
            ) {
                launchWorld(0)
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 10f)
                }
            }
        )

        // Secondary 2-up Row: Characters + World Select
        val pairRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 10f)
            }
        }
        pairRow.addView(
            RetroUi.retroButton(
                this,
                "★ 8 DIVAS",
                RetroUi.MIKU_TEAL,
                Color.parseColor("#134652"),
                textSizeSp = 14f
            ) {
                startActivity(Intent(this, CharacterSelectActivity::class.java))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = RetroUi.dp(context, 8f)
                }
            }
        )
        pairRow.addView(
            RetroUi.retroButton(
                this,
                "🗺 WORLDS",
                RetroUi.GOLD,
                Color.parseColor("#4C380C"),
                textSizeSp = 14f
            ) {
                startActivity(Intent(this, WorldSelectActivity::class.java))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        menuCol.addView(pairRow)

        // Settings & Updates Button
        menuCol.addView(
            RetroUi.retroButton(
                this,
                "⚙  SETTINGS & UPDATES",
                RetroUi.VIOLET,
                Color.parseColor("#2E215C"),
                textSizeSp = 14f
            ) {
                startActivity(Intent(this, SettingsActivity::class.java))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 8f)
                }
            }
        )

        // Clean Footer Strip
        val footer = RetroUi.retroBody(
            this,
            "v${BuildConfig.VERSION_NAME}  •  16-BIT VOCALOID ARCADE EDITION",
            10f,
            Color.parseColor("#CBD5E1")
        ).apply {
            gravity = Gravity.CENTER
        }
        menuCol.addView(footer)

        bodyRow.addView(menuCol)
        mainCol.addView(bodyRow)

        root.addView(
            mainCol,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        setContentView(root)
        RetroUi.applyImmersiveFullscreen(this)
    }

    private fun launchWorld(levelIndex: Int) {
        val intent = Intent(this, GameActivity::class.java).apply {
            putExtra(GameActivity.EXTRA_LEVEL_INDEX, levelIndex)
        }
        startActivity(intent)
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        RetroUi.syncAudioSettings(this)
        ChiptuneEngine.setPaused(false)
        ChiptuneEngine.playMusic(MusicTrack.TITLE)

        val chosen = settings.selectedCharacter
        bgGameView.engine.character = chosen
        heroStageView.character = chosen
        heroCard.background = RetroUi.panelBackground(this, Color.parseColor("#D8131B38"), chosen.hairColor, 16f, 2.5f)
        heroNameText.text = chosen.displayName.uppercase()
        heroNameText.setTextColor(chosen.hairColor)
        heroAbilityBadge.text = "★ ${chosen.abilityName.uppercase()}"

        highScoreBadge.text = "★ ${String.format("%06d", settings.highScore)}"
        val clearedCount = (0 until LevelLibrary.LEVEL_COUNT).count { settings.isLevelCleared(it) }
        worldsClearedBadge.text = "🗺 $clearedCount/${LevelLibrary.LEVEL_COUNT}"

        refreshUpdateBanner()
        if (settings.autoCheckUpdates && GitHubUpdater.cachedAvailableUpdate == null) {
            Thread {
                val res = GitHubUpdater.checkForUpdate(
                    includePrereleases = settings.includePrereleases
                )
                if (res is UpdateCheckResult.UpdateAvailable) {
                    mainHandler.post { refreshUpdateBanner() }
                }
            }.start()
        }
    }

    private fun refreshUpdateBanner() {
        val rel = GitHubUpdater.cachedAvailableUpdate
        if (rel != null) {
            updateBannerBtn.text = "⬇ UPDATE v${rel.versionName} AVAILABLE — TAP TO INSTALL"
            updateBannerBtn.visibility = View.VISIBLE
        } else {
            updateBannerBtn.visibility = View.GONE
        }
    }

    override fun onPause() {
        super.onPause()
        ChiptuneEngine.setPaused(true)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) RetroUi.applyImmersiveFullscreen(this)
    }

    /**
     * Custom-drawn animated 3D Neon Arcade Title Banner with twinkling stars & music notes.
     */
    private class ArcadeLogoView(context: Context) : View(context) {
        private val startMs = System.currentTimeMillis()
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        private val decoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val t = (System.currentTimeMillis() - startMs) / 1000f
            val cx = w * 0.5f
            val bob = (sin(t * 3.4) * 3.5).toFloat()

            // Floating music notes & sparkles flanking logo
            decoPaint.textSize = h * 0.34f
            val noteOffsets = listOf(-0.37f to "♪", -0.31f to "★", 0.31f to "★", 0.37f to "♫")
            for ((idx, pair) in noteOffsets.withIndex()) {
                val nx = cx + w * pair.first
                val ny = h * 0.56f + (sin(t * 4.5 + idx * 1.4) * 8f).toFloat()
                decoPaint.color = if (idx % 2 == 0) RetroUi.MIKU_PINK else RetroUi.GOLD
                canvas.drawText(pair.second, nx, ny, decoPaint)
            }

            // 3D Extruded "SUPER MIKU BROS." logo
            val titleSize = min(h * 0.62f, w * 0.068f)
            val baseY = h * 0.64f + bob
            textPaint.textSize = titleSize

            // Deep drop shadow
            textPaint.shader = null
            textPaint.color = Color.parseColor("#DD050714")
            canvas.drawText("SUPER MIKU BROS.", cx + 6f, baseY + 6f, textPaint)
            // Hot-pink arcade bevel
            textPaint.color = RetroUi.MIKU_PINK
            canvas.drawText("SUPER MIKU BROS.", cx + 3f, baseY + 3f, textPaint)
            // Bright teal-to-cyan gradient face
            textPaint.shader = LinearGradient(
                0f, baseY - titleSize, 0f, baseY,
                Color.parseColor("#D6FFFC"),
                Color.parseColor("#39C5BB"),
                Shader.TileMode.CLAMP
            )
            canvas.drawText("SUPER MIKU BROS.", cx, baseY, textPaint)
            textPaint.shader = null

            // Subtitle ribbon
            decoPaint.textSize = h * 0.19f
            decoPaint.color = RetroUi.GOLD
            canvas.drawText("★ 8 PLAYABLE DIVAS • 4 RETRO WORLDS • 16-BIT SYNTH ★", cx, h * 0.94f, decoPaint)

            postInvalidateOnAnimation()
        }
    }

    /**
     * Animated holographic stage pedestal showing your equipped Diva bouncing live!
     */
    private class DivaStagePreviewView(context: Context) : View(context) {
        var character: PlayableCharacter = PlayableCharacter.MIKU
        private val startMs = System.currentTimeMillis()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val dst = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val t = (System.currentTimeMillis() - startMs) / 1000f
            val cx = w * 0.5f
            val cy = h * 0.52f

            // Glowing spotlight oval pedestal under character
            val pedW = min(w * 0.72f, h * 1.1f)
            val pedH = h * 0.18f
            paint.color = Color.argb(90, Color.red(character.hairColor), Color.green(character.hairColor), Color.blue(character.hairColor))
            canvas.drawOval(cx - pedW * 0.5f, h * 0.78f - pedH * 0.5f, cx + pedW * 0.5f, h * 0.78f + pedH * 0.5f, paint)
            paint.color = Color.argb(150, 255, 255, 255)
            canvas.drawOval(cx - pedW * 0.34f, h * 0.78f - pedH * 0.25f, cx + pedW * 0.34f, h * 0.78f + pedH * 0.25f, paint)

            // Animated mini equalizer bars behind character
            val eqCount = 9
            val eqW = w * 0.74f
            val step = eqW / eqCount
            for (i in 0 until eqCount) {
                val wave = abs(sin(t * 5.2 + i * 0.8)).toFloat()
                val bh = h * (0.14f + wave * 0.34f)
                val bx = cx - eqW * 0.5f + i * step
                paint.color = Color.argb(45, Color.red(character.hairColor), Color.green(character.hairColor), Color.blue(character.hairColor))
                canvas.drawRect(bx, h * 0.76f - bh, bx + step * 0.65f, h * 0.76f, paint)
            }

            // Animated Diva sprite (cycles walk & happy jump!)
            val spriteH = h * 0.74f
            val spriteW = spriteH * (16f / 22f)
            val bounce = abs(sin(t * 4.5)).toFloat() * h * 0.08f
            val pose = when (((t * 4.5).toInt()) % 4) {
                0 -> SpritePose.IDLE
                1 -> SpritePose.WALK1
                2 -> SpritePose.WALK2
                else -> SpritePose.JUMP
            }
            val bmp = PixelArtSprites.getCharacterSprite(character, pose, facingRight = true, firePower = false)
            dst.set(cx - spriteW * 0.5f, cy - spriteH * 0.52f - bounce, cx + spriteW * 0.5f, cy + spriteH * 0.48f - bounce)
            PixelArtSprites.drawScaled(canvas, bmp, dst)

            postInvalidateOnAnimation()
        }
    }
}
