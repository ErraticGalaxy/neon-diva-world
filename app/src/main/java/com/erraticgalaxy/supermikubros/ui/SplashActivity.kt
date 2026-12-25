package com.erraticgalaxy.supermikubros.ui

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.erraticgalaxy.supermikubros.BuildConfig
import com.erraticgalaxy.supermikubros.audio.ChiptuneEngine
import com.erraticgalaxy.supermikubros.audio.MusicTrack
import com.erraticgalaxy.supermikubros.data.SettingsManager
import com.erraticgalaxy.supermikubros.graphics.LevelTheme
import com.erraticgalaxy.supermikubros.graphics.PixelArtSprites
import com.erraticgalaxy.supermikubros.graphics.SpritePose
import com.erraticgalaxy.supermikubros.model.PlayableCharacter
import com.erraticgalaxy.supermikubros.updater.GitHubUpdater
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Modern 16-Bit Mario-Meets-Miku Concert Splash Screen!
 * Matches the current look of the entire game:
 * - Equipped Diva Shop theme sky gradient + sweeping concert spotlight beams
 * - Bolted Mario-style Arcade Title Plaque with metallic sheen glint & Bungee 3D typography
 * - Authentic pixel-art grass & ?-block concert stage floor with animated spinning coins
 * - All 8 Playable Divas bouncing in a synchronized wave with your selected Diva spotlighted!
 * - Animated stage sound-check progress bar + Tap Anywhere to Skip
 */
class SplashActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var navigated = false
    private lateinit var splashView: SplashCanvasView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RetroUi.syncAudioSettings(this)

        val settings = SettingsManager(this)
        splashView = SplashCanvasView(this, settings.selectedCharacter) {
            goToMainMenu()
        }
        setContentView(splashView)
        RetroUi.applyImmersiveFullscreen(this)

        ChiptuneEngine.start()
        ChiptuneEngine.playMusic(MusicTrack.SPLASH, forceRestart = true)

        if (settings.autoCheckUpdates) {
            Thread {
                GitHubUpdater.checkForUpdate(
                    includePrereleases = settings.includePrereleases
                )
            }.start()
        }

        handler.postDelayed({ goToMainMenu() }, 3000L)
    }

    override fun onResume() {
        super.onResume()
        splashView.active = true
        splashView.postInvalidateOnAnimation()
    }

    override fun onPause() {
        splashView.active = false
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) RetroUi.applyImmersiveFullscreen(this)
    }

    private fun goToMainMenu() {
        if (navigated) return
        navigated = true
        splashView.active = false
        handler.removeCallbacksAndMessages(null)
        startActivity(Intent(this, MainMenuActivity::class.java))
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    override fun onDestroy() {
        splashView.active = false
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private class SplashCanvasView(
        context: Context,
        private val featuredChar: PlayableCharacter,
        private val onSkip: () -> Unit
    ) : View(context) {

        var active = true
        private val startMs = System.currentTimeMillis()
        private val density = context.resources.displayMetrics.density.coerceAtLeast(1f)

        private val plaque = BoltedPlaqueDrawable(accentColor = RetroUi.MIKU_TEAL, density = density)
        private val bgPaint = Paint()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val beamPath = Path()
        private val spriteDst = RectF()

        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = RetroUi.fontDisplay(context)
            textAlign = Paint.Align.CENTER
        }
        private val titleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = RetroUi.fontDisplay(context)
            textAlign = Paint.Align.CENTER
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
        private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = RetroUi.fontUiBold(context)
            textAlign = Paint.Align.CENTER
        }

        private var cachedW = -1
        private var cachedH = -1
        private var skyShader: LinearGradient? = null
        private var titleShader: LinearGradient? = null
        private var barShader: LinearGradient? = null

        private val orderedCast: List<PlayableCharacter> = run {
            // Put the player's selected Diva right in the center spotlight flanked by the other 7!
            val others = PlayableCharacter.entries.filter { it != featuredChar }
            val left = others.take(4)
            val right = others.drop(4)
            left + listOf(featuredChar) + right
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action == MotionEvent.ACTION_DOWN) {
                onSkip()
                return true
            }
            return super.onTouchEvent(event)
        }

        private fun ensureShaders(w: Float, h: Float, titleY: Float, titleSize: Float, barLeft: Float, barW: Float) {
            if (cachedW == width && cachedH == height && skyShader != null) return
            cachedW = width
            cachedH = height
            skyShader = LinearGradient(
                0f, 0f, w, h,
                RetroUi.theme.gradientColors,
                null,
                Shader.TileMode.CLAMP
            )
            titleShader = LinearGradient(
                0f, titleY - titleSize, 0f, titleY,
                Color.parseColor("#E6FFFD"),
                Color.parseColor("#39C5BB"),
                Shader.TileMode.CLAMP
            )
            barShader = LinearGradient(
                barLeft, 0f, barLeft + barW, 0f,
                RetroUi.MIKU_TEAL,
                RetroUi.MIKU_PINK,
                Shader.TileMode.CLAMP
            )
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val elapsed = (System.currentTimeMillis() - startMs) / 1000f
            val animFrame = (elapsed * 8f).toInt()
            val cx = w * 0.5f

            val plaqueW = min(w * 0.72f, 680f * density)
            val plaqueH = min(h * 0.28f, 118f * density)
            val plaqueLeft = cx - plaqueW * 0.5f
            val plaqueTop = h * 0.08f
            val titleSize = min(plaqueW * 0.095f, plaqueH * 0.48f)
            val titleY = plaqueTop + plaqueH * 0.56f

            val barTotalW = min(w * 0.44f, 380f * density)
            val barLeft = cx - barTotalW * 0.5f
            val barTop = h * 0.885f
            val barH = 11f * density

            ensureShaders(w, h, titleY, titleSize, barLeft, barTotalW)

            // 1. Equipped Theme Twilight Concert Sky
            bgPaint.shader = skyShader
            canvas.drawRect(0f, 0f, w, h, bgPaint)
            bgPaint.shader = null

            // 2. Sweeping Concert Stage Spotlight Cones
            val sway = sin(elapsed * 1.9f) * w * 0.14f
            drawSpotlightBeam(canvas, w * 0.12f, 0f, cx - w * 0.08f + sway, h * 0.78f, w * 0.14f, Color.argb(34, 57, 197, 187))
            drawSpotlightBeam(canvas, w * 0.88f, 0f, cx + w * 0.08f - sway, h * 0.78f, w * 0.14f, Color.argb(34, 255, 77, 141))
            drawSpotlightBeam(canvas, cx, 0f, cx, h * 0.78f, w * 0.16f, Color.argb(26, 255, 213, 79))

            // 3. Twinkling 16-bit Starfield
            for (i in 0 until 26) {
                val sx = ((i * 197 + 43) % 100) / 100f * w
                val sy = ((i * 131 + 29) % 66) / 100f * h
                val twinkle = (0.35f + 0.65f * abs(sin(elapsed * 3.1 + i))).toFloat()
                paint.color = when (i % 3) {
                    0 -> RetroUi.MIKU_CYAN
                    1 -> RetroUi.GOLD
                    else -> Color.WHITE
                }
                paint.alpha = (twinkle * 210).toInt()
                val sz = if (i % 4 == 0) 4.5f * density else 2.8f * density
                canvas.drawRect(sx, sy, sx + sz, sy + sz, paint)
            }
            paint.alpha = 255

            // 4. Subtle Pulsing Background Equalizer behind the stage
            val stageY = h * 0.73f
            val eqCount = 24
            val eqStep = w / eqCount
            for (i in 0 until eqCount) {
                val wave = abs(sin(elapsed * 6.0 + i * 0.52)).toFloat()
                val bh = h * (0.04f + wave * 0.16f)
                paint.color = when (i % 3) {
                    0 -> Color.argb(56, 57, 197, 187)
                    1 -> Color.argb(56, 255, 77, 141)
                    else -> Color.argb(52, 167, 139, 250)
                }
                canvas.drawRect(i * eqStep + 3f, stageY - bh, (i + 1) * eqStep - 3f, stageY, paint)
            }

            // 5. Authentic 16-Bit Grass & ?-Block Stage Floor!
            val tileSize = min(w / 18f, h * 0.115f).coerceAtLeast(24f * density)
            val cols = (w / tileSize).toInt() + 2
            val grassTile = PixelArtSprites.getTile("GROUND_TOP", LevelTheme.MELODY_MEADOW, animFrame)
            val brickTile = PixelArtSprites.getTile("BRICK", LevelTheme.MELODY_MEADOW, animFrame)
            val qTile = PixelArtSprites.getTile("QUESTION", LevelTheme.MELODY_MEADOW, animFrame)
            for (c in 0 until cols) {
                val tx = c * tileSize
                spriteDst.set(tx, stageY, tx + tileSize, stageY + tileSize)
                val topTile = if (c % 5 == 2) qTile else grassTile
                PixelArtSprites.drawScaled(canvas, topTile, spriteDst)

                spriteDst.set(tx, stageY + tileSize, tx + tileSize, stageY + tileSize * 2.2f)
                PixelArtSprites.drawScaled(canvas, brickTile, spriteDst)
            }
            // Dark deck footer overlay beneath floor for clean loading bar readability
            paint.color = Color.argb(215, 8, 12, 28)
            canvas.drawRect(0f, h * 0.83f, w, h, paint)

            // 6. All 8 Playable Divas Marching & Bouncing Across the Pixel Stage!
            val castCount = orderedCast.size
            val marginX = w * 0.08f
            val spacing = (w - marginX * 2f) / (castCount - 1).coerceAtLeast(1)
            val baseSpriteH = min(w * 0.115f, h * 0.25f)

            for ((idx, diva) in orderedCast.withIndex()) {
                val isCenter = diva == featuredChar
                val charX = marginX + idx * spacing
                val phase = elapsed * 6.5f - idx * 0.45f
                val bounce = abs(sin(phase)) * baseSpriteH * (if (isCenter) 0.28f else 0.16f)
                val spriteH = baseSpriteH * (if (isCenter) 1.24f else 0.94f)
                val spriteW = spriteH * 0.78f
                val pose = if (bounce > baseSpriteH * 0.09f) SpritePose.JUMP else if (animFrame % 2 == 0) SpritePose.WALK1 else SpritePose.WALK2

                // Spotlight halo under the player's currently selected Diva!
                if (isCenter) {
                    paint.color = diva.hairColor
                    paint.alpha = 85
                    canvas.drawOval(charX - spriteW * 0.65f, stageY - 7f * density, charX + spriteW * 0.65f, stageY + 7f * density, paint)
                    paint.alpha = 255
                }

                val bmp = PixelArtSprites.getCharacterSprite(diva, pose, facingRight = idx < 4 || isCenter, firePower = false)
                spriteDst.set(charX - spriteW * 0.5f, stageY - spriteH - bounce, charX + spriteW * 0.5f, stageY - bounce)
                PixelArtSprites.drawScaled(canvas, bmp, spriteDst)
            }

            // 7. Bolted Mario-Style Arcade Title Plaque (matching the Main Menu!)
            val revealScale = (elapsed / 0.32f).coerceIn(0.6f, 1.0f)
            canvas.save()
            canvas.scale(revealScale, revealScale, cx, plaqueTop + plaqueH * 0.5f)
            plaque.setBounds(plaqueLeft.toInt(), plaqueTop.toInt(), (plaqueLeft + plaqueW).toInt(), (plaqueTop + plaqueH).toInt())
            plaque.draw(canvas)

            // Spinning pixel coins flanking the plaque title
            val coinBmp = PixelArtSprites.getTile("COIN", LevelTheme.MELODY_MEADOW, animFrame)
            val coinSz = plaqueH * 0.34f
            spriteDst.set(plaqueLeft + 18f * density, titleY - coinSz * 0.85f, plaqueLeft + 18f * density + coinSz, titleY + coinSz * 0.15f)
            PixelArtSprites.drawScaled(canvas, coinBmp, spriteDst)
            spriteDst.set(plaqueLeft + plaqueW - 18f * density - coinSz, titleY - coinSz * 0.85f, plaqueLeft + plaqueW - 18f * density, titleY + coinSz * 0.15f)
            PixelArtSprites.drawScaled(canvas, coinBmp, spriteDst)

            // Bungee 3D Outlined Title inside the plaque
            titlePaint.textSize = titleSize
            titleStrokePaint.textSize = titleSize
            titleStrokePaint.strokeWidth = (titleSize * 0.16f).coerceAtLeast(5f)

            titleStrokePaint.color = Color.parseColor("#180A06")
            canvas.drawText("SUPER MIKU GIRLS", cx + 3f, titleY + 4f, titleStrokePaint)
            titlePaint.color = RetroUi.MIKU_PINK
            canvas.drawText("SUPER MIKU GIRLS", cx + 2f, titleY + 2f, titlePaint)
            titleStrokePaint.color = Color.parseColor("#0D132B")
            canvas.drawText("SUPER MIKU GIRLS", cx, titleY, titleStrokePaint)
            titlePaint.shader = titleShader
            canvas.drawText("SUPER MIKU GIRLS", cx, titleY, titlePaint)
            titlePaint.shader = null

            subPaint.textSize = min(plaqueW * 0.028f, plaqueH * 0.16f).coerceAtLeast(10f * density)
            subPaint.color = RetroUi.GOLD
            canvas.drawText("★ 8 WORLDS • DIVA SHOP • DIVA STUDIO PRO • v${BuildConfig.VERSION_NAME} ★", cx, plaqueTop + plaqueH * 0.84f, subPaint)
            canvas.restore()

            // 8. Sound-Check Loading Bar + Tap-to-Skip hint
            val progress = (elapsed / 2.75f).coerceIn(0f, 1f)
            val statusMsg = when {
                progress < 0.35f -> "TUNING VOCALOID SYNTH ENGINE..."
                progress < 0.72f -> "ASSEMBLING ALL 8 DIVAS & STUDIO PRO..."
                else -> "READY TO ROCK! — TAP ANYWHERE TO START"
            }
            subPaint.textSize = (10.5f * density).coerceAtLeast(12f)
            subPaint.color = Color.parseColor("#E2E8F0")
            canvas.drawText(statusMsg, cx, barTop - 7f * density, subPaint)

            paint.color = Color.parseColor("#1D254A")
            canvas.drawRoundRect(barLeft, barTop, barLeft + barTotalW, barTop + barH, barH * 0.5f, barH * 0.5f, paint)
            paint.shader = barShader
            canvas.drawRoundRect(barLeft, barTop, barLeft + barTotalW * progress, barTop + barH, barH * 0.5f, barH * 0.5f, paint)
            paint.shader = null

            if (active) {
                postInvalidateDelayed(33L)
            }
        }

        private fun drawSpotlightBeam(canvas: Canvas, topX: Float, topY: Float, botX: Float, botY: Float, halfSpread: Float, color: Int) {
            beamPath.reset()
            beamPath.moveTo(topX - halfSpread * 0.18f, topY)
            beamPath.lineTo(topX + halfSpread * 0.18f, topY)
            beamPath.lineTo(botX + halfSpread, botY)
            beamPath.lineTo(botX - halfSpread, botY)
            beamPath.close()
            paint.color = color
            canvas.drawPath(beamPath, paint)
        }
    }
}
