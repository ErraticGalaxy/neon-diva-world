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
    private lateinit var logoBanner: SuperMikuLogoView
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

        // 2. Main Arcade Foreground Container
        val mainCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(RetroUi.dp(context, 18f), RetroUi.dp(context, 8f), RetroUi.dp(context, 18f), RetroUi.dp(context, 8f))
        }

        // Top Fancy Bolted Mario-Style Arcade Title Sign + Quick Mute Music Button!
        val topHeader = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, RetroUi.dp(context, 88f)).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        logoBanner = SuperMikuLogoView(this).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        topHeader.addView(logoBanner)

        muteMusicBtn = RetroUi.brickButton(this, "🔊 MUSIC", BlockStyle.MARIO_BRICK_TEAL, textSizeSp = 9.5f) {
            settings.musicMuted = !settings.musicMuted
            RetroUi.syncAudioSettings(this)
            refreshMuteMusicButton()
        }.apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply {
                topMargin = RetroUi.dp(context, 4f)
            }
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
        bgGameView.updateEngine { it.character = chosen }
        bgGameView.paused = false
        logoBanner.active = true
        logoBanner.postInvalidateDelayed(33L)
        heroStageView.character = chosen
        heroStageView.active = true
        heroStageView.postInvalidateDelayed(33L)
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
     * Fancy Mario-Style Bolted Arcade Title Plaque featuring Bungee 3D outlined typography,
     * sweeping gloss glint, corner rivets, spinning pixel coins, and floating music notes!
     */
    private class SuperMikuLogoView(context: Context) : View(context) {
        var active = true
        private val startMs = System.currentTimeMillis()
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
        private val rect = RectF()
        private val coinDst = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val t = (System.currentTimeMillis() - startMs) / 1000f
            val cx = w * 0.5f
            val bob = (sin(t * 3.0) * 2.5).toFloat()

            // Bolted Arcade Plaque Frame (classic Super Mario Bros. title sign silhouette!)
            val signW = min(w * 0.80f, h * 6.8f)
            val signLeft = cx - signW * 0.5f
            val signRight = cx + signW * 0.5f
            val signTop = 4f
            val signBottom = h - 4f

            // Outer black pixel border + gold bevel + deep synth-plum brick interior
            paint.color = Color.parseColor("#080914")
            rect.set(signLeft - 4f, signTop - 2f, signRight + 4f, signBottom + 4f)
            canvas.drawRoundRect(rect, 18f, 18f, paint)

            paint.shader = LinearGradient(signLeft, signTop, signRight, signBottom, RetroUi.MIKU_TEAL, RetroUi.MIKU_PINK, Shader.TileMode.CLAMP)
            rect.set(signLeft, signTop, signRight, signBottom)
            canvas.drawRoundRect(rect, 15f, 15f, paint)
            paint.shader = null

            paint.shader = LinearGradient(0f, signTop + 5f, 0f, signBottom - 5f, Color.parseColor("#2A164B"), Color.parseColor("#111738"), Shader.TileMode.CLAMP)
            rect.set(signLeft + 5f, signTop + 5f, signRight - 5f, signBottom - 5f)
            canvas.drawRoundRect(rect, 11f, 11f, paint)
            paint.shader = null

            // Animated diagonal light-glint shimmer sweeping across the title plaque!
            val glintX = signLeft + ((t * 0.35f) % 1.6f - 0.3f) * signW
            canvas.save()
            canvas.clipRect(signLeft + 5f, signTop + 5f, signRight - 5f, signBottom - 5f)
            paint.color = Color.argb(26, 255, 255, 255)
            canvas.drawRect(glintX, signTop, glintX + signW * 0.08f, signBottom, paint)
            canvas.restore()

            // 4 Golden Mario-sign corner rivets
            val rv = 9f
            val bi = 13f
            drawCornerBolt(canvas, signLeft + bi, signTop + bi, rv)
            drawCornerBolt(canvas, signRight - bi - rv, signTop + bi, rv)
            drawCornerBolt(canvas, signLeft + bi, signBottom - bi - rv, rv)
            drawCornerBolt(canvas, signRight - bi - rv, signBottom - bi - rv, rv)

            // Spinning Pixel Music-Note Coins flanking the plaque!
            val coinFrame = (t * 6f).toInt() % 4
            val coinBmp = PixelArtSprites.getTile("COIN", LevelTheme.MELODY_MEADOW, coinFrame)
            val coinSz = h * 0.44f
            val coinY = h * 0.5f - coinSz * 0.5f + (sin(t * 4.2) * 5f).toFloat()
            if (signLeft > coinSz + 10f) {
                coinDst.set(signLeft - coinSz - 12f, coinY, signLeft - 12f, coinY + coinSz)
                PixelArtSprites.drawScaled(canvas, coinBmp, coinDst)
                coinDst.set(signRight + 12f, coinY, signRight + 12f + coinSz, coinY + coinSz)
                PixelArtSprites.drawScaled(canvas, coinBmp, coinDst)
            }

            // Stacked Chunky 3D Outlined Title: "SUPER" (gold) + "MIKU GIRLS" (teal + pink!)
            val superSize = min(h * 0.28f, signW * 0.075f)
            val mainSize = min(h * 0.50f, signW * 0.115f)

            val superY = signTop + h * 0.31f + bob * 0.6f
            drawOutlinedArcadeWord(
                canvas, "★ SUPER ★", cx, superY, superSize,
                Color.parseColor("#FFF59D"), Color.parseColor("#FFA000"), Color.parseColor("#4A1400")
            )

            // Measure "MIKU " and "GIRLS" to color them distinctly side-by-side!
            val mainY = signTop + h * 0.77f + bob
            textFill.textSize = mainSize
            val mikuW = textFill.measureText("MIKU ")
            val girlsW = textFill.measureText("GIRLS")
            val totalW = mikuW + girlsW
            val mikuCx = cx - totalW * 0.5f + mikuW * 0.5f
            val girlsCx = cx + totalW * 0.5f - girlsW * 0.5f

            drawOutlinedArcadeWord(
                canvas, "MIKU ", mikuCx, mainY, mainSize,
                Color.parseColor("#D8FFFD"), Color.parseColor("#24B8AE"), Color.parseColor("#0A2D36")
            )
            drawOutlinedArcadeWord(
                canvas, "GIRLS", girlsCx, mainY, mainSize,
                Color.parseColor("#FFB3D1"), Color.parseColor("#FF2E7A"), Color.parseColor("#4A0823")
            )

            // Crisp micro tagline at bottom edge
            subPaint.textSize = (h * 0.135f).coerceIn(13f, 22f)
            subPaint.color = RetroUi.GOLD
            canvas.drawText("16-BIT SYNTH PLATFORMER • 8 PLAYABLE DIVAS", cx, signBottom - 8f, subPaint)

            if (active && isAttachedToWindow) postInvalidateDelayed(40L)
        }

        private fun drawOutlinedArcadeWord(
            canvas: Canvas,
            text: String,
            cx: Float,
            baselineY: Float,
            size: Float,
            topCol: Int,
            botCol: Int,
            extrudeCol: Int
        ) {
            textStroke.textSize = size
            textStroke.strokeWidth = (size * 0.16f).coerceAtLeast(5f)
            textFill.textSize = size

            // Deep 3D extrusion shadow
            textStroke.color = Color.parseColor("#080A14")
            canvas.drawText(text, cx + 4f, baselineY + 5f, textStroke)
            textFill.shader = null
            textFill.color = extrudeCol
            canvas.drawText(text, cx + 3f, baselineY + 4f, textFill)

            // Crisp thick outline + vertical gradient face
            textStroke.color = Color.parseColor("#0B0D1D")
            canvas.drawText(text, cx, baselineY, textStroke)
            textFill.shader = LinearGradient(0f, baselineY - size * 0.85f, 0f, baselineY, topCol, botCol, Shader.TileMode.CLAMP)
            canvas.drawText(text, cx, baselineY, textFill)
            textFill.shader = null
        }

        private fun drawCornerBolt(canvas: Canvas, x: Float, y: Float, sz: Float) {
            paint.color = Color.parseColor("#542400")
            canvas.drawRect(x + 1.5f, y + 1.5f, x + sz + 1.5f, y + sz + 1.5f, paint)
            paint.color = RetroUi.GOLD
            canvas.drawRect(x, y, x + sz, y + sz, paint)
            paint.color = Color.WHITE
            canvas.drawRect(x, y, x + sz * 0.45f, y + sz * 0.45f, paint)
        }
    }

    /**
     * Animated Concert Stage Pedestal showing your equipped Diva bouncing on a 16-bit pixel turf floor
     * beneath a glowing holographic stage spotlight beam!
     */
    private class DivaStagePreviewView(context: Context) : View(context) {
        var character: PlayableCharacter = PlayableCharacter.MIKU
        var active: Boolean = true
        private val startMs = System.currentTimeMillis()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val dst = RectF()
        private val tileDst = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val t = (System.currentTimeMillis() - startMs) / 1000f
            val cx = w * 0.5f
            val floorY = h * 0.80f

            // Holographic concert spotlight cone from top
            paint.shader = LinearGradient(
                cx, 0f, cx, floorY,
                Color.argb(65, Color.red(character.hairColor), Color.green(character.hairColor), Color.blue(character.hairColor)),
                Color.argb(8, Color.red(character.hairColor), Color.green(character.hairColor), Color.blue(character.hairColor)),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(cx - w * 0.36f, 0f, cx + w * 0.36f, floorY, paint)
            paint.shader = null

            // Animated mini equalizer columns behind Diva
            val eqCount = 9
            val eqW = w * 0.78f
            val step = eqW / eqCount
            for (i in 0 until eqCount) {
                val wave = abs(sin(t * 5.2 + i * 0.8)).toFloat()
                val bh = h * (0.12f + wave * 0.36f)
                val bx = cx - eqW * 0.5f + i * step
                paint.color = Color.argb(58, Color.red(character.hairColor), Color.green(character.hairColor), Color.blue(character.hairColor))
                canvas.drawRect(bx, floorY - bh, bx + step * 0.65f, floorY, paint)
            }

            // Miniature 16-bit Melody Meadow grass-brick stage pedestal under Diva!
            val groundTile = PixelArtSprites.getTile("GROUND", LevelTheme.MELODY_MEADOW)
            val blockSz = (h - floorY).coerceIn(18f, 38f)
            val blocks = 4
            val startX = cx - (blocks * blockSz) * 0.5f
            for (i in 0 until blocks) {
                tileDst.set(startX + i * blockSz, floorY, startX + (i + 1) * blockSz + 0.5f, floorY + blockSz)
                PixelArtSprites.drawScaled(canvas, groundTile, tileDst)
            }

            // Crisp Animated Diva sprite bouncing on the pixel stage!
            val spriteH = h * 0.68f
            val spriteW = spriteH * (16f / 22f)
            val bounce = abs(sin(t * 4.6)).toFloat() * h * 0.09f
            val pose = when (((t * 4.6).toInt()) % 4) {
                0 -> SpritePose.IDLE
                1 -> SpritePose.WALK1
                2 -> SpritePose.WALK2
                else -> SpritePose.JUMP
            }
            val bmp = PixelArtSprites.getCharacterSprite(character, pose, facingRight = true, firePower = false)
            dst.set(cx - spriteW * 0.5f, floorY - spriteH - bounce, cx + spriteW * 0.5f, floorY - bounce)
            PixelArtSprites.drawScaled(canvas, bmp, dst)

            if (active && isAttachedToWindow) postInvalidateDelayed(40L)
        }
    }
}
