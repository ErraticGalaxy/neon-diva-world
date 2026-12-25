package com.erraticgalaxy.supermikubros.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.game.GameEngine
import com.erraticgalaxy.supermikubros.game.GamePhase
import com.erraticgalaxy.supermikubros.game.GameSurfaceView
import com.erraticgalaxy.supermikubros.game.LevelLibrary
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.graphics.SpritePose

/**
 * Fullscreen Gameplay Activity hosting GameSurfaceView plus fancy brick-styled
 * Pause, Stage Clear, and Game Over plaques.
 */
class GameActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_LEVEL_INDEX = "extra_level_index"
    }

    private lateinit var settings: SettingsManager
    private lateinit var gameView: GameSurfaceView
    private lateinit var activeEngine: GameEngine
    private lateinit var overlayContainer: FrameLayout
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isTerminalOverlay = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)
        RetroUi.syncAudioSettings(this)

        val startLevel = intent.getIntExtra(EXTRA_LEVEL_INDEX, 0).coerceIn(0, LevelLibrary.LEVEL_COUNT - 1)

        val root = FrameLayout(this).apply {
            setBackgroundColor(RetroUi.BG_DARK)
        }

        activeEngine = GameEngine(
            character = settings.selectedCharacter,
            startingLives = settings.difficulty.startingLives,
            enableAudio = true,
            attractMode = false
        )
        activeEngine.loadLevel(startLevel, resetScore = true, keepPower = false)

        activeEngine.onStarCoinCollected = { levelIdx, mask ->
            mainHandler.post {
                if (!isFinishing && !isDestroyed) {
                    settings.recordStarCoinsMask(levelIdx, mask)
                }
            }
        }

        activeEngine.onStageCleared = { levelIdx, finalScore, hasNext ->
            mainHandler.post {
                if (!isFinishing && !isDestroyed) {
                    settings.markLevelCleared(levelIdx)
                    settings.recordLevelScore(levelIdx, finalScore)
                    settings.recordStarCoinsMask(levelIdx, activeEngine.collectedStarCoinsMask)
                    showStageClearOverlay(levelIdx, finalScore, hasNext)
                }
            }
        }

        activeEngine.onGameOver = { finalScore ->
            mainHandler.post {
                if (!isFinishing && !isDestroyed) {
                    val isNewRecord = finalScore > settings.highScore && finalScore > 0
                    settings.highScore = finalScore
                    showGameOverOverlay(finalScore, isNewRecord)
                }
            }
        }

        gameView = GameSurfaceView(this)
        gameView.attachEngine(activeEngine, enableControls = true)
        gameView.onPauseRequested = {
            mainHandler.post { togglePauseMenu() }
        }
        root.addView(
            gameView,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        overlayContainer = FrameLayout(this).apply {
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#CC070917"))
            isClickable = true
            isFocusable = true
            elevation = RetroUi.dp(context, 12f).toFloat()
        }
        root.addView(
            overlayContainer,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        setContentView(root)
        RetroUi.applyImmersiveFullscreen(this)
    }

    private fun togglePauseMenu() {
        // Never allow Pause/Back to dismiss a Game Over or Stage Clear modal into a frozen state!
        if (isTerminalOverlay || activeEngine.phase == GamePhase.GAME_OVER || activeEngine.phase == GamePhase.LEVEL_CLEAR || activeEngine.phase == GamePhase.ALL_CLEAR) {
            return
        }
        if (overlayContainer.visibility == View.VISIBLE && gameView.paused) {
            hideOverlayAndResume()
        } else {
            showPauseOverlay()
        }
    }

    private fun hideOverlayAndResume() {
        isTerminalOverlay = false
        overlayContainer.removeAllViews()
        overlayContainer.visibility = View.GONE
        gameView.paused = false
        ChiptuneEngine.setPaused(false)
        RetroUi.applyImmersiveFullscreen(this)
    }

    private fun presentOverlay(card: LinearLayout) {
        overlayContainer.removeAllViews()
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        val centerBox = FrameLayout(this).apply {
            setPadding(RetroUi.dp(context, 16f), RetroUi.dp(context, 12f), RetroUi.dp(context, 16f), RetroUi.dp(context, 12f))
        }
        centerBox.addView(card)
        scroll.addView(centerBox)
        overlayContainer.addView(scroll)
        overlayContainer.visibility = View.VISIBLE
        overlayContainer.bringToFront()
        overlayContainer.requestLayout()
        overlayContainer.invalidate()
    }

    private fun showPauseOverlay() {
        isTerminalOverlay = false
        gameView.paused = true
        ChiptuneEngine.setPaused(true)

        val card = buildModalCard("⏸ PAUSED • WORLD ${activeEngine.level.worldCode}", RetroUi.MIKU_TEAL)
        card.addView(
            RetroUi.pillBadge(
                this,
                "${activeEngine.character.displayName.uppercase()}  •  SCORE ${String.format("%06d", activeEngine.score)}",
                activeEngine.character.hairColor,
                10f
            ).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 12f)
                }
            }
        )

        addBrickModalBtn(card, "▶ RESUME GAME", BlockStyle.QUESTION_GOLD) { hideOverlayAndResume() }
        addBrickModalBtn(card, "↺ RESTART STAGE", BlockStyle.MARIO_BRICK_TEAL) {
            activeEngine.loadLevel(activeEngine.levelIndex, resetScore = false, keepPower = false)
            hideOverlayAndResume()
        }
        addBrickModalBtn(card, "⚙ SETTINGS", BlockStyle.CASTLE_STONE) {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        addBrickModalBtn(card, "⌂ EXIT TO MENU", BlockStyle.MARIO_BRICK_PINK) { finish() }

        presentOverlay(card)
    }

    private fun showStageClearOverlay(levelIdx: Int, finalScore: Int, hasNext: Boolean) {
        isTerminalOverlay = true
        gameView.paused = true

        val title = if (hasNext) "★ WORLD ${activeEngine.level.worldCode} CLEAR! ★" else "🏆 ALL WORLDS CLEAR! 🏆"
        val card = buildModalCard(title, RetroUi.GOLD)

        val spriteBmp = PixelArtSprites.getCrispUiCharacterBitmap(activeEngine.character, SpritePose.JUMP, facingRight = true, firePower = false)
        card.addView(ImageView(this).apply {
            setImageDrawable(BitmapDrawable(resources, spriteBmp).apply {
                paint.isFilterBitmap = false
                paint.isAntiAlias = false
            })
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 48f), RetroUi.dp(context, 64f)).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        })

        card.addView(
            RetroUi.retroBody(
                this,
                if (hasNext) "${activeEngine.character.displayName} rocked the stage!\nSCORE: ${String.format("%06d", finalScore)}"
                else "CONGRATULATIONS!\n${activeEngine.character.displayName} defeated the Glitch-Diva Mech!\nFINAL SCORE: ${String.format("%06d", finalScore)}",
                12f,
                RetroUi.TEXT_WHITE
            ).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, RetroUi.dp(context, 12f))
            }
        )

        if (hasNext) {
            addBrickModalBtn(card, "▶ NEXT WORLD (${LevelLibrary.allLevelsMeta[levelIdx + 1].worldCode})", BlockStyle.QUESTION_GOLD) {
                activeEngine.loadLevel(levelIdx + 1, resetScore = false, keepPower = true)
                hideOverlayAndResume()
            }
        }
        addBrickModalBtn(card, "↺ REPLAY STAGE", BlockStyle.MARIO_BRICK_TEAL) {
            activeEngine.loadLevel(levelIdx, resetScore = false, keepPower = false)
            hideOverlayAndResume()
        }
        addBrickModalBtn(card, "⌂ MAIN MENU", BlockStyle.CASTLE_STONE) { finish() }

        presentOverlay(card)
    }

    private fun showGameOverOverlay(finalScore: Int, isNewRecord: Boolean) {
        isTerminalOverlay = true
        gameView.paused = true

        val card = buildModalCard("GAME OVER", Color.parseColor("#FF4D6D"))

        val spriteBmp = PixelArtSprites.getCrispUiCharacterBitmap(activeEngine.character, SpritePose.IDLE, facingRight = true, firePower = false)
        card.addView(ImageView(this).apply {
            setImageDrawable(BitmapDrawable(resources, spriteBmp).apply {
                paint.isFilterBitmap = false
                paint.isAntiAlias = false
            })
            layoutParams = LinearLayout.LayoutParams(RetroUi.dp(context, 46f), RetroUi.dp(context, 62f)).apply {
                bottomMargin = RetroUi.dp(context, 6f)
            }
        })

        if (isNewRecord) {
            card.addView(RetroUi.pillBadge(this, "★ NEW HIGH SCORE! ★", RetroUi.GOLD, 10f).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 6f)
                }
            })
        }

        card.addView(
            RetroUi.retroBody(
                this,
                "OUT OF LIVES IN WORLD ${activeEngine.level.worldCode}\nSCORE: ${String.format("%06d", finalScore)}   •   BEST: ${String.format("%06d", settings.highScore)}",
                11f,
                RetroUi.GOLD
            ).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, RetroUi.dp(context, 12f))
            }
        )

        addBrickModalBtn(card, "↺ TRY AGAIN", BlockStyle.QUESTION_GOLD) {
            activeEngine.lives = settings.difficulty.startingLives
            activeEngine.loadLevel(activeEngine.levelIndex, resetScore = true, keepPower = false)
            hideOverlayAndResume()
        }
        addBrickModalBtn(card, "★ CHANGE CHARACTER", BlockStyle.MARIO_BRICK_PINK) {
            startActivity(Intent(this, CharacterSelectActivity::class.java))
            finish()
        }
        addBrickModalBtn(card, "⌂ MAIN MENU", BlockStyle.MARIO_BRICK_TEAL) { finish() }

        presentOverlay(card)
    }

    private fun buildModalCard(title: String, accent: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = RetroUi.panelBackground(context, Color.parseColor("#F5141B38"), accent)
            setPadding(RetroUi.dp(context, 24f), RetroUi.dp(context, 16f), RetroUi.dp(context, 24f), RetroUi.dp(context, 16f))
            layoutParams = FrameLayout.LayoutParams(RetroUi.dp(context, 400f), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
            addView(RetroUi.retroTitle(context, title, 20f, accent).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, RetroUi.dp(context, 8f))
            })
        }
    }

    private fun addBrickModalBtn(parent: LinearLayout, label: String, style: BlockStyle, action: () -> Unit) {
        val b = RetroUi.brickButton(this, label, style, textSizeSp = 12f, onClick = action).apply {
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
        if (overlayContainer.visibility != View.VISIBLE && !isTerminalOverlay) {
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
            if (isTerminalOverlay) {
                finish()
                return true
            }
            togglePauseMenu()
            return true
        }
        return gameView.onKeyDown(keyCode, event) || super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        return gameView.onKeyUp(keyCode, event) || super.onKeyUp(keyCode, event)
    }
}
