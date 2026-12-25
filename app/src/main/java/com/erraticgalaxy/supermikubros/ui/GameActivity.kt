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
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.data.SaveSlotManager
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.game.GameEngine
import com.erraticgalaxy.supermikubros.game.GamePhase
import com.erraticgalaxy.supermikubros.game.GameSurfaceView
import com.erraticgalaxy.supermikubros.game.LevelLibrary
import com.erraticgalaxy.supermikubros.game.PowerState
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.graphics.SpritePose

/**
 * Fullscreen Gameplay Activity hosting GameSurfaceView plus fancy brick-styled
 * Pause, Stage Clear, and Game Over plaques with persistent Save Slot support.
 */
class GameActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_LEVEL_INDEX = "extra_level_index"
        const val EXTRA_SAVE_SLOT_ID = "extra_save_slot_id"
        const val EXTRA_RESUME_SAVE = "extra_resume_save"
    }

    private lateinit var settings: SettingsManager
    private lateinit var saveManager: SaveSlotManager
    private lateinit var shop: com.erraticgalaxy.supermikubros.data.ShopManager
    private lateinit var gameView: GameSurfaceView
    private lateinit var activeEngine: GameEngine
    private lateinit var overlayContainer: FrameLayout
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isTerminalOverlay = false
    private var activeSaveSlotId: Int = -1
    private var scoreAtStageStart: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)
        saveManager = SaveSlotManager(this)
        shop = com.erraticgalaxy.supermikubros.data.ShopManager(this)
        RetroUi.syncAudioSettings(this)

        val requestedSlot = intent.getIntExtra(EXTRA_SAVE_SLOT_ID, -1)
        val resumeSave = intent.getBooleanExtra(EXTRA_RESUME_SAVE, false)
        activeSaveSlotId = if (requestedSlot in 1..SaveSlotManager.SLOT_COUNT) {
            saveManager.activeSlotId = requestedSlot
            requestedSlot
        } else {
            val fallback = saveManager.activeSlotId
            if (saveManager.loadSlot(fallback).exists) fallback else -1
        }
        val loadedSlot = if (activeSaveSlotId in 1..SaveSlotManager.SLOT_COUNT) {
            saveManager.loadSlot(activeSaveSlotId).takeIf { it.exists }
        } else {
            null
        }

        val startLevel = intent.getIntExtra(
            EXTRA_LEVEL_INDEX,
            loadedSlot?.currentLevelIndex ?: 0
        ).coerceIn(0, LevelLibrary.LEVEL_COUNT - 1)

        val chosenCharacter = if (resumeSave && loadedSlot != null) {
            settings.selectedCharacter = loadedSlot.character
            loadedSlot.character
        } else {
            settings.selectedCharacter
        }

        val root = FrameLayout(this).apply {
            setBackgroundColor(RetroUi.BG_DARK)
        }

        activeEngine = GameEngine(
            character = chosenCharacter,
            startingLives = loadedSlot?.lives ?: settings.difficulty.startingLives,
            enableAudio = true,
            attractMode = false
        )
        val existingStars = (loadedSlot?.getStarMask(startLevel) ?: 0) or settings.getStarCoinsMask(startLevel)
        activeEngine.loadLevel(
            index = startLevel,
            resetScore = !resumeSave,
            keepPower = false,
            existingStarMask = existingStars
        )
        if (resumeSave && loadedSlot != null) {
            activeEngine.score = loadedSlot.score
            activeEngine.coins = loadedSlot.coins
            activeEngine.lives = loadedSlot.lives.coerceAtLeast(1)
            activeEngine.player.power = loadedSlot.powerState
            val newH = if (loadedSlot.powerState == PowerState.SMALL) 0.94f else 1.38f
            val dh = newH - activeEngine.player.height
            activeEngine.player.height = newH
            if (dh > 0f) activeEngine.player.y -= dh
        }
        scoreAtStageStart = activeEngine.score

        activeEngine.onStarCoinCollected = { levelIdx, mask ->
            mainHandler.post {
                if (!isFinishing && !isDestroyed) {
                    settings.recordStarCoinsMask(levelIdx, mask)
                    persistCurrentSave(levelCleared = false)
                }
            }
        }

        activeEngine.onCheckpointReached = { _ ->
            mainHandler.post {
                if (!isFinishing && !isDestroyed) {
                    persistCurrentSave(levelCleared = false)
                }
            }
        }

        activeEngine.onStageCleared = { levelIdx, finalScore, hasNext ->
            mainHandler.post {
                if (!isFinishing && !isDestroyed) {
                    settings.markLevelCleared(levelIdx)
                    settings.recordLevelScore(levelIdx, finalScore)
                    settings.recordStarCoinsMask(levelIdx, activeEngine.collectedStarCoinsMask)
                    persistCurrentSave(levelCleared = true)
                    val stageScore = (finalScore - scoreAtStageStart).coerceAtLeast(0)
                    val starCount = Integer.bitCount(activeEngine.collectedStarCoinsMask and 0b111)
                    val earnedDp = com.erraticgalaxy.supermikubros.data.DivaPoints.forStageClear(stageScore, starCount)
                    shop.addPoints(earnedDp)
                    showStageClearOverlay(levelIdx, finalScore, hasNext, earnedDp)
                }
            }
        }

        activeEngine.onGameOver = { finalScore ->
            mainHandler.post {
                if (!isFinishing && !isDestroyed) {
                    val isNewRecord = finalScore > settings.highScore && finalScore > 0
                    settings.highScore = finalScore
                    val stageScore = (finalScore - scoreAtStageStart).coerceAtLeast(0)
                    val earnedDp = com.erraticgalaxy.supermikubros.data.DivaPoints.forGameOver(stageScore)
                    shop.addPoints(earnedDp)
                    showGameOverOverlay(finalScore, isNewRecord, earnedDp)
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

    private fun existingStarsForLevel(levelIndex: Int): Int {
        val slotMask = if (activeSaveSlotId in 1..SaveSlotManager.SLOT_COUNT) {
            saveManager.loadSlot(activeSaveSlotId).takeIf { it.exists }?.getStarMask(levelIndex) ?: 0
        } else 0
        return slotMask or settings.getStarCoinsMask(levelIndex)
    }

    private fun persistCurrentSave(levelCleared: Boolean = false) {
        if (activeSaveSlotId !in 1..SaveSlotManager.SLOT_COUNT) return
        saveManager.updateFromGameplay(
            slotId = activeSaveSlotId,
            character = activeEngine.character,
            levelIndex = activeEngine.levelIndex,
            score = activeEngine.score,
            coins = activeEngine.coins,
            lives = activeEngine.lives.coerceAtLeast(1),
            power = activeEngine.player.power,
            levelCleared = levelCleared,
            starMaskForLevel = activeEngine.collectedStarCoinsMask
        )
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
        val slotLabel = if (activeSaveSlotId in 1..SaveSlotManager.SLOT_COUNT) "  •  SLOT $activeSaveSlotId" else ""
        card.addView(
            RetroUi.pillBadge(
                this,
                "${activeEngine.character.displayName.uppercase()}  •  SCORE ${String.format("%06d", activeEngine.score)}$slotLabel",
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
            gameView.updateEngine {
                it.loadLevel(
                    index = it.levelIndex,
                    resetScore = false,
                    keepPower = false,
                    existingStarMask = existingStarsForLevel(it.levelIndex)
                )
            }
            scoreAtStageStart = activeEngine.score
            hideOverlayAndResume()
        }
        addBrickModalBtn(card, "⚙ SETTINGS", BlockStyle.CASTLE_STONE) {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        if (activeSaveSlotId in 1..SaveSlotManager.SLOT_COUNT) {
            addBrickModalBtn(card, "💾 SAVE & QUIT", BlockStyle.PIPE_EMERALD) {
                persistCurrentSave(levelCleared = false)
                Toast.makeText(this, "Progress saved to Slot $activeSaveSlotId!", Toast.LENGTH_SHORT).show()
                finish()
            }
        } else {
            addBrickModalBtn(card, "⌂ EXIT TO MENU", BlockStyle.MARIO_BRICK_PINK) { finish() }
        }

        presentOverlay(card)
    }

    private fun showStageClearOverlay(levelIdx: Int, finalScore: Int, hasNext: Boolean, earnedDp: Int) {
        isTerminalOverlay = true
        gameView.paused = true

        val title = if (hasNext) "★ WORLD ${activeEngine.level.worldCode} CLEAR! ★" else "🏆 ALL 8 WORLDS CLEAR! 🏆"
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
            RetroUi.pillBadge(this, "+$earnedDp 💎 DP  •  WALLET: ${shop.balance} DP", RetroUi.MIKU_PINK, 9.5f).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 6f)
                }
            }
        )

        val starCount = Integer.bitCount(activeEngine.collectedStarCoinsMask and 0b111)
        val saveHint = if (activeSaveSlotId in 1..SaveSlotManager.SLOT_COUNT) "\n💾 Auto-saved to Slot $activeSaveSlotId" else ""
        card.addView(
            RetroUi.retroBody(
                this,
                if (hasNext) "${activeEngine.character.displayName} rocked the stage!\nSCORE: ${String.format("%06d", finalScore)}  •  STAR NOTES: $starCount/3$saveHint"
                else "CONGRATULATIONS!\n${activeEngine.character.displayName} defeated the Glitch-Diva Mech!\nFINAL SCORE: ${String.format("%06d", finalScore)}  •  STAR NOTES: $starCount/3$saveHint",
                12f,
                RetroUi.TEXT_WHITE
            ).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, RetroUi.dp(context, 12f))
            }
        )

        if (hasNext) {
            addBrickModalBtn(card, "▶ NEXT WORLD (${LevelLibrary.allLevelsMeta[levelIdx + 1].worldCode})", BlockStyle.QUESTION_GOLD) {
                com.erraticgalaxy.supermikubros.ads.AdManager.maybeShowInterstitialAfterStageClear(this) {
                    gameView.updateEngine {
                        it.loadLevel(
                            index = levelIdx + 1,
                            resetScore = false,
                            keepPower = true,
                            existingStarMask = existingStarsForLevel(levelIdx + 1)
                        )
                    }
                    scoreAtStageStart = activeEngine.score
                    hideOverlayAndResume()
                }
            }
        }
        addBrickModalBtn(card, "↺ REPLAY STAGE", BlockStyle.MARIO_BRICK_TEAL) {
            gameView.updateEngine {
                it.loadLevel(
                    index = levelIdx,
                    resetScore = false,
                    keepPower = false,
                    existingStarMask = existingStarsForLevel(levelIdx)
                )
            }
            scoreAtStageStart = activeEngine.score
            hideOverlayAndResume()
        }
        addBrickModalBtn(card, "⌂ MAIN MENU", BlockStyle.CASTLE_STONE) {
            com.erraticgalaxy.supermikubros.ads.AdManager.maybeShowInterstitialAfterStageClear(this) {
                finish()
            }
        }

        presentOverlay(card)
    }

    private fun showGameOverOverlay(finalScore: Int, isNewRecord: Boolean, earnedDp: Int) {
        isTerminalOverlay = true
        gameView.paused = true
        com.erraticgalaxy.supermikubros.ads.AdManager.preloadRewarded(this)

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
            RetroUi.pillBadge(this, "+$earnedDp 💎 DP  •  WALLET: ${shop.balance} DP", RetroUi.MIKU_PINK, 9.5f).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 6f)
                }
            }
        )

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

        addBrickModalBtn(card, "🎬 WATCH AD — REVIVE (+${com.erraticgalaxy.supermikubros.ads.AdManager.REVIVE_LIVES} ♥)", BlockStyle.PIPE_EMERALD) {
            com.erraticgalaxy.supermikubros.ads.AdManager.showRewarded(
                activity = this,
                onRewardEarned = {
                    gameView.updateEngine {
                        it.lives = com.erraticgalaxy.supermikubros.ads.AdManager.REVIVE_LIVES
                        it.loadLevel(
                            index = it.levelIndex,
                            resetScore = false,
                            keepPower = false,
                            existingStarMask = existingStarsForLevel(it.levelIndex)
                        )
                    }
                    scoreAtStageStart = activeEngine.score
                    persistCurrentSave(levelCleared = false)
                    Toast.makeText(this, "Revived with +${com.erraticgalaxy.supermikubros.ads.AdManager.REVIVE_LIVES} lives!", Toast.LENGTH_SHORT).show()
                    hideOverlayAndResume()
                }
            )
        }

        addBrickModalBtn(card, "↺ TRY AGAIN", BlockStyle.QUESTION_GOLD) {
            gameView.updateEngine {
                it.lives = settings.difficulty.startingLives
                it.loadLevel(
                    index = it.levelIndex,
                    resetScore = true,
                    keepPower = false,
                    existingStarMask = existingStarsForLevel(it.levelIndex)
                )
            }
            scoreAtStageStart = activeEngine.score
            persistCurrentSave(levelCleared = false)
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
