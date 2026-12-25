package com.erraticgalaxy.supermikubros.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.game.GameEngine
import com.erraticgalaxy.supermikubros.game.GameSurfaceView
import com.erraticgalaxy.supermikubros.game.LevelLibrary
import com.erraticgalaxy.supermikubros.model.PlayableCharacter

/**
 * Fullscreen Gameplay Activity hosting GameSurfaceView plus Pause, Stage Clear, and Game Over overlays.
 */
class GameActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_LEVEL_INDEX = "extra_level_index"
    }

    private lateinit var settings: SettingsManager
    private lateinit var gameView: GameSurfaceView
    private lateinit var engine: GameEngine
    private lateinit var overlayContainer: FrameLayout
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)
        RetroUi.syncAudioSettings(this)

        val startLevel = intent.getIntExtra(EXTRA_LEVEL_INDEX, 0).coerceIn(0, LevelLibrary.LEVEL_COUNT - 1)

        val root = FrameLayout(this).apply {
            setBackgroundColor(RetroUi.BG_DARK)
        }

        engine = GameEngine(
            character = settings.selectedCharacter,
            startingLives = settings.difficulty.startingLives,
            enableAudio = true,
            attractMode = false
        )
        engine.loadLevel(startLevel, resetScore = true, keepPower = false)

        engine.onStageCleared = { levelIdx, finalScore, hasNext ->
            mainHandler.post {
                settings.markLevelCleared(levelIdx)
                settings.recordLevelScore(levelIdx, finalScore)
                showStageClearOverlay(levelIdx, finalScore, hasNext)
            }
        }

        engine.onGameOver = { finalScore ->
            mainHandler.post {
                settings.highScore = finalScore
                showGameOverOverlay(finalScore)
            }
        }

        gameView = GameSurfaceView(this).apply {
            attachEngine(engine, enableControls = true)
            onPauseRequested = {
                mainHandler.post { togglePauseMenu() }
            }
        }
        root.addView(
            gameView,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        overlayContainer = FrameLayout(this).apply {
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#B8080B1A"))
            isClickable = true
        }
        root.addView(
            overlayContainer,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        setContentView(root)
    }

    private fun togglePauseMenu() {
        if (overlayContainer.visibility == View.VISIBLE && gameView.paused) {
            hideOverlayAndResume()
        } else {
            showPauseOverlay()
        }
    }

    private fun hideOverlayAndResume() {
        overlayContainer.removeAllViews()
        overlayContainer.visibility = View.GONE
        gameView.paused = false
        ChiptuneEngine.setPaused(false)
        RetroUi.applyImmersiveFullscreen(this)
    }

    private fun showPauseOverlay() {
        gameView.paused = true
        ChiptuneEngine.setPaused(true)
        overlayContainer.removeAllViews()

        val card = buildModalCard("⏸ PAUSED — WORLD ${engine.level.worldCode}", RetroUi.MIKU_TEAL)
        card.addView(
            RetroUi.retroBody(
                this,
                "Playing as ${engine.character.displayName}  •  Score: ${engine.score}",
                12f,
                RetroUi.GOLD
            ).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, RetroUi.dp(context, 12f))
            }
        )

        addModalBtn(card, "▶ RESUME GAME", RetroUi.MIKU_TEAL) { hideOverlayAndResume() }
        addModalBtn(card, "★ QUICK-SWAP CHARACTER", RetroUi.MIKU_PINK) { showQuickCharSwapOverlay() }
        addModalBtn(card, "↺ RESTART STAGE", RetroUi.GOLD) {
            engine.loadLevel(engine.levelIndex, resetScore = false, keepPower = false)
            hideOverlayAndResume()
        }
        addModalBtn(card, "⚙ SETTINGS", Color.parseColor("#A78BFA")) {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        addModalBtn(card, "⌂ EXIT TO START SCREEN", RetroUi.TEXT_MUTED) { finish() }

        overlayContainer.addView(card)
        overlayContainer.visibility = View.VISIBLE
    }

    private fun showQuickCharSwapOverlay() {
        overlayContainer.removeAllViews()
        val card = buildModalCard("★ SWAP DIVA MID-STAGE", RetroUi.MIKU_PINK)
        val chars = PlayableCharacter.entries
        for (i in chars.indices step 2) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 6f)
                }
            }
            for (j in i..minOf(i + 1, chars.lastIndex)) {
                val c = chars[j]
                val b = RetroUi.retroButton(this, c.shortName, c.hairColor, textSizeSp = 12f) {
                    settings.selectedCharacter = c
                    engine.character = c
                    hideOverlayAndResume()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (j == i) marginEnd = RetroUi.dp(context, 6f)
                    }
                }
                row.addView(b)
            }
            card.addView(row)
        }
        addModalBtn(card, "◀ BACK TO PAUSE", RetroUi.TEXT_MUTED) { showPauseOverlay() }
        overlayContainer.addView(card)
    }

    private fun showStageClearOverlay(levelIdx: Int, finalScore: Int, hasNext: Boolean) {
        gameView.paused = true
        overlayContainer.removeAllViews()

        val title = if (hasNext) "★ WORLD ${engine.level.worldCode} CLEAR! ★" else "🏆 ALL WORLDS CLEARED! 🏆"
        val card = buildModalCard(title, RetroUi.GOLD)
        card.addView(
            RetroUi.retroBody(
                this,
                if (hasNext) "${engine.character.displayName} rocked the stage!\nTotal Score: $finalScore"
                else "CONGRATULATIONS!\n${engine.character.displayName} defeated the Glitch-Diva Mech!\nFinal Score: $finalScore",
                13f,
                RetroUi.TEXT_WHITE
            ).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, RetroUi.dp(context, 14f))
            }
        )

        if (hasNext) {
            addModalBtn(card, "▶ NEXT WORLD (${LevelLibrary.allLevelsMeta[levelIdx + 1].worldCode})", RetroUi.MIKU_TEAL) {
                engine.loadLevel(levelIdx + 1, resetScore = false, keepPower = true)
                hideOverlayAndResume()
            }
        }
        addModalBtn(card, "↺ REPLAY STAGE", RetroUi.MIKU_PINK) {
            engine.loadLevel(levelIdx, resetScore = false, keepPower = false)
            hideOverlayAndResume()
        }
        addModalBtn(card, "⌂ MAIN MENU", RetroUi.TEXT_MUTED) { finish() }

        overlayContainer.addView(card)
        overlayContainer.visibility = View.VISIBLE
    }

    private fun showGameOverOverlay(finalScore: Int) {
        gameView.paused = true
        overlayContainer.removeAllViews()

        val card = buildModalCard("GAME OVER", Color.parseColor("#EF4444"))
        card.addView(
            RetroUi.retroBody(
                this,
                "Final Score: $finalScore\nHigh Score: ${settings.highScore}",
                14f,
                RetroUi.GOLD
            ).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, RetroUi.dp(context, 14f))
            }
        )

        addModalBtn(card, "↺ TRY AGAIN", RetroUi.MIKU_TEAL) {
            engine.lives = settings.difficulty.startingLives
            engine.loadLevel(engine.levelIndex, resetScore = true, keepPower = false)
            hideOverlayAndResume()
        }
        addModalBtn(card, "★ CHANGE CHARACTER", RetroUi.MIKU_PINK) {
            startActivity(Intent(this, CharacterSelectActivity::class.java))
            finish()
        }
        addModalBtn(card, "⌂ MAIN MENU", RetroUi.TEXT_MUTED) { finish() }

        overlayContainer.addView(card)
        overlayContainer.visibility = View.VISIBLE
    }

    private fun buildModalCard(title: String, accent: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = RetroUi.panelBackground(context, Color.parseColor("#F0141B36"), accent, 14f, 2.5f)
            setPadding(RetroUi.dp(context, 24f), RetroUi.dp(context, 18f), RetroUi.dp(context, 24f), RetroUi.dp(context, 18f))
            layoutParams = FrameLayout.LayoutParams(RetroUi.dp(context, 380f), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
            addView(RetroUi.retroTitle(context, title, 18f, accent).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, RetroUi.dp(context, 10f))
            })
        }
    }

    private fun addModalBtn(parent: LinearLayout, label: String, accent: Int, action: () -> Unit) {
        val b = RetroUi.retroButton(this, label, accent, textSizeSp = 13f, onClick = action).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = RetroUi.dp(context, 8f)
            }
        }
        parent.addView(b)
    }

    override fun onResume() {
        super.onResume()
        RetroUi.applyImmersiveFullscreen(this)
        RetroUi.syncAudioSettings(this)
        gameView.refreshControlLayout()
        engine.character = settings.selectedCharacter
        if (overlayContainer.visibility != View.VISIBLE) {
            gameView.paused = false
            ChiptuneEngine.setPaused(false)
        }
    }

    override fun onPause() {
        super.onPause()
        gameView.paused = true
        ChiptuneEngine.setPaused(true)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            togglePauseMenu()
            return true
        }
        return gameView.onKeyDown(keyCode, event) || super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        return gameView.onKeyUp(keyCode, event) || super.onKeyUp(keyCode, event)
    }
}
