package com.erraticgalaxy.supermikubros.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.BuildConfig
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.MusicTrack
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.game.GameEngine
import com.erraticgalaxy.supermikubros.game.GameSurfaceView
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.graphics.SpritePose
import com.erraticgalaxy.supermikubros.updater.GitHubUpdater
import com.erraticgalaxy.supermikubros.updater.UpdateCheckResult

/**
 * Living 16-bit Start Screen!
 * Runs a live playable pixel world in attract-mode behind the menu with your selected character,
 * plus Start Game, World Select, Character Select, Settings, and GitHub Auto-Update alerts.
 */
class MainMenuActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private lateinit var bgGameView: GameSurfaceView
    private lateinit var charBadgeText: TextView
    private lateinit var charPreviewImg: ImageView
    private lateinit var highScoreText: TextView
    private lateinit var updateBannerBtn: Button

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)
        RetroUi.syncAudioSettings(this)

        val root = FrameLayout(this).apply {
            setBackgroundColor(RetroUi.BG_DARK)
        }

        // 1. Live attract-mode pixel world backdrop!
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

        // Subtle dark scrim so menu buttons pop crisply over the live background
        val scrim = View(this).apply {
            setBackgroundColor(Color.parseColor("#660A0E22"))
        }
        root.addView(
            scrim,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        // 2. Main Menu Foreground Overlay (responsive for both phones & tablets)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(RetroUi.dp(context, 24f), RetroUi.dp(context, 14f), RetroUi.dp(context, 24f), RetroUi.dp(context, 14f))
        }

        // Top HUD Strip: High Score + Selected Character Pill + Version
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        highScoreText = RetroUi.retroBody(this, "HIGH SCORE: 000000", 13f, RetroUi.GOLD).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        topRow.addView(highScoreText)

        // Selected character badge
        val charPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = RetroUi.panelBackground(context, Color.parseColor("#CC161E3A"), RetroUi.MIKU_TEAL, 8f, 1.5f)
            setPadding(RetroUi.dp(context, 10f), RetroUi.dp(context, 4f), RetroUi.dp(context, 12f), RetroUi.dp(context, 4f))
            setOnClickListener {
                startActivity(Intent(this@MainMenuActivity, CharacterSelectActivity::class.java))
            }
        }
        charPreviewImg = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 26f), RetroUi.dp(context, 34f)).apply {
                marginEnd = RetroUi.dp(context, 8f)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        charBadgeText = RetroUi.retroBody(this, "MIKU", 13f, RetroUi.TEXT_WHITE)
        charPill.addView(charPreviewImg)
        charPill.addView(charBadgeText)
        topRow.addView(charPill)

        content.addView(topRow)

        // Center Title Marquee Box
        val titleBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = RetroUi.panelBackground(context, Color.parseColor("#D9121936"), RetroUi.MIKU_TEAL, 14f, 3f)
            setPadding(RetroUi.dp(context, 28f), RetroUi.dp(context, 14f), RetroUi.dp(context, 28f), RetroUi.dp(context, 14f))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = RetroUi.dp(context, 10f)
                bottomMargin = RetroUi.dp(context, 12f)
            }
        }
        titleBox.addView(RetroUi.retroTitle(this, "★ SUPER MIKU BROS. ★", 26f, RetroUi.MIKU_TEAL).apply {
            gravity = Gravity.CENTER
        })
        titleBox.addView(RetroUi.retroBody(this, "8 PLAYABLE DIVAS • 4 RETRO WORLDS • 16-BIT SYNTH EDITION", 11f, RetroUi.GOLD).apply {
            gravity = Gravity.CENTER
            setPadding(0, RetroUi.dp(context, 4f), 0, 0)
        })
        content.addView(titleBox)

        // GitHub Release Auto-Update Banner (shown whenever a newer GitHub Release is detected!)
        updateBannerBtn = RetroUi.retroButton(
            context = this,
            label = "⬇ UPDATE AVAILABLE — TAP TO INSTALL",
            accentColor = RetroUi.GOLD,
            fillColor = Color.parseColor("#3B2B08"),
            textSizeSp = 12f
        ) {
            val rel = GitHubUpdater.cachedAvailableUpdate
            if (rel != null) {
                RetroUi.showUpdateDialog(this, rel, BuildConfig.VERSION_NAME)
            }
        }.apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 10f)
            }
        }
        content.addView(updateBannerBtn)

        // Primary Menu Buttons Grid (compact 2x2 + big Play button so it fits cleanly on phones & tablets)
        val playBtn = RetroUi.retroButton(
            context = this,
            label = "▶  PRESS START — PLAY WORLD 1-1",
            accentColor = RetroUi.MIKU_PINK,
            fillColor = Color.parseColor("#3A1432"),
            textSizeSp = 16f
        ) {
            launchWorld(0)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 360f), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 10f)
            }
        }
        content.addView(playBtn)

        val secondaryRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val btnMargin = RetroUi.dp(this, 6f)
        fun addMenuBtn(label: String, accent: Int, action: () -> Unit) {
            val b = RetroUi.retroButton(this, label, accent, textSizeSp = 13f, onClick = action).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = btnMargin
                    marginEnd = btnMargin
                }
            }
            secondaryRow.addView(b)
        }

        addMenuBtn("★ CHARACTERS", RetroUi.MIKU_TEAL) {
            startActivity(Intent(this, CharacterSelectActivity::class.java))
        }
        addMenuBtn("🗺 WORLDS", RetroUi.GOLD) {
            startActivity(Intent(this, WorldSelectActivity::class.java))
        }
        addMenuBtn("⚙ SETTINGS & UPDATES", Color.parseColor("#A78BFA")) {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        content.addView(secondaryRow)

        // Footer version & GitHub updater info
        val footer = RetroUi.retroBody(
            this,
            "v${BuildConfig.VERSION_NAME} • GitHub Auto-Update: ${settings.githubOwner}/${settings.githubRepo}",
            10f,
            Color.parseColor("#CBD5E1")
        ).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = RetroUi.dp(context, 12f)
            }
        }
        content.addView(footer)

        root.addView(
            content,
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

        // Refresh selected character, high score, and attract runner!
        val chosen = settings.selectedCharacter
        bgGameView.engine.character = chosen
        charBadgeText.text = "${chosen.shortName}  ▾"
        charPreviewImg.setImageBitmap(
            PixelArtSprites.getCharacterSprite(chosen, SpritePose.IDLE, facingRight = true, firePower = false)
        )
        highScoreText.text = "HIGH SCORE: ${String.format("%06d", settings.highScore)}"

        // Show cached update banner or check in background if auto-update is enabled
        refreshUpdateBanner()
        if (settings.autoCheckUpdates && GitHubUpdater.cachedAvailableUpdate == null) {
            Thread {
                val res = GitHubUpdater.checkForUpdate(
                    owner = settings.githubOwner,
                    repo = settings.githubRepo,
                    currentVersion = BuildConfig.VERSION_NAME,
                    includePrereleases = settings.includePrereleases,
                    authToken = settings.githubToken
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
}
