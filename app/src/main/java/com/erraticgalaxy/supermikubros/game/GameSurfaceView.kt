package com.erraticgalaxy.supermikubros.game

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.AttributeSet
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.erraticgalaxy.supermikubros.data.ControlLayoutMode
import com.erraticgalaxy.supermikubros.data.ControlStyle
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.graphics.LevelTheme
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.graphics.SpritePose
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class GameSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SurfaceView(context, attrs), SurfaceHolder.Callback {

    val settings = SettingsManager(context)
    var engine: GameEngine = GameEngine(
        character = settings.selectedCharacter,
        startingLives = settings.difficulty.startingLives
    )

    var showControls: Boolean = true
    var paused: Boolean = false
    var onPauseRequested: (() -> Unit)? = null

    private var renderThread: Thread? = null
    @Volatile private var running = false

    // Input tracking (multi-touch + keyboard/gamepad)
    private val touchInput = InputState()
    private val keyInput = InputState()
    private val combinedInput = InputState()

    // Virtual button hitboxes computed per screen size (phone & tablet responsive)
    private val leftBtn = RectF()
    private val rightBtn = RectF()
    private val jumpBtn = RectF()
    private val runBtn = RectF()
    private val pauseBtn = RectF()
    private val warpBtn = RectF()
    private var analogCenterX = 0f
    private var analogCenterY = 0f
    private var analogRadius = 90f
    private var analogPointerId = -1
    private var analogKnobX = 0f
    private var analogKnobY = 0f

    // Reusable Paints
    private val bgPaint = Paint()
    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
    }
    private val hudShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CC0A0D1A")
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
    }
    private val scanlinePaint = Paint().apply {
        color = Color.argb(38, 0, 0, 0)
        strokeWidth = 2f
    }
    private val dstRect = RectF()

    private var currentFps = 60
    private var frameCounter = 0
    private var fpsClockMs = 0L

    init {
        holder.addCallback(this)
        keepScreenOn = true
        isFocusable = true
        isFocusableInTouchMode = true
        val pixelFont = com.erraticgalaxy.supermikubros.ui.RetroUi.fontUiBold(context)
        hudPaint.typeface = pixelFont
        hudShadowPaint.typeface = pixelFont
        engine.onHaptic = { triggerHaptic() }
    }

    fun attachEngine(newEngine: GameEngine, enableControls: Boolean) {
        engine = newEngine
        showControls = enableControls
        engine.onHaptic = { triggerHaptic() }
    }

    private fun triggerHaptic() {
        if (!settings.hapticsEnabled) return
        try {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(18L)
            }
        } catch (_: Throwable) {
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        startLoop()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        recomputeControlRects(width.toFloat(), height.toFloat())
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        stopLoop()
    }

    fun startLoop() {
        if (running) return
        running = true
        renderThread = Thread(::gameLoop, "SuperMikuGameLoop").apply {
            start()
        }
    }

    fun stopLoop() {
        running = false
        try {
            renderThread?.join(500)
        } catch (_: InterruptedException) {
        }
        renderThread = null
    }

    private var lastLayoutScale = -1f
    private var lastLayoutMode: ControlLayoutMode? = null
    private var dpadSplitX = 0f

    fun refreshControlLayout() {
        if (width > 0 && height > 0) {
            recomputeControlRects(width.toFloat(), height.toFloat())
        }
    }

    private fun computeWorldHeight(h: Float): Float {
        return if (showControls && settings.controlLayout == ControlLayoutMode.RAISED_STAGE) {
            h * 0.77f
        } else {
            h
        }
    }

    private fun recomputeControlRects(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val scale = settings.buttonScale
        val mode = settings.controlLayout
        lastLayoutScale = scale
        lastLayoutMode = mode

        val m = computeControlMetrics(w, h, density, scale, mode)
        val bottomY = h - m.marginBottom

        // Large, big-finger-friendly D-Pad tucked neatly at the bottom
        leftBtn.set(m.marginX, bottomY - m.dpadH, m.marginX + m.dpadW, bottomY)
        rightBtn.set(leftBtn.right + m.dpadGap, bottomY - m.dpadH, leftBtn.right + m.dpadGap + m.dpadW, bottomY)
        dpadSplitX = (leftBtn.right + rightBtn.left) * 0.5f

        // Spacious Analog Joystick
        analogRadius = m.analogRadius
        analogCenterX = m.marginX + analogRadius * 1.2f
        analogCenterY = bottomY - analogRadius * 0.85f
        analogKnobX = analogCenterX
        analogKnobY = analogCenterY

        // Large, chunky right-side arcade buttons: JUMP (A) and RUN/FIRE (B)
        jumpBtn.set(
            w - m.marginX - m.btnSize,
            bottomY - m.btnSize,
            w - m.marginX,
            bottomY
        )
        runBtn.set(
            jumpBtn.left - m.btnGap - m.btnSize,
            bottomY - m.btnSize * 0.94f,
            jumpBtn.left - m.btnGap,
            bottomY + m.btnSize * 0.02f
        )

        // Comfortable top-right Pause button
        val topPad = safeClamp(10f * density, 4f, h * 0.03f)
        pauseBtn.set(w - m.marginX - m.pauseSize, topPad, w - m.marginX, topPad + m.pauseSize)

        // Contextual center-bottom Warp Pipe button (only shown when standing on a golden warp pipe!)
        val warpW = safeClamp(116f * density, 84f, w * 0.24f)
        val warpH = safeClamp(52f * density, 40f, m.dpadH * 0.85f)
        val warpCx = w * 0.5f
        warpBtn.set(warpCx - warpW * 0.5f, bottomY - warpH, warpCx + warpW * 0.5f, bottomY)
    }

    data class ControlMetrics(
        val marginX: Float,
        val marginBottom: Float,
        val dpadW: Float,
        val dpadH: Float,
        val dpadGap: Float,
        val analogRadius: Float,
        val btnSize: Float,
        val btnGap: Float,
        val pauseSize: Float
    )

    companion object {
        private fun safeClamp(value: Float, minVal: Float, maxVal: Float): Float {
            val lo = min(minVal, maxVal)
            val hi = max(minVal, maxVal)
            return value.coerceIn(lo, hi)
        }

        fun computeControlMetrics(
            w: Float,
            h: Float,
            rawDensity: Float,
            rawScale: Float,
            mode: ControlLayoutMode
        ): ControlMetrics {
            val density = rawDensity.coerceAtLeast(1f)
            val scale = rawScale.coerceIn(0.75f, 1.50f)

            val marginX = safeClamp(14f * density, w * 0.015f, w * 0.04f)
            val marginBottom = if (mode == ControlLayoutMode.RAISED_STAGE) {
                safeClamp(8f * density, 4f, h * 0.03f)
            } else {
                safeClamp(14f * density, 6f, h * 0.04f)
            }

            // Cap control height to available deck / screen height while keeping physical dp sizing
            // comfortable on both phones AND large tablets (never producing an empty coerceIn range).
            val maxCtrlH = if (mode == ControlLayoutMode.RAISED_STAGE) {
                min(h * 0.27f, max(h * 0.22f, 64f * density))
            } else {
                min(h * 0.32f, 118f * density * scale)
            }.coerceAtLeast(24f)

            val dpadWCap = min(w * 0.20f, 134f * density * scale).coerceAtLeast(24f)
            val dpadW = safeClamp(88f * density * scale, min(52f * density, dpadWCap), dpadWCap)

            val dpadH = safeClamp(78f * density * scale, min(48f * density, maxCtrlH), maxCtrlH)
            val dpadGap = safeClamp(10f * density, 4f, w * 0.025f)

            val analogCap = min(maxCtrlH * 0.58f, 82f * density * scale).coerceAtLeast(18f)
            val analogRadius = safeClamp(54f * density * scale, min(36f * density, analogCap), analogCap)

            val btnSize = safeClamp(78f * density * scale, min(48f * density, maxCtrlH), maxCtrlH)
            val btnGap = safeClamp(16f * density, 6f, w * 0.035f)

            val pauseCap = min(66f * density, h * 0.14f).coerceAtLeast(24f)
            val pauseSize = safeClamp(46f * density, min(36f * density, pauseCap), pauseCap)

            return ControlMetrics(
                marginX = marginX,
                marginBottom = marginBottom,
                dpadW = dpadW,
                dpadH = dpadH,
                dpadGap = dpadGap,
                analogRadius = analogRadius,
                btnSize = btnSize,
                btnGap = btnGap,
                pauseSize = pauseSize
            )
        }
    }

    private fun gameLoop() {
        var lastNs = System.nanoTime()
        fpsClockMs = System.currentTimeMillis()
        val fixedDt = 1f / 60f
        var accumulator = 0f

        while (running) {
            val nowNs = System.nanoTime()
            val frameSec = ((nowNs - lastNs) / 1_000_000_000.0).toFloat().coerceAtMost(0.08f)
            lastNs = nowNs

            if (!paused) {
                accumulator += frameSec
                val vpTiles = computeViewportTilesWidth(width.toFloat(), height.toFloat())
                mergeInputs()
                var subSteps = 0
                while (accumulator >= fixedDt && subSteps < 4) {
                    engine.step(fixedDt, combinedInput, vpTiles)
                    accumulator -= fixedDt
                    subSteps++
                }
            }

            val canvas = try {
                holder.lockCanvas()
            } catch (_: Throwable) {
                null
            }

            if (canvas != null) {
                try {
                    renderFrame(canvas)
                } finally {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (_: Throwable) {
                    }
                }
            }

            frameCounter++
            val nowMs = System.currentTimeMillis()
            if (nowMs - fpsClockMs >= 1000L) {
                currentFps = frameCounter
                frameCounter = 0
                fpsClockMs = nowMs
            }

            // Cap politely near 60 FPS
            val elapsedMs = (System.nanoTime() - nowNs) / 1_000_000L
            val sleepMs = 15L - elapsedMs
            if (sleepMs > 1L) {
                try {
                    Thread.sleep(sleepMs)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }
    }

    private fun computeViewportTilesWidth(w: Float, h: Float): Float {
        if (w <= 0f || h <= 0f) return 22f
        val worldH = computeWorldHeight(h)
        val tilePx = worldH / LevelLibrary.LEVEL_HEIGHT.toFloat()
        return (w / tilePx).coerceAtLeast(14f)
    }

    private fun mergeInputs() {
        combinedInput.left = touchInput.left || keyInput.left
        combinedInput.right = touchInput.right || keyInput.right
        combinedInput.jump = touchInput.jump || keyInput.jump
        combinedInput.runOrFire = touchInput.runOrFire || keyInput.runOrFire
        combinedInput.down = touchInput.down || keyInput.down
        combinedInput.analogX = if (abs(touchInput.analogX) > 0.1f) touchInput.analogX else keyInput.analogX
    }

    private fun renderFrame(canvas: Canvas) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        if (w <= 0f || h <= 0f) return
        if (leftBtn.isEmpty || lastLayoutScale != settings.buttonScale || lastLayoutMode != settings.controlLayout) {
            recomputeControlRects(w, h)
        }

        val worldH = computeWorldHeight(h)
        val tilePx = worldH / LevelLibrary.LEVEL_HEIGHT.toFloat()
        val camPx = engine.cameraX * tilePx
        val theme = engine.level.theme
        val animFrame = (engine.animClock * 7f).toInt()

        // Clip playable world cleanly above the bottom deck when Raised Stage is active
        canvas.save()
        canvas.clipRect(0f, 0f, w, worldH)

        // 1. Parallax 16-bit Background (with Concert Hype Spotlight burst on combos/checkpoints!)
        drawParallaxBackground(canvas, w, worldH, tilePx, theme)
        if (engine.hypeFlashTimer > 0f) {
            val alpha = (engine.hypeFlashTimer * 65f).toInt().coerceIn(0, 55)
            shapePaint.color = engine.character.hairColor
            shapePaint.alpha = alpha
            canvas.drawRect(0f, 0f, w, worldH, shapePaint)
            shapePaint.alpha = 255
        }

        // 1b. Behind-Tile Entities: Pipe Flowers (SPEAKER_PLANT) & emerging Power-Ups
        // Drawn BEFORE pipes & ?-blocks so flowers slide cleanly INTO/OUT OF pipe mouths!
        for (e in engine.enemies) {
            if (e.kind != EnemyKind.SPEAKER_PLANT) continue
            val sx = e.x * tilePx - camPx
            if (sx + e.width * tilePx < -tilePx || sx > w + tilePx) continue
            val sy = e.y * tilePx
            dstRect.set(sx, sy, sx + e.width * tilePx, sy + e.height * tilePx)
            PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("ENEMY_SPEAKER", theme, animFrame / 2), dstRect)
        }
        for (pu in engine.powerUps) {
            if (pu.emergeTimer <= 0f) continue
            val key = when (pu.kind) {
                PowerUpKind.SUPER_MIC -> "MIC_SUPER"
                PowerUpKind.DIVA_FLOWER -> "DIVA_FLOWER"
                PowerUpKind.STAR -> "STAR"
                PowerUpKind.ONE_UP -> "ONE_UP"
            }
            dstRect.set(
                pu.x * tilePx - camPx,
                pu.y * tilePx,
                (pu.x + 0.88f) * tilePx - camPx,
                (pu.y + 0.88f) * tilePx
            )
            PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile(key, theme, animFrame), dstRect)
        }

        // 2. Tilemap (drawn ON TOP of pipe flowers & emerging power-ups for authentic masking!)
        val startCol = max(0, kotlin.math.floor(engine.cameraX).toInt() - 1)
        val endCol = min(engine.level.width - 1, kotlin.math.ceil(engine.cameraX + w / tilePx).toInt() + 1)
        val beatWarnBlink = engine.beatWarningFlash && ((engine.animClock * 16f).toInt() % 2 == 0)

        for (ty in 0 until engine.level.height) {
            for (tx in startCol..endCol) {
                val tile = engine.level.getTile(tx, ty)
                if (tile == TileType.EMPTY || tile == TileType.HIDDEN_ONE_UP || tile == TileType.HIDDEN_COIN) continue

                val screenX = tx * tilePx - camPx
                var screenY = ty * tilePx

                // Bump bounce offset
                val bump = engine.bumpedBlocks.firstOrNull { it.tx == tx && it.ty == ty }
                if (bump != null) {
                    screenY -= sin((bump.timer / 0.16f) * Math.PI).toFloat() * tilePx * 0.28f
                }

                dstRect.set(screenX, screenY, screenX + tilePx + 0.5f, screenY + tilePx + 0.5f)

                when (tile) {
                    TileType.GROUND -> PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("GROUND", theme), dstRect)
                    TileType.BRICK, TileType.MULTI_COIN_BRICK ->
                        PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("BRICK", theme), dstRect)
                    TileType.Q_COIN, TileType.Q_POWER, TileType.Q_STAR, TileType.Q_ONE_UP ->
                        PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("QBLOCK", theme, animFrame), dstRect)
                    TileType.USED -> PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("USED", theme), dstRect)
                    TileType.HARD -> PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("HARD", theme), dstRect)
                    TileType.PIPE_TL -> {
                        val isWarp = engine.level.warpPipes.any { it.entryPipeX == tx && it.entryPipeTopY == ty }
                        val key = if (isWarp) "WARP_PIPE_TL" else "PIPE_TL"
                        PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile(key, theme, animFrame / 2), dstRect)
                    }
                    TileType.PIPE_TR -> {
                        val isWarp = engine.level.warpPipes.any { it.entryPipeX + 1 == tx && it.entryPipeTopY == ty }
                        val key = if (isWarp) "WARP_PIPE_TR" else "PIPE_TR"
                        PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile(key, theme, animFrame / 2), dstRect)
                    }
                    TileType.PIPE_BL -> PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("PIPE_BL", theme), dstRect)
                    TileType.PIPE_BR -> PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("PIPE_BR", theme), dstRect)
                    TileType.BRIDGE -> PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("BRIDGE", theme), dstRect)
                    TileType.LAVA -> PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("LAVA", theme, animFrame), dstRect)
                    TileType.COIN -> PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("COIN", theme, animFrame), dstRect)
                    TileType.AXE_SWITCH -> PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("AXE", theme, animFrame), dstRect)
                    TileType.CHECKPOINT -> {
                        val lit = engine.checkpointActivated && engine.checkpointTileX == tx && engine.checkpointTileY == ty
                        if (lit) {
                            // Vertical concert spotlight beam over lit mic stand!
                            shapePaint.color = engine.character.hairColor
                            shapePaint.alpha = 46
                            canvas.drawRect(screenX + tilePx * 0.15f, 0f, screenX + tilePx * 0.85f, screenY + tilePx, shapePaint)
                            shapePaint.alpha = 255
                        }
                        PixelArtSprites.drawScaled(
                            canvas,
                            PixelArtSprites.getTile(if (lit) "CHECKPOINT_ON" else "CHECKPOINT_OFF", theme, animFrame / 2),
                            dstRect
                        )
                    }
                    TileType.STAR_COIN -> {
                        // Oversized gleaming Golden Star Note with soft halo!
                        val bob = sin(engine.animClock * 4.5 + tx).toFloat() * tilePx * 0.12f
                        shapePaint.color = Color.argb(75, 255, 213, 79)
                        canvas.drawCircle(screenX + tilePx * 0.5f, screenY + tilePx * 0.5f + bob, tilePx * 0.68f, shapePaint)
                        dstRect.set(
                            screenX - tilePx * 0.12f,
                            screenY - tilePx * 0.12f + bob,
                            screenX + tilePx * 1.12f,
                            screenY + tilePx * 1.12f + bob
                        )
                        PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("STAR_COIN", theme, animFrame), dstRect)
                    }
                    TileType.BEAT_PINK -> {
                        val key = if (engine.beatPhaseA) "BEAT_PINK_ON" else "BEAT_PINK_OFF"
                        PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile(key, theme, if (beatWarnBlink) 1 else 0), dstRect)
                    }
                    TileType.BEAT_TEAL -> {
                        val key = if (!engine.beatPhaseA) "BEAT_TEAL_ON" else "BEAT_TEAL_OFF"
                        PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile(key, theme, if (beatWarnBlink) 1 else 0), dstRect)
                    }
                    TileType.CRACKED_BLOCK -> PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("CRACKED_BLOCK", theme), dstRect)
                    TileType.SPEED_PAD -> PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("SPEED_PAD", theme, animFrame), dstRect)
                    TileType.CANNON -> PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("CANNON", theme), dstRect)
                    TileType.FLAGPOLE -> {
                        shapePaint.color = Color.parseColor("#E2E8F0")
                        canvas.drawRect(screenX + tilePx * 0.44f, screenY, screenX + tilePx * 0.56f, screenY + tilePx, shapePaint)
                    }
                    TileType.FLAG_TOP -> {
                        shapePaint.color = Color.parseColor("#E2E8F0")
                        canvas.drawRect(screenX + tilePx * 0.44f, screenY + tilePx * 0.45f, screenX + tilePx * 0.56f, screenY + tilePx, shapePaint)
                        shapePaint.color = Color.parseColor("#39C5BB")
                        canvas.drawCircle(screenX + tilePx * 0.5f, screenY + tilePx * 0.4f, tilePx * 0.28f, shapePaint)
                        // Draw musical flag sliding down the pole!
                        val flagTopPx = engine.flagSlideY * tilePx
                        shapePaint.color = Color.parseColor("#FF4D8D")
                        canvas.drawRect(screenX - tilePx * 1.15f, flagTopPx, screenX + tilePx * 0.44f, flagTopPx + tilePx * 0.8f, shapePaint)
                        shapePaint.color = Color.WHITE
                        canvas.drawRect(screenX - tilePx * 0.75f, flagTopPx + tilePx * 0.2f, screenX - tilePx * 0.25f, flagTopPx + tilePx * 0.6f, shapePaint)
                    }
                    TileType.EMPTY, TileType.HIDDEN_ONE_UP, TileType.HIDDEN_COIN -> Unit
                }
            }
        }

        // 2b. Floating golden arrow indicator above enterable Warp Pipes!
        for (wp in engine.level.warpPipes) {
            val wx = (wp.entryPipeX + 1f) * tilePx - camPx
            if (wx < -tilePx * 2f || wx > w + tilePx * 2f) continue
            val isStanding = engine.activeWarpPrompt === wp
            val bob = sin(engine.animClock * 6.0).toFloat() * tilePx * 0.14f
            val wy = (wp.entryPipeTopY - 0.55f) * tilePx + bob
            hudPaint.textAlign = Paint.Align.CENTER
            hudPaint.textSize = tilePx * (if (isStanding) 0.50f else 0.36f)
            hudShadowPaint.textSize = hudPaint.textSize
            val label = if (isStanding) (if (wp.isBonusExit) "▼ EXIT" else "▼ WARP") else "▼"
            canvas.drawText(label, wx + 2f, wy + 2f, hudShadowPaint)
            hudPaint.color = if (isStanding) Color.parseColor("#63FFF4") else Color.parseColor("#FFD54F")
            canvas.drawText(label, wx, wy, hudPaint)
            hudPaint.textAlign = Paint.Align.LEFT
            hudPaint.color = Color.WHITE
        }

        // 2c. Spinning Laser Fire-Bars (Castle & Cavern hazards!)
        for (sp in engine.level.laserSpinners) {
            val cx = (sp.pivotX + 0.5f) * tilePx - camPx
            if (cx < -tilePx * 6f || cx > w + tilePx * 6f) continue
            val cy = (sp.pivotY + 0.5f) * tilePx
            val angle = engine.animClock * sp.speedRadPerSec + sp.startAngle
            // Center glowing hub
            shapePaint.color = Color.parseColor("#FFD54F")
            canvas.drawCircle(cx, cy, tilePx * 0.24f, shapePaint)
            for (k in 1..sp.orbCount) {
                val r = k * 0.62f * tilePx
                val ox = cx + cos(angle).toFloat() * r
                val oy = cy + sin(angle).toFloat() * r
                shapePaint.color = Color.argb(120, 255, 46, 122)
                canvas.drawCircle(ox, oy, tilePx * 0.34f, shapePaint)
                shapePaint.color = if ((animFrame + k) % 2 == 0) Color.parseColor("#FF2E7A") else Color.parseColor("#FF9800")
                canvas.drawCircle(ox, oy, tilePx * 0.23f, shapePaint)
                shapePaint.color = Color.WHITE
                canvas.drawCircle(ox, oy, tilePx * 0.10f, shapePaint)
            }
        }

        // Draw Concert Goal Castle right past the flagpole on non-boss levels
        if (!engine.level.isCastleBoss) {
            drawGoalCastle(canvas, (engine.level.goalTileX + 3) * tilePx - camPx, 13f * tilePx, tilePx)
        }

        // 3. Moving Platforms
        for (mp in engine.movingPlatforms) {
            val px = mp.x * tilePx - camPx
            val py = mp.y * tilePx
            for (i in 0 until mp.def.widthTiles) {
                dstRect.set(px + i * tilePx, py, px + (i + 1) * tilePx, py + tilePx)
                PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile("BRIDGE", theme), dstRect)
            }
        }

        // 4. Emerged Power-Ups
        for (pu in engine.powerUps) {
            if (pu.emergeTimer > 0f) continue
            val key = when (pu.kind) {
                PowerUpKind.SUPER_MIC -> "MIC_SUPER"
                PowerUpKind.DIVA_FLOWER -> "DIVA_FLOWER"
                PowerUpKind.STAR -> "STAR"
                PowerUpKind.ONE_UP -> "ONE_UP"
            }
            dstRect.set(
                pu.x * tilePx - camPx,
                pu.y * tilePx,
                (pu.x + 0.88f) * tilePx - camPx,
                (pu.y + 0.88f) * tilePx
            )
            PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile(key, theme, animFrame), dstRect)
        }

        // 5. Foreground Enemies (Glitch-Bots, Beat-Shells, Synth Bullets, Boss)
        for (e in engine.enemies) {
            if (e.kind == EnemyKind.SPEAKER_PLANT) continue
            val sx = e.x * tilePx - camPx
            if (sx + e.width * tilePx < -tilePx || sx > w + tilePx) continue
            val sy = e.y * tilePx
            val key = when (e.kind) {
                EnemyKind.GLITCH_BOT -> if (e.squished) "ENEMY_GLITCH_FLAT" else "ENEMY_GLITCH"
                EnemyKind.BEAT_SHELL -> if (e.inShell) "ENEMY_SHELL_TUCK" else "ENEMY_SHELL"
                EnemyKind.SPEAKER_PLANT -> "ENEMY_SPEAKER"
                EnemyKind.SYNTH_BULLET -> if (e.vx >= 0f) "ENEMY_BULLET_R" else "ENEMY_BULLET_L"
                EnemyKind.DIVA_BOSS -> "BOSS"
            }
            dstRect.set(sx, sy, sx + e.width * tilePx, sy + e.height * tilePx)
            PixelArtSprites.drawScaled(canvas, PixelArtSprites.getTile(key, theme, animFrame / 2), dstRect)

            // Boss HP bar above Glitch-Diva Mech
            if (e.kind == EnemyKind.DIVA_BOSS && e.alive) {
                val barW = e.width * tilePx
                val barH = tilePx * 0.18f
                shapePaint.color = Color.parseColor("#AA000000")
                canvas.drawRect(sx, sy - barH * 1.8f, sx + barW, sy - barH * 0.8f, shapePaint)
                shapePaint.color = Color.parseColor("#FF2E63")
                canvas.drawRect(sx, sy - barH * 1.8f, sx + barW * (e.hp / 5f), sy - barH * 0.8f, shapePaint)
            }
        }

        // 6. Player Character Sprite!
        val p = engine.player
        val blinkHide = p.invulnTimer > 0f && ((engine.animClock * 18f).toInt() % 2 == 0)
        if (!blinkHide) {
            val pose = when {
                !p.onGround -> SpritePose.JUMP
                abs(p.vx) > 0.35f -> if ((p.walkAnimTimer.toInt() % 2) == 0) SpritePose.WALK1 else SpritePose.WALK2
                else -> SpritePose.IDLE
            }
            val fireLook = p.power == PowerState.DIVA_FIRE || (p.starTimer > 0f && (animFrame % 2 == 0))
            val sprite = PixelArtSprites.getCharacterSprite(engine.character, pose, p.facingRight, fireLook)

            // Slight visual overshoot above hitbox so twin-tails/bows look lush
            val drawW = p.width * tilePx * 1.24f
            val drawH = p.height * tilePx * 1.12f
            val cx = (p.x + p.width * 0.5f) * tilePx - camPx
            val bottom = (p.y + p.height) * tilePx
            dstRect.set(cx - drawW * 0.5f, bottom - drawH, cx + drawW * 0.5f, bottom)

            if (p.starTimer > 0f) {
                shapePaint.color = Color.argb(95, 99, 255, 244)
                canvas.drawCircle(cx, bottom - drawH * 0.5f, drawH * 0.58f, shapePaint)
            }
            PixelArtSprites.drawScaled(canvas, sprite, dstRect)
        }

        // 7. Projectiles (Leeks, Baguettes, Carrot Lasers, Star Beams, Boss Bolts)
        for (pr in engine.projectiles) {
            val px = pr.x * tilePx - camPx
            val py = pr.y * tilePx
            val r = tilePx * (if (pr.fromPlayer) 0.22f else 0.26f)
            shapePaint.color = Color.WHITE
            canvas.drawCircle(px + r, py + r, r * 1.15f, shapePaint)
            shapePaint.color = pr.color
            canvas.drawCircle(px + r, py + r, r * 0.85f, shapePaint)
        }

        // 8. Particles & Floating Score Popups
        for (pt in engine.particles) {
            val px = pt.x * tilePx - camPx
            val py = pt.y * tilePx
            val alpha = ((pt.life / pt.maxLife) * 255).toInt().coerceIn(0, 255)
            val glyph = pt.glyph
            if (glyph != null) {
                hudPaint.textSize = (pt.size * tilePx * 2.2f).coerceAtLeast(tilePx * 0.42f)
                hudPaint.color = pt.color
                hudPaint.alpha = alpha
                canvas.drawText(glyph, px, py, hudPaint)
                hudPaint.alpha = 255
            } else {
                val sz = pt.size * tilePx
                shapePaint.color = pt.color
                shapePaint.alpha = alpha
                canvas.drawRect(px - sz * 0.5f, py - sz * 0.5f, px + sz * 0.5f, py + sz * 0.5f, shapePaint)
            }
        }
        shapePaint.alpha = 255

        hudPaint.textSize = tilePx * 0.52f
        hudShadowPaint.textSize = hudPaint.textSize
        for (ft in engine.floatingTexts) {
            val fx = ft.x * tilePx - camPx
            val fy = ft.y * tilePx
            canvas.drawText(ft.text, fx + 2f, fy + 2f, hudShadowPaint)
            hudPaint.color = ft.color
            canvas.drawText(ft.text, fx, fy, hudPaint)
        }
        hudPaint.color = Color.WHITE

        // 9. Optional CRT Retro Scanlines (over world viewport)
        if (settings.crtScanlines) {
            var y = 0f
            while (y < worldH) {
                canvas.drawLine(0f, y, w, y, scanlinePaint)
                y += 6f
            }
        }

        // End playable world clip
        canvas.restore()

        // 9b. Sleek Neon Arcade Control Deck (Raised Stage mode keeps buttons completely below the player!)
        if (worldH < h - 1f) {
            bgPaint.shader = LinearGradient(
                0f, worldH, 0f, h,
                Color.parseColor("#0B0F24"),
                Color.parseColor("#161D3A"),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, worldH, w, h, bgPaint)
            bgPaint.shader = null

            // Glowing horizon neon rail
            shapePaint.color = engine.character.hairColor
            canvas.drawRect(0f, worldH, w, worldH + 4f, shapePaint)
            shapePaint.color = Color.argb(70, 255, 77, 141)
            canvas.drawRect(0f, worldH + 4f, w, worldH + 8f, shapePaint)

            // Center mini equalizer + character perk badge in open center of deck
            val deckH = h - worldH
            val eqCount = 12
            val eqAreaW = (runBtn.left - rightBtn.right).coerceAtLeast(0f) * 0.65f
            if (eqAreaW > 80f) {
                val eqStartX = (rightBtn.right + runBtn.left) * 0.5f - eqAreaW * 0.5f
                val barW = (eqAreaW / eqCount) * 0.62f
                val step = eqAreaW / eqCount
                for (i in 0 until eqCount) {
                    val pulse = abs(sin(engine.animClock * 6.0 + i * 0.7)).toFloat()
                    val bh = deckH * (0.12f + pulse * 0.34f)
                    val bx = eqStartX + i * step
                    shapePaint.color = if (i % 2 == 0) Color.argb(85, 57, 197, 187) else Color.argb(85, 255, 77, 141)
                    canvas.drawRect(bx, h - bh - 6f, bx + barW, h - 6f, shapePaint)
                }
                hudPaint.textAlign = Paint.Align.CENTER
                hudPaint.textSize = (deckH * 0.19f).coerceIn(18f, 28f)
                hudPaint.color = Color.argb(185, 226, 232, 240)
                canvas.drawText(
                    "★ ${engine.character.abilityName.uppercase()} ★",
                    (rightBtn.right + runBtn.left) * 0.5f,
                    worldH + deckH * 0.36f,
                    hudPaint
                )
                hudPaint.textAlign = Paint.Align.LEFT
                hudPaint.color = Color.WHITE
            }
        }

        // 10. HUD & Responsive Multi-Touch Controls (hidden on Title attract background)
        if (showControls) {
            drawHud(canvas, w, worldH, tilePx)
            drawTouchControls(canvas)

            // Instant on-canvas GAME OVER visual backdrop if phase reached GAME_OVER
            if (engine.phase == GamePhase.GAME_OVER) {
                shapePaint.color = Color.argb(175, 18, 6, 16)
                canvas.drawRect(0f, 0f, w, worldH, shapePaint)
                hudPaint.textAlign = Paint.Align.CENTER
                hudPaint.typeface = com.erraticgalaxy.supermikubros.ui.RetroUi.fontDisplay(context)
                hudPaint.textSize = (min(w, worldH) * 0.14f).coerceIn(48f, 110f)
                hudPaint.color = Color.parseColor("#0B0D1A")
                canvas.drawText("GAME OVER", w * 0.5f + 5f, worldH * 0.52f + 5f, hudPaint)
                hudPaint.color = Color.parseColor("#FF4D6D")
                canvas.drawText("GAME OVER", w * 0.5f, worldH * 0.52f, hudPaint)
                hudPaint.typeface = com.erraticgalaxy.supermikubros.ui.RetroUi.fontUiBold(context)
                hudPaint.textAlign = Paint.Align.LEFT
                hudPaint.color = Color.WHITE
            }
        }
    }

    private fun drawParallaxBackground(canvas: Canvas, w: Float, h: Float, tilePx: Float, theme: LevelTheme) {
        val (topColor, botColor) = when (theme) {
            LevelTheme.MELODY_MEADOW -> Color.parseColor("#1D3E8A") to Color.parseColor("#6CE5F5")
            LevelTheme.NEON_UNDERGROUND -> Color.parseColor("#080B1A") to Color.parseColor("#1A1F4A")
            LevelTheme.SKY_SYNTHWAY -> Color.parseColor("#3B267D") to Color.parseColor("#FFA5C8")
            LevelTheme.DIVA_CASTLE -> Color.parseColor("#120918") to Color.parseColor("#3B1028")
            LevelTheme.SAKURA_HARBOR -> Color.parseColor("#5B247A") to Color.parseColor("#FF9A9E")
            LevelTheme.CYBER_SUBWAY -> Color.parseColor("#09061A") to Color.parseColor("#2A1459")
            LevelTheme.STARLIGHT_CONCERT -> Color.parseColor("#060B24") to Color.parseColor("#1E3A8A")
            LevelTheme.ENCORE_FORTRESS -> Color.parseColor("#140621") to Color.parseColor("#4C1D5F")
        }
        bgPaint.shader = LinearGradient(0f, 0f, 0f, h, topColor, botColor, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        val parallaxSlow = (engine.cameraX * tilePx * 0.22f)
        val parallaxMid = (engine.cameraX * tilePx * 0.45f)

        when (theme) {
            LevelTheme.MELODY_MEADOW, LevelTheme.SKY_SYNTHWAY, LevelTheme.SAKURA_HARBOR -> {
                // Distant synth mountains / sakura hills
                shapePaint.color = when (theme) {
                    LevelTheme.MELODY_MEADOW -> Color.parseColor("#258D86")
                    LevelTheme.SAKURA_HARBOR -> Color.parseColor("#883A6E")
                    else -> Color.parseColor("#6848A8")
                }
                val spacing = tilePx * 8f
                val startIdx = (parallaxSlow / spacing).toInt() - 1
                for (i in startIdx..(startIdx + (w / spacing).toInt() + 3)) {
                    val hx = i * spacing - parallaxSlow
                    val hillH = tilePx * (3.2f + (abs(i * 37) % 3) * 1.1f)
                    canvas.drawRect(hx, h - hillH - tilePx * 1.5f, hx + tilePx * 5.2f, h, shapePaint)
                }
                // Fluffy pixel clouds (warm pink-tinted in Sakura Harbor)
                shapePaint.color = if (theme == LevelTheme.SAKURA_HARBOR) Color.argb(200, 255, 224, 236) else Color.argb(210, 255, 255, 255)
                val cSpacing = tilePx * 7f
                val cStart = (parallaxMid / cSpacing).toInt() - 1
                for (i in cStart..(cStart + (w / cSpacing).toInt() + 3)) {
                    val cx = i * cSpacing - parallaxMid
                    val cy = tilePx * (1.8f + (abs(i * 19) % 3) * 1.2f)
                    canvas.drawRect(cx, cy, cx + tilePx * 2.8f, cy + tilePx * 0.85f, shapePaint)
                    canvas.drawRect(cx + tilePx * 0.5f, cy - tilePx * 0.45f, cx + tilePx * 2.2f, cy + tilePx * 0.1f, shapePaint)
                }
            }
            LevelTheme.NEON_UNDERGROUND, LevelTheme.CYBER_SUBWAY -> {
                // Animated synth equalizer columns in cavern / cyber subway background
                val spacing = tilePx * 2.5f
                val startIdx = (parallaxSlow / spacing).toInt() - 1
                for (i in startIdx..(startIdx + (w / spacing).toInt() + 3)) {
                    val bx = i * spacing - parallaxSlow
                    val barH = tilePx * (2f + (sin(engine.animClock * 3f + i) + 1f) * 2.2f)
                    shapePaint.color = if (theme == LevelTheme.CYBER_SUBWAY) {
                        if (i % 2 == 0) Color.argb(65, 255, 213, 79) else Color.argb(65, 167, 139, 250)
                    } else {
                        if (i % 2 == 0) Color.argb(55, 57, 197, 187) else Color.argb(55, 255, 77, 141)
                    }
                    canvas.drawRect(bx, h - barH, bx + tilePx * 1.4f, h, shapePaint)
                }
            }
            LevelTheme.STARLIGHT_CONCERT -> {
                // Twinkling pixel stars + concert sky spotlights!
                val sSpacing = tilePx * 3.5f
                val sStart = (parallaxSlow / sSpacing).toInt() - 1
                for (i in sStart..(sStart + (w / sSpacing).toInt() + 3)) {
                    val sx = i * sSpacing - parallaxSlow
                    val sy = tilePx * (1.2f + (abs(i * 29) % 7) * 1.1f)
                    shapePaint.color = if (i % 2 == 0) Color.parseColor("#FFF59D") else Color.parseColor("#63FFF4")
                    canvas.drawRect(sx, sy, sx + tilePx * 0.28f, sy + tilePx * 0.28f, shapePaint)
                }
                val beamSpace = tilePx * 9f
                val bStart = (parallaxMid / beamSpace).toInt() - 1
                for (i in bStart..(bStart + (w / beamSpace).toInt() + 2)) {
                    val bx = i * beamSpace - parallaxMid
                    shapePaint.color = if (i % 2 == 0) Color.argb(38, 57, 197, 187) else Color.argb(38, 255, 77, 141)
                    canvas.drawRect(bx, 0f, bx + tilePx * 2.1f, h, shapePaint)
                }
            }
            LevelTheme.DIVA_CASTLE, LevelTheme.ENCORE_FORTRESS -> {
                // Fortress glowing pillars
                val spacing = tilePx * 7f
                val startIdx = (parallaxSlow / spacing).toInt() - 1
                for (i in startIdx..(startIdx + (w / spacing).toInt() + 3)) {
                    val px = i * spacing - parallaxSlow
                    shapePaint.color = if (theme == LevelTheme.ENCORE_FORTRESS) Color.parseColor("#2A1240") else Color.parseColor("#281430")
                    canvas.drawRect(px, tilePx * 2f, px + tilePx * 2.0f, h, shapePaint)
                    shapePaint.color = if (theme == LevelTheme.ENCORE_FORTRESS) Color.parseColor("#FFD54F") else Color.parseColor("#FF4D8D")
                    canvas.drawRect(px + tilePx * 0.7f, tilePx * 4.5f, px + tilePx * 1.3f, tilePx * 6.5f, shapePaint)
                }
            }
        }
    }

    private fun drawGoalCastle(canvas: Canvas, x: Float, groundY: Float, tilePx: Float) {
        val cw = tilePx * 4.6f
        val ch = tilePx * 4.8f
        shapePaint.color = Color.parseColor("#2A324D")
        canvas.drawRect(x, groundY - ch, x + cw, groundY, shapePaint)
        // Battlements
        shapePaint.color = Color.parseColor("#39C5BB")
        for (i in 0..4 step 2) {
            canvas.drawRect(x + i * tilePx * 0.92f, groundY - ch - tilePx * 0.55f, x + (i + 0.9f) * tilePx * 0.92f, groundY - ch, shapePaint)
        }
        // Concert stage archway
        shapePaint.color = Color.parseColor("#0D1021")
        canvas.drawRect(x + cw * 0.34f, groundY - tilePx * 2.1f, x + cw * 0.66f, groundY, shapePaint)
        // Neon Miku star sign
        shapePaint.color = Color.parseColor("#FF4D8D")
        canvas.drawRect(x + cw * 0.25f, groundY - ch + tilePx * 0.6f, x + cw * 0.75f, groundY - ch + tilePx * 1.25f, shapePaint)
    }

    private fun drawHud(canvas: Canvas, w: Float, h: Float, tilePx: Float) {
        val barH = tilePx * 1.45f
        shapePaint.color = Color.argb(150, 10, 14, 30)
        canvas.drawRect(0f, 0f, w, barH, shapePaint)
        shapePaint.color = engine.character.hairColor
        canvas.drawRect(0f, barH - 3f, w, barH, shapePaint)

        val textSize = (min(w, h) * 0.036f).coerceIn(22f, 44f)
        hudPaint.textSize = textSize
        hudShadowPaint.textSize = textSize
        val y1 = barH * 0.44f
        val y2 = barH * 0.85f

        fun drawHudText(text: String, x: Float, y: Float, color: Int = Color.WHITE) {
            canvas.drawText(text, x + 2f, y + 2f, hudShadowPaint)
            hudPaint.color = color
            canvas.drawText(text, x, y, hudPaint)
        }

        val pad = w * 0.025f
        drawHudText(engine.character.shortName, pad, y1, engine.character.hairColor)
        drawHudText(String.format("%06d", engine.score), pad, y2)

        val c2 = w * 0.24f
        drawHudText("NOTES", c2, y1, Color.parseColor("#FFE652"))
        drawHudText("♪ x${String.format("%02d", engine.coins)}", c2, y2, Color.parseColor("#FFE652"))

        val c3 = w * 0.41f
        val starStr = (0..2).joinToString("") { bit ->
            if ((engine.collectedStarCoinsMask and (1 shl bit)) != 0) "★" else "☆"
        }
        drawHudText("W${engine.level.worldCode} $starStr", c3, y1, Color.parseColor("#FFD54F"))
        val subStatus = when {
            engine.inBonusRoom -> "SECRET VAULT"
            engine.checkpointActivated -> "✓ CHECKPOINT"
            else -> engine.level.worldCode
        }
        drawHudText(subStatus, c3, y2, if (engine.inBonusRoom) Color.parseColor("#63FFF4") else Color.parseColor("#A5F3FC"))

        val c4 = w * 0.62f
        drawHudText("TIME", c4, y1, Color.parseColor("#FCA5A5"))
        drawHudText(String.format("%03d", engine.timeRemaining.toInt()), c4, y2)

        val c5 = w * 0.76f
        val powerLabel = when {
            engine.player.starTimer > 0f -> "STAR!"
            engine.player.power == PowerState.DIVA_FIRE -> engine.character.projectileName.uppercase()
            engine.player.power == PowerState.SUPER -> "SUPER"
            else -> "NORMAL"
        }
        drawHudText("♥ x${engine.lives}", c5, y1, Color.parseColor("#FF4D8D"))
        drawHudText(powerLabel, c5, y2, Color.parseColor("#4ADE80"))

        if (settings.showFps) {
            hudPaint.textSize = textSize * 0.72f
            hudPaint.color = Color.parseColor("#94A3B8")
            canvas.drawText("${currentFps} FPS", pad, barH + textSize * 0.9f, hudPaint)
        }
        hudPaint.color = Color.WHITE
    }

    private fun drawTouchControls(canvas: Canvas) {
        val baseOpacity = settings.buttonOpacity
        val isRaised = settings.controlLayout == ControlLayoutMode.RAISED_STAGE
        val fillAlpha = ((if (isRaised) baseOpacity * 0.85f else baseOpacity * 0.52f) * 255).toInt().coerceIn(32, 220)
        val strokeAlpha = ((baseOpacity + 0.35f).coerceAtMost(0.95f) * 255).toInt().coerceIn(110, 245)

        fun drawButton(rect: RectF, label: String, pressed: Boolean, accent: Int, circular: Boolean = false) {
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = if (pressed) accent else Color.parseColor("#131B36")
            shapePaint.alpha = if (pressed) min(240, fillAlpha + 85) else fillAlpha
            val rad = if (circular) min(rect.width(), rect.height()) * 0.5f else min(rect.width(), rect.height()) * 0.28f
            canvas.drawRoundRect(rect, rad, rad, shapePaint)

            // Subtle top glass highlight
            shapePaint.color = Color.WHITE
            shapePaint.alpha = if (pressed) 55 else 24
            canvas.drawRoundRect(
                rect.left + 6f,
                rect.top + 5f,
                rect.right - 6f,
                rect.top + rect.height() * 0.42f,
                rad * 0.7f,
                rad * 0.7f,
                shapePaint
            )

            // Crisp glowing neon rim
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = if (pressed) 5f else 3.5f
            shapePaint.color = if (pressed) Color.WHITE else accent
            shapePaint.alpha = strokeAlpha
            canvas.drawRoundRect(rect, rad, rad, shapePaint)
            shapePaint.style = Paint.Style.FILL
            shapePaint.alpha = 255

            hudPaint.color = Color.WHITE
            hudPaint.alpha = strokeAlpha
            hudPaint.textSize = rect.height() * (if (label.length <= 2) 0.42f else 0.27f)
            hudPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(label, rect.centerX(), rect.centerY() + hudPaint.textSize * 0.35f, hudPaint)
            hudPaint.textAlign = Paint.Align.LEFT
            hudPaint.alpha = 255
        }

        if (settings.controlStyle == ControlStyle.DPAD) {
            drawButton(leftBtn, "◀", combinedInput.left, engine.character.hairColor)
            drawButton(rightBtn, "▶", combinedInput.right, engine.character.hairColor)
        } else {
            shapePaint.color = Color.parseColor("#131B36")
            shapePaint.alpha = fillAlpha
            canvas.drawCircle(analogCenterX, analogCenterY, analogRadius, shapePaint)
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = 3.5f
            shapePaint.color = engine.character.hairColor
            shapePaint.alpha = strokeAlpha
            canvas.drawCircle(analogCenterX, analogCenterY, analogRadius, shapePaint)
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = engine.character.hairColor
            shapePaint.alpha = strokeAlpha
            canvas.drawCircle(analogKnobX, analogKnobY, analogRadius * 0.40f, shapePaint)
            shapePaint.alpha = 255
        }

        val runLabel = if (engine.player.power == PowerState.DIVA_FIRE) "FIRE" else "RUN"
        drawButton(runBtn, runLabel, combinedInput.runOrFire, Color.parseColor("#FF4D8D"), circular = true)
        drawButton(jumpBtn, "JUMP", combinedInput.jump, Color.parseColor("#39C5BB"), circular = true)
        drawButton(pauseBtn, "II", false, Color.parseColor("#FFD54F"), circular = false)

        // Contextual glowing Warp Pipe button whenever standing on an enterable golden pipe!
        val warpPrompt = engine.activeWarpPrompt
        if (warpPrompt != null) {
            val warpLabel = if (warpPrompt.isBonusExit) "▼ EXIT" else "▼ WARP"
            drawButton(warpBtn, warpLabel, true, Color.parseColor("#F59E0B"), circular = false)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!showControls) return false

        val action = event.actionMasked
        val idx = event.actionIndex
        val pid = event.getPointerId(idx)

        // Check Pause & contextual Warp Pipe button taps (with generous forgiving dp padding)
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val pausePad = 16f * density
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            val px = event.getX(idx)
            val py = event.getY(idx)
            if (px >= pauseBtn.left - pausePad && px <= pauseBtn.right + pausePad &&
                py >= pauseBtn.top - pausePad && py <= pauseBtn.bottom + pausePad
            ) {
                onPauseRequested?.invoke()
                return true
            }
            if (engine.activeWarpPrompt != null &&
                px >= warpBtn.left - pausePad && px <= warpBtn.right + pausePad &&
                py >= warpBtn.top - pausePad && py <= warpBtn.bottom + pausePad
            ) {
                engine.requestWarpPipeEntry()
                return true
            }
        }

        // Re-evaluate all active pointers for rock-solid multi-touch
        var left = false
        var right = false
        var jump = false
        var run = false
        var down = false
        var analogActive = false

        val skipIndex = if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_CANCEL) {
            idx
        } else {
            -1
        }

        val btnPad = 24f * density
        val dpadTopZone = leftBtn.top - 36f * density
        val dpadRightZone = rightBtn.right + 36f * density

        for (i in 0 until event.pointerCount) {
            if (i == skipIndex) continue
            val x = event.getX(i)
            val y = event.getY(i)
            val pId = event.getPointerId(i)

            if (settings.controlStyle == ControlStyle.DPAD) {
                // Seamless thumb-slide movement zone: no dead gap between Left and Right!
                if (x <= dpadRightZone && y >= dpadTopZone) {
                    if (x < dpadSplitX) {
                        left = true
                    } else {
                        right = true
                    }
                }
            } else {
                val dist = hypot((x - analogCenterX).toDouble(), (y - analogCenterY).toDouble()).toFloat()
                val inLeftHalf = x < width * 0.48f && y > height * 0.35f
                if (pId == analogPointerId || (analogPointerId == -1 && (dist <= analogRadius * 1.65f || inLeftHalf))) {
                    analogPointerId = pId
                    analogActive = true
                    val dx = x - analogCenterX
                    val dy = y - analogCenterY
                    val clamped = min(dist, analogRadius)
                    val angle = kotlin.math.atan2(dy.toDouble(), dx.toDouble())
                    analogKnobX = analogCenterX + (cos(angle) * clamped).toFloat()
                    analogKnobY = analogCenterY + (sin(angle) * clamped).toFloat()
                    touchInput.analogX = (dx / (analogRadius * 0.75f)).coerceIn(-1f, 1f)
                    if (dy > analogRadius * 0.55f) down = true
                }
            }

            if (x >= jumpBtn.left - btnPad && x <= jumpBtn.right + btnPad && y >= jumpBtn.top - btnPad && y <= jumpBtn.bottom + btnPad) {
                jump = true
            }
            if (x >= runBtn.left - btnPad && x <= runBtn.right + btnPad && y >= runBtn.top - btnPad && y <= runBtn.bottom + btnPad) {
                run = true
            }
        }

        if (!analogActive || (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) || pid == analogPointerId && skipIndex == idx) {
            if (!analogActive) {
                analogPointerId = -1
                analogKnobX = analogCenterX
                analogKnobY = analogCenterY
                touchInput.analogX = 0f
            }
        }

        touchInput.left = left
        touchInput.right = right
        touchInput.jump = jump
        touchInput.runOrFire = run
        touchInput.down = down
        return true
    }

    // Hardware Keyboard & Bluetooth/USB Gamepad Support
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        return handleKey(keyCode, pressed = true) || super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        return handleKey(keyCode, pressed = false) || super.onKeyUp(keyCode, event)
    }

    private fun handleKey(keyCode: Int, pressed: Boolean): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> { keyInput.left = pressed; true }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> { keyInput.right = pressed; true }
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> { keyInput.down = pressed; true }
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z -> { keyInput.jump = pressed; true }
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT, KeyEvent.KEYCODE_X,
            KeyEvent.KEYCODE_K, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X -> { keyInput.runOrFire = pressed; true }
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_P -> {
                if (pressed && showControls) onPauseRequested?.invoke()
                true
            }
            else -> false
        }
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if ((event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
            event.action == MotionEvent.ACTION_MOVE
        ) {
            val axisX = event.getAxisValue(MotionEvent.AXIS_X)
            val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
            val combined = if (abs(hatX) > abs(axisX)) hatX else axisX
            keyInput.analogX = if (abs(combined) > 0.18f) combined else 0f

            val axisY = event.getAxisValue(MotionEvent.AXIS_Y)
            val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val combinedY = if (abs(hatY) > abs(axisY)) hatY else axisY
            keyInput.down = combinedY > 0.55f
            return true
        }
        return super.onGenericMotionEvent(event)
    }
}
