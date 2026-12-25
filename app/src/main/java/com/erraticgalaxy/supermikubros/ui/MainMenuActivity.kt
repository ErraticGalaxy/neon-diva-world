package com.erraticgalaxy.supermikubros.ui

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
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
import com.erraticgalaxy.supermikubros.graphics.LevelTheme
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.graphics.SpritePose
import com.erraticgalaxy.supermikubros.model.PlayableCharacter
import com.erraticgalaxy.supermikubros.updater.GitHubUpdater
import com.erraticgalaxy.supermikubros.updater.UpdateCheckResult
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Fancy 16-bit Mario-Meets-Miku Arcade Start Screen!
 * Features a live scrolling pixel world backdrop, custom bolted Mario-style Title Plaque with
 * Bungee display typography, a Holographic Grass-Stage Diva Showcase, and genuine Mario-Brick & ?-Block buttons!
 */
class MainMenuActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private lateinit var shop: com.erraticgalaxy.supermikubros.data.ShopManager
    private lateinit var bgGameView: GameSurfaceView
    private lateinit var scrimView: View
    private lateinit var concertBackdrop: ConcertBackdropView
    private lateinit var logoBanner: NeonDivaLogoView
    private lateinit var heroStageView: DivaStagePreviewView
    private lateinit var heroCard: LinearLayout
    private lateinit var heroNameText: TextView
    private lateinit var heroAbilityBadge: TextView
    private lateinit var highScoreBadge: TextView
    private lateinit var divaPointsBadge: TextView
    private lateinit var worldsClearedBadge: TextView
    private lateinit var updateBannerBtn: Button
    private lateinit var muteMusicBtn: Button
    private var bannerAdView: com.google.android.gms.ads.AdView? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)
        shop = com.erraticgalaxy.supermikubros.data.ShopManager(this)
        RetroUi.syncAudioSettings(this)

        val root = FrameLayout(this).apply {
            setBackgroundColor(RetroUi.BG_DARK)
        }

        // 1. Live attract-mode pixel world scrolling behind the menu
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

        // Rich themed twilight vignette scrim so the bolted title sign & brick buttons pop dramatically
        scrimView = View(this).apply {
            background = RetroUi.menuScrimBg()
        }
        root.addView(
            scrimView,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        // 1b. Matching Concert Stage Spotlights, Twinkling Starfield & Equalizer (matches Splash Screen!)
        concertBackdrop = ConcertBackdropView(this)
        root.addView(
            concertBackdrop,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        // 2. Main Arcade Foreground Container
        val mainCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(RetroUi.dp(context, 18f), RetroUi.dp(context, 8f), RetroUi.dp(context, 18f), RetroUi.dp(context, 8f))
        }

        // Top Fancy Bolted Arcade Title Sign (NEON DIVA WORLD) + Quick Mute Music Button side-by-side!
        val topHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, RetroUi.dp(context, 84f)).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        logoBanner = NeonDivaLogoView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                marginEnd = RetroUi.dp(context, 10f)
            }
        }
        topHeader.addView(logoBanner)

        muteMusicBtn = RetroUi.brickButton(this, "🔊 MUSIC", BlockStyle.MARIO_BRICK_TEAL, textSizeSp = 11f) {
            settings.musicMuted = !settings.musicMuted
            RetroUi.syncAudioSettings(this)
            refreshMuteMusicButton()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        topHeader.addView(muteMusicBtn)
        mainCol.addView(topHeader)

        // Two-Column Arcade Body: Left = Bolted Concert Stage Showcase, Right = Brick & ?-Block Menu Stack
        val bodyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        // --- LEFT COLUMN: Bolted Concert Stage Diva Spotlight ---
        heroCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = RetroUi.panelBackground(context, Color.parseColor("#E8131B3A"), RetroUi.MIKU_TEAL)
            setPadding(RetroUi.dp(context, 14f), RetroUi.dp(context, 10f), RetroUi.dp(context, 14f), RetroUi.dp(context, 10f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.94f).apply {
                marginEnd = RetroUi.dp(context, 14f)
            }
        }

        val statStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        highScoreBadge = RetroUi.pillBadge(this, "★ 000000", RetroUi.GOLD, 9f).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = RetroUi.dp(context, 4f)
            }
        }
        divaPointsBadge = RetroUi.pillBadge(this, "💎 0 DP", RetroUi.MIKU_PINK, 9f).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = RetroUi.dp(context, 4f)
            }
        }
        worldsClearedBadge = RetroUi.pillBadge(this, "🗺 0/8", RetroUi.MIKU_TEAL, 9f)
        statStrip.addView(highScoreBadge)
        statStrip.addView(divaPointsBadge)
        statStrip.addView(worldsClearedBadge)
        heroCard.addView(statStrip)

        // Live Animated Diva standing on a mini pixel grass-brick pedestal with stage spotlight!
        heroStageView = DivaStagePreviewView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            setOnClickListener {
                startActivity(Intent(this@MainMenuActivity, CharacterSelectActivity::class.java))
            }
        }
        heroCard.addView(heroStageView)

        heroNameText = RetroUi.retroTitle(this, "HATSUNE MIKU", 15f, RetroUi.MIKU_TEAL).apply {
            gravity = Gravity.CENTER
        }
        heroCard.addView(heroNameText)

        heroAbilityBadge = RetroUi.pillBadge(this, "★ RESONANT LEEK", RetroUi.MIKU_PINK, 9.5f).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = RetroUi.dp(context, 3f)
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        heroCard.addView(heroAbilityBadge)

        heroCard.addView(
            RetroUi.brickButton(
                this,
                "⇄ SWAP DIVA",
                BlockStyle.MARIO_BRICK_TEAL,
                textSizeSp = 11f
            ) {
                startActivity(Intent(this, CharacterSelectActivity::class.java))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            }
        )
        bodyRow.addView(heroCard)

        // --- RIGHT COLUMN: Authentic 16-bit Mario Brick & ?-Block Menu Stack ---
        val menuCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.26f)
        }

        // Pulsing Warp-Pipe Emerald Update Alert Banner
        updateBannerBtn = RetroUi.brickButton(
            context = this,
            label = "⬇ UPDATE AVAILABLE — TAP TO INSTALL",
            style = BlockStyle.PIPE_EMERALD,
            textSizeSp = 11f
        ) {
            val rel = GitHubUpdater.cachedAvailableUpdate
            if (rel != null) {
                RetroUi.showUpdateDialog(this, rel, BuildConfig.VERSION_NAME)
            }
        }.apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 8f)
            }
        }
        menuCol.addView(updateBannerBtn)

        // Primary 2-up Adventure Row: GOLDEN ?-BLOCK (NEW GAME) + EMERALD PIPE (LOAD GAME)
        val adventureRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 8f)
            }
        }
        adventureRow.addView(
            RetroUi.brickButton(
                context = this,
                label = "▶ NEW GAME",
                style = BlockStyle.QUESTION_GOLD,
                textSizeSp = 13.5f
            ) {
                startActivity(Intent(this, SaveSlotsActivity::class.java).apply {
                    putExtra(SaveSlotsActivity.EXTRA_MODE, SaveSlotsActivity.MODE_NEW)
                })
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = RetroUi.dp(context, 8f)
                }
            }
        )
        adventureRow.addView(
            RetroUi.brickButton(
                context = this,
                label = "💾 LOAD GAME",
                style = BlockStyle.PIPE_EMERALD,
                textSizeSp = 13.5f
            ) {
                startActivity(Intent(this, SaveSlotsActivity::class.java).apply {
                    putExtra(SaveSlotsActivity.EXTRA_MODE, SaveSlotsActivity.MODE_LOAD)
                })
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        menuCol.addView(adventureRow)

        // Secondary 3-up Multi-Game & Creative Hub Row: ARCADE + DIVA STUDIO + SHOP!
        val hubRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 7f)
            }
        }
        hubRow.addView(
            RetroUi.brickButton(
                this,
                "🎮 ARCADE",
                BlockStyle.MARIO_BRICK_TEAL,
                textSizeSp = 11f
            ) {
                startActivity(Intent(this, MiniGamesActivity::class.java))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = RetroUi.dp(context, 6f)
                }
            }
        )
        hubRow.addView(
            RetroUi.brickButton(
                this,
                "🎨 STUDIO",
                BlockStyle.MARIO_BRICK_PINK,
                textSizeSp = 11f
            ) {
                startActivity(Intent(this, DivaDrawingActivity::class.java))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = RetroUi.dp(context, 6f)
                }
            }
        )
        hubRow.addView(
            RetroUi.brickButton(
                this,
                "🛍 SHOP",
                BlockStyle.QUESTION_GOLD,
                textSizeSp = 11f
            ) {
                startActivity(Intent(this, DivaShopActivity::class.java))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        menuCol.addView(hubRow)

        // Third 3-up Row: 8 Divas + 8 Worlds + Settings
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        bottomRow.addView(
            RetroUi.brickButton(
                this,
                "★ 8 DIVAS",
                BlockStyle.MARIO_BRICK_PINK,
                textSizeSp = 10.5f
            ) {
                startActivity(Intent(this, CharacterSelectActivity::class.java))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = RetroUi.dp(context, 6f)
                }
            }
        )
        bottomRow.addView(
            RetroUi.brickButton(
                this,
                "🗺 WORLDS",
                BlockStyle.MARIO_BRICK_CLASSIC,
                textSizeSp = 10.5f
            ) {
                startActivity(Intent(this, WorldSelectActivity::class.java))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = RetroUi.dp(context, 6f)
                }
            }
        )
        bottomRow.addView(
            RetroUi.brickButton(
                this,
                "⚙ SETTINGS",
                BlockStyle.CASTLE_STONE,
                textSizeSp = 10.5f
            ) {
                startActivity(Intent(this, SettingsActivity::class.java))
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        menuCol.addView(bottomRow)

        val footer = RetroUi.retroBody(
            this,
            "v${BuildConfig.VERSION_NAME}  •  PLATFORMER • ARCADE • DIVA STUDIO PRO",
            9.5f,
            Color.parseColor("#CBD5E1")
        ).apply {
            gravity = Gravity.CENTER
        }
        menuCol.addView(footer)

        com.erraticgalaxy.supermikubros.ads.AdManager.createBannerAdView(this)?.let { adView ->
            bannerAdView = adView
            val bannerWrap = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = RetroUi.dp(context, 4f)
                }
            }
            bannerWrap.addView(adView)
            menuCol.addView(bannerWrap)
        }

        bodyRow.addView(menuCol)
        mainCol.addView(bodyRow)

        root.addView(
            mainCol,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        setContentView(root)
        RetroUi.applyImmersiveFullscreen(this)
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        RetroUi.syncAudioSettings(this)
        com.erraticgalaxy.supermikubros.ads.AdManager.preloadRewarded(this)
        com.erraticgalaxy.supermikubros.ads.AdManager.preloadInterstitial(this)
        bannerAdView?.visibility = if (shop.adsRemoved) View.GONE else View.VISIBLE
        if (!shop.adsRemoved) {
            try { bannerAdView?.resume() } catch (_: Throwable) {}
        }
        ChiptuneEngine.setPaused(false)
        ChiptuneEngine.playMusic(MusicTrack.TITLE)

        scrimView.background = RetroUi.menuScrimBg()
        val chosen = settings.selectedCharacter
        val gfx = settings.graphicsQuality
        bgGameView.updateEngine { it.character = chosen }
        bgGameView.paused = false
        concertBackdrop.quality = gfx
        concertBackdrop.active = true
        concertBackdrop.postInvalidateDelayed(gfx.menuFrameDelayMs)
        logoBanner.frameDelayMs = gfx.menuFrameDelayMs
        logoBanner.active = true
        logoBanner.postInvalidateDelayed(gfx.menuFrameDelayMs)
        heroStageView.character = chosen
        heroStageView.frameDelayMs = gfx.menuFrameDelayMs
        heroStageView.active = true
        heroStageView.postInvalidateDelayed(gfx.menuFrameDelayMs)
        heroCard.background = RetroUi.panelBackground(this, Color.parseColor("#E8131B3A"), chosen.hairColor)
        heroNameText.text = chosen.displayName.uppercase()
        heroNameText.setTextColor(chosen.hairColor)
        heroAbilityBadge.text = "★ ${chosen.abilityName.uppercase()}"

        highScoreBadge.text = "★ ${String.format("%06d", settings.highScore)}"
        divaPointsBadge.text = "💎 ${shop.balance} DP"
        val clearedCount = (0 until LevelLibrary.LEVEL_COUNT).count { settings.isLevelCleared(it) }
        worldsClearedBadge.text = "🗺 $clearedCount/${LevelLibrary.LEVEL_COUNT}"
        refreshMuteMusicButton()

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

    private fun refreshMuteMusicButton() {
        val isMuted = settings.muted || settings.musicMuted
        muteMusicBtn.text = if (isMuted) "🔇 MUTED" else "🔊 MUSIC"
        muteMusicBtn.background = PixelBlockDrawable(
            if (isMuted) BlockStyle.DANGER_CRIMSON else BlockStyle.MARIO_BRICK_TEAL,
            resources.displayMetrics.density
        )
    }

    private fun refreshUpdateBanner() {
        val rel = GitHubUpdater.cachedAvailableUpdate
        if (rel != null) {
            updateBannerBtn.text = "⬇ UPDATE v${rel.versionName} — TAP TO INSTALL"
            updateBannerBtn.visibility = View.VISIBLE
        } else {
            updateBannerBtn.visibility = View.GONE
        }
    }

    override fun onPause() {
        super.onPause()
        try { bannerAdView?.pause() } catch (_: Throwable) {}
        bgGameView.paused = true
        concertBackdrop.active = false
        logoBanner.active = false
        heroStageView.active = false
        ChiptuneEngine.setPaused(true)
    }

    override fun onDestroy() {
        try { bannerAdView?.destroy() } catch (_: Throwable) {}
        bannerAdView = null
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) RetroUi.applyImmersiveFullscreen(this)
    }

    /**
     * Sweeping Concert Stage Spotlight Cones, Twinkling Neon Starfield, and Ambient Equalizer
     * matching the upgraded Neon Diva World Splash Screen!
     */
    private class ConcertBackdropView(context: Context) : View(context) {
        var active = true
        var quality = com.erraticgalaxy.supermikubros.data.GraphicsQuality.REGULAR
        private val startMs = System.currentTimeMillis()
        private val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val beamPath = android.graphics.Path()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (quality == com.erraticgalaxy.supermikubros.data.GraphicsQuality.LOW) return
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val elapsed = (System.currentTimeMillis() - startMs) / 1000f
            val cx = w * 0.5f
            val sway = sin(elapsed * 1.7f) * w * 0.14f
            val beamAlpha = if (quality == com.erraticgalaxy.supermikubros.data.GraphicsQuality.ULTRA_4K) 38 else 24

            // Sweeping Concert Spotlight Cones (identical aesthetic to Splash Screen)
            drawBeam(canvas, w * 0.14f, 0f, cx - w * 0.10f + sway, h, w * 0.15f, Color.argb(beamAlpha, 57, 197, 187))
            drawBeam(canvas, w * 0.86f, 0f, cx + w * 0.10f - sway, h, w * 0.15f, Color.argb(beamAlpha, 255, 77, 141))
            if (quality.enableGlowAndSpotlights) {
                drawBeam(canvas, cx, 0f, cx, h, w * 0.16f, Color.argb(beamAlpha - 6, 255, 213, 79))
            }

            // Twinkling 16-bit Pixel Stars
            val starCount = if (quality.enableGlowAndSpotlights) 24 else 12
            for (i in 0 until starCount) {
                val sx = ((i * 197 + 43) % 100) / 100f * w
                val sy = ((i * 131 + 29) % 72) / 100f * h
                val twinkle = (0.35f + 0.65f * abs(sin(elapsed * 2.9 + i))).toFloat()
                paint.color = when (i % 3) {
                    0 -> RetroUi.MIKU_CYAN
                    1 -> RetroUi.GOLD
                    else -> Color.WHITE
                }
                paint.alpha = (twinkle * 165).toInt()
                val sz = if (i % 4 == 0) 3.8f * density else 2.4f * density
                canvas.drawRect(sx, sy, sx + sz, sy + sz, paint)
            }
            paint.alpha = 255

            // Ambient bottom spectrum bars
            val eqCount = 24
            val eqStep = w / eqCount
            for (i in 0 until eqCount) {
                val wave = abs(sin(elapsed * 5.2 + i * 0.52)).toFloat()
                val bh = h * (0.025f + wave * 0.085f)
                paint.color = when (i % 3) {
                    0 -> Color.argb(40, 57, 197, 187)
                    1 -> Color.argb(40, 255, 77, 141)
                    else -> Color.argb(36, 167, 139, 250)
                }
                canvas.drawRect(i * eqStep + 3f, h - bh, (i + 1) * eqStep - 3f, h, paint)
            }

            if (active && isAttachedToWindow) postInvalidateDelayed(quality.menuFrameDelayMs)
        }

        private fun drawBeam(canvas: Canvas, topX: Float, topY: Float, botX: Float, botY: Float, halfSpread: Float, color: Int) {
            beamPath.reset()
            beamPath.moveTo(topX - halfSpread * 0.18f, topY)
            beamPath.lineTo(topX + halfSpread * 0.18f, topY)
            beamPath.lineTo(botX + halfSpread, botY)
            beamPath.lineTo(botX - halfSpread, botY)
            beamPath.close()
            paint.color = color
            canvas.drawPath(beamPath, paint)
        }
    }

    /**
     * Bolted Arcade Title Plaque for NEON DIVA WORLD — matches the Splash Screen plaque seamlessly!
     */
    private class NeonDivaLogoView(context: Context) : View(context) {
        var active = true
        var frameDelayMs = 33L
        private val startMs = System.currentTimeMillis()
        private val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        private val plaque = BoltedPlaqueDrawable(accentColor = RetroUi.MIKU_TEAL, density = density)
        private val displayFont = RetroUi.fontDisplay(context)
        private val pixelFont = RetroUi.fontUiBold(context)

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val textFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = displayFont
            textAlign = Paint.Align.CENTER
        }
        private val textStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = displayFont
            textAlign = Paint.Align.CENTER
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
        private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = pixelFont
            textAlign = Paint.Align.CENTER
        }
        private val coinDst = RectF()
        private var cachedH = -1
        private var neonShader: LinearGradient? = null
        private var divaShader: LinearGradient? = null
        private var worldShader: LinearGradient? = null

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val t = (System.currentTimeMillis() - startMs) / 1000f
            val cx = w * 0.5f
            val bob = (sin(t * 3.0) * 2.0).toFloat()

            val signW = w
            val signLeft = 0f
            val signRight = w
            val signTop = 2f
            val signBottom = h - 2f

            plaque.setBounds(signLeft.toInt(), signTop.toInt(), signRight.toInt(), signBottom.toInt())
            plaque.draw(canvas)

            // Animated diagonal metallic shimmer sweep across plaque
            val glintX = signLeft + ((t * 0.35f) % 1.6f - 0.3f) * signW
            canvas.save()
            canvas.clipRect(signLeft + 6f * density, signTop + 6f * density, signRight - 6f * density, signBottom - 6f * density)
            paint.color = Color.argb(24, 255, 255, 255)
            canvas.drawRect(glintX, signTop, glintX + signW * 0.08f, signBottom, paint)
            canvas.restore()

            // Spinning Pixel Coins cleanly inside the plaque flanking the title!
            val coinFrame = (t * 7f).toInt() % 4
            val coinBmp = PixelArtSprites.getTile("COIN", LevelTheme.MELODY_MEADOW, coinFrame)
            val coinSz = h * 0.42f
            val coinY = h * 0.48f - coinSz * 0.5f + (sin(t * 4.2) * 3.0f).toFloat()
            val coinPad = 18f * density
            coinDst.set(signLeft + coinPad, coinY, signLeft + coinPad + coinSz, coinY + coinSz)
            PixelArtSprites.drawScaled(canvas, coinBmp, coinDst)
            coinDst.set(signRight - coinPad - coinSz, coinY, signRight - coinPad, coinY + coinSz)
            PixelArtSprites.drawScaled(canvas, coinBmp, coinDst)

            // Crisp 3D Outlined Title: "NEON " (Cyan) + "DIVA " (Pink) + "WORLD" (Gold)
            val mainSize = min(h * 0.44f, signW * 0.082f)
            val mainY = signTop + h * 0.56f + bob

            if (cachedH != height || neonShader == null) {
                cachedH = height
                neonShader = LinearGradient(0f, mainY - mainSize * 0.85f, 0f, mainY, Color.parseColor("#E0FFFD"), Color.parseColor("#24B8AE"), Shader.TileMode.CLAMP)
                divaShader = LinearGradient(0f, mainY - mainSize * 0.85f, 0f, mainY, Color.parseColor("#FFC2DC"), Color.parseColor("#FF2E7A"), Shader.TileMode.CLAMP)
                worldShader = LinearGradient(0f, mainY - mainSize * 0.85f, 0f, mainY, Color.parseColor("#FFF9C4"), Color.parseColor("#FFB300"), Shader.TileMode.CLAMP)
            }

            textFill.textSize = mainSize
            val w1 = textFill.measureText("NEON ")
            val w2 = textFill.measureText("DIVA ")
            val w3 = textFill.measureText("WORLD")
            val totalW = w1 + w2 + w3
            val startX = cx - totalW * 0.5f

            drawWord(canvas, "NEON ", startX + w1 * 0.5f, mainY, mainSize, neonShader!!, Color.parseColor("#0A2D36"))
            drawWord(canvas, "DIVA ", startX + w1 + w2 * 0.5f, mainY, mainSize, divaShader!!, Color.parseColor("#4A0823"))
            drawWord(canvas, "WORLD", startX + w1 + w2 + w3 * 0.5f, mainY, mainSize, worldShader!!, Color.parseColor("#4A2500"))

            subPaint.textSize = (h * 0.13f).coerceIn(10f, 18f)
            subPaint.color = RetroUi.GOLD
            canvas.drawText("★ MULTI-GAME ARCADE • 8 WORLDS • DIVA STUDIO PRO ★", cx, signBottom - 11f * density, subPaint)

            if (active && isAttachedToWindow) postInvalidateDelayed(frameDelayMs)
        }

        private fun drawWord(
            canvas: Canvas,
            text: String,
            cx: Float,
            baselineY: Float,
            size: Float,
            shader: LinearGradient,
            extrudeCol: Int
        ) {
            textStroke.textSize = size
            textStroke.strokeWidth = (size * 0.16f).coerceAtLeast(5f)
            textFill.textSize = size

            textStroke.color = Color.parseColor("#080A14")
            canvas.drawText(text, cx + 3.5f, baselineY + 4.5f, textStroke)
            textFill.shader = null
            textFill.color = extrudeCol
            canvas.drawText(text, cx + 2.5f, baselineY + 3.5f, textFill)

            textStroke.color = Color.parseColor("#0B0D1D")
            canvas.drawText(text, cx, baselineY, textStroke)
            textFill.shader = shader
            canvas.drawText(text, cx, baselineY, textFill)
            textFill.shader = null
        }
    }

    /**
     * Animated Concert Stage Pedestal matching the Splash Screen grass & ?-block floor,
     * showing your equipped Diva bouncing beneath a glowing holographic spotlight beam!
     */
    private class DivaStagePreviewView(context: Context) : View(context) {
        var character: PlayableCharacter = PlayableCharacter.MIKU
        var active: Boolean = true
        var frameDelayMs: Long = 33L
        private val startMs = System.currentTimeMillis()
        private val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val beamPath = android.graphics.Path()
        private val dst = RectF()
        private val tileDst = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val t = (System.currentTimeMillis() - startMs) / 1000f
            val animFrame = (t * 8f).toInt()
            val cx = w * 0.5f
            val blockSz = (h * 0.19f).coerceIn(24f * density, 40f * density)
            val floorY = (h - blockSz).coerceAtLeast(h * 0.72f)

            // Angled Holographic Concert Spotlight Cone matching Splash Screen!
            beamPath.reset()
            beamPath.moveTo(cx - w * 0.12f, 0f)
            beamPath.lineTo(cx + w * 0.12f, 0f)
            beamPath.lineTo(cx + w * 0.44f, floorY)
            beamPath.lineTo(cx - w * 0.44f, floorY)
            beamPath.close()
            paint.color = Color.argb(46, Color.red(character.hairColor), Color.green(character.hairColor), Color.blue(character.hairColor))
            canvas.drawPath(beamPath, paint)

            // Animated mini equalizer columns behind Diva
            val eqCount = 10
            val eqW = w * 0.84f
            val step = eqW / eqCount
            for (i in 0 until eqCount) {
                val wave = abs(sin(t * 5.6 + i * 0.75)).toFloat()
                val bh = floorY * (0.12f + wave * 0.42f)
                val bx = cx - eqW * 0.5f + i * step
                paint.color = if (i % 2 == 0) {
                    Color.argb(62, Color.red(character.hairColor), Color.green(character.hairColor), Color.blue(character.hairColor))
                } else {
                    Color.argb(46, 255, 77, 141)
                }
                canvas.drawRect(bx, floorY - bh, bx + step * 0.65f, floorY, paint)
            }

            // Authentic 16-bit Melody Meadow Grass & Golden ?-Block Concert Stage Floor!
            val grassTile = PixelArtSprites.getTile("GROUND", LevelTheme.MELODY_MEADOW, animFrame)
            val qTile = PixelArtSprites.getTile("QBLOCK", LevelTheme.MELODY_MEADOW, animFrame)
            val blocks = (w / blockSz).toInt().coerceAtLeast(5)
            val startX = cx - (blocks * blockSz) * 0.5f
            for (i in 0 until blocks) {
                tileDst.set(startX + i * blockSz, floorY, startX + (i + 1) * blockSz + 0.5f, floorY + blockSz)
                PixelArtSprites.drawScaled(canvas, if (i == blocks / 2) qTile else grassTile, tileDst)
            }

            // Glowing Concert Halo Ring under Diva's feet!
            paint.color = character.hairColor
            paint.alpha = 90
            canvas.drawOval(cx - w * 0.28f, floorY - 6f * density, cx + w * 0.28f, floorY + 6f * density, paint)
            paint.alpha = 255

            // Crisp Animated Diva sprite bouncing on the pixel stage!
            val spriteH = floorY * 0.82f
            val spriteW = spriteH * (16f / 22f)
            val bounce = abs(sin(t * 4.8)).toFloat() * floorY * 0.12f
            val pose = when (((t * 4.8).toInt()) % 4) {
                0 -> SpritePose.IDLE
                1 -> SpritePose.WALK1
                2 -> SpritePose.WALK2
                else -> SpritePose.JUMP
            }
            val bmp = PixelArtSprites.getCharacterSprite(character, pose, facingRight = true, firePower = false)
            dst.set(cx - spriteW * 0.5f, floorY - spriteH - bounce, cx + spriteW * 0.5f, floorY - bounce)
            PixelArtSprites.drawScaled(canvas, bmp, dst)

            if (active && isAttachedToWindow) postInvalidateDelayed(frameDelayMs)
        }
    }
}
