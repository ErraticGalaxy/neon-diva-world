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
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.BuildConfig
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.SfxType
import com.erraticgalaxy.supermikubros.data.ControlStyle
import com.erraticgalaxy.supermikubros.data.DifficultyMode
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.updater.GitHubUpdater
import com.erraticgalaxy.supermikubros.updater.UpdateCheckResult

/**
 * Full Settings & GitHub Releases Auto-Updater Screen.
 * Covers Audio, Phone/Tablet Touch Controls, Retro Visuals, Gameplay Difficulty, and Auto-Updates.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private lateinit var updateStatusText: TextView
    private lateinit var checkUpdateBtn: Button
    private lateinit var ownerEdit: EditText
    private lateinit var repoEdit: EditText
    private lateinit var tokenEdit: EditText
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(RetroUi.BG_DARK)
            setPadding(RetroUi.dp(context, 18f), RetroUi.dp(context, 12f), RetroUi.dp(context, 18f), RetroUi.dp(context, 12f))
        }

        // Top Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 10f)
            }
        }
        topBar.addView(RetroUi.retroButton(this, "◀ SAVE & BACK", RetroUi.MIKU_TEAL, textSizeSp = 12f) {
            saveRepoFields()
            finish()
        })
        topBar.addView(RetroUi.retroTitle(this, "  ⚙ SETTINGS & GITHUB AUTO-UPDATE", 18f, Color.parseColor("#A78BFA")).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            gravity = Gravity.CENTER
        })
        root.addView(topBar)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        // Two-column responsive layout (clean on both landscape phones & tablets!)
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

        // --- LEFT COLUMN: Audio + Touch Controls ---
        val audioCard = sectionCard("🔊 CHIPTUNE AUDIO", RetroUi.MIKU_TEAL)
        audioCard.addView(buildToggle("Mute All Audio", settings.muted) { checked ->
            settings.muted = checked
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
        val styleBtn = RetroUi.retroButton(
            this,
            "CONTROL MODE: ${settings.controlStyle.label}",
            RetroUi.MIKU_PINK,
            textSizeSp = 12f
        ) {}
        styleBtn.setOnClickListener {
            ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
            val next = if (settings.controlStyle == ControlStyle.DPAD) ControlStyle.ANALOG else ControlStyle.DPAD
            settings.controlStyle = next
            styleBtn.text = "CONTROL MODE: ${next.label}"
        }
        controlsCard.addView(styleBtn)

        controlsCard.addView(
            buildSlider("Touch Button Size", ((settings.buttonScale - 0.75f) / 0.75f * 100).toInt(), 100) { pct ->
                settings.buttonScale = 0.75f + (pct / 100f) * 0.75f
            }
        )
        controlsCard.addView(
            buildSlider("Touch Button Opacity", ((settings.buttonOpacity - 0.30f) / 0.65f * 100).toInt(), 100) { pct ->
                settings.buttonOpacity = 0.30f + (pct / 100f) * 0.65f
            }
        )
        controlsCard.addView(buildToggle("Haptic Vibration Feedback", settings.hapticsEnabled) { checked ->
            settings.hapticsEnabled = checked
        })
        leftCol.addView(controlsCard)

        // --- RIGHT COLUMN: Display & Gameplay + GitHub Auto-Update ---
        val visualCard = sectionCard("📺 DISPLAY & GAMEPLAY", RetroUi.GOLD)
        visualCard.addView(buildToggle("Retro CRT Scanline Filter", settings.crtScanlines) { checked ->
            settings.crtScanlines = checked
        })
        visualCard.addView(buildToggle("Show Live FPS Counter", settings.showFps) { checked ->
            settings.showFps = checked
        })
        val diffBtn = RetroUi.retroButton(
            this,
            "DIFFICULTY: ${settings.difficulty.label}",
            RetroUi.GOLD,
            textSizeSp = 12f
        ) {}
        diffBtn.setOnClickListener {
            ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
            val next = if (settings.difficulty == DifficultyMode.CLASSIC) DifficultyMode.CASUAL else DifficultyMode.CLASSIC
            settings.difficulty = next
            diffBtn.text = "DIFFICULTY: ${next.label}"
        }
        visualCard.addView(diffBtn)
        rightCol.addView(visualCard)

        val updateCard = sectionCard("⬇ GITHUB RELEASES AUTO-UPDATE", Color.parseColor("#4ADE80"))
        updateCard.addView(RetroUi.retroBody(this, "Current Version: v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})", 12f, RetroUi.GOLD))
        updateCard.addView(buildToggle("Auto-Check GitHub Releases on Launch", settings.autoCheckUpdates) { checked ->
            settings.autoCheckUpdates = checked
        })
        updateCard.addView(buildToggle("Include Pre-releases (Pre-Alpha / Alpha)", settings.includePrereleases) { checked ->
            settings.includePrereleases = checked
        })

        updateCard.addView(RetroUi.retroBody(this, "GitHub Owner / Repository:", 11f, RetroUi.TEXT_MUTED).apply {
            setPadding(0, RetroUi.dp(context, 4f), 0, RetroUi.dp(context, 4f))
        })

        val repoRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        }
        ownerEdit = buildEditText(settings.githubOwner, "Owner").apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = RetroUi.dp(context, 6f)
            }
        }
        repoEdit = buildEditText(settings.githubRepo, "Repository").apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f)
        }
        repoRow.addView(ownerEdit)
        repoRow.addView(repoEdit)
        updateCard.addView(repoRow)

        tokenEdit = buildEditText(settings.githubToken, "Optional GitHub Token (private repos only)").apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 8f)
            }
        }
        updateCard.addView(tokenEdit)

        checkUpdateBtn = RetroUi.retroButton(
            this,
            "🔄 CHECK GITHUB RELEASES NOW",
            Color.parseColor("#4ADE80"),
            Color.parseColor("#113325"),
            textSizeSp = 12f
        ) {
            runManualUpdateCheck()
        }
        updateCard.addView(checkUpdateBtn)

        updateStatusText = RetroUi.retroBody(
            this,
            GitHubUpdater.cachedAvailableUpdate?.let { "Update v${it.versionName} is ready to install!" }
                ?: "Ready to check GitHub Releases.",
            11f,
            RetroUi.TEXT_MUTED
        ).apply {
            setPadding(0, RetroUi.dp(context, 6f), 0, 0)
        }
        updateCard.addView(updateStatusText)

        updateCard.addView(
            RetroUi.retroButton(this, "🗑 RESET HIGH SCORES", Color.parseColor("#EF4444"), Color.parseColor("#35141C"), 11f) {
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
                    topMargin = RetroUi.dp(context, 10f)
                }
            }
        )
        rightCol.addView(updateCard)

        columns.addView(leftCol)
        columns.addView(rightCol)
        scroll.addView(columns)
        root.addView(scroll)
        setContentView(root)
    }

    private fun saveRepoFields() {
        settings.githubOwner = ownerEdit.text.toString()
        settings.githubRepo = repoEdit.text.toString()
        settings.githubToken = tokenEdit.text.toString()
    }

    private fun runManualUpdateCheck() {
        saveRepoFields()
        checkUpdateBtn.isEnabled = false
        updateStatusText.setTextColor(RetroUi.GOLD)
        updateStatusText.text = "Checking github.com/${settings.githubOwner}/${settings.githubRepo}..."

        Thread {
            val result = GitHubUpdater.checkForUpdate(
                owner = settings.githubOwner,
                repo = settings.githubRepo,
                currentVersion = BuildConfig.VERSION_NAME,
                includePrereleases = settings.includePrereleases,
                authToken = settings.githubToken
            )
            mainHandler.post {
                checkUpdateBtn.isEnabled = true
                when (result) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        updateStatusText.setTextColor(Color.parseColor("#4ADE80"))
                        updateStatusText.text = "New release v${result.release.versionName} found!"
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
            background = RetroUi.panelBackground(context, Color.parseColor("#141B36"), accent, 10f, 1.8f)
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
            typeface = Typeface.MONOSPACE
            textSize = 12f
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

    private fun buildEditText(initial: String, hintText: String): EditText {
        return EditText(this).apply {
            setText(initial)
            hint = hintText
            setTextColor(RetroUi.TEXT_WHITE)
            setHintTextColor(RetroUi.TEXT_MUTED)
            typeface = Typeface.MONOSPACE
            textSize = 12f
            isSingleLine = true
            background = RetroUi.panelBackground(context, Color.parseColor("#0C1024"), Color.parseColor("#3B4778"), 6f, 1f)
            setPadding(RetroUi.dp(context, 8f), RetroUi.dp(context, 6f), RetroUi.dp(context, 8f), RetroUi.dp(context, 6f))
        }
    }

    override fun onPause() {
        saveRepoFields()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        ChiptuneEngine.setPaused(false)
    }
}
