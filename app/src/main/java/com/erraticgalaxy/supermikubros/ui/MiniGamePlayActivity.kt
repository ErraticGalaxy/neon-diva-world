package com.erraticgalaxy.supermikubros.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.MusicTrack
import com.erraticgalaxy.supermikubros.audio.SfxType
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.graphics.LevelTheme
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.graphics.SpritePose
import com.erraticgalaxy.supermikubros.model.PlayableCharacter
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Interactive 60 FPS Arcade Host for all 4 Super Miku Girls Mini-Games:
 *  1. MIKU RHYTHM TAP   — 4-lane Vocaloid beat game with PERFECT/GREAT/GOOD combos
 *  2. LEEK CATCH FEVER  — 60s stage catcher (notes, stars, leeks vs Glitch Bombs)
 *  3. SHELL BOWLING     — 10-frame physics Beat-Shell alley against Glitch-Bot waves
 *  4. SKY HOP ENDLESS   — Infinite vertical cloud & Beat-Block climber
 */
class MiniGamePlayActivity : AppCompatActivity() {

    private lateinit var settings: SettingsManager
    private lateinit var shop: com.erraticgalaxy.supermikubros.data.ShopManager
    private lateinit var gameKind: MiniGameKind
    private lateinit var canvasView: MiniGameCanvasView
    private lateinit var overlayContainer: FrameLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsManager(this)
        shop = com.erraticgalaxy.supermikubros.data.ShopManager(this)
        RetroUi.syncAudioSettings(this)
        gameKind = MiniGameKind.fromId(intent.getStringExtra(EXTRA_GAME_ID))

        val root = FrameLayout(this).apply {
            setBackgroundColor(RetroUi.BG_DARK)
        }

        canvasView = MiniGameCanvasView(
            context = this,
            kind = gameKind,
            character = settings.selectedCharacter,
            onExitRequested = { finish() },
            onFinished = { finalScore ->
                val isRecord = settings.recordMiniGameScore(gameKind.id, finalScore)
                val best = settings.getMiniGameBest(gameKind.id)
                val earnedDp = com.erraticgalaxy.supermikubros.data.DivaPoints.forMiniGame(finalScore)
                shop.addPoints(earnedDp)
                showResultModal(finalScore, best, isRecord, earnedDp)
            }
        )
        root.addView(
            canvasView,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        overlayContainer = FrameLayout(this).apply {
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#CC070917"))
            isClickable = true
            isFocusable = true
        }
        root.addView(
            overlayContainer,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        setContentView(root)
        RetroUi.applyImmersiveFullscreen(this)
    }

    override fun onResume() {
        super.onResume()
        val track = when (gameKind) {
            MiniGameKind.RHYTHM_TAP -> MusicTrack.SKY_SYNTH
            MiniGameKind.LEEK_CATCH -> MusicTrack.OVERWORLD
            MiniGameKind.SHELL_BOWLING -> MusicTrack.UNDERGROUND
            MiniGameKind.SKY_HOP -> MusicTrack.SKY_SYNTH
            MiniGameKind.CARD_MATCH -> MusicTrack.TITLE
            MiniGameKind.WHACK_PLANT -> MusicTrack.OVERWORLD
            MiniGameKind.MELODY_MEMORY -> MusicTrack.NONE
            MiniGameKind.PIXEL_DRAW -> MusicTrack.SAKURA_MOONLIGHT
        }
        ChiptuneEngine.playMusic(track, forceRestart = false)
        ChiptuneEngine.setPaused(false)
        canvasView.running = true
        canvasView.postInvalidateOnAnimation()
    }

    override fun onPause() {
        super.onPause()
        canvasView.running = false
    }

    private fun showResultModal(finalScore: Int, bestScore: Int, isNewRecord: Boolean, earnedDp: Int) {
        overlayContainer.removeAllViews()
        val accent = Color.parseColor(gameKind.accentHex)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = RetroUi.panelBackground(context, Color.parseColor("#F5121A36"), accent)
            setPadding(RetroUi.dp(context, 24f), RetroUi.dp(context, 18f), RetroUi.dp(context, 24f), RetroUi.dp(context, 18f))
            layoutParams = FrameLayout.LayoutParams(RetroUi.dp(context, 370f), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER)

            addView(RetroUi.retroTitle(context, "${gameKind.icon} ${gameKind.title}", 16f, accent).apply {
                gravity = Gravity.CENTER
            })
            if (isNewRecord && finalScore > 0) {
                addView(RetroUi.pillBadge(context, "★ NEW ARCADE RECORD! ★", RetroUi.GOLD, 10f).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = RetroUi.dp(context, 6f)
                    }
                })
            }
            addView(RetroUi.pillBadge(context, "+$earnedDp 💎 DP  (WALLET: ${shop.balance} DP)", RetroUi.MIKU_PINK, 9.5f).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = RetroUi.dp(context, 6f)
                }
            })
            addView(RetroUi.retroTitle(context, "$finalScore ${gameKind.unitSuffix}", 24f, RetroUi.TEXT_WHITE).apply {
                gravity = Gravity.CENTER
                setPadding(0, RetroUi.dp(context, 8f), 0, RetroUi.dp(context, 2f))
            })
            addView(RetroUi.retroBody(context, "BEST: $bestScore ${gameKind.unitSuffix}", 11.5f, RetroUi.GOLD).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, RetroUi.dp(context, 14f))
            })

            addView(RetroUi.brickButton(context, "↻ PLAY AGAIN", BlockStyle.QUESTION_GOLD, textSizeSp = 13f) {
                overlayContainer.visibility = View.GONE
                canvasView.resetGame()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = RetroUi.dp(context, 8f)
                }
            })
            addView(RetroUi.brickButton(context, "🎮 MINI-GAMES ARCADE", BlockStyle.MARIO_BRICK_TEAL, textSizeSp = 12f) {
                finish()
            })
        }
        overlayContainer.addView(card)
        overlayContainer.visibility = View.VISIBLE
    }

    companion object {
        const val EXTRA_GAME_ID = "mini_game_id"
    }
}

