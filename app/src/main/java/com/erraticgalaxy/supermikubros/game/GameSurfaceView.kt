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
    private val engineLock = Any()
    var engine: GameEngine = GameEngine(
        character = settings.selectedCharacter,
        startingLives = settings.difficulty.startingLives,
        enableAudio = false
    )

    var showControls: Boolean = true
    @Volatile var paused: Boolean = false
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
    private val controlPath = android.graphics.Path()
    private val controlRect = RectF()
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
    private val scanlineFillPaint = Paint().apply {
        val pat = android.graphics.Bitmap.createBitmap(1, 6, android.graphics.Bitmap.Config.ARGB_8888)
        pat.setPixel(0, 0, Color.argb(36, 0, 0, 0))
        pat.setPixel(0, 1, Color.argb(36, 0, 0, 0))
        shader = android.graphics.BitmapShader(pat, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
    private var cachedSkyShader: LinearGradient? = null
    private var cachedSkyTheme: LevelTheme? = null
    private var cachedSkyH = -1f
    private var cachedDeckShader: LinearGradient? = null
    private var cachedDeckTop = -1f
    private var cachedDeckBot = -1f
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
        synchronized(engineLock) {
            engine = newEngine
            showControls = enableControls
            engine.onHaptic = { triggerHaptic() }
        }
    }

    fun updateEngine(block: (GameEngine) -> Unit) {
        synchronized(engineLock) {
            block(engine)
        }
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
        val t = renderThread
        renderThread = null
        try {
            t?.interrupt()
            t?.join(150)
        } catch (_: InterruptedException) {
        }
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

    private var lastSwapButtons = false
    private var lastLeftHanded = false

    private fun recomputeControlRects(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val scale = settings.buttonScale
        val mode = settings.controlLayout
        val swapAb = settings.swapActionButtons
        val leftHanded = settings.leftHandedControls
        lastLayoutScale = scale
        lastLayoutMode = mode
        lastSwapButtons = swapAb
        lastLeftHanded = leftHanded

        val m = computeControlMetrics(w, h, density, scale, mode)
        val bottomY = h - m.marginBottom

        val dpadTotalW = m.dpadW * 2f + m.dpadGap
        val dpadStartX = if (leftHanded) w - m.marginX - dpadTotalW else m.marginX
        leftBtn.set(dpadStartX, bottomY - m.dpadH, dpadStartX + m.dpadW, bottomY)
        rightBtn.set(leftBtn.right + m.dpadGap, bottomY - m.dpadH, leftBtn.right + m.dpadGap + m.dpadW, bottomY)
        dpadSplitX = (leftBtn.right + rightBtn.left) * 0.5f

        // Spacious Analog Joystick (mirrors to right side when Left-Handed is enabled)
        analogRadius = m.analogRadius
        analogCenterX = if (leftHanded) w - m.marginX - analogRadius * 1.2f else m.marginX + analogRadius * 1.2f
        analogCenterY = bottomY - analogRadius * 0.85f
        analogKnobX = analogCenterX
        analogKnobY = analogCenterY

        // Chunky arcade buttons: JUMP (A) and RUN/FIRE (B), mirrored & optionally swapped
        val outerActionLeft = if (leftHanded) m.marginX else w - m.marginX - m.btnSize
        val innerActionLeft = if (leftHanded) outerActionLeft + m.btnSize + m.btnGap else outerActionLeft - m.btnGap - m.btnSize
        val primaryRect = RectF(outerActionLeft, bottomY - m.btnSize, outerActionLeft + m.btnSize, bottomY)
        val secondaryRect = RectF(innerActionLeft, bottomY - m.btnSize * 0.94f, innerActionLeft + m.btnSize, bottomY + m.btnSize * 0.02f)

        if (swapAb) {
            runBtn.set(primaryRect)
            jumpBtn.set(secondaryRect)
        } else {
            jumpBtn.set(primaryRect)
            runBtn.set(secondaryRect)
        }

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

            if (paused) {
                try {
                    Thread.sleep(45L)
                } catch (_: InterruptedException) {
                    break
                }
                continue
            }

            if (!paused) {
                accumulator += frameSec
                val vpTiles = computeViewportTilesWidth(width.toFloat(), height.toFloat())
                mergeInputs()
                synchronized(engineLock) {
                    var subSteps = 0
                    while (accumulator >= fixedDt && subSteps < 4) {
                        engine.step(fixedDt, combinedInput, vpTiles)
                        accumulator -= fixedDt
                        subSteps++
                    }
                }
            }

            val canvas = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    holder.lockHardwareCanvas()
                } else {
                    holder.lockCanvas()
                }
            } catch (_: Throwable) {
                try {
                    holder.lockCanvas()
                } catch (_: Throwable) {
                    null
                }
            }

            if (canvas != null) {
                try {
                    synchronized(engineLock) {
                        renderFrame(canvas)
                    }
                } catch (_: Throwable) {
                    // Guard against transient Surface teardown races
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
        if (leftBtn.isEmpty ||
            lastLayoutScale != settings.buttonScale ||
            lastLayoutMode != settings.controlLayout ||
            lastSwapButtons != settings.swapActionButtons ||
            lastLeftHanded != settings.leftHandedControls
        ) {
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
        if (settings.screenFlashEffects && engine.hypeFlashTimer > 0f) {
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
        val beatWarnFrame = if (beatWarnBlink) 1 else 0
        val halfAnim = animFrame / 2

        // Pre-fetch tile bitmaps once per frame (eliminates 250+ String allocations & map lookups per frame!)
        val groundBmp = PixelArtSprites.getTile("GROUND", theme)
        val brickBmp = PixelArtSprites.getTile("BRICK", theme)
        val qBlockBmp = PixelArtSprites.getTile("QBLOCK", theme, animFrame)
        val usedBmp = PixelArtSprites.getTile("USED", theme)
        val hardBmp = PixelArtSprites.getTile("HARD", theme)
        val pipeTlBmp = PixelArtSprites.getTile("PIPE_TL", theme, halfAnim)
        val pipeTrBmp = PixelArtSprites.getTile("PIPE_TR", theme, halfAnim)
        val warpTlBmp = PixelArtSprites.getTile("WARP_PIPE_TL", theme, halfAnim)
        val warpTrBmp = PixelArtSprites.getTile("WARP_PIPE_TR", theme, halfAnim)
        val pipeBlBmp = PixelArtSprites.getTile("PIPE_BL", theme)
        val pipeBrBmp = PixelArtSprites.getTile("PIPE_BR", theme)
        val bridgeBmp = PixelArtSprites.getTile("BRIDGE", theme)
        val lavaBmp = PixelArtSprites.getTile("LAVA", theme, animFrame)
        val coinBmp = PixelArtSprites.getTile("COIN", theme, animFrame)
        val axeBmp = PixelArtSprites.getTile("AXE", theme, animFrame)
        val starCoinBmp = PixelArtSprites.getTile("STAR_COIN", theme, animFrame)
        val beatPinkBmp = PixelArtSprites.getTile(if (engine.beatPhaseA) "BEAT_PINK_ON" else "BEAT_PINK_OFF", theme, beatWarnFrame)
        val beatTealBmp = PixelArtSprites.getTile(if (!engine.beatPhaseA) "BEAT_TEAL_ON" else "BEAT_TEAL_OFF", theme, beatWarnFrame)
        val crackedBmp = PixelArtSprites.getTile("CRACKED_BLOCK", theme)
        val speedPadBmp = PixelArtSprites.getTile("SPEED_PAD", theme, animFrame)
        val cannonBmp = PixelArtSprites.getTile("CANNON", theme)
        val hasBumps = engine.bumpedBlocks.isNotEmpty()

        for (ty in 0 until engine.level.height) {
            for (tx in startCol..endCol) {
                val tile = engine.level.getTile(tx, ty)
                if (tile == TileType.EMPTY || tile == TileType.HIDDEN_ONE_UP || tile == TileType.HIDDEN_COIN) continue

                val screenX = tx * tilePx - camPx
                var screenY = ty * tilePx

                // Bump bounce offset (skip scan when no blocks are bumping)
                if (hasBumps) {
                    val bump = engine.bumpedBlocks.firstOrNull { it.tx == tx && it.ty == ty }
                    if (bump != null) {
                        screenY -= sin((bump.timer / 0.16f) * Math.PI).toFloat() * tilePx * 0.28f
                    }
                }

                dstRect.set(screenX, screenY, screenX + tilePx + 0.5f, screenY + tilePx + 0.5f)

                when (tile) {
                    TileType.GROUND -> PixelArtSprites.drawScaled(canvas, groundBmp, dstRect)
                    TileType.BRICK, TileType.MULTI_COIN_BRICK -> PixelArtSprites.drawScaled(canvas, brickBmp, dstRect)
                    TileType.Q_COIN, TileType.Q_POWER, TileType.Q_STAR, TileType.Q_ONE_UP -> PixelArtSprites.drawScaled(canvas, qBlockBmp, dstRect)
                    TileType.USED -> PixelArtSprites.drawScaled(canvas, usedBmp, dstRect)
                    TileType.HARD -> PixelArtSprites.drawScaled(canvas, hardBmp, dstRect)
                    TileType.PIPE_TL -> {
                        val isWarp = engine.level.warpPipes.any { it.entryPipeX == tx && it.entryPipeTopY == ty }
                        PixelArtSprites.drawScaled(canvas, if (isWarp) warpTlBmp else pipeTlBmp, dstRect)
                    }
                    TileType.PIPE_TR -> {
                        val isWarp = engine.level.warpPipes.any { it.entryPipeX + 1 == tx && it.entryPipeTopY == ty }
                        PixelArtSprites.drawScaled(canvas, if (isWarp) warpTrBmp else pipeTrBmp, dstRect)
                    }
                    TileType.PIPE_BL -> PixelArtSprites.drawScaled(canvas, pipeBlBmp, dstRect)
                    TileType.PIPE_BR -> PixelArtSprites.drawScaled(canvas, pipeBrBmp, dstRect)
                    TileType.BRIDGE -> PixelArtSprites.drawScaled(canvas, bridgeBmp, dstRect)
                    TileType.LAVA -> PixelArtSprites.drawScaled(canvas, lavaBmp, dstRect)
                    TileType.COIN -> PixelArtSprites.drawScaled(canvas, coinBmp, dstRect)
                    TileType.AXE_SWITCH -> PixelArtSprites.drawScaled(canvas, axeBmp, dstRect)
                    TileType.CHECKPOINT -> {
                        val lit = engine.checkpointActivated && engine.checkpointTileX == tx && engine.checkpointTileY == ty
                        if (lit) {
                            shapePaint.color = engine.character.hairColor
                            shapePaint.alpha = 46
                            canvas.drawRect(screenX + tilePx * 0.15f, 0f, screenX + tilePx * 0.85f, screenY + tilePx, shapePaint)
                            shapePaint.alpha = 255
                        }
                        PixelArtSprites.drawScaled(
                            canvas,
                            PixelArtSprites.getTile(if (lit) "CHECKPOINT_ON" else "CHECKPOINT_OFF", theme, halfAnim),
                            dstRect
                        )
                    }
                    TileType.STAR_COIN -> {
                        val bob = sin(engine.animClock * 4.5 + tx).toFloat() * tilePx * 0.12f
                        shapePaint.color = Color.argb(75, 255, 213, 79)
                        canvas.drawCircle(screenX + tilePx * 0.5f, screenY + tilePx * 0.5f + bob, tilePx * 0.68f, shapePaint)
                        dstRect.set(
                            screenX - tilePx * 0.12f,
                            screenY - tilePx * 0.12f + bob,
                            screenX + tilePx * 1.12f,
                            screenY + tilePx * 1.12f + bob
                        )
                        PixelArtSprites.drawScaled(canvas, starCoinBmp, dstRect)
                    }
                    TileType.BEAT_PINK -> PixelArtSprites.drawScaled(canvas, beatPinkBmp, dstRect)
                    TileType.BEAT_TEAL -> PixelArtSprites.drawScaled(canvas, beatTealBmp, dstRect)
                    TileType.CRACKED_BLOCK -> PixelArtSprites.drawScaled(canvas, crackedBmp, dstRect)
                    TileType.SPEED_PAD -> PixelArtSprites.drawScaled(canvas, speedPadBmp, dstRect)
                    TileType.CANNON -> PixelArtSprites.drawScaled(canvas, cannonBmp, dstRect)
                    TileType.FLAGPOLE -> {
                        shapePaint.color = Color.parseColor("#E2E8F0")
                        canvas.drawRect(screenX + tilePx * 0.44f, screenY, screenX + tilePx * 0.56f, screenY + tilePx, shapePaint)
                    }
                    TileType.FLAG_TOP -> {
                        shapePaint.color = Color.parseColor("#E2E8F0")
                        canvas.drawRect(screenX + tilePx * 0.44f, screenY + tilePx * 0.45f, screenX + tilePx * 0.56f, screenY + tilePx, shapePaint)
                        shapePaint.color = Color.parseColor("#39C5BB")
                        canvas.drawCircle(screenX + tilePx * 0.5f, screenY + tilePx * 0.4f, tilePx * 0.28f, shapePaint)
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

        // 8. Particles & Floating Score Popups (scaled by Graphics Quality preset!)
        val gfx = settings.graphicsQuality
        val stride = if (!settings.highParticles) max(2, gfx.particleStride) else gfx.particleStride
        for (idxPt in engine.particles.indices) {
            if (stride > 1 && idxPt % stride != 0) continue
            val pt = engine.particles[idxPt]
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
                val sz = pt.size * tilePx * (if (gfx == com.erraticgalaxy.supermikubros.data.GraphicsQuality.ULTRA_4K) 1.15f else 1f)
                shapePaint.color = pt.color
                shapePaint.alpha = alpha
                canvas.drawRect(px - sz * 0.5f, py - sz * 0.5f, px + sz * 0.5f, py + sz * 0.5f, shapePaint)
            }
        }
        shapePaint.alpha = 255

        // 8b. Ultra 4K / High Concert Rim-Light Glow around active Diva
        if (gfx.enableGlowAndSpotlights) {
            val p = engine.player
            val px = (p.x + p.width * 0.5f) * tilePx - camPx
            val py = (p.y + p.height * 0.5f) * tilePx
            val glowAlpha = if (gfx == com.erraticgalaxy.supermikubros.data.GraphicsQuality.ULTRA_4K) 46 else 26
            shapePaint.color = engine.character.hairColor
            shapePaint.alpha = glowAlpha
            canvas.drawCircle(px, py, tilePx * (if (gfx == com.erraticgalaxy.supermikubros.data.GraphicsQuality.ULTRA_4K) 1.35f else 1.0f), shapePaint)
            shapePaint.alpha = 255
        }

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

        // 9. Optional CRT Retro Scanlines (auto-skipped on LOW performance mode)
        if (settings.crtScanlines && gfx != com.erraticgalaxy.supermikubros.data.GraphicsQuality.LOW) {
            canvas.drawRect(0f, 0f, w, worldH, scanlineFillPaint)
        }

        // End playable world clip
        canvas.restore()

        // 9b. Sleek Neon Arcade Control Deck (Raised Stage mode keeps buttons completely below the player!)
        if (worldH < h - 1f) {
            if (cachedDeckShader == null || cachedDeckTop != worldH || cachedDeckBot != h) {
                cachedDeckTop = worldH
                cachedDeckBot = h
                cachedDeckShader = LinearGradient(
                    0f, worldH, 0f, h,
                    Color.parseColor("#0B0F24"),
                    Color.parseColor("#161D3A"),
                    Shader.TileMode.CLAMP
                )
            }
            bgPaint.shader = cachedDeckShader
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
            val leftClusterRight = if (settings.leftHandedControls) max(jumpBtn.right, runBtn.right) else rightBtn.right
            val rightClusterLeft = if (settings.leftHandedControls) leftBtn.left else min(jumpBtn.left, runBtn.left)
            val eqAreaW = (rightClusterLeft - leftClusterRight).coerceAtLeast(0f) * 0.65f
            if (eqAreaW > 80f) {
                val eqCenterX = (leftClusterRight + rightClusterLeft) * 0.5f
                val eqStartX = eqCenterX - eqAreaW * 0.5f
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
                    eqCenterX,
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
        if (cachedSkyShader == null || cachedSkyTheme != theme || cachedSkyH != h) {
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
            cachedSkyTheme = theme
            cachedSkyH = h
            cachedSkyShader = LinearGradient(0f, 0f, 0f, h.coerceAtLeast(2f), topColor, botColor, Shader.TileMode.CLAMP)
        }
        bgPaint.shader = cachedSkyShader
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
        val fillAlpha = ((if (isRaised) baseOpacity * 0.92f else baseOpacity * 0.62f) * 255).toInt().coerceIn(55, 238)
        val strokeAlpha = ((baseOpacity + 0.38f).coerceAtMost(0.98f) * 255).toInt().coerceIn(135, 252)
        val density = resources.displayMetrics.density.coerceAtLeast(1f)

        fun lightenCol(c: Int, ratio: Float): Int = com.erraticgalaxy.supermikubros.ui.RetroUi.lighten(c, ratio)
        fun darkenCol(c: Int, factor: Float): Int = com.erraticgalaxy.supermikubros.ui.RetroUi.darken(c, factor)

        // Sculpted 3D metallic arcade keycap (used for D-pad, Pause, and Warp buttons)
        fun drawArcadeKeycap(
            rect: RectF,
            pressed: Boolean,
            accent: Int,
            drawIcon: (cx: Float, cy: Float, r: Float, alpha: Int) -> Unit
        ) {
            val rad = min(rect.width(), rect.height()) * 0.28f
            val depth = (if (pressed) 2f else 5.5f) * density
            val pressShift = if (pressed) 3.5f * density else 0f

            // 1. Soft outer neon glow when pressed (or subtle ambient rim)
            if (pressed) {
                shapePaint.style = Paint.Style.FILL
                shapePaint.color = accent
                shapePaint.alpha = (fillAlpha * 0.42f).toInt().coerceIn(25, 115)
                controlRect.set(rect.left - 5f * density, rect.top - 4f * density, rect.right + 5f * density, rect.bottom + 5f * density)
                canvas.drawRoundRect(controlRect, rad + 4f * density, rad + 4f * density, shapePaint)
            }

            // 2. Chunky dark 3D keycap base extrusion
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = Color.parseColor("#060916")
            shapePaint.alpha = min(240, fillAlpha + 30)
            controlRect.set(rect.left, rect.top + pressShift + depth * 0.5f, rect.right, rect.bottom + depth)
            canvas.drawRoundRect(controlRect, rad, rad, shapePaint)

            // 3. Colored 3D bevel lip
            shapePaint.color = if (pressed) darkenCol(accent, 0.55f) else darkenCol(accent, 0.42f)
            shapePaint.alpha = fillAlpha
            controlRect.set(rect.left, rect.top + pressShift + 2f * density, rect.right, rect.bottom + depth * 0.55f)
            canvas.drawRoundRect(controlRect, rad, rad, shapePaint)

            // 4. Sculpted gradient key face
            val topF = rect.top + pressShift
            val botF = rect.bottom - depth * 0.35f + pressShift
            val faceTopCol = if (pressed) lightenCol(accent, 0.25f) else Color.parseColor("#24315E")
            val faceBotCol = if (pressed) darkenCol(accent, 0.72f) else Color.parseColor("#111834")
            if (botF > topF + 2f) {
                shapePaint.shader = LinearGradient(0f, topF, 0f, botF, faceTopCol, faceBotCol, Shader.TileMode.CLAMP)
            } else {
                shapePaint.color = faceTopCol
            }
            shapePaint.alpha = if (pressed) min(248, fillAlpha + 65) else fillAlpha
            controlRect.set(rect.left + 1.5f * density, topF, rect.right - 1.5f * density, botF)
            canvas.drawRoundRect(controlRect, rad * 0.92f, rad * 0.92f, shapePaint)
            shapePaint.shader = null

            // 5. Specular glass highlight strip along top curve
            shapePaint.color = Color.WHITE
            shapePaint.alpha = if (pressed) 88 else 42
            controlRect.set(
                rect.left + rect.width() * 0.14f,
                topF + 3f * density,
                rect.right - rect.width() * 0.14f,
                topF + (botF - topF) * 0.30f
            )
            canvas.drawRoundRect(controlRect, rad * 0.6f, rad * 0.6f, shapePaint)

            // 6. Crisp glowing neon border ring
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = (if (pressed) 2.8f else 2.2f) * density
            shapePaint.color = if (pressed) Color.WHITE else accent
            shapePaint.alpha = strokeAlpha
            controlRect.set(rect.left + 1.5f * density, topF, rect.right - 1.5f * density, botF)
            canvas.drawRoundRect(controlRect, rad * 0.92f, rad * 0.92f, shapePaint)
            shapePaint.style = Paint.Style.FILL
            shapePaint.alpha = 255

            val cx = rect.centerX()
            val cy = (topF + botF) * 0.5f
            drawIcon(cx, cy, min(rect.width(), botF - topF) * 0.32f, strokeAlpha)
        }

        // Sculpted 3D glossy domed circular arcade button (JUMP / RUN / FIRE)
        fun drawArcadeDomeButton(
            rect: RectF,
            mainLabel: String,
            subBadge: String,
            pressed: Boolean,
            accent: Int
        ) {
            val cx = rect.centerX()
            val r = min(rect.width(), rect.height()) * 0.5f
            val depth = (if (pressed) 2f else 6f) * density
            val pressShift = if (pressed) 3.5f * density else 0f
            val cy = rect.centerY() + pressShift

            // 1. Outer arcade LED halo
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = accent
            shapePaint.alpha = if (pressed) (fillAlpha * 0.55f).toInt().coerceIn(45, 145) else (fillAlpha * 0.22f).toInt().coerceIn(18, 62)
            canvas.drawCircle(cx, rect.centerY() + depth * 0.35f, r + (if (pressed) 7f else 3.5f) * density, shapePaint)

            // 2. Dark circular bezel socket
            shapePaint.color = Color.parseColor("#070A18")
            shapePaint.alpha = min(245, fillAlpha + 35)
            canvas.drawCircle(cx, rect.centerY() + depth, r, shapePaint)

            // 3. Colored 3D cylinder rim
            shapePaint.color = darkenCol(accent, 0.48f)
            shapePaint.alpha = min(245, fillAlpha + 20)
            canvas.drawCircle(cx, cy + depth * 0.55f, r * 0.94f, shapePaint)

            // 4. Glossy 2-tone dome face
            val topCol = if (pressed) lightenCol(accent, 0.42f) else lightenCol(accent, 0.14f)
            val botCol = if (pressed) accent else darkenCol(accent, 0.62f)
            shapePaint.shader = LinearGradient(cx, cy - r, cx, cy + r, topCol, botCol, Shader.TileMode.CLAMP)
            shapePaint.alpha = if (pressed) min(252, fillAlpha + 70) else min(238, fillAlpha + 28)
            canvas.drawCircle(cx, cy, r * 0.89f, shapePaint)
            shapePaint.shader = null

            // 5. Inner glossy specular crescent at top of dome
            shapePaint.color = Color.WHITE
            shapePaint.alpha = if (pressed) 95 else 58
            controlRect.set(cx - r * 0.54f, cy - r * 0.72f, cx + r * 0.54f, cy - r * 0.14f)
            canvas.drawOval(controlRect, shapePaint)

            // 6. Crisp luminous outer trim ring
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = (if (pressed) 3.0f else 2.2f) * density
            shapePaint.color = if (pressed) Color.WHITE else lightenCol(accent, 0.52f)
            shapePaint.alpha = strokeAlpha
            canvas.drawCircle(cx, cy, r * 0.89f, shapePaint)
            shapePaint.style = Paint.Style.FILL
            shapePaint.alpha = 255

            // 7. Crisp arcade label + crown badge (A / B)
            hudPaint.textAlign = Paint.Align.CENTER
            hudShadowPaint.textAlign = Paint.Align.CENTER

            hudPaint.textSize = r * 0.34f
            hudShadowPaint.textSize = hudPaint.textSize
            hudPaint.color = Color.parseColor("#FFF8C4")
            hudPaint.alpha = strokeAlpha
            canvas.drawText(subBadge, cx, cy - r * 0.24f, hudPaint)

            hudPaint.textSize = r * 0.42f
            hudShadowPaint.textSize = hudPaint.textSize
            hudShadowPaint.alpha = (strokeAlpha * 0.85f).toInt()
            canvas.drawText(mainLabel, cx + 1.5f * density, cy + r * 0.36f + 1.5f * density, hudShadowPaint)
            hudPaint.color = Color.WHITE
            hudPaint.alpha = strokeAlpha
            canvas.drawText(mainLabel, cx, cy + r * 0.36f, hudPaint)

            hudPaint.textAlign = Paint.Align.LEFT
            hudShadowPaint.textAlign = Paint.Align.LEFT
            hudPaint.alpha = 255
            hudShadowPaint.alpha = 255
        }

        val charAccent = engine.character.hairColor
        if (settings.controlStyle == ControlStyle.DPAD) {
            drawArcadeKeycap(leftBtn, combinedInput.left, charAccent) { cx, cy, sz, alpha ->
                controlPath.reset()
                controlPath.moveTo(cx - sz * 0.78f, cy)
                controlPath.lineTo(cx + sz * 0.58f, cy - sz * 0.74f)
                controlPath.lineTo(cx + sz * 0.58f, cy + sz * 0.74f)
                controlPath.close()
                shapePaint.color = Color.parseColor("#080B18")
                shapePaint.alpha = (alpha * 0.7f).toInt()
                canvas.save()
                canvas.translate(0f, 2f * density)
                canvas.drawPath(controlPath, shapePaint)
                canvas.restore()
                shapePaint.color = Color.WHITE
                shapePaint.alpha = alpha
                canvas.drawPath(controlPath, shapePaint)
                shapePaint.alpha = 255
            }
            drawArcadeKeycap(rightBtn, combinedInput.right, charAccent) { cx, cy, sz, alpha ->
                controlPath.reset()
                controlPath.moveTo(cx + sz * 0.78f, cy)
                controlPath.lineTo(cx - sz * 0.58f, cy - sz * 0.74f)
                controlPath.lineTo(cx - sz * 0.58f, cy + sz * 0.74f)
                controlPath.close()
                shapePaint.color = Color.parseColor("#080B18")
                shapePaint.alpha = (alpha * 0.7f).toInt()
                canvas.save()
                canvas.translate(0f, 2f * density)
                canvas.drawPath(controlPath, shapePaint)
                canvas.restore()
                shapePaint.color = Color.WHITE
                shapePaint.alpha = alpha
                canvas.drawPath(controlPath, shapePaint)
                shapePaint.alpha = 255
            }
        } else {
            // Recessed illuminated arcade joystick socket + 3D domed thumb-knob
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = Color.parseColor("#0A0F24")
            shapePaint.alpha = fillAlpha
            canvas.drawCircle(analogCenterX, analogCenterY, analogRadius, shapePaint)

            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = 2.5f * density
            shapePaint.color = charAccent
            shapePaint.alpha = strokeAlpha
            canvas.drawCircle(analogCenterX, analogCenterY, analogRadius, shapePaint)

            // Subtle inner guide ring
            shapePaint.strokeWidth = 1.5f * density
            shapePaint.alpha = (strokeAlpha * 0.35f).toInt()
            canvas.drawCircle(analogCenterX, analogCenterY, analogRadius * 0.56f, shapePaint)

            // 3D Domed Joystick Knob
            val knobR = analogRadius * 0.42f
            shapePaint.style = Paint.Style.FILL
            shapePaint.color = Color.parseColor("#070A18")
            shapePaint.alpha = min(240, fillAlpha + 30)
            canvas.drawCircle(analogKnobX, analogKnobY + 3f * density, knobR, shapePaint)

            shapePaint.shader = LinearGradient(
                analogKnobX, analogKnobY - knobR,
                analogKnobX, analogKnobY + knobR,
                lightenCol(charAccent, 0.35f),
                darkenCol(charAccent, 0.55f),
                Shader.TileMode.CLAMP
            )
            shapePaint.alpha = strokeAlpha
            canvas.drawCircle(analogKnobX, analogKnobY, knobR * 0.94f, shapePaint)
            shapePaint.shader = null

            shapePaint.color = Color.WHITE
            shapePaint.alpha = 95
            canvas.drawCircle(analogKnobX - knobR * 0.22f, analogKnobY - knobR * 0.28f, knobR * 0.26f, shapePaint)
            shapePaint.alpha = 255
        }

        val isFire = engine.player.power == PowerState.DIVA_FIRE
        val runAccent = if (isFire) Color.parseColor("#FF7A2F") else Color.parseColor("#FF4D8D")
        drawArcadeDomeButton(runBtn, if (isFire) "FIRE" else "RUN", if (isFire) "★ B" else "B", combinedInput.runOrFire, runAccent)
        drawArcadeDomeButton(jumpBtn, "JUMP", "A", combinedInput.jump, Color.parseColor("#39C5BB"))

        // Sculpted Pause Keycap with crisp vector bars
        drawArcadeKeycap(pauseBtn, false, Color.parseColor("#FFD54F")) { cx, cy, sz, alpha ->
            val barW = sz * 0.42f
            val barH = sz * 1.15f
            val gap = sz * 0.24f
            shapePaint.color = Color.WHITE
            shapePaint.alpha = alpha
            canvas.drawRoundRect(cx - gap - barW, cy - barH * 0.5f, cx - gap, cy + barH * 0.5f, 3f, 3f, shapePaint)
            canvas.drawRoundRect(cx + gap, cy - barH * 0.5f, cx + gap + barW, cy + barH * 0.5f, 3f, 3f, shapePaint)
            shapePaint.alpha = 255
        }

        // Contextual glowing Warp Pipe button whenever standing on an enterable golden pipe!
        val warpPrompt = engine.activeWarpPrompt
        if (warpPrompt != null) {
            val warpLabel = if (warpPrompt.isBonusExit) "▼ EXIT" else "▼ WARP"
            drawArcadeKeycap(warpBtn, true, Color.parseColor("#F59E0B")) { cx, cy, sz, alpha ->
                hudPaint.textAlign = Paint.Align.CENTER
                hudPaint.textSize = sz * 1.08f
                hudPaint.color = Color.WHITE
                hudPaint.alpha = alpha
                canvas.drawText(warpLabel, cx, cy + hudPaint.textSize * 0.36f, hudPaint)
                hudPaint.textAlign = Paint.Align.LEFT
                hudPaint.alpha = 255
            }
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
        val dpadLeftZone = leftBtn.left - 36f * density
        val dpadRightZone = rightBtn.right + 36f * density

        for (i in 0 until event.pointerCount) {
            if (i == skipIndex) continue
            val x = event.getX(i)
            val y = event.getY(i)
            val pId = event.getPointerId(i)

            if (settings.controlStyle == ControlStyle.DPAD) {
                // Seamless thumb-slide movement zone: works on either side for Left/Right-Handed layouts!
                if (x >= dpadLeftZone && x <= dpadRightZone && y >= dpadTopZone) {
                    if (x < dpadSplitX) {
                        left = true
                    } else {
                        right = true
                    }
                }
            } else {
                val dist = hypot((x - analogCenterX).toDouble(), (y - analogCenterY).toDouble()).toFloat()
                val inMoveHalf = if (settings.leftHandedControls) {
                    x > width * 0.52f && y > height * 0.35f
                } else {
                    x < width * 0.48f && y > height * 0.35f
                }
                if (pId == analogPointerId || (analogPointerId == -1 && (dist <= analogRadius * 1.65f || inMoveHalf))) {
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
