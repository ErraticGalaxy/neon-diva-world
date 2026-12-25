package com.erraticgalaxy.supermikubros.ui

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.BuildConfig
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.SfxType
import com.erraticgalaxy.supermikubros.data.ControlLayoutMode
import com.erraticgalaxy.supermikubros.data.ControlStyle
import com.erraticgalaxy.supermikubros.data.DifficultyMode
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.updater.GitHubUpdater
import com.erraticgalaxy.supermikubros.updater.UpdateCheckResult

/**
 * Polished Arcade Settings & One-Tap Update Screen.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private lateinit var updateStatusText: TextView
    private lateinit var checkUpdateBtn: Button
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.screenGradientBg()
            setPadding(RetroUi.dp(context, 18f), RetroUi.dp(context, 12f), RetroUi.dp(context, 18f), RetroUi.dp(context, 12f))
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 10f)
            }
        }
        topBar.addView(RetroUi.retroButton(this, "◀ BACK", RetroUi.MIKU_TEAL, Color.parseColor("#133D48"), textSizeSp = 12f) {
            finish()
        })
        topBar.addView(RetroUi.retroTitle(this, "  ⚙ SETTINGS & CONTROLS", 18f, RetroUi.VIOLET).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            gravity = Gravity.CENTER
        })
        root.addView(topBar)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val columns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val leftCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = RetroUi.dp(context, 10f)
            }
        }
        val rightCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        // --- LEFT COLUMN: Audio + Phone & Tablet Controls ---
        val audioCard = sectionCard("🔊 VOCALOID SYNTH AUDIO", RetroUi.MIKU_TEAL)
        audioCard.addView(buildToggle("Mute All Audio (Master)", settings.muted) { checked ->
            settings.muted = checked
            RetroUi.syncAudioSettings(this)
        })
        audioCard.addView(buildToggle("Mute Music Only (Keep SFX)", settings.musicMuted) { checked ->
            settings.musicMuted = checked
            RetroUi.syncAudioSettings(this)
        })
        audioCard.addView(buildToggle("Mute SFX Only (Keep Music)", settings.sfxMuted) { checked ->
            settings.sfxMuted = checked
            RetroUi.syncAudioSettings(this)
        })
        audioCard.addView(buildSlider("Music Volume", (settings.musicVolume * 100).toInt(), 100) { pct ->
            settings.musicVolume = pct / 100f
            RetroUi.syncAudioSettings(this)
        })
        audioCard.addView(buildSlider("SFX Volume", (settings.sfxVolume * 100).toInt(), 100) { pct ->
            settings.sfxVolume = pct / 100f
            RetroUi.syncAudioSettings(this)
            ChiptuneEngine.playSfx(SfxType.COIN)
        })
        leftCol.addView(audioCard)

        val controlsCard = sectionCard("🎮 PHONE & TABLET CONTROLS", RetroUi.MIKU_PINK)

        // New Raised Stage vs Overlay toggle so buttons NEVER cover the player!
        val layoutBtn = RetroUi.retroButton(
            this,
            "VIEW: ${settings.controlLayout.label}",
            RetroUi.MIKU_TEAL,
            Color.parseColor("#133D48"),
            textSizeSp = 11f
        ) {}.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 8f)
            }
        }
        layoutBtn.setOnClickListener {
            ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
            val next = if (settings.controlLayout == ControlLayoutMode.RAISED_STAGE) ControlLayoutMode.OVERLAY else ControlLayoutMode.RAISED_STAGE
            settings.controlLayout = next
            layoutBtn.text = "VIEW: ${next.label}"
        }
        controlsCard.addView(layoutBtn)

        val styleBtn = RetroUi.retroButton(
            this,
            "PAD: ${settings.controlStyle.label}",
            RetroUi.MIKU_PINK,
            Color.parseColor("#541634"),
            textSizeSp = 11f
        ) {}.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        styleBtn.setOnClickListener {
            ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
            val next = if (settings.controlStyle == ControlStyle.DPAD) ControlStyle.ANALOG else ControlStyle.DPAD
            settings.controlStyle = next
            styleBtn.text = "PAD: ${next.label}"
        }
        controlsCard.addView(styleBtn)

        controlsCard.addView(buildToggle("Swap A / B (Jump & Dash/Fire)", settings.swapActionButtons) { checked ->
            settings.swapActionButtons = checked
        })
        controlsCard.addView(buildToggle("Left-Handed Layout (Mirror Controls)", settings.leftHandedControls) { checked ->
            settings.leftHandedControls = checked
        })
        controlsCard.addView(
            buildSlider("Touch Button Size", ((settings.buttonScale - 0.75f) / 0.75f * 100).toInt(), 100) { pct ->
                settings.buttonScale = 0.75f + (pct / 100f) * 0.75f
            }
        )
        controlsCard.addView(
            buildSlider("Touch Button Opacity", ((settings.buttonOpacity - 0.22f) / 0.68f * 100).toInt(), 100) { pct ->
                settings.buttonOpacity = 0.22f + (pct / 100f) * 0.68f
            }
        )
        controlsCard.addView(buildToggle("Haptic Vibration Feedback", settings.hapticsEnabled) { checked ->
            settings.hapticsEnabled = checked
        })
        leftCol.addView(controlsCard)

        // --- RIGHT COLUMN: Display, Performance & Gameplay + Updates ---
        val visualCard = sectionCard("📺 DISPLAY, GRAPHICS & GAMEPLAY", RetroUi.GOLD)

        val gfxSummary = RetroUi.retroBody(this, settings.graphicsQuality.summary, 9.5f, RetroUi.MIKU_CYAN).apply {
            setPadding(0, 0, 0, RetroUi.dp(context, 6f))
        }
        val gfxBtn = RetroUi.retroButton(
            this,
            "✨ GRAPHICS: ${settings.graphicsQuality.label}",
            RetroUi.MIKU_CYAN,
            Color.parseColor("#133D48"),
            textSizeSp = 11f
        ) {}.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 4f)
            }
        }
        gfxBtn.setOnClickListener {
            ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
            val all = com.erraticgalaxy.supermikubros.data.GraphicsQuality.entries
            val next = all[(settings.graphicsQuality.ordinal + 1) % all.size]
            settings.graphicsQuality = next
            settings.highParticles = next != com.erraticgalaxy.supermikubros.data.GraphicsQuality.LOW
            settings.screenFlashEffects = next != com.erraticgalaxy.supermikubros.data.GraphicsQuality.LOW
            gfxBtn.text = "✨ GRAPHICS: ${next.label}"
            gfxSummary.text = next.summary
        }
        visualCard.addView(gfxBtn)
        visualCard.addView(gfxSummary)

        visualCard.addView(buildToggle("Retro CRT Scanline Filter", settings.crtScanlines) { checked ->
            settings.crtScanlines = checked
        })
        visualCard.addView(buildToggle("Concert Flash & Hype Effects", settings.screenFlashEffects) { checked ->
            settings.screenFlashEffects = checked
        })
        visualCard.addView(buildToggle("High Particle Effects (Off = Extra FPS)", settings.highParticles) { checked ->
            settings.highParticles = checked
        })
        visualCard.addView(buildToggle("Keep Screen Awake While Playing", settings.keepScreenAwake) { checked ->
            settings.keepScreenAwake = checked
            if (checked) {
                window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        })
        visualCard.addView(buildToggle("Show Live FPS Counter", settings.showFps) { checked ->
            settings.showFps = checked
        })
        val diffBtn = RetroUi.retroButton(
            this,
            "DIFFICULTY: ${settings.difficulty.label}",
            RetroUi.GOLD,
            Color.parseColor("#47350B"),
            textSizeSp = 11f
        ) {}.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = RetroUi.dp(context, 4f)
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        diffBtn.setOnClickListener {
            ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
            val next = if (settings.difficulty == DifficultyMode.CLASSIC) DifficultyMode.CASUAL else DifficultyMode.CLASSIC
            settings.difficulty = next
            diffBtn.text = "DIFFICULTY: ${next.label}"
        }
        visualCard.addView(diffBtn)

        visualCard.addView(
            RetroUi.retroButton(this, "↺ RESET DEFAULT SETTINGS", RetroUi.MIKU_TEAL, Color.parseColor("#133D48"), 10.5f) {
                AlertDialog.Builder(this)
                    .setTitle("Reset Default Settings?")
                    .setMessage("Restores audio, controls, and display options to defaults. Your high scores, Diva Points, and saved games stay safe!")
                    .setPositiveButton("Reset Settings") { _, _ ->
                        settings.resetSettingsToDefaults()
                        RetroUi.syncAudioSettings(this)
                        Toast.makeText(this, "Settings restored to defaults!", Toast.LENGTH_SHORT).show()
                        recreate()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            }
        )
        rightCol.addView(visualCard)

        val updateCard = sectionCard("⬇ UPDATES", Color.parseColor("#4ADE80"))
        updateCard.addView(RetroUi.pillBadge(this, "INSTALLED: v${BuildConfig.VERSION_NAME}", RetroUi.GOLD, 10f).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        })
        updateCard.addView(buildToggle("Auto-Check for Updates on Launch", settings.autoCheckUpdates) { checked ->
            settings.autoCheckUpdates = checked
        })
        updateCard.addView(buildToggle("Include Pre-releases (Pre-Alpha / Alpha)", settings.includePrereleases) { checked ->
            settings.includePrereleases = checked
        })

        checkUpdateBtn = RetroUi.retroButton(
            this,
            "🔄 CHECK FOR UPDATES",
            Color.parseColor("#4ADE80"),
            Color.parseColor("#13422B"),
            textSizeSp = 13f
        ) {
            runManualUpdateCheck()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = RetroUi.dp(context, 8f)
            }
        }
        updateCard.addView(checkUpdateBtn)

        updateStatusText = RetroUi.retroBody(
            this,
            GitHubUpdater.cachedAvailableUpdate?.let { "Update v${it.versionName} is ready to install!" }
                ?: "Tap above to check for new builds.",
            11f,
            RetroUi.TEXT_MUTED
        ).apply {
            setPadding(0, RetroUi.dp(context, 8f), 0, 0)
        }
        updateCard.addView(updateStatusText)

        updateCard.addView(
            RetroUi.retroButton(this, "🗑 RESET HIGH SCORES", Color.parseColor("#EF4444"), Color.parseColor("#4A141E"), 11f) {
                AlertDialog.Builder(this)
                    .setTitle("Reset Progress?")
                    .setMessage("This will clear your high score and stage completion stars.")
                    .setPositiveButton("Reset") { _, _ ->
                        settings.resetProgress()
                        Toast.makeText(this, "Progress reset!", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = RetroUi.dp(context, 12f)
                }
            }
        )
        rightCol.addView(updateCard)

        // --- AdMob Live Status & 1-Tap Test Ad Controls ---
        val adsCard = sectionCard("🎬 GOOGLE ADMOB TEST ADS", RetroUi.MIKU_CYAN)
        val adsStatusText = RetroUi.retroBody(
            this,
            com.erraticgalaxy.supermikubros.ads.AdManager.statusSummary(),
            10f,
            RetroUi.TEXT_WHITE
        ).apply {
            setPadding(0, 0, 0, RetroUi.dp(context, 8f))
        }
        adsCard.addView(adsStatusText)

        val adsBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        adsBtnRow.addView(
            RetroUi.retroButton(this, "▶ TEST REWARDED", RetroUi.GOLD, Color.parseColor("#47350B"), 10f) {
                com.erraticgalaxy.supermikubros.ads.AdManager.showRewarded(
                    activity = this,
                    onRewardEarned = {
                        com.erraticgalaxy.supermikubros.data.ShopManager(this).addPoints(com.erraticgalaxy.supermikubros.ads.AdManager.SHOP_REWARD_DP)
                        Toast.makeText(this, "Test Rewarded Ad succeeded! +${com.erraticgalaxy.supermikubros.ads.AdManager.SHOP_REWARD_DP} DP", Toast.LENGTH_SHORT).show()
                        adsStatusText.text = com.erraticgalaxy.supermikubros.ads.AdManager.statusSummary()
                    }
                )
                mainHandler.postDelayed({ adsStatusText.text = com.erraticgalaxy.supermikubros.ads.AdManager.statusSummary() }, 1500L)
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = RetroUi.dp(context, 6f)
                }
            }
        )
        adsBtnRow.addView(
            RetroUi.retroButton(this, "▶ TEST INTERSTITIAL", RetroUi.MIKU_PINK, Color.parseColor("#541634"), 10f) {
                com.erraticgalaxy.supermikubros.ads.AdManager.showInterstitialNow(this) {
                    adsStatusText.text = com.erraticgalaxy.supermikubros.ads.AdManager.statusSummary()
                }
                mainHandler.postDelayed({ adsStatusText.text = com.erraticgalaxy.supermikubros.ads.AdManager.statusSummary() }, 1500L)
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        adsCard.addView(adsBtnRow)
        rightCol.addView(adsCard)

        columns.addView(leftCol)
        columns.addView(rightCol)
        scroll.addView(columns)
        root.addView(scroll)
        setContentView(root)
        RetroUi.applyImmersiveFullscreen(this)
    }

    private fun runManualUpdateCheck() {
        checkUpdateBtn.isEnabled = false
        updateStatusText.setTextColor(RetroUi.GOLD)
        updateStatusText.text = "Checking for updates..."

        Thread {
            val result = GitHubUpdater.checkForUpdate(
                includePrereleases = settings.includePrereleases
            )
            mainHandler.post {
                checkUpdateBtn.isEnabled = true
                when (result) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        updateStatusText.setTextColor(Color.parseColor("#4ADE80"))
                        updateStatusText.text = "New version v${result.release.versionName} available!"
                        RetroUi.showUpdateDialog(this, result.release, result.currentVersion)
                    }
                    is UpdateCheckResult.UpToDate -> {
                        updateStatusText.setTextColor(RetroUi.MIKU_TEAL)
                        updateStatusText.text = "You're up to date! (v${result.currentVersion})"
                    }
                    is UpdateCheckResult.Error -> {
                        updateStatusText.setTextColor(Color.parseColor("#F87171"))
                        updateStatusText.text = result.message
                    }
                }
            }
        }.start()
    }

    private fun sectionCard(title: String, accent: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = RetroUi.panelBackground(context, Color.parseColor("#E6141C38"), accent, 12f, 2f)
            setPadding(RetroUi.dp(context, 14f), RetroUi.dp(context, 12f), RetroUi.dp(context, 14f), RetroUi.dp(context, 12f))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 12f)
            }
            addView(RetroUi.retroTitle(context, title, 14f, accent).apply {
                setPadding(0, 0, 0, RetroUi.dp(context, 8f))
            })
        }
    }

    private fun buildToggle(label: String, initial: Boolean, onChange: (Boolean) -> Unit): CheckBox {
        return CheckBox(this).apply {
            text = label
            isChecked = initial
            setTextColor(RetroUi.TEXT_WHITE)
            typeface = RetroUi.fontUiRegular(this@SettingsActivity)
            textSize = 11f
            setOnCheckedChangeListener { _, checked ->
                ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
                onChange(checked)
            }
        }
    }

    private fun buildSlider(label: String, initial: Int, maxVal: Int, onChange: (Int) -> Unit): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, RetroUi.dp(context, 4f), 0, RetroUi.dp(context, 4f))
        }
        val title = RetroUi.retroBody(this, "$label: $initial%", 11f, RetroUi.TEXT_MUTED)
        val seek = SeekBar(this).apply {
            max = maxVal
            progress = initial.coerceIn(0, maxVal)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    title.text = "$label: $value%"
                    if (fromUser) onChange(value)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        box.addView(title)
        box.addView(seek)
        return box
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        ChiptuneEngine.setPaused(false)
    }
}