private class MiniGameCanvasView(
    context: Context,
    private val kind: MiniGameKind,
    private val character: PlayableCharacter,
    private val onExitRequested: () -> Unit,
    private val onFinished: (score: Int) -> Unit
) : View(context) {

    var running = true
    private var finished = false
    private var lastFrameNs = System.nanoTime()
    private var clock = 0f

    private var score = 0
    private var combo = 0
    private var maxCombo = 0
    private var timeLeft = 60f
    private var lives = 3

    private val bgPaint = Paint()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = RetroUi.fontUiBold(context)
    }
    private val displayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = RetroUi.fontDisplay(context)
        textAlign = Paint.Align.CENTER
    }
    private val dst = RectF()
    private val exitBtn = RectF()

    // Shared floating judgment / score popups
    private data class Popup(val text: String, var x: Float, var y: Float, val color: Int, var life: Float = 0.85f)
    private val popups = mutableListOf<Popup>()

    // --- 1. RHYTHM TAP STATE ---
    private data class RhythmNote(val lane: Int, var normY: Float, var hit: Boolean = false)
    private val rhythmNotes = mutableListOf<RhythmNote>()
    private val laneFlash = FloatArray(4)
    private var rhythmSpawnCd = 0.5f

    // --- 2. LEEK CATCH FEVER STATE ---
    private data class FallingItem(var x: Float, var y: Float, val vy: Float, val kind: Int, var alive: Boolean = true)
    // kind: 0=coin, 1=star(300), 2=bomb, 3=heart
    private val fallingItems = mutableListOf<FallingItem>()
    private var catcherX = 0.5f
    private var catcherTargetX = 0.5f
    private var catcherFacingRight = true
    private var catchSpawnCd = 0.4f

    // --- 3. SHELL BOWLING STATE ---
    private data class BowlingPin(var x: Float, var y: Float, var vx: Float, val golden: Boolean, var alive: Boolean = true)
    private data class KickedShell(var x: Float, var y: Float, var vx: Float, var vy: Float, var kills: Int = 0, var alive: Boolean = true)
    private val pins = mutableListOf<BowlingPin>()
    private val shells = mutableListOf<KickedShell>()
    private var bowlingFrame = 1
    private var aimPhase = 0f
    private var frameResetTimer = 0f

    // --- 4. SKY HOP ENDLESS STATE ---
    private data class SkyPlat(var x: Float, var y: Float, val w: Float, val moving: Boolean, var vx: Float, val beatPink: Boolean = false)
    private data class SkyCoin(var x: Float, var y: Float, var collected: Boolean = false)
    private val skyPlats = mutableListOf<SkyPlat>()
    private val skyCoins = mutableListOf<SkyCoin>()
    private var hopX = 0.5f
    private var hopY = 0.72f
    private var hopVx = 0f
    private var hopVy = -1.15f
    private var hopCamY = 0f
    private var hopMaxHeight = 0f
    private var hopSteer = 0f // -1, 0, +1
    private var hopFacingRight = true

    // --- 5. DIVA CARD MATCH STATE ---
    private data class MatchCard(val diva: PlayableCharacter, var faceUp: Boolean = false, var matched: Boolean = false)
    private val matchCards = mutableListOf<MatchCard>()
    private var cardFirstIdx = -1
    private var cardSecondIdx = -1
    private var cardFlipBackTimer = 0f
    private var cardMoves = 0
    private var cardMatchedPairs = 0

    // --- 6. WHACK-A-PLANT STATE ---
    private data class WhackHole(var kind: Int = 0, var timer: Float = 0f, var maxTime: Float = 1f, var hitFlash: Float = 0f)
    private val whackHoles = Array(9) { WhackHole() }
    private var whackSpawnCd = 0.5f

    // --- 7. MELODY MEMORY STATE ---
    private val melodySeq = mutableListOf<Int>()
    private var melodyShowing = true
    private var melodyShowIdx = 0
    private var melodyShowTimer = 0.6f
    private var melodyInputIdx = 0
    private var melodyRound = 1
    private val melodyPadFlash = FloatArray(4)

    init {
        keepScreenOn = true
        resetGame()
    }

    fun resetGame() {
        finished = false
        clock = 0f
        score = 0
        combo = 0
        maxCombo = 0
        timeLeft = if (kind == MiniGameKind.WHACK_PLANT) 45f else 60f
        lives = 3
        popups.clear()

        rhythmNotes.clear()
        for (i in 0..3) laneFlash[i] = 0f
        rhythmSpawnCd = 0.45f

        fallingItems.clear()
        catcherX = 0.5f
        catcherTargetX = 0.5f
        catchSpawnCd = 0.35f

        pins.clear()
        shells.clear()
        bowlingFrame = 1
        aimPhase = 0f
        frameResetTimer = 0f
        if (kind == MiniGameKind.SHELL_BOWLING) spawnBowlingWave()

        skyPlats.clear()
        skyCoins.clear()
        hopX = 0.5f
        hopY = 0.72f
        hopVx = 0f
        hopVy = -1.18f
        hopCamY = 0f
        hopMaxHeight = 0f
        hopSteer = 0f
        if (kind == MiniGameKind.SKY_HOP) initSkyHop()

        matchCards.clear()
        cardFirstIdx = -1
        cardSecondIdx = -1
        cardFlipBackTimer = 0f
        cardMoves = 0
        cardMatchedPairs = 0
        if (kind == MiniGameKind.CARD_MATCH) {
            val pool = listOf(
                PlayableCharacter.MIKU, PlayableCharacter.TETO, PlayableCharacter.RIN,
                PlayableCharacter.LUKA, PlayableCharacter.MEIKO, PlayableCharacter.GUMI
            )
            for (d in (pool + pool).shuffled()) matchCards += MatchCard(d)
        }

        for (h in whackHoles) {
            h.kind = 0; h.timer = 0f; h.hitFlash = 0f
        }
        whackSpawnCd = 0.45f

        melodySeq.clear()
        melodyRound = 1
        melodyInputIdx = 0
        melodyShowing = true
        melodyShowIdx = 0
        melodyShowTimer = 0.65f
        for (i in 0..3) melodyPadFlash[i] = 0f
        if (kind == MiniGameKind.MELODY_MEMORY) {
            melodySeq += Random.nextInt(4)
            melodySeq += Random.nextInt(4)
        }

        lastFrameNs = System.nanoTime()
        postInvalidateOnAnimation()
    }

    private fun spawnBowlingWave() {
        pins.clear()
        val count = (5 + bowlingFrame).coerceAtMost(11)
        for (i in 0 until count) {
            val row = i / 4
            val col = i % 4
            val px = 0.58f + row * 0.11f
            val py = 0.24f + col * 0.16f + (if (row % 2 == 1) 0.06f else 0f)
            val movingSpeed = (if (bowlingFrame >= 3) 0.14f + bowlingFrame * 0.015f else 0.06f) * (if (i % 2 == 0) 1f else -1f)
            pins += BowlingPin(px, py.coerceIn(0.20f, 0.82f), movingSpeed, golden = (i == 0 || i == count - 1))
        }
    }

    private fun initSkyHop() {
        skyPlats.clear()
        skyCoins.clear()
        // Safe starting platform directly beneath the player
        skyPlats += SkyPlat(0.36f, 0.82f, 0.28f, moving = false, vx = 0f)
        var py = 0.68f
        while (py > -3.5f) {
            val pw = 0.17f
            val px = Random.nextFloat() * (0.86f - pw) + 0.07f
            val moving = py < 0.2f && Random.nextFloat() < 0.35f
            val vx = if (moving) (0.22f + Random.nextFloat() * 0.15f) * (if (Random.nextBoolean()) 1f else -1f) else 0f
            skyPlats += SkyPlat(px, py, pw, moving, vx, beatPink = Random.nextFloat() < 0.25f)
            if (Random.nextFloat() < 0.55f) {
                skyCoins += SkyCoin(px + pw * 0.5f, py - 0.07f)
            }
            py -= (0.14f + Random.nextFloat() * 0.05f)
        }
    }

    private fun triggerFinish() {
        if (finished) return
        finished = true
        ChiptuneEngine.playSfx(SfxType.FLAGPOLE)
        post { onFinished(score) }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val btnW = 76f * density
        val btnH = 34f * density
        exitBtn.set(w - btnW - 12f * density, 10f * density, w - 12f * density, 10f * density + btnH)

        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs

        if (running && !finished) {
            clock += dt
            stepGame(dt)
            updatePopups(dt)
        }

        when (kind) {
            MiniGameKind.RHYTHM_TAP -> drawRhythmTap(canvas, w, h, density)
            MiniGameKind.LEEK_CATCH -> drawLeekCatch(canvas, w, h, density)
            MiniGameKind.SHELL_BOWLING -> drawShellBowling(canvas, w, h, density)
            MiniGameKind.SKY_HOP -> drawSkyHop(canvas, w, h, density)
            MiniGameKind.CARD_MATCH -> drawCardMatch(canvas, w, h, density)
            MiniGameKind.WHACK_PLANT -> drawWhackPlant(canvas, w, h, density)
            MiniGameKind.MELODY_MEMORY -> drawMelodyMemory(canvas, w, h, density)
            MiniGameKind.PIXEL_DRAW -> drawCardMatch(canvas, w, h, density)
        }

        // Floating popups
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = (min(w, h) * 0.052f).coerceIn(22f, 44f)
        for (p in popups) {
            textPaint.color = Color.parseColor("#0A0D1E")
            canvas.drawText(p.text, p.x * w + 2f, p.y * h + 2f, textPaint)
            textPaint.color = p.color
            canvas.drawText(p.text, p.x * w, p.y * h, textPaint)
        }

        // Top-right EXIT pill button
        paint.color = Color.parseColor("#CC1E293B")
        canvas.drawRoundRect(exitBtn, 10f * density, 10f * density, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.5f * density
        paint.color = RetroUi.MIKU_PINK
        canvas.drawRoundRect(exitBtn, 10f * density, 10f * density, paint)
        paint.style = Paint.Style.FILL
        textPaint.color = Color.WHITE
        textPaint.textSize = 12f * density
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("◀ EXIT", exitBtn.centerX(), exitBtn.centerY() + 4.5f * density, textPaint)
        textPaint.textAlign = Paint.Align.LEFT

        if (running && !finished) {
            postInvalidateOnAnimation()
        }
    }

    private fun updatePopups(dt: Float) {
        for (p in popups) {
            p.life -= dt
            p.y -= dt * 0.14f
        }
        popups.removeAll { it.life <= 0f }
    }

    private fun stepGame(dt: Float) {
        when (kind) {
            MiniGameKind.RHYTHM_TAP -> stepRhythmTap(dt)
            MiniGameKind.LEEK_CATCH -> stepLeekCatch(dt)
            MiniGameKind.SHELL_BOWLING -> stepShellBowling(dt)
            MiniGameKind.SKY_HOP -> stepSkyHop(dt)
            MiniGameKind.CARD_MATCH -> stepCardMatch(dt)
            MiniGameKind.WHACK_PLANT -> stepWhackPlant(dt)
            MiniGameKind.MELODY_MEMORY -> stepMelodyMemory(dt)
            MiniGameKind.PIXEL_DRAW -> Unit
        }
    }

    // ==================== 1. MIKU RHYTHM TAP ====================
    private fun stepRhythmTap(dt: Float) {
        timeLeft = max(0f, timeLeft - dt)
        if (timeLeft <= 0f) {
            triggerFinish()
            return
        }
        for (i in 0..3) laneFlash[i] = max(0f, laneFlash[i] - dt * 4.5f)

        val tempoScale = 1f + (60f - timeLeft) * 0.011f
        rhythmSpawnCd -= dt
        if (rhythmSpawnCd <= 0f) {
            val lane = Random.nextInt(4)
            rhythmNotes += RhythmNote(lane, -0.05f)
            // Occasional double-note chord after 25s!
            if (timeLeft < 35f && Random.nextFloat() < 0.22f) {
                val lane2 = (lane + 1 + Random.nextInt(3)) % 4
                rhythmNotes += RhythmNote(lane2, -0.05f)
            }
            rhythmSpawnCd = (0.52f / tempoScale).coerceAtLeast(0.24f)
        }

        val speed = 0.52f * tempoScale
        for (note in rhythmNotes) {
            if (!note.hit) {
                note.normY += speed * dt
                if (note.normY > 0.96f) {
                    note.hit = true
                    combo = 0
                    popups += Popup("MISS", 0.24f + note.lane * 0.17f, 0.78f, Color.parseColor("#FF4D6D"), 0.55f)
                }
            }
        }
        rhythmNotes.removeAll { it.hit }
    }

    private fun hitRhythmLane(lane: Int) {
        laneFlash[lane] = 1f
        val hitLineY = 0.78f
        val candidate = rhythmNotes.filter { !it.hit && it.lane == lane }
            .minByOrNull { abs(it.normY - hitLineY) }
        val laneCenterX = 0.24f + lane * 0.17f

        if (candidate != null && abs(candidate.normY - hitLineY) < 0.14f) {
            val err = abs(candidate.normY - hitLineY)
            candidate.hit = true
            combo++
            maxCombo = max(maxCombo, combo)
            val mult = 1 + (combo / 10).coerceAtMost(4)
            when {
                err < 0.048f -> {
                    score += 300 * mult
                    ChiptuneEngine.playSfx(SfxType.STAR_COIN)
                    popups += Popup("PERFECT! +${300 * mult}", laneCenterX, 0.68f, RetroUi.GOLD)
                }
                err < 0.095f -> {
                    score += 200 * mult
                    ChiptuneEngine.playSfx(SfxType.COIN)
                    popups += Popup("GREAT! +${200 * mult}", laneCenterX, 0.68f, RetroUi.MIKU_CYAN)
                }
                else -> {
                    score += 100 * mult
                    ChiptuneEngine.playSfx(SfxType.MENU_CONFIRM)
                    popups += Popup("GOOD +${100 * mult}", laneCenterX, 0.68f, Color.parseColor("#A7F3D0"))
                }
            }
        } else {
            combo = 0
            ChiptuneEngine.playSfx(SfxType.BLOCK_BUMP)
        }
    }

    private fun drawRhythmTap(canvas: Canvas, w: Float, h: Float, density: Float) {
        bgPaint.shader = LinearGradient(0f, 0f, 0f, h, Color.parseColor("#0A0D26"), Color.parseColor("#211245"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        val laneColors = intArrayOf(RetroUi.MIKU_TEAL, RetroUi.MIKU_PINK, RetroUi.GOLD, RetroUi.VIOLET)
        val laneLabels = arrayOf("◀", "▼", "▲", "▶")
        val laneW = w * 0.155f
        val startX = w * 0.16f
        val hitY = h * 0.78f

        // Dancing Diva cheering on the left stage!
        val pose = if ((clock * 4f).toInt() % 2 == 0) SpritePose.WALK1 else SpritePose.JUMP
        val diva = PixelArtSprites.getCharacterSprite(character, pose, facingRight = true, firePower = combo >= 15)
        val divaSz = min(w * 0.13f, h * 0.28f)
        val bounce = abs(sin(clock * 7.0)).toFloat() * divaSz * 0.14f
        dst.set(w * 0.02f, h * 0.65f - bounce, w * 0.02f + divaSz * 0.8f, h * 0.65f + divaSz - bounce)
        PixelArtSprites.drawScaled(canvas, diva, dst)

        // 4 Concert Lanes
        for (i in 0..3) {
            val lx = startX + i * (laneW + w * 0.015f)
            paint.color = Color.argb(155, 14, 20, 46)
            canvas.drawRect(lx, h * 0.12f, lx + laneW, h, paint)

            if (laneFlash[i] > 0f) {
                paint.color = laneColors[i]
                paint.alpha = (laneFlash[i] * 110).toInt()
                canvas.drawRect(lx, h * 0.12f, lx + laneW, h, paint)
                paint.alpha = 255
            }

            // Target Beat Pad at hitY
            val padRect = RectF(lx + 4f, hitY - h * 0.07f, lx + laneW - 4f, hitY + h * 0.13f)
            paint.color = if (laneFlash[i] > 0.2f) laneColors[i] else Color.parseColor("#1B244A")
            canvas.drawRoundRect(padRect, 14f, 14f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3.5f * density
            paint.color = laneColors[i]
            canvas.drawRoundRect(padRect, 14f, 14f, paint)
            paint.style = Paint.Style.FILL

            textPaint.color = Color.WHITE
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = padRect.height() * 0.42f
            canvas.drawText(laneLabels[i], padRect.centerX(), padRect.centerY() + textPaint.textSize * 0.35f, textPaint)
        }

        // Glowing horizontal Beat Hit Line
        paint.color = Color.WHITE
        canvas.drawRect(startX, hitY - 3f, startX + 4 * (laneW + w * 0.015f) - w * 0.015f, hitY + 3f, paint)

        // Falling Rhythm Notes!
        for (note in rhythmNotes) {
            val lx = startX + note.lane * (laneW + w * 0.015f)
            val ny = note.normY * h
            val noteRect = RectF(lx + 10f, ny - h * 0.032f, lx + laneW - 10f, ny + h * 0.032f)
            paint.color = laneColors[note.lane]
            canvas.drawRoundRect(noteRect, 12f, 12f, paint)
            paint.color = Color.WHITE
            canvas.drawRoundRect(noteRect.left + 8f, noteRect.top + 4f, noteRect.right - 8f, noteRect.top + 10f, 6f, 6f, paint)
        }

        // Top HUD
        drawMiniHud(canvas, w, h, "SCORE $score", "COMBO x$combo", "TIME ${timeLeft.toInt()}s")
    }

    // ==================== 2. LEEK CATCH FEVER ====================
    private fun stepLeekCatch(dt: Float) {
        timeLeft = max(0f, timeLeft - dt)
        if (timeLeft <= 0f || lives <= 0) {
            triggerFinish()
            return
        }

        val dx = catcherTargetX - catcherX
        if (abs(dx) > 0.005f) {
            catcherFacingRight = dx > 0f
            catcherX += dx.coerceIn(-dt * 1.9f, dt * 1.9f)
        }
        catcherX = catcherX.coerceIn(0.06f, 0.94f)

        val difficulty = 1f + (60f - timeLeft) * 0.016f
        catchSpawnCd -= dt
        if (catchSpawnCd <= 0f) {
            val roll = Random.nextFloat()
            val itemKind = when {
                roll < 0.24f -> 2 // Glitch Bomb
                roll < 0.30f && lives < 3 -> 3 // Heart 1-UP
                roll < 0.50f -> 1 // Golden Star Note (+300)
                else -> 0 // Coin (+100)
            }
            fallingItems += FallingItem(
                x = 0.08f + Random.nextFloat() * 0.84f,
                y = 0.10f,
                vy = (0.34f + Random.nextFloat() * 0.18f) * difficulty,
                kind = itemKind
            )
            catchSpawnCd = (0.48f / difficulty).coerceAtLeast(0.18f)
        }

        for (item in fallingItems) {
            if (!item.alive) continue
            item.y += item.vy * dt
            if (item.y in 0.72f..0.90f && abs(item.x - catcherX) < 0.085f) {
                item.alive = false
                when (item.kind) {
                    0 -> {
                        combo++
                        val pts = if (combo >= 10) 200 else 100
                        score += pts
                        ChiptuneEngine.playSfx(SfxType.COIN)
                        popups += Popup("+$pts", item.x, 0.72f, RetroUi.GOLD)
                    }
                    1 -> {
                        combo += 2
                        val pts = if (combo >= 10) 600 else 300
                        score += pts
                        ChiptuneEngine.playSfx(SfxType.STAR_COIN)
                        popups += Popup("★ +$pts!", item.x, 0.70f, RetroUi.MIKU_CYAN)
                    }
                    2 -> {
                        lives--
                        combo = 0
                        ChiptuneEngine.playSfx(SfxType.DAMAGE)
                        popups += Popup("OUCH!", item.x, 0.70f, Color.parseColor("#FF4D6D"))
                    }
                    3 -> {
                        lives = min(3, lives + 1)
                        score += 250
                        ChiptuneEngine.playSfx(SfxType.ONE_UP)
                        popups += Popup("♥ +1 LIFE!", item.x, 0.70f, Color.parseColor("#4ADE80"))
                    }
                }
            } else if (item.y > 1.02f) {
                item.alive = false
            }
        }
        fallingItems.removeAll { !it.alive }
    }

    private fun drawLeekCatch(canvas: Canvas, w: Float, h: Float, density: Float) {
        bgPaint.shader = LinearGradient(0f, 0f, 0f, h, Color.parseColor("#1D3E8A"), Color.parseColor("#6CE5F5"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        // Concert grass floor
        val groundY = h * 0.88f
        paint.color = Color.parseColor("#2EE6A6")
        canvas.drawRect(0f, groundY, w, groundY + 10f * density, paint)
        paint.color = Color.parseColor("#7C3F2C")
        canvas.drawRect(0f, groundY + 10f * density, w, h, paint)

        // Falling Items
        val itemSz = min(w, h) * 0.085f
        val frame = (clock * 8f).toInt()
        for (item in fallingItems) {
            val ix = item.x * w
            val iy = item.y * h
            dst.set(ix - itemSz * 0.5f, iy - itemSz * 0.5f, ix + itemSz * 0.5f, iy + itemSz * 0.5f)
            val key = when (item.kind) {
                0 -> "COIN"
                1 -> "STAR_COIN"
                2 -> "ENEMY_GLITCH"
                else -> "ONE_UP"
            }
            PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile(key, LevelTheme.MELODY_MEADOW, frame), dst)
        }

        // Player Diva running along the stage!
        val moving = abs(catcherTargetX - catcherX) > 0.02f
        val pose = if (moving) (if (frame % 2 == 0) SpritePose.WALK1 else SpritePose.WALK2) else SpritePose.IDLE
        val bmp = PixelArtSprites.getCharacterSprite(character, pose, catcherFacingRight, firePower = combo >= 10)
        val divaH = min(w, h) * 0.18f
        val divaW = divaH * 0.78f
        dst.set(catcherX * w - divaW * 0.5f, groundY - divaH, catcherX * w + divaW * 0.5f, groundY)
        PixelArtSprites.drawScaled(canvas, bmp, dst)

        val feverTag = if (combo >= 10) "FEVER x2!" else "♥ x$lives"
        drawMiniHud(canvas, w, h, "SCORE $score", feverTag, "TIME ${timeLeft.toInt()}s")

        textPaint.color = Color.argb(180, 255, 255, 255)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 11f * density
        canvas.drawText("SLIDE THUMB LEFT / RIGHT TO CATCH!", w * 0.5f, h - 6f * density, textPaint)
    }

    // ==================== 3. SHELL BOWLING ALLEY ====================
    private fun stepShellBowling(dt: Float) {
        aimPhase += dt * (2.6f + bowlingFrame * 0.18f)

        // Move Glitch-Bot pins gently up/down the lane
        for (pin in pins) {
            if (!pin.alive) continue
            pin.y += pin.vx * dt
            if (pin.y < 0.20f) { pin.y = 0.20f; pin.vx = abs(pin.vx) }
            if (pin.y > 0.84f) { pin.y = 0.84f; pin.vx = -abs(pin.vx) }
        }

        for (sh in shells) {
            if (!sh.alive) continue
            sh.x += sh.vx * dt
            sh.y += sh.vy * dt
            // Ricochet off top & bottom neon bumpers!
            if (sh.y < 0.16f) { sh.y = 0.16f; sh.vy = abs(sh.vy); ChiptuneEngine.playSfx(SfxType.BLOCK_BUMP) }
            if (sh.y > 0.88f) { sh.y = 0.88f; sh.vy = -abs(sh.vy); ChiptuneEngine.playSfx(SfxType.BLOCK_BUMP) }

            for (pin in pins) {
                if (pin.alive && abs(sh.x - pin.x) < 0.055f && abs(sh.y - pin.y) < 0.085f) {
                    pin.alive = false
                    sh.kills++
                    val pts = (if (pin.golden) 400 else 150) * sh.kills.coerceAtMost(5)
                    score += pts
                    ChiptuneEngine.playSfx(if (pin.golden) SfxType.STAR_COIN else SfxType.STOMP)
                    popups += Popup(if (sh.kills >= 3) "COMBO +$pts!" else "+$pts", pin.x, pin.y, if (pin.golden) RetroUi.GOLD else RetroUi.MIKU_CYAN)
                }
            }
            if (sh.x > 1.05f) sh.alive = false
        }
        shells.removeAll { !it.alive }

        if (frameResetTimer > 0f) {
            frameResetTimer -= dt
            if (frameResetTimer <= 0f) {
                if (pins.none { it.alive }) {
                    score += 500
                    ChiptuneEngine.playSfx(SfxType.ONE_UP)
                    popups += Popup("★ STRIKE! +500 ★", 0.55f, 0.45f, RetroUi.GOLD, 1.1f)
                }
                bowlingFrame++
                if (bowlingFrame > 10) {
                    triggerFinish()
                } else {
                    spawnBowlingWave()
                }
            }
        }
    }

    private fun kickBowlingShell() {
        if (shells.isNotEmpty() || frameResetTimer > 0f) return
        val angle = sin(aimPhase).toFloat() * 0.58f
        val speed = 0.92f
        shells += KickedShell(
            x = 0.16f,
            y = 0.52f,
            vx = cos(angle) * speed,
            vy = sin(angle) * speed
        )
        ChiptuneEngine.playSfx(SfxType.SHELL_KICK)
        frameResetTimer = 1.65f
    }

    private fun drawShellBowling(canvas: Canvas, w: Float, h: Float, density: Float) {
        bgPaint.shader = LinearGradient(0f, 0f, w, h, Color.parseColor("#0B0F28"), Color.parseColor("#25164A"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        // Neon bowling lane deck & bumper rails
        paint.color = Color.parseColor("#161F42")
        canvas.drawRect(0f, h * 0.15f, w, h * 0.90f, paint)
        paint.color = RetroUi.MIKU_TEAL
        canvas.drawRect(0f, h * 0.15f, w, h * 0.165f, paint)
        paint.color = RetroUi.MIKU_PINK
        canvas.drawRect(0f, h * 0.885f, w, h * 0.90f, paint)

        // Aiming laser line when ready to kick
        if (shells.isEmpty() && frameResetTimer <= 0f) {
            val angle = sin(aimPhase).toFloat() * 0.58f
            paint.color = Color.argb(180, 255, 213, 79)
            paint.strokeWidth = 3f * density
            canvas.drawLine(
                w * 0.16f, h * 0.52f,
                w * 0.16f + cos(angle) * w * 0.28f,
                h * 0.52f + sin(angle) * h * 0.45f,
                paint
            )
        }

        val frame = (clock * 7f).toInt()
        // Diva kicker on the left
        val diva = PixelArtSprites.getCharacterSprite(character, if (shells.isNotEmpty()) SpritePose.JUMP else SpritePose.IDLE, true, false)
        val divaH = min(w, h) * 0.18f
        dst.set(w * 0.06f, h * 0.52f - divaH * 0.5f, w * 0.06f + divaH * 0.78f, h * 0.52f + divaH * 0.5f)
        PixelArtSprites.drawScaled(canvas, diva, dst)

        // Target Glitch-Bot pins & Golden Star pins!
        val pinSz = min(w, h) * 0.085f
        for (pin in pins) {
            if (!pin.alive) continue
            dst.set(pin.x * w - pinSz * 0.5f, pin.y * h - pinSz * 0.5f, pin.x * w + pinSz * 0.5f, pin.y * h + pinSz * 0.5f)
            val key = if (pin.golden) "STAR_COIN" else "ENEMY_GLITCH"
            PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile(key, LevelTheme.NEON_UNDERGROUND, frame), dst)
        }

        // Active Kicked Beat-Shells!
        for (sh in shells) {
            dst.set(sh.x * w - pinSz * 0.48f, sh.y * h - pinSz * 0.48f, sh.x * w + pinSz * 0.48f, sh.y * h + pinSz * 0.48f)
            PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("ENEMY_SHELL_TUCK", LevelTheme.NEON_UNDERGROUND, frame), dst)
        }

        drawMiniHud(canvas, w, h, "SCORE $score", "ROUND $bowlingFrame/10", "TAP ANYWHERE TO KICK!")
    }

    // ==================== 4. SKY HOP ENDLESS ====================
    private fun stepSkyHop(dt: Float) {
        val accel = 1.9f * character.speedMultiplier
        hopVx = if (hopSteer != 0f) {
            hopFacingRight = hopSteer > 0f
            (hopVx + hopSteer * accel * dt).coerceIn(-0.78f, 0.78f)
        } else {
            hopVx * (1f - min(1f, dt * 6f))
        }
        hopX += hopVx * dt
        // Classic horizontal screen wrap!
        if (hopX < -0.04f) hopX = 1.03f
        if (hopX > 1.04f) hopX = -0.03f

        val prevY = hopY
        hopVy += 2.35f * character.gravityMultiplier * dt
        hopY += hopVy * dt

        // Moving platforms update
        for (pl in skyPlats) {
            if (pl.moving) {
                pl.x += pl.vx * dt
                if (pl.x < 0.04f) { pl.x = 0.04f; pl.vx = abs(pl.vx) }
                if (pl.x + pl.w > 0.96f) { pl.x = 0.96f - pl.w; pl.vx = -abs(pl.vx) }
            }
        }

        // Bounce off platforms when falling!
        if (hopVy > 0f) {
            for (pl in skyPlats) {
                if (hopX in (pl.x - 0.03f)..(pl.x + pl.w + 0.03f) && prevY <= pl.y + 0.02f && hopY >= pl.y - 0.02f) {
                    hopY = pl.y
                    hopVy = -1.24f * character.jumpMultiplier
                    ChiptuneEngine.playSfx(SfxType.JUMP)
                    break
                }
            }
        }

        // Collect floating coins for bonus meters!
        for (coin in skyCoins) {
            if (!coin.collected && abs(hopX - coin.x) < 0.06f && abs(hopY - 0.06f - coin.y) < 0.07f) {
                coin.collected = true
                hopMaxHeight += 0.25f
                ChiptuneEngine.playSfx(SfxType.COIN)
                popups += Popup("+25M", coin.x, (coin.y - hopCamY).coerceIn(0.15f, 0.85f), RetroUi.GOLD)
            }
        }

        // Scroll camera upward as player climbs!
        if (hopY < hopCamY + 0.42f) {
            hopCamY = hopY - 0.42f
        }
        val altitude = max(0f, -hopCamY)
        if (altitude > hopMaxHeight) hopMaxHeight = altitude
        score = (hopMaxHeight * 100f).toInt()

        // Generate fresh sky platforms above the camera
        var highestY = skyPlats.minOfOrNull { it.y } ?: 0f
        while (highestY > hopCamY - 1.2f) {
            val nextY = highestY - (0.14f + Random.nextFloat() * 0.055f)
            val pw = (0.17f - (score / 6000f) * 0.04f).coerceAtLeast(0.11f)
            val px = Random.nextFloat() * (0.86f - pw) + 0.07f
            val moving = Random.nextFloat() < (0.28f + score / 4000f).coerceAtMost(0.65f)
            val vx = if (moving) (0.20f + Random.nextFloat() * 0.20f) * (if (Random.nextBoolean()) 1f else -1f) else 0f
            skyPlats += SkyPlat(px, nextY, pw, moving, vx, beatPink = Random.nextFloat() < 0.35f)
            if (Random.nextFloat() < 0.45f) skyCoins += SkyCoin(px + pw * 0.5f, nextY - 0.07f)
            highestY = nextY
        }
        skyPlats.removeAll { it.y > hopCamY + 1.2f }
        skyCoins.removeAll { it.collected || it.y > hopCamY + 1.2f }

        // Fell below camera -> finish!
        if (hopY > hopCamY + 1.08f) {
            ChiptuneEngine.playSfx(SfxType.DAMAGE)
            triggerFinish()
        }
    }

    private fun drawSkyHop(canvas: Canvas, w: Float, h: Float, density: Float) {
        bgPaint.shader = LinearGradient(0f, 0f, 0f, h, Color.parseColor("#0B1135"), Color.parseColor("#542C85"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        val frame = (clock * 8f).toInt()
        // Platforms
        for (pl in skyPlats) {
            val sy = (pl.y - hopCamY) * h
            if (sy < -40f || sy > h + 40f) continue
            val rect = RectF(pl.x * w, sy, (pl.x + pl.w) * w, sy + 16f * density)
            paint.color = when {
                pl.moving -> RetroUi.GOLD
                pl.beatPink -> RetroUi.MIKU_PINK
                else -> RetroUi.MIKU_TEAL
            }
            canvas.drawRoundRect(rect, 8f * density, 8f * density, paint)
            paint.color = Color.WHITE
            canvas.drawRoundRect(rect.left + 6f, rect.top + 3f, rect.right - 6f, rect.top + 6f * density, 4f, 4f, paint)
        }

        // Coins
        val coinSz = min(w, h) * 0.065f
        for (coin in skyCoins) {
            val sy = (coin.y - hopCamY) * h
            if (sy < -40f || sy > h + 40f) continue
            dst.set(coin.x * w - coinSz * 0.5f, sy - coinSz * 0.5f, coin.x * w + coinSz * 0.5f, sy + coinSz * 0.5f)
            PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("COIN", LevelTheme.SKY_SYNTHWAY, frame), dst)
        }

        // Diva Climber!
        val bmp = PixelArtSprites.getCharacterSprite(character, if (hopVy < 0f) SpritePose.JUMP else SpritePose.IDLE, hopFacingRight, false)
        val divaH = min(w, h) * 0.15f
        val divaW = divaH * 0.78f
        val py = (hopY - hopCamY) * h
        dst.set(hopX * w - divaW * 0.5f, py - divaH, hopX * w + divaW * 0.5f, py)
        PixelArtSprites.drawScaled(canvas, bmp, dst)

        drawMiniHud(canvas, w, h, "HEIGHT ${score}M", character.shortName, "HOLD LEFT / RIGHT TO STEER")
    }

    private fun drawMiniHud(canvas: Canvas, w: Float, h: Float, left: String, mid: String, right: String) {
        val barH = h * 0.11f
        paint.color = Color.argb(175, 10, 14, 30)
        canvas.drawRect(0f, 0f, w, barH, paint)
        paint.color = character.hairColor
        canvas.drawRect(0f, barH - 3f, w, barH, paint)

        val sz = (min(w, h) * 0.042f).coerceIn(18f, 36f)
        textPaint.textSize = sz
        val ty = barH * 0.68f
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.color = RetroUi.GOLD
        canvas.drawText(left, w * 0.03f, ty, textPaint)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.color = RetroUi.MIKU_CYAN
        canvas.drawText(mid, w * 0.44f, ty, textPaint)
        textPaint.color = Color.WHITE
        textPaint.textSize = sz * 0.85f
        canvas.drawText(right, w * 0.71f, ty, textPaint)
        textPaint.textAlign = Paint.Align.LEFT
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val idx = event.actionIndex
        val x = event.getX(idx)
        val y = event.getY(idx)
        val density = resources.displayMetrics.density.coerceAtLeast(1f)

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            val pad = 12f * density
            if (x >= exitBtn.left - pad && x <= exitBtn.right + pad && y >= exitBtn.top - pad && y <= exitBtn.bottom + pad) {
                onExitRequested()
                return true
            }
        }
        if (finished) return true

        val w = width.toFloat().coerceAtLeast(1f)
        when (kind) {
            MiniGameKind.RHYTHM_TAP -> {
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                    val laneW = w * 0.155f
                    val startX = w * 0.16f
                    val step = laneW + w * 0.015f
                    val lane = ((x - startX) / step).toInt()
                    if (lane in 0..3) hitRhythmLane(lane)
                }
            }
            MiniGameKind.LEEK_CATCH -> {
                if (action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL) {
                    catcherTargetX = (x / w).coerceIn(0.06f, 0.94f)
                }
            }
            MiniGameKind.SHELL_BOWLING -> {
                if (action == MotionEvent.ACTION_DOWN) {
                    kickBowlingShell()
                }
            }
            MiniGameKind.SKY_HOP -> {
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    hopSteer = 0f
                } else {
                    hopSteer = if (x < w * 0.5f) -1f else 1f
                }
            }
            MiniGameKind.CARD_MATCH -> {
                if (action == MotionEvent.ACTION_DOWN) {
                    handleCardMatchTap(x, y, w, height.toFloat().coerceAtLeast(1f))
                }
            }
            MiniGameKind.WHACK_PLANT -> {
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                    handleWhackTap(x, y, w, height.toFloat().coerceAtLeast(1f))
                }
            }
            MiniGameKind.MELODY_MEMORY -> {
                if (action == MotionEvent.ACTION_DOWN) {
                    handleMelodyTap(x, y, w, height.toFloat().coerceAtLeast(1f))
                }
            }
            MiniGameKind.PIXEL_DRAW -> Unit
        }
        return true
    }

    // ==================== 5. DIVA CARD MATCH ====================
    private fun stepCardMatch(dt: Float) {
        if (cardFlipBackTimer > 0f) {
            cardFlipBackTimer -= dt
            if (cardFlipBackTimer <= 0f) {
                if (cardFirstIdx in matchCards.indices) matchCards[cardFirstIdx].faceUp = false
                if (cardSecondIdx in matchCards.indices) matchCards[cardSecondIdx].faceUp = false
                cardFirstIdx = -1
                cardSecondIdx = -1
            }
        }
    }

    private fun cardRect(idx: Int, w: Float, h: Float): RectF {
        val col = idx % 4
        val row = idx / 4
        val topY = h * 0.15f
        val areaW = w * 0.80f
        val areaH = h * 0.78f
        val leftX = w * 0.10f
        val cellW = areaW / 4f
        val cellH = areaH / 3f
        val pad = min(cellW, cellH) * 0.08f
        return RectF(
            leftX + col * cellW + pad,
            topY + row * cellH + pad,
            leftX + (col + 1) * cellW - pad,
            topY + (row + 1) * cellH - pad
        )
    }

    private fun handleCardMatchTap(x: Float, y: Float, w: Float, h: Float) {
        if (cardFlipBackTimer > 0f) return
        for (i in matchCards.indices) {
            val r = cardRect(i, w, h)
            if (r.contains(x, y)) {
                val c = matchCards[i]
                if (c.faceUp || c.matched) return
                c.faceUp = true
                ChiptuneEngine.playSfx(SfxType.MENU_MOVE)
                if (cardFirstIdx == -1) {
                    cardFirstIdx = i
                } else if (cardSecondIdx == -1 && i != cardFirstIdx) {
                    cardSecondIdx = i
                    cardMoves++
                    val first = matchCards[cardFirstIdx]
                    if (first.diva == c.diva) {
                        first.matched = true
                        c.matched = true
                        cardMatchedPairs++
                        combo++
                        val pts = 400 * combo.coerceAtMost(4)
                        score += pts
                        ChiptuneEngine.playSfx(SfxType.STAR_COIN)
                        popups += Popup("MATCH! +$pts", r.centerX() / w, r.centerY() / h, RetroUi.GOLD)
                        cardFirstIdx = -1
                        cardSecondIdx = -1
                        if (cardMatchedPairs >= 6) {
                            val bonus = ((22 - cardMoves).coerceAtLeast(1)) * 250
                            score += bonus
                            popups += Popup("CLEAR BONUS +$bonus!", 0.5f, 0.5f, RetroUi.MIKU_CYAN)
                            triggerFinish()
                        }
                    } else {
                        combo = 0
                        cardFlipBackTimer = 0.72f
                        ChiptuneEngine.playSfx(SfxType.BLOCK_BUMP)
                    }
                }
                return
            }
        }
    }

    private fun drawCardMatch(canvas: Canvas, w: Float, h: Float, density: Float) {
        bgPaint.shader = LinearGradient(0f, 0f, w, h, Color.parseColor("#160E33"), Color.parseColor("#2E144D"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        for (i in matchCards.indices) {
            val c = matchCards[i]
            val r = cardRect(i, w, h)
            val rad = 12f * density
            if (c.faceUp || c.matched) {
                paint.color = if (c.matched) Color.parseColor("#1B3B3E") else Color.parseColor("#1E294D")
                canvas.drawRoundRect(r, rad, rad, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 3f * density
                paint.color = if (c.matched) RetroUi.GOLD else c.diva.hairColor
                canvas.drawRoundRect(r, rad, rad, paint)
                paint.style = Paint.Style.FILL

                val spH = r.height() * 0.64f
                val spW = spH * (16f / 22f)
                dst.set(r.centerX() - spW * 0.5f, r.top + r.height() * 0.08f, r.centerX() + spW * 0.5f, r.top + r.height() * 0.08f + spH)
                val bmp = PixelArtSprites.getCharacterSprite(c.diva, if (c.matched) SpritePose.JUMP else SpritePose.IDLE, true, false)
                PixelArtSprites.drawScaled(canvas, bmp, dst)

                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = (r.height() * 0.16f).coerceIn(14f, 26f)
                textPaint.color = c.diva.hairColor
                canvas.drawText(c.diva.shortName, r.centerX(), r.bottom - r.height() * 0.09f, textPaint)
            } else {
                paint.color = Color.parseColor("#C98A1A")
                canvas.drawRoundRect(r, rad, rad, paint)
                paint.color = Color.parseColor("#F5C13B")
                canvas.drawRoundRect(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 8f, rad * 0.8f, rad * 0.8f, paint)
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = (r.height() * 0.44f).coerceIn(22f, 52f)
                textPaint.color = Color.parseColor("#5C2D00")
                canvas.drawText("?", r.centerX(), r.centerY() + textPaint.textSize * 0.35f, textPaint)
            }
        }
        textPaint.textAlign = Paint.Align.LEFT
        drawMiniHud(canvas, w, h, "SCORE $score", "PAIRS $cardMatchedPairs/6", "MOVES $cardMoves")
    }

    // ==================== 6. WHACK-A-PLANT ====================
    private fun stepWhackPlant(dt: Float) {
        timeLeft = max(0f, timeLeft - dt)
        if (timeLeft <= 0f) {
            triggerFinish()
            return
        }
        for (h in whackHoles) {
            if (h.hitFlash > 0f) h.hitFlash = max(0f, h.hitFlash - dt * 3.5f)
            if (h.kind != 0) {
                h.timer -= dt
                if (h.timer <= 0f) {
                    if (h.kind == 1) combo = 0
                    h.kind = 0
                }
            }
        }
        whackSpawnCd -= dt
        if (whackSpawnCd <= 0f) {
            val emptyIndices = whackHoles.indices.filter { whackHoles[it].kind == 0 }
            if (emptyIndices.isNotEmpty()) {
                val pick = emptyIndices[Random.nextInt(emptyIndices.size)]
                val roll = Random.nextFloat()
                val hole = whackHoles[pick]
                val speedUp = (45f - timeLeft) * 0.014f
                hole.kind = when {
                    roll < 0.16f -> 3 // Glitch Bomb!
                    roll < 0.32f -> 2 // Golden Star Plant!
                    else -> 1         // Speaker Plant
                }
                hole.maxTime = (1.35f - speedUp).coerceAtLeast(0.62f)
                hole.timer = hole.maxTime
            }
            whackSpawnCd = (0.68f - (45f - timeLeft) * 0.008f).coerceAtLeast(0.28f)
        }
    }

    private fun whackHoleRect(idx: Int, w: Float, h: Float): RectF {
        val col = idx % 3
        val row = idx / 3
        val areaW = w * 0.72f
        val areaH = h * 0.78f
        val leftX = w * 0.14f
        val topY = h * 0.15f
        val cellW = areaW / 3f
        val cellH = areaH / 3f
        val pad = min(cellW, cellH) * 0.10f
        return RectF(
            leftX + col * cellW + pad,
            topY + row * cellH + pad,
            leftX + (col + 1) * cellW - pad,
            topY + (row + 1) * cellH - pad
        )
    }

    private fun handleWhackTap(x: Float, y: Float, w: Float, h: Float) {
        for (i in whackHoles.indices) {
            val r = whackHoleRect(i, w, h)
            if (r.contains(x, y)) {
                val hole = whackHoles[i]
                if (hole.kind == 0) return
                when (hole.kind) {
                    1 -> {
                        combo++
                        val pts = 120 * (1 + combo / 4).coerceAtMost(4)
                        score += pts
                        ChiptuneEngine.playSfx(SfxType.STOMP)
                        popups += Popup("+$pts", r.centerX() / w, r.centerY() / h, RetroUi.MIKU_CYAN)
                    }
                    2 -> {
                        combo += 2
                        score += 400
                        ChiptuneEngine.playSfx(SfxType.STAR_COIN)
                        popups += Popup("STAR +400!", r.centerX() / w, r.centerY() / h, RetroUi.GOLD)
                    }
                    3 -> {
                        combo = 0
                        score = (score - 200).coerceAtLeast(0)
                        ChiptuneEngine.playSfx(SfxType.DAMAGE)
                        popups += Popup("BOMB -200!", r.centerX() / w, r.centerY() / h, Color.parseColor("#EF4444"))
                    }
                }
                hole.kind = 0
                hole.hitFlash = 1f
                return
            }
        }
    }

    private fun drawWhackPlant(canvas: Canvas, w: Float, h: Float, density: Float) {
        bgPaint.shader = LinearGradient(0f, 0f, 0f, h, Color.parseColor("#0D263E"), Color.parseColor("#183E3A"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        val frame = (clock * 8f).toInt()
        for (i in whackHoles.indices) {
            val hole = whackHoles[i]
            val r = whackHoleRect(i, w, h)
            val pipeTop = r.bottom - r.height() * 0.42f

            // Pop-up enemy behind pipe lip!
            if (hole.kind != 0) {
                val progress = 1f - (hole.timer / hole.maxTime).coerceIn(0f, 1f)
                val rise = sin(progress * Math.PI).toFloat().coerceIn(0f, 1f)
                val sz = min(r.width(), r.height()) * 0.56f
                val py = pipeTop - sz * rise * 0.92f + sz * 0.12f
                dst.set(r.centerX() - sz * 0.5f, py, r.centerX() + sz * 0.5f, py + sz)
                when (hole.kind) {
                    1 -> PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("ENEMY_SPEAKER", LevelTheme.MELODY_MEADOW, frame), dst)
                    2 -> PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("STAR_COIN", LevelTheme.MELODY_MEADOW, frame), dst)
                    3 -> {
                        paint.color = Color.parseColor("#EF4444")
                        canvas.drawCircle(dst.centerX(), dst.centerY(), sz * 0.40f, paint)
                        textPaint.textAlign = Paint.Align.CENTER
                        textPaint.textSize = sz * 0.46f
                        textPaint.color = Color.WHITE
                        canvas.drawText("💣", dst.centerX(), dst.centerY() + sz * 0.16f, textPaint)
                    }
                }
            }

            // Neon green warp pipe mouth
            paint.color = if (hole.hitFlash > 0f) RetroUi.GOLD else Color.parseColor("#10B981")
            canvas.drawRoundRect(r.left + r.width() * 0.08f, pipeTop, r.right - r.width() * 0.08f, r.bottom, 8f * density, 8f * density, paint)
            paint.color = Color.parseColor("#047857")
            canvas.drawRoundRect(r.left + r.width() * 0.16f, pipeTop + r.height() * 0.14f, r.right - r.width() * 0.16f, r.bottom, 6f * density, 6f * density, paint)
            paint.color = Color.parseColor("#6EE7B7")
            canvas.drawRect(r.left + r.width() * 0.14f, pipeTop + 3f, r.left + r.width() * 0.24f, r.bottom - 3f, paint)
        }
        textPaint.textAlign = Paint.Align.LEFT
        drawMiniHud(canvas, w, h, "SCORE $score", "COMBO x$combo", "TIME ${timeLeft.toInt()}s")
    }

    // ==================== 7. MELODY MEMORY (SIMON SAYS) ====================
    private fun playMelodyPadTone(padIdx: Int) {
        melodyPadFlash[padIdx] = 1f
        val sfx = when (padIdx) {
            0 -> SfxType.COIN
            1 -> SfxType.JUMP
            2 -> SfxType.STAR_COIN
            else -> SfxType.CHECKPOINT
        }
        ChiptuneEngine.playSfx(sfx)
    }

    private fun stepMelodyMemory(dt: Float) {
        for (i in 0..3) melodyPadFlash[i] = max(0f, melodyPadFlash[i] - dt * 2.8f)
        if (!melodyShowing) return

        melodyShowTimer -= dt
        if (melodyShowTimer <= 0f) {
            if (melodyShowIdx < melodySeq.size) {
                playMelodyPadTone(melodySeq[melodyShowIdx])
                melodyShowIdx++
                melodyShowTimer = (0.58f - melodyRound * 0.025f).coerceAtLeast(0.30f)
            } else {
                melodyShowing = false
                melodyInputIdx = 0
            }
        }
    }

    private fun melodyPadRect(idx: Int, w: Float, h: Float): RectF {
        val col = idx % 2
        val row = idx / 2
        val areaW = w * 0.64f
        val areaH = h * 0.68f
        val leftX = w * 0.18f
        val topY = h * 0.22f
        val cw = areaW / 2f
        val ch = areaH / 2f
        val pad = min(cw, ch) * 0.08f
        return RectF(leftX + col * cw + pad, topY + row * ch + pad, leftX + (col + 1) * cw - pad, topY + (row + 1) * ch - pad)
    }

    private fun handleMelodyTap(x: Float, y: Float, w: Float, h: Float) {
        if (melodyShowing) return
        for (i in 0..3) {
            val r = melodyPadRect(i, w, h)
            if (r.contains(x, y)) {
                playMelodyPadTone(i)
                if (i == melodySeq[melodyInputIdx]) {
                    melodyInputIdx++
                    score += 100
                    if (melodyInputIdx >= melodySeq.size) {
                        val roundBonus = 250 * melodyRound
                        score += roundBonus
                        popups += Popup("ROUND $melodyRound CLEAR! +$roundBonus", 0.5f, 0.20f, RetroUi.GOLD)
                        melodyRound++
                        melodySeq += Random.nextInt(4)
                        melodyShowing = true
                        melodyShowIdx = 0
                        melodyShowTimer = 0.85f
                    }
                } else {
                    ChiptuneEngine.playSfx(SfxType.DAMAGE)
                    popups += Popup("OOPS! FINAL: $score", 0.5f, 0.5f, Color.parseColor("#FF4D6D"))
                    triggerFinish()
                }
                return
            }
        }
    }

    private fun drawMelodyMemory(canvas: Canvas, w: Float, h: Float, density: Float) {
        bgPaint.shader = LinearGradient(0f, 0f, w, h, Color.parseColor("#0B0D24"), Color.parseColor("#241247"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        val padColors = intArrayOf(
            Color.parseColor("#39C5BB"),
            Color.parseColor("#FF4D8D"),
            Color.parseColor("#FFD54F"),
            Color.parseColor("#A78BFA")
        )
        val padLabels = arrayOf("♪ MIKU", "♫ TETO", "★ RIN", "◆ LUKA")

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = (min(w, h) * 0.044f).coerceIn(18f, 32f)
        textPaint.color = if (melodyShowing) RetroUi.GOLD else RetroUi.MIKU_CYAN
        val statusText = if (melodyShowing) "👀 WATCH & LISTEN..." else "🎹 YOUR TURN! (${melodyInputIdx}/${melodySeq.size})"
        canvas.drawText(statusText, w * 0.5f, h * 0.18f, textPaint)

        for (i in 0..3) {
            val r = melodyPadRect(i, w, h)
            val lit = melodyPadFlash[i] > 0.08f
            val baseCol = padColors[i]
            val rad = 16f * density

            paint.color = if (lit) Color.WHITE else RetroUi.darken(baseCol, 0.45f)
            canvas.drawRoundRect(r, rad, rad, paint)
            paint.color = if (lit) RetroUi.lighten(baseCol, 0.35f) else RetroUi.darken(baseCol, 0.65f)
            canvas.drawRoundRect(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 8f, rad * 0.85f, rad * 0.85f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = (if (lit) 5f else 3f) * density
            paint.color = if (lit) Color.WHITE else baseCol
            canvas.drawRoundRect(r, rad, rad, paint)
            paint.style = Paint.Style.FILL

            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = (r.height() * 0.28f).coerceIn(18f, 36f)
            textPaint.color = Color.WHITE
            canvas.drawText(padLabels[i], r.centerX(), r.centerY() + textPaint.textSize * 0.34f, textPaint)
        }
        textPaint.textAlign = Paint.Align.LEFT
        drawMiniHud(canvas, w, h, "SCORE $score", "ROUND $melodyRound", "NOTES ${melodySeq.size}")
    }
}
